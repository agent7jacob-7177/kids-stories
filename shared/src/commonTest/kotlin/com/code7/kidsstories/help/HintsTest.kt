@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.help

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ChooseOption
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.KitFriend
import com.code7.kidsstories.content.KitStage
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Records what the auto help asks of the finger. Each call takes a little virtual time. */
private class FakeFinger : HelpFinger {
    val taps = mutableListOf<Offset>()
    val keeps = mutableListOf<Boolean>()
    val paths = mutableListOf<List<Offset>>()
    val pathMs = mutableListOf<Long>()
    val stepped = mutableListOf<Offset>()
    var hides = 0

    override suspend fun tap(
        at: Offset,
        keep: Boolean,
    ) {
        taps += at
        keeps += keep
        delay(10)
    }

    override suspend fun path(
        points: List<Offset>,
        ms: Long,
        onStep: (Offset) -> Unit,
    ) {
        paths += points
        pathMs += ms
        for (k in 1..STEPS) {
            delay(ms / STEPS)
            val p = pointAlong(points, k / STEPS.toFloat())
            stepped += p
            onStep(p)
        }
    }

    override fun hide() {
        hides++
    }

    private companion object {
        const val STEPS = 20
    }
}

class HintsTest {
    private val kit =
        Kit(
            version = "0.1",
            stage = KitStage(1180, 820),
            settings = emptyMap(),
            props = emptyMap(),
            friends =
                mapOf(
                    "pip" to KitFriend("Pip", "duckling", "Quack!", listOf("water"), listOf("public"), "she"),
                    "bo" to KitFriend("Bo", "bunny", "Thump-thump!", emptyList(), listOf("public"), "he"),
                ),
            colors = emptyList(),
            poses = listOf(Pose.HAPPY),
            helpTypes = emptyMap(),
            childPlaceholder = "{child}",
            colorPlaceholder = "{color}",
        )
    private val env = HelpEnv(kit)

    private class Rig(
        val refs: SceneRefs = SceneRefs(),
        val finger: HelpFinger = NoFinger,
    ) {
        val results = mutableListOf<HelpResult>()
        val scope = HelpScope(refs, FakeSounds(), FakeNarrator(), { results += it }, finger = finger)
    }

    private fun mushrooms(count: Int = 3): SceneRefs =
        SceneRefs().apply {
            repeat(count) { i ->
                val x = 120f + i * 240f
                put(TargetRef.Prop("mushroom", i), Rect(x, 600f, x + 58f, 662f))
            }
        }

    private val countSpec = HelpSpec.Count("mushroom", 3, "Count!", "Three!")

    /** Runs the real hint on virtual time and records every press of the finger. */
    private fun TestScope.pressesWhileHinting(
        hints: Hints,
        moment: HelpMoment,
        rig: Rig,
        forMs: Long,
    ): Int {
        hints.show(moment, rig.scope, this)
        var presses = 0
        var was = false
        var t = 0L
        while (t < forMs) {
            advanceTimeBy(5)
            runCurrent()
            t += 5
            if (hints.finger.pressed && !was) presses++
            was = hints.finger.pressed
        }
        return presses
    }

    @Test
    fun showsAGlowOnEverySpotAndTapsTheFirstOneTwiceThenHides() =
        runTest {
            val rig = Rig(mushrooms())
            val hints = Hints()
            val moment = CountMoment(countSpec, env)

            hints.show(moment, rig.scope, this)
            assertTrue(hints.shown)
            assertEquals(3, hints.spots.size)
            assertTrue(hints.spots.all { it.style == HintStyle.GLOW })

            hints.clear()
            val presses = pressesWhileHinting(hints, moment, rig, forMs = 4_000)
            assertEquals(2, presses)
            assertTrue(hints.finger.visible.not())
            // The fingertip rested on the first mushroom (centre of its bounds), not beside it.
            assertEquals(Offset(120f + 29f, 631f), hints.finger.position)
            assertTrue(hints.shown, "the glow stays until clear()")
        }

    @Test
    fun theFingerSkipsItemsAlreadyCounted() =
        runTest {
            val rig = Rig(mushrooms())
            val moment = CountMoment(countSpec, env)
            moment.onTap(TargetRef.Prop("mushroom", 0), rig.scope)
            val hints = Hints()
            hints.show(moment, rig.scope, this)
            assertEquals(listOf(true, false, false), hints.spots.map { it.done })
            advanceTimeBy(700)
            runCurrent()
            assertEquals(Offset(360f + 29f, 631f), hints.finger.position)
            hints.clear()
        }

    @Test
    fun theFingerComesInFromBelowRightAndTakesSixHundredMilliseconds() =
        runTest {
            val rig = Rig(mushrooms())
            val hints = Hints()
            hints.show(CountMoment(countSpec, env), rig.scope, this)
            runCurrent()
            assertTrue(hints.finger.visible)
            assertFalse(hints.finger.pressed)
            advanceTimeBy(599)
            runCurrent()
            assertFalse(hints.finger.pressed)
            advanceTimeBy(2)
            runCurrent()
            assertTrue(hints.finger.pressed, "presses once it has arrived")
            advanceTimeBy(170)
            runCurrent()
            assertFalse(hints.finger.pressed)
            hints.clear()
        }

    @Test
    fun clearRemovesTheGlowAndTheFingerAndStopsTheTaps() =
        runTest {
            val rig = Rig(mushrooms())
            val hints = Hints()
            hints.show(CountMoment(countSpec, env), rig.scope, this)
            advanceTimeBy(300)
            runCurrent()
            assertTrue(hints.finger.visible)

            hints.clear()
            assertFalse(hints.shown)
            assertTrue(hints.spots.isEmpty())
            assertTrue(hints.targets.isEmpty())
            assertFalse(hints.finger.visible)
            advanceTimeBy(5_000)
            runCurrent()
            assertFalse(hints.finger.visible, "the cancelled taps do not bring it back")
        }

    @Test
    fun chooseGetsRingsAndNoFinger() =
        runTest {
            val rig = Rig()
            val moment = ChooseMoment(chooseSpec, env)
            val hints = Hints()
            hints.show(moment, rig.scope, this)
            advanceTimeBy(5_000)
            runCurrent()
            assertEquals(2, hints.spots.size)
            assertTrue(hints.spots.all { it.style == HintStyle.RING })
            assertFalse(hints.finger.visible)
            assertEquals(Offset.Zero, hints.finger.position)
        }

    private val chooseSpec =
        HelpSpec.Choose(
            listOf(ChooseOption("pip", "Pip", "a"), ChooseOption("bo", "Bo", "b")),
            "Who?",
        )

    @Test
    fun defaultSpotsSizeFriendsAndPropsAsThePrototypeDoes() {
        val refs =
            SceneRefs().apply {
                put(TargetRef.Friend("pip"), Rect(500f, 500f, 700f, 700f))
                put(TargetRef.Prop("mushroom", 0), Rect(100f, 600f, 158f, 662f))
            }
        val rig = Rig(refs)
        val pip = TapMoment(HelpSpec.Tap("pip", "Tap!"), env).hintSpots(rig.scope).single()
        assertEquals(Offset(600f, 600f), pip.center)
        assertEquals(Size(200f * 0.82f, 200f * 0.86f), pip.size)
        assertEquals(HintStyle.GLOW, pip.style)

        val prop = TapMoment(HelpSpec.Tap("mushroom", "Tap!"), env).hintSpots(rig.scope).single()
        val geo = ArtGeometry.PROPS.getValue("mushroom")
        assertEquals(Size(geo.w + 34f, geo.h + 34f), prop.size)
        assertEquals(Offset(129f, 631f), prop.center)
    }

    @Test
    fun colorSpotsAreTheSwatchesWhereTheMomentLaysThemOut() {
        val spec = HelpSpec.Color("mushroom", listOf("red", "blue", "green"), "Paint!")
        val moment = ColorMoment(spec, env)
        val refs = SceneRefs().apply { put(TargetRef.Prop("mushroom", 0), Rect(400f, 500f, 458f, 562f)) }
        val spots = moment.hintSpots(Rig(refs).scope)
        assertEquals(3, spots.size)
        assertTrue(spots.all { it.style == HintStyle.RING && it.size == Size(66f, 66f) })
        // Pill centre: x of the prop, above it by half its height and 66; swatches 66 wide with 16 between.
        val propH = ArtGeometry.PROPS.getValue("mushroom").h
        val y = 531f - propH / 2f - 66f
        assertEquals(listOf(429f - 82f, 429f, 429f + 82f), spots.map { it.center.x })
        assertTrue(spots.all { it.center.y == maxOf(y, 150f) })
        assertEquals(moment.swatchCenters(Offset(429f, 531f)), spots.map { it.center })
    }

    @Test
    fun chooseSpotsAreTheCardsWhereTheMomentLaysThemOut() {
        val moment = ChooseMoment(chooseSpec, env)
        val spots = moment.hintSpots(Rig().scope)
        // Two 300 x 330 cards, 70 apart, in a row centred on the 1180-wide stage; the 90 padding sits below.
        assertEquals(listOf(1180f / 2f - 185f, 1180f / 2f + 185f), spots.map { it.center.x })
        assertTrue(spots.all { it.center.y == (820f - 420f) / 2f + 165f })
        assertTrue(spots.all { it.size == Size(300f, 330f) && it.style == HintStyle.RING })
    }

    @Test
    fun dragSpotsAreTheItemWhereItIsDrawnAndTheTarget() {
        val moment = DragMoment(HelpSpec.Drag("flower", "pip", "Give!"), env)
        val refs =
            SceneRefs().apply {
                put(TargetRef.Prop("flower", 0), Rect(100f, 600f, 154f, 674f))
                put(TargetRef.Friend("pip"), Rect(540f, 520f, 680f, 660f))
            }
        val rig = Rig(refs)
        val at = moment.hintSpots(rig.scope)
        assertEquals(2, at.size)
        assertEquals(Offset(127f, 637f), at[0].center)
        assertEquals(Offset(610f, 590f), at[1].center)

        moment.moveTo(refs, Offset(300f, 400f))
        assertEquals(Offset(300f, 400f), moment.hintSpots(rig.scope)[0].center)
        assertEquals(Offset(610f, 590f), moment.hintSpots(rig.scope)[1].center)
    }

    @Test
    fun aDragDestinationFriendGlowsOnceBehindTheFriendNotAlsoOverIt() =
        runTest {
            val refs =
                SceneRefs().apply {
                    put(TargetRef.Prop("flower", 0), Rect(100f, 600f, 154f, 674f))
                    put(TargetRef.Friend("pip"), Rect(540f, 520f, 680f, 660f))
                }
            val rig = Rig(refs)
            val hints = Hints()
            val moment = DragMoment(HelpSpec.Drag("flower", "pip", "Give!"), env)
            hints.show(moment, rig.scope, this)
            val (item, friend) = moment.hintSpots(rig.scope)
            // The friend is the drop target, not a hint target, yet friendGlow draws its ring behind it: the overlay
            // must leave that spot out, or the ring shows twice (review of task 1483).
            assertTrue(hints.isFriendSpot(friend))
            assertFalse(hints.isFriendSpot(item))
            hints.clear()
        }

    @Test
    fun countSpotsMarkTheCountedOnesDone() {
        val rig = Rig(mushrooms())
        val moment = CountMoment(countSpec, env)
        assertEquals(listOf(false, false, false), moment.hintSpots(rig.scope).map { it.done })
        moment.onTap(TargetRef.Prop("mushroom", 1), rig.scope)
        assertEquals(listOf(false, true, false), moment.hintSpots(rig.scope).map { it.done })
    }

    // ---- the finger in the auto help

    private val pipBox = Rect(500f, 500f, 700f, 700f)
    private val pipCenter = Offset(600f, 600f)

    private fun friendRefs() = SceneRefs().apply { put(TargetRef.Friend("pip"), pipBox) }

    @Test
    fun tapAndSayAutoTapTheTargetWithTheFinger() =
        runTest {
            val tap = FakeFinger()
            TapMoment(HelpSpec.Tap("pip", "Tap!"), env).auto(Rig(friendRefs(), tap).scope)
            assertEquals(listOf(pipCenter), tap.taps)

            val say = FakeFinger()
            val rig = Rig(friendRefs(), say)
            SayMoment(HelpSpec.Say("pip", "Hi!", "Say!"), env).auto(rig.scope)
            assertEquals(listOf(pipCenter), say.taps)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }

    @Test
    fun findAutoTapsTheHidingPlace() =
        runTest {
            val refs = SceneRefs().apply { put(TargetRef.Prop("mushroom", 0), Rect(100f, 600f, 158f, 662f)) }
            val finger = FakeFinger()
            val rig = Rig(refs, finger)
            FindMoment(HelpSpec.Find("pip", "mushroom", "Find!"), env).auto(rig.scope)
            assertEquals(listOf(Offset(129f, 631f)), finger.taps)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }

    @Test
    fun countAutoTapsEachItemKeepsTheHandAndHidesAtTheEnd() =
        runTest {
            val finger = FakeFinger()
            val rig = Rig(mushrooms(), finger)
            CountMoment(countSpec, env).auto(rig.scope)
            assertEquals(listOf(Offset(149f, 631f), Offset(389f, 631f), Offset(629f, 631f)), finger.taps)
            assertTrue(finger.keeps.all { it })
            assertEquals(1, finger.hides)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }

    @Test
    fun countAutoSkipsItemsAlreadyCounted() =
        runTest {
            val finger = FakeFinger()
            val rig = Rig(mushrooms(), finger)
            val moment = CountMoment(countSpec, env)
            moment.onTap(TargetRef.Prop("mushroom", 0), rig.scope)
            moment.auto(rig.scope)
            assertEquals(2, finger.taps.size)
            assertNotEquals(Offset(149f, 631f), finger.taps.first())
        }

    @Test
    fun rubAutoRubsAlongTheZigzagOverSeventeenHundredMilliseconds() =
        runTest {
            val finger = FakeFinger()
            val rig = Rig(friendRefs(), finger)
            RubMoment(HelpSpec.Rub("pip", "Rub!"), env).auto(rig.scope)
            val points = finger.paths.single()
            assertEquals(9, points.size)
            assertEquals(Offset(545f, 600f), points.first())
            assertEquals(Offset(655f, 590f), points[1])
            assertEquals(Offset(545f, 600f), points[2])
            assertEquals(1_700L, finger.pathMs.single())
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }

    @Test
    fun dragAutoCarriesTheItemAlongTheArcWithTheFinger() =
        runTest {
            val refs =
                SceneRefs().apply {
                    put(TargetRef.Prop("flower", 0), Rect(100f, 600f, 154f, 674f))
                    put(TargetRef.Friend("pip"), Rect(540f, 520f, 680f, 660f))
                }
            val finger = FakeFinger()
            val rig = Rig(refs, finger)
            val moment = DragMoment(HelpSpec.Drag("flower", "pip", "Give!"), env)
            val job = launch { moment.auto(rig.scope) }
            advanceTimeBy(650)
            runCurrent()
            assertTrue(moment.dragging)

            advanceTimeBy(1_000)
            runCurrent()
            assertTrue(job.isCompleted)
            assertEquals(
                listOf(Offset(127f, 637f), Offset((127f + 610f) / 2f, 590f - 80f), Offset(610f, 590f)),
                finger.paths.single(),
            )
            assertEquals(1_300L, finger.pathMs.single())
            assertEquals(Offset(610f, 590f), finger.stepped.last())
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
        }

    @Test
    fun colorAutoTapsTheFirstSwatchAndChooseAutoTapsTheFirstCard() =
        runTest {
            val colorFinger = FakeFinger()
            val spec = HelpSpec.Color("mushroom", listOf("red", "blue"), "Paint!")
            val color = ColorMoment(spec, env)
            val refs = SceneRefs().apply { put(TargetRef.Prop("mushroom", 0), Rect(400f, 500f, 458f, 562f)) }
            val colorRig = Rig(refs, colorFinger)
            color.auto(colorRig.scope)
            assertEquals(listOf(color.swatchCenters(Offset(429f, 531f)).first()), colorFinger.taps)
            assertEquals(listOf<HelpResult>(HelpResult.ColorPicked("red")), colorRig.results)

            val chooseFinger = FakeFinger()
            val chooseRig = Rig(finger = chooseFinger)
            val choose = ChooseMoment(chooseSpec, env)
            choose.auto(chooseRig.scope)
            assertEquals(listOf(choose.cardCenters(2).first()), chooseFinger.taps)
            assertEquals(listOf<HelpResult>(HelpResult.Chosen(0)), chooseRig.results)
        }

    @Test
    fun withoutAFingerTheAutoHelpKeepsItsOldTiming() =
        runTest {
            val rig = Rig(friendRefs())
            val job = launch { TapMoment(HelpSpec.Tap("pip", "Tap!"), env).auto(rig.scope) }
            advanceTimeBy(899)
            runCurrent()
            assertTrue(rig.results.isEmpty())
            advanceTimeBy(2)
            runCurrent()
            assertTrue(job.isCompleted)
            assertEquals(1, rig.results.size)
        }
}
