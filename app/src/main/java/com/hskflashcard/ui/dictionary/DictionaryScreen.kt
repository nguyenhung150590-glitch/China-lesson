package com.hskflashcard.ui.dictionary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.hskflashcard.ui.layout.catalogGridColumns
import com.hskflashcard.ui.layout.isNarrowCompactWidth
import com.hskflashcard.ui.layout.resolveWindowLayout
import com.hskflashcard.ui.quiz.QuizGenerator
import com.hskflashcard.ui.theme.extendedColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionaryScreen(
    uiState: DictionaryUiState,
    onBackClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onFilterChange: (DictionaryFilter) -> Unit,
    onToggleStarred: (String) -> Unit,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onOpenStarredFlashcards: () -> Unit,
    onOpenStarredQuiz: () -> Unit,
    onLevelFilterChange: (String?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layout = resolveWindowLayout(maxWidth = maxWidth, maxHeight = maxHeight)
        val gridColumns = catalogGridColumns(layout)
        val isNarrow = isNarrowCompactWidth(maxWidth.value.toInt())

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .imePadding(),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (uiState.showLevelFilters) {
                                    "Từ điển HSK"
                                } else {
                                    "Từ điển ${uiState.availableLevels.firstOrNull()?.title ?: "HSK 1"}"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!uiState.isLoading && uiState.errorMessage == null) {
                                Text(
                                    text = "Hiển thị ${uiState.items.size}/${uiState.totalWordsCount} từ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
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
            bottomBar = {
                if (!uiState.isLoading && uiState.errorMessage == null && uiState.hasStarredWords) {
                    Surface(
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        AdaptiveContentContainer {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(
                                        horizontal = if (isNarrow) 12.dp else 16.dp,
                                        vertical = 10.dp,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 8.dp else 10.dp),
                            ) {
                                Button(
                                    onClick = onOpenStarredFlashcards,
                                    modifier = Modifier
                                        .weight(if (isNarrow) 1.35f else 1.55f)
                                        .height(50.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(
                                        horizontal = if (isNarrow) 8.dp else 10.dp,
                                        vertical = 8.dp,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (isNarrow) {
                                            " Flashcard (${uiState.starredCount})"
                                        } else {
                                            " Ôn Flashcard từ khó (${uiState.starredCount})"
                                        },
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                FilledTonalButton(
                                    onClick = {
                                        if (uiState.starredCount >= QuizGenerator.MIN_WORDS_FOR_QUIZ) {
                                            onOpenStarredQuiz()
                                        } else {
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "Cần gắn sao ít nhất 4 từ để làm Quiz từ khó (hiện có ${uiState.starredCount}/4).",
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(
                                        horizontal = if (isNarrow) 8.dp else 10.dp,
                                        vertical = 8.dp,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Headphones,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = " Quiz từ khó",
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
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

                uiState.errorMessage != null -> {
                    MessageState(
                        title = "Không thể tải từ điển",
                        subtitle = uiState.errorMessage,
                        actionLabel = "Quay lại",
                        onAction = onBackClick,
                        modifier = Modifier.padding(innerPadding),
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding()),
                    ) {
                        AdaptiveContentContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                TtsStatusBanner(ttsStatus = uiState.ttsStatus)

                                OutlinedTextField(
                                    value = uiState.query,
                                    onValueChange = onQueryChange,
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = {
                                        Text(text = "Tìm chữ Hán, pinyin, Hán Việt, nghĩa…")
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                        )
                                    },
                                    trailingIcon = {
                                        if (uiState.query.isNotEmpty()) {
                                            IconButton(onClick = onClearQuery) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Xóa từ khóa",
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = uiState.filter == DictionaryFilter.ALL,
                                        onClick = { onFilterChange(DictionaryFilter.ALL) },
                                        label = {
                                            Text(
                                                text = "Tất cả (${uiState.totalWordsCount})",
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        },
                                    )
                                    FilterChip(
                                        selected = uiState.filter == DictionaryFilter.STARRED_ONLY,
                                        onClick = { onFilterChange(DictionaryFilter.STARRED_ONLY) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (uiState.filter == DictionaryFilter.STARRED_ONLY) {
                                                    Icons.Rounded.Star
                                                } else {
                                                    Icons.Rounded.StarOutline
                                                },
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = if (isNarrow) {
                                                    "Gắn sao (${uiState.starredCount})"
                                                } else {
                                                    "Từ đã gắn sao (${uiState.starredCount})"
                                                },
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        },
                                    )
                                }

                                if (uiState.showLevelFilters) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        item(key = "level_all") {
                                            FilterChip(
                                                selected = uiState.selectedLevelFilterId == null,
                                                onClick = { onLevelFilterChange(null) },
                                                label = { Text(text = "Tất cả cấp độ") },
                                            )
                                        }
                                        items(
                                            items = uiState.availableLevels,
                                            key = { it.id },
                                        ) { level ->
                                            FilterChip(
                                                selected = uiState.selectedLevelFilterId == level.id,
                                                onClick = { onLevelFilterChange(level.id) },
                                                label = { Text(text = level.title) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (uiState.items.isEmpty()) {
                            AdaptiveContentContainer(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(bottom = innerPadding.calculateBottomPadding()),
                            ) {
                                EmptyDictionaryState(
                                    query = uiState.query,
                                    filter = uiState.filter,
                                    onClearQuery = onClearQuery,
                                    onSwitchToAll = {
                                        onFilterChange(DictionaryFilter.ALL)
                                        onLevelFilterChange(null)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        } else {
                            val gridContent: @Composable () -> Unit = {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(gridColumns),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 4.dp,
                                        bottom = innerPadding.calculateBottomPadding() + 20.dp,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    gridItems(
                                        items = uiState.items,
                                        key = { "${it.levelId}_${it.word.id}" },
                                    ) { item ->
                                        DictionaryWordCard(
                                            item = item,
                                            showLevelBadge = uiState.showLevelFilters,
                                            onToggleStarred = { onToggleStarred(item.word.id) },
                                            onSpeakNormal = { onSpeakNormal(item.word.hanzi) },
                                            onSpeakSlow = { onSpeakSlow(item.word.hanzi) },
                                        )
                                    }
                                }
                            }

                            if (layout == AppWindowLayout.MEDIUM) {
                                AdaptiveContentContainer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                ) {
                                    gridContent()
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                ) {
                                    gridContent()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryWordCard(
    item: DictionaryWordItem,
    showLevelBadge: Boolean,
    onToggleStarred: () -> Unit,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
) {
    val word = item.word
    val extendedColors = MaterialTheme.extendedColors

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = word.hanzi,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = word.pinyin,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!word.hanViet.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            ) {
                                Text(
                                    text = word.hanViet,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (item.isLearned) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = extendedColors.successContainer,
                                contentColor = extendedColors.onSuccessContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "Đã thuộc",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(onClick = onToggleStarred) {
                    Icon(
                        imageVector = if (item.isStarred) {
                            Icons.Rounded.Star
                        } else {
                            Icons.Rounded.StarOutline
                        },
                        contentDescription = if (item.isStarred) "Bỏ gắn sao" else "Gắn sao từ khó",
                        tint = if (item.isStarred) {
                            extendedColors.warning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Text(
                text = word.meaningVi,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        text = if (showLevelBadge) {
                            "${item.levelTitle} · Bài ${item.lessonNumber} · ${item.lessonTitleHanzi}"
                        } else {
                            "Bài ${item.lessonNumber} · ${item.lessonTitleHanzi}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = onSpeakNormal) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Đọc chuẩn ${word.hanzi}",
                            modifier = Modifier.size(16.dp),
                        )
                        Text(text = " 1.0x")
                    }
                    OutlinedButton(
                        onClick = onSpeakSlow,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SlowMotionVideo,
                            contentDescription = "Đọc chậm ${word.hanzi}",
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = " 0.65x",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDictionaryState(
    query: String,
    filter: DictionaryFilter,
    onClearQuery: () -> Unit,
    onSwitchToAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title: String
    val subtitle: String
    val actionLabel: String
    val onAction: () -> Unit

    when {
        filter == DictionaryFilter.STARRED_ONLY && query.isBlank() -> {
            title = "Chưa có từ đã gắn sao"
            subtitle = "Chạm biểu tượng ngôi sao ở từ điển hoặc thẻ Flashcard để đánh dấu từ khó cần ôn lại."
            actionLabel = "Xem tất cả từ"
            onAction = onSwitchToAll
        }
        else -> {
            title = "Không tìm thấy từ phù hợp"
            subtitle = "Thử tìm bằng chữ Hán, pinyin không dấu (VD: nihao), âm Hán Việt hoặc nghĩa tiếng Việt."
            actionLabel = if (query.isNotBlank()) "Xóa từ khóa" else "Xem tất cả từ"
            onAction = if (query.isNotBlank()) onClearQuery else onSwitchToAll
        }
    }

    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onAction) {
            Text(text = actionLabel)
        }
    }
}
