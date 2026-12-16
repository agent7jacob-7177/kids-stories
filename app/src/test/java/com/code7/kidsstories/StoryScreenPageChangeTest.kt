package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The screen follows the session's current page: after each page change the banner, the help overlay and the next
 * arrow belong to the new page, not to the first one. The help moments run by themselves (short auto timer).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class StoryScreenPageChangeTest {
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

    private object NoSounds : Sounds {
        override fun play(sfx: Sfx) = Unit
    }

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    @Test
    fun theBannerAndTheHelpOverlayFollowEveryPageChange() {
        val repository = ContentRepository()
        val story = runBlocking { repository.story("pips-big-paddle") }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story,
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "Aditi",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 1_000),
                    onEnd = {},
                )
            }
        }
        // p1 (count): the auto help counts the three lily pads, then the after line shows.
        advance(8_000)
        rule.onNodeWithText("One, two, three! Three green pads float on the water.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next page").performClick()
        // p2 (tap): its own prompt, then its own after line.
        advance(600)
        rule.onNodeWithText("Can you tap Pip so she can call her friends?").assertIsDisplayed()
        advance(4_000)
        rule.onNodeWithText("Quack, quack! Pip calls out for help.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next page").performClick()
        // p3 (choose): its prompt and its two cards, drawn by the new page's moment overlay.
        advance(600)
        rule.onNodeWithText("Who will help Pip cross the water?").assertIsDisplayed()
        rule.onNodeWithText("Quack, quack! Pip calls out for help.").assertDoesNotExist()
        rule.onNodeWithText("Fern the frog").assertIsDisplayed()
        rule.onNodeWithText("Tully the turtle").assertIsDisplayed()
        // The auto help picks the first card about 3.2 s after the page change (start 250 ms, auto 1 s, finger 0.9 s,
        // hold 1.1 s), which moves on to p4a (find). Its prompt shows before its own auto help starts at about 4.5 s.
        advance(3_300)
        rule.onNodeWithText("Can you tap the log to find Fern?").assertIsDisplayed()
        // Then the find runs by itself and p4a's own after line shows.
        advance(2_500)
        rule.onNodeWithText("Peekaboo! Fern hops out and shows Pip the lily pads.").assertIsDisplayed()
    }
}
