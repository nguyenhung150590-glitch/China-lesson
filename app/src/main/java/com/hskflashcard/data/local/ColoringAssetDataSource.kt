package com.hskflashcard.data.local

import android.content.Context
import com.hskflashcard.data.model.ColoringArtwork
import java.io.FileNotFoundException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement

interface ColoringDataSource {
    suspend fun loadArtworks(): List<ColoringArtwork>
}

object EmptyColoringDataSource : ColoringDataSource {
    override suspend fun loadArtworks(): List<ColoringArtwork> = emptyList()
}

@Serializable
private data class ArtworksWrapper(
    val artworks: List<ColoringArtwork> = emptyList(),
)

class ColoringAssetDataSource(
    private val context: Context,
    private val fileName: String = DEFAULT_ASSET_FILE,
    private val json: Json = DefaultCourseJson,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ColoringDataSource {

    override suspend fun loadArtworks(): List<ColoringArtwork> = withContext(ioDispatcher) {
        try {
            val rawJson = context.assets.open(fileName).bufferedReader().use { it.readText() }
            parseArtworks(rawJson, json)
        } catch (_: FileNotFoundException) {
            emptyList()
        }
    }

    companion object {
        const val DEFAULT_ASSET_FILE = "coloring_artworks.json"

        fun parseArtworks(
            rawJson: String,
            json: Json = DefaultCourseJson,
        ): List<ColoringArtwork> {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return emptyList()
            val element = json.parseToJsonElement(trimmed)
            return if (element is JsonArray) {
                json.decodeFromJsonElement<List<ColoringArtwork>>(element)
            } else {
                json.decodeFromJsonElement<ArtworksWrapper>(element).artworks
            }
        }
    }
}
