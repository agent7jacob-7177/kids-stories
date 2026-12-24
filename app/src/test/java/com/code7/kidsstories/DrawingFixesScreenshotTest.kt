package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Story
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
import java.io.File

/**
 * Task 2328: the three drawing faults of the 1.0.0 candidate, each at tablet and at phone size. The published stories
 * are read as they are; the auto help plays the moment, and the picture is taken when it has finished.
 * 1. The scarf colour moment: the friend wears the scarf on that page, and the one on the ground is gone.
 * 2. A found friend comes out clear of the friends already on the page.
 * 3. The five stars of the forest at sunset, with their number badges, clear of the prompt banner.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class DrawingFixesScreenshotTest {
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

    private fun pilot(id: String): Story =
        ContentJson.decodeFromString(
            Story.serializer(),
            File("../stories/batches/pilot/edited/$id.json").readText(),
        )

    /** Starts [storyId] at [page], lets the auto help play after [autoMs], and runs the clock [playMs] more. */
    private fun play(
        storyId: String,
        page: String,
        playMs: Long,
    ) {
        val story = pilot(storyId)
        val kit = runBlocking { ContentRepository().kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = page),
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "Zoe",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 1_000),
                    onEnd = {},
                )
            }
        }
        var left = playMs
        while (left > 0) {
            rule.mainClock.advanceTimeBy(250)
            rule.waitForIdle()
            left -= 250
        }
    }

    private fun shoot(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/drawing_$name.png")

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun scarfWornTablet() {
        play("fern-warm-and-cozy", "p5", 12_000)
        shoot("scarf_fern_tablet")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun scarfWornPhone() {
        play("olive-picnic", "p5", 12_000)
        shoot("scarf_olive_phone")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun foundFriendClearTablet() {
        play("tully-counting-walk", "p6", 10_000)
        shoot("found_pip_tablet")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun foundFriendClearPhone() {
        play("tully-counting-walk", "p6", 10_000)
        shoot("found_pip_phone")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun starsClearOfBannerTablet() {
        play("olive-star-count", "p1", 12_000)
        shoot("stars_tablet")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun starsClearOfBannerPhone() {
        play("olive-star-count", "p1", 12_000)
        shoot("stars_phone")
    }
}
