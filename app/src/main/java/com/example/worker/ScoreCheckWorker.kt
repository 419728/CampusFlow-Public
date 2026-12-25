package com.example.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.data.model.ExamItem
import com.example.data.model.FullExamData
import com.example.data.model.LoginErrorType
import com.example.data.model.LoginPayload
import com.example.data.model.LoginResult
import com.example.data.model.ScanMonitoringMode
import com.example.data.model.SystemLogCategory
import com.example.data.model.SystemLogEntry
import com.example.data.model.SystemLogSeverity
import com.example.data.repository.ScoreRepository
import com.example.util.BlockedBackgroundTrafficException
import com.example.util.CaptchaRecognizer
import com.example.util.NetworkTrafficGuard
import com.example.util.ScoreFormatUtils
import com.example.util.TrafficOrigin
import com.example.widget.CampusWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ScoreCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val CHANNEL_ID = "score_notification_channel"
        const val CHANNEL_NAME = "成績公佈通知"
        const val NOTIFICATION_ID_NEW_SCORE = 1001
        const val NOTIFICATION_ID_AUTO_STOP = 1002

        /**
         * Resolves which exam should be monitored from the semester exam list (sorted ascending by itemNo).
         * Never blindly defaults to index 0 when the user has targeted 2nd/3rd midterm or latest exam.
         */
        fun resolveTargetExam(
            exams: List<ExamItem>,
            targetExamId: String,
            targetExamName: String,
            targetOrder: Int
        ): ExamItem? {
            if (exams.isEmpty()) return null

            if (targetExamId.isNotBlank()) {
                exams.firstOrNull { it.itemId == targetExamId }?.let { return it }
            }

            if (targetExamName.isNotBlank()) {
                val trimmed = targetExamName.trim()
                exams.firstOrNull { it.examName.trim() == trimmed }?.let { return it }
            }

            val regularExams = exams.filterNot {
                it.examName.contains("平時") || it.examName.contains("日常")
            }.ifEmpty { exams }

            return when (targetOrder) {
                1 -> regularExams.firstOrNull {
                    it.examName.contains("第一次") || it.examName.contains("第1次") || it.examName.contains("一段")
                } ?: regularExams.getOrNull(0)

                2 -> regularExams.firstOrNull {
                    it.examName.contains("第二次") || it.examName.contains("第2次") || it.examName.contains("二段")
                } ?: regularExams.getOrNull(1)

                3 -> regularExams.firstOrNull {
                    it.examName.contains("期末") || it.examName.contains("第三次") || it.examName.contains("第3次") || it.examName.contains("三段")
                } ?: regularExams.getOrNull(2)

                else -> regularExams.lastOrNull()
            }
        }

        internal fun handleLoginErrorDecision(
            context: Context,
            repository: ScoreRepository,
            error: LoginResult.Error,
            origin: TrafficOrigin,
            elapsedMs: Long,
            notifyFn: (Int, String, String) -> Unit
        ): Result {
            if (error.errorType == LoginErrorType.WRONG_PASSWORD_OR_ACCOUNT ||
                error.errorType == LoginErrorType.TOO_MANY_ATTEMPTS ||
                error.errorType == LoginErrorType.NEED_RESET_PASSWORD
            ) {
                repository.isScoreNotificationEnabled = false
                repository.consecutiveScanFailures = 0
                repository.updateWorkerSchedule(context)
                repository.addSystemLog(
                    SystemLogEntry(
                        category = SystemLogCategory.ERROR,
                        severity = SystemLogSeverity.ERROR,
                        title = "背景檢查已自動停止：${error.message}",
                        detail = "偵測到帳號密碼錯誤或鎖定限制（來源：${origin.label}），為避免帳號鎖定已自動停用背景檢查，請至「設定 → 帳號與安全驗證」更新密碼。",
                        durationMs = elapsedMs
                    )
                )
                notifyFn(
                    NOTIFICATION_ID_AUTO_STOP,
                    "請更新校務登入密碼",
                    "背景成績檢查因「${error.message}」已自動關閉，請前往「設定 → 帳號與安全驗證」更新密碼。"
                )
                return Result.failure()
            }

            repository.consecutiveScanFailures++
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "背景登入校務系統失敗：${error.message}",
                    detail = "來源：${origin.label} · 連續失敗次數：${repository.consecutiveScanFailures}/2",
                    durationMs = elapsedMs
                )
            )
            return Result.retry()
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val repository = ScoreRepository(applicationContext)
        val isManualTest = inputData.getBoolean("is_manual_test", false)

        // 1. If notification is disabled and not an explicit manual test, block and cancel immediately
        if (!repository.isScoreNotificationEnabled && !isManualTest) {
            repository.updateWorkerSchedule(applicationContext)
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.TRAFFIC_GUARD,
                    severity = SystemLogSeverity.BLOCKED,
                    title = "已攔截殘留的背景成績檢查排程任務",
                    detail = "原因：背景檢查新成績開關目前為關閉狀態，已自動取消排程並阻止任何網路連線。"
                )
            )
            return@withContext Result.success()
        }

        // 2. Check exam schedule monitoring window (Sleep when outside window to prevent abnormal traffic)
        val (inWindow, windowReason) = repository.isCurrentlyInExamMonitoringWindow()
        if (!inWindow) {
            val recentLogs = repository.getSystemLogs(SystemLogCategory.SCORE_CHECK)
            val lastLog = recentLogs.firstOrNull()
            val sleepTitle = "非段考監測期間，處於安全休眠中"
            val shouldLog = lastLog == null ||
                lastLog.title != sleepTitle ||
                (System.currentTimeMillis() - lastLog.timestamp > 12 * 3600_000L)
            if (shouldLog) {
                repository.addSystemLog(
                    SystemLogEntry(
                        category = SystemLogCategory.SCORE_CHECK,
                        severity = SystemLogSeverity.WARNING,
                        title = sleepTitle,
                        detail = windowReason
                    )
                )
            }
            return@withContext Result.success()
        }

        // 3. Check duration expiration safety switch (for auto semester items mode)
        if (repository.scanMonitoringMode == ScanMonitoringMode.AUTO_SEMESTER_ITEMS) {
            val startTime = repository.scanWindowStartTimestamp
            val durationMillis = repository.scanDurationDays * 86_400_000L
            if (startTime > 0 && (System.currentTimeMillis() - startTime > durationMillis)) {
                repository.isScoreNotificationEnabled = false
                repository.updateWorkerSchedule(applicationContext)
                repository.addSystemLog(
                    SystemLogEntry(
                        category = SystemLogCategory.SCORE_CHECK,
                        severity = SystemLogSeverity.WARNING,
                        title = "已達到設定之監測期限 (${repository.scanDurationDays}天)，已自動停止背景檢查",
                        detail = "目標段考：${repository.getEffectiveTargetExamDisplayLabel()}"
                    )
                )
                sendNotification(
                    id = NOTIFICATION_ID_AUTO_STOP,
                    title = "段考成績監測已完成",
                    content = "已超過設定的 ${repository.scanDurationDays} 天監控期限，App 已自動關閉背景檢查任務。"
                )
                return@withContext Result.success()
            }
        }

        // 4. Check consecutive failure safety switch (max 2 failures allowed)
        if (repository.consecutiveScanFailures >= 2) {
            repository.isScoreNotificationEnabled = false
            repository.updateWorkerSchedule(applicationContext)
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "連續 2 次登入校務系統失敗，已自動暫停背景檢查",
                    detail = "為防止帳號被校方鎖定，系統已自動關閉背景檢查與排程。"
                )
            )
            sendNotification(
                id = NOTIFICATION_ID_AUTO_STOP,
                title = "成績檢查已暫停",
                content = "因連續登入失敗，為避免校方安全機制鎖定帳號，已自動停止檢查。請開啟 App 重新驗證。"
            )
            return@withContext Result.success()
        }

        val studentId = repository.savedStudentId
        val password = repository.savedPassword

        if (studentId.isBlank() || password.isBlank()) {
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "無法執行背景成績檢查：未儲存帳密",
                    detail = "請至「帳號與安全驗證」同步或輸入校務登入密碼。"
                )
            )
            return@withContext Result.success()
        }

        repository.lastScanTimestamp = System.currentTimeMillis()
        val scanStartMs = System.currentTimeMillis()
        val origin = if (isManualTest) TrafficOrigin.USER_FOREGROUND else TrafficOrigin.AUTHORIZED_SCORE_WORKER

        try {
            NetworkTrafficGuard.withOrigin(origin) {
                val apiService = repository.apiService
                var loginResult: LoginResult = LoginResult.Error(
                    "自動驗證碼辨識失敗",
                    LoginErrorType.WRONG_VALIDATE_CODE
                )

                for (attempt in 1..2) {
                    val formToken = apiService.getFormToken()
                    val (codeInfo, bitmap) = apiService.getValidatePic()
                    val ocrCode = CaptchaRecognizer.recognize(bitmap).orEmpty()
                    if (ocrCode.length != 4) {
                        loginResult = LoginResult.Error(
                            "自動驗證碼辨識失敗 ($attempt/2)",
                            LoginErrorType.WRONG_VALIDATE_CODE
                        )
                        continue
                    }

                    val payload = LoginPayload(
                        loginId = studentId,
                        password = password,
                        validateCode = ocrCode,
                        validateSrc = codeInfo.pictureSrc,
                        schNo = repository.schoolCode,
                        formToken = formToken
                    )

                    val attemptResult = apiService.getSessionKey(payload)
                    loginResult = attemptResult
                    if (attemptResult is LoginResult.Success) {
                        break
                    }
                    if (attemptResult is LoginResult.Error &&
                        attemptResult.errorType != LoginErrorType.WRONG_VALIDATE_CODE
                    ) {
                        break
                    }
                }

                val loginElapsed = (System.currentTimeMillis() - scanStartMs).coerceAtLeast(0L)
                if (loginResult !is LoginResult.Success) {
                    val err = (loginResult as? LoginResult.Error) ?: LoginResult.Error(
                        "未知登入錯誤",
                        LoginErrorType.GENERAL
                    )
                    return@withOrigin handleLoginErrorDecision(
                        context = applicationContext,
                        repository = repository,
                        error = err,
                        origin = origin,
                        elapsedMs = loginElapsed,
                        notifyFn = ::sendNotification
                    )
                }

                // Login successful: reset failure count
                repository.consecutiveScanFailures = 0
                val sessionKey = loginResult.sessionKey

                val studentInfo = try {
                    apiService.getStudentInfo(sessionKey, studentId)
                } catch (_: Exception) {
                    null
                }
                val primaryId = studentInfo?.childId ?: studentId

                val semesters = apiService.getAllSemesterInfo(sessionKey, primaryId, studentId)
                if (semesters.isEmpty()) {
                    val elapsed = (System.currentTimeMillis() - scanStartMs).coerceAtLeast(0L)
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCORE_CHECK,
                            severity = SystemLogSeverity.INFO,
                            title = "成功登入校務系統，目前無開放學期資料",
                            detail = "來源：${origin.label}",
                            durationMs = elapsed
                        )
                    )
                    return@withOrigin Result.success()
                }

                val currentSeme = semesters.first()
                val exams = apiService.getSchoolYearExams(sessionKey, currentSeme.syear, currentSeme.seme)
                if (exams.isEmpty()) {
                    val elapsed = (System.currentTimeMillis() - scanStartMs).coerceAtLeast(0L)
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCORE_CHECK,
                            severity = SystemLogSeverity.INFO,
                            title = "成功登入校務系統，目前學期尚無段考項目",
                            detail = "學期：${currentSeme.displayName} · 來源：${origin.label}",
                            durationMs = elapsed
                        )
                    )
                    return@withOrigin Result.success()
                }

                val targetId = repository.targetMonitoredExamId
                val targetName = repository.targetMonitoredExamName
                val targetOrder = repository.targetMonitoredExamOrder
                val targetDisplayLabel = repository.getEffectiveTargetExamDisplayLabel()

                val currentExam = resolveTargetExam(
                    exams = exams,
                    targetExamId = targetId,
                    targetExamName = targetName,
                    targetOrder = targetOrder
                )

                if (currentExam == null) {
                    val elapsed = (System.currentTimeMillis() - scanStartMs).coerceAtLeast(0L)
                    repository.saveCachedSemesters(semesters, currentSeme.stdSemeId)
                    repository.saveCachedExamsForSemester(currentSeme.stdSemeId, exams)
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCORE_CHECK,
                            severity = SystemLogSeverity.WARNING,
                            title = "校務系統尚未建立指定監控的「$targetDisplayLabel」",
                            detail = "目前清單僅有：${exams.joinToString("、") { it.examName }} · 將持續等待而不誤查其他段考。",
                            durationMs = elapsed
                        )
                    )
                    return@withOrigin Result.success()
                }

                val subjects = apiService.getSingleExamScores(sessionKey, currentExam.itemId, currentSeme.stdSemeId)
                val stats = apiService.getExamStats(sessionKey, currentExam.itemId, currentSeme.stdSemeId)

                // Per-exam baseline comparison so 1st/2nd/3rd midterm scores never pollute each other
                val previousScores = repository.getBaselineScoresForExam(currentSeme.stdSemeId, currentExam.itemId)
                val currentScores = mutableMapOf<String, String>()
                val newScoreAnnouncements = mutableListOf<String>()

                for (subj in subjects) {
                    val score = subj.score.trim()
                    currentScores[subj.subject] = score
                    val prev = previousScores[subj.subject]?.trim()
                    val wasUnpublished = prev.isNullOrBlank() ||
                        prev.equals("null", ignoreCase = true) ||
                        prev == "--"
                    if (subj.isScorePublished && wasUnpublished) {
                        newScoreAnnouncements.add("${subj.subject}: ${score}分")
                    }
                }

                repository.saveBaselineScoresForExam(currentSeme.stdSemeId, currentExam.itemId, currentScores)
                studentInfo?.let { repository.saveCachedStudentInfo(it) }
                repository.saveCachedSemesters(semesters, currentSeme.stdSemeId)
                repository.saveCachedExamsForSemester(currentSeme.stdSemeId, exams, currentExam.itemId)
                repository.saveCachedExamDetails(currentSeme.stdSemeId, FullExamData(currentExam, stats, subjects))

                val elapsed = (System.currentTimeMillis() - scanStartMs).coerceAtLeast(0L)

                if (newScoreAnnouncements.isNotEmpty()) {
                    val summaryText = newScoreAnnouncements.joinToString("、")
                    val notifTitle = "【${currentExam.examName}】新成績公佈！"
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCORE_CHECK,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "偵測到【${currentExam.examName}】新公佈成績（${newScoreAnnouncements.size} 科）",
                            detail = "$summaryText · 來源：${origin.label}",
                            durationMs = elapsed
                        )
                    )
                    sendNotification(
                        id = NOTIFICATION_ID_NEW_SCORE,
                        title = notifTitle,
                        content = summaryText
                    )
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.NOTIFICATION,
                            severity = SystemLogSeverity.SUCCESS,
                            title = "已發送新成績通知：$notifTitle",
                            detail = summaryText,
                            durationMs = elapsed
                        )
                    )
                    CampusWidgetUpdater.refreshAllWidgets(applicationContext)
                } else {
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCORE_CHECK,
                            severity = SystemLogSeverity.INFO,
                            title = "成績檢查完成：【${currentExam.examName}】（無新成績）",
                            detail = "已比對 ${subjects.size} 門科目（目標設定：$targetDisplayLabel）· 來源：${origin.label}",
                            durationMs = elapsed
                        )
                    )
                }

                // Auto-Stop ONLY when the resolved TARGET exam itself is completely finalized
                val isTotalCalculated = com.example.util.LiveExamScoreCalculator.isOfficialScoreFinalized(stats)
                val areAllSubjectsScored = subjects.isNotEmpty() && subjects.all { it.isScorePublished }

                if (isTotalCalculated || areAllSubjectsScored) {
                    repository.isScoreNotificationEnabled = false
                    repository.updateWorkerSchedule(applicationContext)

                    val avgText = ScoreFormatUtils.formatScoreDecimal(stats.average)
                    val sumText = stats.scoreSum.ifBlank { "--" }
                    val finishedDetail = "總分: $sumText，平均: $avgText 分"
                    val stopTitle = "【${currentExam.examName}】總成績結算完畢！"

                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.SCORE_CHECK,
                            severity = SystemLogSeverity.WARNING,
                            title = "【${currentExam.examName}】總成績已結算，自動關閉背景監控",
                            detail = finishedDetail
                        )
                    )
                    sendNotification(
                        id = NOTIFICATION_ID_AUTO_STOP,
                        title = stopTitle,
                        content = "$finishedDetail。背景成績監測已自動完成並關閉。"
                    )
                    repository.addSystemLog(
                        SystemLogEntry(
                            category = SystemLogCategory.NOTIFICATION,
                            severity = SystemLogSeverity.INFO,
                            title = "已發送監測結算通知：$stopTitle",
                            detail = finishedDetail
                        )
                    )
                }

                Result.success()
            }
        } catch (_: BlockedBackgroundTrafficException) {
            // Do NOT retry if traffic guard intentionally blocked an unauthorized request
            Result.failure()
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - scanStartMs).coerceAtLeast(0L)
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "背景成績檢查連線異常：${e.localizedMessage ?: "網路逾時"}",
                    detail = "來源：${origin.label} · 目標：${repository.getEffectiveTargetExamDisplayLabel()}",
                    durationMs = elapsed
                )
            )
            Result.retry()
        }
    }

    private fun sendNotification(id: Int, title: String, content: String) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "當高中校務系統公佈最新段考成績時即時提醒"
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        try {
            NotificationManagerCompat.from(applicationContext).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Missing POST_NOTIFICATIONS permission on Android 13+
        }
    }
}
