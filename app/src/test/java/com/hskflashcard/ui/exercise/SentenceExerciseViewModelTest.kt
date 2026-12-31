package com.hskflashcard.ui.exercise

import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.model.CourseData
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.Lesson
import com.hskflashcard.data.model.SentenceExercise
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.FakeTtsSpeaker
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.SpokenCall
import com.hskflashcard.testutil.TestCourseFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SentenceExerciseViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun startsAtFirstUncompletedOrZeroWhenAllCompleted() = runTest {
        val partialRepo = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(completedExerciseIds = setOf("l2_s1")),
        )
        val partialVm = SentenceExerciseViewModel("lesson_2", partialRepo, FakeTtsSpeaker()) { it.reversed() }
        advanceUntilIdle()

        assertEquals(1, partialVm.uiState.value.currentIndex)
        assertEquals("l2_s2", partialVm.uiState.value.currentExercise?.id)

        val allDoneRepo = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(completedExerciseIds = setOf("l2_s1", "l2_s2")),
        )
        val allDoneVm = SentenceExerciseViewModel("lesson_2", allDoneRepo, FakeTtsSpeaker()) { it.reversed() }
        advanceUntilIdle()

        assertEquals(0, allDoneVm.uiState.value.currentIndex)
        assertEquals("l2_s1", allDoneVm.uiState.value.currentExercise?.id)
    }

    @Test
    fun guaranteesDifferentOrderEvenWhenShufflerReturnsIdentity() = runTest {
        var calls = 0
        val identityShuffler: (List<TokenChip>) -> List<TokenChip> = { tokens ->
            calls += 1
            tokens
        }
        val viewModel = SentenceExerciseViewModel(
            lessonId = "lesson_2",
            courseRepository = FakeCourseRepository(TestCourseFixtures.sampleCourse),
            ttsSpeaker = FakeTtsSpeaker(),
            shuffler = identityShuffler,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(SentenceExerciseViewModel.MAX_SHUFFLE_ATTEMPTS, calls)
        assertNotEquals(
            state.currentExercise?.correctTokens,
            state.bankTokens.map { it.text },
        )
    }

    @Test
    fun doesNotLoopForeverWhenAllTokensAreIdentical() = runTest {
        val identicalCourse = CourseData(
            level = "HSK 1",
            version = "HSK 3.0",
            lessons = listOf(
                Lesson(
                    id = "lesson_same",
                    lessonNumber = 1,
                    titleHanzi = "测试",
                    titlePinyin = "cèshì",
                    titleVi = "Kiểm tra",
                    sentenceExercises = listOf(
                        SentenceExercise(
                            id = "same_1",
                            correctTokens = listOf("好", "好"),
                            correctSentence = "好好",
                            pinyin = "hǎohǎo",
                            meaningVi = "Tốt tốt",
                        ),
                    ),
                ),
            ),
        )
        var shufflerCalls = 0
        val viewModel = SentenceExerciseViewModel(
            lessonId = "lesson_same",
            courseRepository = FakeCourseRepository(identicalCourse),
            ttsSpeaker = FakeTtsSpeaker(),
            shuffler = {
                shufflerCalls += 1
                it
            },
        )
        advanceUntilIdle()

        assertEquals(0, shufflerCalls)
        assertEquals(listOf("好", "好"), viewModel.uiState.value.bankTokens.map { it.text })
    }

    @Test
    fun duplicateTokensUseDistinctUidsAndPassWhenSwapped() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = SentenceExerciseViewModel(
            lessonId = "lesson_3",
            courseRepository = repository,
            ttsSpeaker = tts,
            shuffler = { it.reversed() },
        )
        advanceUntilIdle()

        val woChips = viewModel.uiState.value.bankTokens.filter { it.text == "我" }
        assertEquals(2, woChips.size)
        assertNotEquals(woChips[0].uid, woChips[1].uid)

        // Selecting one "我" chip must leave the second "我" chip inside the bank.
        viewModel.selectToken(woChips[0])
        assertEquals(1, viewModel.uiState.value.bankTokens.count { it.text == "我" })
        assertEquals(1, viewModel.uiState.value.selectedTokens.count { it.text == "我" })

        viewModel.deselectToken(woChips[0])
        assertEquals(2, viewModel.uiState.value.bankTokens.count { it.text == "我" })
        assertEquals(0, viewModel.uiState.value.selectedTokens.size)

        // Build correct sentence using the two "我" chips in reversed UID order.
        val expectedOrder = listOf("我", "不是", "老师", "，", "我", "是", "学生", "。")
        val remainingWo = woChips.reversed().toMutableList()
        expectedOrder.forEach { text ->
            val chip = if (text == "我") {
                remainingWo.removeAt(0)
            } else {
                viewModel.uiState.value.bankTokens.first { it.text == text }
            }
            viewModel.selectToken(chip)
        }

        viewModel.checkAnswer()
        advanceUntilIdle()

        assertEquals(ExerciseCheckState.CORRECT, viewModel.uiState.value.checkState)
        assertEquals(setOf("l3_s1"), repository.progress.first().completedExerciseIds)
        assertEquals(1, repository.studyActivityCount)
        assertEquals(
            listOf(SpokenCall("我不是老师，我是学生。", TtsSpeaker.NORMAL_SPEECH_RATE)),
            tts.spokenCalls,
        )
    }

    @Test
    fun wrongAnswerSupportsRetryAndRevealWithoutMarkingCompleted() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = SentenceExerciseViewModel(
            lessonId = "lesson_2",
            courseRepository = repository,
            ttsSpeaker = tts,
            shuffler = { it.reversed() },
        )
        advanceUntilIdle()

        // Pick in wrong (reversed) order.
        viewModel.uiState.value.bankTokens.forEach { viewModel.selectToken(it) }
        viewModel.checkAnswer()
        advanceUntilIdle()

        assertEquals(ExerciseCheckState.INCORRECT, viewModel.uiState.value.checkState)
        assertTrue(repository.progress.first().completedExerciseIds.isEmpty())
        assertEquals(0, repository.studyActivityCount)
        assertTrue(tts.spokenCalls.isEmpty())

        viewModel.retryCurrentExercise()
        advanceUntilIdle()

        assertEquals(ExerciseCheckState.IDLE, viewModel.uiState.value.checkState)
        assertTrue(viewModel.uiState.value.selectedTokens.isEmpty())
        assertEquals(4, viewModel.uiState.value.bankTokens.size)

        viewModel.revealAnswer()
        advanceUntilIdle()

        val revealed = viewModel.uiState.value
        assertEquals(ExerciseCheckState.ANSWER_REVEALED, revealed.checkState)
        assertEquals(listOf("我", "叫", "李文", "。"), revealed.selectedTokens.map { it.text })
        assertTrue(revealed.bankTokens.isEmpty())
        assertTrue(repository.progress.first().completedExerciseIds.isEmpty())
        assertEquals(0, repository.studyActivityCount)
        assertEquals(
            listOf(SpokenCall("我叫李文。", TtsSpeaker.NORMAL_SPEECH_RATE)),
            tts.spokenCalls,
        )
    }

    @Test
    fun nextExerciseCompletesSessionAndRestartResetsToFirstExercise() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = SentenceExerciseViewModel(
            lessonId = "lesson_2",
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            shuffler = { it.reversed() },
        )
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.currentIndex)
        viewModel.nextExercise()
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.currentIndex)
        assertTrue(viewModel.uiState.value.isLastExercise)

        viewModel.nextExercise()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSessionCompleted)

        viewModel.restartSession()
        advanceUntilIdle()

        val restarted = viewModel.uiState.value
        assertFalse(restarted.isSessionCompleted)
        assertEquals(0, restarted.currentIndex)
        assertEquals(ExerciseCheckState.IDLE, restarted.checkState)
        assertTrue(restarted.selectedTokens.isEmpty())
    }
}
