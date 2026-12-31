package com.hskflashcard.widget

import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.data.model.VocabWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardWidgetLogicTest {

    private fun word(id: String, hanzi: String, pinyin: String, meaningVi: String) = VocabWord(
        id = id,
        hanzi = hanzi,
        hanViet = "HV-$id",
        pinyin = pinyin,
        meaningVi = meaningVi,
        exampleHanzi = "$hanzi。",
        examplePinyin = pinyin,
        exampleVi = meaningVi,
    )

    private val hsk1 = CourseData(
        level = "HSK 1",
        version = "HSK 3.0",
        lessons = listOf(
            Lesson(
                id = "h1_l1",
                lessonNumber = 1,
                titleHanzi = "你好",
                titlePinyin = "Nǐ hǎo",
                titleVi = "Xin chào",
                vocabularies = listOf(
                    word("h1_v1", "你好", "nǐ hǎo", "Xin chào"),
                    word("h1_v2", "谢谢", "xièxie", "Cảm ơn"),
                ),
            ),
        ),
    )

    private val hsk2 = CourseData(
        level = "HSK 2",
        version = "HSK 3.0",
        lessons = listOf(
            Lesson(
                id = "h2_l1",
                lessonNumber = 1,
                titleHanzi = "旅游",
                titlePinyin = "Lǚyóu",
                titleVi = "Du lịch",
                vocabularies = listOf(
                    word("h2_v1", "旅游", "lǚyóu", "Du lịch"),
                    word("h2_v2", "觉得", "juéde", "Cảm thấy"),
                ),
            ),
        ),
    )

    private val courses = mapOf("hsk1" to hsk1, "hsk2" to hsk2)

    @Test
    fun selectsDeckInPriorityOrderDueThenStarredThenSelectedLevelWithFallback() {
        val today = 20_010L

        // 1. Due SRS cards win across all levels and sort earliest due day first.
        val withDue = CourseProgress(
            starredVocabIds = setOf("h2_v2"),
            srsStates = mapOf(
                "h1_v1" to SrsCardState("h1_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_010L),
                "h2_v1" to SrsCardState("h2_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_008L),
                "h1_v2" to SrsCardState("h1_v2", intervalDays = 3, repetitions = 1, nextReviewEpochDay = 20_013L),
                "missing_v" to SrsCardState("missing_v", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_001L),
            ),
            studyStreak = StudyStreakState(currentStreak = 4, longestStreak = 7, lastStudyEpochDay = 20_009L),
        )
        val dueDisplay = FlashcardWidgetLogic.resolveDisplayState(
            coursesByLevelId = courses,
            selectedLevelId = "hsk1",
            progress = withDue,
            todayEpochDay = today,
            prefsState = WidgetUiPrefsState(),
        )
        assertEquals(WidgetDeckKind.DUE, dueDisplay.sourceKind)
        assertEquals("2 đến hạn", dueDisplay.sourceLabel)
        assertEquals("h2_v1", dueDisplay.word?.id)
        assertEquals(4, dueDisplay.streakDays)

        // 2. When no cards are due, falls back to cross-level starred words.
        val withStarred = CourseProgress(
            starredVocabIds = setOf("h1_v2", "h2_v2"),
            srsStates = mapOf(
                "h1_v1" to SrsCardState("h1_v1", intervalDays = 3, repetitions = 1, nextReviewEpochDay = 20_013L),
            ),
            studyStreak = StudyStreakState(currentStreak = 4, longestStreak = 7, lastStudyEpochDay = 20_000L),
        )
        val starredDisplay = FlashcardWidgetLogic.resolveDisplayState(
            coursesByLevelId = courses,
            selectedLevelId = "hsk1",
            progress = withStarred,
            todayEpochDay = today,
            prefsState = WidgetUiPrefsState(),
        )
        assertEquals(WidgetDeckKind.STARRED, starredDisplay.sourceKind)
        assertEquals("Từ khó", starredDisplay.sourceLabel)
        assertEquals("h1_v2", starredDisplay.word?.id)
        assertEquals(0, starredDisplay.streakDays) // Expired streak > 1 day gap.

        // 3. When neither due nor starred exists, uses selectedLevelId (or falls back to hsk1).
        val level2Display = FlashcardWidgetLogic.resolveDisplayState(
            coursesByLevelId = courses,
            selectedLevelId = "hsk2",
            progress = CourseProgress(),
            todayEpochDay = today,
            prefsState = WidgetUiPrefsState(),
        )
        assertEquals(WidgetDeckKind.LEVEL, level2Display.sourceKind)
        assertEquals("HSK 2", level2Display.sourceLabel)
        assertEquals("h2_v1", level2Display.word?.id)

        val fallbackDisplay = FlashcardWidgetLogic.resolveDisplayState(
            coursesByLevelId = courses,
            selectedLevelId = "hsk4", // Unavailable level -> fallback hsk1
            progress = CourseProgress(),
            todayEpochDay = today,
            prefsState = WidgetUiPrefsState(),
        )
        assertEquals(WidgetDeckKind.LEVEL, fallbackDisplay.sourceKind)
        assertEquals("HSK 1", fallbackDisplay.sourceLabel)
        assertEquals("h1_v1", fallbackDisplay.word?.id)
    }

    @Test
    fun flipAndNextRotateCleanlyAndResetFlippedState() {
        val today = 20_010L
        val progress = CourseProgress()

        val initial = FlashcardWidgetLogic.resolveDisplayState(
            coursesByLevelId = mapOf("hsk1" to hsk1),
            selectedLevelId = "hsk1",
            progress = progress,
            todayEpochDay = today,
            prefsState = WidgetUiPrefsState(),
        )
        assertEquals("h1_v1", initial.word?.id)
        assertFalse(initial.isFlipped)

        val flipped = FlashcardWidgetLogic.applyFlip(
            coursesByLevelId = mapOf("hsk1" to hsk1),
            selectedLevelId = "hsk1",
            progress = progress,
            todayEpochDay = today,
            prefsState = initial.persistedState,
        )
        assertEquals("h1_v1", flipped.word?.id)
        assertTrue(flipped.isFlipped)

        // Preserves flipped state on routine update when card stays in deck.
        val afterUpdate = FlashcardWidgetLogic.resolveDisplayState(
            coursesByLevelId = mapOf("hsk1" to hsk1),
            selectedLevelId = "hsk1",
            progress = progress,
            todayEpochDay = today,
            prefsState = flipped.persistedState,
        )
        assertTrue(afterUpdate.isFlipped)

        // NEXT advances and resets isFlipped to false.
        val next1 = FlashcardWidgetLogic.applyNext(
            coursesByLevelId = mapOf("hsk1" to hsk1),
            selectedLevelId = "hsk1",
            progress = progress,
            todayEpochDay = today,
            prefsState = flipped.persistedState,
        )
        assertEquals("h1_v2", next1.word?.id)
        assertFalse(next1.isFlipped)

        // Wraps around cleanly back to first card.
        val wrapped = FlashcardWidgetLogic.applyNext(
            coursesByLevelId = mapOf("hsk1" to hsk1),
            selectedLevelId = "hsk1",
            progress = progress,
            todayEpochDay = today,
            prefsState = next1.persistedState,
        )
        assertEquals("h1_v1", wrapped.word?.id)
        assertFalse(wrapped.isFlipped)

        // Stale currentVocabId resets isFlipped to false on fallback.
        val staleResolved = FlashcardWidgetLogic.resolveDisplayState(
            coursesByLevelId = mapOf("hsk1" to hsk1),
            selectedLevelId = "hsk1",
            progress = progress,
            todayEpochDay = today,
            prefsState = WidgetUiPrefsState(currentVocabId = "deleted_word", isFlipped = true, rotationOffset = 1),
        )
        assertEquals("h1_v2", staleResolved.word?.id)
        assertFalse(staleResolved.isFlipped)
    }

    @Test
    fun applyAfterMarkGoodAdvancesWithoutGettingStuckInDueStarredOrLevel() {
        val today = 20_010L

        // Case A: Card exits DUE -> shows next DUE card and resets flip.
        val afterDueMark = CourseProgress(
            srsStates = mapOf(
                "h1_v1" to SrsCardState("h1_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_011L),
                "h2_v1" to SrsCardState("h2_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_010L),
            ),
        )
        val nextDue = FlashcardWidgetLogic.applyAfterMarkGood(
            markedVocabId = "h1_v1",
            coursesByLevelId = courses,
            selectedLevelId = "hsk1",
            updatedProgress = afterDueMark,
            todayEpochDay = today,
            previousPrefsState = WidgetUiPrefsState(currentVocabId = "h1_v1", isFlipped = true, rotationOffset = 0),
        )
        assertEquals(WidgetDeckKind.DUE, nextDue.sourceKind)
        assertEquals("h2_v1", nextDue.word?.id)
        assertFalse(nextDue.isFlipped)

        // Case B: Card stays in STARRED -> advances to next starred card instead of repeating.
        val starredProgress = CourseProgress(
            starredVocabIds = setOf("h1_v1", "h1_v2"),
            srsStates = mapOf(
                "h1_v1" to SrsCardState("h1_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_011L),
            ),
        )
        val nextStarred = FlashcardWidgetLogic.applyAfterMarkGood(
            markedVocabId = "h1_v1",
            coursesByLevelId = courses,
            selectedLevelId = "hsk1",
            updatedProgress = starredProgress,
            todayEpochDay = today,
            previousPrefsState = WidgetUiPrefsState(currentVocabId = "h1_v1", isFlipped = true, rotationOffset = 0),
        )
        assertEquals(WidgetDeckKind.STARRED, nextStarred.sourceKind)
        assertEquals("h1_v2", nextStarred.word?.id)
        assertFalse(nextStarred.isFlipped)

        // Case C: Card stays in LEVEL -> advances to next level word instead of repeating.
        val levelProgress = CourseProgress(
            srsStates = mapOf(
                "h1_v1" to SrsCardState("h1_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_011L),
            ),
        )
        val nextLevel = FlashcardWidgetLogic.applyAfterMarkGood(
            markedVocabId = "h1_v1",
            coursesByLevelId = mapOf("hsk1" to hsk1),
            selectedLevelId = "hsk1",
            updatedProgress = levelProgress,
            todayEpochDay = today,
            previousPrefsState = WidgetUiPrefsState(currentVocabId = "h1_v1", isFlipped = true, rotationOffset = 0),
        )
        assertEquals(WidgetDeckKind.LEVEL, nextLevel.sourceKind)
        assertEquals("h1_v2", nextLevel.word?.id)
        assertFalse(nextLevel.isFlipped)
    }

    @Test
    fun emptyCoursesAreHandledSafelyAcrossAllActions() {
        val prefs = WidgetUiPrefsState(currentVocabId = "old", isFlipped = true, rotationOffset = 3)
        val progress = CourseProgress(
            studyStreak = StudyStreakState(currentStreak = 2, longestStreak = 2, lastStudyEpochDay = 20_010L),
        )

        val resolved = FlashcardWidgetLogic.resolveDisplayState(emptyMap(), "hsk1", progress, 20_010L, prefs)
        val flipped = FlashcardWidgetLogic.applyFlip(emptyMap(), "hsk1", progress, 20_010L, prefs)
        val next = FlashcardWidgetLogic.applyNext(emptyMap(), "hsk1", progress, 20_010L, prefs)
        val marked = FlashcardWidgetLogic.applyAfterMarkGood("old", emptyMap(), "hsk1", progress, 20_010L, prefs)

        listOf(resolved, flipped, next, marked).forEach { state ->
            assertEquals(WidgetDeckKind.EMPTY, state.sourceKind)
            assertNull(state.word)
            assertFalse(state.isFlipped)
            assertEquals(2, state.streakDays)
            assertEquals(WidgetUiPrefsState(), state.persistedState)
        }
    }
}
