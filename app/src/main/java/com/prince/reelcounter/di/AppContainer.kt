package com.prince.reelcounter.di

import android.content.Context
import com.prince.reelcounter.data.local.AndroidSystemTimeChangeSource
import com.prince.reelcounter.data.local.OnboardingPreferences
import com.prince.reelcounter.data.local.ReelCounterDatabase
import com.prince.reelcounter.data.local.SharedPreferencesOnboardingPreferences
import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.data.repository.RoomReelEventRepository
import com.prince.reelcounter.overlay.DefaultOverlayController
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.tracking.DefaultAccessibilityStatusController
import com.prince.reelcounter.tracking.PlatformReelDetector
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.tracking.instagram.InstagramReelDetector
import com.prince.reelcounter.tracking.youtube.YouTubeShortsDetector

/**
 * Application-scoped dependency container for manual dependency injection.
 *
 * Platform reel detectors are registered independently by package name.
 */
interface AppContainer {
    val applicationContext: Context
    val reelEventRepository: ReelEventRepository
    val overlayController: OverlayController
    val accessibilityStatusController: AccessibilityStatusController
    val onboardingPreferences: OnboardingPreferences
    val platformDetectors: Map<String, PlatformReelDetector>
}

/**
 * Default [AppContainer] implementation backed by the local Room database.
 */
class DefaultAppContainer(
    context: Context
) : AppContainer {
    override val applicationContext: Context = context.applicationContext

    private val database: ReelCounterDatabase by lazy {
        ReelCounterDatabase.getInstance(applicationContext)
    }

    private val systemTimeChangeSource: SystemTimeChangeSource by lazy {
        AndroidSystemTimeChangeSource(applicationContext)
    }

    override val reelEventRepository: ReelEventRepository by lazy {
        RoomReelEventRepository(
            reelEventDao = database.reelEventDao(),
            systemTimeChangeSource = systemTimeChangeSource
        )
    }

    override val overlayController: OverlayController by lazy {
        DefaultOverlayController(applicationContext)
    }

    override val accessibilityStatusController: AccessibilityStatusController by lazy {
        DefaultAccessibilityStatusController(applicationContext)
    }

    override val onboardingPreferences: OnboardingPreferences by lazy {
        SharedPreferencesOnboardingPreferences(applicationContext)
    }

    override val platformDetectors: Map<String, PlatformReelDetector> by lazy {
        mapOf(
            SupportedApps.INSTAGRAM_PACKAGE to InstagramReelDetector(),
            SupportedApps.YOUTUBE_PACKAGE to YouTubeShortsDetector()
        )
    }
}
