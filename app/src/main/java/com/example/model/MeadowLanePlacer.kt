package com.example.model

import kotlin.math.abs
import kotlin.random.Random

data class MeadowObstacle(
    val normX: Float,
    val lane: DepthLane,
    val halfWidth: Float = 0.095f,
    val ownerUid: Long? = null,
)

object MeadowLanePlacer {

    const val MAX_ITEMS_PER_LANE = 3
    const val MAX_SAME_LAYER_OVERLAP_FRACTION = 0.10f
    const val GENTLE_NUMBER_SCALE = 1.35f
    val GENTLE_NUMBER_LANES: List<DepthLane> = listOf(DepthLane.TREE_LEVEL, DepthLane.FOREGROUND)

    /** Normalized visual width on a landscape viewport for a 60dp (74dp expression) token on [lane], scaled by [tokenScale]. */
    fun tokenVisualWidthNorm(
        lane: DepthLane,
        isExpression: Boolean = false,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        tokenScale: Float = 1.0f,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        val widthDp = (if (isExpression) 74f else 60f) * tokenScale.coerceIn(0.5f, 3.0f)
        return (widthDp / (360f * safeAspect)) * lane.depthScale
    }

    /** Normalized visual width for a 52dp dropped seed on [lane]. */
    fun seedVisualWidthNorm(
        lane: DepthLane,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        return (52f / (360f * safeAspect)) * lane.depthScale
    }

    /** Normalized visual width for a 58dp 10-bug treasure bag on [lane]. */
    fun bagVisualWidthNorm(
        lane: DepthLane,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        return (58f / (360f * safeAspect)) * lane.depthScale
    }

    /**
     * Minimum horizontal center-to-center distance between two same-layer meadow objects of widths
     * [widthA] and [widthB] so neither overlaps the other by more than [maxOverlapFraction] (default 10%).
     */
    fun minCenterDistanceForMaxOverlap(
        widthA: Float,
        widthB: Float,
        maxOverlapFraction: Float = MAX_SAME_LAYER_OVERLAP_FRACTION,
    ): Float {
        val clampedOverlap = maxOverlapFraction.coerceIn(0f, 0.50f)
        return (widthA + widthB) * 0.5f - clampedOverlap * minOf(widthA, widthB)
    }

    /** Total non-trunk usable horizontal span available on [lane] for resting meadow items. */
    fun usableHorizontalSpanForLane(
        lane: DepthLane,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val minX = minXForLane(lane)
        val maxX = maxXForLane(lane)
        val half = occlusionHalfWidth(lane, stage, cameraZoom, aspectRatio)
        if (half <= 0f) return (maxX - minX).coerceAtLeast(0.05f)
        val trunkL = (0.50f - half).safeCoerceIn(minX, maxX)
        val trunkR = (0.50f + half).safeCoerceIn(minX, maxX)
        val leftSpan = (trunkL - minX).coerceAtLeast(0f)
        val rightSpan = (maxX - trunkR).coerceAtLeast(0f)
        return (leftSpan + rightSpan).coerceAtLeast(0.05f)
    }

    /**
     * Scans all 4 meadow depth lanes (excluding [excludeLane] if provided) for the best genuinely
     * non-overlapping `(lane, normX)` slot that clears all existing same-lane items (<=10% overlap)
     * and all same-lane animal/prop obstacles. Returns `null` only if every lane is completely full.
     */
    fun findOpenSlotAcrossLanes(
        preferredX: Float,
        itemWidthNormAtLane: (DepthLane) -> Float,
        existingByLane: Map<DepthLane, List<Pair<Float, Float>>>,
        obstacles: List<MeadowObstacle>,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        excludeLane: DepthLane? = null,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        allowedLanes: List<DepthLane> = DepthLane.entries,
    ): Pair<DepthLane, Float>? {
        var bestLane: DepthLane? = null
        var bestX = preferredX
        var bestScore = Float.MAX_VALUE

        val candidateLanes = allowedLanes.ifEmpty { DepthLane.entries }.filter { it != excludeLane }
        for (lane in candidateLanes) {
            val minX = minXForLane(lane)
            val maxX = maxXForLane(lane)
            val half = occlusionHalfWidth(lane, stage, cameraZoom, aspectRatio)
            val itemW = itemWidthNormAtLane(lane)
            val laneExisting = existingByLane[lane].orEmpty()
            val laneObstacles = obstacles.filter { it.lane == lane }
            val samples = 32
            for (s in 0..samples) {
                val cx = minX + (maxX - minX) * (s.toFloat() / samples)
                if (half > 0f && cx in (0.50f - half)..(0.50f + half)) continue
                var blocked = false
                for ((ex, ew) in laneExisting) {
                    val req = minCenterDistanceForMaxOverlap(itemW, ew)
                    if (abs(cx - ex) < req) {
                        blocked = true
                        break
                    }
                }
                if (blocked) continue
                for (obs in laneObstacles) {
                    val req = itemW * 0.5f + obs.halfWidth * 0.85f
                    if (abs(cx - obs.normX) < req) {
                        blocked = true
                        break
                    }
                }
                if (blocked) continue
                // Score favors less-crowded lanes and horizontal proximity to preferredX
                val crowdPenalty = laneExisting.size * 0.16f + laneObstacles.size * 0.08f
                val score = abs(cx - preferredX) + crowdPenalty
                if (score < bestScore) {
                    bestScore = score
                    bestLane = lane
                    bestX = cx
                }
            }
        }
        return bestLane?.let { it to bestX }
    }

    /**
     * Isotropic exclusion half-width around the tree trunk on the 3 rear lanes (`TREE_LEVEL`, `BACK`, `FAR_BACK`),
     * synchronized with all 6 camera zoom branches (`3.50 -> 2.20 -> 1.60 -> 1.20 -> 0.95 -> 0.65`)
     * and divided by [aspectRatio] so the protected trunk corridor stays physically identical across 16:9 and 20:9.
     */
    fun occlusionHalfWidth(
        lane: DepthLane,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        if (lane == DepthLane.FOREGROUND) return 0f
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        val clampedZoom = cameraZoom.coerceIn(0.65f, 3.50f)
        val zoomOutNorm = (((3.50f / clampedZoom) - 1f) / ((3.50f / 0.65f) - 1f)).coerceIn(0f, 1f)
        return when (lane) {
            DepthLane.FOREGROUND -> 0f
            DepthLane.TREE_LEVEL -> (0.12f + zoomOutNorm * 0.14f) / safeAspect
            DepthLane.BACK, DepthLane.FAR_BACK -> (0.18f + zoomOutNorm * 0.16f) / safeAspect
        }
    }

    fun isOccludedByTree(
        normX: Float,
        lane: DepthLane,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Boolean {
        val half = occlusionHalfWidth(lane, stage, cameraZoom, aspectRatio)
        if (half <= 0f) return false
        return normX in (0.50f - half)..(0.50f + half)
    }

    /**
     * Safe horizontal bands per lane across the landscape meadow:
     * - FOREGROUND (`0.80f`) stays strictly inside `[0.20f..0.85f]` to stay clear of the bottom-left
     *   Shake + Taming cluster (`<= 0.19f`) and bottom-right Wooden Chest (`>= 0.86f`) on 16:9 (640dp).
     * - TREE_LEVEL (`0.72f`) spans `[0.14f..0.86f]` cleanly above the bottom corner HUD buttons.
     * - Rear lanes (`BACK`, `FAR_BACK`) span `[0.10f..0.90f]` with trunk-occlusion avoidance.
     */
    fun minXForLane(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.20f
        DepthLane.TREE_LEVEL -> 0.14f
        else -> 0.10f
    }

    fun maxXForLane(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.85f
        DepthLane.TREE_LEVEL -> 0.86f
        else -> 0.90f
    }

    fun isBlockedByBottomHud(normX: Float, lane: DepthLane): Boolean =
        normX < minXForLane(lane) || normX > maxXForLane(lane)

    fun resolveSafeX(
        rawX: Float,
        lane: DepthLane,
        stage: TreeStage,
        existingXInSameLane: List<Float>,
        obstacles: List<MeadowObstacle> = emptyList(),
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        tokenScale: Float = 1.0f,
    ): Float {
        val minX = minXForLane(lane)
        val maxX = maxXForLane(lane)
        var x = rawX.safeCoerceIn(minX, maxX)

        val half = occlusionHalfWidth(lane, stage, cameraZoom, aspectRatio)
        if (half > 0f && x in (0.50f - half)..(0.50f + half)) {
            x = if (x < 0.50f) {
                (0.50f - half - 0.025f).coerceAtLeast(minX)
            } else {
                (0.50f + half + 0.025f).coerceAtMost(maxX)
            }
        }

        val tokenWidth = tokenVisualWidthNorm(lane, aspectRatio = aspectRatio, tokenScale = tokenScale)
        val sameLayerTokenMinDist = minCenterDistanceForMaxOverlap(tokenWidth, tokenWidth)
        val laneObstacles = buildList {
            existingXInSameLane.forEach { add(it to sameLayerTokenMinDist) }
            obstacles.filter { it.lane == lane }.forEach { add(it.normX to (tokenWidth * 0.5f + it.halfWidth * 0.85f)) }
        }

        // Separate horizontally from other resting items, HUD-adjacent interactive props, and critters on the same lane
        var hitBoundaryLoop = false
        for (attempt in 0 until 8) {
            val conflict = laneObstacles.firstOrNull { (ox, radius) -> abs(ox - x) < radius } ?: break
            val (conflictX, conflictRadius) = conflict
            val pushDir = if (x >= conflictX) 1f else -1f
            var candidate = (conflictX + pushDir * (conflictRadius + 0.012f)).safeCoerceIn(minX, maxX)
            if (half > 0f && candidate in (0.50f - half)..(0.50f + half)) {
                candidate = if (pushDir > 0f) {
                    (0.50f + half + 0.025f).coerceAtMost(maxX)
                } else {
                    (0.50f - half - 0.025f).coerceAtLeast(minX)
                }
            }
            if (abs(candidate - x) < 0.008f) {
                hitBoundaryLoop = true
                break
            }
            x = candidate
        }

        // Deterministic oscillation-free fallback if a boundary or tight obstacle cluster blocked greedy nudging
        val stillConflicting = hitBoundaryLoop || laneObstacles.any { (ox, radius) -> abs(ox - x) < radius }
        if (stillConflicting && laneObstacles.isNotEmpty()) {
            val samples = 48
            var bestClearX: Float? = null
            var bestClearDist = Float.MAX_VALUE
            var bestFallbackX = x
            var bestFallbackMargin = -Float.MAX_VALUE
            for (s in 0..samples) {
                val cx = minX + (maxX - minX) * (s.toFloat() / samples)
                if (half > 0f && cx in (0.50f - half)..(0.50f + half)) continue
                val minMargin = laneObstacles.minOf { (ox, radius) -> abs(ox - cx) - radius }
                if (minMargin >= 0f) {
                    val d = abs(cx - rawX)
                    if (d < bestClearDist) {
                        bestClearDist = d
                        bestClearX = cx
                    }
                }
                if (minMargin > bestFallbackMargin) {
                    bestFallbackMargin = minMargin
                    bestFallbackX = cx
                }
            }
            x = bestClearX ?: bestFallbackX
        }
        return x.safeCoerceIn(minX, maxX)
    }

    fun pickBalancedLane(
        laneCounts: Map<DepthLane, Int>,
        preferredX: Float,
        stage: TreeStage,
        random: Random = Random,
        obstacles: List<MeadowObstacle> = emptyList(),
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        allowedLanes: List<DepthLane> = DepthLane.entries,
        tokenScale: Float = 1.0f,
    ): DepthLane {
        val allLanes = allowedLanes.ifEmpty { DepthLane.entries }
        val underCap = allLanes.filter { lane ->
            val count = laneCounts[lane] ?: 0
            val tokenW = tokenVisualWidthNorm(lane, aspectRatio = aspectRatio, tokenScale = tokenScale)
            val usableSpan = usableHorizontalSpanForLane(lane, stage, cameraZoom, aspectRatio)
            val physicalCap = (usableSpan / (tokenW * 0.90f)).toInt().safeCoerceIn(2, MAX_ITEMS_PER_LANE)
            count < physicalCap
        }
        val pool = underCap.ifEmpty {
            allLanes.filter { (laneCounts[it] ?: 0) < MAX_ITEMS_PER_LANE }.ifEmpty { allLanes }
        }

        val minCount = pool.minOf { laneCounts[it] ?: 0 }
        val leastCrowded = pool.filter { (laneCounts[it] ?: 0) == minCount }

        val nonOccludedBest = leastCrowded.filter { lane ->
            val clippedX = preferredX.safeCoerceIn(minXForLane(lane), maxXForLane(lane))
            val hitsObstacle = obstacles.any { it.lane == lane && abs(it.normX - clippedX) < it.halfWidth }
            !isOccludedByTree(preferredX, lane, stage, cameraZoom, aspectRatio) && !hitsObstacle
        }
        val candidates = nonOccludedBest.ifEmpty {
            leastCrowded.filter { !isOccludedByTree(preferredX, it, stage, cameraZoom, aspectRatio) }.ifEmpty { leastCrowded }
        }
        return candidates[random.nextInt(candidates.size)]
    }

    fun pickBounceLane(
        currentLane: DepthLane,
        normX: Float,
        laneCounts: Map<DepthLane, Int>,
        stage: TreeStage,
        random: Random = Random,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        allowedLanes: List<DepthLane> = DepthLane.entries,
    ): DepthLane {
        val allowed = allowedLanes.ifEmpty { DepthLane.entries }
        val rawAdjacent = when (currentLane) {
            DepthLane.FAR_BACK -> listOf(DepthLane.BACK)
            DepthLane.BACK -> listOf(DepthLane.FAR_BACK, DepthLane.TREE_LEVEL)
            DepthLane.TREE_LEVEL -> listOf(DepthLane.BACK, DepthLane.FOREGROUND)
            DepthLane.FOREGROUND -> listOf(DepthLane.TREE_LEVEL)
        }
        val adjacent = rawAdjacent.filter { it in allowed }.ifEmpty {
            allowed.sortedBy { abs(it.zTier - currentLane.zTier) }.take(1)
        }
        val currentCount = laneCounts[currentLane] ?: 0
        val betterAdjacent = adjacent.filter {
            (laneCounts[it] ?: 0) <= currentCount && !isOccludedByTree(normX, it, stage, cameraZoom, aspectRatio)
        }
        val targetPool = betterAdjacent.ifEmpty {
            adjacent.filter { (laneCounts[it] ?: 0) < MAX_ITEMS_PER_LANE }
        }
        if (targetPool.isEmpty()) return if (currentLane in allowed) currentLane else allowed.last()
        return targetPool[random.nextInt(targetPool.size)]
    }

    fun nearestLaneForY(
        normY: Float,
        normX: Float,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        allowedLanes: List<DepthLane> = DepthLane.entries,
    ): DepthLane {
        val pool = allowedLanes.ifEmpty { DepthLane.entries }
        val sorted = pool.sortedBy { abs(it.groundY - normY) }
        return sorted.firstOrNull { !isOccludedByTree(normX, it, stage, cameraZoom, aspectRatio) } ?: pool.last()
    }

    fun randomTiltZ(random: Random = Random): Float {
        return (random.nextFloat() * 90f - 45f).coerceIn(-45f, 45f)
    }
}
