@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.help

import androidx.compose.ui.geometry.Rect
import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CountMomentTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private val mushroomSpec =
        HelpSpec.Count(
            kind = "mushroom",
            n = 3,
            prompt = "Can you count the mushrooms?",
            after = "One, two, three soft mushrooms.",
        )

    private suspend fun moment(spec: HelpSpec.Count = mushroomSpec): CountMoment =
        CountMoment(spec, HelpEnv(repository.kit()))

    private fun refsWith(
        kind: String,
        count: Int,
    ): SceneRefs =
        SceneRefs().apply {
            repeat(count) { i ->
                val x = 120f + i * 240f
                put(TargetRef.Prop(kind, i), Rect(x, 600f, x + 58f, 662f))
            }
        }

    private fun scopeWith(
        results: MutableList<HelpResult>,
        sounds: FakeSounds = FakeSounds(),
        refs: SceneRefs = refsWith("mushroom", 3),
    ): HelpScope = HelpScope(refs, sounds, FakeNarrator(), { results += it })

    @Test
    fun tappingAllTargetsInAnyOrderCountsEachAndCompletesOnlyAfterTheLast() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            assertTrue(m.onTap(TargetRef.Prop("mushroom", 2), scope))
            assertEquals(1, m.numberFor(2))
            assertTrue(results.isEmpty())
            assertEquals(listOf(Sfx.CHIME_1, Sfx.BOING), sounds.played)

            assertTrue(m.onTap(TargetRef.Prop("mushroom", 0), scope))
            assertEquals(2, m.numberFor(0))
            assertTrue(results.isEmpty())
            assertEquals(listOf(Sfx.CHIME_1, Sfx.BOING, Sfx.CHIME_2, Sfx.BOING), sounds.played)

            assertTrue(m.onTap(TargetRef.Prop("mushroom", 1), scope))
            assertEquals(3, m.numberFor(1))
            assertEquals(listOf<HelpResult>(HelpResult.Done), results)
            assertEquals(
                listOf(Sfx.CHIME_1, Sfx.BOING, Sfx.CHIME_2, Sfx.BOING, Sfx.CHIME_3, Sfx.BOING),
                sounds.played,
            )
        }

    @Test
    fun tappingElsewhereIsNotConsumedAndDoesNotComplete() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            assertFalse(m.onTap(TargetRef.Prop("flower", 0), scope))
            assertFalse(m.onTap(TargetRef.Friend("bo"), scope))
            assertFalse(m.onTap(null, scope))
            assertFalse(m.onTap(TargetRef.Prop("mushroom", 3), scope))
            assertTrue(results.isEmpty())
            assertTrue(sounds.played.isEmpty())
        }

    @Test
    fun tappingAnAlreadyCountedItemDoesNotCountTwice() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            assertTrue(m.onTap(TargetRef.Prop("mushroom", 0), scope))
            assertEquals(1, m.numberFor(0))
            assertEquals(2, sounds.played.size)

            // Tapping the same item again is consumed, keeps its number, plays no extra sound, and does not advance.
            assertTrue(m.onTap(TargetRef.Prop("mushroom", 0), scope))
            assertTrue(m.onTap(TargetRef.Prop("mushroom", 0), scope))
            assertEquals(1, m.numberFor(0))
            assertNull(m.numberFor(1))
            assertNull(m.numberFor(2))
            assertEquals(2, sounds.played.size)
            assertTrue(results.isEmpty())

            assertTrue(m.onTap(TargetRef.Prop("mushroom", 1), scope))
            assertEquals(2, m.numberFor(1))
            assertTrue(results.isEmpty())

            assertTrue(m.onTap(TargetRef.Prop("mushroom", 2), scope))
            assertEquals(3, m.numberFor(2))
            assertEquals(listOf<HelpResult>(HelpResult.Done), results)
        }

    @Test
    fun autoCountsAllItemsInOrderAndCompletes() =
        runTest {
            val lilySpec =
                HelpSpec.Count(
                    kind = "lily-pad",
                    n = 3,
                    prompt = "Can you count the green lily pads?",
                    after = "One, two, three! Three green pads float on the water.",
                )
            val m = moment(lilySpec)
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds, refsWith("lily-pad", 3))

            backgroundScope.launch { m.auto(scope) }

            // First item at AUTO_FINGER_MS (900 ms)
            advanceTimeBy(MomentConst.AUTO_FINGER_MS - 1)
            runCurrent()
            assertNull(m.numberFor(0))

            advanceTimeBy(1)
            runCurrent()
            assertEquals(1, m.numberFor(0))
            assertNull(m.numberFor(1))
            assertTrue(results.isEmpty())
            assertEquals(listOf(Sfx.CHIME_1, Sfx.SPLASH), sounds.played)

            // Second item after 250 ms gap + 900 ms finger travel
            advanceTimeBy(250 + MomentConst.AUTO_FINGER_MS - 1)
            runCurrent()
            assertNull(m.numberFor(1))

            advanceTimeBy(1)
            runCurrent()
            assertEquals(2, m.numberFor(1))
            assertNull(m.numberFor(2))
            assertTrue(results.isEmpty())

            // Third item after 250 ms gap + 900 ms finger travel
            advanceTimeBy(250 + MomentConst.AUTO_FINGER_MS)
            runCurrent()
            assertEquals(3, m.numberFor(2))
            assertEquals(listOf<HelpResult>(HelpResult.Done), results)
            assertEquals(
                listOf(Sfx.CHIME_1, Sfx.SPLASH, Sfx.CHIME_2, Sfx.SPLASH, Sfx.CHIME_3, Sfx.SPLASH),
                sounds.played,
            )
        }

    @Test
    fun autoSkipsItemsAlreadyCountedByTheChild() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            assertTrue(m.onTap(TargetRef.Prop("mushroom", 0), scope))
            assertEquals(1, m.numberFor(0))

            backgroundScope.launch { m.auto(scope) }
            advanceTimeBy(MomentConst.AUTO_FINGER_MS)
            runCurrent()
            assertEquals(2, m.numberFor(1))
            assertTrue(results.isEmpty())

            advanceTimeBy(250 + MomentConst.AUTO_FINGER_MS)
            runCurrent()
            assertEquals(3, m.numberFor(2))
            assertEquals(listOf<HelpResult>(HelpResult.Done), results)
        }

    @Test
    fun hintTargetsListsAllPropsOfKindInOrderEvenBeforeRefsAreLaidOut() =
        runTest {
            val m = moment()
            val emptyScope = scopeWith(mutableListOf(), refs = SceneRefs())
            assertEquals(
                listOf<TargetRef>(
                    TargetRef.Prop("mushroom", 0),
                    TargetRef.Prop("mushroom", 1),
                    TargetRef.Prop("mushroom", 2),
                ),
                m.hintTargets(emptyScope),
            )

            val populatedScope = scopeWith(mutableListOf(), refs = refsWith("mushroom", 3))
            assertEquals(
                listOf<TargetRef>(
                    TargetRef.Prop("mushroom", 0),
                    TargetRef.Prop("mushroom", 1),
                    TargetRef.Prop("mushroom", 2),
                ),
                m.hintTargets(populatedScope),
            )
        }

    @Test
    fun completingCountMomentThroughHelpHostShowsAndSaysAfterLine() =
        runTest {
            val kit = repository.kit()
            val story = repository.story("goodnight-bo")
            val engine = StoryEngine(story.copy(start = "p1"), "Aditi")
            val pageSpec = engine.state.value.page.help as HelpSpec.Count
            val m = CountMoment(pageSpec, HelpEnv(kit))
            val narrator = FakeNarrator()
            val host =
                HelpHost(
                    moment = m,
                    coroutines = backgroundScope,
                    refs = refsWith("mushroom", 3),
                    sounds = FakeSounds(),
                    narrator = narrator,
                    timings = HelpTimings(),
                    helpDone = { engine.helpDone(it) },
                    afterText = { engine.state.value.after },
                    isEnd = false,
                )

            host.start(engine.state.value.prompt)
            runCurrent()
            assertEquals(BannerState("Can you count the mushrooms?", BannerMode.PROMPT), host.banner)

            assertTrue(host.onSceneTap(TargetRef.Prop("mushroom", 0)))
            assertTrue(host.onSceneTap(TargetRef.Prop("mushroom", 1)))
            assertFalse(host.done)

            assertTrue(host.onSceneTap(TargetRef.Prop("mushroom", 2)))
            runCurrent()

            assertTrue(host.done)
            assertEquals(BannerState("One, two, three soft mushrooms.", BannerMode.AFTER), host.banner)
            assertEquals(listOf("Can you count the mushrooms?", "One, two, three soft mushrooms."), narrator.said)
        }
}
