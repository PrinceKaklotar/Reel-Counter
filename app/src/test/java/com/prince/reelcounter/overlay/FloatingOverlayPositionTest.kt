package com.prince.reelcounter.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingOverlayPositionTest {

    @Test
    fun topCenterPositionsCompletePillHorizontallyWithSafeTopMargin() {
        val (x, y) = FloatingOverlayService.computeTopCenterPosition(
            boundsLeft = 0,
            boundsTop = 0,
            boundsRight = 1080,
            boundsBottom = 2220,
            viewWidth = 194,
            viewHeight = 125,
            topMarginPx = 32
        )

        // Centered complete pill: left margin == right margin == 443px
        assertEquals(443, x)
        assertEquals(32, y)
        assertEquals(443, 1080 - (x + 194))
    }

    @Test
    fun topCenterClampsCleanlyInsideNarrowOrInsetBounds() {
        val (x, y) = FloatingOverlayService.computeTopCenterPosition(
            boundsLeft = 40,
            boundsTop = 100,
            boundsRight = 200,
            boundsBottom = 300,
            viewWidth = 220,
            viewHeight = 120,
            topMarginPx = 24
        )

        assertEquals(40, x)
        assertEquals(124, y)
        assertTrue(x >= 40)
        assertTrue(y in 100..180)
    }
}
