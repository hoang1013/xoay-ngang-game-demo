package com.example.model.stream

import com.example.R
import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamLilyPad
import com.example.model.scenes.StreamMeadowGeometry

const val LILY_PAD_VARIANT_COUNT: Int = 5

/**
 * Resolved physical dimensions & visual variant for a floating lily pad in `WorldScene.STREAM_OF_KNOWLEDGE`.
 */
data class LilyPadDisplayMetrics(
    val widthPx: Float,
    val heightPx: Float,
    val radiusXPx: Float,
    val radiusYPx: Float,
    val variantIndex: Int,
    val flipHorizontal: Boolean,
)

/**
 * Pure-Kotlin catalog & responsive dp-scaled sizing helper for the 5 Duolingo-style lily pad
 * variants in `WorldScene.STREAM_OF_KNOWLEDGE`.
 *
 * Replaces raw density-unaware pixel radii (`11..30px`) with landscape dp-scaled pads (`~44..92dp`)
 * safely bounded inside the stream water channel via [safeCoerceIn] so frogs have a generous,
 * charming landing surface across all phone/tablet densities.
 */
object StreamLilyPadCatalog {
    val variantDrawableResIds: List<Int> = listOf(
        R.drawable.lily_pad_variant_1,
        R.drawable.lily_pad_variant_2,
        R.drawable.lily_pad_variant_3,
        R.drawable.lily_pad_variant_4,
        R.drawable.lily_pad_variant_5,
    )

    // Non-flowering pads cycle across the 3 pure-leaf variants (0 = round, 1 = wavy + dew, 3 = twin pads)
    private val leafOnlyVariantCycle = listOf(0, 1, 3)

    fun drawableResIdForVariant(variantIndex: Int): Int {
        val count = variantDrawableResIds.size
        val normalized = (((variantIndex % count) + count) % count).safeCoerceIn(0, count - 1)
        return variantDrawableResIds[normalized]
    }

    /**
     * Maps each stream [padId] and [hasLotusFlower] flag onto one of the 5 lily pad shapes so that
     * the 10 stream pads display all 5 distinct shapes evenly:
     * - Pads with lotus (`hasLotusFlower == true`): alternate between Variant 3 (blooming lotus, idx 2)
     *   and Variant 5 (pink lotus bud, idx 4).
     * - Leaf-only pads (`hasLotusFlower == false`): cycle cleanly through Variants 1, 2, 4 (idx 0, 1, 3).
     */
    fun resolveVariantIndex(padId: Int, hasLotusFlower: Boolean): Int {
        val safeId = when {
            padId == Int.MIN_VALUE -> 0
            padId >= 0 -> padId
            else -> -padId
        }
        return if (hasLotusFlower) {
            if ((safeId / 3) % 2 == 0) 2 else 4
        } else {
            // Subtract every 3rd ID reserved for lotus pads so leaf-only pads cycle evenly over all 3 shapes
            val leafOrdinal = safeId - (safeId / 3)
            val idx = (leafOrdinal % leafOnlyVariantCycle.size).safeCoerceIn(0, leafOnlyVariantCycle.size - 1)
            leafOnlyVariantCycle[idx]
        }
    }

    /**
     * Computes responsive landscape dp-scaled size & variant metrics for [pad], bounded safely
     * within the stream water channel using [safeCoerceIn].
     */
    const val FAR_TO_NEAR_SCALE_RATIO: Float = 1f / 6f
    const val NEAR_MAX_RADIUS_DP: Float = 48f
    const val FAR_MIN_RADIUS_DP: Float = NEAR_MAX_RADIUS_DP * FAR_TO_NEAR_SCALE_RATIO

    fun computeDisplayMetrics(
        pad: StreamLilyPad,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        density: Float,
        waterWidthNorm: Float,
        minPadNormY: Float = 0.275f,
        maxPadNormY: Float = 0.850f,
    ): LilyPadDisplayMetrics {
        val safeDensity = if (density.isFinite()) density.safeCoerceIn(0.75f, 5f) else 2.5f
        val safeViewW = if (viewportWidthPx.isFinite()) viewportWidthPx.safeCoerceIn(1f, 8192f) else 1280f
        val safeViewH = if (viewportHeightPx.isFinite()) viewportHeightPx.safeCoerceIn(1f, 8192f) else 720f
        val safeWaterW = if (waterWidthNorm.isFinite()) waterWidthNorm.safeCoerceIn(0.05f, 1.0f) else 0.30f

        val heightScale = (safeViewH / (420f * safeDensity)).safeCoerceIn(0.76f, 1.08f)

        val safeMinY = if (minPadNormY.isFinite()) minPadNormY.safeCoerceIn(0f, 0.95f) else 0.275f
        val safeMaxY = if (maxPadNormY.isFinite()) maxPadNormY.safeCoerceIn(safeMinY + 0.05f, 1f) else 0.850f
        val ySpan = (safeMaxY - safeMinY).coerceAtLeast(0.05f)
        val padT = if (pad.normY.isFinite()) {
            ((pad.normY - safeMinY) / ySpan).safeCoerceIn(0f, 1f)
        } else {
            StreamMeadowGeometry.streamProgressT(pad.normY).safeCoerceIn(0f, 1f)
        }

        // Exact 1/6 far-to-near linear perspective ratio so upstream pads sit gracefully in the distance
        // while foreground pads remain generous landing islands for jumping frogs.
        val perspectiveScale = (FAR_TO_NEAR_SCALE_RATIO + padT * (1f - FAR_TO_NEAR_SCALE_RATIO))
            .safeCoerceIn(FAR_TO_NEAR_SCALE_RATIO, 1f)

        val minFloorPx = 2.5f * safeDensity
        val minNearFloorPx = 18f * safeDensity
        val baseNearRadiusPx = (NEAR_MAX_RADIUS_DP * heightScale * safeDensity)
            .safeCoerceIn(minNearFloorPx, 72f * safeDensity)
        val maxChannelRadiusPx = (safeWaterW * safeViewW * 0.36f).safeCoerceIn(minFloorPx, 72f * safeDensity)
        val radiusXPx = (baseNearRadiusPx * perspectiveScale).safeCoerceIn(minFloorPx, maxChannelRadiusPx)
        val widthPx = radiusXPx * 2f
        val heightPx = widthPx * 0.68f

        return LilyPadDisplayMetrics(
            widthPx = widthPx,
            heightPx = heightPx,
            radiusXPx = radiusXPx,
            radiusYPx = heightPx * 0.5f,
            variantIndex = resolveVariantIndex(pad.id, pad.hasLotusFlower),
            flipHorizontal = (pad.id % 2 == 1),
        )
    }
}
