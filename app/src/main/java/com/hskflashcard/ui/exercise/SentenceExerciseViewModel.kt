package com.hskflashcard.ui.exercise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.SentenceExercise
import com.hskflashcard.data.repository.CourseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SentenceExerciseViewModel(
    private val lessonId: String,
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
    private val shuffler: (List<TokenChip>) -> List<TokenChip> = { it.shuffled() },
) : ViewModel() {

    private var lessonExerciseIds: Set<String> = emptySet()

    private val _uiState = MutableStateFlow(
        SentenceExerciseUiState(
            lessonId = lessonId,
            ttsStatus = ttsSpeaker.status.value,
        ),
    )
    val uiState: StateFlow<SentenceExerciseUiState> = _uiState.asStateFlow()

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

                val exercises = lesson.sentenceExercises
                lessonExerciseIds = exercises.map { it.id }.toSet()

                val initialCompleted = courseRepository.progress.first()
                    .completedExerciseIds
                    .intersect(lessonExerciseIds)

                val startIndex = exercises.indexOfFirst { it.id !in initialCompleted }
                    .takeIf { it >= 0 } ?: 0

                val initialBank = exercises.getOrNull(startIndex)
                    ?.let { buildShuffledTokens(it.correctTokens) }
                    .orEmpty()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        lessonId = lesson.id,
                        lessonNumber = lesson.lessonNumber,
                        lessonTitleHanzi = lesson.titleHanzi,
                        exercises = exercises,
                        currentIndex = startIndex,
                        selectedTokens = emptyList(),
                        bankTokens = initialBank,
                        checkState = ExerciseCheckState.IDLE,
                        completedExerciseIdsInLesson = initialCompleted,
                        isSessionCompleted = exercises.isEmpty(),
                        errorMessage = null,
                    )
                }

                courseRepository.progress.collect { progress ->
                    val completedInLesson = progress.completedExerciseIds.intersect(lessonExerciseIds)
                    _uiState.update { state ->
                        state.copy(completedExerciseIdsInLesson = completedInLesson)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Không thể tải bài tập ghép câu.",
                    )
                }
            }
        }
    }

    private fun buildOrderedTokens(correctTokens: List<String>): List<TokenChip> =
        correctTokens.mapIndexed { index, text -> TokenChip(uid = index, text = text) }

    private fun buildShuffledTokens(correctTokens: List<String>): List<TokenChip> {
        val ordered = buildOrderedTokens(correctTokens)
        if (ordered.size <= 1 || correctTokens.distinct().size <= 1) {
            return ordered
        }

        repeat(MAX_SHUFFLE_ATTEMPTS) {
            val candidate = shuffler(ordered)
            if (candidate.map { it.text } != correctTokens) {
                return candidate
            }
        }

        // Guaranteed non-identity permutation when at least two distinct tokens exist.
        return ordered.drop(1) + ordered.first()
    }

    fun selectToken(chip: TokenChip) {
        _uiState.update { state ->
            if (state.checkState == ExerciseCheckState.CORRECT ||
                state.checkState == ExerciseCheckState.ANSWER_REVEALED
            ) {
                return@update state
            }
            if (state.bankTokens.none { it.uid == chip.uid }) {
                return@update state
            }

            state.copy(
                bankTokens = state.bankTokens.filterNot { it.uid == chip.uid },
                selectedTokens = state.selectedTokens + chip,
                checkState = ExerciseCheckState.IDLE,
            )
        }
    }

    fun deselectToken(chip: TokenChip) {
        _uiState.update { state ->
            if (state.checkState == ExerciseCheckState.CORRECT ||
                state.checkState == ExerciseCheckState.ANSWER_REVEALED
            ) {
                return@update state
            }
            if (state.selectedTokens.none { it.uid == chip.uid }) {
                return@update state
            }

            state.copy(
                selectedTokens = state.selectedTokens.filterNot { it.uid == chip.uid },
                bankTokens = state.bankTokens + chip,
                checkState = ExerciseCheckState.IDLE,
            )
        }
    }

    fun checkAnswer() {
        val state = _uiState.value
        val exercise = state.currentExercise ?: return
        if (!state.canCheck) return

        val isCorrect = state.selectedTokens.map { it.text } == exercise.correctTokens
        if (isCorrect) {
            _uiState.update { it.copy(checkState = ExerciseCheckState.CORRECT) }
            ttsSpeaker.speakNormal(exercise.correctSentence)
            viewModelScope.launch {
                courseRepository.markExerciseCompleted(exercise.id)
                courseRepository.recordStudyActivity()
            }
        } else {
            _uiState.update { it.copy(checkState = ExerciseCheckState.INCORRECT) }
        }
    }

    fun retryCurrentExercise() {
        val exercise = _uiState.value.currentExercise ?: return
        ttsSpeaker.stop()
        _uiState.update { state ->
            state.copy(
                selectedTokens = emptyList(),
                bankTokens = buildShuffledTokens(exercise.correctTokens),
                checkState = ExerciseCheckState.IDLE,
            )
        }
    }

    fun revealAnswer() {
        val exercise = _uiState.value.currentExercise ?: return
        _uiState.update { state ->
            state.copy(
                selectedTokens = buildOrderedTokens(exercise.correctTokens),
                bankTokens = emptyList(),
                checkState = ExerciseCheckState.ANSWER_REVEALED,
            )
        }
        ttsSpeaker.speakNormal(exercise.correctSentence)
    }

    fun nextExercise() {
        val state = _uiState.value
        if (state.exercises.isEmpty()) return

        ttsSpeaker.stop()
        val nextIndex = state.currentIndex + 1
        if (nextIndex >= state.exercises.size) {
            _uiState.update { it.copy(isSessionCompleted = true) }
            return
        }

        val nextExercise: SentenceExercise = state.exercises[nextIndex]
        _uiState.update {
            it.copy(
                currentIndex = nextIndex,
                selectedTokens = emptyList(),
                bankTokens = buildShuffledTokens(nextExercise.correctTokens),
                checkState = ExerciseCheckState.IDLE,
            )
        }
    }

    fun restartSession() {
        val exercises = _uiState.value.exercises
        ttsSpeaker.stop()
        if (exercises.isEmpty()) {
            _uiState.update { it.copy(isSessionCompleted = true) }
            return
        }

        _uiState.update { state ->
            state.copy(
                currentIndex = 0,
                selectedTokens = emptyList(),
                bankTokens = buildShuffledTokens(exercises.first().correctTokens),
                checkState = ExerciseCheckState.IDLE,
                isSessionCompleted = false,
            )
        }
    }

    fun speakCorrectSentence() {
        _uiState.value.currentExercise?.let { ttsSpeaker.speakNormal(it.correctSentence) }
    }

    fun speakCorrectSentenceSlow() {
        _uiState.value.currentExercise?.let { ttsSpeaker.speakSlow(it.correctSentence) }
    }

    fun stopAudio() {
        ttsSpeaker.stop()
    }

    override fun onCleared() {
        ttsSpeaker.stop()
        super.onCleared()
    }

    companion object {
        const val MAX_SHUFFLE_ATTEMPTS = 10
    }
}
