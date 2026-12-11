package com.prince.reelcounter.overlay

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.tracking.SupportedApps
import java.time.LocalDate

/**
 * Immutable UI state rendered by the floating brain pill and click information panel.
 */
data class OverlayUiState(
    val todayCount: Int = 0,
    val emotion: EyeEmotion = EyeEmotion.FRESH,
    val todayWatchDurationMillis: Long = 0L,
    val wastedTodayText: String = WatchTimeFormatter.formatWastedToday(0L),
    val instagramTodayCount: Int = 0,
    val youtubeTodayCount: Int = 0,
    val localDate: LocalDate = LocalDate.now()
)

/**
 * Pure formatting and mapping helpers for the floating brain overlay and info panel.
 */
object WatchTimeFormatter {

    fun formatWastedToday(durationMillis: Long): String {
        val safeMillis = durationMillis.coerceAtLeast(0L)
        val totalMinutes = safeMillis / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        val hourLabel = if (hours == 1L) "hour" else "hours"
        val minuteLabel = if (minutes == 1L) "minute" else "minutes"
        return "You wasted: $hours $hourLabel $minutes $minuteLabel today"
    }

    fun fromTodayData(
        todayCount: Int,
        appCountsToday: List<AppReelCount>,
        todayWatchDurationMillis: Long,
        localDate: LocalDate = LocalDate.now()
    ): OverlayUiState {
        val safeTotal = todayCount.coerceAtLeast(0)
        val safeDuration = todayWatchDurationMillis.coerceAtLeast(0L)
        val instagramCount = appCountsToday
            .firstOrNull { it.appPackageName == SupportedApps.INSTAGRAM_PACKAGE }
            ?.count
            ?.coerceAtLeast(0)
            ?: 0
        val youtubeCount = appCountsToday
            .firstOrNull { it.appPackageName == SupportedApps.YOUTUBE_PACKAGE }
            ?.count
            ?.coerceAtLeast(0)
            ?: 0

        return OverlayUiState(
            todayCount = safeTotal,
            emotion = EyeEmotion.fromTodayCount(safeTotal),
            todayWatchDurationMillis = safeDuration,
            wastedTodayText = formatWastedToday(safeDuration),
            instagramTodayCount = instagramCount,
            youtubeTodayCount = youtubeCount,
            localDate = localDate
        )
    }
}
