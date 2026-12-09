package com.prince.reelcounter.ui.screens.onboarding

/**
 * Navigation route constants for the first-launch welcome and permission setup flow.
 */
object OnboardingRoutes {
    const val WELCOME = "onboarding_welcome"
    const val SETUP = "onboarding_setup"
}

/**
 * Immutable UI state for first-launch onboarding and permission readiness.
 */
data class OnboardingUiState(
    val hasOverlayPermission: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isAccessibilityConnected: Boolean = false,
    val hasCompletedOnboarding: Boolean = false
) {
    val isAccessibilityReady: Boolean
        get() = isAccessibilityEnabled || isAccessibilityConnected

    val hasAnyPermission: Boolean
        get() = hasOverlayPermission || isAccessibilityReady

    val hasAllPermissions: Boolean
        get() = hasOverlayPermission && isAccessibilityReady
}
