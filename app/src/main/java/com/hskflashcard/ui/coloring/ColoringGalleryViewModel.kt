package com.hskflashcard.ui.coloring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.domain.coloring.ColoringLogic
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class ColoringGalleryViewModel(
    private val courseRepository: CourseRepository,
    private val todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
) : ViewModel() {

    private val todayEpochDayFlow = MutableStateFlow(todayEpochDayProvider())

    private val _uiState = MutableStateFlow(ColoringGalleryUiState())
    val uiState: StateFlow<ColoringGalleryUiState> = _uiState.asStateFlow()

    init {
        loadGalleryAndObserveProgress()
    }

    private fun loadGalleryAndObserveProgress() {
        viewModelScope.launch {
            try {
                val artworks = courseRepository.getColoringArtworks()
                val courses = courseRepository.getAllAvailableCourses()

                combine(
                    courseRepository.progress,
                    todayEpochDayFlow,
                ) { progress, todayEpochDay ->
                    buildUiState(
                        artworks = artworks,
                        courses = courses,
                        progress = progress,
                        todayEpochDay = todayEpochDay,
                    )
                }.collect { state ->
                    _uiState.value = state
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ColoringGalleryUiState(
                    isLoading = false,
                    errorMessage = e.message ?: "Không thể tải phòng tranh tô màu.",
                )
            }
        }
    }

    fun refreshDate() {
        todayEpochDayFlow.value = todayEpochDayProvider()
    }

    private fun buildUiState(
        artworks: List<ColoringArtwork>,
        courses: List<CourseData>,
        progress: CourseProgress,
        todayEpochDay: Long,
    ): ColoringGalleryUiState {
        val completedLessons = ColoringLogic.countCompletedLessons(courses, progress)
        val achievedStreak = ColoringLogic.achievedStreakDays(progress.studyStreak, todayEpochDay)

        val items = artworks.map { artwork ->
            val rawFilled = progress.coloringProgress[artwork.id].orEmpty()
            val validFilled = ColoringLogic.validFilledRegionIds(artwork, rawFilled)
            val unlockStatus = ColoringLogic.evaluateUnlock(
                artwork = artwork,
                completedLessonsCount = completedLessons,
                achievedStreakDays = achievedStreak,
            )
            ColoringGalleryItem(
                artwork = artwork,
                unlockStatus = unlockStatus,
                filledRegionIds = validFilled,
                filledCount = validFilled.size,
                totalRegions = artwork.regions.size,
                completionFraction = ColoringLogic.completionFraction(artwork, validFilled),
                completionPercent = ColoringLogic.completionPercent(artwork, validFilled),
                isCompleted = ColoringLogic.isArtworkCompleted(artwork, validFilled),
            )
        }

        return ColoringGalleryUiState(
            isLoading = false,
            completedLessonsCount = completedLessons,
            achievedStreakDays = achievedStreak,
            items = items,
            errorMessage = null,
        )
    }
}
