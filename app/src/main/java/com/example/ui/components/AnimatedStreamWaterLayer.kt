package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamBitmapTerrainMask
import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.stream.StreamBankGeometry
import com.example.ui.scenes.StreamBankVisualBridge
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

private const val TWO_PI = (2.0 * PI).toFloat()
private const val RIBBON_SAMPLES = 5

private data class FlowCurrentSpec(
    val laneOffsetFrac: Float, // -1f..1f scaled by streamWidth(t) * 0.38f around streamCenterX(t)
    val phaseOffset: Float,    // 0f..1f initial position along flow cycle
    val cyclesPerLoop: Int,    // integer cycles per 12s loop for seamless wrap
    val lengthScale: Float,    // relative ribbon length multiplier
    val widthScale: Float,     // relative ribbon thickness multiplier
    val swayAmp: Float,        // gentle lateral organic meander amplitude
    val swayCycles: Int,       // integer oscillation frequency
    val swayPhase: Float,      // radians offset
    val baseAlpha: Float,      // 0.14f..0.32f
    val isIvory: Boolean,      // ivory white vs luminous aqua
)

private data class WaterSparkleSpec(
    val laneOffsetFrac: Float, // -1f..1f strictly inside S-curved stream banks
    val phaseOffset: Float,
    val cyclesPerLoop: Int,
    val twinkleCycles: Int,
    val twinklePhase: Float,
    val sizeScale: Float,
)

// 18 deterministic S-curved perspective flow currents (zero allocations in onDraw)
private val FLOW_CURRENTS: List<FlowCurrentSpec> = listOf(
    FlowCurrentSpec(-0.92f, 0.03f, 2, 0.90f, 0.82f, 0.45f, 2, 0.4f, 0.15f, false),
    FlowCurrentSpec(-0.80f, 0.41f, 3, 1.06f, 0.92f, 0.55f, 3, 1.2f, 0.21f, true),
    FlowCurrentSpec(-0.68f, 0.77f, 2, 0.96f, 1.00f, 0.50f, 2, 2.5f, 0.18f, false),
    FlowCurrentSpec(-0.56f, 0.16f, 3, 1.14f, 0.88f, 0.58f, 4, 0.8f, 0.26f, true),
    FlowCurrentSpec(-0.44f, 0.58f, 4, 1.22f, 1.06f, 0.46f, 3, 3.1f, 0.23f, false),
    FlowCurrentSpec(-0.33f, 0.89f, 3, 1.10f, 0.86f, 0.52f, 2, 4.4f, 0.29f, true),
    FlowCurrentSpec(-0.22f, 0.28f, 4, 1.28f, 1.12f, 0.42f, 3, 1.9f, 0.25f, false),
    FlowCurrentSpec(-0.11f, 0.67f, 3, 1.20f, 0.98f, 0.48f, 4, 5.1f, 0.31f, true),
    FlowCurrentSpec(-0.02f, 0.95f, 3, 1.12f, 0.84f, 0.38f, 3, 4.1f, 0.27f, true),
    FlowCurrentSpec(0.06f, 0.09f, 4, 1.18f, 0.92f, 0.48f, 3, 2.2f, 0.22f, false),
    FlowCurrentSpec(0.17f, 0.49f, 3, 1.24f, 1.08f, 0.44f, 2, 0.6f, 0.29f, true),
    FlowCurrentSpec(0.28f, 0.83f, 2, 1.04f, 0.95f, 0.52f, 3, 3.8f, 0.20f, false),
    FlowCurrentSpec(0.39f, 0.23f, 3, 1.14f, 0.86f, 0.56f, 4, 4.9f, 0.25f, true),
    FlowCurrentSpec(0.51f, 0.62f, 2, 0.98f, 1.00f, 0.50f, 2, 1.5f, 0.17f, false),
    FlowCurrentSpec(0.63f, 0.36f, 3, 1.06f, 0.88f, 0.48f, 3, 5.7f, 0.23f, true),
    FlowCurrentSpec(0.75f, 0.71f, 2, 0.92f, 0.82f, 0.44f, 2, 2.9f, 0.14f, false),
    FlowCurrentSpec(0.86f, 0.19f, 3, 0.96f, 0.84f, 0.42f, 3, 1.7f, 0.19f, true),
    FlowCurrentSpec(0.94f, 0.54f, 2, 0.88f, 0.78f, 0.40f, 2, 3.6f, 0.14f, false),
)

// 16 slow-drifting twinkling 4-point sparkles strictly bounded inside the S-curved channel
private val WATER_SPARKLES: List<WaterSparkleSpec> = listOf(
    WaterSparkleSpec(-0.62f, 0.06f, 1, 5, 0.4f, 0.80f),
    WaterSparkleSpec(-0.42f, 0.24f, 2, 6, 1.7f, 0.98f),
    WaterSparkleSpec(-0.24f, 0.48f, 1, 4, 2.9f, 0.90f),
    WaterSparkleSpec(-0.12f, 0.73f, 2, 7, 4.1f, 1.16f),
    WaterSparkleSpec(-0.03f, 0.15f, 1, 5, 5.2f, 1.22f),
    WaterSparkleSpec(0.06f, 0.39f, 2, 6, 0.9f, 1.12f),
    WaterSparkleSpec(0.16f, 0.64f, 1, 5, 2.2f, 0.96f),
    WaterSparkleSpec(0.29f, 0.86f, 2, 4, 3.5f, 1.06f),
    WaterSparkleSpec(0.45f, 0.31f, 1, 6, 4.8f, 0.86f),
    WaterSparkleSpec(0.60f, 0.55f, 2, 5, 1.3f, 0.80f),
    WaterSparkleSpec(-0.50f, 0.81f, 1, 7, 2.6f, 0.92f),
    WaterSparkleSpec(-0.18f, 0.93f, 2, 5, 3.9f, 1.04f),
    WaterSparkleSpec(0.22f, 0.11f, 1, 6, 5.5f, 0.96f),
    WaterSparkleSpec(0.52f, 0.77f, 2, 4, 0.2f, 0.88f),
    WaterSparkleSpec(-0.08f, 0.52f, 1, 6, 3.1f, 1.14f),
    WaterSparkleSpec(0.11f, 0.84f, 2, 5, 4.7f, 1.08f),
)

private data class StreamWaterPalette(
    val baseVerticalBrush: Brush,
    val currentIvoryColor: Color,
    val currentAquaColor: Color,
    val sparkleColor: Color,
    val sunVisibility: Float,
)

/**
 * 60fps flowing stream water layer rendered strictly underneath `bg_ground_stream_left`
 * (via `ThreeZoneGroundLayer`):
 * - Clean full-bleed turquoise (`#5CE1E6`) -> azure (`#3B82F6`) vertical gradient (zero bank strokes).
 * - Thin luminous S-curved flow ripples and small twinkling sparkles drifting gently top-to-bottom.
 */
@Composable
fun AnimatedStreamWaterLayer(
    modifier: Modifier = Modifier,
    dayNightProgress: Float = 0f,
    weatherProgress: Float = 0f,
) {
    val clampedDayNight = dayNightProgress.coerceIn(0f, 1f)
    val clampedWeather = weatherProgress.coerceIn(0f, 1f)

    val context = LocalContext.current
    remember(context) {
        StreamBitmapTerrainMask.ensureInitialized(context)
        true
    }
    val isReducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    // Read phaseState.value strictly inside Canvas onDraw to guarantee zero per-frame recompositions
    val phaseState = if (isReducedMotion) {
        null
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "stream_water_flow")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "stream_water_phase",
        )
    }

    val palette = remember(clampedDayNight, clampedWeather) {
        buildStreamWaterPalette(clampedDayNight, clampedWeather)
    }

    // Reusable paths & sample scratch arrays so onDraw performs zero allocations at 60fps
    val currentPath = remember { Path() }
    val sparklePath = remember { Path() }
    val sampleXs = remember { FloatArray(RIBBON_SAMPLES) }
    val sampleYs = remember { FloatArray(RIBBON_SAMPLES) }
    val sampleHalfWs = remember { FloatArray(RIBBON_SAMPLES) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("animated_stream_water_layer"),
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val phase = phaseState?.value ?: 0.34f
        val activeBankSide = StreamBankVisualBridge.activeBankSide

        // 1. Full-bleed seamless turquoise (#5CE1E6) -> azure (#3B82F6) vertical gradient across Canvas
        drawRect(brush = palette.baseVerticalBrush)

        // 2. 18 thin luminous S-curved flow ribbons drifting gently from top to bottom
        for (i in FLOW_CURRENTS.indices) {
            val spec = FLOW_CURRENTS[i]
            val tCycle = ((spec.phaseOffset + phase * spec.cyclesPerLoop) % 1f + 1f) % 1f
            val p = tCycle.pow(1.75f)

            val edgeFade = smoothEdgeEnvelope(tCycle, fadeInEnd = 0.11f, fadeOutStart = 0.89f)
            if (edgeFade <= 0.01f) continue

            val ribbonLen = h * (0.045f + 0.165f * p) * spec.lengthScale
            val yHead = p * (h + ribbonLen * 0.30f)
            val yTail = yHead - ribbonLen
            if (yHead < -4f || yTail > h + 4f) continue

            val swayAngle = phase * TWO_PI * spec.swayCycles + spec.swayPhase
            val peakHalfW = (1.1f + 3.8f * p) * spec.widthScale

            for (s in 0 until RIBBON_SAMPLES) {
                val frac = s.toFloat() / (RIBBON_SAMPLES - 1).toFloat()
                val ys = yTail + ribbonLen * frac
                val ts = (ys / h).safeCoerceIn(0f, 1f)
                val centerNorm = StreamMeadowGeometry.streamCenterX(ts, activeBankSide)
                val widthNorm = StreamMeadowGeometry.streamWidth(ts, activeBankSide)
                val leftNorm = StreamMeadowGeometry.streamLeftBankX(ts, activeBankSide)
                val rightNorm = StreamMeadowGeometry.streamRightBankX(ts, activeBankSide)

                val swayNorm = sin(swayAngle + frac * 1.9f) * widthNorm * 0.032f * spec.swayAmp
                val rawXNorm = centerNorm + spec.laneOffsetFrac * (widthNorm * 0.36f) + swayNorm
                sampleXs[s] = StreamBankGeometry.safeWaterClampedX(rawXNorm, leftNorm, rightNorm, insetMargin = 0.015f) * w
                sampleYs[s] = ys
                // Smooth sine-tapered ribbon profile (0 at tips, peak at middle)
                sampleHalfWs[s] = peakHalfW * sin(frac * PI.toFloat())
            }

            currentPath.rewind()
            currentPath.moveTo(sampleXs[0], sampleYs[0])
            for (s in 1 until RIBBON_SAMPLES) {
                currentPath.lineTo(sampleXs[s] - sampleHalfWs[s], sampleYs[s])
            }
            for (s in RIBBON_SAMPLES - 2 downTo 1) {
                currentPath.lineTo(sampleXs[s] + sampleHalfWs[s], sampleYs[s])
            }
            currentPath.close()

            val depthClarity = 0.56f + 0.44f * p
            val alpha = (spec.baseAlpha * depthClarity * edgeFade).coerceIn(0.01f, 0.30f)
            val fillColor = if (spec.isIvory) palette.currentIvoryColor else palette.currentAquaColor
            drawPath(
                path = currentPath,
                color = fillColor.copy(alpha = alpha),
            )
        }

        // 3. 16 slow-drifting 4-point twinkling sparkles strictly inside [streamLeftBankX(t), streamRightBankX(t)]
        val sparkleVisibility = 0.35f + 0.65f * palette.sunVisibility
        for (i in WATER_SPARKLES.indices) {
            val spec = WATER_SPARKLES[i]
            val tCycle = ((spec.phaseOffset + phase * spec.cyclesPerLoop) % 1f + 1f) % 1f
            val p = tCycle.pow(1.65f)
            val edgeFade = smoothEdgeEnvelope(tCycle, fadeInEnd = 0.08f, fadeOutStart = 0.91f)
            if (edgeFade <= 0.01f) continue

            val twinkleRaw = 0.5f + 0.5f * sin(phase * TWO_PI * spec.twinkleCycles + spec.twinklePhase)
            val twinkle = twinkleRaw * twinkleRaw
            val sparkleAlpha = (0.18f + 0.68f * twinkle) * edgeFade * sparkleVisibility
            if (sparkleAlpha <= 0.02f) continue

            val ts = p.safeCoerceIn(0f, 1f)
            val leftNorm = StreamMeadowGeometry.streamLeftBankX(ts, activeBankSide)
            val rightNorm = StreamMeadowGeometry.streamRightBankX(ts, activeBankSide)
            val centerNorm = (leftNorm + rightNorm) * 0.5f
            val widthNorm = (rightNorm - leftNorm).coerceAtLeast(0.05f)
            val sxNorm = StreamBankGeometry.safeWaterClampedX(
                rawX = centerNorm + spec.laneOffsetFrac * (widthNorm * 0.36f),
                leftBank = leftNorm,
                rightBank = rightNorm,
                insetMargin = 0.018f,
            )

            val sx = sxNorm * w
            val sy = ts * h
            val r = (2.0f + 4.4f * ts) * spec.sizeScale * (0.72f + 0.42f * twinkle)
            val innerR = r * 0.24f

            drawCircle(
                color = palette.sparkleColor.copy(alpha = sparkleAlpha * 0.26f),
                radius = r * 1.12f,
                center = Offset(sx, sy),
            )

            sparklePath.rewind()
            sparklePath.moveTo(sx, sy - r)
            sparklePath.lineTo(sx + innerR, sy - innerR)
            sparklePath.lineTo(sx + r * 0.85f, sy)
            sparklePath.lineTo(sx + innerR, sy + innerR)
            sparklePath.lineTo(sx, sy + r)
            sparklePath.lineTo(sx - innerR, sy + innerR)
            sparklePath.lineTo(sx - r * 0.85f, sy)
            sparklePath.lineTo(sx - innerR, sy - innerR)
            sparklePath.close()

            drawPath(
                path = sparklePath,
                color = palette.sparkleColor.copy(alpha = sparkleAlpha.coerceIn(0f, 0.90f)),
            )
        }

        // Clean turquoise-azure water base + thin drifting flow ribbons + twinkling sparkles (zero stroke paths)
    }
}

private fun buildStreamWaterPalette(
    dayNightProgress: Float,
    weatherProgress: Float,
): StreamWaterPalette {
    // Smooth turquoise (#5CE1E6) -> vivid sky azure (#3B82F6) water gradient adapted for sunset/night/rain
    val shallowDay = Color(0xFF5CE1E6)
    val midShallowDay = Color(0xFF52CBEF)
    val midDeepDay = Color(0xFF47A7F4)
    val deepDay = Color(0xFF3B82F6)

    val shallowSunset = Color(0xFFF6B97A)
    val midShallowSunset = Color(0xFF59B3B8)
    val midDeepSunset = Color(0xFF3E78A8)
    val deepSunset = Color(0xFF284B78)

    val shallowNight = Color(0xFF2B5278)
    val midShallowNight = Color(0xFF224268)
    val midDeepNight = Color(0xFF1A365D)
    val deepNight = Color(0xFF122645)

    val (rawTop, rawUpperMid, rawLowerMid, rawBot) = if (dayNightProgress <= 0.5f) {
        val t = dayNightProgress / 0.5f
        WaterColorQuad(
            lerp(shallowDay, shallowSunset, t),
            lerp(midShallowDay, midShallowSunset, t),
            lerp(midDeepDay, midDeepSunset, t),
            lerp(deepDay, deepSunset, t),
        )
    } else {
        val t = (dayNightProgress - 0.5f) / 0.5f
        WaterColorQuad(
            lerp(shallowSunset, shallowNight, t),
            lerp(midShallowSunset, midShallowNight, t),
            lerp(midDeepSunset, midDeepNight, t),
            lerp(deepSunset, deepNight, t),
        )
    }

    val rainShallow = Color(0xFF6698A8)
    val rainDeep = Color(0xFF2E4F69)
    val rainWeight = weatherProgress * 0.44f

    val topColor = lerp(rawTop, rainShallow, rainWeight)
    val upperMidColor = lerp(rawUpperMid, rainShallow, rainWeight * 0.85f)
    val lowerMidColor = lerp(rawLowerMid, rainDeep, rainWeight * 0.85f)
    val botColor = lerp(rawBot, rainDeep, rainWeight)

    val baseVerticalBrush = Brush.verticalGradient(
        colors = listOf(topColor, upperMidColor, lowerMidColor, botColor),
    )

    val sunDay = Color(0xFFFFF4BD)
    val sunSunset = Color(0xFFFFC173)
    val moonNight = Color(0xFFD6E6FF)
    val rawReflection = if (dayNightProgress <= 0.5f) {
        lerp(sunDay, sunSunset, dayNightProgress / 0.5f)
    } else {
        lerp(sunSunset, moonNight, (dayNightProgress - 0.5f) / 0.5f)
    }
    val reflectionHighlightColor = lerp(rawReflection, Color(0xFFD8E6F2), weatherProgress * 0.50f)

    val sunVisibility = (1f - weatherProgress * 0.68f).coerceIn(0.22f, 1f) *
        (1f - dayNightProgress * 0.28f)

    val currentIvoryColor = lerp(
        Color(0xFFFFFDF5),
        Color(0xFFC9DDF5),
        dayNightProgress * 0.65f,
    )
    val currentAquaColor = lerp(
        Color(0xFFA7F3F5),
        Color(0xFF5D92BA),
        dayNightProgress * 0.72f,
    )
    val sparkleColor = lerp(
        reflectionHighlightColor,
        Color.White,
        0.52f,
    )

    return StreamWaterPalette(
        baseVerticalBrush = baseVerticalBrush,
        currentIvoryColor = currentIvoryColor,
        currentAquaColor = currentAquaColor,
        sparkleColor = sparkleColor,
        sunVisibility = sunVisibility,
    )
}

private data class WaterColorQuad(
    val top: Color,
    val upperMid: Color,
    val lowerMid: Color,
    val bot: Color,
)

private fun smoothEdgeEnvelope(
    t: Float,
    fadeInEnd: Float,
    fadeOutStart: Float,
): Float {
    val fadeIn = (t / fadeInEnd).coerceIn(0f, 1f)
    val fadeOut = ((1f - t) / (1f - fadeOutStart)).coerceIn(0f, 1f)
    return minOf(fadeIn, fadeOut)
}
