package com.prince.reelcounter.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prince.reelcounter.data.analytics.UsageAnalyticsCalculator
import com.prince.reelcounter.data.local.NoOpSystemTimeChangeSource
import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.repository.EmptyWatchTimeRepository
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.data.repository.WatchTimeRepository
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.ui.util.AppDisplayFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.ZoneId

/**
 * ViewModel backing the Home dashboard with live reel counts, brain emotion,
 * per-app today metrics, and filterable Watch Time Dashboard analytics.
 */
class HomeViewModel(
    reelEventRepository: ReelEventRepository,
    watchTimeRepository: WatchTimeRepository = EmptyWatchTimeRepository,
    private val timeRangeCalculator: TimeRangeCalculator = TimeRangeCalculator(),
    systemTimeChangeSource: SystemTimeChangeSource = NoOpSystemTimeChangeSource,
    private val nowMillisProvider: () -> Long = System::currentTimeMillis,
    private val zoneProvider: () -> ZoneId = ZoneId::systemDefault
) : ViewModel() {

    private val selectedWatchPeriodFlow = MutableStateFlow(StatsPeriod.WEEKLY)

    private val periodCountsFlow = combine(
        reelEventRepository.observeCountForPeriod(StatsPeriod.TODAY),
        reelEventRepository.observeCountForPeriod(StatsPeriod.WEEKLY),
        reelEventRepository.observeCountForPeriod(StatsPeriod.MONTHLY),
        reelEventRepository.observeCountForPeriod(StatsPeriod.ALL_TIME)
    ) { today, weekly, monthly, allTime ->
        PeriodCounts(
            today = today,
            weekly = weekly,
            monthly = monthly,
            allTime = allTime
        )
    }

    private val todayWatchMetricsFlow = combine(
        watchTimeRepository.observeTotalDurationForPeriod(StatsPeriod.TODAY),
        watchTimeRepository.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME),
        watchTimeRepository.observeAppDurationsForPeriod(StatsPeriod.TODAY)
    ) { todayDuration, allTimeDuration, appDurationsToday ->
        TodayWatchMetrics(
            todayWatchMillis = todayDuration,
            allTimeWatchMillis = allTimeDuration,
            appDurationsToday = appDurationsToday
        )
    }

    private val watchDashboardAnalyticsFlow = combine(
        selectedWatchPeriodFlow,
        reelEventRepository.observeAllEvents(),
        watchTimeRepository.observeAllSessions(),
        timeRangeCalculator.observeRangeFor(StatsPeriod.TODAY, systemTimeChangeSource.timeChanges)
    ) { watchPeriod, allEvents, allSessions, _ ->
        val nowMillis = nowMillisProvider()
        val zoneId = zoneProvider()
        val snapshot = UsageAnalyticsCalculator.computePeriodSnapshot(
            period = watchPeriod,
            events = allEvents,
            sessions = allSessions,
            nowMillis = nowMillis,
            zoneId = zoneId
        )
        WatchDashboardPayload(
            period = watchPeriod,
            todayDateLabel = AppDisplayFormatter.formatTodayHeaderDate(nowMillis, zoneId),
            snapshot = snapshot
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        periodCountsFlow,
        reelEventRepository.observeAppCountsForPeriod(StatsPeriod.TODAY),
        reelEventRepository.observeRecentEvents(RECENT_EVENTS_LIMIT),
        todayWatchMetricsFlow,
        watchDashboardAnalyticsFlow
    ) { counts, topAppsToday, recentEvents, watchMetrics, watchDashboard ->
        HomeUiState(
            isLoading = false,
            todayDateLabel = watchDashboard.todayDateLabel,
            todayCount = counts.today,
            weeklyCount = counts.weekly,
            monthlyCount = counts.monthly,
            allTimeCount = counts.allTime,
            todayWatchDurationMillis = watchMetrics.todayWatchMillis,
            allTimeWatchDurationMillis = watchMetrics.allTimeWatchMillis,
            emotion = EyeEmotion.fromTodayCount(counts.today),
            topAppsToday = topAppsToday,
            appWatchDurationsToday = watchMetrics.appDurationsToday,
            recentEvents = recentEvents,
            selectedWatchPeriod = watchDashboard.period,
            watchTimeAnalytics = watchDashboard.snapshot
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    fun selectWatchPeriod(period: StatsPeriod) {
        selectedWatchPeriodFlow.value = period
    }

    private data class PeriodCounts(
        val today: Int,
        val weekly: Int,
        val monthly: Int,
        val allTime: Int
    )

    private data class TodayWatchMetrics(
        val todayWatchMillis: Long,
        val allTimeWatchMillis: Long,
        val appDurationsToday: List<com.prince.reelcounter.model.AppWatchDuration>
    )

    private data class WatchDashboardPayload(
        val period: StatsPeriod,
        val todayDateLabel: String,
        val snapshot: com.prince.reelcounter.model.PeriodAnalyticsSnapshot
    )

    companion object {
        const val RECENT_EVENTS_LIMIT = 5
    }
}
