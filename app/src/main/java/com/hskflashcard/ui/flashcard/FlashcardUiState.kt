package com.hskflashcard.ui.flashcard

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.domain.srs.SrsScheduler

sealed interface FlashcardDeckSource {
    data class Lesson(val lessonId: String) : FlashcardDeckSource

    data object Starred : FlashcardDeckSource

    data object Due : FlashcardDeckSource
}

enum class FlashcardStudyMode {
    UNLEARNED_ONLY,
    REVIEW_ALL,
}

data class FlashcardUiState(
    val isLoading: Boolean = true,
    val deckSource: FlashcardDeckSource = FlashcardDeckSource.Lesson(""),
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
    val starredVocabIds: Set<String> = emptySet(),
    val starredCountInCourse: Int = 0,
    val srsStates: Map<String, SrsCardState> = emptyMap(),
    val dueCountInCourse: Int = 0,
    val isSessionCompleted: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val writingStylusOnly: Boolean = false,
    val writingBrushMode: WritingBrushMode = WritingBrushMode.CALLIGRAPHY,
    val cardPresentationToken: Int = 0,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
) {
    val isStarredDeck: Boolean
        get() = deckSource is FlashcardDeckSource.Starred

    val isDueDeck: Boolean
        get() = deckSource is FlashcardDeckSource.Due

    val currentCard: VocabWord?
        get() = queue.firstOrNull()

    val remainingCount: Int
        get() = queue.size

    val hasUnlearnedWords: Boolean
        get() = learnedCountInLesson < totalWordsInLesson

    val isCurrentCardStarred: Boolean
        get() = currentCard?.id?.let { it in starredVocabIds } == true

    val currentCardSrsState: SrsCardState?
        get() = currentCard?.id?.let { srsStates[it] }

    fun previewLabelFor(rating: SrsRating): String =
        SrsScheduler.previewLabel(currentCardSrsState, rating)
}
