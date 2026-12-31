package com.hskflashcard.ui.coloring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.repository.CourseRepository
import com.hskflashcard.domain.coloring.ColoringLogic
import com.hskflashcard.domain.coloring.ColoringPuzzleAssigner
import com.hskflashcard.domain.coloring.ColoringPuzzleAssignment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ColoringCanvasViewModel(
    private val artworkId: String,
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
) : ViewModel() {

    private var loadedArtwork: ColoringArtwork? = null
    private var loadedRadicals: List<RadicalItem> = emptyList()
    private var loadedVocabPool: List<VocabWord> = emptyList()
    private var initialVocabProgress: CourseProgress = CourseProgress()
    private var currentAssignment: ColoringPuzzleAssignment? = null
    private var currentPlayMode: ColoringPlayMode = ColoringPlayMode.BY_RADICAL
    private var localFilledRegionIds: Set<String> = emptySet()
    private var hasInitializedSelectedColor = false
    private var nextPillId = 1L
    private var nextHintRequestId = 1L

    private val _uiState = MutableStateFlow(
        ColoringCanvasUiState(ttsStatus = ttsSpeaker.status.value),
    )
    val uiState: StateFlow<ColoringCanvasUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        loadCanvasData()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun loadCanvasData() {
        viewModelScope.launch {
            try {
                val artwork = courseRepository.getColoringArtworks()
                    .firstOrNull { it.id == artworkId }
                if (artwork == null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isNotFound = true,
                        )
                    }
                    return@launch
                }

                loadedArtwork = artwork
                loadedRadicals = courseRepository.getRadicals()
                loadedVocabPool = courseRepository.getAllAvailableCourses()
                    .flatMap { course ->
                        course.lessons
                            .sortedBy { it.lessonNumber }
                            .flatMap { it.vocabularies }
                    }
                initialVocabProgress = courseRepository.progress.first()
                currentPlayMode = courseRepository.coloringPlayMode.first()
                currentAssignment = ColoringPuzzleAssigner.assign(
                    artwork = artwork,
                    radicals = loadedRadicals,
                    vocabPool = loadedVocabPool,
                    mode = currentPlayMode,
                    progress = initialVocabProgress,
                )

                val initialHighlight = currentPlayMode == ColoringPlayMode.RELAX_NUMBER

                combine(
                    courseRepository.progress,
                    courseRepository.coloringSoundEnabled,
                ) { progress, soundEnabled ->
                    progress to soundEnabled
                }.collect { (progress, soundEnabled) ->
                    val persistedFilled = ColoringLogic.validFilledRegionIds(
                        artwork = artwork,
                        filledRegionIds = progress.coloringProgress[artwork.id].orEmpty(),
                    )
                    // Union optimistic local fills so rapid stylus glide-fill never double-fires on the same region.
                    val mergedFilled = ColoringLogic.validFilledRegionIds(
                        artwork = artwork,
                        filledRegionIds = persistedFilled + localFilledRegionIds,
                    )
                    localFilledRegionIds = mergedFilled

                    val completedColors = ColoringLogic.completedColorNumbers(artwork, mergedFilled)
                    val sortedPaletteNumbers = artwork.palette.map { it.number }.sorted()
                    val selectedColor = if (!hasInitializedSelectedColor) {
                        hasInitializedSelectedColor = true
                        sortedPaletteNumbers.firstOrNull { it !in completedColors }
                            ?: sortedPaletteNumbers.firstOrNull()
                            ?: 1
                    } else {
                        _uiState.value.selectedColorNumber
                            .takeIf { it in sortedPaletteNumbers }
                            ?: sortedPaletteNumbers.firstOrNull()
                            ?: 1
                    }

                    _uiState.update { previous ->
                        previous.copy(
                            isLoading = false,
                            isNotFound = false,
                            artwork = artwork,
                            assignment = currentAssignment,
                            playMode = currentPlayMode,
                            soundEnabled = soundEnabled,
                            highlightActiveRegions = if (previous.isLoading) initialHighlight else previous.highlightActiveRegions,
                            selectedColorNumber = selectedColor,
                            filledRegionIds = mergedFilled,
                            completedColorNumbers = completedColors,
                            completionPercent = ColoringLogic.completionPercent(artwork, mergedFilled),
                            isCompleted = ColoringLogic.isArtworkCompleted(artwork, mergedFilled),
                            errorMessage = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Không thể tải bức tranh tô màu.",
                    )
                }
            }
        }
    }

    fun selectPlayMode(mode: ColoringPlayMode) {
        val artwork = loadedArtwork ?: return
        if (mode == currentPlayMode && currentAssignment != null) return

        currentPlayMode = mode
        val updatedAssignment = ColoringPuzzleAssigner.assign(
            artwork = artwork,
            radicals = loadedRadicals,
            vocabPool = loadedVocabPool,
            mode = mode,
            progress = initialVocabProgress,
        )
        currentAssignment = updatedAssignment

        _uiState.update { state ->
            state.copy(
                playMode = mode,
                assignment = updatedAssignment,
                highlightActiveRegions = mode == ColoringPlayMode.RELAX_NUMBER,
                activeHintTarget = null,
                wrongTapPill = null,
            )
        }

        viewModelScope.launch {
            courseRepository.setColoringPlayMode(mode)
        }
    }

    fun toggleSoundEnabled() {
        val next = !_uiState.value.soundEnabled
        _uiState.update { it.copy(soundEnabled = next) }
        if (!next) {
            ttsSpeaker.stop()
        }
        viewModelScope.launch {
            courseRepository.setColoringSoundEnabled(next)
        }
    }

    fun toggleHighlightActiveRegions() {
        _uiState.update { it.copy(highlightActiveRegions = !it.highlightActiveRegions) }
    }

    fun toggleGlideFill() {
        _uiState.update { it.copy(glideFillEnabled = !it.glideFillEnabled) }
    }

    fun selectColor(colorNumber: Int) {
        val artwork = loadedArtwork ?: return
        if (artwork.palette.none { it.number == colorNumber }) return
        _uiState.update {
            it.copy(
                selectedColorNumber = colorNumber,
                activeHintTarget = null,
                wrongTapPill = null,
            )
        }
    }

    fun onRegionInteracted(
        regionId: String,
        isGlideDrag: Boolean,
    ): Boolean {
        val state = _uiState.value
        val artwork = loadedArtwork ?: return false
        val assignment = currentAssignment ?: return false
        val region = artwork.regions.firstOrNull { it.id == regionId } ?: return false

        if (region.id in state.filledRegionIds) {
            return false
        }

        if (region.colorNumber == state.selectedColorNumber) {
            val updatedFilled = state.filledRegionIds + region.id
            localFilledRegionIds = updatedFilled
            val completedColors = ColoringLogic.completedColorNumbers(artwork, updatedFilled)
            val isArtworkDone = ColoringLogic.isArtworkCompleted(artwork, updatedFilled)
            val nextColor = if (region.colorNumber in completedColors && !isArtworkDone) {
                ColoringLogic.nextIncompleteColorNumber(
                    artwork = artwork,
                    currentColorNumber = region.colorNumber,
                    filledRegionIds = updatedFilled,
                ) ?: region.colorNumber
            } else {
                state.selectedColorNumber
            }
            val clearedHint = if (state.activeHintTarget?.region?.id == region.id) {
                null
            } else {
                state.activeHintTarget
            }

            _uiState.update { current ->
                current.copy(
                    filledRegionIds = updatedFilled,
                    completedColorNumbers = completedColors,
                    completionPercent = ColoringLogic.completionPercent(artwork, updatedFilled),
                    isCompleted = isArtworkDone,
                    selectedColorNumber = nextColor,
                    activeHintTarget = clearedHint,
                    wrongTapPill = null,
                )
            }

            if (state.soundEnabled) {
                val ttsText = assignment.regionLabels[region.id]?.ttsText.orEmpty()
                if (ttsText.isNotBlank()) {
                    ttsSpeaker.speakNormal(ttsText)
                }
            }

            viewModelScope.launch {
                courseRepository.markColoringRegionFilled(artwork.id, region.id)
            }
            return true
        }

        // Wrong tap has zero penalty; suppress popups during continuous glide-fill drags.
        if (!isGlideDrag) {
            val hintText = assignment.regionLabels[region.id]?.wrongTapHint
            if (!hintText.isNullOrBlank()) {
                val pillId = nextPillId++
                _uiState.update { current ->
                    current.copy(wrongTapPill = ColoringHintPill(id = pillId, text = hintText))
                }
            }
        }
        return false
    }

    fun requestHint() {
        val state = _uiState.value
        val artwork = loadedArtwork ?: return
        if (state.isCompleted) return
        val hintRegion = ColoringLogic.pickHintRegion(
            artwork = artwork,
            selectedColorNumber = state.selectedColorNumber,
            filledRegionIds = state.filledRegionIds,
        ) ?: return
        val requestId = nextHintRequestId++
        _uiState.update { current ->
            current.copy(
                selectedColorNumber = hintRegion.colorNumber,
                activeHintTarget = ColoringHintTarget(requestId = requestId, region = hintRegion),
            )
        }
    }

    fun clearHintTarget() {
        _uiState.update { it.copy(activeHintTarget = null) }
    }

    fun dismissWrongTapPill() {
        _uiState.update { it.copy(wrongTapPill = null) }
    }

    fun speakTextNormal(text: String) {
        if (text.isNotBlank()) {
            ttsSpeaker.speakNormal(text)
        }
    }

    fun speakTextSlow(text: String) {
        if (text.isNotBlank()) {
            ttsSpeaker.speakSlow(text)
        }
    }

    fun resetArtwork() {
        val artwork = loadedArtwork ?: return
        localFilledRegionIds = emptySet()
        val firstColor = artwork.palette.minOfOrNull { it.number } ?: 1
        _uiState.update { state ->
            state.copy(
                filledRegionIds = emptySet(),
                completedColorNumbers = emptySet(),
                completionPercent = 0,
                isCompleted = false,
                selectedColorNumber = firstColor,
                activeHintTarget = null,
                wrongTapPill = null,
            )
        }
        viewModelScope.launch {
            courseRepository.resetArtworkColoring(artwork.id)
        }
    }

    override fun onCleared() {
        ttsSpeaker.stop()
        super.onCleared()
    }
}
