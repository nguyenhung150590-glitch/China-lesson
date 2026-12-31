package com.hskflashcard.ui.settings

import com.hskflashcard.data.backup.BackupFileTooLargeException
import com.hskflashcard.data.backup.BackupManager
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.model.CourseProgress
import com.hskflashcard.data.model.SrsCardState
import com.hskflashcard.data.model.StudyStreakState
import com.hskflashcard.testutil.FakeCourseRepository
import com.hskflashcard.testutil.FakeTtsSpeaker
import com.hskflashcard.testutil.MainDispatcherRule
import com.hskflashcard.testutil.TestCourseFixtures
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun exportBackupWritesValidJsonAndHandlesIoFailure() = runTest {
        val progress = CourseProgress(
            learnedVocabIds = setOf("l2_v1"),
            starredVocabIds = setOf("l2_v2"),
            quizBestScores = mapOf("lesson_2:LISTEN_TO_VI" to 4),
            studyStreak = StudyStreakState(2, 3, 20_000L),
        )
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse, initialProgress = progress)
        val viewModel = SettingsViewModel(
            courseRepository = repository,
            ttsSpeaker = FakeTtsSpeaker(),
            todayProvider = { LocalDate.of(2026, 12, 31) },
            nowIsoProvider = { "2026-12-31T05:30:00Z" },
        )
        advanceUntilIdle()

        assertEquals("hsk_backup_2026-12-31.json", viewModel.suggestedBackupFileName())

        var writtenJson = ""
        viewModel.exportBackup { json -> writtenJson = json }
        advanceUntilIdle()

        assertTrue(writtenJson.contains("\"schemaVersion\": 1"))
        assertTrue(writtenJson.contains("\"exportedAtIso\": \"2026-12-31T05:30:00Z\""))
        assertTrue(writtenJson.contains("l2_v1"))
        assertEquals("Đã sao lưu tiến độ thành công.", viewModel.uiState.value.snackbarMessage?.text)
        assertFalse(viewModel.uiState.value.isBusy)

        viewModel.onSnackbarShown()
        assertNull(viewModel.uiState.value.snackbarMessage)

        viewModel.exportBackup { throw IOException("Disk full") }
        advanceUntilIdle()
        assertEquals("Không thể lưu tệp sao lưu. Vui lòng thử lại.", viewModel.uiState.value.snackbarMessage?.text)
        assertFalse(viewModel.uiState.value.isBusy)
    }

    @Test
    fun importBackupPreviewsValidFileAndReportsErrorsSafely() = runTest {
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse)
        val viewModel = SettingsViewModel(repository, FakeTtsSpeaker())
        advanceUntilIdle()

        val incoming = CourseProgress(learnedVocabIds = setOf("l2_v1"))
        val validJson = BackupManager.encode(incoming, "2026-12-30T10:00:00Z")

        viewModel.importBackup { validJson }
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.pendingRestorePayload)
        assertEquals(incoming, viewModel.uiState.value.pendingRestorePayload?.toCourseProgress())

        viewModel.dismissRestorePreview()
        assertNull(viewModel.uiState.value.pendingRestorePayload)

        viewModel.importBackup { "{not-json" }
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingRestorePayload)
        assertTrue(viewModel.uiState.value.snackbarMessage?.text?.isNotBlank() == true)

        viewModel.importBackup { throw BackupFileTooLargeException(BackupManager.MAX_BACKUP_FILE_BYTES) }
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.snackbarMessage?.text?.contains("5 MB") == true)

        viewModel.importBackup { throw IOException("Unreadable") }
        advanceUntilIdle()
        assertEquals("Không thể đọc tệp đã chọn. Vui lòng thử lại.", viewModel.uiState.value.snackbarMessage?.text)
    }

    @Test
    fun confirmRestoreSupportsMergeAndReplaceModes() = runTest {
        val initial = CourseProgress(
            learnedVocabIds = setOf("l2_v1"),
            quizBestScores = mapOf("k1" to 5),
        )
        val repository = FakeCourseRepository(TestCourseFixtures.sampleCourse, initialProgress = initial)
        val viewModel = SettingsViewModel(repository, FakeTtsSpeaker())
        advanceUntilIdle()

        val incoming = CourseProgress(
            learnedVocabIds = setOf("l2_v2"),
            quizBestScores = mapOf("k1" to 3, "k2" to 7),
        )
        viewModel.importBackup { BackupManager.encode(incoming, "2026-12-30T10:00:00Z") }
        advanceUntilIdle()

        viewModel.confirmRestore(BackupRestoreMode.MERGE)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.pendingRestorePayload)
        assertEquals(
            CourseProgress(
                learnedVocabIds = setOf("l2_v1", "l2_v2"),
                quizBestScores = mapOf("k1" to 5, "k2" to 7),
            ),
            repository.progress.first(),
        )
        assertEquals("Đã gộp dữ liệu sao lưu thành công.", viewModel.uiState.value.snackbarMessage?.text)

        viewModel.importBackup { BackupManager.encode(CourseProgress(learnedVocabIds = setOf("l3_v1")), "2026-12-31T00:00:00Z") }
        advanceUntilIdle()
        viewModel.confirmRestore(BackupRestoreMode.REPLACE)
        advanceUntilIdle()
        assertEquals(CourseProgress(learnedVocabIds = setOf("l3_v1")), repository.progress.first())
        assertEquals("Đã khôi phục và ghi đè toàn bộ tiến độ.", viewModel.uiState.value.snackbarMessage?.text)
    }

    @Test
    fun hasAnyProgressTracksAllSevenFieldsAndResetClearsEverything() = runTest {
        assertFalse(SettingsUiState().hasAnyProgress)
        assertTrue(SettingsUiState(progress = CourseProgress(learnedVocabIds = setOf("v1"))).hasAnyProgress)
        assertTrue(SettingsUiState(progress = CourseProgress(understoodGrammarIds = setOf("g1"))).hasAnyProgress)
        assertTrue(SettingsUiState(progress = CourseProgress(completedExerciseIds = setOf("e1"))).hasAnyProgress)
        assertTrue(SettingsUiState(progress = CourseProgress(starredVocabIds = setOf("s1"))).hasAnyProgress)
        assertTrue(SettingsUiState(progress = CourseProgress(quizBestScores = mapOf("q" to 1))).hasAnyProgress)
        assertTrue(
            SettingsUiState(
                progress = CourseProgress(
                    srsStates = mapOf("v1" to SrsCardState("v1", 1, 2.5, 1, 20_000L)),
                ),
            ).hasAnyProgress,
        )
        assertTrue(
            SettingsUiState(
                progress = CourseProgress(studyStreak = StudyStreakState(1, 1, 20_000L)),
            ).hasAnyProgress,
        )
        assertTrue(
            SettingsUiState(
                progress = CourseProgress(coloringProgress = mapOf("art_1" to setOf("r1"))),
            ).hasAnyProgress,
        )

        val repository = FakeCourseRepository(
            courseData = TestCourseFixtures.sampleCourse,
            initialProgress = CourseProgress(quizBestScores = mapOf("lesson_2:LISTEN_TO_VI" to 5)),
        )
        val viewModel = SettingsViewModel(repository, FakeTtsSpeaker())
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.hasAnyProgress)

        viewModel.resetProgress()
        advanceUntilIdle()
        assertEquals(1, repository.resetCount)
        assertFalse(viewModel.uiState.value.hasAnyProgress)
        assertEquals("Đã đặt lại toàn bộ tiến độ học tập.", viewModel.uiState.value.snackbarMessage?.text)
    }
}
