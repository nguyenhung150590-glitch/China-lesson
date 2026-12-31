package com.hskflashcard.ui.grammar

import com.hskflashcard.audio.TtsSpeaker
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GrammarViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun expandsFirstGrammarByDefaultAndTogglesExpansion() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = GrammarViewModel("lesson_2", repository, FakeTtsSpeaker())
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertEquals(2, initial.items.size)
        assertTrue(initial.items[0].isExpanded)
        assertFalse(initial.items[1].isExpanded)

        viewModel.toggleExpanded("l2_g1")
        viewModel.toggleExpanded("l2_g2")
        advanceUntilIdle()

        val updated = viewModel.uiState.value
        assertFalse(updated.items[0].isExpanded)
        assertTrue(updated.items[1].isExpanded)
    }

    @Test
    fun togglesGrammarUnderstoodAndPersistsToRepository() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = GrammarViewModel("lesson_2", repository, FakeTtsSpeaker())
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.understoodCount)

        viewModel.toggleGrammarUnderstood("l2_g1")
        advanceUntilIdle()

        assertEquals(setOf("l2_g1"), repository.progress.first().understoodGrammarIds)
        assertEquals(1, viewModel.uiState.value.understoodCount)
        assertTrue(viewModel.uiState.value.items[0].isUnderstood)
        assertEquals(1, repository.studyActivityCount)

        viewModel.toggleGrammarUnderstood("l2_g1")
        advanceUntilIdle()

        assertEquals(emptySet<String>(), repository.progress.first().understoodGrammarIds)
        assertEquals(0, viewModel.uiState.value.understoodCount)
        assertFalse(viewModel.uiState.value.items[0].isUnderstood)
        assertEquals(1, repository.studyActivityCount)
    }

    @Test
    fun speaksGrammarExamplesAtNormalAndSlowRates() = runTest {
        val tts = FakeTtsSpeaker()
        val viewModel = GrammarViewModel(
            lessonId = "lesson_2",
            courseRepository = FakeCourseRepository(TestCourseFixtures.sampleCourse),
            ttsSpeaker = tts,
        )
        advanceUntilIdle()

        viewModel.speakExample("我叫李文。")
        viewModel.speakExampleSlow("我叫李文。")

        assertEquals(
            listOf(
                SpokenCall("我叫李文。", TtsSpeaker.NORMAL_SPEECH_RATE),
                SpokenCall("我叫李文。", TtsSpeaker.SLOW_SPEECH_RATE),
            ),
            tts.spokenCalls,
        )
    }

    @Test
    fun missingLessonIdSetsNotFound() = runTest {
        val viewModel = GrammarViewModel(
            lessonId = "missing",
            courseRepository = FakeCourseRepository(TestCourseFixtures.sampleCourse),
            ttsSpeaker = FakeTtsSpeaker(),
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isNotFound)
    }
}
