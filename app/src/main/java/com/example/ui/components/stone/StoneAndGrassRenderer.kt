package com.example.ui.components.stone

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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.stone.CameraTransition
import com.example.model.stone.NUMBER_PATHS
import com.example.model.stone.NormalizedPoint
import com.example.model.stone.SnailTraceEngine
import com.example.ui.components.isFinitePoint
import com.example.ui.components.isSafeCanvasSize
import com.example.ui.components.safeGradientRadius
import com.example.ui.components.safeRadialGradient
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Module: StoneAndGrassRenderer
 *
 * 100% procedural 2D Canvas renderer for the natural faceted garden boulder integrated directly
 * into the Knowledge Tree main meadow (Levels 1–7) and its top-down snail tracing overlay:
 * - Asymmetric polygonal garden rock silhouette (wider grounded base, undulating crown, soft beveled corners).
 * - Multi-plane faceted rock shading (3–4+ sunlit-to-shaded facets synced with overhead sun).
 * - Flat warm sandstone-slate top tracing table with subtle veins, speckles, hairline rim cracks, and edge moss.
 * - Firm ground embedding: soft contact shadow, companion pebbles, and foreground meadow grass blades
 *   growing directly OVER the bottom edge of the rock.
 * - Multi-stroke recessed number groove (supports 0..20), lush grass tufts along progress milestones,
 *   continuous double-layer glow trail, fluttering eaten leaf bursts, and adorable procedural snail.
 */
object StoneAndGrassRenderer {

    /**
     * 10-vertex asymmetric outer boulder footprint in normalized [-0.55..+0.55] local space.
     * Deliberately wider and flatter along the bottom base (`y = +0.36..+0.47`) for solid grounding,
     * with an uneven, naturally weathered upper ridge (`y = -0.46..-0.36`).
     */
    private val BASE_ROCK_ANCHORS: List<Offset> = listOf(
        Offset(-0.49f, -0.10f), // 0: upper-left shoulder
        Offset(-0.34f, -0.40f), // 1: top-left ridge
        Offset(-0.06f, -0.47f), // 2: high crown (slightly left-biased)
        Offset(0.24f, -0.42f),  // 3: upper-right slope
        Offset(0.45f, -0.19f),  // 4: right shoulder
        Offset(0.54f, 0.14f),   // 5: wide right flank
        Offset(0.46f, 0.39f),   // 6: grounded right base corner
        Offset(0.14f, 0.47f),   // 7: broad front-right base
        Offset(-0.24f, 0.45f),  // 8: broad front-left base
        Offset(-0.52f, 0.26f),  // 9: grounded left base flank
    )

    /**
     * Corresponding flat upper table vertices in oblique meadow view (`t = 0`).
     * Shifted slightly upward and asymmetrically inset so varied polygonal beveled rock faces
     * are clearly visible along the front, left, and right slopes instead of a flat cylinder band.
     */
    private val TOP_OBLIQUE_ANCHORS: List<Offset> = listOf(
        Offset(-0.39f, -0.13f), // 0
        Offset(-0.27f, -0.35f), // 1
        Offset(-0.04f, -0.41f), // 2
        Offset(0.20f, -0.36f),  // 3
        Offset(0.36f, -0.17f),  // 4
        Offset(0.38f, 0.03f),   // 5
        Offset(0.29f, 0.16f),   // 6
        Offset(0.06f, 0.21f),   // 7
        Offset(-0.20f, 0.19f),  // 8
        Offset(-0.39f, 0.07f),  // 9
    )

    /**
     * Corresponding flat upper table vertices in top-down tracing view (`t = 1`).
     * Expands cleanly into a spacious, naturally irregular flat slate surface with uneven
     * rocky bevel chamfers framing the outer rim.
     */
    private val TOP_TOPDOWN_ANCHORS: List<Offset> = listOf(
        Offset(-0.43f, -0.11f), // 0
        Offset(-0.30f, -0.36f), // 1
        Offset(-0.05f, -0.42f), // 2
        Offset(0.21f, -0.38f),  // 3
        Offset(0.40f, -0.18f),  // 4
        Offset(0.45f, 0.10f),   // 5
        Offset(0.38f, 0.31f),   // 6
        Offset(0.11f, 0.39f),   // 7
        Offset(-0.21f, 0.37f),  // 8
        Offset(-0.44f, 0.20f),  // 9
    )

    /**
     * Per-side-facet (topColor, bottomColor) shading palette indexed by edge `i -> (i + 1) % 10`,
     * calibrated to overhead + upper-left daylight from the Knowledge Tree sky.
     */
    private val SIDE_FACET_SHADES: List<Pair<Color, Color>> = listOf(
        Color(0xFFB7B3A5) to Color(0xFF9F9B8E), // 0->1: sunlit upper-left bevel
        Color(0xFFC2BEB0) to Color(0xFFA9A597), // 1->2: brightest top-left ridge
        Color(0xFFB5B1A3) to Color(0xFF989487), // 2->3: sunlit upper-right ridge
        Color(0xFF9B988B) to Color(0xFF7F7C71), // 3->4: upper-right angled shoulder
        Color(0xFF7B796F) to Color(0xFF5D5C53), // 4->5: right shaded rock face
        Color(0xFF66645B) to Color(0xFF494841), // 5->6: deep lower-right shadow facet
        Color(0xFF747166) to Color(0xFF55534B), // 6->7: front-right slanted base face
        Color(0xFF837F74) to Color(0xFF636057), // 7->8: broad front-center faceted face
        Color(0xFF928E81) to Color(0xFF726F64), // 8->9: front-left warm weathered face
        Color(0xFFA4A093) to Color(0xFF888477), // 9->0: left flank transitioning into sun
    )

    private data class MineralSpeck(
        val nx: Float,
        val ny: Float,
        val radiusFrac: Float,
        val color: Color,
    )

    private val MINERAL_SPECKS: List<MineralSpeck> = run {
        val rng = Random(4207)
        val palette = listOf(
            Color(0x2A585346),
            Color(0x267A6F5A),
            Color(0x32F7F4E8),
            Color(0x244D544F),
            Color(0x269C8862),
        )
        List(30) { idx ->
            val angle = rng.nextFloat() * (2f * PI).toFloat()
            val rad = 0.08f + kotlin.math.sqrt(rng.nextFloat()) * 0.32f
            MineralSpeck(
                nx = cos(angle) * rad,
                ny = sin(angle) * rad - 0.04f,
                radiusFrac = 0.0038f + rng.nextFloat() * 0.0075f,
                color = palette[idx % palette.size],
            )
        }
    }

    /**
     * Renders the passive resting natural garden boulder directly on the main Knowledge Tree meadow.
     * Supports:
     * - Subtle warm breathing hint on `wrongAttempts == 1` (Lv 1–7).
     * - Two-tap armed state (`isArmed == true`, all levels Lv 1–16): warm pulsing golden halo/rim,
     *   playful 1-beat hop bounce (`armedBounceFrac`), and a miniature glowing snail cue on the rim.
     * - Golden activation cue + expanding ripple + shake during [CameraTransition.Phase.ACTIVATING_CUE].
     */
    fun DrawScope.renderRestingMeadowStone(
        cameraPose: CameraTransition.CameraPose,
        elapsedSec: Float,
        wrongAttemptsHint: Int = 0,
        isArmed: Boolean = false,
        armedBounceFrac: Float = 0f,
    ) {
        if (!size.isSafeCanvasSize()) return
        val bounceWave = if (armedBounceFrac > 0.005f) {
            sin((1f - armedBounceFrac.coerceIn(0f, 1f)) * PI.toFloat()).coerceAtLeast(0f)
        } else {
            0f
        }
        val armedScale = 1f + 0.085f * bounceWave
        val liftY = -cameraPose.stoneHeightPx * 0.075f * bounceWave
        val effectivePose = if (bounceWave > 0.002f) {
            cameraPose.copy(
                stoneWidthPx = cameraPose.stoneWidthPx * armedScale,
                stoneHeightPx = cameraPose.stoneHeightPx * armedScale,
            )
        } else {
            cameraPose
        }
        val renderCenter = Offset(
            x = effectivePose.stoneCenter.x + effectivePose.stoneCueShakeX,
            y = effectivePose.stoneCenter.y + liftY,
        )
        val subtleWrong1Hint = if (wrongAttemptsHint == 1 && effectivePose.t < 0.05f && effectivePose.stoneCueHighlight <= 0.01f) {
            (0.16f + 0.14f * sin(elapsedSec * 3.4f)).coerceIn(0f, 0.34f)
        } else {
            0f
        }
        val armedGlow = if (isArmed && effectivePose.t < 0.05f && effectivePose.stoneCueHighlight <= 0.01f) {
            (0.46f + 0.24f * sin(elapsedSec * 5.6f) + 0.22f * bounceWave).coerceIn(0f, 0.92f)
        } else {
            0f
        }
        drawNaturalFacetedGardenStone(
            cameraPose = effectivePose,
            renderCenter = renderCenter,
            celebrationGlow = 0f,
            cueHighlight = maxOf(effectivePose.stoneCueHighlight, subtleWrong1Hint, armedGlow),
            cueRippleProgress = effectivePose.stoneCueRippleProgress,
            elapsedSec = elapsedSec,
        )
        if (isArmed && effectivePose.t < 0.05f && effectivePose.stoneCueHighlight <= 0.01f) {
            drawArmedSnailCueEmblem(
                stoneCenter = renderCenter,
                sw = effectivePose.stoneWidthPx,
                sh = effectivePose.stoneHeightPx,
                elapsedSec = elapsedSec,
                bounceWave = bounceWave,
            )
        }
    }

    /**
     * Miniature warm-glowing snail cue perched gently on the boulder's upper sunlit rim when
     * `isStoneArmed == true`, signaling clearly to toddlers that a 2nd tap opens Free Play.
     */
    private fun DrawScope.drawArmedSnailCueEmblem(
        stoneCenter: Offset,
        sw: Float,
        sh: Float,
        elapsedSec: Float,
        bounceWave: Float,
    ) {
        val bobY = sin(elapsedSec * 5.0f) * (sh * 0.032f)
        val emblemCenter = Offset(
            x = stoneCenter.x + sw * 0.14f,
            y = stoneCenter.y - sh * 0.36f + bobY,
        )
        if (!emblemCenter.isFinitePoint()) return
        val unit = (sw * 0.145f).coerceIn(8.5f, 22f) * (1f + 0.14f * bounceWave)

        // Warm soft halo behind the tiny snail cue
        val haloR = safeGradientRadius(unit * 1.95f)
        drawCircle(
            brush = safeRadialGradient(
                0.0f to Color(0xFFFFFDE7).copy(alpha = 0.85f),
                0.55f to Color(0xFFFFEE58).copy(alpha = 0.36f),
                1.0f to Color.Transparent,
                center = emblemCenter,
                radius = haloR,
            ),
            radius = haloR,
            center = emblemCenter,
        )

        // Soft glowing cream body silhouette
        drawOval(
            color = Color(0xFFFFF8D6).copy(alpha = 0.96f),
            topLeft = Offset(emblemCenter.x - unit * 0.85f, emblemCenter.y - unit * 0.10f),
            size = Size(unit * 1.72f, unit * 0.66f),
        )
        // Tiny head & 2 playful feelers pointing right
        val headCenter = Offset(emblemCenter.x + unit * 0.68f, emblemCenter.y + unit * 0.10f)
        drawCircle(color = Color(0xFFFFF3C4), radius = unit * 0.30f, center = headCenter)
        val feelerStroke = (unit * 0.11f).coerceIn(1.2f, 2.8f)
        drawLine(
            color = Color(0xFFFFE082),
            start = Offset(headCenter.x + unit * 0.05f, headCenter.y - unit * 0.14f),
            end = Offset(headCenter.x + unit * 0.36f, headCenter.y - unit * 0.56f),
            strokeWidth = feelerStroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFFFFE082),
            start = Offset(headCenter.x + unit * 0.16f, headCenter.y - unit * 0.08f),
            end = Offset(headCenter.x + unit * 0.52f, headCenter.y - unit * 0.42f),
            strokeWidth = feelerStroke,
            cap = StrokeCap.Round,
        )
        // Warm golden spiral shell on back
        val shellCenter = Offset(emblemCenter.x - unit * 0.16f, emblemCenter.y - unit * 0.22f)
        drawCircle(color = Color(0xFFF59E0B), radius = unit * 0.58f, center = shellCenter)
        drawCircle(
            color = Color(0xFFFFF59D),
            radius = unit * 0.44f,
            center = Offset(shellCenter.x - unit * 0.06f, shellCenter.y - unit * 0.06f),
            style = Stroke(width = (unit * 0.13f).coerceIn(1.2f, 3.0f)),
        )
        drawCircle(color = Color(0xFFFFFEF0), radius = unit * 0.16f, center = shellCenter)

        // Two subtle twinkling golden sparkles near the armed boulder rim
        val twinkle1 = 0.5f + 0.5f * sin(elapsedSec * 7.2f)
        val twinkle2 = 0.5f + 0.5f * sin(elapsedSec * 7.2f + 2.2f)
        drawCircle(
            color = Color(0xFFFFFDE7).copy(alpha = 0.85f * twinkle1),
            radius = (unit * 0.16f).coerceIn(1.5f, 3.8f),
            center = Offset(stoneCenter.x - sw * 0.30f, stoneCenter.y - sh * 0.28f - bobY * 0.7f),
        )
        drawCircle(
            color = Color(0xFFFFEE58).copy(alpha = 0.85f * twinkle2),
            radius = (unit * 0.14f).coerceIn(1.3f, 3.4f),
            center = Offset(stoneCenter.x + sw * 0.36f, stoneCenter.y - sh * 0.16f + bobY * 0.6f),
        )
    }

    /**
     * Renders the active stone zoom-in / top-down tracing / zoom-out layer directly in the shared
     * Single World Space over the real zooming Knowledge Tree meadow (zero opaque backdrop, zero
     * duplicate/fake tree or corner foliage).
     */
    fun DrawScope.renderActiveStoneOverlay(
        cameraPose: CameraTransition.CameraPose,
        traceState: SnailTraceEngine.TraceState,
        elapsedSec: Float,
        traceDetachFadeAlpha: Float = 1f,
    ) {
        if (!size.isSafeCanvasSize()) return

        // 1. The exact same natural faceted garden boulder morphing smoothly from oblique -> top-down
        val renderCenter = Offset(
            x = cameraPose.stoneCenter.x + cameraPose.stoneCueShakeX,
            y = cameraPose.stoneCenter.y,
        )
        val celebrationGlow = if (traceState.isCelebrating) {
            val p = (traceState.celebrationElapsedSec / SnailTraceEngine.CELEBRATION_DURATION_SEC).coerceIn(0f, 1f)
            sin(p * PI).toFloat()
        } else {
            0f
        }
        drawNaturalFacetedGardenStone(
            cameraPose = cameraPose,
            renderCenter = renderCenter,
            celebrationGlow = celebrationGlow * traceDetachFadeAlpha.coerceIn(0f, 1f),
            cueHighlight = cameraPose.stoneCueHighlight,
            cueRippleProgress = cameraPose.stoneCueRippleProgress,
            elapsedSec = elapsedSec,
        )

        // 2..5. Minigame elements strictly revealed once top-down view stabilizes (`minigameRevealAlpha`)
        val revealAlpha = (cameraPose.minigameRevealAlpha * traceDetachFadeAlpha).coerceIn(0f, 1f)
        if (revealAlpha > 0.01f) {
            drawNumberGrooveAndLightTrail(
                cameraPose = cameraPose,
                traceState = traceState,
                elapsedSec = elapsedSec,
                revealAlpha = revealAlpha,
            )

            drawGrassTufts(
                cameraPose = cameraPose,
                traceState = traceState,
                elapsedSec = elapsedSec,
                revealAlpha = revealAlpha,
            )

            drawProceduralSnail(
                cameraPose = cameraPose,
                traceState = traceState,
                elapsedSec = elapsedSec,
                revealAlpha = revealAlpha,
            )

            // Wordless visual drag guide (gliding light pearls + soft translucent pointing finger)
            // shown when a new digit loads or after ~2.6s without touch; hides immediately on touch.
            if (traceState.isVisualGuideHintActive && cameraPose.t > 0.72f) {
                drawWordlessDragGuideHint(
                    cameraPose = cameraPose,
                    traceState = traceState,
                    revealAlpha = revealAlpha,
                )
            }

            drawParticles(
                cameraPose = cameraPose,
                traceState = traceState,
            )
        }
    }

    /**
     * Builds a weathered natural stone polygon path with straight-ish beveled edges
     * joined by soft rounded corners (`cornerRoundFrac` in 0.18..0.32), giving authentic
     * faceted garden boulder geometry without looking like an oval or a harsh box.
     */
    private fun buildSoftFacetedPath(
        vertices: List<Offset>,
        cornerRoundFrac: Float = 0.26f,
    ): Path {
        val path = Path()
        val n = vertices.size
        if (n < 3) return path
        val rf = cornerRoundFrac.coerceIn(0.08f, 0.45f)
        for (i in 0 until n) {
            val prev = vertices[(i - 1 + n) % n]
            val cur = vertices[i]
            val next = vertices[(i + 1) % n]
            val enterPt = Offset(
                x = cur.x + (prev.x - cur.x) * rf,
                y = cur.y + (prev.y - cur.y) * rf,
            )
            val exitPt = Offset(
                x = cur.x + (next.x - cur.x) * rf,
                y = cur.y + (next.y - cur.y) * rf,
            )
            if (i == 0) {
                path.moveTo(enterPt.x, enterPt.y)
            } else {
                path.lineTo(enterPt.x, enterPt.y)
            }
            path.quadraticTo(cur.x, cur.y, exitPt.x, exitPt.y)
        }
        path.close()
        return path
    }

    /**
     * Draws the redesigned organic faceted garden stone:
     * 1. Soft multi-layered ground contact shadow + tiny companion pebbles.
     * 2. Activation luminous halo & golden ripple ring when triggered.
     * 3. Individual shaded polygonal rock side facets connecting base footprint to flat top table.
     * 4. Flat warm sandstone-slate upper face with subtle diagonal facet relief, mineral veins,
     *    speckles, hairline edge cracks, and sunlit upper-left ridge highlights.
     * 5. Soft organic garden moss patches clinging to damp crevices along the rim.
     * 6. Lush meadow grass clusters growing directly OVER the bottom edge for firm earth grounding.
     */
    private fun DrawScope.drawNaturalFacetedGardenStone(
        cameraPose: CameraTransition.CameraPose,
        renderCenter: Offset,
        celebrationGlow: Float,
        cueHighlight: Float,
        cueRippleProgress: Float,
        elapsedSec: Float,
    ) {
        val center = renderCenter
        val sw = cameraPose.stoneWidthPx
        val sh = cameraPose.stoneHeightPx
        val t = cameraPose.t.coerceIn(0f, 1f)

        // Resolve interpolated base & top polygonal vertices in screen pixel space
        val basePts = BASE_ROCK_ANCHORS.map { a ->
            Offset(center.x + a.x * sw, center.y + a.y * sh)
        }
        val topPts = TOP_OBLIQUE_ANCHORS.indices.map { i ->
            val ob = TOP_OBLIQUE_ANCHORS[i]
            val td = TOP_TOPDOWN_ANCHORS[i]
            val lx = ob.x + (td.x - ob.x) * t
            val ly = ob.y + (td.y - ob.y) * t
            Offset(center.x + lx * sw, center.y + ly * sh)
        }

        val basePath = buildSoftFacetedPath(basePts, cornerRoundFrac = 0.25f)
        val topPath = buildSoftFacetedPath(topPts, cornerRoundFrac = 0.28f)

        // 1. Soft multi-layered grounding shadows hugging the rock base + gentle sun-cast shadow to bottom-right
        val castShadowPts = basePts.map { p ->
            Offset(
                x = center.x + (p.x - center.x) * 1.09f + sw * (0.040f * (1f - t * 0.45f)),
                y = center.y + (p.y - center.y) * 1.07f + sh * (0.075f * (1f - t * 0.50f)),
            )
        }
        drawPath(
            path = buildSoftFacetedPath(castShadowPts, cornerRoundFrac = 0.34f),
            color = Color(0x301A3B14),
        )
        val contactAoPts = basePts.map { p ->
            Offset(
                x = center.x + (p.x - center.x) * 1.035f + sw * 0.008f,
                y = center.y + (p.y - center.y) * 1.035f + sh * 0.032f,
            )
        }
        drawPath(
            path = buildSoftFacetedPath(contactAoPts, cornerRoundFrac = 0.30f),
            color = Color(0x4A163212),
        )

        // 2. Tiny companion garden pebbles tucked beside the boulder's earth rim (adds scale & realism)
        drawCompanionPebbles(center = center, sw = sw, sh = sh, t = t)

        // 3. Activation cue aura / celebration outer aura
        val combinedAura = maxOf(celebrationGlow, cueHighlight)
        if (combinedAura > 0.01f && center.isFinitePoint()) {
            val auraR = safeGradientRadius(maxOf(sw, sh) * (0.64f + cueHighlight * 0.16f))
            drawCircle(
                brush = safeRadialGradient(
                    colors = listOf(
                        Color(0xFFFFF59D).copy(alpha = 0.50f * combinedAura),
                        Color(0xFFA5D6A7).copy(alpha = 0.24f * combinedAura),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = auraR,
                ),
                radius = auraR,
                center = center,
            )
        }

        // Expanding golden ripple ring during the pre-zoom activation chime cue
        if (cueRippleProgress > 0.01f && cueRippleProgress < 0.99f && center.isFinitePoint()) {
            val rippleAlpha = (1f - cueRippleProgress).coerceIn(0f, 1f) * 0.88f
            val scaleMul = 1.02f + cueRippleProgress * 0.42f
            val ripplePts = basePts.map { p ->
                Offset(
                    x = center.x + (p.x - center.x) * scaleMul,
                    y = center.y + (p.y - center.y) * scaleMul,
                )
            }
            drawPath(
                path = buildSoftFacetedPath(ripplePts, cornerRoundFrac = 0.28f),
                color = Color(0xFFFFF176).copy(alpha = rippleAlpha),
                style = Stroke(width = (sw * 0.022f * (1f - cueRippleProgress * 0.45f)).coerceIn(2f, 8f)),
            )
        }

        // 4. Base boulder body & individual faceted rock side bevels (clipped cleanly to soft boulder footprint)
        clipPath(basePath) {
            // Warm slate base fill underneath facets so micro-seams never leak
            drawPath(
                path = basePath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF9C988B), Color(0xFF6B685E), Color(0xFF4D4B43)),
                    startY = center.y - sh * 0.48f,
                    endY = center.y + sh * 0.48f,
                ),
            )

            // Draw each individual faceted polygonal rock bevel around the perimeter
            val n = basePts.size
            for (i in 0 until n) {
                val next = (i + 1) % n
                val facetPath = Path().apply {
                    moveTo(topPts[i].x, topPts[i].y)
                    lineTo(topPts[next].x, topPts[next].y)
                    lineTo(basePts[next].x, basePts[next].y)
                    lineTo(basePts[i].x, basePts[i].y)
                    close()
                }
                val (cTop, cBot) = SIDE_FACET_SHADES[i % SIDE_FACET_SHADES.size]
                val minY = minOf(topPts[i].y, topPts[next].y, basePts[i].y, basePts[next].y)
                val maxY = maxOf(topPts[i].y, topPts[next].y, basePts[i].y, basePts[next].y)
                    .coerceAtLeast(minY + 1f)
                drawPath(
                    path = facetPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(cTop, cBot),
                        startY = minY,
                        endY = maxY,
                    ),
                )
                // Soft stone cleavage ridge separating adjacent facets
                drawLine(
                    color = Color(0x2E3B3932),
                    start = topPts[i],
                    end = basePts[i],
                    strokeWidth = (sw * 0.0065f).coerceIn(1.0f, 2.8f),
                    cap = StrokeCap.Round,
                )
            }

            // Soft bottom earth ambient occlusion darkening along the lower base slope
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x362C2D24), Color(0x5221261A)),
                    startY = center.y + sh * 0.14f,
                    endY = center.y + sh * 0.50f,
                ),
                topLeft = Offset(center.x - sw * 0.6f, center.y + sh * 0.14f),
                size = Size(sw * 1.2f, sh * 0.40f),
            )

            // Subtle rocky horizontal strata scratches on the front-lower bevels (prominent in oblique view)
            val bevelDetailAlpha = (1f - t * 0.70f).coerceIn(0.18f, 1f)
            val strataStroke = (sw * 0.0055f).coerceIn(1.0f, 2.4f)
            drawLine(
                color = Color(0x3039372F).copy(alpha = 0.28f * bevelDetailAlpha),
                start = Offset(center.x - sw * 0.30f, center.y + sh * 0.31f),
                end = Offset(center.x - sw * 0.04f, center.y + sh * 0.34f),
                strokeWidth = strataStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0x28FFFBE8).copy(alpha = 0.22f * bevelDetailAlpha),
                start = Offset(center.x + sw * 0.04f, center.y + sh * 0.28f),
                end = Offset(center.x + sw * 0.26f, center.y + sh * 0.25f),
                strokeWidth = strataStroke * 0.9f,
                cap = StrokeCap.Round,
            )
        }

        // 5. Flat warm sandstone-slate upper tracing table with 3-tone faceted daylight relief
        clipPath(topPath) {
            drawRect(
                brush = safeRadialGradient(
                    colors = listOf(
                        Color(0xFFE3DFD1), // warm sunlit slate-sandstone
                        Color(0xFFCEC9BA), // natural garden stone mid-tone
                        Color(0xFFB7B2A3), // softly shaded edge
                    ),
                    center = Offset(center.x - sw * 0.16f, center.y - sh * 0.18f),
                    radius = safeGradientRadius(maxOf(sw, sh) * 0.70f),
                ),
                topLeft = Offset(center.x - sw * 0.6f, center.y - sh * 0.6f),
                size = Size(sw * 1.2f, sh * 1.2f),
            )

            // Faceted daylight relief plane #1: sunlit upper-left flat cleavage sheen
            val sunlitPlane = Path().apply {
                moveTo(center.x - sw * 0.46f, center.y - sh * 0.45f)
                lineTo(center.x + sw * 0.16f, center.y - sh * 0.45f)
                lineTo(center.x - sw * 0.06f, center.y + sh * 0.02f)
                lineTo(center.x - sw * 0.46f, center.y + sh * 0.08f)
                close()
            }
            drawPath(
                path = sunlitPlane,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x36FFFDF5), Color(0x00FFFDF5)),
                    start = Offset(center.x - sw * 0.36f, center.y - sh * 0.36f),
                    end = Offset(center.x + sw * 0.04f, center.y + sh * 0.04f),
                ),
            )

            // Faceted daylight relief plane #2: gentle lower-right slate dip shadow
            val shadedPlane = Path().apply {
                moveTo(center.x + sw * 0.46f, center.y - sh * 0.10f)
                lineTo(center.x + sw * 0.46f, center.y + sh * 0.44f)
                lineTo(center.x - sw * 0.10f, center.y + sh * 0.44f)
                lineTo(center.x + sw * 0.12f, center.y + sh * 0.06f)
                close()
            }
            drawPath(
                path = shadedPlane,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x006A6558), Color(0x22625D50)),
                    start = Offset(center.x + sw * 0.04f, center.y + sh * 0.04f),
                    end = Offset(center.x + sw * 0.42f, center.y + sh * 0.38f),
                ),
            )

            // Soft low-contrast mineral veins (natural stone grain, never competing with the digit groove)
            val veinStroke = (sw * 0.0072f).coerceIn(1.0f, 3.0f)
            val vein1 = Path().apply {
                moveTo(center.x - sw * 0.36f, center.y - sh * 0.22f)
                cubicTo(
                    center.x - sw * 0.12f, center.y - sh * 0.27f,
                    center.x + sw * 0.10f, center.y - sh * 0.15f,
                    center.x + sw * 0.38f, center.y - sh * 0.20f,
                )
            }
            drawPath(vein1, color = Color(0x196A6454), style = Stroke(width = veinStroke, cap = StrokeCap.Round))

            val vein2 = Path().apply {
                moveTo(center.x - sw * 0.34f, center.y + sh * 0.14f)
                cubicTo(
                    center.x - sw * 0.08f, center.y + sh * 0.09f,
                    center.x + sw * 0.14f, center.y + sh * 0.19f,
                    center.x + sw * 0.34f, center.y + sh * 0.11f,
                )
            }
            drawPath(vein2, color = Color(0x165F5A4B), style = Stroke(width = veinStroke * 0.9f, cap = StrokeCap.Round))

            val vein3 = Path().apply {
                moveTo(center.x - sw * 0.24f, center.y - sh * 0.06f)
                cubicTo(
                    center.x - sw * 0.02f, center.y + sh * 0.01f,
                    center.x + sw * 0.15f, center.y - sh * 0.08f,
                    center.x + sw * 0.32f, center.y - sh * 0.02f,
                )
            }
            drawPath(vein3, color = Color(0x20FAF6E8), style = Stroke(width = veinStroke, cap = StrokeCap.Round))

            // Subtle tiny mineral flecks
            for (speck in MINERAL_SPECKS) {
                drawCircle(
                    color = speck.color,
                    radius = (sw * speck.radiusFrac).coerceIn(1.0f, 4.2f),
                    center = Offset(center.x + speck.nx * sw, center.y + speck.ny * sh),
                )
            }

            // Delicate hairline micro-cracks tucked strictly near the outer edges of the top table
            val microStroke = (sw * 0.0040f).coerceIn(0.9f, 2.0f)
            drawMicroCrack(
                start = Offset(center.x - sw * 0.37f, center.y - sh * 0.08f),
                mid = Offset(center.x - sw * 0.31f, center.y - sh * 0.05f),
                end = Offset(center.x - sw * 0.28f, center.y - sh * 0.10f),
                strokeWidth = microStroke,
            )
            drawMicroCrack(
                start = Offset(center.x + sw * 0.34f, center.y + sh * 0.06f),
                mid = Offset(center.x + sw * 0.28f, center.y + sh * 0.09f),
                end = Offset(center.x + sw * 0.25f, center.y + sh * 0.04f),
                strokeWidth = microStroke,
            )
            drawMicroCrack(
                start = Offset(center.x + sw * 0.11f, center.y - sh * 0.36f),
                mid = Offset(center.x + sw * 0.14f, center.y - sh * 0.30f),
                end = Offset(center.x + sw * 0.11f, center.y - sh * 0.26f),
                strokeWidth = microStroke,
            )

            // Crisp warm sunlit rim catch-light along the top-left ridge crease
            drawPath(
                path = topPath,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0x66FFFDF4), Color(0x18FFFDF4), Color.Transparent, Color(0x2C545044)),
                    start = Offset(center.x - sw * 0.42f, center.y - sh * 0.42f),
                    end = Offset(center.x + sw * 0.42f, center.y + sh * 0.36f),
                ),
                style = Stroke(width = (sw * 0.022f).coerceIn(2.0f, 8.5f)),
            )
        }

        // 6. Soft organic garden moss patches clinging naturally to damp stone edges
        clipPath(basePath) {
            drawSoftMossPatches(center = center, sw = sw, sh = sh, t = t)
        }

        // Subtle weathered outer stone outline (glows softly in warm gold when activated)
        drawPath(
            path = basePath,
            color = if (cueHighlight > 0.22f) {
                Color(0xFFFFEE58).copy(alpha = (0.38f + cueHighlight * 0.56f).coerceIn(0f, 0.92f))
            } else {
                Color(0x5246443B)
            },
            style = Stroke(width = (sw * if (cueHighlight > 0.22f) 0.015f else 0.0085f).coerceIn(1.3f, 4.8f)),
        )

        // Subtle sunlit crease highlight along the front edge of the top face
        drawPath(
            path = topPath,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0x62FFFDF2),
                    Color(0x28E8E4D4),
                    Color(0x36646054),
                ),
                start = Offset(center.x - sw * 0.36f, center.y - sh * 0.36f),
                end = Offset(center.x + sw * 0.36f, center.y + sh * 0.30f),
            ),
            style = Stroke(width = (sw * 0.007f).coerceIn(1.0f, 2.8f)),
        )

        // 7. Grounding meadow grass blades growing directly OVER the lower edge of the boulder
        drawOverlappingBaseGrass(
            center = center,
            sw = sw,
            sh = sh,
            t = t,
            elapsedSec = elapsedSec,
        )
    }

    /**
     * Soft translucent scalloped moss cushions hugging the damp stone crevices along the rim.
     */
    private fun DrawScope.drawSoftMossPatches(
        center: Offset,
        sw: Float,
        sh: Float,
        t: Float,
    ) {
        val mossAlpha = (0.76f - t * 0.14f).coerceIn(0.45f, 0.80f)
        val patches = listOf(
            // Lower-left damp flank moss cushion
            Triple(Offset(-0.36f, 0.27f - t * 0.02f), 0.095f, 0.062f),
            // Front-left bevel edge moss
            Triple(Offset(-0.22f, 0.36f + t * 0.02f), 0.072f, 0.044f),
            // Upper-right cool shoulder moss
            Triple(Offset(0.32f, -0.26f), 0.082f, 0.052f),
            // Lower-right shadowed rim moss
            Triple(Offset(0.38f, 0.25f + t * 0.03f), 0.068f, 0.045f),
        )
        for ((anchor, rxMul, ryMul) in patches) {
            val px = center.x + anchor.x * sw
            val py = center.y + anchor.y * sh
            val rx = sw * rxMul
            val ry = sh * ryMul
            // Soft base moss cushion
            drawOval(
                color = Color(0xFF568B3C).copy(alpha = 0.50f * mossAlpha),
                topLeft = Offset(px - rx, py - ry),
                size = Size(rx * 2f, ry * 2f),
            )
            drawOval(
                color = Color(0xFF6FA64E).copy(alpha = 0.56f * mossAlpha),
                topLeft = Offset(px - rx * 0.72f, py - ry * 0.92f),
                size = Size(rx * 1.38f, ry * 1.40f),
            )
            drawOval(
                color = Color(0xFF8CC462).copy(alpha = 0.44f * mossAlpha),
                topLeft = Offset(px - rx * 0.36f, py - ry * 0.78f),
                size = Size(rx * 0.86f, ry * 0.84f),
            )
        }
    }

    /**
     * 3 tiny weathered companion garden pebbles resting beside the boulder's earth base.
     */
    private fun DrawScope.drawCompanionPebbles(
        center: Offset,
        sw: Float,
        sh: Float,
        t: Float,
    ) {
        val pebbleAlpha = (1f - t * 0.85f).coerceIn(0f, 1f)
        if (pebbleAlpha <= 0.02f) return
        val pebbles = listOf(
            Triple(Offset(-0.56f, 0.35f), Size(sw * 0.11f, sh * 0.095f), Color(0xFF9C988A)),
            Triple(Offset(-0.45f, 0.44f), Size(sw * 0.075f, sh * 0.065f), Color(0xFFB3AEA0)),
            Triple(Offset(0.51f, 0.39f), Size(sw * 0.095f, sh * 0.082f), Color(0xFF888578)),
        )
        for ((posNorm, pSize, col) in pebbles) {
            val px = center.x + posNorm.x * sw
            val py = center.y + posNorm.y * sh
            drawOval(
                color = Color(0x36183814).copy(alpha = 0.36f * pebbleAlpha),
                topLeft = Offset(px - pSize.width * 0.5f + 1.5f, py - pSize.height * 0.35f + 2f),
                size = Size(pSize.width * 1.05f, pSize.height * 0.90f),
            )
            drawOval(
                color = col.copy(alpha = pebbleAlpha),
                topLeft = Offset(px - pSize.width * 0.5f, py - pSize.height * 0.5f),
                size = pSize,
            )
            drawOval(
                color = Color(0x45FFFDF4).copy(alpha = 0.45f * pebbleAlpha),
                topLeft = Offset(px - pSize.width * 0.32f, py - pSize.height * 0.38f),
                size = Size(pSize.width * 0.48f, pSize.height * 0.34f),
            )
        }
    }

    /**
     * Draws vibrant curved meadow grass blade clusters growing directly OVER the bottom edge
     * of the garden stone so it sits genuinely embedded in the meadow soil rather than floating.
     */
    private fun DrawScope.drawOverlappingBaseGrass(
        center: Offset,
        sw: Float,
        sh: Float,
        t: Float,
        elapsedSec: Float,
    ) {
        val bladeAlpha = (1f - t * 0.72f).coerceIn(0.24f, 1f)
        val bladeScale = (1f - t * 0.42f).coerceIn(0.55f, 1f)
        val clusters = listOf(
            Triple(-0.44f, 0.35f, 0.96f),
            Triple(-0.24f, 0.45f, 1.08f),
            Triple(-0.02f, 0.47f, 0.88f),
            Triple(0.22f, 0.46f, 1.02f),
            Triple(0.43f, 0.38f, 0.90f),
        )
        val unitH = (sw * 0.105f * bladeScale).coerceIn(3.2f, 26f)
        for ((idx, spec) in clusters.withIndex()) {
            val (ax, ay, sc) = spec
            val gx = center.x + ax * sw
            val gy = center.y + ay * sh
            val h = unitH * sc
            val sway = sin(elapsedSec * 2.0f + idx * 1.15f) * h * 0.14f

            // Tiny soft grass-root shadow blending stone base into turf
            drawOval(
                color = Color(0x42245C1D).copy(alpha = 0.42f * bladeAlpha),
                topLeft = Offset(gx - h * 0.55f, gy - h * 0.16f),
                size = Size(h * 1.10f, h * 0.36f),
            )

            // 4 natural curved grass blades arching upward over the stone's lower edge
            val blades = listOf(
                Triple(-0.52f, 0.76f, Color(0xFF34882D)),
                Triple(-0.18f, 1.02f, Color(0xFF4EB03E)),
                Triple(0.16f, 0.94f, Color(0xFF6FD051)),
                Triple(0.48f, 0.70f, Color(0xFF3E9935)),
            )
            for ((spread, hMul, col) in blades) {
                val startX = gx + spread * h * 0.24f
                val startY = gy + h * 0.08f
                val ctrlX = gx + spread * h * 0.46f + sway * 0.45f
                val ctrlY = gy - h * hMul * 0.52f
                val tipX = gx + spread * h * 0.88f + sway
                val tipY = gy - h * hMul * 0.96f
                val bladePath = Path().apply {
                    moveTo(startX, startY)
                    quadraticTo(ctrlX, ctrlY, tipX, tipY)
                }
                drawPath(
                    path = bladePath,
                    color = col.copy(alpha = 0.94f * bladeAlpha),
                    style = Stroke(
                        width = (h * 0.15f).coerceIn(1.1f, 4.4f),
                        cap = StrokeCap.Round,
                    ),
                )
            }
        }
    }

    private fun DrawScope.drawMicroCrack(
        start: Offset,
        mid: Offset,
        end: Offset,
        strokeWidth: Float,
    ) {
        val p = Path().apply {
            moveTo(start.x, start.y)
            lineTo(mid.x, mid.y)
            lineTo(end.x, end.y)
        }
        drawPath(
            path = p,
            color = Color(0x28565144),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }

    /**
     * Renders the recessed stone fissure for the target number (split cleanly by stroke for 10..20),
     * then the faint upcoming dashed guide, and the continuous double-layer luminous glow trail
     * sampled smoothly from `0.0` to `currentProgress`.
     */
    private fun DrawScope.drawNumberGrooveAndLightTrail(
        cameraPose: CameraTransition.CameraPose,
        traceState: SnailTraceEngine.TraceState,
        elapsedSec: Float,
        revealAlpha: Float = 1f,
    ) {
        val arcPath = traceState.arcPath
        if (arcPath.segments.isEmpty()) return
        val rect = cameraPose.traceRect
        val minDim = min(rect.width, rect.height)
        val grooveScale = if (arcPath.isTwoDigit) 0.105f else 0.130f
        val grooveWidth = (minDim * grooveScale).coerceIn(12f, 52f)
        val visibility = revealAlpha.coerceIn(0f, 1f)
        if (visibility <= 0.01f) return
        val progress = traceState.progressFraction
        val fingerProgress = traceState.fingerProgressFraction

        // 1. Sample full digit fissure grouped by stroke (no connecting line between digits in 10..20)
        val fullStrokes = arcPath.sampleRangeByStroke(0f, 1f, stepProgress = 0.012f)
        if (fullStrokes.isEmpty()) return

        for (strokeSamples in fullStrokes) {
            val fullPath = buildPathFromSamples(strokeSamples, rect)

            // Soft sunlit outer stone chamfer around the carved groove
            drawPath(
                path = fullPath,
                color = Color(0xFFEEEBD9).copy(alpha = 0.44f * visibility),
                style = Stroke(
                    width = grooveWidth * 1.28f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )

            // Deeper recessed stone groove / fissure along the entire target number
            drawPath(
                path = fullPath,
                color = Color(0xFF7D7866).copy(alpha = 0.52f * visibility),
                style = Stroke(
                    width = grooveWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
            drawPath(
                path = fullPath,
                color = Color(0xFF5D594B).copy(alpha = 0.36f * visibility),
                style = Stroke(
                    width = grooveWidth * 0.54f,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        // 2. Subtle guiding dashed shimmer ahead of the player's finger while in top-down tracing mode
        if (cameraPose.t > 0.6f && !traceState.isCompleted && fingerProgress < 0.995f) {
            val aheadStrokes = arcPath.sampleRangeByStroke(fingerProgress, 1f, stepProgress = 0.014f)
            val dashPhase = -(elapsedSec * 28f)
            for (aheadSamples in aheadStrokes) {
                val aheadPath = buildPathFromSamples(aheadSamples, rect)
                drawPath(
                    path = aheadPath,
                    color = Color(0xFFFFF8D6).copy(alpha = 0.38f * cameraPose.t),
                    style = Stroke(
                        width = grooveWidth * 0.26f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 18f), phase = dashPhase),
                    ),
                )
            }
        }

        // 2b. Soft warm finger-ahead guide ribbon from snail's current position up to where the player traced
        if (fingerProgress > progress + 0.008f && cameraPose.t > 0.6f) {
            val fingerAheadStrokes = arcPath.sampleRangeByStroke(progress, fingerProgress, stepProgress = 0.012f)
            for (fingerSamples in fingerAheadStrokes) {
                val fingerPath = buildPathFromSamples(fingerSamples, rect)
                drawPath(
                    path = fingerPath,
                    color = Color(0xFFFFEE58).copy(alpha = 0.28f * visibility),
                    style = Stroke(
                        width = grooveWidth * 0.68f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                drawPath(
                    path = fingerPath,
                    color = Color(0xFFFFFDE7).copy(alpha = 0.44f * visibility),
                    style = Stroke(
                        width = grooveWidth * 0.26f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }
            if (traceState.isDragging || traceState.isFingerCompleted) {
                val headPos = NUMBER_PATHS.toCanvasOffset(arcPath.sampleAt(fingerProgress).position, rect)
                if (headPos.isFinitePoint()) {
                    val pulse = 0.5f + 0.5f * sin(elapsedSec * 6.5f)
                    val headGlowR = safeGradientRadius(grooveWidth * (0.72f + 0.14f * pulse))
                    drawCircle(
                        brush = safeRadialGradient(
                            0.0f to Color(0xFFFFFDE7).copy(alpha = 0.78f * visibility),
                            0.5f to Color(0xFFFFEE58).copy(alpha = 0.36f * visibility),
                            1.0f to Color.Transparent,
                            center = headPos,
                            radius = headGlowR,
                        ),
                        radius = headGlowR,
                        center = headPos,
                    )
                }
            }
        }

        // 3. Snail Luminous Trail: wide wet iridescent slime rim + vivid golden-yellow glowing center ribbon
        if (progress > 0.004f) {
            val tracedStrokes = arcPath.sampleRangeByStroke(0f, progress, stepProgress = 0.012f)
            val celebrationBoost = if (traceState.isCelebrating) {
                val pulse = 0.5f + 0.5f * sin(elapsedSec * 12f)
                0.22f + 0.20f * pulse
            } else {
                0f
            }

            // Very slow continuous iridescent phase drift (soap-bubble / mother-of-pearl shimmer)
            val phaseShift = sin(elapsedSec * 0.55f) * rect.width * 0.26f
            val phaseShiftY = cos(elapsedSec * 0.42f) * rect.height * 0.22f
            val sheenAlpha = (0.34f + celebrationBoost * 0.40f).coerceAtMost(0.58f) * visibility
            val iridescentBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFFFAFDFE).copy(alpha = sheenAlpha),
                    0.24f to Color(0xFFB5F2EB).copy(alpha = sheenAlpha * 0.95f),
                    0.50f to Color(0xFFD9C7FF).copy(alpha = sheenAlpha * 0.92f),
                    0.76f to Color(0xFFFFD1E5).copy(alpha = sheenAlpha * 0.92f),
                    1.00f to Color(0xFFFFF3BA).copy(alpha = sheenAlpha),
                ),
                start = Offset(rect.left + phaseShift, rect.top + phaseShiftY),
                end = Offset(rect.right + phaseShift, rect.bottom - phaseShiftY),
            )

            val specularOffset = Offset(-grooveWidth * 0.24f, -grooveWidth * 0.24f)
            val specularDash = PathEffect.dashPathEffect(
                floatArrayOf(grooveWidth * 1.15f, grooveWidth * 0.95f, grooveWidth * 0.42f, grooveWidth * 1.30f),
                phase = 0f,
            )

            for (tracedSamples in tracedStrokes) {
                val tracedPath = buildPathFromSamples(tracedSamples, rect)

                // Dampened stone groove underneath the wet slime
                drawPath(
                    path = tracedPath,
                    color = Color(0xFF433E30).copy(alpha = 0.58f * visibility),
                    style = Stroke(
                        width = grooveWidth * 0.98f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Layer 1: Wide translucent wet slime cushion
                drawPath(
                    path = tracedPath,
                    color = Color(0xFFEAF7FF).copy(alpha = (0.28f + celebrationBoost * 0.16f).coerceAtMost(0.40f) * visibility),
                    style = Stroke(
                        width = grooveWidth * 1.42f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Layer 2: Soft translucent iridescent mother-of-pearl outer sheen
                drawPath(
                    path = tracedPath,
                    brush = iridescentBrush,
                    style = Stroke(
                        width = grooveWidth * 1.16f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Layer 3: Prominent warm golden-amber outer glow along the snail's trail
                drawPath(
                    path = tracedPath,
                    color = Color(0xFFFFD54F).copy(alpha = (0.58f + celebrationBoost * 0.30f).coerceAtMost(0.84f) * visibility),
                    style = Stroke(
                        width = grooveWidth * 0.92f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Layer 4: Vivid bright yellow glowing center trail (prominent down the middle)
                drawPath(
                    path = tracedPath,
                    color = Color(0xFFFFEE58).copy(alpha = (0.88f + celebrationBoost * 0.12f).coerceAtMost(0.98f) * visibility),
                    style = Stroke(
                        width = grooveWidth * 0.56f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Layer 5: Crisp sunlit cream-yellow centerline core filament
                drawPath(
                    path = tracedPath,
                    color = Color(0xFFFFFDE7).copy(alpha = (0.80f + celebrationBoost * 0.18f).coerceAtMost(0.96f) * visibility),
                    style = Stroke(
                        width = grooveWidth * 0.24f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Layer 6: Crisp broken wet specular highlight offset gently along the sunlit upper-left rim
                withTransform({
                    translate(left = specularOffset.x, top = specularOffset.y)
                }) {
                    drawPath(
                        path = tracedPath,
                        color = Color(0xFFFFFFFF).copy(alpha = (0.56f + celebrationBoost * 0.24f).coerceAtMost(0.82f) * visibility),
                        style = Stroke(
                            width = (grooveWidth * 0.14f).coerceIn(2.0f, 4.8f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = specularDash,
                        ),
                    )
                }
            }

            // Layer 7: Twinkling golden-white dew glints along the luminous trail
            val glintStep = 0.12f
            var gProg = 0.08f
            var gIdx = 0
            while (gProg <= progress - 0.02f && gIdx < 8) {
                val twinkle = 0.25f + 0.75f * (0.5f + 0.5f * sin(elapsedSec * 2.2f + gIdx * 1.85f))
                val sample = arcPath.sampleAt(gProg)
                val basePt = NUMBER_PATHS.toCanvasOffset(sample.position, rect)
                val side = if (gIdx % 2 == 0) -1f else 1f
                val glintCenter = Offset(
                    x = basePt.x - sin(sample.angleRad) * side * grooveWidth * 0.22f,
                    y = basePt.y + cos(sample.angleRad) * side * grooveWidth * 0.22f,
                )
                drawCircle(
                    color = (if (gIdx % 2 == 0) Color(0xFFFFFDE7) else Color(0xFFFFEE58))
                        .copy(alpha = 0.78f * twinkle * visibility),
                    radius = (grooveWidth * (0.09f + 0.05f * twinkle)).coerceIn(2.0f, 5.2f),
                    center = glintCenter,
                )
                gProg += glintStep
                gIdx++
            }
        }
    }

    /**
     * Draws natural miniature grass tufts anchored along progress milestones (`0.05..0.95`).
     * Cleared tufts animate smoothly by shrinking in scale AND fading out in opacity.
     */
    private fun DrawScope.drawGrassTufts(
        cameraPose: CameraTransition.CameraPose,
        traceState: SnailTraceEngine.TraceState,
        elapsedSec: Float,
        revealAlpha: Float = 1f,
    ) {
        val rect = cameraPose.traceRect
        val tuftScaleMul = if (traceState.arcPath.isTwoDigit) 0.086f else 0.105f
        val baseTuftSize = (min(rect.width, rect.height) * tuftScaleMul).coerceIn(8f, 34f)
        val vis = revealAlpha.coerceIn(0f, 1f)
        if (vis <= 0.01f) return

        val rawSprout = traceState.grassSproutProgress

        for (tuft in traceState.grassTufts) {
            if (tuft.isEaten && tuft.eatAnimProgress >= 1f) continue
            val tFade = if (tuft.isEaten) tuft.eatAnimProgress.coerceIn(0f, 1f) else 0f
            val easedRemain = (1f - tFade) * (1f - tFade * 0.35f)

            // Playful staggered sprout bounce (~0.25s) along the new digit fissure when switching digits
            val sproutScale = if (rawSprout >= 0.999f) {
                1f
            } else {
                val delay = ((tuft.progressMilestone - 0.05f) / 0.90f).coerceIn(0f, 1f) * 0.36f
                val u = ((rawSprout - delay) / (1f - delay).coerceAtLeast(0.25f)).coerceIn(0f, 1f)
                if (u <= 0f) {
                    0f
                } else {
                    val c1 = 2.15f
                    val c3 = c1 + 1f
                    val um1 = u - 1f
                    (1f + c3 * um1 * um1 * um1 + c1 * um1 * um1).coerceIn(0f, 1.22f)
                }
            }
            val sproutAlpha = if (rawSprout >= 0.999f) 1f else (sproutScale / 0.65f).coerceIn(0f, 1f)

            val remainingScale = (easedRemain * (0.65f + 0.35f * vis) * sproutScale).coerceIn(0f, 1.25f)
            val remainingAlpha = ((1f - tFade) * vis * sproutAlpha).coerceIn(0f, 1f)
            if (remainingScale <= 0.02f || remainingAlpha <= 0.02f) continue

            val pos = NUMBER_PATHS.toCanvasOffset(tuft.normPos, rect)
            val s = baseTuftSize * tuft.scale * remainingScale
            val breeze = sin(elapsedSec * 2.6f + tuft.seed * 0.01f) * s * 0.14f
            val lean = sin(tuft.tiltRad) * s * 0.32f

            // Tiny mossy root patch anchoring tuft along the stone crack edge
            drawOval(
                color = Color(0x88356E28).copy(alpha = 0.54f * remainingAlpha),
                topLeft = Offset(pos.x - s * 0.44f, pos.y - s * 0.18f),
                size = Size(s * 0.88f, s * 0.42f),
            )

            // 5 curved fresh grass blades fanning naturally upward from the crack
            val bladeSpecs = listOf(
                Triple(-0.56f, 0.72f, Color(0xFF2F8B35)),
                Triple(-0.26f, 0.96f, Color(0xFF47B345)),
                Triple(0.04f, 1.05f, Color(0xFF66CC4D)),
                Triple(0.32f, 0.90f, Color(0xFF3FA63E)),
                Triple(0.58f, 0.68f, Color(0xFF2B7F31)),
            )
            for ((spread, heightMul, bladeColor) in bladeSpecs) {
                val tipX = pos.x + spread * s * 0.85f + lean + breeze
                val tipY = pos.y - heightMul * s * 0.95f
                val ctrlX = pos.x + spread * s * 0.35f + lean * 0.45f + breeze * 0.4f
                val ctrlY = pos.y - heightMul * s * 0.48f
                val bladePath = Path().apply {
                    moveTo(pos.x + spread * s * 0.18f, pos.y + s * 0.08f)
                    quadraticTo(ctrlX, ctrlY, tipX, tipY)
                }
                drawPath(
                    path = bladePath,
                    color = bladeColor.copy(alpha = remainingAlpha),
                    style = Stroke(width = (s * 0.15f).coerceIn(1.5f, 4.4f), cap = StrokeCap.Round),
                )
            }
        }
    }

    /**
     * Draws the procedural 2D snail at its current arc-length position along the stone crack,
     * complete with a soft pulsing guide ring inviting the child to touch and drag.
     */
    private fun DrawScope.drawProceduralSnail(
        cameraPose: CameraTransition.CameraPose,
        traceState: SnailTraceEngine.TraceState,
        elapsedSec: Float,
        revealAlpha: Float = 1f,
    ) {
        val vis = revealAlpha.coerceIn(0f, 1f)
        if (vis <= 0.01f) return
        val rect = cameraPose.traceRect
        val snailCenter = NUMBER_PATHS.toCanvasOffset(traceState.snailPos, rect)
        val snailScaleMul = if (traceState.arcPath.isTwoDigit) 0.128f else 0.152f
        val sproutPop = if (traceState.grassSproutProgress >= 0.999f) {
            1f
        } else {
            val u = traceState.grassSproutProgress
            0.74f + 0.26f * u + 0.14f * sin(u * PI.toFloat())
        }
        val baseRadius = (min(rect.width, rect.height) * snailScaleMul).coerceIn(18f, 58f) * sproutPop
        val dragBoost = if (traceState.isDragging) 1.08f else 1.0f
        val r = baseRadius * dragBoost * (0.72f + 0.28f * vis)

        // 1. Soft pulsing touch-guide halo ring (prominent when waiting for child's finger)
        if (!traceState.isCompleted && vis > 0.15f && snailCenter.isFinitePoint()) {
            val haloAlphaScale = vis
            val pulse = 0.5f + 0.5f * sin(elapsedSec * 4.4f)
            val ringRadius = r * (1.28f + pulse * 0.36f)
            val haloGradR = safeGradientRadius(ringRadius * 1.25f)
            drawCircle(
                brush = safeRadialGradient(
                    colors = listOf(
                        Color(0x66FFF59D).copy(alpha = (if (traceState.isDragging) 0.36f else 0.52f) * haloAlphaScale),
                        Color(0x00FFF59D),
                    ),
                    center = snailCenter,
                    radius = haloGradR,
                ),
                radius = haloGradR,
                center = snailCenter,
            )
            if (!traceState.isDragging) {
                drawCircle(
                    color = Color(0xFFFFF176).copy(alpha = (0.78f - pulse * 0.42f) * haloAlphaScale),
                    radius = ringRadius,
                    center = snailCenter,
                    style = Stroke(width = (r * 0.14f).coerceIn(2.6f, 6.0f)),
                )

                // Gentle glowing pointer dot pulsing slightly ahead along the path
                val nextGuide = traceState.nextGuidePoint
                if (nextGuide != null) {
                    val nextPx = NUMBER_PATHS.toCanvasOffset(nextGuide, rect)
                    val dirAngle = atan2((nextPx.y - snailCenter.y).toDouble(), (nextPx.x - snailCenter.x).toDouble()).toFloat()
                    val cueDist = r * (1.55f + pulse * 0.28f)
                    val cuePos = Offset(
                        x = snailCenter.x + cos(dirAngle) * cueDist,
                        y = snailCenter.y + sin(dirAngle) * cueDist,
                    )
                    drawCircle(
                        color = Color(0xFFFFF9C4).copy(alpha = 0.72f * haloAlphaScale),
                        radius = (r * 0.20f).coerceIn(3.5f, 9.5f),
                        center = cuePos,
                    )
                }
            }
        }

        // 2. Oriented snail body, eye stalks, and glossy spiral shell with living crawl elongation & shell bob
        val headingDeg = traceState.snailHeadingRad * 180f / PI.toFloat()
        val autoInchWave = sin(traceState.autoCrawlPulseRad)
        val livingStretch = if (traceState.isAutoCrawling) {
            autoInchWave * r * 0.14f
        } else {
            sin(traceState.crawlPhase + elapsedSec * 2.6f) * r * 0.06f
        }
        val bodySlimOffset = if (traceState.isAutoCrawling) {
            -autoInchWave * r * 0.035f
        } else {
            0f
        }
        val shellBobX = if (traceState.isAutoCrawling) {
            sin(traceState.autoCrawlPulseRad - 0.85f) * r * 0.065f
        } else {
            0f
        }
        val shellBobY = if (traceState.isAutoCrawling) {
            cos(traceState.autoCrawlPulseRad - 0.55f) * r * 0.045f
        } else {
            0f
        }

        withTransform({
            translate(left = snailCenter.x, top = snailCenter.y)
            rotate(degrees = headingDeg, pivot = Offset.Zero)
        }) {
            // Soft contact shadow under snail
            drawOval(
                color = Color(0x3E262319),
                topLeft = Offset(-r * 0.96f, -r * 0.58f + r * 0.14f),
                size = Size(r * 1.98f + livingStretch * 0.7f, r * 1.18f),
            )

            // Soft cream-peach crawling foot & head (gently stretches & contracts while creeping)
            drawOval(
                color = Color(0xFFF6D6A4),
                topLeft = Offset(-r * 0.96f, -r * 0.42f - bodySlimOffset * 0.5f),
                size = Size(r * 1.94f + livingStretch, r * 0.84f + bodySlimOffset),
            )
            drawOval(
                color = Color(0xFFD9A96A),
                topLeft = Offset(-r * 0.96f, -r * 0.42f - bodySlimOffset * 0.5f),
                size = Size(r * 1.94f + livingStretch, r * 0.84f + bodySlimOffset),
                style = Stroke(width = (r * 0.07f).coerceIn(1.6f, 3.8f)),
            )

            // Cute eye stalks extending ahead
            val headX = r * 0.86f + livingStretch * 0.65f
            val antTip1 = Offset(headX + r * 0.34f, -r * 0.34f + livingStretch * 0.25f)
            val antTip2 = Offset(headX + r * 0.34f, r * 0.34f - livingStretch * 0.25f)
            val stalkStroke = (r * 0.11f).coerceIn(2.0f, 5.0f)
            drawLine(
                color = Color(0xFFE7BA7B),
                start = Offset(headX, -r * 0.14f),
                end = antTip1,
                strokeWidth = stalkStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFE7BA7B),
                start = Offset(headX, r * 0.14f),
                end = antTip2,
                strokeWidth = stalkStroke,
                cap = StrokeCap.Round,
            )
            val eyeR = (r * 0.17f).coerceIn(3.0f, 7.5f)
            drawCircle(Color.White, radius = eyeR, center = antTip1)
            drawCircle(Color(0xFF2B2118), radius = eyeR * 0.54f, center = antTip1 + Offset(eyeR * 0.22f, 0f))
            drawCircle(Color.White, radius = eyeR, center = antTip2)
            drawCircle(Color(0xFF2B2118), radius = eyeR * 0.54f, center = antTip2 + Offset(eyeR * 0.22f, 0f))

            // Rosy cheeks
            drawCircle(Color(0x88FF7B9C), radius = r * 0.11f, center = Offset(headX - r * 0.04f, -r * 0.22f))
            drawCircle(Color(0x88FF7B9C), radius = r * 0.11f, center = Offset(headX - r * 0.04f, r * 0.22f))

            // Glossy terracotta-amber spiral shell seated slightly back on the body (gentle bobbing rhythm)
            val shellCenter = Offset(-r * 0.16f + shellBobX, shellBobY)
            val shellR = r * 0.66f
            drawCircle(
                brush = safeRadialGradient(
                    colors = listOf(Color(0xFFF6B067), Color(0xFFDF7A35), Color(0xFFA64B1C)),
                    center = shellCenter + Offset(-shellR * 0.22f, -shellR * 0.22f),
                    radius = safeGradientRadius(shellR * 1.2f),
                ),
                radius = shellR,
                center = shellCenter,
            )
            drawCircle(
                color = Color(0xFF7D3411),
                radius = shellR,
                center = shellCenter,
                style = Stroke(width = (r * 0.08f).coerceIn(1.8f, 4.2f)),
            )

            // Procedural logarithmic-style spiral whorl on the shell
            val spiralPath = Path()
            val turns = 26
            for (i in 0..turns) {
                val frac = i / turns.toFloat()
                val angle = frac * (3.6f * PI).toFloat()
                val rad = frac * shellR * 0.74f
                val px = shellCenter.x + cos(angle) * rad
                val py = shellCenter.y + sin(angle) * rad
                if (i == 0) spiralPath.moveTo(px, py) else spiralPath.lineTo(px, py)
            }
            drawPath(
                path = spiralPath,
                color = Color(0xFF8C3B14),
                style = Stroke(width = (r * 0.09f).coerceIn(1.8f, 4.6f), cap = StrokeCap.Round),
            )

            // Glossy top specular shine on shell
            drawOval(
                color = Color(0x70FFF8E7),
                topLeft = Offset(shellCenter.x - shellR * 0.42f, shellCenter.y - shellR * 0.56f),
                size = Size(shellR * 0.52f, shellR * 0.26f),
            )
        }
    }

    /**
     * Wordless visual drag hint for young pre-reading children:
     * Glides a gentle string of luminous pearls + a soft translucent little hand/finger pointer
     * smoothly along the next ~25% of the stroke ahead of the snail on a calm repeating cycle,
     * vanishing immediately the moment the child touches the screen.
     */
    private fun DrawScope.drawWordlessDragGuideHint(
        cameraPose: CameraTransition.CameraPose,
        traceState: SnailTraceEngine.TraceState,
        revealAlpha: Float,
    ) {
        val arcPath = traceState.arcPath
        if (arcPath.segments.isEmpty()) return
        val startProg = traceState.fingerProgressFraction.coerceIn(0f, 0.99f)
        val endProg = (startProg + 0.26f).coerceAtMost(1f)
        val span = endProg - startProg
        if (span < 0.025f) return

        // Slow repeating cycle: 1.75s smooth glide + 0.65s calm pause = 2.40s
        val cycleSec = traceState.guideHintCycleSec % 2.40f
        if (cycleSec > 1.75f) return
        val rawT = (cycleSec / 1.75f).coerceIn(0f, 1f)
        val glideT = rawT * rawT * (3f - 2f * rawT) // smoothstep

        // Fade in gently at start and fade out softly near end of glide
        val envAlpha = when {
            rawT < 0.16f -> (rawT / 0.16f)
            rawT > 0.78f -> ((1f - rawT) / 0.22f)
            else -> 1f
        }.coerceIn(0f, 1f) * revealAlpha.coerceIn(0f, 1f)
        if (envAlpha <= 0.02f) return

        val rect = cameraPose.traceRect
        val minDim = min(rect.width, rect.height)
        val tipProg = startProg + span * glideT

        // 1. Soft trailing luminous pearl beads behind the gliding pointer
        val pearlCount = 5
        for (i in 1..pearlCount) {
            val backT = (glideT - i * 0.13f).coerceAtLeast(0f)
            if (backT <= 0.005f) continue
            val beadProg = startProg + span * backT
            val beadPos = NUMBER_PATHS.toCanvasOffset(arcPath.sampleAt(beadProg).position, rect)
            val beadFade = (1f - i / (pearlCount + 1f)) * envAlpha
            val beadR = (minDim * (0.028f - i * 0.003f)).coerceIn(3f, 8.5f)
            drawCircle(
                color = Color(0xFFFFF59D).copy(alpha = 0.56f * beadFade),
                radius = beadR * 1.45f,
                center = beadPos,
            )
            drawCircle(
                color = Color(0xFFFFFEF2).copy(alpha = 0.85f * beadFade),
                radius = beadR * 0.72f,
                center = beadPos,
            )
        }

        // 2. Soft translucent pointing hand / little finger gliding right at tipProg
        val tipPos = NUMBER_PATHS.toCanvasOffset(arcPath.sampleAt(tipProg).position, rect)
        if (!tipPos.isFinitePoint()) return
        val fingerUnit = (minDim * 0.056f).coerceIn(11f, 22f)
        val tapPulseR = fingerUnit * (0.72f + 0.18f * sin(rawT * PI.toFloat()))
        drawCircle(
            color = Color(0xFFFFF59D).copy(alpha = 0.34f * envAlpha),
            radius = tapPulseR,
            center = tipPos,
        )

        withTransform({
            translate(left = tipPos.x, top = tipPos.y)
            rotate(degrees = -18f, pivot = Offset.Zero)
        }) {
            val fillCol = Color(0xFFFFFCF3).copy(alpha = 0.76f * envAlpha)
            val strokeCol = Color(0xFFD5A055).copy(alpha = 0.78f * envAlpha)
            val outlineW = (fingerUnit * 0.12f).coerceIn(1.5f, 3.0f)

            // Rounded palm tucked just below-right of the fingertip
            drawRoundRect(
                color = fillCol,
                topLeft = Offset(-fingerUnit * 0.42f, fingerUnit * 0.62f),
                size = Size(fingerUnit * 1.24f, fingerUnit * 1.05f),
                cornerRadius = CornerRadius(fingerUnit * 0.46f, fingerUnit * 0.46f),
            )
            drawRoundRect(
                color = strokeCol,
                topLeft = Offset(-fingerUnit * 0.42f, fingerUnit * 0.62f),
                size = Size(fingerUnit * 1.24f, fingerUnit * 1.05f),
                cornerRadius = CornerRadius(fingerUnit * 0.46f, fingerUnit * 0.46f),
                style = Stroke(width = outlineW),
            )
            // Pointing index finger tip landing right on tipPos
            drawRoundRect(
                color = fillCol,
                topLeft = Offset(-fingerUnit * 0.26f, -fingerUnit * 0.12f),
                size = Size(fingerUnit * 0.52f, fingerUnit * 0.96f),
                cornerRadius = CornerRadius(fingerUnit * 0.26f, fingerUnit * 0.26f),
            )
            drawRoundRect(
                color = strokeCol,
                topLeft = Offset(-fingerUnit * 0.26f, -fingerUnit * 0.12f),
                size = Size(fingerUnit * 0.52f, fingerUnit * 0.96f),
                cornerRadius = CornerRadius(fingerUnit * 0.26f, fingerUnit * 0.26f),
                style = Stroke(width = outlineW),
            )
        }
    }

    /**
     * Draws fluttering eaten mini grass leaves and luminous sparkles.
     */
    private fun DrawScope.drawParticles(
        cameraPose: CameraTransition.CameraPose,
        traceState: SnailTraceEngine.TraceState,
    ) {
        val rect = cameraPose.traceRect
        val minDim = min(rect.width, rect.height)
        val leafPalette = listOf(Color(0xFF4CAF50), Color(0xFF76D253), Color(0xFF2E8B37))

        for (leaf in traceState.leafParticles) {
            val pos = NUMBER_PATHS.toCanvasOffset(NormalizedPoint(leaf.x, leaf.y), rect)
            val len = (leaf.sizeNorm * minDim * 1.9f).coerceIn(4f, 16f)
            val color = leafPalette[leaf.colorVariant % leafPalette.size].copy(alpha = leaf.alpha)
            withTransform({
                translate(left = pos.x, top = pos.y)
                rotate(degrees = leaf.rotationRad * 180f / PI.toFloat(), pivot = Offset.Zero)
            }) {
                val leafShape = Path().apply {
                    moveTo(-len * 0.5f, 0f)
                    quadraticTo(0f, -len * 0.42f, len * 0.5f, 0f)
                    quadraticTo(0f, len * 0.36f, -len * 0.5f, 0f)
                    close()
                }
                drawPath(path = leafShape, color = color)
            }
        }

        for (spark in traceState.sparkleParticles) {
            val pos = NUMBER_PATHS.toCanvasOffset(NormalizedPoint(spark.x, spark.y), rect)
            val rad = (spark.radiusNorm * minDim * 1.5f).coerceIn(3f, 13f)
            val col = (if (spark.isGold) Color(0xFFFFF176) else Color(0xFFB9F6CA)).copy(alpha = spark.alpha)
            drawFourPointStar(center = pos, radius = rad, color = col)
        }
    }

    private fun DrawScope.drawFourPointStar(
        center: Offset,
        radius: Float,
        color: Color,
    ) {
        val inner = radius * 0.30f
        val star = Path().apply {
            moveTo(center.x, center.y - radius)
            lineTo(center.x + inner, center.y - inner)
            lineTo(center.x + radius, center.y)
            lineTo(center.x + inner, center.y + inner)
            lineTo(center.x, center.y + radius)
            lineTo(center.x - inner, center.y + inner)
            lineTo(center.x - radius, center.y)
            lineTo(center.x - inner, center.y - inner)
            close()
        }
        drawPath(path = star, color = color)
    }

    private fun buildPathFromSamples(
        points: List<NormalizedPoint>,
        rect: Rect,
    ): Path {
        val path = Path()
        if (points.isEmpty()) return path
        val first = NUMBER_PATHS.toCanvasOffset(points[0], rect)
        path.moveTo(first.x, first.y)
        for (i in 1..points.lastIndex) {
            val pt = NUMBER_PATHS.toCanvasOffset(points[i], rect)
            path.lineTo(pt.x, pt.y)
        }
        return path
    }
}
