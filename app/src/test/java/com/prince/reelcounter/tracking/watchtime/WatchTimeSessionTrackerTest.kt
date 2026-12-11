package com.prince.reelcounter.tracking.watchtime

import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.local.dao.AppWatchDurationRow
import com.prince.reelcounter.data.local.dao.WatchSessionDao
import com.prince.reelcounter.data.local.entity.WatchSessionEntity
import com.prince.reelcounter.data.repository.RoomWatchTimeRepository
import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.SupportedApps
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalCoroutinesApi::class)
class WatchTimeSessionTrackerTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    @Test
    fun enteringAndLeavingViewerRecordsExactDurationAndIgnoresZeroDurationOrUntrackedApp() = runTest {
        val baseWall = ZonedDateTime.of(2026, 12, 10, 14, 0, 0, 0, zone).toInstant().toEpochMilli()
        val clock = TestWatchTimeClock(baseWall, 10_000L, zone)
        val dao = FakeWatchSessionDao()
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock)

        // Leaving before ever entering is a safe no-op
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, false)
        tracker.awaitIdle()
        assertEquals(0L, repo.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).first())

        // Zero-duration enter + immediate exit at same monotonic timestamp discards empty session
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, false)
        tracker.awaitIdle()
        assertEquals(0, repo.observeAllSessions().first().size)

        // Untracked package (Facebook) is ignored
        tracker.onViewerStateChanged(SupportedApps.FACEBOOK_PACKAGE, true)
        clock.advance(5_000L)
        tracker.onViewerStateChanged(SupportedApps.FACEBOOK_PACKAGE, false)
        tracker.awaitIdle()
        assertEquals(0L, repo.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).first())

        // Enter Instagram Reels -> watch 15 seconds -> leave
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        tracker.awaitIdle()
        assertNotNull(tracker.activeSessionState.value)

        clock.advance(15_000L)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, false)
        tracker.awaitIdle()

        assertNull(tracker.activeSessionState.value)
        assertEquals(15_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        assertEquals(
            15_000L,
            repo.observeDurationForAppAndPeriod(SupportedApps.INSTAGRAM_PACKAGE, StatsPeriod.TODAY).first()
        )
        val sessions = repo.observeAllSessions().first()
        assertEquals(1, sessions.size)
        assertFalse(sessions.first().isActive)
        tracker.close()
    }

    @Test
    fun continuousViewingCheckpointsPeriodicallyAndFinalizesExactTotal() = runTest {
        val baseWall = ZonedDateTime.of(2026, 12, 10, 15, 0, 0, 0, zone).toInstant().toEpochMilli()
        val clock = SchedulerBackedClock(baseWall, zone, testScheduler)
        val dao = FakeWatchSessionDao()
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock, checkpointIntervalMs = 10_000L)

        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, true)
        runCurrent()

        // Advance 25 seconds: triggers checkpoints at 10s and 20s
        advanceTimeBy(25_000L)
        runCurrent()

        val activeRow = repo.observeAllSessions().first().single()
        assertTrue(activeRow.isActive)
        assertEquals(20_000L, activeRow.durationMillis)

        // Leave at 25s
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, false)
        runCurrent()

        val finalizedRow = repo.observeAllSessions().first().single()
        assertFalse(finalizedRow.isActive)
        assertEquals(25_000L, finalizedRow.durationMillis)
        assertEquals(25_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        tracker.close()
    }

    @Test
    fun switchingBetweenInstagramAndYouTubeClosesPreviousWithoutOverlap() = runTest {
        val baseWall = ZonedDateTime.of(2026, 12, 10, 16, 0, 0, 0, zone).toInstant().toEpochMilli()
        val clock = TestWatchTimeClock(baseWall, 1_000L, zone)
        val dao = FakeWatchSessionDao()
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock)

        // Watch Instagram 12s
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        clock.advance(12_000L)

        // Switch directly to YouTube Shorts without an intermediate exit event
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, true)
        clock.advance(18_000L)

        // Switch back to Instagram Reels via onAppLeft + entry
        tracker.onAppLeft(SupportedApps.YOUTUBE_PACKAGE)
        clock.advance(5_000L) // 5s gap on home screen must NOT count
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        clock.advance(8_000L)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, false)
        tracker.awaitIdle()

        assertEquals(20_000L, repo.observeDurationForAppAndPeriod(SupportedApps.INSTAGRAM_PACKAGE, StatsPeriod.TODAY).first())
        assertEquals(18_000L, repo.observeDurationForAppAndPeriod(SupportedApps.YOUTUBE_PACKAGE, StatsPeriod.TODAY).first())
        assertEquals(38_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        assertEquals(
            listOf(
                AppWatchDuration(SupportedApps.INSTAGRAM_PACKAGE, 20_000L),
                AppWatchDuration(SupportedApps.YOUTUBE_PACKAGE, 18_000L)
            ),
            repo.observeAppDurationsForPeriod(StatsPeriod.TODAY).first()
        )

        // Verify zero overlap among persisted sessions
        val chronological = repo.observeAllSessions().first().sortedBy { it.startTimeMillis }
        assertEquals(3, chronological.size)
        for (i in 0 until chronological.lastIndex) {
            assertTrue(chronological[i].endTimeMillis <= chronological[i + 1].startTimeMillis)
        }
        tracker.close()
    }

    @Test
    fun screenOffAndServiceDisconnectionStopSessionAndIgnoreEventsUntilResumed() = runTest {
        val baseWall = ZonedDateTime.of(2026, 12, 10, 17, 0, 0, 0, zone).toInstant().toEpochMilli()
        val clock = TestWatchTimeClock(baseWall, 5_000L, zone)
        val dao = FakeWatchSessionDao()
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock)

        // Watch IG for 10s, then screen turns off
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        clock.advance(10_000L)
        tracker.onScreenOff()
        tracker.awaitIdle()
        assertNull(tracker.activeSessionState.value)

        // Stray accessibility event while screen is off must be ignored
        clock.advance(30_000L)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        tracker.awaitIdle()
        assertNull(tracker.activeSessionState.value)

        // Unlock straight back into IG Reels
        tracker.onScreenInteractive(resumePackageName = SupportedApps.INSTAGRAM_PACKAGE)
        clock.advance(7_000L)

        // Service disconnects (or tracking disabled) -> stops session immediately
        tracker.onServiceDisconnected()
        tracker.awaitIdle()
        assertNull(tracker.activeSessionState.value)

        // Events while disconnected are ignored
        clock.advance(20_000L)
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, true)
        tracker.awaitIdle()
        assertNull(tracker.activeSessionState.value)

        // Tracking disabled toggle also blocks until re-enabled
        tracker.onServiceConnected(screenInteractiveAndUnlocked = true)
        tracker.setTrackingEnabled(false)
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, true)
        tracker.awaitIdle()
        assertNull(tracker.activeSessionState.value)

        tracker.setTrackingEnabled(true)
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, true)
        clock.advance(3_000L)
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, false)
        tracker.awaitIdle()

        assertEquals(17_000L, repo.observeDurationForAppAndPeriod(SupportedApps.INSTAGRAM_PACKAGE, StatsPeriod.TODAY).first())
        assertEquals(3_000L, repo.observeDurationForAppAndPeriod(SupportedApps.YOUTUBE_PACKAGE, StatsPeriod.TODAY).first())
        assertEquals(20_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        tracker.close()
    }

    @Test
    fun duplicateEventsDoNotCreateDuplicateOrOverlappingSessions() = runTest {
        val baseWall = ZonedDateTime.of(2026, 12, 10, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val clock = TestWatchTimeClock(baseWall, 1_000L, zone)
        val dao = FakeWatchSessionDao()
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock)

        // Repeated true events at same and progressing timestamps
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        clock.advance(4_000L)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        clock.advance(6_000L)

        // Inactive event for a different app does not stop IG
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, false)
        tracker.onAppLeft(SupportedApps.YOUTUBE_PACKAGE)
        tracker.awaitIdle()
        assertNotNull(tracker.activeSessionState.value)

        clock.advance(5_000L)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, false)
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, false)
        tracker.awaitIdle()

        val sessions = repo.observeAllSessions().first()
        assertEquals(1, sessions.size)
        assertEquals(15_000L, sessions.first().durationMillis)
        tracker.close()
    }

    @Test
    fun midnightRolloverSplitsContinuousViewingAcrossCalendarDays() = runTest {
        val beforeMidnight = ZonedDateTime.of(2026, 12, 10, 23, 59, 40, 0, zone)
            .toInstant().toEpochMilli()
        val clock = SchedulerBackedClock(beforeMidnight, zone, testScheduler)
        val dao = FakeWatchSessionDao()
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock, checkpointIntervalMs = 10_000L)

        // Start watching 20s before midnight
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, true)
        runCurrent()

        // Cross midnight into Dec 11 and watch 15s more (total 35s)
        advanceTimeBy(35_000L)
        runCurrent()
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, false)
        runCurrent()

        val dec10Start = ZonedDateTime.of(2026, 12, 10, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        val dec11Start = ZonedDateTime.of(2026, 12, 11, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        val dec12Start = ZonedDateTime.of(2026, 12, 12, 0, 0, 0, 0, zone).toInstant().toEpochMilli()

        assertEquals(20_000L, repo.observeTotalDurationInRange(dec10Start, dec11Start).first())
        assertEquals(15_000L, repo.observeTotalDurationInRange(dec11Start, dec12Start).first())
        assertEquals(15_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        assertEquals(35_000L, repo.observeTotalDurationForPeriod(StatsPeriod.WEEKLY).first())
        assertEquals(35_000L, repo.observeTotalDurationForPeriod(StatsPeriod.ALL_TIME).first())

        val sessions = repo.observeAllSessions().first().sortedBy { it.startTimeMillis }
        assertEquals(2, sessions.size)
        assertEquals(dec11Start, sessions[0].endTimeMillis)
        assertEquals(20_000L, sessions[0].durationMillis)
        assertEquals(dec11Start, sessions[1].startTimeMillis)
        assertEquals(15_000L, sessions[1].durationMillis)
        assertFalse(sessions.any { it.isActive })
        tracker.close()
    }

    @Test
    fun crashRecoveryFinalizesOrphanedActiveSessionsWithoutInflatingOfflineTime() = runTest {
        val crashSessionStart = ZonedDateTime.of(2026, 12, 10, 10, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        val dao = FakeWatchSessionDao()
        // Simulate process crash after a 20s checkpoint and a 0ms orphan
        dao.insertSession(
            WatchSessionEntity(
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                startTimeMillis = crashSessionStart,
                endTimeMillis = crashSessionStart + 20_000L,
                durationMillis = 20_000L,
                isActive = true
            )
        )
        dao.insertSession(
            WatchSessionEntity(
                appPackageName = SupportedApps.YOUTUBE_PACKAGE,
                startTimeMillis = crashSessionStart + 30_000L,
                endTimeMillis = crashSessionStart + 30_000L,
                durationMillis = 0L,
                isActive = true
            )
        )

        // App restarts 2 hours later
        val restartWall = crashSessionStart + 2L * 60L * 60L * 1000L
        val clock = TestWatchTimeClock(restartWall, 50_000L, zone)
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock)

        tracker.onServiceConnected(screenInteractiveAndUnlocked = true)
        tracker.awaitIdle()

        val sessions = repo.observeAllSessions().first()
        assertEquals(1, sessions.size)
        assertFalse(sessions.first().isActive)
        assertEquals(20_000L, sessions.first().durationMillis)
        assertEquals(20_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        tracker.close()
    }

    @Test
    fun wallClockBackwardJumpPreservesMonotonicDuration() = runTest {
        val startWall = ZonedDateTime.of(2026, 12, 10, 14, 0, 0, 0, zone).toInstant().toEpochMilli()
        val clock = TestWatchTimeClock(startWall, 1_000L, zone)
        val dao = FakeWatchSessionDao()
        val repo = createRepository(dao, clock)
        val tracker = createTracker(repo, clock)

        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, true)
        // Wall clock jumps backward by 1 hour, while 12s monotonic time elapses
        clock.wallMillis -= 3_600_000L
        clock.monoMillis += 12_000L

        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, false)
        tracker.awaitIdle()

        val session = repo.observeAllSessions().first().single()
        assertEquals(12_000L, session.durationMillis)
        assertTrue(session.endTimeMillis >= session.startTimeMillis)
        tracker.close()
    }

    private fun createRepository(dao: FakeWatchSessionDao, clock: WatchTimeClock): RoomWatchTimeRepository {
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { clock.wallClockMillis() },
            zoneProvider = { clock.zoneId() },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        return RoomWatchTimeRepository(dao, calculator)
    }

    private fun TestScope.createTracker(
        repo: RoomWatchTimeRepository,
        clock: WatchTimeClock,
        checkpointIntervalMs: Long = 10_000L
    ): WatchTimeSessionTracker {
        return WatchTimeSessionTracker(
            repository = repo,
            scope = backgroundScope,
            clock = clock,
            checkpointIntervalMillis = checkpointIntervalMs
        )
    }

    private class TestWatchTimeClock(
        var wallMillis: Long,
        var monoMillis: Long,
        private val zone: ZoneId
    ) : WatchTimeClock {
        override fun wallClockMillis(): Long = wallMillis
        override fun monotonicMillis(): Long = monoMillis
        override fun zoneId(): ZoneId = zone

        fun advance(deltaMillis: Long) {
            wallMillis += deltaMillis
            monoMillis += deltaMillis
        }
    }

    private class SchedulerBackedClock(
        private val initialWallMillis: Long,
        private val zone: ZoneId,
        private val scheduler: kotlinx.coroutines.test.TestCoroutineScheduler
    ) : WatchTimeClock {
        override fun wallClockMillis(): Long = initialWallMillis + scheduler.currentTime
        override fun monotonicMillis(): Long = scheduler.currentTime
        override fun zoneId(): ZoneId = zone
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

        override suspend fun finalizeStaleActiveSessions(): Int {
            var updated = 0
            sessionsFlow.value = sessionsFlow.value.map { existing ->
                if (existing.isActive && existing.durationMillis > 0L) {
                    updated++
                    existing.copy(isActive = false)
                } else {
                    existing
                }
            }
            return updated
        }

        override suspend fun deleteEmptyActiveSessions(): Int {
            val before = sessionsFlow.value.size
            sessionsFlow.value = sessionsFlow.value.filterNot { it.isActive && it.durationMillis <= 0L }
            return before - sessionsFlow.value.size
        }

        override suspend fun getSessionById(id: Long): WatchSessionEntity? {
            return sessionsFlow.value.firstOrNull { it.id == id }
        }

        override suspend fun getActiveSessions(): List<WatchSessionEntity> {
            return sessionsFlow.value.filter { it.isActive }
        }

        override fun observeAllSessions(): Flow<List<WatchSessionEntity>> {
            return sessionsFlow.map { list ->
                list.sortedWith(compareByDescending<WatchSessionEntity> { it.startTimeMillis }.thenByDescending { it.id })
            }
        }

        override fun observeSessionsInRange(startMillis: Long, endMillis: Long): Flow<List<WatchSessionEntity>> {
            return observeAllSessions().map { list ->
                list.filter { it.endTimeMillis > startMillis && it.startTimeMillis < endMillis }
            }
        }

        override fun observeTotalDuration(): Flow<Long> {
            return sessionsFlow.map { list -> list.sumOf { it.durationMillis.coerceAtLeast(0L) } }
        }

        override fun observeTotalDurationInRange(startMillis: Long, endMillis: Long): Flow<Long> {
            return sessionsFlow.map { list ->
                list.sumOf { overlapDuration(it, startMillis, endMillis) }
            }
        }

        override fun observeAllTimeAppDurations(): Flow<List<AppWatchDurationRow>> {
            return sessionsFlow.map { list ->
                list.filter { it.durationMillis > 0L }
                    .groupBy { it.appPackageName }
                    .mapValues { (_, rows) -> rows.sumOf { it.durationMillis } }
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
                    .map { AppWatchDurationRow(it.key, it.value) }
            }
        }

        override fun observeAppDurationsInRange(startMillis: Long, endMillis: Long): Flow<List<AppWatchDurationRow>> {
            return sessionsFlow.map { list ->
                list.groupBy { it.appPackageName }
                    .mapValues { (_, rows) -> rows.sumOf { overlapDuration(it, startMillis, endMillis) } }
                    .filterValues { it > 0L }
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
                    .map { AppWatchDurationRow(it.key, it.value) }
            }
        }

        override fun observeDurationForApp(appPackageName: String): Flow<Long> {
            return sessionsFlow.map { list ->
                list.filter { it.appPackageName == appPackageName }
                    .sumOf { it.durationMillis.coerceAtLeast(0L) }
            }
        }

        override fun observeDurationForAppInRange(
            appPackageName: String,
            startMillis: Long,
            endMillis: Long
        ): Flow<Long> {
            return sessionsFlow.map { list ->
                list.filter { it.appPackageName == appPackageName }
                    .sumOf { overlapDuration(it, startMillis, endMillis) }
            }
        }

        override suspend fun deleteAllSessions(): Int {
            val count = sessionsFlow.value.size
            sessionsFlow.value = emptyList()
            return count
        }

        private fun overlapDuration(entity: WatchSessionEntity, startMillis: Long, endMillis: Long): Long {
            if (entity.endTimeMillis <= startMillis || entity.startTimeMillis >= endMillis) return 0L
            return (min(entity.endTimeMillis, endMillis) - max(entity.startTimeMillis, startMillis))
                .coerceAtLeast(0L)
        }
    }
}
