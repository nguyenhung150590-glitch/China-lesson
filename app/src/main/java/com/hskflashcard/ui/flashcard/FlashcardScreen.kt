package com.hskflashcard.ui.flashcard

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditOff
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hskflashcard.data.model.SrsRating
import com.hskflashcard.data.model.VocabWord
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.flashcard.components.FlipFlashcard
import com.hskflashcard.ui.layout.AdaptiveContentContainer
import com.hskflashcard.ui.layout.AppWindowLayout
import com.hskflashcard.ui.layout.isNarrowCompactWidth
import com.hskflashcard.ui.layout.resolveWindowLayout
import com.hskflashcard.ui.layout.supportsSplitFlashcardScratchpad
import com.hskflashcard.ui.theme.extendedColors
import com.hskflashcard.ui.writing.HanziWritingCanvas
import com.hskflashcard.ui.writing.WritingInkColor
import com.hskflashcard.ui.writing.WritingPointerInputType
import com.hskflashcard.ui.writing.WritingStroke
import com.hskflashcard.ui.writing.WritingStrokeEngine
import com.hskflashcard.ui.writing.resolveColor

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
    onSetWritingStylusOnly: (Boolean) -> Unit = {},
    onToggleWritingBrushMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors
    var showInlineScratchpad by rememberSaveable { mutableStateOf(true) }
    var stylusSuggestedInSession by rememberSaveable { mutableStateOf(false) }
    var showStylusSuggestion by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layout = resolveWindowLayout(maxWidth = maxWidth, maxHeight = maxHeight)
        val isCover = layout == AppWindowLayout.COVER
        val isNarrow = isNarrowCompactWidth(maxWidth.value.toInt())
        val isSplitMode = supportsSplitFlashcardScratchpad(layout) && showInlineScratchpad
        val hasActiveCard = !uiState.isLoading &&
            !uiState.isNotFound &&
            uiState.errorMessage == null &&
            !uiState.isSessionCompleted &&
            uiState.currentCard != null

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
                                isCover && uiState.isDueDeck -> "SRS"
                                isCover && uiState.isStarredDeck -> "Từ khó"
                                isCover -> "Từ vựng"
                                uiState.isDueDeck -> "Ôn tập SRS hôm nay"
                                uiState.isStarredDeck -> "Ôn tập từ khó"
                                uiState.lessonNumber > 0 -> "Từ vựng · Bài ${uiState.lessonNumber}"
                                else -> "Từ vựng"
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
                        val currentCard = uiState.currentCard
                        if (!uiState.isLoading &&
                            !uiState.isNotFound &&
                            !uiState.isSessionCompleted &&
                            currentCard != null
                        ) {
                            if (isCover) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ) {
                                    Text(
                                        text = "${uiState.sessionCompletedCount}/${uiState.sessionTotalCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }

                            if (supportsSplitFlashcardScratchpad(layout)) {
                                IconButton(
                                    onClick = { showInlineScratchpad = !showInlineScratchpad },
                                ) {
                                    Icon(
                                        imageVector = if (showInlineScratchpad) {
                                            Icons.Rounded.Draw
                                        } else {
                                            Icons.Rounded.EditOff
                                        },
                                        contentDescription = if (showInlineScratchpad) {
                                            "Ẩn khung nháp"
                                        } else {
                                            "Hiện khung nháp"
                                        },
                                        tint = if (showInlineScratchpad) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }

                            if (!isCover) {
                                // Placed in TopAppBar so writing/bookmark taps never trigger the 3D card flip.
                                IconButton(onClick = { onOpenWriting(currentCard) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Tập viết chữ Hán",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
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

                            if (!isCover &&
                                !uiState.isStarredDeck &&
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
                if (hasActiveCard && !isSplitMode) {
                    Surface(
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AdaptiveContentContainer {
                            FlashcardActionBar(
                                uiState = uiState,
                                isCover = isCover,
                                isNarrow = isNarrow,
                                onToggleFlip = onToggleFlip,
                                onRateCard = onRateCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding(),
                            )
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
                    AdaptiveContentContainer(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        FlashcardCompletedContent(
                            isDueDeck = uiState.isDueDeck,
                            isStarredDeck = uiState.isStarredDeck,
                            learnedCount = uiState.learnedCountInLesson,
                            totalCount = uiState.totalWordsInLesson,
                            starredCountInCourse = uiState.starredCountInCourse,
                            dueCountInCourse = uiState.dueCountInCourse,
                            onReviewAll = onStartReviewAll,
                            onBackClick = onBackClick,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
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

                    if (isSplitMode) {
                        val currentCard = uiState.currentCard ?: return@Scaffold
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                TtsStatusBanner(ttsStatus = uiState.ttsStatus)
                                FlashcardProgressHeader(
                                    uiState = uiState,
                                    animatedProgress = animatedProgress,
                                )
                                key("${currentCard.id}_${uiState.cardPresentationToken}") {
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
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    tonalElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    FlashcardActionBar(
                                        uiState = uiState,
                                        isCover = false,
                                        isNarrow = false,
                                        onToggleFlip = onToggleFlip,
                                        onRateCard = onRateCard,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            InlineFlashcardScratchpad(
                                word = currentCard,
                                presentationToken = uiState.cardPresentationToken,
                                brushMode = uiState.writingBrushMode,
                                stylusOnlyMode = uiState.writingStylusOnly,
                                showStylusSuggestion = showStylusSuggestion && !uiState.writingStylusOnly,
                                onToggleBrushMode = onToggleWritingBrushMode,
                                onSetStylusOnlyMode = { enabled ->
                                    if (enabled) showStylusSuggestion = false
                                    onSetWritingStylusOnly(enabled)
                                },
                                onStylusDetected = {
                                    val shouldSuggest = WritingStrokeEngine.shouldSuggestStylusOnly(
                                        pointerType = WritingPointerInputType.STYLUS,
                                        stylusOnlyMode = uiState.writingStylusOnly,
                                        alreadySuggestedInSession = stylusSuggestedInSession,
                                    )
                                    if (shouldSuggest) {
                                        stylusSuggestedInSession = true
                                        showStylusSuggestion = true
                                    }
                                },
                                onAcceptStylusSuggestion = {
                                    stylusSuggestedInSession = true
                                    showStylusSuggestion = false
                                    onSetWritingStylusOnly(true)
                                },
                                onDismissStylusSuggestion = {
                                    stylusSuggestedInSession = true
                                    showStylusSuggestion = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    } else if (isCover) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TtsStatusBanner(ttsStatus = uiState.ttsStatus)
                            uiState.currentCard?.let { currentCard ->
                                key("${currentCard.id}_${uiState.cardPresentationToken}") {
                                    FlipFlashcard(
                                        word = currentCard,
                                        isFlipped = uiState.isFlipped,
                                        onFlip = onToggleFlip,
                                        onSpeakNormal = onSpeakWordNormal,
                                        onSpeakSlow = onSpeakWordSlow,
                                        onSpeakExample = onSpeakExample,
                                        isCoverMode = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    } else {
                        AdaptiveContentContainer(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = if (layout == AppWindowLayout.COMPACT) {
                                    Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                                } else {
                                    Arrangement.spacedBy(12.dp)
                                },
                            ) {
                                TtsStatusBanner(ttsStatus = uiState.ttsStatus)
                                FlashcardProgressHeader(
                                    uiState = uiState,
                                    animatedProgress = animatedProgress,
                                )

                                uiState.currentCard?.let { currentCard ->
                                    val cardModifier = if (layout == AppWindowLayout.COMPACT) {
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 260.dp, max = 420.dp)
                                    } else {
                                        Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                    }
                                    key("${currentCard.id}_${uiState.cardPresentationToken}") {
                                        FlipFlashcard(
                                            word = currentCard,
                                            isFlipped = uiState.isFlipped,
                                            onFlip = onToggleFlip,
                                            onSpeakNormal = onSpeakWordNormal,
                                            onSpeakSlow = onSpeakWordSlow,
                                            onSpeakExample = onSpeakExample,
                                            modifier = cardModifier,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardProgressHeader(
    uiState: FlashcardUiState,
    animatedProgress: Float,
) {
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
}

@Composable
private fun FlashcardActionBar(
    uiState: FlashcardUiState,
    isCover: Boolean,
    isNarrow: Boolean,
    onToggleFlip: () -> Unit,
    onRateCard: (SrsRating) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors
    val horizontalPad = when {
        isCover -> 6.dp
        isNarrow -> 8.dp
        else -> 12.dp
    }
    val verticalPad = if (isCover) 6.dp else 10.dp
    val spacing = if (isCover || isNarrow) 4.dp else 6.dp

    if (!uiState.isFlipped) {
        Row(
            modifier = modifier.padding(
                horizontal = if (isCover) 10.dp else 16.dp,
                vertical = if (isCover) 6.dp else 12.dp,
            ),
        ) {
            Button(
                onClick = onToggleFlip,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isCover) 44.dp else 54.dp),
                shape = RoundedCornerShape(if (isCover) 12.dp else 16.dp),
            ) {
                Text(
                    text = if (isCover) "Lật thẻ" else "Lật thẻ xem đáp án",
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    } else {
        Row(
            modifier = modifier.padding(horizontal = horizontalPad, vertical = verticalPad),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            SrsRatingButton(
                title = "Quên",
                subtitle = uiState.previewLabelFor(SrsRating.AGAIN),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                compact = isCover || isNarrow,
                onClick = { onRateCard(SrsRating.AGAIN) },
                modifier = Modifier.weight(1f),
            )
            SrsRatingButton(
                title = "Khó",
                subtitle = uiState.previewLabelFor(SrsRating.HARD),
                containerColor = extendedColors.warningContainer,
                contentColor = extendedColors.onWarningContainer,
                compact = isCover || isNarrow,
                onClick = { onRateCard(SrsRating.HARD) },
                modifier = Modifier.weight(1f),
            )
            SrsRatingButton(
                title = "Nhớ",
                subtitle = uiState.previewLabelFor(SrsRating.GOOD),
                containerColor = extendedColors.successContainer,
                contentColor = extendedColors.onSuccessContainer,
                compact = isCover || isNarrow,
                onClick = { onRateCard(SrsRating.GOOD) },
                modifier = Modifier.weight(1f),
            )
            SrsRatingButton(
                title = "Dễ",
                subtitle = uiState.previewLabelFor(SrsRating.EASY),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                compact = isCover || isNarrow,
                onClick = { onRateCard(SrsRating.EASY) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineFlashcardScratchpad(
    word: VocabWord,
    presentationToken: Int,
    brushMode: WritingBrushMode,
    stylusOnlyMode: Boolean,
    showStylusSuggestion: Boolean,
    onToggleBrushMode: () -> Unit,
    onSetStylusOnlyMode: (Boolean) -> Unit,
    onStylusDetected: () -> Unit,
    onAcceptStylusSuggestion: () -> Unit,
    onDismissStylusSuggestion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val characters = remember(word.id, word.hanzi) {
        WritingStrokeEngine.extractPracticeCharacters(word.hanzi)
    }
    var selectedCharIndex by remember(word.id, presentationToken) { mutableIntStateOf(0) }
    var strokesByCharIndex by remember(word.id, presentationToken) {
        mutableStateOf<Map<Int, List<WritingStroke>>>(emptyMap())
    }
    var showGuide by remember { mutableStateOf(true) }
    var inkColor by remember { mutableStateOf(WritingInkColor.DEFAULT) }

    val safeIndex = selectedCharIndex.coerceIn(0, (characters.size - 1).coerceAtLeast(0))
    val currentChar = characters.getOrNull(safeIndex).orEmpty()
    val currentStrokes = strokesByCharIndex[safeIndex].orEmpty()

    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nháp tập viết 米字格",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            if (currentStrokes.isNotEmpty()) {
                                strokesByCharIndex = strokesByCharIndex +
                                    (safeIndex to WritingStrokeEngine.undoLastStroke(currentStrokes))
                            }
                        },
                        enabled = currentStrokes.isNotEmpty(),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                            contentDescription = "Hoàn tác",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (currentStrokes.isNotEmpty()) {
                                strokesByCharIndex = strokesByCharIndex +
                                    (safeIndex to WritingStrokeEngine.clearStrokes())
                            }
                        },
                        enabled = currentStrokes.isNotEmpty(),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Xóa hết",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (characters.size > 1) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    characters.forEachIndexed { index, ch ->
                        val count = strokesByCharIndex[index]?.size ?: 0
                        FilterChip(
                            selected = index == safeIndex,
                            onClick = { selectedCharIndex = index },
                            label = {
                                Text(
                                    text = if (count > 0) "$ch ($count)" else ch,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                        )
                    }
                }
            }

            if (showStylusSuggestion) {
                val extendedColors = MaterialTheme.extendedColors
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = extendedColors.warningContainer,
                    contentColor = extendedColors.onWarningContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Đã phát hiện bút · Bật chống tì tay",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        FilledTonalButton(
                            onClick = onAcceptStylusSuggestion,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(text = "Bật", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = onDismissStylusSuggestion,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Đóng gợi ý",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            HanziWritingCanvas(
                characterKey = "${word.id}_${presentationToken}_$safeIndex",
                guideCharacter = currentChar,
                showGuide = showGuide,
                strokes = currentStrokes,
                brushMode = brushMode,
                stylusOnlyMode = stylusOnlyMode,
                inkColor = inkColor,
                onStrokeCommitted = { stroke ->
                    val existing = strokesByCharIndex[safeIndex].orEmpty()
                    strokesByCharIndex = strokesByCharIndex + (safeIndex to (existing + stroke))
                },
                onEraseAt = { point ->
                    val existing = strokesByCharIndex[safeIndex].orEmpty()
                    val remaining = WritingStrokeEngine.eraseIntersectingStrokes(existing, point)
                    if (remaining.size != existing.size) {
                        strokesByCharIndex = strokesByCharIndex + (safeIndex to remaining)
                    }
                },
                onStylusDetected = onStylusDetected,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 460.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    FilterChip(
                        selected = showGuide,
                        onClick = { showGuide = !showGuide },
                        leadingIcon = {
                            Icon(
                                imageVector = if (showGuide) {
                                    Icons.Rounded.Visibility
                                } else {
                                    Icons.Rounded.VisibilityOff
                                },
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        label = { Text(text = "Mẫu", style = MaterialTheme.typography.labelSmall) },
                    )
                    FilterChip(
                        selected = brushMode == WritingBrushMode.CALLIGRAPHY,
                        onClick = onToggleBrushMode,
                        leadingIcon = {
                            Icon(
                                imageVector = if (brushMode == WritingBrushMode.CALLIGRAPHY) {
                                    Icons.Rounded.Brush
                                } else {
                                    Icons.Rounded.Edit
                                },
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        label = {
                            Text(
                                text = if (brushMode == WritingBrushMode.CALLIGRAPHY) "Bút lông" else "Bút thường",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                    )
                    FilterChip(
                        selected = stylusOnlyMode,
                        onClick = { onSetStylusOnlyMode(!stylusOnlyMode) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PanTool,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        label = { Text(text = "Chỉ bút", style = MaterialTheme.typography.labelSmall) },
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 6.dp),
                ) {
                    val defaultColor = MaterialTheme.colorScheme.onSurface
                    WritingInkColor.entries.forEach { option ->
                        val isSelected = inkColor == option
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .border(
                                    border = if (isSelected) {
                                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    } else {
                                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    },
                                    shape = CircleShape,
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(option.resolveColor(defaultColor))
                                .clickable(
                                    role = Role.RadioButton,
                                    onClick = { inkColor = option },
                                ),
                        )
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
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (compact) 46.dp else 56.dp),
        shape = RoundedCornerShape(if (compact) 12.dp else 14.dp),
        contentPadding = PaddingValues(horizontal = if (compact) 2.dp else 4.dp, vertical = if (compact) 5.dp else 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontSize = if (compact) 10.sp else 11.sp,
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
