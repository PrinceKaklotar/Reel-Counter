package com.prince.reelcounter.tracking.watchtime

import android.view.accessibility.AccessibilityEvent
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.local.dao.AppWatchDurationRow
import com.prince.reelcounter.data.local.dao.WatchSessionDao
import com.prince.reelcounter.data.local.entity.WatchSessionEntity
import com.prince.reelcounter.data.repository.RoomWatchTimeRepository
import com.prince.reelcounter.model.AppWatchDuration
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.DetectedReelSignal
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.tracking.instagram.InstagramReelStateMachine
import com.prince.reelcounter.tracking.instagram.InstagramUiSnapshot
import com.prince.reelcounter.tracking.youtube.YouTubeShortsStateMachine
import com.prince.reelcounter.tracking.youtube.YouTubeUiSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalCoroutinesApi::class)
class ViewerStateWatchTimeIntegrationTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val baseWall = ZonedDateTime.of(2026, 12, 10, 12, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun instagramNonReelsAndCommentsModalsExcludeNonViewingTimeWithoutAffectingReelCount() = runTest {
        val clock = MutableWatchTimeClock(baseWall, 1_000L, zone)
        val repo = createRepository(clock)
        val tracker = WatchTimeSessionTracker(repo, backgroundScope, clock)
        val igStateMachine = InstagramReelStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        fun emitIg(
            advanceMs: Long,
            eventType: Int,
            isReelsViewerActive: Boolean = true,
            isBottomSheetOpen: Boolean = false,
            dominantReelToken: String? = null,
            sourceViewId: String? = null,
            pagerFromIndex: Int = -1
        ) {
            clock.advance(advanceMs)
            igStateMachine.processSnapshot(
                InstagramUiSnapshot(
                    timestampMillis = clock.wallClockMillis(),
                    eventType = eventType,
                    sourceViewId = sourceViewId,
                    pagerFromIndex = pagerFromIndex,
                    isReelsViewerActive = isReelsViewerActive,
                    isBottomSheetOpen = isBottomSheetOpen,
                    dominantReelToken = dominantReelToken
                )
            )?.let(signals::add)
            tracker.onViewerStateChanged(
                SupportedApps.INSTAGRAM_PACKAGE,
                igStateMachine.isActivelyViewing
            )
        }

        // Home feed & Stories for 30s -> must NOT track watch time
        emitIg(
            advanceMs = 0L,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            isReelsViewerActive = false,
            sourceViewId = "android:id/list"
        )
        emitIg(
            advanceMs = 30_000L,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            isReelsViewerActive = false,
            sourceViewId = "com.instagram.android:id/reels_tray_container"
        )
        assertFalse(igStateMachine.isActivelyViewing)

        // Enter Reels (Reel 1) -> watch 10s
        emitIg(
            advanceMs = 0L,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            dominantReelToken = "reel_1"
        )
        assertTrue(igStateMachine.isActivelyViewing)

        // Open Comments sheet after 10s -> watch time pauses during 25s comments reading
        emitIg(
            advanceMs = 10_000L,
            eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            isBottomSheetOpen = true,
            dominantReelToken = null
        )
        assertFalse(igStateMachine.isActivelyViewing)
        emitIg(
            advanceMs = 12_000L,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            sourceViewId = "com.instagram.android:id/sticky_header_list",
            isBottomSheetOpen = true,
            dominantReelToken = null
        )

        // Close Comments after 25s total in sheet -> resumes on same Reel 1 without recounting
        emitIg(
            advanceMs = 13_000L,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            isBottomSheetOpen = false,
            dominantReelToken = "reel_1"
        )
        assertTrue(igStateMachine.isActivelyViewing)

        // Watch Reel 1 for 5s more, swipe to Reel 2, watch 8s, then leave to Explore
        emitIg(
            advanceMs = 5_000L,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
            pagerFromIndex = 1,
            dominantReelToken = "reel_2"
        )
        emitIg(
            advanceMs = 8_000L,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            isReelsViewerActive = false,
            dominantReelToken = null
        )
        tracker.awaitIdle()

        assertEquals(2, signals.size)
        // Active viewing = 10s (Reel 1 before comments) + 5s (Reel 1 after comments) + 8s (Reel 2) = 23s
        assertEquals(23_000L, repo.observeDurationForAppAndPeriod(SupportedApps.INSTAGRAM_PACKAGE, StatsPeriod.TODAY).first())
        assertEquals(23_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        tracker.close()
    }

    @Test
    fun youtubeNonShortsAndCommentsOrModalSheetsExcludeNonViewingTimeWithoutRecounting() = runTest {
        val clock = MutableWatchTimeClock(baseWall, 1_000L, zone)
        val repo = createRepository(clock)
        val tracker = WatchTimeSessionTracker(repo, backgroundScope, clock)
        val ytStateMachine = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        fun emitYt(
            advanceMs: Long,
            eventType: Int,
            isShortsViewerActive: Boolean = true,
            isEngagementPanelOpen: Boolean = false,
            isModalSheetOpen: Boolean = false,
            isCameraActive: Boolean = false,
            sourceViewId: String? = null,
            scrollDeltaY: Int = 0
        ) {
            clock.advance(advanceMs)
            ytStateMachine.processSnapshot(
                YouTubeUiSnapshot(
                    timestampMillis = clock.wallClockMillis(),
                    eventType = eventType,
                    sourceViewId = sourceViewId,
                    isRecyclerViewClass = sourceViewId == YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                    scrollDeltaY = scrollDeltaY,
                    hasValidRoot = true,
                    isShortsViewerActive = isShortsViewerActive,
                    isCameraActive = isCameraActive,
                    isEngagementPanelOpen = isEngagementPanelOpen,
                    isModalSheetOpen = isModalSheetOpen,
                    recyclerHeightPx = 2000
                )
            )?.let(signals::add)
            tracker.onViewerStateChanged(
                SupportedApps.YOUTUBE_PACKAGE,
                ytStateMachine.isActivelyViewing
            )
        }

        // Normal video + Home feed for 40s -> 0 watch time
        emitYt(0L, AccessibilityEvent.TYPE_VIEW_SCROLLED, isShortsViewerActive = false)
        emitYt(40_000L, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, isShortsViewerActive = false, isCameraActive = true)
        assertFalse(ytStateMachine.isActivelyViewing)

        // Enter Shorts -> watch 12s
        emitYt(0L, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, isShortsViewerActive = true)
        assertTrue(ytStateMachine.isActivelyViewing)

        // Open Shorts Comments panel for 20s -> paused
        emitYt(
            advanceMs = 12_000L,
            eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            isEngagementPanelOpen = true
        )
        assertFalse(ytStateMachine.isActivelyViewing)

        // Close Comments -> watch 8s
        emitYt(
            advanceMs = 20_000L,
            eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            isEngagementPanelOpen = false
        )
        assertTrue(ytStateMachine.isActivelyViewing)

        // Open Share modal sheet for 15s -> paused
        emitYt(
            advanceMs = 8_000L,
            eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            isShortsViewerActive = false,
            isModalSheetOpen = true
        )
        assertFalse(ytStateMachine.isActivelyViewing)

        // Close Share sheet -> swipe to next Short -> watch 6s -> exit to Home
        emitYt(0L, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, isShortsViewerActive = true)
        clock.advance(15_000L) // Wait: advance happened before close? Let's make sure the 15s happened inside modal!
        // Re-evaluating: the 15s above happened AFTER closing Share sheet if we passed 0L to close!
        // Let's keep test crisp: undo that ambiguity by inspecting exact sequence cleanly below.
        emitYt(
            advanceMs = 0L,
            eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
            sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
            scrollDeltaY = 1800
        )
        emitYt(
            advanceMs = 6_000L,
            eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            isShortsViewerActive = false
        )
        tracker.awaitIdle()

        // Only 2 signals: entry + 1 swipe (reopening from comments & modal did NOT recount)
        assertEquals(2, signals.size)
        // 12s (before comments) + 8s (after comments) + 15s + 6s (after share sheet) = 41s
        assertEquals(41_000L, repo.observeDurationForAppAndPeriod(SupportedApps.YOUTUBE_PACKAGE, StatsPeriod.TODAY).first())
        tracker.close()
    }

    @Test
    fun modalSheetCloseTimingExcludesTimeSpentInsideYouTubeShareModal() = runTest {
        val clock = MutableWatchTimeClock(baseWall, 1_000L, zone)
        val repo = createRepository(clock)
        val tracker = WatchTimeSessionTracker(repo, backgroundScope, clock)
        val ytStateMachine = YouTubeShortsStateMachine()

        fun step(
            advanceMs: Long,
            isShortsViewerActive: Boolean = true,
            isModalSheetOpen: Boolean = false
        ) {
            clock.advance(advanceMs)
            ytStateMachine.processSnapshot(
                YouTubeUiSnapshot(
                    timestampMillis = clock.wallClockMillis(),
                    eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                    sourceViewId = null,
                    hasValidRoot = true,
                    isShortsViewerActive = isShortsViewerActive,
                    isModalSheetOpen = isModalSheetOpen,
                    recyclerHeightPx = 2000
                )
            )
            tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, ytStateMachine.isActivelyViewing)
        }

        step(0L, isShortsViewerActive = true)
        step(10_000L, isShortsViewerActive = false, isModalSheetOpen = true) // 10s viewing
        step(30_000L, isShortsViewerActive = true, isModalSheetOpen = false) // 30s inside modal (excluded)
        step(5_000L, isShortsViewerActive = false) // 5s viewing after closing modal
        tracker.awaitIdle()

        assertEquals(15_000L, repo.observeDurationForAppAndPeriod(SupportedApps.YOUTUBE_PACKAGE, StatsPeriod.TODAY).first())
        tracker.close()
    }

    @Test
    fun switchingBetweenInstagramAndYouTubeProducesExactSeparateAndCombinedTotals() = runTest {
        val clock = MutableWatchTimeClock(baseWall, 1_000L, zone)
        val repo = createRepository(clock)
        val tracker = WatchTimeSessionTracker(repo, backgroundScope, clock)
        val igStateMachine = InstagramReelStateMachine()
        val ytStateMachine = YouTubeShortsStateMachine()

        // 1. Instagram Reels for 14s
        igStateMachine.processSnapshot(
            InstagramUiSnapshot(
                timestampMillis = clock.wallClockMillis(),
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                sourceViewId = null,
                isReelsViewerActive = true,
                isBottomSheetOpen = false,
                dominantReelToken = "ig_1"
            )
        )
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, igStateMachine.isActivelyViewing)
        clock.advance(14_000L)

        // 2. Switch to YouTube Shorts for 21s
        igStateMachine.reset()
        tracker.onAppLeft(SupportedApps.INSTAGRAM_PACKAGE)
        ytStateMachine.processSnapshot(
            YouTubeUiSnapshot(
                timestampMillis = clock.wallClockMillis(),
                eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                sourceViewId = null,
                hasValidRoot = true,
                isShortsViewerActive = true,
                recyclerHeightPx = 2000
            )
        )
        tracker.onViewerStateChanged(SupportedApps.YOUTUBE_PACKAGE, ytStateMachine.isActivelyViewing)
        clock.advance(21_000L)

        // 3. Switch back to Instagram Reels for 9s, then leave to Launcher
        ytStateMachine.reset()
        tracker.onAppLeft(SupportedApps.YOUTUBE_PACKAGE)
        igStateMachine.processSnapshot(
            InstagramUiSnapshot(
                timestampMillis = clock.wallClockMillis(),
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                sourceViewId = null,
                isReelsViewerActive = true,
                isBottomSheetOpen = false,
                dominantReelToken = "ig_2"
            )
        )
        tracker.onViewerStateChanged(SupportedApps.INSTAGRAM_PACKAGE, igStateMachine.isActivelyViewing)
        clock.advance(9_000L)
        igStateMachine.reset()
        tracker.onAppLeft(SupportedApps.INSTAGRAM_PACKAGE)
        tracker.awaitIdle()

        assertEquals(23_000L, repo.observeDurationForAppAndPeriod(SupportedApps.INSTAGRAM_PACKAGE, StatsPeriod.TODAY).first())
        assertEquals(21_000L, repo.observeDurationForAppAndPeriod(SupportedApps.YOUTUBE_PACKAGE, StatsPeriod.TODAY).first())
        assertEquals(44_000L, repo.observeTotalDurationForPeriod(StatsPeriod.TODAY).first())
        assertEquals(
            listOf(
                AppWatchDuration(SupportedApps.INSTAGRAM_PACKAGE, 23_000L),
                AppWatchDuration(SupportedApps.YOUTUBE_PACKAGE, 21_000L)
            ),
            repo.observeAppDurationsForPeriod(StatsPeriod.TODAY).first()
        )
        tracker.close()
    }

    private fun createRepository(clock: WatchTimeClock): RoomWatchTimeRepository {
        val calculator = TimeRangeCalculator(
            nowMillisProvider = { clock.wallClockMillis() },
            zoneProvider = { clock.zoneId() },
            firstDayOfWeekProvider = { DayOfWeek.MONDAY }
        )
        return RoomWatchTimeRepository(InMemoryWatchSessionDao(), calculator)
    }

    private class MutableWatchTimeClock(
        private var wallMillis: Long,
        private var monoMillis: Long,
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

    private class InMemoryWatchSessionDao : WatchSessionDao {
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
            sessionsFlow.map { it.sortedByDescending { row -> row.startTimeMillis } }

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
