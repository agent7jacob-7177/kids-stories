package com.code7.kidsstories.sound

import com.code7.kidsstories.resources.Res
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSData
import platform.Foundation.create
import kotlin.concurrent.Volatile

/**
 * iOS [Sounds] implementation using [AVAudioPlayer] and Compose resource clips.
 * Preloads clips asynchronously so [play] never blocks the caller.
 */
@OptIn(ExperimentalForeignApi::class)
class IosSounds(
    initialVolume: Float = PlatformSounds.MAX_VOLUME,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : Sounds {
    /** When false, [play] is a no-op. */
    @Volatile
    var enabled: Boolean = true

    /** Output volume, capped at [PlatformSounds.MAX_VOLUME]. */
    @Volatile
    var volume: Float = initialVolume.coerceIn(0f, PlatformSounds.MAX_VOLUME)
        set(value) {
            field = value.coerceIn(0f, PlatformSounds.MAX_VOLUME)
        }

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    @Volatile
    private var players: Map<Sfx, AVAudioPlayer> = emptyMap()

    init {
        preloadAll()
    }

    private fun preloadAll() {
        scope.launch {
            val loaded = mutableMapOf<Sfx, AVAudioPlayer>()
            for (sfx in Sfx.entries) {
                try {
                    val bytes = Res.readBytes("files/sfx/${sfx.fileName}.wav")
                    val data = bytes.toNSData()
                    val player = AVAudioPlayer(data = data, error = null)
                    player.volume = volume
                    player.prepareToPlay()
                    loaded[sfx] = player
                    players = loaded.toMap()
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
        val player = players[sfx] ?: return
        player.volume = volume
        if (player.playing) {
            player.currentTime = 0.0
        }
        player.play()
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}
