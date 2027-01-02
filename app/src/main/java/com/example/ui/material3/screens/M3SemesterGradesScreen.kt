package com.example.ui.material3.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.SemesterInfo
import com.example.data.model.SubjectTermScore
import com.example.ui.components.SubjectDetailBottomSheet
import com.example.ui.material3.components.M3EmptyStateCard
import com.example.ui.material3.components.M3SectionHeader
import com.example.ui.material3.components.m3GroupedItemShape
import com.example.ui.material3.theme.LocalM3SemanticColors
import com.example.ui.viewmodel.MainUiState

/**
 * Brand-new standalone Google Material 3 Semester Grades screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3SemesterGradesScreen(
    uiState: MainUiState,
    onSelectSemester: (SemesterInfo) -> Unit,
    onRefresh: () -> Unit
) {
    var selectedSubject by remember { mutableStateOf<SubjectTermScore?>(null) }
    val semantic = LocalM3SemanticColors.current

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Column {
                        Text("學期總評與排名", style = MaterialTheme.typography.titleLarge)
                        uiState.selectedSemester?.let { seme ->
                            Text(seme.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_semester_grades_button")) {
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

            if (uiState.isLoadingSemester) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            uiState.semesterRanking?.let { rank ->
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("班排", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(rank.classRank.ifBlank { "--" }, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("類排", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(rank.groupRank.ifBlank { "--" }, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("校排", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text(rank.allRank.ifBlank { "--" }, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }

            if (uiState.graduationCredits.isNotEmpty()) {
                item { M3SectionHeader(title = "畢業學分進度") }
                itemsIndexed(uiState.graduationCredits, key = { idx, c -> "${c.typeName}_$idx" }) { idx, item ->
                    val obs = item.observedCredits.toFloatOrNull() ?: 0f
                    val req = item.requiredCredits.toFloatOrNull()?.takeIf { it > 0f } ?: 1f
                    Surface(
                        shape = m3GroupedItemShape(idx, uiState.graduationCredits.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.typeName, style = MaterialTheme.typography.titleSmall)
                                Text("${item.observedCredits} / ${item.requiredCredits}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            LinearProgressIndicator(
                                progress = { (obs / req).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            item { M3SectionHeader(title = "學期科目成績") }

            if (uiState.semesterSubjectScores.isEmpty()) {
                item {
                    M3EmptyStateCard(
                        icon = Icons.Default.School,
                        title = "尚無學期成績資料",
                        description = uiState.semesterErrorMessage ?: "切換學期或點擊右上角重新整理。",
                        actionLabel = "重新整理",
                        onAction = onRefresh
                    )
                }
            } else {
                itemsIndexed(uiState.semesterSubjectScores, key = { idx, s -> "${s.subject}_$idx" }) { idx, subj ->
                    Surface(
                        shape = m3GroupedItemShape(idx, uiState.semesterSubjectScores.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedSubject = subj }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(subj.subject, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = listOf(subj.courseType, if (subj.credits.isNotBlank()) "${subj.credits} 學分" else "").filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = subj.displayScore,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = when {
                                    !subj.isScorePublished -> MaterialTheme.colorScheme.onSurfaceVariant
                                    subj.isPass -> semantic.success
                                    else -> MaterialTheme.colorScheme.error
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedSubject?.let { subj ->
        SubjectDetailBottomSheet(
            subjectName = subj.subject,
            score = subj.displayScore,
            courseType = subj.courseType,
            credits = subj.credits,
            detailStat = subj.detailStat,
            semesterTrend = uiState.semesterTrendData.firstOrNull { it.subjectName == subj.subject },
            isFromSemesterScreen = true,
            onDismiss = { selectedSubject = null }
        )
    }
}
