package com.prince.reelcounter.ui.screens.history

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
 * ViewModel backing the History screen with period and per-app event filtering.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val reelEventRepository: ReelEventRepository
) : ViewModel() {

    private val selectedPeriodFlow = MutableStateFlow(StatsPeriod.ALL_TIME)
    private val selectedAppPackageFlow = MutableStateFlow<String?>(null)

    private val eventsForPeriodFlow = selectedPeriodFlow.flatMapLatest { period ->
        reelEventRepository.observeEventsForPeriod(period)
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        selectedPeriodFlow,
        selectedAppPackageFlow,
        eventsForPeriodFlow
    ) { period, selectedApp, events ->
        val availableApps = events.map { it.appPackageName }.distinct().sorted()
        val effectiveApp = selectedApp?.takeIf { it in availableApps }
        val filteredEvents = if (effectiveApp == null) {
            events
        } else {
            events.filter { it.appPackageName == effectiveApp }
        }
        HistoryUiState(
            selectedPeriod = period,
            selectedAppPackage = effectiveApp,
            availableApps = availableApps,
            events = filteredEvents,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HistoryUiState()
    )

    fun selectPeriod(period: StatsPeriod) {
        selectedPeriodFlow.value = period
    }

    fun selectAppFilter(packageName: String?) {
        selectedAppPackageFlow.value = packageName
    }
}
