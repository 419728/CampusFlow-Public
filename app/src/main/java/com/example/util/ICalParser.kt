package com.example.util

import com.example.data.model.CalendarEvent
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Pure Kotlin RFC 5545 iCalendar (.ics) parser supporting line unfolding,
 * all-day DATE values, UTC/local/TZID timestamps, escaped characters,
 * webcal:// URL normalization, and holiday keyword detection.
 */
object ICalParser {

    private val taipeiZone: TimeZone = TimeZone.getTimeZone("Asia/Taipei")

    fun normalizeICalUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return when {
            trimmed.startsWith("webcal://", ignoreCase = true) -> "https://" + trimmed.substring(9)
            trimmed.startsWith("webcals://", ignoreCase = true) -> "https://" + trimmed.substring(10)
            else -> trimmed
        }
    }

    fun parse(icsContent: String, sourceLabel: String = "學校行事曆"): List<CalendarEvent> {
        if (icsContent.isBlank()) return emptyList()

        // 1. Normalize line endings and unfold RFC 5545 folded lines (CRLF + space/tab)
        val normalized = icsContent
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("\n[ \t]"), "")

        val lines = normalized.split("\n")
        val events = mutableListOf<CalendarEvent>()

        var inEvent = false
        var uid = ""
        var summary = ""
        var description = ""
        var location = ""
        var dtStartRaw = ""
        var dtStartParams = ""
        var dtEndRaw = ""
        var dtEndParams = ""

        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            if (line.equals("BEGIN:VEVENT", ignoreCase = true)) {
                inEvent = true
                uid = ""
                summary = ""
                description = ""
                location = ""
                dtStartRaw = ""
                dtStartParams = ""
                dtEndRaw = ""
                dtEndParams = ""
                continue
            }
            if (line.equals("END:VEVENT", ignoreCase = true)) {
                if (inEvent && dtStartRaw.isNotBlank()) {
                    val (startMillis, isAllDayStart) = parseICalDateTime(dtStartRaw, dtStartParams)
                    if (startMillis != null) {
                        var endMillis = if (dtEndRaw.isNotBlank()) {
                            parseICalDateTime(dtEndRaw, dtEndParams).first ?: startMillis
                        } else {
                            if (isAllDayStart) startMillis + 86_400_000L - 1L else startMillis + 3_600_000L
                        }

                        // RFC 5545 specifies DTEND for VALUE=DATE is exclusive (next midnight).
                        // Convert to inclusive day end so 1-day all-day events don't bleed into the next day.
                        if (isAllDayStart && dtEndRaw.isNotBlank() && endMillis > startMillis) {
                            endMillis -= 1L
                        }
                        if (endMillis < startMillis) {
                            endMillis = startMillis
                        }

                        val cleanTitle = unescapeText(summary).ifBlank { "未命名活動" }
                        val cleanDesc = unescapeText(description)
                        val cleanLoc = unescapeText(location)
                        val isHoliday = TaiwanHolidayProvider.isHolidayKeywordText("$cleanTitle $cleanDesc")
                        val resolvedUid = uid.ifBlank { "${startMillis}_${cleanTitle.hashCode()}" }

                        events.add(
                            CalendarEvent(
                                uid = resolvedUid,
                                title = cleanTitle,
                                description = cleanDesc,
                                location = cleanLoc,
                                startMillis = startMillis,
                                endMillis = endMillis,
                                isAllDay = isAllDayStart,
                                isHoliday = isHoliday,
                                sourceLabel = sourceLabel
                            )
                        )
                    }
                }
                inEvent = false
                continue
            }

            if (!inEvent) continue

            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue

            val propWithParams = line.substring(0, colonIdx)
            val value = line.substring(colonIdx + 1)

            val semiIdx = propWithParams.indexOf(';')
            val propName = (if (semiIdx > 0) propWithParams.substring(0, semiIdx) else propWithParams)
                .uppercase(Locale.US)
            val params = if (semiIdx > 0) propWithParams.substring(semiIdx + 1) else ""

            when (propName) {
                "UID" -> uid = value.trim()
                "SUMMARY" -> summary = value.trim()
                "DESCRIPTION" -> description = value.trim()
                "LOCATION" -> location = value.trim()
                "DTSTART" -> {
                    dtStartRaw = value.trim()
                    dtStartParams = params
                }
                "DTEND" -> {
                    dtEndRaw = value.trim()
                    dtEndParams = params
                }
            }
        }

        return events.sortedBy { it.startMillis }
    }

    private fun parseICalDateTime(value: String, params: String): Pair<Long?, Boolean> {
        val clean = value.trim()
        val isDateOnly = params.contains("VALUE=DATE", ignoreCase = true) ||
            (clean.length == 8 && clean.all { it.isDigit() })

        if (isDateOnly && clean.length >= 8) {
            val sdf = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
                timeZone = taipeiZone
            }
            val parsed = try {
                sdf.parse(clean.substring(0, 8))
            } catch (_: Exception) {
                null
            }
            return Pair(parsed?.time, true)
        }

        val tzId = Regex("TZID=([^;:]+)", RegexOption.IGNORE_CASE)
            .find(params)?.groupValues?.getOrNull(1)

        if (clean.endsWith("Z", ignoreCase = true)) {
            val noZ = clean.dropLast(1)
            val pattern = if (noZ.length >= 15) "yyyyMMdd'T'HHmmss" else "yyyyMMdd'T'HHmm"
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = try {
                sdf.parse(noZ)
            } catch (_: Exception) {
                null
            }
            return Pair(parsed?.time, false)
        }

        if (clean.contains("T")) {
            val pattern = if (clean.length >= 15) "yyyyMMdd'T'HHmmss" else "yyyyMMdd'T'HHmm"
            val resolvedZone = if (!tzId.isNullOrBlank()) {
                TimeZone.getTimeZone(tzId)
            } else {
                taipeiZone
            }
            val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = resolvedZone
            }
            val parsed = try {
                sdf.parse(clean)
            } catch (_: Exception) {
                null
            }
            return Pair(parsed?.time, false)
        }

        return Pair(null, false)
    }

    private fun unescapeText(raw: String): String {
        if ('\\' !in raw) return raw.trim()
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    'n', 'N' -> sb.append('\n')
                    ',' -> sb.append(',')
                    ';' -> sb.append(';')
                    '\\' -> sb.append('\\')
                    else -> sb.append(ch).append(next)
                }
                i += 2
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString().trim()
    }
}
