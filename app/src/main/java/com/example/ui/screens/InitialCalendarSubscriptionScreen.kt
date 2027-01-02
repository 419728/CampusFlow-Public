package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CampusTeal
import com.example.ui.theme.ScoreFailContainer
import com.example.ui.theme.ScoreFailRed
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.theme.TcfshNavyPrimary
import com.example.ui.viewmodel.MainUiState
import com.example.util.PresetCalendarEntry

/**
 * Dedicated post-login onboarding page (Step 2 / 2) where users pick which preset school
 * calendars (fetched dynamically from GitHub `main/calendars.json`) to subscribe to.
 * The user's own school calendar is selected by default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InitialCalendarSubscriptionScreen(
    uiState: MainUiState,
    onLoadCatalog: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onConfirmSubscriptions: (List<PresetCalendarEntry>) -> Unit,
    onSkip: () -> Unit
) {
    val selectedIds = remember { mutableStateListOf<String>() }
    var initializedSelection by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (uiState.presetCalendars.isEmpty() && !uiState.isLoadingPresetCalendars) {
            onLoadCatalog()
        }
    }

    LaunchedEffect(uiState.presetCalendars, uiState.selectedSchool) {
        if (!initializedSelection && uiState.presetCalendars.isNotEmpty()) {
            val userSchoolName = uiState.selectedSchool.shortName
            val matching = uiState.presetCalendars.filter {
                it.school.contains(userSchoolName, ignoreCase = true) ||
                    it.name.contains(userSchoolName, ignoreCase = true)
            }
            if (matching.isNotEmpty()) {
                selectedIds.clear()
                selectedIds.addAll(matching.map { it.id })
            }
            initializedSelection = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "訂閱學校行事曆",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                actions = {
                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier.testTag("calendar_onboarding_skip_btn")
                    ) {
                        Text("略過")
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(CampusTeal.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = CampusTeal,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "步驟 2 / 2 · 選擇預設行事曆",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "清單即時自 GitHub 同步，已預設勾選「${uiState.selectedSchool.shortName}」。您也可以自由增減訂閱項目。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Schema version mismatch safeguard banner
            if (uiState.calendarCatalogUpdateRequired) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ScoreFailContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_catalog_update_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = ScoreFailRed,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "行事曆清單版本已更新（v${uiState.remoteCalendarCatalogVersion}）",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = ScoreFailRed
                            )
                        }
                        Text(
                            text = "GitHub 上的 calendars.json 已升級至較新格式，建議立即更新 App 以確保行事曆訂閱與同步正常運作。",
                            style = MaterialTheme.typography.bodySmall,
                            color = ScoreFailRed.copy(alpha = 0.9f),
                            lineHeight = 18.sp
                        )
                        OutlinedButton(
                            onClick = onCheckForUpdate,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("calendar_catalog_check_update_btn")
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("立即檢查 App 更新", fontSize = 12.sp)
                        }
                    }
                }
            }

            when {
                uiState.isLoadingPresetCalendars -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "正在從 GitHub 取得最新學校行事曆清單...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                uiState.presetCalendarError != null && uiState.presetCalendars.isEmpty() -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = TcfshGoldAccent,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "暫時無法載入預設行事曆清單",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = uiState.presetCalendarError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = onLoadCatalog,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("重新載入清單")
                            }
                        }
                    }
                }

                else -> {
                    uiState.presetCalendars.forEach { entry ->
                        val isSelected = selectedIds.contains(entry.id)
                        val isUserSchool = entry.school.contains(uiState.selectedSchool.shortName, ignoreCase = true) ||
                            entry.name.contains(uiState.selectedSchool.shortName, ignoreCase = true)

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("preset_calendar_${entry.id}")
                                .clickable {
                                    if (isSelected) selectedIds.remove(entry.id) else selectedIds.add(entry.id)
                                },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { checked ->
                                        if (checked && !selectedIds.contains(entry.id)) {
                                            selectedIds.add(entry.id)
                                        } else if (!checked) {
                                            selectedIds.remove(entry.id)
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isUserSchool) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = ScorePassGreen.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "就讀學校",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = ScorePassGreen,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    val meta = buildList {
                                        if (entry.school.isNotBlank()) add(entry.school)
                                        if (!entry.term.isNullOrBlank()) add("${entry.term} 學期")
                                    }.joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val chosen = uiState.presetCalendars.filter { selectedIds.contains(it.id) }
            Button(
                onClick = { onConfirmSubscriptions(chosen) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("calendar_onboarding_confirm_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TcfshNavyPrimary,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (chosen.isNotEmpty()) {
                        "訂閱已選項目 (${chosen.size}) 並開始使用"
                    } else {
                        "不訂閱並開始使用"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
