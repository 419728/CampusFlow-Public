package com.example.data.model

import com.example.util.ExamDeptOption
import com.example.util.SchoolDistributionCsvParser
import java.util.Locale

/**
 * Independent sync timing policy for A0457R1 midterm school/group distribution CSV analysis.
 * Strictly defaults to [MANUAL_ONLY] so the app never downloads extra report files automatically
 * unless the user opts in.
 */
enum class SchoolDistributionSyncMode(
    val key: String,
    val title: String,
    val description: String
) {
    MANUAL_ONLY(
        key = "manual_only",
        title = "僅手動分析（預設）",
        description = "不自動下載報表，僅在設定頁「成績與報表設定」主動點擊時分析指定段考。"
    ),
    ON_EXAM_SWITCH(
        key = "on_exam_switch",
        title = "切換段考時自動分析",
        description = "切換至尚未快取的段考時，僅於前景自動分析該次段考；已快取者直接讀取本地資料。"
    ),
    WITH_MANUAL_FULL_SYNC(
        key = "with_manual_full_sync",
        title = "跟隨手動全同步",
        description = "執行「手動全同步」時順帶重新分析目前選取的該次段考，不批次抓取其他歷史段考。"
    );

    companion object {
        fun fromKey(raw: String?): SchoolDistributionSyncMode {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull { it.key == clean } ?: MANUAL_ONLY
        }
    }
}

data class SchoolScoreBucket(
    val key: String,
    val label: String,
    val count: Int,
    val minScore: Double,
    val maxScore: Double
)

/**
 * 11-bucket school/group score distribution parsed from JuYao `A0457R1.action` CSV export.
 * Distinct from class 17-bucket [ScoreDistribution] (5-point intervals).
 */
data class SchoolScoreDistribution(
    val b100: Int = 0, // 100
    val b90: Int = 0,  // 99~90
    val b80: Int = 0,  // 89~80
    val b70: Int = 0,  // 79~70
    val b60: Int = 0,  // 69~60
    val b50: Int = 0,  // 59~50
    val b40: Int = 0,  // 49~40
    val b30: Int = 0,  // 39~30
    val b20: Int = 0,  // 29~20
    val b10: Int = 0,  // 19~10
    val b0: Int = 0,   // 9~0
    val reportedTotal: Int = 0
) {
    val buckets: List<SchoolScoreBucket>
        get() = listOf(
            SchoolScoreBucket("b100", "100", b100, 100.0, 100.0),
            SchoolScoreBucket("b90", "99~90", b90, 90.0, 99.99),
            SchoolScoreBucket("b80", "89~80", b80, 80.0, 89.99),
            SchoolScoreBucket("b70", "79~70", b70, 70.0, 79.99),
            SchoolScoreBucket("b60", "69~60", b60, 60.0, 69.99),
            SchoolScoreBucket("b50", "59~50", b50, 50.0, 59.99),
            SchoolScoreBucket("b40", "49~40", b40, 40.0, 49.99),
            SchoolScoreBucket("b30", "39~30", b30, 30.0, 39.99),
            SchoolScoreBucket("b20", "29~20", b20, 20.0, 29.99),
            SchoolScoreBucket("b10", "19~10", b10, 10.0, 19.99),
            SchoolScoreBucket("b0", "9~0", b0, 0.0, 9.99)
        )

    val sumBuckets: Int
        get() = b100 + b90 + b80 + b70 + b60 + b50 + b40 + b30 + b20 + b10 + b0

    val totalCount: Int
        get() = if (reportedTotal > 0) reportedTotal else sumBuckets

    val maxCount: Int
        get() = maxOf(b100, b90, b80, b70, b60, b50, b40, b30, b20, b10, b0)

    val passCount: Int
        get() = b100 + b90 + b80 + b70 + b60

    val passRatePercent: Double?
        get() = if (totalCount > 0) (passCount * 100.0 / totalCount) else null

    val formattedPassRate: String
        get() = passRatePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "--"

    fun findBucketForScore(score: Double?): SchoolScoreBucket? {
        if (score == null) return null
        if (score >= 100.0) return buckets.first()
        if (score < 0.0) return buckets.last()
        return buckets.firstOrNull { score >= it.minScore && score <= it.maxScore }
            ?: buckets.firstOrNull { score >= it.minScore }
            ?: buckets.last()
    }

    /**
     * Returns (strictlyHigherCount, inclusiveCount) for a given bucket key, useful for
     * displaying estimated rank / top-percentage interval on the 11-bucket histogram.
     */
    fun cumulativeCountsForBucket(bucketKey: String): Pair<Int, Int>? {
        val list = buckets
        val index = list.indexOfFirst { it.key == bucketKey }
        if (index < 0) return null
        val higher = list.take(index).sumOf { it.count }
        val inclusive = higher + list[index].count
        return higher to inclusive
    }
}

data class SchoolSubjectDistribution(
    val subjectName: String,
    val average: String,
    val distribution: SchoolScoreDistribution
) {
    val numericAverage: Double?
        get() = average.trim().toDoubleOrNull()

    val formattedAverage: String
        get() = numericAverage?.let { String.format(Locale.US, "%.2f", it) }
            ?: average.trim().ifEmpty { "--" }
}

data class ExamSchoolDistributionSnapshot(
    val stdSemeId: String,
    val itemId: String,
    val syear: Int,
    val seme: Int,
    val examName: String,
    val deptCode: String,
    val deptLabel: String,
    val reportTitle: String,
    val fetchedAtMillis: Long,
    val subjects: List<SchoolSubjectDistribution>
) {
    val snapshotKey: String
        get() = buildSnapshotKey(stdSemeId, itemId)

    val displayScopeShortLabel: String
        get() = if (deptCode.trim() == "0") "全校" else deptLabel.substringAfter('.', deptLabel)

    fun findSubject(targetSubject: String): SchoolSubjectDistribution? {
        return SchoolDistributionCsvParser.findMatchingSubject(targetSubject, subjects)
    }

    companion object {
        fun buildSnapshotKey(stdSemeId: String, itemId: String): String =
            "${stdSemeId.trim()}_${itemId.trim()}"

        fun resolveDeptLabel(deptCode: String): String {
            val clean = deptCode.trim().ifEmpty { "0" }
            return ExamDeptOption.PRESET_OPTIONS.firstOrNull { it.code == clean }?.label
                ?: "類組代碼 $clean"
        }
    }
}
