package com.example.model.stream

import com.example.R
import com.example.model.safeCoerceIn
import kotlin.math.pow

/**
 * Active featured riverbank side for [com.example.model.WorldScene.STREAM_OF_KNOWLEDGE]:
 * each view showcases a single bank occupying ~20%–35% of the landscape display area
 * (with its own distinct stone pedestal) while keeping the remaining ~65%–80% as wide open water.
 */
enum class StreamBankSide(
    val drawableResId: Int,
    /** Measured opaque bank coverage as a fraction of the full landscape viewport (`0.20f..0.35f`). */
    val displayBankAreaFraction: Float,
    /** Measured opaque bank coverage within the ground tile `[STREAM_SCENE_HORIZON_Y..1f]`. */
    val groundTileBankAreaFraction: Float,
    /** Distinct stone pedestal perch normalized X (`0f..1f`) on this riverbank. */
    val pedestalPerchNormX: Float,
    /** Distinct stone pedestal perch normalized Y (`0f..1f`) on this riverbank. */
    val pedestalPerchNormY: Float,
    /** Distinct visual stone pedestal identifier/style label for each bank. */
    val pedestalStyleId: String,
) {
    /** Left grassy bank with low, wide 2-tier flat mossy stone pedestal (`bg_stream_bank_left.png`). */
    LEFT(
        drawableResId = R.drawable.bg_stream_bank_left,
        displayBankAreaFraction = 0.211f,
        groundTileBankAreaFraction = 0.270f,
        pedestalPerchNormX = 0.175f,
        pedestalPerchNormY = 0.605f,
        pedestalStyleId = "flat_mossy_slab",
    ),

    /** Right grassy bank with tall warm boulder-pillar stone pedestal (`bg_stream_bank_right.png`). */
    RIGHT(
        drawableResId = R.drawable.bg_stream_bank_right,
        displayBankAreaFraction = 0.236f,
        groundTileBankAreaFraction = 0.303f,
        pedestalPerchNormX = 0.722f,
        pedestalPerchNormY = 0.530f,
        pedestalStyleId = "tall_warm_boulder",
    );

    val isLeftBank: Boolean get() = this == LEFT

    fun opposite(): StreamBankSide = if (this == LEFT) RIGHT else LEFT
}

/**
 * Pure-Kotlin geometry catalog for the single-bank stream backgrounds (`bg_stream_bank_left.png`
 * and `bg_stream_bank_right.png`), frog capacity cap, and perspective depth scaling.
 *
 * All coordinates, ratios, and scales are clamped exclusively through [safeCoerceIn].
 */
object StreamBankProfileCatalog {
    /** Default bank side when entering Suối Nguồn Tri Thức (right bank adjacent to Cây Tri Thức). */
    val DEFAULT_ENTRY_BANK_SIDE: StreamBankSide = StreamBankSide.RIGHT

    /** Minimum Knowledge Tree level required to unlock the opposite Left riverbank. */
    const val LEFT_BANK_UNLOCK_LEVEL: Int = 10

    /** Maximum number of frogs supported simultaneously on the featured riverbank. */
    const val MAX_FROGS_ON_BANK: Int = 10

    /** Target display-area coverage bounds for the featured riverbank (~20%–35%). */
    const val MIN_BANK_DISPLAY_AREA_FRACTION: Float = 0.20f
    const val MAX_BANK_DISPLAY_AREA_FRACTION: Float = 0.35f

    /** Perspective depth scale range from farthest horizon axis (0) to nearest foreground axis (11). */
    const val FAR_AXIS_DEPTH_SCALE: Float = 0.42f
    const val NEAR_AXIS_DEPTH_SCALE: Float = 1.28f
    private const val DEPTH_CURVE_EXPONENT: Float = 1.15f

    /** Landscape dp bounds for frog rendering so far vs near scaling remains clear across all DPIs. */
    const val MIN_FROG_VISUAL_DP: Float = 22f
    const val MAX_FROG_VISUAL_DP: Float = 86f

    // Dense 21-knot walkable top-surface contour measured from cropped 2560x1123 `bg_stream_bank_left.png`
    // and `bg_stream_bank_right.png`, excluding pale-cyan shoreline rims and vertical brown dirt cliffs
    // (`t = 0f` at STREAM_SCENE_HORIZON_Y = 0.22f -> `t = 1f` at bottom of viewport) for sharp cove accuracy.
    val BANK_KNOT_T: FloatArray = floatArrayOf(
        0.00f, 0.05f, 0.10f, 0.15f, 0.20f, 0.25f, 0.30f, 0.35f, 0.40f, 0.45f,
        0.50f, 0.55f, 0.60f, 0.65f, 0.70f, 0.75f, 0.80f, 0.85f, 0.90f, 0.95f, 1.00f,
    )

    /** Left bank walkable grass/stone edge max-U `[0f..1f]` (`bg_stream_bank_left.png`). */
    val LEFT_BANK_SHORE_U: FloatArray = floatArrayOf(
        0.000f, 0.134f, 0.286f, 0.306f, 0.289f, 0.220f, 0.140f, 0.105f, 0.136f, 0.234f,
        0.287f, 0.335f, 0.374f, 0.382f, 0.364f, 0.369f, 0.348f, 0.311f, 0.274f, 0.218f, 0.167f,
    )

    /** Right bank walkable grass/stone edge min-U `[0f..1f]` (`bg_stream_bank_right.png`). */
    val RIGHT_BANK_SHORE_U: FloatArray = floatArrayOf(
        1.000f, 1.000f, 0.753f, 0.677f, 0.664f, 0.736f, 0.805f, 0.836f, 0.673f, 0.661f,
        0.659f, 0.627f, 0.596f, 0.585f, 0.626f, 0.595f, 0.634f, 0.688f, 0.737f, 0.728f, 0.689f,
    )

    private val LEFT_SHORE_TANGENTS: FloatArray = computeMonotoneHermiteTangents(BANK_KNOT_T, LEFT_BANK_SHORE_U)
    private val RIGHT_SHORE_TANGENTS: FloatArray = computeMonotoneHermiteTangents(BANK_KNOT_T, RIGHT_BANK_SHORE_U)

    /** Returns `true` when the opposite Left riverbank is unlocked (`treeLevel >= 10`). */
    fun isLeftBankUnlocked(treeLevel: Int): Boolean =
        treeLevel.safeCoerceIn(1, 100) >= LEFT_BANK_UNLOCK_LEVEL

    /** Returns `true` if switching to [targetSide] is permitted at [treeLevel]. */
    fun canSwitchToBank(targetSide: StreamBankSide, treeLevel: Int): Boolean =
        targetSide == StreamBankSide.RIGHT || isLeftBankUnlocked(treeLevel)

    /** Resolves a valid bank side at [treeLevel], falling back to [DEFAULT_ENTRY_BANK_SIDE] if locked. */
    fun resolveAllowedBankSide(requested: StreamBankSide, treeLevel: Int): StreamBankSide =
        if (canSwitchToBank(requested, treeLevel)) requested else DEFAULT_ENTRY_BANK_SIDE

    /** Vietnamese unlock guidance spoken/displayed when tapping the locked Left bank arrow/turtle below Lv 10. */
    fun lockedLeftBankSpeechVi(): String =
        "Bờ bên trái sẽ mở khóa khi Cây Tri Thức đạt cấp $LEFT_BANK_UNLOCK_LEVEL nhé!"

    /** Default bank side for a new entry round (always RIGHT bank adjacent to Cây Tri Thức). */
    fun bankSideForRound(@Suppress("UNUSED_PARAMETER") roundNumber: Int): StreamBankSide =
        DEFAULT_ENTRY_BANK_SIDE

    /**
     * Evaluates the open-water horizontal span `(waterMinU, waterMaxU)` in `[0f..1f]`
     * at vertical ground progress `t in [0f..1f]` for the given [bankSide].
     * - [StreamBankSide.LEFT]: land is `[0f..shoreU]`, water is `[shoreU..1f]`.
     * - [StreamBankSide.RIGHT]: water is `[0f..shoreU]`, land is `[shoreU..1f]`.
     */
    fun waterBoundsUAtT(bankSide: StreamBankSide, rawT: Float): Pair<Float, Float> {
        val t = if (rawT.isFinite()) rawT.safeCoerceIn(0f, 1f) else 0f
        return when (bankSide) {
            StreamBankSide.LEFT -> {
                val leftShoreU = evaluateHermite(BANK_KNOT_T, LEFT_BANK_SHORE_U, LEFT_SHORE_TANGENTS, t)
                    .safeCoerceIn(0f, 0.45f)
                leftShoreU to 1.0f
            }
            StreamBankSide.RIGHT -> {
                val rightShoreU = evaluateHermite(BANK_KNOT_T, RIGHT_BANK_SHORE_U, RIGHT_SHORE_TANGENTS, t)
                    .safeCoerceIn(0.55f, 1.0f)
                0.0f to rightShoreU
            }
        }
    }

    /**
     * Estimates the average bank display-area fraction across [samples] vertical rows for [bankSide],
     * accounting for the `1f - STREAM_SCENE_HORIZON_Y` (`0.78f`) ground strip height.
     */
    fun estimatedDisplayBankAreaFraction(
        bankSide: StreamBankSide,
        horizonRatio: Float = 0.22f,
        samples: Int = 64,
    ): Float {
        val safeSamples = samples.safeCoerceIn(8, 256)
        val safeHorizon = if (horizonRatio.isFinite()) horizonRatio.safeCoerceIn(0f, 0.6f) else 0.22f
        var sumLandU = 0f
        for (i in 0 until safeSamples) {
            val t = (i + 0.5f) / safeSamples.toFloat()
            val (waterL, waterR) = waterBoundsUAtT(bankSide, t)
            val landU = (1f - (waterR - waterL)).safeCoerceIn(0f, 1f)
            sumLandU += landU
        }
        val groundAvg = (sumLandU / safeSamples.toFloat()).safeCoerceIn(0f, 1f)
        return (groundAvg * (1f - safeHorizon)).safeCoerceIn(0f, 1f)
    }

    /**
     * Clear far-to-near perspective depth scale for a stream frog on [axisIndex] out of [axisCount]:
     * smoothly scales from [FAR_AXIS_DEPTH_SCALE] (`0.42f`) near the horizon to
     * [NEAR_AXIS_DEPTH_SCALE] (`1.28f`) in the foreground (~3.05x visual range).
     */
    fun computeAxisDepthScale(axisIndex: Int, axisCount: Int = 12): Float {
        val safeCount = axisCount.safeCoerceIn(2, 64)
        val clamped = axisIndex.safeCoerceIn(0, safeCount - 1)
        val linearT = (clamped.toFloat() / (safeCount - 1).toFloat()).safeCoerceIn(0f, 1f)
        val curvedT = linearT.toDouble().pow(DEPTH_CURVE_EXPONENT.toDouble()).toFloat().safeCoerceIn(0f, 1f)
        return (FAR_AXIS_DEPTH_SCALE + (NEAR_AXIS_DEPTH_SCALE - FAR_AXIS_DEPTH_SCALE) * curvedT)
            .safeCoerceIn(FAR_AXIS_DEPTH_SCALE, NEAR_AXIS_DEPTH_SCALE)
    }

    /**
     * Computes density-aware landscape frog visual size in pixels using [safeCoerceIn], ensuring
     * clear far-to-near perspective growth across all phone/tablet DPIs without hitting a flat raw-px cap.
     */
    fun computeFrogVisualSizePx(
        isLarge: Boolean,
        depthScale: Float,
        screenHeightPx: Float,
        density: Float,
    ): Float {
        val safeDensity = if (density.isFinite()) density.safeCoerceIn(0.75f, 5.0f) else 2.5f
        val safeHeightPx = if (screenHeightPx.isFinite()) screenHeightPx.safeCoerceIn(240f, 4096f) else 1080f
        val safeDepth = if (depthScale.isFinite()) {
            depthScale.safeCoerceIn(FAR_AXIS_DEPTH_SCALE * 0.85f, NEAR_AXIS_DEPTH_SCALE * 1.15f)
        } else {
            0.85f
        }
        val baseRefPx = (420f * safeDensity).safeCoerceIn(1f, 8192f)
        val heightScale = (safeHeightPx / baseRefPx).safeCoerceIn(0.76f, 1.08f)
        val baseDp = if (isLarge) 62f else 48f
        val rawPx = baseDp * safeDensity * heightScale * safeDepth
        val minPx = MIN_FROG_VISUAL_DP * safeDensity
        val maxPx = MAX_FROG_VISUAL_DP * safeDensity
        return rawPx.safeCoerceIn(minPx, maxPx)
    }

    private fun computeMonotoneHermiteTangents(ts: FloatArray, xs: FloatArray): FloatArray {
        val n = ts.size
        val slopes = FloatArray(n - 1) { i ->
            (xs[i + 1] - xs[i]) / (ts[i + 1] - ts[i]).coerceAtLeast(1e-4f)
        }
        val m = FloatArray(n)
        m[0] = slopes[0]
        m[n - 1] = slopes[n - 2]
        for (i in 1 until n - 1) {
            val sPrev = slopes[i - 1]
            val sNext = slopes[i]
            if (sPrev * sNext <= 0f) {
                m[i] = 0f
            } else {
                val w1 = 2f * (ts[i + 1] - ts[i]) + (ts[i] - ts[i - 1])
                val w2 = (ts[i + 1] - ts[i]) + 2f * (ts[i] - ts[i - 1])
                m[i] = (w1 + w2) / (w1 / sPrev + w2 / sNext)
            }
        }
        return m
    }

    private fun evaluateHermite(ts: FloatArray, xs: FloatArray, ms: FloatArray, rawT: Float): Float {
        val t = if (rawT.isFinite()) rawT.safeCoerceIn(0f, 1f) else 0f
        if (t <= ts.first()) return xs.first()
        if (t >= ts.last()) return xs.last()
        var seg = 0
        while (seg < ts.size - 2 && t > ts[seg + 1]) {
            seg++
        }
        val dt = (ts[seg + 1] - ts[seg]).coerceAtLeast(1e-4f)
        val u = ((t - ts[seg]) / dt).safeCoerceIn(0f, 1f)
        val u2 = u * u
        val u3 = u2 * u
        val h00 = 2f * u3 - 3f * u2 + 1f
        val h10 = u3 - 2f * u2 + u
        val h01 = -2f * u3 + 3f * u2
        val h11 = u3 - u2
        return (h00 * xs[seg] + h10 * (ms[seg] * dt) + h01 * xs[seg + 1] + h11 * (ms[seg + 1] * dt))
            .safeCoerceIn(0f, 1f)
    }
}
