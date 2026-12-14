package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Flight, staggered spawning, and 4-layer depth engine for flying bugs:
 * - No buzzing orbit loops; all flight paths use smooth curved sweeps.
 * - 4 depth layers (NEAR, MID, FAR, FAR_HAZY) with distinct speed, scale, opacity/haze,
 *   tree occlusion, and swattability.
 * - Dynamic layer migration that keeps nearer layers sparser, limits the 2 front layers to 7
 *   swattable bugs, and pauses back-to-front promotion when 10 numbers are on the meadow.
 */
object BugFlightEngine {

    private const val TWO_PI = (2.0 * PI).toFloat()

    /**
     * Resolves effective bug flight speed multiplier:
     * - GENTLE Lv 1..11: stays calm at [baseMultiplier] (`0.60f`).
     * - GENTLE Lv 12..16: gradually becomes livelier per level (`0.665f -> 0.925f`) while remaining gentler than DEFAULT (`1.0f`).
     * - DEFAULT / SUPER: unchanged [baseMultiplier].
     */
    fun effectiveSpeedMultiplier(
        baseMultiplier: Float,
        parentMode: ParentDifficultyMode,
        treeLevel: Int,
    ): Float {
        if (parentMode != ParentDifficultyMode.GENTLE || treeLevel < 12) return baseMultiplier
        val bonus = (treeLevel - 11).coerceIn(1, 5) * 0.065f
        return (baseMultiplier + bonus).coerceAtMost(0.95f)
    }

    /**
     * Resolves safe flight bounds:
     * - Lv 10+ Zoomed Frog Duel: strictly inside the zoomed camera viewport around the lower trunk & roots.
     * - Lv 8–16 `UPPER_CANOPY`: expands flight band around the real high canopy in world space (`worldNormY < 0f`).
     * - Other levels / `LOWER_ROOT`: standard lower sky-to-meadow band (`0.17f..0.58f`).
     */
    fun flightBoundsFor(
        treeLevel: Int,
        treeStage: TreeStage,
        duelViewport: FrogDuelCameraViewport? = null,
        treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    ): BugFlightBounds {
        if (duelViewport != null) return duelViewport.bugFlightBounds
        if (treeCameraView == TreeCameraView.UPPER_CANOPY && TreeGeometryHelper.isTwoViewLevel(treeLevel)) {
            val panY = TreeGeometryHelper.maxCameraPanY(treeLevel)
            val topWorldY = TreeGeometryHelper.screenToWorldNormY(0.14f, panY)
            val botWorldY = TreeGeometryHelper.screenToWorldNormY(0.76f, panY)
            return BugFlightBounds(
                minX = 0.12f,
                maxX = 0.88f,
                minY = topWorldY,
                maxY = botWorldY,
            )
        }
        if (treeLevel == 9) {
            return BugFlightBounds.DEFAULT.copy(
                minY = FrogDuelRules.LEVEL_9_BUG_MIN_Y_NORM.coerceAtLeast(0.38f),
            )
        }
        return BugFlightBounds.DEFAULT
    }

    /**
     * Retargets a bug already in flight smoothly into [bounds] when a zoomed duel begins
     * so all duel bugs are immediately visible inside the player's zoomed viewport.
     */
    fun retargetBugIntoBounds(
        bug: ActiveBug,
        bounds: BugFlightBounds,
        random: Random = Random.Default,
    ): ActiveBug {
        if (bug.onTreeTrunk || bug.isPerchedOnTree) return bug
        val clampedX = bug.normX.safeCoerceIn(bounds.minX, bounds.maxX)
        val clampedY = bug.normY.safeCoerceIn(bounds.minY, bounds.maxY)
        val kind = bug.sweepKind
        val leg = buildSweepCurve(
            startX = clampedX,
            startY = clampedY,
            kind = kind,
            fromLeft = clampedX < (bounds.minX + bounds.maxX) * 0.5f,
            random = random,
            bounds = bounds,
        )
        return bug.copy(
            normX = clampedX,
            normY = clampedY,
            isApproachingPerch = false,
            isPerchedOnTree = false,
            entryProgress = if (bug.spawnDelaySec <= 0f) maxOf(bug.entryProgress, 0.85f) else bug.entryProgress,
            flightScale = bug.depthLayer.baseScale,
            flightPhase = 0f,
            curveStartX = leg.startX,
            curveStartY = leg.startY,
            curveCtrl1X = leg.ctrl1X,
            curveCtrl1Y = leg.ctrl1Y,
            curveCtrl2X = leg.ctrl2X,
            curveCtrl2Y = leg.ctrl2Y,
            curveEndX = leg.endX,
            curveEndY = leg.endY,
        )
    }

    fun assignInitialLayers(
        totalCount: Int,
        existingNearCount: Int = 0,
        existingMidCount: Int = 0,
        groundNumberCount: Int = 0,
        maxGroundNumbers: Int = FrogDuelRules.MAX_GROUND_NUMBERS,
    ): List<BugDepthLayer> {
        if (totalCount <= 0) return emptyList()

        if (groundNumberCount >= maxGroundNumbers) {
            return List(totalCount) { idx ->
                if (idx % 3 == 0) BugDepthLayer.FAR else BugDepthLayer.FAR_HAZY
            }
        }

        val freeFrontSlots = (FrogDuelRules.MAX_FRONT_SWATTABLE_BUGS - (existingNearCount + existingMidCount))
            .coerceAtLeast(0)
        val freeNearSlots = (FrogDuelRules.MAX_NEAR_LAYER_BUGS - existingNearCount).coerceAtLeast(0)

        val desiredNear = when {
            totalCount <= 1 -> 0
            totalCount <= 3 -> 1
            else -> 1
        }.coerceAtMost(freeNearSlots).coerceAtMost(freeFrontSlots)
        val desiredMid = when {
            totalCount <= 1 -> 1
            totalCount <= 3 -> (totalCount - desiredNear).coerceAtLeast(1)
            totalCount <= 6 -> 2
            else -> 2
        }.coerceAtMost((freeFrontSlots - desiredNear).coerceAtLeast(0))

        val remainingBack = (totalCount - desiredNear - desiredMid).coerceAtLeast(0)
        val desiredFar = (remainingBack / 2).coerceAtLeast(if (remainingBack > 0) 1 else 0)
        val desiredHazy = (remainingBack - desiredFar).coerceAtLeast(0)

        // Interleave arrival so MID/NEAR appear gently first, then FAR and FAR_HAZY
        val assigned = mutableListOf<BugDepthLayer>()
        if (desiredMid > 0) assigned += BugDepthLayer.MID
        if (desiredNear > 0) assigned += BugDepthLayer.NEAR
        if (desiredMid > 1) repeat(desiredMid - 1) { assigned += BugDepthLayer.MID }
        if (desiredNear > 1) repeat(desiredNear - 1) { assigned += BugDepthLayer.NEAR }
        repeat(desiredFar) { assigned += BugDepthLayer.FAR }
        repeat(desiredHazy) { assigned += BugDepthLayer.FAR_HAZY }
        while (assigned.size < totalCount) assigned += BugDepthLayer.FAR_HAZY
        return assigned.take(totalCount)
    }

    fun createFlyingBug(
        uid: Long,
        species: SpeciesId,
        assignedNumber: Int,
        isWaveBug: Boolean = true,
        depthLayer: BugDepthLayer = BugDepthLayer.MID,
        spawnDelaySec: Float = 0f,
        forcedSpawnStyle: BugSpawnStyle? = null,
        forcedSweepKind: BugSweepKind? = null,
        displayLabel: String? = null,
        showCountingDots: Boolean = false,
        isFakeDecoyBee: Boolean = false,
        flightBounds: BugFlightBounds = BugFlightBounds.DEFAULT,
        activeWorldScale: Float = 1f,
        random: Random = Random.Default,
    ): ActiveBug {
        val spawnStyle = forcedSpawnStyle ?: if (!depthLayer.isSwattable || random.nextFloat() < 0.65f) {
            BugSpawnStyle.EDGE_FLY_IN
        } else {
            BugSpawnStyle.FAR_APPROACH
        }

        val sweepKind = forcedSweepKind ?: BugSweepKind.entries[random.nextInt(BugSweepKind.entries.size)]
        val sweep = buildSweepCurve(
            startX = null,
            startY = null,
            kind = sweepKind,
            fromLeft = random.nextBoolean(),
            random = random,
            bounds = flightBounds,
        )

        val ySpan = (flightBounds.maxY - flightBounds.minY).coerceAtLeast(0.08f)
        val xSpan = (flightBounds.maxX - flightBounds.minX).coerceAtLeast(0.16f)

        val entryStartX: Float
        val entryStartY: Float
        val ctrl1X: Float
        val ctrl1Y: Float
        val ctrl2X: Float
        val ctrl2Y: Float
        val endX: Float
        val endY: Float
        val startScale: Float

        if (spawnStyle == BugSpawnStyle.EDGE_FLY_IN) {
            val isDefaultBounds = flightBounds == BugFlightBounds.DEFAULT
            val boundsX = TreeGeometryHelper.visibleWorldBoundsX(activeWorldScale)
            val isZoomedOut = activeWorldScale < 0.99f
            val edgeSide = if (isDefaultBounds) random.nextInt(3) else random.nextInt(2)
            when (edgeSide) {
                0 -> {
                    entryStartX = when {
                        isZoomedOut -> minOf(-0.06f, boundsX.minX - 0.12f)
                        isDefaultBounds -> -0.06f
                        else -> (flightBounds.minX - 0.08f).coerceAtLeast(-0.08f)
                    }
                    entryStartY = flightBounds.minY + random.nextFloat() * ySpan * 0.78f
                }
                1 -> {
                    entryStartX = when {
                        isZoomedOut -> maxOf(1.06f, boundsX.maxX + 0.12f)
                        isDefaultBounds -> 1.06f
                        else -> (flightBounds.maxX + 0.08f).coerceAtMost(1.08f)
                    }
                    entryStartY = flightBounds.minY + random.nextFloat() * ySpan * 0.78f
                }
                else -> {
                    entryStartX = flightBounds.minX + 0.08f + random.nextFloat() * (xSpan - 0.16f).coerceAtLeast(0.08f)
                    entryStartY = when {
                        isZoomedOut -> minOf(-0.06f, TreeGeometryHelper.visibleWorldTopY(activeWorldScale) - 0.12f)
                        isDefaultBounds -> -0.06f
                        else -> (flightBounds.minY - 0.12f).coerceAtLeast(-0.07f)
                    }
                }
            }
            startScale = depthLayer.baseScale * 0.94f
            ctrl1X = (entryStartX + (sweep.ctrl1X - entryStartX) * 0.85f).safeCoerceIn(flightBounds.minX, flightBounds.maxX)
            ctrl1Y = sweep.ctrl1Y.safeCoerceIn(flightBounds.minY, flightBounds.maxY)
            ctrl2X = sweep.ctrl2X
            ctrl2Y = sweep.ctrl2Y
            endX = sweep.endX
            endY = sweep.endY
        } else {
            // FAR_APPROACH: starts tiny in distant sky and zooms forward to depthLayer.baseScale
            entryStartX = flightBounds.minX + xSpan * (0.22f + random.nextFloat() * 0.56f)
            entryStartY = flightBounds.minY + ySpan * (0.06f + random.nextFloat() * 0.36f)
            startScale = (depthLayer.baseScale * 0.24f).coerceIn(0.18f, 0.30f)
            ctrl1X = sweep.ctrl1X
            ctrl1Y = sweep.ctrl1Y
            ctrl2X = sweep.ctrl2X
            ctrl2Y = sweep.ctrl2Y
            endX = sweep.endX
            endY = sweep.endY
        }

        val baseSpeed = when (species) {
            SpeciesId.DRAGONFLY -> 0.18f + random.nextFloat() * 0.04f
            SpeciesId.HONEY_BEE -> 0.15f + random.nextFloat() * 0.04f
            SpeciesId.BUTTERFLY -> 0.13f + random.nextFloat() * 0.03f
            SpeciesId.FIREFLY -> 0.11f + random.nextFloat() * 0.03f
            else -> 0.13f + random.nextFloat() * 0.03f
        }

        return ActiveBug(
            uid = uid,
            species = species,
            normX = entryStartX,
            normY = entryStartY,
            vx = if (endX >= entryStartX) 0.06f else -0.06f,
            vy = 0.01f,
            spotCount = assignedNumber.coerceIn(1, 6),
            assignedNumber = assignedNumber,
            onTreeTrunk = false,
            isWaveBug = isWaveBug,
            perchCooldownSec = 4.5f + random.nextFloat() * 5.0f,
            spawnStyle = spawnStyle,
            depthLayer = depthLayer,
            sweepKind = sweepKind,
            flightScale = startScale,
            layerBlurDp = depthLayer.blurDp,
            layerPale = depthLayer.paleFactor,
            spawnDelaySec = spawnDelaySec,
            layerHoldSec = 3.0f + random.nextFloat() * 3.5f,
            baseSpeed = baseSpeed,
            currentSpeedFactor = depthLayer.speedMultiplier * 1.15f,
            entryProgress = 0f,
            flightPhase = 0f,
            curveStartX = entryStartX,
            curveStartY = entryStartY,
            curveCtrl1X = ctrl1X,
            curveCtrl1Y = ctrl1Y,
            curveCtrl2X = ctrl2X,
            curveCtrl2Y = ctrl2Y,
            curveEndX = endX,
            curveEndY = endY,
            facingRight = endX >= entryStartX,
            displayLabel = displayLabel,
            showCountingDots = showCountingDots,
            isFakeDecoyBee = isFakeDecoyBee,
        )
    }

    fun stepFlyingBug(
        bug: ActiveBug,
        dt: Float,
        simTimeSec: Float,
        treeStage: TreeStage,
        canPerchNow: Boolean,
        random: Random = Random.Default,
        forbidPerch: Boolean = false,
        speedMultiplier: Float = 1.0f,
        flightBounds: BugFlightBounds = BugFlightBounds.DEFAULT,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        treeLevel: Int = TreeGeometryHelper.defaultLevelForStage(treeStage),
    ): StepResult {
        if (bug.spawnDelaySec > 0f) {
            return StepResult(
                bug = bug.copy(spawnDelaySec = (bug.spawnDelaySec - dt).coerceAtLeast(0f)),
            )
        }

        val newAge = bug.ageSec + dt
        val nextPerchCd = (bug.perchCooldownSec - dt).coerceAtLeast(0f)
        val lockFactor = if (bug.lockedByFrogUid != null) 0.42f else 1.0f

        if (bug.isPerchedOnTree) {
            if (forbidPerch) {
                return StepResult(
                    bug = launchFromPerch(bug, random, flightBounds).copy(ageSec = newAge),
                )
            }
            return StepResult(
                bug = bug.copy(
                    vx = 0f,
                    vy = 0f,
                    currentSpeedFactor = 0f,
                    ageSec = newAge,
                ),
            )
        }

        // Smoothly interpolate blur radius and pale color wash toward target depth layer
        val blendT = (dt * 3.5f).coerceIn(0f, 1f)
        val blendedBlur = bug.layerBlurDp + (bug.depthLayer.blurDp - bug.layerBlurDp) * blendT
        val blendedPale = bug.layerPale + (bug.depthLayer.paleFactor - bug.layerPale) * blendT

        // 1. Approaching Canopy Perch: decelerate progressively down to zero before landing
        if (bug.isApproachingPerch) {
            if (forbidPerch || bug.lockedByFrogUid != null || treeStage.level < TreeStage.WOODY_MATURE.level) {
                return StepResult(
                    bug = launchFromPerch(bug, random).copy(
                        layerBlurDp = blendedBlur,
                        layerPale = blendedPale,
                        ageSec = newAge,
                    ),
                )
            }
            val dx = bug.perchTargetX - bug.normX
            val dy = bug.perchTargetY - bug.normY
            val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
            val isoDist = hypot(dx * safeAspect, dy)
            if (isoDist <= 0.020f) {
                return StepResult(
                    bug = bug.copy(
                        normX = bug.perchTargetX,
                        normY = bug.perchTargetY,
                        vx = 0f,
                        vy = 0f,
                        currentSpeedFactor = 0f,
                        flightScale = bug.depthLayer.baseScale,
                        layerBlurDp = blendedBlur,
                        layerPale = blendedPale,
                        tiltDeg = 0f,
                        isApproachingPerch = false,
                        isPerchedOnTree = true,
                        eatLeafTimerSec = 9f,
                        ageSec = newAge,
                    ),
                    startedPerching = true,
                )
            }

            val decelFactor = (isoDist / 0.16f).coerceIn(0.14f, 0.82f)
            val speed = (bug.baseSpeed * bug.depthLayer.speedMultiplier * decelFactor * speedMultiplier).coerceIn(0.024f, 0.22f)
            val stepFrac = (minOf(isoDist, speed * dt) / isoDist.coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
            val nx = bug.normX + dx * stepFrac
            val ny = bug.normY + dy * stepFrac
            val blendScale = bug.flightScale + (bug.depthLayer.baseScale - bug.flightScale) * blendT
            val easedTilt = bug.tiltDeg * (1f - (dt * 6f).coerceIn(0f, 1f))
            return StepResult(
                bug = bug.copy(
                    normX = nx,
                    normY = ny,
                    vx = (nx - bug.normX) / dt.coerceAtLeast(0.001f),
                    vy = (ny - bug.normY) / dt.coerceAtLeast(0.001f),
                    currentSpeedFactor = decelFactor,
                    flightScale = blendScale,
                    layerBlurDp = blendedBlur,
                    layerPale = blendedPale,
                    facingRight = if (abs(dx) > 0.002f) dx >= 0f else bug.facingRight,
                    tiltDeg = easedTilt,
                    ageSec = newAge,
                    perchCooldownSec = nextPerchCd,
                ),
            )
        }

        // 2. Entry animation (edge fly-in or far-sky zoom-in)
        if (bug.entryProgress < 1f) {
            val baseEntryRate = if (bug.spawnStyle == BugSpawnStyle.FAR_APPROACH) 0.58f else 0.74f
            val entryRate = baseEntryRate * bug.depthLayer.speedMultiplier.coerceIn(0.65f, 1.55f) * speedMultiplier.coerceIn(0.45f, 1.8f)
            val nextEntry = (bug.entryProgress + dt * entryRate * lockFactor).coerceIn(0f, 1f)
            val eased = easeOutCubic(nextEntry)
            val speedFactor = bug.depthLayer.speedMultiplier * (1.26f - 0.30f * eased) * lockFactor

            val prevX = bug.normX
            val prevY = bug.normY
            val sweepFrac = if (bug.spawnStyle == BugSpawnStyle.FAR_APPROACH) 0.28f else 0.32f
            val sweepT = (nextEntry * sweepFrac).coerceIn(0f, 1f)
            val (nx, ny) = evalSweepPoint(bug, sweepT, flightBounds)

            val startScale = if (bug.spawnStyle == BugSpawnStyle.FAR_APPROACH) {
                (bug.depthLayer.baseScale * 0.24f).coerceIn(0.18f, 0.30f)
            } else {
                bug.depthLayer.baseScale * 0.94f
            }
            val nextScale = startScale + (bug.depthLayer.baseScale - startScale) * easeOutQuad(nextEntry)

            val vx = (nx - prevX) / dt.coerceAtLeast(0.001f)
            val vy = (ny - prevY) / dt.coerceAtLeast(0.001f)
            val nextPhase = if (nextEntry >= 1f) sweepFrac else bug.flightPhase

            return StepResult(
                bug = bug.copy(
                    normX = nx,
                    normY = ny,
                    vx = vx,
                    vy = vy,
                    flightScale = nextScale,
                    layerBlurDp = blendedBlur,
                    layerPale = blendedPale,
                    currentSpeedFactor = speedFactor,
                    entryProgress = nextEntry,
                    flightPhase = nextPhase,
                    facingRight = if (abs(vx) > 0.004f) vx >= 0f else bug.facingRight,
                    tiltDeg = computeBankingTilt(vx, vy),
                    ageSec = newAge,
                    perchCooldownSec = nextPerchCd,
                ),
            )
        }

        // 3. Ongoing Curved-Sweep Trajectory (no orbit buzzing)
        val prevX = bug.normX
        val prevY = bug.normY
        val stepped = stepCurvedSweep(bug, dt, simTimeSec, lockFactor, speedMultiplier, flightBounds, random, aspectRatio)

        val vx = (stepped.normX - prevX) / dt.coerceAtLeast(0.001f)
        val vy = (stepped.normY - prevY) / dt.coerceAtLeast(0.001f)
        val facingRight = if (abs(vx) > 0.004f) vx >= 0f else bug.facingRight
        val tilt = computeBankingTilt(vx, vy)

        // Smooth transition into decelerating canopy landing (swattable front layers at Woody Mature+, never during minigame)
        if (!forbidPerch && canPerchNow && bug.depthLayer.isSwattable && bug.lockedByFrogUid == null && nextPerchCd <= 0f) {
            val canopyY = TreeGeometryHelper.canopyCenterYNorm(treeStage, treeLevel)
            val canopyRx = TreeGeometryHelper.canopyRadiusXNorm(treeStage, treeLevel, viewportWidthOverHeight = aspectRatio)
            val canopyRy = TreeGeometryHelper.canopyRadiusYNorm(treeStage, treeLevel)
            val dxNorm = (stepped.normX - TreeGeometryHelper.TREE_CENTER_X) / (canopyRx * 1.35f)
            val dyNorm = (stepped.normY - canopyY) / (canopyRy * 1.45f)
            if (dxNorm * dxNorm + dyNorm * dyNorm <= 1.0f) {
                val (targetX, targetY) = pickCanopyLandingSpot(treeStage, treeLevel, random, aspectRatio)
                return StepResult(
                    bug = stepped.copy(
                        vx = vx,
                        vy = vy,
                        layerBlurDp = blendedBlur,
                        layerPale = blendedPale,
                        facingRight = facingRight,
                        tiltDeg = tilt,
                        isApproachingPerch = true,
                        perchTargetX = targetX,
                        perchTargetY = targetY,
                        ageSec = newAge,
                        perchCooldownSec = nextPerchCd,
                    ),
                )
            }
        }

        return StepResult(
            bug = stepped.copy(
                vx = vx,
                vy = vy,
                layerBlurDp = blendedBlur,
                layerPale = blendedPale,
                facingRight = facingRight,
                tiltDeg = tilt,
                ageSec = newAge,
                perchCooldownSec = nextPerchCd,
            ),
        )
    }

    /**
     * Migrates bugs organically across the 4 depth layers while upholding:
     * - Nearer layers remain sparser (NEAR <= MAX_NEAR_LAYER_BUGS and NEAR <= MID when possible)
     * - At most MAX_FRONT_SWATTABLE_BUGS (7) in the 2 swattable front layers (NEAR + MID)
     * - Stops promoting background bugs forward when >= 10 numbers are already on the ground
     */
    fun stepLayerTransitions(
        bugs: List<ActiveBug>,
        dt: Float,
        groundNumberCount: Int,
        isDuelActive: Boolean,
        maxGroundNumbers: Int = FrogDuelRules.MAX_GROUND_NUMBERS,
        random: Random = Random.Default,
        retreatFrontWhenFull: Boolean = false,
    ): List<ActiveBug> {
        var nearCount = bugs.count { it.isWaveBug && !it.onTreeTrunk && it.depthLayer == BugDepthLayer.NEAR }
        var midCount = bugs.count { it.isWaveBug && !it.onTreeTrunk && it.depthLayer == BugDepthLayer.MID }
        val minFrontDesired = if (isDuelActive) 4 else 1
        val allowFrontPromotion = isDuelActive || groundNumberCount < maxGroundNumbers

        // Fast-track background bugs when front layers need more targets (especially during Frog Duel)
        var urgentPromotionsLeft = if (allowFrontPromotion) {
            (minFrontDesired - (nearCount + midCount)).coerceAtLeast(0)
        } else {
            0
        }

        return bugs.map { bug ->
            if (!bug.isWaveBug ||
                bug.onTreeTrunk ||
                bug.isPerchedOnTree ||
                bug.isApproachingPerch ||
                bug.spawnDelaySec > 0f ||
                bug.entryProgress < 1f ||
                bug.lockedByFrogUid != null
            ) {
                return@map bug
            }

            if (retreatFrontWhenFull && groundNumberCount >= maxGroundNumbers && bug.depthLayer.isSwattable) {
                if (bug.depthLayer == BugDepthLayer.NEAR) {
                    nearCount = (nearCount - 1).coerceAtLeast(0)
                } else {
                    midCount = (midCount - 1).coerceAtLeast(0)
                }
                return@map bug.copy(
                    depthLayer = BugDepthLayer.FAR,
                    layerHoldSec = 2.0f + random.nextFloat() * 1.5f,
                )
            }

            if (urgentPromotionsLeft > 0 && !bug.depthLayer.isSwattable) {
                urgentPromotionsLeft -= 1
                midCount += 1
                return@map bug.copy(
                    depthLayer = BugDepthLayer.MID,
                    layerHoldSec = 3.5f + random.nextFloat() * 3.0f,
                )
            }

            val nextHold = bug.layerHoldSec - dt
            if (nextHold > 0f) {
                return@map bug.copy(layerHoldSec = nextHold)
            }

            val resetHold = 3.2f + random.nextFloat() * 3.8f
            val canMoveFront = allowFrontPromotion &&
                (nearCount + midCount) < FrogDuelRules.MAX_FRONT_SWATTABLE_BUGS

            val nextLayer = when (bug.depthLayer) {
                BugDepthLayer.FAR_HAZY -> {
                    if (random.nextFloat() < 0.62f) BugDepthLayer.FAR else BugDepthLayer.FAR_HAZY
                }
                BugDepthLayer.FAR -> {
                    val roll = random.nextFloat()
                    when {
                        canMoveFront && roll < 0.58f -> {
                            midCount += 1
                            BugDepthLayer.MID
                        }
                        roll > 0.80f -> BugDepthLayer.FAR_HAZY
                        else -> BugDepthLayer.FAR
                    }
                }
                BugDepthLayer.MID -> {
                    val canMoveNear = nearCount < FrogDuelRules.MAX_NEAR_LAYER_BUGS &&
                        nearCount < (midCount - 1).coerceAtLeast(1) &&
                        midCount >= 2
                    val roll = random.nextFloat()
                    when {
                        canMoveNear && roll < 0.36f -> {
                            midCount = (midCount - 1).coerceAtLeast(0)
                            nearCount += 1
                            BugDepthLayer.NEAR
                        }
                        roll > 0.72f -> {
                            midCount = (midCount - 1).coerceAtLeast(0)
                            BugDepthLayer.FAR
                        }
                        else -> BugDepthLayer.MID
                    }
                }
                BugDepthLayer.NEAR -> {
                    if (random.nextFloat() < 0.45f) {
                        nearCount = (nearCount - 1).coerceAtLeast(0)
                        midCount += 1
                        BugDepthLayer.MID
                    } else {
                        BugDepthLayer.NEAR
                    }
                }
            }

            bug.copy(
                depthLayer = nextLayer,
                layerHoldSec = resetHold,
            )
        }
    }

    private fun stepCurvedSweep(
        bug: ActiveBug,
        dt: Float,
        simTimeSec: Float,
        lockFactor: Float,
        speedMultiplier: Float,
        bounds: BugFlightBounds,
        random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveBug {
        val t = bug.flightPhase.coerceIn(0f, 1f)
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val arcLenApprox = (
            hypot((bug.curveEndX - bug.curveStartX) * safeAspect, bug.curveEndY - bug.curveStartY) * 0.56f +
                0.35f
            ).coerceAtLeast(0.45f)

        val glideCurve = 0.62f + 0.72f * sin(t * PI).toFloat()
        val zigzagTurnSlow = if (bug.sweepKind == BugSweepKind.ZIGZAG_WAVE) {
            0.82f + 0.28f * abs(sin(t * 3.5 * PI).toFloat())
        } else {
            1.0f
        }
        val speedFactor = bug.depthLayer.speedMultiplier * glideCurve * zigzagTurnSlow * lockFactor * speedMultiplier.coerceIn(0.45f, 1.8f)
        val stepT = ((bug.baseSpeed * speedFactor) / arcLenApprox) * dt
        val nextT = t + stepT

        if (nextT >= 1.0f) {
            val midX = (bounds.minX + bounds.maxX) * 0.5f
            val kinds = BugSweepKind.entries
            val nextKind = kinds[random.nextInt(kinds.size)]
            val goRight = if (bug.normX < midX - 0.08f) true else if (bug.normX > midX + 0.08f) false else random.nextBoolean()
            val nextLeg = buildSweepCurve(
                startX = bug.normX.safeCoerceIn(bounds.minX, bounds.maxX),
                startY = bug.normY.safeCoerceIn(bounds.minY, bounds.maxY),
                kind = nextKind,
                fromLeft = goRight,
                random = random,
                bounds = bounds,
            )
            return bug.copy(
                sweepKind = nextKind,
                flightPhase = 0f,
                curveStartX = nextLeg.startX,
                curveStartY = nextLeg.startY,
                curveCtrl1X = nextLeg.ctrl1X,
                curveCtrl1Y = nextLeg.ctrl1Y,
                curveCtrl2X = nextLeg.ctrl2X,
                curveCtrl2Y = nextLeg.ctrl2Y,
                curveEndX = nextLeg.endX,
                curveEndY = nextLeg.endY,
                currentSpeedFactor = speedFactor,
            )
        }

        val (nx, ny) = evalSweepPoint(bug, nextT, bounds)
        val depthSeed = (bug.uid % 11L) * 0.52f
        val gentlePulse = 1f + 0.05f * sin(nextT * 1.4f * PI + depthSeed + simTimeSec * 0.15).toFloat()
        val targetScale = (bug.depthLayer.baseScale * gentlePulse).coerceIn(0.28f, 1.32f)
        val blendedScale = bug.flightScale + (targetScale - bug.flightScale) * (dt * 3.8f).coerceIn(0f, 1f)

        return bug.copy(
            normX = nx,
            normY = ny,
            flightPhase = nextT,
            currentSpeedFactor = speedFactor,
            flightScale = blendedScale,
        )
    }

    private fun evalSweepPoint(
        bug: ActiveBug,
        t: Float,
        bounds: BugFlightBounds = BugFlightBounds.DEFAULT,
    ): Pair<Float, Float> {
        val bx = cubicBezier(bug.curveStartX, bug.curveCtrl1X, bug.curveCtrl2X, bug.curveEndX, t)
        val by = cubicBezier(bug.curveStartY, bug.curveCtrl1Y, bug.curveCtrl2Y, bug.curveEndY, t)

        if (bug.sweepKind == BugSweepKind.ZIGZAG_WAVE) {
            val dx = bug.curveEndX - bug.curveStartX
            val dy = bug.curveEndY - bug.curveStartY
            val len = hypot(dx, dy).coerceAtLeast(0.05f)
            val perpX = -dy / len
            val perpY = dx / len
            val waveScale = if ((bounds.maxY - bounds.minY) < 0.30f) 0.045f else 0.085f
            val wave = sin(t * 4.0 * PI).toFloat() * waveScale * sin(t * PI).toFloat()
            return (bx + perpX * wave).safeCoerceIn(bounds.minX, bounds.maxX) to
                (by + perpY * wave).safeCoerceIn(bounds.minY, bounds.maxY)
        }

        return bx.safeCoerceIn(bounds.minX, bounds.maxX) to by.safeCoerceIn(bounds.minY, bounds.maxY)
    }

    private data class SweepLeg(
        val startX: Float,
        val startY: Float,
        val ctrl1X: Float,
        val ctrl1Y: Float,
        val ctrl2X: Float,
        val ctrl2Y: Float,
        val endX: Float,
        val endY: Float,
    )

    private fun buildSweepCurve(
        startX: Float?,
        startY: Float?,
        kind: BugSweepKind,
        fromLeft: Boolean,
        random: Random,
        bounds: BugFlightBounds = BugFlightBounds.DEFAULT,
    ): SweepLeg {
        val xSpan = (bounds.maxX - bounds.minX).coerceAtLeast(0.18f)
        val ySpan = (bounds.maxY - bounds.minY).coerceAtLeast(0.10f)
        val midX = (bounds.minX + bounds.maxX) * 0.5f

        val sx = (
            startX ?: if (fromLeft) {
                bounds.minX + xSpan * (0.04f + random.nextFloat() * 0.16f)
            } else {
                bounds.maxX - xSpan * (0.04f + random.nextFloat() * 0.16f)
            }
            ).safeCoerceIn(bounds.minX, bounds.maxX)
        val dir = if (startX != null) {
            if (startX < midX) 1f else -1f
        } else {
            if (fromLeft) 1f else -1f
        }
        val ex = (
            if (dir > 0f) {
                bounds.maxX - xSpan * (0.03f + random.nextFloat() * 0.16f)
            } else {
                bounds.minX + xSpan * (0.03f + random.nextFloat() * 0.16f)
            }
            ).safeCoerceIn(bounds.minX, bounds.maxX)

        val archAmp = minOf(0.18f, ySpan * 0.42f)

        return when (kind) {
            BugSweepKind.HORIZONTAL_ARC -> {
                val sy = (startY ?: (bounds.minY + ySpan * (0.20f + random.nextFloat() * 0.60f)))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                val ey = (bounds.minY + ySpan * (0.18f + random.nextFloat() * 0.64f))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                val archSign = if (random.nextBoolean()) -1f else 1f
                SweepLeg(
                    startX = sx,
                    startY = sy,
                    ctrl1X = sx + (ex - sx) * 0.32f,
                    ctrl1Y = (sy + archSign * archAmp * (0.7f + random.nextFloat() * 0.4f)).safeCoerceIn(bounds.minY, bounds.maxY),
                    ctrl2X = sx + (ex - sx) * 0.68f,
                    ctrl2Y = (ey - archSign * archAmp * (0.7f + random.nextFloat() * 0.4f)).safeCoerceIn(bounds.minY, bounds.maxY),
                    endX = ex,
                    endY = ey,
                )
            }

            BugSweepKind.DIAGONAL_ARC -> {
                val midY = (bounds.minY + bounds.maxY) * 0.5f
                val topToBottom = if (startY != null) startY < midY else random.nextBoolean()
                val sy = (startY ?: if (topToBottom) bounds.minY + ySpan * (0.08f + random.nextFloat() * 0.22f) else bounds.maxY - ySpan * (0.08f + random.nextFloat() * 0.22f))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                val ey = (if (topToBottom) bounds.maxY - ySpan * (0.08f + random.nextFloat() * 0.22f) else bounds.minY + ySpan * (0.08f + random.nextFloat() * 0.22f))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                val bulge = if (random.nextBoolean()) archAmp * 0.85f else -archAmp * 0.85f
                SweepLeg(
                    startX = sx,
                    startY = sy,
                    ctrl1X = (sx + (ex - sx) * 0.25f + bulge * 0.5f).safeCoerceIn(bounds.minX, bounds.maxX),
                    ctrl1Y = ((sy + ey) * 0.5f - bulge).safeCoerceIn(bounds.minY, bounds.maxY),
                    ctrl2X = (sx + (ex - sx) * 0.75f - bulge * 0.5f).safeCoerceIn(bounds.minX, bounds.maxX),
                    ctrl2Y = ((sy + ey) * 0.5f + bulge).safeCoerceIn(bounds.minY, bounds.maxY),
                    endX = ex,
                    endY = ey,
                )
            }

            BugSweepKind.ZIGZAG_WAVE -> {
                val sy = (startY ?: (bounds.minY + ySpan * (0.24f + random.nextFloat() * 0.52f)))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                val ey = (bounds.minY + ySpan * (0.24f + random.nextFloat() * 0.52f))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                SweepLeg(
                    startX = sx,
                    startY = sy,
                    ctrl1X = sx + (ex - sx) * 0.35f,
                    ctrl1Y = ((sy + ey) * 0.5f - archAmp * 0.55f).safeCoerceIn(bounds.minY, bounds.maxY),
                    ctrl2X = sx + (ex - sx) * 0.65f,
                    ctrl2Y = ((sy + ey) * 0.5f + archAmp * 0.55f).safeCoerceIn(bounds.minY, bounds.maxY),
                    endX = ex,
                    endY = ey,
                )
            }

            BugSweepKind.TOP_DIVE_SWEEP -> {
                val sy = (startY ?: (bounds.minY + ySpan * (0.04f + random.nextFloat() * 0.18f)))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                val ey = (bounds.minY + ySpan * (0.10f + random.nextFloat() * 0.24f))
                    .safeCoerceIn(bounds.minY, bounds.maxY)
                val legMidX = (sx + ex) * 0.5f
                val diveY = (bounds.maxY - ySpan * (0.04f + random.nextFloat() * 0.14f)).safeCoerceIn(bounds.minY, bounds.maxY)
                SweepLeg(
                    startX = sx,
                    startY = sy,
                    ctrl1X = (sx + (legMidX - sx) * 0.7f).safeCoerceIn(bounds.minX, bounds.maxX),
                    ctrl1Y = diveY,
                    ctrl2X = (ex + (legMidX - ex) * 0.7f).safeCoerceIn(bounds.minX, bounds.maxX),
                    ctrl2Y = diveY,
                    endX = ex,
                    endY = ey,
                )
            }
        }
    }

    fun launchFromPerch(
        bug: ActiveBug,
        random: Random = Random.Default,
        bounds: BugFlightBounds = BugFlightBounds.DEFAULT,
    ): ActiveBug {
        val dirRight = bug.normX < TreeGeometryHelper.TREE_CENTER_X
        val leg = buildSweepCurve(
            startX = bug.normX.safeCoerceIn(bounds.minX, bounds.maxX),
            startY = bug.normY.safeCoerceIn(bounds.minY, bounds.maxY),
            kind = BugSweepKind.HORIZONTAL_ARC,
            fromLeft = dirRight,
            random = random,
            bounds = bounds,
        )
        val launchLayer = if (bug.depthLayer.isSwattable) bug.depthLayer else BugDepthLayer.MID
        return bug.copy(
            isPerchedOnTree = false,
            isApproachingPerch = false,
            perchCooldownSec = 8.5f,
            depthLayer = launchLayer,
            flightScale = launchLayer.baseScale,
            layerBlurDp = launchLayer.blurDp,
            layerPale = launchLayer.paleFactor,
            sweepKind = BugSweepKind.HORIZONTAL_ARC,
            entryProgress = 1f,
            flightPhase = 0f,
            curveStartX = leg.startX,
            curveStartY = leg.startY,
            curveCtrl1X = leg.ctrl1X,
            curveCtrl1Y = (leg.ctrl1Y - 0.08f).safeCoerceIn(bounds.minY, bounds.maxY),
            curveCtrl2X = leg.ctrl2X,
            curveCtrl2Y = leg.ctrl2Y,
            curveEndX = leg.endX,
            curveEndY = leg.endY,
            facingRight = dirRight,
            vx = if (dirRight) 0.08f else -0.08f,
            vy = -0.04f,
        )
    }

    private fun pickCanopyLandingSpot(
        stage: TreeStage,
        level: Int,
        random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> {
        val cy = TreeGeometryHelper.canopyCenterYNorm(stage, level)
        val rx = TreeGeometryHelper.canopyRadiusXNorm(stage, level, viewportWidthOverHeight = aspectRatio) * 0.70f
        val ry = TreeGeometryHelper.canopyRadiusYNorm(stage, level) * 0.65f
        val angle = random.nextFloat() * TWO_PI
        val dist = 0.25f + random.nextFloat() * 0.65f
        val px = (TreeGeometryHelper.TREE_CENTER_X + cos(angle) * rx * dist).coerceIn(0.20f, 0.80f)
        val py = (cy + sin(angle) * ry * dist).coerceAtMost(TreeGeometryHelper.TREE_GROUND_Y - 0.12f)
        return if (TreeGeometryHelper.isInsideCanopyForPerch(px, py, stage, level, viewportWidthOverHeight = aspectRatio)) {
            px to py
        } else {
            TreeGeometryHelper.TREE_CENTER_X to cy
        }
    }

    private fun computeBankingTilt(vx: Float, vy: Float): Float {
        val speed = hypot(vx, vy)
        if (speed < 0.01f) return 0f
        val rawDeg = Math.toDegrees(atan2(vy.toDouble(), abs(vx).coerceAtLeast(0.04f).toDouble())).toFloat()
        return (rawDeg * 0.42f + vx * 55f).coerceIn(-26f, 26f)
    }

    private fun cubicBezier(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val u = 1f - t
        return u * u * u * p0 + 3f * u * u * t * p1 + 3f * u * t * t * p2 + t * t * t * p3
    }

    private fun easeOutQuad(t: Float): Float = 1f - (1f - t) * (1f - t)

    private fun easeOutCubic(t: Float): Float {
        val u = 1f - t
        return 1f - u * u * u
    }

    data class StepResult(
        val bug: ActiveBug,
        val startedPerching: Boolean = false,
    )
}
