package com.hskflashcard.ui.writing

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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hskflashcard.data.model.WritingBrushMode
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.theme.extendedColors

private val WIDE_LAYOUT_BREAKPOINT = 720.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WritingPadScreen(
    uiState: WritingPadUiState,
    onBackClick: () -> Unit,
    onSelectCharacter: (Int) -> Unit,
    onStrokeCommitted: (WritingStroke) -> Unit,
    onEraseAt: (NormalizedStrokePoint) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onToggleGuide: () -> Unit,
    onToggleBrushMode: () -> Unit,
    onSetStylusOnlyMode: (Boolean) -> Unit,
    onSetInkColor: (WritingInkColor) -> Unit,
    onStylusDetected: () -> Unit,
    onAcceptStylusOnlySuggestion: () -> Unit,
    onDismissStylusOnlySuggestion: () -> Unit,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Tập viết chữ Hán",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (uiState.target.hanzi.isNotBlank()) {
                            Text(
                                text = uiState.target.hanzi,
                                style = MaterialTheme.typography.labelMedium,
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        if (uiState.characters.isEmpty()) {
            MessageState(
                title = "Không có chữ Hán để tập viết",
                actionLabel = "Quay lại",
                onAction = onBackClick,
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            val isWideLayout = maxWidth >= WIDE_LAYOUT_BREAKPOINT
            if (isWideLayout) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (uiState.showStylusOnlySuggestion) {
                            StylusSuggestionBanner(
                                onEnableStylusOnly = onAcceptStylusOnlySuggestion,
                                onDismiss = onDismissStylusOnlySuggestion,
                                modifier = Modifier.widthIn(max = 560.dp),
                            )
                        }
                        HanziWritingCanvas(
                            characterKey = "${uiState.target.hanzi}_${uiState.selectedCharIndex}",
                            guideCharacter = uiState.currentCharacter,
                            showGuide = uiState.showGuide,
                            strokes = uiState.currentStrokes,
                            brushMode = uiState.brushMode,
                            stylusOnlyMode = uiState.stylusOnlyMode,
                            inkColor = uiState.inkColor,
                            onStrokeCommitted = onStrokeCommitted,
                            onEraseAt = onEraseAt,
                            onStylusDetected = onStylusDetected,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(max = 560.dp),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TtsStatusBanner(ttsStatus = uiState.ttsStatus)
                        WritingWordInfoCard(
                            target = uiState.target,
                            onSpeakNormal = onSpeakNormal,
                            onSpeakSlow = onSpeakSlow,
                        )
                        if (uiState.hasMultipleCharacters) {
                            CharacterSelectorSection(
                                characters = uiState.characters,
                                selectedIndex = uiState.selectedCharIndex,
                                strokesByCharIndex = uiState.strokesByCharIndex,
                                onSelectCharacter = onSelectCharacter,
                            )
                        }
                        WritingToolbarCard(
                            uiState = uiState,
                            onUndo = onUndo,
                            onClear = onClear,
                            onToggleGuide = onToggleGuide,
                            onToggleBrushMode = onToggleBrushMode,
                            onSetStylusOnlyMode = onSetStylusOnlyMode,
                            onSetInkColor = onSetInkColor,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TtsStatusBanner(ttsStatus = uiState.ttsStatus)
                    WritingWordInfoCard(
                        target = uiState.target,
                        onSpeakNormal = onSpeakNormal,
                        onSpeakSlow = onSpeakSlow,
                    )
                    if (uiState.hasMultipleCharacters) {
                        CharacterSelectorSection(
                            characters = uiState.characters,
                            selectedIndex = uiState.selectedCharIndex,
                            strokesByCharIndex = uiState.strokesByCharIndex,
                            onSelectCharacter = onSelectCharacter,
                        )
                    }
                    if (uiState.showStylusOnlySuggestion) {
                        StylusSuggestionBanner(
                            onEnableStylusOnly = onAcceptStylusOnlySuggestion,
                            onDismiss = onDismissStylusOnlySuggestion,
                        )
                    }
                    HanziWritingCanvas(
                        characterKey = "${uiState.target.hanzi}_${uiState.selectedCharIndex}",
                        guideCharacter = uiState.currentCharacter,
                        showGuide = uiState.showGuide,
                        strokes = uiState.currentStrokes,
                        brushMode = uiState.brushMode,
                        stylusOnlyMode = uiState.stylusOnlyMode,
                        inkColor = uiState.inkColor,
                        onStrokeCommitted = onStrokeCommitted,
                        onEraseAt = onEraseAt,
                        onStylusDetected = onStylusDetected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp),
                    )
                    WritingToolbarCard(
                        uiState = uiState,
                        onUndo = onUndo,
                        onClear = onClear,
                        onToggleGuide = onToggleGuide,
                        onToggleBrushMode = onToggleBrushMode,
                        onSetStylusOnlyMode = onSetStylusOnlyMode,
                        onSetInkColor = onSetInkColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun WritingWordInfoCard(
    target: WritingTarget,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = target.hanzi,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    if (target.pinyin.isNotBlank()) {
                        Text(
                            text = target.pinyin,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (!target.hanViet.isNullOrBlank()) {
                        Text(
                            text = "Hán Việt: ${target.hanViet}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                target.strokeCount?.takeIf { it > 0 }?.let { count ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = "$count nét",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (target.meaningVi.isNotBlank()) {
                Text(
                    text = target.meaningVi,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onSpeakNormal,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = "  1.0x", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onSpeakSlow,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SlowMotionVideo,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = "  0.65x", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterSelectorSection(
    characters: List<String>,
    selectedIndex: Int,
    strokesByCharIndex: Map<Int, List<WritingStroke>>,
    onSelectCharacter: (Int) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Chọn chữ để tập viết",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            characters.forEachIndexed { index, ch ->
                val strokeCount = strokesByCharIndex[index]?.size ?: 0
                FilterChip(
                    selected = index == selectedIndex,
                    onClick = { onSelectCharacter(index) },
                    label = {
                        Text(
                            text = if (strokeCount > 0) "$ch ($strokeCount)" else ch,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun StylusSuggestionBanner(
    onEnableStylusOnly: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extendedColors = MaterialTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = extendedColors.warningContainer,
        contentColor = extendedColors.onWarningContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = extendedColors.warning,
            )
            Text(
                text = "Đã phát hiện bút · Bật chống tì tay",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onEnableStylusOnly),
            )
            FilledTonalButton(
                onClick = onEnableStylusOnly,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(text = "Bật", style = MaterialTheme.typography.labelMedium)
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Bỏ qua gợi ý",
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WritingToolbarCard(
    uiState: WritingPadUiState,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onToggleGuide: () -> Unit,
    onToggleBrushMode: () -> Unit,
    onSetStylusOnlyMode: (Boolean) -> Unit,
    onSetInkColor: (WritingInkColor) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onUndo,
                    enabled = uiState.canUndo,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text = "  Hoàn tác")
                }
                OutlinedButton(
                    onClick = onClear,
                    enabled = uiState.canClear,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text = "  Xóa hết")
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = uiState.showGuide,
                    onClick = onToggleGuide,
                    leadingIcon = {
                        Icon(
                            imageVector = if (uiState.showGuide) {
                                Icons.Rounded.Visibility
                            } else {
                                Icons.Rounded.VisibilityOff
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(text = "Chữ mẫu") },
                )

                FilterChip(
                    selected = uiState.brushMode == WritingBrushMode.CALLIGRAPHY,
                    onClick = onToggleBrushMode,
                    leadingIcon = {
                        Icon(
                            imageVector = if (uiState.brushMode == WritingBrushMode.CALLIGRAPHY) {
                                Icons.Rounded.Brush
                            } else {
                                Icons.Rounded.Edit
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = if (uiState.brushMode == WritingBrushMode.CALLIGRAPHY) {
                                "Bút lông"
                            } else {
                                "Bút thường"
                            },
                        )
                    },
                )

                FilterChip(
                    selected = uiState.stylusOnlyMode,
                    onClick = { onSetStylusOnlyMode(!uiState.stylusOnlyMode) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PanTool,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(text = "Chỉ nhận bút") },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Màu mực",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val defaultColor = MaterialTheme.colorScheme.onSurface
                    WritingInkColor.entries.forEach { colorOption ->
                        val isSelected = uiState.inkColor == colorOption
                        val resolvedColor = colorOption.resolveColor(defaultColor)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary),
                                            CircleShape,
                                        )
                                    } else {
                                        Modifier.border(
                                            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            CircleShape,
                                        )
                                    },
                                )
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(resolvedColor)
                                .clickable(
                                    role = Role.RadioButton,
                                    onClick = { onSetInkColor(colorOption) },
                                ),
                        )
                    }
                }
            }
        }
    }
}
