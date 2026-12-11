package com.prince.reelcounter.data.repository

import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.local.dao.AppReelCountRow
import com.prince.reelcounter.data.local.dao.ReelEventDao
import com.prince.reelcounter.data.local.entity.ReelEventEntity
import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class RoomReelEventRepositoryTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    // Wednesday 2026-12-09 15:00+05:30
    private val now = ZonedDateTime.of(2026, 12, 9, 15, 0, 0, 0, zone)

    private fun createRepository(dao: FakeReelEventDao = FakeReelEventDao()): RoomReelEventRepository {
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { now.toInstant().toEpochMilli() },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        return RoomReelEventRepository(dao, calculator)
    }

    @Test
    fun recordAndQueryCountsAcrossAllPeriods() = runTest {
        val repository = createRepository()
        val todayMillis = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val thisWeekEarlierMillis = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        val thisMonthEarlierMillis = ZonedDateTime.of(2026, 12, 2, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val previousMonthMillis = ZonedDateTime.of(2026, 11, 25, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        repository.recordEvents(
            listOf(
                ReelEvent(appPackageName = "com.instagram.android", timestamp = todayMillis, detectionMethod = "SCROLL", confidence = 0.95f),
                ReelEvent(appPackageName = "com.google.android.youtube", timestamp = todayMillis + 1000L, detectionMethod = "VIEW_NODE", confidence = 0.9f),
                ReelEvent(appPackageName = "com.instagram.android", timestamp = thisWeekEarlierMillis, detectionMethod = "SCROLL", confidence = 0.85f),
                ReelEvent(appPackageName = "com.facebook.katana", timestamp = thisMonthEarlierMillis, detectionMethod = "SCROLL", confidence = 0.8f),
                ReelEvent(appPackageName = "com.instagram.android", timestamp = previousMonthMillis, detectionMethod = "SCROLL", confidence = 0.9f)
            )
        )

        assertEquals(2, repository.observeCountForPeriod(StatsPeriod.TODAY).first())
        assertEquals(3, repository.observeCountForPeriod(StatsPeriod.WEEKLY).first())
        assertEquals(4, repository.observeCountForPeriod(StatsPeriod.MONTHLY).first())
        assertEquals(5, repository.observeCountForPeriod(StatsPeriod.ALL_TIME).first())

        assertEquals(
            listOf(
                AppReelCount("com.instagram.android", 2),
                AppReelCount("com.google.android.youtube", 1)
            ),
            repository.observeAppCountsForPeriod(StatsPeriod.WEEKLY).first()
        )
        assertEquals(
            listOf(
                AppReelCount("com.instagram.android", 3),
                AppReelCount("com.facebook.katana", 1),
                AppReelCount("com.google.android.youtube", 1)
            ),
            repository.observeAppCountsForPeriod(StatsPeriod.ALL_TIME).first()
        )
    }

    @Test
    fun observeRecentEventsAndClearAllEvents() = runTest {
        val repository = createRepository()
        val base = now.toInstant().toEpochMilli()
        repository.recordEvent(
            ReelEvent(appPackageName = "com.instagram.android", timestamp = base - 5000L, detectionMethod = "SCROLL", confidence = 0.9f)
        )
        repository.recordEvent(
            ReelEvent(appPackageName = "com.google.android.youtube", timestamp = base - 1000L, detectionMethod = "SCROLL", confidence = 0.92f)
        )

        val recent = repository.observeRecentEvents(1).first()
        assertEquals(1, recent.size)
        assertEquals("com.google.android.youtube", recent.first().appPackageName)

        val deleted = repository.clearAllEvents()
        assertEquals(2, deleted)
        assertEquals(0, repository.observeCountForPeriod(StatsPeriod.ALL_TIME).first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun observeRecentEventsRejectsNonPositiveLimit() {
        createRepository().observeRecentEvents(0)
    }

    @Test
    fun midnightRolloverResetsTodayToZeroAndFreshEmotionWhilePreservingHistoryAndTotals() = runTest {
        val dao = FakeReelEventDao()
        val beforeMidnight = ZonedDateTime.of(2026, 12, 9, 23, 59, 50, 0, zone)
            .toInstant().toEpochMilli()
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { beforeMidnight + testScheduler.currentTime },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        val repository = RoomReelEventRepository(dao, calculator)

        // Seed 25 events watched earlier on Dec 9 (RELAXED tier: 20..49)
        val dec9Events = (0 until 25).map { idx ->
            ReelEvent(
                appPackageName = "com.instagram.android",
                timestamp = beforeMidnight - (idx + 1) * 60_000L,
                detectionMethod = "SCROLL",
                confidence = 0.9f
            )
        }
        repository.recordEvents(dec9Events)

        var latestToday = -1
        var latestWeekly = -1
        var latestMonthly = -1
        var latestAllTime = -1
        var latestHistorySize = -1

        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val jobs = listOf(
            backgroundScope.launch(dispatcher) {
                repository.observeCountForPeriod(StatsPeriod.TODAY).collect { latestToday = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeCountForPeriod(StatsPeriod.WEEKLY).collect { latestWeekly = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeCountForPeriod(StatsPeriod.MONTHLY).collect { latestMonthly = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeCountForPeriod(StatsPeriod.ALL_TIME).collect { latestAllTime = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeAllEvents().collect { latestHistorySize = it.size }
            }
        )

        assertEquals(25, latestToday)
        assertEquals(EyeEmotion.RELAXED, EyeEmotion.fromTodayCount(latestToday))
        assertEquals(25, latestWeekly)
        assertEquals(25, latestMonthly)
        assertEquals(25, latestAllTime)
        assertEquals(25, latestHistorySize)

        // Cross midnight into 2026-12-10 00:00:00+05:30 without restarting observers
        advanceTimeBy(10_000L)
        runCurrent()

        assertEquals(0, latestToday)
        assertEquals(EyeEmotion.FRESH, EyeEmotion.fromTodayCount(latestToday))
        assertEquals(25, latestWeekly)
        assertEquals(25, latestMonthly)
        assertEquals(25, latestAllTime)
        assertEquals(25, latestHistorySize)

        // Watch first reel after midnight -> counts from 1 while keeping yesterday's 25
        val afterMidnight = beforeMidnight + testScheduler.currentTime + 5_000L
        repository.recordEvent(
            ReelEvent(
                appPackageName = "com.google.android.youtube",
                timestamp = afterMidnight,
                detectionMethod = "VIEW_NODE",
                confidence = 0.93f
            )
        )
        runCurrent()

        assertEquals(1, latestToday)
        assertEquals(EyeEmotion.FRESH, EyeEmotion.fromTodayCount(latestToday))
        assertEquals(26, latestWeekly)
        assertEquals(26, latestMonthly)
        assertEquals(26, latestAllTime)
        assertEquals(26, latestHistorySize)

        jobs.forEach { it.cancel() }
    }

    @Test
    fun systemTimezoneChangeAcrossMidnightResetsTodayAndRecalculatesRange() = runTest {
        val dao = FakeReelEventDao()
        var currentZone = ZoneId.of("Asia/Kolkata")
        val fixedNow = ZonedDateTime.of(2026, 12, 9, 20, 0, 0, 0, currentZone)
            .toInstant().toEpochMilli()
        val timeChangeFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        val timeChangeSource = object : SystemTimeChangeSource {
            override val timeChanges: Flow<Unit> = timeChangeFlow
        }
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { fixedNow },
            zoneProvider = { currentZone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        val repository = RoomReelEventRepository(dao, calculator, timeChangeSource)

        val morningKolkata = ZonedDateTime.of(2026, 12, 9, 9, 0, 0, 0, currentZone)
            .toInstant().toEpochMilli()
        repository.recordEvent(
            ReelEvent(
                appPackageName = "com.instagram.android",
                timestamp = morningKolkata,
                detectionMethod = "SCROLL",
                confidence = 0.9f
            )
        )

        var latestToday = -1
        var latestAllTime = -1
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val j1 = backgroundScope.launch(dispatcher) {
            repository.observeCountForPeriod(StatsPeriod.TODAY).collect { latestToday = it }
        }
        val j2 = backgroundScope.launch(dispatcher) {
            repository.observeCountForPeriod(StatsPeriod.ALL_TIME).collect { latestAllTime = it }
        }

        assertEquals(1, latestToday)
        assertEquals(1, latestAllTime)

        // Shift timezone to Auckland where fixedNow is already Dec 10
        currentZone = ZoneId.of("Pacific/Auckland")
        timeChangeFlow.tryEmit(Unit)
        runCurrent()

        assertEquals(0, latestToday)
        assertEquals(1, latestAllTime)

        j1.cancel()
        j2.cancel()
    }

    @Test
    fun sleepAcrossMidnightAndWakeSignalResetsRangeQueriesWhilePreservingYesterday() = runTest {
        val dao = FakeReelEventDao()
        var wallMillis = ZonedDateTime.of(2026, 12, 9, 23, 55, 0, 0, zone).toInstant().toEpochMilli()
        val timeChangeFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
        val timeChangeSource = object : SystemTimeChangeSource {
            override val timeChanges: Flow<Unit> = timeChangeFlow
        }
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { wallMillis },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        val repository = RoomReelEventRepository(dao, calculator, timeChangeSource)

        repository.recordEvent(
            ReelEvent(
                appPackageName = "com.instagram.android",
                timestamp = wallMillis - 30_000L,
                detectionMethod = "SCROLL",
                confidence = 0.9f
            )
        )

        val dec9Range = calculator.rangeFor(StatsPeriod.TODAY)!!
        assertEquals(1, repository.observeCountInRange(dec9Range.startInclusiveMillis, dec9Range.endExclusiveMillis).first())
        assertEquals(1, repository.observeAppCountsInRange(dec9Range.startInclusiveMillis, dec9Range.endExclusiveMillis).first().first().count)

        var latestToday = -1
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            repository.observeCountForPeriod(StatsPeriod.TODAY).collect { latestToday = it }
        }
        assertEquals(1, latestToday)

        // Simulate phone sleeping past midnight (no delay advancement) and waking at 8:00 AM Dec 10
        wallMillis = ZonedDateTime.of(2026, 12, 10, 8, 0, 0, 0, zone).toInstant().toEpochMilli()
        timeChangeFlow.tryEmit(Unit)
        runCurrent()

        assertEquals(0, latestToday)
        assertEquals(1, repository.observeCountForPeriod(StatsPeriod.ALL_TIME).first())

        job.cancel()
    }

    private class FakeReelEventDao : ReelEventDao {
        private var nextId = 1L
        private val eventsFlow = MutableStateFlow<List<ReelEventEntity>>(emptyList())

        override suspend fun insertEvent(event: ReelEventEntity): Long {
            val assigned = if (event.id == 0L) nextId++ else event.id
            eventsFlow.value = eventsFlow.value + event.copy(id = assigned)
            return assigned
        }

        override suspend fun insertEvents(events: List<ReelEventEntity>): List<Long> {
            return events.map { insertEvent(it) }
        }

        override fun observeAllEvents(): Flow<List<ReelEventEntity>> {
            return eventsFlow.map { list ->
                list.sortedWith(compareByDescending<ReelEventEntity> { it.timestamp }.thenByDescending { it.id })
            }
        }

        override fun observeEventsInRange(startMillis: Long, endMillis: Long): Flow<List<ReelEventEntity>> {
            return observeAllEvents().map { list ->
                list.filter { it.timestamp in startMillis until endMillis }
            }
        }

        override fun observeRecentEvents(limit: Int): Flow<List<ReelEventEntity>> {
            return observeAllEvents().map { list -> list.take(limit) }
        }

        override suspend fun getEventById(id: Long): ReelEventEntity? {
            return eventsFlow.value.firstOrNull { it.id == id }
        }

        override fun observeTotalCount(): Flow<Int> {
            return eventsFlow.map { it.size }
        }

        override fun observeCountInRange(startMillis: Long, endMillis: Long): Flow<Int> {
            return eventsFlow.map { list ->
                list.count { it.timestamp in startMillis until endMillis }
            }
        }

        override fun observeAllTimeAppCounts(): Flow<List<AppReelCountRow>> {
            return eventsFlow.map { list -> groupCounts(list) }
        }

        override fun observeAppCountsInRange(startMillis: Long, endMillis: Long): Flow<List<AppReelCountRow>> {
            return eventsFlow.map { list ->
                groupCounts(list.filter { it.timestamp in startMillis until endMillis })
            }
        }

        override suspend fun deleteAllEvents(): Int {
            val count = eventsFlow.value.size
            eventsFlow.value = emptyList()
            return count
        }

        private fun groupCounts(list: List<ReelEventEntity>): List<AppReelCountRow> {
            return list.groupingBy { it.appPackageName }
                .eachCount()
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { AppReelCountRow(it.key, it.value) }
        }
    }
}
