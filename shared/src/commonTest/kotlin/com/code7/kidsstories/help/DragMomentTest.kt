@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.help

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.KitFriend
import com.code7.kidsstories.content.KitStage
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.engine.HelpResult
import com.code7.kidsstories.engine.StoryEngine
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.TargetRef
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DragMomentTest {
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

    private class Rig(
        val spec: HelpSpec.Drag,
        bedtime: Boolean = false,
    ) {
        val refs = SceneRefs()
        val sounds = FakeSounds()
        val narrator = FakeNarrator()
        val results = mutableListOf<HelpResult>()
        val moment = DragMoment(spec, HelpEnv(kitForRig, bedtime = bedtime))
        val scope = HelpScope(refs, sounds, narrator, complete = { results += it })

        companion object {
            private val kitForRig =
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
        }
    }

    private fun dragStory(spec: HelpSpec.Drag): Story =
        Story(
            format = "0.1",
            id = "test-drag",
            title = "Test",
            pack = "public",
            mode = StoryMode.DAY,
            setting = "pond",
            theme = "kindness",
            refrain = "",
            cast = listOf("pip"),
            start = "p1",
            pages =
                listOf(
                    Page(
                        id = "p1",
                        scene =
                            Scene(
                                setting = "pond",
                                time = "day",
                                friends = listOf(FriendPlacement("pip", "middle", Pose.HAPPY)),
                                props = listOf(PropPlacement(spec.item, 1)),
                            ),
                        text = "Test page",
                        help = spec,
                        end = true,
                    ),
                ),
        )

    @Test
    fun hintTargetsReturnsOnlyTheItem() {
        val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?")
        val rig = Rig(spec)
        assertEquals(listOf<TargetRef>(TargetRef.Prop("flower", 0)), rig.moment.hintTargets(rig.scope))
    }

    @Test
    fun tapElsewhereIsNotConsumedAndDoesNotComplete() {
        val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?")
        val rig = Rig(spec)

        assertFalse(rig.moment.onTap(TargetRef.Friend("pip"), rig.scope))
        assertFalse(rig.moment.onTap(TargetRef.Prop("stone", 0), rig.scope))
        assertFalse(rig.moment.onTap(null, rig.scope))
        assertTrue(rig.results.isEmpty())
    }

    @Test
    fun tapOnItemIsConsumedWithoutCompleting() {
        val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?")
        val rig = Rig(spec)

        assertTrue(rig.moment.onTap(TargetRef.Prop("flower", 0), rig.scope))
        assertTrue(rig.results.isEmpty())
    }

    @Test
    fun dropNearTargetCompletesWithDoneAndEngineRecordsAttachedItem() {
        val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?", "So pretty!")
        val engine = StoryEngine(dragStory(spec), "Aditi")
        val refs = SceneRefs()
        val sounds = FakeSounds()
        val results = mutableListOf<HelpResult>()
        val moment = DragMoment(spec, HelpEnv(kit))
        val scope =
            HelpScope(
                refs = refs,
                sounds = sounds,
                narrator = FakeNarrator(),
                complete = {
                    results += it
                    engine.helpDone(it)
                },
            )
        refs.put(TargetRef.Prop("flower", 0), Rect(100f, 600f, 154f, 674f))
        refs.put(TargetRef.Friend("pip"), Rect(540f, 520f, 680f, 660f))

        moment.startDrag(scope)
        assertTrue(moment.dragging)
        moment.moveTo(refs, Offset(600f, 590f))
        assertTrue(moment.drop(scope))

        assertFalse(moment.dragging)
        assertEquals(listOf<HelpResult>(HelpResult.Done), results)
        assertEquals(listOf(Sfx.POP, Sfx.SPARKLE), sounds.played)
        assertEquals(listOf("flower"), engine.state.value.memory.attached["pip"])
    }

    @Test
    fun dropElsewhereDoesNotCompleteAndResetsHome() {
        val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?")
        val rig = Rig(spec)
        rig.refs.put(TargetRef.Prop("flower", 0), Rect(100f, 600f, 154f, 674f))
        rig.refs.put(TargetRef.Friend("pip"), Rect(700f, 500f, 840f, 640f))

        rig.moment.startDrag(rig.scope)
        rig.moment.moveTo(rig.refs, Offset(300f, 300f))
        assertFalse(rig.moment.drop(rig.scope))

        assertFalse(rig.moment.dragging)
        assertEquals(Offset.Zero, rig.moment.offsetFromHome)
        assertTrue(rig.results.isEmpty())
        assertEquals(listOf(Sfx.POP), rig.sounds.played)
    }

    @Test
    fun dropCarrotNearSnowmanPlaysBoingAndAttachesToSnowman() {
        val spec = HelpSpec.Drag("carrot", "snowman", "Can you give the snow friend a carrot nose?", "Boop!")
        val engine = StoryEngine(dragStory(spec), "Aditi")
        val refs = SceneRefs()
        val sounds = FakeSounds()
        val moment = DragMoment(spec, HelpEnv(kit))
        val scope =
            HelpScope(
                refs = refs,
                sounds = sounds,
                narrator = FakeNarrator(),
                complete = { engine.helpDone(it) },
            )
        refs.put(TargetRef.Prop("carrot", 0), Rect(120f, 610f, 184f, 650f))
        refs.put(TargetRef.Prop("snowman", 0), Rect(460f, 390f, 596f, 612f))

        moment.startDrag(scope)
        moment.moveTo(refs, Offset(528f, 500f))
        assertTrue(moment.drop(scope))

        assertEquals(listOf(Sfx.POP, Sfx.BOING), sounds.played)
        assertEquals(listOf("carrot"), engine.state.value.memory.attached["snowman"])
    }

    @Test
    fun dropFoodNearFriendPlaysCrunchAndBlanketPlaysPurr() {
        val foodRig = Rig(HelpSpec.Drag("apple", "pip", "Give Pip an apple!"))
        foodRig.refs.put(TargetRef.Prop("apple", 0), Rect(100f, 200f, 140f, 246f))
        foodRig.refs.put(TargetRef.Friend("pip"), Rect(540f, 520f, 680f, 660f))
        foodRig.moment.startDrag(foodRig.scope)
        foodRig.moment.moveTo(foodRig.refs, Offset(610f, 590f))
        assertTrue(foodRig.moment.drop(foodRig.scope))
        assertEquals(listOf(Sfx.POP, Sfx.CRUNCH), foodRig.sounds.played)

        val blanketRig = Rig(HelpSpec.Drag("blanket", "bo", "Tuck Bo in!"), bedtime = true)
        blanketRig.refs.put(TargetRef.Prop("blanket", 0), Rect(100f, 500f, 276f, 570f))
        blanketRig.refs.put(TargetRef.Friend("bo"), Rect(500f, 490f, 640f, 630f))
        blanketRig.moment.startDrag(blanketRig.scope)
        blanketRig.moment.moveTo(blanketRig.refs, Offset(570f, 560f))
        assertTrue(blanketRig.moment.drop(blanketRig.scope))
        assertEquals(listOf(Sfx.POP, Sfx.PURR), blanketRig.sounds.played)
    }

    @Test
    fun autoGlidesToTargetAndCompletes() =
        runTest {
            val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?")
            val rig = Rig(spec)
            rig.refs.put(TargetRef.Prop("flower", 0), Rect(100f, 600f, 154f, 674f))
            rig.refs.put(TargetRef.Friend("pip"), Rect(540f, 520f, 680f, 660f))

            val job = launch { rig.moment.auto(rig.scope) }
            advanceTimeBy(650)
            runCurrent()
            assertTrue(rig.moment.dragging)
            assertTrue(rig.results.isEmpty())

            advanceTimeBy(700)
            runCurrent()
            assertTrue(job.isCompleted)
            assertFalse(rig.moment.dragging)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
            assertEquals(listOf(Sfx.SPARKLE), rig.sounds.played)
        }

    @Test
    fun autoCompletesEvenWithoutBounds() =
        runTest {
            val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?")
            val rig = Rig(spec)

            rig.moment.auto(rig.scope)
            assertEquals(listOf<HelpResult>(HelpResult.Done), rig.results)
            assertEquals(listOf(Sfx.SPARKLE), rig.sounds.played)
        }

    @Test
    fun theSceneHidesItsCopyOnlyWhileTheItemIsCarriedOrGivenAway() {
        val spec = HelpSpec.Drag("flower", "pip", "Can you give Pip a flower?")
        val rig = Rig(spec)
        val item = TargetRef.Prop("flower", 0)
        rig.refs.put(item, Rect(100f, 600f, 154f, 674f))
        rig.refs.put(TargetRef.Friend("pip"), Rect(540f, 520f, 680f, 660f))

        // At rest the scene draws its own copy (with its ground shadow) under the overlay's.
        assertTrue(rig.moment.hiddenProps.isEmpty())
        // Pressed and carried: only the overlay's copy, or a second flower stays at home.
        rig.moment.startDrag(rig.scope)
        assertEquals(setOf(item), rig.moment.hiddenProps)
        rig.moment.moveTo(rig.refs, Offset(300f, 300f))
        assertEquals(setOf(item), rig.moment.hiddenProps)
        // Dropped far away: it snaps home and the scene's copy shows again.
        assertFalse(rig.moment.drop(rig.scope))
        assertTrue(rig.moment.hiddenProps.isEmpty())
        // Given to Pip: the scene's copy stays hidden for the rest of the page.
        rig.moment.startDrag(rig.scope)
        rig.moment.moveTo(rig.refs, Offset(600f, 590f))
        assertTrue(rig.moment.drop(rig.scope))
        assertEquals(setOf(item), rig.moment.hiddenProps)
    }
}
