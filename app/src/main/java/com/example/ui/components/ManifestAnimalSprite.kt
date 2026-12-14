package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.safeCoerceIn
import com.example.model.spritesheet.AnimalSpriteManifestLoader
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Memory-safe PNG/WebP spritesheet cache for assets referenced by `animals_manifest.json`.
 * Automatically downsamples ultra-large sheets (`> 4096px`) via power-of-two `inSampleSize`
 * while keeping frame slicing exact through proportional source-rect calculations.
 */
object AnimalManifestBitmapCache {
    private const val MAX_DECODED_DIMENSION_PX = 4096
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val missingPaths = ConcurrentHashMap.newKeySet<String>()

    fun clear() {
        bitmapCache.clear()
        missingPaths.clear()
    }

    fun hasAsset(context: Context, resolvedAssetPath: String): Boolean {
        if (resolvedAssetPath.isBlank()) return false
        if (bitmapCache.containsKey(resolvedAssetPath)) return true
        if (missingPaths.contains(resolvedAssetPath)) return false
        return loadBitmap(context, resolvedAssetPath) != null
    }

    fun loadBitmap(context: Context, resolvedAssetPath: String): ImageBitmap? {
        if (resolvedAssetPath.isBlank()) return null
        bitmapCache[resolvedAssetPath]?.let { return it }
        if (missingPaths.contains(resolvedAssetPath)) return null

        val decoded = try {
            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.assets.open(resolvedAssetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val rawW = boundsOpts.outWidth
            val rawH = boundsOpts.outHeight
            if (rawW <= 0 || rawH <= 0) {
                null
            } else {
                var sampleSize = 1
                while ((rawW / sampleSize) > MAX_DECODED_DIMENSION_PX ||
                    (rawH / sampleSize) > MAX_DECODED_DIMENSION_PX
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inScaled = false
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.assets.open(resolvedAssetPath).use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)?.asImageBitmap()
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: Throwable) {
            null
        }

        if (decoded != null) {
            bitmapCache[resolvedAssetPath] = decoded
        } else {
            missingPaths.add(resolvedAssetPath)
        }
        return decoded
    }
}

/**
 * Manifest-driven 2D spritesheet renderer with automatic backward-compatible fallback.
 *
 * If [animalId] / [state] is not registered in `assets/animals/animals_manifest.json` or its
 * spritesheet binary cannot be loaded, [fallbackContent] is rendered immediately so existing
 * hardcoded controllers/assets remain unaffected.
 */
@Composable
fun ManifestAnimalSprite(
    animalId: String,
    state: String,
    modifier: Modifier = Modifier,
    faceRight: Boolean = true,
    animate: Boolean = true,
    speedMultiplier: Float = 1f,
    fillRatio: Float = 0.96f,
    fallbackState: String? = "idle",
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val manifest = remember(context) {
        AnimalSpriteManifestLoader.loadFromAssets(context)
    }
    val clip = remember(manifest, animalId, state, fallbackState) {
        AnimalSpriteManifestLoader.resolveOrFallback(
            manifest = manifest,
            animalId = animalId,
            state = state,
            fallbackState = fallbackState,
            hasSheetAsset = { resolvedPath ->
                AnimalManifestBitmapCache.hasAsset(context, resolvedPath)
            },
        )
    }
    val bitmap = remember(context, clip) {
        clip?.let {
            AnimalManifestBitmapCache.loadBitmap(
                context = context,
                resolvedAssetPath = it.resolveAndroidAssetPath(),
            )
        }
    }

    if (clip == null || bitmap == null) {
        fallbackContent()
        return
    }

    var elapsedSec by remember(clip) { mutableFloatStateOf(0f) }
    val latestSpeed by rememberUpdatedState(speedMultiplier)

    LaunchedEffect(animate, clip) {
        if (!animate) {
            elapsedSec = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).safeCoerceIn(0f, 0.08f)
                    val safeSpeed = if (latestSpeed.isFinite()) {
                        latestSpeed.safeCoerceIn(0.25f, 3.0f)
                    } else {
                        1f
                    }
                    elapsedSec += dt * safeSpeed
                }
                lastNanos = nowNanos
            }
        }
    }

    Canvas(modifier = modifier) {
        if (size.width <= 1f || size.height <= 1f) return@Canvas

        val frameIndex = clip.frameIndexAt(elapsedSec)
        val src = clip.computeFrameSourceRect(
            frameIndex = frameIndex,
            sheetWidthPx = bitmap.width,
            sheetHeightPx = bitmap.height,
        )
        val safePivot = clip.pivot.sanitized()
        val anchorX = size.width * safePivot.x
        val anchorY = size.height * safePivot.y
        val dst = clip.computePivotAnchoredDstRect(
            canvasWidthPx = size.width,
            canvasHeightPx = size.height,
            cellWidthPx = src.width,
            cellHeightPx = src.height,
            anchorX = anchorX,
            anchorY = anchorY,
            fillRatio = fillRatio,
        )
        if (dst.width <= 0 || dst.height <= 0) return@Canvas

        val shouldFlipX = faceRight != clip.facingRight
        val nativeRotationDeg = clip.nativeRotationDeg()
        val needsTransform = shouldFlipX || kotlin.math.abs(nativeRotationDeg) > 0.01f
        if (needsTransform) {
            withTransform({
                if (shouldFlipX) {
                    scale(
                        scaleX = -1f,
                        scaleY = 1f,
                        pivot = Offset(anchorX, anchorY),
                    )
                }
                if (kotlin.math.abs(nativeRotationDeg) > 0.01f) {
                    rotate(
                        degrees = nativeRotationDeg,
                        pivot = Offset(anchorX, anchorY),
                    )
                }
            }) {
                drawImage(
                    image = bitmap,
                    srcOffset = IntOffset(src.x, src.y),
                    srcSize = IntSize(src.width, src.height),
                    dstOffset = IntOffset(dst.x, dst.y),
                    dstSize = IntSize(dst.width, dst.height),
                    filterQuality = FilterQuality.High,
                )
            }
        } else {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset(src.x, src.y),
                srcSize = IntSize(src.width, src.height),
                dstOffset = IntOffset(dst.x, dst.y),
                dstSize = IntSize(dst.width, dst.height),
                filterQuality = FilterQuality.High,
            )
        }
    }
}
