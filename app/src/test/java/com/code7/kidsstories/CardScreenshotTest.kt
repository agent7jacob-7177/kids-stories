package com.code7.kidsstories

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.card.StoryCard
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Page
import com.code7.kidsstories.content.Story
import com.code7.kidsstories.engine.StoryMemory
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.SceneView
import com.code7.kidsstories.stage.Stage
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
 * The story card on a real scene, for real pages of the bundled stories. The goldens are `card_*.png`;
 * docs/design/card/ has each next to the prototype's own shot of the same page (`make_compare.py`).
 * The clock is paused, so the arrow's nudge never starts and every golden is the arrow at rest.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class CardScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()

    private fun golden(
        name: String,
        storyId: String,
        pageId: String,
        highlighted: Int,
        nextVisible: Boolean,
    ) {
        val story: Story = runBlocking { repository.story(storyId) }
        val page: Page = story.pages.first { it.id == pageId }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Stage {
                SceneView(page.scene, StoryMemory(), SceneRefs(), modifier = Modifier.fillMaxSize(), animate = false)
                StoryCard(
                    text = page.text,
                    highlightedWord = highlighted,
                    nextVisible = nextVisible,
                    bedtime = story.mode == com.code7.kidsstories.content.StoryMode.BEDTIME,
                    onNext = {},
                    onSpeak = {},
                    onWordTap = {},
                )
            }
        }
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/card_$name.png")
    }

    @Test
    fun pageWithWordThreeHighlighted() = golden("page", "pips-big-paddle", "p1", 3, false)

    @Test
    fun sameWithTheNextArrow() = golden("next", "pips-big-paddle", "p1", 3, true)

    @Test
    fun bedtimeStyle() = golden("bedtime", "goodnight-bo", "p1", 3, true)

    @Test
    fun longPageWraps() = golden("long", "goodnight-bo", "p4b", 11, false)

    @Test
    fun wordTapsReportTheirIndex() {
        val taps = mutableListOf<Int>()
        var nexts = 0
        var speaks = 0
        rule.setContent {
            Stage {
                StoryCard(
                    text = "Pip the duckling wants to cross",
                    highlightedWord = -1,
                    nextVisible = true,
                    onNext = { nexts++ },
                    onSpeak = { speaks++ },
                    onWordTap = { taps += it },
                )
            }
        }
        // The stage is 1180 x 820 units shown at 800 / 820 on a 1280 x 800 screen, centred; the card is 128+ units
        // tall at the bottom, so its middle is about 78 units above the bottom edge.
        val k = 800f / 820f
        val left = (1280f - 1180f * k) / 2
        val y = (820f - 78f) * k

        fun tapAt(unitsX: Float) = rule.onRoot().performTouchInput { click(Offset(left + unitsX * k, y)) }
        tapAt(430f)
        assertEquals(listOf(3), taps) // "Pip the duckling wants": 430 units in is inside "wants"
        tapAt(1100f)
        assertEquals(1, nexts)
        tapAt(80f)
        assertEquals(1, speaks)
    }
}
