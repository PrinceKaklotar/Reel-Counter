package com.prince.reelcounter.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prince.reelcounter.data.repository.ReelEventRepository
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.overlay.OverlayController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel backing the Settings screen for overlay controls, storage inspection, and reset actions.
 */
class SettingsViewModel(
    private val reelEventRepository: ReelEventRepository,
    private val overlayController: OverlayController
) : ViewModel() {

    private val hasOverlayPermissionFlow = MutableStateFlow(overlayController.hasOverlayPermission())
    private val showClearDialogFlow = MutableStateFlow(false)
    private val isClearingFlow = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        reelEventRepository.observeCountForPeriod(StatsPeriod.ALL_TIME),
        hasOverlayPermissionFlow,
        overlayController.isOverlayRunning,
        showClearDialogFlow,
        isClearingFlow
    ) { totalCount, hasPermission, isRunning, showDialog, isClearing ->
        SettingsUiState(
            totalStoredEvents = totalCount,
            hasOverlayPermission = hasPermission,
            isOverlayRunning = isRunning,
            showClearDataDialog = showDialog,
            isClearingData = isClearing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(
            hasOverlayPermission = overlayController.hasOverlayPermission(),
            isOverlayRunning = overlayController.isOverlayRunning.value
        )
    )

    fun refreshOverlayPermission() {
        val granted = overlayController.hasOverlayPermission()
        hasOverlayPermissionFlow.value = granted
        if (!granted && overlayController.isOverlayRunning.value) {
            overlayController.stopOverlay()
        }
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
