package com.example.util

import com.example.data.model.ExamStats
import com.example.data.model.SubjectScore
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Result of preliminary live score calculation when official exam settlement
 * (`ExamStats.average` / `ExamStats.scoreSum`) has not been published yet.
 */
data class LiveExamScoreEstimate(
    val totalScore: Double,
    val average: Double,
    val publishedSubjectCount: Int,
    val totalSubjectCount: Int,
    val countedSubjectCount: Int,
    val countedCredits: Double,
    val isWeightedRequested: Boolean,
    val isWeightedUsed: Boolean,
    val fellBackToUnweighted: Boolean
) {
    val formattedAverage: String
        get() = formatCleanDecimal(average, maxDecimals = 2)

    val formattedTotalScore: String
        get() = formatCleanDecimal(totalScore, maxDecimals = 2)

    val formattedCredits: String
        get() = formatCleanDecimal(countedCredits, maxDecimals = 1)

    val modeTitleAverage: String
        get() = if (isWeightedUsed) "即時加權平均" else "即時平均（不加權）"

    val modeTitleTotal: String
        get() = if (isWeightedUsed) "即時加權總分" else "即時總分（不加權）"

    val statusCaption: String
        get() = when {
            fellBackToUnweighted ->
                "缺少有效學分數，暫以不加權估算（$publishedSubjectCount/$totalSubjectCount 科已公佈）"
            isWeightedUsed ->
                "已計入 $formattedCredits 學分（$countedSubjectCount/$totalSubjectCount 科）· 尚未完全結算"
            else ->
                "已計入 $countedSubjectCount/$totalSubjectCount 科（不加權）· 尚未完全結算"
        }

    companion object {
        fun formatCleanDecimal(value: Double, maxDecimals: Int = 2): String {
            if (!value.isFinite()) return "--"
            val bd = BigDecimal.valueOf(value)
                .setScale(maxDecimals, RoundingMode.HALF_UP)
                .stripTrailingZeros()
            return if (bd.compareTo(BigDecimal.ZERO) == 0) {
                "0"
            } else {
                bd.toPlainString()
            }
        }
    }
}

/**
 * Stateless calculator for live preliminary (weighted / unweighted) exam totals & averages.
 * Only activates when official school stats have NOT finalized both `average` and `scoreSum`,
 * ensuring finalized official scores are never overridden.
 */
object LiveExamScoreCalculator {

    fun isOfficialScoreFinalized(stats: ExamStats?): Boolean {
        if (stats == null) return false
        val avgNum = stats.average.trim().toDoubleOrNull()
        val sumNum = stats.scoreSum.trim().toDoubleOrNull()
        return avgNum != null && avgNum.isFinite() && sumNum != null && sumNum.isFinite()
    }

    /**
     * Computes a [LiveExamScoreEstimate] if official stats are not yet finalized and at least
     * one subject has a valid published numeric score. Returns `null` when official stats are
     * already finalized or when no numeric scores are published yet.
     */
    fun calculateIfUnsettled(
        stats: ExamStats?,
        subjects: List<SubjectScore>,
        useWeighted: Boolean
    ): LiveExamScoreEstimate? {
        if (isOfficialScoreFinalized(stats)) return null

        val published = subjects.filter { s ->
            val n = s.numericScore
            n != null && n.isFinite()
        }
        if (published.isEmpty()) return null

        if (useWeighted) {
            val weightedPairs = published.mapNotNull { s ->
                val score = s.numericScore ?: return@mapNotNull null
                val credit = s.credits.trim().toDoubleOrNull()
                if (credit != null && credit.isFinite() && credit > 0.0) {
                    Pair(score, credit)
                } else {
                    null
                }
            }
            if (weightedPairs.isNotEmpty()) {
                val totalCredits = weightedPairs.sumOf { it.second }
                val weightedSum = weightedPairs.sumOf { it.first * it.second }
                val weightedAvg = weightedSum / totalCredits
                return LiveExamScoreEstimate(
                    totalScore = weightedSum,
                    average = weightedAvg,
                    publishedSubjectCount = published.size,
                    totalSubjectCount = subjects.size,
                    countedSubjectCount = weightedPairs.size,
                    countedCredits = totalCredits,
                    isWeightedRequested = true,
                    isWeightedUsed = true,
                    fellBackToUnweighted = false
                )
            }
            // Fallback when no valid positive credits are provided yet
            val sum = published.sumOf { it.numericScore!! }
            val avg = sum / published.size
            return LiveExamScoreEstimate(
                totalScore = sum,
                average = avg,
                publishedSubjectCount = published.size,
                totalSubjectCount = subjects.size,
                countedSubjectCount = published.size,
                countedCredits = 0.0,
                isWeightedRequested = true,
                isWeightedUsed = false,
                fellBackToUnweighted = true
            )
        }

        val sum = published.sumOf { it.numericScore!! }
        val avg = sum / published.size
        return LiveExamScoreEstimate(
            totalScore = sum,
            average = avg,
            publishedSubjectCount = published.size,
            totalSubjectCount = subjects.size,
            countedSubjectCount = published.size,
            countedCredits = 0.0,
            isWeightedRequested = false,
            isWeightedUsed = false,
            fellBackToUnweighted = false
        )
    }
}
