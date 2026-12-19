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
import com.example.data.model.SystemLogCategory
import com.example.data.model.SystemLogEntry
import com.example.data.model.SystemLogSeverity
import com.example.data.model.WeeklyTimetable
import com.example.data.repository.ScoreRepository
import com.example.util.NetworkTrafficGuard
import com.example.util.TaiwanHolidayProvider
import com.example.util.TrafficOrigin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

class MorningCourseWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val CHANNEL_ID = "morning_course_channel"
        const val CHANNEL_NAME = "晨間今日課程提醒"
        const val NOTIFICATION_ID_MORNING_COURSE = 2001

        fun buildTodayCourseDigest(
            timetable: WeeklyTimetable?,
            iCalEvents: List<CalendarEvent>,
            skipHolidays: Boolean,
            nowMillis: Long = System.currentTimeMillis()
        ): Pair<Boolean, Pair<String, String>> {
            val taipeiZone = TimeZone.getTimeZone("Asia/Taipei")
            val cal = Calendar.getInstance(taipeiZone).apply { timeInMillis = nowMillis }
            val dateKey = TaiwanHolidayProvider.formatDateKey(nowMillis)
            val holidayStatus = TaiwanHolidayProvider.getHolidayStatus(
                dateKey = dateKey,
                iCalEvents = iCalEvents,
                includeWeekendAsRest = true
            )

            // Map Calendar.DAY_OF_WEEK (Sun=1, Mon=2 .. Sat=7) -> Timetable dayOfWeek (1=Mon .. 7=Sun)
            val calDay = cal.get(Calendar.DAY_OF_WEEK)
            val dayOfWeek = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
            val dayLabels = mapOf(
                1 to "週一", 2 to "週二", 3 to "週三", 4 to "週四",
                5 to "週五", 6 to "週六", 7 to "週日"
            )
            val dayName = dayLabels[dayOfWeek] ?: "今日"

            val todayLessons = timetable?.lessons
                ?.filter { it.dayOfWeek == dayOfWeek && it.subjectName.isNotBlank() && it.periodNo > 0 && it.periodNo != 9 }
                ?.sortedBy { it.periodNo }
                .orEmpty()

            if (skipHolidays && holidayStatus.isHoliday) {
                return Pair(
                    false,
                    Pair(
                        "今日休假不提醒（${holidayStatus.reason}）",
                        holidayStatus.reason
                    )
                )
            }

            if (todayLessons.isEmpty()) {
                return Pair(
                    false,
                    Pair(
                        "今日（$dayName）無排定課程",
                        "課表尚未同步或今日為空堂日"
                    )
                )
            }

            val firstLesson = todayLessons.first()
            val timeRange = firstLesson.startTime.ifBlank {
                timetable?.getPeriodTimeRange(firstLesson.periodNo)?.split("~")?.firstOrNull()?.trim().orEmpty()
            }
            val title = "早安！$dayName 今日共 ${todayLessons.size} 節課${if (timeRange.isNotBlank()) "（$timeRange 起）" else ""}"
            val lines = todayLessons.joinToString("\n") { lesson ->
                val periodTime = lesson.startTime.ifBlank {
                    timetable?.getPeriodTimeRange(lesson.periodNo)?.split("~")?.firstOrNull()?.trim().orEmpty()
                }
                val roomPart = if (lesson.roomOrTeacher.isNotBlank()) " (${lesson.roomOrTeacher})" else ""
                val timePrefix = if (periodTime.isNotBlank()) "$periodTime " else ""
                "第${lesson.periodNo}節 $timePrefix${lesson.subjectName}$roomPart"
            }

            return Pair(true, Pair(title, lines))
        }

        fun sendMorningNotification(context: Context, title: String, content: String) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "每日早上自動提醒當日課程（遇國定假日或學校放假自動略過）"
                    enableVibration(true)
                }
                notificationManager.createNotificationChannel(channel)
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_MORNING_COURSE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_today)
                .setContentTitle(title)
                .setContentText(content.lineSequence().firstOrNull() ?: content)
                .setStyle(NotificationCompat.BigTextStyle().bigText(content))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            try {
                NotificationManagerCompat.from(context)
                    .notify(NOTIFICATION_ID_MORNING_COURSE, builder.build())
            } catch (_: SecurityException) {
                // Missing POST_NOTIFICATIONS permission on Android 13+
            }
        }
    }

    override suspend fun doWork(): Result = NetworkTrafficGuard.withOrigin(TrafficOrigin.OFFLINE_WORKER) {
        withContext(Dispatchers.IO) {
            val repository = ScoreRepository(applicationContext)
            if (!repository.morningCourseNotifEnabled) {
                repository.scheduleMorningCourseWorker(applicationContext)
                return@withContext Result.success()
            }

            val timetable = repository.getWeeklyTimetable()
            val iCalEvents = repository.getCachedCalendarEvents()
            val (shouldNotify, titleAndBody) = buildTodayCourseDigest(
                timetable = timetable,
                iCalEvents = iCalEvents,
                skipHolidays = repository.morningSkipHolidays
            )

            if (shouldNotify) {
                sendMorningNotification(
                    context = applicationContext,
                    title = titleAndBody.first,
                    content = titleAndBody.second
                )
                repository.addSystemLog(
                    SystemLogEntry(
                        category = SystemLogCategory.NOTIFICATION,
                        severity = SystemLogSeverity.SUCCESS,
                        title = "已發送晨間今日課程通知",
                        detail = "${titleAndBody.first}\n${titleAndBody.second.lines().take(3).joinToString(" / ")}"
                    )
                )
            } else {
                repository.addSystemLog(
                    SystemLogEntry(
                        category = SystemLogCategory.NOTIFICATION,
                        severity = SystemLogSeverity.WARNING,
                        title = "晨間今日課程通知已自動略過",
                        detail = "${titleAndBody.first}（${titleAndBody.second}）"
                    )
                )
            }

            // Schedule next day's exact morning trigger
            repository.scheduleMorningCourseWorker(applicationContext, forceTomorrow = true)
            Result.success()
        }
    }
}
