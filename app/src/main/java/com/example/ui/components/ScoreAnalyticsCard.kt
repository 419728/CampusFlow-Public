package com.example.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AnalyticsMetricType
import com.example.data.model.ExamTrendPoint
import com.example.data.model.SubjectTrendData
import com.example.ui.theme.*

@Composable
fun ScoreAnalyticsCard(
    trendList: List<SubjectTrendData>,
    title: String = "成績數據成長曲線分析",
    subtitle: String = "依歷史快取即時計算 · 零流量消耗",
    modifier: Modifier = Modifier
) {
    if (trendList.isEmpty()) {
        return
    }

    var isExpanded by remember { mutableStateOf(false) }
    var selectedSubjectName by remember(trendList) {
        mutableStateOf(trendList.firstOrNull()?.subjectName ?: "")
    }
    var selectedMetric by remember { mutableStateOf(AnalyticsMetricType.SCORE) }
    var selectedPointIndex by remember { mutableStateOf<Int?>(null) }

    val activeSubjectData = remember(selectedSubjectName, trendList) {
        trendList.find { it.subjectName == selectedSubjectName } ?: trendList.firstOrNull()
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Header: Click to expand / collapse
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = "共${trendList.size}科",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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

                IconButton(onClick = { isExpanded = !isExpanded }) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "折疊" else "展開分析圖表",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // 1. Subject Selector Chips (Horizontal Scroll)
                    Text(
                        text = "選擇檢視科目：",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        trendList.forEach { subj ->
                            val isSelected = subj.subjectName == selectedSubjectName
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedSubjectName = subj.subjectName
                                    selectedPointIndex = null
                                },
                                label = {
                                    Text(
                                        text = subj.subjectName,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                                } else null
                            )
                        }
                    }

                    // 2. Metric Mode Selector (Score, Class Rank, Group/All Rank)
                    Text(
                        text = "成長維度指標：",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalyticsMetricType.values().forEach { metric ->
                            val isSelected = selectedMetric == metric
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        selectedMetric = metric
                                        selectedPointIndex = null
                                    }
                            ) {
                                Text(
                                    text = metric.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // 3. Stats Overview Badges
                    if (activeSubjectData != null) {
                        SummaryBadgesRow(activeSubjectData, selectedMetric)
                    }

                    // 4. Interactive Chart Canvas
                    if (activeSubjectData != null && activeSubjectData.points.isNotEmpty()) {
                        InteractiveGrowthChart(
                            subjectData = activeSubjectData,
                            metric = selectedMetric,
                            selectedIndex = selectedPointIndex,
                            onPointSelected = { selectedPointIndex = it }
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "此科目尚無足夠之歷史快取記錄",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Embedded Subject Growth Analytics component shown inside SubjectDetailBottomSheet.
 * Aggregates strictly from local cache with zero network traffic:
 * - Exact subject name matching only.
 * - Strict separation between 「平時成績」 and regular exam items.
 * - Supports toggling between Semester Grades & Regular Exam trends on SemesterGradesScreen.
 * - Explicitly attributes every data point to its source semester & exam.
 */
@Composable
fun SubjectDetailTrendSection(
    subjectName: String,
    examTrend: SubjectTrendData?,
    semesterTrend: SubjectTrendData?,
    isFromSemesterScreen: Boolean,
    isDailyGradeExam: Boolean,
    modifier: Modifier = Modifier
) {
    // On SemesterGradesScreen, default to showing歷年學期總評 and allow switching to歷年段考走勢
    var showSemesterMode by remember(subjectName, isFromSemesterScreen) {
        mutableStateOf(isFromSemesterScreen)
    }
    var selectedMetric by remember(subjectName) { mutableStateOf(AnalyticsMetricType.SCORE) }
    var selectedPointIndex by remember(subjectName, showSemesterMode) { mutableStateOf<Int?>(null) }

    val activeTrend = if (isFromSemesterScreen) {
        if (showSemesterMode) semesterTrend else examTrend
    } else {
        examTrend
    }

    val sectionTitle = when {
        isFromSemesterScreen && showSemesterMode -> "跨學期學期總評成長分析"
        isFromSemesterScreen && !showSemesterMode -> "跨學期段考走勢對照（不含平時）"
        isDailyGradeExam -> "跨學期「平時成績」成長分析"
        else -> "跨學期段考成長分析（不含平時）"
    }

    val scopeDescription = when {
        isFromSemesterScreen && showSemesterMode -> "依各學期總評快取計算 · 完全同名科目「$subjectName」"
        isFromSemesterScreen && !showSemesterMode -> "僅採計各學期定期段考（已排除平時成績） · 完全同名「$subjectName」"
        isDailyGradeExam -> "僅採計各學期「平時成績」項目 · 已與定期段考分開分析"
        else -> "僅採計各學期定期段考 · 已自動排除「平時成績」項目"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Section Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Timeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = scopeDescription,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Toggle on SemesterGradesScreen: 歷年學期總評 vs 歷年段考走勢
            if (isFromSemesterScreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val semSelected = showSemesterMode
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (semSelected) TcfshNavyPrimary else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (semSelected) TcfshNavyPrimary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                showSemesterMode = true
                                selectedPointIndex = null
                            }
                    ) {
                        Text(
                            text = "歷年學期總評",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (semSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (semSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }

                    val examSelected = !showSemesterMode
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (examSelected) TcfshNavyPrimary else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (examSelected) TcfshNavyPrimary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                showSemesterMode = false
                                selectedPointIndex = null
                            }
                    ) {
                        Text(
                            text = "歷年段考走勢",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (examSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (examSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            if (activeTrend == null || activeTrend.points.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isFromSemesterScreen && !showSemesterMode) {
                                "本地快取尚無「$subjectName」的段考成績記錄，請先於段考分頁瀏覽各次段考後即會自動納入分析。"
                            } else {
                                "本地快取尚無足夠的「$subjectName」跨學期記錄（僅合併完全相同科目名稱）。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                return@Column
            }

            // Metric Mode Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AnalyticsMetricType.values().forEach { metric ->
                    val isSelected = selectedMetric == metric
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                selectedMetric = metric
                                selectedPointIndex = null
                            }
                    ) {
                        Text(
                            text = metric.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 7.dp)
                        )
                    }
                }
            }

            SummaryBadgesRow(activeTrend, selectedMetric)

            InteractiveGrowthChart(
                subjectData = activeTrend,
                metric = selectedMetric,
                selectedIndex = selectedPointIndex,
                onPointSelected = { selectedPointIndex = it }
            )

            // Cross-semester explicit data source attribution list
            val distinctSemesters = activeTrend.points.map {
                it.semesterFullName.ifBlank { it.semesterTitle }
            }.distinct().size

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "分析數據來源（跨學期快取明細）",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = "跨${distinctSemesters}學期 · ${activeTrend.points.size}筆",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    activeTrend.points.forEachIndexed { idx, pt ->
                        val isHighlighted = selectedPointIndex == idx
                        val semLabel = pt.semesterFullName.ifBlank { pt.semesterTitle }
                        val itemDesc = if (pt.examTitle.startsWith(semLabel)) {
                            pt.examTitle
                        } else {
                            "$semLabel · ${pt.examTitle}"
                        }
                        val metricValStr = when (selectedMetric) {
                            AnalyticsMetricType.SCORE -> pt.score?.let { "${it} 分" } ?: "未公佈"
                            AnalyticsMetricType.CLASS_RANK -> pt.classRank?.let { "班排第 $it 名" } ?: "無班排"
                            AnalyticsMetricType.GROUP_OR_ALL_RANK -> (pt.groupRank ?: pt.allRank)?.let { "組/校排第 $it 名" } ?: "無組校排"
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else Color.Transparent
                                )
                                .clickable { selectedPointIndex = if (isHighlighted) null else idx }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. $itemDesc",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isHighlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = metricValStr,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryBadgesRow(
    subjectData: SubjectTrendData,
    metric: AnalyticsMetricType
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (metric) {
            AnalyticsMetricType.SCORE -> {
                StatBadge(
                    label = "最高分",
                    value = subjectData.highestScore?.let { "${it.toInt()}分" } ?: "--",
                    color = TcfshBlueAccent,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = "平均分",
                    value = subjectData.averageScore?.let { String.format("%.1f分", it) } ?: "--",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                val delta = subjectData.latestGrowthDelta
                val deltaText = when {
                    delta == null -> "--"
                    delta > 0 -> "+${String.format("%.1f", delta)}"
                    else -> String.format("%.1f", delta)
                }
                val deltaColor = when {
                    delta == null -> MaterialTheme.colorScheme.onSurfaceVariant
                    delta > 0 -> ScorePassGreen
                    delta < 0 -> ScoreFailRed
                    else -> MaterialTheme.colorScheme.onSurface
                }
                StatBadge(
                    label = "近期起伏",
                    value = deltaText,
                    color = deltaColor,
                    modifier = Modifier.weight(1f)
                )
            }
            AnalyticsMetricType.CLASS_RANK -> {
                val bestRank = subjectData.points.mapNotNull { it.classRank }.minOrNull()
                val latestRank = subjectData.points.lastOrNull { it.classRank != null }?.classRank
                StatBadge(
                    label = "最佳班排",
                    value = bestRank?.let { "第${it}名" } ?: "--",
                    color = TcfshGoldAccent,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = "最近一次班排",
                    value = latestRank?.let { "第${it}名" } ?: "--",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = "參考次數",
                    value = "${subjectData.points.size}次",
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
            AnalyticsMetricType.GROUP_OR_ALL_RANK -> {
                val bestGroup = subjectData.points.mapNotNull { it.groupRank ?: it.allRank }.minOrNull()
                val latestGroup = subjectData.points.lastOrNull { it.groupRank != null || it.allRank != null }
                    ?.let { it.groupRank ?: it.allRank }
                StatBadge(
                    label = "最佳組/校排",
                    value = bestGroup?.let { "第${it}名" } ?: "--",
                    color = TcfshNavyPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = "近期排名",
                    value = latestGroup?.let { "第${it}名" } ?: "--",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                StatBadge(
                    label = "參考次數",
                    value = "${subjectData.points.size}次",
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.08f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.2f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun InteractiveGrowthChart(
    subjectData: SubjectTrendData,
    metric: AnalyticsMetricType,
    selectedIndex: Int?,
    onPointSelected: (Int?) -> Unit
) {
    val points = subjectData.points
    if (points.isEmpty()) return

    // Extract values based on metric
    val values = remember(points, metric) {
        points.map { pt ->
            when (metric) {
                AnalyticsMetricType.SCORE -> pt.score
                AnalyticsMetricType.CLASS_RANK -> pt.classRank?.toDouble()
                AnalyticsMetricType.GROUP_OR_ALL_RANK -> (pt.groupRank ?: pt.allRank)?.toDouble()
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val avgLineColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        // Selected Point Tooltip Box
        if (selectedIndex != null && selectedIndex in points.indices) {
            val pt = points[selectedIndex]
            val semLabel = pt.semesterFullName.ifBlank { pt.semesterTitle }
            val fullHeader = if (pt.examTitle.startsWith(semLabel)) pt.examTitle else "$semLabel · ${pt.examTitle}"
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = fullHeader,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        val extra = when (metric) {
                            AnalyticsMetricType.SCORE -> {
                                val avgStr = pt.classAverage?.let { " (班均: $it)" } ?: ""
                                "得分：${pt.score ?: "--"}$avgStr"
                            }
                            AnalyticsMetricType.CLASS_RANK -> "班級排名：第 ${pt.classRank ?: "--"} 名"
                            AnalyticsMetricType.GROUP_OR_ALL_RANK -> "組/校排名：第 ${pt.groupRank ?: pt.allRank ?: "--"} 名"
                        }
                        Text(
                            text = extra,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    IconButton(
                        onClick = { onPointSelected(null) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "關閉", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Canvas for line chart
        val validValues = values.filterNotNull()
        if (validValues.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("此維度無有效數值記錄", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }

        val minValue = if (metric.isRank) (validValues.minOrNull() ?: 1.0) else 0.0
        val maxValue = if (metric.isRank) (validValues.maxOrNull() ?: 50.0).coerceAtLeast(10.0) else 100.0

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            val chartWidth = constraints.maxWidth.toFloat()
            val chartHeight = constraints.maxHeight.toFloat()

            // Pre-calculate coordinate points
            val stepX = if (points.size > 1) chartWidth / (points.size - 1) else chartWidth / 2f
            val nodeCoords = remember(points, values, chartWidth, chartHeight, metric) {
                points.indices.map { idx ->
                    val v = values[idx]
                    if (v != null) {
                        val norm = if (metric.isRank) {
                            // In rank mode, lower rank number (1st) should be visually higher (top of chart)
                            1f - ((v - minValue) / (maxValue - minValue).coerceAtLeast(1.0)).toFloat()
                        } else {
                            ((v - minValue) / (maxValue - minValue).coerceAtLeast(1.0)).toFloat()
                        }
                        val x = if (points.size > 1) idx * stepX else chartWidth / 2f
                        val y = chartHeight - (norm * (chartHeight - 30f)) - 15f
                        Offset(x, y)
                    } else null
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable {
                        onPointSelected(0)
                    }
            ) {
                // 1. Draw horizontal reference grid lines
                val gridLines = 3
                for (g in 0..gridLines) {
                    val y = 15f + (g.toFloat() / gridLines) * (chartHeight - 30f)
                    drawLine(
                        color = avgLineColor.copy(alpha = 0.4f),
                        start = Offset(0f, y),
                        end = Offset(chartWidth, y),
                        strokeWidth = 1f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                    )
                }

                // 2. Draw line curve
                val path = Path()
                val fillPath = Path()
                var hasStarted = false
                var firstOffset: Offset? = null
                var lastOffset: Offset? = null

                nodeCoords.forEach { pt ->
                    if (pt != null) {
                        if (!hasStarted) {
                            path.moveTo(pt.x, pt.y)
                            fillPath.moveTo(pt.x, chartHeight)
                            fillPath.lineTo(pt.x, pt.y)
                            firstOffset = pt
                            hasStarted = true
                        } else {
                            path.lineTo(pt.x, pt.y)
                            fillPath.lineTo(pt.x, pt.y)
                        }
                        lastOffset = pt
                    }
                }

                if (hasStarted && firstOffset != null && lastOffset != null) {
                    fillPath.lineTo(lastOffset!!.x, chartHeight)
                    fillPath.close()

                    // Gradient fill underneath curve
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.28f),
                                primaryColor.copy(alpha = 0.02f)
                            )
                        )
                    )

                    // Curve stroke
                    drawPath(
                        path = path,
                        color = primaryColor,
                        style = Stroke(width = 3.5f)
                    )
                }

                // 3. Draw nodes
                nodeCoords.forEachIndexed { idx, pt ->
                    if (pt != null) {
                        val isSelected = selectedIndex == idx
                        val radius = if (isSelected) 7.5f else 5.0f
                        drawCircle(
                            color = Color.White,
                            radius = radius + 2.5f,
                            center = pt
                        )
                        drawCircle(
                            color = if (isSelected) TcfshGoldAccent else primaryColor,
                            radius = radius,
                            center = pt
                        )
                    }
                }
            }

            // Interactive invisible touch targets overlaid on each node
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                points.indices.forEach { idx ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable {
                                onPointSelected(if (selectedIndex == idx) null else idx)
                            }
                    )
                }
            }
        }

        // Bottom exam labels with semester + short exam title
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, start = 4.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                val shortExam = if (pt.examTitle.contains("總評")) "總評" else pt.examTitle.take(4)
                Text(
                    text = "${pt.semesterTitle}\n$shortExam",
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    color = if (selectedIndex == idx) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (selectedIndex == idx) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onPointSelected(idx) }
                        .padding(horizontal = 2.dp)
                )
            }
        }
    }
}
