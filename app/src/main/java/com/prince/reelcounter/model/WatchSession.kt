package com.prince.reelcounter.model

/**
 * Domain model representing a locally tracked reel or Shorts watch-time session segment.
 *
 * Timestamps are stored in UTC epoch milliseconds and bounded by [durationMillis] elapsed
 * during active viewing.
 */
data class WatchSession(
    val id: Long = 0L,
    val appPackageName: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMillis: Long,
    val isActive: Boolean = false
)
