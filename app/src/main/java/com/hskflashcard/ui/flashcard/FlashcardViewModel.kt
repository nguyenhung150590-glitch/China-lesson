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
    private val lessonId: String,
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
) : ViewModel() {

    private var allLessonWords: List<VocabWord> = emptyList()
    private var lessonVocabIds: Set<String> = emptySet()
    private var latestLearnedIds: Set<String> = emptySet()

    private val _uiState = MutableStateFlow(
        FlashcardUiState(
            lessonId = lessonId,
            ttsStatus = ttsSpeaker.status.value,
        ),
    )
    val uiState: StateFlow<FlashcardUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        loadLesson()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun loadLesson() {
        viewModelScope.launch {
            try {
                val lesson = courseRepository.getLessonById(lessonId)
                if (lesson == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isNotFound = true,
                        )
                    }
                    return@launch
                }

                allLessonWords = lesson.vocabularies
                lessonVocabIds = allLessonWords.map { it.id }.toSet()

                val initialProgress = courseRepository.progress.first()
                latestLearnedIds = initialProgress.learnedVocabIds
                val learnedInLesson = lessonVocabIds.count { it in latestLearnedIds }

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
                        studyMode = initialMode,
                        queue = initialQueue,
                        isFlipped = false,
                        sessionCompletedCount = 0,
                        sessionTotalCount = initialQueue.size,
                        learnedCountInLesson = learnedInLesson,
                        totalWordsInLesson = allLessonWords.size,
                        isSessionCompleted = initialQueue.isEmpty(),
                        errorMessage = null,
                    )
                }

                // Keep lesson mastery counts fresh without shuffling/interrupting the active session queue.
                courseRepository.progress.collect { progress ->
                    latestLearnedIds = progress.learnedVocabIds
                    val updatedLearnedCount = lessonVocabIds.count { it in latestLearnedIds }
                    _uiState.update { state ->
                        state.copy(learnedCountInLesson = updatedLearnedCount)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Không thể tải từ vựng của bài học.",
                    )
                }
            }
        }
    }

    fun toggleFlip() {
        _uiState.update { state ->
            if (state.currentCard == null) state else state.copy(isFlipped = !state.isFlipped)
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
