package com.code7.kidsstories.engine

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Story
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LanternDimTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private suspend fun story(id: String): Story = repository.story(id)

    private fun advanceTo(
        engine: StoryEngine,
        id: String,
    ): StoryEngine {
        while (engine.state.value.page.id != id) {
            val s = engine.state.value
            val help = s.page.help
            if (help is HelpSpec.Choose) {
                engine.choose(0)
            } else {
                engine.helpDone(
                    if (help is HelpSpec.Color) HelpResult.ColorPicked(help.options.first()) else HelpResult.Done,
                )
                engine.next()
            }
        }
        return engine
    }

    @Test
    fun tapHelpOnLanternDimsItAndPersistsOnNextPage() =
        runTest {
            val engine = advanceTo(StoryEngine(story("goodnight-bo"), "Aditi"), "p5")
            val help = engine.state.value.page.help as HelpSpec.Tap
            assertEquals("lantern", help.target)
            assertFalse(engine.state.value.memory.lanternDim)

            engine.helpDone()
            assertTrue(engine.state.value.memory.lanternDim)

            // Repeated helpDone on the same page is ignored, so it does not toggle back.
            engine.helpDone()
            assertTrue(engine.state.value.memory.lanternDim)

            engine.next()
            assertEquals("p6", engine.state.value.page.id)
            assertTrue(engine.state.value.memory.lanternDim)

            // A tap help on another target does not change lanternDim.
            advanceTo(engine, "p8a")
            val endHelp = engine.state.value.page.help as HelpSpec.Tap
            assertEquals("bo", endHelp.target)
            engine.helpDone()
            assertTrue(engine.state.value.memory.lanternDim)

            engine.restart()
            assertFalse(engine.state.value.memory.lanternDim)
        }

    @Test
    fun tapHelpOnNonLanternTargetDoesNotSetLanternDim() =
        runTest {
            val pip = StoryEngine(story("pips-big-paddle"), "Aditi")
            advanceTo(pip, "p2")
            val pipHelp = pip.state.value.page.help as HelpSpec.Tap
            assertEquals("pip", pipHelp.target)
            pip.helpDone()
            assertFalse(pip.state.value.memory.lanternDim)

            val bo = StoryEngine(story("goodnight-bo").copy(start = "p8a"), "Aditi")
            val boHelp = bo.state.value.page.help as HelpSpec.Tap
            assertEquals("bo", boHelp.target)
            bo.helpDone()
            assertFalse(bo.state.value.memory.lanternDim)
        }
}
