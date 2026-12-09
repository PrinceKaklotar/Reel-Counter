package com.prince.reelcounter.model

import org.junit.Assert.assertEquals
import org.junit.Test

class EyeEmotionTest {

    @Test
    fun mapsAllCountThresholdsAccurately() {
        assertEquals(EyeEmotion.FRESH, EyeEmotion.fromTodayCount(-5))
        assertEquals(EyeEmotion.FRESH, EyeEmotion.fromTodayCount(0))
        assertEquals(EyeEmotion.FRESH, EyeEmotion.fromTodayCount(19))

        assertEquals(EyeEmotion.RELAXED, EyeEmotion.fromTodayCount(20))
        assertEquals(EyeEmotion.RELAXED, EyeEmotion.fromTodayCount(49))

        assertEquals(EyeEmotion.TIRED, EyeEmotion.fromTodayCount(50))
        assertEquals(EyeEmotion.TIRED, EyeEmotion.fromTodayCount(99))

        assertEquals(EyeEmotion.STRESSED, EyeEmotion.fromTodayCount(100))
        assertEquals(EyeEmotion.STRESSED, EyeEmotion.fromTodayCount(199))

        assertEquals(EyeEmotion.CRYING, EyeEmotion.fromTodayCount(200))
        assertEquals(EyeEmotion.CRYING, EyeEmotion.fromTodayCount(499))

        assertEquals(EyeEmotion.OVERWHELMED, EyeEmotion.fromTodayCount(500))
        assertEquals(EyeEmotion.OVERWHELMED, EyeEmotion.fromTodayCount(1_250))
    }
}
