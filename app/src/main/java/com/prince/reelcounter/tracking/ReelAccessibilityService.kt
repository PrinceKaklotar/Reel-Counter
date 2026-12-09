package com.prince.reelcounter.tracking

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.prince.reelcounter.ReelCounterApplication
import com.prince.reelcounter.model.ReelEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Thin [AccessibilityService] routing supported app UI events to modular [PlatformReelDetector]
 * instances and persisting detected reel signals asynchronously via [ReelEventRepository].
 */
class ReelAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentActivePackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        statusController()?.setConnected(true)
        Log.i(TAG, "Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val accessibilityEvent = event ?: return
        val packageName = accessibilityEvent.packageName?.toString()
        if (!SupportedApps.isSupported(packageName)) {
            return
        }

        val eventType = accessibilityEvent.eventType
        if (!isRelevantEventType(eventType)) {
            return
        }

        val activePkg = packageName!!
        updateActivePackageIfNeeded(activePkg, eventType)

        val detector = appContainer()?.platformDetectors?.get(activePkg) ?: return
        val rootNode = runCatching { rootInActiveWindow }.getOrNull()
        val signal = try {
            detector.onAccessibilityEvent(
                event = accessibilityEvent,
                rootNode = rootNode,
                timestampMillis = System.currentTimeMillis()
            )
        } finally {
            rootNode?.recycleCompat()
        }

        if (signal != null) {
            persistDetectedSignal(signal)
        }
    }

    override fun onInterrupt() {
        clearState("Accessibility service interrupted")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        clearState("Accessibility service unbound")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        clearState("Accessibility service destroyed")
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isRelevantEventType(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
    }

    private fun updateActivePackageIfNeeded(packageName: String, eventType: Int) {
        val shouldUpdate = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            currentActivePackage != packageName
        if (shouldUpdate && currentActivePackage != packageName) {
            currentActivePackage?.let { previousPkg ->
                appContainer()?.platformDetectors?.get(previousPkg)?.reset()
            }
            currentActivePackage = packageName
            statusController()?.setActivePackage(packageName)
            Log.d(TAG, "Active supported package changed: $packageName")
        }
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
        currentActivePackage = null
        appContainer()?.platformDetectors?.values?.forEach { it.reset() }
        statusController()?.setConnected(false)
        Log.i(TAG, reason)
    }

    private fun appContainer() = (application as? ReelCounterApplication)?.container

    private fun statusController(): DefaultAccessibilityStatusController? {
        return appContainer()?.accessibilityStatusController as? DefaultAccessibilityStatusController
    }

    @Suppress("DEPRECATION")
    private fun AccessibilityNodeInfo.recycleCompat() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            runCatching { recycle() }
        }
    }

    private companion object {
        const val TAG = "ReelAccessibilitySvc"
    }
}
