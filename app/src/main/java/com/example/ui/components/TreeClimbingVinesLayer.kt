package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.CanopyClusterPlacement
import com.example.model.ModularTreeCanopyConfig
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.safeCoerceIn
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure Compose Canvas renderer (V2-A) for the Lv 8–16 climbing, draped 2-end swag (`Dây Võng 2 Đầu`),
 * and single-end hanging (`Dây Rủ 1 Đầu`) double-helix vines inside `KnowledgeTreeCanvas`.
 *
 * Strict visual & architectural guarantees:
 * - 100% touch-through & zero per-frame `Path` allocations via reusable [VineDrawScratch].
 * - Locked 5-layer tree ordering inside `KnowledgeTreeCanvas`:
 *     Layer 1 (Back Canopy) -> Layer 2 (Back-Wrap Vines, `0.76x` dimmed) ->
 *     Layer 3 (Bare Trunk) -> Layer 4 (Front-Wrap + Swag + Hanging Vines with bark contact shadow) ->
 *     Layer 5 (Front Canopy — naturally swallows all upper trunk tips, swag ends, and hanging roots).
 * - Root sprouts from meadow soil outside the flared root edge (`vineRootSide < 0` left, `> 0` right),
 *   wraps seamlessly around `leftBarkX(y) - margin` and `rightBarkX(y) + margin` in alternating
 *   Front/Back cubic arcs, passes behind the trunk across `treeMouthYNorm`, and tucks deep into Layer 5.
 */
object TreeClimbingVinesRenderer {

    private val StrandBLight = Color(0xFF9AD94B)
    private val StrandADeep = Color(0xFF5DAE2F)
    private val SoftContour = Color(0xFF35661D)
    private val StrandBHighlight = Color(0xFFC9F286)
    private val BarkContactShadow = Color(0xFF1F3312)
    private val TendrilGreen = Color(0xFF79C63D)

    private val FlowerCreamYellow = Color(0xFFFFF3B0)
    private val FlowerCreamGlow = Color(0xFFFFE588)
    private val FlowerPeachPink = Color(0xFFFFD6E0)
    private val FlowerPeachGlow = Color(0xFFFFBACB)
    private val FlowerPollenCore = Color(0xFFF3C65F)

    /** Reusable scratch buffers remembered once per `KnowledgeTreeCanvas` for allocation-free 60fps drawing. */
    class VineDrawScratch {
        val leafPath = Path()
        val tendrilPath = Path()
        val petalPath = Path()
        val curvePoints = ArrayList<VinePoint>(40)
        val normals = ArrayList<Offset>(40)
        val tangents = ArrayList<Offset>(40)
        val trunkArcs = ArrayList<TrunkWrapArc>(6)
    }

    data class VinePoint(
        val pos: Offset,
        val t: Float,
    )

    data class TrunkWrapArc(
        val p0: Offset,
        val p1: Offset,
        val p2: Offset,
        val p3: Offset,
        val isFront: Boolean,
        val tStart: Float,
        val tEnd: Float,
        val seed: Int,
        val castBarkShadow: Boolean,
    )

    private data class VinePalette(
        val strandA: Color,
        val strandB: Color,
        val contour: Color,
        val highlight: Color,
        val barkShadow: Color,
        val tendril: Color,
        val flowerCream: Color,
        val flowerCreamGlow: Color,
        val flowerPeach: Color,
        val flowerPeachGlow: Color,
        val flowerCore: Color,
    )

    /**
     * LAYER 2: Back-wrapping arcs of the 3D trunk climbing vine, drawn immediately behind
     * `tree_trunk_lv8..16` with `0.76x` depth dimming so the woody trunk genuinely occludes them.
     */
    fun DrawScope.drawBackTrunkVines(
        scratch: VineDrawScratch,
        growthSpec: TreeGeometryHelper.TreeVineGrowthSpec,
        anchorLayout: ModularTreeCanopyConfig.CanopyVineAnchorLayout,
        stage: TreeStage,
        treeLevel: Int,
        vineRootSide: Int,
        cx: Float,
        groundY: Float,
        trunkTopY: Float,
        trunkH: Float,
        trunkWidthScale: Float,
        visibleHeightPx: Float,
        barkHalfWidthPx: Float,
        cameraPanY: Float,
        windPhase: Float,
        windStrength: Float,
        trunkWindAmpPx: Float,
        trunkLateralPx: Float,
        droopFactor: Float,
        health01: Float,
        dayNightProgress: Float,
        weatherProgress: Float,
        visibilityAlpha: Float,
        visibleWorldTopPx: Float,
        visibleWorldBottomPx: Float,
    ) {
        if (!growthSpec.isActive || visibilityAlpha <= 0.02f) return
        val palette = resolvePalette(
            depthBrightness = 0.76f,
            health01 = health01,
            dayNightProgress = dayNightProgress,
            weatherProgress = weatherProgress,
            alpha = visibilityAlpha,
        )
        buildTrunkWrapArcs(
            out = scratch.trunkArcs,
            anchorLayout = anchorLayout,
            stage = stage,
            treeLevel = treeLevel,
            vineRootSide = vineRootSide,
            cx = cx,
            groundY = groundY,
            trunkTopY = trunkTopY,
            trunkH = trunkH,
            trunkWidthScale = trunkWidthScale,
            visibleHeightPx = visibleHeightPx,
            barkHalfWidthPx = barkHalfWidthPx,
            cameraPanY = cameraPanY,
            windPhase = windPhase,
            trunkWindAmpPx = trunkWindAmpPx,
            trunkLateralPx = trunkLateralPx,
            droopFactor = droopFactor,
        )
        renderTrunkWrapPass(
            scratch = scratch,
            drawFrontSide = false,
            growthSpec = growthSpec,
            palette = palette,
            barkHalfWidthPx = barkHalfWidthPx,
            windPhase = windPhase,
            windStrength = windStrength,
            shakeIntensity = 0f,
            visibleWorldTopPx = visibleWorldTopPx,
            visibleWorldBottomPx = visibleWorldBottomPx,
        )
    }

    /**
     * LAYER 4: Front-wrapping trunk arcs (with soft bark contact shadow) + Draped 2-End Swag Vines
     * (`Dây Võng 2 Đầu`) + Single-End Hanging Vines (`Dây Rủ 1 Đầu`), drawn strictly ABOVE the bare
     * trunk (Layer 3) and strictly BELOW Front Canopy clusters (Layer 5).
     */
    fun DrawScope.drawFrontTrunkAndCanopyVines(
        scratch: VineDrawScratch,
        growthSpec: TreeGeometryHelper.TreeVineGrowthSpec,
        anchorLayout: ModularTreeCanopyConfig.CanopyVineAnchorLayout,
        stage: TreeStage,
        treeLevel: Int,
        cameraZoom: Float,
        vineRootSide: Int,
        cx: Float,
        groundY: Float,
        trunkTopY: Float,
        trunkH: Float,
        trunkWidthScale: Float,
        visibleHeightPx: Float,
        barkHalfWidthPx: Float,
        cameraPanY: Float,
        windPhase: Float,
        windStrength: Float,
        windDirection: Float,
        trunkWindAmpPx: Float,
        trunkLateralPx: Float,
        windLeanPx: Float,
        activeShakeSignal: Float,
        vinePendulumSwing: Float,
        droopFactor: Float,
        health01: Float,
        dayNightProgress: Float,
        weatherProgress: Float,
        visibilityAlpha: Float,
        visibleWorldTopPx: Float,
        visibleWorldBottomPx: Float,
    ) {
        if (!growthSpec.isActive || visibilityAlpha <= 0.02f) return
        val palette = resolvePalette(
            depthBrightness = 1.0f,
            health01 = health01,
            dayNightProgress = dayNightProgress,
            weatherProgress = weatherProgress,
            alpha = visibilityAlpha,
        )

        // 1) Front half-wraps on woody trunk (arc geometry already built in scratch.trunkArcs by Back pass,
        //    rebuilt defensively here in case only Front pass was invoked)
        if (scratch.trunkArcs.isEmpty()) {
            buildTrunkWrapArcs(
                out = scratch.trunkArcs,
                anchorLayout = anchorLayout,
                stage = stage,
                treeLevel = treeLevel,
                vineRootSide = vineRootSide,
                cx = cx,
                groundY = groundY,
                trunkTopY = trunkTopY,
                trunkH = trunkH,
                trunkWidthScale = trunkWidthScale,
                visibleHeightPx = visibleHeightPx,
                barkHalfWidthPx = barkHalfWidthPx,
                cameraPanY = cameraPanY,
                windPhase = windPhase,
                trunkWindAmpPx = trunkWindAmpPx,
                trunkLateralPx = trunkLateralPx,
                droopFactor = droopFactor,
            )
        }
        renderTrunkWrapPass(
            scratch = scratch,
            drawFrontSide = true,
            growthSpec = growthSpec,
            palette = palette,
            barkHalfWidthPx = barkHalfWidthPx,
            windPhase = windPhase,
            windStrength = windStrength,
            shakeIntensity = activeShakeSignal,
            visibleWorldTopPx = visibleWorldTopPx,
            visibleWorldBottomPx = visibleWorldBottomPx,
        )

        val mouthScreenY = size.height * TreeGeometryHelper.worldToScreenNormY(
            worldNormY = TreeGeometryHelper.treeMouthYNorm(stage, treeLevel),
            cameraPanY = cameraPanY,
        )

        // 2) Draped 2-End Swag Vines (Catenary U-curves with BOTH endpoints tucked deep inside Layer 5 clusters)
        if (growthSpec.swagVineCount > 0 && growthSpec.swagGrowthProgress > 0.02f) {
            drawDrapedSwagVines(
                scratch = scratch,
                growthSpec = growthSpec,
                anchorLayout = anchorLayout,
                cx = cx,
                trunkTopY = trunkTopY,
                trunkH = trunkH,
                trunkWidthScale = trunkWidthScale,
                visibleHeightPx = visibleHeightPx,
                mouthScreenY = mouthScreenY,
                windPhase = windPhase,
                windStrength = windStrength,
                windDirection = windDirection,
                trunkWindAmpPx = trunkWindAmpPx,
                trunkLateralPx = trunkLateralPx,
                windLeanPx = windLeanPx,
                activeShakeSignal = activeShakeSignal,
                vinePendulumSwing = vinePendulumSwing,
                droopFactor = droopFactor,
                palette = palette,
                visibleWorldTopPx = visibleWorldTopPx,
                visibleWorldBottomPx = visibleWorldBottomPx,
            )
        }

        // 3) Single-End Hanging Vines (Lv 11–16, vineGrowthProgress >= 0.65f, roots hidden inside Layer 5 clusters)
        if (growthSpec.hangingVineCount > 0 && growthSpec.hangingLengthProgress > 0.02f) {
            drawHangingCanopyVines(
                scratch = scratch,
                growthSpec = growthSpec,
                anchorLayout = anchorLayout,
                treeLevel = treeLevel,
                cameraZoom = cameraZoom,
                cx = cx,
                trunkTopY = trunkTopY,
                trunkH = trunkH,
                trunkWidthScale = trunkWidthScale,
                visibleHeightPx = visibleHeightPx,
                windPhase = windPhase,
                windStrength = windStrength,
                windDirection = windDirection,
                trunkWindAmpPx = trunkWindAmpPx,
                trunkLateralPx = trunkLateralPx,
                windLeanPx = windLeanPx,
                activeShakeSignal = activeShakeSignal,
                vinePendulumSwing = vinePendulumSwing,
                droopFactor = droopFactor,
                palette = palette,
                visibleWorldTopPx = visibleWorldTopPx,
                visibleWorldBottomPx = visibleWorldBottomPx,
            )
        }
    }

    /**
     * Constructs 6 contiguous cubic Bezier arcs that start in the soil OUTSIDE the root flare,
     * hug `leftBarkX(y) - margin` and `rightBarkX(y) + margin` seamlessly across alternating
     * Front (Layer 4) and Back (Layer 2) half-wraps, loop strictly behind the trunk at `treeMouthYNorm`,
     * and terminate deep inside the Layer 5 `trunkTipCluster`.
     */
    private fun DrawScope.buildTrunkWrapArcs(
        out: ArrayList<TrunkWrapArc>,
        anchorLayout: ModularTreeCanopyConfig.CanopyVineAnchorLayout,
        stage: TreeStage,
        treeLevel: Int,
        vineRootSide: Int,
        cx: Float,
        groundY: Float,
        trunkTopY: Float,
        trunkH: Float,
        trunkWidthScale: Float,
        visibleHeightPx: Float,
        barkHalfWidthPx: Float,
        cameraPanY: Float,
        windPhase: Float,
        trunkWindAmpPx: Float,
        trunkLateralPx: Float,
        droopFactor: Float,
    ) {
        out.clear()
        val safeTrunkH = trunkH.coerceAtLeast(40f)
        val wrapMargin = (2.4f * density).coerceIn(2.0f * density, 3.2f * density)
        val rootSoilGap = (7.2f * density).coerceIn(5.2f * density, 11.5f * density)

        fun trunkCenterXAt(hFrac: Float): Float {
            val h = hFrac.coerceIn(0f, 1f)
            val bend = h * h
            return cx + sin(windPhase + h * 2.15f) * trunkWindAmpPx * bend + trunkLateralPx * bend
        }

        fun trunkYAt(hFrac: Float): Float {
            val h = hFrac.coerceIn(0f, 1f)
            val bend = h * h
            return groundY - safeTrunkH * h + droopFactor * visibleHeightPx * 0.018f * bend
        }

        fun barkHalfWAt(hFrac: Float): Float =
            (barkHalfWidthPx * TreeGeometryHelper.trunkVineWidthTaperFactor(treeLevel, hFrac))
                .coerceAtLeast(7f)

        fun outerBarkEdge(sideSign: Float, hFrac: Float): Offset {
            val centerX = trunkCenterXAt(hFrac)
            val halfW = barkHalfWAt(hFrac)
            val x = if (sideSign < 0f) centerX - halfW - wrapMargin else centerX + halfW + wrapMargin
            return Offset(x, trunkYAt(hFrac))
        }

        val rootSign = if (vineRootSide >= 0) 1f else -1f
        val oppSign = -rootSign

        // Exact Tree Mouth elevation in trunkH units
        val mouthScreenY = size.height * TreeGeometryHelper.worldToScreenNormY(
            worldNormY = TreeGeometryHelper.treeMouthYNorm(stage, treeLevel),
            cameraPanY = cameraPanY,
        )
        val mouthH = ((groundY - mouthScreenY) / safeTrunkH).coerceIn(0.18f, 0.36f)

        // Exact Layer 5 central front canopy cluster target so the top tip hides completely under foliage
        val tipCluster = anchorLayout.trunkTipCluster
        val tipCenter = resolveClusterAnchor(
            cluster = tipCluster,
            cx = cx,
            trunkTopY = trunkTopY,
            trunkH = safeTrunkH,
            trunkWidthScale = trunkWidthScale,
            visibleHeightPx = visibleHeightPx,
            windPhase = windPhase,
            trunkWindAmpPx = trunkWindAmpPx,
            trunkLateralPx = trunkLateralPx,
            droopFactor = droopFactor,
        )
        val tipH = (1f - tipCluster.offsetYFrac).coerceIn(0.68f, 0.88f)

        // Waypoints strictly avoiding Tree Mouth on Front arcs:
        // Front Arc 1 ends below mouth (`h1`), Back Arc 2 loops behind trunk across mouth up to `h2`.
        val h0 = (mouthH - 0.125f).coerceIn(0.075f, 0.145f)
        val h1 = (mouthH - 0.055f).coerceIn(h0 + 0.045f, mouthH - 0.042f)
        val h2 = (mouthH + 0.125f).coerceIn(0.32f, 0.43f)
        val h3 = (h2 + (tipH - h2) * 0.42f).coerceIn(h2 + 0.085f, tipH - 0.14f)
        val h4 = (h3 + (tipH - h3) * 0.52f).coerceIn(h3 + 0.065f, tipH - 0.06f)

        // Arc 0 (FRONT): Sprouts from meadow soil OUTSIDE the root flare & hugs the outside root contour up to w0
        val groundHalfW = barkHalfWAt(0f)
        val groundCenterX = trunkCenterXAt(0f)
        val rootStart = Offset(
            x = if (rootSign < 0f) groundCenterX - groundHalfW - rootSoilGap else groundCenterX + groundHalfW + rootSoilGap,
            y = groundY + 1.5f * density,
        )
        val w0 = outerBarkEdge(rootSign, h0)
        val rootMidOuterX = if (rootSign < 0f) {
            minOf(rootStart.x, w0.x) - 1.5f * density
        } else {
            maxOf(rootStart.x, w0.x) + 1.5f * density
        }
        out.add(
            TrunkWrapArc(
                p0 = rootStart,
                p1 = Offset(rootStart.x + rootSign * (1.2f * density), rootStart.y - (rootStart.y - w0.y) * 0.42f),
                p2 = Offset(rootMidOuterX, w0.y + (rootStart.y - w0.y) * 0.34f),
                p3 = w0,
                isFront = true,
                tStart = 0.00f,
                tEnd = 0.13f,
                seed = 101,
                castBarkShadow = false,
            ),
        )

        // Arc 1 (FRONT, BELOW Tree Mouth): Wraps smoothly across lower front bark from w0 -> w1
        val w1 = outerBarkEdge(oppSign, h1)
        val belly1 = barkHalfWAt((h0 + h1) * 0.5f) * 0.16f
        out.add(
            TrunkWrapArc(
                p0 = w0,
                p1 = Offset(w0.x - rootSign * (barkHalfWAt(h0) * 0.55f), w0.y + belly1 * 0.55f - (w0.y - w1.y) * 0.15f),
                p2 = Offset(w1.x - oppSign * (barkHalfWAt(h1) * 0.55f), w1.y + belly1 - (w0.y - w1.y) * 0.08f),
                p3 = w1,
                isFront = true,
                tStart = 0.13f,
                tEnd = 0.31f,
                seed = 137,
                castBarkShadow = true,
            ),
        )

        // Arc 2 (BACK, BEHIND Tree Mouth): Loops cleanly behind woody trunk from w1 -> w2
        val w2 = outerBarkEdge(rootSign, h2)
        val backLift2 = barkHalfWAt((h1 + h2) * 0.5f) * 0.13f
        out.add(
            TrunkWrapArc(
                p0 = w1,
                p1 = Offset(w1.x - oppSign * (barkHalfWAt(h1) * 0.52f), w1.y - backLift2 - (w1.y - w2.y) * 0.25f),
                p2 = Offset(w2.x - rootSign * (barkHalfWAt(h2) * 0.52f), w2.y - backLift2 * 0.65f + (w1.y - w2.y) * 0.20f),
                p3 = w2,
                isFront = false,
                tStart = 0.31f,
                tEnd = 0.54f,
                seed = 179,
                castBarkShadow = false,
            ),
        )

        // Arc 3 (FRONT, ABOVE Tree Mouth): Wraps across upper trunk front from w2 -> w3
        val w3 = outerBarkEdge(oppSign, h3)
        val belly3 = barkHalfWAt((h2 + h3) * 0.5f) * 0.15f
        out.add(
            TrunkWrapArc(
                p0 = w2,
                p1 = Offset(w2.x - rootSign * (barkHalfWAt(h2) * 0.58f), w2.y + belly3 * 0.50f - (w2.y - w3.y) * 0.16f),
                p2 = Offset(w3.x - oppSign * (barkHalfWAt(h3) * 0.58f), w3.y + belly3 * 0.85f + (w2.y - w3.y) * 0.12f),
                p3 = w3,
                isFront = true,
                tStart = 0.54f,
                tEnd = 0.73f,
                seed = 223,
                castBarkShadow = true,
            ),
        )

        // Arc 4 (BACK, Upper Branch Fork): Loops behind upper trunk from w3 -> w4
        val w4 = outerBarkEdge(rootSign, h4)
        val backLift4 = barkHalfWAt((h3 + h4) * 0.5f) * 0.12f
        out.add(
            TrunkWrapArc(
                p0 = w3,
                p1 = Offset(w3.x - oppSign * (barkHalfWAt(h3) * 0.50f), w3.y - backLift4 - (w3.y - w4.y) * 0.24f),
                p2 = Offset(w4.x - rootSign * (barkHalfWAt(h4) * 0.50f), w4.y - backLift4 * 0.60f + (w3.y - w4.y) * 0.18f),
                p3 = w4,
                isFront = false,
                tStart = 0.73f,
                tEnd = 0.87f,
                seed = 269,
                castBarkShadow = false,
            ),
        )

        // Arc 5 (FRONT, Canopy Tuck-In): Climbs from w4 straight into the opaque center of Layer 5 front canopy
        val tipSweepX = (w4.x + tipCenter.x) * 0.5f
        out.add(
            TrunkWrapArc(
                p0 = w4,
                p1 = Offset(w4.x - rootSign * (barkHalfWAt(h4) * 0.35f), w4.y - (w4.y - tipCenter.y) * 0.36f),
                p2 = Offset(tipSweepX, tipCenter.y + (w4.y - tipCenter.y) * 0.28f),
                p3 = tipCenter,
                isFront = true,
                tStart = 0.87f,
                tEnd = 1.00f,
                seed = 313,
                castBarkShadow = true,
            ),
        )
    }

    private fun DrawScope.renderTrunkWrapPass(
        scratch: VineDrawScratch,
        drawFrontSide: Boolean,
        growthSpec: TreeGeometryHelper.TreeVineGrowthSpec,
        palette: VinePalette,
        barkHalfWidthPx: Float,
        windPhase: Float,
        windStrength: Float,
        shakeIntensity: Float,
        visibleWorldTopPx: Float,
        visibleWorldBottomPx: Float,
    ) {
        val reach = growthSpec.trunkClimbFraction.coerceIn(0f, 1f)
        if (reach <= 0.005f) return

        val baseStrokePx = (barkHalfWidthPx * (0.064f + 0.020f * growthSpec.levelMaturity))
            .safeCoerceIn(2.1f * density, 5.0f * density)
        val braidAmpPx = baseStrokePx * 0.62f

        for (i in 0 until scratch.trunkArcs.size) {
            val arc = scratch.trunkArcs[i]
            if (arc.isFront != drawFrontSide) continue
            if (reach <= arc.tStart) continue

            val span = (arc.tEnd - arc.tStart).coerceAtLeast(0.01f)
            val localProgress = ((reach - arc.tStart) / span).coerceIn(0f, 1f)
            if (localProgress <= 0.02f) continue

            val minY = minOf(arc.p0.y, arc.p1.y, arc.p2.y, arc.p3.y)
            val maxY = maxOf(arc.p0.y, arc.p1.y, arc.p2.y, arc.p3.y)
            if (maxY < visibleWorldTopPx - 56f || minY > visibleWorldBottomPx + 56f) continue

            samplePartialCubicBezier(
                out = scratch.curvePoints,
                p0 = arc.p0,
                p1 = arc.p1,
                p2 = arc.p2,
                p3 = arc.p3,
                uEnd = localProgress,
                globalTStart = arc.tStart,
                globalTEnd = arc.tStart + span * localProgress,
                segments = 16,
            )

            drawDoubleHelixPath(
                scratch = scratch,
                baseThicknessPx = baseStrokePx,
                braidAmplitudePx = braidAmpPx,
                braidCyclesPerUnitT = 7.6f,
                braidPhaseOffset = 0.5f,
                tipTaperEnd = if (reach < 0.99f) reach else 1.15f,
                palette = palette,
                castBarkShadow = drawFrontSide && arc.castBarkShadow,
                drawLeaves = true,
                drawTendrils = drawFrontSide,
                drawFlowers = drawFrontSide && growthSpec.flowerBloomFactor > 0.02f,
                growthSpec = growthSpec,
                seedBase = arc.seed,
                windPhase = windPhase,
                windStrength = windStrength,
                shakeIntensity = shakeIntensity,
                isHangingOrSwag = false,
            )
        }
    }

    /**
     * Renders `2–3` Draped 2-End Swag Vines (`Dây Võng 2 Đầu`) anchored deep inside two distinct
     * Layer 5 front canopy clusters. The middle control points sag gently in a catenary U-curve
     * and sway out-of-phase with wind and tree shakes while keeping the Tree Mouth & Spider clear.
     */
    private fun DrawScope.drawDrapedSwagVines(
        scratch: VineDrawScratch,
        growthSpec: TreeGeometryHelper.TreeVineGrowthSpec,
        anchorLayout: ModularTreeCanopyConfig.CanopyVineAnchorLayout,
        cx: Float,
        trunkTopY: Float,
        trunkH: Float,
        trunkWidthScale: Float,
        visibleHeightPx: Float,
        mouthScreenY: Float,
        windPhase: Float,
        windStrength: Float,
        windDirection: Float,
        trunkWindAmpPx: Float,
        trunkLateralPx: Float,
        windLeanPx: Float,
        activeShakeSignal: Float,
        vinePendulumSwing: Float,
        droopFactor: Float,
        palette: VinePalette,
        visibleWorldTopPx: Float,
        visibleWorldBottomPx: Float,
    ) {
        val count = growthSpec.swagVineCount.coerceAtMost(anchorLayout.swagPairs.size)
        if (count <= 0) return

        val gustFactor = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val windMult = 1f + gustFactor * 1.65f
        val maxSafeSagY = mouthScreenY - size.height * 0.095f
        val strokePx = (trunkH * (0.0050f + 0.0012f * growthSpec.levelMaturity))
            .safeCoerceIn(1.9f * density, 4.2f * density)

        for (idx in 0 until count) {
            val pair = anchorLayout.swagPairs[idx]
            val stagger = idx * 0.22f
            val localGrowth = ((growthSpec.swagGrowthProgress - stagger) / (1f - stagger).coerceAtLeast(0.28f))
                .coerceIn(0f, 1f)
            if (localGrowth <= 0.04f) continue

            val startPos = resolveClusterAnchor(
                cluster = pair.startCluster,
                cx = cx,
                trunkTopY = trunkTopY,
                trunkH = trunkH,
                trunkWidthScale = trunkWidthScale,
                visibleHeightPx = visibleHeightPx,
                windPhase = windPhase,
                trunkWindAmpPx = trunkWindAmpPx,
                trunkLateralPx = trunkLateralPx,
                droopFactor = droopFactor,
            )
            val endPos = resolveClusterAnchor(
                cluster = pair.endCluster,
                cx = cx,
                trunkTopY = trunkTopY,
                trunkH = trunkH,
                trunkWidthScale = trunkWidthScale,
                visibleHeightPx = visibleHeightPx,
                windPhase = windPhase,
                trunkWindAmpPx = trunkWindAmpPx,
                trunkLateralPx = trunkLateralPx,
                droopFactor = droopFactor,
            )

            val rawSagDepthPx = trunkH * pair.sagOverTrunkH * (0.55f + 0.45f * localGrowth)
            val baseLowerY = maxOf(startPos.y, endPos.y)
            val safeSagDepthPx = (minOf(baseLowerY + rawSagDepthPx, maxSafeSagY) - baseLowerY)
                .coerceAtLeast(trunkH * 0.045f)

            val minY = minOf(startPos.y, endPos.y)
            val maxY = baseLowerY + safeSagDepthPx
            if (maxY < visibleWorldTopPx - 60f || minY > visibleWorldBottomPx + 60f) continue

            // Gentle out-of-phase catenary breeze sway on the hanging belly (endpoints stay pinned in Layer 5)
            val swayAmpPx = (safeSagDepthPx * 0.14f).safeCoerceIn(3.5f * density, 16f * density) * windMult
            val swayX = sin(windPhase * pair.windSpeed + pair.phase) * swayAmpPx +
                windDirection * gustFactor * (safeSagDepthPx * 0.14f) +
                windLeanPx * 0.25f +
                (vinePendulumSwing * 0.55f + activeShakeSignal * 0.35f) * (0.80f + 0.25f * sin(pair.phase * 1.9f))
            val swayY = sin(windPhase * pair.windSpeed * 2f + pair.phase * 1.3f) * (swayAmpPx * 0.22f)

            val dx = endPos.x - startPos.x
            val cp1 = Offset(
                x = startPos.x + dx * 0.28f + swayX * 0.88f,
                y = startPos.y + safeSagDepthPx * 1.18f + swayY,
            )
            val cp2 = Offset(
                x = startPos.x + dx * 0.72f + swayX,
                y = endPos.y + safeSagDepthPx * 1.18f - swayY * 0.5f,
            )

            samplePartialCubicBezier(
                out = scratch.curvePoints,
                p0 = startPos,
                p1 = cp1,
                p2 = cp2,
                p3 = endPos,
                uEnd = localGrowth,
                globalTStart = 0f,
                globalTEnd = localGrowth,
                segments = 24,
            )

            drawDoubleHelixPath(
                scratch = scratch,
                baseThicknessPx = strokePx,
                braidAmplitudePx = strokePx * 0.58f,
                braidCyclesPerUnitT = 4.5f,
                braidPhaseOffset = pair.phase,
                tipTaperEnd = 1.35f, // Uniform sturdy thickness from cluster-to-cluster
                palette = palette,
                castBarkShadow = false,
                drawLeaves = true,
                drawTendrils = true,
                drawFlowers = growthSpec.flowerBloomFactor > 0.02f,
                growthSpec = growthSpec,
                seedBase = 521 + idx * 67,
                windPhase = windPhase,
                windStrength = windStrength,
                shakeIntensity = activeShakeSignal + vinePendulumSwing * 0.22f,
                isHangingOrSwag = true,
            )
        }
    }

    /**
     * Renders `2–3` Single-End Hanging Vines (`Dây Rủ 1 Đầu`) on Lv 11–16 (`vineGrowthProgress >= 0.65f`),
     * rooted deeply inside outer Layer 5 clusters and explicitly clearing `TransitionSpider`.
     */
    private fun DrawScope.drawHangingCanopyVines(
        scratch: VineDrawScratch,
        growthSpec: TreeGeometryHelper.TreeVineGrowthSpec,
        anchorLayout: ModularTreeCanopyConfig.CanopyVineAnchorLayout,
        treeLevel: Int,
        cameraZoom: Float,
        cx: Float,
        trunkTopY: Float,
        trunkH: Float,
        trunkWidthScale: Float,
        visibleHeightPx: Float,
        windPhase: Float,
        windStrength: Float,
        windDirection: Float,
        trunkWindAmpPx: Float,
        trunkLateralPx: Float,
        windLeanPx: Float,
        activeShakeSignal: Float,
        vinePendulumSwing: Float,
        droopFactor: Float,
        palette: VinePalette,
        visibleWorldTopPx: Float,
        visibleWorldBottomPx: Float,
    ) {
        val count = growthSpec.hangingVineCount.coerceAtMost(anchorLayout.hangingAnchors.size)
        if (count <= 0) return

        val aspect = size.width / size.height.coerceAtLeast(1f)
        val spiderNormX = TreeGeometryHelper.transitionSpiderScreenNormX(
            level = treeLevel,
            viewportWidthOverHeight = aspect,
            cameraZoom = cameraZoom,
        )
        val spiderClearMinXPx = size.width * (spiderNormX + 0.068f).coerceAtMost(0.84f)
        val gustFactor = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val windMult = 1f + gustFactor * 1.85f
        val strokePx = (trunkH * (0.0048f + 0.0012f * growthSpec.levelMaturity))
            .safeCoerceIn(1.9f * density, 4.1f * density)

        for (idx in 0 until count) {
            val spec = anchorLayout.hangingAnchors[idx]
            val stagger = idx * 0.18f
            val localLenProgress = ((growthSpec.hangingLengthProgress - stagger) / (1f - stagger).coerceAtLeast(0.32f))
                .coerceIn(0f, 1f)
            if (localLenProgress <= 0.04f) continue

            val clusterAnchor = resolveClusterAnchor(
                cluster = spec.cluster,
                cx = cx,
                trunkTopY = trunkTopY,
                trunkH = trunkH,
                trunkWidthScale = trunkWidthScale,
                visibleHeightPx = visibleHeightPx,
                windPhase = windPhase,
                trunkWindAmpPx = trunkWindAmpPx,
                trunkLateralPx = trunkLateralPx,
                droopFactor = droopFactor,
            )

            // Keep top root inside the outer front cluster while strictly clearing TransitionSpider on right side
            val clusterRightMax = clusterAnchor.x + trunkH * spec.cluster.widthFrac * 0.24f * trunkWidthScale
            val anchorX = if (spec.isRightSide) {
                maxOf(clusterAnchor.x, spiderClearMinXPx).coerceAtMost(clusterRightMax)
            } else {
                clusterAnchor.x
            }
            val anchorY = clusterAnchor.y
            val vineLengthPx = trunkH * spec.lengthOverTrunkH * localLenProgress

            if (anchorY + vineLengthPx + 50f < visibleWorldTopPx || anchorY - 40f > visibleWorldBottomPx) {
                continue
            }

            val baseSwayAmpPx = (vineLengthPx * 0.095f).safeCoerceIn(5.5f * density, 26f * density) * windMult
            val swayPrimary = sin(windPhase * spec.windSpeed + spec.phase) * baseSwayAmpPx
            val swayHarmonic = sin(windPhase * spec.windSpeed * 2f + spec.phase * 1.35f) * (baseSwayAmpPx * 0.24f)
            val directionalPush = windDirection * gustFactor * (vineLengthPx * 0.14f) + windLeanPx * 0.42f
            val shakeSwingPx = (vinePendulumSwing * 1.45f + activeShakeSignal * 0.72f) *
                (0.85f + 0.28f * sin(spec.phase * 1.7f)) *
                (vineLengthPx / (trunkH * 0.28f).coerceAtLeast(1f)).coerceIn(0.75f, 1.35f)

            val totalTipSwayX = swayPrimary + swayHarmonic + directionalPush + shakeSwingPx
            val naturalCurvePx = spec.curveDir * (vineLengthPx * 0.065f)
            val swingLiftY = (kotlin.math.abs(totalTipSwayX) * 0.12f).coerceAtMost(vineLengthPx * 0.12f)

            val p0 = Offset(anchorX, anchorY)
            val p1 = Offset(anchorX + naturalCurvePx * 0.60f + totalTipSwayX * 0.24f, anchorY + vineLengthPx * 0.34f)
            val p2 = Offset(anchorX - naturalCurvePx * 0.45f + totalTipSwayX * 0.68f, anchorY + vineLengthPx * 0.70f - swingLiftY * 0.35f)
            val p3 = Offset(anchorX + naturalCurvePx * 0.30f + totalTipSwayX, anchorY + vineLengthPx - swingLiftY)

            samplePartialCubicBezier(
                out = scratch.curvePoints,
                p0 = p0,
                p1 = p1,
                p2 = p2,
                p3 = p3,
                uEnd = 1f,
                globalTStart = 0f,
                globalTEnd = 1f,
                segments = 22,
            )

            drawDoubleHelixPath(
                scratch = scratch,
                baseThicknessPx = strokePx,
                braidAmplitudePx = strokePx * 0.58f,
                braidCyclesPerUnitT = 4.0f,
                braidPhaseOffset = spec.phase,
                tipTaperEnd = 1f,
                palette = palette,
                castBarkShadow = false,
                drawLeaves = true,
                drawTendrils = true,
                drawFlowers = growthSpec.flowerBloomFactor > 0.02f,
                growthSpec = growthSpec,
                seedBase = 733 + idx * 59,
                windPhase = windPhase,
                windStrength = windStrength,
                shakeIntensity = activeShakeSignal + vinePendulumSwing * 0.25f,
                isHangingOrSwag = true,
            )
        }
    }

    /**
     * Core double-helix braid renderer using reusable scratch buffers (`#5DAE2F` Strand A &
     * `#9AD94B` Strand B, soft `#35661D` contour, alternating over-under draw order every half-twist).
     */
    private fun DrawScope.drawDoubleHelixPath(
        scratch: VineDrawScratch,
        baseThicknessPx: Float,
        braidAmplitudePx: Float,
        braidCyclesPerUnitT: Float,
        braidPhaseOffset: Float,
        tipTaperEnd: Float,
        palette: VinePalette,
        castBarkShadow: Boolean,
        drawLeaves: Boolean,
        drawTendrils: Boolean,
        drawFlowers: Boolean,
        growthSpec: TreeGeometryHelper.TreeVineGrowthSpec,
        seedBase: Int,
        windPhase: Float,
        windStrength: Float,
        shakeIntensity: Float,
        isHangingOrSwag: Boolean,
    ) {
        val points = scratch.curvePoints
        if (points.size < 2) return
        val twoPi = (2.0 * PI).toFloat()
        val gustFactor = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)

        val normals = scratch.normals
        val tangents = scratch.tangents
        normals.clear()
        tangents.clear()
        for (i in 0 until points.size) {
            val prev = points[(i - 1).coerceAtLeast(0)].pos
            val next = points[(i + 1).coerceAtMost(points.lastIndex)].pos
            val dx = next.x - prev.x
            val dy = next.y - prev.y
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(0.001f)
            val tx = dx / len
            val ty = dy / len
            tangents.add(Offset(tx, ty))
            normals.add(Offset(-ty, tx))
        }

        // Optional Pass 0: Soft contact shadow cast onto the woody trunk bark (Layer 4 Front-Wrap arcs)
        if (castBarkShadow) {
            val shadowDx = 1.9f * density
            val shadowDy = 2.4f * density
            val shadowWidth = (baseThicknessPx * 1.95f).coerceAtLeast(3.2f)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i].pos
                val p1 = points[i + 1].pos
                drawLine(
                    color = palette.barkShadow,
                    start = Offset(p0.x + shadowDx, p0.y + shadowDy),
                    end = Offset(p1.x + shadowDx, p1.y + shadowDy),
                    strokeWidth = shadowWidth,
                    cap = StrokeCap.Round,
                )
            }
        }

        // Pass 1: Braided double-helix stems with alternating strand layering every half-twist
        for (i in 0 until points.lastIndex) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val n0 = normals[i]
            val n1 = normals[i + 1]

            val taper0 = computeTipTaper(p0.t, tipTaperEnd)
            val taper1 = computeTipTaper(p1.t, tipTaperEnd)
            val taperMid = (taper0 + taper1) * 0.5f

            val phi0 = braidPhaseOffset + p0.t * braidCyclesPerUnitT * twoPi
            val phi1 = braidPhaseOffset + p1.t * braidCyclesPerUnitT * twoPi
            val phiMid = (phi0 + phi1) * 0.5f

            val off0 = sin(phi0) * braidAmplitudePx * taper0
            val off1 = sin(phi1) * braidAmplitudePx * taper1

            val aStart = Offset(p0.pos.x + n0.x * off0, p0.pos.y + n0.y * off0)
            val aEnd = Offset(p1.pos.x + n1.x * off1, p1.pos.y + n1.y * off1)
            val bStart = Offset(p0.pos.x - n0.x * off0, p0.pos.y - n0.y * off0)
            val bEnd = Offset(p1.pos.x - n1.x * off1, p1.pos.y - n1.y * off1)

            val strokeA = (baseThicknessPx * taperMid).coerceAtLeast(1.1f)
            val strokeB = (baseThicknessPx * 0.93f * taperMid).coerceAtLeast(1.0f)

            // Flip draw order right at cos(phiMid) == 0 (max strand separation) for artifact-free over/under weaving
            if (cos(phiMid) >= 0f) {
                drawStrandBSegment(bStart, bEnd, strokeB, palette)
                drawStrandASegment(aStart, aEnd, strokeA, palette)
            } else {
                drawStrandASegment(aStart, aEnd, strokeA, palette)
                drawStrandBSegment(bStart, bEnd, strokeB, palette)
            }
        }

        // Pass 2: Deterministic tendrils, alternating 2-tone teardrop leaves, and dainty pastel blossoms
        val leafStep = when {
            growthSpec.leafDensityScale >= 0.96f -> 2
            growthSpec.leafDensityScale >= 0.68f -> 3
            else -> 4
        }
        val baseLeafLenPx = (baseThicknessPx * 3.05f * growthSpec.leafSizeScale)
            .safeCoerceIn(5.2f * density, 14.8f * density)

        for (i in 1 until points.lastIndex) {
            val pt = points[i]
            val tang = tangents[i]
            val tangentAngle = atan2(tang.y.toDouble(), tang.x.toDouble()).toFloat()
            val seed = hashUnit(seedBase + i * 17)
            val taper = computeTipTaper(pt.t, tipTaperEnd)

            // Delicate coiled spiral tendrils
            if (drawTendrils && (i % 7 == 3) && taper > 0.35f) {
                val side = if (((seedBase + i) and 1) == 0) 1f else -1f
                val tendrilAngle = tangentAngle + side * (0.85f + seed * 0.35f)
                val tendrilRadius = (baseThicknessPx * (1.75f + seed * 1.0f)).safeCoerceIn(3.4f * density, 9.5f * density)
                val flutter = sin(windPhase * 1.7f + seed * twoPi) * (0.09f + gustFactor * 0.14f)
                drawSpiralTendril(
                    path = scratch.tendrilPath,
                    origin = pt.pos,
                    baseAngleRad = tendrilAngle + flutter,
                    maxRadiusPx = tendrilRadius * taper,
                    curlDirection = side,
                    color = palette.tendril,
                    strokeWidthPx = (baseThicknessPx * 0.33f).coerceIn(1.0f, 1.9f * density),
                )
            }

            // Alternating 2-tone lime teardrop leaves
            if (drawLeaves && (i % leafStep == 0 || (isHangingOrSwag && growthSpec.growthProgress > 0.62f && i % 2 == 1))) {
                val pairMode = isHangingOrSwag && growthSpec.growthProgress >= 0.62f && (i % 4 == 0)
                val sidesToDraw = if (pairMode) 2 else 1
                for (k in 0 until sidesToDraw) {
                    val side = if (k == 1) {
                        if (((seedBase + i) and 1) == 0) -1f else 1f
                    } else {
                        if (((seedBase + i) and 1) == 0) 1f else -1f
                    }
                    val subSeed = hashUnit(seedBase + i * 31 + k * 13)
                    val useLightTone = ((seedBase + i + k) and 1) == 0
                    val leafLen = baseLeafLenPx * (0.76f + subSeed * 0.40f) * (0.58f + 0.42f * taper)
                    val leafWid = leafLen * (0.52f + subSeed * 0.10f)

                    val flutterRad = sin(windPhase * (1.55f + subSeed * 0.9f) + subSeed * twoPi) *
                        (0.10f + gustFactor * 0.18f) + (shakeIntensity * 0.015f).coerceIn(-0.26f, 0.26f)
                    val baseAngle = if (isHangingOrSwag) {
                        // Swag & hanging leaves lean gracefully downward like drooping foliage
                        val downTarget = (PI.toFloat() * 0.5f) + side * (0.42f + subSeed * 0.32f)
                        downTarget + flutterRad
                    } else {
                        tangentAngle + side * (0.68f + subSeed * 0.36f) + flutterRad
                    }
                    val finalAngle = if (growthSpec.leafDroopRad > 0.001f) {
                        val downDiff = ((PI.toFloat() * 0.5f) - baseAngle)
                        baseAngle + downDiff.coerceIn(-1.2f, 1.2f) * growthSpec.leafDroopRad
                    } else {
                        baseAngle
                    }

                    drawTeardropLeaf(
                        path = scratch.leafPath,
                        origin = pt.pos,
                        angleRad = finalAngle,
                        lengthPx = leafLen,
                        widthPx = leafWid,
                        fillColor = if (useLightTone) palette.strandB else palette.strandA,
                        edgeColor = palette.contour,
                        veinColor = palette.highlight,
                    )
                }
            }

            // Tiny pastel 4–5 petal blossoms when growth >= 0.65 & (health >= 0.75 or raining)
            if (drawFlowers && taper > 0.38f && (i % 7 == 2)) {
                val fSeed = hashUnit(seedBase + i * 53)
                if (fSeed > 0.34f) {
                    val side = if (((seedBase + i) and 1) == 0) 1f else -1f
                    val offsetDist = baseThicknessPx * (1.30f + fSeed * 0.65f)
                    val normal = normals[i]
                    val flowerCenter = Offset(
                        pt.pos.x + normal.x * side * offsetDist,
                        pt.pos.y + normal.y * side * offsetDist,
                    )
                    val petalCount = if (((seedBase + i) and 2) == 0) 5 else 4
                    val isCream = ((seedBase + i) % 3) != 0
                    val flowerRadius = (baseThicknessPx * (1.38f + fSeed * 0.52f) * growthSpec.flowerBloomFactor)
                        .safeCoerceIn(3.0f * density, 8.6f * density)
                    val rotDeg = (fSeed * 72f) + sin(windPhase * 1.4f + fSeed * twoPi) * (5f + gustFactor * 8f)
                    drawPastelVineFlower(
                        petalPath = scratch.petalPath,
                        center = flowerCenter,
                        radiusPx = flowerRadius,
                        petalCount = petalCount,
                        rotationDeg = rotDeg,
                        petalColor = if (isCream) palette.flowerCream else palette.flowerPeach,
                        innerGlowColor = if (isCream) palette.flowerCreamGlow else palette.flowerPeachGlow,
                        coreColor = palette.flowerCore,
                    )
                }
            }
        }
    }

    private fun resolveClusterAnchor(
        cluster: CanopyClusterPlacement,
        cx: Float,
        trunkTopY: Float,
        trunkH: Float,
        trunkWidthScale: Float,
        visibleHeightPx: Float,
        windPhase: Float,
        trunkWindAmpPx: Float,
        trunkLateralPx: Float,
        droopFactor: Float,
    ): Offset {
        val hFromBase = (1f - cluster.offsetYFrac).coerceIn(0.45f, 1.05f)
        val bendWeight = (hFromBase * hFromBase).coerceAtMost(1.1f)
        val branchFollowDx = sin(windPhase + hFromBase * 2.15f) * trunkWindAmpPx * bendWeight +
            trunkLateralPx * bendWeight
        val droopDy = droopFactor * visibleHeightPx * 0.028f * bendWeight
        return Offset(
            x = cx + trunkH * cluster.offsetXFrac * trunkWidthScale + branchFollowDx,
            y = trunkTopY + trunkH * cluster.offsetYFrac + droopDy,
        )
    }

    private fun DrawScope.drawStrandASegment(
        start: Offset,
        end: Offset,
        strokeWidthPx: Float,
        palette: VinePalette,
    ) {
        drawLine(
            color = palette.contour,
            start = start,
            end = end,
            strokeWidth = strokeWidthPx * 1.34f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = palette.strandA,
            start = start,
            end = end,
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round,
        )
    }

    private fun DrawScope.drawStrandBSegment(
        start: Offset,
        end: Offset,
        strokeWidthPx: Float,
        palette: VinePalette,
    ) {
        drawLine(
            color = palette.contour.copy(alpha = palette.contour.alpha * 0.78f),
            start = start,
            end = end,
            strokeWidth = strokeWidthPx * 1.28f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = palette.strandB,
            start = start,
            end = end,
            strokeWidth = strokeWidthPx,
            cap = StrokeCap.Round,
        )
        val hlShift = (strokeWidthPx * 0.15f).coerceIn(0.4f, 1.1f)
        drawLine(
            color = palette.highlight,
            start = Offset(start.x - hlShift, start.y - hlShift),
            end = Offset(end.x - hlShift, end.y - hlShift),
            strokeWidth = (strokeWidthPx * 0.34f).coerceAtLeast(0.75f),
            cap = StrokeCap.Round,
        )
    }

    private fun DrawScope.drawTeardropLeaf(
        path: Path,
        origin: Offset,
        angleRad: Float,
        lengthPx: Float,
        widthPx: Float,
        fillColor: Color,
        edgeColor: Color,
        veinColor: Color,
    ) {
        val deg = (angleRad * 180.0 / PI).toFloat()
        val halfW = widthPx * 0.5f
        path.reset()
        path.moveTo(0f, 0f)
        path.cubicTo(
            lengthPx * 0.24f, -halfW * 1.15f,
            lengthPx * 0.72f, -halfW * 0.72f,
            lengthPx, 0f,
        )
        path.cubicTo(
            lengthPx * 0.72f, halfW * 0.72f,
            lengthPx * 0.24f, halfW * 1.15f,
            0f, 0f,
        )
        path.close()

        withTransform({
            translate(left = origin.x, top = origin.y)
            rotate(degrees = deg, pivot = Offset.Zero)
        }) {
            drawPath(path = path, color = fillColor, style = Fill)
            drawPath(
                path = path,
                color = edgeColor.copy(alpha = edgeColor.alpha * 0.65f),
                style = Stroke(width = (lengthPx * 0.072f).coerceIn(0.7f, 1.35f), join = StrokeJoin.Round),
            )
            drawLine(
                color = veinColor.copy(alpha = veinColor.alpha * 0.75f),
                start = Offset(lengthPx * 0.14f, 0f),
                end = Offset(lengthPx * 0.72f, 0f),
                strokeWidth = (lengthPx * 0.062f).coerceIn(0.6f, 1.15f),
                cap = StrokeCap.Round,
            )
        }
    }

    private fun DrawScope.drawSpiralTendril(
        path: Path,
        origin: Offset,
        baseAngleRad: Float,
        maxRadiusPx: Float,
        curlDirection: Float,
        color: Color,
        strokeWidthPx: Float,
    ) {
        path.reset()
        val steps = 9
        val totalSweep = (1.50 * PI).toFloat() * curlDirection
        val stemLen = maxRadiusPx * 0.56f
        val spiralCenterX = origin.x + cos(baseAngleRad) * stemLen
        val spiralCenterY = origin.y + sin(baseAngleRad) * stemLen
        path.moveTo(origin.x, origin.y)
        for (i in 1..steps) {
            val t = i.toFloat() / steps.toFloat()
            val angle = baseAngleRad + PI.toFloat() + t * totalSweep
            val r = maxRadiusPx * (0.56f - 0.42f * t)
            path.lineTo(spiralCenterX + cos(angle) * r, spiralCenterY + sin(angle) * r)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    private fun DrawScope.drawPastelVineFlower(
        petalPath: Path,
        center: Offset,
        radiusPx: Float,
        petalCount: Int,
        rotationDeg: Float,
        petalColor: Color,
        innerGlowColor: Color,
        coreColor: Color,
    ) {
        if (radiusPx <= 1.2f) return
        val stepDeg = 360f / petalCount.coerceAtLeast(4)
        val petalLen = radiusPx
        val petalHalfW = radiusPx * 0.44f

        petalPath.reset()
        petalPath.moveTo(0f, 0f)
        petalPath.cubicTo(
            petalLen * 0.28f, -petalHalfW,
            petalLen * 0.88f, -petalHalfW * 0.92f,
            petalLen, 0f,
        )
        petalPath.cubicTo(
            petalLen * 0.88f, petalHalfW * 0.92f,
            petalLen * 0.28f, petalHalfW,
            0f, 0f,
        )
        petalPath.close()

        withTransform({
            translate(left = center.x, top = center.y)
            rotate(degrees = rotationDeg, pivot = Offset.Zero)
        }) {
            for (p in 0 until petalCount) {
                withTransform({
                    rotate(degrees = p * stepDeg, pivot = Offset.Zero)
                }) {
                    drawPath(path = petalPath, color = petalColor, style = Fill)
                }
            }
            drawCircle(
                color = innerGlowColor.copy(alpha = innerGlowColor.alpha * 0.72f),
                radius = radiusPx * 0.36f,
                center = Offset.Zero,
            )
            drawCircle(
                color = coreColor,
                radius = radiusPx * 0.21f,
                center = Offset.Zero,
            )
        }
    }

    /**
     * Evaluates a cubic Bezier curve over `[0, uEnd]` directly into reusable [out] list with zero allocations.
     */
    private fun samplePartialCubicBezier(
        out: ArrayList<VinePoint>,
        p0: Offset,
        p1: Offset,
        p2: Offset,
        p3: Offset,
        uEnd: Float,
        globalTStart: Float,
        globalTEnd: Float,
        segments: Int,
    ) {
        out.clear()
        val clampedEnd = uEnd.coerceIn(0.02f, 1f)
        val count = (segments * clampedEnd).toInt().coerceIn(5, segments)
        for (i in 0..count) {
            val frac = i.toFloat() / count.toFloat()
            val u = frac * clampedEnd
            val inv = 1f - u
            val inv2 = inv * inv
            val u2 = u * u
            val x = inv2 * inv * p0.x + 3f * inv2 * u * p1.x + 3f * inv * u2 * p2.x + u2 * u * p3.x
            val y = inv2 * inv * p0.y + 3f * inv2 * u * p1.y + 3f * inv * u2 * p2.y + u2 * u * p3.y
            val globalT = globalTStart + (globalTEnd - globalTStart) * frac
            out.add(VinePoint(pos = Offset(x, y), t = globalT))
        }
    }

    private fun computeTipTaper(t: Float, endT: Float): Float {
        val norm = (t / endT.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        return (1.0f - norm * 0.44f).coerceIn(0.48f, 1.0f)
    }

    private fun hashUnit(seed: Int): Float {
        var x = seed * 747796405 + 289133645
        x = ((x ushr ((x ushr 28) + 4)) xor x) * 277803737
        x = (x ushr 22) xor x
        return ((x and 0x7FFFFFFF) % 10000) / 10000f
    }

    private fun resolvePalette(
        depthBrightness: Float,
        health01: Float,
        dayNightProgress: Float,
        weatherProgress: Float,
        alpha: Float,
    ): VinePalette {
        val nightDim = if (dayNightProgress > 0.35f) {
            1f - (dayNightProgress - 0.35f) * 0.35f
        } else {
            1f
        }
        val rainMood = weatherProgress.coerceIn(0f, 1f)
        val hp = health01.coerceIn(0f, 1f)
        val wiltT = if (hp < 0.50f) ((0.50f - hp) / 0.50f).coerceIn(0f, 1f) else 0f

        val rMul = depthBrightness * nightDim * (1f - 0.09f * rainMood) * (1f + 0.14f * wiltT)
        val gMul = depthBrightness * nightDim * (1f - 0.03f * rainMood) * (1f - 0.14f * wiltT)
        val bMul = depthBrightness * nightDim * (1f + 0.04f * rainMood) * (1f - 0.20f * wiltT)

        fun tint(c: Color, extraAlpha: Float = 1f): Color = Color(
            red = (c.red * rMul).coerceIn(0f, 1f),
            green = (c.green * gMul).coerceIn(0f, 1f),
            blue = (c.blue * bMul).coerceIn(0f, 1f),
            alpha = (c.alpha * alpha * extraAlpha).coerceIn(0f, 1f),
        )

        val flowerBrightness = depthBrightness * nightDim * (1f - 0.06f * rainMood)
        fun tintFlower(c: Color, extraAlpha: Float = 1f): Color = Color(
            red = (c.red * flowerBrightness).coerceIn(0f, 1f),
            green = (c.green * flowerBrightness).coerceIn(0f, 1f),
            blue = (c.blue * flowerBrightness * (1f + 0.03f * rainMood)).coerceIn(0f, 1f),
            alpha = (c.alpha * alpha * extraAlpha).coerceIn(0f, 1f),
        )

        return VinePalette(
            strandA = tint(StrandADeep),
            strandB = tint(StrandBLight),
            contour = tint(SoftContour, extraAlpha = 0.48f),
            highlight = tint(StrandBHighlight, extraAlpha = 0.52f),
            barkShadow = BarkContactShadow.copy(alpha = (0.24f * alpha * nightDim).coerceIn(0f, 0.28f)),
            tendril = tint(TendrilGreen, extraAlpha = 0.90f),
            flowerCream = tintFlower(FlowerCreamYellow, extraAlpha = 0.96f),
            flowerCreamGlow = tintFlower(FlowerCreamGlow, extraAlpha = 0.85f),
            flowerPeach = tintFlower(FlowerPeachPink, extraAlpha = 0.96f),
            flowerPeachGlow = tintFlower(FlowerPeachGlow, extraAlpha = 0.85f),
            flowerCore = tintFlower(FlowerPollenCore, extraAlpha = 0.95f),
        )
    }
}
