package com.example.ui.screens

import com.example.ui.components.GlassButton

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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppThemeMode
import com.example.ui.theme.CampusPurple
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.theme.TcfshNavyPrimary
import com.example.ui.viewmodel.MainUiState
import com.example.util.ExamDeptOption

/**
 * Post-login initial setup wizard that collects essential preferences:
 * 1. Whether exam scores are credit-weighted (段考是否有加權)
 * 2. Department / class group (類組組別)
 * 3. Theme mode, cache sync interval, biometric lock frequency, and optional background score monitoring.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InitialOnboardingScreen(
    uiState: MainUiState,
    onComplete: (
        useWeighted: Boolean,
        deptCode: String,
        themeMode: AppThemeMode,
        cacheDurationDays: Int,
        biometricVerifyIntervalDays: Int,
        scoreNotificationEnabled: Boolean,
        scanFrequencyHours: Int
    ) -> Unit
) {
    var useWeighted by remember { mutableStateOf(uiState.liveScoreUseWeighted) }
    var selectedDeptCode by remember { mutableStateOf(uiState.schoolDistribution.defaultDeptCode.ifBlank { "0" }) }
    var selectedTheme by remember { mutableStateOf(uiState.themeMode) }
    var selectedCacheDays by remember { mutableStateOf(uiState.cacheDurationDays) }
    var selectedBiometricDays by remember { mutableStateOf(uiState.biometricVerifyIntervalDays) }
    var scoreNotifEnabled by remember { mutableStateOf(uiState.isScoreNotificationEnabled) }
    var scanFreqHours by remember { mutableStateOf(uiState.scanFrequencyHours.coerceIn(4, 24)) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "初始基本資料設定",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Welcome header card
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
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "登入成功！完成最後一步",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "請確認以下基本資訊，我們將為您套用初始設定。之後隨時都能在「設定」頁面修改。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // 1. 段考是否有加權 (Required)
            OnboardingSectionCard(
                icon = Icons.Default.Calculate,
                iconTint = TcfshBlueAccent,
                title = "1. 段考是否有加權？",
                subtitle = "用於段考尚未完全結算時的即時總分與平均估算。",
                required = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OnboardingChoiceTile(
                        title = "學分加權",
                        subtitle = "依各科學分加權",
                        selected = useWeighted,
                        onClick = { useWeighted = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_weighted_yes")
                    )
                    OnboardingChoiceTile(
                        title = "不加權",
                        subtitle = "各科算術平均",
                        selected = !useWeighted,
                        onClick = { useWeighted = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_weighted_no")
                    )
                }
            }

            // 2. 類組組別 (Required)
            OnboardingSectionCard(
                icon = Icons.Default.Groups,
                iconTint = ScorePassGreen,
                title = "2. 類組組別",
                subtitle = "作為期中考全校／類組組距分析的預設篩選條件。",
                required = true
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExamDeptOption.PRESET_OPTIONS.forEach { option ->
                        val isSelected = selectedDeptCode == option.code
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedDeptCode = option.code },
                            label = {
                                Text(
                                    text = option.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("onboarding_dept_${option.code}")
                        )
                    }
                }
            }

            // 3. 外觀主題
            OnboardingSectionCard(
                icon = Icons.Default.Palette,
                iconTint = CampusPurple,
                title = "3. 外觀主題",
                subtitle = "選擇您偏好的顯示模式，立即生效。",
                required = false
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val isSelected = selectedTheme == mode
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedTheme = mode },
                            label = {
                                Text(
                                    text = mode.title,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("onboarding_theme_${mode.name}")
                        )
                    }
                }
            }

            // 4. 快取同步頻率
            OnboardingSectionCard(
                icon = Icons.Default.CloudSync,
                iconTint = ScorePassGreen,
                title = "4. 快取保存期限與同步頻率",
                subtitle = "超過期限後提示或於允許時自動更新（預設不偷偷消耗背景流量）。",
                required = false
            ) {
                val cacheOptions = listOf(
                    3 to "3 天",
                    7 to "7 天 (預設)",
                    14 to "14 天",
                    30 to "30 天",
                    -1 to "僅手動更新"
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cacheOptions.forEach { (days, label) ->
                        val isSelected = selectedCacheDays == days
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCacheDays = days },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("onboarding_cache_$days")
                        )
                    }
                }
            }

            // 5. 安全鎖定頻率
            OnboardingSectionCard(
                icon = Icons.Default.Fingerprint,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "5. 生物辨識安全驗證頻率",
                subtitle = "定期以指紋或螢幕鎖驗證身分，保護成績隱私。",
                required = false
            ) {
                val bioOptions = listOf(
                    0 to "每次開啟",
                    3 to "每 3 天",
                    7 to "每 7 天 (預設)",
                    14 to "每 14 天",
                    -1 to "永不驗證"
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bioOptions.forEach { (days, label) ->
                        val isSelected = selectedBiometricDays == days
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedBiometricDays = days },
                            label = {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.testTag("onboarding_bio_$days")
                        )
                    }
                }
            }

            // 6. 背景成績通知與檢查頻率
            OnboardingSectionCard(
                icon = Icons.Default.NotificationsActive,
                iconTint = TcfshGoldAccent,
                title = "6. 背景自動檢查新成績",
                subtitle = "預設關閉。開啟後會在背景定期檢查最新段考成績並發送通知。",
                required = false
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (scoreNotifEnabled) "已開啟背景檢查" else "關閉（僅手動查詢）",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = scoreNotifEnabled,
                        onCheckedChange = { scoreNotifEnabled = it },
                        modifier = Modifier.testTag("onboarding_score_notif_switch")
                    )
                }

                if (scoreNotifEnabled) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "背景檢查頻率",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(4, 6, 12, 24).forEach { hours ->
                            val isSelected = scanFreqHours == hours
                            FilterChip(
                                selected = isSelected,
                                onClick = { scanFreqHours = hours },
                                label = {
                                    Text(
                                        text = "${hours}小時",
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            GlassButton(
                onClick = {
                    onComplete(
                        useWeighted,
                        selectedDeptCode,
                        selectedTheme,
                        selectedCacheDays,
                        selectedBiometricDays,
                        scoreNotifEnabled,
                        scanFreqHours
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_complete_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TcfshNavyPrimary,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("完成設定並開始使用", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OnboardingSectionCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    required: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(iconTint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (required) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "必填",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun OnboardingChoiceTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
