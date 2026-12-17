package com.code7.kidsstories.help

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/** The hint glow's stacked layers follow the CSS box-shadow's Gaussian (task 1372). */
class HaloTest {
    /** The Gaussian CDF by plain numeric integration, independent of the code under test. */
    private fun cdf(x: Double): Double {
        var sum = 0.0
        var t = -8.0
        val dt = 0.001
        while (t < x) {
            sum += exp(-t * t / 2) / sqrt(2 * PI) * dt
            t += dt
        }
        return sum
    }

    private fun css(
        d: Float,
        spread: Float,
        blur: Float,
        alpha: Float,
    ): Float = (alpha * cdf(((spread - d) / (blur / 2f)).toDouble())).toFloat()

    private fun check(
        spread: Float,
        blur: Float,
        alpha: Float,
    ) {
        val layers = haloLayers(spread, blur, alpha)
        for (d in listOf(0f, 0.5f, 10f, 25f, 48f)) {
            val got = haloAlphaAt(layers, d)
            val want = css(d, spread, blur, alpha)
            assertTrue(abs(got - want) < 0.03f, "spread $spread blur $blur at $d: got $got, want $want")
        }
    }

    @Test
    fun theHintGlowMatchesTheGaussianAtTheEdgeAndFarOut() = check(14f, 34f, 0.65f)

    @Test
    fun theSwatchAndCardGlowsMatchToo() {
        check(6f, 22f, 0.8f)
        check(10f, 36f, 0.75f)
    }

    @Test
    fun theGlowIsSoftAtTheEdgeAndHasALongTail() {
        val layers = haloLayers(14f, 34f, 0.65f)
        // Not the old short strong ramp (about 0.72 at the edge, nothing past 17 units).
        assertTrue(haloAlphaAt(layers, 0f) < 0.56f)
        assertTrue(haloAlphaAt(layers, 30f) > 0.05f)
        assertTrue(haloAlphaAt(layers, 48f) in 0.005f..0.04f)
    }
}
