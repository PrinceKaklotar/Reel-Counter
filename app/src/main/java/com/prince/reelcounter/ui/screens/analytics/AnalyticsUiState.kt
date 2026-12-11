package com.prince.reelcounter.ui.screens.analytics

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.FutureProjectionSnapshot
import com.prince.reelcounter.model.PeriodAnalyticsSnapshot
import com.prince.reelcounter.model.StatsPeriod

/**
 * UI state for the redesigned Analytics and Future Analysis screen.
 */
data class AnalyticsUiState(
    val selectedPeriod: StatsPeriod = StatsPeriod.TODAY,
    val totalCount: Int = 0,
    val appCounts: List<AppReelCount> = emptyList(),
    val periodSnapshot: PeriodAnalyticsSnapshot = PeriodAnalyticsSnapshot(),
    val weeklySummary: PeriodAnalyticsSnapshot = PeriodAnalyticsSnapshot(period = StatsPeriod.WEEKLY),
    val monthlySummary: PeriodAnalyticsSnapshot = PeriodAnalyticsSnapshot(period = StatsPeriod.MONTHLY),
    val futureProjections: FutureProjectionSnapshot = FutureProjectionSnapshot(),
    val isLoading: Boolean = true
)
