package com.code7.kidsstories.sound

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.code7.kidsstories.PlatformTestBase
import com.code7.kidsstories.platform.AppContext
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AndroidSoundsTest : PlatformTestBase() {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppContext.app = context
    }

    @Test
    fun volumeIsCappedAtZeroPointSixAndClampedToZero() {
        val player = AndroidSounds(context = context, initialVolume = 1.0f, ioDispatcher = Dispatchers.Unconfined)
        try {
            assertEquals(0.6f, player.volume)
            player.volume = 0.95f
            assertEquals(0.6f, player.volume)
            player.volume = 0.35f
            assertEquals(0.35f, player.volume)
            player.volume = -0.2f
            assertEquals(0.0f, player.volume)
        } finally {
            player.release()
        }
    }

    @Test
    fun enabledDefaultsToTrueAndPlayIsSafeWhenDisabled() {
        val player = assertIs<AndroidSounds>(platformSounds())
        try {
            assertTrue(player.enabled)
            player.play(Sfx.POP)
            player.enabled = false
            assertFalse(player.enabled)
            player.play(Sfx.YAY)
        } finally {
            player.release()
        }
    }
}
