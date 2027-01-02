package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.ScoreRepository
import com.example.util.BiometricAuthManager
import com.example.util.BlockedBackgroundTrafficException
import com.example.util.CaptchaRecognizer
import com.example.util.NetworkTrafficGuard
import com.example.util.TaiwanHolidayProvider
import com.example.util.TrafficOrigin
import com.example.widget.CampusWidgetUpdater
import com.example.worker.CalendarReminderWorker
import com.example.worker.MorningCourseWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class AppTab {
    TODAY, SCHEDULE, ACADEMICS, SETTINGS
}

enum class ScheduleSubTab {
    TIMETABLE, CALENDAR
}

enum class AcademicsSubTab {
    EXAMS, SEMESTER, CONDUCT
}

enum class ConductSubTab {
    REWARDS, ABSENCES
}

enum class BiometricAction {
    AUTO_LOGIN,
    UNLOCK_PASSWORD,
    VERIFY_7DAY_LOCK
}

data class BiometricPromptRequest(
    val eventId: Long = System.currentTimeMillis(),
    val action: BiometricAction,
    val schoolName: String
)

data class LoginUiState(
    val studentId: String = "",
    val password: String = "",
    val validateCode: String = "",
    val selectedSchool: SupportedSchool = SupportedSchool.TCFSH,
    val isBiometricAvailable: Boolean = false,
    val isSecureStorageAvailable: Boolean = true,
    val biometricPromptRequest: BiometricPromptRequest? = null,
    val captchaBitmap: Bitmap? = null,
    val formToken: String = "",
    val isLoadingCaptcha: Boolean = false,
    val isRecognizingCaptcha: Boolean = false,
    val autoRecognizedCode: String? = null,
    val isLoggingIn: Boolean = false,
    val isOcrModelDownloading: Boolean = false,
    val errorMessage: String? = null,
    val isFetchingGoogleCredential: Boolean = false,
    val credentialHelperMessage: String? = null,
    val pendingGoogleSavePrompt: Pair<String, String>? = null
)

data class MainUiState(
    val isLoggedIn: Boolean = false,
    val isBiometricLockActive: Boolean = false,
    val isAutoSyncingExpiredData: Boolean = false,
    val isManualSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val currentStudent: StudentInfo? = null,
    val selectedSchool: SupportedSchool = SupportedSchool.TCFSH,
    val activeTab: AppTab = AppTab.TODAY,
    val scheduleSubTab: ScheduleSubTab = ScheduleSubTab.TIMETABLE,
    val academicsSubTab: AcademicsSubTab = AcademicsSubTab.EXAMS,

    // Exam Scores Tab
    val semesters: List<SemesterInfo> = emptyList(),
    val selectedSemester: SemesterInfo? = null,
    val exams: List<ExamItem> = emptyList(),
    val selectedExam: ExamItem? = null,
    val examData: FullExamData? = null,
    val isLoadingExams: Boolean = false,
    val examErrorMessage: String? = null,

    // Semester Tab
    val semesterSubjectScores: List<SubjectTermScore> = emptyList(),
    val semesterRanking: TermRanking? = null,
    val graduationCredits: List<GraduationCreditItem> = emptyList(),
    val isLoadingSemester: Boolean = false,
    val semesterErrorMessage: String? = null,

    // Analytics Trends
    val regularExamTrendData: List<SubjectTrendData> = emptyList(),
    val dailyExamTrendData: List<SubjectTrendData> = emptyList(),
    val semesterTrendData: List<SubjectTrendData> = emptyList(),

    // Timetable Tab
    val timetable: WeeklyTimetable? = null,
    val isLoadingTimetable: Boolean = false,
    val timetableSyncMessage: String? = null,

    // Conduct Tab
    val rewards: List<RewardRecord> = emptyList(),
    val absences: List<AbsenceRecord> = emptyList(),
    val conductSubTab: ConductSubTab = ConductSubTab.REWARDS,
    val isLoadingConduct: Boolean = false,
    val conductErrorMessage: String? = null,

    // V4: To-Do List
    val todos: List<TodoItem> = emptyList(),
    val todoFilter: TodoFilter = TodoFilter.ALL,

    // V4 / V4.1.6: School Calendar (Multi-iCal + National Holidays)
    val icalUrl: String = "",
    val icalSubscriptions: List<ICalSubscription> = emptyList(),
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val icalLastSyncTimestamp: Long = 0L,
    val isSyncingCalendar: Boolean = false,
    // V4.1.6: Always tracks newest published exam average independent of viewed exam
    val latestPublishedExam: LatestPublishedExamSummary? = null,
    val calendarSyncMessage: String? = null,
    val calendarDisplayYear: Int = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei")).get(Calendar.YEAR),
    val calendarDisplayMonthZeroBased: Int = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei")).get(Calendar.MONTH),
    val selectedCalendarDateKey: String = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis()),
    val todayHolidayStatus: HolidayStatus = TaiwanHolidayProvider.getHolidayStatus(
        TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
    ),

    // Settings & Sync Timestamps
    val serverUrl: String = "https://tchs.mlife.org.tw",
    val schoolCode: String = "193302",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val lastDataSyncTimestamp: Long = 0L,
    val lastBiometricVerifyTimestamp: Long = 0L,
    val cacheDurationDays: Int = 7,
    val biometricVerifyIntervalDays: Int = 7,

    // Notification 1: Morning Course Reminder
    val morningCourseNotifEnabled: Boolean = false,
    val morningCourseNotifHour: Int = 7,
    val morningCourseNotifMinute: Int = 0,
    val morningSkipHolidays: Boolean = true,

    // Notification 2: School Calendar Reminder & Background Auto-Sync
    val calendarNotifEnabled: Boolean = false,
    val calendarNotifLeadMinutes: Int = 30,
    val calendarAutoSyncEnabled: Boolean = false,
    val calendarAutoSyncFrequencyHours: Int = 12,
    val notificationFeedbackMessage: String? = null,

    // Notification 3: Exam Score Background Monitor
    val isScoreNotificationEnabled: Boolean = false,
    val scanDurationDays: Int = 3,
    val scanFrequencyHours: Int = 4,
    val lastScanTimestamp: Long = 0L,
    val isTriggeringTestScan: Boolean = false,
    val hasSavedCredentials: Boolean = false,
    val savedStudentId: String = "",
    val targetMonitoredExamId: String = "",
    val targetMonitoredExamName: String = "",
    val targetMonitoredExamOrder: Int = TargetExamOrder.LATEST.orderIndex,
    val monitoringMode: ScanMonitoringMode = ScanMonitoringMode.AUTO_SEMESTER_ITEMS,
    val examScheduleConfig: ExamScheduleConfig = ExamScheduleConfig(),
    val monitoringWindowStatus: String = "",

    // Diagnostics
    val diagnosticResult: NetworkDiagnosticResult? = null,
    val isRunningDiagnostics: Boolean = false,

    // V4.1.1 / V4.1.2: Unified System Logs & Strict Traffic Guard
    val systemLogs: List<SystemLogEntry> = emptyList(),
    val selectedLogCategory: SystemLogCategory = SystemLogCategory.ALL,
    val autoRefreshExpiredDataEnabled: Boolean = false,

    // V4.1.3: In-app Password Update State
    val isUpdatingPassword: Boolean = false,
    val passwordUpdateError: String? = null,
    val passwordUpdateSuccessMessage: String? = null,
    val pendingGooglePasswordUpdatePrompt: Pair<String, String>? = null,

    // V4.1.5: Private GitHub Release Update State
    val appUpdate: AppUpdateUiState = AppUpdateUiState(),

    // V4.1.7: Private GitHub README Documentation State
    val readmeDoc: ReadmeDocUiState = ReadmeDocUiState(),

    // V4.2.0-beta: Experimental Multi-Format Exam Report Export State (A0452R1)
    val examReportExport: ExamReportExportUiState = ExamReportExportUiState(),

    // V4.2.0-beta.3: Experimental Midterm Group Distribution Export State (A0457R1)
    val groupDistributionExport: GroupDistributionExportUiState = GroupDistributionExportUiState(),

    // V4.2.0-beta.4: Automatic A0457R1 Midterm Group Distribution Analysis State
    val schoolDistribution: SchoolDistributionUiState = SchoolDistributionUiState(),

    // V4.2.0-beta.5: Automatic A0452R1 Midterm Subject Rank Analysis State
    val subjectRank: SubjectRankUiState = SubjectRankUiState(),

    // V4.2.0-beta.6: Live Preliminary Exam Score Setting & GitHub Release History
    val liveScoreUseWeighted: Boolean = true,
    val releaseHistory: ReleaseHistoryUiState = ReleaseHistoryUiState(),

    // V1.1.0: First-Launch Disclaimer & Initial Onboarding
    val hasAcceptedDisclaimer: Boolean = false,
    val hasCompletedInitialOnboarding: Boolean = false,
    val hasCompletedInitialCalendarSetup: Boolean = false,
    val presetCalendars: List<com.example.util.PresetCalendarEntry> = emptyList(),
    val isLoadingPresetCalendars: Boolean = false,
    val presetCalendarError: String? = null,
    val calendarCatalogUpdateRequired: Boolean = false,
    val remoteCalendarCatalogVersion: Int = com.example.util.PresetCalendarManager.SUPPORTED_SCHEMA_VERSION
)

data class ExamReportExportUiState(
    val selectedSemester: SemesterInfo? = null,
    val availableExams: List<ExamItem> = emptyList(),
    val selectedExam: ExamItem? = null,
    val isLoadingExams: Boolean = false,
    val selectedFormat: com.example.util.ExamReportFormat = com.example.util.ExamReportFormat.PDF,
    val customFormatText: String = "",
    val options: com.example.util.ExamReportRequestOptions = com.example.util.ExamReportRequestOptions(),
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastResult: com.example.util.ExamReportExportResult? = null
) {
    val effectiveFormatCode: String
        get() = if (selectedFormat == com.example.util.ExamReportFormat.CUSTOM) {
            customFormatText.trim()
        } else {
            selectedFormat.code
        }
}

data class GroupDistributionExportUiState(
    val selectedSemester: SemesterInfo? = null,
    val availableExams: List<ExamItem> = emptyList(),
    val selectedExam: ExamItem? = null,
    val isLoadingExams: Boolean = false,
    val selectedDeptCode: String = "0",
    val useCustomDept: Boolean = false,
    val customDeptText: String = "",
    // null = 預設不傳 format（完全比照 A0457R1 原始 HTML 表單）
    val optionalFormat: com.example.util.ExamReportFormat? = null,
    val customFormatText: String = "",
    val isExporting: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastResult: com.example.util.ExamReportExportResult? = null
) {
    val effectiveDeptCode: String
        get() = if (useCustomDept) customDeptText.trim() else selectedDeptCode

    val effectiveOptionalFormatCode: String?
        get() = when (optionalFormat) {
            null -> null
            com.example.util.ExamReportFormat.CUSTOM -> customFormatText.trim().ifEmpty { null }
            else -> optionalFormat.code
        }
}

data class SchoolDistributionUiState(
    val isEnabled: Boolean = true,
    val syncMode: SchoolDistributionSyncMode = SchoolDistributionSyncMode.MANUAL_ONLY,
    val defaultDeptCode: String = "0",
    val currentExamSnapshot: ExamSchoolDistributionSnapshot? = null,
    val isAnalyzing: Boolean = false,
    val analyzingExamLabel: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val cachedSnapshotCount: Int = 0,
    val cachedSnapshots: List<ExamSchoolDistributionSnapshot> = emptyList()
) {
    val defaultDeptLabel: String
        get() = ExamSchoolDistributionSnapshot.resolveDeptLabel(defaultDeptCode)
}

data class SubjectRankUiState(
    val isEnabled: Boolean = true,
    val syncMode: SchoolDistributionSyncMode = SchoolDistributionSyncMode.MANUAL_ONLY,
    val requestOptions: com.example.util.ExamReportRequestOptions = SubjectRankDefaults.defaultRequestOptions(),
    val currentExamSnapshot: ExamSubjectRankSnapshot? = null,
    val isAnalyzing: Boolean = false,
    val analyzingExamLabel: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val cachedSnapshotCount: Int = 0,
    val cachedSnapshots: List<ExamSubjectRankSnapshot> = emptyList()
) {
    val statRankLabel: String
        get() = SubjectRankDefaults.resolveStatRankLabel(requestOptions.stat)
}

enum class ReadmeDocSource {
    REMOTE_SYNCED,
    CACHED,
    BUNDLED_DEFAULT
}

data class ReadmeDocUiState(
    val content: String = "",
    val source: ReadmeDocSource = ReadmeDocSource.BUNDLED_DEFAULT,
    val lastSyncTimestamp: Long = 0L,
    val lastCheckTimestamp: Long = 0L,
    val isLoading: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class AppUpdateUiState(
    val checkIntervalDays: Int = com.example.util.AppUpdateManager.DEFAULT_CHECK_INTERVAL_DAYS,
    val includePrereleaseUpdates: Boolean = false,
    val lastCheckedTimestamp: Long = 0L,
    val isCheckingUpdate: Boolean = false,
    val checkStatusMessage: String? = null,
    val checkErrorMessage: String? = null,
    val availableRelease: com.example.util.GitHubReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val isDownloadingApk: Boolean = false,
    val downloadBytesRead: Long = 0L,
    val downloadTotalBytes: Long = 0L,
    val downloadErrorMessage: String? = null,
    val downloadedApkPath: String? = null
) {
    val downloadProgress: Float?
        get() = if (downloadTotalBytes > 0L) {
            (downloadBytesRead.toFloat() / downloadTotalBytes.toFloat()).coerceIn(0f, 1f)
        } else null
}

enum class ReleaseHistoryFilter(val label: String) {
    ALL("全部版本"),
    STABLE("正式版"),
    PRERELEASE("測試版")
}

data class ReleaseHistoryUiState(
    val releases: List<com.example.util.GitHubReleaseInfo> = emptyList(),
    val isLoading: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val filter: ReleaseHistoryFilter = ReleaseHistoryFilter.ALL,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    // Historical APK download state
    val activeApkDownloadTag: String? = null,
    val isDownloadingApk: Boolean = false,
    val apkBytesRead: Long = 0L,
    val apkTotalBytes: Long = 0L,
    val downloadedApkTag: String? = null,
    val downloadedApkPath: String? = null,
    val apkErrorMessage: String? = null,
    // Source code archive download state
    val activeSourceDownloadTag: String? = null,
    val activeSourceFormat: com.example.util.SourceArchiveFormat = com.example.util.SourceArchiveFormat.ZIP,
    val isDownloadingSource: Boolean = false,
    val sourceBytesRead: Long = 0L,
    val sourceTotalBytes: Long = 0L,
    val downloadedSourceTag: String? = null,
    val downloadedSourcePath: String? = null,
    val downloadedSourceFileName: String? = null,
    val downloadedSourceFormat: com.example.util.SourceArchiveFormat = com.example.util.SourceArchiveFormat.ZIP,
    val sourceErrorMessage: String? = null
) {
    val apkDownloadProgress: Float?
        get() = if (apkTotalBytes > 0L) {
            (apkBytesRead.toFloat() / apkTotalBytes.toFloat()).coerceIn(0f, 1f)
        } else null

    val sourceDownloadProgress: Float?
        get() = if (sourceTotalBytes > 0L) {
            (sourceBytesRead.toFloat() / sourceTotalBytes.toFloat()).coerceIn(0f, 1f)
        } else null

    val filteredReleases: List<com.example.util.GitHubReleaseInfo>
        get() = when (filter) {
            ReleaseHistoryFilter.ALL -> releases
            ReleaseHistoryFilter.STABLE -> releases.filter { !it.isPrerelease }
            ReleaseHistoryFilter.PRERELEASE -> releases.filter { it.isPrerelease }
        }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val repository = ScoreRepository(application)

    private val _loginState = MutableStateFlow(
        LoginUiState(
            studentId = repository.savedStudentId,
            password = "",
            selectedSchool = repository.currentSchool,
            isBiometricAvailable = BiometricAuthManager.isBiometricOrDeviceCredentialAvailable(application),
            isSecureStorageAvailable = repository.isSecureStorageAvailable
        )
    )
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

    private val initialTodayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())

    private val _uiState = MutableStateFlow(
        MainUiState(
            isLoggedIn = repository.hasSavedCredentials,
            selectedSchool = repository.currentSchool,
            serverUrl = repository.baseUrl,
            schoolCode = repository.schoolCode,
            themeMode = repository.themeMode,
            lastDataSyncTimestamp = repository.lastDataSyncTimestamp,
            lastBiometricVerifyTimestamp = repository.lastBiometricVerifyTimestamp,
            cacheDurationDays = repository.cacheDurationDays,
            biometricVerifyIntervalDays = repository.biometricVerifyIntervalDays,
            morningCourseNotifEnabled = repository.morningCourseNotifEnabled,
            morningCourseNotifHour = repository.morningCourseNotifHour,
            morningCourseNotifMinute = repository.morningCourseNotifMinute,
            morningSkipHolidays = repository.morningSkipHolidays,
            calendarNotifEnabled = repository.calendarNotifEnabled,
            calendarNotifLeadMinutes = repository.calendarNotifLeadMinutes,
            calendarAutoSyncEnabled = repository.calendarAutoSyncEnabled,
            calendarAutoSyncFrequencyHours = repository.calendarAutoSyncFrequencyHours,
            appUpdate = AppUpdateUiState(
                checkIntervalDays = repository.updateCheckIntervalDays,
                includePrereleaseUpdates = repository.includePrereleaseUpdates,
                lastCheckedTimestamp = repository.lastUpdateCheckTimestamp
            ),
            readmeDoc = run {
                val cached = repository.updateDocsStore.cachedReadmeMarkdown
                if (cached.isNotBlank()) {
                    ReadmeDocUiState(
                        content = cached,
                        source = ReadmeDocSource.CACHED,
                        lastSyncTimestamp = repository.updateDocsStore.lastReadmeSyncTimestamp,
                        lastCheckTimestamp = repository.updateDocsStore.lastReadmeCheckTimestamp
                    )
                } else {
                    ReadmeDocUiState(
                        content = repository.loadBundledDefaultReadme(),
                        source = ReadmeDocSource.BUNDLED_DEFAULT,
                        lastSyncTimestamp = 0L,
                        lastCheckTimestamp = repository.updateDocsStore.lastReadmeCheckTimestamp
                    )
                }
            },
            isScoreNotificationEnabled = repository.isScoreNotificationEnabled,
            scanDurationDays = repository.scanDurationDays,
            scanFrequencyHours = repository.scanFrequencyHours,
            lastScanTimestamp = repository.lastScanTimestamp,
            hasSavedCredentials = repository.hasSavedCredentials,
            savedStudentId = repository.savedStudentId,
            targetMonitoredExamId = repository.targetMonitoredExamId,
            targetMonitoredExamName = repository.targetMonitoredExamName,
            targetMonitoredExamOrder = repository.targetMonitoredExamOrder,
            monitoringMode = repository.scanMonitoringMode,
            examScheduleConfig = repository.getExamScheduleConfig(),
            monitoringWindowStatus = repository.isCurrentlyInExamMonitoringWindow().second,
            icalUrl = repository.icalSubscriptionUrl,
            icalSubscriptions = repository.getICalSubscriptions(),
            icalLastSyncTimestamp = repository.icalLastSyncTimestamp,
            selectedCalendarDateKey = initialTodayKey,
            systemLogs = repository.getSystemLogs(),
            autoRefreshExpiredDataEnabled = repository.autoRefreshExpiredDataEnabled,
            liveScoreUseWeighted = repository.liveScoreUseWeighted,
            schoolDistribution = run {
                val snapshots = repository.listSchoolDistributionSnapshots()
                SchoolDistributionUiState(
                    isEnabled = repository.schoolDistributionEnabled,
                    syncMode = repository.schoolDistributionSyncMode,
                    defaultDeptCode = repository.schoolDistributionDefaultDeptCode,
                    cachedSnapshotCount = snapshots.size,
                    cachedSnapshots = snapshots
                )
            },
            subjectRank = run {
                val snapshots = repository.listSubjectRankSnapshots()
                SubjectRankUiState(
                    isEnabled = repository.subjectRankEnabled,
                    syncMode = repository.subjectRankSyncMode,
                    requestOptions = repository.subjectRankRequestOptions,
                    cachedSnapshotCount = snapshots.size,
                    cachedSnapshots = snapshots
                )
            },
            hasAcceptedDisclaimer = repository.hasAcceptedDisclaimer,
            hasCompletedInitialOnboarding = repository.hasCompletedInitialOnboarding,
            hasCompletedInitialCalendarSetup = repository.hasCompletedInitialCalendarSetup,
            calendarCatalogUpdateRequired = repository.isCalendarCatalogUpdateRequired,
            remoteCalendarCatalogVersion = repository.remoteCalendarCatalogVersion
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var lastFetchedGoogleCredential: Pair<String, String>? = null

    init {
        repository.enforceBackgroundTrafficPolicy(getApplication())
        restoreLocalPersonalDataAsync()
        if (repository.hasSavedCredentials) {
            initExistingSessionWithCache()
        } else {
            loadCaptcha()
        }
    }

    fun refreshLocalPersonalData() {
        restoreLocalPersonalDataAsync()
    }

    fun handleWidgetLaunchExtras(
        tabName: String?,
        scheduleSubTabName: String?,
        academicsSubTabName: String?
    ) {
        if (tabName.isNullOrBlank()) return
        val tab = runCatching { AppTab.valueOf(tabName) }.getOrNull() ?: return
        when (tab) {
            AppTab.SCHEDULE -> {
                val sub = scheduleSubTabName?.let {
                    runCatching { ScheduleSubTab.valueOf(it) }.getOrNull()
                } ?: ScheduleSubTab.TIMETABLE
                selectScheduleSubTab(sub)
            }
            AppTab.ACADEMICS -> {
                val sub = academicsSubTabName?.let {
                    runCatching { AcademicsSubTab.valueOf(it) }.getOrNull()
                } ?: AcademicsSubTab.EXAMS
                selectAcademicsSubTab(sub)
            }
            else -> selectTab(tab)
        }
    }

    private fun restoreLocalPersonalDataAsync() {
        viewModelScope.launch(Dispatchers.Default) {
            val todos = repository.getTodoItems()
            val events = repository.getCachedCalendarEvents()
            val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
            val holidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, events, includeWeekendAsRest = true)
            _uiState.update {
                it.copy(
                    todos = todos,
                    calendarEvents = events,
                    todayHolidayStatus = holidayStatus
                )
            }
        }
    }

    /**
     * Initializes app state from local cache with ZERO network traffic to avoid abnormal traffic.
     * Heavy JSON parsing runs off the main thread on Dispatchers.Default.
     */
    private fun initExistingSessionWithCache() {
        val cachedStudent = repository.getCachedStudentInfo()
        val sId = repository.savedStudentId
        val student = cachedStudent ?: StudentInfo(
            studentId = sId,
            childId = sId,
            schoolCode = repository.schoolCode,
            schoolName = repository.currentSchool.fullName
        )
        val lockRequired = repository.isBiometricLockRequired()

        _uiState.update {
            it.copy(
                isLoggedIn = true,
                isBiometricLockActive = lockRequired,
                currentStudent = student,
                lastDataSyncTimestamp = repository.lastDataSyncTimestamp,
                lastBiometricVerifyTimestamp = repository.lastBiometricVerifyTimestamp
            )
        }

        restoreCachedDataAsync()

        if (!lockRequired && repository.isDataExpired()) {
            handleExpiredCacheOnForegroundEntry()
        }
    }

    private fun handleExpiredCacheOnForegroundEntry() {
        if (repository.autoRefreshExpiredDataEnabled) {
            triggerBackgroundDataRefresh()
        } else {
            val now = System.currentTimeMillis()
            if (now - repository.lastStartupGuardLogTimestamp >= 12 * 3_600_000L) {
                repository.lastStartupGuardLogTimestamp = now
                appendSystemLog(
                    category = SystemLogCategory.TRAFFIC_GUARD,
                    severity = SystemLogSeverity.BLOCKED,
                    title = "啟動時已攔截過期快取自動連線",
                    detail = "已啟用嚴格流量防護（未開啟「快取過期時自動更新」），App 啟動僅載入本機快取，未產生任何背景流量。"
                )
            }
        }
    }

    private fun restoreCachedDataAsync() {
        viewModelScope.launch(Dispatchers.Default) {
            val (cachedSemesters, savedSelectedSemeId) = repository.getCachedSemesters()
            val initialSemester = if (savedSelectedSemeId != null) {
                cachedSemesters.find { it.stdSemeId == savedSelectedSemeId } ?: cachedSemesters.firstOrNull()
            } else {
                cachedSemesters.firstOrNull()
            }

            var examsForSelectedSeme: List<ExamItem> = emptyList()
            var selectedExamItem: ExamItem? = null
            var cachedExamData: FullExamData? = null
            var semesterScores: List<SubjectTermScore> = emptyList()
            var semesterRank: TermRanking? = null
            var graduationCreds: List<GraduationCreditItem> = emptyList()

            if (initialSemester != null) {
                val (exams, savedExamId) = repository.getCachedExamsForSemester(initialSemester.stdSemeId)
                examsForSelectedSeme = exams
                selectedExamItem = if (savedExamId != null) {
                    exams.find { it.itemId == savedExamId } ?: exams.firstOrNull()
                } else {
                    exams.firstOrNull()
                }

                if (selectedExamItem != null) {
                    cachedExamData = repository.getCachedExamDetails(initialSemester.stdSemeId, selectedExamItem.itemId)
                        ?: FullExamData(exam = selectedExamItem, stats = ExamStats(), subjects = emptyList())
                }

                val semData = repository.getCachedSemesterData(initialSemester.stdSemeId)
                if (semData != null) {
                    semesterScores = semData.first
                    semesterRank = semData.second
                    graduationCreds = semData.third
                }
            }

            val rewards = repository.getCachedRewards()
            val absences = repository.getCachedAbsences()
            val cachedTimetable = repository.getWeeklyTimetable()
            val (regularExamTrends, dailyExamTrends) = repository.getAllCachedExamTrendDataSplit()
            val semTrends = repository.getAllCachedSemesterTrendData()
            val latestPublished = repository.getLatestPublishedExamSummary()
            val cachedDistSnapshot = if (initialSemester != null && selectedExamItem != null) {
                repository.getSchoolDistributionSnapshot(initialSemester.stdSemeId, selectedExamItem.itemId)
            } else null
            val allDistSnapshots = repository.listSchoolDistributionSnapshots()
            val cachedRankSnapshot = if (initialSemester != null && selectedExamItem != null) {
                repository.getSubjectRankSnapshot(initialSemester.stdSemeId, selectedExamItem.itemId)
            } else null
            val allRankSnapshots = repository.listSubjectRankSnapshots()

            _uiState.update {
                it.copy(
                    semesters = cachedSemesters,
                    selectedSemester = initialSemester,
                    exams = examsForSelectedSeme,
                    selectedExam = selectedExamItem,
                    examData = cachedExamData,
                    latestPublishedExam = latestPublished,
                    semesterSubjectScores = if (semesterScores.isNotEmpty()) semesterScores else it.semesterSubjectScores,
                    semesterRanking = semesterRank ?: it.semesterRanking,
                    graduationCredits = if (graduationCreds.isNotEmpty()) graduationCreds else it.graduationCredits,
                    rewards = if (rewards.isNotEmpty()) rewards else it.rewards,
                    absences = if (absences.isNotEmpty()) absences else it.absences,
                    timetable = cachedTimetable ?: it.timetable,
                    regularExamTrendData = regularExamTrends,
                    dailyExamTrendData = dailyExamTrends,
                    semesterTrendData = semTrends,
                    schoolDistribution = it.schoolDistribution.copy(
                        currentExamSnapshot = cachedDistSnapshot,
                        cachedSnapshotCount = allDistSnapshots.size,
                        cachedSnapshots = allDistSnapshots
                    ),
                    subjectRank = it.subjectRank.copy(
                        currentExamSnapshot = cachedRankSnapshot,
                        cachedSnapshotCount = allRankSnapshots.size,
                        cachedSnapshots = allRankSnapshots
                    )
                )
            }
        }
    }

    fun selectSchool(school: SupportedSchool) {
        if (_loginState.value.selectedSchool == school) return
        repository.currentSchool = school
        _loginState.update {
            it.copy(
                selectedSchool = school,
                errorMessage = null,
                validateCode = "",
                autoRecognizedCode = null
            )
        }
        _uiState.update {
            it.copy(
                selectedSchool = school,
                serverUrl = school.baseUrl,
                schoolCode = school.code
            )
        }
        loadCaptcha()
    }

    fun onStudentIdChange(value: String) {
        _loginState.update { it.copy(studentId = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _loginState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onValidateCodeChange(value: String) {
        val formatted = value.uppercase().take(4)
        _loginState.update { it.copy(validateCode = formatted) }
    }

    fun onStartGoogleCredentialFetch() {
        _loginState.update {
            it.copy(
                isFetchingGoogleCredential = true,
                credentialHelperMessage = null
            )
        }
    }

    fun onGoogleCredentialFetched(studentId: String, password: String) {
        val cleanId = studentId.trim()
        lastFetchedGoogleCredential = Pair(cleanId, password)
        _loginState.update {
            it.copy(
                studentId = cleanId,
                password = password,
                isFetchingGoogleCredential = false,
                errorMessage = null,
                credentialHelperMessage = "已從 Google 密碼庫帶入帳密，請輸入或確認驗證碼後登入"
            )
        }
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.INFO,
            title = "已從 Google 密碼庫帶入登入憑證",
            detail = "帳號：$cleanId（僅透過使用者主動點擊觸發讀取）"
        )
    }

    fun onGoogleCredentialFeedback(message: String?) {
        _loginState.update {
            it.copy(
                isFetchingGoogleCredential = false,
                credentialHelperMessage = message
            )
        }
    }

    fun dismissCredentialHelperMessage() {
        _loginState.update { it.copy(credentialHelperMessage = null) }
    }

    fun consumePendingGoogleSave() {
        _loginState.update { it.copy(pendingGoogleSavePrompt = null) }
    }

    fun loadCaptcha() {
        viewModelScope.launch {
            _loginState.update { it.copy(isLoadingCaptcha = true) }
            val (token, picPair) = try {
                NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                    val t = repository.getFormToken()
                    val pic = try {
                        repository.getValidatePic()
                    } catch (_: Exception) {
                        Pair(ValidateCodeInfo(""), null)
                    }
                    Pair(t, pic)
                }
            } catch (_: Exception) {
                Pair("", Pair(ValidateCodeInfo(""), null))
            }
            val bitmap = picPair.second
            _loginState.update {
                it.copy(
                    isLoadingCaptcha = false,
                    formToken = token,
                    captchaBitmap = bitmap,
                    validateCode = "",
                    autoRecognizedCode = null
                )
            }
            if (bitmap != null) {
                autoRecognizeCaptcha(bitmap)
            }
        }
    }

    fun autoRecognizeCaptcha(bitmap: Bitmap? = null) {
        val target = bitmap ?: _loginState.value.captchaBitmap ?: return
        viewModelScope.launch {
            _loginState.update { it.copy(isRecognizingCaptcha = true) }
            val recognized = CaptchaRecognizer.recognize(target)
            val downloading = CaptchaRecognizer.isModelDownloading
            _loginState.update {
                it.copy(
                    isRecognizingCaptcha = false,
                    isOcrModelDownloading = downloading,
                    autoRecognizedCode = recognized,
                    validateCode = if (recognized != null && it.validateCode.isBlank()) recognized else it.validateCode
                )
            }
        }
    }

    fun login() {
        val state = _loginState.value
        if (state.studentId.isBlank()) {
            _loginState.update { it.copy(errorMessage = "請輸入學號") }
            return
        }
        if (state.password.isBlank()) {
            _loginState.update { it.copy(errorMessage = "請輸入密碼") }
            return
        }
        if (state.validateCode.length != 4) {
            _loginState.update { it.copy(errorMessage = "請輸入4位驗證碼") }
            return
        }

        viewModelScope.launch {
            _loginState.update { it.copy(isLoggingIn = true, errorMessage = null) }
            val payload = LoginPayload(
                loginId = state.studentId.trim(),
                password = state.password.trim(),
                validateCode = state.validateCode.trim(),
                formToken = state.formToken
            )
            val startMs = System.currentTimeMillis()
            val result = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.login(payload)
            }
            val elapsedMs = System.currentTimeMillis() - startMs
            when (result) {
                is LoginResult.Success -> {
                    val enteredCred = Pair(payload.loginId, payload.password)
                    val shouldOfferGoogleSave = lastFetchedGoogleCredential != enteredCred
                    lastFetchedGoogleCredential = null
                    _loginState.update {
                        it.copy(
                            isLoggingIn = false,
                            errorMessage = null,
                            credentialHelperMessage = null,
                            pendingGoogleSavePrompt = if (shouldOfferGoogleSave) enteredCred else null
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isLoggedIn = true,
                            isBiometricLockActive = false,
                            activeTab = AppTab.TODAY,
                            currentStudent = repository.currentStudent,
                            hasSavedCredentials = true,
                            savedStudentId = repository.savedStudentId,
                            lastDataSyncTimestamp = repository.lastDataSyncTimestamp,
                            lastBiometricVerifyTimestamp = repository.lastBiometricVerifyTimestamp,
                            monitoringWindowStatus = repository.isCurrentlyInExamMonitoringWindow().second
                        )
                    }
                    appendSystemLog(
                        category = SystemLogCategory.SCHOOL_SYNC,
                        severity = SystemLogSeverity.SUCCESS,
                        title = "登入校務系統成功（學號 ${payload.loginId}）",
                        detail = "學校：${repository.currentSchool.fullName} · 主機：${repository.baseUrl}",
                        durationMs = elapsedMs
                    )
                    loadSemestersAndExams()
                    loadConductData()
                    if (_uiState.value.timetable == null) {
                        syncTimetableFromSchool()
                    }
                }
                is LoginResult.Error -> {
                    _loginState.update {
                        it.copy(
                            isLoggingIn = false,
                            errorMessage = result.message
                        )
                    }
                    appendSystemLog(
                        category = SystemLogCategory.ERROR,
                        severity = SystemLogSeverity.ERROR,
                        title = "登入校務系統失敗",
                        detail = "帳號：${payload.loginId} · ${result.message}",
                        durationMs = elapsedMs
                    )
                    loadCaptcha()
                }
            }
        }
    }

    fun request7DayBiometricUnlock() {
        _loginState.update {
            it.copy(
                biometricPromptRequest = BiometricPromptRequest(
                    action = BiometricAction.VERIFY_7DAY_LOCK,
                    schoolName = repository.currentSchool.fullName
                )
            )
        }
    }

    fun onBiometricAuthSuccess(action: BiometricAction) {
        _loginState.update { it.copy(biometricPromptRequest = null) }
        when (action) {
            BiometricAction.VERIFY_7DAY_LOCK -> {
                repository.markBiometricVerified()
                _uiState.update {
                    it.copy(
                        isBiometricLockActive = false,
                        lastBiometricVerifyTimestamp = repository.lastBiometricVerifyTimestamp
                    )
                }
                if (repository.isDataExpired()) {
                    handleExpiredCacheOnForegroundEntry()
                }
            }
            BiometricAction.AUTO_LOGIN, BiometricAction.UNLOCK_PASSWORD -> {}
        }
    }

    fun onBiometricAuthDismissed(action: BiometricAction) {
        _loginState.update { it.copy(biometricPromptRequest = null) }
    }

    fun triggerBackgroundDataRefresh() {
        if (!repository.hasSavedCredentials) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAutoSyncingExpiredData = true) }
            val startMs = System.currentTimeMillis()
            try {
                NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                    val loginRes = attemptBackgroundOcrLoginResult()
                    if (loginRes is LoginResult.Success) {
                        repository.markDataSynced()
                        _uiState.update { it.copy(lastDataSyncTimestamp = repository.lastDataSyncTimestamp) }
                        appendSystemLog(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "已依設定於啟動時自動更新過期快取",
                            detail = "已重新驗證並觸發學期成績與獎懲更新。",
                            durationMs = System.currentTimeMillis() - startMs
                        )
                        loadSemestersAndExams()
                        loadConductData()
                    }
                }
            } catch (e: Exception) {
                appendSystemLog(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.WARNING,
                    title = "啟動自動更新過期快取失敗",
                    detail = e.localizedMessage ?: "網路連線異常",
                    durationMs = System.currentTimeMillis() - startMs
                )
            } finally {
                _uiState.update { it.copy(isAutoSyncingExpiredData = false) }
            }
        }
    }

    fun logout() {
        historyApkDownloadJob?.cancel()
        historyApkDownloadJob = null
        sourceArchiveDownloadJob?.cancel()
        sourceArchiveDownloadJob = null
        repository.logout(getApplication())
        _uiState.update {
            it.copy(
                isLoggedIn = false,
                isBiometricLockActive = false,
                currentStudent = null,
                activeTab = AppTab.TODAY,
                hasSavedCredentials = false,
                savedStudentId = "",
                examData = null,
                latestPublishedExam = null,
                semesterSubjectScores = emptyList(),
                rewards = emptyList(),
                absences = emptyList(),
                timetable = null,
                examReportExport = ExamReportExportUiState(),
                groupDistributionExport = GroupDistributionExportUiState(),
                schoolDistribution = SchoolDistributionUiState(
                    isEnabled = repository.schoolDistributionEnabled,
                    syncMode = repository.schoolDistributionSyncMode,
                    defaultDeptCode = repository.schoolDistributionDefaultDeptCode
                ),
                subjectRank = SubjectRankUiState(
                    isEnabled = repository.subjectRankEnabled,
                    syncMode = repository.subjectRankSyncMode,
                    requestOptions = repository.subjectRankRequestOptions
                ),
                releaseHistory = ReleaseHistoryUiState()
            )
        }
        _loginState.update {
            it.copy(
                studentId = "",
                password = "",
                validateCode = "",
                autoRecognizedCode = null,
                errorMessage = null
            )
        }
        loadCaptcha()
    }

    fun clearCachedAcademicDataOnly() {
        repository.clearAllCache()
        repository.lastDataSyncTimestamp = 0L
        _uiState.update {
            it.copy(
                lastDataSyncTimestamp = 0L,
                semesters = emptyList(),
                selectedSemester = null,
                exams = emptyList(),
                selectedExam = null,
                examData = null,
                latestPublishedExam = null,
                semesterSubjectScores = emptyList(),
                semesterRanking = null,
                graduationCredits = emptyList(),
                regularExamTrendData = emptyList(),
                dailyExamTrendData = emptyList(),
                semesterTrendData = emptyList(),
                rewards = emptyList(),
                absences = emptyList(),
                timetable = null,
                examReportExport = ExamReportExportUiState(),
                groupDistributionExport = GroupDistributionExportUiState(),
                schoolDistribution = SchoolDistributionUiState(
                    isEnabled = repository.schoolDistributionEnabled,
                    syncMode = repository.schoolDistributionSyncMode,
                    defaultDeptCode = repository.schoolDistributionDefaultDeptCode
                ),
                subjectRank = SubjectRankUiState(
                    isEnabled = repository.subjectRankEnabled,
                    syncMode = repository.subjectRankSyncMode,
                    requestOptions = repository.subjectRankRequestOptions
                ),
                syncStatusMessage = "已清除本機成績與課表快取（登入狀態與待辦已保留）"
            )
        }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.INFO,
            title = "使用者手動清除本機快取",
            detail = "已清除成績、課表、獎懲缺曠與報表快取；已保留登入憑證、待辦清單與行事曆訂閱。"
        )
    }

    fun refreshWidgetsManual() {
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
        _uiState.update {
            it.copy(notificationFeedbackMessage = "已重新整理所有桌面小工具")
        }
    }

    fun acceptDisclaimer() {
        repository.hasAcceptedDisclaimer = true
        _uiState.update { it.copy(hasAcceptedDisclaimer = true) }
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.INFO,
            title = "使用者已閱讀並同意免責聲明"
        )
    }

    fun completeInitialOnboarding(
        useWeighted: Boolean,
        deptCode: String,
        themeMode: AppThemeMode,
        cacheDurationDays: Int,
        biometricVerifyIntervalDays: Int
    ) {
        val normalizedDept = deptCode.trim().ifEmpty { "0" }
        repository.applyInitialOnboardingConfig(
            useWeighted = useWeighted,
            deptCode = normalizedDept,
            themeMode = themeMode,
            cacheDurationDays = cacheDurationDays,
            biometricVerifyIntervalDays = biometricVerifyIntervalDays
        )
        repository.enforceBackgroundTrafficPolicy(getApplication())
        _uiState.update {
            it.copy(
                hasCompletedInitialOnboarding = true,
                liveScoreUseWeighted = useWeighted,
                schoolDistribution = it.schoolDistribution.copy(defaultDeptCode = normalizedDept),
                themeMode = themeMode,
                cacheDurationDays = cacheDurationDays,
                biometricVerifyIntervalDays = biometricVerifyIntervalDays,
                isScoreNotificationEnabled = false,
                monitoringWindowStatus = repository.isCurrentlyInExamMonitoringWindow().second
            )
        }
        val deptLabel = com.example.data.model.ExamSchoolDistributionSnapshot.resolveDeptLabel(normalizedDept)
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.SUCCESS,
            title = "已完成首次基本資料與初始設定",
            detail = "段考加權：${if (useWeighted) "是" else "否"} · 類組：$deptLabel · 主題：${themeMode.title} · 同步期限：${if (cacheDurationDays == -1) "僅手動" else "${cacheDurationDays}天"} · 背景成績檢查：預設關閉"
        )
    }

    fun loadPresetCalendars() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPresetCalendars = true, presetCalendarError = null) }
            when (val res = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                com.example.util.PresetCalendarManager.fetchCatalogFromGitHub()
            }) {
                is com.example.util.PresetCalendarFetchResult.Success -> {
                    val catalog = res.catalog
                    repository.remoteCalendarCatalogVersion = catalog.version
                    _uiState.update {
                        it.copy(
                            isLoadingPresetCalendars = false,
                            presetCalendars = catalog.calendars.filter { entry -> entry.enabled },
                            presetCalendarError = null,
                            remoteCalendarCatalogVersion = catalog.version,
                            calendarCatalogUpdateRequired = catalog.requiresAppUpdate
                        )
                    }
                }
                is com.example.util.PresetCalendarFetchResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingPresetCalendars = false,
                            presetCalendarError = res.message
                        )
                    }
                }
            }
        }
    }

    fun completeInitialCalendarSetup(selectedEntries: List<com.example.util.PresetCalendarEntry>) {
        repository.hasCompletedInitialCalendarSetup = true
        if (selectedEntries.isEmpty()) {
            _uiState.update {
                it.copy(
                    hasCompletedInitialCalendarSetup = true,
                    syncStatusMessage = "已完成初始設定，之後可隨時至「行事曆」訂閱"
                )
            }
            return
        }
        val updatedSubs = repository.subscribePresetCalendars(selectedEntries)
        _uiState.update {
            it.copy(
                hasCompletedInitialCalendarSetup = true,
                icalSubscriptions = updatedSubs,
                icalUrl = repository.icalSubscriptionUrl,
                syncStatusMessage = "已訂閱 ${selectedEntries.size} 個行事曆，正在背景同步..."
            )
        }
        syncAllICalSubscriptions()
    }

    fun skipInitialCalendarSetup() {
        repository.hasCompletedInitialCalendarSetup = true
        _uiState.update {
            it.copy(
                hasCompletedInitialCalendarSetup = true,
                syncStatusMessage = "已完成初始設定，隨時可至「行事曆」訂閱學校行事曆"
            )
        }
    }

    fun dismissCalendarCatalogUpdateWarning() {
        _uiState.update { it.copy(calendarCatalogUpdateRequired = false) }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
        when (tab) {
            AppTab.TODAY -> {
                if (_uiState.value.timetable == null) {
                    loadCachedTimetable()
                }
            }
            AppTab.SCHEDULE -> {
                if (_uiState.value.timetable == null) {
                    loadCachedTimetable()
                }
            }
            AppTab.ACADEMICS -> {
                when (_uiState.value.academicsSubTab) {
                    AcademicsSubTab.EXAMS -> {
                        if (_uiState.value.semesters.isEmpty() && repository.sessionKey != null) {
                            loadSemestersAndExams()
                        }
                    }
                    AcademicsSubTab.SEMESTER -> {
                        if (_uiState.value.semesterSubjectScores.isEmpty() && repository.sessionKey != null) {
                            loadSemesterGrades()
                        }
                    }
                    AcademicsSubTab.CONDUCT -> {
                        if (_uiState.value.rewards.isEmpty() && _uiState.value.absences.isEmpty() && repository.sessionKey != null) {
                            loadConductData()
                        }
                    }
                }
            }
            AppTab.SETTINGS -> {
                refreshCredentialAndWindowStatus()
            }
        }
    }

    fun selectScheduleSubTab(subTab: ScheduleSubTab) {
        _uiState.update { it.copy(activeTab = AppTab.SCHEDULE, scheduleSubTab = subTab) }
        if (subTab == ScheduleSubTab.TIMETABLE && _uiState.value.timetable == null) {
            loadCachedTimetable()
        }
    }

    fun selectAcademicsSubTab(subTab: AcademicsSubTab) {
        _uiState.update { it.copy(activeTab = AppTab.ACADEMICS, academicsSubTab = subTab) }
        when (subTab) {
            AcademicsSubTab.EXAMS -> {
                if (_uiState.value.semesters.isEmpty() && repository.sessionKey != null) {
                    loadSemestersAndExams()
                }
            }
            AcademicsSubTab.SEMESTER -> {
                if (_uiState.value.semesterSubjectScores.isEmpty() && repository.sessionKey != null) {
                    loadSemesterGrades()
                }
            }
            AcademicsSubTab.CONDUCT -> {
                if (_uiState.value.rewards.isEmpty() && _uiState.value.absences.isEmpty() && repository.sessionKey != null) {
                    loadConductData()
                }
            }
        }
    }

    fun selectSemester(semester: SemesterInfo) {
        val (cachedExams, savedExamId) = repository.getCachedExamsForSemester(semester.stdSemeId)
        val initialExam = if (savedExamId != null) {
            cachedExams.find { it.itemId == savedExamId } ?: cachedExams.firstOrNull()
        } else cachedExams.firstOrNull()

        val cachedExamData = if (initialExam != null) {
            repository.getCachedExamDetails(semester.stdSemeId, initialExam.itemId)
                ?: FullExamData(exam = initialExam, stats = ExamStats(), subjects = emptyList())
        } else null

        val semData = repository.getCachedSemesterData(semester.stdSemeId)
        val cachedDistSnapshot = if (initialExam != null) {
            repository.getSchoolDistributionSnapshot(semester.stdSemeId, initialExam.itemId)
        } else null
        val cachedRankSnapshot = if (initialExam != null) {
            repository.getSubjectRankSnapshot(semester.stdSemeId, initialExam.itemId)
        } else null

        _uiState.update {
            it.copy(
                selectedSemester = semester,
                exams = cachedExams,
                selectedExam = initialExam,
                examData = cachedExamData,
                semesterSubjectScores = semData?.first ?: emptyList(),
                semesterRanking = semData?.second,
                graduationCredits = semData?.third ?: emptyList(),
                schoolDistribution = it.schoolDistribution.copy(
                    currentExamSnapshot = cachedDistSnapshot,
                    statusMessage = null,
                    errorMessage = null
                ),
                subjectRank = it.subjectRank.copy(
                    currentExamSnapshot = cachedRankSnapshot,
                    statusMessage = null,
                    errorMessage = null
                )
            )
        }

        repository.saveCachedSemesters(_uiState.value.semesters, semester.stdSemeId)

        if (repository.sessionKey != null) {
            loadExamsForSelectedSemester()
            loadSemesterGrades()
        }
    }

    fun selectExam(exam: ExamItem) {
        val semester = _uiState.value.selectedSemester
        val cachedExamData = if (semester != null) {
            repository.getCachedExamDetails(semester.stdSemeId, exam.itemId)
                ?: FullExamData(exam = exam, stats = ExamStats(), subjects = emptyList())
        } else FullExamData(exam = exam, stats = ExamStats(), subjects = emptyList())
        val cachedDistSnapshot = if (semester != null) {
            repository.getSchoolDistributionSnapshot(semester.stdSemeId, exam.itemId)
        } else null
        val cachedRankSnapshot = if (semester != null) {
            repository.getSubjectRankSnapshot(semester.stdSemeId, exam.itemId)
        } else null

        _uiState.update {
            it.copy(
                selectedExam = exam,
                examData = cachedExamData,
                schoolDistribution = it.schoolDistribution.copy(
                    currentExamSnapshot = cachedDistSnapshot,
                    statusMessage = null,
                    errorMessage = null
                ),
                subjectRank = it.subjectRank.copy(
                    currentExamSnapshot = cachedRankSnapshot,
                    statusMessage = null,
                    errorMessage = null
                )
            )
        }

        if (semester != null) {
            repository.saveCachedExamsForSemester(semester.stdSemeId, _uiState.value.exams, exam.itemId)
        }

        if (repository.sessionKey != null) {
            loadExamDetails(exam)
        }

        if (semester != null &&
            repository.schoolDistributionEnabled &&
            repository.schoolDistributionSyncMode == SchoolDistributionSyncMode.ON_EXAM_SWITCH &&
            cachedDistSnapshot == null
        ) {
            analyzeSpecificExamSchoolDistribution(
                semester = semester,
                exam = exam,
                deptCode = repository.schoolDistributionDefaultDeptCode,
                triggerLabel = "切換段考自動分析"
            )
        }

        if (semester != null &&
            repository.subjectRankEnabled &&
            repository.subjectRankSyncMode == SchoolDistributionSyncMode.ON_EXAM_SWITCH &&
            cachedRankSnapshot == null
        ) {
            analyzeSpecificExamSubjectRank(
                semester = semester,
                exam = exam,
                triggerLabel = "切換段考自動分析"
            )
        }
    }

    fun setConductSubTab(subTab: ConductSubTab) {
        _uiState.update { it.copy(conductSubTab = subTab) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        repository.themeMode = mode
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setCacheDurationDays(days: Int) {
        repository.cacheDurationDays = days
        _uiState.update { it.copy(cacheDurationDays = days) }
    }

    fun setBiometricVerifyIntervalDays(days: Int) {
        repository.biometricVerifyIntervalDays = days
        _uiState.update { it.copy(biometricVerifyIntervalDays = days) }
    }

    fun dismissSyncStatusMessage() {
        _uiState.update { it.copy(syncStatusMessage = null) }
    }

    fun setAutoRefreshExpiredDataEnabled(enabled: Boolean) {
        repository.autoRefreshExpiredDataEnabled = enabled
        _uiState.update { it.copy(autoRefreshExpiredDataEnabled = enabled) }
        appendSystemLog(
            category = SystemLogCategory.TRAFFIC_GUARD,
            severity = SystemLogSeverity.INFO,
            title = if (enabled) "已允許過期快取啟動自動連線" else "已關閉過期快取啟動自動連線",
            detail = if (enabled) {
                "快取超過保存天數且進入 App 時將自動於背景補充資料。"
            } else {
                "嚴格流量防護生效中：除非主動手動同步，開啟 App 絕不發起任何背景連線。"
            }
        )
    }

    fun manualFullRemoteSync() {
        viewModelScope.launch {
            _uiState.update { it.copy(isManualSyncing = true, syncStatusMessage = null) }
            val startMs = System.currentTimeMillis()

            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                if (repository.sessionKey == null) {
                    val sId = repository.savedStudentId
                    val pwd = repository.savedPassword.ifBlank { repository.currentSessionPassword }
                    if (sId.isBlank() || pwd.isBlank()) {
                        _uiState.update {
                            it.copy(
                                isManualSyncing = false,
                                syncStatusMessage = "未儲存帳密，無法直接連線。請至設定重新登入或更新密碼。"
                            )
                        }
                        appendSystemLog(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.WARNING,
                            title = "手動完整同步中止",
                            detail = "缺少已加密儲存的學號或密碼。"
                        )
                        return@withOrigin
                    }
                    val loginRes = attemptBackgroundOcrLoginResult(studentId = sId, password = pwd)
                    if (loginRes !is LoginResult.Success) {
                        val msg = if (loginRes is LoginResult.Error) loginRes.message else "連線認證失敗"
                        _uiState.update {
                            it.copy(
                                isManualSyncing = false,
                                syncStatusMessage = "連線校務系統失敗：$msg"
                            )
                        }
                        appendSystemLog(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "手動完整同步登入失敗",
                            detail = msg,
                            durationMs = System.currentTimeMillis() - startMs
                        )
                        return@withOrigin
                    }
                }

                try {
                    val student = repository.currentStudent
                    if (student != null) {
                        repository.saveCachedStudentInfo(student)
                        _uiState.update { it.copy(currentStudent = student) }
                    }

                    val semesters = repository.getAllSemesters()
                    val desiredSemeId = _uiState.value.selectedSemester?.stdSemeId
                        ?: repository.getCachedSemesters().second
                    val selectedSeme = semesters.firstOrNull { it.stdSemeId == desiredSemeId }
                        ?: semesters.firstOrNull()
                    if (semesters.isNotEmpty()) {
                        repository.saveCachedSemesters(semesters, selectedSeme?.stdSemeId)
                        _uiState.update { it.copy(semesters = semesters, selectedSemester = selectedSeme) }
                    }

                    var syncedExamName = "無"
                    var subjectCount = 0
                    if (selectedSeme != null) {
                        val exams = repository.getExamsForSemester(selectedSeme)
                        val desiredExamId = _uiState.value.selectedExam?.itemId
                            ?: repository.getCachedExamsForSemester(selectedSeme.stdSemeId).second
                        val selectedEx = exams.firstOrNull { it.itemId == desiredExamId }
                            ?: exams.firstOrNull()
                        if (exams.isNotEmpty()) {
                            repository.saveCachedExamsForSemester(selectedSeme.stdSemeId, exams, selectedEx?.itemId)
                            _uiState.update { it.copy(exams = exams, selectedExam = selectedEx) }
                        }

                        if (selectedEx != null) {
                            syncedExamName = selectedEx.examName
                            val examDetails = repository.getExamDetails(selectedEx, selectedSeme.stdSemeId)
                            subjectCount = examDetails.subjects.size
                            if (examDetails.subjects.isNotEmpty() || _uiState.value.examData?.subjects.isNullOrEmpty()) {
                                repository.saveCachedExamDetails(selectedSeme.stdSemeId, examDetails)
                                val latestPublished = repository.getLatestPublishedExamSummary()
                                _uiState.update {
                                    it.copy(
                                        examData = examDetails,
                                        latestPublishedExam = latestPublished
                                    )
                                }
                            }
                            val existingDist = repository.getSchoolDistributionSnapshot(
                                selectedSeme.stdSemeId,
                                selectedEx.itemId
                            )
                            val existingRank = repository.getSubjectRankSnapshot(
                                selectedSeme.stdSemeId,
                                selectedEx.itemId
                            )
                            _uiState.update {
                                it.copy(
                                    schoolDistribution = it.schoolDistribution.copy(
                                        currentExamSnapshot = existingDist
                                    ),
                                    subjectRank = it.subjectRank.copy(
                                        currentExamSnapshot = existingRank
                                    )
                                )
                            }
                            if (repository.schoolDistributionEnabled &&
                                repository.schoolDistributionSyncMode == SchoolDistributionSyncMode.WITH_MANUAL_FULL_SYNC
                            ) {
                                fetchAndAnalyzeExamSchoolDistributionSuspend(
                                    semester = selectedSeme,
                                    exam = selectedEx,
                                    deptCode = repository.schoolDistributionDefaultDeptCode,
                                    triggerLabel = "跟隨手動全同步"
                                )
                            }
                            if (repository.subjectRankEnabled &&
                                repository.subjectRankSyncMode == SchoolDistributionSyncMode.WITH_MANUAL_FULL_SYNC
                            ) {
                                fetchAndAnalyzeExamSubjectRankSuspend(
                                    semester = selectedSeme,
                                    exam = selectedEx,
                                    triggerLabel = "跟隨手動全同步"
                                )
                            }
                        }

                        val scores = repository.getSemesterSubjectScores(selectedSeme.stdSemeId)
                        val rank = repository.getSemesterRanking(selectedSeme.stdSemeId)
                        val credits = repository.getGraduationCredits(selectedSeme.stdSemeId)
                        if (scores.isNotEmpty() || rank.allRank.isNotBlank() || credits.isNotEmpty()) {
                            repository.saveCachedSemesterData(selectedSeme.stdSemeId, scores, rank, credits)
                            _uiState.update {
                                it.copy(
                                    semesterSubjectScores = scores,
                                    semesterRanking = rank,
                                    graduationCredits = credits
                                )
                            }
                        }
                    }

                    val rewards = repository.getRewards()
                    val absences = repository.getAbsences()
                    if (rewards.isNotEmpty()) repository.saveCachedRewards(rewards)
                    if (absences.isNotEmpty()) repository.saveCachedAbsences(absences)
                    _uiState.update { state ->
                        state.copy(
                            rewards = if (rewards.isNotEmpty()) rewards else state.rewards,
                            absences = if (absences.isNotEmpty()) absences else state.absences
                        )
                    }

                    repository.markDataSynced()
                    val (regularTrends, dailyTrends) = withContext(Dispatchers.Default) {
                        repository.getAllCachedExamTrendDataSplit()
                    }
                    val semTrends = withContext(Dispatchers.Default) {
                        repository.getAllCachedSemesterTrendData()
                    }
                    _uiState.update {
                        it.copy(
                            regularExamTrendData = regularTrends,
                            dailyExamTrendData = dailyTrends,
                            semesterTrendData = semTrends,
                            lastDataSyncTimestamp = repository.lastDataSyncTimestamp,
                            isManualSyncing = false,
                            syncStatusMessage = "資料已成功與校務系統連線並更新快取！"
                        )
                    }
                    appendSystemLog(
                        category = SystemLogCategory.SCHOOL_SYNC,
                        severity = SystemLogSeverity.SUCCESS,
                        title = "手動連線校務系統同步完成",
                        detail = "段考：$syncedExamName ($subjectCount 科) · 獎懲 ${rewards.size} 筆 · 缺曠 ${absences.size} 筆",
                        durationMs = System.currentTimeMillis() - startMs
                    )
                    CampusWidgetUpdater.refreshAllWidgets(getApplication())
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isManualSyncing = false,
                            syncStatusMessage = "同步過程發生異常：${e.localizedMessage ?: "連線異常"}"
                        )
                    }
                    appendSystemLog(
                        category = SystemLogCategory.ERROR,
                        severity = SystemLogSeverity.ERROR,
                        title = "手動連線校務系統同步異常",
                        detail = e.localizedMessage ?: "連線異常",
                        durationMs = System.currentTimeMillis() - startMs
                    )
                }
            }
        }
    }

    fun updateServerConfig(url: String, schNo: String) {
        repository.baseUrl = url.trim()
        repository.schoolCode = schNo.trim()
        val matchingSchool = SupportedSchool.findByCode(schNo.trim())
        _uiState.update {
            it.copy(
                selectedSchool = matchingSchool,
                serverUrl = repository.baseUrl,
                schoolCode = repository.schoolCode
            )
        }
        _loginState.update {
            it.copy(selectedSchool = matchingSchool)
        }
        loadCaptcha()
    }

    private fun loadSemestersAndExams() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExams = true, examErrorMessage = null) }
            val startMs = System.currentTimeMillis()
            val semesters = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.getAllSemesters()
            }
            if (semesters.isNotEmpty()) {
                val desiredSemeId = _uiState.value.selectedSemester?.stdSemeId
                    ?: repository.getCachedSemesters().second
                val initialSemester = semesters.firstOrNull { it.stdSemeId == desiredSemeId }
                    ?: semesters.firstOrNull()
                repository.saveCachedSemesters(semesters, initialSemester?.stdSemeId)
                _uiState.update {
                    it.copy(
                        semesters = semesters,
                        selectedSemester = initialSemester,
                        isLoadingExams = false
                    )
                }
                appendSystemLog(
                    category = SystemLogCategory.SCHOOL_SYNC,
                    severity = SystemLogSeverity.INFO,
                    title = "載入學期清單（共 ${semesters.size} 學期）",
                    detail = "預設選取：${initialSemester?.displayName ?: ""}",
                    durationMs = System.currentTimeMillis() - startMs
                )
                if (initialSemester != null) {
                    loadExamsForSelectedSemester()
                    loadSemesterGrades()
                }
            } else {
                _uiState.update { it.copy(isLoadingExams = false) }
            }
        }
    }

    private fun loadExamsForSelectedSemester() {
        val semester = _uiState.value.selectedSemester ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExams = true) }
            val exams = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.getExamsForSemester(semester)
            }
            if (exams.isNotEmpty()) {
                val desiredExamId = _uiState.value.selectedExam?.itemId
                    ?: repository.getCachedExamsForSemester(semester.stdSemeId).second
                val initialExam = exams.firstOrNull { it.itemId == desiredExamId }
                    ?: exams.firstOrNull()
                repository.saveCachedExamsForSemester(semester.stdSemeId, exams, initialExam?.itemId)
                val cachedDist = if (initialExam != null) {
                    repository.getSchoolDistributionSnapshot(semester.stdSemeId, initialExam.itemId)
                } else null
                val cachedRank = if (initialExam != null) {
                    repository.getSubjectRankSnapshot(semester.stdSemeId, initialExam.itemId)
                } else null
                _uiState.update {
                    it.copy(
                        exams = exams,
                        selectedExam = initialExam,
                        isLoadingExams = false,
                        schoolDistribution = it.schoolDistribution.copy(
                            currentExamSnapshot = cachedDist
                        ),
                        subjectRank = it.subjectRank.copy(
                            currentExamSnapshot = cachedRank
                        )
                    )
                }
                if (initialExam != null) {
                    loadExamDetails(initialExam)
                    if (repository.schoolDistributionEnabled &&
                        repository.schoolDistributionSyncMode == SchoolDistributionSyncMode.ON_EXAM_SWITCH &&
                        cachedDist == null
                    ) {
                        analyzeSpecificExamSchoolDistribution(
                            semester = semester,
                            exam = initialExam,
                            deptCode = repository.schoolDistributionDefaultDeptCode,
                            triggerLabel = "切換段考自動分析"
                        )
                    }
                    if (repository.subjectRankEnabled &&
                        repository.subjectRankSyncMode == SchoolDistributionSyncMode.ON_EXAM_SWITCH &&
                        cachedRank == null
                    ) {
                        analyzeSpecificExamSubjectRank(
                            semester = semester,
                            exam = initialExam,
                            triggerLabel = "切換段考自動分析"
                        )
                    }
                }
            } else {
                _uiState.update { it.copy(isLoadingExams = false) }
            }
        }
    }

    private fun loadExamDetails(exam: ExamItem) {
        val semester = _uiState.value.selectedSemester ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingExams = true) }
            val startMs = System.currentTimeMillis()
            val details = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.getExamDetails(exam, semester.stdSemeId)
            }
            val existingCached = repository.getCachedExamDetails(semester.stdSemeId, exam.itemId)
            val finalData = if (details.subjects.isNotEmpty() || existingCached == null || existingCached.subjects.isEmpty()) {
                repository.saveCachedExamDetails(semester.stdSemeId, details)
                repository.markDataSynced()
                details
            } else {
                existingCached
            }

            val (updatedRegularTrends, updatedDailyTrends) = withContext(Dispatchers.Default) {
                repository.getAllCachedExamTrendDataSplit()
            }
            val latestPublished = withContext(Dispatchers.Default) {
                repository.getLatestPublishedExamSummary()
            }
            _uiState.update {
                it.copy(
                    examData = finalData,
                    latestPublishedExam = latestPublished,
                    regularExamTrendData = updatedRegularTrends,
                    dailyExamTrendData = updatedDailyTrends,
                    isLoadingExams = false
                )
            }
            appendSystemLog(
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = SystemLogSeverity.SUCCESS,
                title = "連線查詢段考成績：${exam.examName}",
                detail = "學期：${semester.displayName} · 科目數：${details.subjects.size}",
                durationMs = System.currentTimeMillis() - startMs
            )
            CampusWidgetUpdater.refreshAllWidgets(getApplication())
        }
    }

    fun loadSemesterGrades() {
        val semester = _uiState.value.selectedSemester ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSemester = true, semesterErrorMessage = null) }
            val startMs = System.currentTimeMillis()
            val (scores, rank, credits) = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                Triple(
                    repository.getSemesterSubjectScores(semester.stdSemeId),
                    repository.getSemesterRanking(semester.stdSemeId),
                    repository.getGraduationCredits(semester.stdSemeId)
                )
            }
            val hasFreshData = scores.isNotEmpty() || rank.allRank.isNotBlank() || credits.isNotEmpty()
            if (hasFreshData) {
                repository.saveCachedSemesterData(semester.stdSemeId, scores, rank, credits)
            }
            val updatedSemTrends = withContext(Dispatchers.Default) {
                repository.getAllCachedSemesterTrendData()
            }
            _uiState.update { state ->
                state.copy(
                    semesterSubjectScores = if (hasFreshData) scores else state.semesterSubjectScores,
                    semesterRanking = if (hasFreshData) rank else state.semesterRanking,
                    graduationCredits = if (hasFreshData) credits else state.graduationCredits,
                    semesterTrendData = updatedSemTrends,
                    isLoadingSemester = false
                )
            }
            appendSystemLog(
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = SystemLogSeverity.INFO,
                title = "連線查詢學期成績與學分：${semester.displayName}",
                detail = "科目 ${scores.size} 筆 · 學分項目 ${credits.size} 筆",
                durationMs = System.currentTimeMillis() - startMs
            )
        }
    }

    fun loadConductData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingConduct = true, conductErrorMessage = null) }
            val startMs = System.currentTimeMillis()
            val (rewards, absences) = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                Pair(repository.getRewards(), repository.getAbsences())
            }
            if (rewards.isNotEmpty()) {
                repository.saveCachedRewards(rewards)
            }
            if (absences.isNotEmpty()) {
                repository.saveCachedAbsences(absences)
            }
            _uiState.update { state ->
                state.copy(
                    rewards = if (rewards.isNotEmpty()) rewards else state.rewards,
                    absences = if (absences.isNotEmpty()) absences else state.absences,
                    isLoadingConduct = false
                )
            }
            appendSystemLog(
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = SystemLogSeverity.INFO,
                title = "連線查詢獎懲與缺曠紀錄",
                detail = "獎懲 ${rewards.size} 筆 · 缺曠 ${absences.size} 筆",
                durationMs = System.currentTimeMillis() - startMs
            )
        }
    }

    // ==================== V4: To-Do List Actions ====================

    fun setTodoFilter(filter: TodoFilter) {
        _uiState.update { it.copy(todoFilter = filter) }
    }

    fun addOrUpdateTodo(
        existingId: String? = null,
        title: String,
        note: String = "",
        category: TodoCategory,
        subject: String = "",
        dueTimestamp: Long? = null,
        priority: TodoPriority = TodoPriority.LOW
    ) {
        if (title.isBlank()) return
        val existing = existingId?.let { id -> _uiState.value.todos.find { it.id == id } }
        val item = TodoItem(
            id = existing?.id ?: UUID.randomUUID().toString(),
            title = title.trim(),
            note = note.trim(),
            category = category,
            subject = subject.trim(),
            dueTimestamp = dueTimestamp,
            priority = priority,
            isCompleted = existing?.isCompleted ?: false,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        val updated = repository.upsertTodoItem(item)
        _uiState.update { it.copy(todos = updated) }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun toggleTodoCompleted(todoId: String) {
        val updated = repository.toggleTodoCompleted(todoId)
        _uiState.update { it.copy(todos = updated) }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun deleteTodo(todoId: String) {
        val updated = repository.deleteTodoItem(todoId)
        _uiState.update { it.copy(todos = updated) }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
    }

    // ==================== V4: School Calendar (iCal + Holiday) Actions ====================

    fun syncICalCalendar(urlInput: String? = null) {
        val targetUrl = (urlInput ?: _uiState.value.icalUrl).trim()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingCalendar = true,
                    calendarSyncMessage = null,
                    icalUrl = targetUrl
                )
            }
            val startMs = System.currentTimeMillis()
            val result = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.fetchICalFromUrl(targetUrl)
            }
            val elapsedMs = System.currentTimeMillis() - startMs
            result.onSuccess { events ->
                val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
                val holidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, events, includeWeekendAsRest = true)
                repository.scheduleCalendarAutoSyncWorker(getApplication())
                _uiState.update {
                    it.copy(
                        icalUrl = repository.icalSubscriptionUrl,
                        icalSubscriptions = repository.getICalSubscriptions(),
                        calendarEvents = events,
                        icalLastSyncTimestamp = repository.icalLastSyncTimestamp,
                        isSyncingCalendar = false,
                        todayHolidayStatus = holidayStatus,
                        calendarSyncMessage = "已同步學校行事曆，共匯入 ${events.size} 筆活動日程"
                    )
                }
                appendSystemLog(
                    category = SystemLogCategory.CALENDAR_WIDGET,
                    severity = SystemLogSeverity.SUCCESS,
                    title = "手動同步學校行事曆 (.ics) 成功",
                    detail = "匯入 ${events.size} 筆活動 · 來源：$targetUrl",
                    durationMs = elapsedMs
                )
                CampusWidgetUpdater.refreshAllWidgets(getApplication())
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "請確認網址是否可存取"
                _uiState.update {
                    it.copy(
                        icalSubscriptions = repository.getICalSubscriptions(),
                        isSyncingCalendar = false,
                        calendarSyncMessage = "行事曆同步失敗：$msg"
                    )
                }
                appendSystemLog(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "同步學校行事曆 (.ics) 失敗",
                    detail = msg,
                    durationMs = elapsedMs
                )
            }
        }
    }

    // ==================== V4.1.6: Multi-iCal Subscription Actions ====================

    fun saveAndSyncICalSubscription(
        existingId: String?,
        name: String,
        url: String,
        colorHex: Long,
        isEnabled: Boolean = true
    ) {
        val cleanUrl = url.trim()
        val cleanName = name.trim().ifBlank { "未命名日曆" }
        if (cleanUrl.isBlank()) {
            _uiState.update { it.copy(calendarSyncMessage = "行事曆同步失敗：請輸入有效的 .ics 網址") }
            return
        }

        val id = existingId?.takeIf { it.isNotBlank() } ?: "sub_${System.currentTimeMillis()}"
        val updatedSubs = repository.upsertICalSubscription(
            ICalSubscription(
                id = id,
                name = cleanName,
                url = cleanUrl,
                colorHex = colorHex,
                isEnabled = isEnabled
            )
        )
        val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
        val mergedBeforeSync = repository.getCachedCalendarEvents()
        _uiState.update {
            it.copy(
                icalSubscriptions = updatedSubs,
                icalUrl = repository.icalSubscriptionUrl,
                calendarEvents = mergedBeforeSync,
                todayHolidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, mergedBeforeSync, includeWeekendAsRest = true)
            )
        }
        if (isEnabled) {
            syncSingleICalSubscription(id)
        } else {
            CampusWidgetUpdater.refreshAllWidgets(getApplication())
        }
    }

    fun syncSingleICalSubscription(subId: String) {
        val target = repository.getICalSubscriptions().firstOrNull { it.id == subId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingCalendar = true, calendarSyncMessage = null) }
            val startMs = System.currentTimeMillis()
            val result = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.syncSingleICalSubscription(subId)
            }
            val elapsedMs = System.currentTimeMillis() - startMs
            val updatedSubs = repository.getICalSubscriptions()
            result.onSuccess { mergedEvents ->
                val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
                val holidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, mergedEvents, includeWeekendAsRest = true)
                val syncedCount = updatedSubs.firstOrNull { it.id == subId }?.eventCount ?: 0
                repository.scheduleCalendarAutoSyncWorker(getApplication())
                _uiState.update {
                    it.copy(
                        icalSubscriptions = updatedSubs,
                        icalUrl = repository.icalSubscriptionUrl,
                        calendarEvents = mergedEvents,
                        icalLastSyncTimestamp = repository.icalLastSyncTimestamp,
                        isSyncingCalendar = false,
                        todayHolidayStatus = holidayStatus,
                        calendarSyncMessage = "已同步「${target.name}」（${syncedCount} 筆），目前共顯示 ${mergedEvents.size} 筆活動"
                    )
                }
                appendSystemLog(
                    category = SystemLogCategory.CALENDAR_WIDGET,
                    severity = SystemLogSeverity.SUCCESS,
                    title = "手動同步日曆「${target.name}」成功",
                    detail = "匯入 $syncedCount 筆活動（全部已啟用共 ${mergedEvents.size} 筆）",
                    durationMs = elapsedMs
                )
                CampusWidgetUpdater.refreshAllWidgets(getApplication())
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "請確認網址是否可存取"
                _uiState.update {
                    it.copy(
                        icalSubscriptions = updatedSubs,
                        isSyncingCalendar = false,
                        calendarSyncMessage = "日曆「${target.name}」同步失敗：$msg"
                    )
                }
                appendSystemLog(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "同步日曆「${target.name}」失敗",
                    detail = msg,
                    durationMs = elapsedMs
                )
            }
        }
    }

    fun syncAllICalSubscriptions() {
        val enabled = repository.getICalSubscriptions().filter { it.isEnabled }
        if (enabled.isEmpty()) {
            _uiState.update { it.copy(calendarSyncMessage = "目前沒有已啟用的 iCal 日曆訂閱") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingCalendar = true, calendarSyncMessage = null) }
            val startMs = System.currentTimeMillis()
            val summary = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.syncAllEnabledICalSubscriptions()
            }
            val elapsedMs = System.currentTimeMillis() - startMs
            val updatedSubs = repository.getICalSubscriptions()
            val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
            val holidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, summary.activeEvents, includeWeekendAsRest = true)
            repository.scheduleCalendarAutoSyncWorker(getApplication())

            val msg = when {
                summary.hasAnySuccess && !summary.hasAnyFailure ->
                    "已同步全部 ${summary.successCount} 個日曆，共 ${summary.activeEvents.size} 筆活動"
                summary.hasAnySuccess && summary.hasAnyFailure ->
                    "部分完成（${summary.successCount}/${summary.enabledCount} 成功），失敗：${summary.failedNames.joinToString("、")}"
                else ->
                    "行事曆同步失敗：${summary.failedNames.joinToString("、")}"
            }

            _uiState.update {
                it.copy(
                    icalSubscriptions = updatedSubs,
                    icalUrl = repository.icalSubscriptionUrl,
                    calendarEvents = summary.activeEvents,
                    icalLastSyncTimestamp = repository.icalLastSyncTimestamp,
                    isSyncingCalendar = false,
                    todayHolidayStatus = holidayStatus,
                    calendarSyncMessage = msg
                )
            }
            appendSystemLog(
                category = if (summary.hasAnySuccess) SystemLogCategory.CALENDAR_WIDGET else SystemLogCategory.ERROR,
                severity = when {
                    summary.hasAnySuccess && !summary.hasAnyFailure -> SystemLogSeverity.SUCCESS
                    summary.hasAnySuccess -> SystemLogSeverity.WARNING
                    else -> SystemLogSeverity.ERROR
                },
                title = "一鍵同步多項 iCal 日曆（${summary.successCount}/${summary.enabledCount}）",
                detail = msg,
                durationMs = elapsedMs
            )
            CampusWidgetUpdater.refreshAllWidgets(getApplication())
        }
    }

    fun toggleICalSubscriptionEnabled(subId: String, enabled: Boolean) {
        val updatedSubs = repository.toggleICalSubscriptionEnabled(subId, enabled)
        val merged = repository.getCachedCalendarEvents()
        val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
        _uiState.update {
            it.copy(
                icalSubscriptions = updatedSubs,
                icalUrl = repository.icalSubscriptionUrl,
                calendarEvents = merged,
                todayHolidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, merged, includeWeekendAsRest = true)
            )
        }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun deleteICalSubscription(subId: String) {
        val removedName = repository.getICalSubscriptions().firstOrNull { it.id == subId }?.name ?: "日曆"
        val updatedSubs = repository.deleteICalSubscription(subId)
        val merged = repository.getCachedCalendarEvents()
        val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
        repository.scheduleCalendarAutoSyncWorker(getApplication())
        _uiState.update {
            it.copy(
                icalSubscriptions = updatedSubs,
                icalUrl = repository.icalSubscriptionUrl,
                calendarEvents = merged,
                calendarAutoSyncEnabled = repository.calendarAutoSyncEnabled,
                todayHolidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, merged, includeWeekendAsRest = true),
                calendarSyncMessage = "已移除日曆訂閱「$removedName」"
            )
        }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun clearICalCalendar() {
        repository.clearICalSubscription()
        repository.scheduleCalendarAutoSyncWorker(getApplication())
        val todayKey = TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis())
        _uiState.update {
            it.copy(
                icalUrl = "",
                icalSubscriptions = emptyList(),
                calendarEvents = emptyList(),
                icalLastSyncTimestamp = 0L,
                calendarAutoSyncEnabled = false,
                todayHolidayStatus = TaiwanHolidayProvider.getHolidayStatus(todayKey, emptyList(), includeWeekendAsRest = true),
                calendarSyncMessage = "已清除所有行事曆訂閱資料"
            )
        }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun dismissCalendarSyncMessage() {
        _uiState.update { it.copy(calendarSyncMessage = null) }
    }

    fun selectCalendarDate(dateKey: String) {
        val cal = TaiwanHolidayProvider.parseDateKeyToCalendar(dateKey)
        _uiState.update {
            if (cal != null) {
                it.copy(
                    selectedCalendarDateKey = dateKey,
                    calendarDisplayYear = cal.get(Calendar.YEAR),
                    calendarDisplayMonthZeroBased = cal.get(Calendar.MONTH)
                )
            } else {
                it.copy(selectedCalendarDateKey = dateKey)
            }
        }
    }

    fun changeCalendarMonth(deltaMonths: Int) {
        val state = _uiState.value
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei")).apply {
            clear()
            set(state.calendarDisplayYear, state.calendarDisplayMonthZeroBased, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        _uiState.update {
            it.copy(
                calendarDisplayYear = cal.get(Calendar.YEAR),
                calendarDisplayMonthZeroBased = cal.get(Calendar.MONTH)
            )
        }
    }

    // ==================== V4: Independent Notification Actions ====================

    fun setMorningCourseNotifEnabled(enabled: Boolean) {
        repository.morningCourseNotifEnabled = enabled
        repository.scheduleMorningCourseWorker(getApplication())
        _uiState.update { it.copy(morningCourseNotifEnabled = enabled) }
        appendSystemLog(
            category = SystemLogCategory.NOTIFICATION,
            severity = SystemLogSeverity.INFO,
            title = if (enabled) "開啟晨間今日課程提醒" else "關閉晨間今日課程提醒",
            detail = String.format(
                Locale.TAIWAN,
                "設定時間：%02d:%02d · 國定與學校假日不提醒：%s（純離線排程，不使用網路）",
                repository.morningCourseNotifHour,
                repository.morningCourseNotifMinute,
                if (repository.morningSkipHolidays) "開啟" else "關閉"
            )
        )
    }

    fun setMorningCourseNotifTime(hour: Int, minute: Int) {
        repository.morningCourseNotifHour = hour
        repository.morningCourseNotifMinute = minute
        if (repository.morningCourseNotifEnabled) {
            repository.scheduleMorningCourseWorker(getApplication())
        }
        _uiState.update {
            it.copy(
                morningCourseNotifHour = repository.morningCourseNotifHour,
                morningCourseNotifMinute = repository.morningCourseNotifMinute
            )
        }
    }

    fun setMorningSkipHolidays(skip: Boolean) {
        repository.morningSkipHolidays = skip
        _uiState.update { it.copy(morningSkipHolidays = skip) }
    }

    fun previewMorningNotification() {
        val (shouldSend, titleAndBody) = MorningCourseWorker.buildTodayCourseDigest(
            timetable = _uiState.value.timetable,
            iCalEvents = _uiState.value.calendarEvents,
            skipHolidays = _uiState.value.morningSkipHolidays
        )
        if (shouldSend) {
            MorningCourseWorker.sendMorningNotification(
                context = getApplication(),
                title = titleAndBody.first,
                content = titleAndBody.second
            )
            appendSystemLog(
                category = SystemLogCategory.NOTIFICATION,
                severity = SystemLogSeverity.SUCCESS,
                title = "發送晨間今日課程測試通知",
                detail = "${titleAndBody.first} · ${titleAndBody.second}"
            )
            _uiState.update { it.copy(notificationFeedbackMessage = "已發送今日晨間課程測試通知") }
        } else {
            appendSystemLog(
                category = SystemLogCategory.NOTIFICATION,
                severity = SystemLogSeverity.INFO,
                title = "晨間課程測試通知未推播",
                detail = titleAndBody.first
            )
            _uiState.update {
                it.copy(notificationFeedbackMessage = "未發送推播：${titleAndBody.first}")
            }
        }
    }

    fun setCalendarNotifEnabled(enabled: Boolean) {
        repository.calendarNotifEnabled = enabled
        repository.scheduleCalendarReminderWorker(getApplication())
        _uiState.update { it.copy(calendarNotifEnabled = enabled) }
        appendSystemLog(
            category = SystemLogCategory.NOTIFICATION,
            severity = SystemLogSeverity.INFO,
            title = if (enabled) "開啟學校行事曆活動通知" else "關閉學校行事曆活動通知",
            detail = "提前 ${repository.calendarNotifLeadMinutes} 分鐘提醒（純離線比對本機快取，不使用網路）"
        )
    }

    fun setCalendarNotifLeadMinutes(minutes: Int) {
        repository.calendarNotifLeadMinutes = minutes
        _uiState.update { it.copy(calendarNotifLeadMinutes = repository.calendarNotifLeadMinutes) }
    }

    fun setCalendarAutoSyncEnabled(enabled: Boolean) {
        repository.calendarAutoSyncEnabled = enabled
        repository.scheduleCalendarAutoSyncWorker(getApplication())
        _uiState.update { it.copy(calendarAutoSyncEnabled = enabled) }
        appendSystemLog(
            category = if (enabled) SystemLogCategory.CALENDAR_WIDGET else SystemLogCategory.TRAFFIC_GUARD,
            severity = SystemLogSeverity.INFO,
            title = if (enabled) "開啟行事曆背景自動同步" else "關閉行事曆背景自動同步（已撤銷排程）",
            detail = if (enabled) {
                if (repository.icalSubscriptionUrl.isBlank()) {
                    "檢查頻率：每 ${repository.calendarAutoSyncFrequencyHours} 小時 · 請先設定學校 iCal (.ics) 網址後才會執行背景連線。"
                } else {
                    "檢查頻率：每 ${repository.calendarAutoSyncFrequencyHours} 小時 · 訂閱來源：${repository.icalSubscriptionUrl}"
                }
            } else {
                "已立即取消 CalendarICalAutoSyncWorker，背景將停止自動擷取 iCal。"
            }
        )
    }

    fun setCalendarAutoSyncFrequencyHours(hours: Int) {
        repository.calendarAutoSyncFrequencyHours = hours
        val normalized = repository.calendarAutoSyncFrequencyHours
        if (repository.calendarAutoSyncEnabled) {
            repository.scheduleCalendarAutoSyncWorker(getApplication())
        }
        _uiState.update { it.copy(calendarAutoSyncFrequencyHours = normalized) }
        appendSystemLog(
            category = SystemLogCategory.CALENDAR_WIDGET,
            severity = SystemLogSeverity.INFO,
            title = "調整行事曆背景自動同步頻率為每 $normalized 小時",
            detail = if (repository.calendarAutoSyncEnabled) "已立即套用至背景同步排程" else "目前尚未開啟自動同步開關，開啟後將套用此頻率"
        )
    }

    fun previewCalendarNotification() {
        val now = System.currentTimeMillis()
        val upcoming = _uiState.value.calendarEvents.firstOrNull { it.endMillis >= now }
        val title: String
        val body: String
        if (upcoming != null) {
            val fmt = SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).apply {
                timeZone = TimeZone.getTimeZone("Asia/Taipei")
            }
            title = "行事曆提醒測試：${upcoming.title}"
            body = "開始時間：${fmt.format(Date(upcoming.startMillis))}" +
                if (upcoming.location.isNotBlank()) " · 地點：${upcoming.location}" else ""
        } else {
            title = "學校行事曆通知已就緒"
            body = "訂閱學校 iCal 網址後，系統將於活動開始前 ${_uiState.value.calendarNotifLeadMinutes} 分鐘提醒您。"
        }
        CalendarReminderWorker.sendCalendarNotification(
            context = getApplication(),
            notificationId = CalendarReminderWorker.NOTIFICATION_BASE_ID + 999,
            title = title,
            content = body
        )
        appendSystemLog(
            category = SystemLogCategory.NOTIFICATION,
            severity = SystemLogSeverity.SUCCESS,
            title = "發送學校行事曆測試通知",
            detail = "$title · $body"
        )
        _uiState.update { it.copy(notificationFeedbackMessage = "已發送行事曆測試通知") }
    }

    fun dismissNotificationFeedbackMessage() {
        _uiState.update { it.copy(notificationFeedbackMessage = null) }
    }

    // ==================== Existing Exam Score Monitor Actions ====================

    fun setScoreNotificationEnabled(enabled: Boolean) {
        repository.isScoreNotificationEnabled = enabled
        if (enabled) {
            repository.consecutiveScanFailures = 0
            repository.scanWindowStartTimestamp = System.currentTimeMillis()
        }
        repository.updateWorkerSchedule(getApplication())
        appendSystemLog(
            category = if (enabled) SystemLogCategory.SCORE_CHECK else SystemLogCategory.TRAFFIC_GUARD,
            severity = SystemLogSeverity.INFO,
            title = if (enabled) "開啟背景檢查新成績通知" else "關閉背景檢查新成績（已立即撤銷排程）",
            detail = if (enabled) {
                "監控目標：${repository.getEffectiveTargetExamDisplayLabel()} · 檢查頻率：每 ${repository.scanFrequencyHours} 小時。"
            } else {
                "已立即取消 ScoreCheckPeriodicWorker，Traffic Guard 將封鎖背景成績檢查連線。"
            }
        )
        _uiState.update {
            it.copy(
                isScoreNotificationEnabled = enabled,
                monitoringWindowStatus = repository.isCurrentlyInExamMonitoringWindow().second,
                systemLogs = repository.getSystemLogs(it.selectedLogCategory)
            )
        }
    }

    fun setTargetMonitoredExam(examId: String, examName: String, orderIndex: Int) {
        repository.targetMonitoredExamId = examId
        repository.targetMonitoredExamName = examName
        repository.targetMonitoredExamOrder = orderIndex
        repository.consecutiveScanFailures = 0
        if (repository.isScoreNotificationEnabled) {
            repository.scanWindowStartTimestamp = System.currentTimeMillis()
        }
        val label = repository.getEffectiveTargetExamDisplayLabel()
        val windowStatus = repository.isCurrentlyInExamMonitoringWindow().second
        appendSystemLog(
            category = SystemLogCategory.SCORE_CHECK,
            severity = SystemLogSeverity.INFO,
            title = "指定背景監控段考目標：【$label】",
            detail = if (examId.isNotBlank()) {
                "已精準綁定段考代碼：$examId（序位代碼：$orderIndex）"
            } else {
                "依指定序位自動對應校務系統段考項目（序位代碼：$orderIndex）"
            }
        )
        _uiState.update {
            it.copy(
                targetMonitoredExamId = repository.targetMonitoredExamId,
                targetMonitoredExamName = repository.targetMonitoredExamName,
                targetMonitoredExamOrder = repository.targetMonitoredExamOrder,
                monitoringWindowStatus = windowStatus
            )
        }
    }

    fun setScanDurationDays(days: Int) {
        repository.scanDurationDays = days
        _uiState.update {
            it.copy(
                scanDurationDays = days,
                monitoringWindowStatus = repository.isCurrentlyInExamMonitoringWindow().second
            )
        }
    }

    fun setScanFrequencyHours(hours: Int) {
        repository.scanFrequencyHours = hours
        repository.updateWorkerSchedule(getApplication())
        _uiState.update { it.copy(scanFrequencyHours = hours) }
    }

    fun triggerTestScan() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTriggeringTestScan = true) }
            repository.triggerOneTimeTestScan(getApplication())
            refreshSystemLogs()
            kotlinx.coroutines.delay(2000)
            refreshSystemLogs()
            _uiState.update { it.copy(isTriggeringTestScan = false) }
        }
    }

    // ==================== V4.1.1 / V4.1.2: Unified System Logs Management ====================

    private fun appendSystemLog(
        category: SystemLogCategory,
        severity: SystemLogSeverity,
        title: String,
        detail: String = "",
        durationMs: Long? = null
    ) {
        repository.addSystemLog(
            SystemLogEntry(
                timestamp = System.currentTimeMillis(),
                category = category,
                severity = severity,
                title = title,
                detail = detail,
                durationMs = durationMs
            )
        )
        val selectedCat = _uiState.value.selectedLogCategory
        _uiState.update { it.copy(systemLogs = repository.getSystemLogs(selectedCat)) }
    }

    fun selectLogCategory(category: SystemLogCategory) {
        _uiState.update {
            it.copy(
                selectedLogCategory = category,
                systemLogs = repository.getSystemLogs(category)
            )
        }
    }

    fun refreshSystemLogs() {
        val selectedCat = _uiState.value.selectedLogCategory
        _uiState.update {
            it.copy(
                systemLogs = repository.getSystemLogs(selectedCat),
                lastScanTimestamp = repository.lastScanTimestamp,
                icalLastSyncTimestamp = repository.icalLastSyncTimestamp,
                isScoreNotificationEnabled = repository.isScoreNotificationEnabled,
                calendarAutoSyncEnabled = repository.calendarAutoSyncEnabled
            )
        }
    }

    fun clearSystemLogs() {
        repository.clearSystemLogs()
        _uiState.update { it.copy(systemLogs = emptyList()) }
    }

    fun getSystemLogsExportText(): String {
        return repository.buildSystemLogsExportText(_uiState.value.selectedLogCategory)
    }

    fun syncSessionPasswordToKeystore(manualPassword: String? = null) {
        val targetPass = manualPassword?.trim().orEmpty().ifBlank { repository.currentSessionPassword }
        if (targetPass.isNotBlank()) {
            repository.overwriteSavedPassword(targetPass)
            refreshCredentialAndWindowStatus()
            _uiState.update { it.copy(notificationFeedbackMessage = "已將密碼寫入 Keystore 加密儲存") }
        }
    }

    fun updatePasswordWithVerification(newPassword: String, verifyOnline: Boolean) {
        val cleanPwd = newPassword.trim()
        val studentId = repository.savedStudentId.ifBlank {
            _uiState.value.currentStudent?.studentId.orEmpty()
        }
        if (cleanPwd.isBlank()) {
            _uiState.update { it.copy(passwordUpdateError = "請輸入新的校務系統密碼") }
            return
        }
        if (studentId.isBlank()) {
            _uiState.update { it.copy(passwordUpdateError = "找不到目前學號，請登出後重新登入。") }
            return
        }

        if (!verifyOnline) {
            repository.overwriteSavedPassword(cleanPwd, studentId)
            appendSystemLog(
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = SystemLogSeverity.INFO,
                title = "已直接覆寫本機加密密碼（未進行線上驗證）",
                detail = "學號：$studentId · 已更新 Android Keystore AES-256 金鑰並重置背景檢查失敗次數。"
            )
            refreshCredentialAndWindowStatus()
            _uiState.update {
                it.copy(
                    isUpdatingPassword = false,
                    passwordUpdateError = null,
                    passwordUpdateSuccessMessage = "已直接覆寫並更新本機 AES-256 加密密碼",
                    pendingGooglePasswordUpdatePrompt = Pair(studentId, cleanPwd),
                    lastBiometricVerifyTimestamp = repository.lastBiometricVerifyTimestamp,
                    notificationFeedbackMessage = "已覆寫更新本機加密密碼"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUpdatingPassword = true,
                    passwordUpdateError = null,
                    passwordUpdateSuccessMessage = null
                )
            }
            val startMs = System.currentTimeMillis()
            val result = try {
                NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                    repository.verifyAndUpdatePasswordOnline(studentId, cleanPwd)
                }
            } catch (e: Exception) {
                LoginResult.Error(
                    e.localizedMessage ?: "線上驗證連線失敗",
                    LoginErrorType.REMOTE_SERVER_ERROR
                )
            }
            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)

            when (result) {
                is LoginResult.Success -> {
                    appendSystemLog(
                        category = SystemLogCategory.SCHOOL_SYNC,
                        severity = SystemLogSeverity.SUCCESS,
                        title = "校務密碼線上驗證並更新成功",
                        detail = "學號：$studentId · 已同步更新 Keystore AES-256 加密金鑰與登入連線。",
                        durationMs = elapsedMs
                    )
                    refreshCredentialAndWindowStatus()
                    _uiState.update {
                        it.copy(
                            isUpdatingPassword = false,
                            passwordUpdateError = null,
                            passwordUpdateSuccessMessage = "線上驗證成功，已更新加密儲存密碼！",
                            currentStudent = repository.currentStudent ?: it.currentStudent,
                            pendingGooglePasswordUpdatePrompt = Pair(studentId, cleanPwd),
                            lastBiometricVerifyTimestamp = repository.lastBiometricVerifyTimestamp,
                            notificationFeedbackMessage = "新密碼驗證成功並已加密儲存"
                        )
                    }
                }
                is LoginResult.Error -> {
                    appendSystemLog(
                        category = SystemLogCategory.ERROR,
                        severity = SystemLogSeverity.ERROR,
                        title = "校務密碼線上驗證失敗",
                        detail = "學號：$studentId · ${result.message}",
                        durationMs = elapsedMs
                    )
                    _uiState.update {
                        it.copy(
                            isUpdatingPassword = false,
                            passwordUpdateError = result.message,
                            passwordUpdateSuccessMessage = null
                        )
                    }
                }
            }
        }
    }

    fun clearPasswordUpdateState() {
        _uiState.update {
            it.copy(
                isUpdatingPassword = false,
                passwordUpdateError = null,
                passwordUpdateSuccessMessage = null
            )
        }
    }

    fun consumePendingGooglePasswordUpdate() {
        _uiState.update { it.copy(pendingGooglePasswordUpdatePrompt = null) }
    }

    fun setScanMonitoringMode(mode: ScanMonitoringMode) {
        repository.scanMonitoringMode = mode
        val windowStatus = repository.isCurrentlyInExamMonitoringWindow().second
        _uiState.update {
            it.copy(
                monitoringMode = mode,
                monitoringWindowStatus = windowStatus
            )
        }
    }

    fun updateExamScheduleConfig(config: ExamScheduleConfig) {
        repository.setExamScheduleConfig(config)
        val windowStatus = repository.isCurrentlyInExamMonitoringWindow().second
        _uiState.update {
            it.copy(
                examScheduleConfig = config,
                monitoringWindowStatus = windowStatus
            )
        }
    }

    fun refreshCredentialAndWindowStatus() {
        _uiState.update {
            it.copy(
                hasSavedCredentials = repository.hasSavedCredentials,
                savedStudentId = repository.savedStudentId,
                targetMonitoredExamId = repository.targetMonitoredExamId,
                targetMonitoredExamName = repository.targetMonitoredExamName,
                targetMonitoredExamOrder = repository.targetMonitoredExamOrder,
                monitoringMode = repository.scanMonitoringMode,
                examScheduleConfig = repository.getExamScheduleConfig(),
                monitoringWindowStatus = repository.isCurrentlyInExamMonitoringWindow().second,
                morningCourseNotifEnabled = repository.morningCourseNotifEnabled,
                calendarNotifEnabled = repository.calendarNotifEnabled,
                calendarAutoSyncEnabled = repository.calendarAutoSyncEnabled,
                calendarAutoSyncFrequencyHours = repository.calendarAutoSyncFrequencyHours
            )
        }
    }

    fun runNetworkDiagnostics() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRunningDiagnostics = true) }
            val startMs = System.currentTimeMillis()
            val result = NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                repository.runDiagnostics()
            }
            appendSystemLog(
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = if (result.tcpConnected) SystemLogSeverity.SUCCESS else SystemLogSeverity.WARNING,
                title = "執行校務網路連線診斷",
                detail = "目標：${result.targetUrl} · TCP：${result.tcpConnected} · HTTP：${result.httpStatusCode}",
                durationMs = System.currentTimeMillis() - startMs
            )
            _uiState.update {
                it.copy(
                    diagnosticResult = result,
                    isRunningDiagnostics = false
                )
            }
        }
    }

    fun dismissDiagnostics() {
        _uiState.update { it.copy(diagnosticResult = null) }
    }

    fun loadCachedTimetable() {
        val cached = repository.getWeeklyTimetable()
        _uiState.update { it.copy(timetable = cached) }
    }

    private suspend fun attemptBackgroundOcrLoginResult(
        studentId: String = repository.savedStudentId,
        password: String = repository.savedPassword.ifBlank { repository.currentSessionPassword }
    ): LoginResult {
        if (studentId.isBlank() || password.isBlank()) {
            return LoginResult.Error("未儲存學號或密碼", LoginErrorType.WRONG_PASSWORD_OR_ACCOUNT)
        }
        var lastResult: LoginResult = LoginResult.Error("驗證碼辨識失敗", LoginErrorType.WRONG_VALIDATE_CODE)
        for (attempt in 1..2) {
            val token = repository.getFormToken()
            val (codeInfo, bitmap) = try {
                repository.getValidatePic()
            } catch (e: Exception) {
                return LoginResult.Error(
                    e.localizedMessage ?: "無法取得驗證碼",
                    LoginErrorType.REMOTE_SERVER_ERROR
                )
            }
            val ocrCode = CaptchaRecognizer.recognize(bitmap).orEmpty()
            if (ocrCode.length != 4) {
                lastResult = LoginResult.Error("自動驗證碼辨識失敗 ($attempt/2)", LoginErrorType.WRONG_VALIDATE_CODE)
                continue
            }
            val payload = LoginPayload(
                loginId = studentId,
                password = password,
                validateCode = ocrCode,
                validateSrc = codeInfo.pictureSrc,
                schNo = repository.schoolCode,
                formToken = token
            )
            val loginRes = repository.login(payload)
            if (loginRes is LoginResult.Success) {
                return loginRes
            }
            lastResult = loginRes
            if (loginRes is LoginResult.Error && loginRes.errorType != LoginErrorType.WRONG_VALIDATE_CODE) {
                return loginRes
            }
        }
        return lastResult
    }

    private suspend fun attemptBackgroundOcrLogin(): Boolean {
        return attemptBackgroundOcrLoginResult() is LoginResult.Success
    }

    fun syncTimetableFromSchool(customDate: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTimetable = true, timetableSyncMessage = null) }
            val startMs = System.currentTimeMillis()
            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                if (repository.sessionKey == null && repository.hasSavedCredentials) {
                    val success = attemptBackgroundOcrLogin()
                    if (!success) {
                        _uiState.update {
                            it.copy(
                                isLoadingTimetable = false,
                                timetableSyncMessage = "連線失敗：校務系統登入驗證未通過，請檢查網路或密碼"
                            )
                        }
                        appendSystemLog(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "同步每週課表登入失敗",
                            detail = "自動 OCR 重連未通過驗證。",
                            durationMs = System.currentTimeMillis() - startMs
                        )
                        return@withOrigin
                    }
                }

                try {
                    val targetDate = customDate ?: run {
                        val sdf = SimpleDateFormat("yyyyMMdd", Locale.TAIWAN).apply {
                            timeZone = TimeZone.getTimeZone("Asia/Taipei")
                        }
                        sdf.format(Date())
                    }
                    val timetable = repository.fetchTimetableFromSchool(targetDate)
                    val elapsedMs = System.currentTimeMillis() - startMs
                    val formattedQueryDate = if (targetDate.length == 8) {
                        "${targetDate.substring(0, 4)}/${targetDate.substring(4, 6)}/${targetDate.substring(6, 8)}"
                    } else targetDate
                    if (timetable != null && timetable.lessons.isNotEmpty()) {
                        val distinctDays = timetable.lessons.map { it.dayOfWeek }.distinct().size
                        val timeSpan = if (timetable.startDate.isNotBlank()) " [${timetable.startDate} ~ ${timetable.endDate}]" else ""
                        val dateTag = if (customDate != null) "（指定日期：$formattedQueryDate）" else "（今日：$formattedQueryDate）"
                        _uiState.update {
                            it.copy(
                                timetable = timetable,
                                isLoadingTimetable = false,
                                timetableSyncMessage = "課表已成功同步$dateTag！(共 ${timetable.lessons.size} 節課程，跨 $distinctDays 天$timeSpan)"
                            )
                        }
                        appendSystemLog(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "同步每週課表成功（共 ${timetable.lessons.size} 節）",
                            detail = "查詢日：$formattedQueryDate · 週期：$timeSpan · 跨 $distinctDays 天 · 已更新桌面小工具",
                            durationMs = elapsedMs
                        )
                        CampusWidgetUpdater.refreshAllWidgets(getApplication())
                    } else if (timetable != null) {
                        _uiState.update {
                            it.copy(
                                timetable = timetable,
                                isLoadingTimetable = false,
                                timetableSyncMessage = "校務系統回傳 0 節排課資料 (若非學期上課期間可點擊選單「API除錯檢視」確認原始回傳內容)"
                            )
                        }
                        appendSystemLog(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = SystemLogSeverity.INFO,
                            title = "同步每週課表完成（0 節排課）",
                            detail = "目標日期：$targetDate",
                            durationMs = elapsedMs
                        )
                        CampusWidgetUpdater.refreshAllWidgets(getApplication())
                    } else {
                        _uiState.update {
                            it.copy(
                                isLoadingTimetable = false,
                                timetableSyncMessage = "連線校務系統課表失敗 (myLessons 伺服器未回傳有效 JSON，請先確認登入狀態)"
                            )
                        }
                        appendSystemLog(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "同步每週課表失敗",
                            detail = "myLessons 未回傳有效 JSON",
                            durationMs = elapsedMs
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isLoadingTimetable = false,
                            timetableSyncMessage = "同步課表發生例外：${e.localizedMessage}"
                        )
                    }
                    appendSystemLog(
                        category = SystemLogCategory.ERROR,
                        severity = SystemLogSeverity.ERROR,
                        title = "同步每週課表發生例外",
                        detail = e.localizedMessage ?: "未知錯誤",
                        durationMs = System.currentTimeMillis() - startMs
                    )
                }
            }
        }
    }

    fun editLesson(updatedLesson: LessonItem) {
        val newTimetable = repository.updateLessonItem(updatedLesson)
        if (newTimetable != null) {
            _uiState.update { it.copy(timetable = newTimetable) }
        } else {
            val base = _uiState.value.timetable ?: WeeklyTimetable(
                schoolYear = 113,
                semester = 1,
                lessons = emptyList(),
                lastSyncTimestamp = System.currentTimeMillis()
            )
            val created = base.withUpdatedLesson(updatedLesson)
            repository.saveWeeklyTimetable(created, isOriginalFromSchool = false)
            _uiState.update { it.copy(timetable = created) }
        }
        CampusWidgetUpdater.refreshAllWidgets(getApplication())
    }

    fun restoreOriginalTimetable() {
        val original = repository.restoreToOriginalSchoolTimetable()
        if (original != null) {
            _uiState.update {
                it.copy(
                    timetable = original,
                    timetableSyncMessage = "已成功還原至校務系統原始課表"
                )
            }
            CampusWidgetUpdater.refreshAllWidgets(getApplication())
        } else {
            _uiState.update {
                it.copy(timetableSyncMessage = "尚無校務系統原始課表可還原")
            }
        }
    }

    fun dismissTimetableMessage() {
        _uiState.update { it.copy(timetableSyncMessage = null) }
    }

    // ==================== Public GitHub Release Update ====================

    private var apkDownloadJob: kotlinx.coroutines.Job? = null
    private var historyApkDownloadJob: kotlinx.coroutines.Job? = null
    private var sourceArchiveDownloadJob: kotlinx.coroutines.Job? = null
    private var hasRunSessionAutoUpdateCheck: Boolean = false

    fun clearUpdateFeedbackMessages() {
        _uiState.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    checkStatusMessage = null,
                    checkErrorMessage = null,
                    downloadErrorMessage = null
                )
            )
        }
    }

    fun setUpdateCheckIntervalDays(days: Int) {
        repository.updateCheckIntervalDays = days
        val label = com.example.util.AppUpdateManager.formatIntervalLabel(days)
        repository.addSystemLog(
            SystemLogEntry(
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = SystemLogSeverity.INFO,
                title = "更新自動檢查頻率已調整",
                detail = "設定為：$label（僅於開啟 App 時檢查，不消耗背景流量）。"
            )
        )
        refreshSystemLogs()
        _uiState.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    checkIntervalDays = repository.updateCheckIntervalDays
                )
            )
        }
    }

    fun setIncludePrereleaseUpdates(enabled: Boolean) {
        repository.includePrereleaseUpdates = enabled
        repository.addSystemLog(
            SystemLogEntry(
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = SystemLogSeverity.INFO,
                title = "更新通道已切換",
                detail = if (enabled) {
                    "已開啟接收 GitHub 測試版更新（Pre-release）。"
                } else {
                    "已切換回僅接收正式版更新（Stable Release）。"
                }
            )
        )
        refreshSystemLogs()
        _uiState.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    includePrereleaseUpdates = enabled,
                    checkStatusMessage = if (enabled) {
                        "已啟用測試版更新通道，可點擊「立即檢查更新」確認最新測試版。"
                    } else {
                        "已切換為僅檢查正式版更新。"
                    },
                    checkErrorMessage = null
                )
            )
        }
    }

    /**
     * Foreground-only automatic check called when the app enters ON_RESUME.
     * Never runs in the background. Triggers at most once per app session when
     * the saved check interval has elapsed against the public repository.
     */
    fun checkForAppUpdateIfDue() {
        if (hasRunSessionAutoUpdateCheck) return

        val intervalDays = repository.updateCheckIntervalDays
        val updateDue = !_uiState.value.appUpdate.isCheckingUpdate &&
            com.example.util.AppUpdateManager.isCheckDue(repository.lastUpdateCheckTimestamp, intervalDays)
        val readmeDue = !_uiState.value.readmeDoc.isLoading &&
            com.example.util.AppUpdateManager.isCheckDue(repository.updateDocsStore.lastReadmeCheckTimestamp, intervalDays)

        if (!updateDue && !readmeDue) return

        hasRunSessionAutoUpdateCheck = true
        if (updateDue) {
            performUpdateCheck(isManual = false)
        }
        if (readmeDue) {
            performReadmeFetch(isManual = false)
        }
    }

    fun refreshReadmeManual() {
        if (_uiState.value.readmeDoc.isLoading) return
        performReadmeFetch(isManual = true)
    }

    private fun performReadmeFetch(isManual: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    readmeDoc = it.readmeDoc.copy(
                        isLoading = true,
                        errorMessage = null,
                        statusMessage = if (isManual) "正在同步最新 README 說明…" else null
                    )
                )
            }

            val cachedEtag = repository.updateDocsStore.cachedReadmeEtag.takeIf {
                repository.updateDocsStore.cachedReadmeMarkdown.isNotBlank()
            }
            val result = com.example.util.AppUpdateManager.fetchReadme(
                cachedEtag = cachedEtag,
                currentVersion = com.example.BuildConfig.VERSION_NAME
            )
            val now = System.currentTimeMillis()

            when (result) {
                is com.example.util.ReadmeFetchResult.Updated -> {
                    repository.updateDocsStore.saveReadmeCache(
                        content = result.content,
                        etag = result.etag,
                        syncedAtMs = now
                    )
                    _uiState.update {
                        it.copy(
                            readmeDoc = it.readmeDoc.copy(
                                content = result.content,
                                source = ReadmeDocSource.REMOTE_SYNCED,
                                lastSyncTimestamp = now,
                                lastCheckTimestamp = now,
                                isLoading = false,
                                statusMessage = if (isManual) "已同步最新版 README.md 說明。" else null,
                                errorMessage = null
                            )
                        )
                    }
                }
                is com.example.util.ReadmeFetchResult.NotModified -> {
                    repository.updateDocsStore.markReadmeCheckedNotModified(
                        checkedAtMs = now,
                        etag = result.etag
                    )
                    _uiState.update {
                        it.copy(
                            readmeDoc = it.readmeDoc.copy(
                                source = ReadmeDocSource.REMOTE_SYNCED,
                                lastCheckTimestamp = now,
                                isLoading = false,
                                statusMessage = if (isManual) "目前已是最新版 README.md 說明。" else null,
                                errorMessage = null
                            )
                        )
                    }
                }
                is com.example.util.ReadmeFetchResult.ApiError -> {
                    _uiState.update {
                        it.copy(
                            readmeDoc = it.readmeDoc.copy(
                                isLoading = false,
                                statusMessage = null,
                                errorMessage = if (isManual) result.message else null
                            )
                        )
                    }
                }
                is com.example.util.ReadmeFetchResult.NetworkError -> {
                    _uiState.update {
                        it.copy(
                            readmeDoc = it.readmeDoc.copy(
                                isLoading = false,
                                statusMessage = null,
                                errorMessage = if (isManual) result.message else null
                            )
                        )
                    }
                }
            }
        }
    }

    fun checkForAppUpdateManual() {
        if (_uiState.value.appUpdate.isCheckingUpdate) return
        performUpdateCheck(isManual = true)
    }

    private fun performUpdateCheck(isManual: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appUpdate = it.appUpdate.copy(
                        isCheckingUpdate = true,
                        checkErrorMessage = null,
                        checkStatusMessage = if (isManual) "正在檢查最新版本…" else it.appUpdate.checkStatusMessage
                    )
                )
            }

            val startMs = System.currentTimeMillis()
            val result = com.example.util.AppUpdateManager.fetchLatestRelease(
                currentVersion = com.example.BuildConfig.VERSION_NAME,
                includePrerelease = repository.includePrereleaseUpdates
            )
            val elapsed = System.currentTimeMillis() - startMs

            when (result) {
                is com.example.util.ReleaseCheckResult.Success -> {
                    val now = System.currentTimeMillis()
                    repository.lastUpdateCheckTimestamp = now
                    val formattedTag = com.example.util.AppUpdateManager.formatVersionTag(result.release.tagName)
                    val isSkipped = !isManual &&
                        repository.skippedUpdateTag.equals(result.release.tagName, ignoreCase = true)

                    if (isManual) {
                        repository.skippedUpdateTag = ""
                    }

                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = if (result.isUpdateAvailable) SystemLogSeverity.SUCCESS else SystemLogSeverity.INFO,
                            title = if (isManual) "手動檢查版本更新完成" else "前景定期檢查版本更新完成",
                            detail = if (result.isUpdateAvailable) {
                                "目前版本 V${com.example.BuildConfig.VERSION_NAME}，發現新版本 $formattedTag。"
                            } else {
                                "目前已是最新版本（V${com.example.BuildConfig.VERSION_NAME}，遠端最新：$formattedTag）。"
                            },
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()

                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isCheckingUpdate = false,
                                lastCheckedTimestamp = now,
                                availableRelease = if (result.isUpdateAvailable) result.release else null,
                                showUpdateDialog = result.isUpdateAvailable && !isSkipped,
                                checkStatusMessage = if (result.isUpdateAvailable) {
                                    "發現新版本 $formattedTag（目前 V${com.example.BuildConfig.VERSION_NAME}）"
                                } else {
                                    "目前已是最新版本（V${com.example.BuildConfig.VERSION_NAME}）"
                                },
                                checkErrorMessage = null
                            )
                        )
                    }
                }
                is com.example.util.ReleaseCheckResult.ApiError -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.WARNING,
                            title = "檢查更新回應異常（HTTP ${result.httpCode}）",
                            detail = result.message,
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isCheckingUpdate = false,
                                checkStatusMessage = null,
                                checkErrorMessage = if (isManual) result.message else null
                            )
                        )
                    }
                }
                is com.example.util.ReleaseCheckResult.NetworkError -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.WARNING,
                            title = "檢查版本更新連線失敗",
                            detail = result.message,
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isCheckingUpdate = false,
                                checkStatusMessage = null,
                                checkErrorMessage = if (isManual) result.message else null
                            )
                        )
                    }
                }
                is com.example.util.ReleaseCheckResult.ParseError -> {
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isCheckingUpdate = false,
                                checkStatusMessage = null,
                                checkErrorMessage = if (isManual) result.message else null
                            )
                        )
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.appUpdate.availableRelease != null) {
            _uiState.update {
                it.copy(appUpdate = it.appUpdate.copy(showUpdateDialog = true))
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update {
            it.copy(appUpdate = it.appUpdate.copy(showUpdateDialog = false))
        }
    }

    fun skipAvailableUpdateVersion() {
        val tag = _uiState.value.appUpdate.availableRelease?.tagName.orEmpty()
        if (tag.isNotEmpty()) {
            repository.skippedUpdateTag = tag
        }
        _uiState.update {
            it.copy(appUpdate = it.appUpdate.copy(showUpdateDialog = false))
        }
    }

    fun startApkDownload(onReadyToInstall: (java.io.File) -> Unit = {}) {
        val release = _uiState.value.appUpdate.availableRelease ?: return

        apkDownloadJob?.cancel()
        apkDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appUpdate = it.appUpdate.copy(
                        isDownloadingApk = true,
                        downloadBytesRead = 0L,
                        downloadTotalBytes = release.apkAsset?.sizeBytes ?: 0L,
                        downloadErrorMessage = null,
                        downloadedApkPath = null
                    )
                )
            }

            val startMs = System.currentTimeMillis()
            val formattedTag = com.example.util.AppUpdateManager.formatVersionTag(release.tagName)
            val result = com.example.util.AppUpdateManager.downloadReleaseApk(
                context = getApplication(),
                release = release,
                onProgress = { read, total ->
                    _uiState.update { state ->
                        state.copy(
                            appUpdate = state.appUpdate.copy(
                                downloadBytesRead = read,
                                downloadTotalBytes = total
                            )
                        )
                    }
                }
            )
            val elapsed = System.currentTimeMillis() - startMs

            when (result) {
                is com.example.util.ApkDownloadResult.Success -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "更新安裝檔下載完成（$formattedTag）",
                            detail = "檔案大小：${com.example.util.AppUpdateManager.formatFileSize(result.apkFile.length())}，已準備呼叫系統安裝程式。",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isDownloadingApk = false,
                                downloadedApkPath = result.apkFile.absolutePath,
                                downloadErrorMessage = null
                            )
                        )
                    }
                    onReadyToInstall(result.apkFile)
                }
                is com.example.util.ApkDownloadResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isDownloadingApk = false,
                                downloadBytesRead = 0L,
                                downloadErrorMessage = null
                            )
                        )
                    }
                }
                is com.example.util.ApkDownloadResult.Error -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "更新安裝檔下載失敗（$formattedTag）",
                            detail = result.message,
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            appUpdate = it.appUpdate.copy(
                                isDownloadingApk = false,
                                downloadErrorMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun cancelApkDownload() {
        apkDownloadJob?.cancel()
        apkDownloadJob = null
        _uiState.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    isDownloadingApk = false,
                    downloadBytesRead = 0L
                )
            )
        }
    }

    // ==================== V4.2.0-beta.6: Live Preliminary Score Setting & Release History ====================

    fun setLiveScoreUseWeighted(useWeighted: Boolean) {
        repository.liveScoreUseWeighted = useWeighted
        _uiState.update { it.copy(liveScoreUseWeighted = useWeighted) }
    }

    fun setReleaseHistoryFilter(filter: ReleaseHistoryFilter) {
        _uiState.update {
            it.copy(releaseHistory = it.releaseHistory.copy(filter = filter))
        }
    }

    fun clearReleaseHistoryMessages() {
        _uiState.update {
            it.copy(
                releaseHistory = it.releaseHistory.copy(
                    errorMessage = null,
                    statusMessage = null,
                    apkErrorMessage = null,
                    sourceErrorMessage = null
                )
            )
        }
    }

    fun loadReleaseHistory(forceRefresh: Boolean = false) {
        val current = _uiState.value.releaseHistory
        if (current.isLoading) return
        if (!forceRefresh && current.hasLoadedOnce && current.releases.isNotEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    releaseHistory = it.releaseHistory.copy(
                        isLoading = true,
                        errorMessage = null,
                        statusMessage = if (forceRefresh) "正在同步歷史版本清單…" else it.releaseHistory.statusMessage
                    )
                )
            }

            val startMs = System.currentTimeMillis()
            val result = com.example.util.AppUpdateManager.fetchReleasesHistory()
            val elapsed = System.currentTimeMillis() - startMs

            when (result) {
                is com.example.util.ReleasesHistoryResult.Success -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "已載入歷史版本清單（共 ${result.releases.size} 筆）",
                            detail = "來源：${com.example.util.AppUpdateManager.GITHUB_REPO_SLUG} Releases",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                releases = result.releases,
                                isLoading = false,
                                hasLoadedOnce = true,
                                errorMessage = null,
                                statusMessage = if (forceRefresh) "已更新，共 ${result.releases.size} 個歷史版本" else null
                            )
                        )
                    }
                }
                is com.example.util.ReleasesHistoryResult.ApiError,
                is com.example.util.ReleasesHistoryResult.NetworkError,
                is com.example.util.ReleasesHistoryResult.ParseError -> {
                    val errMsg = when (result) {
                        is com.example.util.ReleasesHistoryResult.ApiError -> result.message
                        is com.example.util.ReleasesHistoryResult.NetworkError -> result.message
                        is com.example.util.ReleasesHistoryResult.ParseError -> result.message
                        else -> "載入歷史版本清單失敗。"
                    }
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "載入歷史版本清單失敗",
                            detail = errMsg,
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                isLoading = false,
                                hasLoadedOnce = true,
                                errorMessage = errMsg,
                                statusMessage = null
                            )
                        )
                    }
                }
            }
        }
    }

    fun downloadHistoricalApk(
        release: com.example.util.GitHubReleaseInfo,
        onReady: (java.io.File) -> Unit = {}
    ) {
        historyApkDownloadJob?.cancel()
        historyApkDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    releaseHistory = it.releaseHistory.copy(
                        activeApkDownloadTag = release.tagName,
                        isDownloadingApk = true,
                        apkBytesRead = 0L,
                        apkTotalBytes = release.apkAsset?.sizeBytes ?: 0L,
                        apkErrorMessage = null
                    )
                )
            }

            val startMs = System.currentTimeMillis()
            val formattedTag = com.example.util.AppUpdateManager.formatVersionTag(release.tagName)
            val result = com.example.util.AppUpdateManager.downloadReleaseApk(
                context = getApplication(),
                release = release,
                onProgress = { read, total ->
                    _uiState.update { state ->
                        state.copy(
                            releaseHistory = state.releaseHistory.copy(
                                apkBytesRead = read,
                                apkTotalBytes = total
                            )
                        )
                    }
                }
            )
            val elapsed = System.currentTimeMillis() - startMs

            when (result) {
                is com.example.util.ApkDownloadResult.Success -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "歷史版本 APK 下載完成（$formattedTag）",
                            detail = "檔案大小：${com.example.util.AppUpdateManager.formatFileSize(result.apkFile.length())}",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                isDownloadingApk = false,
                                downloadedApkTag = release.tagName,
                                downloadedApkPath = result.apkFile.absolutePath,
                                apkErrorMessage = null
                            )
                        )
                    }
                    onReady(result.apkFile)
                }
                is com.example.util.ApkDownloadResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                isDownloadingApk = false,
                                activeApkDownloadTag = null,
                                apkBytesRead = 0L,
                                apkErrorMessage = null
                            )
                        )
                    }
                }
                is com.example.util.ApkDownloadResult.Error -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "歷史版本 APK 下載失敗（$formattedTag）",
                            detail = result.message,
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                isDownloadingApk = false,
                                apkErrorMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun cancelHistoricalApkDownload() {
        historyApkDownloadJob?.cancel()
        historyApkDownloadJob = null
        _uiState.update {
            it.copy(
                releaseHistory = it.releaseHistory.copy(
                    isDownloadingApk = false,
                    activeApkDownloadTag = null,
                    apkBytesRead = 0L
                )
            )
        }
    }

    fun downloadReleaseSource(
        release: com.example.util.GitHubReleaseInfo,
        format: com.example.util.SourceArchiveFormat
    ) {
        sourceArchiveDownloadJob?.cancel()
        sourceArchiveDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    releaseHistory = it.releaseHistory.copy(
                        activeSourceDownloadTag = release.tagName,
                        activeSourceFormat = format,
                        isDownloadingSource = true,
                        sourceBytesRead = 0L,
                        sourceTotalBytes = 0L,
                        sourceErrorMessage = null
                    )
                )
            }

            val startMs = System.currentTimeMillis()
            val formattedTag = com.example.util.AppUpdateManager.formatVersionTag(release.tagName)
            val result = com.example.util.AppUpdateManager.downloadReleaseSourceArchive(
                context = getApplication(),
                release = release,
                format = format,
                onProgress = { read, total ->
                    _uiState.update { state ->
                        state.copy(
                            releaseHistory = state.releaseHistory.copy(
                                sourceBytesRead = read,
                                sourceTotalBytes = total
                            )
                        )
                    }
                }
            )
            val elapsed = System.currentTimeMillis() - startMs

            when (result) {
                is com.example.util.SourceArchiveDownloadResult.Success -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "原始碼封存下載完成（$formattedTag · ${format.label}）",
                            detail = "檔案：${result.suggestedFileName}（${com.example.util.AppUpdateManager.formatFileSize(result.archiveFile.length())}）",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                isDownloadingSource = false,
                                downloadedSourceTag = release.tagName,
                                downloadedSourcePath = result.archiveFile.absolutePath,
                                downloadedSourceFileName = result.suggestedFileName,
                                downloadedSourceFormat = result.format,
                                sourceErrorMessage = null
                            )
                        )
                    }
                }
                is com.example.util.SourceArchiveDownloadResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                isDownloadingSource = false,
                                activeSourceDownloadTag = null,
                                sourceBytesRead = 0L,
                                sourceErrorMessage = null
                            )
                        )
                    }
                }
                is com.example.util.SourceArchiveDownloadResult.Error -> {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "原始碼封存下載失敗（$formattedTag · ${format.label}）",
                            detail = result.message,
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            releaseHistory = it.releaseHistory.copy(
                                isDownloadingSource = false,
                                sourceErrorMessage = result.message
                            )
                        )
                    }
                }
            }
        }
    }

    fun cancelReleaseSourceDownload() {
        sourceArchiveDownloadJob?.cancel()
        sourceArchiveDownloadJob = null
        _uiState.update {
            it.copy(
                releaseHistory = it.releaseHistory.copy(
                    isDownloadingSource = false,
                    activeSourceDownloadTag = null,
                    sourceBytesRead = 0L
                )
            )
        }
    }

    fun clearReleaseHistoryDownloadCache() {
        com.example.util.AppUpdateManager.clearCachedUpdateFiles(getApplication())
        com.example.util.AppUpdateManager.clearCachedSourceArchives(getApplication())
        _uiState.update {
            it.copy(
                releaseHistory = it.releaseHistory.copy(
                    downloadedApkTag = null,
                    downloadedApkPath = null,
                    downloadedSourceTag = null,
                    downloadedSourcePath = null,
                    downloadedSourceFileName = null,
                    statusMessage = "已清除下載暫存檔"
                )
            )
        }
    }

    // ==================== V4.2.0-beta: Experimental Multi-Format Exam Report Export ====================

    fun initExamReportExportSelection() {
        val state = _uiState.value
        val current = state.examReportExport
        if (current.selectedSemester != null && current.availableExams.isNotEmpty()) return

        val targetSem = current.selectedSemester
            ?: state.selectedSemester
            ?: state.semesters.firstOrNull()
        if (targetSem == null) return

        val cachedExams = if (state.selectedSemester?.stdSemeId == targetSem.stdSemeId && state.exams.isNotEmpty()) {
            state.exams
        } else {
            repository.getCachedExamsForSemester(targetSem.stdSemeId).first
        }

        val targetExam = current.selectedExam?.takeIf { sel -> cachedExams.any { it.itemId == sel.itemId } }
            ?: state.selectedExam?.takeIf { sel -> cachedExams.any { it.itemId == sel.itemId } }
            ?: cachedExams.firstOrNull()

        _uiState.update {
            it.copy(
                examReportExport = it.examReportExport.copy(
                    selectedSemester = targetSem,
                    availableExams = cachedExams,
                    selectedExam = targetExam
                )
            )
        }

        if (cachedExams.isEmpty()) {
            selectReportExportSemester(targetSem)
        }
    }

    fun selectReportExportSemester(semester: SemesterInfo) {
        val cachedExams = repository.getCachedExamsForSemester(semester.stdSemeId).first
        _uiState.update {
            it.copy(
                examReportExport = it.examReportExport.copy(
                    selectedSemester = semester,
                    availableExams = cachedExams,
                    selectedExam = cachedExams.firstOrNull(),
                    isLoadingExams = cachedExams.isEmpty(),
                    errorMessage = null,
                    statusMessage = null
                )
            )
        }

        if (cachedExams.isNotEmpty()) return

        viewModelScope.launch {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                if (repository.sessionKey == null && repository.hasSavedCredentials) {
                    attemptBackgroundOcrLogin()
                }
                val fetched = try {
                    repository.getExamsForSemester(semester)
                } catch (_: Exception) {
                    emptyList()
                }
                if (fetched.isNotEmpty()) {
                    repository.saveCachedExamsForSemester(semester.stdSemeId, fetched)
                }
                _uiState.update {
                    it.copy(
                        examReportExport = it.examReportExport.copy(
                            availableExams = fetched,
                            selectedExam = fetched.firstOrNull(),
                            isLoadingExams = false,
                            errorMessage = if (fetched.isEmpty()) "此學期查無可匯出的考試項目（請確認網路或登入狀態）。" else null
                        )
                    )
                }
            }
        }
    }

    fun selectReportExportExam(exam: ExamItem) {
        _uiState.update {
            it.copy(
                examReportExport = it.examReportExport.copy(
                    selectedExam = exam,
                    errorMessage = null
                )
            )
        }
    }

    fun selectReportExportFormat(format: com.example.util.ExamReportFormat) {
        _uiState.update {
            val effectiveCode = if (format == com.example.util.ExamReportFormat.CUSTOM) {
                it.examReportExport.customFormatText.trim()
            } else {
                format.code
            }
            it.copy(
                examReportExport = it.examReportExport.copy(
                    selectedFormat = format,
                    options = it.examReportExport.options.copy(format = effectiveCode),
                    errorMessage = null
                )
            )
        }
    }

    fun updateReportExportCustomFormat(rawText: String) {
        _uiState.update {
            it.copy(
                examReportExport = it.examReportExport.copy(
                    selectedFormat = com.example.util.ExamReportFormat.CUSTOM,
                    customFormatText = rawText,
                    options = it.examReportExport.options.copy(format = rawText.trim()),
                    errorMessage = null
                )
            )
        }
    }

    fun updateReportExportOptions(options: com.example.util.ExamReportRequestOptions) {
        _uiState.update {
            it.copy(
                examReportExport = it.examReportExport.copy(
                    options = options,
                    errorMessage = null
                )
            )
        }
    }

    fun resetReportExportOptions() {
        _uiState.update {
            val currentFmt = it.examReportExport.effectiveFormatCode.ifEmpty { "PDF" }
            it.copy(
                examReportExport = it.examReportExport.copy(
                    options = com.example.util.ExamReportRequestOptions(format = currentFmt),
                    statusMessage = "已重設為預設成績單參數（新格式、班級分析、原來班級、含排名／組距／單科排名）。"
                )
            )
        }
    }

    fun exportExamReport() {
        val exportState = _uiState.value.examReportExport
        if (exportState.isExporting) return

        val semester = exportState.selectedSemester
        val exam = exportState.selectedExam
        if (semester == null || exam == null) {
            _uiState.update {
                it.copy(
                    examReportExport = it.examReportExport.copy(
                        errorMessage = "請先選擇學年度學期與考試項目。"
                    )
                )
            }
            return
        }

        val formatCode = exportState.effectiveFormatCode.trim()
        if (formatCode.isEmpty()) {
            _uiState.update {
                it.copy(
                    examReportExport = it.examReportExport.copy(
                        errorMessage = "請輸入自訂格式代碼（官方支援 CSV、PDF、XLS、DOCX、XML、HTML、RTF）。"
                    )
                )
            }
            return
        }

        val requestOptions = exportState.options.copy(format = formatCode)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    examReportExport = it.examReportExport.copy(
                        isExporting = true,
                        errorMessage = null,
                        statusMessage = "正在連線校務系統匯出 $formatCode 成績單…"
                    )
                )
            }

            val startMs = System.currentTimeMillis()
            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                if (repository.sessionKey == null && repository.hasSavedCredentials) {
                    val reloginOk = attemptBackgroundOcrLogin()
                    if (!reloginOk) {
                        val elapsed = System.currentTimeMillis() - startMs
                        repository.addSystemLog(
                            SystemLogEntry(
                                category = SystemLogCategory.ERROR,
                                severity = SystemLogSeverity.ERROR,
                                title = "匯出成績單自動登入失敗",
                                detail = "前景 OCR 重連校務系統未通過，取消呼叫 A0452R1.action。",
                                durationMs = elapsed
                            )
                        )
                        refreshSystemLogs()
                        _uiState.update {
                            it.copy(
                                examReportExport = it.examReportExport.copy(
                                    isExporting = false,
                                    statusMessage = null,
                                    errorMessage = "校務系統自動重連失敗，請檢查網路連線或重新登入。"
                                )
                            )
                        }
                        return@withOrigin
                    }
                }

                try {
                    val rawResp = repository.downloadExamReport(
                        syear = semester.syear,
                        seme = semester.seme,
                        itemId = exam.itemId,
                        options = requestOptions
                    )
                    val elapsed = System.currentTimeMillis() - startMs

                    if (rawResp == null) {
                        _uiState.update {
                            it.copy(
                                examReportExport = it.examReportExport.copy(
                                    isExporting = false,
                                    statusMessage = null,
                                    errorMessage = "尚未建立校務系統登入 Session，請重新登入後再試。"
                                )
                            )
                        }
                        return@withOrigin
                    }

                    val saved = com.example.util.ExamReportExporter.saveReportToCache(
                        context = getApplication(),
                        syear = semester.syear,
                        seme = semester.seme,
                        examName = exam.examName,
                        requestedFormat = formatCode,
                        response = rawResp
                    )

                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = if (rawResp.isSuccessful && saved.warningMessage == null) {
                                SystemLogSeverity.SUCCESS
                            } else {
                                SystemLogSeverity.WARNING
                            },
                            title = "匯出成績單測試（${semester.syear}-${semester.seme} ${exam.examName} / $formatCode）",
                            detail = "HTTP ${rawResp.httpCode} · ${saved.detectedKindLabel} · ${com.example.util.AppUpdateManager.formatFileSize(saved.sizeBytes)}（不紀錄成績單內文）。",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()

                    _uiState.update {
                        it.copy(
                            examReportExport = it.examReportExport.copy(
                                isExporting = false,
                                statusMessage = if (rawResp.isSuccessful) {
                                    "匯出完成（${saved.suggestedFileName}，${com.example.util.AppUpdateManager.formatFileSize(saved.sizeBytes)}）"
                                } else {
                                    null
                                },
                                errorMessage = if (!rawResp.isSuccessful) {
                                    "伺服器回傳 HTTP ${rawResp.httpCode}，仍已保存原始回傳供下方預覽或分享分析。"
                                } else {
                                    null
                                },
                                lastResult = saved
                            )
                        )
                    }
                } catch (e: Exception) {
                    val elapsed = System.currentTimeMillis() - startMs
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "匯出成績單失敗（$formatCode）",
                            detail = e.message ?: "連線逾時或網路異常",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            examReportExport = it.examReportExport.copy(
                                isExporting = false,
                                statusMessage = null,
                                errorMessage = "匯出失敗：${e.message ?: "網路連線異常，請稍後重試。"}"
                            )
                        )
                    }
                }
            }
        }
    }

    fun clearExportedReportTemp() {
        repository.clearExportedReportCache()
        _uiState.update {
            it.copy(
                examReportExport = it.examReportExport.copy(
                    lastResult = null,
                    statusMessage = "已清除本機暫存的成績單檔案。",
                    errorMessage = null
                )
            )
        }
    }

    // =========================================================================
    // V4.2.0-beta.3: Experimental Midterm Group Distribution Export (A0457R1)
    // =========================================================================

    fun initGroupDistributionSelection() {
        val state = _uiState.value
        val cur = state.groupDistributionExport
        val targetSem = cur.selectedSemester
            ?: state.selectedSemester
            ?: state.semesters.firstOrNull()
            ?: return

        val cachedExams = if (cur.selectedSemester?.stdSemeId == targetSem.stdSemeId && cur.availableExams.isNotEmpty()) {
            cur.availableExams
        } else {
            repository.getCachedExamsForSemester(targetSem.stdSemeId).first.ifEmpty {
                if (state.selectedSemester?.stdSemeId == targetSem.stdSemeId) state.exams else emptyList()
            }
        }
        val targetExam = cur.selectedExam?.takeIf { sel -> cachedExams.any { it.itemId == sel.itemId } }
            ?: state.selectedExam?.takeIf { sel -> cachedExams.any { it.itemId == sel.itemId } }
            ?: cachedExams.firstOrNull()

        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    selectedSemester = targetSem,
                    availableExams = cachedExams,
                    selectedExam = targetExam
                )
            )
        }

        if (cachedExams.isEmpty()) {
            selectGroupDistributionSemester(targetSem)
        }
    }

    fun selectGroupDistributionSemester(semester: SemesterInfo) {
        val cachedExams = repository.getCachedExamsForSemester(semester.stdSemeId).first
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    selectedSemester = semester,
                    availableExams = cachedExams,
                    selectedExam = cachedExams.firstOrNull(),
                    isLoadingExams = cachedExams.isEmpty(),
                    errorMessage = null,
                    statusMessage = null
                )
            )
        }

        if (cachedExams.isNotEmpty()) return

        viewModelScope.launch {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                if (repository.sessionKey == null && repository.hasSavedCredentials) {
                    attemptBackgroundOcrLogin()
                }
                val fetched = try {
                    repository.getExamsForSemester(semester)
                } catch (_: Exception) {
                    emptyList()
                }
                if (fetched.isNotEmpty()) {
                    repository.saveCachedExamsForSemester(semester.stdSemeId, fetched)
                }
                _uiState.update {
                    it.copy(
                        groupDistributionExport = it.groupDistributionExport.copy(
                            availableExams = fetched,
                            selectedExam = fetched.firstOrNull(),
                            isLoadingExams = false,
                            errorMessage = if (fetched.isEmpty()) "此學期查無可匯出的考試項目（請確認網路或登入狀態）。" else null
                        )
                    )
                }
            }
        }
    }

    fun selectGroupDistributionExam(exam: ExamItem) {
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    selectedExam = exam,
                    errorMessage = null
                )
            )
        }
    }

    fun selectGroupDistributionDept(deptCode: String) {
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    selectedDeptCode = deptCode,
                    useCustomDept = false,
                    errorMessage = null
                )
            )
        }
    }

    fun toggleGroupDistributionCustomDept(useCustom: Boolean) {
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    useCustomDept = useCustom,
                    errorMessage = null
                )
            )
        }
    }

    fun updateGroupDistributionCustomDept(rawText: String) {
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    useCustomDept = true,
                    customDeptText = rawText.trim(),
                    errorMessage = null
                )
            )
        }
    }

    fun selectGroupDistributionOptionalFormat(format: com.example.util.ExamReportFormat?) {
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    optionalFormat = format,
                    errorMessage = null
                )
            )
        }
    }

    fun updateGroupDistributionCustomFormat(rawText: String) {
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    optionalFormat = com.example.util.ExamReportFormat.CUSTOM,
                    customFormatText = rawText,
                    errorMessage = null
                )
            )
        }
    }

    fun exportGroupDistributionReport() {
        val distState = _uiState.value.groupDistributionExport
        if (distState.isExporting) return

        val semester = distState.selectedSemester
        val exam = distState.selectedExam
        if (semester == null || exam == null) {
            _uiState.update {
                it.copy(
                    groupDistributionExport = it.groupDistributionExport.copy(
                        errorMessage = "請先選擇學年度學期與考試分項。"
                    )
                )
            }
            return
        }

        val deptCode = distState.effectiveDeptCode
        if (deptCode.isBlank()) {
            _uiState.update {
                it.copy(
                    groupDistributionExport = it.groupDistributionExport.copy(
                        errorMessage = "請選擇類組或輸入自訂類組代碼（預設 0 代表不分類組）。"
                    )
                )
            }
            return
        }

        if (distState.optionalFormat == com.example.util.ExamReportFormat.CUSTOM &&
            distState.customFormatText.trim().isEmpty()
        ) {
            _uiState.update {
                it.copy(
                    groupDistributionExport = it.groupDistributionExport.copy(
                        errorMessage = "請輸入自訂格式代碼，或切換回「預設（不傳 format）」。"
                    )
                )
            }
            return
        }

        val optionalFmt = distState.effectiveOptionalFormatCode
        val requestOptions = com.example.util.GroupDistributionRequestOptions(
            dept = deptCode,
            optionalFormat = optionalFmt
        )
        val formatLabelForFile = optionalFmt ?: "DEFAULT"
        val deptLabel = com.example.util.ExamDeptOption.PRESET_OPTIONS
            .firstOrNull { it.code == deptCode }?.label ?: "dept$deptCode"

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    groupDistributionExport = it.groupDistributionExport.copy(
                        isExporting = true,
                        errorMessage = null,
                        statusMessage = "正在連線校務系統下載段考組距一覽表（$deptLabel）…"
                    )
                )
            }

            val startMs = System.currentTimeMillis()
            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                if (repository.sessionKey == null && repository.hasSavedCredentials) {
                    val reloginOk = attemptBackgroundOcrLogin()
                    if (!reloginOk) {
                        val elapsed = System.currentTimeMillis() - startMs
                        repository.addSystemLog(
                            SystemLogEntry(
                                category = SystemLogCategory.ERROR,
                                severity = SystemLogSeverity.ERROR,
                                title = "下載段考組距自動登入失敗",
                                detail = "前景 OCR 重連校務系統未通過，取消呼叫 A0457R1.action。",
                                durationMs = elapsed
                            )
                        )
                        refreshSystemLogs()
                        _uiState.update {
                            it.copy(
                                groupDistributionExport = it.groupDistributionExport.copy(
                                    isExporting = false,
                                    statusMessage = null,
                                    errorMessage = "校務系統自動重連失敗，請檢查網路連線或重新登入。"
                                )
                            )
                        }
                        return@withOrigin
                    }
                }

                try {
                    val rawResp = repository.downloadGroupDistributionReport(
                        syear = semester.syear,
                        seme = semester.seme,
                        itemId = exam.itemId,
                        options = requestOptions
                    )
                    val elapsed = System.currentTimeMillis() - startMs

                    if (rawResp == null) {
                        _uiState.update {
                            it.copy(
                                groupDistributionExport = it.groupDistributionExport.copy(
                                    isExporting = false,
                                    statusMessage = null,
                                    errorMessage = "尚未建立校務系統登入 Session，請重新登入後再試。"
                                )
                            )
                        }
                        return@withOrigin
                    }

                    val saved = com.example.util.ExamReportExporter.saveReportToCache(
                        context = getApplication(),
                        syear = semester.syear,
                        seme = semester.seme,
                        examName = "${exam.examName}_組距_${deptCode}",
                        requestedFormat = formatLabelForFile,
                        response = rawResp
                    )

                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCHOOL_SYNC,
                            severity = if (rawResp.isSuccessful && saved.warningMessage == null) {
                                SystemLogSeverity.SUCCESS
                            } else {
                                SystemLogSeverity.WARNING
                            },
                            title = "下載段考類組組距（${semester.syear}-${semester.seme} ${exam.examName} / dept=$deptCode）",
                            detail = "HTTP ${rawResp.httpCode} · ${saved.detectedKindLabel} · ${com.example.util.AppUpdateManager.formatFileSize(saved.sizeBytes)}（格式參數：${optionalFmt ?: "未傳送"}，不紀錄內文）。",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()

                    _uiState.update {
                        it.copy(
                            groupDistributionExport = it.groupDistributionExport.copy(
                                isExporting = false,
                                statusMessage = if (rawResp.isSuccessful) {
                                    "下載完成（${saved.suggestedFileName}，${com.example.util.AppUpdateManager.formatFileSize(saved.sizeBytes)}）"
                                } else {
                                    null
                                },
                                errorMessage = if (!rawResp.isSuccessful) {
                                    "伺服器回傳 HTTP ${rawResp.httpCode}，仍已保存原始回傳供下方預覽或分享分析。"
                                } else {
                                    null
                                },
                                lastResult = saved
                            )
                        )
                    }
                } catch (e: Exception) {
                    val elapsed = System.currentTimeMillis() - startMs
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.ERROR,
                            severity = SystemLogSeverity.ERROR,
                            title = "下載段考類組組距失敗（dept=$deptCode）",
                            detail = e.message ?: "連線逾時或網路異常",
                            durationMs = elapsed
                        )
                    )
                    refreshSystemLogs()
                    _uiState.update {
                        it.copy(
                            groupDistributionExport = it.groupDistributionExport.copy(
                                isExporting = false,
                                statusMessage = null,
                                errorMessage = "下載失敗：${e.message ?: "網路連線異常，請稍後重試。"}"
                            )
                        )
                    }
                }
            }
        }
    }

    fun clearGroupDistributionTemp() {
        repository.clearExportedReportCache()
        _uiState.update {
            it.copy(
                groupDistributionExport = it.groupDistributionExport.copy(
                    lastResult = null,
                    statusMessage = "已清除本機暫存的組距報表檔案。",
                    errorMessage = null
                )
            )
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // V4.2.0-beta.4: A0457R1 Midterm School/Group Distribution Auto-Analysis
    // ════════════════════════════════════════════════════════════════════════

    fun setSchoolDistributionSyncMode(mode: SchoolDistributionSyncMode) {
        repository.schoolDistributionSyncMode = mode
        _uiState.update {
            it.copy(
                schoolDistribution = it.schoolDistribution.copy(
                    syncMode = mode,
                    statusMessage = "已更新組距分析同步時機：${mode.title}",
                    errorMessage = null
                )
            )
        }
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.INFO,
            title = "變更段考組距分析同步模式",
            detail = "同步時機已設為「${mode.title}」"
        )
    }

    fun setSchoolDistributionDefaultDept(deptCode: String) {
        val clean = deptCode.trim().ifEmpty { "0" }
        repository.schoolDistributionDefaultDeptCode = clean
        val label = ExamSchoolDistributionSnapshot.resolveDeptLabel(clean)
        _uiState.update {
            it.copy(
                schoolDistribution = it.schoolDistribution.copy(
                    defaultDeptCode = clean,
                    statusMessage = "已設定預設分析類組：$label",
                    errorMessage = null
                )
            )
        }
    }

    fun dismissSchoolDistributionMessage() {
        _uiState.update {
            it.copy(
                schoolDistribution = it.schoolDistribution.copy(
                    statusMessage = null,
                    errorMessage = null
                )
            )
        }
    }

    fun clearSchoolDistributionCache() {
        repository.clearSchoolDistributionCache()
        _uiState.update {
            it.copy(
                schoolDistribution = it.schoolDistribution.copy(
                    currentExamSnapshot = null,
                    cachedSnapshotCount = 0,
                    cachedSnapshots = emptyList(),
                    statusMessage = "已清除所有本機快取的段考校／類組組距分析資料。",
                    errorMessage = null
                )
            )
        }
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.INFO,
            title = "清除段考組距分析快取",
            detail = "已清空本機所有已解析的 A0457R1 段考組距快照。"
        )
    }

    fun analyzeCurrentExamSchoolDistribution(deptCodeOverride: String? = null) {
        val semester = _uiState.value.selectedSemester
        val exam = _uiState.value.selectedExam
        if (semester == null || exam == null) {
            _uiState.update {
                it.copy(
                    schoolDistribution = it.schoolDistribution.copy(
                        errorMessage = "尚未選取學期或段考，請先選擇段考再分析。"
                    )
                )
            }
            return
        }
        val dept = deptCodeOverride?.trim()?.ifEmpty { null }
            ?: repository.schoolDistributionDefaultDeptCode
        analyzeSpecificExamSchoolDistribution(
            semester = semester,
            exam = exam,
            deptCode = dept,
            triggerLabel = "手動單次分析"
        )
    }

    fun analyzeSpecificExamSchoolDistribution(
        semester: SemesterInfo,
        exam: ExamItem,
        deptCode: String,
        triggerLabel: String = "指定段考分析"
    ) {
        if (_uiState.value.schoolDistribution.isAnalyzing) return
        val cleanDept = deptCode.trim().ifEmpty { "0" }
        viewModelScope.launch {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                fetchAndAnalyzeExamSchoolDistributionSuspend(
                    semester = semester,
                    exam = exam,
                    deptCode = cleanDept,
                    triggerLabel = triggerLabel
                )
            }
        }
    }

    private suspend fun fetchAndAnalyzeExamSchoolDistributionSuspend(
        semester: SemesterInfo,
        exam: ExamItem,
        deptCode: String,
        triggerLabel: String
    ) {
        val cleanDept = deptCode.trim().ifEmpty { "0" }
        val deptLabel = ExamSchoolDistributionSnapshot.resolveDeptLabel(cleanDept)
        val examLabel = "${semester.syear}-${semester.seme} ${exam.examName}"

        _uiState.update {
            it.copy(
                schoolDistribution = it.schoolDistribution.copy(
                    isAnalyzing = true,
                    analyzingExamLabel = "$examLabel（$deptLabel）",
                    statusMessage = "正在分析「${exam.examName}」組距（$deptLabel）…",
                    errorMessage = null
                )
            )
        }

        val startMs = System.currentTimeMillis()
        if (repository.sessionKey == null && repository.hasSavedCredentials) {
            val reloginOk = attemptBackgroundOcrLogin()
            if (!reloginOk) {
                val elapsed = System.currentTimeMillis() - startMs
                appendSystemLog(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "段考組距分析自動重連失敗",
                    detail = "觸發：$triggerLabel · 段考：$examLabel",
                    durationMs = elapsed
                )
                _uiState.update {
                    it.copy(
                        schoolDistribution = it.schoolDistribution.copy(
                            isAnalyzing = false,
                            analyzingExamLabel = null,
                            statusMessage = null,
                            errorMessage = "校務系統自動重連失敗，請檢查網路連線或重新登入。"
                        )
                    )
                }
                return
            }
        }

        try {
            val rawResp = repository.downloadGroupDistributionReport(
                syear = semester.syear,
                seme = semester.seme,
                itemId = exam.itemId,
                options = com.example.util.GroupDistributionRequestOptions(
                    dept = cleanDept,
                    optionalFormat = "CSV"
                )
            )
            val elapsed = System.currentTimeMillis() - startMs

            if (rawResp == null) {
                _uiState.update {
                    it.copy(
                        schoolDistribution = it.schoolDistribution.copy(
                            isAnalyzing = false,
                            analyzingExamLabel = null,
                            statusMessage = null,
                            errorMessage = "尚未建立校務系統登入 Session，請重新登入後再試。"
                        )
                    )
                }
                return
            }

            if (!rawResp.isSuccessful) {
                appendSystemLog(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.WARNING,
                    title = "段考組距分析 HTTP ${rawResp.httpCode}",
                    detail = "觸發：$triggerLabel · 類組：$deptLabel · 段考：$examLabel",
                    durationMs = elapsed
                )
                _uiState.update {
                    it.copy(
                        schoolDistribution = it.schoolDistribution.copy(
                            isAnalyzing = false,
                            analyzingExamLabel = null,
                            statusMessage = null,
                            errorMessage = "校務系統回傳 HTTP ${rawResp.httpCode}，暫時無法取得組距 CSV。"
                        )
                    )
                }
                return
            }

            val parsed = withContext(Dispatchers.Default) {
                com.example.util.SchoolDistributionCsvParser.parseBytes(rawResp.bytes)
            }

            when (parsed) {
                is com.example.util.SchoolDistributionParseResult.Error -> {
                    appendSystemLog(
                        category = SystemLogCategory.SCHOOL_SYNC,
                        severity = SystemLogSeverity.WARNING,
                        title = "段考組距 CSV 解析未取得資料",
                        detail = "觸發：$triggerLabel · 類組：$deptLabel · 段考：$examLabel · ${parsed.message}",
                        durationMs = elapsed
                    )
                    _uiState.update {
                        it.copy(
                            schoolDistribution = it.schoolDistribution.copy(
                                isAnalyzing = false,
                                analyzingExamLabel = null,
                                statusMessage = null,
                                errorMessage = parsed.message
                            )
                        )
                    }
                }
                is com.example.util.SchoolDistributionParseResult.Success -> {
                    val snapshot = ExamSchoolDistributionSnapshot(
                        stdSemeId = semester.stdSemeId,
                        itemId = exam.itemId,
                        syear = semester.syear,
                        seme = semester.seme,
                        examName = exam.examName,
                        deptCode = cleanDept,
                        deptLabel = deptLabel,
                        reportTitle = parsed.reportTitle,
                        fetchedAtMillis = System.currentTimeMillis(),
                        subjects = parsed.subjects
                    )
                    repository.saveSchoolDistributionSnapshot(snapshot)
                    val allSnapshots = repository.listSchoolDistributionSnapshots()

                    appendSystemLog(
                        category = SystemLogCategory.SCHOOL_SYNC,
                        severity = SystemLogSeverity.SUCCESS,
                        title = "完成段考組距分析（${exam.examName}）",
                        detail = "觸發：$triggerLabel · 類組：$deptLabel · 解析科目數：${parsed.subjects.size} · 原始大小 ${rawResp.bytes.size} bytes",
                        durationMs = elapsed
                    )

                    _uiState.update { state ->
                        val isCurrentExam = state.selectedSemester?.stdSemeId == semester.stdSemeId &&
                            state.selectedExam?.itemId == exam.itemId
                        state.copy(
                            schoolDistribution = state.schoolDistribution.copy(
                                currentExamSnapshot = if (isCurrentExam) snapshot else state.schoolDistribution.currentExamSnapshot,
                                isAnalyzing = false,
                                analyzingExamLabel = null,
                                statusMessage = "已完成「${exam.examName}」組距分析（$deptLabel，共 ${parsed.subjects.size} 科）",
                                errorMessage = null,
                                cachedSnapshotCount = allSnapshots.size,
                                cachedSnapshots = allSnapshots
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startMs
            appendSystemLog(
                category = SystemLogCategory.ERROR,
                severity = SystemLogSeverity.ERROR,
                title = "段考組距分析連線異常",
                detail = "觸發：$triggerLabel · 類組：$deptLabel · ${e.message ?: "連線逾時或網路異常"}",
                durationMs = elapsed
            )
            _uiState.update {
                it.copy(
                    schoolDistribution = it.schoolDistribution.copy(
                        isAnalyzing = false,
                        analyzingExamLabel = null,
                        statusMessage = null,
                        errorMessage = "分析失敗：${e.message ?: "網路連線異常，請稍後重試。"}"
                    )
                )
            }
        }
    }

    fun setSchoolDistributionEnabled(enabled: Boolean) {
        repository.schoolDistributionEnabled = true
        _uiState.update {
            it.copy(
                schoolDistribution = it.schoolDistribution.copy(
                    isEnabled = true,
                    errorMessage = null
                )
            )
        }
    }

    // ════════════════════════════════════════════════════════════════════════
    // A0452R1 Midterm Exam Transcript Subject Rank Analysis
    // ════════════════════════════════════════════════════════════════════════

    fun setSubjectRankEnabled(enabled: Boolean) {
        repository.subjectRankEnabled = true
        _uiState.update {
            it.copy(
                subjectRank = it.subjectRank.copy(
                    isEnabled = true,
                    errorMessage = null
                )
            )
        }
    }

    fun setSubjectRankSyncMode(mode: SchoolDistributionSyncMode) {
        repository.subjectRankSyncMode = mode
        _uiState.update {
            it.copy(
                subjectRank = it.subjectRank.copy(
                    syncMode = mode,
                    statusMessage = "已更新單科排名同步時機：${mode.title}",
                    errorMessage = null
                )
            )
        }
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.INFO,
            title = "變更段考單科排名分析同步模式",
            detail = "同步時機已設為「${mode.title}」"
        )
    }

    fun updateSubjectRankRequestOptions(options: com.example.util.ExamReportRequestOptions) {
        val sanitized = options.copy(format = "CSV")
        repository.subjectRankRequestOptions = sanitized
        _uiState.update {
            it.copy(
                subjectRank = it.subjectRank.copy(
                    requestOptions = sanitized,
                    errorMessage = null
                )
            )
        }
    }

    fun resetSubjectRankRequestOptions() {
        repository.resetSubjectRankRequestOptions()
        val defaults = SubjectRankDefaults.defaultRequestOptions()
        _uiState.update {
            it.copy(
                subjectRank = it.subjectRank.copy(
                    requestOptions = defaults,
                    statusMessage = "已重設為預設單科排名報表參數（新格式・班級分析・原來班級・單科排名）。",
                    errorMessage = null
                )
            )
        }
    }

    fun dismissSubjectRankMessage() {
        _uiState.update {
            it.copy(
                subjectRank = it.subjectRank.copy(
                    statusMessage = null,
                    errorMessage = null
                )
            )
        }
    }

    fun clearSubjectRankCache() {
        repository.clearSubjectRankCache()
        _uiState.update {
            it.copy(
                subjectRank = it.subjectRank.copy(
                    currentExamSnapshot = null,
                    cachedSnapshotCount = 0,
                    cachedSnapshots = emptyList(),
                    statusMessage = "已清除所有本機快取的段考單科排名分析資料。",
                    errorMessage = null
                )
            )
        }
        appendSystemLog(
            category = SystemLogCategory.SCHOOL_SYNC,
            severity = SystemLogSeverity.INFO,
            title = "清除段考單科排名快取",
            detail = "已清空本機所有已解析的 A0452R1 段考單科排名快照。"
        )
    }

    fun analyzeCurrentExamSubjectRank() {
        val semester = _uiState.value.selectedSemester
        val exam = _uiState.value.selectedExam
        if (semester == null || exam == null) {
            _uiState.update {
                it.copy(
                    subjectRank = it.subjectRank.copy(
                        errorMessage = "尚未選取學期或段考，請先選擇段考再分析。"
                    )
                )
            }
            return
        }
        analyzeSpecificExamSubjectRank(
            semester = semester,
            exam = exam,
            triggerLabel = "手動單次分析"
        )
    }

    fun analyzeSpecificExamSubjectRank(
        semester: SemesterInfo,
        exam: ExamItem,
        triggerLabel: String = "指定段考分析"
    ) {
        if (_uiState.value.subjectRank.isAnalyzing) return
        viewModelScope.launch {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
                fetchAndAnalyzeExamSubjectRankSuspend(
                    semester = semester,
                    exam = exam,
                    triggerLabel = triggerLabel
                )
            }
        }
    }

    private suspend fun fetchAndAnalyzeExamSubjectRankSuspend(
        semester: SemesterInfo,
        exam: ExamItem,
        triggerLabel: String
    ) {
        val opts = repository.subjectRankRequestOptions.copy(format = "CSV")
        val statLabel = SubjectRankDefaults.resolveStatRankLabel(opts.stat)
        val examLabel = "${semester.syear}-${semester.seme} ${exam.examName}"

        _uiState.update {
            it.copy(
                subjectRank = it.subjectRank.copy(
                    isAnalyzing = true,
                    analyzingExamLabel = "$examLabel（$statLabel）",
                    statusMessage = "正在分析「${exam.examName}」$statLabel…",
                    errorMessage = null
                )
            )
        }

        val startMs = System.currentTimeMillis()
        if (repository.sessionKey == null && repository.hasSavedCredentials) {
            val reloginOk = attemptBackgroundOcrLogin()
            if (!reloginOk) {
                val elapsed = System.currentTimeMillis() - startMs
                appendSystemLog(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "段考單科排名自動重連失敗",
                    detail = "觸發：$triggerLabel · 段考：$examLabel",
                    durationMs = elapsed
                )
                _uiState.update {
                    it.copy(
                        subjectRank = it.subjectRank.copy(
                            isAnalyzing = false,
                            analyzingExamLabel = null,
                            statusMessage = null,
                            errorMessage = "校務系統自動重連失敗，請檢查網路連線或重新登入。"
                        )
                    )
                }
                return
            }
        }

        try {
            val rawResp = repository.downloadExamReport(
                syear = semester.syear,
                seme = semester.seme,
                itemId = exam.itemId,
                options = opts
            )
            val elapsed = System.currentTimeMillis() - startMs

            if (rawResp == null) {
                _uiState.update {
                    it.copy(
                        subjectRank = it.subjectRank.copy(
                            isAnalyzing = false,
                            analyzingExamLabel = null,
                            statusMessage = null,
                            errorMessage = "尚未建立校務系統登入 Session，請重新登入後再試。"
                        )
                    )
                }
                return
            }

            if (!rawResp.isSuccessful) {
                appendSystemLog(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.WARNING,
                    title = "段考單科排名分析 HTTP ${rawResp.httpCode}",
                    detail = "觸發：$triggerLabel · 模式：$statLabel · 段考：$examLabel",
                    durationMs = elapsed
                )
                _uiState.update {
                    it.copy(
                        subjectRank = it.subjectRank.copy(
                            isAnalyzing = false,
                            analyzingExamLabel = null,
                            statusMessage = null,
                            errorMessage = "校務系統回傳 HTTP ${rawResp.httpCode}，暫時無法取得成績單 CSV。"
                        )
                    )
                }
                return
            }

            val parsed = withContext(Dispatchers.Default) {
                com.example.util.SubjectRankCsvParser.parseBytes(rawResp.bytes)
            }

            when (parsed) {
                is com.example.util.SubjectRankParseResult.Error -> {
                    appendSystemLog(
                        category = SystemLogCategory.SCHOOL_SYNC,
                        severity = SystemLogSeverity.WARNING,
                        title = "段考成績單 CSV 解析未取得單科排名",
                        detail = "觸發：$triggerLabel · 模式：$statLabel · 段考：$examLabel · ${parsed.message}",
                        durationMs = elapsed
                    )
                    _uiState.update {
                        it.copy(
                            subjectRank = it.subjectRank.copy(
                                isAnalyzing = false,
                                analyzingExamLabel = null,
                                statusMessage = null,
                                errorMessage = parsed.message
                            )
                        )
                    }
                }
                is com.example.util.SubjectRankParseResult.Success -> {
                    val snapshot = ExamSubjectRankSnapshot(
                        stdSemeId = semester.stdSemeId,
                        itemId = exam.itemId,
                        syear = semester.syear,
                        seme = semester.seme,
                        examName = exam.examName,
                        statCode = opts.stat,
                        statLabel = statLabel,
                        optCode = opts.opt,
                        clsTypeCode = opts.clsType,
                        reportTitle = parsed.reportTitle,
                        fetchedAtMillis = System.currentTimeMillis(),
                        subjects = parsed.subjects
                    )
                    repository.saveSubjectRankSnapshot(snapshot)
                    val allSnapshots = repository.listSubjectRankSnapshots()

                    appendSystemLog(
                        category = SystemLogCategory.SCHOOL_SYNC,
                        severity = SystemLogSeverity.SUCCESS,
                        title = "完成段考單科排名分析（${exam.examName}）",
                        detail = "觸發：$triggerLabel · 模式：$statLabel · 解析科目數：${parsed.subjects.size} · 原始大小 ${rawResp.bytes.size} bytes",
                        durationMs = elapsed
                    )

                    _uiState.update { state ->
                        val isCurrentExam = state.selectedSemester?.stdSemeId == semester.stdSemeId &&
                            state.selectedExam?.itemId == exam.itemId
                        state.copy(
                            subjectRank = state.subjectRank.copy(
                                currentExamSnapshot = if (isCurrentExam) snapshot else state.subjectRank.currentExamSnapshot,
                                isAnalyzing = false,
                                analyzingExamLabel = null,
                                statusMessage = "已完成「${exam.examName}」$statLabel（共 ${parsed.subjects.size} 科）",
                                errorMessage = null,
                                cachedSnapshotCount = allSnapshots.size,
                                cachedSnapshots = allSnapshots
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startMs
            appendSystemLog(
                category = SystemLogCategory.ERROR,
                severity = SystemLogSeverity.ERROR,
                title = "段考單科排名分析連線異常",
                detail = "觸發：$triggerLabel · 模式：$statLabel · ${e.message ?: "連線逾時或網路異常"}",
                durationMs = elapsed
            )
            _uiState.update {
                it.copy(
                    subjectRank = it.subjectRank.copy(
                        isAnalyzing = false,
                        analyzingExamLabel = null,
                        statusMessage = null,
                        errorMessage = "分析失敗：${e.message ?: "網路連線異常，請稍後重試。"}"
                    )
                )
            }
        }
    }
}
