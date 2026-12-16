package com.code7.kidsstories.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.random.Random

/** A DataStore on a fresh temp file; [close] stops it and deletes the file, so the file can be opened again. */
internal class TempStore {
    private val file = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-test-${Random.nextLong().toULong()}.preferences_pb"
    val path: String = file.toString()
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun open(): DataStore<Preferences> = createPreferencesDataStore(path, scope)

    /**
     * Stops the current DataStore, as when the app closes, and waits until it has let go of the file. DataStore
     * refuses a second instance on a file another one still holds, so a plain cancel made the reopen race it.
     */
    suspend fun closeApp() {
        scope.coroutineContext.job.cancelAndJoin()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    fun scope(): CoroutineScope = scope

    suspend fun delete() {
        closeApp()
        scope.cancel()
        FileSystem.SYSTEM.delete(path.toPath())
    }
}
