package com.example.ui.screens

import com.example.ui.components.GlassOutlinedButton
import com.example.ui.components.GlassTonalButton
import com.example.ui.components.GlassButton

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.*
import com.example.ui.components.LogoutConfirmDialog
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ProfileSubScreen {
    MAIN,
    // 學業與提醒
    SCORES_REPORTS_HUB,
    REPORT_EXAM_EXPORT,
    REPORT_GROUP_DISTRIBUTION,
    REPORT_SCHOOL_DIST_ANALYSIS,
    REPORT_SUBJECT_RANK_ANALYSIS,
    NOTIFICATIONS,
    NOTIF_MORNING,
    NOTIF_CALENDAR,
    NOTIF_SCORE,
    // 帳號、連線與資料
    SECURITY,
    SERVER_CONNECTION,
    CACHE_SYNC,
    SYSTEM_LOGS,
    // 外觀與偏好
    APPEARANCE,
    // 協助與關於
    HELP_GUIDE,
    ABOUT_HUB,
    ABOUT_UPDATE,
    ABOUT_README,
    ABOUT_RELEASES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    uiState: MainUiState,
    onLogout: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetUiTheme: (AppUiTheme) -> Unit = {},
    onSetM3DynamicColor: (Boolean) -> Unit = {},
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
    onSelectReportExportFormat: (com.example.util.ExamReportFormat) -> Unit = {},
    onUpdateReportExportCustomFormat: (String) -> Unit = {},
    onUpdateReportExportOptions: (com.example.util.ExamReportRequestOptions) -> Unit = {},
    onResetReportExportOptions: () -> Unit = {},
    onExportExamReport: () -> Unit = {},
    onClearExportedReportTemp: () -> Unit = {},
    onInitGroupDistribution: () -> Unit = {},
    onSelectGroupDistSemester: (SemesterInfo) -> Unit = {},
    onSelectGroupDistExam: (ExamItem) -> Unit = {},
    onSelectGroupDistDept: (String) -> Unit = {},
    onToggleGroupDistCustomDept: (Boolean) -> Unit = {},
    onUpdateGroupDistCustomDept: (String) -> Unit = {},
    onSelectGroupDistOptionalFormat: (com.example.util.ExamReportFormat?) -> Unit = {},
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
    onUpdateSubjectRankOptions: (com.example.util.ExamReportRequestOptions) -> Unit = {},
    onResetSubjectRankOptions: () -> Unit = {},
    onAnalyzeSpecificExamSubjectRank: (SemesterInfo, ExamItem) -> Unit = { _, _ -> },
    onClearSubjectRankCache: () -> Unit = {},
    onDismissSubjectRankMessage: () -> Unit = {},
    onToggleLiveScoreWeighted: (Boolean) -> Unit = {},
    onLoadReleaseHistory: (Boolean) -> Unit = {},
    onSetReleaseHistoryFilter: (com.example.ui.viewmodel.ReleaseHistoryFilter) -> Unit = {},
    onDownloadHistoricalApk: (com.example.util.GitHubReleaseInfo, (java.io.File) -> Unit) -> Unit = { _, _ -> },
    onCancelHistoricalApkDownload: () -> Unit = {},
    onDownloadReleaseSource: (com.example.util.GitHubReleaseInfo, com.example.util.SourceArchiveFormat) -> Unit = { _, _ -> },
    onCancelReleaseSourceDownload: () -> Unit = {},
    onClearReleaseHistoryCache: () -> Unit = {},
    onClearReleaseHistoryMessages: () -> Unit = {},
    onRunDiagnostics: () -> Unit = {},
    onDismissDiagnostics: () -> Unit = {},
    onClearCachedData: () -> Unit = {},
    onRefreshWidgets: () -> Unit = {}
) {
    val context = LocalContext.current
    var currentSubScreen by remember { mutableStateOf(ProfileSubScreen.MAIN) }
    var systemLogsOrigin by remember { mutableStateOf(ProfileSubScreen.MAIN) }

    LaunchedEffect(currentSubScreen) {
        when (currentSubScreen) {
            ProfileSubScreen.SYSTEM_LOGS -> onRefreshSystemLogs()
            ProfileSubScreen.REPORT_EXAM_EXPORT -> onInitReportExport()
            ProfileSubScreen.REPORT_GROUP_DISTRIBUTION,
            ProfileSubScreen.REPORT_SCHOOL_DIST_ANALYSIS,
            ProfileSubScreen.REPORT_SUBJECT_RANK_ANALYSIS -> onInitGroupDistribution()
            ProfileSubScreen.ABOUT_RELEASES -> onLoadReleaseHistory(false)
            else -> Unit
        }
    }

    var showServerConfigDialog by remember { mutableStateOf(false) }
    var showPasswordSyncDialog by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }
    var showExamDateDialog by remember { mutableStateOf<Pair<Int, String>?>(null) }
    val currentSchool = uiState.selectedSchool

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

    fun navigateBackOneStep() {
        currentSubScreen = when (currentSubScreen) {
            ProfileSubScreen.REPORT_EXAM_EXPORT,
            ProfileSubScreen.REPORT_GROUP_DISTRIBUTION,
            ProfileSubScreen.REPORT_SCHOOL_DIST_ANALYSIS,
            ProfileSubScreen.REPORT_SUBJECT_RANK_ANALYSIS -> ProfileSubScreen.SCORES_REPORTS_HUB
            ProfileSubScreen.NOTIF_MORNING,
            ProfileSubScreen.NOTIF_CALENDAR,
            ProfileSubScreen.NOTIF_SCORE -> ProfileSubScreen.NOTIFICATIONS
            ProfileSubScreen.SYSTEM_LOGS -> systemLogsOrigin
            ProfileSubScreen.ABOUT_UPDATE,
            ProfileSubScreen.ABOUT_README,
            ProfileSubScreen.ABOUT_RELEASES -> ProfileSubScreen.ABOUT_HUB
            else -> ProfileSubScreen.MAIN
        }
    }

    // Intercept back button to step back cleanly through nested sub-pages -> main menu
    BackHandler(enabled = currentSubScreen != ProfileSubScreen.MAIN) {
        navigateBackOneStep()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Text(
                        text = when (currentSubScreen) {
                            ProfileSubScreen.MAIN -> "設定"
                            ProfileSubScreen.SCORES_REPORTS_HUB -> "成績與報表設定"
                            ProfileSubScreen.REPORT_EXAM_EXPORT -> "期中考成績單匯出"
                            ProfileSubScreen.REPORT_GROUP_DISTRIBUTION -> "段考類組組距下載"
                            ProfileSubScreen.REPORT_SCHOOL_DIST_ANALYSIS -> "段考組距自動分析"
                            ProfileSubScreen.REPORT_SUBJECT_RANK_ANALYSIS -> "段考單科排名分析"
                            ProfileSubScreen.NOTIFICATIONS -> "通知提醒中心"
                            ProfileSubScreen.NOTIF_MORNING -> "晨間課程提醒"
                            ProfileSubScreen.NOTIF_CALENDAR -> "學校行事曆通知與同步"
                            ProfileSubScreen.NOTIF_SCORE -> "段考新成績推播通知"
                            ProfileSubScreen.SECURITY -> "帳號與安全驗證"
                            ProfileSubScreen.SERVER_CONNECTION -> "校務連線與伺服器"
                            ProfileSubScreen.CACHE_SYNC -> "快取與資料同步"
                            ProfileSubScreen.SYSTEM_LOGS -> "系統運作與連線日誌"
                            ProfileSubScreen.APPEARANCE -> "外觀主題"
                            ProfileSubScreen.HELP_GUIDE -> "使用教學與常見問題"
                            ProfileSubScreen.ABOUT_HUB -> "關於與版本更新"
                            ProfileSubScreen.ABOUT_UPDATE -> "檢查更新"
                            ProfileSubScreen.ABOUT_README -> "使用說明"
                            ProfileSubScreen.ABOUT_RELEASES -> "歷史版本與原始碼"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    if (currentSubScreen != ProfileSubScreen.MAIN) {
                        IconButton(
                            onClick = { navigateBackOneStep() },
                            modifier = Modifier.testTag("settings_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = when (currentSubScreen) {
                                    ProfileSubScreen.REPORT_EXAM_EXPORT,
                                    ProfileSubScreen.REPORT_GROUP_DISTRIBUTION,
                                    ProfileSubScreen.REPORT_SCHOOL_DIST_ANALYSIS,
                                    ProfileSubScreen.REPORT_SUBJECT_RANK_ANALYSIS -> "返回成績與報表設定"
                                    ProfileSubScreen.NOTIF_MORNING,
                                    ProfileSubScreen.NOTIF_CALENDAR,
                                    ProfileSubScreen.NOTIF_SCORE -> "返回通知提醒中心"
                                    ProfileSubScreen.SYSTEM_LOGS -> "返回上一層設定"
                                    ProfileSubScreen.ABOUT_UPDATE,
                                    ProfileSubScreen.ABOUT_README,
                                    ProfileSubScreen.ABOUT_RELEASES -> "返回關於"
                                    else -> "返回設定"
                                }
                            )
                        }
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
            when (currentSubScreen) {
                ProfileSubScreen.MAIN -> {
                    ProfileMainMenu(
                        uiState = uiState,
                        currentSchool = currentSchool,
                        onNavigate = { target ->
                            if (target == ProfileSubScreen.SYSTEM_LOGS) {
                                systemLogsOrigin = ProfileSubScreen.MAIN
                                onSelectLogCategory(SystemLogCategory.ALL)
                                onRefreshSystemLogs()
                            }
                            currentSubScreen = target
                        },
                        onLogout = { showLogoutConfirmDialog = true }
                    )
                }
                ProfileSubScreen.SCORES_REPORTS_HUB -> {
                    ScoresReportsHubSubScreen(
                        liveScoreUseWeighted = uiState.liveScoreUseWeighted,
                        onToggleLiveScoreWeighted = onToggleLiveScoreWeighted,
                        schoolDistSyncModeTitle = uiState.schoolDistribution.syncMode.title,
                        schoolDistDeptLabel = uiState.schoolDistribution.defaultDeptLabel,
                        subjectRankSyncModeTitle = uiState.subjectRank.syncMode.title,
                        subjectRankStatLabel = uiState.subjectRank.statRankLabel,
                        onOpenExamReportTool = { currentSubScreen = ProfileSubScreen.REPORT_EXAM_EXPORT },
                        onOpenGroupDistributionTool = { currentSubScreen = ProfileSubScreen.REPORT_GROUP_DISTRIBUTION },
                        onOpenSchoolDistAnalysisTool = { currentSubScreen = ProfileSubScreen.REPORT_SCHOOL_DIST_ANALYSIS },
                        onOpenSubjectRankAnalysisTool = { currentSubScreen = ProfileSubScreen.REPORT_SUBJECT_RANK_ANALYSIS }
                    )
                }
                ProfileSubScreen.REPORT_EXAM_EXPORT -> {
                    ExperimentalLabsSubScreen(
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
                }
                ProfileSubScreen.REPORT_GROUP_DISTRIBUTION -> {
                    GroupDistributionLabSubScreen(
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
                }
                ProfileSubScreen.REPORT_SCHOOL_DIST_ANALYSIS -> {
                    SchoolDistributionAnalysisLabSubScreen(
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
                }
                ProfileSubScreen.REPORT_SUBJECT_RANK_ANALYSIS -> {
                    SubjectRankAnalysisLabSubScreen(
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
                }
                ProfileSubScreen.SERVER_CONNECTION -> {
                    ServerConnectionSettingsSubScreen(
                        uiState = uiState,
                        currentSchool = currentSchool,
                        onShowServerConfig = { showServerConfigDialog = true },
                        onRunDiagnostics = onRunDiagnostics
                    )
                }
                ProfileSubScreen.SECURITY -> {
                    SecuritySettingsSubScreen(
                        uiState = uiState,
                        onSetBiometricInterval = onSetBiometricVerifyIntervalDays,
                        onSyncPassword = { onSyncCurrentPassword(null) },
                        onShowPasswordSyncDialog = {
                            onClearPasswordUpdateState()
                            showPasswordSyncDialog = true
                        }
                    )
                }
                ProfileSubScreen.CACHE_SYNC -> {
                    CacheSyncSettingsSubScreen(
                        uiState = uiState,
                        onSetCacheDuration = onSetCacheDurationDays,
                        onSetAutoRefreshExpiredData = onSetAutoRefreshExpiredData,
                        onManualSync = onManualFullSync,
                        onClearCachedData = onClearCachedData,
                        onRefreshWidgets = onRefreshWidgets
                    )
                }
                ProfileSubScreen.NOTIFICATIONS -> {
                    NotificationsHubSubScreen(
                        uiState = uiState,
                        onToggleMorningNotif = { enable ->
                            if (enable) ensureNotificationPermission()
                            onToggleMorningNotif(enable)
                        },
                        onToggleCalendarNotif = { enable ->
                            if (enable) ensureNotificationPermission()
                            onToggleCalendarNotif(enable)
                        },
                        onToggleScoreNotification = { enable ->
                            if (enable) ensureNotificationPermission()
                            onToggleScoreNotification(enable)
                        },
                        onOpenMorning = { currentSubScreen = ProfileSubScreen.NOTIF_MORNING },
                        onOpenCalendar = { currentSubScreen = ProfileSubScreen.NOTIF_CALENDAR },
                        onOpenScore = { currentSubScreen = ProfileSubScreen.NOTIF_SCORE },
                        onOpenSystemLogs = {
                            systemLogsOrigin = ProfileSubScreen.NOTIFICATIONS
                            onSelectLogCategory(SystemLogCategory.ALL)
                            onRefreshSystemLogs()
                            currentSubScreen = ProfileSubScreen.SYSTEM_LOGS
                        }
                    )
                }
                ProfileSubScreen.NOTIF_MORNING -> {
                    MorningNotificationSubScreen(
                        uiState = uiState,
                        onToggleMorningNotif = { enable ->
                            if (enable) ensureNotificationPermission()
                            onToggleMorningNotif(enable)
                        },
                        onSetMorningTime = onSetMorningTime,
                        onToggleMorningSkipHolidays = onToggleMorningSkipHolidays,
                        onPreviewMorningNotif = {
                            ensureNotificationPermission()
                            onPreviewMorningNotif()
                        }
                    )
                }
                ProfileSubScreen.NOTIF_CALENDAR -> {
                    CalendarNotificationSubScreen(
                        uiState = uiState,
                        onToggleCalendarNotif = { enable ->
                            if (enable) ensureNotificationPermission()
                            onToggleCalendarNotif(enable)
                        },
                        onSetCalendarLeadMinutes = onSetCalendarLeadMinutes,
                        onToggleCalendarAutoSync = onToggleCalendarAutoSync,
                        onSetCalendarAutoSyncFrequencyHours = onSetCalendarAutoSyncFrequencyHours,
                        onPreviewCalendarNotif = {
                            ensureNotificationPermission()
                            onPreviewCalendarNotif()
                        },
                        onShowCalendarLogs = {
                            systemLogsOrigin = ProfileSubScreen.NOTIF_CALENDAR
                            onSelectLogCategory(SystemLogCategory.CALENDAR_WIDGET)
                            onRefreshSystemLogs()
                            currentSubScreen = ProfileSubScreen.SYSTEM_LOGS
                        }
                    )
                }
                ProfileSubScreen.NOTIF_SCORE -> {
                    ScoreNotificationSubScreen(
                        uiState = uiState,
                        onToggleNotification = { enable ->
                            if (enable) ensureNotificationPermission()
                            onToggleScoreNotification(enable)
                        },
                        onSelectTargetExam = onSelectTargetMonitoredExam,
                        onSetDuration = onSetScanDurationDays,
                        onSetFrequency = onSetScanFrequencyHours,
                        onSetMode = onSetMonitoringMode,
                        onTriggerTest = onTriggerTestScan,
                        onShowLogs = {
                            systemLogsOrigin = ProfileSubScreen.NOTIF_SCORE
                            onSelectLogCategory(SystemLogCategory.SCORE_CHECK)
                            onRefreshSystemLogs()
                            currentSubScreen = ProfileSubScreen.SYSTEM_LOGS
                        },
                        onEditExamDate = { id, name -> showExamDateDialog = Pair(id, name) },
                        onShowPasswordDialog = {
                            onClearPasswordUpdateState()
                            showPasswordSyncDialog = true
                        },
                        onSyncPassword = { onSyncCurrentPassword(null) }
                    )
                }
                ProfileSubScreen.SYSTEM_LOGS -> {
                    SystemLogsSubScreen(
                        uiState = uiState,
                        onSelectCategory = onSelectLogCategory,
                        onRefreshLogs = onRefreshSystemLogs,
                        onClearLogs = onClearSystemLogs,
                        onGetExportText = onGetSystemLogsExportText
                    )
                }
                ProfileSubScreen.APPEARANCE -> {
                    AppearanceSettingsSubScreen(
                        uiState = uiState,
                        onSetThemeMode = onSetThemeMode,
                        onSetUiTheme = onSetUiTheme,
                        onSetM3DynamicColor = onSetM3DynamicColor
                    )
                }
                ProfileSubScreen.HELP_GUIDE -> {
                    HelpGuideSubScreen(
                        uiState = uiState,
                        onRunDiagnostics = onRunDiagnostics,
                        onOpenNotifications = { currentSubScreen = ProfileSubScreen.NOTIFICATIONS },
                        onOpenReadme = { currentSubScreen = ProfileSubScreen.ABOUT_README }
                    )
                }
                ProfileSubScreen.ABOUT_HUB -> {
                    AboutHubSubScreen(
                        updateState = uiState.appUpdate,
                        readmeState = uiState.readmeDoc,
                        onOpenUpdate = { currentSubScreen = ProfileSubScreen.ABOUT_UPDATE },
                        onOpenReadme = { currentSubScreen = ProfileSubScreen.ABOUT_README },
                        onOpenReleaseHistory = { currentSubScreen = ProfileSubScreen.ABOUT_RELEASES }
                    )
                }
                ProfileSubScreen.ABOUT_UPDATE -> {
                    AppUpdateSettingsSubScreen(
                        updateState = uiState.appUpdate,
                        onSetIntervalDays = onSetUpdateCheckIntervalDays,
                        onToggleIncludePrerelease = onToggleIncludePrerelease,
                        onCheckNow = onCheckForAppUpdateManual,
                        onOpenUpdateDialog = onOpenUpdateDialog,
                        onOpenReleaseHistory = { currentSubScreen = ProfileSubScreen.ABOUT_RELEASES }
                    )
                }
                ProfileSubScreen.ABOUT_README -> {
                    AboutReadmeSubScreen(
                        readmeState = uiState.readmeDoc,
                        checkIntervalDays = uiState.appUpdate.checkIntervalDays,
                        onRefreshManual = onRefreshReadmeManual
                    )
                }
                ProfileSubScreen.ABOUT_RELEASES -> {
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

    // Dialogs
    if (showServerConfigDialog) {
        ServerConfigDialog(
            currentSchool = currentSchool,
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

    if (showExamDateDialog != null) {
        val (id, name) = showExamDateDialog!!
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

    if (showLogoutConfirmDialog) {
        LogoutConfirmDialog(
            schoolName = uiState.currentStudent?.schoolName?.ifBlank { currentSchool.fullName } ?: currentSchool.fullName,
            studentId = uiState.currentStudent?.studentId?.ifBlank { uiState.savedStudentId } ?: uiState.savedStudentId,
            onDismiss = { showLogoutConfirmDialog = false },
            onConfirmLogout = {
                showLogoutConfirmDialog = false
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
private fun ProfileMainMenu(
    uiState: MainUiState,
    currentSchool: SupportedSchool,
    onNavigate: (ProfileSubScreen) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Digital Student ID Card
        val std = uiState.currentStudent ?: StudentInfo(studentId = uiState.savedStudentId)
        val displayStudentId = std.studentId.ifBlank { uiState.savedStudentId }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = TcfshNavyPrimary),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = currentSchool.logoResId),
                            contentDescription = currentSchool.shortName,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val nameText = std.name.ifBlank { "校務認證學生" }
                        Text(
                            text = nameText,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = std.schoolName.ifBlank { currentSchool.fullName },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                    if (displayStudentId.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(displayStudentId))
                                    android.widget.Toast.makeText(
                                        context,
                                        "已複製學號：$displayStudentId",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .testTag("copy_student_id_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "複製學號",
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "複製學號",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "CampusFlow",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    ProfileField("學號", displayStudentId.ifBlank { "--" })
                    ProfileField("班級", if (std.classNumber.isNotBlank()) "${std.classNumber}班" else "--")
                    ProfileField("座號", if (std.seatNumber.isNotBlank()) "${std.seatNumber}號" else "--")
                }
            }
        }

        // Section 1: 學業與提醒
        SettingsSectionHeader("學業與提醒")

        val weightedLabel = if (uiState.liveScoreUseWeighted) "即時加權計算" else "即時算術計算"
        SettingsCategoryCard(
            icon = Icons.Default.Assessment,
            iconTint = TcfshBlueAccent,
            title = "成績與報表設定",
            subtitle = "$weightedLabel · 組距分析、單科排名與成績單匯出",
            testTag = "category_scores_reports",
            onClick = { onNavigate(ProfileSubScreen.SCORES_REPORTS_HUB) }
        )

        val enabledNotifCount = listOf(
            uiState.morningCourseNotifEnabled,
            uiState.calendarNotifEnabled,
            uiState.isScoreNotificationEnabled
        ).count { it }

        SettingsCategoryCard(
            icon = Icons.Default.NotificationsActive,
            iconTint = TcfshGoldAccent,
            title = "通知提醒中心",
            subtitle = "晨間課表、學校行事曆提醒與背景同步、段考成績推播",
            badgeText = if (enabledNotifCount > 0) "$enabledNotifCount/3 開啟" else null,
            badgeColor = TcfshGoldAccent,
            testTag = "category_notifications",
            onClick = { onNavigate(ProfileSubScreen.NOTIFICATIONS) }
        )

        // Section 2: 帳號、連線與資料
        SettingsSectionHeader("帳號、連線與資料")

        SettingsCategoryCard(
            icon = Icons.Default.Security,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "帳號與安全驗證",
            subtitle = "生物辨識鎖 (${formatBiometricInterval(uiState.biometricVerifyIntervalDays)}) · 密碼加密與更新",
            testTag = "category_security",
            onClick = { onNavigate(ProfileSubScreen.SECURITY) }
        )

        SettingsCategoryCard(
            icon = Icons.Default.Dns,
            iconTint = CampusTeal,
            title = "校務連線與伺服器",
            subtitle = "${currentSchool.shortName} (${currentSchool.code}) · 切換學校與連線診斷",
            testTag = "category_server_connection",
            onClick = { onNavigate(ProfileSubScreen.SERVER_CONNECTION) }
        )

        SettingsCategoryCard(
            icon = Icons.Default.CloudSync,
            iconTint = ScorePassGreen,
            title = "快取與資料同步",
            subtitle = "期限 (${formatCacheDuration(uiState.cacheDurationDays)}) · 手動更新、清除快取與小工具重整",
            testTag = "category_cache_sync",
            onClick = { onNavigate(ProfileSubScreen.CACHE_SYNC) }
        )

        val trafficLabel = if (uiState.isScoreNotificationEnabled || uiState.calendarAutoSyncEnabled) {
            "背景白名單通道啟用中"
        } else {
            "嚴格背景流量封鎖生效中"
        }
        SettingsCategoryCard(
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            iconTint = CampusSky,
            title = "系統運作與連線日誌",
            subtitle = "$trafficLabel · 查看通知與連線稽核紀錄",
            testTag = "category_system_logs",
            onClick = { onNavigate(ProfileSubScreen.SYSTEM_LOGS) }
        )

        // Section 3: 外觀與偏好
        SettingsSectionHeader("外觀與偏好")

        SettingsCategoryCard(
            icon = Icons.Default.Palette,
            iconTint = CampusPurple,
            title = "外觀主題",
            subtitle = "目前使用：${uiState.uiTheme.title} · ${uiState.themeMode.title}",
            testTag = "category_appearance",
            onClick = { onNavigate(ProfileSubScreen.APPEARANCE) }
        )

        // Section 4: 協助與關於
        SettingsSectionHeader("協助與關於")

        SettingsCategoryCard(
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            iconTint = TcfshBlueAccent,
            title = "使用教學與常見問題",
            subtitle = "桌面小工具、iCal 行事曆訂閱、通知權限與登入排解",
            testTag = "category_help_guide",
            onClick = { onNavigate(ProfileSubScreen.HELP_GUIDE) }
        )

        val availableRelease = uiState.appUpdate.availableRelease
        val hasUpdate = availableRelease != null
        val aboutSubtitle = if (availableRelease != null) {
            val tag = com.example.util.AppUpdateManager.formatVersionTag(availableRelease.tagName)
            "發現新版本 $tag · 更新、README 與歷史版本"
        } else {
            val intervalLabel = com.example.util.AppUpdateManager.formatIntervalLabel(uiState.appUpdate.checkIntervalDays)
            "檢查更新（$intervalLabel）、README、歷史版本與原始碼"
        }

        SettingsCategoryCard(
            icon = if (hasUpdate) Icons.Default.SystemUpdate else Icons.Default.Info,
            iconTint = if (hasUpdate) ScorePassGreen else MaterialTheme.colorScheme.primary,
            title = "關於與版本更新",
            subtitle = aboutSubtitle,
            badgeText = if (hasUpdate) "有新版本" else null,
            badgeColor = ScorePassGreen,
            testTag = "category_about",
            onClick = { onNavigate(ProfileSubScreen.ABOUT_HUB) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Section 5: 帳號操作
        SettingsSectionHeader("帳號操作")

        // System Version Row
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "學伴 CampusFlow 版本",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Logout GlassButton(triggers secondary confirmation dialog)
        GlassButton(
            onClick = onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("logout_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ScoreFailRed,
                contentColor = Color.White
            )
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("登出校務帳號", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
    )
}

@Composable
private fun SettingsCategoryCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    badgeText: String? = null,
    badgeColor: Color = ScorePassGreen,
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

@Composable
private fun SecuritySettingsSubScreen(
    uiState: MainUiState,
    onSetBiometricInterval: (Int) -> Unit,
    onSyncPassword: () -> Unit,
    onShowPasswordSyncDialog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Biometric Verify Interval Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "安全驗證頻率",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "設定多久需校驗一次指紋或手機螢幕密碼，以確保為本人操作並保護成績隱私。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                val options = listOf(
                    0 to "每次開啟 App 均驗證",
                    3 to "每 3 天驗證一次",
                    7 to "每 7 天驗證一次 (預設)",
                    14 to "每 14 天驗證一次",
                    -1 to "永不驗證 (關閉安全遮罩)"
                )

                options.forEach { (days, label) ->
                    val isSelected = uiState.biometricVerifyIntervalDays == days
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSetBiometricInterval(days) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSetBiometricInterval(days) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Credential Management Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "校務密碼金鑰狀態",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                if (uiState.hasSavedCredentials) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ScorePassGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "學號 ${uiState.savedStudentId} 密碼已就緒",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "已由硬體級 Android Keystore AES-256 加密儲存",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    GlassOutlinedButton(
                        onClick = onShowPasswordSyncDialog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("change_password_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("變更或更新校務密碼")
                    }
                } else {
                    GlassButton(
                        onClick = onSyncPassword,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("一鍵同步當前登入密碼")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    GlassOutlinedButton(
                        onClick = onShowPasswordSyncDialog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("change_password_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("手動輸入或更新校務密碼")
                    }
                }
            }
        }

        // Security Architecture Note
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "安全架構保證",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• 純客戶端直連：本 App 採直接與高中校務系統直連設計，無任何中轉伺服器。\n• 登出銷毀機制：若使用者點擊下方登出，即刻銷毀 Keystore 加密金鑰與所有本地快取資料。\n• 智慧安全遮罩：背景定時與啟動驗證僅於本機執行，不回傳任何生物資訊。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun CacheSyncSettingsSubScreen(
    uiState: MainUiState,
    onSetCacheDuration: (Int) -> Unit,
    onSetAutoRefreshExpiredData: (Boolean) -> Unit,
    onManualSync: () -> Unit,
    onClearCachedData: () -> Unit,
    onRefreshWidgets: () -> Unit
) {
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Strict Background Traffic Guard Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.autoRefreshExpiredDataEnabled) TcfshGoldAccent.copy(alpha = 0.16f)
                                    else ScorePassGreen.copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = if (uiState.autoRefreshExpiredDataEnabled) TcfshGoldAccent else ScorePassGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "啟動時自動於背景更新過期快取",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "預設關閉。關閉時開啟 App 僅讀取本機快取，未經您手動點擊絕不自動連線消耗流量。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = uiState.autoRefreshExpiredDataEnabled,
                        onCheckedChange = onSetAutoRefreshExpiredData,
                        modifier = Modifier.testTag("auto_refresh_expired_switch")
                    )
                }
            }
        }

        // Cache Duration Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timelapse,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "快取保存期限與更新頻率",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "進入 App 時將直接顯示快取資料。若快取超過所選天數，將自動嘗試連線更新；選擇「僅手動更新」則完全不在啟動時自動發起連線，杜絕流量異常。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                val durationOptions = listOf(
                    3 to "3 天自動更新",
                    7 to "7 天自動更新 (預設)",
                    14 to "14 天自動更新",
                    30 to "30 天自動更新",
                    -1 to "僅手動更新 (永不自動連線)"
                )

                durationOptions.forEach { (days, label) ->
                    val isSelected = uiState.cacheDurationDays == days
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSetCacheDuration(days) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { onSetCacheDuration(days) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Cache Status & Sync Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = ScorePassGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "本機快取狀態",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                val syncTimeText = if (uiState.lastDataSyncTimestamp > 0) {
                    val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.TAIWAN)
                    sdf.format(Date(uiState.lastDataSyncTimestamp))
                } else "尚未進行完整連線同步"

                SettingRow(
                    icon = Icons.Default.Schedule,
                    title = "上次資料同步時間",
                    value = syncTimeText
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                SettingRow(
                    icon = Icons.Default.FolderZip,
                    title = "快取涵蓋範圍",
                    value = "四核心分頁 (段考、學期、獎懲缺曠、學生資訊)"
                )

                Spacer(modifier = Modifier.height(16.dp))

                GlassButton(
                    onClick = onManualSync,
                    enabled = !uiState.isManualSyncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("manual_sync_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (uiState.isManualSyncing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("正在連線校務系統同步中...")
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("立即手動連線校務系統更新快取", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Maintenance Tools Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Widgets,
                        contentDescription = null,
                        tint = TcfshBlueAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "實用維護工具",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                GlassOutlinedButton(
                    onClick = onRefreshWidgets,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("refresh_widgets_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("立即重新整理所有桌面小工具")
                }

                GlassOutlinedButton(
                    onClick = { showClearCacheConfirm = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("clear_academic_cache_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = ScoreFailRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("清除成績與課表快取（保留登入與待辦）", color = ScoreFailRed)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            title = { Text("清除本機快取") },
            text = {
                Text("將會清除本機的成績、課表、獎懲缺曠與報表分析快取。\n您的登入憑證、待辦清單、iCal 行事曆訂閱與偏好設定都會完整保留，之後可隨時重新同步。")
            },
            confirmButton = {
                GlassButton(
                    onClick = {
                        showClearCacheConfirm = false
                        onClearCachedData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ScoreFailRed),
                    modifier = Modifier.testTag("confirm_clear_cache_button")
                ) {
                    Text("確認清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}



@Composable
private fun SystemLogsSubScreen(
    uiState: MainUiState,
    onSelectCategory: (SystemLogCategory) -> Unit,
    onRefreshLogs: () -> Unit,
    onClearLogs: () -> Unit,
    onGetExportText: () -> String
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Traffic Guard Status Banner
        val strictProtected = !uiState.isScoreNotificationEnabled &&
            !uiState.calendarAutoSyncEnabled &&
            !uiState.autoRefreshExpiredDataEnabled
        val targetLabel = uiState.targetMonitoredExamName.ifBlank {
            TargetExamOrder.fromOrder(uiState.targetMonitoredExamOrder).label
        }
        val activeAllowedList = buildList {
            if (uiState.isScoreNotificationEnabled) {
                add("成績檢查（每 ${uiState.scanFrequencyHours} 小時 · $targetLabel）")
            }
            if (uiState.calendarAutoSyncEnabled) {
                add("行事曆同步（每 ${uiState.calendarAutoSyncFrequencyHours} 小時）")
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (strictProtected) {
                    ScorePassGreen.copy(alpha = 0.10f)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (strictProtected) ScorePassGreen.copy(alpha = 0.18f)
                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (strictProtected) ScorePassGreen else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            strictProtected -> "嚴格背景流量封鎖啟動中"
                            activeAllowedList.isNotEmpty() -> "背景連線僅開放白名單通道 (${activeAllowedList.size}/2)"
                            else -> "所有自動背景檢查已關閉"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (strictProtected) ScorePassGreen else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (activeAllowedList.isEmpty()) {
                            "所有非前景手動操作及背景 WorkManager 網路請求均會被 Traffic Guard 攔截並記錄。"
                        } else {
                            "開放項目：${activeAllowedList.joinToString("、")}；其餘背景請求一律嚴格封鎖，每次背景連線均留下稽核日誌。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        // Category Filter Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SystemLogCategory.entries) { category ->
                val isSelected = uiState.selectedLogCategory == category
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectCategory(category) },
                    label = {
                        Text(
                            text = category.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier.testTag("log_filter_${category.name}")
                )
            }
        }

        // Toolbar Actions Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassOutlinedButton(
                onClick = onRefreshLogs,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("refresh_system_logs_btn")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("重新整理", fontSize = 12.sp)
            }

            GlassOutlinedButton(
                onClick = {
                    val exportText = onGetExportText()
                    clipboardManager.setText(AnnotatedString(exportText))
                    android.widget.Toast.makeText(
                        context,
                        "已複製系統運作日誌至剪貼簿",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("copy_system_logs_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("複製匯出", fontSize = 12.sp)
            }

            GlassOutlinedButton(
                onClick = { showClearConfirm = true },
                enabled = uiState.systemLogs.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(0.85f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("clear_system_logs_btn")
            ) {
                Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = null,
                    tint = if (uiState.systemLogs.isNotEmpty()) ScoreFailRed else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    "清除",
                    fontSize = 12.sp,
                    color = if (uiState.systemLogs.isNotEmpty()) ScoreFailRed else MaterialTheme.colorScheme.outline
                )
            }
        }

        Text(
            text = "篩選結果：${uiState.selectedLogCategory.label} · 共 ${uiState.systemLogs.size} 筆（台北時間 UTC+8）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Log Entries List
        if (uiState.systemLogs.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.HistoryToggleOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "目前「${uiState.selectedLogCategory.label}」尚無紀錄",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "當系統發送通知、檢查新成績、連線同步校務資料或攔截背景流量時，將自動紀錄精確時間與明細於此。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("system_logs_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.systemLogs, key = { it.id }) { entry ->
                    SystemLogItemCard(entry = entry)
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清除所有系統日誌") },
            text = { Text("確定要清空所有通知、連線同步與流量攔截稽核紀錄嗎？此動作無法復原。") },
            confirmButton = {
                GlassButton(
                    onClick = {
                        onClearLogs()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ScoreFailRed)
                ) {
                    Text("確認清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun SystemLogItemCard(entry: SystemLogEntry) {
    val severityColor = when (entry.severity) {
        SystemLogSeverity.SUCCESS -> ScorePassGreen
        SystemLogSeverity.INFO -> MaterialTheme.colorScheme.primary
        SystemLogSeverity.BLOCKED -> Color(0xFFB45309)
        SystemLogSeverity.WARNING -> TcfshGoldAccent
        SystemLogSeverity.ERROR -> ScoreFailRed
    }
    val categoryColor = when (entry.category) {
        SystemLogCategory.NOTIFICATION -> Color(0xFF0284C7)
        SystemLogCategory.SCORE_CHECK -> TcfshGoldAccent
        SystemLogCategory.SCHOOL_SYNC -> MaterialTheme.colorScheme.primary
        SystemLogCategory.TRAFFIC_GUARD -> Color(0xFFB45309)
        SystemLogCategory.CALENDAR_WIDGET -> ScorePassGreen
        SystemLogCategory.ERROR -> ScoreFailRed
        SystemLogCategory.ALL -> MaterialTheme.colorScheme.secondary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = categoryColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = entry.category.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = categoryColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = severityColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = entry.severity.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = severityColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    entry.durationMs?.let { ms ->
                        Text(
                            text = "${ms}ms",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                Text(
                    text = entry.formattedDateTime,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (entry.detail.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = entry.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun AppearanceSettingsSubScreen(
    uiState: MainUiState,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetUiTheme: (AppUiTheme) -> Unit,
    onSetM3DynamicColor: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsSectionHeader("介面設計主題")

        Text(
            text = "可自由切換保留的「Miuix 液體玻璃」與從頭打造的全新「Google Material 3」獨立介面，切換後立即生效並自動儲存。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val uiThemeOptions = listOf(
            Triple(
                AppUiTheme.MIUIX_GLASS,
                Icons.Default.BlurOn,
                "保留原始 Miuix 液體玻璃主題、毛玻璃導航列與光影折射按鈕"
            ),
            Triple(
                AppUiTheme.MATERIAL_3,
                Icons.Default.AutoAwesome,
                "獨立撰寫的全新 Google Material 3 介面，支援動態色彩與 tonal 層次"
            )
        )

        uiThemeOptions.forEach { (theme, icon, desc) ->
            val isSelected = uiState.uiTheme == theme
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ui_theme_option_${theme.name}")
                    .clickable { onSetUiTheme(theme) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 1.dp)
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
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = theme.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSetUiTheme(theme) }
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Material 3 動態色彩（Material You）",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "在 Google Material 3 主題下從系統桌布擷取色盤"
                        } else {
                            "需 Android 12 以上系統；較舊版本使用 Google Blue 色盤"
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

        SettingsSectionHeader("深淺色模式")

        Text(
            text = "選擇最適合您的介面色彩模式，設定會立即套用並自動儲存。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val options = listOf(
            Triple(AppThemeMode.SYSTEM, Icons.Default.BrightnessAuto, "依據 Android 系統深色模式自動切換"),
            Triple(AppThemeMode.LIGHT, Icons.Default.LightMode, "明亮清爽配色，適合日間與戶外閱讀"),
            Triple(AppThemeMode.DARK, Icons.Default.DarkMode, "柔和深色配色，降低夜間閱讀刺眼感")
        )

        options.forEach { (mode, icon, desc) ->
            val isSelected = uiState.themeMode == mode
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_option_${mode.name}")
                    .clickable { onSetThemeMode(mode) },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 2.dp else 1.dp)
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
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSetThemeMode(mode) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerConnectionSettingsSubScreen(
    uiState: MainUiState,
    currentSchool: SupportedSchool,
    onShowServerConfig: () -> Unit,
    onRunDiagnostics: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Server Endpoint Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Dns,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "校務系統伺服器端點",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                SettingRow(
                    icon = Icons.Default.School,
                    title = "目前對接高中",
                    value = "${currentSchool.fullName} (${currentSchool.code})"
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                SettingRow(
                    icon = Icons.Default.Language,
                    title = "系統連線端點 (Base URL)",
                    value = uiState.serverUrl
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)

                SettingRow(
                    icon = Icons.Default.Security,
                    title = "網路安全通訊",
                    value = "HTTPS 憑證驗證 · 純客戶端直連"
                )

                Spacer(modifier = Modifier.height(16.dp))

                GlassOutlinedButton(
                    onClick = onShowServerConfig,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("switch_school_server_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("切換學校或自訂伺服器端點")
                }
            }
        }

        // Diagnostics Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.NetworkCheck,
                        contentDescription = null,
                        tint = CampusSky,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "校務網路連線診斷",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                Text(
                    text = "檢測 DNS 解析、出口 IP（是否為境外機房）、Port 443 TCP 連線與 HTTP 回應狀態碼，協助快速排除無法連線的問題。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 19.sp
                )
                GlassButton(
                    onClick = onRunDiagnostics,
                    enabled = !uiState.isRunningDiagnostics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_run_diagnostics_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (uiState.isRunningDiagnostics) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("檢測連線狀態中...")
                    } else {
                        Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("執行校務網路連線診斷", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsNetworkDiagnosticDialog(
    isRunning: Boolean,
    result: NetworkDiagnosticResult?,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.NetworkCheck,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("校務網路連線診斷報告")
            }
        },
        text = {
            if (isRunning) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("正在檢測 DNS、TCP 與防火牆狀態...")
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    result?.let { d ->
                        SettingRow(Icons.Default.Language, "目標主機", d.targetUrl)
                        SettingRow(Icons.Default.Dns, "DNS 解析 IP", d.resolvedIp ?: "解析失敗")
                        SettingRow(
                            Icons.Default.Public,
                            "本機出口 IP",
                            "${d.publicIp ?: "未知"} ${if (d.isOverseasOrCloud) "(雲端/海外機房)" else "(台灣本地)"}"
                        )
                        SettingRow(
                            if (d.tcpConnected) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            "TCP 連線 (Port 443)",
                            if (d.tcpConnected) "成功" else "被防火牆拒絕 (RST/Refused)"
                        )
                        SettingRow(
                            if (d.sslHandshakeOk) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            "SSL / HTTP 狀態",
                            if (d.sslHandshakeOk) "狀態碼 ${d.httpStatusCode}" else "連線受阻"
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = d.message,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            GlassButton(onClick = onDismiss) {
                Text("了解並關閉")
            }
        }
    )
}

private fun formatCacheDuration(days: Int): String {
    return when (days) {
        -1 -> "僅手動更新"
        else -> "${days}天"
    }
}

private fun formatBiometricInterval(days: Int): String {
    return when (days) {
        0 -> "每次開啟"
        -1 -> "永不驗證"
        else -> "${days}天"
    }
}

@Composable
fun ProfileField(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.7f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
    }
}

@Composable
fun SettingRow(icon: ImageVector, title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun ServerConfigDialog(
    currentSchool: SupportedSchool,
    serverUrl: String,
    schoolCode: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var tempUrl by remember { mutableStateOf(serverUrl) }
    var tempCode by remember { mutableStateOf(schoolCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("選擇學校或自訂端點") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "點選快速切換學校：",
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassTonalButton(
                        onClick = {
                            tempUrl = SupportedSchool.TCFSH.baseUrl
                            tempCode = SupportedSchool.TCFSH.code
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("臺中一中", fontSize = 12.sp)
                    }
                    GlassTonalButton(
                        onClick = {
                            tempUrl = SupportedSchool.TCGS.baseUrl
                            tempCode = SupportedSchool.TCGS.code
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("臺中女中", fontSize = 12.sp)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassTonalButton(
                        onClick = {
                            tempUrl = SupportedSchool.TCSSH.baseUrl
                            tempCode = SupportedSchool.TCSSH.code
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("臺中二中", fontSize = 12.sp)
                    }
                    GlassTonalButton(
                        onClick = {
                            tempUrl = SupportedSchool.SSSH.baseUrl
                            tempCode = SupportedSchool.SSSH.code
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("新社高中", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = tempUrl,
                    onValueChange = { tempUrl = it },
                    label = { Text("Base URL") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tempCode,
                    onValueChange = { tempCode = it },
                    label = { Text("學校代碼 (sch_no)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GlassButton(onClick = { onSave(tempUrl, tempCode) }) {
                Text("儲存端點")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}


@Composable
fun PasswordSyncDialog(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onUpdatePassword: (newPassword: String, verifyOnline: Boolean) -> Unit,
    onClearState: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.passwordUpdateSuccessMessage) {
        if (uiState.passwordUpdateSuccessMessage != null) {
            onClearState()
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!uiState.isUpdatingPassword) {
                onClearState()
                onDismiss()
            }
        },
        title = { Text("更新校務系統密碼") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "學號：${uiState.savedStudentId.ifBlank { uiState.currentStudent?.studentId ?: "--" }}\n當校務系統密碼被重置或變更時，可直接在此更新 Android Keystore AES-256 加密密碼，無須登出重設。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (uiState.passwordUpdateError != null) onClearState()
                    },
                    enabled = !uiState.isUpdatingPassword,
                    label = { Text("新的校務系統密碼") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (passwordVisible) "隱藏密碼" else "顯示密碼"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_update_input")
                )

                if (!uiState.passwordUpdateError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ScoreFailContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = uiState.passwordUpdateError,
                                style = MaterialTheme.typography.bodySmall,
                                color = ScoreFailRed
                            )
                            if (password.isNotBlank() && !uiState.isUpdatingPassword) {
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(
                                    onClick = { onUpdatePassword(password.trim(), false) },
                                    modifier = Modifier.testTag("fallback_overwrite_password_btn"),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("仍直接覆寫本機加密密碼", color = ScoreFailRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassButton(
                    onClick = { if (password.isNotBlank()) onUpdatePassword(password.trim(), true) },
                    enabled = password.isNotBlank() && !uiState.isUpdatingPassword,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("verify_update_password_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (uiState.isUpdatingPassword) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("正在連線驗證新密碼...")
                    } else {
                        Text("線上驗證並更新")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassOutlinedButton(
                        onClick = { if (password.isNotBlank()) onUpdatePassword(password.trim(), false) },
                        enabled = password.isNotBlank() && !uiState.isUpdatingPassword,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("direct_overwrite_password_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("直接覆寫儲存", fontSize = 12.sp)
                    }

                    TextButton(
                        onClick = {
                            onClearState()
                            onDismiss()
                        },
                        enabled = !uiState.isUpdatingPassword,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("cancel_update_password_btn")
                    ) {
                        Text("取消")
                    }
                }
            }
        },
        dismissButton = null
    )
}

@Composable
fun ExamDateEditDialog(
    examId: Int,
    examName: String,
    currentConfig: ExamScheduleConfig,
    onDismiss: () -> Unit,
    onSave: (ExamScheduleConfig) -> Unit
) {
    val existing = when (examId) {
        1 -> currentConfig.exam1
        2 -> currentConfig.exam2
        else -> currentConfig.exam3
    }
    var dateText by remember(existing.dateString) { mutableStateOf(existing.dateString) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("設定【$examName】日期") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "格式請輸入：YYYY-MM-DD (例如 2026-10-15)\n於此日期起算至設定天數內，背景將執行成績查詢。",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("考試日期") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    val updated = when (examId) {
                        1 -> currentConfig.copy(exam1 = currentConfig.exam1.copy(dateString = dateText.trim()))
                        2 -> currentConfig.copy(exam2 = currentConfig.exam2.copy(dateString = dateText.trim()))
                        else -> currentConfig.copy(exam3 = currentConfig.exam3.copy(dateString = dateText.trim()))
                    }
                    onSave(updated)
                }
            ) {
                Text("儲存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
