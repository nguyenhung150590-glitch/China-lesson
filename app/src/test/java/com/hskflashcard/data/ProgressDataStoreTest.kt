package com.hskflashcard.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hskflashcard.data.local.ProgressDataStore
import com.hskflashcard.data.model.CourseProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
    fun resetProgressClearsAllFourProgressSets() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("progress_reset.preferences_pb") },
        )
        val storage = ProgressDataStore(dataStore)

        storage.markVocabLearned("l2_v1")
        storage.setGrammarUnderstood("l2_g1", true)
        storage.markExerciseCompleted("l2_s1")
        storage.toggleStarredVocab("l2_v2")

        storage.resetProgress()

        assertEquals(CourseProgress(), storage.progress.first())
    }
}
