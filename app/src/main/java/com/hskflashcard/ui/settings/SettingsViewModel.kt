package com.hskflashcard.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hskflashcard.audio.TtsSpeaker
import com.hskflashcard.data.backup.BackupFileTooLargeException
import com.hskflashcard.data.backup.BackupManager
import com.hskflashcard.data.backup.BackupParseResult
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.data.repository.CourseRepository
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val courseRepository: CourseRepository,
    private val ttsSpeaker: TtsSpeaker,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val nowIsoProvider: () -> String = { Instant.now().truncatedTo(ChronoUnit.SECONDS).toString() },
) : ViewModel() {

    private var nextSnackbarId = 1L

    private val _uiState = MutableStateFlow(
        SettingsUiState(ttsStatus = ttsSpeaker.status.value),
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        observeTtsStatus()
        observeProgress()
    }

    private fun observeTtsStatus() {
        viewModelScope.launch {
            ttsSpeaker.status.collect { status ->
                _uiState.update { it.copy(ttsStatus = status) }
            }
        }
    }

    private fun observeProgress() {
        viewModelScope.launch {
            courseRepository.progress.collect { progress ->
                _uiState.update { it.copy(progress = progress) }
            }
        }
    }

    fun suggestedBackupFileName(): String = BackupManager.defaultBackupFileName(todayProvider())

    fun exportBackup(writeContent: suspend (String) -> Unit) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val progress = courseRepository.progress.first()
                val json = BackupManager.encode(
                    progress = progress,
                    exportedAtIso = nowIsoProvider(),
                )
                writeContent(json)
                showSnackbar("Đã sao lưu tiến độ thành công.")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showSnackbar("Không thể lưu tệp sao lưu. Vui lòng thử lại.")
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun importBackup(readContent: suspend () -> String) {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                val raw = readContent()
                when (val result = BackupManager.decode(raw)) {
                    is BackupParseResult.Success -> {
                        _uiState.update { it.copy(pendingRestorePayload = result.payload) }
                    }

                    is BackupParseResult.Error -> {
                        showSnackbar(result.message)
                    }
                }
            } catch (_: BackupFileTooLargeException) {
                showSnackbar("Tệp quá lớn (vượt giới hạn 5 MB). Vui lòng chọn đúng tệp sao lưu JSON.")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showSnackbar("Không thể đọc tệp đã chọn. Vui lòng thử lại.")
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun confirmRestore(mode: BackupRestoreMode) {
        val state = _uiState.value
        val payload = state.pendingRestorePayload ?: return
        if (state.isBusy) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    pendingRestorePayload = null,
                    isBusy = true,
                )
            }
            try {
                courseRepository.restoreProgress(payload.toCourseProgress(), mode)
                val message = when (mode) {
                    BackupRestoreMode.MERGE -> "Đã gộp dữ liệu sao lưu thành công."
                    BackupRestoreMode.REPLACE -> "Đã khôi phục và ghi đè toàn bộ tiến độ."
                }
                showSnackbar(message)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showSnackbar("Không thể khôi phục tiến độ. Vui lòng thử lại.")
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun dismissRestorePreview() {
        _uiState.update { it.copy(pendingRestorePayload = null) }
    }

    fun resetProgress() {
        if (_uiState.value.isBusy) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            try {
                courseRepository.resetProgress()
                showSnackbar("Đã đặt lại toàn bộ tiến độ học tập.")
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                showSnackbar("Không thể đặt lại tiến độ. Vui lòng thử lại.")
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }

    fun onSnackbarShown() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(text: String) {
        val id = nextSnackbarId++
        _uiState.update {
            it.copy(snackbarMessage = SettingsSnackbarMessage(id = id, text = text))
        }
    }
}
