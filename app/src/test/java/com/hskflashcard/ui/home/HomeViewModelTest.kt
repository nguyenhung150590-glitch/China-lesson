package com.hskflashcard.ui.home

import com.hskflashcard.data.model.CourseProgress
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
        assertTrue(state.hasAnyProgress)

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
    fun updatesReactivelyAndResetProgressClearsCounts() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.totalCompletedItems)
        assertFalse(viewModel.uiState.value.hasAnyProgress)

        repository.markVocabLearned("l2_v1")
        repository.setGrammarUnderstood("l2_g1", true)
        repository.markExerciseCompleted("l2_s1")
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.totalCompletedItems)
        assertTrue(viewModel.uiState.value.hasAnyProgress)

        viewModel.resetProgress()
        advanceUntilIdle()

        assertEquals(1, repository.resetCount)
        assertEquals(0, viewModel.uiState.value.totalCompletedItems)
        assertEquals(0f, viewModel.uiState.value.overallProgressFraction, 0.0001f)
        assertFalse(viewModel.uiState.value.hasAnyProgress)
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
    fun hasAnyProgressIsTrueWhenOnlyQuizBestScoresExist() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                quizBestScores = mapOf("lesson_2:LISTEN_TO_VI" to 5),
            ),
        )
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.quizBestScoresCount)
        assertTrue(viewModel.uiState.value.hasAnyProgress)

        viewModel.resetProgress()
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.quizBestScoresCount)
        assertFalse(viewModel.uiState.value.hasAnyProgress)
    }
}
