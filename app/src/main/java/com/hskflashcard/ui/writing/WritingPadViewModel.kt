package com.hskflashcard.ui.writing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.data.repository.CourseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WritingPadViewModel(
    target: WritingTarget,
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
) : ViewModel() {

    private var stylusSuggestedInSession: Boolean = false

    private val _uiState = MutableStateFlow(
        WritingPadUiState(
            target = target,
            characters = WritingStrokeEngine.extractPracticeCharacters(target.hanzi),
            ttsStatus = ttsSpeaker.status.value,
        ),
    )
    val uiState: StateFlow<WritingPadUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        observeTtsStatus()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            courseRepository.writingStylusOnly.collect { stylusOnly ->
                _uiState.update { current ->
                    current.copy(
                        stylusOnlyMode = stylusOnly,
                        showStylusOnlySuggestion = if (stylusOnly) false else current.showStylusOnlySuggestion,
                    )
                }
            }
        }
        viewModelScope.launch {
            courseRepository.writingBrushMode.collect { brushMode ->
                _uiState.update { it.copy(brushMode = brushMode) }
            }
        }
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    fun selectCharacter(index: Int) {
        _uiState.update { current ->
            if (index !in current.characters.indices || index == current.selectedCharIndex) {
                current
            } else {
                current.copy(selectedCharIndex = index)
            }
        }
    }

    fun commitStroke(stroke: WritingStroke) {
        if (stroke.points.isEmpty()) return
        _uiState.update { current ->
            val charIndex = current.selectedCharIndex
            val updatedStrokes = current.strokesByCharIndex[charIndex].orEmpty() + stroke
            current.copy(
                strokesByCharIndex = current.strokesByCharIndex + (charIndex to updatedStrokes),
            )
        }
    }

    fun eraseAt(eraserPoint: NormalizedStrokePoint) {
        _uiState.update { current ->
            val charIndex = current.selectedCharIndex
            val existing = current.strokesByCharIndex[charIndex].orEmpty()
            if (existing.isEmpty()) return@update current
            val remaining = WritingStrokeEngine.eraseIntersectingStrokes(existing, eraserPoint)
            if (remaining.size == existing.size) {
                current
            } else {
                current.copy(
                    strokesByCharIndex = current.strokesByCharIndex + (charIndex to remaining),
                )
            }
        }
    }

    fun undo() {
        _uiState.update { current ->
            val charIndex = current.selectedCharIndex
            val existing = current.strokesByCharIndex[charIndex].orEmpty()
            if (existing.isEmpty()) return@update current
            val updated = WritingStrokeEngine.undoLastStroke(existing)
            current.copy(
                strokesByCharIndex = current.strokesByCharIndex + (charIndex to updated),
            )
        }
    }

    fun clearCurrentCharacter() {
        _uiState.update { current ->
            val charIndex = current.selectedCharIndex
            if (current.strokesByCharIndex[charIndex].isNullOrEmpty()) return@update current
            current.copy(
                strokesByCharIndex = current.strokesByCharIndex +
                    (charIndex to WritingStrokeEngine.clearStrokes()),
            )
        }
    }

    fun toggleGuide() {
        _uiState.update { it.copy(showGuide = !it.showGuide) }
    }

    fun setBrushMode(mode: WritingBrushMode) {
        _uiState.update { it.copy(brushMode = mode) }
        viewModelScope.launch {
            courseRepository.setWritingBrushMode(mode)
        }
    }

    fun toggleBrushMode() {
        val next = when (_uiState.value.brushMode) {
            WritingBrushMode.CALLIGRAPHY -> WritingBrushMode.PEN
            WritingBrushMode.PEN -> WritingBrushMode.CALLIGRAPHY
        }
        setBrushMode(next)
    }

    fun setStylusOnlyMode(enabled: Boolean) {
        _uiState.update { current ->
            current.copy(
                stylusOnlyMode = enabled,
                showStylusOnlySuggestion = if (enabled) false else current.showStylusOnlySuggestion,
            )
        }
        viewModelScope.launch {
            courseRepository.setWritingStylusOnly(enabled)
        }
    }

    fun setInkColor(color: WritingInkColor) {
        _uiState.update { it.copy(inkColor = color) }
    }

    fun onStylusDetected() {
        val current = _uiState.value
        val shouldSuggest = WritingStrokeEngine.shouldSuggestStylusOnly(
            pointerType = WritingPointerInputType.STYLUS,
            stylusOnlyMode = current.stylusOnlyMode,
            alreadySuggestedInSession = stylusSuggestedInSession,
        )
        if (!shouldSuggest) return
        stylusSuggestedInSession = true
        _uiState.update { it.copy(showStylusOnlySuggestion = true) }
    }

    fun acceptStylusOnlySuggestion() {
        stylusSuggestedInSession = true
        setStylusOnlyMode(true)
    }

    fun dismissStylusOnlySuggestion() {
        stylusSuggestedInSession = true
        _uiState.update { it.copy(showStylusOnlySuggestion = false) }
    }

    fun speakWordNormal() {
        val text = _uiState.value.target.ttsText.ifBlank { _uiState.value.target.hanzi }
        if (text.isNotBlank()) {
            ttsSpeaker.speakNormal(text)
        }
    }

    fun speakWordSlow() {
        val text = _uiState.value.target.ttsText.ifBlank { _uiState.value.target.hanzi }
        if (text.isNotBlank()) {
            ttsSpeaker.speakSlow(text)
        }
    }

    override fun onCleared() {
        ttsSpeaker.stop()
        super.onCleared()
    }
}
