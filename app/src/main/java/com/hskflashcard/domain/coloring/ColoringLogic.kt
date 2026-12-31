package com.hskflashcard.domain.coloring

import com.hskflashcard.data.model.ArtworkUnlockType
import com.hskflashcard.data.model.ColorRegion
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.domain.srs.StreakCalculator
import com.hskflashcard.ui.quiz.QuizGenerator
import com.hskflashcard.ui.quiz.QuizMode
import kotlin.math.roundToInt

data class ArtworkUnlockStatus(
    val isUnlocked: Boolean,
    val progressLabel: String,
    val currentValue: Int,
    val targetValue: Int,
)

object ColoringLogic {
    private const val COMPLETION_THRESHOLD_PERCENT = 70

    fun isLessonCompleted(
        lesson: Lesson,
        progress: CourseProgress,
    ): Boolean {
        val vocabCount = lesson.vocabularies.size
        val vocabPassed = vocabCount > 0 &&
            lesson.vocabularies.count { it.id in progress.learnedVocabIds } * 100 >=
            vocabCount * COMPLETION_THRESHOLD_PERCENT

        val exercisePassed = lesson.sentenceExercises.isNotEmpty() &&
            lesson.sentenceExercises.all { it.id in progress.completedExerciseIds }

        val quizTotal = minOf(vocabCount, QuizGenerator.DEFAULT_MAX_QUESTIONS)
        val bestQuizScore = QuizMode.entries
            .mapNotNull { mode -> progress.quizBestScores["${lesson.id}:${mode.name}"] }
            .maxOrNull() ?: 0
        val quizPassed = quizTotal > 0 &&
            bestQuizScore * 100 >= quizTotal * COMPLETION_THRESHOLD_PERCENT

        return vocabPassed || exercisePassed || quizPassed
    }

    fun countCompletedLessons(
        courses: List<CourseData>,
        progress: CourseProgress,
    ): Int = courses
        .flatMap { it.lessons }
        .distinctBy { it.id }
        .count { lesson -> isLessonCompleted(lesson, progress) }

    fun achievedStreakDays(
        studyStreak: StudyStreakState,
        todayEpochDay: Long,
    ): Int = maxOf(
        StreakCalculator.effectiveCurrentStreak(studyStreak, todayEpochDay),
        studyStreak.longestStreak,
    )

    fun evaluateUnlock(
        artwork: ColoringArtwork,
        completedLessonsCount: Int,
        achievedStreakDays: Int,
    ): ArtworkUnlockStatus = when (artwork.unlockType) {
        ArtworkUnlockType.FREE -> ArtworkUnlockStatus(
            isUnlocked = true,
            progressLabel = "Miễn phí",
            currentValue = 0,
            targetValue = 0,
        )

        ArtworkUnlockType.COMPLETED_LESSONS -> {
            val target = artwork.unlockThreshold.coerceAtLeast(0)
            val unlocked = completedLessonsCount >= target
            ArtworkUnlockStatus(
                isUnlocked = unlocked,
                progressLabel = if (unlocked) {
                    "Đã mở khóa"
                } else {
                    "Hoàn thành $completedLessonsCount/$target bài học"
                },
                currentValue = completedLessonsCount.coerceAtMost(target),
                targetValue = target,
            )
        }

        ArtworkUnlockType.STREAK_DAYS -> {
            val target = artwork.unlockThreshold.coerceAtLeast(0)
            val unlocked = achievedStreakDays >= target
            ArtworkUnlockStatus(
                isUnlocked = unlocked,
                progressLabel = if (unlocked) {
                    "Đã mở khóa"
                } else {
                    "Chuỗi $achievedStreakDays/$target ngày"
                },
                currentValue = achievedStreakDays.coerceAtMost(target),
                targetValue = target,
            )
        }
    }

    fun validFilledRegionIds(
        artwork: ColoringArtwork,
        filledRegionIds: Set<String>,
    ): Set<String> {
        if (filledRegionIds.isEmpty()) return emptySet()
        val validIds = artwork.regions.mapTo(mutableSetOf()) { it.id }
        return filledRegionIds.filterTo(mutableSetOf()) { it in validIds }
    }

    fun filledCount(
        artwork: ColoringArtwork,
        filledRegionIds: Set<String>,
    ): Int = validFilledRegionIds(artwork, filledRegionIds).size

    fun isArtworkCompleted(
        artwork: ColoringArtwork,
        filledRegionIds: Set<String>,
    ): Boolean = artwork.regions.isNotEmpty() &&
        filledCount(artwork, filledRegionIds) >= artwork.regions.size

    fun completionFraction(
        artwork: ColoringArtwork,
        filledRegionIds: Set<String>,
    ): Float {
        if (artwork.regions.isEmpty()) return 0f
        return (filledCount(artwork, filledRegionIds).toFloat() / artwork.regions.size).coerceIn(0f, 1f)
    }

    fun completionPercent(
        artwork: ColoringArtwork,
        filledRegionIds: Set<String>,
    ): Int {
        if (artwork.regions.isEmpty()) return 0
        if (isArtworkCompleted(artwork, filledRegionIds)) return 100
        return (completionFraction(artwork, filledRegionIds) * 100f).roundToInt().coerceIn(0, 99)
    }

    fun completedColorNumbers(
        artwork: ColoringArtwork,
        filledRegionIds: Set<String>,
    ): Set<Int> = artwork.palette
        .map { it.number }
        .filterTo(mutableSetOf()) { colorNumber ->
            val colorRegions = artwork.regions.filter { it.colorNumber == colorNumber }
            colorRegions.isNotEmpty() && colorRegions.all { it.id in filledRegionIds }
        }

    fun remainingCountForColor(
        artwork: ColoringArtwork,
        colorNumber: Int,
        filledRegionIds: Set<String>,
    ): Int = artwork.regions.count { it.colorNumber == colorNumber && it.id !in filledRegionIds }

    fun nextIncompleteColorNumber(
        artwork: ColoringArtwork,
        currentColorNumber: Int,
        filledRegionIds: Set<String>,
    ): Int? {
        val orderedColors = artwork.palette.map { it.number }.sorted()
        if (orderedColors.isEmpty()) return null
        val completed = completedColorNumbers(artwork, filledRegionIds)
        val startIndex = orderedColors.indexOf(currentColorNumber).coerceAtLeast(0)
        for (offset in 1..orderedColors.size) {
            val candidate = orderedColors[(startIndex + offset) % orderedColors.size]
            if (candidate !in completed) {
                return candidate
            }
        }
        return null
    }

    fun pickHintRegion(
        artwork: ColoringArtwork,
        selectedColorNumber: Int,
        filledRegionIds: Set<String>,
    ): ColorRegion? {
        artwork.regions.firstOrNull {
            it.colorNumber == selectedColorNumber && it.id !in filledRegionIds
        }?.let { return it }
        return artwork.regions.firstOrNull { it.id !in filledRegionIds }
    }
}
