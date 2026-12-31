package com.hskflashcard.ui.writing

import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.WritingBrushMode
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
class WritingPadViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun sampleStroke(y: Float): WritingStroke = WritingStroke(
        points = listOf(
            NormalizedStrokePoint(0.1f, y),
            NormalizedStrokePoint(0.9f, y),
        ),
        brushMode = WritingBrushMode.CALLIGRAPHY,
        inkColor = WritingInkColor.DEFAULT,
        isStylus = true,
    )

    @Test
    fun keepsSeparateStrokesPerCharacterAndIsolatesUndoClearAndErase() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = WritingPadViewModel(
            target = WritingTarget(hanzi = "你好", pinyin = "nǐ hǎo", meaningVi = "Xin chào"),
            courseRepository = repository,
            ttsSpeaker = tts,
        )
        advanceUntilIdle()

        assertEquals(listOf("你", "好"), viewModel.uiState.value.characters)
        assertTrue(viewModel.uiState.value.hasMultipleCharacters)

        val strokeA = sampleStroke(0.2f)
        val strokeB = sampleStroke(0.6f)
        val strokeC = sampleStroke(0.4f)

        viewModel.commitStroke(strokeA)
        viewModel.commitStroke(strokeB)
        viewModel.selectCharacter(1)
        viewModel.commitStroke(strokeC)

        assertEquals(listOf(strokeC), viewModel.uiState.value.currentStrokes)
        viewModel.clearCurrentCharacter()
        assertTrue(viewModel.uiState.value.currentStrokes.isEmpty())

        viewModel.selectCharacter(0)
        assertEquals(listOf(strokeA, strokeB), viewModel.uiState.value.currentStrokes)

        viewModel.eraseAt(NormalizedStrokePoint(0.5f, 0.2f))
        assertEquals(listOf(strokeB), viewModel.uiState.value.currentStrokes)

        viewModel.undo()
        assertTrue(viewModel.uiState.value.currentStrokes.isEmpty())
    }

    @Test
    fun stylusDetectionSuggestsOnceAndAcceptingPersistsStylusOnlyPreference() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialWritingStylusOnly = false,
            initialWritingBrushMode = WritingBrushMode.CALLIGRAPHY,
        )
        val tts = FakeTtsSpeaker()
        val viewModel = WritingPadViewModel(
            target = WritingTarget(hanzi = "亻人", pinyin = "rén", ttsText = "人"),
            courseRepository = repository,
            ttsSpeaker = tts,
        )
        advanceUntilIdle()

        viewModel.onStylusDetected()
        assertTrue(viewModel.uiState.value.showStylusOnlySuggestion)

        viewModel.dismissStylusOnlySuggestion()
        assertFalse(viewModel.uiState.value.showStylusOnlySuggestion)

        // Does not nag again in the same session.
        viewModel.onStylusDetected()
        assertFalse(viewModel.uiState.value.showStylusOnlySuggestion)

        viewModel.acceptStylusOnlySuggestion()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.stylusOnlyMode)
        assertTrue(repository.writingStylusOnly.first())

        viewModel.toggleBrushMode()
        advanceUntilIdle()
        assertEquals(WritingBrushMode.PEN, viewModel.uiState.value.brushMode)
        assertEquals(WritingBrushMode.PEN, repository.writingBrushMode.first())

        viewModel.speakWordNormal()
        viewModel.speakWordSlow()
        assertEquals(
            listOf(
                SpokenCall("人", TtsSpeaker.NORMAL_SPEECH_RATE),
                SpokenCall("人", TtsSpeaker.SLOW_SPEECH_RATE),
            ),
            tts.spokenCalls,
        )
    }
}
