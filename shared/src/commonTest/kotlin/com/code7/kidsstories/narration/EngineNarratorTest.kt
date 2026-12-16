package com.code7.kidsstories.narration

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class FakeEngine(
    private val accept: Boolean = true,
) : VoiceEngine {
    var listener: VoiceListener? = null
    var stops = 0
    var lastRate = 0f

    override fun speak(
        text: String,
        rate: Float,
        listener: VoiceListener,
    ): Boolean {
        this.listener = listener
        lastRate = rate
        return accept
    }

    override fun stop() {
        stops++
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class EngineNarratorTest {
    private val text = "Let's hop to the pond"

    @Test
    fun noEngineUsesTheTimer() =
        runTest {
            val seen = mutableListOf<Int>()
            EngineNarrator(engine = { null }).say("one two", onWord = { seen += it })
            assertEquals(listOf(0, 1, -1), seen)
        }

    @Test
    fun anEngineThatCannotStartUsesTheTimer() =
        runTest {
            val seen = mutableListOf<Int>()
            EngineNarrator(engine = { FakeEngine(accept = false) }).say("one two", onWord = { seen += it })
            assertEquals(listOf(0, 1, -1), seen)
        }

    @Test
    fun rangeOffsetsBecomeWordIndexesOnceEach() =
        runTest {
            val engine = FakeEngine()
            val seen = mutableListOf<Int>()
            val job = launch { EngineNarrator(engine = { engine }).say(text, rate = 0.82f) { seen += it } }
            testScheduler.runCurrent()
            assertEquals(0.82f, engine.lastRate)
            val l = checkNotNull(engine.listener)
            l.onRange(0)
            l.onRange(3) // the apostrophe: still "Let's"
            l.onRange(text.indexOf("hop"))
            l.onRange(text.indexOf("pond"))
            l.onEnd()
            testScheduler.runCurrent()
            assertTrue(job.isCompleted)
            assertEquals(listOf(0, 1, 4, -1), seen)
        }

    @Test
    fun stopReturnsAtOnceAndStopsTheEngine() =
        runTest {
            val engine = FakeEngine()
            val narrator = EngineNarrator(engine = { engine })
            val seen = mutableListOf<Int>()
            val job = launch { narrator.say(text) { seen += it } }
            testScheduler.runCurrent()
            engine.listener!!.onRange(0)
            testScheduler.runCurrent()
            narrator.stop()
            testScheduler.runCurrent()
            assertTrue(job.isCompleted)
            assertTrue(engine.stops > 0)
            assertEquals(listOf(0, -1), seen)
        }

    @Test
    fun withoutRangeCallbacksWordsStepOnAGuess() =
        runTest {
            val engine = FakeEngine()
            val seen = mutableListOf<Int>()
            val job = launch { EngineNarrator(engine = { engine }).say("one two three") { seen += it } }
            testScheduler.advanceTimeBy(700 + 380 + 10)
            testScheduler.runCurrent()
            assertEquals(listOf(0, 1), seen)
            engine.listener!!.onEnd()
            testScheduler.runCurrent()
            assertTrue(job.isCompleted)
            assertEquals(listOf(0, 1, -1), seen)
        }
}
