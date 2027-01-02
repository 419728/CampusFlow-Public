package com.example.ui.screens

import com.example.ui.components.GlassOutlinedButton
import com.example.ui.components.GlassTonalButton
import com.example.ui.components.GlassButton

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.ExamScheduleConfig
import com.example.data.model.ScanMonitoringMode
import com.example.data.model.TargetExamOrder
import com.example.ui.theme.ScoreFailContainer
import com.example.ui.theme.ScoreFailRed
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun NotificationsHubSubScreen(
    uiState: MainUiState,
    onToggleMorningNotif: (Boolean) -> Unit,
    onToggleCalendarNotif: (Boolean) -> Unit,
    onToggleScoreNotification: (Boolean) -> Unit,
    onOpenMorning: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenScore: () -> Unit,
    onOpenSystemLogs: () -> Unit
) {
    val morningTimeStr = String.format(
        Locale.TAIWAN,
        "%02d:%02d",
        uiState.morningCourseNotifHour,
        uiState.morningCourseNotifMinute
    )
    val morningSummary = if (uiState.morningCourseNotifEnabled) {
        "已啟用 · 每日 $morningTimeStr · ${if (uiState.morningSkipHolidays) "自動略過假日" else "包含假日"} · 點此設定"
    } else {
        "已關閉 · 每日早安課表與時間推播 · 點此進入設定"
    }

    val leadLabel = when (uiState.calendarNotifLeadMinutes) {
        15 -> "15 分前"
        30 -> "30 分前"
        60 -> "1 小時前"
        1440 -> "1 天前"
        else -> "${uiState.calendarNotifLeadMinutes} 分前"
    }
    val calendarSyncText = if (uiState.calendarAutoSyncEnabled) {
        "背景每 ${uiState.calendarAutoSyncFrequencyHours} 小時自動同步"
    } else {
        "背景同步已關閉"
    }
    val calendarSummary = if (uiState.calendarNotifEnabled) {
        "已啟用 · 活動 $leadLabel 提醒 · $calendarSyncText"
    } else {
        "提醒已關閉 · $calendarSyncText · 點此進入設定"
    }

    val targetExamLabel = uiState.targetMonitoredExamName.ifBlank {
        TargetExamOrder.fromOrder(uiState.targetMonitoredExamOrder).label
    }
    val scoreSummary = when {
        uiState.isScoreNotificationEnabled && !uiState.hasSavedCredentials ->
            "已啟用但尚未同步加密密碼 · 點此完成設定"
        uiState.isScoreNotificationEnabled ->
            "已啟用 · 鎖定【$targetExamLabel】· 每 ${uiState.scanFrequencyHours} 小時檢查"
        else ->
            "已關閉 · 背景自動檢查校務新成績 · 點此進入設定"
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var systemNotifEnabled by remember {
        mutableStateOf(
            runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true)
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemNotifEnabled = runCatching {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }.getOrDefault(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!systemNotifEnabled) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ScoreFailContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { openAppNotificationSettings(context) }
                    .testTag("notif_permission_warning_banner")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsOff,
                        contentDescription = null,
                        tint = ScoreFailRed,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "系統通知權限未開啟",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ScoreFailRed
                        )
                        Text(
                            text = "目前 Android 系統封鎖了本 App 的通知，點擊前往系統設定開啟。",
                            style = MaterialTheme.typography.bodySmall,
                            color = ScoreFailRed.copy(alpha = 0.9f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = ScoreFailRed
                    )
                }
            }
        }

        Text(
            text = "各項通知皆可獨立快速開關，點擊卡片可進入專屬詳細設定頁。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        NotificationHubSummaryCard(
            icon = Icons.Default.WbSunny,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBg = MaterialTheme.colorScheme.primaryContainer,
            title = "晨間今日課程提醒",
            summary = morningSummary,
            enabled = uiState.morningCourseNotifEnabled,
            badgeText = if (uiState.morningCourseNotifEnabled) morningTimeStr else "未啟用",
            cardTestTag = "notif_hub_morning_card",
            switchTestTag = "morning_course_notif_switch",
            onToggle = onToggleMorningNotif,
            onClick = onOpenMorning
        )

        NotificationHubSummaryCard(
            icon = Icons.Default.EventAvailable,
            iconTint = MaterialTheme.colorScheme.secondary,
            iconBg = MaterialTheme.colorScheme.secondaryContainer,
            title = "學校行事曆通知與同步",
            summary = calendarSummary,
            enabled = uiState.calendarNotifEnabled,
            badgeText = when {
                uiState.calendarNotifEnabled && uiState.calendarAutoSyncEnabled -> "提醒+同步"
                uiState.calendarNotifEnabled -> leadLabel
                uiState.calendarAutoSyncEnabled -> "僅背景同步"
                else -> "未啟用"
            },
            cardTestTag = "notif_hub_calendar_card",
            switchTestTag = "calendar_notif_switch",
            onToggle = onToggleCalendarNotif,
            onClick = onOpenCalendar
        )

        NotificationHubSummaryCard(
            icon = Icons.Default.Grading,
            iconTint = TcfshGoldAccent,
            iconBg = TcfshGoldAccent.copy(alpha = 0.16f),
            title = "段考新成績推播通知",
            summary = scoreSummary,
            enabled = uiState.isScoreNotificationEnabled,
            badgeText = if (uiState.isScoreNotificationEnabled) targetExamLabel else "未啟用",
            isWarning = uiState.isScoreNotificationEnabled && !uiState.hasSavedCredentials,
            cardTestTag = "notif_hub_score_card",
            switchTestTag = "score_notification_switch",
            onToggle = onToggleScoreNotification,
            onClick = onOpenScore
        )

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenSystemLogs)
                .testTag("notif_hub_logs_banner")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = ScorePassGreen,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "背景流量與推播稽核",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "僅在授權「行事曆同步」或「成績檢查」時連線，每次通知與連線皆記錄於系統日誌。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "查看日誌",
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun NotificationHubSummaryCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    summary: String,
    enabled: Boolean,
    badgeText: String,
    isWarning: Boolean = false,
    cardTestTag: String,
    switchTestTag: String,
    onToggle: (Boolean) -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .testTag(cardTestTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            isWarning -> ScoreFailContainer
                            enabled -> ScorePassGreen.copy(alpha = 0.14f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = when {
                                isWarning -> ScoreFailRed
                                enabled -> ScorePassGreen
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag(switchTestTag)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isWarning) ScoreFailRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "詳細設定",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorningNotificationSubScreen(
    uiState: MainUiState,
    onToggleMorningNotif: (Boolean) -> Unit,
    onSetMorningTime: (Int, Int) -> Unit,
    onToggleMorningSkipHolidays: (Boolean) -> Unit,
    onPreviewMorningNotif: () -> Unit
) {
    var showTimePickerDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "啟用晨間今日課程提醒",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "純本機排程讀取已快取課表，不消耗背景網路流量",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = uiState.morningCourseNotifEnabled,
                    onCheckedChange = onToggleMorningNotif,
                    modifier = Modifier.testTag("morning_course_notif_switch")
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "通知發送時間",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(
                                Locale.TAIWAN,
                                "%02d:%02d",
                                uiState.morningCourseNotifHour,
                                uiState.morningCourseNotifMinute
                            ),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    GlassTonalButton(
                        onClick = { showTimePickerDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("morning_custom_time_btn")
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("自訂時間")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(6 to 30, 7 to 0, 7 to 30, 8 to 0).forEach { (h, m) ->
                        val selected = uiState.morningCourseNotifHour == h && uiState.morningCourseNotifMinute == m
                        FilterChip(
                            selected = selected,
                            onClick = { onSetMorningTime(h, m) },
                            label = {
                                Text(
                                    text = String.format(Locale.TAIWAN, "%02d:%02d", h, m),
                                    fontSize = 12.sp
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "國定假日與學校假日不提醒",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "自動比對台灣國定假日、週休二日及學校 iCal 放假日程",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.morningSkipHolidays,
                        onCheckedChange = onToggleMorningSkipHolidays,
                        modifier = Modifier.testTag("morning_skip_holidays_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val holidayText = if (uiState.todayHolidayStatus.isHoliday) {
                        "今日判定為休息/假日 (${uiState.todayHolidayStatus.reason})" +
                            if (uiState.morningSkipHolidays) "，自動略過推播" else "，仍將依課表提醒"
                    } else {
                        "今日為上課日，若課表已有排課將在 ${
                            String.format(Locale.TAIWAN, "%02d:%02d", uiState.morningCourseNotifHour, uiState.morningCourseNotifMinute)
                        } 推播今日課程"
                    }
                    Text(
                        text = holidayText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                GlassOutlinedButton(
                    onClick = onPreviewMorningNotif,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("preview_morning_notif_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("立即發送今日課程測試通知")
                }
            }
        }
    }

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = uiState.morningCourseNotifHour,
            initialMinute = uiState.morningCourseNotifMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text("設定晨間課程提醒時間") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                GlassButton(
                    onClick = {
                        onSetMorningTime(timePickerState.hour, timePickerState.minute)
                        showTimePickerDialog = false
                    }
                ) {
                    Text("確定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
fun CalendarNotificationSubScreen(
    uiState: MainUiState,
    onToggleCalendarNotif: (Boolean) -> Unit,
    onSetCalendarLeadMinutes: (Int) -> Unit,
    onToggleCalendarAutoSync: (Boolean) -> Unit,
    onSetCalendarAutoSyncFrequencyHours: (Int) -> Unit,
    onPreviewCalendarNotif: () -> Unit,
    onShowCalendarLogs: () -> Unit
) {
    val taipeiFmt = remember {
        SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Card 1: Local Calendar Event Reminder
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventAvailable,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "學校行事曆活動提醒",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "自動追蹤 iCal 活動與開學/考試/放假日程（全天活動於 08:00 提醒）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = uiState.calendarNotifEnabled,
                        onCheckedChange = onToggleCalendarNotif,
                        modifier = Modifier.testTag("calendar_notif_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "提前提醒時間",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val leadOptions = listOf(
                        15 to "15分前",
                        30 to "30分前",
                        60 to "1小時前",
                        1440 to "1天前"
                    )
                    leadOptions.forEach { (mins, label) ->
                        FilterChip(
                            selected = uiState.calendarNotifLeadMinutes == mins,
                            onClick = { onSetCalendarLeadMinutes(mins) },
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (uiState.calendarEvents.isNotEmpty()) {
                        "目前已訂閱 ${uiState.calendarEvents.size} 筆學校行事曆事件，將自動去重並於活動前推播。"
                    } else {
                        "尚未訂閱學校行事曆，請先前往「課表行事曆 → 學校行事曆」輸入 .ics 網址。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(12.dp))
                GlassOutlinedButton(
                    onClick = onPreviewCalendarNotif,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("preview_calendar_notif_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("立即發送行事曆測試通知")
                }
            }
        }

        // Card 2: Background iCal Auto-Sync
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "行事曆背景自動同步 (.ics)",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "依所選週期自動於背景抓取最新行事曆並留存連線紀錄",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.calendarAutoSyncEnabled,
                        onCheckedChange = onToggleCalendarAutoSync,
                        modifier = Modifier.testTag("calendar_auto_sync_switch")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "背景自動檢查頻率",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(6, 12, 24).forEach { h ->
                        FilterChip(
                            selected = uiState.calendarAutoSyncFrequencyHours == h,
                            onClick = { onSetCalendarAutoSyncFrequencyHours(h) },
                            label = { Text("${h}小時", fontSize = 12.sp) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calendar_sync_freq_${h}h")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val calSyncInfo = if (uiState.icalUrl.isBlank()) {
                        "尚未輸入學校 .ics 訂閱網址，背景同步排程將暫緩連線；請至「課表行事曆 → 學校行事曆」貼上網址。"
                    } else {
                        val lastText = if (uiState.icalLastSyncTimestamp > 0L) {
                            taipeiFmt.format(Date(uiState.icalLastSyncTimestamp))
                        } else "尚未同步"
                        val stateLabel = if (uiState.calendarAutoSyncEnabled) {
                            "已啟用每 ${uiState.calendarAutoSyncFrequencyHours} 小時背景同步"
                        } else {
                            "背景自動同步目前為關閉狀態"
                        }
                        "$stateLabel · 上次更新：$lastText"
                    }
                    Text(
                        text = calSyncInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                GlassOutlinedButton(
                    onClick = onShowCalendarLogs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("view_calendar_sync_logs_btn"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("查看行事曆背景連線日誌")
                }
            }
        }
    }
}

@Composable
fun ScoreNotificationSubScreen(
    uiState: MainUiState,
    onToggleNotification: (Boolean) -> Unit,
    onSelectTargetExam: (String, String, Int) -> Unit,
    onSetDuration: (Int) -> Unit,
    onSetFrequency: (Int) -> Unit,
    onSetMode: (ScanMonitoringMode) -> Unit,
    onTriggerTest: () -> Unit,
    onShowLogs: () -> Unit,
    onEditExamDate: (Int, String) -> Unit,
    onShowPasswordDialog: () -> Unit,
    onSyncPassword: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Card 1: Master Switch & Credential Warning
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(TcfshGoldAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Grading,
                                contentDescription = null,
                                tint = TcfshGoldAccent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "啟用段考新成績背景監控",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "依指定週期定期連線校務系統並自動偵測新公佈科目分數",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = uiState.isScoreNotificationEnabled,
                        onCheckedChange = onToggleNotification,
                        modifier = Modifier.testTag("score_notification_switch")
                    )
                }

                if (!uiState.hasSavedCredentials) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ScoreFailContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "背景檢查尚未同步加密密碼，請先同步或輸入密碼以啟用背景登入。",
                                style = MaterialTheme.typography.bodySmall,
                                color = ScoreFailRed
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = onSyncPassword) { Text("同步當前密碼") }
                                TextButton(onClick = onShowPasswordDialog) { Text("手動輸入密碼") }
                            }
                        }
                    }
                }
            }
        }

        // Card 2: Target Exam Selection
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "指定監控目標段考",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(4.dp))
                val effectiveTargetLabel = uiState.targetMonitoredExamName.ifBlank {
                    TargetExamOrder.fromOrder(uiState.targetMonitoredExamOrder).label
                }
                Text(
                    text = "目前鎖定檢查：【$effectiveTargetLabel】（不會誤查已結算之其他段考）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(10.dp))

                val regularPortalExams = remember(uiState.exams) {
                    uiState.exams.filterNot {
                        it.examName.contains("平時") || it.examName.contains("日常")
                    }
                }

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "target_latest") {
                        val selected = uiState.targetMonitoredExamId.isBlank() &&
                            uiState.targetMonitoredExamOrder == TargetExamOrder.LATEST.orderIndex
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTargetExam("", "", TargetExamOrder.LATEST.orderIndex) },
                            label = { Text(TargetExamOrder.LATEST.label, fontSize = 12.sp) },
                            modifier = Modifier.testTag("target_exam_latest")
                        )
                    }

                    if (regularPortalExams.isNotEmpty()) {
                        items(regularPortalExams.size) { idx ->
                            val exam = regularPortalExams[idx]
                            val inferredOrder = when {
                                exam.examName.contains("一") || exam.examName.contains("1") -> 1
                                exam.examName.contains("二") || exam.examName.contains("2") -> 2
                                exam.examName.contains("期末") || exam.examName.contains("三") || exam.examName.contains("3") -> 3
                                else -> (idx + 1).coerceIn(1, 3)
                            }
                            val isSelected = uiState.targetMonitoredExamId == exam.itemId ||
                                (uiState.targetMonitoredExamId.isBlank() && uiState.targetMonitoredExamName == exam.examName)
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectTargetExam(exam.itemId, exam.examName, inferredOrder) },
                                label = { Text(exam.examName, fontSize = 12.sp) },
                                modifier = Modifier.testTag("target_exam_portal_${exam.itemId}")
                            )
                        }
                    } else {
                        val presets = listOf(
                            TargetExamOrder.FIRST_MIDTERM,
                            TargetExamOrder.SECOND_MIDTERM,
                            TargetExamOrder.FINAL_EXAM
                        )
                        items(presets) { preset ->
                            val isSelected = uiState.targetMonitoredExamId.isBlank() &&
                                uiState.targetMonitoredExamOrder == preset.orderIndex
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectTargetExam("", preset.label, preset.orderIndex) },
                                label = { Text(preset.label, fontSize = 12.sp) },
                                modifier = Modifier.testTag("target_exam_order_${preset.orderIndex}")
                            )
                        }
                    }
                }

                if (regularPortalExams.isNotEmpty() && regularPortalExams.size < 3) {
                    val missingPresets = listOf(
                        TargetExamOrder.SECOND_MIDTERM,
                        TargetExamOrder.FINAL_EXAM
                    ).filter { preset ->
                        regularPortalExams.none {
                            (preset.orderIndex == 2 && (it.examName.contains("二") || it.examName.contains("2"))) ||
                                (preset.orderIndex == 3 && (it.examName.contains("期末") || it.examName.contains("三") || it.examName.contains("3")))
                        }
                    }
                    if (missingPresets.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            missingPresets.forEach { preset ->
                                val isSelected = uiState.targetMonitoredExamId.isBlank() &&
                                    uiState.targetMonitoredExamOrder == preset.orderIndex
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectTargetExam("", preset.label, preset.orderIndex) },
                                    label = { Text("預約監控：${preset.label}", fontSize = 11.sp) },
                                    modifier = Modifier.testTag("target_exam_preset_${preset.orderIndex}")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 3: Window Mode, Frequency & Immediate Actions
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "監測期間判定模式",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.monitoringMode == ScanMonitoringMode.AUTO_SEMESTER_ITEMS,
                        onClick = { onSetMode(ScanMonitoringMode.AUTO_SEMESTER_ITEMS) },
                        label = { Text("自動段考項目比對", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = uiState.monitoringMode == ScanMonitoringMode.CUSTOM_SCHEDULE,
                        onClick = { onSetMode(ScanMonitoringMode.CUSTOM_SCHEDULE) },
                        label = { Text("自訂段考日期監控", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (uiState.monitoringMode == ScanMonitoringMode.CUSTOM_SCHEDULE) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val cfg: ExamScheduleConfig = uiState.examScheduleConfig
                    listOf(cfg.exam1, cfg.exam2, cfg.exam3).forEach { examItem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onEditExamDate(examItem.id, examItem.name) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(examItem.name, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = examItem.dateString.ifBlank { "未設定 · 點此輸入" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "考後持續監測天數",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(2, 3, 5, 7).forEach { days ->
                            FilterChip(
                                selected = uiState.scanDurationDays == days,
                                onClick = { onSetDuration(days) },
                                label = { Text("${days}天", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.monitoringWindowStatus,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "背景檢查頻率",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 6, 8, 12).forEach { h ->
                        FilterChip(
                            selected = uiState.scanFrequencyHours == h,
                            onClick = { onSetFrequency(h) },
                            label = { Text("${h}小時", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassOutlinedButton(
                        onClick = onTriggerTest,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("score_trigger_test_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("即時檢查測試", fontSize = 12.sp)
                    }

                    GlassButton(
                        onClick = onShowLogs,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("score_view_logs_btn"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("檢視檢查紀錄", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
