package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.ReleaseHistoryFilter
import com.example.util.AppUpdateManager
import com.example.util.GitHubReleaseInfo
import com.example.util.SourceArchiveFormat
import java.io.File

private enum class GuestSubScreen {
    HUB,
    HELP_GUIDE,
    ABOUT_HUB,
    ABOUT_UPDATE,
    ABOUT_README,
    ABOUT_RELEASES
}

/**
 * Unauthenticated 「協助與關於」 entry accessible from both the first-launch Disclaimer
 * and the Login screen so users can read FAQs/README, browse release history, and check for updates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestHelpAboutScreen(
    uiState: MainUiState,
    onClose: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onSetUpdateCheckIntervalDays: (Int) -> Unit,
    onToggleIncludePrerelease: (Boolean) -> Unit,
    onCheckForAppUpdateManual: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onRefreshReadmeManual: () -> Unit,
    onLoadReleaseHistory: (Boolean) -> Unit,
    onSetReleaseHistoryFilter: (ReleaseHistoryFilter) -> Unit,
    onDownloadHistoricalApk: (GitHubReleaseInfo, (File) -> Unit) -> Unit,
    onCancelHistoricalApkDownload: () -> Unit,
    onDownloadReleaseSource: (GitHubReleaseInfo, SourceArchiveFormat) -> Unit,
    onCancelReleaseSourceDownload: () -> Unit,
    onClearReleaseHistoryCache: () -> Unit,
    onClearReleaseHistoryMessages: () -> Unit
) {
    var subScreen by remember { mutableStateOf(GuestSubScreen.HUB) }

    LaunchedEffect(subScreen) {
        if (subScreen == GuestSubScreen.ABOUT_RELEASES) {
            onLoadReleaseHistory(false)
        }
    }

    fun navigateBack() {
        subScreen = when (subScreen) {
            GuestSubScreen.ABOUT_UPDATE,
            GuestSubScreen.ABOUT_README,
            GuestSubScreen.ABOUT_RELEASES -> GuestSubScreen.ABOUT_HUB
            GuestSubScreen.HELP_GUIDE,
            GuestSubScreen.ABOUT_HUB -> GuestSubScreen.HUB
            GuestSubScreen.HUB -> {
                onClose()
                GuestSubScreen.HUB
            }
        }
    }

    BackHandler { navigateBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when (subScreen) {
                            GuestSubScreen.HUB -> "協助與關於"
                            GuestSubScreen.HELP_GUIDE -> "使用教學與常見問題"
                            GuestSubScreen.ABOUT_HUB -> "關於與版本更新"
                            GuestSubScreen.ABOUT_UPDATE -> "檢查更新"
                            GuestSubScreen.ABOUT_README -> "使用說明"
                            GuestSubScreen.ABOUT_RELEASES -> "歷史版本與原始碼"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { navigateBack() },
                        modifier = Modifier.testTag("guest_help_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (subScreen) {
                GuestSubScreen.HUB -> {
                    val availableRelease = uiState.appUpdate.availableRelease
                    val hasUpdate = availableRelease != null
                    val aboutSubtitle = if (availableRelease != null) {
                        val tag = AppUpdateManager.formatVersionTag(availableRelease.tagName)
                        "發現新版本 $tag · 更新、README 與歷史版本"
                    } else {
                        val intervalLabel = AppUpdateManager.formatIntervalLabel(uiState.appUpdate.checkIntervalDays)
                        "檢查更新（$intervalLabel）、README、歷史版本與原始碼"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "尚未登入也能查看常見問題、閱讀使用說明與檢查 App 更新。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        GuestMenuCard(
                            icon = Icons.AutoMirrored.Filled.HelpOutline,
                            iconTint = TcfshBlueAccent,
                            title = "使用教學與常見問題",
                            subtitle = "桌面小工具、iCal 行事曆訂閱、通知權限與登入排解",
                            badgeText = null,
                            badgeColor = TcfshBlueAccent,
                            testTag = "guest_menu_help_guide",
                            onClick = { subScreen = GuestSubScreen.HELP_GUIDE }
                        )

                        GuestMenuCard(
                            icon = if (hasUpdate) Icons.Default.SystemUpdate else Icons.Default.Info,
                            iconTint = if (hasUpdate) ScorePassGreen else MaterialTheme.colorScheme.primary,
                            title = "關於與版本更新",
                            subtitle = aboutSubtitle,
                            badgeText = if (hasUpdate) "有新版本" else null,
                            badgeColor = ScorePassGreen,
                            testTag = "guest_menu_about",
                            onClick = { subScreen = GuestSubScreen.ABOUT_HUB }
                        )
                    }
                }
                GuestSubScreen.HELP_GUIDE -> {
                    HelpGuideSubScreen(
                        uiState = uiState,
                        onRunDiagnostics = onRunDiagnostics,
                        onOpenNotifications = { subScreen = GuestSubScreen.ABOUT_README },
                        onOpenReadme = { subScreen = GuestSubScreen.ABOUT_README }
                    )
                }
                GuestSubScreen.ABOUT_HUB -> {
                    AboutHubSubScreen(
                        updateState = uiState.appUpdate,
                        readmeState = uiState.readmeDoc,
                        onOpenUpdate = { subScreen = GuestSubScreen.ABOUT_UPDATE },
                        onOpenReadme = { subScreen = GuestSubScreen.ABOUT_README },
                        onOpenReleaseHistory = { subScreen = GuestSubScreen.ABOUT_RELEASES }
                    )
                }
                GuestSubScreen.ABOUT_UPDATE -> {
                    AppUpdateSettingsSubScreen(
                        updateState = uiState.appUpdate,
                        onSetIntervalDays = onSetUpdateCheckIntervalDays,
                        onToggleIncludePrerelease = onToggleIncludePrerelease,
                        onCheckNow = onCheckForAppUpdateManual,
                        onOpenUpdateDialog = onOpenUpdateDialog,
                        onOpenReleaseHistory = { subScreen = GuestSubScreen.ABOUT_RELEASES }
                    )
                }
                GuestSubScreen.ABOUT_README -> {
                    AboutReadmeSubScreen(
                        readmeState = uiState.readmeDoc,
                        checkIntervalDays = uiState.appUpdate.checkIntervalDays,
                        onRefreshManual = onRefreshReadmeManual
                    )
                }
                GuestSubScreen.ABOUT_RELEASES -> {
                    ReleaseHistorySubScreen(
                        historyState = uiState.releaseHistory,
                        onRefresh = { onLoadReleaseHistory(true) },
                        onSelectFilter = onSetReleaseHistoryFilter,
                        onDownloadApk = onDownloadHistoricalApk,
                        onCancelApkDownload = onCancelHistoricalApkDownload,
                        onDownloadSource = onDownloadReleaseSource,
                        onCancelSourceDownload = onCancelReleaseSourceDownload,
                        onClearDownloadCache = onClearReleaseHistoryCache,
                        onClearMessages = onClearReleaseHistoryMessages
                    )
                }
            }
        }
    }
}

@Composable
private fun GuestMenuCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String?,
    badgeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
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
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = badgeColor.copy(alpha = 0.14f)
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
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}
