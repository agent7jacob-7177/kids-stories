package com.code7.kidsstories.stage

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.art.generated.Pt
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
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
    fun peekRisesSixteenFromItsRestWhenAnimated() {
        assertEquals(0f, PeekMotion.offsetY(1400, animate = false))
        assertEquals(0f, PeekMotion.lift(0))
        assertEquals(0f, PeekMotion.lift(1_600)) // 57% of the cycle: still down
        assertNear(16f, PeekMotion.lift(2_100)) // 75%: the top
        assertEquals(0f, PeekMotion.lift(2_800))
        assertNear(-16f, PeekMotion.offsetY(2_100, animate = true))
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
            assertEquals(
                behind.y -
                    ArtGeometry.PROPS
                        .getValue("log")
                        .peek!!
                        .floor,
                peek.clipY,
            )
        }

    @Test
    fun everyFriendPeeksByItsEyesOverEveryHidingPropsEdge() {
        val hiding = ArtGeometry.PROPS.filterValues { it.peek != null }
        assertEquals(HIDE_KINDS, hiding.keys)
        for ((kind, prop) in hiding) {
            for ((who, friend) in ArtGeometry.FRIENDS) {
                val layout =
                    layoutScene(
                        Scene(
                            setting = "forest",
                            time = "day",
                            props = listOf(PropPlacement(kind)),
                            friends = listOf(FriendPlacement(who, "hidden", Pose.HAPPY)),
                        ),
                    )
                val peeking = layout.peeking.single()
                val at = layout.props.single()
                val k = friend.scale * ArtGeometry.FRIEND_BOX_W / ArtGeometry.FRIEND_VIEW_BOX[2]
                val eyeY = peeking.friend.y + friend.eye.y * k
                val edge = at.y - prop.peek!!.edge
                assertNear(edge + PeekMotion.SINK, eyeY) // at rest: just under the edge
                assertTrue(eyeY - PeekMotion.RISE < edge, "$who behind $kind: the eyes must come up over it")
                assertTrue(assertNotNull(peeking.clipY) <= at.y)
            }
        }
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
            // The arc starts where the friend was seen.
            val seen = layoutScene(scene).peeking.single().friend
            assertEquals(Pt(seen.x, seen.y), from)
            assertEquals("log", prop.kind)
            assertNull(after.friends.first { it.id != hidden }.arcFrom)
        }
}
