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
import com.example.data.model.CalendarEvent
import com.example.data.repository.ScoreRepository
import com.example.util.NetworkTrafficGuard
import com.example.util.TrafficOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class CalendarReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val CHANNEL_ID = "calendar_event_channel"
        const val CHANNEL_NAME = "行事曆活動與課業提醒"
        const val NOTIFICATION_BASE_ID = 3000

        internal fun shouldTriggerReminder(
            event: CalendarEvent,
            nowMillis: Long,
            leadMinutes: Int,
            notifiedKeys: Set<String>
        ): Boolean {
            val dedupKey = "${event.uid}_${event.startMillis}"
            if (notifiedKeys.contains(dedupKey)) return false
            val leadMillis = leadMinutes.coerceIn(5, 1440) * 60_000L
            return if (event.isAllDay) {
                // All-day events parse to 00:00 Taipei; anchor reminder at 08:00 AM daytime
                val anchorMillis = event.startMillis + 8L * 3_600_000L
                val windowStart = anchorMillis - leadMillis
                val windowEnd = anchorMillis + 2L * 3_600_000L
                nowMillis in windowStart..windowEnd
            } else {
                val durationMillis = (event.endMillis - event.startMillis).coerceAtLeast(10 * 60_000L)
                val postStartGrace = minOf(15 * 60_000L, durationMillis)
                val windowStart = event.startMillis - leadMillis
                val windowEnd = event.startMillis + postStartGrace
                nowMillis in windowStart..windowEnd
            }
        }

        fun sendCalendarNotification(
            context: Context,
            notificationId: Int,
            title: String,
            content: String
        ) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "依據學校 iCal 行事曆與待辦截止日提前推播提醒"
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
                .setContentTitle(title)
                .setContentText(content)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            try {
                NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            } catch (_: SecurityException) {
                // Missing POST_NOTIFICATIONS permission on Android 13+
            }
        }
    }

    override suspend fun doWork(): Result = NetworkTrafficGuard.withOrigin(TrafficOrigin.OFFLINE_WORKER) {
        withContext(Dispatchers.IO) {
            val repository = ScoreRepository(applicationContext)
            if (!repository.calendarNotifEnabled) {
                repository.scheduleCalendarReminderWorker(applicationContext)
                return@withContext Result.success()
            }

            // Strictly offline: never fetch remote iCal URLs in the background to prevent unwanted network traffic.
            val now = System.currentTimeMillis()
            val leadMinutes = repository.calendarNotifLeadMinutes
            val events = repository.getCachedCalendarEvents()
            if (events.isEmpty()) {
                return@withContext Result.success()
            }

            val notifiedKeys = repository.getNotifiedCalendarEventKeys().toMutableSet()
            val timeFmt = SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).apply {
                timeZone = TimeZone.getTimeZone("Asia/Taipei")
            }

            var newlyNotified = 0
            for (ev in events) {
                val dedupKey = "${ev.uid}_${ev.startMillis}"
                if (shouldTriggerReminder(ev, now, leadMinutes, notifiedKeys)) {
                    val timeDesc = if (ev.isAllDay) {
                        val dateFmt = SimpleDateFormat("MM/dd", Locale.TAIWAN).apply {
                            timeZone = TimeZone.getTimeZone("Asia/Taipei")
                        }
                        "${dateFmt.format(Date(ev.startMillis))} 全天"
                    } else {
                        timeFmt.format(Date(ev.startMillis))
                    }
                    val locText = if (ev.location.isNotBlank()) " · 地點：${ev.location}" else ""
                    sendCalendarNotification(
                        context = applicationContext,
                        notificationId = NOTIFICATION_BASE_ID + ((ev.uid.hashCode() and 0x0FFF)),
                        title = "行事曆提醒：${ev.title}",
                        content = "時間：$timeDesc$locText"
                    )
                    repository.addSystemLog(
                        com.example.data.model.SystemLogEntry(
                            category = com.example.data.model.SystemLogCategory.NOTIFICATION,
                            severity = com.example.data.model.SystemLogSeverity.SUCCESS,
                            title = "已發送行事曆活動通知：${ev.title}",
                            detail = "活動時間：$timeDesc$locText（提前 ${repository.calendarNotifLeadMinutes} 分鐘提醒，純本機離線判定）"
                        )
                    )
                    notifiedKeys.add(dedupKey)
                    newlyNotified++
                }
            }

            if (newlyNotified > 0) {
                // Retain only the newest 100 keys to prevent unbounded preference growth
                repository.saveNotifiedCalendarEventKeys(notifiedKeys.toList().takeLast(100).toSet())
            }

            Result.success()
        }
    }
}
