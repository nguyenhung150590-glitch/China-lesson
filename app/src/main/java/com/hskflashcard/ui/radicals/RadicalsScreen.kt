package com.hskflashcard.ui.radicals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SlowMotionVideo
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hskflashcard.data.model.RadicalItem
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.layout.AdaptiveContentContainer
import com.hskflashcard.ui.layout.AppWindowLayout
import com.hskflashcard.ui.layout.catalogGridColumns
import com.hskflashcard.ui.layout.resolveWindowLayout

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadicalsScreen(
    uiState: RadicalsUiState,
    onBackClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onStrokeCountFilterChange: (Int?) -> Unit,
    onSpeakRadicalNormal: (RadicalItem) -> Unit,
    onSpeakRadicalSlow: (RadicalItem) -> Unit,
    onSpeakTextNormal: (String) -> Unit,
    onPracticeWriting: (RadicalItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val layout = resolveWindowLayout(maxWidth = maxWidth, maxHeight = maxHeight)
        val gridColumns = catalogGridColumns(layout)

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .displayCutoutPadding()
                .imePadding(),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Bộ thủ chữ Hán",
                                style = MaterialTheme.typography.titleLarge,
                            )
                            if (!uiState.isLoading && uiState.errorMessage == null) {
                                Text(
                                    text = "Hiển thị ${uiState.items.size}/${uiState.totalCount} bộ thủ",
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
                        title = "Không thể tải danh sách bộ thủ",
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
                                        Text(text = "Tìm bộ thủ, pinyin, Hán Việt, nghĩa…")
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

                                if (uiState.availableStrokeCounts.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item(key = "stroke_all") {
                                            FilterChip(
                                                selected = uiState.selectedStrokeCount == null,
                                                onClick = { onStrokeCountFilterChange(null) },
                                                label = { Text(text = "Tất cả") },
                                            )
                                        }
                                        items(
                                            items = uiState.availableStrokeCounts,
                                            key = { "stroke_$it" },
                                        ) { count ->
                                            FilterChip(
                                                selected = uiState.selectedStrokeCount == count,
                                                onClick = { onStrokeCountFilterChange(count) },
                                                label = { Text(text = "$count nét") },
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
                                MessageState(
                                    title = if (uiState.totalCount == 0) {
                                        "Chưa có dữ liệu bộ thủ"
                                    } else {
                                        "Không tìm thấy bộ thủ phù hợp"
                                    },
                                    subtitle = if (uiState.totalCount == 0) {
                                        "Hãy nạp tệp radicals.json vào app/src/main/assets/ để học bộ thủ."
                                    } else {
                                        "Thử từ khóa khác hoặc chọn bộ lọc Tất cả."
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
                                        bottom = innerPadding.calculateBottomPadding() + 24.dp,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    gridItems(
                                        items = uiState.items,
                                        key = { it.id },
                                    ) { item ->
                                        RadicalCard(
                                            item = item,
                                            onSpeakNormal = { onSpeakRadicalNormal(item) },
                                            onSpeakSlow = { onSpeakRadicalSlow(item) },
                                            onSpeakExample = onSpeakTextNormal,
                                            onPracticeWriting = { onPracticeWriting(item) },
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
private fun RadicalCard(
    item: RadicalItem,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onSpeakExample: (String) -> Unit,
    onPracticeWriting: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(68.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = item.radical,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (!item.variant.isNullOrBlank()) {
                            Text(
                                text = "(${item.variant})",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.nameVi,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "${item.strokeCount} nét",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Text(
                        text = "${item.pinyin} · Hán Việt: ${item.hanViet}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    Text(
                        text = item.meaningVi,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (item.exampleChars.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Ví dụ:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(end = 2.dp),
                    )
                    item.exampleChars.forEach { exampleChar ->
                        Surface(
                            onClick = { onSpeakExample(exampleChar) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = exampleChar,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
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

                FilledTonalButton(
                    onClick = onPracticeWriting,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(text = "  Tập viết", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
