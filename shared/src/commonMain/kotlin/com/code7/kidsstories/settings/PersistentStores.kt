package com.code7.kidsstories.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.code7.kidsstories.AppContainer
import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.StoryMode
import com.code7.kidsstories.home.DayClock
import com.code7.kidsstories.keepsakes.Keepsakes
import com.code7.kidsstories.keepsakes.keepsakesRootPath
import com.code7.kidsstories.keepsakes.platformAudioDevice
import com.code7.kidsstories.keepsakes.takeDirPath
import com.code7.kidsstories.narration.ClipNarrator
import com.code7.kidsstories.pack.DailySchedule
import com.code7.kidsstories.pack.FamilyImporter
import com.code7.kidsstories.pack.FamilyPackManager
import com.code7.kidsstories.pack.PackStore
import com.code7.kidsstories.pack.PackUpdater
import com.code7.kidsstories.pack.keepOutOfBackup
import com.code7.kidsstories.pack.onUnmeteredNetwork
import com.code7.kidsstories.pack.packsRootPath
import com.code7.kidsstories.pack.platformPackTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import okio.IOException
import okio.Path.Companion.toPath

/** Where the settings and progress file lives: the app's private files folder (Android) or Documents (iOS). */
internal expect fun settingsFilePath(): String

/** A preferences DataStore on [path]. A damaged file is replaced by an empty one rather than crashing the app. */
fun createPreferencesDataStore(
    path: String,
    scope: CoroutineScope,
): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = { path.toPath() },
    )

/**
 * The saved preferences. A file that cannot be read counts as empty (a damaged one is already replaced by the
 * corruption handler), so the app never crashes on its saved state (review of task 1340).
 */
internal suspend fun DataStore<Preferences>.readOrEmpty(): Preferences =
    data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }.first()

/**
 * Applies [change] and returns true. When the file cannot be written (a full disk) the change is only lost and false
 * is returned, so the end of a story or a settings change never crashes the app.
 */
internal suspend fun DataStore<Preferences>.editOrSkip(change: suspend (MutablePreferences) -> Unit): Boolean =
    try {
        edit(change)
        true
    } catch (ignored: IOException) {
        false
    }

/** The app's real container: settings and progress saved on the device. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun persistentContainer(): AppContainer {
    // One thread, so two quick changes are written in the order they were made.
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    val store = createPreferencesDataStore(settingsFilePath(), scope)
    val packs = PackStore(packsRootPath())
    // The family pack lives apart from the public downloads, so their update and "Remove downloaded stories" never
    // touch it (task 1974).
    val familyRoot = packsRootPath().toPath().parent!! / "family"
    val familyStore = PackStore(familyRoot.toString())
    keepOutOfBackup(familyRoot.toString())
    keepOutOfBackup(packsRootPath())
    val settings = AppSettings(store = store, scope = scope)
    // One schedule feeds the updater, the repository and Home (task 1959); it reads the repository's ids.
    lateinit var repository: ContentRepository
    val schedule =
        DailySchedule(
            storage = PersistentScheduleStorage(store),
            clock = DayClock.System,
            sequence = { repository.scheduleIds() },
            teasers = { repository.scheduleTeasers() },
            playable = { repository.schedulePlayable() },
        )
    repository = ContentRepository(packs = packs, schedule = schedule, family = familyStore)
    val family =
        FamilyPackManager(
            store = familyStore,
            importer =
                FamilyImporter(
                    familyStore,
                    reservedIds = { repository.reservedIds() },
                    loadKit = { repository.kit() },
                ),
            incoming = familyRoot / "incoming" / "pack.ghpack",
        )
    family.cleanIncoming()
    val updater =
        PackUpdater(
            store = packs,
            transport = platformPackTransport { settings.wifiOnly },
            bundledIds = { repository.bundledIds().toSet() },
            loadKit = { repository.kit() },
            schedule = schedule,
            enabled = {
                settings.awaitLoaded()
                settings.downloadsOn
            },
            networkAllowed = { !settings.wifiOnly || onUnmeteredNetwork() },
        )
    return AppContainer(
        repository = repository,
        packs = packs,
        packUpdater = updater,
        family = family,
        schedule = schedule,
        settings = settings,
        progress = PersistentProgressStore(store),
        narratorFactory = { clipNarrator(packs, familyStore, repository) },
        keepsakes =
            deviceKeepsakes(),
    )
}

/** The recorded-clip narrator over the downloaded stores; [ClipNarrator] asks the repository for a story's pace. */
private fun clipNarrator(
    packs: PackStore,
    family: PackStore,
    repository: ContentRepository,
) = ClipNarrator(
    packs = packs,
    family = family,
    isBedtime = { id -> runCatching { repository.story(id).mode == StoryMode.BEDTIME }.getOrNull() },
)

/** Two players: a tap on a friend's own sound must not cut off a recorded page. */
private fun deviceKeepsakes() =
    Keepsakes.at(keepsakesRootPath(), takeDirPath(), platformAudioDevice(), effects = platformAudioDevice())
