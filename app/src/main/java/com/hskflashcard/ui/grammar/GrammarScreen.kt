package com.hskflashcard.ui.grammar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hskflashcard.ui.components.LoadingState
import com.hskflashcard.ui.components.MessageState
import com.hskflashcard.ui.components.TtsStatusBanner
import com.hskflashcard.ui.grammar.components.GrammarCard
import com.hskflashcard.ui.layout.AdaptiveContentContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrammarScreen(
    uiState: GrammarUiState,
    onBackClick: () -> Unit,
    onToggleExpanded: (String) -> Unit,
    onToggleUnderstood: (String) -> Unit,
    onSpeakExample: (String) -> Unit,
    onSpeakExampleSlow: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.lessonNumber > 0) {
                            "Ngữ pháp · Bài ${uiState.lessonNumber}"
                        } else {
                            "Ngữ pháp"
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
                    if (!uiState.isLoading && !uiState.isNotFound && uiState.totalCount > 0) {
                        Surface(
                            modifier = Modifier.padding(end = 12.dp),
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = "${uiState.understoodCount}/${uiState.totalCount} đã hiểu",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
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
                    title = "Không thể tải ngữ pháp",
                    subtitle = uiState.errorMessage,
                    actionLabel = "Quay lại",
                    onAction = onBackClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.items.isEmpty() -> {
                MessageState(
                    title = "Chưa có điểm ngữ pháp",
                    subtitle = "Bài học này chưa có dữ liệu ngữ pháp.",
                    actionLabel = "Quay lại",
                    onAction = onBackClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            else -> {
                AdaptiveContentContainer(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = innerPadding.calculateTopPadding() + 12.dp,
                            bottom = innerPadding.calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "tts_banner") {
                            TtsStatusBanner(ttsStatus = uiState.ttsStatus)
                        }

                        items(
                            items = uiState.items,
                            key = { it.grammar.id },
                        ) { item ->
                            GrammarCard(
                                item = item,
                                onToggleExpanded = { onToggleExpanded(item.grammar.id) },
                                onToggleUnderstood = { onToggleUnderstood(item.grammar.id) },
                                onSpeakExample = onSpeakExample,
                                onSpeakExampleSlow = onSpeakExampleSlow,
                            )
                        }
                    }
                }
            }
        }
    }
}
