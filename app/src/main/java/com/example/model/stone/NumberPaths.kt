package com.example.model.stone

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * Normalized 2D coordinate in [0.0..1.0] x [0.0..1.0] relative to the stone tracing frame.
 */
data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

/**
 * Precomputed linear segment between two consecutive normalized waypoints,
 * storing exact geometric length, direction angle, and cumulative arc-length progress range [startProgress..endProgress].
 */
data class PathSegment(
    val index: Int,
    val start: NormalizedPoint,
    val end: NormalizedPoint,
    val length: Float,
    val startProgress: Float,
    val endProgress: Float,
    val angleRad: Float,
    val strokeIndex: Int = 0,
) {
    val progressSpan: Float
        get() = (endProgress - startProgress).coerceAtLeast(1e-6f)

    fun pointAtLocalT(t: Float): NormalizedPoint {
        val clamped = t.coerceIn(0f, 1f)
        return NormalizedPoint(
            x = start.x + (end.x - start.x) * clamped,
            y = start.y + (end.y - start.y) * clamped,
        )
    }
}

/**
 * Interpolated pose along an [ArcLengthPath] at a given normalized progress in [0.0..1.0].
 */
data class PathSample(
    val position: NormalizedPoint,
    val angleRad: Float,
    val progress: Float,
    val segmentIndex: Int,
    val strokeIndex: Int = 0,
)

/**
 * Arc-length parameterized polyline for a target number (0..20).
 * Precomputes segment lengths, total path length, and normalized progress spans (`0.0 -> 1.0`)
 * so snail velocity, grass clearing, and glow trail rendering are completely smooth regardless
 * of uneven waypoint spacing. Multi-digit numbers (10..20) separate left/right digits via [PathSegment.strokeIndex].
 */
data class ArcLengthPath(
    val digit: Int,
    val waypoints: List<NormalizedPoint>,
    val segments: List<PathSegment>,
    val totalLength: Float,
) {
    val isTwoDigit: Boolean
        get() = digit >= 10

    /**
     * Interpolates exact continuous position `(x, y)` and smooth tangent heading angle
     * for any normalized progress in `0.0f..1.0f`.
     */
    fun sampleAt(progress: Float): PathSample {
        if (segments.isEmpty()) {
            val fallback = waypoints.firstOrNull() ?: NormalizedPoint(0.5f, 0.5f)
            return PathSample(
                position = fallback,
                angleRad = 0f,
                progress = 0f,
                segmentIndex = 0,
                strokeIndex = 0,
            )
        }
        val p = progress.coerceIn(0f, 1f)
        val segIdx = findSegmentIndex(p)
        val seg = segments[segIdx]
        val localT = ((p - seg.startProgress) / seg.progressSpan).coerceIn(0f, 1f)
        val pos = seg.pointAtLocalT(localT)
        val smoothAngle = computeSmoothedAngle(segIdx, p)
        return PathSample(
            position = pos,
            angleRad = smoothAngle,
            progress = p,
            segmentIndex = segIdx,
            strokeIndex = seg.strokeIndex,
        )
    }

    /**
     * Samples continuous points along `[startProgress..endProgress]` with uniform arc-length spacing,
     * always including exact start and end interpolated points so trails end seamlessly under the snail.
     */
    fun sampleRange(
        startProgress: Float,
        endProgress: Float,
        stepProgress: Float = 0.012f,
    ): List<NormalizedPoint> {
        if (segments.isEmpty()) return emptyList()
        val s = startProgress.coerceIn(0f, 1f)
        val e = endProgress.coerceIn(s, 1f)
        if (e - s <= 1e-5f) return listOf(sampleAt(s).position)

        val safeStep = stepProgress.coerceIn(0.004f, 0.05f)
        val steps = ((e - s) / safeStep).toInt().coerceAtLeast(1)
        val out = ArrayList<NormalizedPoint>(steps + 2)
        for (i in 0..steps) {
            val frac = i / steps.toFloat()
            val p = s + (e - s) * frac
            out.add(sampleAt(p).position)
        }
        return out
    }

    /**
     * Samples `[startProgress..endProgress]` split cleanly by [PathSegment.strokeIndex],
     * preventing any unintended connecting line between the two digits of numbers 10..20.
     */
    fun sampleRangeByStroke(
        startProgress: Float,
        endProgress: Float,
        stepProgress: Float = 0.012f,
    ): List<List<NormalizedPoint>> {
        if (segments.isEmpty()) return emptyList()
        val s = startProgress.coerceIn(0f, 1f)
        val e = endProgress.coerceIn(s, 1f)
        val safeStep = stepProgress.coerceIn(0.004f, 0.05f)

        val strokeIds = segments.map { it.strokeIndex }.distinct()
        val result = ArrayList<List<NormalizedPoint>>(strokeIds.size)
        for (strokeId in strokeIds) {
            val strokeSegs = segments.filter { it.strokeIndex == strokeId }
            if (strokeSegs.isEmpty()) continue
            val strokeMin = strokeSegs.first().startProgress
            val strokeMax = strokeSegs.last().endProgress
            val clampedStart = maxOf(s, strokeMin)
            val clampedEnd = minOf(e, strokeMax)
            if (clampedEnd - clampedStart <= 1e-4f) continue

            val steps = ((clampedEnd - clampedStart) / safeStep).toInt().coerceAtLeast(1)
            val pts = ArrayList<NormalizedPoint>(steps + 2)
            for (i in 0..steps) {
                val frac = i / steps.toFloat()
                val p = (clampedStart + (clampedEnd - clampedStart) * frac)
                    .coerceIn(strokeMin, strokeMax)
                pts.add(sampleWithinStroke(strokeSegs, p))
            }
            if (pts.size >= 2) result.add(pts)
        }
        return result
    }

    private fun sampleWithinStroke(strokeSegs: List<PathSegment>, progress: Float): NormalizedPoint {
        val seg = strokeSegs.firstOrNull { progress in it.startProgress..it.endProgress }
            ?: if (progress <= strokeSegs.first().startProgress) strokeSegs.first() else strokeSegs.last()
        val localT = ((progress - seg.startProgress) / seg.progressSpan).coerceIn(0f, 1f)
        return seg.pointAtLocalT(localT)
    }

    private fun findSegmentIndex(progress: Float): Int {
        if (progress <= 0f) return 0
        if (progress >= 1f) return segments.lastIndex
        var lo = 0
        var hi = segments.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val seg = segments[mid]
            when {
                progress < seg.startProgress -> hi = mid - 1
                progress > seg.endProgress -> lo = mid + 1
                else -> return mid
            }
        }
        return lo.coerceIn(0, segments.lastIndex)
    }

    /**
     * Smoothly blends heading angle across segment joints over a small arc-length window
     * so the snail turns gracefully around corners instead of snapping abruptly.
     */
    private fun computeSmoothedAngle(segIdx: Int, progress: Float): Float {
        val seg = segments[segIdx]
        val blendWindow = 0.022f
        val distFromStart = progress - seg.startProgress
        val distToEnd = seg.endProgress - progress

        if (segIdx > 0 && segments[segIdx - 1].strokeIndex == seg.strokeIndex && distFromStart < blendWindow) {
            val prevAngle = segments[segIdx - 1].angleRad
            val t = (distFromStart / blendWindow).coerceIn(0f, 1f)
            return lerpAngleRad(prevAngle, seg.angleRad, 0.5f + 0.5f * t)
        }
        if (segIdx < segments.lastIndex && segments[segIdx + 1].strokeIndex == seg.strokeIndex && distToEnd < blendWindow) {
            val nextAngle = segments[segIdx + 1].angleRad
            val t = (distToEnd / blendWindow).coerceIn(0f, 1f)
            return lerpAngleRad(nextAngle, seg.angleRad, 0.5f + 0.5f * t)
        }
        return seg.angleRad
    }

    private fun lerpAngleRad(from: Float, to: Float, t: Float): Float {
        var delta = (to - from) % (2f * PI.toFloat())
        if (delta > PI.toFloat()) delta -= 2f * PI.toFloat()
        if (delta < -PI.toFloat()) delta += 2f * PI.toFloat()
        return from + delta * t.coerceIn(0f, 1f)
    }
}

/**
 * Module: NUMBER_PATHS
 *
 * Normalized (0.0 -> 1.0) ordered waypoint coordinates for digits 0..9.
 * Designed for preschool single-continuous finger tracing along the stone surface,
 * with generous safe margins inside [0.12..0.88] so strokes stay comfortably
 * centered inside the organic boulder silhouette.
 */
object NUMBER_PATHS {

    val PATHS: Map<Int, List<NormalizedPoint>> = mapOf(
        0 to listOf(
            NormalizedPoint(0.50f, 0.12f),
            NormalizedPoint(0.32f, 0.19f),
            NormalizedPoint(0.21f, 0.36f),
            NormalizedPoint(0.19f, 0.54f),
            NormalizedPoint(0.26f, 0.73f),
            NormalizedPoint(0.41f, 0.86f),
            NormalizedPoint(0.59f, 0.86f),
            NormalizedPoint(0.74f, 0.73f),
            NormalizedPoint(0.81f, 0.54f),
            NormalizedPoint(0.79f, 0.36f),
            NormalizedPoint(0.68f, 0.19f),
            NormalizedPoint(0.50f, 0.12f),
        ),
        1 to listOf(
            NormalizedPoint(0.31f, 0.31f),
            NormalizedPoint(0.43f, 0.21f),
            NormalizedPoint(0.54f, 0.12f),
            NormalizedPoint(0.54f, 0.32f),
            NormalizedPoint(0.54f, 0.52f),
            NormalizedPoint(0.54f, 0.70f),
            NormalizedPoint(0.54f, 0.88f),
        ),
        2 to listOf(
            NormalizedPoint(0.24f, 0.28f),
            NormalizedPoint(0.35f, 0.15f),
            NormalizedPoint(0.53f, 0.12f),
            NormalizedPoint(0.70f, 0.18f),
            NormalizedPoint(0.77f, 0.31f),
            NormalizedPoint(0.70f, 0.46f),
            NormalizedPoint(0.54f, 0.60f),
            NormalizedPoint(0.37f, 0.73f),
            NormalizedPoint(0.22f, 0.86f),
            NormalizedPoint(0.42f, 0.86f),
            NormalizedPoint(0.62f, 0.86f),
            NormalizedPoint(0.80f, 0.86f),
        ),
        3 to listOf(
            NormalizedPoint(0.26f, 0.22f),
            NormalizedPoint(0.42f, 0.12f),
            NormalizedPoint(0.62f, 0.14f),
            NormalizedPoint(0.75f, 0.25f),
            NormalizedPoint(0.71f, 0.39f),
            NormalizedPoint(0.54f, 0.47f),
            NormalizedPoint(0.44f, 0.49f),
            NormalizedPoint(0.63f, 0.55f),
            NormalizedPoint(0.78f, 0.67f),
            NormalizedPoint(0.73f, 0.82f),
            NormalizedPoint(0.54f, 0.88f),
            NormalizedPoint(0.34f, 0.85f),
            NormalizedPoint(0.22f, 0.76f),
        ),
        4 to listOf(
            NormalizedPoint(0.64f, 0.88f),
            NormalizedPoint(0.64f, 0.65f),
            NormalizedPoint(0.64f, 0.39f),
            NormalizedPoint(0.64f, 0.14f),
            NormalizedPoint(0.48f, 0.32f),
            NormalizedPoint(0.33f, 0.48f),
            NormalizedPoint(0.20f, 0.62f),
            NormalizedPoint(0.42f, 0.62f),
            NormalizedPoint(0.64f, 0.62f),
            NormalizedPoint(0.82f, 0.62f),
        ),
        5 to listOf(
            NormalizedPoint(0.76f, 0.14f),
            NormalizedPoint(0.52f, 0.14f),
            NormalizedPoint(0.28f, 0.14f),
            NormalizedPoint(0.26f, 0.32f),
            NormalizedPoint(0.25f, 0.48f),
            NormalizedPoint(0.44f, 0.43f),
            NormalizedPoint(0.64f, 0.46f),
            NormalizedPoint(0.77f, 0.58f),
            NormalizedPoint(0.77f, 0.74f),
            NormalizedPoint(0.64f, 0.85f),
            NormalizedPoint(0.44f, 0.88f),
            NormalizedPoint(0.25f, 0.81f),
        ),
        6 to listOf(
            NormalizedPoint(0.70f, 0.16f),
            NormalizedPoint(0.52f, 0.13f),
            NormalizedPoint(0.34f, 0.24f),
            NormalizedPoint(0.23f, 0.44f),
            NormalizedPoint(0.21f, 0.64f),
            NormalizedPoint(0.29f, 0.81f),
            NormalizedPoint(0.48f, 0.88f),
            NormalizedPoint(0.68f, 0.82f),
            NormalizedPoint(0.77f, 0.67f),
            NormalizedPoint(0.71f, 0.51f),
            NormalizedPoint(0.52f, 0.46f),
            NormalizedPoint(0.33f, 0.52f),
            NormalizedPoint(0.23f, 0.62f),
        ),
        7 to listOf(
            NormalizedPoint(0.22f, 0.15f),
            NormalizedPoint(0.42f, 0.15f),
            NormalizedPoint(0.62f, 0.15f),
            NormalizedPoint(0.80f, 0.15f),
            NormalizedPoint(0.68f, 0.34f),
            NormalizedPoint(0.56f, 0.52f),
            NormalizedPoint(0.46f, 0.70f),
            NormalizedPoint(0.36f, 0.88f),
        ),
        8 to listOf(
            NormalizedPoint(0.50f, 0.48f),
            NormalizedPoint(0.33f, 0.39f),
            NormalizedPoint(0.27f, 0.25f),
            NormalizedPoint(0.36f, 0.14f),
            NormalizedPoint(0.50f, 0.12f),
            NormalizedPoint(0.65f, 0.14f),
            NormalizedPoint(0.73f, 0.25f),
            NormalizedPoint(0.67f, 0.39f),
            NormalizedPoint(0.50f, 0.48f),
            NormalizedPoint(0.30f, 0.58f),
            NormalizedPoint(0.22f, 0.72f),
            NormalizedPoint(0.32f, 0.85f),
            NormalizedPoint(0.50f, 0.88f),
            NormalizedPoint(0.68f, 0.85f),
            NormalizedPoint(0.78f, 0.72f),
            NormalizedPoint(0.70f, 0.58f),
            NormalizedPoint(0.50f, 0.48f),
        ),
        9 to listOf(
            NormalizedPoint(0.74f, 0.34f),
            NormalizedPoint(0.64f, 0.17f),
            NormalizedPoint(0.46f, 0.13f),
            NormalizedPoint(0.29f, 0.21f),
            NormalizedPoint(0.23f, 0.36f),
            NormalizedPoint(0.31f, 0.50f),
            NormalizedPoint(0.49f, 0.54f),
            NormalizedPoint(0.67f, 0.47f),
            NormalizedPoint(0.75f, 0.35f),
            NormalizedPoint(0.73f, 0.56f),
            NormalizedPoint(0.66f, 0.74f),
            NormalizedPoint(0.50f, 0.86f),
            NormalizedPoint(0.32f, 0.86f),
        ),
    )

    private val ARC_PATHS_CACHE: Map<Int, ArcLengthPath> by lazy {
        (0..20).associateWith { num -> buildArcLengthPathForNumber(num) }
    }

    fun waypointsFor(digit: Int): List<NormalizedPoint> =
        PATHS[digit.coerceIn(0, 9)] ?: PATHS.getValue(2)

    /**
     * Returns the precomputed arc-length parameterized path (`0.0 -> 1.0`) for [digit] in `0..20`.
     */
    fun arcLengthPathFor(digit: Int): ArcLengthPath {
        val clamped = digit.coerceIn(0, 20)
        return ARC_PATHS_CACHE[clamped] ?: buildArcLengthPathForNumber(clamped)
    }

    private fun buildArcLengthPathForNumber(number: Int): ArcLengthPath {
        val clamped = number.coerceIn(0, 20)
        if (clamped <= 9) {
            return buildArcLengthPath(clamped, waypointsFor(clamped))
        }
        val tens = clamped / 10
        val ones = clamped % 10
        val leftPts = waypointsFor(tens).map { p ->
            NormalizedPoint(x = 0.04f + p.x * 0.44f, y = 0.10f + p.y * 0.80f)
        }
        val rightPts = waypointsFor(ones).map { p ->
            NormalizedPoint(x = 0.52f + p.x * 0.44f, y = 0.10f + p.y * 0.80f)
        }
        return buildMultiStrokeArcLengthPath(
            number = clamped,
            strokes = listOf(leftPts, rightPts),
        )
    }

    /**
     * Preprocesses multiple disjoint digit strokes into one continuous arc-length parameterized
     * path (`0.0 -> 1.0`) without generating any connecting segment between strokes.
     */
    fun buildMultiStrokeArcLengthPath(
        number: Int,
        strokes: List<List<NormalizedPoint>>,
    ): ArcLengthPath {
        val rawSegs = ArrayList<Triple<Int, Pair<NormalizedPoint, NormalizedPoint>, Float>>()
        var totalLen = 0f
        strokes.forEachIndexed { strokeIdx, pts ->
            for (i in 0 until pts.lastIndex) {
                val a = pts[i]
                val b = pts[i + 1]
                val len = hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
                if (len > 1e-5f) {
                    rawSegs.add(Triple(strokeIdx, a to b, len))
                    totalLen += len
                }
            }
        }
        val allWaypoints = strokes.flatten()
        if (rawSegs.isEmpty()) {
            return ArcLengthPath(number, allWaypoints, emptyList(), 0f)
        }
        val safeTotal = totalLen.coerceAtLeast(1e-4f)
        val segments = ArrayList<PathSegment>(rawSegs.size)
        var accLen = 0f
        rawSegs.forEachIndexed { idx, (strokeIdx, pair, segLen) ->
            val (a, b) = pair
            val startP = (accLen / safeTotal).coerceIn(0f, 1f)
            accLen += segLen
            val endP = if (idx == rawSegs.lastIndex) 1f else (accLen / safeTotal).coerceIn(startP, 1f)
            val angle = atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble()).toFloat()
            segments.add(
                PathSegment(
                    index = idx,
                    start = a,
                    end = b,
                    length = segLen,
                    startProgress = startP,
                    endProgress = endP,
                    angleRad = angle,
                    strokeIndex = strokeIdx,
                ),
            )
        }
        return ArcLengthPath(
            digit = number,
            waypoints = allWaypoints,
            segments = segments,
            totalLength = safeTotal,
        )
    }

    /**
     * Preprocesses an ordered waypoint list into consecutive [PathSegment]s with exact
     * Euclidean lengths, total path length, and normalized cumulative progress spans `[startProgress..endProgress]`.
     */
    fun buildArcLengthPath(
        digit: Int,
        waypoints: List<NormalizedPoint>,
    ): ArcLengthPath = buildMultiStrokeArcLengthPath(digit, listOf(waypoints))

    /**
     * Subdivides raw waypoints into dense, evenly-spaced normalized samples via [ArcLengthPath].
     */
    fun densePathFor(digit: Int, stepLength: Float = 0.024f): List<NormalizedPoint> {
        val arcPath = arcLengthPathFor(digit)
        if (arcPath.segments.isEmpty()) return arcPath.waypoints
        val stepProgress = (stepLength / arcPath.totalLength.coerceAtLeast(0.01f)).coerceIn(0.005f, 0.05f)
        return arcPath.sampleRange(0f, 1f, stepProgress = stepProgress)
    }

    /**
     * Maps a normalized point (0.0..1.0) into pixel coordinates inside [stoneTraceRect].
     */
    fun toCanvasOffset(point: NormalizedPoint, stoneTraceRect: Rect): Offset = Offset(
        x = stoneTraceRect.left + point.x * stoneTraceRect.width,
        y = stoneTraceRect.top + point.y * stoneTraceRect.height,
    )

    /**
     * Maps a canvas pixel offset back into normalized [stoneTraceRect] coordinates.
     */
    fun fromCanvasOffset(offset: Offset, stoneTraceRect: Rect): NormalizedPoint {
        val w = stoneTraceRect.width.coerceAtLeast(1f)
        val h = stoneTraceRect.height.coerceAtLeast(1f)
        return NormalizedPoint(
            x = (offset.x - stoneTraceRect.left) / w,
            y = (offset.y - stoneTraceRect.top) / h,
        )
    }
}
