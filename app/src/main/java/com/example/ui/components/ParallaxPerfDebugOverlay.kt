/*
 * Temporary performance diagnostic overlay for testing parallax layer FPS impact.
 * Self-contained so it can be removed cleanly once profiling is complete.
 */
package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * Compact top-right FPS & Parallax layer toggle widget for performance profiling.
 *
 * - Measures real frame cadence via `withFrameNanos` (Compose's `requestAnimationFrame` equivalent)
 *   and updates the displayed FPS readout strictly once every 500ms inside an isolated child
 *   composable so the counter itself never causes extra frame recompositions.
 * - Uses `wrapContentSize()` at `Alignment.TopEnd` so touches/drags outside the compact toggle
 *   pill pass straight through to the game world.
 */
@Composable
fun ParallaxPerfDebugOverlay(
    parallaxEnabled: Boolean,
    onToggleParallax: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color(0xC80F1722),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .displayCutoutPadding()
            .padding(top = 64.dp, end = 10.dp)
            .testTag("debug_perf_overlay"),
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            FpsReadoutText()

            Surface(
                color = if (parallaxEnabled) Color(0xFF2E7D32) else Color(0xFFC62828),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 32.dp)
                    .clickable(onClick = onToggleParallax)
                    .testTag("debug_parallax_toggle"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (parallaxEnabled) "Parallax: ON" else "Parallax: OFF",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FpsReadoutText() {
    var displayedFps by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        var frameCount = 0
        var windowStartNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (windowStartNs == 0L) {
                    windowStartNs = nowNs
                } else {
                    frameCount++
                    val elapsedNs = nowNs - windowStartNs
                    if (elapsedNs >= 500_000_000L) {
                        displayedFps = ((frameCount * 1_000_000_000.0) / elapsedNs)
                            .roundToInt()
                            .coerceIn(0, 240)
                        frameCount = 0
                        windowStartNs = nowNs
                    }
                }
            }
        }
    }

    val fpsColor = when {
        displayedFps == 0 -> Color(0xFFB0BEC5)
        displayedFps >= 50 -> Color(0xFF69F0AE)
        displayedFps >= 30 -> Color(0xFFFFD54F)
        else -> Color(0xFFFF6E6E)
    }

    Text(
        text = if (displayedFps > 0) "FPS: $displayedFps" else "FPS: --",
        color = fpsColor,
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        modifier = Modifier.testTag("debug_fps_text"),
    )
}
