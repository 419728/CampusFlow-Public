package com.example.data.model

enum class TodoCategory(val label: String) {
    HOMEWORK("作業"),
    EXAM("考試"),
    REPORT("報告"),
    OTHER("一般")
}

enum class TodoPriority(val label: String, val sortWeight: Int) {
    URGENT("緊急", 3),
    HIGH("重要", 2),
    LOW("一般", 1)
}

enum class TodoFilter(val label: String) {
    ALL("全部"),
    PENDING("未完成"),
    HOMEWORK("作業"),
    EXAM("考試"),
    REPORT("報告"),
    COMPLETED("已完成")
}

data class TodoItem(
    val id: String,
    val title: String,
    val note: String = "",
    val category: TodoCategory = TodoCategory.HOMEWORK,
    val subject: String = "",
    val dueTimestamp: Long? = null,
    val priority: TodoPriority = TodoPriority.LOW,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class ICalSubscription(
    val id: String,
    val name: String,
    val url: String,
    val colorHex: Long = DEFAULT_COLOR_HEX,
    val isEnabled: Boolean = true,
    val lastSyncTimestamp: Long = 0L,
    val lastSyncError: String = "",
    val eventCount: Int = 0
) {
    companion object {
        const val DEFAULT_COLOR_HEX: Long = 0xFF1D4ED8L
        val COLOR_PALETTE: List<Pair<String, Long>> = listOf(
            "海軍藍" to 0xFF1D4ED8L,
            "青綠" to 0xFF0D9488L,
            "琥珀金" to 0xFFD97706L,
            "珊瑚紅" to 0xFFDC2626L,
            "靛紫" to 0xFF7C3AEDL,
            "翠綠" to 0xFF059669L,
            "玫瑰粉" to 0xFFDB2777L,
            "天藍" to 0xFF0284C7L
        )
    }
}

data class CalendarEvent(
    val uid: String,
    val title: String,
    val description: String = "",
    val location: String = "",
    val startMillis: Long,
    val endMillis: Long,
    val isAllDay: Boolean = false,
    val isHoliday: Boolean = false,
    val sourceLabel: String = "學校行事曆",
    val sourceId: String = "",
    val colorHex: Long = ICalSubscription.DEFAULT_COLOR_HEX
)

data class ICalMultiSyncSummary(
    val enabledCount: Int,
    val successCount: Int,
    val failedNames: List<String>,
    val activeEvents: List<CalendarEvent>
) {
    val hasAnySuccess: Boolean get() = successCount > 0
    val hasAnyFailure: Boolean get() = failedNames.isNotEmpty()
}

data class LatestPublishedExamSummary(
    val average: String,
    val examName: String,
    val year: Int,
    val semester: Int
)

data class NationalHoliday(
    val dateKey: String, // "yyyy-MM-dd"
    val name: String,
    val isAdjustedWorkday: Boolean = false
)

data class HolidayStatus(
    val dateKey: String,
    val isHoliday: Boolean,
    val isWeekend: Boolean,
    val holidayName: String? = null,
    val reason: String = ""
)
