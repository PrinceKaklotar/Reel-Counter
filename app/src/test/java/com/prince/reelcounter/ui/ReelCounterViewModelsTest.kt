package com.prince.reelcounter.ui

import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.model.AppReelCount
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.ui.screens.analytics.AnalyticsViewModel
import com.prince.reelcounter.ui.screens.history.HistoryViewModel
import com.prince.reelcounter.ui.screens.home.HomeViewModel
import com.prince.reelcounter.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class ReelCounterViewModelsTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 9, 16, 0, 0, 0, zone)

    @Test
    fun homeViewModelStartsEmptyAndUpdatesWhenEventsArrive() = runTest {
        val repository = createFakeRepository()
        val viewModel = HomeViewModel(repository)

        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(0, viewModel.uiState.value.todayCount)
        assertFalse(viewModel.uiState.value.hasAnyData)
        assertTrue(viewModel.uiState.value.recentEvents.isEmpty())

        val todayMillis = now.toInstant().toEpochMilli() - 60_000L
        repository.recordEvent(
            ReelEvent(
                appPackageName = "com.instagram.android",
                timestamp = todayMillis,
                detectionMethod = "SCROLL",
                confidence = 0.94f
            )
        )

        val state = viewModel.uiState.value
        assertEquals(1, state.todayCount)
        assertEquals(1, state.weeklyCount)
        assertEquals(1, state.monthlyCount)
        assertEquals(1, state.allTimeCount)
        assertTrue(state.hasAnyData)
        assertEquals(1, state.topAppsToday.size)
        assertEquals(1, state.recentEvents.size)

        job.cancel()
    }

    @Test
    fun analyticsViewModelSwitchesPeriodsAndReflectsEmptyOrPopulatedData() = runTest {
        val repository = createFakeRepository()
        val lastMonthMillis = ZonedDateTime.of(2026, 11, 20, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        repository.recordEvent(
            ReelEvent(
                appPackageName = "com.google.android.youtube",
                timestamp = lastMonthMillis,
                detectionMethod = "VIEW_NODE",
                confidence = 0.89f
            )
        )

        val viewModel = AnalyticsViewModel(repository)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(StatsPeriod.TODAY, viewModel.uiState.value.selectedPeriod)
        assertEquals(0, viewModel.uiState.value.totalCount)
        assertTrue(viewModel.uiState.value.appCounts.isEmpty())

        viewModel.selectPeriod(StatsPeriod.ALL_TIME)
        assertEquals(StatsPeriod.ALL_TIME, viewModel.uiState.value.selectedPeriod)
        assertEquals(1, viewModel.uiState.value.totalCount)
        assertEquals(1, viewModel.uiState.value.appCounts.size)

        job.cancel()
    }

    @Test
    fun historyViewModelFiltersByPeriodAndAppPackage() = runTest {
        val repository = createFakeRepository()
        val todayMillis = now.toInstant().toEpochMilli() - 5_000L
        val earlierWeekMillis = ZonedDateTime.of(2026, 12, 7, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        repository.recordEvents(
            listOf(
                ReelEvent(appPackageName = "com.instagram.android", timestamp = todayMillis, detectionMethod = "SCROLL", confidence = 0.95f),
                ReelEvent(appPackageName = "com.facebook.katana", timestamp = earlierWeekMillis, detectionMethod = "SCROLL", confidence = 0.85f)
            )
        )

        val viewModel = HistoryViewModel(repository)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(2, viewModel.uiState.value.dailySummaries.size)
        assertEquals(2, viewModel.uiState.value.totalReels)

        viewModel.selectAppFilter("com.facebook.katana")
        assertEquals(1, viewModel.uiState.value.dailySummaries.size)
        assertEquals(1, viewModel.uiState.value.totalReels)
        assertEquals("com.facebook.katana", viewModel.uiState.value.selectedAppPackage)

        // Switching to TODAY drops com.facebook.katana since it wasn't watched today
        viewModel.selectPeriod(StatsPeriod.TODAY)
        assertNull(viewModel.uiState.value.selectedAppPackage)
        assertEquals(1, viewModel.uiState.value.dailySummaries.size)
        assertEquals(1, viewModel.uiState.value.dailySummaries.first().instagramReels)

        job.cancel()
    }

    @Test
    fun settingsViewModelClearsLocalEventsAfterConfirmation() = runTest {
        val repository = createFakeRepository()
        val overlayController = FakeOverlayController(permissionGranted = true)
        val accessibilityController = FakeAccessibilityStatusController()
        repository.recordEvent(
            ReelEvent(
                appPackageName = "com.instagram.android",
                timestamp = now.toInstant().toEpochMilli(),
                detectionMethod = "SCROLL",
                confidence = 0.91f
            )
        )

        val viewModel = SettingsViewModel(repository, overlayController, accessibilityController)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertEquals(1, viewModel.uiState.value.totalStoredEvents)
        assertFalse(viewModel.uiState.value.showClearDataDialog)

        viewModel.requestClearData()
        assertTrue(viewModel.uiState.value.showClearDataDialog)

        viewModel.confirmClearData()
        assertFalse(viewModel.uiState.value.showClearDataDialog)
        assertEquals(0, viewModel.uiState.value.totalStoredEvents)

        job.cancel()
    }

    @Test
    fun settingsViewModelManagesOverlayAndAccessibilityStatuses() = runTest {
        val repository = createFakeRepository()
        val overlayController = FakeOverlayController(permissionGranted = false)
        val accessibilityController = FakeAccessibilityStatusController()
        val viewModel = SettingsViewModel(repository, overlayController, accessibilityController)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        assertFalse(viewModel.uiState.value.hasOverlayPermission)
        assertFalse(viewModel.uiState.value.isOverlayRunning)
        assertFalse(viewModel.uiState.value.isAccessibilityEnabled)
        assertFalse(viewModel.uiState.value.isAccessibilityConnected)

        // Cannot start without permission
        viewModel.toggleOverlay()
        assertFalse(viewModel.uiState.value.isOverlayRunning)

        // Grant permissions and refresh on resume
        overlayController.permissionGranted = true
        accessibilityController.enabled = true
        accessibilityController.connectedFlow.value = true
        viewModel.refreshSystemStatuses()
        assertTrue(viewModel.uiState.value.hasOverlayPermission)
        assertTrue(viewModel.uiState.value.isAccessibilityEnabled)
        assertTrue(viewModel.uiState.value.isAccessibilityConnected)

        // Start and stop overlay
        viewModel.toggleOverlay()
        assertTrue(viewModel.uiState.value.isOverlayRunning)

        viewModel.toggleOverlay()
        assertFalse(viewModel.uiState.value.isOverlayRunning)

        // Revoking overlay permission while running stops the overlay
        viewModel.toggleOverlay()
        assertTrue(viewModel.uiState.value.isOverlayRunning)
        overlayController.permissionGranted = false
        viewModel.refreshSystemStatuses()
        assertFalse(viewModel.uiState.value.hasOverlayPermission)
        assertFalse(viewModel.uiState.value.isOverlayRunning)

        job.cancel()
    }

    private fun createFakeRepository(): FakeReelEventRepository {
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { now.toInstant().toEpochMilli() },
            zoneProvider = { zone },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        return FakeReelEventRepository(calculator)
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

    private class FakeReelEventRepository(
        private val timeRangeCalculator: TimeRangeCalculator
    ) : ReelEventRepository {
        private var nextId = 1L
        private val eventsFlow = MutableStateFlow<List<ReelEvent>>(emptyList())

        override suspend fun recordEvent(event: ReelEvent): Long {
            val assigned = if (event.id == 0L) nextId++ else event.id
            eventsFlow.value = eventsFlow.value + event.copy(id = assigned)
            return assigned
        }

        override suspend fun recordEvents(events: List<ReelEvent>): List<Long> {
            return events.map { recordEvent(it) }
        }

        override fun observeAllEvents(): Flow<List<ReelEvent>> {
            return eventsFlow.map { list ->
                list.sortedWith(compareByDescending<ReelEvent> { it.timestamp }.thenByDescending { it.id })
            }
        }

        override fun observeRecentEvents(limit: Int): Flow<List<ReelEvent>> {
            return observeAllEvents().map { it.take(limit) }
        }

        override fun observeEventsForPeriod(period: StatsPeriod): Flow<List<ReelEvent>> {
            val range = timeRangeCalculator.rangeFor(period)
            return observeAllEvents().map { list ->
                if (range == null) list
                else list.filter { it.timestamp in range.startInclusiveMillis until range.endExclusiveMillis }
            }
        }

        override fun observeCountForPeriod(period: StatsPeriod): Flow<Int> {
            return observeEventsForPeriod(period).map { it.size }
        }

        override fun observeAppCountsForPeriod(period: StatsPeriod): Flow<List<AppReelCount>> {
            return observeEventsForPeriod(period).map { list ->
                list.groupingBy { it.appPackageName }
                    .eachCount()
                    .entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .map { AppReelCount(it.key, it.value) }
            }
        }

        override suspend fun clearAllEvents(): Int {
            val count = eventsFlow.value.size
            eventsFlow.value = emptyList()
            return count
        }
    }

    private class FakeOverlayController(
        var permissionGranted: Boolean
    ) : OverlayController {
        private val runningFlow = MutableStateFlow(false)
        override val isOverlayRunning: StateFlow<Boolean> = runningFlow.asStateFlow()

        override fun hasOverlayPermission(): Boolean = permissionGranted

        override fun startOverlay(): Boolean {
            if (!permissionGranted) return false
            runningFlow.value = true
            return true
        }

        override fun stopOverlay() {
            runningFlow.value = false
        }
    }

    private class FakeAccessibilityStatusController : AccessibilityStatusController {
        var enabled: Boolean = false
        val connectedFlow = MutableStateFlow(false)
        private val activePackageFlow = MutableStateFlow<String?>(null)

        override val isServiceConnected: StateFlow<Boolean> = connectedFlow.asStateFlow()
        override val activePackageName: StateFlow<String?> = activePackageFlow.asStateFlow()

        override fun isAccessibilityServiceEnabled(): Boolean = enabled
    }
}
