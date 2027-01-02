package com.example.ui.screens

import com.example.ui.components.GlassOutlinedButton
import com.example.ui.components.GlassButton

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.viewmodel.ExamReportExportUiState
import com.example.util.AppUpdateManager
import com.example.util.ExamReportExportResult
import com.example.util.ExamReportExporter
import com.example.util.ExamReportFormat
import com.example.util.ExamReportRequestOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExperimentalLabsSubScreen(
    semesters: List<SemesterInfo>,
    exportState: ExamReportExportUiState,
    onSelectSemester: (SemesterInfo) -> Unit,
    onSelectExam: (ExamItem) -> Unit,
    onSelectFormat: (ExamReportFormat) -> Unit,
    onUpdateCustomFormat: (String) -> Unit,
    onUpdateOptions: (ExamReportRequestOptions) -> Unit,
    onResetOptions: () -> Unit,
    onExportReport: () -> Unit,
    onClearTempCache: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()

    var semesterDropdownExpanded by remember { mutableStateOf(false) }
    var examDropdownExpanded by remember { mutableStateOf(false) }
    var showAdvancedOptions by remember { mutableStateOf(false) }
    var pendingSaveFilePath by remember { mutableStateOf<String?>(null) }

    // Zero-permission Storage Access Framework (SAF) "Save As" launcher supporting dynamic MIME types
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
                if (savedOk) "成績單檔案已另存成功" else "另存失敗：暫存檔案已失效或無法寫入",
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
            // Feature intro banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "期中考成績通知單匯出（A0452R1.action）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "預設使用 PDF、新格式、班級成績分析、原來班級並勾選排名／組距／單科排名，亦支援切換 7 種官方格式與進階欄位微調。檔案僅暫存於本機快取，登出時自動清除。",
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
                            text = "1. 選擇學期與考試分項",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    // Semester dropdown
                    ExposedDropdownMenuBox(
                        expanded = semesterDropdownExpanded,
                        onExpandedChange = {
                            if (semesters.isNotEmpty()) {
                                semesterDropdownExpanded = !semesterDropdownExpanded
                            }
                        }
                    ) {
                        val semLabel = exportState.selectedSemester?.let {
                            "${it.syear} 學年度 第 ${it.seme} 學期（syse=${it.syear}${it.seme}）"
                        } ?: if (semesters.isEmpty()) "尚無學期資料（請先同步成績）" else "請選擇學期"

                        OutlinedTextField(
                            value = semLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("學年度學期") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = semesterDropdownExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .testTag("report_semester_selector"),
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

                    // Exam dropdown
                    ExposedDropdownMenuBox(
                        expanded = examDropdownExpanded,
                        onExpandedChange = {
                            if (!exportState.isLoadingExams && exportState.availableExams.isNotEmpty()) {
                                examDropdownExpanded = !examDropdownExpanded
                            }
                        }
                    ) {
                        val examLabel = when {
                            exportState.isLoadingExams -> "正在載入考試清單…"
                            exportState.selectedExam != null ->
                                "${exportState.selectedExam.examName} (item=${exportState.selectedExam.itemId})"
                            exportState.availableExams.isEmpty() -> "此學期尚無可匯出的考試"
                            else -> "請選擇考試"
                        }

                        OutlinedTextField(
                            value = examLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("考試分項（item）") },
                            trailingIcon = {
                                if (exportState.isLoadingExams) {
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
                                .testTag("report_exam_selector"),
                            singleLine = true
                        )
                        ExposedDropdownMenu(
                            expanded = examDropdownExpanded,
                            onDismissRequest = { examDropdownExpanded = false }
                        ) {
                            exportState.availableExams.forEach { exam ->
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

            // Step 2: Export Format selector card (All 7 official formats + Custom)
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
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "2. 選擇輸出格式（format）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val allFormats = ExamReportFormat.PRESET_FORMATS + ExamReportFormat.CUSTOM
                        allFormats.forEach { fmt ->
                            val isSelected = exportState.selectedFormat == fmt
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectFormat(fmt) },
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
                                    .testTag("report_format_chip_${fmt.name.lowercase()}")
                            )
                        }
                    }

                    AnimatedVisibility(visible = exportState.selectedFormat == ExamReportFormat.CUSTOM) {
                        OutlinedTextField(
                            value = exportState.customFormatText,
                            onValueChange = onUpdateCustomFormat,
                            label = { Text("自訂 format 參數值") },
                            placeholder = { Text("例如 XLSX、ODT、TXT") },
                            supportingText = {
                                Text("將原樣傳送至 A0452R1.action 的 format 欄位以測試校務系統支援度")
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("report_custom_format_input")
                        )
                    }
                }
            }

            // Step 3: Collapsible Advanced A0452R1 Parameters card
            val opts = exportState.options
            val activeSummary = remember(opts) {
                val optLabel = when (opts.opt) {
                    "2" -> "新格式"
                    "4" -> "英文格式"
                    else -> "舊格式"
                }
                val statLabel = when (opts.stat) {
                    "2" -> "類組分析"
                    "4" -> "班群分析"
                    else -> "班級分析"
                }
                val toggles = buildList {
                    if (opts.chk2) add("排名")
                    if (opts.chk1) add("組距")
                    if (opts.chk3) add("單科排名")
                    if (opts.orderG) add("年級排名")
                }.joinToString("/").ifEmpty { "無額外統計" }
                "$optLabel · $statLabel · $toggles"
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { showAdvancedOptions = !showAdvancedOptions }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .testTag("report_advanced_params_toggle"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "進階報表參數（A0452R1.action）",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = activeSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (showAdvancedOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (showAdvancedOptions) "收合進階參數" else "展開進階參數"
                        )
                    }

                    AnimatedVisibility(visible = showAdvancedOptions) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider()

                            // Group A: Layout & Analysis Dimensions
                            Text(
                                text = "報表版型與分析維度",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )

                            OptionChipSelectorRow(
                                label = "報表格式（opt）",
                                options = listOf(
                                    "1" to "舊格式",
                                    "2" to "新格式",
                                    "4" to "英文格式"
                                ),
                                selectedValue = opts.opt,
                                tagPrefix = "param_opt",
                                onSelect = { onUpdateOptions(opts.copy(opt = it)) }
                            )

                            OptionChipSelectorRow(
                                label = "成績分析類型（stat）",
                                options = listOf(
                                    "1" to "班級成績分析",
                                    "2" to "類組成績分析",
                                    "4" to "班群成績分析"
                                ),
                                selectedValue = opts.stat,
                                tagPrefix = "param_stat",
                                onSelect = { onUpdateOptions(opts.copy(stat = it)) }
                            )

                            OptionChipSelectorRow(
                                label = "班級種類（clsType）",
                                options = listOf(
                                    "1" to "原來班級",
                                    "2" to "目前班級"
                                ),
                                selectedValue = opts.clsType,
                                tagPrefix = "param_clstype",
                                onSelect = {
                                    onUpdateOptions(
                                        opts.copy(
                                            clsType = it,
                                            nowSyse = if (it == "1") "" else opts.nowSyse
                                        )
                                    )
                                }
                            )

                            AnimatedVisibility(visible = opts.clsType == "2") {
                                OutlinedTextField(
                                    value = opts.nowSyse,
                                    onValueChange = { onUpdateOptions(opts.copy(nowSyse = it.take(4))) },
                                    label = { Text("目前班級學年期（nowSyse）") },
                                    placeholder = { Text("例如 1151") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("param_now_syse_input")
                                )
                            }

                            HorizontalDivider()

                            // Group B: Ranking & Score Distribution Controls
                            Text(
                                text = "統計與排名欄位",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AdvancedParamSwitchRow(
                                    title = "呈現排名（chk2）",
                                    subtitle = "對應 chk2=on（預設開啟）",
                                    checked = opts.chk2,
                                    testTag = "param_chk2_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(chk2 = it)) }
                                )
                                AdvancedParamSwitchRow(
                                    title = "呈現組距（chk1）",
                                    subtitle = "對應 chk1=on（預設開啟）",
                                    checked = opts.chk1,
                                    testTag = "param_chk1_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(chk1 = it)) }
                                )
                                AdvancedParamSwitchRow(
                                    title = "呈現單科排名（chk3）",
                                    subtitle = "對應 chk3=on（預設開啟）",
                                    checked = opts.chk3,
                                    testTag = "param_chk3_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(chk3 = it)) }
                                )
                                AdvancedParamSwitchRow(
                                    title = "年級排名（orderG）",
                                    subtitle = "對應 orderG=Y（預設關閉）",
                                    checked = opts.orderG,
                                    testTag = "param_order_g_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(orderG = it)) }
                                )
                            }

                            OutlinedTextField(
                                value = opts.ord,
                                onValueChange = { onUpdateOptions(opts.copy(ord = it.filter { ch -> ch.isDigit() }.take(3))) },
                                label = { Text("顯示前 N 名（ord，可留空）") },
                                placeholder = { Text("空白表顯示所有名次，0 表示不呈現") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("param_ord_input")
                            )

                            HorizontalDivider()

                            // Group C: Print Extras
                            Text(
                                text = "列印附加項目",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AdvancedParamSwitchRow(
                                    title = "列印回條（rollBack）",
                                    subtitle = "對應 rollBack=true（預設關閉）",
                                    checked = opts.rollBack,
                                    testTag = "param_rollback_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(rollBack = it)) }
                                )
                                AdvancedParamSwitchRow(
                                    title = "列印教務處戳章（headSign）",
                                    subtitle = "對應 headSign=true（預設關閉）",
                                    checked = opts.headSign,
                                    testTag = "param_head_sign_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(headSign = it)) }
                                )
                                AdvancedParamSwitchRow(
                                    title = "列印導師姓名（empName）",
                                    subtitle = "對應 empName=true（預設關閉）",
                                    checked = opts.empName,
                                    testTag = "param_emp_name_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(empName = it)) }
                                )
                                AdvancedParamSwitchRow(
                                    title = "列印非學校型態學生（typeM）",
                                    subtitle = "對應 typeM=true（預設關閉）",
                                    checked = opts.typeM,
                                    testTag = "param_type_m_switch",
                                    onCheckedChange = { onUpdateOptions(opts.copy(typeM = it)) }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = onResetOptions,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("reset_report_options_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestartAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("重設預設參數")
                                }
                            }
                        }
                    }
                }
            }

            // Primary Export CTA Button
            val canExport = !exportState.isExporting &&
                exportState.selectedSemester != null &&
                exportState.selectedExam != null &&
                exportState.effectiveFormatCode.isNotBlank()

            GlassButton(
                onClick = onExportReport,
                enabled = canExport,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("export_exam_report_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (exportState.isExporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("正在匯出成績單…", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    val fmtBadge = exportState.effectiveFormatCode.ifBlank { "自訂" }
                    Text("開始匯出成績單（$fmtBadge）", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }

            // Status / Error feedback banners
            exportState.errorMessage?.let { err ->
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

            exportState.statusMessage?.let { status ->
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

            // Export Result Summary & Live Text Preview
            exportState.lastResult?.let { result ->
                ExportReportResultCard(
                    result = result,
                    onSaveAsClick = {
                        val file = File(result.filePath)
                        if (!file.exists()) {
                            Toast.makeText(context, "暫存檔案不存在，請重新匯出", Toast.LENGTH_SHORT).show()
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
                            Toast.makeText(context, "暫存檔案不存在，請重新匯出", Toast.LENGTH_SHORT).show()
                        } else {
                            runCatching {
                                val shareIntent = ExamReportExporter.createShareIntent(
                                    context = context,
                                    file = file,
                                    mimeType = result.mimeType
                                )
                                context.startActivity(Intent.createChooser(shareIntent, "分享成績單檔案"))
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionChipSelectorRow(
    label: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    tagPrefix: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            options.forEach { (value, title) ->
                val selected = selectedValue == value
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(value) },
                    label = {
                        Text(
                            text = title,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("${tagPrefix}_$value")
                )
            }
        }
    }
}

@Composable
private fun AdvancedParamSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
internal fun ExportReportResultCard(
    result: ExamReportExportResult,
    onSaveAsClick: () -> Unit,
    onShareClick: () -> Unit,
    onClearCacheClick: () -> Unit,
    onCopyTextClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_export_result_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.InsertDriveFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "匯出結果摘要",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = result.suggestedFileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Metadata grid
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetadataLine("偵測檔案類型", result.detectedKindLabel)
                    MetadataLine("請求格式 / HTTP", "${result.requestedFormat} · HTTP ${result.httpCode}")
                    MetadataLine("檔案大小", AppUpdateManager.formatFileSize(result.sizeBytes))
                    MetadataLine("伺服器 MIME", result.serverContentType)
                }
            }

            // Warning banner (e.g. HTML login page or format mismatch)
            result.warningMessage?.let { warn ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TcfshGoldAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, TcfshGoldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = TcfshGoldAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = warn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Primary file actions: Save As (SAF) + Share (FileProvider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassButton(
                    onClick = onSaveAsClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("save_report_saf_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SaveAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("另存新檔", fontWeight = FontWeight.Bold)
                }

                GlassOutlinedButton(
                    onClick = onShareClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_report_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("分享檔案", fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onClearCacheClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("clear_report_temp_button"),
                    colors = ButtonDefaults.textButtonColors(contentColor = ScoreFailRed)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("清除本機暫存")
                }
            }

            // Live Text Preview for text-like responses (CSV, XML, HTML, RTF, etc.)
            if (result.isTextPreviewable) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "文字內容即時預覽",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onCopyTextClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("copy_report_preview_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("複製內容")
                    }
                }

                if (result.isPreviewTruncated) {
                    Text(
                        text = "為保持流暢僅預覽前 16,000 字元；點擊「另存新檔」、「分享檔案」或「複製內容」可取得完整資料。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 320.dp)
                        .testTag("report_text_preview_box")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .horizontalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        SelectionContainer {
                            Text(
                                text = result.textPreview,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
