package com.example.model

import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Animation states for Canvas frogs driven by `/assets/Frog/Jump.png` (5x5 grid = 25 frames).
 * Resource configuration is structured per-state so adding dedicated `/assets/Frog/Idle.png`
 * or `/assets/Frog/Swim.png` later activates them immediately without changing movement code.
 */
enum class FrogAnimationState {
    /** Resting on grass / lily pad: loops first 3 horizontal frames (1x1, 2x1, 3x1 = 0..2) at 3 FPS. */
    IDLE,

    /** Full 25-frame leap cycle (0..24) at 46 FPS for small hops; feet leave grass at 1x3 (frame 10). */
    JUMPING,

    /** 1s pre-aim focus hold before tongue strike: squinted crouch pose (4x1 = frame 3). */
    AIMING,

    /** Swimming in the Knowledge Stream: loops frames 1x1..1x5 (0..4) of Jump.png with lower half submerged. */
    SWIMMING,
}

/**
 * Water-line lower-body clipping modes for stream frogs using `/assets/Frog/Jump.png`:
 * - [NONE]: dry land / lily pad, full frog body visible.
 * - [SUBMERGED_SWIMMING]: swimming with bottom 50% of frog body cut underwater (head poking out).
 * - [EMERGING_FROM_WATER]: jumping out of water — bottom 50% cut before frame 10 (`2x5`, index 9),
 *   then progressively reveals full body from frame 10 onward according to jump launch speed.
 * - [SUBMERGING_INTO_WATER]: jumping into water — full body visible before frame 17 (`4x2`, index 16),
 *   then progressively cuts lower body up to 50% from frame 17 onward according to fall speed.
 * - [FALLING_INTO_WATER]: slipping off the riverbank edge and dipping into 50% swim depth.
 */
enum class FrogWaterClipMode {
    NONE,
    SUBMERGED_SWIMMING,
    EMERGING_FROM_WATER,
    SUBMERGING_INTO_WATER,
    FALLING_INTO_WATER,
}

/**
 * Per-state spritesheet specification for frog rendering & timing.
 */
data class FrogSpriteSheetSpec(
    val state: FrogAnimationState,
    val assetPath: String,
    val columns: Int = 5,
    val rows: Int = 5,
    val totalFrames: Int = 25,
    val startFrame: Int = 0,
    val endFrame: Int = 24,
    val fps: Int = 46,
    val loop: Boolean = true,
    val spritesheetFacesRight: Boolean = false,
    val footBaselineFraction: Float = 0.98f,
    val fallbackAssetPath: String = "/assets/Frog/Jump.png",
    val fallbackColumns: Int = 5,
    val fallbackRows: Int = 5,
    val fallbackTotalFrames: Int = 25,
    val fallbackStartFrame: Int = 0,
    val fallbackEndFrame: Int = 2,
    val fallbackFps: Int = 3,
    val fallbackLoop: Boolean = true,
    val fallbackSpritesheetFacesRight: Boolean = false,
    val fallbackFootBaselineFraction: Float = 0.98f,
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

    fun effectiveFacesRight(hasCustomAsset: Boolean): Boolean =
        if (hasCustomAsset) spritesheetFacesRight else fallbackSpritesheetFacesRight

    fun effectiveFootBaselineFraction(hasCustomAsset: Boolean): Float =
        (if (hasCustomAsset) footBaselineFraction else fallbackFootBaselineFraction).coerceIn(0.5f, 1.25f)

    fun frameDurationMs(hasCustomAsset: Boolean): Float =
        1000f / effectiveFps(hasCustomAsset).toFloat()
}

/**
 * Object-style resource configuration for frog spritesheets.
 *
 * Grid indexing for `/assets/Frog/Jump.png` (5 columns x 5 rows = 25 frames, 0..24):
 * - Row 1 (`1x1..1x5` = frames `0..4`): `IDLE` (`0..2` @ 3 FPS) & `SWIMMING` (`0..4` @ 6 FPS, lower half clipped).
 * - Row 2 col 5 (`2x5` = 1-based frame 10, index `9`): upward launch burst out of water.
 * - Row 3 col 1 (`1x3` = index `10`): exact meadow **takeoff** frame where feet leave the grass.
 * - Row 4 col 2 (`4x2` = 1-based frame 17, index `16`): downward plunge entry into water.
 * - Row 4 col 3 (`3x4` = index `17`): meadow touchdown back on target grass; `18..24` landing recovery.
 * - Artwork in `Jump.png` faces LEFT (`spritesheetFacesRight = false`).
 */
object FrogSpriteAssetsConfig {
    const val JUMP_ASSET_PATH: String = "/assets/Frog/Jump.png"
    const val IDLE_ASSET_PATH: String = "/assets/Frog/Idle.png"
    const val SWIM_ASSET_PATH: String = "/assets/Frog/Swim.png"

    const val JUMP_SHEET_FOOT_BASELINE_FRACTION: Float = 0.98f

    val states: Map<FrogAnimationState, FrogSpriteSheetSpec> = mapOf(
        FrogAnimationState.IDLE to FrogSpriteSheetSpec(
            state = FrogAnimationState.IDLE,
            assetPath = IDLE_ASSET_PATH,
            columns = 5,
            rows = 5,
            totalFrames = 25,
            startFrame = 0,
            endFrame = 2,
            fps = 3,
            loop = true,
            spritesheetFacesRight = false,
            footBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
            fallbackAssetPath = JUMP_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 5,
            fallbackTotalFrames = 25,
            fallbackStartFrame = 0,
            fallbackEndFrame = 2,
            fallbackFps = 3,
            fallbackLoop = true,
            fallbackSpritesheetFacesRight = false,
            fallbackFootBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
        ),
        FrogAnimationState.JUMPING to FrogSpriteSheetSpec(
            state = FrogAnimationState.JUMPING,
            assetPath = JUMP_ASSET_PATH,
            columns = 5,
            rows = 5,
            totalFrames = 25,
            startFrame = 0,
            endFrame = 24,
            fps = 40,
            loop = false,
            spritesheetFacesRight = false,
            footBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
            fallbackAssetPath = JUMP_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 5,
            fallbackTotalFrames = 25,
            fallbackStartFrame = 0,
            fallbackEndFrame = 24,
            fallbackFps = 40,
            fallbackLoop = false,
            fallbackSpritesheetFacesRight = false,
            fallbackFootBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
        ),
        FrogAnimationState.AIMING to FrogSpriteSheetSpec(
            state = FrogAnimationState.AIMING,
            assetPath = JUMP_ASSET_PATH,
            columns = 5,
            rows = 5,
            totalFrames = 25,
            startFrame = 3,
            endFrame = 3,
            fps = 1,
            loop = false,
            spritesheetFacesRight = false,
            footBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
            fallbackAssetPath = JUMP_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 5,
            fallbackTotalFrames = 25,
            fallbackStartFrame = 3,
            fallbackEndFrame = 3,
            fallbackFps = 1,
            fallbackLoop = false,
            fallbackSpritesheetFacesRight = false,
            fallbackFootBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
        ),
        FrogAnimationState.SWIMMING to FrogSpriteSheetSpec(
            state = FrogAnimationState.SWIMMING,
            assetPath = SWIM_ASSET_PATH,
            columns = 5,
            rows = 5,
            totalFrames = 25,
            startFrame = 0,
            endFrame = 4,
            fps = 6,
            loop = true,
            spritesheetFacesRight = false,
            footBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
            fallbackAssetPath = JUMP_ASSET_PATH,
            fallbackColumns = 5,
            fallbackRows = 5,
            fallbackTotalFrames = 25,
            fallbackStartFrame = 0,
            fallbackEndFrame = 4,
            fallbackFps = 6,
            fallbackLoop = true,
            fallbackSpritesheetFacesRight = false,
            fallbackFootBaselineFraction = JUMP_SHEET_FOOT_BASELINE_FRACTION,
        ),
    )

    fun specFor(state: FrogAnimationState): FrogSpriteSheetSpec =
        states.getValue(state)

    /** Converts `/assets/Frog/Jump.png` to case-exact Android AssetManager path `Frog/Jump.png`. */
    fun resolveAndroidAssetPath(assetPath: String): String =
        assetPath.removePrefix("/assets/").removePrefix("assets/").removePrefix("/")
}

data class FrogFrameSourceRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

data class FrogBottomCenterDstRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

/**
 * Pure Kotlin timing, takeoff synchronization, water-line immersion clipping, zoom scaling,
 * and bottom-center anchoring controller for `/assets/Frog/Jump.png` (5x5 = 25 frames).
 */
object FrogCanvasController {

    const val COLUMNS: Int = 5
    const val ROWS: Int = 5
    const val TOTAL_FRAMES: Int = 25

    /** Optimal jump playback speed for small frog steps (ếch con) in landscape (~40 FPS). */
    const val SMALL_HOP_FPS: Int = 40

    /** Idle breathing/sitting speed across frames 1x1, 2x1, 3x1 (0..2). */
    const val IDLE_FPS: Int = 3

    /** Stream swimming head-bob loop across Row 1 frames 1x1..1x5 (0..4). */
    const val SWIM_START_FRAME_INDEX: Int = 0
    const val SWIM_END_FRAME_INDEX: Int = 4
    const val SWIM_FPS: Int = 6

    /** Duration of a 25-frame small hop at ~40 FPS (0.62s) for smooth, readable landscape arcs. */
    const val SMALL_HOP_DURATION_SEC: Float = 0.62f

    /** Slightly longer duration for large frog leaps (0.68s) so bigger jumps feel weighty. */
    const val LARGE_HOP_DURATION_SEC: Float = 0.68f

    /** Frame index of takeoff (frame 9 -> 0.36f) where feet leave the grass. */
    const val TAKEOFF_FRAME_INDEX: Int = 9

    /** Frame index of touchdown (frame 18 -> 0.72f) where feet touch back down on grass. */
    const val TOUCHDOWN_FRAME_INDEX: Int = 18

    /** 1-based frame 10 = Row 2 Col 5 (`2x5`, 0-based index 9): frog begins springing out of water. */
    const val WATER_EMERGE_FRAME_INDEX: Int = 9

    /** 1-based frame 17 = Row 4 Col 2 (`4x2`, 0-based index 16): frog begins plunging into water. */
    const val WATER_SUBMERGE_FRAME_INDEX: Int = 16

    /** Normalized hop progress [0..1] at which takeoff begins (9 / 25 = 0.36f). */
    const val TAKEOFF_PROGRESS: Float = TAKEOFF_FRAME_INDEX.toFloat() / TOTAL_FRAMES.toFloat() // 0.36f

    /** Normalized hop progress [0..1] at which touchdown begins (18 / 25 = 0.72f). */
    const val TOUCHDOWN_PROGRESS: Float = TOUCHDOWN_FRAME_INDEX.toFloat() / TOTAL_FRAMES.toFloat() // 0.72f

    /** Normalized hop progress [0..1] for 1-based frame 10 (`2x5`, index 9): 9/25 = 0.36f. */
    const val WATER_EMERGE_PROGRESS: Float = WATER_EMERGE_FRAME_INDEX.toFloat() / TOTAL_FRAMES.toFloat() // 0.36f

    /** Progress where the leaping frog completely clears the water surface (apex of upward launch). */
    const val WATER_FULL_EMERGE_PROGRESS: Float = 0.54f

    /** Normalized hop progress [0..1] for 1-based frame 17 (`4x2`, index 16): 16/25 = 0.64f. */
    const val WATER_SUBMERGE_PROGRESS: Float = WATER_SUBMERGE_FRAME_INDEX.toFloat() / TOTAL_FRAMES.toFloat() // 0.64f

    /** Progress where a frog plunging into water settles to its 50% submerged swimming depth. */
    const val WATER_FULL_SUBMERGE_PROGRESS: Float = 0.92f

    /** Exact fraction of visible frog body hidden below the waterline while swimming (50% = lower half). */
    const val WATER_SUBMERGE_BODY_RATIO: Float = 0.50f

    /**
     * Sprite width scale relative to `EntityWorldScaleConfig.computeDisplaySizePx(...)` so the
     * sitting frog inside the 5x5 spritesheet cell matches all existing cameraZoom milestones
     * (`3.50`, `2.20`, `1.60`, `1.20`, `0.95`, `0.65`, plus Lv 10+ Frog Duel zoom).
     */
    const val SMALL_FROG_CELL_WIDTH_RATIO: Float = 0.86f
    const val LARGE_FROG_CELL_WIDTH_RATIO: Float = 0.94f

    /**
     * Approximate top-of-head Y fraction inside each 5x5 cell of `Jump.png`,
     * so cutting 50% of the frog's visible body hides the belly & legs while keeping the full head visible.
     */
    fun frogBodyTopFractionForFrame(frameIndex: Int): Float = when (frameIndex.coerceIn(0, TOTAL_FRAMES - 1)) {
        in 9..16 -> 0.08f // Stretched upward launch & airborne leap frames (`2x5`..`4x2`)
        in 5..8, in 17..21 -> 0.34f // Low crouch anticipation & landing squash
        else -> 0.28f // Upright sitting / swimming Row 1 (`1x1..1x5`) & recovery (`5x3..5x5`)
    }

    /**
     * Computes normalized water immersion factor in `[0f..1f]` where:
     * - `0f` = completely above water (100% of frog body visible).
     * - `1f` = swimming depth (lower 50% of frog body clipped underwater, head poking above water).
     *
     * Follows the frog's ballistic launch speed starting at frame 10 (`2x5`, index 9) when jumping out
     * of water, and falling speed starting at frame 17 (`4x2`, index 16) when plunging into water.
     */
    fun computeWaterSubmergeFactor(
        mode: FrogWaterClipMode,
        hopProgress: Float,
    ): Float {
        val p = hopProgress.coerceIn(0f, 1f)
        return when (mode) {
            FrogWaterClipMode.NONE -> 0f
            FrogWaterClipMode.SUBMERGED_SWIMMING -> 1f
            FrogWaterClipMode.EMERGING_FROM_WATER -> {
                if (p < WATER_EMERGE_PROGRESS) {
                    1f
                } else if (p >= WATER_FULL_EMERGE_PROGRESS) {
                    0f
                } else {
                    val u = ((p - WATER_EMERGE_PROGRESS) / (WATER_FULL_EMERGE_PROGRESS - WATER_EMERGE_PROGRESS))
                        .coerceIn(0f, 1f)
                    // Ballistic upward velocity profile: fast emergence at frame 10 launch, easing to clear water
                    val remaining = (1f - u)
                    (remaining * remaining).coerceIn(0f, 1f)
                }
            }
            FrogWaterClipMode.SUBMERGING_INTO_WATER -> {
                if (p < WATER_SUBMERGE_PROGRESS) {
                    0f
                } else if (p >= WATER_FULL_SUBMERGE_PROGRESS) {
                    1f
                } else {
                    val u = ((p - WATER_SUBMERGE_PROGRESS) / (WATER_FULL_SUBMERGE_PROGRESS - WATER_SUBMERGE_PROGRESS))
                        .coerceIn(0f, 1f)
                    // Downward fall-entry profile: cuts lower body quickly at entry speed then settles at 50%
                    (1f - (1f - u) * (1f - u)).coerceIn(0f, 1f)
                }
            }
            FrogWaterClipMode.FALLING_INTO_WATER -> {
                val u = ((p - 0.30f) / 0.65f).coerceIn(0f, 1f)
                (u * u).coerceIn(0f, 1f)
            }
        }
    }

    /**
     * Returns the Y fraction `[0..1]` inside the spritesheet cell where the water surface cuts the frog.
     * Returns `1f` when completely above water (`submergeFactor == 0f`).
     */
    fun computeWaterVisibleBottomCellFraction(
        frameIndex: Int,
        submergeFactor: Float,
    ): Float {
        val s = submergeFactor.coerceIn(0f, 1f)
        if (s <= 0.001f) return 1f
        val bodyBottom = FrogSpriteAssetsConfig.JUMP_SHEET_FOOT_BASELINE_FRACTION
        val bodyTop = frogBodyTopFractionForFrame(frameIndex)
        val halfBodyFrac = (bodyBottom - bodyTop) * WATER_SUBMERGE_BODY_RATIO
        return (bodyBottom - halfBodyFrac * s).coerceIn(0.30f, 1f)
    }

    /**
     * Vertical downward shift (px) applied while submerged so the clipped waterline rests
     * flush on the frog's anchor Y coordinate with zero vertical pop across state transitions.
     */
    fun computeWaterSinkOffsetPx(
        drawHeightPx: Float,
        frameIndex: Int,
        submergeFactor: Float,
    ): Float {
        val s = submergeFactor.coerceIn(0f, 1f)
        if (s <= 0.001f) return 0f
        val visibleBottom = computeWaterVisibleBottomCellFraction(frameIndex, s)
        return (drawHeightPx * (FrogSpriteAssetsConfig.JUMP_SHEET_FOOT_BASELINE_FRACTION - visibleBottom))
            .coerceAtLeast(0f)
    }

    /** Converts 1-based `(col, row)` grid coordinates (`WxH`, e.g., `1x3`) to 0-based frame index (`10`). */
    fun frameIndexForGridCoord(
        col1Based: Int,
        row1Based: Int,
        columns: Int = COLUMNS,
    ): Int {
        val c = (col1Based - 1).coerceAtLeast(0)
        val r = (row1Based - 1).coerceAtLeast(0)
        return r * columns.coerceAtLeast(1) + c
    }

    /**
     * Maps normalized hop progress `[0f..1f]` to the exact 0..24 spritesheet frame index.
     * - `0.00f..<0.40f` -> frames `0..9` (`1x1..5x2`: crouch anticipation, feet planted on grass)
     * - `0.40f` -> frame `10` (`1x3`: takeoff!)
     * - `0.40f..<0.68f` -> frames `10..16` (`1x3..2x4`: airborne flight)
     * - `0.68f..1.00f` -> frames `17..24` (`3x4..5x5`: touchdown, landing squash & recovery)
     */
    fun jumpFrameForProgress(
        hopProgress: Float,
        totalFrames: Int = TOTAL_FRAMES,
    ): Int {
        val count = totalFrames.coerceAtLeast(1)
        val clamped = hopProgress.coerceIn(0f, 0.9999f)
        return floor(clamped * count).toInt().coerceIn(0, count - 1)
    }

    /**
     * Converts overall hop progress `[0f..1f]` into airborne flight progress `[0f..1f]`:
     * - Returns `0f` before `1x3` (`hopProgress < 0.40f`): frog stays firmly planted on grass while crouching.
     * - Interpolates smoothly `0f -> 1f` across `[0.40f .. 0.68f]` while feet are in the air.
     * - Returns `1f` from `3x4` (`hopProgress >= 0.68f`) onward: feet are planted on the landing spot.
     */
    fun airborneProgress(hopProgress: Float): Float {
        val p = hopProgress.coerceIn(0f, 1f)
        if (p <= TAKEOFF_PROGRESS) return 0f
        if (p >= TOUCHDOWN_PROGRESS) return 1f
        return ((p - TAKEOFF_PROGRESS) / (TOUCHDOWN_PROGRESS - TAKEOFF_PROGRESS)).coerceIn(0f, 1f)
    }

    /**
     * Pure Delta-Time (`dtMs`) frame stepper for `IDLE` (frames `0, 1, 2` at 3 FPS) independent of refresh rate.
     * Returns `(nextFrameIndex, nextAccumulatorMs)`.
     */
    fun stepIdleFrame(
        currentFrame: Int,
        accumulatorMs: Float,
        dtMs: Float,
        startFrame: Int = 0,
        endFrame: Int = 2,
        fps: Int = IDLE_FPS,
    ): Pair<Int, Float> {
        val safeStart = startFrame.coerceAtLeast(0)
        val safeEnd = endFrame.coerceAtLeast(safeStart)
        if (safeStart == safeEnd) return safeStart to 0f
        val safeDtMs = dtMs.coerceIn(0f, 250f)
        val frameDurMs = 1000f / fps.coerceAtLeast(1).toFloat()
        var frame = if (currentFrame in safeStart..safeEnd) currentFrame else safeStart
        var accum = accumulatorMs.coerceAtLeast(0f) + safeDtMs
        while (accum >= frameDurMs) {
            accum -= frameDurMs
            frame = if (frame < safeEnd) frame + 1 else safeStart
        }
        return frame to accum
    }

    /**
     * Computes exact `(drawWidthPx, drawHeightPx)` for a spritesheet cell scaled proportionally
     * to the frog's zoom-derived `frogVisualPx` while preserving the cell's native aspect ratio
     * (works seamlessly for both `4096x4096` square cells and `1230x1500` rectangular cells).
     */
    fun computeZoomScaledCellSizePx(
        frogVisualPx: Float,
        isLarge: Boolean,
        cellWidthPx: Int,
        cellHeightPx: Int,
    ): Pair<Float, Float> {
        val ratio = if (isLarge) LARGE_FROG_CELL_WIDTH_RATIO else SMALL_FROG_CELL_WIDTH_RATIO
        val drawW = (frogVisualPx * ratio).coerceAtLeast(1f)
        val cellAspect = cellHeightPx.toFloat() / cellWidthPx.toFloat().coerceAtLeast(1f)
        val drawH = (drawW * cellAspect).coerceAtLeast(1f)
        return drawW to drawH
    }

    /** Computes exact pixel source crop for `frameIndex` inside any `columns x rows` spritesheet resolution. */
    fun computeFrameSourceRect(
        frameIndex: Int,
        sheetWidthPx: Int,
        sheetHeightPx: Int,
        columns: Int = COLUMNS,
        rows: Int = ROWS,
    ): FrogFrameSourceRect {
        val safeCols = columns.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        val safeMax = safeCols * safeRows - 1
        val clamped = frameIndex.coerceIn(0, safeMax)
        val col = clamped % safeCols
        val row = clamped / safeCols
        val x0 = (col * sheetWidthPx) / safeCols
        val x1 = ((col + 1) * sheetWidthPx) / safeCols
        val y0 = (row * sheetHeightPx) / safeRows
        val y1 = ((row + 1) * sheetHeightPx) / safeRows
        return FrogFrameSourceRect(
            x = x0,
            y = y0,
            width = (x1 - x0).coerceAtLeast(1),
            height = (y1 - y0).coerceAtLeast(1),
        )
    }

    /**
     * Anchors the frog cell strictly at bottom-center `(anchorXPx, anchorYPx)` using [footBaselineFraction]
     * so feet rest directly on the grass / lily pad coordinate.
     */
    fun computeBottomCenterDstRect(
        anchorXPx: Float,
        anchorYPx: Float,
        drawWidthPx: Float,
        drawHeightPx: Float,
        footBaselineFraction: Float = FrogSpriteAssetsConfig.JUMP_SHEET_FOOT_BASELINE_FRACTION,
    ): FrogBottomCenterDstRect {
        val w = drawWidthPx.roundToInt().coerceAtLeast(1)
        val h = drawHeightPx.roundToInt().coerceAtLeast(1)
        val left = (anchorXPx - w * 0.5f).roundToInt()
        val top = (anchorYPx - h * footBaselineFraction.coerceIn(0.5f, 1.25f)).roundToInt()
        return FrogBottomCenterDstRect(
            left = left,
            top = top,
            width = w,
            height = h,
        )
    }

    /**
     * Clamps the rendered frog tongue tip `(targetXPx, targetYPx)` from mouth `(startXPx, startYPx)`
     * so visual tongue length never exceeds `maxReachH * screenHeightPx` (`0.44f * H`).
     */
    fun clampTongueTipPx(
        startXPx: Float,
        startYPx: Float,
        targetXPx: Float,
        targetYPx: Float,
        screenHeightPx: Float,
        maxReachH: Float = FrogMotionEngine.MAX_TONGUE_REACH_H,
    ): Pair<Float, Float> {
        val maxPx = (maxReachH * screenHeightPx).coerceAtLeast(1f)
        val dx = targetXPx - startXPx
        val dy = targetYPx - startYPx
        val len = hypot(dx, dy)
        if (len <= maxPx || len <= 1e-4f) return targetXPx to targetYPx
        val ratio = maxPx / len
        return (startXPx + dx * ratio) to (startYPx + dy * ratio)
    }
}
