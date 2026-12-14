package com.example.model

import kotlin.math.roundToInt

/**
 * High-level behavioral target requested by gameplay for a Canvas woodpecker.
 */
enum class WoodpeckerTargetMode {
    /** Flying toward trunk or fleeing away (`/assets/gokien/fly.png` @ 21 FPS). */
    FLYING,

    /** Pecking the tree trunk: plays full 6-frame `START_KNOCKING` (0..5), then loops `CONTINUOUS_KNOCKING` (2x1, 2x2, 2x3 = 3..5) @ 20 FPS. */
    KNOCKING,

    /** Stopped / resting perched on trunk: fixed at frame `1x1` (frame 0 of `knock.png`). */
    STOPPED,
}

/**
 * Concrete 4-state animation playback phase for the woodpecker spritesheets.
 */
enum class WoodpeckerAnimationState {
    /** 2x2 `/assets/gokien/fly.png` looped across frames 0..3 at 21 FPS. */
    FLYING,

    /** 3-col x 2-row `/assets/gokien/knock.png` intro: plays all 6 frames (0..5) once at 20 FPS before entering [CONTINUOUS_KNOCKING]. */
    START_KNOCKING,

    /** 3-col x 2-row `/assets/gokien/knock.png` sustained peck loop: repeats bottom-row frames 2x1, 2x2, 2x3 (indices 3, 4, 5) at 20 FPS. */
    CONTINUOUS_KNOCKING,

    /** Stopped perched on trunk: holds frame 1x1 (index 0 of `knock.png`). */
    STOPPED,
}

/**
 * Per-state resource specification for woodpecker spritesheets.
 */
data class WoodpeckerSpriteSheetSpec(
    val state: WoodpeckerAnimationState,
    val assetPath: String,
    val alternateAssetPaths: List<String> = emptyList(),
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
 * Object-style resource configuration for woodpecker spritesheets:
 * - `/assets/gokien/fly.png`: 2 columns x 2 rows = 4 frames @ 21 FPS (faces LEFT).
 * - `/assets/gokien/knock.png`: 3 columns x 2 rows = 6 frames @ 20 FPS (faces LEFT).
 *   - Row 1 (`1x1`, `1x2`, `1x3` = frames 0, 1, 2): idle pose & knock wind-up.
 *   - Row 2 (`2x1`, `2x2`, `2x3` = frames 3, 4, 5): rapid continuous pecking loop.
 */
object WoodpeckerSpriteAssetsConfig {
    const val FLY_ASSET_PATH: String = "/assets/gokien/fly.png"
    const val KNOCK_ASSET_PATH: String = "/assets/gokien/knock.png"

    val states: Map<WoodpeckerAnimationState, WoodpeckerSpriteSheetSpec> = mapOf(
        WoodpeckerAnimationState.FLYING to WoodpeckerSpriteSheetSpec(
            state = WoodpeckerAnimationState.FLYING,
            assetPath = FLY_ASSET_PATH,
            alternateAssetPaths = listOf("/assets/Frog/fly.png"),
            columns = 2,
            rows = 2,
            totalFrames = 4,
            startFrame = 0,
            endFrame = 3,
            fps = WoodpeckerCanvasController.FLY_FPS,
            loop = true,
            spritesheetFacesRight = false,
        ),
        WoodpeckerAnimationState.START_KNOCKING to WoodpeckerSpriteSheetSpec(
            state = WoodpeckerAnimationState.START_KNOCKING,
            assetPath = KNOCK_ASSET_PATH,
            alternateAssetPaths = listOf("/assets/Frog/knock.png"),
            columns = 3,
            rows = 2,
            totalFrames = 6,
            startFrame = 0,
            endFrame = 5,
            fps = WoodpeckerCanvasController.KNOCK_FPS,
            loop = false,
            spritesheetFacesRight = false,
        ),
        WoodpeckerAnimationState.CONTINUOUS_KNOCKING to WoodpeckerSpriteSheetSpec(
            state = WoodpeckerAnimationState.CONTINUOUS_KNOCKING,
            assetPath = KNOCK_ASSET_PATH,
            alternateAssetPaths = listOf("/assets/Frog/knock.png"),
            columns = 3,
            rows = 2,
            totalFrames = 6,
            startFrame = WoodpeckerCanvasController.KNOCK_LOOP_START_FRAME,
            endFrame = WoodpeckerCanvasController.KNOCK_LOOP_END_FRAME,
            fps = WoodpeckerCanvasController.KNOCK_FPS,
            loop = true,
            spritesheetFacesRight = false,
        ),
        WoodpeckerAnimationState.STOPPED to WoodpeckerSpriteSheetSpec(
            state = WoodpeckerAnimationState.STOPPED,
            assetPath = KNOCK_ASSET_PATH,
            alternateAssetPaths = listOf("/assets/Frog/knock.png"),
            columns = 3,
            rows = 2,
            totalFrames = 6,
            startFrame = WoodpeckerCanvasController.KNOCK_STOP_FRAME,
            endFrame = WoodpeckerCanvasController.KNOCK_STOP_FRAME,
            fps = 1,
            loop = false,
            spritesheetFacesRight = false,
        ),
    )

    fun specFor(state: WoodpeckerAnimationState): WoodpeckerSpriteSheetSpec =
        states.getValue(state)

    /** Converts `/assets/gokien/fly.png` to case-exact Android AssetManager path `gokien/fly.png`. */
    fun resolveAndroidAssetPath(assetPath: String): String =
        assetPath.removePrefix("/assets/").removePrefix("assets/").removePrefix("/")
}

data class WoodpeckerFrameSourceRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

data class WoodpeckerDstRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

data class WoodpeckerAnimPlaybackState(
    val state: WoodpeckerAnimationState = WoodpeckerAnimationState.FLYING,
    val currentFrame: Int = 0,
    val accumulatorMs: Float = 0f,
)

/**
 * Pure Kotlin Delta-Time (`dtMs`) state machine & crop calculator for woodpecker spritesheets:
 * - `FLYING`: 2x2 grid (`fly.png`), frames `0..3` looped @ **21 FPS**.
 * - `START_KNOCKING`: 3-col x 2-row (`knock.png`), runs all 6 frames `0..5` @ **20 FPS**, then seamlessly
 *   enters `CONTINUOUS_KNOCKING`.
 * - `CONTINUOUS_KNOCKING`: loops bottom-row frames `2x1, 2x2, 2x3` (`3, 4, 5`) @ **20 FPS**.
 * - `STOPPED`: holds resting frame `1x1` (`0`).
 */
object WoodpeckerCanvasController {

    const val FLY_FPS: Int = 21
    const val KNOCK_FPS: Int = 20

    const val KNOCK_COLUMNS: Int = 3
    const val KNOCK_ROWS: Int = 2

    /** `1x1` (row 1, col 1) resting/stopped pose on `knock.png`. */
    const val KNOCK_STOP_FRAME: Int = 0

    /** `2x1` (row 2, col 1) first frame of continuous pecking loop (beak strike into bark). */
    const val KNOCK_LOOP_START_FRAME: Int = 3

    /** `2x3` (row 2, col 3) last frame of continuous pecking loop (wind-back before next strike). */
    const val KNOCK_LOOP_END_FRAME: Int = 5

    /** Converts 1-based `(row, col)` grid coordinate on the 2-row x 3-col `knock.png` sheet to 0-based frame index. */
    fun knockFrameIndex(
        row1Based: Int,
        col1Based: Int,
        columns: Int = KNOCK_COLUMNS,
    ): Int {
        val r = (row1Based - 1).coerceAtLeast(0)
        val c = (col1Based - 1).coerceAtLeast(0)
        return r * columns.coerceAtLeast(1) + c
    }

    /** Creates initial playback state for a requested behavioral [targetMode]. */
    fun initialStateFor(targetMode: WoodpeckerTargetMode): WoodpeckerAnimPlaybackState = when (targetMode) {
        WoodpeckerTargetMode.FLYING -> WoodpeckerAnimPlaybackState(
            state = WoodpeckerAnimationState.FLYING,
            currentFrame = 0,
            accumulatorMs = 0f,
        )
        WoodpeckerTargetMode.KNOCKING -> WoodpeckerAnimPlaybackState(
            state = WoodpeckerAnimationState.START_KNOCKING,
            currentFrame = 0,
            accumulatorMs = 0f,
        )
        WoodpeckerTargetMode.STOPPED -> WoodpeckerAnimPlaybackState(
            state = WoodpeckerAnimationState.STOPPED,
            currentFrame = KNOCK_STOP_FRAME,
            accumulatorMs = 0f,
        )
    }

    /**
     * Transitions playback cleanly toward [targetMode]:
     * - Entering `KNOCKING` from `FLYING` or `STOPPED` always starts with full 6-frame `START_KNOCKING` (0..5).
     * - Remaining in `KNOCKING` preserves ongoing `START_KNOCKING` or `CONTINUOUS_KNOCKING` without resetting.
     * - Entering `STOPPED` halts cleanly at frame `0` (`1x1`).
     */
    fun transitionTo(
        current: WoodpeckerAnimPlaybackState,
        targetMode: WoodpeckerTargetMode,
    ): WoodpeckerAnimPlaybackState = when (targetMode) {
        WoodpeckerTargetMode.FLYING -> {
            if (current.state == WoodpeckerAnimationState.FLYING) {
                current
            } else {
                initialStateFor(WoodpeckerTargetMode.FLYING)
            }
        }
        WoodpeckerTargetMode.KNOCKING -> {
            if (current.state == WoodpeckerAnimationState.START_KNOCKING ||
                current.state == WoodpeckerAnimationState.CONTINUOUS_KNOCKING
            ) {
                current
            } else {
                initialStateFor(WoodpeckerTargetMode.KNOCKING)
            }
        }
        WoodpeckerTargetMode.STOPPED -> {
            if (current.state == WoodpeckerAnimationState.STOPPED && current.currentFrame == KNOCK_STOP_FRAME) {
                current
            } else {
                initialStateFor(WoodpeckerTargetMode.STOPPED)
            }
        }
    }

    /**
     * Advances animation by exact millisecond Delta-Time (`dtMs`), independent of display refresh rate.
     */
    fun step(
        current: WoodpeckerAnimPlaybackState,
        dtMs: Float,
    ): WoodpeckerAnimPlaybackState {
        val safeDtMs = dtMs.coerceIn(0f, 150f)
        if (safeDtMs <= 0f) return current

        var state = current.state
        var frame = current.currentFrame
        var accum = current.accumulatorMs.coerceAtLeast(0f) + safeDtMs

        when (state) {
            WoodpeckerAnimationState.STOPPED -> {
                return WoodpeckerAnimPlaybackState(
                    state = WoodpeckerAnimationState.STOPPED,
                    currentFrame = KNOCK_STOP_FRAME,
                    accumulatorMs = 0f,
                )
            }

            WoodpeckerAnimationState.FLYING -> {
                val spec = WoodpeckerSpriteAssetsConfig.specFor(WoodpeckerAnimationState.FLYING)
                val frameDurMs = spec.frameDurationMs()
                if (frame !in spec.startFrame..spec.endFrame) frame = spec.startFrame
                while (accum >= frameDurMs) {
                    accum -= frameDurMs
                    frame = if (frame < spec.endFrame) frame + 1 else spec.startFrame
                }
            }

            WoodpeckerAnimationState.START_KNOCKING,
            WoodpeckerAnimationState.CONTINUOUS_KNOCKING,
            -> {
                val frameDurMs = WoodpeckerSpriteAssetsConfig.specFor(WoodpeckerAnimationState.START_KNOCKING).frameDurationMs()
                while (accum >= frameDurMs) {
                    accum -= frameDurMs
                    if (state == WoodpeckerAnimationState.START_KNOCKING) {
                        if (frame < KNOCK_LOOP_END_FRAME) {
                            frame += 1
                        } else {
                            // Completed all 6 start-knock frames (0..5) -> seamlessly enter continuous loop (3, 4, 5)
                            state = WoodpeckerAnimationState.CONTINUOUS_KNOCKING
                            frame = KNOCK_LOOP_START_FRAME
                        }
                    } else {
                        frame = if (frame in KNOCK_LOOP_START_FRAME until KNOCK_LOOP_END_FRAME) {
                            frame + 1
                        } else {
                            KNOCK_LOOP_START_FRAME
                        }
                    }
                }
            }
        }

        return WoodpeckerAnimPlaybackState(
            state = state,
            currentFrame = frame,
            accumulatorMs = accum,
        )
    }

    /**
     * Scales both `fly.png` (`250x191` cell) and `knock.png` (`156x191` cell) by matched cell height
     * so the woodpecker's body size stays 100% consistent when landing from flight onto the trunk.
     */
    fun computeHeightMatchedDrawSizePx(
        visualSizePx: Float,
        cellWidthPx: Int,
        cellHeightPx: Int,
        heightRatio: Float = 0.94f,
    ): Pair<Float, Float> {
        val drawH = (visualSizePx * heightRatio).coerceAtLeast(1f)
        val widthOverHeight = cellWidthPx.toFloat() / cellHeightPx.toFloat().coerceAtLeast(1f)
        val drawW = (drawH * widthOverHeight).coerceAtLeast(1f)
        return drawW to drawH
    }

    fun computeFrameSourceRect(
        frameIndex: Int,
        sheetWidthPx: Int,
        sheetHeightPx: Int,
        columns: Int,
        rows: Int,
    ): WoodpeckerFrameSourceRect {
        val safeCols = columns.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        val clamped = frameIndex.coerceIn(0, safeCols * safeRows - 1)
        val col = clamped % safeCols
        val row = clamped / safeCols
        val x0 = (col * sheetWidthPx) / safeCols
        val x1 = ((col + 1) * sheetWidthPx) / safeCols
        val y0 = (row * sheetHeightPx) / safeRows
        val y1 = ((row + 1) * sheetHeightPx) / safeRows
        return WoodpeckerFrameSourceRect(
            x = x0,
            y = y0,
            width = (x1 - x0).coerceAtLeast(1),
            height = (y1 - y0).coerceAtLeast(1),
        )
    }

    fun computeCenteredDstRect(
        centerXPx: Float,
        centerYPx: Float,
        drawWidthPx: Float,
        drawHeightPx: Float,
    ): WoodpeckerDstRect {
        val w = drawWidthPx.roundToInt().coerceAtLeast(1)
        val h = drawHeightPx.roundToInt().coerceAtLeast(1)
        val left = (centerXPx - w * 0.5f).roundToInt()
        val top = (centerYPx - h * 0.5f).roundToInt()
        return WoodpeckerDstRect(left = left, top = top, width = w, height = h)
    }
}
