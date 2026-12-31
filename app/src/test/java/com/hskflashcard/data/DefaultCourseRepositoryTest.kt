package com.hskflashcard.data

import com.hskflashcard.data.backup.BackupManager
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.local.ColoringDataSource
import com.hskflashcard.data.local.CourseDataSource
import com.hskflashcard.data.local.ProgressStorage
import com.hskflashcard.data.local.RadicalDataSource
import com.hskflashcard.data.model.ArtworkUnlockType
import com.hskflashcard.data.model.ColorPaletteItem
import com.hskflashcard.data.model.ColorRegion
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.data.repository.DefaultCourseRepository
import com.hskflashcard.domain.srs.SrsScheduler
import com.hskflashcard.domain.srs.StreakCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultCourseRepositoryTest {

    private class FakeCourseDataSource(
        private val assets: Map<String, CourseData>,
    ) : CourseDataSource {
        var listCalls: Int = 0
            private set
        val loadCounts = mutableMapOf<String, Int>()

        override suspend fun listAvailableAssetFiles(): Set<String> {
            listCalls += 1
            return assets.keys
        }

        override suspend fun loadCourse(fileName: String): CourseData? {
            loadCounts[fileName] = (loadCounts[fileName] ?: 0) + 1
            return assets[fileName]
        }
    }

    private class FakeRadicalDataSource(
        private val items: List<RadicalItem>,
    ) : RadicalDataSource {
        var loadCalls: Int = 0
            private set

        override suspend fun loadRadicals(): List<RadicalItem> {
            loadCalls += 1
            return items
        }
    }

    private class FakeColoringDataSource(
        private val items: List<ColoringArtwork>,
    ) : ColoringDataSource {
        var loadCalls: Int = 0
            private set

        override suspend fun loadArtworks(): List<ColoringArtwork> {
            loadCalls += 1
            return items
        }
    }

    private class FakeProgressStorage : ProgressStorage {
        private val state = MutableStateFlow(CourseProgress())
        private val selectedLevelState = MutableStateFlow(CourseLevelCatalog.DEFAULT_LEVEL_ID)
        private val stylusOnlyState = MutableStateFlow(false)
        private val brushModeState = MutableStateFlow(WritingBrushMode.CALLIGRAPHY)
        private val coloringModeState = MutableStateFlow(ColoringPlayMode.BY_RADICAL)
        private val coloringSoundState = MutableStateFlow(true)
        var srsReviewCount: Int = 0
            private set
        var studyActivityCount: Int = 0
            private set
        var restoreCount: Int = 0
            private set

        override val selectedLevelId: Flow<String> = selectedLevelState

        override suspend fun setSelectedLevelId(levelId: String) {
            if (CourseLevelCatalog.findById(levelId) == null) return
            selectedLevelState.value = levelId
        }

        override val writingStylusOnly: Flow<Boolean> = stylusOnlyState

        override suspend fun setWritingStylusOnly(enabled: Boolean) {
            stylusOnlyState.value = enabled
        }

        override val writingBrushMode: Flow<WritingBrushMode> = brushModeState

        override suspend fun setWritingBrushMode(mode: WritingBrushMode) {
            brushModeState.value = mode
        }

        override val coloringPlayMode: Flow<ColoringPlayMode> = coloringModeState

        override suspend fun setColoringPlayMode(mode: ColoringPlayMode) {
            coloringModeState.value = mode
        }

        override val coloringSoundEnabled: Flow<Boolean> = coloringSoundState

        override suspend fun setColoringSoundEnabled(enabled: Boolean) {
            coloringSoundState.value = enabled
        }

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

        override suspend fun markColoringRegionFilled(artworkId: String, regionId: String) {
            state.update { current ->
                val updatedRegions = current.coloringProgress[artworkId].orEmpty() + regionId
                current.copy(
                    coloringProgress = current.coloringProgress + (artworkId to updatedRegions),
                    studyStreak = StreakCalculator.recordActivity(current.studyStreak, 20_000L),
                )
            }
        }

        override suspend fun resetArtworkColoring(artworkId: String) {
            state.update { current ->
                current.copy(coloringProgress = current.coloringProgress - artworkId)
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

    private val hsk1Lesson = Lesson(
        id = "hsk1_l01",
        lessonNumber = 1,
        titleHanzi = "我叫李文",
        titlePinyin = "Wǒ jiào Lǐ Wén",
        titleVi = "Tôi tên là Lý Văn",
    )

    private val hsk2Lesson = Lesson(
        id = "hsk2_l01",
        lessonNumber = 1,
        titleHanzi = "九月去北京",
        titlePinyin = "Jiǔyuè qù Běijīng",
        titleVi = "Tháng chín đi Bắc Kinh",
    )

    private val hsk1Course = CourseData(
        level = "HSK 1",
        version = "HSK 3.0",
        lessons = listOf(hsk1Lesson),
    )

    private val hsk2Course = CourseData(
        level = "HSK 2",
        version = "HSK 3.0",
        lessons = listOf(hsk2Lesson),
    )

    @Test
    fun getCourseCachesPerLevelAndMissingFilesReturnNullWithoutCrashing() = runTest {
        val dataSource = FakeCourseDataSource(
            assets = mapOf(
                "hsk1_course.json" to hsk1Course,
                "hsk2_course.json" to hsk2Course,
            ),
        )
        val repository = DefaultCourseRepository(dataSource, FakeProgressStorage())

        val levels = repository.getCourseLevels()
        assertEquals(listOf("hsk1", "hsk2", "hsk3", "hsk4"), levels.map { it.id })
        assertTrue(levels[0].isAvailable)
        assertTrue(levels[1].isAvailable)
        assertFalse(levels[2].isAvailable)
        assertFalse(levels[3].isAvailable)

        // Calling getCourse twice per level reads each asset file only once.
        assertEquals(hsk1Course, repository.getCourse("hsk1"))
        assertEquals(hsk1Course, repository.getCourse("hsk1"))
        assertEquals(hsk2Course, repository.getCourse("hsk2"))
        assertEquals(hsk2Course, repository.getCourse("hsk2"))
        assertNull(repository.getCourse("hsk3"))
        assertNull(repository.getCourse("hsk4"))
        assertNull(repository.getCourse("unknown"))

        assertEquals(1, dataSource.listCalls)
        assertEquals(1, dataSource.loadCounts["hsk1_course.json"])
        assertEquals(1, dataSource.loadCounts["hsk2_course.json"])
        assertNull(dataSource.loadCounts["hsk3_course.json"])
    }

    @Test
    fun getAllAvailableCoursesAndLessonLookupsWorkAcrossLevels() = runTest {
        val repository = DefaultCourseRepository(
            FakeCourseDataSource(
                mapOf(
                    "hsk1_course.json" to hsk1Course,
                    "hsk2_course.json" to hsk2Course,
                ),
            ),
            FakeProgressStorage(),
        )

        assertEquals(listOf(hsk1Course, hsk2Course), repository.getAllAvailableCourses())
        assertEquals(hsk1Lesson, repository.getLessonById("hsk1_l01"))
        assertEquals(hsk2Lesson, repository.getLessonById("hsk2_l01"))
        assertNull(repository.getLessonById("missing"))
        assertEquals(hsk1Course, repository.getCourseContainingLesson("hsk1_l01"))
        assertEquals(hsk2Course, repository.getCourseContainingLesson("hsk2_l01"))
        assertNull(repository.getCourseContainingLesson("missing"))
    }

    @Test
    fun progressMutationsDelegateAndSelectedLevelSurvivesReset() = runTest {
        val storage = FakeProgressStorage()
        val repository = DefaultCourseRepository(
            FakeCourseDataSource(mapOf("hsk1_course.json" to hsk1Course)),
            storage,
        )

        assertEquals(CourseProgress(), repository.progress.first())
        assertEquals("hsk1", repository.selectedLevelId.first())

        repository.setSelectedLevelId("hsk2")
        assertEquals("hsk2", repository.selectedLevelId.first())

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
        assertEquals("hsk2", repository.selectedLevelId.first())
    }

    @Test
    fun getRadicalsCachesResultAndWritingPreferencesSurviveReset() = runTest {
        val sampleRadicals = listOf(
            RadicalItem(
                id = "rad_01",
                radical = "亻",
                variant = "人",
                pinyin = "rén",
                hanViet = "Nhân",
                nameVi = "Bộ Nhân đứng",
                strokeCount = 2,
                meaningVi = "Người",
                exampleChars = listOf("你"),
            ),
        )
        val radicalDataSource = FakeRadicalDataSource(sampleRadicals)
        val repository = DefaultCourseRepository(
            courseDataSource = FakeCourseDataSource(mapOf("hsk1_course.json" to hsk1Course)),
            progressStorage = FakeProgressStorage(),
            radicalDataSource = radicalDataSource,
        )

        assertEquals(sampleRadicals, repository.getRadicals())
        assertEquals(sampleRadicals, repository.getRadicals())
        assertEquals(1, radicalDataSource.loadCalls)

        assertFalse(repository.writingStylusOnly.first())
        assertEquals(WritingBrushMode.CALLIGRAPHY, repository.writingBrushMode.first())

        repository.setWritingStylusOnly(true)
        repository.setWritingBrushMode(WritingBrushMode.PEN)
        repository.markVocabLearned("l2_v1")
        repository.resetProgress()

        assertEquals(CourseProgress(), repository.progress.first())
        assertTrue(repository.writingStylusOnly.first())
        assertEquals(WritingBrushMode.PEN, repository.writingBrushMode.first())
    }

    @Test
    fun onProgressDataChangedFiresForWidgetRelevantMutations() = runTest {
        var notifications = 0
        val repository = DefaultCourseRepository(
            courseDataSource = FakeCourseDataSource(mapOf("hsk1_course.json" to hsk1Course)),
            progressStorage = FakeProgressStorage(),
            onProgressDataChanged = { notifications += 1 },
        )

        repository.setSelectedLevelId("hsk2")
        repository.toggleStarredVocab("l2_v1")
        repository.recordSrsReview("l2_v2", SrsRating.GOOD)
        repository.recordStudyActivity()
        repository.markColoringRegionFilled("art_01", "r1")
        repository.restoreProgress(CourseProgress(learnedVocabIds = setOf("l3_v1")), BackupRestoreMode.MERGE)
        repository.resetProgress()

        assertEquals(7, notifications)
    }

    @Test
    fun getColoringArtworksCachesResultAndColoringPrefsSurviveReset() = runTest {
        val sampleArtworks = listOf(
            ColoringArtwork(
                id = "art_01",
                titleHanzi = "红灯笼",
                titlePinyin = "Hóng dēnglong",
                titleVi = "Đèn lồng đỏ",
                unlockType = ArtworkUnlockType.FREE,
                palette = listOf(ColorPaletteItem(1, "#D93829", "红", "hóng", "Đỏ")),
                regions = listOf(ColorRegion("r1", 1, "M 0 0 L 100 0 L 100 100 L 0 100 Z", 50f, 50f)),
            ),
        )
        val coloringDataSource = FakeColoringDataSource(sampleArtworks)
        val repository = DefaultCourseRepository(
            courseDataSource = FakeCourseDataSource(mapOf("hsk1_course.json" to hsk1Course)),
            progressStorage = FakeProgressStorage(),
            coloringDataSource = coloringDataSource,
        )

        assertEquals(sampleArtworks, repository.getColoringArtworks())
        assertEquals(sampleArtworks, repository.getColoringArtworks())
        assertEquals(1, coloringDataSource.loadCalls)

        assertEquals(ColoringPlayMode.BY_RADICAL, repository.coloringPlayMode.first())
        assertTrue(repository.coloringSoundEnabled.first())

        repository.setColoringPlayMode(ColoringPlayMode.BY_VOCAB)
        repository.setColoringSoundEnabled(false)
        repository.markColoringRegionFilled("art_01", "r1")
        assertEquals(mapOf("art_01" to setOf("r1")), repository.progress.first().coloringProgress)

        repository.resetProgress()
        assertEquals(CourseProgress(), repository.progress.first())
        assertEquals(ColoringPlayMode.BY_VOCAB, repository.coloringPlayMode.first())
        assertFalse(repository.coloringSoundEnabled.first())
    }
}
