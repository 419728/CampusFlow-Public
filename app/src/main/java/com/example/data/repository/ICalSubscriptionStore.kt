package com.example.data.repository

import android.content.SharedPreferences
import com.example.data.model.CalendarEvent
import com.example.data.model.ICalSubscription
import org.json.JSONArray
import org.json.JSONObject

/**
 * V4.1.7 Domain Store: Encapsulates multi-iCal subscription persistence,
 * legacy single-URL automatic migration, per-subscription event caches,
 * and merged active calendar event indexing.
 *
 * Delegated by [ScoreRepository] to keep existing callers and tests intact.
 */
class ICalSubscriptionStore(
    private val prefs: SharedPreferences
) {
    var icalSubscriptionUrl: String
        get() {
            val subs = getSubscriptions()
            val firstEnabled = subs.firstOrNull { it.isEnabled }?.url
                ?: subs.firstOrNull()?.url
            return firstEnabled ?: (prefs.getString(KEY_LEGACY_URL, "") ?: "")
        }
        set(value) = prefs.edit().putString(KEY_LEGACY_URL, value.trim()).apply()

    var icalLastSyncTimestamp: Long
        get() = prefs.getLong(KEY_LAST_SYNC_TS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_SYNC_TS, value).apply()

    var icalLastSyncError: String
        get() = prefs.getString(KEY_LAST_SYNC_ERROR, "") ?: ""
        set(value) = prefs.edit().putString(KEY_LAST_SYNC_ERROR, value).apply()

    fun serializeEventsToJsonArray(events: List<CalendarEvent>): JSONArray {
        val arr = JSONArray()
        for (ev in events) {
            val obj = JSONObject().apply {
                put("uid", ev.uid)
                put("title", ev.title)
                put("description", ev.description)
                put("location", ev.location)
                put("startMillis", ev.startMillis)
                put("endMillis", ev.endMillis)
                put("isAllDay", ev.isAllDay)
                put("isHoliday", ev.isHoliday)
                put("sourceLabel", ev.sourceLabel)
                put("sourceId", ev.sourceId)
                put("colorHex", ev.colorHex)
            }
            arr.put(obj)
        }
        return arr
    }

    fun parseEventsFromJsonArray(arr: JSONArray): List<CalendarEvent> {
        val list = mutableListOf<CalendarEvent>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                CalendarEvent(
                    uid = obj.optString("uid", ""),
                    title = obj.optString("title", ""),
                    description = obj.optString("description", ""),
                    location = obj.optString("location", ""),
                    startMillis = obj.optLong("startMillis", 0L),
                    endMillis = obj.optLong("endMillis", 0L),
                    isAllDay = obj.optBoolean("isAllDay", false),
                    isHoliday = obj.optBoolean("isHoliday", false),
                    sourceLabel = obj.optString("sourceLabel", "學校行事曆"),
                    sourceId = obj.optString("sourceId", ""),
                    colorHex = obj.optLong("colorHex", ICalSubscription.DEFAULT_COLOR_HEX)
                )
            )
        }
        return list.sortedBy { it.startMillis }
    }

    /**
     * Automatically migrates a legacy single `ical_subscription_url` into the V4.1.6+
     * multi-subscription store so existing users keep their calendar seamlessly.
     */
    fun getSubscriptions(): List<ICalSubscription> {
        val raw = prefs.getString(KEY_SUBSCRIPTIONS_JSON, null)
        if (raw == null) {
            val legacyUrl = (prefs.getString(KEY_LEGACY_URL, "") ?: "").trim()
            if (legacyUrl.isNotBlank()) {
                val legacyEvents = readFlatCachedEvents().map {
                    it.copy(
                        sourceId = LEGACY_SUB_ID,
                        sourceLabel = it.sourceLabel.ifBlank { "學校行事曆" },
                        colorHex = ICalSubscription.DEFAULT_COLOR_HEX
                    )
                }
                val migrated = listOf(
                    ICalSubscription(
                        id = LEGACY_SUB_ID,
                        name = "學校行事曆",
                        url = legacyUrl,
                        colorHex = ICalSubscription.DEFAULT_COLOR_HEX,
                        isEnabled = true,
                        lastSyncTimestamp = icalLastSyncTimestamp,
                        lastSyncError = icalLastSyncError,
                        eventCount = legacyEvents.size
                    )
                )
                saveEventsForSubscription(LEGACY_SUB_ID, legacyEvents)
                saveSubscriptions(migrated)
                return migrated
            }
            return emptyList()
        }

        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ICalSubscription>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").ifBlank { "sub_$i" }
                val url = obj.optString("url", "").trim()
                if (url.isBlank()) continue
                list.add(
                    ICalSubscription(
                        id = id,
                        name = obj.optString("name", "學校行事曆").ifBlank { "學校行事曆" },
                        url = url,
                        colorHex = obj.optLong("colorHex", ICalSubscription.DEFAULT_COLOR_HEX),
                        isEnabled = obj.optBoolean("isEnabled", true),
                        lastSyncTimestamp = obj.optLong("lastSyncTimestamp", 0L),
                        lastSyncError = obj.optString("lastSyncError", ""),
                        eventCount = obj.optInt("eventCount", 0)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSubscriptions(subscriptions: List<ICalSubscription>) {
        try {
            val arr = JSONArray()
            for (sub in subscriptions) {
                arr.put(
                    JSONObject().apply {
                        put("id", sub.id)
                        put("name", sub.name.trim().ifBlank { "未命名日曆" })
                        put("url", sub.url.trim())
                        put("colorHex", sub.colorHex)
                        put("isEnabled", sub.isEnabled)
                        put("lastSyncTimestamp", sub.lastSyncTimestamp)
                        put("lastSyncError", sub.lastSyncError)
                        put("eventCount", sub.eventCount)
                    }
                )
            }
            val firstUrl = subscriptions.firstOrNull { it.isEnabled }?.url
                ?: subscriptions.firstOrNull()?.url
                ?: ""
            prefs.edit()
                .putString(KEY_SUBSCRIPTIONS_JSON, arr.toString())
                .putString(KEY_LEGACY_URL, firstUrl)
                .apply()
        } catch (_: Exception) {}
    }

    fun readEventsBySubscriptionMap(): MutableMap<String, List<CalendarEvent>> {
        val raw = prefs.getString(KEY_EVENTS_BY_SUB_JSON, "{}") ?: "{}"
        val map = mutableMapOf<String, List<CalendarEvent>>()
        try {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val arr = root.optJSONArray(id) ?: continue
                map[id] = parseEventsFromJsonArray(arr)
            }
        } catch (_: Exception) {}
        return map
    }

    fun writeEventsBySubscriptionMap(map: Map<String, List<CalendarEvent>>) {
        try {
            val root = JSONObject()
            for ((id, evs) in map) {
                root.put(id, serializeEventsToJsonArray(evs))
            }
            prefs.edit().putString(KEY_EVENTS_BY_SUB_JSON, root.toString()).apply()
        } catch (_: Exception) {}
    }

    fun saveEventsForSubscription(subId: String, events: List<CalendarEvent>) {
        val map = readEventsBySubscriptionMap()
        map[subId] = events
        writeEventsBySubscriptionMap(map)
    }

    fun rebuildMergedActiveEvents(subscriptions: List<ICalSubscription> = getSubscriptions()): List<CalendarEvent> {
        val map = readEventsBySubscriptionMap()
        val merged = mutableListOf<CalendarEvent>()
        for (sub in subscriptions) {
            if (!sub.isEnabled) continue
            val subEvents = map[sub.id].orEmpty().map {
                it.copy(
                    sourceId = sub.id,
                    sourceLabel = sub.name,
                    colorHex = sub.colorHex
                )
            }
            merged.addAll(subEvents)
        }
        val sorted = merged.sortedBy { it.startMillis }
        saveFlatCachedEvents(sorted)
        return sorted
    }

    fun upsertSubscription(subscription: ICalSubscription): List<ICalSubscription> {
        val current = getSubscriptions().toMutableList()
        val idx = current.indexOfFirst { it.id == subscription.id }
        val normalized = subscription.copy(
            name = subscription.name.trim().ifBlank { "學校行事曆" },
            url = subscription.url.trim()
        )
        if (idx >= 0) {
            val prev = current[idx]
            val urlChanged = !prev.url.equals(normalized.url, ignoreCase = true)
            current[idx] = normalized.copy(
                lastSyncTimestamp = if (urlChanged) 0L else prev.lastSyncTimestamp,
                lastSyncError = if (urlChanged) "" else prev.lastSyncError,
                eventCount = if (urlChanged) 0 else prev.eventCount
            )
            if (urlChanged) {
                val map = readEventsBySubscriptionMap()
                map.remove(normalized.id)
                writeEventsBySubscriptionMap(map)
            }
        } else {
            current.add(normalized)
        }
        saveSubscriptions(current)
        rebuildMergedActiveEvents(current)
        return current
    }

    fun deleteSubscription(subId: String): List<ICalSubscription> {
        val updated = getSubscriptions().filterNot { it.id == subId }
        val map = readEventsBySubscriptionMap()
        map.remove(subId)
        writeEventsBySubscriptionMap(map)
        saveSubscriptions(updated)
        rebuildMergedActiveEvents(updated)
        if (updated.isEmpty()) {
            prefs.edit().putBoolean("calendar_auto_sync_enabled", false).apply()
        }
        return updated
    }

    fun toggleSubscriptionEnabled(subId: String, enabled: Boolean): List<ICalSubscription> {
        val updated = getSubscriptions().map {
            if (it.id == subId) it.copy(isEnabled = enabled) else it
        }
        saveSubscriptions(updated)
        rebuildMergedActiveEvents(updated)
        return updated
    }

    fun saveFlatCachedEvents(events: List<CalendarEvent>) {
        try {
            prefs.edit().putString(KEY_FLAT_CACHED_EVENTS_JSON, serializeEventsToJsonArray(events).toString()).apply()
        } catch (_: Exception) {}
    }

    fun readFlatCachedEvents(): List<CalendarEvent> {
        val json = prefs.getString(KEY_FLAT_CACHED_EVENTS_JSON, "[]") ?: "[]"
        return try {
            parseEventsFromJsonArray(JSONArray(json))
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        private const val LEGACY_SUB_ID = "legacy_default"
        private const val KEY_LEGACY_URL = "ical_subscription_url"
        private const val KEY_SUBSCRIPTIONS_JSON = "ical_subscriptions_json"
        private const val KEY_EVENTS_BY_SUB_JSON = "ical_events_by_sub_json"
        private const val KEY_FLAT_CACHED_EVENTS_JSON = "ical_cached_events_json"
        private const val KEY_LAST_SYNC_TS = "ical_last_sync_timestamp"
        private const val KEY_LAST_SYNC_ERROR = "ical_last_sync_error"
    }
}
