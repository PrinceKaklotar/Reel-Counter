package com.prince.reelcounter.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import com.prince.reelcounter.data.local.OnboardingPreferences
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.ui.navigation.ReelCounterDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Coordinates first-launch welcome visibility, permission readiness checks,
 * and persistent onboarding completion.
 */
class OnboardingViewModel(
    private val onboardingPreferences: OnboardingPreferences,
    private val overlayController: OverlayController,
    private val accessibilityStatusController: AccessibilityStatusController
) : ViewModel() {

    private val completedAtLaunch: Boolean = onboardingPreferences.isOnboardingCompleted()

    /**
     * Captured once at ViewModel creation so [androidx.navigation.compose.NavHost] keeps a
     * stable start destination while transitioning from onboarding into the dashboard.
     */
    val initialStartRoute: String = if (completedAtLaunch) {
        ReelCounterDestination.HOME.route
    } else {
        OnboardingRoutes.WELCOME
    }

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            hasOverlayPermission = overlayController.hasOverlayPermission(),
            isAccessibilityEnabled = accessibilityStatusController.isAccessibilityServiceEnabled(),
            isAccessibilityConnected = accessibilityStatusController.isServiceConnected.value,
            hasCompletedOnboarding = completedAtLaunch
        )
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun refreshPermissionStatuses() {
        _uiState.update { current ->
            current.copy(
                hasOverlayPermission = overlayController.hasOverlayPermission(),
                isAccessibilityEnabled = accessibilityStatusController.isAccessibilityServiceEnabled(),
                isAccessibilityConnected = accessibilityStatusController.isServiceConnected.value
            )
        }
    }

    fun completeOnboarding() {
        onboardingPreferences.setOnboardingCompleted(true)
        _uiState.update { it.copy(hasCompletedOnboarding = true) }
    }
}
