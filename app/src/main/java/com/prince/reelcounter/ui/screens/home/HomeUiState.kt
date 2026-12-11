package com.prince.reelcounter.ui.screens.home

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.model.PeriodAnalyticsSnapshot
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.SupportedApps

/**
 * UI state for the redesigned Home dashboard and integrated Watch Time section.
 */
data class HomeUiState(
    val isLoading: Boolean = true,
    val todayDateLabel: String = "",
    val todayCount: Int = 0,
    val weeklyCount: Int = 0,
    val monthlyCount: Int = 0,
    val allTimeCount: Int = 0,
    val todayWatchDurationMillis: Long = 0L,
    val allTimeWatchDurationMillis: Long = 0L,
    val emotion: EyeEmotion = EyeEmotion.FRESH,
    val topAppsToday: List<AppReelCount> = emptyList(),
    val appWatchDurationsToday: List<AppWatchDuration> = emptyList(),
    val recentEvents: List<ReelEvent> = emptyList(),
    val selectedWatchPeriod: StatsPeriod = StatsPeriod.WEEKLY,
    val watchTimeAnalytics: PeriodAnalyticsSnapshot = PeriodAnalyticsSnapshot(period = StatsPeriod.WEEKLY)
) {
    val hasAnyData: Boolean
        get() = allTimeCount > 0 || allTimeWatchDurationMillis > 0L || recentEvents.isNotEmpty()

    val instagramTodayCount: Int
        get() = topAppsToday.firstOrNull { it.appPackageName == SupportedApps.INSTAGRAM_PACKAGE }?.count ?: 0

    val youtubeTodayCount: Int
        get() = topAppsToday.firstOrNull { it.appPackageName == SupportedApps.YOUTUBE_PACKAGE }?.count ?: 0

    val instagramTodayWatchMillis: Long
        get() = appWatchDurationsToday
            .firstOrNull { it.appPackageName == SupportedApps.INSTAGRAM_PACKAGE }
            ?.totalDurationMillis ?: 0L

    val youtubeTodayWatchMillis: Long
        get() = appWatchDurationsToday
            .firstOrNull { it.appPackageName == SupportedApps.YOUTUBE_PACKAGE }
            ?.totalDurationMillis ?: 0L
}
