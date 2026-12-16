package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.friends.FriendLife
import com.code7.kidsstories.friends.friendLife
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import com.code7.kidsstories.stage.TargetRef
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Goldens for the friends' own life (task 1335): Pip petted (happy closed eyes and hearts), Bo resting after too many
 * taps (sleepy and z's), and the sun with its happy face.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class FriendLifeScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()
    private val life = FriendLife()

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
        page: String,
    ) {
        val story = runBlocking { repository.story(storyId) }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = page),
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "Aditi",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    friendModifier = { id -> Modifier.friendLife(id, life) },
                    onUnconsumedTap = life::onTap,
                    onEnd = {},
                    life = life,
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    @Test
    fun pipBeingPetted() {
        show("pips-big-paddle", "p5")
        life.pet("pip")
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/life_pip_petted.png")
    }

    @Test
    fun boResting() {
        show("goodnight-bo", "p1")
        // Five answered taps, whose bubbles fade, then the sixth: Bo rests instead.
        repeat(5) { life.onTap(TargetRef.Friend("bo")) }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2_000)
        life.onTap(TargetRef.Friend("bo"))
        rule.mainClock.advanceTimeBy(900)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/life_bo_resting.png")
    }

    @Test
    fun sunInBliss() {
        show("pips-big-paddle", "p1")
        life.onTap(TargetRef.Celestial)
        rule.mainClock.advanceTimeBy(300)
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/life_sun_bliss.png")
    }
}
