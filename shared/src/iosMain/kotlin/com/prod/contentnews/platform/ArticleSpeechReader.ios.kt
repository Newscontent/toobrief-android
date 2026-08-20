package com.prod.contentnews.platform

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.darwin.NSObject
import kotlinx.cinterop.ObjCSignatureOverride

actual fun createArticleSpeechReader(): ArticleSpeechReader = IosArticleSpeechReader()

private class IosArticleSpeechReader : ArticleSpeechReader {
    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val synthesizer = AVSpeechSynthesizer()
    private val delegate = SpeechDelegate { speaking ->
        _isSpeaking.value = speaking
    }

    init {
        synthesizer.delegate = delegate
    }

    override fun speak(text: String, languageTag: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        stop()
        val utterance = AVSpeechUtterance.speechUtteranceWithString(trimmed)
        utterance.rate = SPEECH_RATE
        utterance.pitchMultiplier = SPEECH_PITCH
        utterance.voice = AVSpeechSynthesisVoice.voiceWithLanguage(normalizeLanguageTag(languageTag))
            ?: AVSpeechSynthesisVoice.voiceWithLanguage("en-IN")
        _isSpeaking.value = true
        synthesizer.speakUtterance(utterance)
    }

    override fun stop() {
        if (synthesizer.speaking) {
            synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        }
        _isSpeaking.value = false
    }

    override fun release() {
        stop()
        synthesizer.delegate = null
    }

    private companion object {
        // AVSpeechUtterance default is ~0.5; slightly slower reads more naturally for news.
        const val SPEECH_RATE = 0.47f
        const val SPEECH_PITCH = 1.0f

        fun normalizeLanguageTag(languageTag: String): String {
            val tag = languageTag.trim().replace('_', '-')
            return when {
                tag.equals("en", ignoreCase = true) -> "en-IN"
                tag.equals("hi", ignoreCase = true) -> "hi-IN"
                tag.equals("mr", ignoreCase = true) -> "mr-IN"
                tag.contains('-') -> tag
                else -> "$tag-IN"
            }
        }
    }
}

private class SpeechDelegate(
    private val onSpeakingChanged: (Boolean) -> Unit,
) : NSObject(), AVSpeechSynthesizerDelegateProtocol {
    @ObjCSignatureOverride
    override fun speechSynthesizer(
        synthesizer: AVSpeechSynthesizer,
        didStartSpeechUtterance: AVSpeechUtterance,
    ) {
        onSpeakingChanged(true)
    }

    @ObjCSignatureOverride
    override fun speechSynthesizer(
        synthesizer: AVSpeechSynthesizer,
        didFinishSpeechUtterance: AVSpeechUtterance,
    ) {
        onSpeakingChanged(false)
    }

    @ObjCSignatureOverride
    override fun speechSynthesizer(
        synthesizer: AVSpeechSynthesizer,
        didCancelSpeechUtterance: AVSpeechUtterance,
    ) {
        onSpeakingChanged(false)
    }
}
