package com.example.model.stone

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.example.model.TreeGeometryHelper
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Module: CameraTransition
 *
 * Smooth transition pipeline between the main meadow scene (tree on left, resting organic
 * boulder near roots) and the top-down stone tracing surface:
 * 1. [Phase.ACTIVATING_CUE] (~0.42s): Highlights and gently rumbles the resting stone in sync
 *    with the cheerful activation chime right before zooming in.
 * 2. [Phase.ENTERING_STONE] (~0.70s): Smoothly zooms onto the boulder and interpolates from
 *    oblique perspective to a stable top-down tracing surface.
 * 3. [Phase.STONE_TOP_DOWN]: Unlocks full minigame interaction (groove, grass tufts, snail).
 * 4. [Phase.EXITING_STONE] (~0.70s): Smoothly zooms back out and restores oblique main scene.
 */
object CameraTransition {

    const val ACTIVATION_CUE_DURATION_SEC: Float = 0.42f
    const val DURATION_SEC: Float = 0.70f

    /**
     * Normalized position of the passive garden boulder on the main Knowledge Tree meadow (Lv 1–7):
     * sits naturally beside the tree roots on the sunlit grass, clear of tree trunk (0.50f),
     * mushroom (0.39f), bottom-left HUD, and bottom-right Wooden Chest.
     */
    const val STONE_WORLD_NORM_X: Float = 0.73f
    const val STONE_WORLD_NORM_Y: Float = 0.695f

    /**
     * Perspective layout for the permanent meadow garden boulder across all 16 tree levels:
     * - Levels 1–7: full clear size (`1.0f`) at `(0.73f, 0.695f)`.
     * - Levels 8–16: smoothly scales down (`0.65f -> 0.49f`) and nudges gently outward so
     *   massive mature/ancient roots never cover it while keeping natural perspective scale.
     */
    data class StoneWorldLayout(
        val anchorNorm: Offset,
        val restingScale: Float,
        val obstacleHalfWidth: Float,
    )

    fun stoneLayoutForLevel(displayTreeLevel: Int): StoneWorldLayout {
        val level = displayTreeLevel.coerceIn(1, 16)
        if (level <= 7) {
            return StoneWorldLayout(
                anchorNorm = Offset(STONE_WORLD_NORM_X, STONE_WORLD_NORM_Y),
                restingScale = 1.0f,
                obstacleHalfWidth = 0.105f,
            )
        }
        // Levels 8..16: progress 0f (Lv 8) -> 1f (Lv 16)
        val growthT = ((level - 8) / 8f).coerceIn(0f, 1f)
        val scale = lerp(0.65f, 0.50f, growthT)
        val anchorX = lerp(0.762f, 0.800f, growthT)
        val anchorY = lerp(0.701f, 0.713f, growthT)
        val halfWidth = lerp(0.072f, 0.055f, growthT)
        return StoneWorldLayout(
            anchorNorm = Offset(anchorX, anchorY),
            restingScale = scale,
            obstacleHalfWidth = halfWidth,
        )
    }

    enum class Phase {
        MAIN_SCENE,
        ACTIVATING_CUE,
        ENTERING_STONE,
        STONE_TOP_DOWN,
        EXITING_STONE,
    }

    data class CameraState(
        val phase: Phase = Phase.MAIN_SCENE,
        /** Raw linear zoom progress in [0f..1f]: 0 = main oblique scene, 1 = top-down stone view. */
        val rawProgress: Float = 0f,
        /** Raw linear progress in [0f..1f] during [Phase.ACTIVATING_CUE] pre-zoom highlight & chime. */
        val cueProgress: Float = 0f,
    ) {
        val isTransitioning: Boolean
            get() = phase == Phase.ACTIVATING_CUE ||
                phase == Phase.ENTERING_STONE ||
                phase == Phase.EXITING_STONE

        val isTopDownReady: Boolean
            get() = phase == Phase.STONE_TOP_DOWN

        val easedProgress: Float
            get() = easeInOutCubic(rawProgress.coerceIn(0f, 1f))
    }

    /**
     * Resolved per-frame geometric transform used by [StoneAndGrassRenderer]
     * and pointer hit-testing.
     */
    data class CameraPose(
        /** Eased interpolation t in [0f..1f]. */
        val t: Float,
        /** Stone center in screen pixel space. */
        val stoneCenter: Offset,
        /** Stone overall horizontal span in pixels. */
        val stoneWidthPx: Float,
        /** Stone overall vertical span in pixels (foreshortened in oblique, fuller in top-down). */
        val stoneHeightPx: Float,
        /** 0.56f oblique squash -> 0.92f true top-down circularity. */
        val verticalTiltFactor: Float,
        /** Visible 3D stone side-bevel depth in pixels (rich faceted flanks in oblique, subtle rocky rim top-down). */
        val stoneSideDepthPx: Float,
        /** Scale applied to surrounding world elements (tree, meadow) to match zoom-in continuity. */
        val worldZoomScale: Float,
        /** Pan offset applied to surrounding world elements as camera locks onto the stone. */
        val worldPanOffset: Offset,
        /** Soft radial/ambient veil dimming distant surroundings as top-down focus engages. */
        val focusVeilAlpha: Float,
        /** Inner tracing rectangle on the flat stone face where NUMBER_PATHS (0..1) maps 1:1. */
        val traceRect: Rect,
        /** 0f..1f luminous notification halo strength during activation chime & early zoom. */
        val stoneCueHighlight: Float = 0f,
        /** 0f..1f normalized expansion progress for the activation notification ripple ring. */
        val stoneCueRippleProgress: Float = 0f,
        /** Subtle horizontal stone tremor offset (pixels) during activation cue. */
        val stoneCueShakeX: Float = 0f,
        /**
         * 0f in resting MAIN_SCENE / early zoom; smoothly ramps 0f -> 1f ONLY as the stone stabilizes
         * in top-down view (`t >= 0.68f`) so the number groove, grass tufts, and snail appear cleanly on arrival.
         */
        val minigameRevealAlpha: Float = 0f,
    )

    /**
     * Unified Single-World-Space camera transform applied directly to the live Knowledge Tree
     * world container (`TransformOrigin(0f, 0f)`). Guarantees:
     * 1. Zero pixel drift: the stone's world anchor tracks `lerp(mainStoneCenter, topDownStoneCenter, t)` 1:1.
     * 2. Zero exposed edges: all 4 world boundaries remain strictly outside `[0..W] x [0..H]` across all 16 levels.
     * 3. Natural framing: the single original Knowledge Tree remains authentically framed on the left side.
     */
    data class WorldCameraTransform(
        val scale: Float,
        val txPx: Float,
        val tyPx: Float,
        val targetStoneNorm: Offset,
        val treeScreenBasePx: Offset,
        val treeScreenTopY: Float,
        val treeScreenWidthPx: Float,
    )

    /**
     * Returns the normalized screen center `(0..1)` for the stone in top-down view, gently shifting
     * rightward for higher tree levels (Lv 8–16) so both the real Knowledge Tree on the left and
     * the boulder surface stay naturally framed without overlapping.
     */
    fun resolveTopDownStoneCenterNorm(
        treeLevel: Int,
        isFreePlay: Boolean,
    ): Offset {
        val layout = stoneLayoutForLevel(treeLevel)
        val anchorShift = (layout.anchorNorm.x - STONE_WORLD_NORM_X).coerceAtLeast(0f)
        return if (isFreePlay) {
            Offset(
                x = (0.595f + anchorShift * 0.65f).coerceIn(0.585f, 0.642f),
                y = 0.480f,
            )
        } else {
            Offset(
                x = (0.555f + anchorShift * 0.55f).coerceIn(0.550f, 0.600f),
                y = 0.515f,
            )
        }
    }

    /**
     * Computes the live Single-World-Space camera transform `(scale, txPx, tyPx)` and the exact
     * post-transform screen bounds of the single original Knowledge Tree for any tree level (1–16).
     */
    fun resolveWorldCamera(
        state: CameraState,
        canvasSize: Size,
        treeLevel: Int,
        treeHeightFrac: Float,
        cameraPanY: Float,
        isFreePlay: Boolean,
    ): WorldCameraTransform {
        val w = canvasSize.width.coerceAtLeast(1f)
        val h = canvasSize.height.coerceAtLeast(1f)
        val t = state.easedProgress
        val layout = stoneLayoutForLevel(treeLevel)

        val stoneWorldNormX = layout.anchorNorm.x
        val stoneWorldNormY = TreeGeometryHelper.worldToScreenNormY(layout.anchorNorm.y, cameraPanY)
        val targetNorm = resolveTopDownStoneCenterNorm(treeLevel = treeLevel, isFreePlay = isFreePlay)

        // Minimum scale guaranteeing zero exposed edges on right & bottom (left & top are always covered)
        val minScaleRight = (1f - targetNorm.x) / (1f - stoneWorldNormX).coerceAtLeast(0.15f)
        val minScaleBottom = (1f - targetNorm.y) / (1f - stoneWorldNormY).coerceAtLeast(0.20f)
        val baseZoom = if (isFreePlay) 1.74f else 1.72f
        val targetScale = maxOf(baseZoom, minScaleRight + 0.02f, minScaleBottom + 0.02f)

        val scale = lerp(1f, targetScale, t)
        val stoneWorldX = stoneWorldNormX * w
        val stoneWorldY = stoneWorldNormY * h
        val targetTx = targetNorm.x * w - stoneWorldX * targetScale
        val targetTy = targetNorm.y * h - stoneWorldY * targetScale
        val tx = targetTx * t
        val ty = targetTy * t

        val treeWorldX = TreeGeometryHelper.TREE_CENTER_X * w
        val treeWorldY = TreeGeometryHelper.worldToScreenNormY(TreeGeometryHelper.TREE_GROUND_Y, cameraPanY) * h
        val treeScreenBaseX = treeWorldX * scale + tx
        val treeScreenBaseY = treeWorldY * scale + ty
        val safeHeightFrac = treeHeightFrac.coerceIn(0.22f, 2.5f)
        val treeScreenTopY = treeScreenBaseY - (h * safeHeightFrac * scale)
        val treeScreenWidthPx = min(w * 0.28f, h * safeHeightFrac.coerceIn(0.26f, 0.95f) * 0.82f) * scale

        return WorldCameraTransform(
            scale = scale,
            txPx = tx,
            tyPx = ty,
            targetStoneNorm = targetNorm,
            treeScreenBasePx = Offset(treeScreenBaseX, treeScreenBaseY),
            treeScreenTopY = treeScreenTopY,
            treeScreenWidthPx = treeScreenWidthPx,
        )
    }

    /**
     * Starts the full automatic activation sequence: brief stone highlight + chime cue (~0.42s),
     * followed automatically by smooth zoom + oblique-to-top-down camera transition (~0.70s).
     */
    fun startActivationAndEnter(state: CameraState): CameraState =
        state.copy(
            phase = Phase.ACTIVATING_CUE,
            rawProgress = 0f,
            cueProgress = 0f,
        )

    /**
     * Starts the zoom + oblique-to-top-down transition directly (0.70s).
     */
    fun startEnter(state: CameraState): CameraState =
        state.copy(phase = Phase.ENTERING_STONE, cueProgress = 1f)

    fun startExit(state: CameraState): CameraState =
        state.copy(phase = Phase.EXITING_STONE, cueProgress = 0f)

    fun snapToMain(): CameraState =
        CameraState(phase = Phase.MAIN_SCENE, rawProgress = 0f, cueProgress = 0f)

    data class StepResult(
        val nextState: CameraState,
        val justStartedZoom: Boolean = false,
        val justFinishedEntering: Boolean = false,
        val justFinishedExiting: Boolean = false,
    )

    fun step(state: CameraState, dtSec: Float): StepResult {
        val dt = dtSec.coerceIn(0f, 0.05f)
        return when (state.phase) {
            Phase.MAIN_SCENE, Phase.STONE_TOP_DOWN -> StepResult(state)
            Phase.ACTIVATING_CUE -> {
                val nextCue = (state.cueProgress + dt / ACTIVATION_CUE_DURATION_SEC).coerceAtMost(1f)
                if (nextCue >= 1f) {
                    StepResult(
                        nextState = CameraState(
                            phase = Phase.ENTERING_STONE,
                            rawProgress = 0f,
                            cueProgress = 1f,
                        ),
                        justStartedZoom = true,
                    )
                } else {
                    StepResult(
                        nextState = state.copy(
                            phase = Phase.ACTIVATING_CUE,
                            rawProgress = 0f,
                            cueProgress = nextCue,
                        ),
                    )
                }
            }
            Phase.ENTERING_STONE -> {
                val nextRaw = (state.rawProgress + dt / DURATION_SEC).coerceAtMost(1f)
                if (nextRaw >= 1f) {
                    StepResult(
                        nextState = CameraState(
                            phase = Phase.STONE_TOP_DOWN,
                            rawProgress = 1f,
                            cueProgress = 0f,
                        ),
                        justFinishedEntering = true,
                    )
                } else {
                    StepResult(
                        nextState = state.copy(
                            phase = Phase.ENTERING_STONE,
                            rawProgress = nextRaw,
                        ),
                    )
                }
            }
            Phase.EXITING_STONE -> {
                val nextRaw = (state.rawProgress - dt / DURATION_SEC).coerceAtLeast(0f)
                if (nextRaw <= 0f) {
                    StepResult(
                        nextState = CameraState(
                            phase = Phase.MAIN_SCENE,
                            rawProgress = 0f,
                            cueProgress = 0f,
                        ),
                        justFinishedExiting = true,
                    )
                } else {
                    StepResult(
                        nextState = state.copy(
                            phase = Phase.EXITING_STONE,
                            rawProgress = nextRaw,
                        ),
                    )
                }
            }
        }
    }

    /**
     * Computes the exact interpolated stone placement, oblique-to-top-down tilt,
     * world zoom/pan, activation highlight/tremor, top-down reveal alpha, and tracing rectangle.
     * Both the resting meadow boulder and the active zoom overlay call this with the same
     * [restingCenterNorm] so the handoff at `t = 0f` is pixel-identical.
     */
    fun resolvePose(
        state: CameraState,
        canvasSize: Size,
        restingCenterNorm: Offset = Offset(STONE_WORLD_NORM_X, STONE_WORLD_NORM_Y),
        isTwoDigit: Boolean = false,
        restingScale: Float = 1.0f,
        isFreePlay: Boolean = false,
        treeLevel: Int = 1,
    ): CameraPose {
        val w = canvasSize.width.coerceAtLeast(1f)
        val h = canvasSize.height.coerceAtLeast(1f)
        val t = state.easedProgress

        // Oblique resting garden boulder anchored naturally beside the Knowledge Tree roots
        val mainStoneCenter = Offset(x = w * restingCenterNorm.x, y = h * restingCenterNorm.y)
        val mainStoneWidthPx = min(w * 0.165f, h * 0.31f) * restingScale.coerceIn(0.42f, 1.15f)

        // Top-down close-up view: locked 1:1 to WorldCameraTransform.targetStoneNorm so the boulder
        // stays glued to the exact meadow spot while framing the single real Knowledge Tree on the left.
        val topDownNorm = resolveTopDownStoneCenterNorm(treeLevel = treeLevel, isFreePlay = isFreePlay)
        val topDownStoneCenter = Offset(
            x = w * topDownNorm.x,
            y = h * topDownNorm.y,
        )
        val topDownStoneWidthPx = min(w * 0.62f, h * 0.84f) * (if (isFreePlay) 0.88f else 1.08f)

        val stoneCenter = lerpOffset(mainStoneCenter, topDownStoneCenter, t)
        val stoneWidthPx = lerp(mainStoneWidthPx, topDownStoneWidthPx, t)

        // Oblique -> Top-Down perspective shift
        val verticalTiltFactor = lerp(0.56f, 0.90f, t)
        val stoneHeightPx = stoneWidthPx * verticalTiltFactor
        val stoneSideDepthPx = lerp(stoneWidthPx * 0.17f, stoneWidthPx * 0.036f, t)

        // World zoom metadata (actual Single-World-Space camera transform is resolved by resolveWorldCamera)
        val worldZoomScale = lerp(1.0f, 1.74f, t)
        val worldPanOffset = Offset(
            x = (topDownStoneCenter.x - mainStoneCenter.x) * t,
            y = (topDownStoneCenter.y - mainStoneCenter.y) * t,
        )
        // Zero opaque/dimming overlay scrim: keep the real main world & Knowledge Tree crisp and clear
        val focusVeilAlpha = 0f

        // Activation cue highlight & subtle tremor during ACTIVATING_CUE, blending smoothly into early zoom
        val cueP = state.cueProgress.coerceIn(0f, 1f)
        val stoneCueHighlight = when (state.phase) {
            Phase.ACTIVATING_CUE -> (0.35f + 0.65f * sin(cueP * PI).toFloat()).coerceIn(0f, 1f)
            Phase.ENTERING_STONE -> (1f - t * 2.1f).coerceIn(0f, 1f) * 0.55f
            else -> 0f
        }
        val stoneCueRippleProgress = if (state.phase == Phase.ACTIVATING_CUE) cueP else 0f
        val stoneCueShakeX = if (state.phase == Phase.ACTIVATING_CUE) {
            sin(cueP * 6f * PI.toFloat()) * (1f - cueP * 0.35f) * (stoneWidthPx * 0.024f)
        } else {
            0f
        }

        // Reveal the number groove, grass tufts, and snail ONLY once zoom + top-down transition stabilizes
        val minigameRevealAlpha = when (state.phase) {
            Phase.MAIN_SCENE, Phase.ACTIVATING_CUE -> 0f
            Phase.STONE_TOP_DOWN -> 1f
            Phase.ENTERING_STONE -> ((t - 0.68f) / 0.32f).coerceIn(0f, 1f)
            Phase.EXITING_STONE -> ((t - 0.45f) / 0.55f).coerceIn(0f, 1f)
        }

        // Tracing frame inset inside the flat top face of the faceted garden rock
        val traceWidth = stoneWidthPx * if (isTwoDigit) 0.64f else 0.52f
        val traceHeight = stoneHeightPx * if (isTwoDigit) 0.60f else 0.64f
        val topFaceOffsetY = lerp(-stoneHeightPx * 0.10f, -stoneHeightPx * 0.02f, t)
        val traceRect = Rect(
            left = stoneCenter.x - traceWidth * 0.5f,
            top = stoneCenter.y + topFaceOffsetY - traceHeight * 0.5f,
            right = stoneCenter.x + traceWidth * 0.5f,
            bottom = stoneCenter.y + topFaceOffsetY + traceHeight * 0.5f,
        )

        return CameraPose(
            t = t,
            stoneCenter = stoneCenter,
            stoneWidthPx = stoneWidthPx,
            stoneHeightPx = stoneHeightPx,
            verticalTiltFactor = verticalTiltFactor,
            stoneSideDepthPx = stoneSideDepthPx,
            worldZoomScale = worldZoomScale,
            worldPanOffset = worldPanOffset,
            focusVeilAlpha = focusVeilAlpha,
            traceRect = traceRect,
            stoneCueHighlight = stoneCueHighlight,
            stoneCueRippleProgress = stoneCueRippleProgress,
            stoneCueShakeX = stoneCueShakeX,
            minigameRevealAlpha = minigameRevealAlpha,
        )
    }

    /**
     * Converts a screen-space pointer/touch position into normalized stone-surface coordinates `(0.0..1.0)`,
     * accurately accounting for the current camera zoom, stone pan, and oblique-to-top-down perspective tilt.
     */
    fun screenToStoneNormalized(
        screenOffset: Offset,
        pose: CameraPose,
    ): NormalizedPoint {
        val rect = pose.traceRect
        val w = rect.width.coerceAtLeast(1f)
        val h = rect.height.coerceAtLeast(1f)
        val nx = if (screenOffset.x.isFinite()) (screenOffset.x - rect.left) / w else 0.5f
        val ny = if (screenOffset.y.isFinite()) (screenOffset.y - rect.top) / h else 0.5f
        return NormalizedPoint(x = nx, y = ny)
    }

    private fun easeInOutCubic(x: Float): Float =
        if (x < 0.5f) {
            4f * x * x * x
        } else {
            1f - (-2f * x + 2f).pow(3) / 2f
        }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
        Offset(lerp(a.x, b.x, t), lerp(a.y, b.y, t))
}
