package com.hskflashcard.data

import com.hskflashcard.data.backup.BackupManager
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.local.CourseDataSource
import com.hskflashcard.data.local.ProgressStorage
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.data.repository.DefaultCourseRepository
import com.hskflashcard.domain.srs.SrsScheduler
import com.hskflashcard.domain.srs.StreakCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DefaultCourseRepositoryTest {

    private class FakeCourseDataSource(
        private val courseData: CourseData,
    ) : CourseDataSource {
        var loadCount: Int = 0
            private set

        override suspend fun loadCourse(): CourseData {
            loadCount += 1
            return courseData
        }
    }

    private class FakeProgressStorage : ProgressStorage {
        private val state = MutableStateFlow(CourseProgress())
        var srsReviewCount: Int = 0
            private set
        var studyActivityCount: Int = 0
            private set
        var restoreCount: Int = 0
            private set

        override val progress: Flow<CourseProgress> = state

        override suspend fun markVocabLearned(vocabId: String) {
            state.update { it.copy(learnedVocabIds = it.learnedVocabIds + vocabId) }
        }

        override suspend fun setGrammarUnderstood(grammarId: String, understood: Boolean) {
            state.update { current ->
                val updated = if (understood) {
                    current.understoodGrammarIds + grammarId
                } else {
                    current.understoodGrammarIds - grammarId
                }
                current.copy(understoodGrammarIds = updated)
            }
        }

        override suspend fun markExerciseCompleted(exerciseId: String) {
            state.update { it.copy(completedExerciseIds = it.completedExerciseIds + exerciseId) }
        }

        override suspend fun toggleStarredVocab(vocabId: String) {
            state.update { current ->
                val updated = if (vocabId in current.starredVocabIds) {
                    current.starredVocabIds - vocabId
                } else {
                    current.starredVocabIds + vocabId
                }
                current.copy(starredVocabIds = updated)
            }
        }

        override suspend fun recordQuizScore(scoreKey: String, score: Int) {
            state.update { current ->
                val existing = current.quizBestScores[scoreKey]
                if (existing == null || score > existing) {
                    current.copy(quizBestScores = current.quizBestScores + (scoreKey to score))
                } else {
                    current
                }
            }
        }

        override suspend fun recordSrsReview(vocabId: String, rating: SrsRating) {
            srsReviewCount += 1
            state.update { current ->
                val next = SrsScheduler.schedule(current.srsStates[vocabId], vocabId, rating, 20_000L)
                current.copy(
                    learnedVocabIds = if (rating == SrsRating.GOOD || rating == SrsRating.EASY) {
                        current.learnedVocabIds + vocabId
                    } else {
                        current.learnedVocabIds
                    },
                    srsStates = current.srsStates + (vocabId to next),
                    studyStreak = StreakCalculator.recordActivity(current.studyStreak, 20_000L),
                )
            }
        }

        override suspend fun recordStudyActivity() {
            studyActivityCount += 1
            state.update { current ->
                current.copy(studyStreak = StreakCalculator.recordActivity(current.studyStreak, 20_000L))
            }
        }

        override suspend fun restoreProgress(incoming: CourseProgress, mode: BackupRestoreMode) {
            restoreCount += 1
            state.update { current ->
                when (mode) {
                    BackupRestoreMode.MERGE -> BackupManager.mergeProgress(current, incoming)
                    BackupRestoreMode.REPLACE -> incoming
                }
            }
        }

        override suspend fun resetProgress() {
            state.value = CourseProgress()
        }
    }

    private val lesson2 = Lesson(
        id = "lesson_2",
        lessonNumber = 2,
        titleHanzi = "我叫李文",
        titlePinyin = "Wǒ jiào Lǐ Wén",
        titleVi = "Tôi tên là Lý Văn",
    )

    private val sampleCourse = CourseData(
        level = "HSK 1",
        version = "HSK 3.0",
        lessons = listOf(lesson2),
    )

    @Test
    fun getCourseDataCachesAfterFirstLoad() = runTest {
        val dataSource = FakeCourseDataSource(sampleCourse)
        val repository = DefaultCourseRepository(dataSource, FakeProgressStorage())

        val firstLoad = repository.getCourseData()
        val secondLoad = repository.getCourseData()

        assertEquals(sampleCourse, firstLoad)
        assertEquals(sampleCourse, secondLoad)
        assertEquals(1, dataSource.loadCount)
    }

    @Test
    fun getLessonByIdReturnsLessonOrNull() = runTest {
        val repository = DefaultCourseRepository(
            FakeCourseDataSource(sampleCourse),
            FakeProgressStorage(),
        )

        assertEquals(lesson2, repository.getLessonById("lesson_2"))
        assertNull(repository.getLessonById("missing"))
    }

    @Test
    fun progressMutationsDelegateAndResetCleanly() = runTest {
        val storage = FakeProgressStorage()
        val repository = DefaultCourseRepository(
            FakeCourseDataSource(sampleCourse),
            storage,
        )

        assertEquals(CourseProgress(), repository.progress.first())

        repository.markVocabLearned("l2_v1")
        repository.setGrammarUnderstood("l2_g1", true)
        repository.markExerciseCompleted("l2_s1")
        repository.toggleStarredVocab("l2_v1")
        repository.recordQuizScore("lesson_2:LISTEN_TO_VI", 7)
        repository.recordQuizScore("lesson_2:LISTEN_TO_VI", 5)
        repository.recordSrsReview("l2_v2", SrsRating.GOOD)
        repository.recordStudyActivity()

        assertEquals(1, storage.srsReviewCount)
        assertEquals(1, storage.studyActivityCount)
        assertEquals(
            CourseProgress(
                learnedVocabIds = setOf("l2_v1", "l2_v2"),
                understoodGrammarIds = setOf("l2_g1"),
                completedExerciseIds = setOf("l2_s1"),
                starredVocabIds = setOf("l2_v1"),
                quizBestScores = mapOf("lesson_2:LISTEN_TO_VI" to 7),
                srsStates = mapOf(
                    "l2_v2" to SrsScheduler.schedule(null, "l2_v2", SrsRating.GOOD, 20_000L),
                ),
                studyStreak = StudyStreakState(currentStreak = 1, longestStreak = 1, lastStudyEpochDay = 20_000L),
            ),
            repository.progress.first(),
        )

        repository.restoreProgress(CourseProgress(learnedVocabIds = setOf("l3_v1")), BackupRestoreMode.MERGE)
        assertEquals(1, storage.restoreCount)
        assertEquals(setOf("l2_v1", "l2_v2", "l3_v1"), repository.progress.first().learnedVocabIds)

        repository.setGrammarUnderstood("l2_g1", false)
        assertEquals(emptySet<String>(), repository.progress.first().understoodGrammarIds)

        repository.toggleStarredVocab("l2_v1")
        assertEquals(emptySet<String>(), repository.progress.first().starredVocabIds)

        repository.toggleStarredVocab("l2_v2")
        repository.resetProgress()
        assertEquals(CourseProgress(), repository.progress.first())
    }
}
