package com.example.ui.screens

import com.example.ui.components.GlassOutlinedButton
import com.example.ui.components.GlassButton

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.MarkdownText
import com.example.ui.theme.ScoreFailRed
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.viewmodel.ReleaseHistoryFilter
import com.example.ui.viewmodel.ReleaseHistoryUiState
import com.example.util.AppUpdateManager
import com.example.util.GitHubReleaseInfo
import com.example.util.SourceArchiveFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Dedicated "歷史版本與原始碼" screen allowing users to:
 * 1. Browse all historical GitHub Releases and view full Markdown release notes.
 * 2. Download any historical release APK (install, SAF save-as, or share).
 * 3. Download source code archives (ZIP / TAR.GZ) for any specified release (SAF save-as or share).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseHistorySubScreen(
    historyState: ReleaseHistoryUiState,
    onRefresh: () -> Unit,
    onSelectFilter: (ReleaseHistoryFilter) -> Unit,
    onDownloadApk: (GitHubReleaseInfo, (File) -> Unit) -> Unit,
    onCancelApkDownload: () -> Unit,
    onDownloadSource: (GitHubReleaseInfo, SourceArchiveFormat) -> Unit,
    onCancelSourceDownload: () -> Unit,
    onClearDownloadCache: () -> Unit,
    onClearMessages: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedRelease by remember { mutableStateOf<GitHubReleaseInfo?>(null) }

    // Pending cached file to copy into user-chosen SAF destination
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    fun copyCachedFileToSafUri(uri: Uri?) {
        val source = pendingSaveFile
        pendingSaveFile = null
        if (uri == null || source == null || !source.exists()) return
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        source.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    } != null
                } catch (_: Exception) {
                    false
                }
            }
            Toast.makeText(
                context,
                if (saved) "檔案已成功儲存至指定位置" else "儲存檔案失敗，請重試",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri -> copyCachedFileToSafUri(uri) }

    val saveZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(SourceArchiveFormat.ZIP.mimeType)
    ) { uri -> copyCachedFileToSafUri(uri) }

    val saveTarGzLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(SourceArchiveFormat.TAR_GZ.mimeType)
    ) { uri -> copyCachedFileToSafUri(uri) }

    val hasCachedDownloads = historyState.downloadedApkPath != null || historyState.downloadedSourcePath != null

    Column(modifier = Modifier.fillMaxSize()) {
        // Filter & action bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ReleaseHistoryFilter.entries.size) { index ->
                            val filter = ReleaseHistoryFilter.entries[index]
                            val selected = historyState.filter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(filter) },
                                label = {
                                    Text(
                                        text = filter.label,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                modifier = Modifier.testTag("release_filter_${filter.name.lowercase()}")
                            )
                        }
                    }

                    if (hasCachedDownloads) {
                        IconButton(
                            onClick = onClearDownloadCache,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("clear_release_cache_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = "清除下載暫存檔",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefresh,
                        enabled = !historyState.isLoading,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("refresh_release_history_button")
                    ) {
                        if (historyState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "重新載入歷史版本清單",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Text(
                    text = "目前安裝 V${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · 點擊任一版本可檢視完整更新說明、下載 APK 或原始碼",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Content body
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            historyState.statusMessage?.let { msg ->
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ScorePassGreen.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = ScorePassGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            historyState.errorMessage?.let { err ->
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            val visibleReleases = historyState.filteredReleases
            if (historyState.isLoading && visibleReleases.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 3.dp)
                            Text(
                                text = "正在載入歷史版本清單…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (historyState.hasLoadedOnce && visibleReleases.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                modifier = Modifier.size(44.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "目前篩選條件下沒有符合的版本紀錄",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val latestOverallTag = historyState.releases.firstOrNull()?.tagName
                itemsIndexed(
                    items = visibleReleases,
                    key = { _, item -> item.tagName }
                ) { _, release ->
                    val isCurrent = AppUpdateManager.compareVersions(release.tagName, BuildConfig.VERSION_NAME) == 0
                    val isLatest = release.tagName == latestOverallTag
                    ReleaseHistoryListCard(
                        release = release,
                        isCurrentInstalled = isCurrent,
                        isLatestRelease = isLatest,
                        onClick = {
                            onClearMessages()
                            selectedRelease = release
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Release detail ModalBottomSheet
    selectedRelease?.let { release ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                if (!historyState.isDownloadingApk && !historyState.isDownloadingSource) {
                    selectedRelease = null
                }
            },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ReleaseDetailSheetContent(
                release = release,
                historyState = historyState,
                onDownloadApk = onDownloadApk,
                onCancelApkDownload = onCancelApkDownload,
                onSaveApkAs = { file ->
                    pendingSaveFile = file
                    saveApkLauncher.launch(AppUpdateManager.buildSafeApkFileName(release.tagName))
                },
                onDownloadSource = onDownloadSource,
                onCancelSourceDownload = onCancelSourceDownload,
                onSaveSourceAs = { file, format, suggestedName ->
                    pendingSaveFile = file
                    when (format) {
                        SourceArchiveFormat.ZIP -> saveZipLauncher.launch(suggestedName)
                        SourceArchiveFormat.TAR_GZ -> saveTarGzLauncher.launch(suggestedName)
                    }
                },
                onClose = {
                    if (!historyState.isDownloadingApk && !historyState.isDownloadingSource) {
                        selectedRelease = null
                    }
                }
            )
        }
    }
}

@Composable
private fun ReleaseHistoryListCard(
    release: GitHubReleaseInfo,
    isCurrentInstalled: Boolean,
    isLatestRelease: Boolean,
    onClick: () -> Unit
) {
    val formattedTag = AppUpdateManager.formatVersionTag(release.tagName)
    val publishDate = release.publishedAt.takeIf { it.length >= 10 }?.take(10) ?: "未知日期"
    val previewLine = remember(release.body) {
        release.body
            .lineSequence()
            .map { it.trim().removePrefix("#").removePrefix("-").removePrefix("*").trim() }
            .firstOrNull { it.isNotBlank() && !it.startsWith("[!") }
            ?: "點擊檢視此版本的更新說明與檔案下載"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("release_history_item_${release.tagName}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isCurrentInstalled) {
            BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        } else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formattedTag,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(8.dp))

                if (isCurrentInstalled) {
                    ReleaseBadgePill(
                        text = "目前安裝",
                        bg = MaterialTheme.colorScheme.primaryContainer,
                        fg = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else if (isLatestRelease) {
                    ReleaseBadgePill(
                        text = "最新",
                        bg = ScorePassGreen.copy(alpha = 0.16f),
                        fg = ScorePassGreen
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }

                if (release.isPrerelease) {
                    ReleaseBadgePill(
                        text = "Pre-release",
                        bg = TcfshGoldAccent.copy(alpha = 0.18f),
                        fg = TcfshGoldAccent
                    )
                }

                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "檢視版本詳情",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (release.releaseName.isNotBlank() && !release.releaseName.equals(release.tagName, ignoreCase = true) && !release.releaseName.equals(formattedTag, ignoreCase = true)) {
                Text(
                    text = release.releaseName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = previewLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "發布於 $publishDate",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val apkAsset = release.apkAsset
                if (apkAsset != null) {
                    Text(
                        text = "· APK ${AppUpdateManager.formatFileSize(apkAsset.sizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = TcfshBlueAccent
                    )
                } else {
                    Text(
                        text = "· 無 APK 附件",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "· 原始碼",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun ReleaseDetailSheetContent(
    release: GitHubReleaseInfo,
    historyState: ReleaseHistoryUiState,
    onDownloadApk: (GitHubReleaseInfo, (File) -> Unit) -> Unit,
    onCancelApkDownload: () -> Unit,
    onSaveApkAs: (File) -> Unit,
    onDownloadSource: (GitHubReleaseInfo, SourceArchiveFormat) -> Unit,
    onCancelSourceDownload: () -> Unit,
    onSaveSourceAs: (File, SourceArchiveFormat, String) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val formattedTag = AppUpdateManager.formatVersionTag(release.tagName)
    val publishDate = release.publishedAt.takeIf { it.length >= 10 }?.take(10) ?: "未知日期"
    val versionCmp = remember(release.tagName) {
        AppUpdateManager.compareVersions(release.tagName, BuildConfig.VERSION_NAME)
    }
    var selectedSourceFormat by remember(release.tagName) { mutableStateOf(SourceArchiveFormat.ZIP) }
    var needsInstallPermissionPrompt by remember(release.tagName) { mutableStateOf(false) }

    val isDownloadingThisApk = historyState.isDownloadingApk && historyState.activeApkDownloadTag == release.tagName
    val downloadedApkFile = remember(historyState.downloadedApkTag, historyState.downloadedApkPath, release.tagName) {
        if (historyState.downloadedApkTag == release.tagName && !historyState.downloadedApkPath.isNullOrBlank()) {
            File(historyState.downloadedApkPath).takeIf { it.exists() }
        } else null
    }

    val isDownloadingThisSource = historyState.isDownloadingSource && historyState.activeSourceDownloadTag == release.tagName
    val downloadedSourceFile = remember(
        historyState.downloadedSourceTag,
        historyState.downloadedSourcePath,
        historyState.downloadedSourceFormat,
        release.tagName,
        selectedSourceFormat
    ) {
        if (historyState.downloadedSourceTag == release.tagName &&
            historyState.downloadedSourceFormat == selectedSourceFormat &&
            !historyState.downloadedSourcePath.isNullOrBlank()
        ) {
            File(historyState.downloadedSourcePath).takeIf { it.exists() }
        } else null
    }

    fun launchInstaller(file: File) {
        if (!AppUpdateManager.canRequestPackageInstalls(context)) {
            needsInstallPermissionPrompt = true
            return
        }
        needsInstallPermissionPrompt = false
        try {
            context.startActivity(AppUpdateManager.createInstallApkIntent(context, file))
        } catch (_: Exception) {
            Toast.makeText(context, "無法啟動系統安裝程式，請確認安裝權限後重試。", Toast.LENGTH_LONG).show()
        }
    }

    fun shareFile(file: File, mimeType: String, title: String) {
        try {
            val intent = AppUpdateManager.createShareFileIntent(context, file, mimeType)
            context.startActivity(android.content.Intent.createChooser(intent, title))
        } catch (_: Exception) {
            Toast.makeText(context, "找不到可接收此檔案的應用程式。", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formattedTag,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    when {
                        versionCmp == 0 -> ReleaseBadgePill(
                            text = "目前安裝",
                            bg = MaterialTheme.colorScheme.primaryContainer,
                            fg = MaterialTheme.colorScheme.primary
                        )
                        versionCmp > 0 -> ReleaseBadgePill(
                            text = "較新版本",
                            bg = ScorePassGreen.copy(alpha = 0.16f),
                            fg = ScorePassGreen
                        )
                        else -> ReleaseBadgePill(
                            text = "歷史舊版",
                            bg = MaterialTheme.colorScheme.surfaceVariant,
                            fg = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (release.isPrerelease) {
                        ReleaseBadgePill(
                            text = "Pre-release",
                            bg = TcfshGoldAccent.copy(alpha = 0.18f),
                            fg = TcfshGoldAccent
                        )
                    }
                }
                if (release.releaseName.isNotBlank() && !release.releaseName.equals(release.tagName, ignoreCase = true)) {
                    Text(
                        text = release.releaseName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "發布日期：$publishDate · ${AppUpdateManager.GITHUB_REPO_SLUG}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onClose,
                enabled = !isDownloadingThisApk && !isDownloadingThisSource
            ) {
                Icon(Icons.Default.Close, contentDescription = "關閉詳情")
            }
        }

        // 1. Release Notes Card (Markdown)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "版本更新說明",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                MarkdownText(
                    markdown = release.body.ifBlank { "此版本未填寫詳細更新說明。" },
                    baseTextStyle = MaterialTheme.typography.bodySmall,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    blockSpacing = 8.dp,
                    modifier = Modifier.testTag("history_release_notes_markdown")
                )
            }
        }

        // 2. Historical APK Download Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ScorePassGreen.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Android,
                            contentDescription = null,
                            tint = ScorePassGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "下載此版本 APK 安裝檔",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val asset = release.apkAsset
                        Text(
                            text = if (asset != null) {
                                "${asset.name}（${AppUpdateManager.formatFileSize(asset.sizeBytes)}）"
                            } else {
                                "此 Release 未附加 .apk 安裝檔"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (versionCmp < 0 && release.apkAsset != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TcfshGoldAccent.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "降級提示：此版本低於目前安裝的 V${BuildConfig.VERSION_NAME}。Android 系統通常不允許直接覆蓋降級安裝，可先「另存 APK」留存，或解除安裝現有版本後再安裝。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (isDownloadingThisApk) {
                    val progress = historyState.apkDownloadProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "下載 APK 中 ${(progress * 100).toInt()}%（${AppUpdateManager.formatFileSize(historyState.apkBytesRead)} / ${AppUpdateManager.formatFileSize(historyState.apkTotalBytes)}）",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "下載 APK 中…（已接收 ${AppUpdateManager.formatFileSize(historyState.apkBytesRead)}）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    GlassOutlinedButton(
                        onClick = onCancelApkDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("history_cancel_apk_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("取消下載 APK")
                    }
                } else if (downloadedApkFile != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ScorePassGreen.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (needsInstallPermissionPrompt) {
                                "APK 已下載完成，請先允許「安裝未知應用程式」權限後即可安裝。"
                            } else {
                                "APK 已下載完成（${AppUpdateManager.formatFileSize(downloadedApkFile.length())}），可直接安裝、另存或分享。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    if (needsInstallPermissionPrompt) {
                        GlassButton(
                            onClick = {
                                context.startActivity(AppUpdateManager.createUnknownSourcesSettingsIntent(context))
                                needsInstallPermissionPrompt = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("前往開啟安裝權限", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        GlassButton(
                            onClick = { launchInstaller(downloadedApkFile) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("history_install_apk_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("立即安裝 APK", fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassOutlinedButton(
                            onClick = { onSaveApkAs(downloadedApkFile) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("history_save_apk_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("另存 APK")
                        }
                        GlassOutlinedButton(
                            onClick = {
                                shareFile(
                                    downloadedApkFile,
                                    "application/vnd.android.package-archive",
                                    "分享 CampusFlow-Public $formattedTag APK"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("history_share_apk_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("分享 APK")
                        }
                    }
                } else {
                    GlassButton(
                        onClick = { onDownloadApk(release) { /* Ready in sheet for install / save / share */ } },
                        enabled = release.apkAsset != null && !historyState.isDownloadingApk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("history_download_apk_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("下載 $formattedTag APK", fontWeight = FontWeight.Bold)
                    }
                }

                historyState.apkErrorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // 3. Source Code Archive Download Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(TcfshBlueAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Code,
                            contentDescription = null,
                            tint = TcfshBlueAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "下載此版本原始碼",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = AppUpdateManager.buildSafeSourceArchiveFileName(release.tagName, selectedSourceFormat),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // ZIP / TAR.GZ selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceArchiveFormat.entries.forEach { format ->
                        val isSelected = selectedSourceFormat == format
                        FilterChip(
                            selected = isSelected,
                            onClick = { if (!isDownloadingThisSource) selectedSourceFormat = format },
                            label = {
                                Text(
                                    text = "${format.label} (.${format.extension})",
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("source_format_${format.name.lowercase()}")
                        )
                    }
                }

                if (isDownloadingThisSource) {
                    val progress = historyState.sourceDownloadProgress
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "下載原始碼中 ${(progress * 100).toInt()}%（${AppUpdateManager.formatFileSize(historyState.sourceBytesRead)} / ${AppUpdateManager.formatFileSize(historyState.sourceTotalBytes)}）",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Text(
                            text = "下載原始碼中…（已接收 ${AppUpdateManager.formatFileSize(historyState.sourceBytesRead)}）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    GlassOutlinedButton(
                        onClick = onCancelSourceDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("history_cancel_source_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("取消下載原始碼")
                    }
                } else if (downloadedSourceFile != null) {
                    val suggestedName = historyState.downloadedSourceFileName
                        ?: AppUpdateManager.buildSafeSourceArchiveFileName(release.tagName, selectedSourceFormat)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ScorePassGreen.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "原始碼封存已下載完成（${AppUpdateManager.formatFileSize(downloadedSourceFile.length())}），可透過系統檔案選擇器另存至本機或分享。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassButton(
                            onClick = { onSaveSourceAs(downloadedSourceFile, selectedSourceFormat, suggestedName) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("history_save_source_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("另存檔案", fontWeight = FontWeight.Bold)
                        }
                        GlassOutlinedButton(
                            onClick = {
                                shareFile(
                                    downloadedSourceFile,
                                    selectedSourceFormat.mimeType,
                                    "分享 CampusFlow-Public $formattedTag 原始碼"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("history_share_source_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("分享檔案")
                        }
                    }
                } else {
                    GlassOutlinedButton(
                        onClick = { onDownloadSource(release, selectedSourceFormat) },
                        enabled = !historyState.isDownloadingSource,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("history_download_source_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "下載 $formattedTag 原始碼 (${selectedSourceFormat.label})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                historyState.sourceErrorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseBadgePill(
    text: String,
    bg: Color,
    fg: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
