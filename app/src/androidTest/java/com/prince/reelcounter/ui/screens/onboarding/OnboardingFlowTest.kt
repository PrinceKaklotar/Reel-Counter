package com.prince.reelcounter.ui.screens.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.prince.reelcounter.data.local.OnboardingPreferences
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
    fun firstLaunchShowsWelcomeThenSetupThenDashboard() {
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

        // 1. Exact Welcome Screen content
        composeRule.onNodeWithText("Your Time Is Your Life.").assertIsDisplayed()
        composeRule.onNodeWithText("Don't just scroll. Take control.").assertIsDisplayed()
        composeRule.onNodeWithText("TIME > MONEY").assertIsDisplayed()
        composeRule.onNodeWithText("Know where your time goes. Make every day count.").assertIsDisplayed()
        composeRule.onNodeWithText("Your activity stays on your device.").assertIsDisplayed()

        // 2. Tap Get Started -> navigates to Setup flow
        composeRule.onNodeWithText("Get Started").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300L)

        composeRule.onNodeWithText("Set up mindful tracking").assertIsDisplayed()
        composeRule.onNodeWithText("Accessibility Service").assertIsDisplayed()
        composeRule.onNodeWithText("Display Over Other Apps").assertIsDisplayed()

        // 3. Complete setup -> navigates to Home Dashboard & persists completion
        composeRule.onNodeWithText("Continue to Dashboard").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(300L)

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
        composeRule.onNodeWithText("Your Time Is Your Life.").assertDoesNotExist()
    }

    private class InMemoryOnboardingPreferences(
        private var completed: Boolean
    ) : OnboardingPreferences {
        override fun isOnboardingCompleted(): Boolean = completed

        override fun setOnboardingCompleted(completed: Boolean) {
            this.completed = completed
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
