package com.prince.reelcounter.tracking.youtube

import android.view.accessibility.AccessibilityEvent
import com.prince.reelcounter.tracking.DetectedReelSignal
import com.prince.reelcounter.tracking.SupportedApps

/**
 * Framework-free, privacy-safe snapshot of YouTube UI state extracted transiently
 * from an accessibility event and active window hierarchy.
 *
 * Inspects only structural metadata (`resource-id`, class name, bounds, event type,
 * and scroll metrics). Never reads, logs, or hashes screen text or content descriptions.
 */
data class YouTubeUiSnapshot(
    val timestampMillis: Long,
    val eventType: Int,
    val sourceViewId: String?,
    val isRecyclerViewClass: Boolean = false,
    val itemCount: Int = -1,
    val fromIndex: Int = -1,
    val toIndex: Int = -1,
    val scrollDeltaY: Int = 0,
    val hasValidRoot: Boolean = true,
    val isShortsViewerActive: Boolean = false,
    val isCameraActive: Boolean = false,
    val isEngagementPanelOpen: Boolean = false,
    val isModalSheetOpen: Boolean = false,
    val recyclerHeightPx: Int = 0
)

/**
 * Explicit viewer-session state tracked by [YouTubeShortsStateMachine].
 */
data class YouTubeSessionState(
    val isInShortsViewer: Boolean = false,
    val isEngagementPanelOpen: Boolean = false,
    val isModalSheetOpen: Boolean = false,
    val isSystemOverlayPaused: Boolean = false,
    val recyclerHeightPx: Int = YouTubeShortsStateMachine.DEFAULT_RECYCLER_HEIGHT_PX,
    val pendingScrollDeltaY: Int = 0,
    val settleIgnoreRemainingPx: Int = 0,
    val lastScrollEventMillis: Long = 0L,
    val lastScrollDeltaY: Int = 0,
    val lastScrollSourceViewId: String? = null,
    val lastCommitTimestampMillis: Long = 0L
)

/**
 * Stateful detector for YouTube Shorts entry and genuine upward swipe transitions.
 *
 * Designed from UI metadata observations where `reel_recycler` reports `ItemCount = -1`,
 * `FromIndex = -1`, and `ToIndex = -1`, while genuine single-Short transitions emit
 * `TYPE_VIEW_SCROLLED` bursts on `reel_recycler` summing to approximately one viewport height.
 */
class YouTubeShortsStateMachine {

    var state: YouTubeSessionState = YouTubeSessionState()
        private set

    val isActivelyViewing: Boolean
        get() = state.isInShortsViewer &&
            !state.isEngagementPanelOpen &&
            !state.isModalSheetOpen &&
            !state.isSystemOverlayPaused

    fun setSystemOverlayPaused(paused: Boolean) {
        if (paused) {
            if (state.isInShortsViewer) {
                state = state.copy(
                    isSystemOverlayPaused = true,
                    pendingScrollDeltaY = 0,
                    settleIgnoreRemainingPx = 0,
                    lastScrollEventMillis = 0L,
                    lastScrollDeltaY = 0,
                    lastScrollSourceViewId = null
                )
            }
        } else if (state.isSystemOverlayPaused) {
            state = state.copy(
                isSystemOverlayPaused = false,
                pendingScrollDeltaY = 0,
                settleIgnoreRemainingPx = 0,
                lastScrollEventMillis = 0L,
                lastScrollDeltaY = 0,
                lastScrollSourceViewId = null
            )
        }
    }

    fun processSnapshot(snapshot: YouTubeUiSnapshot): DetectedReelSignal? {
        if (state.isSystemOverlayPaused) {
            return null
        }

        if (!snapshot.hasValidRoot) {
            return null
        }

        if (snapshot.isCameraActive) {
            state = YouTubeSessionState()
            return null
        }

        // Bottom sheets and contextual popup menus open in a separate dialog window whose
        // rootInActiveWindow lacks reel_watch_fragment_root. Suspend without ending session.
        if (snapshot.isModalSheetOpen) {
            if (state.isInShortsViewer) {
                state = state.copy(
                    isModalSheetOpen = true,
                    pendingScrollDeltaY = 0,
                    settleIgnoreRemainingPx = 0,
                    lastScrollEventMillis = 0L,
                    lastScrollDeltaY = 0,
                    lastScrollSourceViewId = null
                )
            } else {
                state = YouTubeSessionState()
            }
            return null
        }

        if (!snapshot.isShortsViewerActive) {
            state = YouTubeSessionState()
            return null
        }

        val effectiveHeight = resolveHeight(snapshot.recyclerHeightPx, state.recyclerHeightPx)

        // Shorts Comments (app_engagement_panel_wrapper) overlays reel_watch_fragment_root
        // while shrinking reel_watch_player. Keep session active and ignore all scrolling.
        if (snapshot.isEngagementPanelOpen) {
            if (state.isInShortsViewer) {
                state = state.copy(
                    isEngagementPanelOpen = true,
                    isModalSheetOpen = false,
                    recyclerHeightPx = effectiveHeight,
                    pendingScrollDeltaY = 0,
                    settleIgnoreRemainingPx = 0,
                    lastScrollEventMillis = 0L,
                    lastScrollDeltaY = 0,
                    lastScrollSourceViewId = null
                )
            }
            return null
        }

        // Resuming directly from a suspended engagement panel or modal sheet preserves the
        // current Short and must never trigger re-entry counting or residual scroll counting.
        if (state.isInShortsViewer && (state.isEngagementPanelOpen || state.isModalSheetOpen)) {
            state = state.copy(
                isEngagementPanelOpen = false,
                isModalSheetOpen = false,
                recyclerHeightPx = effectiveHeight,
                pendingScrollDeltaY = 0,
                settleIgnoreRemainingPx = 0
            )
            return null
        }

        // Case 1: Entering Shorts viewer for a new session
        if (!state.isInShortsViewer) {
            state = YouTubeSessionState(
                isInShortsViewer = true,
                recyclerHeightPx = effectiveHeight
            )
            return DetectedReelSignal(
                appPackageName = SupportedApps.YOUTUBE_PACKAGE,
                detectionMethod = METHOD_SHORTS_ENTRY,
                confidence = CONFIDENCE_ENTRY,
                timestampMillis = snapshot.timestampMillis
            )
        }

        // Case 2: Inside active Shorts viewer — filter strictly for reel_recycler scroll deltas
        if (!isValidShortsScrollEvent(snapshot)) {
            if (effectiveHeight != state.recyclerHeightPx) {
                state = state.copy(recyclerHeightPx = effectiveHeight)
            }
            return null
        }

        val dy = snapshot.scrollDeltaY
        if (dy == 0) {
            return null
        }

        // Drop exact same-timestamp duplicate scroll callbacks
        if (snapshot.timestampMillis == state.lastScrollEventMillis &&
            dy == state.lastScrollDeltaY &&
            snapshot.sourceViewId == state.lastScrollSourceViewId
        ) {
            return null
        }

        var settleRemaining = if (
            state.settleIgnoreRemainingPx > 0 &&
            snapshot.timestampMillis - state.lastCommitTimestampMillis <= SETTLE_WINDOW_MS
        ) {
            state.settleIgnoreRemainingPx
        } else {
            0
        }

        var pending = if (
            state.pendingScrollDeltaY > 0 &&
            state.lastScrollEventMillis > 0L &&
            snapshot.timestampMillis - state.lastScrollEventMillis <= PARTIAL_SWIPE_EXPIRY_MS
        ) {
            state.pendingScrollDeltaY
        } else {
            0
        }

        if (dy < 0) {
            // Pull-back / snap-back or backward scroll reduces un-committed forward drag only.
            pending = (pending + dy).coerceAtLeast(0)
            state = state.copy(
                recyclerHeightPx = effectiveHeight,
                pendingScrollDeltaY = pending,
                settleIgnoreRemainingPx = settleRemaining,
                lastScrollEventMillis = snapshot.timestampMillis,
                lastScrollDeltaY = dy,
                lastScrollSourceViewId = snapshot.sourceViewId
            )
            return null
        }

        val absorbed = minOf(dy, settleRemaining)
        settleRemaining -= absorbed
        val effectiveDy = dy - absorbed
        pending += effectiveDy

        val commitThreshold = (effectiveHeight * COMMIT_THRESHOLD_RATIO)
            .toInt()
            .coerceAtLeast(MIN_COMMIT_THRESHOLD_PX)

        if (pending >= commitThreshold) {
            val remainingForSingleSwipe = (effectiveHeight - pending).coerceAtLeast(0)
            state = state.copy(
                recyclerHeightPx = effectiveHeight,
                pendingScrollDeltaY = 0,
                settleIgnoreRemainingPx = remainingForSingleSwipe,
                lastScrollEventMillis = snapshot.timestampMillis,
                lastScrollDeltaY = dy,
                lastScrollSourceViewId = snapshot.sourceViewId,
                lastCommitTimestampMillis = snapshot.timestampMillis
            )
            return DetectedReelSignal(
                appPackageName = SupportedApps.YOUTUBE_PACKAGE,
                detectionMethod = METHOD_SHORTS_SCROLL,
                confidence = CONFIDENCE_SCROLL,
                timestampMillis = snapshot.timestampMillis
            )
        }

        state = state.copy(
            recyclerHeightPx = effectiveHeight,
            pendingScrollDeltaY = pending,
            settleIgnoreRemainingPx = settleRemaining,
            lastScrollEventMillis = snapshot.timestampMillis,
            lastScrollDeltaY = dy,
            lastScrollSourceViewId = snapshot.sourceViewId
        )
        return null
    }

    fun reset() {
        state = YouTubeSessionState()
    }

    private fun resolveHeight(snapshotHeight: Int, currentHeight: Int): Int {
        return when {
            snapshotHeight > 0 -> snapshotHeight
            currentHeight > 0 -> currentHeight
            else -> DEFAULT_RECYCLER_HEIGHT_PX
        }
    }

    private fun isValidShortsScrollEvent(snapshot: YouTubeUiSnapshot): Boolean {
        if (snapshot.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            return false
        }
        if (snapshot.sourceViewId == REEL_RECYCLER_ID) {
            return true
        }
        // Fallback when AccessibilityEvent.source cannot be resolved on-the-fly:
        // reel_recycler exclusively reports item=-1, from=-1, to=-1 on RecyclerView.
        return snapshot.sourceViewId == null &&
            snapshot.isRecyclerViewClass &&
            snapshot.itemCount == -1 &&
            snapshot.fromIndex == -1 &&
            snapshot.toIndex == -1
    }

    companion object {
        const val REEL_RECYCLER_ID = "com.google.android.youtube:id/reel_recycler"
        const val METHOD_SHORTS_ENTRY = "youtube_shorts_entry"
        const val METHOD_SHORTS_SCROLL = "youtube_shorts_scroll"

        const val CONFIDENCE_ENTRY = 0.85f
        const val CONFIDENCE_SCROLL = 0.85f

        const val DEFAULT_RECYCLER_HEIGHT_PX = 1800
        const val MIN_COMMIT_THRESHOLD_PX = 500
        const val COMMIT_THRESHOLD_RATIO = 0.70f
        const val PARTIAL_SWIPE_EXPIRY_MS = 1_000L
        const val SETTLE_WINDOW_MS = 600L
    }
}
