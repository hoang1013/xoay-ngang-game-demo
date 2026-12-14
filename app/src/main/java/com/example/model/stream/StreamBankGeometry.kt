package com.example.model.stream

import com.example.model.scenes.STREAM_SCENE_HORIZON_Y
import com.example.model.TreeGeometryHelper
import com.example.model.safeCoerceIn
import kotlin.math.abs

/**
 * Pure-Kotlin screen-normalized bounds (`0f..1f`) of the rendered `bg_ground_stream_left` layer.
 * Decoupled from Compose `Rect` so all bank coordinate transforms and edge cases can be unit-tested
 * independently on the JVM without Android/UI dependencies.
 */
data class StreamImageBounds(
    val left: Float = 0f,
    val top: Float = STREAM_SCENE_HORIZON_Y,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun isFiniteAndValid(minSpan: Float = 0.15f): Boolean =
        left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
            width > minSpan && height > minSpan

    companion object {
        val DEFAULT = StreamImageBounds(
            left = 0f,
            top = STREAM_SCENE_HORIZON_Y,
            right = 1f,
            bottom = 1f,
        )
    }
}

/**
 * Foot & lower-belly contact probe aligned 1:1 with `EntityAnchor.BOTTOM_CENTER` rendering:
 * `normY` IS the bottom foot contact line (never offset downward by `+halfH * 0.82f`).
 */
data class StreamFrogFootProbe(
    val normX: Float,
    val normY: Float,
    val footNormY: Float,
    val bellyNormY: Float,
    val spanHalfWidthNorm: Float,
    val halfWidthNorm: Float,
    val halfHeightNorm: Float,
)

/**
 * Pure-Kotlin decoded terrain mask grid (`gridW x gridH`) separating Left Bank, Right Bank,
 * and contiguous open water channel in mask texture space `[0f..1f]`.
 */
class RawStreamMaskGrid(
    val gridW: Int,
    val gridH: Int,
    val erodedGrassSide: ByteArray,
    val erodedWater: BooleanArray,
    val rowWaterMinU: FloatArray,
    val rowWaterMaxU: FloatArray,
    val rowHasWater: BooleanArray,
    val leftCentroidU: Float,
    val leftCentroidV: Float,
    val rightCentroidU: Float,
    val rightCentroidV: Float,
)

/**
 * Centralized pure-Kotlin geometry, coordinate transform, and safe clamping utilities for
 * `WorldScene.STREAM_OF_KNOWLEDGE` (*Suối Nguồn Tri Thức*):
 * - Separates texture `(u, v)` space from screen-normalized `(screenNormX, screenNormY)` space.
 * - Aligns frog bank validation with `EntityAnchor.BOTTOM_CENTER` and landscape aspect ratios.
 * - Uses [safeCoerceIn] for every coordinate/ratio clamp so inverted or narrow bank ranges never crash
 *   and never silently collapse into invalid water/HUD coordinates.
 */
object StreamBankGeometry {
    const val DEFAULT_GRID_W: Int = 160
    const val DEFAULT_GRID_H: Int = 80
    const val DEFAULT_GRASS_ERODE_RX: Int = 5
    const val DEFAULT_GRASS_ERODE_RY: Int = 4
    const val DEFAULT_WATER_ERODE_RX: Int = 5
    const val DEFAULT_WATER_ERODE_RY: Int = 4

    const val BANK_NONE: Byte = 0
    const val BANK_LEFT: Byte = 1
    const val BANK_RIGHT: Byte = 2

    const val MIN_LANDSCAPE_ASPECT: Float = 1.2f
    const val MAX_LANDSCAPE_ASPECT: Float = 2.5f

    /**
     * Exact S-curve bank control points measured from `bg_ground_stream_left.png` (`t = 0f` horizon -> `1f` bottom).
     * Used as fallback before `StreamBitmapTerrainMask` is initialized from Android resources.
     */
    val FALLBACK_BANK_KNOT_T = floatArrayOf(0.00f, 0.16f, 0.25f, 0.35f, 0.48f, 0.60f, 0.72f, 0.85f, 1.00f)
    val FALLBACK_LEFT_BANK_KNOT_X = floatArrayOf(0.455f, 0.458f, 0.407f, 0.356f, 0.175f, 0.261f, 0.307f, 0.275f, 0.150f)
    val FALLBACK_RIGHT_BANK_KNOT_X = floatArrayOf(0.555f, 0.550f, 0.655f, 0.617f, 0.581f, 0.748f, 0.860f, 0.960f, 0.995f)

    /**
     * Guard for publishing live `streamImageBoundsNorm` from `ThreeZoneGroundLayer`:
     * rejects mid-pan (`horizontalOffsetFrac < 0.995f`), overview-scaled (`overviewScale != 1f`),
     * or vertically-panned (`cameraPanYFrac != 0f`) frames so camera transitions never shift bank detection.
     */
    fun isSettledStreamViewport(
        isStreamSceneActive: Boolean,
        horizontalOffsetFrac: Float,
        overviewScale: Float,
        cameraPanYFrac: Float,
    ): Boolean {
        if (!isStreamSceneActive) return false
        if (!horizontalOffsetFrac.isFinite() || !overviewScale.isFinite() || !cameraPanYFrac.isFinite()) {
            return false
        }
        return horizontalOffsetFrac >= 0.995f &&
            abs(overviewScale - 1f) <= 0.002f &&
            abs(cameraPanYFrac) <= 0.002f
    }

    /** Clamps any aspect ratio safely into supported landscape bounds `[1.2f, 2.5f]`. */
    fun safeLandscapeAspect(aspectRatio: Float): Float =
        if (aspectRatio.isFinite()) {
            aspectRatio.safeCoerceIn(MIN_LANDSCAPE_ASPECT, MAX_LANDSCAPE_ASPECT)
        } else {
            TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT
        }

    /** Maps screen-normalized `(screenNormX, screenNormY)` into mask texture `(u, v)` via [bounds]. */
    fun screenToMaskUV(
        screenNormX: Float,
        screenNormY: Float,
        bounds: StreamImageBounds,
    ): Pair<Float, Float>? {
        if (!screenNormX.isFinite() || !screenNormY.isFinite() || !bounds.isFiniteAndValid(minSpan = 1e-4f)) {
            return null
        }
        val u = (screenNormX - bounds.left) / bounds.width
        val v = (screenNormY - bounds.top) / bounds.height
        if (!u.isFinite() || !v.isFinite() || u < 0f || u > 1f || v < 0f || v > 1f) {
            return null
        }
        return u to v
    }

    /** Maps mask texture `(u, v)` into screen-normalized `(screenNormX, screenNormY)` via [bounds]. */
    fun maskUVToScreen(
        u: Float,
        v: Float,
        bounds: StreamImageBounds,
    ): Pair<Float, Float> {
        val safeBounds = if (bounds.isFiniteAndValid(minSpan = 1e-4f)) bounds else StreamImageBounds.DEFAULT
        val safeU = u.safeCoerceIn(0f, 1f)
        val safeV = v.safeCoerceIn(0f, 1f)
        return (safeBounds.left + safeU * safeBounds.width) to (safeBounds.top + safeV * safeBounds.height)
    }

    /** Vertical stream progress `t in [0f..1f]` computed safely via [safeCoerceIn]. */
    fun streamProgressT(
        normY: Float,
        bounds: StreamImageBounds,
    ): Float {
        if (!normY.isFinite()) return 0f
        return if (bounds.isFiniteAndValid(minSpan = 1e-4f)) {
            ((normY - bounds.top) / bounds.height).safeCoerceIn(0f, 1f)
        } else {
            ((normY - STREAM_SCENE_HORIZON_Y) / (1f - STREAM_SCENE_HORIZON_Y)).safeCoerceIn(0f, 1f)
        }
    }

    /**
     * Converts a horizontal texture-U channel span `(rawMinU, rawMaxU)` into a monotonic
     * screen-normalized `(leftScreenX, rightScreenX)` pair using [safeCoerceIn].
     */
    fun textureSpanToScreenSpanX(
        rawMinU: Float,
        rawMaxU: Float,
        bounds: StreamImageBounds,
    ): Pair<Float, Float> {
        val safeBounds = if (bounds.isFiniteAndValid(minSpan = 1e-4f)) bounds else StreamImageBounds.DEFAULT
        val u0 = rawMinU.safeCoerceIn(0f, 1f)
        val u1 = rawMaxU.safeCoerceIn(0f, 1f)
        val minU = minOf(u0, u1)
        val maxU = maxOf(u0, u1)
        val leftX = (safeBounds.left + minU * safeBounds.width).safeCoerceIn(0f, 1f)
        val rightX = (safeBounds.left + maxU * safeBounds.width).safeCoerceIn(leftX, 1f)
        return leftX to rightX
    }

    /**
     * Returns a valid bank range `[rawMinX..rawMaxX]` ONLY when both bounds are finite and the bank
     * has at least [minRequiredWidth] of usable width. Returns `null` on inverted or overly narrow banks
     * instead of collapsing onto a bogus point inside water or HUD.
     */
    fun clampBankRangeOrNull(
        rawMinX: Float,
        rawMaxX: Float,
        minRequiredWidth: Float = 0.010f,
    ): ClosedFloatingPointRange<Float>? {
        if (!rawMinX.isFinite() || !rawMaxX.isFinite() || !minRequiredWidth.isFinite()) return null
        val clampedMin = rawMinX.safeCoerceIn(0f, 1f)
        val clampedMax = rawMaxX.safeCoerceIn(0f, 1f)
        if (clampedMax - clampedMin < minRequiredWidth.safeCoerceIn(0f, 1f)) {
            return null
        }
        return clampedMin..clampedMax
    }

    /**
     * Safely clamps [rawX] inside `[leftBank + insetMargin, rightBank - insetMargin]` using [safeCoerceIn].
     * Handles inverted `(leftBank > rightBank)` or narrow channels by converging safely to the channel midpoint.
     */
    fun safeWaterClampedX(
        rawX: Float,
        leftBank: Float,
        rightBank: Float,
        insetMargin: Float = 0.015f,
    ): Float {
        val normLeft = minOf(leftBank, rightBank).safeCoerceIn(0f, 1f)
        val normRight = maxOf(leftBank, rightBank).safeCoerceIn(0f, 1f)
        val safeInset = insetMargin.safeCoerceIn(0f, 0.5f)
        return rawX.safeCoerceIn(normLeft + safeInset, normRight - safeInset)
    }

    /**
     * Landscape-calibrated visual half-height in normalized screen-height units for a stream frog.
     */
    fun frogVisualHalfHeightNorm(axisDepthScale: Float, isLarge: Boolean): Float {
        val safeScale = axisDepthScale.safeCoerceIn(0.35f, 1.5f)
        val baseHalfH = if (isLarge) 0.052f else 0.043f
        return baseHalfH * safeScale
    }

    /**
     * Landscape-calibrated visual half-width in normalized screen-width units for a stream frog,
     * dividing by [aspectRatio] so horizontal clearance matches the actual rendered sprite on 16:9 / 20:9.
     */
    fun landscapeFrogHalfWidthNorm(
        axisDepthScale: Float,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val safeAspect = safeLandscapeAspect(aspectRatio)
        val halfH = frogVisualHalfHeightNorm(axisDepthScale, isLarge)
        return (halfH / safeAspect) * 1.15f
    }

    /**
     * Builds the `BOTTOM_CENTER`-aligned foot & lower-belly probe for validating a stream frog on grass:
     * - `footNormY = normY` (matches `EntityAnchor.BOTTOM_CENTER` in `KnowledgeWorldScreen.kt` & shadows)
     * - `bellyNormY = normY - halfH * 0.36f` (checks lower body above feet, never below feet)
     * - `spanHalfWidthNorm = halfW * 0.80f` (landscape-scaled footprint width)
     */
    fun buildFrogFootProbe(
        normX: Float,
        normY: Float,
        axisDepthScale: Float,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): StreamFrogFootProbe {
        val halfH = frogVisualHalfHeightNorm(axisDepthScale, isLarge)
        val halfW = landscapeFrogHalfWidthNorm(axisDepthScale, isLarge, aspectRatio)
        val footY = normY
        val bellyY = (footY - halfH * 0.36f).safeCoerceIn(0f, 1f)
        return StreamFrogFootProbe(
            normX = normX,
            normY = normY,
            footNormY = footY,
            bellyNormY = bellyY,
            spanHalfWidthNorm = halfW * 0.80f,
            halfWidthNorm = halfW,
            halfHeightNorm = halfH,
        )
    }

    /**
     * Fraction `[0f..1f]` of frog feet overhanging past the nearest bank edge into water.
     * Uses [safeCoerceIn] and normalizes inverted `(leftBank > rightBank)` inputs safely.
     */
    fun footOverhangPastBankFraction(
        normX: Float,
        normY: Float,
        meadowTopY: Float,
        leftBank: Float,
        rightBank: Float,
        footHalfWidthNorm: Float,
    ): Float {
        if (!normX.isFinite() || !normY.isFinite() || normY < meadowTopY) return 0f
        val safeLeft = minOf(leftBank, rightBank)
        val safeRight = maxOf(leftBank, rightBank)
        val center = (safeLeft + safeRight) * 0.5f
        val halfW = footHalfWidthNorm.safeCoerceIn(0.008f, 0.25f)
        val raw = if (normX <= center) {
            (normX + halfW - safeLeft) / (2f * halfW)
        } else {
            (safeRight - (normX - halfW)) / (2f * halfW)
        }
        return raw.safeCoerceIn(0f, 1f)
    }

    /**
     * Pure-Kotlin 160x80 terrain mask extractor:
     * - Optionally cross-checks `bg_ground_stream_left` alpha (`sampleBgAlpha`): any cell where the
     *   actual rendered background is transparent (`alpha < 50`) is forced to water (never grass),
     *   eliminating aspect-ratio drift between `stream_manual_mask.png` and `bg_ground_stream_left.png`.
     * - Separates Left Bank and Right Bank via 4-way BFS connected components.
     * - Extracts the contiguous water channel via 4-way BFS (preserving S-curve coves and wide lower
     *   river mouth where the right bank exits the frame).
     */
    fun buildRawMaskGrid(
        srcWidth: Int,
        srcHeight: Int,
        sampleMaskArgb: (px: Int, py: Int) -> Int,
        bgWidth: Int = 0,
        bgHeight: Int = 0,
        sampleBgAlpha: ((px: Int, py: Int) -> Int)? = null,
        gridW: Int = DEFAULT_GRID_W,
        gridH: Int = DEFAULT_GRID_H,
        grassErodeRx: Int = DEFAULT_GRASS_ERODE_RX,
        grassErodeRy: Int = DEFAULT_GRASS_ERODE_RY,
        waterErodeRx: Int = DEFAULT_WATER_ERODE_RX,
        waterErodeRy: Int = DEFAULT_WATER_ERODE_RY,
    ): RawStreamMaskGrid {
        val bw = srcWidth.safeCoerceIn(1, Int.MAX_VALUE)
        val bh = srcHeight.safeCoerceIn(1, Int.MAX_VALUE)
        val hasBgCrossCheck = sampleBgAlpha != null && bgWidth > 0 && bgHeight > 0
        val safeGridW = gridW.safeCoerceIn(8, 512)
        val safeGridH = gridH.safeCoerceIn(8, 512)
        val total = safeGridW * safeGridH

        val isRawGrass = BooleanArray(total)
        val isRawTransparent = BooleanArray(total)

        for (gy in 0 until safeGridH) {
            val v = (gy + 0.5f) / safeGridH.toFloat()
            val py = (v * bh).toInt().safeCoerceIn(0, bh - 1)
            val bgPy = if (hasBgCrossCheck) (v * bgHeight).toInt().safeCoerceIn(0, bgHeight - 1) else 0
            val rowOff = gy * safeGridW
            for (gx in 0 until safeGridW) {
                val u = (gx + 0.5f) / safeGridW.toFloat()
                val px = (u * bw).toInt().safeCoerceIn(0, bw - 1)
                val bgTransparent = if (hasBgCrossCheck) {
                    val bgPx = (u * bgWidth).toInt().safeCoerceIn(0, bgWidth - 1)
                    sampleBgAlpha!!.invoke(bgPx, bgPy) < 50
                } else {
                    false
                }
                if (bgTransparent) {
                    isRawTransparent[rowOff + gx] = true
                    continue
                }
                val argb = sampleMaskArgb(px, py)
                val alpha = (argb ushr 24) and 0xFF
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF

                if (alpha > 200 && g > 185 && r < 115 && b < 95) {
                    isRawGrass[rowOff + gx] = true
                } else if (alpha < 50) {
                    isRawTransparent[rowOff + gx] = true
                }
            }
        }

        // 1. 4-way BFS connected components on RAW_GRASS to separate Left Bank vs Right Bank
        val compIds = IntArray(total) { -1 }
        val compSizes = ArrayList<Int>()
        val compSumX = ArrayList<Long>()
        val queue = IntArray(total)
        var nextCompId = 0

        for (idx in 0 until total) {
            if (!isRawGrass[idx] || compIds[idx] != -1) continue
            val cid = nextCompId++
            var head = 0
            var tail = 0
            queue[tail++] = idx
            compIds[idx] = cid
            var count = 0
            var sumX = 0L

            while (head < tail) {
                val cur = queue[head++]
                val cx = cur % safeGridW
                val cy = cur / safeGridW
                count++
                sumX += cx.toLong()

                if (cx > 0) {
                    val nb = cur - 1
                    if (isRawGrass[nb] && compIds[nb] == -1) {
                        compIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
                if (cx + 1 < safeGridW) {
                    val nb = cur + 1
                    if (isRawGrass[nb] && compIds[nb] == -1) {
                        compIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
                if (cy > 0) {
                    val nb = cur - safeGridW
                    if (isRawGrass[nb] && compIds[nb] == -1) {
                        compIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
                if (cy + 1 < safeGridH) {
                    val nb = cur + safeGridW
                    if (isRawGrass[nb] && compIds[nb] == -1) {
                        compIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
            }
            compSizes.add(count)
            compSumX.add(sumX)
        }

        val topTwo = compSizes.indices
            .sortedByDescending { compSizes[it] }
            .take(2)
        val splitX: Float
        val leftPrimaryCid: Int
        val rightPrimaryCid: Int
        when (topTwo.size) {
            2 -> {
                val c0 = topTwo[0]
                val c1 = topTwo[1]
                val mean0 = compSumX[c0].toFloat() / compSizes[c0].safeCoerceIn(1, Int.MAX_VALUE)
                val mean1 = compSumX[c1].toFloat() / compSizes[c1].safeCoerceIn(1, Int.MAX_VALUE)
                if (mean0 <= mean1) {
                    leftPrimaryCid = c0
                    rightPrimaryCid = c1
                } else {
                    leftPrimaryCid = c1
                    rightPrimaryCid = c0
                }
                splitX = (mean0 + mean1) * 0.5f
            }
            1 -> {
                val c0 = topTwo[0]
                val mean0 = compSumX[c0].toFloat() / compSizes[c0].safeCoerceIn(1, Int.MAX_VALUE)
                if (mean0 < safeGridW * 0.5f) {
                    leftPrimaryCid = c0
                    rightPrimaryCid = -1
                } else {
                    leftPrimaryCid = -1
                    rightPrimaryCid = c0
                }
                splitX = safeGridW * 0.5f
            }
            else -> {
                leftPrimaryCid = -1
                rightPrimaryCid = -1
                splitX = safeGridW * 0.5f
            }
        }

        val rawBankSide = ByteArray(total)
        val rowLeftBankMinGx = IntArray(safeGridH) { safeGridW }
        val rowRightBankMaxGx = IntArray(safeGridH) { -1 }

        for (gy in 0 until safeGridH) {
            val rowOff = gy * safeGridW
            for (gx in 0 until safeGridW) {
                val idx = rowOff + gx
                if (!isRawGrass[idx]) continue
                val cid = compIds[idx]
                val side = when {
                    cid == leftPrimaryCid -> BANK_LEFT
                    cid == rightPrimaryCid -> BANK_RIGHT
                    cid >= 0 -> {
                        val compMean = compSumX[cid].toFloat() / compSizes[cid].safeCoerceIn(1, Int.MAX_VALUE)
                        if (compMean < splitX) BANK_LEFT else BANK_RIGHT
                    }
                    else -> if (gx < splitX) BANK_LEFT else BANK_RIGHT
                }
                rawBankSide[idx] = side
                if (side == BANK_LEFT && gx < rowLeftBankMinGx[gy]) {
                    rowLeftBankMinGx[gy] = gx
                } else if (side == BANK_RIGHT && gx > rowRightBankMaxGx[gy]) {
                    rowRightBankMaxGx[gy] = gx
                }
            }
        }

        // 2. 4-way BFS on transparent cells to extract the primary contiguous stream water channel.
        // Captures S-curve coves and wide bottom river mouth even when right bank exits at bottom-right.
        val waterCompIds = IntArray(total) { -1 }
        val waterCompSizes = ArrayList<Int>()
        val waterCompInteriorHits = ArrayList<Int>()
        var nextWaterCid = 0

        for (idx in 0 until total) {
            if (!isRawTransparent[idx] || waterCompIds[idx] != -1) continue
            val cid = nextWaterCid++
            var head = 0
            var tail = 0
            queue[tail++] = idx
            waterCompIds[idx] = cid
            var count = 0
            var interiorHits = 0

            while (head < tail) {
                val cur = queue[head++]
                val cx = cur % safeGridW
                val cy = cur / safeGridW
                count++
                if (rowLeftBankMinGx[cy] < cx && (rowRightBankMaxGx[cy] > cx || cy >= (safeGridH * 3) / 4)) {
                    interiorHits++
                }
                if (cx > 0) {
                    val nb = cur - 1
                    if (isRawTransparent[nb] && waterCompIds[nb] == -1) {
                        waterCompIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
                if (cx + 1 < safeGridW) {
                    val nb = cur + 1
                    if (isRawTransparent[nb] && waterCompIds[nb] == -1) {
                        waterCompIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
                if (cy > 0) {
                    val nb = cur - safeGridW
                    if (isRawTransparent[nb] && waterCompIds[nb] == -1) {
                        waterCompIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
                if (cy + 1 < safeGridH) {
                    val nb = cur + safeGridW
                    if (isRawTransparent[nb] && waterCompIds[nb] == -1) {
                        waterCompIds[nb] = cid
                        queue[tail++] = nb
                    }
                }
            }
            waterCompSizes.add(count)
            waterCompInteriorHits.add(interiorHits)
        }

        val primaryWaterCid = waterCompSizes.indices
            .filter { waterCompInteriorHits[it] > 0 }
            .maxByOrNull { waterCompSizes[it] }
            ?: waterCompSizes.indices.maxByOrNull { waterCompSizes[it] }
            ?: -1

        val isRawBetweenWater = BooleanArray(total)
        val rowWaterMinU = FloatArray(safeGridH) { 0.40f }
        val rowWaterMaxU = FloatArray(safeGridH) { 0.60f }
        val rowHasWater = BooleanArray(safeGridH) { false }

        for (gy in 0 until safeGridH) {
            val rowOff = gy * safeGridW
            var minGx = safeGridW
            var maxGx = -1
            for (gx in 0 until safeGridW) {
                val idx = rowOff + gx
                if (primaryWaterCid >= 0 && waterCompIds[idx] == primaryWaterCid) {
                    isRawBetweenWater[idx] = true
                    if (gx < minGx) minGx = gx
                    if (gx > maxGx) maxGx = gx
                }
            }
            if (maxGx >= minGx) {
                rowHasWater[gy] = true
                rowWaterMinU[gy] = ((minGx + 0.5f) / safeGridW.toFloat()).safeCoerceIn(0f, 1f)
                rowWaterMaxU[gy] = ((maxGx + 0.5f) / safeGridW.toFloat()).safeCoerceIn(rowWaterMinU[gy], 1f)
            }
        }

        // 3. Erode RAW_GRASS per bank side so frogs stay safely clear of shoreline cliffs
        val erodedGrassSide = ByteArray(total) { BANK_NONE }
        var leftSumU = 0f
        var leftSumV = 0f
        var leftCount = 0
        var rightSumU = 0f
        var rightSumV = 0f
        var rightCount = 0

        fun runGrassErosionForSide(targetSide: Byte, rx: Int, ry: Int): Int {
            val safeRx = rx.safeCoerceIn(0, (safeGridW / 4).safeCoerceIn(0, safeGridW))
            val safeRy = ry.safeCoerceIn(0, (safeGridH / 4).safeCoerceIn(0, safeGridH))
            var count = 0
            for (gy in safeRy until (safeGridH - safeRy)) {
                val rowOff = gy * safeGridW
                val v = (gy + 0.5f) / safeGridH.toFloat()
                for (gx in safeRx until (safeGridW - safeRx)) {
                    val idx = rowOff + gx
                    if (rawBankSide[idx] != targetSide) continue
                    var allGrass = true
                    outer@ for (dy in -safeRy..safeRy) {
                        val nRow = (gy + dy) * safeGridW
                        for (dx in -safeRx..safeRx) {
                            val nIdx = nRow + (gx + dx)
                            if (!isRawGrass[nIdx] || rawBankSide[nIdx] != targetSide) {
                                allGrass = false
                                break@outer
                            }
                        }
                    }
                    if (allGrass) {
                        erodedGrassSide[idx] = targetSide
                        val u = (gx + 0.5f) / safeGridW.toFloat()
                        if (targetSide == BANK_LEFT) {
                            leftSumU += u
                            leftSumV += v
                            leftCount++
                        } else {
                            rightSumU += u
                            rightSumV += v
                            rightCount++
                        }
                        count++
                    }
                }
            }
            return count
        }

        if (runGrassErosionForSide(BANK_LEFT, grassErodeRx, grassErodeRy) == 0) {
            runGrassErosionForSide(BANK_LEFT, (grassErodeRx - 2).safeCoerceIn(1, grassErodeRx), (grassErodeRy - 1).safeCoerceIn(1, grassErodeRy))
        }
        if (runGrassErosionForSide(BANK_RIGHT, grassErodeRx, grassErodeRy) == 0) {
            runGrassErosionForSide(BANK_RIGHT, (grassErodeRx - 2).safeCoerceIn(1, grassErodeRx), (grassErodeRy - 1).safeCoerceIn(1, grassErodeRy))
        }

        // 4. Erode open water channel so swimming frogs and lily pads stay clear of shoreline edges
        val erodedWater = BooleanArray(total)
        fun runWaterErosion(rx: Int, ry: Int): Int {
            val safeRx = rx.safeCoerceIn(0, (safeGridW / 4).safeCoerceIn(0, safeGridW))
            val safeRy = ry.safeCoerceIn(0, (safeGridH / 4).safeCoerceIn(0, safeGridH))
            var count = 0
            for (gy in safeRy until (safeGridH - safeRy)) {
                val rowOff = gy * safeGridW
                for (gx in safeRx until (safeGridW - safeRx)) {
                    val idx = rowOff + gx
                    if (!isRawBetweenWater[idx]) continue
                    var allWater = true
                    outer@ for (dy in -safeRy..safeRy) {
                        val nRow = (gy + dy) * safeGridW
                        for (dx in -safeRx..safeRx) {
                            if (!isRawBetweenWater[nRow + (gx + dx)]) {
                                allWater = false
                                break@outer
                            }
                        }
                    }
                    if (allWater) {
                        erodedWater[idx] = true
                        count++
                    }
                }
            }
            return count
        }

        if (runWaterErosion(waterErodeRx, waterErodeRy) == 0) {
            runWaterErosion(2, 2)
        }

        return RawStreamMaskGrid(
            gridW = safeGridW,
            gridH = safeGridH,
            erodedGrassSide = erodedGrassSide,
            erodedWater = erodedWater,
            rowWaterMinU = rowWaterMinU,
            rowWaterMaxU = rowWaterMaxU,
            rowHasWater = rowHasWater,
            leftCentroidU = if (leftCount > 0) leftSumU / leftCount else 0.18f,
            leftCentroidV = if (leftCount > 0) leftSumV / leftCount else 0.48f,
            rightCentroidU = if (rightCount > 0) rightSumU / rightCount else 0.80f,
            rightCentroidV = if (rightCount > 0) rightSumV / rightCount else 0.48f,
        )
    }

    /**
     * Dense path validator for grass hops across sharply curved riverbanks & coves:
     * samples [samples] evenly spaced intermediate points (plus the destination) along
     * `(startX, startY) -> (targetX, targetY)` and requires [isPointSafeOnGrass] to hold
     * at every step so a frog can NEVER cut across an indented water cove or hop over water.
     */
    fun isGrassHopPathSafe(
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        samples: Int = 8,
        isPointSafeOnGrass: (normX: Float, normY: Float) -> Boolean,
    ): Boolean {
        if (!startX.isFinite() || !startY.isFinite() || !targetX.isFinite() || !targetY.isFinite()) {
            return false
        }
        val safeSamples = samples.safeCoerceIn(4, 24)
        for (step in 1..safeSamples) {
            val frac = step.toFloat() / safeSamples.toFloat()
            val px = (startX + (targetX - startX) * frac).safeCoerceIn(0f, 1f)
            val py = (startY + (targetY - startY) * frac).safeCoerceIn(0f, 1f)
            if (!isPointSafeOnGrass(px, py)) return false
        }
        return true
    }

    /**
     * Pure-Kotlin terrain mask extractor tailored for the new single-bank transparent PNGs
     * (`bg_stream_bank_left.png` / `bg_stream_bank_right.png`):
     * - Opaque bank top surface (grass + stone pedestal, excluding pale-cyan shoreline rim and
     *   vertical brown dirt cliff faces) becomes `RAW_GRASS` on [bankSide].
     * - Transparent pixels (`alpha < 80`) and pale-cyan wet shoreline rims become `RAW_WATER`,
     *   and `rowWaterMinU` / `rowWaterMaxU` strictly track the walkable-grass boundary so sharp
     *   cove cliffs are never misclassified as grass.
     * - Applies morphological erosion so up to 10 frogs fit safely on the 20%–35% bank
     *   while never stepping onto cliffs or water.
     */
    fun buildSingleBankMaskGrid(
        srcWidth: Int,
        srcHeight: Int,
        bankSide: StreamBankSide,
        sampleBankArgb: (px: Int, py: Int) -> Int,
        gridW: Int = DEFAULT_GRID_W,
        gridH: Int = DEFAULT_GRID_H,
        grassErodeRx: Int = 3,
        grassErodeRy: Int = 2,
        waterErodeRx: Int = 4,
        waterErodeRy: Int = 3,
    ): RawStreamMaskGrid {
        val bw = srcWidth.safeCoerceIn(1, Int.MAX_VALUE)
        val bh = srcHeight.safeCoerceIn(1, Int.MAX_VALUE)
        val safeGridW = gridW.safeCoerceIn(8, 512)
        val safeGridH = gridH.safeCoerceIn(8, 512)
        val total = safeGridW * safeGridH
        val targetSide = if (bankSide.isLeftBank) BANK_LEFT else BANK_RIGHT

        val isRawGrass = BooleanArray(total)
        val isRawWater = BooleanArray(total)
        val rowWaterMinU = FloatArray(safeGridH) { if (bankSide.isLeftBank) 0.30f else 0.0f }
        val rowWaterMaxU = FloatArray(safeGridH) { if (bankSide.isLeftBank) 1.0f else 0.70f }
        val rowHasWater = BooleanArray(safeGridH) { false }

        for (gy in 0 until safeGridH) {
            val v = (gy + 0.5f) / safeGridH.toFloat()
            val py = (v * bh).toInt().safeCoerceIn(0, bh - 1)
            val rowOff = gy * safeGridW
            var minWaterGx = safeGridW
            var maxWaterGx = -1
            var lastGrassGx = -1
            var firstGrassGx = safeGridW

            for (gx in 0 until safeGridW) {
                val u = (gx + 0.5f) / safeGridW.toFloat()
                val px = (u * bw).toInt().safeCoerceIn(0, bw - 1)
                val argb = sampleBankArgb(px, py)
                val alpha = (argb ushr 24) and 0xFF
                val r = (argb ushr 16) and 0xFF
                val g = (argb ushr 8) and 0xFF
                val b = argb and 0xFF

                val isWaterRim = alpha >= 50 && b > 195 && g > 205 && r < 225
                if (alpha < 80 || isWaterRim) {
                    isRawWater[rowOff + gx] = true
                    if (gx < minWaterGx) minWaterGx = gx
                    if (gx > maxWaterGx) maxWaterGx = gx
                } else if (alpha > 200) {
                    val isDirtCliff = r > g + 8 && r > 135 && b < 160
                    if (!isDirtCliff) {
                        isRawGrass[rowOff + gx] = true
                        if (gx > lastGrassGx) lastGrassGx = gx
                        if (gx < firstGrassGx) firstGrassGx = gx
                    }
                }
            }

            if (maxWaterGx >= minWaterGx) {
                rowHasWater[gy] = true
                rowWaterMinU[gy] = if (bankSide.isLeftBank) {
                    val shoreGx = if (lastGrassGx >= 0) minOf(minWaterGx, lastGrassGx + 1) else minWaterGx
                    ((shoreGx + 0.5f) / safeGridW.toFloat()).safeCoerceIn(0f, 0.45f)
                } else {
                    0f
                }
                rowWaterMaxU[gy] = if (bankSide.isLeftBank) {
                    1f
                } else {
                    val shoreGx = if (firstGrassGx < safeGridW) maxOf(maxWaterGx, firstGrassGx - 1) else maxWaterGx
                    ((shoreGx + 0.5f) / safeGridW.toFloat()).safeCoerceIn(0.55f, 1f)
                }
            }
        }

        val erodedGrassSide = ByteArray(total) { BANK_NONE }
        var sumU = 0f
        var sumV = 0f
        var grassCount = 0

        fun erodeBank(rx: Int, ry: Int): Int {
            val safeRx = rx.safeCoerceIn(0, (safeGridW / 4).safeCoerceIn(0, safeGridW))
            val safeRy = ry.safeCoerceIn(0, (safeGridH / 4).safeCoerceIn(0, safeGridH))
            var count = 0
            for (gy in safeRy until (safeGridH - safeRy)) {
                val rowOff = gy * safeGridW
                val v = (gy + 0.5f) / safeGridH.toFloat()
                for (gx in 0 until safeGridW) {
                    val idx = rowOff + gx
                    if (!isRawGrass[idx]) continue
                    var allGrass = true
                    outer@ for (dy in -safeRy..safeRy) {
                        val nRow = (gy + dy) * safeGridW
                        for (dx in -safeRx..safeRx) {
                            val nx = gx + dx
                            // Outer screen edge touching the bank is continuous land, not a cliff
                            if (bankSide.isLeftBank && nx < 0) continue
                            if (!bankSide.isLeftBank && nx >= safeGridW) continue
                            if (nx !in 0 until safeGridW || !isRawGrass[nRow + nx]) {
                                allGrass = false
                                break@outer
                            }
                        }
                    }
                    if (allGrass) {
                        erodedGrassSide[idx] = targetSide
                        sumU += (gx + 0.5f) / safeGridW.toFloat()
                        sumV += v
                        grassCount++
                        count++
                    }
                }
            }
            return count
        }

        if (erodeBank(grassErodeRx, grassErodeRy) == 0) {
            erodeBank(1, 1)
        }

        val erodedWater = BooleanArray(total)
        fun erodeWater(rx: Int, ry: Int): Int {
            val safeRx = rx.safeCoerceIn(0, (safeGridW / 4).safeCoerceIn(0, safeGridW))
            val safeRy = ry.safeCoerceIn(0, (safeGridH / 4).safeCoerceIn(0, safeGridH))
            var count = 0
            for (gy in safeRy until (safeGridH - safeRy)) {
                val rowOff = gy * safeGridW
                for (gx in safeRx until (safeGridW - safeRx)) {
                    val idx = rowOff + gx
                    if (!isRawWater[idx]) continue
                    var allWater = true
                    outer@ for (dy in -safeRy..safeRy) {
                        val nRow = (gy + dy) * safeGridW
                        for (dx in -safeRx..safeRx) {
                            if (!isRawWater[nRow + (gx + dx)]) {
                                allWater = false
                                break@outer
                            }
                        }
                    }
                    if (allWater) {
                        erodedWater[idx] = true
                        count++
                    }
                }
            }
            return count
        }

        if (erodeWater(waterErodeRx, waterErodeRy) == 0) {
            erodeWater(2, 2)
        }

        val cx = if (grassCount > 0) (sumU / grassCount).safeCoerceIn(0f, 1f) else if (bankSide.isLeftBank) 0.16f else 0.84f
        val cy = if (grassCount > 0) (sumV / grassCount).safeCoerceIn(0f, 1f) else 0.56f

        return RawStreamMaskGrid(
            gridW = safeGridW,
            gridH = safeGridH,
            erodedGrassSide = erodedGrassSide,
            erodedWater = erodedWater,
            rowWaterMinU = rowWaterMinU,
            rowWaterMaxU = rowWaterMaxU,
            rowHasWater = rowHasWater,
            leftCentroidU = if (bankSide.isLeftBank) cx else 0.16f,
            leftCentroidV = if (bankSide.isLeftBank) cy else 0.56f,
            rightCentroidU = if (!bankSide.isLeftBank) cx else 0.84f,
            rightCentroidV = if (!bankSide.isLeftBank) cy else 0.56f,
        )
    }

    /** Returns monotonic `(minU, maxU)` in mask texture space `[0f..1f]` at vertical `v`. */
    fun waterBoundsAtV(raw: RawStreamMaskGrid, v: Float): Pair<Float, Float>? {
        if (!v.isFinite() || raw.gridH <= 0) return null
        val gy = (v.safeCoerceIn(0f, 1f) * (raw.gridH - 1)).toInt().safeCoerceIn(0, raw.gridH - 1)
        if (raw.rowHasWater[gy]) {
            val l = raw.rowWaterMinU[gy].safeCoerceIn(0f, 1f)
            val r = raw.rowWaterMaxU[gy].safeCoerceIn(l, 1f)
            return l to r
        }
        for (offset in 1..12) {
            if (gy - offset >= 0 && raw.rowHasWater[gy - offset]) {
                val l = raw.rowWaterMinU[gy - offset].safeCoerceIn(0f, 1f)
                val r = raw.rowWaterMaxU[gy - offset].safeCoerceIn(l, 1f)
                return l to r
            }
            if (gy + offset < raw.gridH && raw.rowHasWater[gy + offset]) {
                val l = raw.rowWaterMinU[gy + offset].safeCoerceIn(0f, 1f)
                val r = raw.rowWaterMaxU[gy + offset].safeCoerceIn(l, 1f)
                return l to r
            }
        }
        return null
    }
}
