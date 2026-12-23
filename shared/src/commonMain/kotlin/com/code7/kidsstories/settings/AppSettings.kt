package com.code7.kidsstories.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The limits on the child's name. */
object ChildNameRules {
    /** A name holds at most this many characters. */
    const val MAX_LENGTH = 20

    /** What the story says when the grown-up leaves the name empty (the engine uses the same word for a blank). */
    const val FALLBACK = "friend"
}

private fun Char.allowedInName() = isLetter() || this == ' ' || this == '-' || this == '\'' || this == '’'

/** What the text field may show while typing: only allowed characters, at most [ChildNameRules.MAX_LENGTH] of them. */
fun typedChildName(raw: String): String = raw.filter { it.allowedInName() }.take(ChildNameRules.MAX_LENGTH)

/** The name that is saved: allowed characters only, trimmed, at most 20 of them, or "friend" when empty. */
fun cleanChildName(raw: String): String =
    raw
        .filter { it.allowedInName() }
        .trim()
        .take(ChildNameRules.MAX_LENGTH)
        .trimEnd()
        .ifEmpty { ChildNameRules.FALLBACK }

/**
 * What the grown-up can change: the child's name, whether sound is on, and whether stories are downloaded (and
 * only on Wi-Fi).
 *
 * `childName` and `soundOn` are Compose state, so screens recompose when they change. With a [store] every change is
 * also written to DataStore on [scope] (in order, so the last write wins); call [load] once before the first screen
 * to read what was saved. Without a store (tests, previews) it only lives in memory.
 */
class AppSettings(
    childName: String = DEFAULT_CHILD_NAME,
    soundOn: Boolean = true,
    downloadsOn: Boolean = true,
    wifiOnly: Boolean = true,
    private val store: DataStore<Preferences>? = null,
    private val scope: CoroutineScope? = null,
) {
    private var name by mutableStateOf(childName)
    private var sound by mutableStateOf(soundOn)
    private var downloads by mutableStateOf(downloadsOn)
    private var wifi by mutableStateOf(wifiOnly)
    private var lastWrite: Job? = null
    private val loaded = CompletableDeferred<Unit>()

    /** The saved name, already cleaned (see [cleanChildName]). */
    var childName: String
        get() = name
        set(value) {
            val clean = cleanChildName(value)
            name = clean
            write { it[NAME_KEY] = clean }
        }

    var soundOn: Boolean
        get() = sound
        set(value) {
            sound = value
            write { it[SOUND_KEY] = value }
        }

    /** Whether the app may fetch new stories (task 1961). On by default; off means no network use at all. */
    var downloadsOn: Boolean
        get() = downloads
        set(value) {
            downloads = value
            write { it[DOWNLOADS_KEY] = value }
        }

    /** Fetch stories only on Wi-Fi or another unmetered connection. On by default. */
    var wifiOnly: Boolean
        get() = wifi
        set(value) {
            wifi = value
            write { it[WIFI_KEY] = value }
        }

    /** Reads the saved values. Call it once before showing anything that reads the settings. */
    suspend fun load() {
        val saved =
            store?.readOrEmpty() ?: run {
                loaded.complete(Unit)
                return
            }
        saved[NAME_KEY]?.let { name = cleanChildName(it) }
        saved[SOUND_KEY]?.let { sound = it }
        saved[DOWNLOADS_KEY]?.let { downloads = it }
        saved[WIFI_KEY]?.let { wifi = it }
        loaded.complete(Unit)
    }

    /**
     * Suspends until [load] has read the saved values. The story check starts with the app, beside [load]; without
     * this wait it would see the default "downloads on" and go online although a grown-up switched downloads off.
     */
    suspend fun awaitLoaded() = loaded.await()

    /** Suspends until every change made so far is on disk. */
    suspend fun awaitSaved() {
        lastWrite?.join()
    }

    private fun write(change: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        val target = store ?: return
        // Each save waits for the one before it: saves launched on a multi-threaded scope can otherwise reach
        // DataStore out of order (a name typed letter by letter could end on an older prefix), and awaitSaved(),
        // which joins the last save only, could return while an earlier one is still pending.
        val previous = lastWrite
        lastWrite =
            scope?.launch {
                previous?.join()
                target.editOrSkip(change)
            }
    }

    companion object {
        const val DEFAULT_CHILD_NAME = "Aditi"
        private val NAME_KEY = stringPreferencesKey("child_name")
        private val SOUND_KEY = booleanPreferencesKey("sound_on")
        private val DOWNLOADS_KEY = booleanPreferencesKey("downloads_on")
        private val WIFI_KEY = booleanPreferencesKey("wifi_only")
    }
}
