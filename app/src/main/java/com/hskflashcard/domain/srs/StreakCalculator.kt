package com.hskflashcard.domain.srs

import com.hskflashcard.data.model.StudyStreakState
import java.time.LocalDate
import kotlin.math.max

class StreakCalculator(
    private val todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
) {
    fun recordActivity(current: StudyStreakState): StudyStreakState =
        recordActivity(current = current, todayEpochDay = todayEpochDayProvider())

    fun effectiveCurrentStreak(state: StudyStreakState): Int =
        effectiveCurrentStreak(state = state, todayEpochDay = todayEpochDayProvider())

    companion object {
        fun recordActivity(current: StudyStreakState, todayEpochDay: Long): StudyStreakState {
            val last = current.lastStudyEpochDay
            return when {
                last == null -> StudyStreakState(
                    currentStreak = 1,
                    longestStreak = max(1, current.longestStreak),
                    lastStudyEpochDay = todayEpochDay,
                )

                // Guard against same-day duplicates and clocks moved backwards.
                todayEpochDay <= last -> current

                todayEpochDay == last + 1 -> {
                    val next = current.currentStreak + 1
                    StudyStreakState(
                        currentStreak = next,
                        longestStreak = max(next, current.longestStreak),
                        lastStudyEpochDay = todayEpochDay,
                    )
                }

                else -> StudyStreakState(
                    currentStreak = 1,
                    longestStreak = max(1, current.longestStreak),
                    lastStudyEpochDay = todayEpochDay,
                )
            }
        }

        fun effectiveCurrentStreak(state: StudyStreakState, todayEpochDay: Long): Int {
            val last = state.lastStudyEpochDay ?: return 0
            return if (todayEpochDay > last + 1) 0 else state.currentStreak
        }
    }
}
