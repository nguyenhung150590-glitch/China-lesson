package com.hskflashcard.ui.quiz

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.layout.AdaptiveContentContainer
import com.hskflashcard.ui.layout.AppWindowLayout
import com.hskflashcard.ui.layout.resolveWindowLayout
import com.hskflashcard.ui.layout.shouldUseQuizTwoByTwoGrid
import com.hskflashcard.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScreen(
    uiState: QuizUiState,
    onBackClick: () -> Unit,
    onSelectMode: (QuizMode) -> Unit,
    onSelectOption: (String) -> Unit,
    onNextQuestion: () -> Unit,
    onRestartQuiz: () -> Unit,
    onSpeakCurrentNormal: () -> Unit,
    onSpeakCurrentSlow: () -> Unit,
    onSpeakWordNormal: (String) -> Unit,
    onSpeakWordSlow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layout = resolveWindowLayout(maxWidth = maxWidth, maxHeight = maxHeight)
        val isCover = layout == AppWindowLayout.COVER
        val useTwoByTwoGrid = shouldUseQuizTwoByTwoGrid(layout)

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .imePadding(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = when {
                                isCover -> "Quiz"
                                uiState.scope is QuizScope.Starred -> "Quiz từ khó"
                                uiState.lessonNumber > 0 -> "Trắc nghiệm · Bài ${uiState.lessonNumber}"
                                else -> "Trắc nghiệm"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                            !uiState.isInsufficientWords &&
                            !uiState.isCompleted &&
                            uiState.totalQuestions > 0
                        ) {
                            Surface(
                                modifier = Modifier.padding(end = if (isCover) 8.dp else 12.dp),
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(
                                    text = if (isCover) {
                                        "${uiState.currentIndex + 1}/${uiState.totalQuestions}"
                                    } else {
                                        "Câu ${uiState.currentIndex + 1}/${uiState.totalQuestions}"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(
                                        horizontal = if (isCover) 8.dp else 10.dp,
                                        vertical = if (isCover) 4.dp else 5.dp,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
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
                    !uiState.isInsufficientWords &&
                    !uiState.isCompleted &&
                    uiState.hasAnsweredCurrent
                ) {
                    Surface(
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AdaptiveContentContainer {
                            Button(
                                onClick = onNextQuestion,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(
                                        horizontal = if (isCover) 10.dp else 16.dp,
                                        vertical = if (isCover) 6.dp else 12.dp,
                                    )
                                    .height(if (isCover) 44.dp else 52.dp),
                                shape = RoundedCornerShape(if (isCover) 12.dp else 16.dp),
                            ) {
                                Text(
                                    text = if (uiState.isLastQuestion) "Xem kết quả" else "Câu tiếp theo",
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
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
                        title = "Không thể tải bài trắc nghiệm",
                        subtitle = uiState.errorMessage,
                        actionLabel = "Quay lại",
                        onAction = onBackClick,
                        modifier = Modifier.padding(innerPadding),
                    )
                }

                uiState.isInsufficientWords -> {
                    AdaptiveContentContainer(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        InsufficientWordsState(
                            isStarred = uiState.scope is QuizScope.Starred,
                            currentCount = uiState.insufficientWordsCount ?: 0,
                            onBackClick = onBackClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                uiState.isCompleted -> {
                    AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
                        QuizSummaryContent(
                            uiState = uiState,
                            onRestart = onRestartQuiz,
                            onBackClick = onBackClick,
                            onSpeakWordNormal = onSpeakWordNormal,
                            onSpeakWordSlow = onSpeakWordSlow,
                            contentPadding = PaddingValues(
                                start = if (isCover) 10.dp else 16.dp,
                                end = if (isCover) 10.dp else 16.dp,
                                top = innerPadding.calculateTopPadding() + if (isCover) 6.dp else 12.dp,
                                bottom = innerPadding.calculateBottomPadding() + if (isCover) 12.dp else 24.dp,
                            ),
                        )
                    }
                }

                else -> {
                    val question = uiState.currentQuestion ?: return@Scaffold
                    val progressFraction = if (uiState.totalQuestions == 0) {
                        0f
                    } else {
                        val answeredOffset = if (uiState.hasAnsweredCurrent) 1 else 0
                        (uiState.currentIndex + answeredOffset).toFloat() / uiState.totalQuestions
                    }
                    val animatedProgress by animateFloatAsState(
                        targetValue = progressFraction.coerceIn(0f, 1f),
                        label = "quiz_progress",
                    )

                    AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(innerPadding)
                                .padding(
                                    horizontal = if (isCover) 10.dp else 16.dp,
                                    vertical = if (isCover) 6.dp else 12.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(if (isCover) 8.dp else 14.dp),
                        ) {
                            TtsStatusBanner(ttsStatus = uiState.ttsStatus)

                            ModeSelectorRow(
                                selectedMode = uiState.mode,
                                onSelectMode = onSelectMode,
                                compact = isCover,
                            )

                            if (!isCover) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Điểm hiện tại: ${uiState.score}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        uiState.currentBestScore?.let { best ->
                                            Text(
                                                text = "Kỷ lục: $best/${uiState.totalQuestions}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { animatedProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(50)),
                                        strokeCap = StrokeCap.Round,
                                    )
                                }
                            } else {
                                LinearProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50)),
                                    strokeCap = StrokeCap.Round,
                                )
                            }

                            QuestionPromptCard(
                                question = question,
                                onSpeakNormal = onSpeakCurrentNormal,
                                onSpeakSlow = onSpeakCurrentSlow,
                                isCover = isCover,
                            )

                            val labels = listOf("A", "B", "C", "D")
                            if (useTwoByTwoGrid) {
                                Column(verticalArrangement = Arrangement.spacedBy(if (isCover) 8.dp else 10.dp)) {
                                    question.options.chunked(2).forEachIndexed { rowIndex, pair ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Max),
                                            horizontalArrangement = Arrangement.spacedBy(if (isCover) 8.dp else 10.dp),
                                        ) {
                                            pair.forEachIndexed { colIndex, option ->
                                                val optionIndex = rowIndex * 2 + colIndex
                                                QuizOptionCard(
                                                    label = labels.getOrElse(optionIndex) { "${optionIndex + 1}" },
                                                    option = option,
                                                    mode = question.mode,
                                                    selectedWordId = uiState.selectedOptionWordId,
                                                    hasAnswered = uiState.hasAnsweredCurrent,
                                                    onClick = { onSelectOption(option.word.id) },
                                                    compact = isCover,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight(),
                                                )
                                            }
                                            if (pair.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    question.options.forEachIndexed { index, option ->
                                        QuizOptionCard(
                                            label = labels.getOrElse(index) { "${index + 1}" },
                                            option = option,
                                            mode = question.mode,
                                            selectedWordId = uiState.selectedOptionWordId,
                                            hasAnswered = uiState.hasAnsweredCurrent,
                                            onClick = { onSelectOption(option.word.id) },
                                            compact = false,
                                        )
                                    }
                                }
                            }

                            if (uiState.hasAnsweredCurrent) {
                                AnswerRevealCard(
                                    question = question,
                                    isCorrect = uiState.isCurrentAnswerCorrect,
                                    onSpeakNormal = onSpeakCurrentNormal,
                                    onSpeakSlow = onSpeakCurrentSlow,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorRow(
    selectedMode: QuizMode,
    onSelectMode: (QuizMode) -> Unit,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
        QuizMode.entries.forEach { mode ->
            FilterChip(
                selected = selectedMode == mode,
                onClick = { onSelectMode(mode) },
                label = {
                    Text(
                        text = mode.chipLabel,
                        style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

@Composable
private fun QuestionPromptCard(
    question: QuizQuestion,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    isCover: Boolean = false,
) {
    val word = question.targetWord

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (isCover) 16.dp else 22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (isCover) 10.dp else 20.dp,
                    vertical = if (isCover) 10.dp else 22.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCover) 6.dp else 12.dp),
        ) {
            when (question.mode) {
                QuizMode.LISTEN_TO_VI -> {
                    Surface(
                        shape = RoundedCornerShape(if (isCover) 14.dp else 20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(if (isCover) 40.dp else 64.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Headphones,
                            contentDescription = null,
                            modifier = Modifier.padding(if (isCover) 10.dp else 16.dp),
                        )
                    }
                    if (!isCover) {
                        Text(
                            text = "Nghe và chọn nghĩa tiếng Việt đúng",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                    AudioControlRow(
                        normalLabel = if (isCover) "1.0x" else "Nghe lại 1.0x",
                        slowLabel = if (isCover) "0.65x" else "Nghe chậm 0.65x",
                        onSpeakNormal = onSpeakNormal,
                        onSpeakSlow = onSpeakSlow,
                        compact = isCover,
                    )
                }

                QuizMode.HANZI_TO_VI -> {
                    if (!isCover) {
                        Text(
                            text = "Chọn nghĩa tiếng Việt đúng",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = word.hanzi,
                        fontSize = if (isCover) 32.sp else 52.sp,
                        lineHeight = if (isCover) 38.sp else 62.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    AudioControlRow(
                        normalLabel = if (isCover) "1.0x" else "Đọc 1.0x",
                        slowLabel = if (isCover) "0.65x" else "Chậm 0.65x",
                        onSpeakNormal = onSpeakNormal,
                        onSpeakSlow = onSpeakSlow,
                        compact = isCover,
                    )
                }

                QuizMode.VI_TO_HANZI -> {
                    if (!isCover) {
                        Text(
                            text = "Chọn chữ Hán & Pinyin tương ứng",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = word.meaningVi,
                        style = if (isCover) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioControlRow(
    normalLabel: String,
    slowLabel: String,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    compact: Boolean = false,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalButton(
            onClick = onSpeakNormal,
            shape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
            contentPadding = if (compact) {
                PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            } else {
                PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            },
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 16.dp else 18.dp),
            )
            Text(text = "  $normalLabel", maxLines = 1, softWrap = false)
        }

        OutlinedButton(
            onClick = onSpeakSlow,
            shape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
            contentPadding = if (compact) {
                PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            } else {
                PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            },
        ) {
            Icon(
                imageVector = Icons.Rounded.SlowMotionVideo,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 16.dp else 18.dp),
            )
            Text(text = "  $slowLabel", maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun QuizOptionCard(
    label: String,
    option: QuizOption,
    mode: QuizMode,
    selectedWordId: String?,
    hasAnswered: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors
    val isSelected = selectedWordId == option.word.id

    val containerColor = when {
        !hasAnswered -> MaterialTheme.colorScheme.surfaceContainerLowest
        option.isCorrect -> extendedColors.successContainer
        isSelected -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        !hasAnswered -> MaterialTheme.colorScheme.onSurface
        option.isCorrect -> extendedColors.onSuccessContainer
        isSelected -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = when {
        !hasAnswered -> MaterialTheme.colorScheme.outlineVariant
        option.isCorrect -> extendedColors.success
        isSelected -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    }

    Surface(
        onClick = onClick,
        enabled = !hasAnswered,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 12.dp else 16.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(if (hasAnswered && (option.isCorrect || isSelected)) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 8.dp else 14.dp,
                    vertical = if (compact) 8.dp else 14.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(if (compact) 8.dp else 10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(if (compact) 26.dp else 32.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (mode == QuizMode.VI_TO_HANZI) {
                    Text(
                        text = option.word.hanzi,
                        style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = option.word.pinyin,
                        style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = option.word.meaningVi,
                        style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (hasAnswered && option.isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = if (compact) 2 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (hasAnswered) {
                when {
                    option.isCorrect -> Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Đáp án đúng",
                        tint = extendedColors.success,
                        modifier = if (compact) Modifier.size(18.dp) else Modifier,
                    )

                    isSelected -> Icon(
                        imageVector = Icons.Rounded.Cancel,
                        contentDescription = "Đáp án sai",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = if (compact) Modifier.size(18.dp) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun AnswerRevealCard(
    question: QuizQuestion,
    isCorrect: Boolean,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
) {
    val word = question.targetWord
    val extendedColors = MaterialTheme.extendedColors
    val containerColor = if (isCorrect) {
        extendedColors.successContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (isCorrect) {
        extendedColors.onSuccessContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (isCorrect) "Chính xác!" else "Chưa đúng — đáp án là:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = word.hanzi,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = word.pinyin,
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (!word.hanViet.isNullOrBlank()) {
                Text(
                    text = "Hán Việt: ${word.hanViet}",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Text(
                text = word.meaningVi,
                style = MaterialTheme.typography.bodyLarge,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onSpeakNormal) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = "  Đọc 1.0x")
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
private fun QuizSummaryContent(
    uiState: QuizUiState,
    onRestart: () -> Unit,
    onBackClick: () -> Unit,
    onSpeakWordNormal: (String) -> Unit,
    onSpeakWordSlow: (String) -> Unit,
    contentPadding: PaddingValues,
) {
    val extendedColors = MaterialTheme.extendedColors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "summary_header") {
            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = extendedColors.successContainer,
                        contentColor = extendedColors.onSuccessContainer,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            modifier = Modifier.padding(16.dp),
                        )
                    }

                    Text(
                        text = "Kết quả: ${uiState.score}/${uiState.totalQuestions}",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    Text(
                        text = uiState.mode.chipLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (uiState.isNewBestScore) {
                            extendedColors.warningContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (uiState.isNewBestScore) {
                            extendedColors.onWarningContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        val bestText = if (uiState.isNewBestScore) {
                            if (uiState.previousBestScore != null) {
                                "Kỷ lục mới! ${uiState.currentBestScore}/${uiState.totalQuestions} (cũ: ${uiState.previousBestScore})"
                            } else {
                                "Kỷ lục mới! ${uiState.currentBestScore}/${uiState.totalQuestions}"
                            }
                        } else {
                            "Kỷ lục cao nhất: ${uiState.currentBestScore ?: uiState.score}/${uiState.totalQuestions}"
                        }
                        Text(
                            text = bestText,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onBackClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text(text = "Quay về")
                        }
                        Button(
                            onClick = onRestart,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(text = "  Làm lại")
                        }
                    }
                }
            }
        }

        if (uiState.wrongAnswers.isNotEmpty()) {
            item(key = "wrong_header") {
                Text(
                    text = "Các từ trả lời sai (${uiState.wrongAnswers.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                )
            }

            items(
                items = uiState.wrongAnswers,
                key = { it.question.targetWord.id },
            ) { wrong ->
                val word = wrong.question.targetWord
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = word.hanzi,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = word.pinyin,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!word.hanViet.isNullOrBlank()) {
                            Text(
                                text = "Hán Việt: ${word.hanViet}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = word.meaningVi,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onSpeakWordNormal(word.hanzi) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Đọc chuẩn ${word.hanzi}",
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(text = "  1.0x")
                            }
                            TextButton(onClick = { onSpeakWordSlow(word.hanzi) }) {
                                Icon(
                                    imageVector = Icons.Rounded.SlowMotionVideo,
                                    contentDescription = "Đọc chậm ${word.hanzi}",
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(text = "  0.65x")
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "perfect_score") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = extendedColors.successContainer,
                    contentColor = extendedColors.onSuccessContainer,
                ) {
                    Text(
                        text = "Xuất sắc! Bạn đã trả lời đúng toàn bộ câu hỏi.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InsufficientWordsState(
    isStarred: Boolean,
    currentCount: Int,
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
            color = MaterialTheme.extendedColors.warningContainer,
            contentColor = MaterialTheme.extendedColors.onWarningContainer,
            modifier = Modifier.size(84.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.StarOutline,
                contentDescription = null,
                modifier = Modifier.padding(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (isStarred) {
                "Cần gắn sao ít nhất 4 từ"
            } else {
                "Bài học chưa đủ từ để tạo Quiz"
            },
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isStarred) {
                "Hiện có $currentCount/4 từ đã gắn sao. Hãy quay lại Từ điển hoặc Flashcard và gắn sao thêm từ khó để bắt đầu Quiz."
            } else {
                "Hiện bài học có $currentCount/4 từ tối thiểu để sinh câu trắc nghiệm 4 lựa chọn."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onBackClick,
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(text = if (isStarred) "Quay lại từ điển" else "Quay lại bài học")
        }
    }
}
