package com.example.model

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.abs

/**
 * Pure-Kotlin pixel output containing:
 * - [maskPixels]: opaque white (`0xFFFFFFFF`) inside the valid coloring area and transparent outside.
 * - [outlinePixels]: bold dark (`0xFF232629`) outline + internal feature contours drawn on top of
 *   the child's strokes so black outlines stay sharp and are never obscured by crayon fills.
 */
class MaskAndOutlinePixels(
    val maskPixels: IntArray,
    val outlinePixels: IntArray,
)

/**
 * Extracts exact solid-white coloring masks and crisp dark outlines for both:
 * 1. Pre-existing Compose vector creature illustrations (`coloringAsset == null`).
 * 2. Custom transparent-background black line-art PNGs (`assets/coloring/<creature>.png`).
 *
 * Keeps core pixel math pure Kotlin (`IntArray`) so it is fast, deterministic, and unit-testable
 * on JVM without requiring Android framework bitmaps.
 */
object ColoringMaskExtractor {
    private const val COLOR_TRANSPARENT = 0x00000000
    private const val COLOR_WHITE = -0x1 // 0xFFFFFFFF
    private const val COLOR_OUTLINE_DARK = -0xdcd9d7 // 0xFF232629
    private const val ALPHA_VECTOR_INTERIOR_THRESHOLD = 120
    private const val ALPHA_LINE_ART_INK_THRESHOLD = 128

    /**
     * Derives a solid-white creature body mask and a bold dark coloring-book outline (outer border
     * plus crisp internal detail lines like eyes, spots, wings, stripes, belly curves) from a
     * rendered RGBA vector creature bitmap.
     */
    fun extractVectorMaskAndOutline(
        argbPixels: IntArray,
        width: Int,
        height: Int,
    ): MaskAndOutlinePixels {
        val total = width * height
        val maskPixels = IntArray(total)
        val outlinePixels = IntArray(total)
        if (width <= 0 || height <= 0 || argbPixels.size < total) {
            return MaskAndOutlinePixels(maskPixels, outlinePixels)
        }

        val interior = BooleanArray(total)
        var interiorCount = 0
        for (i in 0 until total) {
            val alpha = (argbPixels[i] ushr 24) and 0xFF
            if (alpha >= ALPHA_VECTOR_INTERIOR_THRESHOLD) {
                interior[i] = true
                maskPixels[i] = COLOR_WHITE
                interiorCount++
            }
        }
        if (interiorCount == 0) {
            return MaskAndOutlinePixels(maskPixels, outlinePixels)
        }

        val outerRadius = (minOf(width, height) / 145).coerceIn(2, 4)
        val innerRadius = (outerRadius - 1).coerceAtLeast(1)

        // Pass 1: Bold dark outer silhouette stroke along the perimeter of the creature
        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                if (!interior[idx]) continue

                var isBoundary = x < outerRadius ||
                    y < outerRadius ||
                    x >= width - outerRadius ||
                    y >= height - outerRadius

                if (!isBoundary) {
                    loop@ for (dy in -outerRadius..outerRadius) {
                        val ny = y + dy
                        val nRow = ny * width
                        for (dx in -outerRadius..outerRadius) {
                            if (dx * dx + dy * dy > outerRadius * outerRadius + 1) continue
                            if (!interior[nRow + (x + dx)]) {
                                isBoundary = true
                                break@loop
                            }
                        }
                    }
                }

                if (isBoundary) {
                    outlinePixels[idx] = COLOR_OUTLINE_DARK
                }
            }
        }

        // Pass 2: Crisp dark contours for internal color boundaries (eyes, wings, belly, spots)
        // plus preserving genuinely dark solid features like pupils and ink strokes.
        for (y in 1 until height - 1) {
            val rowOffset = y * width
            for (x in 1 until width - 1) {
                val idx = rowOffset + x
                if (!interior[idx]) continue

                val c = argbPixels[idx]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val luma = (r * 299 + g * 587 + b * 114) / 1000
                if (luma <= 72) {
                    outlinePixels[idx] = COLOR_OUTLINE_DARK
                    continue
                }

                val right = argbPixels[idx + 1]
                val down = argbPixels[idx + width]
                val rightInterior = interior[idx + 1]
                val downInterior = interior[idx + width]

                val edgeDiffRight = if (rightInterior) {
                    abs(r - ((right ushr 16) and 0xFF)) +
                        abs(g - ((right ushr 8) and 0xFF)) +
                        abs(b - (right and 0xFF))
                } else {
                    0
                }
                val edgeDiffDown = if (downInterior) {
                    abs(r - ((down ushr 16) and 0xFF)) +
                        abs(g - ((down ushr 8) and 0xFF)) +
                        abs(b - (down and 0xFF))
                } else {
                    0
                }

                if (edgeDiffRight >= 48 || edgeDiffDown >= 48) {
                    for (dy in -innerRadius..innerRadius) {
                        val ny = y + dy
                        if (ny !in 0 until height) continue
                        val nRow = ny * width
                        for (dx in -innerRadius..innerRadius) {
                            val nx = x + dx
                            if (nx !in 0 until width) continue
                            if (dx * dx + dy * dy <= innerRadius * innerRadius + 1 && interior[nRow + nx]) {
                                outlinePixels[nRow + nx] = COLOR_OUTLINE_DARK
                            }
                        }
                    }
                }
            }
        }

        return MaskAndOutlinePixels(
            maskPixels = maskPixels,
            outlinePixels = outlinePixels,
        )
    }

    /**
     * Computes the valid interior coloring region for a custom transparent black line-art PNG:
     * flood-fills exterior transparent pixels from the image border (`BFS` with primitive array
     * queue), then turns every enclosed interior pixel (plus under-line pixels) opaque white.
     */
    fun extractLineArtInteriorMask(
        argbPixels: IntArray,
        width: Int,
        height: Int,
    ): IntArray {
        val total = width * height
        val maskPixels = IntArray(total)
        if (width <= 0 || height <= 0 || argbPixels.size < total) return maskPixels

        val isLineInk = BooleanArray(total)
        var inkCount = 0
        for (i in 0 until total) {
            val c = argbPixels[i]
            val a = (c ushr 24) and 0xFF
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val luma = (r * 299 + g * 587 + b * 114) / 1000
            if (a >= ALPHA_LINE_ART_INK_THRESHOLD && luma < 210) {
                isLineInk[i] = true
                inkCount++
            }
        }

        val exterior = BooleanArray(total)
        val queue = IntArray(total)
        var head = 0
        var tail = 0

        fun enqueueIfSeed(idx: Int) {
            if (!exterior[idx] && !isLineInk[idx]) {
                exterior[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until width) {
            enqueueIfSeed(x)
            enqueueIfSeed((height - 1) * width + x)
        }
        for (y in 0 until height) {
            enqueueIfSeed(y * width)
            enqueueIfSeed(y * width + (width - 1))
        }

        while (head < tail) {
            val idx = queue[head++]
            val x = idx % width
            val y = idx / width
            if (x > 0) enqueueIfSeed(idx - 1)
            if (x + 1 < width) enqueueIfSeed(idx + 1)
            if (y > 0) enqueueIfSeed(idx - width)
            if (y + 1 < height) enqueueIfSeed(idx + width)
        }

        var insideCount = 0
        for (i in 0 until total) {
            if (!exterior[i]) {
                maskPixels[i] = COLOR_WHITE
                insideCount++
            }
        }

        // Guard: if a hand-drawn line-art PNG has a tiny unclosed gap causing BFS to flood most of
        // the interior, fall back cleanly to the bounding-box / dilated ink region so the child can
        // still color safely inside the creature without full-canvas bleed.
        if (inkCount > 0 && insideCount <= (inkCount * 1.15f).toInt()) {
            var minX = width
            var maxX = -1
            var minY = height
            var maxY = -1
            for (y in 0 until height) {
                val row = y * width
                for (x in 0 until width) {
                    if (isLineInk[row + x]) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            if (maxX > minX && maxY > minY) {
                // Scanline horizontal interior fill between leftmost and rightmost ink on each row
                for (y in minY..maxY) {
                    val row = y * width
                    var leftX = -1
                    var rightX = -1
                    for (x in minX..maxX) {
                        if (isLineInk[row + x]) {
                            if (leftX == -1) leftX = x
                            rightX = x
                        }
                    }
                    if (leftX != -1 && rightX >= leftX) {
                        for (x in leftX..rightX) {
                            maskPixels[row + x] = COLOR_WHITE
                        }
                    }
                }
            }
        }

        return maskPixels
    }

    /**
     * Converts any [Bitmap] (including `Bitmap.Config.HARDWARE` returned by Compose
     * `GraphicsLayer.toImageBitmap()` on Android 9+) into a readable software `ARGB_8888`
     * bitmap before calling [Bitmap.getPixels]. Returns `(bitmap, shouldRecycle)`.
     */
    private fun toReadableSoftwareArgbBitmap(rawBmp: Bitmap): Pair<Bitmap, Boolean>? {
        if (rawBmp.config == Bitmap.Config.ARGB_8888) {
            return rawBmp to false
        }
        val softwareCopy = runCatching {
            rawBmp.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull() ?: return null
        return softwareCopy to true
    }

    /**
     * Converts a captured Compose [ImageBitmap] of a vector creature into `(maskBitmap, outlineBitmap)`.
     */
    fun buildVectorMaskAndOutline(source: ImageBitmap): Pair<ImageBitmap, ImageBitmap>? {
        val rawBmp = source.asAndroidBitmap()
        val (readableBmp, shouldRecycle) = toReadableSoftwareArgbBitmap(rawBmp) ?: return null
        return try {
            val w = readableBmp.width.coerceAtLeast(1)
            val h = readableBmp.height.coerceAtLeast(1)
            val pixels = IntArray(w * h)
            readableBmp.getPixels(pixels, 0, w, 0, 0, w, h)

            val extracted = extractVectorMaskAndOutline(pixels, w, h)
            val maskOut = Bitmap.createBitmap(extracted.maskPixels, w, h, Bitmap.Config.ARGB_8888)
            val outlineOut = Bitmap.createBitmap(extracted.outlinePixels, w, h, Bitmap.Config.ARGB_8888)
            maskOut.asImageBitmap() to outlineOut.asImageBitmap()
        } finally {
            if (shouldRecycle) readableBmp.recycle()
        }
    }

    /**
     * Extracts the solid white fillable interior [ImageBitmap] from a black line-art PNG [ImageBitmap].
     */
    fun buildLineArtInteriorMask(lineArt: ImageBitmap): ImageBitmap? {
        val rawBmp = lineArt.asAndroidBitmap()
        val (readableBmp, shouldRecycle) = toReadableSoftwareArgbBitmap(rawBmp) ?: return null
        return try {
            val w = readableBmp.width.coerceAtLeast(1)
            val h = readableBmp.height.coerceAtLeast(1)
            val pixels = IntArray(w * h)
            readableBmp.getPixels(pixels, 0, w, 0, 0, w, h)

            val maskPixels = extractLineArtInteriorMask(pixels, w, h)
            Bitmap.createBitmap(maskPixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
        } finally {
            if (shouldRecycle) readableBmp.recycle()
        }
    }
}
