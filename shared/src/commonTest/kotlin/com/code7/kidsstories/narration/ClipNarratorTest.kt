package com.code7.kidsstories.narration

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Fake ClipPlayer that records what it was told to play. */
private class FakeClipPlayer : ClipPlayer {
    var played = false
    var lastTimings = emptyList<List<Double>>()
    var lastOnWord: ((Int) -> Unit)? = null
    var lastRate = -1f
    val spans = mutableListOf<Triple<Double, Double, Float>>()

    override suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        played = true
        lastRate = rate
        lastTimings = wordTimings
        lastOnWord = onWord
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

/** Fake Narrator that records what it was told to say. */
private class FakeInnerNarrator : Narrator {
    val said = mutableListOf<String>()
    var stops = 0
    val wordsSaid = mutableListOf<Pair<String, Int>>()

    override suspend fun sayWord(
        text: String,
        wordIndex: Int,
        rate: Float,
    ) {
        wordsSaid += text to wordIndex
    }

    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        said += text
        onWord(-1)
    }

    override fun stop() {
        stops++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ClipNarratorTest {
    /** Build a manifest JSON string with one known key. */
    private fun buildManifest(key: String): String {
        val file = "test/$key.m4a"
        val words = listOf(listOf(0.1, 0.3), listOf(0.5, 0.8))
        val json =
            """
            {
              "version": 1,
              "voice": {"name": "D", "settings": {"seed": 1363, "tempo": {"bedtime": 0.85}}},
              "notes": "test",
              "clips": {
                "$key": {"file": "$file", "duration": 1.0, "words": $words}
              }
            }
            """.trimIndent()
        return json
    }

    /** Return a fake readClip that returns empty bytes for any path. */
    private val fakeReadClip: suspend (String) -> ByteArray = { byteArrayOf() }

    /** Test that an exact-hit key plays the clip with its timings. */
    @Test
    fun exactHitPlaysTheClip() =
        runTest {
            val key = "Hello world"
            val manifest = buildManifest(key)
            val player = FakeClipPlayer()
            val inner = FakeInnerNarrator()
            val narrator =
                ClipNarrator(
                    inner = { inner },
                    clipPlayer = { player },
                    loadManifest = { manifest },
                    readClip = fakeReadClip,
                )
            val wordCalls = mutableListOf<Int>()
            narrator.say(key, rate = 1.0f) { wordCalls += it }
            // Trigger the fake player's onWord callbacks
            player.lastOnWord?.invoke(0)
            player.lastOnWord?.invoke(1)
            player.lastOnWord?.invoke(-1)
            assertEquals(listOf(0, 1, -1), wordCalls)
            assertEquals(listOf(listOf(0.1, 0.3), listOf(0.5, 0.8)), player.lastTimings)
            assertEquals(0, inner.said.size)
        }

    /** Test that a whitespace variant of a key hits the same clip. */
    @Test
    fun whitespaceVariantHitsTheClip() =
        runTest {
            val key = "Hello world"
            val manifest = buildManifest(key)
            val player = FakeClipPlayer()
            val inner = FakeInnerNarrator()
            val narrator =
                ClipNarrator(
                    inner = { inner },
                    clipPlayer = { player },
                    loadManifest = { manifest },
                    readClip = fakeReadClip,
                )
            for (variant in listOf("Hello  world", "  Hello world ", "Hello\tworld", "Hello\n world")) {
                player.played = false
                val wordCalls = mutableListOf<Int>()
                narrator.say(variant, rate = 1.0f) { wordCalls += it }
                player.lastOnWord?.invoke(0)
                player.lastOnWord?.invoke(1)
                player.lastOnWord?.invoke(-1)
                assertTrue(player.played, "no clip for ${variant.replace("\n", "\\n").replace("\t", "\\t")}")
                assertEquals(listOf(0, 1, -1), wordCalls)
            }
            assertEquals(0, inner.said.size)
        }

    /** Test that a miss goes to the inner narrator. */
    @Test
    fun missGoesToInner() =
        runTest {
            val manifest = buildManifest("known key")
            val player = FakeClipPlayer()
            val inner = FakeInnerNarrator()
            val narrator =
                ClipNarrator(
                    inner = { inner },
                    clipPlayer = { player },
                    loadManifest = { manifest },
                    readClip = fakeReadClip,
                )
            narrator.say("unknown text", rate = 1.0f)
            assertEquals(listOf("unknown text"), inner.said)
            assertEquals(0, player.lastTimings.size)
        }

    /** Test that empty words go to the inner narrator. */
    @Test
    fun emptyWordsGoToInner() =
        runTest {
            val json =
                """
                {
                  "version": 1,
                  "voice": {"name": "D", "settings": {"seed": 1363}},
                  "notes": "test",
                  "clips": {
                    "empty clip": {"file": "empty.m4a", "duration": 0.0, "words": []}
                  }
                }
                """.trimIndent()
            val player = FakeClipPlayer()
            val inner = FakeInnerNarrator()
            val narrator =
                ClipNarrator(
                    inner = { inner },
                    clipPlayer = { player },
                    loadManifest = { json },
                    readClip = fakeReadClip,
                )
            narrator.say("empty clip", rate = 1.0f)
            assertEquals(listOf("empty clip"), inner.said)
            assertFalse(player.played)
        }

    /** Test that player throwing goes to the inner narrator. */
    @Test
    fun playerThrowingGoesToInner() =
        runTest {
            val key = "Hello world"
            val manifest = buildManifest(key)
            val player =
                object : ClipPlayer {
                    override suspend fun play(
                        clipBytes: ByteArray,
                        wordTimings: List<List<Double>>,
                        rate: Float,
                        onWord: (index: Int) -> Unit,
                    ): Unit = error("player broken")

                    override suspend fun playSpan(
                        clipBytes: ByteArray,
                        startS: Double,
                        endS: Double,
                        rate: Float,
                    ): Unit = error("player broken")

                    override fun stop() = Unit
                }
            val inner = FakeInnerNarrator()
            val narrator =
                ClipNarrator(
                    inner = { inner },
                    clipPlayer = { player },
                    loadManifest = { manifest },
                    readClip = fakeReadClip,
                )
            narrator.say(key, rate = 1.0f)
            assertEquals(listOf(key), inner.said)
        }

    /** Test that CancellationException propagates (not swallowed). */
    @Test
    fun cancellationPropagates() =
        runTest {
            val key = "Hello world"
            val manifest = buildManifest(key)
            val player =
                object : ClipPlayer {
                    override suspend fun play(
                        clipBytes: ByteArray,
                        wordTimings: List<List<Double>>,
                        rate: Float,
                        onWord: (index: Int) -> Unit,
                    ): Unit = throw CancellationException("cancelled")

                    override suspend fun playSpan(
                        clipBytes: ByteArray,
                        startS: Double,
                        endS: Double,
                        rate: Float,
                    ): Unit = error("player broken")

                    override fun stop() = Unit
                }
            val inner = FakeInnerNarrator()
            val narrator =
                ClipNarrator(
                    inner = { inner },
                    clipPlayer = { player },
                    loadManifest = { manifest },
                    readClip = fakeReadClip,
                )
            val exception =
                try {
                    narrator.say(key, rate = 1.0f)
                    null
                } catch (e: CancellationException) {
                    e
                }
            assertEquals("cancelled", exception?.message)
            assertEquals(0, inner.said.size)
        }

    /** Test that the manifest is loaded once across multiple calls. */
    @Test
    fun manifestLoadedOnceAcrossCalls() =
        runTest {
            val key = "Hello world"
            val manifest = buildManifest(key)
            var loadCount = 0
            val player = FakeClipPlayer()
            val inner = FakeInnerNarrator()
            val narrator =
                ClipNarrator(
                    inner = { inner },
                    clipPlayer = { player },
                    loadManifest = {
                        loadCount++
                        manifest
                    },
                    readClip = fakeReadClip,
                )
            val wordCalls1 = mutableListOf<Int>()
            val wordCalls2 = mutableListOf<Int>()
            narrator.say(key, rate = 1.0f) { wordCalls1 += it }
            player.lastOnWord?.invoke(0)
            player.lastOnWord?.invoke(1)
            player.lastOnWord?.invoke(-1)
            narrator.say(key, rate = 1.0f) { wordCalls2 += it }
            player.lastOnWord?.invoke(0)
            player.lastOnWord?.invoke(1)
            player.lastOnWord?.invoke(-1)
            assertEquals(1, loadCount)
            assertEquals(listOf(0, 1, -1), wordCalls1)
            assertEquals(listOf(0, 1, -1), wordCalls2)
        }

    private fun manifestWith(file: String) =
        """
        {"version": 1, "clips": {"Hi there": {"file": "$file", "duration": 1.0, "words": [[0.1, 0.3], [0.5, 0.8]]}}}
        """.trimIndent()

    private suspend fun rateFor(
        file: String,
        sayRate: Float,
    ): Float {
        val player = FakeClipPlayer()
        val manifest = manifestWith(file)
        ClipNarrator(
            inner = { FakeInnerNarrator() },
            clipPlayer = { player },
            loadManifest = { manifest },
            readClip = fakeReadClip,
        ).say("Hi there", rate = sayRate)
        assertTrue(player.played)
        return player.lastRate
    }

    @Test
    fun bedtimeCommonClipPlaysAtPointEightFive() = runTest { assertEquals(0.85f, rateFor("common/abc.m4a", 0.82f)) }

    @Test
    fun bedtimeStoryClipPlaysAtNormalSpeed() = runTest { assertEquals(1f, rateFor("story/abc.m4a", 0.82f)) }

    @Test
    fun normalCommonClipPlaysAtNormalSpeed() = runTest { assertEquals(1f, rateFor("common/abc.m4a", 1f)) }

    @Test
    fun tappedWordPlaysItsSpanOfTheClip() =
        runTest {
            val player = FakeClipPlayer()
            val inner = FakeInnerNarrator()
            val manifest = manifestWith("story/abc.m4a")
            val narrator = ClipNarrator({ inner }, { player }, { manifest }, fakeReadClip)
            narrator.sayWord("Hi  there", 1, 1f)
            assertEquals(listOf(Triple(0.5, 0.8, 1f)), player.spans)
            assertFalse(player.played)
            assertEquals(0, inner.wordsSaid.size)
        }

    @Test
    fun tappedWordInBedtimeCommonClipUsesTheBedtimeRate() =
        runTest {
            val player = FakeClipPlayer()
            val manifest = manifestWith("common/abc.m4a")
            val narrator = ClipNarrator({ FakeInnerNarrator() }, { player }, { manifest }, fakeReadClip)
            narrator.sayWord("Hi there", 0, 0.82f)
            assertEquals(listOf(Triple(0.1, 0.3, 0.85f)), player.spans)
        }

    @Test
    fun tappedWordWithoutAClipOrTimingFallsBackToInner() =
        runTest {
            val player = FakeClipPlayer()
            val inner = FakeInnerNarrator()
            val manifest = manifestWith("story/abc.m4a")
            val narrator = ClipNarrator({ inner }, { player }, { manifest }, fakeReadClip)
            narrator.sayWord("No clip here", 1, 1f)
            narrator.sayWord("Hi there", 5, 1f)
            assertEquals(listOf("No clip here" to 1, "Hi there" to 5), inner.wordsSaid)
            assertTrue(player.spans.isEmpty())
        }

    @Test
    fun tappedWordFallsBackToInnerWhenSpanPlaybackFails() =
        runTest {
            val inner = FakeInnerNarrator()
            val manifest = manifestWith("story/abc.m4a")
            val failing =
                object : ClipPlayer by FakeClipPlayer() {
                    override suspend fun playSpan(
                        clipBytes: ByteArray,
                        startS: Double,
                        endS: Double,
                        rate: Float,
                    ): Unit = error("broken")
                }
            ClipNarrator({ inner }, { failing }, { manifest }, fakeReadClip).sayWord("Hi there", 0, 1f)
            assertEquals(listOf("Hi there" to 0), inner.wordsSaid)
        }

    @Test
    fun defaultSayWordSpeaksJustThatWord() =
        runTest {
            // The interface default, through a narrator that does not override it.
            val spoken = mutableListOf<String>()
            val narrator =
                object : Narrator {
                    override suspend fun say(
                        text: String,
                        rate: Float,
                        onWord: (index: Int) -> Unit,
                    ) {
                        spoken += text
                    }

                    override fun stop() = Unit
                }
            narrator.sayWord("one two three", 1)
            narrator.sayWord("one two three", 9)
            assertEquals(listOf("two"), spoken)
        }
}
