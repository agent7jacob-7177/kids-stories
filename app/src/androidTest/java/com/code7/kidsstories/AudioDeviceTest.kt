package com.code7.kidsstories

import android.media.MediaMetadataRetriever
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.code7.kidsstories.keepsakes.platformAudioDevice
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/** The real Android encoder and player (tasks 1977 and 1978). The microphone itself is not covered. */
@RunWith(AndroidJUnit4::class)
class AudioDeviceTest {
    private val dir =
        File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "audio-device-test")
            .apply { mkdirs() }
    private val device = platformAudioDevice()

    @After
    fun clean() {
        device.stopPlaying()
        dir.deleteRecursively()
    }

    @Test
    fun aTakeIsWrittenAsAPlayableFile() {
        val rate = device.sampleRate
        val pcm = ShortArray(rate * 2) { (8_000 * sin(2 * PI * 220 * it / rate)).toInt().toShort() }
        val file = File(dir, "take.m4a")
        assertTrue(runBlocking { device.encode(pcm, file.path) })
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(file.path)
        val written = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toInt()
        retriever.release()
        assertTrue("written $written ms", written in 1_800..2_200)
        val played = device.play(file.path)
        assertTrue("played $played ms", played in 1_800..2_200)
    }

    @Test
    fun aDamagedOrMissingFileIsSkippedWithoutACrash() {
        val broken = File(dir, "name.m4a").apply { writeText("not a sound") }
        assertEquals(0, device.play(broken.path))
        assertEquals(0, device.play(File(dir, "gone.m4a").path))
        assertTrue(broken.exists())
    }
}
