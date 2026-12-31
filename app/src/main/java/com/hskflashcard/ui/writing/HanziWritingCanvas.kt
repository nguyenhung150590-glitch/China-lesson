package com.hskflashcard.ui.writing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hskflashcard.data.model.WritingBrushMode
import kotlin.math.min

private const val PEN_BASE_WIDTH_RATIO = 0.022f
private const val CALLIGRAPHY_BASE_WIDTH_RATIO = 0.036f
private const val GUIDE_FONT_SIZE_RATIO = 0.72f

private data class HoverCursorState(
    val normalizedPoint: NormalizedStrokePoint,
    val isEraser: Boolean,
)

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HanziWritingCanvas(
    characterKey: Any,
    guideCharacter: String,
    showGuide: Boolean,
    strokes: List<WritingStroke>,
    brushMode: WritingBrushMode,
    stylusOnlyMode: Boolean,
    inkColor: WritingInkColor,
    onStrokeCommitted: (WritingStroke) -> Unit,
    onEraseAt: (NormalizedStrokePoint) -> Unit,
    onStylusDetected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val defaultInkColor = MaterialTheme.colorScheme.onSurface
    val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
    val diagonalLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)
    val guideTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val hoverStrokeColor = MaterialTheme.colorScheme.primary
    val hoverEraserColor = MaterialTheme.colorScheme.error

    val currentBrushMode by rememberUpdatedState(brushMode)
    val currentStylusOnlyMode by rememberUpdatedState(stylusOnlyMode)
    val currentInkColor by rememberUpdatedState(inkColor)
    val currentOnStrokeCommitted by rememberUpdatedState(onStrokeCommitted)
    val currentOnEraseAt by rememberUpdatedState(onEraseAt)
    val currentOnStylusDetected by rememberUpdatedState(onStylusDetected)

    var canvasSizePx by remember { mutableStateOf(0f) }
    var activeStroke by remember(characterKey) { mutableStateOf<WritingStroke?>(null) }
    var hoverState by remember(characterKey) { mutableStateOf<HoverCursorState?>(null) }

    val reusablePath = remember { Path() }
    val straightDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f) }
    val diagonalDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 12f), 0f) }

    Surface(
        modifier = modifier.aspectRatio(1f),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val guideFontSize = with(density) {
                (min(constraints.maxWidth, constraints.maxHeight) * GUIDE_FONT_SIZE_RATIO).toSp()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        canvasSizePx = min(size.width, size.height).toFloat()
                    }
                    .pointerInput(characterKey) {
                        var activePointerId: PointerId? = null
                        var activeIsErasing = false
                        var workingPoints: MutableList<NormalizedStrokePoint>? = null
                        var workingBrushMode = WritingBrushMode.CALLIGRAPHY
                        var workingInkColor = WritingInkColor.DEFAULT
                        var workingIsStylus = false

                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val sizePx = canvasSizePx

                                if (event.changes.any { it.type == PointerType.Stylus }) {
                                    currentOnStylusDetected()
                                }

                                val currentId = activePointerId
                                if (currentId == null) {
                                    val startChange = event.changes.firstOrNull { change ->
                                        if (!change.pressed) return@firstOrNull false
                                        val inputType = change.type.toWritingPointerInputType()
                                        WritingStrokeEngine.isEraser(inputType) ||
                                            WritingStrokeEngine.shouldAcceptDrawing(
                                                pointerType = inputType,
                                                stylusOnlyMode = currentStylusOnlyMode,
                                            )
                                    }

                                    if (startChange != null) {
                                        val inputType = startChange.type.toWritingPointerInputType()
                                        activePointerId = startChange.id
                                        hoverState = null
                                        startChange.consume()

                                        if (WritingStrokeEngine.isEraser(inputType)) {
                                            activeIsErasing = true
                                            workingPoints = null
                                            activeStroke = null
                                            startChange.historical.forEach { historical ->
                                                currentOnEraseAt(
                                                    WritingStrokeEngine.normalizePoint(
                                                        xPx = historical.position.x,
                                                        yPx = historical.position.y,
                                                        canvasSizePx = sizePx,
                                                        pressure = startChange.pressure,
                                                        timestampMillis = historical.uptimeMillis,
                                                    ),
                                                )
                                            }
                                            currentOnEraseAt(
                                                WritingStrokeEngine.normalizePoint(
                                                    xPx = startChange.position.x,
                                                    yPx = startChange.position.y,
                                                    canvasSizePx = sizePx,
                                                    pressure = startChange.pressure,
                                                    timestampMillis = startChange.uptimeMillis,
                                                ),
                                            )
                                        } else {
                                            activeIsErasing = false
                                            workingBrushMode = currentBrushMode
                                            workingInkColor = currentInkColor
                                            workingIsStylus = inputType == WritingPointerInputType.STYLUS
                                            val initialPoint = WritingStrokeEngine.normalizePoint(
                                                xPx = startChange.position.x,
                                                yPx = startChange.position.y,
                                                canvasSizePx = sizePx,
                                                pressure = startChange.pressure,
                                                timestampMillis = startChange.uptimeMillis,
                                            )
                                            val initialPoints = mutableListOf(initialPoint)
                                            workingPoints = initialPoints
                                            activeStroke = WritingStroke(
                                                points = initialPoints.toList(),
                                                brushMode = workingBrushMode,
                                                inkColor = workingInkColor,
                                                isStylus = workingIsStylus,
                                            )
                                        }
                                    } else {
                                        // Handle stylus/eraser hover cursor without consuming touch scrolling.
                                        val hoverChange = event.changes.firstOrNull { change ->
                                            !change.pressed &&
                                                (change.type == PointerType.Stylus ||
                                                    change.type == PointerType.Eraser)
                                        }
                                        hoverState = when {
                                            event.type == PointerEventType.Exit -> null
                                            hoverChange != null &&
                                                (event.type == PointerEventType.Enter ||
                                                    event.type == PointerEventType.Move) -> {
                                                HoverCursorState(
                                                    normalizedPoint = WritingStrokeEngine.normalizePoint(
                                                        xPx = hoverChange.position.x,
                                                        yPx = hoverChange.position.y,
                                                        canvasSizePx = sizePx,
                                                        pressure = hoverChange.pressure,
                                                        timestampMillis = hoverChange.uptimeMillis,
                                                    ),
                                                    isEraser = hoverChange.type == PointerType.Eraser,
                                                )
                                            }
                                            else -> hoverState
                                        }
                                    }
                                } else {
                                    val trackedChange = event.changes.firstOrNull { it.id == currentId }
                                    if (trackedChange == null) {
                                        if (!activeIsErasing) {
                                            workingPoints?.takeIf { it.isNotEmpty() }?.let { pts ->
                                                currentOnStrokeCommitted(
                                                    WritingStroke(
                                                        points = pts.toList(),
                                                        brushMode = workingBrushMode,
                                                        inkColor = workingInkColor,
                                                        isStylus = workingIsStylus,
                                                    ),
                                                )
                                            }
                                        }
                                        activePointerId = null
                                        activeIsErasing = false
                                        workingPoints = null
                                        activeStroke = null
                                    } else {
                                        trackedChange.consume()
                                        if (activeIsErasing) {
                                            trackedChange.historical.forEach { historical ->
                                                currentOnEraseAt(
                                                    WritingStrokeEngine.normalizePoint(
                                                        xPx = historical.position.x,
                                                        yPx = historical.position.y,
                                                        canvasSizePx = sizePx,
                                                        pressure = trackedChange.pressure,
                                                        timestampMillis = historical.uptimeMillis,
                                                    ),
                                                )
                                            }
                                            currentOnEraseAt(
                                                WritingStrokeEngine.normalizePoint(
                                                    xPx = trackedChange.position.x,
                                                    yPx = trackedChange.position.y,
                                                    canvasSizePx = sizePx,
                                                    pressure = trackedChange.pressure,
                                                    timestampMillis = trackedChange.uptimeMillis,
                                                ),
                                            )
                                            if (!trackedChange.pressed) {
                                                activePointerId = null
                                                activeIsErasing = false
                                            }
                                        } else {
                                            val points = workingPoints
                                            if (points != null) {
                                                val prevPressure = points.lastOrNull()?.pressure
                                                    ?: trackedChange.pressure
                                                val historicalChanges = trackedChange.historical
                                                val historicalCount = historicalChanges.size
                                                historicalChanges.forEachIndexed { index, historical ->
                                                    val fraction = (index + 1f) / (historicalCount + 1f)
                                                    val interpolatedPressure =
                                                        prevPressure + (trackedChange.pressure - prevPressure) * fraction
                                                    val candidate = WritingStrokeEngine.normalizePoint(
                                                        xPx = historical.position.x,
                                                        yPx = historical.position.y,
                                                        canvasSizePx = sizePx,
                                                        pressure = interpolatedPressure,
                                                        timestampMillis = historical.uptimeMillis,
                                                    )
                                                    if (WritingStrokeEngine.shouldAppendPoint(points.lastOrNull(), candidate)) {
                                                        points.add(candidate)
                                                    }
                                                }

                                                val endCandidate = WritingStrokeEngine.normalizePoint(
                                                    xPx = trackedChange.position.x,
                                                    yPx = trackedChange.position.y,
                                                    canvasSizePx = sizePx,
                                                    pressure = trackedChange.pressure,
                                                    timestampMillis = trackedChange.uptimeMillis,
                                                )
                                                if (WritingStrokeEngine.shouldAppendPoint(points.lastOrNull(), endCandidate)) {
                                                    points.add(endCandidate)
                                                }

                                                if (trackedChange.pressed) {
                                                    activeStroke = WritingStroke(
                                                        points = points.toList(),
                                                        brushMode = workingBrushMode,
                                                        inkColor = workingInkColor,
                                                        isStylus = workingIsStylus,
                                                    )
                                                } else {
                                                    if (points.isNotEmpty()) {
                                                        currentOnStrokeCommitted(
                                                            WritingStroke(
                                                                points = points.toList(),
                                                                brushMode = workingBrushMode,
                                                                inkColor = workingInkColor,
                                                                isStylus = workingIsStylus,
                                                            ),
                                                        )
                                                    }
                                                    activePointerId = null
                                                    workingPoints = null
                                                    activeStroke = null
                                                }
                                            } else if (!trackedChange.pressed) {
                                                activePointerId = null
                                                activeStroke = null
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (showGuide && guideCharacter.isNotEmpty()) {
                    Text(
                        text = guideCharacter,
                        fontSize = guideFontSize,
                        fontWeight = FontWeight.Normal,
                        color = guideTextColor,
                    )
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val side = min(size.width, size.height)
                    if (side <= 0f) return@Canvas

                    drawMiZiGeGrid(
                        side = side,
                        straightColor = gridLineColor,
                        diagonalColor = diagonalLineColor,
                        straightDashEffect = straightDashEffect,
                        diagonalDashEffect = diagonalDashEffect,
                    )

                    strokes.forEach { stroke ->
                        drawWritingStroke(
                            stroke = stroke,
                            side = side,
                            color = stroke.inkColor.resolveColor(defaultInkColor),
                            reusablePath = reusablePath,
                        )
                    }

                    activeStroke?.let { stroke ->
                        drawWritingStroke(
                            stroke = stroke,
                            side = side,
                            color = stroke.inkColor.resolveColor(defaultInkColor),
                            reusablePath = reusablePath,
                        )
                    }

                    if (activeStroke == null) {
                        hoverState?.let { hover ->
                            val center = Offset(
                                x = hover.normalizedPoint.x * side,
                                y = hover.normalizedPoint.y * side,
                            )
                            val radius = if (hover.isEraser) side * 0.036f else side * 0.014f
                            val cursorColor = if (hover.isEraser) hoverEraserColor else hoverStrokeColor
                            if (hover.isEraser) {
                                drawCircle(
                                    color = cursorColor.copy(alpha = 0.7f),
                                    radius = radius,
                                    center = center,
                                    style = Stroke(width = 2.5f),
                                )
                            } else {
                                drawCircle(
                                    color = cursorColor.copy(alpha = 0.55f),
                                    radius = radius,
                                    center = center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMiZiGeGrid(
    side: Float,
    straightColor: Color,
    diagonalColor: Color,
    straightDashEffect: PathEffect,
    diagonalDashEffect: PathEffect,
) {
    val half = side / 2f
    drawLine(
        color = straightColor,
        start = Offset(0f, half),
        end = Offset(side, half),
        strokeWidth = 2f,
        pathEffect = straightDashEffect,
    )
    drawLine(
        color = straightColor,
        start = Offset(half, 0f),
        end = Offset(half, side),
        strokeWidth = 2f,
        pathEffect = straightDashEffect,
    )
    drawLine(
        color = diagonalColor,
        start = Offset(0f, 0f),
        end = Offset(side, side),
        strokeWidth = 1.5f,
        pathEffect = diagonalDashEffect,
    )
    drawLine(
        color = diagonalColor,
        start = Offset(side, 0f),
        end = Offset(0f, side),
        strokeWidth = 1.5f,
        pathEffect = diagonalDashEffect,
    )
}

private fun DrawScope.drawWritingStroke(
    stroke: WritingStroke,
    side: Float,
    color: Color,
    reusablePath: Path,
) {
    val points = stroke.points
    if (points.isEmpty()) return

    val baseWidthPx = side * when (stroke.brushMode) {
        WritingBrushMode.PEN -> PEN_BASE_WIDTH_RATIO
        WritingBrushMode.CALLIGRAPHY -> CALLIGRAPHY_BASE_WIDTH_RATIO
    }

    if (points.size == 1) {
        val single = points[0]
        val dotWidth = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = baseWidthPx,
            brushMode = stroke.brushMode,
            pressure = single.pressure,
            normalizedVelocity = 0f,
            isStylus = stroke.isStylus,
        )
        drawCircle(
            color = color,
            radius = dotWidth / 2f,
            center = Offset(single.x * side, single.y * side),
        )
        return
    }

    if (stroke.brushMode == WritingBrushMode.PEN) {
        reusablePath.reset()
        val first = points[0]
        reusablePath.moveTo(first.x * side, first.y * side)
        for (i in 1 until points.lastIndex) {
            val current = points[i]
            val next = points[i + 1]
            val midX = (current.x + next.x) * 0.5f * side
            val midY = (current.y + next.y) * 0.5f * side
            reusablePath.quadraticTo(current.x * side, current.y * side, midX, midY)
        }
        val last = points.last()
        reusablePath.lineTo(last.x * side, last.y * side)
        drawPath(
            path = reusablePath,
            color = color,
            style = Stroke(
                width = baseWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        return
    }

    // Calligraphy mode renders each quadratic segment with smoothed pressure/velocity width.
    var prevAnchorX = points[0].x * side
    var prevAnchorY = points[0].y * side
    var previousWidth: Float? = null

    for (i in 1 until points.size) {
        val prev = points[i - 1]
        val current = points[i]
        val endX: Float
        val endY: Float
        if (i < points.lastIndex) {
            val next = points[i + 1]
            endX = (current.x + next.x) * 0.5f * side
            endY = (current.y + next.y) * 0.5f * side
        } else {
            endX = current.x * side
            endY = current.y * side
        }

        val velocity = WritingStrokeEngine.computeNormalizedVelocity(prev, current)
        val widthPx = WritingStrokeEngine.computeStrokeWidthPx(
            baseWidthPx = baseWidthPx,
            brushMode = WritingBrushMode.CALLIGRAPHY,
            pressure = (prev.pressure + current.pressure) * 0.5f,
            normalizedVelocity = velocity,
            isStylus = stroke.isStylus,
            previousWidthPx = previousWidth,
        )
        previousWidth = widthPx

        reusablePath.reset()
        reusablePath.moveTo(prevAnchorX, prevAnchorY)
        reusablePath.quadraticTo(current.x * side, current.y * side, endX, endY)
        drawPath(
            path = reusablePath,
            color = color,
            style = Stroke(
                width = widthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        prevAnchorX = endX
        prevAnchorY = endY
    }
}

private fun PointerType.toWritingPointerInputType(): WritingPointerInputType = when (this) {
    PointerType.Touch -> WritingPointerInputType.TOUCH
    PointerType.Stylus -> WritingPointerInputType.STYLUS
    PointerType.Eraser -> WritingPointerInputType.ERASER
    else -> WritingPointerInputType.OTHER
}

fun WritingInkColor.resolveColor(defaultColor: Color): Color = when (this) {
    WritingInkColor.DEFAULT -> defaultColor
    WritingInkColor.CRIMSON -> Color(0xFFC62828)
    WritingInkColor.INK_BLUE -> Color(0xFF1565C0)
}
