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
 * The story screen on real pages, started on the page under test. The narrator finishes at once, so the page text is
 * "read" before the prompt shows. The goldens are `help_*.png`; docs/design/help/ has the first two next to the
 * prototype's own shots of the same page (`make_compare.py`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class HelpScreenshotTest {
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

    private fun show(pageId: String) {
        val story = runBlocking { repository.story("pips-big-paddle") }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = pageId),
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

    private fun spotOf(friendSpot: String): Pair<Float, Float> {
        val p =
            ArtGeometry.SETTINGS
                .getValue("pond")
                .spots
                .getValue(friendSpot)
        return p.x to p.y - 70f
    }

    private fun shot(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/help_$name.png")

    @Test
    fun promptBannerShowing() {
        show("p2")
        shot("banner")
    }

    @Test
    fun afterTheHelpWithTheNextArrow() {
        show("p2")
        val (x, y) = spotOf("middle")
        tapStage(x, y)
        advance(3_000)
        shot("after")
    }

    @Test
    fun sayBubble() {
        show("p4b")
        val (x, y) = spotOf("middle")
        tapStage(x, y)
        advance(450)
        shot("say")
    }

    @Test
    fun chooseCards() {
        show("p3")
        shot("choose")
    }
}
