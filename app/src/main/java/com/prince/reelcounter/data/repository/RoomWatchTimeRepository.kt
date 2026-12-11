package com.prince.reelcounter.data.repository

import com.prince.reelcounter.data.local.NoOpSystemTimeChangeSource
import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.local.TimeRange
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.local.dao.AppWatchDurationRow
import com.prince.reelcounter.data.local.dao.WatchSessionDao
import com.prince.reelcounter.data.local.entity.WatchSessionEntity
import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.model.WatchSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * Room-backed implementation of [WatchTimeRepository].
 */
class RoomWatchTimeRepository(
    private val watchSessionDao: WatchSessionDao,
    private val timeRangeCalculator: TimeRangeCalculator = TimeRangeCalculator(),
    private val systemTimeChangeSource: SystemTimeChangeSource = NoOpSystemTimeChangeSource
) : WatchTimeRepository {

    override suspend fun startSession(appPackageName: String, startTimeMillis: Long): Long {
        return watchSessionDao.insertSession(
            WatchSessionEntity(
                appPackageName = appPackageName,
                startTimeMillis = startTimeMillis,
                endTimeMillis = startTimeMillis,
                durationMillis = 0L,
                isActive = true
            )
        )
    }

    override suspend fun recordFinalizedSession(
        appPackageName: String,
        startTimeMillis: Long,
        endTimeMillis: Long
    ): Long {
        val safeDuration = (endTimeMillis - startTimeMillis).coerceAtLeast(0L)
        if (safeDuration <= 0L) return 0L
        return watchSessionDao.insertSession(
            WatchSessionEntity(
                appPackageName = appPackageName,
                startTimeMillis = startTimeMillis,
                endTimeMillis = startTimeMillis + safeDuration,
                durationMillis = safeDuration,
                isActive = false
            )
        )
    }

    override suspend fun updateActiveSession(
        sessionId: Long,
        endTimeMillis: Long,
        durationMillis: Long
    ) {
        val safeDuration = durationMillis.coerceAtLeast(0L)
        watchSessionDao.updateSessionProgress(
            id = sessionId,
            endTimeMillis = endTimeMillis,
            durationMillis = safeDuration,
            isActive = true
        )
    }

    override suspend fun finalizeSession(
        sessionId: Long,
        endTimeMillis: Long,
        durationMillis: Long
    ) {
        val safeDuration = durationMillis.coerceAtLeast(0L)
        if (safeDuration <= 0L) {
            watchSessionDao.deleteSessionById(sessionId)
            return
        }
        watchSessionDao.updateSessionProgress(
            id = sessionId,
            endTimeMillis = endTimeMillis,
            durationMillis = safeDuration,
            isActive = false
        )
    }

    override suspend fun discardSession(sessionId: Long) {
        watchSessionDao.deleteSessionById(sessionId)
    }

    override suspend fun recoverOrphanedActiveSessions(): Int {
        return watchSessionDao.recoverOrphanedActiveSessions()
    }

    override fun observeAllSessions(): Flow<List<WatchSession>> {
        return watchSessionDao.observeAllSessions().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeSessionsForPeriod(period: StatsPeriod): Flow<List<WatchSession>> {
        return observeByPeriod(
            period = period,
            allTimeQuery = { watchSessionDao.observeAllSessions() },
            rangedQuery = { range ->
                watchSessionDao.observeSessionsInRange(
                    startMillis = range.startInclusiveMillis,
                    endMillis = range.endExclusiveMillis
                )
            }
        ).map { entities -> entities.map { it.toDomain() } }
    }

    override fun observeTotalDurationForPeriod(period: StatsPeriod): Flow<Long> {
        return observeByPeriod(
            period = period,
            allTimeQuery = { watchSessionDao.observeTotalDuration() },
            rangedQuery = { range ->
                watchSessionDao.observeTotalDurationInRange(
                    startMillis = range.startInclusiveMillis,
                    endMillis = range.endExclusiveMillis
                )
            }
        )
    }

    override fun observeAppDurationsForPeriod(period: StatsPeriod): Flow<List<AppWatchDuration>> {
        return observeByPeriod(
            period = period,
            allTimeQuery = { watchSessionDao.observeAllTimeAppDurations() },
            rangedQuery = { range ->
                watchSessionDao.observeAppDurationsInRange(
                    startMillis = range.startInclusiveMillis,
                    endMillis = range.endExclusiveMillis
                )
            }
        ).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeDurationForAppAndPeriod(
        appPackageName: String,
        period: StatsPeriod
    ): Flow<Long> {
        return observeByPeriod(
            period = period,
            allTimeQuery = { watchSessionDao.observeDurationForApp(appPackageName) },
            rangedQuery = { range ->
                watchSessionDao.observeDurationForAppInRange(
                    appPackageName = appPackageName,
                    startMillis = range.startInclusiveMillis,
                    endMillis = range.endExclusiveMillis
                )
            }
        )
    }

    override fun observeTotalDurationInRange(
        startInclusiveMillis: Long,
        endExclusiveMillis: Long
    ): Flow<Long> {
        return watchSessionDao.observeTotalDurationInRange(
            startMillis = startInclusiveMillis,
            endMillis = endExclusiveMillis
        )
    }

    override fun observeAppDurationsInRange(
        startInclusiveMillis: Long,
        endExclusiveMillis: Long
    ): Flow<List<AppWatchDuration>> {
        return watchSessionDao.observeAppDurationsInRange(
            startMillis = startInclusiveMillis,
            endMillis = endExclusiveMillis
        ).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun clearAllSessions(): Int {
        return watchSessionDao.deleteAllSessions()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> observeByPeriod(
        period: StatsPeriod,
        allTimeQuery: () -> Flow<T>,
        rangedQuery: (TimeRange) -> Flow<T>
    ): Flow<T> {
        if (period == StatsPeriod.ALL_TIME) return allTimeQuery()
        return timeRangeCalculator
            .observeRangeFor(period, systemTimeChangeSource.timeChanges)
            .flatMapLatest { range ->
                if (range == null) allTimeQuery() else rangedQuery(range)
            }
    }
}

private fun WatchSessionEntity.toDomain(): WatchSession {
    return WatchSession(
        id = id,
        appPackageName = appPackageName,
        startTimeMillis = startTimeMillis,
        endTimeMillis = endTimeMillis,
        durationMillis = durationMillis,
        isActive = isActive
    )
}

private fun AppWatchDurationRow.toDomain(): AppWatchDuration {
    return AppWatchDuration(
        appPackageName = appPackageName,
        totalDurationMillis = totalDurationMillis
    )
}
