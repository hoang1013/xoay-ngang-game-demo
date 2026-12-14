package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.EvolutionCelebrationState
import com.example.model.EvolutionRibbonState
import com.example.model.TreeGeometryHelper
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class CelebrationParticleSpec(
    val isLeaf: Boolean,
    val startOffsetXFrac: Float,
    val driftAmplitudeFrac: Float,
    val riseSpanFrac: Float,
    val delayFrac: Float,
    val baseRadiusDp: Float,
    val spinDegPerCycle: Float,
    val phaseRad: Float,
    val color: Color,
)

private val CelebrationParticleSpecs: List<CelebrationParticleSpec> = List(20) { index ->
    val goldenRatio = 0.6180339887f
    val u = ((index + 0.5f) * goldenRatio) % 1f
    val spread = (u - 0.5f) * 0.34f
    val isLeaf = index % 3 == 0
    val palette = if (isLeaf) {
        listOf(
            Color(0xFFA7E97B),
            Color(0xFF7ED957),
            Color(0xFFD9F99D),
            Color(0xFFFDE047),
        )
    } else {
        listOf(
            Color(0xFFFFF59D),
            Color(0xFFFFD54F),
            Color(0xFFFFB74D),
            Color(0xFFFFFFFF),
        )
    }
    CelebrationParticleSpec(
        isLeaf = isLeaf,
        startOffsetXFrac = spread,
        driftAmplitudeFrac = 0.018f + (index % 5) * 0.008f,
        riseSpanFrac = 0.34f + (index % 4) * 0.09f,
        delayFrac = (index % 6) * 0.045f,
        baseRadiusDp = if (isLeaf) 7.5f + (index % 3) * 2.2f else 5.0f + (index % 4) * 1.8f,
        spinDegPerCycle = (if (index % 2 == 0) 1f else -1f) * (110f + (index % 5) * 35f),
        phaseRad = (index * 1.37f) % (2f * PI.toFloat()),
        color = palette[index % palette.size],
    )
}

/**
 * 100% Compose Canvas celebration effect layered over the Knowledge Tree during Sprint C2 evolution:
 * - Warm honey-gold radiant aura peaking around ~0.45s to smoothly mask the tree level scale jump.
 * - 20 deterministic sparkling stars & luminous young leaves drifting gently from roots to canopy.
 * - Synchronized with [overviewScale] and [cameraPanY] so the glow stays centered on the tree.
 */
@Composable
fun EvolutionCelebrationCanvasOverlay(
    celebration: EvolutionCelebrationState,
    treeLevel: Int,
    cameraPanY: Float,
    overviewScale: Float,
    modifier: Modifier = Modifier,
) {
    val totalMsInt = if (celebration.isPanoramaZoom) 2200 else 1400
    val totalMs = totalMsInt.toFloat()
    val peakFrac = (450f / totalMs).coerceIn(0.15f, 0.45f)

    // Drive progress locally inside Canvas draw scope so the celebration never triggers
    // parent recompositions during Level 8+ panorama zoom transitions.
    val localProgress = remember(celebration.spec.toLevel, celebration.spec.creatureId) {
        Animatable(celebration.progress.coerceIn(0f, 1f))
    }
    LaunchedEffect(celebration.spec.toLevel, celebration.spec.creatureId) {
        localProgress.snapTo(celebration.progress.coerceIn(0f, 1f))
        localProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = totalMsInt, easing = LinearEasing),
        )
    }
    val scratchPath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("evolution_celebration_canvas"),
    ) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val w = size.width
        val h = size.height

        val progress = localProgress.value.coerceIn(0f, 1f)
        val auraEnvelope = if (progress <= peakFrac) {
            val u = (progress / peakFrac).coerceIn(0f, 1f)
            sin(u * (PI / 2.0)).toFloat()
        } else {
            val u = ((progress - peakFrac) / (1f - peakFrac)).coerceIn(0f, 1f)
            val eased = 1f - u
            eased * eased
        }
        val ringProgress = ((progress - peakFrac * 0.65f) / (1f - peakFrac * 0.65f)).coerceIn(0f, 1f)

        // Sync anchor to the exact Knowledge Tree center/canopy under active panorama scale & vertical camera pan
        val stage = TreeGeometryHelper.specForLevel(treeLevel).stage
        val baseWorldCenterY = TreeGeometryHelper.treeMouthYNorm(stage, treeLevel) - 0.04f
        val screenNormY = TreeGeometryHelper.worldToScreenNormY(baseWorldCenterY, cameraPanY)
        val pivotY = TreeGeometryHelper.PANORAMA_PIVOT_Y
        val syncedNormY = (pivotY + (screenNormY - pivotY) * overviewScale).coerceIn(0.24f, 0.72f)
        val syncedRootNormY = (pivotY + (TreeGeometryHelper.worldToScreenNormY(0.80f, cameraPanY) - pivotY) * overviewScale)
            .coerceIn(0.54f, 0.90f)

        val center = Offset(x = w * TreeGeometryHelper.TREE_CENTER_X, y = h * syncedNormY)
        if (!center.isFinitePoint()) return@Canvas
        val baseDim = minOf(w, h)
        val glowScale = 0.62f + 0.48f * auraEnvelope + 0.18f * ringProgress
        val outerRadius = safeGradientRadius(baseDim * 0.46f * glowScale * overviewScale.coerceIn(0.68f, 1.10f))

        // 1. Warm honey-sun radial aura covering the tree level jump seamlessly at ~0.45s
        if (auraEnvelope > 0.01f) {
            drawCircle(
                brush = safeRadialGradient(
                    0.0f to Color(0xFFFFFDF0).copy(alpha = (0.84f * auraEnvelope).coerceIn(0f, 0.90f)),
                    0.30f to Color(0xFFFFE082).copy(alpha = (0.62f * auraEnvelope).coerceIn(0f, 0.72f)),
                    0.64f to Color(0xFFFFB74D).copy(alpha = (0.28f * auraEnvelope).coerceIn(0f, 0.36f)),
                    1.0f to Color.Transparent,
                    center = center,
                    radius = outerRadius,
                ),
                radius = outerRadius,
                center = center,
            )

            // Soft golden sunbeam rays (solid translucent strokes instead of 8 per-frame gradient shaders)
            val rayCount = 8
            val rayAlpha = (0.24f * auraEnvelope).coerceIn(0f, 0.30f)
            val rayBaseRot = progress * 38f
            val rayColorOuter = Color(0xFFFFE082).copy(alpha = rayAlpha * 0.70f)
            val rayColorInner = Color(0xFFFFF8DC).copy(alpha = rayAlpha)
            val rayStrokePx = 9.dp.toPx() * (0.65f + 0.35f * auraEnvelope)
            for (r in 0 until rayCount) {
                val angleDeg = rayBaseRot + r * (360f / rayCount)
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()
                val innerR = outerRadius * 0.16f
                val midR = outerRadius * 0.48f
                val tipR = outerRadius * (0.72f + 0.14f * sin(progress * 6f + r))
                val start = Offset(center.x + cosA * innerR, center.y + sinA * innerR)
                val mid = Offset(center.x + cosA * midR, center.y + sinA * midR)
                val end = Offset(center.x + cosA * tipR, center.y + sinA * tipR)
                drawLine(color = rayColorOuter, start = start, end = end, strokeWidth = rayStrokePx)
                drawLine(color = rayColorInner, start = start, end = mid, strokeWidth = rayStrokePx * 0.6f)
            }
        }

        // 2. Gentle expanding golden ripple ring emanating right at the level-up peak
        if (ringProgress in 0.01f..0.98f) {
            val ringAlpha = ((1f - ringProgress) * (1f - ringProgress) * 0.60f).coerceIn(0f, 0.62f)
            val ringRadius = outerRadius * (0.30f + ringProgress * 0.88f)
            drawCircle(
                color = Color(0xFFFFE57F).copy(alpha = ringAlpha),
                radius = ringRadius,
                center = center,
                style = Stroke(width = (4.5.dp.toPx() * (1f - ringProgress * 0.55f)).coerceAtLeast(1.2f)),
            )
        }

        // 3. 20 sparkling golden stars & glowing young leaves floating from roots toward canopy
        val scaleSpread = overviewScale.coerceIn(0.65f, 1.15f)
        CelebrationParticleSpecs.forEach { p ->
            val localT = ((progress - p.delayFrac) / (1f - p.delayFrac)).coerceIn(0f, 1f)
            if (localT <= 0f || localT >= 1f) return@forEach

            val fadeIn = (localT / 0.18f).coerceIn(0f, 1f)
            val fadeOut = ((1f - localT) / 0.30f).coerceIn(0f, 1f)
            val twinkle = 0.72f + 0.28f * sin(localT * 10f + p.phaseRad)
            val alpha = (fadeIn * fadeOut * twinkle).coerceIn(0f, 1f)
            if (alpha <= 0.02f) return@forEach

            val easedRise = 1f - (1f - localT) * (1f - localT)
            val sway = sin(localT * 2f * PI.toFloat() + p.phaseRad) * p.driftAmplitudeFrac
            val px = w * (TreeGeometryHelper.TREE_CENTER_X + (p.startOffsetXFrac + sway) * scaleSpread)
            val py = h * (syncedRootNormY - easedRise * p.riseSpanFrac * scaleSpread)
            val radiusPx = p.baseRadiusDp.dp.toPx() * (0.78f + 0.32f * sin(localT * PI.toFloat()))
            val rotationDeg = p.spinDegPerCycle * localT + p.phaseRad * 25f

            if (p.isLeaf) {
                drawYoungLeaf(
                    path = scratchPath,
                    center = Offset(px, py),
                    radiusPx = radiusPx,
                    rotationDeg = rotationDeg,
                    color = p.color.copy(alpha = alpha),
                )
            } else {
                drawSparkleStar(
                    path = scratchPath,
                    center = Offset(px, py),
                    radiusPx = radiusPx,
                    rotationDeg = rotationDeg,
                    color = p.color.copy(alpha = alpha),
                )
            }
        }
    }
}

private fun DrawScope.drawSparkleStar(
    path: Path,
    center: Offset,
    radiusPx: Float,
    rotationDeg: Float,
    color: Color,
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val inner = radiusPx * 0.32f
        path.reset()
        path.moveTo(center.x, center.y - radiusPx)
        path.lineTo(center.x + inner, center.y - inner)
        path.lineTo(center.x + radiusPx, center.y)
        path.lineTo(center.x + inner, center.y + inner)
        path.lineTo(center.x, center.y + radiusPx)
        path.lineTo(center.x - inner, center.y + inner)
        path.lineTo(center.x - radiusPx, center.y)
        path.lineTo(center.x - inner, center.y - inner)
        path.close()
        drawCircle(
            color = color.copy(alpha = (color.alpha * 0.32f).coerceIn(0f, 1f)),
            radius = radiusPx * 1.15f,
            center = center,
        )
        drawPath(path = path, color = color)
    }
}

private fun DrawScope.drawYoungLeaf(
    path: Path,
    center: Offset,
    radiusPx: Float,
    rotationDeg: Float,
    color: Color,
) {
    rotate(degrees = rotationDeg, pivot = center) {
        path.reset()
        path.moveTo(center.x, center.y - radiusPx)
        path.quadraticTo(
            center.x + radiusPx * 0.92f,
            center.y - radiusPx * 0.12f,
            center.x,
            center.y + radiusPx,
        )
        path.quadraticTo(
            center.x - radiusPx * 0.92f,
            center.y - radiusPx * 0.12f,
            center.x,
            center.y - radiusPx,
        )
        path.close()
        drawPath(path = path, color = color)
        drawLine(
            color = Color.White.copy(alpha = (color.alpha * 0.55f).coerceIn(0f, 1f)),
            start = Offset(center.x, center.y - radiusPx * 0.65f),
            end = Offset(center.x, center.y + radiusPx * 0.72f),
            strokeWidth = (radiusPx * 0.13f).coerceAtLeast(1f),
        )
    }
}

/**
 * Compact 1-line touch-through celebration pill positioned right below the top HUD row (~52.dp).
 * Automatically slides in when the tree levels up and fades out smoothly without intercepting taps.
 */
@Composable
fun EvolutionCelebrationRibbon(
    ribbon: EvolutionRibbonState?,
    modifier: Modifier = Modifier,
) {
    var lastShown by remember { mutableStateOf(ribbon) }
    if (ribbon != null) {
        lastShown = ribbon
    }

    Box(
        modifier = modifier
            .displayCutoutPadding()
            .padding(top = 52.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = ribbon != null,
            enter = slideInVertically(
                initialOffsetY = { -it / 2 },
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            ) + fadeIn(animationSpec = tween(durationMillis = 240)),
            exit = fadeOut(animationSpec = tween(durationMillis = 420)),
        ) {
            val content = lastShown ?: return@AnimatedVisibility
            val message = if (content.newlyUnlockedNotebookId != null) {
                "✨ Cây lên Cấp ${content.toLevel}! Đã mở khóa ${content.displayName} vào Sổ Tay"
            } else {
                "✨ Tuyệt vời! Cây đã lớn lên Cấp ${content.toLevel}!"
            }

            Surface(
                color = Color(0xF6FFF8E7),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.8.dp, Color(0xFFFFB74D)),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("evolution_celebration_ribbon"),
            ) {
                Text(
                    text = message,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }
    }
}
