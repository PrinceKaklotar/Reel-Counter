package com.prince.reelcounter.model

/**
 * Domain model representing a single detected reel viewing event.
 */
data class ReelEvent(
    val id: Long = 0L,
    val appPackageName: String,
    val timestamp: Long,
    val detectionMethod: String,
    val confidence: Float
)
