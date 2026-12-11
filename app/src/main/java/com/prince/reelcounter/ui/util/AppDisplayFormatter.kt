package com.prince.reelcounter.ui.util

import com.prince.reelcounter.model.EyeEmotion
import com.prince.reelcounter.model.StatsPeriod
import com.prince.reelcounter.tracking.SupportedApps
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure UI formatting helpers for app package names, durations, dates, and emotion labels.
 */
object AppDisplayFormatter {

    private val knownAppNames = mapOf(
        SupportedApps.INSTAGRAM_PACKAGE to "Instagram",
        SupportedApps.YOUTUBE_PACKAGE to "YouTube Shorts",
        SupportedApps.FACEBOOK_PACKAGE to "Facebook Reels",
        "com.facebook.lite" to "Facebook Lite",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.snapchat.android" to "Snapchat"
    )

    private val eventTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.getDefault())

    private val todayHeaderFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())

    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    private val sameYearHistoryFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())

    private val fullHistoryFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun appLabel(packageName: String): String {
        return knownAppNames[packageName] ?: packageName
    }

    fun periodLabel(period: StatsPeriod): String {
        return when (period) {
            StatsPeriod.TODAY -> "Today"
            StatsPeriod.WEEKLY -> "7 Days"
            StatsPeriod.MONTHLY -> "30 Days"
            StatsPeriod.ALL_TIME -> "All Time"
        }
    }

    fun emotionLabel(emotion: EyeEmotion): String {
        return when (emotion) {
            EyeEmotion.FRESH -> "Fresh & Happy"
            EyeEmotion.RELAXED -> "Relaxed"
            EyeEmotion.TIRED -> "Tired"
            EyeEmotion.STRESSED -> "Stressed"
            EyeEmotion.CRYING -> "Crying"
            EyeEmotion.OVERWHELMED -> "Overwhelmed"
        }
    }

    fun emotionHeadline(emotion: EyeEmotion): String {
        return when (emotion) {
            EyeEmotion.FRESH -> "Focused & clear-headed"
            EyeEmotion.RELAXED -> "Light scrolling so far"
            EyeEmotion.TIRED -> "Your brain is getting tired"
            EyeEmotion.STRESSED -> "High scroll load today"
            EyeEmotion.CRYING -> "Time for a mindful break"
            EyeEmotion.OVERWHELMED -> "Heavy scroll overload today"
        }
    }

    fun formatDuration(durationMillis: Long): String {
        val safeMillis = durationMillis.coerceAtLeast(0L)
        if (safeMillis == 0L) return "0m"
        if (safeMillis < 60_000L) {
            val seconds = (safeMillis / 1_000L).coerceAtLeast(1L)
            return "${seconds}s"
        }
        val totalMinutes = safeMillis / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours == 0L -> "${minutes}m"
            minutes == 0L -> "${hours}h"
            else -> "${hours}h ${minutes}m"
        }
    }

    fun formatTodayHeaderDate(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return Instant.ofEpochMilli(epochMillis)
            .atZone(zoneId)
            .toLocalDate()
            .format(todayHeaderFormatter)
    }

    fun formatShortDate(date: LocalDate): String {
        return date.format(shortDateFormatter)
    }

    fun formatHistoryDate(date: LocalDate, today: LocalDate): String {
        return when {
            date == today -> "Today · ${date.format(shortDateFormatter)}"
            date == today.minusDays(1) -> "Yesterday · ${date.format(shortDateFormatter)}"
            date.year == today.year -> date.format(sameYearHistoryFormatter)
            else -> date.format(fullHistoryFormatter)
        }
    }

    fun formatProjectionDays(days: Double): String {
        val safe = days.coerceAtLeast(0.0)
        return String.format(Locale.getDefault(), "%.1f", safe)
    }

    fun dailyAverageUnavailableMessage(recordedDays: Int): String {
        val remainingDays = (2 - recordedDays.coerceAtLeast(0)).coerceAtLeast(1)
        return if (remainingDays == 1) {
            "Track for another day to see your daily average."
        } else {
            "Track for $remainingDays more days to see your daily average."
        }
    }

    fun yearlyEstimateUnlockMessage(recordedActiveDays: Int, requiredActiveDays: Int): String {
        val remainingDays = (requiredActiveDays - recordedActiveDays.coerceAtLeast(0)).coerceAtLeast(1)
        return if (remainingDays == 1) {
            "Track 1 more day to unlock your yearly estimate."
        } else {
            "Track $remainingDays more days to unlock your yearly estimate."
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
