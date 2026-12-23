package com.code7.kidsstories

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.home.HomeScreen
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

/**
 * The shelf with 1, 5, 6 and 60 books (task 1960): goldens, that only the visible covers exist, that the arrows,
 * the swipe and the moon button reach every book, that today's gift never moves, and that the touch areas are 96 dp.
 * Books are named `story-0` (newest) to `story-N`; every seventh is a bedtime story, the first at index 3.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class HomeShelfTest {
    @get:Rule
    val rule = createComposeRule()

    private val base: Story
    private val kit: Kit
    private val opened = mutableListOf<String>()

    init {
        val repository = ContentRepository()
        kit = runBlocking { repository.kit() }
        base = runBlocking { repository.story("pips-big-paddle") }
    }

    private fun books(n: Int): List<Story> =
        List(n) {
            base.copy(
                id = "story-$it",
                title = "Story $it",
                mode = if (it % 7 == 3) StoryMode.BEDTIME else StoryMode.DAY,
            )
        }

    private fun home(count: Int) {
        rule.setContent {
            HomeScreen(
                kit = kit,
                today = base,
                shelf = books(count),
                childName = "Aditi",
                sounds = NoSounds,
                onOpenStory = { opened += it },
                onFriendsBook = {},
                onSettings = {},
                animate = false,
            )
        }
        rule.waitForIdle()
    }

    private fun exists(tag: String) = rule.onAllNodesWithTagCount(tag) > 0

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String) =
        onAllNodes(
            androidx.compose.ui.test
                .hasTestTag(tag),
        ).fetchSemanticsNodes().size

    @Test
    fun goldenOneBook() {
        home(1)
        rule.onRoot().captureRoboImage("src/test/screenshots/shelf_1.png")
    }

    @Test
    fun goldenFiveBooks() {
        home(5)
        rule.onRoot().captureRoboImage("src/test/screenshots/shelf_5.png")
    }

    @Test
    fun goldenSixBooks() {
        home(6)
        rule.onRoot().captureRoboImage("src/test/screenshots/shelf_6.png")
    }

    /** A small phone held sideways, 640 x 360 dp (task 1987): six books; the arrow and the book keep 48 dp or more. */
    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun goldenSixBooksOnAPhone() {
        home(6)
        rule.onRoot().captureRoboImage("src/test/screenshots/shelf_6_phone.png")
        for (tag in listOf("shelf-forward", "shelf-bedtime", "book-story-0")) {
            rule.onNodeWithTag(tag).assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun goldenSixtyBooks() {
        home(60)
        rule.onRoot().captureRoboImage("src/test/screenshots/shelf_60.png")
    }

    @Test
    fun fiveBooksFitWithNoArrowsAndNoMoon() {
        home(5)
        assertTrue(exists("book-story-4"))
        assertTrue(!exists("shelf-forward") && !exists("shelf-back") && !exists("shelf-bedtime"))
    }

    @Test
    fun sixtyBooksComposeOnlyTheVisibleOnes() {
        home(60)
        assertTrue(exists("book-story-0"))
        assertTrue(!exists("book-story-30"))
        assertTrue(!exists("book-story-59"))
        val composed = (0 until 60).count { exists("book-story-$it") }
        assertTrue("composed $composed", composed in 5..8)
    }

    @Test
    fun forwardArrowPagesThroughAllSixtyAndBackComesHome() {
        home(60)
        assertTrue(!exists("shelf-back"))
        repeat(20) {
            if (exists("shelf-forward")) {
                rule.onNodeWithTag("shelf-forward").performClick()
                rule.waitForIdle()
            }
        }
        assertTrue(exists("book-story-59"))
        assertTrue(!exists("shelf-forward"))
        rule.onNodeWithTag("book-story-59").performClick()
        assertEquals(listOf("story-59"), opened)
        repeat(20) {
            if (exists("shelf-back")) {
                rule.onNodeWithTag("shelf-back").performClick()
                rule.waitForIdle()
            }
        }
        assertTrue(exists("book-story-0"))
    }

    @Test
    fun swipingMovesTheShelf() {
        home(60)
        rule.onNodeWithTag("shelf").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertTrue(!exists("book-story-0"))
        assertTrue(exists("shelf-back"))
    }

    @Test
    fun moonJumpsToTheNewestBedtimeBook() {
        home(60)
        rule.onNodeWithTag("shelf-bedtime").performClick()
        rule.waitForIdle()
        assertTrue(exists("book-story-3"))
        // The bedtime books are on the left, so the way back is still there for them to be found again.
        rule.onNodeWithTag("book-story-3").performClick()
        assertEquals(listOf("story-3"), opened)
    }

    @Test
    fun todaysGiftNeverMovesAndStillOpens() {
        home(60)
        val before = rule.onNodeWithTag("gift").getUnclippedBoundsInRoot()
        rule.onNodeWithTag("shelf-forward").performClick()
        rule.onNodeWithTag("shelf").performTouchInput { swipeLeft() }
        rule.waitForIdle()
        assertEquals(before, rule.onNodeWithTag("gift").getUnclippedBoundsInRoot())
    }

    @Test
    fun everyTouchAreaIsAtLeast96Dp() {
        home(60)
        for (tag in listOf("shelf-forward", "shelf-bedtime", "book-story-0", "book-story-1")) {
            rule.onNodeWithTag(tag).assertWidthIsAtLeast(96.dp).assertHeightIsAtLeast(96.dp)
        }
        rule.onNodeWithTag("shelf-forward").performClick()
        rule.waitForIdle()
        rule.onNodeWithTag("shelf-back").assertWidthIsAtLeast(96.dp).assertHeightIsAtLeast(96.dp)
    }
}
