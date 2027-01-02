package com.example.ui.screens

import com.example.ui.components.GlassTonalButton
import com.example.ui.components.GlassButton

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainUiState
import com.example.util.ScoreFormatUtils
import com.example.util.TaiwanHolidayProvider
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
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

    val taipeiZone = remember { TimeZone.getTimeZone("Asia/Taipei") }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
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
        SimpleDateFormat("M 月 d 日 · EEEE", Locale.TAIWAN).apply {
            timeZone = taipeiZone
        }.format(nowCal.time)
    }
    val todayDayOfWeek = remember(nowCal) {
        val d = nowCal.get(Calendar.DAY_OF_WEEK)
        if (d == Calendar.SUNDAY) 7 else d - 1
    }

    val todayLessons = remember(uiState.timetable, todayDayOfWeek) {
        uiState.timetable?.lessons
            ?.filter {
                it.dayOfWeek == todayDayOfWeek &&
                    it.subjectName.isNotBlank() &&
                    it.periodNo > 0 &&
                    it.periodNo != 9
            }
            ?.sortedBy { it.periodNo }
            .orEmpty()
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

    val pendingCount = remember(uiState.todos) { uiState.todos.count { !it.isCompleted } }

    val upcomingEvents = remember(uiState.calendarEvents, resumeTick) {
        val now = System.currentTimeMillis()
        val twoWeeksLater = now + 14 * 86_400_000L
        uiState.calendarEvents.filter { it.endMillis >= now - 86_400_000L && it.startMillis <= twoWeeksLater }.take(4)
    }

    val availableSubjects = remember(uiState.timetable, uiState.examData, uiState.semesterSubjectScores) {
        buildSet {
            uiState.timetable?.lessons?.mapNotNull { it.subjectName.trim().takeIf { s -> s.isNotBlank() } }?.let { addAll(it) }
            uiState.examData?.subjects?.mapNotNull { it.subject.trim().takeIf { s -> s.isNotBlank() } }?.let { addAll(it) }
            uiState.semesterSubjectScores.mapNotNull { it.subject.trim().takeIf { s -> s.isNotBlank() } }.let { addAll(it) }
        }.toList().take(12)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp)
        ) {
            // 1. Unigent-style Campus Hero Bento Card
            item(key = "hero_header") {
                val studentName = uiState.currentStudent?.name?.ifBlank { "同學" } ?: "同學"
                val schoolShort = uiState.selectedSchool.shortName
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(TcfshNavyPrimary, TcfshNavyContainer, CampusIndigo)
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "$schoolShort · 學伴 CampusFlow",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Text(
                                    text = dateHeaderText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            Column {
                                Text(
                                    text = "$greeting，$studentName",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val statusLine = if (uiState.todayHolidayStatus.isHoliday) {
                                    "今日為休假日（${uiState.todayHolidayStatus.holidayName ?: uiState.todayHolidayStatus.reason}）"
                                } else {
                                    "今日共 ${todayLessons.size} 堂課 · 尚有 $pendingCount 項待辦事項"
                                }
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            // Quick KPI Bento Pills
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HeroStatPill(
                                    label = "今日課程",
                                    value = if (uiState.todayHolidayStatus.isHoliday) "休假" else "${todayLessons.size} 節",
                                    icon = Icons.Outlined.Schedule,
                                    accentColor = TcfshGoldLight,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable(onClick = onOpenTimetable)
                                )
                                HeroStatPill(
                                    label = "待辦事項",
                                    value = "$pendingCount 項",
                                    icon = Icons.Outlined.CheckCircle,
                                    accentColor = Color(0xFF5EEAD4),
                                    modifier = Modifier.weight(1f)
                                )
                                val latestAvgRaw = uiState.latestPublishedExam?.average
                                    ?: uiState.examData?.stats?.average
                                val formattedAvg = ScoreFormatUtils.formatScoreDecimal(latestAvgRaw, maxDigits = 2)
                                HeroStatPill(
                                    label = "近期平均",
                                    value = if (formattedAvg != "--") "${formattedAvg}分" else "--",
                                    icon = Icons.Outlined.TrendingUp,
                                    accentColor = Color(0xFF93C5FD),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("today_recent_average_pill")
                                        .clickable(onClick = onOpenExams)
                                )
                            }
                        }
                    }
                }
            }

            // 2. National / School Holiday Banner (when applicable)
            if (uiState.todayHolidayStatus.isHoliday) {
                item(key = "holiday_banner") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = TcfshGoldContainer,
                        border = BorderStroke(1.dp, TcfshGoldAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(TcfshGoldAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WbSunny,
                                    contentDescription = "放假日",
                                    tint = TcfshGoldAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiState.todayHolidayStatus.holidayName ?: "假日模式",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF78350F)
                                )
                                Text(
                                    text = "${uiState.todayHolidayStatus.reason} · 晨間今日課程通知將自動休眠不打擾",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Today's Classes Horizontal Carousel
            item(key = "today_classes_header") {
                SectionHeaderRow(
                    title = "今日課表速覽",
                    actionText = "完整課表",
                    onActionClick = onOpenTimetable
                )
            }

            item(key = "today_classes_row") {
                if (uiState.timetable == null || uiState.timetable.lessons.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "尚未載入每週課表",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "同步校務課表後，每天早晨會為您整理今日上課節次",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            GlassTonalButton(
                                onClick = onSyncTimetable,
                                enabled = !uiState.isLoadingTimetable
                            ) {
                                Text(if (uiState.isLoadingTimetable) "同步中" else "立即同步")
                            }
                        }
                    }
                } else if (todayLessons.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EventAvailable,
                                contentDescription = null,
                                tint = ScorePassGreen
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "今日無排課節次，善用空檔複習或規劃待辦事項吧！",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(todayLessons, key = { it.key }) { lesson ->
                            val timeStr = lesson.startTime.ifBlank {
                                uiState.timetable.getPeriodTimeRange(lesson.periodNo).split("~").firstOrNull()?.trim().orEmpty()
                            }
                            TodayLessonCard(lesson = lesson, startTime = timeStr, onClick = onOpenTimetable)
                        }
                    }
                }
            }

            // 4. To-Do List Section
            item(key = "todo_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "待辦清單",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "作業、考試、報告一目瞭然",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GlassTonalButton(
                        onClick = {
                            editingTodo = null
                            showTodoSheet = true
                        },
                        modifier = Modifier.testTag("add_todo_inline_button"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("新增事項", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item(key = "todo_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(TodoFilter.entries, key = { it.name }) { filter ->
                        val isSelected = uiState.todoFilter == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSetTodoFilter(filter) },
                            label = {
                                Text(
                                    text = filter.label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("todo_filter_${filter.name}")
                        )
                    }
                }
            }

            if (filteredTodos.isEmpty()) {
                item(key = "todo_empty") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Checklist,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (uiState.todos.isEmpty()) "目前還沒有待辦事項" else "此分類目前沒有事項",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "點擊「新增事項」記錄即將到來的考試、作業與報告",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredTodos, key = { it.id }) { item ->
                    TodoBentoCard(
                        item = item,
                        nowMillis = nowCal.timeInMillis,
                        onToggleComplete = { onToggleTodoCompleted(item.id) },
                        onEdit = {
                            editingTodo = item
                            showTodoSheet = true
                        },
                        onDelete = { onDeleteTodo(item.id) }
                    )
                }
            }

            // 5. Upcoming School Calendar Preview
            item(key = "calendar_preview_header") {
                SectionHeaderRow(
                    title = "近期學校行事曆",
                    actionText = if (uiState.icalUrl.isBlank()) "設定 iCal 訂閱" else "開啟月曆",
                    onActionClick = onOpenCalendar
                )
            }

            item(key = "calendar_preview_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenCalendar),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (upcomingEvents.isEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.EventNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (uiState.icalUrl.isBlank()) "尚未訂閱學校 iCal 行事曆" else "未來兩週內無學校活動",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = if (uiState.icalUrl.isBlank()) "貼上學校行事曆 .ics 網址，自動同步開學日、期中考與放假" else "點此切換至學校行事曆檢視完整月曆",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline
                                )
                            }
                        } else {
                            val fmt = SimpleDateFormat("MM/dd (E)", Locale.TAIWAN).apply {
                                timeZone = taipeiZone
                            }
                            upcomingEvents.forEachIndexed { idx, ev ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (ev.isHoliday) TcfshGoldContainer else MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = fmt.format(Date(ev.startMillis)),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (ev.isHoliday) TcfshGoldAccent else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ev.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (ev.location.isNotBlank()) {
                                            Text(
                                                text = ev.location,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

        FloatingActionButton(
            onClick = {
                editingTodo = null
                showTodoSheet = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_todo_fab")
        ) {
            Icon(Icons.Default.AddTask, contentDescription = "新增待辦")
        }
    }

    if (showTodoSheet) {
        TodoEditorBottomSheet(
            initialItem = editingTodo,
            suggestedSubjects = availableSubjects,
            onDismiss = { showTodoSheet = false },
            onSave = { title, note, category, subject, dueTs, priority ->
                onUpsertTodo(editingTodo?.id, title, note, category, subject, dueTs, priority)
                showTodoSheet = false
            }
        )
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.12f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionText: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        TextButton(onClick = onActionClick) {
            Text(actionText, fontWeight = FontWeight.SemiBold)
            Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun TodayLessonCard(
    lesson: LessonItem,
    startTime: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier
            .width(136.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "第${lesson.periodNo}節",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (startTime.isNotBlank()) {
                    Text(
                        text = startTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = lesson.subjectName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = lesson.roomOrTeacher.ifBlank { "依學校教室安排" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodoBentoCard(
    item: TodoItem,
    nowMillis: Long,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val categoryColor = when (item.category) {
        TodoCategory.HOMEWORK -> TcfshBlueAccent
        TodoCategory.EXAM -> ScoreFailRed
        TodoCategory.REPORT -> CampusPurple
        TodoCategory.OTHER -> CampusTeal
    }
    val priorityColor = when (item.priority) {
        TodoPriority.URGENT -> ScoreFailRed
        TodoPriority.HIGH -> TcfshGoldAccent
        TodoPriority.LOW -> MaterialTheme.colorScheme.outline
    }
    val dueText = remember(item.dueTimestamp) {
        item.dueTimestamp?.let { ts ->
            SimpleDateFormat("MM/dd HH:mm", Locale.TAIWAN).apply {
                timeZone = TimeZone.getTimeZone("Asia/Taipei")
            }.format(Date(ts))
        }
    }
    val isOverdue = item.dueTimestamp != null && !item.isCompleted && item.dueTimestamp < nowMillis

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .testTag("todo_card_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (item.isCompleted) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverdue) ScoreFailRed.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isCompleted,
                onCheckedChange = { onToggleComplete() },
                modifier = Modifier.testTag("todo_checkbox_${item.id}")
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = categoryColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = item.category.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = categoryColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (item.subject.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = item.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (item.priority != TodoPriority.LOW && !item.isCompleted) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = priorityColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = item.priority.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = priorityColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (item.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )

                if (item.note.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (dueText != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AccessTime,
                            contentDescription = null,
                            tint = if (isOverdue) ScoreFailRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isOverdue) "已逾期 · $dueText" else "截止 $dueText",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverdue) ScoreFailRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("todo_delete_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "刪除待辦",
                    tint = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TodoEditorBottomSheet(
    initialItem: TodoItem?,
    suggestedSubjects: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        note: String,
        category: TodoCategory,
        subject: String,
        dueTimestamp: Long?,
        priority: TodoPriority
    ) -> Unit
) {
    var title by remember { mutableStateOf(initialItem?.title ?: "") }
    var note by remember { mutableStateOf(initialItem?.note ?: "") }
    var category by remember { mutableStateOf(initialItem?.category ?: TodoCategory.HOMEWORK) }
    var subject by remember { mutableStateOf(initialItem?.subject ?: "") }
    var priority by remember { mutableStateOf(initialItem?.priority ?: TodoPriority.LOW) }
    var dueTimestamp by remember { mutableStateOf(initialItem?.dueTimestamp) }
    var showDatePicker by remember { mutableStateOf(false) }

    val taipeiZone = remember { TimeZone.getTimeZone("Asia/Taipei") }
    val dueDisplay = remember(dueTimestamp) {
        dueTimestamp?.let { ts ->
            SimpleDateFormat("yyyy/MM/dd (E) HH:mm", Locale.TAIWAN).apply {
                timeZone = taipeiZone
            }.format(Date(ts))
        } ?: "未設定截止時間"
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initialItem == null) "新增待辦事項" else "編輯待辦事項",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("事項標題 *") },
                placeholder = { Text("例：數學習作 Ch.3、物理段考複習") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("todo_title_input")
            )

            Text(
                text = "分類",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TodoCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = "優先順序",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TodoPriority.entries.forEach { prio ->
                    FilterChip(
                        selected = priority == prio,
                        onClick = { priority = prio },
                        label = { Text(prio.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = subject,
                onValueChange = { subject = it },
                label = { Text("關聯科目 (選填)") },
                placeholder = { Text("例：數學、國語文") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (suggestedSubjects.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestedSubjects.forEach { subj ->
                        SuggestionChip(
                            onClick = { subject = subj },
                            label = { Text(subj, fontSize = 11.sp) }
                        )
                    }
                }
            }

            Text(
                text = "截止日期：$dueDisplay",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SuggestionChip(
                    onClick = { dueTimestamp = buildEndOfDayOffset(0, taipeiZone) },
                    label = { Text("今天 23:59") }
                )
                SuggestionChip(
                    onClick = { dueTimestamp = buildEndOfDayOffset(1, taipeiZone) },
                    label = { Text("明天 23:59") }
                )
                SuggestionChip(
                    onClick = { dueTimestamp = buildEndOfDayOffset(3, taipeiZone) },
                    label = { Text("3 天後") }
                )
                SuggestionChip(
                    onClick = { showDatePicker = true },
                    label = { Text("選擇日期...") }
                )
                if (dueTimestamp != null) {
                    SuggestionChip(
                        onClick = { dueTimestamp = null },
                        label = { Text("清除期限") }
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("備註細節 (選填)") },
                placeholder = { Text("頁數、範圍、分組名單等...") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))
            GlassButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, note, category, subject, dueTimestamp, priority)
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_todo_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("儲存待辦事項", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueTimestamp ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { utcMillis ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = utcMillis
                            }
                            val localCal = Calendar.getInstance(taipeiZone).apply {
                                clear()
                                set(
                                    utcCal.get(Calendar.YEAR),
                                    utcCal.get(Calendar.MONTH),
                                    utcCal.get(Calendar.DAY_OF_MONTH),
                                    23,
                                    59,
                                    0
                                )
                            }
                            dueTimestamp = localCal.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) { Text("確定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun buildEndOfDayOffset(daysOffset: Int, timeZone: TimeZone): Long {
    return Calendar.getInstance(timeZone).apply {
        add(Calendar.DAY_OF_YEAR, daysOffset)
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
