package com.hskflashcard.ui.quiz

import com.hskflashcard.data.model.VocabWord

sealed interface QuizScope {
    val scopeId: String

    data class Lesson(val lessonId: String) : QuizScope {
        override val scopeId: String get() = lessonId
    }

    data object Starred : QuizScope {
        override val scopeId: String get() = STARRED_SCOPE_ID
    }

    companion object {
        const val STARRED_SCOPE_ID = "starred"
    }
}

enum class QuizMode(val chipLabel: String) {
    LISTEN_TO_VI("Nghe → Việt"),
    HANZI_TO_VI("Hán → Việt"),
    VI_TO_HANZI("Việt → Hán"),
}

fun quizBestScoreKey(scope: QuizScope, mode: QuizMode): String =
    "${scope.scopeId}:${mode.name}"

data class QuizOption(
    val word: VocabWord,
    val isCorrect: Boolean,
)

data class QuizQuestion(
    val targetWord: VocabWord,
    val mode: QuizMode,
    val options: List<QuizOption>,
)

data class QuizWrongAnswer(
    val question: QuizQuestion,
    val selectedOption: QuizOption,
)
