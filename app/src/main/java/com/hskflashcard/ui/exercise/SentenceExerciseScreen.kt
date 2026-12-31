package com.hskflashcard.ui.exercise

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.exercise.components.TokenChipFlow
import com.hskflashcard.ui.layout.AdaptiveContentContainer
import com.hskflashcard.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SentenceExerciseScreen(
    uiState: SentenceExerciseUiState,
    onBackClick: () -> Unit,
    onSelectToken: (TokenChip) -> Unit,
    onDeselectToken: (TokenChip) -> Unit,
    onCheckAnswer: () -> Unit,
    onRetry: () -> Unit,
    onRevealAnswer: () -> Unit,
    onNextExercise: () -> Unit,
    onRestartSession: () -> Unit,
    onSpeakCorrectSentence: () -> Unit,
    onSpeakCorrectSentenceSlow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.lessonNumber > 0) {
                            "Ghép câu · Bài ${uiState.lessonNumber}"
                        } else {
                            "Ghép câu"
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Quay lại",
                        )
                    }
                },
                actions = {
                    if (!uiState.isLoading &&
                        !uiState.isNotFound &&
                        !uiState.isSessionCompleted &&
                        uiState.totalCount > 0
                    ) {
                        Surface(
                            modifier = Modifier.padding(end = 12.dp),
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "Câu ${uiState.currentIndex + 1}/${uiState.totalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            if (!uiState.isLoading &&
                !uiState.isNotFound &&
                uiState.errorMessage == null &&
                !uiState.isSessionCompleted &&
                uiState.currentExercise != null
            ) {
                ExerciseBottomBar(
                    checkState = uiState.checkState,
                    canCheck = uiState.canCheck,
                    isLastExercise = uiState.isLastExercise,
                    onCheckAnswer = onCheckAnswer,
                    onRetry = onRetry,
                    onRevealAnswer = onRevealAnswer,
                    onNextExercise = onNextExercise,
                )
            }
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingState(modifier = Modifier.padding(innerPadding))
            }

            uiState.isNotFound -> {
                MessageState(
                    title = "Không tìm thấy bài học",
                    actionLabel = "Quay lại",
                    onAction = onBackClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.errorMessage != null -> {
                MessageState(
                    title = "Không thể tải bài tập",
                    subtitle = uiState.errorMessage,
                    actionLabel = "Quay lại",
                    onAction = onBackClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.isSessionCompleted -> {
                AdaptiveContentContainer(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    ExerciseCompletedContent(
                        completedCount = uiState.completedCountInLesson,
                        totalCount = uiState.totalCount,
                        onRestart = onRestartSession,
                        onBackClick = onBackClick,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            else -> {
                val exercise = uiState.currentExercise ?: return@Scaffold
                val progressFraction = if (uiState.totalCount == 0) {
                    0f
                } else {
                    uiState.completedCountInLesson.toFloat() / uiState.totalCount
                }
                val animatedProgress by animateFloatAsState(
                    targetValue = progressFraction.coerceIn(0f, 1f),
                    label = "exercise_progress",
                )
                val chipsEditable = uiState.checkState != ExerciseCheckState.CORRECT &&
                    uiState.checkState != ExerciseCheckState.ANSWER_REVEALED

                val answerBorderColor = when (uiState.checkState) {
                    ExerciseCheckState.CORRECT -> extendedColors.success
                    ExerciseCheckState.INCORRECT -> MaterialTheme.colorScheme.error
                    ExerciseCheckState.ANSWER_REVEALED -> MaterialTheme.colorScheme.secondary
                    ExerciseCheckState.IDLE -> MaterialTheme.colorScheme.outlineVariant
                }

                AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(innerPadding)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                    TtsStatusBanner(ttsStatus = uiState.ttsStatus)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Sắp xếp từ thành câu đúng",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Đã đúng ${uiState.completedCountInLesson}/${uiState.totalCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = extendedColors.success,
                            strokeCap = StrokeCap.Round,
                        )
                    }

                    // Vietnamese prompt card
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Nghĩa tiếng Việt",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = exercise.meaningVi,
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    }

                    // Answer area
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Câu trả lời của bạn (chạm từ để gỡ xuống)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 104.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.5.dp, answerBorderColor),
                        ) {
                            Box(
                                modifier = Modifier.padding(14.dp),
                                contentAlignment = if (uiState.selectedTokens.isEmpty()) {
                                    Alignment.Center
                                } else {
                                    Alignment.TopStart
                                },
                            ) {
                                if (uiState.selectedTokens.isEmpty()) {
                                    Text(
                                        text = "Chạm các mảnh từ bên dưới để ghép câu…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    TokenChipFlow(
                                        tokens = uiState.selectedTokens,
                                        onTokenClick = onDeselectToken,
                                        isSelectedArea = true,
                                        enabled = chipsEditable,
                                    )
                                }
                            }
                        }
                    }

                    // Feedback banner
                    when (uiState.checkState) {
                        ExerciseCheckState.CORRECT -> {
                            FeedbackResultCard(
                                isCorrect = true,
                                title = "Chính xác! Làm tốt lắm!",
                                correctSentence = exercise.correctSentence,
                                pinyin = exercise.pinyin,
                                onSpeakNormal = onSpeakCorrectSentence,
                                onSpeakSlow = onSpeakCorrectSentenceSlow,
                            )
                        }

                        ExerciseCheckState.INCORRECT -> {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Text(
                                        text = "Chưa đúng trật tự rồi. Bạn có thể chạm từ để sửa, bấm Thử lại hoặc Xem đáp án.",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }

                        ExerciseCheckState.ANSWER_REVEALED -> {
                            FeedbackResultCard(
                                isCorrect = false,
                                title = "Đáp án đúng",
                                correctSentence = exercise.correctSentence,
                                pinyin = exercise.pinyin,
                                onSpeakNormal = onSpeakCorrectSentence,
                                onSpeakSlow = onSpeakCorrectSentenceSlow,
                            )
                        }

                        ExerciseCheckState.IDLE -> Unit
                    }

                    // Word bank area
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Ngân hàng từ (chạm để chọn)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TokenChipFlow(
                            tokens = uiState.bankTokens,
                            onTokenClick = onSelectToken,
                            isSelectedArea = false,
                            enabled = chipsEditable,
                        )
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackResultCard(
    isCorrect: Boolean,
    title: String,
    correctSentence: String,
    pinyin: String,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
) {
    val extendedColors = MaterialTheme.extendedColors
    val containerColor = if (isCorrect) {
        extendedColors.successContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isCorrect) {
        extendedColors.onSuccessContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = correctSentence,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = pinyin,
                style = MaterialTheme.typography.bodyMedium,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onSpeakNormal) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = "  Đọc chuẩn 1.0x")
                }

                TextButton(onClick = onSpeakSlow) {
                    Icon(
                        imageVector = Icons.Rounded.SlowMotionVideo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = "  Chậm 0.65x")
                }
            }
        }
    }
}

@Composable
private fun ExerciseBottomBar(
    checkState: ExerciseCheckState,
    canCheck: Boolean,
    isLastExercise: Boolean,
    onCheckAnswer: () -> Unit,
    onRetry: () -> Unit,
    onRevealAnswer: () -> Unit,
    onNextExercise: () -> Unit,
) {
    val nextLabel = if (isLastExercise) "Hoàn thành" else "Câu tiếp theo"

    Surface(
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        AdaptiveContentContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            when (checkState) {
                ExerciseCheckState.IDLE -> {
                    Button(
                        onClick = onCheckAnswer,
                        enabled = canCheck,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = "Kiểm tra")
                    }
                }

                ExerciseCheckState.INCORRECT -> {
                    OutlinedButton(
                        onClick = onRevealAnswer,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = "Xem đáp án")
                    }
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = "Thử lại")
                    }
                }

                ExerciseCheckState.CORRECT -> {
                    Button(
                        onClick = onNextExercise,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = nextLabel)
                    }
                }

                ExerciseCheckState.ANSWER_REVEALED -> {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = "Thử lại")
                    }
                    Button(
                        onClick = onNextExercise,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(text = nextLabel)
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ExerciseCompletedContent(
    completedCount: Int,
    totalCount: Int,
    onRestart: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.extendedColors.successContainer,
            contentColor = MaterialTheme.extendedColors.onSuccessContainer,
            modifier = Modifier.size(88.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                modifier = Modifier.padding(20.dp),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Hoàn thành bài tập ghép câu!",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Bạn đã hoàn thành chính xác $completedCount/$totalCount câu trong bài học này.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(28.dp))

        if (totalCount > 0) {
            Button(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(text = "  Làm lại bài tập")
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        OutlinedButton(
            onClick = onBackClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(text = "Quay lại bài học")
        }
    }
}
