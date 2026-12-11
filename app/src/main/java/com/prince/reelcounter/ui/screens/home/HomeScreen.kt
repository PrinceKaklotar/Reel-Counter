package com.prince.reelcounter.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.model.PeriodAnalyticsSnapshot
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.ui.components.AppBreakdownRow
import com.prince.reelcounter.ui.components.BrainAvatar
import com.prince.reelcounter.ui.components.ChartContainer
import com.prince.reelcounter.ui.components.EmptyStateView
import com.prince.reelcounter.ui.components.LoadingStateView
import com.prince.reelcounter.ui.components.PeriodSelectorRow
import com.prince.reelcounter.ui.components.PlatformSplitBar
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SectionHeader
import com.prince.reelcounter.ui.components.StatMetricCard
import com.prince.reelcounter.ui.components.SurfaceCard
import com.prince.reelcounter.ui.components.UsageBarChart
import com.prince.reelcounter.ui.components.UsageChartMetric
import com.prince.reelcounter.ui.components.UsageProgressBar
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandPink
import com.prince.reelcounter.ui.theme.BrandPurple
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.theme.InstagramPink
import com.prince.reelcounter.ui.theme.ObsidianSurfaceContainerHigh
import com.prince.reelcounter.ui.theme.YouTubeRed
import com.prince.reelcounter.ui.util.AppDisplayFormatter

/**
 * Redesigned Home dashboard displaying:
 * 1. ReelCounter header with today's date and live brain character
 * 2. Prominent Hero Card (today's reels, watch time, usage intensity, and brain emotion)
 * 3. Today's app-wise breakdown (Instagram & YouTube Shorts reels + watch time)
 * 4. Dedicated filterable Watch Time Dashboard with daily/hourly graph and platform insights
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onSelectWatchPeriod: (StatsPeriod) -> Unit = {},
    modifier: Modifier = Modifier
) {
    ResponsiveScreenContainer(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                HomeTopHeader(
                    todayDateLabel = uiState.todayDateLabel,
                    emotion = uiState.emotion
                )
            }

            if (uiState.isLoading) {
                item {
                    LoadingStateView()
                }
            } else {
                item {
                    TodayHeroCard(
                        todayCount = uiState.todayCount,
                        todayWatchDurationMillis = uiState.todayWatchDurationMillis,
                        allTimeCount = uiState.allTimeCount,
                        emotion = uiState.emotion
                    )
                }

                item {
                    SectionHeader(title = "Today by Platform")
                }

                item {
                    TodayAppBreakdownCard(
                        todayCount = uiState.todayCount,
                        todayWatchDurationMillis = uiState.todayWatchDurationMillis,
                        instagramReels = uiState.instagramTodayCount,
                        instagramWatchMillis = uiState.instagramTodayWatchMillis,
                        youtubeReels = uiState.youtubeTodayCount,
                        youtubeWatchMillis = uiState.youtubeTodayWatchMillis
                    )
                }

                item {
                    SectionHeader(title = "Watch Time")
                }

                item {
                    PeriodSelectorRow(
                        selectedPeriod = uiState.selectedWatchPeriod,
                        onPeriodSelected = onSelectWatchPeriod
                    )
                }

                item {
                    WatchTimeMetricsGrid(
                        selectedPeriod = uiState.selectedWatchPeriod,
                        allTimeWatchMillis = uiState.allTimeWatchDurationMillis,
                        snapshot = uiState.watchTimeAnalytics
                    )
                }

                item {
                    val periodLabel = AppDisplayFormatter.periodLabel(uiState.selectedWatchPeriod)
                    ChartContainer(
                        title = if (uiState.selectedWatchPeriod == StatsPeriod.TODAY) {
                            "Hourly Watch Time"
                        } else {
                            "Daily Watch Time"
                        },
                        subtitle = periodLabel,
                        trailingBadge = AppDisplayFormatter.formatDuration(uiState.watchTimeAnalytics.totalWatchMillis)
                    ) {
                        UsageBarChart(
                            buckets = uiState.watchTimeAnalytics.chartBuckets,
                            metric = UsageChartMetric.WATCH_TIME,
                            emptyMessage = "No watch time recorded for ${periodLabel.lowercase()}."
                        )
                    }
                }

                item {
                    WatchTimeDistributionAndInsightsCard(
                        snapshot = uiState.watchTimeAnalytics
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTopHeader(
    todayDateLabel: String,
    emotion: EyeEmotion
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = "ReelCounter",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (todayDateLabel.isNotBlank()) {
            Text(
                text = todayDateLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodayHeroCard(
    todayCount: Int,
    todayWatchDurationMillis: Long,
    allTimeCount: Int,
    emotion: EyeEmotion
) {
    val (tierLabel, tierFraction) = computeTierProgress(todayCount)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ObsidianSurfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    BrandViolet.copy(alpha = 0.55f),
                    BrandPink.copy(alpha = 0.35f),
                    MaterialTheme.colorScheme.outlineVariant
                )
            )
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BrandPurple.copy(alpha = 0.22f),
                            BrandPink.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = AppDisplayFormatter.emotionLabel(emotion),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = todayCount.toString(),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Reels today",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column {
                                Text(
                                    text = AppDisplayFormatter.formatDuration(todayWatchDurationMillis),
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = BrandBlue
                                )
                                Text(
                                    text = "Watch time",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    BrainAvatar(
                        emotion = emotion,
                        size = 82.dp,
                        showAmbientGlow = true
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                UsageProgressBar(
                    progress = tierFraction,
                    height = 8.dp,
                    startColor = BrandViolet,
                    endColor = BrandPink,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tierLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$allTimeCount all-time",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = BrandViolet
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayAppBreakdownCard(
    todayCount: Int,
    todayWatchDurationMillis: Long,
    instagramReels: Int,
    instagramWatchMillis: Long,
    youtubeReels: Int,
    youtubeWatchMillis: Long
) {
    if (todayCount == 0 && todayWatchDurationMillis == 0L) {
        EmptyStateView(
            title = "No reels watched today",
            message = "Open Instagram Reels or YouTube Shorts to start counting."
        )
        return
    }

    val denominator = if (todayWatchDurationMillis > 0L) {
        todayWatchDurationMillis.toFloat()
    } else {
        todayCount.coerceAtLeast(1).toFloat()
    }

    val igShare = if (todayWatchDurationMillis > 0L) {
        instagramWatchMillis.toFloat() / denominator
    } else {
        instagramReels.toFloat() / denominator
    }
    val ytShare = if (todayWatchDurationMillis > 0L) {
        youtubeWatchMillis.toFloat() / denominator
    } else {
        youtubeReels.toFloat() / denominator
    }

    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppBreakdownRow(
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                reelsCount = instagramReels,
                watchDurationMillis = instagramWatchMillis,
                shareFraction = igShare
            )
            AppBreakdownRow(
                appPackageName = SupportedApps.YOUTUBE_PACKAGE,
                reelsCount = youtubeReels,
                watchDurationMillis = youtubeWatchMillis,
                shareFraction = ytShare
            )
        }
    }
}

@Composable
private fun WatchTimeMetricsGrid(
    selectedPeriod: StatsPeriod,
    allTimeWatchMillis: Long,
    snapshot: PeriodAnalyticsSnapshot
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatMetricCard(
                label = "Instagram Time",
                value = AppDisplayFormatter.formatDuration(snapshot.instagramWatchMillis),
                subtitle = "${snapshot.instagramReels} reels",
                accentColor = InstagramPink,
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "YouTube Shorts",
                value = AppDisplayFormatter.formatDuration(snapshot.youtubeWatchMillis),
                subtitle = "${snapshot.youtubeReels} shorts",
                accentColor = YouTubeRed,
                modifier = Modifier.weight(1f)
            )
        }

        if (snapshot.averageDailyWatchMillis != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatMetricCard(
                    label = "Avg Daily Watch",
                    value = AppDisplayFormatter.formatDuration(snapshot.averageDailyWatchMillis),
                    subtitle = "${snapshot.effectiveDaysInAverage}-day average",
                    accentColor = BrandViolet,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    label = "Total Watch Time",
                    value = AppDisplayFormatter.formatDuration(allTimeWatchMillis),
                    subtitle = "All time",
                    accentColor = BrandBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            StatMetricCard(
                label = "Total Watch Time",
                value = AppDisplayFormatter.formatDuration(allTimeWatchMillis),
                subtitle = "All time",
                accentColor = BrandBlue,
                modifier = Modifier.fillMaxWidth()
            )
            if (selectedPeriod != StatsPeriod.TODAY) {
                SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                    Text(
                        text = "Daily Average",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandViolet
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = AppDisplayFormatter.dailyAverageUnavailableMessage(snapshot.effectiveDaysInAverage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchTimeDistributionAndInsightsCard(
    snapshot: PeriodAnalyticsSnapshot
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Platform Distribution",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (snapshot.totalWatchMillis == 0L && snapshot.totalReels == 0) {
            Text(
                text = "No usage recorded in this time range yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SurfaceCard
        }

        PlatformSplitBar(
            instagramValue = snapshot.instagramWatchMillis,
            youtubeValue = snapshot.youtubeWatchMillis,
            instagramLabel = "Instagram · ${AppDisplayFormatter.formatDuration(snapshot.instagramWatchMillis)}",
            youtubeLabel = "YouTube · ${AppDisplayFormatter.formatDuration(snapshot.youtubeWatchMillis)}"
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val mostUsed = snapshot.mostUsedPlatformPackage
                ?.let(AppDisplayFormatter::appLabel)
                ?: "—"
            val highestDay = snapshot.highestUsageDay
            val highestDayLabel = if (highestDay != null) {
                "${AppDisplayFormatter.formatShortDate(highestDay.date)} · ${AppDisplayFormatter.formatDuration(highestDay.totalWatchMillis)}"
            } else {
                "—"
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Most-Used Platform",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = mostUsed,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Highest Usage Day",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = highestDayLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun computeTierProgress(todayCount: Int): Pair<String, Float> {
    return when {
        todayCount < 20 -> "Fresh zone · $todayCount / 20 reels" to (todayCount / 20f)
        todayCount < 50 -> "Relaxed zone · $todayCount / 50 reels" to (todayCount / 50f)
        todayCount < 100 -> "Tired zone · $todayCount / 100 reels" to (todayCount / 100f)
        todayCount < 200 -> "Stressed zone · $todayCount / 200 reels" to (todayCount / 200f)
        todayCount < 500 -> "Crying zone · $todayCount / 500 reels" to (todayCount / 500f)
        else -> "Overwhelmed zone · 500+ reels" to 1f
    }
}
