package com.example.model.chameleon

import com.example.R
import com.example.model.safeCoerceIn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Color & camouflage states for the Duolingo-style Chameleon living on the Knowledge Tree.
 * Default state (`index = 0`) is [LEAF_GREEN]; cycling through colors includes [INVISIBLE_EYES_ONLY],
 * where the body fades completely away leaving only the 2 expressive eyes blinking & glancing on the tree.
 */
enum class ChameleonColorMode(
    val colorIndex: Int,
    val nameVi: String,
    val hueShiftDeg: Float,
    val saturation: Float,
    val isInvisible: Boolean = false,
) {
    LEAF_GREEN(
        colorIndex = 0,
        nameVi = "Màu xanh lá",
        hueShiftDeg = 0f,
        saturation = 1.0f,
        isInvisible = false,
    ),
    CRIMSON_RED(
        colorIndex = 1,
        nameVi = "Màu đỏ rực",
        hueShiftDeg = -98f,
        saturation = 1.15f,
        isInvisible = false,
    ),
    SUNNY_YELLOW(
        colorIndex = 2,
        nameVi = "Màu vàng tươi",
        hueShiftDeg = -46f,
        saturation = 1.12f,
        isInvisible = false,
    ),
    DREAMY_PURPLE(
        colorIndex = 3,
        nameVi = "Màu tím mộng mơ",
        hueShiftDeg = 172f,
        saturation = 1.10f,
        isInvisible = false,
    ),
    OCEAN_BLUE(
        colorIndex = 4,
        nameVi = "Màu xanh biển",
        hueShiftDeg = 118f,
        saturation = 1.10f,
        isInvisible = false,
    ),
    INVISIBLE_EYES_ONLY(
        colorIndex = 5,
        nameVi = "Tàng hình",
        hueShiftDeg = 0f,
        saturation = 1.0f,
        isInvisible = true,
    ),
}

/**
 * Pure-Kotlin snapshot of the chameleon's frame, color mode, camouflage alpha, and eye-blink openness.
 */
data class ChameleonVisualState(
    val frameIndex: Int,
    val mode: ChameleonColorMode,
    val bodyAlpha: Float,
    val eyesAlpha: Float,
    val eyeBlinkScaleY: Float,
    val isTongueOut: Boolean,
)

/**
 * Pure-Kotlin state machine & color-matrix math for the Duolingo-style Chameleon spritesheets.
 * Keeps `WorldViewModel.kt` and `KnowledgeWorldScreen.kt` clean and enforces [safeCoerceIn]
 * on every frame index, alpha, angle, and color parameter.
 */
object ChameleonAnimationEngine {
    val bodyDrawableResId: Int = R.drawable.chameleon_duolingo_sheet
    val eyesDrawableResId: Int = R.drawable.chameleon_duolingo_eyes_sheet

    const val SHEET_COLUMNS: Int = 2
    const val SHEET_ROWS: Int = 2
    const val TOTAL_FRAMES: Int = 4
    const val IDLE_CYCLE_DURATION_MS: Int = 5200
    const val CONTENT_FILL_RATIO: Float = 0.96f

    // Measured pixel-locked centroid of the 2 eyes inside each 256x256 cell
    const val EYE_CENTER_NORM_X: Float = 0.705f
    const val EYE_CENTER_NORM_Y: Float = 0.397f

    val allColorNamesVi: List<String> = ChameleonColorMode.entries.map { it.nameVi }

    fun modeForIndex(colorIndex: Int): ChameleonColorMode {
        val count = ChameleonColorMode.entries.size
        val normalized = ((colorIndex % count) + count) % count
        return ChameleonColorMode.entries[normalized.safeCoerceIn(0, count - 1)]
    }

    /**
     * Resolves the chameleon's active spritesheet frame, body/eyes alpha, and blink scale from
     * [colorIndex] and normalized animation [cyclePhase] (`0f..1f`).
     *
     * - Default `colorIndex = 0` is bright Duolingo green.
     * - In [ChameleonColorMode.INVISIBLE_EYES_ONLY], `bodyAlpha = 0f` and `eyesAlpha = 1f`, and
     *   frames stay strictly in `{0, 1}` (calm / curious eye glance — never revealing the tongue).
     * - In visible color modes, cycles naturally across calm (0) -> curious glance (1) ->
     *   happy curled tail (2) -> playful tongue flick (3) -> calm (0).
     * - When [isGrayMasked] is true (e.g. locked silhouette in Taming Grid), forces full silhouette
     *   visibility on frame 0 so the child can still recognize the chameleon outline.
     */
    fun resolveVisualState(
        colorIndex: Int,
        cyclePhase: Float,
        animate: Boolean = true,
        isGrayMasked: Boolean = false,
    ): ChameleonVisualState {
        val mode = modeForIndex(colorIndex)
        val p = if (cyclePhase.isFinite()) cyclePhase.safeCoerceIn(0f, 1f) else 0f

        if (isGrayMasked || !animate) {
            val invisible = !isGrayMasked && mode.isInvisible
            return ChameleonVisualState(
                frameIndex = 0,
                mode = mode,
                bodyAlpha = if (invisible) 0f else 1f,
                eyesAlpha = 1f,
                eyeBlinkScaleY = 1f,
                isTongueOut = false,
            )
        }

        if (mode.isInvisible) {
            // Eyes-only stealth animation: glance forward <-> glance upward + periodic double blink
            val eyeFrame = when {
                p in 0.25f..0.46f -> 1
                p in 0.72f..0.88f -> 1
                else -> 0
            }
            val blink = computeBlinkScaleY(
                phase = p,
                windows = listOf(0.16f to 0.21f, 0.60f to 0.65f),
            )
            return ChameleonVisualState(
                frameIndex = eyeFrame.safeCoerceIn(0, 1),
                mode = mode,
                bodyAlpha = 0f,
                eyesAlpha = 1f,
                eyeBlinkScaleY = blink,
                isTongueOut = false,
            )
        }

        val frameIndex = when {
            p < 0.28f -> 0 // Calm perched on branch
            p < 0.48f -> 1 // Playful eye glance
            p < 0.68f -> 2 // Cozy curled tail / breathing
            p < 0.80f -> 0 // Pause before tongue flick
            p < 0.93f -> 3 // Cute tongue-flick!
            else -> 0
        }.safeCoerceIn(0, TOTAL_FRAMES - 1)

        val blink = computeBlinkScaleY(
            phase = p,
            windows = listOf(0.14f to 0.19f),
        )

        return ChameleonVisualState(
            frameIndex = frameIndex,
            mode = mode,
            bodyAlpha = 1f,
            eyesAlpha = 1f,
            eyeBlinkScaleY = blink,
            isTongueOut = frameIndex == 3,
        )
    }

    /**
     * Computes a smooth eye-blink `scaleY` in `0.08f..1f` across one or more normalized `[start, end]`
     * blink windows using [safeCoerceIn].
     */
    fun computeBlinkScaleY(
        phase: Float,
        windows: List<Pair<Float, Float>>,
    ): Float {
        val p = if (phase.isFinite()) phase.safeCoerceIn(0f, 1f) else 0f
        for ((rawStart, rawEnd) in windows) {
            val start = minOf(rawStart, rawEnd).safeCoerceIn(0f, 1f)
            val end = maxOf(rawStart, rawEnd).safeCoerceIn(0f, 1f)
            val span = end - start
            if (span > 0.001f && p in start..end) {
                val t = ((p - start) / span).safeCoerceIn(0f, 1f)
                // Smooth symmetric close -> open curve: 1 -> 0.08 -> 1
                val closedAmount = sin(t * PI.toFloat()).safeCoerceIn(0f, 1f)
                return (1f - closedAmount * 0.92f).safeCoerceIn(0.08f, 1f)
            }
        }
        return 1f
    }

    /**
     * Builds a 4x5 Android/Compose `ColorMatrix` array that smoothly rotates hue by [hueDeg]
     * and scales saturation by [saturation] while preserving neutral white/black tones.
     * Safe against NaN/Infinity via [safeCoerceIn].
     */
    fun buildHueSaturationMatrix(
        hueDeg: Float,
        saturation: Float = 1f,
    ): FloatArray {
        val safeDeg = if (hueDeg.isFinite()) hueDeg.safeCoerceIn(-360f, 360f) else 0f
        val safeSat = if (saturation.isFinite()) saturation.safeCoerceIn(0f, 2f) else 1f

        if (abs(safeDeg) < 0.01f && abs(safeSat - 1f) < 0.005f) {
            return floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }

        val rad = (safeDeg * PI / 180.0).toFloat()
        val c = cos(rad)
        val s = sin(rad)

        // W3C standard luminance-preserving hue rotation matrix
        val lr = 0.213f
        val lg = 0.715f
        val lb = 0.072f

        val h00 = lr + c * (1f - lr) - s * lr
        val h01 = lg - c * lg - s * lg
        val h02 = lb - c * lb + s * (1f - lb)

        val h10 = lr - c * lr + s * 0.143f
        val h11 = lg + c * (1f - lg) + s * 0.140f
        val h12 = lb - c * lb - s * 0.283f

        val h20 = lr - c * lr - s * (1f - lr)
        val h21 = lg - c * lg + s * lg
        val h22 = lb + c * (1f - lb) + s * lb

        // Combine saturation matrix S * H
        val invSat = 1f - safeSat
        val sr = invSat * lr
        val sg = invSat * lg
        val sb = invSat * lb

        val s00 = sr + safeSat; val s01 = sg; val s02 = sb
        val s10 = sr; val s11 = sg + safeSat; val s12 = sb
        val s20 = sr; val s21 = sg; val s22 = sb + safeSat

        val m00 = s00 * h00 + s01 * h10 + s02 * h20
        val m01 = s00 * h01 + s01 * h11 + s02 * h21
        val m02 = s00 * h02 + s01 * h12 + s02 * h22

        val m10 = s10 * h00 + s11 * h10 + s12 * h20
        val m11 = s10 * h01 + s11 * h11 + s12 * h21
        val m12 = s10 * h02 + s11 * h12 + s12 * h22

        val m20 = s20 * h00 + s21 * h10 + s22 * h20
        val m21 = s20 * h01 + s21 * h11 + s22 * h21
        val m22 = s20 * h02 + s21 * h12 + s22 * h22

        return floatArrayOf(
            m00, m01, m02, 0f, 0f,
            m10, m11, m12, 0f, 0f,
            m20, m21, m22, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }
}
