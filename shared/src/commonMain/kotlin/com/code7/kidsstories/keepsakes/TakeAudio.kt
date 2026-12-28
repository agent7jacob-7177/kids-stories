@file:Suppress("MagicNumber", "MatchingDeclarationName")

package com.code7.kidsstories.keepsakes

import kotlin.math.abs
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.tanh

internal object Level {
    /** The narrator's clips measure about -16 dB while speaking (ffmpeg volumedetect over the bundled clips). */
    const val TARGET_RMS = 0.158f
    const val SILENT_RMS = 0.01f
    const val NOISE_FLOOR = 0.004f
    const val RELATIVE_FLOOR = 0.032f
    const val MAX_GAIN = 20f
}

private const val KNEE = 0.7f
private const val HEADROOM = 0.2f
private const val FULL = 32768f

/** Loudness of the samples in `[from, to)`, 0 to 1. */
internal fun rms(
    pcm: ShortArray,
    from: Int = 0,
    to: Int = pcm.size,
): Float {
    if (to <= from) return 0f
    var sum = 0.0
    for (i in from until to) {
        val x = pcm[i] / FULL
        sum += (x * x).toDouble()
    }
    return sqrt(sum / (to - from)).toFloat()
}

/**
 * A raw mono take with the silence at both ends cut off and the speaking parts brought to the narrator's level, with a
 * soft limit so that peaks never clip. Null when nobody was heard.
 */
fun trimAndLevel(
    pcm: ShortArray,
    rate: Int,
): ShortArray? {
    val window = rate / 100
    val levels = FloatArray(pcm.size / window) { rms(pcm, it * window, (it + 1) * window) }
    val loudest = levels.maxOrNull() ?: 0f
    if (loudest < Level.SILENT_RMS) return null
    val threshold = maxOf(loudest * Level.RELATIVE_FLOOR, Level.NOISE_FLOOR)
    val first = levels.indexOfFirst { it >= threshold }
    val last = levels.indexOfLast { it >= threshold }
    // 80 ms of air on each side keeps soft first and last sounds.
    val pad = window * 8
    val start = maxOf(0, first * window - pad)
    val end = minOf(pcm.size, (last + 1) * window + pad)
    val voiced = levels.filter { it >= threshold }
    val level = sqrt(voiced.sumOf { (it * it).toDouble() } / voiced.size).toFloat()
    val gain = minOf(Level.TARGET_RMS / level, Level.MAX_GAIN)
    val fade = window
    return ShortArray(end - start) { i ->
        val ramp = minOf(1f, i / fade.toFloat(), (end - start - 1 - i) / fade.toFloat())
        (limit(pcm[start + i] / FULL * gain) * ramp * (FULL - 1)).toInt().toShort()
    }
}

private fun limit(x: Float): Float =
    if (abs(x) <= KNEE) x else sign(x) * (KNEE + HEADROOM * tanh((abs(x) - KNEE) / HEADROOM))

/** A 16-bit mono WAV file of [pcm]. */
fun encodeWav(
    pcm: ShortArray,
    rate: Int,
): ByteArray {
    val out = ByteArray(44 + pcm.size * 2)

    fun text(
        at: Int,
        value: String,
    ) = value.forEachIndexed { i, c -> out[at + i] = c.code.toByte() }

    fun number(
        at: Int,
        value: Int,
        size: Int,
    ) = repeat(size) { out[at + it] = (value shr (8 * it)).toByte() }
    text(0, "RIFF")
    number(4, out.size - 8, 4)
    text(8, "WAVEfmt ")
    number(16, 16, 4)
    number(20, 1, 2)
    number(22, 1, 2)
    number(24, rate, 4)
    number(28, rate * 2, 4)
    number(32, 2, 2)
    number(34, 16, 2)
    text(36, "data")
    number(40, pcm.size * 2, 4)
    pcm.forEachIndexed { i, s -> number(44 + i * 2, s.toInt(), 2) }
    return out
}

/** The samples of a 16-bit mono WAV, whatever other chunks it holds (iOS adds filler chunks). Empty when not one. */
fun decodeWav(bytes: ByteArray): ShortArray {
    fun byte(at: Int) = bytes[at].toInt() and 0xFF
    var at = 12
    while (at + 8 <= bytes.size) {
        val size = byte(at + 4) or (byte(at + 5) shl 8) or (byte(at + 6) shl 16) or (byte(at + 7) shl 24)
        val body = at + 8
        if (bytes.decodeToString(at, at + 4) == "data") {
            val length = if (size < 0 || size > bytes.size - body) bytes.size - body else size
            return ShortArray(length / 2) { (byte(body + it * 2) or (byte(body + it * 2 + 1) shl 8)).toShort() }
        }
        if (size < 0) break
        at = body + size + (size and 1)
    }
    return ShortArray(0)
}
