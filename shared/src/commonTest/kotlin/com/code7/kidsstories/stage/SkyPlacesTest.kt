package com.code7.kidsstories.stage

import com.code7.kidsstories.art.generated.ArtGeometry
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Task 2328: every sky place (where the stars go) keeps its star and its count badge clear of the prompt banner, in all
 * three settings. The stage is one 1180 x 820 picture at every window size, so tablet and phone share these units.
 *
 * The banner (`PromptBanner`): a pill 22 units from the top, centred, up to 590 wide; one line is 70 tall, two lines
 * 92 tall (icon 50 or text 2 x 36, plus 10 padding above and below). A few units are added for its shadow.
 */
class SkyPlacesTest {
    private val bannerLeft = ArtGeometry.STAGE_W / 2f - 590f / 2f - SHADOW
    private val bannerRight = ArtGeometry.STAGE_W / 2f + 590f / 2f + SHADOW
    private val bannerTop = 22f - SHADOW
    private val twoLineBottom = 22f + 92f + SHADOW

    /** A number badge: 64 across, centred 26 above the point 30 below the top of the drawn star (CountMoment). */
    private fun badge(
        x: Float,
        y: Float,
    ): Triple<Float, Float, Float> {
        val starTop = y - ArtGeometry.PROPS.getValue("star").h - ArtGeometry.PROP_PAD
        return Triple(x, starTop + 30f - ArtGeometry.PROP_PAD - 26f, 32f)
    }

    private fun circleHitsRect(
        c: Triple<Float, Float, Float>,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
    ): Boolean {
        val dx = c.first - max(l, min(c.first, r))
        val dy = c.second - max(t, min(c.second, b))
        return dx * dx + dy * dy < c.third * c.third
    }

    @Test
    fun everySkyPlaceHasItsStarAndBadgeOnTheStageAndClearOfTheBanner() {
        val star = ArtGeometry.PROPS.getValue("star")
        for ((setting, geo) in ArtGeometry.SETTINGS) {
            val sky = geo.zones.getValue("sky")
            assertTrue(sky.size >= 5, "$setting has ${sky.size} sky places")
            for ((i, p) in sky.withIndex()) {
                val where = "$setting sky place ${i + 1} at (${p.x}, ${p.y})"
                // Star: x centred, y at its bottom.
                val inBanner =
                    p.x + star.w / 2 > bannerLeft && p.x - star.w / 2 < bannerRight &&
                        p.y > bannerTop && p.y - star.h < twoLineBottom
                assertTrue(!inBanner, "$where: the star is under the banner")
                val b = badge(p.x, p.y)
                assertTrue(b.second - b.third >= 0f, "$where: the badge leaves the stage at the top")
                assertTrue(
                    b.first - b.third >= 0f && b.first + b.third <= ArtGeometry.STAGE_W,
                    "$where: badge off the side",
                )
                assertTrue(
                    !circleHitsRect(b, bannerLeft, bannerTop, bannerRight, twoLineBottom),
                    "$where: the badge at (${b.first}, ${b.second}) is under the banner",
                )
            }
            // Places are told apart: no two stars or badges touch.
            for (i in sky.indices) {
                for (j in i + 1 until sky.size) {
                    val dx = sky[i].x - sky[j].x
                    val dy = sky[i].y - sky[j].y
                    assertTrue(
                        dx * dx + dy * dy >= 100f * 100f,
                        "$setting sky places ${i + 1} and ${j + 1} are too close",
                    )
                }
            }
        }
    }

    private companion object {
        const val SHADOW = 8f
    }
}
