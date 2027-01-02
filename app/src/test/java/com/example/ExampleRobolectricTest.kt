package com.example

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.*
import com.example.data.remote.JuYaoApiService
import com.example.data.repository.ScoreRepository
import com.example.util.BlockedBackgroundTrafficException
import com.example.util.CaptchaRecognizer
import com.example.util.ICalParser
import com.example.util.NetworkTrafficGuard
import com.example.util.ScoreFormatUtils
import com.example.util.TaiwanHolidayProvider
import com.example.util.TrafficOrigin
import com.example.widget.AcademicCalendarWidgetProvider
import com.example.widget.CampusWidgetUpdater
import com.example.widget.TimetableWidgetPhase
import com.example.widget.TodayTimetableWidgetProvider
import com.example.widget.TodoListWidgetProvider
import com.example.worker.CalendarReminderWorker
import com.example.worker.MorningCourseWorker
import com.example.worker.ScoreCheckWorker
import androidx.work.ListenableWorker
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("學伴 CampusFlow", appName)
    }

    @Test
    fun `test unpublished score handling in models`() {
        // Test empty score string
        val unpublished1 = SubjectScore(subject = "物理", score = "")
        assertFalse(unpublished1.isScorePublished)
        assertEquals("未公佈", unpublished1.displayScore)

        val unpublished2 = SubjectScore(subject = "化學", score = "   ")
        assertFalse(unpublished2.isScorePublished)
        assertEquals("未公佈", unpublished2.displayScore)

        val unpublished3 = SubjectScore(subject = "生物", score = "null")
        assertFalse(unpublished3.isScorePublished)
        assertEquals("未公佈", unpublished3.displayScore)

        val unpublished4 = SubjectScore(subject = "地科", score = "--")
        assertFalse(unpublished4.isScorePublished)
        assertEquals("未公佈", unpublished4.displayScore)

        val published = SubjectScore(subject = "數學", score = "88.5")
        assertTrue(published.isScorePublished)
        assertEquals("88.5", published.displayScore)

        val termUnpublished = SubjectTermScore(subject = "英文", score = "")
        assertFalse(termUnpublished.isScorePublished)
        assertEquals("未公佈", termUnpublished.displayScore)
    }

    @Test
    fun `test JuYaoApiService defaults to TCFSH`() {
        val service = JuYaoApiService()
        assertEquals("https://tchs.mlife.org.tw", service.baseUrl)
        assertEquals("193302", service.schoolCode)
    }

    @Test
    fun `test ScoreRepository password persistence and fallback prevention`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        if (repository.isSecureStorageAvailable) {
            repository.rememberPassword = true
            repository.savedPassword = "TestSecretPassword123"
            assertTrue(repository.rememberPassword)
            assertEquals("TestSecretPassword123", repository.savedPassword)

            repository.rememberPassword = false
            repository.savedPassword = ""
            assertFalse(repository.rememberPassword)
            assertEquals("", repository.savedPassword)
        } else {
            // In JVM / Robolectric environment where hardware Keystore is absent,
            // strictly verify that password is NOT persisted in plaintext fallback.
            repository.savedPassword = "TestSecretPassword123"
            assertEquals("", repository.savedPassword)
        }
    }

    @Test
    fun `test CaptchaRecognizer robustness`() = runBlocking {
        // Empty/dummy small bitmap
        val dummy = Bitmap.createBitmap(80, 30, Bitmap.Config.ARGB_8888)
        val result = CaptchaRecognizer.recognize(dummy)
        // Should not crash and return null or empty if no text found
        assertTrue(result == null || result.length == 4)
    }

    @Test
    fun `test theme mode persistence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        repository.themeMode = AppThemeMode.LIGHT
        assertEquals(AppThemeMode.LIGHT, repository.themeMode)

        repository.themeMode = AppThemeMode.DARK
        assertEquals(AppThemeMode.DARK, repository.themeMode)

        repository.themeMode = AppThemeMode.SYSTEM
        assertEquals(AppThemeMode.SYSTEM, repository.themeMode)
    }

    @Test
    fun `test ScoreFormatUtils decimal formatting`() {
        // Round to 2 decimal places with HALF_UP and strip trailing zeros
        assertEquals("84.67", ScoreFormatUtils.formatScoreDecimal("84.666666", 2))
        assertEquals("85", ScoreFormatUtils.formatScoreDecimal("85.000000", 2))
        assertEquals("85.5", ScoreFormatUtils.formatScoreDecimal("85.500000", 2))
        assertEquals("92.12", ScoreFormatUtils.formatScoreDecimal("92.1234", 2))
        assertEquals("78.56", ScoreFormatUtils.formatScoreDecimal("78.555", 2))
        assertEquals("--", ScoreFormatUtils.formatScoreDecimal("", 2))
        assertEquals("--", ScoreFormatUtils.formatScoreDecimal(null, 2))
        assertEquals("--", ScoreFormatUtils.formatScoreDecimal("null", 2))
        assertEquals("--", ScoreFormatUtils.formatScoreDecimal("--", 2))
    }

    @Test
    fun `test ScoreRepository notification preferences and scan logs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        repository.isScoreNotificationEnabled = true
        assertTrue(repository.isScoreNotificationEnabled)
        assertTrue(repository.scanWindowStartTimestamp > 0)

        repository.scanDurationDays = 2
        assertEquals(2, repository.scanDurationDays)

        repository.scanFrequencyHours = 6
        assertEquals(6, repository.scanFrequencyHours)

        repository.clearSystemLogs()
        assertEquals(0, repository.getSystemLogs(SystemLogCategory.SCORE_CHECK).size)

        val log1 = SystemLogEntry(
            category = SystemLogCategory.SCORE_CHECK,
            severity = SystemLogSeverity.SUCCESS,
            title = "發現新成績：國文 85分"
        )
        repository.addSystemLog(log1)

        val logs = repository.getSystemLogs(SystemLogCategory.SCORE_CHECK)
        assertEquals(1, logs.size)
        assertEquals("發現新成績：國文 85分", logs[0].title)
        assertEquals(SystemLogSeverity.SUCCESS, logs[0].severity)

        repository.clearSystemLogs()
        assertEquals(0, repository.getSystemLogs(SystemLogCategory.SCORE_CHECK).size)
    }

    @Test
    fun `test syncCurrentPassword and credential status`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        repository.syncCurrentPassword("SafePass1234", "1103001")
        assertEquals("SafePass1234", repository.savedPassword)
        assertEquals("1103001", repository.savedStudentId)
        assertTrue(repository.hasSavedCredentials)
        assertTrue(repository.rememberPassword)
        assertTrue(repository.rememberStudentId)

        repository.clearSavedCredentials()
        assertEquals("", repository.savedPassword)
        assertFalse(repository.rememberPassword)
    }

    @Test
    fun `test dual monitoring modes and window calculation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // 1. Auto semester items mode always returns true
        repository.scanMonitoringMode = ScanMonitoringMode.AUTO_SEMESTER_ITEMS
        val (autoInWindow, _) = repository.isCurrentlyInExamMonitoringWindow()
        assertTrue(autoInWindow)

        // 2. Custom schedule mode
        repository.scanMonitoringMode = ScanMonitoringMode.CUSTOM_SCHEDULE
        repository.scanDurationDays = 3

        // Empty schedule -> outside window (idle)
        repository.setExamScheduleConfig(ExamScheduleConfig())
        val (emptyInWindow, emptyReason) = repository.isCurrentlyInExamMonitoringWindow()
        assertFalse(emptyInWindow)
        assertTrue(emptyReason.contains("尚未設定任何段考日期"))

        // Set exam 1 date to 2026-10-15
        val config = ExamScheduleConfig(
            exam1 = ExamScheduleItem(1, "第一次期中考", "2026-10-15")
        )
        repository.setExamScheduleConfig(config)

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }

        // Test date on 2026-10-16 10:00 (within 3 days after exam) -> should be true
        val insideMillis = sdf.parse("2026-10-16 10:00:00")!!.time
        val (insideWindow, insideReason) = repository.isCurrentlyInExamMonitoringWindow(insideMillis)
        assertTrue(insideWindow)
        assertTrue(insideReason.contains("第一次期中考"))

        // Test date on 2026-10-25 (outside 3 days) -> should be false (dormant)
        val outsideMillis = sdf.parse("2026-10-25 10:00:00")!!.time
        val (outsideWindow, outsideReason) = repository.isCurrentlyInExamMonitoringWindow(outsideMillis)
        assertFalse(outsideWindow)
        assertTrue(outsideReason.contains("安全休眠"))
    }

    @Test
    fun `test 7-day biometric security lock evaluation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // Given saved credentials
        repository.syncCurrentPassword("Secret123", "1103001")
        assertTrue(repository.hasSavedCredentials)

        val now = 1_700_000_000_000L // arbitrary fixed time
        repository.lastBiometricVerifyTimestamp = now

        // Check within 7 days (e.g. 3 days later)
        val threeDaysLater = now + (3 * 86_400_000L)
        assertFalse(repository.isBiometricLockRequired(threeDaysLater))

        // Check exactly 7 days later
        val sevenDaysLater = now + (7 * 86_400_000L)
        assertTrue(repository.isBiometricLockRequired(sevenDaysLater))

        // Check 8 days later
        val eightDaysLater = now + (8 * 86_400_000L)
        assertTrue(repository.isBiometricLockRequired(eightDaysLater))

        // Re-verifying clears the lock
        repository.markBiometricVerified()
        assertFalse(repository.isBiometricLockRequired(System.currentTimeMillis()))
    }

    @Test
    fun `test 7-day data expiration evaluation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        val now = 1_700_000_000_000L
        repository.lastDataSyncTimestamp = now

        // 4 days later -> not expired
        val fourDaysLater = now + (4 * 86_400_000L)
        assertFalse(repository.isDataExpired(fourDaysLater))

        // 8 days later -> expired
        val eightDaysLater = now + (8 * 86_400_000L)
        assertTrue(repository.isDataExpired(eightDaysLater))

        // Syncing marks data as fresh
        repository.markDataSynced()
        assertFalse(repository.isDataExpired(System.currentTimeMillis()))
    }

    @Test
    fun `test logout thoroughly clears all sensitive data and caches`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // Set up credentials and cache
        repository.savedStudentId = "1103001"
        repository.savedPassword = "TestPassword999"
        repository.lastBiometricVerifyTimestamp = System.currentTimeMillis()
        repository.lastDataSyncTimestamp = System.currentTimeMillis()
        repository.saveBaselineScoresForExam("s1151", "ex1", mapOf("國文" to "90"))
        repository.cachedSemesterGradesJson = "[{\"subject\":\"國文\"}]"

        assertTrue(repository.hasSavedCredentials)
        assertEquals("1103001", repository.savedStudentId)

        // Execute manual logout
        repository.logout(context)

        // Assert all credentials, timestamps, and caches are completely wiped
        assertFalse(repository.hasSavedCredentials)
        assertEquals("", repository.savedStudentId)
        assertEquals("", repository.savedPassword)
        assertEquals(0L, repository.lastBiometricVerifyTimestamp)
        assertEquals(0L, repository.lastDataSyncTimestamp)
        assertTrue(repository.getBaselineScoresForExam("s1151", "ex1").isEmpty())
        assertEquals("", repository.cachedSemesterGradesJson)
        assertEquals("", repository.cachedRewardsJson)
        assertEquals("", repository.cachedAbsencesJson)
        assertEquals(null, repository.getCachedStudentInfo())
        val (sems, selSeme) = repository.getCachedSemesters()
        assertTrue(sems.isEmpty())
        assertEquals(null, selSeme)
    }

    @Test
    fun `test comprehensive offline caching of student data across all tabs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // 1. Student info caching
        val student = StudentInfo(
            studentId = "1103001",
            childId = "1103001",
            name = "王小明",
            seatNumber = "25",
            classNumber = "301",
            schoolCode = "193302",
            schoolName = "臺中一中"
        )
        repository.saveCachedStudentInfo(student)
        val loadedStudent = repository.getCachedStudentInfo()
        assertEquals("王小明", loadedStudent?.name)
        assertEquals("301", loadedStudent?.classNumber)
        assertEquals("25", loadedStudent?.seatNumber)
        assertEquals("1103001", loadedStudent?.studentId)

        // 2. Semesters caching
        val semesters = listOf(
            SemesterInfo(stdSemeId = "sem_113_1", syear = 113, seme = 1, grade = 3),
            SemesterInfo(stdSemeId = "sem_112_2", syear = 112, seme = 2, grade = 2)
        )
        repository.saveCachedSemesters(semesters, "sem_113_1")
        val (cachedSems, cachedSelId) = repository.getCachedSemesters()
        assertEquals(2, cachedSems.size)
        assertEquals("sem_113_1", cachedSelId)
        assertEquals(113, cachedSems[0].syear)

        // 3. Exams caching
        val exams = listOf(
            ExamItem(itemId = "exam_1", year = 113, semester = 1, examName = "第一次期中考"),
            ExamItem(itemId = "exam_2", year = 113, semester = 1, examName = "第二次期中考")
        )
        repository.saveCachedExamsForSemester("sem_113_1", exams, "exam_1")
        val (cachedExams, cachedExamId) = repository.getCachedExamsForSemester("sem_113_1")
        assertEquals(2, cachedExams.size)
        assertEquals("exam_1", cachedExamId)
        assertEquals("第一次期中考", cachedExams[0].examName)

        // 4. Exam details caching
        val examData = FullExamData(
            exam = exams[0],
            stats = ExamStats(
                classRank = "3",
                classCount = "42",
                groupRank = "12",
                groupCount = "380",
                allRank = "15",
                allCount = "800",
                scoreSum = "540.5",
                average = "90.08"
            ),
            subjects = listOf(
                SubjectScore(subject = "國文", score = "88", classAverage = "76.5", credits = "4"),
                SubjectScore(subject = "英文", score = "92", classAverage = "79.0", credits = "4"),
                SubjectScore(subject = "數學甲", score = "95", classAverage = "68.2", credits = "4")
            )
        )
        repository.saveCachedExamDetails("sem_113_1", examData)
        val loadedExamData = repository.getCachedExamDetails("sem_113_1", "exam_1")
        assertEquals("3", loadedExamData?.stats?.classRank)
        assertEquals("90.08", loadedExamData?.stats?.average)
        assertEquals(3, loadedExamData?.subjects?.size)
        assertEquals("國文", loadedExamData?.subjects?.get(0)?.subject)
        assertEquals("88", loadedExamData?.subjects?.get(0)?.score)
        assertEquals("76.5", loadedExamData?.subjects?.get(0)?.classAverage)

        // 5. Semester grades & ranking caching
        val termScores = listOf(
            SubjectTermScore(subject = "國文", score = "87", classRank = "4", classAverage = "78.2", credits = "4"),
            SubjectTermScore(subject = "英文", score = "91", classRank = "2", classAverage = "80.1", credits = "4")
        )
        val termRanking = TermRanking(classRank = "2", groupRank = "8", allRank = "14")
        val gradCredits = listOf(
            GraduationCreditItem(typeName = "必修學分", requiredCredits = "102", observedCredits = "98")
        )
        repository.saveCachedSemesterData("sem_113_1", termScores, termRanking, gradCredits)
        val loadedSemData = repository.getCachedSemesterData("sem_113_1")
        assertEquals(2, loadedSemData?.first?.size)
        assertEquals("87", loadedSemData?.first?.get(0)?.score)
        assertEquals("4", loadedSemData?.first?.get(0)?.classRank)
        assertEquals("2", loadedSemData?.second?.classRank)
        assertEquals("14", loadedSemData?.second?.allRank)
        assertEquals("102", loadedSemData?.third?.get(0)?.requiredCredits)

        // 6. Rewards caching
        val rewards = listOf(
            RewardRecord(
                syear = 113,
                seme = 1,
                fact = "熱心公務服務表現優異",
                desc = "班級幹部表現良好",
                commendation = 1,
                minorMerit = 1
            )
        )
        repository.saveCachedRewards(rewards)
        val loadedRewards = repository.getCachedRewards()
        assertEquals(1, loadedRewards.size)
        assertEquals("熱心公務服務表現優異", loadedRewards[0].fact)
        assertEquals(1, loadedRewards[0].commendation)
        assertEquals(1, loadedRewards[0].minorMerit)

        // 7. Absences caching
        val absences = listOf(
            AbsenceRecord(
                syear = 113,
                seme = 1,
                date = "113-10-18",
                morning = "公假",
                lessons = listOf("公假", "公假", "", "", "", "", "", "")
            )
        )
        repository.saveCachedAbsences(absences)
        val loadedAbsences = repository.getCachedAbsences()
        assertEquals(1, loadedAbsences.size)
        assertEquals("113-10-18", loadedAbsences[0].date)
        assertEquals("公假", loadedAbsences[0].morning)
        assertEquals("公假", loadedAbsences[0].lessons[0])
        assertEquals(3, loadedAbsences[0].nonBlankPeriodsCount)

        // 8. Logout completely clears everything
        repository.logout(context)
        assertEquals(null, repository.getCachedStudentInfo())
        assertEquals(null, repository.getCachedExamDetails("sem_113_1", "exam_1"))
        assertEquals(null, repository.getCachedSemesterData("sem_113_1"))
        assertTrue(repository.getCachedRewards().isEmpty())
        assertTrue(repository.getCachedAbsences().isEmpty())
    }

    @Test
    fun `test app version progression and BuildConfig sync`() {
        assertEquals("1.1.0", BuildConfig.VERSION_NAME)
        assertEquals(5, BuildConfig.VERSION_CODE)
    }

    @Test
    fun `test semantic version numeric comparison handles v prefix and multi-digit segments`() {
        assertTrue(com.example.util.AppUpdateManager.compareVersions("v1.10.0", "v1.2.0") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.10.0", "V4.2.0") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.1.6", "4.1.5") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2", "4.1.9") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta", "4.1.7") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.2", "4.2.0-beta") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.3", "4.2.0-beta.2") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.4", "4.2.0-beta.3") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.5", "4.2.0-beta.4") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.6", "4.2.0-beta.5") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0", "4.2.0-beta.6") > 0)
        assertEquals(0, com.example.util.AppUpdateManager.compareVersions("V4.1.5", "4.1.5"))
        assertEquals(0, com.example.util.AppUpdateManager.compareVersions("v4.1.5", "4.1.5"))
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.1.4", "4.1.5") < 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.1.5", "V4.1.5-beta.1") > 0)
        assertTrue(com.example.util.AppUpdateManager.isNewerVersion("V4.2.0-beta.6", "4.2.0-beta.5"))
        assertTrue(com.example.util.AppUpdateManager.isNewerVersion("V4.2.0", "4.2.0-beta.6"))
        assertFalse(com.example.util.AppUpdateManager.isNewerVersion("V4.1.5", "4.1.5"))
    }

    @Test
    fun `test update check due interval and release json parsing`() {
        val now = 1_800_000_000_000L
        val sixDaysMs = 6L * 24 * 60 * 60 * 1000
        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000

        assertFalse(com.example.util.AppUpdateManager.isCheckDue(0L, intervalDays = 0, nowMs = now))
        assertTrue(com.example.util.AppUpdateManager.isCheckDue(0L, intervalDays = 7, nowMs = now))
        assertFalse(com.example.util.AppUpdateManager.isCheckDue(now - sixDaysMs, intervalDays = 7, nowMs = now))
        assertTrue(com.example.util.AppUpdateManager.isCheckDue(now - sevenDaysMs, intervalDays = 7, nowMs = now))

        val json = """
            {
              "tag_name": "V4.2.0",
              "name": "CampusFlow-Public V4.2.0",
              "body": "1. 修復驗證碼辨識\n2. 效能優化",
              "published_at": "2026-12-06T08:00:00Z",
              "html_url": "https://github.com/419728/CampusFlow-Public/releases/tag/V4.2.0",
              "prerelease": false,
              "assets": [
                {
                  "id": 101,
                  "name": "mapping.txt",
                  "size": 12000,
                  "url": "https://api.github.com/repos/419728/CampusFlow-Public/releases/assets/101",
                  "content_type": "text/plain"
                },
                {
                  "id": 202,
                  "name": "app-release.apk",
                  "size": 14680064,
                  "url": "https://api.github.com/repos/419728/CampusFlow-Public/releases/assets/202",
                  "browser_download_url": "https://github.com/419728/CampusFlow-Public/releases/download/V4.2.0/app-release.apk",
                  "content_type": "application/vnd.android.package-archive"
                }
              ]
            }
        """.trimIndent()

        val parsed = com.example.util.AppUpdateManager.parseLatestReleaseJson(json)
        org.junit.Assert.assertNotNull(parsed)
        assertEquals("V4.2.0", parsed!!.tagName)
        assertTrue(parsed.body.contains("修復驗證碼辨識"))
        org.junit.Assert.assertNotNull(parsed.apkAsset)
        assertEquals("app-release.apk", parsed.apkAsset!!.name)
        assertEquals(202L, parsed.apkAsset!!.id)
        assertEquals(
            "https://github.com/419728/CampusFlow-Public/releases/download/V4.2.0/app-release.apk",
            parsed.apkAsset!!.preferredDownloadUrl()
        )
    }

    @Test
    fun `test offline analytics trend data aggregation without network`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // Clear and prepare 2 exams
        repository.clearAllCache()

        val exam1 = ExamItem("exam_1", 113, 1, "第一次期中考")
        val exam2 = ExamItem("exam_2", 113, 1, "第二次期中考")

        val subjs1 = listOf(
            SubjectScore("數學A", score = "78.0", classAverage = "70.0"),
            SubjectScore("國語文", score = "85.0", classAverage = "82.0")
        )
        val subjs2 = listOf(
            SubjectScore("數學A", score = "92.0", classAverage = "75.0"),
            SubjectScore("國語文", score = "88.0", classAverage = "80.0")
        )

        repository.saveCachedExamDetails("sem_113_1", FullExamData(exam1, ExamStats(classRank = "12"), subjs1))
        repository.saveCachedExamDetails("sem_113_1", FullExamData(exam2, ExamStats(classRank = "3"), subjs2))

        val trendList = repository.getAllCachedExamTrendData()
        assertTrue(trendList.isNotEmpty())

        val mathTrend = trendList.find { it.subjectName == "數學A" }
        assertEquals("數學A", mathTrend?.subjectName)
        assertEquals(2, mathTrend?.validScorePoints?.size)
        assertEquals(92.0, mathTrend?.highestScore ?: 0.0, 0.01)
        assertEquals(78.0, mathTrend?.lowestScore ?: 0.0, 0.01)
        assertEquals(85.0, mathTrend?.averageScore ?: 0.0, 0.01)
        assertEquals(14.0, mathTrend?.latestGrowthDelta ?: 0.0, 0.01) // 92 - 78 = +14

        // Test class rank progression
        val firstRank = mathTrend?.points?.get(0)?.classRank
        val secondRank = mathTrend?.points?.get(1)?.classRank
        assertEquals(12, firstRank)
        assertEquals(3, secondRank)

        repository.clearAllCache()
    }

    @Test
    fun `test myLessons real JuYao structure parsing with o1 to o5 and t1 to t5`() {
        val sampleJson = """
        {
            "data": {
                "pw": "20261102",
                "nw": "20261116",
                "pm": "OCT",
                "nm": "DEC",
                "mh": "NOV",
                "yr": "2026",
                "ds": [
                    "20261109",
                    "20261110",
                    "20261111",
                    "20261112",
                    "20261113",
                    "20261114",
                    "20261115"
                ]
            },
            "dataRows": [
                {
                    "no": "1",
                    "b": "08:00",
                    "e": "08:50",
                    "o1": "英語文",
                    "o2": "物理",
                    "o3": "家政",
                    "o4": "數學",
                    "o5": "國語文",
                    "t1": "教師0",
                    "t2": "教師1",
                    "t3": "教師2",
                    "t4": "教師3",
                    "t5": "教師4",
                    "c1": "1",
                    "c2": "1",
                    "c3": "1",
                    "c4": "1",
                    "c5": "1"
                },
                {
                    "no": "9",
                    "b": "12:00",
                    "e": "13:00",
                    "o1": "",
                    "o2": "",
                    "o3": "",
                    "o4": "",
                    "o5": ""
                }
            ]
        }
        """.trimIndent()

        // Simulate manual parsing logic to ensure robustness
        val json = org.json.JSONObject(sampleJson)
        val dataObj = json.getJSONObject("data")
        val dsArr = dataObj.getJSONArray("ds")
        val dates = mutableListOf<String>()
        for (i in 0 until dsArr.length()) dates.add(dsArr.getString(i))

        val rows = json.getJSONArray("dataRows")
        val parsedLessons = mutableListOf<LessonItem>()
        for (r in 0 until rows.length()) {
            val ro = rows.getJSONObject(r)
            val periodNo = ro.optString("no", "").toIntOrNull() ?: (r + 1)
            val startTime = ro.optString("b", "")
            val endTime = ro.optString("e", "")

            for (day in 1..5) {
                val subj = ro.optString("o$day", "").trim()
                val teacher = ro.optString("t$day", "").trim()
                val code = ro.optString("c$day", "").trim()
                if (subj.isNotBlank()) {
                    parsedLessons.add(
                        LessonItem(
                            periodNo = periodNo,
                            dayOfWeek = day,
                            subjectName = subj,
                            roomOrTeacher = teacher,
                            courseCode = code,
                            startTime = startTime,
                            endTime = endTime
                        )
                    )
                }
            }
        }

        // Period 1 should contain 5 lessons (Monday to Friday)
        assertEquals(5, parsedLessons.size)
        val monLesson = parsedLessons.find { it.dayOfWeek == 1 && it.periodNo == 1 }
        assertEquals("英語文", monLesson?.subjectName)
        assertEquals("教師0", monLesson?.roomOrTeacher)
        assertEquals("08:00", monLesson?.startTime)
        assertEquals("08:50", monLesson?.endTime)

        val friLesson = parsedLessons.find { it.dayOfWeek == 5 && it.periodNo == 1 }
        assertEquals("國語文", friLesson?.subjectName)
        assertEquals("教師4", friLesson?.roomOrTeacher)

        // Period 9 has 0 lessons -> not added
        val lunchLesson = parsedLessons.find { it.periodNo == 9 }
        assertEquals(null, lunchLesson)
    }

    @Test
    fun `test percentile rank definition semantics and per-hundred ranking`() {
        // The user clarified: 年百分比 represents rank in a group of 100 students (e.g. 5 means top 5 / 5th per 100), NOT a percentile rank (PR) where higher means beating more people
        val detailStat = SubjectDetailStat(
            percentileRank = "5",
            classAverage = "80.0",
            standardDeviation = "9.5"
        )
        assertEquals("5", detailStat.percentileRank)
    }

    @Test
    fun `test WeeklyTimetable customization and isolated cache persistence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // Ensure initially null or empty
        repository.clearAllCache()
        val initialTimetable = repository.getWeeklyTimetable()
        assertEquals(null, initialTimetable)

        // Create sample school-synced timetable
        val original = WeeklyTimetable(
            schoolYear = 113,
            semester = 1,
            startDate = "20261102",
            endDate = "20261108",
            lastSyncTimestamp = System.currentTimeMillis(),
            lessons = listOf(
                LessonItem(periodNo = 1, dayOfWeek = 1, subjectName = "國文", roomOrTeacher = "林老師 / 301"),
                LessonItem(periodNo = 2, dayOfWeek = 1, subjectName = "英文", roomOrTeacher = "301"),
                LessonItem(periodNo = 1, dayOfWeek = 2, subjectName = "數學甲", roomOrTeacher = "陳老師"),
                LessonItem(periodNo = 8, dayOfWeek = 5, subjectName = "自習", roomOrTeacher = "")
            )
        )

        repository.saveWeeklyTimetable(original, isOriginalFromSchool = true)
        repository.markDataSynced()

        // Read back
        val loaded = repository.getWeeklyTimetable()
        assertEquals(113, loaded?.schoolYear)
        assertEquals(1, loaded?.semester)
        assertEquals(4, loaded?.lessons?.size)
        assertEquals("國文", loaded?.getLesson(1, 1)?.subjectName)

        // Verify data expiration check
        assertFalse(repository.isDataExpired(System.currentTimeMillis()))

        // Customize lesson: Monday Period 1 changed to "AP微積分"
        val updatedLesson = LessonItem(periodNo = 1, dayOfWeek = 1, subjectName = "AP微積分", roomOrTeacher = "自習教室", isCustomized = true)
        repository.updateLessonItem(updatedLesson)

        val customized = repository.getWeeklyTimetable()
        assertEquals("AP微積分", customized?.getLesson(1, 1)?.subjectName)
        assertEquals("自習教室", customized?.getLesson(1, 1)?.roomOrTeacher)
        assertEquals(true, customized?.getLesson(1, 1)?.isCustomized)
        // Verify other lessons untouched
        assertEquals("英文", customized?.getLesson(1, 2)?.subjectName)

        // Restore to original school timetable
        val restored = repository.restoreToOriginalSchoolTimetable()
        assertEquals("國文", restored?.getLesson(1, 1)?.subjectName)
        val afterRestore = repository.getWeeklyTimetable()
        assertEquals(false, afterRestore?.getLesson(1, 1)?.isCustomized)
        assertEquals("國文", afterRestore?.getLesson(1, 1)?.subjectName)
        assertEquals("林老師 / 301", afterRestore?.getLesson(1, 1)?.roomOrTeacher)

        repository.clearAllCache()
    }

    @Test
    fun `test customizable cache duration settings and expiration logic`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // Default should be 7
        assertEquals(7, repository.cacheDurationDays)

        val now = 1_700_000_000_000L
        repository.lastDataSyncTimestamp = now

        // Set to 3 days
        repository.cacheDurationDays = 3
        assertEquals(3, repository.cacheDurationDays)
        val fourDaysLater = now + (4 * 86_400_000L)
        assertTrue(repository.isDataExpired(fourDaysLater))

        // Set to manual only (-1) -> never auto-expires
        repository.cacheDurationDays = -1
        assertEquals(-1, repository.cacheDurationDays)
        val thirtyDaysLater = now + (30 * 86_400_000L)
        assertFalse(repository.isDataExpired(thirtyDaysLater))

        // Restore default 7
        repository.cacheDurationDays = 7
    }

    @Test
    fun `test customizable biometric verify interval settings and lock logic`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        repository.savedStudentId = "1103001"
        repository.savedPassword = "SecretPassword123"
        assertTrue(repository.hasSavedCredentials)

        val now = 1_700_000_000_000L
        repository.lastBiometricVerifyTimestamp = now

        // Default 7 days
        assertEquals(7, repository.biometricVerifyIntervalDays)
        val eightDaysLater = now + (8 * 86_400_000L)
        assertTrue(repository.isBiometricLockRequired(eightDaysLater))

        // Set to never verify (-1) -> lock is never required
        repository.biometricVerifyIntervalDays = -1
        assertEquals(-1, repository.biometricVerifyIntervalDays)
        assertFalse(repository.isBiometricLockRequired(eightDaysLater))

        // Set to every launch (0) -> always required
        repository.biometricVerifyIntervalDays = 0
        assertEquals(0, repository.biometricVerifyIntervalDays)
        assertTrue(repository.isBiometricLockRequired(now))

        // Set to 14 days
        repository.biometricVerifyIntervalDays = 14
        val tenDaysLater = now + (10 * 86_400_000L)
        assertFalse(repository.isBiometricLockRequired(tenDaysLater))
        val fifteenDaysLater = now + (15 * 86_400_000L)
        assertTrue(repository.isBiometricLockRequired(fifteenDaysLater))

        // Restore default 7
        repository.biometricVerifyIntervalDays = 7
        repository.clearSavedCredentials()
    }

    @Test
    fun `test empty exam subject isolation and no cross-exam contamination`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        val exam1 = ExamItem("exam_1", 113, 1, "第一次段考")
        val exam2 = ExamItem("exam_2", 113, 1, "第二次段考")

        // exam1 has subjects
        val data1 = FullExamData(
            exam = exam1,
            stats = ExamStats(classRank = "5", scoreSum = "450", average = "90"),
            subjects = listOf(SubjectScore("國文", score = "90"))
        )
        repository.saveCachedExamDetails("sem_113_1", data1)

        // exam2 has 0 subjects
        val data2 = FullExamData(
            exam = exam2,
            stats = ExamStats(),
            subjects = emptyList()
        )
        repository.saveCachedExamDetails("sem_113_1", data2)

        val retrieved1 = repository.getCachedExamDetails("sem_113_1", "exam_1")
        val retrieved2 = repository.getCachedExamDetails("sem_113_1", "exam_2")

        assertEquals(1, retrieved1?.subjects?.size)
        assertEquals(0, retrieved2?.subjects?.size)
        // Verify exam2 did not borrow exam1's scores
        assertTrue(retrieved2?.subjects?.isEmpty() == true)

        repository.clearAllCache()
    }

    @Test
    fun `test ScoreDistribution calculations and score bucket localization`() {
        val dist = ScoreDistribution(
            t95 = 2, // 100~95
            t90 = 5, // 94~90
            t85 = 8, // 89~85
            t80 = 10,
            t75 = 6,
            t60 = 4,
            t0 = 1   // 19~0
        )

        assertEquals(36, dist.totalCount)
        assertEquals(10, dist.maxCount)
        assertEquals(17, dist.buckets.size)

        // Locate bucket for 97 -> should be t95 (100~95)
        val bucket97 = dist.findBucketForScore(97.0)
        assertEquals("t95", bucket97?.key)
        assertEquals("100~95", bucket97?.label)

        // Locate bucket for 88.5 -> should be t85 (89~85)
        val bucket88 = dist.findBucketForScore(88.5)
        assertEquals("t85", bucket88?.key)
        assertEquals("89~85", bucket88?.label)

        // Locate bucket for 15.0 -> should be t0 (19~0)
        val bucket15 = dist.findBucketForScore(15.0)
        assertEquals("t0", bucket15?.key)
        assertEquals("19~0", bucket15?.label)

        // null score
        assertEquals(null, dist.findBucketForScore(null))
    }

    @Test
    fun `test SubjectDetailStat formatting and details check`() {
        val statWithData = SubjectDetailStat(
            classAverage = "76.5",
            classHighMark = "92.0",
            passRate = "0.85",
            standardDeviation = "11.23",
            percentileRank = "95",
            distribution = ScoreDistribution(t95 = 3)
        )

        assertTrue(statWithData.hasDetails)
        assertEquals(76.5, statWithData.numericClassAverage!!, 0.001)
        assertEquals(92.0, statWithData.numericClassHighMark!!, 0.001)
        assertEquals(11.23, statWithData.numericStandardDeviation!!, 0.001)
        assertEquals("85%", statWithData.formattedPassRate)

        val statEmpty = SubjectDetailStat()
        assertFalse(statEmpty.hasDetails)
        assertEquals("--", statEmpty.formattedPassRate)
    }

    @Test
    fun `test persistence of statistical metrics and distribution in ScoreRepository`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        val dist = ScoreDistribution(t95 = 4, t90 = 7, t85 = 12, t80 = 8)
        val detailStat = SubjectDetailStat(
            classAverage = "82.4",
            classHighMark = "96.0",
            passRate = "0.92",
            standardDeviation = "8.45",
            percentileRank = "98",
            distribution = dist
        )

        val subject = SubjectScore(
            subject = "高一英文",
            score = "91.5",
            classAverage = "82.4",
            credits = "4",
            detailStat = detailStat
        )

        val examData = FullExamData(
            exam = ExamItem("exam_midterm_1", 113, 1, "第一次期中考"),
            stats = ExamStats(classRank = "2", scoreSum = "91.5", average = "91.5"),
            subjects = listOf(subject)
        )

        repository.saveCachedExamDetails("sem_113_1", examData)

        val retrieved = repository.getCachedExamDetails("sem_113_1", "exam_midterm_1")
        val retrievedSubj = retrieved?.subjects?.firstOrNull()

        assertEquals("高一英文", retrievedSubj?.subject)
        assertEquals("91.5", retrievedSubj?.score)
        assertEquals("82.4", retrievedSubj?.classAverage)
        assertEquals("96.0", retrievedSubj?.detailStat?.classHighMark)
        assertEquals("0.92", retrievedSubj?.detailStat?.passRate)
        assertEquals("8.45", retrievedSubj?.detailStat?.standardDeviation)
        assertEquals("98", retrievedSubj?.detailStat?.percentileRank)
        assertEquals(31, retrievedSubj?.detailStat?.distribution?.totalCount)
        assertEquals(4, retrievedSubj?.detailStat?.distribution?.t95)
        assertEquals(12, retrievedSubj?.detailStat?.distribution?.t85)

        repository.clearAllCache()
    }

    @Test
    fun `test cross-semester exact subject matching and daily grade isolation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearAllCache()

        // Register semesters with realistic opaque IDs
        repository.saveCachedSemesters(
            listOf(
                SemesterInfo(stdSemeId = "90123", syear = 112, seme = 2, grade = 1),
                SemesterInfo(stdSemeId = "90456", syear = 113, seme = 1, grade = 2)
            ),
            selectedId = "90456"
        )

        // 112-2: 第一次期中考 & 平時成績
        val sem112Mid1 = ExamItem("101", 112, 2, "第一次期中考")
        val sem112Daily = ExamItem("104", 112, 2, "平時成績")
        // 113-1: 第一次期中考 & 平時成績
        val sem113Mid1 = ExamItem("201", 113, 1, "第一次期中考")
        val sem113Daily = ExamItem("204", 113, 1, "平時成績")

        repository.saveCachedExamDetails(
            "90123",
            FullExamData(
                exam = sem112Mid1,
                stats = ExamStats(classRank = "8"),
                subjects = listOf(
                    SubjectScore("數學", score = "80"),
                    SubjectScore("高一數學", score = "70") // Different exact name must NOT merge
                )
            )
        )
        repository.saveCachedExamDetails(
            "90123",
            FullExamData(
                exam = sem112Daily,
                stats = ExamStats(classRank = "5"),
                subjects = listOf(SubjectScore("數學", score = "95"))
            )
        )
        repository.saveCachedExamDetails(
            "90456",
            FullExamData(
                exam = sem113Mid1,
                stats = ExamStats(classRank = "4"),
                subjects = listOf(SubjectScore("數學", score = "90"))
            )
        )
        repository.saveCachedExamDetails(
            "90456",
            FullExamData(
                exam = sem113Daily,
                stats = ExamStats(classRank = "2"),
                subjects = listOf(SubjectScore("數學", score = "99"))
            )
        )

        // Regular exam trends (onlyDailyGrade = false): must exclude 平時成績 & keep exact matching
        val regularTrends = repository.getAllCachedExamTrendData(onlyDailyGrade = false)
        val regularMath = regularTrends.find { it.subjectName == "數學" }
        val regularHigh1Math = regularTrends.find { it.subjectName == "高一數學" }

        assertEquals(2, regularMath?.points?.size)
        assertEquals(1, regularHigh1Math?.points?.size)
        assertEquals("112學年度 第2學期", regularMath?.points?.get(0)?.semesterFullName)
        assertEquals("113學年度 第1學期", regularMath?.points?.get(1)?.semesterFullName)
        assertEquals(80.0, regularMath?.points?.get(0)?.score ?: 0.0, 0.01)
        assertEquals(90.0, regularMath?.points?.get(1)?.score ?: 0.0, 0.01)
        assertFalse(regularMath?.points?.any { it.isDailyGrade } == true)

        // Daily grade trends (onlyDailyGrade = true): must only include 平時成績
        val dailyTrends = repository.getAllCachedExamTrendData(onlyDailyGrade = true)
        val dailyMath = dailyTrends.find { it.subjectName == "數學" }
        assertEquals(2, dailyMath?.points?.size)
        assertEquals(95.0, dailyMath?.points?.get(0)?.score ?: 0.0, 0.01)
        assertEquals(99.0, dailyMath?.points?.get(1)?.score ?: 0.0, 0.01)
        assertTrue(dailyMath?.points?.all { it.isDailyGrade } == true)

        // Semester trends using opaque stdSemeId mapped via getCachedSemesters()
        repository.saveCachedSemesterData(
            "90123",
            listOf(SubjectTermScore("數學", score = "84")),
            TermRanking(classRank = "6"),
            emptyList()
        )
        repository.saveCachedSemesterData(
            "90456",
            listOf(SubjectTermScore("數學", score = "91")),
            TermRanking(classRank = "3"),
            emptyList()
        )
        val semTrends = repository.getAllCachedSemesterTrendData()
        val semMath = semTrends.find { it.subjectName == "數學" }
        assertEquals(2, semMath?.points?.size)
        assertEquals("112學年度 第2學期", semMath?.points?.get(0)?.semesterFullName)
        assertEquals("113學年度 第1學期", semMath?.points?.get(1)?.semesterFullName)
        assertEquals(84.0, semMath?.points?.get(0)?.score ?: 0.0, 0.01)
        assertEquals(91.0, semMath?.points?.get(1)?.score ?: 0.0, 0.01)

        repository.clearAllCache()
    }

    @Test
    fun `test JuYao Login HTML toast and var message error extraction`() {
        val service = JuYaoApiService()

        val wrongPassHtml = """
            <html><head><script>
            var message = '帳號或密碼錯誤';
            </script></head><body>
            <div id="toastmsg" class="alert alert-danger"><span id="toast">帳號或密碼錯誤</span></div>
            </body></html>
        """.trimIndent()
        val res1 = service.parseLoginErrorFromHtml(wrongPassHtml)
        assertEquals("帳號或密碼錯誤", res1.message)
        assertEquals(LoginErrorType.WRONG_PASSWORD_OR_ACCOUNT, res1.errorType)

        val jsOnlyCaptchaHtml = """
            <html><head><script>
            var message = '驗證碼錯誤，請重新輸入';
            </script></head><body></body></html>
        """.trimIndent()
        val res2 = service.parseLoginErrorFromHtml(jsOnlyCaptchaHtml)
        assertEquals("驗證碼錯誤，請重新輸入", res2.message)
        assertEquals(LoginErrorType.WRONG_VALIDATE_CODE, res2.errorType)

        val lockedHtml = """
            <div id="toastmsg"><span id="toast">密碼錯誤3次，將鎖定15分鐘，請稍後再登入。</span></div>
        """.trimIndent()
        val res3 = service.parseLoginErrorFromHtml(lockedHtml)
        assertEquals("密碼錯誤3次，將鎖定15分鐘，請稍後再登入。", res3.message)
        assertEquals(LoginErrorType.TOO_MANY_ATTEMPTS, res3.errorType)
    }

    @Test
    fun `test ICalParser RFC5545 folded lines all-day dates UTC and webcal normalization`() {
        assertEquals(
            "https://school.edu.tw/cal.ics",
            ICalParser.normalizeICalUrl("webcal://school.edu.tw/cal.ics")
        )
        assertEquals(
            "https://school.edu.tw/cal.ics",
            ICalParser.normalizeICalUrl("webcals://school.edu.tw/cal.ics")
        )

        val icsSample = (
            "BEGIN:VCALENDAR\r\n" +
                "VERSION:2.0\r\n" +
                "BEGIN:VEVENT\r\n" +
                "UID:ev-open-day\r\n" +
                "DTSTART;VALUE=DATE:20260901\r\n" +
                "DTEND;VALUE=DATE:20260902\r\n" +
                "SUMMARY:115學年度第一學期開學日\\, 正式上課\r\n" +
                "DESCRIPTION:請準時到校\r\n" +
                "LOCATION:本校大禮堂\r\n" +
                "END:VEVENT\r\n" +
                "BEGIN:VEVENT\r\n" +
                "UID:ev-holiday\r\n" +
                "DTSTART;VALUE=DATE:20261112\r\n" +
                "SUMMARY:校慶補假\r\n" +
                " " + "（全校停課一天）\r\n" +
                "END:VEVENT\r\n" +
                "BEGIN:VEVENT\r\n" +
                "UID:ev-utc\r\n" +
                "DTSTART:20261015T001000Z\r\n" +
                "DTEND:20261015T021000Z\r\n" +
                "SUMMARY:第一次段考國文科\r\n" +
                "END:VEVENT\r\n" +
                "END:VCALENDAR\r\n"
            )

        val parsed = ICalParser.parse(icsSample)
        assertEquals(3, parsed.size)

        val openDay = parsed.find { it.uid == "ev-open-day" }!!
        assertEquals("115學年度第一學期開學日, 正式上課", openDay.title)
        assertEquals("請準時到校", openDay.description)
        assertEquals("本校大禮堂", openDay.location)
        assertTrue(openDay.isAllDay)
        assertFalse(openDay.isHoliday)
        // Exclusive DTEND 20260902 should NOT overlap 2026-09-02
        assertTrue(TaiwanHolidayProvider.dateOverlapsEvent("2026-09-01", openDay))
        assertFalse(TaiwanHolidayProvider.dateOverlapsEvent("2026-09-02", openDay))

        val holidayEv = parsed.find { it.uid == "ev-holiday" }!!
        assertEquals("校慶補假（全校停課一天）", holidayEv.title)
        assertTrue(holidayEv.isHoliday)

        val timedEv = parsed.find { it.uid == "ev-utc" }!!
        assertFalse(timedEv.isAllDay)
        // 00:10 UTC = 08:10 Asia/Taipei on 2026-10-15
        assertEquals("2026-10-15", TaiwanHolidayProvider.formatDateKey(timedEv.startMillis))
    }

    @Test
    fun `test TaiwanHolidayProvider 2026 national holidays and iCal holiday detection`() {
        // 2026-10-09 is National Day observed holiday, 2026-10-10 is Double Ten Day
        val oct9 = TaiwanHolidayProvider.getHolidayStatus("2026-10-09")
        assertTrue(oct9.isHoliday)
        assertTrue(oct9.reason.contains("國慶"))

        val oct10 = TaiwanHolidayProvider.getHolidayStatus("2026-10-10")
        assertTrue(oct10.isHoliday)
        assertEquals("國慶日", oct10.holidayName)

        // 2026-09-28 Teachers' Day (Monday)
        val sep28 = TaiwanHolidayProvider.getHolidayStatus("2026-09-28")
        assertTrue(sep28.isHoliday)
        assertEquals("教師節", sep28.holidayName)

        // Normal weekday 2026-10-14 (Wednesday) without iCal holiday
        val oct14 = TaiwanHolidayProvider.getHolidayStatus("2026-10-14")
        assertFalse(oct14.isHoliday)

        // With iCal school holiday event overlapping 2026-10-14
        val startCal = TaiwanHolidayProvider.parseDateKeyToCalendar("2026-10-14")!!.timeInMillis
        val iCalHoliday = CalendarEvent(
            uid = "school-rest",
            title = "段考後補假",
            startMillis = startCal,
            endMillis = startCal + 3_600_000L,
            isAllDay = true,
            isHoliday = true
        )
        val oct14WithICal = TaiwanHolidayProvider.getHolidayStatus("2026-10-14", listOf(iCalHoliday))
        assertTrue(oct14WithICal.isHoliday)
        assertTrue(oct14WithICal.reason.contains("段考後補假"))
    }

    @Test
    fun `test To-Do CRUD sorting and preservation across school logout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.saveTodoItems(emptyList())

        val urgentTodo = TodoItem(
            id = "todo_1",
            title = "準備第一次段考數學",
            category = TodoCategory.EXAM,
            subject = "數學",
            dueTimestamp = 1_800_000_000_000L,
            priority = TodoPriority.URGENT
        )
        val normalTodo = TodoItem(
            id = "todo_2",
            title = "國文學習單",
            category = TodoCategory.HOMEWORK,
            subject = "國文",
            dueTimestamp = 1_800_100_000_000L,
            priority = TodoPriority.LOW
        )
        repository.upsertTodoItem(normalTodo)
        val listAfterAdd = repository.upsertTodoItem(urgentTodo)
        assertEquals(2, listAfterAdd.size)
        assertEquals("todo_1", listAfterAdd[0].id)

        // Complete todo_1 -> moves after incomplete todo_2
        val afterComplete = repository.toggleTodoCompleted("todo_1")
        assertEquals("todo_2", afterComplete[0].id)
        assertTrue(afterComplete[1].isCompleted)

        // Logout clears school credentials & caches, NOT personal To-Dos
        repository.savedStudentId = "1103001"
        repository.logout(context)
        assertEquals(2, repository.getTodoItems().size)

        repository.deleteTodoItem("todo_1")
        repository.deleteTodoItem("todo_2")
        assertTrue(repository.getTodoItems().isEmpty())
    }

    @Test
    fun `test single-pass getAllCachedExamTrendDataSplit matches filtered calls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearAllCache()

        repository.saveCachedSemesters(
            listOf(SemesterInfo(stdSemeId = "s1131", syear = 113, seme = 1, grade = 2)),
            selectedId = "s1131"
        )
        repository.saveCachedExamDetails(
            "s1131",
            FullExamData(
                exam = ExamItem("e1", 113, 1, "第一次段考"),
                stats = ExamStats(classRank = "4"),
                subjects = listOf(SubjectScore("物理", score = "86"))
            )
        )
        repository.saveCachedExamDetails(
            "s1131",
            FullExamData(
                exam = ExamItem("e2", 113, 1, "平時成績"),
                stats = ExamStats(classRank = "2"),
                subjects = listOf(SubjectScore("物理", score = "94"))
            )
        )

        val (splitRegular, splitDaily) = repository.getAllCachedExamTrendDataSplit()
        assertEquals(repository.getAllCachedExamTrendData(onlyDailyGrade = false), splitRegular)
        assertEquals(repository.getAllCachedExamTrendData(onlyDailyGrade = true), splitDaily)
        assertEquals(86.0, splitRegular.first().points.first().score!!, 0.01)
        assertEquals(94.0, splitDaily.first().points.first().score!!, 0.01)

        repository.clearAllCache()
    }

    @Test
    fun `test independent notification toggles and MorningCourseWorker holiday skip logic`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        // Reset all 3 independent toggles
        repository.morningCourseNotifEnabled = false
        repository.calendarNotifEnabled = false
        repository.isScoreNotificationEnabled = false

        // Toggling morning course leaves others false
        repository.morningCourseNotifEnabled = true
        repository.morningCourseNotifHour = 6
        repository.morningCourseNotifMinute = 45
        repository.morningSkipHolidays = true
        assertTrue(repository.morningCourseNotifEnabled)
        assertEquals(6, repository.morningCourseNotifHour)
        assertEquals(45, repository.morningCourseNotifMinute)
        assertFalse(repository.calendarNotifEnabled)
        assertFalse(repository.isScoreNotificationEnabled)

        // Toggling calendar notification works independently
        repository.calendarNotifEnabled = true
        repository.calendarNotifLeadMinutes = 60
        assertTrue(repository.calendarNotifEnabled)
        assertEquals(60, repository.calendarNotifLeadMinutes)
        assertFalse(repository.isScoreNotificationEnabled)

        // Verify MorningCourseWorker skips on national holiday (2026-10-09 Friday observed National Day)
        val timetable = WeeklyTimetable(
            schoolYear = 115,
            semester = 1,
            lessons = listOf(
                LessonItem(periodNo = 1, dayOfWeek = 3, subjectName = "英文", roomOrTeacher = "王老師", startTime = "08:00"),
                LessonItem(periodNo = 2, dayOfWeek = 3, subjectName = "數學", roomOrTeacher = "陳老師", startTime = "09:00"),
                LessonItem(periodNo = 1, dayOfWeek = 5, subjectName = "物理", roomOrTeacher = "林老師", startTime = "08:00")
            )
        )
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }
        val holidayMorning = sdf.parse("2026-10-09 07:00")!!.time
        val (shouldSendOnHoliday, holidayMsg) = MorningCourseWorker.buildTodayCourseDigest(
            timetable = timetable,
            iCalEvents = emptyList(),
            skipHolidays = true,
            nowMillis = holidayMorning
        )
        assertFalse(shouldSendOnHoliday)
        assertTrue(holidayMsg.first.contains("休假不提醒"))

        // Verify MorningCourseWorker sends digest on normal Wednesday (2026-10-14)
        val normalWedMorning = sdf.parse("2026-10-14 07:00")!!.time
        val (shouldSendWed, wedMsg) = MorningCourseWorker.buildTodayCourseDigest(
            timetable = timetable,
            iCalEvents = emptyList(),
            skipHolidays = true,
            nowMillis = normalWedMorning
        )
        assertTrue(shouldSendWed)
        assertTrue(wedMsg.first.contains("週三 今日共 2 節課"))
        assertTrue(wedMsg.second.contains("英文"))
        assertTrue(wedMsg.second.contains("數學"))

        repository.morningCourseNotifEnabled = false
        repository.calendarNotifEnabled = false
    }

    @Test
    fun `test custom school building launcher icon resources and widget drawables exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val res = context.resources
        val pkg = context.packageName

        assertTrue(res.getIdentifier("ic_school_building_fg", "drawable", pkg) != 0)
        assertTrue(res.getIdentifier("ic_launcher_foreground", "drawable", pkg) != 0)
        assertTrue(res.getIdentifier("ic_launcher_background", "drawable", pkg) != 0)
        assertTrue(res.getIdentifier("ic_launcher", "mipmap", pkg) != 0)
        assertTrue(res.getIdentifier("ic_launcher_round", "mipmap", pkg) != 0)

        // Ensure widget string descriptions and layouts resolve cleanly
        assertTrue(context.getString(R.string.widget_timetable_desc).isNotBlank())
        assertTrue(context.getString(R.string.widget_todo_desc).isNotBlank())
        assertTrue(context.getString(R.string.widget_academic_calendar_desc).isNotBlank())
    }

    @Test
    fun `test Home Screen Widgets models 2-decimal average rounding and interactive Todo toggle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearAllCache()
        repository.saveTodoItems(emptyList())
        repository.clearICalSubscription()

        // 1. Timetable Widget Model: Normal weekday vs Holiday
        val timetable = WeeklyTimetable(
            schoolYear = 115,
            semester = 1,
            lessons = listOf(
                LessonItem(periodNo = 1, dayOfWeek = 3, subjectName = "國文", roomOrTeacher = "王老師", startTime = "08:00"),
                LessonItem(periodNo = 2, dayOfWeek = 3, subjectName = "數學甲", roomOrTeacher = "陳老師", startTime = "09:00"),
                LessonItem(periodNo = 9, dayOfWeek = 3, subjectName = "午休", roomOrTeacher = "", startTime = "12:00"),
                LessonItem(periodNo = 1, dayOfWeek = 5, subjectName = "物理", roomOrTeacher = "林老師", startTime = "08:00")
            )
        )
        repository.saveWeeklyTimetable(timetable, isOriginalFromSchool = true)

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }
        val wedMillis = sdf.parse("2026-10-14 08:30")!!.time
        val wedModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, wedMillis)
        assertFalse(wedModel.isHoliday)
        assertEquals(2, wedModel.totalLessonCount)
        assertEquals(2, wedModel.visibleLessons.size)
        assertEquals("國文", wedModel.visibleLessons[0].subjectName)
        assertEquals("數學甲", wedModel.visibleLessons[1].subjectName)

        // Holiday (2026-10-09 observed National Day) switches Timetable widget to holiday mode
        val holidayMillis = sdf.parse("2026-10-09 08:30")!!.time
        val holidayModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, holidayMillis)
        assertTrue(holidayModel.isHoliday)
        assertTrue(holidayModel.visibleLessons.isEmpty())

        // 2. Interactive To-Do Widget Model & Broadcast Toggle
        repository.upsertTodoItem(
            TodoItem(
                id = "w_todo_1",
                title = "物理實驗報告",
                category = TodoCategory.REPORT,
                subject = "物理",
                priority = TodoPriority.URGENT
            )
        )
        val beforeToggle = CampusWidgetUpdater.buildTodoWidgetModel(repository)
        assertEquals(1, beforeToggle.pendingCount)
        assertEquals("w_todo_1", beforeToggle.visibleTodos[0].id)

        val toggleIntent = Intent(context, TodoListWidgetProvider::class.java).apply {
            action = TodoListWidgetProvider.ACTION_TOGGLE_TODO
            putExtra(TodoListWidgetProvider.EXTRA_TODO_ID, "w_todo_1")
        }
        TodoListWidgetProvider().onReceive(context, toggleIntent)

        val afterToggle = CampusWidgetUpdater.buildTodoWidgetModel(repository)
        assertEquals(0, afterToggle.pendingCount)
        assertTrue(afterToggle.visibleTodos.isEmpty())
        assertTrue(repository.getTodoItems().first { it.id == "w_todo_1" }.isCompleted)

        // 3. Academic & Calendar Widget Model (verifies 2-decimal rounding & upcoming events)
        repository.saveCachedExamDetails(
            "sem_115_1",
            FullExamData(
                exam = ExamItem("ex_mid1", 115, 1, "第一次期中考"),
                stats = ExamStats(classRank = "3", allRank = "18", average = "84.666666"),
                subjects = listOf(SubjectScore("物理", score = "89"))
            )
        )
        val oct5Millis = sdf.parse("2026-10-05 09:00")!!.time
        val iCalEvent = CalendarEvent(
            uid = "ev-midterm",
            title = "第一次期中考週",
            startMillis = sdf.parse("2026-10-15 08:00")!!.time,
            endMillis = sdf.parse("2026-10-16 17:00")!!.time,
            isAllDay = false,
            isHoliday = false
        )
        repository.saveCachedCalendarEvents(listOf(iCalEvent))

        val academicModel = CampusWidgetUpdater.buildAcademicCalendarWidgetModel(repository, oct5Millis)
        assertEquals("第一次期中考", academicModel.examTitle)
        assertEquals("84.67分", academicModel.formattedAverage)
        assertEquals("班排 3 · 校排 18", academicModel.rankText)
        assertTrue(academicModel.upcomingItems.isNotEmpty())
        assertTrue(academicModel.upcomingItems.any { it.title == "國慶日" && it.isHoliday })
        assertTrue(academicModel.upcomingItems.any { it.title == "第一次期中考週" })

        // Clean up
        repository.clearAllCache()
        repository.saveTodoItems(emptyList())
        repository.clearICalSubscription()
    }

    @Test
    fun `test Minimal Focus timetable widget transitions across all daily phases`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearAllCache()
        repository.clearICalSubscription()

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }

        // Empty timetable on a school day -> NO_DATA phase
        val noDataModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, sdf.parse("2026-10-14 08:30")!!.time)
        assertEquals(TimetableWidgetPhase.NO_DATA, noDataModel.phase)

        val timetable = WeeklyTimetable(
            schoolYear = 115,
            semester = 1,
            lessons = listOf(
                LessonItem(periodNo = 1, dayOfWeek = 3, subjectName = "國語文", roomOrTeacher = "王老師", startTime = "08:10", endTime = "09:00"),
                LessonItem(periodNo = 2, dayOfWeek = 3, subjectName = "數學甲", roomOrTeacher = "陳老師", startTime = "09:10", endTime = "10:00"),
                LessonItem(periodNo = 9, dayOfWeek = 3, subjectName = "午休", roomOrTeacher = "", startTime = "12:00", endTime = "13:00"),
                LessonItem(periodNo = 5, dayOfWeek = 3, subjectName = "物理", roomOrTeacher = "林老師", startTime = "13:10", endTime = "14:00")
            )
        )
        repository.saveWeeklyTimetable(timetable, isOriginalFromSchool = true)

        // 1. Before school (07:30 on Wed 2026-10-14)
        val beforeModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, sdf.parse("2026-10-14 07:30")!!.time)
        assertEquals(TimetableWidgetPhase.BEFORE_SCHOOL, beforeModel.phase)
        assertEquals(null, beforeModel.currentLesson)
        assertEquals("國語文", beforeModel.nextLesson?.lesson?.subjectName)
        assertEquals("尚未開課", beforeModel.currentStatusBadge)

        // 2. In class Period 1 (08:30) -> current=國語文, next=數學甲
        val inClassModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, sdf.parse("2026-10-14 08:30")!!.time)
        assertEquals(TimetableWidgetPhase.IN_CLASS, inClassModel.phase)
        assertEquals("國語文", inClassModel.currentLesson?.lesson?.subjectName)
        assertEquals("數學甲", inClassModel.nextLesson?.lesson?.subjectName)
        assertEquals("上課中", inClassModel.currentStatusBadge)

        // 3. Break time (09:05 between Period 1 and Period 2) -> current=null, next=數學甲
        val breakModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, sdf.parse("2026-10-14 09:05")!!.time)
        assertEquals(TimetableWidgetPhase.BREAK_TIME, breakModel.phase)
        assertEquals(null, breakModel.currentLesson)
        assertEquals("數學甲", breakModel.nextLesson?.lesson?.subjectName)
        assertEquals("下課休息", breakModel.currentStatusBadge)

        // 4. Lunch break (12:25) -> next=物理
        val lunchModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, sdf.parse("2026-10-14 12:25")!!.time)
        assertEquals(TimetableWidgetPhase.LUNCH_BREAK, lunchModel.phase)
        assertEquals("物理", lunchModel.nextLesson?.lesson?.subjectName)
        assertEquals("午休時間", lunchModel.currentStatusBadge)

        // 5. After school (14:20) -> phase=AFTER_SCHOOL, next=null
        val afterModel = CampusWidgetUpdater.buildTimetableWidgetModel(repository, sdf.parse("2026-10-14 14:20")!!.time)
        assertEquals(TimetableWidgetPhase.AFTER_SCHOOL, afterModel.phase)
        assertEquals(null, afterModel.currentLesson)
        assertEquals(null, afterModel.nextLesson)
        assertEquals("今日放學", afterModel.currentStatusBadge)

        repository.clearAllCache()
    }

    @Test
    fun `test NetworkTrafficGuard strictly blocks unauthorized background traffic`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearSystemLogs()

        // By default, autoRefreshExpiredDataEnabled is false & score notification is false
        assertFalse(repository.autoRefreshExpiredDataEnabled)
        repository.isScoreNotificationEnabled = false

        // 1. OFFLINE_WORKER is always blocked
        var offlineBlocked = false
        try {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.OFFLINE_WORKER) {
                NetworkTrafficGuard.assertRequestAllowed("https://school.edu.tw/cal.ics")
            }
        } catch (_: BlockedBackgroundTrafficException) {
            offlineBlocked = true
        }
        assertTrue(offlineBlocked)

        // 2. AUTHORIZED_SCORE_WORKER is blocked when score_notification_enabled is FALSE
        var scoreDisabledBlocked = false
        try {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.AUTHORIZED_SCORE_WORKER) {
                NetworkTrafficGuard.assertRequestAllowed("https://tchs.mlife.org.tw/score")
            }
        } catch (_: BlockedBackgroundTrafficException) {
            scoreDisabledBlocked = true
        }
        assertTrue(scoreDisabledBlocked)

        // 3a. Explicit UNKNOWN_BACKGROUND is strictly blocked
        var unknownOriginBlocked = false
        try {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.UNKNOWN_BACKGROUND) {
                NetworkTrafficGuard.assertRequestAllowed("https://tchs.mlife.org.tw/silent")
            }
        } catch (_: BlockedBackgroundTrafficException) {
            unknownOriginBlocked = true
        }
        assertTrue(unknownOriginBlocked)

        // 3b. Untagged WorkManager background thread ("WM.task-1") is auto-classified & blocked
        var wmThreadBlocked = false
        val bgThread = Thread({
            try {
                NetworkTrafficGuard.assertRequestAllowed("https://tchs.mlife.org.tw/wm_silent")
            } catch (_: BlockedBackgroundTrafficException) {
                wmThreadBlocked = true
            }
        }, "WM.task-1")
        bgThread.start()
        bgThread.join(3000)
        assertTrue(wmThreadBlocked)

        // Verify Traffic Guard recorded all 4 blocked attempts into System Logs
        val guardLogs = repository.getSystemLogs(SystemLogCategory.TRAFFIC_GUARD)
        assertEquals(4, guardLogs.size)
        assertTrue(guardLogs.all { it.severity == SystemLogSeverity.BLOCKED })

        // 4. USER_FOREGROUND is always allowed
        NetworkTrafficGuard.withOrigin(TrafficOrigin.USER_FOREGROUND) {
            NetworkTrafficGuard.assertRequestAllowed("https://tchs.mlife.org.tw/manual")
        }

        // 5. AUTHORIZED_SCORE_WORKER is allowed when score_notification_enabled is TRUE
        repository.isScoreNotificationEnabled = true
        NetworkTrafficGuard.withOrigin(TrafficOrigin.AUTHORIZED_SCORE_WORKER) {
            NetworkTrafficGuard.assertRequestAllowed("https://tchs.mlife.org.tw/score")
        }

        repository.isScoreNotificationEnabled = false
        repository.clearSystemLogs()
    }

    @Test
    fun `test SystemLogEntry legacy migration filtering and export formatting`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearSystemLogs()

        // 1. Seed legacy scan_logs_history JSON and verify auto-migration into unified system logs
        val prefs = context.getSharedPreferences("school_system_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString(
            "scan_logs_history",
            """[{"id":"legacy_1","timestamp":1760000000000,"status":"SUCCESS_NEW_SCORE","summary":"發現新段考成績：國文 90","detail":"學期 115-1"}]"""
        ).apply()
        repository.migrateLegacyScanLogsIfNeeded()

        val scoreLogs = repository.getSystemLogs(SystemLogCategory.SCORE_CHECK)
        assertEquals(1, scoreLogs.size)
        assertEquals(SystemLogSeverity.SUCCESS, scoreLogs[0].severity)
        assertEquals("scan_legacy_1", scoreLogs[0].id)
        assertFalse(prefs.contains("scan_logs_history"))

        // 2. Add Notification & School Sync logs and check category filtering
        repository.addSystemLog(
            SystemLogEntry(
                id = "notif_1",
                timestamp = 1_760_000_100_000L,
                category = SystemLogCategory.NOTIFICATION,
                severity = SystemLogSeverity.SUCCESS,
                title = "已發送晨間今日課程通知",
                detail = "週三今日共 7 節課"
            )
        )
        repository.addSystemLog(
            SystemLogEntry(
                id = "sync_1",
                timestamp = 1_760_000_200_000L,
                category = SystemLogCategory.SCHOOL_SYNC,
                severity = SystemLogSeverity.SUCCESS,
                title = "手動連線校務系統同步完成",
                detail = "段考：第二次期中考",
                durationMs = 420L
            )
        )

        val allLogs = repository.getSystemLogs(SystemLogCategory.ALL)
        assertEquals(3, allLogs.size)
        assertEquals("sync_1", allLogs[0].id)
        assertEquals("notif_1", allLogs[1].id)
        assertEquals("scan_legacy_1", allLogs[2].id)

        assertEquals(1, repository.getSystemLogs(SystemLogCategory.NOTIFICATION).size)
        assertEquals(1, repository.getSystemLogs(SystemLogCategory.SCHOOL_SYNC).size)

        // 3. Verify export text includes formatted timestamps, durations, and category labels
        val exportText = repository.buildSystemLogsExportText(SystemLogCategory.ALL)
        assertTrue(exportText.contains("學伴 CampusFlow 系統運作與連線日誌"))
        assertTrue(exportText.contains("[420ms]"))
        assertTrue(exportText.contains("已發送晨間今日課程通知"))
        assertTrue(exportText.contains("發現新段考成績"))

        repository.clearSystemLogs()
    }

    @Test
    fun `test ScoreCheckWorker target exam resolution and per-exam baseline isolation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearAllCache()

        val exams = listOf(
            ExamItem("ex1", 115, 1, "第一次期中考"),
            ExamItem("ex_daily", 115, 1, "第一次平時考"),
            ExamItem("ex2", 115, 1, "第二次期中考"),
            ExamItem("ex3", 115, 1, "期末考")
        )

        // 1. User selects 2nd Midterm explicitly by ID -> resolves 2nd Midterm, NOT 1st
        val byId = ScoreCheckWorker.resolveTargetExam(exams, "ex2", "第二次期中考", 2)
        assertEquals("ex2", byId?.itemId)

        // 2. User selects 2nd Midterm by order (e.g. new semester with different itemId) -> resolves ex2
        val byOrder = ScoreCheckWorker.resolveTargetExam(exams, "old_sem_id", "第二次期中考", 2)
        assertEquals("ex2", byOrder?.itemId)

        // 3. LATEST (order=0) skips daily grades and resolves newest regular exam (期末考)
        val byLatest = ScoreCheckWorker.resolveTargetExam(exams, "", "", TargetExamOrder.LATEST.orderIndex)
        assertEquals("ex3", byLatest?.itemId)

        // 4. If portal only has 1st Midterm so far, targeting 2nd Midterm returns null instead of falling back to 1st
        val onlyFirstPortal = listOf(ExamItem("ex1", 115, 1, "第一次期中考"))
        val waitingForSecond = ScoreCheckWorker.resolveTargetExam(onlyFirstPortal, "", "第二次段考", 2)
        assertNull(waitingForSecond)

        // 5. Per-exam baseline cache strictly isolates 1st Midterm vs 2nd Midterm
        repository.saveBaselineScoresForExam("s1151", "ex1", mapOf("國文" to "88", "數學" to "92"))
        repository.saveBaselineScoresForExam("s1151", "ex2", mapOf("國文" to ""))

        val base1 = repository.getBaselineScoresForExam("s1151", "ex1")
        val base2 = repository.getBaselineScoresForExam("s1151", "ex2")
        assertEquals("88", base1["國文"])
        assertEquals("", base2["國文"])
        assertNull(base2["數學"])

        repository.clearAllCache()
    }

    @Test
    fun `test Calendar auto-sync allowlist and mandatory background HTTP connection audit logs`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearSystemLogs()
        repository.clearICalSubscription()
        repository.isScoreNotificationEnabled = false
        repository.calendarAutoSyncEnabled = false

        // 1. Verify frequency normalization strictly clamps to 6 / 12 / 24h
        repository.calendarAutoSyncFrequencyHours = 6
        assertEquals(6, repository.calendarAutoSyncFrequencyHours)
        repository.calendarAutoSyncFrequencyHours = 12
        assertEquals(12, repository.calendarAutoSyncFrequencyHours)
        repository.calendarAutoSyncFrequencyHours = 24
        assertEquals(24, repository.calendarAutoSyncFrequencyHours)

        // 2. AUTHORIZED_CALENDAR_SYNC_WORKER blocked when toggle is OFF or URL is blank
        var blockedOff = false
        try {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.AUTHORIZED_CALENDAR_SYNC_WORKER) {
                NetworkTrafficGuard.assertRequestAllowed("https://calendar.school.edu.tw/basic.ics")
            }
        } catch (_: BlockedBackgroundTrafficException) {
            blockedOff = true
        }
        assertTrue(blockedOff)

        repository.calendarAutoSyncEnabled = true
        repository.icalSubscriptionUrl = ""
        var blockedBlankUrl = false
        try {
            NetworkTrafficGuard.withOrigin(TrafficOrigin.AUTHORIZED_CALENDAR_SYNC_WORKER) {
                NetworkTrafficGuard.assertRequestAllowed("https://calendar.school.edu.tw/basic.ics")
            }
        } catch (_: BlockedBackgroundTrafficException) {
            blockedBlankUrl = true
        }
        assertTrue(blockedBlankUrl)
        assertEquals(2, repository.getSystemLogs(SystemLogCategory.TRAFFIC_GUARD).size)

        // 3. When enabled + valid URL, OkHttpClient using NetworkTrafficGuard.createInterceptor()
        // MUST log every permitted background connection with HTTP status and duration
        repository.icalSubscriptionUrl = "https://calendar.school.edu.tw/basic.ics"
        repository.isScoreNotificationEnabled = true

        val stubClient = OkHttpClient.Builder()
            .addInterceptor(NetworkTrafficGuard.createInterceptor())
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("OK".toResponseBody(null))
                    .build()
            }
            .build()

        NetworkTrafficGuard.withOrigin(TrafficOrigin.AUTHORIZED_CALENDAR_SYNC_WORKER) {
            val req = Request.Builder().url("https://calendar.school.edu.tw/basic.ics").get().build()
            stubClient.newCall(req).execute().close()
        }
        NetworkTrafficGuard.withOrigin(TrafficOrigin.AUTHORIZED_SCORE_WORKER) {
            val req = Request.Builder().url("https://tchs.mlife.org.tw/A0410S_Item_select.action").post(
                okhttp3.FormBody.Builder().build()
            ).build()
            stubClient.newCall(req).execute().close()
        }

        val calLogs = repository.getSystemLogs(SystemLogCategory.CALENDAR_WIDGET)
        assertEquals(1, calLogs.size)
        assertTrue(calLogs[0].title.contains("GET /basic.ics (HTTP 200)"))
        assertTrue(calLogs[0].detail.contains("授權背景行事曆同步"))
        assertTrue((calLogs[0].durationMs ?: -1L) >= 0L)

        val scoreConnLogs = repository.getSystemLogs(SystemLogCategory.SCORE_CHECK)
        assertEquals(1, scoreConnLogs.size)
        assertTrue(scoreConnLogs[0].title.contains("POST /A0410S_Item_select.action (HTTP 200)"))
        assertTrue(scoreConnLogs[0].detail.contains("授權背景成績檢查"))

        repository.isScoreNotificationEnabled = false
        repository.clearICalSubscription()
        repository.clearSystemLogs()
    }

    @Test
    fun `test compact widget 4x2 default and 3x1 adaptive limits`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.saveTodoItems(emptyList())

        // Ultra-compact (<88dp, 3x1) vs compact 4x2 (88..154dp) vs expanded (>=155dp)
        assertFalse(CampusWidgetUpdater.isUltraCompactHeight(0))
        assertTrue(CampusWidgetUpdater.isUltraCompactHeight(56))
        assertFalse(CampusWidgetUpdater.isUltraCompactHeight(108))

        assertEquals(3, CampusWidgetUpdater.computeVisibleTodoLimit(0))
        assertEquals(2, CampusWidgetUpdater.computeVisibleTodoLimit(60))
        assertEquals(3, CampusWidgetUpdater.computeVisibleTodoLimit(110))
        assertEquals(5, CampusWidgetUpdater.computeVisibleTodoLimit(180))

        assertEquals(2, CampusWidgetUpdater.computeVisibleCalendarLimit(0))
        assertEquals(0, CampusWidgetUpdater.computeVisibleCalendarLimit(60))
        assertEquals(2, CampusWidgetUpdater.computeVisibleCalendarLimit(110))
        assertEquals(3, CampusWidgetUpdater.computeVisibleCalendarLimit(180))

        (1..5).forEach { i ->
            repository.upsertTodoItem(
                TodoItem(id = "wt_$i", title = "待辦_$i", category = TodoCategory.HOMEWORK)
            )
        }
        val compactModel = CampusWidgetUpdater.buildTodoWidgetModel(repository, maxVisible = 2)
        assertEquals(5, compactModel.pendingCount)
        assertEquals(2, compactModel.visibleTodos.size)
        assertEquals(3, compactModel.overflowCount)

        val normalModel = CampusWidgetUpdater.buildTodoWidgetModel(repository, maxVisible = 3)
        assertEquals(3, normalModel.visibleTodos.size)
        assertEquals(2, normalModel.overflowCount)

        repository.saveTodoItems(emptyList())
    }

    @Test
    fun `test in-app overwriteSavedPassword resets failures and updates credentials`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        repository.savedStudentId = "1103001"
        repository.consecutiveScanFailures = 2
        repository.overwriteSavedPassword("  NewSchoolPwd!88  ", "1103001")

        assertEquals(0, repository.consecutiveScanFailures)
        assertEquals("NewSchoolPwd!88", repository.currentSessionPassword)
        if (repository.isSecureStorageAvailable) {
            assertEquals("NewSchoolPwd!88", repository.savedPassword)
            assertTrue(repository.rememberPassword)
        }

        repository.clearSavedCredentials()
    }

    @Test
    fun `test ScoreCheckWorker immediately disables monitoring on bad password or lockout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearSystemLogs()

        // 1. WRONG_PASSWORD_OR_ACCOUNT -> stops immediately, no retry, sends alert
        repository.isScoreNotificationEnabled = true
        repository.consecutiveScanFailures = 1
        var alertTitle: String? = null
        val wrongPwdResult = ScoreCheckWorker.handleLoginErrorDecision(
            context = context,
            repository = repository,
            error = LoginResult.Error("帳號或密碼錯誤", LoginErrorType.WRONG_PASSWORD_OR_ACCOUNT),
            origin = TrafficOrigin.AUTHORIZED_SCORE_WORKER,
            elapsedMs = 210L
        ) { _, title, _ -> alertTitle = title }

        assertEquals(ListenableWorker.Result.failure(), wrongPwdResult)
        assertFalse(repository.isScoreNotificationEnabled)
        assertEquals(0, repository.consecutiveScanFailures)
        assertEquals("請更新校務登入密碼", alertTitle)

        // 2. TOO_MANY_ATTEMPTS -> stops immediately, no retry
        repository.isScoreNotificationEnabled = true
        val lockoutResult = ScoreCheckWorker.handleLoginErrorDecision(
            context = context,
            repository = repository,
            error = LoginResult.Error("密碼錯誤3次，將鎖定15分鐘", LoginErrorType.TOO_MANY_ATTEMPTS),
            origin = TrafficOrigin.AUTHORIZED_SCORE_WORKER,
            elapsedMs = 150L
        ) { _, _, _ -> }

        assertEquals(ListenableWorker.Result.failure(), lockoutResult)
        assertFalse(repository.isScoreNotificationEnabled)

        // 3. Transient server error -> retries and keeps monitoring enabled
        repository.isScoreNotificationEnabled = true
        val transientResult = ScoreCheckWorker.handleLoginErrorDecision(
            context = context,
            repository = repository,
            error = LoginResult.Error("連線逾時", LoginErrorType.REMOTE_SERVER_ERROR),
            origin = TrafficOrigin.AUTHORIZED_SCORE_WORKER,
            elapsedMs = 5000L
        ) { _, _, _ -> }

        assertEquals(ListenableWorker.Result.retry(), transientResult)
        assertTrue(repository.isScoreNotificationEnabled)
        assertEquals(1, repository.consecutiveScanFailures)

        repository.isScoreNotificationEnabled = false
        repository.consecutiveScanFailures = 0
        repository.clearSystemLogs()
    }

    @Test
    fun `test CalendarReminderWorker post-start jitter grace and all-day daytime anchor`() {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }

        // 1. Timed event at 14:00 ~ 15:00 with 15 min lead:
        //    Triggers at 13:45 (lead), still triggers at 14:10 (within 15-min post-start WorkManager jitter),
        //    stops at 14:20, and deduplicates once notified.
        val timedEvent = CalendarEvent(
            uid = "ev-timed",
            title = "週會演講",
            startMillis = sdf.parse("2026-10-20 14:00")!!.time,
            endMillis = sdf.parse("2026-10-20 15:00")!!.time,
            isAllDay = false
        )
        assertTrue(
            CalendarReminderWorker.shouldTriggerReminder(
                timedEvent, sdf.parse("2026-10-20 14:10")!!.time, leadMinutes = 15, emptySet()
            )
        )
        assertFalse(
            CalendarReminderWorker.shouldTriggerReminder(
                timedEvent, sdf.parse("2026-10-20 14:20")!!.time, leadMinutes = 15, emptySet()
            )
        )
        assertFalse(
            CalendarReminderWorker.shouldTriggerReminder(
                timedEvent,
                sdf.parse("2026-10-20 14:10")!!.time,
                leadMinutes = 15,
                setOf("ev-timed_${timedEvent.startMillis}")
            )
        )

        // 2. All-day event anchored at 08:00 Taipei:
        //    Does NOT fire at 00:05 midnight, DOES fire around 07:45 with 30-min lead.
        val allDayEvent = CalendarEvent(
            uid = "ev-allday",
            title = "校慶園遊會",
            startMillis = sdf.parse("2026-10-24 00:00")!!.time,
            endMillis = sdf.parse("2026-10-25 00:00")!!.time,
            isAllDay = true
        )
        assertFalse(
            CalendarReminderWorker.shouldTriggerReminder(
                allDayEvent, sdf.parse("2026-10-24 00:05")!!.time, leadMinutes = 30, emptySet()
            )
        )
        assertTrue(
            CalendarReminderWorker.shouldTriggerReminder(
                allDayEvent, sdf.parse("2026-10-24 07:45")!!.time, leadMinutes = 30, emptySet()
            )
        )
    }

    @Test
    fun `test getLatestCachedExamDetails preserves newest semester when browsing older semester`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearAllCache()

        repository.saveCachedSemesters(
            listOf(
                SemesterInfo("sem_114_1", syear = 114, seme = 1, grade = 2),
                SemesterInfo("sem_113_2", syear = 113, seme = 2, grade = 1)
            ),
            selectedId = "sem_114_1"
        )

        // Save newer semester exam first
        repository.saveCachedExamDetails(
            "sem_114_1",
            FullExamData(
                exam = ExamItem("e_new", 114, 1, "第一次期中考"),
                stats = ExamStats(average = "91.5"),
                subjects = listOf(SubjectScore("國文", score = "91.5"))
            )
        )
        // Then browse/save an older semester exam
        repository.saveCachedExamDetails(
            "sem_113_2",
            FullExamData(
                exam = ExamItem("e_old", 113, 2, "期末考"),
                stats = ExamStats(average = "78.0"),
                subjects = listOf(SubjectScore("國文", score = "78.0"))
            )
        )

        val latest = repository.getLatestCachedExamDetails()
        assertEquals("e_new", latest?.exam?.itemId)
        assertEquals(114, latest?.exam?.year)
        assertEquals("91.5", latest?.stats?.average)

        repository.clearAllCache()
    }

    @Test
    fun `test JuYaoApiService timetable parser handles Chinese labels without colliding with Period 5`() {
        val service = JuYaoApiService()
        assertEquals(9, service.parsePeriodNumber("午休", 4))
        assertEquals(0, service.parsePeriodNumber("早修", 0))
        assertEquals(5, service.parsePeriodNumber("第5節", 5))
        assertEquals(6, service.parsePeriodNumber("六", 5))

        val payloadJson = """
        {
          "data": {"ds": ["20261012", "20261016"]},
          "dataRows": [
            {"no": "早修", "b": "07:30", "e": "08:00", "o1": "英文聽力", "t1": "陳老師"},
            {"no": "午休", "b": "12:00", "e": "13:00", "o1": "午餐午休", "t1": ""},
            {"no": "5", "b": "13:10", "e": "14:00", "o1": "高二物理", "t1": "林老師"}
          ]
        }
        """.trimIndent()

        val parsed = service.parseTimetableResponse(payloadJson)!!
        assertEquals(3, parsed.lessons.size)
        val morning = parsed.lessons.find { it.subjectName == "英文聽力" }
        val lunch = parsed.lessons.find { it.subjectName == "午餐午休" }
        val period5 = parsed.lessons.find { it.subjectName == "高二物理" }

        assertEquals(0, morning?.periodNo)
        assertEquals(9, lunch?.periodNo)
        assertEquals(5, period5?.periodNo)
        // Verify getLesson(1, 5) returns Physics, not overwritten by Lunch
        assertEquals("高二物理", parsed.getLesson(1, 5)?.subjectName)
    }

    @Test
    fun `test getLatestPublishedExamSummary ignores unpublished newer exam and supports subject average fallback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearAllCache()

        repository.saveCachedSemesters(
            listOf(
                SemesterInfo("sem_114_1", syear = 114, seme = 1, grade = 2)
            ),
            selectedId = "sem_114_1"
        )
        repository.saveCachedExamsForSemester(
            "sem_114_1",
            listOf(
                ExamItem("e_1", 114, 1, "第一次定期評量"),
                ExamItem("e_2", 114, 1, "第二次定期評量")
            )
        )

        // Published older exam
        repository.saveCachedExamDetails(
            "sem_114_1",
            FullExamData(
                exam = ExamItem("e_1", 114, 1, "第一次定期評量"),
                stats = ExamStats(average = "86.4"),
                subjects = listOf(SubjectScore("國文", score = "86.4"))
            )
        )
        // Unpublished newer exam (simulates user viewing an exam whose scores aren't released yet)
        repository.saveCachedExamDetails(
            "sem_114_1",
            FullExamData(
                exam = ExamItem("e_2", 114, 1, "第二次定期評量"),
                stats = ExamStats(average = ""),
                subjects = listOf(SubjectScore("國文", score = ""), SubjectScore("數學", score = "--"))
            )
        )

        val summary = repository.getLatestPublishedExamSummary()
        org.junit.Assert.assertNotNull(summary)
        assertEquals("86.4", summary?.average)
        assertEquals("第一次定期評量", summary?.examName)

        // Now publish subject scores for e_2 without stats.average -> should compute fallback mean (80 + 90) / 2 = 85
        repository.saveCachedExamDetails(
            "sem_114_1",
            FullExamData(
                exam = ExamItem("e_2", 114, 1, "第二次定期評量"),
                stats = ExamStats(average = ""),
                subjects = listOf(SubjectScore("國文", score = "80"), SubjectScore("數學", score = "90"))
            )
        )
        val fallbackSummary = repository.getLatestPublishedExamSummary()
        org.junit.Assert.assertNotNull(fallbackSummary)
        assertEquals("85.00", fallbackSummary?.average)
        assertEquals("85", ScoreFormatUtils.formatScoreDecimal(fallbackSummary?.average, 2))
        assertEquals("第二次定期評量", fallbackSummary?.examName)

        repository.clearAllCache()
    }

    @Test
    fun `test multi-iCal legacy single URL migration and toggle filtering`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        repository.clearICalSubscription()

        val sampleEvent = CalendarEvent(
            uid = "ev-legacy-1",
            title = "校慶運動會",
            startMillis = 1_765_000_000_000L,
            endMillis = 1_765_003_600_000L,
            isAllDay = true
        )
        // Seed legacy single URL and cached event
        repository.icalSubscriptionUrl = "https://example.edu.tw/school.ics"
        repository.saveCachedCalendarEvents(listOf(sampleEvent))

        val migrated = repository.getICalSubscriptions()
        assertEquals(1, migrated.size)
        assertEquals("https://example.edu.tw/school.ics", migrated[0].url)
        assertTrue(migrated[0].isEnabled)
        assertEquals(1, repository.getCachedCalendarEvents().size)

        // Disable migrated subscription -> merged active calendar events should be empty
        repository.toggleICalSubscriptionEnabled(migrated[0].id, false)
        assertEquals(0, repository.getCachedCalendarEvents().size)

        // Re-enable -> cached event returns with sourceId preserved
        repository.toggleICalSubscriptionEnabled(migrated[0].id, true)
        val restored = repository.getCachedCalendarEvents()
        assertEquals(1, restored.size)
        assertEquals("校慶運動會", restored[0].title)
        assertEquals(migrated[0].id, restored[0].sourceId)

        repository.clearICalSubscription()
        assertEquals(0, repository.getICalSubscriptions().size)
    }

    @Test
    fun `test MarkdownParser parses headings lists quotes code blocks tables and rejects unsafe links`() {
        val sample = """
            # CampusFlow V4.1.7
            > 支援 **Markdown** 渲染與 `README.md` 同步
            ---
            * 項目一
            1. 編號一
            ```kotlin
            val x = 1
            ```
            | 欄位 | 說明 |
            | :--- | :--- |
            | 校平均 | 82.4 |
            一般段落文字
        """.trimIndent()

        val blocks = com.example.ui.components.MarkdownParser.parseBlocks(sample)
        assertTrue(blocks.any { it is com.example.ui.components.MarkdownBlock.Heading && it.level == 1 && it.text == "CampusFlow V4.1.7" })
        assertTrue(blocks.any { it is com.example.ui.components.MarkdownBlock.Blockquote })
        assertTrue(blocks.any { it is com.example.ui.components.MarkdownBlock.HorizontalRule })
        assertTrue(blocks.any { it is com.example.ui.components.MarkdownBlock.UnorderedListItem && it.text == "項目一" })
        assertTrue(blocks.any { it is com.example.ui.components.MarkdownBlock.OrderedListItem && it.marker == "1." && it.text == "編號一" })
        assertTrue(blocks.any { it is com.example.ui.components.MarkdownBlock.CodeBlock && it.language == "kotlin" && it.code == "val x = 1" })
        val table = blocks.filterIsInstance<com.example.ui.components.MarkdownBlock.Table>().firstOrNull()
        org.junit.Assert.assertNotNull(table)
        assertEquals(listOf("欄位", "說明"), table?.headers)
        assertEquals(listOf("校平均", "82.4"), table?.rows?.firstOrNull())
        assertTrue(blocks.any { it is com.example.ui.components.MarkdownBlock.Paragraph && it.text == "一般段落文字" })

        // Verify URL safety validation
        assertTrue(com.example.ui.components.MarkdownParser.isSafeUrl("https://github.com/419728/CampusFlow-Public"))
        assertTrue(com.example.ui.components.MarkdownParser.isSafeUrl("http://example.com"))
        assertTrue(com.example.ui.components.MarkdownParser.isSafeUrl("mailto:test@example.com"))
        assertFalse(com.example.ui.components.MarkdownParser.isSafeUrl("javascript:alert(1)"))
        assertFalse(com.example.ui.components.MarkdownParser.isSafeUrl("file:///etc/passwd"))
    }

    @Test
    fun `test AppUpdateDocsStore README ETag caching and bundled default fallback`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)
        val store = repository.updateDocsStore
        store.clearReadmeCache()

        assertEquals("", store.cachedReadmeMarkdown)
        assertEquals("", store.cachedReadmeEtag)

        val bundled = repository.loadBundledDefaultReadme()
        assertTrue(bundled.contains("CampusFlow"))

        val t1 = 1_800_000_000_000L
        store.saveReadmeCache("# Remote README", "W/\"abc123\"", t1)
        assertEquals("# Remote README", store.cachedReadmeMarkdown)
        assertEquals("W/\"abc123\"", store.cachedReadmeEtag)
        assertEquals(t1, store.lastReadmeSyncTimestamp)
        assertEquals(t1, store.lastReadmeCheckTimestamp)

        val t2 = t1 + 86_400_000L
        store.markReadmeCheckedNotModified(t2, "W/\"abc123\"")
        assertEquals(t1, store.lastReadmeSyncTimestamp)
        assertEquals(t2, store.lastReadmeCheckTimestamp)

        store.clearReadmeCache()
        assertEquals("", store.cachedReadmeMarkdown)
    }

    @Test
    fun `test DefaultExamScoreMerger prioritizes official API values over preliminary PDF stats`() {
        val official = FullExamData(
            exam = ExamItem("e_1", 114, 1, "第一次定期評量"),
            stats = ExamStats(average = "85.0"),
            subjects = listOf(
                SubjectScore(subject = "國文", score = "88", classAverage = "79.5"),
                SubjectScore(subject = "數學", score = "82", classAverage = "--")
            )
        )
        val preliminary = com.example.data.transcript.PreliminaryExamTranscript(
            stdSemeId = "sem_114_1",
            itemId = "e_1",
            schoolCode = "193302",
            fetchedAtMillis = 1_800_000_000_000L,
            subjects = listOf(
                com.example.data.transcript.PreliminarySubjectStats(
                    subjectName = "國文",
                    classAverage = "78.0",
                    schoolAverage = "76.2",
                    classRank = "4"
                ),
                com.example.data.transcript.PreliminarySubjectStats(
                    subjectName = "數學",
                    classAverage = "71.4",
                    schoolAverage = "68.9",
                    classRank = "9"
                )
            )
        )

        val merged = com.example.data.transcript.DefaultExamScoreMerger.mergeSubjectStats(official, preliminary)
        assertEquals(2, merged.size)

        // Chinese: official classAvg wins over PDF preliminary
        assertEquals("79.5", merged[0].classAverage)
        assertEquals(com.example.data.transcript.ScoreDataSource.OFFICIAL_API, merged[0].classAverageSource)
        assertEquals("76.2", merged[0].schoolAverage)
        assertEquals(com.example.data.transcript.ScoreDataSource.PDF_PRELIMINARY, merged[0].schoolAverageSource)
        assertEquals("4", merged[0].classRank)

        // Math: official classAvg is "--", so PDF preliminary fills in
        assertEquals("71.4", merged[1].classAverage)
        assertEquals(com.example.data.transcript.ScoreDataSource.PDF_PRELIMINARY, merged[1].classAverageSource)
        assertEquals("68.9", merged[1].schoolAverage)
        assertEquals("9", merged[1].classRank)
    }

    @Test
    fun `test ExamReportRequestOptions toFormFields matches A0452R1 HTML contract`() {
        assertEquals(
            listOf("CSV", "PDF", "XLS", "DOCX", "XML", "HTML", "RTF"),
            com.example.util.ExamReportFormat.PRESET_FORMATS.map { it.code }
        )

        val defaultOpts = com.example.util.ExamReportRequestOptions()
        val fields = defaultOpts.toFormFields(
            sessionKey = "sess_abc",
            syear = 115,
            seme = 1,
            itemId = "146"
        )
        assertEquals("sess_abc", fields["session_key"])
        assertEquals("PDF", fields["format"])
        assertEquals("1151", fields["syse"])
        assertEquals("115", fields["syear"])
        assertEquals("1", fields["seme"])
        assertEquals("1", fields["clsType"])
        assertEquals("", fields["nowSyse"])
        assertEquals("", fields["grade"])
        assertEquals("", fields["cls1"])
        assertEquals("", fields["cls2"])
        assertEquals("", fields["seat1"])
        assertEquals("", fields["seat2"])
        assertEquals("", fields["stdNo1"])
        assertEquals("", fields["stdNo2"])
        assertEquals("146", fields["item"])
        assertFalse(fields.containsKey("item2"))
        assertEquals("2", fields["opt"])
        assertEquals("1", fields["stat"])
        assertEquals("", fields["ord"])
        assertEquals("on", fields["chk2"])
        assertEquals("on", fields["chk1"])
        assertEquals("on", fields["chk3"])
        assertFalse(fields.containsKey("rollBack"))
        assertFalse(fields.containsKey("orderG"))
        assertFalse(fields.containsKey("headSign"))
        assertFalse(fields.containsKey("empName"))
        assertFalse(fields.containsKey("typeM"))

        val customOpts = com.example.util.ExamReportRequestOptions(
            format = "DOCX",
            clsType = "2",
            nowSyse = "1151",
            opt = "2",
            stat = "2",
            chk2 = false,
            chk1 = true,
            chk3 = false,
            orderG = true,
            ord = "10",
            rollBack = false,
            headSign = true,
            empName = true,
            typeM = true
        )
        val customFields = customOpts.toFormFields("sess_xyz", 115, 2, "147")
        assertEquals("DOCX", customFields["format"])
        assertEquals("2", customFields["clsType"])
        assertEquals("1151", customFields["nowSyse"])
        assertEquals("2", customFields["opt"])
        assertEquals("2", customFields["stat"])
        assertEquals("10", customFields["ord"])
        assertFalse(customFields.containsKey("chk2"))
        assertEquals("on", customFields["chk1"])
        assertFalse(customFields.containsKey("chk3"))
        assertEquals("Y", customFields["orderG"])
        assertFalse(customFields.containsKey("rollBack"))
        assertEquals("true", customFields["headSign"])
        assertEquals("true", customFields["empName"])
        assertEquals("true", customFields["typeM"])
    }

    @Test
    fun `test ExamReportExporter magic bytes inspection safe filename and cache lifecycle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        com.example.util.ExamReportExporter.clearCache(context)

        // PDF magic bytes override format/MIME accurately
        val pdfBytes = "%PDF-1.4\n%sample".toByteArray(Charsets.US_ASCII)
        val (pdfExt, pdfMime) = com.example.util.ExamReportExporter.inferExtensionAndMime("PDF", "application/octet-stream", pdfBytes)
        assertEquals("pdf", pdfExt)
        assertEquals("application/pdf", pdfMime)
        val pdfInspect = com.example.util.ExamReportExporter.inspectBytes("PDF", "application/pdf", pdfBytes)
        assertNull(pdfInspect.warningMessage)
        assertFalse(pdfInspect.isTextLike)

        // DOCX PK magic bytes resolve to .docx & OpenXML MIME
        val docxBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00)
        val (docxExt, docxMime) = com.example.util.ExamReportExporter.inferExtensionAndMime("DOCX", "application/octet-stream", docxBytes)
        assertEquals("docx", docxExt)
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxMime)
        val docxInspect = com.example.util.ExamReportExporter.inspectBytes("DOCX", docxMime, docxBytes)
        assertTrue(docxInspect.detectedKindLabel.contains("DOCX"))
        assertFalse(docxInspect.isTextLike)

        // XML payload is recognized as text-previewable
        val xmlBytes = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><jasperPrint/>".toByteArray(Charsets.UTF_8)
        val xmlInspect = com.example.util.ExamReportExporter.inspectBytes("XML", "application/xml", xmlBytes)
        assertTrue(xmlInspect.isTextLike)
        assertNull(xmlInspect.warningMessage)

        // HTML returned when CSV was requested -> triggers warning and allows text preview
        val htmlBytes = "<!DOCTYPE html><html><body>Login.action 登入 密碼</body></html>".toByteArray(Charsets.UTF_8)
        val htmlInspect = com.example.util.ExamReportExporter.inspectBytes("CSV", "text/html", htmlBytes)
        assertTrue(htmlInspect.isTextLike)
        assertTrue(htmlInspect.warningMessage?.contains("登入頁面") == true)

        // Safe filename strips illegal characters
        val fileName = com.example.util.ExamReportExporter.buildSafeFileName(
            syear = 115,
            seme = 1,
            examName = "第一次/定期:評量?",
            requestedFormat = "csv",
            extension = "csv"
        )
        assertEquals("115-1_第一次_定期_評量_CSV.csv", fileName)

        // Save to cache & clear cache
        val csvBytes = "\uFEFF科目,成績,班平均\n國文,88,79.5\n".toByteArray(Charsets.UTF_8)
        val saved = com.example.util.ExamReportExporter.saveReportToCache(
            context = context,
            syear = 115,
            seme = 1,
            examName = "第一次段考",
            requestedFormat = "CSV",
            response = com.example.util.RawExamReportResponse(
                httpCode = 200,
                isSuccessful = true,
                contentType = "text/csv; charset=utf-8",
                contentDisposition = "",
                bytes = csvBytes
            )
        )
        assertTrue(java.io.File(saved.filePath).exists())
        assertTrue(saved.isTextPreviewable)
        assertTrue(saved.textPreview.startsWith("科目,成績,班平均"))
        assertNull(saved.warningMessage)

        com.example.util.ExamReportExporter.clearCache(context)
        assertFalse(java.io.File(saved.filePath).exists())
    }

    @Test
    fun `test AppUpdateManager parses Pre-release list and skips drafts`() {
        val releasesJson = """
            [
              {"tag_name": "V4.2.0-beta.9", "draft": true, "prerelease": true, "body": "draft build"},
              {"tag_name": "V4.2.0-beta.4", "draft": false, "prerelease": true, "body": "beta 4"},
              {"tag_name": "V4.1.7", "draft": false, "prerelease": false, "body": "stable 4.1.7"},
              {"tag_name": "V4.2.0-beta.3", "draft": false, "prerelease": true, "body": "beta 3"}
            ]
        """.trimIndent()

        // Include pre-release -> selects V4.2.0-beta.4 (ignoring draft V4.2.0-beta.9)
        val withPre = com.example.util.AppUpdateManager.parseLatestReleaseFromListJson(
            releasesJson,
            includePrerelease = true
        )
        assertEquals("V4.2.0-beta.4", withPre?.tagName)
        assertTrue(withPre?.isPrerelease == true)

        // Exclude pre-release -> selects stable V4.1.7
        val stableOnly = com.example.util.AppUpdateManager.parseLatestReleaseFromListJson(
            releasesJson,
            includePrerelease = false
        )
        assertEquals("V4.1.7", stableOnly?.tagName)
        assertFalse(stableOnly?.isPrerelease == true)

        // Store default behavior on official release build (4.2.0) defaults to false and persists overrides
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ScoreRepository(context)
        repo.updateDocsStore.clearIncludePrereleaseOverride()
        assertFalse(repo.includePrereleaseUpdates)
        repo.includePrereleaseUpdates = true
        assertTrue(repo.includePrereleaseUpdates)
        repo.updateDocsStore.clearIncludePrereleaseOverride()
        assertFalse(repo.includePrereleaseUpdates)
        assertTrue(com.example.data.repository.AppUpdateDocsStore.isPrereleaseVersionName("4.2.0-beta.6"))
        assertFalse(com.example.data.repository.AppUpdateDocsStore.isPrereleaseVersionName("4.2.0"))
    }

    @Test
    fun `test MarkdownParser parses all 5 GitHub Alerts and keeps normal blockquotes intact`() {
        val sample = """
            > [!NOTE]
            > 這是**備註**說明
            
            > [!TIP]
            > 善用 `測試功能` 快速匯出
            
            > [!IMPORTANT]
            > 重要提醒內容
            
            > [!WARNING]
            > 警告訊息第一行
            > 第二行細節
            
            > [!caution]
            > 危險操作請小心
            
            > 一般引文不應被辨識為 Alert
        """.trimIndent()

        val blocks = com.example.ui.components.MarkdownParser.parseBlocks(sample)
        val alerts = blocks.filterIsInstance<com.example.ui.components.MarkdownBlock.Alert>()
        assertEquals(5, alerts.size)
        assertEquals(com.example.ui.components.MarkdownAlertType.NOTE, alerts[0].type)
        assertEquals(listOf("這是**備註**說明"), alerts[0].lines)
        assertEquals(com.example.ui.components.MarkdownAlertType.TIP, alerts[1].type)
        assertEquals(com.example.ui.components.MarkdownAlertType.IMPORTANT, alerts[2].type)
        assertEquals(com.example.ui.components.MarkdownAlertType.WARNING, alerts[3].type)
        assertEquals(listOf("警告訊息第一行", "第二行細節"), alerts[3].lines)
        assertEquals(com.example.ui.components.MarkdownAlertType.CAUTION, alerts[4].type)

        val quotes = blocks.filterIsInstance<com.example.ui.components.MarkdownBlock.Blockquote>()
        assertEquals(1, quotes.size)
        assertEquals(listOf("一般引文不應被辨識為 Alert"), quotes[0].lines)
    }

    @Test
    fun `test GroupDistributionRequestOptions matches A0457R1 HTML contract and optional format`() {
        assertEquals(13, com.example.util.ExamDeptOption.PRESET_OPTIONS.size)
        assertEquals("0", com.example.util.ExamDeptOption.PRESET_OPTIONS.first().code)
        assertEquals("17", com.example.util.ExamDeptOption.PRESET_OPTIONS.last().code)

        // Default omits format completely
        val defaultOpts = com.example.util.GroupDistributionRequestOptions()
        val defaultFields = defaultOpts.toFormFields("sess_a", 115, 1, "146")
        assertEquals("1151", defaultFields["syse"])
        assertEquals("146", defaultFields["item"])
        assertEquals("0", defaultFields["dept"])
        assertEquals("sess_a", defaultFields["session_key"])
        assertFalse(defaultFields.containsKey("format"))

        // With dept and optional format
        val customOpts = com.example.util.GroupDistributionRequestOptions(dept = "16", optionalFormat = "CSV")
        val customFields = customOpts.toFormFields("sess_b", 115, 1, "147")
        assertEquals("1151", customFields["syse"])
        assertEquals("147", customFields["item"])
        assertEquals("16", customFields["dept"])
        assertEquals("sess_b", customFields["session_key"])
        assertEquals("CSV", customFields["format"])
    }

    @Test
    fun `test SchoolDistributionCsvParser parses real A0457R1 spacer-column CSV and matches aliases`() {
        val sampleCsv = """
            ,,,,,,,,,,,,,,,列印日期：100/00/00,,
            ,A0457R1,,,,,,,,,,,,,,,,
            ,,,,xxxxxx高級中等學校,,,,,,,,,,,,,
            ,,,,,,,,,,,,,,,列印時間： 00:00:00,,
            ,,100學年度上學期 一年級 第二次定期評量 類組組距一覽表,,,,,,,,,,,,,,,
            科目,,,平均,,100,99~90,89~80,79~70,69~60,59~50,49~40,39~30,29~20,19~10,,9~0,合計
            國語文,,,60.74,,0,0,13,151,314,216,84,17,4,1,,0,800
            英語文,,,61.52,,2,48,99,124,173,139,117,63,26,9,,0,800
            數學,,,47.78,,0,1,6,50,108,184,229,161,56,7,,1,803
            歷史,,,63.21,,0,15,84,175,238,164,91,23,9,1,,0,800
            地理,,,59.26,,0,0,22,131,259,265,88,29,6,0,,0,800
            公民與社會,,,77.60,,0,25,162,150,51,13,1,0,0,0,,0,402
            物理,,,59.91,,0,1,39,70,105,92,55,26,9,1,,1,399
            化學,,,55.77,,0,1,21,57,83,110,72,36,19,3,,0,402
            生物,,,70.24,,0,9,91,138,87,48,23,5,1,0,,0,402
            地球科學,,,69.00,,2,27,70,100,110,62,20,6,1,0,,0,398
        """.trimIndent()

        val result = com.example.util.SchoolDistributionCsvParser.parseBytes(
            sampleCsv.toByteArray(Charsets.UTF_8)
        )
        assertTrue(result is com.example.util.SchoolDistributionParseResult.Success)
        val success = result as com.example.util.SchoolDistributionParseResult.Success
        assertEquals("100學年度上學期 一年級 第二次定期評量 類組組距一覽表", success.reportTitle)
        assertEquals(10, success.subjects.size)

        // Verify exact parsing across spacer columns (including extra comma before 9~0)
        val chinese = success.subjects[0]
        assertEquals("國語文", chinese.subjectName)
        assertEquals("60.74", chinese.average)
        assertEquals(800, chinese.distribution.totalCount)
        assertEquals(13, chinese.distribution.b80)
        assertEquals(151, chinese.distribution.b70)
        assertEquals(314, chinese.distribution.b60)
        assertEquals(0, chinese.distribution.b0)
        assertEquals(478, chinese.distribution.passCount)

        val math = success.subjects[2]
        assertEquals("數學", math.subjectName)
        assertEquals("47.78", math.average)
        assertEquals(803, math.distribution.totalCount)
        assertEquals(1, math.distribution.b90)
        assertEquals(1, math.distribution.b0)
        assertEquals("99~90", math.distribution.findBucketForScore(92.5)?.label)
        assertEquals("100", math.distribution.findBucketForScore(100.0)?.label)
        assertEquals("9~0", math.distribution.findBucketForScore(5.0)?.label)

        val civics = success.subjects[5]
        assertEquals("公民與社會", civics.subjectName)
        assertEquals("77.60", civics.average)
        assertEquals(402, civics.distribution.totalCount)

        val earthSci = success.subjects[9]
        assertEquals("地球科學", earthSci.subjectName)
        assertEquals("69.00", earthSci.average)
        assertEquals(398, earthSci.distribution.totalCount)
        assertEquals(2, earthSci.distribution.b100)
        assertEquals(Pair(2, 29), earthSci.distribution.cumulativeCountsForBucket("b90"))

        // Verify multi-tier subject alias matching
        assertEquals("國語文", com.example.util.SchoolDistributionCsvParser.findMatchingSubject("國文", success.subjects)?.subjectName)
        assertEquals("英語文", com.example.util.SchoolDistributionCsvParser.findMatchingSubject("英文(必修)", success.subjects)?.subjectName)
        assertEquals("數學", com.example.util.SchoolDistributionCsvParser.findMatchingSubject("數學Ⅰ", success.subjects)?.subjectName)
        assertEquals("公民與社會", com.example.util.SchoolDistributionCsvParser.findMatchingSubject("公民", success.subjects)?.subjectName)
        assertEquals("地球科學", com.example.util.SchoolDistributionCsvParser.findMatchingSubject("地科", success.subjects)?.subjectName)
        assertEquals("物理", com.example.util.SchoolDistributionCsvParser.findMatchingSubject("基礎物理(一)", success.subjects)?.subjectName)

        // Verify login HTML produces clear error
        val htmlErr = com.example.util.SchoolDistributionCsvParser.parseCsvText(
            "<html><body>Login.action 登入 密碼</body></html>"
        )
        assertTrue(htmlErr is com.example.util.SchoolDistributionParseResult.Error)
    }

    @Test
    fun `test SchoolDistributionStore defaults to MANUAL_ONLY dept 0 and clears snapshots on logout`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ScoreRepository(context)
        repo.clearSchoolDistributionCache()

        // Default sync mode MUST be MANUAL_ONLY and default dept MUST be "0"
        assertEquals(SchoolDistributionSyncMode.MANUAL_ONLY, repo.schoolDistributionSyncMode)
        assertEquals("0", repo.schoolDistributionDefaultDeptCode)

        // Switch modes and dept
        repo.schoolDistributionSyncMode = SchoolDistributionSyncMode.ON_EXAM_SWITCH
        assertEquals(SchoolDistributionSyncMode.ON_EXAM_SWITCH, repo.schoolDistributionSyncMode)
        repo.schoolDistributionSyncMode = SchoolDistributionSyncMode.WITH_MANUAL_FULL_SYNC
        assertEquals(SchoolDistributionSyncMode.WITH_MANUAL_FULL_SYNC, repo.schoolDistributionSyncMode)
        repo.schoolDistributionDefaultDeptCode = "16"
        assertEquals("16", repo.schoolDistributionDefaultDeptCode)

        // Save snapshot and verify round-trip serialization
        val snap = ExamSchoolDistributionSnapshot(
            stdSemeId = "sem_115_1",
            itemId = "147",
            syear = 115,
            seme = 1,
            examName = "第二次定期評量",
            deptCode = "0",
            deptLabel = "0.不分類組",
            reportTitle = "類組組距一覽表",
            fetchedAtMillis = 1_800_000_000_000L,
            subjects = listOf(
                SchoolSubjectDistribution(
                    subjectName = "國語文",
                    average = "60.74",
                    distribution = SchoolScoreDistribution(b80 = 13, b70 = 151, b60 = 314, reportedTotal = 800)
                )
            )
        )
        repo.saveSchoolDistributionSnapshot(snap)
        val loaded = repo.getSchoolDistributionSnapshot("sem_115_1", "147")
        org.junit.Assert.assertNotNull(loaded)
        assertEquals("0.不分類組", loaded?.deptLabel)
        assertEquals(1, loaded?.subjects?.size)
        assertEquals("60.74", loaded?.findSubject("國文")?.average)
        assertEquals(800, loaded?.findSubject("國文")?.distribution?.totalCount)
        assertEquals(1, repo.getCachedSchoolDistributionCount())

        // clearAllCache & logout clear snapshots
        repo.clearAllCache()
        assertNull(repo.getSchoolDistributionSnapshot("sem_115_1", "147"))
        assertEquals(0, repo.getCachedSchoolDistributionCount())

        // Restore defaults for subsequent tests
        repo.schoolDistributionSyncMode = SchoolDistributionSyncMode.MANUAL_ONLY
        repo.schoolDistributionDefaultDeptCode = "0"
    }

    @Test
    fun `test SubjectRankCsvParser parses real A0452R2 CSV with full-width headers and matches aliases`() {
        val sampleCsv = """
            ,,,,XXX高級中等學校,,,,,,,,,,,,,,
            ,A0452R2,,,,,,,,,,,,,,,,,
            ,,,,第一次定期評量成績通知單,,,,,,,,,,,,,,
            ,,,100,,學年度　第,1,學期,一年00班,,學生：,,,王小明,,,座號：,,00
            科　　　　　　目,,,,,,,,,分　　　　　　數,,,,,學   分   數,,,名次,
            國語文,,,,,,,,,10.0,,,,,4.0,,,10,
            英語文,,,,,,,,,10.0,,,,,4.0,,,11,
            數學,,,,,,,,,10.0,,,,,4.0,,,12,
            歷史,,,,,,,,,10.0,,,,,2.0,,,13,
            物理,,,,,,,,,10.0,,,,,2.0,,,14,
            地球科學,,,,,,,,,10.0,,,,,2.0,,,15,
            總分,,,,,,,,,1204.0,,,,,,,,,
            平均,,,,,,,,,10.0,,,,,,,,,
            ,,導師聯絡欄,,,,,,,,,,,,,,,,
            ,,,,,,,,,,,導師蓋章,,,,教務處蓋章,,,
            ,,,,,,,,,,,,,,,,,,
        """.trimIndent()

        val result = com.example.util.SubjectRankCsvParser.parseBytes(
            sampleCsv.toByteArray(Charsets.UTF_8)
        )
        assertTrue(result is com.example.util.SubjectRankParseResult.Success)
        val success = result as com.example.util.SubjectRankParseResult.Success
        assertEquals("第一次定期評量成績通知單", success.reportTitle)
        assertEquals(6, success.subjects.size)

        assertEquals("國語文", success.subjects[0].subjectName)
        assertEquals("10", success.subjects[0].rank)
        assertEquals("第 10 名", success.subjects[0].formattedRank)
        assertEquals("10.0", success.subjects[0].score)
        assertEquals("4.0", success.subjects[0].credits)

        assertEquals("英語文", success.subjects[1].subjectName)
        assertEquals("11", success.subjects[1].rank)
        assertEquals("數學", success.subjects[2].subjectName)
        assertEquals("12", success.subjects[2].rank)
        assertEquals("歷史", success.subjects[3].subjectName)
        assertEquals("13", success.subjects[3].rank)
        assertEquals("物理", success.subjects[4].subjectName)
        assertEquals("14", success.subjects[4].rank)
        assertEquals("地球科學", success.subjects[5].subjectName)
        assertEquals("15", success.subjects[5].rank)

        // Ensure summary / footer rows were skipped
        assertFalse(success.subjects.any { it.subjectName.contains("總分") || it.subjectName.contains("平均") || it.subjectName.contains("導師") })

        // Verify alias matching
        val snap = ExamSubjectRankSnapshot(
            stdSemeId = "sem_115_1",
            itemId = "146",
            syear = 115,
            seme = 1,
            examName = "第一次定期評量",
            statCode = "1",
            statLabel = "班級單科排名",
            optCode = "2",
            clsTypeCode = "1",
            reportTitle = success.reportTitle,
            fetchedAtMillis = 1_800_000_000_000L,
            subjects = success.subjects
        )
        assertEquals("10", snap.findSubject("國文")?.rank)
        assertEquals("11", snap.findSubject("英文")?.rank)
        assertEquals("12", snap.findSubject("數學Ⅰ")?.rank)
        assertEquals("15", snap.findSubject("地科")?.rank)

        // Verify login HTML returns clear error
        val htmlErr = com.example.util.SubjectRankCsvParser.parseCsvText(
            "<html><body>Login.action 登入 密碼</body></html>"
        )
        assertTrue(htmlErr is com.example.util.SubjectRankParseResult.Error)
    }

    @Test
    fun `test promoted official analysis features always enabled with MANUAL_ONLY default and CSV subject rank options`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ScoreRepository(context)
        repo.clearSubjectRankCache()
        repo.resetSubjectRankRequestOptions()

        // Promoted official features in V4.2.0 are always active without Beta switches
        assertTrue(repo.schoolDistributionEnabled)
        assertTrue(repo.subjectRankEnabled)

        // Subject rank sync mode defaults to MANUAL_ONLY independently of school distribution
        assertEquals(SchoolDistributionSyncMode.MANUAL_ONLY, repo.subjectRankSyncMode)
        assertEquals(SchoolDistributionSyncMode.MANUAL_ONLY, repo.schoolDistributionSyncMode)

        repo.subjectRankSyncMode = SchoolDistributionSyncMode.ON_EXAM_SWITCH
        assertEquals(SchoolDistributionSyncMode.ON_EXAM_SWITCH, repo.subjectRankSyncMode)
        assertEquals(SchoolDistributionSyncMode.MANUAL_ONLY, repo.schoolDistributionSyncMode)

        // Default A0452R1 request options for subject rank: CSV, 新格式, 班級成績分析, 原來班級, 呈現單科排名, others OFF
        val defaultOpts = SubjectRankDefaults.defaultRequestOptions()
        assertEquals(defaultOpts, repo.subjectRankRequestOptions)
        val formFields = defaultOpts.toFormFields("sess_rank", 115, 1, "146")
        assertEquals("CSV", formFields["format"])
        assertEquals("2", formFields["opt"])
        assertEquals("1", formFields["stat"])
        assertEquals("1", formFields["clsType"])
        assertEquals("on", formFields["chk3"])
        assertFalse(formFields.containsKey("chk1"))
        assertFalse(formFields.containsKey("chk2"))
        assertFalse(formFields.containsKey("orderG"))
        assertFalse(formFields.containsKey("rollBack"))
        assertFalse(formFields.containsKey("headSign"))
        assertFalse(formFields.containsKey("empName"))
        assertFalse(formFields.containsKey("typeM"))

        // Custom options persist and reset cleanly
        val modified = defaultOpts.copy(stat = "2", opt = "1", chk2 = true)
        repo.subjectRankRequestOptions = modified
        assertEquals("2", repo.subjectRankRequestOptions.stat)
        assertEquals("1", repo.subjectRankRequestOptions.opt)
        assertTrue(repo.subjectRankRequestOptions.chk2)
        repo.resetSubjectRankRequestOptions()
        assertEquals(defaultOpts, repo.subjectRankRequestOptions)

        // Save snapshot & verify round-trip serialization + cache clear
        val snap = ExamSubjectRankSnapshot(
            stdSemeId = "sem_115_1",
            itemId = "146",
            syear = 115,
            seme = 1,
            examName = "第一次定期評量",
            statCode = "1",
            statLabel = "班級單科排名",
            optCode = "2",
            clsTypeCode = "1",
            reportTitle = "第一次定期評量成績通知單",
            fetchedAtMillis = 1_800_000_000_000L,
            subjects = listOf(
                SubjectRankEntry(subjectName = "國語文", score = "10.0", credits = "4.0", rank = "10"),
                SubjectRankEntry(subjectName = "地球科學", score = "10.0", credits = "2.0", rank = "15")
            )
        )
        repo.saveSubjectRankSnapshot(snap)
        val loaded = repo.getSubjectRankSnapshot("sem_115_1", "146")
        org.junit.Assert.assertNotNull(loaded)
        assertEquals("10", loaded?.findSubject("國文")?.rank)
        assertEquals("15", loaded?.findSubject("地科")?.rank)
        assertEquals(1, repo.getCachedSubjectRankCount())

        // clearAllCache clears subject rank snapshots
        repo.clearAllCache()
        assertNull(repo.getSubjectRankSnapshot("sem_115_1", "146"))
        assertEquals(0, repo.getCachedSubjectRankCount())

        // Restore sync mode for subsequent tests
        repo.subjectRankSyncMode = SchoolDistributionSyncMode.MANUAL_ONLY
    }

    @Test
    fun `test release history json parsing source archive urls and header validation`() {
        val sampleJson = """
            [
              {
                "tag_name": "V4.1.7",
                "name": "CampusFlow-Public 4.1.7",
                "body": "## 正式版說明\n- 新增內建 README",
                "published_at": "2026-10-01T08:00:00Z",
                "html_url": "https://github.com/419728/CampusFlow-Public/releases/tag/V4.1.7",
                "draft": false,
                "prerelease": false,
                "zipball_url": "https://api.github.com/repos/419728/CampusFlow-Public/zipball/V4.1.7",
                "tarball_url": "https://api.github.com/repos/419728/CampusFlow-Public/tarball/V4.1.7",
                "assets": [
                  {
                    "id": 1001,
                    "name": "CampusFlow-Public-4.1.7.apk",
                    "size": 12345678,
                    "url": "https://api.github.com/repos/419728/CampusFlow-Public/releases/assets/1001",
                    "browser_download_url": "https://github.com/419728/CampusFlow-Public/releases/download/V4.1.7/CampusFlow-Public-4.1.7.apk"
                  }
                ]
              },
              {
                "tag_name": "V4.2.0-beta.6",
                "name": "CampusFlow-Public 4.2.0 Beta 6",
                "body": "> [!NOTE]\n> 新增歷史版本與原始碼下載",
                "published_at": "2026-12-16T08:00:00Z",
                "html_url": "https://github.com/419728/CampusFlow-Public/releases/tag/V4.2.0-beta.6",
                "draft": false,
                "prerelease": true,
                "zipball_url": "",
                "tarball_url": "",
                "assets": []
              },
              {
                "tag_name": "V9.9.9-draft",
                "name": "Unpublished Draft",
                "body": "draft",
                "draft": true,
                "prerelease": false,
                "assets": []
              }
            ]
        """.trimIndent()

        val releases = com.example.util.AppUpdateManager.parseReleasesListJson(sampleJson)
        // Draft must be filtered out; remaining sorted descending by semantic version
        assertEquals(2, releases.size)
        assertEquals("V4.2.0-beta.6", releases[0].tagName)
        assertTrue(releases[0].isPrerelease)
        assertNull(releases[0].apkAsset)
        assertEquals("V4.1.7", releases[1].tagName)
        assertFalse(releases[1].isPrerelease)
        assertEquals("CampusFlow-Public-4.1.7.apk", releases[1].apkAsset?.name)

        // Fallback archive URLs when zipball_url / tarball_url are blank
        assertEquals(
            "https://api.github.com/repos/419728/CampusFlow-Public/zipball/V4.2.0-beta.6",
            releases[0].effectiveSourceArchiveUrl(com.example.util.SourceArchiveFormat.ZIP)
        )
        assertEquals(
            "https://api.github.com/repos/419728/CampusFlow-Public/tarball/V4.2.0-beta.6",
            releases[0].effectiveSourceArchiveUrl(com.example.util.SourceArchiveFormat.TAR_GZ)
        )

        // Safe filename generation
        assertEquals(
            "CampusFlow-Public-V4.2.0-beta.6.apk",
            com.example.util.AppUpdateManager.buildSafeApkFileName("V4.2.0-beta.6")
        )
        assertEquals(
            "CampusFlow-Public-src-V4.2.0-beta.6.zip",
            com.example.util.AppUpdateManager.buildSafeSourceArchiveFileName(
                "V4.2.0-beta.6",
                com.example.util.SourceArchiveFormat.ZIP
            )
        )
        assertEquals(
            "CampusFlow-Public-src-V4.2.0-beta.6.tar.gz",
            com.example.util.AppUpdateManager.buildSafeSourceArchiveFileName(
                "V4.2.0-beta.6",
                com.example.util.SourceArchiveFormat.TAR_GZ
            )
        )

        // Magic byte verification for ZIP and GZIP archives
        val context = ApplicationProvider.getApplicationContext<Context>()
        val zipFile = java.io.File(context.cacheDir, "test_valid.zip").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00))
        }
        val gzFile = java.io.File(context.cacheDir, "test_valid.tar.gz").apply {
            writeBytes(byteArrayOf(0x1F, 0x8B.toByte(), 0x08, 0x00))
        }
        val badFile = java.io.File(context.cacheDir, "test_bad.html").apply {
            writeText("<html>404</html>")
        }
        assertTrue(com.example.util.AppUpdateManager.isValidApkZipHeader(zipFile))
        assertFalse(com.example.util.AppUpdateManager.isValidApkZipHeader(badFile))
        assertTrue(com.example.util.AppUpdateManager.isValidGzipHeader(gzFile))
        assertFalse(com.example.util.AppUpdateManager.isValidGzipHeader(badFile))
        zipFile.delete()
        gzFile.delete()
        badFile.delete()
    }

    @Test
    fun `test LiveExamScoreCalculator weighted unweighted fallback and official precedence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ScoreRepository(context)

        // 1. Default setting is weighted = true and persists cleanly
        assertTrue(repo.liveScoreUseWeighted)
        repo.liveScoreUseWeighted = false
        assertFalse(repo.liveScoreUseWeighted)
        repo.liveScoreUseWeighted = true
        assertTrue(repo.liveScoreUseWeighted)

        val subjects = listOf(
            SubjectScore(examName = "第一次期中考", subject = "國語文", score = "80", credits = "4"),
            SubjectScore(examName = "第一次期中考", subject = "數學", score = "100", credits = "4"),
            SubjectScore(examName = "第一次期中考", subject = "歷史", score = "70", credits = "2"),
            SubjectScore(examName = "第一次期中考", subject = "物理", score = "", credits = "2"),
            SubjectScore(examName = "第一次期中考", subject = "化學", score = "--", credits = "2")
        )

        val unsettledStats = ExamStats(
            scoreSum = "",
            average = "",
            classRank = ""
        )

        // 2. Weighted calculation: (80*4 + 100*4 + 70*2) = 860, total credits = 10, weighted avg = 86
        val weighted = com.example.util.LiveExamScoreCalculator.calculateIfUnsettled(
            stats = unsettledStats,
            subjects = subjects,
            useWeighted = true
        )
        org.junit.Assert.assertNotNull(weighted)
        assertTrue(weighted!!.isWeightedUsed)
        assertFalse(weighted.fellBackToUnweighted)
        assertEquals(3, weighted.publishedSubjectCount)
        assertEquals(5, weighted.totalSubjectCount)
        assertEquals("860", weighted.formattedTotalScore)
        assertEquals("86", weighted.formattedAverage)
        assertEquals("即時加權總分", weighted.modeTitleTotal)
        assertEquals("即時加權平均", weighted.modeTitleAverage)

        // 3. Unweighted calculation: (80 + 100 + 70) = 250, avg = 83.33
        val unweighted = com.example.util.LiveExamScoreCalculator.calculateIfUnsettled(
            stats = unsettledStats,
            subjects = subjects,
            useWeighted = false
        )
        org.junit.Assert.assertNotNull(unweighted)
        assertFalse(unweighted!!.isWeightedUsed)
        assertEquals("250", unweighted.formattedTotalScore)
        assertEquals("83.33", unweighted.formattedAverage)
        assertEquals("即時總分（不加權）", unweighted.modeTitleTotal)
        assertEquals("即時平均（不加權）", unweighted.modeTitleAverage)

        // 4. Missing/zero credits fallback to unweighted when useWeighted = true
        val noCreditSubjects = listOf(
            SubjectScore(examName = "第一次期中考", subject = "國語文", score = "90", credits = ""),
            SubjectScore(examName = "第一次期中考", subject = "英文", score = "80", credits = "0")
        )
        val fallback = com.example.util.LiveExamScoreCalculator.calculateIfUnsettled(
            stats = unsettledStats,
            subjects = noCreditSubjects,
            useWeighted = true
        )
        org.junit.Assert.assertNotNull(fallback)
        assertFalse(fallback!!.isWeightedUsed)
        assertTrue(fallback.fellBackToUnweighted)
        assertEquals("170", fallback.formattedTotalScore)
        assertEquals("85", fallback.formattedAverage)

        // 5. Official finalized stats take strict precedence -> returns null
        val finalizedStats = ExamStats(
            scoreSum = "860",
            average = "86.00",
            classRank = "3"
        )
        assertNull(
            com.example.util.LiveExamScoreCalculator.calculateIfUnsettled(
                stats = finalizedStats,
                subjects = subjects,
                useWeighted = true
            )
        )
    }

    @Test
    fun `test upgrade from v4_1_8 preserves existing preferences and activates V4_2_0 defaults cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("school_system_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        // Simulate realistic v4.1.8 user data prior to upgrading to V4.2.0
        prefs.edit()
            .putString("base_url", "https://tchs.mlife.org.tw")
            .putString("sch_no", "193302")
            .putInt("cache_duration_days", 14)
            .putInt("biometric_verify_interval_days", 3)
            .putBoolean("morning_course_notif_enabled", true)
            .putInt("morning_course_notif_hour", 6)
            .putInt("morning_course_notif_minute", 45)
            // Even if an early beta preference saved disabled flags, V4.2.0 promotes features to official
            .putBoolean("school_dist_beta_enabled", false)
            .putBoolean("subject_rank_beta_enabled", false)
            .commit()

        // CampusFlow-Public keeps V1.1.0 and increments versionCode to Build 5
        assertEquals("1.1.0", BuildConfig.VERSION_NAME)
        assertEquals(5, BuildConfig.VERSION_CODE)
        assertTrue(com.example.util.AppUpdateManager.isNewerVersion("4.2.0", "4.1.8"))

        val repo = ScoreRepository(context)
        // Existing settings stay intact
        assertEquals("https://tchs.mlife.org.tw", repo.baseUrl)
        assertEquals("193302", repo.schoolCode)
        assertEquals(14, repo.cacheDurationDays)
        assertEquals(3, repo.biometricVerifyIntervalDays)
        assertTrue(repo.morningCourseNotifEnabled)
        assertEquals(6, repo.morningCourseNotifHour)
        assertEquals(45, repo.morningCourseNotifMinute)

        // Official feature defaults initialize safely without errors
        assertTrue(repo.liveScoreUseWeighted)
        assertTrue(repo.schoolDistributionEnabled)
        assertTrue(repo.subjectRankEnabled)
        assertEquals(SchoolDistributionSyncMode.MANUAL_ONLY, repo.schoolDistributionSyncMode)
        assertEquals(SchoolDistributionSyncMode.MANUAL_ONLY, repo.subjectRankSyncMode)
        assertEquals(SubjectRankDefaults.defaultRequestOptions(), repo.subjectRankRequestOptions)
        assertTrue(repo.getCachedSchoolDistributionCount() == 0)
        assertTrue(repo.getCachedSubjectRankCount() == 0)

        // Verify all 4 school emblems resolve to valid drawable resources
        com.example.data.model.SupportedSchool.entries.forEach { school ->
            val drawable = androidx.core.content.ContextCompat.getDrawable(context, school.logoResId)
            org.junit.Assert.assertNotNull("Missing vector emblem for ${school.shortName}", drawable)
        }
    }

    @Test
    fun `test prerelease version comparison handles multi-digit numeric segments`() {
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.10", "V4.2.0-beta.2") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.2", "V4.2.0-beta.10") < 0)
        assertEquals(0, com.example.util.AppUpdateManager.compareVersions("V4.2.0-beta.10", "4.2.0-beta.10"))
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0-rc.1", "V4.2.0-beta.10") > 0)
        assertTrue(com.example.util.AppUpdateManager.compareVersions("V4.2.0", "V4.2.0-rc.1") > 0)
    }

    @Test
    fun `test ICalParser unescape preserves escaped backslashes before n comma and semicolon`() {
        val ics = """
            BEGIN:VCALENDAR
            BEGIN:VEVENT
            UID:escape-test-1
            DTSTART;VALUE=DATE:20261110
            DTEND;VALUE=DATE:20261111
            SUMMARY:Path\\nTest\, Item\; End
            DESCRIPTION:Line1\nLine2\\NLiteral
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()
        val events = ICalParser.parse(ics)
        assertEquals(1, events.size)
        assertEquals("Path\\nTest, Item; End", events[0].title)
        assertEquals("Line1\nLine2\\NLiteral", events[0].description)
    }

    @Test
    fun `test ScoreDistribution findBucketForScore handles boundary gaps and out-of-range scores`() {
        val dist = ScoreDistribution()
        assertEquals("t95", dist.findBucketForScore(100.0)?.key)
        assertEquals("t95", dist.findBucketForScore(105.0)?.key)
        assertEquals("t90", dist.findBucketForScore(94.995)?.key)
        assertEquals("t85", dist.findBucketForScore(89.999)?.key)
        assertEquals("t0", dist.findBucketForScore(0.0)?.key)
        assertEquals("t0", dist.findBucketForScore(-1.0)?.key)
        assertNull(dist.findBucketForScore(Double.NaN))
    }

    @Test
    fun `test SubjectDetailStat formattedPassRate rounds instead of truncating`() {
        assertEquals("29%", SubjectDetailStat(passRate = "0.29").formattedPassRate)
        assertEquals("86%", SubjectDetailStat(passRate = "0.859").formattedPassRate)
        assertEquals("86%", SubjectDetailStat(passRate = "85.6").formattedPassRate)
        assertEquals("--", SubjectDetailStat(passRate = "").formattedPassRate)
    }

    @Test
    fun `test disclaimer consent and initial onboarding config persistence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repository = ScoreRepository(context)

        assertFalse(repository.hasAcceptedDisclaimer)
        assertFalse(repository.hasCompletedInitialOnboarding)
        assertFalse(repository.hasCompletedInitialCalendarSetup)

        repository.hasAcceptedDisclaimer = true
        assertTrue(repository.hasAcceptedDisclaimer)

        repository.applyInitialOnboardingConfig(
            useWeighted = false,
            deptCode = "2",
            themeMode = AppThemeMode.DARK,
            cacheDurationDays = 14,
            biometricVerifyIntervalDays = 3
        )

        assertTrue(repository.hasCompletedInitialOnboarding)
        assertFalse(repository.liveScoreUseWeighted)
        assertEquals("2", repository.schoolDistributionDefaultDeptCode)
        assertEquals(AppThemeMode.DARK, repository.themeMode)
        assertEquals(14, repository.cacheDurationDays)
        assertEquals(3, repository.biometricVerifyIntervalDays)
        assertFalse(repository.isScoreNotificationEnabled)

        repository.hasCompletedInitialCalendarSetup = true
        assertTrue(repository.hasCompletedInitialCalendarSetup)
    }

    @Test
    fun `test PresetCalendarManager parses calendars json and detects schema updates`() {
        val jsonV1 = """
            {
              "version": 1,
              "updated_at": "2027-01-01T17:55:00Z",
              "calendars": [
                {
                  "id": "tcfsh-115-1",
                  "name": "臺中一中115-1",
                  "school": "臺中一中",
                  "term": "115-1",
                  "ics_url": "https://example.com/tcfsh.ics",
                  "enabled": true
                },
                {
                  "id": "xinshe-shs",
                  "name": "新社高中",
                  "school": "新社高中",
                  "term": null,
                  "ics_url": "https://example.com/xinshe.ics",
                  "enabled": true
                }
              ]
            }
        """.trimIndent()
        val parsed = com.example.util.PresetCalendarManager.parseCatalogJson(jsonV1)
        org.junit.Assert.assertNotNull(parsed)
        assertEquals(1, parsed!!.version)
        assertFalse(parsed.requiresAppUpdate)
        assertEquals(2, parsed.calendars.size)
        assertNull(parsed.calendars[1].term)

        val jsonV2 = """{"version": 2, "updated_at": "2027-02-01T00:00:00Z", "calendars": []}"""
        val parsedV2 = com.example.util.PresetCalendarManager.parseCatalogJson(jsonV2)
        org.junit.Assert.assertNotNull(parsedV2)
        assertTrue(parsedV2!!.requiresAppUpdate)
    }
}
