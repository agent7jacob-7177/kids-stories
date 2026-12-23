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
 * Find pages at rest, before the child taps: the hidden friend peeks from behind its prop, 34 units low (task 1482).
 * Goldens `peek_*.png`; and a count page with two lily pads counted, which glow (`count_pip_lily_pads.png`).
 * The side-by-sides with the prototype are in docs/design/polish-1372/a/.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class PeekGlowScreenshotTest {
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
    ) {
        val story = runBlocking { with(TestStories) { repository.storyOrFixture(storyId) } }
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
                    childName = "Zoe",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    onEnd = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    @Test
    fun twoLilyPadsCountedGlow() {
        show("pips-big-paddle", "p1")
        val geo = ArtGeometry.SETTINGS.getValue("pond")
        val h = ArtGeometry.PROPS.getValue("lily-pad").h
        val k = 800f / ArtGeometry.STAGE_H
        val left = (1280f - ArtGeometry.STAGE_W * k) / 2f
        for (pt in (geo.prefer["lily-pad"].orEmpty() + geo.zones.getValue("water")).take(2)) {
            // The layer is drawn at 1.04 about the stage centre (590, 410).
            val x = 590f + (pt.x - 590f) * 1.04f
            val y = 410f + ((pt.y - h / 2f) - 410f) * 1.04f
            rule.onRoot().performTouchInput { click(Offset(left + x * k, y * k)) }
            rule.mainClock.advanceTimeBy(600)
            rule.waitForIdle()
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/count_pip_lily_pads.png")
    }

    @Test
    fun pondLogHidesFern() {
        show("pips-big-paddle", "p4a")
        rule.onRoot().captureRoboImage("src/test/screenshots/peek_pond_log.png")
    }

    @Test
    fun snowPileHidesLuna() {
        show(TestStories.SNOW_ID, "p2")
        rule.onRoot().captureRoboImage("src/test/screenshots/peek_snowy_pile.png")
    }

    @Test
    fun forestBushHidesHazelAtNight() {
        show("goodnight-bo", "p6")
        rule.onRoot().captureRoboImage("src/test/screenshots/peek_forest_night_bush.png")
    }
}
