package com.example.data.repository

import android.content.SharedPreferences
import com.example.data.model.ExamSubjectRankSnapshot
import com.example.data.model.SchoolDistributionSyncMode
import com.example.data.model.SubjectRankDefaults
import com.example.data.model.SubjectRankEntry
import com.example.util.ExamReportRequestOptions
import org.json.JSONArray
import org.json.JSONObject

/**
 * Domain Store for A0452R1 midterm exam report CSV subject-rank analysis.
 *
 * Promoted to an official feature in V4.2.0:
 * - [isEnabled] = always true (no Beta switch required)
 * - [syncMode] = [SchoolDistributionSyncMode.MANUAL_ONLY]
 * - [requestOptions] = [SubjectRankDefaults.defaultRequestOptions] (opt=2, stat=1, clsType=1, chk3=true, others off)
 */
class SubjectRankStore(
    private val prefs: SharedPreferences
) {
    var isEnabled: Boolean
        get() = true
        set(_) {
            // Kept as no-op for source/upgrade compatibility; always enabled as official feature.
        }

    var syncMode: SchoolDistributionSyncMode
        get() = SchoolDistributionSyncMode.fromKey(
            prefs.getString(KEY_SYNC_MODE, SchoolDistributionSyncMode.MANUAL_ONLY.key)
        )
        set(value) {
            prefs.edit().putString(KEY_SYNC_MODE, value.key).apply()
        }

    var requestOptions: ExamReportRequestOptions
        get() {
            val raw = prefs.getString(KEY_OPTIONS_JSON, null)
                ?: return SubjectRankDefaults.defaultRequestOptions()
            return try {
                val obj = JSONObject(raw)
                val defaults = SubjectRankDefaults.defaultRequestOptions()
                ExamReportRequestOptions(
                    format = "CSV",
                    clsType = obj.optString("clsType", defaults.clsType).ifBlank { defaults.clsType },
                    nowSyse = obj.optString("nowSyse", defaults.nowSyse),
                    opt = obj.optString("opt", defaults.opt).ifBlank { defaults.opt },
                    stat = obj.optString("stat", defaults.stat).ifBlank { defaults.stat },
                    chk2 = obj.optBoolean("chk2", defaults.chk2),
                    chk1 = obj.optBoolean("chk1", defaults.chk1),
                    chk3 = obj.optBoolean("chk3", defaults.chk3),
                    orderG = obj.optBoolean("orderG", defaults.orderG),
                    ord = obj.optString("ord", defaults.ord),
                    rollBack = obj.optBoolean("rollBack", defaults.rollBack),
                    headSign = obj.optBoolean("headSign", defaults.headSign),
                    empName = obj.optBoolean("empName", defaults.empName),
                    typeM = obj.optBoolean("typeM", defaults.typeM)
                )
            } catch (_: Exception) {
                SubjectRankDefaults.defaultRequestOptions()
            }
        }
        set(value) {
            val obj = JSONObject().apply {
                put("clsType", value.clsType.trim().ifEmpty { "1" })
                put("nowSyse", value.nowSyse.trim())
                put("opt", value.opt.trim().ifEmpty { "2" })
                put("stat", value.stat.trim().ifEmpty { "1" })
                put("chk2", value.chk2)
                put("chk1", value.chk1)
                put("chk3", value.chk3)
                put("orderG", value.orderG)
                put("ord", value.ord.trim())
                put("rollBack", value.rollBack)
                put("headSign", value.headSign)
                put("empName", value.empName)
                put("typeM", value.typeM)
            }
            prefs.edit().putString(KEY_OPTIONS_JSON, obj.toString()).apply()
        }

    fun resetRequestOptions() {
        prefs.edit().remove(KEY_OPTIONS_JSON).apply()
    }

    fun getSnapshot(stdSemeId: String, itemId: String): ExamSubjectRankSnapshot? {
        val key = ExamSubjectRankSnapshot.buildSnapshotKey(stdSemeId, itemId)
        return loadAllSnapshotsMap()[key]
    }

    fun saveSnapshot(snapshot: ExamSubjectRankSnapshot) {
        val map = loadAllSnapshotsMap().toMutableMap()
        map[snapshot.snapshotKey] = snapshot
        persistSnapshotsMap(map)
    }

    fun listSnapshots(): List<ExamSubjectRankSnapshot> {
        return loadAllSnapshotsMap().values.sortedByDescending { it.fetchedAtMillis }
    }

    fun getCachedSnapshotCount(): Int = loadAllSnapshotsMap().size

    fun clearAllSnapshots() {
        prefs.edit().remove(KEY_SNAPSHOTS_JSON).apply()
    }

    private fun loadAllSnapshotsMap(): Map<String, ExamSubjectRankSnapshot> {
        val raw = prefs.getString(KEY_SNAPSHOTS_JSON, null) ?: return emptyMap()
        if (raw.isBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, ExamSubjectRankSnapshot>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                parseSnapshot(obj)?.let { snapshot ->
                    result[snapshot.snapshotKey] = snapshot
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistSnapshotsMap(map: Map<String, ExamSubjectRankSnapshot>) {
        val bounded = map.values
            .sortedByDescending { it.fetchedAtMillis }
            .take(MAX_CACHED_EXAMS)
        val root = JSONObject()
        for (snapshot in bounded) {
            root.put(snapshot.snapshotKey, serializeSnapshot(snapshot))
        }
        prefs.edit().putString(KEY_SNAPSHOTS_JSON, root.toString()).apply()
    }

    private fun serializeSnapshot(snapshot: ExamSubjectRankSnapshot): JSONObject {
        val subjectsArray = JSONArray()
        for (item in snapshot.subjects) {
            subjectsArray.put(
                JSONObject().apply {
                    put("subjectName", item.subjectName)
                    put("score", item.score)
                    put("credits", item.credits)
                    put("rank", item.rank)
                }
            )
        }
        return JSONObject().apply {
            put("stdSemeId", snapshot.stdSemeId)
            put("itemId", snapshot.itemId)
            put("syear", snapshot.syear)
            put("seme", snapshot.seme)
            put("examName", snapshot.examName)
            put("statCode", snapshot.statCode)
            put("statLabel", snapshot.statLabel)
            put("optCode", snapshot.optCode)
            put("clsTypeCode", snapshot.clsTypeCode)
            put("reportTitle", snapshot.reportTitle)
            put("fetchedAtMillis", snapshot.fetchedAtMillis)
            put("subjects", subjectsArray)
        }
    }

    private fun parseSnapshot(obj: JSONObject): ExamSubjectRankSnapshot? {
        val stdSemeId = obj.optString("stdSemeId", "").trim()
        val itemId = obj.optString("itemId", "").trim()
        if (stdSemeId.isEmpty() || itemId.isEmpty()) return null

        val subjectsArray = obj.optJSONArray("subjects") ?: JSONArray()
        val subjects = mutableListOf<SubjectRankEntry>()
        for (i in 0 until subjectsArray.length()) {
            val item = subjectsArray.optJSONObject(i) ?: continue
            val name = item.optString("subjectName", "").trim()
            val rank = item.optString("rank", "").trim()
            if (name.isEmpty() || rank.isEmpty()) continue
            subjects.add(
                SubjectRankEntry(
                    subjectName = name,
                    score = item.optString("score", ""),
                    credits = item.optString("credits", ""),
                    rank = rank
                )
            )
        }

        val statCode = obj.optString("statCode", "1").trim().ifEmpty { "1" }
        return ExamSubjectRankSnapshot(
            stdSemeId = stdSemeId,
            itemId = itemId,
            syear = obj.optInt("syear", 0),
            seme = obj.optInt("seme", 0),
            examName = obj.optString("examName", ""),
            statCode = statCode,
            statLabel = obj.optString("statLabel", SubjectRankDefaults.resolveStatRankLabel(statCode)),
            optCode = obj.optString("optCode", "2"),
            clsTypeCode = obj.optString("clsTypeCode", "1"),
            reportTitle = obj.optString("reportTitle", ""),
            fetchedAtMillis = obj.optLong("fetchedAtMillis", 0L),
            subjects = subjects
        )
    }

    companion object {
        private const val MAX_CACHED_EXAMS = 30
        private const val KEY_ENABLED = "subject_rank_beta_enabled"
        private const val KEY_SYNC_MODE = "subject_rank_sync_mode"
        private const val KEY_OPTIONS_JSON = "subject_rank_request_options_json"
        private const val KEY_SNAPSHOTS_JSON = "subject_rank_snapshots_json"
    }
}
