package com.example.ui.material3.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.material3.components.M3EmptyStateCard
import com.example.ui.material3.components.M3SegmentedTabBar
import com.example.ui.material3.components.M3TonalPill
import com.example.ui.material3.components.m3GroupedItemShape
import com.example.ui.material3.theme.LocalM3SemanticColors
import com.example.ui.viewmodel.ConductSubTab
import com.example.ui.viewmodel.MainUiState

/**
 * Brand-new standalone Google Material 3 Conduct (Rewards & Absences) screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3ConductScreen(
    uiState: MainUiState,
    onSubTabChange: (ConductSubTab) -> Unit,
    onRefresh: () -> Unit
) {
    val semantic = LocalM3SemanticColors.current

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0.dp),
                title = { Text("獎懲與出缺勤紀錄", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_conduct_button")) {
                        Icon(Icons.Default.Refresh, contentDescription = "重新整理")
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            M3SegmentedTabBar(
                tabs = listOf("獎懲紀錄（${uiState.rewards.size}）", "缺曠紀錄（${uiState.absences.size}）"),
                selectedIndex = if (uiState.conductSubTab == ConductSubTab.REWARDS) 0 else 1,
                onSelect = { idx ->
                    onSubTabChange(if (idx == 0) ConductSubTab.REWARDS else ConductSubTab.ABSENCES)
                }
            )

            if (uiState.isLoadingConduct) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                if (uiState.conductSubTab == ConductSubTab.REWARDS) {
                    if (uiState.rewards.isEmpty()) {
                        item {
                            M3EmptyStateCard(
                                icon = Icons.Default.EmojiEvents,
                                title = "目前沒有獎懲紀錄",
                                description = uiState.conductErrorMessage ?: "點擊右上角重新整理取得最新資料。"
                            )
                        }
                    } else {
                        itemsIndexed(uiState.rewards, key = { idx, r -> "${r.syear}_${r.seme}_$idx" }) { idx, record ->
                            Surface(
                                shape = m3GroupedItemShape(idx, uiState.rewards.size),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${record.syear}學年度 第${record.seme}學期", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        M3TonalPill(
                                            text = record.summaryText,
                                            containerColor = if (record.isPositive) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                                            contentColor = if (record.isPositive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    Text(record.fact.ifBlank { record.desc }, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                } else {
                    if (uiState.absences.isEmpty()) {
                        item {
                            M3EmptyStateCard(
                                icon = Icons.Default.EventBusy,
                                title = "目前沒有缺曠紀錄",
                                description = uiState.conductErrorMessage ?: "保持全勤很棒！"
                            )
                        }
                    } else {
                        itemsIndexed(uiState.absences, key = { idx, a -> "${a.date}_$idx" }) { idx, record ->
                            Surface(
                                shape = m3GroupedItemShape(idx, uiState.absences.size),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(record.date, style = MaterialTheme.typography.titleSmall)
                                        Text("${record.syear}學年度 第${record.seme}學期", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    M3TonalPill(
                                        text = "${record.nonBlankPeriodsCount} 節",
                                        containerColor = semantic.warningContainer,
                                        contentColor = semantic.onWarningContainer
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
