package com.prince.reelcounter.data.local

import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.merge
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
 * Computes calendar boundaries for [StatsPeriod] using the device's local timezone and
 * observes boundary rollovers without polling.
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

    /**
     * Emits the active [TimeRange] for [period] and updates automatically at each calendar
     * boundary or when [systemTimeChanges] emits (date, clock, timezone, or screen wake).
     *
     * Uses exact boundary delays plus [distinctUntilChanged] so no polling or redundant
     * database re-queries occur.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeRangeFor(
        period: StatsPeriod,
        systemTimeChanges: Flow<Unit> = emptyFlow()
    ): Flow<TimeRange?> {
        if (period == StatsPeriod.ALL_TIME) return flowOf(null)

        return merge(
            flowOf(Unit),
            systemTimeChanges
        ).flatMapLatest {
            flow {
                while (true) {
                    val range = rangeFor(period)
                    emit(range)
                    if (range == null) break
                    val delayMillis = (range.endExclusiveMillis - nowMillisProvider())
                        .coerceAtLeast(1L)
                    delay(delayMillis)
                }
            }
        }.distinctUntilChanged()
    }
}
