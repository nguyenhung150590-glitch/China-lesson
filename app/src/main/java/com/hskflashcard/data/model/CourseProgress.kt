package com.hskflashcard.data.model

data class CourseProgress(
    val learnedVocabIds: Set<String> = emptySet(),
    val understoodGrammarIds: Set<String> = emptySet(),
    val completedExerciseIds: Set<String> = emptySet(),
    val starredVocabIds: Set<String> = emptySet(),
    val quizBestScores: Map<String, Int> = emptyMap(),
    val srsStates: Map<String, SrsCardState> = emptyMap(),
    val studyStreak: StudyStreakState = StudyStreakState(),
    val coloringProgress: Map<String, Set<String>> = emptyMap(),
)
