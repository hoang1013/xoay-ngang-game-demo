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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.FrogAnimationState
import com.example.model.FrogCanvasController
import com.example.model.FrogSpriteAssetsConfig
import com.example.model.FrogVariant
import com.example.model.FrogWaterClipMode
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Memory-safe RGBA PNG spritesheet loader for `/assets/Frog/...` assets.
 * Automatically downsamples ultra-large sheets (e.g. `4096x4096` -> `2048x2048` via `inSampleSize = 2`)
 * so Android GPU texture limits and heap budgets stay well within safe bounds while remaining crisp
 * across all camera zoom levels.
 */
object FrogAssetCache {
    private const val MAX_DECODED_DIMENSION_PX = 2048
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val missingPaths = ConcurrentHashMap.newKeySet<String>()

    fun hasAsset(context: Context, assetPath: String): Boolean {
        if (bitmapCache.containsKey(assetPath)) return true
        if (missingPaths.contains(assetPath)) return false
        return loadBitmap(context, assetPath) != null
    }

    fun loadBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        if (missingPaths.contains(assetPath)) return null
        val relative = FrogSpriteAssetsConfig.resolveAndroidAssetPath(assetPath)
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

/** Warm reddish-orange ColorFilter tint used when a default green frog enters angry duel mode. */
private val AngryFrogColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.55f, 0.85f, 0.05f, 0f, 34f,
            0.12f, 0.42f, 0.05f, 0f, -8f,
            0.04f, 0.08f, 0.35f, 0f, -12f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Vivid crimson red overlay for Red Mad Frog (Ếch điên đỏ) — keeps eyes white and outlines crisp. */
private val RedMadFrogColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.15f, 0.96f, -0.10f, 0f, 20f,
            0.60f, -0.12f, 0.48f, 0f, -4f,
            0.40f, -0.14f, 0.72f, 0f, -6f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Blazing scarlet red overlay when Red Mad Frog enters Speed Bug-Eating Mini-Game. */
private val RedMadMinigameFrogColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.12f, 1.12f, -0.12f, 0f, 34f,
            0.54f, -0.16f, 0.48f, 0f, -10f,
            0.36f, -0.18f, 0.68f, 0f, -12f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Bright sunny golden-yellow overlay for Yellow Tree Frog (Nhái vàng). */
private val YellowTreeFrogColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.18f, 1.06f, -0.18f, 0f, 20f,
            0.12f, 0.98f, -0.10f, 0f, 10f,
            0.45f, -0.32f, 0.85f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Rich royal purple overlay for Purple Giant Toad (Cóc đại tím). */
private val PurpleToadFrogColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.28f, 0.68f, 0.04f, 0f, 12f,
            0.58f, -0.10f, 0.52f, 0f, -4f,
            0.12f, 0.88f, 0.04f, 0f, 18f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/** Fierce glowing magenta-violet overlay when Purple Giant Toad is provoked into rampage. */
private val PurpleToadRampageColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.26f, 0.88f, 0.02f, 0f, 24f,
            0.50f, -0.14f, 0.48f, 0f, -10f,
            0.10f, 0.96f, 0.04f, 0f, 28f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private fun frogVariantColorFilter(
    variant: FrogVariant,
    isAngry: Boolean,
    isToadRampaging: Boolean,
): ColorFilter? = when (variant) {
    FrogVariant.GREEN_DEFAULT -> if (isAngry) AngryFrogColorFilter else null
    FrogVariant.RED_MAD -> if (isAngry) RedMadMinigameFrogColorFilter else RedMadFrogColorFilter
    FrogVariant.YELLOW_TREE -> YellowTreeFrogColorFilter
    FrogVariant.PURPLE_GIANT_TOAD -> if (isToadRampaging || isAngry) PurpleToadRampageColorFilter else PurpleToadFrogColorFilter
}

/** Public-within-module ColorFilter lookup so the Creature Journal matches in-world frog variant tints 1:1. */
internal fun frogVariantJournalColorFilter(variant: FrogVariant): ColorFilter? =
    frogVariantColorFilter(variant = variant, isAngry = false, isToadRampaging = false)

/**
 * Renders an animated Canvas frog from `/assets/Frog/Jump.png` (5x5 = 25 frames):
 * - **IDLE:** loops frames `0, 1, 2` (`1x1`, `2x1`, `3x1`) at exact **3 FPS** via millisecond Delta-Time (`dtMs`).
 * - **SWIMMING:** loops frames `0..4` (`1x1..1x5`) at **6 FPS** with the lower 50% of the frog body
 *   clipped underwater so only the head pokes cleanly above the waterline.
 * - **JUMPING:** synced directly to `hopProgress` (46 FPS for small hops); when jumping out of water
 *   (`EMERGING_FROM_WATER`) stays half-clipped until frame 10 (`2x5`, index 9) and smoothly reveals
 *   the full body; when jumping into water (`SUBMERGING_INTO_WATER`) progressively clips the lower
 *   half starting at frame 17 (`4x2`, index 16).
 * - **AIMING:** holds focused squinted crouch frame `3` (`4x1`) during 1s pre-aim pause.
 */
@Composable
fun FrogSpritesheetSprite(
    isHopping: Boolean,
    hopProgress: Float,
    isLarge: Boolean,
    facingRight: Boolean,
    visualSizePx: Float,
    modifier: Modifier = Modifier,
    isAngry: Boolean = false,
    isPreparingAim: Boolean = false,
    isSwimming: Boolean = false,
    waterClipMode: FrogWaterClipMode = FrogWaterClipMode.NONE,
    swimPhase: Float = 0f,
    isPaused: Boolean = false,
    extraScale: Float = 1f,
    variant: FrogVariant = FrogVariant.GREEN_DEFAULT,
    isToadRampaging: Boolean = false,
    peekClipFraction: Float = 0f,
    fallbackContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val devicePixelRatio = density.density.coerceAtLeast(1f)

    val animState = when {
        isHopping -> FrogAnimationState.JUMPING
        isSwimming -> FrogAnimationState.SWIMMING
        isPreparingAim -> FrogAnimationState.AIMING
        else -> FrogAnimationState.IDLE
    }

    val customAvailability = remember(context) {
        mapOf(
            FrogAnimationState.IDLE to FrogAssetCache.hasAsset(
                context,
                FrogSpriteAssetsConfig.specFor(FrogAnimationState.IDLE).assetPath,
            ),
            FrogAnimationState.JUMPING to FrogAssetCache.hasAsset(
                context,
                FrogSpriteAssetsConfig.specFor(FrogAnimationState.JUMPING).assetPath,
            ),
            FrogAnimationState.AIMING to FrogAssetCache.hasAsset(
                context,
                FrogSpriteAssetsConfig.specFor(FrogAnimationState.AIMING).assetPath,
            ),
            FrogAnimationState.SWIMMING to FrogAssetCache.hasAsset(
                context,
                FrogSpriteAssetsConfig.specFor(FrogAnimationState.SWIMMING).assetPath,
            ),
        )
    }

    val spec = FrogSpriteAssetsConfig.specFor(animState)
    val hasCustom = customAvailability[animState] == true
    val resolvedPath = spec.effectivePath(hasCustom)
    val sheet = remember(resolvedPath, context) {
        FrogAssetCache.loadBitmap(context, resolvedPath)
    }
    if (sheet == null) {
        fallbackContent?.invoke()
        return
    }

    var loopFrame by remember { mutableStateOf(0) }
    var loopAccumMs by remember { mutableStateOf(0f) }

    LaunchedEffect(animState, hasCustom, isPaused) {
        if (animState != FrogAnimationState.IDLE && animState != FrogAnimationState.SWIMMING) {
            return@LaunchedEffect
        }
        val startF = spec.effectiveStartFrame(hasCustom)
        val endF = spec.effectiveEndFrame(hasCustom)
        val fps = spec.effectiveFps(hasCustom)
        if (loopFrame !in startF..endF) {
            loopFrame = startF
            loopAccumMs = 0f
        }
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L && !isPaused) {
                    val dtMs = ((frameNs - lastNs) / 1_000_000f).coerceIn(0f, 100f)
                    val stepped = FrogCanvasController.stepIdleFrame(
                        currentFrame = loopFrame,
                        accumulatorMs = loopAccumMs,
                        dtMs = dtMs,
                        startFrame = startF,
                        endFrame = endF,
                        fps = fps,
                    )
                    loopFrame = stepped.first
                    loopAccumMs = stepped.second
                }
                lastNs = frameNs
            }
        }
    }

    val columns = spec.effectiveColumns(hasCustom)
    val rows = spec.effectiveRows(hasCustom)
    val totalFrames = spec.effectiveTotalFrames(hasCustom)
    val footBaseline = spec.effectiveFootBaselineFraction(hasCustom)
    val facesRightInSheet = spec.effectiveFacesRight(hasCustom)

    val activeFrame = when (animState) {
        FrogAnimationState.JUMPING -> FrogCanvasController.jumpFrameForProgress(
            hopProgress = hopProgress,
            totalFrames = totalFrames,
        )
        FrogAnimationState.AIMING -> spec.effectiveStartFrame(hasCustom)
        FrogAnimationState.IDLE, FrogAnimationState.SWIMMING -> loopFrame.coerceIn(
            spec.effectiveStartFrame(hasCustom),
            spec.effectiveEndFrame(hasCustom),
        )
    }

    val effectiveWaterClipMode = if (isSwimming && waterClipMode == FrogWaterClipMode.NONE) {
        FrogWaterClipMode.SUBMERGED_SWIMMING
    } else {
        waterClipMode
    }
    val submergeFactor = FrogCanvasController.computeWaterSubmergeFactor(
        mode = effectiveWaterClipMode,
        hopProgress = hopProgress,
    )

    Canvas(modifier = modifier) {
        val srcRect = FrogCanvasController.computeFrameSourceRect(
            frameIndex = activeFrame,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = columns,
            rows = rows,
        )
        val (baseDrawW, baseDrawH) = FrogCanvasController.computeZoomScaledCellSizePx(
            frogVisualPx = visualSizePx.coerceAtLeast(devicePixelRatio),
            isLarge = isLarge,
            cellWidthPx = srcRect.width,
            cellHeightPx = srcRect.height,
        )
        val drawW = (baseDrawW * extraScale).coerceAtLeast(devicePixelRatio)
        val drawH = (baseDrawH * extraScale).coerceAtLeast(1f)
        val anchorX = size.width * 0.5f
        val anchorY = size.height
        val dstRect = FrogCanvasController.computeBottomCenterDstRect(
            anchorXPx = anchorX,
            anchorYPx = anchorY,
            drawWidthPx = drawW,
            drawHeightPx = drawH,
            footBaselineFraction = footBaseline,
        )
        val sinkOffsetPx = FrogCanvasController.computeWaterSinkOffsetPx(
            drawHeightPx = drawH,
            frameIndex = activeFrame,
            submergeFactor = submergeFactor,
        )
        val swimBobPx = if (isSwimming) sin(swimPhase) * drawH * 0.028f else 0f
        val shiftedTop = (dstRect.top + sinkOffsetPx + swimBobPx).roundToInt()
        val shouldFlipHorizontally = facingRight != facesRightInSheet

        val activeColorFilter = frogVariantColorFilter(variant, isAngry, isToadRampaging)
        val clampedPeekClip = peekClipFraction.coerceIn(0f, 0.95f)

        if (submergeFactor > 0.001f) {
            // Subtle concentric swim wake behind the head when immersed in stream water
            val ripplePulse = 0.88f + 0.14f * sin(swimPhase)
            val rippleW = drawW * (0.98f + 0.14f * submergeFactor) * ripplePulse
            val rippleH = (drawH * 0.20f).coerceAtLeast(3f)
            drawOval(
                color = Color(0x66B3E5FC),
                topLeft = Offset(anchorX - rippleW * 0.5f, anchorY - rippleH * 0.45f),
                size = Size(rippleW, rippleH),
            )
            drawOval(
                color = Color(0xAAE1F5FE),
                topLeft = Offset(anchorX - rippleW * 0.44f, anchorY - rippleH * 0.36f),
                size = Size(rippleW * 0.88f, rippleH * 0.72f),
                style = Stroke(width = (drawW * 0.032f).coerceIn(1.2f, 2.8f)),
            )

            // Clip everything below the waterline (`anchorY`) so the lower body sits cleanly underwater
            clipRect(
                left = -size.width,
                top = -size.height * 2f,
                right = size.width * 2f,
                bottom = anchorY,
            ) {
                withTransform({
                    if (shouldFlipHorizontally) {
                        scale(
                            scaleX = -1f,
                            scaleY = 1f,
                            pivot = Offset(anchorX, anchorY),
                        )
                    }
                }) {
                    drawImage(
                        image = sheet,
                        srcOffset = IntOffset(srcRect.x, srcRect.y),
                        srcSize = IntSize(srcRect.width, srcRect.height),
                        dstOffset = IntOffset(dstRect.left, shiftedTop),
                        dstSize = IntSize(dstRect.width, dstRect.height),
                        colorFilter = activeColorFilter,
                        filterQuality = FilterQuality.High,
                    )
                }
            }

            // Crisp translucent water-surface shimmer right across the clipped waterline
            val collarW = drawW * (0.64f + 0.16f * submergeFactor)
            val collarH = (drawH * 0.10f).coerceAtLeast(2.2f)
            drawOval(
                color = Color(0xBBFFFFFF),
                topLeft = Offset(anchorX - collarW * 0.5f, anchorY - collarH * 0.55f),
                size = Size(collarW, collarH),
                style = Stroke(width = (drawW * 0.028f).coerceIn(1.1f, 2.4f)),
            )
        } else if (clampedPeekClip > 0.01f) {
            // Yellow Tree Frog peeking its golden head out of the tree canopy foliage
            val peekShiftPx = (drawH * clampedPeekClip * 0.56f).roundToInt()
            clipRect(
                left = -size.width,
                top = -size.height * 2f,
                right = size.width * 2f,
                bottom = anchorY,
            ) {
                withTransform({
                    if (shouldFlipHorizontally) {
                        scale(
                            scaleX = -1f,
                            scaleY = 1f,
                            pivot = Offset(anchorX, anchorY),
                        )
                    }
                }) {
                    drawImage(
                        image = sheet,
                        srcOffset = IntOffset(srcRect.x, srcRect.y),
                        srcSize = IntSize(srcRect.width, srcRect.height),
                        dstOffset = IntOffset(dstRect.left, dstRect.top + peekShiftPx),
                        dstSize = IntSize(dstRect.width, dstRect.height),
                        colorFilter = activeColorFilter,
                        filterQuality = FilterQuality.High,
                    )
                }
            }
        } else {
            withTransform({
                if (shouldFlipHorizontally) {
                    scale(
                        scaleX = -1f,
                        scaleY = 1f,
                        pivot = Offset(anchorX, anchorY),
                    )
                }
            }) {
                drawImage(
                    image = sheet,
                    srcOffset = IntOffset(srcRect.x, srcRect.y),
                    srcSize = IntSize(srcRect.width, srcRect.height),
                    dstOffset = IntOffset(dstRect.left, dstRect.top),
                    dstSize = IntSize(dstRect.width, dstRect.height),
                    colorFilter = activeColorFilter,
                    filterQuality = FilterQuality.High,
                )
            }
        }
    }
}
