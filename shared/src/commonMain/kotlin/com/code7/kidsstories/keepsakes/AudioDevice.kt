package com.code7.kidsstories.keepsakes

import androidx.compose.runtime.Composable

/** An open microphone. It stops by itself at the limit it was started with. */
interface Capture {
    val elapsedMs: Int

    /** How loud the voice is now, 0 to 1, for the meter. */
    val level: Float

    /** False once it has stopped by itself (the limit, or the system took the microphone). */
    val active: Boolean

    /** Closes the microphone and gives the raw mono samples. Safe to call twice. */
    fun stop(): ShortArray
}

/** The device's microphone, AAC encoder and player. Tests use a fake. */
interface AudioDevice {
    val sampleRate: Int

    /** Null when the microphone could not be opened. Temporary files go into [workDir]. */
    fun startCapture(
        limitMs: Int,
        workDir: String,
    ): Capture?

    /** Writes [pcm] as an `.m4a` file at [path]; false when that failed. */
    suspend fun encode(
        pcm: ShortArray,
        path: String,
    ): Boolean

    /**
     * Plays the file at [path] and gives its length in milliseconds. A file that cannot be played is skipped silently
     * (D6) and gives 0.
     */
    fun play(path: String): Int

    fun stopPlaying()
}

/** The system's microphone permission. */
interface MicAccess {
    fun granted(): Boolean

    /** Shows the system prompt. */
    fun request(done: (Boolean) -> Unit)

    /** Opens the device's settings page of this app. */
    fun openSettings()
}

/** App-private folder for keepsakes, left out of backups (F1 to F3). */
internal expect fun keepsakesRootPath(): String

/** A folder in the cache for a take that is not saved yet (F6). */
internal expect fun takeDirPath(): String

expect fun platformAudioDevice(): AudioDevice

@Composable
internal expect fun rememberMicAccess(): MicAccess
