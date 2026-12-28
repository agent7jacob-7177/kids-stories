package com.code7.kidsstories.keepsakes

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSURL
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The real iOS encoder and player, on the simulator (task 1977). The microphone itself is not covered. */
@OptIn(ExperimentalForeignApi::class)
class IosAudioDeviceTest {
    @Test
    fun aTakeIsWrittenAsAPlayableFile() {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-ios-audio-${Random.nextLong().toULong()}"
        FileSystem.SYSTEM.createDirectories(dir)
        try {
            val device = platformAudioDevice()
            val rate = device.sampleRate
            val pcm = ShortArray(rate * 2) { (8_000 * sin(2 * PI * 220 * it / rate)).toInt().toShort() }
            val file = dir / "take.m4a"
            assertTrue(runBlocking { device.encode(pcm, file.toString()) })
            val player = AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(file.toString()), error = null)
            assertTrue(abs(player.duration - 2.0) < 0.2, "duration ${player.duration}")
            // The WAV it was made from is gone (F6).
            assertEquals(listOf("take.m4a"), FileSystem.SYSTEM.list(dir).map { it.name })
        } finally {
            FileSystem.SYSTEM.deleteRecursively(dir)
        }
    }

    @Test
    fun aDamagedOrMissingFileIsSkippedWithoutACrash() {
        val dir = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "gh-ios-audio-${Random.nextLong().toULong()}"
        FileSystem.SYSTEM.createDirectories(dir)
        try {
            val broken = dir / "name.m4a"
            FileSystem.SYSTEM.write(broken) { writeUtf8("not a sound") }
            val device = platformAudioDevice()
            device.play(broken.toString())
            device.play((dir / "gone.m4a").toString())
            device.stopPlaying()
            assertTrue(FileSystem.SYSTEM.exists(broken))
        } finally {
            FileSystem.SYSTEM.deleteRecursively(dir)
        }
    }
}
