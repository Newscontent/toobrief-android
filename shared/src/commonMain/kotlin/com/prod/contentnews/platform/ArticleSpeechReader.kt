package com.prod.contentnews.platform

import kotlinx.coroutines.flow.StateFlow

/**
 * On-device text-to-speech for reading article briefs aloud.
 */
interface ArticleSpeechReader {
    val isSpeaking: StateFlow<Boolean>

    fun speak(text: String, languageTag: String)

    fun stop()

    fun release()
}

expect fun createArticleSpeechReader(): ArticleSpeechReader

/** No-op reader for tests or platforms without TTS. */
class NoOpArticleSpeechReader : ArticleSpeechReader {
    private val _isSpeaking = kotlinx.coroutines.flow.MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking

    override fun speak(text: String, languageTag: String) = Unit

    override fun stop() = Unit

    override fun release() = Unit
}
