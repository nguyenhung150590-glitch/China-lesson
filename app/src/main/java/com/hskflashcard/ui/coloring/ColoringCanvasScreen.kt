package com.hskflashcard.ui.coloring

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.hskflashcard.data.model.ColoringPlayMode
import com.hskflashcard.domain.coloring.AssignedPaletteEntry
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.layout.AppWindowLayout
import com.hskflashcard.ui.layout.resolveWindowLayout
import com.hskflashcard.ui.layout.supportsSplitColoringWorkspace
import com.hskflashcard.ui.theme.extendedColors
import kotlin.math.min
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MIN_CANVAS_ZOOM = 1f
private const val MAX_CANVAS_ZOOM = 4f
private const val HINT_ZOOM_SCALE = 2.4f
private const val WRONG_TAP_PILL_DURATION_MS = 2400L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColoringCanvasScreen(
    uiState: ColoringCanvasUiState,
    onBackClick: () -> Unit,
    onSelectPlayMode: (ColoringPlayMode) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHighlightActive: () -> Unit,
    onToggleGlideFill: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onRegionInteracted: (String, Boolean) -> Boolean,
    onRequestHint: () -> Unit,
    onClearHintTarget: () -> Unit,
    onDismissWrongTapPill: () -> Unit,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onResetArtwork: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coroutineScope = rememberCoroutineScope()
    val scaleAnim = remember(uiState.artwork?.id) { Animatable(MIN_CANVAS_ZOOM) }
    val panXAnim = remember(uiState.artwork?.id) { Animatable(0f) }
    val panYAnim = remember(uiState.artwork?.id) { Animatable(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var showResetDialog by remember { mutableStateOf(false) }

    val resetZoomAction = {
        coroutineScope.launch {
            launch { scaleAnim.animateTo(MIN_CANVAS_ZOOM, tween(260)) }
            launch { panXAnim.animateTo(0f, tween(260)) }
            launch { panYAnim.animateTo(0f, tween(260)) }
        }
        Unit
    }

    LaunchedEffect(uiState.wrongTapPill?.id) {
        val pill = uiState.wrongTapPill ?: return@LaunchedEffect
        delay(WRONG_TAP_PILL_DURATION_MS)
        if (uiState.wrongTapPill?.id == pill.id) {
            onDismissWrongTapPill()
        }
    }

    LaunchedEffect(uiState.activeHintTarget?.requestId, viewportSize) {
        val target = uiState.activeHintTarget ?: return@LaunchedEffect
        val artwork = uiState.artwork ?: return@LaunchedEffect
        if (viewportSize.width <= 0 || viewportSize.height <= 0) return@LaunchedEffect

        val vbW = artwork.viewBoxWidth.coerceAtLeast(1f)
        val vbH = artwork.viewBoxHeight.coerceAtLeast(1f)
        val fitScale = min(viewportSize.width / vbW, viewportSize.height / vbH)
        val targetZoom = HINT_ZOOM_SCALE.coerceIn(MIN_CANVAS_ZOOM, MAX_CANVAS_ZOOM)
        val dx = (vbW / 2f - target.region.labelX) * fitScale * targetZoom
        val dy = (vbH / 2f - target.region.labelY) * fitScale * targetZoom
        val maxPanX = maxPanOffset(viewportSize.width.toFloat(), vbW * fitScale, targetZoom)
        val maxPanY = maxPanOffset(viewportSize.height.toFloat(), vbH * fitScale, targetZoom)

        coroutineScope.launch {
            launch { scaleAnim.animateTo(targetZoom, tween(360)) }
            launch { panXAnim.animateTo(dx.coerceIn(-maxPanX, maxPanX), tween(360)) }
            launch { panYAnim.animateTo(dy.coerceIn(-maxPanY, maxPanY), tween(360)) }
        }
    }

    val isZoomedOrPanned = scaleAnim.value > 1.05f ||
        kotlin.math.abs(panXAnim.value) > 4f ||
        kotlin.math.abs(panYAnim.value) > 4f

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        topBar = {
            TopAppBar(
                title = {
                    val artwork = uiState.artwork
                    Column {
                        Text(
                            text = artwork?.titleHanzi ?: "Tô màu",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (artwork != null) {
                            Text(
                                text = "${artwork.titleVi} · ${uiState.completionPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                actions = {
                    IconButton(onClick = onToggleSound) {
                        Icon(
                            imageVector = if (uiState.soundEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = if (uiState.soundEnabled) "Tắt phát âm" else "Bật phát âm",
                        )
                    }
                    if (uiState.artwork != null && !uiState.isCompleted) {
                        IconButton(onClick = onRequestHint) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = "Gợi ý ô cần tô",
                                tint = MaterialTheme.extendedColors.warning,
                            )
                        }
                    }
                    if (isZoomedOrPanned) {
                        IconButton(onClick = resetZoomAction) {
                            Icon(
                                imageVector = Icons.Rounded.FitScreen,
                                contentDescription = "Thu vừa khung",
                            )
                        }
                    }
                    if (uiState.artwork != null && uiState.filledCount > 0) {
                        IconButton(onClick = { showResetDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Tô lại từ đầu",
                            )
                        }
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

            uiState.isNotFound || uiState.artwork == null -> {
                MessageState(
                    title = "Không tìm thấy bức tranh",
                    subtitle = "Vui lòng quay lại Phòng Tranh Bộ Thủ và chọn bức tranh khác.",
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.errorMessage != null -> {
                MessageState(
                    title = "Không thể tải bức tranh",
                    subtitle = uiState.errorMessage,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            else -> {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                ) {
                    val layout = resolveWindowLayout(maxWidth = maxWidth, maxHeight = maxHeight)
                    val isSplit = supportsSplitColoringWorkspace(layout)
                    val isCover = layout == AppWindowLayout.COVER

                    if (isSplit) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1.35f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (uiState.soundEnabled) {
                                    TtsStatusBanner(ttsStatus = uiState.ttsStatus)
                                }
                                ColoringInteractiveStage(
                                    uiState = uiState,
                                    scaleAnim = scaleAnim,
                                    panXAnim = panXAnim,
                                    panYAnim = panYAnim,
                                    onViewportSizeChanged = { viewportSize = it },
                                    onRegionInteracted = onRegionInteracted,
                                    onResetZoom = resetZoomAction,
                                    showFloatingResetZoom = isZoomedOrPanned,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                )
                            }

                            ExpandedSidePanel(
                                uiState = uiState,
                                onSelectPlayMode = onSelectPlayMode,
                                onToggleHighlightActive = onToggleHighlightActive,
                                onToggleGlideFill = onToggleGlideFill,
                                onSelectColor = onSelectColor,
                                onSpeakNormal = onSpeakNormal,
                                onSpeakSlow = onSpeakSlow,
                                onRequestResetArtwork = { showResetDialog = true },
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight(),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (uiState.soundEnabled && !isCover) {
                                TtsStatusBanner(
                                    ttsStatus = uiState.ttsStatus,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }

                            ModeAndToolsRow(
                                uiState = uiState,
                                compact = isCover,
                                onSelectPlayMode = onSelectPlayMode,
                                onToggleHighlightActive = onToggleHighlightActive,
                                onToggleGlideFill = onToggleGlideFill,
                                modifier = Modifier.padding(
                                    horizontal = if (isCover) 8.dp else 12.dp,
                                    vertical = if (isCover) 2.dp else 4.dp,
                                ),
                            )

                            ColoringInteractiveStage(
                                uiState = uiState,
                                scaleAnim = scaleAnim,
                                panXAnim = panXAnim,
                                panYAnim = panYAnim,
                                onViewportSizeChanged = { viewportSize = it },
                                onRegionInteracted = onRegionInteracted,
                                onResetZoom = resetZoomAction,
                                showFloatingResetZoom = isZoomedOrPanned,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = if (isCover) 8.dp else 12.dp),
                            )

                            BottomColoringDock(
                                uiState = uiState,
                                compact = isCover,
                                onSelectColor = onSelectColor,
                                onSpeakNormal = onSpeakNormal,
                                onSpeakSlow = onSpeakSlow,
                                onRequestResetArtwork = { showResetDialog = true },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(text = "Tô lại bức tranh này?") },
            text = {
                Text(text = "Toàn bộ các mảng màu đã tô của tranh「${uiState.artwork?.titleHanzi.orEmpty()}」sẽ được xóa để bạn tô lại từ đầu. Tiến độ học bài vẫn được giữ nguyên.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onClearHintTarget()
                        onResetArtwork()
                        resetZoomAction()
                    },
                ) {
                    Text(
                        text = "Tô lại",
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
private fun ModeAndToolsRow(
    uiState: ColoringCanvasUiState,
    compact: Boolean,
    onSelectPlayMode: (ColoringPlayMode) -> Unit,
    onToggleHighlightActive: () -> Unit,
    onToggleGlideFill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(ColoringPlayMode.entries) { mode ->
            FilterChip(
                selected = uiState.playMode == mode,
                onClick = { onSelectPlayMode(mode) },
                label = {
                    Text(
                        text = mode.chipLabel,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
        item(key = "toggle_highlight") {
            FilterChip(
                selected = uiState.highlightActiveRegions,
                onClick = onToggleHighlightActive,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = {
                    Text(
                        text = "Nổi vùng tô",
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
        item(key = "toggle_glide") {
            FilterChip(
                selected = uiState.glideFillEnabled,
                onClick = onToggleGlideFill,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Brush,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                },
                label = {
                    Text(
                        text = "Tô quẹt",
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

@Composable
private fun ExpandedSidePanel(
    uiState: ColoringCanvasUiState,
    onSelectPlayMode: (ColoringPlayMode) -> Unit,
    onToggleHighlightActive: () -> Unit,
    onToggleGlideFill: () -> Unit,
    onSelectColor: (Int) -> Unit,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onRequestResetArtwork: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModeAndToolsRow(
                uiState = uiState,
                compact = false,
                onSelectPlayMode = onSelectPlayMode,
                onToggleHighlightActive = onToggleHighlightActive,
                onToggleGlideFill = onToggleGlideFill,
            )

            if (uiState.isCompleted) {
                CompletionBannerCard(
                    uiState = uiState,
                    onSpeakNormal = onSpeakNormal,
                    onResetClick = onRequestResetArtwork,
                )
            } else {
                uiState.selectedPaletteEntry?.let { entry ->
                    val isColorDone = entry.colorNumber in uiState.completedColorNumbers
                    SelectedColorInfoCard(
                        entry = entry,
                        remainingCount = uiState.remainingForSelectedColor,
                        isColorDone = isColorDone,
                        onSpeakNormal = onSpeakNormal,
                        onSpeakSlow = onSpeakSlow,
                    )
                }
            }

            Text(
                text = "Bảng màu (${uiState.completedColorNumbers.size}/${uiState.assignment?.paletteEntries?.size ?: 0} xong)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                gridItems(
                    items = uiState.assignment?.paletteEntries.orEmpty(),
                    key = { it.colorNumber },
                ) { entry ->
                    PaletteSwatchCard(
                        entry = entry,
                        selected = uiState.selectedColorNumber == entry.colorNumber,
                        completed = entry.colorNumber in uiState.completedColorNumbers,
                        compact = false,
                        onClick = { onSelectColor(entry.colorNumber) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomColoringDock(
    uiState: ColoringCanvasUiState,
    compact: Boolean,
    onSelectColor: (Int) -> Unit,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    onRequestResetArtwork: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 3.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = if (compact) 8.dp else 10.dp, bottom = if (compact) 8.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            if (uiState.isCompleted) {
                CompletionBannerCard(
                    uiState = uiState,
                    onSpeakNormal = onSpeakNormal,
                    onResetClick = onRequestResetArtwork,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            } else {
                uiState.selectedPaletteEntry?.let { entry ->
                    val isColorDone = entry.colorNumber in uiState.completedColorNumbers
                    SelectedColorCompactBar(
                        entry = entry,
                        remainingCount = uiState.remainingForSelectedColor,
                        isColorDone = isColorDone,
                        compact = compact,
                        onSpeakNormal = onSpeakNormal,
                        onSpeakSlow = onSpeakSlow,
                        modifier = Modifier.padding(horizontal = if (compact) 10.dp else 14.dp),
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = if (compact) 10.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
            ) {
                items(
                    items = uiState.assignment?.paletteEntries.orEmpty(),
                    key = { it.colorNumber },
                ) { entry ->
                    PaletteSwatchCard(
                        entry = entry,
                        selected = uiState.selectedColorNumber == entry.colorNumber,
                        completed = entry.colorNumber in uiState.completedColorNumbers,
                        compact = compact,
                        onClick = { onSelectColor(entry.colorNumber) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedColorInfoCard(
    entry: AssignedPaletteEntry,
    remainingCount: Int,
    isColorDone: Boolean,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
) {
    val swatchColor = remember(entry.colorHex) { parseHexColor(entry.colorHex) }
    val hideDetail = entry.revealDetailOnlyWhenCompleted && !isColorDone

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(swatchColor),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isColorDone) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = contrastColorOn(swatchColor),
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = entry.primaryLabel.take(2),
                            style = MaterialTheme.typography.labelMedium,
                            color = contrastColorOn(swatchColor),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hideDetail) entry.primaryLabel else entry.detailTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (isColorDone) "Đã tô xong màu này" else "Còn $remainingCount mảng chưa tô",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isColorDone) MaterialTheme.extendedColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (hideDetail) {
                Text(
                    text = "Tìm chữ Hán tương ứng với nghĩa「${entry.detailSubtitle}」trên tranh để tô màu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = entry.detailSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entry.paletteTtsText.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSpeakNormal(entry.paletteTtsText) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(text = "  Đọc 1.0x", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onSpeakSlow(entry.paletteTtsText) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(text = "  Chậm 0.65x", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedColorCompactBar(
    entry: AssignedPaletteEntry,
    remainingCount: Int,
    isColorDone: Boolean,
    compact: Boolean,
    onSpeakNormal: (String) -> Unit,
    onSpeakSlow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hideDetail = entry.revealDetailOnlyWhenCompleted && !isColorDone
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (hideDetail) {
                    "Tìm chữ nghĩa: ${entry.detailSubtitle}"
                } else {
                    entry.detailTitle
                },
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                Text(
                    text = if (isColorDone) {
                        "Đã tô xong màu này"
                    } else if (hideDetail) {
                        "Còn $remainingCount mảng chưa tô"
                    } else {
                        "${entry.detailSubtitle} · Còn $remainingCount mảng"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isColorDone) MaterialTheme.extendedColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!hideDetail && entry.paletteTtsText.isNotBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = { onSpeakNormal(entry.paletteTtsText) },
                    modifier = Modifier.size(if (compact) 34.dp else 40.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Nghe phát âm chuẩn",
                        modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                    )
                }
                if (!compact) {
                    TextButton(
                        onClick = { onSpeakSlow(entry.paletteTtsText) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(text = "0.65x", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatchCard(
    entry: AssignedPaletteEntry,
    selected: Boolean,
    completed: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val swatchColor = remember(entry.colorHex) { parseHexColor(entry.colorHex) }
    val onSwatch = remember(swatchColor) { contrastColorOn(swatchColor) }
    val extendedColors = MaterialTheme.extendedColors

    Surface(
        onClick = onClick,
        modifier = modifier.widthIn(min = if (compact) 74.dp else 88.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = when {
            selected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            completed -> BorderStroke(1.dp, extendedColors.success.copy(alpha = 0.65f))
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 6.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 28.dp else 34.dp)
                    .clip(CircleShape)
                    .background(swatchColor),
                contentAlignment = Alignment.Center,
            ) {
                if (completed) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Đã tô xong",
                        tint = onSwatch,
                        modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                    )
                } else {
                    Text(
                        text = entry.colorNumber.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = onSwatch,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Text(
                text = entry.primaryLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )

            if (entry.secondaryLabel.isNotBlank() && !compact) {
                Text(
                    text = entry.secondaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompletionBannerCard(
    uiState: ColoringCanvasUiState,
    onSpeakNormal: (String) -> Unit,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val artwork = uiState.artwork ?: return
    val extendedColors = MaterialTheme.extendedColors

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = extendedColors.successContainer,
        contentColor = extendedColors.onSuccessContainer,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Celebration,
                    contentDescription = null,
                    tint = extendedColors.success,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hoàn thành bức tranh!",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${artwork.titleHanzi} · ${artwork.titlePinyin} · ${artwork.titleVi}",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSpeakNormal(artwork.titleHanzi) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, extendedColors.onSuccessContainer.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = extendedColors.onSuccessContainer),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = "  Nghe tên tranh", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(
                    onClick = onResetClick,
                    colors = ButtonDefaults.textButtonColors(contentColor = extendedColors.onSuccessContainer),
                ) {
                    Text(text = "Tô lại", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ColoringInteractiveStage(
    uiState: ColoringCanvasUiState,
    scaleAnim: Animatable<Float, *>,
    panXAnim: Animatable<Float, *>,
    panYAnim: Animatable<Float, *>,
    onViewportSizeChanged: (IntSize) -> Unit,
    onRegionInteracted: (String, Boolean) -> Boolean,
    onResetZoom: () -> Unit,
    showFloatingResetZoom: Boolean,
    modifier: Modifier = Modifier,
) {
    val artwork = uiState.artwork ?: return
    val compiled = remember(artwork) { compileColoringArtwork(artwork) }
    val haptic = LocalHapticFeedback.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val coroutineScope = rememberCoroutineScope()

    val currentUiState by rememberUpdatedState(uiState)
    val currentOnRegionInteracted by rememberUpdatedState(onRegionInteracted)
    val currentCompiled by rememberUpdatedState(compiled)

    var stageSize by remember { mutableStateOf(IntSize.Zero) }
    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    val unfilledColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val activeHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.72f)
    val activeBorderColor = MaterialTheme.colorScheme.primary
    val labelTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
    val hintStrokeColor = MaterialTheme.extendedColors.warning

    val pulseTransition = rememberInfiniteTransition(label = "hint_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hint_pulse_alpha",
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    stageSize = size
                    onViewportSizeChanged(size)
                }
                .pointerInput(artwork.id, touchSlop) {
                    var downPos = Offset.Zero
                    var isDragging = false
                    var isStylusDrag = false
                    var lastGlideRegionId: String? = null
                    var sawMultiTouch = false

                    fun screenToViewBox(screenPos: Offset): Offset {
                        val vw = stageSize.width.toFloat().coerceAtLeast(1f)
                        val vh = stageSize.height.toFloat().coerceAtLeast(1f)
                        val vbW = artwork.viewBoxWidth.coerceAtLeast(1f)
                        val vbH = artwork.viewBoxHeight.coerceAtLeast(1f)
                        val fitScale = min(vw / vbW, vh / vbH)
                        val effScale = fitScale * scaleAnim.value
                        val centerX = vw / 2f + panXAnim.value
                        val centerY = vh / 2f + panYAnim.value
                        val vx = (screenPos.x - centerX) / effScale + vbW / 2f
                        val vy = (screenPos.y - centerY) / effScale + vbH / 2f
                        return Offset(vx, vy)
                    }

                    fun interactAt(screenPos: Offset, isGlideDrag: Boolean) {
                        if (currentUiState.isCompleted) return
                        val vbPos = screenToViewBox(screenPos)
                        val region = currentCompiled.findRegionAt(vbPos.x, vbPos.y) ?: return
                        if (isGlideDrag && region.id == lastGlideRegionId) return
                        if (isGlideDrag) lastGlideRegionId = region.id
                        val filled = currentOnRegionInteracted(region.id, isGlideDrag)
                        if (filled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }

                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedChanges = event.changes.filter { it.pressed }

                            if (pressedChanges.size >= 2) {
                                sawMultiTouch = true
                                isDragging = true
                                lastGlideRegionId = null

                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val vw = stageSize.width.toFloat().coerceAtLeast(1f)
                                val vh = stageSize.height.toFloat().coerceAtLeast(1f)
                                val vbW = artwork.viewBoxWidth.coerceAtLeast(1f)
                                val vbH = artwork.viewBoxHeight.coerceAtLeast(1f)
                                val fitScale = min(vw / vbW, vh / vbH)

                                val oldScale = scaleAnim.value
                                val newScale = (oldScale * zoomChange).coerceIn(MIN_CANVAS_ZOOM, MAX_CANVAS_ZOOM)
                                val scaleRatio = newScale / oldScale
                                val centerX = vw / 2f
                                val centerY = vh / 2f
                                val nextPanX = (panXAnim.value + panChange.x) * scaleRatio +
                                    (centroid.x - centerX) * (1f - scaleRatio)
                                val nextPanY = (panYAnim.value + panChange.y) * scaleRatio +
                                    (centroid.y - centerY) * (1f - scaleRatio)
                                val maxPanX = maxPanOffset(vw, vbW * fitScale, newScale)
                                val maxPanY = maxPanOffset(vh, vbH * fitScale, newScale)

                                coroutineScope.launch {
                                    scaleAnim.snapTo(newScale)
                                    panXAnim.snapTo(nextPanX.coerceIn(-maxPanX, maxPanX))
                                    panYAnim.snapTo(nextPanY.coerceIn(-maxPanY, maxPanY))
                                }
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                continue
                            }

                            if (pressedChanges.size == 1) {
                                val change = pressedChanges.first()
                                if (!change.previousPressed) {
                                    downPos = change.position
                                    isDragging = false
                                    sawMultiTouch = false
                                    lastGlideRegionId = null
                                    isStylusDrag = change.type == PointerType.Stylus
                                    change.consume()
                                } else if (!sawMultiTouch) {
                                    val movedFromDown = (change.position - downPos).getDistance()
                                    if (movedFromDown >= touchSlop) {
                                        isDragging = true
                                    }
                                    if (isDragging) {
                                        if (isStylusDrag || currentUiState.glideFillEnabled) {
                                            interactAt(change.position, isGlideDrag = true)
                                        } else {
                                            val delta = change.position - change.previousPosition
                                            val vw = stageSize.width.toFloat().coerceAtLeast(1f)
                                            val vh = stageSize.height.toFloat().coerceAtLeast(1f)
                                            val vbW = artwork.viewBoxWidth.coerceAtLeast(1f)
                                            val vbH = artwork.viewBoxHeight.coerceAtLeast(1f)
                                            val fitScale = min(vw / vbW, vh / vbH)
                                            val currentScale = scaleAnim.value
                                            val maxPanX = maxPanOffset(vw, vbW * fitScale, currentScale)
                                            val maxPanY = maxPanOffset(vh, vbH * fitScale, currentScale)
                                            coroutineScope.launch {
                                                panXAnim.snapTo((panXAnim.value + delta.x).coerceIn(-maxPanX, maxPanX))
                                                panYAnim.snapTo((panYAnim.value + delta.y).coerceIn(-maxPanY, maxPanY))
                                            }
                                        }
                                        change.consume()
                                    }
                                }
                            } else {
                                val lifted = event.changes.firstOrNull { !it.pressed && it.previousPressed }
                                if (lifted != null && !isDragging && !sawMultiTouch) {
                                    interactAt(lifted.position, isGlideDrag = false)
                                    lifted.consume()
                                }
                                isDragging = false
                                isStylusDrag = false
                                sawMultiTouch = false
                                lastGlideRegionId = null
                            }
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val vbW = artwork.viewBoxWidth.coerceAtLeast(1f)
                val vbH = artwork.viewBoxHeight.coerceAtLeast(1f)
                val fitScale = min(size.width / vbW, size.height / vbH)
                val effScale = fitScale * scaleAnim.value
                val translateX = size.width / 2f + panXAnim.value - (vbW / 2f) * effScale
                val translateY = size.height / 2f + panYAnim.value - (vbH / 2f) * effScale
                val assignment = uiState.assignment
                val hintRegionId = uiState.activeHintTarget?.region?.id

                withTransform({
                    translate(left = translateX, top = translateY)
                    scale(scaleX = effScale, scaleY = effScale, pivot = Offset.Zero)
                }) {
                    // Pass 1: filled and unfilled polygons.
                    compiled.regions.forEach { compiledRegion ->
                        val isFilled = compiledRegion.region.id in uiState.filledRegionIds
                        val isSelectedColorTarget = !isFilled &&
                            uiState.highlightActiveRegions &&
                            compiledRegion.region.colorNumber == uiState.selectedColorNumber
                        val isHinted = !isFilled && compiledRegion.region.id == hintRegionId

                        val fillColor = when {
                            isFilled -> compiledRegion.color
                            isHinted -> hintStrokeColor.copy(alpha = pulseAlpha * 0.45f)
                            isSelectedColorTarget -> activeHighlightColor
                            else -> unfilledColor
                        }
                        drawPath(path = compiledRegion.composePath, color = fillColor)

                        if (!uiState.isCompleted) {
                            drawPath(
                                path = compiledRegion.composePath,
                                color = when {
                                    isHinted -> hintStrokeColor.copy(alpha = pulseAlpha)
                                    isSelectedColorTarget -> activeBorderColor
                                    else -> borderColor
                                },
                                style = Stroke(
                                    width = when {
                                        isHinted -> 7f
                                        isSelectedColorTarget -> 4.2f
                                        else -> 2.6f
                                    },
                                ),
                            )
                        }
                    }

                    // Pass 2: crisp character / number labels on unfilled regions.
                    if (!uiState.isCompleted && assignment != null) {
                        compiled.regions.forEach { compiledRegion ->
                            val region = compiledRegion.region
                            if (region.id in uiState.filledRegionIds) return@forEach
                            val label = assignment.regionLabels[region.id]?.canvasLabel.orEmpty()
                            if (label.isBlank()) return@forEach

                            val minBound = min(compiledRegion.bounds.width(), compiledRegion.bounds.height())
                            val baseSize = when {
                                label.length <= 1 -> 34f
                                label.length == 2 -> 24f
                                else -> 19f
                            }
                            val textSize = min(baseSize, (minBound * 0.52f).coerceAtLeast(15f))
                            labelPaint.textSize = textSize
                            labelPaint.color = if (region.colorNumber == uiState.selectedColorNumber &&
                                uiState.highlightActiveRegions
                            ) {
                                activeBorderColor.toArgb()
                            } else {
                                labelTextColor.toArgb()
                            }
                            val baselineY = region.labelY - (labelPaint.descent() + labelPaint.ascent()) / 2f
                            drawContext.canvas.nativeCanvas.drawText(
                                label,
                                region.labelX,
                                baselineY,
                                labelPaint,
                            )
                        }
                    }
                }
            }

            if (showFloatingResetZoom) {
                Surface(
                    onClick = onResetZoom,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitScreen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Thu vừa khung",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.wrongTapPill != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(240)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shadowElevation = 4.dp,
                ) {
                    Text(
                        text = uiState.wrongTapPill?.text.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(0.dp))
        }
    }
}

private fun maxPanOffset(
    viewportExtent: Float,
    fittedArtworkExtent: Float,
    zoomScale: Float,
): Float {
    val scaledExtent = fittedArtworkExtent * zoomScale
    return ((scaledExtent - viewportExtent) / 2f).coerceAtLeast(0f) + viewportExtent * 0.25f
}
