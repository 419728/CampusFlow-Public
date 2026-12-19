package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExamItem
import com.example.data.model.SemesterInfo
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
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = uiState.academicsSubTab == AcademicsSubTab.EXAMS,
                    onClick = { onSelectSubTab(AcademicsSubTab.EXAMS) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3, baseShape = RoundedCornerShape(14.dp)),
                    icon = { Icon(Icons.Outlined.Grading, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("academics_subtab_exams")
                ) {
                    Text("段考評量", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                SegmentedButton(
                    selected = uiState.academicsSubTab == AcademicsSubTab.SEMESTER,
                    onClick = { onSelectSubTab(AcademicsSubTab.SEMESTER) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3, baseShape = RoundedCornerShape(14.dp)),
                    icon = { Icon(Icons.Outlined.Leaderboard, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("academics_subtab_semester")
                ) {
                    Text("學期總評", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                SegmentedButton(
                    selected = uiState.academicsSubTab == AcademicsSubTab.CONDUCT,
                    onClick = { onSelectSubTab(AcademicsSubTab.CONDUCT) },
                    shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3, baseShape = RoundedCornerShape(14.dp)),
                    icon = { Icon(Icons.Outlined.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("academics_subtab_conduct")
                ) {
                    Text("獎懲缺曠", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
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
