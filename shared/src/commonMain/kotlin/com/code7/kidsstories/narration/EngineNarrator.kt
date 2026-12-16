package com.code7.kidsstories.narration

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private object EngineTiming {
    const val NO_RANGE_GRACE_MS = 700L
    const val GUESS_WORD_MS = 380f
    const val SAFETY_BASE_MS = 2500L
    const val SAFETY_PER_WORD_MS = 650f
}

/** What a platform speech engine reports. Either may be called from any thread. */
internal interface VoiceListener {
    /** The engine is about to speak the text starting at UTF-16 [offset]. */
    fun onRange(offset: Int)

    /** The utterance ended, was cancelled or failed. */
    fun onEnd()
}

/** The little the shared narrator needs from `TextToSpeech` or `AVSpeechSynthesizer`. */
internal interface VoiceEngine {
    /**
     * Starts speaking [text] at [rate] times the prototype's speed (0.9 of the engine's normal, pitch 1.1).
     * Returns false when it could not start.
     */
    fun speak(
        text: String,
        rate: Float,
        listener: VoiceListener,
    ): Boolean

    fun stop()
}

/**
 * A [Narrator] over a [VoiceEngine]. [engine] returns the engine once it is ready, or null when it failed to start or
 * has no English voice; then [fallback] (the timer) does the job. If the engine speaks but never reports a word
 * range, words are stepped on a guess after 700 ms, as the prototype does.
 */
internal class EngineNarrator(
    private val engine: suspend () -> VoiceEngine?,
    private val fallback: Narrator = TimerNarrator(),
) : Narrator {
    private var current: Channel<Int>? = null
    private var active: VoiceEngine? = null

    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        stop()
        val voice = engine()
        if (voice == null) {
            fallback.say(text, rate, onWord)
            return
        }
        val events = Channel<Int>(Channel.UNLIMITED)
        current = events
        active = voice
        val listener =
            object : VoiceListener {
                override fun onRange(offset: Int) {
                    events.trySend(offset)
                }

                override fun onEnd() {
                    events.trySend(END)
                }
            }
        var spoke = false
        try {
            spoke = voice.speak(text, rate, listener)
            if (spoke) follow(text, rate, events, onWord) else fallback.say(text, rate, onWord)
        } finally {
            if (current === events) {
                current = null
                active = null
            }
            events.close()
            // The fallback has already reported the end of the line.
            if (spoke) onWord(-1)
        }
    }

    private suspend fun follow(
        text: String,
        rate: Float,
        events: Channel<Int>,
        onWord: (Int) -> Unit,
    ) = coroutineScope {
        var sawRange = false
        val guess =
            launch {
                delay(EngineTiming.NO_RANGE_GRACE_MS)
                if (!sawRange) {
                    runWordTimer(text, rate, perWordMs = {
                        _,
                        r,
                        ->
                        (EngineTiming.GUESS_WORD_MS / r).toLong()
                    }, onWord = onWord)
                }
            }
        val limit = EngineTiming.SAFETY_BASE_MS + (wordsOf(text).size * EngineTiming.SAFETY_PER_WORD_MS / rate).toLong()
        withTimeoutOrNull(limit) {
            var last = -1
            for (event in events) {
                if (event == END) break
                sawRange = true
                guess.cancel()
                val index = wordIndexAt(text, event)
                if (index != last && index >= 0) {
                    last = index
                    onWord(index)
                }
            }
        }
        guess.cancel()
        active?.stop()
    }

    override fun stop() {
        current?.trySend(END)
        active?.stop()
        fallback.stop()
    }

    private companion object {
        const val END = -1
    }
}
