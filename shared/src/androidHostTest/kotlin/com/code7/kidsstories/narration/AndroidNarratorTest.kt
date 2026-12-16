package com.code7.kidsstories.narration

import android.speech.tts.TextToSpeech
import androidx.test.core.app.ApplicationProvider
import com.code7.kidsstories.PlatformTestBase
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidNarratorTest : PlatformTestBase() {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun failedEngineInitFallsBackToTheTimer() {
        val factory =
            TtsFactory { _, onInit ->
                onInit(TextToSpeech.ERROR)
                null
            }
        val seen = mutableListOf<Int>()
        runBlocking { AndroidNarrator(context, factory).say("one two", onWord = { seen += it }) }
        assertEquals(listOf(0, 1, -1), seen)
    }

    @Test
    fun noContextFallsBackToTheTimer() {
        val seen = mutableListOf<Int>()
        runBlocking { AndroidNarrator(null).say("one", onWord = { seen += it }) }
        assertEquals(listOf(0, -1), seen)
    }

    @Test
    fun aFactoryThatThrowsFallsBackToTheTimer() {
        val factory = TtsFactory { _, _ -> throw IllegalStateException("no engine") }
        val seen = mutableListOf<Int>()
        runBlocking { AndroidNarrator(context, factory).say("one", onWord = { seen += it }) }
        assertEquals(listOf(0, -1), seen)
    }

    @Test
    fun theVoiceIsAtPrototypeSpeed() {
        assertEquals(0.9f, AndroidVoice.ANDROID_BASE_RATE)
        assertEquals(1.1f, AndroidVoice.ANDROID_PITCH)
    }
}
