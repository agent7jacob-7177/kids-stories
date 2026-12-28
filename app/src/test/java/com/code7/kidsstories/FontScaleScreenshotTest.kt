package com.code7.kidsstories

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.end.EndScreen
import com.code7.kidsstories.engine.allPaths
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

private const val PHONE = "w640dp-h360dp-land-mdpi"

/** Above Android's last table of font sizes every size grows alike, as on iOS; the app stops at 2 (LargeTextTest). */
private const val LARGEST = 2.05f

/**
 * Goldens of Home, a story page with its card, and the end screen at 100 %, 150 % and 200 % system text size on a
 * tablet (1280x800 dp) and a phone (640x360 dp), plus a semantics test that the Home title is one node. 150 % is
 * Android's own curve; 200 % enlarges evenly.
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

    private val pip get() = stories.first { it.id == "pips-big-paddle" }

    private fun withScale(
        scale: Float,
        content: @Composable () -> Unit,
    ) {
        rule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale = scale),
                LocalAnimateScene provides false,
            ) {
                content()
            }
        }
    }

    @Composable
    private fun Home(shelf: List<Story>) {
        HomeScreen(
            kit = kit,
            today = pip,
            shelf = shelf,
            childName = "Zoe",
            sounds = NoSounds,
            onOpenStory = {},
            onFriendsBook = {},
            onSettings = {},
            animate = false,
        )
    }

    private fun capture(name: String) = rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")

    private fun captureHome(
        scale: Float,
        name: String,
    ) {
        withScale(scale) { Home(stories.filter { it.id in setOf("goodnight-bo", TestStories.SNOW_ID) }) }
        capture(name)
    }

    private fun captureEnd(
        scale: Float,
        name: String,
    ) {
        val paths = allPaths(pip)
        withScale(scale) {
            EndScreen(
                story = pip,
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
        capture(name)
    }

    /** The first page of a bundled story as it opens: the scene, the prompt banner and the card. */
    private fun captureStory(
        scale: Float,
        name: String,
    ) {
        val narrator =
            object : Narrator {
                override suspend fun say(
                    text: String,
                    rate: Float,
                    onWord: (index: Int) -> Unit,
                ) = onWord(-1)

                override fun stop() = Unit
            }
        rule.mainClock.autoAdvance = false
        withScale(scale) {
            StoryScreen(
                story = pip,
                kit = kit,
                narrator = narrator,
                sounds = NoSounds,
                progress = InMemoryProgressStore(),
                childName = "Zoe",
                timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                onEnd = {},
            )
        }
        rule.mainClock.advanceTimeBy(1_000)
        capture(name)
    }

    @Test
    fun homeTitleIsOneSemanticsNode() {
        withScale(1.0f) { Home(emptyList()) }
        rule.onAllNodesWithContentDescription("Giggle Hollow").assertCountEquals(1)
    }

    @Test fun homeTablet100() = captureHome(1.0f, "font_home_tablet_100")

    @Test fun homeTablet150() = captureHome(1.5f, "font_home_tablet_150")

    @Test fun homeTablet200() = captureHome(LARGEST, "font_home_tablet_200")

    @Test
    @Config(qualifiers = PHONE)
    fun homePhone100() = captureHome(1.0f, "font_home_phone_100")

    @Test
    @Config(qualifiers = PHONE)
    fun homePhone150() = captureHome(1.5f, "font_home_phone_150")

    @Test
    @Config(qualifiers = PHONE)
    fun homePhone200() = captureHome(LARGEST, "font_home_phone_200")

    @Test fun endTablet100() = captureEnd(1.0f, "font_end_tablet_100")

    @Test fun endTablet150() = captureEnd(1.5f, "font_end_tablet_150")

    @Test fun endTablet200() = captureEnd(LARGEST, "font_end_tablet_200")

    @Test
    @Config(qualifiers = PHONE)
    fun endPhone100() = captureEnd(1.0f, "font_end_phone_100")

    @Test
    @Config(qualifiers = PHONE)
    fun endPhone150() = captureEnd(1.5f, "font_end_phone_150")

    @Test
    @Config(qualifiers = PHONE)
    fun endPhone200() = captureEnd(LARGEST, "font_end_phone_200")

    @Test fun storyTablet100() = captureStory(1.0f, "font_story_tablet_100")

    @Test fun storyTablet150() = captureStory(1.5f, "font_story_tablet_150")

    @Test fun storyTablet200() = captureStory(LARGEST, "font_story_tablet_200")

    @Test
    @Config(qualifiers = PHONE)
    fun storyPhone100() = captureStory(1.0f, "font_story_phone_100")

    @Test
    @Config(qualifiers = PHONE)
    fun storyPhone150() = captureStory(1.5f, "font_story_phone_150")

    @Test
    @Config(qualifiers = PHONE)
    fun storyPhone200() = captureStory(LARGEST, "font_story_phone_200")
}
