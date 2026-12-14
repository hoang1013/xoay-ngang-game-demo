package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.TreeGeometryHelper
import com.example.model.WindEngine
import com.example.model.WindLevel
import com.example.model.WindState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Touch-through visual overlay rendering 4 distinct wind intensities:
 * - [WindLevel.LIGHT]: airy, delicate breeze wisps
 * - [WindLevel.MODERATE]: soft curved breeze ribbons
 * - [WindLevel.STRONG]: crisp swirling gust ribbons with spiral curls
 * - [WindLevel.GALE]: dense full-height storm squall streaks & slanted mist trails
 */
@Composable
fun WindGustOverlay(
    wind: WindState,
    cameraPanY: Float,
    dayNightProgress: Float,
    visibilityAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    if (visibilityAlpha <= 0.01f) return
    val swirlPath = remember { Path() }
    val streakColor = if (dayNightProgress > 0.55f) {
        Color(0xFFC7E4FF)
    } else {
        Color(0xFFF4FCFF)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val dir = if (wind.windDirection >= 0f) 1f else -1f
        val level = WindEngine.effectiveLevel(wind)

        // 1. Subtle ambient breeze wisps drifting horizontally
        val ambientAlpha = ((wind.windStrength - 0.06f) * 0.42f).coerceIn(0.03f, 0.18f) * visibilityAlpha
        if (ambientAlpha > 0.02f) {
            val wispCount = if (level == WindLevel.GALE) 5 else 3
            for (idx in 0 until wispCount) {
                val basePhase = ((wind.phase * (if (level >= WindLevel.STRONG) 0.18f else 0.11f) + idx * (1f / wispCount)) % 1f + 1f) % 1f
                val travelX = if (dir > 0f) {
                    w * (-0.10f + basePhase * 1.20f)
                } else {
                    w * (1.10f - basePhase * 1.20f)
                }
                val wy = h * (0.20f + idx * (0.58f / wispCount)) + sin(wind.phase + idx * 1.9f) * 9f
                val len = w * (0.07f + (idx % 3) * 0.022f)
                swirlPath.reset()
                swirlPath.moveTo(travelX - dir * len * 0.5f, wy)
                swirlPath.quadraticTo(
                    travelX,
                    wy - 7f * sin(wind.phase + idx),
                    travelX + dir * len * 0.5f,
                    wy + 2f,
                )
                drawPath(
                    path = swirlPath,
                    color = streakColor.copy(alpha = ambientAlpha),
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round),
                )
            }
        }

        // 2. Active wind gust front ribbons scaled visually per WindLevel
        if (wind.gustActive) {
            val env = sin(PI * wind.gustProgress.toDouble()).toFloat().coerceIn(0f, 1f)
            val baseAlpha = when (level) {
                WindLevel.LIGHT -> 0.24f
                WindLevel.MODERATE -> 0.36f
                WindLevel.STRONG -> 0.50f
                WindLevel.GALE -> 0.68f
            }
            val gustAlpha = (baseAlpha * env * visibilityAlpha).coerceIn(0f, 0.72f)
            if (gustAlpha <= 0.01f) return@Canvas

            val frontX = w * wind.gustFrontX
            val centerY = h * TreeGeometryHelper.worldToScreenNormY(wind.gustCenterY, cameraPanY)
            val bandHalfPx = h * wind.gustBandHalfHeight

            val offsets = when (level) {
                WindLevel.LIGHT -> listOf(-0.35f, 0.30f)
                WindLevel.MODERATE -> listOf(-0.55f, 0.0f, 0.52f)
                WindLevel.STRONG -> listOf(-0.66f, -0.18f, 0.30f, 0.74f)
                WindLevel.GALE -> listOf(-0.88f, -0.58f, -0.28f, 0.02f, 0.32f, 0.62f, 0.88f)
            }
            val outerStrokeW = when (level) {
                WindLevel.LIGHT -> 4.0f
                WindLevel.MODERATE -> 5.6f
                WindLevel.STRONG -> 7.8f
                WindLevel.GALE -> 10.6f
            }
            val innerStrokeW = when (level) {
                WindLevel.LIGHT -> 1.8f
                WindLevel.MODERATE -> 2.4f
                WindLevel.STRONG -> 3.1f
                WindLevel.GALE -> 3.9f
            }
            val lengthFrac = when (level) {
                WindLevel.LIGHT -> 0.13f
                WindLevel.MODERATE -> 0.17f
                WindLevel.STRONG -> 0.21f
                WindLevel.GALE -> 0.29f
            }
            val waveAmpPx = when (level) {
                WindLevel.LIGHT -> 7f
                WindLevel.MODERATE -> 10f
                WindLevel.STRONG -> 14f
                WindLevel.GALE -> 17f
            }

            offsets.forEachIndexed { idx, yFrac ->
                val ribbonY = centerY + bandHalfPx * yFrac + sin(wind.phase * 1.6f + idx) * 6f
                val ribbonLen = w * (lengthFrac + (idx % 2) * 0.05f)
                val leadX = frontX + dir * (idx - offsets.size * 0.5f) * w * 0.028f
                val tailX = leadX - dir * ribbonLen
                val galeSlantY = if (level == WindLevel.GALE) 14f else 0f

                swirlPath.reset()
                swirlPath.moveTo(tailX, ribbonY + 3f - galeSlantY * 0.5f)
                swirlPath.cubicTo(
                    tailX + dir * ribbonLen * 0.35f,
                    ribbonY - waveAmpPx,
                    tailX + dir * ribbonLen * 0.72f,
                    ribbonY + waveAmpPx * 0.85f,
                    leadX,
                    ribbonY - 2f + galeSlantY * 0.5f,
                )

                // Soft outer air trail
                drawPath(
                    path = swirlPath,
                    color = streakColor.copy(alpha = gustAlpha * 0.38f),
                    style = Stroke(width = outerStrokeW, cap = StrokeCap.Round),
                )
                // Crisp inner wind ribbon
                drawPath(
                    path = swirlPath,
                    color = streakColor.copy(alpha = gustAlpha),
                    style = Stroke(width = innerStrokeW, cap = StrokeCap.Round),
                )

                // Decorative wind spiral curls for MODERATE, STRONG, and GALE
                val drawCurl = when (level) {
                    WindLevel.LIGHT -> false
                    WindLevel.MODERATE -> idx == 1
                    WindLevel.STRONG -> idx == 0 || idx == 2
                    WindLevel.GALE -> idx % 2 == 0
                }
                if (drawCurl) {
                    val curlCx = leadX + dir * 6f
                    val curlCy = ribbonY - 9f + galeSlantY * 0.5f
                    val curlR = if (level == WindLevel.GALE) 12f else 9f
                    swirlPath.reset()
                    val stepCount = 12
                    for (s in 0..stepCount) {
                        val t = s.toFloat() / stepCount.toFloat()
                        val ang = (if (dir > 0f) -PI else 0.0) + dir * t * 1.65 * PI
                        val r = curlR * (1f - t * 0.68f)
                        val px = curlCx + cos(ang).toFloat() * r
                        val py = curlCy + sin(ang).toFloat() * r
                        if (s == 0) swirlPath.moveTo(px, py) else swirlPath.lineTo(px, py)
                    }
                    drawPath(
                        path = swirlPath,
                        color = streakColor.copy(alpha = gustAlpha * 0.85f),
                        style = Stroke(width = innerStrokeW * 0.85f, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}
