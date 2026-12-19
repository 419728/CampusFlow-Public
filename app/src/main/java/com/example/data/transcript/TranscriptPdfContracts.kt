package com.example.data.transcript

import com.example.data.model.FullExamData

/**
 * V4.1.7 Forward-Looking Architecture Contracts (No PDF parser implementation yet).
 *
 * Prepared for future features:
 * 1. Direct PDF transcript download from the school system to obtain real-time
 *    school score distributions & school average before official settlement.
 * 2. Early extraction of class score distributions, class average, and per-subject class rank.
 *
 * Official school API values always take precedence once published.
 */
enum class ScoreDataSource(val displayLabel: String) {
    OFFICIAL_API("正式結算"),
    PDF_PRELIMINARY("即時成績單預覽")
}

data class ScoreDistributionBucket(
    val rangeLabel: String, // e.g. "90-100", "80-89"
    val count: Int
)

data class PreliminarySubjectStats(
    val subjectName: String,
    val classAverage: String = "",
    val schoolAverage: String = "",
    val classRank: String = "",
    val classDistribution: List<ScoreDistributionBucket> = emptyList(),
    val schoolDistribution: List<ScoreDistributionBucket> = emptyList()
)

data class PreliminaryExamTranscript(
    val stdSemeId: String,
    val itemId: String,
    val schoolCode: String,
    val fetchedAtMillis: Long,
    val overallClassAverage: String = "",
    val overallSchoolAverage: String = "",
    val overallClassDistribution: List<ScoreDistributionBucket> = emptyList(),
    val overallSchoolDistribution: List<ScoreDistributionBucket> = emptyList(),
    val subjects: List<PreliminarySubjectStats> = emptyList(),
    val source: ScoreDataSource = ScoreDataSource.PDF_PRELIMINARY
)

data class MergedSubjectStats(
    val subjectName: String,
    val classAverage: String,
    val classAverageSource: ScoreDataSource,
    val schoolAverage: String,
    val schoolAverageSource: ScoreDataSource,
    val classRank: String,
    val classRankSource: ScoreDataSource,
    val classDistribution: List<ScoreDistributionBucket>,
    val schoolDistribution: List<ScoreDistributionBucket>
)

sealed class TranscriptPdfDownloadResult {
    data class Success(val pdfBytes: ByteArray, val contentType: String) : TranscriptPdfDownloadResult()
    data class Error(val message: String, val httpCode: Int? = null) : TranscriptPdfDownloadResult()
}

/**
 * Contract for fetching raw PDF transcript bytes directly from the school system
 * using the authenticated session.
 */
interface TranscriptPdfSource {
    suspend fun downloadExamTranscriptPdf(
        stdSemeId: String,
        itemId: String
    ): TranscriptPdfDownloadResult
}

/**
 * Strategy contract for parsing a school's PDF transcript bytes into structured
 * preliminary statistics (allows per-school / per-template implementations).
 */
interface TranscriptPdfParser {
    fun supportsSchool(schoolCode: String): Boolean
    suspend fun parse(
        pdfBytes: ByteArray,
        stdSemeId: String,
        itemId: String,
        schoolCode: String
    ): Result<PreliminaryExamTranscript>
}

/**
 * Merges official [FullExamData] with optional [PreliminaryExamTranscript],
 * ensuring official settled values always override preliminary PDF values.
 */
interface ExamScoreMerger {
    fun mergeSubjectStats(
        official: FullExamData,
        preliminary: PreliminaryExamTranscript?
    ): List<MergedSubjectStats>
}

object DefaultExamScoreMerger : ExamScoreMerger {
    private fun String?.hasOfficialValue(): Boolean {
        val v = this?.trim().orEmpty()
        return v.isNotEmpty() && v != "--" && !v.equals("null", ignoreCase = true)
    }

    override fun mergeSubjectStats(
        official: FullExamData,
        preliminary: PreliminaryExamTranscript?
    ): List<MergedSubjectStats> {
        val prelimBySubject = preliminary?.subjects
            ?.associateBy { it.subjectName.trim() }
            .orEmpty()

        return official.subjects.map { subj ->
            val p = prelimBySubject[subj.subject.trim()]

            val officialClassAvg = subj.classAverage
            val (resolvedClassAvg, classAvgSource) = if (officialClassAvg.hasOfficialValue()) {
                officialClassAvg.trim() to ScoreDataSource.OFFICIAL_API
            } else if (p != null && p.classAverage.hasOfficialValue()) {
                p.classAverage.trim() to ScoreDataSource.PDF_PRELIMINARY
            } else {
                "" to ScoreDataSource.OFFICIAL_API
            }

            val (resolvedSchoolAvg, schoolAvgSource) = if (p != null && p.schoolAverage.hasOfficialValue()) {
                p.schoolAverage.trim() to ScoreDataSource.PDF_PRELIMINARY
            } else {
                "" to ScoreDataSource.OFFICIAL_API
            }

            val (resolvedClassRank, classRankSource) = if (p != null && p.classRank.hasOfficialValue()) {
                p.classRank.trim() to ScoreDataSource.PDF_PRELIMINARY
            } else {
                "" to ScoreDataSource.OFFICIAL_API
            }

            MergedSubjectStats(
                subjectName = subj.subject,
                classAverage = resolvedClassAvg,
                classAverageSource = classAvgSource,
                schoolAverage = resolvedSchoolAvg,
                schoolAverageSource = schoolAvgSource,
                classRank = resolvedClassRank,
                classRankSource = classRankSource,
                classDistribution = p?.classDistribution.orEmpty(),
                schoolDistribution = p?.schoolDistribution.orEmpty()
            )
        }
    }
}
