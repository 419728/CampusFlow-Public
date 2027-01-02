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
import com.example.ui.components.LogoutConfirmDialog
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.BiometricAction
import androidx.compose.runtime.rememberCoroutineScope
import com.example.ui.viewmodel.MainViewModel
import com.example.util.BiometricAuthManager
import com.example.util.CredentialPasswordHelper
import com.example.util.GooglePasswordFetchResult
import com.example.widget.CampusWidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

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
            MyApplicationTheme(themeMode = uiState.themeMode) {
                MainApp(mainViewModel = mainViewModel)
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
                onThemePreview = mainViewModel::setThemeMode,
                onComplete = mainViewModel::completeInitialOnboarding
            )
        }
        !uiState.hasCompletedInitialCalendarSetup -> {
            InitialCalendarSubscriptionScreen(
                uiState = uiState,
                onLoadCatalog = mainViewModel::loadPresetCalendars,
                onCheckForUpdate = {
                    showGuestHelpAbout = true
                    mainViewModel.checkForAppUpdateManual()
                },
                onConfirmSubscriptions = mainViewModel::completeInitialCalendarSetup,
                onSkip = mainViewModel::skipInitialCalendarSetup
            )
        }
        else -> {
        // Handle Back button to return to TODAY tab if not on TODAY
        BackHandler(enabled = uiState.activeTab != AppTab.TODAY) {
            mainViewModel.selectTab(AppTab.TODAY)
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.testTag("main_nav_rail"),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.TODAY,
                            onClick = { mainViewModel.selectTab(AppTab.TODAY) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.activeTab == AppTab.TODAY) Icons.Default.Today else Icons.Outlined.Today,
                                    contentDescription = "今日總覽"
                                )
                            },
                            label = { Text("今日") },
                            modifier = Modifier.testTag("nav_today_tab")
                        )
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.SCHEDULE,
                            onClick = { mainViewModel.selectTab(AppTab.SCHEDULE) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.activeTab == AppTab.SCHEDULE) Icons.Default.CalendarMonth else Icons.Outlined.CalendarMonth,
                                    contentDescription = "課表行事曆"
                                )
                            },
                            label = { Text("課表") },
                            modifier = Modifier.testTag("nav_schedule_tab")
                        )
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.ACADEMICS,
                            onClick = { mainViewModel.selectTab(AppTab.ACADEMICS) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.activeTab == AppTab.ACADEMICS) Icons.Default.School else Icons.Outlined.School,
                                    contentDescription = "成績獎懲"
                                )
                            },
                            label = { Text("成績") },
                            modifier = Modifier.testTag("nav_academics_tab")
                        )
                        NavigationRailItem(
                            selected = uiState.activeTab == AppTab.SETTINGS,
                            onClick = { mainViewModel.selectTab(AppTab.SETTINGS) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.activeTab == AppTab.SETTINGS) Icons.Default.Tune else Icons.Outlined.Tune,
                                    contentDescription = "設定"
                                )
                            },
                            label = { Text("設定") },
                            modifier = Modifier.testTag("nav_settings_tab")
                        )
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                modifier = Modifier.testTag("main_bottom_nav"),
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                NavigationBarItem(
                                    selected = uiState.activeTab == AppTab.TODAY,
                                    onClick = { mainViewModel.selectTab(AppTab.TODAY) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.TODAY) Icons.Default.Today else Icons.Outlined.Today,
                                            contentDescription = "今日總覽"
                                        )
                                    },
                                    label = { Text("今日總覽") },
                                    modifier = Modifier.testTag("nav_today_tab")
                                )

                                NavigationBarItem(
                                    selected = uiState.activeTab == AppTab.SCHEDULE,
                                    onClick = { mainViewModel.selectTab(AppTab.SCHEDULE) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.SCHEDULE) Icons.Default.CalendarMonth else Icons.Outlined.CalendarMonth,
                                            contentDescription = "課表行事曆"
                                        )
                                    },
                                    label = { Text("課表行事曆") },
                                    modifier = Modifier.testTag("nav_schedule_tab")
                                )

                                NavigationBarItem(
                                    selected = uiState.activeTab == AppTab.ACADEMICS,
                                    onClick = { mainViewModel.selectTab(AppTab.ACADEMICS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.ACADEMICS) Icons.Default.School else Icons.Outlined.School,
                                            contentDescription = "成績獎懲"
                                        )
                                    },
                                    label = { Text("成績獎懲") },
                                    modifier = Modifier.testTag("nav_academics_tab")
                                )

                                NavigationBarItem(
                                    selected = uiState.activeTab == AppTab.SETTINGS,
                                    onClick = { mainViewModel.selectTab(AppTab.SETTINGS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.SETTINGS) Icons.Default.Tune else Icons.Outlined.Tune,
                                            contentDescription = "設定"
                                        )
                                    },
                                    label = { Text("設定") },
                                    modifier = Modifier.testTag("nav_settings_tab")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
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

    // Safeguard prompt when GitHub main/calendars.json version is newer than supported
    if (uiState.calendarCatalogUpdateRequired && uiState.hasCompletedInitialCalendarSetup && !showGuestHelpAbout && !uiState.isBiometricLockActive) {
        AlertDialog(
            onDismissRequest = mainViewModel::dismissCalendarCatalogUpdateWarning,
            title = { Text("建議更新應用程式") },
            text = {
                Text("偵測到 GitHub 上的預設行事曆清單（calendars.json）已更新至新版本（v${uiState.remoteCalendarCatalogVersion}），目前 App 僅支援至 v${com.example.util.PresetCalendarManager.SUPPORTED_SCHEMA_VERSION}。\n請更新學伴 CampusFlow 以確保行事曆同步與格式解析正常。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        mainViewModel.dismissCalendarCatalogUpdateWarning()
                        mainViewModel.checkForAppUpdateManual()
                    }
                ) {
                    Text("立即檢查更新")
                }
            },
            dismissButton = {
                TextButton(onClick = mainViewModel::dismissCalendarCatalogUpdateWarning) {
                    Text("稍後再說")
                }
            }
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

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("security_lock_overlay"),
        color = MaterialTheme.colorScheme.background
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
                    .size(90.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "安全鎖定",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(52.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
            ) {
                Text(
                    text = "每 7 天定期身分校驗",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "安全驗證保護中",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "為確保為本人操作並保護您的校務成績隱私，每 7 天需校驗指紋、人臉或手機密碼方可查閱。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = schoolName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "已登入學號：$studentId",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onUnlock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("security_lock_unlock_button"),
                shape = RoundedCornerShape(14.dp)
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

            OutlinedButton(
                onClick = { showLogoutConfirm = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("security_lock_logout_button"),
                shape = RoundedCornerShape(14.dp)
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
