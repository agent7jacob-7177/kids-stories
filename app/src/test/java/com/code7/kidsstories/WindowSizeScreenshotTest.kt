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
import com.code7.kidsstories.card.CardTags
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.home.HomeScreen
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
        stories = runBlocking { with(TestStories) { repository.storiesWithFixture() } }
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
        val today = stories.first { it.id == "pips-big-paddle" }
        rule.setContent {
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
        rule.waitForIdle()
    }

    private fun renderStory(
        storyId: String = "goodnight-bo",
        page: String = "p1",
    ) {
        val story = stories.first { it.id == storyId }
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

    /**
     * Task 1987: the buttons keep a touch slot of at least 48 dp even on a phone's small stage, and the card (whose
     * buttons sit in it, so their top is the card's top within a few dp) leaves the scene's top 80% free, which is
     * where the count moment's mushrooms and the snow friend stand.
     */
    private fun assertCardSmallAndTouchable() {
        val stage = rule.onNodeWithTag("stage").getUnclippedBoundsInRoot()
        val stageH = stage.bottom.value - stage.top.value
        for (node in listOf(
            rule.onNodeWithContentDescription("Read this page again"),
            rule.onNodeWithTag(CardTags.NEXT_PAGE_SLOT),
        )) {
            val b = node.getUnclippedBoundsInRoot()
            assertTrue(
                "touch slot ${b.right - b.left} x ${b.bottom - b.top} dp is under 48",
                (b.right - b.left).value >= 48f && (b.bottom - b.top).value >= 48f,
            )
            assertTrue(
                "card reaches up to ${b.top - stage.top} of $stageH dp",
                (b.top.value - stage.top.value) >= 0.8f * stageH,
            )
        }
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
        // A hidden next arrow has no "Next page" node (task 1372), so check its slot by test tag.
        val speaker = rule.onNodeWithContentDescription("Read this page again")
        assertInsideWindow(speaker.getUnclippedBoundsInRoot(), root, "Read this page again")
        val nextSlot = rule.onNodeWithTag(CardTags.NEXT_PAGE_SLOT)
        assertInsideWindow(nextSlot.getUnclippedBoundsInRoot(), root, "next arrow slot")
        assertCardSmallAndTouchable()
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
        // A hidden next arrow has no "Next page" node (task 1372), so check its slot by test tag.
        val speaker = rule.onNodeWithContentDescription("Read this page again")
        assertInsideWindow(speaker.getUnclippedBoundsInRoot(), root, "Read this page again")
        val nextSlot = rule.onNodeWithTag(CardTags.NEXT_PAGE_SLOT)
        assertInsideWindow(nextSlot.getUnclippedBoundsInRoot(), root, "next arrow slot")
        assertCardSmallAndTouchable()
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_split.png")
    }

    /** A small phone held sideways (640 x 360 dp): task 1987. */
    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun storyPhone() {
        renderStory()
        assertStageLetterboxed()
        val root = rule.onRoot().getUnclippedBoundsInRoot()
        val cardText = rule.onNodeWithText("Bo the bunny", substring = true)
        cardText.assertIsDisplayed()
        assertInsideWindow(cardText.getUnclippedBoundsInRoot(), root, "card text")
        assertCardSmallAndTouchable()
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_phone.png")
    }

    /** The other two settings on the same small phone window (task 1966): the pond by day and the snowy hill by day. */
    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun storyPhonePond() {
        renderStory("pips-big-paddle", "p1")
        assertStageLetterboxed()
        assertCardSmallAndTouchable()
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_phone_pond.png")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun storyPhoneSnow() {
        renderStory(TestStories.SNOW_ID, TestStories.snow.start)
        assertStageLetterboxed()
        assertCardSmallAndTouchable()
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_phone_snow.png")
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
        // A hidden next arrow has no "Next page" node (task 1372), so check its slot by test tag.
        val speaker = rule.onNodeWithContentDescription("Read this page again")
        assertInsideWindow(speaker.getUnclippedBoundsInRoot(), root, "Read this page again")
        val nextSlot = rule.onNodeWithTag(CardTags.NEXT_PAGE_SLOT)
        assertInsideWindow(nextSlot.getUnclippedBoundsInRoot(), root, "next arrow slot")
        assertCardSmallAndTouchable()
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_wide.png")
    }

    /**
     * Tasks 2289 and 2288: no place in any setting reaches under a card of up to two lines, as every bundled page has.
     * A longer text makes a taller card on a phone, which this does not cover (docs/APP_ARCHITECTURE.md).
     */
    private fun assertPlacesAboveCard() {
        // 820 - 14 - 128 is 678; the card measures a little taller on a 960 x 600 tablet (675.5).
        val cardTop = ArtGeometry.STAGE_H - 14f - 131f
        for ((setting, geo) in ArtGeometry.SETTINGS) {
            for ((name, places) in geo.zones + geo.prefer) {
                for (pt in places) {
                    assertTrue("$setting $name place at ${pt.y} reaches the card at $cardTop", pt.y <= cardTop)
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun storyCookiesTablet() {
        renderStory("pips-big-paddle", "p7a")
        assertPlacesAboveCard()
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_cookies_tablet.png")
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun storyCookiesPhone() {
        renderStory("pips-big-paddle", "p7a")
        assertPlacesAboveCard()
        rule.onRoot().captureRoboImage("src/test/screenshots/window_story_cookies_phone.png")
    }

    private companion object {
        val EPSILON_DP = 0.5.dp
    }
}
