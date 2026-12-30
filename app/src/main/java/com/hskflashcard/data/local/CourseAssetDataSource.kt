package com.hskflashcard.data.local

import android.content.Context
import com.hskflashcard.data.model.CourseData
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

interface CourseDataSource {
    suspend fun loadCourse(): CourseData
}

val DefaultCourseJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

class CourseAssetDataSource(
    private val context: Context,
    private val assetFileName: String = DEFAULT_ASSET_FILE,
    private val json: Json = DefaultCourseJson,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : CourseDataSource {

    override suspend fun loadCourse(): CourseData = withContext(ioDispatcher) {
        val rawJson = context.assets.open(assetFileName).bufferedReader().use { it.readText() }
        parseCourse(rawJson, json)
    }

    companion object {
        const val DEFAULT_ASSET_FILE = "hsk1_course.json"

        fun parseCourse(
            rawJson: String,
            json: Json = DefaultCourseJson,
        ): CourseData = json.decodeFromString(rawJson)
    }
}
