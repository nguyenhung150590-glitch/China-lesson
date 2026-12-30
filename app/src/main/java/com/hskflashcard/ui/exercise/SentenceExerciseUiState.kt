package com.hskflashcard.ui.exercise

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.SentenceExercise

data class TokenChip(
    val uid: Int,
    val text: String,
)

enum class ExerciseCheckState {
    IDLE,
    CORRECT,
    INCORRECT,
    ANSWER_REVEALED,
}

data class SentenceExerciseUiState(
    val isLoading: Boolean = true,
    val lessonId: String = "",
    val lessonNumber: Int = 0,
    val lessonTitleHanzi: String = "",
    val exercises: List<SentenceExercise> = emptyList(),
    val currentIndex: Int = 0,
    val selectedTokens: List<TokenChip> = emptyList(),
    val bankTokens: List<TokenChip> = emptyList(),
    val checkState: ExerciseCheckState = ExerciseCheckState.IDLE,
    val completedExerciseIdsInLesson: Set<String> = emptySet(),
    val isSessionCompleted: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
) {
    val currentExercise: SentenceExercise?
        get() = exercises.getOrNull(currentIndex)

    val totalCount: Int
        get() = exercises.size

    val completedCountInLesson: Int
        get() = completedExerciseIdsInLesson.size

    val canCheck: Boolean
        get() = selectedTokens.isNotEmpty() &&
            checkState != ExerciseCheckState.CORRECT &&
            checkState != ExerciseCheckState.ANSWER_REVEALED

    val isLastExercise: Boolean
        get() = exercises.isNotEmpty() && currentIndex >= exercises.lastIndex
}
