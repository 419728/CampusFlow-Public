package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.MarkdownText
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.viewmodel.AppUpdateUiState
import com.example.ui.viewmodel.ReadmeDocSource
import com.example.ui.viewmodel.ReadmeDocUiState
import com.example.util.AppUpdateManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Reorganized "關於" Hub screen separating 檢查更新, 使用說明（README）,
 * and 歷史版本與原始碼 into dedicated, independent sub-pages.
 */
@Composable
fun AboutHubSubScreen(
    updateState: AppUpdateUiState,
    readmeState: ReadmeDocUiState,
    onOpenUpdate: () -> Unit,
    onOpenReadme: () -> Unit,
    onOpenReleaseHistory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand & version hero card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "學伴 CampusFlow",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "V${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = AppUpdateManager.GITHUB_REPO_SLUG,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (updateState.availableRelease != null) {
                    val tag = AppUpdateManager.formatVersionTag(updateState.availableRelease.tagName)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ScorePassGreen.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenUpdate)
                            .testTag("about_hub_available_update_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.NewReleases,
                                contentDescription = null,
                                tint = ScorePassGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "發現新版本 $tag，點擊前往檢查更新",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = ScorePassGreen,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = ScorePassGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Section 1: 檢查更新 (dedicated sub-page)
        val freq = AppUpdateManager.formatIntervalLabel(updateState.checkIntervalDays)
        val updateSubtitle = when {
            updateState.availableRelease != null -> {
                val tag = AppUpdateManager.formatVersionTag(updateState.availableRelease.tagName)
                "發現新版本 $tag · 公開儲存庫自動更新"
            }
            else -> "公開儲存庫 · $freq"
        }

        AboutHubMenuCard(
            icon = Icons.Outlined.SystemUpdate,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBg = MaterialTheme.colorScheme.primaryContainer,
            title = "檢查更新",
            subtitle = updateSubtitle,
            badgeText = if (updateState.availableRelease != null) "有新版本" else null,
            badgeColor = ScorePassGreen,
            onClick = onOpenUpdate,
            modifier = Modifier.testTag("about_menu_update")
        )

        // Section 2: 使用說明 (dedicated README sub-page)
        val readmeSubtitle = when (readmeState.source) {
            ReadmeDocSource.REMOTE_SYNCED -> "已同步最新 README · ${formatReadmeTimestamp(readmeState.lastSyncTimestamp)}"
            ReadmeDocSource.CACHED -> "本地快取 README · ${formatReadmeTimestamp(readmeState.lastSyncTimestamp)}"
            ReadmeDocSource.BUNDLED_DEFAULT -> "目前顯示內建預設說明 · 可手動從 GitHub 同步"
        }

        AboutHubMenuCard(
            icon = Icons.Outlined.Description,
            iconTint = TcfshBlueAccent,
            iconBg = TcfshBlueAccent.copy(alpha = 0.14f),
            title = "使用說明（README）",
            subtitle = readmeSubtitle,
            badgeText = null,
            badgeColor = TcfshBlueAccent,
            onClick = onOpenReadme,
            modifier = Modifier.testTag("about_menu_readme")
        )

        // Section 3: 歷史版本與原始碼 (dedicated sub-page)
        AboutHubMenuCard(
            icon = Icons.Outlined.History,
            iconTint = TcfshGoldAccent,
            iconBg = TcfshGoldAccent.copy(alpha = 0.16f),
            title = "歷史版本與原始碼",
            subtitle = "瀏覽各版本更新說明、下載歷史版本 APK 與指定版本原始碼（ZIP / TAR.GZ）",
            badgeText = null,
            badgeColor = TcfshGoldAccent,
            onClick = onOpenReleaseHistory,
            modifier = Modifier.testTag("about_menu_releases")
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun AboutHubMenuCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    badgeText: String?,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = badgeColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "開啟$title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Dedicated standalone "使用說明（README）" sub-page.
 */
@Composable
fun AboutReadmeSubScreen(
    readmeState: ReadmeDocUiState,
    checkIntervalDays: Int,
    onRefreshManual: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Status & manual refresh card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val (badgeText, badgeBg, badgeFg) = when (readmeState.source) {
                            ReadmeDocSource.REMOTE_SYNCED -> Triple(
                                "已同步最新",
                                ScorePassGreen.copy(alpha = 0.14f),
                                ScorePassGreen
                            )
                            ReadmeDocSource.CACHED -> Triple(
                                "本地快取",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.primary
                            )
                            ReadmeDocSource.BUNDLED_DEFAULT -> Triple(
                                "內建預設說明",
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = badgeFg,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("readme_source_badge")
                            )
                        }
                        Text(
                            text = "README.md",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val syncInfo = buildString {
                        if (readmeState.lastSyncTimestamp > 0L) {
                            append("同步於 ${formatReadmeTimestamp(readmeState.lastSyncTimestamp)}")
                        } else {
                            append("尚未從 GitHub 同步")
                        }
                        append(" · ")
                        append(AppUpdateManager.formatIntervalLabel(checkIntervalDays))
                    }
                    Text(
                        text = syncInfo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onRefreshManual,
                    enabled = !readmeState.isLoading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("refresh_readme_button")
                ) {
                    if (readmeState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "立即同步 README 說明",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Status / Error feedback banner
        readmeState.statusMessage?.let { msg ->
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

        readmeState.errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Markdown rendered README card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            MarkdownText(
                markdown = readmeState.content.ifBlank { "尚無可用的說明內容。" },
                baseTextStyle = MaterialTheme.typography.bodyMedium,
                textColor = MaterialTheme.colorScheme.onSurface,
                blockSpacing = 10.dp,
                modifier = Modifier
                    .padding(18.dp)
                    .testTag("readme_markdown_content")
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun formatReadmeTimestamp(ts: Long): String {
    if (ts <= 0L) return "尚未同步"
    return try {
        val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }
        sdf.format(Date(ts))
    } catch (_: Exception) {
        "尚未同步"
    }
}
