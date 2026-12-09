package com.prince.reelcounter.model

/**
 * Aggregated reel count for a specific source application package.
 */
data class AppReelCount(
    val appPackageName: String,
    val count: Int
)
