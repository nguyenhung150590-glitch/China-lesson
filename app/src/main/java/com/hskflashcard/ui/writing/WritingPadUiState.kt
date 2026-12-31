package com.hskflashcard.ui.writing

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.WritingBrushMode

data class WritingTarget(
    val hanzi: String,
    val pinyin: String = "",
    val hanViet: String? = null,
    val meaningVi: String = "",
    val strokeCount: Int? = null,
    val ttsText: String = hanzi,
)

data class WritingPadUiState(
    val target: WritingTarget,
    val characters: List<String> = emptyList(),
    val selectedCharIndex: Int = 0,
    val strokesByCharIndex: Map<Int, List<WritingStroke>> = emptyMap(),
    val showGuide: Boolean = true,
    val brushMode: WritingBrushMode = WritingBrushMode.CALLIGRAPHY,
    val stylusOnlyMode: Boolean = false,
    val inkColor: WritingInkColor = WritingInkColor.DEFAULT,
    val showStylusOnlySuggestion: Boolean = false,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
) {
    val currentCharacter: String
        get() = characters.getOrNull(selectedCharIndex).orEmpty()

    val currentStrokes: List<WritingStroke>
        get() = strokesByCharIndex[selectedCharIndex].orEmpty()

    val canUndo: Boolean
        get() = currentStrokes.isNotEmpty()

    val canClear: Boolean
        get() = currentStrokes.isNotEmpty()

    val hasMultipleCharacters: Boolean
        get() = characters.size > 1
}
