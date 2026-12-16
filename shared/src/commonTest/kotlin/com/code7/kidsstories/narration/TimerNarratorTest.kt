package com.code7.kidsstories.narration

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TimerNarratorTest {
    private val text = "Pip hops  to the pond"

    @Test
    fun eachWordHoldsTwoFiftyPlusTwentyTwoPerLetter() =
        runTest {
            val seen = mutableListOf<Pair<Int, Long>>()
            TimerNarrator().say(text) { seen += it to currentTime }
            // Pip 3, hops 4, to 2, the 3, pond 4 letters. The last word is followed by a 200 ms tail, then -1.
            val starts = listOf(0L, 316L, 654L, 948L, 1264L)
            assertEquals(starts.mapIndexed { i, t -> i to t }, seen.dropLast(1))
            assertEquals(-1 to 1264L + 250 + 4 * 22 + 200, seen.last())
        }

    @Test
    fun slowerRateStretchesEveryWord() =
        runTest {
            val seen = mutableListOf<Long>()
            TimerNarrator().say("one two", rate = 0.5f) { if (it >= 0) seen += currentTime }
            assertEquals(listOf(0L, (250 + 3 * 22) * 2L), seen)
        }

    @Test
    fun stopEndsSayAtOnceAndClearsTheHighlight() =
        runTest {
            val narrator = TimerNarrator()
            val seen = mutableListOf<Int>()
            val job = launch { narrator.say(text) { seen += it } }
            testScheduler.advanceTimeBy(400)
            testScheduler.runCurrent()
            assertEquals(listOf(0, 1), seen)
            narrator.stop()
            testScheduler.runCurrent()
            assertTrue(job.isCompleted)
            assertEquals(listOf(0, 1, -1), seen)
            assertEquals(400L, currentTime)
        }

    @Test
    fun aNewLineStopsTheOldOne() =
        runTest {
            val narrator = TimerNarrator()
            val first = mutableListOf<Int>()
            val second = mutableListOf<Int>()
            val job = launch { narrator.say("one two three") { first += it } }
            testScheduler.advanceTimeBy(100)
            launch { narrator.say("four") { second += it } }
            testScheduler.advanceUntilIdle()
            assertTrue(job.isCompleted)
            assertEquals(listOf(0, -1), first)
            assertEquals(listOf(0, -1), second)
        }
}
