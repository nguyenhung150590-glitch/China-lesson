package com.hskflashcard.ui.flashcard

import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.FakeTtsSpeaker
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.SpokenCall
import com.hskflashcard.testutil.TestCourseFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlashcardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsOnlyUnlearnedWordsByDefaultAndPropagatesTtsStatus() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(learnedVocabIds = setOf("l2_v1")),
        )
        val tts = FakeTtsSpeaker(TtsStatus.INITIALIZING)
        val viewModel = FlashcardViewModel("lesson_2", repository, tts)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(FlashcardStudyMode.UNLEARNED_ONLY, state.studyMode)
        assertEquals(listOf("l2_v2", "l2_v3"), state.queue.map { it.id })
        assertEquals(1, state.learnedCountInLesson)
        assertEquals(3, state.totalWordsInLesson)
        assertEquals(TtsStatus.INITIALIZING, state.ttsStatus)
        assertFalse(state.isFlipped)

        tts.emitStatus(TtsStatus.MISSING_DATA)
        advanceUntilIdle()
        assertEquals(TtsStatus.MISSING_DATA, viewModel.uiState.value.ttsStatus)
    }

    @Test
    fun fallsBackToReviewAllWhenAllWordsAlreadyLearned() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(learnedVocabIds = setOf("l2_v1", "l2_v2", "l2_v3")),
        )
        val viewModel = FlashcardViewModel("lesson_2", repository, FakeTtsSpeaker())
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(FlashcardStudyMode.REVIEW_ALL, state.studyMode)
        assertEquals(listOf("l2_v1", "l2_v2", "l2_v3"), state.queue.map { it.id })
        assertFalse(state.isSessionCompleted)
        assertFalse(state.hasUnlearnedWords)
    }

    @Test
    fun notRememberedMovesCardToTailResetsFlipAndStopsTts() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = FlashcardViewModel("lesson_2", repository, tts)
        advanceUntilIdle()

        viewModel.toggleFlip()
        assertTrue(viewModel.uiState.value.isFlipped)

        viewModel.onNotRemembered()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("l2_v2", "l2_v3", "l2_v1"), state.queue.map { it.id })
        assertFalse(state.isFlipped)
        assertEquals(1, tts.stopCount)
    }

    @Test
    fun learnedPersistsIdResetsFlipCompletesSessionAndAllowsReviewAll() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(learnedVocabIds = setOf("l2_v1")),
        )
        val tts = FakeTtsSpeaker()
        val viewModel = FlashcardViewModel("lesson_2", repository, tts)
        advanceUntilIdle()

        viewModel.toggleFlip()
        assertTrue(viewModel.uiState.value.isFlipped)

        viewModel.onLearned()
        advanceUntilIdle()

        assertEquals(setOf("l2_v1", "l2_v2"), repository.progress.first().learnedVocabIds)
        assertFalse(viewModel.uiState.value.isFlipped)
        assertEquals(1, viewModel.uiState.value.sessionCompletedCount)
        assertEquals(listOf("l2_v3"), viewModel.uiState.value.queue.map { it.id })

        viewModel.onLearned()
        advanceUntilIdle()

        val completed = viewModel.uiState.value
        assertTrue(completed.isSessionCompleted)
        assertNull(completed.currentCard)
        assertEquals(3, completed.learnedCountInLesson)
        assertEquals(2, tts.stopCount)

        viewModel.toggleFlip()
        viewModel.startReviewAll()
        advanceUntilIdle()

        val review = viewModel.uiState.value
        assertEquals(FlashcardStudyMode.REVIEW_ALL, review.studyMode)
        assertFalse(review.isSessionCompleted)
        assertFalse(review.isFlipped)
        assertEquals(0, review.sessionCompletedCount)
        assertEquals(listOf("l2_v1", "l2_v2", "l2_v3"), review.queue.map { it.id })
    }

    @Test
    fun ttsControlsUseCorrectTextAndSpeechRates() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = FlashcardViewModel("lesson_2", repository, tts)
        advanceUntilIdle()

        viewModel.speakCurrentWordNormal()
        viewModel.speakCurrentWordSlow()
        viewModel.speakCurrentExample()

        assertEquals(
            listOf(
                SpokenCall("我", TtsSpeaker.NORMAL_SPEECH_RATE),
                SpokenCall("我", TtsSpeaker.SLOW_SPEECH_RATE),
                SpokenCall("我叫李文。", TtsSpeaker.NORMAL_SPEECH_RATE),
            ),
            tts.spokenCalls,
        )
    }

    @Test
    fun missingLessonIdSetsNotFound() = runTest {
        val viewModel = FlashcardViewModel(
            lessonId = "missing",
            courseRepository = FakeCourseRepository(TestCourseFixtures.sampleCourse),
            ttsSpeaker = FakeTtsSpeaker(),
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isNotFound)
    }
}
