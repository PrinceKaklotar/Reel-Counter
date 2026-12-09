package com.prince.reelcounter.data.local

import android.content.Context
import androidx.core.content.edit

/**
 * Persistence contract for first-launch welcome and onboarding completion state.
 */
interface OnboardingPreferences {
    fun isOnboardingCompleted(): Boolean
    fun setOnboardingCompleted(completed: Boolean)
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

    private companion object {
        const val PREFS_NAME = "reel_counter_onboarding_prefs"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    }
}
