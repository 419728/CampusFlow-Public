package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class TargetExamOrder(val orderIndex: Int, val label: String) {
    LATEST(0, "最新開放段考"),
    FIRST_MIDTERM(1, "第一次段考"),
    SECOND_MIDTERM(2, "第二次段考"),
    FINAL_EXAM(3, "期末考");

    companion object {
        fun fromOrder(order: Int): TargetExamOrder =
            entries.firstOrNull { it.orderIndex == order } ?: LATEST
    }
}

enum class ScanMonitoringMode {
    AUTO_SEMESTER_ITEMS,  // 自動偵測校務系統目前開放的段考項目
    CUSTOM_SCHEDULE       // 依據使用者設定的三次段考日期進行向後監測
}

data class ExamScheduleItem(
    val id: Int,
    val name: String,
    val dateString: String = "" // Format: "yyyy-MM-dd", e.g. "2026-10-15"
)

data class ExamScheduleConfig(
    val exam1: ExamScheduleItem = ExamScheduleItem(1, "第一次期中考", ""),
    val exam2: ExamScheduleItem = ExamScheduleItem(2, "第二次期中考", ""),
    val exam3: ExamScheduleItem = ExamScheduleItem(3, "期末考", "")
) {
    fun toList(): List<ExamScheduleItem> = listOf(exam1, exam2, exam3)
}

enum class SystemLogCategory(val label: String) {
    ALL("全部"),
    NOTIFICATION("通知派送"),
    SCORE_CHECK("背景檢查"),
    SCHOOL_SYNC("校務連線"),
    TRAFFIC_GUARD("流量防護"),
    CALENDAR_WIDGET("課表與行事曆"),
    ERROR("異常警示")
}

enum class SystemLogSeverity(val label: String) {
    SUCCESS("成功"),
    INFO("資訊"),
    BLOCKED("已攔截"),
    WARNING("略過/休眠"),
    ERROR("異常")
}

data class SystemLogEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val category: SystemLogCategory,
    val severity: SystemLogSeverity,
    val title: String,
    val detail: String = "",
    val durationMs: Long? = null
) {
    val formattedDateTime: String
        get() {
            val sdf = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.TAIWAN).apply {
                timeZone = TimeZone.getTimeZone("Asia/Taipei")
            }
            return sdf.format(Date(timestamp))
        }

    val formattedTimeOnly: String
        get() {
            val sdf = SimpleDateFormat("HH:mm:ss", Locale.TAIWAN).apply {
                timeZone = TimeZone.getTimeZone("Asia/Taipei")
            }
            return sdf.format(Date(timestamp))
        }
}
