package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.BoarAnimationState
import com.example.model.BoarCanvasController
import com.example.model.BoarSpriteAssetsConfig
import com.example.model.BoarSpriteSheetSpec
import com.example.model.BoarTargetMode
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Memory-cached RGBA PNG loader for `/assets/boar/walk.png` and `/assets/boar/attack.png`.
 */
object BoarAssetCache {
    private const val MAX_DECODED_DIMENSION_PX = 2048
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val missingPaths = ConcurrentHashMap.newKeySet<String>()

    fun loadForSpec(context: Context, spec: BoarSpriteSheetSpec): ImageBitmap? =
        loadBitmap(context, spec.assetPath)

    fun hasAssets(context: Context): Boolean {
        val walkOk = loadBitmap(context, BoarSpriteAssetsConfig.WALK_ASSET_PATH) != null
        val attackOk = loadBitmap(context, BoarSpriteAssetsConfig.ATTACK_ASSET_PATH) != null
        return walkOk && attackOk
    }

    fun loadBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        if (missingPaths.contains(assetPath)) return null
        val relative = BoarSpriteAssetsConfig.resolveAndroidAssetPath(assetPath)
        val decoded = try {
            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.assets.open(relative).use { stream ->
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
                context.assets.open(relative).use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)?.asImageBitmap()
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: Throwable) {
            null
        }
        if (decoded != null) {
            bitmapCache[assetPath] = decoded
        } else {
            missingPaths.add(assetPath)
        }
        return decoded
    }
}

/**
 * Renders the animated Canvas wild boar using:
 * - `/assets/boar/walk.png` (2 cols x 5 rows = 10 frames @ 18 FPS walking / 22 FPS fleeing)
 * - `/assets/boar/attack.png` (2 cols x 4 rows = 7 active frames: full 7-frame strike @ 24 FPS
 *   followed by 2-cycle `[1x1, 4x1]` breathing rest @ 4 FPS, then repeating seamlessly).
 */
@Composable
fun BoarSpritesheetSprite(
    targetMode: BoarTargetMode,
    facingRight: Boolean,
    modifier: Modifier = Modifier,
    isPaused: Boolean = false,
    fallbackContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val devicePixelRatio = density.density.coerceAtLeast(1f)

    var playback by remember {
        mutableStateOf(BoarCanvasController.initialStateFor(targetMode))
    }

    val effectivePlayback = BoarCanvasController.transitionTo(playback, targetMode)
    val activeSpec = BoarSpriteAssetsConfig.specFor(effectivePlayback.state)

    // Pre-cache both walk and attack sheets on first mount so walk -> attack transitions never hitch
    val sheet = remember(activeSpec.assetPath, context) {
        BoarAssetCache.loadBitmap(context, BoarSpriteAssetsConfig.WALK_ASSET_PATH)
        BoarAssetCache.loadBitmap(context, BoarSpriteAssetsConfig.ATTACK_ASSET_PATH)
        BoarAssetCache.loadForSpec(context, activeSpec)
    }
    if (sheet == null) {
        fallbackContent?.invoke()
        return
    }

    LaunchedEffect(targetMode, isPaused) {
        playback = BoarCanvasController.transitionTo(playback, targetMode)
        if (targetMode == BoarTargetMode.STOPPED) {
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L && !isPaused) {
                    val dtMs = ((frameNs - lastNs) / 1_000_000f).coerceIn(0f, 100f)
                    playback = BoarCanvasController.step(playback, dtMs)
                }
                lastNs = frameNs
            }
        }
    }

    Canvas(modifier = modifier) {
        val spec = BoarSpriteAssetsConfig.specFor(effectivePlayback.state)
        val srcRect = BoarCanvasController.computeFrameSourceRect(
            frameIndex = effectivePlayback.currentFrame,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = spec.columns,
            rows = spec.rows,
            totalFrames = spec.totalFrames,
        )
        val (drawW, drawH) = BoarCanvasController.computeBodyMatchedDrawSizePx(
            visualSizePx = size.minDimension.coerceAtLeast(devicePixelRatio),
            cellWidthPx = srcRect.width,
            cellHeightPx = srcRect.height,
            state = effectivePlayback.state,
        )
        val dstRect = BoarCanvasController.computeBottomCenterDstRect(
            canvasWidthPx = size.width,
            canvasHeightPx = size.height,
            drawWidthPx = drawW,
            drawHeightPx = drawH,
            footPadFraction = BoarCanvasController.footPadFractionFor(effectivePlayback.state),
        )

        val pivotX = dstRect.left + dstRect.width * 0.5f
        val pivotY = (dstRect.top + dstRect.height).toFloat()
        val shouldFlipHorizontally = facingRight != spec.spritesheetFacesRight

        withTransform({
            if (shouldFlipHorizontally) {
                scale(
                    scaleX = -1f,
                    scaleY = 1f,
                    pivot = Offset(pivotX, pivotY),
                )
            }
        }) {
            drawImage(
                image = sheet,
                srcOffset = IntOffset(srcRect.x, srcRect.y),
                srcSize = IntSize(srcRect.width, srcRect.height),
                dstOffset = IntOffset(dstRect.left, dstRect.top),
                dstSize = IntSize(dstRect.width, dstRect.height),
                filterQuality = FilterQuality.High,
            )
        }

        // Subtle bark chips flaking off the trunk during upward tusk-grinding strokes
        val isGrindingStroke = effectivePlayback.state == BoarAnimationState.ATTACKING &&
            effectivePlayback.currentFrame in BoarCanvasController.ATTACK_GRIND_SPARK_FRAMES
        if (isGrindingStroke) {
            val tuskX = if (facingRight) dstRect.left + dstRect.width * 0.92f else dstRect.left + dstRect.width * 0.08f
            val tuskY = dstRect.top + dstRect.height * 0.30f
            val chipR = (drawH * 0.036f).coerceIn(2.0f, 5.0f)
            val dir = if (facingRight) 1f else -1f
            drawCircle(Color(0xFFD7A062), chipR, Offset(tuskX + dir * chipR * 0.6f, tuskY - chipR * 1.9f))
            drawCircle(Color(0xFFA67449), chipR * 0.85f, Offset(tuskX + dir * chipR * 1.3f, tuskY + chipR * 1.2f))
        }
    }
}
