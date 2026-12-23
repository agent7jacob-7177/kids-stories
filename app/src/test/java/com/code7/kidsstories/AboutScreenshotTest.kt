package com.code7.kidsstories

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.code7.kidsstories.settings.AboutScreen
import com.code7.kidsstories.settings.GrownUpGate
import com.code7.kidsstories.settings.LicenceScreen
import com.code7.kidsstories.sound.NoSounds
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/** Goldens of the gate's question, About and a licence page: a tablet and the small window of the window tests. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
@OptIn(ExperimentalRoborazziApi::class)
class AboutScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private fun question(name: String) {
        rule.mainClock.autoAdvance = false
        rule.setContent { GrownUpGate(onOpen = {}, sounds = NoSounds, random = Random(7)) }
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(3_100)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        captureScreenRoboImage("src/test/screenshots/$name.png")
    }

    private fun about(name: String) {
        rule.setContent { AboutScreen(onBack = {}, onLicence = {}, sounds = NoSounds, version = "1.0.0") }
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun licence(name: String) {
        rule.setContent { LicenceScreen("Andika-OFL", onBack = {}, sounds = NoSounds) }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun questionTablet() = question("gate_question_tablet")

    @Test
    @Config(qualifiers = "w600dp-h900dp-port-mdpi")
    fun questionSmall() = question("gate_question_small")

    /** On a phone held sideways the whole question is low enough to stand above the keyboard (task 1987). */
    @Test
    @Config(qualifiers = "w640dp-h360dp-land-mdpi")
    fun questionPhone() {
        question("gate_question_phone")
        val box = rule.onNodeWithTag("gate-question").fetchSemanticsNode().boundsInWindow
        assertTrue("the question is ${box.height} dp high", box.height <= 140f)
        listOf("gate-cancel", "gate-check").forEach { rule.onNodeWithTag(it).assertHeightIsAtLeast(48.dp) }
        listOf("Cancel", "Check").forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            rule
                .onNodeWithText(
                    label,
                    useUnmergedTree = true,
                ).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                    it(layouts)
                }
            assertEquals("$label on one line", 1, layouts.single().lineCount)
            val l = layouts.single()
            assertTrue(
                "$label is cut off: ${l.getLineRight(0)} in ${l.size}",
                l.getLineRight(0) - l.getLineLeft(0) <= l.size.width + 1f,
            )
        }
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun aboutTablet() = about("about_tablet")

    @Test
    @Config(qualifiers = "w600dp-h900dp-port-mdpi")
    fun aboutSmall() = about("about_small")

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun licenceTablet() = licence("licence_tablet")

    @Test
    @Config(qualifiers = "w600dp-h900dp-port-mdpi")
    fun licenceSmall() = licence("licence_small")
}
