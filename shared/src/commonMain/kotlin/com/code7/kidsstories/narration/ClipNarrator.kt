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
        val idx: Map<String, ClipEntry> =
            index ?: run {
                val loaded = loadManifest()
                val parsed = Json.decodeFromString(Manifest.serializer(), loaded).clips
                index = parsed
                parsed
            }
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
        val clipBytes = readClip("files/voice/${entry.file}")
        try {
            clipPlayer().play(clipBytes, words, onWord)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // Playback failed — fall back to platform narrator.
            inner().say(text, rate, onWord)
        }
    }

    override fun stop() {
        clipPlayer().stop()
    }

    /**
     * Normalise [text] the same way the manifest keys are built: trim leading/trailing whitespace, then collapse
     * every run of internal whitespace to a single space.
     */
    private fun normalise(text: String): String = text.trim().replace(Regex("\\s+"), " ")

    /** What a clip entry looks like. */
    @Serializable
    private data class ClipEntry(
        val file: String,
        val duration: Double,
        val words: List<List<Double>>,
    )

    @Serializable
    private data class Manifest(
        val version: Int,
        val voice: Map<String, String>,
        val notes: String,
        val clips: Map<String, ClipEntry>,
    )

    /**
     * Platform-specific clip player: expect/actual for Android MediaPlayer and iOS AVAudioPlayer.
     * Reads the clip from bytes, plays it, and fires onWord at each word timing.
     */
    companion object {
        @Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
        fun clipPlayer(): ClipPlayer = ClipPlayerProvider.provide()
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
