package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.data.model.LessonItem
import com.example.data.model.TodoItem
import com.example.data.model.WeeklyTimetable
import com.example.data.repository.ScoreRepository
import com.example.ui.viewmodel.AcademicsSubTab
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.ScheduleSubTab
import com.example.util.ScoreFormatUtils
import com.example.util.TaiwanHolidayProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class TimetableWidgetPhase {
    IN_CLASS,
    BREAK_TIME,
    LUNCH_BREAK,
    BEFORE_SCHOOL,
    AFTER_SCHOOL,
    HOLIDAY,
    NO_DATA,
    NO_CLASSES_TODAY
}

data class LessonFocusInfo(
    val lesson: LessonItem,
    val periodLabel: String,
    val timeRange: String,
    val startMinutes: Int,
    val endMinutes: Int
)

data class TimetableWidgetModel(
    val subtitle: String,
    val isHoliday: Boolean,
    val holidayTitle: String?,
    val holidayReason: String?,
    val hasTimetableData: Boolean,
    val visibleLessons: List<LessonItem>,
    val totalLessonCount: Int,
    val phase: TimetableWidgetPhase = TimetableWidgetPhase.NO_DATA,
    val currentStatusBadge: String = "",
    val currentPeriodLabel: String = "",
    val currentTitle: String = "",
    val currentDetail: String = "",
    val currentLesson: LessonFocusInfo? = null,
    val nextLesson: LessonFocusInfo? = null,
    val nextDetail: String = "",
    val nowMinutes: Int = 0,
    val nextBoundaryMillis: Long? = null
)

data class TodoWidgetModel(
    val pendingCount: Int,
    val visibleTodos: List<TodoItem>,
    val overflowCount: Int
)

data class UpcomingWidgetCalendarItem(
    val dateLabel: String,
    val title: String,
    val tag: String,
    val isHoliday: Boolean,
    val sortMillis: Long
)

data class AcademicCalendarWidgetModel(
    val examTitle: String,
    val formattedAverage: String,
    val rankText: String,
    val upcomingItems: List<UpcomingWidgetCalendarItem>
)

object CampusWidgetUpdater {
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_OPEN_SCHEDULE_SUBTAB = "extra_open_schedule_subtab"
    const val EXTRA_OPEN_ACADEMICS_SUBTAB = "extra_open_academics_subtab"

    private val taipeiZone: TimeZone = TimeZone.getTimeZone("Asia/Taipei")

    fun createOpenAppPendingIntent(
        context: Context,
        requestCode: Int,
        tab: AppTab,
        scheduleSubTab: ScheduleSubTab? = null,
        academicsSubTab: AcademicsSubTab? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TAB, tab.name)
            if (scheduleSubTab != null) {
                putExtra(EXTRA_OPEN_SCHEDULE_SUBTAB, scheduleSubTab.name)
            }
            if (academicsSubTab != null) {
                putExtra(EXTRA_OPEN_ACADEMICS_SUBTAB, academicsSubTab.name)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun refreshAllWidgets(context: Context) {
        try {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext) ?: return

            val timetableIds = manager.getAppWidgetIds(
                ComponentName(appContext, TodayTimetableWidgetProvider::class.java)
            )
            if (timetableIds.isNotEmpty()) {
                TodayTimetableWidgetProvider.updateWidgets(appContext, manager, timetableIds)
            }

            val todoIds = manager.getAppWidgetIds(
                ComponentName(appContext, TodoListWidgetProvider::class.java)
            )
            if (todoIds.isNotEmpty()) {
                TodoListWidgetProvider.updateWidgets(appContext, manager, todoIds)
            }

            val academicIds = manager.getAppWidgetIds(
                ComponentName(appContext, AcademicCalendarWidgetProvider::class.java)
            )
            if (academicIds.isNotEmpty()) {
                AcademicCalendarWidgetProvider.updateWidgets(appContext, manager, academicIds)
            }
        } catch (_: Exception) {
            // Safe no-op in headless/test environments without AppWidgetHost
        }
    }

    private fun parseTimeToMinutes(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        val parts = trimmed.split(":")
        if (parts.size < 2) return null
        val h = parts[0].trim().toIntOrNull() ?: return null
        val m = parts[1].trim().toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun formatMinutes(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        return String.format(Locale.TAIWAN, "%02d:%02d", clamped / 60, clamped % 60)
    }

    private fun resolveLessonFocusInfo(
        lesson: LessonItem,
        timetable: WeeklyTimetable?
    ): LessonFocusInfo {
        val defaultRange = WeeklyTimetable.DEFAULT_PERIOD_TIMES
            .firstOrNull { it.periodNo == lesson.periodNo }?.timeRange
            ?: if (lesson.periodNo == 9) "12:00 ~ 13:00" else ""
        val timetableRange = timetable?.getPeriodTimeRange(lesson.periodNo).orEmpty()

        val defaultParts = defaultRange.split("~").map { it.trim() }
        val defaultStart = defaultParts.getOrNull(0)?.let(::parseTimeToMinutes)
        val defaultEnd = defaultParts.getOrNull(1)?.let(::parseTimeToMinutes)

        val tableParts = timetableRange.split("~").map { it.trim() }
        val tableStart = tableParts.getOrNull(0)?.let(::parseTimeToMinutes)
        val tableEnd = tableParts.getOrNull(1)?.let(::parseTimeToMinutes)

        val explicitStart = parseTimeToMinutes(lesson.startTime)
        val explicitEnd = parseTimeToMinutes(lesson.endTime)

        val startMin = explicitStart ?: tableStart ?: defaultStart ?: (8 * 60)
        val defaultDuration = if (lesson.periodNo == 9) 60 else 50
        val endMin = when {
            explicitEnd != null && explicitEnd > startMin -> explicitEnd
            explicitStart != null -> startMin + defaultDuration
            tableEnd != null && tableEnd > startMin -> tableEnd
            defaultEnd != null && defaultEnd > startMin -> defaultEnd
            else -> startMin + defaultDuration
        }

        val periodLabel = if (lesson.periodNo == 9) "午休" else "第${lesson.periodNo}節"
        val timeRange = "${formatMinutes(startMin)} ~ ${formatMinutes(endMin)}"
        return LessonFocusInfo(
            lesson = lesson,
            periodLabel = periodLabel,
            timeRange = timeRange,
            startMinutes = startMin,
            endMinutes = endMin
        )
    }

    private fun millisForTodayMinutes(nowMillis: Long, minutesOfDay: Int): Long {
        val cal = Calendar.getInstance(taipeiZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, minutesOfDay)
        }
        return cal.timeInMillis
    }

    private fun millisForNextMidnight(nowMillis: Long): Long {
        val cal = Calendar.getInstance(taipeiZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 5)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun buildTimetableWidgetModel(
        repository: ScoreRepository,
        nowMillis: Long = System.currentTimeMillis()
    ): TimetableWidgetModel {
        val cal = Calendar.getInstance(taipeiZone).apply { timeInMillis = nowMillis }
        val calDay = cal.get(Calendar.DAY_OF_WEEK)
        val dayOfWeek = if (calDay == Calendar.SUNDAY) 7 else calDay - 1
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val weekdayLabel = when (dayOfWeek) {
            1 -> "週一"
            2 -> "週二"
            3 -> "週三"
            4 -> "週四"
            5 -> "週五"
            6 -> "週六"
            else -> "週日"
        }
        val dateStr = SimpleDateFormat("MM/dd", Locale.TAIWAN).apply {
            timeZone = taipeiZone
        }.format(Date(nowMillis))
        val timeStr = formatMinutes(nowMinutes)

        val dateKey = TaiwanHolidayProvider.formatDateKey(nowMillis)
        val events = repository.getCachedCalendarEvents()
        val holidayStatus = TaiwanHolidayProvider.getHolidayStatus(
            dateKey = dateKey,
            iCalEvents = events,
            includeWeekendAsRest = true
        )

        val timetable = repository.getWeeklyTimetable()
        val hasTimetableData = timetable != null && timetable.lessons.isNotEmpty()

        if (holidayStatus.isHoliday) {
            return TimetableWidgetModel(
                subtitle = "$dateStr ($weekdayLabel) · 休假",
                isHoliday = true,
                holidayTitle = holidayStatus.holidayName ?: "今日休假",
                holidayReason = holidayStatus.reason,
                hasTimetableData = hasTimetableData,
                visibleLessons = emptyList(),
                totalLessonCount = 0,
                phase = TimetableWidgetPhase.HOLIDAY,
                currentStatusBadge = "休假中",
                currentTitle = holidayStatus.holidayName ?: "今日休假",
                currentDetail = "${holidayStatus.reason} · 好好休息吧！",
                nowMinutes = nowMinutes,
                nextBoundaryMillis = millisForNextMidnight(nowMillis)
            )
        }

        if (!hasTimetableData) {
            return TimetableWidgetModel(
                subtitle = "$dateStr ($weekdayLabel) · 尚未同步",
                isHoliday = false,
                holidayTitle = null,
                holidayReason = null,
                hasTimetableData = false,
                visibleLessons = emptyList(),
                totalLessonCount = 0,
                phase = TimetableWidgetPhase.NO_DATA,
                currentStatusBadge = "未同步",
                currentTitle = "尚未同步每週課表",
                currentDetail = "點擊開啟學伴並同步校務課表",
                nowMinutes = nowMinutes,
                nextBoundaryMillis = millisForNextMidnight(nowMillis)
            )
        }

        val todayAllLessons = timetable?.lessons
            ?.filter { it.dayOfWeek == dayOfWeek }
            .orEmpty()

        val teachingFocusList = todayAllLessons
            .filter { it.subjectName.isNotBlank() && it.periodNo > 0 && it.periodNo != 9 }
            .map { resolveLessonFocusInfo(it, timetable) }
            .sortedWith(compareBy<LessonFocusInfo> { it.startMinutes }.thenBy { it.lesson.periodNo })

        if (teachingFocusList.isEmpty()) {
            return TimetableWidgetModel(
                subtitle = "$dateStr ($weekdayLabel) · 今日無排課",
                isHoliday = false,
                holidayTitle = null,
                holidayReason = null,
                hasTimetableData = true,
                visibleLessons = emptyList(),
                totalLessonCount = 0,
                phase = TimetableWidgetPhase.NO_CLASSES_TODAY,
                currentStatusBadge = "無排課",
                currentTitle = "今日無排課節次",
                currentDetail = "點擊開啟週課表或管理今日待辦",
                nowMinutes = nowMinutes,
                nextBoundaryMillis = millisForNextMidnight(nowMillis)
            )
        }

        val explicitLunch = todayAllLessons.firstOrNull { it.periodNo == 9 }
            ?.let { resolveLessonFocusInfo(it, timetable) }
        val hasMorning = teachingFocusList.any { it.endMinutes <= 12 * 60 + 15 }
        val hasAfternoon = teachingFocusList.any { it.startMinutes >= 12 * 60 + 45 }
        val lunchStart = explicitLunch?.startMinutes ?: if (hasMorning && hasAfternoon) 12 * 60 else null
        val lunchEnd = explicitLunch?.endMinutes ?: if (hasMorning && hasAfternoon) 13 * 60 else null

        val activeLesson = teachingFocusList.firstOrNull {
            nowMinutes >= it.startMinutes && nowMinutes < it.endMinutes
        }
        val firstTeaching = teachingFocusList.first()
        val lastTeaching = teachingFocusList.last()
        val subtitleBase = "$dateStr ($weekdayLabel) $timeStr · 共 ${teachingFocusList.size} 節"

        return when {
            activeLesson != null -> {
                val upcoming = teachingFocusList.firstOrNull { it.startMinutes >= activeLesson.endMinutes }
                val remainingMins = (activeLesson.endMinutes - nowMinutes).coerceAtLeast(1)
                val detailParts = buildList {
                    if (activeLesson.lesson.roomOrTeacher.isNotBlank()) add(activeLesson.lesson.roomOrTeacher)
                    add("距離下課 $remainingMins 分")
                }.joinToString(" · ")
                val nextDetail = upcoming?.let {
                    val waitMins = (it.startMinutes - nowMinutes).coerceAtLeast(1)
                    buildList {
                        if (it.lesson.roomOrTeacher.isNotBlank()) add(it.lesson.roomOrTeacher)
                        add("${waitMins} 分後上課")
                    }.joinToString(" · ")
                } ?: "本節結束後即為今日放學"

                TimetableWidgetModel(
                    subtitle = subtitleBase,
                    isHoliday = false,
                    holidayTitle = null,
                    holidayReason = null,
                    hasTimetableData = true,
                    visibleLessons = listOfNotNull(activeLesson.lesson, upcoming?.lesson),
                    totalLessonCount = teachingFocusList.size,
                    phase = TimetableWidgetPhase.IN_CLASS,
                    currentStatusBadge = "上課中",
                    currentPeriodLabel = "${activeLesson.periodLabel} · ${activeLesson.timeRange}",
                    currentTitle = activeLesson.lesson.subjectName,
                    currentDetail = detailParts,
                    currentLesson = activeLesson,
                    nextLesson = upcoming,
                    nextDetail = nextDetail,
                    nowMinutes = nowMinutes,
                    nextBoundaryMillis = millisForTodayMinutes(nowMillis, activeLesson.endMinutes)
                )
            }

            nowMinutes < firstTeaching.startMinutes -> {
                val waitMins = (firstTeaching.startMinutes - nowMinutes).coerceAtLeast(1)
                val nextDetail = buildList {
                    if (firstTeaching.lesson.roomOrTeacher.isNotBlank()) add(firstTeaching.lesson.roomOrTeacher)
                    add("還有 $waitMins 分開課")
                }.joinToString(" · ")
                TimetableWidgetModel(
                    subtitle = subtitleBase,
                    isHoliday = false,
                    holidayTitle = null,
                    holidayReason = null,
                    hasTimetableData = true,
                    visibleLessons = listOf(firstTeaching.lesson),
                    totalLessonCount = teachingFocusList.size,
                    phase = TimetableWidgetPhase.BEFORE_SCHOOL,
                    currentStatusBadge = "尚未開課",
                    currentPeriodLabel = "首節 ${formatMinutes(firstTeaching.startMinutes)} 開始",
                    currentTitle = "準備迎接今日課程",
                    currentDetail = "今日共安排 ${teachingFocusList.size} 節課",
                    currentLesson = null,
                    nextLesson = firstTeaching,
                    nextDetail = nextDetail,
                    nowMinutes = nowMinutes,
                    nextBoundaryMillis = millisForTodayMinutes(nowMillis, firstTeaching.startMinutes)
                )
            }

            nowMinutes >= lastTeaching.endMinutes -> {
                TimetableWidgetModel(
                    subtitle = subtitleBase,
                    isHoliday = false,
                    holidayTitle = null,
                    holidayReason = null,
                    hasTimetableData = true,
                    visibleLessons = emptyList(),
                    totalLessonCount = teachingFocusList.size,
                    phase = TimetableWidgetPhase.AFTER_SCHOOL,
                    currentStatusBadge = "今日放學",
                    currentPeriodLabel = "末節 ${formatMinutes(lastTeaching.endMinutes)} 已結束",
                    currentTitle = "今日課程已全數結束",
                    currentDetail = "最後一節：${lastTeaching.lesson.subjectName} · 記得整理待辦作業",
                    currentLesson = null,
                    nextLesson = null,
                    nextDetail = "點擊開啟完整週課表預習明日課程",
                    nowMinutes = nowMinutes,
                    nextBoundaryMillis = millisForNextMidnight(nowMillis)
                )
            }

            lunchStart != null && lunchEnd != null && nowMinutes >= lunchStart && nowMinutes < lunchEnd -> {
                val upcoming = teachingFocusList.firstOrNull { it.startMinutes >= nowMinutes }
                val lunchRemain = (lunchEnd - nowMinutes).coerceAtLeast(1)
                val nextDetail = upcoming?.let {
                    val waitMins = (it.startMinutes - nowMinutes).coerceAtLeast(1)
                    buildList {
                        if (it.lesson.roomOrTeacher.isNotBlank()) add(it.lesson.roomOrTeacher)
                        add("${waitMins} 分後上課")
                    }.joinToString(" · ")
                } ?: "下午無排課"
                val boundaryMin = minOf(lunchEnd, upcoming?.startMinutes ?: lunchEnd)
                TimetableWidgetModel(
                    subtitle = subtitleBase,
                    isHoliday = false,
                    holidayTitle = null,
                    holidayReason = null,
                    hasTimetableData = true,
                    visibleLessons = listOfNotNull(upcoming?.lesson),
                    totalLessonCount = teachingFocusList.size,
                    phase = TimetableWidgetPhase.LUNCH_BREAK,
                    currentStatusBadge = "午休時間",
                    currentPeriodLabel = "${formatMinutes(lunchStart)} ~ ${formatMinutes(lunchEnd)}",
                    currentTitle = "中午用餐與休息",
                    currentDetail = "距離午休結束約 $lunchRemain 分",
                    currentLesson = null,
                    nextLesson = upcoming,
                    nextDetail = nextDetail,
                    nowMinutes = nowMinutes,
                    nextBoundaryMillis = millisForTodayMinutes(nowMillis, boundaryMin)
                )
            }

            else -> {
                val upcoming = teachingFocusList.firstOrNull { it.startMinutes > nowMinutes }
                val waitMins = upcoming?.let { (it.startMinutes - nowMinutes).coerceAtLeast(1) } ?: 0
                val nextBoundaryMin = when {
                    lunchStart != null && nowMinutes < lunchStart && (upcoming == null || lunchStart < upcoming.startMinutes) -> lunchStart
                    upcoming != null -> upcoming.startMinutes
                    else -> lastTeaching.endMinutes
                }
                val nextDetail = upcoming?.let {
                    buildList {
                        if (it.lesson.roomOrTeacher.isNotBlank()) add(it.lesson.roomOrTeacher)
                        add("${waitMins} 分後上課")
                    }.joinToString(" · ")
                } ?: "今日課程即將結束"

                TimetableWidgetModel(
                    subtitle = subtitleBase,
                    isHoliday = false,
                    holidayTitle = null,
                    holidayReason = null,
                    hasTimetableData = true,
                    visibleLessons = listOfNotNull(upcoming?.lesson),
                    totalLessonCount = teachingFocusList.size,
                    phase = TimetableWidgetPhase.BREAK_TIME,
                    currentStatusBadge = "下課休息",
                    currentPeriodLabel = if (upcoming != null) "距離下一節 $waitMins 分" else "課間休息",
                    currentTitle = "下課休息時間",
                    currentDetail = if (upcoming != null) "下一堂準備：${upcoming.lesson.subjectName}" else "稍作休息",
                    currentLesson = null,
                    nextLesson = upcoming,
                    nextDetail = nextDetail,
                    nowMinutes = nowMinutes,
                    nextBoundaryMillis = millisForTodayMinutes(nowMillis, nextBoundaryMin)
                )
            }
        }
    }

    fun isUltraCompactHeight(minHeightDp: Int): Boolean = minHeightDp in 1..87

    fun computeVisibleTodoLimit(minHeightDp: Int): Int = when {
        minHeightDp <= 0 -> 3
        minHeightDp < 88 -> 2
        minHeightDp < 155 -> 3
        else -> 5
    }

    fun computeVisibleCalendarLimit(minHeightDp: Int): Int = when {
        minHeightDp <= 0 -> 2
        minHeightDp < 88 -> 0
        minHeightDp < 155 -> 2
        else -> 3
    }

    fun buildTodoWidgetModel(
        repository: ScoreRepository,
        maxVisible: Int = 3
    ): TodoWidgetModel {
        val pending = repository.getTodoItems().filter { !it.isCompleted }
        val limit = maxVisible.coerceIn(1, 5)
        val visible = pending.take(limit)
        return TodoWidgetModel(
            pendingCount = pending.size,
            visibleTodos = visible,
            overflowCount = (pending.size - visible.size).coerceAtLeast(0)
        )
    }

    fun buildAcademicCalendarWidgetModel(
        repository: ScoreRepository,
        nowMillis: Long = System.currentTimeMillis()
    ): AcademicCalendarWidgetModel {
        val latestExam = repository.getLatestCachedExamDetails()
        val examTitle = latestExam?.exam?.examName?.ifBlank { "近期段考成績" } ?: "尚未載入段考成績"
        val formattedAvg = ScoreFormatUtils.formatScoreDecimal(latestExam?.stats?.average, maxDigits = 2)
        val displayAverage = if (formattedAvg != "--") "${formattedAvg}分" else "--"

        val rankParts = mutableListOf<String>()
        latestExam?.stats?.classRank?.takeIf { it.isNotBlank() && it != "--" }?.let {
            rankParts.add("班排 $it")
        }
        latestExam?.stats?.allRank?.takeIf { it.isNotBlank() && it != "--" }?.let {
            rankParts.add("校排 $it")
        }
        val rankText = when {
            latestExam == null -> "點擊同步並查看詳細成績"
            rankParts.isNotEmpty() -> rankParts.joinToString(" · ")
            else -> "點擊查看各科分數與分析"
        }

        val events = repository.getCachedCalendarEvents()
        val startOfToday = TaiwanHolidayProvider.parseDateKeyToCalendar(
            TaiwanHolidayProvider.formatDateKey(nowMillis)
        )?.timeInMillis ?: nowMillis
        val thirtyDaysLater = startOfToday + 30L * 86_400_000L

        val dateFmt = SimpleDateFormat("MM/dd", Locale.TAIWAN).apply {
            timeZone = taipeiZone
        }

        val combined = mutableListOf<UpcomingWidgetCalendarItem>()
        val seenKeys = mutableSetOf<String>()

        events.filter { it.endMillis >= startOfToday && it.startMillis <= thirtyDaysLater }
            .forEach { ev ->
                val dayKey = TaiwanHolidayProvider.formatDateKey(maxOf(ev.startMillis, startOfToday))
                val dedupKey = "$dayKey|${ev.title.trim()}"
                if (seenKeys.add(dedupKey)) {
                    combined.add(
                        UpcomingWidgetCalendarItem(
                            dateLabel = dateFmt.format(Date(maxOf(ev.startMillis, startOfToday))),
                            title = ev.title,
                            tag = if (ev.isHoliday) "校曆休假" else "校曆",
                            isHoliday = ev.isHoliday,
                            sortMillis = maxOf(ev.startMillis, startOfToday)
                        )
                    )
                }
            }

        val cursor = Calendar.getInstance(taipeiZone).apply {
            timeInMillis = startOfToday
        }
        for (offset in 0..30) {
            val dateKey = TaiwanHolidayProvider.formatDateKey(cursor.timeInMillis)
            val national = TaiwanHolidayProvider.getNationalHoliday(dateKey)
            if (national != null && !national.isAdjustedWorkday) {
                val dedupKey = "$dateKey|${national.name}"
                if (seenKeys.add(dedupKey)) {
                    combined.add(
                        UpcomingWidgetCalendarItem(
                            dateLabel = dateFmt.format(Date(cursor.timeInMillis)),
                            title = national.name,
                            tag = "國定假日",
                            isHoliday = true,
                            sortMillis = cursor.timeInMillis
                        )
                    )
                }
            }
            cursor.add(Calendar.DAY_OF_YEAR, 1)
        }

        val topUpcoming = combined.sortedBy { it.sortMillis }.take(3)
        return AcademicCalendarWidgetModel(
            examTitle = examTitle,
            formattedAverage = displayAverage,
            rankText = rankText,
            upcomingItems = topUpcoming
        )
    }
}
