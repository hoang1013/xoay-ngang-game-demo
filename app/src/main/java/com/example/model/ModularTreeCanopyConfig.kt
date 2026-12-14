package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

/**
 * Placement descriptor for a single modular foliage cluster layered around a leafless tree trunk
 * on Lv 8–16.
 *
 * Coordinate convention (normalized against the rendered trunk height `trunkH` so canopy width
 * and height grow monotonically from Lv 8 to Lv 16 independent of root flare width):
 * - [offsetXFrac]: Horizontal center offset from tree center `cx` in units of `trunkH`
 *   (`-` left, `+` right). Automatically scaled by `modularTrunkWidthScaleForLevel` so clusters
 *   remain centered on wide/expanded trunk silhouettes.
 * - [offsetYFrac]: Vertical center offset downward from `trunkTopY` in units of `trunkH`
 *   (`0f` = top bare branch tips, `~0.42f` = lowest lateral boughs; always kept well above the
 *   Tree Mouth at `~0.75f..0.79f`).
 * - [widthFrac]: Rendered width of the leaf cluster in units of `trunkH` (height preserves the
 *   drawable's exact aspect ratio).
 */
data class CanopyClusterPlacement(
    @DrawableRes val resId: Int,
    val offsetXFrac: Float,
    val offsetYFrac: Float,
    val widthFrac: Float,
    val rotationDeg: Float = 0f,
    val flipX: Boolean = false,
    val isBackLayer: Boolean = false,
    val swayPhase: Float = 0f,
)

/**
 * Modular Multi-Layer Knowledge Tree configuration for Lv 8–16:
 * - Lv 1–7 continue using their original single-layer sprites (`tree_01..tree_07`).
 * - Lv 8–11 combine bare trunks `tree_trunk_lv8..11` with Set A foliage (`tree_leaf_a_01..06`).
 * - Lv 12–16 combine ancient/giant bare trunks `tree_trunk_lv12..16` with Set B foliage
 *   (`tree_leaf_b_crown`, `tree_leaf_b_02..05`).
 */
object ModularTreeCanopyConfig {

    const val MODULAR_MIN_LEVEL = TreeGeometryHelper.TWO_VIEW_MIN_LEVEL

    fun isModularLevel(level: Int): Boolean = level >= MODULAR_MIN_LEVEL

    /**
     * Fraction of `visibleHeightPx` occupied by the bare trunk PNG (`groundY` up to top branch tips).
     * The top crown clusters rise ~10% above the bare tips so total visible tree height (trunk + crown)
     * stays 1:1 synchronized with `TreeGeometryHelper.worldHeightFraction(level)`.
     */
    fun trunkHeightRatioForLevel(level: Int): Float = when (level.coerceIn(MODULAR_MIN_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)) {
        in 8..11 -> 0.895f
        else -> 0.905f
    }

    /**
     * Gentle horizontal fullness multiplier for naturally tall/slender Ancient trunk artwork (Lv 12–13)
     * so Lv 12 never appears thinner than Lv 11 after the zoom-out framing transition.
     */
    fun modularTrunkWidthScaleForLevel(level: Int): Float = when (level.coerceIn(MODULAR_MIN_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)) {
        12 -> 1.24f
        13 -> 1.12f
        else -> 1.00f
    }

    @DrawableRes
    fun trunkDrawableForLevel(level: Int): Int = when (level.coerceIn(MODULAR_MIN_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)) {
        8 -> R.drawable.tree_trunk_lv8
        9 -> R.drawable.tree_trunk_lv9
        10 -> R.drawable.tree_trunk_lv10
        11 -> R.drawable.tree_trunk_lv11
        12 -> R.drawable.tree_trunk_lv12
        13 -> R.drawable.tree_trunk_lv13
        14 -> R.drawable.tree_trunk_lv14
        15 -> R.drawable.tree_trunk_lv15
        else -> R.drawable.tree_trunk_lv16
    }

    fun canopyRecipeForLevel(level: Int): List<CanopyClusterPlacement> =
        when (level.coerceIn(MODULAR_MIN_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)) {
            8 -> recipeLv8
            9 -> recipeLv9
            10 -> recipeLv10
            11 -> recipeLv11
            12 -> recipeLv12
            13 -> recipeLv13
            14 -> recipeLv14
            15 -> recipeLv15
            else -> recipeLv16
        }

    // -------------------------------------------------------------------------
    // Set A (Lv 8–11): Mature Knowledge Trees (tree_leaf_a_01..06)
    // Branch fork zone sits across y = 0.00..0.44 of trunkH; Tree Mouth sits near y ~ 0.75..0.77.
    // -------------------------------------------------------------------------

    private val recipeLv8: List<CanopyClusterPlacement> = listOf(
        // Back layer (4 deep core & side backdrop clusters)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.00f, offsetYFrac = 0.10f, widthFrac = 0.64f, rotationDeg = 0f, isBackLayer = true, swayPhase = 0.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = -0.25f, offsetYFrac = 0.19f, widthFrac = 0.48f, rotationDeg = -8f, isBackLayer = true, swayPhase = 1.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.25f, offsetYFrac = 0.19f, widthFrac = 0.48f, rotationDeg = 8f, flipX = true, isBackLayer = true, swayPhase = 2.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.00f, offsetYFrac = 0.23f, widthFrac = 0.50f, rotationDeg = 0f, isBackLayer = true, swayPhase = 4.10f),
        // Front layer (8 clusters covering top center stump, upper forks, and outer tips)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_01, offsetXFrac = 0.00f, offsetYFrac = 0.02f, widthFrac = 0.48f, rotationDeg = 0f, swayPhase = 0.90f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_02, offsetXFrac = -0.22f, offsetYFrac = 0.08f, widthFrac = 0.38f, rotationDeg = -10f, swayPhase = 1.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_04, offsetXFrac = 0.22f, offsetYFrac = 0.08f, widthFrac = 0.38f, rotationDeg = 10f, flipX = true, swayPhase = 2.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = -0.32f, offsetYFrac = 0.18f, widthFrac = 0.38f, rotationDeg = -7f, swayPhase = 3.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = 0.30f, offsetYFrac = 0.19f, widthFrac = 0.38f, rotationDeg = 7f, flipX = true, swayPhase = 4.55f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.24f, offsetYFrac = 0.29f, widthFrac = 0.38f, rotationDeg = -5f, swayPhase = 5.20f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.24f, offsetYFrac = 0.29f, widthFrac = 0.38f, rotationDeg = 5f, flipX = true, swayPhase = 5.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_01, offsetXFrac = 0.00f, offsetYFrac = 0.18f, widthFrac = 0.40f, rotationDeg = 1f, swayPhase = 2.25f),
    )

    private val recipeLv9: List<CanopyClusterPlacement> = listOf(
        // Back layer (5 deep backdrop clusters sealing wide upper & lower boughs)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.08f, offsetYFrac = 0.09f, widthFrac = 0.56f, rotationDeg = -4f, isBackLayer = true, swayPhase = 0.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.10f, offsetYFrac = 0.09f, widthFrac = 0.54f, rotationDeg = 4f, flipX = true, isBackLayer = true, swayPhase = 1.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = -0.29f, offsetYFrac = 0.22f, widthFrac = 0.50f, rotationDeg = -8f, isBackLayer = true, swayPhase = 2.55f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.29f, offsetYFrac = 0.22f, widthFrac = 0.50f, rotationDeg = 8f, flipX = true, isBackLayer = true, swayPhase = 3.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.00f, offsetYFrac = 0.24f, widthFrac = 0.52f, rotationDeg = 0f, isBackLayer = true, swayPhase = 4.75f),
        // Front layer (9 clusters covering all high twigs and low sweeping y=0.39 side boughs)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_01, offsetXFrac = 0.00f, offsetYFrac = 0.02f, widthFrac = 0.48f, rotationDeg = 0f, swayPhase = 0.80f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_02, offsetXFrac = -0.23f, offsetYFrac = 0.08f, widthFrac = 0.40f, rotationDeg = -10f, swayPhase = 1.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_04, offsetXFrac = 0.21f, offsetYFrac = 0.09f, widthFrac = 0.38f, rotationDeg = 10f, flipX = true, swayPhase = 2.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = -0.34f, offsetYFrac = 0.19f, widthFrac = 0.38f, rotationDeg = -7f, swayPhase = 3.55f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = 0.34f, offsetYFrac = 0.19f, widthFrac = 0.38f, rotationDeg = 7f, flipX = true, swayPhase = 4.40f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.29f, offsetYFrac = 0.33f, widthFrac = 0.40f, rotationDeg = -6f, swayPhase = 5.15f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.30f, offsetYFrac = 0.33f, widthFrac = 0.40f, rotationDeg = 6f, flipX = true, swayPhase = 5.80f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = -0.11f, offsetYFrac = 0.21f, widthFrac = 0.42f, rotationDeg = -3f, swayPhase = 1.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.11f, offsetYFrac = 0.21f, widthFrac = 0.42f, rotationDeg = 3f, flipX = true, swayPhase = 2.15f),
    )

    private val recipeLv10: List<CanopyClusterPlacement> = listOf(
        // Back layer (5 clusters sealing upper & lower fork gaps)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.09f, offsetYFrac = 0.09f, widthFrac = 0.60f, rotationDeg = -4f, isBackLayer = true, swayPhase = 0.25f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.11f, offsetYFrac = 0.09f, widthFrac = 0.60f, rotationDeg = 4f, flipX = true, isBackLayer = true, swayPhase = 1.40f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = -0.28f, offsetYFrac = 0.23f, widthFrac = 0.50f, rotationDeg = -8f, isBackLayer = true, swayPhase = 2.70f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.28f, offsetYFrac = 0.24f, widthFrac = 0.50f, rotationDeg = 8f, flipX = true, isBackLayer = true, swayPhase = 3.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.00f, offsetYFrac = 0.25f, widthFrac = 0.54f, rotationDeg = 0f, isBackLayer = true, swayPhase = 5.00f),
        // Front layer (10 clusters covering high crown, far wings, and right drooping y=0.44 tip)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_01, offsetXFrac = 0.00f, offsetYFrac = 0.02f, widthFrac = 0.48f, rotationDeg = -1f, swayPhase = 0.70f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_02, offsetXFrac = -0.22f, offsetYFrac = 0.09f, widthFrac = 0.40f, rotationDeg = -10f, swayPhase = 1.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_04, offsetXFrac = 0.22f, offsetYFrac = 0.09f, widthFrac = 0.40f, rotationDeg = 10f, flipX = true, swayPhase = 2.60f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = -0.33f, offsetYFrac = 0.20f, widthFrac = 0.38f, rotationDeg = -7f, swayPhase = 3.55f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = 0.32f, offsetYFrac = 0.20f, widthFrac = 0.38f, rotationDeg = 7f, flipX = true, swayPhase = 4.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.25f, offsetYFrac = 0.34f, widthFrac = 0.38f, rotationDeg = -6f, swayPhase = 5.20f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.26f, offsetYFrac = 0.36f, widthFrac = 0.40f, rotationDeg = 7f, flipX = true, swayPhase = 5.90f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.12f, offsetYFrac = 0.21f, widthFrac = 0.42f, rotationDeg = -3f, swayPhase = 1.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.12f, offsetYFrac = 0.21f, widthFrac = 0.42f, rotationDeg = 3f, flipX = true, swayPhase = 3.10f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_01, offsetXFrac = 0.00f, offsetYFrac = 0.15f, widthFrac = 0.42f, rotationDeg = 1f, swayPhase = 4.85f),
    )

    private val recipeLv11: List<CanopyClusterPlacement> = listOf(
        // Back layer (5 full-volume backdrop clusters)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.14f, offsetYFrac = 0.08f, widthFrac = 0.64f, rotationDeg = -5f, isBackLayer = true, swayPhase = 0.30f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.14f, offsetYFrac = 0.08f, widthFrac = 0.64f, rotationDeg = 5f, flipX = true, isBackLayer = true, swayPhase = 1.55f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = -0.30f, offsetYFrac = 0.23f, widthFrac = 0.54f, rotationDeg = -9f, isBackLayer = true, swayPhase = 2.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.30f, offsetYFrac = 0.23f, widthFrac = 0.54f, rotationDeg = 9f, flipX = true, isBackLayer = true, swayPhase = 4.10f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.00f, offsetYFrac = 0.24f, widthFrac = 0.56f, rotationDeg = 0f, isBackLayer = true, swayPhase = 5.25f),
        // Front layer (10 lush clusters covering wide high-left y=0.06 antlers & lower boughs)
        CanopyClusterPlacement(R.drawable.tree_leaf_a_01, offsetXFrac = 0.00f, offsetYFrac = 0.01f, widthFrac = 0.50f, rotationDeg = 0f, swayPhase = 0.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_02, offsetXFrac = -0.27f, offsetYFrac = 0.07f, widthFrac = 0.42f, rotationDeg = -10f, swayPhase = 1.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_04, offsetXFrac = 0.24f, offsetYFrac = 0.08f, widthFrac = 0.42f, rotationDeg = 10f, flipX = true, swayPhase = 2.70f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = -0.35f, offsetYFrac = 0.19f, widthFrac = 0.40f, rotationDeg = -7f, swayPhase = 3.60f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_05, offsetXFrac = 0.34f, offsetYFrac = 0.20f, widthFrac = 0.40f, rotationDeg = 7f, flipX = true, swayPhase = 4.50f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.26f, offsetYFrac = 0.33f, widthFrac = 0.42f, rotationDeg = -5f, swayPhase = 5.25f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_06, offsetXFrac = 0.26f, offsetYFrac = 0.33f, widthFrac = 0.42f, rotationDeg = 5f, flipX = true, swayPhase = 5.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = -0.14f, offsetYFrac = 0.21f, widthFrac = 0.44f, rotationDeg = -3f, swayPhase = 2.05f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_03, offsetXFrac = 0.14f, offsetYFrac = 0.21f, widthFrac = 0.44f, rotationDeg = 3f, flipX = true, swayPhase = 3.25f),
        CanopyClusterPlacement(R.drawable.tree_leaf_a_01, offsetXFrac = 0.00f, offsetYFrac = 0.16f, widthFrac = 0.42f, rotationDeg = 2f, swayPhase = 5.65f),
    )

    // -------------------------------------------------------------------------
    // Set B (Lv 12–16): Ancient & Giant Great Trees (tree_leaf_b_crown, b_02..05)
    // b_crown = wide majestic dome arch (aspect 1.84)
    // b_04 = right-sweeping wing (slopes down-right), b_05 = left-sweeping wing (slopes down-left)
    // b_02 / b_03 = lush mid-tier foliage pillows
    // -------------------------------------------------------------------------

    private val recipeLv12: List<CanopyClusterPlacement> = listOf(
        // Back layer (4 deep canopy sheets)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.09f, widthFrac = 0.88f, rotationDeg = 0f, isBackLayer = true, swayPhase = 0.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.26f, offsetYFrac = 0.23f, widthFrac = 0.54f, rotationDeg = -6f, isBackLayer = true, swayPhase = 1.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.26f, offsetYFrac = 0.23f, widthFrac = 0.54f, rotationDeg = 6f, isBackLayer = true, swayPhase = 3.20f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = 0.00f, offsetYFrac = 0.24f, widthFrac = 0.52f, rotationDeg = 0f, isBackLayer = true, swayPhase = 4.60f),
        // Front layer (8 clusters: crown dome + upper/outer wings + lower side branch fill)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.03f, widthFrac = 0.80f, rotationDeg = 0f, swayPhase = 0.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.30f, offsetYFrac = 0.14f, widthFrac = 0.48f, rotationDeg = -5f, swayPhase = 1.90f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.30f, offsetYFrac = 0.14f, widthFrac = 0.48f, rotationDeg = 5f, swayPhase = 3.05f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.24f, offsetYFrac = 0.26f, widthFrac = 0.48f, rotationDeg = -4f, swayPhase = 4.20f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.24f, offsetYFrac = 0.26f, widthFrac = 0.48f, rotationDeg = 4f, swayPhase = 5.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.06f, offsetYFrac = 0.16f, widthFrac = 0.44f, rotationDeg = -1f, swayPhase = 1.30f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.08f, offsetYFrac = 0.16f, widthFrac = 0.44f, rotationDeg = 1f, swayPhase = 2.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = 0.00f, offsetYFrac = 0.24f, widthFrac = 0.44f, rotationDeg = 0f, flipX = true, swayPhase = 5.80f),
    )

    private val recipeLv13: List<CanopyClusterPlacement> = listOf(
        // Back layer (4 deep sheets)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.09f, widthFrac = 0.94f, rotationDeg = 0f, isBackLayer = true, swayPhase = 0.40f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.30f, offsetYFrac = 0.22f, widthFrac = 0.56f, rotationDeg = -6f, isBackLayer = true, swayPhase = 1.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.30f, offsetYFrac = 0.22f, widthFrac = 0.56f, rotationDeg = 6f, isBackLayer = true, swayPhase = 2.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.00f, offsetYFrac = 0.25f, widthFrac = 0.52f, rotationDeg = 0f, flipX = true, isBackLayer = true, swayPhase = 4.30f),
        // Front layer (8 clusters covering upper-left y=0.11..0.17 & outer right y=0.22 twigs)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.03f, widthFrac = 0.86f, rotationDeg = 0f, swayPhase = 0.90f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.33f, offsetYFrac = 0.14f, widthFrac = 0.52f, rotationDeg = -5f, swayPhase = 2.05f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.33f, offsetYFrac = 0.15f, widthFrac = 0.52f, rotationDeg = 5f, swayPhase = 3.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.24f, offsetYFrac = 0.25f, widthFrac = 0.48f, rotationDeg = -3f, swayPhase = 4.50f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.24f, offsetYFrac = 0.25f, widthFrac = 0.48f, rotationDeg = 3f, swayPhase = 5.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.06f, offsetYFrac = 0.16f, widthFrac = 0.46f, rotationDeg = -2f, swayPhase = 1.25f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.08f, offsetYFrac = 0.17f, widthFrac = 0.46f, rotationDeg = 2f, swayPhase = 2.60f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.00f, offsetYFrac = 0.24f, widthFrac = 0.46f, rotationDeg = 0f, flipX = true, swayPhase = 5.90f),
    )

    private val recipeLv14: List<CanopyClusterPlacement> = listOf(
        // Back layer (6 sweeping backdrop clusters including lower side boughs at y=0.39..0.49)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.09f, widthFrac = 1.00f, rotationDeg = 0f, isBackLayer = true, swayPhase = 0.30f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.34f, offsetYFrac = 0.20f, widthFrac = 0.58f, rotationDeg = -6f, isBackLayer = true, swayPhase = 1.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.34f, offsetYFrac = 0.20f, widthFrac = 0.58f, rotationDeg = 6f, isBackLayer = true, swayPhase = 2.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = 0.00f, offsetYFrac = 0.25f, widthFrac = 0.56f, rotationDeg = 1f, isBackLayer = true, swayPhase = 3.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.25f, offsetYFrac = 0.40f, widthFrac = 0.46f, rotationDeg = -8f, isBackLayer = true, swayPhase = 4.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.26f, offsetYFrac = 0.40f, widthFrac = 0.46f, rotationDeg = 8f, isBackLayer = true, swayPhase = 5.65f),
        // Front layer (10 grand clusters covering main canopy + both lower side boughs)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.03f, widthFrac = 0.92f, rotationDeg = 0f, swayPhase = 0.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.38f, offsetYFrac = 0.15f, widthFrac = 0.54f, rotationDeg = -5f, swayPhase = 1.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.38f, offsetYFrac = 0.15f, widthFrac = 0.54f, rotationDeg = 5f, swayPhase = 2.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.30f, offsetYFrac = 0.26f, widthFrac = 0.50f, rotationDeg = -4f, swayPhase = 3.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.30f, offsetYFrac = 0.26f, widthFrac = 0.50f, rotationDeg = 4f, swayPhase = 4.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.24f, offsetYFrac = 0.41f, widthFrac = 0.42f, rotationDeg = -8f, swayPhase = 5.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.25f, offsetYFrac = 0.41f, widthFrac = 0.42f, rotationDeg = 8f, swayPhase = 5.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.10f, offsetYFrac = 0.17f, widthFrac = 0.48f, rotationDeg = -2f, swayPhase = 1.20f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.12f, offsetYFrac = 0.17f, widthFrac = 0.48f, rotationDeg = 2f, swayPhase = 2.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = 0.00f, offsetYFrac = 0.25f, widthFrac = 0.46f, rotationDeg = 0f, flipX = true, swayPhase = 4.25f),
    )

    private val recipeLv15: List<CanopyClusterPlacement> = listOf(
        // Back layer (5 deep canopy layers)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.09f, widthFrac = 1.04f, rotationDeg = 0f, isBackLayer = true, swayPhase = 0.25f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.38f, offsetYFrac = 0.20f, widthFrac = 0.60f, rotationDeg = -6f, isBackLayer = true, swayPhase = 1.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.38f, offsetYFrac = 0.20f, widthFrac = 0.60f, rotationDeg = 6f, isBackLayer = true, swayPhase = 2.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.20f, offsetYFrac = 0.30f, widthFrac = 0.52f, rotationDeg = -4f, isBackLayer = true, swayPhase = 4.00f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.22f, offsetYFrac = 0.31f, widthFrac = 0.54f, rotationDeg = 4f, isBackLayer = true, swayPhase = 5.15f),
        // Front layer (10 towering lush clusters covering outer & lower right y=0.39 twigs)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.02f, widthFrac = 0.96f, rotationDeg = 0f, swayPhase = 0.70f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.40f, offsetYFrac = 0.15f, widthFrac = 0.56f, rotationDeg = -5f, swayPhase = 1.80f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.40f, offsetYFrac = 0.15f, widthFrac = 0.56f, rotationDeg = 5f, swayPhase = 2.90f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.30f, offsetYFrac = 0.28f, widthFrac = 0.52f, rotationDeg = -4f, swayPhase = 3.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.30f, offsetYFrac = 0.29f, widthFrac = 0.52f, rotationDeg = 4f, swayPhase = 4.80f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.22f, offsetYFrac = 0.34f, widthFrac = 0.42f, rotationDeg = -4f, swayPhase = 5.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.25f, offsetYFrac = 0.37f, widthFrac = 0.42f, rotationDeg = 5f, swayPhase = 5.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.12f, offsetYFrac = 0.16f, widthFrac = 0.50f, rotationDeg = -2f, swayPhase = 1.15f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.12f, offsetYFrac = 0.16f, widthFrac = 0.50f, rotationDeg = 2f, swayPhase = 2.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = 0.00f, offsetYFrac = 0.24f, widthFrac = 0.48f, rotationDeg = 1f, flipX = true, swayPhase = 4.30f),
    )

    private val recipeLv16: List<CanopyClusterPlacement> = listOf(
        // Back layer (6 colossal backdrop tiers)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.08f, widthFrac = 1.12f, rotationDeg = 0f, isBackLayer = true, swayPhase = 0.20f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.42f, offsetYFrac = 0.18f, widthFrac = 0.64f, rotationDeg = -7f, isBackLayer = true, swayPhase = 1.35f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.42f, offsetYFrac = 0.18f, widthFrac = 0.64f, rotationDeg = 7f, isBackLayer = true, swayPhase = 2.55f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.24f, offsetYFrac = 0.29f, widthFrac = 0.54f, rotationDeg = -3f, isBackLayer = true, swayPhase = 3.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.24f, offsetYFrac = 0.29f, widthFrac = 0.54f, rotationDeg = 3f, isBackLayer = true, swayPhase = 4.95f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.18f, widthFrac = 0.88f, rotationDeg = 0f, isBackLayer = true, swayPhase = 5.75f),
        // Front layer (11 majestic World-Tree clusters covering towering y=0.06 wide antlers & y=0.33 lower forks)
        CanopyClusterPlacement(R.drawable.tree_leaf_b_crown, offsetXFrac = 0.00f, offsetYFrac = 0.01f, widthFrac = 1.00f, rotationDeg = 0f, swayPhase = 0.65f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.34f, offsetYFrac = 0.09f, widthFrac = 0.54f, rotationDeg = -6f, swayPhase = 1.45f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.34f, offsetYFrac = 0.09f, widthFrac = 0.54f, rotationDeg = 6f, swayPhase = 2.25f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_05, offsetXFrac = -0.46f, offsetYFrac = 0.17f, widthFrac = 0.58f, rotationDeg = -5f, swayPhase = 3.05f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_04, offsetXFrac = 0.44f, offsetYFrac = 0.18f, widthFrac = 0.58f, rotationDeg = 5f, swayPhase = 3.85f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.32f, offsetYFrac = 0.28f, widthFrac = 0.54f, rotationDeg = -4f, swayPhase = 4.55f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.32f, offsetYFrac = 0.28f, widthFrac = 0.54f, rotationDeg = 4f, swayPhase = 5.25f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.15f, offsetYFrac = 0.16f, widthFrac = 0.52f, rotationDeg = -2f, swayPhase = 1.15f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.15f, offsetYFrac = 0.16f, widthFrac = 0.52f, rotationDeg = 2f, swayPhase = 2.75f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_02, offsetXFrac = -0.04f, offsetYFrac = 0.25f, widthFrac = 0.48f, rotationDeg = -1f, flipX = true, swayPhase = 4.10f),
        CanopyClusterPlacement(R.drawable.tree_leaf_b_03, offsetXFrac = 0.06f, offsetYFrac = 0.25f, widthFrac = 0.48f, rotationDeg = 1f, swayPhase = 5.85f),
    )

    /** Anchor pair for a 2-end Draped Swag Vine (`Dây Võng 2 Đầu`) whose endpoints sit deep inside two distinct Layer 5 front clusters. */
    data class SwagVineAnchorPair(
        val startCluster: CanopyClusterPlacement,
        val endCluster: CanopyClusterPlacement,
        val sagOverTrunkH: Float,
        val windSpeed: Float,
        val phase: Float,
    )

    /** Anchor descriptor for a 1-end Hanging Vine (`Dây Rủ 1 Đầu`) emerging from inside a Layer 5 outer canopy cluster. */
    data class HangingVineAnchorSpec(
        val cluster: CanopyClusterPlacement,
        val lengthOverTrunkH: Float,
        val windSpeed: Float,
        val phase: Float,
        val curveDir: Float,
        val isRightSide: Boolean,
    )

    data class CanopyVineAnchorLayout(
        val trunkTipCluster: CanopyClusterPlacement,
        val swagPairs: List<SwagVineAnchorPair>,
        val hangingAnchors: List<HangingVineAnchorSpec>,
    )

    /**
     * Resolves deterministic canopy-hidden anchor clusters directly from the active level's
     * Layer 5 (`isBackLayer == false`) recipe so vine tips and swag ends never float in mid-air.
     */
    fun vineAnchorLayoutForLevel(level: Int): CanopyVineAnchorLayout {
        val clamped = level.coerceIn(MODULAR_MIN_LEVEL, TreeGeometryHelper.MAX_TREE_LEVEL)
        val front = canopyRecipeForLevel(clamped).filterNot { it.isBackLayer }
        val fallback = front.first()

        // Deep central lower front cluster to cleanly swallow the top tip of the trunk-wrapping vine
        val centerCluster = front
            .filter { kotlin.math.abs(it.offsetXFrac) <= 0.14f }
            .maxByOrNull { it.offsetYFrac }
            ?: front.minByOrNull { kotlin.math.abs(it.offsetXFrac) }
            ?: fallback

        val leftLower = front
            .filter { it.offsetXFrac <= -0.18f }
            .maxByOrNull { it.offsetYFrac }
            ?: fallback

        val leftOuter = front
            .filter { it.offsetXFrac <= -0.26f }
            .minByOrNull { it.offsetXFrac }
            ?: leftLower

        val rightLower = front
            .filter { it.offsetXFrac >= 0.18f }
            .maxByOrNull { it.offsetYFrac }
            ?: fallback

        val rightOuter = front
            .filter { it.offsetXFrac >= 0.26f }
            .maxByOrNull { it.offsetXFrac }
            ?: rightLower

        val leftUpperMid = front
            .filter { it.offsetXFrac in -0.28f..-0.08f }
            .minByOrNull { it.offsetYFrac }
            ?: leftOuter

        val rightUpperMid = front
            .filter { it.offsetXFrac in 0.08f..0.28f }
            .minByOrNull { it.offsetYFrac }
            ?: rightOuter

        // 3 draped U-curve swag vines anchored inside distinct Layer 5 clusters:
        // 0: Left outer wing <-> Center crown (frames left canopy underside cleanly)
        // 1: Center crown <-> Right outer wing (frames right canopy underside high & clear of Mouth/Spider)
        // 2: Left outer wing <-> Left/Center or wide upper arch (adds lush fullness at higher levels/growth)
        val swagPairs = listOf(
            SwagVineAnchorPair(
                startCluster = leftLower,
                endCluster = centerCluster,
                sagOverTrunkH = if (clamped >= 12) 0.115f else 0.100f,
                windSpeed = 0.95f,
                phase = 0.55f,
            ),
            SwagVineAnchorPair(
                startCluster = centerCluster,
                endCluster = rightOuter,
                sagOverTrunkH = if (clamped >= 12) 0.110f else 0.095f,
                windSpeed = 1.08f,
                phase = 2.25f,
            ),
            SwagVineAnchorPair(
                startCluster = leftOuter,
                endCluster = if (clamped >= 12) rightUpperMid else leftUpperMid.takeIf { it != leftOuter } ?: rightLower,
                sagOverTrunkH = if (clamped >= 12) 0.145f else 0.120f,
                windSpeed = 0.86f,
                phase = 4.05f,
            ),
        )

        // 3 hanging single-end vines (Lv 11–16) rooted inside outer Layer 5 clusters
        val hangingAnchors = listOf(
            HangingVineAnchorSpec(
                cluster = leftOuter,
                lengthOverTrunkH = if (clamped >= 14) 0.34f else 0.27f,
                windSpeed = 0.92f,
                phase = 0.85f,
                curveDir = -1f,
                isRightSide = false,
            ),
            HangingVineAnchorSpec(
                cluster = rightOuter,
                lengthOverTrunkH = if (clamped >= 14) 0.31f else 0.25f,
                windSpeed = 1.06f,
                phase = 2.60f,
                curveDir = 1f,
                isRightSide = true,
            ),
            HangingVineAnchorSpec(
                cluster = leftLower,
                lengthOverTrunkH = if (clamped >= 14) 0.26f else 0.21f,
                windSpeed = 1.16f,
                phase = 4.35f,
                curveDir = -0.82f,
                isRightSide = false,
            ),
        )

        return CanopyVineAnchorLayout(
            trunkTipCluster = centerCluster,
            swagPairs = swagPairs,
            hangingAnchors = hangingAnchors,
        )
    }
}

