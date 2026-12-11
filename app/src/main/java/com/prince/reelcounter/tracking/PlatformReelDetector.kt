package com.prince.reelcounter.tracking

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Result emitted by a [PlatformReelDetector] when a genuinely new reel view is detected.
 */
data class DetectedReelSignal(
    val appPackageName: String,
    val detectionMethod: String,
    val confidence: Float,
    val timestampMillis: Long
)

/**
 * Modular detector contract implemented independently per host application
 * (e.g. Instagram, YouTube Shorts, Facebook Reels).
 */
interface PlatformReelDetector {
    val supportedPackageName: String

    val isActivelyViewing: Boolean
        get() = false

    fun onAccessibilityEvent(
        event: AccessibilityEvent,
        rootNode: AccessibilityNodeInfo?,
        timestampMillis: Long
    ): DetectedReelSignal?

    fun setSystemOverlayPaused(paused: Boolean) = Unit

    fun reset()
}
