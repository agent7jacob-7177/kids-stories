package com.code7.kidsstories.sound

import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.resources.Res
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SfxResourcesTest : PlatformTestBase() {
    @Test
    fun allSfxClipsAreBundledValidMono22050HzWavsWithinLimits() =
        runTest {
            assertEquals(26, Sfx.entries.size)
            for (sfx in Sfx.entries) {
                val bytes = Res.readBytes("files/sfx/${sfx.fileName}.wav")
                assertTrue(bytes.size > 44, "${sfx.name} should have PCM payload beyond the 44-byte WAV header")
                assertEquals("RIFF", bytes.copyOfRange(0, 4).decodeToString(), "${sfx.name} missing RIFF header")
                assertEquals("WAVE", bytes.copyOfRange(8, 12).decodeToString(), "${sfx.name} missing WAVE header")

                val channels = u16Le(bytes, 22)
                val sampleRate = u32Le(bytes, 24)
                val bitsPerSample = u16Le(bytes, 34)
                assertEquals(1, channels, "${sfx.name} should be mono")
                assertEquals(22050, sampleRate, "${sfx.name} should be 22050 Hz")
                assertEquals(16, bitsPerSample, "${sfx.name} should be 16-bit PCM")

                val (dataOffset, dataSize) = findDataChunk(bytes)
                val numSamples = dataSize / 2
                val durationSec = numSamples.toDouble() / sampleRate.toDouble()
                assertTrue(durationSec in 0.05..1.5, "${sfx.name} duration $durationSec s out of bounds")

                var peak = 0
                var i = dataOffset
                val end = dataOffset + dataSize
                while (i + 1 < end) {
                    val sample = ((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF)).toShort().toInt()
                    val mag = abs(sample)
                    if (mag > peak) peak = mag
                    i += 2
                }
                val maxAllowedPeak = (0.6 * 32767.0).toInt() + 1
                assertTrue(peak > 0, "${sfx.name} should not be silent")
                assertTrue(peak <= maxAllowedPeak, "${sfx.name} peak $peak exceeds 0.6 of full scale ($maxAllowedPeak)")
            }
        }

    @Test
    fun noSoundsAcceptsEverySfx() {
        for (sfx in Sfx.entries) {
            NoSounds.play(sfx)
        }
    }

    private fun u16Le(
        bytes: ByteArray,
        offset: Int,
    ): Int = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun u32Le(
        bytes: ByteArray,
        offset: Int,
    ): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun findDataChunk(bytes: ByteArray): Pair<Int, Int> {
        var pos = 12
        while (pos + 8 <= bytes.size) {
            val id = bytes.copyOfRange(pos, pos + 4).decodeToString()
            val size = u32Le(bytes, pos + 4)
            if (id == "data") {
                return (pos + 8) to size
            }
            pos += 8 + size + (size and 1)
        }
        error("WAV missing data chunk")
    }
}
