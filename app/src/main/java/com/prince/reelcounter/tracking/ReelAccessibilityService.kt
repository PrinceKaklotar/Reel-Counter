package com.prince.reelcounter.tracking

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import com.prince.reelcounter.ReelCounterApplication
import com.prince.reelcounter.model.ReelEvent
import com.prince.reelcounter.overlay.DefaultOverlayVisibilityController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Thin [AccessibilityService] routing supported app UI events to modular [PlatformReelDetector]
 * instances, updating watch-time tracking sessions, and persisting detected reel signals
 * asynchronously via [com.prince.reelcounter.data.repository.ReelEventRepository].
 */
class ReelAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pendingWindowSettleRunnable: Runnable? = null
    private var currentActivePackage: String? = null
    private var isPausedBySystemUi: Boolean = false
    private var isScreenReceiverRegistered: Boolean = false
    private var lastKnownScreenUnlocked: Boolean = true

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_SHUTDOWN -> {
                    lastKnownScreenUnlocked = false
                    visibilityController()?.setScreenUnlocked(false)
                    appContainer()?.watchTimeTracker?.onScreenOff()
                }
                Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                    handlePotentialScreenUnlock()
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        statusController()?.setConnected(true)
        registerScreenReceiverIfNeeded()
        val interactiveAndUnlocked = isDeviceInteractiveAndUnlocked()
        lastKnownScreenUnlocked = interactiveAndUnlocked
        visibilityController()?.setScreenUnlocked(interactiveAndUnlocked)
        syncOverlayForegroundFromActiveWindow()
        appContainer()?.watchTimeTracker?.onServiceConnected(
            screenInteractiveAndUnlocked = interactiveAndUnlocked
        )
        Log.i(TAG, "Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val accessibilityEvent = event ?: return
        val eventType = accessibilityEvent.eventType
        if (!isRelevantEventType(eventType)) {
            return
        }

        val visController = visibilityController()
        val interactiveAndUnlocked = isDeviceInteractiveAndUnlocked()
        if (!interactiveAndUnlocked) {
            lastKnownScreenUnlocked = false
            visController?.setScreenUnlocked(false)
            pauseTrackingForSystemUi(visController)
            return
        }
        if (!lastKnownScreenUnlocked) {
            lastKnownScreenUnlocked = true
            visController?.setScreenUnlocked(true)
            appContainer()?.watchTimeTracker?.onScreenInteractive()
        }

        if (eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            syncOverlayForegroundFromActiveWindow()
            return
        }

        val packageName = accessibilityEvent.packageName?.toString()

        // Non-supported packages (including ReelCounter, Launcher, WhatsApp, Chrome, GPay, Settings, SystemUI)
        if (!SupportedApps.isSupported(packageName)) {
            handleNonDetectorPackageEvent(eventType, accessibilityEvent, packageName, visController)
            return
        }

        val activePkg = packageName!!
        val evaluation = evaluateForegroundWindow(visController)
        if (evaluation.hasBlockingSystemWindow || evaluation.foregroundPackage != activePkg) {
            val fgPkg = evaluation.foregroundPackage
            if (evaluation.hasBlockingSystemWindow || fgPkg == null || fgPkg == SYSTEM_UI_PACKAGE) {
                pauseTrackingForSystemUi(visController)
            } else if (visController?.isAllowedOverlayPackage(fgPkg) == false) {
                handleUnsupportedActiveWindow(fgPkg, visController)
            }
            return
        }

        val rootNode = runCatching { rootInActiveWindow }.getOrNull()
        val rootPkg = rootNode?.packageName?.toString()
        if (rootPkg != activePkg || visController?.isAllowedOverlayPackage(rootPkg) == false) {
            rootNode?.recycleCompat()
            if (rootPkg == null || rootPkg == SYSTEM_UI_PACKAGE) {
                pauseTrackingForSystemUi(visController)
            } else if (visController?.isAllowedOverlayPackage(rootPkg) == false) {
                handleUnsupportedActiveWindow(rootPkg, visController)
            }
            return
        }

        cancelPendingWindowSettleCheck()
        appContainer()?.systemTimeChangeSource?.notifyTimeChange()
        visController?.setAccessibilityAllowedForeground(true)

        // Facebook is allowed for overlay visibility only; do not track Reels/watch time.
        if (activePkg == SupportedApps.FACEBOOK_PACKAGE) {
            rootNode.recycleCompat()
            updateActivePackageIfNeeded(activePkg, eventType)
            return
        }

        updateActivePackageIfNeeded(activePkg, eventType)
        resumeTrackingFromSystemUi(activePkg)

        val detector = appContainer()?.platformDetectors?.get(activePkg)
        if (detector == null) {
            rootNode.recycleCompat()
            return
        }

        val signal = try {
            detector.onAccessibilityEvent(
                event = accessibilityEvent,
                rootNode = rootNode,
                timestampMillis = System.currentTimeMillis()
            )
        } finally {
            rootNode.recycleCompat()
        }

        appContainer()?.watchTimeTracker?.onViewerStateChanged(
            appPackageName = activePkg,
            isActivelyViewing = detector.isActivelyViewing && interactiveAndUnlocked
        )

        if (signal != null) {
            persistDetectedSignal(signal)
        }
    }

    override fun onInterrupt() {
        clearState("Accessibility service interrupted")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterScreenReceiverIfNeeded()
        clearState("Accessibility service unbound")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        unregisterScreenReceiverIfNeeded()
        clearState("Accessibility service destroyed")
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isRelevantEventType(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
    }

    private fun handleNonDetectorPackageEvent(
        eventType: Int,
        accessibilityEvent: AccessibilityEvent,
        packageName: String?,
        visController: DefaultOverlayVisibilityController?
    ) {
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            // If overlay is currently visible and an unsupported non-SystemUI app is active/scrolling,
            // verify the foreground window so missed transitions still hide cleanly.
            if (visController?.shouldShowOverlay?.value == true && packageName != SYSTEM_UI_PACKAGE) {
                val evaluation = evaluateForegroundWindow(visController)
                val fgPkg = evaluation.foregroundPackage
                if (evaluation.hasBlockingSystemWindow || fgPkg == null || fgPkg == SYSTEM_UI_PACKAGE) {
                    pauseTrackingForSystemUi(visController)
                } else if (!visController.isAllowedOverlayPackage(fgPkg)) {
                    handleUnsupportedActiveWindow(fgPkg, visController)
                }
            }
            return
        }

        // Fullscreen system windows (notification shade, quick settings, lockscreen) pause
        // tracking and hide the overlay immediately without resetting current reel state.
        if (packageName == SYSTEM_UI_PACKAGE && accessibilityEvent.isFullScreen) {
            pauseTrackingForSystemUi(visController)
            return
        }

        val evaluation = evaluateForegroundWindow(visController)
        val activeWindowPkg = evaluation.foregroundPackage

        when {
            evaluation.hasBlockingSystemWindow || activeWindowPkg == SYSTEM_UI_PACKAGE -> {
                pauseTrackingForSystemUi(visController)
            }
            activeWindowPkg == null -> {
                if (packageName == SYSTEM_UI_PACKAGE) {
                    pauseTrackingForSystemUi(visController)
                } else {
                    handleUnsupportedActiveWindow(packageName, visController)
                }
            }
            visController?.isAllowedOverlayPackage(activeWindowPkg) == false -> {
                handleUnsupportedActiveWindow(activeWindowPkg, visController)
            }
            else -> {
                // Window transition animations may briefly keep the outgoing window as rootInActiveWindow.
                // Re-check once settled so Launcher/WhatsApp/Chrome/GPay/Settings/ReelCounter/Shade hide cleanly.
                scheduleWindowSettleCheck(visController)
            }
        }
    }

    private fun scheduleWindowSettleCheck(visController: DefaultOverlayVisibilityController?) {
        cancelPendingWindowSettleCheck()
        val runnable = Runnable {
            val evaluation = evaluateForegroundWindow(visController)
            val settledPkg = evaluation.foregroundPackage
            when {
                evaluation.hasBlockingSystemWindow || settledPkg == SYSTEM_UI_PACKAGE -> {
                    pauseTrackingForSystemUi(visController)
                }
                settledPkg == null -> {
                    pauseTrackingForSystemUi(visController)
                }
                visController?.isAllowedOverlayPackage(settledPkg) == false -> {
                    handleUnsupportedActiveWindow(settledPkg, visController)
                }
            }
        }
        pendingWindowSettleRunnable = runnable
        mainHandler.postDelayed(runnable, WINDOW_SETTLE_CHECK_DELAY_MS)
        mainHandler.postDelayed(runnable, WINDOW_SETTLE_FOLLOWUP_DELAY_MS)
    }

    private fun cancelPendingWindowSettleCheck() {
        pendingWindowSettleRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingWindowSettleRunnable = null
    }

    private fun pauseTrackingForSystemUi(visController: DefaultOverlayVisibilityController?) {
        cancelPendingWindowSettleCheck()
        visController?.setAccessibilityAllowedForeground(
            allowed = false,
            clearReelCounterForeground = true
        )
        val activePkg = currentActivePackage ?: return
        if (!isPausedBySystemUi) {
            isPausedBySystemUi = true
            appContainer()?.platformDetectors?.get(activePkg)?.setSystemOverlayPaused(true)
            appContainer()?.watchTimeTracker?.onViewerStateChanged(
                appPackageName = activePkg,
                isActivelyViewing = false
            )
            Log.d(TAG, "Paused tracking during SystemUI overlay for $activePkg")
        }
    }

    private fun resumeTrackingFromSystemUi(activePkg: String) {
        if (!isPausedBySystemUi) return
        isPausedBySystemUi = false
        val detector = appContainer()?.platformDetectors?.get(activePkg)
        detector?.setSystemOverlayPaused(false)
        appContainer()?.watchTimeTracker?.onViewerStateChanged(
            appPackageName = activePkg,
            isActivelyViewing = detector?.isActivelyViewing == true && isDeviceInteractiveAndUnlocked()
        )
        Log.d(TAG, "Resumed tracking after SystemUI overlay for $activePkg")
    }

    private fun handleUnsupportedActiveWindow(
        activeWindowPkg: String?,
        visController: DefaultOverlayVisibilityController?
    ) {
        cancelPendingWindowSettleCheck()
        isPausedBySystemUi = false
        visController?.setAccessibilityAllowedForeground(
            allowed = false,
            clearReelCounterForeground = activeWindowPkg != null && activeWindowPkg != this.packageName
        )
        resetCurrentTrackedPackageIfAny()
    }

    private fun resetCurrentTrackedPackageIfAny() {
        isPausedBySystemUi = false
        val previousPkg = currentActivePackage ?: return
        appContainer()?.platformDetectors?.get(previousPkg)?.reset()
        currentActivePackage = null
        statusController()?.setActivePackage(null)
        appContainer()?.watchTimeTracker?.onAppLeft(previousPkg)
        Log.d(TAG, "Active supported package left: $previousPkg")
    }

    private fun updateActivePackageIfNeeded(packageName: String, eventType: Int) {
        val shouldUpdate = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            currentActivePackage != packageName
        if (shouldUpdate && currentActivePackage != packageName) {
            isPausedBySystemUi = false
            currentActivePackage?.let { previousPkg ->
                appContainer()?.platformDetectors?.get(previousPkg)?.reset()
                appContainer()?.watchTimeTracker?.onAppLeft(previousPkg)
            }
            currentActivePackage = packageName
            statusController()?.setActivePackage(packageName)
            Log.d(TAG, "Active supported package changed: $packageName")
        }
    }

    private fun handlePotentialScreenUnlock() {
        if (!isDeviceInteractiveAndUnlocked()) {
            return
        }
        lastKnownScreenUnlocked = true
        appContainer()?.systemTimeChangeSource?.notifyTimeChange()
        visibilityController()?.setScreenUnlocked(true)
        val activeWindowPkg = syncOverlayForegroundFromActiveWindow()
        val activePkg = currentActivePackage
        val detector = activePkg?.let { appContainer()?.platformDetectors?.get(it) }
        val resumePkg = if (
            activePkg != null &&
            detector != null &&
            detector.isActivelyViewing &&
            activeWindowPkg == activePkg
        ) {
            activePkg
        } else {
            null
        }
        appContainer()?.watchTimeTracker?.onScreenInteractive(resumePackageName = resumePkg)
    }

    private fun syncOverlayForegroundFromActiveWindow(): String? {
        val visController = visibilityController() ?: return readActiveWindowPackageName()
        val evaluation = evaluateForegroundWindow(visController)
        val activeWindowPkg = evaluation.foregroundPackage
        if (evaluation.hasBlockingSystemWindow || activeWindowPkg == null || activeWindowPkg == SYSTEM_UI_PACKAGE) {
            pauseTrackingForSystemUi(visController)
            return activeWindowPkg
        }
        if (activeWindowPkg == this.packageName) {
            resetCurrentTrackedPackageIfAny()
            visController.setAccessibilityAllowedForeground(
                allowed = false,
                clearReelCounterForeground = false
            )
            return activeWindowPkg
        }
        val allowed = visController.isAllowedOverlayPackage(activeWindowPkg)
        visController.setAccessibilityAllowedForeground(
            allowed = allowed,
            clearReelCounterForeground = !allowed
        )
        if (!allowed) {
            resetCurrentTrackedPackageIfAny()
        } else {
            if (currentActivePackage != null && currentActivePackage != activeWindowPkg) {
                resetCurrentTrackedPackageIfAny()
            } else if (currentActivePackage == activeWindowPkg && readActiveWindowPackageName() == activeWindowPkg) {
                resumeTrackingFromSystemUi(activeWindowPkg)
            }
        }
        return activeWindowPkg
    }

    private fun evaluateForegroundWindow(
        visController: DefaultOverlayVisibilityController?
    ): ForegroundWindowEvaluation {
        val rootPkg = readActiveWindowPackageName()
        val interactiveWindows = runCatching { windows }.getOrNull().orEmpty()
        if (interactiveWindows.isEmpty()) {
            return ForegroundWindowEvaluation(
                foregroundPackage = rootPkg,
                hasBlockingSystemWindow = rootPkg == SYSTEM_UI_PACKAGE
            )
        }

        val screenBounds = resources.displayMetrics
        val blockingHeightThreshold = (screenBounds.heightPixels * 0.25f).toInt().coerceAtLeast(160)
        val blockingWidthThreshold = (screenBounds.widthPixels * 0.5f).toInt().coerceAtLeast(160)
        val rect = Rect()

        var focusedAppPkg: String? = null
        var topAppPkg: String? = null
        var topAppLayer = Int.MIN_VALUE
        var hasBlockingSystemUi = false

        for (window in interactiveWindows) {
            val windowType = window.type
            if (windowType == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY ||
                windowType == AccessibilityWindowInfo.TYPE_INPUT_METHOD
            ) {
                continue
            }

            val windowPkg = readWindowPackageName(window)
            // Ignore our own non-focusable floating overlay window when inspecting windows.
            if (windowPkg == this.packageName && windowType != AccessibilityWindowInfo.TYPE_APPLICATION) {
                continue
            }

            if (windowType == AccessibilityWindowInfo.TYPE_SYSTEM) {
                window.getBoundsInScreen(rect)
                val isLargeOverlay = rect.height() > blockingHeightThreshold && rect.width() >= blockingWidthThreshold
                val isFocusedSystem = window.isFocused || window.isActive
                if ((windowPkg == SYSTEM_UI_PACKAGE || windowPkg == null) &&
                    (isFocusedSystem || isLargeOverlay)
                ) {
                    hasBlockingSystemUi = true
                }
                continue
            }

            if (windowType == AccessibilityWindowInfo.TYPE_APPLICATION && !windowPkg.isNullOrBlank()) {
                if (window.isFocused || window.isActive) {
                    focusedAppPkg = windowPkg
                }
                if (window.layer >= topAppLayer) {
                    topAppLayer = window.layer
                    topAppPkg = windowPkg
                }
            }
        }

        val resolvedPkg = focusedAppPkg ?: rootPkg ?: topAppPkg
        if (rootPkg != null && visController?.isAllowedOverlayPackage(rootPkg) == false) {
            return ForegroundWindowEvaluation(
                foregroundPackage = rootPkg,
                hasBlockingSystemWindow = hasBlockingSystemUi || rootPkg == SYSTEM_UI_PACKAGE
            )
        }
        return ForegroundWindowEvaluation(
            foregroundPackage = resolvedPkg,
            hasBlockingSystemWindow = hasBlockingSystemUi || resolvedPkg == SYSTEM_UI_PACKAGE
        )
    }

    private fun readWindowPackageName(window: AccessibilityWindowInfo): String? {
        val root = runCatching { window.root }.getOrNull() ?: return null
        return try {
            root.packageName?.toString()
        } finally {
            root.recycleCompat()
        }
    }

    private data class ForegroundWindowEvaluation(
        val foregroundPackage: String?,
        val hasBlockingSystemWindow: Boolean
    )

    private fun readActiveWindowPackageName(): String? {
        val rootNode = runCatching { rootInActiveWindow }.getOrNull() ?: return null
        return try {
            rootNode.packageName?.toString()
        } finally {
            rootNode.recycleCompat()
        }
    }

    private fun isDeviceInteractiveAndUnlocked(): Boolean {
        val powerManager = getSystemService(PowerManager::class.java)
        if (powerManager != null && !powerManager.isInteractive) {
            return false
        }
        val keyguardManager = getSystemService(KeyguardManager::class.java)
        if (keyguardManager != null && keyguardManager.isKeyguardLocked) {
            return false
        }
        return true
    }

    private fun registerScreenReceiverIfNeeded() {
        if (isScreenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SHUTDOWN)
        }
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isScreenReceiverRegistered = true
    }

    private fun unregisterScreenReceiverIfNeeded() {
        if (!isScreenReceiverRegistered) return
        runCatching { unregisterReceiver(screenStateReceiver) }
        isScreenReceiverRegistered = false
    }

    private fun persistDetectedSignal(signal: DetectedReelSignal) {
        val repository = appContainer()?.reelEventRepository ?: return
        serviceScope.launch {
            runCatching {
                repository.recordEvent(
                    ReelEvent(
                        appPackageName = signal.appPackageName,
                        timestamp = signal.timestampMillis,
                        detectionMethod = signal.detectionMethod,
                        confidence = signal.confidence
                    )
                )
            }.onSuccess {
                Log.d(
                    TAG,
                    "Recorded reel event pkg=${signal.appPackageName} " +
                        "method=${signal.detectionMethod} confidence=${signal.confidence}"
                )
            }.onFailure { error ->
                Log.w(TAG, "Failed to record reel event", error)
            }
        }
    }

    private fun clearState(reason: String) {
        cancelPendingWindowSettleCheck()
        isPausedBySystemUi = false
        currentActivePackage = null
        appContainer()?.platformDetectors?.values?.forEach { it.reset() }
        appContainer()?.watchTimeTracker?.onServiceDisconnected()
        visibilityController()?.onServiceDisconnected()
        statusController()?.setConnected(false)
        Log.i(TAG, reason)
    }

    private fun appContainer() = (application as? ReelCounterApplication)?.container

    private fun statusController(): DefaultAccessibilityStatusController? {
        return appContainer()?.accessibilityStatusController as? DefaultAccessibilityStatusController
    }

    private fun visibilityController(): DefaultOverlayVisibilityController? {
        return appContainer()?.overlayVisibilityController as? DefaultOverlayVisibilityController
    }

    @Suppress("DEPRECATION")
    private fun AccessibilityNodeInfo.recycleCompat() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            runCatching { recycle() }
        }
    }

    private companion object {
        const val TAG = "ReelAccessibilitySvc"
        const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        const val WINDOW_SETTLE_CHECK_DELAY_MS = 140L
        const val WINDOW_SETTLE_FOLLOWUP_DELAY_MS = 320L
    }
}
