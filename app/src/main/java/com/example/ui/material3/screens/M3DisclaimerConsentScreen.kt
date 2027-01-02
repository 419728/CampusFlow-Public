package com.example.ui.material3.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.material3.components.M3TonalPill
import com.example.ui.material3.components.m3GroupedItemShape
import com.example.ui.material3.theme.LocalM3SemanticColors

/**
 * Brand-new Google Material 3 disclaimer consent screen.
 * Uses pure M3 tonal surfaces, CenterAlignedTopAppBar, grouped list items, and standard M3 buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun M3DisclaimerConsentScreen(
    onAgreeAndContinue: () -> Unit,
    onOpenGuestHelpAbout: () -> Unit
) {
    var agreed by remember { mutableStateOf(false) }
    val semantic = LocalM3SemanticColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = "學伴 CampusFlow",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                actions = {
                    TextButton(
                        onClick = onOpenGuestHelpAbout,
                        modifier = Modifier.testTag("disclaimer_open_help_about_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("協助與關於")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("disclaimer_checkbox_row")
                            .clickable { agreed = !agreed },
                        shape = RoundedCornerShape(16.dp),
                        color = if (agreed) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = agreed,
                                onCheckedChange = { agreed = it },
                                modifier = Modifier.testTag("disclaimer_agree_checkbox")
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "我已詳細閱讀並同意上述免責聲明與使用須知，了解本工具為非官方應用程式。",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = onAgreeAndContinue,
                        enabled = agreed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("disclaimer_continue_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("同意並繼續使用")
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(34.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                M3TonalPill(
                    text = "首次使用提醒 · V${BuildConfig.VERSION_NAME}",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Text(
                    text = "免責聲明與使用須知",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "在開始使用學伴 CampusFlow 前，請先閱讀並確認以下重要聲明：",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            val clauses = listOf(
                Triple(
                    Icons.Default.Info,
                    MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer,
                    "1. 非官方工具聲明" to "本 App 為個人開發與學習研究之校園資訊整合工具，並非任何學校或校務系統開發單位之官方應用程式，亦無任何隸屬或合作關係。"
                ),
                Triple(
                    Icons.Default.Warning,
                    semantic.warningContainer to semantic.onWarningContainer,
                    "2. 支援範圍與資料正確性" to "目前僅「臺中一中」經過實際測試驗證，其他學校選項可能出現非預期錯誤。所有成績、課表、獎懲、行事曆及統計分析皆依賴系統回傳與本機解析，請一律以學校官方公告與正式紀錄為準。"
                ),
                Triple(
                    Icons.Default.Security,
                    semantic.successContainer to semantic.onSuccessContainer,
                    "3. 帳號隱私與本機處理" to "本 App 不會將您的學號、密碼或成績傳送至任何開發者自架伺服器。正常情況下僅對校務系統執行讀取操作；請妥善保管個人帳號與裝置安全，並遵守所屬學校之資訊系統使用規範。"
                ),
                Triple(
                    Icons.Default.Description,
                    MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer,
                    "4. 無擔保與開源授權" to "本軟體依 GPL-2.0-only 授權條款以「現狀（AS IS）」提供，不負任何明示或默示擔保責任。完整授權與說明可於「協助與關於 → 使用說明（README）」中查閱。"
                )
            )

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                clauses.forEachIndexed { index, (icon, colors, textPair) ->
                    M3ClauseRow(
                        icon = icon,
                        iconBg = colors.first,
                        iconTint = colors.second,
                        title = textPair.first,
                        body = textPair.second,
                        shape = m3GroupedItemShape(index, clauses.size)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun M3ClauseRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    body: String,
    shape: androidx.compose.ui.graphics.Shape
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
