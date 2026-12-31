package com.hskflashcard.ui.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    @Test
    fun resolveWindowLayoutHandlesAllFourClassesAndBoundaries() {
        // COVER: width < 500 && height < 480
        assertEquals(AppWindowLayout.COVER, resolveWindowLayout(widthDp = 412, heightDp = 380))
        assertEquals(AppWindowLayout.COVER, resolveWindowLayout(widthDp = 499, heightDp = 479))

        // Boundary at width = 500 or height = 480 leaves COVER -> COMPACT
        assertEquals(AppWindowLayout.COMPACT, resolveWindowLayout(widthDp = 500, heightDp = 479))
        assertEquals(AppWindowLayout.COMPACT, resolveWindowLayout(widthDp = 499, heightDp = 480))
        assertEquals(AppWindowLayout.COMPACT, resolveWindowLayout(widthDp = 360, heightDp = 800))
        assertEquals(AppWindowLayout.COMPACT, resolveWindowLayout(widthDp = 599, heightDp = 800))

        // MEDIUM: 600 <= width < 840 (even if height < 480)
        assertEquals(AppWindowLayout.MEDIUM, resolveWindowLayout(widthDp = 600, heightDp = 800))
        assertEquals(AppWindowLayout.MEDIUM, resolveWindowLayout(widthDp = 600, heightDp = 400))
        assertEquals(AppWindowLayout.MEDIUM, resolveWindowLayout(widthDp = 839, heightDp = 1000))

        // EXPANDED: width >= 840
        assertEquals(AppWindowLayout.EXPANDED, resolveWindowLayout(widthDp = 840, heightDp = 600))
        assertEquals(AppWindowLayout.EXPANDED, resolveWindowLayout(widthDp = 1200, heightDp = 800))
    }

    @Test
    fun gridColumnsAndFeatureFlagsMatchEachWindowLayout() {
        assertEquals(1, homeLessonColumns(AppWindowLayout.COVER))
        assertEquals(1, homeLessonColumns(AppWindowLayout.COMPACT))
        assertEquals(2, homeLessonColumns(AppWindowLayout.MEDIUM))
        assertEquals(3, homeLessonColumns(AppWindowLayout.EXPANDED))

        assertEquals(1, catalogGridColumns(AppWindowLayout.COVER))
        assertEquals(1, catalogGridColumns(AppWindowLayout.COMPACT))
        assertEquals(1, catalogGridColumns(AppWindowLayout.MEDIUM))
        assertEquals(2, catalogGridColumns(AppWindowLayout.EXPANDED))

        assertEquals(1, coloringGalleryColumns(AppWindowLayout.COVER))
        assertEquals(2, coloringGalleryColumns(AppWindowLayout.COMPACT))
        assertEquals(2, coloringGalleryColumns(AppWindowLayout.MEDIUM))
        assertEquals(3, coloringGalleryColumns(AppWindowLayout.EXPANDED))

        assertFalse(supportsSplitFlashcardScratchpad(AppWindowLayout.COVER))
        assertFalse(supportsSplitFlashcardScratchpad(AppWindowLayout.COMPACT))
        assertFalse(supportsSplitFlashcardScratchpad(AppWindowLayout.MEDIUM))
        assertTrue(supportsSplitFlashcardScratchpad(AppWindowLayout.EXPANDED))

        assertFalse(supportsSplitColoringWorkspace(AppWindowLayout.COVER))
        assertFalse(supportsSplitColoringWorkspace(AppWindowLayout.COMPACT))
        assertFalse(supportsSplitColoringWorkspace(AppWindowLayout.MEDIUM))
        assertTrue(supportsSplitColoringWorkspace(AppWindowLayout.EXPANDED))

        assertTrue(shouldUseQuizTwoByTwoGrid(AppWindowLayout.COVER))
        assertFalse(shouldUseQuizTwoByTwoGrid(AppWindowLayout.COMPACT))
        assertFalse(shouldUseQuizTwoByTwoGrid(AppWindowLayout.MEDIUM))
        assertTrue(shouldUseQuizTwoByTwoGrid(AppWindowLayout.EXPANDED))

        assertTrue(isNarrowCompactWidth(360))
        assertTrue(isNarrowCompactWidth(380))
        assertFalse(isNarrowCompactWidth(381))
    }
}
