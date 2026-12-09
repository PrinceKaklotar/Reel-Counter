package com.prince.reelcounter.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.prince.reelcounter.ui.screens.settings.SettingsScreen
import com.prince.reelcounter.ui.screens.settings.SettingsViewModel

/**
 * Root app scaffold hosting bottom navigation and the MVVM Compose destination graph.
 */
@Composable
fun ReelCounterApp(
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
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
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ReelCounterDestination.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(ReelCounterDestination.HOME.route) {
                val viewModel: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                HomeScreen(uiState = uiState)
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
                    onRefreshOverlayPermission = viewModel::refreshOverlayPermission,
                    onToggleOverlay = viewModel::toggleOverlay,
                    onRequestClearData = viewModel::requestClearData,
                    onDismissClearDialog = viewModel::dismissClearDataDialog,
                    onConfirmClearData = viewModel::confirmClearData
                )
            }
        }
    }
}
