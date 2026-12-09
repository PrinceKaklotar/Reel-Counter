package com.prince.reelcounter.ui.screens.history

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.ui.components.EmptyStateView
import com.prince.reelcounter.ui.components.PeriodSelectorRow
import com.prince.reelcounter.ui.components.ReelEventListItem
import com.prince.reelcounter.ui.components.ResponsiveScreenContainer
import com.prince.reelcounter.ui.components.SectionHeader
import com.prince.reelcounter.ui.util.AppDisplayFormatter

/**
 * History screen listing recorded reel events in reverse chronological order.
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "History",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Chronological log of locally detected reels",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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

            item {
                SectionHeader(
                    title = "Recorded Events",
                    trailingContent = {
                        Text(
                            text = "${uiState.events.size} total",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }

            if (uiState.events.isEmpty()) {
                item {
                    EmptyStateView(
                        title = "No reel history yet",
                        message = "When automatic detectors record reel events, each entry will appear here with its app, timestamp, method, and confidence."
                    )
                }
            } else {
                items(
                    items = uiState.events,
                    key = { it.id }
                ) { event ->
                    ReelEventListItem(event = event)
                }
            }
        }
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
