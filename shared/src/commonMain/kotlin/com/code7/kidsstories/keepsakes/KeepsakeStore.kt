package com.code7.kidsstories.keepsakes

import com.code7.kidsstories.pack.keepOutOfBackup
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath

/** The kinds of things a grown-up can store. Tasks 1978 and 1979 use the ones beyond [NAME]. */
enum class KeepsakeKind { NAME, PAGE, SOUND, DRAWING }

/**
 * One stored item. [file] is its path inside the keepsakes folder (docs/PERSONAL_TOUCHES.md F5) and is its identity;
 * [day] is the epoch day it was saved, or null when the index was lost. No file name holds a person's name.
 */
@Serializable
data class Keepsake(
    val kind: KeepsakeKind,
    val file: String,
    val label: String,
    val day: Long? = null,
    val bytes: Long = 0,
    val seconds: Int = 0,
    /** For a drawing: the friend whose sound it makes (docs/PERSONAL_TOUCHES.md, task 1979). */
    val voice: String? = null,
)

/** A [Keepsake] as found on disk: [broken] when its file is gone or is not the size that was saved. */
data class StoredKeepsake(
    val item: Keepsake,
    val broken: Boolean,
)

/** What the app keeps about consent (C6): the version of the text and the day of the yes, plus the refused prompts. */
@Serializable
data class ConsentState(
    val version: Int = 0,
    val day: Long = 0,
    val micRefused: Boolean = false,
    val cameraRefused: Boolean = false,
)

@Serializable
private data class KeepsakeIndex(
    val items: List<Keepsake> = emptyList(),
)

/** The files of the keepsakes folder [root]: the items, their `index.json` and `consent.json`. */
@Suppress("TooManyFunctions")
class KeepsakeStore(
    private val root: Path,
    private val fs: FileSystem = FileSystem.SYSTEM,
    private val excludeFromBackup: (String) -> Unit = ::keepOutOfBackup,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val indexFile = root / INDEX
    private val consentFile = root / CONSENT

    /** Every item, also one whose file has no index line, so that everything stored can be seen and deleted. */
    fun items(): List<StoredKeepsake> {
        val indexed = readIndex()
        val known = indexed.map { it.file }.toSet()
        return (
            indexed +
                unlisted(
                    known,
                )
        ).map { StoredKeepsake(it, sizeOf(root / it.file) != it.bytes || it.bytes == 0L) }
    }

    /** The playable file of [file], or null when there is none or it is broken. */
    fun playable(file: String): Path? {
        val path = root / file
        val size = sizeOf(path) ?: return null
        // A file without an index line is judged by itself. Only this one file is read: it runs on every tap.
        val saved = readIndex().firstOrNull { it.file == file }?.bytes ?: size
        return path.takeIf { size > 0 && size == saved }
    }

    /** Stores a copy of [source] as [item], replacing what was there. False when the device could not write it. */
    fun save(
        item: Keepsake,
        source: Path,
    ): Boolean = put(item) { fs.copy(source, it) }

    /** As the other [save], for something that is only in memory. */
    fun save(
        item: Keepsake,
        content: ByteArray,
    ): Boolean = put(item) { part -> fs.write(part) { write(content) } }

    /** What is in [file], or null when there is none or it is broken. */
    fun read(file: String): ByteArray? =
        try {
            playable(file)?.let { path -> fs.read(path) { readByteArray() } }
        } catch (ignored: IOException) {
            null
        }

    private fun put(
        item: Keepsake,
        fill: (Path) -> Unit,
    ): Boolean =
        attempt {
            val target = root / item.file
            fs.createDirectories(target.parent!!)
            val part = root / PART
            fill(part)
            fs.atomicMove(part, target)
            val saved = item.copy(bytes = sizeOf(target) ?: 0L)
            writeIndex(readIndex().filterNot { it.file == item.file } + saved)
            excludeFromBackup(root.toString())
        }

    fun delete(file: String): Boolean =
        attempt {
            // A drawing takes its own sound with it (D4).
            val gone = listOfNotNull(file, if (file.startsWith(DRAWINGS)) soundFileOfDrawing(file) else null)
            gone.forEach { fs.delete(root / it, mustExist = false) }
            fs.delete(root / PART, mustExist = false)
            writeIndex(readIndex().filterNot { it.file in gone })
        }

    /** Removes every item in the folder [folder], such as all pages of one story. */
    fun deleteFolder(folder: String): Boolean =
        attempt {
            fs.deleteRecursively(root / folder, mustExist = false)
            writeIndex(readIndex().filterNot { it.file.startsWith("$folder/") })
        }

    /** Removes every item; consent stays (D3). */
    fun deleteAll(): Boolean =
        attempt {
            fs
                .listOrNull(root)
                .orEmpty()
                .filter { it.name != CONSENT }
                .forEach { fs.deleteRecursively(it) }
        }

    /** Removes every item and the consent (C6). */
    fun turnOff(): Boolean = attempt { fs.deleteRecursively(root, mustExist = false) }

    fun consent(): ConsentState = read(consentFile, ConsentState.serializer()) ?: ConsentState()

    fun consented(): Boolean = consent().version == CONSENT_VERSION

    fun agree(day: Long): Boolean = saveConsent(consent().copy(version = CONSENT_VERSION, day = day))

    fun micRefused(refused: Boolean): Boolean = saveConsent(consent().copy(micRefused = refused))

    fun cameraRefused(refused: Boolean): Boolean = saveConsent(consent().copy(cameraRefused = refused))

    private fun saveConsent(state: ConsentState): Boolean =
        attempt {
            write(consentFile, json.encodeToString(ConsentState.serializer(), state))
            excludeFromBackup(root.toString())
        }

    private fun readIndex(): List<Keepsake> = read(indexFile, KeepsakeIndex.serializer())?.items.orEmpty()

    private fun writeIndex(items: List<Keepsake>) =
        write(indexFile, json.encodeToString(KeepsakeIndex.serializer(), KeepsakeIndex(items)))

    private fun write(
        file: Path,
        text: String,
    ) {
        fs.createDirectories(root)
        val part = root / PART
        fs.write(part) { writeUtf8(text) }
        fs.atomicMove(part, file)
    }

    private fun <T> read(
        file: Path,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): T? =
        try {
            if (fs.exists(file)) json.decodeFromString(serializer, fs.read(file) { readUtf8() }) else null
        } catch (ignored: IOException) {
            null
        } catch (ignored: IllegalArgumentException) {
            null
        }

    private fun unlisted(known: Set<String>): List<Keepsake> {
        if (!fs.exists(root)) return emptyList()
        return fs
            .listRecursively(root)
            .filter { it.name.endsWith(".m4a") || it.name.endsWith(".png") }
            .map { it.relativeTo(root).toString() }
            .filter { it !in known }
            .map { Keepsake(kindOf(it), it, labelOf(it), bytes = sizeOf(root / it) ?: 0L) }
            .toList()
    }

    private fun sizeOf(file: Path): Long? = fs.metadataOrNull(file)?.size

    private inline fun attempt(work: () -> Unit): Boolean =
        try {
            work()
            true
        } catch (ignored: IOException) {
            false
        }

    companion object {
        /** Raise it when the consent text changes (a new kind of data or a new use): the page is then shown again. */
        const val CONSENT_VERSION = 3

        const val NAME_FILE = "name.m4a"
        private const val DRAWINGS = "drawings/"
        private const val INDEX = "index.json"
        private const val CONSENT = "consent.json"
        private const val PART = "saving.part"

        fun at(path: String) = KeepsakeStore(path.toPath())

        /** The file of the drawing [id], a random one: no file name says what is in it (F5). */
        fun drawingFile(id: String) = "$DRAWINGS$id.png"

        /** The own sound of the drawing stored as [drawing]: `sounds/<drawing id>.m4a` (F5). */
        fun soundFileOfDrawing(drawing: String) = soundFile(drawing.removePrefix(DRAWINGS).removeSuffix(".png"))

        /** The folder of the recorded pages of [storyId] (F5). A page is known by its id, not by its place. */
        fun storyFolder(storyId: String) = "voices/${safe(storyId)}"

        fun pageFile(
            storyId: String,
            pageId: String,
        ) = "${storyFolder(storyId)}/${safe(pageId)}.m4a"

        fun soundFile(friendId: String) = "sounds/${safe(friendId)}.m4a"

        // Ids come from story files, also downloaded ones: one must never lead out of the keepsakes folder.
        private fun safe(id: String) = id.replace(Regex("[^A-Za-z0-9_-]"), "_")

        private fun kindOf(file: String): KeepsakeKind =
            when {
                file == NAME_FILE -> KeepsakeKind.NAME
                file.startsWith("voices/") -> KeepsakeKind.PAGE
                file.startsWith("sounds/") -> KeepsakeKind.SOUND
                else -> KeepsakeKind.DRAWING
            }

        private fun labelOf(file: String): String = if (file == NAME_FILE) "The name" else "A saved file"
    }
}
