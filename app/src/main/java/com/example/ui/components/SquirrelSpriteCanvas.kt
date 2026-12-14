package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SpeciesId
import com.example.model.SquirrelAnimationState
import com.example.model.SquirrelCanvasController
import com.example.model.SquirrelDstRect
import com.example.model.SquirrelSpriteAssetsConfig
import com.example.model.SquirrelSpriteSheetSpec
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.CardAccentPalette
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.roundToInt

/**
 * Memory-safe RGBA PNG spritesheet loader for `/assets/Squirl/Jump.png`,
 * `/assets/Squirl/run.png`, and `/assets/Squirl/ontree.png`.
 */
object SquirrelAssetCache {
    private const val MAX_DECODED_DIMENSION_PX = 2048
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val missingPaths = ConcurrentHashMap.newKeySet<String>()

    fun loadForSpec(context: Context, spec: SquirrelSpriteSheetSpec): ImageBitmap? {
        loadBitmap(context, spec.assetPath)?.let { return it }
        for (alt in spec.alternateAssetPaths) {
            loadBitmap(context, alt)?.let { return it }
        }
        return null
    }

    fun loadBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        if (missingPaths.contains(assetPath)) return null
        val relative = SquirrelSpriteAssetsConfig.resolveAndroidAssetPath(assetPath)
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

/** Warm fiery-red ColorFilter tint used when a wild squirrel enters angry duel mode. */
private val AngrySquirrelColorFilter: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            1.15f, 0.25f, 0.05f, 0f, 38f,
            0.08f, 0.56f, 0.04f, 0f, -10f,
            0.04f, 0.08f, 0.48f, 0f, -14f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/**
 * Renders the animated Squirrel from `/assets/Squirl/`:
 * - [SquirrelAnimationState.JUMP_GRASS]: `Jump.png` (2x2 @ **20 FPS**) for hopping across meadow grass.
 * - [SquirrelAnimationState.CLIMB_TRUNK]: `run.png` (2x2 @ **20 FPS**) for running along the tree trunk.
 * - [SquirrelAnimationState.ON_TREE]: `ontree.png` (1x1) with continuous gentle rhythmic breathing.
 *
 * When [carryingNumberValue] is non-null (stealing or retrieving a number), renders the crisp
 * unmirrored number badge clamped directly at the squirrel's mouth (tracking horizontal flip
 * and body tilt/climb rotation seamlessly — for both PNG spritesheets and vector fallback).
 */
@Composable
fun SquirrelSpritesheetSprite(
    animState: SquirrelAnimationState,
    facingRight: Boolean,
    isMoving: Boolean,
    modifier: Modifier = Modifier,
    hopProgress: Float? = null,
    isAngry: Boolean = false,
    bodyTiltDeg: Float = 0f,
    hopStretchY: Float = 1f,
    peekPulse: Float = 0f,
    anchorBottomCenter: Boolean = true,
    carryingNumberValue: Int? = null,
    carryingColorIndex: Int = 0,
    isPaused: Boolean = false,
    fallbackContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val spec = SquirrelSpriteAssetsConfig.specFor(animState)
    val sheet = remember(spec.assetPath, context) {
        SquirrelAssetCache.loadForSpec(context, spec)
    }

    var playback by remember(animState) {
        mutableStateOf(SquirrelCanvasController.initialStateFor(animState))
    }

    // Gentle continuous breathing phase used for ON_TREE (`ontree.png`) and stationary grass idle
    val infinite = rememberInfiniteTransition(label = "squirrel_breath_${animState.name}")
    val breathPhaseRad by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = SquirrelCanvasController.ON_TREE_BREATH_CYCLE_MS,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "squirrel_breath_rad",
    )

    // Lock JUMP_GRASS 1-to-1 to hopProgress during hops; keep delta-time loop only for CLIMB_TRUNK (or un-synced fallback)
    val syncJumpToProgress = animState == SquirrelAnimationState.JUMP_GRASS && hopProgress != null
    LaunchedEffect(animState, isMoving, isPaused, syncJumpToProgress) {
        if (animState == SquirrelAnimationState.ON_TREE ||
            (animState == SquirrelAnimationState.JUMP_GRASS && (!isMoving || syncJumpToProgress))
        ) {
            playback = SquirrelCanvasController.initialStateFor(animState)
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L && !isPaused) {
                    val dtMs = ((frameNs - lastNs) / 1_000_000f).coerceIn(0f, 100f)
                    playback = SquirrelCanvasController.step(
                        current = playback,
                        dtMs = dtMs,
                        isMoving = isMoving,
                    )
                }
                lastNs = frameNs
            }
        }
    }

    BoxWithConstraints(
        contentAlignment = if (anchorBottomCenter) Alignment.BottomCenter else Alignment.Center,
        modifier = modifier,
    ) {
        val boxWPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val boxHPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

        val breath = if (animState == SquirrelAnimationState.ON_TREE) {
            SquirrelCanvasController.computeOnTreeBreathingTransform(
                breathPhaseRad = breathPhaseRad,
                peekPulse = peekPulse,
            )
        } else if (!isMoving && animState == SquirrelAnimationState.JUMP_GRASS) {
            // Very subtle calm breathing while pausing between grass hops
            val soft = SquirrelCanvasController.computeOnTreeBreathingTransform(
                breathPhaseRad = breathPhaseRad,
                peekPulse = 0f,
            )
            soft.copy(
                scaleX = 1f + (soft.scaleX - 1f) * 0.45f,
                scaleY = 1f + (soft.scaleY - 1f) * 0.45f,
                offsetYFraction = soft.offsetYFraction * 0.35f,
                swayDeg = 0f,
            )
        } else {
            null
        }

        val activeFrame = when {
            animState == SquirrelAnimationState.JUMP_GRASS && !isMoving -> 0
            animState == SquirrelAnimationState.JUMP_GRASS && hopProgress != null ->
                SquirrelCanvasController.jumpFrameForProgress(hopProgress)
            else -> playback.currentFrame
        }

        if (sheet != null) {
            val srcRect = SquirrelCanvasController.computeFrameSourceRect(
                frameIndex = activeFrame,
                sheetWidthPx = sheet.width,
                sheetHeightPx = sheet.height,
                columns = spec.columns,
                rows = spec.rows,
            )
            val (drawW, drawH) = if (animState == SquirrelAnimationState.ON_TREE) {
                SquirrelCanvasController.computeAspectFitDrawSizePx(
                    boxWidthPx = boxWPx,
                    boxHeightPx = boxHPx,
                    cellWidthPx = srcRect.width,
                    cellHeightPx = srcRect.height,
                    fillRatio = 0.98f,
                )
            } else {
                SquirrelCanvasController.computeHeightMatchedDrawSizePx(
                    visualSizePx = minOf(boxWPx, boxHPx),
                    cellWidthPx = srcRect.width,
                    cellHeightPx = srcRect.height,
                    heightRatio = if (animState == SquirrelAnimationState.CLIMB_TRUNK) 0.86f else 0.92f,
                )
            }
            val dstRect = SquirrelCanvasController.computeDstRect(
                canvasWidthPx = boxWPx,
                canvasHeightPx = boxHPx,
                drawWidthPx = drawW,
                drawHeightPx = drawH,
                anchorBottomCenter = anchorBottomCenter,
            )
            val flipHorizontally = if (animState == SquirrelAnimationState.ON_TREE) {
                false
            } else {
                facingRight != spec.spritesheetFacesRight
            }
            val pivotX = dstRect.left + dstRect.width * 0.5f
            val pivotY = when {
                animState == SquirrelAnimationState.ON_TREE ->
                    dstRect.top + dstRect.height * SquirrelCanvasController.ON_TREE_FOLIAGE_SEAM_FRAC_Y
                anchorBottomCenter -> (dstRect.top + dstRect.height).toFloat()
                else -> dstRect.top + dstRect.height * 0.5f
            }
            val effectiveTilt = bodyTiltDeg + (breath?.swayDeg ?: 0f)
            val effectiveScaleX = (if (flipHorizontally) -1f else 1f) * (breath?.scaleX ?: 1f)
            val effectiveScaleY = hopStretchY * (breath?.scaleY ?: 1f)
            val breathOffsetYPx = (breath?.offsetYFraction ?: 0f) * drawH

            Canvas(modifier = Modifier.fillMaxSize()) {
                withTransform({
                    if (breathOffsetYPx != 0f) {
                        translate(left = 0f, top = breathOffsetYPx)
                    }
                    if (effectiveTilt != 0f) {
                        rotate(degrees = effectiveTilt, pivot = Offset(pivotX, pivotY))
                    }
                    if (effectiveScaleX != 1f || effectiveScaleY != 1f) {
                        scale(
                            scaleX = effectiveScaleX,
                            scaleY = effectiveScaleY,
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
                        colorFilter = if (isAngry) AngrySquirrelColorFilter else null,
                    )
                }
            }

            if (carryingNumberValue != null) {
                val (mouthFracX, mouthFracY) = spec.mouthFractionForFrame(activeFrame)
                val (mouthX, mouthY) = SquirrelCanvasController.computeMouthPointPx(
                    dstRect = dstRect,
                    mouthFractionX = mouthFracX,
                    mouthFractionY = mouthFracY,
                    flipHorizontally = flipHorizontally,
                    pivotXPx = pivotX,
                    pivotYPx = pivotY,
                    rotationDeg = effectiveTilt,
                )
                SquirrelMouthNumberBadge(
                    numberValue = carryingNumberValue,
                    colorIndex = carryingColorIndex,
                    mouthXPx = mouthX,
                    mouthYPx = mouthY + breathOffsetYPx,
                    spriteMinDimPx = minOf(drawW, drawH),
                    facingRight = facingRight,
                )
            }
        } else {
            // Seamless fallback when PNGs are not yet placed under `/assets/Squirl/`
            if (fallbackContent != null) {
                fallbackContent()
            } else {
                SpeciesSprite2D(
                    species = SpeciesId.SQUIRREL,
                    isAngry = isAngry,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = (if (facingRight) 1f else -1f) * (breath?.scaleX ?: 1f)
                            scaleY = hopStretchY * (breath?.scaleY ?: 1f)
                            rotationZ = bodyTiltDeg + (breath?.swayDeg ?: 0f)
                            translationY = (breath?.offsetYFraction ?: 0f) * boxHPx
                        },
                )
            }

            if (carryingNumberValue != null) {
                val fallbackDst = SquirrelDstRect(
                    left = 0,
                    top = 0,
                    width = boxWPx.roundToInt(),
                    height = boxHPx.roundToInt(),
                )
                val (mouthX, mouthY) = SquirrelCanvasController.computeMouthPointPx(
                    dstRect = fallbackDst,
                    mouthFractionX = SquirrelCanvasController.FALLBACK_VECTOR_MOUTH_FRAC_X,
                    mouthFractionY = SquirrelCanvasController.FALLBACK_VECTOR_MOUTH_FRAC_Y,
                    flipHorizontally = !facingRight,
                    pivotXPx = boxWPx * 0.5f,
                    pivotYPx = boxHPx * 0.5f,
                    rotationDeg = bodyTiltDeg,
                )
                SquirrelMouthNumberBadge(
                    numberValue = carryingNumberValue,
                    colorIndex = carryingColorIndex,
                    mouthXPx = mouthX,
                    mouthYPx = mouthY,
                    spriteMinDimPx = minOf(boxWPx, boxHPx),
                    facingRight = facingRight,
                )
            }
        }
    }
}

/**
 * Compact, crisp, always-readable number token clenched directly inside the squirrel's mouth.
 */
@Composable
private fun SquirrelMouthNumberBadge(
    numberValue: Int,
    colorIndex: Int,
    mouthXPx: Float,
    mouthYPx: Float,
    spriteMinDimPx: Float,
    facingRight: Boolean,
) {
    val density = LocalDensity.current
    val badgePx = (spriteMinDimPx * 0.36f).coerceIn(
        with(density) { 18.dp.toPx() },
        with(density) { 28.dp.toPx() },
    )
    val badgeDp = with(density) { badgePx.toDp() }
    val fontSizeSp = (badgeDp.value * 0.52f).coerceIn(10f, 14f).sp
    val leftPx = (mouthXPx - badgePx * 0.5f).roundToInt()
    val topPx = (mouthYPx - badgePx * 0.5f).roundToInt()

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = CardAccentPalette[colorIndex.coerceAtLeast(0) % CardAccentPalette.size],
            shape = CircleShape,
            border = BorderStroke(1.8.dp, Color.White),
            shadowElevation = 3.dp,
            modifier = Modifier
                .offset { IntOffset(leftPx, topPx) }
                .size(badgeDp)
                .graphicsLayer {
                    // Slight natural jaw-clench tilt while keeping the digit upright & readable
                    rotationZ = if (facingRight) 8f else -8f
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "$numberValue",
                    fontFamily = Baloo2FontFamily,
                    fontSize = fontSizeSp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
            }
        }
    }
}
