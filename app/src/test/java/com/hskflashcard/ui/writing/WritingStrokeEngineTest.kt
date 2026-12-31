package com.hskflashcard.ui.writing

import com.hskflashcard.data.model.WritingBrushMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WritingStrokeEngineTest {

    @Test
    fun normalizePointClampsCoordinatesAndHandlesInvalidSizeAndPressure() {
        val normalized = WritingStrokeEngine.normalizePoint(
            xPx = 150f,
            yPx = 450f,
            canvasSizePx = 300f,
            pressure = 0.8f,
            timestampMillis = 123L,
        )
        assertEquals(0.5f, normalized.x, 1e-5f)
        assertEquals(1.0f, normalized.y, 1e-5f)
        assertEquals(0.8f, normalized.pressure, 1e-5f)
        assertEquals(123L, normalized.timestampMillis)

        val negative = WritingStrokeEngine.normalizePoint(
            xPx = -20f,
            yPx = 10f,
            canvasSizePx = 200f,
            pressure = 0f,
        )
        assertEquals(0f, negative.x, 1e-5f)
        assertEquals(0.05f, negative.y, 1e-5f)
        assertEquals(WritingStrokeEngine.DEFAULT_PRESSURE, negative.pressure, 1e-5f)

        val zeroCanvas = WritingStrokeEngine.normalizePoint(
            xPx = 10f,
            yPx = 20f,
            canvasSizePx = 0f,
            pressure = Float.NaN,
        )
        assertEquals(0.5f, zeroCanvas.x, 1e-5f)
        assertEquals(0.5f, zeroCanvas.y, 1e-5f)
        assertEquals(WritingStrokeEngine.DEFAULT_PRESSURE, zeroCanvas.pressure, 1e-5f)
    }

    @Test
    fun pointerFilteringAppliesPalmRejectionAndStylusSuggestion() {
        // Stylus-only OFF: accepts touch, stylus, other; treats eraser separately.
        assertTrue(WritingStrokeEngine.shouldAcceptDrawing(WritingPointerInputType.TOUCH, stylusOnlyMode = false))
        assertTrue(WritingStrokeEngine.shouldAcceptDrawing(WritingPointerInputType.STYLUS, stylusOnlyMode = false))
        assertFalse(WritingStrokeEngine.shouldAcceptDrawing(WritingPointerInputType.ERASER, stylusOnlyMode = false))
        assertTrue(WritingStrokeEngine.isEraser(WritingPointerInputType.ERASER))
        assertFalse(WritingStrokeEngine.shouldIgnorePointer(WritingPointerInputType.TOUCH, stylusOnlyMode = false))

        // Stylus-only ON: rejects touch/other, accepts stylus and eraser.
        assertFalse(WritingStrokeEngine.shouldAcceptDrawing(WritingPointerInputType.TOUCH, stylusOnlyMode = true))
        assertTrue(WritingStrokeEngine.shouldIgnorePointer(WritingPointerInputType.TOUCH, stylusOnlyMode = true))
        assertFalse(WritingStrokeEngine.shouldAcceptDrawing(WritingPointerInputType.OTHER, stylusOnlyMode = true))
        assertTrue(WritingStrokeEngine.shouldAcceptDrawing(WritingPointerInputType.STYLUS, stylusOnlyMode = true))
        assertFalse(WritingStrokeEngine.shouldIgnorePointer(WritingPointerInputType.ERASER, stylusOnlyMode = true))

        // Suggestion triggers once for stylus when stylusOnlyMode is OFF.
        assertTrue(
            WritingStrokeEngine.shouldSuggestStylusOnly(
                pointerType = WritingPointerInputType.STYLUS,
                stylusOnlyMode = false,
                alreadySuggestedInSession = false,
            ),
        )
        assertFalse(
            WritingStrokeEngine.shouldSuggestStylusOnly(
                pointerType = WritingPointerInputType.STYLUS,
                stylusOnlyMode = true,
                alreadySuggestedInSession = false,
            ),
        )
        assertFalse(
            WritingStrokeEngine.shouldSuggestStylusOnly(
                pointerType = WritingPointerInputType.STYLUS,
                stylusOnlyMode = false,
                alreadySuggestedInSession = true,
            ),
        )
        assertFalse(
            WritingStrokeEngine.shouldSuggestStylusOnly(
                pointerType = WritingPointerInputType.TOUCH,
                stylusOnlyMode = false,
                alreadySuggestedInSession = false,
            ),
        )
    }

    @Test
    fun computeStrokeWidthDiffersBetweenPenAndCalligraphyModes() {
        val penLow = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = 12f,
            brushMode = WritingBrushMode.PEN,
            pressure = 0.1f,
            normalizedVelocity = 3.0f,
            isStylus = true,
        )
        val penHigh = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = 12f,
            brushMode = WritingBrushMode.PEN,
            pressure = 1.0f,
            normalizedVelocity = 0.0f,
            isStylus = true,
        )
        assertEquals(12f, penLow, 1e-5f)
        assertEquals(12f, penHigh, 1e-5f)

        val stylusLight = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = 12f,
            brushMode = WritingBrushMode.CALLIGRAPHY,
            pressure = 0.15f,
            normalizedVelocity = 0.5f,
            isStylus = true,
        )
        val stylusHeavy = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = 12f,
            brushMode = WritingBrushMode.CALLIGRAPHY,
            pressure = 0.95f,
            normalizedVelocity = 0.5f,
            isStylus = true,
        )
        assertTrue(stylusHeavy > stylusLight)

        val touchSlow = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = 12f,
            brushMode = WritingBrushMode.CALLIGRAPHY,
            pressure = 0.5f,
            normalizedVelocity = 0.1f,
            isStylus = false,
        )
        val touchFast = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = 12f,
            brushMode = WritingBrushMode.CALLIGRAPHY,
            pressure = 0.5f,
            normalizedVelocity = 3.0f,
            isStylus = false,
        )
        assertTrue(touchSlow > touchFast)

        val smoothed = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = 12f,
            brushMode = WritingBrushMode.CALLIGRAPHY,
            pressure = 1.0f,
            normalizedVelocity = 0f,
            isStylus = true,
            previousWidthPx = stylusLight,
        )
        assertTrue(smoothed > stylusLight && smoothed < stylusHeavy)
    }

    @Test
    fun undoClearAndEraserHitTestingWorkOnNormalizedStrokes() {
        val horizontalStroke = WritingStroke(
            points = listOf(
                NormalizedStrokePoint(0.1f, 0.2f),
                NormalizedStrokePoint(0.9f, 0.2f),
            ),
            brushMode = WritingBrushMode.PEN,
            inkColor = WritingInkColor.DEFAULT,
        )
        val dotStroke = WritingStroke(
            points = listOf(NormalizedStrokePoint(0.8f, 0.8f)),
            brushMode = WritingBrushMode.CALLIGRAPHY,
            inkColor = WritingInkColor.CRIMSON,
        )
        val strokes = listOf(horizontalStroke, dotStroke)

        // Eraser near middle of horizontal segment removes only that stroke.
        val afterEraseSegment = WritingStrokeEngine.eraseIntersectingStrokes(
            strokes = strokes,
            eraserPoint = NormalizedStrokePoint(0.5f, 0.22f),
            hitRadiusNormalized = 0.04f,
        )
        assertEquals(listOf(dotStroke), afterEraseSegment)

        // Eraser far away leaves both strokes untouched.
        val afterMiss = WritingStrokeEngine.eraseIntersectingStrokes(
            strokes = strokes,
            eraserPoint = NormalizedStrokePoint(0.2f, 0.8f),
            hitRadiusNormalized = 0.04f,
        )
        assertEquals(strokes, afterMiss)

        // Eraser touching dot stroke removes it.
        val afterEraseDot = WritingStrokeEngine.eraseIntersectingStrokes(
            strokes = afterEraseSegment,
            eraserPoint = NormalizedStrokePoint(0.82f, 0.81f),
            hitRadiusNormalized = 0.04f,
        )
        assertTrue(afterEraseDot.isEmpty())

        assertEquals(listOf(horizontalStroke), WritingStrokeEngine.undoLastStroke(strokes))
        assertTrue(WritingStrokeEngine.clearStrokes().isEmpty())
    }

    @Test
    fun extractPracticeCharactersRemovesPunctuationAndKeepsRepeatedHanzi() {
        assertEquals(listOf("你", "好"), WritingStrokeEngine.extractPracticeCharacters(" 你 好！"))
        assertEquals(listOf("爸", "爸"), WritingStrokeEngine.extractPracticeCharacters("爸爸"))
        assertEquals(listOf("心", "忄"), WritingStrokeEngine.extractPracticeCharacters("心/忄"))
        assertTrue(WritingStrokeEngine.extractPracticeCharacters(" , 。 ").isEmpty())
    }
}
