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
@Suppress("TooManyFunctions")
class ClipNarrator(
    private val inner: () -> Narrator = { platformNarrator() },
    private val clipPlayer: () -> ClipPlayer = { ClipPlayerProvider.provide() },
    private val loadManifest: suspend () -> String = { Res.readBytes("files/voice/manifest.json").decodeToString() },
    private val readClip: suspend (String) -> ByteArray = { path -> Res.readBytes(path) },
    private val packs: PackStore? = null,
    /** The family pack's store (task 1974): its clips are used like downloaded ones, after them. */
    private val family: PackStore? = null,
    /** Whether the story with this id is a bedtime story (its clips are slowed), or null when unknown (task 2235). */
    private val isBedtime: suspend (storyId: String) -> Boolean? = { null },
) : Narrator {
    private var story: String? = null

    override fun startStory(storyId: String?) = run { story = storyId }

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
        val entry = find(text)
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
        val entry = find(text)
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

    /**
     * The clip for [text] in the story that is playing: its own clips first, then the bundled ones, then any other
     * story's (task 2235). Without a story it is the bundled one, then a downloaded one.
     */
    private suspend fun find(text: String): ClipEntry? {
        val idx = index ?: loadIndex().also { index = it }
        val key = normalise(text)
        val (byStory, any) = packLines()
        val own = story?.let { byStory[it]?.get(key) }
        return if (own != null) {
            ClipEntry(own.path, 0.0, own.words, downloaded = true, story = story)
        } else {
            idx[key]
                ?: any[key]?.let {
                    ClipEntry(
                        it.second.path,
                        0.0,
                        it.second.words,
                        downloaded = true,
                        story = it.first,
                    )
                }
        }
    }

    private var packLines:
        Triple<Any?, Any?, Pair<Map<String, Map<String, PackClipRef>>, Map<String, Pair<String, PackClipRef>>>>? =
        null

    /** Downloaded clips by story, and flat by line (with the story each came from), keys normalised. */
    private fun packLines(): Pair<Map<String, Map<String, PackClipRef>>, Map<String, Pair<String, PackClipRef>>> {
        val own = packs?.voiceLinesByStory()
        val extra = family?.voiceLinesByStory()
        packLines?.takeIf { it.first === own && it.second === extra }?.let { return it.third }
        val byStory = LinkedHashMap<String, Map<String, PackClipRef>>()
        val flat = LinkedHashMap<String, Pair<String, PackClipRef>>()
        for (source in listOf(own, extra)) {
            for ((id, lines) in source.orEmpty()) {
                val norm = lines.mapKeys { normalise(it.key) }
                byStory[id] = norm + byStory[id].orEmpty()
                for ((k, v) in norm) if (k !in flat) flat[k] = id to v
            }
        }
        return (byStory to flat).also { packLines = Triple(own, extra, it) }
    }

    private suspend fun clipBytes(entry: ClipEntry): ByteArray =
        if (entry.downloaded) {
            (packs ?: family)!!.readClip(
                PackClipRef(entry.file, entry.words),
            )
        } else {
            readClip("files/voice/${entry.file}")
        }

    /**
     * Playback speed: a `common/` clip is at day pace, a story clip at the pace of the story it belongs to (0.85 when
     * that one is a bedtime story). In a bedtime story (a `rate` below 1f) a day-pace clip plays at 0.85, in a day
     * story a bedtime clip at 1/0.85. A clip of unknown pace counts as the playing story's own.
     */
    private suspend fun clipRate(
        entry: ClipEntry,
        rate: Float,
    ): Float {
        val bedtime = rate < 1f
        val owner = entry.story ?: entry.file.substringBefore('/', "").takeIf { !entry.downloaded && it.isNotEmpty() }
        val clipBedtime =
            when {
                entry.file.startsWith(COMMON_PREFIX) -> false
                owner == null || owner == story -> bedtime
                else -> isBedtime(owner) ?: bedtime
            }
        return when {
            clipBedtime == bedtime -> 1f
            bedtime -> BEDTIME_COMMON_RATE
            else -> 1f / BEDTIME_COMMON_RATE
        }
    }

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
        /** The story a downloaded clip belongs to. */
        val story: String? = null,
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
