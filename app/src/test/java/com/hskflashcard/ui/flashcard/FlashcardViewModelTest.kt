package com.hskflashcard.ui.flashcard

import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.SrsRating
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlashcardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadsOnlyUnlearnedWordsByDefaultAndPropagatesTtsStatus() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(learnedVocabIds = setOf("l2_v1")),
        )
        val tts = FakeTtsSpeaker(TtsStatus.INITIALIZING)
        val viewModel = FlashcardViewModel("lesson_2", repository, tts)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(FlashcardStudyMode.UNLEARNED_ONLY, state.studyMode)
        assertEquals(listOf("l2_v2", "l2_v3"), state.queue.map { it.id })
        assertEquals(1, state.learnedCountInLesson)
        assertEquals(3, state.totalWordsInLesson)
        assertEquals(TtsStatus.INITIALIZING, state.ttsStatus)
        assertFalse(state.isFlipped)

        tts.emitStatus(TtsStatus.MISSING_DATA)
        advanceUntilIdle()
        assertEquals(TtsStatus.MISSING_DATA, viewModel.uiState.value.ttsStatus)
    }

    @Test
    fun fallsBackToReviewAllWhenAllWordsAlreadyLearned() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(learnedVocabIds = setOf("l2_v1", "l2_v2", "l2_v3")),
        )
        val viewModel = FlashcardViewModel("lesson_2", repository, FakeTtsSpeaker())
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(FlashcardStudyMode.REVIEW_ALL, state.studyMode)
        assertEquals(listOf("l2_v1", "l2_v2", "l2_v3"), state.queue.map { it.id })
        assertFalse(state.isSessionCompleted)
        assertFalse(state.hasUnlearnedWords)
    }

    @Test
    fun againReinsertsCardKeepsDueTodayRecordsStreakAndDoesNotMarkLearned() = runTest {
        val today = 20_000L
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            todayEpochDayProvider = { today },
        )
        val tts = FakeTtsSpeaker()
        val viewModel = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Lesson("lesson_2"),
            courseRepository = repository,
            ttsSpeaker = tts,
            todayEpochDayProvider = { today },
        )
        advanceUntilIdle()

        viewModel.toggleFlip()
        assertTrue(viewModel.uiState.value.isFlipped)

        viewModel.onRateCard(SrsRating.AGAIN)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        // Lesson 2 has 3 cards, so remaining has 2 cards and offset 3 clamps to index 2 (tail).
        assertEquals(listOf("l2_v2", "l2_v3", "l2_v1"), state.queue.map { it.id })
        assertFalse(state.isFlipped)
        assertEquals(0, state.sessionCompletedCount)
        assertEquals(1, tts.stopCount)

        val progress = repository.progress.first()
        assertTrue(progress.learnedVocabIds.isEmpty())
        assertEquals(today, progress.srsStates["l2_v1"]?.nextReviewEpochDay)
        assertEquals(1, progress.studyStreak.currentStreak)
    }

    @Test
    fun againRequeueIsCappedToPreventInfiniteLoopOnSingleCard() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(learnedVocabIds = setOf("l2_v1", "l2_v2")),
            todayEpochDayProvider = { 20_000L },
        )
        val viewModel = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Lesson("lesson_2"),
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            todayEpochDayProvider = { 20_000L },
        )
        advanceUntilIdle()

        repeat(FlashcardViewModel.MAX_AGAIN_REQUEUES_PER_CARD) {
            viewModel.onRateCard(SrsRating.AGAIN)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isSessionCompleted)
            assertEquals(listOf("l2_v3"), viewModel.uiState.value.queue.map { it.id })
        }

        // One more AGAIN after reaching cap advances and finishes the session cleanly.
        viewModel.onRateCard(SrsRating.AGAIN)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSessionCompleted)
        assertEquals(1, viewModel.uiState.value.sessionCompletedCount)
        assertTrue("l2_v3" !in repository.progress.first().learnedVocabIds)
    }

    @Test
    fun hardSchedulesFutureWithoutMarkingLearnedWhileGoodAndEasyMarkLearned() = runTest {
        val today = 20_000L
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            todayEpochDayProvider = { today },
        )
        val viewModel = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Lesson("lesson_2"),
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            todayEpochDayProvider = { today },
        )
        advanceUntilIdle()

        // Card 1: HARD -> removed from session, scheduled tomorrow, NOT learned.
        viewModel.onRateCard(SrsRating.HARD)
        advanceUntilIdle()
        assertEquals(listOf("l2_v2", "l2_v3"), viewModel.uiState.value.queue.map { it.id })
        assertFalse("l2_v1" in repository.progress.first().learnedVocabIds)
        assertEquals(today + 1, repository.progress.first().srsStates["l2_v1"]?.nextReviewEpochDay)

        // Card 2: GOOD -> learned, scheduled +1 day.
        viewModel.onRateCard(SrsRating.GOOD)
        advanceUntilIdle()
        assertTrue("l2_v2" in repository.progress.first().learnedVocabIds)
        assertEquals(today + 1, repository.progress.first().srsStates["l2_v2"]?.nextReviewEpochDay)

        // Card 3: EASY -> learned, scheduled +4 days, session complete.
        viewModel.onRateCard(SrsRating.EASY)
        advanceUntilIdle()
        val progress = repository.progress.first()
        assertEquals(setOf("l2_v2", "l2_v3"), progress.learnedVocabIds)
        assertEquals(today + 4, progress.srsStates["l2_v3"]?.nextReviewEpochDay)
        assertEquals(1, progress.studyStreak.currentStreak)
        assertTrue(viewModel.uiState.value.isSessionCompleted)
    }

    @Test
    fun goodPersistsIdResetsFlipCompletesSessionAndAllowsReviewAll() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(learnedVocabIds = setOf("l2_v1")),
        )
        val tts = FakeTtsSpeaker()
        val viewModel = FlashcardViewModel("lesson_2", repository, tts)
        advanceUntilIdle()

        viewModel.toggleFlip()
        assertTrue(viewModel.uiState.value.isFlipped)

        viewModel.onRateCard(SrsRating.GOOD)
        advanceUntilIdle()

        assertEquals(setOf("l2_v1", "l2_v2"), repository.progress.first().learnedVocabIds)
        assertFalse(viewModel.uiState.value.isFlipped)
        assertEquals(1, viewModel.uiState.value.sessionCompletedCount)
        assertEquals(listOf("l2_v3"), viewModel.uiState.value.queue.map { it.id })

        viewModel.onRateCard(SrsRating.GOOD)
        advanceUntilIdle()

        val completed = viewModel.uiState.value
        assertTrue(completed.isSessionCompleted)
        assertNull(completed.currentCard)
        assertEquals(3, completed.learnedCountInLesson)
        assertEquals(2, tts.stopCount)

        viewModel.toggleFlip()
        viewModel.startReviewAll()
        advanceUntilIdle()

        val review = viewModel.uiState.value
        assertEquals(FlashcardStudyMode.REVIEW_ALL, review.studyMode)
        assertFalse(review.isSessionCompleted)
        assertFalse(review.isFlipped)
        assertEquals(0, review.sessionCompletedCount)
        assertEquals(listOf("l2_v1", "l2_v2", "l2_v3"), review.queue.map { it.id })
    }

    @Test
    fun dueDeckLoadsSortedCourseWordsPreservesOpenCardAndRefreshesOnReplay() = runTest {
        val today = 20_005L
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                srsStates = mapOf(
                    "l2_v1" to SrsCardState("l2_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_005L),
                    "l3_v1" to SrsCardState("l3_v1", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_003L),
                    "l2_v2" to SrsCardState("l2_v2", intervalDays = 2, repetitions = 1, nextReviewEpochDay = 20_007L),
                    "missing_v" to SrsCardState("missing_v", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_001L),
                ),
            ),
            todayEpochDayProvider = { today },
        )
        val viewModel = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Due,
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            todayEpochDayProvider = { today },
        )
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertTrue(initial.isDueDeck)
        // Sorted ascending by nextReviewEpochDay; missing_v and future l2_v2 excluded.
        assertEquals(listOf("l3_v1", "l2_v1"), initial.queue.map { it.id })
        assertEquals(2, initial.dueCountInCourse)

        // Updating DataStore for the open card externally must NOT drop it mid-session.
        repository.recordSrsReview("l3_v1", SrsRating.GOOD)
        advanceUntilIdle()
        assertEquals(listOf("l3_v1", "l2_v1"), viewModel.uiState.value.queue.map { it.id })
        assertEquals(1, viewModel.uiState.value.dueCountInCourse)

        // Replaying refreshes from latest due cards only.
        viewModel.startReviewAll()
        advanceUntilIdle()
        assertEquals(listOf("l2_v1"), viewModel.uiState.value.queue.map { it.id })
        assertEquals(1, viewModel.uiState.value.dueCountInCourse)
    }

    @Test
    fun ttsControlsUseCorrectTextAndSpeechRates() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val tts = FakeTtsSpeaker()
        val viewModel = FlashcardViewModel("lesson_2", repository, tts)
        advanceUntilIdle()

        viewModel.speakCurrentWordNormal()
        viewModel.speakCurrentWordSlow()
        viewModel.speakCurrentExample()

        assertEquals(
            listOf(
                SpokenCall("我", TtsSpeaker.NORMAL_SPEECH_RATE),
                SpokenCall("我", TtsSpeaker.SLOW_SPEECH_RATE),
                SpokenCall("我叫李文。", TtsSpeaker.NORMAL_SPEECH_RATE),
            ),
            tts.spokenCalls,
        )
    }

    @Test
    fun missingLessonIdSetsNotFound() = runTest {
        val viewModel = FlashcardViewModel(
            lessonId = "missing",
            courseRepository = FakeCourseRepository(TestCourseFixtures.sampleCourse),
            ttsSpeaker = FakeTtsSpeaker(),
        )
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.isNotFound)
    }

    @Test
    fun toggleCurrentCardStarUpdatesBookmarkStateAndPersists() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = FlashcardViewModel("lesson_2", repository, FakeTtsSpeaker())
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isCurrentCardStarred)

        viewModel.toggleCurrentCardStar()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isCurrentCardStarred)
        assertEquals(setOf("l2_v1"), repository.progress.first().starredVocabIds)

        viewModel.toggleCurrentCardStar()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isCurrentCardStarred)
        assertTrue(repository.progress.first().starredVocabIds.isEmpty())
    }

    @Test
    fun starredDeckLoadsBookmarkedWordsAcrossLessonsAndRefreshesOnReplay() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(
                learnedVocabIds = setOf("l3_v1"),
                starredVocabIds = setOf("l2_v2", "l3_v1", "nonexistent"),
            ),
        )
        val viewModel = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Starred,
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
        )
        advanceUntilIdle()

        val initial = viewModel.uiState.value
        assertTrue(initial.isStarredDeck)
        assertEquals(FlashcardStudyMode.REVIEW_ALL, initial.studyMode)
        assertEquals(listOf("l2_v2", "l3_v1"), initial.queue.map { it.id })
        assertEquals(1, initial.learnedCountInLesson)
        assertEquals(2, initial.totalWordsInLesson)
        assertEquals(2, initial.starredCountInCourse)
        assertTrue(initial.isCurrentCardStarred)

        // Unstarring current card updates badge/count without interrupting the active queue.
        viewModel.toggleCurrentCardStar()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isCurrentCardStarred)
        assertEquals(1, viewModel.uiState.value.starredCountInCourse)
        assertEquals(listOf("l2_v2", "l3_v1"), viewModel.uiState.value.queue.map { it.id })

        // Replaying refreshes the queue from remaining starred words.
        viewModel.startReviewAll()
        advanceUntilIdle()
        assertEquals(listOf("l3_v1"), viewModel.uiState.value.queue.map { it.id })
        assertEquals(1, viewModel.uiState.value.totalWordsInLesson)
    }

    @Test
    fun starredDeckHandlesEmptyBookmarksCleanly() = runTest {
        val viewModel = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Starred,
            courseRepository = FakeCourseRepository(TestCourseFixtures.sampleCourse),
            ttsSpeaker = FakeTtsSpeaker(),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isStarredDeck)
        assertTrue(state.isSessionCompleted)
        assertEquals(0, state.totalWordsInLesson)
        assertEquals(0, state.starredCountInCourse)
        assertNull(state.currentCard)
    }

    @Test
    fun starredAndDueDecksIncludeWordsAcrossAllAvailableLevels() = runTest {
        val today = 20_005L
        val repository = FakeCourseRepository(
            coursesByLevelId = mapOf(
                "hsk1" to TestCourseFixtures.sampleCourse,
                "hsk2" to TestCourseFixtures.sampleHsk2Course,
            ),
            initialProgress = CourseProgress(
                starredVocabIds = setOf("l2_v1", "hsk2_l1_v1"),
                srsStates = mapOf(
                    "l2_v2" to SrsCardState("l2_v2", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_005L),
                    "hsk2_l1_v2" to SrsCardState("hsk2_l1_v2", intervalDays = 1, repetitions = 1, nextReviewEpochDay = 20_002L),
                    "hsk2_l1_v3" to SrsCardState("hsk2_l1_v3", intervalDays = 5, repetitions = 1, nextReviewEpochDay = 20_010L),
                ),
            ),
            todayEpochDayProvider = { today },
        )

        val starredVm = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Starred,
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            todayEpochDayProvider = { today },
        )
        advanceUntilIdle()
        assertEquals(listOf("l2_v1", "hsk2_l1_v1"), starredVm.uiState.value.queue.map { it.id })
        assertEquals(2, starredVm.uiState.value.starredCountInCourse)
        assertEquals(2, starredVm.uiState.value.dueCountInCourse)

        val dueVm = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Due,
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            todayEpochDayProvider = { today },
        )
        advanceUntilIdle()
        // Sorted ascending by nextReviewEpochDay across both levels; future hsk2_l1_v3 excluded.
        assertEquals(listOf("hsk2_l1_v2", "l2_v2"), dueVm.uiState.value.queue.map { it.id })
        assertEquals(2, dueVm.uiState.value.dueCountInCourse)
    }

    @Test
    fun writingPreferencesSyncAndPresentationTokenChangesOnlyOnCardTransitions() = runTest {
        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialWritingStylusOnly = false,
            initialWritingBrushMode = com.hskflashcard.data.model.WritingBrushMode.CALLIGRAPHY,
        )
        val viewModel = FlashcardViewModel(
            deckSource = FlashcardDeckSource.Lesson("lesson_2"),
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
        )
        advanceUntilIdle()

        val initialToken = viewModel.uiState.value.cardPresentationToken
        assertFalse(viewModel.uiState.value.writingStylusOnly)
        assertEquals(
            com.hskflashcard.data.model.WritingBrushMode.CALLIGRAPHY,
            viewModel.uiState.value.writingBrushMode,
        )

        // Flipping or starring keeps the inline scratchpad intact.
        viewModel.toggleFlip()
        viewModel.toggleCurrentCardStar()
        advanceUntilIdle()
        assertEquals(initialToken, viewModel.uiState.value.cardPresentationToken)

        // Advancing or replaying increments the presentation token to reset the scratchpad.
        viewModel.onRateCard(SrsRating.GOOD)
        advanceUntilIdle()
        assertEquals(initialToken + 1, viewModel.uiState.value.cardPresentationToken)

        viewModel.startReviewAll()
        advanceUntilIdle()
        assertEquals(initialToken + 2, viewModel.uiState.value.cardPresentationToken)

        viewModel.setWritingStylusOnly(true)
        viewModel.toggleWritingBrushMode()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.writingStylusOnly)
        assertTrue(repository.writingStylusOnly.first())
        assertEquals(
            com.hskflashcard.data.model.WritingBrushMode.PEN,
            viewModel.uiState.value.writingBrushMode,
        )
        assertEquals(
            com.hskflashcard.data.model.WritingBrushMode.PEN,
            repository.writingBrushMode.first(),
        )
    }
}
