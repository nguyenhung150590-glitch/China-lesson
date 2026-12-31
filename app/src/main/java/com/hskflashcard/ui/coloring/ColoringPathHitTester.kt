package com.hskflashcard.ui.coloring

import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Region
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.hskflashcard.data.model.ColorRegion
import com.hskflashcard.data.model.ColoringArtwork
import kotlin.math.min
import kotlin.math.roundToInt

data class CompiledColorRegion(
    val region: ColorRegion,
    val composePath: Path,
    val hitRegion: Region,
    val bounds: RectF,
    val color: Color,
)

data class CompiledColoringArtwork(
    val artwork: ColoringArtwork,
    val regions: List<CompiledColorRegion>,
    val paletteColors: Map<Int, Color>,
) {
    fun findRegionAt(viewBoxX: Float, viewBoxY: Float): ColorRegion? {
        val x = viewBoxX.roundToInt()
        val y = viewBoxY.roundToInt()
        for (index in regions.lastIndex downTo 0) {
            val compiled = regions[index]
            if (compiled.hitRegion.contains(x, y)) {
                return compiled.region
            }
        }
        return null
    }
}

fun parseHexColor(
    hex: String?,
    fallback: Color = Color(0xFF9E9E9E),
): Color {
    val clean = hex?.trim()?.removePrefix("#").orEmpty()
    val parsedLong = when (clean.length) {
        6 -> clean.toLongOrNull(16)?.let { 0xFF000000L or it }
        8 -> clean.toLongOrNull(16)
        else -> null
    } ?: return fallback
    return Color(parsedLong)
}

fun contrastColorOn(background: Color): Color =
    if (background.luminance() > 0.52f) Color(0xFF1F2328) else Color(0xFFFDFDFD)

fun compileColoringArtwork(artwork: ColoringArtwork): CompiledColoringArtwork {
    val paletteColors = artwork.palette.associate { item ->
        item.number to parseHexColor(item.colorHex)
    }
    val clipRegion = Region(
        0,
        0,
        artwork.viewBoxWidth.roundToInt().coerceAtLeast(1),
        artwork.viewBoxHeight.roundToInt().coerceAtLeast(1),
    )

    val compiledRegions = artwork.regions.mapNotNull { region ->
        val androidPath: AndroidPath = try {
            PathParser.createPathFromPathData(region.pathData) ?: return@mapNotNull null
        } catch (_: RuntimeException) {
            return@mapNotNull null
        }

        val hitRegion = Region()
        hitRegion.setPath(androidPath, clipRegion)
        val bounds = RectF(hitRegion.bounds)

        CompiledColorRegion(
            region = region,
            composePath = androidPath.asComposePath(),
            hitRegion = hitRegion,
            bounds = bounds,
            color = paletteColors[region.colorNumber] ?: Color(0xFF9E9E9E),
        )
    }

    return CompiledColoringArtwork(
        artwork = artwork,
        regions = compiledRegions,
        paletteColors = paletteColors,
    )
}

@Composable
fun ColoringArtworkPreview(
    artwork: ColoringArtwork,
    filledRegionIds: Set<String>,
    isUnlocked: Boolean,
    isCompleted: Boolean,
    modifier: Modifier = Modifier,
) {
    val compiled = remember(artwork) { compileColoringArtwork(artwork) }
    val unfilledBaseColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val strokeColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isUnlocked) 0.7f else 0.45f)
    val lockedScrimColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val vbWidth = artwork.viewBoxWidth.coerceAtLeast(1f)
            val vbHeight = artwork.viewBoxHeight.coerceAtLeast(1f)
            val fitScale = min(size.width / vbWidth, size.height / vbHeight)
            val leftOffset = (size.width - vbWidth * fitScale) / 2f
            val topOffset = (size.height - vbHeight * fitScale) / 2f

            withTransform({
                translate(left = leftOffset, top = topOffset)
                scale(scaleX = fitScale, scaleY = fitScale, pivot = Offset.Zero)
            }) {
                compiled.regions.forEach { compiledRegion ->
                    val isFilled = isUnlocked && compiledRegion.region.id in filledRegionIds
                    val fillColor = when {
                        isFilled -> compiledRegion.color
                        !isUnlocked -> compiledRegion.color.copy(alpha = 0.16f)
                        else -> unfilledBaseColor
                    }
                    drawPath(path = compiledRegion.composePath, color = fillColor)
                    if (!isCompleted) {
                        drawPath(
                            path = compiledRegion.composePath,
                            color = strokeColor,
                            style = Stroke(width = 4f),
                        )
                    }
                }
            }
        }

        if (!isUnlocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(lockedScrimColor),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    tonalElevation = 2.dp,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Tranh đang khóa",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
