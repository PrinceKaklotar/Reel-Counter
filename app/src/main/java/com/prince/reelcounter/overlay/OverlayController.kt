package com.prince.reelcounter.overlay

import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Abstraction for checking overlay permission and starting/stopping the floating overlay service.
 */
interface OverlayController {
    val isOverlayRunning: StateFlow<Boolean>

    fun hasOverlayPermission(): Boolean

    fun startOverlay(): Boolean

    fun stopOverlay()
}

/**
 * Default [OverlayController] backed by Android's [Settings.canDrawOverlays] and [FloatingOverlayService].
 */
class DefaultOverlayController(
    context: Context
) : OverlayController {

    private val appContext: Context = context.applicationContext

    private val _isOverlayRunning = MutableStateFlow(false)
    override val isOverlayRunning: StateFlow<Boolean> = _isOverlayRunning.asStateFlow()

    override fun hasOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(appContext)
    }

    override fun startOverlay(): Boolean {
        if (!hasOverlayPermission()) {
            return false
        }
        val intent = Intent(appContext, FloatingOverlayService::class.java)
        appContext.startForegroundService(intent)
        return true
    }

    override fun stopOverlay() {
        val intent = Intent(appContext, FloatingOverlayService::class.java)
        appContext.stopService(intent)
    }

    internal fun setRunning(running: Boolean) {
        _isOverlayRunning.value = running
    }
}
