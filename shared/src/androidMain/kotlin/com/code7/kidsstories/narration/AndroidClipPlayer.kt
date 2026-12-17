package com.code7.kidsstories.narration

import android.media.MediaPlayer
import com.code7.kidsstories.platform.AppContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.Volatile

/**
 * Android clip player using [MediaPlayer]. Reads the clip to a temp file so the player can seek,
 * and cleans up both the temp file and the [MediaPlayer] on completion, stop, or failure.
 */
internal object AndroidClipPlayer : ClipPlayer by AndroidClipPlayerEngine()

/** Thin seam over [MediaPlayer] so lifecycle and state transitions can be tested without native codecs. */
internal interface ClipMediaPlayer {
    fun setDataSource(path: String)

    fun prepare()

    fun seekTo(positionMs: Int)

    fun start()

    /**
     * Sets the playback speed. On a prepared [MediaPlayer] a non-zero speed also starts playback (same as [start]),
     * so call this instead of [start], never as well.
     */
    fun setSpeed(speed: Float)

    fun stop()

    fun release()

    val isPlaying: Boolean
    val currentPositionMs: Int
}

private class PlatformClipMediaPlayer : ClipMediaPlayer {
    private val mediaPlayer = MediaPlayer()

    override fun setDataSource(path: String) = mediaPlayer.setDataSource(path)

    override fun prepare() = mediaPlayer.prepare()

    override fun seekTo(positionMs: Int) = mediaPlayer.seekTo(positionMs)

    override fun start() = mediaPlayer.start()

    override fun setSpeed(speed: Float) {
        mediaPlayer.playbackParams = mediaPlayer.playbackParams.setSpeed(speed)
    }

    override fun stop() = mediaPlayer.stop()

    override fun release() = mediaPlayer.release()

    override val isPlaying: Boolean
        get() = mediaPlayer.isPlaying

    override val currentPositionMs: Int
        get() = mediaPlayer.currentPosition
}

/**
 * Manages [ClipMediaPlayer] playback backed by a temporary `.m4a` file in [cacheDirProvider].
 */
internal class AndroidClipPlayerEngine(
    private val cacheDirProvider: () -> File = { AppContext.app.cacheDir },
    private val playerFactory: () -> ClipMediaPlayer = { PlatformClipMediaPlayer() },
) : ClipPlayer {
    private val lock = Any()
    private val nextFileId = AtomicLong(0L)
    private var current: ActivePlayback? = null

    override suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        playSession(clipBytes, rate, startMs = null) { session, mp ->
            emitWordTimings(session, mp, wordTimings, onWord)
            if (!session.stopped) onWord(END_OF_LINE)
        }
    }

    override suspend fun playSpan(
        clipBytes: ByteArray,
        startS: Double,
        endS: Double,
        rate: Float,
    ) {
        val endMs = (endS * MS_PER_S).toInt()
        playSession(clipBytes, rate, startMs = (startS * MS_PER_S).toInt()) { session, mp ->
            while (!session.stopped && mp.isPlaying && mp.currentPositionMs < endMs) delay(POLL_MS)
            // Stop at the end of the span (or the clip, if that comes first).
            tearDownSession(expected = session, stopPlayback = true)
        }
    }

    /**
     * Writes the clip to a temp file, prepares a player (seeking to [startMs] if given), starts it exactly once and
     * runs [track] while it plays. The temp file and the player are always cleaned up.
     */
    private suspend fun playSession(
        clipBytes: ByteArray,
        rate: Float,
        startMs: Int?,
        track: suspend (ActivePlayback, ClipMediaPlayer) -> Unit,
    ) {
        stop()
        val tmp = File(cacheDirProvider(), "clip_${System.nanoTime()}_${nextFileId.incrementAndGet()}.m4a")
        val session = ActivePlayback()
        synchronized(lock) {
            current = session
        }
        try {
            tmp.writeBytes(clipBytes)
            val mp = preparePlayer(session, tmp.absolutePath)
            if (mp != null && !session.stopped) {
                if (startMs != null) mp.seekTo(startMs)
                // After prepare(): setSpeed on a prepared player starts it, so it replaces start() (exactly one start).
                if (rate == 1f) mp.start() else mp.setSpeed(rate)
                track(session, mp)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (expected: Throwable) {
            if (!session.stopped) throw expected
        } finally {
            tearDownSession(expected = session, stopPlayback = false)
            tmp.delete()
        }
    }

    override fun stop() {
        tearDownSession(expected = null, stopPlayback = true)
    }

    private fun preparePlayer(
        session: ActivePlayback,
        clipPath: String,
    ): ClipMediaPlayer? {
        val mp = acquirePlayerFor(session) ?: return null
        var ready = false
        if (!session.stopped) {
            mp.setDataSource(clipPath)
            if (!session.stopped) {
                mp.prepare()
                ready = markPrepared(session)
            }
        }
        return if (ready) mp else null
    }

    private fun acquirePlayerFor(session: ActivePlayback): ClipMediaPlayer? {
        var acquired: ClipMediaPlayer? = null
        if (!session.stopped) {
            val mp = playerFactory()
            val stoppedBeforeAttach =
                synchronized(lock) {
                    if (session.stopped) {
                        true
                    } else {
                        session.player = mp
                        false
                    }
                }
            if (stoppedBeforeAttach) {
                releasePlayer(mp, shouldStop = false)
            } else {
                acquired = mp
            }
        }
        return acquired
    }

    private fun markPrepared(session: ActivePlayback): Boolean =
        synchronized(lock) {
            if (session.stopped) {
                false
            } else {
                session.prepared = true
                true
            }
        }

    private suspend fun emitWordTimings(
        session: ActivePlayback,
        mp: ClipMediaPlayer,
        wordTimings: List<List<Double>>,
        onWord: (index: Int) -> Unit,
    ) {
        var lastWord = END_OF_LINE
        while (!session.stopped && mp.isPlaying) {
            val pos = mp.currentPositionMs.toDouble() / MS_PER_S
            for (i in wordTimings.indices) {
                val start = wordTimings[i][0]
                val end = wordTimings[i][1]
                if (pos >= start && pos < end && i != lastWord) {
                    lastWord = i
                    onWord(i)
                }
            }
            delay(POLL_MS)
        }
    }

    private fun tearDownSession(
        expected: ActivePlayback?,
        stopPlayback: Boolean,
    ) {
        val playerToRelease: ClipMediaPlayer?
        val shouldStop: Boolean
        synchronized(lock) {
            val active = current
            if (active != null && (expected == null || active === expected)) {
                current = null
                active.stopped = true
                playerToRelease = active.player
                shouldStop = stopPlayback && active.prepared
                active.player = null
            } else {
                playerToRelease = null
                shouldStop = false
            }
        }
        if (playerToRelease != null) {
            releasePlayer(playerToRelease, shouldStop = shouldStop)
        }
    }

    private fun releasePlayer(
        player: ClipMediaPlayer,
        shouldStop: Boolean,
    ) {
        if (shouldStop) {
            try {
                player.stop()
            } catch (_: IllegalStateException) {
                // Player was not in a stoppable state (e.g., Error or End).
            }
        }
        try {
            player.release()
        } catch (_: IllegalStateException) {
            // Player was already released.
        }
    }

    private class ActivePlayback {
        @Volatile
        var player: ClipMediaPlayer? = null

        @Volatile
        var prepared: Boolean = false

        @Volatile
        var stopped: Boolean = false
    }

    private companion object {
        /** Milliseconds per second for time conversion. */
        private const val MS_PER_S = 1000.0

        /** Word index for end-of-line notification. */
        private const val END_OF_LINE = -1

        /** Polling interval in milliseconds for word timing sync. */
        private const val POLL_MS: Long = 50L
    }
}
