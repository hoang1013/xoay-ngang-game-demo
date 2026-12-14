package com.example.model

import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 4-state animation & flight state machine for birds on Canvas.
 */
enum class BirdAnimationState {
    /** Cruising toward branch target: ping-pong frames 0..8 at 46 FPS. */
    FLYING,

    /** Within 100px of branch target: ease-out deceleration + ping-pong frames 0..8 at 60 FPS (seamless frame phase). */
    LANDING,

    /** Landed on ground/branch/mushroom (bottom-center feet anchored): frame 1x1 (index 0) on /assets/bird/jump.png. */
    PERCHED,

    /** Continuous ground/canopy hopping on /assets/bird/jump.png (start 0..13, loop 3..13, stop 3..14 -> 0). */
    HOPPING,
}

/**
 * Exact frame playback phases for `/assets/bird/jump.png` (3 columns x 5 rows = 15 frames, 1-based Row x Col):
 * - [IDLE_STANDING]: holds frame `1x1` (index 0) while standing still.
 * - [HOP_START]: starts continuous hopping with all frames except `5x3` -> `1x1..5x2` (indices 0..13).
 * - [HOP_LOOP]: repeats continuous hopping over `2x1..5x2` (indices 3..13).
 * - [HOP_STOP]: finishes hopping over `2x1..5x3` (indices 3..14), then returns to `1x1` (index 0) in [IDLE_STANDING].
 */
enum class BirdJumpAnimPhase {
    IDLE_STANDING,
    HOP_START,
    HOP_LOOP,
    HOP_STOP,
}

/**
 * Immutable frame-playback state for `/assets/bird/jump.png`.
 */
data class BirdJumpPlaybackState(
    val phase: BirdJumpAnimPhase = BirdJumpAnimPhase.IDLE_STANDING,
    val currentFrame: Int = BirdSpriteAssetsConfig.JUMP_IDLE_FRAME,
    val frameAccumulatorMs: Float = 0f,
    val stopRequested: Boolean = false,
)

data class BirdJumpStepResult(
    val state: BirdJumpPlaybackState,
    val startedNewHopCycle: Boolean = false,
    val finishedBurstToIdle: Boolean = false,
)

/**
 * Per-state spritesheet resource specification.
 */
data class BirdSpriteSheetSpec(
    val state: BirdAnimationState,
    val assetPath: String,
    val columns: Int = 5,
    val rows: Int = 2,
    val totalFrames: Int = 10,
    val startFrame: Int = 0,
    val endFrame: Int = 8,
    val fps: Int = 46,
    val loop: Boolean = true,
    val pingPong: Boolean = false,
    val spritesheetFacesRight: Boolean = true,
    val footBaselineFraction: Float = 1f,
    val beakFractionX: Float = BirdSpriteAssetsConfig.FLY_SHEET_BEAK_FRACTION_X,
    val beakFractionY: Float = BirdSpriteAssetsConfig.FLY_SHEET_BEAK_FRACTION_Y,
    val visualScaleMultiplier: Float = 1f,
    val fallbackAssetPath: String = "/assets/bird/fly.png",
    val fallbackColumns: Int = 5,
    val fallbackRows: Int = 2,
    val fallbackTotalFrames: Int = 10,
    val fallbackStartFrame: Int = 3,
    val fallbackEndFrame: Int = 3,
    val fallbackFps: Int = 1,
    val fallbackLoop: Boolean = false,
    val fallbackPingPong: Boolean = false,
    val fallbackFootBaselineFraction: Float = 1f,
    val fallbackBeakFractionX: Float = BirdSpriteAssetsConfig.FLY_SHEET_BEAK_FRACTION_X,
    val fallbackBeakFractionY: Float = BirdSpriteAssetsConfig.FLY_SHEET_BEAK_FRACTION_Y,
    val fallbackVisualScaleMultiplier: Float = 1f,
) {
    fun effectivePath(hasCustomAsset: Boolean): String =
        if (hasCustomAsset) assetPath else fallbackAssetPath

    fun effectiveColumns(hasCustomAsset: Boolean): Int =
        if (hasCustomAsset) columns else fallbackColumns

    fun effectiveRows(hasCustomAsset: Boolean): Int =
        if (hasCustomAsset) rows else fallbackRows

    fun effectiveTotalFrames(hasCustomAsset: Boolean): Int =
        if (hasCustomAsset) totalFrames else fallbackTotalFrames

    fun effectiveStartFrame(hasCustomAsset: Boolean): Int =
        if (hasCustomAsset) startFrame else fallbackStartFrame

    fun effectiveEndFrame(hasCustomAsset: Boolean): Int =
        if (hasCustomAsset) endFrame else fallbackEndFrame

    fun effectiveFps(hasCustomAsset: Boolean): Int =
        (if (hasCustomAsset) fps else fallbackFps).coerceAtLeast(1)

    fun effectiveLoop(hasCustomAsset: Boolean): Boolean =
        if (hasCustomAsset) loop else fallbackLoop

    fun effectivePingPong(hasCustomAsset: Boolean): Boolean =
        if (hasCustomAsset) pingPong else fallbackPingPong

    fun effectiveFootBaselineFraction(hasCustomAsset: Boolean): Float =
        (if (hasCustomAsset) footBaselineFraction else fallbackFootBaselineFraction).coerceIn(0.5f, 1.25f)

    fun effectiveBeakFractionX(hasCustomAsset: Boolean): Float =
        (if (hasCustomAsset) beakFractionX else fallbackBeakFractionX).coerceIn(0f, 1f)

    fun effectiveBeakFractionY(hasCustomAsset: Boolean): Float =
        (if (hasCustomAsset) beakFractionY else fallbackBeakFractionY).coerceIn(0f, 1f)

    fun effectiveVisualScaleMultiplier(hasCustomAsset: Boolean): Float =
        (if (hasCustomAsset) visualScaleMultiplier else fallbackVisualScaleMultiplier).coerceIn(0.35f, 2f)

    fun frameDurationMs(hasCustomAsset: Boolean): Float =
        1000f / effectiveFps(hasCustomAsset).toFloat()
}

/**
 * Object-style resource configuration per animation state.
 * - `/assets/bird/fly.png` (`4000x1600`, 5 cols x 2 rows = 10 cells of `800x800`):
 *   - 0..8: continuous wing-flap stroke ping-ponged (`FLYING` @ 46 FPS, `LANDING` @ 60 FPS); cell 9 is blank.
 *   - `PERCHED` fallback: frame `3` if `jump.png` is unavailable.
 * - `/assets/bird/jump.png` (`2862x4090`, 3 cols x 5 rows = 15 cells of `954x818`, 1-based Row x Col = `5x3`):
 *   - `1x1` (0): standing idle (`PERCHED`).
 *   - Continuous hop start: `1x1..5x2` (0..13, all frames except `5x3`).
 *   - Continuous hop repeat: `2x1..5x2` (3..13).
 *   - Hop stop: `2x1..5x3` (3..14) -> returns to `1x1` (0) standing idle.
 */
object BirdSpriteAssetsConfig {
    const val FLY_ASSET_PATH: String = "/assets/bird/fly.png"
    const val JUMP_ASSET_PATH: String = "/assets/bird/jump.png"
    const val PERCH_ASSET_PATH: String = JUMP_ASSET_PATH
    const val HOP_ASSET_PATH: String = JUMP_ASSET_PATH

    const val FLY_SHEET_FOOT_BASELINE_FRACTION: Float = 0.82f
    const val FLY_SHEET_BEAK_FRACTION_X: Float = 0.780f
    const val FLY_SHEET_BEAK_FRACTION_Y: Float = 0.464f

    const val JUMP_COLUMNS: Int = 3
    const val JUMP_ROWS: Int = 5
    const val JUMP_TOTAL_FRAMES: Int = 15
    const val JUMP_FPS: Int = 22

    /** 1-based Row x Col helper for the 5-row x 3-col jump.png matrix (`1x1 -> 0`, `2x1 -> 3`, `5x2 -> 13`, `5x3 -> 14`). */
    fun jumpFrameIndex(row1Based: Int, col1Based: Int): Int {
        val r = (row1Based - 1).coerceIn(0, JUMP_ROWS - 1)
        val c = (col1Based - 1).coerceIn(0, JUMP_COLUMNS - 1)
        return r * JUMP_COLUMNS + c
    }

    const val JUMP_IDLE_FRAME: Int = 0          // 1x1
    const val JUMP_START_FIRST_FRAME: Int = 0   // 1x1
    const val JUMP_START_LAST_FRAME: Int = 13   // 5x2 (all frames except 5x3)
    const val JUMP_LOOP_FIRST_FRAME: Int = 3    // 2x1
    const val JUMP_LOOP_LAST_FRAME: Int = 13    // 5x2
    const val JUMP_STOP_FIRST_FRAME: Int = 3    // 2x1
    const val JUMP_STOP_LAST_FRAME: Int = 14    // 5x3
    const val JUMP_AIRBORNE_START_FRAME: Int = 6 // 3x1 push-off
    const val JUMP_AIRBORNE_END_FRAME: Int = 10  // 4x2 touchdown

    // Calibrated directly from public/assets/bird/jump.png (2862x4090, 954x818 cells) so body matches fly.png 1:1
    const val JUMP_SHEET_FOOT_BASELINE_FRACTION: Float = 0.995f
    const val JUMP_SHEET_VISUAL_SCALE_MULTIPLIER: Float = 0.65f
    const val JUMP_SHEET_IDLE_BEAK_FRACTION_X: Float = 0.876f
    const val JUMP_SHEET_IDLE_BEAK_FRACTION_Y: Float = 0.267f
    const val JUMP_SHEET_HOP_BEAK_FRACTION_X: Float = 0.939f
    const val JUMP_SHEET_HOP_BEAK_FRACTION_Y: Float = 0.379f

    fun jumpBeakFractionForFrame(frameIndex: Int): Pair<Float, Float> {
        return when (frameIndex.coerceIn(0, JUMP_TOTAL_FRAMES - 1)) {
            0 -> JUMP_SHEET_IDLE_BEAK_FRACTION_X to JUMP_SHEET_IDLE_BEAK_FRACTION_Y
            1 -> 0.900f to 0.305f
            2 -> 0.922f to 0.345f
            8 -> 0.975f to 0.388f
            14 -> 0.935f to 0.365f
            else -> JUMP_SHEET_HOP_BEAK_FRACTION_X to JUMP_SHEET_HOP_BEAK_FRACTION_Y
        }
    }

    val states: Map<BirdAnimationState, BirdSpriteSheetSpec> = mapOf(
        BirdAnimationState.FLYING to BirdSpriteSheetSpec(
            state = BirdAnimationState.FLYING,
            assetPath = FLY_ASSET_PATH,
            columns = 5,
            rows = 2,
            totalFrames = 10,
            startFrame = 0,
            endFrame = 8,
            fps = 46,
            loop = true,
            pingPong = true,
            footBaselineFraction = FLY_SHEET_FOOT_BASELINE_FRACTION,
            visualScaleMultiplier = 1f,
            fallbackAssetPath = FLY_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 2,
            fallbackTotalFrames = 10,
            fallbackStartFrame = 0,
            fallbackEndFrame = 8,
            fallbackFps = 46,
            fallbackLoop = true,
            fallbackPingPong = true,
            fallbackFootBaselineFraction = FLY_SHEET_FOOT_BASELINE_FRACTION,
            fallbackVisualScaleMultiplier = 1f,
        ),
        BirdAnimationState.LANDING to BirdSpriteSheetSpec(
            state = BirdAnimationState.LANDING,
            assetPath = FLY_ASSET_PATH,
            columns = 5,
            rows = 2,
            totalFrames = 10,
            startFrame = 0,
            endFrame = 8,
            fps = 60,
            loop = true,
            pingPong = true,
            footBaselineFraction = FLY_SHEET_FOOT_BASELINE_FRACTION,
            visualScaleMultiplier = 1f,
            fallbackAssetPath = FLY_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 2,
            fallbackTotalFrames = 10,
            fallbackStartFrame = 0,
            fallbackEndFrame = 8,
            fallbackFps = 60,
            fallbackLoop = true,
            fallbackPingPong = true,
            fallbackFootBaselineFraction = FLY_SHEET_FOOT_BASELINE_FRACTION,
            fallbackVisualScaleMultiplier = 1f,
        ),
        BirdAnimationState.PERCHED to BirdSpriteSheetSpec(
            state = BirdAnimationState.PERCHED,
            assetPath = JUMP_ASSET_PATH,
            columns = JUMP_COLUMNS,
            rows = JUMP_ROWS,
            totalFrames = JUMP_TOTAL_FRAMES,
            startFrame = JUMP_IDLE_FRAME,
            endFrame = JUMP_IDLE_FRAME,
            fps = JUMP_FPS,
            loop = false,
            pingPong = false,
            footBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
            beakFractionX = JUMP_SHEET_IDLE_BEAK_FRACTION_X,
            beakFractionY = JUMP_SHEET_IDLE_BEAK_FRACTION_Y,
            visualScaleMultiplier = JUMP_SHEET_VISUAL_SCALE_MULTIPLIER,
            fallbackAssetPath = FLY_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 2,
            fallbackTotalFrames = 10,
            fallbackStartFrame = 3,
            fallbackEndFrame = 3,
            fallbackFps = 1,
            fallbackLoop = false,
            fallbackPingPong = false,
            fallbackFootBaselineFraction = FLY_SHEET_FOOT_BASELINE_FRACTION,
            fallbackVisualScaleMultiplier = 1f,
        ),
        BirdAnimationState.HOPPING to BirdSpriteSheetSpec(
            state = BirdAnimationState.HOPPING,
            assetPath = JUMP_ASSET_PATH,
            columns = JUMP_COLUMNS,
            rows = JUMP_ROWS,
            totalFrames = JUMP_TOTAL_FRAMES,
            startFrame = JUMP_LOOP_FIRST_FRAME,
            endFrame = JUMP_LOOP_LAST_FRAME,
            fps = JUMP_FPS,
            loop = true,
            pingPong = false,
            footBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
            beakFractionX = JUMP_SHEET_HOP_BEAK_FRACTION_X,
            beakFractionY = JUMP_SHEET_HOP_BEAK_FRACTION_Y,
            visualScaleMultiplier = JUMP_SHEET_VISUAL_SCALE_MULTIPLIER,
            fallbackAssetPath = FLY_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 2,
            fallbackTotalFrames = 10,
            fallbackStartFrame = 3,
            fallbackEndFrame = 3,
            fallbackFps = 1,
            fallbackLoop = false,
            fallbackPingPong = false,
            fallbackFootBaselineFraction = FLY_SHEET_FOOT_BASELINE_FRACTION,
            fallbackVisualScaleMultiplier = 1f,
        ),
    )

    fun specFor(state: BirdAnimationState): BirdSpriteSheetSpec =
        states.getValue(state)

    /** Converts web-style `/assets/bird/fly.png` to Android AssetManager path `bird/fly.png`. */
    fun resolveAndroidAssetPath(assetPath: String): String =
        assetPath.removePrefix("/assets/").removePrefix("assets/").removePrefix("/")
}

/**
 * Pure Delta-Time (ms) state machine for `/assets/bird/jump.png` (5 rows x 3 cols):
 * 1. Standing idle: holds `1x1` (0).
 * 2. Continuous hop start: plays `1x1..5x2` (0..13, every frame except `5x3`).
 * 3. Continuous hop repeat: loops `2x1..5x2` (3..13) while `keepHopping` remains true.
 * 4. Stopping hop: runs `2x1..5x3` (3..14), then returns cleanly to `1x1` (0) idle.
 */
object BirdJumpStateMachine {

    fun step(
        current: BirdJumpPlaybackState,
        dtMs: Float,
        keepHopping: Boolean,
        fps: Int = BirdSpriteAssetsConfig.JUMP_FPS,
    ): BirdJumpStepResult {
        val safeDtMs = dtMs.coerceIn(0f, 100f)
        val frameDurMs = 1000f / fps.coerceAtLeast(1).toFloat()

        var phase = current.phase
        var frame = current.currentFrame
        var accum = current.frameAccumulatorMs
        var stopReq = current.stopRequested
        var startedNewCycle = false
        var finishedToIdle = false

        if (phase == BirdJumpAnimPhase.IDLE_STANDING) {
            if (keepHopping) {
                phase = BirdJumpAnimPhase.HOP_START
                frame = BirdSpriteAssetsConfig.JUMP_START_FIRST_FRAME
                accum = 0f
                stopReq = false
                startedNewCycle = true
            } else {
                return BirdJumpStepResult(
                    state = BirdJumpPlaybackState(
                        phase = BirdJumpAnimPhase.IDLE_STANDING,
                        currentFrame = BirdSpriteAssetsConfig.JUMP_IDLE_FRAME,
                        frameAccumulatorMs = 0f,
                        stopRequested = false,
                    ),
                )
            }
        } else if (!keepHopping && (phase == BirdJumpAnimPhase.HOP_START || phase == BirdJumpAnimPhase.HOP_LOOP)) {
            stopReq = true
        }

        if (safeDtMs <= 0f) {
            return BirdJumpStepResult(
                state = BirdJumpPlaybackState(
                    phase = phase,
                    currentFrame = frame,
                    frameAccumulatorMs = accum,
                    stopRequested = stopReq,
                ),
                startedNewHopCycle = startedNewCycle,
                finishedBurstToIdle = false,
            )
        }

        accum += safeDtMs
        while (accum >= frameDurMs && phase != BirdJumpAnimPhase.IDLE_STANDING) {
            accum -= frameDurMs
            when (phase) {
                BirdJumpAnimPhase.HOP_START -> {
                    if (frame < BirdSpriteAssetsConfig.JUMP_START_LAST_FRAME) {
                        frame += 1
                    } else if (!keepHopping || stopReq) {
                        // Finished 1x1..5x2 -> enter stopping cycle 2x1..5x3
                        phase = BirdJumpAnimPhase.HOP_STOP
                        frame = BirdSpriteAssetsConfig.JUMP_STOP_FIRST_FRAME
                        stopReq = false
                        startedNewCycle = true
                    } else {
                        // Finished 1x1..5x2 -> repeat continuous cycle 2x1..5x2
                        phase = BirdJumpAnimPhase.HOP_LOOP
                        frame = BirdSpriteAssetsConfig.JUMP_LOOP_FIRST_FRAME
                        startedNewCycle = true
                    }
                }

                BirdJumpAnimPhase.HOP_LOOP -> {
                    if (frame < BirdSpriteAssetsConfig.JUMP_LOOP_LAST_FRAME) {
                        frame += 1
                    } else if (!keepHopping || stopReq) {
                        // Finished 2x1..5x2 -> enter stopping cycle 2x1..5x3
                        phase = BirdJumpAnimPhase.HOP_STOP
                        frame = BirdSpriteAssetsConfig.JUMP_STOP_FIRST_FRAME
                        stopReq = false
                        startedNewCycle = true
                    } else {
                        // Repeat 2x1..5x2
                        frame = BirdSpriteAssetsConfig.JUMP_LOOP_FIRST_FRAME
                        startedNewCycle = true
                    }
                }

                BirdJumpAnimPhase.HOP_STOP -> {
                    if (frame < BirdSpriteAssetsConfig.JUMP_STOP_LAST_FRAME) {
                        frame += 1
                    } else {
                        // Finished 2x1..5x3 -> settle onto 1x1 standing idle
                        phase = BirdJumpAnimPhase.IDLE_STANDING
                        frame = BirdSpriteAssetsConfig.JUMP_IDLE_FRAME
                        accum = 0f
                        stopReq = false
                        finishedToIdle = true
                    }
                }

                BirdJumpAnimPhase.IDLE_STANDING -> {
                    frame = BirdSpriteAssetsConfig.JUMP_IDLE_FRAME
                    accum = 0f
                    stopReq = false
                }
            }
        }

        return BirdJumpStepResult(
            state = BirdJumpPlaybackState(
                phase = phase,
                currentFrame = frame,
                frameAccumulatorMs = accum,
                stopRequested = stopReq,
            ),
            startedNewHopCycle = startedNewCycle,
            finishedBurstToIdle = finishedToIdle,
        )
    }

    /**
     * Returns normalized physical translation progress `0f..1f` for the current hop cycle so the sparrow's
     * feet remain firmly planted during crouch (`0..5`) and landing absorption (`11..14`) and travel smoothly
     * across takeoff/airborne/touchdown frames (`6..10`, i.e. `3x1..4x2`).
     */
    fun airborneProgress(
        state: BirdJumpPlaybackState,
        fps: Int = BirdSpriteAssetsConfig.JUMP_FPS,
    ): Float {
        if (state.phase == BirdJumpAnimPhase.IDLE_STANDING) return 0f
        val frameDurMs = 1000f / fps.coerceAtLeast(1).toFloat()
        val frac = (state.frameAccumulatorMs / frameDurMs).coerceIn(0f, 1f)
        val continuousFrame = state.currentFrame + frac
        val start = BirdSpriteAssetsConfig.JUMP_AIRBORNE_START_FRAME.toFloat()
        val span = (BirdSpriteAssetsConfig.JUMP_AIRBORNE_END_FRAME - BirdSpriteAssetsConfig.JUMP_AIRBORNE_START_FRAME + 1).toFloat()
        return ((continuousFrame - start) / span).coerceIn(0f, 1f)
    }
}

data class BirdFrameSourceRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

data class BirdBottomCenterDstRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

data class BirdControllerState(
    val xPx: Float,
    val yPx: Float,
    val targetXPx: Float,
    val targetYPx: Float,
    val facingRight: Boolean = true,
    val state: BirdAnimationState = BirdAnimationState.FLYING,
    val currentFrame: Int = 0,
    val frameDirection: Int = 1,
    val frameAccumulatorMs: Float = 0f,
    val cruiseSpeedPxPerSec: Float = 320f,
    val landingThresholdPx: Float = DEFAULT_LANDING_THRESHOLD_PX,
    val landingStartXPx: Float = xPx,
    val landingStartYPx: Float = yPx,
    val landingDurationMs: Float = 450f,
    val landingElapsedMs: Float = 0f,
    val hopStartXPx: Float = xPx,
    val hopStartYPx: Float = yPx,
    val hopTargetXPx: Float = xPx,
    val hopTargetYPx: Float = yPx,
    val hopDurationMs: Float = 340f,
    val hopElapsedMs: Float = 0f,
    val hopArcHeightPx: Float = 24f,
) {
    companion object {
        const val DEFAULT_LANDING_THRESHOLD_PX: Float = 100f
    }
}

/**
 * Pure Delta-Time (ms) Canvas bird state machine & positioning controller.
 * - Timing uses `dtMs` so 46 FPS (`1000/46` ms) and 60 FPS (`1000/60` ms) lock identically across 60Hz/90Hz/120Hz.
 * - Preserves `currentFrame` and ping-pong wing direction smoothly across `FLYING -> LANDING` speed-up.
 * - Anchors destination rectangle strictly at bottom-center `(xPx, yPx)`.
 */
object BirdCanvasController {

    const val FLYING_FPS = 46
    const val LANDING_FPS = 60
    const val PERCHED_FALLBACK_FRAME = 3
    const val DEFAULT_LANDING_THRESHOLD_PX = 100f

    fun startFlight(
        fromXPx: Float,
        fromYPx: Float,
        toXPx: Float,
        toYPx: Float,
        cruiseSpeedPxPerSec: Float = 320f,
        landingThresholdPx: Float = DEFAULT_LANDING_THRESHOLD_PX,
        initialFrame: Int = 0,
    ): BirdControllerState {
        val dist = hypot(toXPx - fromXPx, toYPx - fromYPx)
        val facingRight = if (kotlin.math.abs(toXPx - fromXPx) > 0.5f) toXPx >= fromXPx else true
        val safeSpeed = cruiseSpeedPxPerSec.coerceAtLeast(60f)
        val flySpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.FLYING)
        val landSpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.LANDING)
        return if (dist <= 1f) {
            BirdControllerState(
                xPx = toXPx,
                yPx = toYPx,
                targetXPx = toXPx,
                targetYPx = toYPx,
                facingRight = facingRight,
                state = BirdAnimationState.PERCHED,
                currentFrame = PERCHED_FALLBACK_FRAME,
                frameDirection = 1,
                frameAccumulatorMs = 0f,
                cruiseSpeedPxPerSec = safeSpeed,
                landingThresholdPx = landingThresholdPx,
            )
        } else if (dist <= landingThresholdPx) {
            BirdControllerState(
                xPx = fromXPx,
                yPx = fromYPx,
                targetXPx = toXPx,
                targetYPx = toYPx,
                facingRight = facingRight,
                state = BirdAnimationState.LANDING,
                currentFrame = initialFrame.coerceIn(landSpec.startFrame, landSpec.endFrame),
                frameDirection = 1,
                frameAccumulatorMs = 0f,
                cruiseSpeedPxPerSec = safeSpeed,
                landingThresholdPx = landingThresholdPx,
                landingStartXPx = fromXPx,
                landingStartYPx = fromYPx,
                landingDurationMs = computeLandingDurationMs(dist, safeSpeed),
                landingElapsedMs = 0f,
            )
        } else {
            BirdControllerState(
                xPx = fromXPx,
                yPx = fromYPx,
                targetXPx = toXPx,
                targetYPx = toYPx,
                facingRight = facingRight,
                state = BirdAnimationState.FLYING,
                currentFrame = initialFrame.coerceIn(flySpec.startFrame, flySpec.endFrame),
                frameDirection = 1,
                frameAccumulatorMs = 0f,
                cruiseSpeedPxPerSec = safeSpeed,
                landingThresholdPx = landingThresholdPx,
            )
        }
    }

    fun triggerHopOnBranch(
        current: BirdControllerState,
        toXPx: Float,
        toYPx: Float,
        durationMs: Float = 340f,
        arcHeightPx: Float = 24f,
        hasHopCustomAsset: Boolean = false,
    ): BirdControllerState {
        val spec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.HOPPING)
        val facingRight = if (kotlin.math.abs(toXPx - current.xPx) > 0.5f) {
            toXPx >= current.xPx
        } else {
            current.facingRight
        }
        return current.copy(
            state = BirdAnimationState.HOPPING,
            facingRight = facingRight,
            currentFrame = spec.effectiveStartFrame(hasHopCustomAsset),
            frameAccumulatorMs = 0f,
            targetXPx = toXPx,
            targetYPx = toYPx,
            hopStartXPx = current.xPx,
            hopStartYPx = current.yPx,
            hopTargetXPx = toXPx,
            hopTargetYPx = toYPx,
            hopDurationMs = durationMs.coerceAtLeast(80f),
            hopElapsedMs = 0f,
            hopArcHeightPx = arcHeightPx.coerceAtLeast(0f),
        )
    }

    fun step(
        current: BirdControllerState,
        dtMs: Float,
        hasCustomAsset: (BirdAnimationState) -> Boolean = { false },
    ): BirdControllerState {
        val safeDtMs = dtMs.coerceIn(0f, 100f)
        if (safeDtMs <= 0f) return current

        var state = current.state
        var x = current.xPx
        var y = current.yPx
        var facingRight = current.facingRight
        var frame = current.currentFrame
        var frameDir = if (current.frameDirection < 0) -1 else 1
        var accum = current.frameAccumulatorMs
        var landStartX = current.landingStartXPx
        var landStartY = current.landingStartYPx
        var landDurMs = current.landingDurationMs
        var landElapsedMs = current.landingElapsedMs
        var hopElapsedMs = current.hopElapsedMs

        when (state) {
            BirdAnimationState.FLYING -> {
                val dx = current.targetXPx - x
                val dy = current.targetYPx - y
                val dist = hypot(dx, dy)
                if (kotlin.math.abs(dx) > 0.5f) {
                    facingRight = dx >= 0f
                }

                if (dist <= current.landingThresholdPx) {
                    // Enter LANDING cleanly while preserving currentFrame & ping-pong direction
                    val flySpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.FLYING)
                    val landSpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.LANDING)
                    val flyDur = flySpec.frameDurationMs(hasCustomAsset(BirdAnimationState.FLYING))
                    val landHasCustom = hasCustomAsset(BirdAnimationState.LANDING)
                    val landAnimDur = landSpec.frameDurationMs(landHasCustom)
                    accum = (accum * (landAnimDur / flyDur.coerceAtLeast(1f))).coerceIn(0f, landAnimDur * 0.999f)
                    frame = frame.coerceIn(
                        landSpec.effectiveStartFrame(landHasCustom),
                        landSpec.effectiveEndFrame(landHasCustom),
                    )
                    state = BirdAnimationState.LANDING
                    landStartX = x
                    landStartY = y
                    landDurMs = computeLandingDurationMs(dist, current.cruiseSpeedPxPerSec)
                    landElapsedMs = 0f
                } else {
                    val stepDist = current.cruiseSpeedPxPerSec * (safeDtMs / 1000f)
                    val move = minOf(dist, stepDist)
                    x += (dx / dist) * move
                    y += (dy / dist) * move
                    val remaining = hypot(current.targetXPx - x, current.targetYPx - y)
                    if (remaining <= current.landingThresholdPx) {
                        val flySpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.FLYING)
                        val landSpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.LANDING)
                        val flyDur = flySpec.frameDurationMs(hasCustomAsset(BirdAnimationState.FLYING))
                        val landHasCustom = hasCustomAsset(BirdAnimationState.LANDING)
                        val landAnimDur = landSpec.frameDurationMs(landHasCustom)
                        accum = (accum * (landAnimDur / flyDur.coerceAtLeast(1f))).coerceIn(0f, landAnimDur * 0.999f)
                        frame = frame.coerceIn(
                            landSpec.effectiveStartFrame(landHasCustom),
                            landSpec.effectiveEndFrame(landHasCustom),
                        )
                        state = BirdAnimationState.LANDING
                        landStartX = x
                        landStartY = y
                        landDurMs = computeLandingDurationMs(remaining, current.cruiseSpeedPxPerSec)
                        landElapsedMs = 0f
                    }
                }
            }

            BirdAnimationState.LANDING -> {
                landElapsedMs += safeDtMs
                val t = (landElapsedMs / landDurMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val eased = easeOutCubic(t)
                x = landStartX + (current.targetXPx - landStartX) * eased
                y = landStartY + (current.targetYPx - landStartY) * eased
                val dx = current.targetXPx - landStartX
                if (kotlin.math.abs(dx) > 0.5f) {
                    facingRight = dx >= 0f
                }
                if (t >= 1f) {
                    x = current.targetXPx
                    y = current.targetYPx
                    state = BirdAnimationState.PERCHED
                    val perchSpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.PERCHED)
                    val hasCustomPerch = hasCustomAsset(BirdAnimationState.PERCHED)
                    frame = perchSpec.effectiveStartFrame(hasCustomPerch)
                    frameDir = 1
                    accum = 0f
                }
            }

            BirdAnimationState.PERCHED -> {
                x = current.targetXPx
                y = current.targetYPx
            }

            BirdAnimationState.HOPPING -> {
                hopElapsedMs += safeDtMs
                val t = (hopElapsedMs / current.hopDurationMs.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val linearX = current.hopStartXPx + (current.hopTargetXPx - current.hopStartXPx) * t
                val baseY = current.hopStartYPx + (current.hopTargetYPx - current.hopStartYPx) * t
                val arc = kotlin.math.sin(t * Math.PI).toFloat() * current.hopArcHeightPx
                x = linearX
                y = baseY - arc
                if (t >= 1f) {
                    x = current.hopTargetXPx
                    y = current.hopTargetYPx
                    state = BirdAnimationState.PERCHED
                    val perchSpec = BirdSpriteAssetsConfig.specFor(BirdAnimationState.PERCHED)
                    frame = perchSpec.effectiveStartFrame(hasCustomAsset(BirdAnimationState.PERCHED))
                    frameDir = 1
                    accum = 0f
                }
            }
        }

        // Advance frame counter using exact millisecond delta-time independent of monitor refresh rate
        val hasCustom = hasCustomAsset(state)
        val activeSpec = BirdSpriteAssetsConfig.specFor(state)
        val startF = activeSpec.effectiveStartFrame(hasCustom)
        val endF = activeSpec.effectiveEndFrame(hasCustom).coerceAtLeast(startF)
        val loop = activeSpec.effectiveLoop(hasCustom)
        val pingPong = activeSpec.effectivePingPong(hasCustom)
        val frameDurMs = activeSpec.frameDurationMs(hasCustom)

        if (startF == endF) {
            frame = startF
            frameDir = 1
            accum = 0f
        } else {
            if (frame < startF || frame > endF) {
                frame = startF
                frameDir = 1
            }
            accum += safeDtMs
            while (accum >= frameDurMs) {
                accum -= frameDurMs
                val stepped = advanceFrameIndex(
                    currentFrame = frame,
                    currentDirection = frameDir,
                    startFrame = startF,
                    endFrame = endF,
                    loop = loop,
                    pingPong = pingPong,
                )
                frame = stepped.first
                frameDir = stepped.second
            }
        }

        return current.copy(
            xPx = x,
            yPx = y,
            facingRight = facingRight,
            state = state,
            currentFrame = frame,
            frameDirection = frameDir,
            frameAccumulatorMs = accum,
            landingStartXPx = landStartX,
            landingStartYPx = landStartY,
            landingDurationMs = landDurMs,
            landingElapsedMs = landElapsedMs,
            hopElapsedMs = hopElapsedMs,
        )
    }

    fun advanceFrameIndex(
        currentFrame: Int,
        currentDirection: Int,
        startFrame: Int,
        endFrame: Int,
        loop: Boolean,
        pingPong: Boolean,
    ): Pair<Int, Int> {
        if (startFrame >= endFrame) return startFrame to 1
        if (!pingPong) {
            return if (currentFrame < endFrame) {
                (currentFrame + 1) to 1
            } else if (loop) {
                startFrame to 1
            } else {
                endFrame to 1
            }
        }
        val dir = if (currentDirection < 0) -1 else 1
        return if (dir > 0) {
            if (currentFrame < endFrame) {
                (currentFrame + 1) to 1
            } else if (loop) {
                (endFrame - 1).coerceAtLeast(startFrame) to -1
            } else {
                endFrame to 1
            }
        } else {
            if (currentFrame > startFrame) {
                (currentFrame - 1) to -1
            } else if (loop) {
                (startFrame + 1).coerceAtMost(endFrame) to 1
            } else {
                startFrame to 1
            }
        }
    }

    fun computeFrameSourceRect(
        frameIndex: Int,
        sheetWidthPx: Int,
        sheetHeightPx: Int,
        columns: Int = 5,
        rows: Int = 2,
    ): BirdFrameSourceRect {
        val safeCols = columns.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        val safeMaxFrame = safeCols * safeRows - 1
        val clamped = frameIndex.coerceIn(0, safeMaxFrame)
        val col = clamped % safeCols
        val row = clamped / safeCols
        val x0 = (col * sheetWidthPx) / safeCols
        val x1 = ((col + 1) * sheetWidthPx) / safeCols
        val y0 = (row * sheetHeightPx) / safeRows
        val y1 = ((row + 1) * sheetHeightPx) / safeRows
        return BirdFrameSourceRect(
            x = x0,
            y = y0,
            width = (x1 - x0).coerceAtLeast(1),
            height = (y1 - y0).coerceAtLeast(1),
        )
    }

    /**
     * Anchors the drawn frame strictly at **bottom-center** (`anchorXPx, anchorYPx`)
     * using [footBaselineFraction] so the bird's actual feet touch the exact branch coordinate.
     */
    fun computeBottomCenterDstRect(
        anchorXPx: Float,
        anchorYPx: Float,
        drawWidthPx: Float,
        drawHeightPx: Float,
        footBaselineFraction: Float = 1f,
    ): BirdBottomCenterDstRect {
        val w = drawWidthPx.roundToInt().coerceAtLeast(1)
        val h = drawHeightPx.roundToInt().coerceAtLeast(1)
        val left = (anchorXPx - w * 0.5f).roundToInt()
        val top = (anchorYPx - h * footBaselineFraction.coerceIn(0.5f, 1.25f)).roundToInt()
        return BirdBottomCenterDstRect(
            left = left,
            top = top,
            width = w,
            height = h,
        )
    }

    /**
     * Computes the exact pixel coordinate of the bird's beak tip inside [dstRect],
     * automatically accounting for [footBaselineFraction] vertical shift and horizontal mirroring.
     */
    fun computeBeakPointPx(
        dstRect: BirdBottomCenterDstRect,
        beakFractionX: Float = BirdSpriteAssetsConfig.FLY_SHEET_BEAK_FRACTION_X,
        beakFractionY: Float = BirdSpriteAssetsConfig.FLY_SHEET_BEAK_FRACTION_Y,
        flipHorizontally: Boolean = false,
    ): Pair<Float, Float> {
        val localX = if (flipHorizontally) (1f - beakFractionX) else beakFractionX
        val x = dstRect.left + dstRect.width * localX
        val y = dstRect.top + dstRect.height * beakFractionY
        return x to y
    }

    fun easeOutCubic(t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        return 1f - (1f - clamped).pow(3)
    }

    private fun computeLandingDurationMs(distPx: Float, cruiseSpeedPxPerSec: Float): Float {
        val safeSpeed = cruiseSpeedPxPerSec.coerceAtLeast(60f)
        // Average ease-out cubic velocity over [0..1] starts higher & fades smoothly to 0 -> slightly longer duration
        val rawMs = (distPx / (safeSpeed * 0.52f)) * 1000f
        return rawMs.coerceIn(220f, 650f)
    }
}
