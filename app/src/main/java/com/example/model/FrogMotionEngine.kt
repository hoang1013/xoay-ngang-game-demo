package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class FrogHopSize(
    val smallStepMultiplier: Int,
    val stepMultiplier: Float,
) {
    SMALL(1, 1.0f),
    LARGE(2, 1.35f),
}

data class FrogCollisionResult(
    val tokens: List<DroppedToken>,
    val seeds: List<DroppedSeed>,
    val bags: List<NumberBagItem>,
    val hadCollision: Boolean,
)

object FrogMotionEngine {

    /** Normal calm hopping interval (~10s between hops). */
    const val CALM_HOP_INTERVAL_SEC: Float = 10.0f

    /** Minimum phase gap kept between the two calm frogs so they never hop in lockstep. */
    const val CALM_STAGGER_MIN_GAP_SEC: Float = 3.5f

    /** Angry mini-game continuous hopping interval (1s between hops). */
    const val ANGRY_HOP_INTERVAL_SEC: Float = 1.0f

    /** Angry mini-game pre-aim pause duration (frog stops 1s before locking aim & firing). */
    const val ANGRY_PRE_AIM_PAUSE_SEC: Float = 1.0f

    /** Gentle Mode adds +1.1s to frog wind-up/pre-aim pause -> 2.1s total (within 2.0f..2.4f s). */
    const val GENTLE_EXTRA_PRE_AIM_SEC: Float = 1.1f

    /** Default tongue extension/retraction progress decay rate (per second). */
    const val TONGUE_DECAY_SPEED_DEFAULT: Float = 3.2f

    /** Gentle Mode slows frog tongue launch/retraction to 65% of default speed. */
    const val GENTLE_TONGUE_SPEED_MULTIPLIER: Float = 0.65f

    /** Angry pre-aim wind-up pause before locking aim onto a bug. */
    fun preAimPauseDurationSec(isGentleMode: Boolean): Float =
        if (isGentleMode) (ANGRY_PRE_AIM_PAUSE_SEC + GENTLE_EXTRA_PRE_AIM_SEC).coerceIn(2.0f, 2.4f)
        else ANGRY_PRE_AIM_PAUSE_SEC

    /** Calm/tamed aiming lock delay before tongue fires (extended to 2.0..2.4s in Gentle Mode). */
    fun warningDelayDurationSec(baseDelaySec: Float, isGentleMode: Boolean): Float =
        if (isGentleMode) maxOf(baseDelaySec + 1.0f, 2.15f).coerceIn(2.0f, 2.4f)
        else baseDelaySec

    /** Rate at which [ActiveFrog.tongueProgress] animates out/back (`3.2f/s` default, `65%` in Gentle Mode). */
    fun tongueProgressDecayRate(isGentleMode: Boolean): Float =
        if (isGentleMode) TONGUE_DECAY_SPEED_DEFAULT * GENTLE_TONGUE_SPEED_MULTIPLIER
        else TONGUE_DECAY_SPEED_DEFAULT

    /** Post-minigame continuous hopping exit pause between consecutive hops. */
    const val LEAVING_HOP_INTERVAL_SEC: Float = 0.08f

    /** Maximum isotropic frog tongue strike distance expressed in screen-height units (`H`). */
    const val MAX_TONGUE_REACH_H: Float = 0.44f

    /** Brief inter-hop rest interval (~0.10s..0.18s) while hopping to chase out-of-reach prey. */
    const val CHASE_HOP_INTERVAL_MIN_SEC: Float = 0.10f
    const val CHASE_HOP_INTERVAL_MAX_SEC: Float = 0.18f

    /** Maximum seconds spent chasing a single prey bug before giving up cleanly. */
    const val MAX_CHASE_DURATION_SEC: Float = 5.5f

    /** Horizontal separation required when two frogs occupy the exact same ground layer (at default 16:9 aspect). */
    const val MIN_SAME_LAYER_FROG_SEP_X: Float = 0.1236f

    fun minSameLayerFrogSepX(aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT): Float =
        0.22f / aspectRatio.coerceIn(1.2f, 2.5f)

    /** Isotropic distance in screen-height units (`H`): `hypot((x2 - x1) * aspectRatio, y2 - y1)`. */
    fun isotropicDistanceH(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        return hypot((x2 - x1) * safeAspect, y2 - y1)
    }

    /** True iff isotropic distance from frog `(frogX, frogY)` to target `(targetX, targetY)` is `<= maxReachH`. */
    fun isWithinTongueReach(
        frogX: Float,
        frogY: Float,
        targetX: Float,
        targetY: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        maxReachH: Float = MAX_TONGUE_REACH_H,
    ): Boolean = isotropicDistanceH(frogX, frogY, targetX, targetY, aspectRatio) <= maxReachH

    /** Clamps tongue endpoint so stored normalized distance never exceeds [maxReachH]. */
    fun clampTongueTarget(
        frogX: Float,
        frogY: Float,
        targetX: Float,
        targetY: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        maxReachH: Float = MAX_TONGUE_REACH_H,
    ): Pair<Float, Float> {
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val dxW = (targetX - frogX) * safeAspect
        val dy = targetY - frogY
        val distH = hypot(dxW, dy)
        if (distH <= maxReachH || distH <= 1e-5f) return targetX to targetY
        val scale = maxReachH / distH
        val clampedX = (frogX + (dxW * scale) / safeAspect).coerceIn(0.02f, 0.98f)
        val clampedY = (frogY + dy * scale).coerceIn(-1.25f, 0.96f)
        return clampedX to clampedY
    }

    /** Off-screen threshold at which a leaving frog is completely outside the viewport. */
    const val EXIT_OFFSCREEN_LEFT_X: Float = -0.10f
    const val EXIT_OFFSCREEN_RIGHT_X: Float = 1.10f

    /**
     * Isotropic small-step length expressed in screen-height units (`H`) so physical dp travel
     * is compact and identical across 16:9 and 20:9 landscape screens:
     * - FOREGROUND: `0.130 H` (~47dp on 360dp height)
     * - TREE_LEVEL: `0.105 H` (~38dp)
     * - BACK:       `0.085 H` (~31dp)
     * - FAR_BACK:   `0.065 H` (~23dp)
     */
    fun smallStepHeightUnits(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.13f
        DepthLane.TREE_LEVEL -> 0.105f
        DepthLane.BACK -> 0.085f
        DepthLane.FAR_BACK -> 0.065f
    }

    /** Normalized horizontal step distance for a small hop on [lane] at [aspectRatio] (`W / H`). */
    fun smallStepForLane(
        lane: DepthLane,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float = smallStepHeightUnits(lane) / aspectRatio.coerceIn(1.2f, 2.5f)

    /**
     * Large hop = 1.35x small step on the same depth layer.
     */
    fun stepDistanceForLane(
        lane: DepthLane,
        hopSize: FrogHopSize,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float = smallStepForLane(lane, aspectRatio) * hopSize.stepMultiplier

    fun minFrogX(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.20f
        DepthLane.TREE_LEVEL -> 0.14f
        else -> 0.10f
    }

    fun maxFrogX(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.85f
        DepthLane.TREE_LEVEL -> 0.86f
        else -> 0.90f
    }

    fun hopPeakFor(lane: DepthLane, hopSize: FrogHopSize): Float {
        val smallPeak = 0.65f * smallStepHeightUnits(lane)
        return if (hopSize == FrogHopSize.LARGE) smallPeak * 1.25f else smallPeak
    }

    private fun hopDurationFor(
        startLane: DepthLane,
        targetLane: DepthLane,
        hopSize: FrogHopSize,
        isLeaving: Boolean = false,
    ): Float {
        val base = if (hopSize == FrogHopSize.LARGE) {
            FrogCanvasController.LARGE_HOP_DURATION_SEC
        } else {
            FrogCanvasController.SMALL_HOP_DURATION_SEC
        }
        val layerBonus = if (targetLane != startLane) 0.02f else 0f
        val speedFactor = if (isLeaving) 0.86f else 1.0f
        return (base + layerBonus) * speedFactor
    }

    fun spawnEnteringFrog(
        uid: Long,
        isLarge: Boolean,
        fromLeft: Boolean,
        initialLane: DepthLane = DepthLane.FOREGROUND,
        initialHopCooldownSec: Float = if (isLarge) CALM_HOP_INTERVAL_SEC else CALM_HOP_INTERVAL_SEC * 0.5f,
        random: Random = Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val hopSize = if (isLarge && random.nextBoolean()) FrogHopSize.LARGE else FrogHopSize.SMALL
        val stepDist = stepDistanceForLane(initialLane, hopSize, aspectRatio)
        val startX = if (fromLeft) -0.03f else 1.03f
        val targetX = (if (fromLeft) startX + stepDist else startX - stepDist)
            .safeCoerceIn(minFrogX(initialLane), maxFrogX(initialLane))
        return ActiveFrog(
            uid = uid,
            isLarge = isLarge,
            normX = startX,
            normY = initialLane.groundY,
            nextHuntCooldownSec = random.nextFloat() * 4.5f + if (isLarge) 8.0f else 7.0f,
            depthLane = initialLane,
            hopStartLane = initialLane,
            hopStartX = startX,
            hopTargetX = targetX,
            hopProgress = 0f,
            hopDurationSec = hopDurationFor(initialLane, initialLane, hopSize),
            hopPeakHeight = hopPeakFor(initialLane, hopSize),
            isHopping = true,
            hopCooldownSec = initialHopCooldownSec,
            facingRight = fromLeft,
        )
    }

    fun visualScale(frog: ActiveFrog): Float {
        if (frog.variant == FrogVariant.YELLOW_TREE && !frog.isLeaving &&
            frog.yellowTreePhase != YellowTreeFrogPhase.NONE &&
            frog.yellowTreePhase != YellowTreeFrogPhase.SHAKEN_FALLING &&
            frog.yellowTreePhase != YellowTreeFrogPhase.HIDING_BEHIND_ROOT
        ) {
            return DepthLane.TREE_LEVEL.depthScale
        }
        if (frog.perchedMushroomId != null && !frog.isHopping) {
            return DepthLane.TREE_LEVEL.depthScale
        }
        if (!frog.isHopping) return frog.depthLane.depthScale
        val airT = FrogCanvasController.airborneProgress(frog.hopProgress)
        val startScale = if (frog.perchedMushroomId != null) {
            DepthLane.TREE_LEVEL.depthScale
        } else {
            frog.hopStartLane.depthScale
        }
        val endScale = if (frog.targetMushroomId != null) {
            DepthLane.TREE_LEVEL.depthScale
        } else {
            frog.depthLane.depthScale
        }
        return startScale + (endScale - startScale) * airT
    }

    /**
     * Checks whether any two active (non-leaving) frogs overlap horizontally on the same DepthLane.
     */
    fun areFrogsOverlappingOnSameLayer(
        frogs: List<ActiveFrog>,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Boolean {
        val minSep = minSameLayerFrogSepX(aspectRatio)
        val active = frogs.filter { !it.isLeaving && !it.isDragging }
        for (i in active.indices) {
            for (j in i + 1 until active.size) {
                val a = active[i]
                val b = active[j]
                if (a.depthLane == b.depthLane) {
                    val ax = if (a.isHopping) a.hopTargetX else a.normX
                    val bx = if (b.isHopping) b.hopTargetX else b.normX
                    if (abs(ax - bx) < minSep - 0.005f) return true
                }
            }
        }
        return false
    }

    fun stepFrogs(
        frogs: List<ActiveFrog>,
        dt: Float,
        stage: TreeStage,
        random: Random = Random,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        angryAllowedXRange: ClosedFloatingPointRange<Float>? = null,
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        mushroomPlatforms: List<TreeMushroomPlatform> = emptyList(),
        sparrowOccupiedMushroomId: String? = null,
        allowMushroomClimbing: Boolean = false,
        activeBugs: List<ActiveBug> = emptyList(),
        onLandedOnMushroom: ((String) -> Unit)? = null,
        @Suppress("UNUSED_PARAMETER") isGentleMode: Boolean = false,
        treeLevel: Int = TreeGeometryHelper.defaultLevelForStage(stage),
    ): List<ActiveFrog> {
        if (frogs.isEmpty()) return emptyList()
        val working = frogs.toMutableList()
        val platformById = mushroomPlatforms.associateBy { it.id }

        fun occupiedMushroomIdsExcluding(excludeIdx: Int): Set<String> = buildSet {
            sparrowOccupiedMushroomId?.let { add(it) }
            working.forEachIndexed { idx, other ->
                if (idx != excludeIdx) {
                    other.perchedMushroomId?.let { add(it) }
                    other.targetMushroomId?.let { add(it) }
                }
            }
        }

        for (i in working.indices) {
            val rawFrog = working[i]
            val frog = if (rawFrog.mushroomBounceSec > 0f) {
                rawFrog.copy(mushroomBounceSec = (rawFrog.mushroomBounceSec - dt).coerceAtLeast(0f))
            } else {
                rawFrog
            }
            if (frog.isDragging) {
                working[i] = frog
                continue
            }
            val others = working.filterIndexed { idx, _ -> idx != i }
            val occupiedMushrooms = occupiedMushroomIdsExcluding(i)

            // Yellow Tree Frog (Nhái vàng): lives strictly on trunk mushrooms, treetop, and canopy foliage
            // until shaken down onto the meadow grass.
            if (frog.variant == FrogVariant.YELLOW_TREE && !frog.isLeaving) {
                working[i] = FrogVariantRules.stepYellowTreeFrog(
                    frog = frog,
                    dt = dt,
                    stage = stage,
                    treeLevel = treeLevel,
                    mushroomPlatforms = mushroomPlatforms,
                    occupiedMushroomIds = occupiedMushrooms,
                    aspectRatio = aspectRatio,
                    random = random,
                    onLandedOnMushroom = onLandedOnMushroom,
                )
                continue
            }

            val canClimbMushrooms = allowMushroomClimbing && !frog.isAngry && !frog.isLeaving &&
                frog.variant == FrogVariant.GREEN_DEFAULT

            working[i] = if (frog.isHopping) {
                val nextProg = (frog.hopProgress + dt / frog.hopDurationSec.coerceAtLeast(0.18f)).coerceIn(0f, 1f)
                val airT = FrogCanvasController.airborneProgress(nextProg)
                val startY = frog.hopStartNormY ?: frog.hopStartLane.groundY
                val endY = frog.hopTargetNormY ?: frog.depthLane.groundY
                val baseY = startY + (endY - startY) * airT
                val arcLift = sin(airT * PI).toFloat() * frog.hopPeakHeight
                val nx = frog.hopStartX + (frog.hopTargetX - frog.hopStartX) * airT
                val ny = baseY - arcLift
                if (nextProg >= 1f) {
                    val landedMushId = frog.targetMushroomId
                    val landedMush = landedMushId?.let { platformById[it] }
                    if (landedMush != null && allowMushroomClimbing && !frog.isLeaving && !frog.isAngry) {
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
                            mushroomPerchRemainingSec = 3.0f + random.nextFloat() * 3.0f,
                            hopCooldownSec = 1.2f + random.nextFloat() * 1.4f,
                            subDepthOffsetY = 0f,
                        )
                    } else if (landedMushId != null) {
                        // Platform disappeared mid-flight or duel started: descend smoothly to safe grass
                        launchHopOffMushroomToGrass(
                            frog = frog.copy(
                                normX = nx,
                                normY = ny,
                                isHopping = false,
                                perchedMushroomId = null,
                                targetMushroomId = null,
                                hopStartNormY = null,
                                hopTargetNormY = null,
                            ),
                            stage = stage,
                            random = random,
                            otherFrogs = others,
                            cameraZoom = cameraZoom,
                            otherAnimals = otherAnimals,
                            aspectRatio = aspectRatio,
                        )
                    } else {
                        val isInitialEntranceLanding = frog.hopStartX < 0f || frog.hopStartX > 1f
                        val nextCooldown = when {
                            frog.isLeaving -> LEAVING_HOP_INTERVAL_SEC
                            frog.variant == FrogVariant.RED_MAD -> if (frog.isAngry) {
                                FrogVariantRules.RED_MAD_MINIGAME_HOP_INTERVAL_SEC
                            } else {
                                FrogVariantRules.RED_MAD_HOP_INTERVAL_SEC
                            }
                            frog.variant == FrogVariant.PURPLE_GIANT_TOAD -> if (frog.isToadRampaging) {
                                FrogVariantRules.PURPLE_RAMPAGE_HOP_INTERVAL_SEC
                            } else {
                                FrogVariantRules.PURPLE_CALM_HOP_INTERVAL_SEC
                            }
                            frog.chaseBugUid != null -> CHASE_HOP_INTERVAL_MIN_SEC +
                                random.nextFloat() * (CHASE_HOP_INTERVAL_MAX_SEC - CHASE_HOP_INTERVAL_MIN_SEC)
                            frog.isAngry -> ANGRY_HOP_INTERVAL_SEC
                            isInitialEntranceLanding -> frog.hopCooldownSec.coerceAtLeast(1.5f)
                            else -> nextCalmHopCooldown(others, random)
                        }
                        frog.copy(
                            normX = frog.hopTargetX,
                            normY = endY,
                            isHopping = false,
                            hopProgress = 1f,
                            hopStartLane = frog.depthLane,
                            perchedMushroomId = null,
                            targetMushroomId = null,
                            hopStartNormY = null,
                            hopTargetNormY = null,
                            hopCooldownSec = nextCooldown,
                        )
                    }
                } else {
                    frog.copy(
                        normX = nx,
                        normY = ny,
                        hopProgress = nextProg,
                    )
                }
            } else if (frog.perchedMushroomId != null) {
                val currentMush = platformById[frog.perchedMushroomId]
                val mustDescend = currentMush == null || !allowMushroomClimbing || frog.isAngry || frog.isLeaving
                if (mustDescend) {
                    launchHopOffMushroomToGrass(
                        frog = frog,
                        stage = stage,
                        random = random,
                        otherFrogs = others,
                        cameraZoom = cameraZoom,
                        otherAnimals = otherAnimals,
                        aspectRatio = aspectRatio,
                    )
                } else {
                    // Keep foot anchor synced to exact mushroom coordinates (including negative worldNormY in View 2)
                    val anchoredFrog = frog.copy(
                        normX = currentMush.worldNormX,
                        normY = currentMush.worldNormY,
                        subDepthOffsetY = 0f,
                    )
                    if (anchoredFrog.isPreparingAim || anchoredFrog.tongueProgress > 0f || anchoredFrog.targetBugUid != null) {
                        anchoredFrog
                    } else if (anchoredFrog.chaseBugUid != null && anchoredFrog.chaseTargetX != null && anchoredFrog.chaseTargetY != null) {
                        val cx = anchoredFrog.chaseTargetX
                        val cy = anchoredFrog.chaseTargetY
                        val facePrey = if (abs(cx - anchoredFrog.normX) > 0.004f) cx >= anchoredFrog.normX else anchoredFrog.facingRight
                        if (isWithinTongueReach(anchoredFrog.normX, anchoredFrog.normY, cx, cy, aspectRatio)) {
                            anchoredFrog.copy(facingRight = facePrey)
                        } else {
                            val nextCd = anchoredFrog.hopCooldownSec - dt
                            if (nextCd <= 0f) {
                                val betterAdj = pickAdjacentMushroom(
                                    current = currentMush,
                                    platforms = mushroomPlatforms,
                                    occupiedIds = occupiedMushrooms,
                                    preferNearTarget = cx to cy,
                                    random = random,
                                    aspectRatio = aspectRatio,
                                )
                                val currentDist = isotropicDistanceH(anchoredFrog.normX, anchoredFrog.normY, cx, cy, aspectRatio)
                                if (betterAdj != null &&
                                    isotropicDistanceH(betterAdj.worldNormX, betterAdj.worldNormY, cx, cy, aspectRatio) + 0.04f < currentDist
                                ) {
                                    launchHopToMushroom(anchoredFrog, betterAdj, aspectRatio)
                                } else if (cy > currentMush.worldNormY + 0.14f) {
                                    launchHopOffMushroomToGrass(
                                        frog = anchoredFrog,
                                        stage = stage,
                                        random = random,
                                        otherFrogs = others,
                                        cameraZoom = cameraZoom,
                                        otherAnimals = otherAnimals,
                                        aspectRatio = aspectRatio,
                                    )
                                } else {
                                    anchoredFrog.copy(facingRight = facePrey, hopCooldownSec = 0.45f)
                                }
                            } else {
                                anchoredFrog.copy(facingRight = facePrey, hopCooldownSec = nextCd)
                            }
                        }
                    } else {
                        val remPerch = anchoredFrog.mushroomPerchRemainingSec - dt
                        if (remPerch <= 0f) {
                            val adjacentMush = pickAdjacentMushroom(
                                current = currentMush,
                                platforms = mushroomPlatforms,
                                occupiedIds = occupiedMushrooms,
                                preferNearTarget = pickHighBugNearMushrooms(activeBugs, mushroomPlatforms, occupiedMushrooms, aspectRatio),
                                random = random,
                                aspectRatio = aspectRatio,
                            )
                            val hopToNextMush = adjacentMush != null && random.nextFloat() < 0.52f
                            if (hopToNextMush && adjacentMush != null) {
                                launchHopToMushroom(anchoredFrog, adjacentMush, aspectRatio)
                            } else {
                                launchHopOffMushroomToGrass(
                                    frog = anchoredFrog,
                                    stage = stage,
                                    random = random,
                                    otherFrogs = others,
                                    cameraZoom = cameraZoom,
                                    otherAnimals = otherAnimals,
                                    aspectRatio = aspectRatio,
                                )
                            }
                        } else {
                            anchoredFrog.copy(mushroomPerchRemainingSec = remPerch)
                        }
                    }
                }
            } else if (frog.isLeaving) {
                val nextCd = frog.hopCooldownSec - dt
                if (nextCd <= 0f) {
                    launchLeavingHop(frog, random, aspectRatio)
                } else {
                    frog.copy(hopCooldownSec = nextCd)
                }
            } else if (frog.chaseBugUid != null && frog.chaseTargetX != null && frog.chaseTargetY != null) {
                val chaseX = frog.chaseTargetX
                val chaseY = frog.chaseTargetY
                val facePrey = if (abs(chaseX - frog.normX) > 0.004f) chaseX >= frog.normX else frog.facingRight
                val frogReachH = FrogVariantRules.maxTongueReachH(frog.variant)
                if (frog.tongueProgress > 0f || frog.targetBugUid != null ||
                    isWithinTongueReach(frog.normX, frog.normY, chaseX, chaseY, aspectRatio, frogReachH)
                ) {
                    frog.copy(facingRight = facePrey)
                } else {
                    val nextCd = frog.hopCooldownSec - dt
                    if (nextCd <= 0f) {
                        val climbTarget = if (canClimbMushrooms && chaseY < 0.50f) {
                            pickMushroomTargetFromGrass(
                                frog = frog,
                                platforms = mushroomPlatforms,
                                occupiedIds = occupiedMushrooms,
                                activeBugs = activeBugs,
                                preferBugPos = chaseX to chaseY,
                                random = random,
                                aspectRatio = aspectRatio,
                            )
                        } else {
                            null
                        }
                        if (climbTarget != null) {
                            launchHopToMushroom(frog.copy(facingRight = facePrey), climbTarget, aspectRatio)
                        } else {
                            val rangeForFrog = if (frog.isAngry) angryAllowedXRange else null
                            launchChaseHop(
                                frog = frog.copy(facingRight = facePrey),
                                targetBugX = chaseX,
                                targetBugY = chaseY,
                                stage = stage,
                                random = random,
                                otherFrogs = others,
                                cameraZoom = cameraZoom,
                                allowedXRange = rangeForFrog,
                                otherAnimals = otherAnimals,
                                aspectRatio = aspectRatio,
                            )
                        }
                    } else {
                        frog.copy(hopCooldownSec = nextCd, facingRight = facePrey)
                    }
                }
            } else {
                // Hold still while preparing aim (1s pre-aim pause), actively aiming at a bug, or extending tongue
                if (frog.isPreparingAim || frog.tongueProgress > 0f || frog.targetBugUid != null) {
                    frog
                } else {
                    val nextCd = frog.hopCooldownSec - dt
                    if (nextCd <= 0f) {
                        val mushroomTarget = if (canClimbMushrooms) {
                            pickMushroomTargetFromGrass(
                                frog = frog,
                                platforms = mushroomPlatforms,
                                occupiedIds = occupiedMushrooms,
                                activeBugs = activeBugs,
                                preferBugPos = null,
                                random = random,
                                aspectRatio = aspectRatio,
                            )
                        } else {
                            null
                        }
                        if (mushroomTarget != null) {
                            launchHopToMushroom(frog, mushroomTarget, aspectRatio)
                        } else {
                            val rangeForFrog = if (frog.isAngry) angryAllowedXRange else null
                            launchRandomHop(
                                frog = frog,
                                stage = stage,
                                random = random,
                                otherFrogs = others,
                                cameraZoom = cameraZoom,
                                allowedXRange = rangeForFrog,
                                otherAnimals = otherAnimals,
                                aspectRatio = aspectRatio,
                            )
                        }
                    } else {
                        frog.copy(hopCooldownSec = nextCd)
                    }
                }
            }
        }

        // Remove frogs that have finished hopping completely off-screen
        return working.filterNot { frog ->
            frog.isLeaving && !frog.isHopping &&
                (frog.normX <= EXIT_OFFSCREEN_LEFT_X || frog.normX >= EXIT_OFFSCREEN_RIGHT_X)
        }
    }

    /** Launches a clean parabolic arc hop onto a trunk mushroom platform (supports View 2 negative worldNormY). */
    fun launchHopToMushroom(
        frog: ActiveFrog,
        platform: TreeMushroomPlatform,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val distH = isotropicDistanceH(frog.normX, frog.normY, platform.worldNormX, platform.worldNormY, aspectRatio)
        val verticalRise = (frog.normY - platform.worldNormY).coerceAtLeast(0f)
        val arcPeak = (0.095f + verticalRise * 0.24f + distH * 0.08f).coerceIn(0.095f, 0.22f)
        val duration = (FrogCanvasController.LARGE_HOP_DURATION_SEC * (0.94f + distH * 0.22f)).coerceIn(0.62f, 0.86f)
        return frog.copy(
            hopStartLane = if (frog.perchedMushroomId != null) DepthLane.TREE_LEVEL else frog.depthLane,
            depthLane = DepthLane.TREE_LEVEL,
            hopStartX = frog.normX,
            hopTargetX = platform.worldNormX,
            hopStartNormY = frog.normY,
            hopTargetNormY = platform.worldNormY,
            perchedMushroomId = null,
            targetMushroomId = platform.id,
            hopProgress = 0f,
            hopDurationSec = duration,
            hopPeakHeight = arcPeak,
            isHopping = true,
            subDepthOffsetY = 0f,
            facingRight = if (abs(platform.worldNormX - frog.normX) > 0.004f) {
                platform.worldNormX >= frog.normX
            } else {
                platform.side > 0
            },
        )
    }

    /** Launches a smooth parabolic descent hop from a mushroom shelf back onto a safe open grass lane. */
    fun launchHopOffMushroomToGrass(
        frog: ActiveFrog,
        stage: TreeStage,
        random: Random = Random,
        otherFrogs: List<ActiveFrog> = emptyList(),
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val preferredLanes = if (random.nextBoolean()) {
            listOf(DepthLane.TREE_LEVEL, DepthLane.FOREGROUND)
        } else {
            listOf(DepthLane.FOREGROUND, DepthLane.TREE_LEVEL)
        }
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val sideSign = if (frog.normX >= TreeGeometryHelper.TREE_CENTER_X) 1f else -1f
        var bestLane = DepthLane.FOREGROUND
        var bestX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * (0.18f / safeAspect))
            .safeCoerceIn(minFrogX(bestLane), maxFrogX(bestLane))

        outer@ for (lane in preferredLanes) {
            val lMin = minFrogX(lane)
            val lMax = maxFrogX(lane)
            val candidates = listOf(
                (frog.normX + sideSign * (0.12f / safeAspect)).safeCoerceIn(lMin, lMax),
                (frog.normX + sideSign * (0.20f / safeAspect)).safeCoerceIn(lMin, lMax),
                (TreeGeometryHelper.TREE_CENTER_X + sideSign * (0.22f / safeAspect)).safeCoerceIn(lMin, lMax),
                (TreeGeometryHelper.TREE_CENTER_X - sideSign * (0.22f / safeAspect)).safeCoerceIn(lMin, lMax),
            )
            val frogHalf = MeadowAnimalSeparator.halfWidthForFrog(lane, frog.isLarge, safeAspect)
            for (cx in candidates) {
                if (MeadowLanePlacer.isOccludedByTree(cx, lane, stage, cameraZoom, safeAspect)) continue
                if (!conflictsWithOtherFrog(cx, lane, otherFrogs, safeAspect) &&
                    !conflictsWithOtherAnimal(cx, lane, frogHalf, otherAnimals)
                ) {
                    bestLane = lane
                    bestX = cx
                    break@outer
                }
            }
        }

        val endY = bestLane.groundY
        val dropDist = (endY - frog.normY).coerceAtLeast(0.08f)
        val arcPeak = (0.085f + dropDist * 0.14f).coerceIn(0.085f, 0.18f)
        val duration = (FrogCanvasController.LARGE_HOP_DURATION_SEC * (0.95f + dropDist * 0.25f)).coerceIn(0.64f, 0.90f)
        return frog.copy(
            hopStartLane = DepthLane.TREE_LEVEL,
            depthLane = bestLane,
            hopStartX = frog.normX,
            hopTargetX = bestX,
            hopStartNormY = frog.normY,
            hopTargetNormY = endY,
            perchedMushroomId = null,
            targetMushroomId = null,
            mushroomPerchRemainingSec = 0f,
            hopProgress = 0f,
            hopDurationSec = duration,
            hopPeakHeight = arcPeak,
            isHopping = true,
            subDepthOffsetY = 0f,
            facingRight = if (abs(bestX - frog.normX) > 0.004f) bestX >= frog.normX else frog.facingRight,
        )
    }

    private fun pickHighBugNearMushrooms(
        activeBugs: List<ActiveBug>,
        platforms: List<TreeMushroomPlatform>,
        occupiedIds: Set<String>,
        aspectRatio: Float,
    ): Pair<Float, Float>? {
        val openPlatforms = platforms.filter { it.id !in occupiedIds }
        if (openPlatforms.isEmpty() || activeBugs.isEmpty()) return null
        val targetBug = activeBugs.firstOrNull { bug ->
            bug.isWaveBug &&
                bug.species != SpeciesId.HONEY_BEE &&
                !bug.isFakeDecoyBee &&
                !bug.onTreeTrunk &&
                !bug.isPerchedOnTree &&
                bug.lockedByFrogUid == null &&
                openPlatforms.any { m ->
                    isotropicDistanceH(m.worldNormX, m.worldNormY, bug.normX, bug.normY, aspectRatio) <= MAX_TONGUE_REACH_H
                }
        } ?: return null
        return targetBug.normX to targetBug.normY
    }

    private fun pickMushroomTargetFromGrass(
        frog: ActiveFrog,
        platforms: List<TreeMushroomPlatform>,
        occupiedIds: Set<String>,
        activeBugs: List<ActiveBug>,
        preferBugPos: Pair<Float, Float>?,
        random: Random,
        aspectRatio: Float,
    ): TreeMushroomPlatform? {
        val maxStartTier = if (frog.isLarge) 1 else 0
        val reachable = platforms.filter { m ->
            m.id !in occupiedIds &&
                m.tierIndex <= maxStartTier &&
                isotropicDistanceH(frog.normX, frog.normY, m.worldNormX, m.worldNormY, aspectRatio) <= 0.56f
        }
        if (reachable.isEmpty()) return null

        // Strong incentive if a catchable bug hovers near an open lower mushroom
        val prey = preferBugPos ?: pickHighBugNearMushrooms(activeBugs, reachable, emptySet(), aspectRatio)
        if (prey != null) {
            val bestForBug = reachable.minByOrNull { m ->
                isotropicDistanceH(m.worldNormX, m.worldNormY, prey.first, prey.second, aspectRatio)
            }
            if (bestForBug != null &&
                isotropicDistanceH(bestForBug.worldNormX, bestForBug.worldNormY, prey.first, prey.second, aspectRatio) <= MAX_TONGUE_REACH_H + 0.08f
            ) {
                if (preferBugPos != null || random.nextFloat() < 0.65f) {
                    return bestForBug
                }
            }
        }

        // Occasional spontaneous playful climb onto the lowest open mushroom (~34%)
        return if (preferBugPos == null && random.nextFloat() < 0.34f) {
            reachable.minByOrNull { it.tierIndex }
        } else {
            null
        }
    }

    private fun pickAdjacentMushroom(
        current: TreeMushroomPlatform,
        platforms: List<TreeMushroomPlatform>,
        occupiedIds: Set<String>,
        preferNearTarget: Pair<Float, Float>?,
        random: Random,
        aspectRatio: Float,
    ): TreeMushroomPlatform? {
        val adjacent = platforms.filter { m ->
            m.id != current.id &&
                m.id !in occupiedIds &&
                abs(m.tierIndex - current.tierIndex) == 1
        }
        if (adjacent.isEmpty()) return null
        if (preferNearTarget != null) {
            return adjacent.minByOrNull { m ->
                isotropicDistanceH(m.worldNormX, m.worldNormY, preferNearTarget.first, preferNearTarget.second, aspectRatio)
            }
        }
        // Favor climbing upward slightly so frogs explore into View 2 organically
        val upper = adjacent.firstOrNull { it.tierIndex > current.tierIndex }
        val lower = adjacent.firstOrNull { it.tierIndex < current.tierIndex }
        return when {
            upper != null && lower != null -> if (random.nextFloat() < 0.62f) upper else lower
            upper != null -> upper
            else -> lower
        }
    }

    /**
     * Computes the next ~10s calm hop cooldown while ensuring the two calm frogs stay out of phase
     * by at least [CALM_STAGGER_MIN_GAP_SEC] so their hopping cycles never synchronize.
     */
    internal fun nextCalmHopCooldown(
        otherFrogs: List<ActiveFrog>,
        random: Random,
    ): Float {
        val base = CALM_HOP_INTERVAL_SEC + (random.nextFloat() - 0.5f) * 0.8f // 9.6s..10.4s
        val otherCalm = otherFrogs.firstOrNull { !it.isAngry && !it.isLeaving } ?: return base
        val otherRemaining = if (otherCalm.isHopping) {
            CALM_HOP_INTERVAL_SEC
        } else {
            otherCalm.hopCooldownSec.coerceAtLeast(0f)
        }
        if (abs(base - otherRemaining) >= CALM_STAGGER_MIN_GAP_SEC) {
            return base
        }
        return if (otherRemaining >= 9.5f) {
            (otherRemaining - 4.5f).coerceAtLeast(5.5f)
        } else {
            (otherRemaining + 4.5f).coerceAtMost(14.5f)
        }
    }

    /**
     * Launches one continuous hop toward the nearest screen edge so a post-minigame frog
     * hops smoothly step-by-step out of the viewport.
     */
    internal fun launchLeavingHop(
        frog: ActiveFrog,
        random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val hopSize = if (frog.isLarge && random.nextFloat() < 0.72f) {
            FrogHopSize.LARGE
        } else {
            FrogHopSize.SMALL
        }
        val stepDist = stepDistanceForLane(frog.depthLane, hopSize, aspectRatio)
        val dir = if (frog.leaveTowardRight) 1f else -1f
        val targetX = frog.normX + dir * stepDist
        return frog.copy(
            hopStartLane = frog.depthLane,
            hopStartX = frog.normX,
            hopTargetX = targetX,
            hopProgress = 0f,
            hopDurationSec = hopDurationFor(frog.depthLane, frog.depthLane, hopSize, isLeaving = true),
            hopPeakHeight = hopPeakFor(frog.depthLane, hopSize),
            isHopping = true,
            hopCooldownSec = LEAVING_HOP_INTERVAL_SEC,
            facingRight = frog.leaveTowardRight,
        )
    }

    /**
     * Launches a genuine smooth parabolic hop so a veteran stationary frog vacates a crowded
     * depth lane onto an open `(targetLane, targetX)` slot without teleporting.
     */
    fun launchEvadeLaneHop(
        frog: ActiveFrog,
        targetLane: DepthLane,
        targetX: Float,
    ): ActiveFrog {
        val currentLane = frog.depthLane
        val layerDelta = abs(targetLane.zTier - currentLane.zTier)
        val hopSize = if (frog.isLarge && layerDelta >= 2) FrogHopSize.LARGE else FrogHopSize.SMALL
        return frog.copy(
            hopStartLane = currentLane,
            depthLane = targetLane,
            hopStartX = frog.normX,
            hopTargetX = targetX,
            hopProgress = 0f,
            hopDurationSec = hopDurationFor(currentLane, targetLane, hopSize),
            hopPeakHeight = hopPeakFor(targetLane, hopSize),
            isHopping = true,
            subDepthOffsetY = 0f,
            facingRight = if (abs(targetX - frog.normX) > 0.005f) targetX > frog.normX else frog.facingRight,
        )
    }

    /**
     * Launches one directed hop toward out-of-reach prey `(targetBugX, targetBugY)` using the
     * standard main-meadow frog step size & arc height while staying strictly inside safe HUD bounds.
     */
    fun launchChaseHop(
        frog: ActiveFrog,
        targetBugX: Float,
        targetBugY: Float,
        stage: TreeStage,
        random: Random = Random,
        otherFrogs: List<ActiveFrog> = emptyList(),
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        allowedXRange: ClosedFloatingPointRange<Float>? = null,
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val currentLane = frog.depthLane
        val hopSize = if (frog.isLarge) FrogHopSize.LARGE else FrogHopSize.SMALL
        val idealLane = DepthLane.entries.minByOrNull { abs(it.groundY - targetBugY) } ?: DepthLane.FAR_BACK
        val maxLayerDelta = hopSize.smallStepMultiplier

        val stepLane = when {
            idealLane.zTier < currentLane.zTier ->
                DepthLane.entries.firstOrNull { it.zTier == maxOf(idealLane.zTier, currentLane.zTier - maxLayerDelta) }
                    ?: currentLane
            idealLane.zTier > currentLane.zTier ->
                DepthLane.entries.firstOrNull { it.zTier == minOf(idealLane.zTier, currentLane.zTier + maxLayerDelta) }
                    ?: currentLane
            else -> currentLane
        }

        val candidateLanes = listOf(stepLane, currentLane)
            .plus(DepthLane.entries.filter { it != stepLane && it != currentLane && abs(it.zTier - currentLane.zTier) <= 1 })
            .distinct()

        val frogHalf = MeadowAnimalSeparator.halfWidthForFrog(currentLane, frog.isLarge, aspectRatio, frog.variant)
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        var bestLane = currentLane
        var bestX = frog.normX.safeCoerceIn(
            maxOf(minFrogX(currentLane), allowedXRange?.start ?: 0f),
            minOf(maxFrogX(currentLane), allowedXRange?.endInclusive ?: 1f),
        )
        var bestDistScore = Float.MAX_VALUE

        for ((laneIdx, lane) in candidateLanes.withIndex()) {
            val minX = maxOf(minFrogX(lane), allowedXRange?.start ?: 0f)
            val maxX = minOf(maxFrogX(lane), allowedXRange?.endInclusive ?: 1f)
            val laneStep = stepDistanceForLane(lane, hopSize, safeAspect)
            val dxLimit = if (lane != currentLane) laneStep * 0.78f else laneStep
            val dxToBug = targetBugX - frog.normX
            val steppedX = (frog.normX + dxToBug.safeCoerceIn(-dxLimit, dxLimit)).safeCoerceIn(minX, maxX)
            val candidateXs = listOf(
                steppedX,
                (frog.normX + dxToBug.safeCoerceIn(-dxLimit * 0.65f, dxLimit * 0.65f)).safeCoerceIn(minX, maxX),
                (TreeGeometryHelper.TREE_CENTER_X - 0.14f / safeAspect).safeCoerceIn(minX, maxX),
                (TreeGeometryHelper.TREE_CENTER_X + 0.14f / safeAspect).safeCoerceIn(minX, maxX),
            ).distinct()

            for (cx in candidateXs) {
                if (MeadowLanePlacer.isOccludedByTree(cx, lane, stage, cameraZoom, safeAspect)) continue
                val frogConflict = conflictsWithOtherFrog(cx, lane, otherFrogs, safeAspect)
                val animalConflict = conflictsWithOtherAnimal(cx, lane, frogHalf, otherAnimals)
                val distAfter = isotropicDistanceH(cx, lane.groundY, targetBugX, targetBugY, safeAspect)
                val penalty = (if (frogConflict) 1.5f else 0f) +
                    (if (animalConflict) 0.45f else 0f) +
                    laneIdx * 0.04f
                val totalScore = distAfter + penalty
                if (totalScore < bestDistScore) {
                    bestDistScore = totalScore
                    bestLane = lane
                    bestX = cx
                }
            }
        }

        val resolvedSize = if (bestLane != currentLane && abs(bestLane.zTier - currentLane.zTier) >= 2 && frog.isLarge) {
            FrogHopSize.LARGE
        } else {
            hopSize
        }
        val nextFacing = if (abs(targetBugX - frog.normX) > 0.004f) {
            targetBugX >= frog.normX
        } else {
            frog.facingRight
        }
        val pauseAfter = CHASE_HOP_INTERVAL_MIN_SEC +
            random.nextFloat() * (CHASE_HOP_INTERVAL_MAX_SEC - CHASE_HOP_INTERVAL_MIN_SEC)
        val chaseHopDuration = when (frog.variant) {
            FrogVariant.RED_MAD -> if (frog.isAngry) 0.38f else 0.46f
            else -> hopDurationFor(currentLane, bestLane, resolvedSize)
        }
        return frog.copy(
            hopStartLane = currentLane,
            depthLane = bestLane,
            hopStartX = frog.normX,
            hopTargetX = bestX,
            hopProgress = 0f,
            hopDurationSec = chaseHopDuration,
            hopPeakHeight = hopPeakFor(bestLane, resolvedSize),
            isHopping = true,
            hopCooldownSec = pauseAfter,
            subDepthOffsetY = 0f,
            facingRight = nextFacing,
        )
    }

    fun launchRandomHop(
        frog: ActiveFrog,
        stage: TreeStage,
        random: Random,
        otherFrogs: List<ActiveFrog> = emptyList(),
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        allowedXRange: ClosedFloatingPointRange<Float>? = null,
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveFrog {
        val currentLane = frog.depthLane
        // Small frog only hops small steps; large frog can hop either small or large steps
        val desiredHopSize = if (frog.isLarge && random.nextBoolean()) {
            FrogHopSize.LARGE
        } else {
            FrogHopSize.SMALL
        }

        // Small hop shifts at most 1 adjacent layer; large hop can shift up to 2 layers
        val maxLayerDelta = desiredHopSize.smallStepMultiplier
        val reachableOtherLanes = DepthLane.entries.filter {
            it != currentLane && abs(it.zTier - currentLane.zTier) <= maxLayerDelta
        }

        // Smart Target Selection: prioritize less-crowded lanes first so frogs naturally spread out
        // before launching instead of landing on top of resting/busy animals.
        fun crowdCount(lane: DepthLane): Int {
            val frogCount = otherFrogs.count { !it.isLeaving && !it.isDragging && it.depthLane == lane }
            val otherCount = otherAnimals.count { it.lane == lane }
            return frogCount + otherCount
        }
        val currentCrowd = crowdCount(currentLane)
        val preferLayerChange = reachableOtherLanes.isNotEmpty() && (
            currentCrowd > 0 || random.nextFloat() < 0.55f
            )
        val orderedOthers = reachableOtherLanes
            .shuffled(random)
            .sortedBy { crowdCount(it) }
        val candidateLanes = if (preferLayerChange) {
            orderedOthers + currentLane
        } else {
            listOf(currentLane) + orderedOthers
        }

        val frogHalfWidth = MeadowAnimalSeparator.halfWidthForFrog(currentLane, frog.isLarge, aspectRatio, frog.variant)
        val sizeHalfScale = if (frog.variant == FrogVariant.PURPLE_GIANT_TOAD) {
            FrogVariantRules.PURPLE_TOAD_HALF_WIDTH_MULTIPLIER
        } else {
            1f
        }
        val baseHalfWidth = ((if (frog.isLarge) 0.100f else 0.078f) * sizeHalfScale) / aspectRatio.coerceIn(1.2f, 2.5f)
        for (targetLane in candidateLanes) {
            val minX = maxOf(minFrogX(targetLane), allowedXRange?.start ?: 0f)
            val maxX = minOf(maxFrogX(targetLane), allowedXRange?.endInclusive ?: 1f)
            val preferRight = when {
                frog.normX <= minX + 0.07f -> true
                frog.normX >= maxX - 0.07f -> false
                frog.variant == FrogVariant.RED_MAD -> if (random.nextFloat() < 0.72f) frog.facingRight else !frog.facingRight
                frog.variant == FrogVariant.PURPLE_GIANT_TOAD && frog.isToadRampaging ->
                    if (random.nextFloat() < 0.65f) frog.facingRight else !frog.facingRight
                else -> random.nextBoolean()
            }
            val isLayerChange = targetLane != currentLane
            val picked = pickNonOverlappingTargetX(
                startX = frog.normX,
                targetLane = targetLane,
                desiredHopSize = if (frog.variant == FrogVariant.PURPLE_GIANT_TOAD && frog.isToadRampaging) {
                    FrogHopSize.LARGE
                } else {
                    desiredHopSize
                },
                preferRight = preferRight,
                isLayerChange = isLayerChange,
                stage = stage,
                otherFrogs = otherFrogs,
                otherAnimals = otherAnimals,
                frogBaseHalfWidth = baseHalfWidth,
                random = random,
                cameraZoom = cameraZoom,
                allowedXRange = allowedXRange,
                aspectRatio = aspectRatio,
            )
            if (picked != null) {
                val (resolvedSize, targetX) = picked
                val wasOnMushroom = frog.perchedMushroomId != null
                val resolvedDuration = when (frog.variant) {
                    FrogVariant.RED_MAD -> if (frog.isAngry) 0.38f else 0.46f
                    FrogVariant.PURPLE_GIANT_TOAD -> if (frog.isToadRampaging) 0.56f else hopDurationFor(currentLane, targetLane, resolvedSize)
                    else -> hopDurationFor(currentLane, targetLane, resolvedSize)
                }
                return frog.copy(
                    hopStartLane = if (wasOnMushroom) DepthLane.TREE_LEVEL else currentLane,
                    depthLane = targetLane,
                    hopStartX = frog.normX,
                    hopTargetX = targetX,
                    hopStartNormY = if (wasOnMushroom) frog.normY else null,
                    hopTargetNormY = if (wasOnMushroom) targetLane.groundY else null,
                    perchedMushroomId = null,
                    targetMushroomId = null,
                    mushroomPerchRemainingSec = 0f,
                    hopProgress = 0f,
                    hopDurationSec = resolvedDuration,
                    hopPeakHeight = hopPeakFor(targetLane, resolvedSize),
                    isHopping = true,
                    subDepthOffsetY = 0f,
                    facingRight = if (abs(targetX - frog.normX) > 0.005f) targetX > frog.normX else frog.facingRight,
                )
            }
        }

        // Guaranteed non-overlapping fallback: jump to a different reachable layer at current X (or small step away)
        val nonConflictingLane = candidateLanes.firstOrNull { lane ->
            val lMin = maxOf(minFrogX(lane), allowedXRange?.start ?: 0f)
            val lMax = minOf(maxFrogX(lane), allowedXRange?.endInclusive ?: 1f)
            val clampedX = frog.normX.safeCoerceIn(lMin, lMax)
            !conflictsWithOtherFrog(clampedX, lane, otherFrogs, aspectRatio) &&
                !conflictsWithOtherAnimal(clampedX, lane, frogHalfWidth, otherAnimals)
        } ?: candidateLanes.firstOrNull { lane ->
            val lMin = maxOf(minFrogX(lane), allowedXRange?.start ?: 0f)
            val lMax = minOf(maxFrogX(lane), allowedXRange?.endInclusive ?: 1f)
            val clampedX = frog.normX.safeCoerceIn(lMin, lMax)
            !conflictsWithOtherFrog(clampedX, lane, otherFrogs, aspectRatio)
        } ?: currentLane
        val minX = maxOf(minFrogX(nonConflictingLane), allowedXRange?.start ?: 0f)
        val maxX = minOf(maxFrogX(nonConflictingLane), allowedXRange?.endInclusive ?: 1f)
        val smallStep = smallStepForLane(nonConflictingLane, aspectRatio)
        val roomRight = maxX - frog.normX
        val roomLeft = frog.normX - minX
        val dir = if (roomRight >= roomLeft) 1f else -1f
        val fallbackX = if (nonConflictingLane != currentLane) {
            frog.normX.safeCoerceIn(minX, maxX)
        } else {
            (frog.normX + dir * smallStep).safeCoerceIn(minX, maxX)
        }
        return frog.copy(
            hopStartLane = currentLane,
            depthLane = nonConflictingLane,
            hopStartX = frog.normX,
            hopTargetX = fallbackX,
            hopProgress = 0f,
            hopDurationSec = hopDurationFor(currentLane, nonConflictingLane, FrogHopSize.SMALL),
            hopPeakHeight = hopPeakFor(nonConflictingLane, FrogHopSize.SMALL),
            isHopping = true,
            facingRight = if (abs(fallbackX - frog.normX) > 0.005f) fallbackX > frog.normX else frog.facingRight,
        )
    }

    private fun conflictsWithOtherFrog(
        candidateX: Float,
        candidateLane: DepthLane,
        otherFrogs: List<ActiveFrog>,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Boolean {
        val minSep = minSameLayerFrogSepX(aspectRatio)
        return otherFrogs.any { other ->
            if (other.isLeaving || other.isDragging) return@any false
            if (other.variant == FrogVariant.YELLOW_TREE && other.yellowTreePhase != YellowTreeFrogPhase.NONE) {
                return@any false
            }
            val otherTargetX = if (other.isHopping) other.hopTargetX else other.normX
            val sameDestLaneConflict = other.depthLane == candidateLane &&
                abs(candidateX - otherTargetX) < minSep
            val sameStartLaneConflict = other.isHopping &&
                other.hopStartLane == candidateLane &&
                abs(candidateX - other.hopStartX) < minSep * 0.65f
            sameDestLaneConflict || sameStartLaneConflict
        }
    }

    private fun conflictsWithOtherAnimal(
        candidateX: Float,
        candidateLane: DepthLane,
        frogHalfWidth: Float,
        otherAnimals: List<AnimalOccupancy>,
    ): Boolean {
        if (otherAnimals.isEmpty()) return false
        return otherAnimals.any { occ ->
            occ.lane == candidateLane &&
                abs(candidateX - occ.normX) < (frogHalfWidth + occ.halfWidth) * 0.96f
        }
    }

    private fun pickNonOverlappingTargetX(
        startX: Float,
        targetLane: DepthLane,
        desiredHopSize: FrogHopSize,
        preferRight: Boolean,
        isLayerChange: Boolean,
        stage: TreeStage,
        otherFrogs: List<ActiveFrog>,
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        frogBaseHalfWidth: Float = 0.044f,
        random: Random,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        allowedXRange: ClosedFloatingPointRange<Float>? = null,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<FrogHopSize, Float>? {
        val minX = maxOf(minFrogX(targetLane), allowedXRange?.start ?: 0f)
        val maxX = minOf(maxFrogX(targetLane), allowedXRange?.endInclusive ?: 1f)
        val frogHalf = frogBaseHalfWidth * targetLane.depthScale
        val sizesToTry = if (desiredHopSize == FrogHopSize.LARGE) {
            listOf(FrogHopSize.LARGE, FrogHopSize.SMALL)
        } else {
            listOf(FrogHopSize.SMALL)
        }
        val directions = if (preferRight) listOf(1f, -1f) else listOf(-1f, 1f)

        for (size in sizesToTry) {
            val fullStep = stepDistanceForLane(targetLane, size, aspectRatio)
            val dxMag = if (isLayerChange) {
                // When hopping across layers, travel diagonally within [0.35..0.75] of the layer's step distance
                fullStep * (0.35f + random.nextFloat() * 0.40f)
            } else {
                // When hopping sideways on the same layer, travel the exact layer step distance
                fullStep
            }
            for (dir in directions) {
                val candidate = startX + dir * dxMag
                if (candidate in minX..maxX &&
                    !MeadowLanePlacer.isOccludedByTree(candidate, targetLane, stage, cameraZoom, aspectRatio) &&
                    !conflictsWithOtherFrog(candidate, targetLane, otherFrogs, aspectRatio) &&
                    !conflictsWithOtherAnimal(candidate, targetLane, frogHalf, otherAnimals)
                ) {
                    return size to candidate
                }
            }
        }

        // If hopping directly across layers without horizontal shift is clear and doesn't overlap, allow straight hop
        if (isLayerChange) {
            val straightX = startX.safeCoerceIn(minX, maxX)
            if (!MeadowLanePlacer.isOccludedByTree(straightX, targetLane, stage, cameraZoom, aspectRatio) &&
                !conflictsWithOtherFrog(straightX, targetLane, otherFrogs, aspectRatio) &&
                !conflictsWithOtherAnimal(straightX, targetLane, frogHalf, otherAnimals)
            ) {
                return desiredHopSize to straightX
            }
        }

        return null
    }

    /**
     * Returns which ground DepthLane the frog is physically touching right now,
     * or null when jumping high mid-air between two distinct layers.
     */
    fun activeCollisionLane(frog: ActiveFrog): DepthLane? {
        if (!frog.isHopping) return frog.depthLane
        if (frog.hopStartLane == frog.depthLane) return frog.depthLane
        return when {
            frog.hopProgress < FrogCanvasController.TAKEOFF_PROGRESS -> frog.hopStartLane
            frog.hopProgress >= FrogCanvasController.TOUCHDOWN_PROGRESS -> frog.depthLane
            else -> null
        }
    }

    /**
     * Horizontal band around an item's center where a frog landing/jumping directly into the middle
     * of a non-number letter produces a short horizontal slide (`vy = 0`) instead of bouncing upward.
     */
    const val CENTER_HIT_HALF_BAND: Float = 0.014f

    /** Option B smooth soft-push tuning exclusively for Number tokens on meadow grass. */
    const val NUMBER_SOFT_NUDGE_SPEED: Float = 0.145f
    const val NUMBER_MAX_SLIDE_SPEED: Float = 0.165f
    const val NUMBER_SAME_FROG_COOLDOWN_MS: Long = 1_100L
    const val NUMBER_ANY_FROG_COOLDOWN_MS: Long = 450L
    const val NUMBER_BOUNDARY_PIN_EPS: Float = 0.014f

    fun resolveSameLayerCollisions(
        frogs: List<ActiveFrog>,
        tokens: List<DroppedToken>,
        seeds: List<DroppedSeed>,
        bags: List<NumberBagItem>,
        nowMs: Long,
        random: Random = Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): FrogCollisionResult {
        if (frogs.isEmpty()) return FrogCollisionResult(tokens, seeds, bags, hadCollision = false)

        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val colliders = frogs.mapNotNull { frog ->
            if (frog.isDragging) return@mapNotNull null
            if (frog.variant == FrogVariant.YELLOW_TREE && !frog.isLeaving &&
                frog.yellowTreePhase != YellowTreeFrogPhase.NONE
            ) {
                return@mapNotNull null
            }
            val lane = activeCollisionLane(frog) ?: return@mapNotNull null
            val mult = if (frog.variant == FrogVariant.PURPLE_GIANT_TOAD) 1.40f else 1f
            Triple(frog, lane, ((if (frog.isLarge) 0.105f else 0.088f) * mult) / safeAspect)
        }
        if (colliders.isEmpty()) return FrogCollisionResult(tokens, seeds, bags, hadCollision = false)

        var anyCollision = false

        val nextTokens = tokens.map { token ->
            if (token.isBusyInMotion) {
                return@map token
            }

            if (token.isNumber) {
                // Option B (Numbers only): only actively moving/hopping frogs apply a gentle horizontal nudge.
                // Stationary resting wild/tamed/bubble frogs never disturb or bounce resting numbers.
                if (nowMs - token.lastFrogBumpMs < NUMBER_ANY_FROG_COOLDOWN_MS) {
                    return@map token
                }
                val hit = colliders.firstOrNull { (frog, lane, hitRadiusX) ->
                    frog.isHopping &&
                        frog.hopProgress >= FrogCanvasController.TAKEOFF_PROGRESS &&
                        token.depthLane == lane &&
                        !(token.lastFrogBumpUid == frog.uid && nowMs - token.lastFrogBumpMs < NUMBER_SAME_FROG_COOLDOWN_MS) &&
                        abs(token.normX - frog.normX) < hitRadiusX &&
                        abs(token.normY - lane.groundY) < 0.085f
                } ?: return@map token

                val (frog, lane, _) = hit
                val dir = impactDirection(itemX = token.normX, frog = frog, lane = lane)
                val minX = MeadowLanePlacer.minXForLane(lane)
                val maxX = MeadowLanePlacer.maxXForLane(lane)
                val pinnedAgainstBoundary = (dir > 0f && token.normX >= maxX - NUMBER_BOUNDARY_PIN_EPS) ||
                    (dir < 0f && token.normX <= minX + NUMBER_BOUNDARY_PIN_EPS)
                if (pinnedAgainstBoundary) {
                    // Number is already pressed against lane edge: absorb contact cleanly so it never oscillates against boundary clamp
                    return@map token.copy(
                        lastFrogBumpMs = nowMs,
                        lastFrogBumpUid = frog.uid,
                    )
                }

                anyCollision = true
                val nextVx = (token.vx + dir * NUMBER_SOFT_NUDGE_SPEED)
                    .safeCoerceIn(-NUMBER_MAX_SLIDE_SPEED, NUMBER_MAX_SLIDE_SPEED)
                return@map token.copy(
                    normY = lane.groundY,
                    vx = nextVx,
                    vy = 0f,
                    bounceCount = GroundPhysicsEngine.TOKEN_MAX_BOUNCES,
                    isSettled = false,
                    // Resting tilt is strictly locked for numbers (zero spin / zero wobble)
                    lastFrogBumpMs = nowMs,
                    lastFrogBumpUid = frog.uid,
                )
            }

            // Non-number tokens (letters) preserve existing gentle impact behavior
            if (nowMs - token.lastFrogBumpMs < 320L) {
                return@map token
            }
            val hit = colliders.firstOrNull { (frog, lane, hitRadiusX) ->
                token.depthLane == lane &&
                    abs(token.normX - frog.normX) < hitRadiusX &&
                    abs(token.normY - lane.groundY) < 0.085f
            } ?: return@map token

            anyCollision = true
            val (frog, lane, hitRadiusX) = hit
            val relX = token.normX - frog.normX
            val isCenterHit = abs(relX) <= CENTER_HIT_HALF_BAND
            val dir = impactDirection(itemX = token.normX, frog = frog, lane = lane)
            val minX = MeadowLanePlacer.minXForLane(lane)
            val maxX = MeadowLanePlacer.maxXForLane(lane)

            if (isCenterHit) {
                val slideSpeed = 0.12f + random.nextFloat() * 0.03f
                val nudgedX = (token.normX + dir * 0.018f).safeCoerceIn(minX, maxX)
                token.copy(
                    normX = nudgedX,
                    normY = lane.groundY,
                    vx = dir * slideSpeed,
                    vy = 0f,
                    bounceCount = GroundPhysicsEngine.TOKEN_MAX_BOUNCES,
                    isSettled = false,
                    tiltZDeg = (token.tiltZDeg + dir * 4f).coerceIn(-45f, 45f),
                    lastFrogBumpMs = nowMs,
                    lastFrogBumpUid = frog.uid,
                )
            } else {
                val nudgedX = (frog.normX + dir * (hitRadiusX + 0.014f)).safeCoerceIn(minX, maxX)
                val bounceSpeed = 0.17f + random.nextFloat() * 0.05f
                token.copy(
                    normX = nudgedX,
                    normY = (lane.groundY - 0.008f).coerceAtLeast(token.normY - 0.006f),
                    vx = dir * bounceSpeed,
                    vy = -0.32f,
                    bounceCount = 1,
                    isSettled = false,
                    tiltZDeg = (token.tiltZDeg + dir * (8f + random.nextFloat() * 8f)).coerceIn(-45f, 45f),
                    lastFrogBumpMs = nowMs,
                    lastFrogBumpUid = frog.uid,
                )
            }
        }

        val nextSeeds = seeds.map { seed ->
            if (seed.isDragging || nowMs - seed.lastFrogBumpMs < 320L) {
                return@map seed
            }
            val hit = colliders.firstOrNull { (frog, lane, hitRadiusX) ->
                seed.depthLane == lane &&
                    abs(seed.normX - frog.normX) < hitRadiusX &&
                    abs(seed.normY - lane.groundY) < 0.085f
            } ?: return@map seed

            anyCollision = true
            val (frog, lane, hitRadiusX) = hit
            val relX = seed.normX - frog.normX
            val isCenterHit = abs(relX) <= CENTER_HIT_HALF_BAND
            val dir = impactDirection(itemX = seed.normX, frog = frog, lane = lane)
            val minX = MeadowLanePlacer.minXForLane(lane)
            val maxX = MeadowLanePlacer.maxXForLane(lane)

            if (isCenterHit) {
                seed.copy(
                    normX = (seed.normX + dir * 0.016f).safeCoerceIn(minX, maxX),
                    normY = lane.groundY,
                    vx = dir * (0.11f + random.nextFloat() * 0.03f),
                    vy = 0f,
                    bounceCount = GroundPhysicsEngine.SEED_MAX_BOUNCES,
                    isSettled = false,
                    lastFrogBumpMs = nowMs,
                )
            } else {
                val nudgedX = (frog.normX + dir * (hitRadiusX + 0.014f)).safeCoerceIn(minX, maxX)
                seed.copy(
                    normX = nudgedX,
                    normY = (lane.groundY - 0.008f).coerceAtLeast(seed.normY - 0.006f),
                    vx = dir * (0.15f + random.nextFloat() * 0.05f),
                    vy = -0.28f,
                    bounceCount = 1,
                    isSettled = false,
                    lastFrogBumpMs = nowMs,
                )
            }
        }

        val nextBags = bags.map { bag ->
            if (bag.isDragging || nowMs - bag.lastFrogBumpMs < 320L) {
                return@map bag
            }
            val hit = colliders.firstOrNull { (frog, lane, hitRadiusX) ->
                bag.depthLane == lane &&
                    abs(bag.normX - frog.normX) < hitRadiusX &&
                    abs(bag.normY - lane.groundY) < 0.09f
            } ?: return@map bag

            anyCollision = true
            val (frog, lane, hitRadiusX) = hit
            val relX = bag.normX - frog.normX
            val isCenterHit = abs(relX) <= CENTER_HIT_HALF_BAND
            val dir = impactDirection(itemX = bag.normX, frog = frog, lane = lane)
            val minX = MeadowLanePlacer.minXForLane(lane)
            val maxX = MeadowLanePlacer.maxXForLane(lane)

            if (isCenterHit) {
                bag.copy(
                    normX = (bag.normX + dir * 0.014f).safeCoerceIn(minX, maxX),
                    normY = lane.groundY,
                    vx = dir * 0.10f,
                    vy = 0f,
                    isSettled = false,
                    lastFrogBumpMs = nowMs,
                )
            } else {
                val nudgedX = (frog.normX + dir * (hitRadiusX + 0.012f)).safeCoerceIn(minX, maxX)
                bag.copy(
                    normX = nudgedX,
                    normY = (lane.groundY - 0.006f).coerceAtLeast(bag.normY - 0.005f),
                    vx = dir * 0.13f,
                    vy = -0.24f,
                    isSettled = false,
                    lastFrogBumpMs = nowMs,
                )
            }
        }

        return FrogCollisionResult(
            tokens = nextTokens,
            seeds = nextSeeds,
            bags = nextBags,
            hadCollision = anyCollision,
        )
    }

    /**
     * Resolves the horizontal force direction applied by [frog] onto an object at [itemX]:
     * - When the frog is actively jumping/moving toward the item ahead, propels the item forward in that travel direction.
     * - Otherwise pushes away from the frog (or toward whichever side has more lane room if dead-center).
     */
    private fun impactDirection(itemX: Float, frog: ActiveFrog, lane: DepthLane): Float {
        val frogMoveDir = if (frog.isHopping && abs(frog.hopTargetX - frog.hopStartX) > 0.005f) {
            if (frog.hopTargetX > frog.hopStartX) 1f else -1f
        } else {
            if (frog.facingRight) 1f else -1f
        }
        val diff = itemX - frog.normX
        if (abs(diff) > 0.006f) {
            // Item lies ahead of frog's jump direction -> follow forward force; otherwise push away from contact side
            return if (diff * frogMoveDir > 0f) frogMoveDir else if (diff > 0f) 1f else -1f
        }
        val minX = MeadowLanePlacer.minXForLane(lane)
        val maxX = MeadowLanePlacer.maxXForLane(lane)
        val roomRight = maxX - frog.normX
        val roomLeft = frog.normX - minX
        return if (frogMoveDir > 0f && roomRight > 0.06f) {
            1f
        } else if (frogMoveDir < 0f && roomLeft > 0.06f) {
            -1f
        } else if (roomRight >= roomLeft) {
            1f
        } else {
            -1f
        }
    }
}
