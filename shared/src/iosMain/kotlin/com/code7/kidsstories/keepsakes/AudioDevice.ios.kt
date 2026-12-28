@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import okio.FileSystem
import okio.IOException
import okio.Path.Companion.toPath
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioRecorder
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeSpokenAudio
import platform.AVFAudio.AVAudioSessionRecordPermissionGranted
import platform.AVFAudio.AVFormatIDKey
import platform.AVFAudio.AVLinearPCMBitDepthKey
import platform.AVFAudio.AVLinearPCMIsBigEndianKey
import platform.AVFAudio.AVLinearPCMIsFloatKey
import platform.AVFAudio.AVNumberOfChannelsKey
import platform.AVFAudio.AVSampleRateKey
import platform.AVFAudio.setActive
import platform.AVFoundation.AVAssetExportPresetAppleM4A
import platform.AVFoundation.AVAssetExportSession
import platform.AVFoundation.AVAssetExportSessionStatusCompleted
import platform.AVFoundation.AVFileTypeAppleM4A
import platform.AVFoundation.AVURLAsset
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.pow

private object Pcm {
    const val SAMPLE_RATE = 44_100
}

private fun directory(kind: ULong): String =
    NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).first() as String

/** Application Support, not Documents or Caches; the store marks it as left out of backups (F3). */
internal actual fun keepsakesRootPath(): String = "${directory(NSApplicationSupportDirectory)}/keepsakes"

internal actual fun takeDirPath(): String = "${directory(NSCachesDirectory)}/keepsake-take"

actual fun platformAudioDevice(): AudioDevice = IosAudioDevice()

/** Play-and-record only while the microphone is open, then back to the narrator's playback session. */
@OptIn(ExperimentalForeignApi::class)
private fun useSession(recording: Boolean) {
    val session = AVAudioSession.sharedInstance()
    if (recording) {
        session.setCategory(
            AVAudioSessionCategoryPlayAndRecord,
            withOptions = AVAudioSessionCategoryOptionDefaultToSpeaker,
            error = null,
        )
    } else {
        session.setCategory(AVAudioSessionCategoryPlayback, AVAudioSessionModeSpokenAudio, 0u, null)
    }
    session.setActive(true, error = null)
}

/** A failed Objective-C `init` gives nil, which Kotlin throws as this exception: a damaged file must not crash (D6). */
@Suppress("TooGenericExceptionCaught")
private inline fun <T> orNull(make: () -> T): T? =
    try {
        make()
    } catch (ignored: NullPointerException) {
        null
    }

private class IosCapture(
    private val recorder: AVAudioRecorder,
    private val raw: String,
) : Capture {
    private var last = 0
    private var samples: ShortArray? = null

    override val elapsedMs: Int
        get() {
            // currentTime goes back to 0 when the recorder stops at its limit.
            if (recorder.recording) last = (recorder.currentTime * 1000).toInt()
            return last
        }

    override val level: Float
        get() {
            recorder.updateMeters()
            return 10f.pow(recorder.averagePowerForChannel(0u) / 20f)
        }

    override val active: Boolean get() = recorder.recording

    override fun stop(): ShortArray =
        samples ?: run {
            recorder.stop()
            useSession(recording = false)
            val path = raw.toPath()
            val read =
                try {
                    decodeWav(FileSystem.SYSTEM.read(path) { readByteArray() })
                } catch (ignored: IOException) {
                    ShortArray(0)
                }
            FileSystem.SYSTEM.delete(path, mustExist = false)
            read.also { samples = it }
        }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosAudioDevice : AudioDevice {
    override val sampleRate = Pcm.SAMPLE_RATE
    private var player: AVAudioPlayer? = null

    override fun startCapture(
        limitMs: Int,
        workDir: String,
    ): Capture? {
        useSession(recording = true)
        val raw = "$workDir/raw.wav"
        val settings =
            mapOf<Any?, Any?>(
                AVFormatIDKey to kAudioFormatLinearPCM,
                AVSampleRateKey to Pcm.SAMPLE_RATE.toDouble(),
                AVNumberOfChannelsKey to 1,
                AVLinearPCMBitDepthKey to 16,
                AVLinearPCMIsFloatKey to false,
                AVLinearPCMIsBigEndianKey to false,
            )
        val recorder = orNull { AVAudioRecorder(NSURL.fileURLWithPath(raw), settings, null) }
        recorder?.meteringEnabled = true
        if (recorder == null || !recorder.recordForDuration(limitMs / 1000.0)) {
            useSession(recording = false)
            return null
        }
        return IosCapture(recorder, raw)
    }

    override suspend fun encode(
        pcm: ShortArray,
        path: String,
    ): Boolean {
        val wav = "$path.wav".toPath()
        try {
            FileSystem.SYSTEM.write(wav) { write(encodeWav(pcm, Pcm.SAMPLE_RATE)) }
            FileSystem.SYSTEM.delete(path.toPath(), mustExist = false)
        } catch (ignored: IOException) {
            return false
        }
        val asset = AVURLAsset(uRL = NSURL.fileURLWithPath(wav.toString()), options = null)
        val export = AVAssetExportSession(asset = asset, presetName = AVAssetExportPresetAppleM4A)
        export.outputURL = NSURL.fileURLWithPath(path)
        export.outputFileType = AVFileTypeAppleM4A
        // Not cancellable: the take folder is cleared after the export, so it must have finished writing.
        return suspendCoroutine { done ->
            export.exportAsynchronouslyWithCompletionHandler {
                FileSystem.SYSTEM.delete(wav, mustExist = false)
                done.resume(export.status == AVAssetExportSessionStatusCompleted)
            }
        }
    }

    override fun play(path: String): Int {
        stopPlaying()
        useSession(recording = false)
        val next = orNull { AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = null) }
        // A file without a length counts as damaged: the caller reads the page itself, so nothing may play here.
        player = next?.takeIf { it.duration > 0.0 && it.play() }
        return player?.let { (it.duration * 1000).toInt() } ?: 0
    }

    override fun stopPlaying() {
        player?.stop()
        player = null
    }
}

@Composable
internal actual fun rememberMicAccess(): MicAccess =
    remember {
        object : MicAccess {
            override fun granted() =
                AVAudioSession.sharedInstance().recordPermission() == AVAudioSessionRecordPermissionGranted

            override fun request(done: (Boolean) -> Unit) {
                AVAudioSession.sharedInstance().requestRecordPermission { yes ->
                    dispatch_async(dispatch_get_main_queue()) { done(yes) }
                }
            }

            override fun openSettings() {
                val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
                UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
            }
        }
    }
