package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.chameleon.ChameleonAnimationEngine
import com.example.model.insect.InsectCanvasController
import com.example.model.safeCoerceIn
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Dedicated Duolingo-style Chameleon renderer supporting:
 * - Default bright Duolingo green body living on the Knowledge Tree.
 * - Smooth animated color shifting across 5 vibrant colors (Green, Red, Yellow, Purple, Ocean Blue)
 *   while keeping the 2 expressive eyes crisp white-and-dark via the pixel-locked eyes overlay sheet.
 * - Full stealth camouflage mode ([com.example.model.chameleon.ChameleonColorMode.INVISIBLE_EYES_ONLY]):
 *   smoothly fades the body out to `0f` leaving ONLY the 2 adorable blinking & glancing eyes visible!
 * - Graceful fallback to [fallbackContent] if drawables cannot be decoded.
 */
@Composable
fun ChameleonDuolingoSprite(
    colorHueIndex: Int = 0,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    isGrayMasked: Boolean = false,
    paleFactor: Float = 0f,
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val bodySheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, ChameleonAnimationEngine.bodyDrawableResId)
    }
    val eyesSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, ChameleonAnimationEngine.eyesDrawableResId)
    }
    if (bodySheet == null) {
        fallbackContent()
        return
    }

    val targetMode = ChameleonAnimationEngine.modeForIndex(colorHueIndex)
    val targetBodyAlpha = if (isGrayMasked || !targetMode.isInvisible) 1f else 0f
    val animatedBodyAlpha by animateFloatAsState(
        targetValue = targetBodyAlpha,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "chameleon_body_alpha",
    )
    val animatedHueDeg by animateFloatAsState(
        targetValue = targetMode.hueShiftDeg,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "chameleon_hue_deg",
    )
    val animatedSat by animateFloatAsState(
        targetValue = targetMode.saturation,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "chameleon_sat",
    )

    val phaseState = if (animate && !isGrayMasked) {
        val infinite = rememberInfiniteTransition(label = "chameleon_duolingo_idle")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = ChameleonAnimationEngine.IDLE_CYCLE_DURATION_MS,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "chameleon_cycle_phase",
        )
    } else {
        null
    }

    val clampedPale = paleFactor.safeCoerceIn(0f, 0.85f)
    val paleSatScale = (1f - clampedPale * 0.72f).safeCoerceIn(0.2f, 1f)
    val paleEyesFilter = remember((clampedPale * 10f).roundToInt()) {
        if (clampedPale <= 0.02f) {
            null
        } else {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(paleSatScale) })
        }
    }
    val layerPaint = remember { Paint() }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas

            val visual = ChameleonAnimationEngine.resolveVisualState(
                colorIndex = colorHueIndex,
                cyclePhase = phaseState?.value ?: 0f,
                animate = animate,
                isGrayMasked = isGrayMasked,
            )

            val bodySrc = InsectCanvasController.computeFrameSourceRect(
                frameIndex = visual.frameIndex,
                sheetWidthPx = bodySheet.width,
                sheetHeightPx = bodySheet.height,
                columns = ChameleonAnimationEngine.SHEET_COLUMNS,
                rows = ChameleonAnimationEngine.SHEET_ROWS,
            )
            val dst = InsectCanvasController.computeCenteredDstRect(
                canvasWidthPx = size.width,
                canvasHeightPx = size.height,
                cellWidthPx = bodySrc.width,
                cellHeightPx = bodySrc.height,
                fillRatio = ChameleonAnimationEngine.CONTENT_FILL_RATIO,
            )
            val dstOffset = IntOffset(dst.x, dst.y)
            val dstSize = IntSize(dst.width, dst.height)
            val srcOffset = IntOffset(bodySrc.x, bodySrc.y)
            val srcSize = IntSize(bodySrc.width, bodySrc.height)

            if (isGrayMasked) {
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                    drawImage(
                        image = bodySheet,
                        srcOffset = srcOffset,
                        srcSize = srcSize,
                        dstOffset = dstOffset,
                        dstSize = dstSize,
                        filterQuality = FilterQuality.High,
                    )
                    drawRect(color = Color(0xFF9EA4A0), blendMode = BlendMode.SrcIn)
                    canvas.restore()
                }
                return@Canvas
            }

            // 1. Draw colored chameleon body (fades smoothly to 0f when invisible/camouflaged!)
            val safeBodyAlpha = animatedBodyAlpha.safeCoerceIn(0f, 1f)
            if (safeBodyAlpha > 0.01f) {
                val effectiveSat = (animatedSat * paleSatScale).safeCoerceIn(0.2f, 2f)
                val needsMatrix = abs(animatedHueDeg) >= 0.5f || abs(effectiveSat - 1f) >= 0.01f
                val bodyFilter = if (needsMatrix) {
                    ColorFilter.colorMatrix(
                        ColorMatrix(
                            ChameleonAnimationEngine.buildHueSaturationMatrix(
                                hueDeg = animatedHueDeg,
                                saturation = effectiveSat,
                            ),
                        ),
                    )
                } else {
                    null
                }
                if (clampedPale > 0.02f) {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                        drawImage(
                            image = bodySheet,
                            srcOffset = srcOffset,
                            srcSize = srcSize,
                            dstOffset = dstOffset,
                            dstSize = dstSize,
                            alpha = safeBodyAlpha,
                            colorFilter = bodyFilter,
                            filterQuality = FilterQuality.High,
                        )
                        drawRect(
                            color = Color(0xFFD6EEFC).copy(alpha = (clampedPale * 0.56f).safeCoerceIn(0f, 0.65f)),
                            blendMode = BlendMode.SrcAtop,
                        )
                        canvas.restore()
                    }
                } else {
                    drawImage(
                        image = bodySheet,
                        srcOffset = srcOffset,
                        srcSize = srcSize,
                        dstOffset = dstOffset,
                        dstSize = dstSize,
                        alpha = safeBodyAlpha,
                        colorFilter = bodyFilter,
                        filterQuality = FilterQuality.High,
                    )
                }
            }

            // 2. Draw crisp un-tinted 2-eyes layer on top (stays 100% visible & blinks when camouflaged!)
            if (eyesSheet != null) {
                val eyesSrc = InsectCanvasController.computeFrameSourceRect(
                    frameIndex = visual.frameIndex,
                    sheetWidthPx = eyesSheet.width,
                    sheetHeightPx = eyesSheet.height,
                    columns = ChameleonAnimationEngine.SHEET_COLUMNS,
                    rows = ChameleonAnimationEngine.SHEET_ROWS,
                )
                val isStealthEyesOnly = safeBodyAlpha < 0.15f
                val blinkScaleY = if (isStealthEyesOnly) {
                    visual.eyeBlinkScaleY.safeCoerceIn(0.08f, 1f)
                } else {
                    1f
                }
                val eyePivot = Offset(
                    x = dst.x + dst.width * ChameleonAnimationEngine.EYE_CENTER_NORM_X,
                    y = dst.y + dst.height * ChameleonAnimationEngine.EYE_CENTER_NORM_Y,
                )
                val shouldDrawOverlayEyes = safeBodyAlpha < 0.99f || abs(animatedHueDeg) >= 0.5f

                if (shouldDrawOverlayEyes) {
                    withTransform({
                        if (blinkScaleY < 0.995f) {
                            scale(scaleX = 1f, scaleY = blinkScaleY, pivot = eyePivot)
                        }
                    }) {
                        drawImage(
                            image = eyesSheet,
                            srcOffset = IntOffset(eyesSrc.x, eyesSrc.y),
                            srcSize = IntSize(eyesSrc.width, eyesSrc.height),
                            dstOffset = dstOffset,
                            dstSize = dstSize,
                            alpha = visual.eyesAlpha.safeCoerceIn(0f, 1f),
                            colorFilter = paleEyesFilter,
                            filterQuality = FilterQuality.High,
                        )
                    }
                }
            }
        }
    }
}
