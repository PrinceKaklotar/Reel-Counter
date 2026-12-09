package com.prince.reelcounter.ui.navigation

import androidx.annotation.DrawableRes
import com.prince.reelcounter.R

/**
 * Top-level destinations exposed in the bottom navigation bar.
 */
enum class ReelCounterDestination(
    val route: String,
    val label: String,
    @param:DrawableRes val iconRes: Int
) {
    HOME(
        route = "home",
        label = "Home",
        iconRes = R.drawable.ic_nav_home
    ),
    ANALYTICS(
        route = "analytics",
        label = "Analytics",
        iconRes = R.drawable.ic_nav_analytics
    ),
    HISTORY(
        route = "history",
        label = "History",
        iconRes = R.drawable.ic_nav_history
    ),
    SETTINGS(
        route = "settings",
        label = "Settings",
        iconRes = R.drawable.ic_nav_settings
    )
}
