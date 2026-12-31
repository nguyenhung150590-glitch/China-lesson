package com.hskflashcard.domain.srs

import com.hskflashcard.data.model.StudyStreakState
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {

    @Test
    fun recordsFirstDaySameDayConsecutiveGapAndBackwardsClock() {
        var today = 20_000L
        val calculator = StreakCalculator { today }

        // First study day
        val day1 = calculator.recordActivity(StudyStreakState())
        assertEquals(StudyStreakState(currentStreak = 1, longestStreak = 1, lastStudyEpochDay = 20_000L), day1)

        // Same day activity keeps streak unchanged
        val sameDay = calculator.recordActivity(day1)
        assertEquals(day1, sameDay)

        // Clock moved backwards keeps state unchanged
        today = 19_999L
        val backwards = calculator.recordActivity(day1)
        assertEquals(day1, backwards)

        // Consecutive days increment current and longest
        today = 20_001L
        val day2 = calculator.recordActivity(day1)
        assertEquals(StudyStreakState(currentStreak = 2, longestStreak = 2, lastStudyEpochDay = 20_001L), day2)

        today = 20_002L
        val day3 = calculator.recordActivity(day2)
        assertEquals(StudyStreakState(currentStreak = 3, longestStreak = 3, lastStudyEpochDay = 20_002L), day3)

        // Missing at least one full day resets current to 1 while preserving longest
        today = 20_004L
        val afterGap = calculator.recordActivity(day3)
        assertEquals(StudyStreakState(currentStreak = 1, longestStreak = 3, lastStudyEpochDay = 20_004L), afterGap)
    }

    @Test
    fun effectiveCurrentStreakDropsToZeroOnlyAfterMissedDay() {
        assertEquals(0, StreakCalculator.effectiveCurrentStreak(StudyStreakState(), todayEpochDay = 20_000L))

        val state = StudyStreakState(currentStreak = 4, longestStreak = 7, lastStudyEpochDay = 20_000L)
        assertEquals(4, StreakCalculator.effectiveCurrentStreak(state, todayEpochDay = 19_999L))
        assertEquals(4, StreakCalculator.effectiveCurrentStreak(state, todayEpochDay = 20_000L))
        assertEquals(4, StreakCalculator.effectiveCurrentStreak(state, todayEpochDay = 20_001L))
        assertEquals(0, StreakCalculator.effectiveCurrentStreak(state, todayEpochDay = 20_002L))
    }
}
