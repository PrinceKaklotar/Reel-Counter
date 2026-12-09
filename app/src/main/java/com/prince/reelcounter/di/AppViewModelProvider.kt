package com.prince.reelcounter.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.prince.reelcounter.ReelCounterApplication
import com.prince.reelcounter.ui.screens.analytics.AnalyticsViewModel
import com.prince.reelcounter.ui.screens.history.HistoryViewModel
import com.prince.reelcounter.ui.screens.home.HomeViewModel
import com.prince.reelcounter.ui.screens.onboarding.OnboardingViewModel
import com.prince.reelcounter.ui.screens.settings.SettingsViewModel

/**
 * Manual dependency injection factory for creating screen ViewModels from [AppContainer].
 */
object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeViewModel(reelCounterApplication().container.reelEventRepository)
        }
        initializer {
            AnalyticsViewModel(reelCounterApplication().container.reelEventRepository)
        }
        initializer {
            HistoryViewModel(reelCounterApplication().container.reelEventRepository)
        }
        initializer {
            val container = reelCounterApplication().container
            SettingsViewModel(
                reelEventRepository = container.reelEventRepository,
                overlayController = container.overlayController,
                accessibilityStatusController = container.accessibilityStatusController
            )
        }
        initializer {
            val container = reelCounterApplication().container
            OnboardingViewModel(
                onboardingPreferences = container.onboardingPreferences,
                overlayController = container.overlayController,
                accessibilityStatusController = container.accessibilityStatusController
            )
        }
    }
}

private fun CreationExtras.reelCounterApplication(): ReelCounterApplication {
    return this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ReelCounterApplication
}
