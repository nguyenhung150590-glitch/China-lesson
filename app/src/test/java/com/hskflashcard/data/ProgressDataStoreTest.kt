package com.hskflashcard.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.local.ProgressDataStore
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.StudyStreakState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProgressDataStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun initiallyAllProgressSetsAreEmpty() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_empty.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore)

        assertEquals(CourseProgress(), storage.progress.first())
    }

    @Test
    fun updatingEachProgressKeyIsolatesAndDeduplicatesIds() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_keys.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore)

        storage.markVocabLearned("l2_v1")
        storage.markVocabLearned("l2_v1")
        storage.markVocabLearned("l3_v2")
        storage.setGrammarUnderstood("l2_g1", true)
        storage.setGrammarUnderstood("l2_g2", true)
        storage.markExerciseCompleted("l2_s1")
        storage.markExerciseCompleted("l2_s1")

        assertEquals(
            CourseProgress(
                learnedVocabIds = setOf("l2_v1", "l3_v2"),
                understoodGrammarIds = setOf("l2_g1", "l2_g2"),
                completedExerciseIds = setOf("l2_s1"),
            ),
            storage.progress.first(),
        )

        storage.setGrammarUnderstood("l2_g1", false)

        assertEquals(
            CourseProgress(
                learnedVocabIds = setOf("l2_v1", "l3_v2"),
                understoodGrammarIds = setOf("l2_g2"),
                completedExerciseIds = setOf("l2_s1"),
            ),
            storage.progress.first(),
        )
    }

    @Test
    fun toggleStarredVocabAddsRemovesAndIsolatesKey() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_starred.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore)

        storage.markVocabLearned("l2_v1")
        storage.toggleStarredVocab("l2_v1")
        storage.toggleStarredVocab("l3_v2")

        assertEquals(
            CourseProgress(
                learnedVocabIds = setOf("l2_v1"),
                starredVocabIds = setOf("l2_v1", "l3_v2"),
            ),
            storage.progress.first(),
        )

        storage.toggleStarredVocab("l2_v1")

        assertEquals(
            CourseProgress(
                learnedVocabIds = setOf("l2_v1"),
                starredVocabIds = setOf("l3_v2"),
            ),
            storage.progress.first(),
        )
    }

    @Test
    fun recordQuizScoreUpdatesOnlyWhenHigherAndHandlesMultipleKeys() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_quiz.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore)

        storage.recordQuizScore("lesson_2:LISTEN_TO_VI", 6)
        storage.recordQuizScore("lesson_2:LISTEN_TO_VI", 4)
        storage.recordQuizScore("lesson_2:LISTEN_TO_VI", 6)
        storage.recordQuizScore("lesson_2:HANZI_TO_VI", 8)

        assertEquals(
            mapOf(
                "lesson_2:LISTEN_TO_VI" to 6,
                "lesson_2:HANZI_TO_VI" to 8,
            ),
            storage.progress.first().quizBestScores,
        )

        storage.recordQuizScore("lesson_2:LISTEN_TO_VI", 9)

        assertEquals(
            mapOf(
                "lesson_2:LISTEN_TO_VI" to 9,
                "lesson_2:HANZI_TO_VI" to 8,
            ),
            storage.progress.first().quizBestScores,
        )
    }

    @Test
    fun recordSrsReviewSyncsLearnedOnlyForGoodAndEasyAndUpdatesStreak() = runTest {
        var today = 20_000L
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_srs.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore) { today }

        storage.recordSrsReview("l2_v1", SrsRating.AGAIN)
        storage.recordSrsReview("l2_v2", SrsRating.HARD)
        var progress = storage.progress.first()
        assertTrue(progress.learnedVocabIds.isEmpty())
        assertEquals(20_000L, progress.srsStates["l2_v1"]?.nextReviewEpochDay)
        assertEquals(20_001L, progress.srsStates["l2_v2"]?.nextReviewEpochDay)
        assertEquals(StudyStreakState(currentStreak = 1, longestStreak = 1, lastStudyEpochDay = 20_000L), progress.studyStreak)

        today = 20_001L
        storage.recordSrsReview("l2_v1", SrsRating.GOOD)
        storage.recordSrsReview("l2_v3", SrsRating.EASY)
        progress = storage.progress.first()
        assertEquals(setOf("l2_v1", "l2_v3"), progress.learnedVocabIds)
        assertEquals(20_002L, progress.srsStates["l2_v1"]?.nextReviewEpochDay)
        assertEquals(20_005L, progress.srsStates["l2_v3"]?.nextReviewEpochDay)
        assertEquals(StudyStreakState(currentStreak = 2, longestStreak = 2, lastStudyEpochDay = 20_001L), progress.studyStreak)

        // Rating AGAIN on an already-learned word must not remove it from learned_vocab_ids.
        storage.recordSrsReview("l2_v1", SrsRating.AGAIN)
        progress = storage.progress.first()
        assertTrue("l2_v1" in progress.learnedVocabIds)
        assertFalse("l2_v2" in progress.learnedVocabIds)
        assertEquals(20_001L, progress.srsStates["l2_v1"]?.nextReviewEpochDay)
    }

    @Test
    fun recordStudyActivityTracksConsecutiveGapAndBackwardsClock() = runTest {
        var today = 20_010L
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_streak.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore) { today }

        storage.recordStudyActivity()
        assertEquals(StudyStreakState(1, 1, 20_010L), storage.progress.first().studyStreak)

        // Same day & backwards clock leave streak intact.
        storage.recordStudyActivity()
        today = 20_009L
        storage.recordStudyActivity()
        assertEquals(StudyStreakState(1, 1, 20_010L), storage.progress.first().studyStreak)

        // Consecutive day increments.
        today = 20_011L
        storage.recordStudyActivity()
        assertEquals(StudyStreakState(2, 2, 20_011L), storage.progress.first().studyStreak)

        // Gap resets current to 1 while retaining longest.
        today = 20_015L
        storage.recordStudyActivity()
        assertEquals(StudyStreakState(1, 2, 20_015L), storage.progress.first().studyStreak)
    }

    @Test
    fun restoreProgressSupportsMergeAndReplaceClearingOmittedKeys() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_restore.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore) { 20_000L }

        storage.markVocabLearned("l2_v1")
        storage.setGrammarUnderstood("l2_g1", true)
        storage.markExerciseCompleted("l2_s1")
        storage.toggleStarredVocab("l2_v2")
        storage.recordQuizScore("lesson_2:LISTEN_TO_VI", 5)
        storage.recordSrsReview("l2_v1", SrsRating.GOOD)

        val incoming = CourseProgress(
            learnedVocabIds = setOf("l3_v1"),
            understoodGrammarIds = setOf("l3_g1"),
            completedExerciseIds = setOf("l3_s1"),
            starredVocabIds = setOf("l3_v1"),
            quizBestScores = mapOf("lesson_2:LISTEN_TO_VI" to 8, "lesson_3:HANZI_TO_VI" to 6),
            srsStates = mapOf(
                "l2_v1" to SrsCardState("l2_v1", intervalDays = 6, repetitions = 2, nextReviewEpochDay = 20_006L),
                "l3_v1" to SrsCardState("l3_v1", intervalDays = 4, repetitions = 1, nextReviewEpochDay = 20_004L),
            ),
            studyStreak = StudyStreakState(currentStreak = 4, longestStreak = 4, lastStudyEpochDay = 20_002L),
        )

        storage.restoreProgress(incoming, BackupRestoreMode.MERGE)
        val merged = storage.progress.first()
        assertEquals(setOf("l2_v1", "l3_v1"), merged.learnedVocabIds)
        assertEquals(setOf("l2_g1", "l3_g1"), merged.understoodGrammarIds)
        assertEquals(setOf("l2_s1", "l3_s1"), merged.completedExerciseIds)
        assertEquals(setOf("l2_v2", "l3_v1"), merged.starredVocabIds)
        assertEquals(mapOf("lesson_2:LISTEN_TO_VI" to 8, "lesson_3:HANZI_TO_VI" to 6), merged.quizBestScores)
        assertEquals(20_006L, merged.srsStates["l2_v1"]?.nextReviewEpochDay)
        assertEquals(StudyStreakState(currentStreak = 4, longestStreak = 4, lastStudyEpochDay = 20_002L), merged.studyStreak)

        // REPLACE with partial data must clear all omitted keys.
        val partial = CourseProgress(learnedVocabIds = setOf("only_v1"))
        storage.restoreProgress(partial, BackupRestoreMode.REPLACE)
        assertEquals(partial, storage.progress.first())

        // REPLACE with empty progress clears all 7 keys.
        storage.restoreProgress(CourseProgress(), BackupRestoreMode.REPLACE)
        assertEquals(CourseProgress(), storage.progress.first())
    }

    @Test
    fun malformedJsonKeysFallBackSafelyToDefaults() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_corrupt_all.preferences_pb") },
        )
        dataStore.updateData { prefs ->
            prefs.toMutablePreferences().apply {
                this[ProgressDataStore.QUIZ_BEST_SCORES_JSON_KEY] = "{not-valid-json"
                this[ProgressDataStore.SRS_STATES_JSON_KEY] = "[bad"
                this[ProgressDataStore.STUDY_STREAK_JSON_KEY] = "{broken"
            }
        }
        val storage = ProgressDataStore(dataStore)

        val progress = storage.progress.first()
        assertEquals(emptyMap<String, Int>(), progress.quizBestScores)
        assertEquals(emptyMap<String, SrsCardState>(), progress.srsStates)
        assertEquals(StudyStreakState(), progress.studyStreak)
        assertEquals(emptyMap<String, Int>(), ProgressDataStore.parseQuizBestScores("[]"))
        assertEquals(emptyMap<String, SrsCardState>(), ProgressDataStore.parseSrsStates("[]"))
        assertEquals(StudyStreakState(), ProgressDataStore.parseStudyStreak("[]"))
    }

    @Test
    fun resetProgressClearsAllSevenProgressEntries() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_reset.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore) { 20_000L }

        storage.markVocabLearned("l2_v1")
        storage.setGrammarUnderstood("l2_g1", true)
        storage.markExerciseCompleted("l2_s1")
        storage.toggleStarredVocab("l2_v2")
        storage.recordQuizScore("lesson_2:LISTEN_TO_VI", 7)
        storage.recordSrsReview("l2_v3", SrsRating.GOOD)
        storage.recordStudyActivity()

        storage.resetProgress()

        assertEquals(CourseProgress(), storage.progress.first())
    }

    @Test
    fun selectedLevelIdPersistsValidValuesIgnoresInvalidAndSurvivesReset() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_level.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore)

        assertEquals("hsk1", storage.selectedLevelId.first())

        storage.setSelectedLevelId("hsk2")
        assertEquals("hsk2", storage.selectedLevelId.first())

        storage.setSelectedLevelId("hsk99")
        assertEquals("hsk2", storage.selectedLevelId.first())

        storage.markVocabLearned("l2_v1")
        storage.resetProgress()

        assertEquals(CourseProgress(), storage.progress.first())
        assertEquals("hsk2", storage.selectedLevelId.first())
    }

    @Test
    fun writingPreferencesPersistHandleFallbackAndSurviveResetAndReplace() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_writing.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore)

        assertFalse(storage.writingStylusOnly.first())
        assertEquals(com.hskflashcard.data.model.WritingBrushMode.CALLIGRAPHY, storage.writingBrushMode.first())

        storage.setWritingStylusOnly(true)
        storage.setWritingBrushMode(com.hskflashcard.data.model.WritingBrushMode.PEN)
        assertTrue(storage.writingStylusOnly.first())
        assertEquals(com.hskflashcard.data.model.WritingBrushMode.PEN, storage.writingBrushMode.first())

        storage.markVocabLearned("l2_v1")
        storage.resetProgress()
        assertEquals(CourseProgress(), storage.progress.first())
        assertTrue(storage.writingStylusOnly.first())
        assertEquals(com.hskflashcard.data.model.WritingBrushMode.PEN, storage.writingBrushMode.first())

        storage.restoreProgress(CourseProgress(), BackupRestoreMode.REPLACE)
        assertTrue(storage.writingStylusOnly.first())
        assertEquals(com.hskflashcard.data.model.WritingBrushMode.PEN, storage.writingBrushMode.first())

        // Invalid stored brush string falls back safely to CALLIGRAPHY.
        dataStore.updateData { prefs ->
            prefs.toMutablePreferences().apply {
                this[ProgressDataStore.WRITING_BRUSH_MODE_KEY] = "UNKNOWN_BRUSH"
            }
        }
        assertEquals(com.hskflashcard.data.model.WritingBrushMode.CALLIGRAPHY, storage.writingBrushMode.first())
    }

    @Test
    fun coloringProgressTracksStreakWithoutSrsSupportsResetRestoreAndLocalPrefsSurvive() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_coloring.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore) { 20_005L }

        assertEquals(com.hskflashcard.data.model.ColoringPlayMode.BY_RADICAL, storage.coloringPlayMode.first())
        assertTrue(storage.coloringSoundEnabled.first())

        storage.setColoringPlayMode(com.hskflashcard.data.model.ColoringPlayMode.RELAX_NUMBER)
        storage.setColoringSoundEnabled(false)
        storage.markColoringRegionFilled("art_01", "r1")
        storage.markColoringRegionFilled("art_01", "r2")
        storage.markColoringRegionFilled("art_02", "r9")

        var progress = storage.progress.first()
        assertEquals(
            mapOf("art_01" to setOf("r1", "r2"), "art_02" to setOf("r9")),
            progress.coloringProgress,
        )
        assertTrue(progress.srsStates.isEmpty())
        assertEquals(StudyStreakState(1, 1, 20_005L), progress.studyStreak)

        storage.resetArtworkColoring("art_01")
        progress = storage.progress.first()
        assertEquals(mapOf("art_02" to setOf("r9")), progress.coloringProgress)

        storage.restoreProgress(
            CourseProgress(coloringProgress = mapOf("art_02" to setOf("r10"), "art_03" to setOf("r1"))),
            BackupRestoreMode.MERGE,
        )
        assertEquals(
            mapOf("art_02" to setOf("r9", "r10"), "art_03" to setOf("r1")),
            storage.progress.first().coloringProgress,
        )

        storage.restoreProgress(CourseProgress(), BackupRestoreMode.REPLACE)
        assertEquals(emptyMap<String, Set<String>>(), storage.progress.first().coloringProgress)
        // Local coloring UI prefs must survive both REPLACE and resetProgress().
        assertEquals(com.hskflashcard.data.model.ColoringPlayMode.RELAX_NUMBER, storage.coloringPlayMode.first())
        assertFalse(storage.coloringSoundEnabled.first())

        storage.markColoringRegionFilled("art_01", "r1")
        storage.resetProgress()
        assertEquals(CourseProgress(), storage.progress.first())
        assertEquals(com.hskflashcard.data.model.ColoringPlayMode.RELAX_NUMBER, storage.coloringPlayMode.first())
        assertFalse(storage.coloringSoundEnabled.first())

        // Corrupt JSON keys fall back safely.
        dataStore.updateData { prefs ->
            prefs.toMutablePreferences().apply {
                this[ProgressDataStore.COLORING_PROGRESS_JSON_KEY] = "{broken"
                this[ProgressDataStore.COLORING_PLAY_MODE_KEY] = "INVALID_MODE"
            }
        }
        assertEquals(emptyMap<String, Set<String>>(), storage.progress.first().coloringProgress)
        assertEquals(com.hskflashcard.data.model.ColoringPlayMode.BY_RADICAL, storage.coloringPlayMode.first())
    }
}
