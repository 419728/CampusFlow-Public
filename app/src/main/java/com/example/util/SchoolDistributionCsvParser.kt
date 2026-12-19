package com.example.util

import com.example.data.model.SchoolScoreDistribution
import com.example.data.model.SchoolSubjectDistribution
import java.util.Locale

sealed class SchoolDistributionParseResult {
    data class Success(
        val reportTitle: String,
        val subjects: List<SchoolSubjectDistribution>
    ) : SchoolDistributionParseResult()

    data class Error(val message: String) : SchoolDistributionParseResult()
}

/**
 * Parses JuYao `A0457R1.action` ("列印期中考類組組距一覽表") CSV output into structured
 * [SchoolSubjectDistribution] entries.
 *
 * JasperReports CSV output typically includes empty spacer columns between visible fields
 * (e.g. `科目,,,平均,,100,99~90,...,19~10,,9~0,合計`). This parser locates column indices
 * dynamically from the header row rather than assuming fixed indices.
 */
object SchoolDistributionCsvParser {

    private data class ColumnMapping(
        val subjectIdx: Int,
        val averageIdx: Int,
        val b100Idx: Int,
        val b90Idx: Int,
        val b80Idx: Int,
        val b70Idx: Int,
        val b60Idx: Int,
        val b50Idx: Int,
        val b40Idx: Int,
        val b30Idx: Int,
        val b20Idx: Int,
        val b10Idx: Int,
        val b0Idx: Int,
        val totalIdx: Int
    )

    // Well-known Taiwan senior high school subject name aliases between A0410S scores and A0457R1 reports.
    private val SUBJECT_CANONICAL_ALIASES: Map<String, String> = mapOf(
        "國文" to "國語文",
        "國語" to "國語文",
        "國語文" to "國語文",
        "英文" to "英語文",
        "英語" to "英語文",
        "英語文" to "英語文",
        "公民" to "公民與社會",
        "公民社會" to "公民與社會",
        "公民與社會" to "公民與社會",
        "地科" to "地球科學",
        "地球科學" to "地球科學",
        "基礎物理" to "物理",
        "選修物理" to "物理",
        "基礎化學" to "化學",
        "選修化學" to "化學",
        "基礎生物" to "生物",
        "選修生物" to "生物",
        "基礎地科" to "地球科學",
        "基礎地球科學" to "地球科學",
        "健護" to "健康與護理",
        "健康與護理" to "健康與護理",
        "國防" to "全民國防教育",
        "全民國防" to "全民國防教育",
        "全民國防教育" to "全民國防教育",
        "生科" to "生活科技",
        "生活科技" to "生活科技",
        "資科" to "資訊科技",
        "資訊" to "資訊科技",
        "資訊科技" to "資訊科技"
    )

    fun parseBytes(bytes: ByteArray): SchoolDistributionParseResult {
        if (bytes.isEmpty()) {
            return SchoolDistributionParseResult.Error("伺服器回傳空白檔案，該次段考或所選類組可能尚無組距資料。")
        }
        val inspection = ExamReportExporter.inspectBytes(
            requestedFormat = "CSV",
            serverContentType = "text/csv",
            bytes = bytes
        )
        if (!inspection.isTextLike) {
            return SchoolDistributionParseResult.Error(
                "伺服器回傳非 CSV 內容（${inspection.detectedKindLabel}），無法自動解析組距。"
            )
        }
        val text = ExamReportExporter.decodeTextBestEffort(bytes)
        return parseCsvText(text)
    }

    fun parseCsvText(rawText: String): SchoolDistributionParseResult {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return SchoolDistributionParseResult.Error("CSV 內容為空，無法解析組距。")
        }

        val headLower = cleaned.take(512).lowercase(Locale.US)
        if (headLower.contains("<html") || headLower.contains("<!doctype html")) {
            val isLogin = cleaned.contains("Login.action", ignoreCase = true) ||
                cleaned.contains("Validate.action", ignoreCase = true) ||
                (cleaned.contains("登入") && cleaned.contains("密碼"))
            return SchoolDistributionParseResult.Error(
                if (isLogin) {
                    "登入工作階段已失效，請重新登入後再試。"
                } else {
                    "伺服器回傳 HTML 頁面而非 CSV（可能此類組尚無報表資料）。"
                }
            )
        }

        val lines = cleaned.lineSequence().map { it.trimEnd('\r') }.toList()
        val parsedRows = lines.map { parseCsvRow(it) }

        var reportTitle = ""
        var headerRowIndex = -1
        var mapping: ColumnMapping? = null

        for (idx in parsedRows.indices) {
            val row = parsedRows[idx]
            if (reportTitle.isEmpty()) {
                val titleCandidate = row.firstOrNull { cell ->
                    val t = cell.trim()
                    t.contains("組距一覽表") || (t.contains("學年度") && t.contains("定期評量"))
                }?.trim().orEmpty()
                if (titleCandidate.isNotEmpty()) {
                    reportTitle = titleCandidate
                }
            }

            val detected = detectHeaderColumns(row)
            if (detected != null) {
                headerRowIndex = idx
                mapping = detected
                break
            }
        }

        if (headerRowIndex < 0 || mapping == null) {
            return SchoolDistributionParseResult.Error(
                "在 CSV 中找不到「科目／平均／組距」標題列，可能該段考或類組尚無資料。"
            )
        }

        var activeMapping: ColumnMapping = mapping
        val results = mutableListOf<SchoolSubjectDistribution>()
        val seenSubjects = linkedMapOf<String, SchoolSubjectDistribution>()

        for (idx in (headerRowIndex + 1) until parsedRows.size) {
            val row = parsedRows[idx]
            if (row.all { it.isBlank() }) continue

            // Page breaks in multi-page JasperReports CSV may repeat headers or print footers
            val maybeNewHeader = detectHeaderColumns(row)
            if (maybeNewHeader != null) {
                activeMapping = maybeNewHeader
                continue
            }

            val subjectRaw = row.getOrNull(activeMapping.subjectIdx)?.trim().orEmpty()
            if (subjectRaw.isEmpty()) continue
            if (isMetadataOrFooterText(subjectRaw)) continue

            val avgRaw = row.getOrNull(activeMapping.averageIdx)?.trim().orEmpty()
            val b100 = parseIntCell(row, activeMapping.b100Idx)
            val b90 = parseIntCell(row, activeMapping.b90Idx)
            val b80 = parseIntCell(row, activeMapping.b80Idx)
            val b70 = parseIntCell(row, activeMapping.b70Idx)
            val b60 = parseIntCell(row, activeMapping.b60Idx)
            val b50 = parseIntCell(row, activeMapping.b50Idx)
            val b40 = parseIntCell(row, activeMapping.b40Idx)
            val b30 = parseIntCell(row, activeMapping.b30Idx)
            val b20 = parseIntCell(row, activeMapping.b20Idx)
            val b10 = parseIntCell(row, activeMapping.b10Idx)
            val b0 = parseIntCell(row, activeMapping.b0Idx)
            val total = parseIntCell(row, activeMapping.totalIdx)

            val dist = SchoolScoreDistribution(
                b100 = b100,
                b90 = b90,
                b80 = b80,
                b70 = b70,
                b60 = b60,
                b50 = b50,
                b40 = b40,
                b30 = b30,
                b20 = b20,
                b10 = b10,
                b0 = b0,
                reportedTotal = total
            )

            // Skip stray non-data rows that have neither a numeric average nor any count
            val hasValidAvg = avgRaw.toDoubleOrNull() != null
            if (!hasValidAvg && dist.totalCount <= 0) continue

            val entry = SchoolSubjectDistribution(
                subjectName = subjectRaw,
                average = avgRaw,
                distribution = dist
            )
            seenSubjects[subjectRaw] = entry
        }

        results.addAll(seenSubjects.values)
        if (results.isEmpty()) {
            return SchoolDistributionParseResult.Error(
                "報表標題已辨識，但查無有效科目組距列（此類組或段考可能尚未公布）。"
            )
        }

        return SchoolDistributionParseResult.Success(
            reportTitle = reportTitle,
            subjects = results
        )
    }

    /**
     * Multi-tier deterministic subject matcher between A0410S student scores and report CSV subjects.
     */
    fun findMatchingSubject(
        targetSubject: String,
        subjects: List<SchoolSubjectDistribution>
    ): SchoolSubjectDistribution? = matchSubjectByName(targetSubject, subjects) { it.subjectName }

    fun <T> matchSubjectByName(
        targetSubject: String,
        items: List<T>,
        nameSelector: (T) -> String
    ): T? {
        if (targetSubject.isBlank() || items.isEmpty()) return null
        val targetTrim = targetSubject.trim()

        // Tier 1: Exact trimmed match
        items.firstOrNull { nameSelector(it).trim() == targetTrim }?.let { return it }

        // Tier 2: Normalized match (strip parentheses, Roman numerals, semester suffix, spaces)
        val targetNorm = normalizeSubjectName(targetTrim)
        if (targetNorm.isNotEmpty()) {
            items.firstOrNull { normalizeSubjectName(nameSelector(it)) == targetNorm }?.let { return it }
        }

        // Tier 3: Canonical alias match (e.g. 國文 <-> 國語文, 英文 <-> 英語文, 地科 <-> 地球科學)
        val targetCanonical = toCanonicalSubject(targetNorm)
        if (targetCanonical.isNotEmpty()) {
            items.firstOrNull {
                toCanonicalSubject(normalizeSubjectName(nameSelector(it))) == targetCanonical
            }?.let { return it }
        }

        // Tier 4: Unambiguous prefix/contains match (e.g. "數學A" -> "數學", "歷史(一)" -> "歷史")
        if (targetNorm.length >= 2) {
            val candidates = items.filter { candidate ->
                val candNorm = normalizeSubjectName(nameSelector(candidate))
                val candCanon = toCanonicalSubject(candNorm)
                (candNorm.length >= 2 && (targetNorm.startsWith(candNorm) || candNorm.startsWith(targetNorm) ||
                    targetNorm.contains(candNorm) || candNorm.contains(targetNorm))) ||
                    (candCanon.length >= 2 && targetCanonical.length >= 2 &&
                        (targetCanonical.contains(candCanon) || candCanon.contains(targetCanonical)))
            }
            if (candidates.size == 1) {
                return candidates.first()
            }
            if (candidates.size > 1) {
                return candidates.minByOrNull {
                    kotlin.math.abs(normalizeSubjectName(nameSelector(it)).length - targetNorm.length)
                }
            }
        }

        return null
    }

    internal fun normalizeSubjectName(raw: String): String {
        var s = raw.trim()
        // Remove parenthetical annotations like (必修), （上）, (一), [選修]
        s = s.replace(Regex("""[（(\[【][^）)\]】]*[）)\]】]"""), "")
        // Remove whitespace and middle dots
        s = s.replace(Regex("""[\s\u3000・･·\-_]+"""), "")
        // Remove trailing Roman numerals / numbers / A-B-甲-乙-上-下 markers if base name remains >= 2 chars
        val strippedSuffix = s.replace(Regex("""[ⅠⅡⅢⅣⅤⅥⅦⅧⅨⅩ]+$"""), "")
            .replace(Regex("""(?:VIII|VII|VI|IV|III|II|I|V|X)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[0-9０-９一二三四五六上下甲乙丙]+$"""), "")
        if (strippedSuffix.length >= 2) {
            s = strippedSuffix
        }
        return s.trim()
    }

    private fun toCanonicalSubject(normalized: String): String {
        if (normalized.isEmpty()) return ""
        SUBJECT_CANONICAL_ALIASES[normalized]?.let { return it }
        // Strip single trailing track letter (e.g. 數學A -> 數學, 數學B -> 數學)
        val withoutTrack = normalized.replace(Regex("""[ABab]$"""), "")
        if (withoutTrack.length >= 2) {
            SUBJECT_CANONICAL_ALIASES[withoutTrack]?.let { return it }
            return withoutTrack
        }
        return normalized
    }

    private fun isMetadataOrFooterText(text: String): Boolean {
        val t = text.trim()
        return t == "科目" ||
            t.startsWith("A0457", ignoreCase = true) ||
            t.startsWith("列印日期") ||
            t.startsWith("列印時間") ||
            t.startsWith("頁次") ||
            t.contains("組距一覽表") ||
            t.contains("高級中等學校") ||
            t.contains("高級中學")
    }

    private fun detectHeaderColumns(row: List<String>): ColumnMapping? {
        var subjectIdx = -1
        var averageIdx = -1
        var b100Idx = -1
        var b90Idx = -1
        var b80Idx = -1
        var b70Idx = -1
        var b60Idx = -1
        var b50Idx = -1
        var b40Idx = -1
        var b30Idx = -1
        var b20Idx = -1
        var b10Idx = -1
        var b0Idx = -1
        var totalIdx = -1

        row.forEachIndexed { idx, rawCell ->
            val cell = rawCell.trim().replace(" ", "").replace("\u3000", "")
                .replace("～", "~")
                .replace("-", "~")
                .replace("—", "~")
            when {
                cell == "科目" || cell == "科目名稱" -> if (subjectIdx < 0) subjectIdx = idx
                cell == "平均" || cell == "平均分數" -> if (averageIdx < 0) averageIdx = idx
                cell == "100" || cell == "100分" -> b100Idx = idx
                cell == "99~90" || cell == "90~99" -> b90Idx = idx
                cell == "89~80" || cell == "80~89" -> b80Idx = idx
                cell == "79~70" || cell == "70~79" -> b70Idx = idx
                cell == "69~60" || cell == "60~69" -> b60Idx = idx
                cell == "59~50" || cell == "50~59" -> b50Idx = idx
                cell == "49~40" || cell == "40~49" -> b40Idx = idx
                cell == "39~30" || cell == "30~39" -> b30Idx = idx
                cell == "29~20" || cell == "20~29" -> b20Idx = idx
                cell == "19~10" || cell == "10~19" -> b10Idx = idx
                cell == "9~0" || cell == "0~9" -> b0Idx = idx
                cell == "合計" || cell == "總計" || cell == "人數合計" -> totalIdx = idx
            }
        }

        val bucketMatches = listOf(
            b100Idx, b90Idx, b80Idx, b70Idx, b60Idx, b50Idx, b40Idx, b30Idx, b20Idx, b10Idx, b0Idx
        ).count { it >= 0 }

        return if (subjectIdx >= 0 && averageIdx >= 0 && bucketMatches >= 8) {
            ColumnMapping(
                subjectIdx = subjectIdx,
                averageIdx = averageIdx,
                b100Idx = b100Idx,
                b90Idx = b90Idx,
                b80Idx = b80Idx,
                b70Idx = b70Idx,
                b60Idx = b60Idx,
                b50Idx = b50Idx,
                b40Idx = b40Idx,
                b30Idx = b30Idx,
                b20Idx = b20Idx,
                b10Idx = b10Idx,
                b0Idx = b0Idx,
                totalIdx = totalIdx
            )
        } else {
            null
        }
    }

    private fun parseIntCell(row: List<String>, idx: Int): Int {
        if (idx < 0 || idx >= row.size) return 0
        val clean = row[idx].trim().replace(",", "")
        return clean.toIntOrNull() ?: clean.toDoubleOrNull()?.toInt() ?: 0
    }

    /**
     * RFC-4180 compliant single-line CSV splitter preserving empty spacer columns.
     */
    internal fun parseCsvRow(line: String): List<String> {
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    sb.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        cells.add(sb.toString())
                        sb.setLength(0)
                    }
                    else -> sb.append(ch)
                }
            }
            i++
        }
        cells.add(sb.toString())
        return cells
    }
}
