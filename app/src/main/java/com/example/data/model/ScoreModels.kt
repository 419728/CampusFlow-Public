package com.example.data.model

data class SemesterInfo(
    val stdSemeId: String,
    val syear: Int,
    val seme: Int,
    val grade: Int
) {
    val displayName: String
        get() = "${syear}學年度 第${seme}學期 (高${grade})"
}

data class ExamItem(
    val itemId: String,
    val year: Int,
    val semester: Int,
    val examName: String
)

data class ScoreBucket(
    val key: String,
    val label: String,
    val count: Int,
    val minScore: Double,
    val maxScore: Double
)

data class ScoreDistribution(
    val t95: Int = 0, // 100 ~ 95
    val t90: Int = 0, // 94 ~ 90
    val t85: Int = 0, // 89 ~ 85
    val t80: Int = 0, // 84 ~ 80
    val t75: Int = 0, // 79 ~ 75
    val t70: Int = 0, // 74 ~ 70
    val t65: Int = 0, // 69 ~ 65
    val t60: Int = 0, // 64 ~ 60
    val t55: Int = 0, // 59 ~ 55
    val t50: Int = 0, // 54 ~ 50
    val t45: Int = 0, // 49 ~ 45
    val t40: Int = 0, // 44 ~ 40
    val t35: Int = 0, // 39 ~ 35
    val t30: Int = 0, // 34 ~ 30
    val t25: Int = 0, // 29 ~ 25
    val t20: Int = 0, // 24 ~ 20
    val t0: Int = 0   // 19 ~ 0
) {
    val totalCount: Int
        get() = t95 + t90 + t85 + t80 + t75 + t70 + t65 + t60 + t55 + t50 + t45 + t40 + t35 + t30 + t25 + t20 + t0

    val maxCount: Int
        get() = maxOf(t95, t90, t85, t80, t75, t70, t65, t60, t55, t50, t45, t40, t35, t30, t25, t20, t0)

    val buckets: List<ScoreBucket>
        get() = listOf(
            ScoreBucket("t95", "100~95", t95, 95.0, 100.0),
            ScoreBucket("t90", "94~90", t90, 90.0, 94.99),
            ScoreBucket("t85", "89~85", t85, 85.0, 89.99),
            ScoreBucket("t80", "84~80", t80, 80.0, 84.99),
            ScoreBucket("t75", "79~75", t75, 75.0, 79.99),
            ScoreBucket("t70", "74~70", t70, 70.0, 74.99),
            ScoreBucket("t65", "69~65", t65, 65.0, 69.99),
            ScoreBucket("t60", "64~60", t60, 60.0, 64.99),
            ScoreBucket("t55", "59~55", t55, 55.0, 59.99),
            ScoreBucket("t50", "54~50", t50, 50.0, 54.99),
            ScoreBucket("t45", "49~45", t45, 45.0, 49.99),
            ScoreBucket("t40", "44~40", t40, 40.0, 44.99),
            ScoreBucket("t35", "39~35", t35, 35.0, 39.99),
            ScoreBucket("t30", "34~30", t30, 30.0, 34.99),
            ScoreBucket("t25", "29~25", t25, 25.0, 29.99),
            ScoreBucket("t20", "24~20", t20, 20.0, 24.99),
            ScoreBucket("t0", "19~0", t0, 0.0, 19.99)
        )

    fun findBucketForScore(score: Double?): ScoreBucket? {
        if (score == null || !score.isFinite()) return null
        if (score >= 100.0) return buckets.first()
        if (score < 0.0) return buckets.last()
        return buckets.firstOrNull { score >= it.minScore && score <= it.maxScore }
            ?: buckets.firstOrNull { score >= it.minScore }
            ?: buckets.last()
    }
}

data class SubjectDetailStat(
    val classAverage: String = "",       // yl (班平均)
    val classHighMark: String = "",      // yh (班高標)
    val passRate: String = "",           // passRate (及格比例，如 0.85 或 85.0%)
    val standardDeviation: String = "",  // sd (標準差)
    val percentileRank: String = "",     // scorePg (年百分)
    val distribution: ScoreDistribution = ScoreDistribution()
) {
    val hasDetails: Boolean
        get() = classHighMark.isNotBlank() || standardDeviation.isNotBlank() || passRate.isNotBlank() || distribution.totalCount > 0

    val numericClassAverage: Double?
        get() = classAverage.trim().toDoubleOrNull()
    val numericClassHighMark: Double?
        get() = classHighMark.trim().toDoubleOrNull()
    val numericStandardDeviation: Double?
        get() = standardDeviation.trim().toDoubleOrNull()
    val formattedPassRate: String
        get() {
            if (passRate.isBlank()) return "--"
            val num = passRate.toDoubleOrNull()
            return if (num != null && num.isFinite()) {
                val percent = if (num <= 1.0) num * 100.0 else num
                "${kotlin.math.round(percent).toInt()}%"
            } else {
                passRate
            }
        }
}

data class SubjectScore(
    val subject: String,
    val examName: String = "",
    val score: String,
    val classAverage: String = "",
    val isParticipated: String = "",
    val credits: String = "",
    val detailStat: SubjectDetailStat? = null
) {
    val isScorePublished: Boolean
        get() = score.isNotBlank() && score.trim().lowercase() != "null" && score.trim() != "--"
    val displayScore: String
        get() = if (isScorePublished) score.trim() else "未公佈"
    val numericScore: Double?
        get() = if (isScorePublished) score.trim().toDoubleOrNull() else null
    val numericClassAverage: Double?
        get() = (detailStat?.numericClassAverage) ?: classAverage.trim().toDoubleOrNull()
    val isPassing: Boolean
        get() = (numericScore ?: 0.0) >= 60.0
    val deltaFromAverage: Double?
        get() = if (numericScore != null && numericClassAverage != null) numericScore!! - numericClassAverage!! else null
}

data class ExamStats(
    val classRank: String = "",
    val classCount: String = "",
    val groupRank: String = "",
    val groupCount: String = "",
    val allRank: String = "",
    val allCount: String = "",
    val scoreSum: String = "",
    val average: String = ""
) {
    val isAvailable: Boolean
        get() = classRank.isNotBlank() || scoreSum.isNotBlank() || average.isNotBlank()
}

data class SubjectTermScore(
    val subject: String,
    val courseType: String = "",
    val credits: String = "",
    val isPass: Boolean = true,
    val score: String = "",
    val scoreOriginal: String = "",
    val scoreExamed: String = "",
    val scoreRetake: String = "",
    val classAverage: String = "",
    val classRank: String = "",
    val groupRank: String = "",
    val allRank: String = "",
    val classHighMark: String = "",
    val passRate: String = "",
    val standardDeviation: String = "",
    val percentileRank: String = "",
    val distribution: ScoreDistribution = ScoreDistribution()
) {
    val isScorePublished: Boolean
        get() = score.isNotBlank() && score.trim().lowercase() != "null" && score.trim() != "--"
    val displayScore: String
        get() = if (isScorePublished) score.trim() else "未公佈"
    val numericScore: Double?
        get() = if (isScorePublished) score.trim().toDoubleOrNull() else null
    val numericClassAverage: Double?
        get() = classAverage.trim().toDoubleOrNull()
    val isPassing: Boolean
        get() = (numericScore ?: 0.0) >= 60.0
    val deltaFromAverage: Double?
        get() = if (numericScore != null && numericClassAverage != null) numericScore!! - numericClassAverage!! else null

    val detailStat: SubjectDetailStat
        get() = SubjectDetailStat(
            classAverage = classAverage,
            classHighMark = classHighMark,
            passRate = passRate,
            standardDeviation = standardDeviation,
            percentileRank = percentileRank,
            distribution = distribution
        )
}

data class TermRanking(
    val classRank: String = "",
    val groupRank: String = "",
    val allRank: String = ""
)

data class GraduationCreditItem(
    val typeName: String,
    val requiredCredits: String,
    val observedCredits: String
)

data class FullExamData(
    val exam: ExamItem,
    val stats: ExamStats,
    val subjects: List<SubjectScore>
)
