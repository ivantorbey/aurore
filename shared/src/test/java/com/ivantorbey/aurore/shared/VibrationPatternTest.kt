package com.ivantorbey.aurore.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationPatternTest {

    private val p = VibrationPattern.PROGRESSIVE

    @Test
    fun startsWith10sOn20sOff() {
        assertEquals(10_000, p.stepAt(0).onMs)
        assertEquals(20_000, p.stepAt(0).pauseMs)
    }

    @Test
    fun rampLastsAboutTwoMinutes() {
        assertTrue(p.introDurationMs in 110_000..135_000)
    }

    @Test
    fun rampIsMonotonic() {
        p.intro.zipWithNext().forEach { (a, b) ->
            assertTrue(b.onMs >= a.onMs)
            assertTrue(b.pauseMs <= a.pauseMs)
            assertTrue(b.amplitude >= a.amplitude)
        }
    }

    @Test
    fun loopsOnLastStepForever() {
        assertEquals(p.loop, p.stepAt(p.intro.size))
        assertEquals(p.loop, p.stepAt(500))
    }

    @Test
    fun fallbackTimingsCoverWholeDuration() {
        p.intro.forEach { step ->
            val t = VibrationPattern.fallbackTimings(step)
            assertEquals(0L, t[0])
            assertEquals(step.onMs, t.drop(1).sum())
        }
    }
}
