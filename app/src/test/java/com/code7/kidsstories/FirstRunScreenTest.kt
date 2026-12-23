package com.code7.kidsstories

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.code7.kidsstories.settings.FirstRunScreen
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Task 1984: the first-run name screen is one field, one Save and one Skip, with no grown-up question. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class FirstRunScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private fun show(done: MutableList<String>) = rule.setContent { FirstRunScreen(onDone = { done += it }) }

    @Test
    fun savingGivesTheTypedName() {
        val done = mutableListOf<String>()
        show(done)
        rule.onNodeWithTag("first-run-name").performTextInput("Zoe")
        rule.onNodeWithTag("first-run-save").performClick()
        assertEquals(listOf("Zoe"), done)
    }

    @Test
    fun skippingGivesAnEmptyNameWhichMeansFriend() {
        val done = mutableListOf<String>()
        show(done)
        rule.onNodeWithTag("first-run-skip").performClick()
        assertEquals(listOf(""), done)
    }

    @Test
    fun onlyNameCharactersAreKept() {
        val done = mutableListOf<String>()
        show(done)
        rule.onNodeWithTag("first-run-name").performTextInput("Z0o!<>e")
        rule.onNodeWithTag("first-run-save").performClick()
        assertEquals(listOf("Zoe"), done)
    }

    @Test
    fun noGateQuestionAndNothingElseToDo() {
        show(mutableListOf())
        rule.onNodeWithTag("first-run-title").assertIsDisplayed()
        rule.onNodeWithText("×", substring = true).assertDoesNotExist()
        rule.onNodeWithTag("first-run-skip").assertIsDisplayed()
        rule.onNodeWithTag("first-run-save").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun onAShortPhoneEveryControlIsVisibleAndBigEnough() {
        show(mutableListOf())
        for (tag in listOf("first-run-name", "first-run-save", "first-run-skip")) {
            rule.onNodeWithTag(tag).assertIsDisplayed()
            val bounds = rule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            val high = bounds.bottom.value - bounds.top.value
            assertTrue("$tag is $high dp high", high >= 48f)
        }
        rule.onRoot().captureRoboImage("src/test/screenshots/first_run_phone.png")
    }

    @Test
    fun onATablet() {
        show(mutableListOf())
        rule.onRoot().captureRoboImage("src/test/screenshots/first_run_tablet.png")
    }
}
