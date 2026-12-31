package com.hskflashcard.ui.flashcard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.repository.CourseRepository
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

    private val _uiState = MutableStateFlow(
        FlashcardUiState(
            lessonId = (deckSource as? FlashcardDeckSource.Lesson)?.lessonId.orEmpty(),
            isStarredDeck = deckSource is FlashcardDeckSource.Starred,
            ttsStatus = ttsSpeaker.status.value,
        ),
    )
    val uiState: StateFlow<FlashcardUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        loadDeck()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun loadDeck() {
        viewModelScope.launch {
            try {
                when (deckSource) {
                    is FlashcardDeckSource.Lesson -> loadLessonDeck(deckSource.lessonId)
                    FlashcardDeckSource.Starred -> loadStarredDeck()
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

        val initialProgress = courseRepository.progress.first()
        latestLearnedIds = initialProgress.learnedVocabIds
        latestStarredIds = initialProgress.starredVocabIds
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
                lessonId = lesson.id,
                lessonNumber = lesson.lessonNumber,
                lessonTitleHanzi = lesson.titleHanzi,
                isStarredDeck = false,
                studyMode = initialMode,
                queue = initialQueue,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = initialQueue.size,
                learnedCountInLesson = learnedInLesson,
                totalWordsInLesson = allLessonWords.size,
                starredVocabIds = latestStarredIds,
                starredCountInCourse = latestStarredIds.size,
                isSessionCompleted = initialQueue.isEmpty(),
                errorMessage = null,
            )
        }

        observeProgressUpdates()
    }

    private suspend fun loadStarredDeck() {
        val course = courseRepository.getCourseData()
        allCourseWords = course.lessons
            .sortedBy { it.lessonNumber }
            .flatMap { it.vocabularies }
        allCourseVocabIds = allCourseWords.map { it.id }.toSet()

        val initialProgress = courseRepository.progress.first()
        latestLearnedIds = initialProgress.learnedVocabIds
        latestStarredIds = initialProgress.starredVocabIds

        val starredWords = allCourseWords.filter { it.id in latestStarredIds }
        activeDeckVocabIds = starredWords.map { it.id }.toSet()
        val learnedInDeck = activeDeckVocabIds.count { it in latestLearnedIds }
        val starredCount = allCourseVocabIds.count { it in latestStarredIds }

        _uiState.update {
            it.copy(
                isLoading = false,
                isStarredDeck = true,
                studyMode = FlashcardStudyMode.REVIEW_ALL,
                queue = starredWords,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = starredWords.size,
                learnedCountInLesson = learnedInDeck,
                totalWordsInLesson = starredWords.size,
                starredVocabIds = latestStarredIds,
                starredCountInCourse = starredCount,
                isSessionCompleted = starredWords.isEmpty(),
                errorMessage = null,
            )
        }

        observeProgressUpdates()
    }

    // Keep mastery and bookmark state fresh without disrupting the active card queue mid-session.
    private suspend fun observeProgressUpdates() {
        courseRepository.progress.collect { progress ->
            latestLearnedIds = progress.learnedVocabIds
            latestStarredIds = progress.starredVocabIds
            val updatedLearnedCount = activeDeckVocabIds.count { it in latestLearnedIds }
            val updatedStarredCount = if (deckSource is FlashcardDeckSource.Starred) {
                allCourseVocabIds.count { it in latestStarredIds }
            } else {
                latestStarredIds.size
            }
            _uiState.update { state ->
                state.copy(
                    learnedCountInLesson = updatedLearnedCount,
                    starredVocabIds = latestStarredIds,
                    starredCountInCourse = updatedStarredCount,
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

    fun onNotRemembered() {
        val currentQueue = _uiState.value.queue
        if (currentQueue.isEmpty()) return

        ttsSpeaker.stop()
        val reordered = if (currentQueue.size == 1) {
            currentQueue
        } else {
            currentQueue.drop(1) + currentQueue.first()
        }

        _uiState.update { state ->
            state.copy(
                queue = reordered,
                isFlipped = false,
            )
        }
    }

    fun onLearned() {
        val currentCard = _uiState.value.currentCard ?: return

        ttsSpeaker.stop()
        _uiState.update { state ->
            val remaining = state.queue.drop(1)
            state.copy(
                queue = remaining,
                isFlipped = false,
                sessionCompletedCount = state.sessionCompletedCount + 1,
                isSessionCompleted = remaining.isEmpty(),
            )
        }

        viewModelScope.launch {
            courseRepository.markVocabLearned(currentCard.id)
        }
    }

    fun startReviewAll() {
        ttsSpeaker.stop()
        if (deckSource is FlashcardDeckSource.Starred) {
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
                    isSessionCompleted = refreshed.isEmpty(),
                )
            }
            return
        }

        _uiState.update { state ->
            state.copy(
                studyMode = FlashcardStudyMode.REVIEW_ALL,
                queue = allLessonWords,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = allLessonWords.size,
                isSessionCompleted = allLessonWords.isEmpty(),
            )
        }
    }

    fun startUnlearnedSession() {
        if (deckSource is FlashcardDeckSource.Starred) {
            startReviewAll()
            return
        }

        val unlearned = allLessonWords.filter { it.id !in latestLearnedIds }
        if (unlearned.isEmpty()) {
            startReviewAll()
            return
        }

        ttsSpeaker.stop()
        _uiState.update { state ->
            state.copy(
                studyMode = FlashcardStudyMode.UNLEARNED_ONLY,
                queue = unlearned,
                isFlipped = false,
                sessionCompletedCount = 0,
                sessionTotalCount = unlearned.size,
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
}
