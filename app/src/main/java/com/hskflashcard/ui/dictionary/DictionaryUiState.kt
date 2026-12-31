package com.hskflashcard.ui.dictionary

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.CourseLevelInfo
import com.hskflashcard.data.model.VocabWord

enum class DictionaryFilter {
    ALL,
    STARRED_ONLY,
}

data class DictionaryWordItem(
    val word: VocabWord,
    val levelId: String,
    val levelTitle: String,
    val lessonId: String,
    val lessonNumber: Int,
    val lessonTitleHanzi: String,
    val isLearned: Boolean,
    val isStarred: Boolean,
)

data class DictionaryUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val filter: DictionaryFilter = DictionaryFilter.ALL,
    val availableLevels: List<CourseLevelInfo> = emptyList(),
    val selectedLevelFilterId: String? = null,
    val items: List<DictionaryWordItem> = emptyList(),
    val totalWordsCount: Int = 0,
    val starredCount: Int = 0,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val errorMessage: String? = null,
) {
    val hasStarredWords: Boolean
        get() = starredCount > 0

    val showLevelFilters: Boolean
        get() = availableLevels.size >= 2
}
