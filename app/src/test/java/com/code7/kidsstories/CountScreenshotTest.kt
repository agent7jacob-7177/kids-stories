package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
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
 * Golden (1280 x 800) and real touch check for [com.code7.kidsstories.help.CountMoment]: two of three mushrooms
 * counted, showing their number bubbles (`1`, `2`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class CountScreenshotTest {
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

    private fun show(sounds: Sounds): List<Offset> {
        val story = runBlocking { repository.story("goodnight-bo") }
        val kit = runBlocking { repository.kit() }
        val geo = ArtGeometry.SETTINGS.getValue("forest")
        val propGeo = ArtGeometry.PROPS.getValue("mushroom")
        val spots = geo.zones.getValue("front")
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = "p1"),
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
        // Layer scale is 1.04 about stage centre (590, 410).
        return spots.take(3).map { pt ->
            val x = 590f + (pt.x - 590f) * 1.04f
            val y = 410f + ((pt.y - propGeo.h / 2f) - 410f) * 1.04f
            Offset(x, y)
        }
    }

    private fun advance(ms: Long) {
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun tapStage(at: Offset) {
        val k = 800f / ArtGeometry.STAGE_H
        val left = (1280f - ArtGeometry.STAGE_W * k) / 2f
        rule.onRoot().performTouchInput { click(Offset(left + at.x * k, at.y * k)) }
    }

    @Test
    fun twoOfThreeItemsCounted() {
        val sounds = RecordingSounds()
        val centers = show(sounds)

        tapStage(centers[0])
        advance(600)
        tapStage(centers[1])
        advance(600)

        rule.onNodeWithText("1").assertIsDisplayed()
        rule.onNodeWithText("2").assertIsDisplayed()
        rule.onNodeWithText("Can you count the mushrooms?").assertIsDisplayed()
        assertTrue(sounds.played.filter { it == Sfx.CHIME_2 || it == Sfx.CHIME_3 }.size == 2)
        assertTrue(sounds.played.count { it == Sfx.BOING } == 2)

        rule.onRoot().captureRoboImage("src/test/screenshots/count_two_of_three.png")
    }
}
