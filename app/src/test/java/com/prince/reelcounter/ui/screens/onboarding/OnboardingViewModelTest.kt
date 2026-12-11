package com.prince.reelcounter.ui.screens.onboarding

import com.prince.reelcounter.data.local.OnboardingPreferences
import com.prince.reelcounter.data.local.RealityCheckProgress
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.ui.navigation.ReelCounterDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingViewModelTest {

    @Test
    fun firstLaunchStartsAtWelcomeStepWithZeroedScrollingFields() {
        val prefs = FakeOnboardingPreferences(completed = false)
        val overlay = FakeOverlayController(granted = false)
        val accessibility = FakeAccessibilityStatusController(enabled = false, connected = false)

        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)

        assertEquals(OnboardingRoutes.WELCOME, viewModel.initialStartRoute)
        assertEquals(RealityCheckStep.WELCOME, viewModel.uiState.value.currentStep)
        assertEquals("00", viewModel.uiState.value.scrollingHoursInput)
        assertEquals("00", viewModel.uiState.value.scrollingMinutesInput)
        assertFalse(viewModel.uiState.value.hasCompletedOnboarding)
        assertFalse(viewModel.uiState.value.hasAnyPermission)
        assertFalse(viewModel.uiState.value.hasAllPermissions)
    }

    @Test
    fun mandatoryScrollingAndSleepAnswersAdvanceThroughRealityCheckAndPersistProgress() {
        val prefs = FakeOnboardingPreferences(completed = false)
        val overlay = FakeOverlayController(granted = false)
        val accessibility = FakeAccessibilityStatusController(enabled = false, connected = false)

        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)

        // Screen 1 -> Screen 2
        viewModel.startRealityCheck()
        assertEquals(RealityCheckStep.DAILY_SCROLLING, viewModel.uiState.value.currentStep)

        // Screen 2: Zero input fails validation
        assertFalse(viewModel.calculateDailyScrolling())
        assertNotNull(viewModel.uiState.value.scrollingError)

        // Screen 2: Valid 2h 30m input
        viewModel.updateScrollingHours("2")
        viewModel.updateScrollingMinutes("30")
        assertTrue(viewModel.calculateDailyScrolling())
        assertEquals(360, viewModel.uiState.value.scrollingStats?.estimatedReelsPerDay)

        // Screen 2 -> Screen 3
        viewModel.continueFromDailyScrolling()
        assertEquals(RealityCheckStep.YEARLY_REALITY, viewModel.uiState.value.currentStep)

        // Screen 3 -> Screen 4
        viewModel.continueFromYearlyReality()
        assertEquals(RealityCheckStep.SLEEP_CALCULATION, viewModel.uiState.value.currentStep)

        // Screen 4: Empty/invalid sleep fails validation
        assertFalse(viewModel.continueFromSleepCalculation())
        assertNotNull(viewModel.uiState.value.sleepError)

        // Screen 4: Valid 7.5h sleep -> Screen 5
        viewModel.updateSleepHours("7.5")
        assertTrue(viewModel.continueFromSleepCalculation())
        assertEquals(RealityCheckStep.YEAR_PERSPECTIVE, viewModel.uiState.value.currentStep)
        assertEquals(5_110.0, viewModel.uiState.value.yearPerspectiveStats?.remainingAwakeAfterScrollingHours ?: 0.0, 1e-4)

        // Relaunch mid-onboarding restores step 5 and saved inputs
        val restoredViewModel = OnboardingViewModel(prefs, overlay, accessibility)
        assertEquals(OnboardingRoutes.WELCOME, restoredViewModel.initialStartRoute)
        assertEquals(RealityCheckStep.YEAR_PERSPECTIVE, restoredViewModel.uiState.value.currentStep)
        assertEquals("02", restoredViewModel.uiState.value.scrollingHoursInput)
        assertEquals("30", restoredViewModel.uiState.value.scrollingMinutesInput)
        assertEquals("7.5", restoredViewModel.uiState.value.sleepHoursInput)

        // Screen 5 -> Screen 6 -> toggle 2h reduction -> Screen 7 -> complete Reality Check
        restoredViewModel.continueFromYearPerspective()
        assertEquals(RealityCheckStep.TAKE_CONTROL, restoredViewModel.uiState.value.currentStep)
        restoredViewModel.selectReductionHours(2)
        assertEquals("1 month", restoredViewModel.uiState.value.habitSavingsStats?.savedCalendarLabel)

        restoredViewModel.continueFromTakeControl()
        assertEquals(RealityCheckStep.FINAL_TRANSITION, restoredViewModel.uiState.value.currentStep)
        restoredViewModel.completeRealityCheck()
        assertTrue(restoredViewModel.uiState.value.hasCompletedRealityCheck)

        // Relaunch after Reality Check completion opens Setup directly (until Setup completes)
        val setupResumeViewModel = OnboardingViewModel(prefs, overlay, accessibility)
        assertEquals(OnboardingRoutes.SETUP, setupResumeViewModel.initialStartRoute)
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
    fun skippingPermissionsInSetupStillCompletesOnboardingForSubsequentLaunches() {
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

    @Test
    fun permissionStepProgressPersistsAcrossRestartsAndKeepsStepWhenNotEnabled() {
        val prefs = FakeOnboardingPreferences(completed = false)
        val overlay = FakeOverlayController(granted = false)
        val accessibility = FakeAccessibilityStatusController(enabled = false, connected = false)

        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)
        viewModel.startRealityCheck()
        viewModel.updateScrollingHours("1")
        viewModel.updateScrollingMinutes("0")
        assertTrue(viewModel.calculateDailyScrolling())
        viewModel.continueFromDailyScrolling()
        viewModel.continueFromYearlyReality()
        viewModel.updateSleepHours("8")
        assertTrue(viewModel.continueFromSleepCalculation())
        viewModel.continueFromYearPerspective()
        viewModel.continueFromTakeControl()
        viewModel.completeRealityCheck()

        assertEquals(PermissionSetupStep.FLOATING_DISPLAY, viewModel.uiState.value.currentPermissionStep)

        viewModel.markFloatingPermissionAttempted()
        viewModel.refreshPermissionStatuses()
        // Not enabled yet -> stays on FLOATING_DISPLAY without losing progress
        assertEquals(PermissionSetupStep.FLOATING_DISPLAY, viewModel.uiState.value.currentPermissionStep)
        assertTrue(viewModel.uiState.value.hasAttemptedFloatingPermission)

        viewModel.nextPermissionStep()
        assertEquals(PermissionSetupStep.RESTRICTED_SETTINGS, viewModel.uiState.value.currentPermissionStep)
        viewModel.nextPermissionStep()
        assertEquals(PermissionSetupStep.ACCESSIBILITY, viewModel.uiState.value.currentPermissionStep)

        // Relaunch restores straight to OnboardingRoutes.SETUP at ACCESSIBILITY step
        val restored = OnboardingViewModel(prefs, overlay, accessibility)
        assertEquals(OnboardingRoutes.SETUP, restored.initialStartRoute)
        assertEquals(PermissionSetupStep.ACCESSIBILITY, restored.uiState.value.currentPermissionStep)
    }

    private class FakeOnboardingPreferences(
        private var completed: Boolean,
        private var progress: RealityCheckProgress = RealityCheckProgress()
    ) : OnboardingPreferences {
        override fun isOnboardingCompleted(): Boolean = completed

        override fun setOnboardingCompleted(completed: Boolean) {
            this.completed = completed
        }

        override fun getRealityCheckProgress(): RealityCheckProgress = progress

        override fun saveRealityCheckProgress(progress: RealityCheckProgress) {
            this.progress = progress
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
