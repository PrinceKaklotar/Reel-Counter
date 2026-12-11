package com.prince.reelcounter.ui.screens.history

import com.prince.reelcounter.model.DailyUsageSummary
import com.prince.reelcounter.model.StatsPeriod
import java.time.LocalDate

/**
 * UI state for the redesigned History screen showing chronological daily usage summaries.
 */
data class HistoryUiState(
    val selectedPeriod: StatsPeriod = StatsPeriod.ALL_TIME,
    val selectedAppPackage: String? = null,
    val availableApps: List<String> = emptyList(),
    val dailySummaries: List<DailyUsageSummary> = emptyList(),
    val totalReels: Int = 0,
    val totalWatchMillis: Long = 0L,
    val todayDate: LocalDate = LocalDate.now(),
    val isLoading: Boolean = true
)
