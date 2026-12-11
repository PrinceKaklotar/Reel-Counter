package com.prince.reelcounter.ui.screens.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealityCheckCalculatorTest {

    @Test
    fun scrollingValidationRejectsZeroInvalidNegativeAndOver24Hours() {
        assertTrue(
            RealityCheckCalculator.validateScrollingInput("00", "00")
                is RealityCheckCalculator.ScrollingInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateScrollingInput("", "30")
                is RealityCheckCalculator.ScrollingInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateScrollingInput("1", "60")
                is RealityCheckCalculator.ScrollingInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateScrollingInput("25", "0")
                is RealityCheckCalculator.ScrollingInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateScrollingInput("24", "1")
                is RealityCheckCalculator.ScrollingInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateScrollingInput("-1", "10")
                is RealityCheckCalculator.ScrollingInputValidation.Invalid
        )

        val valid = RealityCheckCalculator.validateScrollingInput("2", "30")
        assertTrue(valid is RealityCheckCalculator.ScrollingInputValidation.Valid)
        val validResult = valid as RealityCheckCalculator.ScrollingInputValidation.Valid
        assertEquals(150, validResult.dailyMinutes)

        val maxValid = RealityCheckCalculator.validateScrollingInput("24", "0")
        assertTrue(maxValid is RealityCheckCalculator.ScrollingInputValidation.Valid)
        assertEquals(1440, (maxValid as RealityCheckCalculator.ScrollingInputValidation.Valid).dailyMinutes)
    }

    @Test
    fun scrollingStatsMatchPromptExamplesForTwoHoursThirtyMinutes() {
        // 2h 30m = 150 minutes = 9000 seconds -> 9000 / 25 = 360 reels/day
        val stats = RealityCheckCalculator.calculateScrollingStats(150)

        assertEquals(150, stats.dailyMinutes)
        assertEquals(9_000L, stats.dailySeconds)
        assertEquals(360, stats.estimatedReelsPerDay)
        assertEquals(1_050L, stats.weeklyMinutes)
        assertEquals(4_500L, stats.monthlyMinutes)
        assertEquals(54_750L, stats.yearlyMinutes)
        assertEquals(912.5, stats.yearlyHours, 1e-6)
        assertEquals(38.0208333, stats.yearlyDays, 1e-4)
        assertEquals(38, stats.yearlyRoundedDays)
        assertEquals("1 month 8 days", stats.yearlyCalendarLabel)
    }

    @Test
    fun estimatedReelsRoundsWholeNumbersCorrectly() {
        // 1 min = 60 sec / 25 = 2.4 -> 2 reels
        assertEquals(2, RealityCheckCalculator.calculateScrollingStats(1).estimatedReelsPerDay)
        // 2 min = 120 sec / 25 = 4.8 -> 5 reels
        assertEquals(5, RealityCheckCalculator.calculateScrollingStats(2).estimatedReelsPerDay)
    }

    @Test
    fun calendarConversionFollows30DayMonthsAnd365DayYearsPolicy() {
        assertEquals(
            "15 days",
            RealityCheckCalculator.formatCalendarBreakdown(
                RealityCheckCalculator.convertDaysToCalendarBreakdown(15)
            )
        )
        assertEquals(
            "1 month 15 days",
            RealityCheckCalculator.formatCalendarBreakdown(
                RealityCheckCalculator.convertDaysToCalendarBreakdown(45)
            )
        )
        assertEquals(
            "4 months",
            RealityCheckCalculator.formatCalendarBreakdown(
                RealityCheckCalculator.convertDaysToCalendarBreakdown(120)
            )
        )
        assertEquals(
            "5 months",
            RealityCheckCalculator.formatCalendarBreakdown(
                RealityCheckCalculator.convertDaysToCalendarBreakdown(150)
            )
        )
        assertEquals(
            "1 year 1 month 5 days",
            RealityCheckCalculator.formatCalendarBreakdown(
                RealityCheckCalculator.convertDaysToCalendarBreakdown(400)
            )
        )
        assertEquals(
            "1 year",
            RealityCheckCalculator.formatCalendarBreakdown(
                RealityCheckCalculator.convertDaysToCalendarBreakdown(365)
            )
        )
        assertEquals(
            "1 day",
            RealityCheckCalculator.formatCalendarBreakdown(
                RealityCheckCalculator.convertDaysToCalendarBreakdown(1)
            )
        )
    }

    @Test
    fun sleepValidationAndCalculationsSupportDecimalsAndBoundaries() {
        assertTrue(
            RealityCheckCalculator.validateSleepInput("")
                is RealityCheckCalculator.SleepInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateSleepInput("0")
                is RealityCheckCalculator.SleepInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateSleepInput("-7.5")
                is RealityCheckCalculator.SleepInputValidation.Invalid
        )
        assertTrue(
            RealityCheckCalculator.validateSleepInput("24.1")
                is RealityCheckCalculator.SleepInputValidation.Invalid
        )

        val valid = RealityCheckCalculator.validateSleepInput("7.5")
        assertTrue(valid is RealityCheckCalculator.SleepInputValidation.Valid)

        val sleepStats = RealityCheckCalculator.calculateSleepStats(7.5)
        assertEquals(7.5, sleepStats.dailySleepHours, 1e-6)
        assertEquals(52.5, sleepStats.weeklySleepHours, 1e-6)
        assertEquals(225.0, sleepStats.monthlySleepHours, 1e-6)
        assertEquals(2_737.5, sleepStats.yearlySleepHours, 1e-6)
        assertEquals(114.0625, sleepStats.yearlySleepDays, 1e-4)
        assertEquals(114, sleepStats.yearlyRoundedDays)
        assertEquals("3 months 24 days", sleepStats.yearlyCalendarLabel)
    }

    @Test
    fun yearPerspectiveComputes8760HourSplitAndPreventsNegativeRemainingTime() {
        // Normal case: 2h 30m/day scrolling (912.5h) + 7.5h/day sleep (2737.5h)
        val normal = RealityCheckCalculator.calculateYearPerspective(
            yearlyScrollingHours = 912.5,
            yearlySleepHours = 2_737.5
        )
        assertFalse(normal.exceedsYearCapacity)
        assertEquals(6_022.5, normal.totalRemainingAwakeHours, 1e-6)
        assertEquals(5_110.0, normal.remainingAwakeAfterScrollingHours, 1e-6)
        assertEquals(
            1f,
            normal.scrollingFraction + normal.sleepFraction + normal.remainingAwakeFraction,
            1e-4f
        )

        // Overflow case: 18h/day scrolling (6570h) + 8h/day sleep (2920h) = 9490h > 8760h
        val overflow = RealityCheckCalculator.calculateYearPerspective(
            yearlyScrollingHours = 6_570.0,
            yearlySleepHours = 2_920.0
        )
        assertTrue(overflow.exceedsYearCapacity)
        assertEquals(0.0, overflow.remainingAwakeAfterScrollingHours, 1e-6)
        assertEquals(0.0, overflow.remainingAwakeAfterScrollingDays, 1e-6)
        assertEquals("0 days", overflow.remainingAwakeCalendarLabel)
        assertEquals(0f, overflow.remainingAwakeFraction, 1e-6f)
        assertEquals(1f, overflow.scrollingFraction + overflow.sleepFraction, 1e-4f)
    }

    @Test
    fun habitSavingsCalculatesOneAndTwoHourReductionsAndCapsWhenUsageLower() {
        // User scrolls 3h/day (180m)
        val oneHour = RealityCheckCalculator.calculateHabitSavings(
            dailyScrollingMinutes = 180,
            reductionHoursPerDay = 1
        )
        assertFalse(oneHour.isCappedByCurrentUsage)
        assertEquals(365.0, oneHour.savedHoursPerYear, 1e-6)
        assertEquals(15.2083, oneHour.savedDaysPerYear, 1e-3)
        assertEquals("15 days", oneHour.savedCalendarLabel)

        val twoHours = RealityCheckCalculator.calculateHabitSavings(
            dailyScrollingMinutes = 180,
            reductionHoursPerDay = 2
        )
        assertFalse(twoHours.isCappedByCurrentUsage)
        assertEquals(730.0, twoHours.savedHoursPerYear, 1e-6)
        assertEquals(30.4167, twoHours.savedDaysPerYear, 1e-3)
        assertEquals("1 month", twoHours.savedCalendarLabel)

        // User scrolls only 45m/day, asks about -2h/day -> capped at 45m/day
        val capped = RealityCheckCalculator.calculateHabitSavings(
            dailyScrollingMinutes = 45,
            reductionHoursPerDay = 2
        )
        assertTrue(capped.isCappedByCurrentUsage)
        assertEquals(45, capped.effectiveSavedMinutesPerDay)
        assertEquals(273.75, capped.savedHoursPerYear, 1e-6)
        assertEquals("11 days", capped.savedCalendarLabel)
    }
}
