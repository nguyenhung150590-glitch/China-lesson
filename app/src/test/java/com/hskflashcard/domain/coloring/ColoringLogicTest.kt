package com.hskflashcard.domain.coloring

import com.hskflashcard.data.model.ArtworkUnlockType
import com.hskflashcard.data.model.ColorPaletteItem
import com.hskflashcard.data.model.ColorRegion
import com.hskflashcard.data.model.ColoringArtwork
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.SentenceExercise
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.data.model.VocabWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColoringLogicTest {

    private fun makeWord(id: String): VocabWord =
        VocabWord(id, "字", null, "zì", "Chữ $id", "字。", "Zì.", "Chữ.")

    private val lessonByVocab = Lesson(
        id = "l_vocab",
        lessonNumber = 1,
        titleHanzi = "一",
        titlePinyin = "Yī",
        titleVi = "Một",
        vocabularies = (1..10).map { makeWord("v_$it") },
    )

    private val lessonByExercise = Lesson(
        id = "l_ex",
        lessonNumber = 2,
        titleHanzi = "二",
        titlePinyin = "Èr",
        titleVi = "Hai",
        vocabularies = (1..5).map { makeWord("e_v_$it") },
        sentenceExercises = listOf(
            SentenceExercise("ex_1", listOf("我", "好"), "我好。", "Wǒ hǎo.", "Tôi khỏe."),
            SentenceExercise("ex_2", listOf("你", "好"), "你好。", "Nǐ hǎo.", "Chào bạn."),
        ),
    )

    private val lessonByQuiz = Lesson(
        id = "l_quiz",
        lessonNumber = 3,
        titleHanzi = "三",
        titlePinyin = "Sān",
        titleVi = "Ba",
        vocabularies = (1..15).map { makeWord("q_v_$it") },
    )

    private val sampleArtwork = ColoringArtwork(
        id = "art_test",
        titleHanzi = "测试",
        titlePinyin = "Cèshì",
        titleVi = "Thử",
        unlockType = ArtworkUnlockType.COMPLETED_LESSONS,
        unlockThreshold = 2,
        palette = listOf(
            ColorPaletteItem(1, "#D93829", "红", "hóng", "Đỏ"),
            ColorPaletteItem(2, "#4A90B8", "蓝", "lán", "Xanh"),
            ColorPaletteItem(3, "#F4B942", "黄", "huáng", "Vàng"),
        ),
        regions = listOf(
            ColorRegion("r1", 1, "M 0 0 L 100 0 L 100 100 L 0 100 Z", 50f, 50f),
            ColorRegion("r2", 1, "M 100 0 L 200 0 L 200 100 L 100 100 Z", 150f, 50f),
            ColorRegion("r3", 2, "M 200 0 L 300 0 L 300 100 L 200 100 Z", 250f, 50f),
            ColorRegion("r4", 3, "M 300 0 L 400 0 L 400 100 L 300 100 Z", 350f, 50f),
        ),
    )

    @Test
    fun countCompletedLessonsHandlesVocab70PercentExercise100PercentAndQuiz70Percent() {
        val course = CourseData("HSK 1", "HSK 3.0", listOf(lessonByVocab, lessonByExercise, lessonByQuiz))

        // 6/10 vocab (<70%), 1/2 exercises (<100%), quiz 6/10 (<70%) -> 0 completed.
        val partialProgress = CourseProgress(
            learnedVocabIds = (1..6).map { "v_$it" }.toSet(),
            completedExerciseIds = setOf("ex_1"),
            quizBestScores = mapOf("l_quiz:HANZI_TO_VI" to 6),
        )
        assertEquals(0, ColoringLogic.countCompletedLessons(listOf(course), partialProgress))

        // 7/10 vocab, 2/2 exercises, quiz 7/10 (quiz total capped at 10) -> all 3 completed.
        val fullProgress = CourseProgress(
            learnedVocabIds = (1..7).map { "v_$it" }.toSet(),
            completedExerciseIds = setOf("ex_1", "ex_2"),
            quizBestScores = mapOf("l_quiz:LISTEN_TO_VI" to 7),
        )
        assertEquals(3, ColoringLogic.countCompletedLessons(listOf(course), fullProgress))
    }

    @Test
    fun evaluateUnlockCoversFreeLessonsAndStreakKeepingEarnedLongestStreak() {
        val free = sampleArtwork.copy(unlockType = ArtworkUnlockType.FREE, unlockThreshold = 0)
        assertTrue(ColoringLogic.evaluateUnlock(free, 0, 0).isUnlocked)

        val lockedLessons = ColoringLogic.evaluateUnlock(sampleArtwork, completedLessonsCount = 1, achievedStreakDays = 0)
        assertFalse(lockedLessons.isUnlocked)
        assertEquals("Hoàn thành 1/2 bài học", lockedLessons.progressLabel)

        val unlockedLessons = ColoringLogic.evaluateUnlock(sampleArtwork, completedLessonsCount = 2, achievedStreakDays = 0)
        assertTrue(unlockedLessons.isUnlocked)

        val streakArtwork = sampleArtwork.copy(unlockType = ArtworkUnlockType.STREAK_DAYS, unlockThreshold = 3)
        val lockedStreak = ColoringLogic.evaluateUnlock(streakArtwork, 0, 2)
        assertFalse(lockedStreak.isUnlocked)
        assertEquals("Chuỗi 2/3 ngày", lockedStreak.progressLabel)

        // Streak expired today, but longestStreak was 3 -> still unlocked.
        val achieved = ColoringLogic.achievedStreakDays(
            studyStreak = StudyStreakState(currentStreak = 3, longestStreak = 3, lastStudyEpochDay = 100L),
            todayEpochDay = 110L,
        )
        assertEquals(3, achieved)
        assertTrue(ColoringLogic.evaluateUnlock(streakArtwork, 0, achieved).isUnlocked)
    }

    @Test
    fun progressColorsAutoAdvanceAndHintWorkAccurately() {
        assertEquals(0, ColoringLogic.completionPercent(sampleArtwork, emptySet()))
        assertEquals(2, ColoringLogic.remainingCountForColor(sampleArtwork, 1, emptySet()))
        assertEquals("r1", ColoringLogic.pickHintRegion(sampleArtwork, 1, emptySet())?.id)

        val halfColor1 = setOf("r1")
        assertEquals(25, ColoringLogic.completionPercent(sampleArtwork, halfColor1))
        assertTrue(ColoringLogic.completedColorNumbers(sampleArtwork, halfColor1).isEmpty())
        assertEquals("r2", ColoringLogic.pickHintRegion(sampleArtwork, 1, halfColor1)?.id)

        val color1Done = setOf("r1", "r2")
        assertEquals(50, ColoringLogic.completionPercent(sampleArtwork, color1Done))
        assertEquals(setOf(1), ColoringLogic.completedColorNumbers(sampleArtwork, color1Done))
        assertEquals(2, ColoringLogic.nextIncompleteColorNumber(sampleArtwork, 1, color1Done))

        // 3/4 filled -> 75%, ignores unknown region ids.
        val threeFilled = setOf("r1", "r2", "r3", "ghost")
        assertEquals(3, ColoringLogic.filledCount(sampleArtwork, threeFilled))
        assertEquals(75, ColoringLogic.completionPercent(sampleArtwork, threeFilled))
        assertEquals(3, ColoringLogic.nextIncompleteColorNumber(sampleArtwork, 2, threeFilled))

        // Complete all -> 100% and no next color / no hint.
        val allFilled = setOf("r1", "r2", "r3", "r4")
        assertTrue(ColoringLogic.isArtworkCompleted(sampleArtwork, allFilled))
        assertEquals(100, ColoringLogic.completionPercent(sampleArtwork, allFilled))
        assertNull(ColoringLogic.nextIncompleteColorNumber(sampleArtwork, 3, allFilled))
        assertNull(ColoringLogic.pickHintRegion(sampleArtwork, 1, allFilled))
    }
}
