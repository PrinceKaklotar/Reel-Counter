package com.prince.reelcounter.ui.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AppDisplayFormatterTest {

    @Test
    fun dailyAverageUnavailableMessageUsesFriendlyDynamicRemainingDays() {
        assertEquals(
            "Track for 2 more days to see your daily average.",
            AppDisplayFormatter.dailyAverageUnavailableMessage(recordedDays = 0)
        )
        assertEquals(
            "Track for another day to see your daily average.",
            AppDisplayFormatter.dailyAverageUnavailableMessage(recordedDays = 1)
        )
    }

    @Test
    fun yearlyEstimateUnlockMessageUsesDynamicRemainingDays() {
        assertEquals(
            "Track 3 more days to unlock your yearly estimate.",
            AppDisplayFormatter.yearlyEstimateUnlockMessage(recordedActiveDays = 0, requiredActiveDays = 3)
        )
        assertEquals(
            "Track 2 more days to unlock your yearly estimate.",
            AppDisplayFormatter.yearlyEstimateUnlockMessage(recordedActiveDays = 1, requiredActiveDays = 3)
        )
        assertEquals(
            "Track 1 more day to unlock your yearly estimate.",
            AppDisplayFormatter.yearlyEstimateUnlockMessage(recordedActiveDays = 2, requiredActiveDays = 3)
        )
    }
}
