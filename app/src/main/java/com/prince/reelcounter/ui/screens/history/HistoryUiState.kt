package com.prince.reelcounter.ui.screens.history

import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod

/**
 * UI state for the History screen showing chronological reel events and active filters.
 */
data class HistoryUiState(
    val selectedPeriod: StatsPeriod = StatsPeriod.ALL_TIME,
    val selectedAppPackage: String? = null,
    val availableApps: List<String> = emptyList(),
    val events: List<ReelEvent> = emptyList(),
    val isLoading: Boolean = true
)
