package com.hskflashcard.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.ui.quiz.QuizGenerator
import com.hskflashcard.ui.quiz.QuizMode
import com.hskflashcard.ui.quiz.QuizScope
import com.hskflashcard.ui.quiz.quizBestScoreKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LessonDetailViewModel(
    private val lessonId: String,
    private val courseRepository: CourseRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LessonDetailUiState(lessonId = lessonId))
    val uiState: StateFlow<LessonDetailUiState> = _uiState.asStateFlow()

    init {
        loadLessonAndObserveProgress()
    }

    private fun loadLessonAndObserveProgress() {
        viewModelScope.launch {
            try {
                val lesson = courseRepository.getLessonById(lessonId)
                if (lesson == null) {
                    _uiState.value = LessonDetailUiState(
                        isLoading = false,
                        lessonId = lessonId,
                        isNotFound = true,
                    )
                    return@launch
                }

                courseRepository.progress.collect { progress ->
                    _uiState.value = buildUiState(lesson, progress)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = LessonDetailUiState(
                    isLoading = false,
                    lessonId = lessonId,
                    errorMessage = e.message ?: "Không thể tải thông tin bài học.",
                )
            }
        }
    }

    private fun buildUiState(lesson: Lesson, progress: CourseProgress): LessonDetailUiState {
        val lessonScope = QuizScope.Lesson(lesson.id)
        val bestQuizScore = QuizMode.entries
            .mapNotNull { mode -> progress.quizBestScores[quizBestScoreKey(lessonScope, mode)] }
            .maxOrNull()

        return LessonDetailUiState(
            isLoading = false,
            lessonId = lesson.id,
            lessonNumber = lesson.lessonNumber,
            titleHanzi = lesson.titleHanzi,
            titlePinyin = lesson.titlePinyin,
            titleVi = lesson.titleVi,
            vocabProgress = StepProgress(
                completed = lesson.vocabularies.count { it.id in progress.learnedVocabIds },
                total = lesson.vocabularies.size,
            ),
            grammarProgress = StepProgress(
                completed = lesson.grammars.count { it.id in progress.understoodGrammarIds },
                total = lesson.grammars.size,
            ),
            exerciseProgress = StepProgress(
                completed = lesson.sentenceExercises.count { it.id in progress.completedExerciseIds },
                total = lesson.sentenceExercises.size,
            ),
            bestQuizScore = bestQuizScore,
            quizMaxQuestions = minOf(lesson.vocabularies.size, QuizGenerator.DEFAULT_MAX_QUESTIONS),
        )
    }
}
