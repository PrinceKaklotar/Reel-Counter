package com.prince.reelcounter.model

/**
 * Aggregated watch duration in milliseconds for a specific source application package.
 */
data class AppWatchDuration(
    val appPackageName: String,
    val totalDurationMillis: Long
)
