package com.hskflashcard.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Android [TextToSpeech] wrapper configured for Simplified Chinese (zh-CN).
 * Always holds [Context.getApplicationContext] to avoid leaking Activity references.
 */
class ChineseTtsHelper(context: Context) : TtsSpeaker {

    private val appContext: Context = context.applicationContext
    private val lock = Any()
    private val utteranceCounter = AtomicLong(0L)

    private var textToSpeech: TextToSpeech? = null
    private var isReleased: Boolean = false

    private val _status = MutableStateFlow(TtsStatus.INITIALIZING)
    override val status: StateFlow<TtsStatus> = _status.asStateFlow()

    init {
        try {
            val engine = TextToSpeech(appContext) { initStatus ->
                onTtsInitialized(initStatus)
            }
            synchronized(lock) {
                if (isReleased) {
                    engine.shutdown()
                } else {
                    textToSpeech = engine
                }
            }
        } catch (_: Throwable) {
            _status.value = TtsStatus.ERROR
        }
    }

    private fun onTtsInitialized(initStatus: Int) {
        synchronized(lock) {
            val engine = textToSpeech
            if (isReleased || engine == null) {
                engine?.shutdown()
                textToSpeech = null
                return
            }

            if (initStatus != TextToSpeech.SUCCESS) {
                _status.value = TtsStatus.ERROR
                return
            }

            val langResult = engine.setLanguage(Locale.SIMPLIFIED_CHINESE)
            _status.value = when {
                langResult == TextToSpeech.LANG_MISSING_DATA -> TtsStatus.MISSING_DATA
                langResult == TextToSpeech.LANG_NOT_SUPPORTED -> TtsStatus.NOT_SUPPORTED
                langResult >= 0 -> TtsStatus.READY
                else -> TtsStatus.ERROR
            }
        }
    }

    override fun speakNormal(text: String) {
        speak(text, TtsSpeaker.NORMAL_SPEECH_RATE)
    }

    override fun speakSlow(text: String) {
        speak(text, TtsSpeaker.SLOW_SPEECH_RATE)
    }

    private fun speak(text: String, speechRate: Float) {
        val cleanText = sanitizeTtsText(text)
        if (cleanText.isEmpty()) return

        synchronized(lock) {
            val engine = textToSpeech ?: return
            if (isReleased || _status.value != TtsStatus.READY) return

            // Always reset speech rate before every utterance because users alternate normal/slow.
            engine.setSpeechRate(speechRate)
            engine.speak(
                cleanText,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "hsk_${utteranceCounter.incrementAndGet()}",
            )
        }
    }

    override fun stop() {
        synchronized(lock) {
            if (!isReleased) {
                textToSpeech?.stop()
            }
        }
    }

    override fun release() {
        synchronized(lock) {
            if (isReleased) return
            isReleased = true
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            textToSpeech = null
        }
    }

    companion object {
        private val WHITESPACE_RUN_REGEX = Regex("\\s+")
        private val SPACE_BETWEEN_CJK_REGEX =
            Regex("(?<=[\\p{IsHan}，。？！、：；])\\s+(?=[\\p{IsHan}，。？！、：；])")

        /**
         * Trims excess whitespace and removes artificial spaces between Chinese characters
         * or Chinese punctuation while preserving punctuation marks for natural pauses.
         */
        fun sanitizeTtsText(rawText: String): String {
            val collapsed = rawText.trim().replace(WHITESPACE_RUN_REGEX, " ")
            if (collapsed.isEmpty()) return ""
            return collapsed.replace(SPACE_BETWEEN_CJK_REGEX, "")
        }
    }
}
