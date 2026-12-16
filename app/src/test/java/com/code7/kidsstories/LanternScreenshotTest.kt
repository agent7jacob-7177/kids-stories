package com.code7.kidsstories

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.art.generated.ArtGeometry
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.help.HelpTimings
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.player.StoryScreen
import com.code7.kidsstories.progress.InMemoryProgressStore
import com.code7.kidsstories.sound.NoSounds
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Bedtime lantern dim on goodnight-bo p5 (task 1339): tapping the lantern completes the tap help, darkens the lantern
 * glass, and dims its halo to alpha .3.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class LanternScreenshotTest {
    @get:Rule
    val rule = createComposeRule()

    private val repository = ContentRepository()

    private object QuickNarrator : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = onWord(-1)

        override fun stop() = Unit
    }

    private fun stageToScreen(
        stageX: Float,
        stageY: Float,
    ): Offset {
        val layerX = 590f + (stageX - 590f) * 1.04f
        val layerY = 410f + (stageY - 410f) * 1.04f
        val k = 800f / ArtGeometry.STAGE_H
        val left = (1280f - ArtGeometry.STAGE_W * k) / 2f
        return Offset(left + layerX * k, layerY * k)
    }

    private fun pixelLuminance(
        bitmap: android.graphics.Bitmap,
        pt: Offset,
    ): Float =
        androidx.compose.ui.graphics
            .Color(bitmap.getPixel(pt.x.toInt(), pt.y.toInt()))
            .luminance()

    @Test
    fun goodnightBoP5LanternDimsAfterTapHelp() {
        val story = runBlocking { repository.story("goodnight-bo") }
        val kit = runBlocking { repository.kit() }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalAnimateScene provides false) {
                StoryScreen(
                    story = story.copy(start = "p5"),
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

        val lanternBase =
            ArtGeometry.SETTINGS
                .getValue("forest")
                .zones
                .getValue("ground")
                .first()
        val lanternGeo = ArtGeometry.PROPS.getValue("lantern")
        val glassScreen = stageToScreen(lanternBase.x - 8f, lanternBase.y - 60f)
        val haloScreen = stageToScreen(lanternBase.x, lanternBase.y - 126f)
        val beforeBitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val beforeGlass = pixelLuminance(beforeBitmap, glassScreen)
        val beforeHalo = pixelLuminance(beforeBitmap, haloScreen)

        val tapTarget = stageToScreen(lanternBase.x, lanternBase.y - lanternGeo.h / 2f)
        rule.onRoot().performTouchInput { click(tapTarget) }
        rule.mainClock.advanceTimeBy(3_000)
        rule.waitForIdle()

        rule.onNodeWithText("The light is soft and low now.").assertExists()
        val afterBitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        val afterGlass = pixelLuminance(afterBitmap, glassScreen)
        val afterHalo = pixelLuminance(afterBitmap, haloScreen)
        assertTrue("Expected lantern glass luminance to drop ($beforeGlass -> $afterGlass)", afterGlass < beforeGlass)
        assertTrue("Expected lantern halo luminance to drop ($beforeHalo -> $afterHalo)", afterHalo < beforeHalo)

        rule.onRoot().captureRoboImage("src/test/screenshots/lantern_dim.png")
    }
}
