package com.prince.reelcounter.ui.screens.onboarding

/**
 * Navigation route constants for the first-launch Reality Check and permission setup flow.
 */
object OnboardingRoutes {
    const val WELCOME = "onboarding_welcome"
    const val SETUP = "onboarding_setup"
}

/**
 * Ordered steps of the 7-screen Reality Check onboarding journey.
 */
enum class RealityCheckStep {
    WELCOME,
    DAILY_SCROLLING,
    YEARLY_REALITY,
    SLEEP_CALCULATION,
    YEAR_PERSPECTIVE,
    TAKE_CONTROL,
    FINAL_TRANSITION;

    companion object {
        fun fromIndex(index: Int): RealityCheckStep {
            return entries.getOrElse(index.coerceIn(0, entries.lastIndex)) { WELCOME }
        }
    }
}

/**
 * Guided permission setup steps shown after completing the Reality Check.
 */
enum class PermissionSetupStep {
    FLOATING_DISPLAY,
    RESTRICTED_SETTINGS,
    ACCESSIBILITY;

    companion object {
        fun fromIndex(index: Int): PermissionSetupStep {
            return entries.getOrElse(index.coerceIn(0, entries.lastIndex)) { FLOATING_DISPLAY }
        }
    }
}

/**
 * Immutable UI state for the Reality Check onboarding journey and permission readiness.
 */
data class OnboardingUiState(
    val currentStep: RealityCheckStep = RealityCheckStep.WELCOME,
    val scrollingHoursInput: String = "00",
    val scrollingMinutesInput: String = "00",
    val scrollingError: String? = null,
    val hasCalculatedDailyReels: Boolean = false,
    val scrollingStats: RealityCheckCalculator.ScrollingStats? = null,
    val sleepHoursInput: String = "",
    val sleepError: String? = null,
    val hasConfirmedSleep: Boolean = false,
    val sleepStats: RealityCheckCalculator.SleepStats? = null,
    val yearPerspectiveStats: RealityCheckCalculator.YearPerspectiveStats? = null,
    val selectedReductionHours: Int = 1,
    val habitSavingsStats: RealityCheckCalculator.HabitSavingsStats? = null,
    val hasCompletedRealityCheck: Boolean = false,
    val currentPermissionStep: PermissionSetupStep = PermissionSetupStep.FLOATING_DISPLAY,
    val hasAttemptedFloatingPermission: Boolean = false,
    val hasVisitedRestrictedSettings: Boolean = false,
    val hasAttemptedAccessibilityPermission: Boolean = false,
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
