package com.prince.reelcounter.ui.screens.onboarding

import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pure, testable mathematical engine for the Reality Check onboarding calculations.
 *
 * All calendar conversions follow the illustrative 30-day month and 365-day year policy.
 * Estimated Reel counts remain strictly separate from real Room tracking records.
 */
object RealityCheckCalculator {

    const val HOURS_PER_DAY = 24
    const val MINUTES_PER_HOUR = 60
    const val SECONDS_PER_MINUTE = 60
    const val MAX_DAILY_MINUTES = HOURS_PER_DAY * MINUTES_PER_HOUR
    const val DAYS_PER_WEEK = 7
    const val DAYS_PER_MONTH = 30
    const val DAYS_PER_YEAR = 365
    const val HOURS_PER_YEAR = DAYS_PER_YEAR * HOURS_PER_DAY // 8,760
    const val ASSUMED_SECONDS_PER_REEL = 25

    data class CalendarBreakdown(
        val years: Int,
        val months: Int,
        val days: Int
    )

    sealed interface ScrollingInputValidation {
        data class Valid(
            val hours: Int,
            val minutes: Int,
            val dailyMinutes: Int
        ) : ScrollingInputValidation

        data class Invalid(val errorMessage: String) : ScrollingInputValidation
    }

    sealed interface SleepInputValidation {
        data class Valid(val dailySleepHours: Double) : SleepInputValidation
        data class Invalid(val errorMessage: String) : SleepInputValidation
    }

    data class ScrollingStats(
        val dailyMinutes: Int,
        val dailySeconds: Long,
        val estimatedReelsPerDay: Int,
        val weeklyMinutes: Long,
        val monthlyMinutes: Long,
        val yearlyMinutes: Long,
        val yearlyHours: Double,
        val yearlyDays: Double,
        val yearlyRoundedDays: Int,
        val yearlyCalendarLabel: String,
        val estimatedReelsPerWeek: Long,
        val estimatedReelsPerMonth: Long,
        val estimatedReelsPerYear: Long
    )

    data class SleepStats(
        val dailySleepHours: Double,
        val weeklySleepHours: Double,
        val monthlySleepHours: Double,
        val yearlySleepHours: Double,
        val yearlySleepDays: Double,
        val yearlyRoundedDays: Int,
        val yearlyCalendarLabel: String
    )

    data class YearPerspectiveStats(
        val yearlyScrollingHours: Double,
        val yearlySleepHours: Double,
        val totalRemainingAwakeHours: Double,
        val remainingAwakeAfterScrollingHours: Double,
        val remainingAwakeAfterScrollingDays: Double,
        val remainingAwakeCalendarLabel: String,
        val scrollingCalendarLabel: String,
        val sleepCalendarLabel: String,
        val scrollingFraction: Float,
        val sleepFraction: Float,
        val remainingAwakeFraction: Float,
        val exceedsYearCapacity: Boolean
    )

    data class HabitSavingsStats(
        val requestedReductionHoursPerDay: Int,
        val requestedReductionMinutesPerDay: Int,
        val effectiveSavedMinutesPerDay: Int,
        val isCappedByCurrentUsage: Boolean,
        val savedMinutesPerYear: Long,
        val savedHoursPerYear: Double,
        val savedDaysPerYear: Double,
        val savedRoundedDays: Int,
        val savedCalendarLabel: String
    )

    fun validateScrollingInput(
        hoursText: String,
        minutesText: String
    ): ScrollingInputValidation {
        val trimmedHours = hoursText.trim()
        val trimmedMinutes = minutesText.trim()
        if (trimmedHours.isEmpty() || trimmedMinutes.isEmpty()) {
            return ScrollingInputValidation.Invalid(
                "Please enter both hours and minutes."
            )
        }
        val hours = trimmedHours.toIntOrNull()
        val minutes = trimmedMinutes.toIntOrNull()
        if (hours == null || minutes == null) {
            return ScrollingInputValidation.Invalid(
                "Please enter valid numeric hours and minutes."
            )
        }
        if (hours < 0 || hours > HOURS_PER_DAY) {
            return ScrollingInputValidation.Invalid(
                "Hours must be between 0 and 24."
            )
        }
        if (minutes < 0 || minutes >= MINUTES_PER_HOUR) {
            return ScrollingInputValidation.Invalid(
                "Minutes must be between 0 and 59."
            )
        }
        val totalMinutes = hours * MINUTES_PER_HOUR + minutes
        if (totalMinutes > MAX_DAILY_MINUTES) {
            return ScrollingInputValidation.Invalid(
                "Total daily time cannot exceed 24 hours."
            )
        }
        if (totalMinutes <= 0) {
            return ScrollingInputValidation.Invalid(
                "Please enter at least 1 minute of daily scrolling."
            )
        }
        return ScrollingInputValidation.Valid(
            hours = hours,
            minutes = minutes,
            dailyMinutes = totalMinutes
        )
    }

    fun validateSleepInput(sleepHoursText: String): SleepInputValidation {
        val trimmed = sleepHoursText.trim()
        if (trimmed.isEmpty()) {
            return SleepInputValidation.Invalid(
                "Please enter how many hours you sleep each day."
            )
        }
        val parsed = trimmed.toDoubleOrNull()
        if (parsed == null || !parsed.isFinite()) {
            return SleepInputValidation.Invalid(
                "Please enter a valid number of sleep hours (for example 7.5)."
            )
        }
        if (parsed <= 0.0) {
            return SleepInputValidation.Invalid(
                "Sleep duration must be greater than 0 hours."
            )
        }
        if (parsed > HOURS_PER_DAY.toDouble()) {
            return SleepInputValidation.Invalid(
                "Daily sleep duration cannot exceed 24 hours."
            )
        }
        return SleepInputValidation.Valid(parsed)
    }

    fun calculateScrollingStats(dailyMinutes: Int): ScrollingStats {
        val safeDailyMinutes = dailyMinutes.coerceIn(1, MAX_DAILY_MINUTES)
        val dailySeconds = safeDailyMinutes.toLong() * SECONDS_PER_MINUTE
        val estimatedReelsPerDay = (dailySeconds.toDouble() / ASSUMED_SECONDS_PER_REEL).roundToInt()

        val weeklyMinutes = safeDailyMinutes.toLong() * DAYS_PER_WEEK
        val monthlyMinutes = safeDailyMinutes.toLong() * DAYS_PER_MONTH
        val yearlyMinutes = safeDailyMinutes.toLong() * DAYS_PER_YEAR
        val yearlyHours = yearlyMinutes.toDouble() / MINUTES_PER_HOUR
        val yearlyDays = yearlyHours / HOURS_PER_DAY
        val yearlyRoundedDays = yearlyDays.roundToInt()

        return ScrollingStats(
            dailyMinutes = safeDailyMinutes,
            dailySeconds = dailySeconds,
            estimatedReelsPerDay = estimatedReelsPerDay,
            weeklyMinutes = weeklyMinutes,
            monthlyMinutes = monthlyMinutes,
            yearlyMinutes = yearlyMinutes,
            yearlyHours = yearlyHours,
            yearlyDays = yearlyDays,
            yearlyRoundedDays = yearlyRoundedDays,
            yearlyCalendarLabel = formatDurationFromDays(yearlyDays, fallbackHours = yearlyHours),
            estimatedReelsPerWeek = ((weeklyMinutes * SECONDS_PER_MINUTE).toDouble() / ASSUMED_SECONDS_PER_REEL).roundToLong(),
            estimatedReelsPerMonth = ((monthlyMinutes * SECONDS_PER_MINUTE).toDouble() / ASSUMED_SECONDS_PER_REEL).roundToLong(),
            estimatedReelsPerYear = ((yearlyMinutes * SECONDS_PER_MINUTE).toDouble() / ASSUMED_SECONDS_PER_REEL).roundToLong()
        )
    }

    fun calculateSleepStats(dailySleepHours: Double): SleepStats {
        val safeDailyHours = dailySleepHours.coerceIn(0.01, HOURS_PER_DAY.toDouble())
        val weeklySleepHours = safeDailyHours * DAYS_PER_WEEK
        val monthlySleepHours = safeDailyHours * DAYS_PER_MONTH
        val yearlySleepHours = safeDailyHours * DAYS_PER_YEAR
        val yearlySleepDays = yearlySleepHours / HOURS_PER_DAY
        val yearlyRoundedDays = yearlySleepDays.roundToInt()

        return SleepStats(
            dailySleepHours = safeDailyHours,
            weeklySleepHours = weeklySleepHours,
            monthlySleepHours = monthlySleepHours,
            yearlySleepHours = yearlySleepHours,
            yearlySleepDays = yearlySleepDays,
            yearlyRoundedDays = yearlyRoundedDays,
            yearlyCalendarLabel = formatDurationFromDays(yearlySleepDays, fallbackHours = yearlySleepHours)
        )
    }

    fun calculateYearPerspective(
        yearlyScrollingHours: Double,
        yearlySleepHours: Double
    ): YearPerspectiveStats {
        val safeScrollingHours = yearlyScrollingHours.coerceAtLeast(0.0)
        val safeSleepHours = yearlySleepHours.coerceAtLeast(0.0)
        val rawRemainingAfterSleep = HOURS_PER_YEAR - safeSleepHours
        val rawRemainingAfterScrolling = rawRemainingAfterSleep - safeScrollingHours
        val exceedsCapacity = rawRemainingAfterScrolling < -1e-6

        val safeRemainingAfterSleep = rawRemainingAfterSleep.coerceAtLeast(0.0)
        val safeRemainingAfterScrolling = rawRemainingAfterScrolling.coerceAtLeast(0.0)
        val remainingDays = safeRemainingAfterScrolling / HOURS_PER_DAY

        val (scrollingFraction, sleepFraction, remainingFraction) = if (exceedsCapacity) {
            val totalEntered = (safeScrollingHours + safeSleepHours).coerceAtLeast(1.0)
            Triple(
                (safeScrollingHours / totalEntered).toFloat().coerceIn(0f, 1f),
                (safeSleepHours / totalEntered).toFloat().coerceIn(0f, 1f),
                0f
            )
        } else {
            Triple(
                (safeScrollingHours / HOURS_PER_YEAR).toFloat().coerceIn(0f, 1f),
                (safeSleepHours / HOURS_PER_YEAR).toFloat().coerceIn(0f, 1f),
                (safeRemainingAfterScrolling / HOURS_PER_YEAR).toFloat().coerceIn(0f, 1f)
            )
        }

        val scrollingDays = safeScrollingHours / HOURS_PER_DAY
        val sleepDays = safeSleepHours / HOURS_PER_DAY

        return YearPerspectiveStats(
            yearlyScrollingHours = safeScrollingHours,
            yearlySleepHours = safeSleepHours,
            totalRemainingAwakeHours = safeRemainingAfterSleep,
            remainingAwakeAfterScrollingHours = safeRemainingAfterScrolling,
            remainingAwakeAfterScrollingDays = remainingDays,
            remainingAwakeCalendarLabel = if (safeRemainingAfterScrolling <= 0.0) {
                "0 days"
            } else {
                formatDurationFromDays(remainingDays, fallbackHours = safeRemainingAfterScrolling)
            },
            scrollingCalendarLabel = formatDurationFromDays(scrollingDays, fallbackHours = safeScrollingHours),
            sleepCalendarLabel = formatDurationFromDays(sleepDays, fallbackHours = safeSleepHours),
            scrollingFraction = scrollingFraction,
            sleepFraction = sleepFraction,
            remainingAwakeFraction = remainingFraction,
            exceedsYearCapacity = exceedsCapacity
        )
    }

    fun calculateHabitSavings(
        dailyScrollingMinutes: Int,
        reductionHoursPerDay: Int
    ): HabitSavingsStats {
        val safeReductionHours = reductionHoursPerDay.coerceIn(1, HOURS_PER_DAY)
        val requestedReductionMinutes = safeReductionHours * MINUTES_PER_HOUR
        val safeDailyMinutes = dailyScrollingMinutes.coerceAtLeast(0)
        val effectiveSavedMinutesPerDay = minOf(requestedReductionMinutes, safeDailyMinutes)
        val isCapped = safeDailyMinutes < requestedReductionMinutes

        val savedMinutesPerYear = effectiveSavedMinutesPerDay.toLong() * DAYS_PER_YEAR
        val savedHoursPerYear = savedMinutesPerYear.toDouble() / MINUTES_PER_HOUR
        val savedDaysPerYear = savedHoursPerYear / HOURS_PER_DAY
        val savedRoundedDays = savedDaysPerYear.roundToInt()

        return HabitSavingsStats(
            requestedReductionHoursPerDay = safeReductionHours,
            requestedReductionMinutesPerDay = requestedReductionMinutes,
            effectiveSavedMinutesPerDay = effectiveSavedMinutesPerDay,
            isCappedByCurrentUsage = isCapped,
            savedMinutesPerYear = savedMinutesPerYear,
            savedHoursPerYear = savedHoursPerYear,
            savedDaysPerYear = savedDaysPerYear,
            savedRoundedDays = savedRoundedDays,
            savedCalendarLabel = formatDurationFromDays(savedDaysPerYear, fallbackHours = savedHoursPerYear)
        )
    }

    /**
     * Converts a whole day count using:
     * - < 30 days: days only
     * - 30..364 days: months (30 days) and remaining days
     * - >= 365 days: years (365 days), months (30 days), and remaining days
     */
    fun convertDaysToCalendarBreakdown(wholeDays: Int): CalendarBreakdown {
        val safeDays = wholeDays.coerceAtLeast(0)
        return when {
            safeDays < DAYS_PER_MONTH -> CalendarBreakdown(
                years = 0,
                months = 0,
                days = safeDays
            )
            safeDays < DAYS_PER_YEAR -> CalendarBreakdown(
                years = 0,
                months = safeDays / DAYS_PER_MONTH,
                days = safeDays % DAYS_PER_MONTH
            )
            else -> {
                val years = safeDays / DAYS_PER_YEAR
                val remainingAfterYears = safeDays % DAYS_PER_YEAR
                CalendarBreakdown(
                    years = years,
                    months = remainingAfterYears / DAYS_PER_MONTH,
                    days = remainingAfterYears % DAYS_PER_MONTH
                )
            }
        }
    }

    fun formatCalendarBreakdown(breakdown: CalendarBreakdown): String {
        val parts = buildList {
            if (breakdown.years > 0) {
                add(if (breakdown.years == 1) "1 year" else "${breakdown.years} years")
            }
            if (breakdown.months > 0) {
                add(if (breakdown.months == 1) "1 month" else "${breakdown.months} months")
            }
            if (breakdown.days > 0 || isEmpty()) {
                add(if (breakdown.days == 1) "1 day" else "${breakdown.days} days")
            }
        }
        return parts.joinToString(" ")
    }

    fun formatDurationFromDays(
        days: Double,
        fallbackHours: Double = days * HOURS_PER_DAY
    ): String {
        val safeDays = days.coerceAtLeast(0.0)
        val roundedDays = safeDays.roundToInt()
        if (roundedDays >= 1) {
            return formatCalendarBreakdown(convertDaysToCalendarBreakdown(roundedDays))
        }
        val safeHours = fallbackHours.coerceAtLeast(0.0)
        if (safeHours >= 1.0) {
            return "${formatDecimal(safeHours)} hours"
        }
        val minutes = (safeHours * MINUTES_PER_HOUR).roundToInt().coerceAtLeast(1)
        return if (minutes == 1) "1 minute" else "$minutes minutes"
    }

    fun formatMinutesAsHoursMinutes(totalMinutes: Long): String {
        val safeMinutes = totalMinutes.coerceAtLeast(0L)
        val hours = safeMinutes / MINUTES_PER_HOUR
        val minutes = safeMinutes % MINUTES_PER_HOUR
        return when {
            hours == 0L -> "${minutes}m"
            minutes == 0L -> "${formatWholeNumber(hours)}h"
            else -> "${formatWholeNumber(hours)}h ${minutes}m"
        }
    }

    fun formatHours(hours: Double): String {
        val safe = hours.coerceAtLeast(0.0)
        return "${formatDecimal(safe)} hrs"
    }

    fun formatDecimal(value: Double): String {
        val roundedHundredth = (value * 100.0).roundToLong()
        return when {
            roundedHundredth % 100L == 0L -> formatWholeNumber(roundedHundredth / 100L)
            roundedHundredth % 10L == 0L -> String.format(Locale.US, "%,.1f", roundedHundredth / 100.0)
            else -> String.format(Locale.US, "%,.2f", roundedHundredth / 100.0)
        }
    }

    fun formatWholeNumber(value: Long): String {
        return String.format(Locale.US, "%,d", value)
    }

    fun formatWholeNumber(value: Int): String {
        return String.format(Locale.US, "%,d", value)
    }
}
