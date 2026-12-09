package com.prince.reelcounter.model

/**
 * Emotional state of the floating eye indicator derived from today's reel count.
 */
enum class EyeEmotion {
    FRESH,
    RELAXED,
    TIRED,
    STRESSED,
    CRYING,
    OVERWHELMED;

    companion object {
        /**
         * Maps today's recorded reel count to the corresponding [EyeEmotion] tier.
         */
        fun fromTodayCount(count: Int): EyeEmotion {
            return when {
                count < 20 -> FRESH
                count < 50 -> RELAXED
                count < 100 -> TIRED
                count < 200 -> STRESSED
                count < 500 -> CRYING
                else -> OVERWHELMED
            }
        }
    }
}
