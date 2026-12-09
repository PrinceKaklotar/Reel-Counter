package com.prince.reelcounter.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel backing the Home screen with live summary counts and recent activity from [ReelEventRepository].
 */
class HomeViewModel(
    reelEventRepository: ReelEventRepository
) : ViewModel() {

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

    val uiState: StateFlow<HomeUiState> = combine(
        periodCountsFlow,
        reelEventRepository.observeAppCountsForPeriod(StatsPeriod.TODAY),
        reelEventRepository.observeRecentEvents(RECENT_EVENTS_LIMIT)
    ) { counts, topAppsToday, recentEvents ->
        HomeUiState(
            isLoading = false,
            todayCount = counts.today,
            weeklyCount = counts.weekly,
            monthlyCount = counts.monthly,
            allTimeCount = counts.allTime,
            topAppsToday = topAppsToday,
            recentEvents = recentEvents
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    private data class PeriodCounts(
        val today: Int,
        val weekly: Int,
        val monthly: Int,
        val allTime: Int
    )

    companion object {
        const val RECENT_EVENTS_LIMIT = 5
    }
}
