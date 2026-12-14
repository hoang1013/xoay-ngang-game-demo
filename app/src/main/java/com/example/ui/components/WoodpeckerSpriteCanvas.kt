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
import com.example.model.WoodpeckerAnimationState
import com.example.model.WoodpeckerCanvasController
import com.example.model.WoodpeckerSpriteAssetsConfig
import com.example.model.WoodpeckerSpriteSheetSpec
import com.example.model.WoodpeckerTargetMode
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Memory-cached RGBA PNG loader for `/assets/gokien/fly.png` and `/assets/gokien/knock.png`.
 */
object WoodpeckerAssetCache {
    private const val MAX_DECODED_DIMENSION_PX = 2048
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val missingPaths = ConcurrentHashMap.newKeySet<String>()

    fun loadForSpec(context: Context, spec: WoodpeckerSpriteSheetSpec): ImageBitmap? {
        loadBitmap(context, spec.assetPath)?.let { return it }
        for (alt in spec.alternateAssetPaths) {
            loadBitmap(context, alt)?.let { return it }
        }
        return null
    }

    fun hasAssets(context: Context): Boolean {
        val flyOk = loadForSpec(context, WoodpeckerSpriteAssetsConfig.specFor(WoodpeckerAnimationState.FLYING)) != null
        val knockOk = loadForSpec(context, WoodpeckerSpriteAssetsConfig.specFor(WoodpeckerAnimationState.START_KNOCKING)) != null
        return flyOk && knockOk
    }

    fun loadBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        if (missingPaths.contains(assetPath)) return null
        val relative = WoodpeckerSpriteAssetsConfig.resolveAndroidAssetPath(assetPath)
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
 * Renders the animated Canvas woodpecker using `/assets/gokien/fly.png` (2x2 @ 21 FPS)
 * and `/assets/gokien/knock.png` (3x2 @ 20 FPS: 6-frame start -> 3-frame continuous 2x1/2x2/2x3 loop,
 * stopping cleanly at `1x1` frame 0).
 */
@Composable
fun WoodpeckerSpritesheetSprite(
    targetMode: WoodpeckerTargetMode,
    facingRight: Boolean,
    modifier: Modifier = Modifier,
    isPaused: Boolean = false,
    anchorBottomCenter: Boolean = false,
    guardianAuraPulse: Float = 0f,
    showGuardianHalo: Boolean = false,
    fallbackContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val devicePixelRatio = density.density.coerceAtLeast(1f)

    var playback by remember {
        mutableStateOf(WoodpeckerCanvasController.initialStateFor(targetMode))
    }

    val effectivePlayback = WoodpeckerCanvasController.transitionTo(playback, targetMode)

    val activeSpec = WoodpeckerSpriteAssetsConfig.specFor(effectivePlayback.state)
    val sheet = remember(activeSpec.assetPath, context) {
        WoodpeckerAssetCache.loadForSpec(context, activeSpec)
    }
    if (sheet == null) {
        fallbackContent?.invoke()
        return
    }

    LaunchedEffect(targetMode, isPaused) {
        playback = WoodpeckerCanvasController.transitionTo(playback, targetMode)
        if (targetMode == WoodpeckerTargetMode.STOPPED) {
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L && !isPaused) {
                    val dtMs = ((frameNs - lastNs) / 1_000_000f).coerceIn(0f, 100f)
                    playback = WoodpeckerCanvasController.step(playback, dtMs)
                }
                lastNs = frameNs
            }
        }
    }

    Canvas(modifier = modifier) {
        val spec = WoodpeckerSpriteAssetsConfig.specFor(effectivePlayback.state)
        val srcRect = WoodpeckerCanvasController.computeFrameSourceRect(
            frameIndex = effectivePlayback.currentFrame,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = spec.columns,
            rows = spec.rows,
        )
        val (drawW, drawH) = WoodpeckerCanvasController.computeHeightMatchedDrawSizePx(
            visualSizePx = size.minDimension.coerceAtLeast(devicePixelRatio),
            cellWidthPx = srcRect.width,
            cellHeightPx = srcRect.height,
            heightRatio = 0.96f,
        )
        val centerX = size.width * 0.5f
        val centerY = if (anchorBottomCenter) {
            size.height - drawH * 0.48f
        } else {
            size.height * 0.5f
        }
        val dstRect = WoodpeckerCanvasController.computeCenteredDstRect(
            centerXPx = centerX,
            centerYPx = centerY,
            drawWidthPx = drawW,
            drawHeightPx = drawH,
        )

        // Optional protective emerald halo for the tamed guardian woodpecker at the tree root
        if (showGuardianHalo) {
            val haloR = size.minDimension * (0.44f + guardianAuraPulse.coerceIn(0f, 1f) * 0.14f)
            drawCircle(
                color = Color(0xFF69F0AE).copy(alpha = 0.22f + guardianAuraPulse.coerceIn(0f, 1f) * 0.28f),
                radius = haloR,
                center = Offset(centerX, centerY),
            )
        }

        val shouldFlipHorizontally = facingRight != spec.spritesheetFacesRight
        withTransform({
            if (shouldFlipHorizontally) {
                scale(
                    scaleX = -1f,
                    scaleY = 1f,
                    pivot = Offset(centerX, centerY),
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

        // Subtle woodchip sparks emitted right at the beak tip on the strike frame (2x1 = frame 3)
        val isStrikeFrame = (effectivePlayback.state == WoodpeckerAnimationState.START_KNOCKING ||
            effectivePlayback.state == WoodpeckerAnimationState.CONTINUOUS_KNOCKING) &&
            effectivePlayback.currentFrame == WoodpeckerCanvasController.KNOCK_LOOP_START_FRAME
        if (isStrikeFrame) {
            val beakX = if (facingRight) dstRect.left + dstRect.width * 0.96f else dstRect.left + dstRect.width * 0.04f
            val beakY = dstRect.top + dstRect.height * 0.34f
            val chipR = (drawH * 0.045f).coerceIn(2.2f, 5.5f)
            val dir = if (facingRight) 1f else -1f
            drawCircle(Color(0xFFD7A062), chipR, Offset(beakX - dir * chipR * 0.8f, beakY - chipR * 2.1f))
            drawCircle(Color(0xFFC48A4D), chipR * 0.82f, Offset(beakX - dir * chipR * 0.4f, beakY + chipR * 1.9f))
        }
    }
}
