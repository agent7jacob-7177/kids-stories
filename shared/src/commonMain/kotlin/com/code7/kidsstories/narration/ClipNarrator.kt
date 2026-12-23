package com.code7.kidsstories.narration

import com.code7.kidsstories.narration.internal.ClipPlayerProvider
import com.code7.kidsstories.pack.PackClipRef
import com.code7.kidsstories.pack.PackStore
import com.code7.kidsstories.resources.Res
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private typealias LineMap = Map<String, PackClipRef>

/**
 * Pre-rendered narration with word timings. The manifest is a JSON blob in compose resources keyed by the exact
 * spoken text (normalised: trim, collapse whitespace runs). [inner] is the platform narrator for any text
 * without a clip.
 *
 * Bedtime story clips are already slowed to 0.85x and aligned after the stretch, so play them at 1.0.
 * The `common/` clips are rendered once at normal pace, so in bedtime stories (a `rate` below 1f reaches [say]) the
 * player slows them to [BEDTIME_COMMON_RATE].
 */
class ClipNarrator(
    private val inner: () -> Narrator = { platformNarrator() },
    private val clipPlayer: () -> ClipPlayer = { ClipPlayerProvider.provide() },
    private val loadManifest: suspend () -> String = { Res.readBytes("files/voice/manifest.json").decodeToString() },
    private val readClip: suspend (String) -> ByteArray = { path -> Res.readBytes(path) },
    private val packs: PackStore? = null,
    /** The family pack's store (task 1974): its clips are used like downloaded ones, after them. */
    private val family: PackStore? = null,
) : Narrator {
    /** Loaded once, cached. */
    private var index: Map<String, ClipEntry>? = null

    /**
     * Speak [text]. [rate] only tells whether this is a bedtime story (below 1f): story clips are at their baked
     * pace, `common/` clips are slowed to [BEDTIME_COMMON_RATE] then. Fires [onWord] with the index of each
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
        val entry = idx[normalise(text)] ?: packClip(text)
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
            val clipBytes = clipBytes(entry)
            clipPlayer().play(clipBytes, words, clipRate(entry, rate), onWord)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            // A missing clip or failed playback — fall back to platform narrator.
            inner().say(text, rate, onWord)
        }
    }

    /**
     * Plays word [wordIndex] of a line that has a clip as just that word's span of the clip; any other line (no clip,
     * no timing for that word, unreadable clip or failed playback) goes to the platform narrator's [sayWord].
     */
    override suspend fun sayWord(
        text: String,
        wordIndex: Int,
        rate: Float,
    ) {
        stop()
        val idx = index ?: loadIndex().also { index = it }
        val entry = idx[normalise(text)] ?: packClip(text)
        val span = entry?.words?.getOrNull(wordIndex)
        if (entry == null || span == null || span.size < 2) {
            inner().sayWord(text, wordIndex, rate)
            return
        }
        try {
            val clipBytes = clipBytes(entry)
            clipPlayer().playSpan(clipBytes, span[0], span[1], clipRate(entry, rate))
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            inner().sayWord(text, wordIndex, rate)
        }
    }

    /** A downloaded story's clip for [text] (`docs/PACK_FORMAT.md` section 3.2), or null. Bundled clips win. */
    private fun packClip(text: String): ClipEntry? {
        val own = packs?.voiceLines()
        val extra = family?.voiceLines()
        if (own == null && extra == null) return null
        // voiceLines() returns a new map after an install; normalise its keys the way the bundled ones are.
        val normalised =
            packLines?.takeIf { it.first === own && it.second === extra }?.third
                ?: ((extra.orEmpty() + own.orEmpty()).mapKeys { normalise(it.key) }).also {
                    packLines = Triple(own, extra, it)
                }
        return normalised[normalise(text)]?.let {
            ClipEntry(file = it.path, duration = 0.0, words = it.words, downloaded = true)
        }
    }

    private var packLines: Triple<LineMap?, LineMap?, LineMap>? = null

    private suspend fun clipBytes(entry: ClipEntry): ByteArray =
        if (entry.downloaded) {
            (packs ?: family)!!.readClip(
                PackClipRef(entry.file, entry.words),
            )
        } else {
            readClip("files/voice/${entry.file}")
        }

    /** 0.85 for a `common/` clip in a bedtime story, else 1.0. */
    private fun clipRate(
        entry: ClipEntry,
        rate: Float,
    ): Float = if (rate < 1f && entry.file.startsWith(COMMON_PREFIX)) BEDTIME_COMMON_RATE else 1f

    /**
     * The manifest's clips, keyed by normalised spoken text. A missing or unreadable manifest gives an empty map, so
     * every line falls back to the platform voice instead of failing; it is not retried.
     */
    private suspend fun loadIndex(): Map<String, ClipEntry> =
        try {
            MANIFEST_JSON.decodeFromString(Manifest.serializer(), loadManifest()).clips.mapKeys { normalise(it.key) }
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
     * every run of internal whitespace to a single space. Case is ignored on both sides, so a name typed in lower case
     * still finds its clip.
     */
    private fun normalise(text: String): String = text.trim().replace(WHITESPACE_RUN, " ").lowercase()

    /** What a clip entry looks like. */
    @Serializable
    private data class ClipEntry(
        val file: String,
        val duration: Double,
        val words: List<List<Double>>,
        val downloaded: Boolean = false,
    )

    /** Only the clips are read; `voice` (with its nested render settings) and `notes` are for people. */
    @Serializable
    private data class Manifest(
        val version: Int = 1,
        val clips: Map<String, ClipEntry>,
    )

    companion object {
        /** Playback speed of the shared `common/` clips in bedtime stories. */
        const val BEDTIME_COMMON_RATE = 0.85f

        private const val COMMON_PREFIX = "common/"

        /** Any run of whitespace, collapsed to one space as in the manifest keys. */
        private val WHITESPACE_RUN = Regex("\\s+")

        /** Lenient about the fields the app does not read, so a richer `voice` block never breaks narration. */
        private val MANIFEST_JSON = Json { ignoreUnknownKeys = true }
    }
}

/** Platform audio player that plays a clip from bytes and fires onWord at each word timing. */
interface ClipPlayer {
    /**
     * Play [clipBytes] (AAC-LC .m4a) and fire [onWord] with the index of each word as it is spoken,
     * using [wordTimings] for the start/end seconds of each word (in clip time, whatever the [rate]).
     * [rate] is the playback speed; `1f` leaves the player's speed untouched.
     */
    suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        rate: Float = 1f,
        onWord: (index: Int) -> Unit,
    )

    /**
     * Play only the part of [clipBytes] from [startS] to [endS] (clip seconds), then stop; no word callbacks.
     * [rate] is as in [play]. Returns when the span has played, or on [stop].
     */
    suspend fun playSpan(
        clipBytes: ByteArray,
        startS: Double,
        endS: Double,
        rate: Float = 1f,
    )

    /** Cancel playback immediately. */
    fun stop()
}
