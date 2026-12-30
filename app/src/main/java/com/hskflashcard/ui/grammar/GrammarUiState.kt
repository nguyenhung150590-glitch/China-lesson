package com.hskflashcard.ui.grammar

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.GrammarPoint

data class GrammarItemUiState(
    val grammar: GrammarPoint,
    val isUnderstood: Boolean,
    val isExpanded: Boolean,
)

data class GrammarUiState(
    val isLoading: Boolean = true,
    val lessonId: String = "",
    val lessonNumber: Int = 0,
    val lessonTitleHanzi: String = "",
    val items: List<GrammarItemUiState> = emptyList(),
    val understoodCount: Int = 0,
    val totalCount: Int = 0,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
)
