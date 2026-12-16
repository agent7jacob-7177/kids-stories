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
 * Goldens (1280 x 800, `LocalAnimateScene` false) for the hint and the helping finger (tasks 1334 and 1370): the glow
 * with the still finger on a tap page, on a count page with one item counted, rings on colour swatches, rings on the
 * choice cards without a finger, and the auto help carrying the drag item with the finger on it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class HintsScreenshotTest {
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

    private fun show(
        storyId: String,
        pageId: String,
        timings: HelpTimings,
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
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "Aditi",
                    timings = timings,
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

    @Test
    fun tapPageGlowAndStillFinger() {
        show("pips-big-paddle", "p2", HelpTimings(hintMs = 500, autoMs = 600_000))
        advance(500)
        rule.onRoot().captureRoboImage("src/test/screenshots/hints_tap.png")
    }

    @Test
    fun countPageOneCountedFingerAtTheSecond() {
        show("goodnight-bo", "p1", HelpTimings(hintMs = 2_500, autoMs = 600_000))
        val geo = ArtGeometry.SETTINGS.getValue("forest")
        val propGeo = ArtGeometry.PROPS.getValue("mushroom")
        val pt = geo.zones.getValue("front").first()
        // The props layer is scaled 1.04 about the stage centre (590, 410).
        val at = Offset(590f + (pt.x - 590f) * 1.04f, 410f + ((pt.y - propGeo.h / 2f) - 410f) * 1.04f)
        val k = 800f / ArtGeometry.STAGE_H
        val left = (1280f - ArtGeometry.STAGE_W * k) / 2f
        rule.onRoot().performTouchInput { click(Offset(left + at.x * k, at.y * k)) }
        advance(600)
        advance(1_500)
        rule.onRoot().captureRoboImage("src/test/screenshots/hints_count.png")
    }

    @Test
    fun colorPageRingsOnSwatchesFingerAtTheFirst() {
        show("pips-big-paddle", "p7b", HelpTimings(hintMs = 500, autoMs = 600_000))
        advance(500)
        rule.onRoot().captureRoboImage("src/test/screenshots/hints_color.png")
    }

    @Test
    fun choosePageRingsOnCardsNoFinger() {
        show("pips-big-paddle", "p3", HelpTimings(hintMs = 500, autoMs = 600_000))
        advance(500)
        rule.onRoot().captureRoboImage("src/test/screenshots/hints_choose.png")
    }

    @Test
    fun dragAutoHelpHalfwayFingerOnTheCarriedItem() {
        // The auto help starts 3 s in: the finger glides in for 0.6 s, then carries the flower for 1.3 s.
        show("pips-big-paddle", "p5", HelpTimings(hintMs = 600_000, autoMs = 3_000))
        advance(2_000 + 600 + 650)
        rule.onRoot().captureRoboImage("src/test/screenshots/hints_drag_auto.png")
    }
}
