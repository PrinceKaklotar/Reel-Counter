package com.prince.reelcounter.ui.screens.onboarding

import com.prince.reelcounter.data.local.OnboardingPreferences
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.ui.navigation.ReelCounterDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingViewModelTest {

    @Test
    fun firstLaunchStartsAtWelcomeScreen() {
        val prefs = FakeOnboardingPreferences(completed = false)
        val overlay = FakeOverlayController(granted = false)
        val accessibility = FakeAccessibilityStatusController(enabled = false, connected = false)

        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)

        assertEquals(OnboardingRoutes.WELCOME, viewModel.initialStartRoute)
        assertFalse(viewModel.uiState.value.hasCompletedOnboarding)
        assertFalse(viewModel.uiState.value.hasAnyPermission)
        assertFalse(viewModel.uiState.value.hasAllPermissions)
    }

    @Test
    fun completingOnboardingPersistsCompletionAndSubsequentLaunchOpensDashboardDirectly() {
        val prefs = FakeOnboardingPreferences(completed = false)
        val overlay = FakeOverlayController(granted = true)
        val accessibility = FakeAccessibilityStatusController(enabled = true, connected = true)

        val firstLaunchViewModel = OnboardingViewModel(prefs, overlay, accessibility)
        assertEquals(OnboardingRoutes.WELCOME, firstLaunchViewModel.initialStartRoute)

        firstLaunchViewModel.completeOnboarding()

        assertTrue(prefs.isOnboardingCompleted())
        assertTrue(firstLaunchViewModel.uiState.value.hasCompletedOnboarding)
        // Initial start route stays pinned for the active NavHost composition.
        assertEquals(OnboardingRoutes.WELCOME, firstLaunchViewModel.initialStartRoute)

        val secondLaunchViewModel = OnboardingViewModel(prefs, overlay, accessibility)
        assertEquals(ReelCounterDestination.HOME.route, secondLaunchViewModel.initialStartRoute)
        assertTrue(secondLaunchViewModel.uiState.value.hasCompletedOnboarding)
    }

    @Test
    fun skippingPermissionsStillCompletesOnboardingForSubsequentLaunches() {
        val prefs = FakeOnboardingPreferences(completed = false)
        val overlay = FakeOverlayController(granted = false)
        val accessibility = FakeAccessibilityStatusController(enabled = false, connected = false)

        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)
        viewModel.completeOnboarding()

        assertTrue(prefs.isOnboardingCompleted())
        val relaunchedViewModel = OnboardingViewModel(prefs, overlay, accessibility)
        assertEquals(ReelCounterDestination.HOME.route, relaunchedViewModel.initialStartRoute)
    }

    @Test
    fun refreshPermissionStatusesUpdatesOverlayAndAccessibilityReadiness() {
        val prefs = FakeOnboardingPreferences(completed = false)
        val overlay = FakeOverlayController(granted = false)
        val accessibility = FakeAccessibilityStatusController(enabled = false, connected = false)

        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)
        assertFalse(viewModel.uiState.value.hasOverlayPermission)
        assertFalse(viewModel.uiState.value.isAccessibilityReady)

        // Grant only Accessibility first
        accessibility.enabled = true
        accessibility.connectedFlow.value = true
        viewModel.refreshPermissionStatuses()

        val partialState = viewModel.uiState.value
        assertTrue(partialState.isAccessibilityEnabled)
        assertTrue(partialState.isAccessibilityConnected)
        assertTrue(partialState.isAccessibilityReady)
        assertFalse(partialState.hasOverlayPermission)
        assertTrue(partialState.hasAnyPermission)
        assertFalse(partialState.hasAllPermissions)

        // Grant Overlay as well
        overlay.granted = true
        viewModel.refreshPermissionStatuses()

        val fullState = viewModel.uiState.value
        assertTrue(fullState.hasOverlayPermission)
        assertTrue(fullState.hasAllPermissions)
    }

    private class FakeOnboardingPreferences(
        private var completed: Boolean
    ) : OnboardingPreferences {
        override fun isOnboardingCompleted(): Boolean = completed

        override fun setOnboardingCompleted(completed: Boolean) {
            this.completed = completed
        }
    }

    private class FakeOverlayController(
        var granted: Boolean
    ) : OverlayController {
        private val running = MutableStateFlow(false)
        override val isOverlayRunning: StateFlow<Boolean> = running.asStateFlow()

        override fun hasOverlayPermission(): Boolean = granted

        override fun startOverlay(): Boolean = granted

        override fun stopOverlay() = Unit
    }

    private class FakeAccessibilityStatusController(
        var enabled: Boolean,
        connected: Boolean
    ) : AccessibilityStatusController {
        val connectedFlow = MutableStateFlow(connected)
        override val isServiceConnected: StateFlow<Boolean> = connectedFlow.asStateFlow()
        override val activePackageName: StateFlow<String?> = MutableStateFlow(null)

        override fun isAccessibilityServiceEnabled(): Boolean = enabled
    }
}
