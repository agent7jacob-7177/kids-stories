package com.code7.kidsstories.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.code7.kidsstories.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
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

/** The app's real container: settings and progress saved on the device. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun persistentContainer(): AppContainer {
    // One thread, so two quick changes are written in the order they were made.
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    val store = createPreferencesDataStore(settingsFilePath(), scope)
    return AppContainer(settings = AppSettings(store = store, scope = scope), progress = PersistentProgressStore(store))
}
