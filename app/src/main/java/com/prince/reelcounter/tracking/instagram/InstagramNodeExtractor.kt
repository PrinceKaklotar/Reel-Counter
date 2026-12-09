package com.prince.reelcounter.tracking.instagram

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min

/**
 * Extracts lightweight, privacy-safe [InstagramUiSnapshot] instances from Android
 * [AccessibilityEvent] and [AccessibilityNodeInfo] trees using targeted view-ID lookups.
 *
 * Raw usernames and media descriptions are hashed transiently inside [extract] and
 * never retained or returned.
 */
object InstagramNodeExtractor {

    private const val CLIPS_VIEWER_CONTAINER_ID = "com.instagram.android:id/clips_viewer_container"
    private const val BOTTOM_SHEET_CONTAINER_ID = "com.instagram.android:id/bottom_sheet_container"
    private const val COMMENT_DISMISS_CONTAINER_ID = "com.instagram.android:id/comment_overswipe_dismiss_container"
    private const val CLIPS_MEDIA_COMPONENT_ID = "com.instagram.android:id/clips_media_component"
    private const val CLIPS_VIDEO_CONTAINER_ID = "com.instagram.android:id/clips_video_container"
    private const val CLIPS_AUTHOR_USERNAME_ID = "com.instagram.android:id/clips_author_username"

    private const val MIN_PAGER_WIDTH_RATIO = 0.75f
    private const val MIN_PAGER_HEIGHT_RATIO = 0.40f
    private const val MIN_DOMINANT_MEDIA_HEIGHT_RATIO = 0.65f

    fun extract(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        timestampMillis: Long
    ): InstagramUiSnapshot {
        val sourceId = runCatching {
            val source = event.source
            try {
                source?.viewIdResourceName
            } finally {
                source?.recycleCompat()
            }
        }.getOrNull()

        val pagerFromIndex = if (sourceId == InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID && event.fromIndex >= 0) {
            event.fromIndex
        } else {
            -1
        }
        val scrollDeltaY = if (event.scrollDeltaY != Int.MIN_VALUE) event.scrollDeltaY else 0

        if (rootNode == null) {
            return InstagramUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                pagerFromIndex = pagerFromIndex,
                scrollDeltaY = scrollDeltaY,
                isReelsViewerActive = false,
                isBottomSheetOpen = false
            )
        }

        val rootBounds = Rect().also { rootNode.getBoundsInScreen(it) }
        val pagerBounds = findActiveContainerBounds(rootNode, InstagramReelStateMachine.CLIPS_PAGER_VIEW_ID, rootBounds)
            ?: findActiveContainerBounds(rootNode, CLIPS_VIEWER_CONTAINER_ID, rootBounds)

        if (pagerBounds == null) {
            return InstagramUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                pagerFromIndex = pagerFromIndex,
                scrollDeltaY = scrollDeltaY,
                isReelsViewerActive = false,
                isBottomSheetOpen = false
            )
        }

        val isSheetVisible = hasVisibleNode(rootNode, BOTTOM_SHEET_CONTAINER_ID) ||
            hasVisibleNode(rootNode, COMMENT_DISMISS_CONTAINER_ID)

        if (isSheetVisible) {
            return InstagramUiSnapshot(
                timestampMillis = timestampMillis,
                eventType = event.eventType,
                sourceViewId = sourceId,
                pagerFromIndex = pagerFromIndex,
                scrollDeltaY = scrollDeltaY,
                isReelsViewerActive = true,
                isBottomSheetOpen = true
            )
        }

        val dominantIdentity = extractDominantReelIdentity(rootNode, pagerBounds)
        val hashedToken = dominantIdentity?.let(::sha256Hex)

        return InstagramUiSnapshot(
            timestampMillis = timestampMillis,
            eventType = event.eventType,
            sourceViewId = sourceId,
            pagerFromIndex = pagerFromIndex,
            scrollDeltaY = scrollDeltaY,
            isReelsViewerActive = true,
            isBottomSheetOpen = false,
            dominantReelToken = hashedToken
        )
    }

    private fun findActiveContainerBounds(
        root: AccessibilityNodeInfo,
        viewId: String,
        rootBounds: Rect
    ): Rect? {
        val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
        var activeRect: Rect? = null
        val minWidth = (rootBounds.width() * MIN_PAGER_WIDTH_RATIO).toInt().coerceAtLeast(1)
        val minHeight = (rootBounds.height() * MIN_PAGER_HEIGHT_RATIO).toInt().coerceAtLeast(1)

        for (node in nodes) {
            if (activeRect == null && node.isVisibleToUser) {
                val rect = Rect().also { node.getBoundsInScreen(it) }
                if (rect.width() >= minWidth && rect.height() >= minHeight) {
                    activeRect = rect
                }
            }
            node.recycleCompat()
        }
        return activeRect
    }

    private fun extractDominantReelIdentity(
        root: AccessibilityNodeInfo,
        pagerBounds: Rect
    ): String? {
        val dominantMedia = findDominantMediaNode(root, CLIPS_MEDIA_COMPONENT_ID, pagerBounds)
            ?: findDominantMediaNode(root, CLIPS_VIDEO_CONTAINER_ID, pagerBounds)
            ?: return null

        val mediaHandle = dominantMedia.description?.let(::normalizeMediaHandle)
        if (mediaHandle != null) {
            return "reel:$mediaHandle"
        }

        val authorInsideMedia = findVisibleAuthorWithinBounds(root, dominantMedia.bounds)
        return authorInsideMedia?.let { "reel:${normalizeHandle(it)}" }
    }

    private fun findDominantMediaNode(
        root: AccessibilityNodeInfo,
        viewId: String,
        pagerBounds: Rect
    ): DominantMediaResult? {
        val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
        val requiredHeight = (pagerBounds.height() * MIN_DOMINANT_MEDIA_HEIGHT_RATIO).toInt().coerceAtLeast(1)

        var bestOverlap = 0
        var bestBounds: Rect? = null
        var bestDesc: String? = null

        for (node in nodes) {
            if (node.isVisibleToUser) {
                val bounds = Rect().also { node.getBoundsInScreen(it) }
                val overlapTop = max(bounds.top, pagerBounds.top)
                val overlapBottom = min(bounds.bottom, pagerBounds.bottom)
                val overlapHeight = (overlapBottom - overlapTop).coerceAtLeast(0)
                if (overlapHeight >= requiredHeight && overlapHeight > bestOverlap) {
                    bestOverlap = overlapHeight
                    bestBounds = bounds
                    bestDesc = node.contentDescription?.toString()?.takeIf { it.isNotBlank() }
                }
            }
            node.recycleCompat()
        }

        val resolvedBounds = bestBounds ?: return null
        return DominantMediaResult(bounds = resolvedBounds, description = bestDesc)
    }

    private fun findVisibleAuthorWithinBounds(
        root: AccessibilityNodeInfo,
        mediaBounds: Rect
    ): String? {
        val nodes = runCatching {
            root.findAccessibilityNodeInfosByViewId(CLIPS_AUTHOR_USERNAME_ID)
        }.getOrNull().orEmpty()

        var result: String? = null
        for (node in nodes) {
            if (result == null && node.isVisibleToUser) {
                val rect = Rect().also { node.getBoundsInScreen(it) }
                val centerY = rect.centerY()
                if (centerY in mediaBounds.top..mediaBounds.bottom) {
                    result = node.text?.toString()?.takeIf { it.isNotBlank() }
                        ?: node.contentDescription?.toString()?.takeIf { it.isNotBlank() }
                }
            }
            node.recycleCompat()
        }
        return result
    }

    private fun hasVisibleNode(root: AccessibilityNodeInfo, viewId: String): Boolean {
        val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull().orEmpty()
        var visible = false
        for (node in nodes) {
            if (!visible && node.isVisibleToUser) {
                visible = true
            }
            node.recycleCompat()
        }
        return visible
    }

    private fun normalizeMediaHandle(description: String): String {
        val trimmed = description.trim()
        val lower = trimmed.lowercase()
        val prefix = "reel by "
        if (lower.startsWith(prefix)) {
            val rest = trimmed.substring(prefix.length)
            val sentenceEnd = rest.indexOf(". ")
            val handle = if (sentenceEnd > 0) rest.substring(0, sentenceEnd) else rest
            return normalizeHandle(handle)
        }
        return trimmed
    }

    private fun normalizeHandle(raw: String): String {
        return raw.replace('\u00A0', ' ').trim().lowercase()
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val hex = (byte.toInt() and 0xFF).toString(16)
                if (hex.length == 1) append('0')
                append(hex)
            }
        }
    }

    private data class DominantMediaResult(
        val bounds: Rect,
        val description: String?
    )

    @Suppress("DEPRECATION")
    private fun AccessibilityNodeInfo.recycleCompat() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            runCatching { recycle() }
        }
    }
}
