package com.example.model.stone

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Module: SnailTraceEngine
 *
 * Continuous arc-length (`0.0 -> 1.0`) tracing engine for "Ốc sên dọn cỏ trên tảng đá":
 * 1. Preprocesses target digit waypoints into [ArcLengthPath] segments with cumulative progress spans.
 * 2. Projects child finger drags onto the forward segment window within a generous tolerance corridor,
 *    clamping progress advancement per update so fast swipes never skip strokes or self-intersections.
 * 3. Preserves exact `currentProgress` when the finger lifts so dragging resumes seamlessly.
 * 4. Places grass tufts at progress milestones (`0.05..0.95`) offset slightly to both edges of the crack,
 *    clearing each tuft once `currentProgress` passes its milestone + buffer, emitting fluttering leaf particles.
 */
object SnailTraceEngine {

    /** Generous touch grab radius around snail/upcoming path in normalized stone space. */
    const val SNAIL_GRAB_RADIUS_NORM: Float = 0.24f

    /** Generous drag corridor tolerance suitable for young children's fingers. */
    const val DRAG_CORRIDOR_RADIUS_NORM: Float = 0.23f

    /** Bounded forward search window in normalized progress (`0.0..1.0`) to prevent crossing skips (4, 8, 6, 9). */
    const val FORWARD_SEARCH_WINDOW_PROGRESS: Float = 0.14f

    /** Maximum progress advance allowed per drag update/frame to prevent jumping over strokes on fast swipes. */
    const val MAX_PROGRESS_ADVANCE_PER_STEP: Float = 0.048f

    /** Small buffer past a grass tuft's progress milestone so the snail's head visibly crosses it before clearing. */
    const val GRASS_CLEAR_PROGRESS_BUFFER: Float = 0.014f

    /** Gentle finish snap threshold near the end of the stroke so children don't get stuck at 98%. */
    const val COMPLETION_SNAP_PROGRESS: Float = 0.968f

    /** Duration (seconds) the completed glowing number celebrates on the stone before zoom-out. */
    const val CELEBRATION_DURATION_SEC: Float = 1.05f

    /** Duration (seconds) fresh grass tufts sprout with a gentle bounce when switching digits in Free Play. */
    const val GRASS_SPROUT_DURATION_SEC: Float = 0.25f

    /** Ultra-slow autonomous crawl speed (`0.015` progress/sec, ~66s full digit) so snail visibly lives & creeps forward. */
    const val AUTO_CRAWL_BASE_SPEED: Float = 0.015f

    /** Decelerate over `0.84..0.92` and pause strictly at `0.92` so the child always completes the final stroke. */
    const val AUTO_CRAWL_DECEL_START_PROGRESS: Float = 0.84f
    const val AUTO_CRAWL_STOP_PROGRESS: Float = 0.92f

    /** Seconds without child touch before the wordless gliding visual guide reappears along the upcoming stroke. */
    const val IDLE_HINT_DELAY_SEC: Float = 2.6f

    /** Time constant (seconds) so the snail smoothly trails ~1.1–1.8s behind the player's finger. */
    const val SNAIL_FOLLOW_LAG_TAU_SEC: Float = 1.15f

    /** Minimum snail catch-up speed while finger is still dragging slowly (keeps ~1.15s lag instead of catching up). */
    const val SNAIL_FOLLOW_DRAG_MIN_SPEED: Float = 0.06f

    /** Minimum snail catch-up speed once finger pauses/finishes so the remaining gap closes in ~1.1–1.6s. */
    const val SNAIL_FOLLOW_SETTLE_MIN_SPEED: Float = 0.34f

    /** Maximum snail catch-up speed on very fast swipes so the snail always trails visibly behind (~1.4–1.9s). */
    const val SNAIL_FOLLOW_MAX_SPEED: Float = 0.78f

    data class GrassTuft(
        val id: Int,
        val normPos: NormalizedPoint,
        val pathIndex: Int,
        /** Normalized progress milestone in [0.05..0.95] at which this tuft sits along the digit. */
        val progressMilestone: Float,
        val arcFraction: Float = progressMilestone,
        val seed: Int,
        val scale: Float,
        val tiltRad: Float,
        val isEaten: Boolean = false,
        /** 0f = full intact tuft, animates smoothly to 1f when cleared (scale shrink + opacity fade). */
        val eatAnimProgress: Float = 0f,
    )

    data class LeafParticle(
        val id: Int,
        val x: Float,
        val y: Float,
        val vx: Float,
        val vy: Float,
        val rotationRad: Float,
        val angularVelocity: Float,
        val sizeNorm: Float,
        val colorVariant: Int,
        val ageSec: Float = 0f,
        val maxLifeSec: Float = 0.65f,
    ) {
        val alpha: Float
            get() = (1f - (ageSec / maxLifeSec).coerceIn(0f, 1f))
    }

    data class SparkleParticle(
        val id: Int,
        val x: Float,
        val y: Float,
        val vx: Float,
        val vy: Float,
        val radiusNorm: Float,
        val ageSec: Float = 0f,
        val maxLifeSec: Float = 0.9f,
        val isGold: Boolean = true,
    ) {
        val alpha: Float
            get() = (1f - (ageSec / maxLifeSec).coerceIn(0f, 1f))
    }

    data class TraceState(
        val digit: Int = 2,
        /** Arc-length parameterized polyline (`0.0 -> 1.0`) for smooth velocity & exact interpolation. */
        val arcPath: ArcLengthPath = NUMBER_PATHS.arcLengthPathFor(2),
        /** Raw waypoints directly from NUMBER_PATHS[digit]. */
        val waypoints: List<NormalizedPoint> = emptyList(),
        /** Evenly-sampled dense points derived from [arcPath] (kept for external callers/tests). */
        val densePoints: List<NormalizedPoint> = emptyList(),
        /** Cumulative arc length at each dense point. */
        val cumulativeArcLengths: List<Float> = emptyList(),
        val totalArcLength: Float = 1f,
        /** Primary continuous normalized progress of the snail along the digit in `0.0f..1.0f` (trails 1~2s behind finger). */
        val currentProgress: Float = 0f,
        /** Target progress traced ahead by the player's finger in `0.0f..1.0f` (monotonic non-decreasing). */
        val fingerTargetProgress: Float = 0f,
        /** Nearest dense-point index synced to [currentProgress]. */
        val currentDenseIndex: Int = 0,
        /** Exact interpolated snail position in normalized stone-trace space. */
        val snailPos: NormalizedPoint = NormalizedPoint(0.5f, 0.5f),
        /** Smooth tangent heading angle in radians along the current path segment. */
        val snailHeadingRad: Float = 0f,
        /** Crawl animation phase (advances proportionally to real arc length traveled). */
        val crawlPhase: Float = 0f,
        val isDragging: Boolean = false,
        val isCompleted: Boolean = false,
        val isCelebrating: Boolean = false,
        val celebrationElapsedSec: Float = 0f,
        val grassTufts: List<GrassTuft> = emptyList(),
        val leafParticles: List<LeafParticle> = emptyList(),
        val sparkleParticles: List<SparkleParticle> = emptyList(),
        val nextParticleId: Int = 1,
        /** Elapsed seconds of the 0.25s fresh grass sprouting bounce when loading a new digit. */
        val grassSproutElapsedSec: Float = GRASS_SPROUT_DURATION_SEC,
        /** Seconds since last finger interaction (drives wordless visual hint appearance & glide cycle). */
        val idleHintTimerSec: Float = 0f,
        /** True on freshly loaded digit so wordless visual guide plays gently right away, hides on first touch. */
        val showInitialGuideHint: Boolean = true,
        /** Continuous living inchworm pulse phase (radians) during slow autonomous crawling. */
        val autoCrawlPulseRad: Float = 0f,
        /** True while the snail is actively creeping forward on its own (not dragged, < 0.92 progress). */
        val isAutoCrawling: Boolean = false,
    ) {
        val progressFraction: Float
            get() = if (isCompleted) 1f else currentProgress.coerceIn(0f, 1f)

        val fingerProgressFraction: Float
            get() = if (isCompleted) 1f else max(currentProgress, fingerTargetProgress).coerceIn(0f, 1f)

        val isFingerCompleted: Boolean
            get() = isCompleted || fingerTargetProgress >= 0.999f

        val grassSproutProgress: Float
            get() = (grassSproutElapsedSec / GRASS_SPROUT_DURATION_SEC).coerceIn(0f, 1f)

        val isVisualGuideHintActive: Boolean
            get() = !isCompleted && !isCelebrating && !isDragging &&
                fingerTargetProgress <= currentProgress + 0.01f &&
                (showInitialGuideHint || idleHintTimerSec >= IDLE_HINT_DELAY_SEC)

        val guideHintCycleSec: Float
            get() = if (showInitialGuideHint) {
                idleHintTimerSec
            } else {
                (idleHintTimerSec - IDLE_HINT_DELAY_SEC).coerceAtLeast(0f)
            }

        val eatenTuftCount: Int
            get() = grassTufts.count { it.isEaten }

        val nextGuidePoint: NormalizedPoint?
            get() {
                if (arcPath.segments.isEmpty() || isCompleted) return null
                val lookAheadProgress = (fingerProgressFraction + 0.055f).coerceAtMost(1f)
                return arcPath.sampleAt(lookAheadProgress).position
            }
    }

    data class DragUpdateResult(
        val nextState: TraceState,
        val ateGrassCount: Int = 0,
        val justCompletedDigit: Boolean = false,
    )

    data class TickResult(
        val nextState: TraceState,
        val celebrationJustFinished: Boolean = false,
        val autoAteGrassCount: Int = 0,
        val playerChaseAteCount: Int = 0,
        val justCompletedDigit: Boolean = false,
    )

    fun createForDigit(
        digit: Int,
        animateGrassSprout: Boolean = false,
    ): TraceState {
        val safeDigit = digit.coerceIn(0, 20)
        val arcPath = NUMBER_PATHS.arcLengthPathFor(safeDigit)
        val waypoints = arcPath.waypoints
        val dense = NUMBER_PATHS.densePathFor(safeDigit, stepLength = 0.022f)
        val cumLengths = ArrayList<Float>(dense.size)
        var acc = 0f
        for (i in dense.indices) {
            if (i > 0) acc += dist(dense[i - 1], dense[i])
            cumLengths.add(acc)
        }
        val totalLen = arcPath.totalLength.coerceAtLeast(0.001f)

        // Generate grass tufts strictly along progress milestones [0.05..0.95], offset gently to both edges of the crack
        val tuftCount = ((totalLen / 0.115f).roundToInt()).coerceIn(13, if (safeDigit >= 10) 24 else 20)
        val minMilestone = 0.05f
        val maxMilestone = 0.95f
        val tufts = ArrayList<GrassTuft>(tuftCount)
        val rng = Random(safeDigit * 997 + 17)

        for (i in 0 until tuftCount) {
            val frac = if (tuftCount > 1) i / (tuftCount - 1).toFloat() else 0.5f
            val milestone = minMilestone + (maxMilestone - minMilestone) * frac
            val sample = arcPath.sampleAt(milestone)

            // Perpendicular unit normal to the fissure for natural alternating edge placement
            val normalX = -sin(sample.angleRad)
            val normalY = cos(sample.angleRad)
            val side = if (i % 2 == 0) 1f else -1f
            val lateralDist = 0.008f + rng.nextFloat() * 0.015f
            val alongJitter = (rng.nextFloat() - 0.5f) * 0.006f
            val tangentX = cos(sample.angleRad)
            val tangentY = sin(sample.angleRad)

            val tuftX = (sample.position.x + normalX * side * lateralDist + tangentX * alongJitter)
                .coerceIn(0.06f, 0.94f)
            val tuftY = (sample.position.y + normalY * side * lateralDist + tangentY * alongJitter)
                .coerceIn(0.06f, 0.94f)
            val syncedIdx = (milestone * dense.lastIndex.coerceAtLeast(0)).roundToInt()

            tufts.add(
                GrassTuft(
                    id = i + 1,
                    normPos = NormalizedPoint(tuftX, tuftY),
                    pathIndex = syncedIdx,
                    progressMilestone = milestone,
                    arcFraction = milestone,
                    seed = rng.nextInt(10_000),
                    scale = 0.85f + rng.nextFloat() * 0.34f,
                    tiltRad = side * (0.10f + rng.nextFloat() * 0.24f),
                ),
            )
        }

        val initialSample = arcPath.sampleAt(0f)
        return TraceState(
            digit = safeDigit,
            arcPath = arcPath,
            waypoints = waypoints,
            densePoints = dense,
            cumulativeArcLengths = cumLengths,
            totalArcLength = totalLen,
            currentProgress = 0f,
            fingerTargetProgress = 0f,
            currentDenseIndex = 0,
            snailPos = initialSample.position,
            snailHeadingRad = initialSample.angleRad,
            grassTufts = tufts,
            grassSproutElapsedSec = if (animateGrassSprout) 0f else GRASS_SPROUT_DURATION_SEC,
            idleHintTimerSec = 0f,
            showInitialGuideHint = true,
            autoCrawlPulseRad = 0f,
            isAutoCrawling = false,
        )
    }

    /**
     * Begins dragging if the child's finger lands within the wide grab radius around the snail,
     * the current finger trace head, or near the immediately upcoming segment tip.
     */
    fun onPointerDown(state: TraceState, touchNorm: NormalizedPoint): TraceState {
        if (state.isCompleted || state.isCelebrating || state.isFingerCompleted || state.arcPath.segments.isEmpty()) {
            return if (state.showInitialGuideHint || state.idleHintTimerSec > 0f) {
                state.copy(showInitialGuideHint = false, idleHintTimerSec = 0f)
            } else {
                state
            }
        }
        val distToSnail = dist(touchNorm, state.snailPos)
        val fingerHeadPos = state.arcPath.sampleAt(state.fingerProgressFraction).position
        val distToFingerHead = dist(touchNorm, fingerHeadPos)
        val nextPoint = state.nextGuidePoint
        val distToNext = if (nextPoint != null) dist(touchNorm, nextPoint) else Float.MAX_VALUE
        val grabbed = distToSnail <= SNAIL_GRAB_RADIUS_NORM ||
            distToFingerHead <= SNAIL_GRAB_RADIUS_NORM ||
            distToNext <= SNAIL_GRAB_RADIUS_NORM * 0.90f
        return if (grabbed) {
            state.copy(
                isDragging = true,
                isAutoCrawling = false,
                showInitialGuideHint = false,
                idleHintTimerSec = 0f,
            )
        } else if (state.showInitialGuideHint || state.idleHintTimerSec > 0f) {
            state.copy(
                showInitialGuideHint = false,
                idleHintTimerSec = 0f,
            )
        } else {
            state
        }
    }

    /**
     * Projects [touchNorm] onto the upcoming [ArcLengthPath] segments inside [FORWARD_SEARCH_WINDOW_PROGRESS],
     * advances [TraceState.currentProgress] smoothly within [maxProgressStep] to prevent skipping,
     * interpolates exact snail position/heading, and clears passed grass tufts with particle bursts.
     */
    fun onPointerMove(
        state: TraceState,
        touchNorm: NormalizedPoint,
        maxProgressStep: Float = MAX_PROGRESS_ADVANCE_PER_STEP,
    ): DragUpdateResult {
        if (!state.isDragging || state.isCompleted || state.isCelebrating || state.isFingerCompleted || state.arcPath.segments.isEmpty()) {
            return DragUpdateResult(state)
        }

        val curFinger = max(state.fingerTargetProgress, state.currentProgress).coerceIn(0f, 1f)
        val searchEnd = (curFinger + FORWARD_SEARCH_WINDOW_PROGRESS).coerceAtMost(1f)
        val clampedMaxStep = maxProgressStep.coerceIn(0.01f, 0.12f)

        // Find the closest continuous point along forward path segments within [curFinger..searchEnd]
        var bestDist = Float.MAX_VALUE
        var bestCandidateProgress = curFinger
        var foundWithinCorridor = false

        for (seg in state.arcPath.segments) {
            if (seg.endProgress < curFinger) continue
            if (seg.startProgress > searchEnd) break

            val minT = ((curFinger - seg.startProgress) / seg.progressSpan).coerceIn(0f, 1f)
            val maxT = ((searchEnd - seg.startProgress) / seg.progressSpan).coerceIn(minT, 1f)

            val projT = projectPointOntoSegmentT(touchNorm, seg.start, seg.end).coerceIn(minT, maxT)
            val projPt = seg.pointAtLocalT(projT)
            val d = dist(touchNorm, projPt)
            val candProg = (seg.startProgress + projT * seg.progressSpan).coerceIn(curFinger, searchEnd)

            // Prefer strictly closer point (with tiny bias favoring forward progression on ties)
            if (d <= DRAG_CORRIDOR_RADIUS_NORM && (d < bestDist - 0.002f || (d <= bestDist + 0.008f && candProg > bestCandidateProgress))) {
                bestDist = d
                bestCandidateProgress = candProg
                foundWithinCorridor = true
            }
        }

        if (!foundWithinCorridor || bestCandidateProgress <= curFinger + 0.0005f) {
            return DragUpdateResult(state)
        }

        // Clamp advancement per update/frame so fast swipes smoothly glide instead of teleporting across strokes
        var nextFinger = min(bestCandidateProgress, curFinger + clampedMaxStep).coerceIn(curFinger, 1f)

        // Gentle completion snap when near the finish and finger is close to the endpoint
        val endPoint = state.arcPath.sampleAt(1f).position
        if (nextFinger >= COMPLETION_SNAP_PROGRESS && dist(touchNorm, endPoint) <= DRAG_CORRIDOR_RADIUS_NORM * 1.15f) {
            nextFinger = 1f
        }

        if (nextFinger <= curFinger + 0.0004f) {
            return DragUpdateResult(state)
        }

        val fingerFinished = nextFinger >= 0.999f
        val finalFinger = if (fingerFinished) 1f else nextFinger

        // Finger advances ahead; the snail smoothly crawls 1~2s behind inside step(dt)
        val nextState = state.copy(
            fingerTargetProgress = finalFinger,
            isDragging = !fingerFinished,
            idleHintTimerSec = 0f,
            showInitialGuideHint = false,
            isAutoCrawling = false,
        )
        return DragUpdateResult(
            nextState = nextState,
            ateGrassCount = 0,
            justCompletedDigit = false,
        )
    }

    /**
     * Releases the active drag while strictly preserving [TraceState.currentProgress] and cleared grass
     * so the next touch resumes seamlessly from the exact same spot.
     */
    fun onPointerUp(state: TraceState): TraceState =
        if (state.isDragging) state.copy(isDragging = false, idleHintTimerSec = 0f) else state

    /**
     * Advances particle physics, eaten grass shrink/fade animation, 0.25s grass sprout timer,
     * wordless idle guide timer, ultra-slow living autonomous snail crawl (stopping at `0.92` progress),
     * and the completion glow timer.
     */
    fun step(
        state: TraceState,
        dtSec: Float,
        allowAutoCrawl: Boolean = false,
    ): TickResult {
        val dt = dtSec.coerceIn(0f, 0.05f)

        var curProgress = state.currentProgress
        var curFingerProgress = max(state.fingerTargetProgress, curProgress).coerceIn(0f, 1f)
        var curDenseIdx = state.currentDenseIndex
        var curSnailPos = state.snailPos
        var curSnailHeading = state.snailHeadingRad
        var curCrawlPhase = state.crawlPhase
        var curAutoPulseRad = state.autoCrawlPulseRad
        var curIsAutoCrawling = false
        var curIdleHintTimer = state.idleHintTimerSec
        val curShowInitialHint = state.showInitialGuideHint
        var particleId = state.nextParticleId
        var autoAteCount = 0
        var playerChaseAteCount = 0
        var justCompletedNow = false
        var nextIsCompleted = state.isCompleted
        var nextIsCelebrating = state.isCelebrating
        var nextCelebElapsed = state.celebrationElapsedSec
        var nextIsDragging = state.isDragging

        var workingTufts = state.grassTufts
        val extraLeaves = ArrayList<LeafParticle>(12)
        val extraSparkles = ArrayList<SparkleParticle>(10)

        fun clearPassedGrassTufts(targetProgress: Float, isFinish: Boolean): Int {
            var eatenNow = 0
            var anyChanged = false
            workingTufts = workingTufts.map { tuft ->
                val passed = targetProgress >= (tuft.progressMilestone + GRASS_CLEAR_PROGRESS_BUFFER)
                if (!tuft.isEaten && (passed || isFinish)) {
                    anyChanged = true
                    eatenNow++
                    val rng = Random(tuft.seed + (targetProgress * 1000f).roundToInt() * 31)
                    val leafBurst = 4 + (tuft.id % 2)
                    for (k in 0 until leafBurst) {
                        val angle = (rng.nextFloat() * 2f * PI).toFloat()
                        val speed = 0.13f + rng.nextFloat() * 0.22f
                        extraLeaves.add(
                            LeafParticle(
                                id = particleId++,
                                x = tuft.normPos.x,
                                y = tuft.normPos.y,
                                vx = cos(angle) * speed,
                                vy = sin(angle) * speed - 0.09f,
                                rotationRad = rng.nextFloat() * (2f * PI).toFloat(),
                                angularVelocity = (rng.nextFloat() - 0.5f) * 11f,
                                sizeNorm = 0.017f + rng.nextFloat() * 0.015f,
                                colorVariant = k % 3,
                                maxLifeSec = 0.48f + rng.nextFloat() * 0.26f,
                            ),
                        )
                    }
                    extraSparkles.add(
                        SparkleParticle(
                            id = particleId++,
                            x = tuft.normPos.x,
                            y = tuft.normPos.y,
                            vx = (rng.nextFloat() - 0.5f) * 0.07f,
                            vy = -0.05f - rng.nextFloat() * 0.08f,
                            radiusNorm = 0.011f + rng.nextFloat() * 0.008f,
                            maxLifeSec = 0.60f + rng.nextFloat() * 0.28f,
                            isGold = true,
                        ),
                    )
                    tuft.copy(isEaten = true, eatAnimProgress = 0.04f)
                } else {
                    tuft
                }
            }
            if (!anyChanged) {
                workingTufts = state.grassTufts
            }
            return eatenNow
        }

        // 1. Snail smoothly chases behind the player's finger (~1~2s lag) whenever fingerTargetProgress > currentProgress
        val chaseGap = (curFingerProgress - curProgress).coerceAtLeast(0f)
        if (!nextIsCompleted && !nextIsCelebrating && state.arcPath.segments.isNotEmpty() && chaseGap > 1e-5f) {
            curIdleHintTimer = 0f
            val minSpeed = if (state.isDragging && !state.isFingerCompleted) {
                SNAIL_FOLLOW_DRAG_MIN_SPEED
            } else {
                SNAIL_FOLLOW_SETTLE_MIN_SPEED
            }
            val chaseSpeed = (chaseGap / SNAIL_FOLLOW_LAG_TAU_SEC).coerceIn(minSpeed, SNAIL_FOLLOW_MAX_SPEED)
            val nextProg = (curProgress + chaseSpeed * dt).coerceAtMost(curFingerProgress)
            val deltaProg = (nextProg - curProgress).coerceAtLeast(0f)
            if (deltaProg > 1e-6f) {
                val sample = state.arcPath.sampleAt(nextProg)
                val finishedNow = curFingerProgress >= 0.999f && nextProg >= 0.998f
                curProgress = if (finishedNow) 1f else nextProg
                if (state.densePoints.isNotEmpty()) {
                    curDenseIdx = (curProgress * state.densePoints.lastIndex)
                        .roundToInt()
                        .coerceIn(0, state.densePoints.lastIndex)
                }
                curSnailPos = sample.position
                curSnailHeading = blendAngleRad(curSnailHeading, sample.angleRad, (dt * 12f).coerceIn(0.14f, 0.58f))
                curCrawlPhase += deltaProg * state.totalArcLength * 30f
                playerChaseAteCount = clearPassedGrassTufts(curProgress, finishedNow)

                if (finishedNow) {
                    justCompletedNow = true
                    nextIsCompleted = true
                    nextIsCelebrating = true
                    nextCelebElapsed = 0f
                    nextIsDragging = false
                    val burstRng = Random(state.digit * 773 + 91)
                    val burstCount = 16
                    for (i in 0 until burstCount) {
                        val p = i / (burstCount - 1).toFloat()
                        val pt = state.arcPath.sampleAt(p).position
                        val ang = (burstRng.nextFloat() * 2f * PI).toFloat()
                        val spd = 0.10f + burstRng.nextFloat() * 0.22f
                        extraSparkles.add(
                            SparkleParticle(
                                id = particleId++,
                                x = pt.x,
                                y = pt.y,
                                vx = cos(ang) * spd,
                                vy = sin(ang) * spd,
                                radiusNorm = 0.013f + burstRng.nextFloat() * 0.012f,
                                maxLifeSec = 0.85f + burstRng.nextFloat() * 0.35f,
                                isGold = i % 2 == 0,
                            ),
                        )
                    }
                }
            }
        } else if (allowAutoCrawl && !state.isDragging && !nextIsCompleted && !nextIsCelebrating && state.arcPath.segments.isNotEmpty()) {
            // 2. Caught up to finger & idle -> ultra-slow living autonomous snail creep (stops at 0.92)
            curIdleHintTimer += dt
            if (curProgress < AUTO_CRAWL_STOP_PROGRESS) {
                curAutoPulseRad += dt * 2.55f
                val decelFactor = if (curProgress <= AUTO_CRAWL_DECEL_START_PROGRESS) {
                    1f
                } else {
                    ((AUTO_CRAWL_STOP_PROGRESS - curProgress) /
                        (AUTO_CRAWL_STOP_PROGRESS - AUTO_CRAWL_DECEL_START_PROGRESS))
                        .coerceIn(0f, 1f)
                }
                val livingPulseMul = 1f + 0.30f * sin(curAutoPulseRad)
                val stepProg = (AUTO_CRAWL_BASE_SPEED * decelFactor * livingPulseMul * dt).coerceAtLeast(0f)
                val nextProg = (curProgress + stepProg).coerceAtMost(AUTO_CRAWL_STOP_PROGRESS)
                if (nextProg > curProgress + 1e-6f) {
                    curIsAutoCrawling = true
                    val movedArcLen = (nextProg - curProgress) * state.totalArcLength
                    curProgress = nextProg
                    curFingerProgress = max(curFingerProgress, curProgress)
                    if (state.densePoints.isNotEmpty()) {
                        curDenseIdx = (curProgress * state.densePoints.lastIndex)
                            .roundToInt()
                            .coerceIn(0, state.densePoints.lastIndex)
                    }
                    val sample = state.arcPath.sampleAt(curProgress)
                    curSnailPos = sample.position
                    curSnailHeading = blendAngleRad(curSnailHeading, sample.angleRad, (dt * 7.5f).coerceIn(0.08f, 0.45f))
                    curCrawlPhase += movedArcLen * 28f + dt * 1.4f
                    autoAteCount = clearPassedGrassTufts(curProgress, false)
                }
            } else {
                curAutoPulseRad += dt * 1.45f
            }
        } else if (state.isDragging) {
            curIdleHintTimer = 0f
        }

        val nextTufts = if (workingTufts.any { it.isEaten && it.eatAnimProgress < 1f }) {
            workingTufts.map { tuft ->
                if (tuft.isEaten && tuft.eatAnimProgress < 1f) {
                    tuft.copy(eatAnimProgress = (tuft.eatAnimProgress + dt * 5.2f).coerceAtMost(1f))
                } else {
                    tuft
                }
            }
        } else {
            workingTufts
        }

        val nextLeaves = buildList {
            for (p in state.leafParticles) {
                val nextAge = p.ageSec + dt
                if (nextAge < p.maxLifeSec) {
                    add(
                        p.copy(
                            x = p.x + p.vx * dt,
                            y = p.y + p.vy * dt,
                            vx = p.vx * (1f - dt * 2.2f),
                            vy = p.vy + 0.42f * dt,
                            rotationRad = p.rotationRad + p.angularVelocity * dt,
                            ageSec = nextAge,
                        ),
                    )
                }
            }
            addAll(extraLeaves)
        }.takeLast(52)

        val nextSparkles = buildList {
            for (s in state.sparkleParticles) {
                val nextAge = s.ageSec + dt
                if (nextAge < s.maxLifeSec) {
                    add(
                        s.copy(
                            x = s.x + s.vx * dt,
                            y = s.y + s.vy * dt,
                            vx = s.vx * (1f - dt * 1.8f),
                            vy = s.vy * (1f - dt * 1.8f),
                            ageSec = nextAge,
                        ),
                    )
                }
            }
            addAll(extraSparkles)
        }.takeLast(56)

        var finishedNow = false
        if (nextIsCelebrating && !justCompletedNow) {
            nextCelebElapsed += dt
            if (nextCelebElapsed >= CELEBRATION_DURATION_SEC) {
                nextIsCelebrating = false
                finishedNow = true
            }
        }

        val nextGrassSproutSec = (state.grassSproutElapsedSec + dt).coerceAtMost(GRASS_SPROUT_DURATION_SEC)

        return TickResult(
            nextState = state.copy(
                currentProgress = curProgress,
                fingerTargetProgress = curFingerProgress,
                currentDenseIndex = curDenseIdx,
                snailPos = curSnailPos,
                snailHeadingRad = curSnailHeading,
                crawlPhase = curCrawlPhase,
                isDragging = nextIsDragging,
                grassTufts = nextTufts,
                leafParticles = nextLeaves,
                sparkleParticles = nextSparkles,
                nextParticleId = particleId,
                isCompleted = nextIsCompleted,
                isCelebrating = nextIsCelebrating,
                celebrationElapsedSec = nextCelebElapsed,
                grassSproutElapsedSec = nextGrassSproutSec,
                idleHintTimerSec = curIdleHintTimer,
                showInitialGuideHint = curShowInitialHint,
                autoCrawlPulseRad = curAutoPulseRad,
                isAutoCrawling = curIsAutoCrawling,
            ),
            celebrationJustFinished = finishedNow,
            autoAteGrassCount = autoAteCount,
            playerChaseAteCount = playerChaseAteCount,
            justCompletedDigit = justCompletedNow,
        )
    }

    private fun projectPointOntoSegmentT(
        p: NormalizedPoint,
        a: NormalizedPoint,
        b: NormalizedPoint,
    ): Float {
        val abx = b.x - a.x
        val aby = b.y - a.y
        val lenSq = abx * abx + aby * aby
        if (lenSq <= 1e-7f) return 0f
        val apx = p.x - a.x
        val apy = p.y - a.y
        return ((apx * abx + apy * aby) / lenSq).coerceIn(0f, 1f)
    }

    private fun blendAngleRad(current: Float, target: Float, weight: Float): Float {
        var delta = (target - current) % (2f * PI.toFloat())
        if (delta > PI.toFloat()) delta -= 2f * PI.toFloat()
        if (delta < -PI.toFloat()) delta += 2f * PI.toFloat()
        return current + delta * max(0f, min(1f, weight))
    }

    private fun dist(a: NormalizedPoint, b: NormalizedPoint): Float =
        hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat()
}
