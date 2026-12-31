package com.hskflashcard.ui.coloring

import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.ColorRegion
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.domain.coloring.AssignedPaletteEntry
import com.hskflashcard.domain.coloring.ColoringPuzzleAssignment

data class ColoringHintPill(
    val id: Long,
    val text: String,
)

data class ColoringHintTarget(
    val requestId: Long,
    val region: ColorRegion,
)

data class ColoringCanvasUiState(
    val isLoading: Boolean = true,
    val isNotFound: Boolean = false,
    val artwork: ColoringArtwork? = null,
    val assignment: ColoringPuzzleAssignment? = null,
    val playMode: ColoringPlayMode = ColoringPlayMode.BY_RADICAL,
    val soundEnabled: Boolean = true,
    val highlightActiveRegions: Boolean = false,
    val glideFillEnabled: Boolean = false,
    val selectedColorNumber: Int = 1,
    val filledRegionIds: Set<String> = emptySet(),
    val completedColorNumbers: Set<Int> = emptySet(),
    val completionPercent: Int = 0,
    val isCompleted: Boolean = false,
    val activeHintTarget: ColoringHintTarget? = null,
    val wrongTapPill: ColoringHintPill? = null,
    val ttsStatus: TtsStatus = TtsStatus.INITIALIZING,
    val errorMessage: String? = null,
) {
    val selectedPaletteEntry: AssignedPaletteEntry?
        get() = assignment?.paletteEntries?.firstOrNull { it.colorNumber == selectedColorNumber }
            ?: assignment?.paletteEntries?.firstOrNull()

    val remainingForSelectedColor: Int
        get() {
            val art = artwork ?: return 0
            return art.regions.count { it.colorNumber == selectedColorNumber && it.id !in filledRegionIds }
        }

    val filledCount: Int
        get() = filledRegionIds.size

    val totalRegions: Int
        get() = artwork?.regions?.size ?: 0
}
