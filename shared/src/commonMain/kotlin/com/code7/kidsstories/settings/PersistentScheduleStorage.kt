package com.code7.kidsstories.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.code7.kidsstories.pack.ScheduleState
import com.code7.kidsstories.pack.ScheduleStorage

/**
 * The schedule state in the same DataStore file as the settings and progress. A file with none of these keys (an
 * upgrade from Build 3) reads as a first run; the played stories are in the progress keys and are not touched.
 */
class PersistentScheduleStorage(
    private val store: DataStore<Preferences>,
) : ScheduleStorage {
    override suspend fun load(): ScheduleState {
        val prefs = store.readOrEmpty()
        return ScheduleState(
            unlocked = prefs[UNLOCKED] ?: 0,
            lastDay = prefs[LAST_DAY],
            replay = prefs[REPLAY] ?: 0,
        )
    }

    override suspend fun save(state: ScheduleState) {
        store.editOrSkip {
            it[UNLOCKED] = state.unlocked
            it[REPLAY] = state.replay
            val day = state.lastDay
            if (day == null) it.remove(LAST_DAY) else it[LAST_DAY] = day
        }
    }

    private companion object {
        val UNLOCKED = intPreferencesKey("schedule_unlocked")
        val LAST_DAY = longPreferencesKey("schedule_last_day")
        val REPLAY = intPreferencesKey("schedule_replay")
    }
}
