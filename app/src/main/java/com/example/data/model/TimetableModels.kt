package com.example.data.model

data class LessonItem(
    val periodNo: Int,              // 1..8, or 9 for lunch break / blank period
    val dayOfWeek: Int,             // 1: Mon, 2: Tue, 3: Wed, 4: Thu, 5: Fri, 6: Sat, 7: Sun
    val subjectName: String,        // e.g. "國語文", "數學", "物理", "家政"
    val roomOrTeacher: String = "", // e.g. "教師0", "林老師 / 301"
    val courseCode: String = "",    // e.g. "1" from c1..c5
    val startTime: String = "",     // e.g. "08:00" from b
    val endTime: String = "",       // e.g. "08:50" from e
    val isCustomized: Boolean = false,
    val customColorHex: String? = null
) {
    val key: String
        get() = "${dayOfWeek}_${periodNo}"
}

data class PeriodTime(
    val periodNo: Int,
    val name: String,
    val timeRange: String
)

data class WeeklyTimetable(
    val schoolYear: Int = 0,
    val semester: Int = 0,
    val startDate: String = "",
    val endDate: String = "",
    val monthLabel: String = "",    // e.g. "NOV"
    val yearLabel: String = "",     // e.g. "2026"
    val prevWeekDay: String = "",   // e.g. pw
    val nextWeekDay: String = "",   // e.g. nw
    val prevMonthDay: String = "",  // e.g. pm
    val nextMonthDay: String = "",  // e.g. nm
    val rawDates: List<String> = emptyList(), // e.g. ["20261109", "20261110", ...]
    val lessons: List<LessonItem> = emptyList(),
    val lastSyncTimestamp: Long = 0L,
    val rawJsonSnippet: String = "" // for API diagnostic dialog
) {
    fun getLesson(dayOfWeek: Int, periodNo: Int): LessonItem? {
        return lessons.firstOrNull { it.dayOfWeek == dayOfWeek && it.periodNo == periodNo }
    }

    fun withUpdatedLesson(updated: LessonItem): WeeklyTimetable {
        val existingIndex = lessons.indexOfFirst { it.dayOfWeek == updated.dayOfWeek && it.periodNo == updated.periodNo }
        val newLessons = if (existingIndex >= 0) {
            lessons.toMutableList().apply { set(existingIndex, updated) }
        } else {
            lessons + updated
        }
        return copy(lessons = newLessons)
    }

    /**
     * Sorted active periods in timetable (e.g. 1, 2, 3, 4, 9, 5, 6, 7, 8)
     */
    val distinctPeriodNumbers: List<Int>
        get() {
            val fromLessons = lessons.map { it.periodNo }.distinct()
            val baseList = (1..8).toList()
            val combined = (baseList + fromLessons).distinct().sortedWith { a, b ->
                // Sort 1..4, then 9 (lunch), then 5..8
                val sortOrderA = if (a == 9) 4.5 else a.toDouble()
                val sortOrderB = if (b == 9) 4.5 else b.toDouble()
                sortOrderA.compareTo(sortOrderB)
            }
            return combined
        }

    fun getPeriodTimeRange(periodNo: Int): String {
        val lessonWithTime = lessons.firstOrNull { it.periodNo == periodNo && it.startTime.isNotBlank() }
        if (lessonWithTime != null) {
            return "${lessonWithTime.startTime} ~ ${lessonWithTime.endTime}"
        }
        return DEFAULT_PERIOD_TIMES.firstOrNull { it.periodNo == periodNo }?.timeRange
            ?: if (periodNo == 9) "12:00 ~ 13:00" else "--:-- ~ --:--"
    }

    companion object {
        val DEFAULT_PERIOD_TIMES = listOf(
            PeriodTime(1, "第一節", "08:10 ~ 09:00"),
            PeriodTime(2, "第二節", "09:10 ~ 10:00"),
            PeriodTime(3, "第三節", "10:10 ~ 11:00"),
            PeriodTime(4, "第四節", "11:10 ~ 12:00"),
            PeriodTime(9, "午休", "12:00 ~ 13:00"),
            PeriodTime(5, "第五節", "13:10 ~ 14:00"),
            PeriodTime(6, "第六節", "14:10 ~ 15:00"),
            PeriodTime(7, "第七節", "15:10 ~ 16:00"),
            PeriodTime(8, "第八節", "16:10 ~ 17:00")
        )
    }
}
