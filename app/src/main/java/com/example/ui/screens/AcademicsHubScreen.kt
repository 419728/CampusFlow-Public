package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamItem
import com.example.data.model.SemesterInfo
import com.example.ui.components.LiquidGlassSegmentedTabs
import com.example.ui.viewmodel.AcademicsSubTab
import com.example.ui.viewmodel.ConductSubTab
import com.example.ui.viewmodel.MainUiState

@Composable
fun AcademicsHubScreen(
    uiState: MainUiState,
    onSelectSubTab: (AcademicsSubTab) -> Unit,
    onSelectSemester: (SemesterInfo) -> Unit,
    onSelectExam: (ExamItem) -> Unit,
    onConductSubTabChange: (ConductSubTab) -> Unit,
    onRefresh: () -> Unit,
    onAnalyzeSchoolDistribution: (deptCodeOverride: String?) -> Unit = {},
    onDismissSchoolDistMessage: () -> Unit = {},
    onAnalyzeSubjectRank: () -> Unit = {},
    onDismissSubjectRankMessage: () -> Unit = {},
    onToggleLiveScoreWeighted: (Boolean) -> Unit = {}
) {
    val subTabs = listOf(AcademicsSubTab.EXAMS, AcademicsSubTab.SEMESTER, AcademicsSubTab.CONDUCT)
    val labels = listOf("段考評量", "學期總評", "獎懲缺曠")
    val selectedIndex = subTabs.indexOf(uiState.academicsSubTab).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            LiquidGlassSegmentedTabs(
                tabs = labels,
                selectedIndex = selectedIndex,
                onSelect = { idx -> onSelectSubTab(subTabs[idx]) }
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (uiState.academicsSubTab) {
                AcademicsSubTab.EXAMS -> {
                    ExamScoresScreen(
                        uiState = uiState,
                        onSelectSemester = onSelectSemester,
                        onSelectExam = onSelectExam,
                        onRefresh = onRefresh,
                        onAnalyzeSchoolDistribution = onAnalyzeSchoolDistribution,
                        onDismissSchoolDistMessage = onDismissSchoolDistMessage,
                        onAnalyzeSubjectRank = onAnalyzeSubjectRank,
                        onDismissSubjectRankMessage = onDismissSubjectRankMessage,
                        onToggleLiveScoreWeighted = onToggleLiveScoreWeighted
                    )
                }
                AcademicsSubTab.SEMESTER -> {
                    SemesterGradesScreen(
                        uiState = uiState,
                        onSelectSemester = onSelectSemester,
                        onRefresh = onRefresh
                    )
                }
                AcademicsSubTab.CONDUCT -> {
                    ConductScreen(
                        uiState = uiState,
                        onSubTabChange = onConductSubTabChange,
                        onRefresh = onRefresh
                    )
                }
            }
        }
    }
}
