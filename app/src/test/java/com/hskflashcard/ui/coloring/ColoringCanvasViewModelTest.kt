package com.hskflashcard.ui.coloring

import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.FakeTtsSpeaker
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.TestCourseFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ColoringCanvasViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun correctTapFillsSpeaksAutoAdvancesAndWrongTapShowsHintWithoutPenalty() = runTest {
        val artwork = TestCourseFixtures.sampleColoringArtworks.first() // colors 1 (r1,r2) and 2 (r3,r4)
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            coloringArtworks = TestCourseFixtures.sampleColoringArtworks,
        )
        val tts = FakeTtsSpeaker()
        val viewModel = ColoringCanvasViewModel(artwork.id, repository, tts)
        advanceUntilIdle()

        val loaded = viewModel.uiState.value
        assertFalse(loaded.isLoading)
        assertEquals(ColoringPlayMode.BY_RADICAL, loaded.playMode)
        assertFalse(loaded.highlightActiveRegions)
        assertEquals(1, loaded.selectedColorNumber)

        // Wrong tap shows gentle hint pill without modifying filled regions or streak.
        assertFalse(viewModel.onRegionInteracted("r3", isGlideDrag = false))
        assertNotNull(viewModel.uiState.value.wrongTapPill)
        assertTrue(viewModel.uiState.value.filledRegionIds.isEmpty())
        assertEquals(0, repository.progress.first().studyStreak.currentStreak)

        // Wrong drag during glide-fill suppresses pill popup.
        viewModel.dismissWrongTapPill()
        assertFalse(viewModel.onRegionInteracted("r3", isGlideDrag = true))
        assertNull(viewModel.uiState.value.wrongTapPill)

        // Fill both regions of color 1 -> speaks TTS twice, persists streak, auto-advances to color 2.
        assertTrue(viewModel.onRegionInteracted("r1", isGlideDrag = false))
        assertTrue(viewModel.onRegionInteracted("r2", isGlideDrag = true))
        advanceUntilIdle()

        val midState = viewModel.uiState.value
        assertEquals(setOf("r1", "r2"), midState.filledRegionIds)
        assertEquals(setOf(1), midState.completedColorNumbers)
        assertEquals(50, midState.completionPercent)
        assertEquals(2, midState.selectedColorNumber)
        assertEquals(2, tts.spokenCalls.size)
        assertEquals(1, repository.progress.first().studyStreak.currentStreak)

        // Disable sound -> subsequent correct fills stay silent.
        viewModel.toggleSoundEnabled()
        assertTrue(viewModel.onRegionInteracted("r3", isGlideDrag = false))
        assertEquals(2, tts.spokenCalls.size)

        // Complete artwork -> 100% and reset restores 0%.
        assertTrue(viewModel.onRegionInteracted("r4", isGlideDrag = false))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isCompleted)
        assertEquals(100, viewModel.uiState.value.completionPercent)

        viewModel.resetArtwork()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isCompleted)
        assertTrue(viewModel.uiState.value.filledRegionIds.isEmpty())
        assertEquals(0, viewModel.uiState.value.completionPercent)
        assertEquals(1, viewModel.uiState.value.selectedColorNumber)
    }

    @Test
    fun switchingPlayModesPreservesFilledRegionsAndUpdatesDefaultHighlight() = runTest {
        val artwork = TestCourseFixtures.sampleColoringArtworks.first()
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            coloringArtworks = TestCourseFixtures.sampleColoringArtworks,
        )
        val tts = FakeTtsSpeaker()
        val viewModel = ColoringCanvasViewModel(artwork.id, repository, tts)
        advanceUntilIdle()

        viewModel.onRegionInteracted("r1", isGlideDrag = false)
        advanceUntilIdle()

        viewModel.selectPlayMode(ColoringPlayMode.RELAX_NUMBER)
        advanceUntilIdle()
        assertEquals(ColoringPlayMode.RELAX_NUMBER, viewModel.uiState.value.playMode)
        assertTrue(viewModel.uiState.value.highlightActiveRegions)
        assertEquals(setOf("r1"), viewModel.uiState.value.filledRegionIds)
        assertEquals("1", viewModel.uiState.value.assignment?.regionLabels?.get("r1")?.canvasLabel)

        viewModel.selectPlayMode(ColoringPlayMode.BY_VOCAB)
        advanceUntilIdle()
        assertEquals(ColoringPlayMode.BY_VOCAB, viewModel.uiState.value.playMode)
        assertFalse(viewModel.uiState.value.highlightActiveRegions)
        assertEquals(setOf("r1"), viewModel.uiState.value.filledRegionIds)

        // Hint selects an unfilled region of the active color.
        viewModel.requestHint()
        assertEquals("r2", viewModel.uiState.value.activeHintTarget?.region?.id)

        // Not-found artwork & onCleared stops TTS without releasing singleton.
        val missingVm = ColoringCanvasViewModel("does_not_exist", repository, tts)
        advanceUntilIdle()
        assertTrue(missingVm.uiState.value.isNotFound)

        val clearMethod = androidx.lifecycle.ViewModel::class.java.getDeclaredMethod("clear\$lifecycle_viewmodel_release")
        clearMethod.isAccessible = true
        clearMethod.invoke(viewModel)
        assertEquals(1, tts.stopCount)
        assertEquals(0, tts.releaseCount)
    }
}
