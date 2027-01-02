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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExamItem
import com.example.data.model.SchoolDistributionSyncMode
import com.example.data.model.SemesterInfo
import com.example.data.model.SubjectRankDefaults
import com.example.ui.theme.TcfshGoldAccent
import com.example.ui.viewmodel.GroupDistributionExportUiState
import com.example.ui.viewmodel.SubjectRankUiState
import com.example.util.ExamReportRequestOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Official Settings Screen: Independent Sync Timing, Adjustable A0452R1 Format Options,
 * and On-Demand Single-Exam Subject Rank CSV Analysis.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubjectRankAnalysisLabSubScreen(
    semesters: List<SemesterInfo>,
    selectorState: GroupDistributionExportUiState,
    analysisState: SubjectRankUiState,
    onSelectSemester: (SemesterInfo) -> Unit,
    onSelectExam: (ExamItem) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSetSyncMode: (SchoolDistributionSyncMode) -> Unit,
    onUpdateOptions: (ExamReportRequestOptions) -> Unit,
    onResetOptions: () -> Unit,
    onAnalyzeSpecificExam: (SemesterInfo, ExamItem) -> Unit,
    onClearCache: () -> Unit,
    onDismissMessage: () -> Unit
) {
    val opts = analysisState.requestOptions
    var advancedExpanded by remember { mutableStateOf(false) }
    var semeMenuExpanded by remember { mutableStateOf(false) }
    var examMenuExpanded by remember { mutableStateOf(false) }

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
                color = TcfshGoldAccent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, TcfshGoldAccent.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EmojiEvents,
                        contentDescription = null,
                        tint = TcfshGoldAccent,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "期中考單科排名分析",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "從 A0452R1 期中考成績單 CSV 解析各科名次，並於單科詳情的統計指標中呈現。預設為僅手動分析，且使用「新格式、班級成績分析、原來班級、呈現單科排名」。",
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
                        TcfshGoldAccent.copy(alpha = 0.16f)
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
                            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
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
                        text = "此同步時機與「組距分析」完全分開；每次最多僅下載單一段考的成績單 CSV，絕不批次抓取所有歷史段考。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SchoolDistributionSyncMode.entries.forEach { mode ->
                        val selected = analysisState.syncMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                TcfshGoldAccent.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) TcfshGoldAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subject_rank_sync_mode_${mode.key}")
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

            // Section 2: Adjustable A0452R1 Format & Query Options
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "成績單格式與分析參數（A0452R1）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onResetOptions,
                            modifier = Modifier.testTag("reset_subject_rank_options_button")
                        ) {
                            Text("重設預設", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Format layout (opt)
                    Text(
                        text = "成績單版面（opt）",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("2" to "新格式（預設）", "1" to "舊格式", "4" to "英文格式").forEach { (code, label) ->
                            FilterChip(
                                selected = opts.opt == code,
                                onClick = { onUpdateOptions(opts.copy(opt = code)) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("subject_rank_opt_$code")
                            )
                        }
                    }

                    // Stat scope (stat)
                    Text(
                        text = "分析範圍（stat）",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1" to "班級成績分析（預設）", "2" to "類組成績分析", "4" to "班群成績分析").forEach { (code, label) ->
                            FilterChip(
                                selected = opts.stat == code,
                                onClick = { onUpdateOptions(opts.copy(stat = code)) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("subject_rank_stat_$code")
                            )
                        }
                    }

                    // Class type (clsType)
                    Text(
                        text = "班級種類（clsType）",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1" to "原來班級（預設）", "2" to "目前班級").forEach { (code, label) ->
                            FilterChip(
                                selected = opts.clsType == code,
                                onClick = { onUpdateOptions(opts.copy(clsType = code)) },
                                label = { Text(label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("subject_rank_clstype_$code")
                            )
                        }
                    }

                    AnimatedVisibility(visible = opts.clsType == "2") {
                        OutlinedTextField(
                            value = opts.nowSyse,
                            onValueChange = { onUpdateOptions(opts.copy(nowSyse = it)) },
                            label = { Text("目前班級學年期（nowSyse，選填）") },
                            placeholder = { Text("例如 1151") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Primary required toggle: chk3 (呈現單科排名)
                    RankOptionToggleRow(
                        title = "呈現單科排名（chk3）",
                        subtitle = "預設開啟，若關閉將導致 CSV 不包含名次欄",
                        checked = opts.chk3,
                        onCheckedChange = { onUpdateOptions(opts.copy(chk3 = it)) },
                        testTag = "subject_rank_chk3_switch"
                    )

                    // Expandable extra A0452R1 checkboxes (all default OFF)
                    TextButton(
                        onClick = { advancedExpanded = !advancedExpanded },
                        modifier = Modifier.testTag("subject_rank_advanced_toggle")
                    ) {
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (advancedExpanded) "收合其餘選用欄位" else "展開其餘選用欄位（預設全關）")
                    }

                    AnimatedVisibility(visible = advancedExpanded) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RankOptionToggleRow(
                                title = "呈現總排名（chk2）",
                                subtitle = "預設關閉",
                                checked = opts.chk2,
                                onCheckedChange = { onUpdateOptions(opts.copy(chk2 = it)) }
                            )
                            RankOptionToggleRow(
                                title = "呈現組距（chk1）",
                                subtitle = "預設關閉",
                                checked = opts.chk1,
                                onCheckedChange = { onUpdateOptions(opts.copy(chk1 = it)) }
                            )
                            RankOptionToggleRow(
                                title = "呈現年級排名（orderG）",
                                subtitle = "預設關閉",
                                checked = opts.orderG,
                                onCheckedChange = { onUpdateOptions(opts.copy(orderG = it)) }
                            )
                            RankOptionToggleRow(
                                title = "列印回條（rollBack）",
                                subtitle = "預設關閉",
                                checked = opts.rollBack,
                                onCheckedChange = { onUpdateOptions(opts.copy(rollBack = it)) }
                            )
                            RankOptionToggleRow(
                                title = "列印教務處戳章（headSign）",
                                subtitle = "預設關閉",
                                checked = opts.headSign,
                                onCheckedChange = { onUpdateOptions(opts.copy(headSign = it)) }
                            )
                            RankOptionToggleRow(
                                title = "列印導師姓名（empName）",
                                subtitle = "預設關閉",
                                checked = opts.empName,
                                onCheckedChange = { onUpdateOptions(opts.copy(empName = it)) }
                            )
                            RankOptionToggleRow(
                                title = "列印非學校型態學生（typeM）",
                                subtitle = "預設關閉",
                                checked = opts.typeM,
                                onCheckedChange = { onUpdateOptions(opts.copy(typeM = it)) }
                            )
                            OutlinedTextField(
                                value = opts.ord,
                                onValueChange = { onUpdateOptions(opts.copy(ord = it)) },
                                label = { Text("顯示前 N 名（ord，空白為全部）") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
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
                        text = "單獨分析指定段考單科排名",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "挑選特定學期與單一次段考立即下載解析 CSV 並寫入快取。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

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

                    val canAnalyze = !analysisState.isAnalyzing &&
                        selectorState.selectedSemester != null &&
                        selectorState.selectedExam != null

                    GlassButton(
                        onClick = {
                            val seme = selectorState.selectedSemester
                            val exam = selectorState.selectedExam
                            if (seme != null && exam != null) {
                                onAnalyzeSpecificExam(seme, exam)
                            }
                        },
                        enabled = canAnalyze,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("lab_analyze_specific_subject_rank_button")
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
                                imageVector = Icons.Outlined.EmojiEvents,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("分析指定段考單科排名")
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
                            text = "已快取的單科排名（${analysisState.cachedSnapshotCount} 筆）",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (analysisState.cachedSnapshotCount > 0) {
                            TextButton(
                                onClick = onClearCache,
                                modifier = Modifier.testTag("clear_subject_rank_cache_button")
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
                            text = "目前尚無快取的單科排名資料。",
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
                                        text = "${snap.statLabel}（${SubjectRankDefaults.resolveOptLabel(snap.optCode)}）· 共 ${snap.subjects.size} 科 · ${fmt.format(Date(snap.fetchedAtMillis))}",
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

@Composable
private fun RankOptionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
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
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}
