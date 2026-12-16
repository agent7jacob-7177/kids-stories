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
import kotlin.test.assertTrue

class ColorMomentTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private val spec =
        HelpSpec.Color(
            target = "flower",
            options = listOf("red", "yellow", "blue"),
            prompt = "Can you pick a colour for the flower?",
            after = "A {color} flower for Pip! She loves it.",
        )

    private suspend fun moment(): ColorMoment = ColorMoment(spec, HelpEnv(repository.kit()))

    private fun scopeWith(
        results: MutableList<HelpResult>,
        sounds: FakeSounds = FakeSounds(),
        refs: SceneRefs = SceneRefs().apply { put(TargetRef.Prop("flower", 0), Rect(440f, 570f, 494f, 644f)) },
    ): HelpScope = HelpScope(refs, sounds, FakeNarrator(), { results += it })

    @Test
    fun tappingASwatchCompletesWithRawKitColorIdAndPlaysSparkle() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            m.pick("blue", scope)
            assertEquals(listOf<HelpResult>(HelpResult.ColorPicked("blue")), results)
            assertEquals(listOf(Sfx.SPARKLE), sounds.played)

            // A second pick or a colour outside options is ignored.
            m.pick("red", scope)
            assertEquals(1, results.size)
        }

    @Test
    fun tappingOutsideSwatchesOnSceneIsNotConsumedAndDoesNotComplete() =
        runTest {
            val m = moment()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results)

            assertFalse(m.onTap(TargetRef.Prop("flower", 0), scope))
            assertFalse(m.onTap(TargetRef.Friend("pip"), scope))
            assertFalse(m.onTap(null, scope))
            assertTrue(results.isEmpty())
        }

    @Test
    fun autoCompletesWithFirstOptionAfterAutoFingerDelay() =
        runTest {
            val m = moment()
            val sounds = FakeSounds()
            val results = mutableListOf<HelpResult>()
            val scope = scopeWith(results, sounds)

            backgroundScope.launch { m.auto(scope) }
            advanceTimeBy(MomentConst.AUTO_FINGER_MS - 1)
            runCurrent()
            assertTrue(results.isEmpty())

            advanceTimeBy(1)
            runCurrent()
            assertEquals(listOf<HelpResult>(HelpResult.ColorPicked("red")), results)
            assertEquals(listOf(Sfx.SPARKLE), sounds.played)
        }

    @Test
    fun hintTargetsReturnsTheTargetProp() =
        runTest {
            val m = moment()
            val scope = scopeWith(mutableListOf())
            assertEquals(listOf<TargetRef>(TargetRef.Prop("flower", 0)), m.hintTargets(scope))
        }

    @Test
    fun pickingAColorUpdatesEngineMemoryAndFillsColorPlaceholderWithRawId() =
        runTest {
            val kit = repository.kit()
            val story = repository.story("pips-big-paddle")
            val engine = StoryEngine(story.copy(start = "p7b"), "Aditi")
            val pageSpec = engine.state.value.page.help as HelpSpec.Color
            val m = ColorMoment(pageSpec, HelpEnv(kit))
            val refs = SceneRefs().apply { put(TargetRef.Prop("flower", 0), Rect(440f, 570f, 494f, 644f)) }
            val host =
                HelpHost(
                    moment = m,
                    coroutines = backgroundScope,
                    refs = refs,
                    sounds = FakeSounds(),
                    narrator = FakeNarrator(),
                    timings = HelpTimings(),
                    helpDone = { engine.helpDone(it) },
                    afterText = { engine.state.value.after },
                    isEnd = false,
                )

            host.start(engine.state.value.prompt)
            m.pick("yellow", host.scope)
            runCurrent()

            assertEquals("yellow", engine.state.value.memory.colors["flower"])
            assertEquals(BannerState("A yellow flower for Pip! She loves it.", BannerMode.AFTER), host.banner)
        }
}
