package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.example.model.BarkScarKind
import com.example.model.BarkWoodChipParticle
import com.example.model.TreeBarkScar
import com.example.model.TreeGeometryHelper
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Pure Compose Canvas 2D storybook vector renderer for tree trunk bark scars (`TreeBarkScar`)
 * and flying bark/wood chip particles (`BarkWoodChipParticle`).
 *
 * Designed to be drawn directly inside `KnowledgeTreeCanvas` immediately above the Trunk layer
 * and below the Front Canopy, Mushroom Platforms, and Creatures so scars inherit 100% of
 * camera pan, panorama zoom, trunk bounce, droop, and per-height wind sway.
 */
object TreeBarkDamageRenderer {

    private val OuterGrooveDay = Color(0xFF4A2612)
    private val OuterGrooveNight = Color(0xFF2B1409)
    private val InnerWoodDay = Color(0xFFF2D7A6)
    private val InnerWoodNight = Color(0xFF9C8767)
    private val BarkChipDay = Color(0xFF6B3C20)
    private val BarkChipNight = Color(0xFF3E2212)

    fun DrawScope.drawTreeBarkScarsOnTrunk(
        scars: List<TreeBarkScar>,
        cx: Float,
        groundY: Float,
        trunkHeightPx: Float,
        visibleHeightPx: Float,
        barkHalfWidthPx: Float,
        windPhase: Float,
        trunkWindAmpPx: Float,
        trunkLateralPx: Float,
        droopFactor: Float,
        dayNightProgress: Float,
        visibilityAlpha: Float,
        isTreeDead: Boolean,
        visibleWorldTopPx: Float,
        visibleWorldBottomPx: Float,
    ) {
        if (scars.isEmpty() || isTreeDead || visibilityAlpha <= 0.01f) return
        if (trunkHeightPx <= 8f || barkHalfWidthPx <= 4f) return

        val nightT = dayNightProgress.coerceIn(0f, 1f)
        val grooveColorBase = lerp(OuterGrooveDay, OuterGrooveNight, nightT * 0.72f)
        val coreColorBase = lerp(InnerWoodDay, InnerWoodNight, nightT * 0.65f)

        scars.forEach { scar ->
            val intensity = scar.intensity.coerceIn(0f, 1f)
            val reveal = scar.revealProgress.coerceIn(0f, 1f)
            if (intensity <= 0.02f || reveal <= 0.02f) return@forEach

            val hFromBase = scar.heightFracFromBase.coerceIn(0.08f, 0.42f)
            val bendWeight = hFromBase * hFromBase
            val windDx = sin(windPhase + hFromBase * 2.15f) * trunkWindAmpPx * bendWeight +
                trunkLateralPx * bendWeight
            val droopDy = droopFactor * visibleHeightPx * 0.018f * bendWeight

            // Slight natural taper from root flare (1.06x) toward mid-trunk (0.86x)
            val taperFactor = (1.06f - hFromBase * 0.48f).coerceIn(0.82f, 1.08f)
            val localHalfW = barkHalfWidthPx * taperFactor
            val sideSign = if (scar.side < 0) -1f else 1f

            // Place strictly on the outer flank of the trunk so the center mouth (x = cx) stays untouched
            val seedFrac = ((scar.seed and 0xFF) / 255f) - 0.5f // -0.5f..+0.5f
            val flankFrac = when (scar.kind) {
                BarkScarKind.BEAVER_GNAW -> 0.88f
                BarkScarKind.HORN_GOUGE -> 0.66f + seedFrac * 0.10f
                BarkScarKind.CLAW_SLASH -> 0.64f + seedFrac * 0.12f
            }.coerceIn(0.54f, 0.94f)

            val anchorX = cx + windDx + sideSign * localHalfW * flankFrac
            val anchorY = groundY - trunkHeightPx * hFromBase + droopDy

            if (anchorY + localHalfW * 1.4f < visibleWorldTopPx || anchorY - localHalfW * 1.4f > visibleWorldBottomPx) {
                return@forEach
            }

            val alpha = (intensity.pow(0.75f) * visibilityAlpha).coerceIn(0f, 1f)
            val grooveColor = grooveColorBase.copy(alpha = 0.65f * alpha)
            val coreColor = coreColorBase.copy(alpha = 0.92f * alpha)
            val scaleUnit = (localHalfW * (0.68f + 0.32f * intensity)).coerceIn(8f, 54f)

            when (scar.kind) {
                BarkScarKind.CLAW_SLASH -> drawClawSlashScar(
                    cx = anchorX,
                    cy = anchorY,
                    sideSign = sideSign,
                    scale = scaleUnit,
                    reveal = reveal,
                    seed = scar.seed,
                    grooveColor = grooveColor,
                    coreColor = coreColor,
                )
                BarkScarKind.HORN_GOUGE -> drawHornGougeScar(
                    cx = anchorX,
                    cy = anchorY,
                    sideSign = sideSign,
                    scale = scaleUnit,
                    reveal = reveal,
                    seed = scar.seed,
                    grooveColor = grooveColor,
                    coreColor = coreColor,
                )
                BarkScarKind.BEAVER_GNAW -> drawBeaverGnawScar(
                    cx = anchorX,
                    cy = anchorY,
                    sideSign = sideSign,
                    scale = scaleUnit,
                    reveal = reveal,
                    seed = scar.seed,
                    grooveColor = grooveColor,
                    coreColor = coreColor,
                )
            }
        }
    }

    fun DrawScope.drawBarkWoodChips(
        chips: List<BarkWoodChipParticle>,
        cameraPanY: Float,
        dayNightProgress: Float,
        visibilityAlpha: Float,
        isTreeDead: Boolean,
    ) {
        if (chips.isEmpty() || isTreeDead || visibilityAlpha <= 0.01f) return
        val nightT = dayNightProgress.coerceIn(0f, 1f)
        val innerColor = lerp(InnerWoodDay, InnerWoodNight, nightT * 0.60f)
        val barkColor = lerp(BarkChipDay, BarkChipNight, nightT * 0.65f)
        val outlineColor = lerp(OuterGrooveDay, OuterGrooveNight, nightT * 0.70f)

        chips.forEach { chip ->
            val lifeFrac = (chip.lifeSec / chip.maxLifeSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            val fadeAlpha = (1f - lifeFrac * lifeFrac) * visibilityAlpha
            if (fadeAlpha <= 0.02f) return@forEach

            val px = chip.worldNormX * size.width
            val py = TreeGeometryHelper.worldToScreenNormY(chip.worldNormY, cameraPanY) * size.height
            val halfW = (chip.sizeDp * density * 0.58f).coerceIn(2.0f, 7.5f)
            val halfH = halfW * 0.46f

            val wedge = Path().apply {
                moveTo(-halfW, 0f)
                quadraticTo(-halfW * 0.2f, -halfH * 1.15f, halfW * 0.88f, -halfH * 0.35f)
                quadraticTo(halfW * 1.05f, halfH * 0.25f, halfW * 0.15f, halfH * 1.05f)
                quadraticTo(-halfW * 0.65f, halfH * 0.75f, -halfW, 0f)
                close()
            }

            withTransform({
                translate(left = px, top = py)
                rotate(degrees = chip.rotationDeg, pivot = Offset.Zero)
            }) {
                val fillCol = if (chip.isInnerWood) innerColor else barkColor
                drawPath(path = wedge, color = fillCol.copy(alpha = 0.94f * fadeAlpha), style = Fill)
                drawPath(
                    path = wedge,
                    color = outlineColor.copy(alpha = 0.48f * fadeAlpha),
                    style = Stroke(width = (halfH * 0.38f).coerceIn(0.8f, 1.8f), cap = StrokeCap.Round),
                )
            }
        }
    }

    /**
     * 3 curved parallel tapered slashes (middle longest), angled diagonally inward from the animal's side.
     */
    private fun DrawScope.drawClawSlashScar(
        cx: Float,
        cy: Float,
        sideSign: Float,
        scale: Float,
        reveal: Float,
        seed: Int,
        grooveColor: Color,
        coreColor: Color,
    ) {
        val jitterAngle = (((seed % 11) - 5) * 0.03f)
        val lengths = floatArrayOf(0.76f, 1.04f, 0.72f)
        val spacing = scale * 0.22f
        val inwardDir = -sideSign

        for (i in 0..2) {
            val idxOffset = (i - 1).toFloat()
            val len = scale * lengths[i]
            val perpShiftX = idxOffset * spacing * 0.55f * sideSign
            val perpShiftY = idxOffset * spacing * 0.92f
            val dx = inwardDir * len * (0.42f + jitterAngle)
            val dy = len * 0.58f

            val p0 = Offset(cx + perpShiftX - dx * 0.48f, cy + perpShiftY - dy * 0.48f)
            val p2 = Offset(cx + perpShiftX + dx * 0.52f, cy + perpShiftY + dy * 0.52f)
            val ctrl = Offset(
                (p0.x + p2.x) * 0.5f + sideSign * len * 0.16f,
                (p0.y + p2.y) * 0.5f - len * 0.08f,
            )

            // Slight stagger across the 3 claws during the 0.18s carve-in reveal
            val localReveal = ((reveal - i * 0.08f) / (1f - i * 0.08f).coerceAtLeast(0.2f)).coerceIn(0f, 1f)
            if (localReveal <= 0.03f) continue

            val outerHalfW = (scale * if (i == 1) 0.095f else 0.075f).coerceIn(1.8f, 6.2f)
            drawTwoLayerTaperedSlash(
                p0 = p0,
                ctrl = ctrl,
                p2 = p2,
                outerHalfW = outerHalfW,
                reveal = localReveal,
                grooveColor = grooveColor,
                coreColor = coreColor,
            )
        }
    }

    /**
     * 1–2 bold upward-curving tusk/horn gouges sweeping diagonally upward with force.
     */
    private fun DrawScope.drawHornGougeScar(
        cx: Float,
        cy: Float,
        sideSign: Float,
        scale: Float,
        reveal: Float,
        seed: Int,
        grooveColor: Color,
        coreColor: Color,
    ) {
        val inwardDir = -sideSign
        val len = scale * 1.08f
        // Sweeps from lower-outer edge diagonally UP and slightly inward
        val p0 = Offset(cx + sideSign * len * 0.24f, cy + len * 0.44f)
        val p2 = Offset(cx + inwardDir * len * 0.26f, cy - len * 0.48f)
        val ctrl = Offset(
            (p0.x + p2.x) * 0.5f + sideSign * len * 0.22f,
            (p0.y + p2.y) * 0.5f + len * 0.06f,
        )
        val mainHalfW = (scale * 0.145f).coerceIn(2.6f, 8.8f)
        drawTwoLayerTaperedSlash(
            p0 = p0,
            ctrl = ctrl,
            p2 = p2,
            outerHalfW = mainHalfW,
            reveal = reveal,
            grooveColor = grooveColor,
            coreColor = coreColor,
        )

        // Optional second parallel splinter scratch for natural tusk/horn texture
        if ((seed and 1) == 0) {
            val secReveal = ((reveal - 0.14f) / 0.86f).coerceIn(0f, 1f)
            if (secReveal > 0.04f) {
                val sp0 = Offset(p0.x - sideSign * scale * 0.18f, p0.y + scale * 0.10f)
                val sp2 = Offset(p2.x - sideSign * scale * 0.10f, p2.y + scale * 0.24f)
                val sCtrl = Offset(
                    (sp0.x + sp2.x) * 0.5f + sideSign * scale * 0.14f,
                    (sp0.y + sp2.y) * 0.5f + scale * 0.04f,
                )
                drawTwoLayerTaperedSlash(
                    p0 = sp0,
                    ctrl = sCtrl,
                    p2 = sp2,
                    outerHalfW = (mainHalfW * 0.58f).coerceAtLeast(1.6f),
                    reveal = secReveal,
                    grooveColor = grooveColor,
                    coreColor = coreColor,
                )
            }
        }
    }

    /**
     * Soft scalloped oval bark-peel patch hugging the outer trunk edge, revealing creamy inner wood.
     */
    private fun DrawScope.drawBeaverGnawScar(
        cx: Float,
        cy: Float,
        sideSign: Float,
        scale: Float,
        reveal: Float,
        seed: Int,
        grooveColor: Color,
        coreColor: Color,
    ) {
        val grow = (0.35f + 0.65f * reveal).coerceIn(0.35f, 1f)
        val rx = (scale * 0.36f * grow).coerceIn(4.5f, 22f)
        val ry = (scale * 0.62f * grow).coerceIn(7.5f, 34f)
        // Shift slightly inward from the outer bark edge so the notch bites cleanly into the trunk flank
        val patchCx = cx - sideSign * rx * 0.24f

        val outerPath = buildScallopedOvalPath(
            cx = patchCx,
            cy = cy,
            rx = rx,
            ry = ry,
            lobes = 10,
            serrationAmp = 0.11f,
            seed = seed,
        )
        drawPath(path = outerPath, color = grooveColor, style = Fill)

        // Inner exposed cream heartwood (~55% thinner border -> ~76% inner radius)
        val innerPath = buildScallopedOvalPath(
            cx = patchCx - sideSign * rx * 0.06f,
            cy = cy,
            rx = rx * 0.72f,
            ry = ry * 0.78f,
            lobes = 8,
            serrationAmp = 0.07f,
            seed = seed + 3,
        )
        drawPath(path = innerPath, color = coreColor, style = Fill)

        // 2 delicate curved tooth-groove accents inside the exposed wood
        val toothStroke = (rx * 0.11f).coerceIn(1.0f, 2.4f)
        val toothColor = grooveColor.copy(alpha = grooveColor.alpha * 0.55f)
        for (k in -1..1 step 2) {
            val ty = cy + k * ry * 0.26f
            val toothPath = Path().apply {
                moveTo(patchCx - rx * 0.34f, ty - ry * 0.06f)
                quadraticTo(patchCx, ty + ry * 0.09f, patchCx + rx * 0.32f, ty - ry * 0.05f)
            }
            drawPath(
                path = toothPath,
                color = toothColor,
                style = Stroke(width = toothStroke, cap = StrokeCap.Round),
            )
        }
    }

    private fun DrawScope.drawTwoLayerTaperedSlash(
        p0: Offset,
        ctrl: Offset,
        p2: Offset,
        outerHalfW: Float,
        reveal: Float,
        grooveColor: Color,
        coreColor: Color,
    ) {
        val outerPath = buildTaperedCurvedRibbonPath(
            p0 = p0,
            ctrl = ctrl,
            p2 = p2,
            maxHalfWidth = outerHalfW,
            revealProgress = reveal,
        )
        drawPath(path = outerPath, color = grooveColor, style = Fill)

        // Inner bright heartwood core (~55% thinner -> 0.45x of outer width)
        val innerPath = buildTaperedCurvedRibbonPath(
            p0 = p0,
            ctrl = ctrl,
            p2 = p2,
            maxHalfWidth = (outerHalfW * 0.45f).coerceAtLeast(0.9f),
            revealProgress = reveal,
        )
        drawPath(path = innerPath, color = coreColor, style = Fill)
    }

    /**
     * Builds a smooth quadratic Bezier ribbon with razor-tapered tips at both ends and progressive
     * carving reveal (`revealProgress` in `0f..1f`) via exact de Casteljau subdivision.
     */
    private fun buildTaperedCurvedRibbonPath(
        p0: Offset,
        ctrl: Offset,
        p2: Offset,
        maxHalfWidth: Float,
        revealProgress: Float,
    ): Path {
        val tEnd = revealProgress.coerceIn(0.05f, 1f)
        // Exact quadratic Bezier sub-curve on [0, tEnd]
        val subCtrl = Offset(
            p0.x + (ctrl.x - p0.x) * tEnd,
            p0.y + (ctrl.y - p0.y) * tEnd,
        )
        val subP2 = evalQuad(p0, ctrl, p2, tEnd)

        val steps = 8
        val leftPts = ArrayList<Offset>(steps + 1)
        val rightPts = ArrayList<Offset>(steps + 1)

        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val pt = evalQuad(p0, subCtrl, subP2, t)
            val tanX = 2f * (1f - t) * (subCtrl.x - p0.x) + 2f * t * (subP2.x - subCtrl.x)
            val tanY = 2f * (1f - t) * (subCtrl.y - p0.y) + 2f * t * (subP2.y - subCtrl.y)
            val len = hypot(tanX, tanY).coerceAtLeast(0.001f)
            val nx = -tanY / len
            val ny = tanX / len
            // Tapered profile: 0 at both endpoints, plump organic waist in the center
            val widthFactor = sin(t * PI).toFloat().coerceAtLeast(0f).pow(0.76f)
            val hw = maxHalfWidth * widthFactor
            leftPts += Offset(pt.x + nx * hw, pt.y + ny * hw)
            rightPts += Offset(pt.x - nx * hw, pt.y - ny * hw)
        }

        return Path().apply {
            moveTo(leftPts.first().x, leftPts.first().y)
            for (i in 1 until leftPts.size) {
                lineTo(leftPts[i].x, leftPts[i].y)
            }
            for (i in rightPts.lastIndex downTo 0) {
                lineTo(rightPts[i].x, rightPts[i].y)
            }
            close()
        }
    }

    private fun buildScallopedOvalPath(
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        lobes: Int,
        serrationAmp: Float,
        seed: Int,
    ): Path {
        val count = lobes * 2
        val phaseOffset = (seed % 17) * 0.37f
        val pts = Array(count) { i ->
            val angle = (i.toFloat() / count.toFloat()) * (2f * PI.toFloat())
            val wave = sin(angle * lobes + phaseOffset) * serrationAmp
            val rScale = 1f + wave
            Offset(
                cx + cos(angle) * rx * rScale,
                cy + sin(angle) * ry * rScale,
            )
        }
        return Path().apply {
            val firstMid = Offset((pts.last().x + pts[0].x) * 0.5f, (pts.last().y + pts[0].y) * 0.5f)
            moveTo(firstMid.x, firstMid.y)
            for (i in pts.indices) {
                val curr = pts[i]
                val next = pts[(i + 1) % pts.size]
                val mid = Offset((curr.x + next.x) * 0.5f, (curr.y + next.y) * 0.5f)
                quadraticTo(curr.x, curr.y, mid.x, mid.y)
            }
            close()
        }
    }

    private fun evalQuad(p0: Offset, ctrl: Offset, p2: Offset, t: Float): Offset {
        val u = 1f - t
        return Offset(
            u * u * p0.x + 2f * u * t * ctrl.x + t * t * p2.x,
            u * u * p0.y + 2f * u * t * ctrl.y + t * t * p2.y,
        )
    }
}
