package com.example.util

import com.example.data.model.CalendarEvent
import com.example.data.model.HolidayStatus
import com.example.data.model.NationalHoliday
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Built-in Taiwan ROC national holiday database (2025 - 2027) combined with user-subscribed
 * iCal school holiday detection. Used by both the Calendar screen and MorningCourseWorker.
 */
object TaiwanHolidayProvider {

    private val taipeiZone: TimeZone = TimeZone.getTimeZone("Asia/Taipei")

    private val holidayKeywords = listOf(
        "放假", "國定假日", "休假", "補假", "停課", "開國紀念日",
        "春節", "除夕", "和平紀念日", "兒童節", "清明", "勞動節",
        "端午", "教師節", "中秋", "國慶", "光復節", "行憲紀念日",
        "校慶補假", "調整放假", "寒假開始", "暑假開始", "春假"
    )

    // Key: "yyyy-MM-dd", Value: NationalHoliday
    // Covers 2025, 2026, and 2027 official Taiwan holidays (including restored holidays from 2025/05 amendment).
    private val nationalHolidays: Map<String, NationalHoliday> = listOf(
        // --- 2025 ---
        NationalHoliday("2025-01-01", "中華民國開國紀念日"),
        NationalHoliday("2025-01-25", "春節連假"),
        NationalHoliday("2025-01-26", "春節連假"),
        NationalHoliday("2025-01-27", "農曆春節調整放假"),
        NationalHoliday("2025-01-28", "農曆除夕"),
        NationalHoliday("2025-01-29", "春節初一"),
        NationalHoliday("2025-01-30", "春節初二"),
        NationalHoliday("2025-01-31", "春節初三"),
        NationalHoliday("2025-02-01", "春節連假"),
        NationalHoliday("2025-02-02", "春節連假"),
        NationalHoliday("2025-02-08", "補行上班上課", isAdjustedWorkday = true),
        NationalHoliday("2025-02-28", "和平紀念日"),
        NationalHoliday("2025-04-03", "兒童節補假"),
        NationalHoliday("2025-04-04", "兒童節與民族掃墓節"),
        NationalHoliday("2025-05-01", "勞動節"),
        NationalHoliday("2025-05-30", "端午節補假"),
        NationalHoliday("2025-05-31", "端午節"),
        NationalHoliday("2025-09-28", "教師節"),
        NationalHoliday("2025-09-29", "教師節補假"),
        NationalHoliday("2025-10-06", "中秋節"),
        NationalHoliday("2025-10-10", "國慶日"),
        NationalHoliday("2025-10-24", "臺灣光復節補假"),
        NationalHoliday("2025-10-25", "臺灣光復暨金門古寧頭大捷紀念日"),
        NationalHoliday("2025-12-25", "行憲紀念日"),

        // --- 2026 ---
        NationalHoliday("2026-01-01", "中華民國開國紀念日"),
        NationalHoliday("2026-02-14", "春節連假"),
        NationalHoliday("2026-02-15", "小年夜"),
        NationalHoliday("2026-02-16", "農曆除夕"),
        NationalHoliday("2026-02-17", "春節初一"),
        NationalHoliday("2026-02-18", "春節初二"),
        NationalHoliday("2026-02-19", "春節初三"),
        NationalHoliday("2026-02-20", "春節補假"),
        NationalHoliday("2026-02-27", "和平紀念日補假"),
        NationalHoliday("2026-02-28", "和平紀念日"),
        NationalHoliday("2026-04-03", "兒童節補假"),
        NationalHoliday("2026-04-04", "兒童節"),
        NationalHoliday("2026-04-05", "民族掃墓節"),
        NationalHoliday("2026-04-06", "清明節補假"),
        NationalHoliday("2026-05-01", "勞動節"),
        NationalHoliday("2026-06-19", "端午節"),
        NationalHoliday("2026-09-25", "中秋節"),
        NationalHoliday("2026-09-28", "教師節"),
        NationalHoliday("2026-10-09", "國慶日補假"),
        NationalHoliday("2026-10-10", "國慶日"),
        NationalHoliday("2026-10-25", "臺灣光復暨金門古寧頭大捷紀念日"),
        NationalHoliday("2026-10-26", "臺灣光復節補假"),
        NationalHoliday("2026-12-25", "行憲紀念日"),

        // --- 2027 ---
        NationalHoliday("2027-01-01", "中華民國開國紀念日"),
        NationalHoliday("2027-02-05", "農曆除夕"),
        NationalHoliday("2027-02-06", "春節初一"),
        NationalHoliday("2027-02-07", "春節初二"),
        NationalHoliday("2027-02-08", "春節初三"),
        NationalHoliday("2027-02-09", "春節補假"),
        NationalHoliday("2027-02-10", "春節補假"),
        NationalHoliday("2027-02-28", "和平紀念日"),
        NationalHoliday("2027-03-01", "和平紀念日補假"),
        NationalHoliday("2027-04-04", "兒童節"),
        NationalHoliday("2027-04-05", "民族掃墓節與兒童節補假"),
        NationalHoliday("2027-05-01", "勞動節"),
        NationalHoliday("2027-06-09", "端午節"),
        NationalHoliday("2027-09-15", "中秋節"),
        NationalHoliday("2027-09-28", "教師節"),
        NationalHoliday("2027-10-10", "國慶日"),
        NationalHoliday("2027-10-11", "國慶日補假"),
        NationalHoliday("2027-10-25", "臺灣光復暨金門古寧頭大捷紀念日"),
        NationalHoliday("2027-12-25", "行憲紀念日")
    ).associateBy { it.dateKey }

    fun formatDateKey(timeMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.TAIWAN).apply {
            timeZone = taipeiZone
        }
        return sdf.format(Date(timeMillis))
    }

    fun formatDateKey(year: Int, monthZeroBased: Int, dayOfMonth: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, dayOfMonth)
    }

    fun isHolidayKeywordText(text: String): Boolean {
        if (text.isBlank()) return false
        return holidayKeywords.any { text.contains(it, ignoreCase = true) }
    }

    fun getNationalHoliday(dateKey: String): NationalHoliday? = nationalHolidays[dateKey]

    fun getNationalHolidaysForMonth(year: Int, monthZeroBased: Int): List<NationalHoliday> {
        val prefix = String.format(Locale.US, "%04d-%02d-", year, monthZeroBased + 1)
        return nationalHolidays.values
            .filter { it.dateKey.startsWith(prefix) }
            .sortedBy { it.dateKey }
    }

    /**
     * Evaluates whether a given date ("yyyy-MM-dd") is a holiday/non-school day
     * by combining Taiwan National Holidays, adjusted workdays, weekend check, and subscribed iCal events.
     */
    fun getHolidayStatus(
        dateKey: String,
        iCalEvents: List<CalendarEvent> = emptyList(),
        includeWeekendAsRest: Boolean = true
    ): HolidayStatus {
        val cal = parseDateKeyToCalendar(dateKey)
        val dayOfWeek = cal?.get(Calendar.DAY_OF_WEEK) ?: Calendar.MONDAY
        val isWeekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY

        val national = nationalHolidays[dateKey]
        if (national != null) {
            if (national.isAdjustedWorkday) {
                return HolidayStatus(
                    dateKey = dateKey,
                    isHoliday = false,
                    isWeekend = false,
                    holidayName = national.name,
                    reason = "行政院公告補班補課日（${national.name}）"
                )
            }
            return HolidayStatus(
                dateKey = dateKey,
                isHoliday = true,
                isWeekend = isWeekend,
                holidayName = national.name,
                reason = "國定假日：${national.name}"
            )
        }

        // Check if any iCal event covering this date marks it as a holiday
        val matchingICalHoliday = if (cal != null) {
            val dayStart = cal.timeInMillis
            val dayEnd = dayStart + 86_400_000L - 1L
            iCalEvents.firstOrNull { ev ->
                val overlaps = ev.startMillis <= dayEnd && ev.endMillis >= dayStart
                overlaps && (ev.isHoliday || isHolidayKeywordText("${ev.title} ${ev.description}"))
            }
        } else null

        if (matchingICalHoliday != null) {
            return HolidayStatus(
                dateKey = dateKey,
                isHoliday = true,
                isWeekend = isWeekend,
                holidayName = matchingICalHoliday.title,
                reason = "學校行事曆休假：${matchingICalHoliday.title}"
            )
        }

        if (includeWeekendAsRest && isWeekend) {
            val label = if (dayOfWeek == Calendar.SATURDAY) "週六例假日" else "週日例假日"
            return HolidayStatus(
                dateKey = dateKey,
                isHoliday = true,
                isWeekend = true,
                holidayName = label,
                reason = label
            )
        }

        return HolidayStatus(
            dateKey = dateKey,
            isHoliday = false,
            isWeekend = isWeekend,
            holidayName = null,
            reason = "正常上課日"
        )
    }

    fun parseDateKeyToCalendar(dateKey: String): Calendar? {
        return try {
            val parts = dateKey.split("-")
            if (parts.size != 3) return null
            Calendar.getInstance(taipeiZone).apply {
                clear()
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), 0, 0, 0)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun dateOverlapsEvent(dateKey: String, event: CalendarEvent): Boolean {
        val cal = parseDateKeyToCalendar(dateKey) ?: return false
        val dayStart = cal.timeInMillis
        val dayEnd = dayStart + 86_400_000L - 1L
        return event.startMillis <= dayEnd && event.endMillis >= dayStart
    }
}
