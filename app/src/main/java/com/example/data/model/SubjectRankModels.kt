package com.example.data.model

import com.example.util.ExamReportRequestOptions
import com.example.util.SchoolDistributionCsvParser

/**
 * Single subject rank row parsed from JuYao `A0452R1.action` (`A0452R2` CSV export).
 */
data class SubjectRankEntry(
    val subjectName: String,
    val score: String = "",
    val credits: String = "",
    val rank: String
) {
    val formattedRank: String
        get() {
            val clean = rank.trim()
            if (clean.isEmpty()) return "--"
            return if (clean.startsWith("第") || clean.endsWith("名")) clean else "第 $clean 名"
        }
}

/**
 * Per-exam cached snapshot of parsed subject ranks from `A0452R1.action` CSV export.
 */
data class ExamSubjectRankSnapshot(
    val stdSemeId: String,
    val itemId: String,
    val syear: Int,
    val seme: Int,
    val examName: String,
    val statCode: String,
    val statLabel: String,
    val optCode: String,
    val clsTypeCode: String,
    val reportTitle: String,
    val fetchedAtMillis: Long,
    val subjects: List<SubjectRankEntry>
) {
    val snapshotKey: String
        get() = buildSnapshotKey(stdSemeId, itemId)

    fun findSubject(targetSubject: String): SubjectRankEntry? {
        return SchoolDistributionCsvParser.matchSubjectByName(targetSubject, subjects) { it.subjectName }
    }

    companion object {
        fun buildSnapshotKey(stdSemeId: String, itemId: String): String =
            "${stdSemeId.trim()}_${itemId.trim()}"
    }
}

object SubjectRankDefaults {
    /**
     * Default A0452R1 form parameters for automatic subject rank CSV analysis:
     * 新格式 (opt=2), 班級成績分析 (stat=1), 原來班級 (clsType=1), 呈現單科排名 (chk3=true),
     * all other checkboxes disabled.
     */
    fun defaultRequestOptions(): ExamReportRequestOptions = ExamReportRequestOptions(
        format = "CSV",
        clsType = "1",
        nowSyse = "",
        opt = "2",
        stat = "1",
        chk2 = false,
        chk1 = false,
        chk3 = true,
        orderG = false,
        ord = "",
        rollBack = false,
        headSign = false,
        empName = false,
        typeM = false
    )

    fun resolveStatRankLabel(statCode: String): String = when (statCode.trim()) {
        "1" -> "班級單科排名"
        "2" -> "類組單科排名"
        "4" -> "班群單科排名"
        else -> "單科排名"
    }

    fun resolveOptLabel(optCode: String): String = when (optCode.trim()) {
        "1" -> "舊格式"
        "2" -> "新格式"
        "4" -> "英文格式"
        else -> "格式 $optCode"
    }

    fun resolveClsTypeLabel(clsTypeCode: String): String = when (clsTypeCode.trim()) {
        "1" -> "原來班級"
        "2" -> "目前班級"
        else -> "班級種類 $clsTypeCode"
    }
}
