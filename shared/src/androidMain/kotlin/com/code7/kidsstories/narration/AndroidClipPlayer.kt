package com.code7.kidsstories.narration

import android.media.MediaPlayer
import com.code7.kidsstories.platform.AppContext
import kotlinx.coroutines.delay
import java.io.File
import kotlin.concurrent.Volatile

/**
 * Android clip player using [MediaPlayer]. Reads the clip to a temp file so the player can seek.
 */
internal object AndroidClipPlayer : ClipPlayer {
    /** Milliseconds per second for time conversion. */
    private const val MS_PER_S = 1000.0

    /** Word index for end-of-line notification. */
    private const val END_OF_LINE = -1

    /** Polling interval in milliseconds for word timing sync. */
    private const val POLL_MS: Long = 50L

    @Volatile
    private var player: MediaPlayer? = null

    @Volatile
    private var stopped: Boolean = false

    override suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        onWord: (index: Int) -> Unit,
    ) {
        stop()
        stopped = false
        val cacheDir = AppContext.app.cacheDir
        val fileName = "clip_${System.nanoTime()}.m4a"
        val tmp = File(cacheDir, fileName)
        tmp.writeBytes(clipBytes)
        val mp = MediaPlayer()
        mp.setDataSource(tmp.absolutePath)
        mp.prepare()
        mp.start()
        player = mp
        var lastWord = END_OF_LINE
        while (!stopped && mp.isPlaying) {
            val pos = mp.currentPosition.toDouble() / MS_PER_S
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
        if (!stopped) onWord(END_OF_LINE)
    }

    override fun stop() {
        stopped = true
        player?.stop()
        player?.release()
        player = null
    }
}
