package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.HelpSpec
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Task 1968: the test story of each new setting plays through every path in the real [StoryScreen]. The help moments
 * run by themselves; the test picks the choice cards and turns the pages.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class NewSettingsPlayTest {
    @get:Rule
    val rule = createComposeRule()

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private var run by mutableStateOf<Pair<Story, String>?>(null)
    private var ended: String? = null

    @Test
    fun cove() = playEveryPath("cove-fixture")

    @Test
    fun burrow() = playEveryPath("burrow-fixture")

    @Test
    fun orchard() = playEveryPath("orchard-fixture")

    @Test
    fun meadow() = playEveryPath("meadow-fixture")

    @Test
    fun puddles() = playEveryPath("puddles-fixture")

    private fun playEveryPath(id: String) {
        val kit = runBlocking { ContentRepository().kit() }
        val story = TestStories.fixture(id)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                run?.let { (story, path) ->
                    key(path) {
                        StoryScreen(
                            story = story,
                            kit = kit,
                            narrator = QuickNarrator,
                            sounds = NoSounds,
                            progress = InMemoryProgressStore(),
                            childName = "friend",
                            timings = HelpTimings(hintMs = 600_000, autoMs = AUTO_MS),
                            onEnd = { ended = it },
                        )
                    }
                }
            }
        }
        for (path in allPaths(story)) {
            ended = null
            run = story to path
            play(story, path)
            assertEquals("$id path $path", path, ended)
        }
    }

    private fun play(
        story: Story,
        path: String,
    ) {
        val byId = story.pages.associateBy { it.id }
        var page = byId.getValue(story.start)
        var choice = 0
        var color = ""
        while (true) {
            val at = "${story.id} path $path page ${page.id}"
            val help = page.help
            if (help is HelpSpec.Color) color = help.options.first()
            if (help is HelpSpec.Choose) {
                val option = help.options[path[choice++].digitToInt()]
                // Click before the auto help picks the first card.
                waitFor("$at choices") {
                    rule.onAllNodesWithContentDescription(option.label).fetchSemanticsNodes().isNotEmpty()
                }
                rule.onNodeWithContentDescription(option.label).performClick()
                page = byId.getValue(option.next)
                continue
            }
            waitFor("$at card") { rule.onAllNodesWithText(page.text).fetchSemanticsNodes().isNotEmpty() }
            if (page.end) {
                waitFor("$at end") { ended != null }
                return
            }
            val after = requireNotNull(help.after).replace("{color}", color)
            waitFor("$at after line") { rule.onAllNodesWithText(after).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("Next page").performClick()
            page = byId.getValue(requireNotNull(page.next))
        }
    }

    private fun waitFor(
        what: String,
        condition: () -> Boolean,
    ) {
        repeat(MAX_STEPS) {
            rule.waitForIdle()
            if (condition()) return
            rule.mainClock.advanceTimeBy(STEP_MS)
        }
        throw AssertionError("Timed out: $what")
    }

    private companion object {
        const val AUTO_MS = 1_000L
        const val STEP_MS = 200L
        const val MAX_STEPS = 150
    }
}
