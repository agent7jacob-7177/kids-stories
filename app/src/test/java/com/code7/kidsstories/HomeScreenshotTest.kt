package com.code7.kidsstories

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.home.shelf
import com.code7.kidsstories.home.todayStory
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
 * Goldens of the home screen and the end stub on a 1280x800 dp tablet. Today is fixed by an epoch day (20_002 is the
 * second bundled story, Pip's Big Paddle, as the prototype's first). The animations are frozen. `home_*.png` are
 * compared with the prototype in docs/design/home/ (`make_compare.py`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class HomeScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val stories: List<Story>
    private val kit: Kit

    init {
        val repository = ContentRepository()
        kit = runBlocking { repository.kit() }
        stories = runBlocking { repository.storyIds().map { repository.story(it) } }
    }

    private fun home(read: Set<String>) {
        val today = checkNotNull(todayStory(stories, EPOCH_DAY))
        rule.setContent {
            HomeScreen(
                kit = kit,
                today = today,
                shelf = shelf(stories, read),
                childName = "Aditi",
                sounds = NoSounds,
                onOpenStory = {},
                onFriendsBook = {},
                onSettings = {},
                animate = false,
            )
        }
    }

    @Test
    fun homeWithTodaysGift() {
        home(emptySet())
        rule.onRoot().captureRoboImage("src/test/screenshots/home_gift.png")
    }

    @Test
    fun homeWithTwoStoriesOnTheShelf() {
        home(setOf("goodnight-bo", "the-snowy-surprise"))
        rule.onRoot().captureRoboImage("src/test/screenshots/home_shelf.png")
    }

    @Test
    fun endStub() {
        val story = stories.first { it.id == "pips-big-paddle" }
        val paths = allPaths(story)
        rule.setContent {
            EndScreen(story, paths.first(), setOf(paths.first()), paths, onReadAgain = {}, onHome = {})
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/home_end.png")
    }

    private companion object {
        const val EPOCH_DAY = 20_002L
    }
}
