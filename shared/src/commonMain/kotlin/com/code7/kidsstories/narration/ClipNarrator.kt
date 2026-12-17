package com.code7.kidsstories.narration

import com.code7.kidsstories.narration.internal.ClipPlayerProvider
import com.code7.kidsstories.resources.Res
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Pre-rendered narration with word timings. The manifest is a JSON blob in compose resources keyed by the exact
 * spoken text (normalised: trim, collapse whitespace runs). [inner] is the platform narrator for any text
 * without a clip.
 *
 * Bedtime story clips are already slowed to 0.85x and aligned after the stretch, so play them at 1.0.
 * The common hint clip is at normal pace.
 */
class ClipNarrator(
    private val inner: () -> Narrator = { platformNarrator() },
    private val clipPlayer: () -> ClipPlayer = { ClipPlayerProvider.provide() },
    private val loadManifest: suspend () -> String = { Res.readBytes("files/voice/manifest.json").decodeToString() },
    private val readClip: suspend (String) -> ByteArray = { path -> Res.readBytes(path) },
) : Narrator {
    /** Loaded once, cached. */
    private var index: Map<String, ClipEntry>? = null

    /**
     * Speak [text] at [rate] (ignored — clips are at their baked pace). Fires [onWord] with the index of each
     * word as it is spoken, and `-1` when the line ends. Falls back to the platform narrator for any text
     * without a clip.
     */
    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        stop()
        val idx = index ?: loadIndex().also { index = it }
        val entry = idx[normalise(text)]
        if (entry == null) {
            inner().say(text, rate, onWord)
            return
        }
        val words = entry.words
        if (words.isEmpty()) {
            // No timings — fall back to platform narrator.
            inner().say(text, rate, onWord)
            return
        }
        try {
            val clipBytes = readClip("files/voice/${entry.file}")
            clipPlayer().play(clipBytes, words, onWord)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // A missing clip or failed playback — fall back to platform narrator.
            inner().say(text, rate, onWord)
        }
    }

    /**
     * The manifest's clips, keyed by normalised spoken text. A missing or unreadable manifest gives an empty map, so
     * every line falls back to the platform voice instead of failing; it is not retried.
     */
    private suspend fun loadIndex(): Map<String, ClipEntry> =
        try {
            MANIFEST_JSON.decodeFromString(Manifest.serializer(), loadManifest()).clips
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            emptyMap()
        }

    override fun stop() {
        clipPlayer().stop()
    }

    /**
     * Normalise [text] the same way the manifest keys are built: trim leading/trailing whitespace, then collapse
     * every run of internal whitespace to a single space.
     */
    private fun normalise(text: String): String = text.trim().replace(WHITESPACE_RUN, " ")

    /** What a clip entry looks like. */
    @Serializable
    private data class ClipEntry(
        val file: String,
        val duration: Double,
        val words: List<List<Double>>,
    )

    /** Only the clips are read; `voice` (with its nested render settings) and `notes` are for people. */
    @Serializable
    private data class Manifest(
        val version: Int = 1,
        val clips: Map<String, ClipEntry>,
    )

    private companion object {
        /** Any run of whitespace, collapsed to one space as in the manifest keys. */
        val WHITESPACE_RUN = Regex("\\s+")

        /** Lenient about the fields the app does not read, so a richer `voice` block never breaks narration. */
        val MANIFEST_JSON = Json { ignoreUnknownKeys = true }
    }
}

/** Platform audio player that plays a clip from bytes and fires onWord at each word timing. */
interface ClipPlayer {
    /**
     * Play [clipBytes] (AAC-LC .m4a) and fire [onWord] with the index of each word as it is spoken,
     * using [wordTimings] for the start/end seconds of each word.
     */
    suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        onWord: (index: Int) -> Unit,
    )

    /** Cancel playback immediately. */
    fun stop()
}
