package com.hskflashcard.data.backup

import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.StudyStreakState
import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtIso: String,
    val learnedVocabIds: Set<String> = emptySet(),
    val understoodGrammarIds: Set<String> = emptySet(),
    val completedExerciseIds: Set<String> = emptySet(),
    val starredVocabIds: Set<String> = emptySet(),
    val quizBestScores: Map<String, Int> = emptyMap(),
    val srsStates: Map<String, SrsCardState> = emptyMap(),
    val studyStreak: StudyStreakState = StudyStreakState(),
    val coloringProgress: Map<String, Set<String>> = emptyMap(),
) {
    fun toCourseProgress(): CourseProgress = CourseProgress(
        learnedVocabIds = learnedVocabIds,
        understoodGrammarIds = understoodGrammarIds,
        completedExerciseIds = completedExerciseIds,
        starredVocabIds = starredVocabIds,
        quizBestScores = quizBestScores,
        srsStates = srsStates,
        studyStreak = studyStreak,
        coloringProgress = coloringProgress,
    )

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1

        fun fromCourseProgress(
            progress: CourseProgress,
            exportedAtIso: String,
        ): BackupPayload = BackupPayload(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAtIso = exportedAtIso,
            learnedVocabIds = progress.learnedVocabIds,
            understoodGrammarIds = progress.understoodGrammarIds,
            completedExerciseIds = progress.completedExerciseIds,
            starredVocabIds = progress.starredVocabIds,
            quizBestScores = progress.quizBestScores,
            srsStates = progress.srsStates,
            studyStreak = progress.studyStreak,
            coloringProgress = progress.coloringProgress,
        )
    }
}

enum class BackupRestoreMode {
    MERGE,
    REPLACE,
}

sealed interface BackupParseResult {
    data class Success(val payload: BackupPayload) : BackupParseResult

    data class Error(val message: String) : BackupParseResult
}
