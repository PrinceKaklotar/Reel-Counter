package com.prince.reelcounter.ui.screens.home

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.ReelEvent

/**
 * UI state for the Home dashboard screen.
 */
data class HomeUiState(
    val isLoading: Boolean = true,
    val todayCount: Int = 0,
    val weeklyCount: Int = 0,
    val monthlyCount: Int = 0,
    val allTimeCount: Int = 0,
    val topAppsToday: List<AppReelCount> = emptyList(),
    val recentEvents: List<ReelEvent> = emptyList()
) {
    val hasAnyData: Boolean
        get() = allTimeCount > 0 || recentEvents.isNotEmpty()
}
