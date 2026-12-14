package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import com.example.model.eagle.EagleAnimationEngine
import com.example.model.eagle.EagleFlightMotion
import com.example.model.eagle.EagleSheetKind
import com.example.model.insect.InsectCanvasController
import com.example.model.safeCoerceIn
import kotlin.math.roundToInt

/**
 * Dedicated Duolingo-style Eagle renderer driven by [EagleAnimationEngine]:
 * - Soaring patrol: primarily outstretched gliding, with 2 full wingbeat cycles every ~2.5s.
 * - Banking turn: detects heading reversal (`facingRight` flip), stops flapping immediately,
 *   and banks wings smoothly using `FRAME_SOAR_BANK_TURN` + aerodynamic tilt & perspective sweep.
 * - Parabolic swoop & talon carry: tucks wings diving down, flares & reaches golden talons near prey,
 *   then beats wings strongly while carrying the caught prey away.
 * - Preserves 4-layer atmospheric depth haze (`paleFactor`) and falls back gracefully if decode fails.
 */
@Composable
fun EagleDuolingoSprite(
    facingRight: Boolean,
    motion: EagleFlightMotion = EagleFlightMotion.SOARING_PATROL,
    diveProgress: Float = 0f,
    isAscending: Boolean = false,
    isCarryingPrey: Boolean = false,
    paleFactor: Float = 0f,
    animate: Boolean = true,
    modifier: Modifier = Modifier,
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val soarSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, EagleAnimationEngine.soarSheetResId)
    }
    val swoopSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, EagleAnimationEngine.swoopSheetResId)
    }
    if (soarSheet == null) {
        fallbackContent()
        return
    }

    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var lastFacingRight by remember { mutableStateOf(facingRight) }
    var turnStartElapsedSec by remember { mutableStateOf<Float?>(null) }

    // Detect heading reversal during soaring patrol -> trigger banking-turn pose & halt flapping
    LaunchedEffect(facingRight, motion) {
        if (facingRight != lastFacingRight) {
            lastFacingRight = facingRight
            if (motion == EagleFlightMotion.SOARING_PATROL && animate) {
                turnStartElapsedSec = elapsedSec
            } else {
                turnStartElapsedSec = null
            }
        } else if (motion != EagleFlightMotion.SOARING_PATROL) {
            turnStartElapsedSec = null
        }
    }

    // Single lightweight 60fps monotonic clock driving glide -> 2-flap burst -> banking turn smoothly
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).safeCoerceIn(0f, 0.08f)
                    elapsedSec += dt
                    val tStart = turnStartElapsedSec
                    if (tStart != null && (elapsedSec - tStart) >= EagleAnimationEngine.TURN_BANK_DURATION_SEC) {
                        turnStartElapsedSec = null
                    }
                }
                lastNanos = nowNanos
            }
        }
    }

    val clampedPale = paleFactor.safeCoerceIn(0f, 0.85f)
    val paleBucket = (clampedPale * 10f).roundToInt().safeCoerceIn(0, 9)
    val paleColorFilter = remember(paleBucket) {
        if (paleBucket <= 0) {
            null
        } else {
            val matrix = ColorMatrix().apply {
                setToSaturation((1f - (paleBucket / 10f) * 0.68f).safeCoerceIn(0.24f, 1f))
            }
            ColorFilter.colorMatrix(matrix)
        }
    }
    val layerPaint = remember { Paint() }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas

            val turnElapsed = turnStartElapsedSec?.let { (elapsedSec - it).safeCoerceIn(0f, 2f) }
            val pose = EagleAnimationEngine.resolvePose(
                motion = motion,
                elapsedSec = elapsedSec,
                turnElapsedSec = turnElapsed,
                diveProgress = diveProgress,
                isAscending = isAscending,
                isCarryingPrey = isCarryingPrey,
                animate = animate,
            )

            val activeSheet = when (pose.sheet) {
                EagleSheetKind.SWOOP -> swoopSheet ?: soarSheet
                EagleSheetKind.SOAR -> soarSheet
            }
            val safeFrame = if (pose.sheet == EagleSheetKind.SWOOP && swoopSheet == null) {
                EagleAnimationEngine.FRAME_SOAR_GLIDE
            } else {
                pose.frameIndex
            }
            val src = InsectCanvasController.computeFrameSourceRect(
                frameIndex = safeFrame,
                sheetWidthPx = activeSheet.width,
                sheetHeightPx = activeSheet.height,
                columns = EagleAnimationEngine.SHEET_COLUMNS,
                rows = EagleAnimationEngine.SHEET_ROWS,
            )
            val dst = InsectCanvasController.computeCenteredDstRect(
                canvasWidthPx = size.width,
                canvasHeightPx = size.height,
                cellWidthPx = src.width,
                cellHeightPx = src.height,
                fillRatio = EagleAnimationEngine.CONTENT_FILL_RATIO,
            )

            val bobPx = (pose.verticalBobFrac * size.height).roundToInt()
            val dstOffset = IntOffset(dst.x, dst.y + bobPx)
            val dstSize = IntSize(dst.width, dst.height)
            val srcOffset = IntOffset(src.x, src.y)
            val srcSize = IntSize(src.width, src.height)

            val dirSign = if (facingRight) 1f else -1f
            val pivot = Offset(size.width * 0.5f, size.height * 0.5f)
            val sx = dirSign * pose.perspectiveScaleX.safeCoerceIn(0.65f, 1f)
            val tilt = pose.tiltDeg.safeCoerceIn(-30f, 32f)

            withTransform({
                scale(scaleX = sx, scaleY = 1f, pivot = pivot)
                if (tilt != 0f) {
                    rotate(degrees = tilt, pivot = pivot)
                }
            }) {
                if (paleColorFilter != null) {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                        drawImage(
                            image = activeSheet,
                            srcOffset = srcOffset,
                            srcSize = srcSize,
                            dstOffset = dstOffset,
                            dstSize = dstSize,
                            colorFilter = paleColorFilter,
                            filterQuality = FilterQuality.High,
                        )
                        // Cool atmospheric slate-blue sky haze for far depth layers (L4 & L3)
                        drawRect(
                            color = Color(0xFF4A7399).copy(alpha = (clampedPale * 0.44f).safeCoerceIn(0f, 0.50f)),
                            blendMode = BlendMode.SrcAtop,
                        )
                        canvas.restore()
                    }
                } else {
                    drawImage(
                        image = activeSheet,
                        srcOffset = srcOffset,
                        srcSize = srcSize,
                        dstOffset = dstOffset,
                        dstSize = dstSize,
                        filterQuality = FilterQuality.High,
                    )
                }
            }
        }
    }
}
