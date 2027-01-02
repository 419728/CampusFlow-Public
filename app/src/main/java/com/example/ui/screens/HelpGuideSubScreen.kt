package com.example.ui.screens

import com.example.ui.components.GlassOutlinedButton
import com.example.ui.components.GlassTonalButton

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.CampusSky
import com.example.ui.theme.CampusTeal
import com.example.ui.theme.ScoreFailRed
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.viewmodel.MainUiState

private data class HelpFaqItem(
    val id: String,
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val body: String
)

/**
 * Built-in quick-start guide, troubleshooting FAQ, and live system readiness check
 * to help students get the most out of CampusFlow.
 */
@Composable
fun HelpGuideSubScreen(
    uiState: MainUiState,
    onRunDiagnostics: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenReadme: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var systemNotifEnabled by remember {
        mutableStateOf(
            runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true)
        )
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemNotifEnabled = runCatching {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }.getOrDefault(true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val faqs = remember {
        listOf(
            HelpFaqItem(
                id = "widgets",
                icon = Icons.Default.Widgets,
                tint = TcfshBlueAccent,
                title = "如何在桌面新增小工具？",
                body = "1. 長按手機主畫面空白處，點選「小工具」。\n" +
                    "2. 找到「學伴 CampusFlow」。\n" +
                    "3. 可選擇拖曳「今日課表」、「待辦清單」或「近期成績與行事曆」至桌面。\n" +
                    "4. 小工具支援調整高度以顯示更多待辦或日程；若內容未即時更新，可點擊小工具右上角重新整理按鈕，或到「快取與資料同步」一鍵更新。"
            ),
            HelpFaqItem(
                id = "ical",
                icon = Icons.Default.CalendarMonth,
                tint = CampusTeal,
                title = "如何訂閱學校行事曆（iCal / .ics）？",
                body = "1. 前往下方「課表行事曆」→「行事曆」分頁。\n" +
                    "2. 點擊訂閱管理並貼上學校提供的「.ics」、「https://」或「webcal://」網址。\n" +
                    "3. 支援同時訂閱多個行事曆並自訂名稱與顏色標籤。\n" +
                    "4. 若希望定期自動更新，可至「設定 → 通知提醒中心 → 學校行事曆通知與同步」開啟背景自動同步。"
            ),
            HelpFaqItem(
                id = "notif",
                icon = Icons.Default.NotificationsActive,
                tint = TcfshGoldAccent,
                title = "收不到晨間提醒或新成績通知怎麼辦？",
                body = "1. 先確認上方「系統通知權限」為已開啟狀態；若顯示未開啟，請點擊「開啟系統通知設定」手動允許。\n" +
                    "2. 若使用 Android 省電模式或廠商背景限制，可能延後 WorkManager 排程，建議將學伴設為「不受限制」的電池使用模式。\n" +
                    "3. 背景檢查新成績需已加密儲存學號與密碼，且於監測期限內才會執行；可至「系統運作與連線日誌」檢視實際執行紀錄。"
            ),
            HelpFaqItem(
                id = "login_captcha",
                icon = Icons.Default.NetworkCheck,
                tint = CampusSky,
                title = "登入失敗、驗證碼辨識錯誤或無法連線？",
                body = "1. 驗證碼 OCR 為輔助辨識，若字元重疊導致辨識錯誤，可點擊驗證碼圖片重新整理或手動輸入。\n" +
                    "2. 部分校務系統封鎖海外／雲端 IP，請確認手機使用台灣本地網路且未開啟境外 VPN。\n" +
                    "3. 切換學校或自訂端點後，可至「設定 → 校務連線與伺服器」執行「校務網路連線診斷」確認 DNS、TCP 與 HTTP 狀態。"
            ),
            HelpFaqItem(
                id = "security",
                icon = Icons.Default.Security,
                tint = ScorePassGreen,
                title = "帳密保存、生物辨識與流量防護說明",
                body = "• 帳密會於本機嘗試透過 Android Keystore AES-256 加密保存，不會上傳至任何第三方伺服器。\n" +
                    "• 預設僅在「前景手動操作」時連線校務系統；除非您主動開啟背景成績檢查或行事曆自動同步，否則 Traffic Guard 會攔截所有背景請求。\n" +
                    "• 可於「設定 → 帳號與安全驗證」調整生物辨識鎖定頻率，或直接更新加密密碼。"
            ),
            HelpFaqItem(
                id = "logout_vs_cache",
                icon = Icons.Default.DeleteOutline,
                tint = ScoreFailRed,
                title = "「清除本機快取」與「登出」有什麼差別？",
                body = "• 清除本機快取：只移除成績、課表、獎懲缺曠與報表快取，保留您的登入狀態、待辦清單與行事曆訂閱，適合資料顯示異常時重新同步。\n" +
                    "• 登出校務帳號：會清除加密儲存的帳密、Session/Cookies、所有校務快取並停用背景成績檢查，但仍保留待辦清單、行事曆訂閱與外觀／通知偏好。"
            )
        )
    }

    var expandedId by remember { mutableStateOf<String?>("widgets") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick readiness status card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "使用狀態快速檢查",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                ReadinessStatusRow(
                    label = "系統通知權限",
                    value = if (systemNotifEnabled) "已允許" else "未允許（可能收不到提醒）",
                    isOk = systemNotifEnabled
                )
                ReadinessStatusRow(
                    label = "校務憑證加密狀態",
                    value = if (uiState.hasSavedCredentials) "已就緒（${uiState.savedStudentId}）" else "尚未同步密碼",
                    isOk = uiState.hasSavedCredentials
                )
                ReadinessStatusRow(
                    label = "背景流量防護",
                    value = if (!uiState.isScoreNotificationEnabled && !uiState.calendarAutoSyncEnabled && !uiState.autoRefreshExpiredDataEnabled) {
                        "嚴格封鎖中"
                    } else {
                        "僅開放已授權通道"
                    },
                    isOk = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassOutlinedButton(
                        onClick = { openAppNotificationSettings(context) },
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("help_open_notif_settings_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("系統通知設定", fontSize = 12.sp)
                    }
                    GlassOutlinedButton(
                        onClick = onRunDiagnostics,
                        enabled = !uiState.isRunningDiagnostics,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("help_run_diagnostics_btn"),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (uiState.isRunningDiagnostics) "檢測中..." else "連線診斷", fontSize = 12.sp)
                    }
                }
            }
        }

        Text(
            text = "常見問題與功能教學",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        faqs.forEach { faq ->
            val isExpanded = expandedId == faq.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("help_faq_${faq.id}")
                    .clickable { expandedId = if (isExpanded) null else faq.id },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(faq.tint.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = faq.icon,
                                contentDescription = null,
                                tint = faq.tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = faq.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) "收合" else "展開",
                            tint = MaterialTheme.colorScheme.outline
                        )
                    }
                    AnimatedVisibility(visible = isExpanded) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = faq.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }
        }

        // Quick links
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassTonalButton(
                onClick = onOpenNotifications,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("通知設定", fontSize = 13.sp)
            }
            GlassTonalButton(
                onClick = onOpenReadme,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("完整 README", fontSize = 13.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ReadinessStatusRow(
    label: String,
    value: String,
    isOk: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (isOk) ScorePassGreen else TcfshGoldAccent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isOk) ScorePassGreen else TcfshGoldAccent
            )
        }
    }
}

internal fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
