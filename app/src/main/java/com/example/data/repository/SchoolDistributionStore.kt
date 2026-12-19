package com.example.data.repository

import android.content.SharedPreferences
import com.example.data.model.ExamSchoolDistributionSnapshot
import com.example.data.model.SchoolDistributionSyncMode
import com.example.data.model.SchoolScoreDistribution
import com.example.data.model.SchoolSubjectDistribution
import org.json.JSONArray
import org.json.JSONObject

/**
 * Domain Store for A0457R1 midterm school/group distribution analysis settings and per-exam
 * cached snapshots.
 *
 * Delegated by [ScoreRepository]. Defaults strictly to [SchoolDistributionSyncMode.MANUAL_ONLY]
 * and `dept = "0"` (0.不分類組).
 */
class SchoolDistributionStore(
    private val prefs: SharedPreferences
) {
    /**
     * Promoted to an official feature in V4.2.0: always enabled without a Beta toggle.
     * Sync timing remains governed by [syncMode] (strictly defaulting to MANUAL_ONLY).
     */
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

    var defaultDeptCode: String
        get() = (prefs.getString(KEY_DEFAULT_DEPT_CODE, DEFAULT_DEPT_CODE) ?: DEFAULT_DEPT_CODE)
            .trim()
            .ifEmpty { DEFAULT_DEPT_CODE }
        set(value) {
            val clean = value.trim().ifEmpty { DEFAULT_DEPT_CODE }
            prefs.edit().putString(KEY_DEFAULT_DEPT_CODE, clean).apply()
        }

    fun getSnapshot(stdSemeId: String, itemId: String): ExamSchoolDistributionSnapshot? {
        val key = ExamSchoolDistributionSnapshot.buildSnapshotKey(stdSemeId, itemId)
        val all = loadAllSnapshotsMap()
        return all[key]
    }

    fun saveSnapshot(snapshot: ExamSchoolDistributionSnapshot) {
        val map = loadAllSnapshotsMap().toMutableMap()
        map[snapshot.snapshotKey] = snapshot
        persistSnapshotsMap(map)
    }

    fun removeSnapshot(stdSemeId: String, itemId: String) {
        val key = ExamSchoolDistributionSnapshot.buildSnapshotKey(stdSemeId, itemId)
        val map = loadAllSnapshotsMap().toMutableMap()
        if (map.remove(key) != null) {
            persistSnapshotsMap(map)
        }
    }

    fun listSnapshots(): List<ExamSchoolDistributionSnapshot> {
        return loadAllSnapshotsMap().values.sortedByDescending { it.fetchedAtMillis }
    }

    fun getCachedSnapshotCount(): Int = loadAllSnapshotsMap().size

    fun clearAllSnapshots() {
        prefs.edit().remove(KEY_SNAPSHOTS_JSON).apply()
    }

    private fun loadAllSnapshotsMap(): Map<String, ExamSchoolDistributionSnapshot> {
        val raw = prefs.getString(KEY_SNAPSHOTS_JSON, null) ?: return emptyMap()
        if (raw.isBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, ExamSchoolDistributionSnapshot>()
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

    private fun persistSnapshotsMap(map: Map<String, ExamSchoolDistributionSnapshot>) {
        // Cap stored exam snapshots to prevent unbounded SharedPreferences growth
        val bounded = map.values
            .sortedByDescending { it.fetchedAtMillis }
            .take(MAX_CACHED_EXAMS)
        val root = JSONObject()
        for (snapshot in bounded) {
            root.put(snapshot.snapshotKey, serializeSnapshot(snapshot))
        }
        prefs.edit().putString(KEY_SNAPSHOTS_JSON, root.toString()).apply()
    }

    private fun serializeSnapshot(snapshot: ExamSchoolDistributionSnapshot): JSONObject {
        val subjectsArray = JSONArray()
        for (subject in snapshot.subjects) {
            val d = subject.distribution
            subjectsArray.put(
                JSONObject().apply {
                    put("subjectName", subject.subjectName)
                    put("average", subject.average)
                    put("b100", d.b100)
                    put("b90", d.b90)
                    put("b80", d.b80)
                    put("b70", d.b70)
                    put("b60", d.b60)
                    put("b50", d.b50)
                    put("b40", d.b40)
                    put("b30", d.b30)
                    put("b20", d.b20)
                    put("b10", d.b10)
                    put("b0", d.b0)
                    put("reportedTotal", d.reportedTotal)
                }
            )
        }
        return JSONObject().apply {
            put("stdSemeId", snapshot.stdSemeId)
            put("itemId", snapshot.itemId)
            put("syear", snapshot.syear)
            put("seme", snapshot.seme)
            put("examName", snapshot.examName)
            put("deptCode", snapshot.deptCode)
            put("deptLabel", snapshot.deptLabel)
            put("reportTitle", snapshot.reportTitle)
            put("fetchedAtMillis", snapshot.fetchedAtMillis)
            put("subjects", subjectsArray)
        }
    }

    private fun parseSnapshot(obj: JSONObject): ExamSchoolDistributionSnapshot? {
        val stdSemeId = obj.optString("stdSemeId", "").trim()
        val itemId = obj.optString("itemId", "").trim()
        if (stdSemeId.isEmpty() || itemId.isEmpty()) return null

        val subjectsArray = obj.optJSONArray("subjects") ?: JSONArray()
        val subjects = mutableListOf<SchoolSubjectDistribution>()
        for (i in 0 until subjectsArray.length()) {
            val item = subjectsArray.optJSONObject(i) ?: continue
            val name = item.optString("subjectName", "").trim()
            if (name.isEmpty()) continue
            subjects.add(
                SchoolSubjectDistribution(
                    subjectName = name,
                    average = item.optString("average", ""),
                    distribution = SchoolScoreDistribution(
                        b100 = item.optInt("b100", 0),
                        b90 = item.optInt("b90", 0),
                        b80 = item.optInt("b80", 0),
                        b70 = item.optInt("b70", 0),
                        b60 = item.optInt("b60", 0),
                        b50 = item.optInt("b50", 0),
                        b40 = item.optInt("b40", 0),
                        b30 = item.optInt("b30", 0),
                        b20 = item.optInt("b20", 0),
                        b10 = item.optInt("b10", 0),
                        b0 = item.optInt("b0", 0),
                        reportedTotal = item.optInt("reportedTotal", 0)
                    )
                )
            )
        }

        val deptCode = obj.optString("deptCode", DEFAULT_DEPT_CODE).trim().ifEmpty { DEFAULT_DEPT_CODE }
        return ExamSchoolDistributionSnapshot(
            stdSemeId = stdSemeId,
            itemId = itemId,
            syear = obj.optInt("syear", 0),
            seme = obj.optInt("seme", 0),
            examName = obj.optString("examName", ""),
            deptCode = deptCode,
            deptLabel = obj.optString(
                "deptLabel",
                ExamSchoolDistributionSnapshot.resolveDeptLabel(deptCode)
            ),
            reportTitle = obj.optString("reportTitle", ""),
            fetchedAtMillis = obj.optLong("fetchedAtMillis", 0L),
            subjects = subjects
        )
    }

    companion object {
        const val DEFAULT_DEPT_CODE = "0"
        private const val MAX_CACHED_EXAMS = 30
        private const val KEY_ENABLED = "school_dist_beta_enabled"
        private const val KEY_SYNC_MODE = "school_dist_sync_mode"
        private const val KEY_DEFAULT_DEPT_CODE = "school_dist_default_dept_code"
        private const val KEY_SNAPSHOTS_JSON = "school_dist_snapshots_json"
    }
}
