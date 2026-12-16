package com.code7.kidsstories.settings

import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsPersistenceTest {
    @Test
    fun settingsSurviveANewInstance() =
        runTest {
            val temp = TempStore()
            try {
                val first = AppSettings(store = temp.open(), scope = temp.scope())
                first.load()
                assertEquals("Aditi", first.childName)
                first.childName = "  Mia-Rose "
                first.soundOn = false
                first.awaitSaved()
                temp.closeApp()

                val second = AppSettings(store = temp.open(), scope = temp.scope())
                assertEquals("Aditi", second.childName, "defaults until load")
                second.load()
                assertEquals("Mia-Rose", second.childName)
                assertFalse(second.soundOn)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun progressSurvivesANewInstance() =
        runTest {
            val temp = TempStore()
            try {
                val first = PersistentProgressStore(temp.open())
                first.addPathFound("bo", "a")
                first.addPathFound("bo", "b")
                first.addPathFound("pip", "x")
                first.addFriendsMet(listOf("bo", "pip"))
                first.addFriendsMet(listOf("pip", "mo"))
                first.addFriendsMet(emptyList())
                temp.closeApp()

                val second = PersistentProgressStore(temp.open())
                assertEquals(setOf("a", "b"), second.pathsFound("bo"))
                assertEquals(setOf("x"), second.pathsFound("pip"))
                assertEquals(emptySet(), second.pathsFound("other"))
                assertEquals(setOf("bo", "pip", "mo"), second.friendsMet())
            } finally {
                temp.delete()
            }
        }

    @Test
    fun settingsAndProgressShareOneFile() =
        runTest {
            val temp = TempStore()
            try {
                val store = temp.open()
                val settings = AppSettings(store = store, scope = temp.scope())
                val progress = PersistentProgressStore(store)
                settings.childName = "Zoe"
                progress.addPathFound("bo", "a")
                settings.awaitSaved()
                assertEquals("Zoe", AppSettings(store = store).also { it.load() }.childName)
                assertEquals(setOf("a"), progress.pathsFound("bo"))
            } finally {
                temp.delete()
            }
        }

    @Test
    fun nameRules() {
        assertEquals("Aditi", cleanChildName("Aditi"))
        assertEquals("Mary Ann", cleanChildName("  Mary Ann  "))
        assertEquals("Jean-Luc O'Neil", cleanChildName("Jean-Luc O'Neil"))
        assertEquals("Zoe", cleanChildName("Z0o!<>e"))
        assertEquals("Ana", cleanChildName("A1n2a3"))
        assertEquals("Åsa Zoë", cleanChildName("Åsa Zoë"))
        assertEquals(ChildNameRules.FALLBACK, cleanChildName(""))
        assertEquals(ChildNameRules.FALLBACK, cleanChildName("   "))
        assertEquals(ChildNameRules.FALLBACK, cleanChildName("123!?"))
        assertEquals(20, cleanChildName("a".repeat(50)).length)
        // No trailing space after cutting at 20.
        assertEquals("a".repeat(19), cleanChildName("a".repeat(19) + " bbb"))
        // While typing, a trailing space stays but the length is still capped.
        assertEquals("Mary ", typedChildName("Mary "))
        assertEquals(20, typedChildName("b".repeat(30)).length)
    }

    @Test
    fun theSettingStoresTheCleanedName() {
        val settings = AppSettings()
        settings.childName = "  Ben  "
        assertEquals("Ben", settings.childName)
        settings.childName = ""
        assertEquals("friend", settings.childName)
    }

    private class CountingSounds : Sounds {
        val played = mutableListOf<Sfx>()

        override fun play(sfx: Sfx) {
            played += sfx
        }
    }

    @Test
    fun soundOffWrapperPlaysNothingAndSwitchesBackAtOnce() {
        val settings = AppSettings(soundOn = false)
        val inner = CountingSounds()
        val sounds = SettingsSounds(settings, lazy { inner })
        sounds.play(Sfx.POP)
        assertTrue(inner.played.isEmpty())
        settings.soundOn = true
        sounds.play(Sfx.YAY)
        assertEquals(listOf(Sfx.YAY), inner.played)
    }

    @Test
    fun soundOffNeverMakesThePlatformPlayer() {
        var made = false
        val sounds =
            SettingsSounds(
                AppSettings(soundOn = false),
                lazy {
                    made = true
                    CountingSounds()
                },
            )
        sounds.play(Sfx.POP)
        assertFalse(made)
    }

    private class SpokenNarrator : Narrator {
        var said = 0

        override suspend fun say(
            text: String,
            rate: Float,
            onWord: (index: Int) -> Unit,
        ) {
            said++
        }

        override fun stop() = Unit
    }

    @Test
    fun soundOffNarratorIsSilentButHighlightsWords() =
        runTest {
            val settings = AppSettings(soundOn = false)
            val voice = SpokenNarrator()
            val narrator = SettingsNarrator(settings, lazy { voice })
            val words = mutableListOf<Int>()
            narrator.say("one two three") { words += it }
            assertEquals(0, voice.said)
            assertEquals(listOf(0, 1, 2, -1), words)

            settings.soundOn = true
            narrator.say("one two three")
            assertEquals(1, voice.said)
        }
}
