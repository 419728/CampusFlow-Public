package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import androidx.work.*
import com.example.data.model.*
import com.example.data.remote.JuYaoApiService
import com.example.util.BlockedBackgroundTrafficException
import com.example.util.ICalParser
import com.example.util.NetworkTrafficGuard
import com.example.worker.CalendarReminderWorker
import com.example.worker.CalendarSyncWorker
import com.example.worker.MorningCourseWorker
import com.example.worker.ScoreCheckWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class ScoreRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("school_system_prefs", Context.MODE_PRIVATE)
    private val securePrefs = SecurePreferencesHelper(appContext)
    val updateDocsStore = AppUpdateDocsStore(prefs)
    val schoolDistributionStore = SchoolDistributionStore(prefs)
    val subjectRankStore = SubjectRankStore(prefs)
    private val icalStore = ICalSubscriptionStore(prefs)

    init {
        // Automatically migrate any legacy plaintext passwords to encrypted storage
        securePrefs.migrateLegacyPlaintext(prefs)
        migrateLegacyScanLogsIfNeeded()
        NetworkTrafficGuard.bind(appContext) { entry ->
            addSystemLog(entry)
        }
    }

    val isSecureStorageAvailable: Boolean
        get() = securePrefs.isSecureStorageAvailable

    var currentSchool: SupportedSchool
        get() = SupportedSchool.findByCode(schoolCode)
        set(value) {
            schoolCode = value.code
            baseUrl = value.baseUrl
        }

    var baseUrl: String
        get() {
            val stored = prefs.getString("base_url", "https://tchs.mlife.org.tw") ?: "https://tchs.mlife.org.tw"
            return if (stored.contains("mlife.org.tw") && !stored.contains("tchs.mlife.org.tw")) {
                "https://tchs.mlife.org.tw"
            } else stored
        }
        set(value) {
            val clean = if (value.contains("mlife.org.tw") && !value.contains("tchs.mlife.org.tw")) {
                "https://tchs.mlife.org.tw"
            } else value
            prefs.edit().putString("base_url", clean).apply()
            apiService.baseUrl = clean
        }

    var schoolCode: String
        get() = prefs.getString("sch_no", "193302") ?: "193302"
        set(value) {
            prefs.edit().putString("sch_no", value).apply()
            apiService.schoolCode = value
        }

    companion object {
        const val SEVEN_DAYS_MILLIS = 7 * 86_400_000L
        private const val MAX_SYSTEM_LOGS = 250
        private val systemLogLock = Any()
    }

    var savedStudentId: String
        get() = securePrefs.savedStudentId.ifBlank { prefs.getString("saved_student_id", "") ?: "" }
        set(value) {
            securePrefs.savedStudentId = value
            prefs.edit().remove("saved_student_id").apply()
        }

    var rememberStudentId: Boolean
        get() = prefs.getBoolean("remember_student_id", true)
        set(value) = prefs.edit().putBoolean("remember_student_id", value).apply()

    var savedPassword: String
        get() = securePrefs.savedPassword
        set(value) {
            securePrefs.savedPassword = value
        }

    var rememberPassword: Boolean
        get() = prefs.getBoolean("remember_password", true)
        set(value) = prefs.edit().putBoolean("remember_password", value).apply()

    var biometricAutoLoginEnabled: Boolean
        get() = securePrefs.isBiometricAutoLoginEnabled
        set(value) {
            securePrefs.isBiometricAutoLoginEnabled = value
        }

    var currentSessionPassword: String = ""
        private set

    var cacheDurationDays: Int
        get() = prefs.getInt("cache_duration_days", 7)
        set(value) = prefs.edit().putInt("cache_duration_days", value).apply()

    /**
     * Strict background traffic control: defaults to FALSE so opening the app never silently
     * triggers background login/score network traffic unless explicitly enabled by user.
     */
    var autoRefreshExpiredDataEnabled: Boolean
        get() = prefs.getBoolean("auto_refresh_expired_data_enabled", false)
        set(value) = prefs.edit().putBoolean("auto_refresh_expired_data_enabled", value).apply()

    var lastStartupGuardLogTimestamp: Long
        get() = prefs.getLong("last_startup_guard_log_timestamp", 0L)
        set(value) = prefs.edit().putLong("last_startup_guard_log_timestamp", value).apply()

    var biometricVerifyIntervalDays: Int
        get() = prefs.getInt("biometric_verify_interval_days", 7)
        set(value) = prefs.edit().putInt("biometric_verify_interval_days", value).apply()

    var lastDataSyncTimestamp: Long
        get() = prefs.getLong("last_data_sync_timestamp", 0L)
        set(value) = prefs.edit().putLong("last_data_sync_timestamp", value).apply()

    var lastBiometricVerifyTimestamp: Long
        get() = prefs.getLong("last_biometric_verify_timestamp", 0L)
        set(value) = prefs.edit().putLong("last_biometric_verify_timestamp", value).apply()

    fun isBiometricLockRequired(currentTimeMillis: Long = System.currentTimeMillis()): Boolean {
        if (!hasSavedCredentials) return false
        if (biometricVerifyIntervalDays == -1) return false // 永不驗證
        if (biometricVerifyIntervalDays == 0) return true  // 每次開啟
        if (lastBiometricVerifyTimestamp == 0L) return true
        val intervalMillis = biometricVerifyIntervalDays * 86_400_000L
        return (currentTimeMillis - lastBiometricVerifyTimestamp) >= intervalMillis
    }

    fun isDataExpired(currentTimeMillis: Long = System.currentTimeMillis()): Boolean {
        if (cacheDurationDays == -1) return false // 僅手動更新，永不過期
        if (lastDataSyncTimestamp == 0L) return true
        val durationMillis = cacheDurationDays * 86_400_000L
        return (currentTimeMillis - lastDataSyncTimestamp) >= durationMillis
    }

    fun markBiometricVerified() {
        lastBiometricVerifyTimestamp = System.currentTimeMillis()
    }

    fun markDataSynced() {
        lastDataSyncTimestamp = System.currentTimeMillis()
    }

    fun syncCurrentPassword(password: String, studentId: String? = null) {
        if (password.isNotBlank()) {
            savedPassword = password
            rememberPassword = true
            currentSessionPassword = password
        }
        val sId = studentId ?: currentStudent?.studentId ?: savedStudentId
        if (sId.isNotBlank()) {
            savedStudentId = sId
            rememberStudentId = true
        }
        markBiometricVerified()
    }

    fun overwriteSavedPassword(newPassword: String, studentId: String? = null) {
        val clean = newPassword.trim()
        if (clean.isBlank()) return
        val changed = clean != savedPassword
        syncCurrentPassword(clean, studentId)
        consecutiveScanFailures = 0
        if (changed) {
            sessionKey = null
            apiService.clearCookies()
        }
    }

    suspend fun verifyAndUpdatePasswordOnline(
        studentId: String,
        newPassword: String
    ): LoginResult {
        val cleanId = studentId.trim()
        val cleanPwd = newPassword.trim()
        if (cleanId.isBlank() || cleanPwd.isBlank()) {
            return LoginResult.Error("學號或密碼不可為空白", LoginErrorType.WRONG_PASSWORD_OR_ACCOUNT)
        }
        var lastResult: LoginResult = LoginResult.Error("驗證碼辨識失敗，請重試", LoginErrorType.WRONG_VALIDATE_CODE)
        for (attempt in 1..2) {
            val formToken = getFormToken()
            val (codeInfo, bitmap) = try {
                getValidatePic()
            } catch (e: Exception) {
                return LoginResult.Error(
                    e.localizedMessage ?: "無法取得校務系統驗證碼",
                    LoginErrorType.REMOTE_SERVER_ERROR
                )
            }
            val ocrCode = com.example.util.CaptchaRecognizer.recognize(bitmap).orEmpty()
            if (ocrCode.length != 4) {
                lastResult = LoginResult.Error("自動驗證碼辨識失敗，請稍後再試", LoginErrorType.WRONG_VALIDATE_CODE)
                continue
            }
            val payload = LoginPayload(
                loginId = cleanId,
                password = cleanPwd,
                validateCode = ocrCode,
                validateSrc = codeInfo.pictureSrc,
                schNo = schoolCode,
                formToken = formToken
            )
            val result = login(payload)
            if (result is LoginResult.Success) {
                consecutiveScanFailures = 0
                return result
            }
            lastResult = result
            if (result is LoginResult.Error && result.errorType != LoginErrorType.WRONG_VALIDATE_CODE) {
                return result
            }
        }
        return lastResult
    }

    fun clearSavedCredentials() {
        savedPassword = ""
        savedStudentId = ""
        rememberPassword = false
        currentSessionPassword = ""
        lastBiometricVerifyTimestamp = 0L
        lastDataSyncTimestamp = 0L
        securePrefs.clearAllSecureData()
    }

    val hasSavedCredentials: Boolean
        get() = savedStudentId.isNotBlank() && savedPassword.isNotBlank()

    val apiService = JuYaoApiService(baseUrl, schoolCode)

    var sessionKey: String? = null
        private set

    var themeMode: AppThemeMode
        get() {
            val name = prefs.getString("app_theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
            return try {
                AppThemeMode.valueOf(name)
            } catch (_: Exception) {
                AppThemeMode.SYSTEM
            }
        }
        set(value) {
            prefs.edit().putString("app_theme_mode", value.name).apply()
        }

    var isScoreNotificationEnabled: Boolean
        get() = prefs.getBoolean("score_notification_enabled", false)
        set(value) {
            prefs.edit().putBoolean("score_notification_enabled", value).apply()
            if (value && scanWindowStartTimestamp == 0L) {
                scanWindowStartTimestamp = System.currentTimeMillis()
            }
        }

    var scanDurationDays: Int
        get() = prefs.getInt("scan_duration_days", 3)
        set(value) = prefs.edit().putInt("scan_duration_days", value.coerceIn(1, 7)).apply()

    var scanFrequencyHours: Int
        get() = prefs.getInt("scan_frequency_hours", 4)
        set(value) = prefs.edit().putInt("scan_frequency_hours", value.coerceIn(4, 24)).apply()

    var scanWindowStartTimestamp: Long
        get() = prefs.getLong("scan_window_start_time", 0L)
        set(value) = prefs.edit().putLong("scan_window_start_time", value).apply()

    var lastScanTimestamp: Long
        get() = prefs.getLong("last_scan_timestamp", 0L)
        set(value) = prefs.edit().putLong("last_scan_timestamp", value).apply()

    var consecutiveScanFailures: Int
        get() = prefs.getInt("consecutive_scan_failures", 0)
        set(value) = prefs.edit().putInt("consecutive_scan_failures", value).apply()

    var targetMonitoredExamId: String
        get() = prefs.getString("target_monitored_exam_id", "") ?: ""
        set(value) = prefs.edit().putString("target_monitored_exam_id", value.trim()).apply()

    var targetMonitoredExamName: String
        get() = prefs.getString("target_monitored_exam_name", "") ?: ""
        set(value) = prefs.edit().putString("target_monitored_exam_name", value.trim()).apply()

    var targetMonitoredExamOrder: Int
        get() = prefs.getInt("target_monitored_exam_order", TargetExamOrder.LATEST.orderIndex)
        set(value) = prefs.edit().putInt("target_monitored_exam_order", value.coerceIn(0, 3)).apply()

    fun getEffectiveTargetExamDisplayLabel(): String {
        val explicitName = targetMonitoredExamName.trim()
        if (explicitName.isNotBlank()) return explicitName
        return TargetExamOrder.fromOrder(targetMonitoredExamOrder).label
    }

    fun getBaselineScoresForExam(stdSemeId: String, itemId: String): Map<String, String> {
        val prefKey = "exam_baseline_scores_${stdSemeId}_${itemId}"
        val json = prefs.getString(prefKey, "") ?: ""
        if (json.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(json)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k, "")
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveBaselineScoresForExam(stdSemeId: String, itemId: String, scores: Map<String, String>) {
        val prefKey = "exam_baseline_scores_${stdSemeId}_${itemId}"
        try {
            val obj = JSONObject()
            for ((k, v) in scores) {
                obj.put(k, v)
            }
            prefs.edit().putString(prefKey, obj.toString()).apply()
        } catch (_: Exception) {}
    }

    var scanMonitoringMode: ScanMonitoringMode
        get() {
            val name = prefs.getString("scan_monitoring_mode", ScanMonitoringMode.AUTO_SEMESTER_ITEMS.name)
            return try {
                ScanMonitoringMode.valueOf(name ?: ScanMonitoringMode.AUTO_SEMESTER_ITEMS.name)
            } catch (_: Exception) {
                ScanMonitoringMode.AUTO_SEMESTER_ITEMS
            }
        }
        set(value) = prefs.edit().putString("scan_monitoring_mode", value.name).apply()

    fun getExamScheduleConfig(): ExamScheduleConfig {
        val json = prefs.getString("exam_schedule_config_json", "") ?: ""
        if (json.isBlank()) return ExamScheduleConfig()
        return try {
            val obj = JSONObject(json)
            val exam1 = obj.optJSONObject("exam1")
            val exam2 = obj.optJSONObject("exam2")
            val exam3 = obj.optJSONObject("exam3")
            ExamScheduleConfig(
                exam1 = ExamScheduleItem(
                    id = 1,
                    name = exam1?.optString("name", "第一次期中考") ?: "第一次期中考",
                    dateString = exam1?.optString("dateString", "") ?: ""
                ),
                exam2 = ExamScheduleItem(
                    id = 2,
                    name = exam2?.optString("name", "第二次期中考") ?: "第二次期中考",
                    dateString = exam2?.optString("dateString", "") ?: ""
                ),
                exam3 = ExamScheduleItem(
                    id = 3,
                    name = exam3?.optString("name", "期末考") ?: "期末考",
                    dateString = exam3?.optString("dateString", "") ?: ""
                )
            )
        } catch (_: Exception) {
            ExamScheduleConfig()
        }
    }

    fun setExamScheduleConfig(config: ExamScheduleConfig) {
        try {
            val obj = JSONObject()
            val o1 = JSONObject().apply {
                put("name", config.exam1.name)
                put("dateString", config.exam1.dateString)
            }
            val o2 = JSONObject().apply {
                put("name", config.exam2.name)
                put("dateString", config.exam2.dateString)
            }
            val o3 = JSONObject().apply {
                put("name", config.exam3.name)
                put("dateString", config.exam3.dateString)
            }
            obj.put("exam1", o1)
            obj.put("exam2", o2)
            obj.put("exam3", o3)
            prefs.edit().putString("exam_schedule_config_json", obj.toString()).apply()
        } catch (_: Exception) {}
    }

    /**
     * Checks if current time falls within any exam's monitoring window (exam date to exam date + scanDurationDays).
     */
    fun isCurrentlyInExamMonitoringWindow(currentTimeMillis: Long = System.currentTimeMillis()): Pair<Boolean, String> {
        val targetLabel = getEffectiveTargetExamDisplayLabel()
        if (scanMonitoringMode == ScanMonitoringMode.AUTO_SEMESTER_ITEMS) {
            return Pair(true, "自動監控目標：【$targetLabel】")
        }

        val config = getExamScheduleConfig()
        val items = config.toList().filter { it.dateString.isNotBlank() }
        if (items.isEmpty()) {
            return Pair(false, "尚未設定任何段考日期，背景處於安全休眠狀態")
        }

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }
        val durationMillis = scanDurationDays * 86_400_000L

        for (exam in items) {
            try {
                val parsedDate = sdf.parse(exam.dateString) ?: continue
                val examStartMillis = parsedDate.time
                val examEndMillis = examStartMillis + durationMillis + 86_400_000L - 1000L
                if (currentTimeMillis in examStartMillis..examEndMillis) {
                    return Pair(true, "目前處於「${exam.name}」監測期間 (設定日: ${exam.dateString})")
                }
            } catch (_: Exception) {}
        }

        return Pair(false, "非段考監控期間 (自訂段考後${scanDurationDays}天內)，處於安全休眠中")
    }

    var cachedSemesterGradesJson: String
        get() = prefs.getString("cached_semester_grades_json", "") ?: ""
        set(value) = prefs.edit().putString("cached_semester_grades_json", value).apply()

    var cachedRewardsJson: String
        get() = prefs.getString("cached_rewards_json", "") ?: ""
        set(value) = prefs.edit().putString("cached_rewards_json", value).apply()

    var cachedAbsencesJson: String
        get() = prefs.getString("cached_absences_json", "") ?: ""
        set(value) = prefs.edit().putString("cached_absences_json", value).apply()

    fun saveCachedStudentInfo(info: StudentInfo) {
        try {
            val obj = JSONObject().apply {
                put("studentId", info.studentId)
                put("childId", info.childId)
                put("name", info.name)
                put("seatNumber", info.seatNumber)
                put("classNumber", info.classNumber)
                put("schoolCode", info.schoolCode)
                put("schoolName", info.schoolName)
            }
            prefs.edit().putString("cached_student_info_json", obj.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getCachedStudentInfo(): StudentInfo? {
        val json = prefs.getString("cached_student_info_json", "") ?: ""
        if (json.isBlank()) return null
        return try {
            val obj = JSONObject(json)
            StudentInfo(
                studentId = obj.optString("studentId", ""),
                childId = obj.optString("childId", ""),
                name = obj.optString("name", ""),
                seatNumber = obj.optString("seatNumber", ""),
                classNumber = obj.optString("classNumber", ""),
                schoolCode = obj.optString("schoolCode", schoolCode),
                schoolName = obj.optString("schoolName", currentSchool.fullName)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveCachedSemesters(semesters: List<SemesterInfo>, selectedId: String? = null) {
        try {
            val arr = JSONArray()
            for (s in semesters) {
                val obj = JSONObject().apply {
                    put("stdSemeId", s.stdSemeId)
                    put("syear", s.syear)
                    put("seme", s.seme)
                    put("grade", s.grade)
                }
                arr.put(obj)
            }
            val editor = prefs.edit().putString("cached_semesters_json", arr.toString())
            if (selectedId != null) {
                editor.putString("cached_selected_semester_id", selectedId)
            }
            editor.apply()
        } catch (_: Exception) {}
    }

    fun getCachedSemesters(): Pair<List<SemesterInfo>, String?> {
        val json = prefs.getString("cached_semesters_json", "") ?: ""
        val selectedId = prefs.getString("cached_selected_semester_id", null)
        if (json.isBlank()) return Pair(emptyList(), null)
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<SemesterInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    SemesterInfo(
                        stdSemeId = obj.optString("stdSemeId", ""),
                        syear = obj.optInt("syear", 0),
                        seme = obj.optInt("seme", 0),
                        grade = obj.optInt("grade", 0)
                    )
                )
            }
            Pair(list, selectedId)
        } catch (_: Exception) {
            Pair(emptyList(), null)
        }
    }

    fun saveCachedExamsForSemester(stdSemeId: String, exams: List<ExamItem>, selectedExamId: String? = null) {
        try {
            val allMapJson = prefs.getString("cached_exams_map_json", "{}") ?: "{}"
            val rootObj = JSONObject(allMapJson)
            val arr = JSONArray()
            for (e in exams) {
                val obj = JSONObject().apply {
                    put("itemId", e.itemId)
                    put("year", e.year)
                    put("semester", e.semester)
                    put("examName", e.examName)
                }
                arr.put(obj)
            }
            rootObj.put(stdSemeId, arr)
            val editor = prefs.edit().putString("cached_exams_map_json", rootObj.toString())
            if (selectedExamId != null) {
                editor.putString("cached_selected_exam_id_${stdSemeId}", selectedExamId)
            }
            editor.apply()
        } catch (_: Exception) {}
    }

    fun getCachedExamsForSemester(stdSemeId: String): Pair<List<ExamItem>, String?> {
        val allMapJson = prefs.getString("cached_exams_map_json", "{}") ?: "{}"
        val selectedId = prefs.getString("cached_selected_exam_id_${stdSemeId}", null)
        return try {
            val rootObj = JSONObject(allMapJson)
            val arr = rootObj.optJSONArray(stdSemeId) ?: return Pair(emptyList(), null)
            val list = mutableListOf<ExamItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ExamItem(
                        itemId = obj.optString("itemId", ""),
                        year = obj.optInt("year", 0),
                        semester = obj.optInt("semester", 0),
                        examName = obj.optString("examName", "")
                    )
                )
            }
            Pair(list, selectedId)
        } catch (_: Exception) {
            Pair(emptyList(), null)
        }
    }

    fun saveCachedExamDetails(stdSemeId: String, data: FullExamData) {
        try {
            val key = "${stdSemeId}_${data.exam.itemId}"
            val allMapJson = prefs.getString("cached_exam_details_map_json", "{}") ?: "{}"
            val rootObj = JSONObject(allMapJson)

            val examObj = JSONObject().apply {
                put("itemId", data.exam.itemId)
                put("year", data.exam.year)
                put("semester", data.exam.semester)
                put("examName", data.exam.examName)
            }

            val statsObj = JSONObject().apply {
                put("classRank", data.stats.classRank)
                put("classCount", data.stats.classCount)
                put("groupRank", data.stats.groupRank)
                put("groupCount", data.stats.groupCount)
                put("allRank", data.stats.allRank)
                put("allCount", data.stats.allCount)
                put("scoreSum", data.stats.scoreSum)
                put("average", data.stats.average)
            }

            val subjsArr = JSONArray()
            for (s in data.subjects) {
                val sObj = JSONObject().apply {
                    put("subject", s.subject)
                    put("examName", s.examName)
                    put("score", s.score)
                    put("classAverage", s.classAverage)
                    put("isParticipated", s.isParticipated)
                    put("credits", s.credits)
                    if (s.detailStat != null) {
                        val ds = s.detailStat
                        put("classHighMark", ds.classHighMark)
                        put("passRate", ds.passRate)
                        put("standardDeviation", ds.standardDeviation)
                        put("percentileRank", ds.percentileRank)
                        val distObj = JSONObject().apply {
                            put("t95", ds.distribution.t95)
                            put("t90", ds.distribution.t90)
                            put("t85", ds.distribution.t85)
                            put("t80", ds.distribution.t80)
                            put("t75", ds.distribution.t75)
                            put("t70", ds.distribution.t70)
                            put("t65", ds.distribution.t65)
                            put("t60", ds.distribution.t60)
                            put("t55", ds.distribution.t55)
                            put("t50", ds.distribution.t50)
                            put("t45", ds.distribution.t45)
                            put("t40", ds.distribution.t40)
                            put("t35", ds.distribution.t35)
                            put("t30", ds.distribution.t30)
                            put("t25", ds.distribution.t25)
                            put("t20", ds.distribution.t20)
                            put("t0", ds.distribution.t0)
                        }
                        put("distribution", distObj)
                    }
                }
                subjsArr.put(sObj)
            }

            val entryObj = JSONObject().apply {
                put("exam", examObj)
                put("stats", statsObj)
                put("subjects", subjsArr)
            }

            rootObj.put(key, entryObj)
            prefs.edit()
                .putString("cached_exam_details_map_json", rootObj.toString())
                .putString("latest_cached_exam_key", key)
                .apply()

            // Maintain per-exam baseline scores for accurate background worker diff
            val scoreMap = data.subjects.associate { it.subject to it.score.trim() }
            saveBaselineScoresForExam(stdSemeId, data.exam.itemId, scoreMap)
        } catch (_: Exception) {}
    }

    fun getCachedExamDetails(stdSemeId: String, examItemId: String): FullExamData? {
        val key = "${stdSemeId}_${examItemId}"
        return getCachedExamDetailsByKey(key)
    }

    fun getLatestCachedExamDetails(): FullExamData? {
        val latestKey = prefs.getString("latest_cached_exam_key", "") ?: ""
        val allMapJson = prefs.getString("cached_exam_details_map_json", "{}") ?: "{}"
        val semesterMap = getCachedSemesters().first.associateBy { it.stdSemeId }
        val candidates = mutableListOf<Pair<String, FullExamData>>()
        try {
            val rootObj = JSONObject(allMapJson)
            val keys = rootObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                getCachedExamDetailsByKey(key)?.let { candidates.add(key to it) }
            }
        } catch (_: Exception) {
            // Fall back to latest_cached_exam_key below
        }

        if (candidates.isEmpty()) {
            return if (latestKey.isNotBlank()) getCachedExamDetailsByKey(latestKey) else null
        }

        val best = candidates.maxWithOrNull(
            compareBy<Pair<String, FullExamData>>(
                { (_, data) ->
                    val name = data.exam.examName
                    if (!name.contains("平時") && !name.contains("日常")) 1 else 0
                },
                { (key, data) ->
                    val semInfo = semesterMap.entries.find { (semId, _) -> key.startsWith("${semId}_") }?.value
                    val yr = if (data.exam.year > 0) data.exam.year else (semInfo?.syear ?: 0)
                    val sem = if (data.exam.semester > 0) data.exam.semester else (semInfo?.seme ?: 0)
                    (yr * 100L) + sem
                },
                { (_, data) ->
                    val hasPublished = data.stats.isAvailable || data.subjects.any { it.isScorePublished }
                    if (hasPublished) 1 else 0
                },
                { (_, data) ->
                    data.exam.itemId.filter { it.isDigit() }.toIntOrNull() ?: 0
                },
                { (key, _) ->
                    if (key == latestKey) 1 else 0
                }
            )
        )
        return best?.second ?: if (latestKey.isNotBlank()) getCachedExamDetailsByKey(latestKey) else null
    }

    private fun getCachedExamDetailsByKey(key: String): FullExamData? {
        val allMapJson = prefs.getString("cached_exam_details_map_json", "{}") ?: "{}"
        return try {
            val rootObj = JSONObject(allMapJson)
            val entry = rootObj.optJSONObject(key) ?: return null
            val eObj = entry.getJSONObject("exam")
            val exam = ExamItem(
                itemId = eObj.optString("itemId", ""),
                year = eObj.optInt("year", 0),
                semester = eObj.optInt("semester", 0),
                examName = eObj.optString("examName", "")
            )
            val sObj = entry.optJSONObject("stats")
            val stats = if (sObj != null) {
                ExamStats(
                    classRank = sObj.optString("classRank", ""),
                    classCount = sObj.optString("classCount", ""),
                    groupRank = sObj.optString("groupRank", ""),
                    groupCount = sObj.optString("groupCount", ""),
                    allRank = sObj.optString("allRank", ""),
                    allCount = sObj.optString("allCount", ""),
                    scoreSum = sObj.optString("scoreSum", ""),
                    average = sObj.optString("average", "")
                )
            } else ExamStats()

            val subjsArr = entry.optJSONArray("subjects") ?: JSONArray()
            val subjs = mutableListOf<SubjectScore>()
            for (i in 0 until subjsArr.length()) {
                val so = subjsArr.getJSONObject(i)
                val dsObj = so.optJSONObject("distribution")
                val distribution = if (dsObj != null) {
                    ScoreDistribution(
                        t95 = dsObj.optInt("t95", 0),
                        t90 = dsObj.optInt("t90", 0),
                        t85 = dsObj.optInt("t85", 0),
                        t80 = dsObj.optInt("t80", 0),
                        t75 = dsObj.optInt("t75", 0),
                        t70 = dsObj.optInt("t70", 0),
                        t65 = dsObj.optInt("t65", 0),
                        t60 = dsObj.optInt("t60", 0),
                        t55 = dsObj.optInt("t55", 0),
                        t50 = dsObj.optInt("t50", 0),
                        t45 = dsObj.optInt("t45", 0),
                        t40 = dsObj.optInt("t40", 0),
                        t35 = dsObj.optInt("t35", 0),
                        t30 = dsObj.optInt("t30", 0),
                        t25 = dsObj.optInt("t25", 0),
                        t20 = dsObj.optInt("t20", 0),
                        t0 = dsObj.optInt("t0", 0)
                    )
                } else ScoreDistribution()

                val detailStat = SubjectDetailStat(
                    classAverage = so.optString("classAverage", ""),
                    classHighMark = so.optString("classHighMark", ""),
                    passRate = so.optString("passRate", ""),
                    standardDeviation = so.optString("standardDeviation", ""),
                    percentileRank = so.optString("percentileRank", ""),
                    distribution = distribution
                )

                subjs.add(
                    SubjectScore(
                        subject = so.optString("subject", ""),
                        examName = so.optString("examName", ""),
                        score = so.optString("score", ""),
                        classAverage = so.optString("classAverage", ""),
                        isParticipated = so.optString("isParticipated", ""),
                        credits = so.optString("credits", ""),
                        detailStat = detailStat
                    )
                )
            }
            FullExamData(exam, stats, subjs)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * V4.1.6 / V4.1.7: Delegates to [ExamScoreAnalyticsHelper] to find the most recent cached
     * exam that actually has published numeric grades/average, independent of whichever
     * (possibly unpublished) exam the user last selected.
     */
    fun getLatestPublishedExamSummary(): LatestPublishedExamSummary? {
        val allMapJson = prefs.getString("cached_exam_details_map_json", "{}") ?: "{}"
        val semesterMap = getCachedSemesters().first.associateBy { it.stdSemeId }
        return ExamScoreAnalyticsHelper.resolveLatestPublishedExamSummary(allMapJson, semesterMap)
    }

    /**
     * Single-pass aggregation of all cached exam details into separated Regular Exam trends
     * (first) and Daily Grade trends (second) so the JSON store is parsed only once.
     */
    fun getAllCachedExamTrendDataSplit(): Pair<List<SubjectTrendData>, List<SubjectTrendData>> {
        val allMapJson = prefs.getString("cached_exam_details_map_json", "{}") ?: "{}"
        val semesterMap = getCachedSemesters().first.associateBy { it.stdSemeId }
        val regularSubjectMap = mutableMapOf<String, MutableList<ExamTrendPoint>>()
        val dailySubjectMap = mutableMapOf<String, MutableList<ExamTrendPoint>>()
        try {
            val rootObj = JSONObject(allMapJson)
            val keys = rootObj.keys()
            val allEntries = mutableListOf<Triple<String, JSONObject, SemesterInfo?>>()
            while (keys.hasNext()) {
                val k = keys.next()
                val entry = rootObj.optJSONObject(k) ?: continue
                val matchedSem = semesterMap.entries.find { (semId, _) -> k.startsWith("${semId}_") }?.value
                allEntries.add(Triple(k, entry, matchedSem))
            }

            fun resolveYearSem(entry: JSONObject, semInfo: SemesterInfo?): Pair<Int, Int> {
                val eObj = entry.optJSONObject("exam")
                val eYr = eObj?.optInt("year", 0) ?: 0
                val eSem = eObj?.optInt("semester", 0) ?: 0
                val yr = if (eYr > 0) eYr else (semInfo?.syear ?: 0)
                val sem = if (eSem > 0) eSem else (semInfo?.seme ?: 0)
                return Pair(yr, sem)
            }

            // Sort entries chronologically: year, semester, itemId
            val sortedEntries = allEntries.sortedBy { (_, entry, semInfo) ->
                val (yr, sem) = resolveYearSem(entry, semInfo)
                val eObj = entry.optJSONObject("exam")
                val itemId = eObj?.optString("itemId", "") ?: ""
                val itemIndex = itemId.filter { it.isDigit() }.toIntOrNull() ?: 0
                (yr * 10000L) + (sem * 100L) + itemIndex
            }

            for ((_, entry, semInfo) in sortedEntries) {
                val eObj = entry.optJSONObject("exam") ?: continue
                val (yr, sem) = resolveYearSem(entry, semInfo)
                val exam = ExamItem(
                    itemId = eObj.optString("itemId", ""),
                    year = yr,
                    semester = sem,
                    examName = eObj.optString("examName", "")
                )

                val isDaily = exam.examName.contains("平時")
                val targetMap = if (isDaily) dailySubjectMap else regularSubjectMap

                val statsObj = entry.optJSONObject("stats")
                val classRankFallback = statsObj?.optString("classRank", "")?.filter { it.isDigit() }?.toIntOrNull()
                val groupRankFallback = statsObj?.optString("groupRank", "")?.filter { it.isDigit() }?.toIntOrNull()
                val allRankFallback = statsObj?.optString("allRank", "")?.filter { it.isDigit() }?.toIntOrNull()

                val semTitle = if (yr > 0 && sem > 0) "$yr-$sem" else "未知學期"
                val semFullName = if (yr > 0 && sem > 0) "${yr}學年度 第${sem}學期" else "未知學期"
                val subjsArr = entry.optJSONArray("subjects") ?: JSONArray()
                val timeSortKey = (yr * 10000L) + (sem * 100L) + (exam.itemId.filter { it.isDigit() }.toIntOrNull() ?: 0)

                for (i in 0 until subjsArr.length()) {
                    val so = subjsArr.getJSONObject(i)
                    // Exact subject name matching (only trimmed whitespace differences ignored)
                    val rawSubj = so.optString("subject", "").trim()
                    if (rawSubj.isBlank()) continue

                    val scoreVal = so.optString("score", "").trim().toDoubleOrNull()
                    val avgVal = so.optString("classAverage", "").trim().toDoubleOrNull()
                    val cRank = so.optString("classRank", "").filter { it.isDigit() }.toIntOrNull() ?: classRankFallback
                    val gRank = so.optString("groupRank", "").filter { it.isDigit() }.toIntOrNull() ?: groupRankFallback
                    val aRank = so.optString("allRank", "").filter { it.isDigit() }.toIntOrNull() ?: allRankFallback

                    val point = ExamTrendPoint(
                        examId = exam.itemId,
                        examTitle = exam.examName.ifBlank { "考試" },
                        semesterTitle = semTitle,
                        semesterFullName = semFullName,
                        isDailyGrade = isDaily,
                        score = scoreVal,
                        classAverage = avgVal,
                        classRank = cRank,
                        groupRank = gRank,
                        allRank = aRank,
                        timestampOrder = timeSortKey
                    )
                    targetMap.getOrPut(rawSubj) { mutableListOf() }.add(point)
                }
            }
        } catch (_: Exception) {}

        val regularList = regularSubjectMap.map { (name, points) ->
            SubjectTrendData(name, points)
        }.sortedByDescending { it.validScorePoints.size }

        val dailyList = dailySubjectMap.map { (name, points) ->
            SubjectTrendData(name, points)
        }.sortedByDescending { it.validScorePoints.size }

        return Pair(regularList, dailyList)
    }

    /**
     * Aggregates all cached exam details into SubjectTrendData sorted chronologically
     * entirely from local storage without any network requests.
     * @param onlyDailyGrade null returns all exams; true returns only 「平時成績」; false excludes 「平時成績」.
     */
    fun getAllCachedExamTrendData(onlyDailyGrade: Boolean? = null): List<SubjectTrendData> {
        val (regularList, dailyList) = getAllCachedExamTrendDataSplit()
        return when (onlyDailyGrade) {
            true -> dailyList
            false -> regularList
            null -> {
                val combined = mutableMapOf<String, MutableList<ExamTrendPoint>>()
                for (item in regularList) {
                    combined.getOrPut(item.subjectName) { mutableListOf() }.addAll(item.points)
                }
                for (item in dailyList) {
                    combined.getOrPut(item.subjectName) { mutableListOf() }.addAll(item.points)
                }
                combined.map { (name, points) ->
                    SubjectTrendData(name, points.sortedBy { it.timestampOrder })
                }.sortedByDescending { it.validScorePoints.size }
            }
        }
    }

    /**
     * Aggregates all cached semester grades into SubjectTrendData sorted chronologically
     * entirely from local storage without any network requests.
     */
    fun getAllCachedSemesterTrendData(): List<SubjectTrendData> {
        val allMapJson = prefs.getString("cached_semester_grades_map_json", "{}") ?: "{}"
        val semesterMap = getCachedSemesters().first.associateBy { it.stdSemeId }
        val subjectMap = mutableMapOf<String, MutableList<ExamTrendPoint>>()
        try {
            val rootObj = JSONObject(allMapJson)
            val keys = rootObj.keys()
            val allEntries = mutableListOf<Triple<String, JSONObject, Pair<Int, Int>>>()
            while (keys.hasNext()) {
                val k = keys.next()
                val entry = rootObj.optJSONObject(k) ?: continue
                val semInfo = semesterMap[k]
                val digits = k.split("_").mapNotNull { it.toIntOrNull() }
                val yr = semInfo?.syear?.takeIf { it > 0 } ?: digits.getOrNull(0) ?: 0
                val sem = semInfo?.seme?.takeIf { it > 0 } ?: digits.getOrNull(1) ?: 0
                allEntries.add(Triple(k, entry, Pair(yr, sem)))
            }

            val sortedEntries = allEntries.sortedBy { (key, _, yrSem) ->
                val (yr, sem) = yrSem
                if (yr > 0 && sem > 0) (yr * 100L) + sem else key.hashCode().toLong()
            }

            for ((semKey, entry, yrSem) in sortedEntries) {
                val (yr, sem) = yrSem
                val scoresArr = entry.optJSONArray("scores") ?: JSONArray()
                val rankObj = entry.optJSONObject("ranking")
                val classRankGlobal = rankObj?.optString("classRank", "")?.filter { it.isDigit() }?.toIntOrNull()
                val groupRankGlobal = rankObj?.optString("groupRank", "")?.filter { it.isDigit() }?.toIntOrNull()
                val allRankGlobal = rankObj?.optString("allRank", "")?.filter { it.isDigit() }?.toIntOrNull()

                val semTitle = if (yr > 0 && sem > 0) "$yr-$sem" else semKey
                val semFullName = if (yr > 0 && sem > 0) "${yr}學年度 第${sem}學期" else semKey
                val sortOrder = if (yr > 0 && sem > 0) (yr * 100L) + sem else 0L

                for (i in 0 until scoresArr.length()) {
                    val so = scoresArr.getJSONObject(i)
                    // Exact subject name matching
                    val rawSubj = so.optString("subject", "").trim()
                    if (rawSubj.isBlank()) continue

                    val scoreVal = so.optString("score", "").trim().toDoubleOrNull()
                        ?: so.optString("scoreOriginal", "").trim().toDoubleOrNull()
                    val avgVal = so.optString("classAverage", "").trim().toDoubleOrNull()
                    val cRank = so.optString("classRank", "").filter { it.isDigit() }.toIntOrNull() ?: classRankGlobal
                    val gRank = so.optString("groupRank", "").filter { it.isDigit() }.toIntOrNull() ?: groupRankGlobal
                    val aRank = so.optString("allRank", "").filter { it.isDigit() }.toIntOrNull() ?: allRankGlobal

                    val point = ExamTrendPoint(
                        examId = semKey,
                        examTitle = "$semFullName 總評",
                        semesterTitle = semTitle,
                        semesterFullName = semFullName,
                        isDailyGrade = false,
                        score = scoreVal,
                        classAverage = avgVal,
                        classRank = cRank,
                        groupRank = gRank,
                        allRank = aRank,
                        timestampOrder = sortOrder
                    )
                    subjectMap.getOrPut(rawSubj) { mutableListOf() }.add(point)
                }
            }
        } catch (_: Exception) {}

        return subjectMap.map { (name, points) ->
            SubjectTrendData(name, points)
        }.sortedByDescending { it.validScorePoints.size }
    }

    fun saveCachedSemesterData(
        stdSemeId: String,
        scores: List<SubjectTermScore>,
        ranking: TermRanking?,
        credits: List<GraduationCreditItem>
    ) {
        try {
            val allMapJson = prefs.getString("cached_semester_grades_map_json", "{}") ?: "{}"
            val rootObj = JSONObject(allMapJson)

            val scoresArr = JSONArray()
            for (s in scores) {
                val obj = JSONObject().apply {
                    put("subject", s.subject)
                    put("courseType", s.courseType)
                    put("credits", s.credits)
                    put("isPass", s.isPass)
                    put("score", s.score)
                    put("scoreOriginal", s.scoreOriginal)
                    put("scoreExamed", s.scoreExamed)
                    put("scoreRetake", s.scoreRetake)
                    put("classAverage", s.classAverage)
                    put("classRank", s.classRank)
                    put("groupRank", s.groupRank)
                    put("allRank", s.allRank)
                    put("classHighMark", s.classHighMark)
                    put("passRate", s.passRate)
                    put("standardDeviation", s.standardDeviation)
                    put("percentileRank", s.percentileRank)
                    val distObj = JSONObject().apply {
                        put("t95", s.distribution.t95)
                        put("t90", s.distribution.t90)
                        put("t85", s.distribution.t85)
                        put("t80", s.distribution.t80)
                        put("t75", s.distribution.t75)
                        put("t70", s.distribution.t70)
                        put("t65", s.distribution.t65)
                        put("t60", s.distribution.t60)
                        put("t55", s.distribution.t55)
                        put("t50", s.distribution.t50)
                        put("t45", s.distribution.t45)
                        put("t40", s.distribution.t40)
                        put("t35", s.distribution.t35)
                        put("t30", s.distribution.t30)
                        put("t25", s.distribution.t25)
                        put("t20", s.distribution.t20)
                        put("t0", s.distribution.t0)
                    }
                    put("distribution", distObj)
                }
                scoresArr.put(obj)
            }

            val rankObj = JSONObject().apply {
                put("classRank", ranking?.classRank.orEmpty())
                put("groupRank", ranking?.groupRank.orEmpty())
                put("allRank", ranking?.allRank.orEmpty())
            }

            val credArr = JSONArray()
            for (c in credits) {
                val obj = JSONObject().apply {
                    put("typeName", c.typeName)
                    put("requiredCredits", c.requiredCredits)
                    put("observedCredits", c.observedCredits)
                }
                credArr.put(obj)
            }

            val entry = JSONObject().apply {
                put("scores", scoresArr)
                put("ranking", rankObj)
                put("credits", credArr)
            }

            rootObj.put(stdSemeId, entry)
            prefs.edit()
                .putString("cached_semester_grades_map_json", rootObj.toString())
                .putString("latest_cached_semester_id", stdSemeId)
                .apply()
        } catch (_: Exception) {}
    }

    fun getCachedSemesterData(stdSemeId: String): Triple<List<SubjectTermScore>, TermRanking?, List<GraduationCreditItem>>? {
        val allMapJson = prefs.getString("cached_semester_grades_map_json", "{}") ?: "{}"
        return try {
            val rootObj = JSONObject(allMapJson)
            val entry = rootObj.optJSONObject(stdSemeId) ?: return null

            val scoresArr = entry.optJSONArray("scores") ?: JSONArray()
            val scores = mutableListOf<SubjectTermScore>()
            for (i in 0 until scoresArr.length()) {
                val obj = scoresArr.getJSONObject(i)
                val dsObj = obj.optJSONObject("distribution")
                val distribution = if (dsObj != null) {
                    ScoreDistribution(
                        t95 = dsObj.optInt("t95", 0),
                        t90 = dsObj.optInt("t90", 0),
                        t85 = dsObj.optInt("t85", 0),
                        t80 = dsObj.optInt("t80", 0),
                        t75 = dsObj.optInt("t75", 0),
                        t70 = dsObj.optInt("t70", 0),
                        t65 = dsObj.optInt("t65", 0),
                        t60 = dsObj.optInt("t60", 0),
                        t55 = dsObj.optInt("t55", 0),
                        t50 = dsObj.optInt("t50", 0),
                        t45 = dsObj.optInt("t45", 0),
                        t40 = dsObj.optInt("t40", 0),
                        t35 = dsObj.optInt("t35", 0),
                        t30 = dsObj.optInt("t30", 0),
                        t25 = dsObj.optInt("t25", 0),
                        t20 = dsObj.optInt("t20", 0),
                        t0 = dsObj.optInt("t0", 0)
                    )
                } else ScoreDistribution()

                scores.add(
                    SubjectTermScore(
                        subject = obj.optString("subject", ""),
                        courseType = obj.optString("courseType", ""),
                        credits = obj.optString("credits", ""),
                        isPass = obj.optBoolean("isPass", true),
                        score = obj.optString("score", ""),
                        scoreOriginal = obj.optString("scoreOriginal", ""),
                        scoreExamed = obj.optString("scoreExamed", ""),
                        scoreRetake = obj.optString("scoreRetake", ""),
                        classAverage = obj.optString("classAverage", ""),
                        classRank = obj.optString("classRank", ""),
                        groupRank = obj.optString("groupRank", ""),
                        allRank = obj.optString("allRank", ""),
                        classHighMark = obj.optString("classHighMark", ""),
                        passRate = obj.optString("passRate", ""),
                        standardDeviation = obj.optString("standardDeviation", ""),
                        percentileRank = obj.optString("percentileRank", ""),
                        distribution = distribution
                    )
                )
            }

            val rankObj = entry.optJSONObject("ranking")
            val rank = if (rankObj != null) {
                TermRanking(
                    classRank = rankObj.optString("classRank", ""),
                    groupRank = rankObj.optString("groupRank", ""),
                    allRank = rankObj.optString("allRank", "")
                )
            } else null

            val credArr = entry.optJSONArray("credits") ?: JSONArray()
            val credits = mutableListOf<GraduationCreditItem>()
            for (i in 0 until credArr.length()) {
                val obj = credArr.getJSONObject(i)
                credits.add(
                    GraduationCreditItem(
                        typeName = obj.optString("typeName", ""),
                        requiredCredits = obj.optString("requiredCredits", ""),
                        observedCredits = obj.optString("observedCredits", "")
                    )
                )
            }

            Triple(scores, rank, credits)
        } catch (_: Exception) {
            null
        }
    }

    fun saveCachedRewards(rewards: List<RewardRecord>) {
        try {
            val rArr = JSONArray()
            for (r in rewards) {
                val obj = JSONObject().apply {
                    put("syear", r.syear)
                    put("seme", r.seme)
                    put("fact", r.fact)
                    put("desc", r.desc)
                    put("majorMerit", r.majorMerit)
                    put("minorMerit", r.minorMerit)
                    put("commendation", r.commendation)
                    put("majorDemerit", r.majorDemerit)
                    put("minorDemerit", r.minorDemerit)
                    put("warning", r.warning)
                    put("cancel", r.cancel)
                    put("cancelDate", r.cancelDate)
                }
                rArr.put(obj)
            }
            cachedRewardsJson = rArr.toString()
        } catch (_: Exception) {}
    }

    fun getCachedRewards(): List<RewardRecord> {
        val json = cachedRewardsJson
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<RewardRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    RewardRecord(
                        syear = obj.optInt("syear", 0),
                        seme = obj.optInt("seme", 0),
                        fact = obj.optString("fact", ""),
                        desc = obj.optString("desc", ""),
                        majorMerit = obj.optInt("majorMerit", 0),
                        minorMerit = obj.optInt("minorMerit", 0),
                        commendation = obj.optInt("commendation", 0),
                        majorDemerit = obj.optInt("majorDemerit", 0),
                        minorDemerit = obj.optInt("minorDemerit", 0),
                        warning = obj.optInt("warning", 0),
                        cancel = obj.optString("cancel", ""),
                        cancelDate = obj.optString("cancelDate", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveCachedAbsences(absences: List<AbsenceRecord>) {
        try {
            val aArr = JSONArray()
            for (a in absences) {
                val obj = JSONObject().apply {
                    put("syear", a.syear)
                    put("seme", a.seme)
                    put("date", a.date)
                    put("morning", a.morning)
                    put("flagRaising", a.flagRaising)
                    put("rest", a.rest)
                    val lArr = JSONArray()
                    a.lessons.forEach { lArr.put(it) }
                    put("lessons", lArr)
                }
                aArr.put(obj)
            }
            cachedAbsencesJson = aArr.toString()
        } catch (_: Exception) {}
    }

    fun getCachedAbsences(): List<AbsenceRecord> {
        val json = cachedAbsencesJson
        if (json.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<AbsenceRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val lArr = obj.optJSONArray("lessons")
                val lessons = mutableListOf<String>()
                if (lArr != null) {
                    for (j in 0 until lArr.length()) {
                        lessons.add(lArr.optString(j, ""))
                    }
                }
                list.add(
                    AbsenceRecord(
                        syear = obj.optInt("syear", 0),
                        seme = obj.optInt("seme", 0),
                        date = obj.optString("date", ""),
                        morning = obj.optString("morning", ""),
                        flagRaising = obj.optString("flagRaising", ""),
                        lessons = lessons,
                        rest = obj.optString("rest", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearAllCache() {
        val editor = prefs.edit()
        editor.remove("cached_student_info_json")
        editor.remove("cached_semesters_json")
        editor.remove("cached_selected_semester_id")
        editor.remove("cached_exams_map_json")
        editor.remove("cached_exam_details_map_json")
        editor.remove("latest_cached_exam_key")
        editor.remove("cached_semester_grades_map_json")
        editor.remove("latest_cached_semester_id")
        editor.remove("cached_exam_scores_json")
        editor.remove("cached_semester_grades_json")
        editor.remove("cached_rewards_json")
        editor.remove("cached_absences_json")
        editor.remove("cached_weekly_timetable_json")
        editor.remove("original_weekly_timetable_json")
        // Also clear any cached_selected_exam_id_* and exam_baseline_scores_* keys
        prefs.all.keys.filter {
            it.startsWith("cached_selected_exam_id_") || it.startsWith("exam_baseline_scores_")
        }.forEach {
            editor.remove(it)
        }
        editor.apply()
        clearExportedReportCache()
        schoolDistributionStore.clearAllSnapshots()
        subjectRankStore.clearAllSnapshots()
    }

    fun getWeeklyTimetable(): WeeklyTimetable? {
        val json = prefs.getString("cached_weekly_timetable_json", "") ?: ""
        if (json.isBlank()) return null
        return deserializeWeeklyTimetable(json)
    }

    fun getOriginalSchoolTimetable(): WeeklyTimetable? {
        val json = prefs.getString("original_weekly_timetable_json", "") ?: ""
        if (json.isBlank()) return null
        return deserializeWeeklyTimetable(json)
    }

    fun saveWeeklyTimetable(timetable: WeeklyTimetable, isOriginalFromSchool: Boolean = false) {
        try {
            val jsonStr = serializeWeeklyTimetable(timetable)
            val editor = prefs.edit().putString("cached_weekly_timetable_json", jsonStr)
            if (isOriginalFromSchool) {
                editor.putString("original_weekly_timetable_json", jsonStr)
            }
            editor.apply()
        } catch (_: Exception) {}
    }

    fun updateLessonItem(updated: LessonItem): WeeklyTimetable? {
        val current = getWeeklyTimetable() ?: return null
        val updatedTimetable = current.withUpdatedLesson(updated)
        saveWeeklyTimetable(updatedTimetable, isOriginalFromSchool = false)
        return updatedTimetable
    }

    fun restoreToOriginalSchoolTimetable(): WeeklyTimetable? {
        val original = getOriginalSchoolTimetable() ?: return null
        saveWeeklyTimetable(original, isOriginalFromSchool = false)
        return original
    }

    suspend fun fetchTimetableFromSchool(dateString: String? = null): WeeklyTimetable? {
        val sKey = sessionKey ?: return null
        val timetable = apiService.getWeeklyLessons(sKey, dateString)
        if (timetable != null && timetable.lessons.isNotEmpty()) {
            saveWeeklyTimetable(timetable, isOriginalFromSchool = true)
        }
        return timetable
    }

    private fun serializeWeeklyTimetable(timetable: WeeklyTimetable): String {
        val obj = JSONObject().apply {
            put("schoolYear", timetable.schoolYear)
            put("semester", timetable.semester)
            put("startDate", timetable.startDate)
            put("endDate", timetable.endDate)
            put("monthLabel", timetable.monthLabel)
            put("yearLabel", timetable.yearLabel)
            put("prevWeekDay", timetable.prevWeekDay)
            put("nextWeekDay", timetable.nextWeekDay)
            put("prevMonthDay", timetable.prevMonthDay)
            put("nextMonthDay", timetable.nextMonthDay)
            put("lastSyncTimestamp", timetable.lastSyncTimestamp)
            put("rawJsonSnippet", timetable.rawJsonSnippet)

            val dArr = JSONArray()
            for (d in timetable.rawDates) dArr.put(d)
            put("rawDates", dArr)

            val lArr = JSONArray()
            for (l in timetable.lessons) {
                val lo = JSONObject().apply {
                    put("periodNo", l.periodNo)
                    put("dayOfWeek", l.dayOfWeek)
                    put("subjectName", l.subjectName)
                    put("roomOrTeacher", l.roomOrTeacher)
                    put("courseCode", l.courseCode)
                    put("startTime", l.startTime)
                    put("endTime", l.endTime)
                    put("isCustomized", l.isCustomized)
                    if (l.customColorHex != null) put("customColorHex", l.customColorHex)
                }
                lArr.put(lo)
            }
            put("lessons", lArr)
        }
        return obj.toString()
    }

    private fun deserializeWeeklyTimetable(json: String): WeeklyTimetable? {
        return try {
            val obj = JSONObject(json)
            val lArr = obj.optJSONArray("lessons") ?: JSONArray()
            val list = mutableListOf<LessonItem>()
            for (i in 0 until lArr.length()) {
                val lo = lArr.getJSONObject(i)
                list.add(
                    LessonItem(
                        periodNo = lo.optInt("periodNo", 1),
                        dayOfWeek = lo.optInt("dayOfWeek", 1),
                        subjectName = lo.optString("subjectName", ""),
                        roomOrTeacher = lo.optString("roomOrTeacher", ""),
                        courseCode = lo.optString("courseCode", ""),
                        startTime = lo.optString("startTime", ""),
                        endTime = lo.optString("endTime", ""),
                        isCustomized = lo.optBoolean("isCustomized", false),
                        customColorHex = if (lo.isNull("customColorHex")) null else lo.optString("customColorHex", null)
                    )
                )
            }

            val dArr = obj.optJSONArray("rawDates") ?: JSONArray()
            val dates = mutableListOf<String>()
            for (i in 0 until dArr.length()) {
                dates.add(dArr.optString(i, ""))
            }

            WeeklyTimetable(
                schoolYear = obj.optInt("schoolYear", 0),
                semester = obj.optInt("semester", 0),
                startDate = obj.optString("startDate", ""),
                endDate = obj.optString("endDate", ""),
                monthLabel = obj.optString("monthLabel", ""),
                yearLabel = obj.optString("yearLabel", ""),
                prevWeekDay = obj.optString("prevWeekDay", ""),
                nextWeekDay = obj.optString("nextWeekDay", ""),
                prevMonthDay = obj.optString("prevMonthDay", ""),
                nextMonthDay = obj.optString("nextMonthDay", ""),
                rawDates = dates,
                lessons = list,
                lastSyncTimestamp = obj.optLong("lastSyncTimestamp", 0L),
                rawJsonSnippet = obj.optString("rawJsonSnippet", "")
            )
        } catch (_: Exception) {
            null
        }
    }

    fun logout(context: Context? = null) {
        clearSavedCredentials()
        sessionKey = null
        currentStudent = null
        apiService.clearCookies()
        clearAllCache()
        prefs.edit().remove("scan_logs_history").apply()
        isScoreNotificationEnabled = false
        if (context != null) {
            enforceBackgroundTrafficPolicy(context)
            com.example.util.AppUpdateManager.clearCachedSourceArchives(context)
        }
    }

    /**
     * One-time migration converting any legacy ScanLogEntry entries stored in
     * `scan_logs_history` into the unified `system_logs_history_v2` store.
     */
    fun migrateLegacyScanLogsIfNeeded() {
        val legacyJson = prefs.getString("scan_logs_history", null) ?: return
        try {
            val arr = JSONArray(legacyJson)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val legacyId = obj.optString("id", "")
                val statusName = obj.optString("status", "SUCCESS_NO_CHANGE")
                val (cat, sev) = when (statusName) {
                    "SUCCESS_NEW_SCORE" -> Pair(SystemLogCategory.SCORE_CHECK, SystemLogSeverity.SUCCESS)
                    "SUCCESS_NO_CHANGE", "MANUAL_TRIGGERED" -> Pair(SystemLogCategory.SCORE_CHECK, SystemLogSeverity.INFO)
                    "AUTO_STOPPED", "IDLE_OUTSIDE_WINDOW" -> Pair(SystemLogCategory.SCORE_CHECK, SystemLogSeverity.WARNING)
                    "ERROR_NETWORK", "ERROR_AUTH" -> Pair(SystemLogCategory.ERROR, SystemLogSeverity.ERROR)
                    else -> Pair(SystemLogCategory.SCORE_CHECK, SystemLogSeverity.INFO)
                }
                addSystemLog(
                    SystemLogEntry(
                        id = if (legacyId.isNotBlank()) "scan_$legacyId" else java.util.UUID.randomUUID().toString(),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        category = cat,
                        severity = sev,
                        title = obj.optString("summary", ""),
                        detail = obj.optString("detail", "")
                    )
                )
            }
        } catch (_: Exception) {
        } finally {
            prefs.edit().remove("scan_logs_history").apply()
        }
    }

    // ==================== V4.1.1: Unified Detailed System Logs ====================

    fun getSystemLogs(category: SystemLogCategory = SystemLogCategory.ALL): List<SystemLogEntry> {
        synchronized(systemLogLock) {
            val jsonStr = prefs.getString("system_logs_history_v2", "[]") ?: "[]"
            val all = try {
                val jsonArr = JSONArray(jsonStr)
                val list = mutableListOf<SystemLogEntry>()
                for (i in 0 until jsonArr.length()) {
                    val obj = jsonArr.getJSONObject(i)
                    val cat = runCatching {
                        SystemLogCategory.valueOf(obj.optString("category", SystemLogCategory.SCHOOL_SYNC.name))
                    }.getOrDefault(SystemLogCategory.SCHOOL_SYNC)
                    val sev = runCatching {
                        SystemLogSeverity.valueOf(obj.optString("severity", SystemLogSeverity.INFO.name))
                    }.getOrDefault(SystemLogSeverity.INFO)
                    val dur = if (obj.has("durationMs") && !obj.isNull("durationMs")) {
                        obj.optLong("durationMs", -1L).takeIf { it >= 0L }
                    } else null
                    list.add(
                        SystemLogEntry(
                            id = obj.optString("id", ""),
                            timestamp = obj.optLong("timestamp", 0L),
                            category = cat,
                            severity = sev,
                            title = obj.optString("title", ""),
                            detail = obj.optString("detail", ""),
                            durationMs = dur
                        )
                    )
                }
                list.sortedByDescending { it.timestamp }
            } catch (_: Exception) {
                emptyList()
            }
            return if (category == SystemLogCategory.ALL) all else all.filter { it.category == category }
        }
    }

    fun addSystemLog(entry: SystemLogEntry) {
        synchronized(systemLogLock) {
            try {
                val current = getSystemLogs(SystemLogCategory.ALL).toMutableList()
                // Avoid duplicate IDs if mirrored twice
                if (entry.id.isNotBlank() && current.any { it.id == entry.id }) return
                current.add(0, entry)
                val trimmed = current.sortedByDescending { it.timestamp }.take(MAX_SYSTEM_LOGS)
                val jsonArr = JSONArray()
                for (item in trimmed) {
                    val obj = JSONObject().apply {
                        put("id", item.id)
                        put("timestamp", item.timestamp)
                        put("category", item.category.name)
                        put("severity", item.severity.name)
                        put("title", item.title)
                        put("detail", item.detail)
                        if (item.durationMs != null) put("durationMs", item.durationMs)
                    }
                    jsonArr.put(obj)
                }
                prefs.edit().putString("system_logs_history_v2", jsonArr.toString()).apply()
            } catch (_: Exception) {}
        }
    }

    fun clearSystemLogs() {
        synchronized(systemLogLock) {
            prefs.edit().remove("system_logs_history_v2").apply()
        }
    }

    fun buildSystemLogsExportText(category: SystemLogCategory = SystemLogCategory.ALL): String {
        val logs = getSystemLogs(category)
        if (logs.isEmpty()) return "學伴 CampusFlow 系統日誌（目前無紀錄）"
        val header = buildString {
            appendLine("=== 學伴 CampusFlow 系統運作與連線日誌 ===")
            appendLine("篩選分類：${category.label} · 共 ${logs.size} 筆")
            appendLine("背景檢查新成績：${if (isScoreNotificationEnabled) "開啟中（目標：${getEffectiveTargetExamDisplayLabel()}）" else "已關閉"}")
            appendLine("行事曆背景同步：${if (calendarAutoSyncEnabled) "開啟中（每 $calendarAutoSyncFrequencyHours 小時）" else "已關閉"}")
            appendLine("=========================================")
        }
        val body = logs.joinToString("\n\n") { item ->
            val durStr = item.durationMs?.let { " [${it}ms]" } ?: ""
            val detailLine = if (item.detail.isNotBlank()) "\n  詳情：${item.detail}" else ""
            "[${item.formattedDateTime}] [${item.category.label}·${item.severity.label}]$durStr ${item.title}$detailLine"
        }
        return "$header\n$body"
    }

    /**
     * Ensures background WorkManager schedules strictly match user toggles.
     * Cancels any orphaned workers immediately when toggles are OFF.
     */
    fun enforceBackgroundTrafficPolicy(context: Context) {
        updateWorkerSchedule(context)
        scheduleMorningCourseWorker(context)
        scheduleCalendarReminderWorker(context)
        scheduleCalendarAutoSyncWorker(context)
    }

    fun updateWorkerSchedule(context: Context) {
        val workManager = try {
            WorkManager.getInstance(context)
        } catch (_: Exception) {
            return
        }
        val workName = "ScoreCheckPeriodicWorker"
        if (!isScoreNotificationEnabled) {
            try {
                workManager.cancelUniqueWork(workName)
            } catch (_: Exception) {}
            return
        }

        val freqHours = scanFrequencyHours.coerceIn(4, 24).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<ScoreCheckWorker>(
            freqHours, TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                15,
                TimeUnit.MINUTES
            )
            .build()

        try {
            workManager.enqueueUniquePeriodicWork(
                workName,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest
            )
        } catch (_: Exception) {}
    }

    fun triggerOneTimeTestScan(context: Context) {
        val workManager = try {
            WorkManager.getInstance(context)
        } catch (_: Exception) {
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val testRequest = OneTimeWorkRequestBuilder<ScoreCheckWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf("is_manual_test" to true))
            .build()
        try {
            workManager.enqueue(testRequest)
        } catch (_: Exception) {}
        addSystemLog(
            SystemLogEntry(
                category = SystemLogCategory.SCORE_CHECK,
                severity = SystemLogSeverity.INFO,
                title = "使用者手動觸發即時成績檢查測試",
                detail = "鎖定目標段考：${getEffectiveTargetExamDisplayLabel()}"
            )
        )
    }

    var currentStudent: StudentInfo? = null
        private set

    suspend fun getFormToken(): String {
        return try {
            apiService.getFormToken()
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun getValidatePic(): Pair<ValidateCodeInfo, Bitmap> {
        return apiService.getValidatePic()
    }

    suspend fun login(payload: LoginPayload): LoginResult {
        return try {
            val result = apiService.getSessionKey(payload)
            if (result is LoginResult.Success) {
                sessionKey = result.sessionKey
                try {
                    currentStudent = apiService.getStudentInfo(result.sessionKey, payload.loginId)
                } catch (_: Exception) {
                    currentStudent = StudentInfo(
                        studentId = payload.loginId,
                        childId = payload.loginId,
                        schoolCode = schoolCode,
                        schoolName = currentSchool.fullName
                    )
                }
                currentStudent?.let { saveCachedStudentInfo(it) }
                currentSessionPassword = payload.password
                savedStudentId = payload.loginId
                savedPassword = payload.password
                markBiometricVerified()
                markDataSynced()
            }
            result
        } catch (e: UnknownHostException) {
            LoginResult.Error(
                "無法連線主機「${apiService.baseUrl}」，DNS 解析失敗。請確認是否連上網路。",
                LoginErrorType.REMOTE_SERVER_ERROR
            )
        } catch (e: ConnectException) {
            LoginResult.Error(
                "連線被校方伺服器拒絕或阻擋（若非台灣 IP 請使用台灣本地網路或 VPN 連線）。",
                LoginErrorType.REMOTE_SERVER_ERROR
            )
        } catch (e: IOException) {
            LoginResult.Error(
                "網路連線異常：${e.localizedMessage ?: "連線逾時"}。請檢查網路連線狀態。",
                LoginErrorType.REMOTE_SERVER_ERROR
            )
        }
    }

    suspend fun runDiagnostics(): NetworkDiagnosticResult {
        return apiService.runDiagnostics()
    }

    fun logout() {
        sessionKey = null
        currentStudent = null
        apiService.clearCookies()
        clearExportedReportCache()
        schoolDistributionStore.clearAllSnapshots()
        subjectRankStore.clearAllSnapshots()
    }

    var schoolDistributionEnabled: Boolean
        get() = schoolDistributionStore.isEnabled
        set(value) { schoolDistributionStore.isEnabled = value }

    var schoolDistributionSyncMode: SchoolDistributionSyncMode
        get() = schoolDistributionStore.syncMode
        set(value) { schoolDistributionStore.syncMode = value }

    var schoolDistributionDefaultDeptCode: String
        get() = schoolDistributionStore.defaultDeptCode
        set(value) { schoolDistributionStore.defaultDeptCode = value }

    fun getSchoolDistributionSnapshot(stdSemeId: String, itemId: String): ExamSchoolDistributionSnapshot? =
        schoolDistributionStore.getSnapshot(stdSemeId, itemId)

    fun saveSchoolDistributionSnapshot(snapshot: ExamSchoolDistributionSnapshot) =
        schoolDistributionStore.saveSnapshot(snapshot)

    fun listSchoolDistributionSnapshots(): List<ExamSchoolDistributionSnapshot> =
        schoolDistributionStore.listSnapshots()

    fun getCachedSchoolDistributionCount(): Int =
        schoolDistributionStore.getCachedSnapshotCount()

    fun clearSchoolDistributionCache() {
        schoolDistributionStore.clearAllSnapshots()
    }

    var subjectRankEnabled: Boolean
        get() = subjectRankStore.isEnabled
        set(value) { subjectRankStore.isEnabled = value }

    var subjectRankSyncMode: SchoolDistributionSyncMode
        get() = subjectRankStore.syncMode
        set(value) { subjectRankStore.syncMode = value }

    var subjectRankRequestOptions: com.example.util.ExamReportRequestOptions
        get() = subjectRankStore.requestOptions
        set(value) { subjectRankStore.requestOptions = value }

    fun resetSubjectRankRequestOptions() {
        subjectRankStore.resetRequestOptions()
    }

    fun getSubjectRankSnapshot(stdSemeId: String, itemId: String): ExamSubjectRankSnapshot? =
        subjectRankStore.getSnapshot(stdSemeId, itemId)

    fun saveSubjectRankSnapshot(snapshot: ExamSubjectRankSnapshot) =
        subjectRankStore.saveSnapshot(snapshot)

    fun listSubjectRankSnapshots(): List<ExamSubjectRankSnapshot> =
        subjectRankStore.listSnapshots()

    fun getCachedSubjectRankCount(): Int =
        subjectRankStore.getCachedSnapshotCount()

    fun clearSubjectRankCache() {
        subjectRankStore.clearAllSnapshots()
    }

    fun clearExportedReportCache() {
        com.example.util.ExamReportExporter.clearCache(appContext)
    }

    suspend fun downloadExamReport(
        syear: Int,
        seme: Int,
        itemId: String,
        options: com.example.util.ExamReportRequestOptions
    ): com.example.util.RawExamReportResponse? {
        val sKey = sessionKey ?: return null
        return apiService.downloadExamReport(
            sessionKey = sKey,
            syear = syear,
            seme = seme,
            itemId = itemId,
            options = options
        )
    }

    suspend fun downloadGroupDistributionReport(
        syear: Int,
        seme: Int,
        itemId: String,
        options: com.example.util.GroupDistributionRequestOptions
    ): com.example.util.RawExamReportResponse? {
        val sKey = sessionKey ?: return null
        return apiService.downloadGroupDistributionReport(
            sessionKey = sKey,
            syear = syear,
            seme = seme,
            itemId = itemId,
            options = options
        )
    }

    suspend fun getAllSemesters(): List<SemesterInfo> {
        val sKey = sessionKey ?: return emptyList()
        val primaryId = currentStudent?.childId.orEmpty().ifBlank { currentStudent?.studentId.orEmpty() }
        val fallbackId = currentStudent?.studentId.orEmpty()
        return try {
            apiService.getAllSemesterInfo(sKey, primaryId, fallbackId)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getExamsForSemester(semester: SemesterInfo): List<ExamItem> {
        val sKey = sessionKey ?: return emptyList()
        return try {
            apiService.getSchoolYearExams(sKey, semester.syear, semester.seme)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getExamDetails(exam: ExamItem, stdSemeId: String): FullExamData {
        val sKey = sessionKey ?: return FullExamData(exam, ExamStats(), emptyList())
        val stats = try {
            apiService.getExamStats(sKey, exam.itemId, stdSemeId)
        } catch (_: Exception) {
            ExamStats()
        }
        val subjects = try {
            apiService.getSingleExamScores(sKey, exam.itemId, stdSemeId)
        } catch (_: Exception) {
            emptyList()
        }
        return FullExamData(exam, stats, subjects)
    }

    suspend fun getSemesterSubjectScores(stdSemeId: String): List<SubjectTermScore> {
        val sKey = sessionKey ?: return emptyList()
        return try {
            apiService.getSubjectTermScores(sKey, stdSemeId)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getSemesterRanking(stdSemeId: String): TermRanking {
        val sKey = sessionKey ?: return TermRanking()
        return try {
            apiService.getTermScoresRanking(sKey, stdSemeId)
        } catch (_: Exception) {
            TermRanking()
        }
    }

    suspend fun getGraduationCredits(stdSemeId: String): List<GraduationCreditItem> {
        val sKey = sessionKey ?: return emptyList()
        return try {
            apiService.getGraduationCredits(sKey, stdSemeId)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getRewards(): List<RewardRecord> {
        val sKey = sessionKey ?: return emptyList()
        return try {
            apiService.getRewardsRecord(sKey)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getAbsences(): List<AbsenceRecord> {
        val sKey = sessionKey ?: return emptyList()
        return try {
            apiService.getAbsenceRecord(sKey)
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ==================== V4: To-Do List Persistence ====================

    fun getTodoItems(): List<TodoItem> {
        val json = prefs.getString("todo_items_json", "[]") ?: "[]"
        return try {
            val arr = JSONArray(json)
            val list = mutableListOf<TodoItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val cat = try {
                    TodoCategory.valueOf(obj.optString("category", TodoCategory.HOMEWORK.name))
                } catch (_: Exception) {
                    TodoCategory.HOMEWORK
                }
                val prio = try {
                    TodoPriority.valueOf(obj.optString("priority", TodoPriority.LOW.name))
                } catch (_: Exception) {
                    TodoPriority.LOW
                }
                val dueTs = if (obj.has("dueTimestamp") && !obj.isNull("dueTimestamp")) {
                    obj.optLong("dueTimestamp", 0L).takeIf { it > 0L }
                } else null
                list.add(
                    TodoItem(
                        id = obj.optString("id", ""),
                        title = obj.optString("title", ""),
                        note = obj.optString("note", ""),
                        category = cat,
                        subject = obj.optString("subject", ""),
                        dueTimestamp = dueTs,
                        priority = prio,
                        isCompleted = obj.optBoolean("isCompleted", false),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
            sortTodos(list)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTodoItems(items: List<TodoItem>) {
        try {
            val arr = JSONArray()
            for (item in items) {
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("note", item.note)
                    put("category", item.category.name)
                    put("subject", item.subject)
                    if (item.dueTimestamp != null) put("dueTimestamp", item.dueTimestamp) else put("dueTimestamp", JSONObject.NULL)
                    put("priority", item.priority.name)
                    put("isCompleted", item.isCompleted)
                    put("createdAt", item.createdAt)
                }
                arr.put(obj)
            }
            prefs.edit().putString("todo_items_json", arr.toString()).apply()
        } catch (_: Exception) {}
    }

    fun upsertTodoItem(item: TodoItem): List<TodoItem> {
        val current = getTodoItems().toMutableList()
        val idx = current.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            current[idx] = item
        } else {
            current.add(0, item)
        }
        val sorted = sortTodos(current)
        saveTodoItems(sorted)
        return sorted
    }

    fun toggleTodoCompleted(todoId: String): List<TodoItem> {
        val updated = getTodoItems().map {
            if (it.id == todoId) it.copy(isCompleted = !it.isCompleted) else it
        }
        val sorted = sortTodos(updated)
        saveTodoItems(sorted)
        return sorted
    }

    fun deleteTodoItem(todoId: String): List<TodoItem> {
        val updated = getTodoItems().filterNot { it.id == todoId }
        saveTodoItems(updated)
        return updated
    }

    private fun sortTodos(list: List<TodoItem>): List<TodoItem> {
        return list.sortedWith(
            compareBy<TodoItem> { it.isCompleted }
                .thenBy { it.dueTimestamp ?: Long.MAX_VALUE }
                .thenByDescending { it.priority.sortWeight }
                .thenByDescending { it.createdAt }
        )
    }

    // ==================== V4 / V4.1.6 / V4.1.7: School Calendar (Delegated to ICalSubscriptionStore) ====================

    var icalSubscriptionUrl: String
        get() = icalStore.icalSubscriptionUrl
        set(value) { icalStore.icalSubscriptionUrl = value }

    var icalLastSyncTimestamp: Long
        get() = icalStore.icalLastSyncTimestamp
        set(value) { icalStore.icalLastSyncTimestamp = value }

    var icalLastSyncError: String
        get() = icalStore.icalLastSyncError
        set(value) { icalStore.icalLastSyncError = value }

    fun getICalSubscriptions(): List<ICalSubscription> = icalStore.getSubscriptions()

    fun saveICalSubscriptions(subscriptions: List<ICalSubscription>) = icalStore.saveSubscriptions(subscriptions)

    private fun saveEventsForSubscription(subId: String, events: List<CalendarEvent>) =
        icalStore.saveEventsForSubscription(subId, events)

    fun rebuildMergedActiveCalendarEvents(subscriptions: List<ICalSubscription> = getICalSubscriptions()): List<CalendarEvent> =
        icalStore.rebuildMergedActiveEvents(subscriptions)

    fun upsertICalSubscription(subscription: ICalSubscription): List<ICalSubscription> =
        icalStore.upsertSubscription(subscription)

    fun deleteICalSubscription(subId: String): List<ICalSubscription> =
        icalStore.deleteSubscription(subId)

    fun toggleICalSubscriptionEnabled(subId: String, enabled: Boolean): List<ICalSubscription> =
        icalStore.toggleSubscriptionEnabled(subId, enabled)

    fun saveCachedCalendarEvents(events: List<CalendarEvent>) =
        icalStore.saveFlatCachedEvents(events)

    fun getCachedCalendarEvents(): List<CalendarEvent> =
        icalStore.readFlatCachedEvents()

    private suspend fun downloadAndParseICal(
        rawUrl: String,
        sourceLabel: String,
        sourceId: String,
        colorHex: Long
    ): Result<List<CalendarEvent>> = withContext(Dispatchers.IO) {
        val normalizedUrl = ICalParser.normalizeICalUrl(rawUrl)
        if (normalizedUrl.isBlank() ||
            (!normalizedUrl.startsWith("http://", ignoreCase = true) &&
                !normalizedUrl.startsWith("https://", ignoreCase = true))
        ) {
            return@withContext Result.failure(IllegalArgumentException("請輸入有效的 http://、https:// 或 webcal:// 行事曆網址"))
        }

        return@withContext try {
            val client = OkHttpClient.Builder()
                .addInterceptor(NetworkTrafficGuard.createInterceptor())
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()

            val request = Request.Builder()
                .url(normalizedUrl)
                .header("User-Agent", "CampusFlow-Public/${com.example.BuildConfig.VERSION_NAME} Android")
                .header("Accept", "text/calendar, text/plain, */*")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IOException("伺服器回應 HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                if (!body.contains("BEGIN:VCALENDAR", ignoreCase = true)) {
                    return@withContext Result.failure(IllegalArgumentException("網址回傳內容非標準 iCalendar (.ics) 格式"))
                }
                val parsed = ICalParser.parse(body, sourceLabel).map {
                    it.copy(
                        sourceId = sourceId,
                        sourceLabel = sourceLabel,
                        colorHex = colorHex
                    )
                }
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncSingleICalSubscription(subId: String): Result<List<CalendarEvent>> = withContext(Dispatchers.IO) {
        val current = getICalSubscriptions().toMutableList()
        val idx = current.indexOfFirst { it.id == subId }
        if (idx < 0) return@withContext Result.failure(IllegalArgumentException("找不到指定的日曆訂閱"))
        val sub = current[idx]
        val res = downloadAndParseICal(sub.url, sub.name, sub.id, sub.colorHex)
        res.fold(
            onSuccess = { parsed ->
                val now = System.currentTimeMillis()
                saveEventsForSubscription(sub.id, parsed)
                current[idx] = sub.copy(
                    lastSyncTimestamp = now,
                    lastSyncError = "",
                    eventCount = parsed.size
                )
                saveICalSubscriptions(current)
                icalLastSyncTimestamp = now
                icalLastSyncError = ""
                val merged = rebuildMergedActiveCalendarEvents(current)
                Result.success(merged)
            },
            onFailure = { err ->
                val errMsg = err.localizedMessage ?: "行事曆下載失敗"
                current[idx] = sub.copy(lastSyncError = errMsg)
                saveICalSubscriptions(current)
                icalLastSyncError = errMsg
                Result.failure(err)
            }
        )
    }

    /**
     * Syncs the preset calendar registry from GitHub `main/calendars.json` (updating any
     * matching subscribed calendars' URL/name and recording schema version updates) and then
     * syncs all currently enabled iCal subscriptions with partial-success resilience.
     */
    suspend fun syncAllEnabledICalSubscriptions(): ICalMultiSyncSummary = withContext(Dispatchers.IO) {
        // 1. Refresh preset catalog from GitHub main branch to detect URL changes or schema updates
        when (val catalogRes = com.example.util.PresetCalendarManager.fetchCatalogFromGitHub()) {
            is com.example.util.PresetCalendarFetchResult.Success -> {
                val catalog = catalogRes.catalog
                remoteCalendarCatalogVersion = catalog.version
                if (!catalog.requiresAppUpdate) {
                    applyCatalogUpdatesToExistingSubscriptions(catalog.calendars)
                }
            }
            is com.example.util.PresetCalendarFetchResult.Error -> {
                // Keep existing subscriptions if GitHub is temporarily unreachable
            }
        }

        val current = getICalSubscriptions().toMutableList()
        var enabledCount = 0
        var successCount = 0
        val failedNames = mutableListOf<String>()
        val now = System.currentTimeMillis()

        for (i in current.indices) {
            val sub = current[i]
            if (!sub.isEnabled) continue
            enabledCount++
            val res = downloadAndParseICal(sub.url, sub.name, sub.id, sub.colorHex)
            res.fold(
                onSuccess = { parsed ->
                    saveEventsForSubscription(sub.id, parsed)
                    current[i] = sub.copy(
                        lastSyncTimestamp = now,
                        lastSyncError = "",
                        eventCount = parsed.size
                    )
                    successCount++
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "連線失敗"
                    current[i] = sub.copy(lastSyncError = msg)
                    failedNames.add("${sub.name}($msg)")
                }
            )
        }

        saveICalSubscriptions(current)
        if (successCount > 0) {
            icalLastSyncTimestamp = now
            icalLastSyncError = if (failedNames.isEmpty()) "" else "部分失敗：${failedNames.joinToString("、")}"
        } else if (failedNames.isNotEmpty()) {
            icalLastSyncError = failedNames.joinToString("、")
        }
        val merged = rebuildMergedActiveCalendarEvents(current)
        ICalMultiSyncSummary(
            enabledCount = enabledCount,
            successCount = successCount,
            failedNames = failedNames,
            activeEvents = merged
        )
    }

    fun applyCatalogUpdatesToExistingSubscriptions(entries: List<com.example.util.PresetCalendarEntry>) {
        val current = getICalSubscriptions().toMutableList()
        if (current.isEmpty() || entries.isEmpty()) return
        val byId = entries.associateBy { it.id }
        var changed = false
        for (i in current.indices) {
            val sub = current[i]
            val preset = byId[sub.id] ?: continue
            val newName = preset.name.trim().ifBlank { sub.name }
            val newUrl = preset.icsUrl.trim().ifBlank { sub.url }
            if (sub.name != newName || !sub.url.equals(newUrl, ignoreCase = true)) {
                current[i] = sub.copy(name = newName, url = newUrl)
                changed = true
            }
        }
        if (changed) {
            saveICalSubscriptions(current)
        }
    }

    fun subscribePresetCalendars(entries: List<com.example.util.PresetCalendarEntry>): List<ICalSubscription> {
        val current = getICalSubscriptions().toMutableList()
        entries.forEach { preset ->
            val existingIdx = current.indexOfFirst {
                it.id == preset.id || it.url.equals(preset.icsUrl.trim(), ignoreCase = true)
            }
            val color = ICalSubscription.COLOR_PALETTE[current.size.coerceAtLeast(0) % ICalSubscription.COLOR_PALETTE.size].second
            val sub = ICalSubscription(
                id = preset.id,
                name = preset.name.trim().ifBlank { preset.school.ifBlank { "學校行事曆" } },
                url = preset.icsUrl.trim(),
                colorHex = if (existingIdx >= 0) current[existingIdx].colorHex else color,
                isEnabled = true
            )
            if (existingIdx >= 0) {
                current[existingIdx] = current[existingIdx].copy(
                    id = sub.id,
                    name = sub.name,
                    url = sub.url,
                    isEnabled = true
                )
            } else {
                current.add(sub)
            }
        }
        saveICalSubscriptions(current)
        rebuildMergedActiveEvents(current)
        return current
    }

    suspend fun fetchICalFromUrl(rawUrl: String): Result<List<CalendarEvent>> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        val existing = getICalSubscriptions()
        val matched = existing.firstOrNull { it.url.equals(trimmed, ignoreCase = true) }
        val targetSub = matched ?: ICalSubscription(
            id = if (existing.isEmpty()) "legacy_default" else "sub_${System.currentTimeMillis()}",
            name = "學校行事曆",
            url = trimmed,
            colorHex = ICalSubscription.COLOR_PALETTE[existing.size % ICalSubscription.COLOR_PALETTE.size].second,
            isEnabled = true
        )
        val res = downloadAndParseICal(targetSub.url, targetSub.name, targetSub.id, targetSub.colorHex)
        res.fold(
            onSuccess = { parsed ->
                val now = System.currentTimeMillis()
                val updated = existing.toMutableList()
                val idx = updated.indexOfFirst { it.id == targetSub.id }
                val finalSub = targetSub.copy(
                    lastSyncTimestamp = now,
                    lastSyncError = "",
                    eventCount = parsed.size
                )
                if (idx >= 0) updated[idx] = finalSub else updated.add(finalSub)
                saveEventsForSubscription(targetSub.id, parsed)
                saveICalSubscriptions(updated)
                icalLastSyncTimestamp = now
                icalLastSyncError = ""
                val merged = rebuildMergedActiveCalendarEvents(updated)
                Result.success(merged)
            },
            onFailure = { err ->
                icalLastSyncError = err.localizedMessage ?: "行事曆下載失敗"
                Result.failure(err)
            }
        )
    }

    fun clearICalSubscription() {
        prefs.edit()
            .remove("ical_subscription_url")
            .remove("ical_subscriptions_json")
            .remove("ical_events_by_sub_json")
            .remove("ical_cached_events_json")
            .remove("ical_last_sync_timestamp")
            .remove("ical_last_sync_error")
            .putBoolean("calendar_auto_sync_enabled", false)
            .apply()
    }

    // ==================== V4: Independent Notification Settings ====================

    var morningCourseNotifEnabled: Boolean
        get() = prefs.getBoolean("morning_course_notif_enabled", false)
        set(value) = prefs.edit().putBoolean("morning_course_notif_enabled", value).apply()

    var morningCourseNotifHour: Int
        get() = prefs.getInt("morning_course_notif_hour", 7)
        set(value) = prefs.edit().putInt("morning_course_notif_hour", value.coerceIn(0, 23)).apply()

    var morningCourseNotifMinute: Int
        get() = prefs.getInt("morning_course_notif_minute", 0)
        set(value) = prefs.edit().putInt("morning_course_notif_minute", value.coerceIn(0, 59)).apply()

    var morningSkipHolidays: Boolean
        get() = prefs.getBoolean("morning_skip_holidays", true)
        set(value) = prefs.edit().putBoolean("morning_skip_holidays", value).apply()

    var calendarNotifEnabled: Boolean
        get() = prefs.getBoolean("calendar_notif_enabled", false)
        set(value) = prefs.edit().putBoolean("calendar_notif_enabled", value).apply()

    var calendarNotifLeadMinutes: Int
        get() = prefs.getInt("calendar_notif_lead_minutes", 30)
        set(value) = prefs.edit().putInt("calendar_notif_lead_minutes", value.coerceIn(5, 1440)).apply()

    var calendarAutoSyncEnabled: Boolean
        get() = prefs.getBoolean("calendar_auto_sync_enabled", false)
        set(value) = prefs.edit().putBoolean("calendar_auto_sync_enabled", value).apply()

    var calendarAutoSyncFrequencyHours: Int
        get() = prefs.getInt("calendar_auto_sync_frequency_hours", 12).let {
            if (it == 6 || it == 12 || it == 24) it else 12
        }
        set(value) {
            val normalized = when {
                value <= 6 -> 6
                value <= 12 -> 12
                else -> 24
            }
            prefs.edit().putInt("calendar_auto_sync_frequency_hours", normalized).apply()
        }

    fun getNotifiedCalendarEventKeys(): Set<String> {
        return prefs.getStringSet("notified_calendar_event_keys", emptySet()) ?: emptySet()
    }

    fun saveNotifiedCalendarEventKeys(keys: Set<String>) {
        prefs.edit().putStringSet("notified_calendar_event_keys", keys).apply()
    }

    fun scheduleMorningCourseWorker(context: Context, forceTomorrow: Boolean = false) {
        val workManager = try {
            WorkManager.getInstance(context)
        } catch (_: Exception) {
            return
        }
        val workName = "MorningCourseReminderWorker"
        if (!morningCourseNotifEnabled) {
            try {
                workManager.cancelUniqueWork(workName)
            } catch (_: Exception) {}
            return
        }

        val taipeiZone = TimeZone.getTimeZone("Asia/Taipei")
        val now = Calendar.getInstance(taipeiZone)
        val target = Calendar.getInstance(taipeiZone).apply {
            set(Calendar.HOUR_OF_DAY, morningCourseNotifHour)
            set(Calendar.MINUTE, morningCourseNotifMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceTomorrow || timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val delayMillis = (target.timeInMillis - now.timeInMillis).coerceAtLeast(1000L)

        val request = OneTimeWorkRequestBuilder<MorningCourseWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        try {
            workManager.enqueueUniqueWork(
                workName,
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (_: Exception) {}
    }

    fun scheduleCalendarReminderWorker(context: Context) {
        val workManager = try {
            WorkManager.getInstance(context)
        } catch (_: Exception) {
            return
        }
        val workName = "CalendarEventReminderWorker"
        if (!calendarNotifEnabled) {
            try {
                workManager.cancelUniqueWork(workName)
            } catch (_: Exception) {}
            return
        }

        val request = PeriodicWorkRequestBuilder<CalendarReminderWorker>(15, TimeUnit.MINUTES)
            .build()

        try {
            workManager.enqueueUniquePeriodicWork(
                workName,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        } catch (_: Exception) {}
    }

    fun scheduleCalendarAutoSyncWorker(context: Context) {
        val workManager = try {
            WorkManager.getInstance(context)
        } catch (_: Exception) {
            return
        }
        val workName = "CalendarICalAutoSyncWorker"
        if (!calendarAutoSyncEnabled || icalSubscriptionUrl.isBlank()) {
            try {
                workManager.cancelUniqueWork(workName)
            } catch (_: Exception) {}
            return
        }

        val freqHours = calendarAutoSyncFrequencyHours.toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<CalendarSyncWorker>(
            freqHours, TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                15,
                TimeUnit.MINUTES
            )
            .build()

        try {
            workManager.enqueueUniquePeriodicWork(
                workName,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        } catch (_: Exception) {}
    }

    // ==================== Public GitHub Release & README Store ====================

    val isHardwareEncryptedAvailable: Boolean
        get() = securePrefs.isHardwareEncryptedAvailable

    var updateCheckIntervalDays: Int
        get() = updateDocsStore.updateCheckIntervalDays
        set(value) { updateDocsStore.updateCheckIntervalDays = value }

    var lastUpdateCheckTimestamp: Long
        get() = updateDocsStore.lastUpdateCheckTimestamp
        set(value) { updateDocsStore.lastUpdateCheckTimestamp = value }

    var skippedUpdateTag: String
        get() = updateDocsStore.skippedUpdateTag
        set(value) { updateDocsStore.skippedUpdateTag = value }

    var includePrereleaseUpdates: Boolean
        get() = updateDocsStore.includePrereleaseUpdates
        set(value) { updateDocsStore.includePrereleaseUpdates = value }

    // ==================== Live Preliminary Exam Score Setting ====================

    var liveScoreUseWeighted: Boolean
        get() = prefs.getBoolean("live_score_use_weighted", true)
        set(value) { prefs.edit().putBoolean("live_score_use_weighted", value).apply() }

    // ==================== First-Launch Disclaimer & Initial Onboarding ====================

    var hasAcceptedDisclaimer: Boolean
        get() = prefs.getBoolean("has_accepted_disclaimer", false)
        set(value) { prefs.edit().putBoolean("has_accepted_disclaimer", value).apply() }

    var hasCompletedInitialOnboarding: Boolean
        get() = prefs.getBoolean("has_completed_initial_onboarding", false)
        set(value) { prefs.edit().putBoolean("has_completed_initial_onboarding", value).apply() }

    var hasCompletedInitialCalendarSetup: Boolean
        get() = prefs.getBoolean("has_completed_initial_calendar_setup", false)
        set(value) { prefs.edit().putBoolean("has_completed_initial_calendar_setup", value).apply() }

    var remoteCalendarCatalogVersion: Int
        get() = prefs.getInt("remote_calendar_catalog_version", com.example.util.PresetCalendarManager.SUPPORTED_SCHEMA_VERSION)
        set(value) { prefs.edit().putInt("remote_calendar_catalog_version", value).apply() }

    val isCalendarCatalogUpdateRequired: Boolean
        get() = remoteCalendarCatalogVersion > com.example.util.PresetCalendarManager.SUPPORTED_SCHEMA_VERSION

    fun applyInitialOnboardingConfig(
        useWeighted: Boolean,
        deptCode: String,
        themeMode: AppThemeMode,
        cacheDurationDays: Int,
        biometricVerifyIntervalDays: Int
    ) {
        this.liveScoreUseWeighted = useWeighted
        this.schoolDistributionDefaultDeptCode = deptCode.trim().ifEmpty { "0" }
        this.themeMode = themeMode
        this.cacheDurationDays = cacheDurationDays
        this.biometricVerifyIntervalDays = biometricVerifyIntervalDays
        this.isScoreNotificationEnabled = false
        this.hasCompletedInitialOnboarding = true
    }

    fun loadBundledDefaultReadme(): String {
        return try {
            appContext.resources.openRawResource(com.example.R.raw.default_readme)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
        } catch (_: Exception) {
            "# CampusFlow-Public\n\n點擊右上角重新整理按鈕即可從公開儲存庫同步最新使用說明。"
        }
    }
}
