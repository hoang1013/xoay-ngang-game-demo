package com.example.model

import kotlin.math.pow

/**
 * Anchor alignment mode used when positioning an entity's bounding box in screen space:
 * - [BOTTOM_CENTER]: Feet / base rest directly on the entity's ground coordinate (ground animals).
 * - [CENTER]: Geometric center aligns with the entity's world coordinate (flying creatures & tree nests).
 */
enum class EntityAnchor {
    BOTTOM_CENTER,
    CENTER,
}

/**
 * Canonical catalog of world entity keys with reference sizes (`baseWorldUnits`)
 * and default anchor points, covering both existing creatures and upcoming forest wildlife.
 */
enum class WorldEntityKey(
    val baseWorldUnits: Float,
    val defaultAnchor: EntityAnchor,
) {
    // Nhóm Bọ (Insects)
    BEE(EntityWorldScaleConfig.BEE, EntityAnchor.CENTER),
    ANT(EntityWorldScaleConfig.ANT, EntityAnchor.BOTTOM_CENTER),
    CATERPILLAR(EntityWorldScaleConfig.CATERPILLAR, EntityAnchor.BOTTOM_CENTER),
    BEETLE(EntityWorldScaleConfig.BEETLE, EntityAnchor.CENTER),
    SNAIL(EntityWorldScaleConfig.SNAIL, EntityAnchor.BOTTOM_CENTER),
    BUTTERFLY(EntityWorldScaleConfig.BUTTERFLY, EntityAnchor.CENTER),
    FIREFLY(EntityWorldScaleConfig.BEE, EntityAnchor.CENTER),

    // Thú nhỏ & Tổ (Small creatures & Nests)
    FROG(EntityWorldScaleConfig.FROG, EntityAnchor.BOTTOM_CENTER),
    GECKO(EntityWorldScaleConfig.GECKO, EntityAnchor.CENTER),
    SPARROW(EntityWorldScaleConfig.SPARROW, EntityAnchor.CENTER),
    MOUSE(EntityWorldScaleConfig.MOUSE, EntityAnchor.BOTTOM_CENTER),
    WOODPECKER(EntityWorldScaleConfig.WOODPECKER, EntityAnchor.CENTER),
    BEEHIVE(EntityWorldScaleConfig.BEEHIVE, EntityAnchor.CENTER),
    ANT_NEST(EntityWorldScaleConfig.ANT_NEST, EntityAnchor.CENTER),

    // Thú vừa & lớn (Medium & Large animals)
    BEAVER(EntityWorldScaleConfig.BEAVER, EntityAnchor.BOTTOM_CENTER),
    SNAKE(EntityWorldScaleConfig.SNAKE, EntityAnchor.BOTTOM_CENTER),
    BOAR(EntityWorldScaleConfig.BOAR, EntityAnchor.BOTTOM_CENTER),
    WOLF(EntityWorldScaleConfig.WOLF, EntityAnchor.BOTTOM_CENTER),
    EAGLE(EntityWorldScaleConfig.EAGLE, EntityAnchor.CENTER),
    TIGER(EntityWorldScaleConfig.TIGER, EntityAnchor.BOTTOM_CENTER),
    LION(EntityWorldScaleConfig.LION, EntityAnchor.BOTTOM_CENTER),
    BEAR(EntityWorldScaleConfig.BEAR, EntityAnchor.BOTTOM_CENTER),
    RHINO(EntityWorldScaleConfig.RHINO, EntityAnchor.BOTTOM_CENTER),
    ELEPHANT(EntityWorldScaleConfig.ELEPHANT, EntityAnchor.BOTTOM_CENTER),
    GIRAFFE(EntityWorldScaleConfig.GIRAFFE, EntityAnchor.BOTTOM_CENTER),
}

/**
 * Kid-Friendly 5-Tier Cartoon Scale classification (reference `360.dp` landscape height, `TREE_LEVEL` depth):
 * - [TIER_1A_TINY_INSECT]: Ant, Bee, Caterpillar (`~22..26dp` @ Lv 8–9, `~19..22dp` @ Lv 16, hitbox `>= 48dp`)
 * - [TIER_1B_MED_INSECT]: Beetle/Ladybug, Snail, Butterfly (`~28..33dp` @ Lv 8–9, `~23..27dp` @ Lv 16, hitbox `>= 48dp`)
 * - [TIER_2_SMALL]: Frog, Mouse, Gecko, Squirrel, Sparrow, Woodpecker (`~45..49dp` @ Lv 8–9, `~38..42dp` @ Lv 16, hitbox `>= 52dp`)
 * - [TIER_3_MEDIUM]: Beaver, Snake, Boar, Wolf (`~84..92dp` @ Lv 8–9, `~67..74dp` @ Lv 16)
 * - [TIER_4_LARGE]: Eagle, Tiger, Lion, Bear (`~132..142dp` @ Lv 8–9, `~106..114dp` @ Lv 16)
 * - [TIER_5B_GIANT_HEAVY]: Elephant (`~184dp` / `~0.51H` @ Lv 8–9 -> `~147dp` / `~0.41H` @ Lv 16, cap `<= 0.54H`)
 * - [TIER_5A_GIANT_TALL]: Giraffe (`~238dp` / `~0.66H` @ Lv 8–9 -> `~190dp` / `~0.53H` @ Lv 16, cap `<= 0.68H`, stays cleanly in View 1)
 */
enum class CreatureScaleTier(
    val maxHeightFraction: Float,
    val minHitboxDp: Float,
    val hasSmallTierFloor: Boolean,
) {
    TIER_1A_TINY_INSECT(maxHeightFraction = 0.11f, minHitboxDp = 48f, hasSmallTierFloor = true),
    TIER_1B_MED_INSECT(maxHeightFraction = 0.14f, minHitboxDp = 48f, hasSmallTierFloor = true),
    TIER_2_SMALL(maxHeightFraction = 0.22f, minHitboxDp = 52f, hasSmallTierFloor = true),
    TIER_3_MEDIUM(maxHeightFraction = 0.32f, minHitboxDp = 52f, hasSmallTierFloor = false),
    TIER_4_LARGE(maxHeightFraction = 0.45f, minHitboxDp = 52f, hasSmallTierFloor = false),
    TIER_5B_GIANT_HEAVY(maxHeightFraction = 0.54f, minHitboxDp = 52f, hasSmallTierFloor = false),
    TIER_5A_GIANT_TALL(maxHeightFraction = 0.68f, minHitboxDp = 52f, hasSmallTierFloor = false),
}

/**
 * Centralized Kid-Friendly 5-Tier Cartoon world-scale configuration separating rendered visual size
 * (`visualDp`) from accessible touch hitboxes (`hitboxDp`), calibrated against `360.dp` landscape
 * height and `DepthLane.TREE_LEVEL` (`0.96f`).
 */
object EntityWorldScaleConfig {
    const val DEFAULT_DENSITY: Float = 3.0f
    const val WORLD_UNIT_TO_DP: Float = 0.42f
    const val REFERENCE_SCREEN_HEIGHT_DP: Float = 360f
    const val MIN_DISPLAY_DP: Float = 14f
    const val ZOOM_COMPRESS_KNEE: Float = 1.22f
    const val SMALL_TIER_SOFT_FLOOR: Float = 0.84f

    const val TINY_INSECT_MAX_HEIGHT_FRACTION: Float = 0.11f
    const val INSECT_MAX_HEIGHT_FRACTION: Float = 0.14f
    const val SMALL_ANIMAL_MAX_HEIGHT_FRACTION: Float = 0.22f
    const val MEDIUM_ANIMAL_MAX_HEIGHT_FRACTION: Float = 0.32f
    const val LARGE_ANIMAL_MAX_HEIGHT_FRACTION: Float = 0.45f
    const val GIANT_HEAVY_MAX_HEIGHT_FRACTION: Float = 0.54f
    const val GIANT_TALL_MAX_HEIGHT_FRACTION: Float = 0.68f
    const val GIANT_MAX_HEIGHT_FRACTION: Float = GIANT_TALL_MAX_HEIGHT_FRACTION

    const val STANDARD_TOKEN_SIZE_DP: Float = 60f
    const val EXPRESSION_CARD_WIDTH_DP: Float = 74f
    const val GENTLE_NUMBER_VISUAL_MULTIPLIER: Float = 1.35f

    fun numberTokenScaleMultiplier(
        parentMode: ParentDifficultyMode,
        isNumber: Boolean,
    ): Float = if (parentMode == ParentDifficultyMode.GENTLE && isNumber) {
        GENTLE_NUMBER_VISUAL_MULTIPLIER
    } else {
        1.0f
    }

    fun tokenBoxWidthDp(
        isExpression: Boolean,
        parentMode: ParentDifficultyMode,
        isNumber: Boolean,
    ): Float {
        val base = if (isExpression) EXPRESSION_CARD_WIDTH_DP else STANDARD_TOKEN_SIZE_DP
        return base * numberTokenScaleMultiplier(parentMode, isNumber)
    }

    fun tokenBoxHeightDp(
        parentMode: ParentDifficultyMode,
        isNumber: Boolean,
    ): Float = STANDARD_TOKEN_SIZE_DP * numberTokenScaleMultiplier(parentMode, isNumber)

    fun tokenHitboxSizeDp(
        boxWidthDp: Float,
        boxHeightDp: Float,
    ): Pair<Float, Float> = maxOf(boxWidthDp, 48f) to maxOf(boxHeightDp, 48f)

    // Tier 1A — Tiny Insects (~22..26dp @ Lv 8–9, ~19..22dp @ Lv 16, ~26..30dp @ Lv 1–3)
    const val BEE: Float = 57f
    const val ANT: Float = 60f
    const val CATERPILLAR: Float = 64f

    // Tier 1B — Medium Insects (~28..33dp @ Lv 8–9, ~23..27dp @ Lv 16, ~32..38dp @ Lv 1–3)
    const val BEETLE: Float = 71f
    const val SNAIL: Float = 76f
    const val BUTTERFLY: Float = 81f

    // Tier 2 — Small Creatures & Nests (~45..49dp @ Lv 8–9, ~38..42dp @ Lv 16, ~50..54dp @ Lv 1–3)
    const val FROG: Float = 112f
    const val GECKO: Float = 112f
    const val MOUSE: Float = 114f
    const val SPARROW: Float = 118f
    const val WOODPECKER: Float = 121f
    const val BEEHIVE: Float = 124f
    const val ANT_NEST: Float = 124f

    /**
     * Visual fill compensation for `/assets/bird/fly.png` (whose 800x800 cells include generous
     * upstroke-wing transparent margins above/below the sparrow body) so the sparrow's visible
     * body size matches the tightly-cropped woodpecker sprite 1:1.
     */
    const val SPARROW_VISUAL_BODY_MATCH_SCALE: Float = 1.58f

    // Tier 3 — Medium Animals (~84..92dp @ Lv 8–9, ~67..74dp @ Lv 16)
    const val BEAVER: Float = 208f
    const val SNAKE: Float = 214f
    const val BOAR: Float = 222f
    const val WOLF: Float = 228f

    // Tier 4 — Large Animals (~132..142dp @ Lv 8–9, ~106..114dp @ Lv 16)
    const val EAGLE: Float = 328f
    const val TIGER: Float = 336f
    const val LION: Float = 344f
    const val BEAR: Float = 352f
    const val RHINO: Float = 360f

    // Tier 5B — Giant Heavy (~184dp / ~0.51H @ Lv 8–9 -> ~147dp / ~0.41H @ Lv 16)
    const val ELEPHANT: Float = 456f

    // Tier 5A — Giant Tall (~238dp / ~0.66H @ Lv 8–9 -> ~190dp / ~0.53H @ Lv 16, stays cleanly inside View 1)
    const val GIRAFFE: Float = 590f

    /** Classifies any entity's [baseWorldUnits] into its canonical Kid-Friendly 5-Tier scale group. */
    fun scaleTierFor(baseWorldUnits: Float): CreatureScaleTier = when {
        baseWorldUnits <= CATERPILLAR + 1.5f -> CreatureScaleTier.TIER_1A_TINY_INSECT
        baseWorldUnits <= BUTTERFLY + 1.5f -> CreatureScaleTier.TIER_1B_MED_INSECT
        baseWorldUnits < BEAVER - 1.5f -> CreatureScaleTier.TIER_2_SMALL
        baseWorldUnits < EAGLE - 1.5f -> CreatureScaleTier.TIER_3_MEDIUM
        baseWorldUnits < ELEPHANT - 1.5f -> CreatureScaleTier.TIER_4_LARGE
        baseWorldUnits < GIRAFFE - 1.5f -> CreatureScaleTier.TIER_5B_GIANT_HEAVY
        else -> CreatureScaleTier.TIER_5A_GIANT_TALL
    }

    /**
     * Gentle unified world scale curve across all 16 tree levels (~20% reduction from Lv 8 to Lv 16):
     * - Lv 1–3 (`zoom ~1.80f..1.62f`): `~1.10f`
     * - Lv 4–7 (`zoom ~1.54f..1.30f`): `~1.04f`
     * - Lv 8–9 (`zoom 1.22f` — standard 2-View anchor): `1.00f`
     * - Lv 10–11 (`zoom 1.08f`): `0.93f`
     * - Lv 12–13 (`zoom 0.90f` — Ancient): `~0.82f`
     * - Lv 14–16 (`zoom 0.85f` — Giant): `0.80f` (with smooth `0.84f` soft floor for Tier 1 & Tier 2)
     */
    fun unifiedScaleByZoom(
        cameraZoom: Float,
        applySmallTierFloor: Boolean = false,
    ): Float {
        val z = cameraZoom.coerceAtLeast(0.1f)
        val raw = when {
            z < 0.85f -> 0.80f * (z / 0.85f)
            z <= 0.98f -> lerp(0.80f, 0.86f, (z - 0.85f) / (0.98f - 0.85f))
            z <= 1.08f -> lerp(0.86f, 0.93f, (z - 0.98f) / (1.08f - 0.98f))
            z <= 1.22f -> lerp(0.93f, 1.00f, (z - 1.08f) / (1.22f - 1.08f))
            z <= 1.46f -> lerp(1.00f, 1.04f, (z - 1.22f) / (1.46f - 1.22f))
            z <= 1.70f -> lerp(1.04f, 1.10f, (z - 1.46f) / (1.70f - 1.46f))
            else -> 1.10f + ((z - 1.70f) * 0.15f).coerceAtMost(0.03f)
        }
        return if (applySmallTierFloor && raw < 1.00f && z >= 0.85f) {
            val t = ((raw - 0.80f) / (1.00f - 0.80f)).coerceIn(0f, 1f)
            lerp(SMALL_TIER_SOFT_FLOOR, 1.00f, t)
        } else {
            raw
        }
    }

    /** Backwards-compatible alias delegating to [unifiedScaleByZoom]. */
    fun effectiveCreatureZoom(cameraZoom: Float): Float = unifiedScaleByZoom(cameraZoom, applySmallTierFloor = false)

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction.coerceIn(0f, 1f)

    /** Per-tier maximum visual height as a fraction of viewport height (`dp`). */
    fun maxHeightFractionFor(baseWorldUnits: Float): Float =
        scaleTierFor(baseWorldUnits).maxHeightFraction

    /** Minimum accessible touch target (`dp`) for a given species size: `>= 48dp` for Tier 1, `>= 52dp` for Tier 2+. */
    fun minHitboxDpFor(baseWorldUnits: Float): Float =
        scaleTierFor(baseWorldUnits).minHitboxDp

    /** Separates accessible touch hitbox size (`dp`) from rendered visual sprite size (`visualDp`). */
    fun computeHitboxSizeDp(visualDp: Float, baseWorldUnits: Float): Float =
        maxOf(visualDp, minHitboxDpFor(baseWorldUnits))

    /** Pixel equivalent of [computeHitboxSizeDp] for Jetpack Compose pointer containers. */
    fun computeHitboxSizePx(
        visualPx: Float,
        baseWorldUnits: Float,
        density: Float = DEFAULT_DENSITY,
    ): Float {
        val safeDensity = density.coerceAtLeast(1f)
        val minPx = minHitboxDpFor(baseWorldUnits) * safeDensity
        return maxOf(visualPx, minPx)
    }

    /**
     * Density-independent landscape display size in `dp`, calibrated against [REFERENCE_SCREEN_HEIGHT_DP]
     * (`360dp`) using [unifiedScaleByZoom] and tier-specific height caps.
     */
    fun computeDisplaySizeDp(
        baseWorldUnits: Float,
        cameraZoom: Float,
        screenHeightDp: Float,
        depthScaleFactor: Float,
    ): Float {
        val safeHeightDp = screenHeightDp.coerceAtLeast(240f)
        val heightScale = (safeHeightDp / REFERENCE_SCREEN_HEIGHT_DP).coerceIn(0.85f, 1.35f)
        val tier = scaleTierFor(baseWorldUnits)
        val effectiveZoom = unifiedScaleByZoom(
            cameraZoom = cameraZoom,
            applySmallTierFloor = tier.hasSmallTierFloor,
        )
        val rawDp = baseWorldUnits * WORLD_UNIT_TO_DP * effectiveZoom * heightScale * depthScaleFactor
        val maxDp = (safeHeightDp * tier.maxHeightFraction).coerceAtLeast(MIN_DISPLAY_DP)
        return rawDp.safeCoerceIn(MIN_DISPLAY_DP, maxDp)
    }

    fun computeDisplaySizeDp(
        baseWorldUnits: Float,
        cameraZoom: Float,
        screenHeightDp: Float,
        depthLane: DepthLane,
    ): Float = computeDisplaySizeDp(
        baseWorldUnits = baseWorldUnits,
        cameraZoom = cameraZoom,
        screenHeightDp = screenHeightDp,
        depthScaleFactor = depthLane.scaleFactor,
    )

    fun computeDisplaySizeDp(
        entity: WorldEntityKey,
        cameraZoom: Float,
        screenHeightDp: Float,
        depthLane: DepthLane,
    ): Float = computeDisplaySizeDp(
        baseWorldUnits = entity.baseWorldUnits,
        cameraZoom = cameraZoom,
        screenHeightDp = screenHeightDp,
        depthScaleFactor = depthLane.scaleFactor,
    )

    /**
     * Converts density-independent [computeDisplaySizeDp] into live pixels for Compose rendering.
     */
    fun computeDisplaySizePx(
        baseWorldUnits: Float,
        cameraZoom: Float,
        screenHeightPx: Float,
        depthLane: DepthLane,
        density: Float = DEFAULT_DENSITY,
    ): Float = computeDisplaySizePx(
        baseWorldUnits = baseWorldUnits,
        cameraZoom = cameraZoom,
        screenHeightPx = screenHeightPx,
        depthScaleFactor = depthLane.scaleFactor,
        density = density,
    )

    fun computeDisplaySizePx(
        entity: WorldEntityKey,
        cameraZoom: Float,
        screenHeightPx: Float,
        depthLane: DepthLane,
        density: Float = DEFAULT_DENSITY,
    ): Float = computeDisplaySizePx(
        baseWorldUnits = entity.baseWorldUnits,
        cameraZoom = cameraZoom,
        screenHeightPx = screenHeightPx,
        depthScaleFactor = depthLane.scaleFactor,
        density = density,
    )

    fun computeDisplaySizePx(
        baseWorldUnits: Float,
        cameraZoom: Float,
        screenHeightPx: Float,
        depthScaleFactor: Float,
        density: Float = DEFAULT_DENSITY,
    ): Float {
        val safeDensity = density.coerceAtLeast(1f)
        val screenHeightDp = (screenHeightPx / safeDensity).coerceAtLeast(240f)
        return (computeDisplaySizeDp(baseWorldUnits, cameraZoom, screenHeightDp, depthScaleFactor) * safeDensity)
            .coerceAtLeast(1f)
    }

    /**
     * Converts an entity's anchor point `(anchorXPx, anchorYPx)` and rendered box dimensions into
     * top-left pixel coordinates:
     * - [EntityAnchor.BOTTOM_CENTER]: horizontally centered, bottom edge sits directly on `anchorYPx`.
     * - [EntityAnchor.CENTER]: horizontally and vertically centered on `(anchorXPx, anchorYPx)`.
     */
    fun computeTopLeftPx(
        anchorXPx: Float,
        anchorYPx: Float,
        boxWidthPx: Float,
        boxHeightPx: Float,
        anchor: EntityAnchor,
    ): Pair<Float, Float> {
        val left = anchorXPx - boxWidthPx * 0.5f
        val top = when (anchor) {
            EntityAnchor.BOTTOM_CENTER -> anchorYPx - boxHeightPx
            EntityAnchor.CENTER -> anchorYPx - boxHeightPx * 0.5f
        }
        return left to top
    }

    fun entityKeyFor(kind: EcosystemCreatureKind): WorldEntityKey = when (kind) {
        EcosystemCreatureKind.INCHWORM -> WorldEntityKey.CATERPILLAR
        EcosystemCreatureKind.ANT -> WorldEntityKey.ANT
        EcosystemCreatureKind.SNAIL -> WorldEntityKey.SNAIL
        EcosystemCreatureKind.WOODPECKER -> WorldEntityKey.WOODPECKER
        EcosystemCreatureKind.EAGLE -> WorldEntityKey.EAGLE
        EcosystemCreatureKind.BEAVER -> WorldEntityKey.BEAVER
        EcosystemCreatureKind.SNAKE -> WorldEntityKey.SNAKE
        EcosystemCreatureKind.WILD_BOAR -> WorldEntityKey.BOAR
        EcosystemCreatureKind.TIGER_LEOPARD -> WorldEntityKey.TIGER
        EcosystemCreatureKind.FOREST_BEAR -> WorldEntityKey.BEAR
        EcosystemCreatureKind.RHINO -> WorldEntityKey.RHINO
        EcosystemCreatureKind.FOREST_ELEPHANT -> WorldEntityKey.ELEPHANT
        EcosystemCreatureKind.GIRAFFE -> WorldEntityKey.GIRAFFE
    }

    fun baseWorldUnitsFor(kind: EcosystemCreatureKind): Float = entityKeyFor(kind).baseWorldUnits

    fun anchorFor(
        kind: EcosystemCreatureKind,
        isClimbingTrunk: Boolean = false,
        isOnCanopy: Boolean = false,
    ): EntityAnchor {
        if (isClimbingTrunk || isOnCanopy) return EntityAnchor.CENTER
        return entityKeyFor(kind).defaultAnchor
    }

    fun baseWorldUnitsFor(kind: TreeNestKind): Float = when (kind) {
        TreeNestKind.BEEHIVE -> BEEHIVE
        TreeNestKind.ANT_NEST -> ANT_NEST
        TreeNestKind.BUTTERFLY_EGGS -> BUTTERFLY
    }

    fun anchorFor(kind: TreeNestKind): EntityAnchor = EntityAnchor.CENTER

    // Insect LOD optimization thresholds (2-View zoom curve 1.80f..0.85f):
    // - Detailed Sprite + tappable + damage: cameraZoom > 1.00f (Lv 1..11)
    // - Colored-dot LOD + touch-through + 0f damage: synchronized across LOWER_ROOT, UPPER_CANOPY & PANORAMA when cameraZoom <= 1.00f (Lv 12..16)
    const val INSECT_DETAILED_MIN_ZOOM: Float = 1.08f
    const val INSECT_LOD_ZOOM_THRESHOLD: Float = 1.00f
    const val INSECT_LOD_MIN_DOT_DP: Float = 3.5f
    const val INSECT_LOD_MAX_DOT_DP: Float = 6.5f

    /** Individual insect species subject to colored-dot LOD when cameraZoom <= 1.00f across both tree views. */
    val LOD_INSECT_KEYS: Set<WorldEntityKey> = setOf(
        WorldEntityKey.ANT,
        WorldEntityKey.CATERPILLAR,
        WorldEntityKey.BEETLE,
        WorldEntityKey.SNAIL,
        WorldEntityKey.BUTTERFLY,
        WorldEntityKey.BEE,
        WorldEntityKey.FIREFLY,
    )

    fun isInsectLodActive(
        cameraZoom: Float,
        @Suppress("UNUSED_PARAMETER") treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    ): Boolean = cameraZoom <= INSECT_LOD_ZOOM_THRESHOLD + 0.0005f

    /**
     * Resolves a uniform depth scale factor for active bugs:
     * - Trunk bugs, perched canopy bugs, and all bugs in View 2 (`UPPER_CANOPY`) share the unified
     *   `DepthLane.TREE_LEVEL.scaleFactor` so View 2 bugs never vary erratically across depth layers
     *   and match View 1 tree-level insect sizing 1:1.
     */
    fun effectiveActiveBugDepthFactor(
        onTreeTrunk: Boolean,
        isPerchedOnTree: Boolean,
        flightScale: Float,
        treeCameraView: TreeCameraView,
    ): Float = if (onTreeTrunk || isPerchedOnTree || treeCameraView == TreeCameraView.UPPER_CANOPY) {
        DepthLane.TREE_LEVEL.scaleFactor
    } else {
        flightScale.coerceIn(0.20f, 1.32f)
    }

    fun isLodInsect(key: WorldEntityKey): Boolean = key in LOD_INSECT_KEYS

    fun isLodInsect(kind: EcosystemCreatureKind): Boolean = isLodInsect(entityKeyFor(kind))

    fun isLodInsect(species: SpeciesId): Boolean = entityKeyFor(species)?.let { it in LOD_INSECT_KEYS } ?: false

    fun shouldUseInsectLod(
        key: WorldEntityKey,
        cameraZoom: Float,
        treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    ): Boolean = isLodInsect(key) && isInsectLodActive(cameraZoom, treeCameraView)

    fun shouldUseInsectLod(
        kind: EcosystemCreatureKind,
        cameraZoom: Float,
        treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    ): Boolean = isLodInsect(kind) && isInsectLodActive(cameraZoom, treeCameraView)

    fun shouldUseInsectLod(
        species: SpeciesId,
        cameraZoom: Float,
        treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    ): Boolean = isLodInsect(species) && isInsectLodActive(cameraZoom, treeCameraView)

    /**
     * Computes proportional LOD dot diameter in `dp` (strictly clamped to `3.5dp..6.5dp`)
     * for the 6 individual insects across `cameraZoom <= 1.00f` (`0.98f`, `0.85f`).
     */
    fun computeInsectLodDotDp(
        entity: WorldEntityKey,
        cameraZoom: Float,
        depthScaleFactor: Float,
    ): Float {
        val sizeFrac = ((entity.baseWorldUnits - BEE) / (BUTTERFLY - BEE)).coerceIn(0f, 1f)
        val zoomFrac = ((cameraZoom - 0.85f) / (INSECT_LOD_ZOOM_THRESHOLD - 0.85f)).coerceIn(0f, 1f)
        val depthFrac = ((depthScaleFactor - 0.36f) / (1.06f - 0.36f)).coerceIn(0f, 1f)
        val weight = (sizeFrac * 0.50f + zoomFrac * 0.32f + depthFrac * 0.18f).coerceIn(0f, 1f)
        return (INSECT_LOD_MIN_DOT_DP + (INSECT_LOD_MAX_DOT_DP - INSECT_LOD_MIN_DOT_DP) * weight)
            .coerceIn(INSECT_LOD_MIN_DOT_DP, INSECT_LOD_MAX_DOT_DP)
    }

    fun entityKeyFor(species: SpeciesId): WorldEntityKey? = when (species) {
        SpeciesId.HONEY_BEE -> WorldEntityKey.BEE
        SpeciesId.FIREFLY -> WorldEntityKey.FIREFLY
        SpeciesId.ANTS -> WorldEntityKey.ANT
        SpeciesId.CATERPILLAR -> WorldEntityKey.CATERPILLAR
        SpeciesId.LADYBUG -> WorldEntityKey.BEETLE
        SpeciesId.SNAIL -> WorldEntityKey.SNAIL
        SpeciesId.BUTTERFLY, SpeciesId.DRAGONFLY -> WorldEntityKey.BUTTERFLY
        SpeciesId.SMALL_FROG, SpeciesId.LARGE_FROG -> WorldEntityKey.FROG
        SpeciesId.CHAMELEON -> WorldEntityKey.GECKO
        SpeciesId.SPARROW -> WorldEntityKey.SPARROW
        SpeciesId.FIELD_MOUSE -> WorldEntityKey.MOUSE
        SpeciesId.WOODPECKER -> WorldEntityKey.WOODPECKER
        else -> null
    }

    fun baseWorldUnitsFor(species: SpeciesId): Float = when (species) {
        SpeciesId.HONEY_BEE, SpeciesId.FIREFLY -> BEE
        SpeciesId.ANTS -> ANT
        SpeciesId.CATERPILLAR -> CATERPILLAR
        SpeciesId.LADYBUG -> BEETLE
        SpeciesId.SNAIL -> SNAIL
        SpeciesId.BUTTERFLY, SpeciesId.DRAGONFLY -> BUTTERFLY
        SpeciesId.SMALL_FROG -> FROG
        SpeciesId.LARGE_FROG -> WOODPECKER
        SpeciesId.CHAMELEON -> GECKO
        SpeciesId.SPARROW -> SPARROW
        SpeciesId.FIELD_MOUSE -> MOUSE
        SpeciesId.WOODPECKER, SpeciesId.OWL, SpeciesId.PARROT -> WOODPECKER
        SpeciesId.SQUIRREL -> MOUSE * 1.035f
        SpeciesId.WHITE_RABBIT -> MOUSE * 1.08f
        SpeciesId.KITTEN -> MOUSE * 1.12f
        SpeciesId.TORTOISE -> BEAVER * 0.84f
        SpeciesId.PUPPY -> BEAVER * 0.90f
        SpeciesId.KNOWLEDGE_MUSHROOM -> GECKO
        SpeciesId.KNOWLEDGE_TREE, SpeciesId.MEADOW_GRASS, SpeciesId.SUPPORT_VINE -> GECKO
    }

    fun anchorFor(
        species: SpeciesId,
        onTreeTrunk: Boolean = false,
    ): EntityAnchor {
        if (onTreeTrunk) return EntityAnchor.CENTER
        return when (species) {
            SpeciesId.HONEY_BEE,
            SpeciesId.FIREFLY,
            SpeciesId.LADYBUG,
            SpeciesId.BUTTERFLY,
            SpeciesId.DRAGONFLY,
            SpeciesId.SPARROW,
            SpeciesId.WOODPECKER,
            SpeciesId.OWL,
            SpeciesId.PARROT,
            SpeciesId.CHAMELEON,
            -> EntityAnchor.CENTER

            else -> EntityAnchor.BOTTOM_CENTER
        }
    }
}
