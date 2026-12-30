package com.code7.kidsstories.keepsakes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.code7.kidsstories.home.DayClock
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath

/** Everything stored by a grown-up: the files, and the device that records and plays them. */
class Keepsakes(
    val store: KeepsakeStore,
    internal val device: AudioDevice,
    private val takeDir: String,
    internal val clock: DayClock = DayClock.System,
    private val fs: FileSystem = FileSystem.SYSTEM,
    /** Plays the friends' own sounds, so that a tap on a friend does not cut off a recorded page. */
    private val effects: AudioDevice = device,
) {
    /** Drawings as decoded for the size they are shown at, so that each is decoded once. */
    internal val pictures = HashMap<String, ImageBitmap>()

    private val takeFile = takeDir.toPath() / "take.m4a"

    init {
        // A take left over from a run that ended before Save (F6).
        clearTakes()
    }

    /**
     * Plays the item at [file] if it is there and whole; otherwise nothing happens. Gives its length in milliseconds,
     * 0 when nothing plays.
     */
    fun play(file: String): Int = store.playable(file)?.let { device.play(it.toString()) } ?: 0

    /** As [play], beside whatever else is playing. */
    fun playEffect(file: String): Int = store.playable(file)?.let { effects.play(it.toString()) } ?: 0

    /** True when at least one of these pages of [storyId] can be played. */
    fun hasRecordedPage(
        storyId: String,
        pageIds: List<String>,
    ): Boolean = pageIds.any { store.playable(KeepsakeStore.pageFile(storyId, it)) != null }

    fun playName() = play(KeepsakeStore.NAME_FILE)

    fun stopPlaying() {
        device.stopPlaying()
        effects.stopPlaying()
    }

    internal fun clearTakes() {
        try {
            fs.deleteRecursively(takeDir.toPath(), mustExist = false)
        } catch (ignored: IOException) {
            // Tried again at the next take and the next launch.
        }
    }

    internal fun startCapture(limitMs: Int): Capture? =
        try {
            clearTakes()
            fs.createDirectories(takeDir.toPath())
            stopPlaying()
            device.startCapture(limitMs, takeDir)
        } catch (ignored: IOException) {
            null
        }

    internal suspend fun encodeTake(pcm: ShortArray): Boolean = device.encode(pcm, takeFile.toString())

    internal fun playTake() {
        device.play(takeFile.toString())
    }

    internal fun saveTake(item: Keepsake): Boolean {
        device.stopPlaying()
        val saved = store.save(item, takeFile)
        if (saved) clearTakes()
        return saved
    }

    companion object {
        /** The keepsakes in the folder [root], with unsaved takes in [takeDir]. */
        fun at(
            root: String,
            takeDir: String,
            device: AudioDevice,
            effects: AudioDevice = device,
            clock: DayClock = DayClock.System,
        ) = Keepsakes(KeepsakeStore.at(root), device, takeDir, clock, effects = effects)
    }
}

enum class TakeState { READY, RECORDING, WORKING, REVIEW, NOTHING_HEARD, FAILED }

/** One recording from Record to Save. Nothing is stored before [save] (V6). */
class TakeRecorder(
    private val keepsakes: Keepsakes,
    val limitMs: Int,
) {
    var state by mutableStateOf(TakeState.READY)
        private set
    var elapsedMs by mutableIntStateOf(0)
        private set
    var level by mutableFloatStateOf(0f)
        private set

    private var capture: Capture? = null
    private var seconds = 0

    // A discard while the take is still being written must win.
    private var generation = 0

    fun start() {
        if (state == TakeState.RECORDING || state == TakeState.WORKING) return
        discard()
        capture = keepsakes.startCapture(limitMs)
        state = if (capture == null) TakeState.FAILED else TakeState.RECORDING
    }

    /** Updates the timer and meter; true when it is time to [stop]. */
    fun poll(): Boolean {
        val open = capture ?: return false
        elapsedMs = minOf(open.elapsedMs, limitMs)
        level = open.level
        return !open.active || open.elapsedMs >= limitMs
    }

    suspend fun stop() {
        val open = capture ?: return
        capture = null
        val mine = generation
        state = TakeState.WORKING
        val rate = keepsakes.device.sampleRate
        val raw = open.stop()
        val pcm = trimAndLevel(raw.copyOf(minOf(raw.size, (rate.toLong() * limitMs / MS).toInt())), rate)
        var written = false
        try {
            written = pcm != null && keepsakes.encodeTake(pcm)
        } finally {
            // Also when leaving the screen cancelled the wait: a dropped take never stays in the cache (F6).
            if (mine != generation) keepsakes.clearTakes()
        }
        if (mine != generation) return
        seconds = maxOf(1, ((pcm?.size ?: 0) + rate / 2) / rate)
        state =
            when {
                pcm == null -> TakeState.NOTHING_HEARD
                written -> TakeState.REVIEW
                else -> TakeState.FAILED
            }
    }

    fun listen() {
        if (state == TakeState.REVIEW) keepsakes.playTake()
    }

    fun save(
        kind: KeepsakeKind,
        file: String,
        label: String,
    ): Boolean =
        state == TakeState.REVIEW &&
            keepsakes.saveTake(Keepsake(kind, file, label, keepsakes.clock.epochDay(), seconds = seconds))

    /** Closes the microphone and drops the unsaved take. */
    fun discard() {
        generation++
        capture?.stop()
        capture = null
        keepsakes.stopPlaying()
        keepsakes.clearTakes()
        elapsedMs = 0
        level = 0f
        state = TakeState.READY
    }

    private companion object {
        const val MS = 1000
    }
}
