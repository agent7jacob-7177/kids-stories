package com.code7.kidsstories.narration

import com.code7.kidsstories.engine.fillIns
import com.code7.kidsstories.settings.AppSettings
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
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

    /** Task 1558: with the name setting at "Aditya", every bundled `{child}` line plays its own clip. */
    @Test
    fun everyChildLineHasAClipForTheNameAditya() = assertEveryChildLineHasAClip("Aditya")

    @Test
    fun aNameTypedWithoutItsCapitalStillFindsItsClips() = assertEveryChildLineHasAClip("aditya")

    private fun assertEveryChildLineHasAClip(name: String) =
        runTest {
            val settings = AppSettings().apply { childName = name }
            val lines =
                childLineTemplates().flatMap { (template, colors) ->
                    colors.map { fillIns(template, settings.childName, it) }
                }
            assertTrue(lines.isNotEmpty(), "no {child} lines found in the bundled stories")

            val said = mutableListOf<String>()
            val read = mutableListOf<String>()
            val narrator =
                ClipNarrator(
                    inner = { RecordingNarrator(said) },
                    clipPlayer = { RecordingPlayer(mutableListOf()) },
                    loadManifest = { manifestFile.readText() },
                    readClip = { path ->
                        File("src/commonMain/composeResources/$path").readBytes().also { read += path }
                    },
                )
            lines.forEach { narrator.say(it, rate = 1f) {} }

            assertEquals(emptyList(), said, "lines that fell back to the platform voice")
            assertEquals(lines.distinct().size, read.distinct().size)
        }

    /** Every `{child}` line the player speaks, with the colours its `{color}` can take (one null when it has none). */
    private fun childLineTemplates(): List<Pair<String, List<String?>>> =
        File("../stories/samples/edited")
            .listFiles { file -> file.extension == "json" }
            .orEmpty()
            .flatMap { file ->
                Json
                    .parseToJsonElement(file.readText())
                    .jsonObject
                    .getValue("pages")
                    .jsonArray
            }.flatMap { page ->
                val help = page.jsonObject.getValue("help").jsonObject
                val colors = help["options"]?.jsonArray.orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
                listOfNotNull(page.jsonObject["text"], help["prompt"], help["after"])
                    .mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    .filter { "{child}" in it }
                    .map { line -> line to if ("{color}" in line) colors else listOf(null) }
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
