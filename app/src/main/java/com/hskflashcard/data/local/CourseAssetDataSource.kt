package com.hskflashcard.data.local

import android.content.Context
import com.hskflashcard.data.model.CourseData
import java.io.FileNotFoundException
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

interface CourseDataSource {
    suspend fun listAvailableAssetFiles(): Set<String>

    suspend fun loadCourse(fileName: String): CourseData?
}

val DefaultCourseJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

class CourseAssetDataSource(
    private val context: Context,
    private val json: Json = DefaultCourseJson,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CourseDataSource {

    override suspend fun listAvailableAssetFiles(): Set<String> = withContext(ioDispatcher) {
        try {
            context.assets.list("")?.toSet().orEmpty()
        } catch (_: IOException) {
            emptySet()
        }
    }

    override suspend fun loadCourse(fileName: String): CourseData? = withContext(ioDispatcher) {
        try {
            val rawJson = context.assets.open(fileName).bufferedReader().use { it.readText() }
            parseCourse(rawJson, json)
        } catch (_: FileNotFoundException) {
            null
        }
    }

    companion object {
        const val DEFAULT_ASSET_FILE = "hsk1_course.json"

        fun parseCourse(
            rawJson: String,
            json: Json = DefaultCourseJson,
        ): CourseData = json.decodeFromString(rawJson)
    }
}
