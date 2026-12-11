package com.prince.reelcounter.data.local

import android.content.Context
import androidx.core.content.edit

/**
 * Local snapshot of Reality Check onboarding inputs and step progress.
 * Kept strictly local in SharedPreferences and separate from real usage tracking data.
 */
data class RealityCheckProgress(
    val stepIndex: Int = 0,
    val scrollingHours: Int? = null,
    val scrollingMinutes: Int? = null,
    val dailySleepHours: Double? = null,
    val selectedReductionHours: Int = 1,
    val hasCompletedRealityCheck: Boolean = false,
    val permissionStepIndex: Int = 0
)

/**
 * Persistence contract for first-launch Reality Check progress and onboarding completion state.
 */
interface OnboardingPreferences {
    fun isOnboardingCompleted(): Boolean
    fun setOnboardingCompleted(completed: Boolean)
    fun getRealityCheckProgress(): RealityCheckProgress = RealityCheckProgress()
    fun saveRealityCheckProgress(progress: RealityCheckProgress) = Unit
}

/**
 * Local [android.content.SharedPreferences]-backed implementation of [OnboardingPreferences].
 */
class SharedPreferencesOnboardingPreferences(
    context: Context
) : OnboardingPreferences {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun isOnboardingCompleted(): Boolean {
        return prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
    }

    override fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit {
            putBoolean(KEY_ONBOARDING_COMPLETED, completed)
        }
    }

    override fun getRealityCheckProgress(): RealityCheckProgress {
        val stepIndex = prefs.getInt(KEY_REALITY_STEP_INDEX, 0).coerceAtLeast(0)
        val hasScrolling = prefs.getBoolean(KEY_HAS_SCROLLING_INPUT, false)
        val scrollingHours = if (hasScrolling) {
            prefs.getInt(KEY_SCROLLING_HOURS, 0).coerceIn(0, 24)
        } else {
            null
        }
        val scrollingMinutes = if (hasScrolling) {
            prefs.getInt(KEY_SCROLLING_MINUTES, 0).coerceIn(0, 59)
        } else {
            null
        }
        val hasSleep = prefs.getBoolean(KEY_HAS_SLEEP_INPUT, false)
        val dailySleepHours = if (hasSleep) {
            java.lang.Double.longBitsToDouble(
                prefs.getLong(KEY_SLEEP_HOURS_BITS, java.lang.Double.doubleToRawLongBits(0.0))
            ).takeIf { it.isFinite() && it > 0.0 && it <= 24.0 }
        } else {
            null
        }
        val reductionHours = prefs.getInt(KEY_REDUCTION_HOURS, 1).coerceIn(1, 2)
        val hasCompletedRealityCheck = prefs.getBoolean(KEY_REALITY_CHECK_COMPLETED, false)
        val permissionStepIndex = prefs.getInt(KEY_PERMISSION_STEP_INDEX, 0).coerceAtLeast(0)

        return RealityCheckProgress(
            stepIndex = stepIndex,
            scrollingHours = scrollingHours,
            scrollingMinutes = scrollingMinutes,
            dailySleepHours = dailySleepHours,
            selectedReductionHours = reductionHours,
            hasCompletedRealityCheck = hasCompletedRealityCheck,
            permissionStepIndex = permissionStepIndex
        )
    }

    override fun saveRealityCheckProgress(progress: RealityCheckProgress) {
        prefs.edit {
            putInt(KEY_REALITY_STEP_INDEX, progress.stepIndex.coerceAtLeast(0))
            val hasScrolling = progress.scrollingHours != null && progress.scrollingMinutes != null
            putBoolean(KEY_HAS_SCROLLING_INPUT, hasScrolling)
            if (hasScrolling) {
                putInt(KEY_SCROLLING_HOURS, progress.scrollingHours!!.coerceIn(0, 24))
                putInt(KEY_SCROLLING_MINUTES, progress.scrollingMinutes!!.coerceIn(0, 59))
            } else {
                remove(KEY_SCROLLING_HOURS)
                remove(KEY_SCROLLING_MINUTES)
            }

            val sleep = progress.dailySleepHours?.takeIf { it.isFinite() && it > 0.0 && it <= 24.0 }
            putBoolean(KEY_HAS_SLEEP_INPUT, sleep != null)
            if (sleep != null) {
                putLong(KEY_SLEEP_HOURS_BITS, java.lang.Double.doubleToRawLongBits(sleep))
            } else {
                remove(KEY_SLEEP_HOURS_BITS)
            }

            putInt(KEY_REDUCTION_HOURS, progress.selectedReductionHours.coerceIn(1, 2))
            putBoolean(KEY_REALITY_CHECK_COMPLETED, progress.hasCompletedRealityCheck)
            putInt(KEY_PERMISSION_STEP_INDEX, progress.permissionStepIndex.coerceAtLeast(0))
        }
    }

    private companion object {
        const val PREFS_NAME = "reel_counter_onboarding_prefs"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_REALITY_STEP_INDEX = "reality_check_step_index"
        const val KEY_HAS_SCROLLING_INPUT = "reality_check_has_scrolling"
        const val KEY_SCROLLING_HOURS = "reality_check_scrolling_hours"
        const val KEY_SCROLLING_MINUTES = "reality_check_scrolling_minutes"
        const val KEY_HAS_SLEEP_INPUT = "reality_check_has_sleep"
        const val KEY_SLEEP_HOURS_BITS = "reality_check_sleep_hours_bits"
        const val KEY_REDUCTION_HOURS = "reality_check_reduction_hours"
        const val KEY_REALITY_CHECK_COMPLETED = "reality_check_completed"
        const val KEY_PERMISSION_STEP_INDEX = "permission_setup_step_index"
    }
}
