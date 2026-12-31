package com.hskflashcard.ui.quiz

import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.FakeTtsSpeaker
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.SpokenCall
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuizViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun buildCourse(): CourseData {
        val lesson1 = Lesson(
            id = "lesson_1",
            lessonNumber = 1,
            titleHanzi = "问候",
            titlePinyin = "Wènhòu",
            titleVi = "Chào hỏi",
            vocabularies = listOf(
                VocabWord("v1", "你好", "Nhĩ hảo", "nǐ hǎo", "Xin chào", "你好！", "Nǐ hǎo!", "Xin chào!"),
                VocabWord("v2", "谢谢", "Tạ tạ", "xièxie", "Cảm ơn", "谢谢！", "Xièxie!", "Cảm ơn!"),
                VocabWord("v3", "再见", "Tái kiến", "zàijiàn", "Tạm biệt", "再见！", "Zàijiàn!", "Tạm biệt!"),
                VocabWord("v4", "老师", "Lão sư", "lǎoshī", "Giáo viên", "老师好！", "Lǎoshī hǎo!", "Chào thầy!"),
            ),
        )
        return CourseData(level = "HSK 1", version = "HSK 3.0", lessons = listOf(lesson1))
    }

    @Test
    fun listenToViAutoSpeaksOnceOnStartAndOnceOnNextQuestion() = runTest {
        val tts = FakeTtsSpeaker(TtsStatus.INITIALIZING)
        val viewModel = QuizViewModel(
            scope = QuizScope.Lesson("lesson_1"),
            courseRepository = FakeCourseRepository(buildCourse()),
            ttsSpeaker = tts,
            random = Random(42),
            maxQuestions = 2,
        )
        advanceUntilIdle()

        // While TTS is initializing, nothing is spoken yet.
        assertTrue(tts.spokenCalls.isEmpty())

        // Once TTS becomes READY, pending question auto-speaks exactly once.
        tts.emitStatus(TtsStatus.READY)
        advanceUntilIdle()
        val firstWord = viewModel.uiState.value.currentQuestion!!.targetWord.hanzi
        assertEquals(listOf(SpokenCall(firstWord, TtsSpeaker.NORMAL_SPEECH_RATE)), tts.spokenCalls)

        // Emitting READY again must not replay the same question.
        tts.emitStatus(TtsStatus.READY)
        advanceUntilIdle()
        assertEquals(1, tts.spokenCalls.size)

        // Answering and moving to next question auto-speaks the second word exactly once.
        viewModel.selectOption(viewModel.uiState.value.currentQuestion!!.targetWord.id)
        viewModel.nextQuestion()
        advanceUntilIdle()
        val secondWord = viewModel.uiState.value.currentQuestion!!.targetWord.hanzi
        assertEquals(
            listOf(
                SpokenCall(firstWord, TtsSpeaker.NORMAL_SPEECH_RATE),
                SpokenCall(secondWord, TtsSpeaker.NORMAL_SPEECH_RATE),
            ),
            tts.spokenCalls,
        )
    }

    @Test
    fun nonListeningModesDoNotAutoSpeak() = runTest {
        val tts = FakeTtsSpeaker(TtsStatus.READY)
        val viewModel = QuizViewModel(
            scope = QuizScope.Lesson("lesson_1"),
            courseRepository = FakeCourseRepository(buildCourse()),
            ttsSpeaker = tts,
            random = Random(1),
            maxQuestions = 2,
        )
        advanceUntilIdle()
        tts.spokenCalls.clear()

        viewModel.selectMode(QuizMode.HANZI_TO_VI)
        advanceUntilIdle()
        assertTrue(tts.spokenCalls.isEmpty())

        viewModel.selectMode(QuizMode.VI_TO_HANZI)
        advanceUntilIdle()
        assertTrue(tts.spokenCalls.isEmpty())
    }

    @Test
    fun locksAnswerScoresTracksWrongAnswersAndUpdatesBestScoreOnlyWhenHigher() = runTest {
        val repository = FakeCourseRepository(
            courseData = buildCourse(),
            initialProgress = CourseProgress(
                quizBestScores = mapOf("lesson_1:HANZI_TO_VI" to 1),
            ),
        )
        val viewModel = QuizViewModel(
            scope = QuizScope.Lesson("lesson_1"),
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            random = Random(10),
            maxQuestions = 3,
        )
        advanceUntilIdle()
        viewModel.selectMode(QuizMode.HANZI_TO_VI)
        advanceUntilIdle()

        // Q1: answer correctly and verify a second tap is ignored.
        val q1 = viewModel.uiState.value.currentQuestion!!
        val q1Wrong = q1.options.first { !it.isCorrect }
        viewModel.selectOption(q1.targetWord.id)
        viewModel.selectOption(q1Wrong.word.id)
        advanceUntilIdle()
        assertEquals(q1.targetWord.id, viewModel.uiState.value.selectedOptionWordId)
        assertEquals(1, viewModel.uiState.value.score)
        assertEquals(1, repository.studyActivityCount)
        assertTrue(viewModel.uiState.value.wrongAnswers.isEmpty())

        viewModel.nextQuestion()
        advanceUntilIdle()

        // Q2: answer wrong.
        val q2 = viewModel.uiState.value.currentQuestion!!
        val q2Wrong = q2.options.first { !it.isCorrect }
        viewModel.selectOption(q2Wrong.word.id)
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.score)
        assertEquals(2, repository.studyActivityCount)
        assertEquals(listOf(q2.targetWord.id), viewModel.uiState.value.wrongAnswers.map { it.question.targetWord.id })

        viewModel.nextQuestion()
        advanceUntilIdle()

        // Q3: answer correctly -> final score 2/3 beats old best 1.
        val q3 = viewModel.uiState.value.currentQuestion!!
        viewModel.selectOption(q3.targetWord.id)
        viewModel.nextQuestion()
        advanceUntilIdle()

        val done = viewModel.uiState.value
        assertTrue(done.isCompleted)
        assertEquals(2, done.score)
        assertEquals(3, repository.studyActivityCount)
        assertEquals(1, done.previousBestScore)
        assertEquals(2, done.currentBestScore)
        assertTrue(done.isNewBestScore)
        assertEquals(2, repository.progress.first().quizBestScores["lesson_1:HANZI_TO_VI"])

        // Restart and score 0/3 -> must NOT overwrite best score 2.
        viewModel.restartQuiz()
        advanceUntilIdle()
        repeat(3) {
            val q = viewModel.uiState.value.currentQuestion!!
            viewModel.selectOption(q.options.first { !it.isCorrect }.word.id)
            viewModel.nextQuestion()
            advanceUntilIdle()
        }

        val lowerDone = viewModel.uiState.value
        assertTrue(lowerDone.isCompleted)
        assertEquals(0, lowerDone.score)
        assertEquals(2, lowerDone.previousBestScore)
        assertEquals(2, lowerDone.currentBestScore)
        assertFalse(lowerDone.isNewBestScore)
        assertEquals(2, repository.progress.first().quizBestScores["lesson_1:HANZI_TO_VI"])
    }

    @Test
    fun insufficientStarredWordsShowsFriendlyStateInsteadOfCrashing() = runTest {
        val repository = FakeCourseRepository(
            courseData = buildCourse(),
            initialProgress = CourseProgress(starredVocabIds = setOf("v1", "v2")),
        )
        val viewModel = QuizViewModel(
            scope = QuizScope.Starred,
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isInsufficientWords)
        assertEquals(2, state.insufficientWordsCount)
        assertTrue(state.questions.isEmpty())
    }

    @Test
    fun lessonQuizUsesOnlySameLevelDistractorsWhileStarredQuizSpansAllLevels() = runTest {
        val hsk1Course = buildCourse()
        val hsk2Course = com.hskflashcard.testutil.TestCourseFixtures.sampleHsk2Course
        val hsk1Ids = hsk1Course.lessons.flatMap { it.vocabularies }.map { it.id }.toSet()
        val hsk2Ids = hsk2Course.lessons.flatMap { it.vocabularies }.map { it.id }.toSet()

        val repository = FakeCourseRepository(
            coursesByLevelId = mapOf(
                "hsk1" to hsk1Course,
                "hsk2" to hsk2Course,
            ),
            initialProgress = CourseProgress(
                starredVocabIds = setOf("v1", "v2", "hsk2_l1_v1", "hsk2_l1_v2"),
            ),
        )

        val lessonVm = QuizViewModel(
            scope = QuizScope.Lesson("lesson_1"),
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            random = Random(7),
            maxQuestions = 4,
        )
        advanceUntilIdle()
        val lessonQuestions = lessonVm.uiState.value.questions
        assertEquals(4, lessonQuestions.size)
        assertTrue(lessonQuestions.all { q -> q.options.all { it.word.id in hsk1Ids } })
        assertTrue(lessonQuestions.none { q -> q.options.any { it.word.id in hsk2Ids } })

        val starredVm = QuizViewModel(
            scope = QuizScope.Starred,
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            random = Random(7),
            maxQuestions = 4,
        )
        advanceUntilIdle()
        val starredTargetIds = starredVm.uiState.value.questions.map { it.targetWord.id }.toSet()
        assertTrue(starredTargetIds.any { it in hsk1Ids })
        assertTrue(starredTargetIds.any { it in hsk2Ids })
    }
}
