package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Goldens (1280 x 800) and real touch checks for [com.code7.kidsstories.help.ColorMoment] and
 * [com.code7.kidsstories.help.ChooseMoment].
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class ColorChooseScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private class RecordingSounds : Sounds {
        val played = mutableListOf<Sfx>()

        override fun play(sfx: Sfx) {
            played += sfx
        }
    }

    private fun show(
        storyId: String,
        pageId: String,
        sounds: Sounds = NoSounds,
    ) {
        val story = runBlocking { repository.story(storyId) }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = pageId),
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = sounds,
                    progress = InMemoryProgressStore(),
                    childName = "Aditi",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    onEnd = {},
                )
            }
        }
        advance(1_000)
    }

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    /** Taps the stage point ([x], [y]) in stage units. The stage is 1180 x 820 shown at 800 / 820, centred. */
    private fun tapStage(
        x: Float,
        y: Float,
    ) {
        val k = 800f / ArtGeometry.STAGE_H
        val left = (1280f - ArtGeometry.STAGE_W * k) / 2f
        rule.onRoot().performTouchInput { click(Offset(left + x * k, y * k)) }
    }

    @Test
    fun colorSwatches() {
        show("pips-big-paddle", "p7b")
        rule.onRoot().captureRoboImage("src/test/screenshots/color_choose_swatches.png")
    }

    @Test
    fun choiceCards() {
        show("goodnight-bo", "p3")
        rule.onRoot().captureRoboImage("src/test/screenshots/color_choose_cards.png")
    }

    @Test
    fun tappingASwatchAppliesRawColorAndPlaysSparkle() {
        val sounds = RecordingSounds()
        show("pips-big-paddle", "p7b", sounds)
        // Tapping open stage outside the palette does not complete the colour moment.
        tapStage(100f, 100f)
        advance(200)
        assertTrue(Sfx.POP in sounds.played)

        // Tapping a swatch picks the raw colour id and shows the filled-in after banner.
        val bounds = rule.onNodeWithContentDescription("blue").fetchSemanticsNode().boundsInRoot
        rule.onRoot().performTouchInput { click(Offset(bounds.center.x, bounds.center.y)) }
        advance(200)
        rule.onNodeWithText("A blue flower for Pip! She loves it.").assertIsDisplayed()
        assertTrue(Sfx.SPARKLE in sounds.played)
    }

    @Test
    fun tappingAChoiceCardCelebratesAndAdvancesToBranch() {
        val sounds = RecordingSounds()
        show("pips-big-paddle", "p3", sounds)
        // Tapping open stage outside cards does not complete the choose moment.
        tapStage(100f, 100f)
        advance(200)
        rule.onNodeWithText("Tully the turtle").assertIsDisplayed()

        rule.onNodeWithContentDescription("Tully the turtle").performClick()
        advance(200)
        assertTrue(Sfx.YAY in sounds.played)
        assertTrue(Sfx.VOICE_TULLY in sounds.played)

        advance(1_300)
        rule.onNodeWithText("Can you tap Tully to hear his sound?").assertIsDisplayed()
    }
}
