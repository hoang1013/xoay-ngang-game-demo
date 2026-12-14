package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val HIVE_OUTLINE = Color(0xFF4B240C)
private val HIVE_WOOD_MID = Color(0xFF8C562B)
private val HIVE_WOOD_DARK = Color(0xFF6B3D1B)
private val HIVE_LEAF_LIGHT = Color(0xFF7CB342)
private val HIVE_LEAF_DARK = Color(0xFF558B2F)

private val BEE_YELLOW = Color(0xFFFFD835)
private val BEE_YELLOW_HIGHLIGHT = Color(0xFFFFF59D)
private val BEE_STRIPE = Color(0xFF4B240C)
private val BEE_WING = Color(0xFFD6F1FF)
private val BEE_CHEEK = Color(0xFFFF9E80)

private data class BeehiveTierPalette(
    val topLight: Color,
    val midFill: Color,
    val bottomShade: Color,
    val highlight: Color,
    val holeDark: Color,
    val holeInnerRim: Color,
    val coilWidths: List<Float>,
    val holeCoilIndex: Int,
)

private val TIER_1_PALETTE = BeehiveTierPalette(
    topLight = Color(0xFFFFF1A8),
    midFill = Color(0xFFFFDF73),
    bottomShade = Color(0xFFEBAC43),
    highlight = Color(0xFFFFFCE2),
    holeDark = Color(0xFF4A220D),
    holeInnerRim = Color(0xFF854B24),
    // 5 cute compact teardrop coils
    coilWidths = listOf(0.56f, 0.84f, 1.00f, 0.82f, 0.54f),
    holeCoilIndex = 2,
)

private val TIER_2_PALETTE = BeehiveTierPalette(
    topLight = Color(0xFFFFE138),
    midFill = Color(0xFFFFC107),
    bottomShade = Color(0xFFE88600),
    highlight = Color(0xFFFFF6A6),
    holeDark = Color(0xFF3E1A07),
    holeInnerRim = Color(0xFF753B16),
    // 7 plump lush coils with bulging center belly
    coilWidths = listOf(0.46f, 0.68f, 0.86f, 1.02f, 0.88f, 0.68f, 0.44f),
    holeCoilIndex = 3,
)

private val TIER_3_PALETTE = BeehiveTierPalette(
    topLight = Color(0xFFFFE22B),
    midFill = Color(0xFFFFAE00),
    bottomShade = Color(0xFFE36B00),
    highlight = Color(0xFFFFF8B0),
    holeDark = Color(0xFF331305),
    holeInnerRim = Color(0xFF6B3210),
    // 7 massive extra-plump overlapping coils with dramatic wide belly
    coilWidths = listOf(0.48f, 0.72f, 0.90f, 1.08f, 0.92f, 0.72f, 0.46f),
    holeCoilIndex = 3,
)

private fun paletteForTier(level: Int): BeehiveTierPalette = when (level.coerceIn(1, 3)) {
    1 -> TIER_1_PALETTE
    2 -> TIER_2_PALETTE
    else -> TIER_3_PALETTE
}

/**
 * Storybook 3-level hanging beehive sprite matching the 3-tier cartoon reference:
 * - Cấp 1: Small pale butter-yellow 5-coil beehive + 1 smiling cartoon bee
 * - Cấp 2: Medium rich golden 7-coil beehive + dripping honey drop + 3 smiling cartoon bees
 * - Cấp 3: Large lush honey-orange beehive + overflowing oozing honey from entrance + side/bottom drips + 3 smiling cartoon bees
 */
@Composable
fun BeehiveSprite2D(
    level: Int,
    modifier: Modifier = Modifier,
    showLevelPlaque: Boolean = true,
) {
    val tier = level.coerceIn(1, 3)
    val infinite = rememberInfiniteTransition(label = "beehive_3tier")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "beehive_pulse",
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.50f
            val cy = size.height * 0.46f
            val r = size.minDimension * 0.34f
            val sway = sin(pulse) * r * 0.055f
            val hx = cx + sway

            // Subtle warm storybook glow behind Tier 3 giant hive
            if (tier >= 3) {
                val auraAlpha = (0.16f + 0.05f * sin(pulse)).coerceIn(0.08f, 0.28f)
                drawCircle(
                    color = Color(0xFFFFD54F).copy(alpha = auraAlpha),
                    radius = r * 1.15f,
                    center = Offset(hx, cy + r * 0.06f),
                )
            }

            // Short woody branch clasp + stem hanging from tree canopy
            drawHangingStemAndTwig(
                anchorX = cx,
                hiveX = hx,
                stemTopY = cy - r * 1.06f,
                stemBottomY = cy - r * 0.72f,
                r = r,
                tier = tier,
            )

            // Main 3-tier cartoon beehive body (coils, outlines, highlights, entrance hole, honey drips)
            drawCartoonBeehiveBody(
                cx = hx,
                cy = cy + r * 0.04f,
                radius = r,
                tier = tier,
                animPhase = pulse,
            )

            // Cute animated smiling bees orbiting around the beehive matching reference counts:
            // Tier 1: 1 bee (lower-right)
            // Tier 2: 3 bees (left, upper-right, lower-right)
            // Tier 3: 3 bees (lower-left, upper-right, lower-right)
            val beeScale = r * when (tier) {
                1 -> 0.25f
                2 -> 0.23f
                else -> 0.22f
            }
            val beeAnchors = when (tier) {
                1 -> listOf(
                    Triple(0.88f, 0.62f, false),
                )
                2 -> listOf(
                    Triple(-0.96f, -0.05f, true),
                    Triple(0.95f, -0.22f, false),
                    Triple(0.88f, 0.76f, false),
                )
                else -> listOf(
                    Triple(-0.94f, 0.56f, true),
                    Triple(0.98f, -0.42f, false),
                    Triple(0.92f, 0.62f, false),
                )
            }
            beeAnchors.forEachIndexed { idx, (ox, oy, facingRight) ->
                val bobX = cos(pulse * (1.3f + idx * 0.25f) + idx * 2.1f) * r * 0.08f
                val bobY = sin(pulse * (2.0f + idx * 0.30f) + idx * 1.7f) * r * 0.09f
                val wingFlap = sin(pulse * 8.0f + idx * 1.9f)
                drawCuteCartoonBee(
                    center = Offset(hx + ox * r + bobX, cy + oy * r + bobY),
                    sizeRadius = beeScale,
                    facingRight = facingRight,
                    wingFlap = wingFlap,
                )
            }
        }

        if (showLevelPlaque) {
            BeehiveWoodenPlaque(
                tier = tier,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * Draws a small woody stem with subtle leafy attachment so the hive hangs naturally from a tree branch.
 */
private fun DrawScope.drawHangingStemAndTwig(
    anchorX: Float,
    hiveX: Float,
    stemTopY: Float,
    stemBottomY: Float,
    r: Float,
    tier: Int,
) {
    val strokeW = (r * 0.075f).coerceAtLeast(1.8f)
    val stemHalfW = r * (0.075f + (tier - 1) * 0.012f)

    // Vertical woody stalk
    val stemPath = Path().apply {
        moveTo(anchorX - stemHalfW, stemTopY)
        lineTo(anchorX + stemHalfW, stemTopY)
        lineTo(hiveX + stemHalfW * 0.9f, stemBottomY)
        lineTo(hiveX - stemHalfW * 0.9f, stemBottomY)
        close()
    }
    drawPath(stemPath, color = HIVE_WOOD_MID)
    drawPath(stemPath, color = HIVE_OUTLINE, style = Stroke(width = strokeW, join = StrokeJoin.Round))

    // Tiny branch stub + 2 crisp green leaves hugging the stem top
    val twigHalfW = r * (0.34f + (tier - 1) * 0.06f)
    val twigThickness = r * (0.11f + (tier - 1) * 0.02f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(HIVE_WOOD_MID, HIVE_WOOD_DARK),
            startY = stemTopY - twigThickness * 0.6f,
            endY = stemTopY + twigThickness * 0.6f,
        ),
        topLeft = Offset(anchorX - twigHalfW, stemTopY - twigThickness * 0.55f),
        size = Size(twigHalfW * 2f, twigThickness),
        cornerRadius = CornerRadius(twigThickness * 0.5f, twigThickness * 0.5f),
    )
    drawRoundRect(
        color = HIVE_OUTLINE,
        topLeft = Offset(anchorX - twigHalfW, stemTopY - twigThickness * 0.55f),
        size = Size(twigHalfW * 2f, twigThickness),
        cornerRadius = CornerRadius(twigThickness * 0.5f, twigThickness * 0.5f),
        style = Stroke(width = strokeW),
    )

    // Two small storybook leaves peeking out on left/right of the twig
    drawMiniLeaf(
        base = Offset(anchorX - twigHalfW * 0.72f, stemTopY - twigThickness * 0.1f),
        angleDeg = -142f,
        length = r * 0.34f,
        strokeW = strokeW * 0.85f,
    )
    drawMiniLeaf(
        base = Offset(anchorX + twigHalfW * 0.68f, stemTopY - twigThickness * 0.1f),
        angleDeg = -36f,
        length = r * 0.30f,
        strokeW = strokeW * 0.85f,
    )
}

private fun DrawScope.drawMiniLeaf(
    base: Offset,
    angleDeg: Float,
    length: Float,
    strokeW: Float,
) {
    rotate(degrees = angleDeg, pivot = base) {
        val leafPath = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(
                base.x + length * 0.45f,
                base.y - length * 0.42f,
                base.x + length,
                base.y,
            )
            quadraticTo(
                base.x + length * 0.45f,
                base.y + length * 0.42f,
                base.x,
                base.y,
            )
            close()
        }
        drawPath(
            path = leafPath,
            brush = Brush.verticalGradient(
                colors = listOf(HIVE_LEAF_LIGHT, HIVE_LEAF_DARK),
                startY = base.y - length * 0.35f,
                endY = base.y + length * 0.35f,
            ),
        )
        drawPath(leafPath, color = HIVE_OUTLINE, style = Stroke(width = strokeW, join = StrokeJoin.Round))
        drawLine(
            color = HIVE_OUTLINE.copy(alpha = 0.65f),
            start = Offset(base.x + length * 0.12f, base.y),
            end = Offset(base.x + length * 0.76f, base.y),
            strokeWidth = strokeW * 0.65f,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Reusable pure Canvas renderer for the 3-tier storybook cartoon beehive body (used for both
 * hanging tree beehives and tumbling/landed [com.example.model.FallenBeehive]s!).
 */
fun DrawScope.drawCartoonBeehiveBody(
    cx: Float,
    cy: Float,
    radius: Float,
    tier: Int,
    animPhase: Float = 0f,
) {
    val clampedTier = tier.coerceIn(1, 3)
    val palette = paletteForTier(clampedTier)
    val strokeW = (radius * 0.082f).coerceAtLeast(1.9f)

    val coils = palette.coilWidths
    val coilCount = coils.size
    val totalHeight = radius * when (clampedTier) {
        1 -> 1.48f
        2 -> 1.66f
        else -> 1.72f
    }
    val topY = cy - totalHeight * 0.50f
    val stepY = totalHeight / (coilCount.toFloat() + 0.35f)
    val maxWidth = radius * when (clampedTier) {
        1 -> 1.48f
        2 -> 1.60f
        else -> 1.72f
    }

    // Draw coils from bottom up OR overlapping outward from center belly so upper coils nest cleanly
    // In the reference image, the central belly coil overlaps nicely in front, with top & bottom coils layered behind!
    val holeIdx = palette.holeCoilIndex
    val drawOrder = buildList {
        // Bottom coils first (from bottom tip up to just below belly)
        for (i in coilCount - 1 downTo holeIdx + 1) add(i)
        // Top coils next (from top cap down to just above belly)
        for (i in 0 until holeIdx) add(i)
        // Main wide belly coil drawn on top for that signature plump bulbous silhouette!
        add(holeIdx)
    }

    var holeCenterX = cx + radius * 0.18f
    var holeCenterY = cy
    var holeRadiusX = radius * 0.18f
    var holeRadiusY = radius * 0.22f
    var bellyRightX = cx + maxWidth * 0.45f
    var bellyCenterY = cy

    for (idx in drawOrder) {
        val widthFrac = coils[idx]
        val isBelly = idx == holeIdx
        val coilW = maxWidth * widthFrac
        val coilH = if (isBelly) {
            stepY * 2.05f
        } else {
            stepY * 1.62f
        }
        val centerY = topY + stepY * (idx + 0.68f)
        val left = cx - coilW * 0.5f
        val top = centerY - coilH * 0.5f
        val cornerR = coilH * 0.48f

        // Warm vertical gradient per coil: sunny top -> golden mid -> amber underside shadow
        drawRoundRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to palette.topLight,
                    0.56f to palette.midFill,
                    1.00f to palette.bottomShade,
                ),
                startY = top,
                endY = top + coilH,
            ),
            topLeft = Offset(left, top),
            size = Size(coilW, coilH),
            cornerRadius = CornerRadius(cornerR, cornerR),
        )

        // Glossy curved cream highlight on upper-left shoulder of prominent coils
        if (idx in 0..holeIdx + 1) {
            val hlW = coilW * if (isBelly) 0.34f else 0.26f
            val hlH = coilH * if (isBelly) 0.24f else 0.22f
            val hlLeft = left + coilW * 0.13f
            val hlTop = top + coilH * 0.18f
            drawOval(
                color = palette.highlight.copy(alpha = if (isBelly) 0.88f else 0.65f),
                topLeft = Offset(hlLeft, hlTop),
                size = Size(hlW, hlH),
            )
            if (isBelly && clampedTier >= 2) {
                // Extra little specular dot right next to main highlight pill (exact storybook touch!)
                drawCircle(
                    color = palette.highlight.copy(alpha = 0.82f),
                    radius = hlH * 0.34f,
                    center = Offset(hlLeft + hlW + hlH * 0.55f, hlTop + hlH * 0.55f),
                )
            }
        }

        // Crisp dark-chocolate storybook outline around every pillowy coil
        drawRoundRect(
            color = HIVE_OUTLINE,
            topLeft = Offset(left, top),
            size = Size(coilW, coilH),
            cornerRadius = CornerRadius(cornerR, cornerR),
            style = Stroke(width = strokeW, join = StrokeJoin.Round),
        )

        if (isBelly) {
            holeCenterX = cx + coilW * 0.15f
            holeCenterY = centerY + coilH * 0.05f
            holeRadiusX = coilW * when (clampedTier) {
                1 -> 0.135f
                2 -> 0.145f
                else -> 0.155f
            }
            holeRadiusY = coilH * when (clampedTier) {
                1 -> 0.34f
                2 -> 0.39f
                else -> 0.43f
            }
            bellyRightX = left + coilW
            bellyCenterY = centerY
        }
    }

    // Dark oval beehive entrance hole with warm inner 3D rim
    drawOval(
        color = palette.holeDark,
        topLeft = Offset(holeCenterX - holeRadiusX, holeCenterY - holeRadiusY),
        size = Size(holeRadiusX * 2f, holeRadiusY * 2f),
    )
    // Inner warm-brown crescent depth on right rim of the entrance hole
    drawOval(
        color = palette.holeInnerRim.copy(alpha = 0.55f),
        topLeft = Offset(holeCenterX - holeRadiusX * 0.25f, holeCenterY - holeRadiusY * 0.78f),
        size = Size(holeRadiusX * 1.12f, holeRadiusY * 1.56f),
    )
    // Re-darken the deep left cavity
    drawOval(
        color = palette.holeDark,
        topLeft = Offset(holeCenterX - holeRadiusX * 0.92f, holeCenterY - holeRadiusY * 0.84f),
        size = Size(holeRadiusX * 1.55f, holeRadiusY * 1.68f),
    )
    drawOval(
        color = HIVE_OUTLINE,
        topLeft = Offset(holeCenterX - holeRadiusX, holeCenterY - holeRadiusY),
        size = Size(holeRadiusX * 2f, holeRadiusY * 2f),
        style = Stroke(width = strokeW * 0.95f),
    )

    // Tier-specific golden honey drips matching the reference image!
    when (clampedTier) {
        1 -> {
            // Tier 1 stays dry & fresh (no honey dripping yet)
        }
        2 -> {
            // Tier 2: 1 glossy golden honey teardrop hanging right below the entrance hole
            val bob = sin(animPhase * 1.5f) * radius * 0.03f
            drawHoneyTeardrop(
                tipTop = Offset(holeCenterX + holeRadiusX * 0.10f, holeCenterY + holeRadiusY * 0.96f + bob),
                dropWidth = radius * 0.15f,
                dropHeight = radius * 0.24f,
                strokeW = strokeW * 0.72f,
            )
        }
        else -> {
            // Tier 3: Thick oozing golden honey pouring out of the entrance hole + side cheek teardrop + falling bottom-left drop!
            val oozeStretch = 1f + 0.06f * sin(animPhase * 1.8f)
            val lipY = holeCenterY + holeRadiusY * 0.68f
            val oozePath = Path().apply {
                // Starts inside bottom lip of entrance hole and drapes smoothly downward in two glossy lobes
                moveTo(holeCenterX - holeRadiusX * 0.68f, lipY)
                quadraticTo(
                    holeCenterX,
                    lipY + holeRadiusY * 0.22f,
                    holeCenterX + holeRadiusX * 0.78f,
                    lipY - holeRadiusY * 0.05f,
                )
                // Right smaller honey tongue
                cubicTo(
                    holeCenterX + holeRadiusX * 1.05f,
                    lipY + radius * 0.26f * oozeStretch,
                    holeCenterX + holeRadiusX * 0.86f,
                    lipY + radius * 0.44f * oozeStretch,
                    holeCenterX + holeRadiusX * 0.56f,
                    lipY + radius * 0.39f * oozeStretch,
                )
                // Arch between right tongue and big center drip
                quadraticTo(
                    holeCenterX + holeRadiusX * 0.36f,
                    lipY + radius * 0.20f,
                    holeCenterX + holeRadiusX * 0.24f,
                    lipY + radius * 0.48f * oozeStretch,
                )
                // Big plump hanging central honey drip
                cubicTo(
                    holeCenterX + holeRadiusX * 0.32f,
                    lipY + radius * 0.64f * oozeStretch,
                    holeCenterX - holeRadiusX * 0.18f,
                    lipY + radius * 0.66f * oozeStretch,
                    holeCenterX - holeRadiusX * 0.16f,
                    lipY + radius * 0.44f * oozeStretch,
                )
                // Sweep back up to left lip
                quadraticTo(
                    holeCenterX - holeRadiusX * 0.22f,
                    lipY + radius * 0.18f,
                    holeCenterX - holeRadiusX * 0.68f,
                    lipY,
                )
                close()
            }
            drawPath(
                path = oozePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFE55C), Color(0xFFFFB71B), Color(0xFFF38C00)),
                    startY = lipY,
                    endY = lipY + radius * 0.66f,
                ),
            )
            drawPath(
                path = oozePath,
                color = HIVE_OUTLINE,
                style = Stroke(width = strokeW * 0.76f, join = StrokeJoin.Round),
            )
            // Bright white-cream specular shine inside the big hanging honey bulb
            drawOval(
                color = Color(0xFFFFFDE7).copy(alpha = 0.85f),
                topLeft = Offset(holeCenterX - holeRadiusX * 0.04f, lipY + radius * 0.36f * oozeStretch),
                size = Size(radius * 0.075f, radius * 0.13f),
            )

            // Side teardrop clinging to the right cheek of the belly lobe
            drawHoneyTeardrop(
                tipTop = Offset(bellyRightX - radius * 0.26f, bellyCenterY - radius * 0.20f),
                dropWidth = radius * 0.17f,
                dropHeight = radius * 0.27f,
                strokeW = strokeW * 0.74f,
            )

            // Animated falling golden honey droplet off the bottom-left edge of the giant hive
            val fallFrac = ((animPhase / (2f * PI.toFloat())) % 1f)
            drawHoneyTeardrop(
                tipTop = Offset(
                    cx - radius * 0.40f,
                    cy + totalHeight * 0.43f + fallFrac * radius * 0.20f,
                ),
                dropWidth = radius * 0.15f,
                dropHeight = radius * 0.23f,
                strokeW = strokeW * 0.70f,
            )
        }
    }
}

private fun DrawScope.drawHoneyTeardrop(
    tipTop: Offset,
    dropWidth: Float,
    dropHeight: Float,
    strokeW: Float,
) {
    val path = Path().apply {
        moveTo(tipTop.x, tipTop.y)
        cubicTo(
            tipTop.x + dropWidth * 0.65f,
            tipTop.y + dropHeight * 0.56f,
            tipTop.x + dropWidth * 0.55f,
            tipTop.y + dropHeight,
            tipTop.x,
            tipTop.y + dropHeight,
        )
        cubicTo(
            tipTop.x - dropWidth * 0.55f,
            tipTop.y + dropHeight,
            tipTop.x - dropWidth * 0.65f,
            tipTop.y + dropHeight * 0.56f,
            tipTop.x,
            tipTop.y,
        )
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFEB6B), Color(0xFFFFB300)),
            startY = tipTop.y,
            endY = tipTop.y + dropHeight,
        ),
    )
    drawPath(path, color = HIVE_OUTLINE, style = Stroke(width = strokeW, join = StrokeJoin.Round))
    drawCircle(
        color = Color(0xFFFFFDE7).copy(alpha = 0.88f),
        radius = dropWidth * 0.16f,
        center = Offset(tipTop.x - dropWidth * 0.15f, tipTop.y + dropHeight * 0.64f),
    )
}

/**
 * Draws the adorable chubby smiling cartoon bee from the user's reference art:
 * - Twin pale-blue translucent fluttering wings with dark-brown outlines
 * - Plump golden-yellow oval body with 2 curved chestnut stripes & tiny stinger
 * - Big friendly dark eyes with white sparkle dots, happy curved smile, rosy cheek, and tiny antennae
 */
fun DrawScope.drawCuteCartoonBee(
    center: Offset,
    sizeRadius: Float,
    facingRight: Boolean,
    wingFlap: Float = 0f,
) {
    val dir = if (facingRight) 1f else -1f
    val r = sizeRadius.coerceAtLeast(3.5f)
    val sw = (r * 0.18f).coerceAtLeast(1.2f)
    val flapDeg = wingFlap * 14f

    // Back translucent sky-blue wing
    rotate(degrees = dir * (-18f - flapDeg), pivot = Offset(center.x - dir * r * 0.15f, center.y - r * 0.55f)) {
        drawOval(
            color = BEE_WING.copy(alpha = 0.90f),
            topLeft = Offset(center.x - dir * r * 0.15f - r * 0.42f, center.y - r * 1.40f),
            size = Size(r * 0.84f, r * 0.96f),
        )
        drawOval(
            color = HIVE_OUTLINE,
            topLeft = Offset(center.x - dir * r * 0.15f - r * 0.42f, center.y - r * 1.40f),
            size = Size(r * 0.84f, r * 0.96f),
            style = Stroke(width = sw * 0.85f),
        )
    }

    // Front translucent sky-blue wing
    rotate(degrees = dir * (-42f + flapDeg), pivot = Offset(center.x - dir * r * 0.35f, center.y - r * 0.42f)) {
        drawOval(
            color = BEE_WING.copy(alpha = 0.94f),
            topLeft = Offset(center.x - dir * r * 0.35f - r * 0.46f, center.y - r * 1.32f),
            size = Size(r * 0.92f, r * 0.92f),
        )
        drawOval(
            color = HIVE_OUTLINE,
            topLeft = Offset(center.x - dir * r * 0.35f - r * 0.46f, center.y - r * 1.32f),
            size = Size(r * 0.92f, r * 0.92f),
            style = Stroke(width = sw * 0.85f),
        )
    }

    // Tiny stinger at the back
    val stingerPath = Path().apply {
        moveTo(center.x - dir * r * 1.05f, center.y - r * 0.14f)
        lineTo(center.x - dir * r * 1.38f, center.y + r * 0.05f)
        lineTo(center.x - dir * r * 1.02f, center.y + r * 0.24f)
        close()
    }
    drawPath(stingerPath, color = BEE_STRIPE)

    // Tiny cartoon legs underneath
    for (legIdx in 0..2) {
        val lx = center.x + dir * (-0.42f + legIdx * 0.36f) * r
        drawLine(
            color = HIVE_OUTLINE,
            start = Offset(lx, center.y + r * 0.72f),
            end = Offset(lx - dir * r * 0.10f, center.y + r * 1.04f),
            strokeWidth = sw * 0.85f,
            cap = StrokeCap.Round,
        )
    }

    // Plump oval yellow body
    val bodyW = r * 2.24f
    val bodyH = r * 1.72f
    val bodyTopLeft = Offset(center.x - bodyW * 0.5f, center.y - bodyH * 0.5f)
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(BEE_YELLOW_HIGHLIGHT, BEE_YELLOW, Color(0xFFF6A800)),
            startY = bodyTopLeft.y,
            endY = bodyTopLeft.y + bodyH,
        ),
        topLeft = bodyTopLeft,
        size = Size(bodyW, bodyH),
    )

    // Two rich dark-brown stripes across the rear half of the body
    val stripeX1 = center.x - dir * r * 0.14f
    val stripeX2 = center.x - dir * r * 0.56f
    drawLine(
        color = BEE_STRIPE,
        start = Offset(stripeX1, center.y - bodyH * 0.44f),
        end = Offset(stripeX1, center.y + bodyH * 0.44f),
        strokeWidth = r * 0.28f,
        cap = StrokeCap.Butt,
    )
    drawLine(
        color = BEE_STRIPE,
        start = Offset(stripeX2, center.y - bodyH * 0.36f),
        end = Offset(stripeX2, center.y + bodyH * 0.36f),
        strokeWidth = r * 0.26f,
        cap = StrokeCap.Butt,
    )

    // Body crisp outline
    drawOval(
        color = HIVE_OUTLINE,
        topLeft = bodyTopLeft,
        size = Size(bodyW, bodyH),
        style = Stroke(width = sw),
    )

    // Cute antennae on head
    val headX = center.x + dir * r * 0.56f
    drawLine(
        color = HIVE_OUTLINE,
        start = Offset(headX - dir * r * 0.05f, center.y - r * 0.74f),
        end = Offset(headX + dir * r * 0.15f, center.y - r * 1.15f),
        strokeWidth = sw * 0.75f,
        cap = StrokeCap.Round,
    )
    drawCircle(HIVE_OUTLINE, r * 0.10f, Offset(headX + dir * r * 0.15f, center.y - r * 1.15f))

    // Friendly big eyes with glossy white eye sparkles
    val eyeBack = Offset(headX - dir * r * 0.08f, center.y - r * 0.14f)
    val eyeFront = Offset(headX + dir * r * 0.34f, center.y - r * 0.10f)
    val eyeR = r * 0.20f
    listOf(eyeBack, eyeFront).forEach { eye ->
        drawCircle(Color.White, eyeR * 1.15f, eye)
        drawCircle(HIVE_OUTLINE, eyeR * 0.78f, eye)
        drawCircle(Color.White, eyeR * 0.32f, Offset(eye.x - dir * eyeR * 0.20f, eye.y - eyeR * 0.22f))
    }

    // Rosy cheek + happy little smile
    drawCircle(
        color = BEE_CHEEK.copy(alpha = 0.72f),
        radius = r * 0.14f,
        center = Offset(headX - dir * r * 0.16f, center.y + r * 0.20f),
    )
    val smilePath = Path().apply {
        moveTo(headX + dir * r * 0.02f, center.y + r * 0.22f)
        quadraticTo(
            headX + dir * r * 0.18f,
            center.y + r * 0.42f,
            headX + dir * r * 0.34f,
            center.y + r * 0.20f,
        )
    }
    drawPath(
        path = smilePath,
        color = HIVE_OUTLINE,
        style = Stroke(width = sw * 0.72f, cap = StrokeCap.Round),
    )
}

/**
 * Warm cartoon wooden sign plaque (`CẤP 1` / `CẤP 2` / `CẤP 3`) matching the user's reference sheet.
 */
@Composable
fun BeehiveWoodenPlaque(
    tier: Int,
    modifier: Modifier = Modifier,
) {
    val clamped = tier.coerceIn(1, 3)
    val shape = RoundedCornerShape(6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFDFB078),
                        Color(0xFFC99259),
                        Color(0xFFB57C44),
                    ),
                ),
            )
            .border(1.5.dp, HIVE_OUTLINE, shape)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            text = "CẤP $clamped",
            color = Color(0xFF2B1205),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 10.sp,
            letterSpacing = 0.2.sp,
        )
    }
}
