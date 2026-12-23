package com.code7.kidsstories.pack

import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.home.planHome
import com.code7.kidsstories.narration.ClipNarrator
import com.code7.kidsstories.narration.ClipPlayer
import com.code7.kidsstories.narration.Narrator
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okio.ByteString.Companion.toByteString
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.CRC32
import java.util.zip.Deflater
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val ID = "family-test-story"
private const val LINE = "Pip the duckling woke up with a big idea. Splish, splash, here we go!"

/** One zip entry as the test writes it; every field can lie. */
private class Raw(
    val name: String,
    val data: ByteArray = ByteArray(0),
    val deflate: Boolean = false,
    val madeBy: Int = 20,
    val external: Long = 0,
    val flags: Int = 0,
    val declaredSize: Long? = null,
    /** What the bytes after the header really are, when they differ from [data] (a bomb's stream). */
    val stream: ByteArray? = null,
)

/** Writes a zip by hand so a hostile one can be made exactly: lying sizes, links, duplicate names, a comment. */
@Suppress("LongMethod")
private fun zipOf(
    entries: List<Raw>,
    comment: ByteArray = ByteArray(0),
): ByteArray {
    val out = ByteArrayOutputStream()
    val directory = ByteArrayOutputStream()

    fun ByteArrayOutputStream.u16(v: Int) =
        also {
            write(v and 0xFF)
            write((v shr 8) and 0xFF)
        }

    fun ByteArrayOutputStream.u32(v: Long) =
        also {
            u16((v and 0xFFFF).toInt())
            u16(((v shr 16) and 0xFFFF).toInt())
        }
    for (e in entries) {
        val body =
            e.stream ?: if (e.deflate) {
                val d = Deflater(Deflater.DEFAULT_COMPRESSION, true)
                d.setInput(e.data)
                d.finish()
                val buf = ByteArray(8192)
                val o = ByteArrayOutputStream()
                while (!d.finished()) o.write(buf, 0, d.deflate(buf))
                d.end()
                o.toByteArray()
            } else {
                e.data
            }
        val crc = CRC32().also { it.update(e.data) }.value
        val name = e.name.encodeToByteArray()
        val size = e.declaredSize ?: e.data.size.toLong()
        val method = if (e.deflate) 8 else 0
        val at = out.size().toLong()
        out
            .u32(0x04034b50)
            .u16(20)
            .u16(e.flags)
            .u16(method)
            .u16(0)
            .u16(0x21)
            .u32(crc)
        out
            .u32(body.size.toLong())
            .u32(size)
            .u16(name.size)
            .u16(0)
        out.write(name)
        out.write(body)
        directory
            .u32(0x02014b50)
            .u16((e.madeBy shl 8) or 20)
            .u16(20)
            .u16(e.flags)
            .u16(method)
            .u16(0)
            .u16(0x21)
            .u32(crc)
        directory
            .u32(body.size.toLong())
            .u32(size)
            .u16(name.size)
            .u16(0)
            .u16(0)
            .u16(0)
            .u16(0)
            .u32(e.external)
            .u32(at)
        directory.write(name)
    }
    val start = out.size().toLong()
    out.write(directory.toByteArray())
    out
        .u32(0x06054b50)
        .u16(0)
        .u16(0)
        .u16(entries.size)
        .u16(entries.size)
        .u32(directory.size().toLong())
        .u32(start)
    out.u16(comment.size)
    out.write(comment)
    return out.toByteArray()
}

private fun sha(bytes: ByteArray) = bytes.toByteString().sha256().hex()

/** A pack that is valid until a test breaks it: invented content only. */
private class PackParts(
    var story: ByteArray,
    var clip: ByteArray = "invented clip bytes".encodeToByteArray(),
    var version: Int = 1,
    var packId: String = "family-test",
    var id: String = ID,
    var format: String = FAMILY_FORMAT,
    var minApp: String = "1.0.0",
    var withNarration: Boolean = true,
) {
    fun narration(): ByteArray {
        val words = LINE.split(" ").size
        val pairs = (0 until words).joinToString(",") { "[${it * 0.1},${it * 0.1 + 0.08}]" }
        val clipJson =
            """{"file":"abcdef0123.m4a","duration":${words * 0.1},"sha256":"${sha(
                clip,
            )}","bytes":${clip.size},"words":[$pairs]}"""
        return """{"format":"$NARRATION_FORMAT","story":"$id","voice":"T","clips":{"$LINE":$clipJson}}"""
            .encodeToByteArray()
    }

    fun index(): ByteArray {
        val narr = narration()
        val narrationRef =
            if (withNarration) {
                """{"path":"voice/$id/narration.json","sha256":"${sha(narr)}","bytes":${narr.size}}"""
            } else {
                "null"
            }
        return (
            """{"format":"$format","pack_id":"$packId","name":"Family Test Pack","pack_version":$version,""" +
                """"generated_at":"2027-01-01T00:00:00Z","min_app_version":"$minApp","stories":[{"id":"$id",""" +
                """"title":"Family Test Story","mode":"day","setting":"pond","story":{"path":"stories/$id.json",""" +
                """"sha256":"${sha(story)}","bytes":${story.size}},"narration":$narrationRef}]}"""
        ).encodeToByteArray()
    }

    fun entries(): MutableList<Raw> {
        val list =
            mutableListOf(Raw("index.json", index(), deflate = true), Raw("stories/$id.json", story, deflate = true))
        if (withNarration) {
            list += Raw("voice/$id/narration.json", narration(), deflate = true)
            list += Raw("voice/$id/abcdef0123.m4a", clip)
        }
        return list
    }
}

/** The family pack file import against hostile and good `.ghpack` files (task 1974). */
class FamilyImportTest {
    private lateinit var dir: File
    private lateinit var store: PackStore
    private lateinit var publicStore: PackStore
    private val kit: Kit = ContentJson.decodeFromString(Kit.serializer(), File("../kit/kit.json").readText())
    private var extraReserved = emptySet<String>()
    private val bundled = setOf("goodnight-bo", "pips-big-paddle")

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("family-test").toFile()
        store = PackStore(File(dir, "family").path)
        publicStore = PackStore(File(dir, "packs").path)
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun storyText(
        id: String = ID,
        pack: String = "family",
        edit: (JsonObject) -> JsonObject = { it },
    ): ByteArray {
        val base =
            Json.parseToJsonElement(
                File("../tests/fixtures/pack-example/stories/pip-and-the-stepping-stones.json").readText(),
            )
        val changed = JsonObject(base.jsonObject + mapOf("id" to JsonPrimitive(id), "pack" to JsonPrimitive(pack)))
        return Json.encodeToString(JsonObject.serializer(), edit(changed)).encodeToByteArray()
    }

    private fun parts(story: ByteArray = storyText()) = PackParts(story)

    private fun importer(fs: FileSystem = FileSystem.SYSTEM): FamilyImporter {
        val s = if (fs === FileSystem.SYSTEM) store else PackStore(File(dir, "family").path, fs)
        return FamilyImporter(s, reservedIds = { bundled + extraReserved }, loadKit = { kit }, appVersion = "1.0.0")
    }

    private fun run(
        zip: ByteArray,
        importer: FamilyImporter = importer(),
    ): FamilyImportResult {
        val file = File(dir, "in.ghpack").also { it.writeBytes(zip) }
        return runBlocking { importer.import(file.path.toPath()) }
    }

    private fun refused(
        zip: ByteArray,
        why: String? = null,
    ) {
        val before = snapshot()
        val r = run(zip)
        assertIs<FamilyImportResult.Refused>(r, "expected a refusal")
        if (why != null) assertTrue(r.reason.contains(why), "reason was: ${r.reason}")
        assertEquals(before, snapshot(), "the device is as it was")
        assertEquals(emptyList(), File(dir, "family/tmp").list().orEmpty().toList(), "tmp is empty")
    }

    /** Everything on disk under family/ except the picked file itself: names and sizes. */
    private fun snapshot(): List<String> =
        File(dir, "family")
            .walkTopDown()
            .filter { it.isFile }
            .map { it.relativeTo(dir).path + ":" + it.length() }
            .sorted()
            .toList()

    private fun added(zip: ByteArray) {
        val r = run(zip)
        assertIs<FamilyImportResult.Added>(r, (r as? FamilyImportResult.Refused)?.reason)
    }

    @Test
    fun `a good pack is added, readable at once, with its voice`() {
        added(zipOf(parts().entries()))
        val state = store.installed()
        assertEquals("Family Test Pack", state.familyName)
        assertEquals(listOf(ID), store.installedIds())
        assertTrue(store.usedBytes() > 0)
        val repo = ContentRepository(read = bundledReader(), packs = publicStore, family = store, schedule = { 3 })
        assertEquals(listOf("goodnight-bo", "pips-big-paddle", ID), runBlocking { repo.storyIds() })
        val story = runBlocking { repo.story(ID) }
        assertEquals("family", story.pack)
        // After a restart, from disk only.
        val again = PackStore(File(dir, "family").path)
        assertEquals(listOf(ID), again.installedIds())
        val played = mutableListOf<ByteArray>()
        val player =
            object : ClipPlayer {
                override suspend fun play(
                    clipBytes: ByteArray,
                    wordTimings: List<List<Double>>,
                    rate: Float,
                    onWord: (index: Int) -> Unit,
                ) {
                    played += clipBytes
                }

                override suspend fun playSpan(
                    clipBytes: ByteArray,
                    startS: Double,
                    endS: Double,
                    rate: Float,
                ) = Unit

                override fun stop() = Unit
            }
        val silent =
            object : Narrator {
                override suspend fun say(
                    text: String,
                    rate: Float,
                    onWord: (index: Int) -> Unit,
                ) = error("the platform voice must not be used")

                override suspend fun sayWord(
                    text: String,
                    wordIndex: Int,
                    rate: Float,
                ) = error("the platform voice must not be used")

                override fun stop() = Unit
            }
        val narrator =
            ClipNarrator(
                inner = { silent },
                clipPlayer = { player },
                loadManifest = { """{"clips":{}}""" },
                family = again,
            )
        runBlocking { narrator.say(LINE, 1f) {} }
        assertEquals("invented clip bytes", played.single().decodeToString())
    }

    @Test
    fun `the pack the builder tool made imports`() {
        val file = File("../tests/fixtures/family-example.ghpack")
        added(file.readBytes())
        assertEquals(listOf("family-test-story"), store.installedIds())
        assertEquals("Family Test Pack", store.installed().familyName)
        assertNotNull(store.voiceLines().keys.firstOrNull { it.startsWith("Pip the duckling") })
    }

    @Test
    fun `a family story is on the shelf but never the gift or tomorrow`() {
        added(zipOf(parts().entries()))
        val repo = ContentRepository(read = bundledReader(), packs = publicStore, family = store, schedule = { 3 })
        val stories = runBlocking { repo.storyIds().map { repo.story(it) } }
        val ids = runBlocking { repo.scheduleIds() }
        assertEquals(listOf("goodnight-bo", "pips-big-paddle"), ids, "the schedule does not list the family story")
        val view =
            com.code7.kidsstories.pack.ScheduleView(
                ids,
                emptyMap(),
                ScheduleState(unlocked = 1, lastDay = 1, replay = 0),
            )
        val plan = planHome(view, stories, emptySet())!!
        assertTrue(plan.today.pack != "family")
        assertTrue(plan.shelf.any { it.id == ID }, "on the shelf")
        // Even with no scheduled story installed, the gift is not a family story.
        val onlyFamily =
            planHome(
                view,
                stories.filter { it.id == ID || it.id == "pips-big-paddle" }.reversed(),
                emptySet(),
            )!!
        assertTrue(onlyFamily.today.pack != "family")
    }

    @Test
    fun `a newer version replaces, the same or older and another pack are refused`() {
        added(zipOf(parts().entries()))
        val first = store.installed()
        refused(zipOf(parts().entries()), "already added")
        refused(zipOf(parts().also { it.version = 0 }.entries()), "version")
        refused(
            zipOf(
                parts()
                    .also {
                        it.packId = "other-pack"
                        it.version = 9
                    }.entries(),
            ),
            "different family pack",
        )
        assertEquals(first, store.installed())
        val newer =
            parts(storyText { JsonObject(it + ("title" to JsonPrimitive("Family Test Story Again"))) }).also {
                it.version =
                    2
            }
        added(zipOf(newer.entries()))
        assertEquals(2, store.installed().packVersion)
        assertEquals(1, File(dir, "family/stories").list()!!.size, "the old folder is gone")
        assertEquals(
            "Family Test Story Again",
            runBlocking {
                ContentRepository(read = bundledReader(), family = store).story(ID).title
            },
        )
    }

    @Test
    fun `path tricks are refused`() {
        for (bad in listOf(
            "../evil.json",
            "stories/../../x.json",
            "/index.json",
            "stories\\x.json",
            "a/./b.json",
            "C:/x.json",
            "stories//x.json",
        )) {
            refused(zipOf(parts().entries() + Raw(bad, "{}".encodeToByteArray())), "unsafe")
        }
    }

    @Test
    fun `duplicate names are refused`() {
        val list = parts().entries()
        refused(zipOf(list + Raw("index.json", "{}".encodeToByteArray())), "one name")
    }

    @Test
    fun `symbolic links and special files are refused`() {
        val link =
            Raw(
                "stories/link.json",
                "../../etc/passwd".encodeToByteArray(),
                madeBy = 3,
                external =
                    0xA1FFL shl 16,
            )
        refused(zipOf(parts().entries() + link), "link")
        val device = Raw("stories/dev.json", ByteArray(0), madeBy = 3, external = 0x21B6L shl 16)
        refused(zipOf(parts().entries() + device), "link")
    }

    @Test
    fun `too many entries are refused`() {
        val many = parts().entries() + (0..FamilyLimits.ENTRIES).map { Raw("voice/$ID/c$it.m4a", ByteArray(1)) }
        refused(zipOf(many), "too many")
    }

    @Test
    fun `an entry above its limit is refused, declared or real`() {
        val big = ByteArray(PackLimits.STORY_BYTES.toInt() + 1)
        refused(zipOf(parts().entries() + Raw("stories/big.json", big)), "too big")
        // A clip over 256 KiB, deflated so the file is tiny but the real size is not.
        val clip = ByteArray(PackLimits.CLIP_BYTES.toInt() + 1)
        refused(zipOf(parts().entries() + Raw("voice/$ID/big.m4a", clip, deflate = true)), "too big")
    }

    @Test
    fun `a total above the limit is refused`() {
        val zeros = ByteArray(PackLimits.CLIP_BYTES.toInt())
        val many = parts().entries() + (0 until 300).map { Raw("voice/$ID/z$it.m4a", zeros, deflate = true) }
        refused(zipOf(many), "too big")
    }

    @Test
    fun `a zip bomb with a lying header is refused by counting real bytes`() {
        // The header claims 100 bytes; the deflate stream really holds 60 MiB of zeros.
        val d = Deflater(9, true)
        d.setInput(ByteArray(60 * 1024 * 1024))
        d.finish()
        val bomb = ByteArrayOutputStream()
        val buf = ByteArray(65536)
        while (!d.finished()) bomb.write(buf, 0, d.deflate(buf))
        d.end()
        val liar = Raw("voice/$ID/bomb.m4a", ByteArray(100), deflate = true, stream = bomb.toByteArray())
        refused(zipOf(parts().entries() + liar))
        // The honest one: it admits its size, which is over the limit, and is never unpacked.
        refused(
            zipOf(parts().entries() + Raw("voice/$ID/bomb.m4a", ByteArray(60 * 1024 * 1024), deflate = true)),
            "too big",
        )
    }

    @Test
    fun `a header that claims more than the data has is refused`() {
        val short = Raw("voice/$ID/short.m4a", ByteArray(10), declaredSize = 500)
        refused(zipOf(parts().entries() + short))
    }

    @Test
    fun `unknown files and unlisted files are refused`() {
        refused(zipOf(parts().entries() + Raw("notes.txt", "x".encodeToByteArray())), "does not use")
        refused(zipOf(parts().entries() + Raw("__MACOSX/._x", "x".encodeToByteArray())), "unsafe")
        refused(zipOf(parts().entries() + Raw(".DS_Store", "x".encodeToByteArray())), "unsafe")
        refused(zipOf(parts().entries() + Raw("voice/$ID/spare.m4a", "x".encodeToByteArray())), "not listed")
        refused(zipOf(parts().entries() + Raw("stories/spare.json", "{}".encodeToByteArray())), "not listed")
    }

    @Test
    fun `a missing or changed file is refused`() {
        refused(zipOf(parts().entries().filter { !it.name.endsWith(".m4a") }), "missing")
        val p = parts()
        val list = p.entries()
        list[3] = Raw("voice/$ID/abcdef0123.m4a", "tampered clip bytes!".encodeToByteArray())
        refused(zipOf(list), "")
        val story = parts()
        val tampered = story.entries()
        tampered[1] = Raw("stories/$ID.json", story.story + " ".encodeToByteArray())
        refused(zipOf(tampered), "")
    }

    @Test
    fun `stories that fail the download checks are refused`() {
        refused(zipOf(parts(storyText(pack = "public")).entries()), "not family")
        refused(zipOf(parts(storyText(id = "someone-else")).entries()), "id")
        refused(
            zipOf(
                parts(
                    storyText {
                        JsonObject(it + ("cast" to JsonArray(listOf(JsonPrimitive("zog")))))
                    },
                ).entries(),
            ),
            "friend",
        )
        refused(
            zipOf(parts(storyText { JsonObject(it + ("setting" to JsonPrimitive("moon-base"))) }).entries()),
            "setting",
        )
        refused(zipOf(parts(storyText { JsonObject(it + ("surprise" to JsonPrimitive("x"))) }).entries()), "decode")
        refused(zipOf(parts("not json".encodeToByteArray()).entries()), "decode")
    }

    @Test
    fun `ids that collide with bundled or public stories are refused`() {
        refused(zipOf(parts(storyText("pips-big-paddle")).also { it.id = "pips-big-paddle" }.entries()), "already used")
        extraReserved = setOf(ID)
        refused(zipOf(parts().entries()), "already used")
    }

    @Test
    fun `a family id that a later public story takes is hidden and the public one wins`() {
        added(zipOf(parts().entries()))
        val repo = ContentRepository(read = bundledReader(), family = store)
        assertTrue(ID in runBlocking { repo.storyIds() })
        val publicIndex = PackIndex(INDEX_FORMAT, 5, "", "1.0.0", listOf(PackStoryEntry(id = ID, withdrawn = true)))
        publicStore.saveIndex(
            PackJson.encodeToString(PackIndex.serializer(), publicIndex).encodeToByteArray(),
            publicIndex,
        )
        val both = ContentRepository(read = bundledReader(), packs = publicStore, family = store)
        assertFalse(ID in runBlocking { both.storyIds() })
    }

    @Test
    fun `wrong format, newer app, bad names and non zips are refused`() {
        refused(zipOf(parts().also { it.format = INDEX_FORMAT }.entries()), "not a family")
        refused(zipOf(parts().also { it.minApp = "9.0.0" }.entries()), "newer app")
        refused(zipOf(parts().also { it.packId = "Bad Id!" }.entries()), "pack id")
        refused("this is not a zip file at all".encodeToByteArray())
        refused(ByteArray(0))
        val good = zipOf(parts().entries())
        refused(good.copyOf(good.size - 30), "")
        refused(zipOf(parts().entries(), comment = "hidden".encodeToByteArray()))
        refused(zipOf(parts().entries(), comment = ByteArray(0)) + ByteArray(5))
        refused(zipOf(listOf(Raw("index.json", "{}".encodeToByteArray()), Raw("x/", ByteArray(0)))))
        refused(zipOf(parts().entries().also { it[0] = Raw("index.json", it[0].data, flags = 1) }), "encrypted")
    }

    @Test
    fun `a disk that fails while installing leaves the device as it was`() {
        added(zipOf(parts().entries()))
        val before = snapshot()
        val state = store.installed()
        val failing =
            object : ForwardingFileSystem(FileSystem.SYSTEM) {
                override fun atomicMove(
                    source: Path,
                    target: Path,
                ) {
                    if (target.name == "installed.json") throw IOException("disk is full")
                    super.atomicMove(source, target)
                }
            }
        val next = parts(storyText { JsonObject(it + ("title" to JsonPrimitive("Second"))) }).also { it.version = 2 }
        val r = run(zipOf(next.entries()), importer(failing))
        assertIs<FamilyImportResult.Refused>(r)
        assertEquals(before, snapshot())
        assertEquals(state, PackStore(File(dir, "family").path).installed())
    }

    @Test
    fun `the public store and the family store never touch each other`() {
        added(zipOf(parts().entries()))
        // Public "Remove downloaded stories", a withdrawn index and a public check leave the family pack alone.
        publicStore.removeAllDownloaded(1L)
        assertEquals(listOf(ID), store.installedIds())
        assertNotNull(store.readStoryText(ID))
        // The family Remove leaves the public store alone.
        val publicState =
            InstalledState(packVersion = 3, stories = listOf(InstalledStory("p", "a".repeat(64), null, "p-1")))
        publicStore.saveInstalled(publicState)
        val manager = FamilyPackManager(store, importer(), File(dir, "family/incoming/pack.ghpack").path.toPath())
        assertTrue(runBlocking { manager.remove() })
        assertEquals(emptyList(), store.installedIds())
        assertNull(runBlocking { manager.info() })
        assertEquals(publicState, publicStore.installed())
        assertFalse(File(dir, "family/stories").exists())
    }

    @Test
    fun `an opened file is held and nothing is imported until it is confirmed`() {
        val manager = FamilyPackManager(store, importer(), File(dir, "family/incoming/pack.ghpack").path.toPath())
        val file =
            File(dir, "family/incoming/pack.ghpack").also {
                it.parentFile.mkdirs()
                it.writeBytes(zipOf(parts().entries()))
            }
        manager.offer(file.path)
        assertEquals(file.path, manager.pending.value)
        assertEquals(emptyList(), store.installedIds())
        assertNull(runBlocking { manager.info() })
        manager.discardPending()
        assertFalse(file.exists())
        assertNull(manager.pending.value)
        file.writeBytes(zipOf(parts().entries()))
        manager.offer(file.path)
        val r = runBlocking { manager.importFile(file.path) }
        assertIs<FamilyImportResult.Added>(r)
        assertNull(manager.pending.value)
        assertFalse(file.exists(), "the picked file is deleted after the import")
        val info = runBlocking { manager.info() }!!
        assertEquals("Family Test Pack", info.name)
        assertEquals(1, info.stories)
    }

    private fun bundledReader(): suspend (String) -> ByteArray =
        { path ->
            when (path) {
                "files/stories/index.json" -> """["goodnight-bo","pips-big-paddle"]""".encodeToByteArray()
                "files/kit.json" -> File("../kit/kit.json").readBytes()
                else -> File("../stories/samples/edited/" + path.removePrefix("files/stories/")).readBytes()
            }
        }
}
