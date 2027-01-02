package com.example.ui.material3.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ICalSubscription
import com.example.ui.material3.components.M3EmptyStateCard
import com.example.ui.material3.components.M3SectionHeader
import com.example.ui.material3.components.M3TonalPill
import com.example.ui.material3.components.m3GroupedItemShape
import com.example.ui.viewmodel.MainUiState
import com.example.util.TaiwanHolidayProvider
import java.util.Calendar
import java.util.TimeZone

/**
 * Brand-new standalone Google Material 3 Calendar & iCal Subscription screen.
 */
@Composable
fun M3CalendarScreen(
    uiState: MainUiState,
    onSyncICal: (String) -> Unit,
    onSaveAndSyncSubscription: (String?, String, String, Long, Boolean) -> Unit,
    onSyncAllSubscriptions: () -> Unit,
    onSyncSingleSubscription: (String) -> Unit,
    onToggleSubscription: (String, Boolean) -> Unit,
    onDeleteSubscription: (String) -> Unit,
    onClearICal: () -> Unit,
    onToggleAutoSync: (Boolean) -> Unit,
    onSetAutoSyncFrequencyHours: (Int) -> Unit,
    onDismissMessage: () -> Unit,
    onSelectDate: (String) -> Unit,
    onChangeMonth: (Int) -> Unit
) {
    val taipeiZone = remember { TimeZone.getTimeZone("Asia/Taipei") }
    val todayKey = remember { TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis()) }
    val displayYear = uiState.calendarDisplayYear
    val displayMonth = uiState.calendarDisplayMonthZeroBased

    var showAddSubDialog by remember { mutableStateOf(false) }
    var showManageSubs by remember { mutableStateOf(false) }

    val monthCells = remember(displayYear, displayMonth) {
        val cal = Calendar.getInstance(taipeiZone).apply {
            clear()
            set(displayYear, displayMonth, 1)
        }
        val firstDayOffset = cal.get(Calendar.DAY_OF_WEEK) - 1 // Sun = 0
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        buildList<Int?> {
            repeat(firstDayOffset) { add(null) }
            for (d in 1..daysInMonth) add(d)
            while (size % 7 != 0) add(null)
        }
    }

    val selectedDayEvents = remember(uiState.selectedCalendarDateKey, uiState.calendarEvents) {
        uiState.calendarEvents.filter { TaiwanHolidayProvider.dateOverlapsEvent(uiState.selectedCalendarDateKey, it) }
    }
    val selectedHoliday = remember(uiState.selectedCalendarDateKey, uiState.calendarEvents) {
        TaiwanHolidayProvider.getHolidayStatus(uiState.selectedCalendarDateKey, uiState.calendarEvents, true)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
    ) {
        // Status banner if message present
        uiState.calendarSyncMessage?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismissMessage, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "關閉", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Month calendar card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { onChangeMonth(-1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上個月")
                        }
                        Text(
                            text = "${displayYear} 年 ${displayMonth + 1} 月",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        IconButton(onClick = { onChangeMonth(1) }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下個月")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                            Text(
                                text = w,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    monthCells.chunked(7).forEach { week ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            week.forEach { day ->
                                if (day == null) {
                                    Spacer(modifier = Modifier.weight(1f).height(42.dp))
                                } else {
                                    val dateKey = TaiwanHolidayProvider.formatDateKey(displayYear, displayMonth, day)
                                    val isSelected = dateKey == uiState.selectedCalendarDateKey
                                    val isToday = dateKey == todayKey
                                    val hasEvent = uiState.calendarEvents.any { TaiwanHolidayProvider.dateOverlapsEvent(dateKey, it) }
                                    val isHoliday = TaiwanHolidayProvider.getNationalHoliday(dateKey)?.let { !it.isAdjustedWorkday } == true

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(42.dp)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isToday -> MaterialTheme.colorScheme.primaryContainer
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .clickable { onSelectDate(dateKey) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$day",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                                ),
                                                color = when {
                                                    isSelected -> MaterialTheme.colorScheme.onPrimary
                                                    isHoliday -> MaterialTheme.colorScheme.error
                                                    isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (hasEvent) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(4.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                            else MaterialTheme.colorScheme.tertiary
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected day agenda
        item {
            M3SectionHeader(
                title = "${uiState.selectedCalendarDateKey} 行程",
                action = {
                    if (selectedHoliday.isHoliday || selectedHoliday.isWeekend) {
                        M3TonalPill(
                            text = selectedHoliday.holidayName ?: "週末休息",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            )
        }

        if (selectedDayEvents.isEmpty()) {
            item {
                M3EmptyStateCard(
                    icon = Icons.Default.EventNote,
                    title = "這天沒有行事曆活動",
                    description = "可訂閱學校或個人 iCal 行事曆網址自動同步活動。"
                )
            }
        } else {
            itemsIndexed(selectedDayEvents, key = { _, e -> "cal_${e.uid}" }) { idx, event ->
                Surface(
                    shape = m3GroupedItemShape(idx, selectedDayEvents.size),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(36.dp)
                                .clip(CircleShape)
                                .background(Color(event.colorHex))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(event.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = listOf(event.sourceLabel, event.location).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // iCal Subscriptions Controls
        item {
            M3SectionHeader(
                title = "iCal 行事曆訂閱（${uiState.icalSubscriptions.size}）",
                action = {
                    TextButton(onClick = { showManageSubs = !showManageSubs }) {
                        Text(if (showManageSubs) "收合" else "管理")
                    }
                }
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { showAddSubDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("新增訂閱")
                }
                OutlinedButton(
                    onClick = onSyncAllSubscriptions,
                    enabled = !uiState.isSyncingCalendar && uiState.icalSubscriptions.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    if (uiState.isSyncingCalendar) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("全部同步")
                }
            }
        }

        if (showManageSubs) {
            itemsIndexed(uiState.icalSubscriptions, key = { _, s -> "sub_${s.id}" }) { idx, sub ->
                Surface(
                    shape = m3GroupedItemShape(idx, uiState.icalSubscriptions.size),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = sub.isEnabled,
                            onCheckedChange = { onToggleSubscription(sub.id, it) }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sub.name.ifBlank { "iCal 訂閱" }, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${sub.eventCount} 筆活動", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onSyncSingleSubscription(sub.id) }) {
                            Icon(Icons.Default.Sync, contentDescription = "同步")
                        }
                        IconButton(onClick = { onDeleteSubscription(sub.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "刪除", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAddSubDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSubDialog = false },
            title = { Text("新增 iCal 行事曆訂閱") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("顯示名稱") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("iCal 網址（https:// 或 webcal://）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = url.isNotBlank(),
                    onClick = {
                        onSaveAndSyncSubscription(null, name.ifBlank { "行事曆訂閱" }, url.trim(), ICalSubscription.DEFAULT_COLOR_HEX, true)
                        showAddSubDialog = false
                    }
                ) { Text("新增並同步") }
            },
            dismissButton = {
                TextButton(onClick = { showAddSubDialog = false }) { Text("取消") }
            }
        )
    }
}
