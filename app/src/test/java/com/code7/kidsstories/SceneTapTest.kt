package com.code7.kidsstories

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.content.FriendPlacement
import com.code7.kidsstories.content.Pose
import com.code7.kidsstories.content.PropPlacement
import com.code7.kidsstories.content.Scene
import com.code7.kidsstories.engine.StoryMemory
import com.code7.kidsstories.stage.SceneRefs
import com.code7.kidsstories.stage.SceneView
import com.code7.kidsstories.stage.Stage
import com.code7.kidsstories.stage.TargetRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Real touches on a composed scene: what `onTap` reports, and that `SceneRefs.bounds` follows the drawing. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class SceneTapTest {
    @get:Rule
    val rule = createComposeRule()

    private val scene =
        Scene(
            "pond",
            "day",
            friends = listOf(FriendPlacement("pip", "left", Pose.HAPPY), FriendPlacement("fern", "hidden", Pose.HAPPY)),
            props = listOf(PropPlacement("acorn", 1), PropPlacement("apple", 1)),
        )
    private val taps = mutableListOf<TargetRef?>()
    private val refs = SceneRefs()

    // The stage is 1180 x 820 units on a 1280 x 800 screen: scale 800/820, centred.
    private val k = 800f / 820f
    private val left = (1280f - 1180f * k) / 2f

    private fun tapStage(
        x: Float,
        y: Float,
    ) = rule.onRoot().performTouchInput { click(Offset(left + x * k, y * k)) }

    private fun show() {
        rule.setContent {
            Stage {
                SceneView(
                    scene,
                    StoryMemory(),
                    refs,
                    modifier = Modifier.fillMaxSize(),
                    onTap = { taps += it },
                    animate = false,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun tapsReportTheFriendOrPropUnderTheFingerAndNullOnEmptyStage() {
        show()
        val pip = refs.bounds(TargetRef.Friend("pip"))
        assertNotNull(pip)
        tapStage(pip!!.center.x, pip.center.y)
        // Well outside the drawing but inside the 96 dp area of the acorn at (470, 650).
        val acorn = refs.bounds(TargetRef.Prop("acorn", 0))!!
        tapStage(acorn.center.x + 40f, acorn.center.y)
        tapStage(900f, 80f) // open sky
        assertEquals(listOf(TargetRef.Friend("pip"), TargetRef.Prop("acorn", 0), null), taps)
    }

    @Test
    fun boundsAreLiveStageUnitsAndAHiddenFriendHasNone() {
        show()
        val pip = refs.bounds(TargetRef.Friend("pip"))!!
        // Pip stands at (330, 632); every layer is drawn 1.04 times larger about the stage centre (590, 410).
        val footX = 590f + (330f - 590f) * 1.04f
        val footY = 410f + (632f - 410f) * 1.04f
        assertTrue("foot ($footX, $footY) inside $pip", pip.contains(Offset(footX, footY - 5f)))
        assertTrue(pip.width in 100f..160f)
        assertNull(refs.bounds(TargetRef.Friend("fern")))
        assertNotNull(refs.bounds(TargetRef.Prop("apple", 0)))
        assertNull(refs.bounds(TargetRef.Prop("apple", 1)))
    }
}
