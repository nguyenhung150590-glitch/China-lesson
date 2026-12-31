package com.hskflashcard.ui.home

import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseLevelInfo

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
    val levels: List<CourseLevelInfo> = emptyList(),
    val selectedLevelId: String = CourseLevelCatalog.DEFAULT_LEVEL_ID,
    val selectedLevelInfo: CourseLevelInfo? = null,
    val isSelectedLevelAvailable: Boolean = true,
    val courseLevel: String = "",
    val courseVersion: String = "",
    val learnedVocabCount: Int = 0,
    val totalVocabCount: Int = 0,
    val understoodGrammarCount: Int = 0,
    val totalGrammarCount: Int = 0,
    val completedExerciseCount: Int = 0,
    val totalExerciseCount: Int = 0,
    val srsTrackedCount: Int = 0,
    val dueSrsCount: Int = 0,
    val starredCount: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val coloringUnlockedCount: Int = 0,
    val coloringTotalCount: Int = 0,
    val coloringCompletedCount: Int = 0,
    val coloringOverallPercent: Int = 0,
    val lessons: List<LessonProgressItem> = emptyList(),
    val errorMessage: String? = null,
) {
    val totalCompletedItems: Int
        get() = learnedVocabCount + understoodGrammarCount + completedExerciseCount

    val totalItems: Int
        get() = totalVocabCount + totalGrammarCount + totalExerciseCount

    val overallProgressFraction: Float
        get() = if (totalItems == 0) 0f else (totalCompletedItems.toFloat() / totalItems).coerceIn(0f, 1f)
}
