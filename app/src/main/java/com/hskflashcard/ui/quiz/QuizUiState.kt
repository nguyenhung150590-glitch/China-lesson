package com.hskflashcard.ui.quiz

import com.hskflashcard.audio.TtsStatus

data class QuizUiState(
    val isLoading: Boolean = true,
    val scope: QuizScope = QuizScope.Starred,
    val lessonNumber: Int = 0,
    val lessonTitleHanzi: String = "",
    val mode: QuizMode = QuizMode.LISTEN_TO_VI,
    val questions: List<QuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionWordId: String? = null,
    val score: Int = 0,
    val wrongAnswers: List<QuizWrongAnswer> = emptyList(),
    val previousBestScore: Int? = null,
    val currentBestScore: Int? = null,
    val isNewBestScore: Boolean = false,
    val isCompleted: Boolean = false,
    val insufficientWordsCount: Int? = null,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
) {
    val currentQuestion: QuizQuestion?
        get() = questions.getOrNull(currentIndex)

    val totalQuestions: Int
        get() = questions.size

    val hasAnsweredCurrent: Boolean
        get() = selectedOptionWordId != null

    val isCurrentAnswerCorrect: Boolean
        get() {
            val question = currentQuestion ?: return false
            return selectedOptionWordId != null && selectedOptionWordId == question.targetWord.id
        }

    val isLastQuestion: Boolean
        get() = questions.isNotEmpty() && currentIndex >= questions.lastIndex

    val isInsufficientWords: Boolean
        get() = insufficientWordsCount != null
}
