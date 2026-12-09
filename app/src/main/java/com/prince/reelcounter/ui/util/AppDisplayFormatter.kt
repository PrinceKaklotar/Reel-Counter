package com.prince.reelcounter.ui.util

import com.prince.reelcounter.model.StatsPeriod
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure UI formatting helpers for app package names, timestamps, and stats labels.
 */
object AppDisplayFormatter {

    private val knownAppNames = mapOf(
        "com.instagram.android" to "Instagram",
        "com.google.android.youtube" to "YouTube Shorts",
        "com.facebook.katana" to "Facebook Reels",
        "com.facebook.lite" to "Facebook Lite",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.snapchat.android" to "Snapchat"
    )

    private val eventTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())

    fun appLabel(packageName: String): String {
        return knownAppNames[packageName] ?: packageName
    }

    fun periodLabel(period: StatsPeriod): String {
        return when (period) {
            StatsPeriod.TODAY -> "Today"
            StatsPeriod.WEEKLY -> "Weekly"
            StatsPeriod.MONTHLY -> "Monthly"
            StatsPeriod.ALL_TIME -> "All Time"
        }
    }

    fun formatTimestamp(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return Instant.ofEpochMilli(epochMillis)
            .atZone(zoneId)
            .format(eventTimeFormatter)
    }

    fun formatConfidencePercent(confidence: Float): String {
        val percent = (confidence.coerceIn(0f, 1f) * 100f).roundToInt()
        return "$percent%"
    }
}
