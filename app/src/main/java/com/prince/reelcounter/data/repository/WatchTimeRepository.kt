package com.prince.reelcounter.data.repository

import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.model.WatchSession
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over local watch-time session persistence and duration aggregations.
 */
interface WatchTimeRepository {

    suspend fun startSession(appPackageName: String, startTimeMillis: Long): Long

    suspend fun recordFinalizedSession(
        appPackageName: String,
        startTimeMillis: Long,
        endTimeMillis: Long
    ): Long

    suspend fun updateActiveSession(
        sessionId: Long,
        endTimeMillis: Long,
        durationMillis: Long
    )

    suspend fun finalizeSession(
        sessionId: Long,
        endTimeMillis: Long,
        durationMillis: Long
    )

    suspend fun discardSession(sessionId: Long)

    suspend fun recoverOrphanedActiveSessions(): Int

    fun observeAllSessions(): Flow<List<WatchSession>>

    fun observeSessionsForPeriod(period: StatsPeriod): Flow<List<WatchSession>>

    fun observeTotalDurationForPeriod(period: StatsPeriod): Flow<Long>

    fun observeAppDurationsForPeriod(period: StatsPeriod): Flow<List<AppWatchDuration>>

    fun observeDurationForAppAndPeriod(appPackageName: String, period: StatsPeriod): Flow<Long>

    fun observeTotalDurationInRange(startInclusiveMillis: Long, endExclusiveMillis: Long): Flow<Long>

    fun observeAppDurationsInRange(
        startInclusiveMillis: Long,
        endExclusiveMillis: Long
    ): Flow<List<AppWatchDuration>>

    suspend fun clearAllSessions(): Int
}
