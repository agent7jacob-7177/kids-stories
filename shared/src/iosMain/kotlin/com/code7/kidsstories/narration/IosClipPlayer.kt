@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.code7.kidsstories.narration

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.delay
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSData
import platform.Foundation.create
import kotlin.concurrent.Volatile

/**
 * iOS clip player using [AVAudioPlayer]. Reads the clip from bytes directly.
 */
internal object IosClipPlayer : ClipPlayer {
    @Volatile
    private var player: AVAudioPlayer? = null

    @Volatile
    private var stopped: Boolean = false

    /** Word index for end-of-line notification. */
    private const val END_OF_LINE = -1

    /** Polling interval in milliseconds for word timing sync. */
    private const val POLL_MS: Long = 50L

    override suspend fun play(
        clipBytes: ByteArray,
        wordTimings: List<List<Double>>,
        rate: Float,
        onWord: (index: Int) -> Unit,
    ) {
        stop()
        stopped = false
        val data = clipBytes.toNSData()
        val mp = AVAudioPlayer(data = data, error = null)
        player = mp
        if (rate != 1f) {
            mp.enableRate = true
            mp.rate = rate
        }
        mp.prepareToPlay()
        mp.play()
        var lastWord = END_OF_LINE
        while (!stopped && mp.playing) {
            val pos = mp.currentTime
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

    override suspend fun playSpan(
        clipBytes: ByteArray,
        startS: Double,
        endS: Double,
        rate: Float,
    ) {
        stop()
        stopped = false
        val mp = AVAudioPlayer(data = clipBytes.toNSData(), error = null)
        player = mp
        if (rate != 1f) {
            mp.enableRate = true
            mp.rate = rate
        }
        mp.prepareToPlay()
        mp.currentTime = startS
        mp.play()
        while (!stopped && mp.playing && mp.currentTime < endS) delay(POLL_MS)
        if (!stopped) stop()
    }

    override fun stop() {
        stopped = true
        player?.stop()
        player = null
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}
