package com.code7.kidsstories.narration

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.code7.kidsstories.platform.AppContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Prototype voice `u.rate = 0.9 * rate; u.pitch = 1.1`. Android's 1.0 is the engine's normal speed. */
internal object AndroidVoice {
    const val US_LOCALE_BONUS = 1000
    const val INIT_TIMEOUT_MS = 4000L
    const val ANDROID_BASE_RATE = 0.9f
    const val ANDROID_PITCH = 1.1f
}

/** Creates a `TextToSpeech` and reports its init status (`TextToSpeech.SUCCESS` or `ERROR`) to [onInit]. */
internal fun interface TtsFactory {
    fun create(
        context: Context,
        onInit: (status: Int) -> Unit,
    ): TextToSpeech?
}

/**
 * Android voice: `TextToSpeech`, with word callbacks from `UtteranceProgressListener.onRangeStart`. If the engine
 * fails to start, or has no English voice (Fire tablets may have neither), the timer narrator takes over.
 */
internal class AndroidNarrator(
    context: Context?,
    factory: TtsFactory = TtsFactory { c, onInit -> TextToSpeech(c, onInit) },
    fallback: Narrator = TimerNarrator(),
) : Narrator by EngineNarrator(engine = AndroidTtsEngineLoader(context, factory)::await, fallback = fallback)

/** Starts the engine once, at creation, and hands it out when ready. */
internal class AndroidTtsEngineLoader(
    context: Context?,
    factory: TtsFactory,
) {
    private val ready = CompletableDeferred<VoiceEngine?>()
    private var tts: TextToSpeech? = null

    init {
        if (context == null) {
            ready.complete(null)
        } else {
            val created =
                try {
                    factory.create(context) { status -> onInit(status) }
                } catch (_: RuntimeException) {
                    null
                }
            tts = created
            if (created == null) ready.complete(null)
        }
    }

    private fun onInit(status: Int) {
        val engine = tts
        ready.complete(if (status == TextToSpeech.SUCCESS && engine != null) AndroidTtsEngine.create(engine) else null)
    }

    suspend fun await(): VoiceEngine? = withTimeoutOrNull(AndroidVoice.INIT_TIMEOUT_MS) { ready.await() }
}

private class AndroidTtsEngine(
    private val tts: TextToSpeech,
) : VoiceEngine {
    private var listener: VoiceListener? = null
    private var utteranceCount = 0
    private var currentId = ""

    init {
        tts.setPitch(AndroidVoice.ANDROID_PITCH)
        tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) = finish(utteranceId)

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = finish(utteranceId)

                override fun onStop(
                    utteranceId: String?,
                    interrupted: Boolean,
                ) = finish(utteranceId)

                override fun onRangeStart(
                    utteranceId: String?,
                    start: Int,
                    end: Int,
                    frame: Int,
                ) {
                    if (utteranceId == currentId) listener?.onRange(start)
                }
            },
        )
    }

    private fun finish(utteranceId: String?) {
        if (utteranceId == currentId) listener?.onEnd()
    }

    override fun speak(
        text: String,
        rate: Float,
        listener: VoiceListener,
    ): Boolean {
        this.listener = listener
        currentId = "line-${utteranceCount++}"
        tts.setSpeechRate(AndroidVoice.ANDROID_BASE_RATE * rate)
        return tts.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), currentId) == TextToSpeech.SUCCESS
    }

    override fun stop() {
        tts.stop()
    }

    companion object {
        /** An engine ready to speak English, or null when no English voice is installed. */
        fun create(tts: TextToSpeech): VoiceEngine? {
            val usable =
                try {
                    tts.setLanguage(Locale.US) >= TextToSpeech.LANG_AVAILABLE ||
                        tts.setLanguage(Locale.ENGLISH) >= TextToSpeech.LANG_AVAILABLE
                } catch (_: RuntimeException) {
                    false
                }
            if (!usable) {
                tts.shutdown()
                return null
            }
            // Prefer an offline voice: it works without a network and reports word ranges.
            val best =
                runCatching {
                    tts.voices
                        ?.filter { it.locale.language == "en" && !it.isNetworkConnectionRequired }
                        ?.maxByOrNull { (if (it.locale == Locale.US) AndroidVoice.US_LOCALE_BONUS else 0) + it.quality }
                }.getOrNull()
            if (best != null) tts.voice = best
            return AndroidTtsEngine(tts)
        }
    }
}

actual fun platformNarrator(): Narrator =
    AndroidNarrator(
        try {
            AppContext.app
        } catch (_: UninitializedPropertyAccessException) {
            null
        },
    )
