package com.example.model.insect

import com.example.R
import com.example.model.SpeciesId
import com.example.model.TreeNestKind
import com.example.model.safeCoerceIn
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Immutable spritesheet specification for an insect species rendered via `res/drawable-nodpi/`.
 */
data class InsectSpriteSheetSpec(
    val species: SpeciesId,
    val drawableResId: Int,
    val columns: Int = 2,
    val rows: Int = 2,
    val totalFrames: Int = 4,
    val flightStartFrame: Int = 0,
    val flightEndFrame: Int = totalFrames - 1,
    val perchedFrameIndex: Int? = null,
    val cycleDurationMs: Int = 340,
    val pingPong: Boolean = true,
    val contentFillRatio: Float = 0.94f,
    val enableFlightBob: Boolean = true,
    val lanternAnchorNormX: Float? = null,
    val lanternAnchorNormY: Float? = null,
)

/** Pixel-exact source rectangle inside a uniform grid spritesheet. */
data class InsectFrameSourceRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

/** Pixel-exact centered destination rectangle preserving cell aspect ratio. */
data class InsectDstRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

/**
 * Central catalog mapping insect [SpeciesId]s to their Nano Banana spritesheets in `res/drawable-nodpi/`.
 * Adding future batches (Đợt 2/3/4) only requires registering entries here—zero bloat in
 * `WorldViewModel.kt` or `KnowledgeWorldScreen.kt`.
 */
object InsectSpriteCatalog {
    private val specs: Map<SpeciesId, InsectSpriteSheetSpec> = mapOf(
        SpeciesId.BUTTERFLY to InsectSpriteSheetSpec(
            species = SpeciesId.BUTTERFLY,
            drawableResId = R.drawable.insect_butterfly_sheet,
            columns = 2,
            rows = 2,
            totalFrames = 4,
            flightStartFrame = 0,
            flightEndFrame = 3,
            perchedFrameIndex = null,
            cycleDurationMs = 360,
            pingPong = true,
            contentFillRatio = 0.96f,
        ),
        SpeciesId.LADYBUG to InsectSpriteSheetSpec(
            species = SpeciesId.LADYBUG,
            drawableResId = R.drawable.insect_ladybug_sheet,
            columns = 2,
            rows = 2,
            totalFrames = 4,
            flightStartFrame = 1,
            flightEndFrame = 3,
            perchedFrameIndex = 0,
            cycleDurationMs = 200,
            pingPong = true,
            contentFillRatio = 0.94f,
        ),
        SpeciesId.HONEY_BEE to InsectSpriteSheetSpec(
            species = SpeciesId.HONEY_BEE,
            drawableResId = R.drawable.insect_honey_bee_sheet,
            columns = 2,
            rows = 2,
            totalFrames = 4,
            flightStartFrame = 0,
            flightEndFrame = 3,
            perchedFrameIndex = 3,
            cycleDurationMs = 170,
            pingPong = true,
            contentFillRatio = 0.94f,
        ),
        SpeciesId.FIREFLY to InsectSpriteSheetSpec(
            species = SpeciesId.FIREFLY,
            drawableResId = R.drawable.insect_firefly_sheet,
            columns = 2,
            rows = 2,
            totalFrames = 4,
            flightStartFrame = 0,
            flightEndFrame = 3,
            perchedFrameIndex = 3,
            cycleDurationMs = 240,
            pingPong = true,
            contentFillRatio = 0.94f,
            lanternAnchorNormX = 0.776f,
            lanternAnchorNormY = 0.790f,
        ),
        SpeciesId.DRAGONFLY to InsectSpriteSheetSpec(
            species = SpeciesId.DRAGONFLY,
            drawableResId = R.drawable.insect_dragonfly_sheet,
            columns = 2,
            rows = 2,
            totalFrames = 4,
            flightStartFrame = 0,
            flightEndFrame = 2,
            perchedFrameIndex = 0,
            cycleDurationMs = 160,
            pingPong = true,
            contentFillRatio = 0.96f,
        ),
        SpeciesId.CATERPILLAR to InsectSpriteSheetSpec(
            species = SpeciesId.CATERPILLAR,
            drawableResId = R.drawable.insect_caterpillar_sheet,
            columns = 2,
            rows = 2,
            totalFrames = 4,
            flightStartFrame = 0,
            flightEndFrame = 3,
            perchedFrameIndex = 0,
            cycleDurationMs = 760,
            pingPong = false,
            contentFillRatio = 0.96f,
            enableFlightBob = false,
        ),
    )

    val cocoonDrawableResId: Int = R.drawable.insect_cocoon_duolingo

    /**
     * Resolves Duolingo-style drawable resource for [TreeNestKind] (returns `null` for nests still
     * using Canvas vector fallback while awaiting Nano Banana quota).
     */
    fun nestDrawableResId(kind: TreeNestKind, level: Int = 1): Int? {
        val safeTier = level.safeCoerceIn(1, 3)
        return when (kind) {
            TreeNestKind.BUTTERFLY_EGGS -> R.drawable.nest_butterfly_eggs_duolingo
            TreeNestKind.ANT_NEST -> null
            TreeNestKind.BEEHIVE -> if (safeTier in 1..3) null else null
        }
    }

    fun specFor(species: SpeciesId): InsectSpriteSheetSpec? = specs[species]

    fun supportedSpecies(): Set<SpeciesId> = specs.keys
}

/**
 * Pure-Kotlin spritesheet frame slicer & playback helper for insects.
 * Uses [safeCoerceIn] for every frame index, coordinate, and scale clamp so out-of-range,
 * inverted, or non-finite inputs never throw or bleed across cell borders.
 */
object InsectCanvasController {

    /**
     * Resolves the active frame index for [spec] given animation [phase], [isPerched], and [animate]:
     * - When perched (or static) and [InsectSpriteSheetSpec.perchedFrameIndex] is defined (e.g. Ladybug
     *   perched on tree with closed red shells & tucked inner wings), returns that exact frame safely.
     * - While flying, cycles strictly within `[flightStartFrame..flightEndFrame]` using [safeCoerceIn].
     */
    fun resolveFrameIndex(
        spec: InsectSpriteSheetSpec,
        phase: Float,
        isPerched: Boolean = false,
        animate: Boolean = true,
    ): Int {
        val safeTotal = spec.totalFrames.safeCoerceIn(1, 64)
        val maxIdx = (safeTotal - 1).safeCoerceIn(0, 63)
        if ((isPerched || !animate) && spec.perchedFrameIndex != null) {
            return spec.perchedFrameIndex.safeCoerceIn(0, maxIdx)
        }
        val rawStart = spec.flightStartFrame.safeCoerceIn(0, maxIdx)
        val rawEnd = spec.flightEndFrame.safeCoerceIn(0, maxIdx)
        val start = minOf(rawStart, rawEnd)
        val end = maxOf(rawStart, rawEnd)
        if (!animate || start >= end) {
            return start
        }
        val spanCount = (end - start + 1).safeCoerceIn(1, safeTotal)
        val relIdx = frameIndexFromPhase(phase = phase, totalFrames = spanCount, pingPong = spec.pingPong)
        return (start + relIdx).safeCoerceIn(start, end)
    }

    /**
     * Maps normalized animation phase (`0f..1f`) to a safe frame index in `0 until totalFrames`.
     * When [pingPong] is true, `0f -> 0.5f -> 1f` smoothly sweeps `0 -> (N-1) -> 0` with zero snap.
     */
    fun frameIndexFromPhase(
        phase: Float,
        totalFrames: Int,
        pingPong: Boolean = true,
    ): Int {
        val safeTotal = totalFrames.safeCoerceIn(1, 64)
        if (safeTotal <= 1) return 0
        val p = phase.safeCoerceIn(0f, 1f)
        if (!pingPong) {
            val raw = floor(p * safeTotal.toFloat()).toInt()
            return raw.safeCoerceIn(0, safeTotal - 1)
        }
        // Triangle wave 0 -> 1 -> 0 mapped onto 0..(safeTotal - 1)
        val tri = if (p <= 0.5f) p * 2f else (1f - p) * 2f
        val idx = (tri * (safeTotal - 1).toFloat()).roundToInt()
        return idx.safeCoerceIn(0, safeTotal - 1)
    }

    /**
     * Computes deterministic frame index from elapsed time (`elapsedSec`) and `fps`.
     * Safe against negative, NaN, or infinite elapsed time or fps.
     */
    fun frameIndexAtTime(
        elapsedSec: Float,
        fps: Float,
        totalFrames: Int,
        pingPong: Boolean = true,
    ): Int {
        val safeTotal = totalFrames.safeCoerceIn(1, 64)
        if (safeTotal <= 1) return 0
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec > 0f) elapsedSec else 0f
        val safeFps = if (fps.isFinite()) fps.safeCoerceIn(0.5f, 60f) else 8f
        val step = floor((safeElapsed * safeFps).toDouble()).toLong().coerceAtLeast(0L)
        if (!pingPong) {
            return (step % safeTotal.toLong()).toInt().safeCoerceIn(0, safeTotal - 1)
        }
        val period = (safeTotal - 1) * 2
        val pos = (step % period.toLong()).toInt().safeCoerceIn(0, period - 1)
        val mirrored = if (pos < safeTotal) pos else period - pos
        return mirrored.safeCoerceIn(0, safeTotal - 1)
    }

    /**
     * Slices pixel-exact source cell `(x, y, width, height)` for [frameIndex] inside a
     * `[columns] x [rows]` uniform spritesheet, clamping safely with [safeCoerceIn].
     */
    fun computeFrameSourceRect(
        frameIndex: Int,
        sheetWidthPx: Int,
        sheetHeightPx: Int,
        columns: Int,
        rows: Int,
    ): InsectFrameSourceRect {
        val safeCols = columns.safeCoerceIn(1, 16)
        val safeRows = rows.safeCoerceIn(1, 16)
        val safeW = sheetWidthPx.safeCoerceIn(1, 16384)
        val safeH = sheetHeightPx.safeCoerceIn(1, 16384)
        val maxFrame = (safeCols * safeRows - 1).safeCoerceIn(0, 255)
        val clampedFrame = frameIndex.safeCoerceIn(0, maxFrame)

        val col = clampedFrame % safeCols
        val row = clampedFrame / safeCols
        val cellW = (safeW / safeCols).safeCoerceIn(1, safeW)
        val cellH = (safeH / safeRows).safeCoerceIn(1, safeH)
        val x = (col * cellW).safeCoerceIn(0, (safeW - cellW).safeCoerceIn(0, safeW))
        val y = (row * cellH).safeCoerceIn(0, (safeH - cellH).safeCoerceIn(0, safeH))
        return InsectFrameSourceRect(x = x, y = y, width = cellW, height = cellH)
    }

    /**
     * Computes a centered destination rect inside `[canvasWidthPx] x [canvasHeightPx]` preserving
     * exact cell aspect ratio and guarding degenerate/NaN sizes with [safeCoerceIn].
     */
    fun computeCenteredDstRect(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        cellWidthPx: Int,
        cellHeightPx: Int,
        fillRatio: Float = 0.94f,
    ): InsectDstRect {
        val cw = if (canvasWidthPx.isFinite()) canvasWidthPx.safeCoerceIn(1f, 8192f) else 1f
        val ch = if (canvasHeightPx.isFinite()) canvasHeightPx.safeCoerceIn(1f, 8192f) else 1f
        val sw = cellWidthPx.safeCoerceIn(1, 8192).toFloat()
        val sh = cellHeightPx.safeCoerceIn(1, 8192).toFloat()
        val safeFill = fillRatio.safeCoerceIn(0.25f, 1.0f)

        val scale = min((cw * safeFill) / sw, (ch * safeFill) / sh)
        val dstW = (sw * scale).roundToInt().safeCoerceIn(1, cw.roundToInt().safeCoerceIn(1, 8192))
        val dstH = (sh * scale).roundToInt().safeCoerceIn(1, ch.roundToInt().safeCoerceIn(1, 8192))
        val dstX = ((cw - dstW) * 0.5f).roundToInt()
        val dstY = ((ch - dstH) * 0.5f).roundToInt()
        return InsectDstRect(x = dstX, y = dstY, width = dstW, height = dstH)
    }

    /**
     * Computes the local pixel offset `(dx, dy)` from the center of a square `[boxSizePx]` sprite
     * to a normalized cell anchor `(anchorNormX, anchorNormY)` in `0f..1f`, taking [fillRatio]
     * and horizontal mirroring ([flipHorizontal]) into account. Safe against NaN/Infinity/negative sizes.
     */
    fun computeAnchorLocalOffsetPx(
        boxSizePx: Float,
        anchorNormX: Float,
        anchorNormY: Float,
        fillRatio: Float = 0.94f,
        flipHorizontal: Boolean = false,
    ): Pair<Float, Float> {
        val safeBox = if (boxSizePx.isFinite()) boxSizePx.safeCoerceIn(0f, 8192f) else 0f
        val safeFill = fillRatio.safeCoerceIn(0.25f, 1.0f)
        val safeNormX = anchorNormX.safeCoerceIn(0f, 1f)
        val safeNormY = anchorNormY.safeCoerceIn(0f, 1f)
        val contentPx = safeBox * safeFill
        val rawDx = (safeNormX - 0.5f) * contentPx
        val dx = if (flipHorizontal) -rawDx else rawDx
        val dy = (safeNormY - 0.5f) * contentPx
        return dx to dy
    }
}
