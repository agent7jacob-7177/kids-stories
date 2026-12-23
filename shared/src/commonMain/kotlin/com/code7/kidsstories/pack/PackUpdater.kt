@file:Suppress(
    "ReturnCount",
    "MagicNumber",
    "TooManyFunctions",
    "ThrowsCount",
    "CyclomaticComplexMethod",
    "LoopWithTooManyJumpStatements",
    "NestedBlockDepth",
    "ComplexCondition",
    "SwallowedException",
)

package com.code7.kidsstories.pack

import com.code7.kidsstories.content.ContentRepository
import com.code7.kidsstories.content.Kit
import com.code7.kidsstories.platform.appVersionName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.IOException
import kotlin.time.Clock

/** How many stories the schedule has unlocked; `DailySchedule` (task 1959) supplies the real count. */
fun interface PackSchedule {
    suspend fun unlocked(): Int

    companion object {
        /** For tests with no schedule: only the first position is unlocked. */
        val Interim = PackSchedule { 1 }
    }
}

/** Why a check did not run. */
enum class SkipReason { DISABLED, NEEDS_WIFI, NOT_DUE, RUNNING, UNKNOWN_FORMAT, NEEDS_NEWER_APP, OLDER_PACK }

/** The answer of one check (the WOTW pattern: a result, not an exception). */
sealed interface PackResult {
    /** New or changed stories were installed ([installedIds]) and/or the index was applied. */
    data class Updated(
        val installedIds: List<String>,
        val packVersion: Int,
        val storageCapReached: Boolean = false,
    ) : PackResult

    /** The server says nothing changed, and every story that is due is already on the device. */
    data class NotModified(
        val storageCapReached: Boolean = false,
    ) : PackResult

    data class Skipped(
        val reason: SkipReason,
    ) : PackResult

    /** Nothing changed on the device. [reason] has no private data and is for logs and the settings screen. */
    data class Failed(
        val reason: String,
    ) : PackResult
}

/** Reads the app's version (the first release is 1.0.0). */
object PackApp {
    /** The app version the pack's `min_app_version` is compared with: the real one, from the platform. */
    val VERSION: String get() = appVersionName()
}

/**
 * The pack download of `docs/PACK_FORMAT.md`. [checkIfDue] is what the app calls at start and on resume; the settings
 * screen (task 1961) calls [checkNow]. [enabled] is the settings switch: off means no request at all.
 * [bundledIds] are the stories inside the app and [loadKit] the bundled kit, for the checks of section 6.4.
 */
@Suppress("LongParameterList")
class PackUpdater(
    private val store: PackStore,
    transport: PackTransport,
    private val bundledIds: suspend () -> Set<String>,
    private val loadKit: suspend () -> Kit,
    private val schedule: PackSchedule = PackSchedule.Interim,
    private val enabled: suspend () -> Boolean = { true },
    /** False when the grown-up asked for Wi-Fi only and the device is not on one: the check waits, no request. */
    private val networkAllowed: suspend () -> Boolean = { true },
    private val base: PackBase = PackBase(),
    private val appVersion: String = PackApp.VERSION,
    private val storageCapBytes: Long = PackLimits.INSTALLED_CAP_BYTES,
    private val nowMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val fetcher = PackFetcher(transport, base, store.fs)
    private val lock = Mutex()

    /** Starts [checkIfDue] in the background and returns at once; a second call while one runs does nothing. */
    fun launchCheck(): Job = scope.launch { checkIfDue() }

    /** The check of section 4: at most once in 24 hours, a failed one again after an hour. */
    suspend fun checkIfDue(): PackResult = run(force = false)

    /** "Check now" from settings: skips the waiting, not the on/off switch. */
    suspend fun checkNow(): PackResult = run(force = true)

    /**
     * "Remove downloaded stories" from settings: waits for a running check, then [PackStore.removeAllDownloaded].
     * Returns false when the device could not be updated (nothing is half removed from the shelf's point of view).
     */
    suspend fun removeDownloaded(): Boolean =
        lock.withLock {
            try {
                store.removeAllDownloaded(nowMs())
                true
            } catch (e: IOException) {
                false
            }
        }

    private suspend fun run(force: Boolean): PackResult {
        if (!enabled()) return PackResult.Skipped(SkipReason.DISABLED)
        if (!networkAllowed()) return PackResult.Skipped(SkipReason.NEEDS_WIFI)
        if (!lock.tryLock()) return PackResult.Skipped(SkipReason.RUNNING)
        try {
            val now = nowMs()
            val meta = store.meta()
            if (!force && !isDue(meta, now)) return PackResult.Skipped(SkipReason.NOT_DUE)
            store.saveMeta(meta.copy(lastAttemptMs = now))
            return try {
                check(now, meta)
            } catch (e: CancellationException) {
                throw e
            } catch (e: PackNetworkException) {
                PackResult.Failed("network: ${e.message}")
            } catch (e: PackDataException) {
                PackResult.Failed("data: ${e.message}")
            } catch (e: IOException) {
                PackResult.Failed("disk: ${e.message}")
            } finally {
                store.cleanTmp()
            }
        } finally {
            lock.unlock()
        }
    }

    /** Section 4: a clock that moved backwards makes the check run again instead of waiting. */
    private fun isDue(
        meta: PackMeta,
        now: Long,
    ): Boolean {
        val last = meta.lastCheckMs
        val attempt = meta.lastAttemptMs
        val checkOld = last == null || now < last || now - last >= PackLimits.CHECK_INTERVAL_MS
        val retryOk = attempt == null || now < attempt || now - attempt >= PackLimits.RETRY_INTERVAL_MS
        return checkOld && retryOk
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private suspend fun check(
        now: Long,
        meta: PackMeta,
    ): PackResult {
        store.cleanTmp()
        val applied = store.appliedIndex()
        val body = fetcher.index(if (applied != null) meta.etag else null)
        val bundled = bundledIds()
        val index: PackIndex
        val fresh: Boolean
        var indexBytes: ByteArray? = null
        if (body.bytes == null) {
            index = applied ?: throw PackDataException("304 without an applied index")
            fresh = false
        } else {
            index = parseIndex(body.bytes) ?: throw PackDataException("index does not parse")
            indexBytes = body.bytes
            fresh = true
            val counted = PackMeta(lastCheckMs = now, lastAttemptMs = now, etag = meta.etag)
            if (index.format != INDEX_FORMAT || !appMeets(appVersion, index.minAppVersion) ||
                index.packVersion < (applied?.packVersion ?: 0)
            ) {
                store.saveMeta(counted) // a 200 counts as the day's check even when this app cannot use the index
            }
            when {
                index.format != INDEX_FORMAT -> return PackResult.Skipped(SkipReason.UNKNOWN_FORMAT)
                !appMeets(appVersion, index.minAppVersion) -> return PackResult.Skipped(SkipReason.NEEDS_NEWER_APP)
                index.packVersion < (applied?.packVersion ?: 0) -> return PackResult.Skipped(SkipReason.OLDER_PACK)
            }
            indexProblem(index, bundled)?.let { throw PackDataException("index: $it") }
        }

        val unlocked = schedule.unlocked().coerceIn(0, index.stories.size)
        val capReached = store.usedBytes() >= storageCapBytes
        val kit = loadKit()
        var state = store.installed()
        val installedNow = ArrayList<String>()
        var todayFailed: String? = null
        var pending = 0
        for ((position, entry) in index.stories.withIndex()) {
            if (position >= unlocked + PackLimits.LOOK_AHEAD) break
            val today = position < unlocked
            val wanted =
                !entry.bundled && !entry.withdrawn && entry.story != null &&
                    entry.minAppVersion.let { it == null || appMeets(appVersion, it) }
            val have = state.find(entry.id)
            val same = have != null && have.handles(entry.story?.sha256, entry.narration?.sha256)
            if (!wanted || same || (!today && capReached)) continue
            if (pending >= PackLimits.MAX_PER_CHECK) break
            pending++
            val outcome =
                try {
                    installOne(entry, kit, state)
                } catch (e: PackNetworkException) {
                    // Only a story due today may hold the index back (section 6.1 step 5).
                    if (today) throw e else break
                } catch (e: IOException) {
                    if (today) throw e else break
                }
            when (outcome) {
                is Outcome.Installed -> {
                    state = outcome.state
                    installedNow += entry.id
                }

                is Outcome.Skipped -> {
                    state = outcome.state
                }

                is Outcome.Failed -> {
                    if (today && todayFailed == null) todayFailed = "${entry.id}: ${outcome.reason}"
                }
            }
        }
        if (todayFailed != null) return PackResult.Failed("today's story not installed: $todayFailed")

        // Step 5: the index is applied last, and only when everything due today is handled.
        if (fresh) {
            store.saveIndex(indexBytes!!, index)
            state = finishIndex(index, state)
        }
        store.saveMeta(PackMeta(lastCheckMs = now, lastAttemptMs = now, etag = if (fresh) body.etag else meta.etag))
        return if (fresh || installedNow.isNotEmpty()) {
            PackResult.Updated(installedNow, index.packVersion, capReached)
        } else {
            PackResult.NotModified(capReached)
        }
    }

    private fun parseIndex(bytes: ByteArray): PackIndex? =
        try {
            PackJson.decodeFromString(PackIndex.serializer(), bytes.decodeToString())
        } catch (ignored: kotlinx.serialization.SerializationException) {
            null
        } catch (ignored: IllegalArgumentException) {
            null
        }

    /** Records the applied pack version and deletes the local copy of every withdrawn story. */
    private fun finishIndex(
        index: PackIndex,
        state: InstalledState,
    ): InstalledState {
        val withdrawn =
            index.stories
                .filter { it.withdrawn }
                .map { it.id }
                .toSet()
        val next = state.copy(packVersion = index.packVersion, stories = state.stories.filter { it.id !in withdrawn })
        store.saveInstalled(next)
        state.stories.filter { it.id in withdrawn }.forEach { store.deleteDir(it.dir) }
        return next
    }

    private sealed interface Outcome {
        data class Installed(
            val state: InstalledState,
        ) : Outcome

        /** The story failed the device checks (6.4): not retried until its sha changes. */
        data class Skipped(
            val state: InstalledState,
        ) : Outcome

        data class Failed(
            val reason: String,
        ) : Outcome
    }

    /**
     * Stages one story in `tmp/<id>/`, verifies every file, then moves the folder into place and rewrites
     * `installed.json`. Network and disk trouble end the whole check (thrown); a bad file only fails this story.
     */
    @Suppress("ReturnCount", "LongMethod")
    private suspend fun installOne(
        entry: PackStoryEntry,
        kit: Kit,
        state: InstalledState,
    ): Outcome {
        val storyRef = entry.story!!
        val fs = store.fs
        val stage = store.tmp / entry.id
        try {
            fs.deleteRecursively(stage)
            fs.createDirectories(stage)
            fetcher.download(storyRef.path, storyRef.bytes, storyRef.sha256, stage / "story.json")
            val problem = storyProblem(fs.read(stage / "story.json") { readUtf8() }, entry.id, kit)
            if (problem != null) return skip(entry, state, "story: $problem")
            var total = storyRef.bytes
            entry.narration?.let { ref ->
                fetcher.download(ref.path, ref.bytes, ref.sha256, stage / "narration.json")
                total += ref.bytes
                val narration =
                    PackJson.decodeFromString(
                        PackNarration.serializer(),
                        fs.read(stage / "narration.json") { readUtf8() },
                    )
                narrationProblem(narration, entry.id)?.let { return skip(entry, state, "narration: $it") }
                val clips = narration.clips.values.distinctBy { it.file }
                total += clips.sumOf { it.bytes }
                if (total > PackLimits.STORY_TOTAL_BYTES) return skip(entry, state, "story files too big")
                for (clip in clips) {
                    fetcher.download("voice/${entry.id}/${clip.file}", clip.bytes, clip.sha256, stage / clip.file)
                }
            }
            val dir = store.dirName(entry.id, storyRef.sha256, entry.narration?.sha256)
            store.deleteDir(dir)
            fs.createDirectories(store.storyDir(dir).parent!!)
            fs.atomicMove(stage, store.storyDir(dir))
            val old = state.find(entry.id)
            val next =
                state.copy(
                    stories =
                        state.stories.filter { it.id != entry.id } +
                            InstalledStory(entry.id, storyRef.sha256, entry.narration?.sha256, dir),
                )
            store.saveInstalled(next)
            if (old != null && old.dir != dir) store.deleteDir(old.dir)
            return Outcome.Installed(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PackDataException) {
            return Outcome.Failed(e.message.orEmpty())
        } catch (e: kotlinx.serialization.SerializationException) {
            return skip(entry, state, "narration does not parse")
        } finally {
            quietly { fs.deleteRecursively(stage) }
        }
    }

    private fun skip(
        entry: PackStoryEntry,
        state: InstalledState,
        @Suppress("UNUSED_PARAMETER") why: String,
    ): Outcome {
        val working = state.find(entry.id)?.takeIf { !it.skipped }
        val storySha = entry.story!!.sha256
        val narrationSha = entry.narration?.sha256
        val record =
            working?.copy(rejectedStorySha256 = storySha, rejectedNarrationSha256 = narrationSha)
                ?: InstalledStory(entry.id, storySha, narrationSha, "", skipped = true)
        val next = state.copy(stories = state.stories.filter { it.id != entry.id } + record)
        store.saveInstalled(next)
        return Outcome.Skipped(next)
    }
}
