package com.example.ui.sheets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.components.isSafeCanvasSize
import com.example.ui.components.safeGradientRadius
import com.example.ui.components.safeRadialGradient
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Palette tokens tailored to the illustrated forest-green leather field journal
internal val JournalInkDark = Color(0xFF4A2B11)
internal val JournalInkSepia = Color(0xFF634122)
internal val JournalPageNumberInk = Color(0xFF7B562E)
internal val JournalParchmentCenter = Color(0xFFFFF9E7)
internal val JournalParchmentEdge = Color(0xFFF3E4C1)
internal val JournalParchmentGutter = Color(0xFFD2B788)

private val LeatherLight = Color(0xFF247A52)
private val LeatherMid = Color(0xFF195E3E)
private val LeatherDark = Color(0xFF0E3B25)
private val LeatherRim = Color(0xFF0A2A1A)
private val LeatherStitch = Color(0xFF2D8C5E)
private val LeatherEmbossedDark = Color(0xFF0C3620)
private val LeatherEmbossedLight = Color(0xFF2D8D5E)

private val MetalLight = Color(0xFFC5B9AE)
private val MetalMid = Color(0xFF837870)
private val MetalDark = Color(0xFF4A433E)
private val MetalOutline = Color(0xFF2B2623)

private val PaperStackEdge1 = Color(0xFFA88F65)
private val PaperStackEdge2 = Color(0xFFC7B189)
private val PaperStackEdge3 = Color(0xFFE3D3B0)
private val PaperStackEdge4 = Color(0xFFF4E7C7)

/**
 * Full-bleed Canvas backdrop for the open Creature Field Journal:
 * - Soft ambient drop shadow
 * - Deep forest-green leather cover with raised spine tabs & saddle stitching
 * - Embossed botanical vine scrollwork along left & right leather margins
 * - 4 beveled metallic bronze-pewter L-shaped corner protectors
 * - Layered thick paper stack slices framing the open pages
 */
@Composable
internal fun JournalLeatherCoverCanvas(
    sideMarginPx: Float,
    topBottomMarginPx: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val coverPadX = 6.dp.toPx()
        val coverPadY = 7.dp.toPx()
        val left = coverPadX
        val top = coverPadY
        val right = w - coverPadX
        val bottom = h - coverPadY
        val coverW = (right - left).coerceAtLeast(1f)
        val coverH = (bottom - top).coerceAtLeast(1f)
        val cornerR = 14.dp.toPx()

        // 1. Soft multi-layered drop shadow under the leather book
        drawRoundRect(
            color = Color(0x4A061A0D),
            topLeft = Offset(left - 2.dp.toPx(), top + 6.dp.toPx()),
            size = Size(coverW + 4.dp.toPx(), coverH + 4.dp.toPx()),
            cornerRadius = CornerRadius(cornerR + 3.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0x30051409),
            topLeft = Offset(left + 1.dp.toPx(), top + 9.dp.toPx()),
            size = Size(coverW - 2.dp.toPx(), coverH + 5.dp.toPx()),
            cornerRadius = CornerRadius(cornerR + 4.dp.toPx()),
        )

        // 2. Center raised leather spine hump (top & bottom)
        val spineW = (coverW * 0.145f).coerceIn(52.dp.toPx(), 108.dp.toPx())
        val spineLeft = (w - spineW) * 0.5f
        val spineHump = 5.dp.toPx()
        val spineBrush = Brush.horizontalGradient(
            colors = listOf(LeatherDark, LeatherLight, LeatherMid, LeatherDark),
            startX = spineLeft,
            endX = spineLeft + spineW,
        )
        drawRoundRect(
            brush = spineBrush,
            topLeft = Offset(spineLeft, top - spineHump * 0.55f),
            size = Size(spineW, coverH + spineHump * 1.1f),
            cornerRadius = CornerRadius(12.dp.toPx()),
        )
        drawRoundRect(
            color = LeatherRim,
            topLeft = Offset(spineLeft, top - spineHump * 0.55f),
            size = Size(spineW, coverH + spineHump * 1.1f),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx()),
        )

        // 3. Main forest-green leather cover body
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(LeatherLight, LeatherMid, LeatherDark),
                startY = top,
                endY = bottom,
            ),
            topLeft = Offset(left, top),
            size = Size(coverW, coverH),
            cornerRadius = CornerRadius(cornerR),
        )
        // Subtle horizontal leather sheen (lighter near margins, deeper toward center spine)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0x2268D391),
                    Color.Transparent,
                    Color(0x38062011),
                    Color.Transparent,
                    Color(0x2268D391),
                ),
                startX = left,
                endX = right,
            ),
            topLeft = Offset(left, top),
            size = Size(coverW, coverH),
            cornerRadius = CornerRadius(cornerR),
        )
        // Crisp dark leather rim & subtle upper inner bevel
        drawRoundRect(
            color = LeatherRim,
            topLeft = Offset(left, top),
            size = Size(coverW, coverH),
            cornerRadius = CornerRadius(cornerR),
            style = Stroke(width = 2.dp.toPx()),
        )
        drawRoundRect(
            color = Color(0x386BE0A0),
            topLeft = Offset(left + 2.dp.toPx(), top + 2.dp.toPx()),
            size = Size(coverW - 4.dp.toPx(), coverH - 4.dp.toPx()),
            cornerRadius = CornerRadius(cornerR - 2.dp.toPx()),
            style = Stroke(width = 1.dp.toPx()),
        )

        // 4. Saddle-stitched inner leather border
        val stitchInset = 7.dp.toPx()
        drawRoundRect(
            color = LeatherStitch.copy(alpha = 0.52f),
            topLeft = Offset(left + stitchInset, top + stitchInset),
            size = Size(coverW - stitchInset * 2f, coverH - stitchInset * 2f),
            cornerRadius = CornerRadius((cornerR - 5.dp.toPx()).coerceAtLeast(4f)),
            style = Stroke(
                width = 1.1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f),
            ),
        )

        // 5. Embossed botanical leafy vines along left & right exposed leather borders
        val marginWidth = (sideMarginPx - coverPadX).coerceAtLeast(18.dp.toPx())
        drawEmbossedLeatherVine(
            bandLeft = left + 5.dp.toPx(),
            bandTop = top + 22.dp.toPx(),
            bandWidth = (marginWidth - 6.dp.toPx()).coerceAtLeast(12.dp.toPx()),
            bandHeight = (coverH - 44.dp.toPx()).coerceAtLeast(40.dp.toPx()),
            mirrorHorizontally = false,
        )
        drawEmbossedLeatherVine(
            bandLeft = right - marginWidth + 1.dp.toPx(),
            bandTop = top + 22.dp.toPx(),
            bandWidth = (marginWidth - 6.dp.toPx()).coerceAtLeast(12.dp.toPx()),
            bandHeight = (coverH - 44.dp.toPx()).coerceAtLeast(40.dp.toPx()),
            mirrorHorizontally = true,
        )

        // 6. Four beveled metallic bronze-pewter corner protectors
        val bracketLen = (minOf(coverW, coverH) * 0.135f).coerceIn(22.dp.toPx(), 40.dp.toPx())
        val bracketThick = (bracketLen * 0.30f).coerceIn(6.5.dp.toPx(), 11.dp.toPx())
        drawMetalCornerBracket(left, top, bracketLen, bracketThick, flipX = false, flipY = false)
        drawMetalCornerBracket(right, top, bracketLen, bracketThick, flipX = true, flipY = false)
        drawMetalCornerBracket(left, bottom, bracketLen, bracketThick, flipX = false, flipY = true)
        drawMetalCornerBracket(right, bottom, bracketLen, bracketThick, flipX = true, flipY = true)

        // 7. Stacked thick parchment paper slices behind the active 2-page spread
        val stackLeft = sideMarginPx - 5.dp.toPx()
        val stackTop = topBottomMarginPx - 1.dp.toPx()
        val stackW = (w - sideMarginPx * 2f + 10.dp.toPx()).coerceAtLeast(1f)
        val stackH = (h - topBottomMarginPx * 2f + 5.dp.toPx()).coerceAtLeast(1f)

        // Soft cast shadow from paper block onto green leather
        drawRoundRect(
            color = Color(0x52062011),
            topLeft = Offset(stackLeft - 2.dp.toPx(), stackTop + 3.dp.toPx()),
            size = Size(stackW + 4.dp.toPx(), stackH + 3.dp.toPx()),
            cornerRadius = CornerRadius(7.dp.toPx()),
        )

        val stackSlices = listOf(
            Pair(0.dp.toPx(), PaperStackEdge1),
            Pair(1.5.dp.toPx(), PaperStackEdge2),
            Pair(3.0.dp.toPx(), PaperStackEdge3),
            Pair(4.2.dp.toPx(), PaperStackEdge4),
        )
        stackSlices.forEachIndexed { idx, (inset, sliceColor) ->
            val yDrop = (3 - idx) * 1.05.dp.toPx()
            drawRoundRect(
                color = sliceColor,
                topLeft = Offset(stackLeft + inset, stackTop + yDrop * 0.35f),
                size = Size((stackW - inset * 2f).coerceAtLeast(1f), (stackH - yDrop * 0.35f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(5.dp.toPx()),
            )
            drawRoundRect(
                color = Color(0x446B5334),
                topLeft = Offset(stackLeft + inset, stackTop + yDrop * 0.35f),
                size = Size((stackW - inset * 2f).coerceAtLeast(1f), (stackH - yDrop * 0.35f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(5.dp.toPx()),
                style = Stroke(width = 0.7.dp.toPx()),
            )
        }
    }
}

private fun DrawScope.drawEmbossedLeatherVine(
    bandLeft: Float,
    bandTop: Float,
    bandWidth: Float,
    bandHeight: Float,
    mirrorHorizontally: Boolean,
) {
    val cx = bandLeft + bandWidth * 0.5f
    val cy = bandTop + bandHeight * 0.5f
    withTransform({
        if (mirrorHorizontally) {
            scale(scaleX = -1f, scaleY = 1f, pivot = Offset(cx, cy))
        }
    }) {
        val stemPath = Path().apply {
            moveTo(bandLeft + bandWidth * 0.52f, bandTop)
            cubicTo(
                bandLeft + bandWidth * 0.16f, bandTop + bandHeight * 0.18f,
                bandLeft + bandWidth * 0.86f, bandTop + bandHeight * 0.36f,
                bandLeft + bandWidth * 0.44f, bandTop + bandHeight * 0.54f,
            )
            cubicTo(
                bandLeft + bandWidth * 0.12f, bandTop + bandHeight * 0.70f,
                bandLeft + bandWidth * 0.82f, bandTop + bandHeight * 0.84f,
                bandLeft + bandWidth * 0.48f, bandTop + bandHeight,
            )
        }

        // Subtle highlight pass + darker deboss pass for authentic embossed leather relief
        val highlightShiftPx = -0.8.dp.toPx()
        withTransform({ translate(left = highlightShiftPx, top = highlightShiftPx) }) {
            drawPath(
                path = stemPath,
                color = LeatherEmbossedLight.copy(alpha = 0.36f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        drawPath(
            path = stemPath,
            color = LeatherEmbossedDark.copy(alpha = 0.65f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        // Paired curling botanical leaves & spiral tendrils along the vine
        val leafNodes = listOf(
            Triple(0.11f, -38f, 1.0f),
            Triple(0.22f, 34f, 0.92f),
            Triple(0.35f, -32f, 0.88f),
            Triple(0.65f, 36f, 0.96f),
            Triple(0.78f, -34f, 1.02f),
            Triple(0.90f, 30f, 0.86f),
        )
        val leafW = (bandWidth * 0.42f).coerceIn(6.dp.toPx(), 13.dp.toPx())
        val leafL = (bandWidth * 0.72f).coerceIn(11.dp.toPx(), 22.dp.toPx())

        leafNodes.forEach { (fracY, angleDeg, scaleFactor) ->
            val lx = bandLeft + bandWidth * (0.48f + sin(fracY * PI * 3.0).toFloat() * 0.14f)
            val ly = bandTop + bandHeight * fracY
            val lw = leafW * scaleFactor
            val ll = leafL * scaleFactor
            val leafPath = Path().apply {
                moveTo(0f, 0f)
                quadraticTo(lw * 0.65f, -ll * 0.45f, 0f, -ll)
                quadraticTo(-lw * 0.65f, -ll * 0.45f, 0f, 0f)
                close()
            }
            withTransform({
                translate(left = lx, top = ly)
                rotate(degrees = angleDeg, pivot = Offset.Zero)
            }) {
                drawPath(leafPath, color = LeatherEmbossedDark.copy(alpha = 0.50f))
                drawPath(
                    leafPath,
                    color = LeatherEmbossedLight.copy(alpha = 0.32f),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
            }
        }
    }
}

private fun DrawScope.drawMetalCornerBracket(
    cornerX: Float,
    cornerY: Float,
    armLen: Float,
    thick: Float,
    flipX: Boolean,
    flipY: Boolean,
) {
    withTransform({
        translate(left = cornerX, top = cornerY)
        scale(
            scaleX = if (flipX) -1f else 1f,
            scaleY = if (flipY) -1f else 1f,
            pivot = Offset.Zero,
        )
    }) {
        val pad = 1.5.dp.toPx()
        val path = Path().apply {
            moveTo(-pad, -pad + armLen)
            lineTo(-pad, 8.dp.toPx())
            quadraticTo(-pad, -pad, 8.dp.toPx(), -pad)
            lineTo(-pad + armLen, -pad)
            lineTo(-pad + armLen - thick * 0.55f, -pad + thick)
            lineTo(-pad + thick + 4.dp.toPx(), -pad + thick)
            quadraticTo(-pad + thick, -pad + thick, -pad + thick, -pad + thick + 4.dp.toPx())
            lineTo(-pad + thick, -pad + armLen - thick * 0.55f)
            close()
        }

        // Shadow beneath corner protector
        val cornerShadowDx = 1.5.dp.toPx()
        val cornerShadowDy = 2.dp.toPx()
        withTransform({ translate(left = cornerShadowDx, top = cornerShadowDy) }) {
            drawPath(path, color = Color(0x4505160B))
        }

        // Beveled bronze-pewter metallic fill
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(MetalLight, MetalMid, MetalDark),
                start = Offset(0f, 0f),
                end = Offset(armLen * 0.85f, armLen * 0.85f),
            ),
        )
        drawPath(
            path = path,
            color = MetalOutline,
            style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round),
        )
        // Specular bevel crease along inner corner
        drawLine(
            color = Color(0x99F3ECE4),
            start = Offset(3.dp.toPx(), 8.dp.toPx()),
            end = Offset(8.dp.toPx(), 3.dp.toPx()),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        // Small bronze corner rivet
        drawCircle(
            color = MetalDark,
            radius = 2.1.dp.toPx(),
            center = Offset(thick * 0.56f, thick * 0.56f),
        )
        drawCircle(
            color = Color(0xB8EDE6DE),
            radius = 1.0.dp.toPx(),
            center = Offset(thick * 0.50f, thick * 0.50f),
        )
    }
}

/**
 * Aged warm parchment page background with spine gutter shading, delicate botanical corner
 * leaf watermarks, and an optional curled bottom-right paper corner.
 */
@Composable
internal fun JournalParchmentPageBackgroundCanvas(
    isLeftPage: Boolean,
    showCornerCurl: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // 1. Warm aged parchment horizontal gradient (bright cream center -> warm sand outer edge -> spine shadow)
        val stops = if (isLeftPage) {
            arrayOf(
                0.00f to JournalParchmentEdge,
                0.14f to JournalParchmentCenter,
                0.80f to JournalParchmentCenter,
                0.93f to Color(0xFFEBD9B3),
                1.00f to JournalParchmentGutter,
            )
        } else {
            arrayOf(
                0.00f to JournalParchmentGutter,
                0.07f to Color(0xFFEBD9B3),
                0.20f to JournalParchmentCenter,
                0.86f to JournalParchmentCenter,
                1.00f to JournalParchmentEdge,
            )
        }
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = stops,
                startX = 0f,
                endX = w,
            ),
        )

        // Subtle warm vertical vignette at top and bottom margins
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0x22C8AC78),
                    0.08f to Color.Transparent,
                    0.92f to Color.Transparent,
                    1.00f to Color(0x28B89962),
                ),
                startY = 0f,
                endY = h,
            ),
        )

        // 2. Delicate pale botanical leaf filigree sprays in outer top & outer bottom corners
        val filigreeColor = Color(0xFFCBB68B).copy(alpha = 0.58f)
        val spraySize = (minOf(w, h) * 0.28f).coerceIn(38.dp.toPx(), 78.dp.toPx())
        if (isLeftPage) {
            drawCornerLeafFiligree(
                originX = 4.dp.toPx(),
                originY = 4.dp.toPx(),
                span = spraySize,
                flipX = false,
                flipY = false,
                color = filigreeColor,
            )
            drawCornerLeafFiligree(
                originX = 4.dp.toPx(),
                originY = h - 4.dp.toPx(),
                span = spraySize,
                flipX = false,
                flipY = true,
                color = filigreeColor,
            )
        } else {
            drawCornerLeafFiligree(
                originX = w - 4.dp.toPx(),
                originY = 4.dp.toPx(),
                span = spraySize,
                flipX = true,
                flipY = false,
                color = filigreeColor,
            )
            drawCornerLeafFiligree(
                originX = w - 4.dp.toPx(),
                originY = h - 4.dp.toPx(),
                span = spraySize,
                flipX = true,
                flipY = true,
                color = filigreeColor,
            )
        }

        // 3. Tactile curled bottom-right page corner inviting kids to turn the page
        if (!isLeftPage && showCornerCurl) {
            val curlSize = (minOf(w, h) * 0.135f).coerceIn(18.dp.toPx(), 34.dp.toPx())
            // Cast shadow underneath the lifted page tip
            val underShadow = Path().apply {
                moveTo(w - curlSize * 1.08f, h)
                lineTo(w, h - curlSize * 1.08f)
                lineTo(w, h)
                close()
            }
            drawPath(
                path = underShadow,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x668C7248), Color(0xCC9C8357)),
                    start = Offset(w - curlSize, h - curlSize),
                    end = Offset(w, h),
                ),
            )
            // Curled underside parchment flap
            val curlFlap = Path().apply {
                moveTo(w - curlSize, h)
                quadraticTo(
                    w - curlSize * 0.72f,
                    h - curlSize * 0.72f,
                    w,
                    h - curlSize,
                )
                quadraticTo(
                    w - curlSize * 0.42f,
                    h - curlSize * 0.46f,
                    w - curlSize * 0.92f,
                    h - curlSize * 0.05f,
                )
                close()
            }
            drawPath(
                path = curlFlap,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFF8E5), Color(0xFFE7D3A6), Color(0xFFCBB182)),
                    start = Offset(w - curlSize * 0.85f, h - curlSize * 0.85f),
                    end = Offset(w - curlSize * 0.25f, h - curlSize * 0.25f),
                ),
            )
            drawPath(
                path = curlFlap,
                color = Color(0x889C8357),
                style = Stroke(width = 0.8.dp.toPx(), join = StrokeJoin.Round),
            )
        }
    }
}

private fun DrawScope.drawCornerLeafFiligree(
    originX: Float,
    originY: Float,
    span: Float,
    flipX: Boolean,
    flipY: Boolean,
    color: Color,
) {
    withTransform({
        translate(left = originX, top = originY)
        scale(
            scaleX = if (flipX) -1f else 1f,
            scaleY = if (flipY) -1f else 1f,
            pivot = Offset.Zero,
        )
    }) {
        // Vertical outer stem curving gently inward
        val verticalBranch = Path().apply {
            moveTo(span * 0.08f, span * 0.06f)
            quadraticTo(span * 0.04f, span * 0.48f, span * 0.16f, span * 0.96f)
        }
        drawPath(
            path = verticalBranch,
            color = color,
            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round),
        )
        // Horizontal outer branch curving softly along the top/bottom edge
        val horizontalBranch = Path().apply {
            moveTo(span * 0.08f, span * 0.08f)
            quadraticTo(span * 0.45f, span * 0.04f, span * 0.88f, span * 0.16f)
        }
        drawPath(
            path = horizontalBranch,
            color = color,
            style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round),
        )

        // Slender delicate leaf pairs along both branches
        val vLeaves = listOf(
            Triple(0.08f, 0.24f, 42f),
            Triple(0.09f, 0.44f, 52f),
            Triple(0.11f, 0.66f, 48f),
            Triple(0.14f, 0.84f, 36f),
        )
        vLeaves.forEach { (fx, fy, angle) ->
            drawSmallFiligreeLeaf(span * fx, span * fy, span * 0.19f, angle, color)
            drawSmallFiligreeLeaf(span * fx, span * fy, span * 0.15f, -angle * 0.65f, color)
        }
        val hLeaves = listOf(
            Triple(0.28f, 0.08f, 128f),
            Triple(0.50f, 0.10f, 134f),
            Triple(0.72f, 0.13f, 124f),
        )
        hLeaves.forEach { (fx, fy, angle) ->
            drawSmallFiligreeLeaf(span * fx, span * fy, span * 0.17f, angle, color)
            drawSmallFiligreeLeaf(span * fx, span * fy, span * 0.13f, angle - 64f, color)
        }
    }
}

private fun DrawScope.drawSmallFiligreeLeaf(
    x: Float,
    y: Float,
    length: Float,
    angleDeg: Float,
    color: Color,
) {
    val width = length * 0.36f
    val leaf = Path().apply {
        moveTo(0f, 0f)
        quadraticTo(width, -length * 0.45f, 0f, -length)
        quadraticTo(-width, -length * 0.45f, 0f, 0f)
        close()
    }
    withTransform({
        translate(left = x, top = y)
        rotate(degrees = angleDeg, pivot = Offset.Zero)
    }) {
        drawPath(leaf, color = color.copy(alpha = color.alpha * 0.72f))
    }
}

/**
 * Center 11-ring metallic twin-wire spiral binding bridging the left and right parchment pages.
 */
@Composable
internal fun JournalSpiralBindingCanvas(
    ringCount: Int = 11,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || ringCount <= 0) return@Canvas

        // Soft vertical center seam line between the two pages
        drawLine(
            color = Color(0x554E3A24),
            start = Offset(w * 0.5f, 0f),
            end = Offset(w * 0.5f, h),
            strokeWidth = 1.6.dp.toPx(),
        )

        val topMargin = h * 0.075f
        val usableH = h * 0.85f
        val stepY = if (ringCount > 1) usableH / (ringCount - 1) else 0f

        val holeLeftX = w * 0.17f
        val holeRightX = w * 0.83f
        val holeR = (w * 0.115f).coerceIn(3.2.dp.toPx(), 5.5.dp.toPx())
        val wireSpacing = (stepY * 0.15f).coerceIn(2.6.dp.toPx(), 4.2.dp.toPx())
        val wireThickness = (w * 0.068f).coerceIn(2.1.dp.toPx(), 3.2.dp.toPx())
        val archLift = (w * 0.085f).coerceIn(2.5.dp.toPx(), 4.5.dp.toPx())

        for (i in 0 until ringCount) {
            val cy = topMargin + i * stepY

            // Punched dark holes on left & right pages with crisp paper rim
            listOf(holeLeftX, holeRightX).forEach { hx ->
                drawCircle(
                    color = Color(0x45A88D63),
                    radius = holeR + 1.dp.toPx(),
                    center = Offset(hx, cy + 0.6.dp.toPx()),
                )
                drawCircle(
                    color = Color(0xFF473726),
                    radius = holeR,
                    center = Offset(hx, cy),
                )
                drawCircle(
                    color = Color(0xFF2B2016),
                    radius = holeR * 0.72f,
                    center = Offset(hx, cy + holeR * 0.12f),
                )
            }

            // Twin parallel metallic wire arches per coil
            listOf(-wireSpacing * 0.5f, wireSpacing * 0.5f).forEach { dy ->
                val y = cy + dy
                val shadowPath = Path().apply {
                    moveTo(holeLeftX, y + 2.2.dp.toPx())
                    quadraticTo(w * 0.5f, y - archLift + 2.8.dp.toPx(), holeRightX, y + 2.2.dp.toPx())
                }
                drawPath(
                    path = shadowPath,
                    color = Color(0x48261B10),
                    style = Stroke(width = wireThickness + 1.dp.toPx(), cap = StrokeCap.Round),
                )

                val wirePath = Path().apply {
                    moveTo(holeLeftX, y)
                    quadraticTo(w * 0.5f, y - archLift, holeRightX, y)
                }
                // Dark steel base outline
                drawPath(
                    path = wirePath,
                    color = Color(0xFF2D2A28),
                    style = Stroke(width = wireThickness + 1.2.dp.toPx(), cap = StrokeCap.Round),
                )
                // Brushed silver-gray metallic core
                drawPath(
                    path = wirePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF5E5A56),
                            Color(0xFFB3AEA7),
                            Color(0xFFE7E2DC),
                            Color(0xFFACA7A0),
                            Color(0xFF5A5652),
                        ),
                        startX = holeLeftX,
                        endX = holeRightX,
                    ),
                    style = Stroke(width = wireThickness, cap = StrokeCap.Round),
                )
                // Specular highlight along top of metallic arch
                val highlightPath = Path().apply {
                    moveTo(holeLeftX + w * 0.14f, y - archLift * 0.35f)
                    quadraticTo(w * 0.5f, y - archLift - 0.6.dp.toPx(), holeRightX - w * 0.14f, y - archLift * 0.35f)
                }
                drawPath(
                    path = highlightPath,
                    color = Color(0xCCFFFFFF),
                    style = Stroke(width = (wireThickness * 0.34f).coerceAtLeast(1f), cap = StrokeCap.Round),
                )
            }
        }
    }
}

/**
 * Diagonal translucent matte Washi Tape strip drawn via Canvas with organic pinked ends.
 */
@Composable
internal fun JournalWashiTapeStrip(
    color: Color,
    rotationDeg: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        rotate(degrees = rotationDeg) {
            val notch = (w * 0.045f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
            val tapePath = Path().apply {
                moveTo(notch, 0f)
                lineTo(w - notch, 0f)
                lineTo(w, h * 0.25f)
                lineTo(w - notch * 0.7f, h * 0.50f)
                lineTo(w, h * 0.78f)
                lineTo(w - notch, h)
                lineTo(notch, h)
                lineTo(0f, h * 0.75f)
                lineTo(notch * 0.7f, h * 0.48f)
                lineTo(0f, h * 0.22f)
                close()
            }
            // Subtle shadow under tape
            val tapeShadowDx = 0.8.dp.toPx()
            val tapeShadowDy = 1.2.dp.toPx()
            withTransform({ translate(left = tapeShadowDx, top = tapeShadowDy) }) {
                drawPath(tapePath, color = Color(0x1F3B2612))
            }
            drawPath(
                path = tapePath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        color.copy(alpha = 0.74f),
                        color.copy(alpha = 0.84f),
                        color.copy(alpha = 0.70f),
                    ),
                ),
            )
            // Soft matte sheen band across the center of the tape
            drawLine(
                color = Color.White.copy(alpha = 0.24f),
                start = Offset(notch * 2f, h * 0.30f),
                end = Offset(w - notch * 2f, h * 0.30f),
                strokeWidth = h * 0.18f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Small illustrated golden nature-shield crest with green sprout leaves and laurel sprigs,
 * matching the bottom-left ornament on the open Field Journal.
 */
@Composable
internal fun JournalNatureCrestBadge(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        // Laurel leaf sprigs hugging bottom-left & bottom-right of shield
        listOf(-1f, 1f).forEach { dir ->
            val sprig = Path().apply {
                moveTo(cx + dir * w * 0.14f, h * 0.86f)
                quadraticTo(cx + dir * w * 0.44f, h * 0.74f, cx + dir * w * 0.43f, h * 0.38f)
            }
            drawPath(
                path = sprig,
                color = Color(0xFF4F8E2E),
                style = Stroke(width = w * 0.045f, cap = StrokeCap.Round),
            )
            listOf(0.46f to 0.74f, 0.46f to 0.58f, 0.40f to 0.43f).forEach { (fx, fy) ->
                val lx = cx + dir * w * fx
                val ly = h * fy
                drawOval(
                    color = Color(0xFF7BC043),
                    topLeft = Offset(lx - w * 0.07f, ly - h * 0.055f),
                    size = Size(w * 0.14f, h * 0.11f),
                )
            }
        }

        // Golden outer shield silhouette
        val shield = Path().apply {
            moveTo(cx, h * 0.10f)
            quadraticTo(cx + w * 0.22f, h * 0.18f, cx + w * 0.34f, h * 0.22f)
            lineTo(cx + w * 0.30f, h * 0.56f)
            quadraticTo(cx + w * 0.25f, h * 0.78f, cx, h * 0.88f)
            quadraticTo(cx - w * 0.25f, h * 0.78f, cx - w * 0.30f, h * 0.56f)
            lineTo(cx - w * 0.34f, h * 0.22f)
            quadraticTo(cx - w * 0.22f, h * 0.18f, cx, h * 0.10f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFE57F), Color(0xFFE6A935)),
                startY = h * 0.10f,
                endY = h * 0.88f,
            ),
        )
        drawPath(
            path = shield,
            color = Color(0xFF8C5B1A),
            style = Stroke(width = w * 0.045f, join = StrokeJoin.Round),
        )

        // Cream inner shield field
        val innerShield = Path().apply {
            moveTo(cx, h * 0.20f)
            lineTo(cx + w * 0.24f, h * 0.28f)
            lineTo(cx + w * 0.21f, h * 0.54f)
            quadraticTo(cx + w * 0.16f, h * 0.70f, cx, h * 0.77f)
            quadraticTo(cx - w * 0.16f, h * 0.70f, cx - w * 0.21f, h * 0.54f)
            lineTo(cx - w * 0.24f, h * 0.28f)
            close()
        }
        drawPath(innerShield, color = Color(0xFFFFF6DC))

        // Sprout stem & twin green leaves inside crest
        drawLine(
            color = Color(0xFF3E7D2B),
            start = Offset(cx, h * 0.66f),
            end = Offset(cx, h * 0.42f),
            strokeWidth = w * 0.042f,
            cap = StrokeCap.Round,
        )
        val leftLeaf = Path().apply {
            moveTo(cx, h * 0.52f)
            quadraticTo(cx - w * 0.18f, h * 0.44f, cx - w * 0.15f, h * 0.32f)
            quadraticTo(cx - w * 0.02f, h * 0.34f, cx, h * 0.52f)
            close()
        }
        val rightLeaf = Path().apply {
            moveTo(cx, h * 0.54f)
            quadraticTo(cx + w * 0.18f, h * 0.45f, cx + w * 0.15f, h * 0.33f)
            quadraticTo(cx + w * 0.02f, h * 0.36f, cx, h * 0.54f)
            close()
        }
        drawPath(leftLeaf, color = Color(0xFF58A636))
        drawPath(rightLeaf, color = Color(0xFF7BC74D))
    }
}

/**
 * Tactile warm-amber rounded-square wooden speaker button (`48dp` minimum touch target)
 * that consumes tap release cleanly without intercepting horizontal swipe-to-flip drags.
 */
@Composable
internal fun JournalWoodenSpeakerButton(
    isActive: Boolean,
    contentDescription: String,
    visualSize: Dp,
    onClick: () -> Unit,
    interactive: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .then(
                if (interactive) {
                    Modifier
                        .pointerInput(contentDescription, true) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                val up = waitForUpOrCancellation()
                                if (up != null && !up.isConsumed) {
                                    up.consume()
                                    onClick()
                                }
                            }
                        }
                        .semantics(mergeDescendants = true) {
                            this.contentDescription = contentDescription
                            this.role = Role.Button
                            onClick {
                                onClick()
                                true
                            }
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        Canvas(modifier = Modifier.size(visualSize)) {
            val w = size.width
            val h = size.height
            val cornerR = w * 0.25f

            // Drop shadow beneath tactile wooden tile
            drawRoundRect(
                color = Color(0x404B2A0C),
                topLeft = Offset(0f, 2.dp.toPx()),
                size = Size(w, h),
                cornerRadius = CornerRadius(cornerR),
            )

            // Warm wooden-parchment or active honey-glow body
            val topColor = if (isActive) Color(0xFFFFD56B) else Color(0xFFFCE3AC)
            val botColor = if (isActive) Color(0xFFEB8A24) else Color(0xFFDAA056)
            val rimColor = if (isActive) Color(0xFF9C4B0C) else Color(0xFF8C5A2B)
            val iconColor = if (isActive) Color(0xFF4A1F05) else Color(0xFF4E2A10)

            drawRoundRect(
                brush = Brush.verticalGradient(colors = listOf(topColor, botColor)),
                topLeft = Offset.Zero,
                size = Size(w, h - 1.5.dp.toPx()),
                cornerRadius = CornerRadius(cornerR),
            )
            // Inner upper bevel shine
            drawRoundRect(
                color = Color.White.copy(alpha = 0.45f),
                topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                size = Size(w - 3.dp.toPx(), (h - 4.5.dp.toPx()).coerceAtLeast(1f)),
                cornerRadius = CornerRadius((cornerR - 1.5.dp.toPx()).coerceAtLeast(2f)),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawRoundRect(
                color = rimColor,
                topLeft = Offset.Zero,
                size = Size(w, h - 1.5.dp.toPx()),
                cornerRadius = CornerRadius(cornerR),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // Crisp speaker cone + sound waves
            val speakerBody = Path().apply {
                moveTo(w * 0.22f, h * 0.39f)
                lineTo(w * 0.36f, h * 0.39f)
                lineTo(w * 0.54f, h * 0.24f)
                lineTo(w * 0.54f, h * 0.72f)
                lineTo(w * 0.36f, h * 0.57f)
                lineTo(w * 0.22f, h * 0.57f)
                close()
            }
            drawPath(speakerBody, color = iconColor)

            // Two curved acoustic wave arcs
            drawArc(
                color = iconColor,
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(w * 0.47f, h * 0.32f),
                size = Size(w * 0.22f, h * 0.32f),
                style = Stroke(width = w * 0.068f, cap = StrokeCap.Round),
            )
            drawArc(
                color = iconColor,
                startAngle = -46f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset(w * 0.52f, h * 0.22f),
                size = Size(w * 0.32f, h * 0.52f),
                style = Stroke(width = w * 0.068f, cap = StrokeCap.Round),
            )
        }
    }
}

/**
 * Illustrated tactile navigation arrow mounted on the left/right green leather margins:
 * - Left (`isNext = false`): warm carved honey-wood arrow (`<`)
 * - Right (`isNext = true`): vibrant leafy-green wood-rimmed arrow (`>`)
 */
@Composable
internal fun JournalWoodenArrowButton(
    isNext: Boolean,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 460f),
        label = "journal_arrow_scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(50.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                alpha = if (enabled) 1f else 0.42f
            }
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
    ) {
        Canvas(modifier = Modifier.size(40.dp)) {
            val w = size.width
            val h = size.height
            withTransform({
                if (isNext) {
                    scale(scaleX = -1f, scaleY = 1f, pivot = Offset(w * 0.5f, h * 0.5f))
                }
            }) {
                // Chunky rounded left-pointing wooden arrow silhouette
                val arrowPath = Path().apply {
                    moveTo(w * 0.08f, h * 0.50f)
                    quadraticTo(w * 0.06f, h * 0.43f, w * 0.14f, h * 0.36f)
                    lineTo(w * 0.52f, h * 0.10f)
                    quadraticTo(w * 0.64f, h * 0.04f, w * 0.66f, h * 0.18f)
                    lineTo(w * 0.66f, h * 0.30f)
                    lineTo(w * 0.84f, h * 0.30f)
                    quadraticTo(w * 0.94f, h * 0.31f, w * 0.94f, h * 0.42f)
                    lineTo(w * 0.94f, h * 0.58f)
                    quadraticTo(w * 0.94f, h * 0.69f, w * 0.84f, h * 0.70f)
                    lineTo(w * 0.66f, h * 0.70f)
                    lineTo(w * 0.66f, h * 0.82f)
                    quadraticTo(w * 0.64f, h * 0.96f, w * 0.52f, h * 0.90f)
                    lineTo(w * 0.14f, h * 0.64f)
                    quadraticTo(w * 0.06f, h * 0.57f, w * 0.08f, h * 0.50f)
                    close()
                }

                // Drop shadow onto leather cover
                val arrowShadowDy = 2.6.dp.toPx()
                withTransform({ translate(left = 0f, top = arrowShadowDy) }) {
                    drawPath(arrowPath, color = Color(0x5A061C0E))
                }

                // Outer thick carved wood border
                drawPath(
                    path = arrowPath,
                    color = if (isNext) Color(0xFF7B4A22) else Color(0xFF6B3A18),
                    style = Stroke(width = 3.2.dp.toPx(), join = StrokeJoin.Round),
                )

                // Vibrant fill (carved warm wood on left, fresh sunlit leaf-green on right)
                val fillColors = if (isNext) {
                    listOf(Color(0xFFA7E358), Color(0xFF72BC34), Color(0xFF4F9321))
                } else {
                    listOf(Color(0xFFEBA55C), Color(0xFFC97B3A), Color(0xFF9F5621))
                }
                drawPath(
                    path = arrowPath,
                    brush = Brush.verticalGradient(colors = fillColors),
                )

                // Subtle tactile bevel highlight along upper edge
                drawLine(
                    color = Color.White.copy(alpha = 0.40f),
                    start = Offset(w * 0.22f, h * 0.42f),
                    end = Offset(w * 0.55f, h * 0.20f),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Subtle carved wood grain / leaf vein line inside body
                val grainColor = if (isNext) Color(0x36326612) else Color(0x365C2D0C)
                drawLine(
                    color = grainColor,
                    start = Offset(w * 0.34f, h * 0.52f),
                    end = Offset(w * 0.80f, h * 0.52f),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

/**
 * Glossy 3D crimson-red circular Close (`X`) button anchored over the top-right metal corner
 * of the open Field Journal, with `48dp` minimum touch target.
 */
@Composable
internal fun JournalRedCloseButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 480f),
        label = "journal_close_scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription },
    ) {
        Canvas(modifier = Modifier.size(40.dp)) {
            if (!size.isSafeCanvasSize()) return@Canvas
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = w * 0.46f

            // Drop shadow
            drawCircle(
                color = Color(0x5C1B0505),
                radius = r + 1.dp.toPx(),
                center = Offset(cx, cy + 2.5.dp.toPx()),
            )
            // Deep dark-crimson outer bezel
            drawCircle(
                color = Color(0xFF7B1515),
                radius = r,
                center = Offset(cx, cy),
            )
            // Glossy red 3D dome
            drawCircle(
                brush = safeRadialGradient(
                    colors = listOf(Color(0xFFFF6E6E), Color(0xFFDE2C2C), Color(0xFFA31A1A)),
                    center = Offset(cx - r * 0.22f, cy - r * 0.28f),
                    radius = safeGradientRadius(r * 1.32f),
                ),
                radius = r * 0.90f,
                center = Offset(cx, cy),
            )
            // Glossy top crescent highlight
            drawOval(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(cx - r * 0.52f, cy - r * 0.72f),
                size = Size(r * 1.04f, r * 0.42f),
            )

            // Chunky crisp white rounded X with slight inner shadow
            val xSpan = r * 0.36f
            val xStroke = r * 0.28f
            drawLine(
                color = Color(0x4A5E0C0C),
                start = Offset(cx - xSpan, cy - xSpan + 1.4.dp.toPx()),
                end = Offset(cx + xSpan, cy + xSpan + 1.4.dp.toPx()),
                strokeWidth = xStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0x4A5E0C0C),
                start = Offset(cx + xSpan, cy - xSpan + 1.4.dp.toPx()),
                end = Offset(cx - xSpan, cy + xSpan + 1.4.dp.toPx()),
                strokeWidth = xStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
                start = Offset(cx - xSpan, cy - xSpan),
                end = Offset(cx + xSpan, cy + xSpan),
                strokeWidth = xStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White,
                start = Offset(cx + xSpan, cy - xSpan),
                end = Offset(cx - xSpan, cy + xSpan),
                strokeWidth = xStroke,
                cap = StrokeCap.Round,
            )
        }
    }
}
