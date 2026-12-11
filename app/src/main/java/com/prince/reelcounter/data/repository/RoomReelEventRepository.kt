package com.prince.reelcounter.data.repository

import com.prince.reelcounter.data.local.NoOpSystemTimeChangeSource
import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.local.TimeRange
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.local.dao.AppReelCountRow
import com.prince.reelcounter.data.local.dao.ReelEventDao
import com.prince.reelcounter.data.local.entity.ReelEventEntity
import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/**
 * Room-backed implementation of [ReelEventRepository].
 */
class RoomReelEventRepository(
    private val reelEventDao: ReelEventDao,
    private val timeRangeCalculator: TimeRangeCalculator = TimeRangeCalculator(),
    private val systemTimeChangeSource: SystemTimeChangeSource = NoOpSystemTimeChangeSource
) : ReelEventRepository {

    override suspend fun recordEvent(event: ReelEvent): Long {
        return reelEventDao.insertEvent(event.toEntity())
    }

    override suspend fun recordEvents(events: List<ReelEvent>): List<Long> {
        return reelEventDao.insertEvents(events.map { it.toEntity() })
    }

    override fun observeAllEvents(): Flow<List<ReelEvent>> {
        return reelEventDao.observeAllEvents().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeRecentEvents(limit: Int): Flow<List<ReelEvent>> {
        require(limit > 0) { "limit must be positive" }
        return reelEventDao.observeRecentEvents(limit).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeEventsForPeriod(period: StatsPeriod): Flow<List<ReelEvent>> {
        return observeByPeriod(
            period = period,
            allTimeQuery = { reelEventDao.observeAllEvents() },
            rangedQuery = { range ->
                reelEventDao.observeEventsInRange(
                    startMillis = range.startInclusiveMillis,
                    endMillis = range.endExclusiveMillis
                )
            }
        ).map { entities -> entities.map { it.toDomain() } }
    }

    override fun observeCountForPeriod(period: StatsPeriod): Flow<Int> {
        return observeByPeriod(
            period = period,
            allTimeQuery = { reelEventDao.observeTotalCount() },
            rangedQuery = { range ->
                reelEventDao.observeCountInRange(
                    startMillis = range.startInclusiveMillis,
                    endMillis = range.endExclusiveMillis
                )
            }
        )
    }

    override fun observeAppCountsForPeriod(period: StatsPeriod): Flow<List<AppReelCount>> {
        return observeByPeriod(
            period = period,
            allTimeQuery = { reelEventDao.observeAllTimeAppCounts() },
            rangedQuery = { range ->
                reelEventDao.observeAppCountsInRange(
                    startMillis = range.startInclusiveMillis,
                    endMillis = range.endExclusiveMillis
                )
            }
        ).map { rows -> rows.map { it.toDomain() } }
    }

    override fun observeCountInRange(
        startInclusiveMillis: Long,
        endExclusiveMillis: Long
    ): Flow<Int> {
        return reelEventDao.observeCountInRange(
            startMillis = startInclusiveMillis,
            endMillis = endExclusiveMillis
        )
    }

    override fun observeAppCountsInRange(
        startInclusiveMillis: Long,
        endExclusiveMillis: Long
    ): Flow<List<AppReelCount>> {
        return reelEventDao.observeAppCountsInRange(
            startMillis = startInclusiveMillis,
            endMillis = endExclusiveMillis
        ).map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun clearAllEvents(): Int {
        return reelEventDao.deleteAllEvents()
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

private fun ReelEvent.toEntity(): ReelEventEntity {
    return ReelEventEntity(
        id = id,
        appPackageName = appPackageName,
        timestamp = timestamp,
        detectionMethod = detectionMethod,
        confidence = confidence
    )
}

private fun ReelEventEntity.toDomain(): ReelEvent {
    return ReelEvent(
        id = id,
        appPackageName = appPackageName,
        timestamp = timestamp,
        detectionMethod = detectionMethod,
        confidence = confidence
    )
}

private fun AppReelCountRow.toDomain(): AppReelCount {
    return AppReelCount(
        appPackageName = appPackageName,
        count = count
    )
}
