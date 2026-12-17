package com.code7.kidsstories.stage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The glow pulses of task 1482 against player.css: `ffpulse` (firefly) and `glow` (lantern and window halo). */
class GlowPulseTest {
    @Test
    fun fireflyGlowGoesFromPointFiftyFiveToOneAndBackOver1600Ms() {
        assertEquals(0.55f, fireflyGlowAlpha(0L), 1e-4f)
        assertEquals(1f, fireflyGlowAlpha(800L), 1e-4f)
        assertEquals(0.55f, fireflyGlowAlpha(1_600L), 1e-4f)
        assertEquals(fireflyGlowAlpha(400L), fireflyGlowAlpha(1_200L), 1e-4f)
        (0L..3_200L step 50L).forEach { assertTrue(fireflyGlowAlpha(it) in 0.5499f..1.0001f, "alpha at $it ms") }
    }

    @Test
    fun haloScalesFromOneToOnePointZeroEightAndBackOver3200Ms() {
        assertEquals(1f, haloPulseScale(0L), 1e-4f)
        assertEquals(1.08f, haloPulseScale(1_600L), 1e-4f)
        assertEquals(1f, haloPulseScale(3_200L), 1e-4f)
        assertEquals(haloPulseScale(800L), haloPulseScale(2_400L), 1e-4f)
        (0L..6_400L step 100L).forEach { assertTrue(haloPulseScale(it) in 0.9999f..1.0801f, "scale at $it ms") }
    }
}
