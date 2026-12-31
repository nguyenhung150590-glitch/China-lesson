package com.hskflashcard.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.repository.CourseRepository
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class QuizViewModel(
    private val scope: QuizScope,
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
    private val random: Random = Random.Default,
    private val maxQuestions: Int = QuizGenerator.DEFAULT_MAX_QUESTIONS,
) : ViewModel() {

    private var lessonWords: List<VocabWord> = emptyList()
    private var allCourseWords: List<VocabWord> = emptyList()
    private var latestStarredIds: Set<String> = emptySet()
    private var latestQuizBestScores: Map<String, Int> = emptyMap()
    private var pendingAutoSpeakText: String? = null

    private val _uiState = MutableStateFlow(
        QuizUiState(
            scope = scope,
            ttsStatus = ttsSpeaker.status.value,
        ),
    )
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        loadQuizSource()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
                if (status == TtsStatus.READY) {
                    val pending = pendingAutoSpeakText
                    if (pending != null) {
                        pendingAutoSpeakText = null
                        ttsSpeaker.speakNormal(pending)
                    }
                } else if (status != TtsStatus.INITIALIZING) {
                    pendingAutoSpeakText = null
                }
            }
        }
    }

    private fun loadQuizSource() {
        viewModelScope.launch {
            try {
                val initialProgress = courseRepository.progress.first()
                latestStarredIds = initialProgress.starredVocabIds
                latestQuizBestScores = initialProgress.quizBestScores

                when (scope) {
                    is QuizScope.Lesson -> {
                        val course = courseRepository.getCourseContainingLesson(scope.lessonId)
                        val lesson = course?.lessons?.firstOrNull { it.id == scope.lessonId }
                        if (course == null || lesson == null) {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isNotFound = true,
                                )
                            }
                            return@launch
                        }
                        allCourseWords = course.lessons
                            .sortedBy { it.lessonNumber }
                            .flatMap { it.vocabularies }
                        lessonWords = lesson.vocabularies
                        _uiState.update {
                            it.copy(
                                lessonNumber = lesson.lessonNumber,
                                lessonTitleHanzi = lesson.titleHanzi,
                            )
                        }
                    }

                    QuizScope.Starred -> {
                        allCourseWords = courseRepository.getAllAvailableCourses()
                            .flatMap { course ->
                                course.lessons
                                    .sortedBy { it.lessonNumber }
                                    .flatMap { it.vocabularies }
                            }
                    }
                }

                startSession(mode = _uiState.value.mode)

                courseRepository.progress.collect { progress ->
                    latestStarredIds = progress.starredVocabIds
                    latestQuizBestScores = progress.quizBestScores
                    val scoreKey = quizBestScoreKey(scope, _uiState.value.mode)
                    _uiState.update { state ->
                        if (state.isCompleted) {
                            state
                        } else {
                            state.copy(
                                previousBestScore = latestQuizBestScores[scoreKey],
                                currentBestScore = latestQuizBestScores[scoreKey],
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Không thể tải dữ liệu bài trắc nghiệm.",
                    )
                }
            }
        }
    }

    private fun currentPrimaryWords(): List<VocabWord> = when (scope) {
        is QuizScope.Lesson -> lessonWords
        QuizScope.Starred -> allCourseWords.filter { it.id in latestStarredIds }
    }

    private fun startSession(mode: QuizMode) {
        pendingAutoSpeakText = null
        ttsSpeaker.stop()

        val primaryWords = currentPrimaryWords().distinctBy { it.id }
        val scoreKey = quizBestScoreKey(scope, mode)
        val bestScore = latestQuizBestScores[scoreKey]

        if (primaryWords.size < QuizGenerator.MIN_WORDS_FOR_QUIZ) {
            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    mode = mode,
                    questions = emptyList(),
                    currentIndex = 0,
                    selectedOptionWordId = null,
                    score = 0,
                    wrongAnswers = emptyList(),
                    previousBestScore = bestScore,
                    currentBestScore = bestScore,
                    isNewBestScore = false,
                    isCompleted = false,
                    insufficientWordsCount = primaryWords.size,
                    errorMessage = null,
                )
            }
            return
        }

        val questions = QuizGenerator.generateQuestions(
            primaryWords = primaryWords,
            allCourseWords = allCourseWords,
            mode = mode,
            maxQuestions = maxQuestions,
            random = random,
        )

        _uiState.update { state ->
            state.copy(
                isLoading = false,
                mode = mode,
                questions = questions,
                currentIndex = 0,
                selectedOptionWordId = null,
                score = 0,
                wrongAnswers = emptyList(),
                previousBestScore = bestScore,
                currentBestScore = bestScore,
                isNewBestScore = false,
                isCompleted = false,
                insufficientWordsCount = null,
                errorMessage = null,
            )
        }

        if (mode == QuizMode.LISTEN_TO_VI) {
            questions.firstOrNull()?.let { triggerAutoSpeakOnce(it.targetWord.hanzi) }
        }
    }

    private fun triggerAutoSpeakOnce(hanzi: String) {
        when (ttsSpeaker.status.value) {
            TtsStatus.READY -> {
                pendingAutoSpeakText = null
                ttsSpeaker.speakNormal(hanzi)
            }

            TtsStatus.INITIALIZING -> {
                pendingAutoSpeakText = hanzi
            }

            else -> {
                pendingAutoSpeakText = null
            }
        }
    }

    fun selectMode(newMode: QuizMode) {
        val state = _uiState.value
        if (state.isLoading || state.isNotFound || state.errorMessage != null) return
        if (newMode == state.mode && !state.isCompleted) return
        startSession(mode = newMode)
    }

    fun selectOption(optionWordId: String) {
        val state = _uiState.value
        val question = state.currentQuestion ?: return
        if (state.hasAnsweredCurrent || state.isCompleted) return

        val selectedOption = question.options.firstOrNull { it.word.id == optionWordId } ?: return
        pendingAutoSpeakText = null

        val isCorrect = selectedOption.isCorrect
        _uiState.update { current ->
            current.copy(
                selectedOptionWordId = selectedOption.word.id,
                score = if (isCorrect) current.score + 1 else current.score,
                wrongAnswers = if (isCorrect) {
                    current.wrongAnswers
                } else {
                    current.wrongAnswers + QuizWrongAnswer(question = question, selectedOption = selectedOption)
                },
            )
        }

        viewModelScope.launch {
            courseRepository.recordStudyActivity()
        }
    }

    fun nextQuestion() {
        val state = _uiState.value
        if (!state.hasAnsweredCurrent || state.isCompleted) return

        pendingAutoSpeakText = null
        ttsSpeaker.stop()

        val nextIndex = state.currentIndex + 1
        if (nextIndex < state.questions.size) {
            _uiState.update { current ->
                current.copy(
                    currentIndex = nextIndex,
                    selectedOptionWordId = null,
                )
            }
            if (state.mode == QuizMode.LISTEN_TO_VI) {
                triggerAutoSpeakOnce(state.questions[nextIndex].targetWord.hanzi)
            }
            return
        }

        val scoreKey = quizBestScoreKey(scope, state.mode)
        val prevBest = latestQuizBestScores[scoreKey]
        val finalScore = state.score
        val isNewBest = prevBest == null || finalScore > prevBest
        val newBest = if (isNewBest) finalScore else prevBest

        _uiState.update { current ->
            current.copy(
                isCompleted = true,
                previousBestScore = prevBest,
                currentBestScore = newBest,
                isNewBestScore = isNewBest,
            )
        }

        viewModelScope.launch {
            courseRepository.recordQuizScore(scoreKey, finalScore)
        }
    }

    fun restartQuiz() {
        startSession(mode = _uiState.value.mode)
    }

    fun speakCurrentWordNormal() {
        _uiState.value.currentQuestion?.let {
            pendingAutoSpeakText = null
            ttsSpeaker.speakNormal(it.targetWord.hanzi)
        }
    }

    fun speakCurrentWordSlow() {
        _uiState.value.currentQuestion?.let {
            pendingAutoSpeakText = null
            ttsSpeaker.speakSlow(it.targetWord.hanzi)
        }
    }

    fun speakWordNormal(hanzi: String) {
        pendingAutoSpeakText = null
        ttsSpeaker.speakNormal(hanzi)
    }

    fun speakWordSlow(hanzi: String) {
        pendingAutoSpeakText = null
        ttsSpeaker.speakSlow(hanzi)
    }

    override fun onCleared() {
        pendingAutoSpeakText = null
        ttsSpeaker.stop()
        super.onCleared()
    }
}
