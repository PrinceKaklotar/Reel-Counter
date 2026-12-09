package com.prince.reelcounter.ui.screens.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel backing the Analytics screen with period-switched totals and app-wise breakdowns.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    private val reelEventRepository: ReelEventRepository
) : ViewModel() {

    private val selectedPeriodFlow = MutableStateFlow(StatsPeriod.TODAY)

    val uiState: StateFlow<AnalyticsUiState> = selectedPeriodFlow
        .flatMapLatest { period ->
            combine(
                reelEventRepository.observeCountForPeriod(period),
                reelEventRepository.observeAppCountsForPeriod(period)
            ) { totalCount, appCounts ->
                AnalyticsUiState(
                    selectedPeriod = period,
                    totalCount = totalCount,
                    appCounts = appCounts,
                    isLoading = false
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AnalyticsUiState()
        )

    fun selectPeriod(period: StatsPeriod) {
        selectedPeriodFlow.value = period
    }
}
