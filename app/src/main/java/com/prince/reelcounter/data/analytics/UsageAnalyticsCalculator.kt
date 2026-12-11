package com.prince.reelcounter.data.analytics

import com.prince.reelcounter.model.ChartBucket
import com.prince.reelcounter.model.DailyUsageSummary
import com.prince.reelcounter.model.FutureProjectionSnapshot
import com.prince.reelcounter.model.PeriodAnalyticsSnapshot
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.model.WatchSession
import com.prince.reelcounter.tracking.SupportedApps
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pure, deterministic analytics engine deriving daily summaries, watch-time distributions,
 * hourly/daily chart series, and historical projections from local [ReelEvent] and [WatchSession] data.
 *
 * Handles sessions crossing local midnight by clipping durations strictly per calendar date and hour.
 */
object UsageAnalyticsCalculator {

    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val MAX_DAILY_ALL_TIME_BARS = 45

    private val shortDayOfWeekFormatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
    private val shortMonthDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val detailDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())
    private val hourDetailFormatter = DateTimeFormatter.ofPattern("h a", Locale.getDefault())

    /**
     * Groups all recorded events and sessions into per-day [DailyUsageSummary] entries sorted
     * newest-first, clipping any cross-midnight sessions to exact local day boundaries.
     */
    fun buildDailySummaries(
        events: List<ReelEvent>,
        sessions: List<WatchSession>,
        zoneId: ZoneId = ZoneId.systemDefault(),
        appPackageFilter: String? = null
    ): List<DailyUsageSummary> {
        val filteredEvents = if (appPackageFilter == null) {
            events
        } else {
            events.filter { it.appPackageName == appPackageFilter }
        }
        val filteredSessions = if (appPackageFilter == null) {
            sessions
        } else {
            sessions.filter { it.appPackageName == appPackageFilter }
        }

        val accumulators = linkedMapOf<LocalDate, MutableDayAccumulator>()

        for (event in filteredEvents) {
            val date = Instant.ofEpochMilli(event.timestamp).atZone(zoneId).toLocalDate()
            val acc = accumulators.getOrPut(date) { MutableDayAccumulator() }
            acc.totalReels++
            when (event.appPackageName) {
                SupportedApps.INSTAGRAM_PACKAGE -> acc.instagramReels++
                SupportedApps.YOUTUBE_PACKAGE -> acc.youtubeReels++
            }
        }

        for (session in filteredSessions) {
            val sessionEnd = max(session.endTimeMillis, session.startTimeMillis)
            if (sessionEnd <= session.startTimeMillis) continue

            var cursorDate = Instant.ofEpochMilli(session.startTimeMillis).atZone(zoneId).toLocalDate()
            val lastDate = Instant.ofEpochMilli(sessionEnd - 1L).atZone(zoneId).toLocalDate()

            while (!cursorDate.isAfter(lastDate)) {
                val dayStart = cursorDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val dayEnd = cursorDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val overlap = (min(sessionEnd, dayEnd) - max(session.startTimeMillis, dayStart))
                    .coerceAtLeast(0L)
                if (overlap > 0L) {
                    val acc = accumulators.getOrPut(cursorDate) { MutableDayAccumulator() }
                    acc.totalWatchMillis += overlap
                    when (session.appPackageName) {
                        SupportedApps.INSTAGRAM_PACKAGE -> acc.instagramWatchMillis += overlap
                        SupportedApps.YOUTUBE_PACKAGE -> acc.youtubeWatchMillis += overlap
                    }
                }
                cursorDate = cursorDate.plusDays(1)
            }
        }

        return accumulators.entries
            .map { (date, acc) ->
                DailyUsageSummary(
                    date = date,
                    totalReels = acc.totalReels,
                    totalWatchMillis = acc.totalWatchMillis,
                    instagramReels = acc.instagramReels,
                    instagramWatchMillis = acc.instagramWatchMillis,
                    youtubeReels = acc.youtubeReels,
                    youtubeWatchMillis = acc.youtubeWatchMillis
                )
            }
            .filter { it.hasActivity }
            .sortedByDescending { it.date }
    }

    /**
     * Computes complete analytics and chart buckets for [period] up to [nowMillis].
     */
    fun computePeriodSnapshot(
        period: StatsPeriod,
        events: List<ReelEvent>,
        sessions: List<WatchSession>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): PeriodAnalyticsSnapshot {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val allDaily = buildDailySummaries(events, sessions, zoneId)
        val byDate = allDaily.associateBy { it.date }
        val firstActiveDate = allDaily.minOfOrNull { it.date }

        val windowStartDate: LocalDate = when (period) {
            StatsPeriod.TODAY -> today
            StatsPeriod.WEEKLY -> today.minusDays(6)
            StatsPeriod.MONTHLY -> today.minusDays(29)
            StatsPeriod.ALL_TIME -> firstActiveDate ?: today
        }

        val matchingDays = allDaily.filter { !it.date.isBefore(windowStartDate) && !it.date.isAfter(today) }

        val totalReels = matchingDays.sumOf { it.totalReels }
        val totalWatchMillis = matchingDays.sumOf { it.totalWatchMillis }
        val instagramReels = matchingDays.sumOf { it.instagramReels }
        val instagramWatchMillis = matchingDays.sumOf { it.instagramWatchMillis }
        val youtubeReels = matchingDays.sumOf { it.youtubeReels }
        val youtubeWatchMillis = matchingDays.sumOf { it.youtubeWatchMillis }

        val chartBuckets = when (period) {
            StatsPeriod.TODAY -> buildHourlyBucketsForDate(today, events, sessions, zoneId)
            StatsPeriod.WEEKLY -> buildDailyBuckets(windowStartDate, today, byDate, showWeekdayLabel = true)
            StatsPeriod.MONTHLY -> buildDailyBuckets(windowStartDate, today, byDate, showWeekdayLabel = false)
            StatsPeriod.ALL_TIME -> buildAllTimeBuckets(windowStartDate, today, byDate)
        }

        val effectiveStartForAvg = if (firstActiveDate != null && firstActiveDate.isAfter(windowStartDate)) {
            firstActiveDate
        } else {
            windowStartDate
        }
        val spanDays = if (firstActiveDate == null || effectiveStartForAvg.isAfter(today)) {
            0
        } else {
            (ChronoUnit.DAYS.between(effectiveStartForAvg, today).toInt() + 1).coerceAtLeast(0)
        }

        val hasMultiDayAverage = period != StatsPeriod.TODAY && spanDays >= 2 && (totalReels > 0 || totalWatchMillis > 0L)
        val avgDailyReels = if (hasMultiDayAverage) totalReels.toDouble() / spanDays else null
        val avgDailyWatchMillis = if (hasMultiDayAverage) (totalWatchMillis.toDouble() / spanDays).roundToLong() else null

        val mostUsedPlatform = when {
            instagramWatchMillis == 0L && youtubeWatchMillis == 0L -> when {
                instagramReels > youtubeReels -> SupportedApps.INSTAGRAM_PACKAGE
                youtubeReels > instagramReels -> SupportedApps.YOUTUBE_PACKAGE
                instagramReels > 0 -> SupportedApps.INSTAGRAM_PACKAGE
                else -> null
            }
            instagramWatchMillis >= youtubeWatchMillis -> SupportedApps.INSTAGRAM_PACKAGE
            else -> SupportedApps.YOUTUBE_PACKAGE
        }

        val highestDay = matchingDays.maxWithOrNull(
            compareBy<DailyUsageSummary> { it.totalWatchMillis }
                .thenBy { it.totalReels }
                .thenBy { it.date }
        )

        return PeriodAnalyticsSnapshot(
            period = period,
            totalReels = totalReels,
            totalWatchMillis = totalWatchMillis,
            instagramReels = instagramReels,
            instagramWatchMillis = instagramWatchMillis,
            youtubeReels = youtubeReels,
            youtubeWatchMillis = youtubeWatchMillis,
            chartBuckets = chartBuckets,
            averageDailyReels = avgDailyReels,
            averageDailyWatchMillis = avgDailyWatchMillis,
            effectiveDaysInAverage = spanDays,
            mostUsedPlatformPackage = mostUsedPlatform,
            highestUsageDay = highestDay
        )
    }

    /**
     * Computes future projections strictly from recorded historical daily averages.
     * Requires at least [FutureProjectionSnapshot.MIN_ACTIVE_DAYS_FOR_PROJECTION] active days
     * so short initial samples do not produce misleading yearly estimates.
     */
    fun computeFutureProjections(
        events: List<ReelEvent>,
        sessions: List<WatchSession>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): FutureProjectionSnapshot {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val dailySummaries = buildDailySummaries(events, sessions, zoneId)
        val activeDays = dailySummaries.size
        val firstDate = dailySummaries.minOfOrNull { it.date }
        val spanDays = if (firstDate == null || firstDate.isAfter(today)) {
            0
        } else {
            (ChronoUnit.DAYS.between(firstDate, today).toInt() + 1).coerceAtLeast(1)
        }

        if (activeDays < FutureProjectionSnapshot.MIN_ACTIVE_DAYS_FOR_PROJECTION || spanDays <= 0) {
            return FutureProjectionSnapshot(
                isAvailable = false,
                recordedActiveDays = activeDays,
                trackedSpanDays = spanDays
            )
        }

        val totalReels = dailySummaries.sumOf { it.totalReels }
        val totalWatchMillis = dailySummaries.sumOf { it.totalWatchMillis }
        if (totalReels == 0 && totalWatchMillis == 0L) {
            return FutureProjectionSnapshot(
                isAvailable = false,
                recordedActiveDays = 0,
                trackedSpanDays = spanDays
            )
        }

        val avgDailyReels = totalReels.toDouble() / spanDays.toDouble()
        val avgDailyWatchMillis = totalWatchMillis.toDouble() / spanDays.toDouble()

        val projected365WatchMillis = (avgDailyWatchMillis * 365.0).roundToLong()
        val scrollingDaysPerYear = projected365WatchMillis.toDouble() / MILLIS_PER_DAY

        return FutureProjectionSnapshot(
            isAvailable = true,
            recordedActiveDays = activeDays,
            trackedSpanDays = spanDays,
            avgDailyReels = avgDailyReels,
            avgDailyWatchMillis = avgDailyWatchMillis.roundToLong(),
            projected7DaysReels = (avgDailyReels * 7.0).roundToInt(),
            projected7DaysWatchMillis = (avgDailyWatchMillis * 7.0).roundToLong(),
            projected30DaysReels = (avgDailyReels * 30.0).roundToInt(),
            projected30DaysWatchMillis = (avgDailyWatchMillis * 30.0).roundToLong(),
            projected365DaysReels = (avgDailyReels * 365.0).roundToInt(),
            projected365DaysWatchMillis = projected365WatchMillis,
            estimatedScrollingDaysPerYear = scrollingDaysPerYear
        )
    }

    private fun buildHourlyBucketsForDate(
        date: LocalDate,
        events: List<ReelEvent>,
        sessions: List<WatchSession>,
        zoneId: ZoneId
    ): List<ChartBucket> {
        val reelsByHour = IntArray(24)
        val watchByHour = LongArray(24)
        val dayStartMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val dayEndMillis = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

        for (event in events) {
            if (event.timestamp in dayStartMillis until dayEndMillis) {
                val hour = Instant.ofEpochMilli(event.timestamp).atZone(zoneId).hour
                reelsByHour[hour]++
            }
        }

        for (session in sessions) {
            val sessionEnd = max(session.endTimeMillis, session.startTimeMillis)
            if (sessionEnd <= dayStartMillis || session.startTimeMillis >= dayEndMillis) continue

            for (hour in 0..23) {
                val hourStart = date.atTime(hour, 0).atZone(zoneId).toInstant().toEpochMilli()
                val hourEnd = date.atTime(hour, 0).plusHours(1).atZone(zoneId).toInstant().toEpochMilli()
                val overlap = (min(sessionEnd, hourEnd) - max(session.startTimeMillis, hourStart))
                    .coerceAtLeast(0L)
                if (overlap > 0L) {
                    watchByHour[hour] += overlap
                }
            }
        }

        return (0..23).map { hour ->
            val axisLabel = when (hour) {
                0 -> "12a"
                6 -> "6a"
                12 -> "12p"
                18 -> "6p"
                23 -> "11p"
                else -> ""
            }
            val detail = LocalTime.of(hour, 0).format(hourDetailFormatter)
            ChartBucket(
                id = "h_$hour",
                axisLabel = axisLabel,
                detailLabel = detail,
                reelsCount = reelsByHour[hour],
                watchMillis = watchByHour[hour]
            )
        }
    }

    private fun buildDailyBuckets(
        startDate: LocalDate,
        endDate: LocalDate,
        byDate: Map<LocalDate, DailyUsageSummary>,
        showWeekdayLabel: Boolean
    ): List<ChartBucket> {
        val totalDays = (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1).coerceAtLeast(1)
        val result = ArrayList<ChartBucket>(totalDays)
        var cursor = startDate
        var index = 0
        while (!cursor.isAfter(endDate)) {
            val summary = byDate[cursor]
            val axisLabel = if (showWeekdayLabel) {
                cursor.format(shortDayOfWeekFormatter)
            } else {
                when {
                    index == 0 || index == totalDays - 1 || index % 7 == 0 -> cursor.format(shortMonthDayFormatter)
                    else -> ""
                }
            }
            result.add(
                ChartBucket(
                    id = cursor.toString(),
                    axisLabel = axisLabel,
                    detailLabel = cursor.format(detailDateFormatter),
                    reelsCount = summary?.totalReels ?: 0,
                    watchMillis = summary?.totalWatchMillis ?: 0L
                )
            )
            cursor = cursor.plusDays(1)
            index++
        }
        return result
    }

    private fun buildAllTimeBuckets(
        startDate: LocalDate,
        endDate: LocalDate,
        byDate: Map<LocalDate, DailyUsageSummary>
    ): List<ChartBucket> {
        val totalDays = (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1).coerceAtLeast(1)
        if (totalDays <= MAX_DAILY_ALL_TIME_BARS) {
            return buildDailyBuckets(
                startDate = startDate,
                endDate = endDate,
                byDate = byDate,
                showWeekdayLabel = totalDays <= 7
            )
        }

        // Aggregate into 7-day blocks for clean visual density over long historical spans.
        val buckets = mutableListOf<ChartBucket>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            val blockEnd = minOf(cursor.plusDays(6), endDate)
            var reels = 0
            var watchMillis = 0L
            var inner = cursor
            while (!inner.isAfter(blockEnd)) {
                val summary = byDate[inner]
                if (summary != null) {
                    reels += summary.totalReels
                    watchMillis += summary.totalWatchMillis
                }
                inner = inner.plusDays(1)
            }
            val startLabel = cursor.format(shortMonthDayFormatter)
            val detail = if (cursor == blockEnd) startLabel else "$startLabel – ${blockEnd.format(shortMonthDayFormatter)}"
            buckets.add(
                ChartBucket(
                    id = "w_$cursor",
                    axisLabel = startLabel,
                    detailLabel = detail,
                    reelsCount = reels,
                    watchMillis = watchMillis
                )
            )
            cursor = blockEnd.plusDays(1)
        }
        return buckets
    }

    private class MutableDayAccumulator {
        var totalReels: Int = 0
        var totalWatchMillis: Long = 0L
        var instagramReels: Int = 0
        var instagramWatchMillis: Long = 0L
        var youtubeReels: Int = 0
        var youtubeWatchMillis: Long = 0L
    }
}
