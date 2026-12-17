package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.card.NEXT_PAGE_SLOT_TAG
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.home.HomeScreen
import com.code7.kidsstories.home.shelf
import com.code7.kidsstories.home.todayStory
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Windowed and split-screen layout checks for [HomeScreen] and [StoryScreen] (task 1341, part C / task 1387).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class WindowSizeScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val stories: List<Story>
    private val kit: Kit

    init {
        val repository = ContentRepository()
        kit = runBlocking { repository.kit() }
        stories = runBlocking { repository.storyIds().map { repository.story(it) } }
    }

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private fun renderHome() {
        val today = checkNotNull(todayStory(stories, EPOCH_DAY))
        rule.setContent {
            HomeScreen(
                kit = kit,
                today = today,
                shelf = shelf(stories, setOf("goodnight-bo", "the-snowy-surprise")),
                childName = "Aditi",
                sounds = NoSounds,
                onOpenStory = {},
                onFriendsBook = {},
                onSettings = {},
                animate = false,
            )
        }
        rule.waitForIdle()
    }

    private fun renderStory() {
        val story = stories.first { it.id == "goodnight-bo" }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = "p1"),
                    kit = kit,
                    narrator = QuickNarrator,
                    sounds = NoSounds,
                    progress = InMemoryProgressStore(),
                    childName = "Aditi",
                    timings = HelpTimings(hintMs = 600_000, autoMs = 600_000),
                    onEnd = {},
                )
            }
        }
        rule.mainClock.advanceTimeBy(1_000)
        rule.waitForIdle()
    }

    private fun assertInsideWindow(
        bounds: DpRect,
        rootBounds: DpRect,
        label: String,
    ) {
        assertTrue(
            "$label left (${bounds.left}) < root left (${rootBounds.left})",
            bounds.left >= rootBounds.left - EPSILON_DP,
        )
        assertTrue(
            "$label top (${bounds.top}) < root top (${rootBounds.top})",
            bounds.top >= rootBounds.top - EPSILON_DP,
        )
        assertTrue(
            "$label right (${bounds.right}) > root right (${rootBounds.right})",
            bounds.right <= rootBounds.right + EPSILON_DP,
        )
        assertTrue(
            "$label bottom (${bounds.bottom}) > root bottom (${rootBounds.bottom})",
            bounds.bottom <= rootBounds.bottom + EPSILON_DP,
        )
    }

    private fun assertStageLetterboxed() {
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val stage = rule.onNodeWithTag("stage").getUnclippedBoundsInRoot()
        assertInsideWindow(stage, root, "stage")

        val stageW = stage.right.value - stage.left.value
        val stageH = stage.bottom.value - stage.top.value
        val actualAspect = stageW / stageH
        val expectedAspect = ArtGeometry.STAGE_W.toFloat() / ArtGeometry.STAGE_H.toFloat()
        assertTrue(
            "Stage aspect $actualAspect differs from $expectedAspect by > 1%",
            abs(actualAspect - expectedAspect) / expectedAspect <= 0.01f,
        )

        val leftMargin = stage.left.value - root.left.value
        val rightMargin = root.right.value - stage.right.value
        val topMargin = stage.top.value - root.top.value
        val bottomMargin = root.bottom.value - stage.bottom.value
        assertEquals("Stage horizontally centred", leftMargin, rightMargin, 1f)
        assertEquals("Stage vertically centred", topMargin, bottomMargin, 1f)
    }

    @Test
    @Config(qualifiers = "w900dp-h900dp-mdpi")
    fun homeSquare() {
        renderHome()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        assertInsideWindow(rule.onNodeWithTag("friends-button").getUnclippedBoundsInRoot(), root, "friends-button")
        assertInsideWindow(rule.onNodeWithTag("gift").getUnclippedBoundsInRoot(), root, "gift")
        assertInsideWindow(rule.onNodeWithTag("tomorrow").getUnclippedBoundsInRoot(), root, "tomorrow")
        rule.onRoot().captureRoboImage("src/test/screenshots/window_home_square.png")
    }

    @Test
    @Config(qualifiers = "w600dp-h900dp-port-mdpi")
    fun homeSplit() {
        renderHome()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        assertInsideWindow(rule.onNodeWithTag("friends-button").getUnclippedBoundsInRoot(), root, "friends-button")
        assertInsideWindow(rule.onNodeWithTag("gift").getUnclippedBoundsInRoot(), root, "gift")
        assertInsideWindow(rule.onNodeWithTag("tomorrow").getUnclippedBoundsInRoot(), root, "tomorrow")
        rule.onRoot().captureRoboImage("src/test/screenshots/window_home_split.png")
    }

    @Test
    @Config(qualifiers = "w1280dp-h480dp-land-mdpi")
    fun homeWide() {
        renderHome()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        assertInsideWindow(rule.onNodeWithTag("friends-button").getUnclippedBoundsInRoot(), root, "friends-button")
        assertInsideWindow(rule.onNodeWithTag("gift").getUnclippedBoundsInRoot(), root, "gift")
        assertInsideWindow(rule.onNodeWithTag("tomorrow").getUnclippedBoundsInRoot(), root, "tomorrow")
        rule.onRoot().captureRoboImage("src/test/screenshots/window_home_wide.png")
    }

    @Test
    @Config(qualifiers = "w900dp-h900dp-mdpi")
    fun storySquare() {
        renderStory()
        assertStageLetterboxed()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val cardText = rule.onNodeWithText("Bo the bunny", substring = true)
        cardText.assertIsDisplayed()
        assertInsideWindow(cardText.getUnclippedBoundsInRoot(), root, "card text")
        // The next arrow is hidden on a fresh page, so it has no "Next page" node (task 1372); its slot keeps a test tag.
        val speaker = rule.onNodeWithContentDescription("Read this page again")
        assertInsideWindow(speaker.getUnclippedBoundsInRoot(), root, "Read this page again")
        val nextSlot = rule.onNodeWithTag(NEXT_PAGE_SLOT_TAG)
        assertInsideWindow(nextSlot.getUnclippedBoundsInRoot(), root, "next arrow slot")
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_square.png")
    }

    @Test
    @Config(qualifiers = "w600dp-h900dp-port-mdpi")
    fun storySplit() {
        renderStory()
        assertStageLetterboxed()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val cardText = rule.onNodeWithText("Bo the bunny", substring = true)
        cardText.assertIsDisplayed()
        assertInsideWindow(cardText.getUnclippedBoundsInRoot(), root, "card text")
        // The next arrow is hidden on a fresh page, so it has no "Next page" node (task 1372); its slot keeps a test tag.
        val speaker = rule.onNodeWithContentDescription("Read this page again")
        assertInsideWindow(speaker.getUnclippedBoundsInRoot(), root, "Read this page again")
        val nextSlot = rule.onNodeWithTag(NEXT_PAGE_SLOT_TAG)
        assertInsideWindow(nextSlot.getUnclippedBoundsInRoot(), root, "next arrow slot")
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_split.png")
    }

    @Test
    @Config(qualifiers = "w1280dp-h480dp-land-mdpi")
    fun storyWide() {
        renderStory()
        assertStageLetterboxed()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val cardText = rule.onNodeWithText("Bo the bunny", substring = true)
        cardText.assertIsDisplayed()
        assertInsideWindow(cardText.getUnclippedBoundsInRoot(), root, "card text")
        // The next arrow is hidden on a fresh page, so it has no "Next page" node (task 1372); its slot keeps a test tag.
        val speaker = rule.onNodeWithContentDescription("Read this page again")
        assertInsideWindow(speaker.getUnclippedBoundsInRoot(), root, "Read this page again")
        val nextSlot = rule.onNodeWithTag(NEXT_PAGE_SLOT_TAG)
        assertInsideWindow(nextSlot.getUnclippedBoundsInRoot(), root, "next arrow slot")
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_wide.png")
    }

    private companion object {
        const val EPOCH_DAY = 20_002L
        val EPSILON_DP = 0.5.dp
    }
}
