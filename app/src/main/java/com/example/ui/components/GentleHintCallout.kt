package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.SunYellow

/**
 * Comic-book style waving callout bubble shown in Gentle parent mode after 2.0 seconds of idle time,
 * joyfully pointing down at the exact number the child needs to tap or drag into the Knowledge Tree.
 */
@Composable
fun GentleHintComicCallout(
    numberValue: Int,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "gentle_comic_callout")
    val waveAngle by transition.animateFloat(
        initialValue = -22f,
        targetValue = 24f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "hand_wave",
    )
    val bobOffsetY by transition.animateFloat(
        initialValue = -5f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bubble_bob",
    )

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier
            .width(176.dp)
            .height(68.dp)
            .graphicsLayer { translationY = bobOffsetY }
            .testTag("gentle_hint_callout"),
    ) {
        // Comic speech bubble with crisp ink border, halftone-feel highlight, and pointer tail
        Canvas(modifier = Modifier.fillMaxSize()) {
            val bubbleH = size.height * 0.72f
            val tailTop = bubbleH - 4f
            val centerX = size.width / 2f

            // Comic offset drop shadow
            drawRoundRect(
                color = ForestInk.copy(alpha = 0.28f),
                topLeft = Offset(5f, 6f),
                size = Size(size.width - 8f, bubbleH),
                cornerRadius = CornerRadius(24f, 24f),
            )

            // Main warm comic yellow-cream fill
            drawRoundRect(
                color = Color(0xFFFFFBE6),
                topLeft = Offset(3f, 3f),
                size = Size(size.width - 8f, bubbleH),
                cornerRadius = CornerRadius(24f, 24f),
            )
            // Top sunny comic accent strip
            drawRoundRect(
                color = SunYellow.copy(alpha = 0.40f),
                topLeft = Offset(7f, 6f),
                size = Size(size.width - 16f, bubbleH * 0.34f),
                cornerRadius = CornerRadius(18f, 18f),
            )

            // Crisp comic ink outline
            drawRoundRect(
                color = ForestInk,
                topLeft = Offset(3f, 3f),
                size = Size(size.width - 8f, bubbleH),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 4.2f, join = StrokeJoin.Round),
            )

            // Pointer tail pointing directly at the required number below
            val tailPath = Path().apply {
                moveTo(centerX - 12f, tailTop)
                lineTo(centerX, size.height - 2f)
                lineTo(centerX + 12f, tailTop)
                close()
            }
            drawPath(path = tailPath, color = Color(0xFFFFFBE6))
            drawLine(
                color = ForestInk,
                start = Offset(centerX - 11f, tailTop + 1f),
                end = Offset(centerX, size.height - 2f),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = ForestInk,
                start = Offset(centerX + 11f, tailTop + 1f),
                end = Offset(centerX, size.height - 2f),
                strokeWidth = 4.2f,
                cap = StrokeCap.Round,
            )

            // Little comic action lines beside bubble
            drawLine(
                color = HoneyOrange,
                start = Offset(size.width - 10f, 10f),
                end = Offset(size.width - 2f, 4f),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = HoneyOrange,
                start = Offset(size.width - 8f, 20f),
                end = Offset(size.width - 1f, 18f),
                strokeWidth = 3.0f,
                cap = StrokeCap.Round,
            )
        }

        // Animated waving hand + bold toddler prompt
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .padding(top = 9.dp, start = 12.dp, end = 12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.WavingHand,
                contentDescription = "Chạm số $numberValue nhé",
                tint = HoneyOrange,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        rotationZ = waveAngle
                    },
            )
            Text(
                text = "Chạm số $numberValue nhé!",
                fontFamily = Baloo2FontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ForestInk,
                maxLines = 1,
            )
        }
    }
}
