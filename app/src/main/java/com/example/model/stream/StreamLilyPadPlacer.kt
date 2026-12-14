package com.example.model.stream

import com.example.model.TreeGeometryHelper
import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamBitmapTerrainMask
import com.example.model.scenes.StreamLilyPad
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Pure-Kotlin randomized lily pad placer for [com.example.model.WorldScene.STREAM_OF_KNOWLEDGE]:
 * preserves all existing lily pad rendering/sizing/physics logic ([StreamLilyPadCatalog],
 * [StreamLilyPadPhysics]) while arranging pads into valid, non-overlapping random positions
 * across the open water channel.
 *
 * Every coordinate, footprint radius, margin, and separation ratio is guarded via [safeCoerceIn].
 */
object StreamLilyPadPlacer {
    const val DEFAULT_PAD_COUNT: Int = 10
    const val DEFAULT_MIN_PAD_Y: Float = 0.275f
    const val DEFAULT_MAX_PAD_Y: Float = 0.850f
    const val MIN_PAIR_EUCLIDEAN_CLEARANCE: Float = 0.082f
    private const val CANDIDATE_DARTS_PER_PAD: Int = 56
    private const val FALLBACK_GRID_SAMPLES: Int = 11

    /**
     * Normalized elliptical footprint `(halfW, halfH)` for a lily pad at depth progress `t in [0f..1f]`
     * on a landscape viewport with [aspectRatio], synchronized with [StreamLilyPadCatalog]'s
     * 1/6 far-to-near linear perspective ratio so overlap checks reflect true visual pad sizes.
     */
    fun padFootprintNorm(
        depthT: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> {
        val safeT = if (depthT.isFinite()) depthT.safeCoerceIn(0f, 1f) else 0.5f
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val ratio = StreamLilyPadCatalog.FAR_TO_NEAR_SCALE_RATIO
        val perspective = (ratio + safeT * (1f - ratio)).safeCoerceIn(ratio, 1f)
        // Near pad width ~= 96dp on ~420dp landscape height -> halfH ~= 0.078f, halfW ~= (0.114f / aspect)
        val halfWidthNorm = ((0.114f / safeAspect) * perspective).safeCoerceIn(0.008f, 0.14f)
        val halfHeightNorm = (0.078f * perspective).safeCoerceIn(0.008f, 0.12f)
        return halfWidthNorm to halfHeightNorm
    }

    /**
     * Normalized elliptical separation ratio between two lily pads:
     * - `< 1.0f`: abnormal overlap or visual crowding
     * - `>= 1.0f`: cleanly separated with swimming clearance
     */
    fun pairSeparationRatio(
        xA: Float,
        yA: Float,
        xB: Float,
        yB: Float,
        minPadNormY: Float = DEFAULT_MIN_PAD_Y,
        maxPadNormY: Float = DEFAULT_MAX_PAD_Y,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        clearanceMultiplier: Float = 1.18f,
    ): Float {
        if (!xA.isFinite() || !yA.isFinite() || !xB.isFinite() || !yB.isFinite()) return 0f
        val safeMinY = if (minPadNormY.isFinite()) minPadNormY.safeCoerceIn(0f, 0.95f) else DEFAULT_MIN_PAD_Y
        val safeMaxY = if (maxPadNormY.isFinite()) maxPadNormY.safeCoerceIn(safeMinY + 0.05f, 1f) else DEFAULT_MAX_PAD_Y
        val span = (safeMaxY - safeMinY).coerceAtLeast(0.05f)
        val tA = ((yA - safeMinY) / span).safeCoerceIn(0f, 1f)
        val tB = ((yB - safeMinY) / span).safeCoerceIn(0f, 1f)
        val (wA, hA) = padFootprintNorm(tA, aspectRatio)
        val (wB, hB) = padFootprintNorm(tB, aspectRatio)
        val safeMult = if (clearanceMultiplier.isFinite()) clearanceMultiplier.safeCoerceIn(0.8f, 2.5f) else 1.18f
        val reqX = ((wA + wB) * safeMult).safeCoerceIn(0.025f, 0.45f)
        val reqY = ((hA + hB) * safeMult).safeCoerceIn(0.025f, 0.35f)
        return hypot((xA - xB) / reqX, (yA - yB) / reqY)
    }

    /** Returns `true` if any pair in [pads] exhibits abnormal overlap or falls below [minEuclideanDist]. */
    fun hasAbnormalOverlap(
        pads: List<StreamLilyPad>,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        minEuclideanDist: Float = 0.075f,
    ): Boolean {
        if (pads.size <= 1) return false
        val minY = pads.minOf { it.normY }
        val maxY = pads.maxOf { it.normY }
        val safeMinDist = if (minEuclideanDist.isFinite()) minEuclideanDist.safeCoerceIn(0.01f, 0.5f) else 0.075f
        for (i in pads.indices) {
            val a = pads[i]
            val ax = a.centerNormX()
            val ay = a.normY
            for (j in i + 1 until pads.size) {
                val b = pads[j]
                val bx = b.centerNormX()
                val by = b.normY
                if (hypot(ax - bx, ay - by) < safeMinDist) return true
                val ratio = pairSeparationRatio(
                    xA = ax,
                    yA = ay,
                    xB = bx,
                    yB = by,
                    minPadNormY = minY,
                    maxPadNormY = maxY,
                    aspectRatio = aspectRatio,
                    clearanceMultiplier = 1.02f,
                )
                if (ratio < 1.0f) return true
            }
        }
        return false
    }

    /**
     * Generates [count] valid, randomly arranged [StreamLilyPad]s inside the water channel defined by
     * [waterBoundsAtY], stratified from upstream (`minPadNormY`) to foreground (`maxPadNormY`) with
     * random per-band Y jitter and rejection-sampled X coordinates so pads never abnormally overlap
     * or clip into the riverbank / screen edges.
     */
    fun placeRandomLilyPads(
        count: Int = DEFAULT_PAD_COUNT,
        waterBoundsAtY: (Float) -> Pair<Float, Float>,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        random: Random = Random.Default,
        minPadNormY: Float = DEFAULT_MIN_PAD_Y,
        maxPadNormY: Float = DEFAULT_MAX_PAD_Y,
    ): List<StreamLilyPad> {
        val safeCount = count.safeCoerceIn(1, 16)
        val safeMinY = if (minPadNormY.isFinite()) minPadNormY.safeCoerceIn(0.24f, 0.85f) else DEFAULT_MIN_PAD_Y
        val safeMaxY = if (maxPadNormY.isFinite()) maxPadNormY.safeCoerceIn(safeMinY + 0.08f, 0.90f) else DEFAULT_MAX_PAD_Y
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val ySpan = (safeMaxY - safeMinY).coerceAtLeast(0.08f)
        val stepY = if (safeCount > 1) ySpan / (safeCount - 1).toFloat() else 0f

        val placed = ArrayList<StreamLilyPad>(safeCount)

        for (id in 0 until safeCount) {
            val frac = if (safeCount > 1) id.toFloat() / (safeCount - 1).toFloat() else 0.5f
            // Anchor outermost pads (id = 0 and id = last) cleanly near min/max Y so perspective 1/6 stays true
            val bandCenterY = safeMinY + ySpan * frac
            val maxJitterY = when {
                id == 0 || id == safeCount - 1 -> (stepY * 0.08f).safeCoerceIn(0f, 0.008f)
                else -> (stepY * 0.28f).safeCoerceIn(0f, 0.022f)
            }
            val bandLowY = (bandCenterY - maxJitterY).safeCoerceIn(safeMinY, safeMaxY)
            val bandHighY = (bandCenterY + maxJitterY).safeCoerceIn(bandLowY, safeMaxY)

            val (padHalfW, _) = padFootprintNorm(frac, safeAspect)
            val validCandidates = ArrayList<Pair<Float, Float>>(CANDIDATE_DARTS_PER_PAD)
            var bestFallbackX = 0.5f
            var bestFallbackY = bandCenterY
            var bestFallbackScore = -Float.MAX_VALUE

            fun evaluateCandidate(candX: Float, candY: Float) {
                var minPairRatio = Float.MAX_VALUE
                var minEuclid = Float.MAX_VALUE
                for (prev in placed) {
                    val px = prev.fixedNormX ?: prev.centerNormX()
                    val py = prev.normY
                    val d = hypot(candX - px, candY - py)
                    if (d < minEuclid) minEuclid = d
                    val ratio = pairSeparationRatio(
                        xA = candX,
                        yA = candY,
                        xB = px,
                        yB = py,
                        minPadNormY = safeMinY,
                        maxPadNormY = safeMaxY,
                        aspectRatio = safeAspect,
                        clearanceMultiplier = 1.22f,
                    )
                    if (ratio < minPairRatio) minPairRatio = ratio
                }
                val isConflictFree = placed.isEmpty() ||
                    (minPairRatio >= 1.0f && minEuclid >= MIN_PAIR_EUCLIDEAN_CLEARANCE)
                if (isConflictFree) {
                    validCandidates += candX to candY
                }
                val score = if (placed.isEmpty()) 1f else minOf(minPairRatio, 2.0f) + minOf(minEuclid / 0.12f, 1.5f)
                if (score > bestFallbackScore) {
                    bestFallbackScore = score
                    bestFallbackX = candX
                    bestFallbackY = candY
                }
            }

            // 1. Random dart-throwing inside the safe open-water span
            for (attempt in 0 until CANDIDATE_DARTS_PER_PAD) {
                val candY = if (bandHighY > bandLowY) {
                    (bandLowY + random.nextFloat() * (bandHighY - bandLowY)).safeCoerceIn(safeMinY, safeMaxY)
                } else {
                    bandCenterY
                }
                val (rawL, rawR) = waterBoundsAtY(candY)
                val safeL = minOf(rawL, rawR).safeCoerceIn(0f, 1f)
                val safeR = maxOf(rawL, rawR).safeCoerceIn(safeL, 1f)
                val channelW = (safeR - safeL).coerceAtLeast(0f)
                val edgeMargin = (padHalfW + 0.022f).safeCoerceIn(0.022f, (channelW * 0.36f).coerceAtLeast(0.022f))
                val minX = (safeL + edgeMargin).safeCoerceIn(0.04f, 0.96f)
                val maxX = (safeR - edgeMargin).safeCoerceIn(minX, 0.96f)
                val candX = if (maxX > minX) {
                    (minX + random.nextFloat() * (maxX - minX)).safeCoerceIn(minX, maxX)
                } else {
                    StreamBankGeometry.safeWaterClampedX((safeL + safeR) * 0.5f, safeL, safeR, insetMargin = 0.02f)
                }
                evaluateCandidate(candX, candY)
            }

            // 2. Deterministic fallback grid scan if random darts were tight
            if (validCandidates.isEmpty()) {
                val (rawL, rawR) = waterBoundsAtY(bandCenterY)
                val safeL = minOf(rawL, rawR).safeCoerceIn(0f, 1f)
                val safeR = maxOf(rawL, rawR).safeCoerceIn(safeL, 1f)
                val channelW = (safeR - safeL).coerceAtLeast(0f)
                val edgeMargin = (padHalfW + 0.018f).safeCoerceIn(0.018f, (channelW * 0.38f).coerceAtLeast(0.018f))
                val minX = (safeL + edgeMargin).safeCoerceIn(0.04f, 0.96f)
                val maxX = (safeR - edgeMargin).safeCoerceIn(minX, 0.96f)
                for (s in 0 until FALLBACK_GRID_SAMPLES) {
                    val u = s.toFloat() / (FALLBACK_GRID_SAMPLES - 1).toFloat()
                    val candX = (minX + u * (maxX - minX)).safeCoerceIn(minX, maxX)
                    evaluateCandidate(candX, bandCenterY)
                }
            }

            val (chosenX, chosenY) = if (validCandidates.isNotEmpty()) {
                validCandidates[random.nextInt(validCandidates.size)]
            } else {
                bestFallbackX to bestFallbackY
            }

            val (rawL, rawR) = waterBoundsAtY(chosenY)
            val safeL = minOf(rawL, rawR).safeCoerceIn(0f, 1f)
            val safeR = maxOf(rawL, rawR).safeCoerceIn(safeL, 1f)
            val center = (safeL + safeR) * 0.5f
            val channelW = (safeR - safeL).coerceAtLeast(0.05f)
            val relOffset = ((chosenX - center) / channelW).safeCoerceIn(-0.45f, 0.45f)
            val radiusPx = (5f + frac * 25f).safeCoerceIn(5f, 30f)

            placed += StreamLilyPad(
                id = id,
                normY = chosenY.safeCoerceIn(safeMinY, safeMaxY),
                relRiverOffset = relOffset,
                baseRadiusPx = radiusPx,
                hasLotusFlower = (id % 3 == 0),
                fixedNormX = chosenX.safeCoerceIn(0.03f, 0.97f),
            )
        }

        // Ensure pads stay sorted upstream -> foreground so index 0 is farthest and last is nearest
        return placed
            .sortedBy { it.normY }
            .mapIndexed { sortedIdx, pad ->
                val frac = if (safeCount > 1) sortedIdx.toFloat() / (safeCount - 1).toFloat() else 0.5f
                pad.copy(
                    id = sortedIdx,
                    baseRadiusPx = (5f + frac * 25f).safeCoerceIn(5f, 30f),
                    hasLotusFlower = (sortedIdx % 3 == 0),
                )
            }
    }

    /**
     * Generates [count] valid, randomly arranged [StreamLilyPad]s strictly on decoded `SAFE_WATER`
     * mask cells from [safeWaterPoints], avoiding abnormal overlap across all pairs.
     */
    fun placeRandomLilyPadsFromMask(
        safeWaterPoints: List<StreamBitmapTerrainMask.GridPoint>,
        count: Int = DEFAULT_PAD_COUNT,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        random: Random = Random.Default,
    ): List<StreamLilyPad> {
        val eligible = safeWaterPoints
            .filter { it.v in 0.06f..0.88f && it.normY in 0.255f..0.865f && it.normX in 0.04f..0.96f }
            .ifEmpty { safeWaterPoints }
        if (eligible.isEmpty()) {
            return placeRandomLilyPads(
                count = count,
                waterBoundsAtY = { y ->
                    val t = ((y - 0.22f) / 0.78f).safeCoerceIn(0f, 1f)
                    StreamBankProfileCatalog.waterBoundsUAtT(StreamBankSide.LEFT, t)
                },
                aspectRatio = aspectRatio,
                random = random,
            )
        }

        val safeCount = count.safeCoerceIn(1, 16)
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val minY = eligible.minOf { it.normY }.safeCoerceIn(0.24f, 0.85f)
        val maxY = eligible.maxOf { it.normY }.safeCoerceIn(minY + 0.08f, 0.90f)
        val spanY = (maxY - minY).coerceAtLeast(0.08f)
        val bandHalf = ((spanY / safeCount.toFloat()) * 0.62f).safeCoerceIn(0.015f, 0.12f)

        val chosenPts = ArrayList<StreamBitmapTerrainMask.GridPoint>(safeCount)

        for (id in 0 until safeCount) {
            val frac = if (safeCount > 1) id.toFloat() / (safeCount - 1).toFloat() else 0.5f
            val desiredY = minY + spanY * frac
            val inBand = eligible.filter { abs(it.normY - desiredY) <= bandHalf }.ifEmpty { eligible }

            val conflictFree = ArrayList<StreamBitmapTerrainMask.GridPoint>(32)
            var bestFallback = inBand.first()
            var bestFallbackScore = -Float.MAX_VALUE

            val sampleCap = minOf(inBand.size, 80)
            for (s in 0 until sampleCap) {
                val pt = inBand[random.nextInt(inBand.size)]
                var minRatio = Float.MAX_VALUE
                var minEuclid = Float.MAX_VALUE
                for (u in chosenPts) {
                    val d = hypot(pt.normX - u.normX, pt.normY - u.normY)
                    if (d < minEuclid) minEuclid = d
                    val ratio = pairSeparationRatio(
                        xA = pt.normX,
                        yA = pt.normY,
                        xB = u.normX,
                        yB = u.normY,
                        minPadNormY = minY,
                        maxPadNormY = maxY,
                        aspectRatio = safeAspect,
                        clearanceMultiplier = 1.18f,
                    )
                    if (ratio < minRatio) minRatio = ratio
                }
                if (chosenPts.isEmpty() || (minRatio >= 1.0f && minEuclid >= MIN_PAIR_EUCLIDEAN_CLEARANCE)) {
                    conflictFree += pt
                }
                val score = if (chosenPts.isEmpty()) 1f else minOf(minRatio, 2.0f) + minOf(minEuclid / 0.12f, 1.5f)
                if (score > bestFallbackScore) {
                    bestFallbackScore = score
                    bestFallback = pt
                }
            }

            val picked = if (conflictFree.isNotEmpty()) {
                conflictFree[random.nextInt(conflictFree.size)]
            } else {
                bestFallback
            }
            chosenPts += picked
        }

        return chosenPts
            .sortedBy { it.normY }
            .mapIndexed { sortedIdx, pt ->
                val frac = if (safeCount > 1) sortedIdx.toFloat() / (safeCount - 1).toFloat() else 0.5f
                val radiusPx = (5f + frac * 25f).safeCoerceIn(5f, 30f)
                StreamLilyPad(
                    id = sortedIdx,
                    normY = pt.normY.safeCoerceIn(0.24f, 0.90f),
                    relRiverOffset = ((pt.normX - 0.5f) * 0.9f).safeCoerceIn(-0.45f, 0.45f),
                    baseRadiusPx = radiusPx,
                    hasLotusFlower = (sortedIdx % 3 == 0),
                    fixedNormX = pt.normX.safeCoerceIn(0.03f, 0.97f),
                    maskU = pt.u.safeCoerceIn(0f, 1f),
                    maskV = pt.v.safeCoerceIn(0f, 1f),
                )
            }
    }
}
