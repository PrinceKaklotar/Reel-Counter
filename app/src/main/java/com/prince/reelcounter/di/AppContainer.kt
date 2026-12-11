package com.prince.reelcounter.di

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import com.prince.reelcounter.data.local.AndroidSystemTimeChangeSource
import com.prince.reelcounter.data.local.OnboardingPreferences
import com.prince.reelcounter.data.local.ReelCounterDatabase
import com.prince.reelcounter.data.local.SharedPreferencesOnboardingPreferences
import com.prince.reelcounter.data.local.SystemTimeChangeSource
import com.prince.reelcounter.data.local.TimeRangeCalculator
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.data.repository.RoomReelEventRepository
import com.prince.reelcounter.data.repository.RoomWatchTimeRepository
import com.prince.reelcounter.data.repository.WatchTimeRepository
import com.prince.reelcounter.overlay.DefaultOverlayController
import com.prince.reelcounter.overlay.DefaultOverlayVisibilityController
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.overlay.OverlayVisibilityController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import com.prince.reelcounter.tracking.DefaultAccessibilityStatusController
import com.prince.reelcounter.tracking.PlatformReelDetector
import com.prince.reelcounter.tracking.SupportedApps
import com.prince.reelcounter.tracking.instagram.InstagramReelDetector
import com.prince.reelcounter.tracking.watchtime.WatchTimeSessionTracker
import com.prince.reelcounter.tracking.youtube.YouTubeShortsDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Application-scoped dependency container for manual dependency injection.
 *
 * Platform reel detectors are registered independently by package name.
 */
interface AppContainer {
    val applicationContext: Context
    val reelEventRepository: ReelEventRepository
    val watchTimeRepository: WatchTimeRepository
    val watchTimeTracker: WatchTimeSessionTracker
    val timeRangeCalculator: TimeRangeCalculator
    val systemTimeChangeSource: SystemTimeChangeSource
    val overlayController: OverlayController
    val overlayVisibilityController: OverlayVisibilityController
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

    private val applicationScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    private val database: ReelCounterDatabase by lazy {
        ReelCounterDatabase.getInstance(applicationContext)
    }

    override val timeRangeCalculator: TimeRangeCalculator by lazy {
        TimeRangeCalculator()
    }

    override val systemTimeChangeSource: SystemTimeChangeSource by lazy {
        AndroidSystemTimeChangeSource(applicationContext)
    }

    override val reelEventRepository: ReelEventRepository by lazy {
        RoomReelEventRepository(
            reelEventDao = database.reelEventDao(),
            timeRangeCalculator = timeRangeCalculator,
            systemTimeChangeSource = systemTimeChangeSource
        )
    }

    override val watchTimeRepository: WatchTimeRepository by lazy {
        RoomWatchTimeRepository(
            watchSessionDao = database.watchSessionDao(),
            timeRangeCalculator = timeRangeCalculator,
            systemTimeChangeSource = systemTimeChangeSource
        )
    }

    override val watchTimeTracker: WatchTimeSessionTracker by lazy {
        WatchTimeSessionTracker(
            repository = watchTimeRepository,
            scope = applicationScope,
            systemTimeChanges = systemTimeChangeSource.timeChanges
        )
    }

    override val overlayController: OverlayController by lazy {
        DefaultOverlayController(applicationContext)
    }

    override val overlayVisibilityController: OverlayVisibilityController by lazy {
        val powerManager = applicationContext.getSystemService(PowerManager::class.java)
        val keyguardManager = applicationContext.getSystemService(KeyguardManager::class.java)
        val initiallyUnlocked = (powerManager?.isInteractive != false) &&
            (keyguardManager?.isKeyguardLocked != true)
        DefaultOverlayVisibilityController(
            reelCounterPackageName = applicationContext.packageName,
            initialScreenUnlocked = initiallyUnlocked
        )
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
