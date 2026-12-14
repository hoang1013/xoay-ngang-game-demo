package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.TreeGeometryHelper
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val VINE_SEED_REST_NORM_X = 0.34f
private const val VINE_SEED_REST_NORM_Y = 0.75f
private const val VINE_DROP_ACCEPT_RADIUS = 0.145f

/**
 * Interactive Climbing Vine Seed ("Hạt Giống Dây Leo") overlay for Lv 8–16 LOWER_ROOT meadow
 * + post-plant green/gold sparkle burst (`~0.6s`).
 *
 * Supports BOTH kid-friendly planting gestures:
 * - Drag & Drop onto left/right glowing moist-soil root rings (`plantClimbingVine(-1)` / `plantClimbingVine(+1)`).
 * - Direct Tap (`drag < 14dp`): seed hops along a joyful 0.42s parabolic arc onto the left root spot & plants automatically.
 */
@Composable
fun VineSeedOverlay(
    showSeed: Boolean,
    treeLevel: Int,
    cameraZoom: Float,
    cameraPanY: Float,
    treeHeightFraction: Float,
    vineRootSide: Int,
    vinePlantSparkleTrigger: Int,
    onPlantVine: (rootSide: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!showSeed && vinePlantSparkleTrigger <= 0) return

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val infinite = rememberInfiniteTransition(label = "vine_seed_idle")
    val pulsePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vine_seed_pulse",
    )

    // Post-plant sparkle burst (~0.6s) at the planted root spot (touch-through)
    val sparkleProgress = remember { Animatable(1f) }
    var lastSparkleTrigger by remember { mutableStateOf(vinePlantSparkleTrigger) }
    LaunchedEffect(vinePlantSparkleTrigger) {
        if (vinePlantSparkleTrigger > 0 && vinePlantSparkleTrigger != lastSparkleTrigger) {
            lastSparkleTrigger = vinePlantSparkleTrigger
            sparkleProgress.snapTo(0f)
            sparkleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            )
        }
    }

    // Drag & tap-arc state (reset cleanly if seed hides/reappears)
    var isDragging by remember { mutableStateOf(false) }
    var isTapFlying by remember { mutableStateOf(false) }
    var dragNormX by remember { mutableFloatStateOf(VINE_SEED_REST_NORM_X) }
    var dragNormY by remember { mutableFloatStateOf(VINE_SEED_REST_NORM_Y) }
    val snapBackX = remember { Animatable(VINE_SEED_REST_NORM_X) }
    val snapBackY = remember { Animatable(VINE_SEED_REST_NORM_Y) }
    val tapArcProgress = remember { Animatable(0f) }

    LaunchedEffect(showSeed) {
        if (!showSeed) {
            isDragging = false
            isTapFlying = false
            dragNormX = VINE_SEED_REST_NORM_X
            dragNormY = VINE_SEED_REST_NORM_Y
            snapBackX.snapTo(VINE_SEED_REST_NORM_X)
            snapBackY.snapTo(VINE_SEED_REST_NORM_Y)
            tapArcProgress.snapTo(0f)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val aspectRatio = (widthPx / heightPx).coerceIn(0.45f, 2.60f)

        val baseBarkHalfWNorm = TreeGeometryHelper.trunkBarkHalfWidthNorm(
            level = treeLevel,
            viewportWidthOverHeight = aspectRatio,
            cameraZoom = cameraZoom,
            heightFraction = treeHeightFraction,
        )
        val rootFlareHalfWNorm = baseBarkHalfWNorm * TreeGeometryHelper.trunkVineWidthTaperFactor(treeLevel, 0f)
        val soilGapNorm = (0.024f / aspectRatio).coerceIn(0.012f, 0.026f)
        val leftRootNormX = (TreeGeometryHelper.TREE_CENTER_X - rootFlareHalfWNorm - soilGapNorm).coerceIn(0.22f, 0.45f)
        val rightRootNormX = (TreeGeometryHelper.TREE_CENTER_X + rootFlareHalfWNorm + soilGapNorm).coerceIn(0.55f, 0.78f)
        val rootWorldNormY = TreeGeometryHelper.TREE_GROUND_Y + 0.014f
        val rootScreenNormY = TreeGeometryHelper.worldToScreenNormY(rootWorldNormY, cameraPanY)

        // Active seed world position (rest / dragging / tap-flight arc)
        val curWorldX: Float
        val curWorldY: Float
        val seedScale: Float
        if (isTapFlying) {
            val t = tapArcProgress.value.coerceIn(0f, 1f)
            val arcLift = sin(t * PI.toFloat()) * 0.165f
            curWorldX = VINE_SEED_REST_NORM_X + (leftRootNormX - VINE_SEED_REST_NORM_X) * t
            curWorldY = VINE_SEED_REST_NORM_Y + (rootWorldNormY - VINE_SEED_REST_NORM_Y) * t - arcLift
            seedScale = 1f + sin(t * PI.toFloat()) * 0.18f - t * 0.16f
        } else if (isDragging) {
            curWorldX = dragNormX
            curWorldY = dragNormY
            seedScale = 1.16f
        } else {
            curWorldX = snapBackX.value
            curWorldY = snapBackY.value
            seedScale = 1f + 0.055f * sin(pulsePhase)
        }
        val curScreenNormY = TreeGeometryHelper.worldToScreenNormY(curWorldY, cameraPanY)

        val distLeft = hypot((curWorldX - leftRootNormX) * aspectRatio, curWorldY - rootWorldNormY)
        val distRight = hypot((curWorldX - rightRootNormX) * aspectRatio, curWorldY - rootWorldNormY)
        val hoveringLeft = isDragging && distLeft <= VINE_DROP_ACCEPT_RADIUS && distLeft <= distRight
        val hoveringRight = isDragging && distRight <= VINE_DROP_ACCEPT_RADIUS && distRight < distLeft

        // 1) Touch-through layer: Drag destination soil rings + post-plant green-gold sparkles
        if ((showSeed && isDragging) || sparkleProgress.value < 0.995f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (showSeed && isDragging) {
                    val pulse = 0.5f + 0.5f * sin(pulsePhase * 2f)
                    drawRootPlantingRing(
                        center = Offset(leftRootNormX * size.width, rootScreenNormY * size.height),
                        isHighlighted = hoveringLeft,
                        pulse = pulse,
                        density = density.density,
                    )
                    drawRootPlantingRing(
                        center = Offset(rightRootNormX * size.width, rootScreenNormY * size.height),
                        isHighlighted = hoveringRight,
                        pulse = pulse,
                        density = density.density,
                    )
                }

                if (sparkleProgress.value < 0.995f) {
                    val sparkX = (if (vineRootSide >= 0) rightRootNormX else leftRootNormX) * size.width
                    val sparkY = rootScreenNormY * size.height
                    drawPlantingSparkles(
                        origin = Offset(sparkX, sparkY),
                        progress = sparkleProgress.value,
                        density = density.density,
                    )
                }
            }
        }

        // 2) Interactive Vine Seed hitbox (>= 58dp) positioned strictly over the seed (rest of screen stays 100% touch-through!)
        if (showSeed) {
            val hitboxDp = 60.dp
            val hitboxPx = with(density) { hitboxDp.toPx() }
            val tapDragSlopPx = with(density) { 14.dp.toPx() }
            val idleBobPx = if (!isDragging && !isTapFlying) {
                sin(pulsePhase) * with(density) { 3.5.dp.toPx() }
            } else {
                0f
            }

            val seedCenterX = curWorldX * widthPx
            val seedCenterY = curScreenNormY * heightPx + idleBobPx
            val offsetX = (seedCenterX - hitboxPx * 0.5f).roundToInt()
            val offsetY = (seedCenterY - hitboxPx * 0.5f).roundToInt()

            Canvas(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .size(hitboxDp)
                    .testTag("climbing_vine_seed")
                    .semantics { contentDescription = "Hạt giống dây leo" }
                    .pointerInput(treeLevel, leftRootNormX, rightRootNormX, rootWorldNormY, aspectRatio, widthPx, heightPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (isTapFlying) return@awaitEachGesture
                            down.consume()

                            var totalMovedPx = 0f
                            var startedDrag = false
                            var liveX = snapBackX.value
                            var liveY = snapBackY.value

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val delta = change.positionChange()
                                if (delta != Offset.Zero) {
                                    totalMovedPx += hypot(delta.x.toDouble(), delta.y.toDouble()).toFloat()
                                    liveX = (liveX + delta.x / widthPx).coerceIn(0.08f, 0.92f)
                                    liveY = (liveY + delta.y / heightPx).coerceIn(0.24f, 0.90f)
                                    if (!startedDrag && totalMovedPx >= tapDragSlopPx) {
                                        startedDrag = true
                                        isDragging = true
                                    }
                                    if (startedDrag) {
                                        dragNormX = liveX
                                        dragNormY = liveY
                                    }
                                    change.consume()
                                }
                            }

                            if (!startedDrag && totalMovedPx < tapDragSlopPx) {
                                // Direct Tap-to-Plant: joyful ~0.42s parabolic arc onto left root spot
                                isDragging = false
                                isTapFlying = true
                                scope.launch {
                                    tapArcProgress.snapTo(0f)
                                    tapArcProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                                    )
                                    isTapFlying = false
                                    onPlantVine(-1)
                                }
                            } else {
                                // Drag & Drop evaluation (isotropic distance to left/right root soil spots)
                                isDragging = false
                                val dLeft = hypot((liveX - leftRootNormX) * aspectRatio, liveY - rootWorldNormY)
                                val dRight = hypot((liveX - rightRootNormX) * aspectRatio, liveY - rootWorldNormY)
                                when {
                                    dLeft <= VINE_DROP_ACCEPT_RADIUS && dLeft <= dRight -> onPlantVine(-1)
                                    dRight <= VINE_DROP_ACCEPT_RADIUS -> onPlantVine(1)
                                    else -> {
                                        scope.launch {
                                            snapBackX.snapTo(liveX)
                                            snapBackY.snapTo(liveY)
                                            launch {
                                                snapBackX.animateTo(
                                                    VINE_SEED_REST_NORM_X,
                                                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
                                                )
                                            }
                                            launch {
                                                snapBackY.animateTo(
                                                    VINE_SEED_REST_NORM_Y,
                                                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
            ) {
                drawVineSeedArt(
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    seedVisualRadiusPx = with(density) { 20.dp.toPx() } * seedScale,
                    pulsePhase = pulsePhase,
                    isDragging = isDragging,
                )
            }
        }
    }
}

private fun DrawScope.drawRootPlantingRing(
    center: Offset,
    isHighlighted: Boolean,
    pulse: Float,
    density: Float,
) {
    val rx = (if (isHighlighted) 29f else 24f) * density * (0.95f + 0.08f * pulse)
    val ry = rx * 0.48f
    val fillAlpha = if (isHighlighted) 0.34f else 0.20f
    val strokeAlpha = if (isHighlighted) 0.96f else 0.72f

    // Soft glowing moist-soil oval
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFA7F15C).copy(alpha = fillAlpha + 0.12f * pulse),
                Color(0xFF4BA832).copy(alpha = fillAlpha * 0.55f),
                Color.Transparent,
            ),
            center = center,
            radius = rx * 1.3f,
        ),
        topLeft = Offset(center.x - rx * 1.15f, center.y - ry * 1.15f),
        size = androidx.compose.ui.geometry.Size(rx * 2.3f, ry * 2.3f),
    )

    // Dashed bright lime ring cue
    drawOval(
        color = Color(0xFF9AD94B).copy(alpha = strokeAlpha),
        topLeft = Offset(center.x - rx, center.y - ry),
        size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
        style = Stroke(
            width = (if (isHighlighted) 3.0f else 2.2f) * density,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * density, 5f * density), pulse * 10f),
            cap = StrokeCap.Round,
        ),
    )
}

private fun DrawScope.drawVineSeedArt(
    center: Offset,
    seedVisualRadiusPx: Float,
    pulsePhase: Float,
    isDragging: Boolean,
) {
    val pulse = 0.5f + 0.5f * sin(pulsePhase)
    val r = seedVisualRadiusPx

    // Inviting emerald-lime halo glow
    val auraR = r * (1.58f + 0.14f * pulse)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFC8FF82).copy(alpha = if (isDragging) 0.62f else (0.36f + 0.22f * pulse)),
                Color(0xFF5CE08A).copy(alpha = 0.18f + 0.10f * pulse),
                Color.Transparent,
            ),
            center = center,
            radius = auraR,
        ),
        radius = auraR,
        center = center,
    )

    // Ground soft shadow when resting on meadow
    if (!isDragging) {
        drawOval(
            color = Color(0xFF14381E).copy(alpha = 0.24f),
            topLeft = Offset(center.x - r * 0.72f, center.y + r * 0.78f),
            size = androidx.compose.ui.geometry.Size(r * 1.44f, r * 0.36f),
        )
    }

    // Two cute curled lime-green sprout tendrils emerging from the seed tip
    val tipOrigin = Offset(center.x, center.y - r * 0.80f)
    val tendrilSway = sin(pulsePhase * 1.3f) * r * 0.08f
    val leftTendril = Path().apply {
        moveTo(tipOrigin.x, tipOrigin.y)
        cubicTo(
            tipOrigin.x - r * 0.30f, tipOrigin.y - r * 0.42f,
            tipOrigin.x - r * 0.78f + tendrilSway, tipOrigin.y - r * 0.36f,
            tipOrigin.x - r * 0.58f + tendrilSway, tipOrigin.y - r * 0.04f,
        )
    }
    val rightTendril = Path().apply {
        moveTo(tipOrigin.x, tipOrigin.y)
        cubicTo(
            tipOrigin.x + r * 0.28f, tipOrigin.y - r * 0.52f,
            tipOrigin.x + r * 0.76f + tendrilSway, tipOrigin.y - r * 0.44f,
            tipOrigin.x + r * 0.56f + tendrilSway, tipOrigin.y - r * 0.12f,
        )
    }
    drawPath(
        path = leftTendril,
        color = Color(0xFF35661D),
        style = Stroke(width = r * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = leftTendril,
        color = Color(0xFF9AD94B),
        style = Stroke(width = r * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = rightTendril,
        color = Color(0xFF35661D),
        style = Stroke(width = r * 0.24f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
        path = rightTendril,
        color = Color(0xFF5DAE2F),
        style = Stroke(width = r * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )

    // Emerald-jade teardrop seed body
    val bodyTop = center.y - r * 0.88f
    val bodyBottom = center.y + r * 0.86f
    val seedPath = Path().apply {
        moveTo(center.x, bodyTop)
        cubicTo(
            center.x + r * 0.64f, center.y - r * 0.22f,
            center.x + r * 0.88f, center.y + r * 0.62f,
            center.x, bodyBottom,
        )
        cubicTo(
            center.x - r * 0.88f, center.y + r * 0.62f,
            center.x - r * 0.64f, center.y - r * 0.22f,
            center.x, bodyTop,
        )
        close()
    }
    drawPath(
        path = seedPath,
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF4CE39C),
                Color(0xFF14A76C),
                Color(0xFF0A6B46),
            ),
            center = Offset(center.x - r * 0.20f, center.y - r * 0.10f),
            radius = r * 1.25f,
        ),
        style = Fill,
    )
    // Smooth dark emerald storybook outline
    drawPath(
        path = seedPath,
        color = Color(0xFF0B4E33),
        style = Stroke(width = r * 0.13f, join = StrokeJoin.Round),
    )

    // Soft glossy highlight droplet on upper-left cheek
    withTransform({
        translate(left = center.x - r * 0.24f, top = center.y + r * 0.02f)
        rotate(degrees = -18f, pivot = Offset.Zero)
    }) {
        drawOval(
            color = Color(0xFFBFFFE0).copy(alpha = 0.72f),
            topLeft = Offset(-r * 0.14f, -r * 0.30f),
            size = androidx.compose.ui.geometry.Size(r * 0.28f, r * 0.56f),
        )
    }

    // Tiny joyful cream sparkle dot near the top right
    val sparkAlpha = 0.55f + 0.45f * pulse
    drawCircle(
        color = Color(0xFFFFF8C2).copy(alpha = sparkAlpha),
        radius = r * (0.11f + 0.04f * pulse),
        center = Offset(center.x + r * 0.42f, center.y - r * 0.58f),
    )
}

private fun DrawScope.drawPlantingSparkles(
    origin: Offset,
    progress: Float,
    density: Float,
) {
    val p = progress.coerceIn(0f, 1f)
    val fade = (1f - p * p).coerceIn(0f, 1f)
    if (fade <= 0.02f) return

    val count = 8
    val maxDist = 42f * density
    for (i in 0 until count) {
        val angle = (-PI.toFloat() * 0.92f) + (i.toFloat() / (count - 1).toFloat()) * (PI.toFloat() * 0.84f)
        val speedScale = 0.76f + (i % 3) * 0.18f
        val dist = maxDist * speedScale * (1f - (1f - p) * (1f - p))
        val gravity = 14f * density * p * p
        val sx = origin.x + cos(angle) * dist
        val sy = origin.y + sin(angle) * dist + gravity
        val starR = ((5.2f + (i % 2) * 2.2f) * density) * (0.45f + 0.55f * fade)
        val color = if (i % 2 == 0) Color(0xFF9AD94B) else Color(0xFFFFEA7A)

        val inner = starR * 0.36f
        val star = Path().apply {
            moveTo(sx, sy - starR)
            lineTo(sx + inner, sy - inner)
            lineTo(sx + starR, sy)
            lineTo(sx + inner, sy + inner)
            lineTo(sx, sy + starR)
            lineTo(sx - inner, sy + inner)
            lineTo(sx - starR, sy)
            lineTo(sx - inner, sy - inner)
            close()
        }
        drawPath(path = star, color = color.copy(alpha = 0.94f * fade), style = Fill)
    }
}
