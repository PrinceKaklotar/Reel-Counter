package com.prince.reelcounter.overlay

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.tracking.SupportedApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate

class WatchTimeFormatterTest {

    @Test
    fun formatsWastedDurationInHoursAndMinutes() {
        assertEquals("You wasted: 0 hours 0 minutes today", WatchTimeFormatter.formatWastedToday(-500L))
        assertEquals("You wasted: 0 hours 0 minutes today", WatchTimeFormatter.formatWastedToday(0L))
        assertEquals("You wasted: 0 hours 0 minutes today", WatchTimeFormatter.formatWastedToday(59_999L))
        assertEquals("You wasted: 0 hours 1 minute today", WatchTimeFormatter.formatWastedToday(60_000L))
        assertEquals("You wasted: 0 hours 6 minutes today", WatchTimeFormatter.formatWastedToday(391_512L))
        assertEquals("You wasted: 1 hour 0 minutes today", WatchTimeFormatter.formatWastedToday(3_600_000L))
        assertEquals("You wasted: 2 hours 5 minutes today", WatchTimeFormatter.formatWastedToday(7_500_000L))
    }

    @Test
    fun mapsTodayDataIntoOverlayUiStateAcrossAllEmotionTiers() {
        val state = WatchTimeFormatter.fromTodayData(
            todayCount = 125,
            appCountsToday = listOf(
                AppReelCount(SupportedApps.INSTAGRAM_PACKAGE, 80),
                AppReelCount(SupportedApps.YOUTUBE_PACKAGE, 45),
                AppReelCount(SupportedApps.FACEBOOK_PACKAGE, 99)
            ),
            todayWatchDurationMillis = 4_920_000L, // 1h 22m
            localDate = LocalDate.of(2026, 12, 10)
        )

        assertEquals(125, state.todayCount)
        assertEquals(EyeEmotion.STRESSED, state.emotion)
        assertEquals("You wasted: 1 hour 22 minutes today", state.wastedTodayText)
        assertEquals(80, state.instagramTodayCount)
        assertEquals(45, state.youtubeTodayCount)
        assertEquals(LocalDate.of(2026, 12, 10), state.localDate)

        assertEquals(EyeEmotion.FRESH, WatchTimeFormatter.fromTodayData(0, emptyList(), 0L).emotion)
        assertEquals(EyeEmotion.RELAXED, WatchTimeFormatter.fromTodayData(20, emptyList(), 0L).emotion)
        assertEquals(EyeEmotion.TIRED, WatchTimeFormatter.fromTodayData(50, emptyList(), 0L).emotion)
        assertEquals(EyeEmotion.CRYING, WatchTimeFormatter.fromTodayData(200, emptyList(), 0L).emotion)
        assertEquals(EyeEmotion.OVERWHELMED, WatchTimeFormatter.fromTodayData(500, emptyList(), 0L).emotion)
    }

    @Test
    fun midnightDateChangeProducesResetStateForNewCalendarDate() {
        val beforeMidnight = WatchTimeFormatter.fromTodayData(
            todayCount = 60,
            appCountsToday = listOf(AppReelCount(SupportedApps.INSTAGRAM_PACKAGE, 60)),
            todayWatchDurationMillis = 600_000L,
            localDate = LocalDate.of(2026, 12, 10)
        )
        val afterMidnight = WatchTimeFormatter.fromTodayData(
            todayCount = 0,
            appCountsToday = emptyList(),
            todayWatchDurationMillis = 0L,
            localDate = LocalDate.of(2026, 12, 11)
        )

        assertNotEquals(beforeMidnight.localDate, afterMidnight.localDate)
        assertEquals(EyeEmotion.TIRED, beforeMidnight.emotion)
        assertEquals(EyeEmotion.FRESH, afterMidnight.emotion)
        assertEquals(0, afterMidnight.todayCount)
        assertEquals("You wasted: 0 hours 0 minutes today", afterMidnight.wastedTodayText)
    }
}
