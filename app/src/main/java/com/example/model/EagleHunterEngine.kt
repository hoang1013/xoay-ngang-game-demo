package com.example.model

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * The 5 prey species hunted by the Eagle (both in normal meadow roaming and in the Protection Minigame).
 */
enum class EaglePreyKind(
    val titleVi: String,
    val shortLabelVi: String,
    val speciesId: SpeciesId,
    val tamingCatalogId: String?,
) {
    RABBIT(
        titleVi = "Thỏ trắng",
        shortLabelVi = "Thỏ",
        speciesId = SpeciesId.WHITE_RABBIT,
        tamingCatalogId = "tame_rabbit",
    ),
    SQUIRREL(
        titleVi = "Sóc nâu",
        shortLabelVi = "Sóc",
        speciesId = SpeciesId.SQUIRREL,
        tamingCatalogId = "tame_squirrel",
    ),
    WOODPECKER(
        titleVi = "Chim gõ kiến",
        shortLabelVi = "Gõ kiến",
        speciesId = SpeciesId.WOODPECKER,
        tamingCatalogId = "tame_woodpecker",
    ),
    SPARROW(
        titleVi = "Chim sẻ",
        shortLabelVi = "Chim sẻ",
        speciesId = SpeciesId.SPARROW,
        tamingCatalogId = null,
    ),
    FROG(
        titleVi = "Ếch xanh",
        shortLabelVi = "Ếch",
        speciesId = SpeciesId.SMALL_FROG,
        tamingCatalogId = "tame_frog",
    ),
}

/**
 * Dedicated 4 sky depth layers for the roaming Eagle (modeled after bug depth clarity without sharing BugDepthLayer):
 * - [FAR_HAZY_SKY] (Layer 4 - xa nhất): very slow (`0.045/s`), strong blur (`1.6dp`), very small (`scale = 0.30f`, ~44dp), `zIndex = 1.6f`.
 * - [BEHIND_TREE] (Layer 3 - ngay phía sau cây): slow (`0.085/s`), light blur (`0.8dp`), small (`scale = 0.50f`, ~72dp), `zIndex = 2.5f` (< tree 3.0f).
 * - [MID_APPROACH] (Layer 2 - ngang cây): normal speed (`0.145/s`), normal crisp colors (no blur), medium size (`scale = 0.76f`, ~112dp), tappable for Minigame.
 * - [NEAR_HUNT] (Layer 1 - trước cây): fast speed (`0.230/s`), normal crisp colors (no blur), quite large (`scale = 1.15f`, ~170dp), 10s hunt countdown before swoop.
 */
enum class EagleDepthLayer(
    val layerNumber: Int,
    val scale: Float,
    val speedNormPerSec: Float,
    val blurDp: Float,
    val paleFactor: Float,
    val layerAlpha: Float,
    val zIndex: Float,
    val isTappableForMinigame: Boolean,
) {
    FAR_HAZY_SKY(
        layerNumber = 4,
        scale = 0.30f,
        speedNormPerSec = 0.045f,
        blurDp = 1.6f,
        paleFactor = 0.42f,
        layerAlpha = 0.78f,
        zIndex = 1.6f,
        isTappableForMinigame = false,
    ),
    BEHIND_TREE(
        layerNumber = 3,
        scale = 0.50f,
        speedNormPerSec = 0.085f,
        blurDp = 0.8f,
        paleFactor = 0.20f,
        layerAlpha = 0.90f,
        zIndex = 2.5f,
        isTappableForMinigame = false,
    ),
    MID_APPROACH(
        layerNumber = 2,
        scale = 0.76f,
        speedNormPerSec = 0.145f,
        blurDp = 0.0f,
        paleFactor = 0.0f,
        layerAlpha = 1.0f,
        zIndex = 12.5f,
        isTappableForMinigame = true,
    ),
    NEAR_HUNT(
        layerNumber = 1,
        scale = 1.15f,
        speedNormPerSec = 0.230f,
        blurDp = 0.0f,
        paleFactor = 0.0f,
        layerAlpha = 1.0f,
        zIndex = 13.5f,
        isTappableForMinigame = false,
    ),
}

enum class WorldEaglePhase {
    SOARING_FAR,
    GLIDING_BEHIND_TREE,
    APPROACHING_MID,
    HUNTING_NEAR,
    SWOOPING_DIVE,
    CARRYING_PREY_AWAY,
    LEAVING,
}

enum class EaglePreySource {
    WILD_SQUIRREL,
    TAMED_SQUIRREL,
    TAMED_RABBIT,
    WILD_WOODPECKER,
    TAMED_WOODPECKER,
    WILD_SPARROW,
    WILD_FROG,
    TAMED_FROG,
}

data class WorldPreyCandidate(
    val preyKind: EaglePreyKind,
    val source: EaglePreySource,
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val isPlayerTamed: Boolean,
    val isExposed: Boolean,
    val priorityRank: Int,
    val isMidAirCollision: Boolean = false,
)

data class WorldEagle(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val layer: EagleDepthLayer = EagleDepthLayer.FAR_HAZY_SKY,
    val visualScale: Float = layer.scale,
    val phase: WorldEaglePhase = WorldEaglePhase.SOARING_FAR,
    val facingRight: Boolean = true,
    val ageSec: Float = 0f,
    val layerTimerSec: Float = 6.0f,
    val huntCountdownSec: Float = EagleHunterEngine.NEAR_HUNT_DURATION_SEC,
    val willDescendToMid: Boolean = false,
    val baseSkyY: Float = 0.14f,
    val diveStartX: Float = 0.5f,
    val diveStartY: Float = 0.24f,
    val diveTargetX: Float = 0.5f,
    val diveTargetY: Float = 0.80f,
    val diveProgress: Float = 0f,
    val lockedTarget: WorldPreyCandidate? = null,
    val carriedPreyKind: EaglePreyKind? = null,
)

data class FrogDropPlacement(
    val normX: Float,
    val normY: Float,
    val lane: DepthLane,
    val isAtTreeBase: Boolean,
)

data class WorldEagleState(
    val activeEagle: WorldEagle? = null,
    val spawnCooldownSec: Float = 24f,
    val repelledRemainingSec: Float = 0f,
    val timeSinceLastCatchSec: Float = 0f,
)

data class WorldEagleStepResult(
    val state: WorldEagleState,
    val caughtPrey: WorldPreyCandidate? = null,
    val enteredMidLayerThisStep: Boolean = false,
    val enteredNearLayerThisStep: Boolean = false,
    val startedDiveThisStep: Boolean = false,
    val speechHint: String? = null,
)

enum class EagleMinigamePhase {
    INACTIVE,
    INTRO_GATHERING,
    SHOWING_INTENT,
    SWOOPING_TO_RESOLVE,
    ROUND_RESET,
    FINISHED,
}

data class MinigamePreySlot(
    val kind: EaglePreyKind,
    val isPlayerTamed: Boolean,
    val homeX: Float,
    val homeY: Float,
    val normX: Float = homeX,
    val normY: Float = homeY,
    val facingRight: Boolean = homeX < TreeGeometryHelper.TREE_CENTER_X,
    val isInShelter: Boolean = false,
    val isCaughtThisRound: Boolean = false,
)

data class EagleMinigameOutcome(
    val savedCount: Int,
    val caughtCount: Int,
    val totalRounds: Int,
    val didWin: Boolean,
    val rewardScoreBag: Boolean,
    val repelledDurationSec: Float,
    val caughtHistory: List<EaglePreyKind>,
    val permanentlyLostPrey: Set<EaglePreyKind>,
)

data class EagleMinigameState(
    val isActive: Boolean = false,
    val phase: EagleMinigamePhase = EagleMinigamePhase.INACTIVE,
    val currentRound: Int = 0, // 1-based during active rounds (1..5)
    val totalRounds: Int = EagleHunterEngine.MINIGAME_TOTAL_ROUNDS,
    val savedCount: Int = 0,
    val caughtCount: Int = 0,
    val roundResults: List<Boolean> = emptyList(), // true = saved, false = caught
    val caughtHistory: List<EaglePreyKind> = emptyList(),
    val preySlots: List<MinigamePreySlot> = emptyList(),
    val targetKind: EaglePreyKind? = null,
    val shelteredKind: EaglePreyKind? = null,
    val lastRoundSaved: Boolean? = null,
    val lastRoundCaughtKind: EaglePreyKind? = null,
    val phaseTimerSec: Float = 0f,
    val reactionTotalSec: Float = 3.0f,
    val eagleX: Float = 0.50f,
    val eagleY: Float = 0.18f,
    val hoverY: Float = 0.18f,
    val eagleFacingRight: Boolean = true,
    val diveStartX: Float = 0.50f,
    val diveStartY: Float = 0.18f,
    val diveTargetX: Float = 0.50f,
    val diveTargetY: Float = 0.84f,
    val swoopProgress: Float = 0f,
    val eagleCarryingKind: EaglePreyKind? = null,
    val roundBannerTextVi: String? = null,
)

data class EagleMinigameStepResult(
    val state: EagleMinigameState,
    val newRoundStartedKind: EaglePreyKind? = null,
    val roundSavedThisStep: Boolean = false,
    val roundCaughtKindThisStep: EaglePreyKind? = null,
    val outcome: EagleMinigameOutcome? = null,
    val speechHint: String? = null,
)

data class EagleMinigameTapResult(
    val state: EagleMinigameState,
    val handled: Boolean,
    val tappedCorrectTarget: Boolean = false,
    val tappedKind: EaglePreyKind? = null,
    val speechHint: String? = null,
)

/**
 * Pure Kotlin state machine for:
 * 1. Independent level-gated roaming Eagle across 3 sky depth layers (FAR_HAZY_SKY -> MID_APPROACH -> NEAR_HUNT).
 * 2. Non-minigame ~10s Layer 1 hunting with exact prey exposure priority across wild & tamed animals.
 * 3. 5-round Eagle Protection Minigame with single-slot tree-base shelter and exact reward/loss rules.
 */
object EagleHunterEngine {

    const val FIRST_APPEAR_LEVEL = 9
    const val FREQUENT_FAR_SKY_LEVEL = 12

    const val TREE_BASE_SAFE_RADIUS = 0.14f
    const val NEAR_HUNT_DURATION_SEC = 10.0f
    const val MID_ENGAGE_WINDOW_SEC = 10.0f
    const val FROG_HUNGER_THRESHOLD_SEC = 25.0f
    const val SPARROW_MIDAIR_COLLISION_DIST = 0.115f
    const val SWOOP_DIVE_DURATION_SEC = 0.72f
    const val SWOOP_DIVE_TWO_VIEW_DURATION_SEC = 1.15f
    const val GENTLE_SWOOP_SPEED_MULTIPLIER = 0.60f
    const val GENTLE_GLIDE_SPEED_MULTIPLIER = 0.70f
    const val GENTLE_EXTRA_NEAR_WINDUP_SEC = 1.6f
    const val MINIGAME_TWO_VIEW_HOVER_Y = -0.22f
    const val MINIGAME_ONE_VIEW_HOVER_Y = 0.18f

    const val MINIGAME_TOTAL_ROUNDS = 5
    const val MINIGAME_WIN_MIN_SAVED = 3
    const val MINIGAME_INTRO_SEC = 0.90f
    const val MINIGAME_SWOOP_SEC = 1.15f
    const val MINIGAME_RESET_SEC = 0.90f
    const val EAGLE_REPELLED_COOLDOWN_SEC = 180.0f

    const val SHELTER_X = TreeGeometryHelper.TREE_CENTER_X
    const val SHELTER_Y = TreeGeometryHelper.TREE_GROUND_Y + 0.01f
    const val TREE_BASE_FROGS_HOLD_SEC = 14.0f

    fun nearHuntDurationForMode(isGentleMode: Boolean): Float =
        if (isGentleMode) NEAR_HUNT_DURATION_SEC + GENTLE_EXTRA_NEAR_WINDUP_SEC
        else NEAR_HUNT_DURATION_SEC

    fun minigameSwoopDurationForMode(mode: ParentDifficultyMode): Float =
        if (mode == ParentDifficultyMode.GENTLE) MINIGAME_SWOOP_SEC / GENTLE_SWOOP_SPEED_MULTIPLIER
        else MINIGAME_SWOOP_SEC

    /** Syncs roaming eagle state & initial spawn cooldown when the tree level changes. */
    fun onTreeLevelChanged(current: WorldEagleState, newTreeLevel: Int): WorldEagleState {
        if (newTreeLevel < FIRST_APPEAR_LEVEL) {
            return current.copy(activeEagle = null, spawnCooldownSec = 90f)
        }
        val cappedCd = when {
            newTreeLevel >= FREQUENT_FAR_SKY_LEVEL -> minOf(current.spawnCooldownSec, 2.5f)
            newTreeLevel >= 10 -> minOf(current.spawnCooldownSec, 22.0f)
            else -> minOf(current.spawnCooldownSec, 40.0f)
        }
        return current.copy(spawnCooldownSec = cappedCd)
    }

    /**
     * Resolves where a dragged tamed frog lands upon release:
     * - Dropped near the Knowledge Tree base (`TREE_CENTER_X ± 0.19f`, `y in 0.57..0.85`):
     *   snaps cleanly onto the tree roots (`TREE_GROUND_Y + 0.03f`, `DepthLane.BACK` in front of trunk)
     *   strictly inside [TREE_BASE_SAFE_RADIUS] so the player can actively shelter frogs from the Eagle!
     * - Dropped elsewhere on the meadow: snaps to the nearest [DepthLane] by Y without forcing it down to FOREGROUND.
     */
    fun resolveFrogDropPlacement(
        normX: Float,
        normY: Float,
    ): FrogDropPlacement {
        val clampedX = normX.coerceIn(0.10f, 0.90f)
        val inTreeBaseX = abs(clampedX - TreeGeometryHelper.TREE_CENTER_X) <= TREE_BASE_SAFE_RADIUS + 0.05f
        val inTreeBaseY = normY in (TreeGeometryHelper.TREE_GROUND_Y - 0.15f)..(DepthLane.TREE_LEVEL.groundY + 0.02f)
        if (inTreeBaseX && inTreeBaseY) {
            val safeRootX = clampedX.coerceIn(
                TreeGeometryHelper.TREE_CENTER_X - 0.11f,
                TreeGeometryHelper.TREE_CENTER_X + 0.11f,
            )
            return FrogDropPlacement(
                normX = safeRootX,
                normY = SHELTER_Y,
                lane = DepthLane.TREE_LEVEL,
                isAtTreeBase = true,
            )
        }
        val nearest = DepthLane.entries.minByOrNull { abs(it.groundY - normY) } ?: DepthLane.FOREGROUND
        val resolvedLane = if (nearest == DepthLane.FAR_BACK && abs(clampedX - TreeGeometryHelper.TREE_CENTER_X) <= 0.14f) {
            DepthLane.BACK
        } else {
            nearest
        }
        return FrogDropPlacement(
            normX = clampedX,
            normY = resolvedLane.groundY,
            lane = resolvedLane,
            isAtTreeBase = false,
        )
    }

    /** Level-gated spawn probability when cooldown expires: Lv <9 = 0, Lv 9 = very rare, Lv 10-11 = rare, Lv 12+ = frequent. */
    fun spawnChanceForLevel(treeLevel: Int): Float = when {
        treeLevel < FIRST_APPEAR_LEVEL -> 0f
        treeLevel == 9 -> 0.25f
        treeLevel in 10..11 -> 0.45f
        else -> 0.85f
    }

    /** Cooldown range (minSec, maxSec) between Eagle sky appearances by Tree Level. */
    fun spawnCooldownRangeForLevel(treeLevel: Int): Pair<Float, Float> = when {
        treeLevel < FIRST_APPEAR_LEVEL -> 90f to 120f
        treeLevel == 9 -> 85f to 125f
        treeLevel in 10..11 -> 52f to 82f
        else -> 14f to 24f
    }

    /** Reaction time window for the Eagle's intent callout during the Protection Minigame. */
    fun reactionWindowForMode(mode: ParentDifficultyMode): Float = when (mode) {
        ParentDifficultyMode.GENTLE -> 4.2f
        ParentDifficultyMode.DEFAULT -> 3.0f
        ParentDifficultyMode.SUPER -> 2.1f
    }

    /**
     * Builds unified prey candidates from both wild and player-tamed meadow animals,
     * applying exact exposure and priority rules:
     * 0. Flying Sparrow colliding on the Eagle's flight path (instant intercept)
     * 1. Squirrel NOT hiding in tree canopy, running on the meadow grass
     * 2. Rabbit NOT near the tree base
     * 3. Woodpecker NOT near the tree base
     * 4. Sparrow perched on the tree
     * 5. Frog NOT near the tree base (ONLY when Eagle hasn't caught anything for a long time)
     */
    fun collectWorldPreyCandidates(
        eagleX: Float,
        eagleY: Float,
        wildSquirrel: ActiveSquirrel?,
        tamedSquirrel: TamedSquirrelHelperState?,
        companions: List<CompanionCritter>,
        ecosystemCreatures: List<EcosystemCreature>,
        hasTamedGreenWoodpecker: Boolean,
        tamedGreenWoodpeckerX: Float,
        tamedGreenWoodpeckerY: Float,
        sparrow: RewardSparrowState?,
        activeFrogs: List<ActiveFrog>,
        timeSinceLastCatchSec: Float,
    ): List<WorldPreyCandidate> {
        val out = mutableListOf<WorldPreyCandidate>()

        // 0 & 4. Sparrow (wild reward sparrow): flying mid-air collision OR perched on tree
        if (sparrow != null && sparrow.phase != SparrowPhase.SCARED_AWAY) {
            val isFlying = sparrow.phase == SparrowPhase.FLYING_IN || sparrow.phase == SparrowPhase.LEAVING_HAPPY
            val distToEagle = hypot(sparrow.normX - eagleX, sparrow.normY - eagleY)
            if (isFlying && distToEagle <= SPARROW_MIDAIR_COLLISION_DIST) {
                out += WorldPreyCandidate(
                    preyKind = EaglePreyKind.SPARROW,
                    source = EaglePreySource.WILD_SPARROW,
                    uid = sparrow.uid,
                    normX = sparrow.normX,
                    normY = sparrow.normY,
                    isPlayerTamed = false,
                    isExposed = true,
                    priorityRank = 0,
                    isMidAirCollision = true,
                )
            } else if (sparrow.phase == SparrowPhase.PERCHED) {
                out += WorldPreyCandidate(
                    preyKind = EaglePreyKind.SPARROW,
                    source = EaglePreySource.WILD_SPARROW,
                    uid = sparrow.uid,
                    normX = sparrow.normX,
                    normY = sparrow.normY,
                    isPlayerTamed = false,
                    isExposed = true,
                    priorityRank = 4,
                )
            }
        }

        // 1. Squirrels (wild & tamed): exposed ONLY when running/hopping on the meadow grass, NOT hiding in canopy!
        if (wildSquirrel != null && !wildSquirrel.isAngry && wildSquirrel.behavior != SquirrelBehavior.LEAVING) {
            out += WorldPreyCandidate(
                preyKind = EaglePreyKind.SQUIRREL,
                source = EaglePreySource.WILD_SQUIRREL,
                uid = wildSquirrel.uid,
                normX = wildSquirrel.normX,
                normY = wildSquirrel.normY,
                isPlayerTamed = false,
                isExposed = true,
                priorityRank = 1,
            )
        }
        if (tamedSquirrel != null) {
            val onGrass = tamedSquirrel.phase == TamedSquirrelPhase.HOPPING_TO_NUMBER ||
                tamedSquirrel.phase == TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK
            if (onGrass) {
                out += WorldPreyCandidate(
                    preyKind = EaglePreyKind.SQUIRREL,
                    source = EaglePreySource.TAMED_SQUIRREL,
                    uid = -1001L,
                    normX = tamedSquirrel.normX,
                    normY = tamedSquirrel.normY,
                    isPlayerTamed = true,
                    isExposed = true,
                    priorityRank = 1,
                )
            }
        }

        // 2. Rabbit (tamed companion rabbit): exposed when NOT near the tree base
        companions.filter { it.species == SpeciesId.WHITE_RABBIT }.forEach { rabbit ->
            val awayFromTreeBase = abs(rabbit.normX - TreeGeometryHelper.TREE_CENTER_X) > TREE_BASE_SAFE_RADIUS
            if (awayFromTreeBase) {
                out += WorldPreyCandidate(
                    preyKind = EaglePreyKind.RABBIT,
                    source = EaglePreySource.TAMED_RABBIT,
                    uid = rabbit.uid,
                    normX = rabbit.normX,
                    normY = rabbit.normY,
                    isPlayerTamed = true,
                    isExposed = true,
                    priorityRank = 2,
                )
            }
        }

        // 3. Woodpecker (wild & tamed): exposed when NOT near the tree base
        ecosystemCreatures
            .filter { it.kind == EcosystemCreatureKind.WOODPECKER && it.behavior != CreatureBehaviorState.FLEEING }
            .forEach { wp ->
                val nearTreeBase = abs(wp.normX - TreeGeometryHelper.TREE_CENTER_X) <= TREE_BASE_SAFE_RADIUS &&
                    wp.normY >= TreeGeometryHelper.TREE_GROUND_Y - 0.12f
                if (!nearTreeBase) {
                    out += WorldPreyCandidate(
                        preyKind = EaglePreyKind.WOODPECKER,
                        source = EaglePreySource.WILD_WOODPECKER,
                        uid = wp.uid,
                        normX = wp.normX,
                        normY = wp.normY,
                        isPlayerTamed = false,
                        isExposed = true,
                        priorityRank = 3,
                    )
                }
            }
        if (hasTamedGreenWoodpecker) {
            val nearTreeBase = abs(tamedGreenWoodpeckerX - TreeGeometryHelper.TREE_CENTER_X) <= TREE_BASE_SAFE_RADIUS &&
                tamedGreenWoodpeckerY >= TreeGeometryHelper.TREE_GROUND_Y - 0.12f
            if (!nearTreeBase) {
                out += WorldPreyCandidate(
                    preyKind = EaglePreyKind.WOODPECKER,
                    source = EaglePreySource.TAMED_WOODPECKER,
                    uid = -1002L,
                    normX = tamedGreenWoodpeckerX,
                    normY = tamedGreenWoodpeckerY,
                    isPlayerTamed = true,
                    isExposed = true,
                    priorityRank = 3,
                )
            }
        }

        // 5. Frogs (wild & tamed): exposed ONLY when NOT near tree base AND Eagle has gone long without catching anything
        val eagleIsHungry = timeSinceLastCatchSec >= FROG_HUNGER_THRESHOLD_SEC
        if (eagleIsHungry) {
            activeFrogs
                .filter {
                    !it.isLeaving &&
                        !it.isAngry &&
                        it.variant != FrogVariant.PURPLE_GIANT_TOAD &&
                        !(it.variant == FrogVariant.YELLOW_TREE && it.yellowTreePhase != YellowTreeFrogPhase.NONE)
                }
                .forEach { frog ->
                    val awayFromTreeBase = abs(frog.normX - TreeGeometryHelper.TREE_CENTER_X) > TREE_BASE_SAFE_RADIUS
                    if (awayFromTreeBase) {
                        out += WorldPreyCandidate(
                            preyKind = EaglePreyKind.FROG,
                            source = if (frog.isTamed) EaglePreySource.TAMED_FROG else EaglePreySource.WILD_FROG,
                            uid = frog.uid,
                            normX = frog.normX,
                            normY = frog.normY,
                            isPlayerTamed = frog.isTamed,
                            isExposed = true,
                            priorityRank = 5,
                        )
                    }
                }
        }

        return out
    }

    /** Picks the single highest-priority exposed prey target (lowest [WorldPreyCandidate.priorityRank]). */
    fun selectBestPreyTarget(candidates: List<WorldPreyCandidate>): WorldPreyCandidate? =
        candidates
            .filter { it.isExposed }
            .minWithOrNull(
                compareBy<WorldPreyCandidate> { it.priorityRank }
                    .thenBy { abs(it.normX - TreeGeometryHelper.TREE_CENTER_X) * -1f },
            )

    /** Steps the roaming 3-layer Eagle in normal world (when Protection Minigame is NOT active). */
    fun stepWorldEagle(
        current: WorldEagleState,
        treeLevel: Int,
        isAnyMinigameActive: Boolean,
        isTreeDead: Boolean,
        preyCandidates: List<WorldPreyCandidate>,
        dt: Float,
        nextUid: () -> Long,
        activeWorldScale: Float = 1f,
        random: Random = Random.Default,
        isGentleMode: Boolean = false,
    ): WorldEagleStepResult {
        val glideSpeedScale = if (isGentleMode) GENTLE_GLIDE_SPEED_MULTIPLIER else 1.0f
        val boundsX = TreeGeometryHelper.visibleWorldBoundsX(activeWorldScale)
        val visibleTopY = TreeGeometryHelper.visibleWorldTopY(activeWorldScale)
        val nextRepelled = (current.repelledRemainingSec - dt).coerceAtLeast(0f)
        var nextHungry = if (treeLevel >= FIRST_APPEAR_LEVEL) current.timeSinceLastCatchSec + dt else 0f

        if (treeLevel < FIRST_APPEAR_LEVEL || isTreeDead) {
            return WorldEagleStepResult(
                state = current.copy(
                    activeEagle = null,
                    repelledRemainingSec = nextRepelled,
                    timeSinceLastCatchSec = 0f,
                ),
            )
        }

        val eagle = current.activeEagle
        if (eagle == null) {
            if (nextRepelled > 0f || isAnyMinigameActive) {
                return WorldEagleStepResult(
                    state = current.copy(
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }
            val cd = (current.spawnCooldownSec - dt).coerceAtLeast(0f)
            if (cd > 0f) {
                return WorldEagleStepResult(
                    state = current.copy(
                        spawnCooldownSec = cd,
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }
            val (minCd, maxCd) = spawnCooldownRangeForLevel(treeLevel)
            val rolledCd = minCd + random.nextFloat() * (maxCd - minCd)
            val chance = spawnChanceForLevel(treeLevel)
            if (random.nextFloat() > chance) {
                return WorldEagleStepResult(
                    state = current.copy(
                        spawnCooldownSec = rolledCd,
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }
            val fromLeft = random.nextBoolean()
            val descendChance = if (treeLevel >= FREQUENT_FAR_SKY_LEVEL) 0.55f else 0.72f
            val baseY = 0.16f + random.nextFloat() * 0.06f
            val spawnX = if (activeWorldScale < 0.99f) {
                if (fromLeft) boundsX.minX - 0.12f else boundsX.maxX + 0.12f
            } else {
                if (fromLeft) 0.02f else 0.98f
            }
            val spawned = WorldEagle(
                uid = nextUid(),
                normX = spawnX,
                normY = baseY,
                layer = EagleDepthLayer.FAR_HAZY_SKY,
                visualScale = EagleDepthLayer.FAR_HAZY_SKY.scale,
                phase = WorldEaglePhase.SOARING_FAR,
                facingRight = fromLeft,
                layerTimerSec = 4.2f + random.nextFloat() * 2.0f,
                huntCountdownSec = nearHuntDurationForMode(isGentleMode),
                willDescendToMid = random.nextFloat() < descendChance,
                baseSkyY = baseY,
            )
            return WorldEagleStepResult(
                state = current.copy(
                    activeEagle = spawned,
                    spawnCooldownSec = rolledCd,
                    repelledRemainingSec = nextRepelled,
                    timeSinceLastCatchSec = nextHungry,
                ),
            )
        }

        val maxPanY = TreeGeometryHelper.maxCameraPanY(treeLevel)
        val newAge = eagle.ageSec + dt
        val dir = if (eagle.facingRight) 1f else -1f
        val smoothScale = eagle.visualScale + (eagle.layer.scale - eagle.visualScale) * (dt * 3.0f).coerceIn(0f, 1f)

        when (eagle.phase) {
            WorldEaglePhase.SOARING_FAR -> {
                // Layer 4 (xa nhất): slow distant sky parallax (`0.15f` applied at projection), visible in BOTH View 1 & View 2
                val nx = eagle.normX + dir * EagleDepthLayer.FAR_HAZY_SKY.speedNormPerSec * glideSpeedScale * dt
                val ny = (eagle.baseSkyY + sin(newAge * 1.1f) * 0.014f).coerceIn(0.15f, 0.24f)
                val nextTimer = (eagle.layerTimerSec - dt).coerceAtLeast(0f)
                if (nextTimer <= 0f && nx in 0.14f..0.86f && (eagle.willDescendToMid || random.nextFloat() < 0.50f)) {
                    val view2BaseY = if (maxPanY > 0f) 0.26f else 0.21f
                    val worldBehindY = view2BaseY - maxPanY
                    val behindTreeEagle = eagle.copy(
                        normX = nx,
                        normY = worldBehindY,
                        layer = EagleDepthLayer.BEHIND_TREE,
                        visualScale = smoothScale,
                        phase = WorldEaglePhase.GLIDING_BEHIND_TREE,
                        ageSec = newAge,
                        layerTimerSec = 4.0f + random.nextFloat() * 1.8f,
                        baseSkyY = view2BaseY,
                    )
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = behindTreeEagle,
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                    )
                }
                if (nx < boundsX.minX - 0.18f || nx > boundsX.maxX + 0.18f) {
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = null,
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                    )
                }
                return WorldEagleStepResult(
                    state = current.copy(
                        activeEagle = eagle.copy(
                            normX = nx,
                            normY = ny,
                            visualScale = smoothScale,
                            ageSec = newAge,
                            layerTimerSec = nextTimer,
                        ),
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }

            WorldEaglePhase.GLIDING_BEHIND_TREE -> {
                // Layer 3 (ngay phía sau cây): in 2-View anchored strictly to View 2 (`targetView2Y - maxPanY`, invisible in View 1)
                var nextFacing = eagle.facingRight
                var nx = eagle.normX + (if (nextFacing) 1f else -1f) * EagleDepthLayer.BEHIND_TREE.speedNormPerSec * glideSpeedScale * dt
                val targetView2Y = (eagle.baseSkyY + sin(newAge * 1.4f) * 0.028f)
                    .coerceIn(if (maxPanY > 0f) 0.20f else 0.17f, if (maxPanY > 0f) 0.34f else 0.28f)
                val targetWorldY = targetView2Y - maxPanY
                val ny = eagle.normY + (targetWorldY - eagle.normY) * (dt * 2.8f).coerceIn(0f, 1f)
                val nextTimer = (eagle.layerTimerSec - dt).coerceAtLeast(0f)

                if (eagle.willDescendToMid && !isAnyMinigameActive) {
                    if (nx >= 0.86f) {
                        nx = 0.86f
                        nextFacing = false
                    } else if (nx <= 0.14f) {
                        nx = 0.14f
                        nextFacing = true
                    }
                    if (nextTimer <= 0f && nx in 0.14f..0.86f) {
                        val midView2BaseY = if (maxPanY > 0f) 0.30f else 0.27f
                        val midEagle = eagle.copy(
                            normX = nx,
                            normY = midView2BaseY - maxPanY,
                            layer = EagleDepthLayer.MID_APPROACH,
                            visualScale = smoothScale,
                            phase = WorldEaglePhase.APPROACHING_MID,
                            facingRight = nextFacing,
                            ageSec = newAge,
                            layerTimerSec = MID_ENGAGE_WINDOW_SEC,
                            baseSkyY = midView2BaseY,
                        )
                        return WorldEagleStepResult(
                            state = current.copy(
                                activeEagle = midEagle,
                                repelledRemainingSec = nextRepelled,
                                timeSinceLastCatchSec = nextHungry,
                            ),
                            enteredMidLayerThisStep = true,
                            speechHint = "Đại bàng đang bay lại gần! Chạm vào đại bàng để bảo vệ các bạn thú nhé!",
                        )
                    }
                } else if (nx < boundsX.minX - 0.18f || nx > boundsX.maxX + 0.18f) {
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = null,
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                    )
                }

                return WorldEagleStepResult(
                    state = current.copy(
                        activeEagle = eagle.copy(
                            normX = nx,
                            normY = ny,
                            visualScale = smoothScale,
                            facingRight = nextFacing,
                            ageSec = newAge,
                            layerTimerSec = nextTimer,
                        ),
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }

            WorldEaglePhase.APPROACHING_MID -> {
                // Layer 2 (ngang cây): in 2-View anchored strictly to View 2 (`targetView2Y - maxPanY`, invisible in View 1)
                if (isAnyMinigameActive) {
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = eagle.copy(phase = WorldEaglePhase.LEAVING, visualScale = smoothScale, ageSec = newAge),
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                    )
                }
                var nextFacing = eagle.facingRight
                var nx = eagle.normX + (if (nextFacing) 1f else -1f) * EagleDepthLayer.MID_APPROACH.speedNormPerSec * glideSpeedScale * dt
                if (nx >= 0.84f) {
                    nx = 0.84f
                    nextFacing = false
                } else if (nx <= 0.16f) {
                    nx = 0.16f
                    nextFacing = true
                }
                val targetView2Y = (eagle.baseSkyY + sin(newAge * 1.8f) * 0.036f)
                    .coerceIn(if (maxPanY > 0f) 0.23f else 0.21f, if (maxPanY > 0f) 0.37f else 0.34f)
                val targetWorldY = targetView2Y - maxPanY
                val ny = eagle.normY + (targetWorldY - eagle.normY) * (dt * 3.2f).coerceIn(0f, 1f)
                val nextTimer = (eagle.layerTimerSec - dt).coerceAtLeast(0f)
                if (nextTimer <= 0f) {
                    val nearView2BaseY = if (maxPanY > 0f) 0.31f else 0.29f
                    val nearEagle = eagle.copy(
                        normX = nx,
                        normY = nearView2BaseY - maxPanY,
                        layer = EagleDepthLayer.NEAR_HUNT,
                        visualScale = smoothScale,
                        phase = WorldEaglePhase.HUNTING_NEAR,
                        facingRight = nextFacing,
                        ageSec = newAge,
                        huntCountdownSec = nearHuntDurationForMode(isGentleMode),
                        baseSkyY = nearView2BaseY,
                    )
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = nearEagle,
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                        enteredNearLayerThisStep = true,
                        speechHint = "Cẩn thận! Đại bàng đang lượn rất gần bầu trời phía trên!",
                    )
                }
                return WorldEagleStepResult(
                    state = current.copy(
                        activeEagle = eagle.copy(
                            normX = nx,
                            normY = ny,
                            visualScale = smoothScale,
                            facingRight = nextFacing,
                            ageSec = newAge,
                            layerTimerSec = nextTimer,
                        ),
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }

            WorldEaglePhase.HUNTING_NEAR -> {
                // Layer 1 (trước cây): in 2-View anchored strictly to View 2 (`targetView2Y - maxPanY`, invisible in View 1)
                if (isAnyMinigameActive) {
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = eagle.copy(phase = WorldEaglePhase.LEAVING, visualScale = smoothScale, ageSec = newAge),
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                    )
                }
                var nextFacing = eagle.facingRight
                var nx = eagle.normX + (if (nextFacing) 1f else -1f) * EagleDepthLayer.NEAR_HUNT.speedNormPerSec * glideSpeedScale * dt
                if (nx >= 0.86f) {
                    nx = 0.86f
                    nextFacing = false
                } else if (nx <= 0.14f) {
                    nx = 0.14f
                    nextFacing = true
                }
                val targetView2Y = (eagle.baseSkyY + sin(newAge * 2.4f) * 0.038f)
                    .coerceIn(if (maxPanY > 0f) 0.24f else 0.22f, if (maxPanY > 0f) 0.37f else 0.37f)
                val targetWorldY = targetView2Y - maxPanY
                val ny = eagle.normY + (targetWorldY - eagle.normY) * (dt * 3.5f).coerceIn(0f, 1f)

                // Instant mid-air intercept if a flying Sparrow collides with the Eagle's path
                val midAirSparrow = preyCandidates.firstOrNull { it.isMidAirCollision }
                if (midAirSparrow != null) {
                    val diving = eagle.copy(
                        normX = nx,
                        normY = ny,
                        facingRight = midAirSparrow.normX >= nx,
                        phase = WorldEaglePhase.SWOOPING_DIVE,
                        ageSec = newAge,
                        diveStartX = nx,
                        diveStartY = ny,
                        diveTargetX = midAirSparrow.normX,
                        diveTargetY = midAirSparrow.normY,
                        diveProgress = 0.35f,
                        lockedTarget = midAirSparrow,
                    )
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = diving,
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                        startedDiveThisStep = true,
                    )
                }

                val nextCountdown = (eagle.huntCountdownSec - dt).coerceAtLeast(0f)
                if (nextCountdown <= 0f) {
                    val target = selectBestPreyTarget(preyCandidates)
                    if (target != null) {
                        val diving = eagle.copy(
                            normX = nx,
                            normY = ny,
                            facingRight = target.normX >= nx,
                            phase = WorldEaglePhase.SWOOPING_DIVE,
                            ageSec = newAge,
                            huntCountdownSec = 0f,
                            diveStartX = nx,
                            diveStartY = ny,
                            diveTargetX = target.normX,
                            diveTargetY = target.normY,
                            diveProgress = 0f,
                            lockedTarget = target,
                        )
                        return WorldEagleStepResult(
                            state = current.copy(
                                activeEagle = diving,
                                repelledRemainingSec = nextRepelled,
                                timeSinceLastCatchSec = nextHungry,
                            ),
                            startedDiveThisStep = true,
                            speechHint = "Ôi! Đại bàng đang xà xuống bắt ${target.preyKind.titleVi}!",
                        )
                    } else {
                        // No vulnerable prey exposed -> eagle leaves hungry (timeSinceLastCatchSec keeps rising)
                        return WorldEagleStepResult(
                            state = current.copy(
                                activeEagle = eagle.copy(
                                    normX = nx,
                                    normY = ny,
                                    phase = WorldEaglePhase.LEAVING,
                                    ageSec = newAge,
                                    huntCountdownSec = 0f,
                                ),
                                repelledRemainingSec = nextRepelled,
                                timeSinceLastCatchSec = nextHungry,
                            ),
                        )
                    }
                }

                return WorldEagleStepResult(
                    state = current.copy(
                        activeEagle = eagle.copy(
                            normX = nx,
                            normY = ny,
                            visualScale = smoothScale,
                            facingRight = nextFacing,
                            ageSec = newAge,
                            huntCountdownSec = nextCountdown,
                        ),
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }

            WorldEaglePhase.SWOOPING_DIVE -> {
                val target = eagle.lockedTarget
                val baseDiveDuration = if (maxPanY > 0f) SWOOP_DIVE_TWO_VIEW_DURATION_SEC else SWOOP_DIVE_DURATION_SEC
                val diveDuration = if (isGentleMode) baseDiveDuration / GENTLE_SWOOP_SPEED_MULTIPLIER else baseDiveDuration
                val nextProg = (eagle.diveProgress + dt / diveDuration).coerceAtMost(1f)
                val (nx, ny) = com.example.model.eagle.EagleAnimationEngine.computeParabolicDivePoint(
                    startX = eagle.diveStartX,
                    startY = eagle.diveStartY,
                    targetX = eagle.diveTargetX,
                    targetY = eagle.diveTargetY,
                    progress = nextProg,
                )
                if (nextProg >= 1f) {
                    nextHungry = 0f
                    val carrying = eagle.copy(
                        normX = eagle.diveTargetX,
                        normY = eagle.diveTargetY,
                        phase = WorldEaglePhase.CARRYING_PREY_AWAY,
                        facingRight = eagle.diveTargetX >= 0.5f,
                        ageSec = newAge,
                        diveProgress = 1f,
                        carriedPreyKind = target?.preyKind,
                        lockedTarget = null,
                    )
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = carrying,
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                        caughtPrey = target,
                        speechHint = target?.let { "Ôi không! Đại bàng đã bắt mất ${it.preyKind.titleVi} rồi!" },
                    )
                }
                return WorldEagleStepResult(
                    state = current.copy(
                        activeEagle = eagle.copy(
                            normX = nx,
                            normY = ny,
                            ageSec = newAge,
                            diveProgress = nextProg,
                        ),
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }

            WorldEaglePhase.CARRYING_PREY_AWAY,
            WorldEaglePhase.LEAVING,
            -> {
                val climbSpeed = if (maxPanY > 0f && eagle.phase == WorldEaglePhase.CARRYING_PREY_AWAY) 0.56f else 0.24f
                val exitTopWorldY = minOf(-maxPanY - 0.18f, visibleTopY - 0.18f)
                val nx = eagle.normX + dir * 0.36f * dt
                val ny = eagle.normY - climbSpeed * dt
                if (nx < boundsX.minX - 0.18f || nx > boundsX.maxX + 0.18f || ny < exitTopWorldY) {
                    return WorldEagleStepResult(
                        state = current.copy(
                            activeEagle = null,
                            repelledRemainingSec = nextRepelled,
                            timeSinceLastCatchSec = nextHungry,
                        ),
                    )
                }
                return WorldEagleStepResult(
                    state = current.copy(
                        activeEagle = eagle.copy(
                            normX = nx,
                            normY = ny,
                            ageSec = newAge,
                        ),
                        repelledRemainingSec = nextRepelled,
                        timeSinceLastCatchSec = nextHungry,
                    ),
                )
            }
        }
    }

    /** True if the active roaming Eagle is currently in Layer 2 (`MID_APPROACH`) and can be tapped to launch the minigame. */
    fun canStartMinigameFromEagleTap(eagleState: WorldEagleState): Boolean {
        val e = eagleState.activeEagle ?: return false
        return e.layer == EagleDepthLayer.MID_APPROACH && e.phase == WorldEaglePhase.APPROACHING_MID
    }

    /**
     * Classifies whether the roaming Eagle should appear on the Lower-Root Sky Radar:
     * - `null`: not patrolling/hunting (absent, leaving, or carrying prey away)
     * - `1`: Far / High patrol (`L4` / `L3`) -> calm blue
     * - `2`: Mid approach (`L2`) -> warm orange with pulse halo
     * - `3`: Low / Danger (`L1` or active swoop dive) -> urgent red with shake & `!`
     */
    fun skyRadarDangerLevel(eagle: WorldEagle?): Int? {
        if (eagle == null) return null
        return when (eagle.phase) {
            WorldEaglePhase.SOARING_FAR,
            WorldEaglePhase.GLIDING_BEHIND_TREE,
            -> 1
            WorldEaglePhase.APPROACHING_MID -> 2
            WorldEaglePhase.HUNTING_NEAR,
            WorldEaglePhase.SWOOPING_DIVE,
            -> 3
            WorldEaglePhase.CARRYING_PREY_AWAY,
            WorldEaglePhase.LEAVING,
            -> null
        }
    }

    /**
     * Computes exact ScreenSpace normalized Y for a roaming Eagle:
     * - L4 (`SOARING_FAR`) in 2-View (`maxCameraPanY > 0f`): slow distant sky parallax (`0.15f`) visible in both View 1 & View 2.
     * - L3/L2/L1 & dive/carry/leave: standard WorldSpace -> ScreenSpace (`worldNormY + cameraPanY`).
     */
    fun computeEagleScreenNormY(
        eagle: WorldEagle,
        treeLevel: Int,
        cameraPanY: Float,
    ): Float {
        val maxPan = TreeGeometryHelper.maxCameraPanY(treeLevel)
        return if (maxPan > 0f && eagle.layer == EagleDepthLayer.FAR_HAZY_SKY && eagle.phase == WorldEaglePhase.SOARING_FAR) {
            (eagle.normY + cameraPanY * 0.15f).coerceIn(0.12f, 0.54f)
        } else {
            TreeGeometryHelper.worldToScreenNormY(eagle.normY, cameraPanY)
        }
    }

    /** True when a non-minigame 2-View Eagle is actively swooping or carrying caught prey away (triggers cinematic Panorama Zoom). */
    fun isEagleDiveCinemaActive(
        eagleState: WorldEagleState,
        treeLevel: Int,
        isMinigameActive: Boolean,
    ): Boolean {
        if (!TreeGeometryHelper.isTwoViewLevel(treeLevel) || isMinigameActive) return false
        val phase = eagleState.activeEagle?.phase ?: return false
        return phase == WorldEaglePhase.SWOOPING_DIVE || phase == WorldEaglePhase.CARRYING_PREY_AWAY
    }

    /**
     * Initializes the 5-round Protection Minigame lineup with all 5 prey species,
     * prioritizing the player's own tamed pets whenever owned.
     */
    fun startProtectionMinigame(
        tamedAnimalIds: Set<String>,
        hasTamedGreenWoodpecker: Boolean,
        tamedFrogCount: Int,
        mode: ParentDifficultyMode,
        startEagleX: Float = 0.50f,
        startEagleY: Float = 0.18f,
        treeLevel: Int = 1,
    ): EagleMinigameState {
        val isTwoView = TreeGeometryHelper.isTwoViewLevel(treeLevel)
        val hoverY = if (isTwoView) MINIGAME_TWO_VIEW_HOVER_Y else MINIGAME_ONE_VIEW_HOVER_Y
        val initialY = if (isTwoView) hoverY else startEagleY.coerceIn(0.14f, 0.22f)
        val slots = listOf(
            MinigamePreySlot(
                kind = EaglePreyKind.RABBIT,
                isPlayerTamed = "tame_rabbit" in tamedAnimalIds,
                homeX = 0.22f,
                homeY = 0.76f,
            ),
            MinigamePreySlot(
                kind = EaglePreyKind.SQUIRREL,
                isPlayerTamed = "tame_squirrel" in tamedAnimalIds,
                homeX = 0.36f,
                homeY = 0.72f,
            ),
            MinigamePreySlot(
                kind = EaglePreyKind.WOODPECKER,
                isPlayerTamed = hasTamedGreenWoodpecker || ("tame_woodpecker" in tamedAnimalIds),
                homeX = 0.64f,
                homeY = 0.70f,
            ),
            MinigamePreySlot(
                kind = EaglePreyKind.SPARROW,
                isPlayerTamed = false,
                homeX = 0.79f,
                homeY = 0.64f,
            ),
            MinigamePreySlot(
                kind = EaglePreyKind.FROG,
                isPlayerTamed = tamedFrogCount > 0,
                homeX = 0.76f,
                homeY = 0.78f,
            ),
        )
        return EagleMinigameState(
            isActive = true,
            phase = EagleMinigamePhase.INTRO_GATHERING,
            currentRound = 0,
            totalRounds = MINIGAME_TOTAL_ROUNDS,
            savedCount = 0,
            caughtCount = 0,
            roundResults = emptyList(),
            caughtHistory = emptyList(),
            preySlots = slots,
            targetKind = null,
            shelteredKind = null,
            phaseTimerSec = MINIGAME_INTRO_SEC,
            reactionTotalSec = reactionWindowForMode(mode),
            eagleX = startEagleX.coerceIn(0.18f, 0.82f),
            eagleY = initialY,
            hoverY = hoverY,
            eagleFacingRight = true,
            roundBannerTextVi = "Bảo vệ các bạn thú! Chạm đúng con thú đại bàng nhắm vào để gọi vào gốc cây trốn!",
        )
    }

    /**
     * Player taps one of the 5 prey animals during `SHOWING_INTENT`.
     * The tree base only has 1 shelter spot:
     * - Tapping the targeted prey sends it safely to the tree base -> Eagle swoops & misses -> SAVED!
     * - Tapping a wrong prey sends that wrong prey into the only tree base spot -> targeted prey stays exposed -> CAUGHT!
     */
    fun onTapMinigamePrey(
        current: EagleMinigameState,
        tappedKind: EaglePreyKind,
    ): EagleMinigameTapResult {
        if (!current.isActive || current.phase != EagleMinigamePhase.SHOWING_INTENT) {
            return EagleMinigameTapResult(current, handled = false)
        }
        val target = current.targetKind ?: return EagleMinigameTapResult(current, handled = false)
        if (current.shelteredKind != null) {
            return EagleMinigameTapResult(current, handled = false)
        }

        val tappedCorrect = tappedKind == target
        val targetSlot = current.preySlots.first { it.kind == target }
        val updatedSlots = current.preySlots.map { slot ->
            if (slot.kind == tappedKind) {
                slot.copy(
                    normX = SHELTER_X,
                    normY = SHELTER_Y,
                    isInShelter = true,
                )
            } else {
                slot
            }
        }
        val diveTargetX = targetSlot.homeX
        val diveTargetY = targetSlot.homeY

        val next = current.copy(
            phase = EagleMinigamePhase.SWOOPING_TO_RESOLVE,
            shelteredKind = tappedKind,
            preySlots = updatedSlots,
            phaseTimerSec = MINIGAME_SWOOP_SEC,
            diveStartX = current.eagleX,
            diveStartY = current.eagleY,
            diveTargetX = diveTargetX,
            diveTargetY = diveTargetY,
            swoopProgress = 0f,
            eagleFacingRight = diveTargetX >= current.eagleX,
            eagleCarryingKind = null,
            roundBannerTextVi = if (tappedCorrect) {
                "${tappedKind.titleVi} đã kịp chạy vào gốc cây trốn rồi!"
            } else {
                "Ôi! ${tappedKind.titleVi} chiếm chỗ gốc cây, đại bàng lao xuống ${target.titleVi}!"
            },
        )
        return EagleMinigameTapResult(
            state = next,
            handled = true,
            tappedCorrectTarget = tappedCorrect,
            tappedKind = tappedKind,
            speechHint = next.roundBannerTextVi,
        )
    }

    /**
     * Advances the active Protection Minigame by [dt] seconds.
     */
    fun stepMinigame(
        current: EagleMinigameState,
        dt: Float,
        mode: ParentDifficultyMode,
        random: Random = Random.Default,
    ): EagleMinigameStepResult {
        if (!current.isActive) return EagleMinigameStepResult(current)

        val safeDt = dt.coerceIn(0f, 0.1f)
        val glideSpeedScale = if (mode == ParentDifficultyMode.GENTLE) GENTLE_GLIDE_SPEED_MULTIPLIER else 1.0f
        val swoopDurationSec = minigameSwoopDurationForMode(mode)
        when (current.phase) {
            EagleMinigamePhase.INACTIVE,
            EagleMinigamePhase.FINISHED,
            -> return EagleMinigameStepResult(current)

            EagleMinigamePhase.INTRO_GATHERING -> {
                val rem = (current.phaseTimerSec - safeDt).coerceAtLeast(0f)
                val (nx, facing) = advanceMinigameSkyPatrol(current.eagleX, current.eagleFacingRight, safeDt * glideSpeedScale)
                if (rem <= 0f) {
                    return startNextMinigameRound(
                        current.copy(eagleX = nx, eagleFacingRight = facing),
                        mode = mode,
                        random = random,
                    )
                }
                return EagleMinigameStepResult(
                    state = current.copy(
                        eagleX = nx,
                        eagleFacingRight = facing,
                        phaseTimerSec = rem,
                    ),
                )
            }

            EagleMinigamePhase.SHOWING_INTENT -> {
                val rem = (current.phaseTimerSec - safeDt).coerceAtLeast(0f)
                val (nx, facing) = advanceMinigameSkyPatrol(current.eagleX, current.eagleFacingRight, safeDt * glideSpeedScale)
                if (rem <= 0f) {
                    val target = current.targetKind ?: EaglePreyKind.RABBIT
                    val targetSlot = current.preySlots.first { it.kind == target }
                    val swooping = current.copy(
                        phase = EagleMinigamePhase.SWOOPING_TO_RESOLVE,
                        eagleX = nx,
                        eagleFacingRight = targetSlot.homeX >= nx,
                        phaseTimerSec = swoopDurationSec,
                        diveStartX = nx,
                        diveStartY = current.eagleY,
                        diveTargetX = targetSlot.homeX,
                        diveTargetY = targetSlot.homeY,
                        swoopProgress = 0f,
                        roundBannerTextVi = "Hết giờ! Đại bàng xà xuống bắt ${target.titleVi}!",
                    )
                    return EagleMinigameStepResult(
                        state = swooping,
                        speechHint = swooping.roundBannerTextVi,
                    )
                }
                return EagleMinigameStepResult(
                    state = current.copy(
                        eagleX = nx,
                        eagleFacingRight = facing,
                        phaseTimerSec = rem,
                    ),
                )
            }

            EagleMinigamePhase.SWOOPING_TO_RESOLVE -> {
                val target = current.targetKind ?: EaglePreyKind.RABBIT
                val savedThisRound = current.shelteredKind == target
                val nextProg = (current.swoopProgress + safeDt / swoopDurationSec).coerceAtMost(1f)
                // First half (0..0.5): parabolic dive down to prey; second half (0.5..1.0): parabolic pull-up back to sky
                val isAscending = nextProg >= 0.5f
                val t = if (!isAscending) nextProg * 2f else (nextProg - 0.5f) * 2f
                val (ex, ey) = if (!isAscending) {
                    com.example.model.eagle.EagleAnimationEngine.computeParabolicDivePoint(
                        startX = current.diveStartX,
                        startY = current.diveStartY,
                        targetX = current.diveTargetX,
                        targetY = current.diveTargetY - 0.06f,
                        progress = t,
                    )
                } else {
                    com.example.model.eagle.EagleAnimationEngine.computeParabolicClimbPoint(
                        startX = current.diveTargetX,
                        startY = current.diveTargetY - 0.06f,
                        targetX = 0.50f,
                        targetY = current.hoverY,
                        progress = t,
                    )
                }
                val carryingNow = if (isAscending && !savedThisRound) target else null
                val updatedSlots = current.preySlots.map { slot ->
                    if (slot.kind == target && isAscending && !savedThisRound) {
                        slot.copy(
                            normX = ex,
                            normY = (ey + 0.07f).coerceAtMost(0.92f),
                            isCaughtThisRound = true,
                        )
                    } else {
                        slot
                    }
                }

                if (nextProg >= 1f) {
                    val nextSaved = current.savedCount + if (savedThisRound) 1 else 0
                    val nextCaught = current.caughtCount + if (savedThisRound) 0 else 1
                    val nextResults = current.roundResults + savedThisRound
                    val nextHistory = if (savedThisRound) current.caughtHistory else current.caughtHistory + target

                    if (current.currentRound >= current.totalRounds) {
                        val outcome = computeMinigameOutcome(
                            savedCount = nextSaved,
                            caughtHistory = nextHistory,
                            totalRounds = current.totalRounds,
                        )
                        val finished = current.copy(
                            isActive = false,
                            phase = EagleMinigamePhase.FINISHED,
                            savedCount = nextSaved,
                            caughtCount = nextCaught,
                            roundResults = nextResults,
                            caughtHistory = nextHistory,
                            lastRoundSaved = savedThisRound,
                            lastRoundCaughtKind = if (savedThisRound) null else target,
                            eagleX = ex,
                            eagleY = current.hoverY,
                            swoopProgress = 1f,
                            eagleCarryingKind = null,
                            preySlots = updatedSlots,
                        )
                        return EagleMinigameStepResult(
                            state = finished,
                            roundSavedThisStep = savedThisRound,
                            roundCaughtKindThisStep = if (savedThisRound) null else target,
                            outcome = outcome,
                        )
                    }

                    // Otherwise move into ROUND_RESET where sheltered & caught animals return so all 5 are ready again!
                    val resetSlots = updatedSlots.map { slot ->
                        slot.copy(
                            normX = slot.homeX,
                            normY = slot.homeY,
                            isInShelter = false,
                            isCaughtThisRound = false,
                        )
                    }
                    val resetting = current.copy(
                        phase = EagleMinigamePhase.ROUND_RESET,
                        savedCount = nextSaved,
                        caughtCount = nextCaught,
                        roundResults = nextResults,
                        caughtHistory = nextHistory,
                        lastRoundSaved = savedThisRound,
                        lastRoundCaughtKind = if (savedThisRound) null else target,
                        shelteredKind = null,
                        preySlots = resetSlots,
                        phaseTimerSec = MINIGAME_RESET_SEC,
                        eagleX = ex,
                        eagleY = current.hoverY,
                        swoopProgress = 1f,
                        eagleCarryingKind = null,
                        roundBannerTextVi = if (savedThisRound) {
                            "Tuyệt vời! Bé đã cứu được ${target.titleVi}! ($nextSaved/${current.totalRounds})"
                        } else {
                            "Đại bàng vừa bắt ${target.titleVi}! Các bạn thú quay lại chuẩn bị lượt tiếp!"
                        },
                    )
                    return EagleMinigameStepResult(
                        state = resetting,
                        roundSavedThisStep = savedThisRound,
                        roundCaughtKindThisStep = if (savedThisRound) null else target,
                        speechHint = resetting.roundBannerTextVi,
                    )
                }

                return EagleMinigameStepResult(
                    state = current.copy(
                        eagleX = ex,
                        eagleY = ey,
                        swoopProgress = nextProg,
                        eagleCarryingKind = carryingNow,
                        preySlots = updatedSlots,
                        phaseTimerSec = ((1f - nextProg) * swoopDurationSec).coerceAtLeast(0f),
                    ),
                )
            }

            EagleMinigamePhase.ROUND_RESET -> {
                val rem = (current.phaseTimerSec - safeDt).coerceAtLeast(0f)
                val (nx, facing) = advanceMinigameSkyPatrol(current.eagleX, current.eagleFacingRight, safeDt * glideSpeedScale)
                if (rem <= 0f) {
                    return startNextMinigameRound(
                        current.copy(eagleX = nx, eagleFacingRight = facing),
                        mode = mode,
                        random = random,
                    )
                }
                return EagleMinigameStepResult(
                    state = current.copy(
                        eagleX = nx,
                        eagleFacingRight = facing,
                        phaseTimerSec = rem,
                    ),
                )
            }
        }
    }

    /**
     * Exact reward & animal-loss rule for the 5-round Protection Minigame:
     * - Win (`savedCount >= 3`): awards 1 Score Bag (`NumberBagItem`) + repels Eagle for 180s.
     *   HOWEVER, if the same prey species was caught >= 2 times across the rounds, that prey is STILL lost!
     * - Loss (`savedCount < 3`): ALL distinct prey species caught in any round are lost!
     */
    fun computeMinigameOutcome(
        savedCount: Int,
        caughtHistory: List<EaglePreyKind>,
        totalRounds: Int = MINIGAME_TOTAL_ROUNDS,
    ): EagleMinigameOutcome {
        val didWin = savedCount >= MINIGAME_WIN_MIN_SAVED
        val caughtCounts = caughtHistory.groupingBy { it }.eachCount()
        val lostPrey: Set<EaglePreyKind> = if (didWin) {
            caughtCounts.filterValues { it >= 2 }.keys
        } else {
            caughtCounts.keys
        }
        return EagleMinigameOutcome(
            savedCount = savedCount,
            caughtCount = caughtHistory.size,
            totalRounds = totalRounds,
            didWin = didWin,
            rewardScoreBag = didWin,
            repelledDurationSec = if (didWin) EAGLE_REPELLED_COOLDOWN_SEC else 0f,
            caughtHistory = caughtHistory,
            permanentlyLostPrey = lostPrey,
        )
    }

    private fun startNextMinigameRound(
        current: EagleMinigameState,
        mode: ParentDifficultyMode,
        random: Random,
    ): EagleMinigameStepResult {
        val nextRound = current.currentRound + 1
        // Weight slightly toward player-tamed pets and occasionally allow repeat targets so the 2x-repeat rule matters!
        val allKinds = EaglePreyKind.entries
        val chosen = allKinds[random.nextInt(allKinds.size)]
        val reactSec = reactionWindowForMode(mode)
        val restoredSlots = current.preySlots.map {
            it.copy(
                normX = it.homeX,
                normY = it.homeY,
                isInShelter = false,
                isCaughtThisRound = false,
            )
        }
        val next = current.copy(
            phase = EagleMinigamePhase.SHOWING_INTENT,
            currentRound = nextRound,
            preySlots = restoredSlots,
            targetKind = chosen,
            shelteredKind = null,
            phaseTimerSec = reactSec,
            reactionTotalSec = reactSec,
            eagleY = current.hoverY,
            swoopProgress = 0f,
            eagleCarryingKind = null,
            roundBannerTextVi = "Lượt $nextRound/${current.totalRounds}: Đại bàng muốn bắt ${chosen.titleVi}! Nhanh chạm vào ${chosen.shortLabelVi}!",
        )
        return EagleMinigameStepResult(
            state = next,
            newRoundStartedKind = chosen,
            speechHint = "Đại bàng nhắm vào ${chosen.titleVi}! Chạm vào ${chosen.shortLabelVi} để trốn vào gốc cây!",
        )
    }

    private fun advanceMinigameSkyPatrol(
        eagleX: Float,
        facingRight: Boolean,
        dt: Float,
    ): Pair<Float, Boolean> {
        var nextFacing = facingRight
        var nx = eagleX + (if (nextFacing) 1f else -1f) * 0.20f * dt
        if (nx >= 0.82f) {
            nx = 0.82f
            nextFacing = false
        } else if (nx <= 0.18f) {
            nx = 0.18f
            nextFacing = true
        }
        return nx to nextFacing
    }
}
