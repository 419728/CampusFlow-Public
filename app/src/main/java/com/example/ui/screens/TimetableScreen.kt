package com.example.ui.screens

import com.example.ui.components.GlassOutlinedButton
import com.example.ui.components.GlassButton

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.data.model.LessonItem
import com.example.data.model.WeeklyTimetable
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    uiState: MainUiState,
    onSyncFromSchool: () -> Unit,
    onSyncWithDate: (String) -> Unit = { onSyncFromSchool() },
    onEditLesson: (LessonItem) -> Unit,
    onRestoreOriginal: () -> Unit,
    onDismissMessage: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showWeekend by remember { mutableStateOf(false) }
    var showDiagnosticDialog by remember { mutableStateOf(false) }
    var showSyncDatePicker by remember { mutableStateOf(false) }
    var editingLessonSlot by remember { mutableStateOf<Pair<Int, Int>?>(null) } // (dayOfWeek, periodNo)

    val timetable = uiState.timetable
    val todayCal = remember { Calendar.getInstance() }
    val todayDayOfWeek = remember {
        // Java Calendar: Sun=1, Mon=2 ... Sat=7 -> Map to 1:Mon .. 7:Sun
        val calDay = todayCal.get(Calendar.DAY_OF_WEEK)
        if (calDay == Calendar.SUNDAY) 7 else calDay - 1
    }

    val daysToShow = if (showWeekend) listOf(1, 2, 3, 4, 5, 6, 7) else listOf(1, 2, 3, 4, 5)
    val dayNames = mapOf(1 to "週一", 2 to "週二", 3 to "週三", 4 to "週四", 5 to "週五", 6 to "週六", 7 to "週日")

    // Dynamic periods from timetable or default
    val periodNumbers = remember(timetable) {
        timetable?.distinctPeriodNumbers ?: (1..8).toList()
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Column {
                        Text(
                            text = "每週課表",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        val subText = when {
                            timetable == null || timetable.lessons.isEmpty() -> "未同步課表 · 支援離線自訂"
                            timetable.lastSyncTimestamp > 0L -> {
                                val sdf = SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN)
                                val span = if (timetable.startDate.isNotBlank()) " · ${timetable.startDate}~${timetable.endDate}" else ""
                                "快取課表 (上次同步: ${sdf.format(Date(timetable.lastSyncTimestamp))}$span)"
                            }
                            else -> "本學期每週課表"
                        }
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                            Icon(Icons.Default.Sync, contentDescription = "一鍵同步今天課表")
                        }
                    }

                    IconButton(
                        onClick = { showSyncDatePicker = true },
                        enabled = !uiState.isLoadingTimetable,
                        modifier = Modifier.testTag("sync_timetable_custom_date_button")
                    ) {
                        Icon(Icons.Default.DateRange, contentDescription = "指定日期同步課表")
                    }

                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多選項")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("同步今天所屬週次課表") },
                                onClick = {
                                    showMenu = false
                                    onSyncFromSchool()
                                },
                                leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("指定日期同步課表...") },
                                onClick = {
                                    showMenu = false
                                    showSyncDatePicker = true
                                },
                                leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text("一鍵還原校務原始課表") },
                                onClick = {
                                    showMenu = false
                                    onRestoreOriginal()
                                },
                                leadingIcon = { Icon(Icons.Default.Restore, contentDescription = null) }
                            )
                            DropdownMenuItem(
                                text = { Text(if (showWeekend) "隱藏週末 (六/日)" else "顯示週末 (六/日)") },
                                onClick = {
                                    showMenu = false
                                    showWeekend = !showWeekend
                                },
                                leadingIcon = { Icon(Icons.Default.ViewWeek, contentDescription = null) }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("課表 API 除錯檢視") },
                                onClick = {
                                    showMenu = false
                                    showDiagnosticDialog = true
                                },
                                leadingIcon = { Icon(Icons.Default.BugReport, contentDescription = null) }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sync message banner
            AnimatedVisibility(visible = uiState.timetableSyncMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.timetableSyncMessage ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissMessage, modifier = Modifier.size(24.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "關閉提示",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingTimetable) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (timetable == null || timetable.lessons.isEmpty()) {
                // Empty state card
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = "尚未同步每週課表",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = "本功能直接向校務系統抓取最近一星期的行事課表，並儲存為本學期每週固定課表。快取後永不自動覆蓋，支援各節次自由編輯自訂，並可隨時手動重新同步。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            GlassButton(
                                onClick = onSyncFromSchool,
                                enabled = !uiState.isLoadingTimetable,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("empty_sync_timetable_button")
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("立即連線同步校務課表")
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            GlassOutlinedButton(
                                onClick = {
                                    // Initialize an empty weekly timetable to allow manual editing
                                    val emptyTable = WeeklyTimetable(
                                        schoolYear = 113,
                                        semester = 1,
                                        lessons = emptyList(),
                                        lastSyncTimestamp = System.currentTimeMillis()
                                    )
                                    onEditLesson(LessonItem(1, 1, "自訂課堂", "301"))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.EditCalendar, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("建立空白自訂課表")
                            }
                        }
                    }
                }
            } else {
                // Timetable Grid Layout
                val hScrollState = rememberScrollState()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        // Notice banner
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "💡 點選任意節次可自由修改科目與教室資訊",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "共 ${timetable.lessons.size} 節",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Table Header & Rows
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(hScrollState)
                        ) {
                            // Header Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Period column header
                                Box(
                                    modifier = Modifier
                                        .width(52.dp)
                                        .height(40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "節次",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Days header
                                daysToShow.forEach { day ->
                                    val isToday = day == todayDayOfWeek
                                    Box(
                                        modifier = Modifier
                                            .width(66.dp)
                                            .height(40.dp)
                                            .padding(horizontal = 2.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isToday) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dayNames[day] ?: "週$day",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold
                                                ),
                                                color = if (isToday) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (isToday) {
                                                Text(
                                                    text = "今天",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Period Rows (dynamic, including 1..8 and 9 if present)
                            periodNumbers.forEach { pNo ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isLunch = pNo == 9
                                    val periodTitle = if (isLunch) "午休" else "第${pNo}節"
                                    val timeRangeStr = timetable.getPeriodTimeRange(pNo)
                                    val timeStart = timeRangeStr.split("~").firstOrNull()?.trim() ?: ""

                                    // Period label column
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isLunch) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f)
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier
                                            .width(52.dp)
                                            .height(68.dp)
                                            .padding(end = 4.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = periodTitle,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (timeStart.isNotBlank()) {
                                                Text(
                                                    text = timeStart,
                                                    fontSize = 9.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    // Lesson cells for each day
                                    daysToShow.forEach { day ->
                                        val isToday = day == todayDayOfWeek
                                        val lesson = timetable.getLesson(day, pNo)

                                        LessonCell(
                                            lesson = lesson,
                                            isToday = isToday,
                                            onClick = {
                                                editingLessonSlot = Pair(day, pNo)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    // Edit Lesson Dialog
    editingLessonSlot?.let { (day, period) ->
        val currentLesson = timetable?.getLesson(day, period)
        EditLessonDialog(
            dayOfWeek = day,
            periodNo = period,
            initialLesson = currentLesson,
            onDismiss = { editingLessonSlot = null },
            onSave = { updated ->
                onEditLesson(updated)
                editingLessonSlot = null
            }
        )
    }

    // API Diagnostic Dialog
    if (showDiagnosticDialog) {
        TimetableDiagnosticDialog(
            timetable = timetable,
            onDismiss = { showDiagnosticDialog = false },
            onForceSyncCurrentDate = {
                showDiagnosticDialog = false
                onSyncFromSchool()
            }
        )
    }

    // Custom Date Sync DatePickerDialog
    if (showSyncDatePicker) {
        val initialUtcMillis = remember {
            val taipeiCal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Taipei"))
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(
                    taipeiCal.get(Calendar.YEAR),
                    taipeiCal.get(Calendar.MONTH),
                    taipeiCal.get(Calendar.DAY_OF_MONTH)
                )
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showSyncDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis ?: initialUtcMillis
                        val fmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        val queryDate = fmt.format(Date(selectedMillis))
                        showSyncDatePicker = false
                        onSyncWithDate(queryDate)
                    },
                    modifier = Modifier.testTag("confirm_sync_date_button")
                ) {
                    Text("同步此日期週課表")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSyncDatePicker = false },
                    modifier = Modifier.testTag("cancel_sync_date_button")
                ) {
                    Text("取消")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "選擇同步課表日期",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun LessonCell(
    lesson: LessonItem?,
    isToday: Boolean,
    onClick: () -> Unit
) {
    val hasLesson = lesson != null && lesson.subjectName.isNotBlank()
    val isDark = androidx.compose.foundation.isSystemInDarkTheme()
    val (accentColor, bgTone) = if (hasLesson) {
        getSubjectColorPalette(lesson.subjectName, isDark)
    } else {
        Pair(
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            if (isDark) Color(0xFF1E293B).copy(alpha = 0.5f) else Color(0xFFF1F5F9).copy(alpha = 0.7f)
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgTone,
        border = if (isToday) {
            androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            androidx.compose.foundation.BorderStroke(0.8.dp, accentColor.copy(alpha = 0.35f))
        },
        modifier = Modifier
            .width(66.dp)
            .height(72.dp)
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        if (hasLesson) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Saturated accent bar on the left edge for visual identity
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
                        .background(accentColor)
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = lesson.subjectName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            lineHeight = 13.sp
                        ),
                        color = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )

                    if (lesson.roomOrTeacher.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = accentColor.copy(alpha = if (isDark) 0.25f else 0.15f),
                            modifier = Modifier.padding(top = 1.dp)
                        ) {
                            Text(
                                text = lesson.roomOrTeacher,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                            )
                        }
                    }

                    if (lesson.isCustomized) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(TcfshGoldAccent)
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "--",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun EditLessonDialog(
    dayOfWeek: Int,
    periodNo: Int,
    initialLesson: LessonItem?,
    onDismiss: () -> Unit,
    onSave: (LessonItem) -> Unit
) {
    val dayNames = mapOf(1 to "週一", 2 to "週二", 3 to "週三", 4 to "週四", 5 to "週五", 6 to "週六", 7 to "週日")
    val dayTitle = dayNames[dayOfWeek] ?: "週$dayOfWeek"

    var subjectName by remember { mutableStateOf(initialLesson?.subjectName ?: "") }
    var roomOrTeacher by remember { mutableStateOf(initialLesson?.roomOrTeacher ?: "") }

    val quickSubjects = listOf("國文", "英文", "數學", "物理", "化學", "生物", "歷史", "地理", "公民", "體育", "自習", "空堂")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "編輯課堂【$dayTitle 第${periodNo}節】",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = subjectName,
                    onValueChange = { subjectName = it },
                    label = { Text("科目名稱") },
                    placeholder = { Text("例：國語文、數學A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = roomOrTeacher,
                    onValueChange = { roomOrTeacher = it },
                    label = { Text("教室或任課教師 (選填)") },
                    placeholder = { Text("例：301教室、林老師") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "常用科目快速填入：",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Quick buttons flow
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSubjects.forEach { quickSubj ->
                        SuggestionChip(
                            onClick = {
                                subjectName = if (quickSubj == "空堂") "" else quickSubj
                            },
                            label = { Text(quickSubj, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            GlassButton(
                onClick = {
                    onSave(
                        LessonItem(
                            periodNo = periodNo,
                            dayOfWeek = dayOfWeek,
                            subjectName = subjectName.trim(),
                            roomOrTeacher = roomOrTeacher.trim(),
                            isCustomized = true
                        )
                    )
                }
            ) {
                Text("儲存自訂課堂")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

/**
 * Returns a saturated accent color and complementary background tone for timetable subject cells
 */
private fun getSubjectColorPalette(subject: String, isDark: Boolean): Pair<Color, Color> {
    val clean = subject.trim()
    val accent = when {
        clean.contains("國文") || clean.contains("國語") -> Color(0xFF0284C7) // Sky Blue
        clean.contains("英文") || clean.contains("英語") -> Color(0xFF7C3AED) // Violet
        clean.contains("數") -> Color(0xFFD97706) // Amber / Gold
        clean.contains("物") || clean.contains("化") || clean.contains("生") || clean.contains("地科") || clean.contains("自然") -> Color(0xFF059669) // Emerald
        clean.contains("歷") || clean.contains("地") || clean.contains("公") || clean.contains("社會") -> Color(0xFFEA580C) // Orange
        clean.contains("體") || clean.contains("健") -> Color(0xFFDB2777) // Pink
        clean.contains("藝") || clean.contains("音") || clean.contains("美") -> Color(0xFF9333EA) // Purple
        clean.contains("自習") || clean.contains("輔導") -> Color(0xFF475569) // Slate
        else -> Color(0xFF2563EB) // Royal Blue
    }

    val bgTone = if (isDark) {
        when {
            clean.contains("國文") || clean.contains("國語") -> Color(0xFF0C243B)
            clean.contains("英文") || clean.contains("英語") -> Color(0xFF1E1738)
            clean.contains("數") -> Color(0xFF2E200C)
            clean.contains("物") || clean.contains("化") || clean.contains("生") || clean.contains("地科") || clean.contains("自然") -> Color(0xFF0B2E21)
            clean.contains("歷") || clean.contains("地") || clean.contains("公") || clean.contains("社會") -> Color(0xFF331A0C)
            clean.contains("體") || clean.contains("健") -> Color(0xFF311022)
            clean.contains("藝") || clean.contains("音") || clean.contains("美") -> Color(0xFF241038)
            clean.contains("自習") || clean.contains("輔導") -> Color(0xFF1E293B)
            else -> Color(0xFF132238)
        }
    } else {
        when {
            clean.contains("國文") || clean.contains("國語") -> Color(0xFFF0F9FF)
            clean.contains("英文") || clean.contains("英語") -> Color(0xFFF5F3FF)
            clean.contains("數") -> Color(0xFFFFFBEB)
            clean.contains("物") || clean.contains("化") || clean.contains("生") || clean.contains("地科") || clean.contains("自然") -> Color(0xFFECFDF5)
            clean.contains("歷") || clean.contains("地") || clean.contains("公") || clean.contains("社會") -> Color(0xFFFFF7ED)
            clean.contains("體") || clean.contains("健") -> Color(0xFFFDF2F8)
            clean.contains("藝") || clean.contains("音") || clean.contains("美") -> Color(0xFFFAF5FF)
            clean.contains("自習") || clean.contains("輔導") -> Color(0xFFF8FAFC)
            else -> Color(0xFFEFF6FF)
        }
    }

    return Pair(accent, bgTone)
}

@Composable
fun TimetableDiagnosticDialog(
    timetable: WeeklyTimetable?,
    onDismiss: () -> Unit,
    onForceSyncCurrentDate: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("課表 API 規格與除錯資訊", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("• API 路徑：myLessons.action (POST)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("• 傳入參數：{ d: YYYYMMDD } (依所選日期或當日查詢)", fontSize = 12.sp)
                        Text("• 課程對應：o1~o5 (週一至週五科目) · t1~t5 (教師) · c1~c5 (代碼)", fontSize = 12.sp)
                    }
                }

                HorizontalDivider()

                Text("最新快取狀態：", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (timetable != null) {
                    Text("• 學年/學期標記：${timetable.yearLabel} / ${timetable.monthLabel} (${timetable.schoolYear}學年 第${timetable.semester}學期)", fontSize = 12.sp)
                    Text("• 日期陣列 (ds)：${timetable.rawDates.joinToString(", ").ifBlank { "無" }}", fontSize = 12.sp)
                    Text("• 日期範圍：${timetable.startDate} ~ ${timetable.endDate}", fontSize = 12.sp)
                    Text("• 切換參數：pw=${timetable.prevWeekDay}, nw=${timetable.nextWeekDay}", fontSize = 12.sp)
                    Text("• 解析成功總節數：${timetable.lessons.size} 節", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    Text("• 包含節次：${timetable.distinctPeriodNumbers.joinToString(", ")}", fontSize = 12.sp)

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("伺服器原始回傳內容 (節錄)：", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = timetable.rawJsonSnippet.ifBlank { "無伺服器原始回傳片段（可能為手動建立或舊快取）" },
                            fontSize = 10.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                } else {
                    Text("目前尚無快取課表資料，請先連線同步。", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            GlassButton(onClick = onForceSyncCurrentDate) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("重新以今日日期同步")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("關閉")
            }
        }
    )
}
