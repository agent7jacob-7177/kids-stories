package com.code7.kidsstories.narration

import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * ClipNarrator against the real bundled manifest written by `tools/voice/narrate.py`, not a hand-written one. Its
 * `voice` block holds a nested `settings` object, which a strict decoder rejected, so every line threw before the
 * clip lookup (found in the review of task 1392).
 */
class ClipNarratorManifestTest {
    private val manifestFile = File("src/commonMain/composeResources/files/voice/manifest.json")

    @Test
    fun realManifestDecodesAndTheCommonLineHitsItsClip() =
        runTest {
            assertTrue(manifestFile.isFile, "missing ${manifestFile.absolutePath}")
            val said = mutableListOf<String>()
            val played = mutableListOf<List<List<Double>>>()
            val narrator =
                ClipNarrator(
                    inner = { RecordingNarrator(said) },
                    clipPlayer = { RecordingPlayer(played) },
                    loadManifest = { manifestFile.readText() },
                    readClip = { ByteArray(0) },
                )
            narrator.say("Let's do it together!", rate = 1f) {}
            assertEquals(emptyList(), said)
            assertEquals(1, played.size)
            assertEquals(4, played.single().size)
        }

    @Test
    fun unreadableManifestFallsBackToThePlatformVoiceForEveryLine() =
        runTest {
            val said = mutableListOf<String>()
            val played = mutableListOf<List<List<Double>>>()
            var loads = 0
            val narrator =
                ClipNarrator(
                    inner = { RecordingNarrator(said) },
                    clipPlayer = { RecordingPlayer(played) },
                    loadManifest = {
                        loads++
                        "{ not json"
                    },
                    readClip = { ByteArray(0) },
                )
            narrator.say("Let's do it together!", rate = 1f) {}
            narrator.say("Hello", rate = 1f) {}
            assertEquals(listOf("Let's do it together!", "Hello"), said)
            assertEquals(0, played.size)
            assertEquals(1, loads)
        }

    @Test
    fun missingClipFileFallsBackToThePlatformVoice() =
        runTest {
            val said = mutableListOf<String>()
            val played = mutableListOf<List<List<Double>>>()
            val narrator =
                ClipNarrator(
                    inner = { RecordingNarrator(said) },
                    clipPlayer = { RecordingPlayer(played) },
                    loadManifest = { manifestFile.readText() },
                    readClip = { path -> error("no clip at $path") },
                )
            narrator.say("Let's do it together!", rate = 1f) {}
            assertEquals(listOf("Let's do it together!"), said)
            assertEquals(0, played.size)
        }
}

private class RecordingPlayer(
    private val played: MutableList<List<List<Double>>>,
) : ClipPlayer {
    override suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        played += wordTimings
        onWord(-1)
    }

    override suspend fun playSpan(
        clipBytes: ByteArray,
        startS: Double,
        endS: Double,
        rate: Float,
    ) = Unit

    override fun stop() = Unit
}

private class RecordingNarrator(
    private val said: MutableList<String>,
) : Narrator {
    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        said += text
        onWord(-1)
    }

    override fun stop() = Unit
}
