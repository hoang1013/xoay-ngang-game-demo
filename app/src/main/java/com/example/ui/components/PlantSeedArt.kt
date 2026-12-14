package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.planting.PlantSeedType
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Memory-cached RGBA PNG asset loader for `/assets/plants/...` icons & spritesheets.
 * Automatically picks up graphic spritesheets when added later without changing UI code.
 */
object PlantAssetCache {
    private const val MAX_DECODED_DIMENSION_PX = 2048
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val missingPaths = ConcurrentHashMap.newKeySet<String>()

    fun hasAsset(context: Context, relativePath: String): Boolean {
        if (bitmapCache.containsKey(relativePath)) return true
        if (missingPaths.contains(relativePath)) return false
        return loadBitmap(context, relativePath) != null
    }

    fun loadBitmap(context: Context, relativePath: String): ImageBitmap? {
        bitmapCache[relativePath]?.let { return it }
        if (missingPaths.contains(relativePath)) return null
        val clean = relativePath.trimStart('/')
        val decoded = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(clean).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) {
                null
            } else {
                var sampleSize = 1
                while ((srcW / sampleSize) > MAX_DECODED_DIMENSION_PX ||
                    (srcH / sampleSize) > MAX_DECODED_DIMENSION_PX
                ) {
                    sampleSize *= 2
                }
                context.assets.open(clean).use { stream ->
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: Throwable) {
            null
        }
        if (decoded != null) {
            bitmapCache[relativePath] = decoded
        } else {
            missingPaths.add(relativePath)
        }
        return decoded
    }
}

fun plantSeedAccentColor(seedType: PlantSeedType): Color = when (seedType) {
    PlantSeedType.WOOD_SHELF_MUSHROOM -> Color(0xFFD68438)
    PlantSeedType.CLIMBING_VINE -> Color(0xFF19A96A)
    PlantSeedType.MEADOW_FLOWER -> Color(0xFFEC5B8E)
    PlantSeedType.REED_GRASS -> Color(0xFFD3A64A)
    PlantSeedType.MEADOW_DANDELION -> Color(0xFF7CB342)
}

@Composable
fun PlantSeedIcon(
    seedType: PlantSeedType,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val customIcon = remember(seedType, context) {
        PlantAssetCache.loadBitmap(context, seedType.seedIconAssetPath)
    }

    Canvas(modifier = modifier) {
        if (!size.isSafeCanvasSize()) return@Canvas
        if (customIcon != null) {
            val side = minOf(size.width, size.height).roundToInt().coerceAtLeast(1)
            val left = ((size.width - side) * 0.5f).roundToInt()
            val top = ((size.height - side) * 0.5f).roundToInt()
            drawImage(
                image = customIcon,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(side, side),
                filterQuality = FilterQuality.High,
            )
            return@Canvas
        }

        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val r = minOf(size.width, size.height) * 0.38f
        when (seedType) {
            PlantSeedType.WOOD_SHELF_MUSHROOM -> drawMushroomSeedIcon(center, r)
            PlantSeedType.CLIMBING_VINE -> drawVineSeedIcon(center, r)
            PlantSeedType.MEADOW_FLOWER -> drawMeadowFlowerSeedIcon(center, r)
            PlantSeedType.REED_GRASS -> drawReedGrassSeedIcon(center, r)
            PlantSeedType.MEADOW_DANDELION -> drawDandelionSeedIcon(center, r)
        }
    }
}

private fun DrawScope.drawMushroomSeedIcon(center: Offset, r: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66FFE082), Color.Transparent),
            center = center,
            radius = r * 1.45f,
        ),
        radius = r * 1.45f,
        center = center,
    )
    val pod = Path().apply {
        moveTo(center.x - r * 0.42f, center.y)
        cubicTo(center.x - r * 0.56f, center.y + r * 0.54f, center.x - r * 0.24f, center.y + r * 0.85f, center.x, center.y + r * 0.86f)
        cubicTo(center.x + r * 0.24f, center.y + r * 0.85f, center.x + r * 0.56f, center.y + r * 0.54f, center.x + r * 0.42f, center.y)
        close()
    }
    drawPath(pod, Color(0xFFF3D59B), style = Fill)
    drawPath(pod, Color(0xFF5C3518), style = Stroke(width = r * 0.12f, join = StrokeJoin.Round))

    val cap = Path().apply {
        moveTo(center.x - r * 0.88f, center.y + r * 0.02f)
        cubicTo(center.x - r * 0.82f, center.y - r * 0.72f, center.x - r * 0.26f, center.y - r * 0.90f, center.x, center.y - r * 0.90f)
        cubicTo(center.x + r * 0.26f, center.y - r * 0.90f, center.x + r * 0.82f, center.y - r * 0.72f, center.x + r * 0.88f, center.y + r * 0.02f)
        cubicTo(center.x + r * 0.40f, center.y + r * 0.20f, center.x - r * 0.40f, center.y + r * 0.20f, center.x - r * 0.88f, center.y + r * 0.02f)
        close()
    }
    drawPath(cap, Color(0xFFC7783A), style = Fill)
    drawPath(cap, Color(0xFF522A10), style = Stroke(width = r * 0.12f, join = StrokeJoin.Round))
    drawOval(Color(0xFFFFE5B2), topLeft = Offset(center.x - r * 0.42f, center.y - r * 0.65f), size = Size(r * 0.34f, r * 0.18f))
}

private fun DrawScope.drawVineSeedIcon(center: Offset, r: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x669AD94B), Color.Transparent),
            center = center,
            radius = r * 1.45f,
        ),
        radius = r * 1.45f,
        center = center,
    )
    val tendrilL = Path().apply {
        moveTo(center.x, center.y - r * 0.70f)
        cubicTo(center.x - r * 0.30f, center.y - r * 1.05f, center.x - r * 0.78f, center.y - r * 0.98f, center.x - r * 0.56f, center.y - r * 0.68f)
    }
    val tendrilR = Path().apply {
        moveTo(center.x, center.y - r * 0.70f)
        cubicTo(center.x + r * 0.30f, center.y - r * 1.12f, center.x + r * 0.76f, center.y - r * 1.00f, center.x + r * 0.54f, center.y - r * 0.70f)
    }
    drawPath(tendrilL, Color(0xFF5DAE2F), style = Stroke(width = r * 0.14f, cap = StrokeCap.Round))
    drawPath(tendrilR, Color(0xFF8BE04B), style = Stroke(width = r * 0.14f, cap = StrokeCap.Round))

    val body = Path().apply {
        moveTo(center.x, center.y - r * 0.76f)
        cubicTo(center.x + r * 0.62f, center.y - r * 0.16f, center.x + r * 0.80f, center.y + r * 0.60f, center.x, center.y + r * 0.86f)
        cubicTo(center.x - r * 0.80f, center.y + r * 0.60f, center.x - r * 0.62f, center.y - r * 0.16f, center.x, center.y - r * 0.76f)
        close()
    }
    drawPath(body, Color(0xFF19A96A), style = Fill)
    drawPath(body, Color(0xFF0B4E33), style = Stroke(width = r * 0.12f, join = StrokeJoin.Round))
    drawCircle(Color(0xFFC6FFE2), radius = r * 0.16f, center = Offset(center.x - r * 0.18f, center.y + r * 0.08f))
}

private fun DrawScope.drawMeadowFlowerSeedIcon(center: Offset, r: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66FF9EC0), Color.Transparent),
            center = center,
            radius = r * 1.45f,
        ),
        radius = r * 1.45f,
        center = center,
    )
    // Little green seed cradle leaves
    val leafL = Path().apply {
        moveTo(center.x, center.y + r * 0.78f)
        quadraticTo(center.x - r * 0.74f, center.y + r * 0.62f, center.x - r * 0.68f, center.y + r * 0.14f)
        quadraticTo(center.x - r * 0.22f, center.y + r * 0.34f, center.x, center.y + r * 0.78f)
    }
    val leafR = Path().apply {
        moveTo(center.x, center.y + r * 0.78f)
        quadraticTo(center.x + r * 0.74f, center.y + r * 0.62f, center.x + r * 0.68f, center.y + r * 0.14f)
        quadraticTo(center.x + r * 0.22f, center.y + r * 0.34f, center.x, center.y + r * 0.78f)
    }
    drawPath(leafL, Color(0xFF4CAF50), style = Fill)
    drawPath(leafR, Color(0xFF66BB6A), style = Fill)

    // 5-petal pastel pink blossom crowning the seed
    val flowerCenter = Offset(center.x, center.y - r * 0.10f)
    for (i in 0 until 5) {
        val angle = (i * 2.0 * PI / 5.0 - PI / 2.0).toFloat()
        val px = flowerCenter.x + cos(angle) * r * 0.38f
        val py = flowerCenter.y + sin(angle) * r * 0.38f
        drawCircle(Color(0xFFFF7DA8), radius = r * 0.30f, center = Offset(px, py))
    }
    drawCircle(Color(0xFFFFE066), radius = r * 0.24f, center = flowerCenter)
    drawCircle(Color(0xFFF59E0B), radius = r * 0.24f, center = flowerCenter, style = Stroke(width = r * 0.08f))
}

private fun DrawScope.drawReedGrassSeedIcon(center: Offset, r: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66FFE49C), Color.Transparent),
            center = center,
            radius = r * 1.45f,
        ),
        radius = r * 1.45f,
        center = center,
    )
    // Slender reed stem + two grass blades
    drawLine(
        color = Color(0xFF4C8E3A),
        start = Offset(center.x - r * 0.12f, center.y + r * 0.86f),
        end = Offset(center.x + r * 0.18f, center.y - r * 0.65f),
        strokeWidth = r * 0.13f,
        cap = StrokeCap.Round,
    )
    val blade = Path().apply {
        moveTo(center.x - r * 0.10f, center.y + r * 0.82f)
        quadraticTo(center.x - r * 0.66f, center.y + r * 0.35f, center.x - r * 0.54f, center.y - r * 0.06f)
        quadraticTo(center.x - r * 0.28f, center.y + r * 0.36f, center.x - r * 0.08f, center.y + r * 0.82f)
    }
    drawPath(blade, Color(0xFF68B647), style = Fill)

    // Soft feathery cream-golden reed plume
    val plumeCenter = Offset(center.x + r * 0.18f, center.y - r * 0.38f)
    drawOval(
        color = Color(0xFFFFE8B0),
        topLeft = Offset(plumeCenter.x - r * 0.34f, plumeCenter.y - r * 0.56f),
        size = Size(r * 0.68f, r * 1.02f),
    )
    drawOval(
        color = Color(0xFFD5A956),
        topLeft = Offset(plumeCenter.x - r * 0.34f, plumeCenter.y - r * 0.56f),
        size = Size(r * 0.68f, r * 1.02f),
        style = Stroke(width = r * 0.09f),
    )
    drawOval(
        color = Color(0xFFFFFAEB),
        topLeft = Offset(plumeCenter.x - r * 0.16f, plumeCenter.y - r * 0.38f),
        size = Size(r * 0.28f, r * 0.56f),
    )
}

private fun DrawScope.drawDandelionSeedIcon(center: Offset, r: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x66FFFFFF), Color.Transparent),
            center = center,
            radius = r * 1.45f,
        ),
        radius = r * 1.45f,
        center = center,
    )
    // Delicate green stem
    drawLine(
        color = Color(0xFF5FA83C),
        start = Offset(center.x, center.y + r * 0.86f),
        end = Offset(center.x, center.y - r * 0.08f),
        strokeWidth = r * 0.13f,
        cap = StrokeCap.Round,
    )
    // Fluffy white puffball spokes + soft ring
    val puffCenter = Offset(center.x, center.y - r * 0.22f)
    drawCircle(Color(0xFFF6F9F2), radius = r * 0.56f, center = puffCenter)
    drawCircle(Color(0xFFB5C7A8), radius = r * 0.56f, center = puffCenter, style = Stroke(width = r * 0.08f))
    for (i in 0 until 8) {
        val a = (i * 2.0 * PI / 8.0).toFloat()
        val tx = puffCenter.x + cos(a) * r * 0.50f
        val ty = puffCenter.y + sin(a) * r * 0.50f
        drawLine(Color(0xFF8AA87C), puffCenter, Offset(tx, ty), strokeWidth = r * 0.06f, cap = StrokeCap.Round)
        drawCircle(Color.White, radius = r * 0.10f, center = Offset(tx, ty))
    }
    drawCircle(Color(0xFFAED581), radius = r * 0.16f, center = puffCenter)
}
