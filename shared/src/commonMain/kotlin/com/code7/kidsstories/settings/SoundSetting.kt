package com.code7.kidsstories.settings

import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.narration.TimerNarrator
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds

/** Plays effects only while [AppSettings.soundOn] is true, checked on every play. [inner] is made on first use. */
class SettingsSounds(
    private val settings: AppSettings,
    private val inner: Lazy<Sounds>,
) : Sounds {
    override fun play(sfx: Sfx) {
        if (settings.soundOn) inner.value.play(sfx)
    }
}

/**
 * Speaks with [voice] while sound is on and falls back to the silent [TimerNarrator] (the word highlight still moves
 * at reading pace) while it is off. Checked on every `say`, so switching back on works at once. [voice] is made on
 * first use, so a silent app never needs the platform voice.
 */
class SettingsNarrator(
    private val settings: AppSettings,
    private val voice: Lazy<Narrator>,
    private val silent: Narrator = TimerNarrator(),
) : Narrator {
    private var storyId: String? = null

    override fun startStory(storyId: String?) {
        this.storyId = storyId
    }

    override suspend fun say(
        text: String,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        if (settings.soundOn) {
            silent.stop()
            voice.value.startStory(storyId)
            voice.value.say(text, rate, onWord)
        } else {
            if (voice.isInitialized()) voice.value.stop()
            silent.say(text, rate, onWord)
        }
    }

    override suspend fun sayWord(
        text: String,
        wordIndex: Int,
        rate: Float,
    ) {
        if (settings.soundOn) {
            silent.stop()
            voice.value.startStory(storyId)
            voice.value.sayWord(text, wordIndex, rate)
        } else {
            super.sayWord(text, wordIndex, rate)
        }
    }

    override fun stop() {
        silent.stop()
        if (voice.isInitialized()) voice.value.stop()
    }
}
