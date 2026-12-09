package com.prince.reelcounter.ui.screens.analytics

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.StatsPeriod

/**
 * UI state for the Analytics screen across selectable time windows.
 */
data class AnalyticsUiState(
    val selectedPeriod: StatsPeriod = StatsPeriod.TODAY,
    val totalCount: Int = 0,
    val appCounts: List<AppReelCount> = emptyList(),
    val isLoading: Boolean = true
)
