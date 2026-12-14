package com.example.model

import com.example.R

enum class WaveRule {
    CONSECUTIVE_ASC,
    GAPPED_ASC,
    SKIP_COUNT_2,
    RANDOM_ASC,
    ALTERNATING_ASC_DESC,
    VISUAL_ADDITION_10,
    STEP_PATTERN,
    EVEN_OR_ODD_FILTER,
    ARITHMETIC_20,
    MIXED_SYNTHESIS,
}

enum class FeedRuleMode {
    ASCENDING,
    DESCENDING,
    EVEN_ONLY,
    ODD_ONLY,
}

data class LevelLessonSpec(
    val level: Int,
    val minXp: Int,
    val maxNumbersPerWave: Int,
    val minNumbersPerWave: Int = maxNumbersPerWave,
    val numberRange: IntRange,
    val waveRule: WaveRule,
    val wavesTargetForLevel: Int = 4,
    val unlocksSatelliteScenes: Boolean = false,
    val unlocksTaming: Boolean = false,
    val usesLodDotBugs: Boolean = false,
    val descriptionVi: String,
)

data class TreeLevelSpec(
    val level: Int,
    val stage: TreeStage,
    val drawableResId: Int,
    val stageZoom: Float,
    val screenHeightFraction: Float,
    val pngVisibleHeightRatio: Float,
    val pngBottomPadRatio: Float,
    val minXp: Int,
    val lesson: LevelLessonSpec,
    /** Measured mid-trunk half-width of the tree PNG divided by the tree's visible rendered height. */
    val trunkHalfWidthOverVisibleH: Float = 0.056f,
    /** Bottom of the bare woody trunk perch band as a fraction of visible tree height up from TREE_GROUND_Y. */
    val trunkPerchMinHeightFrac: Float = 0.12f,
    /** Top of the bare woody trunk perch band (below leafy fork) as a fraction of visible tree height up from TREE_GROUND_Y. */
    val trunkPerchMaxHeightFrac: Float = 0.44f,
)

data class TreeBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

object TreeGeometryHelper {

    const val TREE_CENTER_X = 0.50f

    /** Anchored Bottom-Center at 32% up from bottom edge of screen (1.0 - 0.32 = 0.68) for a spacious anti-home-bar landscape meadow. */
    const val TREE_GROUND_Y = 0.68f

    const val STAGE_ZOOM_TRANSITION_MS = 1500
    const val LEVEL_UP_GLOW_DURATION_MS = 600
    const val MIN_TREE_LEVEL = 1
    const val MAX_TREE_LEVEL = 16
    const val TWO_VIEW_MIN_LEVEL = 8
    const val CLOUD_GAP_MIN_LEVEL = 12
    const val PANORAMA_PIVOT_Y = 0.86f
    const val SPIDER_LOWER_ROOT_NORM_Y = 0.105f
    const val SPIDER_UPPER_CANOPY_NORM_Y = 0.87f
    const val SPIDER_BOTTOM_SAFE_MARGIN_DP = 38f

    /** Standard XP rewards aligned with the 16-level lesson curve (~4 waves per early level). */
    const val FEED_NUMBER_BASE_XP = 5
    const val FEED_NUMBER_BOOST_XP = 8
    const val WAVE_CLEAR_BONUS_XP = 10
    const val SATELLITE_SCENES_UNLOCK_LEVEL = 4

    val levelSpecs: List<TreeLevelSpec> = listOf(
        // Lv 1–7 (Chế độ 1-View, maxCameraPanY = 0f): cameraZoom 1.80f -> 1.30f, worldHeightFrac 0.30f -> 0.62f
        TreeLevelSpec(
            level = 1, stage = TreeStage.SEEDLING, drawableResId = R.drawable.tree_01,
            stageZoom = 1.80f, screenHeightFraction = 0.30f, pngVisibleHeightRatio = 0.462f, pngBottomPadRatio = 0.001f,
            minXp = 0,
            lesson = LevelLessonSpec(
                level = 1, minXp = 0, maxNumbersPerWave = 3, minNumbersPerWave = 3,
                numberRange = 1..10, waveRule = WaveRule.CONSECUTIVE_ASC, wavesTargetForLevel = 4,
                descriptionVi = "Dãy số liên tiếp 1..10 (3 số/màn)",
            ),
            trunkHalfWidthOverVisibleH = 0.030f, trunkPerchMinHeightFrac = 0.10f, trunkPerchMaxHeightFrac = 0.30f,
        ),
        TreeLevelSpec(
            level = 2, stage = TreeStage.SEEDLING, drawableResId = R.drawable.tree_02,
            stageZoom = 1.70f, screenHeightFraction = 0.36f, pngVisibleHeightRatio = 0.772f, pngBottomPadRatio = 0.004f,
            minXp = 100,
            lesson = LevelLessonSpec(
                level = 2, minXp = 100, maxNumbersPerWave = 6, minNumbersPerWave = 6,
                numberRange = 1..10, waveRule = WaveRule.CONSECUTIVE_ASC, wavesTargetForLevel = 4,
                descriptionVi = "Dãy số liên tiếp 1..10 (6 số/màn)",
            ),
            trunkHalfWidthOverVisibleH = 0.036f, trunkPerchMinHeightFrac = 0.10f, trunkPerchMaxHeightFrac = 0.30f,
        ),
        TreeLevelSpec(
            level = 3, stage = TreeStage.SEEDLING, drawableResId = R.drawable.tree_03,
            stageZoom = 1.62f, screenHeightFraction = 0.42f, pngVisibleHeightRatio = 0.987f, pngBottomPadRatio = 0.007f,
            minXp = 260,
            lesson = LevelLessonSpec(
                level = 3, minXp = 260, maxNumbersPerWave = 10, minNumbersPerWave = 10,
                numberRange = 1..10, waveRule = WaveRule.CONSECUTIVE_ASC, wavesTargetForLevel = 4,
                descriptionVi = "Trọn dãy số liên tiếp 1..10 (10 số/màn)",
            ),
            trunkHalfWidthOverVisibleH = 0.042f, trunkPerchMinHeightFrac = 0.10f, trunkPerchMaxHeightFrac = 0.30f,
        ),
        TreeLevelSpec(
            level = 4, stage = TreeStage.SAPLING, drawableResId = R.drawable.tree_04,
            stageZoom = 1.54f, screenHeightFraction = 0.47f, pngVisibleHeightRatio = 0.515f, pngBottomPadRatio = 0.006f,
            minXp = 500,
            lesson = LevelLessonSpec(
                level = 4, minXp = 500, maxNumbersPerWave = 6, minNumbersPerWave = 6,
                numberRange = 1..10, waveRule = WaveRule.GAPPED_ASC, wavesTargetForLevel = 4,
                unlocksSatelliteScenes = true,
                descriptionVi = "Số khuyết trong 1..10 (6 số/màn) • Mở khóa cảnh vệ tinh",
            ),
            trunkHalfWidthOverVisibleH = 0.040f, trunkPerchMinHeightFrac = 0.10f, trunkPerchMaxHeightFrac = 0.30f,
        ),
        TreeLevelSpec(
            level = 5, stage = TreeStage.SAPLING, drawableResId = R.drawable.tree_05,
            stageZoom = 1.46f, screenHeightFraction = 0.52f, pngVisibleHeightRatio = 0.674f, pngBottomPadRatio = 0.000f,
            minXp = 700,
            lesson = LevelLessonSpec(
                level = 5, minXp = 700, maxNumbersPerWave = 8, minNumbersPerWave = 6,
                numberRange = 6..15, waveRule = WaveRule.CONSECUTIVE_ASC, wavesTargetForLevel = 4,
                descriptionVi = "Dãy số mở rộng 6..15 (6–8 số/màn)",
            ),
            trunkHalfWidthOverVisibleH = 0.046f, trunkPerchMinHeightFrac = 0.10f, trunkPerchMaxHeightFrac = 0.30f,
        ),
        TreeLevelSpec(
            level = 6, stage = TreeStage.SAPLING, drawableResId = R.drawable.tree_06,
            stageZoom = 1.38f, screenHeightFraction = 0.57f, pngVisibleHeightRatio = 0.830f, pngBottomPadRatio = 0.006f,
            minXp = 950,
            lesson = LevelLessonSpec(
                level = 6, minXp = 950, maxNumbersPerWave = 10, minNumbersPerWave = 8,
                numberRange = 1..20, waveRule = WaveRule.CONSECUTIVE_ASC, wavesTargetForLevel = 4,
                descriptionVi = "Dãy số 1..20 (8–10 số/màn)",
            ),
            trunkHalfWidthOverVisibleH = 0.052f, trunkPerchMinHeightFrac = 0.10f, trunkPerchMaxHeightFrac = 0.31f,
        ),
        TreeLevelSpec(
            level = 7, stage = TreeStage.SAPLING, drawableResId = R.drawable.tree_07,
            stageZoom = 1.30f, screenHeightFraction = 0.62f, pngVisibleHeightRatio = 0.990f, pngBottomPadRatio = 0.007f,
            minXp = 1250,
            lesson = LevelLessonSpec(
                level = 7, minXp = 1250, maxNumbersPerWave = 8, minNumbersPerWave = 6,
                numberRange = 1..16, waveRule = WaveRule.SKIP_COUNT_2, wavesTargetForLevel = 4,
                unlocksTaming = true,
                descriptionVi = "Đếm nhảy bước 2 chẵn/lẻ (6–8 số/màn) • Mở khóa Thuần Hóa & Sóc",
            ),
            // Measured from tree_07.png: bare trunk is bottom ~31% of visible height, mid-trunk half-width ~5.6% of visibleH
            trunkHalfWidthOverVisibleH = 0.056f, trunkPerchMinHeightFrac = 0.08f, trunkPerchMaxHeightFrac = 0.31f,
        ),
        // Lv 8–11 (Chế độ 2-View Cây trưởng thành — 2 nửa liền mạch, không khuyết khoảng giữa): cameraZoom 1.22f -> 1.08f, worldHeightFrac 1.16f..1.34f
        TreeLevelSpec(
            level = 8, stage = TreeStage.WOODY_MATURE, drawableResId = R.drawable.tree_08,
            stageZoom = 1.22f, screenHeightFraction = 1.16f, pngVisibleHeightRatio = 0.516f, pngBottomPadRatio = 0.000f,
            minXp = 1600,
            lesson = LevelLessonSpec(
                level = 8, minXp = 1600, maxNumbersPerWave = 8, minNumbersPerWave = 7,
                numberRange = 1..20, waveRule = WaveRule.RANDOM_ASC, wavesTargetForLevel = 4,
                descriptionVi = "Số ngẫu nhiên hoàn toàn trong 1..20 (7–8 số/màn)",
            ),
            // Synced with modular tree_trunk_lv8.png bare woody bark
            trunkHalfWidthOverVisibleH = 0.056f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.46f,
        ),
        TreeLevelSpec(
            level = 9, stage = TreeStage.WOODY_MATURE, drawableResId = R.drawable.tree_09,
            stageZoom = 1.22f, screenHeightFraction = 1.22f, pngVisibleHeightRatio = 0.675f, pngBottomPadRatio = 0.000f,
            minXp = 2000,
            lesson = LevelLessonSpec(
                level = 9, minXp = 2000, maxNumbersPerWave = 8, minNumbersPerWave = 6,
                numberRange = 1..20, waveRule = WaveRule.ALTERNATING_ASC_DESC, wavesTargetForLevel = 4,
                descriptionVi = "Xen kẽ Tăng dần & Đếm ngược Lớn→Nhỏ",
            ),
            // Synced with modular tree_trunk_lv9.png bare woody bark
            trunkHalfWidthOverVisibleH = 0.058f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.46f,
        ),
        TreeLevelSpec(
            level = 10, stage = TreeStage.WOODY_MATURE, drawableResId = R.drawable.tree_10,
            stageZoom = 1.08f, screenHeightFraction = 1.28f, pngVisibleHeightRatio = 0.834f, pngBottomPadRatio = 0.000f,
            minXp = 2450,
            lesson = LevelLessonSpec(
                level = 10, minXp = 2450, maxNumbersPerWave = 8, minNumbersPerWave = 6,
                numberRange = 1..20, waveRule = WaveRule.VISUAL_ADDITION_10, wavesTargetForLevel = 4,
                descriptionVi = "Số 1..20 kèm phép cộng trực quan phạm vi 10",
            ),
            // Synced with modular tree_trunk_lv10.png bare woody bark
            trunkHalfWidthOverVisibleH = 0.055f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.46f,
        ),
        TreeLevelSpec(
            level = 11, stage = TreeStage.WOODY_MATURE, drawableResId = R.drawable.tree_11,
            stageZoom = 1.08f, screenHeightFraction = 1.34f, pngVisibleHeightRatio = 0.991f, pngBottomPadRatio = 0.001f,
            minXp = 2950,
            lesson = LevelLessonSpec(
                level = 11, minXp = 2950, maxNumbersPerWave = 6, minNumbersPerWave = 4,
                numberRange = 2..20, waveRule = WaveRule.STEP_PATTERN, wavesTargetForLevel = 4,
                descriptionVi = "Dãy quy luật bước nhảy (+2, +3, +5) & chuỗi Tổ Kiến/Tổ Ong",
            ),
            // Synced with modular tree_trunk_lv11.png bare woody bark
            trunkHalfWidthOverVisibleH = 0.064f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.45f,
        ),
        // Lv 12–16 (Chế độ 2-View Cổ thụ & Đại thụ — 2 nửa khớp kín kèm Khe trượt mây): cameraZoom 0.90f -> 0.85f, worldHeightFrac 1.46f..1.56f
        TreeLevelSpec(
            level = 12, stage = TreeStage.ANCIENT, drawableResId = R.drawable.tree_12,
            stageZoom = 0.90f, screenHeightFraction = 1.46f, pngVisibleHeightRatio = 0.693f, pngBottomPadRatio = 0.001f,
            minXp = 3500,
            lesson = LevelLessonSpec(
                level = 12, minXp = 3500, maxNumbersPerWave = 8, minNumbersPerWave = 6,
                numberRange = 1..20, waveRule = WaveRule.EVEN_OR_ODD_FILTER, wavesTargetForLevel = 4,
                usesLodDotBugs = true,
                descriptionVi = "Lọc Số Chẵn hoặc Số Lẻ (bọ chấm bay LOD)",
            ),
            trunkHalfWidthOverVisibleH = 0.070f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.45f,
        ),
        TreeLevelSpec(
            level = 13, stage = TreeStage.ANCIENT, drawableResId = R.drawable.tree_13,
            stageZoom = 0.90f, screenHeightFraction = 1.48f, pngVisibleHeightRatio = 0.992f, pngBottomPadRatio = 0.000f,
            minXp = 4200,
            lesson = LevelLessonSpec(
                level = 13, minXp = 4200, maxNumbersPerWave = 8, minNumbersPerWave = 6,
                numberRange = 1..20, waveRule = WaveRule.ARITHMETIC_20, wavesTargetForLevel = 4,
                usesLodDotBugs = true,
                descriptionVi = "Sắp xếp giá trị số & phép cộng/trừ trong 20",
            ),
            trunkHalfWidthOverVisibleH = 0.074f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.44f,
        ),
        TreeLevelSpec(
            level = 14, stage = TreeStage.GIANT_GREAT, drawableResId = R.drawable.tree_14,
            stageZoom = 0.85f, screenHeightFraction = 1.50f, pngVisibleHeightRatio = 0.714f, pngBottomPadRatio = 0.000f,
            minXp = 5000,
            lesson = LevelLessonSpec(
                level = 14, minXp = 5000, maxNumbersPerWave = 9, minNumbersPerWave = 7,
                numberRange = 1..20, waveRule = WaveRule.MIXED_SYNTHESIS, wavesTargetForLevel = 4,
                usesLodDotBugs = true,
                descriptionVi = "Tổng hợp nâng cao I: xuôi/ngược, chẵn/lẻ, phép tính",
            ),
            trunkHalfWidthOverVisibleH = 0.078f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.42f,
        ),
        TreeLevelSpec(
            level = 15, stage = TreeStage.GIANT_GREAT, drawableResId = R.drawable.tree_15,
            stageZoom = 0.85f, screenHeightFraction = 1.53f, pngVisibleHeightRatio = 0.853f, pngBottomPadRatio = 0.000f,
            minXp = 5900,
            lesson = LevelLessonSpec(
                level = 15, minXp = 5900, maxNumbersPerWave = 10, minNumbersPerWave = 8,
                numberRange = 1..20, waveRule = WaveRule.MIXED_SYNTHESIS, wavesTargetForLevel = 4,
                usesLodDotBugs = true,
                descriptionVi = "Tổng hợp nâng cao II: thử thách Ngày–Đêm–Mưa",
            ),
            trunkHalfWidthOverVisibleH = 0.092f, trunkPerchMinHeightFrac = 0.13f, trunkPerchMaxHeightFrac = 0.40f,
        ),
        TreeLevelSpec(
            level = 16, stage = TreeStage.GIANT_GREAT, drawableResId = R.drawable.tree_16,
            stageZoom = 0.85f, screenHeightFraction = 1.56f, pngVisibleHeightRatio = 0.997f, pngBottomPadRatio = 0.000f,
            minXp = 7000,
            lesson = LevelLessonSpec(
                level = 16, minXp = 7000, maxNumbersPerWave = 10, minNumbersPerWave = 8,
                numberRange = 1..20, waveRule = WaveRule.MIXED_SYNTHESIS, wavesTargetForLevel = 4,
                usesLodDotBugs = true,
                descriptionVi = "Cây Đại Thụ Viên Mãn: tổng hợp mọi bài học",
            ),
            trunkHalfWidthOverVisibleH = 0.106f, trunkPerchMinHeightFrac = 0.12f, trunkPerchMaxHeightFrac = 0.38f,
        ),
    )

    fun specForLevel(level: Int): TreeLevelSpec {
        val clamped = level.coerceIn(MIN_TREE_LEVEL, MAX_TREE_LEVEL)
        return levelSpecs[clamped - 1]
    }

    fun lessonForLevel(level: Int): LevelLessonSpec = specForLevel(level).lesson

    fun feedXpReward(hasGrowthBoost: Boolean): Int =
        if (hasGrowthBoost) FEED_NUMBER_BOOST_XP else FEED_NUMBER_BASE_XP

    fun areSatelliteScenesUnlocked(treeLevel: Int): Boolean =
        treeLevel >= SATELLITE_SCENES_UNLOCK_LEVEL

    fun xpProgressInLevel(xp: Int, level: Int = levelForXp(xp)): Float {
        val clamped = level.coerceIn(MIN_TREE_LEVEL, MAX_TREE_LEVEL)
        if (clamped >= MAX_TREE_LEVEL) return 1f
        val curMin = minXpForLevel(clamped)
        val nextMin = minXpForLevel(clamped + 1)
        val span = (nextMin - curMin).coerceAtLeast(1)
        return ((xp - curMin).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun levelForXp(xp: Int): Int {
        var matched = 1
        for (spec in levelSpecs) {
            if (xp >= spec.minXp) {
                matched = spec.level
            } else {
                break
            }
        }
        return matched
    }

    fun minXpForLevel(level: Int): Int = specForLevel(level).minXp

    fun defaultLevelForStage(stage: TreeStage): Int = when (stage) {
        TreeStage.SEEDLING -> 2
        TreeStage.SAPLING -> 5
        TreeStage.WOODY_MATURE -> 9
        TreeStage.ANCIENT -> 13
        TreeStage.GIANT_GREAT -> 15
    }

    fun cameraZoomForStage(stage: TreeStage): Float = when (stage) {
        TreeStage.SEEDLING -> 1.70f
        TreeStage.SAPLING -> 1.46f
        TreeStage.WOODY_MATURE -> 1.22f
        TreeStage.ANCIENT -> 0.90f
        TreeStage.GIANT_GREAT -> 0.85f
    }

    fun cameraZoomForLevel(level: Int): Float = specForLevel(level).stageZoom

    fun isTwoViewLevel(level: Int): Boolean = level >= TWO_VIEW_MIN_LEVEL

    fun hasCloudDriftGap(level: Int): Boolean = level >= CLOUD_GAP_MIN_LEVEL

    /** World height of the Knowledge Tree in multiples of landscape viewport height H (`0.30f..2.35f`). */
    fun worldHeightFraction(level: Int): Float = specForLevel(level).screenHeightFraction

    /**
     * Vertical pan offset (`> 0` shifts world downward so the upper half of the tree enters screen space):
     * - Lv 1–7: `0f` (1-View mode; entire tree fits inside one landscape frame).
     * - Lv 8–16: exact 2 contiguous halves of the tree with ZERO missing middle gap (`1.0f - maxCameraPanY >= 0.06f`),
     *   framing the crown top cleanly below the top HUD (`screenTopY ≈ 0.06f..0.10f`).
     */
    fun maxCameraPanY(level: Int): Float {
        val clamped = level.coerceIn(MIN_TREE_LEVEL, MAX_TREE_LEVEL)
        if (clamped < TWO_VIEW_MIN_LEVEL) return 0f
        val hFrac = worldHeightFraction(clamped)
        val worldTopY = TREE_GROUND_Y - hFrac
        val topMargin = when {
            clamped >= 15 -> 0.06f
            clamped == 14 -> 0.07f
            clamped >= 12 -> 0.08f
            clamped >= 10 -> 0.09f
            else -> 0.10f
        }
        return (topMargin - worldTopY).coerceIn(0f, 0.94f)
    }

    /** Target vertical camera pan for [view] at [level]; `PANORAMA_OVERVIEW` always interpolates back to `0f`. */
    fun targetCameraPanY(view: TreeCameraView, level: Int): Float = when (view) {
        TreeCameraView.UPPER_CANOPY -> maxCameraPanY(level)
        TreeCameraView.LOWER_ROOT, TreeCameraView.PANORAMA_OVERVIEW -> 0f
    }

    /** Auto-resets camera view to `LOWER_ROOT` whenever level drops into 1-View range (`<= 7`). */
    fun resolveCameraViewForLevel(view: TreeCameraView, level: Int): TreeCameraView =
        if (isTwoViewLevel(level)) view else TreeCameraView.LOWER_ROOT

    /**
     * Overview scale factor for `PANORAMA_OVERVIEW` around `PANORAMA_PIVOT_Y = 0.86f` so the entire
     * tree from roots (`0.68f`) to top crown (`0.68f - worldHeightFrac`) fits cleanly inside one landscape frame.
     */
    fun panoramaOverviewScale(level: Int): Float {
        val clamped = level.coerceIn(MIN_TREE_LEVEL, MAX_TREE_LEVEL)
        if (!isTwoViewLevel(clamped)) return 1f
        val hFrac = worldHeightFraction(clamped)
        val totalSpan = (PANORAMA_PIVOT_Y - (TREE_GROUND_Y - hFrac)).coerceAtLeast(0.50f)
        return (0.78f / totalSpan).coerceIn(0.42f, 0.62f)
    }

    /**
     * Wide full-view overview scale used by both `PANORAMA_OVERVIEW` and the "Đi đâu chơi nào"
     * Scene Picker so the entire Knowledge Tree + neighboring glimpses of Suối Nguồn (left) and
     * Đại Lộ (right) come cleanly into frame across all unlocked levels (Lv 4–16).
     */
    fun fullOverviewScale(level: Int, forceWideForScenePicker: Boolean = false): Float {
        val clamped = level.coerceIn(MIN_TREE_LEVEL, MAX_TREE_LEVEL)
        val base = panoramaOverviewScale(clamped)
        return if (forceWideForScenePicker) minOf(base, 0.62f) else base
    }

    data class VisibleWorldBoundsX(
        val minX: Float,
        val maxX: Float,
    )

    /**
     * Computes actual horizontal `worldNormX` bounds visible inside the viewport for [activeScale]
     * (`1f` normally, or `overviewScale` when Panorama Overview / Scene Picker / Dive Cinema is active).
     */
    fun visibleWorldBoundsX(activeScale: Float): VisibleWorldBoundsX {
        val safeScale = activeScale.coerceAtLeast(0.25f)
        val visibleHalfWidthNorm = 0.5f / safeScale
        return VisibleWorldBoundsX(
            minX = 0.5f - visibleHalfWidthNorm,
            maxX = 0.5f + visibleHalfWidthNorm,
        )
    }

    /**
     * Computes top-edge `worldNormY` visible inside the viewport for [activeScale] around `PANORAMA_PIVOT_Y`.
     */
    fun visibleWorldTopY(activeScale: Float): Float {
        val safeScale = activeScale.coerceAtLeast(0.25f)
        return PANORAMA_PIVOT_Y - (PANORAMA_PIVOT_Y / safeScale)
    }

    /** Resolves active horizontal/vertical overview zoom scale for simulation edge checks. */
    fun activeWorldOverviewScale(
        treeLevel: Int,
        treeCameraView: TreeCameraView,
        isScenePickerOpen: Boolean,
        isEagleDiveCinema: Boolean,
    ): Float {
        val isFullOverview = treeCameraView == TreeCameraView.PANORAMA_OVERVIEW ||
            isScenePickerOpen ||
            isEagleDiveCinema
        return if (isFullOverview) {
            fullOverviewScale(level = treeLevel, forceWideForScenePicker = isScenePickerOpen)
        } else {
            1f
        }
    }

    /** Projects a WorldSpace normalized Y coordinate into ScreenSpace normalized Y. */
    fun worldToScreenNormY(worldNormY: Float, cameraPanY: Float): Float = worldNormY + cameraPanY

    /** Inverts a ScreenSpace normalized Y coordinate back into WorldSpace normalized Y for hit-testing & drag-drop. */
    fun screenToWorldNormY(screenNormY: Float, cameraPanY: Float): Float = screenNormY - cameraPanY

    /**
     * Screen-space normalized X for the Transition Spider beside the Knowledge Tree trunk
     * (`0.50f + trunkBarkHalfWidthNorm + offset`, clamped to `0.58f..0.66f` to sit under the
     * upper-right leafy canopy while clearing the Tree Mouth & HUD).
     */
    fun transitionSpiderScreenNormX(
        level: Int,
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
        cameraZoom: Float = cameraZoomForLevel(level),
    ): Float {
        val barkHalfW = trunkBarkHalfWidthNorm(
            level = level,
            viewportWidthOverHeight = viewportWidthOverHeight,
            cameraZoom = cameraZoom,
        )
        val aspect = viewportWidthOverHeight.coerceIn(0.45f, 2.60f)
        val gapNorm = (0.068f / aspect).coerceIn(0.032f, 0.065f)
        return (TREE_CENTER_X + barkHalfW + gapNorm).coerceIn(0.58f, 0.66f)
    }

    /**
     * WorldSpace normalized Y of the high leafy branch on the Knowledge Tree canopy where the
     * Transition Spider's silk thread is permanently anchored (above screen in `LOWER_ROOT` and
     * clearly inside the upper-right foliage in `UPPER_CANOPY`).
     */
    fun transitionSpiderBranchWorldNormY(level: Int): Float {
        val clamped = level.coerceIn(MIN_TREE_LEVEL, MAX_TREE_LEVEL)
        val hFrac = worldHeightFraction(clamped)
        return TREE_GROUND_Y - hFrac * 0.78f
    }

    /**
     * Screen-space normalized Y for the Transition Spider dangling from its leafy branch silk:
     * - `LOWER_ROOT`: ~`0.085f..0.105f` (tucked near the top edge of View 1 while keeping a short silk thread visible).
     * - `UPPER_CANOPY`: ~`0.87f` (low near the bottom edge of View 2, clamped to stay >= 38dp above bottom).
     */
    fun transitionSpiderScreenNormY(
        view: TreeCameraView,
        screenHeightPx: Float = 0f,
        density: Float = 1f,
        minBottomClearanceDp: Float = SPIDER_BOTTOM_SAFE_MARGIN_DP,
    ): Float = when (view) {
        TreeCameraView.UPPER_CANOPY -> {
            if (screenHeightPx > 1f) {
                val minClearPx = minBottomClearanceDp * density.coerceAtLeast(0.5f)
                val maxCenterNormY = ((screenHeightPx - minClearPx) / screenHeightPx).coerceIn(0.55f, 0.90f)
                minOf(SPIDER_UPPER_CANOPY_NORM_Y, maxCenterNormY)
            } else {
                SPIDER_UPPER_CANOPY_NORM_Y
            }
        }
        else -> {
            if (screenHeightPx > 1f) {
                val minTopClearPx = 42f * density.coerceAtLeast(0.5f)
                (minTopClearPx / screenHeightPx).safeCoerceIn(0.085f, SPIDER_LOWER_ROOT_NORM_Y)
            } else {
                SPIDER_LOWER_ROOT_NORM_Y
            }
        }
    }

    /**
     * Returns true whenever consecutive levels step across distinct zoom values.
     */
    fun isStageZoomOutTransition(fromLevel: Int, toLevel: Int): Boolean =
        kotlin.math.abs(specForLevel(fromLevel).stageZoom - specForLevel(toLevel).stageZoom) > 0.001f

    fun scaleFactor(stage: TreeStage): Float = when (stage) {
        TreeStage.SEEDLING -> 0.40f
        TreeStage.SAPLING -> 0.62f
        TreeStage.WOODY_MATURE -> 0.84f
        TreeStage.ANCIENT -> 1.02f
        TreeStage.GIANT_GREAT -> 1.18f
    }

    fun treeHeightFraction(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float {
        val spec = specForLevel(level)
        return if (spec.stage == stage) spec.screenHeightFraction else specForLevel(defaultLevelForStage(stage)).screenHeightFraction
    }

    fun trunkHeightNorm(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float =
        treeHeightFraction(stage, level) * 0.56f

    fun crownYNorm(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float =
        TREE_GROUND_Y - trunkHeightNorm(stage, level)

    fun canopyCenterYNorm(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float {
        val spec = specForLevel(level)
        val effectiveLevel = if (spec.stage == stage) spec.level else defaultLevelForStage(stage)
        val centerFrac = if (effectiveLevel >= TWO_VIEW_MIN_LEVEL) 0.76f else 0.72f
        return TREE_GROUND_Y - treeHeightFraction(stage, effectiveLevel) * centerFrac
    }

    const val DEFAULT_PORTRAIT_ASPECT = 0.46f
    const val DEFAULT_LANDSCAPE_ASPECT = 1.78f

    fun canopyRadiusXNorm(
        stage: TreeStage,
        level: Int = defaultLevelForStage(stage),
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val spec = specForLevel(level)
        val effectiveLevel = if (spec.stage == stage) spec.level else defaultLevelForStage(stage)
        val aspect = viewportWidthOverHeight.coerceIn(0.45f, 2.60f)
        val radiusFactor = when {
            effectiveLevel >= CLOUD_GAP_MIN_LEVEL -> 0.44f
            effectiveLevel >= TWO_VIEW_MIN_LEVEL -> 0.39f
            else -> 0.35f
        }
        return (treeHeightFraction(stage, effectiveLevel) * radiusFactor / aspect).coerceIn(0.045f, 0.42f)
    }

    fun canopyRadiusYNorm(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float {
        val spec = specForLevel(level)
        val effectiveLevel = if (spec.stage == stage) spec.level else defaultLevelForStage(stage)
        val radiusYFactor = if (effectiveLevel >= TWO_VIEW_MIN_LEVEL) 0.225f else 0.22f
        return (treeHeightFraction(stage, effectiveLevel) * radiusYFactor).coerceIn(0.045f, 0.38f)
    }

    /**
     * Tree mouth drop zone for feeding number/letter cards:
     * - Lv 1–7: proportional lower-mid trunk (`TREE_GROUND_Y - 0.46 * worldHeightFrac`).
     * - Lv 8–16: anchored firmly on the lower woody trunk within `LOWER_ROOT` (`0.36f..0.46f`)
     *   so dragging cards from the meadow into the tree mouth never breaks in 2-View mode.
     */
    fun treeMouthYNorm(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float {
        val spec = specForLevel(level)
        val effectiveLevel = if (spec.stage == stage) spec.level else defaultLevelForStage(stage)
        return if (effectiveLevel < TWO_VIEW_MIN_LEVEL) {
            TREE_GROUND_Y - treeHeightFraction(stage, effectiveLevel) * 0.46f
        } else {
            val t = ((effectiveLevel - TWO_VIEW_MIN_LEVEL).toFloat() / (MAX_TREE_LEVEL - TWO_VIEW_MIN_LEVEL).toFloat()).coerceIn(0f, 1f)
            (0.42f - 0.04f * t).coerceIn(0.36f, 0.46f)
        }
    }

    fun isInsideCanopyForPerch(
        normX: Float,
        normY: Float,
        stage: TreeStage,
        level: Int = defaultLevelForStage(stage),
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Boolean {
        val dx = (normX - TREE_CENTER_X) / canopyRadiusXNorm(stage, level, viewportWidthOverHeight)
        val dy = (normY - canopyCenterYNorm(stage, level)) / canopyRadiusYNorm(stage, level)
        return dx * dx + dy * dy <= 1.0f
    }

    fun chameleonAnchor(
        stage: TreeStage,
        level: Int = defaultLevelForStage(stage),
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> {
        val rx = canopyRadiusXNorm(stage, level, viewportWidthOverHeight)
        val ry = canopyRadiusYNorm(stage, level)
        val cy = canopyCenterYNorm(stage, level)
        return (TREE_CENTER_X + rx * 0.42f) to (cy + ry * 0.14f)
    }

    /**
     * Exact normalized half-width of the visible woody trunk bark at [level] for a viewport with
     * width/height ratio [viewportWidthOverHeight], synced 1:1 with `worldHeightFrac` rendered in [SpeciesArt2D].
     */
    fun trunkBarkHalfWidthNorm(
        level: Int,
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
        @Suppress("UNUSED_PARAMETER") cameraZoom: Float = specForLevel(level).stageZoom,
        heightFraction: Float = specForLevel(level).screenHeightFraction,
    ): Float {
        val spec = specForLevel(level)
        val aspect = viewportWidthOverHeight.coerceIn(0.45f, 2.60f)
        val visibleHeightFrac = heightFraction.coerceIn(0.15f, 2.50f)
        val halfWOverScreenH = visibleHeightFrac * spec.trunkHalfWidthOverVisibleH
        return (halfWOverScreenH / aspect).coerceIn(0.005f, 0.16f)
    }

    /**
     * Generates staggered woody mushroom jumping platforms anchored flush along the Knowledge Tree bark
     * (left-leaning `side = -1`, horizontally flipped right-leaning `side = +1`, and centered `side = 0`):
     * - Lv 1..5: empty (seedlings/young saplings remain clean).
     * - Lv 6..7: 3 shelves (lower-left, mid-right, and lower-center well below the Tree Mouth).
     * - Lv 8..11 (2-View): 4 shelves (lower-left, mid-right, upper-center above Tree Mouth, upper-left).
     * - Lv 12..16 (2-View Ancient/Giant): 6 shelves spanning LOWER_ROOT (left, right, center) and
     *   UPPER_CANOPY (left, center, right).
     *
     * Applies realistic upward trunk taper (`0.70f..0.94f`), keeps center mushrooms cleanly clear of
     * the Tree Mouth (`treeMouthYNorm`), and clears `TransitionSpider` by >= 52dp across BOTH views on Lv 8+.
     */
    fun treeMushroomPlatforms(
        treeLevel: Int,
        aspectRatio: Float = DEFAULT_LANDSCAPE_ASPECT,
        worldHeightFrac: Float = worldHeightFraction(treeLevel),
        cameraZoom: Float = cameraZoomForLevel(treeLevel),
        screenHeightPx: Float = 0f,
        density: Float = 1f,
        bounceById: Map<String, Float> = emptyMap(),
        growthProgress: Float = 1f,
        plantedTiers: Set<Int>? = null,
        growthByTier: Map<Int, Float> = emptyMap(),
    ): List<TreeMushroomPlatform> {
        val level = treeLevel.coerceIn(MIN_TREE_LEVEL, MAX_TREE_LEVEL)
        if (level < 6) return emptyList()

        val clampedGrowth = growthProgress.coerceIn(0f, 1f)
        val safeAspect = aspectRatio.coerceIn(0.45f, 2.60f)
        val refHeightDp = if (screenHeightPx > 1f) {
            (screenHeightPx / density.coerceAtLeast(0.5f)).coerceIn(300f, 900f)
        } else {
            EntityWorldScaleConfig.REFERENCE_SCREEN_HEIGHT_DP
        }
        val baseBarkHalfW = trunkBarkHalfWidthNorm(
            level = level,
            viewportWidthOverHeight = safeAspect,
            cameraZoom = cameraZoom,
            heightFraction = worldHeightFrac,
        )
        val panY = maxCameraPanY(level)
        val spiderClearNormY = (52f / refHeightDp).coerceIn(0.115f, 0.22f)

        // Guard BOTH TransitionSpider anchor coordinates in WorldSpace (View 1 & View 2) on Lv 8+
        val spiderGuardWorldYs = if (level >= TWO_VIEW_MIN_LEVEL) {
            listOf(
                transitionSpiderScreenNormY(TreeCameraView.LOWER_ROOT, screenHeightPx, density),
                0.21f,
                transitionSpiderScreenNormY(TreeCameraView.UPPER_CANOPY, screenHeightPx, density) - panY,
                0.79f - panY,
            )
        } else {
            emptyList()
        }

        // Raw tier definitions: (tierIndex, preferredSide: -1 left / 0 center / +1 right, preferredWorldY, widthDp)
        data class RawTier(val tier: Int, val side: Int, val y: Float, val widthDp: Float)
        val rawTiers: List<RawTier> = when {
            level <= 7 -> listOf(
                RawTier(tier = 0, side = -1, y = 0.54f, widthDp = 52f),
                RawTier(tier = 1, side = +1, y = 0.40f, widthDp = 46f),
                // Center lower trunk (mouth on Lv 6..7 sits at 0.395..0.418f, so 0.59f clears mouth by >= 0.17f)
                RawTier(tier = 2, side = 0, y = 0.59f, widthDp = 46f),
            )
            level <= 11 -> {
                val tier3Y = (TREE_GROUND_Y - worldHeightFrac * 0.56f)
                    .safeCoerceIn(0.32f - panY, 0.06f)
                listOf(
                    RawTier(tier = 0, side = -1, y = 0.55f, widthDp = 54f),
                    RawTier(tier = 1, side = +1, y = 0.35f, widthDp = 49f),
                    // Center upper View-1 trunk (mouth on Lv 8..11 sits at 0.405..0.42f, so 0.22f clears mouth cleanly)
                    RawTier(tier = 2, side = 0, y = 0.22f, widthDp = 50f),
                    RawTier(tier = 3, side = -1, y = tier3Y, widthDp = 45f),
                )
            }
            else -> {
                // Lv 12..16: 3 lower tiers in View 1 (left, right, center) + 3 upper tiers in View 2 (left, center, right)
                val tier3Y = (0.68f - panY).safeCoerceIn(TREE_GROUND_Y - worldHeightFrac * 0.52f, 0.04f)
                val tier4Y = (0.53f - panY).safeCoerceIn(TREE_GROUND_Y - worldHeightFrac * 0.62f, tier3Y - 0.12f)
                val tier5Y = (0.38f - panY).safeCoerceIn(TREE_GROUND_Y - worldHeightFrac * 0.72f, tier4Y - 0.12f)
                listOf(
                    RawTier(tier = 0, side = -1, y = 0.56f, widthDp = 56f),
                    RawTier(tier = 1, side = +1, y = 0.36f, widthDp = 52f),
                    // Center View-1 trunk above mouth (mouth sits at 0.38..0.40f)
                    RawTier(tier = 2, side = 0, y = 0.21f, widthDp = 52f),
                    RawTier(tier = 3, side = -1, y = tier3Y, widthDp = 48f),
                    RawTier(tier = 4, side = 0, y = tier4Y, widthDp = 48f),
                    RawTier(tier = 5, side = +1, y = tier5Y, widthDp = 44f),
                )
            }
        }

        val trunkSpan = (worldHeightFrac * 0.68f).coerceAtLeast(0.24f)
        val activeTiers = if (plantedTiers != null) {
            rawTiers.filter { it.tier in plantedTiers }
        } else {
            rawTiers
        }
        return activeTiers.map { raw ->
            var resolvedSide = raw.side
            var resolvedY = raw.y

            // Enforce >= 52dp vertical clearance from TransitionSpider in BOTH View 1 & View 2 on right side
            if (resolvedSide > 0 && spiderGuardWorldYs.isNotEmpty()) {
                fun conflictsSpider(y: Float): Boolean =
                    spiderGuardWorldYs.any { sy -> kotlin.math.abs(y - sy) < spiderClearNormY }

                if (conflictsSpider(resolvedY)) {
                    val shiftedDown = (resolvedY + spiderClearNormY * 0.65f).coerceAtMost(0.58f)
                    val shiftedUp = (resolvedY - spiderClearNormY * 0.65f).coerceAtLeast(TREE_GROUND_Y - worldHeightFrac * 0.74f)
                    when {
                        !conflictsSpider(shiftedDown) -> resolvedY = shiftedDown
                        !conflictsSpider(shiftedUp) -> resolvedY = shiftedUp
                        else -> resolvedSide = -1 // Flip to left side so it never overlaps the spider
                    }
                }
            }

            // Height-proportional trunk taper: wider near roots (~0.94f), narrowing toward canopy fork (~0.70f..0.85f)
            val heightAboveGround = (TREE_GROUND_Y - resolvedY).coerceAtLeast(0f)
            val trunkHeightRatio = (heightAboveGround / trunkSpan).coerceIn(0f, 1f)
            val taperFactor = when {
                raw.tier == 0 -> (0.94f - 0.08f * trunkHeightRatio).coerceIn(0.84f, 0.94f)
                raw.tier == 1 -> (0.85f - 0.07f * trunkHeightRatio).coerceIn(0.76f, 0.85f)
                else -> (0.78f - 0.08f * trunkHeightRatio).coerceIn(0.70f, 0.78f)
            }
            val taperedBarkHalfW = baseBarkHalfW * taperFactor

            val capWidthOverH = (raw.widthDp / refHeightDp).coerceIn(0.068f, 0.165f)
            val widthNorm = (capWidthOverH / safeAspect).coerceIn(0.036f, 0.135f)
            val capHalfW = widthNorm * 0.5f

            val worldNormX = if (resolvedSide == 0) {
                TREE_CENTER_X
            } else {
                // Hug the tapered bark edge snugly so the mossy attachment seam sits flush on the trunk
                val minMouthClearOffset = taperedBarkHalfW.coerceAtLeast(0.016f) + capHalfW * 0.52f
                (TREE_CENTER_X + resolvedSide * minMouthClearOffset).coerceIn(0.18f, 0.82f)
            }

            val id = "mush_lv${level}_t${raw.tier}"
            val tierGrowth = (growthByTier[raw.tier] ?: clampedGrowth).coerceIn(0f, 1f)
            TreeMushroomPlatform(
                id = id,
                side = resolvedSide,
                worldNormX = worldNormX,
                worldNormY = resolvedY,
                widthNorm = widthNorm,
                tierIndex = raw.tier,
                bounceProgress = bounceById[id] ?: 0f,
                widthDp = raw.widthDp,
                growthProgress = tierGrowth,
            )
        }
    }

    /** Normalized screen-Y displacement of a mushroom cap top while its spring bounce is active. */
    fun mushroomBounceOffsetNormY(
        bounceProgress: Float,
        screenHeightPx: Float,
        density: Float,
    ): Float {
        if (bounceProgress <= 0f || bounceProgress >= 1f || screenHeightPx <= 1f) return 0f
        val offsetPx = MushroomBounceSpring.offsetYDpForProgress(bounceProgress) * density.coerceAtLeast(0.5f)
        return offsetPx / screenHeightPx
    }

    /**
     * Exact normalized perch anchor `(normX, normY)` for a woodpecker gripping either the left or right
     * bark edge of the Knowledge Tree at [level], keeping claws flush on the bark and strictly within
     * the bare woody trunk band below the canopy fork.
     */
    fun woodpeckerPerchAnchor(
        level: Int,
        isLeftSide: Boolean,
        slotIndex: Int = 1,
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
        cameraZoom: Float = specForLevel(level).stageZoom,
    ): Pair<Float, Float> {
        val spec = specForLevel(level)
        val aspect = viewportWidthOverHeight.coerceIn(0.45f, 2.60f)
        val visibleHeightFrac = spec.screenHeightFraction
        val sideSign = if (isLeftSide) -1f else 1f
        val barkHalfW = trunkBarkHalfWidthNorm(level, aspect, cameraZoom)
        val wpVisualHNorm = EntityWorldScaleConfig.computeDisplaySizeDp(
            baseWorldUnits = EntityWorldScaleConfig.WOODPECKER,
            cameraZoom = cameraZoom,
            screenHeightDp = EntityWorldScaleConfig.REFERENCE_SCREEN_HEIGHT_DP,
            depthScaleFactor = DepthLane.TREE_LEVEL.scaleFactor,
        ) / EntityWorldScaleConfig.REFERENCE_SCREEN_HEIGHT_DP
        // Claws sit ~17.5% of visualPx inward from sprite center toward the bark -> beak strikes cleanly into the bark!
        val clawOffsetNorm = (wpVisualHNorm * 0.175f) / aspect
        val x = (TREE_CENTER_X + sideSign * (barkHalfW + clawOffsetNorm)).coerceIn(0.24f, 0.76f)

        val slotFraction = when (kotlin.math.abs(slotIndex) % 3) {
            0 -> 0.24f
            1 -> 0.54f
            else -> 0.82f
        }
        val heightFrac = spec.trunkPerchMinHeightFrac +
            (spec.trunkPerchMaxHeightFrac - spec.trunkPerchMinHeightFrac) * slotFraction
        val y = (TREE_GROUND_Y - visibleHeightFrac * heightFrac)
            .safeCoerceIn(TREE_GROUND_Y - visibleHeightFrac * spec.trunkPerchMaxHeightFrac, TREE_GROUND_Y - 0.04f)
        return x to y
    }

    /**
     * Exact live-pixel horizontal anchor for a perched woodpecker (wild attacking trunk or tamed guardian)
     * so claws stay flush on the tree bark across any phone, foldable, or tablet aspect ratio.
     */
    fun computeWoodpeckerBarkAnchorXPx(
        screenWidthPx: Float,
        screenHeightPx: Float,
        treeLevel: Int,
        @Suppress("UNUSED_PARAMETER") cameraZoom: Float,
        isLeftSide: Boolean,
        visualSizePx: Float,
        heightFraction: Float = specForLevel(treeLevel).screenHeightFraction,
    ): Float {
        val spec = specForLevel(treeLevel)
        val visibleTreeHeightPx = screenHeightPx * heightFraction
        val barkHalfWPx = visibleTreeHeightPx * spec.trunkHalfWidthOverVisibleH
        val clawOffsetPx = visualSizePx * 0.175f
        val sideSign = if (isLeftSide) -1f else 1f
        return (screenWidthPx * TREE_CENTER_X + sideSign * (barkHalfWPx + clawOffsetPx))
            .safeCoerceIn(screenWidthPx * 0.16f, screenWidthPx * 0.84f)
    }

    fun woodpeckerAnchor(
        stage: TreeStage,
        level: Int = defaultLevelForStage(stage),
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> =
        woodpeckerPerchAnchor(level = level, isLeftSide = true, slotIndex = 1, viewportWidthOverHeight = viewportWidthOverHeight)

    fun owlAnchor(
        stage: TreeStage,
        level: Int = defaultLevelForStage(stage),
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> {
        val rx = canopyRadiusXNorm(stage, level, viewportWidthOverHeight)
        val crownY = crownYNorm(stage, level)
        val hFrac = treeHeightFraction(stage, level)
        return (TREE_CENTER_X - rx * 0.25f).coerceIn(0.40f, 0.60f) to (crownY - (hFrac * 0.06f).coerceIn(0.02f, 0.11f))
    }

    /**
     * Canopy perch anchor for the Tamed Squirrel head peeking out of the upper-right foliage
     * (allows negative worldNormY on Lv 8..16 tall canopies without clamping to >= 0.16f).
     */
    fun squirrelCanopyAnchor(
        stage: TreeStage,
        level: Int = defaultLevelForStage(stage),
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Pair<Float, Float> {
        val rx = canopyRadiusXNorm(stage, level, viewportWidthOverHeight)
        val ry = canopyRadiusYNorm(stage, level)
        val cy = canopyCenterYNorm(stage, level)
        return (TREE_CENTER_X + rx * 0.24f).coerceIn(0.52f, 0.74f) to (cy - ry * 0.26f).coerceAtMost(TREE_GROUND_Y - 0.12f)
    }

    fun caterpillarTrunkX(
        stage: TreeStage,
        rightSide: Boolean,
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val aspect = viewportWidthOverHeight.coerceIn(0.45f, 2.60f)
        val offset = (0.042f * scaleFactor(stage) / aspect).coerceIn(0.008f, 0.045f)
        return if (rightSide) TREE_CENTER_X + offset else TREE_CENTER_X - offset
    }

    /**
     * Normalized X along the Knowledge Tree trunk bark where the Tamed Squirrel clings and bounds
     * when climbing down from the canopy to the meadow and climbing back up with a number.
     */
    fun squirrelTrunkX(
        stage: TreeStage,
        rightSide: Boolean = true,
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val aspect = viewportWidthOverHeight.coerceIn(0.45f, 2.60f)
        val offset = (0.056f * scaleFactor(stage) / aspect).coerceIn(0.010f, 0.055f)
        return if (rightSide) TREE_CENTER_X + offset else TREE_CENTER_X - offset
    }

    fun caterpillarMinY(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float =
        (crownYNorm(stage, level) + 0.01f).coerceAtMost(TREE_GROUND_Y - 0.04f)

    fun caterpillarMaxY(stage: TreeStage, level: Int = defaultLevelForStage(stage)): Float =
        (TREE_GROUND_Y - 0.03f).coerceAtLeast(caterpillarMinY(stage, level) + 0.02f)

    fun treeTapBounds(
        stage: TreeStage,
        level: Int = defaultLevelForStage(stage),
        viewportWidthOverHeight: Float = DEFAULT_LANDSCAPE_ASPECT,
    ): TreeBounds {
        val aspect = viewportWidthOverHeight.coerceIn(0.45f, 2.60f)
        val hFrac = treeHeightFraction(stage, level)
        val halfW = (hFrac * 0.42f / aspect).coerceIn(0.065f, 0.36f)
        val topY = TREE_GROUND_Y - hFrac
        val bottomY = TREE_GROUND_Y - 0.02f
        return TreeBounds(
            left = TREE_CENTER_X - halfW,
            top = topY,
            width = halfW * 2f,
            height = (bottomY - topY).coerceAtLeast(0.10f),
        )
    }

    /**
     * Produces a 4x5 ColorMatrix array that transforms lush green foliage into withered brown-orange
     * ("nâu cam") and darkens the tree bark ("xạm màu đi") when `isTreeDead == true`, or applies
     * subtle leaf-health / night-time tinting when alive.
     */
    fun treeColorMatrixValues(
        isTreeDead: Boolean,
        healthRatio: Float,
        dayNightProgress: Float,
    ): FloatArray? {
        val nightDim = if (dayNightProgress > 0.35f) {
            1f - (dayNightProgress - 0.35f) * 0.35f
        } else {
            1f
        }

        if (isTreeDead) {
            // Desaturate foliage greens down to 18%, then tint strongly to dimmed burnt brown-orange
            val sat = 0.18f
            val invSat = 1f - sat
            val rw = 0.213f * invSat
            val gw = 0.715f * invSat
            val bw = 0.072f * invSat

            val rScale = 0.88f * nightDim
            val gScale = 0.44f * nightDim
            val bScale = 0.16f * nightDim

            return floatArrayOf(
                (rw + sat) * rScale, gw * rScale, bw * rScale, 0f, 6f * nightDim,
                rw * gScale, (gw + sat) * gScale, bw * gScale, 0f, -2f,
                rw * bScale, gw * bScale, (bw + sat) * bScale, 0f, -6f,
                0f, 0f, 0f, 1f, 0f,
            )
        }

        val clampedHealth = healthRatio.coerceIn(0f, 1f)
        val sat = 0.58f + clampedHealth * 0.42f
        val rScale = nightDim
        val gScale = (0.92f + 0.08f * clampedHealth) * nightDim
        val bScale = (0.78f + 0.22f * clampedHealth) * nightDim

        if (sat >= 0.99f && rScale >= 0.99f && gScale >= 0.99f && bScale >= 0.99f) {
            return null
        }

        val invSat = 1f - sat
        val rw = 0.213f * invSat
        val gw = 0.715f * invSat
        val bw = 0.072f * invSat

        return floatArrayOf(
            (rw + sat) * rScale, gw * rScale, bw * rScale, 0f, 0f,
            rw * gScale, (gw + sat) * gScale, bw * gScale, 0f, 0f,
            rw * bScale, gw * bScale, (bw + sat) * bScale, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /**
     * Maps the active (or lerping) camera zoom across the 2-View curve (`0.85f..1.80f`) to a smooth
     * monotonic visual scale factor for legacy callers.
     */
    fun creatureZoomScaleForCameraZoom(cameraZoom: Float): Float {
        val z = cameraZoom.coerceIn(0.85f, 1.80f)
        val t = (z - 0.85f) / (1.80f - 0.85f)
        return 0.72f + (1.28f - 0.72f) * t
    }

    /**
     * Returns true if a normalized screen tap point lies within an item's interactive priority
     * zone on the meadow so grass items (numbers, letters, seeds, reward bags) take strict input
     * priority over tapping the Knowledge Tree.
     */
    fun isPointNearAnyMeadowItem(
        tapNormX: Float,
        tapNormY: Float,
        itemPoints: List<Pair<Float, Float>>,
        radiusX: Float = 0.090f,
        radiusY: Float = 0.080f,
    ): Boolean {
        return itemPoints.any { (ix, iy) ->
            kotlin.math.abs(tapNormX - ix) <= radiusX && kotlin.math.abs(tapNormY - iy) <= radiusY
        }
    }

    /**
     * Produces a 4x5 ColorMatrix synced strictly to the hidden tree health bands (NO HP bar UI):
     * - `hiddenHealth <= 0f` or `isTreeDead`: Entire tree (trunk + canopy) turns dry grayish-brown
     *   ("màu xám nâu khô héo").
     * - `70f..100f`: Original lush green PNG unmodified (returns `null` during daytime).
     * - `35f..69.99f`: Upper canopy (`canopyWeight`) shifts gradually toward pale/light yellow.
     * - `1f..34.99f`: Canopy shifts strongly toward deep golden-yellow / withered brown ("vàng sậm / nâu úa").
     */
    fun treeHealthColorMatrixValues(
        hiddenHealth: Float,
        isTreeDead: Boolean,
        canopyWeight: Float,
        dayNightProgress: Float,
    ): FloatArray? {
        val nightDim = if (dayNightProgress > 0.35f) {
            1f - (dayNightProgress - 0.35f) * 0.35f
        } else {
            1f
        }

        if (isTreeDead || hiddenHealth <= 0f) {
            // Whole-tree dry grayish-brown ("xám nâu khô héo")
            val sat = 0.08f
            val invSat = 1f - sat
            val rw = 0.213f * invSat
            val gw = 0.715f * invSat
            val bw = 0.072f * invSat

            val rScale = 0.64f * nightDim
            val gScale = 0.53f * nightDim
            val bScale = 0.42f * nightDim

            return floatArrayOf(
                (rw + sat) * rScale, gw * rScale, bw * rScale, 0f, 4f * nightDim,
                rw * gScale, (gw + sat) * gScale, bw * gScale, 0f, 0f,
                rw * bScale, gw * bScale, (bw + sat) * bScale, 0f, -4f,
                0f, 0f, 0f, 1f, 0f,
            )
        }

        val hp = hiddenHealth.coerceIn(0f, 100f)
        val mask = canopyWeight.coerceIn(0f, 1f)

        // 70f..100f -> 100% original lush vibrant PNG (only nightDim applies after dusk)
        if (hp >= 70f || mask <= 0.01f) {
            if (nightDim >= 0.99f) return null
            return floatArrayOf(
                nightDim, 0f, 0f, 0f, 0f,
                0f, nightDim, 0f, 0f, 0f,
                0f, 0f, nightDim, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }

        if (hp >= 35f) {
            // 69f..35f: Light gradual yellowing of upper canopy ("ngả vàng nhạt dần")
            val mildT = ((70f - hp) / 35f).coerceIn(0f, 1f) * mask
            val gToR = 0.52f * mildT
            val rSelf = (1.0f + 0.12f * mildT) * nightDim
            val gSelf = (1.0f - 0.08f * mildT) * nightDim
            val bSelf = (1.0f - 0.42f * mildT) * nightDim
            val biasR = 10f * mildT * nightDim
            val biasG = 4f * mildT * nightDim
            return floatArrayOf(
                rSelf, gToR * nightDim, 0f, 0f, biasR,
                0.04f * mildT * nightDim, gSelf, 0f, 0f, biasG,
                0f, 0f, bSelf, 0f, -4f * mildT,
                0f, 0f, 0f, 1f, 0f,
            )
        }

        // 34f..1f: Deep dark yellow -> withered brown ("vàng sậm / nâu úa")
        val severeT = ((35f - hp) / 34f).coerceIn(0f, 1f)
        val effectiveMask = mask.coerceAtLeast(severeT * 0.28f)
        val gToR = (0.52f + 0.34f * severeT) * effectiveMask
        val rSelf = (1.12f - 0.24f * severeT * effectiveMask) * nightDim
        val gSelf = (0.92f - 0.38f * severeT * effectiveMask) * nightDim
        val bSelf = (0.58f - 0.34f * severeT * effectiveMask) * nightDim
        val biasR = (10f - 4f * severeT) * effectiveMask * nightDim
        val biasG = (4f - 8f * severeT) * effectiveMask * nightDim
        val biasB = (-4f - 6f * severeT) * effectiveMask

        return floatArrayOf(
            rSelf, gToR * nightDim, 0f, 0f, biasR,
            0.05f * effectiveMask * nightDim, gSelf, 0f, 0f, biasG,
            0f, 0f, bSelf, 0f, biasB,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /** Backwards-compatible wrapper accepting normalized vitality `0f..1f`. */
    fun canopyWiltColorMatrixValues(
        vitality: Float,
        canopyWeight: Float,
        dayNightProgress: Float,
    ): FloatArray? = treeHealthColorMatrixValues(
        hiddenHealth = vitality.coerceIn(0f, 1f) * 100f,
        isTreeDead = vitality <= 0f,
        canopyWeight = canopyWeight,
        dayNightProgress = dayNightProgress,
    )

    /**
     * ColorMatrix exclusively for the bare woody trunk layer (`tree_trunk_lv8..16`):
     * - NEVER applies foliage yellowing/wilting so bark stays clean, crisp, and natural even at low HP.
     * - Applies subtle Day/Night dimming and gentle Rain overcast lighting to stay harmonized with the sky.
     * - When `isTreeDead` is true, gently desaturates and dims the bark into dry weathered wood.
     */
    fun modularTrunkColorMatrixValues(
        isTreeDead: Boolean,
        dayNightProgress: Float,
        weatherProgress: Float,
    ): FloatArray? {
        val nightDim = if (dayNightProgress > 0.35f) {
            1f - (dayNightProgress - 0.35f) * 0.35f
        } else {
            1f
        }
        val rainMood = weatherProgress.coerceIn(0f, 1f)
        val rEnv = nightDim * (1f - 0.09f * rainMood)
        val gEnv = nightDim * (1f - 0.06f * rainMood)
        val bEnv = nightDim * (1f + 0.02f * rainMood)

        if (isTreeDead) {
            val sat = 0.28f
            val invSat = 1f - sat
            val rw = 0.213f * invSat
            val gw = 0.715f * invSat
            val bw = 0.072f * invSat
            val rScale = 0.76f * rEnv
            val gScale = 0.72f * gEnv
            val bScale = 0.68f * bEnv
            return floatArrayOf(
                (rw + sat) * rScale, gw * rScale, bw * rScale, 0f, 0f,
                rw * gScale, (gw + sat) * gScale, bw * gScale, 0f, 0f,
                rw * bScale, gw * bScale, (bw + sat) * bScale, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }

        if (rEnv >= 0.992f && gEnv >= 0.992f && kotlin.math.abs(bEnv - 1f) <= 0.008f) {
            return null
        }

        return floatArrayOf(
            rEnv, 0f, 0f, 0f, 0f,
            0f, gEnv, 0f, 0f, 0f,
            0f, 0f, bEnv, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    /**
     * ColorMatrix exclusively for modular canopy foliage layers (Lv 8–16):
     * - Receives 100% independent foliage health color shift (`100..70` lush green -> `69..35` light yellow ->
     *   `34..1` deep golden-brown -> `0`/dead dry gray-brown).
     * - Applies Day/Night dimming, Rain overcast cooling, and [depthBrightness] (`~0.78f` for Back Layer
     *   behind branches, `1.0f` for Front Layer) for natural 3D volume.
     */
    fun modularCanopyColorMatrixValues(
        hiddenHealth: Float,
        isTreeDead: Boolean,
        dayNightProgress: Float,
        weatherProgress: Float,
        depthBrightness: Float = 1f,
    ): FloatArray? {
        val base = treeHealthColorMatrixValues(
            hiddenHealth = hiddenHealth,
            isTreeDead = isTreeDead,
            canopyWeight = 1f,
            dayNightProgress = dayNightProgress,
        )
        val rainMood = weatherProgress.coerceIn(0f, 1f)
        val depth = depthBrightness.coerceIn(0.45f, 1.15f)
        val rMul = depth * (1f - 0.11f * rainMood)
        val gMul = depth * (1f - 0.06f * rainMood)
        val bMul = depth * (1f + 0.03f * rainMood)

        if (base == null) {
            if (kotlin.math.abs(rMul - 1f) <= 0.008f &&
                kotlin.math.abs(gMul - 1f) <= 0.008f &&
                kotlin.math.abs(bMul - 1f) <= 0.008f
            ) {
                return null
            }
            return floatArrayOf(
                rMul, 0f, 0f, 0f, 0f,
                0f, gMul, 0f, 0f, 0f,
                0f, 0f, bMul, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }

        // Scale the 3 RGB rows (including bias terms) by rain & back-layer depth brightness
        return floatArrayOf(
            base[0] * rMul, base[1] * rMul, base[2] * rMul, base[3], base[4] * rMul,
            base[5] * gMul, base[6] * gMul, base[7] * gMul, base[8], base[9] * gMul,
            base[10] * bMul, base[11] * bMul, base[12] * bMul, base[13], base[14] * bMul,
            base[15], base[16], base[17], base[18], base[19],
        )
    }

    /**
     * V2-A continuous growth & vitality profile for Lv 8–16 climbing, draped swag (`Dây Võng 2 Đầu`),
     * and hanging (`Dây Rủ 1 Đầu`) vines driven smoothly by `vineGrowthProgress` (`0f..1f`):
     * - `0.10..0.35`: Vine sprouts from soil outside root edge and climbs the lower half of the trunk with sparse young leaves.
     * - `0.35..0.65`: Climbs completely into the Layer 5 canopy fork and grows the first `1–2` Draped Swag Vines.
     * - `0.65..1.00`: Full `2–3` Draped Swag Vines + `2–3` Single-End Hanging Vines (`Lv 11–16`) + dainty pastel blossoms when `health >= 0.75f` or `isRaining`.
     */
    data class TreeVineGrowthSpec(
        val isActive: Boolean,
        val growthProgress: Float,
        val levelMaturity: Float,
        val trunkClimbFraction: Float,
        val swagVineCount: Int,
        val swagGrowthProgress: Float,
        val hangingVineCount: Int,
        val hangingLengthProgress: Float,
        val leafDensityScale: Float,
        val leafSizeScale: Float,
        val flowerBloomFactor: Float,
        val leafDroopRad: Float,
    )

    fun computeTreeVineGrowthSpec(
        treeLevel: Int,
        vineGrowthProgress: Float,
        isVinePlanted: Boolean,
        health01: Float,
        isRaining: Boolean,
        isTreeDead: Boolean,
        isHiddenForRebirth: Boolean,
    ): TreeVineGrowthSpec {
        val g = vineGrowthProgress.coerceIn(0f, 1f)
        if (!isVinePlanted || isTreeDead || isHiddenForRebirth || treeLevel < TWO_VIEW_MIN_LEVEL || g <= 0.01f) {
            return TreeVineGrowthSpec(
                isActive = false,
                growthProgress = 0f,
                levelMaturity = 0f,
                trunkClimbFraction = 0f,
                swagVineCount = 0,
                swagGrowthProgress = 0f,
                hangingVineCount = 0,
                hangingLengthProgress = 0f,
                leafDensityScale = 0f,
                leafSizeScale = 0f,
                flowerBloomFactor = 0f,
                leafDroopRad = 0f,
            )
        }

        val clampedLevel = treeLevel.coerceIn(TWO_VIEW_MIN_LEVEL, MAX_TREE_LEVEL)
        val hp = health01.coerceIn(0f, 1f)
        val levelMaturity = ((clampedLevel - TWO_VIEW_MIN_LEVEL).toFloat() / (MAX_TREE_LEVEL - TWO_VIEW_MIN_LEVEL).toFloat()).coerceIn(0f, 1f)

        val lushBoost = when {
            isRaining -> 1.12f
            hp >= 0.75f -> 1.0f + ((hp - 0.75f) / 0.25f) * 0.12f
            else -> 0.86f + hp * 0.18f
        }

        // Smooth 3-phase trunk climb:
        // 0.01..0.10: emerges at root edge (0..0.10)
        // 0.10..0.35: climbs lower half of trunk (0.10..0.52)
        // 0.35..0.65: wraps upper trunk & tucks deeply inside Layer 5 front canopy (0.52..1.00)
        val trunkClimbFraction = when {
            g < 0.10f -> (g / 0.10f) * 0.10f
            g < 0.35f -> 0.10f + ((g - 0.10f) / 0.25f) * 0.42f
            g < 0.65f -> 0.52f + ((g - 0.35f) / 0.30f) * 0.48f
            else -> 1.00f
        }.coerceIn(0f, 1f)

        // Draped 2-end Swag Vines:
        // 0.35..0.65 -> grows 1..2 swags; 0.65..1.00 -> grows full 2..3 swags (scales with treeLevel 8..16)
        val maxSwagsForLevel = if (clampedLevel >= 11) 3 else 2
        val swagGrowthProgress = ((g - 0.35f) / 0.65f).coerceIn(0f, 1f)
        val swagVineCount = when {
            g < 0.36f -> 0
            g < 0.52f -> 1
            g < 0.68f -> 2.coerceAtMost(maxSwagsForLevel)
            else -> maxSwagsForLevel
        }

        // Single-end Hanging Vines (Lv 11–16 only, when vineGrowthProgress >= 0.65f): 2–3 vines
        val hangingLengthProgress = if (clampedLevel >= 11) {
            ((g - 0.65f) / 0.35f).coerceIn(0f, 1f)
        } else {
            0f
        }
        val hangingVineCount = when {
            clampedLevel < 11 || g < 0.65f -> 0
            clampedLevel <= 12 -> 2
            else -> 3
        }

        // Sparse young leaves below 0.35, progressively fuller toward 1.00
        val leafDensityScale = (0.48f + g * 0.52f + levelMaturity * 0.16f) * (0.94f + 0.06f * lushBoost)
        val leafSizeScale = (0.72f + g * 0.24f + levelMaturity * 0.14f) * lushBoost

        // Tiny pastel flowers bloom at 0.65..1.00 when tree is healthy (health >= 0.75f) or raining
        val growthFlowerReady = ((g - 0.65f) / 0.35f).coerceIn(0f, 1f)
        val ecoFlowerGate = when {
            isRaining && hp >= 0.35f -> 1.08f
            hp >= 0.75f -> 0.72f + ((hp - 0.75f) / 0.25f) * 0.38f
            else -> 0f
        }
        val flowerBloomFactor = (growthFlowerReady * ecoFlowerGate).coerceIn(0f, 1.12f)

        val leafDroopRad = if (hp < 0.45f) {
            ((0.45f - hp) / 0.45f).coerceIn(0f, 1f) * 0.30f
        } else {
            0f
        }

        return TreeVineGrowthSpec(
            isActive = true,
            growthProgress = g,
            levelMaturity = levelMaturity,
            trunkClimbFraction = trunkClimbFraction,
            swagVineCount = swagVineCount,
            swagGrowthProgress = swagGrowthProgress,
            hangingVineCount = hangingVineCount,
            hangingLengthProgress = hangingLengthProgress,
            leafDensityScale = leafDensityScale,
            leafSizeScale = leafSizeScale,
            flowerBloomFactor = flowerBloomFactor,
            leafDroopRad = leafDroopRad,
        )
    }

    /**
     * Per-level realistic woody bark half-width taper factor (`hFracFromGround = 0f` at soil roots
     * up to `0.85f` at the upper branch fork) so climbing vines hug the actual `tree_trunk_lv8..16`
     * root flare and slender upper trunk without ever piercing the wood or floating away.
     */
    fun trunkVineWidthTaperFactor(level: Int, hFracFromGround: Float): Float {
        val h = hFracFromGround.coerceIn(0f, 1f)
        val rootFlarePeak = when {
            level >= 15 -> 1.38f
            level >= 12 -> 1.28f
            else -> 1.20f
        }
        return when {
            h < 0.18f -> {
                val t = h / 0.18f
                // Smooth convex root flare tapering down into the lower cylindrical trunk
                val ease = t * (2f - t)
                rootFlarePeak + (0.98f - rootFlarePeak) * ease
            }
            h < 0.56f -> {
                val t = (h - 0.18f) / 0.38f
                0.98f - 0.14f * t
            }
            else -> {
                val t = ((h - 0.56f) / 0.44f).coerceIn(0f, 1f)
                0.84f - 0.12f * t
            }
        }
    }
}





