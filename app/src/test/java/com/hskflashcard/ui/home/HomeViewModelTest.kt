package com.hskflashcard.ui.home

import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.TestCourseFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsSortedLessonsAndAggregatesProgressIgnoringUnknownIds() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                learnedVocabIds = setOf("l2_v1", "l3_v1", "unknown_v"),
                understoodGrammarIds = setOf("l2_g1", "unknown_g"),
                completedExerciseIds = setOf("l3_s1", "unknown_s"),
            ),
        )

        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("HSK 1", state.courseLevel)
        assertEquals("HSK 3.0", state.courseVersion)
        assertEquals(listOf(2, 3), state.lessons.map { it.lessonNumber })

        assertEquals(2, state.learnedVocabCount)
        assertEquals(4, state.totalVocabCount)
        assertEquals(1, state.understoodGrammarCount)
        assertEquals(3, state.totalGrammarCount)
        assertEquals(1, state.completedExerciseCount)
        assertEquals(3, state.totalExerciseCount)
        assertEquals(4, state.totalCompletedItems)
        assertEquals(10, state.totalItems)
        assertEquals(0.4f, state.overallProgressFraction, 0.0001f)

        val lesson2 = state.lessons[0]
        assertEquals(1, lesson2.learnedVocabCount)
        assertEquals(3, lesson2.totalVocabCount)
        assertEquals(1, lesson2.understoodGrammarCount)
        assertEquals(2, lesson2.totalGrammarCount)
        assertEquals(0, lesson2.completedExerciseCount)
        assertEquals(2, lesson2.totalExerciseCount)
        assertFalse(lesson2.isCompleted)

        val lesson3 = state.lessons[1]
        assertEquals(1, lesson3.learnedVocabCount)
        assertEquals(0, lesson3.understoodGrammarCount)
        assertEquals(1, lesson3.completedExerciseCount)
        assertEquals(2, lesson3.completedItems)
        assertEquals(3, lesson3.totalItems)
    }

    @Test
    fun updatesReactivelyWhenProgressChangesAndResets() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.totalCompletedItems)

        repository.markVocabLearned("l2_v1")
        repository.setGrammarUnderstood("l2_g1", true)
        repository.markExerciseCompleted("l2_s1")
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.totalCompletedItems)

        repository.resetProgress()
        advanceUntilIdle()

        assertEquals(1, repository.resetCount)
        assertEquals(0, viewModel.uiState.value.totalCompletedItems)
        assertEquals(0f, viewModel.uiState.value.overallProgressFraction, 0.0001f)
    }

    @Test
    fun exposesErrorMessageWhenCourseLoadFails() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            failOnLoad = IllegalStateException("Asset read failed"),
        )
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Asset read failed", state.errorMessage)
    }

    @Test
    fun dueSrsCountFiltersUnknownAndFutureWordsAndRefreshDateUpdatesAcrossMidnight() = runTest {
        var today = 20_001L
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                srsStates = mapOf(
                    "l2_v1" to SrsCardState("l2_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_000L),
                    "l2_v2" to SrsCardState("l2_v2", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_001L),
                    "l3_v1" to SrsCardState("l3_v1", intervalDays = 2, repetitions = 1, nextReviewEpochDay = 20_002L),
                    "unknown_v" to SrsCardState("unknown_v", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 19_999L),
                ),
                studyStreak = StudyStreakState(currentStreak = 3, longestStreak = 5, lastStudyEpochDay = 20_000L),
            ),
        )

        val viewModel = HomeViewModel(repository) { today }
        advanceUntilIdle()

        // Day 20_001: l2_v1 & l2_v2 due (l3_v1 future, unknown_v ignored); streak studied yesterday -> still active.
        val day1 = viewModel.uiState.value
        assertEquals(3, day1.srsTrackedCount)
        assertEquals(2, day1.dueSrsCount)
        assertEquals(3, day1.currentStreak)
        assertEquals(5, day1.longestStreak)

        // Advance to day 20_002: l3_v1 becomes due and streak expires to 0 while longest stays 5.
        today = 20_002L
        viewModel.refreshDate()
        advanceUntilIdle()

        val day2 = viewModel.uiState.value
        assertEquals(3, day2.dueSrsCount)
        assertEquals(0, day2.currentStreak)
        assertEquals(5, day2.longestStreak)
    }

    @Test
    fun switchingToUnavailableLevelShowsFriendlyStateWhileKeepingCrossLevelDueCount() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                srsStates = mapOf(
                    "l2_v1" to SrsCardState("l2_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_000L),
                ),
            ),
            todayEpochDayProvider = { 20_000L },
        )
        val viewModel = HomeViewModel(repository) { 20_000L }
        advanceUntilIdle()

        assertEquals("hsk1", viewModel.uiState.value.selectedLevelId)
        assertEquals(listOf("hsk1", "hsk2", "hsk3", "hsk4"), viewModel.uiState.value.levels.map { it.id })
        assertEquals(1, viewModel.uiState.value.dueSrsCount)

        viewModel.selectLevel("hsk2")
        advanceUntilIdle()

        val hsk2State = viewModel.uiState.value
        assertEquals("hsk2", hsk2State.selectedLevelId)
        assertFalse(hsk2State.isSelectedLevelAvailable)
        assertEquals(null, hsk2State.errorMessage)
        assertEquals("HSK 2", hsk2State.courseLevel)
        assertEquals(0, hsk2State.lessons.size)
        // Cross-level SRS reminder stays visible even when viewing unavailable HSK 2 tab.
        assertEquals(1, hsk2State.srsTrackedCount)
        assertEquals(1, hsk2State.dueSrsCount)
    }

    @Test
    fun switchingBetweenAvailableLevelsUpdatesOverviewAndKeepsCrossLevelDueSrsCount() = runTest {
        val repository = FakeCourseRepository(
            coursesByLevelId = mapOf(
                "hsk1" to TestCourseFixtures.sampleCourse,
                "hsk2" to TestCourseFixtures.sampleHsk2Course,
            ),
            initialProgress = CourseProgress(
                learnedVocabIds = setOf("l2_v1", "hsk2_l1_v1", "hsk2_l1_v2"),
                starredVocabIds = setOf("l2_v2", "hsk2_l1_v3", "unknown_star"),
                srsStates = mapOf(
                    "l2_v1" to SrsCardState("l2_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_000L),
                    "hsk2_l1_v1" to SrsCardState("hsk2_l1_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 19_999L),
                ),
            ),
            todayEpochDayProvider = { 20_000L },
        )
        val viewModel = HomeViewModel(repository) { 20_000L }
        advanceUntilIdle()

        val hsk1State = viewModel.uiState.value
        assertEquals("HSK 1", hsk1State.courseLevel)
        assertEquals(1, hsk1State.learnedVocabCount)
        assertEquals(4, hsk1State.totalVocabCount)
        assertEquals(2, hsk1State.dueSrsCount)
        assertEquals(2, hsk1State.starredCount)

        viewModel.selectLevel("hsk2")
        advanceUntilIdle()

        val hsk2State = viewModel.uiState.value
        assertEquals("HSK 2", hsk2State.courseLevel)
        assertEquals(2, hsk2State.learnedVocabCount)
        assertEquals(4, hsk2State.totalVocabCount)
        assertEquals(listOf("hsk2_l01"), hsk2State.lessons.map { it.lessonId })
        assertEquals(2, hsk2State.dueSrsCount)
        assertEquals(2, hsk2State.starredCount)
    }

    @Test
    fun coloringSummaryReflectsUnlocksAndCompletionPercentAcrossCourses() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            coloringArtworks = TestCourseFixtures.sampleColoringArtworks,
            initialProgress = CourseProgress(
                completedExerciseIds = setOf("l3_s1"),
                coloringProgress = mapOf(
                    TestCourseFixtures.sampleColoringArtworks[0].id to setOf("r1", "r2", "r3", "r4"),
                    TestCourseFixtures.sampleColoringArtworks[1].id to setOf("r1", "r2"),
                ),
            ),
            todayEpochDayProvider = { 20_000L },
        )

        val viewModel = HomeViewModel(repository) { 20_000L }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.coloringUnlockedCount) // free + lesson 1 completed
        assertEquals(3, state.coloringTotalCount)
        assertEquals(1, state.coloringCompletedCount)
        assertEquals(50, state.coloringOverallPercent) // 6 of 12 regions across 3 sample artworks
    }
}
