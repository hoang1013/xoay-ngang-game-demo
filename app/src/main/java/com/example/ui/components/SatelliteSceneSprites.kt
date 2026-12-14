package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.model.BoulevardCar
import com.example.model.BoulevardCarType
import com.example.model.scenes.StreamSplashRipple
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Playful 2D flat-cartoon vehicle sprite for Đại Lộ Tri Thức with 3 distinct vehicle silhouettes:
 * - [BoulevardCarType.SEDAN] (Xe con): rounded cheerful family car
 * - [BoulevardCarType.MINI_BUS] (Xe buýt nhỏ): tall rounded minibus with roof sign & panoramic glass
 * - [BoulevardCarType.MINI_TRUCK] (Xe tải nhỏ): boxy cute mini truck with cab roof lights / rear cargo tailgate
 *
 * Left lane (`goingDown = true`) renders FRONT view; Right lane (`goingDown = false`) renders REAR view.
 * When `car.blinkLightSec > 0f`, headlights or taillights pulse with joyful golden star glow!
 */
@Composable
fun BoulevardCarSprite(
    car: BoulevardCar,
    modifier: Modifier = Modifier,
) {
    val bodyColor = Color(car.color.bodyColorHex)
    val roofColor = Color(car.color.roofColorHex)
    val outlineColor = Color(car.color.darkOutlineHex)
    val lightFlashAlpha = if (car.blinkLightSec > 0f) {
        (0.45f + 0.55f * kotlin.math.abs(sin(car.blinkLightSec * 22f))).coerceIn(0f, 1f)
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Soft road contact shadow
        drawOval(
            color = Color(0x4A0F172A),
            topLeft = Offset(w * 0.08f, h * 0.79f),
            size = Size(w * 0.84f, h * 0.16f),
        )

        when (car.carType) {
            BoulevardCarType.SEDAN -> drawFlatCartoonSedan(
                w = w,
                h = h,
                bodyColor = bodyColor,
                roofColor = roofColor,
                outlineColor = outlineColor,
                goingDown = car.goingDown,
                lightFlashAlpha = lightFlashAlpha,
            )

            BoulevardCarType.MINI_BUS -> drawFlatCartoonMiniBus(
                w = w,
                h = h,
                bodyColor = bodyColor,
                roofColor = roofColor,
                outlineColor = outlineColor,
                goingDown = car.goingDown,
                lightFlashAlpha = lightFlashAlpha,
            )

            BoulevardCarType.MINI_TRUCK -> drawFlatCartoonMiniTruck(
                w = w,
                h = h,
                bodyColor = bodyColor,
                roofColor = roofColor,
                outlineColor = outlineColor,
                goingDown = car.goingDown,
                lightFlashAlpha = lightFlashAlpha,
            )
        }
    }
}

private fun DrawScope.drawTires(
    w: Float,
    h: Float,
    leftX: Float = 0.13f,
    rightX: Float = 0.71f,
    tireWFrac: Float = 0.16f,
    tireHFrac: Float = 0.22f,
) {
    val tireColor = Color(0xFF1E293B)
    val tireW = w * tireWFrac
    val tireH = h * tireHFrac
    val r = CornerRadius(tireW * 0.42f, tireW * 0.42f)
    drawRoundRect(
        color = tireColor,
        topLeft = Offset(w * leftX, h * 0.66f),
        size = Size(tireW, tireH),
        cornerRadius = r,
    )
    drawRoundRect(
        color = tireColor,
        topLeft = Offset(w * rightX, h * 0.66f),
        size = Size(tireW, tireH),
        cornerRadius = r,
    )
}

private fun DrawScope.drawLightBurst(
    center: Offset,
    radius: Float,
    glowColor: Color,
    flashAlpha: Float,
) {
    if (flashAlpha <= 0.01f) return
    drawCircle(
        color = glowColor.copy(alpha = 0.42f * flashAlpha),
        radius = radius * 2.4f,
        center = center,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.85f * flashAlpha),
        radius = radius * 1.35f,
        center = center,
    )
}

private fun DrawScope.drawFlatCartoonSedan(
    w: Float,
    h: Float,
    bodyColor: Color,
    roofColor: Color,
    outlineColor: Color,
    goingDown: Boolean,
    lightFlashAlpha: Float,
) {
    val strokeW = (w * 0.032f).coerceAtLeast(1.8f)
    drawTires(w, h)

    // Side mirrors
    listOf(0.05f, 0.83f).forEach { mx ->
        drawOval(bodyColor, Offset(w * mx, h * 0.37f), Size(w * 0.12f, h * 0.09f))
        drawOval(outlineColor, Offset(w * mx, h * 0.37f), Size(w * 0.12f, h * 0.09f), style = Stroke(strokeW * 0.7f))
    }

    // Rounded sedan roof & cabin
    val cabinPath = Path().apply {
        moveTo(w * 0.19f, h * 0.47f)
        lineTo(w * 0.25f, h * 0.22f)
        quadraticTo(w * 0.50f, h * 0.14f, w * 0.75f, h * 0.22f)
        lineTo(w * 0.81f, h * 0.47f)
        close()
    }
    drawPath(cabinPath, roofColor)
    drawPath(cabinPath, outlineColor, style = Stroke(width = strokeW))

    // Windshield / rear window
    val glassColor = if (goingDown) Color(0xFFBFE9FF) else Color(0xFF93C5FD)
    val glassPath = Path().apply {
        moveTo(w * 0.245f, h * 0.44f)
        lineTo(w * 0.29f, h * 0.26f)
        quadraticTo(w * 0.50f, h * 0.21f, w * 0.71f, h * 0.26f)
        lineTo(w * 0.755f, h * 0.44f)
        close()
    }
    drawPath(glassPath, glassColor)
    drawLine(
        color = Color.White.copy(alpha = 0.65f),
        start = Offset(w * 0.35f, h * 0.27f),
        end = Offset(w * 0.28f, h * 0.40f),
        strokeWidth = (w * 0.042f).coerceAtLeast(2f),
        cap = StrokeCap.Round,
    )

    // Lower sedan body
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(w * 0.10f, h * 0.42f),
        size = Size(w * 0.80f, h * 0.34f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.22f),
        topLeft = Offset(w * 0.17f, h * 0.45f),
        size = Size(w * 0.66f, h * 0.065f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    )
    drawRoundRect(
        color = outlineColor,
        topLeft = Offset(w * 0.10f, h * 0.42f),
        size = Size(w * 0.80f, h * 0.34f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
        style = Stroke(width = strokeW),
    )

    if (goingDown) {
        val leftHead = Offset(w * 0.23f, h * 0.57f)
        val rightHead = Offset(w * 0.77f, h * 0.57f)
        listOf(leftHead, rightHead).forEach { center ->
            drawLightBurst(center, w * 0.08f, Color(0xFFFFEB3B), lightFlashAlpha)
            drawCircle(Color(0xFFFFF59D), w * 0.078f, center)
            drawCircle(Color(0xFFF59E0B), w * 0.078f, center, style = Stroke((w * 0.02f).coerceAtLeast(1.2f)))
        }
        drawRoundRect(
            color = Color(0xFF334155),
            topLeft = Offset(w * 0.36f, h * 0.55f),
            size = Size(w * 0.28f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
        )
        drawRoundRect(
            color = Color(0xFFE2E8F0),
            topLeft = Offset(w * 0.15f, h * 0.69f),
            size = Size(w * 0.70f, h * 0.07f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
    } else {
        val leftTail = Offset(w * 0.22f, h * 0.57f)
        val rightTail = Offset(w * 0.78f, h * 0.57f)
        drawLightBurst(leftTail, w * 0.08f, Color(0xFFFF5252), lightFlashAlpha)
        drawLightBurst(rightTail, w * 0.08f, Color(0xFFFF5252), lightFlashAlpha)
        drawRoundRect(
            color = Color(0xFFFF3B30),
            topLeft = Offset(w * 0.14f, h * 0.52f),
            size = Size(w * 0.16f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
        drawRoundRect(
            color = Color(0xFFFF3B30),
            topLeft = Offset(w * 0.70f, h * 0.52f),
            size = Size(w * 0.16f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.37f, h * 0.55f),
            size = Size(w * 0.26f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
        )
        drawRoundRect(
            color = Color(0xFF94A3B8),
            topLeft = Offset(w * 0.37f, h * 0.55f),
            size = Size(w * 0.26f, h * 0.10f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
            style = Stroke((w * 0.018f).coerceAtLeast(1f)),
        )
        drawRoundRect(
            color = Color(0xFFCBD5E1),
            topLeft = Offset(w * 0.16f, h * 0.69f),
            size = Size(w * 0.68f, h * 0.07f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
    }
}

private fun DrawScope.drawFlatCartoonMiniBus(
    w: Float,
    h: Float,
    bodyColor: Color,
    roofColor: Color,
    outlineColor: Color,
    goingDown: Boolean,
    lightFlashAlpha: Float,
) {
    val strokeW = (w * 0.032f).coerceAtLeast(1.8f)
    drawTires(w, h, leftX = 0.14f, rightX = 0.70f, tireWFrac = 0.16f, tireHFrac = 0.21f)

    // Tall bus mirrors
    drawRoundRect(outlineColor, Offset(w * 0.06f, h * 0.28f), Size(w * 0.07f, h * 0.16f), CornerRadius(w * 0.03f, w * 0.03f))
    drawRoundRect(outlineColor, Offset(w * 0.87f, h * 0.28f), Size(w * 0.07f, h * 0.16f), CornerRadius(w * 0.03f, w * 0.03f))

    // Tall rounded flat-cartoon minibus hull
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(w * 0.13f, h * 0.08f),
        size = Size(w * 0.74f, h * 0.68f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.12f),
    )
    // Bright roof cap
    drawRoundRect(
        color = roofColor,
        topLeft = Offset(w * 0.17f, h * 0.09f),
        size = Size(w * 0.66f, h * 0.11f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
    )
    // Crisp friendly white waist stripe
    drawRect(
        color = Color.White.copy(alpha = 0.42f),
        topLeft = Offset(w * 0.14f, h * 0.49f),
        size = Size(w * 0.72f, h * 0.055f),
    )
    drawRoundRect(
        color = outlineColor,
        topLeft = Offset(w * 0.13f, h * 0.08f),
        size = Size(w * 0.74f, h * 0.68f),
        cornerRadius = CornerRadius(w * 0.14f, w * 0.12f),
        style = Stroke(width = strokeW),
    )

    // Wide panoramic bus windshield / rear glass
    val glassColor = if (goingDown) Color(0xFFC7EEFF) else Color(0xFF93C5FD)
    drawRoundRect(
        color = glassColor,
        topLeft = Offset(w * 0.20f, h * 0.21f),
        size = Size(w * 0.60f, h * 0.25f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
    )
    // Center divider mullion & sheen
    drawLine(
        color = Color.White.copy(alpha = 0.65f),
        start = Offset(w * 0.30f, h * 0.24f),
        end = Offset(w * 0.24f, h * 0.42f),
        strokeWidth = (w * 0.038f).coerceAtLeast(2f),
        cap = StrokeCap.Round,
    )
    drawRoundRect(
        color = outlineColor.copy(alpha = 0.7f),
        topLeft = Offset(w * 0.20f, h * 0.21f),
        size = Size(w * 0.60f, h * 0.25f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
        style = Stroke(width = strokeW * 0.65f),
    )

    // Roof destination plaque / twin roof marker lamps
    drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(w * 0.33f, h * 0.115f),
        size = Size(w * 0.34f, h * 0.06f),
        cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
    )
    drawCircle(Color(0xFFFDE047), w * 0.032f, Offset(w * 0.23f, h * 0.145f))
    drawCircle(Color(0xFFFDE047), w * 0.032f, Offset(w * 0.77f, h * 0.145f))

    if (goingDown) {
        val lHead = Offset(w * 0.24f, h * 0.61f)
        val rHead = Offset(w * 0.76f, h * 0.61f)
        listOf(lHead, rHead).forEach { c ->
            drawLightBurst(c, w * 0.072f, Color(0xFFFFEB3B), lightFlashAlpha)
            drawCircle(Color(0xFFFFF59D), w * 0.072f, c)
            drawCircle(Color(0xFFF59E0B), w * 0.072f, c, style = Stroke((w * 0.018f).coerceAtLeast(1.2f)))
        }
        // Horizontal vent slats
        for (i in 0..2) {
            val y = h * (0.575f + i * 0.036f)
            drawLine(
                color = Color(0xFF334155),
                start = Offset(w * 0.38f, y),
                end = Offset(w * 0.62f, y),
                strokeWidth = (w * 0.022f).coerceAtLeast(1.5f),
                cap = StrokeCap.Round,
            )
        }
    } else {
        // Rear vertical taillights & license plate
        drawLightBurst(Offset(w * 0.21f, h * 0.59f), w * 0.075f, Color(0xFFFF5252), lightFlashAlpha)
        drawLightBurst(Offset(w * 0.79f, h * 0.59f), w * 0.075f, Color(0xFFFF5252), lightFlashAlpha)
        drawRoundRect(Color(0xFFFF3B30), Offset(w * 0.17f, h * 0.53f), Size(w * 0.09f, h * 0.14f), CornerRadius(w * 0.03f, w * 0.03f))
        drawRoundRect(Color(0xFFFF3B30), Offset(w * 0.74f, h * 0.53f), Size(w * 0.09f, h * 0.14f), CornerRadius(w * 0.03f, w * 0.03f))
        drawRoundRect(Color.White, Offset(w * 0.37f, h * 0.58f), Size(w * 0.26f, h * 0.09f), CornerRadius(w * 0.03f, w * 0.03f))
    }

    // Sturdy lower bus bumper
    drawRoundRect(
        color = Color(0xFFE2E8F0),
        topLeft = Offset(w * 0.14f, h * 0.70f),
        size = Size(w * 0.72f, h * 0.065f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
    )
}

private fun DrawScope.drawFlatCartoonMiniTruck(
    w: Float,
    h: Float,
    bodyColor: Color,
    roofColor: Color,
    outlineColor: Color,
    goingDown: Boolean,
    lightFlashAlpha: Float,
) {
    val strokeW = (w * 0.032f).coerceAtLeast(1.8f)
    drawTires(w, h, leftX = 0.11f, rightX = 0.71f, tireWFrac = 0.18f, tireHFrac = 0.23f)

    // Rugged square truck side mirrors
    drawRoundRect(outlineColor, Offset(w * 0.04f, h * 0.27f), Size(w * 0.09f, h * 0.14f), CornerRadius(w * 0.03f, w * 0.03f))
    drawRoundRect(outlineColor, Offset(w * 0.87f, h * 0.27f), Size(w * 0.09f, h * 0.14f), CornerRadius(w * 0.03f, w * 0.03f))

    if (goingDown) {
        // FRONT VIEW: boxy truck cab + 3 amber clearance lights + bold grille
        drawRoundRect(
            color = roofColor,
            topLeft = Offset(w * 0.16f, h * 0.12f),
            size = Size(w * 0.68f, h * 0.33f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(w * 0.16f, h * 0.12f),
            size = Size(w * 0.68f, h * 0.33f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f),
            style = Stroke(width = strokeW),
        )
        // 3 amber roof cab lights
        listOf(0.38f, 0.50f, 0.62f).forEach { rx ->
            drawCircle(Color(0xFFFBBF24), w * 0.032f, Offset(w * rx, h * 0.16f))
        }
        // Wide rectangular truck windshield
        drawRoundRect(
            color = Color(0xFFBFE9FF),
            topLeft = Offset(w * 0.22f, h * 0.21f),
            size = Size(w * 0.56f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
        drawLine(
            color = Color.White.copy(alpha = 0.65f),
            start = Offset(w * 0.32f, h * 0.23f),
            end = Offset(w * 0.26f, h * 0.38f),
            strokeWidth = (w * 0.038f).coerceAtLeast(2f),
            cap = StrokeCap.Round,
        )
        // Wide front hood / fender body
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(w * 0.09f, h * 0.40f),
            size = Size(w * 0.82f, h * 0.36f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(w * 0.09f, h * 0.40f),
            size = Size(w * 0.82f, h * 0.36f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = Stroke(width = strokeW),
        )
        // Square bright truck headlights
        val lHead = Offset(w * 0.21f, h * 0.56f)
        val rHead = Offset(w * 0.79f, h * 0.56f)
        drawLightBurst(lHead, w * 0.082f, Color(0xFFFFEB3B), lightFlashAlpha)
        drawLightBurst(rHead, w * 0.082f, Color(0xFFFFEB3B), lightFlashAlpha)
        drawRoundRect(Color(0xFFFFF59D), Offset(w * 0.14f, h * 0.50f), Size(w * 0.14f, h * 0.12f), CornerRadius(w * 0.03f, w * 0.03f))
        drawRoundRect(Color(0xFFFFF59D), Offset(w * 0.72f, h * 0.50f), Size(w * 0.14f, h * 0.12f), CornerRadius(w * 0.03f, w * 0.03f))
        // Bold radiator grille
        drawRoundRect(Color(0xFF334155), Offset(w * 0.33f, h * 0.49f), Size(w * 0.34f, h * 0.15f), CornerRadius(w * 0.04f, w * 0.04f))
        for (i in 0..2) {
            val gx = w * (0.41f + i * 0.09f)
            drawLine(Color(0xFF94A3B8), Offset(gx, h * 0.51f), Offset(gx, h * 0.62f), strokeWidth = (w * 0.02f).coerceAtLeast(1.4f))
        }
        drawRoundRect(Color(0xFFCBD5E1), Offset(w * 0.12f, h * 0.69f), Size(w * 0.76f, h * 0.075f), CornerRadius(w * 0.04f, w * 0.04f))
    } else {
        // REAR VIEW: cab roof peeking above boxy cargo bed with cute ribbed tailgate
        drawRoundRect(
            color = roofColor,
            topLeft = Offset(w * 0.19f, h * 0.13f),
            size = Size(w * 0.62f, h * 0.25f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        drawRoundRect(
            color = Color(0xFF93C5FD),
            topLeft = Offset(w * 0.26f, h * 0.19f),
            size = Size(w * 0.48f, h * 0.15f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(w * 0.19f, h * 0.13f),
            size = Size(w * 0.62f, h * 0.25f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = strokeW),
        )
        // Boxy rear cargo box / tailgate
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(w * 0.10f, h * 0.35f),
            size = Size(w * 0.80f, h * 0.41f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
        )
        // Ribbed panel recess on cargo tailgate
        drawRoundRect(
            color = Color.White.copy(alpha = 0.20f),
            topLeft = Offset(w * 0.23f, h * 0.41f),
            size = Size(w * 0.54f, h * 0.23f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
        drawRoundRect(
            color = outlineColor,
            topLeft = Offset(w * 0.10f, h * 0.35f),
            size = Size(w * 0.80f, h * 0.41f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = strokeW),
        )
        // Vertical ruby taillights on rear corners
        drawLightBurst(Offset(w * 0.165f, h * 0.55f), w * 0.08f, Color(0xFFFF5252), lightFlashAlpha)
        drawLightBurst(Offset(w * 0.835f, h * 0.55f), w * 0.08f, Color(0xFFFF5252), lightFlashAlpha)
        drawRoundRect(Color(0xFFFF3B30), Offset(w * 0.13f, h * 0.46f), Size(w * 0.08f, h * 0.18f), CornerRadius(w * 0.025f, w * 0.025f))
        drawRoundRect(Color(0xFFFF3B30), Offset(w * 0.79f, h * 0.46f), Size(w * 0.08f, h * 0.18f), CornerRadius(w * 0.025f, w * 0.025f))
        // Rear bumper
        drawRoundRect(Color(0xFFCBD5E1), Offset(w * 0.13f, h * 0.69f), Size(w * 0.74f, h * 0.075f), CornerRadius(w * 0.04f, w * 0.04f))
    }
}

/**
 * Expanding water splash ripples and cute droplets emitted whenever a frog jumps "tủm!" into the stream
 * or leaps safely onto a floating lily pad.
 */
@Composable
fun StreamSplashRipplesCanvas(
    splashes: List<StreamSplashRipple>,
    modifier: Modifier = Modifier,
) {
    if (splashes.isEmpty()) return
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        splashes.forEach { splash ->
            val p = splash.progress
            val fade = (1f - p).coerceIn(0f, 1f)
            val cx = splash.normX * w
            val cy = splash.normY * h
            val baseRx = (if (splash.isBigSplash) 18f else 12f) + p * (if (splash.isBigSplash) 52f else 34f)
            val baseRy = baseRx * 0.46f

            // Outer expanding white water ring
            drawOval(
                color = Color.White.copy(alpha = 0.78f * fade),
                topLeft = Offset(cx - baseRx, cy - baseRy),
                size = Size(baseRx * 2f, baseRy * 2f),
                style = Stroke(width = (3.4f * fade).coerceAtLeast(1.2f)),
            )
            // Secondary inner sky-blue ripple
            val innerRx = baseRx * 0.62f
            val innerRy = baseRy * 0.62f
            drawOval(
                color = Color(0xFFB3E5FC).copy(alpha = 0.65f * fade),
                topLeft = Offset(cx - innerRx, cy - innerRy),
                size = Size(innerRx * 2f, innerRy * 2f),
                style = Stroke(width = (2.4f * fade).coerceAtLeast(1.0f)),
            )

            // Playful upward splashing water droplets on big splashes
            if (splash.isBigSplash && p < 0.75f) {
                val dropFade = (1f - p / 0.75f).coerceIn(0f, 1f)
                val arcLift = sin((p / 0.75f) * PI.toFloat()) * 32f
                for (i in 0 until 5) {
                    val angle = -PI.toFloat() * (0.18f + i * 0.16f)
                    val spread = 12f + p * 38f
                    val dx = cos(angle) * spread
                    val dy = sin(angle) * spread * 0.45f - arcLift
                    drawCircle(
                        color = Color(0xFFE0F7FA).copy(alpha = 0.90f * dropFade),
                        radius = (4.5f * dropFade).coerceAtLeast(1.6f),
                        center = Offset(cx + dx, cy + dy),
                    )
                }
            }
        }
    }
}

/**
 * Playful swimming frog visual for Suối Nguồn Tri Thức:
 * shows concentric expanding water ripple rings, underwater kicking hind legs,
 * and a bright peeking frog head & back floating on the stream surface.
 */
@Composable
fun StreamSwimmingFrogSprite(
    isLarge: Boolean,
    facingRight: Boolean,
    swimPhase: Float,
    modifier: Modifier = Modifier,
) {
    val bodyGreen = if (isLarge) Color(0xFF2E7D32) else Color(0xFF4CAF50)
    val lightGreen = if (isLarge) Color(0xFF66BB6A) else Color(0xFF81C784)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val kick = (0.5f + 0.5f * sin(swimPhase)).coerceIn(0f, 1f)
        val ripple1 = (swimPhase / (PI.toFloat() * 2f)) % 1f
        val ripple2 = ((swimPhase / (PI.toFloat() * 2f)) + 0.5f) % 1f

        // Expanding translucent water ripple rings
        listOf(ripple1, ripple2).forEach { r ->
            val rx = w * (0.30f + r * 0.22f)
            val ry = h * (0.14f + r * 0.11f)
            drawOval(
                color = Color.White.copy(alpha = (1f - r) * 0.62f),
                topLeft = Offset(w * 0.50f - rx, h * 0.64f - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = (w * 0.032f).coerceAtLeast(1.8f)),
            )
        }

        val dir = if (facingRight) 1f else -1f
        val legSpread = 0.06f + kick * 0.09f

        // Underwater submerged kicking webbed hind legs
        val rearX = w * (0.50f - dir * (0.20f + kick * 0.09f))
        drawOval(
            color = bodyGreen.copy(alpha = 0.45f),
            topLeft = Offset(rearX - w * 0.13f, h * (0.52f - legSpread)),
            size = Size(w * 0.24f, h * 0.14f),
        )
        drawOval(
            color = bodyGreen.copy(alpha = 0.45f),
            topLeft = Offset(rearX - w * 0.13f, h * (0.66f + legSpread * 0.5f)),
            size = Size(w * 0.24f, h * 0.14f),
        )

        // Floating frog back partially submerged
        drawOval(
            color = bodyGreen,
            topLeft = Offset(w * 0.24f, h * 0.44f),
            size = Size(w * 0.52f, h * 0.30f),
        )
        drawOval(
            color = lightGreen,
            topLeft = Offset(w * 0.32f, h * 0.48f),
            size = Size(w * 0.34f, h * 0.16f),
        )

        // Raised peeking head & joyful eyes above water
        val headX = w * (0.50f + dir * 0.16f)
        val headY = h * 0.46f
        drawCircle(
            color = bodyGreen,
            radius = w * 0.19f,
            center = Offset(headX, headY),
        )
        val eye1 = Offset(headX - dir * w * 0.04f, headY - h * 0.14f)
        val eye2 = Offset(headX + dir * w * 0.08f, headY - h * 0.12f)
        listOf(eye1, eye2).forEach { eyePos ->
            drawCircle(bodyGreen, w * 0.09f, eyePos)
            drawCircle(Color.White, w * 0.068f, eyePos)
            drawCircle(Color(0xFF1E293B), w * 0.036f, Offset(eyePos.x + dir * w * 0.016f, eyePos.y))
        }

        // Crisp waterline shimmer cutting across the frog's lower belly
        drawArc(
            color = Color(0xCCBEEFFF),
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.54f),
            size = Size(w * 0.68f, h * 0.22f),
            style = Stroke(width = (w * 0.042f).coerceAtLeast(2.2f), cap = StrokeCap.Round),
        )
    }
}
