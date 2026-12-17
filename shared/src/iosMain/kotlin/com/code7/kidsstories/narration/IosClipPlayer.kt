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
    /** The playback in progress; a call that finds another player here was stopped or replaced. */
    @Volatile
    private var player: AVAudioPlayer? = null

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
        while (player === mp && mp.playing) {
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
        // Only the current playback ends its line; a replaced one must not clear the new line's highlight.
        if (player === mp) onWord(END_OF_LINE)
    }

    override suspend fun playSpan(
        clipBytes: ByteArray,
        startS: Double,
        endS: Double,
        rate: Float,
    ) {
        stop()
        val mp = AVAudioPlayer(data = clipBytes.toNSData(), error = null)
        player = mp
        if (rate != 1f) {
            mp.enableRate = true
            mp.rate = rate
        }
        mp.prepareToPlay()
        mp.currentTime = startS
        mp.play()
        while (player === mp && mp.playing && mp.currentTime < endS) delay(POLL_MS)
        // Stop at the span's end, but never a newer playback that replaced this one meanwhile (review of task 1395).
        if (player === mp) stop()
    }

    override fun stop() {
        val mp = player
        player = null
        mp?.stop()
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}
