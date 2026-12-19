package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.model.SystemLogCategory
import com.example.data.model.SystemLogEntry
import com.example.data.model.SystemLogSeverity
import com.example.data.repository.ScoreRepository
import com.example.util.BlockedBackgroundTrafficException
import com.example.util.NetworkTrafficGuard
import com.example.util.TrafficOrigin
import com.example.widget.CampusWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dedicated background worker for automatic iCal calendar synchronization.
 * Runs ONLY when [ScoreRepository.calendarAutoSyncEnabled] is true and a valid iCal URL is saved.
 * Every execution and HTTP request is guarded and logged by [NetworkTrafficGuard].
 */
class CalendarSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val repository = ScoreRepository(applicationContext)

        if (!repository.calendarAutoSyncEnabled) {
            repository.scheduleCalendarAutoSyncWorker(applicationContext)
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.TRAFFIC_GUARD,
                    severity = SystemLogSeverity.BLOCKED,
                    title = "已攔截殘留的背景行事曆同步任務",
                    detail = "原因：行事曆背景自動同步開關目前為關閉狀態，已自動撤銷排程並阻止連線。"
                )
            )
            return@withContext Result.success()
        }

        val enabledSubs = repository.getICalSubscriptions().filter { it.isEnabled }
        if (enabledSubs.isEmpty()) {
            repository.scheduleCalendarAutoSyncWorker(applicationContext)
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.CALENDAR_WIDGET,
                    severity = SystemLogSeverity.WARNING,
                    title = "背景行事曆自動同步略過",
                    detail = "目前沒有已啟用的 iCal (.ics) 日曆訂閱，本次未發出任何網路連線。"
                )
            )
            return@withContext Result.success()
        }

        val startMs = System.currentTimeMillis()
        return@withContext try {
            val summary = NetworkTrafficGuard.withOrigin(TrafficOrigin.AUTHORIZED_CALENDAR_SYNC_WORKER) {
                repository.syncAllEnabledICalSubscriptions()
            }
            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)

            if (summary.hasAnySuccess) {
                CampusWidgetUpdater.refreshAllWidgets(applicationContext)
                val failNote = if (summary.hasAnyFailure) " · 失敗：${summary.failedNames.joinToString("、")}" else ""
                repository.addSystemLog(
                    SystemLogEntry(
                        category = SystemLogCategory.CALENDAR_WIDGET,
                        severity = if (summary.hasAnyFailure) SystemLogSeverity.WARNING else SystemLogSeverity.SUCCESS,
                        title = "背景自動同步行事曆完成（${summary.successCount}/${summary.enabledCount} 個日曆）",
                        detail = "合併共 ${summary.activeEvents.size} 筆活動 · 頻率：每 ${repository.calendarAutoSyncFrequencyHours} 小時$failNote",
                        durationMs = elapsedMs
                    )
                )
                Result.success()
            } else {
                repository.addSystemLog(
                    SystemLogEntry(
                        category = SystemLogCategory.ERROR,
                        severity = SystemLogSeverity.ERROR,
                        title = "背景行事曆自動同步失敗",
                        detail = summary.failedNames.joinToString("、").ifBlank { "連線異常" },
                        durationMs = elapsedMs
                    )
                )
                Result.retry()
            }
        } catch (_: BlockedBackgroundTrafficException) {
            Result.failure()
        } catch (e: Exception) {
            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            repository.addSystemLog(
                SystemLogEntry(
                    category = SystemLogCategory.ERROR,
                    severity = SystemLogSeverity.ERROR,
                    title = "背景行事曆自動同步發生異常",
                    detail = e.localizedMessage ?: "未知錯誤",
                    durationMs = elapsedMs
                )
            )
            Result.retry()
        }
    }
}
