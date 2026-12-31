package com.hskflashcard.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseLevelInfo
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.domain.coloring.ColoringLogic
import com.hskflashcard.domain.srs.StreakCalculator
import java.time.LocalDate
import kotlin.math.roundToInt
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
                val levels = courseRepository.getCourseLevels()
                val coursesByLevelId = levels
                    .filter { it.isAvailable }
                    .mapNotNull { level ->
                        courseRepository.getCourse(level.id)?.let { course ->
                            level.id to course.copy(lessons = course.lessons.sortedBy { it.lessonNumber })
                        }
                    }
                    .toMap()
                val normalizedLevels = levels.map { level ->
                    level.copy(isAvailable = level.id in coursesByLevelId)
                }
                val allAvailableVocabIds = coursesByLevelId.values
                    .flatMap { it.lessons }
                    .flatMap { it.vocabularies }
                    .map { it.id }
                    .toSet()
                val coloringArtworks = courseRepository.getColoringArtworks()

                combine(
                    courseRepository.selectedLevelId,
                    courseRepository.progress,
                    todayEpochDayFlow,
                ) { selectedLevelId, progress, todayEpochDay ->
                    buildUiState(
                        levels = normalizedLevels,
                        selectedLevelId = selectedLevelId,
                        coursesByLevelId = coursesByLevelId,
                        allAvailableVocabIds = allAvailableVocabIds,
                        coloringArtworks = coloringArtworks,
                        progress = progress,
                        todayEpochDay = todayEpochDay,
                    )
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

    fun selectLevel(levelId: String) {
        if (CourseLevelCatalog.findById(levelId) == null) return
        viewModelScope.launch {
            courseRepository.setSelectedLevelId(levelId)
        }
    }

    fun refreshDate() {
        todayEpochDayFlow.value = todayEpochDayProvider()
    }

    private fun buildUiState(
        levels: List<CourseLevelInfo>,
        selectedLevelId: String,
        coursesByLevelId: Map<String, CourseData>,
        allAvailableVocabIds: Set<String>,
        coloringArtworks: List<ColoringArtwork>,
        progress: CourseProgress,
        todayEpochDay: Long,
    ): HomeUiState {
        val effectiveLevelId = levels.firstOrNull { it.id == selectedLevelId }?.id
            ?: CourseLevelCatalog.DEFAULT_LEVEL_ID
        val selectedLevelInfo = levels.firstOrNull { it.id == effectiveLevelId }
        val selectedCourse = coursesByLevelId[effectiveLevelId]

        val lessonItems = selectedCourse?.lessons?.map { lesson ->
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
        }.orEmpty()

        // Cross-level SRS reminder & starred count stay visible regardless of the active level tab.
        val srsTrackedCount = allAvailableVocabIds.count { it in progress.srsStates }
        val dueSrsCount = allAvailableVocabIds.count { vocabId ->
            val srs = progress.srsStates[vocabId]
            srs != null && srs.nextReviewEpochDay <= todayEpochDay
        }
        val starredCount = allAvailableVocabIds.count { it in progress.starredVocabIds }
        val effectiveStreak = StreakCalculator.effectiveCurrentStreak(
            state = progress.studyStreak,
            todayEpochDay = todayEpochDay,
        )

        val completedLessonsCount = ColoringLogic.countCompletedLessons(
            courses = coursesByLevelId.values.toList(),
            progress = progress,
        )
        val achievedStreak = ColoringLogic.achievedStreakDays(progress.studyStreak, todayEpochDay)
        val coloringUnlockedCount = coloringArtworks.count { artwork ->
            ColoringLogic.evaluateUnlock(artwork, completedLessonsCount, achievedStreak).isUnlocked
        }
        val coloringCompletedCount = coloringArtworks.count { artwork ->
            ColoringLogic.isArtworkCompleted(artwork, progress.coloringProgress[artwork.id].orEmpty())
        }
        val totalRegionsAll = coloringArtworks.sumOf { it.regions.size }
        val filledRegionsAll = coloringArtworks.sumOf { artwork ->
            ColoringLogic.filledCount(artwork, progress.coloringProgress[artwork.id].orEmpty())
        }
        val coloringOverallPercent = if (totalRegionsAll == 0) {
            0
        } else if (filledRegionsAll >= totalRegionsAll) {
            100
        } else {
            ((filledRegionsAll * 100f) / totalRegionsAll).roundToInt().coerceIn(0, 99)
        }

        return HomeUiState(
            isLoading = false,
            levels = levels,
            selectedLevelId = effectiveLevelId,
            selectedLevelInfo = selectedLevelInfo,
            isSelectedLevelAvailable = selectedCourse != null,
            courseLevel = selectedCourse?.level ?: selectedLevelInfo?.title.orEmpty(),
            courseVersion = selectedCourse?.version.orEmpty(),
            learnedVocabCount = lessonItems.sumOf { it.learnedVocabCount },
            totalVocabCount = lessonItems.sumOf { it.totalVocabCount },
            understoodGrammarCount = lessonItems.sumOf { it.understoodGrammarCount },
            totalGrammarCount = lessonItems.sumOf { it.totalGrammarCount },
            completedExerciseCount = lessonItems.sumOf { it.completedExerciseCount },
            totalExerciseCount = lessonItems.sumOf { it.totalExerciseCount },
            srsTrackedCount = srsTrackedCount,
            dueSrsCount = dueSrsCount,
            starredCount = starredCount,
            currentStreak = effectiveStreak,
            longestStreak = progress.studyStreak.longestStreak,
            coloringUnlockedCount = coloringUnlockedCount,
            coloringTotalCount = coloringArtworks.size,
            coloringCompletedCount = coloringCompletedCount,
            coloringOverallPercent = coloringOverallPercent,
            lessons = lessonItems,
            errorMessage = null,
        )
    }
}
