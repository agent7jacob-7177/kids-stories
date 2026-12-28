package com.code7.kidsstories.text

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** VoiceOver reads a node that is only marked hidden, so on iOS the words must leave the tree (task 3032). */
@OptIn(ExperimentalTestApi::class)
class HiddenFromReadersIosTest {
    @Test
    fun hiddenWordsAreNotInTheTree() =
        runComposeUiTest {
            setContent { BasicText("?", Modifier.hiddenFromReaders()) }

            assertEquals(0, onAllNodesWithText("?", useUnmergedTree = true).fetchSemanticsNodes().size)
        }
}
