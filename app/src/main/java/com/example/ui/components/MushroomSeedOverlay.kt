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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.TreeGeometryHelper
import com.example.model.TreeMushroomPlatform
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MUSHROOM_SEED_LOWER_REST_X = 0.66f
private const val MUSHROOM_SEED_LOWER_REST_Y = 0.75f
private const val MUSHROOM_SEED_UPPER_REST_X = 0.72f
private const val MUSHROOM_SEED_UPPER_REST_Y = 0.78f
private const val MUSHROOM_DROP_ACCEPT_RADIUS = 0.145f

/**
 * Interactive Mushroom Spore Seed ("Hạt Giống Nấm") overlay for Lv 6–16 Knowledge Tree:
 * - Appears whenever there are unplanted mushroom spots visible in the current camera view
 *   (rests on the right side of the meadow at `x = 0.66f`, cleanly opposite the Climbing Vine Seed).
 * - Supports BOTH kid-friendly planting gestures:
 *   1) Drag & Drop onto any glowing amber bark planting ring (left, center, or right trunk spot).
 *   2) Direct Tap (`drag < 14dp`): hops along a joyful ~0.42s parabolic arc onto the next
 *      unplanted visible bark spot and sprouts a fresh small mushroom (`NẤM NHỎ`).
 */
@Composable
fun MushroomSeedOverlay(
    showSeed: Boolean,
    isUpperView: Boolean,
    unplantedVisibleSlots: List<TreeMushroomPlatform>,
    allSlots: List<TreeMushroomPlatform>,
    cameraPanY: Float,
    lastPlantedTier: Int,
    plantSparkleTrigger: Int,
    onPlantMushroom: (tierIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!showSeed && plantSparkleTrigger <= 0) return

    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val restScreenX = if (isUpperView) MUSHROOM_SEED_UPPER_REST_X else MUSHROOM_SEED_LOWER_REST_X
    val restScreenY = if (isUpperView) MUSHROOM_SEED_UPPER_REST_Y else MUSHROOM_SEED_LOWER_REST_Y

    val infinite = rememberInfiniteTransition(label = "mushroom_seed_idle")
    val pulsePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "mushroom_seed_pulse",
    )

    // Post-plant golden spore burst (~0.62s) at the newly sprouted bark spot (touch-through)
    val sparkleProgress = remember { Animatable(1f) }
    var lastSparkleTrigger by remember { mutableIntStateOf(plantSparkleTrigger) }
    LaunchedEffect(plantSparkleTrigger) {
        if (plantSparkleTrigger > 0 && plantSparkleTrigger != lastSparkleTrigger) {
            lastSparkleTrigger = plantSparkleTrigger
            sparkleProgress.snapTo(0f)
            sparkleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
            )
        }
    }

    var isDragging by remember { mutableStateOf(false) }
    var isTapFlying by remember { mutableStateOf(false) }
    var tapTargetScreenX by remember { mutableFloatStateOf(TreeGeometryHelper.TREE_CENTER_X) }
    var tapTargetScreenY by remember { mutableFloatStateOf(0.50f) }
    var dragScreenX by remember { mutableFloatStateOf(restScreenX) }
    var dragScreenY by remember { mutableFloatStateOf(restScreenY) }
    val snapBackX = remember { Animatable(restScreenX) }
    val snapBackY = remember { Animatable(restScreenY) }
    val tapArcProgress = remember { Animatable(0f) }

    LaunchedEffect(showSeed, isUpperView) {
        if (!showSeed) {
            isDragging = false
            isTapFlying = false
            dragScreenX = restScreenX
            dragScreenY = restScreenY
            snapBackX.snapTo(restScreenX)
            snapBackY.snapTo(restScreenY)
            tapArcProgress.snapTo(0f)
        } else if (!isDragging && !isTapFlying) {
            snapBackX.snapTo(restScreenX)
            snapBackY.snapTo(restScreenY)
            dragScreenX = restScreenX
            dragScreenY = restScreenY
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val aspectRatio = (widthPx / heightPx).coerceIn(0.45f, 2.60f)

        // Screen-normalized positions of all unplanted visible slots for drag hit-testing & rings
        val slotScreenTargets = unplantedVisibleSlots.map { slot ->
            slot to Offset(
                x = slot.worldNormX,
                y = TreeGeometryHelper.worldToScreenNormY(slot.worldNormY, cameraPanY),
            )
        }

        val curScreenX: Float
        val curScreenY: Float
        val seedScale: Float
        if (isTapFlying) {
            val t = tapArcProgress.value.coerceIn(0f, 1f)
            val arcLift = sin(t * PI.toFloat()) * 0.155f
            curScreenX = restScreenX + (tapTargetScreenX - restScreenX) * t
            curScreenY = restScreenY + (tapTargetScreenY - restScreenY) * t - arcLift
            seedScale = 1f + sin(t * PI.toFloat()) * 0.18f - t * 0.18f
        } else if (isDragging) {
            curScreenX = dragScreenX
            curScreenY = dragScreenY
            seedScale = 1.16f
        } else {
            curScreenX = snapBackX.value
            curScreenY = snapBackY.value
            seedScale = 1f + 0.055f * sin(pulsePhase)
        }

        val hoveredTier: Int? = if (isDragging && slotScreenTargets.isNotEmpty()) {
            slotScreenTargets
                .map { (slot, pos) ->
                    slot.tierIndex to hypot((curScreenX - pos.x) * aspectRatio, curScreenY - pos.y)
                }
                .filter { (_, dist) -> dist <= MUSHROOM_DROP_ACCEPT_RADIUS }
                .minByOrNull { (_, dist) -> dist }
                ?.first
        } else {
            null
        }

        // 1) Touch-through layer: glowing amber bark planting rings while dragging + post-plant sparkle burst
        if ((showSeed && isDragging && slotScreenTargets.isNotEmpty()) || sparkleProgress.value < 0.995f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (showSeed && isDragging) {
                    val pulse = 0.5f + 0.5f * sin(pulsePhase * 2f)
                    slotScreenTargets.forEach { (slot, pos) ->
                        drawMushroomPlantingRing(
                            center = Offset(pos.x * size.width, pos.y * size.height),
                            isHighlighted = hoveredTier == slot.tierIndex,
                            pulse = pulse,
                            density = density.density,
                        )
                    }
                }

                if (sparkleProgress.value < 0.995f) {
                    val plantedSlot = allSlots.firstOrNull { it.tierIndex == lastPlantedTier }
                    if (plantedSlot != null) {
                        val sx = plantedSlot.worldNormX * size.width
                        val sy = TreeGeometryHelper.worldToScreenNormY(plantedSlot.worldNormY, cameraPanY) * size.height
                        drawMushroomPlantingSparkles(
                            origin = Offset(sx, sy),
                            progress = sparkleProgress.value,
                            density = density.density,
                        )
                    }
                }
            }
        }

        // 2) Interactive Mushroom Seed hitbox (>= 60dp) strictly over the seed (rest of screen stays touch-through)
        if (showSeed && slotScreenTargets.isNotEmpty()) {
            val hitboxDp = 60.dp
            val hitboxPx = with(density) { hitboxDp.toPx() }
            val tapDragSlopPx = with(density) { 14.dp.toPx() }
            val idleBobPx = if (!isDragging && !isTapFlying) {
                sin(pulsePhase + 1.2f) * with(density) { 3.5.dp.toPx() }
            } else {
                0f
            }

            val seedCenterX = curScreenX * widthPx
            val seedCenterY = curScreenY * heightPx + idleBobPx
            val offsetX = (seedCenterX - hitboxPx * 0.5f).roundToInt()
            val offsetY = (seedCenterY - hitboxPx * 0.5f).roundToInt()

            Canvas(
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .size(hitboxDp)
                    .testTag("mushroom_spore_seed")
                    .semantics { contentDescription = "Hạt giống nấm trồng trên cây" }
                    .pointerInput(slotScreenTargets, restScreenX, restScreenY, aspectRatio, widthPx, heightPx) {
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
                                    liveY = (liveY + delta.y / heightPx).coerceIn(0.12f, 0.90f)
                                    if (!startedDrag && totalMovedPx >= tapDragSlopPx) {
                                        startedDrag = true
                                        isDragging = true
                                    }
                                    if (startedDrag) {
                                        dragScreenX = liveX
                                        dragScreenY = liveY
                                    }
                                    change.consume()
                                }
                            }

                            if (!startedDrag && totalMovedPx < tapDragSlopPx) {
                                // Direct Tap-to-Plant: hop cleanly onto the next unplanted visible bark spot
                                val nextTarget = slotScreenTargets.firstOrNull() ?: return@awaitEachGesture
                                isDragging = false
                                isTapFlying = true
                                tapTargetScreenX = nextTarget.second.x
                                tapTargetScreenY = nextTarget.second.y
                                scope.launch {
                                    tapArcProgress.snapTo(0f)
                                    tapArcProgress.animateTo(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                                    )
                                    isTapFlying = false
                                    snapBackX.snapTo(restScreenX)
                                    snapBackY.snapTo(restScreenY)
                                    onPlantMushroom(nextTarget.first.tierIndex)
                                }
                            } else {
                                // Drag & Drop evaluation onto nearest glowing bark slot
                                isDragging = false
                                val droppedSlot = slotScreenTargets
                                    .map { (slot, pos) ->
                                        slot to hypot((liveX - pos.x) * aspectRatio, liveY - pos.y)
                                    }
                                    .filter { (_, dist) -> dist <= MUSHROOM_DROP_ACCEPT_RADIUS }
                                    .minByOrNull { (_, dist) -> dist }
                                    ?.first

                                if (droppedSlot != null) {
                                    scope.launch {
                                        snapBackX.snapTo(restScreenX)
                                        snapBackY.snapTo(restScreenY)
                                    }
                                    onPlantMushroom(droppedSlot.tierIndex)
                                } else {
                                    scope.launch {
                                        snapBackX.snapTo(liveX)
                                        snapBackY.snapTo(liveY)
                                        launch {
                                            snapBackX.animateTo(
                                                restScreenX,
                                                animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
                                            )
                                        }
                                        launch {
                                            snapBackY.animateTo(
                                                restScreenY,
                                                animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
            ) {
                drawMushroomSeedArt(
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    seedVisualRadiusPx = with(density) { 20.dp.toPx() } * seedScale,
                    pulsePhase = pulsePhase,
                    isDragging = isDragging,
                )
            }
        }
    }
}

private fun DrawScope.drawMushroomPlantingRing(
    center: Offset,
    isHighlighted: Boolean,
    pulse: Float,
    density: Float,
) {
    val rx = (if (isHighlighted) 30f else 24f) * density * (0.95f + 0.08f * pulse)
    val ry = rx * 0.54f
    val fillAlpha = if (isHighlighted) 0.36f else 0.22f
    val strokeAlpha = if (isHighlighted) 0.98f else 0.76f

    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFE082).copy(alpha = fillAlpha + 0.12f * pulse),
                Color(0xFFD9822B).copy(alpha = fillAlpha * 0.55f),
                Color.Transparent,
            ),
            center = center,
            radius = rx * 1.32f,
        ),
        topLeft = Offset(center.x - rx * 1.15f, center.y - ry * 1.15f),
        size = Size(rx * 2.3f, ry * 2.3f),
    )

    drawOval(
        color = Color(0xFFFFCA62).copy(alpha = strokeAlpha),
        topLeft = Offset(center.x - rx, center.y - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(
            width = (if (isHighlighted) 3.0f else 2.2f) * density,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * density, 5f * density), pulse * 10f),
            cap = StrokeCap.Round,
        ),
    )
}

/**
 * Storybook warm-amber Mushroom Spore Seed ("Hạt Giống Nấm") with a plump golden-chestnut
 * pod, cute baby mushroom cap sprout on top, and softly twinkling cream spores.
 */
private fun DrawScope.drawMushroomSeedArt(
    center: Offset,
    seedVisualRadiusPx: Float,
    pulsePhase: Float,
    isDragging: Boolean,
) {
    val pulse = 0.5f + 0.5f * sin(pulsePhase)
    val r = seedVisualRadiusPx

    // Warm golden-amber inviting halo glow
    val auraR = r * (1.58f + 0.14f * pulse)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFE599).copy(alpha = if (isDragging) 0.64f else (0.38f + 0.22f * pulse)),
                Color(0xFFD68C45).copy(alpha = 0.20f + 0.10f * pulse),
                Color.Transparent,
            ),
            center = center,
            radius = auraR,
        ),
        radius = auraR,
        center = center,
    )

    // Ground soft shadow when resting
    if (!isDragging) {
        drawOval(
            color = Color(0xFF2B180A).copy(alpha = 0.24f),
            topLeft = Offset(center.x - r * 0.72f, center.y + r * 0.76f),
            size = Size(r * 1.44f, r * 0.34f),
        )
    }

    // Plump lower cream-tan spore pod base
    val stemRectTop = center.y - r * 0.08f
    val podPath = Path().apply {
        moveTo(center.x - r * 0.44f, stemRectTop)
        cubicTo(
            center.x - r * 0.62f, center.y + r * 0.52f,
            center.x - r * 0.28f, center.y + r * 0.84f,
            center.x, center.y + r * 0.86f,
        )
        cubicTo(
            center.x + r * 0.28f, center.y + r * 0.84f,
            center.x + r * 0.62f, center.y + r * 0.52f,
            center.x + r * 0.44f, stemRectTop,
        )
        close()
    }
    drawPath(
        path = podPath,
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF1CF),
                Color(0xFFE7C28D),
                Color(0xFFB88753),
            ),
            center = Offset(center.x - r * 0.14f, center.y + r * 0.24f),
            radius = r * 0.95f,
        ),
        style = Fill,
    )
    drawPath(
        path = podPath,
        color = Color(0xFF5C3518),
        style = Stroke(width = r * 0.12f, join = StrokeJoin.Round),
    )

    // Cute warm-chestnut baby shelf mushroom cap crowning the seed pod
    val capPath = Path().apply {
        moveTo(center.x - r * 0.92f, center.y - r * 0.02f)
        cubicTo(
            center.x - r * 0.86f, center.y - r * 0.74f,
            center.x - r * 0.28f, center.y - r * 0.94f,
            center.x, center.y - r * 0.94f,
        )
        cubicTo(
            center.x + r * 0.28f, center.y - r * 0.94f,
            center.x + r * 0.86f, center.y - r * 0.74f,
            center.x + r * 0.92f, center.y - r * 0.02f,
        )
        cubicTo(
            center.x + r * 0.44f, center.y + r * 0.20f,
            center.x - r * 0.44f, center.y + r * 0.20f,
            center.x - r * 0.92f, center.y - r * 0.02f,
        )
        close()
    }
    drawPath(
        path = capPath,
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFD8904E),
                Color(0xFFA9622C),
                Color(0xFF703B17),
            ),
            center = Offset(center.x - r * 0.22f, center.y - r * 0.56f),
            radius = r * 1.32f,
        ),
        style = Fill,
    )
    // Soft wood-ring ridge lines matching the painterly shelf mushroom texture
    drawArc(
        color = Color(0xFF5C2F12).copy(alpha = 0.48f),
        startAngle = 200f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(center.x - r * 0.58f, center.y - r * 0.62f),
        size = Size(r * 1.16f, r * 0.50f),
        style = Stroke(width = r * 0.08f, cap = StrokeCap.Round),
    )
    drawPath(
        path = capPath,
        color = Color(0xFF522A10),
        style = Stroke(width = r * 0.12f, join = StrokeJoin.Round),
    )

    // Warm cream highlight crescent on the cap
    drawOval(
        color = Color(0xFFFFE7B8).copy(alpha = 0.65f),
        topLeft = Offset(center.x - r * 0.48f, center.y - r * 0.72f),
        size = Size(r * 0.36f, r * 0.20f),
    )

    // Floating golden spore motes gently rising above the cap
    val sporeLift = sin(pulsePhase * 1.5f) * r * 0.10f
    drawCircle(
        color = Color(0xFFFFF5B8).copy(alpha = 0.55f + 0.45f * pulse),
        radius = r * (0.12f + 0.04f * pulse),
        center = Offset(center.x + r * 0.54f, center.y - r * 0.86f + sporeLift),
    )
    drawCircle(
        color = Color(0xFFFFE082).copy(alpha = 0.45f + 0.40f * (1f - pulse)),
        radius = r * 0.09f,
        center = Offset(center.x - r * 0.56f, center.y - r * 0.78f - sporeLift),
    )
}

private fun DrawScope.drawMushroomPlantingSparkles(
    origin: Offset,
    progress: Float,
    density: Float,
) {
    val p = progress.coerceIn(0f, 1f)
    val fade = (1f - p * p).coerceIn(0f, 1f)
    if (fade <= 0.02f) return

    val count = 9
    val maxDist = 40f * density
    for (i in 0 until count) {
        val angle = (-PI.toFloat() * 0.95f) + (i.toFloat() / (count - 1).toFloat()) * (PI.toFloat() * 0.90f)
        val speedScale = 0.74f + (i % 3) * 0.18f
        val dist = maxDist * speedScale * (1f - (1f - p) * (1f - p))
        val lift = -8f * density * p
        val sx = origin.x + cos(angle) * dist
        val sy = origin.y + sin(angle) * dist + lift
        val r = ((4.6f + (i % 2) * 2.0f) * density) * (0.45f + 0.55f * fade)
        val color = if (i % 2 == 0) Color(0xFFFFE082) else Color(0xFFFFF8D6)

        drawCircle(
            color = Color(0xFFFFB74D).copy(alpha = 0.35f * fade),
            radius = r * 1.8f,
            center = Offset(sx, sy),
        )
        drawCircle(
            color = color.copy(alpha = 0.95f * fade),
            radius = r * 0.75f,
            center = Offset(sx, sy),
        )
    }
}
