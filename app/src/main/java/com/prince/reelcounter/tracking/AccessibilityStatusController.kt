package com.prince.reelcounter.tracking

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reports whether [ReelAccessibilityService] is enabled in Android Settings, actively
 * connected, and which supported app package is currently active.
 */
interface AccessibilityStatusController {
    val isServiceConnected: StateFlow<Boolean>
    val activePackageName: StateFlow<String?>

    fun isAccessibilityServiceEnabled(): Boolean
}

/**
 * Default [AccessibilityStatusController] querying Android's [AccessibilityManager] and
 * updated by [ReelAccessibilityService] lifecycle callbacks.
 */
class DefaultAccessibilityStatusController(
    context: Context
) : AccessibilityStatusController {

    private val appContext: Context = context.applicationContext
    private val serviceComponent = ComponentName(appContext, ReelAccessibilityService::class.java)

    private val _isServiceConnected = MutableStateFlow(false)
    override val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private val _activePackageName = MutableStateFlow<String?>(null)
    override val activePackageName: StateFlow<String?> = _activePackageName.asStateFlow()

    override fun isAccessibilityServiceEnabled(): Boolean {
        val manager = appContext.getSystemService(AccessibilityManager::class.java)
        val enabledInManager = manager
            ?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            ?.any { info ->
                val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
                serviceInfo.packageName == serviceComponent.packageName &&
                    serviceInfo.name == serviceComponent.className
            } == true

        if (enabledInManager) return true

        val enabledSetting = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val expectedShort = serviceComponent.flattenToShortString()
        val expectedFull = serviceComponent.flattenToString()
        return enabledSetting.split(':').any { entry ->
            entry.equals(expectedShort, ignoreCase = true) ||
                entry.equals(expectedFull, ignoreCase = true)
        }
    }

    internal fun setConnected(connected: Boolean) {
        _isServiceConnected.value = connected
        if (!connected) {
            _activePackageName.value = null
        }
    }

    internal fun setActivePackage(packageName: String?) {
        _activePackageName.value = packageName
    }
}
