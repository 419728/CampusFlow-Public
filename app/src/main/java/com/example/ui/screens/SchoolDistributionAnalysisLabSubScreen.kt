package com.example.ui.screens

import com.example.ui.components.GlassButton

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExamItem
import com.example.data.model.ExamSchoolDistributionSnapshot
import com.example.data.model.SchoolDistributionSyncMode
import com.example.data.model.SemesterInfo
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.viewmodel.GroupDistributionExportUiState
import com.example.ui.viewmodel.SchoolDistributionUiState
import com.example.util.ExamDeptOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Official Settings Screen: Independent Sync Timing, Default Dept, and Single-Exam Analysis
 * for A0457R1 Midterm School/Group Score Distribution CSV Auto-Analysis.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolDistributionAnalysisLabSubScreen(
    semesters: List<SemesterInfo>,
    selectorState: GroupDistributionExportUiState,
    analysisState: SchoolDistributionUiState,
    onSelectSemester: (SemesterInfo) -> Unit,
    onSelectExam: (ExamItem) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSetSyncMode: (SchoolDistributionSyncMode) -> Unit,
    onSetDefaultDept: (String) -> Unit,
    onAnalyzeSpecificExam: (SemesterInfo, ExamItem, String) -> Unit,
    onClearCache: () -> Unit,
    onDismissMessage: () -> Unit
) {
    var defaultDeptMenuExpanded by remember { mutableStateOf(false) }
    var customDefaultDeptText by remember(analysisState.defaultDeptCode) {
        mutableStateOf(analysisState.defaultDeptCode)
    }
    var showCustomDeptRow by remember { mutableStateOf(false) }

    var semeMenuExpanded by remember { mutableStateOf(false) }
    var examMenuExpanded by remember { mutableStateOf(false) }
    var singleRunDeptCode by remember(analysisState.defaultDeptCode) {
        mutableStateOf(analysisState.defaultDeptCode)
    }
    var singleRunDeptMenuExpanded by remember { mutableStateOf(false) }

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
            // Intro Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TcfshBlueAccent.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, TcfshBlueAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Analytics,
                        contentDescription = null,
                        tint = TcfshBlueAccent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "期中考類組組距自動分析",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "從 A0457R1 報表解析各科「校／類組平均」與「11 區間校組距」，並呈現於各科成績卡片與單科詳情面板。為避免批次下載過多檔案，預設僅於此手動單次分析或依設定時機單筆同步。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Feedback Banner
            AnimatedVisibility(visible = analysisState.errorMessage != null || analysisState.statusMessage != null) {
                val isError = analysisState.errorMessage != null
                val msg = analysisState.errorMessage ?: analysisState.statusMessage.orEmpty()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isError) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                    } else {
                        TcfshBlueAccent.copy(alpha = 0.14f)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else TcfshBlueAccent,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissMessage) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "關閉提示",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Section 1: Independent Sync Timing Setting (3 modes, default MANUAL_ONLY)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "獨立同步時機設定",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "此設定獨立於一般成績同步，所有模式每次最多僅下載單一段考的 CSV，絕不批次抓取所有歷史段考。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SchoolDistributionSyncMode.entries.forEach { mode ->
                        val selected = analysisState.syncMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                TcfshBlueAccent.copy(alpha = 0.1f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) TcfshBlueAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("school_dist_sync_mode_${mode.key}")
                                .clickable { onSetSyncMode(mode) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSetSyncMode(mode) }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mode.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = mode.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Default Department / Group (dept)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "預設分析類組（dept）",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "預設為「0.不分類組」（全校同年級組距），亦可在段考頁分析時臨時切換其他類組。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    ExposedDropdownMenuBox(
                        expanded = defaultDeptMenuExpanded,
                        onExpandedChange = { defaultDeptMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = analysisState.defaultDeptLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("預設類組") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = defaultDeptMenuExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                .testTag("lab_default_dept_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = defaultDeptMenuExpanded,
                            onDismissRequest = { defaultDeptMenuExpanded = false }
                        ) {
                            ExamDeptOption.PRESET_OPTIONS.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        defaultDeptMenuExpanded = false
                                        showCustomDeptRow = false
                                        onSetDefaultDept(opt.code)
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("輸入自訂類組代碼…") },
                                onClick = {
                                    defaultDeptMenuExpanded = false
                                    showCustomDeptRow = true
                                }
                            )
                        }
                    }

                    AnimatedVisibility(visible = showCustomDeptRow) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customDefaultDeptText,
                                onValueChange = { customDefaultDeptText = it },
                                label = { Text("自訂 dept 代碼") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                onClick = {
                                    onSetDefaultDept(customDefaultDeptText.trim().ifEmpty { "0" })
                                    showCustomDeptRow = false
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("儲存")
                            }
                        }
                    }
                }
            }

            // Section 3: On-Demand Single Exam Analysis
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
                    Text(
                        text = "單獨分析指定段考",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "挑選特定學期與單一次段考立即解析並寫入快取，回到段考成績頁即可直接查看。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Semester picker
                    ExposedDropdownMenuBox(
                        expanded = semeMenuExpanded,
                        onExpandedChange = { semeMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectorState.selectedSemester?.displayName ?: "請選擇學年度學期",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("學年度與學期") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = semeMenuExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = semeMenuExpanded,
                            onDismissRequest = { semeMenuExpanded = false }
                        ) {
                            semesters.forEach { seme ->
                                DropdownMenuItem(
                                    text = { Text(seme.displayName) },
                                    onClick = {
                                        semeMenuExpanded = false
                                        onSelectSemester(seme)
                                    }
                                )
                            }
                        }
                    }

                    // Exam picker
                    ExposedDropdownMenuBox(
                        expanded = examMenuExpanded,
                        onExpandedChange = { examMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = when {
                                selectorState.isLoadingExams -> "載入段考項目中…"
                                selectorState.selectedExam != null -> selectorState.selectedExam.examName
                                else -> "請選擇段考分項"
                            },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("段考項目") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = examMenuExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = examMenuExpanded,
                            onDismissRequest = { examMenuExpanded = false }
                        ) {
                            selectorState.availableExams.forEach { exam ->
                                DropdownMenuItem(
                                    text = { Text(exam.examName) },
                                    onClick = {
                                        examMenuExpanded = false
                                        onSelectExam(exam)
                                    }
                                )
                            }
                        }
                    }

                    // Single-run Dept picker
                    ExposedDropdownMenuBox(
                        expanded = singleRunDeptMenuExpanded,
                        onExpandedChange = { singleRunDeptMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = ExamSchoolDistributionSnapshot.resolveDeptLabel(singleRunDeptCode),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("本次分析類組") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = singleRunDeptMenuExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = singleRunDeptMenuExpanded,
                            onDismissRequest = { singleRunDeptMenuExpanded = false }
                        ) {
                            ExamDeptOption.PRESET_OPTIONS.forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text(opt.label) },
                                    onClick = {
                                        singleRunDeptMenuExpanded = false
                                        singleRunDeptCode = opt.code
                                    }
                                )
                            }
                        }
                    }

                    val canAnalyze = !analysisState.isAnalyzing &&
                        selectorState.selectedSemester != null &&
                        selectorState.selectedExam != null

                    GlassButton(
                        onClick = {
                            val seme = selectorState.selectedSemester
                            val exam = selectorState.selectedExam
                            if (seme != null && exam != null) {
                                onAnalyzeSpecificExam(seme, exam, singleRunDeptCode)
                            }
                        },
                        enabled = canAnalyze,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("lab_analyze_specific_exam_button")
                    ) {
                        if (analysisState.isAnalyzing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("正在分析 ${analysisState.analyzingExamLabel.orEmpty()}…")
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoGraph,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("分析指定段考組距")
                        }
                    }
                }
            }

            // Section 4: Cached Snapshots Summary & Clear
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已快取的段考組距（${analysisState.cachedSnapshotCount} 筆）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (analysisState.cachedSnapshotCount > 0) {
                            TextButton(
                                onClick = onClearCache,
                                modifier = Modifier.testTag("clear_school_dist_cache_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("清除全部")
                            }
                        }
                    }

                    if (analysisState.cachedSnapshots.isEmpty()) {
                        Text(
                            text = "目前尚無快取的組距分析資料。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val fmt = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN) }
                        analysisState.cachedSnapshots.forEach { snap ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "${snap.syear}學年第${snap.seme}學期 · ${snap.examName}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${snap.deptLabel} · 共 ${snap.subjects.size} 科 · ${fmt.format(Date(snap.fetchedAtMillis))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
