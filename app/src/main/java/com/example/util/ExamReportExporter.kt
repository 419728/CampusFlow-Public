package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.nio.charset.Charset
import java.util.Locale

enum class ExamReportFormat(
    val code: String,
    val label: String,
    val extension: String,
    val mimeType: String,
    val isTextLike: Boolean
) {
    CSV("CSV", "CSV", "csv", "text/csv", true),
    PDF("PDF", "PDF", "pdf", "application/pdf", false),
    XLS("XLS", "XLS", "xls", "application/vnd.ms-excel", false),
    DOCX("DOCX", "DOCX", "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", false),
    XML("XML", "XML", "xml", "application/xml", true),
    HTML("HTML", "HTML", "html", "text/html", true),
    RTF("RTF", "RTF", "rtf", "application/rtf", true),
    CUSTOM("", "自訂", "bin", "application/octet-stream", false);

    companion object {
        val PRESET_FORMATS: List<ExamReportFormat> = listOf(CSV, PDF, XLS, DOCX, XML, HTML, RTF)
    }
}

/**
 * Request parameters for JuYao `A0452R1.action` ("列印期中考成績通知單") exam report export.
 * Field names, radio values, and checkbox values strictly mirror the real HTML form.
 * V4.2.0 official defaults: PDF format, 新格式 (opt=2), 班級成績分析 (stat=1), 原來班級 (clsType=1),
 * 呈現排名 (`chk2`), 呈現組距 (`chk1`), 呈現單科排名 (`chk3`) enabled; all other options disabled.
 */
data class ExamReportRequestOptions(
    val format: String = "PDF",
    val clsType: String = "1",       // "1" = 原來班級, "2" = 目前班級
    val nowSyse: String = "",        // 僅當 clsType == "2" 時使用
    val opt: String = "2",           // "1" = 舊格式, "2" = 新格式, "4" = 英文格式
    val stat: String = "1",          // "1" = 班級成績分析, "2" = 類組成績分析, "4" = 班群成績分析
    val chk2: Boolean = true,        // 呈現排名 (checkbox -> "on")
    val chk1: Boolean = true,        // 呈現組距 (checkbox -> "on")
    val chk3: Boolean = true,        // 呈現單科排名 (checkbox -> "on")
    val orderG: Boolean = false,     // 年級排名 (checkbox value="Y")
    val ord: String = "",            // 顯示前 N 名（空白=全部，0=不呈現）
    val rollBack: Boolean = false,   // 列印回條 (checkbox value="true")
    val headSign: Boolean = false,   // 列印教務處戳章 (checkbox value="true")
    val empName: Boolean = false,    // 列印導師姓名 (checkbox value="true")
    val typeM: Boolean = false       // 列印非學校型態學生 (checkbox value="true")
) {
    fun toFormFields(
        sessionKey: String,
        syear: Int,
        seme: Int,
        itemId: String
    ): Map<String, String> {
        val map = linkedMapOf(
            "format" to format.trim().ifEmpty { "PDF" },
            "syse" to "$syear$seme",
            "syear" to syear.toString(),
            "seme" to seme.toString(),
            "clsType" to clsType.trim().ifEmpty { "1" },
            "nowSyse" to nowSyse.trim(),
            "grade" to "",
            "cls1" to "",
            "cls2" to "",
            "seat1" to "",
            "seat2" to "",
            "stdNo1" to "",
            "stdNo2" to "",
            "item" to itemId,
            "opt" to opt.trim().ifEmpty { "1" },
            "stat" to stat.trim().ifEmpty { "1" },
            "ord" to ord.trim(),
            "session_key" to sessionKey
        )
        if (chk2) map["chk2"] = "on"
        if (chk1) map["chk1"] = "on"
        if (chk3) map["chk3"] = "on"
        if (orderG) map["orderG"] = "Y"
        if (rollBack) map["rollBack"] = "true"
        if (headSign) map["headSign"] = "true"
        if (empName) map["empName"] = "true"
        if (typeM) map["typeM"] = "true"
        return map
    }
}

/**
 * Preset department/group options from JuYao `A0457R1.action` ("列印期中考類組組距一覽表") HTML `<select name="dept">`.
 */
data class ExamDeptOption(
    val code: String,
    val label: String
) {
    companion object {
        val PRESET_OPTIONS: List<ExamDeptOption> = listOf(
            ExamDeptOption("0", "0.不分類組"),
            ExamDeptOption("1", "1.第一類組"),
            ExamDeptOption("2", "2.第二類組"),
            ExamDeptOption("3", "3.第三類組"),
            ExamDeptOption("9", "103.美術班"),
            ExamDeptOption("10", "108.科學班"),
            ExamDeptOption("11", "107.語文資優班"),
            ExamDeptOption("12", "106.數理資優班"),
            ExamDeptOption("13", "4.A組"),
            ExamDeptOption("14", "5.B組"),
            ExamDeptOption("15", "7.文史哲法商政班群"),
            ExamDeptOption("16", "8.數理工程班群"),
            ExamDeptOption("17", "10.生物醫藥衛生班群")
        )
    }
}

/**
 * Request parameters for JuYao `A0457R1.action` ("列印期中考類組組距一覽表").
 * Strictly sends HTML form fields (`syse`, `item`, `dept`, `session_key`) by default;
 * if [optionalFormat] is non-blank, appends `format` for experimental multi-format testing.
 */
data class GroupDistributionRequestOptions(
    val dept: String = "0",
    val optionalFormat: String? = null
) {
    fun toFormFields(
        sessionKey: String,
        syear: Int,
        seme: Int,
        itemId: String
    ): Map<String, String> {
        val map = linkedMapOf(
            "syse" to "$syear$seme",
            "item" to itemId,
            "dept" to dept.trim().ifEmpty { "0" },
            "session_key" to sessionKey
        )
        val cleanFormat = optionalFormat?.trim().orEmpty()
        if (cleanFormat.isNotEmpty()) {
            map["format"] = cleanFormat
        }
        return map
    }
}

data class RawExamReportResponse(
    val httpCode: Int,
    val isSuccessful: Boolean,
    val contentType: String,
    val contentDisposition: String,
    val bytes: ByteArray
)

data class ExamReportExportResult(
    val filePath: String,
    val suggestedFileName: String,
    val mimeType: String,
    val requestedFormat: String,
    val httpCode: Int,
    val serverContentType: String,
    val sizeBytes: Long,
    val detectedKindLabel: String,
    val warningMessage: String?,
    val isTextPreviewable: Boolean,
    val textPreview: String,
    val isPreviewTruncated: Boolean,
    val exportedAtMillis: Long = System.currentTimeMillis()
)

object ExamReportExporter {
    private const val EXPORT_CACHE_DIR = "report_exports"
    private const val MAX_PREVIEW_CHARS = 16_000

    fun inferExtensionAndMime(
        requestedFormat: String,
        serverContentType: String,
        bytes: ByteArray
    ): Pair<String, String> {
        val fmtUpper = requestedFormat.trim().uppercase(Locale.US)
        val ct = serverContentType.lowercase(Locale.US)

        // Check actual magic bytes first so saved file opens with the right viewer
        if (bytes.size >= 5 && bytes.copyOfRange(0, 5).toString(Charsets.US_ASCII) == "%PDF-") {
            return "pdf" to "application/pdf"
        }
        if (bytes.size >= 5 && bytes.copyOfRange(0, 5).toString(Charsets.US_ASCII) == "{\\rtf") {
            return "rtf" to "application/rtf"
        }
        if (bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()
        ) {
            return "xls" to "application/vnd.ms-excel"
        }
        if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            return when (fmtUpper) {
                "XLSX" -> "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                "DOCX" -> "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                "ODT" -> "odt" to "application/vnd.oasis.opendocument.text"
                "ODS" -> "ods" to "application/vnd.oasis.opendocument.spreadsheet"
                else -> "zip" to "application/zip"
            }
        }

        // Fallback to requested format or server Content-Type
        return when (fmtUpper) {
            "CSV" -> "csv" to "text/csv"
            "PDF" -> "pdf" to "application/pdf"
            "XLS" -> "xls" to "application/vnd.ms-excel"
            "XLSX" -> "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "HTML", "HTM" -> "html" to "text/html"
            "RTF" -> "rtf" to "application/rtf"
            "XML" -> "xml" to "application/xml"
            "TXT", "TEXT" -> "txt" to "text/plain"
            "DOCX" -> "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "ODT" -> "odt" to "application/vnd.oasis.opendocument.text"
            else -> when {
                ct.contains("pdf") -> "pdf" to "application/pdf"
                ct.contains("csv") -> "csv" to "text/csv"
                ct.contains("html") -> "html" to "text/html"
                ct.contains("xml") -> "xml" to "application/xml"
                ct.contains("excel") || ct.contains("spreadsheet") -> "xls" to "application/vnd.ms-excel"
                ct.contains("rtf") -> "rtf" to "application/rtf"
                ct.contains("text") -> "txt" to "text/plain"
                else -> {
                    val safeExt = fmtUpper.lowercase(Locale.US).filter { it.isLetterOrDigit() }.take(8).ifEmpty { "bin" }
                    safeExt to "application/octet-stream"
                }
            }
        }
    }

    data class ContentInspection(
        val detectedKindLabel: String,
        val warningMessage: String?,
        val isTextLike: Boolean
    )

    fun inspectBytes(
        requestedFormat: String,
        serverContentType: String,
        bytes: ByteArray
    ): ContentInspection {
        if (bytes.isEmpty()) {
            return ContentInspection(
                detectedKindLabel = "空白檔案 (0 bytes)",
                warningMessage = "伺服器回傳空白內容，可能該考試無報表資料或不支援「$requestedFormat」格式。",
                isTextLike = false
            )
        }

        val asciiHead = bytes.copyOfRange(0, minOf(bytes.size, 512))
            .toString(Charsets.ISO_8859_1)
            .trimStart()
        val headLower = asciiHead.lowercase(Locale.US)
        val fmtUpper = requestedFormat.trim().uppercase(Locale.US)

        if (asciiHead.startsWith("%PDF-")) {
            return ContentInspection("PDF 文件 (%PDF- 標頭)", null, false)
        }
        if (asciiHead.startsWith("{\\rtf")) {
            return ContentInspection("RTF 富文字檔", null, true)
        }
        if (bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()
        ) {
            return ContentInspection("Excel XLS (OLE2 二進位檔)", null, false)
        }
        if (bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            val label = when (fmtUpper) {
                "DOCX" -> "Word DOCX 文件 (Office OpenXML)"
                "XLSX" -> "Excel XLSX 文件 (Office OpenXML)"
                else -> "ZIP / Office XML 容器 (PK 標頭)"
            }
            return ContentInspection(label, null, false)
        }

        val looksLikeHtml = headLower.startsWith("<!doctype html") ||
            headLower.startsWith("<html") ||
            headLower.contains("<html") ||
            headLower.contains("<body")
        if (looksLikeHtml) {
            val decodedSample = decodeTextBestEffort(bytes.copyOfRange(0, minOf(bytes.size, 4096)))
            val looksLikeLogin = decodedSample.contains("Login.action", ignoreCase = true) ||
                decodedSample.contains("Validate.action", ignoreCase = true) ||
                (decodedSample.contains("登入") && decodedSample.contains("密碼"))
            val warning = when {
                looksLikeLogin -> "偵測到伺服器回傳登入頁面，可能是 Session 已失效或參數被系統拒絕。"
                fmtUpper != "HTML" && fmtUpper != "HTM" ->
                    "請求格式為「$fmtUpper」，但伺服器回傳 HTML 頁面（可能不支援此格式或發生錯誤），建議展開下方預覽確認內容。"
                else -> null
            }
            return ContentInspection("HTML 網頁內容", warning, true)
        }

        if (asciiHead.startsWith("<?xml")) {
            return ContentInspection("XML 結構化文件", null, true)
        }

        // Heuristic: check if payload is printable text (UTF-8 / Big5 CSV, TSV, TXT, etc.)
        val sampleLen = minOf(bytes.size, 1024)
        var nonPrintableCount = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0 || (b < 0x09) || (b in 0x0E..0x1F)) {
                nonPrintableCount++
            }
        }
        val isLikelyText = nonPrintableCount == 0 || (nonPrintableCount.toFloat() / sampleLen < 0.02f)
        val ctLower = serverContentType.lowercase(Locale.US)
        return if (isLikelyText) {
            val label = when {
                fmtUpper == "CSV" || ctLower.contains("csv") -> "CSV 純文字資料"
                else -> "純文字 / 報表文字資料"
            }
            ContentInspection(label, null, true)
        } else {
            ContentInspection("二進位檔案 (${serverContentType.ifBlank { "未知 MIME" }})", null, false)
        }
    }

    fun decodeTextBestEffort(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        // Strip UTF-8 BOM if present
        val payload = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) {
            bytes.copyOfRange(3, bytes.size)
        } else {
            bytes
        }

        val utf8 = String(payload, Charsets.UTF_8)
        // If UTF-8 produced many replacement characters, try Big5 (common on older Taiwan school servers)
        val replacementCount = utf8.count { it == '\uFFFD' }
        if (replacementCount > 2) {
            return try {
                val big5 = Charset.forName("Big5")
                String(payload, big5)
            } catch (_: Exception) {
                utf8
            }
        }
        return utf8
    }

    fun buildSafeFileName(
        syear: Int,
        seme: Int,
        examName: String,
        requestedFormat: String,
        extension: String
    ): String {
        val cleanExam = examName
            .trim()
            .replace(Regex("""[\\/:*?"<>|\s]+"""), "_")
            .trim('_')
            .take(32)
            .ifEmpty { "exam" }
        val cleanFmt = requestedFormat
            .trim()
            .uppercase(Locale.US)
            .filter { it.isLetterOrDigit() }
            .take(12)
            .ifEmpty { "REPORT" }
        val cleanExt = extension.trim().lowercase(Locale.US).filter { it.isLetterOrDigit() }.ifEmpty { "bin" }
        return "${syear}-${seme}_${cleanExam}_${cleanFmt}.$cleanExt"
    }

    fun saveReportToCache(
        context: Context,
        syear: Int,
        seme: Int,
        examName: String,
        requestedFormat: String,
        response: RawExamReportResponse
    ): ExamReportExportResult {
        val (ext, mime) = inferExtensionAndMime(
            requestedFormat = requestedFormat,
            serverContentType = response.contentType,
            bytes = response.bytes
        )
        val inspection = inspectBytes(
            requestedFormat = requestedFormat,
            serverContentType = response.contentType,
            bytes = response.bytes
        )
        val suggestedName = buildSafeFileName(syear, seme, examName, requestedFormat, ext)

        val dir = File(context.cacheDir, EXPORT_CACHE_DIR).apply { mkdirs() }
        // Clean previous temporary report files so sensitive scores do not accumulate
        dir.listFiles()?.forEach { runCatching { it.delete() } }

        val targetFile = File(dir, suggestedName)
        targetFile.writeBytes(response.bytes)

        val (previewText, truncated) = if (inspection.isTextLike) {
            val full = decodeTextBestEffort(response.bytes)
            if (full.length > MAX_PREVIEW_CHARS) {
                full.take(MAX_PREVIEW_CHARS) to true
            } else {
                full to false
            }
        } else {
            "" to false
        }

        return ExamReportExportResult(
            filePath = targetFile.absolutePath,
            suggestedFileName = suggestedName,
            mimeType = mime,
            requestedFormat = requestedFormat.trim().ifEmpty { "CSV" },
            httpCode = response.httpCode,
            serverContentType = response.contentType.ifBlank { "未提供" },
            sizeBytes = response.bytes.size.toLong(),
            detectedKindLabel = inspection.detectedKindLabel,
            warningMessage = inspection.warningMessage,
            isTextPreviewable = inspection.isTextLike && previewText.isNotEmpty(),
            textPreview = previewText,
            isPreviewTruncated = truncated
        )
    }

    fun clearCache(context: Context) {
        val dir = File(context.cacheDir, EXPORT_CACHE_DIR)
        if (dir.exists()) {
            dir.listFiles()?.forEach { runCatching { it.delete() } }
        }
    }

    fun createShareIntent(context: Context, file: File, mimeType: String): Intent {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "application/octet-stream" }
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
