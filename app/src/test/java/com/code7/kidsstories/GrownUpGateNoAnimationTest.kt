package com.code7.kidsstories

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.code7.kidsstories.settings.GrownUpGate
import com.code7.kidsstories.sound.NoSounds
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The gate keeps its 3 s when the system turns animations off. Android's "remove animations" sets the animator
 * duration scale to 0, and Compose then ends every animation on its first frame. The ring's animation used to time
 * the hold, so on such a tablet any press opened settings (review of task 1340, seen on the tablet emulator).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class GrownUpGateNoAnimationTest {
    private object NoMotion : MotionDurationScale {
        override val scaleFactor = 0f
    }

    @get:Rule
    val rule = createComposeRule(effectContext = NoMotion)

    private var opened = 0

    private fun gate() {
        rule.mainClock.autoAdvance = false
        rule.setContent { GrownUpGate(onOpen = { opened++ }, sounds = NoSounds) }
    }

    @Test
    fun aShortHoldDoesNothingWithAnimationsOff() {
        gate()
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1_500)
        assertEquals(0, opened)
        rule.onNodeWithTag("grown-up-gate").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithTag("gate-question").assertDoesNotExist()
        assertEquals(0, opened)
    }

    @Test
    fun threeSecondsStillShowTheQuestionWithAnimationsOff() {
        gate()
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(2_000)
        rule.onNodeWithTag("gate-question").assertDoesNotExist()
        rule.mainClock.advanceTimeBy(1_100)
        rule.onNodeWithTag("gate-question").assertExists()
        assertEquals(0, opened)
    }
}
