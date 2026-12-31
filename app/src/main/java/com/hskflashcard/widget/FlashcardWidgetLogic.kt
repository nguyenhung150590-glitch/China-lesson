package com.hskflashcard.widget

import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.domain.srs.StreakCalculator

enum class WidgetDeckKind {
    DUE,
    STARRED,
    LEVEL,
    EMPTY,
}

data class WidgetUiPrefsState(
    val currentVocabId: String? = null,
    val isFlipped: Boolean = false,
    val rotationOffset: Int = 0,
)

data class WidgetDeckCandidate(
    val kind: WidgetDeckKind,
    val words: List<VocabWord>,
    val sourceLabel: String,
)

data class WidgetCardDisplayState(
    val word: VocabWord?,
    val isFlipped: Boolean,
    val sourceKind: WidgetDeckKind,
    val sourceLabel: String,
    val streakDays: Int,
    val cardIndex: Int,
    val totalInDeck: Int,
    val persistedState: WidgetUiPrefsState,
)

/**
 * Pure Kotlin card-selection and interaction logic for the Flashcard AppWidget.
 * Priority order: cross-level due SRS cards -> cross-level starred cards -> selected level words.
 */
object FlashcardWidgetLogic {

    fun selectDeck(
        coursesByLevelId: Map<String, CourseData>,
        selectedLevelId: String,
        progress: CourseProgress,
        todayEpochDay: Long,
    ): WidgetDeckCandidate {
        val orderedCourses = CourseLevelCatalog.supportedLevels.mapNotNull { level ->
            coursesByLevelId[level.id]?.let { level to it }
        }
        val allWords = orderedCourses.flatMap { (_, course) ->
            course.lessons
                .sortedBy { it.lessonNumber }
                .flatMap { it.vocabularies }
        }

        // 1. Cross-level due SRS cards ordered by earliest nextReviewEpochDay.
        val dueWords = allWords
            .mapNotNull { word ->
                val srs = progress.srsStates[word.id]
                if (srs != null && srs.nextReviewEpochDay <= todayEpochDay) {
                    word to srs.nextReviewEpochDay
                } else {
                    null
                }
            }
            .sortedBy { it.second }
            .map { it.first }
        if (dueWords.isNotEmpty()) {
            return WidgetDeckCandidate(
                kind = WidgetDeckKind.DUE,
                words = dueWords,
                sourceLabel = "${dueWords.size} đến hạn",
            )
        }

        // 2. Cross-level starred words.
        val starredWords = allWords.filter { it.id in progress.starredVocabIds }
        if (starredWords.isNotEmpty()) {
            return WidgetDeckCandidate(
                kind = WidgetDeckKind.STARRED,
                words = starredWords,
                sourceLabel = "Từ khó",
            )
        }

        // 3. Selected level words (fallback to HSK 1, then first available course).
        val fallbackLevelId = when {
            coursesByLevelId.containsKey(selectedLevelId) -> selectedLevelId
            coursesByLevelId.containsKey(CourseLevelCatalog.DEFAULT_LEVEL_ID) ->
                CourseLevelCatalog.DEFAULT_LEVEL_ID
            else -> orderedCourses.firstOrNull()?.first?.id ?: coursesByLevelId.keys.firstOrNull()
        }
        val selectedCourse = fallbackLevelId?.let { coursesByLevelId[it] }
        val levelWords = selectedCourse?.lessons
            ?.sortedBy { it.lessonNumber }
            ?.flatMap { it.vocabularies }
            .orEmpty()
        if (selectedCourse != null && levelWords.isNotEmpty()) {
            val label = selectedCourse.level.ifBlank {
                CourseLevelCatalog.findById(fallbackLevelId)?.title ?: "HSK 1"
            }
            return WidgetDeckCandidate(
                kind = WidgetDeckKind.LEVEL,
                words = levelWords,
                sourceLabel = label,
            )
        }

        return WidgetDeckCandidate(
            kind = WidgetDeckKind.EMPTY,
            words = emptyList(),
            sourceLabel = "",
        )
    }

    fun resolveDisplayState(
        coursesByLevelId: Map<String, CourseData>,
        selectedLevelId: String,
        progress: CourseProgress,
        todayEpochDay: Long,
        prefsState: WidgetUiPrefsState,
    ): WidgetCardDisplayState {
        val deck = selectDeck(coursesByLevelId, selectedLevelId, progress, todayEpochDay)
        val streakDays = StreakCalculator.effectiveCurrentStreak(progress.studyStreak, todayEpochDay)
        if (deck.words.isEmpty()) {
            return emptyDisplayState(streakDays)
        }

        val existingIndex = prefsState.currentVocabId?.let { id ->
            deck.words.indexOfFirst { it.id == id }
        } ?: -1

        val resolvedIndex: Int
        val resolvedFlipped: Boolean
        if (existingIndex >= 0) {
            resolvedIndex = existingIndex
            resolvedFlipped = prefsState.isFlipped
        } else {
            resolvedIndex = wrapIndex(prefsState.rotationOffset, deck.words.size)
            resolvedFlipped = false
        }

        val word = deck.words[resolvedIndex]
        return WidgetCardDisplayState(
            word = word,
            isFlipped = resolvedFlipped,
            sourceKind = deck.kind,
            sourceLabel = deck.sourceLabel,
            streakDays = streakDays,
            cardIndex = resolvedIndex,
            totalInDeck = deck.words.size,
            persistedState = WidgetUiPrefsState(
                currentVocabId = word.id,
                isFlipped = resolvedFlipped,
                rotationOffset = resolvedIndex,
            ),
        )
    }

    fun applyFlip(
        coursesByLevelId: Map<String, CourseData>,
        selectedLevelId: String,
        progress: CourseProgress,
        todayEpochDay: Long,
        prefsState: WidgetUiPrefsState,
    ): WidgetCardDisplayState {
        val current = resolveDisplayState(
            coursesByLevelId = coursesByLevelId,
            selectedLevelId = selectedLevelId,
            progress = progress,
            todayEpochDay = todayEpochDay,
            prefsState = prefsState,
        )
        val word = current.word ?: return current
        val nextFlipped = !current.isFlipped
        return current.copy(
            isFlipped = nextFlipped,
            persistedState = current.persistedState.copy(
                currentVocabId = word.id,
                isFlipped = nextFlipped,
            ),
        )
    }

    fun applyNext(
        coursesByLevelId: Map<String, CourseData>,
        selectedLevelId: String,
        progress: CourseProgress,
        todayEpochDay: Long,
        prefsState: WidgetUiPrefsState,
    ): WidgetCardDisplayState {
        val deck = selectDeck(coursesByLevelId, selectedLevelId, progress, todayEpochDay)
        val streakDays = StreakCalculator.effectiveCurrentStreak(progress.studyStreak, todayEpochDay)
        if (deck.words.isEmpty()) {
            return emptyDisplayState(streakDays)
        }

        val current = resolveDisplayState(
            coursesByLevelId = coursesByLevelId,
            selectedLevelId = selectedLevelId,
            progress = progress,
            todayEpochDay = todayEpochDay,
            prefsState = prefsState,
        )
        val nextIndex = wrapIndex(current.cardIndex + 1, deck.words.size)
        val nextWord = deck.words[nextIndex]
        return WidgetCardDisplayState(
            word = nextWord,
            isFlipped = false,
            sourceKind = deck.kind,
            sourceLabel = deck.sourceLabel,
            streakDays = streakDays,
            cardIndex = nextIndex,
            totalInDeck = deck.words.size,
            persistedState = WidgetUiPrefsState(
                currentVocabId = nextWord.id,
                isFlipped = false,
                rotationOffset = nextIndex,
            ),
        )
    }

    fun applyAfterMarkGood(
        markedVocabId: String,
        coursesByLevelId: Map<String, CourseData>,
        selectedLevelId: String,
        updatedProgress: CourseProgress,
        todayEpochDay: Long,
        previousPrefsState: WidgetUiPrefsState,
    ): WidgetCardDisplayState {
        val deck = selectDeck(coursesByLevelId, selectedLevelId, updatedProgress, todayEpochDay)
        val streakDays = StreakCalculator.effectiveCurrentStreak(updatedProgress.studyStreak, todayEpochDay)
        if (deck.words.isEmpty()) {
            return emptyDisplayState(streakDays)
        }

        val remainingIndex = deck.words.indexOfFirst { it.id == markedVocabId }
        val nextIndex = if (remainingIndex >= 0) {
            // Card is still in the active deck (STARRED or LEVEL), so advance to avoid repeating it.
            wrapIndex(remainingIndex + 1, deck.words.size)
        } else {
            wrapIndex(previousPrefsState.rotationOffset, deck.words.size)
        }

        val nextWord = deck.words[nextIndex]
        return WidgetCardDisplayState(
            word = nextWord,
            isFlipped = false,
            sourceKind = deck.kind,
            sourceLabel = deck.sourceLabel,
            streakDays = streakDays,
            cardIndex = nextIndex,
            totalInDeck = deck.words.size,
            persistedState = WidgetUiPrefsState(
                currentVocabId = nextWord.id,
                isFlipped = false,
                rotationOffset = nextIndex,
            ),
        )
    }

    private fun emptyDisplayState(streakDays: Int): WidgetCardDisplayState = WidgetCardDisplayState(
        word = null,
        isFlipped = false,
        sourceKind = WidgetDeckKind.EMPTY,
        sourceLabel = "",
        streakDays = streakDays,
        cardIndex = 0,
        totalInDeck = 0,
        persistedState = WidgetUiPrefsState(
            currentVocabId = null,
            isFlipped = false,
            rotationOffset = 0,
        ),
    )

    private fun wrapIndex(rawIndex: Int, size: Int): Int =
        ((rawIndex % size) + size) % size
}
