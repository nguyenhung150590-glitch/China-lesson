package com.hskflashcard.ui.dictionary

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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DictionaryViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsAllWordsSortedByLessonWithMetadataAndTtsStatus() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                learnedVocabIds = setOf("l2_v1"),
                starredVocabIds = setOf("l3_v1", "unknown_id"),
            ),
        )
        val tts = FakeTtsSpeaker(TtsStatus.READY)
        val viewModel = DictionaryViewModel(repository, tts)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(4, state.totalWordsCount)
        assertEquals(listOf("l2_v1", "l2_v2", "l2_v3", "l3_v1"), state.items.map { it.word.id })
        assertEquals(1, state.starredCount)
        assertTrue(state.hasStarredWords)
        assertTrue(state.items[0].isLearned)
        assertEquals(2, state.items[0].lessonNumber)
        assertEquals("我叫李文", state.items[0].lessonTitleHanzi)
        assertTrue(state.items[3].isStarred)
        assertEquals(TtsStatus.READY, state.ttsStatus)
        assertFalse(state.showLevelFilters)
    }

    @Test
    fun filtersByQueryAcrossHanziPinyinHanVietAndVietnamese() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = DictionaryViewModel(repository, FakeTtsSpeaker())
        advanceUntilIdle()

        viewModel.onQueryChange("名字")
        advanceUntilIdle()
        assertEquals(listOf("l2_v3"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.onQueryChange("mingzi")
        advanceUntilIdle()
        assertEquals(listOf("l2_v3"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.onQueryChange("khieu")
        advanceUntilIdle()
        assertEquals(listOf("l2_v2"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.onQueryChange("ten la")
        advanceUntilIdle()
        assertEquals(listOf("l2_v2"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.clearQuery()
        advanceUntilIdle()
        assertEquals(4, viewModel.uiState.value.items.size)
    }

    @Test
    fun combinesStarredFilterWithQueryAndPersistsToggle() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = DictionaryViewModel(repository, FakeTtsSpeaker())
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.hasStarredWords)

        viewModel.toggleStarred("l2_v2")
        viewModel.toggleStarred("l3_v1")
        advanceUntilIdle()

        assertEquals(setOf("l2_v2", "l3_v1"), repository.progress.first().starredVocabIds)
        assertEquals(2, viewModel.uiState.value.starredCount)
        assertTrue(viewModel.uiState.value.hasStarredWords)

        viewModel.onFilterChange(DictionaryFilter.STARRED_ONLY)
        advanceUntilIdle()
        assertEquals(listOf("l2_v2", "l3_v1"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.onQueryChange("jiao")
        advanceUntilIdle()
        assertEquals(listOf("l2_v2"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.toggleStarred("l2_v2")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.items.isEmpty())
        assertEquals(1, viewModel.uiState.value.starredCount)
    }

    @Test
    fun multiLevelDictionaryShowsLevelFiltersAndCombinesLevelStarredAndSearch() = runTest {
        val repository = FakeCourseRepository(
            coursesByLevelId = mapOf(
                "hsk1" to TestCourseFixtures.sampleCourse,
                "hsk2" to TestCourseFixtures.sampleHsk2Course,
            ),
            initialProgress = CourseProgress(
                starredVocabIds = setOf("l2_v1", "hsk2_l1_v1"),
            ),
        )
        val viewModel = DictionaryViewModel(repository, FakeTtsSpeaker())
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertTrue(initial.showLevelFilters)
        assertEquals(listOf("hsk1", "hsk2"), initial.availableLevels.map { it.id })
        assertEquals(8, initial.totalWordsCount)
        assertEquals(2, initial.starredCount)
        assertEquals("HSK 1", initial.items.first { it.word.id == "l2_v1" }.levelTitle)
        assertEquals("HSK 2", initial.items.first { it.word.id == "hsk2_l1_v1" }.levelTitle)

        viewModel.onLevelFilterChange("hsk2")
        advanceUntilIdle()
        assertEquals(4, viewModel.uiState.value.items.size)
        assertTrue(viewModel.uiState.value.items.all { it.levelId == "hsk2" })
        // Global starred count remains intact across levels.
        assertEquals(2, viewModel.uiState.value.starredCount)

        viewModel.onFilterChange(DictionaryFilter.STARRED_ONLY)
        advanceUntilIdle()
        assertEquals(listOf("hsk2_l1_v1"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.onQueryChange("du lich")
        advanceUntilIdle()
        assertEquals(listOf("hsk2_l1_v1"), viewModel.uiState.value.items.map { it.word.id })

        viewModel.onLevelFilterChange(null)
        viewModel.clearQuery()
        advanceUntilIdle()
        assertEquals(listOf("l2_v1", "hsk2_l1_v1"), viewModel.uiState.value.items.map { it.word.id })
    }

    @Test
    fun speaksWordAtNormalAndSlowRates() = runTest {
        val tts = FakeTtsSpeaker()
        val viewModel = DictionaryViewModel(
            courseRepository = FakeCourseRepository(TestCourseFixtures.sampleCourse),
            ttsSpeaker = tts,
        )
        advanceUntilIdle()

        viewModel.speakNormal("名字")
        viewModel.speakSlow("名字")

        assertEquals(
            listOf(
                SpokenCall("名字", TtsSpeaker.NORMAL_SPEECH_RATE),
                SpokenCall("名字", TtsSpeaker.SLOW_SPEECH_RATE),
            ),
            tts.spokenCalls,
        )
    }
}
