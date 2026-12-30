package com.hskflashcard.audio

import kotlinx.coroutines.flow.StateFlow

enum class TtsStatus {
    INITIALIZING,
    READY,
    MISSING_DATA,
    NOT_SUPPORTED,
    ERROR,
}

interface TtsSpeaker {
    val status: StateFlow<TtsStatus>

    fun speakNormal(text: String)

    fun speakSlow(text: String)

    fun stop()

    fun release()

    companion object {
        const val NORMAL_SPEECH_RATE = 1.0f
        const val SLOW_SPEECH_RATE = 0.65f
    }
}
