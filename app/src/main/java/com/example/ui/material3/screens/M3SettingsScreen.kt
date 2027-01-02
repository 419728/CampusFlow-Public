package com.example.ui.material3.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.model.*
import com.example.ui.material3.components.*
import com.example.ui.material3.theme.LocalM3SemanticColors
import com.example.ui.screens.*
import com.example.ui.viewmodel.MainUiState
import com.example.ui.viewmodel.ReleaseHistoryFilter
import com.example.util.AppUpdateManager
import com.example.util.ExamReportFormat
import com.example.util.ExamReportRequestOptions
import com.example.util.GitHubReleaseInfo
import com.example.util.SourceArchiveFormat
import java.io.File

private enum class M3SettingsRoute {
    MAIN,
    SCORES_REPORTS_HUB,
    REPORT_EXAM_EXPORT,
    REPORT_GROUP_DISTRIBUTION,
    REPORT_SCHOOL_DIST_ANALYSIS,
    REPORT_SUBJECT_RANK_ANALYSIS,
    NOTIFICATIONS,
    NOTIF_MORNING,
    NOTIF_CALENDAR,
    NOTIF_SCORE,
    SECURITY,
    SERVER_CONNECTION,
    CACHE_SYNC,
    SYSTEM_LOGS,
    APPEARANCE,
    HELP_GUIDE,
    ABOUT_HUB,
    ABOUT_UPDATE,
    ABOUT_README,
    ABOUT_RELEASES
}

/**
 * Brand-new standalone Google Material 3 Settings screen with Pixel-style grouped cards,
 * full UI Theme switcher (Miuix Liquid Glass vs Google Material 3), Light/Dark mode,
 * Material You dynamic color toggle, and routing to all app features.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3SettingsScreen(
    uiState: MainUiState,
    onLogout: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetUiTheme: (AppUiTheme) -> Unit,
    onSetM3DynamicColor: (Boolean) -> Unit,
    onUpdateServerConfig: (String, String) -> Unit,
    onToggleMorningNotif: (Boolean) -> Unit = {},
    onSetMorningTime: (Int, Int) -> Unit = { _, _ -> },
    onToggleMorningSkipHolidays: (Boolean) -> Unit = {},
    onPreviewMorningNotif: () -> Unit = {},
    onToggleCalendarNotif: (Boolean) -> Unit = {},
    onSetCalendarLeadMinutes: (Int) -> Unit = {},
    onToggleCalendarAutoSync: (Boolean) -> Unit = {},
    onSetCalendarAutoSyncFrequencyHours: (Int) -> Unit = {},
    onPreviewCalendarNotif: () -> Unit = {},
    onToggleScoreNotification: (Boolean) -> Unit = {},
    onSelectTargetMonitoredExam: (String, String, Int) -> Unit = { _, _, _ -> },
    onSetScanDurationDays: (Int) -> Unit = {},
    onSetScanFrequencyHours: (Int) -> Unit = {},
    onTriggerTestScan: () -> Unit = {},
    onSyncCurrentPassword: (String?) -> Unit = {},
    onUpdatePassword: (String, Boolean) -> Unit = { _, _ -> },
    onClearPasswordUpdateState: () -> Unit = {},
    onSetMonitoringMode: (ScanMonitoringMode) -> Unit = {},
    onUpdateExamScheduleConfig: (ExamScheduleConfig) -> Unit = {},
    onSetCacheDurationDays: (Int) -> Unit = {},
    onSetBiometricVerifyIntervalDays: (Int) -> Unit = {},
    onManualFullSync: () -> Unit = {},
    onSetAutoRefreshExpiredData: (Boolean) -> Unit = {},
    onSelectLogCategory: (SystemLogCategory) -> Unit = {},
    onRefreshSystemLogs: () -> Unit = {},
    onClearSystemLogs: () -> Unit = {},
    onGetSystemLogsExportText: () -> String = { "" },
    onSetUpdateCheckIntervalDays: (Int) -> Unit = {},
    onToggleIncludePrerelease: (Boolean) -> Unit = {},
    onCheckForAppUpdateManual: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onRefreshReadmeManual: () -> Unit = {},
    onInitReportExport: () -> Unit = {},
    onSelectReportExportSemester: (SemesterInfo) -> Unit = {},
    onSelectReportExportExam: (ExamItem) -> Unit = {},
    onSelectReportExportFormat: (ExamReportFormat) -> Unit = {},
    onUpdateReportExportCustomFormat: (String) -> Unit = {},
    onUpdateReportExportOptions: (ExamReportRequestOptions) -> Unit = {},
    onResetReportExportOptions: () -> Unit = {},
    onExportExamReport: () -> Unit = {},
    onClearExportedReportTemp: () -> Unit = {},
    onInitGroupDistribution: () -> Unit = {},
    onSelectGroupDistSemester: (SemesterInfo) -> Unit = {},
    onSelectGroupDistExam: (ExamItem) -> Unit = {},
    onSelectGroupDistDept: (String) -> Unit = {},
    onToggleGroupDistCustomDept: (Boolean) -> Unit = {},
    onUpdateGroupDistCustomDept: (String) -> Unit = {},
    onSelectGroupDistOptionalFormat: (ExamReportFormat?) -> Unit = {},
    onUpdateGroupDistCustomFormat: (String) -> Unit = {},
    onExportGroupDistribution: () -> Unit = {},
    onClearGroupDistributionTemp: () -> Unit = {},
    onToggleSchoolDistEnabled: (Boolean) -> Unit = {},
    onSetSchoolDistSyncMode: (SchoolDistributionSyncMode) -> Unit = {},
    onSetSchoolDistDefaultDept: (String) -> Unit = {},
    onAnalyzeSpecificExamSchoolDist: (SemesterInfo, ExamItem, String) -> Unit = { _, _, _ -> },
    onClearSchoolDistCache: () -> Unit = {},
    onDismissSchoolDistMessage: () -> Unit = {},
    onToggleSubjectRankEnabled: (Boolean) -> Unit = {},
    onSetSubjectRankSyncMode: (SchoolDistributionSyncMode) -> Unit = {},
    onUpdateSubjectRankOptions: (ExamReportRequestOptions) -> Unit = {},
    onResetSubjectRankOptions: () -> Unit = {},
    onAnalyzeSpecificExamSubjectRank: (SemesterInfo, ExamItem) -> Unit = { _, _ -> },
    onClearSubjectRankCache: () -> Unit = {},
    onDismissSubjectRankMessage: () -> Unit = {},
    onToggleLiveScoreWeighted: (Boolean) -> Unit = {},
    onLoadReleaseHistory: (Boolean) -> Unit = {},
    onSetReleaseHistoryFilter: (ReleaseHistoryFilter) -> Unit = {},
    onDownloadHistoricalApk: (GitHubReleaseInfo, (File) -> Unit) -> Unit = { _, _ -> },
    onCancelHistoricalApkDownload: () -> Unit = {},
    onDownloadReleaseSource: (GitHubReleaseInfo, SourceArchiveFormat) -> Unit = { _, _ -> },
    onCancelReleaseSourceDownload: () -> Unit = {},
    onClearReleaseHistoryCache: () -> Unit = {},
    onClearReleaseHistoryMessages: () -> Unit = {},
    onRunDiagnostics: () -> Unit = {},
    onDismissDiagnostics: () -> Unit = {},
    onClearCachedData: () -> Unit = {},
    onRefreshWidgets: () -> Unit = {}
) {
    val context = LocalContext.current
    var route by remember { mutableStateOf(M3SettingsRoute.MAIN) }
    var logsOrigin by remember { mutableStateOf(M3SettingsRoute.MAIN) }

    var showServerConfigDialog by remember { mutableStateOf(false) }
    var showPasswordSyncDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showExamDateDialog by remember { mutableStateOf<Pair<Int, String>?>(null) }

    LaunchedEffect(route) {
        when (route) {
            M3SettingsRoute.SYSTEM_LOGS -> onRefreshSystemLogs()
            M3SettingsRoute.REPORT_EXAM_EXPORT -> onInitReportExport()
            M3SettingsRoute.REPORT_GROUP_DISTRIBUTION,
            M3SettingsRoute.REPORT_SCHOOL_DIST_ANALYSIS,
            M3SettingsRoute.REPORT_SUBJECT_RANK_ANALYSIS -> onInitGroupDistribution()
            M3SettingsRoute.ABOUT_RELEASES -> onLoadReleaseHistory(false)
            else -> Unit
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun navigateBack() {
        route = when (route) {
            M3SettingsRoute.REPORT_EXAM_EXPORT,
            M3SettingsRoute.REPORT_GROUP_DISTRIBUTION,
            M3SettingsRoute.REPORT_SCHOOL_DIST_ANALYSIS,
            M3SettingsRoute.REPORT_SUBJECT_RANK_ANALYSIS -> M3SettingsRoute.SCORES_REPORTS_HUB
            M3SettingsRoute.NOTIF_MORNING,
            M3SettingsRoute.NOTIF_CALENDAR,
            M3SettingsRoute.NOTIF_SCORE -> M3SettingsRoute.NOTIFICATIONS
            M3SettingsRoute.SYSTEM_LOGS -> logsOrigin
            M3SettingsRoute.ABOUT_UPDATE,
            M3SettingsRoute.ABOUT_README,
            M3SettingsRoute.ABOUT_RELEASES -> M3SettingsRoute.ABOUT_HUB
            else -> M3SettingsRoute.MAIN
        }
    }

    BackHandler(enabled = route != M3SettingsRoute.MAIN) { navigateBack() }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Text(
                        text = when (route) {
                            M3SettingsRoute.MAIN -> "設定"
                            M3SettingsRoute.SCORES_REPORTS_HUB -> "成績與報表設定"
                            M3SettingsRoute.REPORT_EXAM_EXPORT -> "期中考成績單匯出"
                            M3SettingsRoute.REPORT_GROUP_DISTRIBUTION -> "段考類組組距下載"
                            M3SettingsRoute.REPORT_SCHOOL_DIST_ANALYSIS -> "段考組距自動分析"
                            M3SettingsRoute.REPORT_SUBJECT_RANK_ANALYSIS -> "段考單科排名分析"
                            M3SettingsRoute.NOTIFICATIONS -> "通知提醒中心"
                            M3SettingsRoute.NOTIF_MORNING -> "晨間課程提醒"
                            M3SettingsRoute.NOTIF_CALENDAR -> "學校行事曆通知與同步"
                            M3SettingsRoute.NOTIF_SCORE -> "段考新成績推播通知"
                            M3SettingsRoute.SECURITY -> "帳號與安全驗證"
                            M3SettingsRoute.SERVER_CONNECTION -> "校務連線與伺服器"
                            M3SettingsRoute.CACHE_SYNC -> "快取與資料同步"
                            M3SettingsRoute.SYSTEM_LOGS -> "系統運作與連線日誌"
                            M3SettingsRoute.APPEARANCE -> "外觀與主題"
                            M3SettingsRoute.HELP_GUIDE -> "使用教學與常見問題"
                            M3SettingsRoute.ABOUT_HUB -> "關於與版本更新"
                            M3SettingsRoute.ABOUT_UPDATE -> "檢查更新"
                            M3SettingsRoute.ABOUT_README -> "使用說明"
                            M3SettingsRoute.ABOUT_RELEASES -> "歷史版本與原始碼"
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    if (route != M3SettingsRoute.MAIN) {
                        IconButton(
                            onClick = { navigateBack() },
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (route) {
                M3SettingsRoute.MAIN -> M3SettingsMainContent(
                    uiState = uiState,
                    onNavigate = { target ->
                        if (target == M3SettingsRoute.SYSTEM_LOGS) {
                            logsOrigin = M3SettingsRoute.MAIN
                            onSelectLogCategory(SystemLogCategory.ALL)
                            onRefreshSystemLogs()
                        }
                        route = target
                    },
                    onLogoutClick = { showLogoutConfirm = true }
                )
                M3SettingsRoute.APPEARANCE -> M3AppearanceSubScreen(
                    uiState = uiState,
                    onSetThemeMode = onSetThemeMode,
                    onSetUiTheme = onSetUiTheme,
                    onSetM3DynamicColor = onSetM3DynamicColor
                )
                M3SettingsRoute.SECURITY -> M3SecuritySubScreen(
                    uiState = uiState,
                    onSetBiometricInterval = onSetBiometricVerifyIntervalDays,
                    onSyncPassword = { onSyncCurrentPassword(null) },
                    onShowPasswordDialog = {
                        onClearPasswordUpdateState()
                        showPasswordSyncDialog = true
                    }
                )
                M3SettingsRoute.SERVER_CONNECTION -> M3ServerConnectionSubScreen(
                    uiState = uiState,
                    onShowServerConfig = { showServerConfigDialog = true },
                    onRunDiagnostics = onRunDiagnostics
                )
                M3SettingsRoute.CACHE_SYNC -> M3CacheSyncSubScreen(
                    uiState = uiState,
                    onSetCacheDuration = onSetCacheDurationDays,
                    onSetAutoRefreshExpiredData = onSetAutoRefreshExpiredData,
                    onManualSync = onManualFullSync,
                    onClearCachedData = onClearCachedData,
                    onRefreshWidgets = onRefreshWidgets
                )
                M3SettingsRoute.SYSTEM_LOGS -> M3SystemLogsSubScreen(
                    uiState = uiState,
                    onSelectCategory = onSelectLogCategory,
                    onRefreshLogs = onRefreshSystemLogs,
                    onClearLogs = onClearSystemLogs,
                    onGetExportText = onGetSystemLogsExportText
                )
                M3SettingsRoute.SCORES_REPORTS_HUB -> ScoresReportsHubSubScreen(
                    liveScoreUseWeighted = uiState.liveScoreUseWeighted,
                    onToggleLiveScoreWeighted = onToggleLiveScoreWeighted,
                    schoolDistSyncModeTitle = uiState.schoolDistribution.syncMode.title,
                    schoolDistDeptLabel = uiState.schoolDistribution.defaultDeptLabel,
                    subjectRankSyncModeTitle = uiState.subjectRank.syncMode.title,
                    subjectRankStatLabel = uiState.subjectRank.statRankLabel,
                    onOpenExamReportTool = { route = M3SettingsRoute.REPORT_EXAM_EXPORT },
                    onOpenGroupDistributionTool = { route = M3SettingsRoute.REPORT_GROUP_DISTRIBUTION },
                    onOpenSchoolDistAnalysisTool = { route = M3SettingsRoute.REPORT_SCHOOL_DIST_ANALYSIS },
                    onOpenSubjectRankAnalysisTool = { route = M3SettingsRoute.REPORT_SUBJECT_RANK_ANALYSIS }
                )
                M3SettingsRoute.REPORT_EXAM_EXPORT -> ExperimentalLabsSubScreen(
                    semesters = uiState.semesters,
                    exportState = uiState.examReportExport,
                    onSelectSemester = onSelectReportExportSemester,
                    onSelectExam = onSelectReportExportExam,
                    onSelectFormat = onSelectReportExportFormat,
                    onUpdateCustomFormat = onUpdateReportExportCustomFormat,
                    onUpdateOptions = onUpdateReportExportOptions,
                    onResetOptions = onResetReportExportOptions,
                    onExportReport = onExportExamReport,
                    onClearTempCache = onClearExportedReportTemp
                )
                M3SettingsRoute.REPORT_GROUP_DISTRIBUTION -> GroupDistributionLabSubScreen(
                    semesters = uiState.semesters,
                    distState = uiState.groupDistributionExport,
                    onSelectSemester = onSelectGroupDistSemester,
                    onSelectExam = onSelectGroupDistExam,
                    onSelectDept = onSelectGroupDistDept,
                    onToggleCustomDept = onToggleGroupDistCustomDept,
                    onUpdateCustomDept = onUpdateGroupDistCustomDept,
                    onSelectOptionalFormat = onSelectGroupDistOptionalFormat,
                    onUpdateCustomFormat = onUpdateGroupDistCustomFormat,
                    onExportReport = onExportGroupDistribution,
                    onClearTempCache = onClearGroupDistributionTemp
                )
                M3SettingsRoute.REPORT_SCHOOL_DIST_ANALYSIS -> SchoolDistributionAnalysisLabSubScreen(
                    semesters = uiState.semesters,
                    selectorState = uiState.groupDistributionExport,
                    analysisState = uiState.schoolDistribution,
                    onSelectSemester = onSelectGroupDistSemester,
                    onSelectExam = onSelectGroupDistExam,
                    onToggleEnabled = onToggleSchoolDistEnabled,
                    onSetSyncMode = onSetSchoolDistSyncMode,
                    onSetDefaultDept = onSetSchoolDistDefaultDept,
                    onAnalyzeSpecificExam = onAnalyzeSpecificExamSchoolDist,
                    onClearCache = onClearSchoolDistCache,
                    onDismissMessage = onDismissSchoolDistMessage
                )
                M3SettingsRoute.REPORT_SUBJECT_RANK_ANALYSIS -> SubjectRankAnalysisLabSubScreen(
                    semesters = uiState.semesters,
                    selectorState = uiState.groupDistributionExport,
                    analysisState = uiState.subjectRank,
                    onSelectSemester = onSelectGroupDistSemester,
                    onSelectExam = onSelectGroupDistExam,
                    onToggleEnabled = onToggleSubjectRankEnabled,
                    onSetSyncMode = onSetSubjectRankSyncMode,
                    onUpdateOptions = onUpdateSubjectRankOptions,
                    onResetOptions = onResetSubjectRankOptions,
                    onAnalyzeSpecificExam = onAnalyzeSpecificExamSubjectRank,
                    onClearCache = onClearSubjectRankCache,
                    onDismissMessage = onDismissSubjectRankMessage
                )
                M3SettingsRoute.NOTIFICATIONS -> NotificationsHubSubScreen(
                    uiState = uiState,
                    onToggleMorningNotif = { if (it) ensureNotificationPermission(); onToggleMorningNotif(it) },
                    onToggleCalendarNotif = { if (it) ensureNotificationPermission(); onToggleCalendarNotif(it) },
                    onToggleScoreNotification = { if (it) ensureNotificationPermission(); onToggleScoreNotification(it) },
                    onOpenMorning = { route = M3SettingsRoute.NOTIF_MORNING },
                    onOpenCalendar = { route = M3SettingsRoute.NOTIF_CALENDAR },
                    onOpenScore = { route = M3SettingsRoute.NOTIF_SCORE },
                    onOpenSystemLogs = {
                        logsOrigin = M3SettingsRoute.NOTIFICATIONS
                        onSelectLogCategory(SystemLogCategory.ALL)
                        onRefreshSystemLogs()
                        route = M3SettingsRoute.SYSTEM_LOGS
                    }
                )
                M3SettingsRoute.NOTIF_MORNING -> MorningNotificationSubScreen(
                    uiState = uiState,
                    onToggleMorningNotif = { if (it) ensureNotificationPermission(); onToggleMorningNotif(it) },
                    onSetMorningTime = onSetMorningTime,
                    onToggleMorningSkipHolidays = onToggleMorningSkipHolidays,
                    onPreviewMorningNotif = { ensureNotificationPermission(); onPreviewMorningNotif() }
                )
                M3SettingsRoute.NOTIF_CALENDAR -> CalendarNotificationSubScreen(
                    uiState = uiState,
                    onToggleCalendarNotif = { if (it) ensureNotificationPermission(); onToggleCalendarNotif(it) },
                    onSetCalendarLeadMinutes = onSetCalendarLeadMinutes,
                    onToggleCalendarAutoSync = onToggleCalendarAutoSync,
                    onSetCalendarAutoSyncFrequencyHours = onSetCalendarAutoSyncFrequencyHours,
                    onPreviewCalendarNotif = { ensureNotificationPermission(); onPreviewCalendarNotif() },
                    onShowCalendarLogs = {
                        logsOrigin = M3SettingsRoute.NOTIF_CALENDAR
                        onSelectLogCategory(SystemLogCategory.CALENDAR_WIDGET)
                        onRefreshSystemLogs()
                        route = M3SettingsRoute.SYSTEM_LOGS
                    }
                )
                M3SettingsRoute.NOTIF_SCORE -> ScoreNotificationSubScreen(
                    uiState = uiState,
                    onToggleNotification = { if (it) ensureNotificationPermission(); onToggleScoreNotification(it) },
                    onSelectTargetExam = onSelectTargetMonitoredExam,
                    onSetDuration = onSetScanDurationDays,
                    onSetFrequency = onSetScanFrequencyHours,
                    onSetMode = onSetMonitoringMode,
                    onTriggerTest = onTriggerTestScan,
                    onShowLogs = {
                        logsOrigin = M3SettingsRoute.NOTIF_SCORE
                        onSelectLogCategory(SystemLogCategory.SCORE_CHECK)
                        onRefreshSystemLogs()
                        route = M3SettingsRoute.SYSTEM_LOGS
                    },
                    onEditExamDate = { id, name -> showExamDateDialog = id to name },
                    onShowPasswordDialog = {
                        onClearPasswordUpdateState()
                        showPasswordSyncDialog = true
                    },
                    onSyncPassword = { onSyncCurrentPassword(null) }
                )
                M3SettingsRoute.HELP_GUIDE -> HelpGuideSubScreen(
                    uiState = uiState,
                    onRunDiagnostics = onRunDiagnostics,
                    onOpenNotifications = { route = M3SettingsRoute.NOTIFICATIONS },
                    onOpenReadme = { route = M3SettingsRoute.ABOUT_README }
                )
                M3SettingsRoute.ABOUT_HUB -> AboutHubSubScreen(
                    updateState = uiState.appUpdate,
                    readmeState = uiState.readmeDoc,
                    onOpenUpdate = { route = M3SettingsRoute.ABOUT_UPDATE },
                    onOpenReadme = { route = M3SettingsRoute.ABOUT_README },
                    onOpenReleaseHistory = { route = M3SettingsRoute.ABOUT_RELEASES }
                )
                M3SettingsRoute.ABOUT_UPDATE -> AppUpdateSettingsSubScreen(
                    updateState = uiState.appUpdate,
                    onSetIntervalDays = onSetUpdateCheckIntervalDays,
                    onToggleIncludePrerelease = onToggleIncludePrerelease,
                    onCheckNow = onCheckForAppUpdateManual,
                    onOpenUpdateDialog = onOpenUpdateDialog,
                    onOpenReleaseHistory = { route = M3SettingsRoute.ABOUT_RELEASES }
                )
                M3SettingsRoute.ABOUT_README -> AboutReadmeSubScreen(
                    readmeState = uiState.readmeDoc,
                    checkIntervalDays = uiState.appUpdate.checkIntervalDays,
                    onRefreshManual = onRefreshReadmeManual
                )
                M3SettingsRoute.ABOUT_RELEASES -> ReleaseHistorySubScreen(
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

    if (showServerConfigDialog) {
        ServerConfigDialog(
            currentSchool = uiState.selectedSchool,
            serverUrl = uiState.serverUrl,
            schoolCode = uiState.schoolCode,
            onDismiss = { showServerConfigDialog = false },
            onSave = { url, code ->
                onUpdateServerConfig(url, code)
                showServerConfigDialog = false
            }
        )
    }
    if (showPasswordSyncDialog) {
        PasswordSyncDialog(
            uiState = uiState,
            onDismiss = {
                onClearPasswordUpdateState()
                showPasswordSyncDialog = false
            },
            onUpdatePassword = onUpdatePassword,
            onClearState = onClearPasswordUpdateState
        )
    }
    showExamDateDialog?.let { (id, name) ->
        ExamDateEditDialog(
            examId = id,
            examName = name,
            currentConfig = uiState.examScheduleConfig,
            onDismiss = { showExamDateDialog = null },
            onSave = { updated ->
                onUpdateExamScheduleConfig(updated)
                showExamDateDialog = null
            }
        )
    }
    if (showLogoutConfirm) {
        val currentSchool = uiState.selectedSchool
        M3LogoutConfirmDialog(
            schoolName = uiState.currentStudent?.schoolName?.ifBlank { currentSchool.fullName } ?: currentSchool.fullName,
            studentId = uiState.currentStudent?.studentId?.ifBlank { uiState.savedStudentId } ?: uiState.savedStudentId,
            onDismiss = { showLogoutConfirm = false },
            onConfirmLogout = {
                showLogoutConfirm = false
                onLogout()
            }
        )
    }
    if (uiState.isRunningDiagnostics || uiState.diagnosticResult != null) {
        SettingsNetworkDiagnosticDialog(
            isRunning = uiState.isRunningDiagnostics,
            result = uiState.diagnosticResult,
            onDismiss = onDismissDiagnostics
        )
    }
}

@Composable
private fun M3SettingsMainContent(
    uiState: MainUiState,
    onNavigate: (M3SettingsRoute) -> Unit,
    onLogoutClick: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val semantic = LocalM3SemanticColors.current
    val currentSchool = uiState.selectedSchool
    val std = uiState.currentStudent ?: StudentInfo(studentId = uiState.savedStudentId)
    val displayStudentId = std.studentId.ifBlank { uiState.savedStudentId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Student Profile Card (M3 tonal)
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = currentSchool.logoResId),
                            contentDescription = currentSchool.shortName,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = std.name.ifBlank { "校務認證學生" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = std.schoolName.ifBlank { currentSchool.fullName },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                    if (displayStudentId.isNotBlank()) {
                        FilledTonalIconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(displayStudentId))
                                android.widget.Toast.makeText(context, "已複製學號：$displayStudentId", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("copy_student_id_chip")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "複製學號", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.65f))
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    M3ProfileField("學號", displayStudentId.ifBlank { "--" })
                    M3ProfileField("班級", if (std.classNumber.isNotBlank()) "${std.classNumber}班" else "--")
                    M3ProfileField("座號", if (std.seatNumber.isNotBlank()) "${std.seatNumber}號" else "--")
                }
            }
        }

        // Section 1: 外觀與主題 (placed prominently in Material 3 Settings)
        M3SectionHeader("外觀與偏好")
        M3SettingsRowItem(
            icon = Icons.Default.Palette,
            iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
            iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
            title = "外觀與主題",
            subtitle = "${uiState.uiTheme.title} · ${uiState.themeMode.title}",
            shape = m3GroupedItemShape(0, 1),
            testTag = "category_appearance",
            trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
            onClick = { onNavigate(M3SettingsRoute.APPEARANCE) }
        )

        // Section 2: 學業與提醒
        M3SectionHeader("學業與提醒")
        val enabledNotifCount = listOf(
            uiState.morningCourseNotifEnabled,
            uiState.calendarNotifEnabled,
            uiState.isScoreNotificationEnabled
        ).count { it }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            M3SettingsRowItem(
                icon = Icons.Default.Assessment,
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                title = "成績與報表設定",
                subtitle = "${if (uiState.liveScoreUseWeighted) "即時加權計算" else "即時算術計算"} · 組距分析、單科排名與匯出",
                shape = m3GroupedItemShape(0, 2),
                testTag = "category_scores_reports",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.SCORES_REPORTS_HUB) }
            )
            M3SettingsRowItem(
                icon = Icons.Default.NotificationsActive,
                iconContainerColor = semantic.warningContainer,
                iconTint = semantic.onWarningContainer,
                title = "通知提醒中心",
                subtitle = "晨間課表、行事曆提醒與自動同步、段考成績推播",
                badgeText = if (enabledNotifCount > 0) "$enabledNotifCount/3 開啟" else null,
                badgeContainerColor = semantic.warningContainer,
                badgeContentColor = semantic.onWarningContainer,
                shape = m3GroupedItemShape(1, 2),
                testTag = "category_notifications",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.NOTIFICATIONS) }
            )
        }

        // Section 3: 帳號、連線與資料
        M3SectionHeader("帳號、連線與資料")
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            M3SettingsRowItem(
                icon = Icons.Default.Security,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = "帳號與安全驗證",
                subtitle = "生物辨識鎖 (${m3FormatBioInterval(uiState.biometricVerifyIntervalDays)}) · 密碼管理",
                shape = m3GroupedItemShape(0, 4),
                testTag = "category_security",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.SECURITY) }
            )
            M3SettingsRowItem(
                icon = Icons.Default.Dns,
                iconContainerColor = semantic.infoContainer,
                iconTint = semantic.onInfoContainer,
                title = "校務連線與伺服器",
                subtitle = "${currentSchool.shortName} (${currentSchool.code}) · 連線診斷",
                shape = m3GroupedItemShape(1, 4),
                testTag = "category_server_connection",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.SERVER_CONNECTION) }
            )
            M3SettingsRowItem(
                icon = Icons.Default.CloudSync,
                iconContainerColor = semantic.successContainer,
                iconTint = semantic.onSuccessContainer,
                title = "快取與資料同步",
                subtitle = "期限 (${m3FormatCacheDuration(uiState.cacheDurationDays)}) · 手動更新與清除快取",
                shape = m3GroupedItemShape(2, 4),
                testTag = "category_cache_sync",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.CACHE_SYNC) }
            )
            M3SettingsRowItem(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                iconContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                title = "系統運作與連線日誌",
                subtitle = "查看通知與連線稽核紀錄",
                shape = m3GroupedItemShape(3, 4),
                testTag = "category_system_logs",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.SYSTEM_LOGS) }
            )
        }

        // Section 4: 協助與關於
        M3SectionHeader("協助與關於")
        val hasUpdate = uiState.appUpdate.availableRelease != null
        val aboutSubtitle = uiState.appUpdate.availableRelease?.let { rel ->
            "發現新版本 ${AppUpdateManager.formatVersionTag(rel.tagName)} · 更新與說明"
        } ?: "版本 v${BuildConfig.VERSION_NAME} · 檢查更新、README 與歷史版本"

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            M3SettingsRowItem(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                iconContainerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                title = "使用教學與常見問題",
                subtitle = "小工具、iCal 訂閱、通知權限與登入排解",
                shape = m3GroupedItemShape(0, 2),
                testTag = "category_help_guide",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.HELP_GUIDE) }
            )
            M3SettingsRowItem(
                icon = if (hasUpdate) Icons.Default.SystemUpdate else Icons.Default.Info,
                iconContainerColor = if (hasUpdate) semantic.successContainer else MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = if (hasUpdate) semantic.onSuccessContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                title = "關於與版本更新",
                subtitle = aboutSubtitle,
                badgeText = if (hasUpdate) "有新版本" else null,
                shape = m3GroupedItemShape(1, 2),
                testTag = "category_about",
                trailing = { Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline) },
                onClick = { onNavigate(M3SettingsRoute.ABOUT_HUB) }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = onLogoutClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("logout_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("登出校務帳號")
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun M3ProfileField(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun M3AppearanceSubScreen(
    uiState: MainUiState,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetUiTheme: (AppUiTheme) -> Unit,
    onSetM3DynamicColor: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        M3SectionHeader("介面設計主題")
        Text(
            text = "可自由切換保留的「Miuix 液體玻璃」與全新的「Google Material 3」獨立介面，切換後立即生效並自動儲存。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        M3UiThemeSelectorGrid(
            selectedTheme = uiState.uiTheme,
            onSelectTheme = onSetUiTheme
        )

        M3SectionHeader("Google Material 3 色彩")
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("動態色彩（Material You）", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "從裝置桌布擷取色調；關閉時使用 Google Blue 預設色盤"
                        } else {
                            "目前系統版本低於 Android 12，自動使用 Google Blue 預設色盤"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = uiState.m3DynamicColor,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    onCheckedChange = onSetM3DynamicColor,
                    modifier = Modifier.testTag("m3_dynamic_color_switch")
                )
            }
        }

        M3SectionHeader("深淺色模式")
        val modeOptions = listOf(
            Triple(AppThemeMode.SYSTEM, Icons.Default.BrightnessAuto, "依據 Android 系統深色模式自動切換"),
            Triple(AppThemeMode.LIGHT, Icons.Default.LightMode, "明亮清爽配色，適合日間閱讀"),
            Triple(AppThemeMode.DARK, Icons.Default.DarkMode, "柔和深色配色，降低夜間刺眼感")
        )
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            modeOptions.forEachIndexed { idx, (mode, icon, desc) ->
                val selected = uiState.themeMode == mode
                M3SettingsRowItem(
                    icon = icon,
                    iconContainerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    iconTint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    title = mode.title,
                    subtitle = desc,
                    shape = m3GroupedItemShape(idx, modeOptions.size),
                    testTag = "theme_option_${mode.name}",
                    trailing = {
                        RadioButton(selected = selected, onClick = { onSetThemeMode(mode) })
                    },
                    onClick = { onSetThemeMode(mode) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun M3SecuritySubScreen(
    uiState: MainUiState,
    onSetBiometricInterval: (Int) -> Unit,
    onSyncPassword: () -> Unit,
    onShowPasswordDialog: () -> Unit
) {
    val options = listOf(0 to "每次開啟", 3 to "每 3 天", 7 to "每 7 天 (預設)", 14 to "每 14 天", -1 to "永不驗證")
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        M3SectionHeader("生物辨識鎖定週期")
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            options.forEachIndexed { idx, (days, label) ->
                val selected = uiState.biometricVerifyIntervalDays == days
                M3SettingsRowItem(
                    icon = Icons.Default.Fingerprint,
                    iconContainerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    iconTint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    title = label,
                    subtitle = "定期要求指紋或裝置螢幕鎖驗證身分",
                    shape = m3GroupedItemShape(idx, options.size),
                    trailing = { RadioButton(selected = selected, onClick = { onSetBiometricInterval(days) }) },
                    onClick = { onSetBiometricInterval(days) }
                )
            }
        }
        M3SectionHeader("校務密碼憑證")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilledTonalButton(onClick = onSyncPassword, modifier = Modifier.weight(1f)) {
                Text("重新同步密碼")
            }
            Button(onClick = onShowPasswordDialog, modifier = Modifier.weight(1f)) {
                Text("變更校務密碼")
            }
        }
    }
}

@Composable
private fun M3ServerConnectionSubScreen(
    uiState: MainUiState,
    onShowServerConfig: () -> Unit,
    onRunDiagnostics: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        M3SectionHeader("目前連線端點")
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(uiState.selectedSchool.fullName, style = MaterialTheme.typography.titleMedium)
                Text("主機：${uiState.serverUrl}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("學校代碼：${uiState.schoolCode}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onRunDiagnostics, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("連線診斷")
            }
            Button(onClick = onShowServerConfig, modifier = Modifier.weight(1f)) {
                Text("修改伺服器")
            }
        }
    }
}

@Composable
private fun M3CacheSyncSubScreen(
    uiState: MainUiState,
    onSetCacheDuration: (Int) -> Unit,
    onSetAutoRefreshExpiredData: (Boolean) -> Unit,
    onManualSync: () -> Unit,
    onClearCachedData: () -> Unit,
    onRefreshWidgets: () -> Unit
) {
    val cacheOptions = listOf(3 to "3 天", 7 to "7 天 (預設)", 14 to "14 天", 30 to "30 天", -1 to "僅手動更新")
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        M3SectionHeader("快取保存期限")
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            cacheOptions.forEachIndexed { idx, (days, label) ->
                val selected = uiState.cacheDurationDays == days
                M3SettingsRowItem(
                    icon = Icons.Default.CloudSync,
                    iconContainerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    iconTint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    title = label,
                    subtitle = "快取到期後提示或自動更新",
                    shape = m3GroupedItemShape(idx, cacheOptions.size),
                    trailing = { RadioButton(selected = selected, onClick = { onSetCacheDuration(days) }) },
                    onClick = { onSetCacheDuration(days) }
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("過期自動重新整理", style = MaterialTheme.typography.titleMedium)
                    Text("開啟 App 時若快取已過期則自動連線更新", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = uiState.autoRefreshExpiredDataEnabled, onCheckedChange = onSetAutoRefreshExpiredData)
            }
        }
        Button(onClick = onManualSync, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("立即同步所有資料")
        }
        FilledTonalButton(onClick = onRefreshWidgets, modifier = Modifier.fillMaxWidth()) {
            Text("重整桌面小工具")
        }
        OutlinedButton(
            onClick = onClearCachedData,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("清除學術資料快取（保留帳密與待辦）")
        }
    }
}

@Composable
private fun M3SystemLogsSubScreen(
    uiState: MainUiState,
    onSelectCategory: (SystemLogCategory) -> Unit,
    onRefreshLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onGetExportText: () -> String
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val semantic = LocalM3SemanticColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SystemLogCategory.entries.forEach { cat ->
                FilterChip(
                    selected = uiState.selectedLogCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    label = { Text(cat.label) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onRefreshLogs, modifier = Modifier.weight(1f)) { Text("重新整理") }
            FilledTonalButton(
                onClick = {
                    val txt = onGetExportText()
                    clipboard.setText(AnnotatedString(txt))
                    android.widget.Toast.makeText(context, "已複製日誌內容", android.widget.Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f)
            ) { Text("複製匯出") }
            OutlinedButton(onClick = onClearLogs, modifier = Modifier.weight(1f)) { Text("清除") }
        }
        if (uiState.systemLogs.isEmpty()) {
            M3EmptyStateCard(
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                title = "目前沒有日誌紀錄",
                description = "系統背景同步與連線稽核紀錄會顯示於此。"
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(uiState.systemLogs, key = { _, e -> e.id }) { idx, entry ->
                    Surface(
                        shape = m3GroupedItemShape(idx, uiState.systemLogs.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(entry.formattedDateTime, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                M3TonalPill(
                                    text = entry.severity.label,
                                    containerColor = when (entry.severity) {
                                        SystemLogSeverity.SUCCESS -> semantic.successContainer
                                        SystemLogSeverity.ERROR, SystemLogSeverity.BLOCKED -> MaterialTheme.colorScheme.errorContainer
                                        SystemLogSeverity.WARNING -> semantic.warningContainer
                                        SystemLogSeverity.INFO -> semantic.infoContainer
                                    },
                                    contentColor = when (entry.severity) {
                                        SystemLogSeverity.SUCCESS -> semantic.onSuccessContainer
                                        SystemLogSeverity.ERROR, SystemLogSeverity.BLOCKED -> MaterialTheme.colorScheme.onErrorContainer
                                        SystemLogSeverity.WARNING -> semantic.onWarningContainer
                                        SystemLogSeverity.INFO -> semantic.onInfoContainer
                                    }
                                )
                            }
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            if (entry.detail.isNotBlank()) {
                                Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun m3FormatCacheDuration(days: Int): String = if (days == -1) "僅手動更新" else "每 $days 天"
private fun m3FormatBioInterval(days: Int): String = when (days) {
    0 -> "每次開啟"
    -1 -> "永不驗證"
    else -> "每 $days 天"
}
