@file:Suppress("MagicNumber")

package com.code7.kidsstories.keepsakes

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.code7.kidsstories.platform.AppContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.concurrent.thread

private object Aac {
    const val SAMPLE_RATE = 44_100
    const val BIT_RATE = 96_000
    const val TIMEOUT_US = 10_000L
}

/** `noBackupFilesDir` is never in a cloud backup or a device transfer (F1, F2). */
internal actual fun keepsakesRootPath(): String =
    AppContext.app.noBackupFilesDir
        .resolve("keepsakes")
        .path

internal actual fun takeDirPath(): String =
    AppContext.app.cacheDir
        .resolve("keepsake-take")
        .path

actual fun platformAudioDevice(): AudioDevice = AndroidAudioDevice()

/** The samples are read on a thread of their own; nothing touches the disk until the take is encoded. */
private class AndroidCapture(
    private val record: AudioRecord,
    limitMs: Int,
) : Capture {
    private val samples = ShortArray((Aac.SAMPLE_RATE.toLong() * limitMs / 1000).toInt())

    @Volatile private var count = 0

    @Volatile private var open = true

    @Volatile override var level = 0f
        private set

    override val elapsedMs: Int get() = (count * 1000L / Aac.SAMPLE_RATE).toInt()
    override val active: Boolean get() = open

    private val reader =
        thread(name = "keepsake-mic") {
            while (open && count < samples.size) {
                val read = record.read(samples, count, minOf(Aac.SAMPLE_RATE / 20, samples.size - count))
                if (read <= 0) break
                level = rms(samples, count, count + read)
                count += read
            }
            open = false
            record.release()
        }

    override fun stop(): ShortArray {
        open = false
        reader.join()
        return samples.copyOf(count)
    }
}

private class AndroidAudioDevice : AudioDevice {
    override val sampleRate = Aac.SAMPLE_RATE
    private var player: MediaPlayer? = null

    // The screen asks for the permission before it starts a capture.
    @SuppressLint("MissingPermission")
    override fun startCapture(
        limitMs: Int,
        workDir: String,
    ): Capture? =
        try {
            val minimum =
                AudioRecord.getMinBufferSize(
                    Aac.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            val record =
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    Aac.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minimum, Aac.SAMPLE_RATE),
                )
            if (record.state == AudioRecord.STATE_INITIALIZED) {
                record.startRecording()
                AndroidCapture(record, limitMs)
            } else {
                record.release()
                null
            }
        } catch (ignored: SecurityException) {
            null
        } catch (ignored: IllegalArgumentException) {
            null
        } catch (ignored: IllegalStateException) {
            null
        }

    override suspend fun encode(
        pcm: ShortArray,
        path: String,
    ): Boolean =
        withContext(Dispatchers.Default) {
            try {
                writeAac(pcm, path)
                true
            } catch (ignored: IOException) {
                false
            } catch (ignored: IllegalStateException) {
                false
            } catch (ignored: IllegalArgumentException) {
                false
            }
        }

    override fun play(path: String): Int {
        stopPlaying()
        val next = MediaPlayer()
        try {
            next.setDataSource(path)
            next.prepare()
            val length = next.duration
            // A file of unknown length counts as damaged: the caller reads the page itself, so nothing may play here.
            if (length > 0) {
                next.start()
                player = next
                return length
            }
            next.release()
        } catch (ignored: IOException) {
            next.release()
        } catch (ignored: IllegalStateException) {
            next.release()
        }
        return 0
    }

    override fun stopPlaying() {
        player?.release()
        player = null
    }
}

/** AAC-LC in an MP4 container, mono. */
@Suppress("NestedBlockDepth", "CyclomaticComplexMethod", "LongMethod")
private fun writeAac(
    pcm: ShortArray,
    path: String,
) {
    val format =
        MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, Aac.SAMPLE_RATE, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, Aac.BIT_RATE)
        }
    val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
    var muxer: MediaMuxer? = null
    try {
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
        val out = MediaMuxer(path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        muxer = out
        val info = MediaCodec.BufferInfo()
        var sent = 0
        var inputDone = false
        var track = -1
        while (true) {
            if (!inputDone) {
                val index = codec.dequeueInputBuffer(Aac.TIMEOUT_US)
                if (index >= 0) {
                    val buffer = codec.getInputBuffer(index)!!
                    buffer.clear()
                    val shorts = buffer.order(java.nio.ByteOrder.nativeOrder()).asShortBuffer()
                    val size = minOf(shorts.remaining(), pcm.size - sent)
                    shorts.put(pcm, sent, size)
                    val timeUs = sent * 1_000_000L / Aac.SAMPLE_RATE
                    sent += size
                    inputDone = sent >= pcm.size
                    val flags = if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                    codec.queueInputBuffer(index, 0, size * 2, timeUs, flags)
                }
            }
            val index = codec.dequeueOutputBuffer(info, Aac.TIMEOUT_US)
            if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                track = out.addTrack(codec.outputFormat)
                out.start()
            } else if (index >= 0) {
                val config = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                if (!config && info.size > 0) out.writeSampleData(track, codec.getOutputBuffer(index)!!, info)
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
        }
        out.stop()
    } finally {
        muxer?.release()
        codec.release()
    }
}

@Composable
internal actual fun rememberMicAccess(): MicAccess {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { waiting?.invoke(it) }
    val current by rememberUpdatedState(context)
    return remember(launcher) {
        object : MicAccess {
            override fun granted() =
                current.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

            override fun request(done: (Boolean) -> Unit) {
                waiting = done
                launcher.launch(Manifest.permission.RECORD_AUDIO)
            }

            override fun openSettings() {
                val uri = Uri.fromParts("package", current.packageName, null)
                current.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
            }
        }
    }
}
