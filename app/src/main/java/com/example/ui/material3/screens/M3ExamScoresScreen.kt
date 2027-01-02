package com.example.ui.material3.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamItem
import com.example.data.model.SemesterInfo
import com.example.data.model.SubjectScore
import com.example.ui.components.ScoreAnalyticsCard
import com.example.ui.components.SubjectDetailBottomSheet
import com.example.ui.material3.components.M3EmptyStateCard
import com.example.ui.material3.components.M3SectionHeader
import com.example.ui.material3.components.M3TonalPill
import com.example.ui.material3.components.m3GroupedItemShape
import com.example.ui.material3.theme.LocalM3SemanticColors
import com.example.ui.viewmodel.MainUiState
import com.example.util.ScoreFormatUtils

/**
 * Brand-new standalone Google Material 3 Exam Scores screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3ExamScoresScreen(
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
    var selectedSubject by remember { mutableStateOf<SubjectScore?>(null) }
    val semantic = LocalM3SemanticColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    val distMsg = uiState.schoolDistribution.errorMessage ?: uiState.schoolDistribution.statusMessage
    LaunchedEffect(distMsg) {
        if (!distMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(distMsg)
            onDismissSchoolDistMessage()
        }
    }
    val rankMsg = uiState.subjectRank.errorMessage ?: uiState.subjectRank.statusMessage
    LaunchedEffect(rankMsg) {
        if (!rankMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(rankMsg)
            onDismissSubjectRankMessage()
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
                        Text("段考評量成績", style = MaterialTheme.typography.titleLarge)
                        uiState.currentStudent?.let { std ->
                            Text(
                                text = "學號 ${std.studentId}" + if (std.classNumber.isNotBlank()) " · ${std.classNumber}班 ${std.seatNumber}號" else "",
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp)
        ) {
            // Semester selector
            if (uiState.semesters.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.semesters, key = { it.stdSemeId }) { seme ->
                            FilterChip(
                                selected = uiState.selectedSemester?.stdSemeId == seme.stdSemeId,
                                onClick = { onSelectSemester(seme) },
                                label = { Text("${seme.syear}-${seme.seme}") }
                            )
                        }
                    }
                }
            }

            // Exam selector
            if (uiState.exams.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.exams, key = { it.itemId }) { exam ->
                            FilterChip(
                                selected = uiState.selectedExam?.itemId == exam.itemId,
                                onClick = { onSelectExam(exam) },
                                label = { Text(exam.examName) }
                            )
                        }
                    }
                }
            }

            if (uiState.isLoadingExams) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            val examData = uiState.examData
            if (examData == null) {
                item {
                    M3EmptyStateCard(
                        icon = Icons.Default.Assessment,
                        title = "尚無段考成績資料",
                        description = uiState.examErrorMessage ?: "選擇學期與段考，或點擊右上角重新同步。",
                        actionLabel = "重新整理",
                        onAction = onRefresh
                    )
                }
            } else {
                // Hero Stats Card
                item {
                    val stats = examData.stats
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = examData.exam.examName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                FilterChip(
                                    selected = uiState.liveScoreUseWeighted,
                                    onClick = { onToggleLiveScoreWeighted(!uiState.liveScoreUseWeighted) },
                                    label = { Text(if (uiState.liveScoreUseWeighted) "加權" else "平均") }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                M3ScoreStatBox(
                                    label = "平均",
                                    value = ScoreFormatUtils.formatScoreDecimal(stats.average),
                                    modifier = Modifier.weight(1f)
                                )
                                M3ScoreStatBox(
                                    label = "總分",
                                    value = ScoreFormatUtils.formatScoreDecimal(stats.scoreSum),
                                    modifier = Modifier.weight(1f)
                                )
                                M3ScoreStatBox(
                                    label = "班排",
                                    value = stats.classRank.ifBlank { "--" },
                                    modifier = Modifier.weight(1f)
                                )
                                M3ScoreStatBox(
                                    label = "校排",
                                    value = stats.allRank.ifBlank { "--" },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Trend Chart
                if (uiState.regularExamTrendData.isNotEmpty()) {
                    item {
                        ScoreAnalyticsCard(trendList = uiState.regularExamTrendData)
                    }
                }

                // Subject list
                item {
                    M3SectionHeader(title = "各科成績明細（點擊查看詳情）")
                }

                itemsIndexed(examData.subjects, key = { idx, s -> "${s.subject}_$idx" }) { idx, subject ->
                    val passing = subject.isPassing
                    val scoreColor = when {
                        !subject.isScorePublished -> MaterialTheme.colorScheme.onSurfaceVariant
                        passing -> semantic.success
                        else -> MaterialTheme.colorScheme.error
                    }
                    Surface(
                        shape = m3GroupedItemShape(idx, examData.subjects.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedSubject = subject }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(subject.subject, style = MaterialTheme.typography.titleMedium)
                                val meta = buildList {
                                    if (subject.credits.isNotBlank()) add("${subject.credits} 學分")
                                    if (subject.classAverage.isNotBlank()) add("班均 ${ScoreFormatUtils.formatScoreDecimal(subject.classAverage)}")
                                }.joinToString(" · ")
                                if (meta.isNotBlank()) {
                                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = subject.displayScore,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = scoreColor
                                )
                                subject.deltaFromAverage?.let { delta ->
                                    val sign = if (delta >= 0) "+" else ""
                                    M3TonalPill(
                                        text = "$sign${ScoreFormatUtils.formatScoreDecimal(delta.toString(), 1)}",
                                        containerColor = if (delta >= 0) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                                        contentColor = if (delta >= 0) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedSubject?.let { subj ->
        val distEntry = uiState.schoolDistribution.currentExamSnapshot?.findSubject(subj.subject)
        val rankEntry = uiState.subjectRank.currentExamSnapshot?.findSubject(subj.subject)
        SubjectDetailBottomSheet(
            subjectName = subj.subject,
            score = subj.displayScore,
            credits = subj.credits,
            detailStat = subj.detailStat,
            examTrend = uiState.regularExamTrendData.firstOrNull { it.subjectName == subj.subject },
            semesterTrend = uiState.semesterTrendData.firstOrNull { it.subjectName == subj.subject },
            isSchoolDistributionEnabled = uiState.schoolDistribution.isEnabled,
            schoolDistribution = distEntry,
            schoolDeptLabel = uiState.schoolDistribution.defaultDeptLabel,
            isAnalyzingSchoolDistribution = uiState.schoolDistribution.isAnalyzing,
            onAnalyzeSchoolDistribution = { onAnalyzeSchoolDistribution(null) },
            isSubjectRankEnabled = uiState.subjectRank.isEnabled,
            subjectRankEntry = rankEntry,
            subjectRankLabel = uiState.subjectRank.statRankLabel,
            isAnalyzingSubjectRank = uiState.subjectRank.isAnalyzing,
            onAnalyzeSubjectRank = onAnalyzeSubjectRank,
            onDismiss = { selectedSubject = null }
        )
    }
}

@Composable
private fun M3ScoreStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.8f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
