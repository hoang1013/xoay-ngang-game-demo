package com.example.ui.components

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.safeCoerceIn
import com.example.model.stream.LilyPadDisplayMetrics
import com.example.model.stream.LilyPadMotionState
import com.example.model.stream.StreamLilyPadCatalog
import com.example.model.stream.StreamLilyPadPhysics
import kotlin.math.roundToInt

/**
 * Draw-phase-only animation clock and landing timestamp holder for stream lily pads.
 * Reading [timeSec] inside Canvas draw scope avoids triggering 60fps recomposition of [EnvironmentCanvas].
 */
@Stable
class StreamLilyPadMotionClock {
    private val timeSecState = mutableFloatStateOf(0f)
    private val landingStartTimes = mutableMapOf<Int, Float>()

    val timeSec: Float
        get() = timeSecState.floatValue

    internal fun advanceFrameDelta(deltaSec: Float) {
        if (!deltaSec.isFinite() || deltaSec <= 0f) return
        val next = timeSecState.floatValue + deltaSec.safeCoerceIn(0f, 0.05f)
        timeSecState.floatValue = next
        if (landingStartTimes.isNotEmpty()) {
            val expiredBefore = next - StreamLilyPadPhysics.LANDING_BOUNCE_DURATION_SEC
            val it = landingStartTimes.entries.iterator()
            while (it.hasNext()) {
                if (it.next().value < expiredBefore) it.remove()
            }
        }
    }

    internal fun markLanding(padId: Int) {
        landingStartTimes[padId] = timeSecState.floatValue
    }

    internal fun clearLandings() {
        landingStartTimes.clear()
    }

    fun landingElapsedSec(padId: Int): Float {
        val start = landingStartTimes[padId] ?: return -1f
        val elapsed = timeSecState.floatValue - start
        return if (elapsed in 0f..StreamLilyPadPhysics.LANDING_BOUNCE_DURATION_SEC) elapsed else -1f
    }
}

@Composable
fun rememberStreamLilyPadMotionClock(
    isStreamVisible: Boolean,
    occupiedLilyPadIds: Set<Int>,
): StreamLilyPadMotionClock {
    val clock = remember { StreamLilyPadMotionClock() }
    var previousOccupied by remember { mutableStateOf(emptySet<Int>()) }

    LaunchedEffect(isStreamVisible) {
        if (!isStreamVisible) {
            clock.clearLandings()
            return@LaunchedEffect
        }
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val deltaSec = (frameNanos - lastFrameNanos) / 1_000_000_000f
                    clock.advanceFrameDelta(deltaSec)
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    LaunchedEffect(isStreamVisible, occupiedLilyPadIds) {
        if (isStreamVisible) {
            for (padId in occupiedLilyPadIds) {
                if (padId !in previousOccupied) {
                    clock.markLanding(padId)
                }
            }
        }
        previousOccupied = occupiedLilyPadIds
    }

    return clock
}

/**
 * Loads the 5 pre-decoded Duolingo-style lily pad bitmaps once via [InsectDrawableCache] and renders
 * them into [EnvironmentCanvas] with water drop shadows, horizontal mirroring variety, and smooth
 * day/night tinting. Falls back cleanly to vector ovals if bitmaps fail to decode.
 */
object StreamLilyPadArt {
    fun loadBitmaps(resources: Resources): List<ImageBitmap?> =
        StreamLilyPadCatalog.variantDrawableResIds.map { resId ->
            InsectDrawableCache.loadBitmap(resources, resId)
        }
}

fun DrawScope.drawStreamLilyPad(
    cx: Float,
    cy: Float,
    metrics: LilyPadDisplayMetrics,
    bitmaps: List<ImageBitmap?>,
    dayNightProgress: Float,
    alpha: Float,
    hasLotusFallback: Boolean,
    motion: LilyPadMotionState = LilyPadMotionState(),
) {
    val safeAlpha = if (alpha.isFinite()) alpha.safeCoerceIn(0f, 1f) else 0f
    if (safeAlpha <= 0.005f || !cx.isFinite() || !cy.isFinite()) return

    val safeDayNight = if (dayNightProgress.isFinite()) dayNightProgress.safeCoerceIn(0f, 1f) else 0f
    val rx = metrics.radiusXPx.safeCoerceIn(4f, 4096f)
    val ry = metrics.radiusYPx.safeCoerceIn(4f, 4096f)
    val padCx = cx + (if (motion.offsetXPx.isFinite()) motion.offsetXPx else 0f)
    val padCy = cy + (if (motion.offsetYPx.isFinite()) motion.offsetYPx else 0f)
    val safeScaleX = (if (motion.scaleX.isFinite()) motion.scaleX else 1f).safeCoerceIn(0.8f, 1.25f)
    val safeScaleY = (if (motion.scaleY.isFinite()) motion.scaleY else 1f).safeCoerceIn(0.8f, 1.25f)
    val safeRot = (if (motion.rotationDeg.isFinite()) motion.rotationDeg else 0f).safeCoerceIn(-18f, 18f)
    val ripple = if (motion.rippleProgress.isFinite()) motion.rippleProgress.safeCoerceIn(0f, 1f) else 0f

    // Subtle expanding water ripple ring when a frog jumps onto this lily pad
    if (ripple > 0.01f && ripple < 0.99f) {
        val expand = 1.04f + ripple * 0.65f
        val rippleAlpha = ((1f - ripple) * 0.52f * safeAlpha).safeCoerceIn(0f, 1f)
        val rippleStroke = (2.8f * (1f - ripple * 0.55f)).safeCoerceIn(1f, 3.5f)
        drawOval(
            color = Color(0xFFB3E5FC).copy(alpha = rippleAlpha),
            topLeft = Offset(padCx - rx * expand, padCy - ry * expand),
            size = Size(rx * 2f * expand, ry * 2f * expand),
            style = Stroke(width = rippleStroke),
        )
    }

    // Subtle floating water shadow underneath every lily pad
    val shadowYOffset = (ry * 0.14f).safeCoerceIn(2f, 10f)
    val shadowRx = rx * 0.98f * safeScaleX
    val shadowRy = ry * 0.91f * safeScaleY
    drawOval(
        color = Color(0x280D47A1).copy(alpha = (0.28f * safeAlpha).safeCoerceIn(0f, 1f)),
        topLeft = Offset(padCx - shadowRx, padCy - shadowRy + shadowYOffset),
        size = Size(shadowRx * 2f, shadowRy * 2f),
    )

    val bitmap = bitmaps.getOrNull(metrics.variantIndex)
    val flipSign = if (metrics.flipHorizontal) -1f else 1f
    if (bitmap != null) {
        val dstW = metrics.widthPx.roundToInt().safeCoerceIn(1, 4096)
        val dstH = metrics.heightPx.roundToInt().safeCoerceIn(1, 4096)
        val dstX = (padCx - dstW * 0.5f).roundToInt()
        val dstY = (padCy - dstH * 0.5f).roundToInt()

        val nightFilter = if (safeDayNight > 0.05f) {
            val brightScale = (1f - safeDayNight * 0.44f).safeCoerceIn(0.45f, 1f)
            val matrix = ColorMatrix().apply {
                setToScale(
                    redScale = brightScale * 0.88f,
                    greenScale = brightScale,
                    blueScale = (brightScale * 1.06f).safeCoerceIn(0.45f, 1f),
                    alphaScale = 1f,
                )
            }
            ColorFilter.colorMatrix(matrix)
        } else {
            null
        }

        withTransform({
            rotate(degrees = safeRot, pivot = Offset(padCx, padCy))
            scale(scaleX = flipSign * safeScaleX, scaleY = safeScaleY, pivot = Offset(padCx, padCy))
        }) {
            drawImage(
                image = bitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bitmap.width, bitmap.height),
                dstOffset = IntOffset(dstX, dstY),
                dstSize = IntSize(dstW, dstH),
                alpha = safeAlpha,
                colorFilter = nightFilter,
                filterQuality = FilterQuality.High,
            )
        }
        return
    }

    // Vector fallback if bitmap cannot be decoded
    val lilyColor = lerp(Color(0xFF43A047), Color(0xFF1D4E26), safeDayNight).copy(alpha = safeAlpha)
    val lilyRim = lerp(Color(0xFF81C784), Color(0xFF2E6B38), safeDayNight).copy(alpha = (0.85f * safeAlpha).safeCoerceIn(0f, 1f))
    val lotusPink = lerp(Color(0xFFF48FB1), Color(0xFF883955), safeDayNight).copy(alpha = safeAlpha)

    withTransform({
        rotate(degrees = safeRot, pivot = Offset(padCx, padCy))
        scale(scaleX = safeScaleX, scaleY = safeScaleY, pivot = Offset(padCx, padCy))
    }) {
        drawOval(
            color = lilyColor,
            topLeft = Offset(padCx - rx, padCy - ry),
            size = Size(rx * 2f, ry * 2f),
        )
        drawOval(
            color = lilyRim,
            topLeft = Offset(padCx - rx * 0.72f, padCy - ry * 0.68f),
            size = Size(rx * 1.44f, ry * 1.36f),
            style = Stroke(width = 2.2f),
        )
        if (hasLotusFallback) {
            drawCircle(
                color = lotusPink,
                radius = rx * 0.28f,
                center = Offset(padCx + rx * 0.42f, padCy - ry * 0.42f),
            )
            drawCircle(
                color = Color(0xFFFFF59D).copy(alpha = safeAlpha),
                radius = rx * 0.12f,
                center = Offset(padCx + rx * 0.42f, padCy - ry * 0.42f),
            )
        }
    }
}
