package com.prince.reelcounter.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.overlay.OverlayController
import com.prince.reelcounter.tracking.AccessibilityStatusController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel backing the Settings screen for overlay controls, accessibility setup,
 * storage inspection, and reset actions.
 */
class SettingsViewModel(
    private val reelEventRepository: ReelEventRepository,
    private val overlayController: OverlayController,
    private val accessibilityStatusController: AccessibilityStatusController
) : ViewModel() {

    private val hasOverlayPermissionFlow = MutableStateFlow(overlayController.hasOverlayPermission())
    private val isAccessibilityEnabledFlow = MutableStateFlow(
        accessibilityStatusController.isAccessibilityServiceEnabled()
    )
    private val showClearDialogFlow = MutableStateFlow(false)
    private val isClearingFlow = MutableStateFlow(false)

    private val overlayStatusFlow = combine(
        hasOverlayPermissionFlow,
        overlayController.isOverlayRunning
    ) { hasPermission, isRunning ->
        hasPermission to isRunning
    }

    private val accessibilityStatusFlow = combine(
        isAccessibilityEnabledFlow,
        accessibilityStatusController.isServiceConnected
    ) { isEnabled, isConnected ->
        isEnabled to isConnected
    }

    private val clearDialogStateFlow = combine(
        showClearDialogFlow,
        isClearingFlow
    ) { showDialog, isClearing ->
        showDialog to isClearing
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        reelEventRepository.observeCountForPeriod(StatsPeriod.ALL_TIME),
        overlayStatusFlow,
        accessibilityStatusFlow,
        clearDialogStateFlow
    ) { totalCount, overlayStatus, accessibilityStatus, dialogState ->
        SettingsUiState(
            totalStoredEvents = totalCount,
            hasOverlayPermission = overlayStatus.first,
            isOverlayRunning = overlayStatus.second,
            isAccessibilityEnabled = accessibilityStatus.first,
            isAccessibilityConnected = accessibilityStatus.second,
            showClearDataDialog = dialogState.first,
            isClearingData = dialogState.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(
            hasOverlayPermission = overlayController.hasOverlayPermission(),
            isOverlayRunning = overlayController.isOverlayRunning.value,
            isAccessibilityEnabled = accessibilityStatusController.isAccessibilityServiceEnabled(),
            isAccessibilityConnected = accessibilityStatusController.isServiceConnected.value
        )
    )

    fun refreshSystemStatuses() {
        val overlayGranted = overlayController.hasOverlayPermission()
        hasOverlayPermissionFlow.value = overlayGranted
        if (!overlayGranted && overlayController.isOverlayRunning.value) {
            overlayController.stopOverlay()
        }
        isAccessibilityEnabledFlow.value = accessibilityStatusController.isAccessibilityServiceEnabled()
    }

    fun toggleOverlay() {
        if (overlayController.isOverlayRunning.value) {
            overlayController.stopOverlay()
            return
        }
        val granted = overlayController.hasOverlayPermission()
        hasOverlayPermissionFlow.value = granted
        if (granted) {
            overlayController.startOverlay()
        }
    }

    fun requestClearData() {
        showClearDialogFlow.value = true
    }

    fun dismissClearDataDialog() {
        showClearDialogFlow.value = false
    }

    fun confirmClearData() {
        if (isClearingFlow.value) return
        viewModelScope.launch {
            isClearingFlow.value = true
            try {
                reelEventRepository.clearAllEvents()
            } finally {
                isClearingFlow.value = false
                showClearDialogFlow.value = false
            }
        }
    }
}
