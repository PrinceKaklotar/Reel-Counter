package com.prince.reelcounter.overlay

import com.prince.reelcounter.tracking.SupportedApps
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Controls whether the floating brain overlay should currently be visible based on
 * foreground app eligibility and device screen/lock state.
 */
interface OverlayVisibilityController {
    val shouldShowOverlay: StateFlow<Boolean>

    fun isAllowedOverlayPackage(packageName: String?): Boolean
}

/**
 * Default [OverlayVisibilityController] allowing overlay visibility strictly when the
 * device is unlocked/interactive and the foreground app is Instagram, YouTube, or Facebook.
 *
 * All other apps—including ReelCounter itself, launchers, Recents, notification shade,
 * browsers, messaging apps, settings, and payment apps—keep the overlay hidden.
 */
class DefaultOverlayVisibilityController(
    private val reelCounterPackageName: String = REEL_COUNTER_PACKAGE,
    initialScreenUnlocked: Boolean = true
) : OverlayVisibilityController {

    private val allowedPackages: Set<String> = SupportedApps.supportedPackages

    private val lock = Any()
    private var isReelCounterInForeground: Boolean = false
    private var isAccessibilityAllowedForeground: Boolean = false
    private var isScreenUnlocked: Boolean = initialScreenUnlocked

    private val _shouldShowOverlay = MutableStateFlow(false)
    override val shouldShowOverlay: StateFlow<Boolean> = _shouldShowOverlay.asStateFlow()

    override fun isAllowedOverlayPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank() || packageName == reelCounterPackageName) {
            return false
        }
        return packageName in allowedPackages
    }

    fun setReelCounterInForeground(inForeground: Boolean) {
        synchronized(lock) {
            isReelCounterInForeground = inForeground
            if (inForeground) {
                isAccessibilityAllowedForeground = false
            }
            recomputeLocked()
        }
    }

    fun setAccessibilityAllowedForeground(
        allowed: Boolean,
        clearReelCounterForeground: Boolean = false
    ) {
        synchronized(lock) {
            isAccessibilityAllowedForeground = allowed
            if (clearReelCounterForeground || allowed) {
                isReelCounterInForeground = false
            }
            recomputeLocked()
        }
    }

    fun setScreenUnlocked(unlocked: Boolean) {
        synchronized(lock) {
            isScreenUnlocked = unlocked
            recomputeLocked()
        }
    }

    fun onServiceDisconnected() {
        synchronized(lock) {
            isAccessibilityAllowedForeground = false
            recomputeLocked()
        }
    }

    private fun recomputeLocked() {
        val visible = isScreenUnlocked &&
            !isReelCounterInForeground &&
            isAccessibilityAllowedForeground
        if (_shouldShowOverlay.value != visible) {
            _shouldShowOverlay.value = visible
        }
    }

    companion object {
        const val REEL_COUNTER_PACKAGE = "com.prince.reelcounter"
    }
}
