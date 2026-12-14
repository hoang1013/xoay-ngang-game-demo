package com.example.model.spritesheet

import com.example.model.safeCoerceIn
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Normalized anchor point inside a single sprite frame (`0f..1f` along width & height).
 * Default `(0.5f, 1.0f)` represents bottom-center so characters stand flush on ground/branches.
 */
data class SpritePivot(
    val x: Float = 0.5f,
    val y: Float = 1.0f,
) {
    /** Returns a copy whose coordinates are safely clamped into `0f..1f`. */
    fun sanitized(): SpritePivot = SpritePivot(
        x = x.safeCoerceIn(0f, 1f),
        y = y.safeCoerceIn(0f, 1f),
    )

    companion object {
        val BOTTOM_CENTER = SpritePivot(x = 0.5f, y = 1.0f)
    }
}

/** Pixel-exact source rectangle inside a uniform grid or horizontal-strip spritesheet. */
data class SpriteFrameRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

/** Pixel-exact destination rectangle on Canvas anchored by [SpritePivot]. */
data class SpriteDstRect(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
)

/**
 * Per-state spritesheet animation specification loaded from `animals_manifest.json`.
 * Supports both horizontal 1-row strips (default when `columns`/`rows` are omitted)
 * and uniform `columns x rows` grid sheets used by existing in-game animals.
 */
data class AnimalSpriteClipSpec(
    val state: String,
    val sheet: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameCount: Int,
    val columns: Int = frameCount,
    val rows: Int = 1,
    val startFrame: Int = 0,
    val endFrame: Int = (frameCount - 1).safeCoerceIn(0, Int.MAX_VALUE),
    val fps: Float = 12f,
    val loop: Boolean = true,
    val pingPong: Boolean = false,
    val pivot: SpritePivot = SpritePivot.BOTTOM_CENTER,
    val facingRight: Boolean = true,
    val headPitchDownDeg: Float = 0f,
) {
    val effectiveFrameCount: Int
        get() = frameCount.safeCoerceIn(1, Int.MAX_VALUE)

    val effectiveColumns: Int
        get() = columns.safeCoerceIn(1, Int.MAX_VALUE)

    val effectiveRows: Int
        get() = rows.safeCoerceIn(1, Int.MAX_VALUE)

    val effectiveStartFrame: Int
        get() = startFrame.safeCoerceIn(0, effectiveFrameCount - 1)

    val effectiveEndFrame: Int
        get() = endFrame.safeCoerceIn(effectiveStartFrame, effectiveFrameCount - 1)

    val effectiveFps: Float
        get() = if (fps.isFinite() && fps > 0f) fps.safeCoerceIn(0.1f, 240f) else 1f

    val effectiveHeadPitchDownDeg: Float
        get() = if (headPitchDownDeg.isFinite()) headPitchDownDeg.safeCoerceIn(-45f, 45f) else 0f

    /**
     * Rotation angle in native (unflipped) sprite space so positive [headPitchDownDeg] pitches
     * the animal's head & front paws downward regardless of native [facingRight] orientation.
     */
    fun nativeRotationDeg(): Float = if (facingRight) effectiveHeadPitchDownDeg else -effectiveHeadPitchDownDeg

    /** Duration of a single frame in milliseconds. */
    fun frameDurationMs(): Float = 1000f / effectiveFps

    /**
     * Resolves the frame index for [elapsedSec], supporting looping, one-shot clamping,
     * and ping-pong playback while guarding negative, `NaN`, or infinite timestamps.
     */
    fun frameIndexAt(elapsedSec: Float): Int {
        val start = effectiveStartFrame
        val end = effectiveEndFrame
        val span = (end - start + 1).safeCoerceIn(1, Int.MAX_VALUE)
        if (span == 1) return start

        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec > 0f) elapsedSec else 0f
        val rawStep = floor((safeElapsed * effectiveFps).toDouble()).toLong().coerceAtLeast(0L)

        if (!loop) {
            if (!pingPong) {
                return (start + rawStep.coerceAtMost((span - 1).toLong()).toInt()).safeCoerceIn(start, end)
            }
            val forwardBackSpan = (span * 2 - 2).safeCoerceIn(1, Int.MAX_VALUE)
            val clampedStep = rawStep.coerceAtMost(forwardBackSpan.toLong()).toInt()
            val offset = if (clampedStep < span) clampedStep else forwardBackSpan - clampedStep
            return (start + offset).safeCoerceIn(start, end)
        }

        if (!pingPong) {
            val offset = (rawStep % span.toLong()).toInt()
            return (start + offset).safeCoerceIn(start, end)
        }

        val cycleLen = (span * 2 - 2).safeCoerceIn(1, Int.MAX_VALUE)
        val stepInCycle = (rawStep % cycleLen.toLong()).toInt()
        val offset = if (stepInCycle < span) stepInCycle else cycleLen - stepInCycle
        return (start + offset).safeCoerceIn(start, end)
    }

    /**
     * Computes the exact pixel source rectangle for [frameIndex] using the actual decoded
     * sheet dimensions so downsampled Android bitmaps (`inSampleSize >= 2`) remain aligned.
     */
    fun computeFrameSourceRect(
        frameIndex: Int,
        sheetWidthPx: Int = frameWidth.safeCoerceIn(1, Int.MAX_VALUE) * effectiveColumns,
        sheetHeightPx: Int = frameHeight.safeCoerceIn(1, Int.MAX_VALUE) * effectiveRows,
    ): SpriteFrameRect {
        val safeCols = effectiveColumns
        val safeRows = effectiveRows
        val safeTotal = effectiveFrameCount
        val clampedIndex = frameIndex.safeCoerceIn(0, safeTotal - 1)
        val col = clampedIndex % safeCols
        val row = (clampedIndex / safeCols).safeCoerceIn(0, safeRows - 1)

        val safeSheetW = if (sheetWidthPx > 0) sheetWidthPx else frameWidth.safeCoerceIn(1, Int.MAX_VALUE) * safeCols
        val safeSheetH = if (sheetHeightPx > 0) sheetHeightPx else frameHeight.safeCoerceIn(1, Int.MAX_VALUE) * safeRows

        val x0 = (col * safeSheetW) / safeCols
        val x1 = ((col + 1) * safeSheetW) / safeCols
        val y0 = (row * safeSheetH) / safeRows
        val y1 = ((row + 1) * safeSheetH) / safeRows

        return SpriteFrameRect(
            x = x0.safeCoerceIn(0, safeSheetW - 1),
            y = y0.safeCoerceIn(0, safeSheetH - 1),
            width = (x1 - x0).safeCoerceIn(1, safeSheetW),
            height = (y1 - y0).safeCoerceIn(1, safeSheetH),
        )
    }

    /**
     * Computes an aspect-preserving destination rectangle whose [pivot] lands at
     * `(anchorX, anchorY)` inside the target Canvas.
     */
    fun computePivotAnchoredDstRect(
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        cellWidthPx: Int = frameWidth,
        cellHeightPx: Int = frameHeight,
        anchorX: Float = canvasWidthPx * pivot.sanitized().x,
        anchorY: Float = canvasHeightPx * pivot.sanitized().y,
        fillRatio: Float = 1f,
    ): SpriteDstRect {
        if (!canvasWidthPx.isFinite() || !canvasHeightPx.isFinite() ||
            canvasWidthPx <= 0f || canvasHeightPx <= 0f ||
            cellWidthPx <= 0 || cellHeightPx <= 0
        ) {
            return SpriteDstRect(0, 0, 0, 0)
        }

        val safeFill = fillRatio.safeCoerceIn(0.05f, 2.0f)
        val scale = min(
            (canvasWidthPx * safeFill) / cellWidthPx.toFloat(),
            (canvasHeightPx * safeFill) / cellHeightPx.toFloat(),
        )
        if (!scale.isFinite() || scale <= 0f) {
            return SpriteDstRect(0, 0, 0, 0)
        }

        val dstW = (cellWidthPx * scale).roundToInt().safeCoerceIn(1, Int.MAX_VALUE)
        val dstH = (cellHeightPx * scale).roundToInt().safeCoerceIn(1, Int.MAX_VALUE)
        val safePivot = pivot.sanitized()
        val safeAnchorX = if (anchorX.isFinite()) anchorX else canvasWidthPx * safePivot.x
        val safeAnchorY = if (anchorY.isFinite()) anchorY else canvasHeightPx * safePivot.y

        return SpriteDstRect(
            x = (safeAnchorX - dstW * safePivot.x).roundToInt(),
            y = (safeAnchorY - dstH * safePivot.y).roundToInt(),
            width = dstW,
            height = dstH,
        )
    }

    /**
     * Resolves [sheet] into a path relative to Android's `assets/` root:
     * - Legacy paths like `"/assets/Frog/Jump.png"` become `"Frog/Jump.png"`.
     * - Relative manifest paths like `"white_rabbit/hop.webp"` become `"animals/white_rabbit/hop.webp"`.
     */
    fun resolveAndroidAssetPath(manifestDir: String = AnimalSpriteManifestLoader.DEFAULT_MANIFEST_DIR): String {
        val trimmed = sheet.trim().replace('\\', '/')
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("/assets/", ignoreCase = true) -> trimmed.substring("/assets/".length)
            trimmed.startsWith("assets/", ignoreCase = true) -> trimmed.substring("assets/".length)
            trimmed.startsWith("/") -> trimmed.drop(1)
            else -> {
                val cleanDir = manifestDir.trim().trim('/')
                if (cleanDir.isEmpty() || trimmed.startsWith("$cleanDir/", ignoreCase = true)) {
                    trimmed
                } else {
                    "$cleanDir/$trimmed"
                }
            }
        }
    }
}

/** Manifest entry grouping all animation states for a single animal species. */
data class AnimalSpriteEntry(
    val id: String,
    val displayName: String = "",
    val facingRight: Boolean = true,
    val headPitchDownDeg: Float = 0f,
    val states: Map<String, AnimalSpriteClipSpec> = emptyMap(),
) {
    /** Looks up a clip by [state] (case-insensitive), falling back to [fallbackState] if needed. */
    fun clipFor(
        state: String,
        fallbackState: String? = "idle",
    ): AnimalSpriteClipSpec? {
        val targetKey = state.trim().lowercase()
        states[targetKey]?.let { return it }
        states.entries.firstOrNull { it.key.equals(targetKey, ignoreCase = true) }?.let { return it.value }

        val fbKey = fallbackState?.trim()?.lowercase()?.takeIf { it.isNotEmpty() && it != targetKey }
            ?: return null
        states[fbKey]?.let { return it }
        return states.entries.firstOrNull { it.key.equals(fbKey, ignoreCase = true) }?.value
    }
}

/** Root manifest structure deserialized from `assets/animals/animals_manifest.json`. */
data class AnimalSpriteManifest(
    val schemaVersion: Int = 1,
    val defaultPivot: SpritePivot = SpritePivot.BOTTOM_CENTER,
    val animals: Map<String, AnimalSpriteEntry> = emptyMap(),
) {
    /** Looks up an animal entry by [id] (case-insensitive). */
    fun animal(id: String): AnimalSpriteEntry? {
        val key = id.trim().lowercase()
        if (key.isEmpty()) return null
        animals[key]?.let { return it }
        return animals.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
    }

    /** Convenience lookup for a specific `(animalId, state)` clip with optional [fallbackState]. */
    fun clip(
        animalId: String,
        state: String,
        fallbackState: String? = "idle",
    ): AnimalSpriteClipSpec? = animal(animalId)?.clipFor(state, fallbackState)

    companion object {
        val EMPTY = AnimalSpriteManifest()
    }
}
