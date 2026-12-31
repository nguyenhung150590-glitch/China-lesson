package com.hskflashcard.ui.flashcard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.VocabWord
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
    onToggleStar: () -> Unit,
    onRateCard: (SrsRating) -> Unit,
    onStartReviewAll: () -> Unit,
    onSpeakWordNormal: () -> Unit,
    onSpeakWordSlow: () -> Unit,
    onSpeakExample: () -> Unit,
    onOpenWriting: (VocabWord) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            uiState.isDueDeck -> "Ôn tập SRS hôm nay"
                            uiState.isStarredDeck -> "Ôn tập từ khó"
                            uiState.lessonNumber > 0 -> "Từ vựng · Bài ${uiState.lessonNumber}"
                            else -> "Từ vựng"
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
                    val currentCard = uiState.currentCard
                    if (!uiState.isLoading &&
                        !uiState.isNotFound &&
                        !uiState.isSessionCompleted &&
                        currentCard != null
                    ) {
                        // Placed in TopAppBar so writing/bookmark taps never trigger the 3D card flip.
                        IconButton(onClick = { onOpenWriting(currentCard) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Tập viết chữ Hán",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        IconButton(onClick = onToggleStar) {
                            Icon(
                                imageVector = if (uiState.isCurrentCardStarred) {
                                    Icons.Rounded.Star
                                } else {
                                    Icons.Rounded.StarOutline
                                },
                                contentDescription = if (uiState.isCurrentCardStarred) {
                                    "Bỏ gắn sao"
                                } else {
                                    "Gắn sao từ khó"
                                },
                                tint = if (uiState.isCurrentCardStarred) {
                                    extendedColors.warning
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }

                        if (!uiState.isStarredDeck &&
                            !uiState.isDueDeck &&
                            uiState.studyMode == FlashcardStudyMode.UNLEARNED_ONLY &&
                            uiState.learnedCountInLesson > 0
                        ) {
                            TextButton(onClick = onStartReviewAll) {
                                Text(text = "Ôn tất cả")
                            }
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
                    if (!uiState.isFlipped) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Button(
                                onClick = onToggleFlip,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(text = "Lật thẻ xem đáp án")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SrsRatingButton(
                                title = "Quên",
                                subtitle = uiState.previewLabelFor(SrsRating.AGAIN),
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = { onRateCard(SrsRating.AGAIN) },
                                modifier = Modifier.weight(1f),
                            )
                            SrsRatingButton(
                                title = "Khó",
                                subtitle = uiState.previewLabelFor(SrsRating.HARD),
                                containerColor = extendedColors.warningContainer,
                                contentColor = extendedColors.onWarningContainer,
                                onClick = { onRateCard(SrsRating.HARD) },
                                modifier = Modifier.weight(1f),
                            )
                            SrsRatingButton(
                                title = "Nhớ",
                                subtitle = uiState.previewLabelFor(SrsRating.GOOD),
                                containerColor = extendedColors.successContainer,
                                contentColor = extendedColors.onSuccessContainer,
                                onClick = { onRateCard(SrsRating.GOOD) },
                                modifier = Modifier.weight(1f),
                            )
                            SrsRatingButton(
                                title = "Dễ",
                                subtitle = uiState.previewLabelFor(SrsRating.EASY),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = { onRateCard(SrsRating.EASY) },
                                modifier = Modifier.weight(1f),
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
                    title = "Không thể tải từ vựng",
                    subtitle = uiState.errorMessage,
                    actionLabel = "Quay lại",
                    onAction = onBackClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.isSessionCompleted -> {
                FlashcardCompletedContent(
                    isDueDeck = uiState.isDueDeck,
                    isStarredDeck = uiState.isStarredDeck,
                    learnedCount = uiState.learnedCountInLesson,
                    totalCount = uiState.totalWordsInLesson,
                    starredCountInCourse = uiState.starredCountInCourse,
                    dueCountInCourse = uiState.dueCountInCourse,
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
                                text = when {
                                    uiState.isDueDeck -> "Đang ôn tập SRS đến hạn"
                                    uiState.isStarredDeck -> "Đang ôn từ đã gắn sao"
                                    uiState.studyMode == FlashcardStudyMode.UNLEARNED_ONLY ->
                                        "Đang học từ chưa thuộc"
                                    else -> "Chế độ ôn tập tất cả"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = if (uiState.isDueDeck) {
                                    "Đã ôn ${uiState.sessionCompletedCount}/${uiState.sessionTotalCount} · Còn ${uiState.remainingCount}"
                                } else {
                                    "Đã thuộc ${uiState.learnedCountInLesson}/${uiState.totalWordsInLesson} · Còn ${uiState.remainingCount}"
                                },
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
private fun SrsRatingButton(
    title: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FlashcardCompletedContent(
    isDueDeck: Boolean,
    isStarredDeck: Boolean,
    learnedCount: Int,
    totalCount: Int,
    starredCountInCourse: Int,
    dueCountInCourse: Int,
    onReviewAll: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val canReplay = when {
        isDueDeck -> dueCountInCourse > 0
        isStarredDeck -> starredCountInCourse > 0
        else -> totalCount > 0
    }
    val title = when {
        isDueDeck && dueCountInCourse == 0 -> "Hôm nay đã ôn xong!"
        isDueDeck -> "Hoàn thành phiên ôn tập SRS!"
        isStarredDeck && totalCount == 0 -> "Chưa có từ khó nào"
        isStarredDeck -> "Hoàn thành ôn tập từ khó!"
        else -> "Hoàn thành phiên học từ vựng!"
    }
    val subtitle = when {
        isDueDeck && dueCountInCourse == 0 ->
            "Không còn từ nào đến hạn ôn tập hôm nay. Hãy quay lại vào ngày mai hoặc học thêm bài mới!"
        isDueDeck ->
            "Vẫn còn $dueCountInCourse từ cần lặp lại hôm nay để ghi nhớ chắc chắn hơn."
        isStarredDeck && totalCount == 0 ->
            "Hãy gắn sao các từ cần lưu ý trong Từ điển hoặc Flashcard để ôn lại tại đây."
        isStarredDeck ->
            "Bạn đã ôn xong nhóm từ khó ($learnedCount/$totalCount từ đã thuộc). Có thể ôn lại nếu vẫn còn từ gắn sao."
        else ->
            "Bạn đã thuộc $learnedCount/$totalCount từ trong bài này. Có thể ôn lại toàn bộ để ghi nhớ sâu hơn."
    }
    val replayLabel = when {
        isDueDeck -> "  Ôn tập lại ($dueCountInCourse từ)"
        isStarredDeck -> "  Ôn tập lại"
        else -> "  Ôn tập tất cả"
    }
    val backLabel = when {
        isDueDeck -> "Quay lại trang chủ"
        isStarredDeck -> "Quay lại từ điển"
        else -> "Quay lại bài học"
    }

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
                imageVector = when {
                    isDueDeck && dueCountInCourse == 0 -> Icons.Rounded.CheckCircle
                    isStarredDeck && totalCount == 0 -> Icons.Rounded.StarOutline
                    else -> Icons.Rounded.EmojiEvents
                },
                contentDescription = null,
                modifier = Modifier.padding(20.dp),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(28.dp))

        if (canReplay) {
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
                Text(text = replayLabel)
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
            Text(text = backLabel)
        }
    }
}
