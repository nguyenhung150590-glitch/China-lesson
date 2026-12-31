package com.hskflashcard.ui.coloring

import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.TestCourseFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ColoringGalleryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun galleryUpdatesUnlockStateReactivelyForLessonsAndStreak() = runTest {
        var today = 20_000L
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            coloringArtworks = TestCourseFixtures.sampleColoringArtworks,
            todayEpochDayProvider = { today },
        )

        val viewModel = ColoringGalleryViewModel(repository) { today }
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertFalse(initial.isLoading)
        assertEquals(3, initial.items.size)
        assertEquals(1, initial.unlockedCount)
        assertTrue(initial.items[0].unlockStatus.isUnlocked)
        assertFalse(initial.items[1].unlockStatus.isUnlocked)
        assertFalse(initial.items[2].unlockStatus.isUnlocked)

        // Complete lesson3 (1 exercise) -> unlocks art_lesson_1.
        repository.markExerciseCompleted("l3_s1")
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.completedLessonsCount)
        assertTrue(viewModel.uiState.value.items[1].unlockStatus.isUnlocked)
        assertFalse(viewModel.uiState.value.items[2].unlockStatus.isUnlocked)

        // Reach 3-day streak -> unlocks art_streak_3 and stays unlocked after advancing date.
        repository.restoreProgress(
            CourseProgress(
                completedExerciseIds = setOf("l3_s1"),
                studyStreak = StudyStreakState(currentStreak = 3, longestStreak = 3, lastStudyEpochDay = 20_000L),
            ),
            com.hskflashcard.data.backup.BackupRestoreMode.REPLACE,
        )
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.unlockedCount)

        today = 20_010L
        viewModel.refreshDate()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.items[2].unlockStatus.isUnlocked)
    }
}
