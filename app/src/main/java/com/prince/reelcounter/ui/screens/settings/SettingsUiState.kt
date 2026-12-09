package com.prince.reelcounter.ui.screens.settings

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
    val showClearDataDialog: Boolean = false,
    val isClearingData: Boolean = false,
    val detectorTargets: List<DetectorTargetInfo> = defaultDetectorTargets
) {
    companion object {
        val defaultDetectorTargets = listOf(
            DetectorTargetInfo(
                displayName = "Instagram Reels",
                packageName = "com.instagram.android",
                statusLabel = "Pending setup"
            ),
            DetectorTargetInfo(
                displayName = "YouTube Shorts",
                packageName = "com.google.android.youtube",
                statusLabel = "Pending setup"
            ),
            DetectorTargetInfo(
                displayName = "Facebook Reels",
                packageName = "com.facebook.katana",
                statusLabel = "Pending setup"
            )
        )
    }
}
