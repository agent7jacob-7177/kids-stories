package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshot test for the find help moment: friend revealed beside its hiding place with
 * the "Peekaboo!" bubble.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class FindScreenshotTest {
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

    private fun show() {
        val story = runBlocking { repository.story("pips-big-paddle") }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = "p4a"),
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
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
        val left = (1280f - ArtGeometry.STAGE_W * k) / 2
        rule.onRoot().performTouchInput { click(Offset(left + x * k, y * k)) }
    }

    /** Location of the log prop in the pond setting (stage units). */
    private fun logPosition(): Pair<Float, Float> {
        val setting = ArtGeometry.SETTINGS.getValue("pond")
        // The log is in the water zone; use the water spot as reference
        val water = setting.spots.getValue("water")
        return water.x to water.y
    }

    @Test
    fun friendRevealedWithPeekabooBubble() {
        show()
        // Tap on the log (hiding prop) to reveal Fern
        val (lx, ly) = logPosition()
        tapStage(lx, ly)
        // Wait for the 650 ms arc, then the bubble (it starts when the friend lands) to settle as before
        advance(1_850)
        rule.onRoot().captureRoboImage("src/test/screenshots/find_revealed.png")
    }
}
