package com.code7.kidsstories

import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.home.shelf
import com.code7.kidsstories.home.todayStory
import com.code7.kidsstories.settings.AppSettings
import com.code7.kidsstories.settings.GrownUpGate
import com.code7.kidsstories.settings.SettingsScreen
import com.code7.kidsstories.sound.NoSounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The grown-up gate (goldens and the 3 s rule, on the virtual clock) and the settings screen at 1280x800 dp.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class SettingsScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private var opened = 0

    private fun gateOnly() {
        rule.mainClock.autoAdvance = false
        rule.setContent { GrownUpGate(onOpen = { opened++ }, sounds = NoSounds) }
    }

    @Test
    fun theQuestionComesAfterThreeSecondsNotBefore() {
        gateOnly()
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(2_900)
        rule.onNodeWithTag("gate-question").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("gate-question").assertExists()
        assertEquals(0, opened)
        rule.onNodeWithTag("grown-up-gate").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(3_000)
        assertEquals(0, opened)
    }

    @Test
    fun releasingAfterTwoSecondsDoesNothing() {
        gateOnly()
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithTag("grown-up-gate").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(0, opened)
        // A second press has to start from an empty ring.
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(2_000)
        assertEquals(0, opened)
    }

    @Test
    fun aShortTapDoesNothing() {
        gateOnly()
        rule.onNodeWithTag("grown-up-gate").performTouchInput {
            down(center)
            up()
        }
        rule.mainClock.advanceTimeBy(5_000)
        assertEquals(0, opened)
    }

    @Test
    fun gateMidHold() {
        val repository = ContentRepository()
        val kit = runBlocking { repository.kit() }
        val stories = runBlocking { repository.storyIds().map { repository.story(it) } }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            HomeScreen(
                kit = kit,
                today = checkNotNull(todayStory(stories, 20_002)),
                shelf = shelf(stories, emptySet()),
                childName = "Aditi",
                sounds = NoSounds,
                onOpenStory = {},
                onFriendsBook = {},
                onSettings = { opened++ },
                animate = false,
            )
        }
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(0, opened)
        rule.onRoot().captureRoboImage("src/test/screenshots/settings_gate_hold.png")
    }

    @Test
    fun settingsScreenWithAditiAndSoundOn() {
        rule.setContent { SettingsScreen(AppSettings(), onBack = {}, sounds = NoSounds) }
        rule.onRoot().captureRoboImage("src/test/screenshots/settings_screen.png")
    }
}
