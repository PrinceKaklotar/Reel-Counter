package com.prince.reelcounter.ui

import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.data.repository.WatchTimeRepository
import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.model.WatchSession
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.ui.screens.analytics.AnalyticsViewModel
import com.prince.reelcounter.ui.screens.history.HistoryViewModel
import com.prince.reelcounter.ui.screens.home.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalCoroutinesApi::class)
class Stage3DashboardViewModelsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 10, 18, 0, 0, 0, zone)
    private val nowMillis = now.toInstant().toEpochMilli()

    @Test
    fun homeViewModelCombinesReelCountsBrainEmotionAndWatchTimeFilters() = runTest {
        val calculator = TimeRangeCalculator({ nowMillis }, { zone }, { DayOfWeek.MONDAY })
        val eventRepo = FakeEventRepo(calculator)
        val watchRepo = FakeWatchRepo(calculator)

        val todayStart = now.minusHours(2).toInstant().toEpochMilli()
        val twoDaysAgo = now.minusDays(2).toInstant().toEpochMilli()

        eventRepo.recordEvents(
            listOf(
                ReelEvent(appPackageName = SupportedApps.INSTAGRAM_PACKAGE, timestamp = todayStart, detectionMethod = "M", confidence = 0.9f),
                ReelEvent(appPackageName = SupportedApps.YOUTUBE_PACKAGE, timestamp = todayStart + 5_000L, detectionMethod = "M", confidence = 0.9f),
                ReelEvent(appPackageName = SupportedApps.INSTAGRAM_PACKAGE, timestamp = twoDaysAgo, detectionMethod = "M", confidence = 0.9f)
            )
        )
        watchRepo.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, todayStart, todayStart + 180_000L)
        watchRepo.recordFinalizedSession(SupportedApps.YOUTUBE_PACKAGE, todayStart + 200_000L, todayStart + 320_000L)
        watchRepo.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, twoDaysAgo, twoDaysAgo + 600_000L)

        val vm = HomeViewModel(
            reelEventRepository = eventRepo,
            watchTimeRepository = watchRepo,
            timeRangeCalculator = calculator,
            nowMillisProvider = { nowMillis },
            zoneProvider = { zone }
        )

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        val initial = vm.uiState.value
        assertFalse(initial.isLoading)
        assertEquals(2, initial.todayCount)
        assertEquals(EyeEmotion.FRESH, initial.emotion)
        assertEquals(300_000L, initial.todayWatchDurationMillis)
        assertEquals(900_000L, initial.allTimeWatchDurationMillis)
        assertEquals(180_000L, initial.instagramTodayWatchMillis)
        assertEquals(120_000L, initial.youtubeTodayWatchMillis)
        assertEquals(StatsPeriod.WEEKLY, initial.selectedWatchPeriod)
        assertEquals(900_000L, initial.watchTimeAnalytics.totalWatchMillis)

        vm.selectWatchPeriod(StatsPeriod.TODAY)
        assertEquals(StatsPeriod.TODAY, vm.uiState.value.selectedWatchPeriod)
        assertEquals(300_000L, vm.uiState.value.watchTimeAnalytics.totalWatchMillis)

        job.cancel()
    }

    @Test
    fun analyticsViewModelComputesSummariesAndFutureProjectionsAfterThreeDays() = runTest {
        val calculator = TimeRangeCalculator({ nowMillis }, { zone }, { DayOfWeek.MONDAY })
        val eventRepo = FakeEventRepo(calculator)
        val watchRepo = FakeWatchRepo(calculator)

        listOf(0L, 1L, 2L).forEach { daysBack ->
            val ts = now.minusDays(daysBack).toInstant().toEpochMilli()
            eventRepo.recordEvent(
                ReelEvent(appPackageName = SupportedApps.INSTAGRAM_PACKAGE, timestamp = ts, detectionMethod = "M", confidence = 0.9f)
            )
            watchRepo.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, ts, ts + 600_000L)
        }

        val vm = AnalyticsViewModel(
            reelEventRepository = eventRepo,
            watchTimeRepository = watchRepo,
            timeRangeCalculator = calculator,
            nowMillisProvider = { nowMillis },
            zoneProvider = { zone }
        )
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        assertEquals(StatsPeriod.TODAY, vm.uiState.value.selectedPeriod)
        assertEquals(1, vm.uiState.value.totalCount)
        assertEquals(3, vm.uiState.value.weeklySummary.totalReels)
        assertEquals(1_800_000L, vm.uiState.value.weeklySummary.totalWatchMillis)
        assertTrue(vm.uiState.value.futureProjections.isAvailable)
        assertEquals(365, vm.uiState.value.futureProjections.projected365DaysReels)

        vm.selectPeriod(StatsPeriod.MONTHLY)
        assertEquals(StatsPeriod.MONTHLY, vm.uiState.value.selectedPeriod)
        assertEquals(3, vm.uiState.value.periodSnapshot.totalReels)

        job.cancel()
    }

    @Test
    fun historyViewModelAggregatesDailySummariesAcrossAppsAndWatchSessions() = runTest {
        val calculator = TimeRangeCalculator({ nowMillis }, { zone }, { DayOfWeek.MONDAY })
        val eventRepo = FakeEventRepo(calculator)
        val watchRepo = FakeWatchRepo(calculator)

        val todayTs = now.minusHours(1).toInstant().toEpochMilli()
        val yesterdayTs = now.minusDays(1).toInstant().toEpochMilli()

        eventRepo.recordEvents(
            listOf(
                ReelEvent(appPackageName = SupportedApps.INSTAGRAM_PACKAGE, timestamp = todayTs, detectionMethod = "M", confidence = 0.9f),
                ReelEvent(appPackageName = SupportedApps.YOUTUBE_PACKAGE, timestamp = yesterdayTs, detectionMethod = "M", confidence = 0.9f)
            )
        )
        watchRepo.recordFinalizedSession(SupportedApps.INSTAGRAM_PACKAGE, todayTs, todayTs + 90_000L)
        watchRepo.recordFinalizedSession(SupportedApps.YOUTUBE_PACKAGE, yesterdayTs, yesterdayTs + 150_000L)

        val vm = HistoryViewModel(
            reelEventRepository = eventRepo,
            watchTimeRepository = watchRepo,
            timeRangeCalculator = calculator,
            nowMillisProvider = { nowMillis },
            zoneProvider = { zone }
        )
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        assertEquals(2, vm.uiState.value.dailySummaries.size)
        assertEquals(2, vm.uiState.value.totalReels)
        assertEquals(240_000L, vm.uiState.value.totalWatchMillis)

        vm.selectAppFilter(SupportedApps.YOUTUBE_PACKAGE)
        assertEquals(1, vm.uiState.value.dailySummaries.size)
        assertEquals(150_000L, vm.uiState.value.totalWatchMillis)

        job.cancel()
    }

    class MainDispatcherRule(
        private val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()
    ) : TestWatcher() {
        override fun starting(description: Description) {
            Dispatchers.setMain(testDispatcher)
        }

        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }

    private class FakeEventRepo(
        private val calculator: TimeRangeCalculator
    ) : ReelEventRepository {
        private var nextId = 1L
        private val flow = MutableStateFlow<List<ReelEvent>>(emptyList())

        override suspend fun recordEvent(event: ReelEvent): Long {
            val id = nextId++
            flow.value = flow.value + event.copy(id = id)
            return id
        }

        override suspend fun recordEvents(events: List<ReelEvent>): List<Long> = events.map { recordEvent(it) }
        override fun observeAllEvents(): Flow<List<ReelEvent>> = flow.map { it.sortedByDescending { e -> e.timestamp } }
        override fun observeRecentEvents(limit: Int): Flow<List<ReelEvent>> = observeAllEvents().map { it.take(limit) }
        override fun observeEventsForPeriod(period: StatsPeriod): Flow<List<ReelEvent>> {
            val range = calculator.rangeFor(period)
            return observeAllEvents().map { list ->
                if (range == null) list else list.filter { it.timestamp in range.startInclusiveMillis until range.endExclusiveMillis }
            }
        }
        override fun observeCountForPeriod(period: StatsPeriod): Flow<Int> = observeEventsForPeriod(period).map { it.size }
        override fun observeAppCountsForPeriod(period: StatsPeriod): Flow<List<AppReelCount>> =
            observeEventsForPeriod(period).map { list ->
                list.groupingBy { it.appPackageName }.eachCount().map { AppReelCount(it.key, it.value) }
            }
        override suspend fun clearAllEvents(): Int = 0
    }

    private class FakeWatchRepo(
        private val calculator: TimeRangeCalculator
    ) : WatchTimeRepository {
        private var nextId = 1L
        private val flow = MutableStateFlow<List<WatchSession>>(emptyList())

        override suspend fun startSession(appPackageName: String, startTimeMillis: Long): Long = 0L
        override suspend fun recordFinalizedSession(
            appPackageName: String,
            startTimeMillis: Long,
            endTimeMillis: Long
        ): Long {
            val id = nextId++
            flow.value = flow.value + WatchSession(
                id = id,
                appPackageName = appPackageName,
                startTimeMillis = startTimeMillis,
                endTimeMillis = endTimeMillis,
                durationMillis = (endTimeMillis - startTimeMillis).coerceAtLeast(0L),
                isActive = false
            )
            return id
        }
        override suspend fun updateActiveSession(sessionId: Long, endTimeMillis: Long, durationMillis: Long) = Unit
        override suspend fun finalizeSession(sessionId: Long, endTimeMillis: Long, durationMillis: Long) = Unit
        override suspend fun discardSession(sessionId: Long) = Unit
        override suspend fun recoverOrphanedActiveSessions(): Int = 0
        override fun observeAllSessions(): Flow<List<WatchSession>> = flow
        override fun observeSessionsForPeriod(period: StatsPeriod): Flow<List<WatchSession>> {
            val range = calculator.rangeFor(period)
            return flow.map { list ->
                if (range == null) list else list.filter {
                    it.endTimeMillis > range.startInclusiveMillis && it.startTimeMillis < range.endExclusiveMillis
                }
            }
        }
        override fun observeTotalDurationForPeriod(period: StatsPeriod): Flow<Long> {
            val range = calculator.rangeFor(period)
            return flow.map { list ->
                list.sumOf { s ->
                    if (range == null) s.durationMillis
                    else if (s.endTimeMillis <= range.startInclusiveMillis || s.startTimeMillis >= range.endExclusiveMillis) 0L
                    else (min(s.endTimeMillis, range.endExclusiveMillis) - max(s.startTimeMillis, range.startInclusiveMillis)).coerceAtLeast(0L)
                }
            }
        }
        override fun observeAppDurationsForPeriod(period: StatsPeriod): Flow<List<AppWatchDuration>> {
            val range = calculator.rangeFor(period)
            return flow.map { list ->
                list.groupBy { it.appPackageName }.mapValues { (_, sessions) ->
                    sessions.sumOf { s ->
                        if (range == null) s.durationMillis
                        else if (s.endTimeMillis <= range.startInclusiveMillis || s.startTimeMillis >= range.endExclusiveMillis) 0L
                        else (min(s.endTimeMillis, range.endExclusiveMillis) - max(s.startTimeMillis, range.startInclusiveMillis)).coerceAtLeast(0L)
                    }
                }.filterValues { it > 0L }.map { AppWatchDuration(it.key, it.value) }
            }
        }
        override fun observeDurationForAppAndPeriod(appPackageName: String, period: StatsPeriod): Flow<Long> =
            observeAppDurationsForPeriod(period).map { list ->
                list.firstOrNull { it.appPackageName == appPackageName }?.totalDurationMillis ?: 0L
            }
        override fun observeTotalDurationInRange(startInclusiveMillis: Long, endExclusiveMillis: Long): Flow<Long> =
            flow.map { 0L }
        override fun observeAppDurationsInRange(startInclusiveMillis: Long, endExclusiveMillis: Long): Flow<List<AppWatchDuration>> =
            flow.map { emptyList() }
        override suspend fun clearAllSessions(): Int = 0
    }
}
