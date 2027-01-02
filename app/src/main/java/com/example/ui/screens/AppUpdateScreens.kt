package com.example.ui.screens

import com.example.ui.components.GlassOutlinedButton
import com.example.ui.components.GlassButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.MarkdownText
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.viewmodel.AppUpdateUiState
import com.example.util.AppUpdateManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun AppUpdateSettingsSubScreen(
    updateState: AppUpdateUiState,
    onSetIntervalDays: (Int) -> Unit,
    onToggleIncludePrerelease: (Boolean) -> Unit = {},
    onCheckNow: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenReleaseHistory: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Current Version & Status Overview Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = stringResource(R.string.update_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "目前版本 V${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Build ${BuildConfig.VERSION_CODE} · ${AppUpdateManager.GITHUB_REPO_SLUG}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ScorePassGreen.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "公開儲存庫",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = ScorePassGreen,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "上次檢查時間",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatUpdateTimestamp(updateState.lastCheckedTimestamp),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (updateState.availableRelease != null) {
                    val newTag = AppUpdateManager.formatVersionTag(updateState.availableRelease.tagName)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_available_update_banner")
                            .clickable(onClick = onOpenUpdateDialog)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.NewReleases,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "發現新版本 $newTag",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    if (updateState.availableRelease.isPrerelease) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = TcfshGoldAccent.copy(alpha = 0.22f)
                                        ) {
                                            Text(
                                                text = "Pre-release",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = TcfshGoldAccent,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "點擊查看更新說明並下載安裝",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "查看更新",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // 2. Check Frequency & Manual Check Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "自動檢查頻率（僅前景啟動）",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "到達設定間隔後，僅會在您開啟 App 時自動檢查一次版本更新與 README 使用說明，不會在背景消耗任何網路流量。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppUpdateManager.CHECK_INTERVAL_OPTIONS_DAYS.forEach { days ->
                        val selected = updateState.checkIntervalDays == days
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = if (selected) {
                                BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("update_interval_option_$days")
                                .clickable { onSetIntervalDays(days) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = null
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = AppUpdateManager.formatIntervalLabel(days),
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Pre-release update channel toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "接收測試版更新（Pre-release）",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TcfshGoldAccent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Beta",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TcfshGoldAccent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Text(
                            text = "開啟後檢查更新會包含 GitHub 上的測試版（如 beta / rc）；若目前為測試版則預設開啟。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = updateState.includePrereleaseUpdates,
                        onCheckedChange = onToggleIncludePrerelease,
                        modifier = Modifier.testTag("toggle_prerelease_updates_switch")
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                GlassButton(
                    onClick = onCheckNow,
                    enabled = !updateState.isCheckingUpdate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("check_update_now_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    if (updateState.isCheckingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("正在檢查更新…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("立即檢查更新", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }

                updateState.checkStatusMessage?.let { status ->
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                updateState.checkErrorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // 4. Shortcut to Historical Releases & Source Archives
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenReleaseHistory)
                .testTag("update_open_release_history_card"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(TcfshGoldAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = TcfshGoldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "歷史版本與原始碼下載",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "查看各版本更新說明、下載歷史 APK 或指定版本原始碼（ZIP / TAR.GZ）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "前往歷史版本與原始碼",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun AppUpdateAvailableDialog(
    updateState: AppUpdateUiState,
    onDismiss: () -> Unit,
    onSkipVersion: () -> Unit,
    onStartDownload: ((File) -> Unit) -> Unit,
    onCancelDownload: () -> Unit
) {
    val release = updateState.availableRelease ?: return
    val context = LocalContext.current
    val remoteTag = AppUpdateManager.formatVersionTag(release.tagName)
    val apkAsset = release.apkAsset
    val downloadedFile = remember(updateState.downloadedApkPath) {
        updateState.downloadedApkPath?.let { File(it) }?.takeIf { it.exists() }
    }
    var needsInstallPermissionPrompt by remember { mutableStateOf(false) }

    fun launchInstaller(file: File) {
        if (!AppUpdateManager.canRequestPackageInstalls(context)) {
            needsInstallPermissionPrompt = true
            return
        }
        needsInstallPermissionPrompt = false
        try {
            val intent = AppUpdateManager.createInstallApkIntent(context, file)
            context.startActivity(intent)
        } catch (_: Exception) {
            android.widget.Toast.makeText(
                context,
                "無法啟動系統安裝程式，請確認安裝權限後重試。",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!updateState.isDownloadingApk) onDismiss()
        },
        icon = {
            Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "發現新版本 $remoteTag",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "V${BuildConfig.VERSION_NAME} → $remoteTag",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (release.isPrerelease) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = TcfshGoldAccent.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "Pre-release 測試版",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = TcfshGoldAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val metaParts = buildList {
                    if (release.publishedAt.length >= 10) add("發布日期：${release.publishedAt.take(10)}")
                    if (apkAsset != null && apkAsset.sizeBytes > 0L) {
                        add("大小：${AppUpdateManager.formatFileSize(apkAsset.sizeBytes)}")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "更新說明",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp, max = 240.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        MarkdownText(
                            markdown = release.body.ifBlank { "此版本未填寫詳細更新說明。" },
                            baseTextStyle = MaterialTheme.typography.bodySmall,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            blockSpacing = 6.dp,
                            modifier = Modifier.testTag("release_notes_markdown")
                        )
                    }
                }

                if (apkAsset == null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "此 Release 尚未附加 .apk 安裝檔，請稍後再試或聯繫作者。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (updateState.isDownloadingApk) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val progress = updateState.downloadProgress
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            val pct = (progress * 100).toInt()
                            Text(
                                text = "下載中 $pct%（${AppUpdateManager.formatFileSize(updateState.downloadBytesRead)} / ${AppUpdateManager.formatFileSize(updateState.downloadTotalBytes)}）",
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
                                text = "下載中…（已接收 ${AppUpdateManager.formatFileSize(updateState.downloadBytesRead)}）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (downloadedFile != null && !updateState.isDownloadingApk) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ScorePassGreen.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (needsInstallPermissionPrompt) {
                                "安裝檔已下載完成。請先允許本 App「安裝未知應用程式」權限，再點擊「立即安裝」即可直接覆蓋更新。"
                            } else {
                                "安裝檔已下載完成（${AppUpdateManager.formatFileSize(downloadedFile.length())}），可直接覆蓋更新並保留資料。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                updateState.downloadErrorMessage?.let { err ->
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
        },
        confirmButton = {
            when {
                updateState.isDownloadingApk -> {
                    GlassOutlinedButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.testTag("cancel_apk_download_button")
                    ) {
                        Text("取消下載")
                    }
                }
                downloadedFile != null && needsInstallPermissionPrompt -> {
                    GlassButton(
                        onClick = {
                            context.startActivity(AppUpdateManager.createUnknownSourcesSettingsIntent(context))
                            needsInstallPermissionPrompt = false
                        },
                        modifier = Modifier.testTag("open_install_permission_button")
                    ) {
                        Text("前往開啟安裝權限")
                    }
                }
                downloadedFile != null -> {
                    GlassButton(
                        onClick = { launchInstaller(downloadedFile) },
                        modifier = Modifier.testTag("install_downloaded_apk_button")
                    ) {
                        Text("立即安裝", fontWeight = FontWeight.Bold)
                    }
                }
                else -> {
                    GlassButton(
                        onClick = {
                            onStartDownload { file -> launchInstaller(file) }
                        },
                        enabled = apkAsset != null,
                        modifier = Modifier.testTag("download_update_apk_button")
                    ) {
                        Text("立即下載更新", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            if (!updateState.isDownloadingApk) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onSkipVersion,
                        modifier = Modifier.testTag("skip_update_version_button")
                    ) {
                        Text("略過此版")
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dismiss_update_dialog_button")
                    ) {
                        Text("稍後提醒")
                    }
                }
            }
        }
    )
}

private fun formatUpdateTimestamp(ts: Long): String {
    if (ts <= 0L) return "尚未檢查"
    val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN).apply {
        timeZone = TimeZone.getTimeZone("Asia/Taipei")
    }
    return sdf.format(Date(ts))
}
