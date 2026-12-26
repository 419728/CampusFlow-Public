package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

enum class SourceArchiveFormat(
    val code: String,
    val label: String,
    val extension: String,
    val mimeType: String
) {
    ZIP("zip", "ZIP", "zip", "application/zip"),
    TAR_GZ("tar.gz", "TAR.GZ", "tar.gz", "application/gzip")
}

data class GitHubReleaseAsset(
    val id: Long,
    val name: String,
    val sizeBytes: Long,
    val apiUrl: String,
    val contentType: String,
    val browserDownloadUrl: String = ""
) {
    fun preferredDownloadUrl(): String =
        browserDownloadUrl.trim().takeIf { it.startsWith("https://") } ?: apiUrl
}

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val body: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkAsset: GitHubReleaseAsset?,
    val isPrerelease: Boolean = false,
    val zipballUrl: String = "",
    val tarballUrl: String = ""
) {
    fun effectiveSourceArchiveUrl(format: SourceArchiveFormat): String {
        val raw = when (format) {
            SourceArchiveFormat.ZIP -> zipballUrl.trim()
            SourceArchiveFormat.TAR_GZ -> tarballUrl.trim()
        }
        if (raw.startsWith("https://")) return raw
        val encodedTag = java.net.URLEncoder.encode(tagName.trim(), "UTF-8").replace("+", "%20")
        return when (format) {
            SourceArchiveFormat.ZIP ->
                "https://api.github.com/repos/${AppUpdateManager.GITHUB_OWNER}/${AppUpdateManager.GITHUB_REPO}/zipball/$encodedTag"
            SourceArchiveFormat.TAR_GZ ->
                "https://api.github.com/repos/${AppUpdateManager.GITHUB_OWNER}/${AppUpdateManager.GITHUB_REPO}/tarball/$encodedTag"
        }
    }
}

sealed class ReleaseCheckResult {
    data class Success(
        val release: GitHubReleaseInfo,
        val isUpdateAvailable: Boolean
    ) : ReleaseCheckResult()

    data class ApiError(
        val httpCode: Int,
        val message: String
    ) : ReleaseCheckResult()

    data class NetworkError(
        val message: String
    ) : ReleaseCheckResult()

    data class ParseError(
        val message: String
    ) : ReleaseCheckResult()
}

sealed class ReleasesHistoryResult {
    data class Success(
        val releases: List<GitHubReleaseInfo>
    ) : ReleasesHistoryResult()

    data class ApiError(
        val httpCode: Int,
        val message: String
    ) : ReleasesHistoryResult()

    data class NetworkError(
        val message: String
    ) : ReleasesHistoryResult()

    data class ParseError(
        val message: String
    ) : ReleasesHistoryResult()
}

sealed class ApkDownloadResult {
    data class Success(val apkFile: File) : ApkDownloadResult()
    data class Error(val message: String) : ApkDownloadResult()
    data object Cancelled : ApkDownloadResult()
}

sealed class SourceArchiveDownloadResult {
    data class Success(
        val archiveFile: File,
        val format: SourceArchiveFormat,
        val suggestedFileName: String
    ) : SourceArchiveDownloadResult()

    data class Error(val message: String) : SourceArchiveDownloadResult()
    data object Cancelled : SourceArchiveDownloadResult()
}

sealed class ReadmeFetchResult {
    data class Updated(val content: String, val etag: String?) : ReadmeFetchResult()
    data class NotModified(val etag: String?) : ReadmeFetchResult()
    data class ApiError(val httpCode: Int, val message: String) : ReadmeFetchResult()
    data class NetworkError(val message: String) : ReadmeFetchResult()
}

/**
 * Handles public GitHub Release update checks, historical release browsing,
 * numeric semantic version comparison, APK & source code archive downloads,
 * and safe FileProvider-based sharing/installation against the public repository.
 */
object AppUpdateManager {
    const val GITHUB_OWNER = "419728"
    const val GITHUB_REPO = "CampusFlow-Public"
    const val GITHUB_REPO_SLUG = "$GITHUB_OWNER/$GITHUB_REPO"
    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val RELEASES_LIST_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=15"
    const val RELEASES_HISTORY_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=30"
    const val README_API_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/readme"
    const val DEFAULT_CHECK_INTERVAL_DAYS = 7
    val CHECK_INTERVAL_OPTIONS_DAYS = listOf(0, 3, 7, 14, 30)

    private const val GITHUB_API_VERSION = "2022-11-28"
    private const val MAX_REDIRECTS = 5
    private const val UPDATE_CACHE_DIR = "updates"
    private const val SOURCE_ARCHIVE_CACHE_DIR = "source_archives"

    private val apiClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    /**
     * Parses a version string/tag (e.g. "V4.1.5", "v1.10.0", "4.2.0-beta.1") into
     * numeric segments and an optional pre-release label.
     */
    data class ParsedVersion(
        val segments: List<Int>,
        val prerelease: String? = null
    )

    fun parseVersion(raw: String): ParsedVersion {
        val cleaned = raw.trim()
            .dropWhile { it == 'v' || it == 'V' || it.isWhitespace() }
            .substringBefore('+')

        val prereleasePart = if ('-' in cleaned) {
            cleaned.substringAfter('-').trim().ifEmpty { null }
        } else {
            null
        }
        val corePart = cleaned.substringBefore('-').trim()

        val numbers = corePart.split('.')
            .mapNotNull { part ->
                val digits = part.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
            .ifEmpty { listOf(0) }

        return ParsedVersion(segments = numbers, prerelease = prereleasePart)
    }

    /**
     * Compares two version tags numerically (NOT lexicographically).
     * Returns > 0 if [remoteTag] is newer than [currentVersion],
     * 0 if equal, < 0 if older.
     *
     * Examples:
     * - "V4.10.0" vs "V4.2.0" -> > 0
     * - "v1.10.0" vs "v1.2.0" -> > 0
     * - "V4.1.5" vs "4.1.5" -> 0
     * - "V4.1.5" vs "V4.1.5-beta.1" -> > 0
     */
    fun compareVersions(remoteTag: String, currentVersion: String): Int {
        val a = parseVersion(remoteTag)
        val b = parseVersion(currentVersion)
        val maxLen = maxOf(a.segments.size, b.segments.size)

        for (i in 0 until maxLen) {
            val segA = a.segments.getOrElse(i) { 0 }
            val segB = b.segments.getOrElse(i) { 0 }
            if (segA != segB) {
                return segA.compareTo(segB)
            }
        }

        // Same numeric tuple: stable release (null prerelease) > prerelease
        return when {
            a.prerelease == null && b.prerelease == null -> 0
            a.prerelease == null && b.prerelease != null -> 1
            a.prerelease != null && b.prerelease == null -> -1
            else -> comparePrerelease(a.prerelease!!, b.prerelease!!)
        }
    }

    private fun comparePrerelease(a: String, b: String): Int {
        val partsA = a.split('.')
        val partsB = b.split('.')
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val partA = partsA.getOrNull(i) ?: return -1
            val partB = partsB.getOrNull(i) ?: return 1
            val numA = partA.toIntOrNull()
            val numB = partB.toIntOrNull()
            val cmp = when {
                numA != null && numB != null -> numA.compareTo(numB)
                numA != null && numB == null -> -1
                numA == null && numB != null -> 1
                else -> partA.compareTo(partB, ignoreCase = true)
            }
            if (cmp != 0) return cmp
        }
        return 0
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String = BuildConfig.VERSION_NAME): Boolean {
        return compareVersions(remoteTag, currentVersion) > 0
    }

    fun formatVersionTag(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "V${BuildConfig.VERSION_NAME}"
        return if (trimmed.startsWith("V") || trimmed.startsWith("v")) {
            "V" + trimmed.drop(1)
        } else {
            "V$trimmed"
        }
    }

    fun isCheckDue(
        lastCheckedTimestampMs: Long,
        intervalDays: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (intervalDays <= 0) return false
        if (lastCheckedTimestampMs <= 0L) return true
        val intervalMs = intervalDays.toLong() * TimeUnit.DAYS.toMillis(1)
        return (nowMs - lastCheckedTimestampMs) >= intervalMs
    }

    fun formatIntervalLabel(days: Int): String = when (days) {
        0 -> "關閉自動檢查"
        3 -> "每 3 天"
        7 -> "每 7 天（每週）"
        14 -> "每 14 天（雙週）"
        30 -> "每 30 天（每月）"
        else -> "每 $days 天"
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "未知大小"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(java.util.Locale.US, "%.1f MB", mb)
        } else {
            String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0)
        }
    }

    private fun parseReleaseObject(root: JSONObject): GitHubReleaseInfo? {
        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null

        val releaseName = root.optString("name", "").trim().ifEmpty { tagName }
        val body = root.optString("body", "").trim()
        val publishedAt = root.optString("published_at", "").trim()
        val htmlUrl = root.optString("html_url", "").trim()
        val isPrerelease = root.optBoolean("prerelease", false)

        val assetsArray = root.optJSONArray("assets")
        var chosenApk: GitHubReleaseAsset? = null
        if (assetsArray != null) {
            for (i in 0 until assetsArray.length()) {
                val item = assetsArray.optJSONObject(i) ?: continue
                val name = item.optString("name", "").trim()
                val apiUrl = item.optString("url", "").trim()
                val id = item.optLong("id", -1L)
                val size = item.optLong("size", 0L)
                val contentType = item.optString("content_type", "")
                val browserDownloadUrl = item.optString("browser_download_url", "").trim()
                if (name.lowercase().endsWith(".apk") &&
                    (browserDownloadUrl.startsWith("https://") || apiUrl.startsWith("https://"))
                ) {
                    val candidate = GitHubReleaseAsset(
                        id = id,
                        name = name,
                        sizeBytes = size,
                        apiUrl = apiUrl,
                        contentType = contentType,
                        browserDownloadUrl = browserDownloadUrl
                    )
                    // Prefer release APK over other APKs if multiple exist
                    if (chosenApk == null || name.lowercase().contains("release")) {
                        chosenApk = candidate
                    }
                }
            }
        }

        val zipballUrl = root.optString("zipball_url", "").trim()
        val tarballUrl = root.optString("tarball_url", "").trim()

        return GitHubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            body = body,
            publishedAt = publishedAt,
            htmlUrl = htmlUrl,
            apkAsset = chosenApk,
            isPrerelease = isPrerelease,
            zipballUrl = zipballUrl,
            tarballUrl = tarballUrl
        )
    }

    /**
     * Parses a GitHub `/releases/latest` JSON payload into [GitHubReleaseInfo].
     */
    fun parseLatestReleaseJson(jsonText: String): GitHubReleaseInfo? {
        return try {
            parseReleaseObject(JSONObject(jsonText))
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses a GitHub `/releases` JSON array, filtering out drafts, and returns all
     * published stable & pre-release versions sorted by semantic version descending.
     */
    fun parseReleasesListJson(jsonText: String): List<GitHubReleaseInfo> {
        return try {
            val array = JSONArray(jsonText)
            val list = mutableListOf<GitHubReleaseInfo>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft", false)) continue
                val parsed = parseReleaseObject(obj) ?: continue
                list.add(parsed)
            }
            list.sortedWith { a, b -> compareVersions(b.tagName, a.tagName) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Parses a GitHub `/releases` JSON array, filtering out drafts (and pre-releases
     * when [includePrerelease] is false), and selects the highest semantic version.
     */
    fun parseLatestReleaseFromListJson(
        jsonText: String,
        includePrerelease: Boolean
    ): GitHubReleaseInfo? {
        return parseReleasesListJson(jsonText)
            .firstOrNull { includePrerelease || !it.isPrerelease }
    }

    /**
     * Fetches up to 30 non-draft historical releases (both stable and pre-release) from the public GitHub repo.
     */
    suspend fun fetchReleasesHistory(
        currentVersion: String = BuildConfig.VERSION_NAME
    ): ReleasesHistoryResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(RELEASES_HISTORY_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
            .header("User-Agent", "CampusFlow-Public/$currentVersion Android")
            .get()
            .build()

        try {
            apiClient.newCall(request).execute().use { response ->
                when (val code = response.code) {
                    200 -> {
                        val bodyText = response.body?.string().orEmpty()
                        val releases = parseReleasesListJson(bodyText)
                        ReleasesHistoryResult.Success(releases = releases)
                    }
                    403 -> ReleasesHistoryResult.ApiError(
                        httpCode = 403,
                        message = "已達 GitHub 公開 API 存取上限（403，每小時 60 次），請稍後再試。"
                    )
                    404 -> ReleasesHistoryResult.ApiError(
                        httpCode = 404,
                        message = "目前公開儲存庫尚無已發布的 Release（404）。"
                    )
                    else -> ReleasesHistoryResult.NetworkError(
                        "讀取歷史版本失敗（HTTP $code），請稍後再試。"
                    )
                }
            }
        } catch (_: UnknownHostException) {
            ReleasesHistoryResult.NetworkError("無法連線至 GitHub，請檢查網路連線狀態。")
        } catch (_: SocketTimeoutException) {
            ReleasesHistoryResult.NetworkError("連線 GitHub 逾時，請稍後再試。")
        } catch (_: IOException) {
            ReleasesHistoryResult.NetworkError("網路傳輸失敗，請稍後重試。")
        } catch (_: Exception) {
            ReleasesHistoryResult.NetworkError("讀取歷史版本時發生未預期錯誤，請稍後再試。")
        }
    }

    /**
     * Calls the public GitHub Releases API without authentication.
     * - When [includePrerelease] is false: calls `/releases/latest` (stable releases only).
     * - When [includePrerelease] is true: calls `/releases?per_page=15` and picks the highest
     *   non-draft semantic version (including Pre-release builds).
     */
    suspend fun fetchLatestRelease(
        currentVersion: String = BuildConfig.VERSION_NAME,
        includePrerelease: Boolean = false
    ): ReleaseCheckResult = withContext(Dispatchers.IO) {
        val targetUrl = if (includePrerelease) RELEASES_LIST_API_URL else LATEST_RELEASE_API_URL
        val request = Request.Builder()
            .url(targetUrl)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
            .header("User-Agent", "CampusFlow-Public/$currentVersion Android")
            .get()
            .build()

        try {
            apiClient.newCall(request).execute().use { response ->
                val code = response.code
                when (code) {
                    200 -> {
                        val bodyText = response.body?.string().orEmpty()
                        val release = if (includePrerelease) {
                            parseLatestReleaseFromListJson(bodyText, includePrerelease = true)
                        } else {
                            parseLatestReleaseJson(bodyText)
                        } ?: return@withContext ReleaseCheckResult.ParseError(
                            if (includePrerelease) {
                                "公開儲存庫目前尚無可用的正式版或測試版 Release。"
                            } else {
                                "無法解析 GitHub Release 回傳資料，請稍後再試。"
                            }
                        )
                        val hasUpdate = isNewerVersion(release.tagName, currentVersion)
                        ReleaseCheckResult.Success(release = release, isUpdateAvailable = hasUpdate)
                    }
                    403 -> ReleaseCheckResult.ApiError(
                        httpCode = 403,
                        message = "已達 GitHub 公開 API 存取上限（403，每小時 60 次），請稍後再試。"
                    )
                    404 -> ReleaseCheckResult.ApiError(
                        httpCode = 404,
                        message = "目前尚未發布任何正式版本（404），請稍後再檢查。"
                    )
                    else -> ReleaseCheckResult.NetworkError(
                        "GitHub 伺服器回傳異常狀態碼（HTTP $code），請稍後再試。"
                    )
                }
            }
        } catch (_: UnknownHostException) {
            ReleaseCheckResult.NetworkError("無法連線至 GitHub，請檢查網路連線狀態。")
        } catch (_: SocketTimeoutException) {
            ReleaseCheckResult.NetworkError("連線 GitHub 逾時，請稍後再試。")
        } catch (_: IOException) {
            ReleaseCheckResult.NetworkError("網路傳輸失敗，請稍後重試。")
        } catch (_: Exception) {
            ReleaseCheckResult.NetworkError("檢查更新時發生未預期錯誤，請稍後再試。")
        }
    }

    /**
     * Fetches the repository README.md from the public GitHub REST API as raw Markdown.
     * Supports conditional requests via [cachedEtag] (`If-None-Match` -> `304 Not Modified`)
     * to minimize bandwidth and public API quota usage.
     */
    suspend fun fetchReadme(
        cachedEtag: String? = null,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): ReadmeFetchResult = withContext(Dispatchers.IO) {
        val reqBuilder = Request.Builder()
            .url(README_API_URL)
            .header("Accept", "application/vnd.github.raw+json")
            .header("X-GitHub-Api-Version", GITHUB_API_VERSION)
            .header("User-Agent", "CampusFlow-Public/$currentVersion Android")
            .get()

        val cleanEtag = cachedEtag?.trim().orEmpty()
        if (cleanEtag.isNotEmpty()) {
            reqBuilder.header("If-None-Match", cleanEtag)
        }

        try {
            apiClient.newCall(reqBuilder.build()).execute().use { response ->
                val respEtag = response.header("ETag")
                when (val code = response.code) {
                    200 -> {
                        val content = response.body?.string().orEmpty()
                        if (content.isBlank()) {
                            ReadmeFetchResult.NetworkError("GitHub 回傳的 README 內容為空白。")
                        } else {
                            ReadmeFetchResult.Updated(content = content, etag = respEtag)
                        }
                    }
                    304 -> ReadmeFetchResult.NotModified(etag = respEtag ?: cachedEtag)
                    403 -> ReadmeFetchResult.ApiError(
                        httpCode = 403,
                        message = "已達 GitHub 公開 API 存取上限（403），目前保留離線版本。"
                    )
                    404 -> ReadmeFetchResult.ApiError(
                        httpCode = 404,
                        message = "找不到 README（404）：公開儲存庫尚未建立 README.md。"
                    )
                    else -> ReadmeFetchResult.NetworkError(
                        "同步說明失敗（HTTP $code），目前保留既有版本。"
                    )
                }
            }
        } catch (_: UnknownHostException) {
            ReadmeFetchResult.NetworkError("無法連線至 GitHub，目前顯示離線版本。")
        } catch (_: SocketTimeoutException) {
            ReadmeFetchResult.NetworkError("連線 GitHub 逾時，目前顯示離線版本。")
        } catch (_: IOException) {
            ReadmeFetchResult.NetworkError("網路傳輸失敗，目前顯示離線版本。")
        } catch (_: Exception) {
            ReadmeFetchResult.NetworkError("同步說明時發生未預期錯誤，目前顯示離線版本。")
        }
    }

    /**
     * Downloads a public GitHub Release APK asset (prefers `browser_download_url`,
     * falls back to the asset API URL with `Accept: application/octet-stream`).
     */
    suspend fun downloadReleaseApk(
        context: Context,
        release: GitHubReleaseInfo,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        val asset = release.apkAsset
            ?: return@withContext ApkDownloadResult.Error("此 Release 未包含可下載的 .apk 安裝檔。")

        val updatesDir = File(context.cacheDir, UPDATE_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }

        // Clean up any stale APKs or partial downloads before starting
        clearCachedUpdateFiles(context)

        val fileName = buildSafeApkFileName(release.tagName)
        val targetFile = File(updatesDir, fileName)
        val partFile = File(updatesDir, "$fileName.part")

        var currentUrl = asset.preferredDownloadUrl()
        var redirectCount = 0

        try {
            while (redirectCount <= MAX_REDIRECTS) {
                if (!currentCoroutineContext().isActive) {
                    partFile.delete()
                    return@withContext ApkDownloadResult.Cancelled
                }

                val parsedUri = Uri.parse(currentUrl)
                if (!parsedUri.scheme.equals("https", ignoreCase = true)) {
                    partFile.delete()
                    return@withContext ApkDownloadResult.Error("下載網址非安全 HTTPS 連線，已中止下載。")
                }

                val reqBuilder = Request.Builder()
                    .url(currentUrl)
                    .header("Accept", "application/octet-stream")
                    .header("User-Agent", "CampusFlow-Public/${BuildConfig.VERSION_NAME} Android")
                    .get()

                downloadClient.newCall(reqBuilder.build()).execute().use { response ->
                    val code = response.code
                    if (code in setOf(301, 302, 303, 307, 308)) {
                        val location = response.header("Location")?.trim()
                            ?: return@withContext ApkDownloadResult.Error("下載重導向缺少目標網址。")
                        currentUrl = location
                        redirectCount++
                        return@use
                    }

                    if (code == 403 || code == 404) {
                        partFile.delete()
                        return@withContext ApkDownloadResult.Error(
                            if (code == 403) {
                                "下載遭限制（HTTP 403）：已達 GitHub 公開 API 速率上限，請稍後重試。"
                            } else {
                                "找不到此版本的安裝檔（HTTP 404）。"
                            }
                        )
                    }

                    if (!response.isSuccessful) {
                        partFile.delete()
                        return@withContext ApkDownloadResult.Error("下載失敗（HTTP $code），請稍後再試。")
                    }

                    val body = response.body
                        ?: return@withContext ApkDownloadResult.Error("伺服器未回傳檔案內容。")

                    val expectedTotal = body.contentLength().takeIf { it > 0L } ?: asset.sizeBytes
                    var downloaded = 0L
                    val buffer = ByteArray(16 * 1024)
                    var lastReportTime = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            while (true) {
                                if (!currentCoroutineContext().isActive) {
                                    partFile.delete()
                                    return@withContext ApkDownloadResult.Cancelled
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                if (now - lastReportTime >= 100L || downloaded == expectedTotal) {
                                    lastReportTime = now
                                    onProgress(downloaded, expectedTotal)
                                }
                            }
                            output.flush()
                        }
                    }

                    if (!isValidApkZipHeader(partFile)) {
                        partFile.delete()
                        return@withContext ApkDownloadResult.Error("下載的檔案不是有效的 APK 格式，請確認 Release 附件。")
                    }

                    if (targetFile.exists()) targetFile.delete()
                    val renamed = partFile.renameTo(targetFile)
                    if (!renamed) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                    onProgress(targetFile.length(), targetFile.length())
                    return@withContext ApkDownloadResult.Success(targetFile)
                }
            }

            partFile.delete()
            ApkDownloadResult.Error("下載重導向次數過多，已中止下載。")
        } catch (_: UnknownHostException) {
            partFile.delete()
            ApkDownloadResult.Error("無法連線至下載伺服器，請檢查網路。")
        } catch (_: SocketTimeoutException) {
            partFile.delete()
            ApkDownloadResult.Error("APK 下載逾時，請稍後重試。")
        } catch (_: IOException) {
            partFile.delete()
            ApkDownloadResult.Error("下載中斷或儲存空間不足，請稍後重試。")
        } catch (_: Exception) {
            partFile.delete()
            ApkDownloadResult.Error("下載安裝檔時發生錯誤，請稍後重試。")
        }
    }

    fun buildSafeApkFileName(tagName: String): String {
        val safeTag = tagName.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "release" }
        return "CampusFlow-Public-$safeTag.apk"
    }

    fun buildSafeSourceArchiveFileName(tagName: String, format: SourceArchiveFormat): String {
        val safeTag = tagName.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "release" }
        return "CampusFlow-Public-src-$safeTag.${format.extension}"
    }

    /**
     * Downloads the tagged source code archive (ZIP or TAR.GZ) for a specified public [release].
     */
    suspend fun downloadReleaseSourceArchive(
        context: Context,
        release: GitHubReleaseInfo,
        format: SourceArchiveFormat = SourceArchiveFormat.ZIP,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit
    ): SourceArchiveDownloadResult = withContext(Dispatchers.IO) {
        val archivesDir = File(context.cacheDir, SOURCE_ARCHIVE_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }

        clearCachedSourceArchives(context)

        val fileName = buildSafeSourceArchiveFileName(release.tagName, format)
        val targetFile = File(archivesDir, fileName)
        val partFile = File(archivesDir, "$fileName.part")

        var currentUrl = release.effectiveSourceArchiveUrl(format)
        var redirectCount = 0

        try {
            while (redirectCount <= MAX_REDIRECTS) {
                if (!currentCoroutineContext().isActive) {
                    partFile.delete()
                    return@withContext SourceArchiveDownloadResult.Cancelled
                }

                val parsedUri = Uri.parse(currentUrl)
                if (!parsedUri.scheme.equals("https", ignoreCase = true)) {
                    partFile.delete()
                    return@withContext SourceArchiveDownloadResult.Error("原始碼下載網址非安全 HTTPS 連線，已中止下載。")
                }

                val reqBuilder = Request.Builder()
                    .url(currentUrl)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "CampusFlow-Public/${BuildConfig.VERSION_NAME} Android")
                    .get()

                downloadClient.newCall(reqBuilder.build()).execute().use { response ->
                    val code = response.code
                    if (code in setOf(301, 302, 303, 307, 308)) {
                        val location = response.header("Location")?.trim()
                            ?: return@withContext SourceArchiveDownloadResult.Error("原始碼下載重導向缺少目標網址。")
                        currentUrl = location
                        redirectCount++
                        return@use
                    }

                    if (code == 403 || code == 404) {
                        partFile.delete()
                        return@withContext SourceArchiveDownloadResult.Error(
                            if (code == 403) {
                                "原始碼下載遭限制（HTTP 403）：已達 GitHub 公開 API 速率上限，請稍後重試。"
                            } else {
                                "找不到此版本的原始碼標籤（HTTP 404）。"
                            }
                        )
                    }

                    if (!response.isSuccessful) {
                        partFile.delete()
                        return@withContext SourceArchiveDownloadResult.Error("原始碼下載失敗（HTTP $code），請稍後再試。")
                    }

                    val body = response.body
                        ?: return@withContext SourceArchiveDownloadResult.Error("伺服器未回傳原始碼檔案內容。")

                    val expectedTotal = body.contentLength().takeIf { it > 0L } ?: -1L
                    var downloaded = 0L
                    val buffer = ByteArray(16 * 1024)
                    var lastReportTime = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            while (true) {
                                if (!currentCoroutineContext().isActive) {
                                    partFile.delete()
                                    return@withContext SourceArchiveDownloadResult.Cancelled
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                if (now - lastReportTime >= 100L || (expectedTotal > 0L && downloaded == expectedTotal)) {
                                    lastReportTime = now
                                    onProgress(downloaded, expectedTotal)
                                }
                            }
                            output.flush()
                        }
                    }

                    val headerValid = when (format) {
                        SourceArchiveFormat.ZIP -> isValidApkZipHeader(partFile)
                        SourceArchiveFormat.TAR_GZ -> isValidGzipHeader(partFile)
                    }
                    if (!headerValid) {
                        partFile.delete()
                        return@withContext SourceArchiveDownloadResult.Error(
                            "下載的檔案不是有效的 ${format.label} 原始碼封存格式，請稍後重試。"
                        )
                    }

                    if (targetFile.exists()) targetFile.delete()
                    val renamed = partFile.renameTo(targetFile)
                    if (!renamed) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }
                    onProgress(targetFile.length(), targetFile.length())
                    return@withContext SourceArchiveDownloadResult.Success(
                        archiveFile = targetFile,
                        format = format,
                        suggestedFileName = fileName
                    )
                }
            }

            partFile.delete()
            SourceArchiveDownloadResult.Error("原始碼下載重導向次數過多，已中止下載。")
        } catch (_: UnknownHostException) {
            partFile.delete()
            SourceArchiveDownloadResult.Error("無法連線至 GitHub 下載伺服器，請檢查網路。")
        } catch (_: SocketTimeoutException) {
            partFile.delete()
            SourceArchiveDownloadResult.Error("原始碼下載逾時，請稍後重試。")
        } catch (_: IOException) {
            partFile.delete()
            SourceArchiveDownloadResult.Error("下載中斷或儲存空間不足，請稍後重試。")
        } catch (_: Exception) {
            partFile.delete()
            SourceArchiveDownloadResult.Error("下載原始碼時發生錯誤，請稍後重試。")
        }
    }

    internal fun isValidApkZipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4) return false
        return try {
            val header = ByteArray(4)
            file.inputStream().use { it.read(header) }
            header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()
        } catch (_: Exception) {
            false
        }
    }

    internal fun isValidGzipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 2) return false
        return try {
            val header = ByteArray(2)
            file.inputStream().use { it.read(header) }
            header[0] == 0x1F.toByte() && header[1] == 0x8B.toByte()
        } catch (_: Exception) {
            false
        }
    }

    fun clearCachedUpdateFiles(context: Context) {
        try {
            val dir = File(context.cacheDir, UPDATE_CACHE_DIR)
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Exception) {
        }
    }

    fun clearCachedSourceArchives(context: Context) {
        try {
            val dir = File(context.cacheDir, SOURCE_ARCHIVE_CACHE_DIR)
            if (dir.exists() && dir.isDirectory) {
                dir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Exception) {
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createInstallApkIntent(context: Context, apkFile: File): Intent {
        val authority = "${context.packageName}.fileprovider"
        val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun createShareFileIntent(context: Context, file: File, mimeType: String): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
