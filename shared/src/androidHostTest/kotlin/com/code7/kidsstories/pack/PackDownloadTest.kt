package com.code7.kidsstories.pack

import com.code7.kidsstories.content.ContentJson
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.narration.ClipNarrator
import com.code7.kidsstories.narration.ClipPlayer
import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.progress.ProgressStore
import com.code7.kidsstories.settings.PersistentProgressStore
import com.code7.kidsstories.settings.createPreferencesDataStore
import com.sun.net.httpserver.HttpExchange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.Sink
import okio.buffer
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private const val STONES = "pip-and-the-stepping-stones"
private const val SPLASH = "pip-and-the-big-splash"
private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

/**
 * The downloader against the example pack served from a fake local server (task 1958): the happy path, restart
 * offline, and every way the contract says a download may fail.
 */
class PackDownloadTest {
    private lateinit var server: FakePackServer
    private lateinit var dir: File
    private lateinit var store: PackStore
    private var now = 1_800_000_000_000L
    private var unlocked = 3
    private var enabled = true
    private var network = true
    private val kit: Kit = ContentJson.decodeFromString(Kit.serializer(), File("../kit/kit.json").readText())
    private val bundled = setOf("goodnight-bo", "pips-big-paddle")

    @BeforeTest
    fun setUp() {
        server = FakePackServer()
        dir = Files.createTempDirectory("pack-test").toFile()
        store = PackStore(File(dir, "packs").path)
    }

    @AfterTest
    fun tearDown() {
        server.stop()
        dir.deleteRecursively()
    }

    private fun updater(
        packStore: PackStore = store,
        transport: PackTransport = HttpUrlPackTransport(2_000, 2_000),
        cap: Long = PackLimits.INSTALLED_CAP_BYTES,
    ) = PackUpdater(
        store = packStore,
        transport = transport,
        bundledIds = { bundled },
        loadKit = { kit },
        schedule = { unlocked },
        enabled = { enabled },
        networkAllowed = { network },
        base = server.base,
        appVersion = "1.0.0",
        nowMs = { now },
        storageCapBytes = cap,
    )

    private fun check(
        u: PackUpdater = updater(),
        force: Boolean = false,
    ): PackResult = runBlocking { if (force) u.checkNow() else u.checkIfDue() }

    private fun assertUntouched() {
        // Nothing is visible: no index applied and no story shown. (A look-ahead story that did verify may be
        // installed but stays hidden until its index is applied.)
        assertEquals(null, store.appliedIndex())
        assertEquals(emptyList(), store.visibleIds(10))
        assertEquals(null, store.installed().find(STONES))
        assertEquals(emptyList(), File(dir, "packs/tmp").list().orEmpty().toList(), "tmp is empty")
    }

    @Test
    fun `installs the example pack and plays it offline after a restart`() {
        val result = check()
        assertIs<PackResult.Updated>(result)
        assertEquals(listOf(STONES, SPLASH), result.installedIds)
        assertEquals(1, store.appliedIndex()?.packVersion)
        server.stop()

        // A restart: new objects over the same folder, and no network at all.
        val reopened = PackStore(File(dir, "packs").path)
        assertEquals(listOf(STONES, SPLASH), reopened.visibleIds(unlocked + 7))
        assertEquals(listOf(STONES), reopened.visibleIds(3))
        val repo = ContentRepository(read = bundledReader(), packs = reopened, schedule = { 3 })
        assertEquals(listOf("goodnight-bo", "pips-big-paddle", STONES), runBlocking { repo.storyIds() })
        val story = runBlocking { repo.story(STONES) }
        assertEquals("Pip and the Stepping Stones", story.title)

        val line = "Pip the duckling woke up with a big idea. Splish, splash, here we go!"
        val player = RecordingPlayer()
        val inner = SilentNarrator()
        val narrator =
            ClipNarrator(
                inner = { inner },
                clipPlayer = { player },
                loadManifest = { """{"clips":{}}""" },
                packs = reopened,
            )
        runBlocking { narrator.say(line, 1f) {} }
        assertEquals(emptyList(), inner.said, "a downloaded clip, not the platform voice")
        assertEquals(1, player.played.size)
        val clip = File("../tests/fixtures/pack-example/voice/$STONES/09226eff44.m4a").readBytes()
        assertContentEquals(clip, player.played.single().first)
        assertEquals(
            line.split(" ").size,
            player.played
                .single()
                .second.size,
            "one timing per word",
        )
        runBlocking { narrator.sayWord(line, 1, 1f) }
        assertEquals(1, player.spans.size)
        // A line with no clip still goes to the platform voice.
        runBlocking { narrator.say("No clip for this line.", 1f) {} }
        assertEquals(listOf("No clip for this line."), inner.said)
    }

    @Test
    fun `sends only plain GETs with no query, cookie or identifier`() {
        check()
        assertTrue(server.seen.size > 3)
        for (r in server.seen) {
            assertEquals(null, r.query)
            val names = r.headers.keys.map { it.lowercase() }
            assertFalse(
                names.any { it in setOf("cookie", "authorization", "referer", "x-requested-with") },
                "headers $names",
            )
        }
        assertEquals(
            "index.json",
            server.seen
                .first()
                .path
                .removePrefix(server.root),
        )
    }

    @Test
    fun `no network leaves the device as it was and retries after an hour`() {
        server.stop()
        val first = check()
        assertIs<PackResult.Failed>(first)
        assertUntouched()
        assertEquals(null, store.meta().lastCheckMs, "a failed check does not count")
        now += HOUR - 1
        assertEquals(PackResult.Skipped(SkipReason.NOT_DUE), check())
        now += 2
        assertIs<PackResult.Failed>(check(), "an hour later it tries again")
    }

    @Test
    fun `half a download leaves nothing visible and the next check installs cleanly`() {
        val clip = server.files.keys.first { it.endsWith(".m4a") }
        val full = server.files.getValue(clip)
        server.overrides[clip] = { ex ->
            ex.sendResponseHeaders(200, full.size.toLong())
            ex.responseBody.write(full, 0, full.size / 2)
            ex.responseBody.flush()
            ex.close() // the connection drops with half the bytes sent
        }
        val result = check()
        assertIs<PackResult.Failed>(result)
        assertUntouched()
        assertEquals(emptyList(), store.visibleIds(10))

        server.overrides.clear()
        now += HOUR
        assertIs<PackResult.Updated>(check())
        assertEquals(listOf(STONES), store.visibleIds(3))
    }

    @Test
    fun `leftovers of a killed download are removed at the start of the next check`() {
        val left = File(dir, "packs/tmp/$STONES").apply { mkdirs() }
        File(left, "x.m4a.part").writeText("half")
        assertIs<PackResult.Updated>(check())
        assertFalse(left.exists())
    }

    @Test
    fun `a bad checksum is refused and nothing is installed`() {
        val path = "stories/$STONES.json"
        val original = server.files.getValue(path)
        // Same length, one letter different: only the checksum can tell.
        server.files[path] = original.copyOf().also { it[it.indexOf('P'.code.toByte())] = 'Q'.code.toByte() }
        val result = check()
        assertIs<PackResult.Failed>(result)
        assertTrue("checksum" in result.reason, result.reason)
        assertUntouched()
    }

    @Test
    fun `more bytes than declared stops the download`() {
        val path = "stories/$STONES.json"
        val body = server.files.getValue(path) + ByteArray(5_000) { 'x'.code.toByte() }
        server.overrides[path] = { ex ->
            ex.sendResponseHeaders(200, 0) // chunked: no Content-Length to catch it early
            ex.responseBody.write(body)
        }
        assertIs<PackResult.Failed>(check())
        assertUntouched()
    }

    @Test
    fun `a Content-Length that disagrees with the index fails before the body`() {
        val path = "stories/$STONES.json"
        val body = server.files.getValue(path)
        server.overrides[path] = { ex ->
            ex.sendResponseHeaders(200, body.size + 10L)
            ex.responseBody.write(body)
            ex.responseBody.write(ByteArray(10))
        }
        val result = check()
        assertIs<PackResult.Failed>(result)
        assertTrue("Content-Length" in result.reason, result.reason)
        assertUntouched()
    }

    @Test
    fun `a pack for a newer app is ignored whole`() {
        server.publish { it.with("min_app_version", "9.0.0") }
        assertEquals(PackResult.Skipped(SkipReason.NEEDS_NEWER_APP), check())
        assertUntouched()
        assertEquals(1, server.seen.size, "only the index was asked for")
        now += 2 * HOUR
        assertEquals(PackResult.Skipped(SkipReason.NOT_DUE), check(), "it counts as the day's check")
    }

    @Test
    fun `a story for a newer app is skipped and the rest installs`() {
        server.publish { it.editStory(SPLASH) { s -> s.with("min_app_version", "9.0.0") } }
        val result = check()
        assertIs<PackResult.Updated>(result)
        assertEquals(listOf(STONES), result.installedIds)
        assertEquals(null, store.installed().find(SPLASH))
        assertTrue(server.seen.none { it.path.contains(SPLASH) })
    }

    @Test
    fun `an unknown index format or an older pack_version is ignored`() {
        server.publish { it.with("format", "kids-stories-pack/2") }
        assertEquals(PackResult.Skipped(SkipReason.UNKNOWN_FORMAT), check())
        assertUntouched()

        server.publish { it.with("pack_version", 5).with("format", "kids-stories-pack/1") }
        assertIs<PackResult.Updated>(check(force = true))
        server.publish { it.with("pack_version", 4) }
        assertEquals(PackResult.Skipped(SkipReason.OLDER_PACK), check(force = true))
        assertEquals(5, store.installed().packVersion)
    }

    @Test
    fun `a full disk fails the check and keeps what is installed`() {
        assertIs<PackResult.Updated>(check())
        val before = store.installed()
        val firstUsed = store.usedBytes()

        server.publish { it.with("pack_version", 2) }
        val full = PackStore(File(dir, "packs").path, DiskFull(FileSystem.SYSTEM, 0))
        now += DAY
        val result = check(updater(packStore = full))
        assertIs<PackResult.Failed>(result)
        assertTrue("disk" in result.reason, result.reason)
        assertEquals(before, PackStore(File(dir, "packs").path).installed())
        assertEquals(1, PackStore(File(dir, "packs").path).appliedIndex()?.packVersion)
        assertEquals(firstUsed, store.usedBytes())
    }

    @Test
    fun `a full disk on a fresh install installs nothing`() {
        val full = PackStore(File(dir, "packs").path, DiskFull(FileSystem.SYSTEM, 2_000))
        assertIs<PackResult.Failed>(check(updater(packStore = full)))
        assertEquals(emptyList(), PackStore(File(dir, "packs").path).installed().stories)
        assertEquals(null, PackStore(File(dir, "packs").path).appliedIndex())
    }

    @Test
    fun `an upgrade from Build 3 data keeps progress and bundled stories`() {
        // Build 3 had only the preferences file; there is no packs folder at all.
        val prefs = File(dir, "giggle_hollow.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val progress: ProgressStore = PersistentProgressStore(createPreferencesDataStore(prefs.path, scope))
        runBlocking {
            progress.addPathFound("pips-big-paddle", "a")
            progress.addFriendsMet(listOf("pip", "bo"))
        }
        scope.cancel()
        val bytes = prefs.readBytes()
        assertFalse(File(dir, "packs").exists())

        val repo = ContentRepository(read = bundledReader(), packs = store, schedule = { 3 })
        assertEquals(listOf("goodnight-bo", "pips-big-paddle"), runBlocking { repo.storyIds() }, "before any download")
        assertIs<PackResult.Updated>(check())
        assertEquals(listOf("goodnight-bo", "pips-big-paddle", STONES), runBlocking { repo.storyIds() })

        assertContentEquals(bytes, prefs.readBytes(), "the Build 3 file is untouched")
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val again = PersistentProgressStore(createPreferencesDataStore(prefs.path, scope2))
        assertEquals(setOf("a"), runBlocking { again.pathsFound("pips-big-paddle") })
        assertEquals(setOf("pip", "bo"), runBlocking { again.friendsMet() })
        scope2.cancel()
        // A damaged installed.json (or one from a build that never wrote it) is an empty shelf, not a crash.
        File(dir, "packs/installed.json").writeText("{not json")
        assertEquals(emptyList(), PackStore(File(dir, "packs").path).installed().stories)
        assertEquals(
            listOf("goodnight-bo", "pips-big-paddle"),
            runBlocking {
                ContentRepository(
                    read = bundledReader(),
                    packs = PackStore(File(dir, "packs").path),
                    schedule = { 3 },
                ).storyIds()
            },
        )
    }

    @Test
    fun `a redirect inside the pack is followed, others are refused`() {
        val path = "stories/$STONES.json"
        val body = server.files.getValue(path)
        server.files["moved.json"] = body
        server.overrides[path] = { ex ->
            ex.responseHeaders.add("Location", "${server.root}moved.json")
            ex.sendResponseHeaders(301, -1)
        }
        assertIs<PackResult.Updated>(check())
        assertTrue(server.seen.any { it.path.endsWith("moved.json") })
    }

    @Test
    fun `redirects to another host, outside the prefix, with a query or too many are refused`() {
        val path = "stories/$STONES.json"
        val targets =
            listOf(
                "http://localhost:${server.port}${server.root}moved.json", // other host name
                "http://127.0.0.1:${server.port}/elsewhere/moved.json", // outside the prefix
                "${server.root}moved.json?x=1", // query data
                "${server.root}../moved.json", // dot segments
                "https://127.0.0.1:${server.port}${server.root}moved.json", // other scheme
            )
        server.files["moved.json"] = server.files.getValue(path)
        for (target in targets) {
            server.overrides[path] = { ex ->
                ex.responseHeaders.add("Location", target)
                ex.sendResponseHeaders(302, -1)
            }
            val r = check(force = true)
            assertIs<PackResult.Failed>(r, target)
            assertUntouched()
        }
        // A chain of three redirects is one too many.
        server.files["a.json"] = ByteArray(0)
        for (i in 1..3) {
            server.overrides["r$i.json"] = { ex ->
                ex.responseHeaders.add("Location", "${server.root}r${i + 1}.json")
                ex.sendResponseHeaders(302, -1)
            }
        }
        server.overrides[path] = { ex ->
            ex.responseHeaders.add("Location", "${server.root}r1.json")
            ex.sendResponseHeaders(302, -1)
        }
        assertIs<PackResult.Failed>(check(force = true))
        assertUntouched()
        assertTrue(server.seen.none { it.path.endsWith("moved.json") }, "a refused redirect is never requested")
    }

    @Test
    fun `a server that stops sending fails by timeout and the app moves on`() {
        val path = "stories/$STONES.json"
        server.overrides[path] = { ex ->
            ex.sendResponseHeaders(200, 5609)
            ex.responseBody.write(ByteArray(10))
            ex.responseBody.flush()
            Thread.sleep(2_500)
            ex.close()
        }
        val started = System.currentTimeMillis()
        val result = check(updater(transport = HttpUrlPackTransport(500, 400)))
        assertIs<PackResult.Failed>(result)
        assertTrue(System.currentTimeMillis() - started < 2_400, "read timeout, not the server's sleep")
        assertUntouched()
    }

    @Test
    fun `an HTTP error is a failure`() {
        server.files.remove("stories/$STONES.json")
        assertIs<PackResult.Failed>(check())
        assertUntouched()
    }

    @Test
    fun `off in settings means no request at all`() {
        enabled = false
        assertEquals(PackResult.Skipped(SkipReason.DISABLED), check(force = true))
        assertEquals(0, server.seen.size)
    }

    @Test
    fun `wifi only without wifi waits and makes no request, and the next check is not delayed`() {
        network = false
        assertEquals(PackResult.Skipped(SkipReason.NEEDS_WIFI), check(force = true))
        assertEquals(0, server.seen.size)
        network = true
        assertIs<PackResult.Updated>(check())
    }

    @Test
    fun `removing downloaded stories deletes them and nothing else, and they do not come straight back`() {
        assertIs<PackResult.Updated>(check())
        assertTrue(store.usedBytes() > 0)
        val applied = store.appliedIndex()
        val u = updater()
        assertTrue(runBlocking { u.removeDownloaded() })
        assertEquals(0L, store.usedBytes())
        assertEquals(null, store.installed().find(STONES))
        assertEquals(emptyList(), store.visibleIds(10))
        // The applied index (so the schedule) stays, and a reopened store agrees.
        assertEquals(applied?.packVersion, store.appliedIndex()?.packVersion)
        assertEquals(null, PackStore(File(dir, "packs").path).installed().find(STONES))
        // The automatic check does not run again for a day, so nothing is fetched behind the grown-up's back.
        val requests = server.seen.size
        now += DAY - 1
        assertEquals(PackResult.Skipped(SkipReason.NOT_DUE), check(u))
        assertEquals(requests, server.seen.size)
        // After a day it may fetch again; with downloads off it does not.
        now += 2
        enabled = false
        assertEquals(PackResult.Skipped(SkipReason.DISABLED), check(u))
        assertEquals(requests, server.seen.size)
        enabled = true
        assertIs<PackResult.Updated>(check(u))
        assertTrue(store.usedBytes() > 0)
    }

    @Test
    fun `checks run at most once a day and a 304 keeps the shelf`() {
        assertIs<PackResult.Updated>(check())
        val requests = server.seen.size
        now += DAY - 1
        assertEquals(PackResult.Skipped(SkipReason.NOT_DUE), check())
        assertEquals(requests, server.seen.size)
        now += 1
        assertEquals(PackResult.NotModified(), check())
        val last = server.seen.last()
        assertEquals(
            "\"v1\"",
            last.headers.entries
                .first { it.key.equals("If-None-Match", true) }
                .value,
        )
        assertEquals(listOf(STONES, SPLASH), store.visibleIds(10))
        // A clock that moved back makes the check run again instead of waiting.
        now -= 10 * DAY
        assertEquals(PackResult.NotModified(), check())
    }

    @Test
    fun `a new day moves the look-ahead window and a 304 still fills it`() {
        unlocked = 1
        val first = check()
        assertIs<PackResult.Updated>(first)
        assertEquals(listOf(STONES, SPLASH), first.installedIds, "positions 2 and 3 are inside the 7 ahead")
        // Unlock more later: nothing new to fetch, the answer is a plain 304.
        unlocked = 4
        now += DAY
        assertEquals(PackResult.NotModified(), check())
    }

    @Test
    fun `a withdrawn story loses its local copy after the new index is applied`() {
        assertIs<PackResult.Updated>(check())
        val oldDir = store.installed().find(SPLASH)!!.dir
        assertTrue(File(dir, "packs/stories/$oldDir").exists())
        server.publish {
            it.with("pack_version", 2).editStory(SPLASH) { s ->
                objectWithout(s, listOf("story", "narration")).with("withdrawn", true)
            }
        }
        now += DAY
        assertIs<PackResult.Updated>(check())
        assertEquals(null, store.installed().find(SPLASH))
        assertFalse(File(dir, "packs/stories/$oldDir").exists())
        assertEquals(listOf(STONES), store.visibleIds(10))
    }

    @Test
    fun `a changed story replaces the old copy and a failed replacement keeps it`() {
        assertIs<PackResult.Updated>(check())
        val old = store.installed().find(STONES)!!
        val path = "stories/$STONES.json"
        val edited =
            server.files
                .getValue(
                    path,
                ).decodeToString()
                .replace("Stepping Stones", "Stepping Stones Again")
                .encodeToByteArray()
        server.files[path] = edited
        server.publish(rehash = true) { it.with("pack_version", 2) }
        // The new file is cut short: the old copy keeps working.
        server.overrides[path] = { ex ->
            ex.sendResponseHeaders(200, edited.size.toLong())
            ex.responseBody.write(edited, 0, 10)
            ex.close()
        }
        now += DAY
        assertIs<PackResult.Failed>(check())
        assertEquals(old, store.installed().find(STONES))
        assertTrue(
            runBlocking {
                ContentRepository(read = bundledReader(), packs = store, schedule = { 3 }).story(STONES)
            }.title.endsWith("Stones"),
        )
        // Retry succeeds and the old folder is gone.
        server.overrides.clear()
        now += HOUR
        assertIs<PackResult.Updated>(check())
        val replaced = store.installed().find(STONES)!!
        assertTrue(replaced.dir != old.dir)
        assertFalse(File(dir, "packs/stories/${old.dir}").exists())
        assertEquals(
            "Pip and the Stepping Stones Again",
            runBlocking {
                ContentRepository(read = bundledReader(), packs = store, schedule = { 3 }).story(STONES)
            }.title,
        )
    }

    @Test
    fun `a story that fails the device checks is skipped once and the others install`() {
        val path = "stories/$STONES.json"
        server.files[path] =
            server.files
                .getValue(
                    path,
                ).decodeToString()
                .replace("\"pack\": \"public\"", "\"pack\": \"family\"")
                .encodeToByteArray()
        server.publish(rehash = true)
        val result = check()
        assertIs<PackResult.Updated>(result)
        assertEquals(listOf(SPLASH), result.installedIds)
        assertTrue(store.installed().find(STONES)!!.skipped)
        assertEquals(listOf(SPLASH), store.visibleIds(10))
        assertEquals(1, store.appliedIndex()?.packVersion, "the index is applied: the skipped story is handled")
        // Not retried while its sha is the same.
        val requests = server.seen.size
        now += DAY
        assertEquals(PackResult.NotModified(), check())
        assertEquals(requests + 1, server.seen.size, "only the index")
    }

    @Test
    fun `a broken replacement never removes the working copy and is not fetched again`() {
        assertIs<PackResult.Updated>(check())
        val before = store.readStoryText(STONES)
        val path = "stories/$STONES.json"
        server.files[path] = "{}".encodeToByteArray()
        server.publish(rehash = true) { it.with("pack_version", 2) }
        now += DAY
        assertIs<PackResult.Updated>(check())
        assertEquals(before, store.readStoryText(STONES))
        assertEquals(listOf(STONES), store.visibleIds(3))

        server.seen.clear()
        now += DAY
        assertIs<PackResult.NotModified>(check())
        assertTrue(server.seen.none { it.path.endsWith(path) }, "a refused file is not downloaded again")
    }

    @Test
    fun `a connection lost in a look-ahead story still delivers today's`() {
        server.overrides["stories/$SPLASH.json"] = { ex -> ex.close() }
        val result = check()
        assertIs<PackResult.Updated>(result)
        assertEquals(listOf(STONES), result.installedIds)
        assertEquals(1, store.appliedIndex()?.packVersion)
        assertEquals(listOf(STONES), store.visibleIds(3))

        server.overrides.clear()
        now += DAY
        assertEquals(listOf(SPLASH), assertIs<PackResult.Updated>(check()).installedIds)
    }

    @Test
    fun `every request looks the same whatever the device is`() {
        System.setProperty("http.agent", "Dalvik/2.1.0 (Linux; U; Android 15; Pixel Tablet Build/X)")
        assertIs<PackResult.Updated>(check())
        val allowed =
            setOf("host", "connection", "accept", "accept-encoding", "accept-language", "user-agent") +
                setOf("cache-control", "pragma") // Java's "no-cache", because caching is off
        server.seen.forEach { r ->
            val sent = r.headers.mapKeys { it.key.lowercase() }
            assertEquals("GiggleHollow", sent["user-agent"])
            assertEquals("en", sent["accept-language"])
            assertEquals(emptySet(), sent.keys - allowed, "unexpected header on ${r.path}")
            assertEquals(null, r.query)
        }
    }

    @Test
    fun `past the storage cap look-ahead stories are not fetched but today's is`() {
        File(dir, "packs/stories/old").apply { mkdirs() }.resolve("blob").writeBytes(ByteArray(100))
        unlocked = 3
        val result = check(updater(cap = 50))
        assertIs<PackResult.Updated>(result)
        assertEquals(listOf(STONES), result.installedIds)
        assertTrue(result.storageCapReached)
        assertEquals(null, store.installed().find(SPLASH))
    }

    @Test
    fun `an index that breaks a rule is refused whole`() {
        val good = server.files.getValue("index.json")
        for (bad in listOf("../x", "stories/../x.json", "Stories/A.json", "stories//a.json", "stories/a b.json")) {
            server.files["index.json"] = good
            server.publish { it.editStory(STONES) { s -> s.with("story", bad) } }
            // `story` must be an object: a string is a parse failure, which is also refused.
            assertIs<PackResult.Failed>(check(force = true), bad)
            assertUntouched()
        }
        server.files["index.json"] = good
        server.publish { idx ->
            idx.editStory(STONES) { s ->
                val ref = s["story"] as kotlinx.serialization.json.JsonObject
                kotlinx.serialization.json.JsonObject(
                    s +
                        (
                            "story" to
                                kotlinx.serialization.json.JsonObject(
                                    ref + ("path" to JsonPrimitive("stories/../../x.json")),
                                )
                        ),
                )
            }
        }
        assertIs<PackResult.Failed>(check(force = true))
        assertUntouched()
    }

    @Test
    fun `schedulePlayable marks newer min_app_version and withdrawn entries unplayable`() {
        server.publish { it.editStory(SPLASH) { s -> s.with("min_app_version", "1.0.1") } }
        unlocked = 5
        assertIs<PackResult.Updated>(check())
        val oldRepo =
            ContentRepository(read = bundledReader(), packs = store, schedule = { 5 }, appVersion = { "1.0.0" })
        val newRepo =
            ContentRepository(read = bundledReader(), packs = store, schedule = { 5 }, appVersion = { "1.0.1" })
        // pack-example: [goodnight-bo (bundled), pips-big-paddle (bundled), stones, splash (1.0.1), withdrawn]
        assertEquals(listOf(true, true, true, false, false), runBlocking { oldRepo.schedulePlayable() })
        assertEquals(listOf(true, true, true, true, false), runBlocking { newRepo.schedulePlayable() })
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

private fun objectWithout(
    o: kotlinx.serialization.json.JsonObject,
    keys: List<String>,
) = kotlinx.serialization.json.JsonObject(o.filterKeys { it !in keys })

private fun kotlinx.serialization.json.JsonObject.with(
    key: String,
    value: Boolean,
) = kotlinx.serialization.json.JsonObject(this + (key to JsonPrimitive(value)))

private class RecordingPlayer : ClipPlayer {
    val played = mutableListOf<Pair<ByteArray, List<List<Double>>>>()
    val spans = mutableListOf<Triple<Double, Double, Float>>()

    override suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        played += clipBytes to wordTimings
    }

    override suspend fun playSpan(
        clipBytes: ByteArray,
        startS: Double,
        endS: Double,
        rate: Float,
    ) {
        spans += Triple(startS, endS, rate)
    }

    override fun stop() = Unit
}

private class SilentNarrator : Narrator {
    val said = mutableListOf<String>()

    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        said += text
    }

    override fun stop() = Unit
}

/** A file system that runs out of space after [budget] written bytes. */
private class DiskFull(
    delegate: FileSystem,
    private var budget: Long,
) : ForwardingFileSystem(delegate) {
    override fun sink(
        file: Path,
        mustCreate: Boolean,
    ): Sink = limited(super.sink(file, mustCreate))

    override fun appendingSink(
        file: Path,
        mustExist: Boolean,
    ): Sink = limited(super.appendingSink(file, mustExist))

    private fun limited(inner: Sink): Sink =
        object : okio.ForwardingSink(inner) {
            override fun write(
                source: okio.Buffer,
                byteCount: Long,
            ) {
                budget -= byteCount
                if (budget < 0) throw IOException("No space left on device")
                super.write(source, byteCount)
            }
        }
}
