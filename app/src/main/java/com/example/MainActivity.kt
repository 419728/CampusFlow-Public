package com.example

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppUiTheme
import com.example.ui.material3.Material3MainApp
import com.example.ui.material3.theme.GoogleMaterial3Theme
import com.example.ui.components.LogoutConfirmDialog
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.BiometricAction
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Color
import com.example.ui.components.LiquidGlassAmbientCanvas
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassButtonStyle
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPillBadge
import com.example.ui.components.LocalAppBackdrop
import com.example.ui.viewmodel.MainViewModel
import com.example.util.BiometricAuthManager
import com.example.util.CredentialPasswordHelper
import com.example.util.GooglePasswordFetchResult
import com.example.widget.CampusWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.graphics.luminance

class MainActivity : FragmentActivity() {
    private val pendingWidgetIntent = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingWidgetIntent.value = intent
        setContent {
            val mainViewModel: MainViewModel = viewModel()
            val launchIntent by pendingWidgetIntent.collectAsStateWithLifecycle()
            LaunchedEffect(launchIntent) {
                launchIntent?.let { currentIntent ->
                    val tabName = currentIntent.getStringExtra(CampusWidgetUpdater.EXTRA_OPEN_TAB)
                    if (!tabName.isNullOrBlank()) {
                        mainViewModel.handleWidgetLaunchExtras(
                            tabName = tabName,
                            scheduleSubTabName = currentIntent.getStringExtra(CampusWidgetUpdater.EXTRA_OPEN_SCHEDULE_SUBTAB),
                            academicsSubTabName = currentIntent.getStringExtra(CampusWidgetUpdater.EXTRA_OPEN_ACADEMICS_SUBTAB)
                        )
                        currentIntent.removeExtra(CampusWidgetUpdater.EXTRA_OPEN_TAB)
                    }
                    pendingWidgetIntent.value = null
                }
            }
            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            when (uiState.uiTheme) {
                AppUiTheme.MIUIX_GLASS -> {
                    MyApplicationTheme(themeMode = uiState.themeMode) {
                        MainApp(mainViewModel = mainViewModel)
                    }
                }
                AppUiTheme.MATERIAL_3 -> {
                    GoogleMaterial3Theme(
                        themeMode = uiState.themeMode,
                        dynamicColor = uiState.m3DynamicColor
                    ) {
                        Material3MainApp(mainViewModel = mainViewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingWidgetIntent.value = intent
    }
}

@Composable
fun MainApp(mainViewModel: MainViewModel) {
    val loginState by mainViewModel.loginState.collectAsStateWithLifecycle()
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.refreshLocalPersonalData()
                mainViewModel.checkForAppUpdateIfDue()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Handle biometric authentication requests (Auto-login vs Unlock Password vs 7-day Lock)
    LaunchedEffect(loginState.biometricPromptRequest?.eventId) {
        val req = loginState.biometricPromptRequest
        if (req != null && activity != null) {
            val title = when (req.action) {
                BiometricAction.AUTO_LOGIN -> "${req.schoolName}校務自動登入"
                BiometricAction.UNLOCK_PASSWORD -> "解鎖${req.schoolName}校務密碼"
                BiometricAction.VERIFY_7DAY_LOCK -> "身分安全定期校驗"
            }
            val subtitle = when (req.action) {
                BiometricAction.AUTO_LOGIN -> "請感應指紋或輸入螢幕密碼以直接登入"
                BiometricAction.UNLOCK_PASSWORD -> "請感應指紋或輸入螢幕密碼以填入密碼"
                BiometricAction.VERIFY_7DAY_LOCK -> "為保護您的成績隱私，每 7 天請校驗指紋或手機密碼"
            }

            BiometricAuthManager.authenticate(
                activity = activity,
                title = title,
                subtitle = subtitle,
                onSuccess = {
                    mainViewModel.onBiometricAuthSuccess(req.action)
                },
                onError = { _, _ ->
                    mainViewModel.onBiometricAuthDismissed(req.action)
                },
                onFailed = {
                    // Fingerprint not recognized; system prompt remains open or prompts retry
                }
            )
        }
    }

    // Offer saving newly typed credentials into Google Password Manager upon successful login
    LaunchedEffect(loginState.pendingGoogleSavePrompt) {
        val cred = loginState.pendingGoogleSavePrompt ?: return@LaunchedEffect
        mainViewModel.consumePendingGoogleSave()
        if (activity != null) {
            CredentialPasswordHelper.savePasswordToGoogle(
                activityContext = activity,
                studentId = cred.first,
                password = cred.second
            )
        }
    }

    // Offer updating credentials in Google Password Manager when updated in Settings
    LaunchedEffect(uiState.pendingGooglePasswordUpdatePrompt) {
        val cred = uiState.pendingGooglePasswordUpdatePrompt ?: return@LaunchedEffect
        mainViewModel.consumePendingGooglePasswordUpdate()
        if (activity != null) {
            CredentialPasswordHelper.savePasswordToGoogle(
                activityContext = activity,
                studentId = cred.first,
                password = cred.second
            )
        }
    }

    var showGuestHelpAbout by remember { mutableStateOf(false) }

    when {
        showGuestHelpAbout -> {
            GuestHelpAboutScreen(
                uiState = uiState,
                onClose = { showGuestHelpAbout = false },
                onRunDiagnostics = mainViewModel::runNetworkDiagnostics,
                onSetUpdateCheckIntervalDays = mainViewModel::setUpdateCheckIntervalDays,
                onToggleIncludePrerelease = mainViewModel::setIncludePrereleaseUpdates,
                onCheckForAppUpdateManual = mainViewModel::checkForAppUpdateManual,
                onOpenUpdateDialog = mainViewModel::openUpdateDialog,
                onRefreshReadmeManual = mainViewModel::refreshReadmeManual,
                onLoadReleaseHistory = mainViewModel::loadReleaseHistory,
                onSetReleaseHistoryFilter = mainViewModel::setReleaseHistoryFilter,
                onDownloadHistoricalApk = mainViewModel::downloadHistoricalApk,
                onCancelHistoricalApkDownload = mainViewModel::cancelHistoricalApkDownload,
                onDownloadReleaseSource = mainViewModel::downloadReleaseSource,
                onCancelReleaseSourceDownload = mainViewModel::cancelReleaseSourceDownload,
                onClearReleaseHistoryCache = mainViewModel::clearReleaseHistoryDownloadCache,
                onClearReleaseHistoryMessages = mainViewModel::clearReleaseHistoryMessages
            )
            if (uiState.isRunningDiagnostics || uiState.diagnosticResult != null) {
                SettingsNetworkDiagnosticDialog(
                    isRunning = uiState.isRunningDiagnostics,
                    result = uiState.diagnosticResult,
                    onDismiss = mainViewModel::dismissDiagnostics
                )
            }
        }
        !uiState.hasAcceptedDisclaimer -> {
            DisclaimerConsentScreen(
                onAgreeAndContinue = mainViewModel::acceptDisclaimer,
                onOpenGuestHelpAbout = { showGuestHelpAbout = true }
            )
        }
        !uiState.isLoggedIn -> {
            LoginScreen(
                loginState = loginState,
                uiState = uiState,
                onSelectSchool = mainViewModel::selectSchool,
                onStudentIdChange = mainViewModel::onStudentIdChange,
                onPasswordChange = mainViewModel::onPasswordChange,
                onValidateCodeChange = mainViewModel::onValidateCodeChange,
                onRefreshCaptcha = mainViewModel::loadCaptcha,
                onAutoRecognizeCaptcha = mainViewModel::autoRecognizeCaptcha,
                onLoginClick = mainViewModel::login,
                onRunDiagnostics = mainViewModel::runNetworkDiagnostics,
                onDismissDiagnostics = mainViewModel::dismissDiagnostics,
                onUpdateServerConfig = mainViewModel::updateServerConfig,
                onFetchFromGooglePasswordManager = {
                    if (activity != null) {
                        mainViewModel.onStartGoogleCredentialFetch()
                        coroutineScope.launch {
                            when (val res = CredentialPasswordHelper.getSavedPasswordFromGoogle(activity)) {
                                is GooglePasswordFetchResult.Success -> {
                                    mainViewModel.onGoogleCredentialFetched(res.studentId, res.password)
                                }
                                is GooglePasswordFetchResult.NoCredentials -> {
                                    mainViewModel.onGoogleCredentialFeedback(
                                        "Google 密碼庫尚無本 App 憑證；可點擊「學號」或「密碼」輸入框，從系統「自動填入」選取網站 tchs.mlife.org.tw 儲存的帳密。"
                                    )
                                }
                                is GooglePasswordFetchResult.Cancelled -> {
                                    mainViewModel.onGoogleCredentialFeedback(null)
                                }
                                is GooglePasswordFetchResult.Error -> {
                                    mainViewModel.onGoogleCredentialFeedback(res.message)
                                }
                            }
                        }
                    }
                },
                onDismissCredentialMessage = mainViewModel::dismissCredentialHelperMessage,
                onOpenGuestHelpAbout = { showGuestHelpAbout = true }
            )
        }
        !uiState.hasCompletedInitialOnboarding -> {
            InitialOnboardingScreen(
                uiState = uiState,
                onComplete = mainViewModel::completeInitialOnboarding
            )
        }
        else -> {
        // Handle Back button to return to TODAY tab if not on TODAY
        BackHandler(enabled = uiState.activeTab != AppTab.TODAY) {
            mainViewModel.selectTab(AppTab.TODAY)
        }

        val contentBackdrop = rememberLayerBackdrop()
        val isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
        val glassStyle = GlassDefaults.style(isDark)
        val glassStroke = GlassEdgeStrokes.forTheme(isDark)
        val tabs = remember { AppTab.entries }
        val selectedTabIndex = tabs.indexOf(uiState.activeTab).coerceAtLeast(0)
        val navItems = remember(uiState.activeTab) {
            listOf(
                GlassNavigationItem(
                    icon = if (uiState.activeTab == AppTab.TODAY) Icons.Default.Today else Icons.Outlined.Today,
                    label = "今日",
                    contentDescription = "今日總覽"
                ),
                GlassNavigationItem(
                    icon = if (uiState.activeTab == AppTab.SCHEDULE) Icons.Default.CalendarMonth else Icons.Outlined.CalendarMonth,
                    label = "課表",
                    contentDescription = "課表行事曆"
                ),
                GlassNavigationItem(
                    icon = if (uiState.activeTab == AppTab.ACADEMICS) Icons.Default.School else Icons.Outlined.School,
                    label = "成績",
                    contentDescription = "成績獎懲"
                ),
                GlassNavigationItem(
                    icon = if (uiState.activeTab == AppTab.SETTINGS) Icons.Default.Tune else Icons.Outlined.Tune,
                    label = "設定",
                    contentDescription = "設定"
                )
            )
        }

        CompositionLocalProvider(LocalAppBackdrop provides contentBackdrop) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            LiquidGlassAmbientCanvas(modifier = Modifier.fillMaxSize()) {
                // Full-bleed content layer recorded for real-time Miuix liquid glass blur & refraction
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(contentBackdrop)
                        .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                        .padding(
                            start = if (useNavRail) 84.dp else 0.dp,
                            bottom = 0.dp
                        )
                ) {
                    val bottomSpacer = if (useNavRail) 0.dp else 88.dp
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = bottomSpacer)
                    ) {
                        when (uiState.activeTab) {
                            AppTab.TODAY -> TodayScreen(
                                uiState = uiState,
                                onOpenTimetable = {
                                    mainViewModel.selectScheduleSubTab(com.example.ui.viewmodel.ScheduleSubTab.TIMETABLE)
                                },
                                onOpenCalendar = {
                                    mainViewModel.selectScheduleSubTab(com.example.ui.viewmodel.ScheduleSubTab.CALENDAR)
                                },
                                onOpenExams = {
                                    mainViewModel.selectAcademicsSubTab(com.example.ui.viewmodel.AcademicsSubTab.EXAMS)
                                },
                                onSyncTimetable = { mainViewModel.syncTimetableFromSchool() },
                                onSetTodoFilter = mainViewModel::setTodoFilter,
                                onUpsertTodo = mainViewModel::addOrUpdateTodo,
                                onToggleTodoCompleted = mainViewModel::toggleTodoCompleted,
                                onDeleteTodo = mainViewModel::deleteTodo
                            )
                            AppTab.SCHEDULE -> ScheduleHubScreen(
                                uiState = uiState,
                                onSelectSubTab = mainViewModel::selectScheduleSubTab,
                                onSyncTimetable = { mainViewModel.syncTimetableFromSchool() },
                                onSyncTimetableWithDate = { yyyymmdd -> mainViewModel.syncTimetableFromSchool(yyyymmdd) },
                                onEditLesson = mainViewModel::editLesson,
                                onRestoreOriginalTimetable = mainViewModel::restoreOriginalTimetable,
                                onDismissTimetableMessage = mainViewModel::dismissTimetableMessage,
                                onSyncICal = mainViewModel::syncICalCalendar,
                                onSaveAndSyncICalSubscription = mainViewModel::saveAndSyncICalSubscription,
                                onSyncAllICalSubscriptions = mainViewModel::syncAllICalSubscriptions,
                                onSyncSingleICalSubscription = mainViewModel::syncSingleICalSubscription,
                                onToggleICalSubscription = mainViewModel::toggleICalSubscriptionEnabled,
                                onDeleteICalSubscription = mainViewModel::deleteICalSubscription,
                                onClearICal = mainViewModel::clearICalCalendar,
                                onToggleCalendarAutoSync = mainViewModel::setCalendarAutoSyncEnabled,
                                onSetCalendarAutoSyncFrequencyHours = mainViewModel::setCalendarAutoSyncFrequencyHours,
                                onDismissCalendarMessage = mainViewModel::dismissCalendarSyncMessage,
                                onSelectCalendarDate = mainViewModel::selectCalendarDate,
                                onChangeCalendarMonth = mainViewModel::changeCalendarMonth
                            )
                            AppTab.ACADEMICS -> AcademicsHubScreen(
                                uiState = uiState,
                                onSelectSubTab = mainViewModel::selectAcademicsSubTab,
                                onSelectSemester = mainViewModel::selectSemester,
                                onSelectExam = mainViewModel::selectExam,
                                onConductSubTabChange = mainViewModel::setConductSubTab,
                                onRefresh = mainViewModel::manualFullRemoteSync,
                                onAnalyzeSchoolDistribution = mainViewModel::analyzeCurrentExamSchoolDistribution,
                                onDismissSchoolDistMessage = mainViewModel::dismissSchoolDistributionMessage,
                                onAnalyzeSubjectRank = mainViewModel::analyzeCurrentExamSubjectRank,
                                onDismissSubjectRankMessage = mainViewModel::dismissSubjectRankMessage,
                                onToggleLiveScoreWeighted = mainViewModel::setLiveScoreUseWeighted
                            )
                            AppTab.SETTINGS -> ProfileScreen(
                                uiState = uiState,
                                onLogout = mainViewModel::logout,
                                onSetThemeMode = mainViewModel::setThemeMode,
                                onSetUiTheme = mainViewModel::setUiTheme,
                                onSetM3DynamicColor = mainViewModel::setM3DynamicColor,
                                onUpdateServerConfig = mainViewModel::updateServerConfig,
                                onToggleMorningNotif = mainViewModel::setMorningCourseNotifEnabled,
                                onSetMorningTime = mainViewModel::setMorningCourseNotifTime,
                                onToggleMorningSkipHolidays = mainViewModel::setMorningSkipHolidays,
                                onPreviewMorningNotif = mainViewModel::previewMorningNotification,
                                onToggleCalendarNotif = mainViewModel::setCalendarNotifEnabled,
                                onSetCalendarLeadMinutes = mainViewModel::setCalendarNotifLeadMinutes,
                                onToggleCalendarAutoSync = mainViewModel::setCalendarAutoSyncEnabled,
                                onSetCalendarAutoSyncFrequencyHours = mainViewModel::setCalendarAutoSyncFrequencyHours,
                                onPreviewCalendarNotif = mainViewModel::previewCalendarNotification,
                                onToggleScoreNotification = mainViewModel::setScoreNotificationEnabled,
                                onSelectTargetMonitoredExam = mainViewModel::setTargetMonitoredExam,
                                onSetScanDurationDays = mainViewModel::setScanDurationDays,
                                onSetScanFrequencyHours = mainViewModel::setScanFrequencyHours,
                                onTriggerTestScan = mainViewModel::triggerTestScan,
                                onSyncCurrentPassword = { pwd -> mainViewModel.syncSessionPasswordToKeystore(pwd) },
                                onUpdatePassword = mainViewModel::updatePasswordWithVerification,
                                onClearPasswordUpdateState = mainViewModel::clearPasswordUpdateState,
                                onSetMonitoringMode = mainViewModel::setScanMonitoringMode,
                                onUpdateExamScheduleConfig = mainViewModel::updateExamScheduleConfig,
                                onSetCacheDurationDays = mainViewModel::setCacheDurationDays,
                                onSetBiometricVerifyIntervalDays = mainViewModel::setBiometricVerifyIntervalDays,
                                onManualFullSync = mainViewModel::manualFullRemoteSync,
                                onSetAutoRefreshExpiredData = mainViewModel::setAutoRefreshExpiredDataEnabled,
                                onSelectLogCategory = mainViewModel::selectLogCategory,
                                onRefreshSystemLogs = mainViewModel::refreshSystemLogs,
                                onClearSystemLogs = mainViewModel::clearSystemLogs,
                                onGetSystemLogsExportText = mainViewModel::getSystemLogsExportText,
                                onSetUpdateCheckIntervalDays = mainViewModel::setUpdateCheckIntervalDays,
                                onToggleIncludePrerelease = mainViewModel::setIncludePrereleaseUpdates,
                                onCheckForAppUpdateManual = mainViewModel::checkForAppUpdateManual,
                                onOpenUpdateDialog = mainViewModel::openUpdateDialog,
                                onRefreshReadmeManual = mainViewModel::refreshReadmeManual,
                                onInitReportExport = mainViewModel::initExamReportExportSelection,
                                onSelectReportExportSemester = mainViewModel::selectReportExportSemester,
                                onSelectReportExportExam = mainViewModel::selectReportExportExam,
                                onSelectReportExportFormat = mainViewModel::selectReportExportFormat,
                                onUpdateReportExportCustomFormat = mainViewModel::updateReportExportCustomFormat,
                                onUpdateReportExportOptions = mainViewModel::updateReportExportOptions,
                                onResetReportExportOptions = mainViewModel::resetReportExportOptions,
                                onExportExamReport = mainViewModel::exportExamReport,
                                onClearExportedReportTemp = mainViewModel::clearExportedReportTemp,
                                onInitGroupDistribution = mainViewModel::initGroupDistributionSelection,
                                onSelectGroupDistSemester = mainViewModel::selectGroupDistributionSemester,
                                onSelectGroupDistExam = mainViewModel::selectGroupDistributionExam,
                                onSelectGroupDistDept = mainViewModel::selectGroupDistributionDept,
                                onToggleGroupDistCustomDept = mainViewModel::toggleGroupDistributionCustomDept,
                                onUpdateGroupDistCustomDept = mainViewModel::updateGroupDistributionCustomDept,
                                onSelectGroupDistOptionalFormat = mainViewModel::selectGroupDistributionOptionalFormat,
                                onUpdateGroupDistCustomFormat = mainViewModel::updateGroupDistributionCustomFormat,
                                onExportGroupDistribution = mainViewModel::exportGroupDistributionReport,
                                onClearGroupDistributionTemp = mainViewModel::clearGroupDistributionTemp,
                                onToggleSchoolDistEnabled = mainViewModel::setSchoolDistributionEnabled,
                                onSetSchoolDistSyncMode = mainViewModel::setSchoolDistributionSyncMode,
                                onSetSchoolDistDefaultDept = mainViewModel::setSchoolDistributionDefaultDept,
                                onAnalyzeSpecificExamSchoolDist = { seme, exam, dept ->
                                    mainViewModel.analyzeSpecificExamSchoolDistribution(seme, exam, dept)
                                },
                                onClearSchoolDistCache = mainViewModel::clearSchoolDistributionCache,
                                onDismissSchoolDistMessage = mainViewModel::dismissSchoolDistributionMessage,
                                onToggleSubjectRankEnabled = mainViewModel::setSubjectRankEnabled,
                                onSetSubjectRankSyncMode = mainViewModel::setSubjectRankSyncMode,
                                onUpdateSubjectRankOptions = mainViewModel::updateSubjectRankRequestOptions,
                                onResetSubjectRankOptions = mainViewModel::resetSubjectRankRequestOptions,
                                onAnalyzeSpecificExamSubjectRank = { seme, exam ->
                                    mainViewModel.analyzeSpecificExamSubjectRank(seme, exam)
                                },
                                onClearSubjectRankCache = mainViewModel::clearSubjectRankCache,
                                onDismissSubjectRankMessage = mainViewModel::dismissSubjectRankMessage,
                                onToggleLiveScoreWeighted = mainViewModel::setLiveScoreUseWeighted,
                                onLoadReleaseHistory = mainViewModel::loadReleaseHistory,
                                onSetReleaseHistoryFilter = mainViewModel::setReleaseHistoryFilter,
                                onDownloadHistoricalApk = mainViewModel::downloadHistoricalApk,
                                onCancelHistoricalApkDownload = mainViewModel::cancelHistoricalApkDownload,
                                onDownloadReleaseSource = mainViewModel::downloadReleaseSource,
                                onCancelReleaseSourceDownload = mainViewModel::cancelReleaseSourceDownload,
                                onClearReleaseHistoryCache = mainViewModel::clearReleaseHistoryDownloadCache,
                                onClearReleaseHistoryMessages = mainViewModel::clearReleaseHistoryMessages,
                                onRunDiagnostics = mainViewModel::runNetworkDiagnostics,
                                onDismissDiagnostics = mainViewModel::dismissDiagnostics,
                                onClearCachedData = mainViewModel::clearCachedAcademicDataOnly,
                                onRefreshWidgets = mainViewModel::refreshWidgetsManual
                            )
                        }

                        if (uiState.isManualSyncing) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                            )
                        }
                    }
                }

                // Floating Miuix Liquid Glass Navigation Bar (phone) or Navigation Rail (tablet)
                if (useNavRail) {
                    GlassNavigationRail(
                        items = navItems,
                        selectedIndex = selectedTabIndex,
                        onSelect = { idx -> mainViewModel.selectTab(tabs[idx]) },
                        backdrop = contentBackdrop,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .testTag("main_nav_rail"),
                        style = glassStyle,
                        stroke = glassStroke
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        GlassNavigationBar(
                            items = navItems,
                            selectedIndex = selectedTabIndex,
                            onSelect = { idx -> mainViewModel.selectTab(tabs[idx]) },
                            backdrop = contentBackdrop,
                            modifier = Modifier
                                .widthIn(max = GlassNavigationBarDefaults.maxWidth(navItems.size))
                                .testTag("main_bottom_nav"),
                            style = glassStyle,
                            stroke = glassStroke,
                            selectedColor = MiuixTheme.colorScheme.primary,
                            unselectedColor = MiuixTheme.colorScheme.onBackground.copy(alpha = 0.72f)
                        )
                    }
                }
            }

            // Toast feedback for sync status
            LaunchedEffect(uiState.syncStatusMessage) {
                uiState.syncStatusMessage?.let { msg ->
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    mainViewModel.dismissSyncStatusMessage()
                }
            }

            // Toast feedback for notification preview/settings
            LaunchedEffect(uiState.notificationFeedbackMessage) {
                uiState.notificationFeedbackMessage?.let { msg ->
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                    mainViewModel.dismissNotificationFeedbackMessage()
                }
            }

            // Biometric Security Lock Screen Overlay
            if (uiState.isBiometricLockActive) {
                SecurityLockOverlay(
                    schoolName = uiState.selectedSchool.fullName,
                    studentId = uiState.savedStudentId,
                    onUnlock = mainViewModel::request7DayBiometricUnlock,
                    onLogout = mainViewModel::logout
                )
            }
        }
    }
    }
    }

    // Public GitHub Release Update Available Dialog (available both logged in and in guest Help & About)
    if (uiState.appUpdate.showUpdateDialog && uiState.appUpdate.availableRelease != null && !uiState.isBiometricLockActive) {
        com.example.ui.screens.AppUpdateAvailableDialog(
            updateState = uiState.appUpdate,
            onDismiss = mainViewModel::dismissUpdateDialog,
            onSkipVersion = mainViewModel::skipAvailableUpdateVersion,
            onStartDownload = { onReady -> mainViewModel.startApkDownload(onReady) },
            onCancelDownload = mainViewModel::cancelApkDownload
        )
    }
}

@Composable
fun SecurityLockOverlay(
    schoolName: String,
    studentId: String,
    onUnlock: () -> Unit,
    onLogout: () -> Unit
) {
    var showLogoutConfirm by remember { mutableStateOf(false) }

    LiquidGlassAmbientCanvas(
        modifier = Modifier
            .fillMaxSize()
            .testTag("security_lock_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "安全鎖定",
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(52.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassPillBadge(
                text = "每 7 天定期身分校驗",
                containerColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.14f),
                contentColor = MiuixTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "安全驗證保護中",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MiuixTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "為確保為本人操作並保護您的校務成績隱私，每 7 天需校驗指紋、人臉或手機密碼方可查閱。",
                style = MaterialTheme.typography.bodyMedium,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            LiquidGlassCard(
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = schoolName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MiuixTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "已登入學號：$studentId",
                            style = MaterialTheme.typography.bodySmall,
                            color = MiuixTheme.colorScheme.onBackgroundVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            LiquidGlassButton(
                onClick = onUnlock,
                style = LiquidGlassButtonStyle.PRIMARY,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_lock_unlock_button"),
                minHeight = 52.dp
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("立即驗證進入", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }

            Spacer(modifier = Modifier.height(12.dp))

            LiquidGlassButton(
                onClick = { showLogoutConfirm = true },
                style = LiquidGlassButtonStyle.OUTLINED,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("security_lock_logout_button"),
                minHeight = 48.dp
            ) {
                Icon(
                    imageVector = Icons.Default.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("切換帳號或登出", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }

    if (showLogoutConfirm) {
        LogoutConfirmDialog(
            schoolName = schoolName,
            studentId = studentId,
            onDismiss = { showLogoutConfirm = false },
            onConfirmLogout = {
                showLogoutConfirm = false
                onLogout()
            }
        )
    }
}
