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

class StoryEngineTest : PlatformTestBase() {
    private val repository = ContentRepository()

    private suspend fun story(id: String): Story = repository.story(id)

    /** Plays [sig] page by page and returns the page ids seen, ending on the end page after its help. */
    private fun walk(
        engine: StoryEngine,
        sig: String,
    ): List<String> {
        val seen = mutableListOf<String>()
        var choices = sig
        var finished = false
        while (!finished) {
            val s = engine.state.value
            seen += s.page.id
            val help = s.page.help
            engine.helpDone(
                if (help is HelpSpec.Color) HelpResult.ColorPicked(help.options.first()) else HelpResult.Done,
            )
            if (help is HelpSpec.Choose) {
                engine.choose(choices.first().digitToInt())
                choices = choices.drop(1)
            } else if (s.page.end) {
                finished = true
            } else {
                engine.next()
            }
        }
        return seen
    }

    /** Plays the first choice at every choose page until [id] is shown. */
    private fun advanceTo(
        engine: StoryEngine,
        id: String,
    ): StoryEngine {
        while (engine.state.value.page.id != id) {
            if (engine.state.value.page.help is HelpSpec.Choose) {
                engine.choose(0)
            } else {
                engine.helpDone()
                engine.next()
            }
        }
        return engine
    }

    private val expected: Map<String, Map<String, String>> =
        mapOf(
            "goodnight-bo" to
                mapOf(
                    "00" to "p1 p2 p3 p4a p5 p6 p7 p8a",
                    "01" to "p1 p2 p3 p4a p5 p6 p7 p8b",
                    "10" to "p1 p2 p3 p4b p5 p6 p7 p8a",
                    "11" to "p1 p2 p3 p4b p5 p6 p7 p8b",
                ),
            "pips-big-paddle" to
                mapOf(
                    "00" to "p1 p2 p3 p4a p5 p6 p7a p8a",
                    "01" to "p1 p2 p3 p4a p5 p6 p7b p8b",
                    "10" to "p1 p2 p3 p4b p5 p6 p7a p8a",
                    "11" to "p1 p2 p3 p4b p5 p6 p7b p8b",
                ),
            "the-snowy-surprise" to
                mapOf(
                    "00" to "p1 p2 p3 p4a p5 p6 p6b p7 p8a p9a",
                    "01" to "p1 p2 p3 p4a p5 p6 p6b p7 p8b p9b",
                    "10" to "p1 p2 p3 p4b p5 p6 p6b p7 p8a p9a",
                    "11" to "p1 p2 p3 p4b p5 p6 p6b p7 p8b p9b",
                ),
        )

    @Test
    fun allPathsOfEveryStoryAreTheFourChoiceCombinations() =
        runTest {
            for (id in expected.keys) {
                assertEquals(listOf("00", "01", "10", "11"), allPaths(story(id)), id)
            }
        }

    @Test
    fun walkingEveryPathGivesTheExpectedPages() =
        runTest {
            for ((id, byPath) in expected) {
                for ((sig, pages) in byPath) {
                    val engine = StoryEngine(story(id), "Aditi")
                    assertEquals(pages.split(" "), walk(engine, sig), "$id $sig")
                    assertEquals(sig, engine.state.value.path, "$id $sig path")
                    assertEquals(pages.split(" ").size, engine.state.value.pageNumber, "$id $sig number")
                    assertTrue(engine.state.value.ended, "$id $sig ended")
                }
            }
        }

    @Test
    fun startsOnPageOneWithNothingDone() =
        runTest {
            val s = StoryEngine(story("the-snowy-surprise"), "Aditi").state.value
            assertEquals("p1", s.page.id)
            assertEquals(1, s.pageNumber)
            assertEquals("", s.path)
            assertFalse(s.helpDone)
            assertFalse(s.nextAvailable)
            assertFalse(s.ended)
            assertEquals(StoryMemory(), s.memory)
        }

    @Test
    fun nextIsRefusedBeforeHelpDone() =
        runTest {
            val engine = StoryEngine(story("the-snowy-surprise"), "Aditi")
            engine.next()
            assertEquals("p1", engine.state.value.page.id)
            assertFalse(engine.state.value.nextAvailable)
            engine.helpDone()
            assertTrue(engine.state.value.nextAvailable)
            engine.next()
            assertEquals("p2", engine.state.value.page.id)
            assertEquals(2, engine.state.value.pageNumber)
            assertFalse(engine.state.value.nextAvailable)
            engine.next()
            assertEquals("p2", engine.state.value.page.id)
        }

    @Test
    fun chooseIsIgnoredOnANonChoosePage() =
        runTest {
            val engine = StoryEngine(story("the-snowy-surprise"), "Aditi")
            engine.helpDone()
            engine.choose(0)
            assertEquals("p1", engine.state.value.page.id)
            assertEquals("", engine.state.value.path)
        }

    @Test
    fun chooseIgnoresAnIndexOutOfRangeAndGoesToTheOption() =
        runTest {
            val engine = StoryEngine(story("the-snowy-surprise"), "Aditi")
            repeat(2) {
                engine.helpDone()
                engine.next()
            }
            assertEquals("p3", engine.state.value.page.id)
            engine.choose(2)
            engine.choose(-1)
            assertEquals("p3", engine.state.value.page.id)
            assertEquals("", engine.state.value.path)
            engine.choose(1)
            assertEquals("p4b", engine.state.value.page.id)
            assertEquals("1", engine.state.value.path)
            assertEquals(4, engine.state.value.pageNumber)
        }

    @Test
    fun endedOnlyAfterTheEndPagesHelp() =
        runTest {
            val engine = StoryEngine(story("goodnight-bo"), "Aditi")
            val seen = mutableListOf<Boolean>()
            while (!engine.state.value.page.end) {
                seen += engine.state.value.ended
                val s = engine.state.value
                if (s.page.help is HelpSpec.Choose) {
                    engine.choose(0)
                } else {
                    engine.helpDone(
                        (s.page.help as? HelpSpec.Color)?.let { HelpResult.ColorPicked(it.options[0]) }
                            ?: HelpResult.Done,
                    )
                    engine.next()
                }
            }
            assertTrue(seen.none { it })
            assertFalse(engine.state.value.ended)
            engine.next()
            assertFalse(engine.state.value.ended)
            engine.helpDone()
            assertTrue(engine.state.value.ended)
            assertFalse(engine.state.value.nextAvailable)
        }

    @Test
    fun fillInsUseTheChildNameOrFriend() =
        runTest {
            val s = story("the-snowy-surprise")
            val text = "Matt and Misha are building a snow friend for %s. A special surprise, just for you!"
            assertEquals(text.replace("%s", "Aditi"), StoryEngine(s, "Aditi").state.value.text)
            for (name in listOf(null, "", "   ")) {
                assertEquals(text.replace("%s", "friend"), StoryEngine(s, name).state.value.text, "name=$name")
            }
            assertEquals(
                "Now the scarf. Which color would Aditi like?",
                advanceTo(StoryEngine(s, "Aditi"), "p6").state.value.text,
            )
            assertEquals(
                "Now the scarf. Which color would friend like?",
                advanceTo(StoryEngine(s, null), "p6").state.value.text,
            )
        }

    @Test
    fun fillInsApplyToTextPromptAndAfter() {
        assertEquals("Hi Mia! Hi Mia", fillIns("Hi {child}! Hi {child}", "Mia", null))
        assertEquals("Hi friend", fillIns("Hi {child}", null, null))
        assertEquals("Hi friend", fillIns("Hi {child}", "  ", null))
        assertEquals("A red scarf", fillIns("A {color} scarf", null, "red"))
        assertEquals("A  scarf", fillIns("A {color} scarf", null, null))
    }

    @Test
    fun aColourPickShowsInAfterAndInMemoryOnLaterPages() =
        runTest {
            val engine = advanceTo(StoryEngine(story("the-snowy-surprise"), "Aditi"), "p6")
            val colorHelp = engine.state.value.page.help as HelpSpec.Color
            assertEquals("scarf", colorHelp.target)
            assertEquals("A  scarf, warm and cozy!", engine.state.value.after)
            engine.helpDone(HelpResult.ColorPicked("blue"))
            assertEquals("A blue scarf, warm and cozy!", engine.state.value.after)
            assertEquals("blue", engine.state.value.memory.colors["scarf"])
            engine.next()
            assertEquals("p6b", engine.state.value.page.id)
            assertEquals("blue", engine.state.value.memory.colors["scarf"])
            engine.helpDone()
            engine.next()
            assertEquals("p7", engine.state.value.page.id)
            assertEquals("blue", engine.state.value.memory.colors["scarf"])
        }

    @Test
    fun aColourOutsideTheOptionsIsNotRemembered() =
        runTest {
            val engine = advanceTo(StoryEngine(story("the-snowy-surprise"), "Aditi"), "p6")
            engine.helpDone(HelpResult.ColorPicked("not-a-colour"))
            assertEquals(emptyMap(), engine.state.value.memory.colors)
        }

    @Test
    fun aDragAttachmentCarriesToLaterPages() =
        runTest {
            val engine = advanceTo(StoryEngine(story("the-snowy-surprise"), "Aditi"), "p5")
            assertEquals(emptyMap(), engine.state.value.memory.attached)
            engine.helpDone()
            engine.helpDone()
            assertEquals(mapOf("snowman" to listOf("carrot")), engine.state.value.memory.attached)
            engine.next()
            engine.helpDone(HelpResult.ColorPicked("red"))
            engine.next()
            assertEquals("p6b", engine.state.value.page.id)
            engine.helpDone()
            engine.next()
            assertEquals("p7", engine.state.value.page.id)
            assertEquals(mapOf("snowman" to listOf("carrot", "scarf")), engine.state.value.memory.attached)
            assertEquals(mapOf("scarf" to "red"), engine.state.value.memory.colors)
        }

    @Test
    fun restartClearsEverything() =
        runTest {
            val engine = StoryEngine(story("the-snowy-surprise"), "Aditi")
            walk(engine, "10")
            assertTrue(engine.state.value.ended)
            engine.restart()
            val s = engine.state.value
            assertEquals("p1", s.page.id)
            assertEquals(1, s.pageNumber)
            assertEquals("", s.path)
            assertFalse(s.ended)
            assertFalse(s.helpDone)
            assertEquals(StoryMemory(), s.memory)
            assertEquals(listOf("p1", "p2", "p3", "p4a", "p5", "p6", "p6b", "p7", "p8a", "p9a"), walk(engine, "00"))
            assertEquals("00", engine.state.value.path)
        }
}
