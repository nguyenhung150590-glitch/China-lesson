package com.hskflashcard.ui.radicals

import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.FakeTtsSpeaker
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.SpokenCall
import com.hskflashcard.testutil.TestCourseFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RadicalsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun searchMatchesAccentInsensitiveVietnamesePinyinHanVietRadicalVariantAndExamples() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = RadicalsViewModel(repository, tts)
        advanceUntilIdle()

        var state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertEquals(TestCourseFixtures.sampleRadicals.size, state.totalCount)
        assertEquals(listOf(2, 3, 4), state.availableStrokeCounts)

        // Accent-insensitive Vietnamese name
        viewModel.onQueryChange("bo nhan dung")
        advanceUntilIdle()
        assertEquals(listOf("rad_01"), viewModel.uiState.value.items.map { it.id })

        // Variant character match
        viewModel.onQueryChange("忄")
        advanceUntilIdle()
        assertEquals(listOf("rad_05"), viewModel.uiState.value.items.map { it.id })

        // Pinyin ü typed as v
        viewModel.onQueryChange("nv")
        advanceUntilIdle()
        assertEquals(listOf("rad_03"), viewModel.uiState.value.items.map { it.id })

        // Example character match
        viewModel.onQueryChange("洗")
        advanceUntilIdle()
        assertEquals(listOf("rad_10"), viewModel.uiState.value.items.map { it.id })

        // Clear query + stroke count filter
        viewModel.clearQuery()
        viewModel.onStrokeCountFilterChange(4)
        advanceUntilIdle()
        assertEquals(listOf("rad_05", "rad_10"), viewModel.uiState.value.items.map { it.id })

        // Combined query + stroke count filter
        viewModel.onQueryChange("thuy")
        advanceUntilIdle()
        assertEquals(listOf("rad_10"), viewModel.uiState.value.items.map { it.id })
    }

    @Test
    fun ttsUsesStandaloneVariantForSideRadicalsAndStopsOnCleared() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = RadicalsViewModel(repository, tts)
        advanceUntilIdle()

        val nhanDung = TestCourseFixtures.sampleRadicals.first { it.id == "rad_01" }
        val tam = TestCourseFixtures.sampleRadicals.first { it.id == "rad_05" }

        viewModel.speakRadicalNormal(nhanDung)
        viewModel.speakRadicalSlow(tam)
        viewModel.speakTextNormal("你")

        assertEquals(
            listOf(
                SpokenCall("人", TtsSpeaker.NORMAL_SPEECH_RATE),
                SpokenCall("心", TtsSpeaker.SLOW_SPEECH_RATE),
                SpokenCall("你", TtsSpeaker.NORMAL_SPEECH_RATE),
            ),
            tts.spokenCalls,
        )

        val clearMethod = viewModel.javaClass.superclass.getDeclaredMethod("onCleared")
        clearMethod.isAccessible = true
        clearMethod.invoke(viewModel)
        assertEquals(1, tts.stopCount)
        assertEquals(0, tts.releaseCount)
    }
}
