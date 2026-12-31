package com.hskflashcard.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hskflashcard.data.model.CourseProgress
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val Context.progressPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hsk1_course_progress",
)

interface ProgressStorage {
    val progress: Flow<CourseProgress>

    suspend fun markVocabLearned(vocabId: String)

    suspend fun setGrammarUnderstood(grammarId: String, understood: Boolean)

    suspend fun markExerciseCompleted(exerciseId: String)

    suspend fun toggleStarredVocab(vocabId: String)

    suspend fun recordQuizScore(scoreKey: String, score: Int)

    suspend fun resetProgress()
}

class ProgressDataStore(
    private val dataStore: DataStore<Preferences>,
) : ProgressStorage {

    override val progress: Flow<CourseProgress> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            CourseProgress(
                learnedVocabIds = preferences[LEARNED_VOCAB_IDS_KEY].orEmpty(),
                understoodGrammarIds = preferences[UNDERSTOOD_GRAMMAR_IDS_KEY].orEmpty(),
                completedExerciseIds = preferences[COMPLETED_EXERCISE_IDS_KEY].orEmpty(),
                starredVocabIds = preferences[STARRED_VOCAB_IDS_KEY].orEmpty(),
                quizBestScores = parseQuizBestScores(preferences[QUIZ_BEST_SCORES_JSON_KEY]),
            )
        }

    override suspend fun markVocabLearned(vocabId: String) {
        dataStore.edit { preferences ->
            preferences[LEARNED_VOCAB_IDS_KEY] =
                preferences[LEARNED_VOCAB_IDS_KEY].orEmpty() + vocabId
        }
    }

    override suspend fun setGrammarUnderstood(grammarId: String, understood: Boolean) {
        dataStore.edit { preferences ->
            val current = preferences[UNDERSTOOD_GRAMMAR_IDS_KEY].orEmpty()
            preferences[UNDERSTOOD_GRAMMAR_IDS_KEY] = if (understood) {
                current + grammarId
            } else {
                current - grammarId
            }
        }
    }

    override suspend fun markExerciseCompleted(exerciseId: String) {
        dataStore.edit { preferences ->
            preferences[COMPLETED_EXERCISE_IDS_KEY] =
                preferences[COMPLETED_EXERCISE_IDS_KEY].orEmpty() + exerciseId
        }
    }

    override suspend fun toggleStarredVocab(vocabId: String) {
        dataStore.edit { preferences ->
            val current = preferences[STARRED_VOCAB_IDS_KEY].orEmpty()
            preferences[STARRED_VOCAB_IDS_KEY] = if (vocabId in current) {
                current - vocabId
            } else {
                current + vocabId
            }
        }
    }

    override suspend fun recordQuizScore(scoreKey: String, score: Int) {
        if (score < 0 || scoreKey.isBlank()) return
        dataStore.edit { preferences ->
            val current = parseQuizBestScores(preferences[QUIZ_BEST_SCORES_JSON_KEY])
            val existing = current[scoreKey]
            if (existing == null || score > existing) {
                val updated = current + (scoreKey to score)
                preferences[QUIZ_BEST_SCORES_JSON_KEY] = quizScoresJson.encodeToString(updated)
            }
        }
    }

    override suspend fun resetProgress() {
        dataStore.edit { preferences ->
            preferences.remove(LEARNED_VOCAB_IDS_KEY)
            preferences.remove(UNDERSTOOD_GRAMMAR_IDS_KEY)
            preferences.remove(COMPLETED_EXERCISE_IDS_KEY)
            preferences.remove(STARRED_VOCAB_IDS_KEY)
            preferences.remove(QUIZ_BEST_SCORES_JSON_KEY)
        }
    }

    companion object {
        val LEARNED_VOCAB_IDS_KEY = stringSetPreferencesKey("learned_vocab_ids")
        val UNDERSTOOD_GRAMMAR_IDS_KEY = stringSetPreferencesKey("understood_grammar_ids")
        val COMPLETED_EXERCISE_IDS_KEY = stringSetPreferencesKey("completed_exercise_ids")
        val STARRED_VOCAB_IDS_KEY = stringSetPreferencesKey("starred_vocab_ids")
        val QUIZ_BEST_SCORES_JSON_KEY = stringPreferencesKey("quiz_best_scores_json")

        private val quizScoresJson = Json { ignoreUnknownKeys = true }

        internal fun parseQuizBestScores(rawJson: String?): Map<String, Int> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            return try {
                quizScoresJson.decodeFromString<Map<String, Int>>(rawJson)
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }
}
