package com.hskflashcard.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hskflashcard.audio.TtsStatus
import com.hskflashcard.data.backup.BackupFileIo
import com.hskflashcard.data.backup.BackupManager
import com.hskflashcard.data.backup.BackupPayload
import com.hskflashcard.data.backup.BackupRestoreMode
import com.hskflashcard.ui.components.openTtsSettingsSafely
import com.hskflashcard.ui.layout.AdaptiveContentContainer
import com.hskflashcard.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onBackClick: () -> Unit,
    onSuggestedBackupFileName: () -> String,
    onExportBackup: (suspend (String) -> Unit) -> Unit,
    onImportBackup: (suspend () -> String) -> Unit,
    onConfirmRestore: (BackupRestoreMode) -> Unit,
    onDismissRestorePreview: () -> Unit,
    onResetProgress: () -> Unit,
    onSnackbarShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val snackbarHostState = remember { SnackbarHostState() }
    var showResetDialog by remember { mutableStateOf(false) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            onExportBackup { json ->
                BackupFileIo.writeText(appContext, uri, json)
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportBackup {
                BackupFileIo.readTextWithLimit(appContext, uri)
            }
        }
    }

    LaunchedEffect(uiState.snackbarMessage?.id) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message.text)
        onSnackbarShown()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = "Cài đặt") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "tts_settings") {
                    TtsSettingsCard(
                        ttsStatus = uiState.ttsStatus,
                        onOpenTtsSettings = { openTtsSettingsSafely(context) },
                    )
                }

                item(key = "backup_restore") {
                    BackupRestoreCard(
                        isBusy = uiState.isBusy,
                        onExportClick = {
                            createBackupLauncher.launch(onSuggestedBackupFileName())
                        },
                        onImportClick = {
                            // Broad MIME list prevents OEM file pickers from graying out .json files.
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                    )
                }

                item(key = "reset_progress") {
                    ResetProgressCard(
                        hasAnyProgress = uiState.hasAnyProgress,
                        isBusy = uiState.isBusy,
                        onResetClick = { showResetDialog = true },
                    )
                }
            }
        }
    }

    uiState.pendingRestorePayload?.let { payload ->
        RestorePreviewDialog(
            payload = payload,
            onMerge = { onConfirmRestore(BackupRestoreMode.MERGE) },
            onReplace = { onConfirmRestore(BackupRestoreMode.REPLACE) },
            onDismiss = onDismissRestorePreview,
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(text = "Đặt lại toàn bộ tiến độ?") },
            text = {
                Text(
                    text = "Toàn bộ từ vựng đã thuộc, từ khó đã gắn sao, điểm ngữ pháp đã hiểu, bài tập ghép câu đã hoàn thành, kỷ lục Quiz, lịch ôn SRS, chuỗi ngày học và tiến độ tranh tô màu sẽ bị xóa để bạn học lại từ đầu.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onResetProgress()
                    },
                ) {
                    Text(
                        text = "Đặt lại",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(text = "Hủy")
                }
            },
        )
    }
}

@Composable
private fun TtsSettingsCard(
    ttsStatus: TtsStatus,
    onOpenTtsSettings: () -> Unit,
) {
    val extendedColors = MaterialTheme.extendedColors
    val (statusLabel, containerColor, contentColor, icon) = when (ttsStatus) {
        TtsStatus.READY -> Quadruple(
            "Sẵn sàng phát âm Tiếng Trung (zh-CN)",
            extendedColors.successContainer,
            extendedColors.onSuccessContainer,
            Icons.AutoMirrored.Rounded.VolumeUp,
        )

        TtsStatus.INITIALIZING -> Quadruple(
            "Đang khởi tạo bộ đọc tiếng Trung...",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.AutoMirrored.Rounded.VolumeUp,
        )

        TtsStatus.MISSING_DATA -> Quadruple(
            "Thiếu gói giọng đọc Tiếng Trung (zh-CN)",
            extendedColors.warningContainer,
            extendedColors.onWarningContainer,
            Icons.AutoMirrored.Rounded.VolumeOff,
        )

        TtsStatus.NOT_SUPPORTED -> Quadruple(
            "Bộ đọc hiện tại chưa hỗ trợ zh-CN",
            extendedColors.warningContainer,
            extendedColors.onWarningContainer,
            Icons.AutoMirrored.Rounded.VolumeOff,
        )

        TtsStatus.ERROR -> Quadruple(
            "Không thể khởi tạo TTS",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.AutoMirrored.Rounded.VolumeOff,
        )
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Giọng đọc tiếng Trung (TTS)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = containerColor,
                contentColor = contentColor,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenTtsSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(text = "  Mở Cài đặt TTS của máy")
            }
        }
    }
}

@Composable
private fun BackupRestoreCard(
    isBusy: Boolean,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Sao lưu & Khôi phục tiến độ (JSON)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Lưu toàn bộ từ đã thuộc, ngữ pháp, bài tập ghép câu, từ gắn sao, kỷ lục Quiz, lịch ôn SRS, chuỗi ngày học và tranh tô màu ra tệp JSON offline trên máy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Button(
                onClick = onExportClick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Backup,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(text = "  Sao lưu tiến độ")
            }

            OutlinedButton(
                onClick = onImportClick,
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(text = "  Khôi phục từ tệp JSON")
            }
        }
    }
}

@Composable
private fun ResetProgressCard(
    hasAnyProgress: Boolean,
    isBusy: Boolean,
    onResetClick: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Đặt lại toàn bộ tiến độ",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error,
            )
            Text(
                text = if (hasAnyProgress) {
                    "Xóa toàn bộ dữ liệu học tập offline trên thiết bị này để bắt đầu lại từ đầu. Khuyên bạn nên sao lưu trước khi thực hiện."
                } else {
                    "Hiện chưa có dữ liệu tiến độ nào để đặt lại."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                onClick = onResetClick,
                enabled = hasAnyProgress && !isBusy,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(text = "  Đặt lại toàn bộ tiến độ")
            }
        }
    }
}

@Composable
private fun RestorePreviewDialog(
    payload: BackupPayload,
    onMerge: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit,
) {
    val exportedText = remember(payload.exportedAtIso) {
        BackupManager.formatExportedAt(payload.exportedAtIso)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Xem trước bản sao lưu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Thời điểm sao lưu: $exportedText",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                PreviewStatRow("Từ vựng đã thuộc", "${payload.learnedVocabIds.size}")
                PreviewStatRow("Ngữ pháp đã hiểu", "${payload.understoodGrammarIds.size}")
                PreviewStatRow("Câu ghép hoàn thành", "${payload.completedExerciseIds.size}")
                PreviewStatRow("Từ khó gắn sao", "${payload.starredVocabIds.size}")
                PreviewStatRow("Thẻ SRS đang theo dõi", "${payload.srsStates.size}")
                PreviewStatRow("Kỷ lục Quiz", "${payload.quizBestScores.size}")
                PreviewStatRow(
                    "Chuỗi ngày học",
                    "${payload.studyStreak.currentStreak} ngày (kỷ lục ${payload.studyStreak.longestStreak})",
                )
                val artCount = payload.coloringProgress.count { it.value.isNotEmpty() }
                val regionCount = payload.coloringProgress.values.sumOf { it.size }
                PreviewStatRow("Tranh tô màu", "$artCount tranh ($regionCount mảng)")

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onMerge,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(text = "Gộp dữ liệu")
                }

                OutlinedButton(
                    onClick = onReplace,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(text = "Ghi đè toàn bộ")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Hủy")
            }
        },
    )
}

@Composable
private fun PreviewStatRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
