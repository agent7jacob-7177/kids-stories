package com.code7.kidsstories.narration

import com.code7.kidsstories.pack.InstalledState
import com.code7.kidsstories.pack.InstalledStory
import com.code7.kidsstories.pack.PackStore
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/** A line shared by a day and a bedtime story plays at the right pace (task 2235). */
class ClipPaceTest {
    private class Player : ClipPlayer {
        val plays = mutableListOf<Pair<String, Float>>()
        val spans = mutableListOf<Float>()

        override suspend fun play(
            clipBytes: ByteArray,
            wordTimings: List<List<Double>>,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) {
            plays += clipBytes.decodeToString() to rate
        }

        override suspend fun playSpan(
            clipBytes: ByteArray,
            startS: Double,
            endS: Double,
            rate: Float,
        ) {
            spans += rate
        }

        override fun stop() = Unit
    }

    private object Silent : Narrator {
        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) = Unit

        override fun stop() = Unit
    }

    private val line = "Can you tap the log to find Fern?"
    private val bedtime = setOf("night", "family-night")

    private fun manifest(vararg files: String) =
        """{"version":1,"clips":{""" +
            files.joinToString(",") { """"$line": {"file":"$it","duration":1.0,"words":[[0.0,0.5]]}""" } + "}}"

    private fun store(stories: List<Pair<String, String>>): PackStore {
        val dir = Files.createTempDirectory("pace").toFile()
        val store = PackStore(File(dir, "packs").path)
        val installed = mutableListOf<InstalledStory>()
        for ((id, body) in stories) {
            val d = id
            val folder = store.storyDir(d).toString()
            File(folder).mkdirs()
            File(folder, "clip.m4a").writeText(body)
            File(folder, "narration.json").writeText(
                """{"format":"kids-stories-narration/1","story":"$id","clips":{"$line":""" +
                    """{"file":"clip.m4a","duration":1.0,"sha256":"x","bytes":1,"words":[[0.0,0.5]]}}}""",
            )
            installed += InstalledStory(id, "s", "n", d)
        }
        store.saveInstalled(InstalledState(stories = installed))
        return store
    }

    private suspend fun played(
        playing: String,
        rate: Float,
        packs: PackStore? = null,
        family: PackStore? = null,
        bundled: String = """{"version":1,"clips":{}}""",
        word: Boolean = false,
    ): Pair<String, Float> {
        val player = Player()
        val narrator =
            ClipNarrator(
                inner = { Silent },
                clipPlayer = { player },
                loadManifest = { bundled },
                readClip = { it.encodeToByteArray() },
                packs = packs,
                family = family,
                isBedtime = { it in bedtime },
            )
        narrator.startStory(playing)
        if (word) {
            narrator.sayWord(line, 0, rate)
            return "span" to player.spans.single()
        }
        narrator.say(line, rate) {}
        return player.plays.single()
    }

    @Test
    fun `bundled day clip in a bedtime story is slowed and the other way round is sped up`() =
        runTest {
            val day = manifest("day/x.m4a")
            assertEquals("files/voice/day/x.m4a" to 0.85f, played("night", 0.82f, bundled = day))
            assertEquals("files/voice/day/x.m4a" to 1f, played("day", 1f, bundled = day))
            assertEquals(0.85f, played("night", 0.82f, bundled = day, word = true).second)
            val bed = manifest("night/x.m4a")
            assertEquals(1f / 0.85f, played("day", 1f, bundled = bed).second)
            assertEquals(1f, played("night", 0.82f, bundled = bed).second)
            assertEquals(1f / 0.85f, played("day", 1f, bundled = bed, word = true).second)
        }

    @Test
    fun `a story prefers its own downloaded clip over the bundled one, in either install order`() =
        runTest {
            val bundled = manifest("day/x.m4a")
            for (order in listOf(
                listOf("day" to "DAY", "night" to "NIGHT"),
                listOf("night" to "NIGHT", "day" to "DAY"),
            )) {
                val packs = store(order)
                assertEquals("NIGHT" to 1f, played("night", 0.82f, packs, bundled = bundled))
                assertEquals("DAY" to 1f, played("day", 1f, packs, bundled = bundled))
            }
        }

    @Test
    fun `bundled clip beats another story's downloaded clip, which plays at the right speed`() =
        runTest {
            val packs = store(listOf("night" to "NIGHT"))
            assertEquals(
                "files/voice/day/x.m4a" to 0.85f,
                played("other-night", 0.82f, packs, bundled = manifest("day/x.m4a")),
            )
            assertEquals("NIGHT" to 1f / 0.85f, played("other-day", 1f, packs))
            assertEquals("NIGHT" to 1f, played("other-night", 0.82f, packs))
        }

    @Test
    fun `a family story gets its own clip and the public one is slowed or sped up`() =
        runTest {
            val packs = store(listOf("day" to "DAY"))
            val family = store(listOf("family-night" to "FAMILY"))
            assertEquals("FAMILY" to 1f, played("family-night", 0.82f, packs, family))
            assertEquals("DAY" to 1f, played("day", 1f, packs, family))
            assertEquals("DAY" to 0.85f, played("other-night", 0.82f, packs, null))
            assertEquals("FAMILY" to 1f / 0.85f, played("other-day", 1f, null, family))
        }
}
