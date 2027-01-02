package com.example.ui.screens

import com.example.ui.components.GlassTonalButton
import com.example.ui.components.GlassButton

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CalendarEvent
import com.example.data.model.ICalSubscription
import com.example.data.model.TodoItem
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainUiState
import com.example.util.TaiwanHolidayProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun CalendarScreen(
    uiState: MainUiState,
    onSyncICal: (String) -> Unit,
    onSaveAndSyncSubscription: (String?, String, String, Long, Boolean) -> Unit = { _, _, url, _, _ -> onSyncICal(url) },
    onSyncAllSubscriptions: () -> Unit = {},
    onSyncSingleSubscription: (String) -> Unit = {},
    onToggleSubscription: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteSubscription: (String) -> Unit = {},
    onClearICal: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit = {},
    onSetAutoSyncFrequencyHours: (Int) -> Unit = {},
    onDismissMessage: () -> Unit,
    onSelectDate: (String) -> Unit,
    onChangeMonth: (Int) -> Unit
) {
    val subscriptions = uiState.icalSubscriptions
    var showSubscriptionManager by remember { mutableStateOf(subscriptions.isEmpty()) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingSubscription by remember { mutableStateOf<ICalSubscription?>(null) }
    var deletingSubscription by remember { mutableStateOf<ICalSubscription?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val taipeiZone = remember { TimeZone.getTimeZone("Asia/Taipei") }
    val todayKey = remember { TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis()) }

    val displayYear = uiState.calendarDisplayYear
    val displayMonth = uiState.calendarDisplayMonthZeroBased

    val monthCalendarCells = remember(displayYear, displayMonth) {
        buildMonthCells(displayYear, displayMonth, taipeiZone)
    }

    val selectedHolidayStatus = remember(uiState.selectedCalendarDateKey, uiState.calendarEvents) {
        TaiwanHolidayProvider.getHolidayStatus(
            dateKey = uiState.selectedCalendarDateKey,
            iCalEvents = uiState.calendarEvents,
            includeWeekendAsRest = true
        )
    }

    val selectedDayEvents = remember(uiState.selectedCalendarDateKey, uiState.calendarEvents) {
        uiState.calendarEvents.filter { TaiwanHolidayProvider.dateOverlapsEvent(uiState.selectedCalendarDateKey, it) }
    }

    val selectedDayTodos = remember(uiState.selectedCalendarDateKey, uiState.todos) {
        uiState.todos.filter { todo ->
            todo.dueTimestamp?.let { TaiwanHolidayProvider.formatDateKey(it) == uiState.selectedCalendarDateKey } == true
        }
    }

    val monthHolidays = remember(displayYear, displayMonth) {
        TaiwanHolidayProvider.getNationalHolidaysForMonth(displayYear, displayMonth)
    }

    val monthSchoolEvents = remember(displayYear, displayMonth, uiState.calendarEvents) {
        val monthStart = Calendar.getInstance(taipeiZone).apply {
            clear()
            set(displayYear, displayMonth, 1, 0, 0, 0)
        }.timeInMillis
        val monthEnd = Calendar.getInstance(taipeiZone).apply {
            clear()
            set(displayYear, displayMonth, 1, 0, 0, 0)
            add(Calendar.MONTH, 1)
        }.timeInMillis - 1L
        uiState.calendarEvents.filter { it.startMillis <= monthEnd && it.endMillis >= monthStart }
    }

    val enabledSubCount = remember(subscriptions) { subscriptions.count { it.isEnabled } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
    ) {
        // Sync feedback banner
        if (uiState.calendarSyncMessage != null) {
            item(key = "ical_sync_msg") {
                val isError = uiState.calendarSyncMessage.contains("失敗") || uiState.calendarSyncMessage.contains("錯誤")
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isError) ScoreFailContainer else ScorePassContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.calendarSyncMessage,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = if (isError) ScoreFailRed else ScorePassGreen,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissMessage, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "關閉提示", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // 1. Multi-iCal Subscription Bento Card
        item(key = "ical_sub_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RssFeed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "iCal 日曆訂閱管理",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                val syncSub = if (subscriptions.isNotEmpty()) {
                                    val autoTag = if (uiState.calendarAutoSyncEnabled) {
                                        " · 每${uiState.calendarAutoSyncFrequencyHours}h自動"
                                    } else {
                                        " · 僅手動"
                                    }
                                    "已啟用 $enabledSubCount/${subscriptions.size} 個日曆 · 共 ${uiState.calendarEvents.size} 筆活動$autoTag"
                                } else {
                                    "已內建台灣 2025–2027 國定假日 · 支援多項 .ics 訂閱"
                                }
                                Text(
                                    text = syncSub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row {
                            if (enabledSubCount > 0) {
                                IconButton(
                                    onClick = onSyncAllSubscriptions,
                                    enabled = !uiState.isSyncingCalendar,
                                    modifier = Modifier.testTag("calendar_quick_sync_button")
                                ) {
                                    if (uiState.isSyncingCalendar) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Sync, contentDescription = "一鍵同步全部日曆")
                                    }
                                }
                            }
                            IconButton(
                                onClick = { showSubscriptionManager = !showSubscriptionManager },
                                modifier = Modifier.testTag("toggle_ical_manager_button")
                            ) {
                                Icon(
                                    imageVector = if (showSubscriptionManager) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showSubscriptionManager) "收合訂閱管理" else "展開訂閱管理"
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSubscriptionManager) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Action row: Add calendar + Sync All + Clear All
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassTonalButton(
                                    onClick = {
                                        editingSubscription = null
                                        showEditDialog = true
                                    },
                                    enabled = !uiState.isSyncingCalendar,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_ical_subscription_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("新增日曆", maxLines = 1)
                                }

                                if (subscriptions.isNotEmpty()) {
                                    GlassButton(
                                        onClick = onSyncAllSubscriptions,
                                        enabled = enabledSubCount > 0 && !uiState.isSyncingCalendar,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("sync_all_ical_button")
                                    ) {
                                        if (uiState.isSyncingCalendar) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("同步中...", maxLines = 1)
                                        } else {
                                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("一鍵全同步", maxLines = 1)
                                        }
                                    }
                                }
                            }

                            if (subscriptions.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "尚未新增任何 iCal 日曆。點擊「新增日曆」貼上學校、社團或個人 .ics / webcal:// 網址，並可自訂名稱、顏色與獨立開關。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                subscriptions.forEach { sub ->
                                    ICalSubscriptionItemRow(
                                        subscription = sub,
                                        taipeiZone = taipeiZone,
                                        isSyncing = uiState.isSyncingCalendar,
                                        onToggle = { enabled -> onToggleSubscription(sub.id, enabled) },
                                        onSyncSingle = { onSyncSingleSubscription(sub.id) },
                                        onEdit = {
                                            editingSubscription = sub
                                            showEditDialog = true
                                        },
                                        onDelete = { deletingSubscription = sub }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { showClearAllConfirm = true },
                                        enabled = !uiState.isSyncingCalendar,
                                        modifier = Modifier.testTag("clear_all_ical_button")
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteSweep,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("清除全部訂閱", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "背景自動同步已啟用日曆",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "開啟後僅依所選頻率於背景更新並留下連線日誌",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = uiState.calendarAutoSyncEnabled,
                                    onCheckedChange = onToggleAutoSync,
                                    modifier = Modifier.testTag("calendar_tab_auto_sync_switch")
                                )
                            }

                            AnimatedVisibility(visible = uiState.calendarAutoSyncEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(6, 12, 24).forEach { h ->
                                        FilterChip(
                                            selected = uiState.calendarAutoSyncFrequencyHours == h,
                                            onClick = { onSetAutoSyncFrequencyHours(h) },
                                            label = { Text("${h}小時", fontSize = 12.sp) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Interactive Monthly Calendar Card
        item(key = "month_grid_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Month navigation header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onChangeMonth(-1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上個月")
                            }
                            Text(
                                text = "${displayYear} 年 ${displayMonth + 1} 月",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            IconButton(onClick = { onChangeMonth(1) }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下個月")
                            }
                        }

                        GlassTonalButton(
                            onClick = { onSelectDate(todayKey) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("今天", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Weekday headers
                    Row(modifier = Modifier.fillMaxWidth()) {
                        val weekdays = listOf("日", "一", "二", "三", "四", "五", "六")
                        weekdays.forEachIndexed { idx, label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (idx == 0 || idx == 6) TcfshGoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Calendar 6x7 or 5x7 rows
                    monthCalendarCells.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            week.forEach { cell ->
                                if (cell == null) {
                                    Box(modifier = Modifier.weight(1f).height(46.dp))
                                } else {
                                    val isToday = cell.dateKey == todayKey
                                    val isSelected = cell.dateKey == uiState.selectedCalendarDateKey
                                    val natHoliday = TaiwanHolidayProvider.getNationalHoliday(cell.dateKey)
                                    val isRestHoliday = natHoliday != null && !natHoliday.isAdjustedWorkday
                                    val dayEvents = uiState.calendarEvents.filter {
                                        TaiwanHolidayProvider.dateOverlapsEvent(cell.dateKey, it)
                                    }
                                    val hasHolidayEvent = isRestHoliday || dayEvents.any { it.isHoliday }
                                    val distinctEventColors = dayEvents
                                        .filter { !it.isHoliday }
                                        .map { it.colorHex }
                                        .distinct()
                                        .take(3)
                                    val hasTodo = uiState.todos.any {
                                        !it.isCompleted && it.dueTimestamp?.let { ts ->
                                            TaiwanHolidayProvider.formatDateKey(ts) == cell.dateKey
                                        } == true
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    hasHolidayEvent -> TcfshGoldContainer.copy(alpha = 0.5f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { onSelectDate(cell.dateKey) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = cell.dayOfMonth.toString(),
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    isToday -> MaterialTheme.colorScheme.primary
                                                    hasHolidayEvent -> TcfshGoldAccent
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier.height(6.dp)
                                            ) {
                                                if (hasHolidayEvent) {
                                                    DotMarker(if (isSelected) Color.White else TcfshGoldAccent)
                                                }
                                                distinctEventColors.forEach { hex ->
                                                    DotMarker(if (isSelected) Color.White else Color(hex))
                                                }
                                                if (hasTodo) {
                                                    DotMarker(if (isSelected) Color.White else CampusPurple)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                    ) {
                        LegendDot(TcfshGoldAccent, "國定/學校假日")
                        LegendDot(TcfshBlueAccent, "訂閱日曆")
                        LegendDot(CampusPurple, "待辦截止")
                    }
                }
            }
        }

        // 3. Selected Date Agenda Detail Card
        item(key = "selected_day_agenda") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${uiState.selectedCalendarDateKey} 行程與狀態",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selectedHolidayStatus.isHoliday) TcfshGoldContainer else ScorePassContainer
                        ) {
                            Text(
                                text = if (selectedHolidayStatus.isHoliday) "休假日" else "上課日",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selectedHolidayStatus.isHoliday) TcfshGoldAccent else ScorePassGreen,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (selectedHolidayStatus.holidayName != null) {
                        Text(
                            text = "• ${selectedHolidayStatus.reason}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selectedHolidayStatus.isHoliday) TcfshGoldAccent else MaterialTheme.colorScheme.primary
                        )
                    }

                    if (selectedDayEvents.isEmpty() && selectedDayTodos.isEmpty() && selectedHolidayStatus.holidayName == null) {
                        Text(
                            text = "這天沒有已記錄的行事曆活動或待辦截止項目。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    selectedDayEvents.forEach { ev ->
                        CalendarEventRow(event = ev)
                    }

                    selectedDayTodos.forEach { todo ->
                        CalendarTodoRow(todo = todo)
                    }
                }
            }
        }

        // 4. Monthly Holidays & School Events Overview
        item(key = "month_events_header") {
            Text(
                text = "本月重要日程 (${displayMonth + 1} 月)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        if (monthHolidays.isEmpty() && monthSchoolEvents.isEmpty()) {
            item(key = "month_events_empty") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "本月尚無國定假日或已訂閱日曆活動",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(monthHolidays, key = { "nat_${it.dateKey}" }) { nh ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, TcfshGoldAccent.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDate(nh.dateKey) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TcfshGoldContainer
                        ) {
                            Text(
                                text = nh.dateKey.substring(5),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = TcfshGoldAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nh.name,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (nh.isAdjustedWorkday) "行政院補行上班上課日" else "中華民國國定假日（晨間通知自動略過）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(monthSchoolEvents, key = { "ev_${it.sourceId}_${it.uid}_${it.startMillis}" }) { ev ->
                val dateKey = TaiwanHolidayProvider.formatDateKey(ev.startMillis)
                val accentColor = if (ev.isHoliday) TcfshGoldAccent else Color(ev.colorHex)
                val badgeBg = if (ev.isHoliday) TcfshGoldContainer else Color(ev.colorHex).copy(alpha = 0.14f)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDate(dateKey) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = dateKey.substring(5),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = ev.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (ev.sourceLabel.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = badgeBg
                                    ) {
                                        Text(
                                            text = ev.sourceLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = accentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            val sub = listOfNotNull(
                                if (ev.isAllDay) "全天" else SimpleDateFormat("HH:mm", Locale.TAIWAN).apply {
                                    timeZone = taipeiZone
                                }.format(Date(ev.startMillis)),
                                ev.location.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Add / Edit iCal Subscription Dialog
    if (showEditDialog) {
        val defaultColor = editingSubscription?.colorHex
            ?: ICalSubscription.COLOR_PALETTE[subscriptions.size % ICalSubscription.COLOR_PALETTE.size].second
        ICalSubscriptionEditDialog(
            initial = editingSubscription,
            defaultColorHex = defaultColor,
            onDismiss = { showEditDialog = false },
            onSaveAndSync = { id, name, url, colorHex, isEnabled ->
                showEditDialog = false
                onSaveAndSyncSubscription(id, name, url, colorHex, isEnabled)
            }
        )
    }

    // Delete single subscription confirmation
    deletingSubscription?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSubscription = null },
            title = { Text("刪除日曆訂閱") },
            text = { Text("確定要刪除「${target.name}」嗎？此日曆的快取活動將會一併移除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteSubscription(target.id)
                        deletingSubscription = null
                    },
                    modifier = Modifier.testTag("confirm_delete_ical_button")
                ) {
                    Text("刪除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSubscription = null }) {
                    Text("取消")
                }
            }
        )
    }

    // Clear all subscriptions confirmation
    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text("清除全部日曆訂閱") },
            text = { Text("確定要移除全部 ${subscriptions.size} 個 iCal 日曆與快取活動嗎？（內建台灣國定假日仍會保留）") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllConfirm = false
                        onClearICal()
                    }
                ) {
                    Text("全部清除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun ICalSubscriptionItemRow(
    subscription: ICalSubscription,
    taipeiZone: TimeZone,
    isSyncing: Boolean,
    onToggle: (Boolean) -> Unit,
    onSyncSingle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = Color(subscription.colorHex)
    val timeFmt = remember {
        SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).apply { timeZone = taipeiZone }
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (subscription.isEnabled) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (subscription.lastSyncError.isNotBlank()) {
                ScoreFailRed.copy(alpha = 0.45f)
            } else {
                accent.copy(alpha = if (subscription.isEnabled) 0.35f else 0.15f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ical_sub_row_${subscription.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (subscription.isEnabled) accent else accent.copy(alpha = 0.35f))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subscription.name.ifBlank { "未命名日曆" },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (subscription.isEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaText = buildString {
                        append("${subscription.eventCount} 筆活動")
                        if (subscription.lastSyncTimestamp > 0L) {
                            append(" · 更新於 ${timeFmt.format(Date(subscription.lastSyncTimestamp))}")
                        } else {
                            append(" · 尚未同步")
                        }
                    }
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = subscription.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("ical_sub_switch_${subscription.id}")
                )
            }

            if (subscription.lastSyncError.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "上次同步失敗：${subscription.lastSyncError}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ScoreFailRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subscription.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                IconButton(
                    onClick = onSyncSingle,
                    enabled = !isSyncing,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = "同步 ${subscription.name}",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onEdit,
                    enabled = !isSyncing,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "編輯 ${subscription.name}",
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    enabled = !isSyncing,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "刪除 ${subscription.name}",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ICalSubscriptionEditDialog(
    initial: ICalSubscription?,
    defaultColorHex: Long,
    onDismiss: () -> Unit,
    onSaveAndSync: (String?, String, String, Long, Boolean) -> Unit
) {
    var nameInput by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var urlInput by remember(initial) { mutableStateOf(initial?.url ?: "") }
    var selectedColorHex by remember(initial) { mutableStateOf(initial?.colorHex ?: defaultColorHex) }
    var isEnabled by remember(initial) { mutableStateOf(initial?.isEnabled ?: true) }

    val canSave = urlInput.trim().isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) "新增 iCal 日曆訂閱" else "編輯日曆訂閱",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("日曆名稱") },
                    placeholder = { Text("例如：學校行事曆、社團活動、段考日程") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ical_name_input")
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("iCal 網址 (.ics / webcal://)") },
                    placeholder = { Text("https://calendar.google.com/.../basic.ics") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ical_url_input")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "標記顏色",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ICalSubscription.COLOR_PALETTE.forEach { (label, hex) ->
                            val isSelected = selectedColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { selectedColorHex = hex }
                                    .testTag("ical_color_$label"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "已選擇 $label",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "啟用並顯示於月曆",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = isEnabled,
                        onCheckedChange = { isEnabled = it }
                    )
                }
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    onSaveAndSync(
                        initial?.id,
                        nameInput.trim().ifBlank { "訂閱日曆" },
                        urlInput.trim(),
                        selectedColorHex,
                        isEnabled
                    )
                },
                enabled = canSave,
                modifier = Modifier.testTag("sync_ical_button")
            ) {
                Text(if (isEnabled) "儲存並同步" else "儲存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

private data class CalendarDayCell(
    val dayOfMonth: Int,
    val dateKey: String
)

private fun buildMonthCells(year: Int, monthZeroBased: Int, timeZone: TimeZone): List<CalendarDayCell?> {
    val cal = Calendar.getInstance(timeZone).apply {
        clear()
        set(year, monthZeroBased, 1)
    }
    val firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells = mutableListOf<CalendarDayCell?>()
    repeat(firstDayOfWeek) { cells.add(null) }
    for (d in 1..maxDay) {
        cells.add(
            CalendarDayCell(
                dayOfMonth = d,
                dateKey = TaiwanHolidayProvider.formatDateKey(year, monthZeroBased, d)
            )
        )
    }
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    return cells
}

@Composable
private fun DotMarker(color: Color) {
    Box(
        modifier = Modifier
            .size(5.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        DotMarker(color)
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CalendarEventRow(event: CalendarEvent) {
    val timeFmt = remember {
        SimpleDateFormat("HH:mm", Locale.TAIWAN).apply {
            timeZone = TimeZone.getTimeZone("Asia/Taipei")
        }
    }
    val accent = if (event.isHoliday) TcfshGoldAccent else Color(event.colorHex)
    val pillBg = if (event.isHoliday) TcfshGoldContainer else Color(event.colorHex).copy(alpha = 0.14f)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Event,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (event.sourceLabel.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = pillBg
                    ) {
                        Text(
                            text = event.sourceLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            val meta = if (event.isAllDay) {
                "全天活動${if (event.location.isNotBlank()) " · ${event.location}" else ""}"
            } else {
                "${timeFmt.format(Date(event.startMillis))} ~ ${timeFmt.format(Date(event.endMillis))}" +
                    if (event.location.isNotBlank()) " · ${event.location}" else ""
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (event.description.isNotBlank()) {
                Text(
                    text = event.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CalendarTodoRow(todo: TodoItem) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CampusPurpleContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (todo.isCompleted) Icons.Default.TaskAlt else Icons.Outlined.AssignmentLate,
                contentDescription = null,
                tint = CampusPurple,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "待辦 (${todo.category.label})：${todo.title}",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
