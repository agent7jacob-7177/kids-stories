package com.code7.kidsstories.settings

import com.code7.kidsstories.narration.Narrator
import com.code7.kidsstories.pack.ScheduleState
import com.code7.kidsstories.sound.Sfx
import com.code7.kidsstories.sound.Sounds
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.random.Random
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
                assertEquals("friend", first.childName)
                first.childName = "  Mia-Rose "
                first.soundOn = false
                first.awaitSaved()
                temp.closeApp()

                val second = AppSettings(store = temp.open(), scope = temp.scope())
                assertEquals("friend", second.childName, "defaults until load")
                second.load()
                assertEquals("Mia-Rose", second.childName)
                assertFalse(second.soundOn)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun downloadSwitchesDefaultOnAndSurviveANewInstance() =
        runTest {
            val temp = TempStore()
            try {
                val first = AppSettings(store = temp.open(), scope = temp.scope())
                first.load()
                assertTrue(first.downloadsOn)
                assertTrue(first.wifiOnly)
                first.downloadsOn = false
                first.wifiOnly = false
                first.awaitSaved()
                temp.closeApp()

                val second = AppSettings(store = temp.open(), scope = temp.scope())
                second.load()
                assertFalse(second.downloadsOn)
                assertFalse(second.wifiOnly)
            } finally {
                temp.delete()
            }
        }

    /** The story check starts beside load(): it must wait for the saved "off" and never act on the default "on". */
    @Test
    fun theStoryCheckWaitsForTheSavedSwitch() =
        runTest {
            val temp = TempStore()
            try {
                val first = AppSettings(store = temp.open(), scope = temp.scope())
                first.load()
                first.downloadsOn = false
                first.awaitSaved()
                temp.closeApp()

                val second = AppSettings(store = temp.open(), scope = temp.scope())
                var seen: Boolean? = null
                val check =
                    launch {
                        second.awaitLoaded()
                        seen = second.downloadsOn
                    }
                testScheduler.runCurrent()
                assertEquals(null, seen, "nothing is decided before the settings are read")
                second.load()
                check.join()
                assertEquals(false, seen)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun quickEditsAreSavedInOrderAndAwaitSavedCoversThemAll() =
        runTest {
            // A name typed letter by letter, then the sound switch: every save must land, the last name last.
            // Repeated, because the saves run on Dispatchers.Default and a lost or reordered save is a race.
            repeat(QUICK_EDIT_ROUNDS) { round ->
                val temp = TempStore()
                try {
                    val first = AppSettings(store = temp.open(), scope = temp.scope())
                    first.load()
                    val typed = "Mia-Rose"
                    for (n in 1..typed.length) first.childName = typed.take(n)
                    first.soundOn = false
                    first.awaitSaved()
                    temp.closeApp()

                    val second = AppSettings(store = temp.open(), scope = temp.scope())
                    second.load()
                    assertEquals(typed, second.childName, "round $round")
                    assertFalse(second.soundOn, "round $round")
                } finally {
                    temp.delete()
                }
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
    fun aDamagedFileReadsAsEmptyAndIsReplaced() =
        runTest {
            val temp = TempStore()
            try {
                FileSystem.SYSTEM.write(temp.path.toPath()) { writeUtf8("this is not a preferences file") }
                val store = temp.open()
                val settings = AppSettings(store = store, scope = temp.scope())
                settings.load()
                assertEquals("friend", settings.childName)
                val progress = PersistentProgressStore(store)
                assertEquals(emptySet(), progress.pathsFound("bo"))
                progress.addPathFound("bo", "a")
                temp.closeApp()
                assertEquals(setOf("a"), PersistentProgressStore(temp.open()).pathsFound("bo"))
            } finally {
                temp.delete()
            }
        }

    @Test
    fun aFileThatCannotBeWrittenNeverThrows() =
        runTest {
            // The file's folder is a plain file, so every write fails, as on a full disk.
            val blocker = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-test-blocker-${Random.nextLong().toULong()}"
            FileSystem.SYSTEM.write(blocker) { writeUtf8("x") }
            val failures = mutableListOf<Throwable>()
            val scope =
                CoroutineScope(
                    SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> failures += e },
                )
            try {
                val store = createPreferencesDataStore((blocker / "sub" / "x.preferences_pb").toString(), scope)
                val progress = PersistentProgressStore(store)
                progress.addPathFound("bo", "a")
                progress.addFriendsMet(listOf("bo"))
                assertEquals(emptySet(), progress.pathsFound("bo"))
                assertEquals(emptySet(), progress.friendsMet())
                val settings = AppSettings(store = store, scope = scope)
                settings.load()
                settings.childName = "Zoe"
                settings.soundOn = false
                settings.awaitSaved()
                assertEquals("Zoe", settings.childName, "kept for this session")
                assertEquals(emptyList(), failures)
            } finally {
                scope.cancel()
                FileSystem.SYSTEM.delete(blocker)
            }
        }

    // ---- First run (task 1984) ----

    @Test
    fun aNewInstallAsksOnceAndKeepsTheAnswer() =
        runTest {
            val temp = TempStore()
            try {
                val first = AppSettings(store = temp.open(), scope = temp.scope())
                first.load()
                assertTrue(first.needsName)
                assertEquals("friend", first.childName)
                first.finishFirstRun("  Zoe ")
                assertFalse(first.needsName)
                first.awaitSaved()
                temp.closeApp()

                val second = AppSettings(store = temp.open(), scope = temp.scope())
                second.load()
                assertFalse(second.needsName)
                assertEquals("Zoe", second.childName)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun skippingMeansFriendAndIsNotAskedAgain() =
        runTest {
            val temp = TempStore()
            try {
                val first = AppSettings(store = temp.open(), scope = temp.scope())
                first.load()
                first.finishFirstRun("")
                first.awaitSaved()
                temp.closeApp()
                val second = AppSettings(store = temp.open(), scope = temp.scope())
                second.load()
                assertFalse(second.needsName)
                assertEquals("friend", second.childName)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun anExistingInstallNeverSeesTheScreenAndKeepsItsName() =
        runTest {
            // What older builds left behind: a saved name, or only progress, or only a changed switch.
            val cases: List<suspend (AppSettings, PersistentProgressStore) -> Unit> =
                listOf(
                    { s, _ -> s.childName = "Mia" },
                    { _, p -> p.addPathFound("bo", "00") },
                    { _, p -> p.addFriendsMet(listOf("bo")) },
                    { s, _ -> s.soundOn = false },
                    { s, _ -> s.downloadsOn = false },
                )
            for ((i, change) in cases.withIndex()) {
                val temp = TempStore()
                try {
                    val store = temp.open()
                    val old = AppSettings(store = store, scope = temp.scope())
                    change(old, PersistentProgressStore(store))
                    old.awaitSaved()
                    temp.closeApp()
                    val now = AppSettings(store = temp.open(), scope = temp.scope())
                    now.load()
                    assertFalse(now.needsName, "case $i")
                } finally {
                    temp.delete()
                }
            }
            val temp = TempStore()
            try {
                val old = AppSettings(store = temp.open(), scope = temp.scope())
                old.childName = "Mia"
                old.awaitSaved()
                temp.closeApp()
                val now = AppSettings(store = temp.open(), scope = temp.scope())
                now.load()
                assertEquals("Mia", now.childName)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun theScheduleKeysAloneDoNotMakeAnInstallExisting() =
        runTest {
            // A new install writes the schedule before the grown-up has answered; it must still ask.
            val temp = TempStore()
            try {
                PersistentScheduleStorage(temp.open()).save(ScheduleState(1, 20_000L, 0))
                temp.closeApp()
                val settings = AppSettings(store = temp.open(), scope = temp.scope())
                settings.load()
                assertTrue(settings.needsName)
            } finally {
                temp.delete()
            }
        }

    @Test
    fun withoutAStoreThereIsNoFirstRunScreen() {
        assertFalse(AppSettings().needsName)
        assertEquals("friend", AppSettings().childName)
    }

    @Test
    fun aClearedNameMeansFriend() {
        val settings = AppSettings()
        settings.childName = "Mia"
        settings.childName = ""
        assertEquals("friend", settings.childName)
    }

    @Test
    fun nameRules() {
        assertEquals("Zoe", cleanChildName("Zoe"))
        assertEquals("friend", cleanChildName("  "))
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

    private companion object {
        const val QUICK_EDIT_ROUNDS = 100
    }
}
