package com.hskflashcard.ui.home

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hskflashcard.data.model.CourseLevelCatalog
import com.hskflashcard.data.model.CourseLevelInfo
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.layout.AppWindowLayout
import com.hskflashcard.ui.layout.homeLessonColumns
import com.hskflashcard.ui.layout.rememberAppWindowLayout
import com.hskflashcard.ui.layout.resolveWindowLayout
import com.hskflashcard.ui.theme.extendedColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onSelectLevel: (String) -> Unit,
    onLessonClick: (String) -> Unit,
    onOpenDictionary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDueFlashcards: () -> Unit,
    onOpenStarredFlashcards: () -> Unit = {},
    onOpenRadicals: () -> Unit = {},
    onOpenColoringGallery: () -> Unit = {},
    onRefreshDate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LifecycleResumeEffect(Unit) {
        onRefreshDate()
        onPauseOrDispose {}
    }

    val topBarLayout = rememberAppWindowLayout()
    val isCoverTopBar = topBarLayout == AppWindowLayout.COVER

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (uiState.courseLevel.isNotBlank()) {
                                if (isCoverTopBar) uiState.courseLevel else "Lộ trình ${uiState.courseLevel}"
                            } else {
                                "HSK Flashcard"
                            },
                            style = if (isCoverTopBar) {
                                MaterialTheme.typography.titleMedium
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!isCoverTopBar) {
                            when {
                                uiState.isLoading -> Unit
                                uiState.isSelectedLevelAvailable && uiState.courseVersion.isNotBlank() -> {
                                    Text(
                                        text = "Chuẩn ${uiState.courseVersion}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                !uiState.isSelectedLevelAvailable -> {
                                    Text(
                                        text = "Chưa có dữ liệu",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenDictionary) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Tìm kiếm từ điển",
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Cài đặt",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingState(modifier = Modifier.padding(innerPadding))
            }

            uiState.errorMessage != null -> {
                MessageState(
                    title = "Không thể tải khóa học",
                    subtitle = uiState.errorMessage,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val layout = resolveWindowLayout(maxWidth = maxWidth, maxHeight = maxHeight)
                    val isCover = layout == AppWindowLayout.COVER
                    val isExpanded = layout == AppWindowLayout.EXPANDED
                    val gridColumns = homeLessonColumns(layout)
                    val horizontalPadding = if (isCover) 10.dp else 16.dp
                    val verticalSpacing = if (isCover) 8.dp else 14.dp

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = innerPadding.calculateTopPadding() + if (isCover) 6.dp else 12.dp,
                            bottom = innerPadding.calculateBottomPadding() + if (isCover) 12.dp else 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
                    ) {
                        if (isCover) {
                            item(
                                key = "cover_quick_actions",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                CoverQuickActionsCard(
                                    uiState = uiState,
                                    onOpenDueFlashcards = onOpenDueFlashcards,
                                    onOpenStarredAction = {
                                        if (uiState.starredCount > 0) {
                                            onOpenStarredFlashcards()
                                        } else {
                                            onOpenDictionary()
                                        }
                                    },
                                )
                            }

                            if (uiState.levels.isNotEmpty()) {
                                item(
                                    key = "level_selector",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    LevelSelectorRow(
                                        levels = uiState.levels,
                                        selectedLevelId = uiState.selectedLevelId,
                                        onSelectLevel = onSelectLevel,
                                        compact = true,
                                    )
                                }
                            }

                            item(
                                key = "radicals_writing",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                RadicalsAndWritingCard(
                                    onClick = onOpenRadicals,
                                    compact = true,
                                )
                            }

                            item(
                                key = "coloring_reward",
                                span = { GridItemSpan(maxLineSpan) },
                            ) {
                                ColoringRewardCard(
                                    uiState = uiState,
                                    onClick = onOpenColoringGallery,
                                    compact = true,
                                )
                            }

                            if (uiState.isSelectedLevelAvailable) {
                                gridItems(
                                    items = uiState.lessons,
                                    key = { it.lessonId },
                                ) { lesson ->
                                    CoverLessonCard(
                                        item = lesson,
                                        onClick = { onLessonClick(lesson.lessonId) },
                                    )
                                }
                            } else {
                                item(
                                    key = "level_unavailable",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    val defaultAvailable = uiState.levels.any {
                                        it.id == CourseLevelCatalog.DEFAULT_LEVEL_ID && it.isAvailable
                                    }
                                    LevelUnavailableCard(
                                        levelInfo = uiState.selectedLevelInfo,
                                        showBackToDefault = defaultAvailable &&
                                            uiState.selectedLevelId != CourseLevelCatalog.DEFAULT_LEVEL_ID,
                                        onBackToDefault = { onSelectLevel(CourseLevelCatalog.DEFAULT_LEVEL_ID) },
                                    )
                                }
                            }
                        } else {
                            if (uiState.levels.isNotEmpty()) {
                                item(
                                    key = "level_selector",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    LevelSelectorRow(
                                        levels = uiState.levels,
                                        selectedLevelId = uiState.selectedLevelId,
                                        onSelectLevel = onSelectLevel,
                                    )
                                }
                            }

                            if (uiState.isSelectedLevelAvailable) {
                                if (isExpanded) {
                                    item(
                                        key = "expanded_dashboard_row",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Max),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        ) {
                                            CourseOverviewCard(
                                                uiState = uiState,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(),
                                            )
                                            DailyStreakAndSrsCard(
                                                uiState = uiState,
                                                onOpenDueFlashcards = onOpenDueFlashcards,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(),
                                            )
                                        }
                                    }
                                } else {
                                    item(
                                        key = "overview",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        CourseOverviewCard(uiState = uiState)
                                    }

                                    item(
                                        key = "daily_streak_srs",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        DailyStreakAndSrsCard(
                                            uiState = uiState,
                                            onOpenDueFlashcards = onOpenDueFlashcards,
                                        )
                                    }
                                }

                                if (isExpanded) {
                                    item(
                                        key = "expanded_tools_row",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Max),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        ) {
                                            RadicalsAndWritingCard(
                                                onClick = onOpenRadicals,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(),
                                            )
                                            ColoringRewardCard(
                                                uiState = uiState,
                                                onClick = onOpenColoringGallery,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight(),
                                            )
                                        }
                                    }
                                } else {
                                    item(
                                        key = "radicals_writing",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        RadicalsAndWritingCard(onClick = onOpenRadicals)
                                    }

                                    item(
                                        key = "coloring_reward",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        ColoringRewardCard(
                                            uiState = uiState,
                                            onClick = onOpenColoringGallery,
                                        )
                                    }
                                }

                                item(
                                    key = "lessons_header",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    Text(
                                        text = "Danh sách bài học",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                                    )
                                }

                                if (uiState.lessons.isEmpty()) {
                                    item(
                                        key = "empty_lessons",
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) {
                                        Text(
                                            text = "Chưa có bài học nào trong dữ liệu khóa học.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 4.dp),
                                        )
                                    }
                                } else {
                                    gridItems(
                                        items = uiState.lessons,
                                        key = { it.lessonId },
                                    ) { lesson ->
                                        LessonCard(
                                            item = lesson,
                                            onClick = { onLessonClick(lesson.lessonId) },
                                        )
                                    }
                                }
                            } else {
                                item(
                                    key = "daily_streak_srs",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    DailyStreakAndSrsCard(
                                        uiState = uiState,
                                        onOpenDueFlashcards = onOpenDueFlashcards,
                                    )
                                }

                                item(
                                    key = "radicals_writing",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    RadicalsAndWritingCard(onClick = onOpenRadicals)
                                }

                                item(
                                    key = "coloring_reward",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    ColoringRewardCard(
                                        uiState = uiState,
                                        onClick = onOpenColoringGallery,
                                    )
                                }

                                item(
                                    key = "level_unavailable",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    val defaultAvailable = uiState.levels.any {
                                        it.id == CourseLevelCatalog.DEFAULT_LEVEL_ID && it.isAvailable
                                    }
                                    LevelUnavailableCard(
                                        levelInfo = uiState.selectedLevelInfo,
                                        showBackToDefault = defaultAvailable &&
                                            uiState.selectedLevelId != CourseLevelCatalog.DEFAULT_LEVEL_ID,
                                        onBackToDefault = { onSelectLevel(CourseLevelCatalog.DEFAULT_LEVEL_ID) },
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

@Composable
private fun CoverQuickActionsCard(
    uiState: HomeUiState,
    onOpenDueFlashcards: () -> Unit,
    onOpenStarredAction: () -> Unit,
) {
    val extendedColors = MaterialTheme.extendedColors
    val hasActiveStreak = uiState.currentStreak > 0

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (hasActiveStreak) extendedColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${uiState.currentStreak} ngày liên tiếp",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Text(
                    text = "Kỷ lục ${uiState.longestStreak}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onOpenDueFlashcards,
                    enabled = uiState.dueSrsCount > 0,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = if (uiState.dueSrsCount > 0) Icons.Rounded.PlayArrow else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (uiState.dueSrsCount > 0) {
                            " Ôn SRS (${uiState.dueSrsCount})"
                        } else {
                            " Đã ôn xong"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FilledTonalButton(
                    onClick = onOpenStarredAction,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (uiState.starredCount > 0) {
                            " Ôn từ khó (${uiState.starredCount})"
                        } else {
                            " Ôn từ khó"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverLessonCard(
    item: LessonProgressItem,
    onClick: () -> Unit,
) {
    val extendedColors = MaterialTheme.extendedColors
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Bài ${item.lessonNumber} · ${item.titleHanzi}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${item.completedItems}/${item.totalItems}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            LinearProgressIndicator(
                progress = { item.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (item.isCompleted) extendedColors.success else MaterialTheme.colorScheme.primary,
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun LevelSelectorRow(
    levels: List<CourseLevelInfo>,
    selectedLevelId: String,
    onSelectLevel: (String) -> Unit,
    compact: Boolean = false,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
    ) {
        items(
            items = levels,
            key = { it.id },
        ) { level ->
            FilterChip(
                selected = level.id == selectedLevelId,
                onClick = { onSelectLevel(level.id) },
                label = {
                    Text(
                        text = if (level.isAvailable || compact) level.title else "${level.title} · Chưa có",
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

@Composable
private fun LevelUnavailableCard(
    levelInfo: CourseLevelInfo?,
    showBackToDefault: Boolean,
    onBackToDefault: () -> Unit,
) {
    val title = levelInfo?.title ?: "cấp độ này"
    val fileName = levelInfo?.fileName ?: "hsk_course.json"

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(64.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    modifier = Modifier.padding(16.dp),
                )
            }

            Text(
                text = "Chưa có dữ liệu $title",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )

            Text(
                text = "Hãy nạp tệp dữ liệu $fileName vào thư mục app/src/main/assets/ để mở khóa lộ trình học $title.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (showBackToDefault) {
                OutlinedButton(
                    onClick = onBackToDefault,
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(text = "Quay về HSK 1")
                }
            }
        }
    }
}

@Composable
private fun DailyStreakAndSrsCard(
    uiState: HomeUiState,
    onOpenDueFlashcards: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors
    val hasActiveStreak = uiState.currentStreak > 0

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (hasActiveStreak) {
                            extendedColors.warningContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (hasActiveStreak) {
                            extendedColors.warning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            modifier = Modifier.padding(10.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Chuỗi ngày học",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${uiState.currentStreak} ngày liên tiếp · Kỷ lục ${uiState.longestStreak} ngày",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                HorizontalDivider()
            }

            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Ôn tập SRS hôm nay",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                when {
                    uiState.dueSrsCount > 0 -> {
                        Button(
                            onClick = onOpenDueFlashcards,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(text = "  Ôn tập hôm nay (${uiState.dueSrsCount} từ đến hạn)")
                        }
                    }

                    uiState.srsTrackedCount == 0 -> {
                        Text(
                            text = "Học Flashcard trong bài để bắt đầu lịch ôn SRS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    else -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = extendedColors.successContainer,
                            contentColor = extendedColors.onSuccessContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Hôm nay đã ôn xong",
                                    style = MaterialTheme.typography.labelLarge,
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
private fun RadicalsAndWritingCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(if (compact) 34.dp else 44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.padding(if (compact) 8.dp else 10.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Bộ thủ & Tập viết",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Text(
                        text = "Tra cứu bộ thủ và luyện viết ô 米字格 bằng bút hoặc tay",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Mở Bộ thủ và Tập viết",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ColoringRewardCard(
    uiState: HomeUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val statusText = when {
        uiState.coloringTotalCount == 0 -> "Thư giãn ghép màu cùng bộ thủ & từ vựng"
        else -> "Mở khóa ${uiState.coloringUnlockedCount}/${uiState.coloringTotalCount} tranh · Tiến độ ${uiState.coloringOverallPercent}%"
    }

    ElevatedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(if (compact) 34.dp else 44.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    modifier = Modifier.padding(if (compact) 8.dp else 10.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Tô màu học Bộ thủ",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Mở Phòng Tranh Tô Màu",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CourseOverviewCard(
    uiState: HomeUiState,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = uiState.overallProgressFraction,
        label = "overall_progress",
    )
    val percent = (uiState.overallProgressFraction * 100f).roundToInt()

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tổng quan tiến độ",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${uiState.totalCompletedItems}/${uiState.totalItems} mục đã hoàn thành",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50)),
                    strokeCap = StrokeCap.Round,
                )
            }

            Row(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewStatTile(
                    label = "Từ vựng",
                    value = "${uiState.learnedVocabCount}/${uiState.totalVocabCount}",
                    modifier = Modifier.weight(1f),
                )
                OverviewStatTile(
                    label = "Ngữ pháp",
                    value = "${uiState.understoodGrammarCount}/${uiState.totalGrammarCount}",
                    modifier = Modifier.weight(1f),
                )
                OverviewStatTile(
                    label = "Ghép câu",
                    value = "${uiState.completedExerciseCount}/${uiState.totalExerciseCount}",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun OverviewStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun LessonCard(
    item: LessonProgressItem,
    onClick: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        label = "lesson_progress_${item.lessonId}",
    )
    val extendedColors = MaterialTheme.extendedColors

    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (item.isCompleted) {
                            extendedColors.successContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (item.isCompleted) {
                            extendedColors.onSuccessContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (item.isCompleted) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = "Bài ${item.lessonNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Text(
                        text = "${item.completedItems}/${item.totalItems}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Mở bài học",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.titleHanzi,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.titlePinyin,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.titleVi,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (item.isCompleted) extendedColors.success else MaterialTheme.colorScheme.primary,
                strokeCap = StrokeCap.Round,
            )

            Spacer(modifier = Modifier.height(0.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Từ ${item.learnedVocabCount}/${item.totalVocabCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "NP ${item.understoodGrammarCount}/${item.totalGrammarCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "Câu ${item.completedExerciseCount}/${item.totalExerciseCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
