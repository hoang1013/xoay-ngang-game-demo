package com.example.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Concrete animation modes for the Squirrel Canvas spritesheet renderer:
 * - [JUMP_GRASS]: `/assets/Squirl/Jump.png` (2x2 = 4 frames @ 20 FPS, faces LEFT) for hopping across the meadow grass.
 * - [CLIMB_TRUNK]: `/assets/Squirl/Run.png` (2x2 = 4 frames @ 20 FPS, faces LEFT) for running up/down the tree trunk.
 * - [ON_TREE]: `/assets/Squirl/ontree.png` (1x1 foliage-peeking pose) with smooth chest breathing on the tree.
 */
enum class SquirrelAnimationState {
    JUMP_GRASS,
    CLIMB_TRUNK,
    ON_TREE,
}

/**
 * Per-state spritesheet specification for `/assets/Squirl/...`.
 */
data class SquirrelSpriteSheetSpec(
    val state: SquirrelAnimationState,
    val assetPath: String,
    val alternateAssetPaths: List<String> = emptyList(),
    val columns: Int,
    val rows: Int,
    val totalFrames: Int,
    val fps: Int,
    val loop: Boolean,
    /** Whether the raw PNG spritesheet artwork faces RIGHT by default (`Jump.png` & `Run.png` face LEFT -> `false`). */
    val spritesheetFacesRight: Boolean = false,
    /** Default mouth anchor (fraction 0..1 from left & top of cell in the artwork's native orientation). */
    val mouthFractionX: Float = 0.16f,
    val mouthFractionY: Float = 0.60f,
    /** Optional per-frame exact mouth anchors `(fracX, fracY)` measured from each cell of the 2x2 spritesheet. */
    val frameMouthFractions: List<Pair<Float, Float>> = emptyList(),
) {
    fun frameDurationMs(): Float = 1000f / fps.coerceAtLeast(1).toFloat()

    fun mouthFractionForFrame(frameIndex: Int): Pair<Float, Float> {
        if (frameMouthFractions.isEmpty()) return mouthFractionX to mouthFractionY
        return frameMouthFractions[frameIndex.coerceIn(0, frameMouthFractions.lastIndex)]
    }
}

/**
 * Resource configuration for the Squirrel spritesheets:
 * - `/assets/Squirl/Jump.png`: 2 columns x 2 rows (W x H) @ **20 FPS** (faces LEFT; hopping on grass).
 * - `/assets/Squirl/Run.png`: 2 columns x 2 rows (W x H) @ **20 FPS** (faces LEFT; running along tree trunk).
 * - `/assets/Squirl/ontree.png`: 1x1 static canopy-peeking sprite with smooth breathing transform.
 */
object SquirrelSpriteAssetsConfig {
    const val JUMP_ASSET_PATH: String = "/assets/Squirl/Jump.png"
    const val RUN_ASSET_PATH: String = "/assets/Squirl/Run.png"
    const val ON_TREE_ASSET_PATH: String = "/assets/Squirl/ontree.png"

    val states: Map<SquirrelAnimationState, SquirrelSpriteSheetSpec> = mapOf(
        SquirrelAnimationState.JUMP_GRASS to SquirrelSpriteSheetSpec(
            state = SquirrelAnimationState.JUMP_GRASS,
            assetPath = JUMP_ASSET_PATH,
            alternateAssetPaths = listOf(
                "/assets/Squirl/jump.png",
                "/assets/squirrel/Jump.png",
                "/assets/squirrel/jump.png",
            ),
            columns = SquirrelCanvasController.JUMP_COLUMNS,
            rows = SquirrelCanvasController.JUMP_ROWS,
            totalFrames = SquirrelCanvasController.JUMP_COLUMNS * SquirrelCanvasController.JUMP_ROWS,
            fps = SquirrelCanvasController.JUMP_FPS,
            loop = true,
            spritesheetFacesRight = false,
            mouthFractionX = 0.17f,
            mouthFractionY = 0.61f,
            // Measured directly from the 4 cells of `/assets/Squirl/Jump.png` (native LEFT-facing):
            // 0: crouch ready | 1: takeoff rear-up | 2: mid-air stretch | 3: landing reach
            frameMouthFractions = listOf(
                0.15f to 0.72f,
                0.22f to 0.50f,
                0.15f to 0.49f,
                0.17f to 0.72f,
            ),
        ),
        SquirrelAnimationState.CLIMB_TRUNK to SquirrelSpriteSheetSpec(
            state = SquirrelAnimationState.CLIMB_TRUNK,
            assetPath = RUN_ASSET_PATH,
            alternateAssetPaths = listOf(
                "/assets/Squirl/run.png",
                "/assets/squirrel/Run.png",
                "/assets/squirrel/run.png",
            ),
            columns = SquirrelCanvasController.RUN_COLUMNS,
            rows = SquirrelCanvasController.RUN_ROWS,
            totalFrames = SquirrelCanvasController.RUN_COLUMNS * SquirrelCanvasController.RUN_ROWS,
            fps = SquirrelCanvasController.RUN_FPS,
            loop = true,
            spritesheetFacesRight = false,
            mouthFractionX = 0.08f,
            mouthFractionY = 0.53f,
            // Measured directly from the 4 cells of `/assets/Squirl/Run.png` (native LEFT-facing):
            frameMouthFractions = listOf(
                0.10f to 0.55f,
                0.08f to 0.47f,
                0.07f to 0.52f,
                0.07f to 0.57f,
            ),
        ),
        SquirrelAnimationState.ON_TREE to SquirrelSpriteSheetSpec(
            state = SquirrelAnimationState.ON_TREE,
            assetPath = ON_TREE_ASSET_PATH,
            alternateAssetPaths = listOf(
                "/assets/Squirl/OnTree.png",
                "/assets/Squirl/onTree.png",
                "/assets/squirrel/ontree.png",
                "/assets/squirrel/OnTree.png",
            ),
            columns = 1,
            rows = 1,
            totalFrames = 1,
            fps = 1,
            loop = false,
            spritesheetFacesRight = false,
            mouthFractionX = 0.50f,
            mouthFractionY = 0.54f,
        ),
    )

    fun specFor(state: SquirrelAnimationState): SquirrelSpriteSheetSpec = states.getValue(state)

    /** Converts `/assets/Squirl/Jump.png` to Android AssetManager path `Squirl/Jump.png`. */
    fun resolveAndroidAssetPath(assetPath: String): String =
        assetPath.removePrefix("/assets/").removePrefix("assets/").removePrefix("/")
}

data class SquirrelFrameSourceRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

data class SquirrelDstRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

data class SquirrelAnimPlaybackState(
    val state: SquirrelAnimationState = SquirrelAnimationState.JUMP_GRASS,
    val currentFrame: Int = 0,
    val accumulatorMs: Float = 0f,
)

/**
 * Smooth breathing transform parameters for `/assets/Squirl/ontree.png` (and stationary idle).
 */
data class SquirrelBreathingTransform(
    val scaleX: Float,
    val scaleY: Float,
    val offsetYFraction: Float,
    val swayDeg: Float,
)

/**
 * Pure Kotlin Delta-Time (`dtMs`) animation controller, frame cropper, breathing curve,
 * and mouth-anchor calculator for the Squirrel spritesheets.
 */
object SquirrelCanvasController {
    const val JUMP_COLUMNS: Int = 2
    const val JUMP_ROWS: Int = 2
    const val JUMP_FPS: Int = 20

    const val RUN_COLUMNS: Int = 2
    const val RUN_ROWS: Int = 2
    const val RUN_FPS: Int = 20

    /** Calm living breathing cycle duration in milliseconds for `ontree.png`. */
    const val ON_TREE_BREATH_CYCLE_MS: Int = 2200

    /** Vertical pivot fraction right on the foliage seam of `ontree.png` so breathing rises naturally from the leaves. */
    const val ON_TREE_FOLIAGE_SEAM_FRAC_Y: Float = 0.56f

    /** Mouth anchor for the procedural vector fallback (`SpeciesId.SQUIRREL`) when facing right. */
    const val FALLBACK_VECTOR_MOUTH_FRAC_X: Float = 0.79f
    const val FALLBACK_VECTOR_MOUTH_FRAC_Y: Float = 0.45f

    fun initialStateFor(state: SquirrelAnimationState): SquirrelAnimPlaybackState =
        SquirrelAnimPlaybackState(
            state = state,
            currentFrame = 0,
            accumulatorMs = 0f,
        )

    /**
     * Strictly locks the 4 frames of `/assets/Squirl/Jump.png` 1-to-1 to normalized [hopProgress]:
     * - `< 0.22f` -> frame 0 (crouch / takeoff)
     * - `< 0.52f` -> frame 1 (rising reach)
     * - `< 0.80f` -> frame 2 (mid-air apex)
     * - `>= 0.80f` -> frame 3 (landing / touchdown)
     */
    fun jumpFrameForProgress(hopProgress: Float): Int {
        val p = hopProgress.coerceIn(0f, 1f)
        return when {
            p < 0.22f -> 0
            p < 0.52f -> 1
            p < 0.80f -> 2
            else -> 3
        }
    }

    /**
     * Advances the active squirrel spritesheet state by exact millisecond Delta-Time (`dtMs`).
     * - For [SquirrelAnimationState.ON_TREE], holds single frame `0` (breathing is driven continuously).
     * - For [SquirrelAnimationState.JUMP_GRASS] when [isMoving] is `false`, settles cleanly at frame `0`.
     * - For active grass hops (`JUMP_GRASS`) and trunk runs (`CLIMB_TRUNK`), loops all 4 frames (`0..3`) @ **20 FPS**.
     */
    fun step(
        current: SquirrelAnimPlaybackState,
        dtMs: Float,
        isMoving: Boolean,
    ): SquirrelAnimPlaybackState {
        val spec = SquirrelSpriteAssetsConfig.specFor(current.state)
        if (current.state == SquirrelAnimationState.ON_TREE || spec.totalFrames <= 1) {
            return SquirrelAnimPlaybackState(
                state = current.state,
                currentFrame = 0,
                accumulatorMs = 0f,
            )
        }
        if (current.state == SquirrelAnimationState.JUMP_GRASS && !isMoving) {
            return SquirrelAnimPlaybackState(
                state = current.state,
                currentFrame = 0,
                accumulatorMs = 0f,
            )
        }
        val safeDtMs = dtMs.coerceIn(0f, 150f)
        if (safeDtMs <= 0f) return current

        val frameDurMs = spec.frameDurationMs()
        var frame = current.currentFrame.coerceIn(0, spec.totalFrames - 1)
        var accum = current.accumulatorMs.coerceAtLeast(0f) + safeDtMs
        while (accum >= frameDurMs) {
            accum -= frameDurMs
            frame = (frame + 1) % spec.totalFrames
        }
        return SquirrelAnimPlaybackState(
            state = current.state,
            currentFrame = frame,
            accumulatorMs = accum,
        )
    }

    /**
     * Computes a gentle, natural chest-breathing rise & subtle squash/stretch for `ontree.png`.
     * Keeps `swayDeg = 0f` so the horizontal foliage cutout edge stays flush and level with the tree canopy.
     */
    fun computeOnTreeBreathingTransform(
        breathPhaseRad: Float,
        peekPulse: Float = 0f,
    ): SquirrelBreathingTransform {
        // Raised cosine (0..1) gives a relaxed inhale rise & soft exhale settle
        val breath01 = 0.5f - 0.5f * cos(breathPhaseRad)
        val clampedPulse = peekPulse.coerceIn(0f, 1f)
        val scaleY = 1f + 0.055f * breath01 + 0.040f * clampedPulse
        val scaleX = 1f - 0.022f * breath01 - 0.014f * clampedPulse
        val offsetYFraction = -0.028f * breath01 - 0.075f * clampedPulse
        return SquirrelBreathingTransform(
            scaleX = scaleX,
            scaleY = scaleY,
            offsetYFraction = offsetYFraction,
            swayDeg = 0f,
        )
    }

    fun computeFrameSourceRect(
        frameIndex: Int,
        sheetWidthPx: Int,
        sheetHeightPx: Int,
        columns: Int,
        rows: Int,
    ): SquirrelFrameSourceRect {
        val safeCols = columns.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        val clamped = frameIndex.coerceIn(0, safeCols * safeRows - 1)
        val col = clamped % safeCols
        val row = clamped / safeCols
        val x0 = (col * sheetWidthPx) / safeCols
        val x1 = ((col + 1) * sheetWidthPx) / safeCols
        val y0 = (row * sheetHeightPx) / safeRows
        val y1 = ((row + 1) * sheetHeightPx) / safeRows
        return SquirrelFrameSourceRect(
            x = x0,
            y = y0,
            width = (x1 - x0).coerceAtLeast(1),
            height = (y1 - y0).coerceAtLeast(1),
        )
    }

    /**
     * Height-matched draw size preserving cell aspect ratio so `Jump.png` and `Run.png`
     * keep identical squirrel body scale when transitioning between trunk climbing and grass hopping.
     */
    fun computeHeightMatchedDrawSizePx(
        visualSizePx: Float,
        cellWidthPx: Int,
        cellHeightPx: Int,
        heightRatio: Float = 0.90f,
    ): Pair<Float, Float> {
        val drawH = (visualSizePx * heightRatio).coerceAtLeast(1f)
        val widthOverHeight = cellWidthPx.toFloat() / cellHeightPx.toFloat().coerceAtLeast(1f)
        val drawW = (drawH * widthOverHeight).coerceAtLeast(1f)
        return drawW to drawH
    }

    /**
     * Aspect-ratio-preserving destination box used for `ontree.png`.
     */
    fun computeAspectFitDrawSizePx(
        boxWidthPx: Float,
        boxHeightPx: Float,
        cellWidthPx: Int,
        cellHeightPx: Int,
        fillRatio: Float = 0.98f,
    ): Pair<Float, Float> {
        val safeBoxW = (boxWidthPx * fillRatio).coerceAtLeast(1f)
        val safeBoxH = (boxHeightPx * fillRatio).coerceAtLeast(1f)
        val cellAspect = cellWidthPx.toFloat() / cellHeightPx.toFloat().coerceAtLeast(1f)
        val boxAspect = safeBoxW / safeBoxH
        return if (cellAspect >= boxAspect) {
            safeBoxW to (safeBoxW / cellAspect).coerceAtLeast(1f)
        } else {
            (safeBoxH * cellAspect).coerceAtLeast(1f) to safeBoxH
        }
    }

    fun computeDstRect(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        drawWidthPx: Float,
        drawHeightPx: Float,
        anchorBottomCenter: Boolean,
    ): SquirrelDstRect {
        val w = drawWidthPx.roundToInt().coerceAtLeast(1)
        val h = drawHeightPx.roundToInt().coerceAtLeast(1)
        val left = (canvasWidthPx * 0.5f - w * 0.5f).roundToInt()
        val top = if (anchorBottomCenter) {
            (canvasHeightPx - h).roundToInt()
        } else {
            (canvasHeightPx * 0.5f - h * 0.5f).roundToInt()
        }
        return SquirrelDstRect(left = left, top = top, width = w, height = h)
    }

    /**
     * Computes the exact pixel coordinate of the squirrel's mouth inside its container after applying
     * horizontal mirroring ([flipHorizontally]) and body rotation ([rotationDeg] around [pivotXPx], [pivotYPx]).
     * Used so stolen/carried numbers sit clamped directly inside the squirrel's mouth on grass and on the tree trunk.
     */
    fun computeMouthPointPx(
        dstRect: SquirrelDstRect,
        mouthFractionX: Float,
        mouthFractionY: Float,
        flipHorizontally: Boolean,
        pivotXPx: Float = dstRect.left + dstRect.width * 0.5f,
        pivotYPx: Float = dstRect.top + dstRect.height * 0.5f,
        rotationDeg: Float = 0f,
    ): Pair<Float, Float> {
        val localFracX = if (flipHorizontally) (1f - mouthFractionX) else mouthFractionX
        val rawX = dstRect.left + dstRect.width * localFracX
        val rawY = dstRect.top + dstRect.height * mouthFractionY
        if (rotationDeg == 0f) return rawX to rawY
        val rad = rotationDeg * PI.toFloat() / 180f
        val dx = rawX - pivotXPx
        val dy = rawY - pivotYPx
        val cosR = cos(rad)
        val sinR = sin(rad)
        val rotX = pivotXPx + dx * cosR - dy * sinR
        val rotY = pivotYPx + dx * sinR + dy * cosR
        return rotX to rotY
    }
}
