package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.theme.TcfshNavyPrimary

/**
 * First-launch disclaimer gate. Users must read and explicitly agree before
 * entering the login page and using CampusFlow.
 * Also provides a guest shortcut to 「協助與關於」 so users can view help or check updates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisclaimerConsentScreen(
    onAgreeAndContinue: () -> Unit,
    onOpenGuestHelpAbout: () -> Unit
) {
    var agreed by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "學伴 CampusFlow",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Gavel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            ) {
                Text(
                    text = "首次使用提醒 · V${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Text(
                text = "免責聲明與使用須知",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Text(
                text = "在開始使用學伴 CampusFlow 前，請先閱讀並確認以下重要聲明：",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // Disclaimer items
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DisclaimerClauseRow(
                        icon = Icons.Default.Info,
                        tint = TcfshBlueAccent,
                        title = "1. 非官方工具聲明",
                        body = "本 App 為個人開發與學習研究之校園資訊整合工具，並非任何學校或校務系統開發單位之官方應用程式，亦無任何隸屬或合作關係。"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    DisclaimerClauseRow(
                        icon = Icons.Default.Warning,
                        tint = TcfshGoldAccent,
                        title = "2. 支援範圍與資料正確性",
                        body = "目前僅「臺中一中」經過實際測試驗證，其他學校選項可能出現非預期錯誤。所有成績、課表、獎懲、行事曆及統計分析皆依賴系統回傳與本機解析，結果可能存在延遲或誤差，請一律以學校官方公告與正式紀錄為準。"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    DisclaimerClauseRow(
                        icon = Icons.Default.Security,
                        tint = ScorePassGreen,
                        title = "3. 帳號隱私與本機處理",
                        body = "本 App 不會將您的學號、密碼或成績傳送至任何開發者自架伺服器。正常情況下僅對校務系統執行讀取操作；請妥善保管個人帳號與裝置安全，並遵守所屬學校之資訊系統使用規範。"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    DisclaimerClauseRow(
                        icon = Icons.Default.Description,
                        tint = MaterialTheme.colorScheme.primary,
                        title = "4. 無擔保與開源授權",
                        body = "本軟體依 GPL-2.0-only 授權條款以「現狀（AS IS）」提供，不負任何明示或默示擔保責任。完整授權與說明可於「協助與關於 → 使用說明（README）」中查閱。"
                    )
                }
            }

            // Explicit consent checkbox card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (agreed) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { agreed = !agreed }
                    .testTag("disclaimer_checkbox_row")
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
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 19.sp
                    )
                }
            }

            Button(
                onClick = onAgreeAndContinue,
                enabled = agreed,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("disclaimer_continue_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TcfshNavyPrimary,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("同意並繼續使用", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DisclaimerClauseRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )
        }
    }
}
