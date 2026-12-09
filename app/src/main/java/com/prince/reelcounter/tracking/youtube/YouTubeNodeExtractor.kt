package com.prince.reelcounter.tracking.youtube

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Extracts lightweight, privacy-safe [YouTubeUiSnapshot] instances from Android
 * [AccessibilityEvent] and [AccessibilityNodeInfo] trees using targeted view-ID lookups.
 *
 * Strictly inspects structural metadata only (`resource-id`, class names, bounds,
 * event types, and scroll metrics). Never reads or hashes screen text or descriptions.
 */
object YouTubeNodeExtractor {

    private const val REEL_WATCH_FRAGMENT_ROOT_ID = "com.google.android.youtube:id/reel_watch_fragment_root"
    private const val REEL_WATCH_PLAYER_ID = "com.google.android.youtube:id/reel_watch_player"

    private const val CREATION_MODES_CONTAINER_ID = "com.google.android.youtube:id/creation_modes_fragment_container"
    private const val REEL_CAMERA_LAYOUT_ID = "com.google.android.youtube:id/reel_camera_layout"

    private const val WATCH_PLAYER_ID = "com.google.android.youtube:id/watch_player"
    private const val WATCH_PANEL_ID = "com.google.android.youtube:id/watch_panel"

    private const val APP_ENGAGEMENT_PANEL_WRAPPER_ID = "com.google.android.youtube:id/app_engagement_panel_wrapper"
    private const val APP_ENGAGEMENT_PANEL_ID = "com.google.android.youtube:id/app_engagement_panel"

    private const val DESIGN_BOTTOM_SHEET_ID = "com.google.android.youtube:id/design_bottom_sheet"
    private const val BOTTOM_SHEET_LIST_ID = "com.google.android.youtube:id/bottom_sheet_list"
    private const val CONTEXTUAL_SHEET_RECYCLER_ID = "com.google.android.youtube:id/contextual_sheet_elements_recycler_view"
    private const val TOUCH_OUTSIDE_ID = "com.google.android.youtube:id/touch_outside"

    private const val MIN_SHORTS_WIDTH_RATIO = 0.75f
    private const val MIN_SHORTS_HEIGHT_RATIO = 0.40f
    private const val MIN_PLAYER_HEIGHT_RATIO = 0.15f

    fun extract(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        timestampMillis: Long
    ): YouTubeUiSnapshot {
        val sourceId = runCatching {
            val source = event.source
            try {
                source?.viewIdResourceName
            } finally {
                source?.recycleCompat()
            }
        }.getOrNull()

        val className = event.className?.toString()
        val isRecyclerViewClass = className?.endsWith("RecyclerView") == true
        val scrollDeltaY = if (event.scrollDeltaY != Int.MIN_VALUE) event.scrollDeltaY else 0

        if (rootNode == null) {
            return YouTubeUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                isRecyclerViewClass = isRecyclerViewClass,
                itemCount = event.itemCount,
                fromIndex = event.fromIndex,
                toIndex = event.toIndex,
                scrollDeltaY = scrollDeltaY,
                hasValidRoot = false
            )
        }

        val rootBounds = Rect().also { rootNode.getBoundsInScreen(it) }

        val isCameraActive = hasVisibleNode(rootNode, CREATION_MODES_CONTAINER_ID) ||
            hasVisibleNode(rootNode, REEL_CAMERA_LAYOUT_ID)
        if (isCameraActive) {
            return YouTubeUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                isRecyclerViewClass = isRecyclerViewClass,
                itemCount = event.itemCount,
                fromIndex = event.fromIndex,
                toIndex = event.toIndex,
                scrollDeltaY = scrollDeltaY,
                hasValidRoot = true,
                isCameraActive = true
            )
        }

        val isModalSheetOpen = hasVisibleNode(rootNode, DESIGN_BOTTOM_SHEET_ID) ||
            hasVisibleNode(rootNode, BOTTOM_SHEET_LIST_ID) ||
            hasVisibleNode(rootNode, CONTEXTUAL_SHEET_RECYCLER_ID) ||
            hasVisibleNode(rootNode, TOUCH_OUTSIDE_ID)
        if (isModalSheetOpen) {
            return YouTubeUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                isRecyclerViewClass = isRecyclerViewClass,
                itemCount = event.itemCount,
                fromIndex = event.fromIndex,
                toIndex = event.toIndex,
                scrollDeltaY = scrollDeltaY,
                hasValidRoot = true,
                isModalSheetOpen = true
            )
        }

        val isNormalWatchActive = hasVisibleSizedNode(
            rootNode,
            WATCH_PLAYER_ID,
            rootBounds,
            MIN_SHORTS_WIDTH_RATIO,
            MIN_PLAYER_HEIGHT_RATIO
        ) && hasVisibleSizedNode(
            rootNode,
            WATCH_PANEL_ID,
            rootBounds,
            MIN_SHORTS_WIDTH_RATIO,
            MIN_SHORTS_HEIGHT_RATIO
        )
        if (isNormalWatchActive) {
            return YouTubeUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                isRecyclerViewClass = isRecyclerViewClass,
                itemCount = event.itemCount,
                fromIndex = event.fromIndex,
                toIndex = event.toIndex,
                scrollDeltaY = scrollDeltaY,
                hasValidRoot = true,
                isShortsViewerActive = false
            )
        }

        val watchRootBounds = findVisibleSizedBounds(
            rootNode,
            REEL_WATCH_FRAGMENT_ROOT_ID,
            rootBounds,
            MIN_SHORTS_WIDTH_RATIO,
            MIN_SHORTS_HEIGHT_RATIO
        )
        val recyclerBounds = findVisibleSizedBounds(
            rootNode,
            YouTubeShortsStateMachine.REEL_RECYCLER_ID,
            rootBounds,
            MIN_SHORTS_WIDTH_RATIO,
            MIN_SHORTS_HEIGHT_RATIO
        )
        val hasReelPlayer = hasVisibleSizedNode(
            rootNode,
            REEL_WATCH_PLAYER_ID,
            rootBounds,
            MIN_SHORTS_WIDTH_RATIO,
            MIN_PLAYER_HEIGHT_RATIO
        )

        val isShortsViewerActive = watchRootBounds != null &&
            (recyclerBounds != null || hasReelPlayer)

        if (!isShortsViewerActive) {
            return YouTubeUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                isRecyclerViewClass = isRecyclerViewClass,
                itemCount = event.itemCount,
                fromIndex = event.fromIndex,
                toIndex = event.toIndex,
                scrollDeltaY = scrollDeltaY,
                hasValidRoot = true,
                isShortsViewerActive = false
            )
        }

        val isEngagementPanelOpen = hasVisibleNode(rootNode, APP_ENGAGEMENT_PANEL_WRAPPER_ID) ||
            hasVisibleNode(rootNode, APP_ENGAGEMENT_PANEL_ID)

        val viewportHeightPx = recyclerBounds?.height()
            ?.takeIf { it > 0 }
            ?: watchRootBounds.height().takeIf { it > 0 }
            ?: 0

        return YouTubeUiSnapshot(
            timestampMillis = timestampMillis,
            eventType = event.eventType,
            sourceViewId = sourceId,
            isRecyclerViewClass = isRecyclerViewClass,
            itemCount = event.itemCount,
            fromIndex = event.fromIndex,
            toIndex = event.toIndex,
            scrollDeltaY = scrollDeltaY,
            hasValidRoot = true,
            isShortsViewerActive = true,
            isEngagementPanelOpen = isEngagementPanelOpen,
            recyclerHeightPx = viewportHeightPx
        )
    }

    private fun hasVisibleNode(root: AccessibilityNodeInfo, viewId: String): Boolean {
        val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
        var visible = false
        for (node in nodes) {
            if (!visible && node.isVisibleToUser) {
                val rect = Rect().also { node.getBoundsInScreen(it) }
                if (!rect.isEmpty) {
                    visible = true
                }
            }
            node.recycleCompat()
        }
        return visible
    }

    private fun hasVisibleSizedNode(
        root: AccessibilityNodeInfo,
        viewId: String,
        rootBounds: Rect,
        minWidthRatio: Float,
        minHeightRatio: Float
    ): Boolean {
        return findVisibleSizedBounds(root, viewId, rootBounds, minWidthRatio, minHeightRatio) != null
    }

    private fun findVisibleSizedBounds(
        root: AccessibilityNodeInfo,
        viewId: String,
        rootBounds: Rect,
        minWidthRatio: Float,
        minHeightRatio: Float
    ): Rect? {
        val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
        val minWidth = (rootBounds.width() * minWidthRatio).toInt().coerceAtLeast(1)
        val minHeight = (rootBounds.height() * minHeightRatio).toInt().coerceAtLeast(1)
        var matchedBounds: Rect? = null

        for (node in nodes) {
            if (matchedBounds == null && node.isVisibleToUser) {
                val rect = Rect().also { node.getBoundsInScreen(it) }
                if (rect.width() >= minWidth && rect.height() >= minHeight) {
                    matchedBounds = rect
                }
            }
            node.recycleCompat()
        }
        return matchedBounds
    }

    @Suppress("DEPRECATION")
    private fun AccessibilityNodeInfo.recycleCompat() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            runCatching { recycle() }
        }
    }
}
