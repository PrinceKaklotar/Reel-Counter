package com.prince.reelcounter.ui.screens.home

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.ui.components.AppBreakdownRow
import com.prince.reelcounter.ui.components.EmptyStateView
import com.prince.reelcounter.ui.components.ReelEventListItem
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SectionHeader
import com.prince.reelcounter.ui.components.StatMetricCard
import com.prince.reelcounter.ui.components.SurfaceCard

/**
 * Home dashboard displaying today's count, period overview, app breakdown, and recent activity.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    modifier: Modifier = Modifier
) {
    ResponsiveScreenContainer(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                HomeHeader()
            }

            item {
                TodayHeroCard(
                    todayCount = uiState.todayCount,
                    allTimeCount = uiState.allTimeCount
                )
            }

            item {
                PeriodOverviewGrid(
                    weeklyCount = uiState.weeklyCount,
                    monthlyCount = uiState.monthlyCount,
                    allTimeCount = uiState.allTimeCount
                )
            }

            item {
                SectionHeader(title = "Today by App")
            }

            if (uiState.topAppsToday.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No reels recorded today",
                        message = "Counts will appear automatically once platform reel detectors are configured."
                    )
                }
            } else {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            uiState.topAppsToday.forEach { appCount ->
                                AppBreakdownRow(
                                    item = appCount,
                                    totalCount = uiState.todayCount
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Recent Activity")
            }

            if (uiState.recentEvents.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No activity yet",
                        message = "Your locally detected reel events will appear here with timestamps and confidence."
                    )
                }
            } else {
                items(
                    items = uiState.recentEvents,
                    key = { it.id }
                ) { event ->
                    ReelEventListItem(event = event)
                }
            }
        }
    }
}

@Composable
private fun HomeHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "ReelCounter",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Offline short-form video awareness",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TodayHeroCard(
    todayCount: Int,
    allTimeCount: Int
) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        borderColor = MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Today's Reels",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "Local Room DB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = todayCount.toString(),
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (allTimeCount == 0) {
                "Automatic tracking detectors are not active yet."
            } else {
                "$allTimeCount total events recorded on this device"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PeriodOverviewGrid(
    weeklyCount: Int,
    monthlyCount: Int,
    allTimeCount: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatMetricCard(
            label = "This Week",
            value = weeklyCount.toString(),
            accentColor = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f)
        )
        StatMetricCard(
            label = "This Month",
            value = monthlyCount.toString(),
            accentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        StatMetricCard(
            label = "All Time",
            value = allTimeCount.toString(),
            accentColor = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.weight(1f)
        )
    }
}
