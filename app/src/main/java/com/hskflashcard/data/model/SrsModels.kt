package com.hskflashcard.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SrsCardState(
    val vocabId: String,
    val intervalDays: Int,
    val easeFactor: Double = 2.5,
    val repetitions: Int = 0,
    val nextReviewEpochDay: Long,
)

@Serializable
data class StudyStreakState(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastStudyEpochDay: Long? = null,
)

enum class SrsRating {
    AGAIN,
    HARD,
    GOOD,
    EASY,
}
