package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ActiveBug
import com.example.model.BugDepthLayer
import com.example.model.EntityWorldScaleConfig
import com.example.model.NightFireflyEngine
import com.example.model.insect.InsectCanvasController
import com.example.model.insect.InsectSpriteCatalog
import com.example.model.NightFlashlightState
import com.example.model.RainMelodyCloud
import com.example.model.RainMelodyState
import com.example.model.SpeciesId
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SkyBlue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private val LitCloudGlowColors = listOf(
    Color(0xFFFFD54F),
    Color(0xFF4FC3F7),
    Color(0xFF81C784),
    Color(0xFFBA68C8),
)

/**
 * Renders the 4 interactive sky clouds for "Giai Điệu Gọi Mưa" (active health recovery)
 * plus the celebratory Rainbow Rain toast when all 4 clouds are tapped in ascending order.
 */
@Composable
fun RainMelodyCloudsOverlay(
    state: RainMelodyState,
    screenWidthPx: Float,
    screenHeightPx: Float,
    onTapCloud: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val infinite = rememberInfiniteTransition(label = "rain_melody_float")
    val bobPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cloud_bob",
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Soft sky hint chip while clouds await ascending taps
        if (state.clouds.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, SkyBlue.copy(alpha = 0.85f)),
                    shadowElevation = 3.dp,
                    modifier = Modifier.testTag("rain_melody_hint_badge"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = SkyBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.rain_melody_hint),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForestInk,
                        )
                    }
                }
            }
        }

        val cloudW = 86.dp
        val cloudH = 62.dp
        val cloudWPx = with(density) { cloudW.toPx() }
        val cloudHPx = with(density) { cloudH.toPx() }

        val minCloudTopPx = with(density) { 46.dp.toPx() }.roundToInt()
        state.clouds.forEachIndexed { idx, cloud ->
            val bobY = sin(bobPhase + idx * 1.4f) * 5.5f
            val shakeX = if (cloud.shakeSec > 0f) sin(cloud.shakeSec * 46f) * 9f else 0f
            val px = (cloud.normX * screenWidthPx - cloudWPx * 0.5f + shakeX)
                .roundToInt()
                .coerceIn(6, (screenWidthPx - cloudWPx - 6f).roundToInt().coerceAtLeast(6))
            val py = (cloud.normY * screenHeightPx - cloudHPx * 0.5f + bobY)
                .roundToInt()
                .coerceAtLeast(minCloudTopPx)

            RainMelodyCloudItem(
                cloud = cloud,
                index = idx,
                onTap = { onTapCloud(cloud.uid) },
                modifier = Modifier
                    .offset { IntOffset(px, py) }
                    .size(width = cloudW, height = cloudH),
            )
        }

        // Rainbow Rain celebration banner (+25 HP)
        AnimatedVisibility(
            visible = state.completionBannerSec > 0f,
            enter = fadeIn() + scaleIn(initialScale = 0.86f),
            exit = fadeOut() + scaleOut(targetScale = 0.92f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 8.dp),
        ) {
            Surface(
                color = Color(0xFF4A148C).copy(alpha = 0.92f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.5.dp, Color(0xFFFFD54F)),
                shadowElevation = 8.dp,
                modifier = Modifier.testTag("rain_melody_rainbow_toast"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = Color(0xFF80DEEA),
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.rain_melody_rainbow_toast),
                        fontFamily = Baloo2FontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RainMelodyCloudItem(
    cloud: RainMelodyCloud,
    index: Int,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glowColor = if (cloud.isLit) {
        LitCloudGlowColors[cloud.litOrderIndex.coerceIn(0, LitCloudGlowColors.lastIndex)]
    } else {
        SkyBlue
    }
    val cdText = stringResource(R.string.cd_rain_melody_cloud, cloud.displayLabel)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .semantics { contentDescription = cdText }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onTap,
            )
            .testTag("rain_melody_cloud_$index"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!size.isSafeCanvasSize()) return@Canvas
            val w = size.width
            val h = size.height
            val cy = h * 0.54f
            if (cloud.isLit) {
                val glowR = safeGradientRadius(w * 0.62f)
                drawCircle(
                    brush = safeRadialGradient(
                        colors = listOf(
                            glowColor.copy(alpha = 0.62f),
                            glowColor.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.5f, cy),
                        radius = glowR,
                    ),
                    radius = glowR,
                    center = Offset(w * 0.5f, cy),
                )
            }
            val bodyColor = if (cloud.isLit) Color(0xFFFFFDE7) else Color.White.copy(alpha = 0.96f)
            val rimColor = if (cloud.isLit) glowColor else Color(0xFF90CAF9)

            // Fluffy multi-lobe cloud silhouette
            val rCenter = h * 0.34f
            val rSide = h * 0.27f
            drawCircle(rimColor, rCenter + 3f, Offset(w * 0.50f, cy - h * 0.08f))
            drawCircle(rimColor, rSide + 3f, Offset(w * 0.27f, cy + h * 0.04f))
            drawCircle(rimColor, rSide + 3f, Offset(w * 0.73f, cy + h * 0.04f))
            drawCircle(rimColor, rSide * 0.85f + 3f, Offset(w * 0.42f, cy + h * 0.12f))
            drawCircle(rimColor, rSide * 0.85f + 3f, Offset(w * 0.58f, cy + h * 0.12f))

            drawCircle(bodyColor, rCenter, Offset(w * 0.50f, cy - h * 0.08f))
            drawCircle(bodyColor, rSide, Offset(w * 0.27f, cy + h * 0.04f))
            drawCircle(bodyColor, rSide, Offset(w * 0.73f, cy + h * 0.04f))
            drawCircle(bodyColor, rSide * 0.85f, Offset(w * 0.42f, cy + h * 0.12f))
            drawCircle(bodyColor, rSide * 0.85f, Offset(w * 0.58f, cy + h * 0.12f))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Text(
                text = cloud.displayLabel,
                fontFamily = Baloo2FontFamily,
                fontSize = if (cloud.displayLabel.length >= 4) 15.sp else 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (cloud.isLit) HoneyOrange else ForestInk,
            )
            if (cloud.isLit) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = LeafGreen,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

private fun projectWorldPointToScreen(
    normX: Float,
    normY: Float,
    widthPx: Float,
    heightPx: Float,
    cameraPanY: Float,
    overviewScale: Float,
    duelZoom: Float,
    duelPivotY: Float,
): Offset {
    val baseX = normX * widthPx
    val baseY = TreeGeometryHelper.worldToScreenNormY(normY, cameraPanY) * heightPx
    val ovX = TreeGeometryHelper.TREE_CENTER_X * widthPx +
        (baseX - TreeGeometryHelper.TREE_CENTER_X * widthPx) * overviewScale
    val ovY = TreeGeometryHelper.PANORAMA_PIVOT_Y * heightPx +
        (baseY - TreeGeometryHelper.PANORAMA_PIVOT_Y * heightPx) * overviewScale
    val finalX = TreeGeometryHelper.TREE_CENTER_X * widthPx +
        (ovX - TreeGeometryHelper.TREE_CENTER_X * widthPx) * duelZoom
    val finalY = duelPivotY * heightPx +
        (ovY - duelPivotY * heightPx) * duelZoom
    return Offset(finalX, finalY)
}

private const val MAX_VISIBLE_FIREFLIES = 14

private val FireflyCoreWarmWhite = Color(0xFFFFFDF2)
private val FireflyStop0WarmCream = Color(0xFFFFFDE4)
private val FireflyStop1WarmYellow = Color(0xFFFFE866)
private val FireflyStop2SoftLime = Color(0xFFC9F24D)
private val FireflyStop3FadeLime = Color(0xFF8CD926)

/**
 * Natural asynchronous firefly pulse: individual period (2.8..5.0s) + random phase offset,
 * shaped with a power curve (`wave^2.6`) so fireflies linger softly dim and peak cleanly one by one.
 */
internal fun computeFireflyStaggeredPulse(
    timeSec: Float,
    periodSec: Float,
    phaseOffset: Float,
): Float {
    val safePeriod = periodSec.coerceIn(2.8f, 5.0f)
    val speed = (2.0 * PI / safePeriod).toFloat()
    val wave = (1f + sin(timeSec * speed + phaseOffset)) * 0.5f
    return 0.22f + 0.78f * wave.pow(2.6f)
}

private fun waveFireflyPeriodSec(uid: Long): Float {
    val hash = ((uid * 2654435761L) ushr 16) and 0xFFFFL
    return 2.8f + (hash.toFloat() / 65535f) * 2.2f
}

private fun waveFireflyPhaseOffset(uid: Long): Float {
    val hash = ((uid * 1597334677L) ushr 16) and 0xFFFFL
    return (hash.toFloat() / 65535f) * (2f * PI.toFloat())
}

private fun BugDepthLayer.toFireflyDepthTier(): Int = when (this) {
    BugDepthLayer.NEAR -> 0
    BugDepthLayer.MID -> 1
    BugDepthLayer.FAR, BugDepthLayer.FAR_HAZY -> 2
}

private data class LodFireflyMetrics(
    val haloRadiusPx: Float,
    val coreRadiusPx: Float,
    val depthAlpha: Float,
)

private fun DrawScope.lodFireflyMetrics(
    depthTier: Int,
    pulse: Float,
): LodFireflyMetrics = when (depthTier) {
    0 -> LodFireflyMetrics(
        haloRadiusPx = (14f + 4f * pulse).dp.toPx(), // NEAR: 14.dp..18.dp
        coreRadiusPx = 2.2.dp.toPx(),
        depthAlpha = 1.0f,
    )
    1 -> LodFireflyMetrics(
        haloRadiusPx = (10f + 3f * pulse).dp.toPx(), // MID: 10.dp..13.dp
        coreRadiusPx = 1.6.dp.toPx(),
        depthAlpha = 0.78f,
    )
    else -> LodFireflyMetrics(
        haloRadiusPx = (6f + 2f * pulse).dp.toPx(), // FAR: 6.dp..8.dp
        coreRadiusPx = 1.0.dp.toPx(),
        depthAlpha = 0.48f,
    )
}

private data class DetailedFireflyMetrics(
    val tailCenter: Offset,
    val haloRadiusPx: Float,
    val coreRadiusPx: Float,
    val depthAlpha: Float,
)

/**
 * Anchors the detailed-mode firefly lantern strictly to its rear abdomen segment (`SpeciesArt2D` tail tip),
 * matching sprite flip (`facingRight`) and rotation (`tiltDeg`), and enforces strict radius caps:
 * halo <= min(1.35 * bodySizePx, 28.dp) and core <= min(0.22 * bodySizePx, 8.dp).
 */
private fun DrawScope.computeDetailedWaveFireflyMetrics(
    bug: ActiveBug,
    spriteCenter: Offset,
    screenHeightPx: Float,
    cameraZoom: Float,
    treeCameraView: TreeCameraView,
    bugSizeMultiplier: Float,
    overviewScale: Float,
    duelZoom: Float,
): DetailedFireflyMetrics {
    val bugDepthFactor = EntityWorldScaleConfig.effectiveActiveBugDepthFactor(
        onTreeTrunk = bug.onTreeTrunk,
        isPerchedOnTree = bug.isPerchedOnTree,
        flightScale = bug.flightScale,
        treeCameraView = treeCameraView,
    )
    val bugVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
        baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.FIREFLY),
        cameraZoom = cameraZoom,
        screenHeightPx = screenHeightPx,
        depthScaleFactor = bugDepthFactor,
        density = density,
    ) * bugSizeMultiplier * overviewScale * duelZoom

    // Anchor glow strictly to the firefly's rear lantern tip (matching spritesheet anchor when present,
    // or SpeciesArt2D vector fallback: r = minDimension * 0.34f, unflipped tail = (cx + 0.48r, cy + 0.14r)).
    val fireflySpec = InsectSpriteCatalog.specFor(SpeciesId.FIREFLY)
    val (localDx, localDy) = if (
        fireflySpec?.lanternAnchorNormX != null &&
        fireflySpec.lanternAnchorNormY != null
    ) {
        InsectCanvasController.computeAnchorLocalOffsetPx(
            boxSizePx = bugVisualPx,
            anchorNormX = fireflySpec.lanternAnchorNormX,
            anchorNormY = fireflySpec.lanternAnchorNormY,
            fillRatio = fireflySpec.contentFillRatio,
            flipHorizontal = bug.facingRight,
        )
    } else {
        val r = bugVisualPx * 0.34f
        val dx = if (bug.facingRight) -r * 0.48f else r * 0.48f
        dx to (r * 0.14f)
    }
    val rotDeg = if (bug.onTreeTrunk || bug.isPerchedOnTree) 0f else bug.tiltDeg
    val rotRad = (rotDeg * PI / 180.0).toFloat()
    val cosR = cos(rotRad)
    val sinR = sin(rotRad)
    val tailCenter = Offset(
        x = spriteCenter.x + (localDx * cosR - localDy * sinR),
        y = spriteCenter.y + (localDx * sinR + localDy * cosR),
    )

    // Physical insect body length (~58% of sprite box)
    val bodySizePx = bugVisualPx * 0.58f
    val haloRadiusPx = (1.35f * bodySizePx).coerceAtMost(28.dp.toPx())
    val coreRadiusPx = (0.22f * bodySizePx).coerceAtMost(8.dp.toPx())
    val depthAlpha = when (bug.depthLayer) {
        BugDepthLayer.NEAR -> 1.0f
        BugDepthLayer.MID -> 0.86f
        BugDepthLayer.FAR, BugDepthLayer.FAR_HAZY -> 0.64f
    }
    return DetailedFireflyMetrics(
        tailCenter = tailCenter,
        haloRadiusPx = haloRadiusPx,
        coreRadiusPx = coreRadiusPx,
        depthAlpha = depthAlpha,
    )
}

/**
 * Draws a single non-linear 1/r^2 4-stop warm yellow-lime halo (default SrcOver, never BlendMode.Plus)
 * plus 1 crisp warm-white core dot at exact lantern center. Zero BlurMaskFilter, zero saveLayer.
 */
private fun DrawScope.drawFireflyLanternGlow(
    center: Offset,
    haloRadiusPx: Float,
    coreRadiusPx: Float,
    pulse: Float,
    depthAlpha: Float,
    isDetailedMode: Boolean,
) {
    if (!center.isFinitePoint() || !haloRadiusPx.isFinite() || haloRadiusPx <= 0.5f) return
    val k = (pulse.coerceIn(0f, 1f) * depthAlpha.coerceIn(0f, 1f))
    if (k <= 0.005f) return

    val outerStopFrac = if (isDetailedMode) 0.55f else 0.45f
    val outerStopAlpha = if (isDetailedMode) 0.10f * k else 0.12f * k
    val safeHaloR = safeGradientRadius(haloRadiusPx)

    drawCircle(
        brush = safeRadialGradient(
            0.00f to FireflyStop0WarmCream.copy(alpha = (0.90f * k).coerceIn(0f, 1f)),
            0.18f to FireflyStop1WarmYellow.copy(alpha = (0.45f * k).coerceIn(0f, 1f)),
            outerStopFrac to FireflyStop2SoftLime.copy(alpha = outerStopAlpha.coerceIn(0f, 1f)),
            1.00f to FireflyStop3FadeLime.copy(alpha = 0.00f),
            center = center,
            radius = safeHaloR,
        ),
        radius = safeHaloR,
        center = center,
    )

    if (coreRadiusPx > 0.25f) {
        drawCircle(
            color = FireflyCoreWarmWhite.copy(alpha = (0.90f * k).coerceIn(0f, 1f)),
            radius = coreRadiusPx,
            center = center,
        )
    }
}

/**
 * Covers world objects with a gentle deep-evening blue veil during nighttime (`dayNightProgress > 0.25f`)
 * so colors are calmer than bright daylight yet clearly readable for kids, while fireflies and the
 * finger flashlight punch compact warm pools of illumination straight through the veil.
 */
@Composable
fun NightEveningVeilOverlay(
    dayNightProgress: Float,
    flashlightState: NightFlashlightState,
    hasTamedOwl: Boolean,
    waveFireflies: List<ActiveBug> = emptyList(),
    numberLightAnchors: List<Pair<Float, Float>> = emptyList(),
    showCentralMeadowFireflies: Boolean = true,
    isLodMode: Boolean = false,
    cameraZoom: Float = 1f,
    treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    bugSizeMultiplier: Float = 1f,
    cameraPanY: Float = 0f,
    overviewScale: Float = 1f,
    duelZoom: Float = 1f,
    duelPivotY: Float = TreeGeometryHelper.TREE_GROUND_Y,
    modifier: Modifier = Modifier,
) {
    val nightStrength = ((dayNightProgress - 0.25f) / 0.75f).coerceIn(0f, 1f)
    if (nightStrength <= 0.01f) return

    val veilAlpha = nightStrength * 0.42f

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .testTag("night_evening_veil_overlay"),
    ) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val w = size.width
        val h = size.height

        // Deep evening blue shade over world objects
        drawRect(color = Color(0xFF0A1D42).copy(alpha = veilAlpha))

        // Gentle veil lift around number tokens so numbers remain crisp & slightly lit in the dark
        numberLightAnchors.forEach { (nx, ny) ->
            val pos = projectWorldPointToScreen(
                normX = nx,
                normY = ny,
                widthPx = w,
                heightPx = h,
                cameraPanY = cameraPanY,
                overviewScale = overviewScale,
                duelZoom = duelZoom,
                duelPivotY = duelPivotY,
            )
            if (!pos.isFinitePoint()) return@forEach
            val cutR = safeGradientRadius((38.dp.toPx()) * overviewScale * duelZoom)
            drawCircle(
                brush = safeRadialGradient(
                    0.0f to Color.Black.copy(alpha = 0.78f),
                    0.50f to Color.Black.copy(alpha = 0.38f),
                    1.0f to Color.Transparent,
                    center = pos,
                    radius = cutR,
                ),
                radius = cutR,
                center = pos,
                blendMode = BlendMode.DstOut,
            )
        }

        if (!showCentralMeadowFireflies) return@Canvas

        // Punch soft illuminated pools through the evening veil around the finger flashlight
        if (flashlightState.beamFadeAlpha > 0.01f) {
            val beamPos = projectWorldPointToScreen(
                normX = flashlightState.beamNormX,
                normY = flashlightState.beamNormY,
                widthPx = w,
                heightPx = h,
                cameraPanY = cameraPanY,
                overviewScale = overviewScale,
                duelZoom = duelZoom,
                duelPivotY = duelPivotY,
            )
            if (beamPos.isFinitePoint()) {
                val cutR = safeGradientRadius(
                    (NightFireflyEngine.beamRadiusNorm(hasTamedOwl) * minOf(w, h) * 1.55f)
                        .coerceAtLeast(54.dp.toPx()),
                )
                val alpha = flashlightState.beamFadeAlpha.coerceIn(0f, 1f)
                drawCircle(
                    brush = safeRadialGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.98f * alpha),
                            Color.Black.copy(alpha = 0.74f * alpha),
                            Color.Transparent,
                        ),
                        center = beamPos,
                        radius = cutR,
                    ),
                    radius = cutR,
                    center = beamPos,
                    blendMode = BlendMode.DstOut,
                )
            }
        }

        var remainingFireflyBudget = MAX_VISIBLE_FIREFLIES

        // Compact, pulse-modulated veil cutouts matching the tight 1/r^2 hidden/LOD firefly radii
        flashlightState.fireflies.forEach { ff ->
            if (remainingFireflyBudget <= 0) return@forEach
            remainingFireflyBudget--
            val pos = projectWorldPointToScreen(
                normX = ff.normX,
                normY = ff.normY,
                widthPx = w,
                heightPx = h,
                cameraPanY = cameraPanY,
                overviewScale = overviewScale,
                duelZoom = duelZoom,
                duelPivotY = duelPivotY,
            )
            val pulse = computeFireflyStaggeredPulse(
                timeSec = ff.elapsedSec,
                periodSec = ff.pulsePeriodSec,
                phaseOffset = ff.phaseOffset,
            )
            val (cutCenter, cutR, cutStrength) = if (ff.isBursting) {
                val p = (1f - (ff.burstTimerSec / 0.58f)).coerceIn(0f, 1f)
                Triple(pos, (24.dp + 22.dp * p).toPx(), (1f - p) * 0.92f)
            } else if (isLodMode) {
                val metrics = lodFireflyMetrics(ff.depthTier, pulse)
                Triple(pos, metrics.haloRadiusPx * 1.15f, (0.82f * pulse * metrics.depthAlpha).coerceIn(0f, 1f))
            } else {
                val tailPos = Offset(pos.x + 3.2.dp.toPx(), pos.y + 1.0.dp.toPx())
                val haloR = (1.35f * 14.dp.toPx()).coerceAtMost(28.dp.toPx())
                Triple(tailPos, haloR * 1.15f, (0.84f * pulse).coerceIn(0f, 1f))
            }
            if (cutStrength > 0.02f && cutCenter.isFinitePoint() && cutR.isFinite() && cutR > 1f) {
                val safeCutR = safeGradientRadius(cutR)
                drawCircle(
                    brush = safeRadialGradient(
                        0.00f to Color.Black.copy(alpha = cutStrength),
                        0.45f to Color.Black.copy(alpha = cutStrength * 0.36f),
                        1.00f to Color.Transparent,
                        center = cutCenter,
                        radius = safeCutR,
                    ),
                    radius = safeCutR,
                    center = cutCenter,
                    blendMode = BlendMode.DstOut,
                )
            }
        }

        // Compact veil cutouts for active & LOD wave FIREFLY bugs (tail-anchored in detailed mode)
        waveFireflies.forEach { bug ->
            if (remainingFireflyBudget <= 0) return@forEach
            remainingFireflyBudget--
            val pos = projectWorldPointToScreen(
                normX = bug.normX,
                normY = bug.normY,
                widthPx = w,
                heightPx = h,
                cameraPanY = cameraPanY,
                overviewScale = overviewScale,
                duelZoom = duelZoom,
                duelPivotY = duelPivotY,
            )
            val pulse = computeFireflyStaggeredPulse(
                timeSec = bug.ageSec,
                periodSec = waveFireflyPeriodSec(bug.uid),
                phaseOffset = waveFireflyPhaseOffset(bug.uid),
            )
            val (cutCenter, cutR, cutStrength) = if (isLodMode) {
                val metrics = lodFireflyMetrics(bug.depthLayer.toFireflyDepthTier(), pulse)
                Triple(pos, metrics.haloRadiusPx * 1.15f, (0.82f * pulse * metrics.depthAlpha).coerceIn(0f, 1f))
            } else {
                val metrics = computeDetailedWaveFireflyMetrics(
                    bug = bug,
                    spriteCenter = pos,
                    screenHeightPx = h,
                    cameraZoom = cameraZoom,
                    treeCameraView = treeCameraView,
                    bugSizeMultiplier = bugSizeMultiplier,
                    overviewScale = overviewScale,
                    duelZoom = duelZoom,
                )
                Triple(metrics.tailCenter, metrics.haloRadiusPx * 1.15f, (0.84f * pulse * metrics.depthAlpha).coerceIn(0f, 1f))
            }
            if (cutStrength > 0.02f && cutCenter.isFinitePoint() && cutR.isFinite() && cutR > 1f) {
                val safeCutR = safeGradientRadius(cutR)
                drawCircle(
                    brush = safeRadialGradient(
                        0.00f to Color.Black.copy(alpha = cutStrength),
                        0.45f to Color.Black.copy(alpha = cutStrength * 0.36f),
                        1.00f to Color.Transparent,
                        center = cutCenter,
                        radius = safeCutR,
                    ),
                    radius = safeCutR,
                    center = cutCenter,
                    blendMode = BlendMode.DstOut,
                )
            }
        }
    }
}

/**
 * Single batched Canvas rendering all firefly lantern halos (both LOD & Detailed tail-anchored modes),
 * gentle ambient number glow, and the warm golden finger flashlight beam — zero BlurMaskFilter,
 * zero per-firefly saveLayer, and zero double-halo overdraw across layers.
 */
@Composable
fun NightFireflyAndFlashlightOverlay(
    state: NightFlashlightState,
    hasTamedOwl: Boolean,
    waveFireflies: List<ActiveBug> = emptyList(),
    numberLightAnchors: List<Pair<Float, Float>> = emptyList(),
    dayNightProgress: Float = 0f,
    isLodMode: Boolean = false,
    cameraZoom: Float = 1f,
    treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    bugSizeMultiplier: Float = 1f,
    cameraPanY: Float = 0f,
    overviewScale: Float = 1f,
    duelZoom: Float = 1f,
    duelPivotY: Float = TreeGeometryHelper.TREE_GROUND_Y,
    modifier: Modifier = Modifier,
) {
    val nightStrength = ((dayNightProgress - 0.25f) / 0.75f).coerceIn(0f, 1f)
    val activeWaveFireflies = waveFireflies.filter { it.species == SpeciesId.FIREFLY && it.spawnDelaySec <= 0f }
    if (state.fireflies.isEmpty() &&
        state.beamFadeAlpha <= 0.01f &&
        activeWaveFireflies.isEmpty() &&
        (nightStrength <= 0.01f || numberLightAnchors.isEmpty())
    ) {
        return
    }

    // Subtle glow even in daytime so detailed tail-glow and LOD dots look naturally warm, ramping to 1.0 at night
    val waveAmbientFactor = (0.58f + 0.42f * nightStrength).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("night_firefly_flashlight_overlay"),
    ) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val w = size.width
        val h = size.height

        // 0. Gentle ambient light aura around nighttime numbers so they pop delicately against the dark meadow
        if (nightStrength > 0.01f && numberLightAnchors.isNotEmpty()) {
            val auraScale = overviewScale * duelZoom
            numberLightAnchors.forEach { (nx, ny) ->
                val pos = projectWorldPointToScreen(
                    normX = nx,
                    normY = ny,
                    widthPx = w,
                    heightPx = h,
                    cameraPanY = cameraPanY,
                    overviewScale = overviewScale,
                    duelZoom = duelZoom,
                    duelPivotY = duelPivotY,
                )
                if (!pos.isFinitePoint()) return@forEach
                val numR = safeGradientRadius(36.dp.toPx() * auraScale)
                drawCircle(
                    brush = safeRadialGradient(
                        0.0f to Color(0xFFFFFDE7).copy(alpha = 0.26f * nightStrength),
                        0.45f to Color(0xFFFFF176).copy(alpha = 0.14f * nightStrength),
                        0.80f to Color(0xFFFFD54F).copy(alpha = 0.05f * nightStrength),
                        1.0f to Color.Transparent,
                        center = pos,
                        radius = numR,
                    ),
                    radius = numR,
                    center = pos,
                )
            }
        }

        // 1. Soft warm golden finger flashlight halo
        if (state.beamFadeAlpha > 0.01f) {
            val beamPos = projectWorldPointToScreen(
                normX = state.beamNormX,
                normY = state.beamNormY,
                widthPx = w,
                heightPx = h,
                cameraPanY = cameraPanY,
                overviewScale = overviewScale,
                duelZoom = duelZoom,
                duelPivotY = duelPivotY,
            )
            if (beamPos.isFinitePoint()) {
                val beamRadiusPx = safeGradientRadius(NightFireflyEngine.beamRadiusNorm(hasTamedOwl) * minOf(w, h) * 1.24f)
                val safeHaloR = safeGradientRadius(beamRadiusPx.coerceAtLeast(40.dp.toPx()))
                val alpha = state.beamFadeAlpha.coerceIn(0f, 1f)
                drawCircle(
                    brush = safeRadialGradient(
                        colors = listOf(
                            Color(0xFFFFF8C4).copy(alpha = 0.48f * alpha),
                            Color(0xFFFFD54F).copy(alpha = 0.28f * alpha),
                            Color(0xFFFFB300).copy(alpha = 0.10f * alpha),
                            Color.Transparent,
                        ),
                        center = beamPos,
                        radius = safeHaloR,
                    ),
                    radius = safeHaloR,
                    center = beamPos,
                )
                drawCircle(
                    color = Color(0xFFFFF59D).copy(alpha = 0.34f * alpha),
                    radius = beamRadiusPx * 0.76f,
                    center = beamPos,
                    style = Stroke(width = 2.5f),
                )
            }
        }

        var remainingFireflyBudget = MAX_VISIBLE_FIREFLIES

        // 2. Wave FIREFLY bugs: strict LOD metrics (cameraZoom <= 0.95f) or tail-anchored detailed lantern (cameraZoom >= 1.2f)
        activeWaveFireflies.forEach { bug ->
            if (remainingFireflyBudget <= 0) return@forEach
            remainingFireflyBudget--
            val pos = projectWorldPointToScreen(
                normX = bug.normX,
                normY = bug.normY,
                widthPx = w,
                heightPx = h,
                cameraPanY = cameraPanY,
                overviewScale = overviewScale,
                duelZoom = duelZoom,
                duelPivotY = duelPivotY,
            )
            val pulse = computeFireflyStaggeredPulse(
                timeSec = bug.ageSec,
                periodSec = waveFireflyPeriodSec(bug.uid),
                phaseOffset = waveFireflyPhaseOffset(bug.uid),
            ) * waveAmbientFactor

            if (isLodMode) {
                val metrics = lodFireflyMetrics(
                    depthTier = bug.depthLayer.toFireflyDepthTier(),
                    pulse = pulse,
                )
                drawFireflyLanternGlow(
                    center = pos,
                    haloRadiusPx = metrics.haloRadiusPx,
                    coreRadiusPx = metrics.coreRadiusPx,
                    pulse = pulse,
                    depthAlpha = metrics.depthAlpha,
                    isDetailedMode = false,
                )
            } else {
                val metrics = computeDetailedWaveFireflyMetrics(
                    bug = bug,
                    spriteCenter = pos,
                    screenHeightPx = h,
                    cameraZoom = cameraZoom,
                    treeCameraView = treeCameraView,
                    bugSizeMultiplier = bugSizeMultiplier,
                    overviewScale = overviewScale,
                    duelZoom = duelZoom,
                )
                drawFireflyLanternGlow(
                    center = metrics.tailCenter,
                    haloRadiusPx = metrics.haloRadiusPx,
                    coreRadiusPx = metrics.coreRadiusPx,
                    pulse = pulse,
                    depthAlpha = metrics.depthAlpha,
                    isDetailedMode = true,
                )
            }
        }

        // 3. Nighttime rare-letter fireflies (batched in the same Canvas, capped cleanly within 8..14 total)
        state.fireflies.forEach { ff ->
            if (remainingFireflyBudget <= 0) return@forEach
            remainingFireflyBudget--
            val pos = projectWorldPointToScreen(
                normX = ff.normX,
                normY = ff.normY,
                widthPx = w,
                heightPx = h,
                cameraPanY = cameraPanY,
                overviewScale = overviewScale,
                duelZoom = duelZoom,
                duelPivotY = duelPivotY,
            )

            if (ff.isBursting) {
                if (pos.isFinitePoint()) {
                    val burstProgress = (1f - (ff.burstTimerSec / 0.58f)).coerceIn(0f, 1f)
                    val burstAlpha = (1f - burstProgress).coerceIn(0f, 1f)
                    val burstR = safeGradientRadius((18.dp + 24.dp * burstProgress).toPx())
                    drawCircle(
                        brush = safeRadialGradient(
                            0.00f to FireflyStop0WarmCream.copy(alpha = 0.90f * burstAlpha),
                            0.22f to FireflyStop1WarmYellow.copy(alpha = 0.52f * burstAlpha),
                            0.55f to FireflyStop2SoftLime.copy(alpha = 0.14f * burstAlpha),
                            1.00f to FireflyStop3FadeLime.copy(alpha = 0.00f),
                            center = pos,
                            radius = burstR,
                        ),
                        radius = burstR,
                        center = pos,
                    )
                }
                return@forEach
            }

            val pulse = computeFireflyStaggeredPulse(
                timeSec = ff.elapsedSec,
                periodSec = ff.pulsePeriodSec,
                phaseOffset = ff.phaseOffset,
            )

            if (isLodMode) {
                val metrics = lodFireflyMetrics(
                    depthTier = ff.depthTier,
                    pulse = pulse,
                )
                drawFireflyLanternGlow(
                    center = pos,
                    haloRadiusPx = metrics.haloRadiusPx,
                    coreRadiusPx = metrics.coreRadiusPx,
                    pulse = pulse,
                    depthAlpha = metrics.depthAlpha,
                    isDetailedMode = false,
                )
            } else {
                // Detailed mode rare-letter firefly: crisp dark body + wings on left, tail lantern anchored on rear abdomen
                val bodySizePx = 14.dp.toPx()
                val haloR = (1.35f * bodySizePx).coerceAtMost(28.dp.toPx())
                val coreR = (0.22f * bodySizePx).coerceAtMost(8.dp.toPx())
                val tailPos = Offset(pos.x + 3.2.dp.toPx(), pos.y + 1.0.dp.toPx())

                // Subtle translucent wings + dark head/thorax clearly visible away from the tail core
                drawCircle(
                    color = Color(0xCCFFFFFF).copy(alpha = 0.58f),
                    radius = 2.0.dp.toPx(),
                    center = Offset(pos.x - 1.6.dp.toPx(), pos.y - 2.3.dp.toPx()),
                )
                drawCircle(
                    color = Color(0x99FFFDF2).copy(alpha = 0.44f),
                    radius = 1.6.dp.toPx(),
                    center = Offset(pos.x + 0.6.dp.toPx(), pos.y - 2.1.dp.toPx()),
                )
                drawCircle(
                    color = Color(0xFF3A3128),
                    radius = 2.4.dp.toPx(),
                    center = Offset(pos.x - 1.4.dp.toPx(), pos.y),
                )

                drawFireflyLanternGlow(
                    center = tailPos,
                    haloRadiusPx = haloR,
                    coreRadiusPx = coreR,
                    pulse = pulse,
                    depthAlpha = 1.0f,
                    isDetailedMode = true,
                )
            }
        }
    }
}
