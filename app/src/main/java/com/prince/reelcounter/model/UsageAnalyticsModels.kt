package com.prince.reelcounter.model

import java.time.LocalDate

/**
 * Aggregated usage metrics for a single local calendar date.
 */
data class DailyUsageSummary(
    val date: LocalDate,
    val totalReels: Int,
    val totalWatchMillis: Long,
    val instagramReels: Int,
    val instagramWatchMillis: Long,
    val youtubeReels: Int,
    val youtubeWatchMillis: Long
) {
    val hasActivity: Boolean
        get() = totalReels > 0 || totalWatchMillis > 0L
}

/**
 * Single bar/point in a time-series chart.
 */
data class ChartBucket(
    val id: String,
    val axisLabel: String,
    val detailLabel: String,
    val reelsCount: Int,
    val watchMillis: Long
)

/**
 * Computed metrics and chart series for a selected [StatsPeriod].
 */
data class PeriodAnalyticsSnapshot(
    val period: StatsPeriod = StatsPeriod.TODAY,
    val totalReels: Int = 0,
    val totalWatchMillis: Long = 0L,
    val instagramReels: Int = 0,
    val instagramWatchMillis: Long = 0L,
    val youtubeReels: Int = 0,
    val youtubeWatchMillis: Long = 0L,
    val chartBuckets: List<ChartBucket> = emptyList(),
    val averageDailyReels: Double? = null,
    val averageDailyWatchMillis: Long? = null,
    val effectiveDaysInAverage: Int = 0,
    val mostUsedPlatformPackage: String? = null,
    val highestUsageDay: DailyUsageSummary? = null
) {
    val hasAnyActivity: Boolean
        get() = totalReels > 0 || totalWatchMillis > 0L
}

/**
 * Future scroll projections derived strictly from recorded historical daily averages.
 */
data class FutureProjectionSnapshot(
    val isAvailable: Boolean = false,
    val recordedActiveDays: Int = 0,
    val requiredActiveDays: Int = MIN_ACTIVE_DAYS_FOR_PROJECTION,
    val trackedSpanDays: Int = 0,
    val avgDailyReels: Double = 0.0,
    val avgDailyWatchMillis: Long = 0L,
    val projected7DaysReels: Int = 0,
    val projected7DaysWatchMillis: Long = 0L,
    val projected30DaysReels: Int = 0,
    val projected30DaysWatchMillis: Long = 0L,
    val projected365DaysReels: Int = 0,
    val projected365DaysWatchMillis: Long = 0L,
    val estimatedScrollingDaysPerYear: Double = 0.0
) {
    companion object {
        const val MIN_ACTIVE_DAYS_FOR_PROJECTION = 3
    }
}
