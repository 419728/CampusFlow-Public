package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainUiState
import com.example.ui.components.SubjectDetailBottomSheet
import com.example.util.ScoreFormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamScoresScreen(
    uiState: MainUiState,
    onSelectSemester: (SemesterInfo) -> Unit,
    onSelectExam: (ExamItem) -> Unit,
    onRefresh: () -> Unit,
    onAnalyzeSchoolDistribution: (deptCodeOverride: String?) -> Unit = {},
    onDismissSchoolDistMessage: () -> Unit = {},
    onAnalyzeSubjectRank: () -> Unit = {},
    onDismissSubjectRankMessage: () -> Unit = {},
    onToggleLiveScoreWeighted: (Boolean) -> Unit = {}
) {
    var selectedSubjectForDetail by remember { mutableStateOf<SubjectScore?>(null) }
    val distState = uiState.schoolDistribution
    val rankState = uiState.subjectRank
    val currentSnapshot = distState.currentExamSnapshot
    val currentRankSnapshot = rankState.currentExamSnapshot

    val snackbarHostState = remember { SnackbarHostState() }

    val activeDistMessage = distState.errorMessage ?: distState.statusMessage
    LaunchedEffect(activeDistMessage) {
        if (!activeDistMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = activeDistMessage,
                duration = SnackbarDuration.Short
            )
            onDismissSchoolDistMessage()
        }
    }

    val activeRankMessage = rankState.errorMessage ?: rankState.statusMessage
    LaunchedEffect(activeRankMessage) {
        if (!activeRankMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(
                message = activeRankMessage,
                duration = SnackbarDuration.Short
            )
            onDismissSubjectRankMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Column {
                        Text(
                            text = "段考評量成績",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        uiState.currentStudent?.let { std ->
                            val info = if (std.classNumber.isNotBlank()) {
                                "學號 ${std.studentId} (${std.classNumber}班 ${std.seatNumber}號)"
                            } else {
                                "學號 ${std.studentId}"
                            }
                            Text(
                                text = info,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_exam_scores_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "重新整理")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // Semester Selector Chips
            item {
                Column {
                    Text(
                        text = "學年度與學期",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.semesters.isEmpty() && uiState.isLoadingExams) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else if (uiState.semesters.isEmpty()) {
                        Text(
                            text = "尚無學期資料",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(uiState.semesters, key = { it.stdSemeId }) { seme ->
                                val isSelected = seme.stdSemeId == uiState.selectedSemester?.stdSemeId
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectSemester(seme) },
                                    label = { Text(seme.displayName) },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Exam Selector Chips (1st Midterm, 2nd Midterm, Final)
            item {
                Column {
                    Text(
                        text = "考試項目",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (uiState.exams.isEmpty() && uiState.isLoadingExams) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else if (uiState.exams.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Text(
                                text = "本學期目前無已開放之段考資料",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(uiState.exams, key = { it.itemId }) { exam ->
                                val isSelected = exam.itemId == uiState.selectedExam?.itemId
                                InputChip(
                                    selected = isSelected,
                                    onClick = { onSelectExam(exam) },
                                    label = { Text(exam.examName, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Assignment,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = TcfshNavyPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Loading indicator for exam details
            if (uiState.isLoadingExams) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 3.dp)
                    }
                }
            }

            // Overall Stats Card (Total, Average, Class Rank, Group Rank, School Rank)
            item {
                val stats = uiState.examData?.stats
                val currentSubjects = uiState.examData?.subjects ?: emptyList()
                val liveEstimate = remember(stats, currentSubjects, uiState.liveScoreUseWeighted) {
                    com.example.util.LiveExamScoreCalculator.calculateIfUnsettled(
                        stats = stats,
                        subjects = currentSubjects,
                        useWeighted = uiState.liveScoreUseWeighted
                    )
                }
                val isOfficialFinalized = stats?.isAvailable == true &&
                    com.example.util.LiveExamScoreCalculator.isOfficialScoreFinalized(stats)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = TcfshNavyPrimary
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.selectedExam?.examName ?: "評量成績總覽",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TcfshGoldAccent,
                                modifier = Modifier.testTag(
                                    if (liveEstimate != null) "live_score_estimate_badge" else "exam_stats_status_badge"
                                )
                            ) {
                                val badgeText = when {
                                    isOfficialFinalized -> "已公佈統計"
                                    liveEstimate != null -> "即時估算 (${liveEstimate.publishedSubjectCount}/${liveEstimate.totalSubjectCount}科)"
                                    else -> "未公佈排名"
                                }
                                Text(
                                    text = badgeText,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Average & Total Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = liveEstimate?.modeTitleAverage ?: "平均成績",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = liveEstimate?.formattedAverage
                                        ?: ScoreFormatUtils.formatScoreDecimal(stats?.average, maxDigits = 2),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = TcfshGoldLight,
                                    modifier = Modifier.testTag("exam_summary_average_value")
                                )
                            }
                            Divider(
                                modifier = Modifier
                                    .height(44.dp)
                                    .width(1.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = liveEstimate?.modeTitleTotal ?: "總分",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                                Text(
                                    text = liveEstimate?.formattedTotalScore
                                        ?: (stats?.scoreSum?.ifBlank { "--" } ?: "--"),
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color.White,
                                    modifier = Modifier.testTag("exam_summary_total_value")
                                )
                            }
                        }

                        if (liveEstimate != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = liveEstimate.statusCaption,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Divider(color = Color.White.copy(alpha = 0.15f))
                        Spacer(modifier = Modifier.height(16.dp))

                        // Rankings Row: Class, Group, School
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            RankItem(
                                title = "班級排名",
                                rank = stats?.classRank ?: "",
                                total = stats?.classCount ?: ""
                            )
                            RankItem(
                                title = "類組排名",
                                rank = stats?.groupRank ?: "",
                                total = stats?.groupCount ?: ""
                            )
                            RankItem(
                                title = "年級校排",
                                rank = stats?.allRank ?: "",
                                total = stats?.allCount ?: ""
                            )
                        }
                    }
                }
            }

            // Subject Scores Section Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "各科評量成績",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val count = uiState.examData?.subjects?.size ?: 0
                    Text(
                        text = "共 $count 門科目",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Subject Cards List
            val subjects = uiState.examData?.subjects ?: emptyList()
            if (subjects.isEmpty() && !uiState.isLoadingExams) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "此評量項目暫無科目成績明細",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val scopeLabel = currentSnapshot?.displayScopeShortLabel ?: "全校"
                items(subjects, key = { "${it.subject}_${it.examName}" }) { subject ->
                    val matchedSchoolDist = remember(currentSnapshot, subject.subject) {
                        currentSnapshot?.findSubject(subject.subject)
                    }
                    SubjectScoreCard(
                        subject = subject,
                        schoolSubjectDist = matchedSchoolDist,
                        schoolScopeLabel = scopeLabel,
                        onClick = { selectedSubjectForDetail = subject }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }

        selectedSubjectForDetail?.let { subj ->
            val currentExamName = uiState.examData?.exam?.examName ?: uiState.selectedExam?.examName ?: ""
            val isDailyGrade = currentExamName.contains("平時")
            val trendPool = if (isDailyGrade) uiState.dailyExamTrendData else uiState.regularExamTrendData
            val matchedTrend = trendPool.find { it.subjectName == subj.subject.trim() }
            val matchedSchoolDist = remember(currentSnapshot, subj.subject) {
                currentSnapshot?.findSubject(subj.subject)
            }
            val matchedSubjectRank = remember(currentRankSnapshot, subj.subject) {
                currentRankSnapshot?.findSubject(subj.subject)
            }

            SubjectDetailBottomSheet(
                subjectName = subj.subject,
                score = subj.score,
                credits = subj.credits,
                detailStat = subj.detailStat,
                examTrend = matchedTrend,
                isFromSemesterScreen = false,
                isDailyGradeExam = isDailyGrade,
                isSchoolDistributionEnabled = true,
                schoolDistribution = matchedSchoolDist,
                schoolScopeLabel = currentSnapshot?.displayScopeShortLabel ?: "全校",
                schoolDeptLabel = currentSnapshot?.deptLabel ?: distState.defaultDeptLabel,
                isAnalyzingSchoolDistribution = distState.isAnalyzing,
                onAnalyzeSchoolDistribution = null,
                isSubjectRankEnabled = true,
                subjectRankEntry = matchedSubjectRank,
                subjectRankLabel = currentRankSnapshot?.statLabel
                    ?: SubjectRankDefaults.resolveStatRankLabel(rankState.requestOptions.stat),
                isAnalyzingSubjectRank = rankState.isAnalyzing,
                onAnalyzeSubjectRank = null,
                onDismiss = { selectedSubjectForDetail = null }
            )
        }
    }
}

@Composable
fun RankItem(
    title: String,
    rank: String,
    total: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.75f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (rank.isNotBlank()) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = rank,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                if (total.isNotBlank()) {
                    Text(
                        text = " / $total",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        } else {
            Text(
                text = "--",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
fun SubjectScoreCard(
    subject: SubjectScore,
    schoolSubjectDist: SchoolSubjectDistribution? = null,
    schoolScopeLabel: String = "全校",
    onClick: () -> Unit = {}
) {
    val numericScore = subject.numericScore ?: 0.0
    val isPassing = subject.isPassing
    val delta = subject.deltaFromAverage

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("exam_subject_card_${subject.subject}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (!subject.isScorePublished) MaterialTheme.colorScheme.outlineVariant
                                else if (isPassing) ScorePassGreen else ScoreFailRed
                            )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = subject.subject,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (subject.credits.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "${subject.credits}學分",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Main Score Badge
                if (subject.isScorePublished) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isPassing) ScorePassContainer else ScoreFailContainer
                    ) {
                        Text(
                            text = subject.score.trim(),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (isPassing) ScorePassGreen else ScoreFailRed,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "未公佈",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Class Average and Delta Comparison Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "班級平均: ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (subject.classAverage.isNotBlank() && subject.classAverage.trim() != "null") ScoreFormatUtils.formatScoreDecimal(subject.classAverage, maxDigits = 2) else if (subject.isScorePublished) "--" else "結算中",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (schoolSubjectDist != null) {
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${schoolScopeLabel}均: ",
                            style = MaterialTheme.typography.bodySmall,
                            color = TcfshBlueAccent
                        )
                        Text(
                            text = schoolSubjectDist.formattedAverage,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = TcfshBlueAccent
                        )
                    }
                }

                if (subject.isScorePublished && delta != null) {
                    val isPositive = delta >= 0
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isPositive) ScorePassGreen.copy(alpha = 0.12f) else ScoreFailRed.copy(alpha = 0.12f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (isPositive) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                                contentDescription = null,
                                tint = if (isPositive) ScorePassGreen else ScoreFailRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${if (isPositive) "+" else ""}${String.format("%.1f", delta)} 班均",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isPositive) ScorePassGreen else ScoreFailRed
                            )
                        }
                    }
                } else if (!subject.isScorePublished) {
                    Text(
                        text = "成績結算中",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            if (subject.isScorePublished) {
                Spacer(modifier = Modifier.height(8.dp))
                // Score relative bar
                val progress = (numericScore / 100.0).coerceIn(0.0, 1.0).toFloat()
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (isPassing) ScorePassGreen else ScoreFailRed,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "點擊查看組距分佈與跨學期成長分析",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}


