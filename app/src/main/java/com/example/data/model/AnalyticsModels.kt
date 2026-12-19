package com.example.data.model

enum class AnalyticsMetricType(val label: String, val unit: String, val isRank: Boolean) {
    SCORE("分數走勢", "分", false),
    CLASS_RANK("班級排名", "名", true),
    GROUP_OR_ALL_RANK("組校排名", "名", true)
}

data class ExamTrendPoint(
    val examId: String,
    val examTitle: String,        // e.g. "第一次期中考" or "113學年度 第1學期 總評"
    val semesterTitle: String,    // e.g. "113-1"
    val semesterFullName: String = "", // e.g. "113學年度 第1學期"
    val isDailyGrade: Boolean = false, // True if "平時成績"
    val score: Double?,
    val classAverage: Double?,
    val classRank: Int?,
    val groupRank: Int?,
    val allRank: Int?,
    val timestampOrder: Long      // For chronological sorting
)

data class SubjectTrendData(
    val subjectName: String,
    val points: List<ExamTrendPoint>
) {
    val validScorePoints: List<ExamTrendPoint>
        get() = points.filter { it.score != null }

    val highestScore: Double?
        get() = validScorePoints.maxOfOrNull { it.score ?: 0.0 }

    val lowestScore: Double?
        get() = validScorePoints.minOfOrNull { it.score ?: 0.0 }

    val averageScore: Double?
        get() = if (validScorePoints.isNotEmpty()) {
            validScorePoints.sumOf { it.score ?: 0.0 } / validScorePoints.size
        } else null

    val latestGrowthDelta: Double?
        get() {
            if (validScorePoints.size < 2) return null
            val last = validScorePoints.last().score ?: return null
            val prev = validScorePoints[validScorePoints.size - 2].score ?: return null
            return last - prev
        }
}
