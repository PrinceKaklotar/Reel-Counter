package com.prince.reelcounter.data.local

import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class TimeRangeCalculatorTest {

    @Test
    fun allTimeReturnsNull() {
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { 1_700_000_000_000L },
            zoneProvider = { ZoneId.of("Asia/Kolkata") },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )

        assertNull(calculator.rangeFor(StatsPeriod.ALL_TIME))
    }

    @Test
    fun todayUsesLocalTimezoneMidnightBounds() {
        val zone = ZoneId.of("Asia/Kolkata")
        val now = ZonedDateTime.of(2026, 12, 9, 16, 30, 0, 0, zone)
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { now.toInstant().toEpochMilli() },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )

        val range = calculator.rangeFor(StatsPeriod.TODAY)!!

        val expectedStart = ZonedDateTime.of(2026, 12, 9, 0, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        val expectedEnd = ZonedDateTime.of(2026, 12, 10, 0, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expectedStart, range.startInclusiveMillis)
        assertEquals(expectedEnd, range.endExclusiveMillis)
    }

    @Test
    fun weeklyUsesConfiguredFirstDayOfWeekInLocalTimezone() {
        val zone = ZoneId.of("Asia/Kolkata")
        // 2026-12-09 is a Wednesday; Monday start -> 2026-12-07 .. 2026-12-14
        val now = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, zone)
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { now.toInstant().toEpochMilli() },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )

        val range = calculator.rangeFor(StatsPeriod.WEEKLY)!!

        val expectedStart = ZonedDateTime.of(2026, 12, 7, 0, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        val expectedEnd = ZonedDateTime.of(2026, 12, 14, 0, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expectedStart, range.startInclusiveMillis)
        assertEquals(expectedEnd, range.endExclusiveMillis)
    }

    @Test
    fun monthlyUsesCalendarMonthBoundsAcrossYearBoundary() {
        val zone = ZoneId.of("Asia/Kolkata")
        val now = ZonedDateTime.of(2026, 12, 31, 23, 59, 0, 0, zone)
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { now.toInstant().toEpochMilli() },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )

        val range = calculator.rangeFor(StatsPeriod.MONTHLY)!!

        val expectedStart = ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        val expectedEnd = ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        assertEquals(expectedStart, range.startInclusiveMillis)
        assertEquals(expectedEnd, range.endExclusiveMillis)
    }

    @Test
    fun todayHandlesDstSpringForwardDayLength() {
        val zone = ZoneId.of("America/New_York")
        // 2026-03-08 is DST spring-forward in America/New_York (23-hour day)
        val now = ZonedDateTime.of(2026, 3, 8, 12, 0, 0, 0, zone)
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { now.toInstant().toEpochMilli() },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.SUNDAY }
        )

        val range = calculator.rangeFor(StatsPeriod.TODAY)!!

        val expectedDurationMillis = 23L * 60L * 60L * 1000L
        assertEquals(expectedDurationMillis, range.endExclusiveMillis - range.startInclusiveMillis)
    }

    @Test
    fun observeRangeForRollsOverAtExactLocalMidnightWithoutPolling() = runTest {
        val zone = ZoneId.of("Asia/Kolkata")
        val initialTime = ZonedDateTime.of(2026, 12, 9, 23, 59, 50, 0, zone)
            .toInstant().toEpochMilli()
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { initialTime + testScheduler.currentTime },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )

        val emittedRanges = mutableListOf<TimeRange?>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            calculator.observeRangeFor(StatsPeriod.TODAY).collect { emittedRanges.add(it) }
        }

        // Initial Dec 9 range
        assertEquals(1, emittedRanges.size)
        val dec9Start = ZonedDateTime.of(2026, 12, 9, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        val dec10Start = ZonedDateTime.of(2026, 12, 10, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(TimeRange(dec9Start, dec10Start), emittedRanges[0])

        // 1ms before midnight: no polling, no duplicate emission
        advanceTimeBy(9_999L)
        runCurrent()
        assertEquals(1, emittedRanges.size)

        // Exact midnight: rolls over to Dec 10
        advanceTimeBy(1L)
        runCurrent()
        assertEquals(2, emittedRanges.size)
        val dec11Start = ZonedDateTime.of(2026, 12, 11, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(TimeRange(dec10Start, dec11Start), emittedRanges[1])

        job.cancel()
    }

    @Test
    fun observeRangeForReactsToTimezoneChangeAndDeduplicatesUnchangedSignals() = runTest {
        var currentZone = ZoneId.of("Asia/Kolkata")
        // 2026-12-09 20:00+05:30 (in Pacific/Auckland +13:00 this is already 2026-12-10 03:30)
        val fixedNow = ZonedDateTime.of(2026, 12, 9, 20, 0, 0, 0, currentZone)
            .toInstant().toEpochMilli()
        val timeChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

        val calculator = TimeRangeCalculator(
            nowMillisProvider = { fixedNow },
            zoneProvider = { currentZone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )

        val emittedRanges = mutableListOf<TimeRange?>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            calculator.observeRangeFor(StatsPeriod.TODAY, timeChanges).collect { emittedRanges.add(it) }
        }

        assertEquals(1, emittedRanges.size)

        // Signal without any date/timezone change should not re-emit
        timeChanges.tryEmit(Unit)
        runCurrent()
        assertEquals(1, emittedRanges.size)

        // Timezone changes across midnight into Dec 10
        currentZone = ZoneId.of("Pacific/Auckland")
        timeChanges.tryEmit(Unit)
        runCurrent()
        assertEquals(2, emittedRanges.size)

        val expectedAucklandStart = ZonedDateTime.of(2026, 12, 10, 0, 0, 0, 0, currentZone)
            .toInstant().toEpochMilli()
        val expectedAucklandEnd = ZonedDateTime.of(2026, 12, 11, 0, 0, 0, 0, currentZone)
            .toInstant().toEpochMilli()
        assertEquals(TimeRange(expectedAucklandStart, expectedAucklandEnd), emittedRanges[1])

        job.cancel()
    }
}
