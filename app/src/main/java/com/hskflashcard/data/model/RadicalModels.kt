package com.hskflashcard.data.model

import kotlinx.serialization.Serializable

@Serializable
data class RadicalItem(
    @Serializable(with = FlexibleIdSerializer::class)
    val id: String,
    val radical: String,
    val variant: String? = null,
    val pinyin: String,
    val hanViet: String,
    val nameVi: String,
    val strokeCount: Int,
    val meaningVi: String,
    val exampleChars: List<String> = emptyList(),
) {
    /**
     * Returns both primary form and variant (when distinct) so writing practice shows selector chips
     * for each form of the radical.
     */
    fun practiceHanzi(): String {
        val cleanVariant = variant?.trim().orEmpty()
        return if (cleanVariant.isNotEmpty() && cleanVariant != radical) {
            "$radical$cleanVariant"
        } else {
            radical
        }
    }

    /**
     * Falls back to the standalone variant for combining side-radicals that TTS engines often fail
     * to pronounce cleanly on their own.
     */
    fun ttsText(): String {
        val cleanVariant = variant?.trim().orEmpty()
        return if (radical in NON_STANDALONE_TTS_RADICALS && cleanVariant.isNotEmpty()) {
            cleanVariant
        } else {
            radical
        }
    }
}

private val NON_STANDALONE_TTS_RADICALS = setOf(
    "亻", "忄", "扌", "氵", "讠", "钅", "饣", "纟", "犭", "阝", "辶", "刂", "灬", "疒", "艹",
)

enum class WritingBrushMode {
    CALLIGRAPHY,
    PEN,
    ;

    companion object {
        fun fromStoredValue(raw: String?): WritingBrushMode =
            entries.firstOrNull { it.name == raw } ?: CALLIGRAPHY
    }
}
