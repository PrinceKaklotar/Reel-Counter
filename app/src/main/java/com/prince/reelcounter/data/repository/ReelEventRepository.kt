package com.prince.reelcounter.data.repository

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Abstraction over local reel event persistence and statistics aggregation.
 */
interface ReelEventRepository {

    suspend fun recordEvent(event: ReelEvent): Long

    suspend fun recordEvents(events: List<ReelEvent>): List<Long>

    fun observeAllEvents(): Flow<List<ReelEvent>>

    fun observeRecentEvents(limit: Int): Flow<List<ReelEvent>>

    fun observeEventsForPeriod(period: StatsPeriod): Flow<List<ReelEvent>>

    fun observeCountForPeriod(period: StatsPeriod): Flow<Int>

    fun observeAppCountsForPeriod(period: StatsPeriod): Flow<List<AppReelCount>>

    fun observeCountInRange(startInclusiveMillis: Long, endExclusiveMillis: Long): Flow<Int> =
        observeAllEvents().map { list ->
            list.count { it.timestamp in startInclusiveMillis until endExclusiveMillis }
        }

    fun observeAppCountsInRange(
        startInclusiveMillis: Long,
        endExclusiveMillis: Long
    ): Flow<List<AppReelCount>> =
        observeAllEvents().map { list ->
            list.filter { it.timestamp in startInclusiveMillis until endExclusiveMillis }
                .groupingBy { it.appPackageName }
                .eachCount()
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { AppReelCount(it.key, it.value) }
        }

    suspend fun clearAllEvents(): Int
}
