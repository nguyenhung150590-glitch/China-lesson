package com.hskflashcard.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class ArtworkUnlockType {
    FREE,
    COMPLETED_LESSONS,
    STREAK_DAYS,
}

enum class ColoringPlayMode(val chipLabel: String) {
    BY_RADICAL("Bộ thủ"),
    BY_VOCAB("Từ vựng"),
    RELAX_NUMBER("Số"),
    ;

    companion object {
        fun fromStoredValue(raw: String?): ColoringPlayMode =
            entries.firstOrNull { it.name == raw } ?: BY_RADICAL
    }
}

@Serializable
data class ColorPaletteItem(
    val number: Int,
    val colorHex: String,
    val hanzi: String,
    val pinyin: String,
    val meaningVi: String,
)

@Serializable
data class ColorRegion(
    val id: String,
    val colorNumber: Int,
    val pathData: String,
    val labelX: Float,
    val labelY: Float,
)

@Serializable
data class ColoringArtwork(
    val id: String,
    val titleHanzi: String,
    val titlePinyin: String,
    val titleVi: String,
    val viewBoxWidth: Float = 1000f,
    val viewBoxHeight: Float = 1000f,
    val unlockType: ArtworkUnlockType,
    val unlockThreshold: Int = 0,
    val palette: List<ColorPaletteItem>,
    val regions: List<ColorRegion>,
)
