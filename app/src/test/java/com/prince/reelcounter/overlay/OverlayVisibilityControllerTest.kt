package com.prince.reelcounter.overlay

import com.prince.reelcounter.tracking.SupportedApps
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayVisibilityControllerTest {

    @Test
    fun allowsOnlyInstagramYouTubeAndFacebook() {
        val controller = DefaultOverlayVisibilityController()

        assertTrue(controller.isAllowedOverlayPackage(SupportedApps.INSTAGRAM_PACKAGE))
        assertTrue(controller.isAllowedOverlayPackage(SupportedApps.YOUTUBE_PACKAGE))
        assertTrue(controller.isAllowedOverlayPackage(SupportedApps.FACEBOOK_PACKAGE))

        assertFalse(controller.isAllowedOverlayPackage(DefaultOverlayVisibilityController.REEL_COUNTER_PACKAGE))
        assertFalse(controller.isAllowedOverlayPackage("com.whatsapp"))
        assertFalse(controller.isAllowedOverlayPackage("com.android.chrome"))
        assertFalse(controller.isAllowedOverlayPackage("com.google.android.apps.nbu.paisa.user"))
        assertFalse(controller.isAllowedOverlayPackage("com.android.settings"))
        assertFalse(controller.isAllowedOverlayPackage("com.sec.android.app.launcher"))
        assertFalse(controller.isAllowedOverlayPackage("com.android.systemui"))
        assertFalse(controller.isAllowedOverlayPackage(null))
        assertFalse(controller.isAllowedOverlayPackage(""))
    }

    @Test
    fun visibilityTracksAllowedAndUnsupportedAppTransitionsCleanly() {
        val controller = DefaultOverlayVisibilityController(initialScreenUnlocked = true)
        assertFalse(controller.shouldShowOverlay.value)

        // Open ReelCounter -> hidden (must never float inside own dashboard)
        controller.setReelCounterInForeground(true)
        assertFalse(controller.shouldShowOverlay.value)

        // Switch to Instagram -> visible
        controller.setReelCounterInForeground(false)
        controller.setAccessibilityAllowedForeground(true)
        assertTrue(controller.shouldShowOverlay.value)

        // Switch to YouTube -> visible
        controller.setAccessibilityAllowedForeground(true)
        assertTrue(controller.shouldShowOverlay.value)

        // Switch to Facebook -> visible
        controller.setAccessibilityAllowedForeground(true)
        assertTrue(controller.shouldShowOverlay.value)

        // Return to ReelCounter -> hidden immediately even if accessibility hasn't cleared yet
        controller.setReelCounterInForeground(true)
        assertFalse(controller.shouldShowOverlay.value)

        // Switch to WhatsApp / Chrome / GPay / Settings / Launcher -> hidden immediately
        controller.setAccessibilityAllowedForeground(false, clearReelCounterForeground = true)
        assertFalse(controller.shouldShowOverlay.value)

        // Return to Instagram -> visible again
        controller.setAccessibilityAllowedForeground(true)
        assertTrue(controller.shouldShowOverlay.value)
    }

    @Test
    fun reelCounterForegroundHidesOverlayAndClearingResetsCleanly() {
        val controller = DefaultOverlayVisibilityController(initialScreenUnlocked = true)
        controller.setAccessibilityAllowedForeground(true)
        assertTrue(controller.shouldShowOverlay.value)

        // Switching back into ReelCounter must hide the overlay immediately
        controller.setReelCounterInForeground(true)
        assertFalse(controller.shouldShowOverlay.value)

        // Even while ReelCounter reports foreground=false later, unsupported accessibility stays hidden
        controller.setAccessibilityAllowedForeground(allowed = false, clearReelCounterForeground = true)
        assertFalse(controller.shouldShowOverlay.value)
    }

    @Test
    fun screenOffHidesOverlayEvenInAllowedAppAndRestoresOnlyWhenUnlocked() {
        val controller = DefaultOverlayVisibilityController(initialScreenUnlocked = true)
        controller.setAccessibilityAllowedForeground(true)
        assertTrue(controller.shouldShowOverlay.value)

        controller.setScreenUnlocked(false)
        assertFalse(controller.shouldShowOverlay.value)

        // Unlocking to an allowed app restores visibility
        controller.setScreenUnlocked(true)
        assertTrue(controller.shouldShowOverlay.value)

        // Screen off again, then unlock to unsupported launcher -> stays hidden
        controller.setScreenUnlocked(false)
        controller.setAccessibilityAllowedForeground(false, clearReelCounterForeground = true)
        controller.setScreenUnlocked(true)
        assertFalse(controller.shouldShowOverlay.value)
    }

    @Test
    fun serviceDisconnectClearsAccessibilityVisibilityAndKeepsHiddenInReelCounter() {
        val controller = DefaultOverlayVisibilityController(initialScreenUnlocked = true)
        controller.setAccessibilityAllowedForeground(true)
        assertTrue(controller.shouldShowOverlay.value)

        controller.onServiceDisconnected()
        assertFalse(controller.shouldShowOverlay.value)

        controller.setReelCounterInForeground(true)
        assertFalse(controller.shouldShowOverlay.value)
    }
}
