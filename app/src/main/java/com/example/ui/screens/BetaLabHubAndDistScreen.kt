package com.example.ui.screens

import com.example.ui.components.GlassButton

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExamItem
import com.example.data.model.SemesterInfo
import com.example.ui.theme.ScoreFailRed
import com.example.ui.theme.ScorePassGreen
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.viewmodel.GroupDistributionExportUiState
import com.example.util.ExamDeptOption
import com.example.util.ExamReportExporter
import com.example.util.ExamReportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Scores & Reports Settings Hub (成績與報表設定):
 * Houses live score weighting preference, promoted exam analytics timing/parameters,
 * and official report export tools.
 */
@Composable
fun ScoresReportsHubSubScreen(
    liveScoreUseWeighted: Boolean,
    onToggleLiveScoreWeighted: (Boolean) -> Unit,
    schoolDistSyncModeTitle: String,
    schoolDistDeptLabel: String,
    subjectRankSyncModeTitle: String,
    subjectRankStatLabel: String,
    onOpenExamReportTool: () -> Unit,
    onOpenGroupDistributionTool: () -> Unit,
    onOpenSchoolDistAnalysisTool: () -> Unit = {},
    onOpenSubjectRankAnalysisTool: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "即時成績計算",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Live Preliminary Exam Score Weighted Calculation Switch
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(com.example.ui.theme.TcfshBlueAccent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Calculate,
                            contentDescription = null,
                            tint = com.example.ui.theme.TcfshBlueAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "即時成績計算（學分加權）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (liveScoreUseWeighted) {
                                "段考未結算時先以學分加權估算總分與平均"
                            } else {
                                "段考未結算時以各科算術加總與平均估算"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = liveScoreUseWeighted,
                        onCheckedChange = onToggleLiveScoreWeighted,
                        modifier = Modifier.testTag("setting_live_score_weighted_switch")
                    )
                }
            }

            Text(
                text = "段考深度分析設定",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ScoresReportToolCard(
                icon = Icons.Default.Analytics,
                iconTint = com.example.ui.theme.TcfshBlueAccent,
                title = "期中考組距自動分析",
                apiBadge = "A0457R1 CSV",
                subtitle = "目前設定：$schoolDistSyncModeTitle · 類組 $schoolDistDeptLabel\n點擊調整同步時機、預設類組或執行單次分析。",
                testTag = "scores_reports_school_dist",
                onClick = onOpenSchoolDistAnalysisTool
            )

            ScoresReportToolCard(
                icon = Icons.Default.EmojiEvents,
                iconTint = TcfshGoldAccent,
                title = "期中考單科排名分析",
                apiBadge = "A0452R1 CSV",
                subtitle = "目前設定：$subjectRankSyncModeTitle · $subjectRankStatLabel\n點擊調整同步時機、成績單欄位或執行單次分析。",
                testTag = "scores_reports_subject_rank",
                onClick = onOpenSubjectRankAnalysisTool
            )

            Text(
                text = "成績單與組距報表匯出",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ScoresReportToolCard(
                icon = Icons.Default.Description,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "期中考成績通知單匯出",
                apiBadge = "A0452R1",
                subtitle = "預設匯出 PDF（新格式、班級分析、原來班級、含排名／組距／單科排名），並支援 7 種官方格式與進階微調。",
                testTag = "scores_reports_exam_report",
                onClick = onOpenExamReportTool
            )

            ScoresReportToolCard(
                icon = Icons.Default.BarChart,
                iconTint = ScorePassGreen,
                title = "期中考類組組距一覽表",
                apiBadge = "A0457R1",
                subtitle = "依學年期、考試分項與類組（dept）下載段考類組組距一覽表。",
                testTag = "scores_reports_group_dist",
                onClick = onOpenGroupDistributionTool
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ScoresReportToolCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    apiBadge: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = apiBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "開啟 $title",
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/**
 * Experimental Tool 2: Midterm Group Distribution Sheet Export (`A0457R1.action`).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GroupDistributionLabSubScreen(
    semesters: List<SemesterInfo>,
    distState: GroupDistributionExportUiState,
    onSelectSemester: (SemesterInfo) -> Unit,
    onSelectExam: (ExamItem) -> Unit,
    onSelectDept: (String) -> Unit,
    onToggleCustomDept: (Boolean) -> Unit,
    onUpdateCustomDept: (String) -> Unit,
    onSelectOptionalFormat: (ExamReportFormat?) -> Unit,
    onUpdateCustomFormat: (String) -> Unit,
    onExportReport: () -> Unit,
    onClearTempCache: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    var semesterDropdownExpanded by remember { mutableStateOf(false) }
    var examDropdownExpanded by remember { mutableStateOf(false) }
    var deptDropdownExpanded by remember { mutableStateOf(false) }
    var pendingSaveFilePath by remember { mutableStateOf<String?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        val uri = activityResult.data?.data
        val srcPath = pendingSaveFilePath
        pendingSaveFilePath = null
        if (activityResult.resultCode != Activity.RESULT_OK || uri == null || srcPath == null) {
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch {
            val savedOk = withContext(Dispatchers.IO) {
                runCatching {
                    val srcFile = File(srcPath)
                    if (!srcFile.exists()) return@runCatching false
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        srcFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    } != null
                }.getOrDefault(false)
            }
            Toast.makeText(
                context,
                if (savedOk) "組距報表檔案已另存成功" else "另存失敗：暫存檔案已失效或無法寫入",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Info Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ScorePassGreen.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, ScorePassGreen.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = null,
                        tint = ScorePassGreen,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "列印期中考類組組距一覽表（A0457R1.action）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "送出 syse、item、dept 與 session_key 下載全校或各類組的段考組距一覽表。預設不傳送 format 參數以比照網頁原始表單，亦可依需求加選特定輸出格式。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Step 1: Semester & Exam selector card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Assignment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "1. 選擇學年期與考試分項",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    ExposedDropdownMenuBox(
                        expanded = semesterDropdownExpanded,
                        onExpandedChange = {
                            if (semesters.isNotEmpty()) {
                                semesterDropdownExpanded = !semesterDropdownExpanded
                            }
                        }
                    ) {
                        val semLabel = distState.selectedSemester?.let {
                            "${it.syear} 學年度 第 ${it.seme} 學期（syse=${it.syear}${it.seme}）"
                        } ?: if (semesters.isEmpty()) "尚無學期資料（請先同步成績）" else "請選擇學期"

                        OutlinedTextField(
                            value = semLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("學年度學期（syse）") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = semesterDropdownExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .testTag("dist_semester_selector"),
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = semesterDropdownExpanded,
                            onDismissRequest = { semesterDropdownExpanded = false }
                        ) {
                            semesters.forEach { sem ->
                                DropdownMenuItem(
                                    text = { Text("${sem.syear} 學年度 第 ${sem.seme} 學期") },
                                    onClick = {
                                        semesterDropdownExpanded = false
                                        onSelectSemester(sem)
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = examDropdownExpanded,
                        onExpandedChange = {
                            if (!distState.isLoadingExams && distState.availableExams.isNotEmpty()) {
                                examDropdownExpanded = !examDropdownExpanded
                            }
                        }
                    ) {
                        val examLabel = when {
                            distState.isLoadingExams -> "正在載入考試清單…"
                            distState.selectedExam != null ->
                                "${distState.selectedExam.examName} (item=${distState.selectedExam.itemId})"
                            distState.availableExams.isEmpty() -> "此學期尚無可匯出的考試"
                            else -> "請選擇考試"
                        }

                        OutlinedTextField(
                            value = examLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("考試分項（item）") },
                            trailingIcon = {
                                if (distState.isLoadingExams) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = examDropdownExpanded)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .testTag("dist_exam_selector"),
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = examDropdownExpanded,
                            onDismissRequest = { examDropdownExpanded = false }
                        ) {
                            distState.availableExams.forEach { exam ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = exam.examName,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "item: ${exam.itemId}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = {
                                        examDropdownExpanded = false
                                        onSelectExam(exam)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Department / Group (dept) selector card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "2. 選擇類組（dept）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    ExposedDropdownMenuBox(
                        expanded = deptDropdownExpanded,
                        onExpandedChange = { deptDropdownExpanded = !deptDropdownExpanded }
                    ) {
                        val selectedDeptLabel = ExamDeptOption.PRESET_OPTIONS
                            .firstOrNull { it.code == distState.selectedDeptCode }
                            ?.let { "${it.label} (dept=${it.code})" }
                            ?: "dept=${distState.selectedDeptCode}"

                        OutlinedTextField(
                            value = selectedDeptLabel,
                            onValueChange = {},
                            readOnly = true,
                            enabled = !distState.useCustomDept,
                            label = { Text("預設類組清單") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = deptDropdownExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .testTag("dist_dept_selector"),
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = deptDropdownExpanded,
                            onDismissRequest = { deptDropdownExpanded = false }
                        ) {
                            ExamDeptOption.PRESET_OPTIONS.forEach { dept ->
                                DropdownMenuItem(
                                    text = { Text("${dept.label} (value=${dept.code})") },
                                    onClick = {
                                        deptDropdownExpanded = false
                                        onSelectDept(dept.code)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "改用手動輸入類組代碼",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = "若他校類組代碼不同，可開啟此選項自行指定 dept 值",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = distState.useCustomDept,
                            onCheckedChange = onToggleCustomDept,
                            modifier = Modifier.testTag("dist_custom_dept_switch")
                        )
                    }

                    AnimatedVisibility(visible = distState.useCustomDept) {
                        OutlinedTextField(
                            value = distState.customDeptText,
                            onValueChange = onUpdateCustomDept,
                            label = { Text("自訂 dept 代碼") },
                            placeholder = { Text("例如 0、1、16") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dist_custom_dept_input")
                        )
                    }
                }
            }

            // Step 3: Optional format parameter card (default omits format)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "3. 可選輸出格式參數（選填）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Text(
                        text = "原始 HTML 未包含 format 欄位；預設「不傳 format」完全比照網頁行為，您也可以點選下方格式測試伺服器是否接受指定輸出。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val isDefaultSelected = distState.optionalFormat == null
                        FilterChip(
                            selected = isDefaultSelected,
                            onClick = { onSelectOptionalFormat(null) },
                            label = {
                                Text(
                                    text = "預設（不傳 format）",
                                    fontWeight = if (isDefaultSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = if (isDefaultSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dist_format_chip_default")
                        )

                        val optionalFormats = ExamReportFormat.PRESET_FORMATS + ExamReportFormat.CUSTOM
                        optionalFormats.forEach { fmt ->
                            val isSelected = distState.optionalFormat == fmt
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectOptionalFormat(fmt) },
                                label = {
                                    Text(
                                        text = fmt.label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("dist_format_chip_${fmt.name.lowercase()}")
                            )
                        }
                    }

                    AnimatedVisibility(visible = distState.optionalFormat == ExamReportFormat.CUSTOM) {
                        OutlinedTextField(
                            value = distState.customFormatText,
                            onValueChange = onUpdateCustomFormat,
                            label = { Text("自訂 format 參數值") },
                            placeholder = { Text("例如 XLSX、ODT、TXT") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dist_custom_format_input")
                        )
                    }
                }
            }

            // Primary Export CTA Button
            val canExport = !distState.isExporting &&
                distState.selectedSemester != null &&
                distState.selectedExam != null &&
                distState.effectiveDeptCode.isNotBlank() &&
                (distState.optionalFormat != ExamReportFormat.CUSTOM || distState.customFormatText.isNotBlank())

            GlassButton(
                onClick = onExportReport,
                enabled = canExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_group_dist_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (distState.isExporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("正在下載組距一覽表…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    val fmtSuffix = distState.effectiveOptionalFormatCode?.let { " · $it" } ?: ""
                    Text("下載段考組距一覽表（dept=${distState.effectiveDeptCode}$fmtSuffix）", fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                }
            }

            // Error & Status banners
            distState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ScoreFailRed.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, ScoreFailRed.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = ScoreFailRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = ScoreFailRed
                        )
                    }
                }
            }

            distState.statusMessage?.let { status ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ScorePassGreen.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, ScorePassGreen.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircleOutline,
                            contentDescription = null,
                            tint = ScorePassGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Shared Export Result Summary, Actions & Live Text Preview
            distState.lastResult?.let { result ->
                ExportReportResultCard(
                    result = result,
                    onSaveAsClick = {
                        val file = File(result.filePath)
                        if (!file.exists()) {
                            Toast.makeText(context, "暫存檔案不存在，請重新下載", Toast.LENGTH_SHORT).show()
                        } else {
                            pendingSaveFilePath = result.filePath
                            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = result.mimeType.ifBlank { "*/*" }
                                putExtra(Intent.EXTRA_TITLE, result.suggestedFileName)
                            }
                            runCatching {
                                saveDocumentLauncher.launch(intent)
                            }.onFailure {
                                pendingSaveFilePath = null
                                Toast.makeText(context, "系統無法開啟檔案儲存器", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onShareClick = {
                        val file = File(result.filePath)
                        if (!file.exists()) {
                            Toast.makeText(context, "暫存檔案不存在，請重新下載", Toast.LENGTH_SHORT).show()
                        } else {
                            runCatching {
                                val shareIntent = ExamReportExporter.createShareIntent(
                                    context = context,
                                    file = file,
                                    mimeType = result.mimeType
                                )
                                context.startActivity(Intent.createChooser(shareIntent, "分享組距報表檔案"))
                            }.onFailure {
                                Toast.makeText(context, "無法開啟系統分享選單：${it.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onClearCacheClick = onClearTempCache,
                    onCopyTextClick = {
                        coroutineScope.launch {
                            val textToCopy = withContext(Dispatchers.IO) {
                                val file = File(result.filePath)
                                if (result.isPreviewTruncated && file.exists()) {
                                    runCatching {
                                        ExamReportExporter.decodeTextBestEffort(file.readBytes())
                                    }.getOrDefault(result.textPreview)
                                } else {
                                    result.textPreview
                                }
                            }
                            clipboardManager.setText(AnnotatedString(textToCopy))
                            Toast.makeText(context, "已複製文字內容至剪貼簿", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
