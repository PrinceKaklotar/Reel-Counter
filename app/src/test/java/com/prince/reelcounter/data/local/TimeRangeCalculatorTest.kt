package com.prince.reelcounter.data.local

import com.prince.reelcounter.model.StatsPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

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
}
