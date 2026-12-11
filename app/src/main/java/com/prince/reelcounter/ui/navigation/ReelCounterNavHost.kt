package com.prince.reelcounter.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.prince.reelcounter.di.AppViewModelProvider
import com.prince.reelcounter.ui.screens.analytics.AnalyticsScreen
import com.prince.reelcounter.ui.screens.analytics.AnalyticsViewModel
import com.prince.reelcounter.ui.screens.history.HistoryScreen
import com.prince.reelcounter.ui.screens.history.HistoryViewModel
import com.prince.reelcounter.ui.screens.home.HomeScreen
import com.prince.reelcounter.ui.screens.home.HomeViewModel
import com.prince.reelcounter.ui.screens.onboarding.OnboardingRoutes
import com.prince.reelcounter.ui.screens.onboarding.OnboardingSetupScreen
import com.prince.reelcounter.ui.screens.onboarding.OnboardingViewModel
import com.prince.reelcounter.ui.screens.onboarding.RealityCheckScreen
import com.prince.reelcounter.ui.screens.settings.SettingsScreen
import com.prince.reelcounter.ui.screens.settings.SettingsViewModel

/**
 * Root app scaffold hosting first-launch onboarding, bottom navigation, and the MVVM Compose graph.
 */
@Composable
fun ReelCounterApp(
    modifier: Modifier = Modifier,
    onboardingViewModel: OnboardingViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val navController = rememberNavController()
    val startDestination = remember(onboardingViewModel) { onboardingViewModel.initialStartRoute }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = ReelCounterDestination.entries.any { it.route == currentDestination?.route }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                Column {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        ReelCounterDestination.entries.forEach { destination ->
                            val selected = currentDestination
                                ?.hierarchy
                                ?.any { it.route == destination.route } == true

                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(destination.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        painter = painterResource(id = destination.iconRes),
                                        contentDescription = destination.label,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = destination.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = { fadeIn(animationSpec = tween(180)) },
            exitTransition = { fadeOut(animationSpec = tween(140)) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(OnboardingRoutes.WELCOME) {
                val onboardingState by onboardingViewModel.uiState.collectAsStateWithLifecycle()
                RealityCheckScreen(
                    uiState = onboardingState,
                    onStartRealityCheck = onboardingViewModel::startRealityCheck,
                    onUpdateScrollingHours = onboardingViewModel::updateScrollingHours,
                    onUpdateScrollingMinutes = onboardingViewModel::updateScrollingMinutes,
                    onAdjustScrollingTime = onboardingViewModel::adjustScrollingTime,
                    onBlurScrollingFields = onboardingViewModel::normalizeScrollingFieldsOnBlur,
                    onCalculateScrolling = { onboardingViewModel.calculateDailyScrolling() },
                    onContinueFromScrolling = onboardingViewModel::continueFromDailyScrolling,
                    onContinueFromYearlyReality = onboardingViewModel::continueFromYearlyReality,
                    onUpdateSleepHours = onboardingViewModel::updateSleepHours,
                    onSelectSleepPreset = onboardingViewModel::selectSleepPreset,
                    onContinueFromSleep = { onboardingViewModel.continueFromSleepCalculation() },
                    onContinueFromYearPerspective = onboardingViewModel::continueFromYearPerspective,
                    onSelectReductionHours = onboardingViewModel::selectReductionHours,
                    onContinueFromTakeControl = onboardingViewModel::continueFromTakeControl,
                    onGoToStep = onboardingViewModel::goToStep,
                    onBackStep = { onboardingViewModel.goBackStep() },
                    onActivateReelCounter = {
                        onboardingViewModel.completeRealityCheck()
                        navController.navigate(OnboardingRoutes.SETUP) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(OnboardingRoutes.SETUP) {
                val onboardingState by onboardingViewModel.uiState.collectAsStateWithLifecycle()
                OnboardingSetupScreen(
                    uiState = onboardingState,
                    onRefreshPermissionStatuses = onboardingViewModel::refreshPermissionStatuses,
                    onSelectPermissionStep = onboardingViewModel::selectPermissionStep,
                    onNextPermissionStep = onboardingViewModel::nextPermissionStep,
                    onPreviousPermissionStep = { onboardingViewModel.previousPermissionStep() },
                    onMarkFloatingAttempted = onboardingViewModel::markFloatingPermissionAttempted,
                    onMarkRestrictedVisited = onboardingViewModel::markRestrictedSettingsVisited,
                    onMarkAccessibilityAttempted = onboardingViewModel::markAccessibilityAttempted,
                    onBack = {
                        onboardingViewModel.reopenFinalTransitionFromSetup()
                        if (!navController.popBackStack()) {
                            navController.navigate(OnboardingRoutes.WELCOME) {
                                popUpTo(OnboardingRoutes.SETUP) {
                                    inclusive = true
                                }
                                launchSingleTop = true
                            }
                        }
                    },
                    onCompleteOnboarding = {
                        onboardingViewModel.completeOnboarding()
                        val onboardingStartId = navController.graph.findStartDestination().id
                        navController.graph.setStartDestination(ReelCounterDestination.HOME.route)
                        navController.navigate(ReelCounterDestination.HOME.route) {
                            popUpTo(onboardingStartId) {
                                inclusive = true
                            }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(ReelCounterDestination.HOME.route) {
                val viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HomeScreen(
                    uiState = uiState,
                    onSelectWatchPeriod = viewModel::selectWatchPeriod
                )
            }

            composable(ReelCounterDestination.ANALYTICS.route) {
                val viewModel: AnalyticsViewModel = viewModel(factory = AppViewModelProvider.Factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                AnalyticsScreen(
                    uiState = uiState,
                    onSelectPeriod = viewModel::selectPeriod
                )
            }

            composable(ReelCounterDestination.HISTORY.route) {
                val viewModel: HistoryViewModel = viewModel(factory = AppViewModelProvider.Factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HistoryScreen(
                    uiState = uiState,
                    onSelectPeriod = viewModel::selectPeriod,
                    onSelectAppFilter = viewModel::selectAppFilter
                )
            }

            composable(ReelCounterDestination.SETTINGS.route) {
                val viewModel: SettingsViewModel = viewModel(factory = AppViewModelProvider.Factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                SettingsScreen(
                    uiState = uiState,
                    onRefreshSystemStatuses = viewModel::refreshSystemStatuses,
                    onToggleOverlay = viewModel::toggleOverlay,
                    onRequestClearData = viewModel::requestClearData,
                    onDismissClearDialog = viewModel::dismissClearDataDialog,
                    onConfirmClearData = viewModel::confirmClearData
                )
            }
        }
    }
}
