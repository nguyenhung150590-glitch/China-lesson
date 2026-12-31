package com.hskflashcard.domain.srs

import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.SrsRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrsSchedulerTest {

    private val today = 20_000L

    @Test
    fun newCardSchedulingMatchesSm2RulesForAllRatings() {
        val again = SrsScheduler.schedule(null, "v1", SrsRating.AGAIN, today)
        assertEquals(0, again.repetitions)
        assertEquals(1, again.intervalDays)
        assertEquals(2.3, again.easeFactor, 0.0001)
        assertEquals(today, again.nextReviewEpochDay)

        val hard = SrsScheduler.schedule(null, "v1", SrsRating.HARD, today)
        assertEquals(1, hard.repetitions)
        assertEquals(1, hard.intervalDays)
        assertEquals(2.35, hard.easeFactor, 0.0001)
        assertEquals(today + 1, hard.nextReviewEpochDay)

        val good = SrsScheduler.schedule(null, "v1", SrsRating.GOOD, today)
        assertEquals(1, good.repetitions)
        assertEquals(1, good.intervalDays)
        assertEquals(2.5, good.easeFactor, 0.0001)
        assertEquals(today + 1, good.nextReviewEpochDay)

        val easy = SrsScheduler.schedule(null, "v1", SrsRating.EASY, today)
        assertEquals(1, easy.repetitions)
        assertEquals(4, easy.intervalDays)
        assertEquals(2.65, easy.easeFactor, 0.0001)
        assertEquals(today + 4, easy.nextReviewEpochDay)
    }

    @Test
    fun secondAndSubsequentRepetitionsScaleIntervalsProperly() {
        val afterOneRep = SrsCardState(
            vocabId = "v1",
            intervalDays = 1,
            easeFactor = 2.5,
            repetitions = 1,
            nextReviewEpochDay = today,
        )

        val hardRep1 = SrsScheduler.schedule(afterOneRep, "v1", SrsRating.HARD, today)
        assertEquals(1, hardRep1.repetitions)
        assertEquals(2, hardRep1.intervalDays)
        assertEquals(2.35, hardRep1.easeFactor, 0.0001)
        assertEquals(today + 2, hardRep1.nextReviewEpochDay)

        val goodRep1 = SrsScheduler.schedule(afterOneRep, "v1", SrsRating.GOOD, today)
        assertEquals(2, goodRep1.repetitions)
        assertEquals(6, goodRep1.intervalDays)
        assertEquals(2.5, goodRep1.easeFactor, 0.0001)
        assertEquals(today + 6, goodRep1.nextReviewEpochDay)

        val easyRep1 = SrsScheduler.schedule(afterOneRep, "v1", SrsRating.EASY, today)
        assertEquals(2, easyRep1.repetitions)
        assertEquals(10, easyRep1.intervalDays)
        assertEquals(2.65, easyRep1.easeFactor, 0.0001)
        assertEquals(today + 10, easyRep1.nextReviewEpochDay)

        val afterTwoReps = goodRep1
        val hardRep2 = SrsScheduler.schedule(afterTwoReps, "v1", SrsRating.HARD, today)
        assertEquals(2, hardRep2.repetitions)
        assertEquals(7, hardRep2.intervalDays)
        assertEquals(today + 7, hardRep2.nextReviewEpochDay)

        val goodRep2 = SrsScheduler.schedule(afterTwoReps, "v1", SrsRating.GOOD, today)
        assertEquals(3, goodRep2.repetitions)
        assertEquals(15, goodRep2.intervalDays)
        assertEquals(today + 15, goodRep2.nextReviewEpochDay)

        val easyRep2 = SrsScheduler.schedule(afterTwoReps, "v1", SrsRating.EASY, today)
        assertEquals(3, easyRep2.repetitions)
        assertEquals(20, easyRep2.intervalDays)
        assertEquals(today + 20, easyRep2.nextReviewEpochDay)
    }

    @Test
    fun easeFactorNeverDropsBelowMinimum() {
        var state: SrsCardState? = SrsCardState(
            vocabId = "v1",
            intervalDays = 10,
            easeFactor = 1.4,
            repetitions = 3,
            nextReviewEpochDay = today,
        )

        repeat(10) {
            state = SrsScheduler.schedule(state, "v1", SrsRating.AGAIN, today)
            assertTrue(state!!.easeFactor >= SrsScheduler.MIN_EASE_FACTOR)
            assertEquals(0, state!!.repetitions)
            assertEquals(1, state!!.intervalDays)
            assertEquals(today, state!!.nextReviewEpochDay)
        }

        repeat(5) {
            state = SrsScheduler.schedule(state, "v1", SrsRating.HARD, today)
            assertEquals(SrsScheduler.MIN_EASE_FACTOR, state!!.easeFactor, 0.0001)
        }
    }

    @Test
    fun previewLabelMatchesScheduledIntervalAndAgainText() {
        assertEquals("Lặp lại", SrsScheduler.previewLabel(null, SrsRating.AGAIN))
        assertEquals("1 ngày", SrsScheduler.previewLabel(null, SrsRating.HARD))
        assertEquals("1 ngày", SrsScheduler.previewLabel(null, SrsRating.GOOD))
        assertEquals("4 ngày", SrsScheduler.previewLabel(null, SrsRating.EASY))

        val rep1 = SrsCardState("v1", intervalDays = 1, easeFactor = 2.5, repetitions = 1, nextReviewEpochDay = today)
        assertEquals("Lặp lại", SrsScheduler.previewLabel(rep1, SrsRating.AGAIN))
        assertEquals("2 ngày", SrsScheduler.previewLabel(rep1, SrsRating.HARD))
        assertEquals("6 ngày", SrsScheduler.previewLabel(rep1, SrsRating.GOOD))
        assertEquals("10 ngày", SrsScheduler.previewLabel(rep1, SrsRating.EASY))
    }
}
