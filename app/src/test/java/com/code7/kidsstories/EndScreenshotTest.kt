package com.code7.kidsstories

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.end.FriendsBook
import com.code7.kidsstories.engine.allPaths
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
 * Goldens of the end screen and Animal Friends book on a 1280x800 dp tablet:
 * - end of `pips-big-paddle` with 1 of 4 paths found (`end_pip.png`)
 * - end of `goodnight-bo` with bedtime title and sleepy first friend before the dim (`end_bedtime.png`)
 * - Animal Friends book with `pip`, `bo`, and `luna` met (`end_friends.png`)
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class EndScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val kit: Kit
    private val stories: List<Story>

    init {
        val repository = ContentRepository()
        kit = runBlocking { repository.kit() }
        stories = runBlocking { repository.storyIds().map { repository.story(it) } }
    }

    @Test
    fun endOfPipsBigPaddle() {
        val story = stories.first { it.id == "pips-big-paddle" }
        val paths = allPaths(story)
        rule.setContent {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                sounds = NoSounds,
                childName = "Aditi",
                kit = kit,
                animate = false,
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/end_pip.png")
    }

    /** A small phone held sideways, 640 x 360 dp (task 1987): the card and its text still fit, the labels are 12 dp. */
    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun endOfPipsBigPaddleOnAPhone() {
        val story = stories.first { it.id == "pips-big-paddle" }
        val paths = allPaths(story)
        rule.setContent {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                sounds = NoSounds,
                childName = "Aditi",
                kit = kit,
                animate = false,
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/end_pip_phone.png")
    }

    @Test
    fun endOfGoodnightBoBeforeDim() {
        val story = stories.first { it.id == "goodnight-bo" }
        val paths = allPaths(story)
        rule.setContent {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                sounds = NoSounds,
                childName = "Aditi",
                bedtime = true,
                kit = kit,
                animate = false,
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/end_bedtime.png")
    }

    @Test
    fun friendsBookWithPipBoAndLunaMet() {
        rule.setContent {
            FriendsBook(
                kit = kit,
                met = setOf("pip", "bo", "luna"),
                sounds = NoSounds,
                onBack = {},
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/end_friends.png")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun friendsBookOnAPhone() {
        rule.setContent {
            FriendsBook(
                kit = kit,
                met = setOf("pip", "bo", "luna"),
                sounds = NoSounds,
                onBack = {},
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/end_friends_phone.png")
    }
}
