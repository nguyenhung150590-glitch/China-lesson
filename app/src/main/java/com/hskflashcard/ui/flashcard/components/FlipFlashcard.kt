package com.hskflashcard.ui.flashcard.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hskflashcard.data.model.VocabWord

@Composable
fun FlipFlashcard(
    word: VocabWord,
    isFlipped: Boolean,
    onFlip: () -> Unit,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    onSpeakExample: () -> Unit,
    isCoverMode: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "flashcard_flip_rotation",
    )

    ElevatedCard(
        onClick = onFlip,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            },
        shape = RoundedCornerShape(if (isCoverMode) 20.dp else 28.dp),
    ) {
        if (rotation <= 90f) {
            FlashcardFront(
                word = word,
                onSpeakNormal = onSpeakNormal,
                onSpeakSlow = onSpeakSlow,
                isCoverMode = isCoverMode,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = 180f
                    },
            ) {
                FlashcardBack(
                    word = word,
                    onSpeakExample = onSpeakExample,
                    isCoverMode = isCoverMode,
                )
            }
        }
    }
}

@Composable
private fun FlashcardFront(
    word: VocabWord,
    onSpeakNormal: () -> Unit,
    onSpeakSlow: () -> Unit,
    isCoverMode: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (isCoverMode) 12.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (isCoverMode) {
            Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        } else {
            Arrangement.SpaceBetween
        },
    ) {
        if (!isCoverMode) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Chạm thẻ để xem nghĩa",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Text(
            text = word.hanzi,
            fontSize = if (isCoverMode) 46.sp else 64.sp,
            lineHeight = if (isCoverMode) 54.sp else 76.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                if (isCoverMode) 8.dp else 12.dp,
                Alignment.CenterHorizontally,
            ),
        ) {
            FilledTonalButton(
                onClick = onSpeakNormal,
                shape = RoundedCornerShape(if (isCoverMode) 12.dp else 16.dp),
                contentPadding = if (isCoverMode) {
                    PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                } else {
                    PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(if (isCoverMode) 16.dp else 18.dp),
                )
                Text(text = if (isCoverMode) " 1.0x" else "  Chuẩn 1.0x")
            }

            OutlinedButton(
                onClick = onSpeakSlow,
                shape = RoundedCornerShape(if (isCoverMode) 12.dp else 16.dp),
                contentPadding = if (isCoverMode) {
                    PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                } else {
                    PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.SlowMotionVideo,
                    contentDescription = null,
                    modifier = Modifier.size(if (isCoverMode) 16.dp else 18.dp),
                )
                Text(text = if (isCoverMode) " 0.65x" else "  Chậm 0.65x")
            }
        }
    }
}

@Composable
private fun FlashcardBack(
    word: VocabWord,
    onSpeakExample: () -> Unit,
    isCoverMode: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(if (isCoverMode) 12.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (isCoverMode) 6.dp else 12.dp),
    ) {
        Text(
            text = word.hanzi,
            style = if (isCoverMode) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = word.pinyin,
            style = if (isCoverMode) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )

        if (!word.hanViet.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    text = "Hán Việt: ${word.hanViet}",
                    style = if (isCoverMode) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(
                        horizontal = if (isCoverMode) 10.dp else 14.dp,
                        vertical = if (isCoverMode) 3.dp else 6.dp,
                    ),
                )
            }
        }

        Text(
            text = word.meaningVi,
            style = if (isCoverMode) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
        )

        if (!isCoverMode) {
            Spacer(modifier = Modifier.height(4.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(4.dp))
        } else {
            HorizontalDivider()
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(if (isCoverMode) 12.dp else 18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(if (isCoverMode) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isCoverMode) 3.dp else 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Ví dụ",
                        style = if (isCoverMode) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(
                        onClick = onSpeakExample,
                        modifier = if (isCoverMode) Modifier.size(28.dp) else Modifier,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Đọc câu ví dụ",
                            modifier = if (isCoverMode) Modifier.size(16.dp) else Modifier,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Text(
                    text = word.exampleHanzi,
                    style = if (isCoverMode) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = word.examplePinyin,
                    style = if (isCoverMode) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = word.exampleVi,
                    style = if (isCoverMode) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (!isCoverMode) {
            Text(
                text = "Chạm để lật lại mặt trước",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
