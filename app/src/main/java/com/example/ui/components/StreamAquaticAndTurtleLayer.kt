package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.EntityAnchor
import com.example.model.EntityWorldScaleConfig
import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.stream.StreamAquaticCreature
import com.example.model.stream.StreamAquaticEcosystemEngine
import com.example.model.stream.StreamAquaticSpecies
import com.example.model.stream.StreamBankProfileCatalog
import com.example.model.stream.StreamBankSide
import com.example.model.stream.StreamBankTurtleState
import com.example.model.stream.StreamLeftBankLogGame
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders the expanded open-water aquatic wildlife ensemble (koi fish, blue fish, cute crocodile,
 * friendly hippo, beaver, and river otter) cruising smoothly across Suối Nguồn Tri Thức.
 */
@Composable
fun BoxScope.StreamAquaticWildlifeLayer(
    creatures: List<StreamAquaticCreature>,
    screenWidthPx: Float,
    screenHeightPx: Float,
    minTouchPx52: Float,
    entityAlpha: Float,
    onTapCreature: (Long) -> Unit,
) {
    if (creatures.isEmpty() || entityAlpha <= 0.01f) return
    val density = LocalDensity.current
    val safeAlpha = if (entityAlpha.isFinite()) entityAlpha.safeCoerceIn(0f, 1f) else 0f

    creatures.forEach { creature ->
        key("stream_aquatic_${creature.uid}") {
            val depthAxis = StreamMeadowGeometry.nearestAxisForY(creature.normY)
            val depthScale = StreamMeadowGeometry.axisDepthScale(depthAxis)
            val rawVisualPx = with(density) { creature.species.baseSizeDp.dp.toPx() } * depthScale
            val visualPx = rawVisualPx.safeCoerceIn(
                with(density) { 20.dp.toPx() },
                with(density) { 94.dp.toPx() },
            )
            val touchPx = maxOf(visualPx, minTouchPx52)
            val renderY = (creature.normY + creature.bobOffsetNormY).safeCoerceIn(0.24f, 0.92f)
            val (leftPx, topPx) = EntityWorldScaleConfig.computeTopLeftPx(
                anchorXPx = screenWidthPx * creature.normX.safeCoerceIn(0.03f, 0.97f),
                anchorYPx = screenHeightPx * renderY,
                boxWidthPx = touchPx,
                boxHeightPx = touchPx,
                anchor = EntityAnchor.CENTER,
            )
            val happyScale = if (creature.happyTimerSec > 0f) {
                1f + 0.14f * sin(creature.happyTimerSec * 16f)
            } else {
                1f
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .zIndex(1.55f + depthAxis * 0.03f)
                    .alpha(safeAlpha * creature.surfaceFraction)
                    .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                    .size(with(density) { touchPx.toDp() })
                    .clickable(onClick = { onTapCreature(creature.uid) })
                    .testTag("stream_aquatic_${creature.species.name.lowercase()}_${creature.uid}"),
            ) {
                Canvas(
                    modifier = Modifier
                        .size(with(density) { visualPx.toDp() })
                        .graphicsLayer {
                            scaleX = (if (creature.facingRight) 1f else -1f) * happyScale
                            scaleY = happyScale
                        },
                ) {
                    drawAquaticCreatureVector(
                        species = creature.species,
                        swimPhase = creature.swimPhase,
                        isHappy = creature.happyTimerSec > 0f,
                    )
                }
            }
        }
    }
}

/**
 * Renders the horizontal wooden log **floating on the open stream water** in the Left-bank view,
 * complete with gentle buoyancy bobbing, waterline foam, and concentric ripples beneath the log.
 */
@Composable
fun BoxScope.StreamLeftBankLogLayer(
    screenWidthPx: Float,
    screenHeightPx: Float,
    entityAlpha: Float,
    floatPhaseRad: Float = 0f,
) {
    if (entityAlpha <= 0.01f || screenWidthPx <= 1f || screenHeightPx <= 1f) return
    val density = LocalDensity.current
    val safeAlpha = if (entityAlpha.isFinite()) entityAlpha.safeCoerceIn(0f, 1f) else 0f
    val bobOffsetNormY = StreamLeftBankLogGame.floatingBobOffsetNormY(floatPhaseRad)
    val tiltDeg = StreamLeftBankLogGame.floatingTiltDeg(floatPhaseRad)
    val leftPx = (screenWidthPx * StreamLeftBankLogGame.LOG_LEFT_X).safeCoerceIn(0f, screenWidthPx)
    val rightPx = (screenWidthPx * StreamLeftBankLogGame.LOG_RIGHT_X).safeCoerceIn(leftPx + 24f, screenWidthPx)
    val logWidthPx = (rightPx - leftPx).coerceAtLeast(48f)
    val logHeightPx = (screenHeightPx * StreamLeftBankLogGame.LOG_HEIGHT_NORM).safeCoerceIn(24f, 118f)
    val centerYNorm = (StreamLeftBankLogGame.LOG_CENTER_Y + bobOffsetNormY).safeCoerceIn(0.30f, 0.88f)
    val topPx = (screenHeightPx * centerYNorm - logHeightPx * 0.5f)
        .safeCoerceIn(0f, (screenHeightPx - logHeightPx).coerceAtLeast(0f))

    Canvas(
        modifier = Modifier
            .zIndex(7.2f)
            .alpha(safeAlpha)
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(
                width = with(density) { logWidthPx.toDp() },
                height = with(density) { logHeightPx.toDp() },
            )
            .graphicsLayer {
                rotationZ = tiltDeg
            }
            .testTag("stream_left_bank_horizontal_log"),
    ) {
        val w = size.width
        val h = size.height
        val radius = h * 0.42f
        val ripplePulse = (0.94f + 0.06f * sin(floatPhaseRad * 1.4f)).safeCoerceIn(0.86f, 1.04f)

        // Outer translucent water ripple hugging the floating log on the stream surface
        drawOval(
            color = Color(0x52E0F7FA),
            topLeft = Offset(-w * 0.04f, h * 0.44f),
            size = Size(w * 1.08f * ripplePulse, h * 0.56f),
            style = Stroke(width = (h * 0.048f).coerceAtLeast(1.8f)),
        )
        // Soft aqua water reflection beneath the floating log
        drawOval(
            color = Color(0x4015657D),
            topLeft = Offset(w * 0.02f, h * 0.58f),
            size = Size(w * 0.96f, h * 0.36f),
        )

        // Main rounded wooden log body partially nestled into the water surface
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFB57B4C), Color(0xFF8C5832), Color(0xFF633B1F)),
            ),
            topLeft = Offset(0f, h * 0.12f),
            size = Size(w * 0.94f, h * 0.66f),
            cornerRadius = CornerRadius(radius, radius),
        )

        // Warm sunlit top highlight strip where the 5 frogs perch
        drawRoundRect(
            color = Color(0x55F3CFA3),
            topLeft = Offset(w * 0.04f, h * 0.18f),
            size = Size(w * 0.84f, h * 0.16f),
            cornerRadius = CornerRadius(h * 0.10f, h * 0.10f),
        )

        // Gentle storybook bark grain strokes
        drawLine(
            color = Color(0x554E2E18),
            start = Offset(w * 0.14f, h * 0.44f),
            end = Offset(w * 0.44f, h * 0.42f),
            strokeWidth = h * 0.055f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0x554E2E18),
            start = Offset(w * 0.54f, h * 0.52f),
            end = Offset(w * 0.80f, h * 0.50f),
            strokeWidth = h * 0.055f,
            cap = StrokeCap.Round,
        )

        // Circular cut-wood end cap with tree rings
        val capW = h * 0.52f
        val capLeft = (w * 0.94f - capW * 0.58f).safeCoerceIn(0f, w)
        drawOval(
            color = Color(0xFFDFB88C),
            topLeft = Offset(capLeft, h * 0.13f),
            size = Size(capW, h * 0.64f),
        )
        drawOval(
            color = Color(0xFF8C5832),
            topLeft = Offset(capLeft, h * 0.13f),
            size = Size(capW, h * 0.64f),
            style = Stroke(width = h * 0.06f),
        )
        drawOval(
            color = Color(0x889E6B40),
            topLeft = Offset(capLeft + capW * 0.22f, h * 0.27f),
            size = Size(capW * 0.56f, h * 0.36f),
            style = Stroke(width = h * 0.045f),
        )

        // Small soft moss tuft on the left end of the log
        drawOval(
            color = Color(0xFF7CB342),
            topLeft = Offset(w * 0.03f, h * 0.08f),
            size = Size(w * 0.11f, h * 0.20f),
        )
        drawOval(
            color = Color(0xFF9CCC65),
            topLeft = Offset(w * 0.06f, h * 0.06f),
            size = Size(w * 0.07f, h * 0.14f),
        )

        // Crisp white-aqua waterline foam lapping against the submerged lower edge of the log
        drawLine(
            color = Color(0xBBE0F7FA),
            start = Offset(w * 0.04f, h * 0.74f),
            end = Offset(w * 0.34f, h * 0.77f),
            strokeWidth = (h * 0.065f).coerceAtLeast(2f),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xCCE0F7FA),
            start = Offset(w * 0.42f, h * 0.77f),
            end = Offset(w * 0.72f, h * 0.75f),
            strokeWidth = (h * 0.065f).coerceAtLeast(2f),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xAAE0F7FA),
            start = Offset(w * 0.78f, h * 0.74f),
            end = Offset(w * 0.96f, h * 0.72f),
            strokeWidth = (h * 0.055f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Renders the interactive riverbank turtle resting on each bank's distinct stone pedestal
 * (low mossy slab on LEFT, tall warm boulder on RIGHT) or actively swimming across the stream
 * during a bank-switch transition.
 */
@Composable
fun BoxScope.StreamPedestalTurtleLayer(
    turtle: StreamBankTurtleState,
    screenWidthPx: Float,
    screenHeightPx: Float,
    minTouchPx52: Float,
    entityAlpha: Float,
    onTapTurtle: () -> Unit,
) {
    if (entityAlpha <= 0.01f) return
    val density = LocalDensity.current
    val safeAlpha = if (entityAlpha.isFinite()) entityAlpha.safeCoerceIn(0f, 1f) else 0f
    val visualPx = with(density) { 62.dp.toPx() }.safeCoerceIn(42f, 220f)
    val touchPx = maxOf(visualPx * 1.12f, minTouchPx52)
    val idleBobNormY = if (turtle.isCrossing) 0f else sin(turtle.swimCyclePhase) * 0.004f
    val (leftPx, topPx) = EntityWorldScaleConfig.computeTopLeftPx(
        anchorXPx = screenWidthPx * turtle.normX.safeCoerceIn(
            StreamAquaticEcosystemEngine.OFFSCREEN_LEFT_X,
            StreamAquaticEcosystemEngine.OFFSCREEN_RIGHT_X,
        ),
        anchorYPx = screenHeightPx * (turtle.normY + idleBobNormY).safeCoerceIn(0.24f, 0.92f),
        boxWidthPx = touchPx,
        boxHeightPx = touchPx,
        anchor = EntityAnchor.BOTTOM_CENTER,
    )

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .zIndex(if (turtle.isCrossing) 9.5f else 4.5f)
            .alpha(safeAlpha)
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(with(density) { touchPx.toDp() })
            .clickable(enabled = !turtle.isCrossing, onClick = onTapTurtle)
            .testTag("stream_pedestal_turtle"),
    ) {
        Canvas(
            modifier = Modifier
                .size(with(density) { visualPx.toDp() })
                .graphicsLayer {
                    scaleX = if (turtle.facingRight) 1f else -1f
                },
        ) {
            drawPedestalTurtleVector(
                swimPhase = turtle.swimCyclePhase,
                isSwimming = turtle.isSwimmingInWater,
            )
        }
    }
}

/**
 * Tactile landscape-safe bottom-corner arrow button (`>= 56.dp`) allowing toddlers to switch
 * cleanly between the Right riverbank (`←`) and Left riverbank (`→`) while the turtle swims across.
 * When the Left bank is still locked (`treeLevel < 10`), displays a clear padlock + `Lv 10` badge
 * and speaks the unlock requirement on tap.
 */
@Composable
fun BoxScope.StreamBankSwitchArrowButton(
    activeBankSide: StreamBankSide,
    isCrossing: Boolean,
    isSwitchLocked: Boolean,
    entityAlpha: Float,
    onSwitchBank: () -> Unit,
) {
    if (entityAlpha <= 0.01f) return
    val safeAlpha = if (entityAlpha.isFinite()) entityAlpha.safeCoerceIn(0f, 1f) else 0f
    val alignment = if (activeBankSide.isLeftBank) Alignment.BottomEnd else Alignment.BottomStart
    val pointsRight = activeBankSide.isLeftBank
    val shape = RoundedCornerShape(28.dp)
    val bgColors = if (isSwitchLocked) {
        listOf(Color(0xFF78909C), Color(0xFF546E7A))
    } else {
        listOf(Color(0xFF4FD1C5), Color(0xFF2B9E94))
    }
    val borderColor = if (isSwitchLocked) Color(0xFFFFE082) else Color(0xFFE6FFFA)

    Box(
        modifier = Modifier
            .align(alignment)
            .displayCutoutPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .zIndex(36f)
            .alpha(if (isCrossing) safeAlpha * 0.58f else safeAlpha)
            .shadow(elevation = 6.dp, shape = shape)
            .clip(shape)
            .background(brush = Brush.verticalGradient(colors = bgColors))
            .border(width = 2.5.dp, color = borderColor, shape = shape)
            .clickable(enabled = !isCrossing, onClick = onSwitchBank)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(if (isSwitchLocked) "stream_bank_switch_locked" else "stream_bank_switch_arrow"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSwitchLocked) {
                Canvas(modifier = Modifier.size(26.dp)) {
                    drawPadlockIcon()
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Lv ${StreamBankProfileCatalog.LEFT_BANK_UNLOCK_LEVEL}",
                    color = Color(0xFFFFF8E1),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            } else if (!pointsRight) {
                Canvas(modifier = Modifier.size(34.dp)) {
                    drawSwitchArrowIcon(pointsRight = false)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawPedestalTurtleVector(swimPhase = 0f, isSwimming = false)
                }
            } else {
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawPedestalTurtleVector(swimPhase = 0f, isSwimming = false)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Canvas(modifier = Modifier.size(34.dp)) {
                    drawSwitchArrowIcon(pointsRight = true)
                }
            }
        }
    }
}

private fun DrawScope.drawPadlockIcon() {
    val w = size.width
    val h = size.height
    drawArc(
        color = Color(0xFFFFE082),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.25f, h * 0.12f),
        size = Size(w * 0.50f, h * 0.44f),
        style = Stroke(width = w * 0.12f, cap = StrokeCap.Round),
    )
    drawRoundRect(
        color = Color(0xFFFFD54F),
        topLeft = Offset(w * 0.18f, h * 0.44f),
        size = Size(w * 0.64f, h * 0.46f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
    )
    drawCircle(
        color = Color(0xFF455A64),
        radius = w * 0.08f,
        center = Offset(w * 0.50f, h * 0.66f),
    )
}

private fun DrawScope.drawSwitchArrowIcon(pointsRight: Boolean) {
    val w = size.width
    val h = size.height
    val cy = h * 0.5f
    val path = Path().apply {
        if (pointsRight) {
            moveTo(w * 0.16f, cy)
            lineTo(w * 0.78f, cy)
            moveTo(w * 0.54f, h * 0.24f)
            lineTo(w * 0.82f, cy)
            lineTo(w * 0.54f, h * 0.76f)
        } else {
            moveTo(w * 0.84f, cy)
            lineTo(w * 0.22f, cy)
            moveTo(w * 0.46f, h * 0.24f)
            lineTo(w * 0.18f, cy)
            lineTo(w * 0.46f, h * 0.76f)
        }
    }
    drawPath(
        path = path,
        color = Color.White,
        style = Stroke(width = w * 0.14f, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawPedestalTurtleVector(
    swimPhase: Float,
    isSwimming: Boolean,
) {
    val w = size.width
    val h = size.height
    val paddleKick = sin(swimPhase) * (if (isSwimming) h * 0.08f else h * 0.015f)

    // Soft wake ring when swimming across the stream, or subtle invite halo on pedestal
    if (isSwimming) {
        drawOval(
            color = Color(0x66E0F7FA),
            topLeft = Offset(w * 0.04f, h * 0.58f),
            size = Size(w * 0.92f, h * 0.34f),
            style = Stroke(width = w * 0.04f),
        )
    } else {
        drawOval(
            color = Color(0x33384A3E),
            topLeft = Offset(w * 0.14f, h * 0.78f),
            size = Size(w * 0.72f, h * 0.16f),
        )
    }

    // Back & front flippers/legs
    val legColor = Color(0xFF7BC96F)
    drawOval(
        color = legColor,
        topLeft = Offset(w * 0.18f, h * 0.66f + paddleKick),
        size = Size(w * 0.20f, h * 0.17f),
    )
    drawOval(
        color = legColor,
        topLeft = Offset(w * 0.52f, h * 0.66f - paddleKick),
        size = Size(w * 0.22f, h * 0.17f),
    )

    // Cute domed storybook shell
    drawOval(
        color = Color(0xFF4CAF50),
        topLeft = Offset(w * 0.14f, h * 0.32f),
        size = Size(w * 0.58f, h * 0.44f),
    )
    // Shell rim + soft highlight hexagons
    drawRoundRect(
        color = Color(0xFFFFE082),
        topLeft = Offset(w * 0.13f, h * 0.62f),
        size = Size(w * 0.60f, h * 0.12f),
        cornerRadius = CornerRadius(h * 0.06f, h * 0.06f),
    )
    drawOval(
        color = Color(0xFF81C784),
        topLeft = Offset(w * 0.26f, h * 0.40f),
        size = Size(w * 0.26f, h * 0.18f),
    )

    // Friendly head + smile + blush cheek
    drawCircle(
        color = Color(0xFF8BD47A),
        radius = w * 0.16f,
        center = Offset(w * 0.78f, h * 0.48f),
    )
    drawCircle(
        color = Color(0xFF1F2D24),
        radius = w * 0.036f,
        center = Offset(w * 0.83f, h * 0.44f),
    )
    drawCircle(
        color = Color.White,
        radius = w * 0.013f,
        center = Offset(w * 0.84f, h * 0.43f),
    )
    drawCircle(
        color = Color(0x88FF8A80),
        radius = w * 0.032f,
        center = Offset(w * 0.80f, h * 0.53f),
    )
}

private fun DrawScope.drawAquaticCreatureVector(
    species: StreamAquaticSpecies,
    swimPhase: Float,
    isHappy: Boolean,
) {
    val w = size.width
    val h = size.height
    val wag = sin(swimPhase) * h * 0.07f

    // Waterline ripple beneath every aquatic animal
    drawOval(
        color = Color(if (isHappy) 0x88FFFFFF else 0x55E0F7FA),
        topLeft = Offset(w * 0.06f, h * 0.60f),
        size = Size(w * 0.88f, h * 0.28f),
        style = Stroke(width = w * 0.035f),
    )

    when (species) {
        StreamAquaticSpecies.KOI_FISH, StreamAquaticSpecies.BLUE_FISH -> {
            val bodyColor = if (species == StreamAquaticSpecies.KOI_FISH) Color(0xFFFF8A47) else Color(0xFF42C2FF)
            val finColor = if (species == StreamAquaticSpecies.KOI_FISH) Color(0xFFFFCC80) else Color(0xFFA6E3FF)
            val tail = Path().apply {
                moveTo(w * 0.26f, h * 0.50f)
                lineTo(w * 0.06f, h * 0.30f + wag)
                lineTo(w * 0.06f, h * 0.70f + wag)
                close()
            }
            drawPath(tail, color = finColor)
            drawOval(
                color = bodyColor,
                topLeft = Offset(w * 0.22f, h * 0.30f),
                size = Size(w * 0.64f, h * 0.40f),
            )
            // Koi white stripe / blue belly accent
            drawOval(
                color = if (species == StreamAquaticSpecies.KOI_FISH) Color(0xEEFFF8E1) else Color(0xBBFFFFFF),
                topLeft = Offset(w * 0.42f, h * 0.34f),
                size = Size(w * 0.16f, h * 0.32f),
            )
            drawCircle(Color(0xFF1A252C), w * 0.045f, Offset(w * 0.72f, h * 0.45f))
            drawCircle(Color.White, w * 0.016f, Offset(w * 0.73f, h * 0.43f))
        }

        StreamAquaticSpecies.CROCODILE -> {
            // Cute smiling pastel-green baby crocodile cruising at water surface
            val tail = Path().apply {
                moveTo(w * 0.28f, h * 0.54f)
                lineTo(w * 0.04f, h * 0.46f + wag)
                lineTo(w * 0.26f, h * 0.66f)
                close()
            }
            drawPath(tail, color = Color(0xFF66BB6A))
            drawRoundRect(
                color = Color(0xFF66BB6A),
                topLeft = Offset(w * 0.22f, h * 0.42f),
                size = Size(w * 0.46f, h * 0.28f),
                cornerRadius = CornerRadius(h * 0.14f, h * 0.14f),
            )
            // Snout
            drawRoundRect(
                color = Color(0xFF81C784),
                topLeft = Offset(w * 0.58f, h * 0.44f),
                size = Size(w * 0.34f, h * 0.22f),
                cornerRadius = CornerRadius(h * 0.10f, h * 0.10f),
            )
            // Cute back ridges
            for (i in 0..2) {
                drawCircle(Color(0xFF43A047), w * 0.045f, Offset(w * (0.32f + i * 0.10f), h * 0.41f))
            }
            // Big friendly eye peeking above water
            drawCircle(Color(0xFF81C784), w * 0.075f, Offset(w * 0.64f, h * 0.40f))
            drawCircle(Color.White, w * 0.055f, Offset(w * 0.65f, h * 0.40f))
            drawCircle(Color(0xFF1B2B20), w * 0.03f, Offset(w * 0.66f, h * 0.40f))
            // Tiny friendly white tooth
            drawCircle(Color.White, w * 0.022f, Offset(w * 0.78f, h * 0.65f))
        }

        StreamAquaticSpecies.HIPPO -> {
            // Round cute pastel-lavender hippo floating happily in water
            drawOval(
                color = Color(0xFFA799C7),
                topLeft = Offset(w * 0.14f, h * 0.38f),
                size = Size(w * 0.52f, h * 0.36f),
            )
            // Chubby head & wide snout
            drawOval(
                color = Color(0xFFBBAEDB),
                topLeft = Offset(w * 0.50f, h * 0.32f),
                size = Size(w * 0.38f, h * 0.38f),
            )
            // Cute little round ears
            drawCircle(Color(0xFFA799C7), w * 0.055f, Offset(w * 0.58f, h * 0.33f))
            drawCircle(Color(0xFFF48FB1), w * 0.03f, Offset(w * 0.58f, h * 0.33f))
            drawCircle(Color(0xFFA799C7), w * 0.055f, Offset(w * 0.70f, h * 0.32f))
            // Friendly eye & nostrils
            drawCircle(Color(0xFF262133), w * 0.032f, Offset(w * 0.67f, h * 0.45f))
            drawCircle(Color.White, w * 0.012f, Offset(w * 0.68f, h * 0.44f))
            drawCircle(Color(0xFF7B6C99), w * 0.022f, Offset(w * 0.80f, h * 0.50f))
            drawCircle(Color(0xFF7B6C99), w * 0.022f, Offset(w * 0.85f, h * 0.51f))
        }

        StreamAquaticSpecies.BEAVER -> {
            // Friendly paddling brown beaver with flat paddle tail
            drawOval(
                color = Color(0xFF6D4C41),
                topLeft = Offset(w * 0.06f, h * 0.48f + wag * 0.6f),
                size = Size(w * 0.24f, h * 0.16f),
            )
            drawOval(
                color = Color(0xFF9C6B4E),
                topLeft = Offset(w * 0.24f, h * 0.38f),
                size = Size(w * 0.46f, h * 0.34f),
            )
            drawCircle(Color(0xFFA87759), w * 0.17f, Offset(w * 0.70f, h * 0.48f))
            drawCircle(Color(0xFF795548), w * 0.05f, Offset(w * 0.62f, h * 0.35f))
            drawCircle(Color(0xFF1F1612), w * 0.032f, Offset(w * 0.75f, h * 0.45f))
            // Cute beaver buck tooth
            drawRect(
                color = Color.White,
                topLeft = Offset(w * 0.80f, h * 0.56f),
                size = Size(w * 0.05f, h * 0.08f),
            )
        }

        StreamAquaticSpecies.RIVER_OTTER -> {
            // Playful warm-taupe river otter gliding cheerfully
            drawOval(
                color = Color(0xFF8D6E63),
                topLeft = Offset(w * 0.08f, h * 0.48f + wag * 0.5f),
                size = Size(w * 0.24f, h * 0.13f),
            )
            drawOval(
                color = Color(0xFFA1887F),
                topLeft = Offset(w * 0.24f, h * 0.40f),
                size = Size(w * 0.48f, h * 0.30f),
            )
            drawCircle(Color(0xFFBCAAA4), w * 0.15f, Offset(w * 0.72f, h * 0.47f))
            drawCircle(Color(0xFFEFEBE9), w * 0.07f, Offset(w * 0.77f, h * 0.52f))
            drawCircle(Color(0xFF261C18), w * 0.03f, Offset(w * 0.75f, h * 0.44f))
            drawCircle(Color(0xFF4E342E), w * 0.028f, Offset(w * 0.82f, h * 0.50f))
        }
    }
}
