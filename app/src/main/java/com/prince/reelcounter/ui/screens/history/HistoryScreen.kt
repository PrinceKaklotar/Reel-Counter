package com.prince.reelcounter.ui.screens.history

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.prince.reelcounter.model.DailyUsageSummary
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.ui.components.AppBrandBadge
import com.prince.reelcounter.ui.components.EmptyStateView
import com.prince.reelcounter.ui.components.LoadingStateView
import com.prince.reelcounter.ui.components.PeriodSelectorRow
import com.prince.reelcounter.ui.components.PlatformSplitBar
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SectionHeader
import com.prince.reelcounter.ui.components.StatMetricCard
import com.prince.reelcounter.ui.components.SurfaceCard
import com.prince.reelcounter.ui.theme.BrandBlue
import com.prince.reelcounter.ui.theme.BrandViolet
import com.prince.reelcounter.ui.util.AppDisplayFormatter
import java.time.LocalDate

/**
 * Redesigned History screen displaying clean chronological daily usage summaries
 * (date-wise reels watched, watch time, and app-wise breakdown) without individual event clutter.
 */
@Composable
fun HistoryScreen(
    uiState: HistoryUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onSelectAppFilter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    ResponsiveScreenContainer(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Text(
                    text = "History",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                PeriodSelectorRow(
                    selectedPeriod = uiState.selectedPeriod,
                    onPeriodSelected = onSelectPeriod,
                    periods = listOf(
                        StatsPeriod.ALL_TIME,
                        StatsPeriod.TODAY,
                        StatsPeriod.WEEKLY,
                        StatsPeriod.MONTHLY
                    )
                )
            }

            if (uiState.availableApps.size > 1) {
                item {
                    AppFilterRow(
                        availableApps = uiState.availableApps,
                        selectedAppPackage = uiState.selectedAppPackage,
                        onSelectAppFilter = onSelectAppFilter
                    )
                }
            }

            if (uiState.isLoading) {
                item {
                    LoadingStateView()
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatMetricCard(
                            label = "Active Days",
                            value = uiState.dailySummaries.size.toString(),
                            subtitle = "${uiState.totalReels} reels total",
                            accentColor = BrandViolet,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "Total Watch Time",
                            value = AppDisplayFormatter.formatDuration(uiState.totalWatchMillis),
                            subtitle = AppDisplayFormatter.periodLabel(uiState.selectedPeriod),
                            accentColor = BrandBlue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    SectionHeader(
                        title = "Daily Summaries",
                        trailingContent = {
                            Text(
                                text = "${uiState.dailySummaries.size} days",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                }

                if (uiState.dailySummaries.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = "No usage history yet",
                            message = "Your daily reel counts and watch time will appear here."
                        )
                    }
                } else {
                    items(
                        items = uiState.dailySummaries,
                        key = { it.date.toString() }
                    ) { summary ->
                        DailyUsageSummaryCard(
                            summary = summary,
                            todayDate = uiState.todayDate
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyUsageSummaryCard(
    summary: DailyUsageSummary,
    todayDate: LocalDate
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = AppDisplayFormatter.formatHistoryDate(summary.date, todayDate),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${summary.totalReels} reels watched",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = AppDisplayFormatter.formatDuration(summary.totalWatchMillis),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        val hasIg = summary.instagramReels > 0 || summary.instagramWatchMillis > 0L
        val hasYt = summary.youtubeReels > 0 || summary.youtubeWatchMillis > 0L

        if (hasIg || hasYt) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (hasIg) {
                    DailyAppBreakdownLine(
                        packageName = SupportedApps.INSTAGRAM_PACKAGE,
                        reels = summary.instagramReels,
                        watchMillis = summary.instagramWatchMillis
                    )
                }
                if (hasYt) {
                    DailyAppBreakdownLine(
                        packageName = SupportedApps.YOUTUBE_PACKAGE,
                        reels = summary.youtubeReels,
                        watchMillis = summary.youtubeWatchMillis
                    )
                }
                if (hasIg && hasYt) {
                    Spacer(modifier = Modifier.height(2.dp))
                    PlatformSplitBar(
                        instagramValue = if (summary.totalWatchMillis > 0L) {
                            summary.instagramWatchMillis
                        } else {
                            summary.instagramReels.toLong()
                        },
                        youtubeValue = if (summary.totalWatchMillis > 0L) {
                            summary.youtubeWatchMillis
                        } else {
                            summary.youtubeReels.toLong()
                        },
                        instagramLabel = "Instagram",
                        youtubeLabel = "YouTube"
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyAppBreakdownLine(
    packageName: String,
    reels: Int,
    watchMillis: Long
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppBrandBadge(
            packageName = packageName,
            containerSize = 28.dp,
            iconSize = 16.dp
        )
        Text(
            text = AppDisplayFormatter.appLabel(packageName),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "$reels reels · ${AppDisplayFormatter.formatDuration(watchMillis)}",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun AppFilterRow(
    availableApps: List<String>,
    selectedAppPackage: String?,
    onSelectAppFilter: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppFilterChip(
            label = "All Apps",
            selected = selectedAppPackage == null,
            onClick = { onSelectAppFilter(null) }
        )
        availableApps.forEach { packageName ->
            AppFilterChip(
                label = AppDisplayFormatter.appLabel(packageName),
                selected = selectedAppPackage == packageName,
                onClick = { onSelectAppFilter(packageName) }
            )
        }
    }
}

@Composable
private fun AppFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}
