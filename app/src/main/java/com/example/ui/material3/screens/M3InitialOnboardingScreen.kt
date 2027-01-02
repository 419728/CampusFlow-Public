package com.example.ui.material3.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppThemeMode
import com.example.data.model.AppUiTheme
import com.example.ui.material3.components.M3UiThemeSelectorGrid
import com.example.ui.viewmodel.MainUiState
import com.example.util.ExamDeptOption

/**
 * Brand-new standalone Google Material 3 post-login initial setup wizard.
 * Allows selecting both UI Design Theme (Miuix vs Material 3) and Light/Dark polarity.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun M3InitialOnboardingScreen(
    uiState: MainUiState,
    onComplete: (
        useWeighted: Boolean,
        deptCode: String,
        themeMode: AppThemeMode,
        cacheDurationDays: Int,
        biometricVerifyIntervalDays: Int,
        scoreNotificationEnabled: Boolean,
        scanFrequencyHours: Int,
        uiTheme: AppUiTheme
    ) -> Unit
) {
    var useWeighted by remember { mutableStateOf(uiState.liveScoreUseWeighted) }
    var selectedDeptCode by remember { mutableStateOf(uiState.schoolDistribution.defaultDeptCode.ifBlank { "0" }) }
    var selectedTheme by remember { mutableStateOf(uiState.themeMode) }
    var selectedUiTheme by remember { mutableStateOf(uiState.uiTheme) }
    var selectedCacheDays by remember { mutableStateOf(uiState.cacheDurationDays) }
    var selectedBiometricDays by remember { mutableStateOf(uiState.biometricVerifyIntervalDays) }
    var scoreNotifEnabled by remember { mutableStateOf(uiState.isScoreNotificationEnabled) }
    var scanFreqHours by remember { mutableStateOf(uiState.scanFrequencyHours.coerceIn(4, 24)) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("初始基本資料設定", style = MaterialTheme.typography.titleLarge) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 2.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Button(
                        onClick = {
                            onComplete(
                                useWeighted,
                                selectedDeptCode,
                                selectedTheme,
                                selectedCacheDays,
                                selectedBiometricDays,
                                scoreNotifEnabled,
                                scanFreqHours,
                                selectedUiTheme
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("onboarding_complete_button")
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("完成並開始使用")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = "登入成功！完成最後一步",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "之後隨時都能在「設定」頁面修改。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            M3OnboardingCard(
                icon = Icons.Default.Calculate,
                title = "1. 段考是否有加權？",
                subtitle = "用於段考尚未完全結算時的即時總分與平均估算。"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = useWeighted,
                        onClick = { useWeighted = true },
                        label = { Text("學分加權") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_weighted_yes")
                    )
                    FilterChip(
                        selected = !useWeighted,
                        onClick = { useWeighted = false },
                        label = { Text("不加權") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_weighted_no")
                    )
                }
            }

            M3OnboardingCard(
                icon = Icons.Default.Groups,
                title = "2. 類組組別",
                subtitle = "作為期中考全校／類組組距分析的預設篩選條件。"
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExamDeptOption.PRESET_OPTIONS.forEach { option ->
                        FilterChip(
                            selected = selectedDeptCode == option.code,
                            onClick = { selectedDeptCode = option.code },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("onboarding_dept_${option.code}")
                        )
                    }
                }
            }

            M3OnboardingCard(
                icon = Icons.Default.Palette,
                title = "3. 介面主題與色彩模式",
                subtitle = "可選擇 Miuix 液體玻璃或全新的 Google Material 3 介面。"
            ) {
                M3UiThemeSelectorGrid(
                    selectedTheme = selectedUiTheme,
                    onSelectTheme = { selectedUiTheme = it }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedTheme == mode,
                            onClick = { selectedTheme = mode },
                            label = { Text(mode.title) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_theme_${mode.name}")
                        )
                    }
                }
            }

            M3OnboardingCard(
                icon = Icons.Default.CloudSync,
                title = "4. 快取保存期限",
                subtitle = "超過期限後提示或於允許時自動更新。"
            ) {
                val cacheOptions = listOf(3 to "3 天", 7 to "7 天", 14 to "14 天", 30 to "30 天", -1 to "僅手動")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cacheOptions.forEach { (days, label) ->
                        FilterChip(
                            selected = selectedCacheDays == days,
                            onClick = { selectedCacheDays = days },
                            label = { Text(label) },
                            modifier = Modifier.testTag("onboarding_cache_$days")
                        )
                    }
                }
            }

            M3OnboardingCard(
                icon = Icons.Default.Fingerprint,
                title = "5. 生物辨識安全驗證頻率",
                subtitle = "定期以指紋或螢幕鎖驗證身分，保護成績隱私。"
            ) {
                val bioOptions = listOf(0 to "每次開啟", 3 to "每 3 天", 7 to "每 7 天", 14 to "每 14 天", -1 to "永不")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bioOptions.forEach { (days, label) ->
                        FilterChip(
                            selected = selectedBiometricDays == days,
                            onClick = { selectedBiometricDays = days },
                            label = { Text(label) },
                            modifier = Modifier.testTag("onboarding_bio_$days")
                        )
                    }
                }
            }

            M3OnboardingCard(
                icon = Icons.Default.NotificationsActive,
                title = "6. 背景段考新成績檢查",
                subtitle = "預設關閉以節省流量與電力；開啟後可設定檢查頻率。"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("啟用背景成績通知", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = scoreNotifEnabled, onCheckedChange = { scoreNotifEnabled = it })
                }
                if (scoreNotifEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("檢查間隔：每 $scanFreqHours 小時", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = scanFreqHours.toFloat(),
                        onValueChange = { scanFreqHours = it.toInt() },
                        valueRange = 4f..24f,
                        steps = 19
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun M3OnboardingCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            content()
        }
    }
}
