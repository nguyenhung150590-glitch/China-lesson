package com.hskflashcard.ui.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class AppWindowLayout {
    COVER,
    COMPACT,
    MEDIUM,
    EXPANDED,
}

const val COVER_MAX_WIDTH_DP = 500
const val COVER_MAX_HEIGHT_DP = 480
const val COMPACT_MAX_WIDTH_DP = 600
const val MEDIUM_MAX_WIDTH_DP = 840
const val DEFAULT_CONTENT_MAX_WIDTH_DP = 840
const val NARROW_COMPACT_MAX_WIDTH_DP = 380

fun resolveWindowLayout(
    widthDp: Int,
    heightDp: Int,
): AppWindowLayout = when {
    widthDp < COVER_MAX_WIDTH_DP && heightDp < COVER_MAX_HEIGHT_DP -> AppWindowLayout.COVER
    widthDp < COMPACT_MAX_WIDTH_DP -> AppWindowLayout.COMPACT
    widthDp < MEDIUM_MAX_WIDTH_DP -> AppWindowLayout.MEDIUM
    else -> AppWindowLayout.EXPANDED
}

fun resolveWindowLayout(
    maxWidth: Dp,
    maxHeight: Dp,
): AppWindowLayout = when {
    maxWidth < COVER_MAX_WIDTH_DP.dp && maxHeight < COVER_MAX_HEIGHT_DP.dp -> AppWindowLayout.COVER
    maxWidth < COMPACT_MAX_WIDTH_DP.dp -> AppWindowLayout.COMPACT
    maxWidth < MEDIUM_MAX_WIDTH_DP.dp -> AppWindowLayout.MEDIUM
    else -> AppWindowLayout.EXPANDED
}

fun homeLessonColumns(layout: AppWindowLayout): Int = when (layout) {
    AppWindowLayout.COVER -> 1
    AppWindowLayout.COMPACT -> 1
    AppWindowLayout.MEDIUM -> 2
    AppWindowLayout.EXPANDED -> 3
}

fun catalogGridColumns(layout: AppWindowLayout): Int = when (layout) {
    AppWindowLayout.EXPANDED -> 2
    AppWindowLayout.COVER,
    AppWindowLayout.COMPACT,
    AppWindowLayout.MEDIUM,
    -> 1
}

fun coloringGalleryColumns(layout: AppWindowLayout): Int = when (layout) {
    AppWindowLayout.COVER -> 1
    AppWindowLayout.COMPACT -> 2
    AppWindowLayout.MEDIUM -> 2
    AppWindowLayout.EXPANDED -> 3
}

fun supportsSplitFlashcardScratchpad(layout: AppWindowLayout): Boolean =
    layout == AppWindowLayout.EXPANDED

fun supportsSplitColoringWorkspace(layout: AppWindowLayout): Boolean =
    layout == AppWindowLayout.EXPANDED

fun shouldUseQuizTwoByTwoGrid(layout: AppWindowLayout): Boolean =
    layout == AppWindowLayout.COVER || layout == AppWindowLayout.EXPANDED

fun isNarrowCompactWidth(widthDp: Int): Boolean =
    widthDp <= NARROW_COMPACT_MAX_WIDTH_DP

@Composable
fun rememberAppWindowLayout(): AppWindowLayout {
    val configuration = LocalConfiguration.current
    return resolveWindowLayout(
        widthDp = configuration.screenWidthDp,
        heightDp = configuration.screenHeightDp,
    )
}

@Composable
fun AdaptiveContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = DEFAULT_CONTENT_MAX_WIDTH_DP.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
            content = content,
        )
    }
}
