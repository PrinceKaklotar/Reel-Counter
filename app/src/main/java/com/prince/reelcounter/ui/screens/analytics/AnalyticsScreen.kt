package com.prince.reelcounter.ui.screens.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.model.FutureProjectionSnapshot
import com.prince.reelcounter.model.PeriodAnalyticsSnapshot
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.ui.components.AppBreakdownRow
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
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.util.AppDisplayFormatter
import java.util.Locale

/**
 * Redesigned Analytics screen featuring:
 * - Period selector (Today, 7 Days, 30 Days, All Time)
 * - Daily reels trend and daily watch-time trend charts
 * - Instagram vs YouTube comparison
 * - Weekly (7-day) & Monthly (30-day) summaries
 * - Average reels/day & average watch time/day
 * - Future Analysis projections based on historical daily averages
 */
@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    val periodLabel = AppDisplayFormatter.periodLabel(uiState.selectedPeriod)
    val snapshot = uiState.periodSnapshot

    ResponsiveScreenContainer(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Text(
                    text = "Analytics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                PeriodSelectorRow(
                    selectedPeriod = uiState.selectedPeriod,
                    onPeriodSelected = onSelectPeriod
                )
            }

            if (uiState.isLoading) {
                item {
                    LoadingStateView()
                }
            } else {
                item {
                    AnalyticsKpiGrid(
                        selectedPeriod = uiState.selectedPeriod,
                        periodLabel = periodLabel,
                        totalCount = uiState.totalCount,
                        snapshot = snapshot
                    )
                }

                item {
                    ChartContainer(
                        title = if (uiState.selectedPeriod == StatsPeriod.TODAY) {
                            "Hourly Reels"
                        } else {
                            "Daily Reels"
                        },
                        subtitle = periodLabel,
                        trailingBadge = "${uiState.totalCount} reels"
                    ) {
                        UsageBarChart(
                            buckets = snapshot.chartBuckets,
                            metric = UsageChartMetric.REELS_COUNT,
                            emptyMessage = "No reels recorded for ${periodLabel.lowercase()}."
                        )
                    }
                }

                item {
                    ChartContainer(
                        title = if (uiState.selectedPeriod == StatsPeriod.TODAY) {
                            "Hourly Watch Time"
                        } else {
                            "Daily Watch Time"
                        },
                        subtitle = periodLabel,
                        trailingBadge = AppDisplayFormatter.formatDuration(snapshot.totalWatchMillis)
                    ) {
                        UsageBarChart(
                            buckets = snapshot.chartBuckets,
                            metric = UsageChartMetric.WATCH_TIME,
                            emptyMessage = "No watch time recorded for ${periodLabel.lowercase()}."
                        )
                    }
                }

                item {
                    SectionHeader(title = "Instagram vs YouTube")
                }

                item {
                    PlatformComparisonCard(
                        periodLabel = periodLabel,
                        totalCount = uiState.totalCount,
                        snapshot = snapshot
                    )
                }

                item {
                    SectionHeader(title = "Weekly & Monthly")
                }

                item {
                    RollingSummariesRow(
                        weeklySummary = uiState.weeklySummary,
                        monthlySummary = uiState.monthlySummary
                    )
                }

                item {
                    SectionHeader(title = "Yearly Estimate")
                }

                item {
                    FutureAnalysisCard(projections = uiState.futureProjections)
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiGrid(
    selectedPeriod: StatsPeriod,
    periodLabel: String,
    totalCount: Int,
    snapshot: PeriodAnalyticsSnapshot
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatMetricCard(
                label = "Reels Watched",
                value = totalCount.toString(),
                subtitle = periodLabel,
                accentColor = BrandViolet,
                modifier = Modifier.weight(1f)
            )
            StatMetricCard(
                label = "Watch Time",
                value = AppDisplayFormatter.formatDuration(snapshot.totalWatchMillis),
                subtitle = periodLabel,
                accentColor = BrandBlue,
                modifier = Modifier.weight(1f)
            )
        }
        if (snapshot.averageDailyReels != null && snapshot.averageDailyWatchMillis != null) {
            val avgSubtitle = "${snapshot.effectiveDaysInAverage}-day average"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatMetricCard(
                    label = "Avg Reels / Day",
                    value = String.format(Locale.getDefault(), "%.1f", snapshot.averageDailyReels),
                    subtitle = avgSubtitle,
                    accentColor = BrandPink,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    label = "Avg Watch / Day",
                    value = AppDisplayFormatter.formatDuration(snapshot.averageDailyWatchMillis),
                    subtitle = avgSubtitle,
                    accentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        } else if (selectedPeriod != StatsPeriod.TODAY) {
            SurfaceCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                Text(
                    text = "Daily Averages",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandPink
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

@Composable
private fun PlatformComparisonCard(
    periodLabel: String,
    totalCount: Int,
    snapshot: PeriodAnalyticsSnapshot
) {
    if (totalCount == 0 && !snapshot.hasAnyActivity) {
        EmptyStateView(
            title = "No usage for ${periodLabel.lowercase()}",
            message = "Switch filters or watch Reels or Shorts to compare apps."
        )
        return
    }

    val denominator = if (snapshot.totalWatchMillis > 0L) {
        snapshot.totalWatchMillis.toFloat()
    } else {
        totalCount.coerceAtLeast(1).toFloat()
    }
    val igShare = if (snapshot.totalWatchMillis > 0L) {
        snapshot.instagramWatchMillis.toFloat() / denominator
    } else {
        snapshot.instagramReels.toFloat() / denominator
    }
    val ytShare = if (snapshot.totalWatchMillis > 0L) {
        snapshot.youtubeWatchMillis.toFloat() / denominator
    } else {
        snapshot.youtubeReels.toFloat() / denominator
    }

    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PlatformSplitBar(
                instagramValue = if (snapshot.totalWatchMillis > 0L) {
                    snapshot.instagramWatchMillis
                } else {
                    snapshot.instagramReels.toLong()
                },
                youtubeValue = if (snapshot.totalWatchMillis > 0L) {
                    snapshot.youtubeWatchMillis
                } else {
                    snapshot.youtubeReels.toLong()
                },
                instagramLabel = "Instagram · ${snapshot.instagramReels} reels",
                youtubeLabel = "YouTube · ${snapshot.youtubeReels} shorts"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            AppBreakdownRow(
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                reelsCount = snapshot.instagramReels,
                watchDurationMillis = snapshot.instagramWatchMillis,
                shareFraction = igShare
            )
            AppBreakdownRow(
                appPackageName = SupportedApps.YOUTUBE_PACKAGE,
                reelsCount = snapshot.youtubeReels,
                watchDurationMillis = snapshot.youtubeWatchMillis,
                shareFraction = ytShare
            )
        }
    }
}

@Composable
private fun RollingSummariesRow(
    weeklySummary: PeriodAnalyticsSnapshot,
    monthlySummary: PeriodAnalyticsSnapshot
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatMetricCard(
            label = "Weekly (7 Days)",
            value = AppDisplayFormatter.formatDuration(weeklySummary.totalWatchMillis),
            subtitle = "${weeklySummary.totalReels} reels watched",
            accentColor = BrandViolet,
            modifier = Modifier.weight(1f)
        )
        StatMetricCard(
            label = "Monthly (30 Days)",
            value = AppDisplayFormatter.formatDuration(monthlySummary.totalWatchMillis),
            subtitle = "${monthlySummary.totalReels} reels watched",
            accentColor = BrandBlue,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FutureAnalysisCard(
    projections: FutureProjectionSnapshot
) {
    if (!projections.isAvailable) {
        SurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Text(
                text = AppDisplayFormatter.yearlyEstimateUnlockMessage(
                    recordedActiveDays = projections.recordedActiveDays,
                    requiredActiveDays = projections.requiredActiveDays
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            UsageProgressBar(
                progress = projections.recordedActiveDays.toFloat() /
                    projections.requiredActiveDays.coerceAtLeast(1).toFloat(),
                startColor = BrandViolet,
                endColor = BrandBlue
            )
        }
        return
    }

    val daysPerYearFormatted = AppDisplayFormatter.formatProjectionDays(projections.estimatedScrollingDaysPerYear)

    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = BrandViolet.copy(alpha = 0.45f)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, BrandViolet.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "At your current pace, you'll spend about $daysPerYearFormatted days a year watching reels.",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(14.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        ProjectionRow(
            horizon = "Next 7 Days",
            reels = projections.projected7DaysReels,
            watchMillis = projections.projected7DaysWatchMillis
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 10.dp)
        )
        ProjectionRow(
            horizon = "Next 30 Days",
            reels = projections.projected30DaysReels,
            watchMillis = projections.projected30DaysWatchMillis
        )
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(vertical = 10.dp)
        )
        ProjectionRow(
            horizon = "Next 365 Days",
            reels = projections.projected365DaysReels,
            watchMillis = projections.projected365DaysWatchMillis
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Based on your ${projections.trackedSpanDays}-day average (${String.format(Locale.getDefault(), "%.1f", projections.avgDailyReels)} reels · ${AppDisplayFormatter.formatDuration(projections.avgDailyWatchMillis)}/day).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProjectionRow(
    horizon: String,
    reels: Int,
    watchMillis: Long
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = horizon,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$reels reels",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = BrandViolet
            )
            Text(
                text = AppDisplayFormatter.formatDuration(watchMillis),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
