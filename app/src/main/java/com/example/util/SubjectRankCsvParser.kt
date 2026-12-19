package com.example.util

import com.example.data.model.SubjectRankEntry
import java.util.Locale

sealed class SubjectRankParseResult {
    data class Success(
        val reportTitle: String,
        val subjects: List<SubjectRankEntry>
    ) : SubjectRankParseResult()

    data class Error(val message: String) : SubjectRankParseResult()
}

/**
 * Parses JuYao `A0452R1.action` (`A0452R2` "期中考成績通知單") CSV export to extract
 * per-subject rankings.
 *
 * Handles wide JasperReports spacer columns (multiple consecutive commas) and full-width/half-width
 * whitespace inside header labels (e.g. `科　　　　　　目`, `分　　　　　　數`, `學   分   數`, `名次`).
 */
object SubjectRankCsvParser {

    private data class ColumnMapping(
        val subjectIdx: Int,
        val scoreIdx: Int,
        val creditsIdx: Int,
        val rankIdx: Int
    )

    private val NON_SUBJECT_EXACT_LABELS: Set<String> = setOf(
        "科目", "科目名稱", "總分", "總成績", "平均", "平均分數", "加權平均", "實得學分",
        "名次", "排名", "班級排名", "班排", "類組排名", "類排", "年級排名", "校排",
        "合計", "總計", "備註", "導師聯絡欄", "導師評語", "導師蓋章", "教務處蓋章",
        "家長簽章", "家長意見", "回條", "缺曠", "獎懲"
    )

    fun parseBytes(bytes: ByteArray): SubjectRankParseResult {
        if (bytes.isEmpty()) {
            return SubjectRankParseResult.Error("伺服器回傳空白檔案，該次段考可能尚無成績單或單科排名資料。")
        }
        val inspection = ExamReportExporter.inspectBytes(
            requestedFormat = "CSV",
            serverContentType = "text/csv",
            bytes = bytes
        )
        if (!inspection.isTextLike) {
            return SubjectRankParseResult.Error(
                "伺服器回傳非 CSV 內容（${inspection.detectedKindLabel}），無法自動解析單科排名。"
            )
        }
        val text = ExamReportExporter.decodeTextBestEffort(bytes)
        return parseCsvText(text)
    }

    fun parseCsvText(rawText: String): SubjectRankParseResult {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return SubjectRankParseResult.Error("CSV 內容為空，無法解析單科排名。")
        }

        val headLower = cleaned.take(512).lowercase(Locale.US)
        if (headLower.contains("<html") || headLower.contains("<!doctype html")) {
            val isLogin = cleaned.contains("Login.action", ignoreCase = true) ||
                cleaned.contains("Validate.action", ignoreCase = true) ||
                (cleaned.contains("登入") && cleaned.contains("密碼"))
            return SubjectRankParseResult.Error(
                if (isLogin) {
                    "登入工作階段已失效，請重新登入後再試。"
                } else {
                    "伺服器回傳 HTML 頁面而非 CSV（可能尚未開放此段考成績單或參數不支援）。"
                }
            )
        }

        val lines = cleaned.lineSequence().map { it.trimEnd('\r') }.toList()
        val parsedRows = lines.map { SchoolDistributionCsvParser.parseCsvRow(it) }

        var reportTitle = ""
        var headerRowIndex = -1
        var detectedMapping: ColumnMapping? = null

        for (idx in parsedRows.indices) {
            val row = parsedRows[idx]
            if (reportTitle.isEmpty()) {
                val candidate = row.firstOrNull { cell ->
                    val t = cell.trim()
                    t.contains("成績通知單") || t.contains("成績單")
                }?.trim().orEmpty()
                if (candidate.isNotEmpty()) {
                    reportTitle = candidate
                }
            }

            val mapping = detectHeaderColumns(row)
            if (mapping != null) {
                headerRowIndex = idx
                detectedMapping = mapping
                break
            }
        }

        if (headerRowIndex < 0 || detectedMapping == null) {
            return SubjectRankParseResult.Error(
                "在成績單 CSV 中找不到「科目」與「名次」標題列，請確認已開啟「呈現單科排名」或調整報表格式設定。"
            )
        }

        var activeMapping: ColumnMapping = detectedMapping
        val seenSubjects = linkedMapOf<String, SubjectRankEntry>()

        for (idx in (headerRowIndex + 1) until parsedRows.size) {
            val row = parsedRows[idx]
            if (row.all { it.isBlank() }) continue

            // Multi-page report may repeat header row
            val maybeNewHeader = detectHeaderColumns(row)
            if (maybeNewHeader != null) {
                activeMapping = maybeNewHeader
                continue
            }

            val subjectRaw = row.getOrNull(activeMapping.subjectIdx)?.trim().orEmpty()
            if (subjectRaw.isEmpty()) continue
            if (isNonSubjectOrFooterLabel(subjectRaw)) {
                // Once we hit tutor contact / stamp footer, stop scanning remaining boilerplate
                val compact = stripAllWhitespace(subjectRaw)
                if (compact.contains("導師聯絡欄") || compact.contains("導師蓋章") || compact.contains("教務處蓋章")) {
                    break
                }
                continue
            }

            val rankRaw = row.getOrNull(activeMapping.rankIdx)?.trim().orEmpty()
            if (rankRaw.isEmpty() || rankRaw == "--" || rankRaw.equals("null", ignoreCase = true)) {
                continue
            }

            val scoreRaw = if (activeMapping.scoreIdx >= 0) {
                row.getOrNull(activeMapping.scoreIdx)?.trim().orEmpty()
            } else ""
            val creditsRaw = if (activeMapping.creditsIdx >= 0) {
                row.getOrNull(activeMapping.creditsIdx)?.trim().orEmpty()
            } else ""

            seenSubjects[subjectRaw] = SubjectRankEntry(
                subjectName = subjectRaw,
                score = scoreRaw,
                credits = creditsRaw,
                rank = rankRaw
            )
        }

        val subjects = seenSubjects.values.toList()
        if (subjects.isEmpty()) {
            return SubjectRankParseResult.Error(
                "成績單已辨識，但查無有效單科排名資料（校方可能尚未公布本次段考排名，或需調整報表參數）。"
            )
        }

        return SubjectRankParseResult.Success(
            reportTitle = reportTitle,
            subjects = subjects
        )
    }

    fun findMatchingSubject(
        targetSubject: String,
        subjects: List<SubjectRankEntry>
    ): SubjectRankEntry? = SchoolDistributionCsvParser.matchSubjectByName(targetSubject, subjects) { it.subjectName }

    private fun detectHeaderColumns(row: List<String>): ColumnMapping? {
        var subjectIdx = -1
        var scoreIdx = -1
        var creditsIdx = -1
        var rankIdx = -1

        row.forEachIndexed { idx, rawCell ->
            val cell = stripAllWhitespace(rawCell)
            if (cell.isEmpty()) return@forEachIndexed
            when {
                cell == "科目" || cell == "科目名稱" || cell.equals("Subject", ignoreCase = true) -> {
                    if (subjectIdx < 0) subjectIdx = idx
                }
                cell == "分數" || cell == "成績" || cell == "評量成績" || cell.equals("Score", ignoreCase = true) -> {
                    if (scoreIdx < 0) scoreIdx = idx
                }
                cell == "學分數" || cell == "學分" || cell.equals("Credits", ignoreCase = true) -> {
                    if (creditsIdx < 0) creditsIdx = idx
                }
                cell == "名次" || cell == "單科排名" || cell == "單科名次" ||
                    cell == "班排" || cell == "類排" || cell == "排名" ||
                    cell.equals("Rank", ignoreCase = true) -> {
                    if (rankIdx < 0) rankIdx = idx
                }
            }
        }

        return if (subjectIdx >= 0 && rankIdx >= 0) {
            ColumnMapping(
                subjectIdx = subjectIdx,
                scoreIdx = scoreIdx,
                creditsIdx = creditsIdx,
                rankIdx = rankIdx
            )
        } else {
            null
        }
    }

    private fun isNonSubjectOrFooterLabel(raw: String): Boolean {
        val compact = stripAllWhitespace(raw)
        if (compact in NON_SUBJECT_EXACT_LABELS) return true
        return compact.startsWith("A0452", ignoreCase = true) ||
            compact.startsWith("列印日期") ||
            compact.startsWith("列印時間") ||
            compact.startsWith("頁次") ||
            compact.contains("成績通知單") ||
            compact.contains("高級中等學校") ||
            compact.contains("高級中學") ||
            compact.contains("導師聯絡") ||
            compact.contains("蓋章") ||
            compact.contains("簽章") ||
            compact.contains("學年度")
    }

    internal fun stripAllWhitespace(text: String): String {
        return text.replace(Regex("""[\s\u3000\u00A0]+"""), "")
    }
}
