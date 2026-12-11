package com.prince.reelcounter.tracking.instagram

import android.view.accessibility.AccessibilityEvent
import com.prince.reelcounter.tracking.DetectedReelSignal
import com.prince.reelcounter.tracking.SupportedApps

/**
 * Framework-free, privacy-safe snapshot of Instagram UI state extracted transiently
 * from an accessibility event and active window hierarchy.
 *
 * Contains no raw usernames, captions, or media descriptions—only an opaque
 * transient [dominantReelToken] hash for in-session identity comparison.
 */
data class InstagramUiSnapshot(
    val timestampMillis: Long,
    val eventType: Int,
    val sourceViewId: String?,
    val pagerFromIndex: Int = -1,
    val scrollDeltaY: Int = 0,
    val isReelsViewerActive: Boolean,
    val isBottomSheetOpen: Boolean,
    val dominantReelToken: String? = null
)

/**
 * Explicit viewer-session state tracked by [InstagramReelStateMachine].
 */
data class InstagramSessionState(
    val isInReelsViewer: Boolean = false,
    val hasCountedCurrentSessionReel: Boolean = false,
    val lastConfirmedReelToken: String? = null,
    val lastConfirmedPagerIndex: Int = -1,
    val isBottomSheetOpen: Boolean = false,
    val isSystemOverlayPaused: Boolean = false,
    val isTransitionPending: Boolean = false,
    val pendingPagerAdvances: Int = 0
)

/**
 * Stateful detector for Instagram Reels entry and genuine reel-to-reel transitions.
 *
 * Ensures:
 * - Non-Reels screens (Home, Stories, Profile, Explore) reset session state and never count.
 * - Entering Reels counts the first confirmed Reel once (+1).
 * - Multi-event scroll bursts, scrubber ticks, and half-swipe peeks produce at most one count.
 * - Opening/scrolling/closing Comments, Likes, or Share sheets preserves the active Reel
 *   identity and produces zero extra counts.
 */
class InstagramReelStateMachine {

    var state: InstagramSessionState = InstagramSessionState()
        private set

    val isActivelyViewing: Boolean
        get() = state.isInReelsViewer && !state.isBottomSheetOpen && !state.isSystemOverlayPaused

    fun setSystemOverlayPaused(paused: Boolean) {
        if (paused) {
            if (state.isInReelsViewer) {
                state = state.copy(
                    isSystemOverlayPaused = true,
                    isTransitionPending = false
                )
            }
        } else if (state.isSystemOverlayPaused) {
            state = state.copy(
                isSystemOverlayPaused = false,
                isTransitionPending = false
            )
        }
    }

    fun processSnapshot(snapshot: InstagramUiSnapshot): DetectedReelSignal? {
        if (state.isSystemOverlayPaused) {
            return null
        }

        if (!snapshot.isReelsViewerActive) {
            state = InstagramSessionState()
            return null
        }

        if (snapshot.isBottomSheetOpen) {
            state = state.copy(
                isBottomSheetOpen = true,
                isTransitionPending = false
            )
            return null
        }

        if (state.isBottomSheetOpen) {
            state = state.copy(isBottomSheetOpen = false)
            if (snapshot.dominantReelToken == null ||
                snapshot.dominantReelToken == state.lastConfirmedReelToken
            ) {
                return null
            }
        }

        val token = snapshot.dominantReelToken
        val isPagerScroll = snapshot.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            snapshot.sourceViewId == CLIPS_PAGER_VIEW_ID

        // Mid-swipe (neither reel dominates >=65% of pager height yet)
        if (token == null) {
            if (state.isInReelsViewer && state.hasCountedCurrentSessionReel) {
                state = state.copy(isTransitionPending = true)
            }
            return null
        }

        // Case 1: Entering Reels viewer for a new session
        if (!state.isInReelsViewer || !state.hasCountedCurrentSessionReel) {
            val initialPagerIndex = if (isPagerScroll && snapshot.pagerFromIndex >= 0) {
                snapshot.pagerFromIndex
            } else {
                -1
            }
            state = InstagramSessionState(
                isInReelsViewer = true,
                hasCountedCurrentSessionReel = true,
                lastConfirmedReelToken = token,
                lastConfirmedPagerIndex = initialPagerIndex,
                isBottomSheetOpen = false,
                isTransitionPending = false,
                pendingPagerAdvances = 0
            )
            return DetectedReelSignal(
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                detectionMethod = METHOD_REELS_ENTRY,
                confidence = CONFIDENCE_ENTRY,
                timestampMillis = snapshot.timestampMillis
            )
        }

        // Case 2: Dominant visible Reel identity transitioned to a genuinely different Reel
        if (token != state.lastConfirmedReelToken) {
            val pagerAdvancedNow = isPagerScroll &&
                snapshot.pagerFromIndex >= 0 &&
                snapshot.pagerFromIndex != state.lastConfirmedPagerIndex
            val updatedPagerIndex = if (pagerAdvancedNow) {
                snapshot.pagerFromIndex
            } else {
                state.lastConfirmedPagerIndex
            }
            val updatedPending = if (pagerAdvancedNow) {
                0
            } else {
                state.pendingPagerAdvances + 1
            }
            state = state.copy(
                lastConfirmedReelToken = token,
                lastConfirmedPagerIndex = updatedPagerIndex,
                isTransitionPending = false,
                pendingPagerAdvances = updatedPending
            )
            return DetectedReelSignal(
                appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                detectionMethod = if (isPagerScroll) METHOD_PAGER_TRANSITION else METHOD_MEDIA_TRANSITION,
                confidence = if (isPagerScroll) CONFIDENCE_PAGER_TRANSITION else CONFIDENCE_MEDIA_TRANSITION,
                timestampMillis = snapshot.timestampMillis
            )
        }

        // Case 3: Same dominant Reel token — handle pager scroll events and index settlement
        if (isPagerScroll && snapshot.pagerFromIndex >= 0) {
            val previousIndex = state.lastConfirmedPagerIndex

            // First pager scroll observed after entering via content-change: record baseline index
            // without discarding any pending pager advance from an already-counted transition.
            if (previousIndex < 0) {
                state = state.copy(
                    lastConfirmedPagerIndex = snapshot.pagerFromIndex,
                    isTransitionPending = false
                )
                return null
            }

            if (snapshot.pagerFromIndex != previousIndex) {
                // Consume delayed ViewPager index update(s) belonging to already-counted transitions
                if (state.pendingPagerAdvances > 0) {
                    val indexStep = kotlin.math.abs(snapshot.pagerFromIndex - previousIndex).coerceAtLeast(1)
                    val remainingPending = (state.pendingPagerAdvances - indexStep).coerceAtLeast(0)
                    state = state.copy(
                        lastConfirmedPagerIndex = snapshot.pagerFromIndex,
                        pendingPagerAdvances = remainingPending,
                        isTransitionPending = false
                    )
                    return null
                }

                // Pager index genuinely changed for consecutive Reels with identical identity token
                // (e.g. back-to-back Reels from the same creator)
                state = state.copy(
                    lastConfirmedPagerIndex = snapshot.pagerFromIndex,
                    isTransitionPending = false
                )
                return DetectedReelSignal(
                    appPackageName = SupportedApps.INSTAGRAM_PACKAGE,
                    detectionMethod = METHOD_PAGER_INDEX_ADVANCE,
                    confidence = CONFIDENCE_PAGER_INDEX_ADVANCE,
                    timestampMillis = snapshot.timestampMillis
                )
            }

            if (snapshot.scrollDeltaY != 0) {
                state = state.copy(isTransitionPending = true)
            }
        }

        return null
    }

    fun reset() {
        state = InstagramSessionState()
    }

    companion object {
        const val CLIPS_PAGER_VIEW_ID = "com.instagram.android:id/clips_viewer_view_pager"
        const val SCRUBBER_VIEW_ID = "com.instagram.android:id/scrubber"

        const val METHOD_REELS_ENTRY = "IG_REELS_ENTRY"
        const val METHOD_PAGER_TRANSITION = "IG_REELS_PAGER_TRANSITION"
        const val METHOD_MEDIA_TRANSITION = "IG_REELS_MEDIA_CHANGE"
        const val METHOD_PAGER_INDEX_ADVANCE = "IG_REELS_PAGER_INDEX"

        const val CONFIDENCE_ENTRY = 0.90f
        const val CONFIDENCE_PAGER_TRANSITION = 0.95f
        const val CONFIDENCE_MEDIA_TRANSITION = 0.90f
        const val CONFIDENCE_PAGER_INDEX_ADVANCE = 0.85f
    }
}
