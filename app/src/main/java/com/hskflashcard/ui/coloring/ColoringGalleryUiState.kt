package com.hskflashcard.ui.coloring

import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.domain.coloring.ArtworkUnlockStatus

data class ColoringGalleryItem(
    val artwork: ColoringArtwork,
    val unlockStatus: ArtworkUnlockStatus,
    val filledRegionIds: Set<String>,
    val filledCount: Int,
    val totalRegions: Int,
    val completionFraction: Float,
    val completionPercent: Int,
    val isCompleted: Boolean,
)

data class ColoringGalleryUiState(
    val isLoading: Boolean = true,
    val completedLessonsCount: Int = 0,
    val achievedStreakDays: Int = 0,
    val items: List<ColoringGalleryItem> = emptyList(),
    val errorMessage: String? = null,
) {
    val unlockedCount: Int
        get() = items.count { it.unlockStatus.isUnlocked }

    val completedArtworksCount: Int
        get() = items.count { it.isCompleted }
}
