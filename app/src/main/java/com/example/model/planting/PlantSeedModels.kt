package com.example.model.planting

import com.example.model.SeedKind

/**
 * Placement rule describing where each seed type can be planted on the Knowledge Tree meadow.
 */
enum class SeedPlacementRule {
    TREE_ROOT_TWO_SPOTS,
    TREE_TRUNK_SLOTS,
    MEADOW_ANYWHERE_CLUSTERABLE,
}

/**
 * The 5 plant seed types stored in the Wooden Chest and droppable by the fly-by sparrow.
 */
enum class PlantSeedType(
    val id: String,
    val titleVi: String,
    val shortTitleVi: String,
    val minTreeLevel: Int,
    val placementRule: SeedPlacementRule,
    val seedIconAssetPath: String,
    val spritesheetAssetPath: String,
) {
    WOOD_SHELF_MUSHROOM(
        id = "wood_shelf_mushroom",
        titleVi = "Hạt mầm Nấm bệ gỗ",
        shortTitleVi = "Nấm bệ gỗ",
        minTreeLevel = 6,
        placementRule = SeedPlacementRule.TREE_TRUNK_SLOTS,
        seedIconAssetPath = "plants/seeds/wood_shelf_mushroom.png",
        spritesheetAssetPath = "plants/sprites/wood_shelf_mushroom_sheet.png",
    ),
    CLIMBING_VINE(
        id = "climbing_vine",
        titleVi = "Hạt mầm Cây dây leo",
        shortTitleVi = "Cây dây leo",
        minTreeLevel = 8,
        placementRule = SeedPlacementRule.TREE_ROOT_TWO_SPOTS,
        seedIconAssetPath = "plants/seeds/climbing_vine.png",
        spritesheetAssetPath = "plants/sprites/climbing_vine_sheet.png",
    ),
    MEADOW_FLOWER(
        id = "meadow_flower",
        titleVi = "Hạt mầm Hoa thảm cỏ",
        shortTitleVi = "Hoa thảm cỏ",
        minTreeLevel = 1,
        placementRule = SeedPlacementRule.MEADOW_ANYWHERE_CLUSTERABLE,
        seedIconAssetPath = "plants/seeds/meadow_flower.png",
        spritesheetAssetPath = "plants/sprites/meadow_flower_sheet.png",
    ),
    REED_GRASS(
        id = "reed_grass",
        titleVi = "Hạt mầm Bông lau",
        shortTitleVi = "Bông lau",
        minTreeLevel = 1,
        placementRule = SeedPlacementRule.MEADOW_ANYWHERE_CLUSTERABLE,
        seedIconAssetPath = "plants/seeds/reed_grass.png",
        spritesheetAssetPath = "plants/sprites/reed_grass_sheet.png",
    ),
    MEADOW_DANDELION(
        id = "meadow_dandelion",
        titleVi = "Hạt mầm Hoa bồ công anh",
        shortTitleVi = "Bồ công anh",
        minTreeLevel = 1,
        placementRule = SeedPlacementRule.MEADOW_ANYWHERE_CLUSTERABLE,
        seedIconAssetPath = "plants/seeds/meadow_dandelion.png",
        spritesheetAssetPath = "plants/sprites/meadow_dandelion_sheet.png",
    );

    companion object {
        fun fromId(id: String?): PlantSeedType? {
            if (id.isNullOrBlank()) return null
            val normalized = id.trim()
            return entries.firstOrNull {
                it.id.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true)
            }
        }
    }
}

enum class FloraRenderLod {
    DETAILED,
    TINY_WHITE_DOT,
}

enum class PlantAnimationPhase {
    SEED_FALLING,
    SPROUTING,
    GROWING,
    IDLE_SWAY,
    CLUSTER_UPGRADE_BURST,
}

data class PlantedMeadowFlora(
    val id: Long,
    val type: PlantSeedType,
    val normX: Float,
    val normY: Float,
    val clusterLevel: Int = 1,
    val growthProgress: Float = 0f,
    val animationPhase: PlantAnimationPhase = PlantAnimationPhase.SEED_FALLING,
    val phaseElapsedSec: Float = 0f,
    val variantSeed: Int = 0,
)

data class PlantingArrowHint(
    val id: String,
    val worldNormX: Float,
    val worldNormY: Float,
    val tierIndex: Int? = null,
    val rootSide: Int? = null,
    val isClusterHint: Boolean = false,
)

data class SeedPlantingSessionState(
    val isActive: Boolean = false,
    val selectedSeedType: PlantSeedType? = null,
    val lastPlantedWorldX: Float? = null,
    val lastPlantedWorldY: Float? = null,
    val lastPlantedWasClusterUpgrade: Boolean = false,
    val sparkleTrigger: Int = 0,
    val exitCountdownSec: Float = 0f,
)

data class SparrowSeedRollResult(
    val kind: SeedKind,
    val plantSeedType: PlantSeedType? = null,
)
