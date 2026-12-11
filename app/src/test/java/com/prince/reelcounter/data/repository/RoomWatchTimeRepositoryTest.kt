package com.prince.reelcounter.data.repository

import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.local.dao.AppWatchDurationRow
import com.prince.reelcounter.data.local.dao.WatchSessionDao
import com.prince.reelcounter.data.local.entity.WatchSessionEntity
import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.SupportedApps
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
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalCoroutinesApi::class)
class RoomWatchTimeRepositoryTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    // Wednesday 2026-12-09 15:00+05:30
    private val now = ZonedDateTime.of(2026, 12, 9, 15, 0, 0, 0, zone)

    private fun createRepository(dao: FakeWatchSessionDao = FakeWatchSessionDao()): RoomWatchTimeRepository {
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { now.toInstant().toEpochMilli() },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        return RoomWatchTimeRepository(dao, calculator)
    }

    @Test
    fun dailyWeeklyMonthlyAllTimeAndAppWiseAggregation() = runTest {
        val repository = createRepository()
        val todayStart = ZonedDateTime.of(2026, 12, 9, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val earlierWeek = ZonedDateTime.of(2026, 12, 7, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        val earlierMonth = ZonedDateTime.of(2026, 12, 2, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val previousMonth = ZonedDateTime.of(2026, 11, 25, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

        repository.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, todayStart, todayStart + 45_000L)
        repository.recordFinalizedSession(SupportedApps.YOUTUBE_PACKAGE, todayStart + 60_000L, todayStart + 90_000L)
        repository.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, earlierWeek, earlierWeek + 120_000L)
        repository.recordFinalizedSession(SupportedApps.YOUTUBE_PACKAGE, earlierMonth, earlierMonth + 300_000L)
        repository.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, previousMonth, previousMonth + 600_000L)

        assertEquals(75_000L, repository.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        assertEquals(195_000L, repository.observeTotalDurationForPeriod(StatsPeriod.WEEKLY).first())
        assertEquals(495_000L, repository.observeTotalDurationForPeriod(StatsPeriod.MONTHLY).first())
        assertEquals(1_095_000L, repository.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).first())

        assertEquals(
            45_000L,
            repository.observeDurationForAppAndPeriod(SupportedApps.INSTAGRAM_PACKAGE, StatsPeriod.TODAY).first()
        )
        assertEquals(
            30_000L,
            repository.observeDurationForAppAndPeriod(SupportedApps.YOUTUBE_PACKAGE, StatsPeriod.TODAY).first()
        )

        assertEquals(
            listOf(
                AppWatchDuration(SupportedApps.INSTAGRAM_PACKAGE, 45_000L),
                AppWatchDuration(SupportedApps.YOUTUBE_PACKAGE, 30_000L)
            ),
            repository.observeAppDurationsForPeriod(StatsPeriod.TODAY).first()
        )
        assertEquals(
            listOf(
                AppWatchDuration(SupportedApps.YOUTUBE_PACKAGE, 330_000L),
                AppWatchDuration(SupportedApps.INSTAGRAM_PACKAGE, 165_000L)
            ),
            repository.observeAppDurationsForPeriod(StatsPeriod.MONTHLY).first()
        )
        assertEquals(
            listOf(
                AppWatchDuration(SupportedApps.INSTAGRAM_PACKAGE, 765_000L),
                AppWatchDuration(SupportedApps.YOUTUBE_PACKAGE, 330_000L)
            ),
            repository.observeAppDurationsForPeriod(StatsPeriod.ALL_TIME).first()
        )
    }

    @Test
    fun midnightRolloverResetsTodayToZeroWhilePreservingHistoryAndTotals() = runTest {
        val dao = FakeWatchSessionDao()
        val beforeMidnight = ZonedDateTime.of(2026, 12, 9, 23, 59, 50, 0, zone)
            .toInstant().toEpochMilli()
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { beforeMidnight + testScheduler.currentTime },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        val repository = RoomWatchTimeRepository(dao, calculator)

        repository.recordFinalizedSession(
            SupportedApps.INSTAGRAM_PACKAGE,
            beforeMidnight - 180_000L,
            beforeMidnight - 60_000L
        )

        var latestToday = -1L
        var latestWeekly = -1L
        var latestMonthly = -1L
        var latestAllTime = -1L
        var latestAppDurationsToday = emptyList<AppWatchDuration>()

        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val jobs = listOf(
            backgroundScope.launch(dispatcher) {
                repository.observeTotalDurationForPeriod(StatsPeriod.TODAY).collect { latestToday = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeTotalDurationForPeriod(StatsPeriod.WEEKLY).collect { latestWeekly = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeTotalDurationForPeriod(StatsPeriod.MONTHLY).collect { latestMonthly = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).collect { latestAllTime = it }
            },
            backgroundScope.launch(dispatcher) {
                repository.observeAppDurationsForPeriod(StatsPeriod.TODAY).collect { latestAppDurationsToday = it }
            }
        )

        assertEquals(120_000L, latestToday)
        assertEquals(120_000L, latestWeekly)
        assertEquals(120_000L, latestMonthly)
        assertEquals(120_000L, latestAllTime)
        assertEquals(1, latestAppDurationsToday.size)

        // Roll over into 2026-12-10 00:00:00+05:30
        advanceTimeBy(10_000L)
        runCurrent()

        assertEquals(0L, latestToday)
        assertTrue(latestAppDurationsToday.isEmpty())
        assertEquals(120_000L, latestWeekly)
        assertEquals(120_000L, latestMonthly)
        assertEquals(120_000L, latestAllTime)

        // Record new session after midnight -> Today counts only post-midnight duration
        val afterMidnight = beforeMidnight + testScheduler.currentTime + 5_000L
        repository.recordFinalizedSession(
            SupportedApps.YOUTUBE_PACKAGE,
            afterMidnight,
            afterMidnight + 25_000L
        )
        runCurrent()

        assertEquals(25_000L, latestToday)
        assertEquals(145_000L, latestWeekly)
        assertEquals(145_000L, latestMonthly)
        assertEquals(145_000L, latestAllTime)

        jobs.forEach { it.cancel() }
    }

    @Test
    fun systemTimezoneChangeAcrossMidnightRecalculatesTodayAndPreservesHistory() = runTest {
        val dao = FakeWatchSessionDao()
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
        val repository = RoomWatchTimeRepository(dao, calculator, timeChangeSource)

        val morningKolkata = ZonedDateTime.of(2026, 12, 9, 9, 0, 0, 0, currentZone)
            .toInstant().toEpochMilli()
        repository.recordFinalizedSession(
            SupportedApps.INSTAGRAM_PACKAGE,
            morningKolkata,
            morningKolkata + 90_000L
        )

        var latestToday = -1L
        var latestAllTime = -1L
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val j1 = backgroundScope.launch(dispatcher) {
            repository.observeTotalDurationForPeriod(StatsPeriod.TODAY).collect { latestToday = it }
        }
        val j2 = backgroundScope.launch(dispatcher) {
            repository.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).collect { latestAllTime = it }
        }

        assertEquals(90_000L, latestToday)
        assertEquals(90_000L, latestAllTime)

        currentZone = ZoneId.of("Pacific/Auckland")
        timeChangeFlow.tryEmit(Unit)
        runCurrent()

        assertEquals(0L, latestToday)
        assertEquals(90_000L, latestAllTime)

        j1.cancel()
        j2.cancel()
    }

    @Test
    fun clearAllSessionsRemovesAllPersistedRows() = runTest {
        val repository = createRepository()
        val start = now.toInstant().toEpochMilli() - 60_000L
        repository.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, start, start + 30_000L)
        assertEquals(30_000L, repository.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).first())

        val cleared = repository.clearAllSessions()
        assertEquals(1, cleared)
        assertEquals(0L, repository.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).first())
    }

    private class FakeWatchSessionDao : WatchSessionDao {
        private var nextId = 1L
        private val sessionsFlow = MutableStateFlow<List<WatchSessionEntity>>(emptyList())

        override suspend fun insertSession(session: WatchSessionEntity): Long {
            val id = if (session.id == 0L) nextId++ else session.id
            sessionsFlow.value = sessionsFlow.value + session.copy(id = id)
            return id
        }

        override suspend fun updateSessionProgress(
            id: Long,
            endTimeMillis: Long,
            durationMillis: Long,
            isActive: Boolean
        ): Int {
            var updated = 0
            sessionsFlow.value = sessionsFlow.value.map { existing ->
                if (existing.id == id) {
                    updated++
                    existing.copy(
                        endTimeMillis = endTimeMillis,
                        durationMillis = durationMillis,
                        isActive = isActive
                    )
                } else {
                    existing
                }
            }
            return updated
        }

        override suspend fun deleteSessionById(id: Long): Int {
            val before = sessionsFlow.value.size
            sessionsFlow.value = sessionsFlow.value.filterNot { it.id == id }
            return before - sessionsFlow.value.size
        }

        override suspend fun finalizeStaleActiveSessions(): Int = 0
        override suspend fun deleteEmptyActiveSessions(): Int = 0

        override suspend fun getSessionById(id: Long): WatchSessionEntity? =
            sessionsFlow.value.firstOrNull { it.id == id }

        override suspend fun getActiveSessions(): List<WatchSessionEntity> =
            sessionsFlow.value.filter { it.isActive }

        override fun observeAllSessions(): Flow<List<WatchSessionEntity>> =
            sessionsFlow.map { list ->
                list.sortedWith(compareByDescending<WatchSessionEntity> { it.startTimeMillis }.thenByDescending { it.id })
            }

        override fun observeSessionsInRange(startMillis: Long, endMillis: Long): Flow<List<WatchSessionEntity>> =
            observeAllSessions().map { list ->
                list.filter { it.endTimeMillis > startMillis && it.startTimeMillis < endMillis }
            }

        override fun observeTotalDuration(): Flow<Long> =
            sessionsFlow.map { list -> list.sumOf { it.durationMillis.coerceAtLeast(0L) } }

        override fun observeTotalDurationInRange(startMillis: Long, endMillis: Long): Flow<Long> =
            sessionsFlow.map { list -> list.sumOf { overlap(it, startMillis, endMillis) } }

        override fun observeAllTimeAppDurations(): Flow<List<AppWatchDurationRow>> =
            sessionsFlow.map { list ->
                list.filter { it.durationMillis > 0L }
                    .groupBy { it.appPackageName }
                    .mapValues { (_, rows) -> rows.sumOf { it.durationMillis } }
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
                    .map { AppWatchDurationRow(it.key, it.value) }
            }

        override fun observeAppDurationsInRange(startMillis: Long, endMillis: Long): Flow<List<AppWatchDurationRow>> =
            sessionsFlow.map { list ->
                list.groupBy { it.appPackageName }
                    .mapValues { (_, rows) -> rows.sumOf { overlap(it, startMillis, endMillis) } }
                    .filterValues { it > 0L }
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
                    .map { AppWatchDurationRow(it.key, it.value) }
            }

        override fun observeDurationForApp(appPackageName: String): Flow<Long> =
            sessionsFlow.map { list ->
                list.filter { it.appPackageName == appPackageName }.sumOf { it.durationMillis }
            }

        override fun observeDurationForAppInRange(
            appPackageName: String,
            startMillis: Long,
            endMillis: Long
        ): Flow<Long> =
            sessionsFlow.map { list ->
                list.filter { it.appPackageName == appPackageName }.sumOf { overlap(it, startMillis, endMillis) }
            }

        override suspend fun deleteAllSessions(): Int {
            val size = sessionsFlow.value.size
            sessionsFlow.value = emptyList()
            return size
        }

        private fun overlap(entity: WatchSessionEntity, startMillis: Long, endMillis: Long): Long {
            if (entity.endTimeMillis <= startMillis || entity.startTimeMillis >= endMillis) return 0L
            return (min(entity.endTimeMillis, endMillis) - max(entity.startTimeMillis, startMillis))
                .coerceAtLeast(0L)
        }
    }
}
