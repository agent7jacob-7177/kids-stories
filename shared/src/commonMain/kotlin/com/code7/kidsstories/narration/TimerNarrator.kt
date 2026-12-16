package com.code7.kidsstories.narration

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal object TimerTiming {
    const val TIMER_BASE_MS = 250L
    const val TIMER_PER_LETTER_MS = 22L
    const val TIMER_TAIL_MS = 200L
}

/** How long the prototype holds a word: 250 ms plus 22 ms per letter, slowed by a slower [rate]. */
internal fun wordHoldMs(
    word: String,
    rate: Float,
): Long = ((TimerTiming.TIMER_BASE_MS + word.length * TimerTiming.TIMER_PER_LETTER_MS) / rate).toLong()

/** Walks the words of [text] on a timer, as the prototype's `timed()` does. Does not report the end. */
internal suspend fun runWordTimer(
    text: String,
    rate: Float,
    perWordMs: (word: String, rate: Float) -> Long = ::wordHoldMs,
    onWord: (Int) -> Unit,
) {
    for ((i, word) in wordsOf(text).withIndex()) {
        onWord(i)
        delay(perWordMs(word, rate))
    }
}

/**
 * Highlights the words on a timer without making a sound: the last fallback, and what to use when sound is off.
 * Time comes from coroutine `delay`, so tests run it on virtual time.
 */
class TimerNarrator : Narrator {
    private var stopSignal: CompletableDeferred<Unit>? = null

    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        stop()
        val signal = CompletableDeferred<Unit>()
        stopSignal = signal
        try {
            coroutineScope {
                val reading =
                    launch {
                        runWordTimer(text, rate, onWord = onWord)
                        delay(TimerTiming.TIMER_TAIL_MS)
                    }
                val watcher = launch { signal.await().also { reading.cancel() } }
                reading.join()
                watcher.cancel()
            }
        } finally {
            if (stopSignal === signal) stopSignal = null
            onWord(-1)
        }
    }

    override fun stop() {
        stopSignal?.complete(Unit)
    }
}
