package com.code7.kidsstories.narration

/**
 * Reads text aloud and reports which word is being spoken. Nothing outside `narration/` may depend on which
 * implementation is in use (platform voice, recorded clips, or the timer).
 */
interface Narrator {
    /**
     * Speaks [text] and suspends until it is finished or [stop] is called. [rate] multiplies the prototype's voice
     * speed (`1f` normal, `0.82f` for bedtime). [onWord] gets the index of each word as it is spoken (indexes as in
     * [wordRanges]) and `-1` once when the line ends, however it ends, so a highlight can be cleared.
     * A new [say] stops the one before it.
     */
    suspend fun say(
        text: String,
        rate: Float = 1f,
        onWord: (index: Int) -> Unit = {},
    )

    /**
     * As [say], for the line of the story page [pageId], which a family recording may read instead (task 1978).
     */
    suspend fun sayPage(
        pageId: String,
        text: String,
        rate: Float = 1f,
        onWord: (index: Int) -> Unit = {},
    ) = say(text, rate, onWord)

    /** True while a recorded page plays: the story does not move on until it has ended. */
    val readingPage: Boolean get() = false

    /** Returns when no recorded page is playing. */
    suspend fun awaitPage() {}

    /**
     * Says word [wordIndex] of [text] (indexes as in [wordRanges]) on its own, as a tap on that word. The default has
     * the voice speak the word; an out-of-range index says nothing. A narrator with recordings may play the word's
     * part of the recording instead.
     */
    suspend fun sayWord(
        text: String,
        wordIndex: Int,
        rate: Float = 1f,
    ) {
        val word = wordsOf(text).getOrNull(wordIndex) ?: return
        say(word, rate)
    }

    /**
     * Tells the narrator which story is playing (`null` for none), so a recording of the same line that belongs to
     * that story can be chosen first (task 2235). The default ignores it.
     */
    fun startStory(storyId: String?) {}

    /** Cancels speech at once. A suspended [say] returns. */
    fun stop()
}

/** The platform voice: Android `TextToSpeech`, iOS `AVSpeechSynthesizer`. Falls back to the timer without a voice. */
expect fun platformNarrator(): Narrator
