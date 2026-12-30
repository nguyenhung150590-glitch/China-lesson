package com.hskflashcard.ui.flashcard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.flashcard.components.FlipFlashcard
import com.hskflashcard.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardScreen(
    uiState: FlashcardUiState,
    onBackClick: () -> Unit,
    onToggleFlip: () -> Unit,
    onNotRemembered: () -> Unit,
    onLearned: () -> Unit,
    onStartReviewAll: () -> Unit,
    onSpeakWordNormal: () -> Unit,
    onSpeakWordSlow: () -> Unit,
    onSpeakExample: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.lessonNumber > 0) {
                            "Từ vựng · Bài ${uiState.lessonNumber}"
                        } else {
                            "Từ vựng"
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
                        uiState.studyMode == FlashcardStudyMode.UNLEARNED_ONLY &&
                        uiState.learnedCountInLesson > 0
                    ) {
                        TextButton(onClick = onStartReviewAll) {
                            Text(text = "Ôn tất cả")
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
                uiState.currentCard != null
            ) {
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onNotRemembered,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(text = "  Chưa nhớ")
                        }

                        Button(
                            onClick = onLearned,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = extendedColors.success,
                                contentColor = extendedColors.onSuccess,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(text = "  Đã thuộc")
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
                    title = "Không thể tải từ vựng",
                    subtitle = uiState.errorMessage,
                    actionLabel = "Quay lại",
                    onAction = onBackClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.isSessionCompleted -> {
                FlashcardCompletedContent(
                    learnedCount = uiState.learnedCountInLesson,
                    totalCount = uiState.totalWordsInLesson,
                    onReviewAll = onStartReviewAll,
                    onBackClick = onBackClick,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }

            else -> {
                val sessionFraction = if (uiState.sessionTotalCount == 0) {
                    0f
                } else {
                    uiState.sessionCompletedCount.toFloat() / uiState.sessionTotalCount
                }
                val animatedProgress by animateFloatAsState(
                    targetValue = sessionFraction.coerceIn(0f, 1f),
                    label = "flashcard_session_progress",
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TtsStatusBanner(ttsStatus = uiState.ttsStatus)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (uiState.studyMode == FlashcardStudyMode.UNLEARNED_ONLY) {
                                    "Đang học từ chưa thuộc"
                                } else {
                                    "Chế độ ôn tập tất cả"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Đã thuộc ${uiState.learnedCountInLesson}/${uiState.totalWordsInLesson} · Còn ${uiState.remainingCount}",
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
                            strokeCap = StrokeCap.Round,
                        )
                    }

                    uiState.currentCard?.let { currentCard ->
                        key(currentCard.id) {
                            FlipFlashcard(
                                word = currentCard,
                                isFlipped = uiState.isFlipped,
                                onFlip = onToggleFlip,
                                onSpeakNormal = onSpeakWordNormal,
                                onSpeakSlow = onSpeakWordSlow,
                                onSpeakExample = onSpeakExample,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardCompletedContent(
    learnedCount: Int,
    totalCount: Int,
    onReviewAll: () -> Unit,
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
            text = "Hoàn thành phiên học từ vựng!",
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Bạn đã thuộc $learnedCount/$totalCount từ trong bài này. Có thể ôn lại toàn bộ để ghi nhớ sâu hơn.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(28.dp))

        if (totalCount > 0) {
            Button(
                onClick = onReviewAll,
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
                Text(text = "  Ôn tập tất cả")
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
