package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CardAccentPalette
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiDot(
    val dx: Float,
    val dy: Float,
    val radius: Float,
    val color: Color,
)

@Composable
fun WorldConfettiOverlay(
    triggerKey: Int,
    modifier: Modifier = Modifier,
) {
    if (triggerKey <= 0) return

    val particles = remember(triggerKey) {
        List(28) { idx ->
            val ang = (idx * (360f / 28f)) + Random.nextFloat() * 12f
            val rad = Math.toRadians(ang.toDouble())
            val spd = 0.25f + Random.nextFloat() * 0.58f
            ConfettiDot(
                dx = (cos(rad) * spd).toFloat(),
                dy = (sin(rad) * spd).toFloat() - 0.2f,
                radius = 7f + Random.nextFloat() * 9f,
                color = CardAccentPalette[idx % CardAccentPalette.size],
            )
        }
    }

    val anim = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(1050))
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = anim.value
        if (t >= 0.99f) return@Canvas
        val cx = size.width * 0.5f
        val cy = size.height * 0.45f
        val span = size.minDimension * 0.65f
        val alpha = (1f - t).coerceIn(0f, 1f)
        particles.forEach { p ->
            val x = cx + p.dx * span * t
            val y = cy + p.dy * span * t + (t * t * span * 0.35f)
            drawCircle(
                color = p.color.copy(alpha = alpha),
                radius = p.radius * (1f - t * 0.3f),
                center = Offset(x, y),
            )
        }
    }
}
