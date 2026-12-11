package com.prince.reelcounter.tracking.youtube

import android.view.accessibility.AccessibilityEvent
import com.prince.reelcounter.tracking.DetectedReelSignal
import com.prince.reelcounter.tracking.SupportedApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeShortsStateMachineTest {

    @Test
    fun homeInlinePreviewNormalVideoSearchProfileAndCameraNeverCount() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        // YouTube Home feed scroll (results RecyclerView with adapter indices)
        listOf(247, 218, 250, 171, 119).forEachIndexed { idx, dy ->
            sm.processSnapshot(
                nonShortsSnapshot(
                    ts = 1_000L + idx * 16L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "com.google.android.youtube:id/results",
                    isRecyclerViewClass = true,
                    itemCount = 8,
                    fromIndex = 0,
                    toIndex = 2,
                    scrollDeltaY = dy
                )
            )?.let(signals::add)
        }

        // Home inline auto-play preview SeekBar / overlay content changes
        sm.processSnapshot(
            nonShortsSnapshot(
                ts = 2_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                sourceViewId = "com.google.android.youtube:id/inline_playback_time_bar"
            )
        )?.let(signals::add)

        // Normal video watch_player + watch_panel scrolling
        listOf(257, 261, 228, 224).forEachIndexed { idx, dy ->
            sm.processSnapshot(
                nonShortsSnapshot(
                    ts = 3_000L + idx * 16L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "com.google.android.youtube:id/results",
                    isRecyclerViewClass = true,
                    itemCount = 9,
                    fromIndex = 1,
                    toIndex = 3,
                    scrollDeltaY = dy
                )
            )?.let(signals::add)
        }

        // Shorts Camera (CreationModesActivity -> reel_container / reel_camera_layout)
        sm.processSnapshot(
            YouTubeUiSnapshot(
                timestampMillis = 4_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                sourceViewId = null,
                isCameraActive = true
            )
        )?.let(signals::add)

        assertTrue(signals.isEmpty())
        assertFalse(sm.state.isInShortsViewer)
    }

    @Test
    fun enteringShortsCountsOnceAndIgnoresIdlePlaybackEvents() {
        val sm = YouTubeShortsStateMachine()

        val entry = sm.processSnapshot(
            shortsSnapshot(
                ts = 1_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            )
        )
        assertNotNull(entry)
        assertEquals(SupportedApps.YOUTUBE_PACKAGE, entry?.appPackageName)
        assertEquals(YouTubeShortsStateMachine.METHOD_SHORTS_ENTRY, entry?.detectionMethod)
        assertTrue(sm.state.isInShortsViewer)

        // Zero-delta initial layout settle, SeekBar scrub events, and idle content changes
        assertNull(
            sm.processSnapshot(
                shortsSnapshot(
                    ts = 1_100L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                    isRecyclerViewClass = true,
                    scrollDeltaY = 0
                )
            )
        )
        for (i in 1..15) {
            assertNull(
                sm.processSnapshot(
                    shortsSnapshot(
                        ts = 1_500L + i * 1_000L,
                        eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                        sourceViewId = "com.google.android.youtube:id/reel_time_bar"
                    )
                )
            )
        }
    }

    @Test
    fun singleSwipeBurstWithMirroredContainersAndTrailingSettleCountsExactlyOne() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        // Exact event burst pattern observed on SM_E156B for one upward swipe (2095 px):
        // SeekBar reset + reel_recycler positive deltas + mirrored ViewGroup/FrameLayout events
        sm.processSnapshot(
            shortsSnapshot(
                ts = 3_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                sourceViewId = "com.google.android.youtube:id/reel_time_bar"
            )
        )?.let(signals::add)

        val steps = listOf(556, 564, 939, 36)
        steps.forEachIndexed { idx, dy ->
            val t = 3_020L + idx * 16L
            // Primary reel_recycler event
            sm.processSnapshot(
                shortsSnapshot(
                    ts = t,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                    isRecyclerViewClass = true,
                    scrollDeltaY = dy
                )
            )?.let(signals::add)

            // Mirrored FrameLayout / ViewGroup child events (including negative outgoing delta)
            val mirroredDy = if (idx == 2) -1156 else dy
            sm.processSnapshot(
                shortsSnapshot(
                    ts = t + 1L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "com.google.android.youtube:id/reel_player_page_container",
                    isRecyclerViewClass = false,
                    scrollDeltaY = mirroredDy
                )
            )?.let(signals::add)
        }

        // Initial entry (+1) + 1 swipe (+1) = 2
        assertEquals(2, signals.size)
        assertEquals(YouTubeShortsStateMachine.METHOD_SHORTS_ENTRY, signals[0].detectionMethod)
        assertEquals(YouTubeShortsStateMachine.METHOD_SHORTS_SCROLL, signals[1].detectionMethod)
        // Trailing 36 px settle must be completely absorbed so next swipe starts from 0
        assertEquals(0, sm.state.pendingScrollDeltaY)
        assertEquals(0, sm.state.settleIgnoreRemainingPx)
    }

    @Test
    fun fiveConsecutiveSwipesProduceExactlyFiveAdditionalCounts() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        val swipeBursts = listOf(
            listOf(550, 456, 1083, 6),
            listOf(527, 543, 1024, 1),
            listOf(532, 534, 1028, 1),
            listOf(228, 200, 1417, 250),
            listOf(582, 556, 957)
        )

        var time = 4_000L
        swipeBursts.forEach { burst ->
            burst.forEach { dy ->
                sm.processSnapshot(
                    shortsSnapshot(
                        ts = time,
                        eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                        sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                        isRecyclerViewClass = true,
                        scrollDeltaY = dy
                    )
                )?.let(signals::add)
                time += 16L
            }
            time += 2_500L
        }

        // 1 entry + 5 swipes = 6 total
        assertEquals(6, signals.size)
    }

    @Test
    fun partialSwipeThatSnapsBackNeverCountsAndDoesNotAccumulateAcrossAttempts() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        // Attempt 1: user drags up 700 px (< 70% of 2095 = 1466) then snaps back down (-700 px)
        sm.processSnapshot(
            shortsSnapshot(
                ts = 3_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = 700
            )
        )?.let(signals::add)
        sm.processSnapshot(
            shortsSnapshot(
                ts = 3_120L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = -700
            )
        )?.let(signals::add)
        assertEquals(0, sm.state.pendingScrollDeltaY)

        // Attempt 2: user drags 900 px without negative callback, stops, then 1.2s later drags 900 px again.
        // Because partial swipe expires after PARTIAL_SWIPE_EXPIRY_MS (1000ms), neither counts nor sums to 1800.
        sm.processSnapshot(
            shortsSnapshot(
                ts = 5_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = 900
            )
        )?.let(signals::add)
        sm.processSnapshot(
            shortsSnapshot(
                ts = 6_200L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = 900
            )
        )?.let(signals::add)

        // Only initial entry counted
        assertEquals(1, signals.size)
    }

    @Test
    fun rapidConsecutiveSwipesCountEachCompletedTransition() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        // Three rapid swipes 300ms apart, first settling slightly shy at 2050px before next starts
        val rapidBursts = listOf(
            listOf(600, 900, 550),
            listOf(550, 600, 945),
            listOf(700, 800, 595)
        )
        var t = 2_000L
        rapidBursts.forEach { burst ->
            burst.forEach { dy ->
                sm.processSnapshot(
                    shortsSnapshot(
                        ts = t,
                        eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                        sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                        isRecyclerViewClass = true,
                        scrollDeltaY = dy
                    )
                )?.let(signals::add)
                t += 20L
            }
            t += 250L
        }

        // 1 entry + 3 rapid swipes = 4
        assertEquals(4, signals.size)
    }

    @Test
    fun duplicateSameTimestampAndNullSourceNonRecyclerEventsAreIgnored() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        // Duplicate delivery at identical timestamp & dy should be dropped once
        sm.processSnapshot(
            shortsSnapshot(
                ts = 2_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = 800
            )
        )?.let(signals::add)
        sm.processSnapshot(
            shortsSnapshot(
                ts = 2_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = 800
            )
        )?.let(signals::add)
        assertEquals(800, sm.state.pendingScrollDeltaY)

        // Null sourceViewId on populated RecyclerView (comments/list itemCount >= 0) must be ignored
        sm.processSnapshot(
            shortsSnapshot(
                ts = 2_020L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = null,
                isRecyclerViewClass = true,
                itemCount = 49,
                fromIndex = 15,
                toIndex = 20,
                scrollDeltaY = 900
            )
        )?.let(signals::add)
        assertEquals(1, signals.size)

        // Null sourceViewId fallback on RecyclerView with item=-1, from=-1, to=-1 completes the swipe
        sm.processSnapshot(
            shortsSnapshot(
                ts = 2_040L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = null,
                isRecyclerViewClass = true,
                itemCount = -1,
                fromIndex = -1,
                toIndex = -1,
                scrollDeltaY = 1295
            )
        )?.let(signals::add)
        assertEquals(2, signals.size)
    }

    @Test
    fun commentsEngagementPanelAndModalBottomSheetsSuspendWithoutResetOrExtraCount() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        // Enter Shorts (+1)
        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        // Open Shorts Comments (app_engagement_panel_wrapper while reel_watch_fragment_root remains)
        sm.processSnapshot(
            shortsSnapshot(
                ts = 2_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                isEngagementPanelOpen = true
            )
        )?.let(signals::add)
        assertTrue(sm.state.isInShortsViewer)
        assertTrue(sm.state.isEngagementPanelOpen)

        // Scroll inside Comments panel extensively
        listOf(271, 234, 600, 700, 500).forEachIndexed { idx, dy ->
            sm.processSnapshot(
                shortsSnapshot(
                    ts = 2_100L + idx * 16L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "com.google.android.youtube:id/results",
                    isRecyclerViewClass = true,
                    itemCount = 49,
                    fromIndex = 15,
                    toIndex = 20,
                    scrollDeltaY = dy,
                    isEngagementPanelOpen = true
                )
            )?.let(signals::add)
        }

        // Close Comments -> back on same Short (0 additional counts)
        sm.processSnapshot(shortsSnapshot(ts = 3_000L, eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED))
            ?.let(signals::add)
        assertTrue(sm.state.isInShortsViewer)
        assertFalse(sm.state.isEngagementPanelOpen)

        // Open Share modal bottom sheet (dialog window has isShortsViewerActive = false, isModalSheetOpen = true)
        sm.processSnapshot(
            YouTubeUiSnapshot(
                timestampMillis = 4_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                sourceViewId = null,
                hasValidRoot = true,
                isShortsViewerActive = false,
                isModalSheetOpen = true
            )
        )?.let(signals::add)
        assertTrue(sm.state.isInShortsViewer)
        assertTrue(sm.state.isModalSheetOpen)

        // Scroll inside Share sheet
        sm.processSnapshot(
            YouTubeUiSnapshot(
                timestampMillis = 4_100L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = "com.google.android.youtube:id/bottom_sheet_list",
                isRecyclerViewClass = true,
                scrollDeltaY = 1800,
                hasValidRoot = true,
                isShortsViewerActive = false,
                isModalSheetOpen = true
            )
        )?.let(signals::add)

        // Dismiss Share sheet -> back to same Short (0 counts)
        sm.processSnapshot(shortsSnapshot(ts = 5_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)
        assertTrue(sm.state.isInShortsViewer)
        assertFalse(sm.state.isModalSheetOpen)

        // Genuine swipe AFTER modal close still counts normally (+1)
        listOf(550, 600, 945).forEachIndexed { idx, dy ->
            sm.processSnapshot(
                shortsSnapshot(
                    ts = 6_000L + idx * 16L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                    isRecyclerViewClass = true,
                    scrollDeltaY = dy
                )
            )?.let(signals::add)
        }

        assertEquals(2, signals.size)
        assertEquals(YouTubeShortsStateMachine.METHOD_SHORTS_ENTRY, signals[0].detectionMethod)
        assertEquals(YouTubeShortsStateMachine.METHOD_SHORTS_SCROLL, signals[1].detectionMethod)
    }

    @Test
    fun leavingShortsToHomeResetsSessionAndReenteringCountsOnce() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        // Enter Shorts (+1)
        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        // Transient null root frame must NOT reset active session
        sm.processSnapshot(
            YouTubeUiSnapshot(
                timestampMillis = 1_500L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                sourceViewId = null,
                hasValidRoot = false
            )
        )?.let(signals::add)
        assertTrue(sm.state.isInShortsViewer)

        // Navigate to Home -> resets session
        sm.processSnapshot(nonShortsSnapshot(ts = 2_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)
        assertFalse(sm.state.isInShortsViewer)

        // Re-enter Shorts -> counts +1
        sm.processSnapshot(shortsSnapshot(ts = 3_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        assertEquals(2, signals.size)
        assertEquals(YouTubeShortsStateMachine.METHOD_SHORTS_ENTRY, signals[0].detectionMethod)
        assertEquals(YouTubeShortsStateMachine.METHOD_SHORTS_ENTRY, signals[1].detectionMethod)
    }

    @Test
    fun backwardSwipeDownToPreviousShortDoesNotCountOrPoisonNextForwardSwipe() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        sm.processSnapshot(shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED))
            ?.let(signals::add)

        // Swipe down (-2095 px)
        listOf(-600, -700, -795).forEachIndexed { idx, dy ->
            sm.processSnapshot(
                shortsSnapshot(
                    ts = 2_000L + idx * 16L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                    isRecyclerViewClass = true,
                    scrollDeltaY = dy
                )
            )?.let(signals::add)
        }
        assertEquals(0, sm.state.pendingScrollDeltaY)
        assertEquals(1, signals.size)

        // Next forward swipe (+2095 px) still counts cleanly
        listOf(550, 600, 945).forEachIndexed { idx, dy ->
            sm.processSnapshot(
                shortsSnapshot(
                    ts = 4_000L + idx * 16L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                    isRecyclerViewClass = true,
                    scrollDeltaY = dy
                )
            )?.let(signals::add)
        }
        assertEquals(2, signals.size)
    }

    @Test
    fun quickSettingsAndNotificationShadePauseWithoutRecountingCurrentShort() {
        val sm = YouTubeShortsStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        // Enter Shorts -> +1
        sm.processSnapshot(
            shortsSnapshot(ts = 1_000L, eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        )?.let(signals::add)
        assertTrue(sm.isActivelyViewing)

        // Partial swipe before shade opens
        sm.processSnapshot(
            shortsSnapshot(
                ts = 1_500L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = 400
            )
        )?.let(signals::add)

        // Open Quick Settings / Notification Shade -> pauses viewing, clears partial scroll, preserves session
        sm.setSystemOverlayPaused(true)
        assertFalse(sm.isActivelyViewing)
        assertTrue(sm.state.isInShortsViewer)
        assertEquals(0, sm.state.pendingScrollDeltaY)

        // Events arriving while shade is open (even non-Shorts frame) must not reset or count
        sm.processSnapshot(
            nonShortsSnapshot(ts = 2_000L, eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        )?.let(signals::add)
        assertTrue(sm.state.isInShortsViewer)

        // Close shade without scrolling -> 0 new count
        sm.setSystemOverlayPaused(false)
        assertTrue(sm.isActivelyViewing)
        sm.processSnapshot(
            shortsSnapshot(ts = 3_000L, eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        )?.let(signals::add)
        assertEquals(1, signals.size)

        // Genuine scroll to next Short -> exactly +1
        sm.processSnapshot(
            shortsSnapshot(
                ts = 4_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = YouTubeShortsStateMachine.REEL_RECYCLER_ID,
                isRecyclerViewClass = true,
                scrollDeltaY = 1600
            )
        )?.let(signals::add)
        assertEquals(2, signals.size)
    }

    private fun shortsSnapshot(
        ts: Long,
        eventType: Int,
        sourceViewId: String? = null,
        isRecyclerViewClass: Boolean = false,
        itemCount: Int = -1,
        fromIndex: Int = -1,
        toIndex: Int = -1,
        scrollDeltaY: Int = 0,
        isEngagementPanelOpen: Boolean = false,
        recyclerHeightPx: Int = 2095
    ): YouTubeUiSnapshot {
        return YouTubeUiSnapshot(
            timestampMillis = ts,
            eventType = eventType,
            sourceViewId = sourceViewId,
            isRecyclerViewClass = isRecyclerViewClass,
            itemCount = itemCount,
            fromIndex = fromIndex,
            toIndex = toIndex,
            scrollDeltaY = scrollDeltaY,
            hasValidRoot = true,
            isShortsViewerActive = true,
            isEngagementPanelOpen = isEngagementPanelOpen,
            recyclerHeightPx = recyclerHeightPx
        )
    }

    private fun nonShortsSnapshot(
        ts: Long,
        eventType: Int,
        sourceViewId: String? = null,
        isRecyclerViewClass: Boolean = false,
        itemCount: Int = -1,
        fromIndex: Int = -1,
        toIndex: Int = -1,
        scrollDeltaY: Int = 0
    ): YouTubeUiSnapshot {
        return YouTubeUiSnapshot(
            timestampMillis = ts,
            eventType = eventType,
            sourceViewId = sourceViewId,
            isRecyclerViewClass = isRecyclerViewClass,
            itemCount = itemCount,
            fromIndex = fromIndex,
            toIndex = toIndex,
            scrollDeltaY = scrollDeltaY,
            hasValidRoot = true,
            isShortsViewerActive = false
        )
    }
}
