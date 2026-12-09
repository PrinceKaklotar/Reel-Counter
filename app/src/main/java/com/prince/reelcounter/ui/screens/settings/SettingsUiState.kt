package com.prince.reelcounter.ui.screens.settings

import com.prince.reelcounter.tracking.SupportedApps

/**
 * Read-only metadata describing a planned platform detector module.
 */
data class DetectorTargetInfo(
    val displayName: String,
    val packageName: String,
    val statusLabel: String
)

/**
 * UI state for the Settings screen.
 */
data class SettingsUiState(
    val totalStoredEvents: Int = 0,
    val hasOverlayPermission: Boolean = false,
    val isOverlayRunning: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val showClearDataDialog: Boolean = false,
    val isClearingData: Boolean = false,
    val detectorTargets: List<DetectorTargetInfo> = defaultDetectorTargets
) {
    companion object {
        val defaultDetectorTargets = listOf(
            DetectorTargetInfo(
                displayName = "Instagram Reels",
                packageName = SupportedApps.INSTAGRAM_PACKAGE,
                statusLabel = "Active"
            ),
            DetectorTargetInfo(
                displayName = "YouTube Shorts",
                packageName = SupportedApps.YOUTUBE_PACKAGE,
                statusLabel = "Listener ready"
            ),
            DetectorTargetInfo(
                displayName = "Facebook Reels",
                packageName = SupportedApps.FACEBOOK_PACKAGE,
                statusLabel = "Listener ready"
            )
        )
    }
}
