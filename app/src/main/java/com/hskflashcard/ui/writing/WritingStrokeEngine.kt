package com.hskflashcard.ui.writing

import com.hskflashcard.data.model.WritingBrushMode
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class WritingPointerInputType {
    TOUCH,
    STYLUS,
    ERASER,
    OTHER,
}

enum class WritingInkColor(val label: String) {
    DEFAULT("Mặc định"),
    CRIMSON("Đỏ son"),
    INK_BLUE("Xanh mực"),
}

data class NormalizedStrokePoint(
    val x: Float,
    val y: Float,
    val pressure: Float = WritingStrokeEngine.DEFAULT_PRESSURE,
    val timestampMillis: Long = 0L,
)

data class WritingStroke(
    val points: List<NormalizedStrokePoint>,
    val brushMode: WritingBrushMode,
    val inkColor: WritingInkColor,
    val isStylus: Boolean = false,
)

/**
 * Pure Kotlin stroke engine for the Mi-zi-ge (米字格) writing pad.
 * Keeps coordinate normalization, palm rejection, pressure/velocity sizing, undo/clear,
 * and eraser hit-testing independent of Android/Compose so they can be unit-tested on JVM.
 */
object WritingStrokeEngine {
    const val DEFAULT_PRESSURE = 0.5f
    const val MIN_NORMALIZED_POINT_DISTANCE = 0.0025f
    const val DEFAULT_ERASER_RADIUS_NORMALIZED = 0.045f

    private const val MIN_STYLUS_PRESSURE = 0.05f
    private const val MAX_STYLUS_PRESSURE = 1.0f
    private const val MIN_CALLIGRAPHY_STYLUS_FACTOR = 0.42f
    private const val MAX_CALLIGRAPHY_STYLUS_FACTOR = 1.45f
    private const val MIN_CALLIGRAPHY_TOUCH_FACTOR = 0.60f
    private const val MAX_CALLIGRAPHY_TOUCH_FACTOR = 1.22f
    private const val MAX_VELOCITY_FOR_TAPER = 3.2f

    private val IGNORED_PRACTICE_CHARS = setOf(
        ' ', '\t', '\n', '\r',
        '，', '。', '？', '！', '、', '：', '；',
        '.', ',', '?', '!', '/', '-', '(', ')', '（', '）',
    )

    fun normalizePoint(
        xPx: Float,
        yPx: Float,
        canvasSizePx: Float,
        pressure: Float = DEFAULT_PRESSURE,
        timestampMillis: Long = 0L,
    ): NormalizedStrokePoint {
        val safePressure = if (pressure.isNaN() || pressure <= 0f) {
            DEFAULT_PRESSURE
        } else {
            pressure.coerceIn(MIN_STYLUS_PRESSURE, MAX_STYLUS_PRESSURE)
        }
        if (canvasSizePx <= 0f || xPx.isNaN() || yPx.isNaN()) {
            return NormalizedStrokePoint(
                x = 0.5f,
                y = 0.5f,
                pressure = safePressure,
                timestampMillis = timestampMillis,
            )
        }
        return NormalizedStrokePoint(
            x = (xPx / canvasSizePx).coerceIn(0f, 1f),
            y = (yPx / canvasSizePx).coerceIn(0f, 1f),
            pressure = safePressure,
            timestampMillis = timestampMillis,
        )
    }

    fun shouldAcceptDrawing(
        pointerType: WritingPointerInputType,
        stylusOnlyMode: Boolean,
    ): Boolean = when (pointerType) {
        WritingPointerInputType.STYLUS -> true
        WritingPointerInputType.TOUCH -> !stylusOnlyMode
        WritingPointerInputType.ERASER -> false
        WritingPointerInputType.OTHER -> !stylusOnlyMode
    }

    fun isEraser(pointerType: WritingPointerInputType): Boolean =
        pointerType == WritingPointerInputType.ERASER

    fun shouldIgnorePointer(
        pointerType: WritingPointerInputType,
        stylusOnlyMode: Boolean,
    ): Boolean = !shouldAcceptDrawing(pointerType, stylusOnlyMode) && !isEraser(pointerType)

    fun shouldSuggestStylusOnly(
        pointerType: WritingPointerInputType,
        stylusOnlyMode: Boolean,
        alreadySuggestedInSession: Boolean,
    ): Boolean = pointerType == WritingPointerInputType.STYLUS &&
        !stylusOnlyMode &&
        !alreadySuggestedInSession

    fun shouldAppendPoint(
        lastPoint: NormalizedStrokePoint?,
        candidate: NormalizedStrokePoint,
        minDistance: Float = MIN_NORMALIZED_POINT_DISTANCE,
    ): Boolean {
        if (lastPoint == null) return true
        val distance = hypot(candidate.x - lastPoint.x, candidate.y - lastPoint.y)
        return distance >= minDistance
    }

    fun computeNormalizedVelocity(
        previous: NormalizedStrokePoint,
        current: NormalizedStrokePoint,
    ): Float {
        val dtMillis = current.timestampMillis - previous.timestampMillis
        if (dtMillis <= 0L) return 0f
        val distance = hypot(current.x - previous.x, current.y - previous.y)
        return distance / (dtMillis / 1000f)
    }

    fun computeStrokeWidthPx(
        baseWidthPx: Float,
        brushMode: WritingBrushMode,
        pressure: Float,
        normalizedVelocity: Float = 0f,
        isStylus: Boolean = false,
        previousWidthPx: Float? = null,
    ): Float {
        val safeBase = max(1f, baseWidthPx)
        if (brushMode == WritingBrushMode.PEN) {
            return safeBase
        }

        val speedRatio = (max(0f, normalizedVelocity) / MAX_VELOCITY_FOR_TAPER).coerceIn(0f, 1f)
        val rawFactor = if (isStylus) {
            val safePressure = if (pressure.isNaN() || pressure <= 0f) {
                DEFAULT_PRESSURE
            } else {
                pressure.coerceIn(0f, 1f)
            }
            val pressureFactor = MIN_CALLIGRAPHY_STYLUS_FACTOR +
                (MAX_CALLIGRAPHY_STYLUS_FACTOR - MIN_CALLIGRAPHY_STYLUS_FACTOR) * safePressure
            val velocityTaper = 1f - speedRatio * 0.18f
            (pressureFactor * velocityTaper).coerceIn(
                MIN_CALLIGRAPHY_STYLUS_FACTOR,
                MAX_CALLIGRAPHY_STYLUS_FACTOR,
            )
        } else {
            MAX_CALLIGRAPHY_TOUCH_FACTOR -
                (MAX_CALLIGRAPHY_TOUCH_FACTOR - MIN_CALLIGRAPHY_TOUCH_FACTOR) * speedRatio
        }

        val rawWidth = safeBase * rawFactor
        return if (previousWidthPx != null && previousWidthPx > 0f) {
            previousWidthPx * 0.65f + rawWidth * 0.35f
        } else {
            rawWidth
        }
    }

    fun undoLastStroke(strokes: List<WritingStroke>): List<WritingStroke> =
        if (strokes.isEmpty()) strokes else strokes.dropLast(1)

    fun clearStrokes(): List<WritingStroke> = emptyList()

    fun eraseIntersectingStrokes(
        strokes: List<WritingStroke>,
        eraserPoint: NormalizedStrokePoint,
        hitRadiusNormalized: Float = DEFAULT_ERASER_RADIUS_NORMALIZED,
    ): List<WritingStroke> {
        if (strokes.isEmpty()) return strokes
        val safeRadius = max(0f, hitRadiusNormalized)
        return strokes.filterNot { stroke ->
            strokeIntersectsPoint(stroke, eraserPoint, safeRadius)
        }
    }

    fun extractPracticeCharacters(rawHanzi: String): List<String> {
        val result = mutableListOf<String>()
        var index = 0
        while (index < rawHanzi.length) {
            val codePoint = rawHanzi.codePointAt(index)
            val charCount = Character.charCount(codePoint)
            val token = String(Character.toChars(codePoint))
            if (token.isNotBlank() && !(charCount == 1 && token[0] in IGNORED_PRACTICE_CHARS)) {
                result += token
            }
            index += charCount
        }
        return result
    }

    private fun strokeIntersectsPoint(
        stroke: WritingStroke,
        point: NormalizedStrokePoint,
        radius: Float,
    ): Boolean {
        val points = stroke.points
        if (points.isEmpty()) return false
        if (points.size == 1) {
            val only = points[0]
            return hypot(point.x - only.x, point.y - only.y) <= radius
        }
        for (i in 0 until points.lastIndex) {
            if (distancePointToSegment(point, points[i], points[i + 1]) <= radius) {
                return true
            }
        }
        return false
    }

    private fun distancePointToSegment(
        p: NormalizedStrokePoint,
        a: NormalizedStrokePoint,
        b: NormalizedStrokePoint,
    ): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared <= 1e-8f) {
            return hypot(p.x - a.x, p.y - a.y)
        }
        val projection = ((p.x - a.x) * dx + (p.y - a.y) * dy) / lengthSquared
        val clampedT = min(1f, max(0f, projection))
        val closestX = a.x + clampedT * dx
        val closestY = a.y + clampedT * dy
        return abs(hypot(p.x - closestX, p.y - closestY))
    }
}
