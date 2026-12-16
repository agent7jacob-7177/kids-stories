package com.code7.kidsstories.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What the grown-up can change: the child's name and whether sound is on.
 *
 * This is a plain in-memory holder (task 1337). Task 1340 replaces it with a DataStore-backed one that keeps the same
 * two properties, so screens read `settings.childName` and `settings.soundOn` and need no change.
 */
class AppSettings(
    childName: String = DEFAULT_CHILD_NAME,
    soundOn: Boolean = true,
) {
    var childName by mutableStateOf(childName)
    var soundOn by mutableStateOf(soundOn)

    companion object {
        const val DEFAULT_CHILD_NAME = "Aditi"
    }
}
