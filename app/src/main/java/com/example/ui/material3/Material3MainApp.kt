package com.example.ui.material3

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.material3.components.M3SecurityLockOverlay
import com.example.ui.material3.screens.*
import com.example.ui.screens.AppUpdateAvailableDialog
import com.example.ui.screens.GuestHelpAboutScreen
import com.example.ui.screens.SettingsNetworkDiagnosticDialog
import com.example.ui.viewmodel.AcademicsSubTab
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.BiometricAction
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.ScheduleSubTab
import com.example.util.BiometricAuthManager
import com.example.util.CredentialPasswordHelper
import com.example.util.GooglePasswordFetchResult
import kotlinx.coroutines.launch

/**
 * Standalone Google Material 3 application shell.
 * Built entirely on native androidx.compose.material3 Scaffold, NavigationBar,
 * and NavigationRail — with zero dependencies on Miuix or Liquid Glass.
 */
@Composable
fun Material3MainApp(mainViewModel: MainViewModel) {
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
                BiometricAction.VERIFY_7DAY_LOCK -> "為保護您的成績隱私，請校驗指紋或手機密碼"
            }
            BiometricAuthManager.authenticate(
                activity = activity,
                title = title,
                subtitle = subtitle,
                onSuccess = { mainViewModel.onBiometricAuthSuccess(req.action) },
                onError = { _, _ -> mainViewModel.onBiometricAuthDismissed(req.action) },
                onFailed = {}
            )
        }
    }

    LaunchedEffect(loginState.pendingGoogleSavePrompt) {
        val cred = loginState.pendingGoogleSavePrompt ?: return@LaunchedEffect
        mainViewModel.consumePendingGoogleSave()
        if (activity != null) {
            CredentialPasswordHelper.savePasswordToGoogle(activity, cred.first, cred.second)
        }
    }

    LaunchedEffect(uiState.pendingGooglePasswordUpdatePrompt) {
        val cred = uiState.pendingGooglePasswordUpdatePrompt ?: return@LaunchedEffect
        mainViewModel.consumePendingGooglePasswordUpdate()
        if (activity != null) {
            CredentialPasswordHelper.savePasswordToGoogle(activity, cred.first, cred.second)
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
            M3DisclaimerConsentScreen(
                onAgreeAndContinue = mainViewModel::acceptDisclaimer,
                onOpenGuestHelpAbout = { showGuestHelpAbout = true }
            )
        }
        !uiState.isLoggedIn -> {
            M3LoginScreen(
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
                                is GooglePasswordFetchResult.Success -> mainViewModel.onGoogleCredentialFetched(res.studentId, res.password)
                                is GooglePasswordFetchResult.NoCredentials -> mainViewModel.onGoogleCredentialFeedback(
                                    "Google 密碼庫尚無本 App 憑證；可點擊「學號」或「密碼」輸入框，從系統自動填入選取。"
                                )
                                is GooglePasswordFetchResult.Cancelled -> mainViewModel.onGoogleCredentialFeedback(null)
                                is GooglePasswordFetchResult.Error -> mainViewModel.onGoogleCredentialFeedback(res.message)
                            }
                        }
                    }
                },
                onDismissCredentialMessage = mainViewModel::dismissCredentialHelperMessage,
                onOpenGuestHelpAbout = { showGuestHelpAbout = true }
            )
        }
        !uiState.hasCompletedInitialOnboarding -> {
            M3InitialOnboardingScreen(
                uiState = uiState,
                onComplete = { useWeighted, deptCode, themeMode, cacheDays, bioDays, scoreNotif, freqHours, uiTheme ->
                    mainViewModel.completeInitialOnboarding(
                        useWeighted = useWeighted,
                        deptCode = deptCode,
                        themeMode = themeMode,
                        cacheDurationDays = cacheDays,
                        biometricVerifyIntervalDays = bioDays,
                        scoreNotificationEnabled = scoreNotif,
                        scanFrequencyHours = freqHours,
                        uiTheme = uiTheme
                    )
                }
            )
        }
        else -> {
            BackHandler(enabled = uiState.activeTab != AppTab.TODAY) {
                mainViewModel.selectTab(AppTab.TODAY)
            }

            val tabs = remember {
                listOf(
                    Triple(AppTab.TODAY, "今日", Icons.Default.Today to Icons.Outlined.Today),
                    Triple(AppTab.SCHEDULE, "課表", Icons.Default.CalendarMonth to Icons.Outlined.CalendarMonth),
                    Triple(AppTab.ACADEMICS, "成績", Icons.Default.School to Icons.Outlined.School),
                    Triple(AppTab.SETTINGS, "設定", Icons.Default.Settings to Icons.Outlined.Settings)
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                modifier = Modifier.testTag("main_bottom_nav")
                            ) {
                                tabs.forEach { (tab, label, icons) ->
                                    val selected = uiState.activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { mainViewModel.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                modifier = Modifier.testTag("main_nav_rail")
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                tabs.forEach { (tab, label, icons) ->
                                    val selected = uiState.activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { mainViewModel.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) icons.first else icons.second,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            when (uiState.activeTab) {
                                AppTab.TODAY -> M3TodayScreen(
                                    uiState = uiState,
                                    onOpenTimetable = { mainViewModel.selectScheduleSubTab(ScheduleSubTab.TIMETABLE) },
                                    onOpenCalendar = { mainViewModel.selectScheduleSubTab(ScheduleSubTab.CALENDAR) },
                                    onOpenExams = { mainViewModel.selectAcademicsSubTab(AcademicsSubTab.EXAMS) },
                                    onSyncTimetable = { mainViewModel.syncTimetableFromSchool() },
                                    onSetTodoFilter = mainViewModel::setTodoFilter,
                                    onUpsertTodo = mainViewModel::addOrUpdateTodo,
                                    onToggleTodoCompleted = mainViewModel::toggleTodoCompleted,
                                    onDeleteTodo = mainViewModel::deleteTodo
                                )
                                AppTab.SCHEDULE -> M3ScheduleHubScreen(
                                    uiState = uiState,
                                    onSelectSubTab = mainViewModel::selectScheduleSubTab,
                                    onSyncTimetable = { mainViewModel.syncTimetableFromSchool() },
                                    onSyncTimetableWithDate = { mainViewModel.syncTimetableFromSchool(it) },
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
                                AppTab.ACADEMICS -> M3AcademicsHubScreen(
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
                                AppTab.SETTINGS -> M3SettingsScreen(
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
                }

                LaunchedEffect(uiState.syncStatusMessage) {
                    uiState.syncStatusMessage?.let { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        mainViewModel.dismissSyncStatusMessage()
                    }
                }
                LaunchedEffect(uiState.notificationFeedbackMessage) {
                    uiState.notificationFeedbackMessage?.let { msg ->
                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        mainViewModel.dismissNotificationFeedbackMessage()
                    }
                }

                if (uiState.isBiometricLockActive) {
                    M3SecurityLockOverlay(
                        schoolName = uiState.selectedSchool.fullName,
                        studentId = uiState.savedStudentId,
                        onUnlock = mainViewModel::request7DayBiometricUnlock,
                        onLogout = mainViewModel::logout
                    )
                }
            }
        }
    }

    if (uiState.appUpdate.showUpdateDialog && uiState.appUpdate.availableRelease != null && !uiState.isBiometricLockActive) {
        AppUpdateAvailableDialog(
            updateState = uiState.appUpdate,
            onDismiss = mainViewModel::dismissUpdateDialog,
            onSkipVersion = mainViewModel::skipAvailableUpdateVersion,
            onStartDownload = { onReady -> mainViewModel.startApkDownload(onReady) },
            onCancelDownload = mainViewModel::cancelApkDownload
        )
    }
}
