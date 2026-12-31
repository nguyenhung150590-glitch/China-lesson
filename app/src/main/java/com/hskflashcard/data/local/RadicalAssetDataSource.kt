package com.hskflashcard.data.local

import android.content.Context
import com.hskflashcard.data.model.RadicalItem
import java.io.FileNotFoundException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement

interface RadicalDataSource {
    suspend fun loadRadicals(): List<RadicalItem>
}

object EmptyRadicalDataSource : RadicalDataSource {
    override suspend fun loadRadicals(): List<RadicalItem> = emptyList()
}

@Serializable
private data class RadicalsWrapper(
    val radicals: List<RadicalItem> = emptyList(),
)

class RadicalAssetDataSource(
    private val context: Context,
    private val fileName: String = DEFAULT_ASSET_FILE,
    private val json: Json = DefaultCourseJson,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RadicalDataSource {

    override suspend fun loadRadicals(): List<RadicalItem> = withContext(ioDispatcher) {
        try {
            val rawJson = context.assets.open(fileName).bufferedReader().use { it.readText() }
            parseRadicals(rawJson, json)
        } catch (_: FileNotFoundException) {
            emptyList()
        }
    }

    companion object {
        const val DEFAULT_ASSET_FILE = "radicals.json"

        fun parseRadicals(
            rawJson: String,
            json: Json = DefaultCourseJson,
        ): List<RadicalItem> {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return emptyList()
            val element = json.parseToJsonElement(trimmed)
            return if (element is JsonArray) {
                json.decodeFromJsonElement<List<RadicalItem>>(element)
            } else {
                json.decodeFromJsonElement<RadicalsWrapper>(element).radicals
            }
        }
    }
}
