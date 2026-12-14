package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.example.model.MeadowDamagePatch
import com.example.model.MeadowPatchKind
import com.example.model.TreeGeometryHelper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// ──────────────────────────────────────────────────────────────────────────────
// Deterministic static specs (zero per-frame randomization -> flicker-free 60fps)
// ──────────────────────────────────────────────────────────────────────────────

private data class WildflowerClusterSpec(
    val worldNormX: Float,
    val worldNormY: Float,
    val scale: Float,
    val isYellow: Boolean,
    val phase: Float,
)

private data class DryPatchSpec(
    val dxFromTree: Float,
    val dyFromGround: Float,
    val rxFrac: Float,
    val ryFrac: Float,
    val crackAngleRad: Float,
)

private data class RainPuddleSpec(
    val worldNormX: Float,
    val worldNormY: Float,
    val rxFrac: Float,
    val ryFrac: Float,
    val ripplePhaseOffset: Float,
)

private data class PebbleSpec(
    val dx: Float,
    val dy: Float,
    val rxPx: Float,
    val ryPx: Float,
    val lightTone: Boolean,
)

private data class MacroBladeSpec(
    val normX: Float,
    val heightFrac: Float,
    val widthPx: Float,
    val leanRad: Float,
    val phase: Float,
    val alphaScale: Float,
    val tintMix: Float,
)

private val WILDFLOWER_SPECS = listOf(
    WildflowerClusterSpec(0.165f, 0.555f, 0.92f, isYellow = false, phase = 0.3f),
    WildflowerClusterSpec(0.245f, 0.605f, 1.05f, isYellow = true, phase = 1.4f),
    WildflowerClusterSpec(0.325f, 0.562f, 0.88f, isYellow = false, phase = 2.5f),
    WildflowerClusterSpec(0.390f, 0.622f, 0.95f, isYellow = true, phase = 3.6f),
    WildflowerClusterSpec(0.618f, 0.618f, 0.96f, isYellow = false, phase = 0.9f),
    WildflowerClusterSpec(0.688f, 0.558f, 0.90f, isYellow = true, phase = 2.1f),
    WildflowerClusterSpec(0.768f, 0.602f, 1.04f, isYellow = false, phase = 3.3f),
    WildflowerClusterSpec(0.842f, 0.558f, 0.92f, isYellow = true, phase = 4.5f),
)

private val DRY_PATCH_SPECS = listOf(
    DryPatchSpec(dxFromTree = -0.135f, dyFromGround = 0.018f, rxFrac = 0.088f, ryFrac = 0.025f, crackAngleRad = -0.22f),
    DryPatchSpec(dxFromTree = 0.145f, dyFromGround = 0.026f, rxFrac = 0.092f, ryFrac = 0.026f, crackAngleRad = 0.18f),
    DryPatchSpec(dxFromTree = -0.055f, dyFromGround = 0.054f, rxFrac = 0.074f, ryFrac = 0.021f, crackAngleRad = 0.10f),
    DryPatchSpec(dxFromTree = 0.068f, dyFromGround = 0.058f, rxFrac = 0.078f, ryFrac = 0.022f, crackAngleRad = -0.14f),
)

private val RAIN_PUDDLE_SPECS = listOf(
    RainPuddleSpec(worldNormX = 0.245f, worldNormY = 0.655f, rxFrac = 0.064f, ryFrac = 0.017f, ripplePhaseOffset = 0.00f),
    RainPuddleSpec(worldNormX = 0.765f, worldNormY = 0.668f, rxFrac = 0.068f, ryFrac = 0.018f, ripplePhaseOffset = 0.37f),
    RainPuddleSpec(worldNormX = 0.655f, worldNormY = 0.768f, rxFrac = 0.054f, ryFrac = 0.015f, ripplePhaseOffset = 0.71f),
)

private val BACK_PEBBLE_SPECS = listOf(
    PebbleSpec(dx = -0.044f, dy = -0.004f, rxPx = 7.5f, ryPx = 4.6f, lightTone = true),
    PebbleSpec(dx = 0.048f, dy = -0.002f, rxPx = 6.5f, ryPx = 4.0f, lightTone = false),
    PebbleSpec(dx = -0.022f, dy = 0.006f, rxPx = 5.0f, ryPx = 3.2f, lightTone = false),
    PebbleSpec(dx = 0.028f, dy = 0.008f, rxPx = 5.8f, ryPx = 3.5f, lightTone = true),
)

private val FRONT_PEBBLE_SPECS = listOf(
    PebbleSpec(dx = -0.036f, dy = 0.013f, rxPx = 6.2f, ryPx = 3.7f, lightTone = true),
    PebbleSpec(dx = 0.038f, dy = 0.015f, rxPx = 7.0f, ryPx = 4.2f, lightTone = false),
    PebbleSpec(dx = 0.006f, dy = 0.019f, rxPx = 4.8f, ryPx = 3.0f, lightTone = true),
)

private val MACRO_GRASS_BLADES = listOf(
    MacroBladeSpec(0.015f, 0.135f, 18f, 0.16f, 0.2f, 0.92f, 0.15f),
    MacroBladeSpec(0.055f, 0.118f, 16f, 0.22f, 1.1f, 0.85f, 0.45f),
    MacroBladeSpec(0.105f, 0.102f, 15f, -0.10f, 2.0f, 0.78f, 0.70f),
    MacroBladeSpec(0.158f, 0.090f, 14f, 0.14f, 2.8f, 0.72f, 0.30f),
    MacroBladeSpec(0.220f, 0.082f, 13f, -0.14f, 0.6f, 0.68f, 0.55f),
    MacroBladeSpec(0.285f, 0.072f, 12f, 0.12f, 1.7f, 0.60f, 0.80f),
    MacroBladeSpec(0.355f, 0.064f, 11f, -0.08f, 3.1f, 0.52f, 0.40f),
    MacroBladeSpec(0.435f, 0.058f, 11f, 0.08f, 4.0f, 0.46f, 0.65f),
    MacroBladeSpec(0.525f, 0.056f, 11f, -0.09f, 4.9f, 0.46f, 0.35f),
    MacroBladeSpec(0.605f, 0.062f, 12f, 0.11f, 1.4f, 0.52f, 0.75f),
    MacroBladeSpec(0.680f, 0.072f, 13f, -0.12f, 2.4f, 0.60f, 0.50f),
    MacroBladeSpec(0.752f, 0.084f, 14f, 0.14f, 3.5f, 0.68f, 0.25f),
    MacroBladeSpec(0.818f, 0.096f, 15f, -0.15f, 0.8f, 0.74f, 0.60f),
    MacroBladeSpec(0.878f, 0.110f, 16f, 0.10f, 1.9f, 0.82f, 0.40f),
    MacroBladeSpec(0.935f, 0.124f, 17f, -0.20f, 2.9f, 0.88f, 0.70f),
    MacroBladeSpec(0.982f, 0.138f, 19f, -0.16f, 3.9f, 0.94f, 0.20f),
)

/**
 * Ground-plane ecological micro-details layer (zIndex = 1.8f, strictly behind KnowledgeTreeCanvas
 * and all creatures/tokens, 100% touch-through). Synchronized 1:1 with vertical pan (`cameraPanY`)
 * and hosted inside the Panorama Overview Scale Container.
 */
@Composable
fun DynamicMeadowGroundLayer(
    treeLevel: Int,
    cameraPanY: Float,
    hiddenHealth: Float,
    weatherProgress: Float,
    dayNightProgress: Float,
    isTreeDead: Boolean,
    isTreeHiddenForRebirth: Boolean,
    isUpperCanopyView: Boolean,
    meadowDamagePatches: List<MeadowDamagePatch>,
    gyroTiltX: Float,
    windStrength: Float = 0.14f,
    windDirection: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val healthNorm = (hiddenHealth / 100f).coerceIn(0f, 1f)
    val dryness = ((0.50f - healthNorm) / 0.50f).coerceIn(0f, 1f)
    val wildflowerAlpha = ((healthNorm - 0.76f) / 0.08f).coerceIn(0f, 1f)
    val rainPuddleAlpha = if (isUpperCanopyView) {
        0f
    } else {
        ((weatherProgress - 0.35f) / 0.22f).coerceIn(0f, 1f)
    }

    val infinite = rememberInfiniteTransition(label = "meadow_ground_motion")
    val windPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "meadow_wind_phase",
    )
    val rippleCycleState = if (rainPuddleAlpha > 0.01f) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "puddle_ripple_cycle",
        )
    } else {
        null
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val w = size.width
        val h = size.height
        val windPhase = windPhaseState.value
        val rippleCycle = rippleCycleState?.value ?: 0f

        fun worldY(normY: Float): Float = h * TreeGeometryHelper.worldToScreenNormY(normY, cameraPanY)

        // Cull completely when the entire meadow ground is panned below the screen (UPPER_CANOPY)
        if (worldY(0.50f) > h + 90f) return@Canvas

        // 1. Tree base ground cluster: expanding canopy shade oval + root soil bed + back pebbles
        if (!isTreeHiddenForRebirth) {
            drawTreeBaseGroundCluster(
                w = w,
                h = h,
                worldY = ::worldY,
                treeLevel = treeLevel,
                isTreeDead = isTreeDead,
                dayNightProgress = dayNightProgress,
                weatherProgress = weatherProgress,
            )
        }

        // 3. Low-health parched straw grass & dry soil streaks around the trunk base (health < 50%)
        if (dryness > 0.01f && !isTreeHiddenForRebirth) {
            drawDrynessGroundPatches(
                w = w,
                h = h,
                worldY = ::worldY,
                dryness = dryness,
                dayNightProgress = dayNightProgress,
            )
        }

        // 4. Dynamic trampled mud patches (soft oval smudges + tiny dirt specks)
        if (meadowDamagePatches.isNotEmpty()) {
            drawTrampledMudPatches(
                w = w,
                h = h,
                worldY = ::worldY,
                patches = meadowDamagePatches,
                dayNightProgress = dayNightProgress,
                weatherProgress = weatherProgress,
            )
        }

        // 5. Soft sky-tinted rain puddles with gentle concentric ripple rings (hidden in UPPER_CANOPY)
        if (rainPuddleAlpha > 0.01f) {
            drawRainPuddles(
                w = w,
                h = h,
                worldY = ::worldY,
                puddleAlpha = rainPuddleAlpha,
                rippleCycle = rippleCycle,
                dayNightProgress = dayNightProgress,
            )
        }

        // 6. Healthy pastel wildflowers on distant grass bands (health >= 80%, suppressed on heavy mud)
        if (wildflowerAlpha > 0.01f && !isTreeDead) {
            drawHealthyWildflowers(
                w = w,
                worldY = ::worldY,
                alpha = wildflowerAlpha,
                windPhase = windPhase,
                windStrength = windStrength,
                windDirection = windDirection,
                dayNightProgress = dayNightProgress,
                patches = meadowDamagePatches,
            )
        }
    }
}

/**
 * Trunk-base front grass tufts, tiny sprout clovers, pebbles, and Lv 12–16 translucent canopy
 * sunbeams (zIndex = 3.05f, right in front of KnowledgeTreeCanvas so the tree looks genuinely
 * rooted into the earth, still behind mushrooms, shadows, and animals; 100% touch-through).
 */
@Composable
fun DynamicMeadowRootForegroundLayer(
    treeLevel: Int,
    cameraPanY: Float,
    weatherProgress: Float,
    dayNightProgress: Float,
    isTreeDead: Boolean,
    isTreeHiddenForRebirth: Boolean,
    gyroTiltX: Float,
    windStrength: Float = 0.14f,
    windDirection: Float = 1f,
    modifier: Modifier = Modifier,
) {
    if (isTreeHiddenForRebirth) return

    val infinite = rememberInfiniteTransition(label = "root_accent_motion")
    val swayPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "root_tuft_sway",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val w = size.width
        val h = size.height
        val swayPhase = swayPhaseState.value

        fun worldY(normY: Float): Float = h * TreeGeometryHelper.worldToScreenNormY(normY, cameraPanY)

        val baseX = w * TreeGeometryHelper.TREE_CENTER_X
        val baseY = worldY(TreeGeometryHelper.TREE_GROUND_Y)

        // 1. Lv 12–16 Ancient Tree translucent diagonal sunbeams from overhead canopy
        if (treeLevel >= 12 && !isTreeDead && dayNightProgress < 0.58f) {
            val levelStrength = ((treeLevel - 11) / 5f).coerceIn(0.4f, 1f)
            val sunVisibility = (1f - dayNightProgress / 0.58f).coerceIn(0f, 1f) *
                (1f - weatherProgress * 0.65f).coerceIn(0.2f, 1f)
            val shimmer = 0.88f + 0.12f * sin(swayPhase * 0.7f)
            val beamAlpha = (0.085f + 0.032f * levelStrength) * sunVisibility * shimmer
            if (beamAlpha > 0.01f) {
                val beamColor = Color(0xFFFFF7C6)
                val rays = listOf(
                    Triple(0.30f, 0.44f, 0.082f),
                    Triple(0.45f, 0.57f, 0.095f),
                    Triple(0.60f, 0.71f, 0.072f),
                )
                rays.forEachIndexed { idx, (topXFrac, botXFrac, widthFrac) ->
                    val topY = worldY(0.18f)
                    val botY = worldY(0.73f + (idx % 2) * 0.02f)
                    val topW = w * widthFrac * 0.72f
                    val botW = w * widthFrac * 1.25f
                    val tx = w * topXFrac + gyroTiltX * 8f
                    val bx = w * botXFrac + gyroTiltX * 4f
                    val rayPath = Path().apply {
                        moveTo(tx - topW * 0.5f, topY)
                        lineTo(tx + topW * 0.5f, topY)
                        lineTo(bx + botW * 0.5f, botY)
                        lineTo(bx - botW * 0.5f, botY)
                        close()
                    }
                    drawPath(
                        path = rayPath,
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to beamColor.copy(alpha = 0f),
                                0.25f to beamColor.copy(alpha = beamAlpha),
                                0.75f to beamColor.copy(alpha = beamAlpha * 0.62f),
                                1.00f to beamColor.copy(alpha = 0f),
                            ),
                            startY = topY,
                            endY = botY,
                        ),
                    )
                }
            }
        }

        // Cull front ground tufts if baseY is completely below viewport
        if (baseY > h + 80f) return@Canvas

        val grassFrontColor = lerp(
            lerp(Color(0xFF56BE49), Color(0xFF215230), dayNightProgress),
            Color(0xFF479D55),
            weatherProgress * 0.30f,
        )
        val grassHighlight = lerp(Color(0xFF83DF63), Color(0xFF2E6B3E), dayNightProgress)
        val pebbleLight = lerp(Color(0xFFCBC4B2), Color(0xFF5A636E), dayNightProgress)
        val pebbleDark = lerp(Color(0xFFA79D89), Color(0xFF434C56), dayNightProgress)

        val windGustBoost = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)
        val windBiasX = windDirection * windGustBoost * 5.5f

        if (treeLevel <= 3) {
            // Lv 1–3 Sprout: tiny front clovers & 2–3 delicate soft pebbles cradling the sprout mound
            val cloverOffsets = listOf(-0.042f to 0.009f, 0.036f to 0.011f, -0.014f to 0.018f)
            cloverOffsets.forEachIndexed { idx, (dx, dy) ->
                val cx = baseX + w * dx
                val cy = baseY + h * dy
                val sway = sin(swayPhase + idx * 1.4f) * (2.2f + windGustBoost * 2.5f) + gyroTiltX * 1.5f + windBiasX * 0.65f
                drawCloverSprig(
                    origin = Offset(cx, cy),
                    swayX = sway,
                    scale = 0.85f + (idx % 2) * 0.22f,
                    leafColor = if (idx % 2 == 0) grassHighlight else grassFrontColor,
                )
            }
            FRONT_PEBBLE_SPECS.take(2).forEach { p ->
                val px = baseX + w * p.dx * 0.85f
                val py = baseY + h * p.dy * 0.9f
                drawOval(
                    color = if (p.lightTone) pebbleLight else pebbleDark,
                    topLeft = Offset(px - p.rxPx * 0.85f, py - p.ryPx * 0.85f),
                    size = Size(p.rxPx * 1.7f, p.ryPx * 1.7f),
                )
            }
        } else {
            // Lv 4–16 Sapling -> Ancient Tree: soft front grass tufts hugging the roots + smooth pebbles
            val rootSpread = (0.85f + ((treeLevel - 4) / 12f).coerceIn(0f, 1f) * 0.65f)
            val tufts = listOf(
                Triple(-0.056f * rootSpread, 0.004f, 0.95f),
                Triple(-0.022f * rootSpread, 0.012f, 0.78f),
                Triple(0.024f * rootSpread, 0.011f, 0.82f),
                Triple(0.058f * rootSpread, 0.003f, 0.98f),
            )
            tufts.forEachIndexed { idx, (dx, dy, sc) ->
                val sway = sin(swayPhase + idx * 1.15f) * (3.0f + windGustBoost * 3.4f) + gyroTiltX * 2.0f + windBiasX
                drawSoftGrassTuft(
                    base = Offset(baseX + w * dx, baseY + h * dy),
                    scale = sc * (0.90f + 0.20f * rootSpread),
                    swayX = sway,
                    primaryColor = grassFrontColor,
                    tipColor = grassHighlight,
                )
            }
            FRONT_PEBBLE_SPECS.forEach { p ->
                val px = baseX + w * p.dx * rootSpread
                val py = baseY + h * p.dy
                drawOval(
                    color = Color(0x221E331D),
                    topLeft = Offset(px - p.rxPx * 1.05f, py - p.ryPx * 0.15f),
                    size = Size(p.rxPx * 2.1f, p.ryPx * 0.95f),
                )
                drawOval(
                    color = if (p.lightTone) pebbleLight else pebbleDark,
                    topLeft = Offset(px - p.rxPx, py - p.ryPx),
                    size = Size(p.rxPx * 2f, p.ryPx * 2f),
                )
            }
        }
    }
}

/**
 * Lv 1–3 Macro close-up foreground grass blades along the bottom Home-bar safety buffer
 * (`screenNormY > 0.85f`). Confirmed style: soft translucent swaying grass blades, completely
 * touch-through, fading and shrinking smoothly to 0 by Lv 6+ and hidden during Upper Canopy
 * or Panorama Overview.
 */
@Composable
fun MacroForegroundGrassLayer(
    treeLevel: Int,
    cameraPanY: Float,
    dayNightProgress: Float,
    weatherProgress: Float,
    gyroTiltX: Float,
    visibilityAlpha: Float,
    windStrength: Float = 0.14f,
    windDirection: Float = 1f,
    modifier: Modifier = Modifier,
) {
    // Full macro framing at Lv 1–3 -> gentle transition at Lv 4–5 -> completely gone at Lv 6+
    val levelMacroFactor = when {
        treeLevel <= 3 -> 1.0f
        treeLevel == 4 -> 0.58f
        treeLevel == 5 -> 0.26f
        else -> 0.0f
    }
    val panFade = (1f - (cameraPanY / 0.16f).coerceIn(0f, 1f))
    val effectiveMacro = (levelMacroFactor * panFade * visibilityAlpha).coerceIn(0f, 1f)
    if (effectiveMacro <= 0.01f) return

    val infinite = rememberInfiniteTransition(label = "macro_grass_sway")
    val windPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "macro_wind",
    )
    val bladePath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val w = size.width
        val h = size.height
        val windPhase = windPhaseState.value

        val heightScale = 0.55f + 0.45f * effectiveMacro
        val baseDark = lerp(
            lerp(Color(0xFF3FA642), Color(0xFF173D25), dayNightProgress),
            Color(0xFF3A8F4D),
            weatherProgress * 0.30f,
        )
        val baseLight = lerp(
            lerp(Color(0xFF79DC5D), Color(0xFF285F39), dayNightProgress),
            Color(0xFF60B26C),
            weatherProgress * 0.28f,
        )

        // Subtle soft ground-edge mist band in the bottom buffer zone (y > 0.90f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    baseDark.copy(alpha = 0.18f * effectiveMacro),
                ),
                startY = h * 0.89f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.89f),
            size = Size(w, h * 0.11f),
        )

        val gustBoost = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)
        MACRO_GRASS_BLADES.forEach { blade ->
            val bx = w * blade.normX
            val by = h + 6f
            // Strictly capped inside screenNormY > 0.85f (blade tip never rises above 0.855 * h)
            val bladeH = (h * blade.heightFrac * heightScale).coerceAtMost(h * 0.145f)
            val sway = sin(windPhase + blade.phase) * (bladeH * (0.14f + gustBoost * 0.18f)) +
                gyroTiltX * 7f + windDirection * gustBoost * (bladeH * 0.34f)
            val tipX = bx + sin(blade.leanRad) * bladeH * 0.55f + sway
            val tipY = by - bladeH
            val ctrlX = bx + (tipX - bx) * 0.38f
            val ctrlY = by - bladeH * 0.56f
            val halfW = blade.widthPx * (0.65f + 0.35f * effectiveMacro)

            bladePath.reset()
            bladePath.moveTo(bx - halfW * 0.5f, by)
            bladePath.quadraticTo(ctrlX - halfW * 0.24f, ctrlY, tipX, tipY)
            bladePath.quadraticTo(ctrlX + halfW * 0.24f, ctrlY, bx + halfW * 0.5f, by)
            bladePath.close()

            val bladeColor = lerp(baseDark, baseLight, blade.tintMix)
            val bladeAlpha = (0.30f + 0.16f * blade.alphaScale) * effectiveMacro
            drawPath(
                path = bladePath,
                color = bladeColor.copy(alpha = bladeAlpha),
            )
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// Private flat-2D lineless Canvas drawing helpers
// ──────────────────────────────────────────────────────────────────────────────

private fun DrawScope.drawTreeBaseGroundCluster(
    w: Float,
    h: Float,
    worldY: (Float) -> Float,
    treeLevel: Int,
    isTreeDead: Boolean,
    dayNightProgress: Float,
    weatherProgress: Float,
) {
    val cx = w * TreeGeometryHelper.TREE_CENTER_X
    val cy = worldY(TreeGeometryHelper.TREE_GROUND_Y)

    // 1. Progressive soft oval canopy shadow under the tree (expands from Lv 4 -> Lv 16)
    val shadowLevelT = ((treeLevel - 1) / 15f).coerceIn(0f, 1f)
    val shadowRx = w * (0.068f + shadowLevelT * 0.185f)
    val shadowRy = h * (0.017f + shadowLevelT * 0.036f)
    val shadeAlpha = (if (isTreeDead) 0.11f else 0.17f + shadowLevelT * 0.10f) *
        (1f - dayNightProgress * 0.35f) *
        (1f - weatherProgress * 0.25f)
    val shadeColor = lerp(Color(0xFF1F5428), Color(0xFF0A1C14), dayNightProgress)
    val shadowCenter = Offset(cx, cy + shadowRy * 0.18f)
    if (shadowCenter.isFinitePoint()) {
        drawOval(
            brush = safeRadialGradient(
                colors = listOf(
                    shadeColor.copy(alpha = shadeAlpha),
                    shadeColor.copy(alpha = shadeAlpha * 0.48f),
                    Color.Transparent,
                ),
                center = shadowCenter,
                radius = safeGradientRadius(shadowRx),
            ),
            topLeft = Offset(cx - shadowRx, cy - shadowRy * 0.65f),
            size = Size(shadowRx * 2f, shadowRy * 1.9f),
        )
    }

    // 2. Warm damp soil mound (Lv 1–3) or root-hugging earth bed (Lv 4–16)
    val earthDark = lerp(Color(0xFF7B563A), Color(0xFF33261E), dayNightProgress)
    val earthWarm = lerp(Color(0xFF9C724E), Color(0xFF453428), dayNightProgress)
    val pebbleLight = lerp(Color(0xFFCCC4B0), Color(0xFF5A636E), dayNightProgress)
    val pebbleDark = lerp(Color(0xFFA99F8B), Color(0xFF424B54), dayNightProgress)

    if (treeLevel <= 3) {
        val moundRx = w * 0.064f
        val moundRy = h * 0.022f
        val moundCenter = Offset(cx, cy + moundRy * 0.12f)
        if (moundCenter.isFinitePoint()) {
            drawOval(
                brush = safeRadialGradient(
                    colors = listOf(
                        earthWarm.copy(alpha = 0.84f),
                        earthDark.copy(alpha = 0.68f),
                        earthDark.copy(alpha = 0f),
                    ),
                    center = moundCenter,
                    radius = safeGradientRadius(moundRx),
                ),
                topLeft = Offset(cx - moundRx, cy - moundRy * 0.72f),
                size = Size(moundRx * 2f, moundRy * 1.65f),
            )
        }
        // Soft damp highlight rim on top of the sprout mound
        drawOval(
            color = earthWarm.copy(alpha = 0.42f),
            topLeft = Offset(cx - moundRx * 0.56f, cy - moundRy * 0.42f),
            size = Size(moundRx * 1.12f, moundRy * 0.62f),
        )
        BACK_PEBBLE_SPECS.forEach { p ->
            val px = cx + w * p.dx * 0.92f
            val py = cy + h * p.dy
            drawOval(
                color = if (p.lightTone) pebbleLight else pebbleDark,
                topLeft = Offset(px - p.rxPx * 0.85f, py - p.ryPx * 0.85f),
                size = Size(p.rxPx * 1.7f, p.ryPx * 1.7f),
            )
        }
    } else {
        val rootT = ((treeLevel - 4) / 12f).coerceIn(0f, 1f)
        val bedRx = w * (0.072f + rootT * 0.056f)
        val bedRy = h * (0.022f + rootT * 0.015f)
        val bedCenter = Offset(cx, cy + bedRy * 0.15f)
        if (bedCenter.isFinitePoint()) {
            drawOval(
                brush = safeRadialGradient(
                    colors = listOf(
                        earthDark.copy(alpha = 0.62f),
                        earthWarm.copy(alpha = 0.36f),
                        Color.Transparent,
                    ),
                    center = bedCenter,
                    radius = safeGradientRadius(bedRx),
                ),
                topLeft = Offset(cx - bedRx, cy - bedRy * 0.65f),
                size = Size(bedRx * 2f, bedRy * 1.70f),
            )
        }
        BACK_PEBBLE_SPECS.forEach { p ->
            val spread = 1.0f + rootT * 0.55f
            val px = cx + w * p.dx * spread
            val py = cy + h * p.dy
            drawOval(
                color = if (p.lightTone) pebbleLight else pebbleDark,
                topLeft = Offset(px - p.rxPx, py - p.ryPx),
                size = Size(p.rxPx * 2f, p.ryPx * 2f),
            )
        }
    }
}

private fun DrawScope.drawDrynessGroundPatches(
    w: Float,
    h: Float,
    worldY: (Float) -> Float,
    dryness: Float,
    dayNightProgress: Float,
) {
    val strawFill = lerp(Color(0xFFDDC87A), Color(0xFF5D5739), dayNightProgress)
    val crackColor = lerp(Color(0xFFA98C5A), Color(0xFF473E2D), dayNightProgress)
    val cxBase = w * TreeGeometryHelper.TREE_CENTER_X

    DRY_PATCH_SPECS.forEach { spec ->
        val px = cxBase + w * spec.dxFromTree
        val py = worldY(TreeGeometryHelper.TREE_GROUND_Y + spec.dyFromGround)
        val rx = w * spec.rxFrac
        val ry = h * spec.ryFrac

        val patchCenter = Offset(px, py)
        if (!patchCenter.isFinitePoint()) return@forEach
        drawOval(
            brush = safeRadialGradient(
                colors = listOf(
                    strawFill.copy(alpha = 0.42f * dryness),
                    strawFill.copy(alpha = 0.18f * dryness),
                    Color.Transparent,
                ),
                center = patchCenter,
                radius = safeGradientRadius(rx),
            ),
            topLeft = Offset(px - rx, py - ry),
            size = Size(rx * 2f, ry * 2f),
        )

        // Subtle dry earth hairline crack wisps inside the parched patch
        val cosA = cos(spec.crackAngleRad)
        val sinA = sin(spec.crackAngleRad)
        val len = rx * 0.48f
        val start = Offset(px - cosA * len * 0.5f, py - sinA * len * 0.35f)
        val mid = Offset(px + cosA * len * 0.1f, py + ry * 0.16f)
        val end = Offset(px + cosA * len * 0.55f, py + sinA * len * 0.30f)
        val crackAlpha = 0.30f * dryness
        drawLine(crackColor.copy(alpha = crackAlpha), start, mid, strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawLine(crackColor.copy(alpha = crackAlpha * 0.85f), mid, end, strokeWidth = 1.7f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawTrampledMudPatches(
    w: Float,
    h: Float,
    worldY: (Float) -> Float,
    patches: List<MeadowDamagePatch>,
    dayNightProgress: Float,
    weatherProgress: Float,
) {
    val mudCore = lerp(
        lerp(Color(0xFF7D593A), Color(0xFF32251C), dayNightProgress),
        Color(0xFF634832),
        weatherProgress * 0.40f,
    )
    val mudOuter = lerp(
        lerp(Color(0xFF9F7A52), Color(0xFF423225), dayNightProgress),
        Color(0xFF7D6145),
        weatherProgress * 0.35f,
    )
    val dirtSpeck = lerp(Color(0xFF624229), Color(0xFF251A13), dayNightProgress)

    patches.forEach { patch ->
        if (patch.kind != MeadowPatchKind.TRAMPLED_MUD) return@forEach
        val intensity = patch.intensity.coerceIn(0f, 1f)
        if (intensity <= 0.02f) return@forEach

        val px = w * patch.worldNormX
        val py = worldY(patch.worldNormY)
        val rx = w * patch.radiusNorm * (0.76f + 0.24f * intensity)
        val ry = rx * 0.42f

        val mudCenter = Offset(px, py)
        if (!mudCenter.isFinitePoint()) return@forEach
        // Soft layered oval mud smudge (zero harsh edges or dark outlines)
        drawOval(
            brush = safeRadialGradient(
                colors = listOf(
                    mudCore.copy(alpha = 0.64f * intensity),
                    mudOuter.copy(alpha = 0.38f * intensity),
                    Color.Transparent,
                ),
                center = mudCenter,
                radius = safeGradientRadius(rx),
            ),
            topLeft = Offset(px - rx, py - ry),
            size = Size(rx * 2f, ry * 2f),
        )
        drawOval(
            color = mudCore.copy(alpha = 0.26f * intensity),
            topLeft = Offset(px - rx * 0.58f, py - ry * 0.48f),
            size = Size(rx * 1.16f, ry * 0.96f),
        )

        // Tiny deterministic dirt specks scattered around the soft mud smudge
        val seed = abs(patch.id.hashCode())
        for (i in 0 until 7) {
            val angle = ((seed * 31 + i * 97) % 360) * (PI / 180.0)
            val radial = 0.32f + (((seed + i * 43) % 100) / 100f) * 0.62f
            val sx = px + cos(angle).toFloat() * rx * radial
            val sy = py + sin(angle).toFloat() * ry * radial
            val speckR = 1.9f + ((seed + i * 17) % 3) * 0.95f
            drawCircle(
                color = dirtSpeck.copy(alpha = (0.48f + (i % 2) * 0.14f) * intensity),
                radius = speckR,
                center = Offset(sx, sy),
            )
        }
    }
}

private fun DrawScope.drawRainPuddles(
    w: Float,
    h: Float,
    worldY: (Float) -> Float,
    puddleAlpha: Float,
    rippleCycle: Float,
    dayNightProgress: Float,
) {
    val skyPuddle = lerp(Color(0xFF9AD9F7), Color(0xFF2F5478), dayNightProgress)
    val skyHighlight = lerp(Color(0xFFDDF4FF), Color(0xFF6B99C4), dayNightProgress)
    val rippleColor = lerp(Color.White, Color(0xFF9EC7EB), dayNightProgress)

    RAIN_PUDDLE_SPECS.forEach { puddle ->
        val px = w * puddle.worldNormX
        val py = worldY(puddle.worldNormY)
        val rx = w * puddle.rxFrac
        val ry = h * puddle.ryFrac

        val puddleCenter = Offset(px, py)
        if (!puddleCenter.isFinitePoint()) return@forEach
        // Flat sky-tinted translucent puddle body
        drawOval(
            brush = safeRadialGradient(
                colors = listOf(
                    skyHighlight.copy(alpha = 0.46f * puddleAlpha),
                    skyPuddle.copy(alpha = 0.36f * puddleAlpha),
                    skyPuddle.copy(alpha = 0f),
                ),
                center = puddleCenter,
                radius = safeGradientRadius(rx),
            ),
            topLeft = Offset(px - rx, py - ry),
            size = Size(rx * 2f, ry * 2f),
        )

        // Subtle curved sheen glint
        drawOval(
            color = skyHighlight.copy(alpha = 0.34f * puddleAlpha),
            topLeft = Offset(px - rx * 0.46f, py - ry * 0.40f),
            size = Size(rx * 0.72f, ry * 0.46f),
        )

        // Two staggered gentle concentric raindrop ripple rings
        for (ringIdx in 0..1) {
            val t = (rippleCycle + puddle.ripplePhaseOffset + ringIdx * 0.5f) % 1f
            val ringAlpha = (1f - t) * 0.48f * puddleAlpha
            if (ringAlpha > 0.02f) {
                val rScale = 0.16f + t * 0.70f
                val ringOffsetX = if (ringIdx == 0) -rx * 0.14f else rx * 0.18f
                val ringOffsetY = if (ringIdx == 0) ry * 0.06f else -ry * 0.08f
                drawOval(
                    color = rippleColor.copy(alpha = ringAlpha),
                    topLeft = Offset(px + ringOffsetX - rx * rScale, py + ringOffsetY - ry * rScale),
                    size = Size(rx * 2f * rScale, ry * 2f * rScale),
                    style = Stroke(width = 1.6f),
                )
            }
        }
    }
}

private fun DrawScope.drawHealthyWildflowers(
    w: Float,
    worldY: (Float) -> Float,
    alpha: Float,
    windPhase: Float,
    windStrength: Float,
    windDirection: Float,
    dayNightProgress: Float,
    patches: List<MeadowDamagePatch>,
) {
    val stemColor = lerp(Color(0xFF47A641), Color(0xFF1F4E2C), dayNightProgress)
    val petalWhite = lerp(Color(0xFFFFFDF4), Color(0xFF9EB5C9), dayNightProgress)
    val petalYellow = lerp(Color(0xFFFFE57A), Color(0xFF8E8855), dayNightProgress)
    val centerGold = lerp(Color(0xFFFFB74D), Color(0xFF7A6338), dayNightProgress)
    val gustBoost = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)

    WILDFLOWER_SPECS.forEach { flower ->
        // Suppress wildflowers where heavy trampled mud currently sits
        val mudSuppression = patches.maxOfOrNull { p ->
            val dist = hypot(flower.worldNormX - p.worldNormX, (flower.worldNormY - p.worldNormY) * 1.4f)
            if (dist < p.radiusNorm * 1.65f) p.intensity else 0f
        } ?: 0f
        val localAlpha = (alpha * (1f - mudSuppression * 1.35f)).coerceIn(0f, 1f)
        if (localAlpha <= 0.02f) return@forEach

        val fx = w * flower.worldNormX
        val fy = worldY(flower.worldNormY)
        val sway = sin(windPhase + flower.phase) * (2.2f + gustBoost * 2.4f) + windDirection * gustBoost * 3.8f
        val stemH = 9.5f * flower.scale
        val head = Offset(fx + sway, fy - stemH)

        // Delicate lineless stem + 2 tiny side petals/buds
        drawLine(
            color = stemColor.copy(alpha = 0.72f * localAlpha),
            start = Offset(fx, fy),
            end = head,
            strokeWidth = 2.0f * flower.scale,
            cap = StrokeCap.Round,
        )
        val petalCol = (if (flower.isYellow) petalYellow else petalWhite).copy(alpha = 0.90f * localAlpha)
        val petalR = 2.9f * flower.scale
        for (p in 0 until 4) {
            val ang = p * (PI / 2.0) + flower.phase * 0.25
            drawCircle(
                color = petalCol,
                radius = petalR,
                center = Offset(
                    head.x + cos(ang).toFloat() * petalR * 0.95f,
                    head.y + sin(ang).toFloat() * petalR * 0.95f,
                ),
            )
        }
        drawCircle(
            color = centerGold.copy(alpha = 0.92f * localAlpha),
            radius = 1.9f * flower.scale,
            center = head,
        )
        // Companion tiny bud beside main blossom
        val bud = Offset(fx + 7.5f * flower.scale + sway * 0.7f, fy - stemH * 0.62f)
        drawCircle(color = petalCol.copy(alpha = 0.78f * localAlpha), radius = 2.4f * flower.scale, center = bud)
    }
}

private fun DrawScope.drawCloverSprig(
    origin: Offset,
    swayX: Float,
    scale: Float,
    leafColor: Color,
) {
    val top = Offset(origin.x + swayX, origin.y - 9f * scale)
    drawLine(
        color = leafColor.copy(alpha = 0.85f),
        start = origin,
        end = top,
        strokeWidth = 2.0f * scale,
        cap = StrokeCap.Round,
    )
    val leafR = 3.4f * scale
    drawCircle(leafColor.copy(alpha = 0.92f), leafR, Offset(top.x - leafR * 0.85f, top.y - leafR * 0.1f))
    drawCircle(leafColor.copy(alpha = 0.92f), leafR, Offset(top.x + leafR * 0.85f, top.y - leafR * 0.1f))
    drawCircle(leafColor.copy(alpha = 0.95f), leafR, Offset(top.x, top.y - leafR * 1.05f))
}

private fun DrawScope.drawSoftGrassTuft(
    base: Offset,
    scale: Float,
    swayX: Float,
    primaryColor: Color,
    tipColor: Color,
) {
    val blades = listOf(
        Triple(-7.5f, 15f, -0.45f),
        Triple(-1.5f, 20f, -0.10f),
        Triple(4.5f, 17f, 0.28f),
        Triple(8.5f, 12.5f, 0.55f),
    )
    blades.forEachIndexed { idx, (dx, bh, lean) ->
        val hScaled = bh * scale
        val sx = base.x + dx * scale
        val sy = base.y
        val tipX = sx + lean * hScaled * 0.7f + swayX * (0.75f + idx * 0.08f)
        val tipY = sy - hScaled
        val halfW = (3.4f - idx * 0.25f) * scale
        val path = Path().apply {
            moveTo(sx - halfW * 0.5f, sy)
            quadraticTo((sx + tipX) * 0.5f - halfW * 0.2f, sy - hScaled * 0.55f, tipX, tipY)
            quadraticTo((sx + tipX) * 0.5f + halfW * 0.2f, sy - hScaled * 0.55f, sx + halfW * 0.5f, sy)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(tipColor.copy(alpha = 0.92f), primaryColor.copy(alpha = 0.95f)),
                startY = tipY,
                endY = sy,
            ),
        )
    }
}
