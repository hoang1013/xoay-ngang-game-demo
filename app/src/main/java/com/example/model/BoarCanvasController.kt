package com.example.model

import kotlin.math.roundToInt

/**
 * High-level behavioral target requested by gameplay for a Canvas wild boar (`WILD_BOAR`).
 */
enum class BoarTargetMode {
    /** Walking/approaching/roaming across the meadow (`/assets/boar/walk.png`, 2 cols x 5 rows = 10 frames @ 14 FPS). */
    WALKING,

    /** Fast fleeing run away from the tree (`/assets/boar/walk.png`, 2 cols x 5 rows = 10 frames @ 32 FPS). */
    FLEEING,

    /**
     * Continuous tusk-grinding attack against the tree trunk (`/assets/boar/attack.png`, 2 cols x 4 rows = 8 frames @ 17 FPS):
     * loops smoothly across all 8 frames (`0..7`) without pausing.
     */
    ATTACKING,

    /** Paused/resting in place at the trunk (e.g., during an active duel): holds neutral low-head frame `2x2` (index `3`). */
    STOPPED,
}

/**
 * Concrete animation playback phase for wild boar spritesheets.
 */
enum class BoarAnimationState {
    /** `/assets/boar/walk.png` (2 cols x 5 rows = 10 frames) looped across `0..9` @ 14 FPS. */
    WALKING,

    /** `/assets/boar/walk.png` (2 cols x 5 rows = 10 frames) looped across `0..9` @ 32 FPS while fleeing. */
    FLEEING,

    /** `/assets/boar/attack.png` (2 cols x 4 rows = 8 frames) continuous tusk-grinding loop across `0..7` @ 17 FPS. */
    ATTACKING,

    /** Stopped/paused at trunk: holds neutral stance frame `2x2` (index `3` of `attack.png`). */
    STOPPED,
}

/**
 * Per-state spritesheet specification for wild boar animations.
 */
data class BoarSpriteSheetSpec(
    val state: BoarAnimationState,
    val assetPath: String,
    val columns: Int,
    val rows: Int,
    val totalFrames: Int,
    val startFrame: Int,
    val endFrame: Int,
    val fps: Int,
    val loop: Boolean,
    val spritesheetFacesRight: Boolean = false,
) {
    fun frameDurationMs(): Float = 1000f / fps.coerceAtLeast(1).toFloat()
}

/**
 * Resource configuration for wild boar spritesheets:
 * - `/assets/boar/walk.png` (`920x1790` RGBA): 2 columns x 5 rows = 10 frames @ 14 FPS walking / 32 FPS fleeing, faces LEFT.
 * - `/assets/boar/attack.png` (`1036x1800` RGBA): 2 columns x 4 rows = 8 frames (`0..7`) continuous tusk-grinding loop @ 17 FPS, faces LEFT.
 */
object BoarSpriteAssetsConfig {
    const val WALK_ASSET_PATH: String = "/assets/boar/walk.png"
    const val ATTACK_ASSET_PATH: String = "/assets/boar/attack.png"

    val states: Map<BoarAnimationState, BoarSpriteSheetSpec> = mapOf(
        BoarAnimationState.WALKING to BoarSpriteSheetSpec(
            state = BoarAnimationState.WALKING,
            assetPath = WALK_ASSET_PATH,
            columns = BoarCanvasController.WALK_COLUMNS,
            rows = BoarCanvasController.WALK_ROWS,
            totalFrames = BoarCanvasController.WALK_TOTAL_FRAMES,
            startFrame = 0,
            endFrame = BoarCanvasController.WALK_TOTAL_FRAMES - 1,
            fps = BoarCanvasController.WALK_FPS,
            loop = true,
            spritesheetFacesRight = false,
        ),
        BoarAnimationState.FLEEING to BoarSpriteSheetSpec(
            state = BoarAnimationState.FLEEING,
            assetPath = WALK_ASSET_PATH,
            columns = BoarCanvasController.WALK_COLUMNS,
            rows = BoarCanvasController.WALK_ROWS,
            totalFrames = BoarCanvasController.WALK_TOTAL_FRAMES,
            startFrame = 0,
            endFrame = BoarCanvasController.WALK_TOTAL_FRAMES - 1,
            fps = BoarCanvasController.FLEE_WALK_FPS,
            loop = true,
            spritesheetFacesRight = false,
        ),
        BoarAnimationState.ATTACKING to BoarSpriteSheetSpec(
            state = BoarAnimationState.ATTACKING,
            assetPath = ATTACK_ASSET_PATH,
            columns = BoarCanvasController.ATTACK_COLUMNS,
            rows = BoarCanvasController.ATTACK_ROWS,
            totalFrames = BoarCanvasController.ATTACK_TOTAL_FRAMES,
            startFrame = 0,
            endFrame = BoarCanvasController.ATTACK_LAST_FRAME,
            fps = BoarCanvasController.ATTACK_FPS,
            loop = true,
            spritesheetFacesRight = false,
        ),
        BoarAnimationState.STOPPED to BoarSpriteSheetSpec(
            state = BoarAnimationState.STOPPED,
            assetPath = ATTACK_ASSET_PATH,
            columns = BoarCanvasController.ATTACK_COLUMNS,
            rows = BoarCanvasController.ATTACK_ROWS,
            totalFrames = BoarCanvasController.ATTACK_TOTAL_FRAMES,
            startFrame = BoarCanvasController.ATTACK_STOP_FRAME,
            endFrame = BoarCanvasController.ATTACK_STOP_FRAME,
            fps = 1,
            loop = false,
            spritesheetFacesRight = false,
        ),
    )

    fun specFor(state: BoarAnimationState): BoarSpriteSheetSpec =
        states.getValue(state)

    /** Converts `/assets/boar/walk.png` to case-exact Android AssetManager path `boar/walk.png`. */
    fun resolveAndroidAssetPath(assetPath: String): String =
        assetPath.removePrefix("/assets/").removePrefix("assets/").removePrefix("/")
}

data class BoarFrameSourceRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

data class BoarDstRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

data class BoarAnimPlaybackState(
    val state: BoarAnimationState = BoarAnimationState.WALKING,
    val currentFrame: Int = 0,
    val accumulatorMs: Float = 0f,
)

/**
 * Pure Kotlin Delta-Time (`dtMs`) state machine, stride-locked speed calibration, and crop calculator
 * for wild boar spritesheets:
 * - `WALKING`: 2-col x 5-row (`walk.png`), frames `0..9` looped @ **14 FPS** paired with `0.095 normX/s`.
 * - `FLEEING`: 2-col x 5-row (`walk.png`), frames `0..9` looped @ **32 FPS** paired with `0.22 normX/s`
 *   (exact ~0.068 normX distance per 10-frame stride cycle in both walk & flee so hooves grip the grass without gliding).
 * - `ATTACKING`: 2-col x 4-row (`attack.png`), continuous seamless 8-frame tusk-grinding loop `0..7` @ **17 FPS**
 *   with zero pause/hesitation.
 * - `STOPPED`: holds neutral resting frame `2x2` (index `3`).
 */
object BoarCanvasController {

    const val WALK_COLUMNS: Int = 2
    const val WALK_ROWS: Int = 5
    const val WALK_TOTAL_FRAMES: Int = 10

    const val ATTACK_COLUMNS: Int = 2
    const val ATTACK_ROWS: Int = 4
    const val ATTACK_TOTAL_FRAMES: Int = 8
    const val ATTACK_LAST_FRAME: Int = ATTACK_TOTAL_FRAMES - 1

    const val WALK_FPS: Int = 14
    const val FLEE_WALK_FPS: Int = 32
    const val ATTACK_FPS: Int = 17

    /**
     * Stride-locked normalized horizontal speeds (`16:9` reference viewport):
     * - Walk @ 14 FPS (1.4 cycles/s) x `0.0679 normX/cycle` = `0.095 normX/s`
     * - Flee @ 32 FPS (3.2 cycles/s) x `0.0688 normX/cycle` = `0.220 normX/s`
     * Keeps physical distance per leg cycle matched (~0.49x rendered boar width) so hooves never slide on grass.
     */
    const val WALK_APPROACH_SPEED_NORM_X: Float = 0.095f
    const val FLEE_RUN_SPEED_NORM_X: Float = 0.220f

    /** Neutral low-head stance (`2x2`, index 3) used when paused during duels. */
    const val ATTACK_STOP_FRAME: Int = 3

    /** Upward tusk-grinding frames (`3x2`, `4x1`, `4x2`, `1x1`) where subtle bark chips flake off the trunk. */
    val ATTACK_GRIND_SPARK_FRAMES: Set<Int> = setOf(5, 6, 7, 0)

    /**
     * Body-height-matched draw height ratios:
     * - `walk.png` cell (`460x358`) tightly frames the boar torso (`348 / 358 = 97.2%` of cell height).
     * - `attack.png` cell (`518x450`) reserves upper headroom for upward tusk-grinding (`354 / 450 = 78.7%` torso height).
     * Scaling `attack.png` by `0.84 * (0.972 / 0.787) ≈ 1.04f` keeps body scale identical between walking and grinding.
     */
    const val WALK_HEIGHT_RATIO: Float = 0.84f
    const val ATTACK_HEIGHT_RATIO: Float = 1.04f

    /** Bottom transparent foot pad fraction (`walk.png` averages ~10px/358px ≈ 0.028; `attack.png` ~2px/450px ≈ 0.004). */
    const val WALK_FOOT_PAD_FRACTION: Float = 0.028f
    const val ATTACK_FOOT_PAD_FRACTION: Float = 0.004f

    /** Converts 1-based `(row, col)` coordinate on the 4-row x 2-col `attack.png` sheet to 0-based frame index. */
    fun attackFrameIndex(
        row1Based: Int,
        col1Based: Int,
        columns: Int = ATTACK_COLUMNS,
    ): Int {
        val r = (row1Based - 1).coerceAtLeast(0)
        val c = (col1Based - 1).coerceAtLeast(0)
        return r * columns.coerceAtLeast(1) + c
    }

    /** Creates initial playback state for a requested behavioral [targetMode]. */
    fun initialStateFor(targetMode: BoarTargetMode): BoarAnimPlaybackState = when (targetMode) {
        BoarTargetMode.WALKING -> BoarAnimPlaybackState(
            state = BoarAnimationState.WALKING,
            currentFrame = 0,
            accumulatorMs = 0f,
        )
        BoarTargetMode.FLEEING -> BoarAnimPlaybackState(
            state = BoarAnimationState.FLEEING,
            currentFrame = 0,
            accumulatorMs = 0f,
        )
        BoarTargetMode.ATTACKING -> BoarAnimPlaybackState(
            state = BoarAnimationState.ATTACKING,
            currentFrame = 0,
            accumulatorMs = 0f,
        )
        BoarTargetMode.STOPPED -> BoarAnimPlaybackState(
            state = BoarAnimationState.STOPPED,
            currentFrame = ATTACK_STOP_FRAME,
            accumulatorMs = 0f,
        )
    }

    /**
     * Transitions playback cleanly toward [targetMode]:
     * - Switching between `WALKING` and `FLEEING` preserves gait frame continuity on `walk.png`.
     * - Remaining in `ATTACKING` preserves the continuous 8-frame tusk-grinding cycle without resetting.
     * - Entering `STOPPED` halts cleanly on neutral frame `2x2` (index `3`).
     */
    fun transitionTo(
        current: BoarAnimPlaybackState,
        targetMode: BoarTargetMode,
    ): BoarAnimPlaybackState = when (targetMode) {
        BoarTargetMode.WALKING -> when (current.state) {
            BoarAnimationState.WALKING -> current
            BoarAnimationState.FLEEING -> current.copy(
                state = BoarAnimationState.WALKING,
                currentFrame = current.currentFrame.coerceIn(0, WALK_TOTAL_FRAMES - 1),
            )
            else -> initialStateFor(BoarTargetMode.WALKING)
        }
        BoarTargetMode.FLEEING -> when (current.state) {
            BoarAnimationState.FLEEING -> current
            BoarAnimationState.WALKING -> current.copy(
                state = BoarAnimationState.FLEEING,
                currentFrame = current.currentFrame.coerceIn(0, WALK_TOTAL_FRAMES - 1),
            )
            else -> initialStateFor(BoarTargetMode.FLEEING)
        }
        BoarTargetMode.ATTACKING -> {
            if (current.state == BoarAnimationState.ATTACKING) {
                current
            } else {
                initialStateFor(BoarTargetMode.ATTACKING)
            }
        }
        BoarTargetMode.STOPPED -> {
            if (current.state == BoarAnimationState.STOPPED && current.currentFrame == ATTACK_STOP_FRAME) {
                current
            } else {
                initialStateFor(BoarTargetMode.STOPPED)
            }
        }
    }

    /**
     * Advances animation by exact millisecond Delta-Time (`dtMs`), independent of display refresh rate.
     */
    fun step(
        current: BoarAnimPlaybackState,
        dtMs: Float,
    ): BoarAnimPlaybackState {
        val safeDtMs = dtMs.coerceIn(0f, 150f)
        if (safeDtMs <= 0f) return current

        val state = current.state
        var frame = current.currentFrame
        var accum = current.accumulatorMs.coerceAtLeast(0f) + safeDtMs

        when (state) {
            BoarAnimationState.STOPPED -> {
                return BoarAnimPlaybackState(
                    state = BoarAnimationState.STOPPED,
                    currentFrame = ATTACK_STOP_FRAME,
                    accumulatorMs = 0f,
                )
            }

            BoarAnimationState.WALKING,
            BoarAnimationState.FLEEING,
            BoarAnimationState.ATTACKING,
            -> {
                val spec = BoarSpriteAssetsConfig.specFor(state)
                val frameDurMs = spec.frameDurationMs()
                if (frame !in spec.startFrame..spec.endFrame) frame = spec.startFrame
                while (accum >= frameDurMs) {
                    accum -= frameDurMs
                    frame = if (frame < spec.endFrame) frame + 1 else spec.startFrame
                }
            }
        }

        return BoarAnimPlaybackState(
            state = state,
            currentFrame = frame,
            accumulatorMs = accum,
        )
    }

    /**
     * Computes body-matched draw size (`widthPx x heightPx`) so the boar's torso stays the exact same
     * physical height between `walk.png` and `attack.png`.
     */
    fun computeBodyMatchedDrawSizePx(
        visualSizePx: Float,
        cellWidthPx: Int,
        cellHeightPx: Int,
        state: BoarAnimationState,
    ): Pair<Float, Float> {
        val heightRatio = when (state) {
            BoarAnimationState.WALKING,
            BoarAnimationState.FLEEING,
            -> WALK_HEIGHT_RATIO
            BoarAnimationState.ATTACKING,
            BoarAnimationState.STOPPED,
            -> ATTACK_HEIGHT_RATIO
        }
        val drawH = (visualSizePx * heightRatio).coerceAtLeast(1f)
        val widthOverHeight = cellWidthPx.toFloat() / cellHeightPx.toFloat().coerceAtLeast(1f)
        val drawW = (drawH * widthOverHeight).coerceAtLeast(1f)
        return drawW to drawH
    }

    fun footPadFractionFor(state: BoarAnimationState): Float = when (state) {
        BoarAnimationState.WALKING,
        BoarAnimationState.FLEEING,
        -> WALK_FOOT_PAD_FRACTION
        BoarAnimationState.ATTACKING,
        BoarAnimationState.STOPPED,
        -> ATTACK_FOOT_PAD_FRACTION
    }

    fun computeFrameSourceRect(
        frameIndex: Int,
        sheetWidthPx: Int,
        sheetHeightPx: Int,
        columns: Int,
        rows: Int,
        totalFrames: Int = columns * rows,
    ): BoarFrameSourceRect {
        val safeCols = columns.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        val maxFrame = (totalFrames.coerceIn(1, safeCols * safeRows)) - 1
        val clamped = frameIndex.coerceIn(0, maxFrame)
        val col = clamped % safeCols
        val row = clamped / safeCols
        val x0 = (col * sheetWidthPx) / safeCols
        val x1 = ((col + 1) * sheetWidthPx) / safeCols
        val y0 = (row * sheetHeightPx) / safeRows
        val y1 = ((row + 1) * sheetHeightPx) / safeRows
        return BoarFrameSourceRect(
            x = x0,
            y = y0,
            width = (x1 - x0).coerceAtLeast(1),
            height = (y1 - y0).coerceAtLeast(1),
        )
    }

    /**
     * Anchors the boar's actual hoof baseline flush to the bottom-center of its world container box
     * (`y = canvasHeightPx`), compensating for transparent bottom cell margins so walk -> attack never shifts vertically.
     */
    fun computeBottomCenterDstRect(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        drawWidthPx: Float,
        drawHeightPx: Float,
        footPadFraction: Float = 0f,
    ): BoarDstRect {
        val w = drawWidthPx.roundToInt().coerceAtLeast(1)
        val h = drawHeightPx.roundToInt().coerceAtLeast(1)
        val left = (canvasWidthPx * 0.5f - w * 0.5f).roundToInt()
        val padPx = (h * footPadFraction.coerceIn(0f, 0.25f)).roundToInt()
        val top = (canvasHeightPx - h + padPx).roundToInt()
        return BoarDstRect(left = left, top = top, width = w, height = h)
    }
}
