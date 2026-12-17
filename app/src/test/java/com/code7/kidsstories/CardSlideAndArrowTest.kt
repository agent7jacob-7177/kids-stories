package com.code7.kidsstories

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.card.StoryCard
import com.code7.kidsstories.player.CardSlide
import com.code7.kidsstories.player.SlideAway
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The card's slide-away and the next arrow's semantics (task 1372). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1180dp-h820dp-land-mdpi")
class CardSlideAndArrowTest {
    @get:Rule
    val rule = createComposeRule()

    private var away by mutableStateOf(false)

    private fun topOfMarker(): Float =
        rule
            .onNodeWithTag("m")
            .getBoundsInRoot()
            .top.value

    @Test
    fun theCardIsAtHomeThenSlidesAwayAndBackWithTheCssEasing() {
        away = false
        rule.mainClock.autoAdvance = false
        rule.setContent {
            // 1 dp per stage unit on this 1180 dp wide window.
            SlideAway(away = away, stageScale = 1f) { Box(Modifier.testTag("m").size(10.dp)) }
        }
        rule.waitForIdle()
        assertEquals(0f, topOfMarker(), 0.5f)
        rule.runOnIdle { away = true }
        repeat(14) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        } // about the middle of the 450 ms slide
        val middle = topOfMarker()
        assertTrue("mid-slide offset $middle", middle > 40f && middle < CardSlide.AWAY_UNITS + 30f)
        repeat(60) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        assertEquals(CardSlide.AWAY_UNITS, topOfMarker(), 0.5f)
        rule.runOnIdle { away = false }
        repeat(60) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        assertEquals(0f, topOfMarker(), 0.5f)
    }

    private fun setCard(visible: Boolean) =
        rule.setContent {
            Box(Modifier.fillMaxSize()) {
                StoryCard("Hello there", -1, visible, false, {}, {}, {})
                Text("x")
            }
        }

    @Test
    fun aHiddenNextArrowIsNotInTheAccessibilityTree() {
        setCard(false)
        rule.onAllNodesWithContentDescription("Next page").assertCountEquals(0)
        rule.onNodeWithContentDescription("Read this page again").assertExists()
    }

    @Test
    fun aVisibleNextArrowIsAButtonWithAClickAction() {
        setCard(true)
        val config = rule.onNodeWithContentDescription("Next page").fetchSemanticsNode().config
        assertEquals(Role.Button, config[SemanticsProperties.Role])
        assertTrue(SemanticsActions.OnClick in config)
    }
}
