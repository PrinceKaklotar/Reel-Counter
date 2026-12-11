package com.prince.reelcounter.ui.screens.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.prince.reelcounter.data.local.OnboardingPreferences
import com.prince.reelcounter.data.local.RealityCheckProgress
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.ui.navigation.ReelCounterApp
import com.prince.reelcounter.ui.theme.ReelCounterTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun firstLaunchCompletesRealityCheckThenSetupThenDashboard() {
        val prefs = InMemoryOnboardingPreferences(completed = false)
        val overlay = InMemoryOverlayController(granted = true)
        val accessibility = InMemoryAccessibilityController(enabled = true, connected = true)
        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ReelCounterTheme {
                ReelCounterApp(onboardingViewModel = viewModel)
            }
        }
        composeRule.mainClock.advanceTimeBy(100L)

        // 1. Welcome Screen
        composeRule.onNodeWithText("Welcome to ReelCounter").assertIsDisplayed()
        composeRule.onNodeWithText("Discover Your Reality").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        // 2. Daily Scrolling Time
        composeRule.onNodeWithContentDescription("Daily scrolling hours").performTextReplacement("2")
        composeRule.onNodeWithContentDescription("Daily scrolling minutes").performTextReplacement("30")
        composeRule.onNodeWithText("Calculate My Scrolling Time").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(800L)

        composeRule.onNodeWithText("360 Reels every day!").assertIsDisplayed()
        composeRule.onNodeWithText("See Your Yearly Reality").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(800L)

        // 3. Yearly Reality
        composeRule.onNodeWithText("1 month 8 days").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Factor in Sleep").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        // 4. Sleep Calculation
        composeRule.onNodeWithContentDescription("Daily sleep hours").performTextReplacement("7.5")
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.onNodeWithText("See Your Year in Perspective").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(900L)

        // 5. Year in Perspective
        composeRule.onNodeWithText("Your Year in Perspective").assertIsDisplayed()
        composeRule.onNodeWithText("What If You Changed One Habit?").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        // 6. Take Control
        composeRule.onNodeWithText("What if you changed just one habit?").assertIsDisplayed()
        composeRule.onNodeWithText("I'm Ready to Take Control").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        // 7. Final Transition -> Guided 3-Step Permission Setup
        composeRule.onNodeWithText("Take Back Control.").assertIsDisplayed()
        composeRule.onNodeWithText("Activate ReelCounter").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        // Step 1: Allow Floating Display
        composeRule.onNodeWithText("Allow Floating Display").assertIsDisplayed()
        composeRule.onNodeWithText("Enable Floating Display").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Allow Restricted Settings").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        // Step 2: Allow Restricted Settings
        composeRule.onNodeWithText("Allow Restricted Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Open App Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Next: Enable Accessibility").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        // Step 3: Enable ReelCounter Accessibility
        composeRule.onNodeWithText("Enable ReelCounter Accessibility").assertIsDisplayed()
        composeRule.onNodeWithText("Enable Accessibility").assertIsDisplayed()

        // Complete setup -> Home Dashboard
        composeRule.onNodeWithText("Continue to Dashboard").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(400L)

        assertTrue(prefs.isOnboardingCompleted())
        composeRule.onNodeWithText("Today's Reels").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
    }

    @Test
    fun subsequentLaunchOpensDashboardDirectly() {
        val prefs = InMemoryOnboardingPreferences(completed = true)
        val overlay = InMemoryOverlayController(granted = false)
        val accessibility = InMemoryAccessibilityController(enabled = false, connected = false)
        val viewModel = OnboardingViewModel(prefs, overlay, accessibility)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            ReelCounterTheme {
                ReelCounterApp(onboardingViewModel = viewModel)
            }
        }
        composeRule.mainClock.advanceTimeBy(100L)

        composeRule.onNodeWithText("Today's Reels").assertIsDisplayed()
        composeRule.onNodeWithText("Welcome to ReelCounter").assertDoesNotExist()
    }

    private class InMemoryOnboardingPreferences(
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

    private class InMemoryOverlayController(
        private val granted: Boolean
    ) : OverlayController {
        private val running = MutableStateFlow(false)
        override val isOverlayRunning: StateFlow<Boolean> = running.asStateFlow()
        override fun hasOverlayPermission(): Boolean = granted
        override fun startOverlay(): Boolean = granted
        override fun stopOverlay() = Unit
    }

    private class InMemoryAccessibilityController(
        private val enabled: Boolean,
        connected: Boolean
    ) : AccessibilityStatusController {
        private val connectedFlow = MutableStateFlow(connected)
        override val isServiceConnected: StateFlow<Boolean> = connectedFlow.asStateFlow()
        override val activePackageName: StateFlow<String?> = MutableStateFlow(null)
        override fun isAccessibilityServiceEnabled(): Boolean = enabled
    }
}
