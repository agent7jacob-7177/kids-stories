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
    childName: String = ChildNameRules.FALLBACK,
    soundOn: Boolean = true,
    downloadsOn: Boolean = true,
    wifiOnly: Boolean = true,
    private val store: DataStore<Preferences>? = null,
    private val scope: CoroutineScope? = null,
    /** True when the first-run name screen is still to be shown. Only [load] decides this for a real install. */
    firstRun: Boolean = false,
) {
    private var first by mutableStateOf(firstRun)
    private var name by mutableStateOf(childName)
    private var sound by mutableStateOf(soundOn)
    private var downloads by mutableStateOf(downloadsOn)
    private var wifi by mutableStateOf(wifiOnly)
    private var lastWrite: Job? = null
    private val loaded = CompletableDeferred<Unit>()

    /**
     * True on a new install until the grown-up has typed a name or skipped (task 1984). It is false for an install
     * that already has a saved name or any other saved setting or progress, and always without a store.
     */
    val needsName: Boolean get() = first

    /** The first-run screen is done: save [typed] as the name, or "friend" when it is blank (the skip). */
    fun finishFirstRun(typed: String = "") {
        childName = typed
        first = false
        write { it[ASKED_KEY] = true }
    }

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
        // An install that kept anything of the child's or the grown-up's is not a new one, so it never sees the
        // first-run screen. The schedule keys do not count: a new install writes them before the screen is answered.
        val kept = saved.asMap().keys.any { it.name in KEPT_KEYS || it.name.startsWith(PATHS_PREFIX) }
        first = saved[ASKED_KEY] != true && !kept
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
        private const val PATHS_PREFIX = "paths_"
        private val KEPT_KEYS =
            setOf("child_name", "sound_on", "downloads_on", "wifi_only", "friends_met", "name_asked")
        private val ASKED_KEY = booleanPreferencesKey("name_asked")
        private val NAME_KEY = stringPreferencesKey("child_name")
        private val SOUND_KEY = booleanPreferencesKey("sound_on")
        private val DOWNLOADS_KEY = booleanPreferencesKey("downloads_on")
        private val WIFI_KEY = booleanPreferencesKey("wifi_only")
    }
}
