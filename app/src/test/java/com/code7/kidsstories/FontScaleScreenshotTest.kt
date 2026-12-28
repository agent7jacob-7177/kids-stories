package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.code7.kidsstories.card.StoryCard
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.engine.allPaths
import com.code7.kidsstories.home.HomeScreen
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
 * Goldens of Home, StoryCard, and EndScreen at 100%, 150%, and 200% system text size on a tablet
 * (1280x800 dp) and a phone (640x360 dp), plus a semantics test that the Home title is one node.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class FontScaleScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val stories: List<Story>
    private val kit: Kit

    init {
        val repository = ContentRepository()
        kit = runBlocking { repository.kit() }
        stories = runBlocking { with(TestStories) { repository.storiesWithFixture() } }
    }

    private fun withScale(
        scale: Float,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = scale)) {
                content()
            }
        }
    }

    private fun captureHome(
        scale: Float,
        name: String,
    ) {
        val today = stories.first { it.id == "pips-big-paddle" }
        withScale(scale) {
            HomeScreen(
                kit = kit,
                today = today,
                shelf = stories.filter { it.id in setOf("goodnight-bo", TestStories.SNOW_ID) },
                childName = "Zoe",
                sounds = NoSounds,
                onOpenStory = {},
                onFriendsBook = {},
                onSettings = {},
                animate = false,
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun captureEnd(
        scale: Float,
        name: String,
    ) {
        val story = stories.first { it.id == "pips-big-paddle" }
        val paths = allPaths(story)
        withScale(scale) {
            EndScreen(
                story = story,
                path = paths.first(),
                pathsFound = setOf(paths.first()),
                allPaths = paths,
                onReadAgain = {},
                onHome = {},
                sounds = NoSounds,
                childName = "Zoe",
                kit = kit,
                animate = false,
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun captureStory(
        scale: Float,
        name: String,
    ) {
        withScale(scale) {
            StoryCard(
                text = "Pip the little duck splashed in the big puddle on a sunny morning.",
                highlightedWord = 0,
                nextVisible = true,
                onNext = {},
                onSpeak = {},
                onWordTap = {},
            )
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    fun homeTitleIsOneSemanticsNode() {
        val today = stories.first { it.id == "pips-big-paddle" }
        withScale(1.0f) {
            HomeScreen(
                kit = kit,
                today = today,
                shelf = emptyList(),
                childName = "Zoe",
                sounds = NoSounds,
                onOpenStory = {},
                onFriendsBook = {},
                onSettings = {},
                animate = false,
            )
        }
        rule.onAllNodesWithContentDescription("Giggle Hollow").assertCountEquals(1)
    }

    @Test fun homeTablet100() = captureHome(1.0f, "font_home_tablet_100")

    @Test fun homeTablet150() = captureHome(1.5f, "font_home_tablet_150")

    @Test fun homeTablet200() = captureHome(2.0f, "font_home_tablet_200")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun homePhone100() = captureHome(1.0f, "font_home_phone_100")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun homePhone150() = captureHome(1.5f, "font_home_phone_150")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun homePhone200() = captureHome(2.0f, "font_home_phone_200")

    @Test fun endTablet100() = captureEnd(1.0f, "font_end_tablet_100")

    @Test fun endTablet150() = captureEnd(1.5f, "font_end_tablet_150")

    @Test fun endTablet200() = captureEnd(2.0f, "font_end_tablet_200")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun endPhone100() = captureEnd(1.0f, "font_end_phone_100")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun endPhone150() = captureEnd(1.5f, "font_end_phone_150")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun endPhone200() = captureEnd(2.0f, "font_end_phone_200")

    @Test fun storyTablet100() = captureStory(1.0f, "font_story_tablet_100")

    @Test fun storyTablet150() = captureStory(1.5f, "font_story_tablet_150")

    @Test fun storyTablet200() = captureStory(2.0f, "font_story_tablet_200")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun storyPhone100() = captureStory(1.0f, "font_story_phone_100")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun storyPhone150() = captureStory(1.5f, "font_story_phone_150")

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun storyPhone200() = captureStory(2.0f, "font_story_phone_200")
}
