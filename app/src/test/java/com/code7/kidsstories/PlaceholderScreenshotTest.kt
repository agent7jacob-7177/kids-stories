package com.code7.kidsstories

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Golden of the placeholder screen on a 1280x800 dp tablet in landscape. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class PlaceholderScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun placeholderScreen() {
        rule.setContent { App() }
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodes(hasText("The Snowy Surprise")).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Pip & Friends").assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/placeholder_tablet_landscape.png")
    }
}
