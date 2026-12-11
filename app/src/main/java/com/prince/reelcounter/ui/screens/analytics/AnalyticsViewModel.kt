package com.prince.reelcounter.ui.screens.analytics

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
import java.time.ZoneId

/**
 * ViewModel backing the Analytics screen with daily reels/watch-time trends,
 * Instagram vs YouTube comparisons, 7/30-day summaries, and Future Analysis projections.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModel(
    private val reelEventRepository: ReelEventRepository,
    private val watchTimeRepository: WatchTimeRepository = EmptyWatchTimeRepository,
    private val timeRangeCalculator: TimeRangeCalculator = TimeRangeCalculator(),
    systemTimeChangeSource: SystemTimeChangeSource = NoOpSystemTimeChangeSource,
    private val nowMillisProvider: () -> Long = System::currentTimeMillis,
    private val zoneProvider: () -> ZoneId = ZoneId::systemDefault
) : ViewModel() {

    private val selectedPeriodFlow = MutableStateFlow(StatsPeriod.TODAY)

    private val periodCountsFlow = selectedPeriodFlow.flatMapLatest { period ->
        combine(
            reelEventRepository.observeCountForPeriod(period),
            reelEventRepository.observeAppCountsForPeriod(period)
        ) { totalCount, appCounts ->
            totalCount to appCounts
        }
    }

    private val fullAnalyticsFlow = combine(
        selectedPeriodFlow,
        reelEventRepository.observeAllEvents(),
        watchTimeRepository.observeAllSessions(),
        timeRangeCalculator.observeRangeFor(StatsPeriod.TODAY, systemTimeChangeSource.timeChanges)
    ) { period, events, sessions, _ ->
        val nowMillis = nowMillisProvider()
        val zoneId = zoneProvider()
        ComputedAnalyticsBundle(
            selectedPeriod = period,
            periodSnapshot = UsageAnalyticsCalculator.computePeriodSnapshot(
                period = period,
                events = events,
                sessions = sessions,
                nowMillis = nowMillis,
                zoneId = zoneId
            ),
            weeklySummary = UsageAnalyticsCalculator.computePeriodSnapshot(
                period = StatsPeriod.WEEKLY,
                events = events,
                sessions = sessions,
                nowMillis = nowMillis,
                zoneId = zoneId
            ),
            monthlySummary = UsageAnalyticsCalculator.computePeriodSnapshot(
                period = StatsPeriod.MONTHLY,
                events = events,
                sessions = sessions,
                nowMillis = nowMillis,
                zoneId = zoneId
            ),
            futureProjections = UsageAnalyticsCalculator.computeFutureProjections(
                events = events,
                sessions = sessions,
                nowMillis = nowMillis,
                zoneId = zoneId
            )
        )
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        periodCountsFlow,
        fullAnalyticsFlow
    ) { (totalCount, appCounts), bundle ->
        AnalyticsUiState(
            selectedPeriod = bundle.selectedPeriod,
            totalCount = totalCount,
            appCounts = appCounts,
            periodSnapshot = bundle.periodSnapshot,
            weeklySummary = bundle.weeklySummary,
            monthlySummary = bundle.monthlySummary,
            futureProjections = bundle.futureProjections,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AnalyticsUiState()
    )

    fun selectPeriod(period: StatsPeriod) {
        selectedPeriodFlow.value = period
    }

    private data class ComputedAnalyticsBundle(
        val selectedPeriod: StatsPeriod,
        val periodSnapshot: com.prince.reelcounter.model.PeriodAnalyticsSnapshot,
        val weeklySummary: com.prince.reelcounter.model.PeriodAnalyticsSnapshot,
        val monthlySummary: com.prince.reelcounter.model.PeriodAnalyticsSnapshot,
        val futureProjections: com.prince.reelcounter.model.FutureProjectionSnapshot
    )
}
