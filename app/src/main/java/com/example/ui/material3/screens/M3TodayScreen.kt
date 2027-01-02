package com.example.ui.material3.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.*
import com.example.ui.material3.components.*
import com.example.ui.material3.theme.LocalM3SemanticColors
import com.example.ui.viewmodel.MainUiState
import com.example.util.TaiwanHolidayProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Brand-new standalone Google Material 3 Today dashboard.
 * Uses pure M3 tonal hero card, metric cards, grouped lesson feed, FilterChips,
 * ExtendedFloatingActionButton, and ModalBottomSheet for To-Do creation/editing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3TodayScreen(
    uiState: MainUiState,
    onOpenTimetable: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenExams: () -> Unit,
    onSyncTimetable: () -> Unit,
    onSetTodoFilter: (TodoFilter) -> Unit,
    onUpsertTodo: (
        existingId: String?,
        title: String,
        note: String,
        category: TodoCategory,
        subject: String,
        dueTimestamp: Long?,
        priority: TodoPriority
    ) -> Unit,
    onToggleTodoCompleted: (String) -> Unit,
    onDeleteTodo: (String) -> Unit
) {
    var showTodoSheet by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    val semantic = LocalM3SemanticColors.current

    val taipeiZone = remember { TimeZone.getTimeZone("Asia/Taipei") }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val nowCal = remember(resumeTick) { Calendar.getInstance(taipeiZone) }
    val greeting = remember(nowCal) {
        val hour = nowCal.get(Calendar.HOUR_OF_DAY)
        when {
            hour < 11 -> "早安"
            hour < 14 -> "午安"
            hour < 18 -> "下午好"
            else -> "晚安"
        }
    }
    val dateHeaderText = remember(nowCal) {
        SimpleDateFormat("M 月 d 日 · EEEE", Locale.TAIWAN).apply { timeZone = taipeiZone }.format(nowCal.time)
    }
    val todayDayOfWeek = remember(nowCal) {
        val d = nowCal.get(Calendar.DAY_OF_WEEK)
        if (d == Calendar.SUNDAY) 7 else d - 1
    }
    val todayKey = remember(resumeTick) { TaiwanHolidayProvider.formatDateKey(System.currentTimeMillis()) }

    val todayLessons = remember(uiState.timetable, todayDayOfWeek) {
        uiState.timetable?.lessons
            ?.filter { it.dayOfWeek == todayDayOfWeek && it.subjectName.isNotBlank() && it.periodNo > 0 && it.periodNo != 9 }
            ?.sortedBy { it.periodNo }
            .orEmpty()
    }
    val todayEvents = remember(uiState.calendarEvents, todayKey) {
        uiState.calendarEvents.filter { TaiwanHolidayProvider.dateOverlapsEvent(todayKey, it) }
    }
    val filteredTodos = remember(uiState.todos, uiState.todoFilter) {
        when (uiState.todoFilter) {
            TodoFilter.ALL -> uiState.todos
            TodoFilter.PENDING -> uiState.todos.filter { !it.isCompleted }
            TodoFilter.HOMEWORK -> uiState.todos.filter { it.category == TodoCategory.HOMEWORK }
            TodoFilter.EXAM -> uiState.todos.filter { it.category == TodoCategory.EXAM }
            TodoFilter.REPORT -> uiState.todos.filter { it.category == TodoCategory.REPORT }
            TodoFilter.COMPLETED -> uiState.todos.filter { it.isCompleted }
        }
    }
    val pendingTodoCount = remember(uiState.todos) { uiState.todos.count { !it.isCompleted } }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Column {
                        Text(
                            text = "$greeting，${uiState.currentStudent?.name?.ifBlank { "同學" } ?: "同學"}",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = dateHeaderText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onSyncTimetable) {
                        if (uiState.isLoadingTimetable) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = "同步今日課表")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingTodo = null
                    showTodoSheet = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("新增待辦") },
                modifier = Modifier.testTag("m3_add_todo_fab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp)
        ) {
            // Hero overview card
            item {
                val holiday = uiState.todayHolidayStatus
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            M3TonalPill(
                                text = when {
                                    holiday.isHoliday -> holiday.holidayName ?: "今日放假"
                                    holiday.isWeekend -> "週末休息日"
                                    else -> "上課日 · ${todayLessons.size} 堂課"
                                },
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f),
                                contentColor = MaterialTheme.colorScheme.primary,
                                icon = if (holiday.isHoliday || holiday.isWeekend) Icons.Default.Weekend else Icons.Default.Schedule
                            )
                            Text(
                                text = uiState.selectedSchool.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            M3HeroMetricTile(
                                label = "今日課程",
                                value = "${todayLessons.size}",
                                unit = "節",
                                onClick = onOpenTimetable,
                                modifier = Modifier.weight(1f)
                            )
                            M3HeroMetricTile(
                                label = "未完成待辦",
                                value = "$pendingTodoCount",
                                unit = "項",
                                onClick = { onSetTodoFilter(TodoFilter.PENDING) },
                                modifier = Modifier.weight(1f)
                            )
                            M3HeroMetricTile(
                                label = "最新段考均分",
                                value = uiState.latestPublishedExam?.average ?: "--",
                                unit = "",
                                onClick = onOpenExams,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        uiState.latestPublishedExam?.let { summary ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenExams)
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.55f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${summary.year}-${summary.semester} · ${summary.examName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "查看成績",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Today's classes section
            item {
                M3SectionHeader(
                    title = "今日課表",
                    action = {
                        TextButton(onClick = onOpenTimetable) {
                            Text("查看完整課表")
                        }
                    }
                )
            }

            if (todayLessons.isEmpty()) {
                item {
                    M3EmptyStateCard(
                        icon = Icons.Default.EventAvailable,
                        title = "今天沒有排定課程",
                        description = if (uiState.timetable == null) "尚未同步課表資料，點擊上方同步按鈕即可取得。" else "享受輕鬆的一天，或前往課表頁檢視其他日期。",
                        actionLabel = if (uiState.timetable == null) "立即同步課表" else "開啟課表",
                        onAction = if (uiState.timetable == null) onSyncTimetable else onOpenTimetable
                    )
                }
            } else {
                itemsIndexed(todayLessons, key = { _, item -> "lesson_${item.key}" }) { idx, lesson ->
                    val timeRange = uiState.timetable?.getPeriodTimeRange(lesson.periodNo)
                        ?: if (lesson.startTime.isNotBlank()) "${lesson.startTime} - ${lesson.endTime}" else ""
                    Surface(
                        shape = m3GroupedItemShape(idx, todayLessons.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenTimetable)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${lesson.periodNo}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lesson.subjectName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val detail = listOf(timeRange, lesson.roomOrTeacher).filter { it.isNotBlank() }.joinToString(" · ")
                                if (detail.isNotBlank()) {
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (lesson.isCustomized) {
                                M3TonalPill(
                                    text = "已自訂",
                                    containerColor = semantic.warningContainer,
                                    contentColor = semantic.onWarningContainer
                                )
                            }
                        }
                    }
                }
            }

            // Today's calendar events
            if (todayEvents.isNotEmpty()) {
                item {
                    M3SectionHeader(
                        title = "今日行程與活動",
                        action = {
                            TextButton(onClick = onOpenCalendar) { Text("行事曆") }
                        }
                    )
                }
                itemsIndexed(todayEvents, key = { _, e -> "evt_${e.uid}" }) { idx, event ->
                    Surface(
                        shape = m3GroupedItemShape(idx, todayEvents.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenCalendar)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(event.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = event.sourceLabel + if (event.location.isNotBlank()) " · ${event.location}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // To-Do section
            item {
                M3SectionHeader(title = "個人待辦清單")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TodoFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = uiState.todoFilter == filter,
                            onClick = { onSetTodoFilter(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            if (filteredTodos.isEmpty()) {
                item {
                    M3EmptyStateCard(
                        icon = Icons.Default.TaskAlt,
                        title = "目前沒有符合條件的待辦",
                        description = "點擊右下角「新增待辦」記錄作業、考試或報告。"
                    )
                }
            } else {
                itemsIndexed(filteredTodos, key = { _, t -> "todo_${t.id}" }) { idx, todo ->
                    Surface(
                        shape = m3GroupedItemShape(idx, filteredTodos.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingTodo = todo
                                showTodoSheet = true
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onToggleTodoCompleted(todo.id) }) {
                                Icon(
                                    imageVector = if (todo.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.Circle,
                                    contentDescription = if (todo.isCompleted) "標記未完成" else "標記完成",
                                    tint = if (todo.isCompleted) semantic.success else MaterialTheme.colorScheme.outline
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = todo.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (todo.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    add(todo.category.label)
                                    if (todo.subject.isNotBlank()) add(todo.subject)
                                    todo.dueTimestamp?.let { ts ->
                                        add(SimpleDateFormat("MM/dd", Locale.TAIWAN).format(Date(ts)))
                                    }
                                }.joinToString(" · ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (todo.priority == TodoPriority.URGENT && !todo.isCompleted) {
                                M3TonalPill(
                                    text = "緊急",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTodoSheet) {
        M3TodoEditorSheet(
            editing = editingTodo,
            onDismiss = { showTodoSheet = false },
            onSave = { title, note, category, subject, priority ->
                onUpsertTodo(editingTodo?.id, title, note, category, subject, editingTodo?.dueTimestamp, priority)
                showTodoSheet = false
            },
            onDelete = editingTodo?.let { target ->
                {
                    onDeleteTodo(target.id)
                    showTodoSheet = false
                }
            }
        )
    }
}

@Composable
private fun M3HeroMetricTile(
    label: String,
    value: String,
    unit: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.78f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                if (unit.isNotBlank()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun M3TodoEditorSheet(
    editing: TodoItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, note: String, category: TodoCategory, subject: String, priority: TodoPriority) -> Unit,
    onDelete: (() -> Unit)?
) {
    var title by remember { mutableStateOf(editing?.title.orEmpty()) }
    var note by remember { mutableStateOf(editing?.note.orEmpty()) }
    var subject by remember { mutableStateOf(editing?.subject.orEmpty()) }
    var category by remember { mutableStateOf(editing?.category ?: TodoCategory.HOMEWORK) }
    var priority by remember { mutableStateOf(editing?.priority ?: TodoPriority.LOW) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editing == null) "新增待辦事項" else "編輯待辦事項",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("標題") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("科目（選填）") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("備註（選填）") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text("分類", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TodoCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
            Text("優先程度", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TodoPriority.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.label) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("刪除")
                    }
                }
                Button(
                    onClick = { if (title.isNotBlank()) onSave(title.trim(), note.trim(), category, subject.trim(), priority) },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (editing == null) "新增" else "儲存")
                }
            }
        }
    }
}
