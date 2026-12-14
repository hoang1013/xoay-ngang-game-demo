package com.example.model

import kotlin.math.abs

data class AnimalOccupancy(
    val lane: DepthLane,
    val normX: Float,
    val halfWidth: Float,
    val isBusyOrStationary: Boolean = true,
)

data class MeadowAnimalSeparationResult(
    val frogs: List<ActiveFrog>,
    val ecosystemCreatures: List<EcosystemCreature>,
    val wildSquirrel: ActiveSquirrel?,
    val tamedSquirrel: TamedSquirrelHelperState?,
    val companions: List<CompanionCritter>,
)

/**
 * Smart non-blocking animal avoidance on the Central Meadow ("Đi thì lách, Dừng mới tách"):
 *
 * 1. **Moving / Jumping Animals Never Get Blocked**:
 *    Actively walking/crawling/hunting/approaching/fleeing animals and mid-air hopping Frogs/Squirrels
 *    are NEVER pushed horizontally in X and NEVER forced off their DepthLane. They always travel
 *    uninterrupted to their target (including Squirrels touching/probing/taking numbers).
 * 2. **Micro Depth-Weave (`subDepthOffsetY` in `[-0.012f..+0.012f]`)**:
 *    When a moving ground animal passes another animal on the same [DepthLane], it smoothly weaves
 *    its `subDepthOffsetY` toward the clearer side on the lane (slightly forward or slightly back),
 *    then smoothly returns to `0f` once clear. Hopping Frogs & Squirrels arc naturally overhead.
 * 3. **Idle-Only Smooth Separation & Veteran Layer Hop**:
 *    Only when two stationary animals rest too closely on the same [DepthLane] does gentle dt-scaled
 *    horizontal sliding apply; if space is tight or overlap is heavy, the veteran idle animal that was
 *    there earlier actively launches a smooth hop onto an open [DepthLane] instead of teleporting.
 * 4. **Y-Sorted Z-Order (`groundAnimalZIndex`)**:
 *    Provides a unified monotonic zIndex per [DepthLane] based on actual foot Y (`baseLaneY + subDepthOffsetY`),
 *    with airborne priority for Frogs and Squirrels during parabolic jumps.
 */
object MeadowAnimalSeparator {

    const val MAX_SUB_DEPTH_OFFSET_Y: Float = 0.012f
    private const val MIN_X: Float = 0.08f
    private const val MAX_X: Float = 0.92f
    private const val OVERLAP_TOLERANCE_FACTOR: Float = 0.92f
    private const val IDLE_SLIDE_MAX_SPEED_X: Float = 0.34f
    private const val WEAVE_LERP_RATE: Float = 8.0f
    private const val WEAVE_RETURN_RATE: Float = 5.5f
    private const val WEAVE_PROXIMITY_MULT: Float = 1.22f
    private const val VETERAN_HOP_OVERLAP_THRESHOLD: Float = 0.74f

    private enum class AnimalKind {
        FROG,
        ECOSYSTEM_CREATURE,
        WILD_SQUIRREL,
        TAMED_SQUIRREL,
        GROUND_SPARROW,
        COMPANION,
    }

    private enum class MotionRole {
        /** Actively walking, crawling, seeking, chasing, fleeing, or mid-air hopping — NEVER pushed in X. */
        ACTIVE_MOVING,
        /** Stationary while executing an action (aiming frog, perched sparrow, trunk-attacking beast) — pinned. */
        BUSY_STATIONARY,
        /** Resting / idle on ground — may smoothly slide or launch a veteran evade hop when crowded. */
        IDLE_STATIONARY,
    }

    private class AnimalBody(
        val uid: Long,
        val kind: AnimalKind,
        val listIndex: Int,
        var lane: DepthLane,
        var x: Float,
        var subDepthOffsetY: Float,
        val halfWidth: Float,
        val baseHalfWidth: Float,
        val role: MotionRole,
        val isAirborneHopping: Boolean,
        val canEvadeHopLane: Boolean,
        var evadeTarget: Pair<DepthLane, Float>? = null,
    )

    fun halfWidthForFrog(
        lane: DepthLane,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        variant: FrogVariant = FrogVariant.GREEN_DEFAULT,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        val variantMult = if (variant == FrogVariant.PURPLE_GIANT_TOAD) {
            FrogVariantRules.PURPLE_TOAD_HALF_WIDTH_MULTIPLIER
        } else {
            1.0f
        }
        return ((if (isLarge) 0.100f else 0.078f) * variantMult / safeAspect) * lane.depthScale
    }

    fun halfWidthForCreature(
        lane: DepthLane,
        kind: EcosystemCreatureKind,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        val baseH = when (kind) {
            EcosystemCreatureKind.FOREST_ELEPHANT,
            EcosystemCreatureKind.GIRAFFE,
            EcosystemCreatureKind.RHINO,
            EcosystemCreatureKind.FOREST_BEAR -> 0.135f
            EcosystemCreatureKind.WILD_BOAR,
            EcosystemCreatureKind.TIGER_LEOPARD,
            EcosystemCreatureKind.BEAVER -> 0.105f
            EcosystemCreatureKind.SNAKE -> 0.086f
            else -> 0.066f
        }
        return (baseH / safeAspect) * lane.depthScale
    }

    fun halfWidthForSquirrel(
        lane: DepthLane,
        isTamed: Boolean = false,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        return ((if (isTamed) 0.082f else 0.086f) / safeAspect) * lane.depthScale
    }

    /**
     * Unified, flicker-free Compose zIndex for grounded Central Meadow animals.
     * - Strictly monotonic by `effectiveFootY` (`baseLaneY + subDepthOffsetY`) inside each [DepthLane].
     * - Both `FAR_BACK` (`0.56f`) and `BACK` (`0.64f`) sit behind the Knowledge Tree (`0.68f`, z = `3f`).
     * - Airborne hopping Frogs & Squirrels render cleanly in front of grounded neighbors on the same lane.
     * - Tree-root attackers (`isAtTreeRoot = true`) stay neatly in the root depth band `[3.40f..3.54f]`.
     */
    fun groundAnimalZIndex(
        depthLane: DepthLane,
        effectiveFootY: Float,
        isAirborneHopping: Boolean = false,
        isAtTreeRoot: Boolean = false,
        tieBreakerUid: Long = 0L,
    ): Float {
        val stableTie = (abs(tieBreakerUid % 997L)) * 0.000001f
        if (isAtTreeRoot && depthLane != DepthLane.FAR_BACK && depthLane != DepthLane.BACK) {
            val delta = (effectiveFootY - TreeGeometryHelper.TREE_GROUND_Y).coerceIn(-0.025f, 0.025f)
            val norm = (delta + 0.025f) / 0.050f
            return 3.40f + norm * 0.13f + stableTie
        }
        val baseZ = when (depthLane) {
            DepthLane.FAR_BACK -> 1f
            DepthLane.BACK -> 2f
            DepthLane.TREE_LEVEL -> 5f
            DepthLane.FOREGROUND -> 6f
        }
        val delta = (effectiveFootY - depthLane.groundY).coerceIn(-0.025f, 0.025f)
        val norm = (delta + 0.025f) / 0.050f
        return if (isAirborneHopping) {
            baseZ + 0.46f + norm * 0.12f + stableTie
        } else {
            baseZ + 0.16f + norm * 0.22f + stableTie
        }
    }

    /**
     * Collects occupancy footprints of currently standing/busy ground animals so AI target selectors
     * (Frog roaming, Wild Squirrel roaming, Sparrow ground perch, Companion slots) proactively choose
     * uncluttered spots or open lanes BEFORE starting to move.
     */
    fun buildAnimalOccupancies(
        frogs: List<ActiveFrog>,
        ecosystemCreatures: List<EcosystemCreature>,
        wildSquirrel: ActiveSquirrel?,
        tamedSquirrel: TamedSquirrelHelperState?,
        sparrow: RewardSparrowState?,
        companions: List<CompanionCritter>,
        excludeFrogUid: Long? = null,
        excludeWildSquirrel: Boolean = false,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): List<AnimalOccupancy> = buildList {
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        frogs.forEach { frog ->
            val isTreeDwellingYellow = frog.variant == FrogVariant.YELLOW_TREE && !frog.isLeaving
            if (frog.uid != excludeFrogUid && !frog.isDragging && !frog.isLeaving && !isTreeDwellingYellow) {
                val occX = if (frog.isHopping) frog.hopTargetX else frog.normX
                add(
                    AnimalOccupancy(
                        lane = frog.depthLane,
                        normX = occX,
                        halfWidth = halfWidthForFrog(frog.depthLane, frog.isLarge, safeAspect, frog.variant),
                        isBusyOrStationary = !frog.isHopping,
                    ),
                )
            }
        }
        ecosystemCreatures.forEach { c ->
            if (c.kind.isGroundCreature &&
                c.behavior != CreatureBehaviorState.FLEEING &&
                c.behavior != CreatureBehaviorState.CLIMBING_TRUNK &&
                c.behavior != CreatureBehaviorState.COCOONING
            ) {
                add(
                    AnimalOccupancy(
                        lane = c.depthLane,
                        normX = c.normX,
                        halfWidth = halfWidthForCreature(c.depthLane, c.kind, safeAspect),
                        isBusyOrStationary = c.behavior == CreatureBehaviorState.ATTACKING_TREE,
                    ),
                )
            }
        }
        if (!excludeWildSquirrel && wildSquirrel != null &&
            wildSquirrel.behavior != SquirrelBehavior.LEAVING &&
            wildSquirrel.behavior != SquirrelBehavior.CARRYING_NUMBER_TO_EXIT
        ) {
            val sqX = if (wildSquirrel.isHopping) wildSquirrel.hopTargetX else wildSquirrel.normX
            add(
                AnimalOccupancy(
                    lane = wildSquirrel.depthLane,
                    normX = sqX,
                    halfWidth = halfWidthForSquirrel(wildSquirrel.depthLane, isTamed = false, aspectRatio = safeAspect),
                    isBusyOrStationary = !wildSquirrel.isHopping,
                ),
            )
        }
        if (tamedSquirrel != null &&
            (tamedSquirrel.phase == TamedSquirrelPhase.HOPPING_TO_NUMBER ||
                tamedSquirrel.phase == TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK)
        ) {
            val tsX = if (tamedSquirrel.isHopping) tamedSquirrel.hopTargetX else tamedSquirrel.normX
            add(
                AnimalOccupancy(
                    lane = tamedSquirrel.depthLane,
                    normX = tsX,
                    halfWidth = halfWidthForSquirrel(tamedSquirrel.depthLane, isTamed = true, aspectRatio = safeAspect),
                    isBusyOrStationary = true,
                ),
            )
        }
        if (sparrow != null && sparrow.isGroundPerchedBehindTree &&
            (sparrow.phase == SparrowPhase.PERCHED || sparrow.phase == SparrowPhase.FLYING_IN)
        ) {
            val spX = if (sparrow.phase == SparrowPhase.FLYING_IN) sparrow.targetX else sparrow.normX
            add(
                AnimalOccupancy(
                    lane = DepthLane.FAR_BACK,
                    normX = spX,
                    halfWidth = (0.084f / safeAspect) * DepthLane.FAR_BACK.depthScale,
                    isBusyOrStationary = true,
                ),
            )
        }
        companions.forEach { comp ->
            if (EntityWorldScaleConfig.anchorFor(comp.species) == EntityAnchor.BOTTOM_CENTER) {
                add(
                    AnimalOccupancy(
                        lane = DepthLane.FOREGROUND,
                        normX = comp.normX,
                        halfWidth = (0.086f / safeAspect) * DepthLane.FOREGROUND.depthScale,
                        isBusyOrStationary = true,
                    ),
                )
            }
        }
    }

    fun resolveSameLayerAnimalOverlap(
        frogs: List<ActiveFrog>,
        ecosystemCreatures: List<EcosystemCreature>,
        wildSquirrel: ActiveSquirrel?,
        tamedSquirrel: TamedSquirrelHelperState?,
        sparrow: RewardSparrowState?,
        companions: List<CompanionCritter>,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        dt: Float = 0.016f,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): MeadowAnimalSeparationResult {
        val safeDt = dt.coerceIn(0.008f, 0.08f)
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        val bodiesByLane = DepthLane.entries.associateWith { mutableListOf<AnimalBody>() }

        // 1. Frogs
        frogs.forEachIndexed { idx, frog ->
            if (!frog.isDragging) {
                val baseHalf = (if (frog.isLarge) 0.100f else 0.078f) / safeAspect
                val isBusy = frog.isPreparingAim || frog.tongueProgress > 0f || frog.targetBugUid != null
                val role = when {
                    frog.isHopping || frog.isLeaving -> MotionRole.ACTIVE_MOVING
                    isBusy -> MotionRole.BUSY_STATIONARY
                    else -> MotionRole.IDLE_STATIONARY
                }
                bodiesByLane[frog.depthLane]?.add(
                    AnimalBody(
                        uid = frog.uid,
                        kind = AnimalKind.FROG,
                        listIndex = idx,
                        lane = frog.depthLane,
                        x = frog.normX,
                        subDepthOffsetY = frog.subDepthOffsetY,
                        halfWidth = baseHalf * frog.depthLane.depthScale,
                        baseHalfWidth = baseHalf,
                        role = role,
                        isAirborneHopping = frog.isHopping,
                        canEvadeHopLane = role == MotionRole.IDLE_STATIONARY,
                    ),
                )
            }
        }

        // 2. Ground ecosystem creatures
        ecosystemCreatures.forEachIndexed { idx, creature ->
            if (creature.kind.isGroundCreature &&
                creature.behavior != CreatureBehaviorState.CLIMBING_TRUNK &&
                creature.behavior != CreatureBehaviorState.COCOONING
            ) {
                val baseHalf = when (creature.kind) {
                    EcosystemCreatureKind.FOREST_ELEPHANT,
                    EcosystemCreatureKind.GIRAFFE,
                    EcosystemCreatureKind.RHINO,
                    EcosystemCreatureKind.FOREST_BEAR -> 0.135f
                    EcosystemCreatureKind.WILD_BOAR,
                    EcosystemCreatureKind.TIGER_LEOPARD,
                    EcosystemCreatureKind.BEAVER -> 0.105f
                    EcosystemCreatureKind.SNAKE -> 0.086f
                    else -> 0.066f
                } / safeAspect
                // Ground ecosystem creatures in ROAMING / APPROACHING_TREE / AGITATED_CHARGE / FLEEING
                // are actively moving toward a goal — NEVER push them horizontally!
                val role = when (creature.behavior) {
                    CreatureBehaviorState.ATTACKING_TREE -> MotionRole.BUSY_STATIONARY
                    else -> MotionRole.ACTIVE_MOVING
                }
                bodiesByLane[creature.depthLane]?.add(
                    AnimalBody(
                        uid = creature.uid,
                        kind = AnimalKind.ECOSYSTEM_CREATURE,
                        listIndex = idx,
                        lane = creature.depthLane,
                        x = creature.normX,
                        subDepthOffsetY = creature.subDepthOffsetY,
                        halfWidth = baseHalf * creature.depthLane.depthScale,
                        baseHalfWidth = baseHalf,
                        role = role,
                        isAirborneHopping = false,
                        canEvadeHopLane = false,
                    ),
                )
            }
        }

        // 3. Wild / Angry Squirrel
        if (wildSquirrel != null) {
            val isRestingBetweenBursts = wildSquirrel.behavior == SquirrelBehavior.ROAMING &&
                !wildSquirrel.isHopping &&
                wildSquirrel.hopCooldownSec > 0.12f
            val role = when {
                wildSquirrel.isHopping ||
                    wildSquirrel.behavior == SquirrelBehavior.ENTERING ||
                    wildSquirrel.behavior == SquirrelBehavior.SEEKING_NUMBER ||
                    wildSquirrel.behavior == SquirrelBehavior.ANGRY_HUNTING ||
                    wildSquirrel.behavior == SquirrelBehavior.CARRYING_NUMBER_TO_EXIT ||
                    wildSquirrel.behavior == SquirrelBehavior.LEAVING -> MotionRole.ACTIVE_MOVING
                isRestingBetweenBursts -> MotionRole.IDLE_STATIONARY
                else -> MotionRole.ACTIVE_MOVING
            }
            val sqBaseHalf = 0.086f / safeAspect
            bodiesByLane[wildSquirrel.depthLane]?.add(
                AnimalBody(
                    uid = wildSquirrel.uid,
                    kind = AnimalKind.WILD_SQUIRREL,
                    listIndex = 0,
                    lane = wildSquirrel.depthLane,
                    x = wildSquirrel.normX,
                    subDepthOffsetY = wildSquirrel.subDepthOffsetY,
                    halfWidth = sqBaseHalf * wildSquirrel.depthLane.depthScale,
                    baseHalfWidth = sqBaseHalf,
                    role = role,
                    isAirborneHopping = wildSquirrel.isHopping,
                    canEvadeHopLane = role == MotionRole.IDLE_STATIONARY,
                ),
            )
        }

        // 4. Tamed Squirrel on meadow
        if (tamedSquirrel != null &&
            (tamedSquirrel.phase == TamedSquirrelPhase.HOPPING_TO_NUMBER ||
                tamedSquirrel.phase == TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK)
        ) {
            val tsBaseHalf = 0.082f / safeAspect
            bodiesByLane[tamedSquirrel.depthLane]?.add(
                AnimalBody(
                    uid = Long.MAX_VALUE - 1L,
                    kind = AnimalKind.TAMED_SQUIRREL,
                    listIndex = 0,
                    lane = tamedSquirrel.depthLane,
                    x = tamedSquirrel.normX,
                    subDepthOffsetY = tamedSquirrel.subDepthOffsetY,
                    halfWidth = tsBaseHalf * tamedSquirrel.depthLane.depthScale,
                    baseHalfWidth = tsBaseHalf,
                    role = MotionRole.ACTIVE_MOVING,
                    isAirborneHopping = tamedSquirrel.isHopping,
                    canEvadeHopLane = false,
                ),
            )
        }

        // 5. Ground-perched Reward Sparrow (Lv 1..3 on FAR_BACK, pinned)
        if (sparrow != null && sparrow.isGroundPerchedBehindTree && sparrow.phase == SparrowPhase.PERCHED) {
            val spBaseHalf = 0.084f / safeAspect
            bodiesByLane[DepthLane.FAR_BACK]?.add(
                AnimalBody(
                    uid = sparrow.uid,
                    kind = AnimalKind.GROUND_SPARROW,
                    listIndex = 0,
                    lane = DepthLane.FAR_BACK,
                    x = sparrow.normX,
                    subDepthOffsetY = sparrow.subDepthOffsetY,
                    halfWidth = spBaseHalf * DepthLane.FAR_BACK.depthScale,
                    baseHalfWidth = spBaseHalf,
                    role = MotionRole.BUSY_STATIONARY,
                    isAirborneHopping = false,
                    canEvadeHopLane = false,
                ),
            )
        }

        // 6. Grounded summoned companions (FOREGROUND)
        companions.forEachIndexed { idx, comp ->
            if (EntityWorldScaleConfig.anchorFor(comp.species) == EntityAnchor.BOTTOM_CENTER) {
                val compBaseHalf = 0.086f / safeAspect
                bodiesByLane[DepthLane.FOREGROUND]?.add(
                    AnimalBody(
                        uid = comp.uid,
                        kind = AnimalKind.COMPANION,
                        listIndex = idx,
                        lane = DepthLane.FOREGROUND,
                        x = comp.normX,
                        subDepthOffsetY = comp.subDepthOffsetY,
                        halfWidth = compBaseHalf * DepthLane.FOREGROUND.depthScale,
                        baseHalfWidth = compBaseHalf,
                        role = MotionRole.IDLE_STATIONARY,
                        isAirborneHopping = false,
                        canEvadeHopLane = false,
                    ),
                )
            }
        }

        // =========================================================================
        // PHASE 1: Micro Depth-Weave (`subDepthOffsetY` in [-0.012f..+0.012f])
        // Moving ground walkers smoothly weave around same-lane neighbors toward the
        // clearer side on the lane, then glide back to 0f after passing.
        // =========================================================================
        val weaveLerp = (safeDt * WEAVE_LERP_RATE).coerceIn(0f, 1f)
        val returnLerp = (safeDt * WEAVE_RETURN_RATE).coerceIn(0f, 1f)

        for ((lane, laneBodies) in bodiesByLane) {
            for (body in laneBodies) {
                if (body.isAirborneHopping || body.role != MotionRole.ACTIVE_MOVING) {
                    // Airborne jumpers arc overhead; stationary animals relax back toward lane center
                    val nextOff = body.subDepthOffsetY + (0f - body.subDepthOffsetY) * returnLerp
                    body.subDepthOffsetY = if (abs(nextOff) < 0.0004f) 0f else nextOff
                    continue
                }

                // Moving ground walker/crawler: detect any same-lane neighbor within passing proximity
                var maxProximity = 0f
                var frontCrowding = 0f
                var backCrowding = 0f
                for (other in laneBodies) {
                    if (other === body) continue
                    val passWindow = (body.halfWidth + other.halfWidth) * WEAVE_PROXIMITY_MULT
                    val dx = abs(other.x - body.x)
                    if (dx >= passWindow) continue
                    val proximity = (1f - dx / passWindow).coerceIn(0f, 1f)
                    if (proximity > maxProximity) maxProximity = proximity

                    // Measure which sub-depth side (forward +Y vs backward -Y) is occupied by this neighbor
                    when {
                        other.subDepthOffsetY > 0.0015f -> frontCrowding += proximity * 1.4f
                        other.subDepthOffsetY < -0.0015f -> backCrowding += proximity * 1.4f
                        else -> {
                            // Neighbor sits right on lane center: add equal slight load to both sides
                            frontCrowding += proximity * 0.5f
                            backCrowding += proximity * 0.5f
                        }
                    }
                }

                if (maxProximity <= 0.01f) {
                    val nextOff = body.subDepthOffsetY + (0f - body.subDepthOffsetY) * returnLerp
                    body.subDepthOffsetY = if (abs(nextOff) < 0.0004f) 0f else nextOff
                } else {
                    // Choose the clearer side automatically (with hysteresis to keep direction steady mid-pass)
                    val weaveSign = when {
                        frontCrowding + 0.08f < backCrowding -> 1f
                        backCrowding + 0.08f < frontCrowding -> -1f
                        abs(body.subDepthOffsetY) > 0.002f -> if (body.subDepthOffsetY >= 0f) 1f else -1f
                        lane == DepthLane.FAR_BACK -> 1f
                        lane == DepthLane.FOREGROUND -> -1f
                        else -> if (body.uid % 2L == 0L) 1f else -1f
                    }
                    // Smooth bell envelope so the weave reaches full ±0.012f smoothly as they pass closest
                    val envelope = (maxProximity * 1.35f).coerceIn(0.35f, 1f)
                    val targetOff = weaveSign * MAX_SUB_DEPTH_OFFSET_Y * envelope
                    body.subDepthOffsetY = (body.subDepthOffsetY + (targetOff - body.subDepthOffsetY) * weaveLerp)
                        .coerceIn(-MAX_SUB_DEPTH_OFFSET_Y, MAX_SUB_DEPTH_OFFSET_Y)
                }
            }
        }

        // =========================================================================
        // PHASE 2 & 3: Idle-Only Smooth Separation + Veteran Evade Lane Hop
        // Moving animals are NEVER touched here — they pass freely to their targets!
        // =========================================================================
        val occupiedByLane = DepthLane.entries.associateWith { lane ->
            bodiesByLane[lane].orEmpty().map { it.x to it.halfWidth }.toMutableList()
        }
        val maxSlideStep = IDLE_SLIDE_MAX_SPEED_X * safeDt

        for ((lane, laneBodies) in bodiesByLane) {
            val stationary = laneBodies.filter { it.role != MotionRole.ACTIVE_MOVING }.toMutableList()
            if (stationary.size < 2) continue

            val trunkHalf = if (lane == DepthLane.BACK || lane == DepthLane.FAR_BACK) {
                MeadowLanePlacer.occlusionHalfWidth(lane, stage, cameraZoom, safeAspect)
            } else {
                0f
            }

            // Phase 2a: Check if any stationary pair is heavily overlapping or cramped ->
            // the VETERAN idle animal (smaller uid = already there earlier) actively hops off this lane!
            val alreadyEvading = mutableSetOf<AnimalBody>()
            stationary.sortBy { it.x }
            for (i in 0 until stationary.size - 1) {
                val a = stationary[i]
                if (a in alreadyEvading) continue
                for (j in i + 1 until stationary.size) {
                    val b = stationary[j]
                    if (b in alreadyEvading) continue
                    val minDist = (a.halfWidth + b.halfWidth) * OVERLAP_TOLERANCE_FACTOR
                    val dx = abs(b.x - a.x)
                    if (dx >= minDist) continue

                    val aIdle = a.role == MotionRole.IDLE_STATIONARY
                    val bIdle = b.role == MotionRole.IDLE_STATIONARY
                    if (!aIdle && !bIdle) continue

                    val nearEdgeOrTrunk = a.x <= MIN_X + 0.04f || b.x >= MAX_X - 0.04f ||
                        (trunkHalf > 0f && (abs(a.x - 0.50f) < trunkHalf + 0.07f || abs(b.x - 0.50f) < trunkHalf + 0.07f))
                    val heavyOverlap = dx < minDist * VETERAN_HOP_OVERLAP_THRESHOLD
                    val laneCrowded = stationary.size >= 3 || (!aIdle || !bIdle) || nearEdgeOrTrunk

                    if (heavyOverlap || laneCrowded) {
                        // Pick the veteran (already there earlier -> smaller uid) among hoppable idle animals
                        val veteranToHop = when {
                            aIdle && bIdle -> {
                                val candidates = listOf(a, b).filter { it.canEvadeHopLane }
                                candidates.minByOrNull { it.uid }
                            }
                            aIdle && a.canEvadeHopLane -> a
                            bIdle && b.canEvadeHopLane -> b
                            else -> null
                        }
                        if (veteranToHop != null) {
                            val openSlot = findOpenAnimalLaneSlot(
                                preferredX = veteranToHop.x,
                                baseHalfWidth = veteranToHop.baseHalfWidth,
                                occupiedByLane = occupiedByLane,
                                excludeLane = lane,
                                stage = stage,
                                cameraZoom = cameraZoom,
                                aspectRatio = safeAspect,
                            )
                            if (openSlot != null) {
                                val (targetLane, targetX) = openSlot
                                val newHalf = veteranToHop.baseHalfWidth * targetLane.depthScale
                                val oldIdx = occupiedByLane[lane]?.indexOfFirst { (ox, _) -> abs(ox - veteranToHop.x) < 0.0005f } ?: -1
                                if (oldIdx >= 0) occupiedByLane[lane]?.removeAt(oldIdx)
                                occupiedByLane[targetLane]?.add(targetX to newHalf)
                                veteranToHop.evadeTarget = targetLane to targetX
                                alreadyEvading.add(veteranToHop)
                                if (veteranToHop === a) break
                                continue
                            }
                        }
                    }
                }
            }

            // Phase 2b: Gentle dt-scaled smooth horizontal slide for remaining overlapping stationary pairs
            val remainingStationary = stationary.filter { it !in alreadyEvading }.toMutableList()
            if (remainingStationary.size >= 2) {
                remainingStationary.sortBy { it.x }
                for (i in 0 until remainingStationary.size - 1) {
                    val a = remainingStationary[i]
                    for (j in i + 1 until remainingStationary.size) {
                        val b = remainingStationary[j]
                        val aMovable = a.role == MotionRole.IDLE_STATIONARY
                        val bMovable = b.role == MotionRole.IDLE_STATIONARY
                        if (!aMovable && !bMovable) continue

                        val minDist = (a.halfWidth + b.halfWidth) * OVERLAP_TOLERANCE_FACTOR
                        val dx = b.x - a.x
                        if (dx >= minDist) break

                        val penetration = (minDist - dx).coerceAtLeast(0.001f)
                        val slideMag = minOf(penetration, maxSlideStep)

                        var nextA = a.x
                        var nextB = b.x
                        when {
                            aMovable && bMovable -> {
                                val halfSlide = slideMag * 0.5f
                                nextA = a.x - halfSlide
                                nextB = b.x + halfSlide
                                if (nextA < MIN_X) {
                                    val overflow = MIN_X - nextA
                                    nextA = MIN_X
                                    nextB = (nextB + overflow).coerceAtMost(MAX_X)
                                } else if (nextB > MAX_X) {
                                    val overflow = nextB - MAX_X
                                    nextB = MAX_X
                                    nextA = (nextA - overflow).coerceAtLeast(MIN_X)
                                }
                            }
                            aMovable -> {
                                val pushLeft = (a.x <= b.x && (a.x - slideMag) >= MIN_X) || (a.x + slideMag) > MAX_X
                                nextA = if (pushLeft) (a.x - slideMag).coerceAtLeast(MIN_X) else (a.x + slideMag).coerceAtMost(MAX_X)
                            }
                            else -> {
                                val pushRight = (b.x >= a.x && (b.x + slideMag) <= MAX_X) || (b.x - slideMag) < MIN_X
                                nextB = if (pushRight) (b.x + slideMag).coerceAtMost(MAX_X) else (b.x - slideMag).coerceAtLeast(MIN_X)
                            }
                        }

                        if (trunkHalf > 0f) {
                            val leftTrunk = 0.50f - trunkHalf
                            val rightTrunk = 0.50f + trunkHalf
                            if (aMovable && nextA in leftTrunk..rightTrunk) {
                                nextA = if (a.x <= 0.50f) (leftTrunk - 0.010f).coerceAtLeast(MIN_X) else (rightTrunk + 0.010f).coerceAtMost(MAX_X)
                            }
                            if (bMovable && nextB in leftTrunk..rightTrunk) {
                                nextB = if (b.x >= 0.50f) (rightTrunk + 0.010f).coerceAtMost(MAX_X) else (leftTrunk - 0.010f).coerceAtLeast(MIN_X)
                            }
                        }

                        a.x = nextA.coerceIn(MIN_X, MAX_X)
                        b.x = nextB.coerceIn(MIN_X, MAX_X)
                    }
                }
            }
        }

        // Write back updated states cleanly
        val outFrogs = frogs.toMutableList()
        val outCreatures = ecosystemCreatures.toMutableList()
        var outWildSquirrel = wildSquirrel
        var outTamedSquirrel = tamedSquirrel
        val outCompanions = companions.toMutableList()

        for (laneBodies in bodiesByLane.values) {
            for (body in laneBodies) {
                when (body.kind) {
                    AnimalKind.FROG -> {
                        val orig = outFrogs[body.listIndex]
                        val evade = body.evadeTarget
                        if (evade != null) {
                            outFrogs[body.listIndex] = FrogMotionEngine.launchEvadeLaneHop(
                                frog = orig,
                                targetLane = evade.first,
                                targetX = evade.second,
                            )
                        } else if (abs(orig.normX - body.x) > 0.0002f || abs(orig.subDepthOffsetY - body.subDepthOffsetY) > 0.0002f) {
                            outFrogs[body.listIndex] = orig.copy(
                                normX = body.x,
                                hopStartX = if (orig.isHopping) orig.hopStartX else body.x,
                                hopTargetX = if (orig.isHopping) orig.hopTargetX else body.x,
                                subDepthOffsetY = body.subDepthOffsetY,
                            )
                        }
                    }
                    AnimalKind.ECOSYSTEM_CREATURE -> {
                        val orig = outCreatures[body.listIndex]
                        if (abs(orig.subDepthOffsetY - body.subDepthOffsetY) > 0.0002f) {
                            outCreatures[body.listIndex] = orig.copy(
                                subDepthOffsetY = body.subDepthOffsetY,
                            )
                        }
                    }
                    AnimalKind.WILD_SQUIRREL -> {
                        val orig = outWildSquirrel
                        if (orig != null) {
                            val evade = body.evadeTarget
                            if (evade != null) {
                                outWildSquirrel = SquirrelEngine.launchEvadeLaneHop(
                                    sq = orig,
                                    targetLane = evade.first,
                                    targetX = evade.second,
                                    aspectRatio = safeAspect,
                                )
                            } else if (abs(orig.normX - body.x) > 0.0002f || abs(orig.subDepthOffsetY - body.subDepthOffsetY) > 0.0002f) {
                                outWildSquirrel = orig.copy(
                                    normX = body.x,
                                    hopStartX = if (orig.isHopping) orig.hopStartX else body.x,
                                    hopTargetX = if (orig.isHopping) orig.hopTargetX else body.x,
                                    subDepthOffsetY = body.subDepthOffsetY,
                                )
                            }
                        }
                    }
                    AnimalKind.TAMED_SQUIRREL -> {
                        val orig = outTamedSquirrel
                        if (orig != null && abs(orig.subDepthOffsetY - body.subDepthOffsetY) > 0.0002f) {
                            outTamedSquirrel = orig.copy(subDepthOffsetY = body.subDepthOffsetY)
                        }
                    }
                    AnimalKind.COMPANION -> {
                        val orig = outCompanions[body.listIndex]
                        if (abs(orig.normX - body.x) > 0.0002f || abs(orig.subDepthOffsetY - body.subDepthOffsetY) > 0.0002f) {
                            outCompanions[body.listIndex] = orig.copy(
                                normX = body.x,
                                subDepthOffsetY = body.subDepthOffsetY,
                            )
                        }
                    }
                    AnimalKind.GROUND_SPARROW -> Unit
                }
            }
        }

        return MeadowAnimalSeparationResult(
            frogs = outFrogs,
            ecosystemCreatures = outCreatures,
            wildSquirrel = outWildSquirrel,
            tamedSquirrel = outTamedSquirrel,
            companions = outCompanions,
        )
    }

    private fun findOpenAnimalLaneSlot(
        preferredX: Float,
        baseHalfWidth: Float,
        occupiedByLane: Map<DepthLane, List<Pair<Float, Float>>>,
        excludeLane: DepthLane,
        stage: TreeStage,
        cameraZoom: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<DepthLane, Float>? {
        var bestLane: DepthLane? = null
        var bestX = preferredX
        var bestScore = Float.MAX_VALUE

        for (candidateLane in DepthLane.entries) {
            if (candidateLane == excludeLane) continue
            val half = baseHalfWidth * candidateLane.depthScale
            val laneMinX = MeadowLanePlacer.minXForLane(candidateLane)
            val laneMaxX = MeadowLanePlacer.maxXForLane(candidateLane)
            val trunkHalf = if (candidateLane == DepthLane.BACK || candidateLane == DepthLane.FAR_BACK) {
                MeadowLanePlacer.occlusionHalfWidth(candidateLane, stage, cameraZoom, aspectRatio)
            } else {
                0f
            }
            val laneOcc = occupiedByLane[candidateLane].orEmpty()
            val samples = 28
            for (s in 0..samples) {
                val cx = laneMinX + (laneMaxX - laneMinX) * (s.toFloat() / samples)
                if (trunkHalf > 0f && cx in (0.50f - trunkHalf)..(0.50f + trunkHalf)) continue
                val blocked = laneOcc.any { (ox, oh) ->
                    abs(cx - ox) < (half + oh) * OVERLAP_TOLERANCE_FACTOR
                }
                if (blocked) continue
                val score = abs(cx - preferredX) + laneOcc.size * 0.14f
                if (score < bestScore) {
                    bestScore = score
                    bestLane = candidateLane
                    bestX = cx
                }
            }
        }
        return bestLane?.let { it to bestX }
    }
}
