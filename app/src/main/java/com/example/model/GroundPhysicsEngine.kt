package com.example.model

import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

/**
 * Weighted ground physics tuned for solid wooden/ceramic-like blocks, seeds, and treasure bags
 * landing on soft meadow grass (palpable weight, subtle short thud-bounce, high grass damping).
 */
object GroundPhysicsEngine {
    const val TOKEN_GRAVITY = 2.65f
    const val SEED_GRAVITY = 2.25f
    const val BAG_GRAVITY = 2.85f
    const val FRUIT_GRAVITY = 2.35f

    const val TOKEN_RESTITUTION = 0.26f
    const val SEED_RESTITUTION = 0.22f
    const val BAG_RESTITUTION = 0.18f

    const val TOKEN_MAX_BOUNCES = 2
    const val SEED_MAX_BOUNCES = 1

    const val MIN_BOUNCE_SPEED = 0.26f
    const val GRASS_BOUNCE_VX_DAMPING = 0.48f
    const val WALL_BOUNCE_VX_DAMPING = 0.32f
    const val AIR_DRAG_PER_SEC = 0.55f

    /** Smooth horizontal friction applied while an item slides across meadow grass (`vy == 0`). */
    const val GROUND_SLIDE_FRICTION_PER_SEC = 5.4f
    const val NUMBER_GROUND_SLIDE_DAMPING = 6.2f
    const val MIN_SLIDE_SPEED = 0.014f

    /** Decaying momentum transfer when one ground object collides into another on the same layer. */
    const val OBJECT_TRANSFER_FACTOR = 0.62f
    const val OBJECT_REBOUND_FACTOR = 0.36f
    const val NUMBER_SOFT_TRANSFER_FACTOR = 0.45f
    const val NUMBER_SOFT_REBOUND_FACTOR = 0.08f
    const val MAX_SLIDE_SPEED = 0.32f

    data class TokenStepResult(
        val token: DroppedToken,
        val bounced: Boolean,
        val bounceToneStep: Int,
        val settledNow: Boolean,
    )

    data class ObjectInteractionResult(
        val tokens: List<DroppedToken>,
        val seeds: List<DroppedSeed>,
        val bags: List<NumberBagItem>,
        val hadImpact: Boolean,
    )

    fun stepToken(
        token: DroppedToken,
        dt: Float,
        stage: TreeStage,
        laneCounts: MutableMap<DepthLane, Int>,
        existingSettledInLane: List<Float>,
        obstacles: List<MeadowObstacle>,
        random: Random = Random,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        isGentleMode: Boolean = false,
    ): TokenStepResult {
        if (token.isAutoFeedingToTree) {
            return TokenStepResult(token = token, bounced = false, bounceToneStep = 0, settledNow = false)
        }
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val isGentleNumber = isGentleMode && token.isNumber
        val numberAllowedLanes = if (isGentleNumber) MeadowLanePlacer.GENTLE_NUMBER_LANES else DepthLane.entries
        val numberTokenScale = if (isGentleNumber) MeadowLanePlacer.GENTLE_NUMBER_SCALE else 1.0f
        var lane = if (isGentleNumber && token.depthLane !in numberAllowedLanes) {
            val snapped = MeadowLanePlacer.nearestLaneForY(
                normY = token.normY,
                normX = token.normX,
                stage = stage,
                cameraZoom = cameraZoom,
                aspectRatio = aspectRatio,
                allowedLanes = numberAllowedLanes,
            )
            laneCounts[token.depthLane] = ((laneCounts[token.depthLane] ?: 0) - 1).coerceAtLeast(0)
            laneCounts[snapped] = (laneCounts[snapped] ?: 0) + 1
            snapped
        } else {
            token.depthLane
        }
        val laneWasCorrected = lane != token.depthLane
        if (!laneWasCorrected && token.isSettled && abs(token.vx) < MIN_SLIDE_SPEED && abs(token.vy) < 0.005f && abs(token.normY - lane.groundY) < 0.002f) {
            return TokenStepResult(
                token = token.copy(normY = lane.groundY, vx = 0f, vy = 0f),
                bounced = false,
                bounceToneStep = 0,
                settledNow = false,
            )
        }

        val onGroundSliding = token.normY >= lane.groundY - 0.001f && abs(token.vy) < 0.005f
        val damping = if (onGroundSliding) {
            if (token.isNumber) NUMBER_GROUND_SLIDE_DAMPING else GROUND_SLIDE_FRICTION_PER_SEC
        } else {
            AIR_DRAG_PER_SEC
        }
        val drag = exp(-damping * clampedDt)
        var vx = token.vx * drag
        var vy = if (onGroundSliding) 0f else token.vy + TOKEN_GRAVITY * clampedDt
        var x = token.normX + vx * clampedDt
        var y = if (onGroundSliding) lane.groundY else token.normY + vy * clampedDt
        var bounces = token.bounceCount
        var settled = token.isSettled
        var tiltZ = token.tiltZDeg
        var bounced = false
        var bounceToneStep = 0
        var settledNow = false

        val minX = MeadowLanePlacer.minXForLane(lane)
        val maxX = MeadowLanePlacer.maxXForLane(lane)
        if (x < minX) {
            x = minX
            vx = if (token.isNumber && onGroundSliding) 0f else abs(vx) * WALL_BOUNCE_VX_DAMPING
        } else if (x > maxX) {
            x = maxX
            vx = if (token.isNumber && onGroundSliding) 0f else -abs(vx) * WALL_BOUNCE_VX_DAMPING
        }

        if (y >= lane.groundY) {
            y = lane.groundY
            if (abs(vy) > MIN_BOUNCE_SPEED && bounces < TOKEN_MAX_BOUNCES) {
                vy = -abs(vy) * TOKEN_RESTITUTION
                vx *= GRASS_BOUNCE_VX_DAMPING
                bounces += 1
                settled = false
                bounced = true
                bounceToneStep = bounces

                // Heavy items rarely hop across depth lanes unless their landing lane is crowded
                val currentCount = laneCounts[lane] ?: 0
                if (bounces == 1 && (currentCount > MeadowLanePlacer.MAX_ITEMS_PER_LANE || random.nextFloat() < 0.20f)) {
                    val nextLane = MeadowLanePlacer.pickBounceLane(
                        currentLane = lane,
                        normX = x,
                        laneCounts = laneCounts,
                        stage = stage,
                        random = random,
                        cameraZoom = cameraZoom,
                        aspectRatio = aspectRatio,
                        allowedLanes = numberAllowedLanes,
                    )
                    if (nextLane != lane) {
                        laneCounts[lane] = (currentCount - 1).coerceAtLeast(0)
                        laneCounts[nextLane] = (laneCounts[nextLane] ?: 0) + 1
                        lane = nextLane
                    }
                }
                if (!token.isNumber) {
                    tiltZ = (tiltZ + (random.nextFloat() - 0.5f) * 10f).coerceIn(-45f, 45f)
                }
            } else {
                vy = 0f
                if (abs(vx) >= MIN_SLIDE_SPEED) {
                    // Glide smoothly across the grass with decaying momentum until slide slows down
                    settled = false
                } else {
                    vx = 0f
                    val safeTargetX = MeadowLanePlacer.resolveSafeX(
                        rawX = x,
                        lane = lane,
                        stage = stage,
                        existingXInSameLane = existingSettledInLane,
                        obstacles = obstacles,
                        cameraZoom = cameraZoom,
                        aspectRatio = aspectRatio,
                        tokenScale = numberTokenScale,
                    )
                    val diff = safeTargetX - x
                    if (abs(diff) > 0.018f) {
                        x += diff.safeCoerceIn(-0.24f * clampedDt, 0.24f * clampedDt)
                        settled = false
                    } else {
                        x = safeTargetX
                        settledNow = !token.isSettled
                        settled = true
                    }
                }
            }
        }

        return TokenStepResult(
            token = token.copy(
                normX = x,
                normY = y,
                vx = vx,
                vy = vy,
                bounceCount = bounces,
                depthLane = lane,
                tiltZDeg = tiltZ,
                isSettled = settled,
            ),
            bounced = bounced,
            bounceToneStep = bounceToneStep,
            settledNow = settledNow,
        )
    }

    fun stepSeed(
        seed: DroppedSeed,
        dt: Float,
        stage: TreeStage,
        existingSettledInLane: List<Float>,
        obstacles: List<MeadowObstacle>,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): DroppedSeed {
        val lane = seed.depthLane
        val onGroundSliding = seed.normY >= lane.groundY - 0.001f && abs(seed.vy) < 0.005f
        val drag = if (onGroundSliding) {
            (1f - GROUND_SLIDE_FRICTION_PER_SEC * dt).coerceIn(0.60f, 0.96f)
        } else {
            (1f - AIR_DRAG_PER_SEC * dt).coerceIn(0.85f, 1f)
        }
        var vx = seed.vx * drag
        var vy = if (onGroundSliding) 0f else seed.vy + SEED_GRAVITY * dt
        val minX = MeadowLanePlacer.minXForLane(lane)
        val maxX = MeadowLanePlacer.maxXForLane(lane)
        var x = seed.normX + vx * dt
        if (x < minX) {
            x = minX
            vx = abs(vx) * WALL_BOUNCE_VX_DAMPING
        } else if (x > maxX) {
            x = maxX
            vx = -abs(vx) * WALL_BOUNCE_VX_DAMPING
        }
        var y = if (onGroundSliding) lane.groundY else seed.normY + vy * dt
        var bounces = seed.bounceCount
        var settled = seed.isSettled

        if (y >= lane.groundY) {
            y = lane.groundY
            if (abs(vy) > MIN_BOUNCE_SPEED && bounces < SEED_MAX_BOUNCES) {
                vy = -abs(vy) * SEED_RESTITUTION
                vx *= GRASS_BOUNCE_VX_DAMPING
                bounces += 1
                settled = false
            } else {
                vy = 0f
                if (abs(vx) >= MIN_SLIDE_SPEED) {
                    settled = false
                } else {
                    val safeX = MeadowLanePlacer.resolveSafeX(x, lane, stage, existingSettledInLane, obstacles, cameraZoom, aspectRatio)
                    val diff = safeX - x
                    if (abs(diff) > 0.015f) {
                        x += diff.safeCoerceIn(-0.32f * dt, 0.32f * dt)
                        settled = false
                    } else {
                        x = safeX
                        vx = 0f
                        settled = true
                    }
                }
            }
        }

        return seed.copy(
            normX = x,
            normY = y,
            vx = vx,
            vy = vy,
            bounceCount = bounces,
            depthLane = lane,
            isSettled = settled,
        )
    }

    fun stepNumberBag(
        bag: NumberBagItem,
        dt: Float,
        stage: TreeStage,
        obstacles: List<MeadowObstacle>,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): NumberBagItem {
        if (bag.isDragging || (bag.isSettled && abs(bag.vx) < MIN_SLIDE_SPEED)) return bag
        val lane = bag.depthLane
        val minX = MeadowLanePlacer.minXForLane(lane)
        val maxX = MeadowLanePlacer.maxXForLane(lane)
        val onGroundSliding = bag.normY >= lane.groundY - 0.001f && abs(bag.vy) < 0.005f
        val drag = if (onGroundSliding) {
            (1f - (GROUND_SLIDE_FRICTION_PER_SEC + 1.2f) * dt).coerceIn(0.55f, 0.95f)
        } else {
            (1f - AIR_DRAG_PER_SEC * dt).coerceIn(0.85f, 1f)
        }
        var nvx = bag.vx * drag
        var nvy = if (onGroundSliding) 0f else bag.vy + BAG_GRAVITY * dt
        var nx = bag.normX + nvx * dt
        if (nx < minX) {
            nx = minX
            nvx = abs(nvx) * WALL_BOUNCE_VX_DAMPING
        } else if (nx > maxX) {
            nx = maxX
            nvx = -abs(nvx) * WALL_BOUNCE_VX_DAMPING
        }
        var ny = if (onGroundSliding) lane.groundY else bag.normY + nvy * dt
        var settled = false

        if (ny >= lane.groundY) {
            ny = lane.groundY
            if (abs(nvy) > 0.30f) {
                nvy = -abs(nvy) * BAG_RESTITUTION
                nvx *= 0.42f
            } else {
                nvy = 0f
                if (abs(nvx) >= MIN_SLIDE_SPEED) {
                    settled = false
                } else {
                    val otherObstacles = obstacles.filter { it.ownerUid != bag.uid }
                    val safeX = MeadowLanePlacer.resolveSafeX(nx, lane, stage, emptyList(), otherObstacles, cameraZoom, aspectRatio)
                    val diff = safeX - nx
                    if (abs(diff) > 0.015f) {
                        nx = (nx + diff.safeCoerceIn(-0.30f * dt, 0.30f * dt)).safeCoerceIn(minX, maxX)
                        nvx *= 0.55f
                    } else {
                        nx = safeX
                        nvx = 0f
                        settled = true
                    }
                }
            }
        }
        return bag.copy(normX = nx, normY = ny, vx = nvx, vy = nvy, isSettled = settled)
    }

    private enum class BodyKind { TOKEN, SEED, BAG }

    private class GroundBody(
        val kind: BodyKind,
        val listIndex: Int,
        val ownerUid: Long,
        val isExpression: Boolean,
        val isNumber: Boolean,
        var lane: DepthLane,
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var widthNorm: Float,
        var isSettled: Boolean,
    )

    private fun bodyWidthForLane(
        body: GroundBody,
        lane: DepthLane,
        aspectRatio: Float,
        isGentleMode: Boolean,
    ): Float = when (body.kind) {
        BodyKind.TOKEN -> MeadowLanePlacer.tokenVisualWidthNorm(
            lane = lane,
            isExpression = body.isExpression,
            aspectRatio = aspectRatio,
            tokenScale = if (isGentleMode && body.isNumber) MeadowLanePlacer.GENTLE_NUMBER_SCALE else 1.0f,
        )
        BodyKind.SEED -> MeadowLanePlacer.seedVisualWidthNorm(lane, aspectRatio = aspectRatio)
        BodyKind.BAG -> MeadowLanePlacer.bagVisualWidthNorm(lane, aspectRatio = aspectRatio)
    }

    /**
     * Resolves pairwise object-to-object and object-to-animal interactions strictly WITHIN each [DepthLane]:
     * 1. Objects on DIFFERENT layers never push each other (front layer naturally overlaps/occludes rear layers).
     * 2. Objects on the SAME layer never overlap more than 10% (`MeadowLanePlacer.MAX_SAME_LAYER_OVERLAP_FRACTION`)
     *    and never sit buried underneath same-layer animals/props.
     * 3. Dynamic impacts transfer attenuated forward velocity to the struck object and rebound lightly,
     *    strictly decaying kinetic energy until all objects glide smoothly to rest.
     * 4. If a lane becomes physically overcrowded or trapped by props, colliding objects automatically
     *    spill over to an open conflict-free slot on another depth lane.
     */
    fun resolveSameLayerObjectInteractions(
        tokens: List<DroppedToken>,
        seeds: List<DroppedSeed>,
        bags: List<NumberBagItem>,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        obstacles: List<MeadowObstacle> = emptyList(),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        isGentleMode: Boolean = false,
    ): ObjectInteractionResult {
        val bodiesByLane = DepthLane.entries.associateWith { mutableListOf<GroundBody>() }

        tokens.forEachIndexed { idx, t ->
            if (!t.isBusyInMotion && abs(t.normY - t.depthLane.groundY) < 0.085f) {
                val label = if (t.isNumber) (t.displayLabel ?: "${t.numberValue}") else t.letterChar
                val isExpr = label.length >= 3
                val scale = if (isGentleMode && t.isNumber) MeadowLanePlacer.GENTLE_NUMBER_SCALE else 1.0f
                bodiesByLane[t.depthLane]?.add(
                    GroundBody(
                        kind = BodyKind.TOKEN,
                        listIndex = idx,
                        ownerUid = t.uid,
                        isExpression = isExpr,
                        isNumber = t.isNumber,
                        lane = t.depthLane,
                        x = t.normX,
                        y = t.normY,
                        vx = t.vx,
                        vy = t.vy,
                        widthNorm = MeadowLanePlacer.tokenVisualWidthNorm(
                            lane = t.depthLane,
                            isExpression = isExpr,
                            aspectRatio = aspectRatio,
                            tokenScale = scale,
                        ),
                        isSettled = t.isSettled,
                    ),
                )
            }
        }
        seeds.forEachIndexed { idx, s ->
            if (!s.isDragging && abs(s.normY - s.depthLane.groundY) < 0.085f) {
                bodiesByLane[s.depthLane]?.add(
                    GroundBody(
                        kind = BodyKind.SEED,
                        listIndex = idx,
                        ownerUid = s.uid,
                        isExpression = false,
                        isNumber = false,
                        lane = s.depthLane,
                        x = s.normX,
                        y = s.normY,
                        vx = s.vx,
                        vy = s.vy,
                        widthNorm = MeadowLanePlacer.seedVisualWidthNorm(s.depthLane, aspectRatio = aspectRatio),
                        isSettled = s.isSettled,
                    ),
                )
            }
        }
        bags.forEachIndexed { idx, b ->
            if (!b.isDragging && abs(b.normY - b.depthLane.groundY) < 0.095f) {
                bodiesByLane[b.depthLane]?.add(
                    GroundBody(
                        kind = BodyKind.BAG,
                        listIndex = idx,
                        ownerUid = b.uid,
                        isExpression = false,
                        isNumber = false,
                        lane = b.depthLane,
                        x = b.normX,
                        y = b.normY,
                        vx = b.vx,
                        vy = b.vy,
                        widthNorm = MeadowLanePlacer.bagVisualWidthNorm(b.depthLane, aspectRatio = aspectRatio),
                        isSettled = b.isSettled,
                    ),
                )
            }
        }

        val obstaclesByLane = obstacles.groupBy { it.lane }
        var hadImpact = false

        for ((lane, laneBodies) in bodiesByLane) {
            if (laneBodies.isEmpty()) continue
            val minX = MeadowLanePlacer.minXForLane(lane)
            val maxX = MeadowLanePlacer.maxXForLane(lane)
            val trunkHalf = MeadowLanePlacer.occlusionHalfWidth(lane, stage, cameraZoom, aspectRatio)
            val laneObstacles = obstaclesByLane[lane].orEmpty()

            repeat(5) {
                laneBodies.sortBy { it.x }
                // A. Pairwise same-layer object-to-object separation & momentum transfer
                for (i in 0 until laneBodies.size - 1) {
                    val a = laneBodies[i]
                    for (j in i + 1 until laneBodies.size) {
                        val b = laneBodies[j]
                        val minDist = MeadowLanePlacer.minCenterDistanceForMaxOverlap(a.widthNorm, b.widthNorm)
                        val dx = b.x - a.x
                        if (dx >= minDist) break // Sorted by x -> no later body can overlap a

                        val n = 1f // Since sorted, b is to the right of a
                        val relApproach = (a.vx - b.vx) * n
                        if (relApproach > 0.025f) {
                            hadImpact = true
                            val softNumberSlide = (a.isNumber || b.isNumber) && maxOf(abs(a.vx), abs(b.vx)) <= 0.18f
                            val transfer = if (softNumberSlide) NUMBER_SOFT_TRANSFER_FACTOR else OBJECT_TRANSFER_FACTOR
                            val rebound = if (softNumberSlide) NUMBER_SOFT_REBOUND_FACTOR else OBJECT_REBOUND_FACTOR
                            val allowVerticalPop = !a.isNumber && !b.isNumber
                            val aSpeed = abs(a.vx)
                            val bSpeed = abs(b.vx)
                            if (aSpeed >= bSpeed) {
                                // A hits B from left -> A rebounds left lighter, B slides right with decaying momentum
                                a.vx = (-n * relApproach * rebound).safeCoerceIn(-MAX_SLIDE_SPEED, MAX_SLIDE_SPEED)
                                b.vx = (b.vx + n * relApproach * transfer).safeCoerceIn(-MAX_SLIDE_SPEED, MAX_SLIDE_SPEED)
                                if (allowVerticalPop && relApproach > 0.18f && b.y >= lane.groundY - 0.002f) {
                                    b.vy = minOf(b.vy, -0.10f)
                                }
                            } else {
                                // B hits A from right -> B rebounds right lighter, A slides left with decaying momentum
                                b.vx = (n * relApproach * rebound).safeCoerceIn(-MAX_SLIDE_SPEED, MAX_SLIDE_SPEED)
                                a.vx = (a.vx - n * relApproach * transfer).safeCoerceIn(-MAX_SLIDE_SPEED, MAX_SLIDE_SPEED)
                                if (allowVerticalPop && relApproach > 0.18f && a.y >= lane.groundY - 0.002f) {
                                    a.vy = minOf(a.vy, -0.10f)
                                }
                            }
                            a.isSettled = false
                            b.isSettled = false
                        }

                        // Strictly enforce <= 10% overlap separation on the same lane with deadzone to stop micro-jitter
                        val penetration = (minDist - dx).coerceAtLeast(0f)
                        if (penetration > 0.003f) {
                            var nextA = a.x - penetration * 0.5f
                            var nextB = b.x + penetration * 0.5f
                            if (nextA < minX) {
                                val overflow = minX - nextA
                                nextA = minX
                                nextB = (nextB + overflow).coerceAtMost(maxX)
                            } else if (nextB > maxX) {
                                val overflow = nextB - maxX
                                nextB = maxX
                                nextA = (nextA - overflow).coerceAtLeast(minX)
                            }
                            // Avoid pushing either body into the tree trunk occlusion band on rear lanes,
                            // spilling any clamped displacement to the partner body to preserve <= 10% overlap.
                            if (trunkHalf > 0f) {
                                val leftTrunk = 0.50f - trunkHalf
                                val rightTrunk = 0.50f + trunkHalf
                                if (nextA in leftTrunk..rightTrunk) {
                                    if (a.x <= 0.50f) {
                                        nextA = (leftTrunk - 0.01f).coerceAtLeast(minX)
                                    } else {
                                        nextA = (rightTrunk + 0.01f).coerceAtMost(maxX)
                                        if (nextB - nextA < minDist) {
                                            nextB = (nextA + minDist).coerceAtMost(maxX)
                                        }
                                    }
                                }
                                if (nextB in leftTrunk..rightTrunk) {
                                    if (b.x >= 0.50f) {
                                        nextB = (rightTrunk + 0.01f).coerceAtMost(maxX)
                                    } else {
                                        nextB = (leftTrunk - 0.01f).coerceAtLeast(minX)
                                        if (nextB - nextA < minDist) {
                                            nextA = (nextB - minDist).coerceAtLeast(minX)
                                        }
                                    }
                                }
                            }
                            a.x = nextA
                            b.x = nextB
                        }
                    }
                }

                // B. Same-layer animal & prop obstacle clearance
                if (laneObstacles.isNotEmpty()) {
                    for (body in laneBodies) {
                        for (obs in laneObstacles) {
                            if (obs.ownerUid != null && obs.ownerUid == body.ownerUid) continue
                            val minClear = body.widthNorm * 0.5f + obs.halfWidth * 0.85f
                            val delta = body.x - obs.normX
                            if (abs(delta) < minClear) {
                                val pushDir = when {
                                    delta > 0.002f -> 1f
                                    delta < -0.002f -> -1f
                                    body.x <= (minX + maxX) * 0.5f -> 1f
                                    else -> -1f
                                }
                                var pushed = (obs.normX + pushDir * (minClear + 0.008f)).safeCoerceIn(minX, maxX)
                                if (trunkHalf > 0f && pushed in (0.50f - trunkHalf)..(0.50f + trunkHalf)) {
                                    pushed = if (pushDir > 0f) {
                                        (0.50f + trunkHalf + 0.012f).coerceAtMost(maxX)
                                    } else {
                                        (0.50f - trunkHalf - 0.012f).coerceAtLeast(minX)
                                    }
                                }
                                val moveDist = abs(pushed - body.x)
                                if (moveDist > 0.003f) {
                                    body.x = pushed
                                    if (moveDist > 0.010f) {
                                        body.isSettled = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // C. Crowded-lane spillover pass: if any body STILL overlaps a same-layer sibling by >10%
        //    or remains trapped under a same-layer animal obstacle, smoothly migrate it to an open
        //    conflict-free slot on another depth lane.
        val occupiedByLane = DepthLane.entries.associateWith { lane ->
            bodiesByLane[lane].orEmpty().map { it.x to it.widthNorm }.toMutableList()
        }
        val migratedBodies = mutableListOf<Pair<GroundBody, DepthLane>>()

        for (lane in DepthLane.entries) {
            val laneBodies = bodiesByLane[lane] ?: continue
            if (laneBodies.isEmpty()) continue
            laneBodies.sortBy { it.x }
            val laneObstacles = obstaclesByLane[lane].orEmpty()
            val alreadyMigrated = mutableSetOf<GroundBody>()

            for (i in laneBodies.indices) {
                val body = laneBodies[i]
                if (body in alreadyMigrated) continue

                val hasSiblingOverlap = (0 until i).any { prevIdx ->
                    val prev = laneBodies[prevIdx]
                    if (prev in alreadyMigrated) return@any false
                    val minDist = MeadowLanePlacer.minCenterDistanceForMaxOverlap(prev.widthNorm, body.widthNorm)
                    abs(body.x - prev.x) < minDist - 0.014f
                }
                val trappedUnderObstacle = laneObstacles.any { obs ->
                    if (obs.ownerUid != null && obs.ownerUid == body.ownerUid) return@any false
                    abs(body.x - obs.normX) < body.widthNorm * 0.38f + obs.halfWidth * 0.55f
                }

                if (hasSiblingOverlap || trappedUnderObstacle) {
                    val slot = MeadowLanePlacer.findOpenSlotAcrossLanes(
                        preferredX = body.x,
                        itemWidthNormAtLane = { candidateLane -> bodyWidthForLane(body, candidateLane, aspectRatio, isGentleMode) },
                        existingByLane = occupiedByLane,
                        obstacles = obstacles.filter { it.ownerUid == null || it.ownerUid != body.ownerUid },
                        stage = stage,
                        cameraZoom = cameraZoom,
                        excludeLane = lane,
                        aspectRatio = aspectRatio,
                        allowedLanes = if (isGentleMode && body.kind == BodyKind.TOKEN && body.isNumber) {
                            MeadowLanePlacer.GENTLE_NUMBER_LANES
                        } else {
                            DepthLane.entries
                        },
                    )
                    if (slot != null) {
                        val (targetLane, targetX) = slot
                        val newWidth = bodyWidthForLane(body, targetLane, aspectRatio, isGentleMode)
                        occupiedByLane[lane]?.removeFirstOrNull { (ox, _) -> abs(ox - body.x) < 0.0005f }
                        occupiedByLane[targetLane]?.add(targetX to newWidth)
                        body.lane = targetLane
                        body.x = targetX
                        body.y = targetLane.groundY
                        if (body.isNumber) {
                            body.vx = 0f
                            body.vy = 0f
                            body.isSettled = true
                        } else {
                            body.vy = minOf(body.vy, -0.10f)
                            body.isSettled = false
                        }
                        body.widthNorm = newWidth
                        alreadyMigrated.add(body)
                        migratedBodies.add(body to targetLane)
                    }
                }
            }
        }

        val outTokens = tokens.toMutableList()
        val outSeeds = seeds.toMutableList()
        val outBags = bags.toMutableList()
        for (laneBodies in bodiesByLane.values) {
            for (body in laneBodies) {
                when (body.kind) {
                    BodyKind.TOKEN -> {
                        val orig = outTokens[body.listIndex]
                        outTokens[body.listIndex] = orig.copy(
                            depthLane = body.lane,
                            normX = body.x,
                            normY = body.y,
                            vx = body.vx,
                            vy = body.vy,
                            isSettled = body.isSettled,
                        )
                    }
                    BodyKind.SEED -> {
                        val orig = outSeeds[body.listIndex]
                        outSeeds[body.listIndex] = orig.copy(
                            depthLane = body.lane,
                            normX = body.x,
                            normY = body.y,
                            vx = body.vx,
                            vy = body.vy,
                            isSettled = body.isSettled,
                        )
                    }
                    BodyKind.BAG -> {
                        val orig = outBags[body.listIndex]
                        outBags[body.listIndex] = orig.copy(
                            depthLane = body.lane,
                            normX = body.x,
                            normY = body.y,
                            vx = body.vx,
                            vy = body.vy,
                            isSettled = body.isSettled,
                        )
                    }
                }
            }
        }

        return ObjectInteractionResult(
            tokens = outTokens,
            seeds = outSeeds,
            bags = outBags,
            hadImpact = hadImpact,
        )
    }

    private inline fun <T> MutableList<T>.removeFirstOrNull(predicate: (T) -> Boolean): T? {
        val idx = indexOfFirst(predicate)
        return if (idx >= 0) removeAt(idx) else null
    }
}
