@file:OptIn(ExperimentalCoroutinesApi::class)

package com.code7.kidsstories.help

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ChooseOption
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
import kotlin.test.assertTrue

class ChooseMomentTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private val spec =
        HelpSpec.Choose(
            options =
                listOf(
                    ChooseOption("fern", "Fern the frog", "p4a"),
                    ChooseOption("tully", "Tully the turtle", "p4b"),
                ),
            prompt = "Who will help Pip cross the water?",
        )

    private suspend fun moment(chooseSpec: HelpSpec.Choose = spec): ChooseMoment =
        ChooseMoment(chooseSpec, HelpEnv(repository.kit()))

    private fun scopeWith(
        results: MutableList<HelpResult>,
        sounds: FakeSounds = FakeSounds(),
    ): HelpScope = HelpScope(SceneRefs(), sounds, FakeNarrator(), { results += it })

    @Test
    fun pickingACardPlaysYayAndFriendVoiceThenCompletesWithChosenIndex() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            backgroundScope.launch { m.pick(1, scope) }
            runCurrent()
            assertEquals(listOf(Sfx.YAY, Sfx.VOICE_TULLY), sounds.played)
            assertTrue(results.isEmpty())

            // Second pick while the picked card animates is ignored.
            backgroundScope.launch { m.pick(0, scope) }
            advanceTimeBy(1_099)
            runCurrent()
            assertTrue(results.isEmpty())

            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf<HelpResult>(HelpResult.Chosen(1)), results)
            assertEquals(listOf(Sfx.YAY, Sfx.VOICE_TULLY), sounds.played)
        }

    @Test
    fun pickingMattPlaysElfJingleVoice() =
        runTest {
            val elfSpec =
                HelpSpec.Choose(
                    options =
                        listOf(
                            ChooseOption("matt", "Matt the elf", "p4a"),
                            ChooseOption("misha", "Misha the elf", "p4b"),
                        ),
                    prompt = "Who helps first?",
                )
            val m = moment(elfSpec)
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            m.pick(0, scopeWith(results, sounds))
            assertEquals(listOf(Sfx.YAY, Sfx.VOICE_MATT), sounds.played)
            assertEquals(listOf<HelpResult>(HelpResult.Chosen(0)), results)
        }

    @Test
    fun tappingSceneIsNotConsumedAndDoesNotComplete() =
        runTest {
            val m = moment()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results)

            assertFalse(m.onTap(TargetRef.Friend("fern"), scope))
            assertFalse(m.onTap(TargetRef.Prop("lily-pad", 0), scope))
            assertFalse(m.onTap(null, scope))
            assertTrue(results.isEmpty())
        }

    @Test
    fun autoCompletesWithFirstOptionAfterDelays() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            backgroundScope.launch { m.auto(scope) }
            advanceTimeBy(MomentConst.AUTO_FINGER_MS - 1)
            runCurrent()
            assertTrue(sounds.played.isEmpty())

            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf(Sfx.YAY, Sfx.VOICE_FERN), sounds.played)
            assertTrue(results.isEmpty())

            advanceTimeBy(1_100)
            runCurrent()
            assertEquals(listOf<HelpResult>(HelpResult.Chosen(0)), results)
        }

    @Test
    fun hintTargetsIsEmpty() =
        runTest {
            val m = moment()
            assertTrue(m.hintTargets(scopeWith(mutableListOf())).isEmpty())
        }

    @Test
    fun choosingThroughHelpHostAndEngineMovesDirectlyToChosenPage() =
        runTest {
            val kit = repository.kit()
            val story = repository.story("pips-big-paddle")
            val engine = StoryEngine(story.copy(start = "p3"), "Aditi")
            val pageSpec = engine.state.value.page.help as HelpSpec.Choose
            val m = ChooseMoment(pageSpec, HelpEnv(kit))
            val host =
                HelpHost(
                    moment = m,
                    coroutines = backgroundScope,
                    refs = SceneRefs(),
                    sounds = FakeSounds(),
                    narrator = FakeNarrator(),
                    timings = HelpTimings(),
                    helpDone = { engine.helpDone(it) },
                    afterText = { engine.state.value.after },
                    isEnd = false,
                )

            host.start(engine.state.value.prompt)
            backgroundScope.launch { m.pick(1, host.scope) }
            advanceTimeBy(1_100)
            runCurrent()

            assertEquals("p4b", engine.state.value.page.id)
            assertEquals("1", engine.state.value.path)
            assertFalse(host.nextUnlocked)
        }
}
