package com.code7.kidsstories

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.code7.kidsstories.settings.GrownUpGate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** TalkBack sends accessibility actions, not a finger, so the lock needs both (task 3049). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GrownUpGateScreenReaderTest {
    @get:Rule
    val rule = createComposeRule()

    private fun question() = rule.onNodeWithText("Grown-ups: what is", substring = true)

    @Test
    fun doubleTapAndHoldOpensTheQuestion() {
        rule.setContent { GrownUpGate(onOpen = {}) }
        rule.onNodeWithTag("grown-up-gate").performSemanticsAction(SemanticsActions.OnLongClick)
        question().assertExists()
    }

    @Test
    fun doubleTapOnlyShowsTheHintAndSaysItOnce() {
        rule.setContent { GrownUpGate(onOpen = {}) }
        rule
            .onNodeWithTag("grown-up-gate")
            .assertHasClickAction()
            .performSemanticsAction(SemanticsActions.OnClick)
        question().assertDoesNotExist()
        rule
            .onNodeWithText("Grown-ups: hold for 3 seconds")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
    }
}
