package com.hskflashcard.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hskflashcard.data.backup.BackupManager
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.domain.srs.SrsScheduler
import com.hskflashcard.domain.srs.StreakCalculator
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

val Context.progressPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hsk1_course_progress",
)

interface ProgressStorage {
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

class ProgressDataStore(
    private val dataStore: DataStore<Preferences>,
    private val todayEpochDayProvider: () -> Long = { LocalDate.now().toEpochDay() },
) : ProgressStorage {

    override val selectedLevelId: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[SELECTED_LEVEL_ID_KEY]
                ?.takeIf { CourseLevelCatalog.findById(it) != null }
                ?: CourseLevelCatalog.DEFAULT_LEVEL_ID
        }

    override suspend fun setSelectedLevelId(levelId: String) {
        if (CourseLevelCatalog.findById(levelId) == null) return
        dataStore.edit { preferences ->
            preferences[SELECTED_LEVEL_ID_KEY] = levelId
        }
    }

    override val writingStylusOnly: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[WRITING_STYLUS_ONLY_KEY] ?: false
        }

    override suspend fun setWritingStylusOnly(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[WRITING_STYLUS_ONLY_KEY] = enabled
        }
    }

    override val writingBrushMode: Flow<WritingBrushMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            WritingBrushMode.fromStoredValue(preferences[WRITING_BRUSH_MODE_KEY])
        }

    override suspend fun setWritingBrushMode(mode: WritingBrushMode) {
        dataStore.edit { preferences ->
            preferences[WRITING_BRUSH_MODE_KEY] = mode.name
        }
    }

    override val coloringPlayMode: Flow<ColoringPlayMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            ColoringPlayMode.fromStoredValue(preferences[COLORING_PLAY_MODE_KEY])
        }

    override suspend fun setColoringPlayMode(mode: ColoringPlayMode) {
        dataStore.edit { preferences ->
            preferences[COLORING_PLAY_MODE_KEY] = mode.name
        }
    }

    override val coloringSoundEnabled: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[COLORING_SOUND_ENABLED_KEY] ?: true
        }

    override suspend fun setColoringSoundEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[COLORING_SOUND_ENABLED_KEY] = enabled
        }
    }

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
                srsStates = parseSrsStates(preferences[SRS_STATES_JSON_KEY]),
                studyStreak = parseStudyStreak(preferences[STUDY_STREAK_JSON_KEY]),
                coloringProgress = parseColoringProgress(preferences[COLORING_PROGRESS_JSON_KEY]),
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
                preferences[QUIZ_BEST_SCORES_JSON_KEY] = progressJson.encodeToString(updated)
            }
        }
    }

    override suspend fun recordSrsReview(vocabId: String, rating: SrsRating) {
        if (vocabId.isBlank()) return
        dataStore.edit { preferences ->
            val today = todayEpochDayProvider()
            val currentSrs = parseSrsStates(preferences[SRS_STATES_JSON_KEY])
            val nextCardState = SrsScheduler.schedule(
                currentState = currentSrs[vocabId],
                vocabId = vocabId,
                rating = rating,
                todayEpochDay = today,
            )
            preferences[SRS_STATES_JSON_KEY] = progressJson.encodeToString(
                currentSrs + (vocabId to nextCardState),
            )

            // Sync learned status upward only; never unlearn on AGAIN or HARD.
            if (rating == SrsRating.GOOD || rating == SrsRating.EASY) {
                preferences[LEARNED_VOCAB_IDS_KEY] =
                    preferences[LEARNED_VOCAB_IDS_KEY].orEmpty() + vocabId
            }

            val currentStreak = parseStudyStreak(preferences[STUDY_STREAK_JSON_KEY])
            val updatedStreak = StreakCalculator.recordActivity(currentStreak, today)
            preferences[STUDY_STREAK_JSON_KEY] = progressJson.encodeToString(updatedStreak)
        }
    }

    override suspend fun recordStudyActivity() {
        dataStore.edit { preferences ->
            val today = todayEpochDayProvider()
            val currentStreak = parseStudyStreak(preferences[STUDY_STREAK_JSON_KEY])
            val updatedStreak = StreakCalculator.recordActivity(currentStreak, today)
            if (updatedStreak != currentStreak) {
                preferences[STUDY_STREAK_JSON_KEY] = progressJson.encodeToString(updatedStreak)
            }
        }
    }

    override suspend fun markColoringRegionFilled(artworkId: String, regionId: String) {
        if (artworkId.isBlank() || regionId.isBlank()) return
        dataStore.edit { preferences ->
            val currentColoring = parseColoringProgress(preferences[COLORING_PROGRESS_JSON_KEY])
            val existingRegions = currentColoring[artworkId].orEmpty()
            val updatedRegions = existingRegions + regionId
            if (updatedRegions != existingRegions) {
                preferences[COLORING_PROGRESS_JSON_KEY] = progressJson.encodeToString(
                    currentColoring + (artworkId to updatedRegions),
                )
            }

            // Coloring with radicals maintains the study streak without altering SRS intervals.
            val today = todayEpochDayProvider()
            val currentStreak = parseStudyStreak(preferences[STUDY_STREAK_JSON_KEY])
            val updatedStreak = StreakCalculator.recordActivity(currentStreak, today)
            if (updatedStreak != currentStreak) {
                preferences[STUDY_STREAK_JSON_KEY] = progressJson.encodeToString(updatedStreak)
            }
        }
    }

    override suspend fun resetArtworkColoring(artworkId: String) {
        if (artworkId.isBlank()) return
        dataStore.edit { preferences ->
            val currentColoring = parseColoringProgress(preferences[COLORING_PROGRESS_JSON_KEY])
            if (artworkId !in currentColoring) return@edit
            val updated = currentColoring - artworkId
            if (updated.isEmpty()) {
                preferences.remove(COLORING_PROGRESS_JSON_KEY)
            } else {
                preferences[COLORING_PROGRESS_JSON_KEY] = progressJson.encodeToString(updated)
            }
        }
    }

    override suspend fun restoreProgress(
        incoming: CourseProgress,
        mode: BackupRestoreMode,
    ) {
        dataStore.edit { preferences ->
            val target = when (mode) {
                BackupRestoreMode.REPLACE -> incoming
                BackupRestoreMode.MERGE -> {
                    val current = CourseProgress(
                        learnedVocabIds = preferences[LEARNED_VOCAB_IDS_KEY].orEmpty(),
                        understoodGrammarIds = preferences[UNDERSTOOD_GRAMMAR_IDS_KEY].orEmpty(),
                        completedExerciseIds = preferences[COMPLETED_EXERCISE_IDS_KEY].orEmpty(),
                        starredVocabIds = preferences[STARRED_VOCAB_IDS_KEY].orEmpty(),
                        quizBestScores = parseQuizBestScores(preferences[QUIZ_BEST_SCORES_JSON_KEY]),
                        srsStates = parseSrsStates(preferences[SRS_STATES_JSON_KEY]),
                        studyStreak = parseStudyStreak(preferences[STUDY_STREAK_JSON_KEY]),
                        coloringProgress = parseColoringProgress(preferences[COLORING_PROGRESS_JSON_KEY]),
                    )
                    BackupManager.mergeProgress(current, incoming)
                }
            }

            if (target.learnedVocabIds.isEmpty()) {
                preferences.remove(LEARNED_VOCAB_IDS_KEY)
            } else {
                preferences[LEARNED_VOCAB_IDS_KEY] = target.learnedVocabIds
            }

            if (target.understoodGrammarIds.isEmpty()) {
                preferences.remove(UNDERSTOOD_GRAMMAR_IDS_KEY)
            } else {
                preferences[UNDERSTOOD_GRAMMAR_IDS_KEY] = target.understoodGrammarIds
            }

            if (target.completedExerciseIds.isEmpty()) {
                preferences.remove(COMPLETED_EXERCISE_IDS_KEY)
            } else {
                preferences[COMPLETED_EXERCISE_IDS_KEY] = target.completedExerciseIds
            }

            if (target.starredVocabIds.isEmpty()) {
                preferences.remove(STARRED_VOCAB_IDS_KEY)
            } else {
                preferences[STARRED_VOCAB_IDS_KEY] = target.starredVocabIds
            }

            if (target.quizBestScores.isEmpty()) {
                preferences.remove(QUIZ_BEST_SCORES_JSON_KEY)
            } else {
                preferences[QUIZ_BEST_SCORES_JSON_KEY] = progressJson.encodeToString(target.quizBestScores)
            }

            if (target.srsStates.isEmpty()) {
                preferences.remove(SRS_STATES_JSON_KEY)
            } else {
                preferences[SRS_STATES_JSON_KEY] = progressJson.encodeToString(target.srsStates)
            }

            if (target.studyStreak == StudyStreakState()) {
                preferences.remove(STUDY_STREAK_JSON_KEY)
            } else {
                preferences[STUDY_STREAK_JSON_KEY] = progressJson.encodeToString(target.studyStreak)
            }

            val cleanedColoring = target.coloringProgress.filterValues { it.isNotEmpty() }
            if (cleanedColoring.isEmpty()) {
                preferences.remove(COLORING_PROGRESS_JSON_KEY)
            } else {
                preferences[COLORING_PROGRESS_JSON_KEY] = progressJson.encodeToString(cleanedColoring)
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
            preferences.remove(SRS_STATES_JSON_KEY)
            preferences.remove(STUDY_STREAK_JSON_KEY)
            preferences.remove(COLORING_PROGRESS_JSON_KEY)
        }
    }

    companion object {
        val LEARNED_VOCAB_IDS_KEY = stringSetPreferencesKey("learned_vocab_ids")
        val UNDERSTOOD_GRAMMAR_IDS_KEY = stringSetPreferencesKey("understood_grammar_ids")
        val COMPLETED_EXERCISE_IDS_KEY = stringSetPreferencesKey("completed_exercise_ids")
        val STARRED_VOCAB_IDS_KEY = stringSetPreferencesKey("starred_vocab_ids")
        val QUIZ_BEST_SCORES_JSON_KEY = stringPreferencesKey("quiz_best_scores_json")
        val SRS_STATES_JSON_KEY = stringPreferencesKey("srs_states_json")
        val STUDY_STREAK_JSON_KEY = stringPreferencesKey("study_streak_json")
        val COLORING_PROGRESS_JSON_KEY = stringPreferencesKey("coloring_progress_json")
        val SELECTED_LEVEL_ID_KEY = stringPreferencesKey("selected_level_id")
        val WRITING_STYLUS_ONLY_KEY = booleanPreferencesKey("writing_stylus_only")
        val WRITING_BRUSH_MODE_KEY = stringPreferencesKey("writing_brush_mode")
        val COLORING_PLAY_MODE_KEY = stringPreferencesKey("coloring_play_mode")
        val COLORING_SOUND_ENABLED_KEY = booleanPreferencesKey("coloring_sound_enabled")

        private val progressJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        internal fun parseQuizBestScores(rawJson: String?): Map<String, Int> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            return try {
                progressJson.decodeFromString<Map<String, Int>>(rawJson)
            } catch (_: Exception) {
                emptyMap()
            }
        }

        internal fun parseSrsStates(rawJson: String?): Map<String, SrsCardState> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            return try {
                progressJson.decodeFromString<Map<String, SrsCardState>>(rawJson)
            } catch (_: Exception) {
                emptyMap()
            }
        }

        internal fun parseStudyStreak(rawJson: String?): StudyStreakState {
            if (rawJson.isNullOrBlank()) return StudyStreakState()
            return try {
                progressJson.decodeFromString<StudyStreakState>(rawJson)
            } catch (_: Exception) {
                StudyStreakState()
            }
        }

        internal fun parseColoringProgress(rawJson: String?): Map<String, Set<String>> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            return try {
                progressJson.decodeFromString<Map<String, Set<String>>>(rawJson)
                    .filterValues { it.isNotEmpty() }
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }
}
