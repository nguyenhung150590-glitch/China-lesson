package com.hskflashcard.ui.flashcard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.data.repository.CourseRepository
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FlashcardViewModel(
    private val deckSource: FlashcardDeckSource,
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
    private val todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
) : ViewModel() {

    constructor(
        lessonId: String,
        courseRepository: CourseRepository,
        ttsSpeaker: TtsSpeaker,
    ) : this(
        deckSource = FlashcardDeckSource.Lesson(lessonId),
        courseRepository = courseRepository,
        ttsSpeaker = ttsSpeaker,
    )

    private var allLessonWords: List<VocabWord> = emptyList()
    private var allCourseWords: List<VocabWord> = emptyList()
    private var allCourseVocabIds: Set<String> = emptySet()
    private var activeDeckVocabIds: Set<String> = emptySet()
    private var latestLearnedIds: Set<String> = emptySet()
    private var latestStarredIds: Set<String> = emptySet()
    private var latestSrsStates: Map<String, SrsCardState> = emptyMap()
    private val againCountByVocabId = mutableMapOf<String, Int>()

    private val _uiState = MutableStateFlow(
        FlashcardUiState(
            deckSource = deckSource,
            lessonId = (deckSource as? FlashcardDeckSource.Lesson)?.lessonId.orEmpty(),
            ttsStatus = ttsSpeaker.status.value,
        ),
    )
    val uiState: StateFlow<FlashcardUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        observeWritingPreferences()
        loadDeck()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun observeWritingPreferences() {
        viewModelScope.launch {
            courseRepository.writingStylusOnly.collect { stylusOnly ->
                _uiState.update { it.copy(writingStylusOnly = stylusOnly) }
            }
        }
        viewModelScope.launch {
            courseRepository.writingBrushMode.collect { brushMode ->
                _uiState.update { it.copy(writingBrushMode = brushMode) }
            }
        }
    }

    private fun loadDeck() {
        viewModelScope.launch {
            try {
                when (deckSource) {
                    is FlashcardDeckSource.Lesson -> loadLessonDeck(deckSource.lessonId)
                    FlashcardDeckSource.Starred -> loadStarredDeck()
                    FlashcardDeckSource.Due -> loadDueDeck()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Không thể tải từ vựng.",
                    )
                }
            }
        }
    }

    private suspend fun loadLessonDeck(lessonId: String) {
        val lesson = courseRepository.getLessonById(lessonId)
        if (lesson == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isNotFound = true,
                )
            }
            return
        }

        allLessonWords = lesson.vocabularies
        activeDeckVocabIds = allLessonWords.map { it.id }.toSet()
        againCountByVocabId.clear()

        val initialProgress = courseRepository.progress.first()
        latestLearnedIds = initialProgress.learnedVocabIds
        latestStarredIds = initialProgress.starredVocabIds
        latestSrsStates = initialProgress.srsStates
        val learnedInLesson = activeDeckVocabIds.count { it in latestLearnedIds }

        val unlearned = allLessonWords.filter { it.id !in latestLearnedIds }
        val initialMode = if (unlearned.isNotEmpty()) {
            FlashcardStudyMode.UNLEARNED_ONLY
        } else {
            FlashcardStudyMode.REVIEW_ALL
        }
        val initialQueue = if (unlearned.isNotEmpty()) unlearned else allLessonWords

        _uiState.update {
            it.copy(
                isLoading = false,
                deckSource = deckSource,
                lessonId = lesson.id,
                lessonNumber = lesson.lessonNumber,
                lessonTitleHanzi = lesson.titleHanzi,
                studyMode = initialMode,
                queue = initialQueue,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = initialQueue.size,
                learnedCountInLesson = learnedInLesson,
                totalWordsInLesson = allLessonWords.size,
                starredVocabIds = latestStarredIds,
                starredCountInCourse = latestStarredIds.size,
                srsStates = latestSrsStates,
                isSessionCompleted = initialQueue.isEmpty(),
                errorMessage = null,
            )
        }

        observeProgressUpdates()
    }

    private suspend fun loadStarredDeck() {
        val courses = courseRepository.getAllAvailableCourses()
        allCourseWords = courses.flatMap { course ->
            course.lessons
                .sortedBy { it.lessonNumber }
                .flatMap { it.vocabularies }
        }
        allCourseVocabIds = allCourseWords.map { it.id }.toSet()
        againCountByVocabId.clear()

        val initialProgress = courseRepository.progress.first()
        latestLearnedIds = initialProgress.learnedVocabIds
        latestStarredIds = initialProgress.starredVocabIds
        latestSrsStates = initialProgress.srsStates

        val starredWords = allCourseWords.filter { it.id in latestStarredIds }
        activeDeckVocabIds = starredWords.map { it.id }.toSet()
        val learnedInDeck = activeDeckVocabIds.count { it in latestLearnedIds }
        val starredCount = allCourseVocabIds.count { it in latestStarredIds }
        val dueCount = computeDueWords(todayEpochDayProvider()).size

        _uiState.update {
            it.copy(
                isLoading = false,
                deckSource = deckSource,
                studyMode = FlashcardStudyMode.REVIEW_ALL,
                queue = starredWords,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = starredWords.size,
                learnedCountInLesson = learnedInDeck,
                totalWordsInLesson = starredWords.size,
                starredVocabIds = latestStarredIds,
                starredCountInCourse = starredCount,
                srsStates = latestSrsStates,
                dueCountInCourse = dueCount,
                isSessionCompleted = starredWords.isEmpty(),
                errorMessage = null,
            )
        }

        observeProgressUpdates()
    }

    private suspend fun loadDueDeck() {
        val courses = courseRepository.getAllAvailableCourses()
        allCourseWords = courses.flatMap { course ->
            course.lessons
                .sortedBy { it.lessonNumber }
                .flatMap { it.vocabularies }
        }
        allCourseVocabIds = allCourseWords.map { it.id }.toSet()
        againCountByVocabId.clear()

        val initialProgress = courseRepository.progress.first()
        latestLearnedIds = initialProgress.learnedVocabIds
        latestStarredIds = initialProgress.starredVocabIds
        latestSrsStates = initialProgress.srsStates

        val dueWords = computeDueWords(todayEpochDayProvider())
        activeDeckVocabIds = dueWords.map { it.id }.toSet()
        val learnedInDeck = activeDeckVocabIds.count { it in latestLearnedIds }
        val starredCount = allCourseVocabIds.count { it in latestStarredIds }

        _uiState.update {
            it.copy(
                isLoading = false,
                deckSource = deckSource,
                studyMode = FlashcardStudyMode.REVIEW_ALL,
                queue = dueWords,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = dueWords.size,
                learnedCountInLesson = learnedInDeck,
                totalWordsInLesson = dueWords.size,
                starredVocabIds = latestStarredIds,
                starredCountInCourse = starredCount,
                srsStates = latestSrsStates,
                dueCountInCourse = dueWords.size,
                isSessionCompleted = dueWords.isEmpty(),
                errorMessage = null,
            )
        }

        observeProgressUpdates()
    }

    private fun computeDueWords(todayEpochDay: Long): List<VocabWord> =
        allCourseWords
            .mapNotNull { word ->
                val srs = latestSrsStates[word.id]
                if (srs != null && srs.nextReviewEpochDay <= todayEpochDay) {
                    word to srs.nextReviewEpochDay
                } else {
                    null
                }
            }
            .sortedBy { it.second }
            .map { it.first }

    // Keep mastery, bookmark, and SRS metadata fresh without disrupting the active card queue mid-session.
    private suspend fun observeProgressUpdates() {
        courseRepository.progress.collect { progress ->
            latestLearnedIds = progress.learnedVocabIds
            latestStarredIds = progress.starredVocabIds
            latestSrsStates = progress.srsStates
            val updatedLearnedCount = activeDeckVocabIds.count { it in latestLearnedIds }
            val updatedStarredCount = if (allCourseVocabIds.isNotEmpty()) {
                allCourseVocabIds.count { it in latestStarredIds }
            } else {
                latestStarredIds.size
            }
            val updatedDueCount = if (allCourseVocabIds.isNotEmpty()) {
                val today = todayEpochDayProvider()
                allCourseVocabIds.count { vocabId ->
                    val srs = latestSrsStates[vocabId]
                    srs != null && srs.nextReviewEpochDay <= today
                }
            } else {
                0
            }
            _uiState.update { state ->
                state.copy(
                    learnedCountInLesson = updatedLearnedCount,
                    starredVocabIds = latestStarredIds,
                    starredCountInCourse = updatedStarredCount,
                    srsStates = latestSrsStates,
                    dueCountInCourse = updatedDueCount,
                )
            }
        }
    }

    fun toggleFlip() {
        _uiState.update { state ->
            if (state.currentCard == null) state else state.copy(isFlipped = !state.isFlipped)
        }
    }

    fun toggleCurrentCardStar() {
        val currentCard = _uiState.value.currentCard ?: return
        viewModelScope.launch {
            courseRepository.toggleStarredVocab(currentCard.id)
        }
    }

    fun onRateCard(rating: SrsRating) {
        val currentQueue = _uiState.value.queue
        val currentCard = currentQueue.firstOrNull() ?: return

        ttsSpeaker.stop()
        val remaining = currentQueue.drop(1)

        if (rating == SrsRating.AGAIN) {
            val priorAgainCount = againCountByVocabId[currentCard.id] ?: 0
            if (priorAgainCount < MAX_AGAIN_REQUEUES_PER_CARD) {
                againCountByVocabId[currentCard.id] = priorAgainCount + 1
                val insertIndex = minOf(AGAIN_REINSERT_OFFSET, remaining.size)
                val updatedQueue = remaining.toMutableList().apply {
                    add(insertIndex, currentCard)
                }
                _uiState.update { state ->
                    state.copy(
                        queue = updatedQueue,
                        isFlipped = false,
                        cardPresentationToken = state.cardPresentationToken + 1,
                    )
                }
            } else {
                _uiState.update { state ->
                    state.copy(
                        queue = remaining,
                        isFlipped = false,
                        sessionCompletedCount = state.sessionCompletedCount + 1,
                        cardPresentationToken = state.cardPresentationToken + 1,
                        isSessionCompleted = remaining.isEmpty(),
                    )
                }
            }
        } else {
            _uiState.update { state ->
                state.copy(
                    queue = remaining,
                    isFlipped = false,
                    sessionCompletedCount = state.sessionCompletedCount + 1,
                    cardPresentationToken = state.cardPresentationToken + 1,
                    isSessionCompleted = remaining.isEmpty(),
                )
            }
        }

        viewModelScope.launch {
            courseRepository.recordSrsReview(currentCard.id, rating)
        }
    }

    fun setWritingStylusOnly(enabled: Boolean) {
        _uiState.update { it.copy(writingStylusOnly = enabled) }
        viewModelScope.launch {
            courseRepository.setWritingStylusOnly(enabled)
        }
    }

    fun toggleWritingBrushMode() {
        val nextMode = when (_uiState.value.writingBrushMode) {
            WritingBrushMode.CALLIGRAPHY -> WritingBrushMode.PEN
            WritingBrushMode.PEN -> WritingBrushMode.CALLIGRAPHY
        }
        _uiState.update { it.copy(writingBrushMode = nextMode) }
        viewModelScope.launch {
            courseRepository.setWritingBrushMode(nextMode)
        }
    }

    fun startReviewAll() {
        ttsSpeaker.stop()
        againCountByVocabId.clear()

        when (deckSource) {
            FlashcardDeckSource.Due -> {
                val refreshed = computeDueWords(todayEpochDayProvider())
                activeDeckVocabIds = refreshed.map { it.id }.toSet()
                _uiState.update { state ->
                    state.copy(
                        studyMode = FlashcardStudyMode.REVIEW_ALL,
                        queue = refreshed,
                        isFlipped = false,
                        sessionCompletedCount = 0,
                        sessionTotalCount = refreshed.size,
                        learnedCountInLesson = activeDeckVocabIds.count { it in latestLearnedIds },
                        totalWordsInLesson = refreshed.size,
                        dueCountInCourse = refreshed.size,
                        cardPresentationToken = state.cardPresentationToken + 1,
                        isSessionCompleted = refreshed.isEmpty(),
                    )
                }
            }

            FlashcardDeckSource.Starred -> {
                val refreshed = allCourseWords.filter { it.id in latestStarredIds }
                activeDeckVocabIds = refreshed.map { it.id }.toSet()
                _uiState.update { state ->
                    state.copy(
                        studyMode = FlashcardStudyMode.REVIEW_ALL,
                        queue = refreshed,
                        isFlipped = false,
                        sessionCompletedCount = 0,
                        sessionTotalCount = refreshed.size,
                        learnedCountInLesson = activeDeckVocabIds.count { it in latestLearnedIds },
                        totalWordsInLesson = refreshed.size,
                        cardPresentationToken = state.cardPresentationToken + 1,
                        isSessionCompleted = refreshed.isEmpty(),
                    )
                }
            }

            is FlashcardDeckSource.Lesson -> {
                _uiState.update { state ->
                    state.copy(
                        studyMode = FlashcardStudyMode.REVIEW_ALL,
                        queue = allLessonWords,
                        isFlipped = false,
                        sessionCompletedCount = 0,
                        sessionTotalCount = allLessonWords.size,
                        cardPresentationToken = state.cardPresentationToken + 1,
                        isSessionCompleted = allLessonWords.isEmpty(),
                    )
                }
            }
        }
    }

    fun startUnlearnedSession() {
        if (deckSource is FlashcardDeckSource.Starred || deckSource is FlashcardDeckSource.Due) {
            startReviewAll()
            return
        }

        val unlearned = allLessonWords.filter { it.id !in latestLearnedIds }
        if (unlearned.isEmpty()) {
            startReviewAll()
            return
        }

        ttsSpeaker.stop()
        againCountByVocabId.clear()
        _uiState.update { state ->
            state.copy(
                studyMode = FlashcardStudyMode.UNLEARNED_ONLY,
                queue = unlearned,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = unlearned.size,
                cardPresentationToken = state.cardPresentationToken + 1,
                isSessionCompleted = false,
            )
        }
    }

    fun speakCurrentWordNormal() {
        _uiState.value.currentCard?.let { ttsSpeaker.speakNormal(it.hanzi) }
    }

    fun speakCurrentWordSlow() {
        _uiState.value.currentCard?.let { ttsSpeaker.speakSlow(it.hanzi) }
    }

    fun speakCurrentExample() {
        _uiState.value.currentCard?.let { ttsSpeaker.speakNormal(it.exampleHanzi) }
    }

    fun stopAudio() {
        ttsSpeaker.stop()
    }

    override fun onCleared() {
        ttsSpeaker.stop()
        super.onCleared()
    }

    companion object {
        const val MAX_AGAIN_REQUEUES_PER_CARD = 3
        const val AGAIN_REINSERT_OFFSET = 3
    }
}
