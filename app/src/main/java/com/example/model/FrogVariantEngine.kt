package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Distinct frog species / color variants rendered over the frog spritesheet:
 * - [GREEN_DEFAULT]: Default green frog (ếch con / ếch cụ & tamed helper frogs).
 * - [RED_MAD]: Red crazy frog (ếch điên) — appears on the last 5 levels (Lv 12..16),
 *   frantically competes for bugs, hops non-stop, and rapid-tapping launches the Speed Bug-Eating Mini-Game.
 * - [YELLOW_TREE]: Yellow tree frog (nhái) — small frog size, lives exclusively on tree mushroom shelves,
 *   treetop, and hides/peeks inside the foliage canopy; no minigame; only leaves when the tree is shaken
 *   (falls to grass then hops away, or occasionally hides behind the tree roots).
 * - [PURPLE_GIANT_TOAD]: Purple giant toad (cóc đại) — 1.5x the size of Large Frog (ếch cụ),
 *   eats small frogs, sparrows, woodpeckers, and even meadow numbers when enraged; 2 taps provoke a
 *   meadow-wide rampage including center-screen tongue lashes; ONLY leaves when a predator
 *   (Snake, Tiger/Leopard, Eagle) or a fallen Beehive on the ground scares it off.
 */
enum class FrogVariant {
    GREEN_DEFAULT,
    RED_MAD,
    YELLOW_TREE,
    PURPLE_GIANT_TOAD,
}

/**
 * Lifecycle & habitat phase for [FrogVariant.YELLOW_TREE] (Nhái vàng).
 */
enum class YellowTreeFrogPhase {
    NONE,
    ON_MUSHROOM,
    ON_TREETOP,
    HIDING_IN_CANOPY,
    PEEKING_IN_CANOPY,
    SHAKEN_FALLING,
    HIDING_BEHIND_ROOT,
}

/**
 * A beehive knocked off the Knowledge Tree branch (via tree shake, bear shake, or tap)
 * that tumbles to the grass and buzzes angrily for several seconds, scaring away [FrogVariant.PURPLE_GIANT_TOAD].
 */
data class FallenBeehive(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val groundY: Float = DepthLane.TREE_LEVEL.groundY + 0.015f,
    val hasLanded: Boolean = false,
    val ageSec: Float = 0f,
    val maxGroundSec: Float = 6.5f,
    val rotationDeg: Float = 0f,
    val hiveLevel: Int = 1,
    val scaleMultiplier: Float = 1f,
)

enum class PurpleToadPreyType {
    NONE,
    SMALL_FROG,
    SPARROW,
    WOODPECKER,
    MEADOW_NUMBER,
    CENTER_SCREEN_LASH,
}

data class PurpleToadPredationResult(
    val updatedToad: ActiveFrog,
    val preyType: PurpleToadPreyType = PurpleToadPreyType.NONE,
    val eatenFrogUid: Long? = null,
    val eatenWoodpeckerUid: Long? = null,
    val eatenSparrow: Boolean = false,
    val eatenNumberTokenUid: Long? = null,
    val eatenNumberValue: Int? = null,
    val speechAnnouncement: String? = null,
)

object FrogVariantRules {

    /** Last 5 levels of the 16-level Knowledge Tree (Lv 12, 13, 14, 15, 16). */
    const val RED_MAD_MIN_LEVEL: Int = 12

    /** Yellow tree frog unlocks alongside trunk mushroom platforms (Lv 6..16). */
    const val YELLOW_TREE_MIN_LEVEL: Int = 6

    /** Purple giant toad unlocks at Lv 10..16 where all counters (Snake, Tiger, Eagle, Beehive) exist. */
    const val PURPLE_TOAD_MIN_LEVEL: Int = 10

    /** Purple giant toad visual scale multiplier relative to Large Frog (ếch cụ). */
    const val PURPLE_TOAD_SCALE_MULTIPLIER: Float = 1.5f

    /** Purple giant toad collision half-width multiplier relative to Large Frog. */
    const val PURPLE_TOAD_HALF_WIDTH_MULTIPLIER: Float = 1.45f

    /** Number of taps needed to provoke [FrogVariant.PURPLE_GIANT_TOAD] into rampage. */
    const val PURPLE_TOAD_PROVOKE_TAPS: Int = 2

    /** Number of continuous taps needed to launch Speed Bug-Eating Mini-Game on [FrogVariant.RED_MAD]. */
    const val RED_MAD_PROVOKE_TAPS: Int = 3

    /** Extended tongue reach for Purple Giant Toad (lets it lash birds and center screen). */
    const val PURPLE_TOAD_TONGUE_REACH_H: Float = 0.72f

    /** Continuous frantic hopping interval for Red Mad Frog outside minigame. */
    const val RED_MAD_HOP_INTERVAL_SEC: Float = 0.48f

    /** Hyper-fast hopping interval for Red Mad Frog inside Speed Bug-Eating Mini-Game. */
    const val RED_MAD_MINIGAME_HOP_INTERVAL_SEC: Float = 0.28f

    /** Fast roaming hop interval for Rampaging Purple Giant Toad searching the grass for food. */
    const val PURPLE_RAMPAGE_HOP_INTERVAL_SEC: Float = 0.58f

    /** Calm Purple Giant Toad hop interval. */
    const val PURPLE_CALM_HOP_INTERVAL_SEC: Float = 4.2f

    /** Chance a Yellow Tree Frog hides behind tree roots after falling from a tree shake instead of leaving immediately. */
    const val YELLOW_HIDE_BEHIND_ROOT_CHANCE: Float = 0.36f

    /** Gravity used for shaken Yellow Tree Frog & falling Beehives. */
    const val FALL_GRAVITY: Float = 1.85f

    fun isRedMadUnlockedForLevel(treeLevel: Int): Boolean =
        treeLevel >= RED_MAD_MIN_LEVEL

    fun isYellowTreeUnlockedForLevel(treeLevel: Int): Boolean =
        treeLevel >= YELLOW_TREE_MIN_LEVEL

    fun isPurpleToadUnlockedForLevel(treeLevel: Int): Boolean =
        treeLevel >= PURPLE_TOAD_MIN_LEVEL

    fun visualSizeMultiplier(variant: FrogVariant): Float = when (variant) {
        FrogVariant.PURPLE_GIANT_TOAD -> PURPLE_TOAD_SCALE_MULTIPLIER
        else -> 1.0f
    }

    fun maxTongueReachH(variant: FrogVariant): Float = when (variant) {
        FrogVariant.PURPLE_GIANT_TOAD -> PURPLE_TOAD_TONGUE_REACH_H
        else -> FrogMotionEngine.MAX_TONGUE_REACH_H
    }

    /** True when the active Frog Duel is specifically the Red Mad Frog's Speed Bug-Eating Mini-Game. */
    fun isSpeedEatMinigameActive(frogs: List<ActiveFrog>): Boolean =
        frogs.any { !it.isTamed && it.variant == FrogVariant.RED_MAD && it.isAngry }

    /**
     * Checks whether any natural counter that scares away [FrogVariant.PURPLE_GIANT_TOAD] is active:
     * - Snake ([EcosystemCreatureKind.SNAKE])
     * - Tiger / Leopard ([EcosystemCreatureKind.TIGER_LEOPARD])
     * - Eagle ([EcosystemCreatureKind.EAGLE] or [WorldEagleState.activeEagle])
     * - Beehive fallen onto the meadow ground ([FallenBeehive.hasLanded])
     */
    fun hasPurpleToadRepellent(
        ecosystem: EcosystemState,
        worldEagle: WorldEagleState,
        fallenBeehives: List<FallenBeehive>,
    ): Boolean {
        if (worldEagle.activeEagle != null) return true
        if (fallenBeehives.any { it.hasLanded }) return true
        return ecosystem.creatures.any { c ->
            c.behavior != CreatureBehaviorState.FLEEING && (
                c.kind == EcosystemCreatureKind.SNAKE ||
                    c.kind == EcosystemCreatureKind.TIGER_LEOPARD ||
                    c.kind == EcosystemCreatureKind.EAGLE
                )
        }
    }

    /** Describes which repellent scared away the Purple Giant Toad for lively Vietnamese TTS feedback. */
    fun describeRepellentVi(
        ecosystem: EcosystemState,
        worldEagle: WorldEagleState,
        fallenBeehives: List<FallenBeehive>,
    ): String = when {
        fallenBeehives.any { it.hasLanded } ->
            "Tổ ong rơi xuống đất! Ong bay ra làm Cóc đại tím sợ quá nhảy trốn mất rồi!"
        worldEagle.activeEagle != null || ecosystem.creatures.any { it.kind == EcosystemCreatureKind.EAGLE && it.behavior != CreatureBehaviorState.FLEEING } ->
            "Đại bàng xuất hiện trên bầu trời! Cóc đại tím hoảng sợ nhảy đi mất rồi!"
        ecosystem.creatures.any { it.kind == EcosystemCreatureKind.TIGER_LEOPARD && it.behavior != CreatureBehaviorState.FLEEING } ->
            "Báo hổ đi tới rồi! Cóc đại tím sợ quá phải nhảy trốn đi ngay!"
        else ->
            "Rắn xanh bò tới làm Cóc đại tím hoảng hồn nhảy đi mất rồi!"
    }

    /** Treetop crown perch coordinate `(worldNormX, worldNormY)` for Yellow Tree Frog. */
    fun treetopPerchAnchor(
        stage: TreeStage,
        level: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> {
        val rx = TreeGeometryHelper.canopyRadiusXNorm(stage, level, aspectRatio)
        val crownY = TreeGeometryHelper.crownYNorm(stage, level)
        val x = (TreeGeometryHelper.TREE_CENTER_X + rx * 0.14f).coerceIn(0.42f, 0.58f)
        val y = (crownY + 0.025f).coerceAtMost(TreeGeometryHelper.TREE_GROUND_Y - 0.16f)
        return x to y
    }

    /** Canopy foliage hide/peek coordinate `(worldNormX, worldNormY)` for Yellow Tree Frog. */
    fun canopyHideAnchor(
        stage: TreeStage,
        level: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        sideSign: Float = -1f,
    ): Pair<Float, Float> {
        val rx = TreeGeometryHelper.canopyRadiusXNorm(stage, level, aspectRatio)
        val ry = TreeGeometryHelper.canopyRadiusYNorm(stage, level)
        val cy = TreeGeometryHelper.canopyCenterYNorm(stage, level)
        val dir = if (sideSign >= 0f) 1f else -1f
        val x = (TreeGeometryHelper.TREE_CENTER_X + dir * rx * 0.34f).coerceIn(0.28f, 0.72f)
        val y = (cy - ry * 0.10f).coerceAtMost(TreeGeometryHelper.TREE_GROUND_Y - 0.14f)
        return x to y
    }

    /** Behind-root hiding anchor `(worldNormX, worldNormY)` right behind the left/right edge of the tree trunk base. */
    fun behindRootHideAnchor(
        level: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        sideSign: Float = -1f,
    ): Pair<Float, Float> {
        val barkHalfW = TreeGeometryHelper.trunkBarkHalfWidthNorm(level, aspectRatio)
        val dir = if (sideSign >= 0f) 1f else -1f
        val x = (TreeGeometryHelper.TREE_CENTER_X + dir * (barkHalfW * 0.92f + 0.012f)).coerceIn(0.36f, 0.64f)
        return x to (DepthLane.FAR_BACK.groundY + 0.055f)
    }

    /** Spawns a Red Mad Frog (Ếch điên đỏ) hopping energetically onto the meadow. */
    fun spawnRedMadFrog(
        uid: Long,
        fromLeft: Boolean,
        random: Random = Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val lane = if (random.nextBoolean()) DepthLane.FOREGROUND else DepthLane.TREE_LEVEL
        return FrogMotionEngine.spawnEnteringFrog(
            uid = uid,
            isLarge = false,
            fromLeft = fromLeft,
            initialLane = lane,
            initialHopCooldownSec = RED_MAD_HOP_INTERVAL_SEC,
            random = random,
            aspectRatio = aspectRatio,
        ).copy(
            variant = FrogVariant.RED_MAD,
            nextHuntCooldownSec = 1.4f + random.nextFloat() * 1.1f,
            hopDurationSec = 0.46f,
        )
    }

    /** Spawns a Yellow Tree Frog (Nhái vàng) directly on a trunk mushroom platform or treetop/canopy. */
    fun spawnYellowTreeFrog(
        uid: Long,
        treeStage: TreeStage,
        treeLevel: Int,
        mushroomPlatforms: List<TreeMushroomPlatform>,
        occupiedMushroomIds: Set<String> = emptySet(),
        random: Random = Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val freeMush = mushroomPlatforms.filter { it.id !in occupiedMushroomIds }
        val chosenMush = if (freeMush.isNotEmpty() && random.nextFloat() < 0.68f) {
            freeMush[random.nextInt(freeMush.size)]
        } else {
            null
        }
        return if (chosenMush != null) {
            ActiveFrog(
                uid = uid,
                isLarge = false,
                variant = FrogVariant.YELLOW_TREE,
                normX = chosenMush.worldNormX,
                normY = chosenMush.worldNormY,
                depthLane = DepthLane.TREE_LEVEL,
                hopStartLane = DepthLane.TREE_LEVEL,
                hopStartX = chosenMush.worldNormX,
                hopTargetX = chosenMush.worldNormX,
                hopProgress = 1f,
                isHopping = false,
                hopCooldownSec = 2.0f + random.nextFloat() * 2.0f,
                nextHuntCooldownSec = 2.6f + random.nextFloat() * 2.4f,
                facingRight = chosenMush.side > 0,
                perchedMushroomId = chosenMush.id,
                mushroomPerchRemainingSec = 4.2f + random.nextFloat() * 3.6f,
                yellowTreePhase = YellowTreeFrogPhase.ON_MUSHROOM,
                yellowPhaseTimerSec = 4.2f + random.nextFloat() * 3.6f,
                yellowCanopySide = if (chosenMush.side > 0) 1f else -1f,
            )
        } else {
            val side = if (random.nextBoolean()) 1f else -1f
            val startInCanopy = random.nextFloat() < 0.45f
            val (anchorX, anchorY) = if (startInCanopy) {
                canopyHideAnchor(treeStage, treeLevel, aspectRatio, side)
            } else {
                treetopPerchAnchor(treeStage, treeLevel, aspectRatio)
            }
            ActiveFrog(
                uid = uid,
                isLarge = false,
                variant = FrogVariant.YELLOW_TREE,
                normX = anchorX,
                normY = anchorY,
                depthLane = DepthLane.TREE_LEVEL,
                hopStartLane = DepthLane.TREE_LEVEL,
                hopStartX = anchorX,
                hopTargetX = anchorX,
                hopProgress = 1f,
                isHopping = false,
                hopCooldownSec = 2.2f,
                nextHuntCooldownSec = 3.0f + random.nextFloat() * 2.0f,
                facingRight = side > 0f,
                yellowTreePhase = if (startInCanopy) YellowTreeFrogPhase.PEEKING_IN_CANOPY else YellowTreeFrogPhase.ON_TREETOP,
                yellowPhaseTimerSec = if (startInCanopy) 3.0f else (4.5f + random.nextFloat() * 3.0f),
                yellowPeekProgress = if (startInCanopy) 0.15f else 0f,
                yellowCanopySide = side,
            )
        }
    }

    /** Spawns a Purple Giant Toad (Cóc đại tím — 1.5x Large Frog) hopping heavily into the meadow. */
    fun spawnPurpleGiantToad(
        uid: Long,
        fromLeft: Boolean,
        random: Random = Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val lane = if (random.nextBoolean()) DepthLane.FOREGROUND else DepthLane.TREE_LEVEL
        return FrogMotionEngine.spawnEnteringFrog(
            uid = uid,
            isLarge = true,
            fromLeft = fromLeft,
            initialLane = lane,
            initialHopCooldownSec = PURPLE_CALM_HOP_INTERVAL_SEC,
            random = random,
            aspectRatio = aspectRatio,
        ).copy(
            variant = FrogVariant.PURPLE_GIANT_TOAD,
            nextHuntCooldownSec = 4.5f + random.nextFloat() * 2.5f,
            toadPredationCooldownSec = 3.0f + random.nextFloat() * 2.0f,
            toadCenterLashCooldownSec = 3.2f,
        )
    }

    /**
     * Dislodges a Yellow Tree Frog when the player (or bear) shakes the Knowledge Tree:
     * - If perched on mushroom, treetop, or hiding/peeking in canopy -> drops into [YellowTreeFrogPhase.SHAKEN_FALLING]
     *   falling down to the meadow grass.
     * - If already hiding behind the tree roots ([YellowTreeFrogPhase.HIDING_BEHIND_ROOT]) -> gets startled and hops away off-screen!
     */
    fun dislodgeYellowTreeFrogOnShake(
        frog: ActiveFrog,
        random: Random = Random,
    ): ActiveFrog {
        if (frog.variant != FrogVariant.YELLOW_TREE || frog.isLeaving || frog.isDragging) return frog
        if (frog.yellowTreePhase == YellowTreeFrogPhase.SHAKEN_FALLING) return frog
        if (frog.yellowTreePhase == YellowTreeFrogPhase.HIDING_BEHIND_ROOT) {
            return frog.copy(
                yellowTreePhase = YellowTreeFrogPhase.NONE,
                isLeaving = true,
                leaveTowardRight = frog.normX >= TreeGeometryHelper.TREE_CENTER_X,
                depthLane = DepthLane.TREE_LEVEL,
                hopStartLane = DepthLane.TREE_LEVEL,
                normY = DepthLane.TREE_LEVEL.groundY,
                hopCooldownSec = FrogMotionEngine.LEAVING_HOP_INTERVAL_SEC,
                targetBugUid = null,
                chaseBugUid = null,
            )
        }
        val side = if (frog.normX >= TreeGeometryHelper.TREE_CENTER_X) 1f else -1f
        val targetX = (frog.normX + side * (0.09f + random.nextFloat() * 0.08f)).coerceIn(0.16f, 0.84f)
        val landingLane = if (random.nextBoolean()) DepthLane.TREE_LEVEL else DepthLane.FOREGROUND
        return frog.copy(
            perchedMushroomId = null,
            targetMushroomId = null,
            mushroomPerchRemainingSec = 0f,
            targetBugUid = null,
            chaseBugUid = null,
            chaseTargetX = null,
            chaseTargetY = null,
            isPreparingAim = false,
            preAimRemainingSec = 0f,
            yellowTreePhase = YellowTreeFrogPhase.SHAKEN_FALLING,
            yellowPhaseTimerSec = 0f,
            yellowPeekProgress = 0f,
            isHopping = true,
            hopStartLane = DepthLane.TREE_LEVEL,
            depthLane = landingLane,
            hopStartX = frog.normX,
            hopTargetX = targetX,
            hopStartNormY = frog.normY,
            hopTargetNormY = landingLane.groundY,
            hopProgress = 0f,
            hopDurationSec = 0.56f,
            hopPeakHeight = 0.07f,
            facingRight = side > 0f,
        )
    }

    /**
     * Pure state machine stepping [FrogVariant.YELLOW_TREE] across its tree-exclusive habitats:
     * - [YellowTreeFrogPhase.ON_MUSHROOM]: perches on mushrooms, hops to another mushroom, treetop, or hides in canopy.
     * - [YellowTreeFrogPhase.ON_TREETOP]: perches on treetop, hunts nearby bugs, hops to mushroom or hides in canopy.
     * - [YellowTreeFrogPhase.HIDING_IN_CANOPY]: tucked inside leaves, periodically pops head out into [YellowTreeFrogPhase.PEEKING_IN_CANOPY].
     * - [YellowTreeFrogPhase.PEEKING_IN_CANOPY]: smoothly pokes head out of foliage then ducks back in (or hops onto mushroom/treetop).
     * - [YellowTreeFrogPhase.SHAKEN_FALLING]: tumbling onto grass after tree shake; on touchdown either hops away off-screen (~64%)
     *   or jumps to hide behind the tree roots (~36%).
     * - [YellowTreeFrogPhase.HIDING_BEHIND_ROOT]: peeks shyly from behind trunk base for several seconds before leaving or climbing back.
     */
    fun stepYellowTreeFrog(
        frog: ActiveFrog,
        dt: Float,
        stage: TreeStage,
        treeLevel: Int,
        mushroomPlatforms: List<TreeMushroomPlatform>,
        occupiedMushroomIds: Set<String>,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        random: Random = Random,
        onLandedOnMushroom: ((String) -> Unit)? = null,
    ): ActiveFrog {
        val platformById = mushroomPlatforms.associateBy { it.id }

        // 1. Mid-flight hop (between mushrooms, treetop, canopy, falling after shake, or jumping behind roots)
        if (frog.isHopping) {
            val nextProg = (frog.hopProgress + dt / frog.hopDurationSec.coerceAtLeast(0.18f)).coerceIn(0f, 1f)
            val airT = if (frog.yellowTreePhase == YellowTreeFrogPhase.SHAKEN_FALLING) {
                nextProg
            } else {
                FrogCanvasController.airborneProgress(nextProg)
            }
            val startY = frog.hopStartNormY ?: frog.hopStartLane.groundY
            val endY = frog.hopTargetNormY ?: frog.depthLane.groundY
            val baseY = startY + (endY - startY) * airT
            val arcLift = sin(airT * PI).toFloat() * frog.hopPeakHeight
            val nx = frog.hopStartX + (frog.hopTargetX - frog.hopStartX) * airT
            val ny = baseY - arcLift

            if (nextProg < 1f) {
                return frog.copy(
                    normX = nx,
                    normY = ny,
                    hopProgress = nextProg,
                )
            }

            // Touchdown!
            return when (frog.yellowTreePhase) {
                YellowTreeFrogPhase.SHAKEN_FALLING -> {
                    val hideBehindRoot = random.nextFloat() < YELLOW_HIDE_BEHIND_ROOT_CHANCE
                    if (hideBehindRoot) {
                        val rootSide = if (frog.hopTargetX >= TreeGeometryHelper.TREE_CENTER_X) 1f else -1f
                        val (rx, ry) = behindRootHideAnchor(treeLevel, aspectRatio, rootSide)
                        frog.copy(
                            normX = frog.hopTargetX,
                            normY = endY,
                            yellowTreePhase = YellowTreeFrogPhase.HIDING_BEHIND_ROOT,
                            yellowPhaseTimerSec = 5.0f + random.nextFloat() * 3.0f,
                            yellowCanopySide = rootSide,
                            isHopping = true,
                            hopStartLane = frog.depthLane,
                            depthLane = DepthLane.FAR_BACK,
                            hopStartX = frog.hopTargetX,
                            hopTargetX = rx,
                            hopStartNormY = endY,
                            hopTargetNormY = ry,
                            hopProgress = 0f,
                            hopDurationSec = 0.50f,
                            hopPeakHeight = 0.09f,
                            facingRight = rx >= frog.hopTargetX,
                        )
                    } else {
                        val exitRight = frog.hopTargetX >= TreeGeometryHelper.TREE_CENTER_X
                        frog.copy(
                            normX = frog.hopTargetX,
                            normY = endY,
                            yellowTreePhase = YellowTreeFrogPhase.NONE,
                            isHopping = false,
                            hopProgress = 1f,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            isLeaving = true,
                            leaveTowardRight = exitRight,
                            facingRight = exitRight,
                            hopCooldownSec = FrogMotionEngine.LEAVING_HOP_INTERVAL_SEC,
                        )
                    }
                }

                YellowTreeFrogPhase.HIDING_BEHIND_ROOT -> {
                    val (rx, ry) = behindRootHideAnchor(treeLevel, aspectRatio, frog.yellowCanopySide)
                    frog.copy(
                        normX = rx,
                        normY = ry,
                        depthLane = DepthLane.FAR_BACK,
                        hopStartLane = DepthLane.FAR_BACK,
                        isHopping = false,
                        hopProgress = 1f,
                        hopStartNormY = null,
                        hopTargetNormY = null,
                        facingRight = frog.yellowCanopySide > 0f,
                    )
                }

                else -> {
                    val landedMush = frog.targetMushroomId?.let { platformById[it] }
                    if (landedMush != null) {
                        onLandedOnMushroom?.invoke(landedMush.id)
                        frog.copy(
                            normX = landedMush.worldNormX,
                            normY = landedMush.worldNormY,
                            depthLane = DepthLane.TREE_LEVEL,
                            hopStartLane = DepthLane.TREE_LEVEL,
                            isHopping = false,
                            hopProgress = 1f,
                            perchedMushroomId = landedMush.id,
                            targetMushroomId = null,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            yellowTreePhase = YellowTreeFrogPhase.ON_MUSHROOM,
                            yellowPhaseTimerSec = 3.8f + random.nextFloat() * 3.4f,
                            mushroomPerchRemainingSec = 3.8f + random.nextFloat() * 3.4f,
                        )
                    } else if (frog.yellowTreePhase == YellowTreeFrogPhase.HIDING_IN_CANOPY) {
                        frog.copy(
                            normX = frog.hopTargetX,
                            normY = endY,
                            depthLane = DepthLane.TREE_LEVEL,
                            isHopping = false,
                            hopProgress = 1f,
                            perchedMushroomId = null,
                            targetMushroomId = null,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            yellowPhaseTimerSec = 2.6f + random.nextFloat() * 2.4f,
                            yellowPeekProgress = 0f,
                        )
                    } else {
                        frog.copy(
                            normX = frog.hopTargetX,
                            normY = endY,
                            depthLane = DepthLane.TREE_LEVEL,
                            isHopping = false,
                            hopProgress = 1f,
                            perchedMushroomId = null,
                            targetMushroomId = null,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            yellowTreePhase = YellowTreeFrogPhase.ON_TREETOP,
                            yellowPhaseTimerSec = 4.2f + random.nextFloat() * 3.4f,
                        )
                    }
                }
            }
        }

        // 2. Stationary phase stepping
        // Hold still while actively aiming or tongue-snapping a bug
        if (frog.isPreparingAim || frog.tongueProgress > 0f || frog.targetBugUid != null) {
            return frog
        }

        return when (frog.yellowTreePhase) {
            YellowTreeFrogPhase.HIDING_BEHIND_ROOT -> {
                val (rx, ry) = behindRootHideAnchor(treeLevel, aspectRatio, frog.yellowCanopySide)
                val rem = frog.yellowPhaseTimerSec - dt
                if (rem <= 0f) {
                    // After hiding behind roots, either climb back up to a mushroom (~40%) or hop away (~60%)
                    val freeMush = mushroomPlatforms.filter { it.id !in occupiedMushroomIds }
                    if (freeMush.isNotEmpty() && random.nextFloat() < 0.40f) {
                        val dest = freeMush.minByOrNull { it.tierIndex } ?: freeMush.first()
                        FrogMotionEngine.launchHopToMushroom(
                            frog = frog.copy(
                                normX = rx,
                                normY = ry,
                                yellowTreePhase = YellowTreeFrogPhase.ON_MUSHROOM,
                            ),
                            platform = dest,
                            aspectRatio = aspectRatio,
                        )
                    } else {
                        val exitRight = frog.yellowCanopySide >= 0f
                        frog.copy(
                            normX = rx,
                            normY = DepthLane.TREE_LEVEL.groundY,
                            depthLane = DepthLane.TREE_LEVEL,
                            hopStartLane = DepthLane.TREE_LEVEL,
                            yellowTreePhase = YellowTreeFrogPhase.NONE,
                            isLeaving = true,
                            leaveTowardRight = exitRight,
                            facingRight = exitRight,
                            hopCooldownSec = FrogMotionEngine.LEAVING_HOP_INTERVAL_SEC,
                        )
                    }
                } else {
                    frog.copy(
                        normX = rx,
                        normY = ry,
                        yellowPhaseTimerSec = rem,
                    )
                }
            }

            YellowTreeFrogPhase.HIDING_IN_CANOPY -> {
                val (cx, cy) = canopyHideAnchor(stage, treeLevel, aspectRatio, frog.yellowCanopySide)
                val rem = frog.yellowPhaseTimerSec - dt
                if (rem <= 0f) {
                    // Pop yellow head out of the canopy leaves to peek around!
                    frog.copy(
                        normX = cx,
                        normY = cy,
                        yellowTreePhase = YellowTreeFrogPhase.PEEKING_IN_CANOPY,
                        yellowPhaseTimerSec = 2.6f + random.nextFloat() * 1.6f,
                        yellowPeekProgress = 0.05f,
                        facingRight = frog.yellowCanopySide >= 0f,
                    )
                } else {
                    frog.copy(
                        normX = cx,
                        normY = cy,
                        yellowPhaseTimerSec = rem,
                        yellowPeekProgress = (frog.yellowPeekProgress - dt * 2.8f).coerceAtLeast(0f),
                    )
                }
            }

            YellowTreeFrogPhase.PEEKING_IN_CANOPY -> {
                val (cx, cy) = canopyHideAnchor(stage, treeLevel, aspectRatio, frog.yellowCanopySide)
                val rem = frog.yellowPhaseTimerSec - dt
                val nextPeek = if (rem > 0.45f) {
                    (frog.yellowPeekProgress + dt * 2.8f).coerceAtMost(1f)
                } else {
                    (frog.yellowPeekProgress - dt * 2.4f).coerceAtLeast(0f)
                }
                if (rem <= 0f) {
                    val roll = random.nextFloat()
                    val freeMush = mushroomPlatforms.filter { it.id !in occupiedMushroomIds }
                    when {
                        // ~52% duck right back inside the leaves ("thi thoảng thò đầu ra rồi lại trốn vào")
                        roll < 0.52f -> frog.copy(
                            normX = cx,
                            normY = cy,
                            yellowTreePhase = YellowTreeFrogPhase.HIDING_IN_CANOPY,
                            yellowPhaseTimerSec = 2.4f + random.nextFloat() * 2.6f,
                            yellowPeekProgress = 0f,
                            yellowCanopySide = if (random.nextFloat() < 0.45f) -frog.yellowCanopySide else frog.yellowCanopySide,
                        )
                        // ~28% hop out onto a mushroom shelf
                        roll < 0.80f && freeMush.isNotEmpty() -> {
                            val dest = freeMush[random.nextInt(freeMush.size)]
                            FrogMotionEngine.launchHopToMushroom(
                                frog = frog.copy(
                                    normX = cx,
                                    normY = cy,
                                    yellowTreePhase = YellowTreeFrogPhase.ON_MUSHROOM,
                                    yellowPeekProgress = 0f,
                                ),
                                platform = dest,
                                aspectRatio = aspectRatio,
                            )
                        }
                        // ~20% hop up onto the treetop crown
                        else -> launchYellowHopToTreetop(
                            frog = frog.copy(normX = cx, normY = cy, yellowPeekProgress = 0f),
                            stage = stage,
                            treeLevel = treeLevel,
                            aspectRatio = aspectRatio,
                        )
                    }
                } else {
                    frog.copy(
                        normX = cx,
                        normY = cy,
                        yellowPhaseTimerSec = rem,
                        yellowPeekProgress = nextPeek,
                    )
                }
            }

            YellowTreeFrogPhase.ON_TREETOP -> {
                val (tx, ty) = treetopPerchAnchor(stage, treeLevel, aspectRatio)
                val rem = frog.yellowPhaseTimerSec - dt
                if (rem <= 0f) {
                    val freeMush = mushroomPlatforms.filter { it.id !in occupiedMushroomIds }
                    val roll = random.nextFloat()
                    when {
                        roll < 0.48f -> launchYellowHopIntoCanopy(
                            frog = frog.copy(normX = tx, normY = ty),
                            stage = stage,
                            treeLevel = treeLevel,
                            sideSign = if (random.nextBoolean()) 1f else -1f,
                            aspectRatio = aspectRatio,
                        )
                        freeMush.isNotEmpty() -> {
                            val dest = freeMush.maxByOrNull { it.tierIndex } ?: freeMush.first()
                            FrogMotionEngine.launchHopToMushroom(
                                frog = frog.copy(
                                    normX = tx,
                                    normY = ty,
                                    yellowTreePhase = YellowTreeFrogPhase.ON_MUSHROOM,
                                ),
                                platform = dest,
                                aspectRatio = aspectRatio,
                            )
                        }
                        else -> frog.copy(
                            normX = tx,
                            normY = ty,
                            yellowPhaseTimerSec = 3.5f + random.nextFloat() * 2.5f,
                        )
                    }
                } else {
                    frog.copy(
                        normX = tx,
                        normY = ty,
                        yellowPhaseTimerSec = rem,
                    )
                }
            }

            YellowTreeFrogPhase.ON_MUSHROOM, YellowTreeFrogPhase.NONE -> {
                val currentMush = frog.perchedMushroomId?.let { platformById[it] }
                if (currentMush == null) {
                    val freeMush = mushroomPlatforms.filter { it.id !in occupiedMushroomIds }
                    if (freeMush.isNotEmpty()) {
                        val dest = freeMush[random.nextInt(freeMush.size)]
                        FrogMotionEngine.launchHopToMushroom(
                            frog = frog.copy(yellowTreePhase = YellowTreeFrogPhase.ON_MUSHROOM),
                            platform = dest,
                            aspectRatio = aspectRatio,
                        )
                    } else {
                        launchYellowHopToTreetop(frog, stage, treeLevel, aspectRatio)
                    }
                } else {
                    val rem = frog.yellowPhaseTimerSec - dt
                    val anchored = frog.copy(
                        normX = currentMush.worldNormX,
                        normY = currentMush.worldNormY,
                        yellowTreePhase = YellowTreeFrogPhase.ON_MUSHROOM,
                        subDepthOffsetY = 0f,
                    )
                    if (rem <= 0f) {
                        val otherMushrooms = mushroomPlatforms.filter {
                            it.id != currentMush.id && it.id !in occupiedMushroomIds
                        }
                        val roll = random.nextFloat()
                        when {
                            roll < 0.42f && otherMushrooms.isNotEmpty() -> {
                                val dest = otherMushrooms[random.nextInt(otherMushrooms.size)]
                                FrogMotionEngine.launchHopToMushroom(anchored, dest, aspectRatio)
                            }
                            roll < 0.72f -> launchYellowHopIntoCanopy(
                                frog = anchored,
                                stage = stage,
                                treeLevel = treeLevel,
                                sideSign = if (currentMush.side >= 0) 1f else -1f,
                                aspectRatio = aspectRatio,
                            )
                            else -> launchYellowHopToTreetop(anchored, stage, treeLevel, aspectRatio)
                        }
                    } else {
                        anchored.copy(yellowPhaseTimerSec = rem)
                    }
                }
            }

            YellowTreeFrogPhase.SHAKEN_FALLING -> frog
        }
    }

    fun launchYellowHopToTreetop(
        frog: ActiveFrog,
        stage: TreeStage,
        treeLevel: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val (tx, ty) = treetopPerchAnchor(stage, treeLevel, aspectRatio)
        val rise = (frog.normY - ty).coerceAtLeast(0f)
        return frog.copy(
            perchedMushroomId = null,
            targetMushroomId = null,
            yellowTreePhase = YellowTreeFrogPhase.ON_TREETOP,
            yellowPeekProgress = 0f,
            hopStartLane = DepthLane.TREE_LEVEL,
            depthLane = DepthLane.TREE_LEVEL,
            hopStartX = frog.normX,
            hopTargetX = tx,
            hopStartNormY = frog.normY,
            hopTargetNormY = ty,
            hopProgress = 0f,
            hopDurationSec = (0.64f + rise * 0.25f).coerceIn(0.60f, 0.88f),
            hopPeakHeight = (0.10f + rise * 0.16f).coerceIn(0.10f, 0.22f),
            isHopping = true,
            facingRight = tx >= frog.normX,
        )
    }

    fun launchYellowHopIntoCanopy(
        frog: ActiveFrog,
        stage: TreeStage,
        treeLevel: Int,
        sideSign: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val (cx, cy) = canopyHideAnchor(stage, treeLevel, aspectRatio, sideSign)
        val rise = (frog.normY - cy).coerceAtLeast(0f)
        return frog.copy(
            perchedMushroomId = null,
            targetMushroomId = null,
            yellowTreePhase = YellowTreeFrogPhase.HIDING_IN_CANOPY,
            yellowCanopySide = if (sideSign >= 0f) 1f else -1f,
            yellowPeekProgress = 0f,
            hopStartLane = DepthLane.TREE_LEVEL,
            depthLane = DepthLane.TREE_LEVEL,
            hopStartX = frog.normX,
            hopTargetX = cx,
            hopStartNormY = frog.normY,
            hopTargetNormY = cy,
            hopProgress = 0f,
            hopDurationSec = (0.58f + rise * 0.22f).coerceIn(0.56f, 0.82f),
            hopPeakHeight = 0.10f,
            isHopping = true,
            facingRight = cx >= frog.normX,
        )
    }

    /** Steps all falling/grounded beehives and reports whether any beehive just landed on the grass this frame. */
    fun stepFallenBeehives(
        beehives: List<FallenBeehive>,
        dt: Float,
    ): Pair<List<FallenBeehive>, Boolean> {
        if (beehives.isEmpty() || dt <= 0f) return beehives to false
        var anyJustLanded = false
        val next = beehives.mapNotNull { hive ->
            if (hive.hasLanded) {
                val nextAge = hive.ageSec + dt
                if (nextAge >= hive.maxGroundSec) {
                    null
                } else {
                    hive.copy(ageSec = nextAge)
                }
            } else {
                val nextVy = hive.vy + FALL_GRAVITY * dt
                val nx = (hive.normX + hive.vx * dt).coerceIn(0.14f, 0.86f)
                val ny = hive.normY + nextVy * dt
                val nextRot = hive.rotationDeg + (if (hive.vx >= 0f) 1f else -1f) * 210f * dt
                if (ny >= hive.groundY) {
                    anyJustLanded = true
                    hive.copy(
                        normX = nx,
                        normY = hive.groundY,
                        vx = 0f,
                        vy = 0f,
                        hasLanded = true,
                        ageSec = 0f,
                        rotationDeg = (nextRot % 360f).coerceIn(-24f, 24f),
                    )
                } else {
                    hive.copy(
                        normX = nx,
                        normY = ny,
                        vy = nextVy,
                        rotationDeg = nextRot,
                    )
                }
            }
        }
        return next to anyJustLanded
    }

    /**
     * Evaluates predation & center-screen tongue lashes for [FrogVariant.PURPLE_GIANT_TOAD]:
     * - Calm or rampaging: can eat small frogs (ếch con), Reward Sparrow (chim sẻ), and Woodpeckers (chim gõ kiến)
     *   within [PURPLE_TOAD_TONGUE_REACH_H].
     * - Enraged ([ActiveFrog.isToadRampaging] == true): ALSO eats meadow Numbers ([DroppedToken.isNumber]) AND
     *   periodically lashes its giant purple tongue straight into the center of the screen!
     */
    fun stepPurpleToadPredation(
        toad: ActiveFrog,
        allFrogs: List<ActiveFrog>,
        ecosystem: EcosystemState,
        tokens: List<DroppedToken>,
        dt: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        random: Random = Random,
    ): PurpleToadPredationResult {
        if (toad.variant != FrogVariant.PURPLE_GIANT_TOAD || toad.isLeaving || toad.isDragging) {
            return PurpleToadPredationResult(toad)
        }
        val decayedLashPulse = (toad.centerLashPulseSec - dt).coerceAtLeast(0f)
        val workingToad = toad.copy(centerLashPulseSec = decayedLashPulse)

        if (workingToad.tongueProgress > 0f || workingToad.isHopping) {
            return PurpleToadPredationResult(
                workingToad.copy(
                    toadPredationCooldownSec = (workingToad.toadPredationCooldownSec - dt).coerceAtLeast(0f),
                    toadCenterLashCooldownSec = (workingToad.toadCenterLashCooldownSec - dt).coerceAtLeast(0f),
                ),
            )
        }

        val nextPredCd = (workingToad.toadPredationCooldownSec - dt).coerceAtLeast(0f)
        val nextCenterCd = (workingToad.toadCenterLashCooldownSec - dt).coerceAtLeast(0f)
        val reachH = PURPLE_TOAD_TONGUE_REACH_H

        fun inReach(tx: Float, ty: Float): Boolean =
            FrogMotionEngine.isotropicDistanceH(workingToad.normX, workingToad.normY, tx, ty, aspectRatio) <= reachH

        if (nextPredCd <= 0f) {
            // Priority 1 (when rampaging): Meadow Number Tokens ("ăn được cả số (khi tức giận)")
            if (workingToad.isToadRampaging) {
                val targetNum = tokens
                    .filter { it.isNumber && !it.isBusyInMotion && inReach(it.normX, it.normY) }
                    .minByOrNull {
                        FrogMotionEngine.isotropicDistanceH(workingToad.normX, workingToad.normY, it.normX, it.normY, aspectRatio)
                    }
                if (targetNum != null) {
                    val strike = workingToad.copy(
                        tongueProgress = 1f,
                        tongueTargetX = targetNum.normX,
                        tongueTargetY = targetNum.normY,
                        facingRight = targetNum.normX >= workingToad.normX,
                        isMiss = false,
                        targetBugUid = null,
                        chaseBugUid = null,
                        toadPredationCooldownSec = 2.6f + random.nextFloat() * 1.4f,
                        toadCenterLashCooldownSec = maxOf(nextCenterCd, 2.2f),
                    )
                    return PurpleToadPredationResult(
                        updatedToad = strike,
                        preyType = PurpleToadPreyType.MEADOW_NUMBER,
                        eatenNumberTokenUid = targetNum.uid,
                        eatenNumberValue = targetNum.numberValue,
                        speechAnnouncement = "Á! Cóc đại tím đang nổi giận và nuốt mất số ${KnowledgeCatalog.numberWord(targetNum.numberValue)} rồi!",
                    )
                }
            }

            // Priority 2: Small Frogs (ếch con) on the meadow
            val targetSmallFrog = allFrogs
                .filter { other ->
                    other.uid != workingToad.uid &&
                        !other.isLarge &&
                        !other.isLeaving &&
                        !other.isDragging &&
                        other.variant != FrogVariant.PURPLE_GIANT_TOAD &&
                        other.perchedMushroomId == null &&
                        other.yellowTreePhase != YellowTreeFrogPhase.HIDING_IN_CANOPY &&
                        other.yellowTreePhase != YellowTreeFrogPhase.PEEKING_IN_CANOPY &&
                        other.yellowTreePhase != YellowTreeFrogPhase.ON_TREETOP &&
                        other.yellowTreePhase != YellowTreeFrogPhase.HIDING_BEHIND_ROOT &&
                        inReach(other.normX, other.normY)
                }
                .minByOrNull {
                    FrogMotionEngine.isotropicDistanceH(workingToad.normX, workingToad.normY, it.normX, it.normY, aspectRatio)
                }
            if (targetSmallFrog != null) {
                val strike = workingToad.copy(
                    tongueProgress = 1f,
                    tongueTargetX = targetSmallFrog.normX,
                    tongueTargetY = targetSmallFrog.normY,
                    facingRight = targetSmallFrog.normX >= workingToad.normX,
                    isMiss = false,
                    targetBugUid = null,
                    chaseBugUid = null,
                    toadPredationCooldownSec = if (workingToad.isToadRampaging) 2.4f else 4.8f,
                    toadCenterLashCooldownSec = maxOf(nextCenterCd, 2.0f),
                )
                return PurpleToadPredationResult(
                    updatedToad = strike,
                    preyType = PurpleToadPreyType.SMALL_FROG,
                    eatenFrogUid = targetSmallFrog.uid,
                    speechAnnouncement = "Ôi không! Cóc đại tím nuốt chửng bạn ếch con rồi!",
                )
            }

            // Priority 3: Reward Sparrow (chim sẻ)
            val sp = ecosystem.sparrow
            if (sp != null &&
                sp.phase != SparrowPhase.SCARED_AWAY &&
                sp.phase != SparrowPhase.LEAVING_HAPPY &&
                inReach(sp.normX, sp.normY)
            ) {
                val strike = workingToad.copy(
                    tongueProgress = 1f,
                    tongueTargetX = sp.normX,
                    tongueTargetY = sp.normY,
                    facingRight = sp.normX >= workingToad.normX,
                    isMiss = false,
                    targetBugUid = null,
                    chaseBugUid = null,
                    toadPredationCooldownSec = if (workingToad.isToadRampaging) 2.5f else 5.0f,
                    toadCenterLashCooldownSec = maxOf(nextCenterCd, 2.0f),
                )
                return PurpleToadPredationResult(
                    updatedToad = strike,
                    preyType = PurpleToadPreyType.SPARROW,
                    eatenSparrow = true,
                    speechAnnouncement = "Úi! Cóc đại tím phóng lưỡi bắt mất chim sẻ rồi!",
                )
            }

            // Priority 4: Woodpecker (chim gõ kiến)
            val wp = ecosystem.creatures
                .filter { c ->
                    c.kind == EcosystemCreatureKind.WOODPECKER &&
                        c.behavior != CreatureBehaviorState.FLEEING &&
                        inReach(c.normX, c.normY)
                }
                .minByOrNull {
                    FrogMotionEngine.isotropicDistanceH(workingToad.normX, workingToad.normY, it.normX, it.normY, aspectRatio)
                }
            if (wp != null) {
                val strike = workingToad.copy(
                    tongueProgress = 1f,
                    tongueTargetX = wp.normX,
                    tongueTargetY = wp.normY,
                    facingRight = wp.normX >= workingToad.normX,
                    isMiss = false,
                    targetBugUid = null,
                    chaseBugUid = null,
                    toadPredationCooldownSec = if (workingToad.isToadRampaging) 2.5f else 5.0f,
                    toadCenterLashCooldownSec = maxOf(nextCenterCd, 2.0f),
                )
                return PurpleToadPredationResult(
                    updatedToad = strike,
                    preyType = PurpleToadPreyType.WOODPECKER,
                    eatenWoodpeckerUid = wp.uid,
                    speechAnnouncement = "Chà! Cóc đại tím phóng lưỡi ăn luôn chim gõ kiến rồi!",
                )
            }
        }

        // Dramatic center-screen tongue lash when rampaging ("Thậm chí còn phóng lưỡi vào giữa màn hình.")
        if (workingToad.isToadRampaging && nextCenterCd <= 0f) {
            val centerX = 0.46f + random.nextFloat() * 0.08f
            val centerY = 0.44f + random.nextFloat() * 0.10f
            val strike = workingToad.copy(
                tongueProgress = 1f,
                tongueTargetX = centerX,
                tongueTargetY = centerY,
                facingRight = centerX >= workingToad.normX,
                isMiss = false,
                targetBugUid = null,
                chaseBugUid = null,
                toadPredationCooldownSec = maxOf(nextPredCd, 1.4f),
                toadCenterLashCooldownSec = 3.2f + random.nextFloat() * 1.8f,
                centerLashPulseSec = 0.65f,
            )
            return PurpleToadPredationResult(
                updatedToad = strike,
                preyType = PurpleToadPreyType.CENTER_SCREEN_LASH,
            )
        }

        return PurpleToadPredationResult(
            updatedToad = workingToad.copy(
                toadPredationCooldownSec = nextPredCd,
                toadCenterLashCooldownSec = nextCenterCd,
            ),
        )
    }
}
