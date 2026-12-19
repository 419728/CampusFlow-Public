package com.example.data.repository

import com.example.data.model.LatestPublishedExamSummary
import com.example.data.model.SemesterInfo
import org.json.JSONObject
import java.util.Locale

/**
 * V4.1.7 Domain Helper: Stateless exam score cache analytics separated from
 * [ScoreRepository] so official API data and future PDF transcript preliminary
 * statistics share a clean, unit-testable computation seam.
 */
object ExamScoreAnalyticsHelper {

    /**
     * Scans the serialized `cached_exam_details_map_json` store and returns the
     * newest exam that actually contains published numeric grades or average,
     * independent of whichever (possibly unpublished) exam the user last opened.
     */
    fun resolveLatestPublishedExamSummary(
        allExamDetailsMapJson: String,
        semesterMap: Map<String, SemesterInfo>
    ): LatestPublishedExamSummary? {
        return try {
            val rootObj = JSONObject(allExamDetailsMapJson)
            val keys = rootObj.keys()
            val candidates = mutableListOf<Triple<Long, LatestPublishedExamSummary, Boolean>>()

            while (keys.hasNext()) {
                val key = keys.next()
                val entry = rootObj.optJSONObject(key) ?: continue
                val examObj = entry.optJSONObject("exam") ?: continue
                val matchedSem = semesterMap.entries.find { (semId, _) -> key.startsWith("${semId}_") }?.value

                val eYr = examObj.optInt("year", 0)
                val eSem = examObj.optInt("semester", 0)
                val yr = if (eYr > 0) eYr else (matchedSem?.syear ?: 0)
                val sem = if (eSem > 0) eSem else (matchedSem?.seme ?: 0)
                val itemId = examObj.optString("itemId", "")
                val itemIndex = itemId.filter { it.isDigit() }.toIntOrNull() ?: 0
                val examName = examObj.optString("examName", "").trim()
                val isDaily = examName.contains("平時")

                val subjectsArr = entry.optJSONArray("subjects")
                val validScores = mutableListOf<Double>()
                if (subjectsArr != null) {
                    for (i in 0 until subjectsArr.length()) {
                        val sObj = subjectsArr.optJSONObject(i) ?: continue
                        val rawScore = sObj.optString("score", "").trim()
                        val numeric = rawScore.toDoubleOrNull()
                        if (numeric != null && numeric.isFinite() && numeric >= 0.0) {
                            validScores.add(numeric)
                        }
                    }
                }

                val statsAvgRaw = entry.optJSONObject("stats")?.optString("average", "")?.trim().orEmpty()
                val statsAvgNum = statsAvgRaw.toDoubleOrNull()
                val resolvedAverage: String? = when {
                    statsAvgNum != null && statsAvgNum.isFinite() && statsAvgNum > 0.0 -> statsAvgRaw
                    statsAvgNum != null && statsAvgNum == 0.0 && validScores.isNotEmpty() -> statsAvgRaw
                    validScores.isNotEmpty() -> String.format(Locale.US, "%.2f", validScores.average())
                    else -> null
                }

                if (resolvedAverage != null) {
                    val sortKey = (yr * 100000L) + (sem * 1000L) + itemIndex
                    candidates.add(
                        Triple(
                            sortKey,
                            LatestPublishedExamSummary(
                                average = resolvedAverage,
                                examName = examName,
                                year = yr,
                                semester = sem
                            ),
                            isDaily
                        )
                    )
                }
            }

            // Pick newest published exam; if same sortKey exists, prefer regular exam over 平時成績
            candidates
                .sortedWith(
                    compareByDescending<Triple<Long, LatestPublishedExamSummary, Boolean>> { it.first }
                        .thenBy { it.third }
                )
                .firstOrNull()
                ?.second
        } catch (_: Exception) {
            null
        }
    }
}
