package com.hskflashcard.data.model

data class CourseLevelInfo(
    val id: String,
    val fileName: String,
    val title: String,
    val isAvailable: Boolean = false,
)

object CourseLevelCatalog {
    const val DEFAULT_LEVEL_ID = "hsk1"

    val supportedLevels: List<CourseLevelInfo> = listOf(
        CourseLevelInfo(id = "hsk1", fileName = "hsk1_course.json", title = "HSK 1"),
        CourseLevelInfo(id = "hsk2", fileName = "hsk2_course.json", title = "HSK 2"),
        CourseLevelInfo(id = "hsk3", fileName = "hsk3_course.json", title = "HSK 3"),
        CourseLevelInfo(id = "hsk4", fileName = "hsk4_course.json", title = "HSK 4"),
    )

    fun findById(levelId: String): CourseLevelInfo? =
        supportedLevels.firstOrNull { it.id == levelId }
}
