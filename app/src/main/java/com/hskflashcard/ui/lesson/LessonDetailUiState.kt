package com.hskflashcard.ui.lesson

data class StepProgress(
    val completed: Int = 0,
    val total: Int = 0,
) {
    val progressFraction: Float
        get() = if (total == 0) 0f else (completed.toFloat() / total).coerceIn(0f, 1f)

    val isCompleted: Boolean
        get() = total > 0 && completed >= total
}

data class LessonDetailUiState(
    val isLoading: Boolean = true,
    val lessonId: String = "",
    val lessonNumber: Int = 0,
    val titleHanzi: String = "",
    val titlePinyin: String = "",
    val titleVi: String = "",
    val vocabProgress: StepProgress = StepProgress(),
    val grammarProgress: StepProgress = StepProgress(),
    val exerciseProgress: StepProgress = StepProgress(),
    val bestQuizScore: Int? = null,
    val quizMaxQuestions: Int = 0,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
) {
    val totalCompleted: Int
        get() = vocabProgress.completed + grammarProgress.completed + exerciseProgress.completed

    val totalItems: Int
        get() = vocabProgress.total + grammarProgress.total + exerciseProgress.total

    val overallProgressFraction: Float
        get() = if (totalItems == 0) 0f else (totalCompleted.toFloat() / totalItems).coerceIn(0f, 1f)
}
