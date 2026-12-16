package com.code7.kidsstories.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.code7.kidsstories.progress.ProgressStore
import kotlinx.coroutines.flow.first

/** Keeps what the child has found in the same DataStore file as the settings, so it survives a restart. */
class PersistentProgressStore(
    private val store: DataStore<Preferences>,
) : ProgressStore {
    private fun pathsKey(storyId: String) = stringSetPreferencesKey("paths_$storyId")

    override suspend fun pathsFound(storyId: String): Set<String> = store.data.first()[pathsKey(storyId)].orEmpty()

    override suspend fun addPathFound(
        storyId: String,
        path: String,
    ) {
        store.edit { it[pathsKey(storyId)] = it[pathsKey(storyId)].orEmpty() + path }
    }

    override suspend fun friendsMet(): Set<String> = store.data.first()[FRIENDS_KEY].orEmpty()

    override suspend fun addFriendsMet(ids: Collection<String>) {
        if (ids.isEmpty()) return
        store.edit { it[FRIENDS_KEY] = it[FRIENDS_KEY].orEmpty() + ids }
    }

    private companion object {
        val FRIENDS_KEY = stringSetPreferencesKey("friends_met")
    }
}
