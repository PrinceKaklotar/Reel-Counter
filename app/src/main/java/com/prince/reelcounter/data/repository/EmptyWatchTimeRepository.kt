package com.prince.reelcounter.data.repository

import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.model.WatchSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * No-op [WatchTimeRepository] fallback for tests or callers without watch-time persistence.
 */
object EmptyWatchTimeRepository : WatchTimeRepository {
    override suspend fun startSession(appPackageName: String, startTimeMillis: Long): Long = 0L
    override suspend fun recordFinalizedSession(
        appPackageName: String,
        startTimeMillis: Long,
        endTimeMillis: Long
    ): Long = 0L
    override suspend fun updateActiveSession(sessionId: Long, endTimeMillis: Long, durationMillis: Long) = Unit
    override suspend fun finalizeSession(sessionId: Long, endTimeMillis: Long, durationMillis: Long) = Unit
    override suspend fun discardSession(sessionId: Long) = Unit
    override suspend fun recoverOrphanedActiveSessions(): Int = 0
    override fun observeAllSessions(): Flow<List<WatchSession>> = flowOf(emptyList())
    override fun observeSessionsForPeriod(period: StatsPeriod): Flow<List<WatchSession>> = flowOf(emptyList())
    override fun observeTotalDurationForPeriod(period: StatsPeriod): Flow<Long> = flowOf(0L)
    override fun observeAppDurationsForPeriod(period: StatsPeriod): Flow<List<AppWatchDuration>> = flowOf(emptyList())
    override fun observeDurationForAppAndPeriod(appPackageName: String, period: StatsPeriod): Flow<Long> = flowOf(0L)
    override fun observeTotalDurationInRange(startInclusiveMillis: Long, endExclusiveMillis: Long): Flow<Long> = flowOf(0L)
    override fun observeAppDurationsInRange(startInclusiveMillis: Long, endExclusiveMillis: Long): Flow<List<AppWatchDuration>> = flowOf(emptyList())
    override suspend fun clearAllSessions(): Int = 0
}
