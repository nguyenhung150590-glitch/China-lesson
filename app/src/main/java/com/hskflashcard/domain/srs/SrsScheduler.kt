package com.hskflashcard.domain.srs

import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.SrsRating
import kotlin.math.max
import kotlin.math.roundToInt

object SrsScheduler {
    const val DEFAULT_EASE_FACTOR = 2.5
    const val MIN_EASE_FACTOR = 1.3

    fun schedule(
        currentState: SrsCardState?,
        vocabId: String,
        rating: SrsRating,
        todayEpochDay: Long,
    ): SrsCardState {
        val reps = (currentState?.repetitions ?: 0).coerceAtLeast(0)
        val prevInterval = (currentState?.intervalDays ?: 0).coerceAtLeast(0)
        val ef = (currentState?.easeFactor ?: DEFAULT_EASE_FACTOR).coerceAtLeast(MIN_EASE_FACTOR)

        return when (rating) {
            SrsRating.AGAIN -> SrsCardState(
                vocabId = vocabId,
                intervalDays = 1,
                easeFactor = max(MIN_EASE_FACTOR, ef - 0.2),
                repetitions = 0,
                // Keep due today so unfinished sessions still surface the card.
                nextReviewEpochDay = todayEpochDay,
            )

            SrsRating.HARD -> {
                val intervalDays = if (reps == 0) {
                    1
                } else {
                    max(prevInterval + 1, (prevInterval * 1.2).roundToInt())
                }
                SrsCardState(
                    vocabId = vocabId,
                    intervalDays = intervalDays,
                    easeFactor = max(MIN_EASE_FACTOR, ef - 0.15),
                    repetitions = max(1, reps),
                    nextReviewEpochDay = todayEpochDay + intervalDays,
                )
            }

            SrsRating.GOOD -> {
                val intervalDays = when (reps) {
                    0 -> 1
                    1 -> 6
                    else -> max(prevInterval + 1, (prevInterval * ef).roundToInt())
                }
                SrsCardState(
                    vocabId = vocabId,
                    intervalDays = intervalDays,
                    easeFactor = ef,
                    repetitions = reps + 1,
                    nextReviewEpochDay = todayEpochDay + intervalDays,
                )
            }

            SrsRating.EASY -> {
                val intervalDays = when (reps) {
                    0 -> 4
                    1 -> 10
                    else -> max(prevInterval + 2, (prevInterval * ef * 1.3).roundToInt())
                }
                SrsCardState(
                    vocabId = vocabId,
                    intervalDays = intervalDays,
                    easeFactor = max(MIN_EASE_FACTOR, ef + 0.15),
                    repetitions = reps + 1,
                    nextReviewEpochDay = todayEpochDay + intervalDays,
                )
            }
        }
    }

    fun previewLabel(state: SrsCardState?, rating: SrsRating): String {
        if (rating == SrsRating.AGAIN) return "Lặp lại"
        val scheduled = schedule(
            currentState = state,
            vocabId = state?.vocabId.orEmpty(),
            rating = rating,
            todayEpochDay = 0L,
        )
        return "${scheduled.intervalDays} ngày"
    }
}
