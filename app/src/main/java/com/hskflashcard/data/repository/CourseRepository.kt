package com.hskflashcard.data.repository

import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.local.ColoringDataSource
import com.hskflashcard.data.local.CourseDataSource
import com.hskflashcard.data.local.EmptyColoringDataSource
import com.hskflashcard.data.local.EmptyRadicalDataSource
import com.hskflashcard.data.local.ProgressStorage
import com.hskflashcard.data.local.RadicalDataSource
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseLevelInfo
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.WritingBrushMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface CourseRepository {
    val selectedLevelId: Flow<String>

    suspend fun setSelectedLevelId(levelId: String)

    val writingStylusOnly: Flow<Boolean>

    suspend fun setWritingStylusOnly(enabled: Boolean)

    val writingBrushMode: Flow<WritingBrushMode>

    suspend fun setWritingBrushMode(mode: WritingBrushMode)

    val coloringPlayMode: Flow<ColoringPlayMode>

    suspend fun setColoringPlayMode(mode: ColoringPlayMode)

    val coloringSoundEnabled: Flow<Boolean>

    suspend fun setColoringSoundEnabled(enabled: Boolean)

    suspend fun getCourseLevels(): List<CourseLevelInfo>

    suspend fun getCourse(levelId: String): CourseData?

    suspend fun getAllAvailableCourses(): List<CourseData>

    suspend fun getRadicals(): List<RadicalItem>

    suspend fun getColoringArtworks(): List<ColoringArtwork>

    suspend fun getLessonById(lessonId: String): Lesson?

    suspend fun getCourseContainingLesson(lessonId: String): CourseData?

    val progress: Flow<CourseProgress>

    suspend fun markVocabLearned(vocabId: String)

    suspend fun setGrammarUnderstood(grammarId: String, understood: Boolean)

    suspend fun markExerciseCompleted(exerciseId: String)

    suspend fun toggleStarredVocab(vocabId: String)

    suspend fun recordQuizScore(scoreKey: String, score: Int)

    suspend fun recordSrsReview(vocabId: String, rating: SrsRating)

    suspend fun recordStudyActivity()

    suspend fun markColoringRegionFilled(artworkId: String, regionId: String)

    suspend fun resetArtworkColoring(artworkId: String)

    suspend fun restoreProgress(incoming: CourseProgress, mode: BackupRestoreMode)

    suspend fun resetProgress()
}

class DefaultCourseRepository(
    private val courseDataSource: CourseDataSource,
    private val progressStorage: ProgressStorage,
    private val radicalDataSource: RadicalDataSource = EmptyRadicalDataSource,
    private val coloringDataSource: ColoringDataSource = EmptyColoringDataSource,
    private val onProgressDataChanged: () -> Unit = {},
) : CourseRepository {

    private val cacheMutex = Mutex()
    private var cachedAssetFiles: Set<String>? = null
    private val cachedCourses = mutableMapOf<String, CourseData>()
    private var cachedRadicals: List<RadicalItem>? = null
    private var cachedColoringArtworks: List<ColoringArtwork>? = null

    override val selectedLevelId: Flow<String>
        get() = progressStorage.selectedLevelId

    override suspend fun setSelectedLevelId(levelId: String) {
        progressStorage.setSelectedLevelId(levelId)
        onProgressDataChanged()
    }

    override val writingStylusOnly: Flow<Boolean>
        get() = progressStorage.writingStylusOnly

    override suspend fun setWritingStylusOnly(enabled: Boolean) {
        progressStorage.setWritingStylusOnly(enabled)
    }

    override val writingBrushMode: Flow<WritingBrushMode>
        get() = progressStorage.writingBrushMode

    override suspend fun setWritingBrushMode(mode: WritingBrushMode) {
        progressStorage.setWritingBrushMode(mode)
    }

    override val coloringPlayMode: Flow<ColoringPlayMode>
        get() = progressStorage.coloringPlayMode

    override suspend fun setColoringPlayMode(mode: ColoringPlayMode) {
        progressStorage.setColoringPlayMode(mode)
    }

    override val coloringSoundEnabled: Flow<Boolean>
        get() = progressStorage.coloringSoundEnabled

    override suspend fun setColoringSoundEnabled(enabled: Boolean) {
        progressStorage.setColoringSoundEnabled(enabled)
    }

    private suspend fun getAvailableAssetFilesLocked(): Set<String> =
        cachedAssetFiles ?: courseDataSource.listAvailableAssetFiles().also { files ->
            cachedAssetFiles = files
        }

    override suspend fun getCourseLevels(): List<CourseLevelInfo> {
        val availableFiles = cacheMutex.withLock {
            getAvailableAssetFilesLocked()
        }
        return CourseLevelCatalog.supportedLevels.map { level ->
            level.copy(isAvailable = level.fileName in availableFiles)
        }
    }

    override suspend fun getCourse(levelId: String): CourseData? {
        val levelInfo = CourseLevelCatalog.findById(levelId) ?: return null
        return cacheMutex.withLock {
            cachedCourses[levelInfo.id]?.let { return@withLock it }
            val availableFiles = getAvailableAssetFilesLocked()
            if (levelInfo.fileName !in availableFiles) return@withLock null
            courseDataSource.loadCourse(levelInfo.fileName)?.also { loaded ->
                cachedCourses[levelInfo.id] = loaded
            }
        }
    }

    override suspend fun getAllAvailableCourses(): List<CourseData> =
        CourseLevelCatalog.supportedLevels.mapNotNull { level ->
            getCourse(level.id)
        }

    override suspend fun getRadicals(): List<RadicalItem> = cacheMutex.withLock {
        cachedRadicals ?: radicalDataSource.loadRadicals().also { loaded ->
            cachedRadicals = loaded
        }
    }

    override suspend fun getColoringArtworks(): List<ColoringArtwork> = cacheMutex.withLock {
        cachedColoringArtworks ?: coloringDataSource.loadArtworks().also { loaded ->
            cachedColoringArtworks = loaded
        }
    }

    override suspend fun getLessonById(lessonId: String): Lesson? {
        for (course in getAllAvailableCourses()) {
            course.lessons.firstOrNull { it.id == lessonId }?.let { return it }
        }
        return null
    }

    override suspend fun getCourseContainingLesson(lessonId: String): CourseData? =
        getAllAvailableCourses().firstOrNull { course ->
            course.lessons.any { it.id == lessonId }
        }

    override val progress: Flow<CourseProgress>
        get() = progressStorage.progress

    override suspend fun markVocabLearned(vocabId: String) {
        progressStorage.markVocabLearned(vocabId)
    }

    override suspend fun setGrammarUnderstood(grammarId: String, understood: Boolean) {
        progressStorage.setGrammarUnderstood(grammarId, understood)
    }

    override suspend fun markExerciseCompleted(exerciseId: String) {
        progressStorage.markExerciseCompleted(exerciseId)
    }

    override suspend fun toggleStarredVocab(vocabId: String) {
        progressStorage.toggleStarredVocab(vocabId)
        onProgressDataChanged()
    }

    override suspend fun recordQuizScore(scoreKey: String, score: Int) {
        progressStorage.recordQuizScore(scoreKey, score)
    }

    override suspend fun recordSrsReview(vocabId: String, rating: SrsRating) {
        progressStorage.recordSrsReview(vocabId, rating)
        onProgressDataChanged()
    }

    override suspend fun recordStudyActivity() {
        progressStorage.recordStudyActivity()
        onProgressDataChanged()
    }

    override suspend fun markColoringRegionFilled(artworkId: String, regionId: String) {
        progressStorage.markColoringRegionFilled(artworkId, regionId)
        onProgressDataChanged()
    }

    override suspend fun resetArtworkColoring(artworkId: String) {
        progressStorage.resetArtworkColoring(artworkId)
    }

    override suspend fun restoreProgress(incoming: CourseProgress, mode: BackupRestoreMode) {
        progressStorage.restoreProgress(incoming, mode)
        onProgressDataChanged()
    }

    override suspend fun resetProgress() {
        progressStorage.resetProgress()
        onProgressDataChanged()
    }
}
