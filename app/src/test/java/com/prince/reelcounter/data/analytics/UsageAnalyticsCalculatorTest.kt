package com.prince.reelcounter.data.analytics

import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.model.WatchSession
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.ui.util.AppDisplayFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class UsageAnalyticsCalculatorTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val todayDate = LocalDate.of(2026, 12, 10)
    private val nowMillis = ZonedDateTime.of(2026, 12, 10, 22, 0, 0, 0, zone)
        .toInstant().toEpochMilli()

    @Test
    fun emptyDataProducesZeroTotalsNullAveragesAndUnavailableProjections() {
        val snapshot = UsageAnalyticsCalculator.computePeriodSnapshot(
            period = StatsPeriod.WEEKLY,
            events = emptyList(),
            sessions = emptyList(),
            nowMillis = nowMillis,
            zoneId = zone
        )
        assertFalse(snapshot.hasAnyActivity)
        assertEquals(0, snapshot.totalReels)
        assertEquals(0L, snapshot.totalWatchMillis)
        assertEquals(7, snapshot.chartBuckets.size)
        assertNull(snapshot.averageDailyReels)
        assertNull(snapshot.averageDailyWatchMillis)
        assertNull(snapshot.mostUsedPlatformPackage)
        assertNull(snapshot.highestUsageDay)

        val projections = UsageAnalyticsCalculator.computeFutureProjections(
            events = emptyList(),
            sessions = emptyList(),
            nowMillis = nowMillis,
            zoneId = zone
        )
        assertFalse(projections.isAvailable)
        assertEquals(0, projections.recordedActiveDays)
    }

    @Test
    fun crossMidnightWatchSessionSplitsAccuratelyAcrossDaysAndHourlyBuckets() {
        val dec9Late = ZonedDateTime.of(2026, 12, 9, 23, 50, 0, 0, zone).toInstant().toEpochMilli()
        val dec10Early = ZonedDateTime.of(2026, 12, 10, 0, 15, 0, 0, zone).toInstant().toEpochMilli()

        val sessions = listOf(
            WatchSession(
                id = 1L,
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                startTimeMillis = dec9Late,
                endTimeMillis = dec10Early,
                durationMillis = dec10Early - dec9Late
            )
        )
        val events = listOf(
            ReelEvent(
                id = 1L,
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                timestamp = dec9Late + 60_000L,
                detectionMethod = "IG_REELS_ENTRY",
                confidence = 0.9f
            ),
            ReelEvent(
                id = 2L,
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                timestamp = dec10Early - 60_000L,
                detectionMethod = "IG_REELS_MEDIA_CHANGE",
                confidence = 0.9f
            )
        )

        val daily = UsageAnalyticsCalculator.buildDailySummaries(events, sessions, zone)
        assertEquals(2, daily.size)
        // Newest first: Dec 10 then Dec 9
        assertEquals(LocalDate.of(2026, 12, 10), daily[0].date)
        assertEquals(15 * 60_000L, daily[0].totalWatchMillis)
        assertEquals(1, daily[0].totalReels)

        assertEquals(LocalDate.of(2026, 12, 9), daily[1].date)
        assertEquals(10 * 60_000L, daily[1].totalWatchMillis)
        assertEquals(1, daily[1].totalReels)

        val todaySnapshot = UsageAnalyticsCalculator.computePeriodSnapshot(
            period = StatsPeriod.TODAY,
            events = events,
            sessions = sessions,
            nowMillis = nowMillis,
            zoneId = zone
        )
        assertEquals(24, todaySnapshot.chartBuckets.size)
        assertEquals(15 * 60_000L, todaySnapshot.totalWatchMillis)
        assertEquals(15 * 60_000L, todaySnapshot.chartBuckets[0].watchMillis)
        assertEquals(1, todaySnapshot.chartBuckets[0].reelsCount)
    }

    @Test
    fun filtersAcrossTodaySevenDaysThirtyDaysAndAllTimeComputeExactAverages() {
        val dec10 = ZonedDateTime.of(2026, 12, 10, 14, 0, 0, 0, zone).toInstant().toEpochMilli()
        val dec8 = ZonedDateTime.of(2026, 12, 8, 14, 0, 0, 0, zone).toInstant().toEpochMilli()
        val nov25 = ZonedDateTime.of(2026, 11, 25, 14, 0, 0, 0, zone).toInstant().toEpochMilli()
        val oct1 = ZonedDateTime.of(2026, 10, 1, 14, 0, 0, 0, zone).toInstant().toEpochMilli()

        val events = listOf(
            ReelEvent(1L, SupportedApps.INSTAGRAM_PACKAGE, dec10, "M", 0.9f),
            ReelEvent(2L, SupportedApps.YOUTUBE_PACKAGE, dec10 + 10_000L, "M", 0.9f),
            ReelEvent(3L, SupportedApps.INSTAGRAM_PACKAGE, dec8, "M", 0.9f),
            ReelEvent(4L, SupportedApps.YOUTUBE_PACKAGE, nov25, "M", 0.9f),
            ReelEvent(5L, SupportedApps.INSTAGRAM_PACKAGE, oct1, "M", 0.9f)
        )
        val sessions = listOf(
            WatchSession(1L, SupportedApps.INSTAGRAM_PACKAGE, dec10, dec10 + 600_000L, 600_000L),
            WatchSession(2L, SupportedApps.YOUTUBE_PACKAGE, dec10 + 700_000L, dec10 + 1_000_000L, 300_000L),
            WatchSession(3L, SupportedApps.INSTAGRAM_PACKAGE, dec8, dec8 + 1_200_000L, 1_200_000L),
            WatchSession(4L, SupportedApps.YOUTUBE_PACKAGE, nov25, nov25 + 1_800_000L, 1_800_000L),
            WatchSession(5L, SupportedApps.INSTAGRAM_PACKAGE, oct1, oct1 + 3_000_000L, 3_000_000L)
        )

        val today = UsageAnalyticsCalculator.computePeriodSnapshot(
            StatsPeriod.TODAY, events, sessions, nowMillis, zone
        )
        assertEquals(2, today.totalReels)
        assertEquals(900_000L, today.totalWatchMillis)
        assertEquals(SupportedApps.INSTAGRAM_PACKAGE, today.mostUsedPlatformPackage)
        assertNull(today.averageDailyReels) // single day never shows multi-day average

        val week = UsageAnalyticsCalculator.computePeriodSnapshot(
            StatsPeriod.WEEKLY, events, sessions, nowMillis, zone
        )
        assertEquals(7, week.chartBuckets.size)
        assertEquals(3, week.totalReels)
        assertEquals(2_100_000L, week.totalWatchMillis)
        // Overall history started Oct 1 (< Dec 4), so full 7-day window applies (including 0-usage days)
        assertEquals(7, week.effectiveDaysInAverage)
        assertEquals(3.0 / 7.0, week.averageDailyReels!!, 0.001)
        assertEquals(300_000L, week.averageDailyWatchMillis)
        assertEquals(LocalDate.of(2026, 12, 8), week.highestUsageDay?.date)

        val month = UsageAnalyticsCalculator.computePeriodSnapshot(
            StatsPeriod.MONTHLY, events, sessions, nowMillis, zone
        )
        assertEquals(30, month.chartBuckets.size)
        assertEquals(4, month.totalReels)
        assertEquals(3_900_000L, month.totalWatchMillis)
        // Overall history started Oct 1 (< Nov 11), so full 30-day window applies
        assertEquals(30, month.effectiveDaysInAverage)
        assertEquals(SupportedApps.YOUTUBE_PACKAGE, month.mostUsedPlatformPackage) // 2.1M YT vs 1.8M IG

        // When overall history starts inside the 30-day window (Nov 25), span is 16 days (Nov 25..Dec 10)
        val monthOnly = UsageAnalyticsCalculator.computePeriodSnapshot(
            StatsPeriod.MONTHLY,
            events.filterNot { it.id == 5L },
            sessions.filterNot { it.id == 5L },
            nowMillis,
            zone
        )
        assertEquals(16, monthOnly.effectiveDaysInAverage)

        val allTime = UsageAnalyticsCalculator.computePeriodSnapshot(
            StatsPeriod.ALL_TIME, events, sessions, nowMillis, zone
        )
        assertEquals(5, allTime.totalReels)
        assertEquals(6_900_000L, allTime.totalWatchMillis)
        // Oct 1..Dec 10 = 71 days -> bucketed cleanly into weekly blocks
        assertTrue(allTime.chartBuckets.size in 10..12)
        assertEquals(LocalDate.of(2026, 10, 1), allTime.highestUsageDay?.date)
    }

    @Test
    fun futureProjectionsRequireThreeActiveDaysAndComputeExactAnnualEstimates() {
        val day1 = ZonedDateTime.of(2026, 12, 7, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val day2 = ZonedDateTime.of(2026, 12, 8, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val day3 = ZonedDateTime.of(2026, 12, 9, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val day4 = ZonedDateTime.of(2026, 12, 10, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        // Only 2 active days -> insufficient history
        val twoDayProj = UsageAnalyticsCalculator.computeFutureProjections(
            events = listOf(
                ReelEvent(1L, SupportedApps.INSTAGRAM_PACKAGE, day3, "M", 0.9f),
                ReelEvent(2L, SupportedApps.INSTAGRAM_PACKAGE, day4, "M", 0.9f)
            ),
            sessions = listOf(
                WatchSession(1L, SupportedApps.INSTAGRAM_PACKAGE, day3, day3 + 600_000L, 600_000L),
                WatchSession(2L, SupportedApps.INSTAGRAM_PACKAGE, day4, day4 + 600_000L, 600_000L)
            ),
            nowMillis = nowMillis,
            zoneId = zone
        )
        assertFalse(twoDayProj.isAvailable)
        assertEquals(2, twoDayProj.recordedActiveDays)

        // 4 consecutive days (Dec 7..Dec 10), 40 reels total (10/day), 4h total (1h/day = 3,600,000 ms/day)
        val fourDayEvents = listOf(day1, day2, day3, day4).flatMapIndexed { dayIdx, ts ->
            (0 until 10).map { i ->
                ReelEvent((dayIdx * 10 + i + 1).toLong(), SupportedApps.INSTAGRAM_PACKAGE, ts + i * 1_000L, "M", 0.9f)
            }
        }
        val fourDaySessions = listOf(day1, day2, day3, day4).mapIndexed { idx, ts ->
            WatchSession((idx + 1).toLong(), SupportedApps.INSTAGRAM_PACKAGE, ts, ts + 3_600_000L, 3_600_000L)
        }

        val proj = UsageAnalyticsCalculator.computeFutureProjections(
            events = fourDayEvents,
            sessions = fourDaySessions,
            nowMillis = nowMillis,
            zoneId = zone
        )
        assertTrue(proj.isAvailable)
        assertEquals(4, proj.recordedActiveDays)
        assertEquals(4, proj.trackedSpanDays)
        assertEquals(10.0, proj.avgDailyReels, 0.001)
        assertEquals(3_600_000L, proj.avgDailyWatchMillis)
        assertEquals(70, proj.projected7DaysReels)
        assertEquals(300, proj.projected30DaysReels)
        assertEquals(3650, proj.projected365DaysReels)
        assertEquals(365L * 3_600_000L, proj.projected365DaysWatchMillis)
        // 365 hours / 24 hours = 15.2083 days
        assertEquals(365.0 / 24.0, proj.estimatedScrollingDaysPerYear, 0.01)
        assertNotNull(AppDisplayFormatter.formatProjectionDays(proj.estimatedScrollingDaysPerYear))
    }

    @Test
    fun displayFormatterFormatsDurationsAndHistoryDatesCleanly() {
        assertEquals("0m", AppDisplayFormatter.formatDuration(0L))
        assertEquals("45s", AppDisplayFormatter.formatDuration(45_000L))
        assertEquals("6m", AppDisplayFormatter.formatDuration(391_512L))
        assertEquals("2h", AppDisplayFormatter.formatDuration(7_200_000L))
        assertEquals("1h 24m", AppDisplayFormatter.formatDuration(5_040_000L))

        assertTrue(AppDisplayFormatter.formatHistoryDate(todayDate, todayDate).startsWith("Today"))
        assertTrue(AppDisplayFormatter.formatHistoryDate(todayDate.minusDays(1), todayDate).startsWith("Yesterday"))
    }
}
