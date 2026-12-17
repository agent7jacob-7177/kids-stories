package com.code7.kidsstories.stage

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.art.generated.Pt
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Scene
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PeekRevealTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private fun assertNear(
        expected: Float,
        actual: Float,
    ) = assertTrue(kotlin.math.abs(expected - actual) < 0.01f, "expected $expected, was $actual")

    @Test
    fun arcStartsAtTheHidingPlaceClimbsToTheApexAndLandsOnTheSpot() {
        val from = Pt(300f, 640f)
        val to = Pt(600f, 646f)
        val start = RevealArc.at(from, to, 0f)
        assertNear(300f, start.x)
        assertNear(640f, start.y)
        // Halfway through (ease-in-out is symmetric): the middle of x, 110 above the higher of the two ends.
        val apex = RevealArc.at(from, to, 0.5f)
        assertNear(450f, apex.x)
        assertNear(640f - 110f, apex.y)
        val end = RevealArc.at(from, to, 1f)
        assertNear(600f, end.x)
        assertNear(646f, end.y)
    }

    @Test
    fun arcApexIsAboveTheHigherEndWhenTheSpotIsHigher() {
        val apex = RevealArc.at(Pt(300f, 640f), Pt(900f, 548f), 0.5f)
        assertNear(548f - 110f, apex.y)
    }

    @Test
    fun peekAtRestSitsThirtyFourUnitsLowAndRisesSixteenWhenAnimated() {
        assertEquals(34f, PeekMotion.offsetY(1400, animate = false))
        assertEquals(0f, PeekMotion.lift(0))
        assertEquals(0f, PeekMotion.lift(1_600)) // 57% of the cycle: still down
        assertNear(16f, PeekMotion.lift(2_100)) // 75%: the top
        assertEquals(0f, PeekMotion.lift(2_800))
        assertNear(18f, PeekMotion.offsetY(2_100, animate = true))
    }

    private suspend fun hiddenScene(): Scene {
        val story = repository.story("pips-big-paddle")
        return story.pages.map { it.scene }.first { s -> s.friends.any { it.spot == "hidden" } }
    }

    @Test
    fun aHiddenFriendPeeksBehindItsPropUntilRevealed() =
        runTest {
            val scene = hiddenScene()
            val hidden = scene.friends.first { it.spot == "hidden" }.who
            val before = layoutScene(scene)
            assertTrue(before.friends.none { it.id == hidden })
            val peek = before.peeking.single()
            assertEquals(hidden, peek.friend.id)
            assertEquals("log", peek.behind?.kind)
            val behind = checkNotNull(peek.behind)
            assertNear(behind.x + 10f, peek.friend.x)
            assertNear(behind.y - 2f, peek.friend.y)
        }

    @Test
    fun aRevealedFriendLeavesTheHidingPlaceByArc() =
        runTest {
            val scene = hiddenScene()
            val hidden = scene.friends.first { it.spot == "hidden" }.who
            val after = layoutScene(scene, setOf(hidden))
            assertTrue(after.peeking.isEmpty())
            val out = after.friends.first { it.id == hidden }
            val from = assertNotNull(out.arcFrom)
            val prop = after.props.first { it.kind == "log" }
            assertNear(prop.x + 10f, from.x)
            assertNull(after.friends.first { it.id != hidden }.arcFrom)
        }
}
