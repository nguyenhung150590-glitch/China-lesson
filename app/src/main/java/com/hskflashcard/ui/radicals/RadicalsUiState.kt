package com.hskflashcard.ui.radicals

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.RadicalItem

data class RadicalsUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val selectedStrokeCount: Int? = null,
    val availableStrokeCounts: List<Int> = emptyList(),
    val items: List<RadicalItem> = emptyList(),
    val totalCount: Int = 0,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val errorMessage: String? = null,
)
