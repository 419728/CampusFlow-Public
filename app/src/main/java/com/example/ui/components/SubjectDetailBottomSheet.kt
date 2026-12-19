package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SchoolSubjectDistribution
import com.example.data.model.ScoreBucket
import com.example.data.model.SubjectDetailStat
import com.example.data.model.SubjectRankEntry
import com.example.data.model.SubjectTrendData
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectDetailBottomSheet(
    subjectName: String,
    score: String,
    courseType: String = "",
    credits: String = "",
    detailStat: SubjectDetailStat?,
    examTrend: SubjectTrendData? = null,
    semesterTrend: SubjectTrendData? = null,
    isFromSemesterScreen: Boolean = false,
    isDailyGradeExam: Boolean = false,
    isSchoolDistributionEnabled: Boolean = false,
    schoolDistribution: SchoolSubjectDistribution? = null,
    schoolScopeLabel: String = "全校",
    schoolDeptLabel: String = "0.不分類組",
    isAnalyzingSchoolDistribution: Boolean = false,
    onAnalyzeSchoolDistribution: (() -> Unit)? = null,
    isSubjectRankEnabled: Boolean = false,
    subjectRankEntry: SubjectRankEntry? = null,
    subjectRankLabel: String = "班級單科排名",
    isAnalyzingSubjectRank: Boolean = false,
    onAnalyzeSubjectRank: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val showSchoolDist = !isFromSemesterScreen && isSchoolDistributionEnabled
    val showSubjectRank = !isFromSemesterScreen && isSubjectRankEnabled
    val effectiveSchoolDistribution = if (showSchoolDist) schoolDistribution else null

    val numericScore = score.trim().toDoubleOrNull()
    val isPublished = score.isNotBlank() && score.trim().lowercase() != "null" && score.trim() != "--"
    val isPass = (numericScore ?: 0.0) >= 60.0

    val classAvgNum = detailStat?.numericClassAverage
    val deltaFromAvg = if (numericScore != null && classAvgNum != null) numericScore - classAvgNum else null
    val schoolAvgNum = effectiveSchoolDistribution?.numericAverage
    val deltaFromSchoolAvg = if (showSchoolDist && numericScore != null && schoolAvgNum != null) numericScore - schoolAvgNum else null

    val distribution = detailStat?.distribution
    val userBucket = distribution?.findBucketForScore(numericScore)
    var selectedBucket by remember { mutableStateOf<ScoreBucket?>(userBucket) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        modifier = Modifier.testTag("subject_detail_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // Header: Title & Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subjectName,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (courseType.isNotBlank() || credits.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (courseType.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = courseType,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (credits.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "${credits} 學分",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_detail_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "關閉詳細面板",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // User Score Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (!isPublished) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                } else if (isPass) {
                    ScorePassContainer.copy(alpha = 0.45f)
                } else {
                    ScoreFailContainer.copy(alpha = 0.45f)
                },
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (!isPublished) MaterialTheme.colorScheme.outlineVariant
                    else if (isPass) ScorePassGreen.copy(alpha = 0.5f)
                    else ScoreFailRed.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "個人成績",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = if (isPublished) score else "未公佈",
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = if (!isPublished) MaterialTheme.colorScheme.onSurfaceVariant
                                else if (isPass) ScorePassGreen
                                else ScoreFailRed
                            )
                            if (isPublished) {
                                Text(
                                    text = " 分",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 6.dp, start = 2.dp)
                                )
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (!isPublished) MaterialTheme.colorScheme.outline
                            else if (isPass) ScorePassGreen
                            else ScoreFailRed
                        ) {
                            Text(
                                text = if (!isPublished) "未公佈" else if (isPass) "及格" else "不及格",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        if (deltaFromAvg != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val isAbove = deltaFromAvg > 0
                            val deltaStr = String.format(java.util.Locale.US, "%.1f", kotlin.math.abs(deltaFromAvg))
                            Text(
                                text = when {
                                    deltaFromAvg > 0 -> "高於班均 +${deltaStr}分"
                                    deltaFromAvg < 0 -> "低於班均 -${deltaStr}分"
                                    else -> "與班平均相同"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isAbove) ScorePassGreen else if (deltaFromAvg < 0) ScoreFailRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (showSchoolDist && deltaFromSchoolAvg != null) {
                            Spacer(modifier = Modifier.height(3.dp))
                            val isAboveSchool = deltaFromSchoolAvg > 0
                            val deltaSchoolStr = String.format(java.util.Locale.US, "%.1f", kotlin.math.abs(deltaFromSchoolAvg))
                            Text(
                                text = when {
                                    deltaFromSchoolAvg > 0 -> "高於${schoolScopeLabel}均 +${deltaSchoolStr}分"
                                    deltaFromSchoolAvg < 0 -> "低於${schoolScopeLabel}均 -${deltaSchoolStr}分"
                                    else -> "與${schoolScopeLabel}平均相同"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isAboveSchool) TcfshBlueAccent else if (deltaFromSchoolAvg < 0) ScoreFailRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Key Metrics Grid (Class + optional School/Group comparison)
            Text(
                text = if (showSchoolDist) "統計指標（班級 ／ ${schoolScopeLabel}對照）" else "統計指標",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (showSchoolDist) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMetricCard(
                        title = "班平均",
                        value = detailStat?.classAverage?.ifBlank { "--" } ?: "--",
                        unit = "分",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        title = "${schoolScopeLabel}平均",
                        value = schoolDistribution?.formattedAverage ?: "--",
                        unit = "分",
                        accentColor = TcfshBlueAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("school_average_metric_card")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMetricCard(
                        title = "班及格比例",
                        value = detailStat?.formattedPassRate ?: "--",
                        unit = "",
                        accentColor = ScorePassGreen,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        title = if (schoolDistribution != null) {
                            "${schoolScopeLabel}及格率（${schoolDistribution.distribution.totalCount}人）"
                        } else {
                            "${schoolScopeLabel}及格率"
                        },
                        value = schoolDistribution?.distribution?.formattedPassRate ?: "--",
                        unit = "",
                        accentColor = TcfshBlueAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMetricCard(
                        title = "班高標",
                        value = detailStat?.classHighMark?.ifBlank { "--" } ?: "--",
                        unit = "分",
                        accentColor = TcfshGoldAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        title = "班標準差",
                        value = detailStat?.standardDeviation?.ifBlank { "--" } ?: "--",
                        unit = "",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMetricCard(
                        title = "班平均",
                        value = detailStat?.classAverage?.ifBlank { "--" } ?: "--",
                        unit = "分",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        title = "班高標",
                        value = detailStat?.classHighMark?.ifBlank { "--" } ?: "--",
                        unit = "分",
                        accentColor = TcfshGoldAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatMetricCard(
                        title = "及格比例",
                        value = detailStat?.formattedPassRate ?: "--",
                        unit = "",
                        accentColor = ScorePassGreen,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        title = "標準差",
                        value = detailStat?.standardDeviation?.ifBlank { "--" } ?: "--",
                        unit = "",
                        accentColor = TcfshBlueAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val hasPercentileRank = !detailStat?.percentileRank.isNullOrBlank()
            if (showSubjectRank || hasPercentileRank) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSubjectRank) {
                        val rawRank = subjectRankEntry?.rank?.trim().orEmpty()
                        val rankDisplayValue: String
                        val rankDisplayUnit: String
                        if (rawRank.isEmpty()) {
                            rankDisplayValue = "--"
                            rankDisplayUnit = ""
                        } else if (rawRank.startsWith("第") || rawRank.endsWith("名")) {
                            rankDisplayValue = rawRank
                            rankDisplayUnit = ""
                        } else {
                            rankDisplayValue = rawRank
                            rankDisplayUnit = "名"
                        }
                        StatMetricCard(
                            title = subjectRankLabel,
                            value = rankDisplayValue,
                            unit = rankDisplayUnit,
                            accentColor = TcfshGoldAccent,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("subject_rank_metric_card")
                        )
                    }

                    if (hasPercentileRank) {
                        StatMetricCard(
                            title = "年百分比",
                            value = "前 ${detailStat?.percentileRank}",
                            unit = "%",
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("percentile_rank_metric_card")
                        )
                    }

                    if (showSubjectRank != hasPercentileRank) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Score Distribution Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ShowChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showSchoolDist) "班級成績組距分佈" else "成績組距人數分佈",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (distribution != null && distribution.totalCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "統計人數：${distribution.totalCount}人",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (distribution != null && distribution.totalCount > 0) {
                // Interactive selected bucket summary chip
                if (selectedBucket != null) {
                    val isMyBucket = userBucket?.key == selectedBucket?.key
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isMyBucket) TcfshGoldAccent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isMyBucket) TcfshGoldAccent else Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isMyBucket) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = TcfshGoldAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = "區間 【${selectedBucket?.label} 分】",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isMyBucket) TcfshGoldAccent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            val count = selectedBucket?.count ?: 0
                            val pct = if (distribution.totalCount > 0) (count * 100f / distribution.totalCount) else 0f
                            Text(
                                text = "${count} 人 (${String.format(java.util.Locale.US, "%.1f", pct)}%)",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // 17-bucket histogram bar chart
                ScoreDistributionHistogram(
                    distribution = distribution,
                    userBucket = userBucket,
                    selectedBucket = selectedBucket,
                    onSelectBucket = { selectedBucket = it }
                )
            } else {
                // Friendly Notice Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "校務系統暫未提供本項目的高標與組距人數",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "若校方後續開放或發布全班組距資料，按下重新整理同步後將自動繪製分佈圖表。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (showSchoolDist) {
                Spacer(modifier = Modifier.height(20.dp))
                SchoolDistributionHistogramSection(
                    schoolDistribution = effectiveSchoolDistribution,
                    schoolScopeLabel = schoolScopeLabel,
                    schoolDeptLabel = schoolDeptLabel,
                    numericScore = numericScore,
                    isAnalyzing = isAnalyzingSchoolDistribution,
                    onAnalyzeNow = onAnalyzeSchoolDistribution
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Cross-semester Subject Growth Analytics Section
            SubjectDetailTrendSection(
                subjectName = subjectName,
                examTrend = examTrend,
                semesterTrend = semesterTrend,
                isFromSemesterScreen = isFromSemesterScreen,
                isDailyGradeExam = isDailyGradeExam
            )
        }
    }
}

@Composable
private fun StatMetricCard(
    title: String,
    value: String,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (value != "--") accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (unit.isNotBlank() && value != "--") {
                    Text(
                        text = " $unit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreDistributionHistogram(
    distribution: com.example.data.model.ScoreDistribution,
    userBucket: ScoreBucket?,
    selectedBucket: ScoreBucket?,
    onSelectBucket: (ScoreBucket) -> Unit
) {
    val scrollState = rememberScrollState()
    val maxCount = maxOf(1, distribution.maxCount)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            distribution.buckets.forEach { bucket ->
                val isUserLocation = userBucket?.key == bucket.key
                val isSelected = selectedBucket?.key == bucket.key

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectBucket(bucket) }
                        .padding(vertical = 4.dp)
                ) {
                    // Indicator if user's score falls here
                    Box(modifier = Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                        if (isUserLocation) {
                            Surface(
                                shape = CircleShape,
                                color = TcfshGoldAccent,
                                modifier = Modifier.size(16.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = "我的位置",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Count label on top of bar
                    Text(
                        text = if (bucket.count > 0) "${bucket.count}" else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isUserLocation) TcfshGoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isUserLocation || isSelected) FontWeight.Bold else FontWeight.Normal
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Bar
                    val heightRatio = (bucket.count.toFloat() / maxCount).coerceIn(0.04f, 1f)
                    val barHeight = (heightRatio * 110).dp

                    Box(
                        modifier = Modifier
                            .width(22.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                when {
                                    isUserLocation -> TcfshGoldAccent
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    bucket.count > 0 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                }
                            )
                            .then(
                                if (isSelected) Modifier.border(
                                    1.5.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                ) else Modifier
                            )
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Range label below bar (rotated or clean 2-line label)
                    val labelParts = bucket.label.split("~")
                    Text(
                        text = if (labelParts.size == 2) "${labelParts[0]}\n~${labelParts[1]}" else bucket.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            textAlign = TextAlign.Center
                        ),
                        color = if (isUserLocation) TcfshGoldAccent
                        else if (isSelected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isUserLocation || isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = TcfshGoldAccent,
                modifier = Modifier.size(8.dp)
            ) {}
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "金色標記為您的成績落點區間 (點擊各直條可查看詳情)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
