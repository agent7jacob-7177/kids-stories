package com.code7.kidsstories

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.center
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import com.code7.kidsstories.settings.GateMath
import com.code7.kidsstories.settings.GrownUpGate
import com.code7.kidsstories.sound.NoSounds
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.random.Random

/** The question of the grown-up gate: right and wrong answers, Cancel, Back, the digit field. Questions are seeded. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-mdpi")
class GrownUpGateQuestionTest {
    @get:Rule
    val rule = createComposeRule()

    private var opened = 0

    /** The same seed gives the test the questions the gate will ask, in order. */
    private val asked = Random(7)

    private fun gateWithQuestion() {
        rule.mainClock.autoAdvance = false
        rule.setContent { GrownUpGate(onOpen = { opened++ }, sounds = NoSounds, random = Random(7)) }
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(3_100)
        rule.onNodeWithTag("grown-up-gate").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithTag("gate-question").assertExists()
    }

    private fun answer(text: String) {
        rule.onNodeWithTag("gate-answer").performTextInput(text)
        rule.onNodeWithTag("gate-check").performClick()
        rule.waitForIdle()
    }

    @Test
    fun aRightAnswerOpensSettingsExactlyOnce() {
        gateWithQuestion()
        answer(GateMath.nextQuestion(asked).answer.toString())
        assertEquals(1, opened)
        rule.onNodeWithTag("gate-question").assertDoesNotExist()
    }

    @Test
    fun aWrongAnswerClearsTheFieldAndAsksANewQuestion() {
        gateWithQuestion()
        val first = GateMath.nextQuestion(asked)
        answer((first.answer + 1).toString())
        assertEquals(0, opened)
        rule.onNodeWithTag("gate-question").assertExists()
        rule.onNodeWithTag("gate-wrong").assertExists()
        rule.onNodeWithTag("gate-answer").assertTextEquals("")
        // The new question is the second of the sequence: its answer opens the gate, the first one would not.
        answer(GateMath.nextQuestion(asked).answer.toString())
        assertEquals(1, opened)
    }

    @Test
    fun threeWrongAnswersCloseItWithoutOpening() {
        gateWithQuestion()
        repeat(3) { answer((GateMath.nextQuestion(asked).answer + 1).toString()) }
        assertEquals(0, opened)
        rule.onNodeWithTag("gate-question").assertDoesNotExist()
    }

    @Test
    fun cancelClosesAndAReopenedQuestionStartsClean() {
        gateWithQuestion()
        answer((GateMath.nextQuestion(asked).answer + 1).toString())
        rule.onNodeWithTag("gate-answer").performTextInput("12")
        rule.onNodeWithTag("gate-cancel").performClick()
        rule.waitForIdle()
        assertEquals(0, opened)
        rule.onNodeWithTag("gate-question").assertDoesNotExist()

        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("grown-up-gate").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(3_100)
        rule.onNodeWithTag("grown-up-gate").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithTag("gate-question").assertExists()
        rule.onNodeWithTag("gate-answer").assertTextEquals("")
        rule.onNodeWithTag("gate-wrong").assertDoesNotExist()
    }

    @Test
    fun systemBackClosesIt() {
        gateWithQuestion()
        Espresso.pressBack()
        rule.waitForIdle()
        rule.onNodeWithTag("gate-question").assertDoesNotExist()
        assertEquals(0, opened)
    }

    @Test
    fun theFieldTakesOnlyDigitsAndAtMostThree() {
        gateWithQuestion()
        rule.onNodeWithTag("gate-answer").performTextInput("1a2b3456")
        rule.onNodeWithTag("gate-answer").assertTextEquals("123")
    }
}
