package com.prince.reelcounter.data.repository

import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.flow.Flow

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

    suspend fun clearAllEvents(): Int
}
