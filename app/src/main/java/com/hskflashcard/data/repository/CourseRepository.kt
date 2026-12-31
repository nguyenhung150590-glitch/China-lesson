package com.hskflashcard.data.repository

import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.local.CourseDataSource
import com.hskflashcard.data.local.ProgressStorage
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.SrsRating
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface CourseRepository {
    suspend fun getCourseData(): CourseData

    suspend fun getLessonById(lessonId: String): Lesson?

    val progress: Flow<CourseProgress>

    suspend fun markVocabLearned(vocabId: String)

    suspend fun setGrammarUnderstood(grammarId: String, understood: Boolean)

    suspend fun markExerciseCompleted(exerciseId: String)

    suspend fun toggleStarredVocab(vocabId: String)

    suspend fun recordQuizScore(scoreKey: String, score: Int)

    suspend fun recordSrsReview(vocabId: String, rating: SrsRating)

    suspend fun recordStudyActivity()

    suspend fun restoreProgress(incoming: CourseProgress, mode: BackupRestoreMode)

    suspend fun resetProgress()
}

class DefaultCourseRepository(
    private val courseDataSource: CourseDataSource,
    private val progressStorage: ProgressStorage,
) : CourseRepository {

    private val cacheMutex = Mutex()

    @Volatile
    private var cachedCourseData: CourseData? = null

    override suspend fun getCourseData(): CourseData {
        cachedCourseData?.let { return it }
        return cacheMutex.withLock {
            cachedCourseData ?: courseDataSource.loadCourse().also { data ->
                cachedCourseData = data
            }
        }
    }

    override suspend fun getLessonById(lessonId: String): Lesson? =
        getCourseData().lessons.firstOrNull { it.id == lessonId }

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
    }

    override suspend fun recordQuizScore(scoreKey: String, score: Int) {
        progressStorage.recordQuizScore(scoreKey, score)
    }

    override suspend fun recordSrsReview(vocabId: String, rating: SrsRating) {
        progressStorage.recordSrsReview(vocabId, rating)
    }

    override suspend fun recordStudyActivity() {
        progressStorage.recordStudyActivity()
    }

    override suspend fun restoreProgress(incoming: CourseProgress, mode: BackupRestoreMode) {
        progressStorage.restoreProgress(incoming, mode)
    }

    override suspend fun resetProgress() {
        progressStorage.resetProgress()
    }
}
