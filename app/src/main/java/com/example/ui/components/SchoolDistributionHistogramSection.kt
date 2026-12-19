package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.LocationOn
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
import com.example.data.model.SchoolScoreBucket
import com.example.data.model.SchoolScoreDistribution
import com.example.data.model.SchoolSubjectDistribution
import com.example.ui.theme.TcfshBlueAccent
import com.example.ui.theme.TcfshGoldAccent
import java.util.Locale

@Composable
fun SchoolDistributionHistogramSection(
    schoolDistribution: SchoolSubjectDistribution?,
    schoolScopeLabel: String,
    schoolDeptLabel: String,
    numericScore: Double?,
    isAnalyzing: Boolean,
    onAnalyzeNow: (() -> Unit)?
) {
    val dist = schoolDistribution?.distribution
    val userBucket = remember(dist, numericScore) { dist?.findBucketForScore(numericScore) }
    var selectedBucket by remember(dist, userBucket) { mutableStateOf<SchoolScoreBucket?>(userBucket) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("school_distribution_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.Analytics,
                    contentDescription = null,
                    tint = TcfshBlueAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${schoolScopeLabel}組距分佈",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (dist != null && dist.totalCount > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TcfshBlueAccent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "統計人數：${dist.totalCount}人",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TcfshBlueAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (schoolDistribution != null && dist != null && dist.totalCount > 0) {
            // Selected bucket detail chip with cumulative estimate
            selectedBucket?.let { bucket ->
                val isMyBucket = userBucket?.key == bucket.key
                val pct = bucket.count * 100f / dist.totalCount
                val cum = dist.cumulativeCountsForBucket(bucket.key)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isMyBucket) {
                        TcfshGoldAccent.copy(alpha = 0.15f)
                    } else {
                        TcfshBlueAccent.copy(alpha = 0.08f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isMyBucket) TcfshGoldAccent else TcfshBlueAccent.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                    text = "區間 【${bucket.label} 分】",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isMyBucket) TcfshGoldAccent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${bucket.count} 人 (${String.format(Locale.US, "%.1f", pct)}%)",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = TcfshBlueAccent
                            )
                        }
                        if (cum != null && bucket.count > 0) {
                            val (higher, inclusive) = cum
                            val topPct = inclusive * 100.0 / dist.totalCount
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "推估落點：第 ${higher + 1}～${inclusive} 名 / ${dist.totalCount} 人（累計前 ${String.format(Locale.US, "%.1f", topPct)}%）",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            SchoolDistributionBarChart(
                distribution = dist,
                userBucket = userBucket,
                selectedBucket = selectedBucket,
                onSelectBucket = { selectedBucket = it }
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "來源：A0457R1（$schoolDeptLabel）· 對應科目：${schoolDistribution.subjectName}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Text(
                        text = "尚未載入本次段考的校／類組組距",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "為避免自動下載過多檔案，預設為僅手動分析。請至「設定 > 成績與報表設定 > 期中考組距自動分析」執行單次分析（$schoolDeptLabel），或調整同步時機後於段考頁右上角重新整理。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SchoolDistributionBarChart(
    distribution: SchoolScoreDistribution,
    userBucket: SchoolScoreBucket?,
    selectedBucket: SchoolScoreBucket?,
    onSelectBucket: (SchoolScoreBucket) -> Unit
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
                        .width(46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectBucket(bucket) }
                        .padding(vertical = 4.dp)
                        .testTag("school_dist_bucket_${bucket.key}")
                ) {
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

                    Text(
                        text = if (bucket.count > 0) "${bucket.count}" else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isUserLocation) TcfshGoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isUserLocation || isSelected) FontWeight.Bold else FontWeight.Normal
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val heightRatio = (bucket.count.toFloat() / maxCount).coerceIn(0.04f, 1f)
                    val barHeight = (heightRatio * 108).dp

                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                when {
                                    isUserLocation -> TcfshGoldAccent
                                    isSelected -> TcfshBlueAccent
                                    bucket.count > 0 -> TcfshBlueAccent.copy(alpha = 0.65f)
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
                text = "金色為您的校／類組落點（點擊直條查看累計區間）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
