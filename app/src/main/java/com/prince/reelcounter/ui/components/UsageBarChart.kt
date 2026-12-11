package com.prince.reelcounter.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.model.ChartBucket
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.ObsidianOutlineVariant
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import com.prince.reelcounter.ui.util.AppDisplayFormatter

/**
 * Reusable container card for charts with title, subtitle, and optional interactive selection pill.
 */
@Composable
fun ChartContainer(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
    content: @Composable () -> Unit
) {
    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 18.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailingBadge != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        content()
    }
}

enum class UsageChartMetric {
    WATCH_TIME,
    REELS_COUNT
}

/**
 * Interactive dark-tech Canvas bar chart displaying hourly or daily reels / watch-time buckets.
 * Supports tapping any bar to inspect its exact date/hour, reels count, and watch duration.
 */
@Composable
fun UsageBarChart(
    buckets: List<ChartBucket>,
    metric: UsageChartMetric,
    modifier: Modifier = Modifier,
    emptyMessage: String = "No activity recorded in this window yet."
) {
    val values = remember(buckets, metric) {
        buckets.map { bucket ->
            when (metric) {
                UsageChartMetric.WATCH_TIME -> bucket.watchMillis.toFloat()
                UsageChartMetric.REELS_COUNT -> bucket.reelsCount.toFloat()
            }
        }
    }
    val maxVal = remember(values) { values.maxOrNull() ?: 0f }
    val hasData = maxVal > 0f

    var selectedIndex by remember(buckets, metric) {
        val defaultIdx = buckets.indexOfLast {
            when (metric) {
                UsageChartMetric.WATCH_TIME -> it.watchMillis > 0L
                UsageChartMetric.REELS_COUNT -> it.reelsCount > 0
            }
        }
        mutableIntStateOf(defaultIdx)
    }

    LaunchedEffect(buckets, metric) {
        if (selectedIndex !in buckets.indices) {
            selectedIndex = -1
        }
    }

    if (buckets.isEmpty() || !hasData) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(140.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val barColors = when (metric) {
        UsageChartMetric.WATCH_TIME -> BrandBlue to BrandViolet
        UsageChartMetric.REELS_COUNT -> BrandViolet to BrandPink
    }

    val selectedBucket = buckets.getOrNull(selectedIndex)
    val animationTarget by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "chart_reveal"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Tooltip bar showing selected bucket's exact metrics
        if (selectedBucket != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianSurfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedBucket.detailLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${selectedBucket.reelsCount} reels · ${AppDisplayFormatter.formatDuration(selectedBucket.watchMillis)}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (metric == UsageChartMetric.WATCH_TIME) BrandBlue else BrandViolet,
                        maxLines = 1
                    )
                }
            }
        }

        val maxLabel = when (metric) {
            UsageChartMetric.WATCH_TIME -> AppDisplayFormatter.formatDuration(maxVal.toLong())
            UsageChartMetric.REELS_COUNT -> "${maxVal.toInt()}"
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier
                    .height(152.dp)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = maxLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .pointerInput(buckets) {
                        detectTapGestures { offset ->
                            if (buckets.isEmpty() || size.width <= 0) return@detectTapGestures
                            val slotWidth = size.width.toFloat() / buckets.size.toFloat()
                            val tapped = (offset.x / slotWidth).toInt().coerceIn(0, buckets.lastIndex)
                            selectedIndex = tapped
                        }
                    }
            ) {
                val count = buckets.size
                val slotWidth = size.width / count.toFloat()
                val gap = (slotWidth * 0.28f).coerceIn(2.dp.toPx(), 10.dp.toPx())
                val barWidth = (slotWidth - gap).coerceAtLeast(3.dp.toPx())
                val chartHeight = size.height

                // Subtle dashed mid & base gridlines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                drawLine(
                    color = ObsidianOutlineVariant.copy(alpha = 0.7f),
                    start = Offset(0f, chartHeight * 0.5f),
                    end = Offset(size.width, chartHeight * 0.5f),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )
                drawLine(
                    color = ObsidianOutlineVariant,
                    start = Offset(0f, chartHeight - 1.dp.toPx()),
                    end = Offset(size.width, chartHeight - 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx()
                )

                buckets.forEachIndexed { index, _ ->
                    val rawValue = values[index]
                    val normalized = (rawValue / maxVal).coerceIn(0f, 1f) * animationTarget
                    val minVisibleHeight = if (rawValue > 0f) 6.dp.toPx() else 2.dp.toPx()
                    val barHeight = (chartHeight * 0.92f * normalized).coerceAtLeast(minVisibleHeight)
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    val top = (chartHeight - barHeight).coerceAtLeast(0f)
                    val isSelected = index == selectedIndex

                    val brush = if (rawValue <= 0f) {
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianOutlineVariant.copy(alpha = 0.45f),
                                ObsidianOutlineVariant.copy(alpha = 0.25f)
                            )
                        )
                    } else if (isSelected) {
                        Brush.verticalGradient(
                            colors = listOf(
                                barColors.second,
                                barColors.first
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                barColors.first.copy(alpha = 0.85f),
                                barColors.second.copy(alpha = 0.48f)
                            )
                        )
                    }

                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(
                            x = (barWidth / 2f).coerceAtMost(7.dp.toPx()),
                            y = (barWidth / 2f).coerceAtMost(7.dp.toPx())
                        )
                    )
                }
            }
        }

        // Sparse X-axis labels aligned cleanly underneath
        val labeledBuckets = buckets.filter { it.axisLabel.isNotEmpty() }
        if (labeledBuckets.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 36.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labeledBuckets.forEach { bucket ->
                    Text(
                        text = bucket.axisLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
