package com.prince.reelcounter.tracking.youtube

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.prince.reelcounter.tracking.DetectedReelSignal
import com.prince.reelcounter.tracking.PlatformReelDetector
import com.prince.reelcounter.tracking.SupportedApps

/**
 * [PlatformReelDetector] implementation for YouTube Shorts (`com.google.android.youtube`).
 */
class YouTubeShortsDetector(
    private val stateMachine: YouTubeShortsStateMachine = YouTubeShortsStateMachine()
) : PlatformReelDetector {

    override val supportedPackageName: String = SupportedApps.YOUTUBE_PACKAGE

    override val isActivelyViewing: Boolean
        get() = stateMachine.isActivelyViewing

    override fun onAccessibilityEvent(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        timestampMillis: Long
    ): DetectedReelSignal? {
        val snapshot = YouTubeNodeExtractor.extract(
            event = event,
            rootNode = rootNode,
            timestampMillis = timestampMillis
        )
        return stateMachine.processSnapshot(snapshot)
    }

    override fun setSystemOverlayPaused(paused: Boolean) {
        stateMachine.setSystemOverlayPaused(paused)
    }

    override fun reset() {
        stateMachine.reset()
    }
}
