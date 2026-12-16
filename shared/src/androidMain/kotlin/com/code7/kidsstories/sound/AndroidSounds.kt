package com.code7.kidsstories.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.code7.kidsstories.platform.AppContext
import com.code7.kidsstories.resources.Res
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Android [Sounds] implementation using [SoundPool] and Compose resource clips.
 * Preloads clips asynchronously so [play] never blocks the caller.
 */
class AndroidSounds(
    private val context: Context = AppContext.app,
    initialVolume: Float = PlatformSounds.MAX_VOLUME,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : Sounds {
    /** When false, [play] is a no-op. */
    var enabled: Boolean = true

    /** Output volume, capped at [PlatformSounds.MAX_VOLUME]. */
    var volume: Float = initialVolume.coerceIn(0f, PlatformSounds.MAX_VOLUME)
        set(value) {
            field = value.coerceIn(0f, PlatformSounds.MAX_VOLUME)
        }

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val soundIds = ConcurrentHashMap<Sfx, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()
    private val pendingPlay = ConcurrentHashMap.newKeySet<Int>()

    private val soundPool: SoundPool =
        SoundPool
            .Builder()
            .setMaxStreams(MAX_SOUND_STREAMS)
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            ).build()
            .apply {
                setOnLoadCompleteListener { pool, sampleId, status ->
                    if (status == 0) {
                        loadedIds.add(sampleId)
                        if (pendingPlay.remove(sampleId) && enabled) {
                            val vol = volume
                            pool.play(sampleId, vol, vol, PLAY_PRIORITY, 0, NORMAL_PLAYBACK_RATE)
                        }
                    } else {
                        pendingPlay.remove(sampleId)
                    }
                }
            }

    init {
        preloadAll()
    }

    private fun preloadAll() {
        scope.launch {
            val cacheDir = File(context.cacheDir, "sfx").apply { mkdirs() }
            for (sfx in Sfx.entries) {
                try {
                    val bytes = Res.readBytes("files/sfx/${sfx.fileName}.wav")
                    val wavFile = File(cacheDir, "${sfx.fileName}.wav")
                    wavFile.writeBytes(bytes)
                    val soundId = soundPool.load(wavFile.absolutePath, DEFAULT_LOAD_PRIORITY)
                    if (soundId > 0) {
                        soundIds[sfx] = soundId
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    // Best-effort preload; keep the app responsive even if a clip fails to load.
                }
            }
        }
    }

    override fun play(sfx: Sfx) {
        if (!enabled) return
        val soundId = soundIds[sfx] ?: return
        if (loadedIds.contains(soundId)) {
            val vol = volume
            soundPool.play(soundId, vol, vol, PLAY_PRIORITY, 0, NORMAL_PLAYBACK_RATE)
        } else {
            pendingPlay.add(soundId)
            // Handle load completing between the check above and adding to pendingPlay.
            if (loadedIds.contains(soundId) && pendingPlay.remove(soundId)) {
                val vol = volume
                soundPool.play(soundId, vol, vol, PLAY_PRIORITY, 0, NORMAL_PLAYBACK_RATE)
            }
        }
    }

    /** Releases native [SoundPool] resources when no longer needed. */
    fun release() {
        soundPool.release()
    }

    private companion object {
        const val MAX_SOUND_STREAMS = 6
        const val DEFAULT_LOAD_PRIORITY = 1
        const val PLAY_PRIORITY = 1
        const val NORMAL_PLAYBACK_RATE = 1.0f
    }
}
