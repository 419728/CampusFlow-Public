package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AbsenceRecord
import com.example.data.model.RewardRecord
import com.example.ui.theme.*
import com.example.ui.viewmodel.ConductSubTab
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConductScreen(
    uiState: MainUiState,
    onSubTabChange: (ConductSubTab) -> Unit,
    onRefresh: () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = {
                    Column {
                        Text(
                            text = "獎懲與出缺勤紀錄",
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
                        modifier = Modifier.testTag("refresh_conduct_button")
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sub-tab switcher
            TabRow(
                selectedTabIndex = if (uiState.conductSubTab == ConductSubTab.REWARDS) 0 else 1,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = uiState.conductSubTab == ConductSubTab.REWARDS,
                    onClick = { onSubTabChange(ConductSubTab.REWARDS) },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MilitaryTech, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("獎懲紀錄 (${uiState.rewards.size})")
                        }
                    }
                )
                Tab(
                    selected = uiState.conductSubTab == ConductSubTab.ABSENCES,
                    onClick = { onSubTabChange(ConductSubTab.ABSENCES) },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EventBusy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("缺曠日誌 (${uiState.absences.size})")
                        }
                    }
                )
            }

            if (uiState.isLoadingConduct) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(modifier = Modifier.height(8.dp)) }

                if (uiState.conductSubTab == ConductSubTab.REWARDS) {
                    // Summary badges
                    item {
                        RewardsSummaryCard(rewards = uiState.rewards)
                    }

                    if (uiState.rewards.isEmpty() && !uiState.isLoadingConduct) {
                        item {
                            EmptyConductCard("尚無任何獎懲紀錄")
                        }
                    } else {
                        items(uiState.rewards.indices.toList(), key = { idx -> "rw_$idx" }) { idx ->
                            RewardCard(reward = uiState.rewards[idx])
                        }
                    }
                } else {
                    // Absences summary
                    item {
                        AbsenceSummaryCard(absences = uiState.absences)
                    }

                    if (uiState.absences.isEmpty() && !uiState.isLoadingConduct) {
                        item {
                            EmptyConductCard("無任何缺曠紀錄，全勤保持！")
                        }
                    } else {
                        items(uiState.absences.indices.toList(), key = { idx -> "ab_$idx" }) { idx ->
                            AbsenceCard(absence = uiState.absences[idx])
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
fun RewardsSummaryCard(rewards: List<RewardRecord>) {
    var totalMajorMerit = 0
    var totalMinorMerit = 0
    var totalCommendation = 0
    var totalMajorDemerit = 0
    var totalMinorDemerit = 0
    var totalWarning = 0

    rewards.forEach {
        totalMajorMerit += it.majorMerit
        totalMinorMerit += it.minorMerit
        totalCommendation += it.commendation
        totalMajorDemerit += it.majorDemerit
        totalMinorDemerit += it.minorDemerit
        totalWarning += it.warning
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "獎懲累計統計",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                CounterPill("嘉獎", totalCommendation, TcfshGoldAccent)
                CounterPill("小功", totalMinorMerit, TcfshGoldAccent)
                CounterPill("大功", totalMajorMerit, TcfshGoldAccent)
                CounterPill("警告", totalWarning, ScoreFailRed)
                CounterPill("小過", totalMinorDemerit, ScoreFailRed)
                CounterPill("大過", totalMajorDemerit, ScoreFailRed)
            }
        }
    }
}

@Composable
fun CounterPill(label: String, count: Int, tint: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = if (count > 0) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun RewardCard(reward: RewardRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${reward.syear}學年 第${reward.seme}學期",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (reward.isPositive) TcfshGoldContainer else ScoreFailContainer
                ) {
                    Text(
                        text = reward.summaryText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (reward.isPositive) TcfshGoldAccent else ScoreFailRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = reward.fact,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (reward.desc.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "依據：${reward.desc}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun AbsenceSummaryCard(absences: List<AbsenceRecord>) {
    var lateCount = 0
    var officialLeave = 0
    var sickLeave = 0
    var unexcused = 0

    absences.forEach {
        val allPeriods = it.lessons + it.morning + it.flagRaising + it.rest
        allPeriods.forEach { p ->
            when {
                p.contains("遲到") -> lateCount++
                p.contains("公假") -> officialLeave++
                p.contains("病假") -> sickLeave++
                p.contains("曠課") -> unexcused++
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "假別節次概況",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                CounterPill("公假", officialLeave, MaterialTheme.colorScheme.primary)
                CounterPill("病假", sickLeave, TcfshGoldAccent)
                CounterPill("遲到", lateCount, ScoreFailRed)
                CounterPill("曠課", unexcused, ScoreFailRed)
            }
        }
    }
}

@Composable
fun AbsenceCard(absence: AbsenceRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = absence.date,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${absence.syear}-${absence.seme}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Period badges grid
            val periodLabels = listOf("晨", "旗", "一", "二", "三", "四", "午", "五", "六", "七", "八")
            val periodValues = listOf(absence.morning, absence.flagRaising) +
                    (absence.lessons + List(8) { "" }).take(4) +
                    listOf(absence.rest) +
                    (absence.lessons.drop(4) + List(4) { "" }).take(4)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                for (idx in periodLabels.indices) {
                    val status = periodValues.getOrNull(idx).orEmpty()
                    val hasRecord = status.isNotBlank()
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = periodLabels[idx],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when {
                                        !hasRecord -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                        status.contains("公") -> MaterialTheme.colorScheme.primaryContainer
                                        status.contains("病") || status.contains("事") -> TcfshGoldContainer
                                        else -> ScoreFailContainer
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hasRecord) status.take(1) else "-",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    !hasRecord -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                    status.contains("公") -> MaterialTheme.colorScheme.primary
                                    status.contains("病") || status.contains("事") -> TcfshGoldAccent
                                    else -> ScoreFailRed
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyConductCard(message: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = ScorePassGreen,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
