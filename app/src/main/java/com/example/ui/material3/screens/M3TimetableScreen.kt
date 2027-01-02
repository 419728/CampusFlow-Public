package com.example.ui.material3.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.LessonItem
import com.example.ui.material3.components.M3EmptyStateCard
import com.example.ui.material3.components.M3TonalPill
import com.example.ui.material3.components.m3GroupedItemShape
import com.example.ui.material3.theme.LocalM3SemanticColors
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Brand-new standalone Google Material 3 Timetable screen.
 * Features clean day-pill selector with M3 tonal cards, period timeline rows,
 * lesson editing dialog, custom-date sync dialog, and restore-original menu.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3TimetableScreen(
    uiState: MainUiState,
    onSyncFromSchool: () -> Unit,
    onSyncWithDate: (String) -> Unit,
    onEditLesson: (LessonItem) -> Unit,
    onRestoreOriginal: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val timetable = uiState.timetable
    val semantic = LocalM3SemanticColors.current
    val todayDayOfWeek = remember {
        val d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        if (d == Calendar.SUNDAY) 7 else d - 1
    }

    var showWeekend by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableIntStateOf(todayDayOfWeek.coerceIn(1, 5)) }
    var editingSlot by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var showSyncDateDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val days = if (showWeekend) (1..7).toList() else (1..5).toList()
    val dayNames = mapOf(1 to "週一", 2 to "週二", 3 to "週三", 4 to "週四", 5 to "週五", 6 to "週六", 7 to "週日")
    val periodNumbers = remember(timetable) {
        timetable?.distinctPeriodNumbers ?: listOf(1, 2, 3, 4, 9, 5, 6, 7, 8)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.timetableSyncMessage) {
        uiState.timetableSyncMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onDismissMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Column {
                        Text("每週課表", style = MaterialTheme.typography.titleLarge)
                        val sub = when {
                            timetable == null || timetable.lessons.isEmpty() -> "未同步課表 · 支援離線編輯"
                            timetable.lastSyncTimestamp > 0L -> {
                                val ts = SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).format(Date(timetable.lastSyncTimestamp))
                                "上次同步：$ts"
                            }
                            else -> "本學期每週課表"
                        }
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSyncFromSchool,
                        enabled = !uiState.isLoadingTimetable,
                        modifier = Modifier.testTag("sync_timetable_button")
                    ) {
                        if (uiState.isLoadingTimetable) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = "同步本週課表")
                        }
                    }
                    IconButton(onClick = { showSyncDateDialog = true }) {
                        Icon(Icons.Default.DateRange, contentDescription = "指定日期同步")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多選項")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (showWeekend) "隱藏週末" else "顯示週末") },
                                onClick = {
                                    showWeekend = !showWeekend
                                    if (!showWeekend && selectedDay > 5) selectedDay = 5
                                    showMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("還原原始課表") },
                                onClick = {
                                    onRestoreOriginal()
                                    showMenu = false
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Day Selector Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                days.forEach { day ->
                    val isToday = day == todayDayOfWeek
                    val label = (dayNames[day] ?: "D$day") + if (isToday) " · 今" else ""
                    FilterChip(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        label = { Text(label) }
                    )
                }
            }

            if (timetable == null) {
                Box(modifier = Modifier.padding(16.dp)) {
                    M3EmptyStateCard(
                        icon = Icons.Default.TableChart,
                        title = "尚未載入課表資料",
                        description = "點擊下方按鈕從校務系統同步課表，或切換日期查詢。",
                        actionLabel = "立即同步課表",
                        onAction = onSyncFromSchool
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
                ) {
                    itemsIndexed(periodNumbers, key = { _, p -> "p_${selectedDay}_$p" }) { idx, period ->
                        val lesson = timetable.getLesson(selectedDay, period)
                        val isLunch = period == 9
                        val timeRange = timetable.getPeriodTimeRange(period)

                        Surface(
                            shape = m3GroupedItemShape(idx, periodNumbers.size),
                            color = if (isLunch) {
                                MaterialTheme.colorScheme.surfaceContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isLunch) {
                                    editingSlot = selectedDay to period
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = if (isLunch) 10.dp else 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 48.dp, height = 40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isLunch) MaterialTheme.colorScheme.surfaceContainerHighest
                                            else MaterialTheme.colorScheme.primaryContainer
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isLunch) "午休" else "第${period}節",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isLunch) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            isLunch -> "午休時間"
                                            lesson == null || lesson.subjectName.isBlank() -> "空堂（點擊可新增課程）"
                                            else -> lesson.subjectName
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (lesson == null || lesson.subjectName.isBlank()) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = listOf(timeRange, lesson?.roomOrTeacher.orEmpty())
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (lesson?.isCustomized == true) {
                                    M3TonalPill(
                                        text = "已自訂",
                                        containerColor = semantic.warningContainer,
                                        contentColor = semantic.onWarningContainer
                                    )
                                } else if (!isLunch) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "編輯",
                                        tint = MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingSlot?.let { (day, period) ->
        val existing = timetable?.getLesson(day, period)
        var subject by remember(day, period) { mutableStateOf(existing?.subjectName.orEmpty()) }
        var room by remember(day, period) { mutableStateOf(existing?.roomOrTeacher.orEmpty()) }

        AlertDialog(
            onDismissRequest = { editingSlot = null },
            title = { Text("編輯 ${dayNames[day]} 第${period}節") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("科目名稱") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("教室 / 教師（選填）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onEditLesson(
                        LessonItem(
                            periodNo = period,
                            dayOfWeek = day,
                            subjectName = subject.trim(),
                            roomOrTeacher = room.trim(),
                            courseCode = existing?.courseCode.orEmpty(),
                            startTime = existing?.startTime.orEmpty(),
                            endTime = existing?.endTime.orEmpty(),
                            isCustomized = true
                        )
                    )
                    editingSlot = null
                }) { Text("儲存") }
            },
            dismissButton = {
                TextButton(onClick = { editingSlot = null }) { Text("取消") }
            }
        )
    }

    if (showSyncDateDialog) {
        var dateInput by remember {
            mutableStateOf(SimpleDateFormat("yyyyMMdd", Locale.TAIWAN).format(Date()))
        }
        AlertDialog(
            onDismissRequest = { showSyncDateDialog = false },
            title = { Text("指定日期同步課表") },
            text = {
                OutlinedTextField(
                    value = dateInput,
                    onValueChange = { dateInput = it.filter { ch -> ch.isDigit() }.take(8) },
                    label = { Text("日期（YYYYMMDD）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = dateInput.length == 8,
                    onClick = {
                        onSyncWithDate(dateInput)
                        showSyncDateDialog = false
                    }
                ) { Text("同步") }
            },
            dismissButton = {
                TextButton(onClick = { showSyncDateDialog = false }) { Text("取消") }
            }
        )
    }
}
