package com.hskflashcard.ui.lesson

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
class LessonDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun computesStepProgressAndUpdatesReactively() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                learnedVocabIds = setOf("l2_v1", "l3_v1"),
                understoodGrammarIds = setOf("l2_g1"),
            ),
        )
        val viewModel = LessonDetailViewModel("lesson_2", repository)
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertFalse(initial.isLoading)
        assertFalse(initial.isNotFound)
        assertEquals(2, initial.lessonNumber)
        assertEquals("我叫李文", initial.titleHanzi)
        assertEquals(StepProgress(completed = 1, total = 3), initial.vocabProgress)
        assertEquals(StepProgress(completed = 1, total = 2), initial.grammarProgress)
        assertEquals(StepProgress(completed = 0, total = 2), initial.exerciseProgress)

        repository.markVocabLearned("l2_v2")
        repository.markVocabLearned("l2_v3")
        repository.markExerciseCompleted("l2_s1")
        advanceUntilIdle()

        val updated = viewModel.uiState.value
        assertEquals(StepProgress(completed = 3, total = 3), updated.vocabProgress)
        assertTrue(updated.vocabProgress.isCompleted)
        assertEquals(StepProgress(completed = 1, total = 2), updated.exerciseProgress)
        assertEquals(5, updated.totalCompleted)
        assertEquals(7, updated.totalItems)
    }

    @Test
    fun missingLessonIdSetsNotFound() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = LessonDetailViewModel("lesson_99", repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isNotFound)
    }

    @Test
    fun bestQuizScoreUsesMaxAcrossLessonModes() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                quizBestScores = mapOf(
                    "lesson_2:LISTEN_TO_VI" to 2,
                    "lesson_2:HANZI_TO_VI" to 3,
                    "lesson_3:VI_TO_HANZI" to 10,
                ),
            ),
        )
        val viewModel = LessonDetailViewModel("lesson_2", repository)
        advanceUntilIdle()

        assertEquals(3, viewModel.uiState.value.bestQuizScore)
        assertEquals(3, viewModel.uiState.value.quizMaxQuestions)
    }
}
