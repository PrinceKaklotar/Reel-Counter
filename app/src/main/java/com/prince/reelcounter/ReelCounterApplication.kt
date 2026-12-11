package com.prince.reelcounter

import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.os.Bundle
import android.os.PowerManager
import com.prince.reelcounter.di.AppContainer
import com.prince.reelcounter.di.DefaultAppContainer
import com.prince.reelcounter.overlay.DefaultOverlayVisibilityController

/**
 * Custom [Application] entry point that initializes and holds the app-wide [AppContainer].
 */
class ReelCounterApplication : Application() {

    lateinit var container: AppContainer
        private set

    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        container.watchTimeTracker.recoverIfNeeded()
        registerForegroundCallbacks()
    }

    private fun registerForegroundCallbacks() {
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

                override fun onActivityStarted(activity: Activity) {
                    startedActivityCount++
                    container.systemTimeChangeSource.notifyTimeChange()
                    val visibilityController = container.overlayVisibilityController
                        as? DefaultOverlayVisibilityController ?: return
                    visibilityController.setScreenUnlocked(isDeviceInteractiveAndUnlocked())
                    visibilityController.setReelCounterInForeground(true)
                }

                override fun onActivityResumed(activity: Activity) {
                    container.systemTimeChangeSource.notifyTimeChange()
                    val visibilityController = container.overlayVisibilityController
                        as? DefaultOverlayVisibilityController ?: return
                    visibilityController.setScreenUnlocked(isDeviceInteractiveAndUnlocked())
                    visibilityController.setReelCounterInForeground(true)
                }

                override fun onActivityPaused(activity: Activity) = Unit

                override fun onActivityStopped(activity: Activity) {
                    startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                    if (startedActivityCount == 0 && !activity.isChangingConfigurations) {
                        val visibilityController = container.overlayVisibilityController
                            as? DefaultOverlayVisibilityController ?: return
                        visibilityController.setReelCounterInForeground(false)
                    }
                }

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

                override fun onActivityDestroyed(activity: Activity) = Unit
            }
        )
    }

    private fun isDeviceInteractiveAndUnlocked(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java)
        if (powerManager != null && !powerManager.isInteractive) return false
        val keyguardManager = getSystemService(KeyguardManager::class.java)
        if (keyguardManager != null && keyguardManager.isKeyguardLocked) return false
        return true
    }
}
