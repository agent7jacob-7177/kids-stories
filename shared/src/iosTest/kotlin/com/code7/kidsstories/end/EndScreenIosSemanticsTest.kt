package com.code7.kidsstories.end

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.player.LocalAnimateScene
import com.code7.kidsstories.sound.NoSounds
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** The path dots must be out of VoiceOver's tree: the line above them says the count (task 3032). */
@OptIn(ExperimentalTestApi::class)
class EndScreenIosSemanticsTest {
    @Test
    fun pathDotsAreNotInTheTree() {
        val repository = ContentRepository()
        val kit = runBlocking { repository.kit() }
        val story = runBlocking { repository.story("goodnight-bo") }
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalAnimateScene provides false) {
                    EndScreen(
                        story = story,
                        path = "0",
                        pathsFound = setOf("0"),
                        allPaths = listOf("0", "1"),
                        onReadAgain = {},
                        onHome = {},
                        sounds = NoSounds,
                        kit = kit,
                        animate = false,
                    )
                }
            }
            waitForIdle()

            assertEquals(0, onAllNodesWithContentDescription("Path found").fetchSemanticsNodes().size)
            assertEquals(0, onAllNodesWithContentDescription("Path not found").fetchSemanticsNodes().size)
        }
    }
}
