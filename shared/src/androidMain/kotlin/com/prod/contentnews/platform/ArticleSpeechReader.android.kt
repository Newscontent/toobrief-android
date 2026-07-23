package com.prod.contentnews.platform

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

actual fun createArticleSpeechReader(): ArticleSpeechReader {
    val context = AndroidAppContext.application
        ?: return NoOpArticleSpeechReader()
    return AndroidArticleSpeechReader(context)
}

private class AndroidArticleSpeechReader(
    context: Context,
) : ArticleSpeechReader {
    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val ready = AtomicBoolean(false)
    private var pendingSpeak: Pair<String, String>? = null
    private var utteranceSeq = 0
    private var tts: TextToSpeech? = null

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            _isSpeaking.value = true
        }

        override fun onDone(utteranceId: String?) {
            _isSpeaking.value = false
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            _isSpeaking.value = false
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            _isSpeaking.value = false
        }
    }

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            if (status == TextToSpeech.SUCCESS && engine != null) {
                ready.set(true)
                engine.setSpeechRate(SPEECH_RATE)
                engine.setPitch(SPEECH_PITCH)
                engine.setOnUtteranceProgressListener(utteranceListener)
                pendingSpeak?.let { (text, tag) ->
                    pendingSpeak = null
                    speakNow(text, tag)
                }
            } else {
                ready.set(false)
                _isSpeaking.value = false
            }
        }
    }

    override fun speak(text: String, languageTag: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        if (!ready.get()) {
            pendingSpeak = trimmed to languageTag
            _isSpeaking.value = true
            return
        }
        speakNow(trimmed, languageTag)
    }

    private fun speakNow(text: String, languageTag: String) {
        val engine = tts ?: run {
            _isSpeaking.value = false
            return
        }
        val locale = localeForTag(languageTag)
        engine.language = locale
        preferHighQualityVoice(engine, locale)
        engine.setSpeechRate(SPEECH_RATE)
        engine.setPitch(SPEECH_PITCH)
        utteranceSeq += 1
        val utteranceId = "article-$utteranceSeq"
        val params = Bundle()
        _isSpeaking.value = true
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (result == TextToSpeech.ERROR) {
            _isSpeaking.value = false
        }
    }

    private fun preferHighQualityVoice(engine: TextToSpeech, locale: Locale) {
        val voices = runCatching { engine.voices }.getOrNull() ?: return
        val matching = voices.filter { voice ->
            !voice.isNetworkConnectionRequired &&
                voice.locale.language.equals(locale.language, ignoreCase = true)
        }
        val best = matching
            .sortedWith(
                compareByDescending<Voice> { it.quality }
                    .thenByDescending { it.locale.country.equals(locale.country, ignoreCase = true) },
            )
            .firstOrNull()
        if (best != null) {
            engine.voice = best
        }
    }

    override fun stop() {
        pendingSpeak = null
        if (ready.get()) {
            runCatching { tts?.stop() }
        }
        _isSpeaking.value = false
    }

    override fun release() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        ready.set(false)
    }

    private companion object {
        const val SPEECH_RATE = 0.92f
        const val SPEECH_PITCH = 1.0f

        fun localeForTag(languageTag: String): Locale {
            val normalized = languageTag.trim().replace('_', '-')
            return runCatching { Locale.forLanguageTag(normalized) }
                .getOrElse { Locale.ENGLISH }
                .takeIf { it.language.isNotBlank() }
                ?: Locale.ENGLISH
        }
    }
}
