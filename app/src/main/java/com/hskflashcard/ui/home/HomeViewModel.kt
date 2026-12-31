package com.hskflashcard.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.domain.srs.StreakCalculator
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class HomeViewModel(
    private val courseRepository: CourseRepository,
    private val todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
) : ViewModel() {

    private val todayEpochDayFlow = MutableStateFlow(todayEpochDayProvider())

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadCourseAndObserveProgress()
    }

    private fun loadCourseAndObserveProgress() {
        viewModelScope.launch {
            try {
                val course = courseRepository.getCourseData()
                val sortedCourse = course.copy(lessons = course.lessons.sortedBy { it.lessonNumber })
                combine(
                    courseRepository.progress,
                    todayEpochDayFlow,
                ) { progress, todayEpochDay ->
                    buildUiState(sortedCourse, progress, todayEpochDay)
                }.collect { state ->
                    _uiState.value = state
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = HomeUiState(
                    isLoading = false,
                    errorMessage = e.message ?: "Không thể tải dữ liệu khóa học.",
                )
            }
        }
    }

    fun refreshDate() {
        todayEpochDayFlow.value = todayEpochDayProvider()
    }

    fun resetProgress() {
        viewModelScope.launch {
            courseRepository.resetProgress()
        }
    }

    private fun buildUiState(
        course: CourseData,
        progress: CourseProgress,
        todayEpochDay: Long,
    ): HomeUiState {
        val lessonItems = course.lessons.map { lesson ->
            val learnedVocab = lesson.vocabularies.count { it.id in progress.learnedVocabIds }
            val understoodGrammar = lesson.grammars.count { it.id in progress.understoodGrammarIds }
            val completedExercises = lesson.sentenceExercises.count { it.id in progress.completedExerciseIds }

            LessonProgressItem(
                lessonId = lesson.id,
                lessonNumber = lesson.lessonNumber,
                titleHanzi = lesson.titleHanzi,
                titlePinyin = lesson.titlePinyin,
                titleVi = lesson.titleVi,
                learnedVocabCount = learnedVocab,
                totalVocabCount = lesson.vocabularies.size,
                understoodGrammarCount = understoodGrammar,
                totalGrammarCount = lesson.grammars.size,
                completedExerciseCount = completedExercises,
                totalExerciseCount = lesson.sentenceExercises.size,
            )
        }

        val courseVocabIds = course.lessons
            .flatMap { it.vocabularies }
            .map { it.id }
            .toSet()
        val starredVocabCount = courseVocabIds.count { it in progress.starredVocabIds }
        val srsTrackedCount = courseVocabIds.count { it in progress.srsStates }
        val dueSrsCount = courseVocabIds.count { vocabId ->
            val srs = progress.srsStates[vocabId]
            srs != null && srs.nextReviewEpochDay <= todayEpochDay
        }
        val effectiveStreak = StreakCalculator.effectiveCurrentStreak(
            state = progress.studyStreak,
            todayEpochDay = todayEpochDay,
        )

        return HomeUiState(
            isLoading = false,
            courseLevel = course.level,
            courseVersion = course.version,
            learnedVocabCount = lessonItems.sumOf { it.learnedVocabCount },
            totalVocabCount = lessonItems.sumOf { it.totalVocabCount },
            understoodGrammarCount = lessonItems.sumOf { it.understoodGrammarCount },
            totalGrammarCount = lessonItems.sumOf { it.totalGrammarCount },
            completedExerciseCount = lessonItems.sumOf { it.completedExerciseCount },
            totalExerciseCount = lessonItems.sumOf { it.totalExerciseCount },
            starredVocabCount = starredVocabCount,
            quizBestScoresCount = progress.quizBestScores.size,
            srsTrackedCount = srsTrackedCount,
            hasSrsData = progress.srsStates.isNotEmpty(),
            dueSrsCount = dueSrsCount,
            currentStreak = effectiveStreak,
            longestStreak = progress.studyStreak.longestStreak,
            hasStudyStreakHistory = progress.studyStreak.lastStudyEpochDay != null,
            lessons = lessonItems,
            errorMessage = null,
        )
    }
}
