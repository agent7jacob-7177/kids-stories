package com.code7.kidsstories.settings

import com.code7.kidsstories.pack.FamilyImportResult
import kotlinx.coroutines.flow.StateFlow

/** The installed family pack as the settings screen shows it (`docs/PACK_FORMAT.md` section 12). */
data class FamilyPackInfo(
    val name: String,
    val stories: Int,
    val bytes: Long,
)

/** What the grown-up's settings can ask of the family pack (task 1974). A fake in tests; null when there is none. */
interface FamilyPacks {
    /** Goes up when the family pack changes, so the shelf reloads. */
    val revision: StateFlow<Int>

    /** Where a picked file is copied to before it is checked. */
    val incomingPath: String

    /** The installed family pack, or null. */
    suspend fun info(): FamilyPackInfo?

    /** A picked or opened file waiting for the grown-up's yes (nothing is imported before). */
    val pending: StateFlow<String?>

    /** Checks and installs the file at [path] in one step, or changes nothing. The file is deleted afterwards. */
    suspend fun importFile(path: String): FamilyImportResult

    /** Remembers an opened file; it stays unused until a grown-up adds it in settings. */
    fun offer(path: String)

    /** Drops the waiting file ("Not now"). */
    fun discardPending()

    /** Removes the family pack only. False when it could not be done. */
    suspend fun remove(): Boolean
}
