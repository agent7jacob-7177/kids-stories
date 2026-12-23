@file:Suppress(
    "MagicNumber",
    "ReturnCount",
    "ThrowsCount",
    "CyclomaticComplexMethod",
    "LongMethod",
    "TooManyFunctions",
    "SwallowedException",
    "LongParameterList",
    "NestedBlockDepth",
)

package com.code7.kidsstories.pack

import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.platform.appVersionName
import com.code7.kidsstories.settings.FamilyPackInfo
import com.code7.kidsstories.settings.FamilyPacks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okio.Buffer
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.buffer
import okio.openZip
import okio.use

/** `index.json` of a family pack file (`docs/PACK_FORMAT.md` section 12.1). */
@Serializable
data class FamilyIndex(
    val format: String,
    @SerialName("pack_id") val packId: String,
    val name: String,
    @SerialName("pack_version") val packVersion: Int,
    @SerialName("generated_at") val generatedAt: String = "",
    @SerialName("min_app_version") val minAppVersion: String,
    val stories: List<PackStoryEntry>,
)

@Suppress("TopLevelPropertyNaming")
internal const val FAMILY_FORMAT = "kids-stories-family-pack/1"

/** The answer of an import: added, or refused with nothing changed on the device. */
sealed interface FamilyImportResult {
    data class Added(
        val name: String,
        val stories: Int,
    ) : FamilyImportResult

    /** [reason] says what rule broke and holds nothing from the file. */
    data class Refused(
        val reason: String,
    ) : FamilyImportResult
}

private val INDEX_PATH = Regex("index\\.json")
private val STORY_PATH = Regex("stories/([a-z0-9][a-z0-9_-]*)\\.json")
private val NARRATION_PATH = Regex("voice/([a-z0-9][a-z0-9_-]*)/narration\\.json")
private val CLIP_PATH = Regex("voice/([a-z0-9][a-z0-9_-]*)/([a-z0-9_.-]+)\\.m4a")

/** The size limit of an entry by its name, or null for a name the layout does not have. */
private fun limitFor(name: String): Long? =
    when {
        INDEX_PATH.matches(name) -> PackLimits.INDEX_BYTES
        STORY_PATH.matches(name) -> PackLimits.STORY_BYTES
        NARRATION_PATH.matches(name) -> PackLimits.NARRATION_BYTES
        CLIP_PATH.matches(name) -> PackLimits.CLIP_BYTES
        else -> null
    }

/**
 * Checks a family pack file and installs it in [store] (`docs/PACK_FORMAT.md` section 12). The file is untrusted:
 * it is unpacked into `tmp/`, every rule is checked there, and only then the story folders are moved in and
 * `installed.json` switches in one atomic rename. Any failure leaves the device as it was.
 * [reservedIds] are the bundled and public ids a family story may not use.
 */
class FamilyImporter(
    private val store: PackStore,
    private val reservedIds: suspend () -> Set<String>,
    private val loadKit: suspend () -> Kit,
    private val appVersion: String = appVersionName(),
) {
    private val fs: FileSystem get() = store.fs

    suspend fun import(file: Path): FamilyImportResult =
        try {
            val added = run(file)
            FamilyImportResult.Added(added.first, added.second)
        } catch (e: FamilyPackException) {
            FamilyImportResult.Refused(e.message.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            FamilyImportResult.Refused("could not save the pack on this device")
        } finally {
            quietly { fs.deleteRecursively(store.tmp) }
            store.pruneOrphans()
        }

    private suspend fun run(file: Path): Pair<String, Int> {
        val items = scanZip(fs, file)
        store.cleanTmp()
        val stage = store.tmp / "stage"
        fs.createDirectories(stage)
        val sizes = unpack(file, items, stage)
        val index = readIndex(stage)
        val kit = loadKit()
        val referenced = HashSet<String>()
        referenced += "index.json"
        val reserved = reservedIds()
        val seen = HashSet<String>()
        val assembled = store.tmp / "assembled"
        val parts = ArrayList<Triple<PackStoryEntry, String, String?>>()
        for (entry in index.stories) {
            if (!seen.add(entry.id)) throw FamilyPackException("two stories with one id")
            if (entry.id in reserved) throw FamilyPackException("a story id is already used by the app")
            val narrationSha = checkStory(entry, stage, sizes, kit, referenced)
            parts += Triple(entry, store.dirName(entry.id, entry.story!!.sha256, narrationSha), narrationSha)
        }
        val extra = sizes.keys.firstOrNull { it !in referenced }
        if (extra != null) throw FamilyPackException("a file is not listed in index.json")
        val current = store.installed()
        if (current.familyId != null && current.stories.isNotEmpty()) {
            if (current.familyId != index.packId) throw FamilyPackException("a different family pack is installed")
            if (index.packVersion <= current.packVersion) throw FamilyPackException("this pack is already added")
        }
        // Everything is verified. Build each story's folder, move it in, then switch the list.
        val installed = ArrayList<InstalledStory>()
        for ((entry, dir, narrationSha) in parts) {
            val target = store.storyDir(dir)
            if (!fs.exists(target)) {
                val folder = assembled / entry.id
                fs.createDirectories(folder)
                fs.atomicMove(stage / "stories" / "${entry.id}.json", folder / "story.json")
                val voice = stage / "voice" / entry.id
                if (fs.exists(voice)) {
                    for (f in fs.list(voice)) fs.atomicMove(f, folder / f.name)
                }
                fs.createDirectories(target.parent!!)
                fs.atomicMove(folder, target)
            }
            installed += InstalledStory(entry.id, entry.story!!.sha256, narrationSha, dir)
        }
        store.saveInstalled(
            InstalledState(
                packVersion = index.packVersion,
                stories = installed,
                familyId = index.packId,
                familyName = index.name,
            ),
        )
        return index.name to installed.size
    }

    /** Unpacks every file of [items] into [stage], counting the bytes that really come out. Returns name to size. */
    private fun unpack(
        file: Path,
        items: List<ZipItem>,
        stage: Path,
    ): Map<String, Long> {
        val files = items.filter { !it.directory }
        if (files.isEmpty()) throw FamilyPackException("no files")
        var declared = 0L
        for (item in files) {
            val limit = limitFor(item.name) ?: throw FamilyPackException("a file the pack does not use")
            if (item.declaredSize > limit) throw FamilyPackException("a file is too big")
            declared += item.declaredSize
            if (declared > FamilyLimits.TOTAL_BYTES) throw FamilyPackException("the pack is too big")
        }
        val sizes = LinkedHashMap<String, Long>()
        var total = 0L
        try {
            val zip = fs.openZip(file)
            val listed =
                zip
                    .listRecursively("/".toPath())
                    .filter { zip.metadataOrNull(it)?.isRegularFile == true }
                    .map { it.toString().removePrefix("/") }
                    .toSet()
            if (listed != files.map { it.name }.toSet()) throw FamilyPackException("damaged file")
            val root = stage.normalized().toString()
            val chunk = Buffer()
            for (item in files) {
                val limit = limitFor(item.name)!!
                val dest = stage / item.name
                if (!dest.normalized().toString().startsWith("$root/")) throw FamilyPackException("unsafe file name")
                fs.createDirectories(dest.parent!!)
                var count = 0L
                zip.source("/${item.name}".toPath()).use { source ->
                    fs.sink(dest).buffer().use { sink ->
                        while (true) {
                            val n = source.read(chunk, CHUNK)
                            if (n < 0) break
                            count += n
                            total += n
                            // The header's sizes are never trusted: stop at the real limits.
                            if (count > limit || total > FamilyLimits.TOTAL_BYTES) {
                                throw FamilyPackException("a file is bigger than it says")
                            }
                            sink.write(chunk, n)
                        }
                    }
                }
                if (count != item.declaredSize) throw FamilyPackException("a file is not the size it says")
                sizes[item.name] = count
            }
        } catch (e: FamilyPackException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw FamilyPackException("damaged file")
        } catch (e: IllegalArgumentException) {
            throw FamilyPackException("damaged file")
        }
        return sizes
    }

    private fun readIndex(stage: Path): FamilyIndex {
        val index =
            try {
                PackJson.decodeFromString(FamilyIndex.serializer(), fs.read(stage / "index.json") { readUtf8() })
            } catch (e: kotlinx.serialization.SerializationException) {
                throw FamilyPackException("index.json does not read")
            } catch (e: IllegalArgumentException) {
                throw FamilyPackException("index.json does not read")
            } catch (e: IOException) {
                throw FamilyPackException("there is no index.json")
            }
        when {
            index.format != FAMILY_FORMAT -> {
                throw FamilyPackException("not a family story pack")
            }

            !isSlug(index.packId) -> {
                throw FamilyPackException("bad pack id")
            }

            index.name.isBlank() || index.name.length > FamilyLimits.NAME_CHARS || index.name.any { it < ' ' } -> {
                throw FamilyPackException("bad pack name")
            }

            index.packVersion < 1 -> {
                throw FamilyPackException("bad pack version")
            }

            !appMeets(appVersion, index.minAppVersion) -> {
                throw FamilyPackException("needs a newer app")
            }

            index.stories.isEmpty() || index.stories.size > FamilyLimits.STORIES -> {
                throw FamilyPackException("story count")
            }
        }
        return index
    }

    /** Checks one entry's files; returns the narration sha (or null) and records what the entry uses. */
    private fun checkStory(
        entry: PackStoryEntry,
        stage: Path,
        sizes: Map<String, Long>,
        kit: Kit,
        referenced: MutableSet<String>,
    ): String? {
        val id = entry.id
        if (!isSlug(id)) throw FamilyPackException("bad story id")
        if (entry.bundled || entry.withdrawn) throw FamilyPackException("bundled or withdrawn entry")
        val storyRef = entry.story ?: throw FamilyPackException("a story has no file")
        checkFileRef(storyRef, "stories/$id.json", PackLimits.STORY_BYTES)?.let { throw FamilyPackException(it) }
        verifyFile(storyRef, stage, sizes)
        referenced += storyRef.path
        val text = fs.read(stage / storyRef.path) { readUtf8() }
        storyProblem(text, id, kit, "family")?.let { throw FamilyPackException("a story is not valid: $it") }
        val ref = entry.narration ?: return null
        checkFileRef(ref, "voice/$id/narration.json", PackLimits.NARRATION_BYTES)?.let { throw FamilyPackException(it) }
        verifyFile(ref, stage, sizes)
        referenced += ref.path
        val narration =
            try {
                PackJson.decodeFromString(PackNarration.serializer(), fs.read(stage / ref.path) { readUtf8() })
            } catch (e: kotlinx.serialization.SerializationException) {
                throw FamilyPackException("a narration file does not read")
            }
        narrationProblem(narration, id)?.let { throw FamilyPackException("narration: $it") }
        var total = storyRef.bytes + ref.bytes
        for (clip in narration.clips.values.distinctBy { it.file }) {
            val path = "voice/$id/${clip.file}"
            verifyFile(PackFileRef(path, clip.sha256, clip.bytes), stage, sizes)
            referenced += path
            total += clip.bytes
        }
        if (total > PackLimits.STORY_TOTAL_BYTES) throw FamilyPackException("a story's files are too big")
        return ref.sha256
    }

    private fun verifyFile(
        ref: PackFileRef,
        stage: Path,
        sizes: Map<String, Long>,
    ) {
        val size = sizes[ref.path] ?: throw FamilyPackException("a file listed in index.json is missing")
        if (size != ref.bytes) throw FamilyPackException("a file is not the size index.json says")
        val sha = fs.read(stage / ref.path) { readByteString().sha256().hex() }
        if (sha != ref.sha256) throw FamilyPackException("a file does not match its checksum")
    }

    private companion object {
        const val CHUNK = 8192L
    }
}

/**
 * The family pack of this device: one pack, kept in [store] apart from the public downloads, plus the file waiting
 * in [incoming] for a grown-up's yes.
 */
class FamilyPackManager(
    private val store: PackStore,
    private val importer: FamilyImporter,
    private val incoming: Path,
) : FamilyPacks {
    private val lock = Mutex()
    private val waiting = MutableStateFlow<String?>(null)

    override val revision: StateFlow<Int> get() = store.revision

    /** The store, for the repository and the narrator. */
    val packs: PackStore get() = store

    override val pending: StateFlow<String?> get() = waiting

    override suspend fun info(): FamilyPackInfo? =
        withContext(Dispatchers.Default) {
            val state = store.installed()
            val name = state.familyName
            if (state.familyId == null || name == null || state.stories.isEmpty()) {
                null
            } else {
                FamilyPackInfo(name, state.stories.size, store.usedBytes())
            }
        }

    override suspend fun importFile(path: String): FamilyImportResult =
        lock.withLock {
            withContext(Dispatchers.Default) {
                try {
                    importer.import(path.toPath())
                } finally {
                    quietly { store.fs.delete(path.toPath()) }
                    if (waiting.value == path) waiting.value = null
                }
            }
        }

    override fun offer(path: String) {
        waiting.value?.takeIf { it != path }?.let { old -> quietly { store.fs.delete(old.toPath()) } }
        waiting.value = path
    }

    override fun discardPending() {
        val old = waiting.value ?: return
        waiting.value = null
        quietly { store.fs.delete(old.toPath()) }
    }

    override suspend fun remove(): Boolean =
        lock.withLock {
            withContext(Dispatchers.Default) {
                try {
                    store.clearStories()
                    true
                } catch (e: IOException) {
                    false
                }
            }
        }

    /** At app start: a file left in the inbox by an earlier run is not waiting for anyone. */
    fun cleanIncoming() {
        quietly { store.fs.deleteRecursively(incoming.parent!!) }
        store.pruneOrphans()
    }

    override val incomingPath: String get() = incoming.toString()
}
