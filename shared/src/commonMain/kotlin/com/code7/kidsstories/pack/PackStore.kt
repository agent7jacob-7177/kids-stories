@file:Suppress(
    "ReturnCount",
    "MagicNumber",
    "TooManyFunctions",
    "ThrowsCount",
    "CyclomaticComplexMethod",
    "LoopWithTooManyJumpStatements",
    "NestedBlockDepth",
    "ComplexCondition",
    "SwallowedException",
)

package com.code7.kidsstories.pack

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okio.ByteString.Companion.encodeUtf8
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath

/**
 * What is on the device (`docs/PACK_FORMAT.md` section 6). Layout under [root]:
 * `index.json` (the applied index), `installed.json`, `meta.json`, `stories/<id>-<sha8>/` and `tmp/`.
 *
 * Everything the shelf, the schedule and the player read comes from here and from the bundled stories. A file
 * becomes visible only through an atomic rename, so a crash leaves at worst leftovers in `tmp/`.
 */
class PackStore(
    rootPath: String,
    internal val fs: FileSystem = FileSystem.SYSTEM,
) {
    internal val root: Path = rootPath.toPath()
    internal val tmp: Path = root / "tmp"
    private val storiesDir: Path = root / "stories"
    private val indexFile: Path = root / "index.json"
    private val installedFile: Path = root / "installed.json"
    private val metaFile: Path = root / "meta.json"

    private var installedCache: InstalledState? = null
    private var indexCache: PackIndex? = null
    private var storyVoiceCache: Map<String, Map<String, PackClipRef>>? = null
    private val revisionFlow = MutableStateFlow(0)

    /** Goes up every time what is installed or applied changes, so a screen can reload its list. */
    val revision: StateFlow<Int> get() = revisionFlow

    /** The state on disk. A missing, unreadable or damaged file is an empty state (a fresh install or Build 3 data). */
    fun installed(): InstalledState =
        installedCache
            ?: (
                readJson(installedFile, InstalledState.serializer())?.takeIf { it.format == INSTALLED_FORMAT }
                    ?: InstalledState()
            ).also { installedCache = it }

    /** The applied index, or null when none was applied (the app then has only its bundled stories). */
    fun appliedIndex(): PackIndex? =
        indexCache
            ?: readJson(
                indexFile,
                PackIndex.serializer(),
            )?.takeIf { it.format == INDEX_FORMAT }?.also { indexCache = it }

    internal fun meta(): PackMeta = readJson(metaFile, PackMeta.serializer()) ?: PackMeta()

    internal fun saveMeta(meta: PackMeta): Boolean = writeJson(metaFile, PackMeta.serializer(), meta)

    private fun <T> readJson(
        file: Path,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): T? =
        try {
            if (fs.exists(file)) PackJson.decodeFromString(serializer, fs.read(file) { readUtf8() }) else null
        } catch (ignored: IOException) {
            null
        } catch (ignored: kotlinx.serialization.SerializationException) {
            null
        } catch (ignored: IllegalArgumentException) {
            null
        }

    /** Writes through a temp file and an atomic rename. False when the disk refused. */
    private fun <T> writeJson(
        file: Path,
        serializer: kotlinx.serialization.KSerializer<T>,
        value: T,
    ): Boolean = writeBytes(file, PackJson.encodeToString(serializer, value).encodeToByteArray())

    internal fun writeBytes(
        file: Path,
        bytes: ByteArray,
    ): Boolean {
        val part = file.parent!! / (file.name + ".part")
        return try {
            fs.createDirectories(file.parent!!)
            fs.write(part) { write(bytes) }
            fs.atomicMove(part, file)
            true
        } catch (ignored: IOException) {
            quietly { fs.delete(part) }
            false
        }
    }

    /** Throws [IOException] when the new state cannot be written. */
    internal fun saveInstalled(state: InstalledState) {
        if (!writeJson(
                installedFile,
                InstalledState.serializer(),
                state,
            )
        ) {
            throw IOException("cannot write installed.json")
        }
        installedCache = state
        storyVoiceCache = null
        revisionFlow.value++
    }

    /** Throws [IOException] when the index cannot be written. */
    internal fun saveIndex(
        bytes: ByteArray,
        index: PackIndex,
    ) {
        if (!writeBytes(indexFile, bytes)) throw IOException("cannot write index.json")
        indexCache = index
        storyVoiceCache = null
        revisionFlow.value++
    }

    /** Deletes everything in `tmp/`: leftovers of a killed or failed check. Downloads are not resumed. */
    internal fun cleanTmp() {
        quietly { fs.deleteRecursively(tmp) }
        quietly { fs.createDirectories(tmp) }
    }

    internal fun storyDir(dir: String): Path = storiesDir / dir

    internal fun dirName(
        id: String,
        storySha: String,
        narrationSha: String?,
    ): String = "$id-" + "$storySha:${narrationSha.orEmpty()}".encodeUtf8().sha256().hex().take(SHA_PREFIX)

    internal fun deleteDir(dir: String) {
        if (dir.isNotEmpty()) quietly { fs.deleteRecursively(storiesDir / dir) }
    }

    /**
     * Deletes every downloaded story and its narration (task 1961) and forgets them in `installed.json`. The applied
     * index, the schedule and the bundled stories are not touched, and neither is anything about the child. The next
     * automatic check is a day away ([nowMs] counts as a check), so the stories do not come straight back. Throws
     * [IOException] when `installed.json` cannot be written.
     */
    internal fun removeAllDownloaded(nowMs: Long) {
        // First the list, then the files: if this stops half way, no story is listed whose files are gone.
        saveInstalled(installed().copy(stories = emptyList()))
        quietly { fs.deleteRecursively(storiesDir) }
        saveMeta(meta().copy(lastCheckMs = nowMs, lastAttemptMs = nowMs))
        cleanTmp()
    }

    /** Forgets every story (list first), then deletes the files. Used by the family store's own Remove. */
    internal fun clearStories() {
        saveInstalled(InstalledState())
        quietly { fs.deleteRecursively(storiesDir) }
        cleanTmp()
    }

    /** Bytes of every installed story. */
    fun usedBytes(): Long =
        if (!fs.exists(storiesDir)) {
            0L
        } else {
            fs.listRecursively(storiesDir).sumOf { fs.metadataOrNull(it)?.size ?: 0L }
        }

    /**
     * Ids of the pack stories a child may see, in schedule order: fully installed, not skipped, not withdrawn, and
     * at a position below [unlocked] of the applied index. Only the applied index counts, so a story installed ahead
     * of its index stays hidden until the index is applied.
     */
    fun visibleIds(unlocked: Int): List<String> {
        val index = appliedIndex() ?: return emptyList()
        val state = installed()
        return index.stories
            .take(unlocked.coerceAtLeast(0))
            .filter { !it.bundled && !it.withdrawn }
            .filter { state.find(it.id)?.let { s -> !s.skipped } == true }
            .map { it.id }
    }

    /** Ids of every installed, not skipped story, in the order of `installed.json` (the family store has no index). */
    fun installedIds(): List<String> = installed().stories.filter { !it.skipped }.map { it.id }

    /** Deletes story folders no entry of `installed.json` points to (leftovers of a stopped install). */
    internal fun pruneOrphans() {
        if (!fs.exists(storiesDir)) return
        val keep = installed().stories.map { it.dir }.toSet()
        quietly {
            for (child in fs.list(storiesDir)) {
                if (child.name !in keep) fs.deleteRecursively(child)
            }
        }
    }

    /** The text of an installed story file, or null when it is not installed. */
    fun readStoryText(id: String): String? {
        val s = installed().find(id)?.takeIf { !it.skipped } ?: return null
        val file = storyDir(s.dir) / "story.json"
        return try {
            fs.read(file) { readUtf8() }
        } catch (ignored: IOException) {
            null
        }
    }

    /**
     * The narration clips of every visible-or-not installed story, keyed by spoken line (as in the bundled manifest).
     * A story without `narration.json` adds nothing; an unreadable one is left out. A line in several stories keeps
     * the first one's clip; [voiceLinesByStory] tells which story each line belongs to.
     */
    fun voiceLines(): Map<String, PackClipRef> {
        val lines = LinkedHashMap<String, PackClipRef>()
        for (own in voiceLinesByStory().values) {
            for ((text, clip) in own) if (text !in lines) lines[text] = clip
        }
        return lines
    }

    /** The same clips grouped by story id (task 2235), so a story can prefer its own. Cached until the next install. */
    fun voiceLinesByStory(): Map<String, Map<String, PackClipRef>> {
        storyVoiceCache?.let { return it }
        val byStory = LinkedHashMap<String, Map<String, PackClipRef>>()
        for (s in installed().stories) {
            if (s.skipped || s.narrationSha256 == null) continue
            val dir = storyDir(s.dir)
            val narration = readJson(dir / "narration.json", PackNarration.serializer()) ?: continue
            val own = HashMap<String, PackClipRef>()
            for ((text, clip) in narration.clips) {
                if (isPlainName(clip.file)) own[text] = PackClipRef((dir / clip.file).toString(), clip.words)
            }
            byStory[s.id] = own
        }
        return byStory.also { storyVoiceCache = it }
    }

    /** The bytes of a downloaded clip. */
    fun readClip(ref: PackClipRef): ByteArray = fs.read(ref.path.toPath()) { readByteArray() }

    private companion object {
        const val SHA_PREFIX = 8
    }
}
