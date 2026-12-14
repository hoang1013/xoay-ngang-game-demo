package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DepthLane
import com.example.model.EntityWorldScaleConfig
import com.example.model.GentleTokenFlight
import com.example.model.SeedKind
import com.example.model.StoneSnailMinigameState
import com.example.model.planting.PlantSeedType
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import kotlin.math.PI
import kotlin.math.sin

@DrawableRes
private fun gentleDigitDrawableRes(ch: Char): Int? = when (ch) {
    '0' -> R.drawable.gentle_digit_0
    '1' -> R.drawable.gentle_digit_1
    '2' -> R.drawable.gentle_digit_2
    '3' -> R.drawable.gentle_digit_3
    '4' -> R.drawable.gentle_digit_4
    '5' -> R.drawable.gentle_digit_5
    '6' -> R.drawable.gentle_digit_6
    '7' -> R.drawable.gentle_digit_7
    '8' -> R.drawable.gentle_digit_8
    '9' -> R.drawable.gentle_digit_9
    else -> null
}

@Composable
fun OutlinedGlyphToken(
    text: String,
    fillColor: Color,
    depthLane: DepthLane,
    tiltZDeg: Float,
    isSettled: Boolean,
    isDragging: Boolean,
    fadeAlpha: Float = 1f,
    showCountingDots: Boolean = false,
    countingDotCount: Int = 0,
    isHintHighlighted: Boolean = false,
    lockRestingTilt: Boolean = false,
    tokenScale: Float = 1.0f,
    useSoft3dBubbleStyle: Boolean = false,
    isFlyingToTree: Boolean = false,
    parabolaScale: Float = 1.0f,
    gentleShakeSec: Float = 0f,
    gentlePulseSec: Float = 0f,
    stoneGuideGlowSec: Float = 0f,
    softGlowAlpha: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val safeTokenScale = tokenScale.coerceIn(0.8f, 2.5f)

    // 2.5D pose: lies tilted backward 30° when resting on grass, stands upright (0°) immediately on drag or flight.
    // Numbers keep a locked resting tilt on grass so slides/contacts never wobble or flip rotationX/rotationZ.
    val targetTiltBack = when {
        isDragging || isFlyingToTree -> 0f
        lockRestingTilt -> 30f
        isSettled -> 30f
        else -> 14f
    }
    val targetTiltZ = if (isDragging || isFlyingToTree) 0f else tiltZDeg.coerceIn(-45f, 45f)
    val targetScale = depthLane.depthScale * (if (isDragging) 1.18f else 1f)

    val animTiltBack by animateFloatAsState(
        targetValue = targetTiltBack,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tilt_back",
    )
    val animTiltZ by animateFloatAsState(
        targetValue = targetTiltZ,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "tilt_z",
    )
    val animScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "depth_scale",
    )

    val isExpressionCard = text.length >= 3
    val baseFontSizeSp = when {
        text.length >= 5 -> 15f
        text.length == 4 -> 17f
        text.length == 3 -> 20f
        text.length == 2 -> 32f
        else -> 40f
    }
    val fontSizeSp = (baseFontSizeSp * safeTokenScale).sp
    val fontSizePx = with(density) { fontSizeSp.toPx() }
    val baseStyle = LocalTextStyle.current.copy(
        fontFamily = Baloo2FontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSizeSp,
        lineHeight = fontSizeSp * 1.05f,
    )

    val outlineStrokePx = with(density) {
        ((if (isExpressionCard) 1.8f else 3.2f) * safeTokenScale).dp.toPx()
    }
    val sideDepthPx = with(density) {
        val baseSide = when {
            isExpressionCard -> 2.8f
            useSoft3dBubbleStyle -> if (isDragging) 9.4f else 8.4f
            isDragging -> 7.0f
            else -> 6.2f
        }
        (baseSide * safeTokenScale).dp.toPx()
    }
    val sideShiftXPx = with(density) {
        val baseShift = when {
            isExpressionCard -> 0.9f
            useSoft3dBubbleStyle -> 2.6f
            else -> 1.8f
        }
        (baseShift * safeTokenScale).dp.toPx()
    }
    val bevelLiftPx = with(density) { (1.0f * safeTokenScale).dp.toPx() }

    // Standard sculpted palette
    val inkOutlineColor = lerp(fillColor, Color(0xFF1A0E08), 0.76f)
    val deepSideColor = lerp(fillColor, Color(0xFF1F120C), 0.58f)
    val midSideColor = lerp(fillColor, Color(0xFF28170F), 0.34f)
    val topSpecColor = lerp(fillColor, Color.White, 0.58f)
    val bottomFaceColor = lerp(fillColor, Color(0xFF180C06), 0.16f)
    val topFaceColor = lerp(fillColor, Color.White, 0.28f)

    val useGentleDigitSprites = useSoft3dBubbleStyle &&
        text.isNotEmpty() &&
        text.all { it in '0'..'9' }

    val layoutResult = textMeasurer.measure(text = text, style = baseStyle)
    val sevenIndices = text.indices.filter { text[it] == '7' }

    val hintGlowPulse = if (isHintHighlighted && !isDragging && !isFlyingToTree) {
        val pulse = rememberInfiniteTransition(label = "token_hint_glow")
        val v by pulse.animateFloat(
            initialValue = 0.48f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(560, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "token_hint_glow_alpha",
        )
        v
    } else {
        0f
    }

    val shakeFraction = (gentleShakeSec / GentleTokenFlight.WRONG_SHAKE_DURATION_SEC).coerceIn(0f, 1f)
    val shakeWave = sin(shakeFraction * 4f * PI.toFloat()) * shakeFraction
    val shakeTranslationPx = with(density) { (8.dp.toPx() * safeTokenScale) * shakeWave }
    val shakeTiltDeg = 9f * shakeWave

    val pulseFraction = (gentlePulseSec / GentleTokenFlight.SMALLEST_PULSE_DURATION_SEC).coerceIn(0f, 1f)
    val pulseGlow = sin(pulseFraction * PI.toFloat()).coerceAtLeast(0f)
    val pulseScaleBonus = 1f + 0.14f * pulseGlow

    // Post-stone-merge impact pop (first 0.42s) + soft glowing golden hint rim (~1.6–2.0s)
    val totalGuideSec = StoneSnailMinigameState.TOKEN_POST_MERGE_GUIDE_SEC
    val popDurSec = StoneSnailMinigameState.TOKEN_MERGE_POP_SEC
    val stoneGuideActive = stoneGuideGlowSec > 0.005f && !isDragging && !isFlyingToTree
    val stoneMergePopProgress = if (stoneGuideActive) {
        val elapsedSinceMerge = (totalGuideSec - stoneGuideGlowSec).coerceAtLeast(0f)
        if (elapsedSinceMerge < popDurSec) (elapsedSinceMerge / popDurSec).coerceIn(0f, 1f) else 1f
    } else {
        1f
    }
    val stoneMergePopWave = if (stoneMergePopProgress < 1f) {
        sin(stoneMergePopProgress * PI.toFloat()).coerceAtLeast(0f)
    } else {
        0f
    }
    val stoneGuideFadeOut = if (stoneGuideActive) {
        (stoneGuideGlowSec / 0.35f).coerceIn(0f, 1f)
    } else {
        0f
    }
    val stoneGuideBreathing = if (stoneGuideActive) {
        val breath = 0.72f + 0.28f * sin(stoneGuideGlowSec * 6.5f)
        (breath * stoneGuideFadeOut).coerceIn(0f, 1f)
    } else {
        0f
    }
    val stoneMergeScaleBonus = 1f + 0.30f * stoneMergePopWave + 0.05f * stoneGuideBreathing

    val effectiveRenderScale = animScale * (if (isFlyingToTree) parabolaScale else 1f) * pulseScaleBonus * stoneMergeScaleBonus
    val boxWidthDp = ((if (isExpressionCard) EntityWorldScaleConfig.EXPRESSION_CARD_WIDTH_DP else EntityWorldScaleConfig.STANDARD_TOKEN_SIZE_DP) * safeTokenScale).dp
    val boxHeightDp = (EntityWorldScaleConfig.STANDARD_TOKEN_SIZE_DP * safeTokenScale).dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = boxWidthDp, height = boxHeightDp)
            .alpha(fadeAlpha),
    ) {
        // Gentle ambient number glow (keeps numbers subtly luminous & clear against grass or night shade)
        val clampedSoftGlow = softGlowAlpha.coerceIn(0f, 1f)
        if (clampedSoftGlow > 0.01f) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = false
                        scaleX = effectiveRenderScale
                        scaleY = effectiveRenderScale
                    },
            ) {
                if (!size.isSafeCanvasSize()) return@Canvas
                val r = safeGradientRadius(size.minDimension * 0.80f)
                drawCircle(
                    brush = safeRadialGradient(
                        0.0f to Color(0xFFFFFDE7).copy(alpha = 0.72f * clampedSoftGlow),
                        0.45f to Color(0xFFFFF59D).copy(alpha = 0.36f * clampedSoftGlow),
                        0.78f to Color(0xFFFFE082).copy(alpha = 0.14f * clampedSoftGlow),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
            }
        }

        // Warm golden invitation halo (Gentle Lv 1-5 continuous; Lv 6-16 & Default after idle; wrong tap pulse; or post-stone merge guide)
        val combinedGlowAlpha = maxOf(hintGlowPulse, pulseGlow, stoneGuideBreathing)
        if (combinedGlowAlpha > 0.01f) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        clip = false
                        scaleX = effectiveRenderScale * (1.06f + 0.16f * combinedGlowAlpha + 0.18f * stoneMergePopWave)
                        scaleY = effectiveRenderScale * (1.06f + 0.16f * combinedGlowAlpha + 0.18f * stoneMergePopWave)
                    },
            ) {
                if (!size.isSafeCanvasSize()) return@Canvas
                val r = safeGradientRadius(size.minDimension * 0.60f)
                drawCircle(
                    brush = safeRadialGradient(
                        colors = listOf(
                            Color(0xFFFFF59D).copy(alpha = (0.78f + 0.20f * stoneMergePopWave).coerceAtMost(0.96f) * combinedGlowAlpha),
                            Color(0xFFFFB300).copy(alpha = 0.42f * combinedGlowAlpha),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
                drawCircle(
                    color = Color(0xFFFFD54F).copy(alpha = 0.90f * combinedGlowAlpha),
                    radius = r * 0.80f,
                    center = center,
                    style = Stroke(width = (4.5f + 2.2f * stoneMergePopWave) * safeTokenScale),
                )
            }
        }

        // Soft ground shadow beneath the 3D sculpted glyph (fades smoothly when flying into tree mouth)
        if (!isFlyingToTree) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = effectiveRenderScale * (if (isDragging) 0.62f else 1.0f)
                        scaleY = effectiveRenderScale * (if (isDragging) 0.62f else 1.0f)
                        translationX = shakeTranslationPx
                    },
            ) {
                val shadowAlpha = if (isDragging) 0.18f else 0.34f
                val yOffset = if (isDragging) size.height * 0.88f else size.height * 0.74f
                drawOval(
                    color = Color(0xFF0E2912).copy(alpha = shadowAlpha),
                    topLeft = Offset(size.width * 0.14f, yOffset),
                    size = Size(size.width * 0.72f, size.height * 0.22f),
                )
            }
        }

        if (useGentleDigitSprites) {
            val digitHeightDp = when {
                text.length >= 3 -> boxHeightDp * 0.50f
                text.length == 2 -> boxHeightDp * 0.66f
                else -> boxHeightDp * 0.82f
            }
            val digitOverlapDp = if (text.length >= 2) (-3.5f * safeTokenScale).dp else 0.dp
            Row(
                horizontalArrangement = Arrangement.spacedBy(digitOverlapDp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = effectiveRenderScale
                        scaleY = effectiveRenderScale
                        translationX = shakeTranslationPx
                        rotationX = animTiltBack
                        rotationZ = (if (lockRestingTilt && !isDragging && !isFlyingToTree) targetTiltZ else animTiltZ) + shakeTiltDeg
                        cameraDistance = 12f * density.density
                    },
            ) {
                text.forEach { ch ->
                    val resId = gentleDigitDrawableRes(ch)
                    if (resId != null) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(digitHeightDp),
                        )
                    }
                }
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = effectiveRenderScale
                        scaleY = effectiveRenderScale
                        translationX = shakeTranslationPx
                        rotationX = animTiltBack
                        rotationZ = (if (lockRestingTilt && !isDragging && !isFlyingToTree) targetTiltZ else animTiltZ) + shakeTiltDeg
                        cameraDistance = 12f * density.density
                    },
            ) {
                val topLeftX = (size.width - layoutResult.size.width) / 2f
                val dotShiftY = if (showCountingDots && countingDotCount in 1..10) -size.height * 0.11f else 0f
                val topLeftY = (size.height - layoutResult.size.height) / 2f - bevelLiftPx + dotShiftY
                val basePos = Offset(topLeftX, topLeftY)
                val extrusionSteps = if (isExpressionCard) 4 else 7

                // Arithmetic expression card pill backdrop for clear readability (Lv 10 / 13 / 14-16)
                if (isExpressionCard) {
                    val padX = size.width * 0.05f
                    val cardTop = size.height * 0.16f
                    val cardH = size.height * 0.62f
                    drawRoundRect(
                        color = Color(0xFFFFFDF5),
                        topLeft = Offset(padX, cardTop),
                        size = Size(size.width - padX * 2f, cardH),
                        cornerRadius = CornerRadius(18f, 18f),
                    )
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(padX, cardTop),
                        size = Size(size.width - padX * 2f, cardH),
                        cornerRadius = CornerRadius(18f, 18f),
                        style = Stroke(width = 5f),
                    )
                }

                // 1. Crisp warm dark outer contour wrapping the 3D back-wall & silhouette
                for (step in extrusionSteps downTo 0) {
                    val frac = step.toFloat() / extrusionSteps
                    val offset = Offset(sideShiftXPx * frac, sideDepthPx * frac)
                    drawText(
                        textMeasurer = textMeasurer,
                        text = text,
                        topLeft = basePos + offset,
                        style = baseStyle.copy(
                            color = inkOutlineColor,
                            drawStyle = Stroke(
                                width = outlineStrokePx * 2f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        ),
                    )
                    drawSevenCrossbars(
                        layoutResult = layoutResult,
                        sevenIndices = sevenIndices,
                        origin = basePos + offset,
                        fontSizePx = fontSizePx,
                        color = inkOutlineColor,
                        extraExpandPx = outlineStrokePx,
                    )
                }

                // 2. Stepped 3D extruded depth walls
                for (step in extrusionSteps downTo 1) {
                    val frac = step.toFloat() / extrusionSteps
                    val offset = Offset(sideShiftXPx * frac, sideDepthPx * frac)
                    val wallColor = lerp(midSideColor, deepSideColor, frac)
                    drawText(
                        textMeasurer = textMeasurer,
                        text = text,
                        topLeft = basePos + offset,
                        style = baseStyle.copy(color = wallColor),
                    )
                    drawSevenCrossbars(
                        layoutResult = layoutResult,
                        sevenIndices = sevenIndices,
                        origin = basePos + offset,
                        fontSizePx = fontSizePx,
                        color = wallColor,
                    )
                }

                // 3. Top glossy bevel edge highlight
                drawText(
                    textMeasurer = textMeasurer,
                    text = text,
                    topLeft = basePos + Offset(-bevelLiftPx * 0.45f, -bevelLiftPx),
                    style = baseStyle.copy(color = topSpecColor),
                )
                drawSevenCrossbars(
                    layoutResult = layoutResult,
                    sevenIndices = sevenIndices,
                    origin = basePos + Offset(-bevelLiftPx * 0.45f, -bevelLiftPx),
                    fontSizePx = fontSizePx,
                    color = topSpecColor,
                )

                // 4. Vivid two-tone candy/enamel front face
                val faceBrush = Brush.verticalGradient(
                    colors = listOf(topFaceColor, fillColor, bottomFaceColor),
                    startY = topLeftY,
                    endY = topLeftY + layoutResult.size.height.toFloat(),
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = text,
                    topLeft = basePos,
                    style = baseStyle.copy(brush = faceBrush),
                )
                drawSevenCrossbars(
                    layoutResult = layoutResult,
                    sevenIndices = sevenIndices,
                    origin = basePos,
                    fontSizePx = fontSizePx,
                    color = fillColor,
                    highlightStripColor = topSpecColor.copy(alpha = 0.72f),
                )

                // 5. Optional visual counting dots (only when explicitly enabled)
                if (showCountingDots && countingDotCount in 1..10) {
                    val dots = countingDotCount
                    val cols = minOf(5, dots)
                    val rows = if (dots > 5) 2 else 1
                    val dotRadius = size.width * 0.044f
                    val spacingX = dotRadius * 2.55f
                    val spacingY = dotRadius * 2.45f
                    val startY = size.height * 0.76f - (rows - 1) * spacingY * 0.35f
                    for (r in 0 until rows) {
                        val rowCount = if (r == 0) cols else (dots - cols)
                        val rowWidth = (rowCount - 1) * spacingX
                        val startX = (size.width - rowWidth) / 2f
                        val cy = startY + r * spacingY
                        for (c in 0 until rowCount) {
                            val cx = startX + c * spacingX
                            drawCircle(
                                color = Color.White,
                                radius = dotRadius * 1.28f,
                                center = Offset(cx, cy),
                            )
                            drawCircle(
                                color = fillColor,
                                radius = dotRadius,
                                center = Offset(cx, cy),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawSevenCrossbars(
    layoutResult: TextLayoutResult,
    sevenIndices: List<Int>,
    origin: Offset,
    fontSizePx: Float,
    color: Color,
    extraExpandPx: Float = 0f,
    highlightStripColor: Color? = null,
) {
    if (sevenIndices.isEmpty()) return
    val baseline = layoutResult.firstBaseline
    val barThickness = fontSizePx * 0.132f + extraExpandPx * 1.4f
    val barYCenter = origin.y + baseline - fontSizePx * 0.34f

    for (idx in sevenIndices) {
        val box = layoutResult.getBoundingBox(idx)
        val boxW = (box.right - box.left).coerceAtLeast(fontSizePx * 0.36f)
        val barWidth = boxW * 0.56f + extraExpandPx * 1.6f
        val barCenterX = origin.x + box.left + boxW * 0.50f
        val left = barCenterX - barWidth / 2f
        val top = barYCenter - barThickness / 2f
        val corner = CornerRadius(barThickness * 0.48f, barThickness * 0.48f)

        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(barWidth, barThickness),
            cornerRadius = corner,
        )
        if (highlightStripColor != null) {
            drawRoundRect(
                color = highlightStripColor,
                topLeft = Offset(left + barWidth * 0.14f, top + barThickness * 0.16f),
                size = Size(barWidth * 0.72f, barThickness * 0.26f),
                cornerRadius = corner,
            )
        }
    }
}

@Composable
fun UnboxedSeedToken(
    kind: SeedKind,
    depthLane: DepthLane,
    tiltZDeg: Float,
    isSettled: Boolean,
    plantSeedType: PlantSeedType? = null,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val animTiltBack by animateFloatAsState(
        targetValue = if (isSettled) 30f else 12f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "seed_tilt_back",
    )
    val mainColor = when {
        plantSeedType != null -> plantSeedAccentColor(plantSeedType)
        kind == SeedKind.KNOWLEDGE_TREE -> LeafGreen
        kind == SeedKind.OTHER_PLANT -> HoneyOrange
        else -> Color(0xFFF59E0B)
    }
    val outlineColor = lerp(mainColor, Color(0xFF142414), 0.65f)
    val sideColor = lerp(mainColor, Color(0xFF142414), 0.40f)
    val glyph = when (kind) {
        SeedKind.KNOWLEDGE_TREE -> Icons.Rounded.Eco
        SeedKind.OTHER_PLANT -> Icons.Rounded.AutoAwesome
        SeedKind.LETTER_SEED -> Icons.Rounded.Eco
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(52.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = depthLane.depthScale
                    scaleY = depthLane.depthScale
                },
        ) {
            drawOval(
                color = Color(0xFF142E14).copy(alpha = 0.32f),
                topLeft = Offset(size.width * 0.20f, size.height * 0.72f),
                size = Size(size.width * 0.60f, size.height * 0.19f),
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.graphicsLayer {
                scaleX = depthLane.depthScale
                scaleY = depthLane.depthScale
                rotationX = animTiltBack
                rotationZ = tiltZDeg.coerceIn(-45f, 45f)
                cameraDistance = 12f * density.density
            },
        ) {
            if (plantSeedType != null) {
                PlantSeedIcon(
                    seedType = plantSeedType,
                    modifier = Modifier.size(34.dp),
                )
            } else {
                val depthPx = with(density) { 4.2.dp.toPx() }
                for (step in 3 downTo 0) {
                    val frac = step / 3f
                    Icon(
                        imageVector = glyph,
                        contentDescription = null,
                        tint = outlineColor,
                        modifier = Modifier
                            .size(34.dp)
                            .graphicsLayer { translationY = depthPx * frac },
                    )
                }
                for (step in 3 downTo 1) {
                    val frac = step / 3f
                    Icon(
                        imageVector = glyph,
                        contentDescription = null,
                        tint = sideColor,
                        modifier = Modifier
                            .size(30.dp)
                            .graphicsLayer { translationY = depthPx * frac },
                    )
                }
                Icon(
                    imageVector = glyph,
                    contentDescription = kind.titleVi,
                    tint = mainColor,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
    }
}
