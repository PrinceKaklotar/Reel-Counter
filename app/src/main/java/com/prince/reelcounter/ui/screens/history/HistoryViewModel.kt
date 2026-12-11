package com.prince.reelcounter.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prince.reelcounter.data.analytics.UsageAnalyticsCalculator
import com.prince.reelcounter.data.local.NoOpSystemTimeChangeSource
import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.repository.EmptyWatchTimeRepository
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.data.repository.WatchTimeRepository
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId

/**
 * ViewModel backing the History screen with date-wise daily usage summaries,
 * watch-time durations, and period/app filters.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val reelEventRepository: ReelEventRepository,
    private val watchTimeRepository: WatchTimeRepository = EmptyWatchTimeRepository,
    private val timeRangeCalculator: TimeRangeCalculator = TimeRangeCalculator(),
    systemTimeChangeSource: SystemTimeChangeSource = NoOpSystemTimeChangeSource,
    private val nowMillisProvider: () -> Long = System::currentTimeMillis,
    private val zoneProvider: () -> ZoneId = ZoneId::systemDefault
) : ViewModel() {

    private val selectedPeriodFlow = MutableStateFlow(StatsPeriod.ALL_TIME)
    private val selectedAppPackageFlow = MutableStateFlow<String?>(null)

    private val eventsForPeriodFlow = selectedPeriodFlow.flatMapLatest { period ->
        reelEventRepository.observeEventsForPeriod(period)
    }

    private val sessionsForPeriodFlow = selectedPeriodFlow.flatMapLatest { period ->
        watchTimeRepository.observeSessionsForPeriod(period)
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        selectedPeriodFlow,
        selectedAppPackageFlow,
        eventsForPeriodFlow,
        sessionsForPeriodFlow,
        timeRangeCalculator.observeRangeFor(StatsPeriod.TODAY, systemTimeChangeSource.timeChanges)
    ) { period, selectedApp, events, sessions, _ ->
        val zoneId = zoneProvider()
        val today = Instant.ofEpochMilli(nowMillisProvider()).atZone(zoneId).toLocalDate()
        val availableApps = (events.map { it.appPackageName } + sessions.map { it.appPackageName })
            .distinct()
            .sorted()
        val effectiveApp = selectedApp?.takeIf { it in availableApps }

        val dailySummaries = UsageAnalyticsCalculator.buildDailySummaries(
            events = events,
            sessions = sessions,
            zoneId = zoneId,
            appPackageFilter = effectiveApp
        )

        HistoryUiState(
            selectedPeriod = period,
            selectedAppPackage = effectiveApp,
            availableApps = availableApps,
            dailySummaries = dailySummaries,
            totalReels = dailySummaries.sumOf { it.totalReels },
            totalWatchMillis = dailySummaries.sumOf { it.totalWatchMillis },
            todayDate = today,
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
