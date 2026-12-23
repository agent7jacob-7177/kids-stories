package com.code7.kidsstories.settings

import com.code7.kidsstories.pack.PackResult
import com.code7.kidsstories.pack.PackStore
import com.code7.kidsstories.pack.PackUpdater
import com.code7.kidsstories.pack.SkipReason

/** What the grown-up's settings screen can ask of the story downloads (task 1961). A fake in tests. */
interface StoryDownloads {
    /** Bytes the downloaded stories use on the device (bundled stories are not counted). */
    suspend fun usedBytes(): Long

    /** "Check now": looks for new stories at once and says what happened. */
    suspend fun checkNow(): CheckOutcome

    /** Deletes the downloaded stories only. False when it could not be done. */
    suspend fun removeDownloaded(): Boolean
}

enum class CheckOutcome { NEW_STORIES, UP_TO_DATE, OFF, WAITING_FOR_WIFI, BUSY, FAILED }

/** The real thing: [store] and [updater] of the app. */
class PackDownloads(
    private val store: PackStore,
    private val updater: PackUpdater,
) : StoryDownloads {
    override suspend fun usedBytes(): Long = store.usedBytes()

    override suspend fun checkNow(): CheckOutcome =
        when (val r = updater.checkNow()) {
            is PackResult.Updated -> {
                if (r.installedIds.isEmpty()) CheckOutcome.UP_TO_DATE else CheckOutcome.NEW_STORIES
            }

            is PackResult.NotModified -> {
                CheckOutcome.UP_TO_DATE
            }

            is PackResult.Failed -> {
                CheckOutcome.FAILED
            }

            is PackResult.Skipped -> {
                when (r.reason) {
                    SkipReason.DISABLED -> CheckOutcome.OFF
                    SkipReason.NEEDS_WIFI -> CheckOutcome.WAITING_FOR_WIFI
                    SkipReason.RUNNING -> CheckOutcome.BUSY
                    else -> CheckOutcome.UP_TO_DATE
                }
            }
        }

    override suspend fun removeDownloaded(): Boolean = updater.removeDownloaded()
}

/** "12.3 MB", "850 KB" or "0 KB": decimal units, one decimal above a megabyte. */
fun formatBytes(bytes: Long): String {
    val tenths = bytes * TENTH / MB
    return when {
        bytes >= MB -> "${tenths / TENTH}.${tenths % TENTH} MB"
        bytes > 0 -> "${maxOf(1L, bytes / KB)} KB"
        else -> "0 KB"
    }
}

private const val KB = 1_000L
private const val MB = 1_000_000L
private const val TENTH = 10L
