package com.code7.kidsstories.keepsakes

import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.narration.runWordTimer
import com.code7.kidsstories.narration.wordHoldMs
import com.code7.kidsstories.narration.wordsOf
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Reads the pages of [storyId] in the recorded family voice and everything else with [narrator]. A page without a
 * recording, or with a missing or damaged one, is read by [narrator] without a word to the child (D6).
 *
 * The recording is never talked over or cut short by the app: whatever else wants to speak waits for its end. A tap on
 * a word, the speaker button or leaving the page stops it. Recordings have no word timings, so the highlight is an
 * estimate: the length of the recording shared out over the words as their letters suggest.
 */
class FamilyNarrator(
    private val narrator: Narrator,
    private val keepsakes: Keepsakes,
    private val storyId: String,
    private val soundOn: () -> Boolean,
) : Narrator {
    // Completed to cut the recording off; null when none is playing.
    private var cut: CompletableDeferred<Unit>? = null
    private var ended: CompletableDeferred<Unit>? = null

    override val readingPage: Boolean get() = ended != null

    override suspend fun awaitPage() {
        // A loop: the speaker button may have started the recording again in the meantime.
        while (true) ended?.await() ?: return
    }

    override fun startStory(storyId: String?) = narrator.startStory(storyId)

    override suspend fun sayPage(
        pageId: String,
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        stop()
        val length = if (soundOn()) keepsakes.play(KeepsakeStore.pageFile(storyId, pageId)) else 0
        if (length <= 0) {
            narrator.say(text, rate, onWord)
            return
        }
        val stopSignal = CompletableDeferred<Unit>()
        val end = CompletableDeferred<Unit>()
        cut = stopSignal
        ended = end
        try {
            coroutineScope {
                val words = wordsOf(text)
                val estimate = words.sumOf { wordHoldMs(it, 1f) }.coerceAtLeast(1)
                val highlight =
                    launch {
                        runWordTimer(text, 1f, { word, _ -> wordHoldMs(word, 1f) * length / estimate }, onWord)
                    }
                withTimeoutOrNull(length.toLong()) { stopSignal.await() }
                highlight.cancel()
            }
        } finally {
            if (cut === stopSignal) {
                // Also when the wait was cancelled: the recording never outlives its page.
                keepsakes.stopPlaying()
                cut = null
                ended = null
            }
            end.complete(Unit)
            onWord(-1)
        }
    }

    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        awaitPage()
        narrator.say(text, rate, onWord)
    }

    override suspend fun sayWord(
        text: String,
        wordIndex: Int,
        rate: Float,
    ) {
        stop()
        narrator.sayWord(text, wordIndex, rate)
    }

    override fun stop() {
        cut?.let {
            keepsakes.stopPlaying()
            cut = null
            ended = null
            it.complete(Unit)
        }
        narrator.stop()
    }
}

/** A friend's own recorded sound in place of the app's, wherever that friend makes it. */
class OwnSounds(
    private val inner: Sounds,
    private val keepsakes: Keepsakes,
) : Sounds {
    override fun play(sfx: Sfx) {
        val friend = sfx.fileName.substringAfter("voice_", "")
        if (friend.isEmpty() || keepsakes.playEffect(KeepsakeStore.soundFile(friend)) <= 0) inner.play(sfx)
    }
}
