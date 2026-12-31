package com.hskflashcard.ui.coloring

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.layout.AppWindowLayout
import com.hskflashcard.ui.layout.coloringGalleryColumns
import com.hskflashcard.ui.layout.resolveWindowLayout
import com.hskflashcard.ui.theme.extendedColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColoringGalleryScreen(
    uiState: ColoringGalleryUiState,
    onBackClick: () -> Unit,
    onOpenArtwork: (String) -> Unit,
    onRefreshDate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LifecycleResumeEffect(Unit) {
        onRefreshDate()
        onPauseOrDispose {}
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Phòng Tranh Bộ Thủ",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!uiState.isLoading && uiState.items.isNotEmpty()) {
                            Text(
                                text = "Đã mở ${uiState.unlockedCount}/${uiState.items.size} tranh",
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
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                LoadingState(modifier = Modifier.padding(innerPadding))
            }

            uiState.errorMessage != null -> {
                MessageState(
                    title = "Không thể tải phòng tranh",
                    subtitle = uiState.errorMessage,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.items.isEmpty() -> {
                MessageState(
                    title = "Chưa có bức tranh nào",
                    subtitle = "Hãy kiểm tra tệp coloring_artworks.json trong thư mục assets.",
                    modifier = Modifier.padding(innerPadding),
                )
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val layout = resolveWindowLayout(maxWidth = maxWidth, maxHeight = maxHeight)
                    val isCover = layout == AppWindowLayout.COVER
                    val columns = coloringGalleryColumns(layout)
                    val horizontalPadding = if (isCover) 10.dp else 16.dp

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = horizontalPadding,
                            end = horizontalPadding,
                            top = innerPadding.calculateTopPadding() + if (isCover) 6.dp else 12.dp,
                            bottom = innerPadding.calculateBottomPadding() + 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(
                            key = "gallery_summary",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            GallerySummaryCard(
                                uiState = uiState,
                                compact = isCover,
                            )
                        }

                        items(
                            items = uiState.items,
                            key = { it.artwork.id },
                        ) { item ->
                            ColoringArtworkCard(
                                item = item,
                                compact = isCover,
                                onClick = {
                                    if (item.unlockStatus.isUnlocked) {
                                        onOpenArtwork(item.artwork.id)
                                    } else {
                                        coroutineScope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(
                                                "Cần ${item.unlockStatus.progressLabel.lowercase()} để mở tranh「${item.artwork.titleHanzi}」.",
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GallerySummaryCard(
    uiState: ColoringGalleryUiState,
    compact: Boolean,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(if (compact) 36.dp else 46.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    modifier = Modifier.padding(if (compact) 8.dp else 11.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Hoàn thành ${uiState.completedArtworksCount}/${uiState.items.size} bức tranh",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact) {
                    Text(
                        text = "Đã xong ${uiState.completedLessonsCount} bài học · Kỷ lục chuỗi ${uiState.achievedStreakDays} ngày",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ColoringArtworkCard(
    item: ColoringGalleryItem,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val extendedColors = MaterialTheme.extendedColors
    val animatedProgress by animateFloatAsState(
        targetValue = item.completionFraction,
        label = "artwork_progress_${item.artwork.id}",
    )

    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column {
            ColoringArtworkPreview(
                artwork = item.artwork,
                filledRegionIds = item.filledRegionIds,
                isUnlocked = item.unlockStatus.isUnlocked,
                isCompleted = item.isCompleted,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 12.dp else 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = item.artwork.titleHanzi,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Đã hoàn thành",
                            tint = extendedColors.success,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(18.dp),
                        )
                    } else if (!item.unlockStatus.isUnlocked) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Đang khóa",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(start = 4.dp)
                                .size(16.dp),
                        )
                    }
                }

                Text(
                    text = item.artwork.titleVi,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (item.unlockStatus.isUnlocked) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (item.isCompleted) extendedColors.success else MaterialTheme.colorScheme.primary,
                        strokeCap = StrokeCap.Round,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (item.isCompleted) "Hoàn thành" else "${item.filledCount}/${item.totalRegions} mảng",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.isCompleted) extendedColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = "${item.completionPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.isCompleted) extendedColors.success else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = item.unlockStatus.progressLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
