package com.hskflashcard.ui.home

data class LessonProgressItem(
    val lessonId: String,
    val lessonNumber: Int,
    val titleHanzi: String,
    val titlePinyin: String,
    val titleVi: String,
    val learnedVocabCount: Int,
    val totalVocabCount: Int,
    val understoodGrammarCount: Int,
    val totalGrammarCount: Int,
    val completedExerciseCount: Int,
    val totalExerciseCount: Int,
) {
    val completedItems: Int
        get() = learnedVocabCount + understoodGrammarCount + completedExerciseCount

    val totalItems: Int
        get() = totalVocabCount + totalGrammarCount + totalExerciseCount

    val progressFraction: Float
        get() = if (totalItems == 0) 0f else (completedItems.toFloat() / totalItems).coerceIn(0f, 1f)

    val isCompleted: Boolean
        get() = totalItems > 0 && completedItems >= totalItems
}

data class HomeUiState(
    val isLoading: Boolean = true,
    val courseLevel: String = "",
    val courseVersion: String = "",
    val learnedVocabCount: Int = 0,
    val totalVocabCount: Int = 0,
    val understoodGrammarCount: Int = 0,
    val totalGrammarCount: Int = 0,
    val completedExerciseCount: Int = 0,
    val totalExerciseCount: Int = 0,
    val starredVocabCount: Int = 0,
    val quizBestScoresCount: Int = 0,
    val srsTrackedCount: Int = 0,
    val hasSrsData: Boolean = false,
    val dueSrsCount: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val hasStudyStreakHistory: Boolean = false,
    val lessons: List<LessonProgressItem> = emptyList(),
    val errorMessage: String? = null,
) {
    val totalCompletedItems: Int
        get() = learnedVocabCount + understoodGrammarCount + completedExerciseCount

    val totalItems: Int
        get() = totalVocabCount + totalGrammarCount + totalExerciseCount

    val overallProgressFraction: Float
        get() = if (totalItems == 0) 0f else (totalCompletedItems.toFloat() / totalItems).coerceIn(0f, 1f)

    val hasAnyProgress: Boolean
        get() = totalCompletedItems > 0 ||
            starredVocabCount > 0 ||
            quizBestScoresCount > 0 ||
            hasSrsData ||
            hasStudyStreakHistory
}
