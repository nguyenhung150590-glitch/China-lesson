package com.hskflashcard.ui.flashcard

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.VocabWord

sealed interface FlashcardDeckSource {
    data class Lesson(val lessonId: String) : FlashcardDeckSource

    data object Starred : FlashcardDeckSource
}

enum class FlashcardStudyMode {
    UNLEARNED_ONLY,
    REVIEW_ALL,
}

data class FlashcardUiState(
    val isLoading: Boolean = true,
    val lessonId: String = "",
    val lessonNumber: Int = 0,
    val lessonTitleHanzi: String = "",
    val isStarredDeck: Boolean = false,
    val studyMode: FlashcardStudyMode = FlashcardStudyMode.UNLEARNED_ONLY,
    val queue: List<VocabWord> = emptyList(),
    val isFlipped: Boolean = false,
    val sessionCompletedCount: Int = 0,
    val sessionTotalCount: Int = 0,
    val learnedCountInLesson: Int = 0,
    val totalWordsInLesson: Int = 0,
    val starredVocabIds: Set<String> = emptySet(),
    val starredCountInCourse: Int = 0,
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

    val isCurrentCardStarred: Boolean
        get() = currentCard?.id?.let { it in starredVocabIds } == true
}
