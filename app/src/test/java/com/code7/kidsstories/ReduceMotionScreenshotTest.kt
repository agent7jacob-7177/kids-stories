package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.home.HomeScreen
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
 * Screenshot tests for [LocalAnimateScene] on (reduce motion off) and off (reduce motion on)
 * on Home and one story page.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class ReduceMotionScreenshotTest {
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

    @Test
    fun homeReduceMotionOn() {
        showHome(animate = false)
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun homeReduceMotionOff() {
        showHome(animate = true)
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun storyPageReduceMotionOn() {
        showStoryPage(animate = false)
        rule.onRoot().captureRoboImage()
    }

    @Test
    fun storyPageReduceMotionOff() {
        showStoryPage(animate = true)
        rule.onRoot().captureRoboImage()
    }

    private fun showHome(animate: Boolean) {
        val kit = runBlocking { repository.kit() }
        val bo = runBlocking { repository.story("goodnight-bo") }
        val pip = runBlocking { repository.story("pips-big-paddle") }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides animate) {
                HomeScreen(
                    kit = kit,
                    today = bo,
                    shelf = listOf(pip, bo),
                    tomorrow = "pip",
                    childName = "friend",
                    sounds = NoSounds,
                    onOpenStory = {},
                    onFriendsBook = {},
                    onSettings = {},
                    animate = LocalAnimateScene.current,
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    private fun showStoryPage(animate: Boolean) {
        val story = runBlocking { repository.story("goodnight-bo") }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides animate) {
                StoryScreen(
                    story = story,
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "friend",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    onEnd = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }
}
