package com.hskflashcard.ui.settings

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.backup.BackupPayload
import com.hskflashcard.data.model.CourseProgress

data class SettingsSnackbarMessage(
    val id: Long,
    val text: String,
)

data class SettingsUiState(
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val progress: CourseProgress = CourseProgress(),
    val isBusy: Boolean = false,
    val pendingRestorePayload: BackupPayload? = null,
    val snackbarMessage: SettingsSnackbarMessage? = null,
) {
    val hasAnyProgress: Boolean
        get() = progress.learnedVocabIds.isNotEmpty() ||
            progress.understoodGrammarIds.isNotEmpty() ||
            progress.completedExerciseIds.isNotEmpty() ||
            progress.starredVocabIds.isNotEmpty() ||
            progress.quizBestScores.isNotEmpty() ||
            progress.srsStates.isNotEmpty() ||
            progress.studyStreak.lastStudyEpochDay != null ||
            progress.coloringProgress.values.any { it.isNotEmpty() }
}
