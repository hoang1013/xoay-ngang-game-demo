package com.example.model.scenes

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Rect
import com.example.R
import com.example.model.TreeGeometryHelper
import com.example.model.safeCoerceIn
import com.example.model.stream.RawStreamMaskGrid
import com.example.model.stream.StreamBankGeometry
import com.example.model.stream.StreamBankProfileCatalog
import com.example.model.stream.StreamBankSide
import com.example.model.stream.StreamImageBounds
import com.example.model.stream.StreamLilyPadPlacer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.random.Random

/** Shared horizon Y for STREAM_OF_KNOWLEDGE synced 1:1 across ThreeZoneGroundLayer, EnvironmentCanvas, and StreamBitmapTerrainMask. */
const val STREAM_SCENE_HORIZON_Y: Float = 0.22f

/**
 * Shared floating lily pad coordinates inside the river of Suối Nguồn Tri Thức.
 */
data class StreamLilyPad(
    val id: Int,
    val normY: Float,
    val relRiverOffset: Float,
    val baseRadiusPx: Float,
    val hasLotusFlower: Boolean = false,
    val fixedNormX: Float? = null,
    val maskU: Float? = null,
    val maskV: Float? = null,
) {
    fun centerNormX(): Float {
        if (fixedNormX != null) return fixedNormX.safeCoerceIn(0f, 1f)
        if (StreamBitmapTerrainMask.isInitialized) {
            val snapped = StreamBitmapTerrainMask.nearestSafeWater(
                normX = StreamMeadowGeometry.riverCenterAt(normY),
                normY = normY,
            )
            if (snapped != null) return snapped.first
        }
        val (lB, rB) = StreamMeadowGeometry.riverBoundsAt(normY)
        val center = (lB + rB) * 0.5f
        val channelWidth = (rB - lB).coerceAtLeast(0f)
        val raw = center + relRiverOffset * channelWidth
        val adaptiveInset = minOf(0.045f, channelWidth * 0.16f)
        return StreamBankGeometry.safeWaterClampedX(raw, lB, rB, insetMargin = adaptiveInset)
    }
}

/**
 * Natural riverside rock placed near either the left or right shoreline of Suối Nguồn Tri Thức.
 * Rendered as a layered procedural stone placeholder until dedicated stone PNG assets are added.
 */
data class StreamBankRock(
    val id: Int,
    val normY: Float,
    val onLeftBank: Boolean,
    val bankOffsetNorm: Float,
    val radiusScale: Float,
    val variant: Int = 0,
) {
    fun centerNormX(): Float {
        val (lB, rB) = StreamMeadowGeometry.riverBoundsAt(normY)
        return if (onLeftBank) {
            (lB - bankOffsetNorm).safeCoerceIn(0.03f, 0.94f)
        } else {
            (rB + bankOffsetNorm).safeCoerceIn(0.06f, 0.97f)
        }
    }
}

/**
 * Pixel-accurate 160x80 manual terrain mask decoded once from `R.drawable.stream_manual_mask`
 * and cross-checked against `R.drawable.bg_ground_stream_left` alpha so aspect-ratio drift
 * can never classify open water as grass, queried through the live settled [streamImageBoundsNorm]:
 * - `RAW_GRASS`: green mask pixels (`alpha > 200 && G > 185 && R < 115 && B < 95`) where background is opaque.
 * - `SAFE_GRASS`: `RAW_GRASS` eroded by `(rx = 5, ry = 4)` with sky-horizon (`v < 0.16f`,
 *   `screenNormY < 0.36f`), bottom home bar (`screenNormY > 0.81f`), and HUD corner exclusions.
 * - `SAFE_WATER`: contiguous transparent water channel eroded by `(rx = 5, ry = 4)`.
 */
object StreamBitmapTerrainMask {
    const val GRID_W: Int = StreamBankGeometry.DEFAULT_GRID_W
    const val GRID_H: Int = StreamBankGeometry.DEFAULT_GRID_H
    private const val GRASS_ERODE_RX: Int = StreamBankGeometry.DEFAULT_GRASS_ERODE_RX
    private const val GRASS_ERODE_RY: Int = StreamBankGeometry.DEFAULT_GRASS_ERODE_RY
    private const val WATER_ERODE_RX: Int = StreamBankGeometry.DEFAULT_WATER_ERODE_RX
    private const val WATER_ERODE_RY: Int = StreamBankGeometry.DEFAULT_WATER_ERODE_RY

    private const val BANK_NONE: Byte = StreamBankGeometry.BANK_NONE
    private const val BANK_LEFT: Byte = StreamBankGeometry.BANK_LEFT
    private const val BANK_RIGHT: Byte = StreamBankGeometry.BANK_RIGHT

    data class GridPoint(
        val gx: Int,
        val gy: Int,
        val u: Float,
        val v: Float,
        val normX: Float,
        val normY: Float,
        val onLeftBank: Boolean,
    )

    private data class ProjectedMask(
        val bounds: Rect,
        val safeLeftGrass: List<GridPoint>,
        val safeRightGrass: List<GridPoint>,
        val safeAllGrass: List<GridPoint>,
        val safeWater: List<GridPoint>,
        val lilyPads: List<StreamLilyPad>,
    )

    @Volatile
    private var rawMask: RawStreamMaskGrid? = null

    @Volatile
    private var rawMasksBySide: Map<StreamBankSide, RawStreamMaskGrid> = emptyMap()

    @Volatile
    private var projected: ProjectedMask? = null

    @Volatile
    private var projectedBySide: Map<StreamBankSide, ProjectedMask> = emptyMap()

    @Volatile
    private var imageBounds: StreamImageBounds = StreamImageBounds.DEFAULT

    @Volatile
    var streamImageBoundsNorm: Rect = Rect(
        left = 0f,
        top = STREAM_SCENE_HORIZON_Y,
        right = 1f,
        bottom = 1f,
    )
        private set

    @Volatile
    var hasMeasuredStreamBounds: Boolean = false
        private set

    val isInitialized: Boolean
        get() = rawMask != null || rawMasksBySide.isNotEmpty()

    private fun activeRawMask(bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide): RawStreamMaskGrid? =
        rawMask ?: rawMasksBySide[bankSide] ?: rawMasksBySide[StreamBankSide.LEFT]

    private fun activeProjected(bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide): ProjectedMask? =
        projected ?: projectedBySide[bankSide] ?: projectedBySide[StreamBankSide.LEFT]

    fun currentImageBounds(): StreamImageBounds = imageBounds

    internal fun installRawMaskForTesting(
        raw: RawStreamMaskGrid?,
        bounds: StreamImageBounds = StreamImageBounds.DEFAULT,
    ) {
        synchronized(this) {
            val safeBounds = if (bounds.isFiniteAndValid()) bounds else StreamImageBounds.DEFAULT
            imageBounds = safeBounds
            streamImageBoundsNorm = Rect(safeBounds.left, safeBounds.top, safeBounds.right, safeBounds.bottom)
            hasMeasuredStreamBounds = raw != null
            rawMask = raw
            rawMasksBySide = emptyMap()
            projectedBySide = emptyMap()
            projected = raw?.let { projectMaskForBounds(it, streamImageBoundsNorm) }
        }
    }

    internal fun resetForTesting() {
        installRawMaskForTesting(raw = null, bounds = StreamImageBounds.DEFAULT)
        StreamMeadowGeometry.setActiveBankSide(StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE)
    }

    fun ensureInitialized(context: Context) {
        if (rawMask != null || rawMasksBySide.isNotEmpty()) return
        synchronized(this) {
            if (rawMask != null || rawMasksBySide.isNotEmpty()) return
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = 4
            }
            val builtBySide = LinkedHashMap<StreamBankSide, RawStreamMaskGrid>(2)
            for (side in StreamBankSide.entries) {
                val bmp = runCatching {
                    BitmapFactory.decodeResource(context.resources, side.drawableResId, opts)
                }.getOrNull() ?: continue
                try {
                    if (bmp.width > 0 && bmp.height > 0) {
                        builtBySide[side] = StreamBankGeometry.buildSingleBankMaskGrid(
                            srcWidth = bmp.width,
                            srcHeight = bmp.height,
                            bankSide = side,
                            sampleBankArgb = { px, py -> bmp.getPixel(px, py) },
                            gridW = GRID_W,
                            gridH = GRID_H,
                        )
                    }
                } finally {
                    bmp.recycle()
                }
            }
            if (builtBySide.isNotEmpty()) {
                rawMasksBySide = builtBySide
                projectedBySide = builtBySide.mapValues { (_, mask) ->
                    projectMaskForBounds(mask, streamImageBoundsNorm)
                }
            }
        }
    }

    /**
     * Updates the live screen-normalized [Rect] (`0f..1f`) of the active stream bank layer
     * measured directly from its `Image` via `onGloballyPositioned` while settled in `STREAM_OF_KNOWLEDGE`.
     */
    fun updateStreamImageBoundsNorm(bounds: Rect) {
        val candidate = StreamImageBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
        if (!candidate.isFiniteAndValid(minSpan = 0.15f)) return

        val current = streamImageBoundsNorm
        val changed = abs(bounds.left - current.left) > 0.002f ||
            abs(bounds.top - current.top) > 0.002f ||
            abs(bounds.right - current.right) > 0.002f ||
            abs(bounds.bottom - current.bottom) > 0.002f

        if (!changed && hasMeasuredStreamBounds) return

        synchronized(this) {
            imageBounds = candidate
            streamImageBoundsNorm = bounds
            hasMeasuredStreamBounds = true
            rawMask?.let { raw ->
                projected = projectMaskForBounds(raw, bounds)
            }
            if (rawMasksBySide.isNotEmpty()) {
                projectedBySide = rawMasksBySide.mapValues { (_, mask) ->
                    projectMaskForBounds(mask, bounds)
                }
            }
        }
    }

    /** Maps screen-normalized `(screenNormX, screenNormY)` into mask texture `(u, v)` via [streamImageBoundsNorm]. */
    fun screenToMaskUV(screenNormX: Float, screenNormY: Float): Pair<Float, Float>? =
        StreamBankGeometry.screenToMaskUV(screenNormX, screenNormY, imageBounds)

    /** Maps mask texture `(u, v)` back to screen-normalized `(screenNormX, screenNormY)`. */
    fun maskUVToScreen(u: Float, v: Float): Pair<Float, Float> =
        StreamBankGeometry.maskUVToScreen(u, v, imageBounds)

    private fun isExcludedHudOrEdgeZone(screenNormX: Float, screenNormY: Float, v: Float): Boolean =
        v < 0.07f ||
            screenNormY < 0.285f ||
            screenNormY > 0.84f ||
            (screenNormX < 0.21f && screenNormY <= 0.40f) ||
            (screenNormX > 0.78f && screenNormY < 0.30f) ||
            (screenNormX > 0.84f && screenNormY > 0.72f)

    private fun projectMaskForBounds(raw: RawStreamMaskGrid, bounds: Rect): ProjectedMask {
        val safeLeftGrass = ArrayList<GridPoint>(2048)
        val safeRightGrass = ArrayList<GridPoint>(2048)
        val safeWater = ArrayList<GridPoint>(1024)
        val gw = raw.gridW
        val gh = raw.gridH

        for (gy in 0 until gh) {
            val v = (gy + 0.5f) / gh.toFloat()
            val screenY = bounds.top + v * bounds.height
            val rowOff = gy * gw
            for (gx in 0 until gw) {
                val idx = rowOff + gx
                val u = (gx + 0.5f) / gw.toFloat()
                val screenX = bounds.left + u * bounds.width

                val side = raw.erodedGrassSide[idx]
                if (side != BANK_NONE && !isExcludedHudOrEdgeZone(screenX, screenY, v)) {
                    val pt = GridPoint(
                        gx = gx,
                        gy = gy,
                        u = u,
                        v = v,
                        normX = screenX,
                        normY = screenY,
                        onLeftBank = side == BANK_LEFT,
                    )
                    if (side == BANK_LEFT) {
                        safeLeftGrass += pt
                    } else {
                        safeRightGrass += pt
                    }
                } else if (raw.erodedWater[idx]) {
                    safeWater += GridPoint(
                        gx = gx,
                        gy = gy,
                        u = u,
                        v = v,
                        normX = screenX,
                        normY = screenY,
                        onLeftBank = false,
                    )
                }
            }
        }

        val safeAllGrass = ArrayList<GridPoint>(safeLeftGrass.size + safeRightGrass.size).apply {
            addAll(safeLeftGrass)
            addAll(safeRightGrass)
        }
        val lilyPads = buildSafeWaterLilyPads(safeWater)

        return ProjectedMask(
            bounds = bounds,
            safeLeftGrass = safeLeftGrass,
            safeRightGrass = safeRightGrass,
            safeAllGrass = safeAllGrass,
            safeWater = safeWater,
            lilyPads = lilyPads,
        )
    }

    private fun buildSafeWaterLilyPads(safeWater: List<GridPoint>, random: Random = Random(2026)): List<StreamLilyPad> {
        if (safeWater.isEmpty()) return StreamMeadowGeometry.FALLBACK_LILY_PADS
        return StreamLilyPadPlacer.placeRandomLilyPadsFromMask(
            safeWaterPoints = safeWater,
            count = StreamLilyPadPlacer.DEFAULT_PAD_COUNT,
            random = random,
        )
    }

    private fun toGridCoords(
        screenNormX: Float,
        screenNormY: Float,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Triple<Int, Int, Float>? {
        val raw = activeRawMask(bankSide) ?: return null
        val (u, v) = screenToMaskUV(screenNormX, screenNormY) ?: return null
        val gx = (u * raw.gridW).toInt().safeCoerceIn(0, raw.gridW - 1)
        val gy = (v * raw.gridH).toInt().safeCoerceIn(0, raw.gridH - 1)
        return Triple(gx, gy, v)
    }

    fun isSafeGrass(
        screenNormX: Float,
        screenNormY: Float,
        requiredLeftBank: Boolean? = null,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Boolean {
        val raw = activeRawMask(bankSide) ?: return false
        val (gx, gy, v) = toGridCoords(screenNormX, screenNormY, bankSide) ?: return false
        if (isExcludedHudOrEdgeZone(screenNormX, screenNormY, v)) return false
        val side = raw.erodedGrassSide[gy * raw.gridW + gx]
        return when (requiredLeftBank) {
            true -> side == BANK_LEFT
            false -> side == BANK_RIGHT
            null -> side == BANK_LEFT || side == BANK_RIGHT
        }
    }

    /**
     * Validates a frog's standing/landing position aligned 1:1 with `EntityAnchor.BOTTOM_CENTER`:
     * - 3 horizontal points along the actual foot line `footNormY = normY`
     * - 3 horizontal points along the lower belly `bellyNormY = normY - frogHalfHeightNorm * 0.36f`
     * spanning `±landscapeHalfWidth * 0.80f`. All 6 points MUST fall inside `SAFE_GRASS`.
     */
    fun isFrogFootSafeOnGrass(
        normX: Float,
        normY: Float,
        axisIndex: Int,
        isLarge: Boolean,
        requiredLeftBank: Boolean? = null,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Boolean {
        if (activeRawMask(bankSide) == null) return false
        val probe = StreamBankGeometry.buildFrogFootProbe(
            normX = normX,
            normY = normY,
            axisDepthScale = StreamMeadowGeometry.axisDepthScale(axisIndex),
            isLarge = isLarge,
            aspectRatio = aspectRatio,
        )

        // Keep frog foot & lower body clear of sky horizon strip & HUD corners
        val (_, footV) = screenToMaskUV(normX, probe.footNormY) ?: return false
        if (footV < 0.07f) return false
        if (normX < 0.21f && normY <= 0.40f) return false
        if (normX > 0.78f && normY < 0.30f) return false
        if (normX > 0.84f && normY > 0.72f) return false

        val spanHalfW = probe.spanHalfWidthNorm
        return isSafeGrass(normX - spanHalfW, probe.footNormY, requiredLeftBank, bankSide) &&
            isSafeGrass(normX, probe.footNormY, requiredLeftBank, bankSide) &&
            isSafeGrass(normX + spanHalfW, probe.footNormY, requiredLeftBank, bankSide) &&
            isSafeGrass(normX - spanHalfW, probe.bellyNormY, requiredLeftBank, bankSide) &&
            isSafeGrass(normX, probe.bellyNormY, requiredLeftBank, bankSide) &&
            isSafeGrass(normX + spanHalfW, probe.bellyNormY, requiredLeftBank, bankSide)
    }

    fun bankSideForFrogFoot(
        normX: Float,
        normY: Float,
        axisIndex: Int,
        isLarge: Boolean,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Boolean? {
        val halfH = StreamMeadowGeometry.frogVisualHalfHeightNorm(axisIndex, isLarge)
        val bellyNormY = (normY - halfH * 0.36f).safeCoerceIn(0f, 1f)
        return bankSideAt(normX, normY, bankSide) ?: bankSideAt(normX, bellyNormY, bankSide)
    }

    fun bankCentroidScreen(
        onLeftBank: Boolean,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<Float, Float>? {
        val raw = activeRawMask(bankSide) ?: return null
        return if (onLeftBank) {
            maskUVToScreen(raw.leftCentroidU, raw.leftCentroidV)
        } else {
            maskUVToScreen(raw.rightCentroidU, raw.rightCentroidV)
        }
    }

    fun isSafeWater(
        screenNormX: Float,
        screenNormY: Float,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Boolean {
        val raw = activeRawMask(bankSide) ?: return false
        val (gx, gy, _) = toGridCoords(screenNormX, screenNormY, bankSide) ?: return false
        return raw.erodedWater[gy * raw.gridW + gx]
    }

    fun bankSideAt(
        screenNormX: Float,
        screenNormY: Float,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Boolean? {
        val raw = activeRawMask(bankSide) ?: return null
        val (gx, gy, v) = toGridCoords(screenNormX, screenNormY, bankSide) ?: return null
        if (isExcludedHudOrEdgeZone(screenNormX, screenNormY, v)) return null
        return when (raw.erodedGrassSide[gy * raw.gridW + gx]) {
            BANK_LEFT -> true
            BANK_RIGHT -> false
            else -> null
        }
    }

    fun safeGrassPoints(
        onLeftBank: Boolean? = null,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): List<GridPoint> {
        val p = activeProjected(bankSide) ?: return emptyList()
        return when (onLeftBank) {
            true -> p.safeLeftGrass
            false -> p.safeRightGrass
            null -> p.safeAllGrass
        }
    }

    fun safeWaterPoints(bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide): List<GridPoint> =
        activeProjected(bankSide)?.safeWater ?: emptyList()

    fun lilyPadsOrNull(bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide): List<StreamLilyPad>? =
        activeProjected(bankSide)?.lilyPads

    fun nearestSafeGrass(
        normX: Float,
        normY: Float,
        onLeftBank: Boolean? = null,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<Float, Float>? {
        val pool = safeGrassPoints(onLeftBank, bankSide).ifEmpty { safeGrassPoints(null, bankSide) }
        if (pool.isEmpty()) return null
        val best = pool.minByOrNull { pt ->
            val dx = pt.normX - normX
            val dy = pt.normY - normY
            dx * dx + dy * dy
        } ?: return null
        return best.normX to best.normY
    }

    /**
     * Finds the closest `BOTTOM_CENTER` frog position `(normX, normY)` whose 6 foot/belly contact points
     * all sit on `SAFE_GRASS` on [onLeftBank]. Returns `null` if no point satisfies the full foot check
     * (never falls back to an unchecked bank edge).
     */
    fun nearestSafeGrassForFrog(
        normX: Float,
        normY: Float,
        isLarge: Boolean,
        onLeftBank: Boolean? = null,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<Float, Float>? {
        val pool = safeGrassPoints(onLeftBank, bankSide).ifEmpty { safeGrassPoints(null, bankSide) }
        if (pool.isEmpty()) return null
        var bestX = 0f
        var bestY = 0f
        var bestDistSq = Float.MAX_VALUE
        var found = false

        for (i in pool.indices) {
            val pt = pool[i]
            val candY = pt.normY
            val candAxis = StreamMeadowGeometry.nearestAxisForY(candY)
            val dx = pt.normX - normX
            val dy = candY - normY
            val distSq = dx * dx + dy * dy
            if (distSq >= bestDistSq) continue
            if (isFrogFootSafeOnGrass(
                    normX = pt.normX,
                    normY = candY,
                    axisIndex = candAxis,
                    isLarge = isLarge,
                    requiredLeftBank = onLeftBank,
                    aspectRatio = aspectRatio,
                    bankSide = bankSide,
                )
            ) {
                bestDistSq = distSq
                bestX = pt.normX
                bestY = candY
                found = true
            }
        }
        return if (found) bestX to bestY else null
    }

    fun nearestSafeWater(
        normX: Float,
        normY: Float,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<Float, Float>? {
        val pool = safeWaterPoints(bankSide)
        if (pool.isEmpty()) return null
        val best = pool.minByOrNull { pt ->
            val dx = pt.normX - normX
            val dy = pt.normY - normY
            dx * dx + dy * dy
        } ?: return null
        return best.normX to best.normY
    }

    /** Returns monotonic `(minU, maxU)` of the water channel in mask texture space `[0f..1f]` at vertical `v in [0f..1f]`. */
    fun waterBoundsAtV(
        v: Float,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<Float, Float>? {
        val raw = activeRawMask(bankSide) ?: return null
        return StreamBankGeometry.waterBoundsAtV(raw, v)
    }

    /** Returns `(minScreenX, maxScreenX)` of the water channel at `screenNormY` via [streamImageBoundsNorm]. */
    fun waterBoundsAtNormY(
        screenNormY: Float,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<Float, Float>? {
        if (!screenNormY.isFinite() || !imageBounds.isFiniteAndValid(minSpan = 1e-4f)) return null
        val v = StreamBankGeometry.streamProgressT(screenNormY, imageBounds)
        val (minU, maxU) = waterBoundsAtV(v, bankSide) ?: return null
        return StreamBankGeometry.textureSpanToScreenSpanX(minU, maxU, imageBounds)
    }

    fun waterWidthAtNormY(
        screenNormY: Float,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Float? {
        val (l, r) = waterBoundsAtNormY(screenNormY, bankSide) ?: return null
        return (r - l).coerceAtLeast(0.05f)
    }
}

/**
 * Shared terrain geometry for Suối Nguồn Tri Thức (synchronized with `STREAM_SCENE_HORIZON_Y = 0.22f`,
 * the single-bank assets `bg_stream_bank_left.png` / `bg_stream_bank_right.png` (~20%–35% display area),
 * and randomized non-overlapping lily pad placement via [StreamLilyPadPlacer]).
 */
object StreamMeadowGeometry {
    const val SKY_RATIO: Float = STREAM_SCENE_HORIZON_Y
    const val MEADOW_TOP_Y: Float = STREAM_SCENE_HORIZON_Y
    const val GROUND_TOP_Y: Float = STREAM_SCENE_HORIZON_Y
    const val AXIS_COUNT: Int = 12
    const val FIRST_AXIS_Y: Float = 0.295f
    const val LAST_AXIS_Y: Float = 0.805f
    const val MAX_FROGS_ON_BANK: Int = StreamBankProfileCatalog.MAX_FROGS_ON_BANK
    const val FROG_SAFE_MARGIN_X: Float = 0.052f
    const val BANK_CLIFF_LOOKAHEAD_T: Float = 0.045f
    const val BANK_OVERHANG_FALL_THRESHOLD: Float = 0.50f

    @Volatile
    var activeBankSide: StreamBankSide = StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE
        private set

    fun setActiveBankSide(side: StreamBankSide) {
        activeBankSide = side
    }

    /** Vertical stream progression `t in [0f..1f]` mapped to settled stream layer bounds. */
    fun streamProgressT(normY: Float): Float =
        StreamBankGeometry.streamProgressT(normY, StreamBitmapTerrainMask.currentImageBounds())

    /** Smooth left water-channel edge texture-U `[0..1]` at vertical progress `t in [0..1]`. */
    fun streamLeftBankX(t: Float, bankSide: StreamBankSide = activeBankSide): Float =
        (StreamBitmapTerrainMask.waterBoundsAtV(t, bankSide)?.first
            ?: StreamBankProfileCatalog.waterBoundsUAtT(bankSide, t).first)
            .safeCoerceIn(0f, 1f)

    /** Smooth right water-channel edge texture-U `[0..1]` at vertical progress `t in [0..1]`. */
    fun streamRightBankX(t: Float, bankSide: StreamBankSide = activeBankSide): Float {
        val leftU = streamLeftBankX(t, bankSide)
        val rawRightU = StreamBitmapTerrainMask.waterBoundsAtV(t, bankSide)?.second
            ?: StreamBankProfileCatalog.waterBoundsUAtT(bankSide, t).second
        return rawRightU.safeCoerceIn(leftU, 1f)
    }

    /** Open-water centerline texture-U coordinate `[0..1]` at vertical stream progress `t in [0..1]`. */
    fun streamCenterX(t: Float, bankSide: StreamBankSide = activeBankSide): Float =
        ((streamLeftBankX(t, bankSide) + streamRightBankX(t, bankSide)) * 0.5f).safeCoerceIn(0f, 1f)

    /** Local stream open-water width in texture-U `[0..1]` at vertical stream progress `t in [0..1]`. */
    fun streamWidth(t: Float, bankSide: StreamBankSide = activeBankSide): Float =
        (streamRightBankX(t, bankSide) - streamLeftBankX(t, bankSide)).safeCoerceIn(0.05f, 1f)

    internal val FALLBACK_LILY_PADS: List<StreamLilyPad> by lazy {
        generateRandomLilyPads(bankSide = StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE, random = Random(2026))
    }

    /** Generates a fresh valid, non-overlapping randomized 10-pad layout for [bankSide]. */
    fun generateRandomLilyPads(
        bankSide: StreamBankSide = activeBankSide,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        random: Random = Random.Default,
    ): List<StreamLilyPad> {
        if (StreamBitmapTerrainMask.isInitialized) {
            val safeWater = StreamBitmapTerrainMask.safeWaterPoints(bankSide)
            if (safeWater.isNotEmpty()) {
                return StreamLilyPadPlacer.placeRandomLilyPadsFromMask(
                    safeWaterPoints = safeWater,
                    count = StreamLilyPadPlacer.DEFAULT_PAD_COUNT,
                    aspectRatio = aspectRatio,
                    random = random,
                )
            }
        }
        return StreamLilyPadPlacer.placeRandomLilyPads(
            count = StreamLilyPadPlacer.DEFAULT_PAD_COUNT,
            waterBoundsAtY = { y -> riverBoundsAt(y, bankSide) },
            aspectRatio = aspectRatio,
            random = random,
        )
    }

    /**
     * 10 floating lily pads arranged in valid non-overlapping random positions inside the open water channel.
     */
    val LILY_PADS: List<StreamLilyPad>
        get() = StreamBitmapTerrainMask.lilyPadsOrNull(activeBankSide) ?: FALLBACK_LILY_PADS

    /** Natural stones clustered along banks (scaled near-to-far). */
    val BANK_ROCKS: List<StreamBankRock> = listOf(
        StreamBankRock(id = 0, normY = 0.27f, onLeftBank = true, bankOffsetNorm = 0.022f, radiusScale = 0.55f, variant = 0),
        StreamBankRock(id = 1, normY = 0.33f, onLeftBank = false, bankOffsetNorm = 0.024f, radiusScale = 0.62f, variant = 1),
        StreamBankRock(id = 2, normY = 0.41f, onLeftBank = true, bankOffsetNorm = 0.028f, radiusScale = 0.72f, variant = 2),
        StreamBankRock(id = 3, normY = 0.48f, onLeftBank = false, bankOffsetNorm = 0.026f, radiusScale = 0.78f, variant = 0),
        StreamBankRock(id = 4, normY = 0.57f, onLeftBank = true, bankOffsetNorm = 0.032f, radiusScale = 0.88f, variant = 1),
        StreamBankRock(id = 5, normY = 0.63f, onLeftBank = false, bankOffsetNorm = 0.030f, radiusScale = 0.95f, variant = 2),
        StreamBankRock(id = 6, normY = 0.71f, onLeftBank = true, bankOffsetNorm = 0.036f, radiusScale = 1.08f, variant = 0),
        StreamBankRock(id = 7, normY = 0.76f, onLeftBank = false, bankOffsetNorm = 0.034f, radiusScale = 1.16f, variant = 1),
        StreamBankRock(id = 8, normY = 0.80f, onLeftBank = true, bankOffsetNorm = 0.038f, radiusScale = 1.24f, variant = 2),
        StreamBankRock(id = 9, normY = 0.82f, onLeftBank = false, bankOffsetNorm = 0.036f, radiusScale = 1.28f, variant = 0),
    )

    fun axisNormY(axisIndex: Int): Float {
        val clamped = axisIndex.safeCoerceIn(0, AXIS_COUNT - 1)
        val t = (clamped.toFloat() / (AXIS_COUNT - 1).toFloat()).safeCoerceIn(0f, 1f)
        return (FIRST_AXIS_Y + (LAST_AXIS_Y - FIRST_AXIS_Y) * t).safeCoerceIn(FIRST_AXIS_Y, LAST_AXIS_Y)
    }

    fun nearestAxisForY(normY: Float): Int {
        val safeY = if (normY.isFinite()) normY else FIRST_AXIS_Y
        val t = ((safeY - FIRST_AXIS_Y) / (LAST_AXIS_Y - FIRST_AXIS_Y)).safeCoerceIn(0f, 1f)
        return (t * (AXIS_COUNT - 1)).toInt().safeCoerceIn(0, AXIS_COUNT - 1)
    }

    /** Clear perspective depth scale (`0.42f` far near horizon -> `1.28f` near foreground). */
    fun axisDepthScale(axisIndex: Int): Float =
        StreamBankProfileCatalog.computeAxisDepthScale(axisIndex, AXIS_COUNT)

    /** Open-water horizontal bounds `(waterLeftScreenX, waterRightScreenX)` at [normY] in screen space. */
    fun riverBoundsAt(normY: Float, bankSide: StreamBankSide = activeBankSide): Pair<Float, Float> {
        StreamBitmapTerrainMask.waterBoundsAtNormY(normY, bankSide)?.let { return it }
        val bounds = StreamBitmapTerrainMask.currentImageBounds()
        val t = StreamBankGeometry.streamProgressT(normY, bounds)
        val (rawLeftU, rawRightU) = StreamBankProfileCatalog.waterBoundsUAtT(bankSide, t)
        return StreamBankGeometry.textureSpanToScreenSpanX(rawLeftU, rawRightU, bounds)
    }

    fun riverCenterAt(normY: Float, bankSide: StreamBankSide = activeBankSide): Float {
        val (l, r) = riverBoundsAt(normY, bankSide)
        return ((l + r) * 0.5f).safeCoerceIn(0f, 1f)
    }

    /** Safe horizontal bank clearance so frogs stay cleanly on the grass/stone top surface away from cliffs. */
    fun frogSafeMarginX(
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val footHalfW = frogFootHalfWidthNorm(axisIndex, isLarge, aspectRatio)
        return (footHalfW * 0.85f + 0.012f).safeCoerceIn(0.022f, FROG_SAFE_MARGIN_X)
    }

    /** Stricter left-bank grass edge in screen space across 5 vertical samples around [normY] (catches sharp coves). */
    private fun safeLeftGrassEdgeScreenX(normY: Float, bankSide: StreamBankSide = activeBankSide): Float {
        val bounds = StreamBitmapTerrainMask.currentImageBounds()
        val spanH = bounds.height.coerceAtLeast(0.2f)
        val clampedY = if (normY.isFinite()) normY.safeCoerceIn(0f, 1f) else FIRST_AXIS_Y
        val offsets = floatArrayOf(-0.025f, -0.012f, 0f, BANK_CLIFF_LOOKAHEAD_T * 0.5f, BANK_CLIFF_LOOKAHEAD_T)
        var strictest = 1f
        for (off in offsets) {
            val sampleY = (clampedY + off * spanH).safeCoerceIn(FIRST_AXIS_Y, 1f)
            val edge = riverBoundsAt(sampleY, bankSide).first
            if (edge < strictest) strictest = edge
        }
        return strictest.safeCoerceIn(0f, 1f)
    }

    /** Stricter right-bank grass edge in screen space across 5 vertical samples around [normY] (catches sharp coves). */
    private fun safeRightGrassEdgeScreenX(normY: Float, bankSide: StreamBankSide = activeBankSide): Float {
        val bounds = StreamBitmapTerrainMask.currentImageBounds()
        val spanH = bounds.height.coerceAtLeast(0.2f)
        val clampedY = if (normY.isFinite()) normY.safeCoerceIn(0f, 1f) else FIRST_AXIS_Y
        val offsets = floatArrayOf(-0.025f, -0.012f, 0f, BANK_CLIFF_LOOKAHEAD_T * 0.5f, BANK_CLIFF_LOOKAHEAD_T)
        var strictest = 0f
        for (off in offsets) {
            val sampleY = (clampedY + off * spanH).safeCoerceIn(FIRST_AXIS_Y, 1f)
            val edge = riverBoundsAt(sampleY, bankSide).second
            if (edge > strictest) strictest = edge
        }
        return strictest.safeCoerceIn(0f, 1f)
    }

    /**
     * Valid horizontal grass range on the Left bank at [normY], or `null` if the bank at this row
     * is absent or too narrow to hold a frog safely clear of HUD & shoreline cliffs.
     */
    fun leftBankSafeRangeOrNull(
        normY: Float,
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        minRequiredWidth: Float = 0.010f,
        bankSide: StreamBankSide = activeBankSide,
    ): ClosedFloatingPointRange<Float>? {
        val minX = when {
            normY <= 0.40f -> 0.215f
            normY > 0.76f -> 0.145f
            else -> 0.045f
        }
        val rawMaxX = safeLeftGrassEdgeScreenX(normY, bankSide) - frogSafeMarginX(axisIndex, isLarge, aspectRatio)
        return StreamBankGeometry.clampBankRangeOrNull(minX, rawMaxX, minRequiredWidth)
    }

    /**
     * Valid horizontal grass range on the Right bank at [normY], or `null` if the bank at this row
     * is absent or too narrow to hold a frog safely clear of shoreline cliffs & HUD.
     */
    fun rightBankSafeRangeOrNull(
        normY: Float,
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        minRequiredWidth: Float = 0.010f,
        bankSide: StreamBankSide = activeBankSide,
    ): ClosedFloatingPointRange<Float>? {
        val rawMinX = safeRightGrassEdgeScreenX(normY, bankSide) + frogSafeMarginX(axisIndex, isLarge, aspectRatio)
        val maxX = when {
            normY < 0.36f -> 0.855f
            normY > 0.72f -> 0.840f
            else -> 0.950f
        }
        return StreamBankGeometry.clampBankRangeOrNull(rawMinX, maxX, minRequiredWidth)
    }

    /**
     * Safe horizontal grass range `[minX, maxX]` on the Left bank at [normY]:
     * clears top-left Avatar/Journal HUD, bottom-left counter pill, and the brown dirt cliff below the grass lip.
     */
    fun leftBankSafeRange(
        normY: Float,
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = activeBankSide,
    ): Pair<Float, Float> {
        leftBankSafeRangeOrNull(normY, axisIndex, isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)?.let {
            return it.start to it.endInclusive
        }
        val safeEdge = (safeLeftGrassEdgeScreenX(normY, bankSide) - frogSafeMarginX(axisIndex, isLarge, aspectRatio))
            .safeCoerceIn(0.04f, 0.94f)
        return safeEdge to safeEdge
    }

    /**
     * Safe horizontal grass range `[minX, maxX]` on the Right bank at [normY]:
     * clears the brown dirt cliff below the grass lip, top-right HUD, and the bottom-right wooden chest.
     */
    fun rightBankSafeRange(
        normY: Float,
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = activeBankSide,
    ): Pair<Float, Float> {
        rightBankSafeRangeOrNull(normY, axisIndex, isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)?.let {
            return it.start to it.endInclusive
        }
        val safeEdge = (safeRightGrassEdgeScreenX(normY, bankSide) + frogSafeMarginX(axisIndex, isLarge, aspectRatio))
            .safeCoerceIn(0.06f, 0.96f)
        return safeEdge to safeEdge
    }

    /** True if the frog's feet (`BOTTOM_CENTER`) at `(normX, normY)` lie cleanly on `SAFE_GRASS`. */
    fun isOnSafeGrassBank(
        normX: Float,
        normY: Float,
        onLeftBank: Boolean,
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = activeBankSide,
    ): Boolean {
        if (StreamBitmapTerrainMask.isInitialized) {
            return StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                normX = normX,
                normY = normY,
                axisIndex = axisIndex,
                isLarge = isLarge,
                requiredLeftBank = onLeftBank,
                aspectRatio = aspectRatio,
                bankSide = bankSide,
            )
        }
        if (!normX.isFinite() || !normY.isFinite() || normY !in FIRST_AXIS_Y..LAST_AXIS_Y) return false
        val range = if (onLeftBank) {
            leftBankSafeRangeOrNull(normY, axisIndex, isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)
        } else {
            rightBankSafeRangeOrNull(normY, axisIndex, isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)
        } ?: return false
        return normX in range
    }

    fun isInWater(
        normX: Float,
        normY: Float,
        insetMargin: Float = 0.014f,
        bankSide: StreamBankSide = activeBankSide,
    ): Boolean {
        if (!normX.isFinite() || !normY.isFinite()) return false
        if (StreamBitmapTerrainMask.isInitialized) {
            return StreamBitmapTerrainMask.isSafeWater(normX, normY, bankSide)
        }
        if (normY < MEADOW_TOP_Y) return false
        val (left, right) = riverBoundsAt(normY, bankSide)
        val safeInset = insetMargin.safeCoerceIn(0f, 0.5f)
        val waterMin = left + safeInset
        val waterMax = right - safeInset
        if (waterMin > waterMax) return false
        return normX in waterMin..waterMax
    }

    /** Normalized horizontal half-width of a stream frog's feet at [axisIndex] on landscape screens. */
    fun frogFootHalfWidthNorm(
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float = StreamBankGeometry.landscapeFrogHalfWidthNorm(axisDepthScale(axisIndex), isLarge, aspectRatio) * 0.80f

    /** Normalized visual half-width of a rendered stream frog sprite on a landscape screen at [axisIndex]. */
    fun frogVisualHalfWidthNorm(
        axisIndex: Int,
        isLarge: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float = StreamBankGeometry.landscapeFrogHalfWidthNorm(axisDepthScale(axisIndex), isLarge, aspectRatio)

    /** Normalized visual half-height of a rendered stream frog sprite + number badge at [axisIndex]. */
    fun frogVisualHalfHeightNorm(axisIndex: Int, isLarge: Boolean): Float =
        StreamBankGeometry.frogVisualHalfHeightNorm(axisDepthScale(axisIndex), isLarge)

    /**
     * Normalized elliptical separation ratio between two stream frogs:
     * - `< 1.0f`: sprites or number badges visually overlap
     * - `>= 1.0f`: frogs are cleanly separated on screen
     */
    fun frogSeparationRatio(
        xA: Float,
        yA: Float,
        axisA: Int,
        largeA: Boolean,
        xB: Float,
        yB: Float,
        axisB: Int,
        largeB: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val reqX = (frogVisualHalfWidthNorm(axisA, largeA, aspectRatio) +
            frogVisualHalfWidthNorm(axisB, largeB, aspectRatio)) * 0.94f
        val reqY = (frogVisualHalfHeightNorm(axisA, largeA) + frogVisualHalfHeightNorm(axisB, largeB)) * 0.94f
        val nx = (xA - xB) / reqX.coerceAtLeast(0.01f)
        val ny = (yA - yB) / reqY.coerceAtLeast(0.01f)
        return hypot(nx, ny)
    }

    /**
     * Returns the fraction `[0f..1f]` of the frog's feet overhanging past the nearest riverbank edge
     * into the water:
     * - `0.0f`: frog feet are completely on solid grass bank
     * - `0.50f`: frog center sits right on the bank edge (50% over water)
     * - `> 0.50f`: more than 50% of the frog's feet have crossed past the bank -> frog loses footing & falls in!
     */
    fun footOverhangPastBankFraction(
        normX: Float,
        normY: Float,
        footHalfWidthNorm: Float,
    ): Float {
        val (leftBank, rightBank) = riverBoundsAt(normY)
        return StreamBankGeometry.footOverhangPastBankFraction(
            normX = normX,
            normY = normY,
            meadowTopY = MEADOW_TOP_Y,
            leftBank = leftBank,
            rightBank = rightBank,
            footHalfWidthNorm = footHalfWidthNorm,
        )
    }

    /** Max normalized distance from a riverbank edge where a swimming frog is close enough to leap onto land. */
    const val NEAR_BANK_EXIT_MAX_DIST: Float = 0.055f

    /** True if a frog at `(normX, normY)` is right beside the left riverbank to jump onto the left grass bank. */
    fun isNearLeftBankForExit(normX: Float, normY: Float): Boolean {
        val (leftBank, _) = riverBoundsAt(normY)
        return leftBank > 0.11f && abs(normX - leftBank) <= NEAR_BANK_EXIT_MAX_DIST
    }

    /** True if a frog at `(normX, normY)` is right beside the right riverbank to jump onto the right grass bank. */
    fun isNearRightBankForExit(normX: Float, normY: Float): Boolean {
        val (_, rightBank) = riverBoundsAt(normY)
        return rightBank < 0.89f && abs(normX - rightBank) <= NEAR_BANK_EXIT_MAX_DIST
    }

    /** True if a swimming frog at `(normX, normY)` has swum close enough to either riverbank to jump out. */
    fun isNearBankForExit(normX: Float, normY: Float): Boolean =
        isNearLeftBankForExit(normX, normY) || isNearRightBankForExit(normX, normY)
}
