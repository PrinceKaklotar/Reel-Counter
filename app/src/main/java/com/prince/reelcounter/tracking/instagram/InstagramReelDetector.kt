package com.prince.reelcounter.tracking.instagram

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.prince.reelcounter.tracking.DetectedReelSignal
import com.prince.reelcounter.tracking.PlatformReelDetector
import com.prince.reelcounter.tracking.SupportedApps

/**
 * [PlatformReelDetector] implementation for Instagram (`com.instagram.android`).
 */
class InstagramReelDetector(
    private val stateMachine: InstagramReelStateMachine = InstagramReelStateMachine()
) : PlatformReelDetector {

    override val supportedPackageName: String = SupportedApps.INSTAGRAM_PACKAGE

    override val isActivelyViewing: Boolean
        get() = stateMachine.isActivelyViewing

    override fun onAccessibilityEvent(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        timestampMillis: Long
    ): DetectedReelSignal? {
        val snapshot = InstagramNodeExtractor.extract(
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
