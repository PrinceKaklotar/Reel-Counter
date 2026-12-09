package com.prince.reelcounter.data.local

import com.prince.reelcounter.model.StatsPeriod
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Half-open epoch-millisecond interval `[startInclusiveMillis, endExclusiveMillis)`.
 */
data class TimeRange(
    val startInclusiveMillis: Long,
    val endExclusiveMillis: Long
)

/**
 * Computes calendar boundaries for [StatsPeriod] using the device's local timezone.
 */
class TimeRangeCalculator(
    private val nowMillisProvider: () -> Long = System::currentTimeMillis,
    private val zoneProvider: () -> ZoneId = ZoneId::systemDefault,
    private val firstDayOfWeekProvider: () -> DayOfWeek = {
        WeekFields.of(Locale.getDefault()).firstDayOfWeek
    }
) {
    /**
     * Returns the local-timezone [TimeRange] for [period], or `null` for [StatsPeriod.ALL_TIME].
     */
    fun rangeFor(period: StatsPeriod): TimeRange? {
        if (period == StatsPeriod.ALL_TIME) return null

        val zoneId = zoneProvider()
        val today = Instant.ofEpochMilli(nowMillisProvider())
            .atZone(zoneId)
            .toLocalDate()

        val (startDate, endDate) = when (period) {
            StatsPeriod.TODAY -> today to today.plusDays(1)
            StatsPeriod.WEEKLY -> {
                val weekStart = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeekProvider()))
                weekStart to weekStart.plusWeeks(1)
            }
            StatsPeriod.MONTHLY -> {
                val monthStart = today.withDayOfMonth(1)
                monthStart to monthStart.plusMonths(1)
            }
            StatsPeriod.ALL_TIME -> return null
        }

        return TimeRange(
            startInclusiveMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli(),
            endExclusiveMillis = endDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        )
    }
}
