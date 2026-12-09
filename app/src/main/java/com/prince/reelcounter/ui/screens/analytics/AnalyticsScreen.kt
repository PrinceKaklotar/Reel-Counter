package com.prince.reelcounter.ui.screens.analytics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.ui.components.AppBreakdownRow
import com.prince.reelcounter.ui.components.EmptyStateView
import com.prince.reelcounter.ui.components.PeriodSelectorRow
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SectionHeader
import com.prince.reelcounter.ui.components.StatMetricCard
import com.prince.reelcounter.ui.components.SurfaceCard
import com.prince.reelcounter.ui.util.AppDisplayFormatter

/**
 * Analytics screen showing total and per-app breakdowns across Today, Weekly, Monthly, and All Time.
 */
@Composable
fun AnalyticsScreen(
    uiState: AnalyticsUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    ResponsiveScreenContainer(modifier = modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Analytics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Breakdown by time window and platform",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                PeriodSelectorRow(
                    selectedPeriod = uiState.selectedPeriod,
                    onPeriodSelected = onSelectPeriod
                )
            }

            item {
                val periodTitle = AppDisplayFormatter.periodLabel(uiState.selectedPeriod)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatMetricCard(
                        label = "$periodTitle Total",
                        value = uiState.totalCount.toString(),
                        subtitle = "Recorded reels",
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    StatMetricCard(
                        label = "Apps Tracked",
                        value = uiState.appCounts.size.toString(),
                        subtitle = if (uiState.appCounts.isEmpty()) "No apps yet" else "With activity",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SectionHeader(title = "App Breakdown")
            }

            if (uiState.appCounts.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No analytics for ${AppDisplayFormatter.periodLabel(uiState.selectedPeriod).lowercase()}",
                        message = "Switch time periods or check back after automatic reel detection records events."
                    )
                }
            } else {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            uiState.appCounts.forEach { appCount ->
                                AppBreakdownRow(
                                    item = appCount,
                                    totalCount = uiState.totalCount
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
