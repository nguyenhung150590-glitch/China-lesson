package com.hskflashcard.ui.flashcard

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.VocabWord

enum class FlashcardStudyMode {
    UNLEARNED_ONLY,
    REVIEW_ALL,
}

data class FlashcardUiState(
    val isLoading: Boolean = true,
    val lessonId: String = "",
    val lessonNumber: Int = 0,
    val lessonTitleHanzi: String = "",
    val studyMode: FlashcardStudyMode = FlashcardStudyMode.UNLEARNED_ONLY,
    val queue: List<VocabWord> = emptyList(),
    val isFlipped: Boolean = false,
    val sessionCompletedCount: Int = 0,
    val sessionTotalCount: Int = 0,
    val learnedCountInLesson: Int = 0,
    val totalWordsInLesson: Int = 0,
    val isSessionCompleted: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
) {
    val currentCard: VocabWord?
        get() = queue.firstOrNull()

    val remainingCount: Int
        get() = queue.size

    val hasUnlearnedWords: Boolean
        get() = learnedCountInLesson < totalWordsInLesson
}
