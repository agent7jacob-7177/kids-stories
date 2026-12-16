@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
@file:Suppress("MatchingDeclarationName")

package com.code7.kidsstories.narration

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.useContents
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeSpokenAudio
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesisVoiceQualityEnhanced
import platform.AVFAudio.AVSpeechSynthesisVoiceQualityPremium
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechUtteranceDefaultSpeechRate
import platform.AVFAudio.setActive
import platform.Foundation.NSError
import platform.Foundation.NSRange
import platform.darwin.NSObject

/** Prototype `u.rate = 0.9 * rate` on iOS's scale, where the default rate (0.5) is a normal speed. */
internal object IosVoice {
    const val IOS_BASE_RATE = 0.9f
    const val IOS_PITCH = 1.1f
    const val MIN_RATE = 0.05f
    const val ENGLISH = "en-US"
}

/**
 * Silent mode mutes everything unless the shared audio session plays back. Set once, before the first utterance:
 * category playback, mode spoken audio.
 */
private val audioSessionReady: Boolean by lazy {
    memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        val session = AVAudioSession.sharedInstance()
        val categoryOk =
            session.setCategory(
                AVAudioSessionCategoryPlayback,
                AVAudioSessionModeSpokenAudio,
                0u,
                error.ptr,
            )
        val activeOk = session.setActive(true, error.ptr)
        categoryOk && activeOk
    }
}

/** An installed en-US voice, "premium" over "enhanced" over the default one; null when no English voice exists. */
private fun bestEnglishVoice(): AVSpeechSynthesisVoice? {
    val english = AVSpeechSynthesisVoice.speechVoices().filterIsInstance<AVSpeechSynthesisVoice>()
    val usUs = english.filter { it.language == IosVoice.ENGLISH }
    return usUs.firstOrNull { it.quality == AVSpeechSynthesisVoiceQualityPremium }
        ?: usUs.firstOrNull { it.quality == AVSpeechSynthesisVoiceQualityEnhanced }
        ?: AVSpeechSynthesisVoice.voiceWithLanguage(IosVoice.ENGLISH)
        ?: english.firstOrNull { it.language.startsWith("en") }
}

/** Reports the synthesizer's callbacks for the utterance [current] points at. */
private class SpeechDelegate :
    NSObject(),
    AVSpeechSynthesizerDelegateProtocol {
    var listener: VoiceListener? = null
    var current: AVSpeechUtterance? = null

    override fun speechSynthesizer(
        synthesizer: AVSpeechSynthesizer,
        willSpeakRangeOfSpeechString: CValue<NSRange>,
        utterance: AVSpeechUtterance,
    ) {
        if (utterance === current) willSpeakRangeOfSpeechString.useContents { listener?.onRange(location.toInt()) }
    }

    @ObjCSignatureOverride
    override fun speechSynthesizer(
        synthesizer: AVSpeechSynthesizer,
        didFinishSpeechUtterance: AVSpeechUtterance,
    ) {
        if (didFinishSpeechUtterance === current) listener?.onEnd()
    }

    @ObjCSignatureOverride
    override fun speechSynthesizer(
        synthesizer: AVSpeechSynthesizer,
        didCancelSpeechUtterance: AVSpeechUtterance,
    ) {
        if (didCancelSpeechUtterance === current) listener?.onEnd()
    }
}

private class IosVoiceEngine(
    private val voice: AVSpeechSynthesisVoice,
) : VoiceEngine {
    // The synthesizer holds its delegate weakly, so this class keeps it.
    private val delegate = SpeechDelegate()
    private val synthesizer = AVSpeechSynthesizer().also { it.delegate = delegate }

    override fun speak(
        text: String,
        rate: Float,
        listener: VoiceListener,
    ): Boolean {
        val utterance = AVSpeechUtterance(string = text)
        utterance.voice = voice
        utterance.rate =
            (AVSpeechUtteranceDefaultSpeechRate * IosVoice.IOS_BASE_RATE * rate).coerceAtLeast(IosVoice.MIN_RATE)
        utterance.pitchMultiplier = IosVoice.IOS_PITCH
        if (synthesizer.speaking) synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        delegate.listener = listener
        delegate.current = utterance
        synthesizer.speakUtterance(utterance)
        return true
    }

    override fun stop() {
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
    }
}

actual fun platformNarrator(): Narrator {
    // If the session cannot be set the voice still works; silent mode may then mute it.
    audioSessionReady
    val engine = bestEnglishVoice()?.let { IosVoiceEngine(it) }
    return EngineNarrator(engine = { engine })
}
