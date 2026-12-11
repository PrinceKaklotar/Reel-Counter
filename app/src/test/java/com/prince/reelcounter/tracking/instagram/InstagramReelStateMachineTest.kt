package com.prince.reelcounter.tracking.instagram

import android.view.accessibility.AccessibilityEvent
import com.prince.reelcounter.tracking.DetectedReelSignal
import com.prince.reelcounter.tracking.SupportedApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramReelStateMachineTest {

    @Test
    fun initialReelEntryCountsFirstConfirmedReelOnce() {
        val sm = InstagramReelStateMachine()

        // Loading frame before dominant media node renders -> waits
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    dominantReelToken = null
                )
            )
        )
        assertFalse(sm.state.isInReelsViewer)
        assertFalse(sm.state.hasCountedCurrentSessionReel)

        // First valid Reel appears -> +1
        val entry = sm.processSnapshot(
            snapshot(
                ts = 1_150L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                sourceViewId = "com.instagram.android:id/swipeable_tab_view_pager",
                dominantReelToken = "hash_reel_1"
            )
        )
        assertNotNull(entry)
        assertEquals(SupportedApps.INSTAGRAM_PACKAGE, entry?.appPackageName)
        assertEquals(InstagramReelStateMachine.METHOD_REELS_ENTRY, entry?.detectionMethod)
        assertTrue(sm.state.isInReelsViewer)
        assertTrue(sm.state.hasCountedCurrentSessionReel)
        assertEquals("hash_reel_1", sm.state.lastConfirmedReelToken)

        // Initial ViewPager index sync for Reel 1 -> 0 additional counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_300L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 0,
                    dominantReelToken = "hash_reel_1"
                )
            )
        )
        assertEquals(0, sm.state.lastConfirmedPagerIndex)
    }

    @Test
    fun oneSwipeProducingMultipleAccessibilityEventsCountsExactlyOnce() {
        val sm = InstagramReelStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        // Entry Reel 1 at index 0
        sm.processSnapshot(
            snapshot(
                ts = 1_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 0,
                dominantReelToken = "hash_reel_1"
            )
        )?.let(signals::add)

        // Real swipe trace: outgoing shrinking -> mid-swipe split -> incoming dominant -> delayed scroll settle burst
        val swipeEvents = listOf(
            snapshot(
                ts = 2_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                dominantReelToken = "hash_reel_1"
            ),
            snapshot(
                ts = 2_070L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                dominantReelToken = null // 60% / 40% mid-swipe
            ),
            snapshot(
                ts = 2_190L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                dominantReelToken = "hash_reel_2" // incoming crossed >=65%
            ),
            snapshot(
                ts = 2_450L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                sourceViewId = InstagramReelStateMachine.SCRUBBER_VIEW_ID,
                dominantReelToken = "hash_reel_2"
            ),
            snapshot(
                ts = 3_050L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 0,
                scrollDeltaY = 478,
                dominantReelToken = "hash_reel_2"
            ),
            snapshot(
                ts = 3_150L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 0,
                scrollDeltaY = 648,
                dominantReelToken = "hash_reel_2"
            ),
            snapshot(
                ts = 3_600L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 1,
                scrollDeltaY = 940,
                dominantReelToken = "hash_reel_2"
            ),
            snapshot(
                ts = 3_660L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 1,
                scrollDeltaY = 8,
                dominantReelToken = "hash_reel_2"
            )
        )

        swipeEvents.forEach { ev ->
            sm.processSnapshot(ev)?.let(signals::add)
        }

        // 1 entry + 1 swipe = 2 total
        assertEquals(2, signals.size)
        assertEquals(1, sm.state.lastConfirmedPagerIndex)
        assertEquals(0, sm.state.pendingPagerAdvances)
    }

    @Test
    fun fiveSwipesProduceExactlyFiveAdditionalCounts() {
        val sm = InstagramReelStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        sm.processSnapshot(
            snapshot(
                ts = 1_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 0,
                dominantReelToken = "hash_reel_0"
            )
        )?.let(signals::add)

        for (i in 1..5) {
            val baseTs = 1_000L + i * 2_000L
            sm.processSnapshot(
                snapshot(
                    ts = baseTs,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    dominantReelToken = null
                )
            )?.let(signals::add)
            sm.processSnapshot(
                snapshot(
                    ts = baseTs + 150L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = i,
                    scrollDeltaY = 850,
                    dominantReelToken = "hash_reel_$i"
                )
            )?.let(signals::add)
            sm.processSnapshot(
                snapshot(
                    ts = baseTs + 220L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = i,
                    scrollDeltaY = 12,
                    dominantReelToken = "hash_reel_$i"
                )
            )?.let(signals::add)
        }

        assertEquals(6, signals.size) // 1 entry + 5 swipes
    }

    @Test
    fun sameReelRepeatedContentChangesAndHalfSwipeNeverIncreaseCount() {
        val sm = InstagramReelStateMachine()
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 3,
                    dominantReelToken = "hash_reel_a"
                )
            )
        )

        // Repeated scrubber ticks and like/comment/caption content changes on same Reel
        val sources = listOf(
            InstagramReelStateMachine.SCRUBBER_VIEW_ID,
            "com.instagram.android:id/like_count",
            "com.instagram.android:id/comment_count",
            "com.instagram.android:id/clips_author_username",
            null
        )
        sources.forEachIndexed { idx, src ->
            assertNull(
                sm.processSnapshot(
                    snapshot(
                        ts = 2_000L + idx * 500L,
                        eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                        sourceViewId = src,
                        dominantReelToken = "hash_reel_a"
                    )
                )
            )
        }

        // Half-swipe peek (split screen <65%) then bounce back to same Reel at same index
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 5_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 3,
                    scrollDeltaY = 200,
                    dominantReelToken = null
                )
            )
        )
        assertTrue(sm.state.isTransitionPending)
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 5_300L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 3,
                    scrollDeltaY = -200,
                    dominantReelToken = "hash_reel_a"
                )
            )
        )
    }

    @Test
    fun commentsAndLikesSheetScrollingPreservesReelAndDoesNotRecount() {
        val sm = InstagramReelStateMachine()
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 4,
                    dominantReelToken = "hash_reel_x"
                )
            )
        )

        // Open Comments and scroll sticky_header_list
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 2_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                    isBottomSheetOpen = true,
                    dominantReelToken = null
                )
            )
        )
        assertTrue(sm.state.isBottomSheetOpen)
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 2_300L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "com.instagram.android:id/sticky_header_list",
                    isBottomSheetOpen = true,
                    dominantReelToken = null
                )
            )
        )

        // Close Comments back to same Reel -> 0 counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 3_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    isBottomSheetOpen = false,
                    dominantReelToken = "hash_reel_x"
                )
            )
        )
        assertFalse(sm.state.isBottomSheetOpen)

        // Open Likes sheet and scroll android:id/list -> 0 counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 4_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "android:id/list",
                    isBottomSheetOpen = true,
                    dominantReelToken = null
                )
            )
        )

        // Close Likes back to same Reel -> 0 counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 5_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    isBottomSheetOpen = false,
                    dominantReelToken = "hash_reel_x"
                )
            )
        )
    }

    @Test
    fun homeStoriesProfileAndExploreNeverCountAndReenteringReelsCountsOnce() {
        val sm = InstagramReelStateMachine()

        // Home feed & Stories horizontal scroll before entering Reels
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "android:id/list",
                    isReelsViewerActive = false,
                    dominantReelToken = null
                )
            )
        )
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_500L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "com.instagram.android:id/reels_tray_container",
                    isReelsViewerActive = false,
                    dominantReelToken = null
                )
            )
        )

        // Enter Reels -> +1
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 2_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    dominantReelToken = "hash_reel_1"
                )
            )
        )

        // Return to Home & scroll Stories -> resets session, 0 counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 3_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    isReelsViewerActive = false,
                    dominantReelToken = null
                )
            )
        )
        assertFalse(sm.state.isInReelsViewer)
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 3_500L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "android:id/list",
                    isReelsViewerActive = false,
                    dominantReelToken = null
                )
            )
        )

        // Reopen Reels -> counts newly entered Reel once (+1)
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 4_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    dominantReelToken = "hash_reel_1"
                )
            )
        )

        // Visit Profile & Explore -> resets session, 0 counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 5_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = "com.instagram.android:id/recycler_view",
                    isReelsViewerActive = false,
                    dominantReelToken = null
                )
            )
        )
        assertFalse(sm.state.isInReelsViewer)

        // Re-enter Reels from Explore/tab -> counts once (+1)
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 6_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    dominantReelToken = "hash_reel_99"
                )
            )
        )
    }

    @Test
    fun consecutiveReelsBySameAuthorCountViaPagerIndexAdvance() {
        val sm = InstagramReelStateMachine()

        // Entry Reel 1 by author_same at index 2
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 2,
                    dominantReelToken = "hash_same_author"
                )
            )
        )

        // Swipe to Reel 2 (also by author_same, pager index 2 -> 3) -> +1
        val next = sm.processSnapshot(
            snapshot(
                ts = 3_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 3,
                scrollDeltaY = 900,
                dominantReelToken = "hash_same_author"
            )
        )
        assertNotNull(next)
        assertEquals(InstagramReelStateMachine.METHOD_PAGER_INDEX_ADVANCE, next?.detectionMethod)
        assertEquals(3, sm.state.lastConfirmedPagerIndex)

        // Trailing settle event at index 3 -> 0 extra counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 3_080L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 3,
                    scrollDeltaY = 10,
                    dominantReelToken = "hash_same_author"
                )
            )
        )
    }

    @Test
    fun missingPagerIndexStillCountsDistinctReelsOnceEach() {
        val sm = InstagramReelStateMachine()

        val r1 = sm.processSnapshot(
            snapshot(
                ts = 1_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                pagerFromIndex = -1,
                dominantReelToken = "hash_a"
            )
        )
        assertNotNull(r1)

        // Repeated content changes for A -> 0
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_500L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    pagerFromIndex = -1,
                    dominantReelToken = "hash_a"
                )
            )
        )

        // Transition to B with no pager index -> +1
        val r2 = sm.processSnapshot(
            snapshot(
                ts = 2_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = -1,
                scrollDeltaY = 800,
                dominantReelToken = "hash_b"
            )
        )
        assertNotNull(r2)

        // Trailing scroll at B with no pager index -> 0
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 2_100L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = -1,
                    scrollDeltaY = 15,
                    dominantReelToken = "hash_b"
                )
            )
        )
    }

    @Test
    fun rapidConsecutiveSwipesDoNotDoubleCountWhenDelayedPagerIndicesArrive() {
        val sm = InstagramReelStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        // Entry Reel A, baseline index 0 settles
        sm.processSnapshot(
            snapshot(
                ts = 1_000L,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                pagerFromIndex = 0,
                dominantReelToken = "hash_a"
            )
        )?.let(signals::add)

        // Rapid swipe 1: A -> B before ViewPager index catches up
        sm.processSnapshot(
            snapshot(
                ts = 1_400L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                dominantReelToken = "hash_b"
            )
        )?.let(signals::add)

        // Rapid swipe 2: B -> C before ViewPager index catches up
        sm.processSnapshot(
            snapshot(
                ts = 1_750L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                dominantReelToken = "hash_c"
            )
        )?.let(signals::add)

        // Delayed ViewPager catch-up indices 1 and 2 arrive while C is on screen -> 0 extra counts
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 2_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 1,
                    scrollDeltaY = 900,
                    dominantReelToken = "hash_c"
                )
            )
        )
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 2_150L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 2,
                    scrollDeltaY = 850,
                    dominantReelToken = "hash_c"
                )
            )
        )

        assertEquals(3, signals.size) // A + B + C = 3 exact counts
        assertEquals(2, sm.state.lastConfirmedPagerIndex)
        assertEquals(0, sm.state.pendingPagerAdvances)
    }

    @Test
    fun immediateSwipeAfterEntryBeforeBaselinePagerIndexDoesNotDoubleCount() {
        val sm = InstagramReelStateMachine()
        val signals = mutableListOf<DetectedReelSignal>()

        // Entry via content change (no pager index yet, lastConfirmedPagerIndex = -1)
        sm.processSnapshot(
            snapshot(
                ts = 1_000L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                dominantReelToken = "hash_entry"
            )
        )?.let(signals::add)

        // User immediately swipes before any TYPE_VIEW_SCROLLED arrived for Reel 1
        sm.processSnapshot(
            snapshot(
                ts = 1_400L,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                dominantReelToken = "hash_next"
            )
        )?.let(signals::add)

        // Delayed ViewPager emits from=0 (baseline) then from=1 (settled new page)
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_550L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 0,
                    scrollDeltaY = 400,
                    dominantReelToken = "hash_next"
                )
            )
        )
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_900L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 1,
                    scrollDeltaY = 800,
                    dominantReelToken = "hash_next"
                )
            )
        )

        assertEquals(2, signals.size) // 1 entry + 1 swipe, never 3
        assertEquals(1, sm.state.lastConfirmedPagerIndex)
        assertEquals(0, sm.state.pendingPagerAdvances)
    }

    @Test
    fun quickSettingsAndNotificationShadePauseWithoutRecountingCurrentReel() {
        val sm = InstagramReelStateMachine()

        // Enter Reel 1 -> +1
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 1_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    dominantReelToken = "hash_reel_1"
                )
            )
        )
        assertTrue(sm.isActivelyViewing)

        // Open Quick Settings / Notification Shade -> pauses viewing, preserves Reel 1 state
        sm.setSystemOverlayPaused(true)
        assertFalse(sm.isActivelyViewing)
        assertTrue(sm.state.isInReelsViewer)

        // Events arriving while shade is open must be ignored
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 2_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    isReelsViewerActive = false,
                    dominantReelToken = null
                )
            )
        )

        // Close shade back to Reel 1 without scrolling -> 0 new count
        sm.setSystemOverlayPaused(false)
        assertTrue(sm.isActivelyViewing)
        assertNull(
            sm.processSnapshot(
                snapshot(
                    ts = 3_000L,
                    eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                    dominantReelToken = "hash_reel_1"
                )
            )
        )

        // Genuine scroll to Reel 2 -> exactly +1
        assertNotNull(
            sm.processSnapshot(
                snapshot(
                    ts = 4_000L,
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED,
                    sourceViewId = InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID,
                    pagerFromIndex = 1,
                    dominantReelToken = "hash_reel_2"
                )
            )
        )
    }

    private fun snapshot(
        ts: Long,
        eventType: Int,
        sourceViewId: String? = null,
        pagerFromIndex: Int = -1,
        scrollDeltaY: Int = 0,
        isReelsViewerActive: Boolean = true,
        isBottomSheetOpen: Boolean = false,
        dominantReelToken: String? = null
    ): InstagramUiSnapshot {
        return InstagramUiSnapshot(
            timestampMillis = ts,
            eventType = eventType,
            sourceViewId = sourceViewId,
            pagerFromIndex = pagerFromIndex,
            scrollDeltaY = scrollDeltaY,
            isReelsViewerActive = isReelsViewerActive,
            isBottomSheetOpen = isBottomSheetOpen,
            dominantReelToken = dominantReelToken
        )
    }
}
