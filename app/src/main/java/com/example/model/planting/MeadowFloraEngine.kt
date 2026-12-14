package com.example.model.planting

import com.example.model.SeedKind
import com.example.model.TreeGeometryHelper
import com.example.model.safeCoerceIn
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Pure Kotlin domain engine for:
 * - Rolling sparrow seed drops (50% Plant Seeds across all 5 types).
 * - Clamping & clustering meadow flora (Flowers, Reed Grass, Dandelions).
 * - Tree-level relative sizing & Lv 11+ Dandelion white-dot LOD.
 * - Guiding arrow placement hints for all 5 seed types.
 * - Resilient string codecs for DataStore persistence.
 */
object MeadowFloraEngine {

    const val PLANT_SEED_DROP_PROBABILITY: Float = 0.50f
    const val LETTER_SEED_DROP_PROBABILITY: Float = 0.40f
    const val DANDELION_WHITE_DOT_MIN_LEVEL: Int = 11

    const val MEADOW_MIN_X: Float = 0.07f
    const val MEADOW_MAX_X: Float = 0.93f
    const val MEADOW_MIN_Y: Float = 0.55f
    const val MEADOW_MAX_Y: Float = 0.865f

    const val FLOWER_CLUSTER_MERGE_RADIUS: Float = 0.085f
    const val REED_CLUSTER_MERGE_RADIUS: Float = 0.085f
    const val DANDELION_CLUSTER_MERGE_RADIUS: Float = 0.068f

    const val MAX_FLOWER_CLUSTER_LEVEL: Int = 5
    const val MAX_REED_CLUSTER_LEVEL: Int = 4
    const val MAX_DANDELION_CLUSTER_LEVEL: Int = 4
    const val MAX_PLANTED_FLORA_COUNT: Int = 60
    const val GROWTH_DURATION_SEC: Float = 75f

    const val SEED_FALLING_DURATION_SEC: Float = 0.34f
    const val SPROUTING_DURATION_SEC: Float = 0.60f
    const val CLUSTER_BURST_DURATION_SEC: Float = 0.55f

    fun rollSparrowDropSeed(
        isTreeDead: Boolean,
        random: Random = Random.Default,
    ): SparrowSeedRollResult {
        if (isTreeDead) {
            return SparrowSeedRollResult(kind = SeedKind.KNOWLEDGE_TREE, plantSeedType = null)
        }
        val roll = random.nextFloat()
        return when {
            roll < PLANT_SEED_DROP_PROBABILITY -> {
                val allPlantTypes = PlantSeedType.entries
                val picked = allPlantTypes[random.nextInt(allPlantTypes.size)]
                SparrowSeedRollResult(kind = SeedKind.OTHER_PLANT, plantSeedType = picked)
            }
            roll < PLANT_SEED_DROP_PROBABILITY + LETTER_SEED_DROP_PROBABILITY -> {
                SparrowSeedRollResult(kind = SeedKind.LETTER_SEED, plantSeedType = null)
            }
            else -> {
                SparrowSeedRollResult(kind = SeedKind.KNOWLEDGE_TREE, plantSeedType = null)
            }
        }
    }

    fun maxClusterFor(type: PlantSeedType): Int = when (type) {
        PlantSeedType.MEADOW_FLOWER -> MAX_FLOWER_CLUSTER_LEVEL
        PlantSeedType.REED_GRASS -> MAX_REED_CLUSTER_LEVEL
        PlantSeedType.MEADOW_DANDELION -> MAX_DANDELION_CLUSTER_LEVEL
        else -> 1
    }

    fun clusterRadiusFor(type: PlantSeedType): Float = when (type) {
        PlantSeedType.MEADOW_FLOWER -> FLOWER_CLUSTER_MERGE_RADIUS
        PlantSeedType.REED_GRASS -> REED_CLUSTER_MERGE_RADIUS
        PlantSeedType.MEADOW_DANDELION -> DANDELION_CLUSTER_MERGE_RADIUS
        else -> 0.06f
    }

    /**
     * Clamps any meadow coordinate into safe visible grass bounds while nudging points
     * out of the solid trunk base core so planted flora stays visible beside the roots.
     */
    fun clampToValidMeadowSpot(
        rawNormX: Float,
        rawNormY: Float,
        treeLevel: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> {
        val safeAspect = aspectRatio.safeCoerceIn(0.45f, 2.60f)
        var x = rawNormX.safeCoerceIn(MEADOW_MIN_X, MEADOW_MAX_X)
        val y = rawNormY.safeCoerceIn(MEADOW_MIN_Y, MEADOW_MAX_Y)
        val clampedLevel = treeLevel.safeCoerceIn(TreeGeometryHelper.MIN_TREE_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)
        val trunkClearHalfW = ((0.042f + (clampedLevel / 16f) * 0.030f) * (1.78f / safeAspect))
            .safeCoerceIn(0.036f, 0.095f)
        val trunkZoneTop = TreeGeometryHelper.TREE_GROUND_Y - 0.045f
        val trunkZoneBottom = TreeGeometryHelper.TREE_GROUND_Y + 0.025f
        if (abs(x - TreeGeometryHelper.TREE_CENTER_X) < trunkClearHalfW && y in trunkZoneTop..trunkZoneBottom) {
            x = if (x <= TreeGeometryHelper.TREE_CENTER_X) {
                (TreeGeometryHelper.TREE_CENTER_X - trunkClearHalfW).safeCoerceIn(MEADOW_MIN_X, MEADOW_MAX_X)
            } else {
                (TreeGeometryHelper.TREE_CENTER_X + trunkClearHalfW).safeCoerceIn(MEADOW_MIN_X, MEADOW_MAX_X)
            }
        }
        return x to y
    }

    data class PlantMeadowResult(
        val flora: List<PlantedMeadowFlora>,
        val affectedItem: PlantedMeadowFlora,
        val mergedIntoCluster: Boolean,
    )

    /**
     * Plants a meadow flora item (`MEADOW_FLOWER`, `REED_GRASS`, or `MEADOW_DANDELION`) at the
     * chosen position. If an item of the same type already exists nearby (and is below max cluster
     * level), upgrades that cluster into a richer multi-bloom clump instead of creating duplicates.
     */
    fun plantMeadowFlora(
        existing: List<PlantedMeadowFlora>,
        type: PlantSeedType,
        rawNormX: Float,
        rawNormY: Float,
        treeLevel: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        nextId: () -> Long,
        variantSeed: Int = 0,
    ): PlantMeadowResult {
        val (cx, cy) = clampToValidMeadowSpot(
            rawNormX = rawNormX,
            rawNormY = rawNormY,
            treeLevel = treeLevel,
            aspectRatio = aspectRatio,
        )
        val safeAspect = aspectRatio.safeCoerceIn(0.45f, 2.60f)
        val mergeRadius = clusterRadiusFor(type)
        val maxCluster = maxClusterFor(type)

        val candidate = existing
            .filter { it.type == type && it.clusterLevel < maxCluster }
            .map { item ->
                val dist = hypot((item.normX - cx) * safeAspect, item.normY - cy)
                item to dist
            }
            .filter { (_, dist) -> dist <= mergeRadius }
            .minByOrNull { (_, dist) -> dist }
            ?.first

        if (candidate != null) {
            val upgraded = candidate.copy(
                clusterLevel = (candidate.clusterLevel + 1).safeCoerceIn(1, maxCluster),
                growthProgress = maxOf(candidate.growthProgress, 0.35f).safeCoerceIn(0f, 1f),
                animationPhase = PlantAnimationPhase.CLUSTER_UPGRADE_BURST,
                phaseElapsedSec = 0f,
            )
            val nextList = existing.map { if (it.id == candidate.id) upgraded else it }
            return PlantMeadowResult(
                flora = nextList,
                affectedItem = upgraded,
                mergedIntoCluster = true,
            )
        }

        val created = PlantedMeadowFlora(
            id = nextId(),
            type = type,
            normX = cx,
            normY = cy,
            clusterLevel = 1,
            growthProgress = 0.05f,
            animationPhase = PlantAnimationPhase.SEED_FALLING,
            phaseElapsedSec = 0f,
            variantSeed = variantSeed,
        )
        val nextList = (existing + created).takeLast(MAX_PLANTED_FLORA_COUNT)
        return PlantMeadowResult(
            flora = nextList,
            affectedItem = created,
            mergedIntoCluster = false,
        )
    }

    /**
     * Advances growth & phase animation timers for all planted meadow flora.
     * Rain accelerates growth and rain-stop triggers full bloom (matching shelf mushrooms).
     */
    fun stepFloraAnimations(
        items: List<PlantedMeadowFlora>,
        dt: Float,
        isRaining: Boolean,
        wasRaining: Boolean,
    ): List<PlantedMeadowFlora> {
        if (items.isEmpty()) return items
        val safeDt = dt.safeCoerceIn(0f, 0.25f)
        val rainEndedBloom = wasRaining && !isRaining
        val growthMultiplier = if (isRaining) 2.5f else 1.0f

        return items.map { item ->
            val nextGrowth = if (rainEndedBloom) {
                1f
            } else {
                (item.growthProgress + (safeDt * growthMultiplier) / GROWTH_DURATION_SEC).safeCoerceIn(0f, 1f)
            }
            val nextElapsed = item.phaseElapsedSec + safeDt
            val (nextPhase, resolvedElapsed) = when (item.animationPhase) {
                PlantAnimationPhase.SEED_FALLING -> {
                    if (nextElapsed >= SEED_FALLING_DURATION_SEC) {
                        PlantAnimationPhase.SPROUTING to (nextElapsed - SEED_FALLING_DURATION_SEC)
                    } else {
                        PlantAnimationPhase.SEED_FALLING to nextElapsed
                    }
                }
                PlantAnimationPhase.SPROUTING -> {
                    if (nextElapsed >= SPROUTING_DURATION_SEC) {
                        val afterSprout = if (nextGrowth >= 1f) PlantAnimationPhase.IDLE_SWAY else PlantAnimationPhase.GROWING
                        afterSprout to (nextElapsed - SPROUTING_DURATION_SEC)
                    } else {
                        PlantAnimationPhase.SPROUTING to nextElapsed
                    }
                }
                PlantAnimationPhase.CLUSTER_UPGRADE_BURST -> {
                    if (nextElapsed >= CLUSTER_BURST_DURATION_SEC) {
                        val afterBurst = if (nextGrowth >= 1f) PlantAnimationPhase.IDLE_SWAY else PlantAnimationPhase.GROWING
                        afterBurst to (nextElapsed - CLUSTER_BURST_DURATION_SEC)
                    } else {
                        PlantAnimationPhase.CLUSTER_UPGRADE_BURST to nextElapsed
                    }
                }
                PlantAnimationPhase.GROWING -> {
                    if (nextGrowth >= 1f) {
                        PlantAnimationPhase.IDLE_SWAY to 0f
                    } else {
                        PlantAnimationPhase.GROWING to nextElapsed
                    }
                }
                PlantAnimationPhase.IDLE_SWAY -> {
                    PlantAnimationPhase.IDLE_SWAY to nextElapsed
                }
            }
            item.copy(
                growthProgress = nextGrowth,
                animationPhase = nextPhase,
                phaseElapsedSec = resolvedElapsed,
            )
        }
    }

    /**
     * Strictly decreasing scale multiplier from Lv 1 (`1.00f`) down to Lv 16 (`0.26f`) so
     * planted flowers, reeds, and dandelions remain visibly smaller than the Knowledge Tree
     * at every growth stage, emphasizing how tall the tree becomes.
     */
    fun levelScaleMultiplier(treeLevel: Int): Float = when (treeLevel.safeCoerceIn(1, 16)) {
        1 -> 1.00f
        2 -> 0.94f
        3 -> 0.88f
        4 -> 0.80f
        5 -> 0.74f
        6 -> 0.68f
        7 -> 0.63f
        8 -> 0.56f
        9 -> 0.52f
        10 -> 0.46f
        11 -> 0.42f
        12 -> 0.36f
        13 -> 0.33f
        14 -> 0.30f
        15 -> 0.28f
        else -> 0.26f
    }

    fun depthScaleFactor(normY: Float): Float {
        val t = ((normY - MEADOW_MIN_Y) / (MEADOW_MAX_Y - MEADOW_MIN_Y)).safeCoerceIn(0f, 1f)
        return (0.78f + t * 0.36f).safeCoerceIn(0.78f, 1.14f)
    }

    fun flowerVisualHeightDp(
        treeLevel: Int,
        normY: Float,
        clusterLevel: Int,
    ): Float {
        val clusterBoost = 1f + (clusterLevel.safeCoerceIn(1, MAX_FLOWER_CLUSTER_LEVEL) - 1) * 0.08f
        return (18.5f * levelScaleMultiplier(treeLevel) * depthScaleFactor(normY) * clusterBoost)
            .safeCoerceIn(4.8f, 25f)
    }

    /**
     * Dandelions are always strictly smaller than meadow flowers at every tree level `1..16`.
     */
    fun dandelionVisualHeightDp(
        treeLevel: Int,
        normY: Float,
        clusterLevel: Int,
    ): Float {
        val clusterBoost = 1f + (clusterLevel.safeCoerceIn(1, MAX_DANDELION_CLUSTER_LEVEL) - 1) * 0.05f
        val raw = 12.5f * levelScaleMultiplier(treeLevel) * depthScaleFactor(normY) * clusterBoost
        val maxBelowFlower = (flowerVisualHeightDp(treeLevel, normY, clusterLevel) - 1.2f).coerceAtLeast(2.4f)
        return raw.safeCoerceIn(2.6f, maxBelowFlower.coerceAtMost(16.5f))
    }

    fun reedVisualHeightDp(
        treeLevel: Int,
        normY: Float,
        clusterLevel: Int,
    ): Float {
        val clusterBoost = 1f + (clusterLevel.safeCoerceIn(1, MAX_REED_CLUSTER_LEVEL) - 1) * 0.07f
        return (28.0f * levelScaleMultiplier(treeLevel) * depthScaleFactor(normY) * clusterBoost)
            .safeCoerceIn(7.5f, 36f)
    }

    fun dandelionRenderLod(treeLevel: Int): FloraRenderLod =
        if (treeLevel >= DANDELION_WHITE_DOT_MIN_LEVEL) {
            FloraRenderLod.TINY_WHITE_DOT
        } else {
            FloraRenderLod.DETAILED
        }

    fun dandelionWhiteDotRadiusDp(
        treeLevel: Int,
        normY: Float,
    ): Float {
        val lvT = ((treeLevel - DANDELION_WHITE_DOT_MIN_LEVEL) / 5f).safeCoerceIn(0f, 1f)
        val baseRadius = 2.6f - lvT * 1.1f
        return (baseRadius * depthScaleFactor(normY)).safeCoerceIn(1.2f, 3.2f)
    }

    fun computeVineRootSpots(
        treeLevel: Int,
        aspectRatio: Float,
        cameraZoom: Float,
        treeHeightFraction: Float,
    ): List<PlantingArrowHint> {
        val safeAspect = aspectRatio.safeCoerceIn(0.45f, 2.60f)
        val baseBarkHalfWNorm = TreeGeometryHelper.trunkBarkHalfWidthNorm(
            level = treeLevel,
            viewportWidthOverHeight = safeAspect,
            cameraZoom = cameraZoom,
            heightFraction = treeHeightFraction,
        )
        val rootFlareHalfWNorm = baseBarkHalfWNorm * TreeGeometryHelper.trunkVineWidthTaperFactor(treeLevel, 0f)
        val soilGapNorm = (0.024f / safeAspect).safeCoerceIn(0.012f, 0.026f)
        val leftRootX = (TreeGeometryHelper.TREE_CENTER_X - rootFlareHalfWNorm - soilGapNorm).safeCoerceIn(0.22f, 0.45f)
        val rightRootX = (TreeGeometryHelper.TREE_CENTER_X + rootFlareHalfWNorm + soilGapNorm).safeCoerceIn(0.55f, 0.78f)
        val rootY = TreeGeometryHelper.TREE_GROUND_Y + 0.014f
        return listOf(
            PlantingArrowHint(id = "vine_left", worldNormX = leftRootX, worldNormY = rootY, rootSide = -1),
            PlantingArrowHint(id = "vine_right", worldNormX = rightRootX, worldNormY = rootY, rootSide = 1),
        )
    }

    /**
     * Computes animated arrow guiding positions for the active seed type.
     */
    fun computeSuggestedArrows(
        seedType: PlantSeedType,
        treeLevel: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForLevel(treeLevel),
        treeHeightFraction: Float = TreeGeometryHelper.worldHeightFraction(treeLevel),
        plantedMushroomTiers: Set<Int> = emptySet(),
        existingFlora: List<PlantedMeadowFlora> = emptyList(),
        isVinePlanted: Boolean = false,
    ): List<PlantingArrowHint> = when (seedType) {
        PlantSeedType.CLIMBING_VINE -> {
            if (treeLevel < seedType.minTreeLevel || isVinePlanted) {
                emptyList()
            } else {
                computeVineRootSpots(treeLevel, aspectRatio, cameraZoom, treeHeightFraction)
            }
        }
        PlantSeedType.WOOD_SHELF_MUSHROOM -> {
            if (treeLevel < seedType.minTreeLevel) {
                emptyList()
            } else {
                TreeGeometryHelper.treeMushroomPlatforms(
                    treeLevel = treeLevel,
                    aspectRatio = aspectRatio,
                    worldHeightFrac = treeHeightFraction,
                    cameraZoom = cameraZoom,
                    plantedTiers = null,
                )
                    .filter { it.tierIndex !in plantedMushroomTiers }
                    .map { slot ->
                        PlantingArrowHint(
                            id = "mush_tier_${slot.tierIndex}",
                            worldNormX = slot.worldNormX,
                            worldNormY = slot.worldNormY,
                            tierIndex = slot.tierIndex,
                        )
                    }
            }
        }
        PlantSeedType.MEADOW_FLOWER,
        PlantSeedType.REED_GRASS,
        PlantSeedType.MEADOW_DANDELION -> {
            val maxCluster = maxClusterFor(seedType)
            val clusterHints = existingFlora
                .filter { it.type == seedType && it.clusterLevel < maxCluster }
                .takeLast(2)
                .map { existing ->
                    PlantingArrowHint(
                        id = "cluster_${existing.id}",
                        worldNormX = existing.normX,
                        worldNormY = existing.normY,
                        isClusterHint = true,
                    )
                }
            val openCandidates = listOf(
                0.22f to 0.72f,
                0.35f to 0.79f,
                0.65f to 0.79f,
                0.78f to 0.72f,
            ).mapIndexed { index, (rawX, rawY) ->
                val (cx, cy) = clampToValidMeadowSpot(rawX, rawY, treeLevel, aspectRatio)
                PlantingArrowHint(
                    id = "meadow_spot_$index",
                    worldNormX = cx,
                    worldNormY = cy,
                    isClusterHint = false,
                )
            }
            clusterHints + openCandidates
        }
    }

    fun encodePlantSeedCounts(counts: Map<PlantSeedType, Int>): String {
        return PlantSeedType.entries
            .mapNotNull { type ->
                val count = (counts[type] ?: 0).coerceAtLeast(0)
                if (count > 0) "${type.id}:$count" else null
            }
            .joinToString(",")
    }

    fun decodePlantSeedCounts(
        raw: String?,
        legacyOtherSeeds: Int = 0,
    ): Map<PlantSeedType, Int> {
        if (raw == null) {
            return if (legacyOtherSeeds > 0) {
                mapOf(PlantSeedType.MEADOW_FLOWER to legacyOtherSeeds.coerceAtMost(99))
            } else {
                emptyMap()
            }
        }
        if (raw.isBlank()) return emptyMap()
        val result = linkedMapOf<PlantSeedType, Int>()
        raw.split(",").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val type = PlantSeedType.fromId(parts[0])
                val qty = parts[1].trim().toIntOrNull()?.safeCoerceIn(0, 99) ?: 0
                if (type != null && qty > 0) {
                    result[type] = qty
                }
            }
        }
        return result
    }

    fun encodePlantedFlora(items: List<PlantedMeadowFlora>): String {
        if (items.isEmpty()) return ""
        return items.takeLast(MAX_PLANTED_FLORA_COUNT).joinToString(";") { item ->
            val xInt = (item.normX.safeCoerceIn(0f, 1f) * 10_000f).toInt()
            val yInt = (item.normY.safeCoerceIn(0f, 1f) * 10_000f).toInt()
            val gInt = (item.growthProgress.safeCoerceIn(0f, 1f) * 1000f).toInt()
            "${item.id},${item.type.id},$xInt,$yInt,${item.clusterLevel},$gInt,${item.variantSeed}"
        }
    }

    fun decodePlantedFlora(raw: String?): List<PlantedMeadowFlora> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(";").mapNotNull { chunk ->
            val parts = chunk.split(",")
            if (parts.size < 6) return@mapNotNull null
            val id = parts[0].toLongOrNull() ?: return@mapNotNull null
            val type = PlantSeedType.fromId(parts[1]) ?: return@mapNotNull null
            val normX = ((parts[2].toIntOrNull() ?: return@mapNotNull null) / 10_000f)
                .safeCoerceIn(MEADOW_MIN_X, MEADOW_MAX_X)
            val normY = ((parts[3].toIntOrNull() ?: return@mapNotNull null) / 10_000f)
                .safeCoerceIn(MEADOW_MIN_Y, MEADOW_MAX_Y)
            val cluster = (parts[4].toIntOrNull() ?: 1).safeCoerceIn(1, maxClusterFor(type))
            val growth = ((parts[5].toIntOrNull() ?: 0) / 1000f).safeCoerceIn(0f, 1f)
            val variant = parts.getOrNull(6)?.toIntOrNull() ?: 0
            PlantedMeadowFlora(
                id = id,
                type = type,
                normX = normX,
                normY = normY,
                clusterLevel = cluster,
                growthProgress = growth,
                animationPhase = if (growth >= 1f) PlantAnimationPhase.IDLE_SWAY else PlantAnimationPhase.GROWING,
                phaseElapsedSec = 0f,
                variantSeed = variant,
            )
        }.takeLast(MAX_PLANTED_FLORA_COUNT)
    }
}
