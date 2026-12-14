package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MushroomBounceSpring
import com.example.model.MushroomGrowthRules
import com.example.model.MushroomSporeParticle
import com.example.model.TreeGeometryHelper
import com.example.model.TreeMushroomPlatform
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private val MushroomBarkShadowColor = Color(0xFF1F1006)
private val MushroomSporeGlowColor = Color(0xFFFFF3B0)
private val MushroomSporeCoreColor = Color(0xFFFFFDF0)

/**
 * Renders interactive tree-mounted painterly wooden shelf mushrooms planted onto the Knowledge Tree:
 * - Dedicated left-leaning sprites (`mushroom_left_small`, `mushroom_left_large`) for `side < 0`.
 * - Dedicated centered symmetrical sprites (`mushroom_center_small`, `mushroom_center_large`) for `side == 0`.
 * - Dedicated right-leaning sprites (`mushroom_right_small`, `mushroom_right_large`) for `side > 0`.
 * - Each planted mushroom grows from small to large over ~2 minutes or blooms immediately after rain,
 *   synced with `effectiveCameraPanY`, wind sway, Panorama Overview scaling, night lighting, spring
 *   squash-and-bounce, and glowing spore bursts.
 */
@Composable
fun TreeMushroomPlatformsLayer(
    platforms: List<TreeMushroomPlatform>,
    sporeParticles: List<MushroomSporeParticle>,
    cameraPanY: Float,
    screenWidthPx: Float,
    screenHeightPx: Float,
    gyroTiltX: Float,
    isRaining: Boolean,
    hiddenHealth: Float,
    dayNightProgress: Float,
    interactionsEnabled: Boolean,
    onTapPlatform: (String) -> Unit,
    panoramaScale: Float = 1f,
    modifier: Modifier = Modifier,
) {
    if (platforms.isEmpty() && sporeParticles.isEmpty()) return

    val density = LocalDensity.current
    val minTouchPx = with(density) { 48.dp.toPx() }
    val isLushFresh = isRaining || hiddenHealth >= 80f
    val freshScale = if (isLushFresh) 1.04f else 1.0f
    val nightDim = if (dayNightProgress > 0.35f) {
        (1f - (dayNightProgress - 0.35f) * 0.34f).coerceIn(0.68f, 1f)
    } else {
        1f
    }

    // Dedicated painterly small & large mushroom sprites for Left, Center, and Right positions
    val leftSmallBmp = ImageBitmap.imageResource(id = R.drawable.mushroom_left_small)
    val leftLargeBmp = ImageBitmap.imageResource(id = R.drawable.mushroom_left_large)
    val centerSmallBmp = ImageBitmap.imageResource(id = R.drawable.mushroom_center_small)
    val centerLargeBmp = ImageBitmap.imageResource(id = R.drawable.mushroom_center_large)
    val rightSmallBmp = ImageBitmap.imageResource(id = R.drawable.mushroom_right_small)
    val rightLargeBmp = ImageBitmap.imageResource(id = R.drawable.mushroom_right_large)

    val nightColorFilter = remember(nightDim, dayNightProgress) {
        if (nightDim >= 0.995f) {
            null
        } else {
            val coolTint = ((dayNightProgress - 0.35f).coerceIn(0f, 0.65f) / 0.65f) * 0.08f
            val rScale = (nightDim - coolTint * 0.6f).coerceIn(0.58f, 1f)
            val gScale = (nightDim - coolTint * 0.2f).coerceIn(0.62f, 1f)
            val bScale = (nightDim + coolTint * 0.5f).coerceIn(0.68f, 1.05f)
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        rScale, 0f, 0f, 0f, 0f,
                        0f, gScale, 0f, 0f, 0f,
                        0f, 0f, bScale, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "mushroom_wind_sway")
    val swayPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mushroom_sway_phase",
    )
    val breezeNorm = (swayPhase - 0.5f) * 2f

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!size.isSafeCanvasSize()) return@Canvas
            val wPx = size.width
            val hPx = size.height

            val safeOverviewScale = panoramaScale.coerceIn(0.25f, 1f)
            val visibleTopNormY = TreeGeometryHelper.visibleWorldTopY(safeOverviewScale) - 0.22f
            val visibleBottomNormY = (
                TreeGeometryHelper.PANORAMA_PIVOT_Y +
                    (1f - TreeGeometryHelper.PANORAMA_PIVOT_Y) / safeOverviewScale
                ) + 0.22f

            platforms.forEach { platform ->
                val screenNormY = TreeGeometryHelper.worldToScreenNormY(platform.worldNormY, cameraPanY)
                if (screenNormY < visibleTopNormY || screenNormY > visibleBottomNormY) return@forEach

                val heightAboveGround = (TreeGeometryHelper.TREE_GROUND_Y - platform.worldNormY).coerceAtLeast(0f)
                val swayPx = (breezeNorm * 2.2f + gyroTiltX * 1.4f) * density.density * heightAboveGround.coerceIn(0.10f, 1.35f)
                val centerX = wPx * platform.worldNormX + swayPx
                val topY = hPx * screenNormY

                val bounceScaleY = MushroomBounceSpring.scaleYForProgress(platform.bounceProgress)
                val bounceScaleX = MushroomBounceSpring.scaleXForProgress(platform.bounceProgress)
                val bounceOffsetYPx = MushroomBounceSpring.offsetYDpForProgress(platform.bounceProgress) * density.density

                val useLarge = MushroomGrowthRules.isLargeSprite(platform.growthProgress)
                val growthScale = MushroomGrowthRules.visualScaleFor(platform.growthProgress)
                val isCenter = platform.side == 0

                val sprite: ImageBitmap = when {
                    platform.side < 0 -> if (useLarge) leftLargeBmp else leftSmallBmp
                    platform.side > 0 -> if (useLarge) rightLargeBmp else rightSmallBmp
                    else -> if (useLarge) centerLargeBmp else centerSmallBmp
                }

                // Vertical fraction where the flat perch surface sits inside each painterly sprite
                val topSurfaceFrac = when {
                    isCenter -> if (useLarge) 0.26f else 0.28f
                    useLarge -> 0.32f
                    else -> 0.28f
                }

                val spriteAspectHOverW = (sprite.height.toFloat() / sprite.width.coerceAtLeast(1).toFloat())
                    .coerceIn(0.35f, 1.15f)
                val drawWidthPx = (platform.widthDp * density.density * freshScale * growthScale * 1.14f)
                    .coerceIn(24f * density.density, 76f * density.density)
                val drawHeightPx = drawWidthPx * spriteAspectHOverW

                // Center sprites sit squarely on centerX; left/right sprites nudge slightly inward to hug the bark
                val barkHugShiftPx = if (isCenter) 0f else -platform.side * (drawWidthPx * 0.08f)
                val drawCenterX = centerX + barkHugShiftPx
                val drawLeftPx = drawCenterX - drawWidthPx * 0.5f
                val drawTopPx = topY - drawHeightPx * topSurfaceFrac

                val barkRootX = if (isCenter) {
                    drawCenterX
                } else {
                    drawCenterX - platform.side * (drawWidthPx * 0.44f)
                }
                val pivotY = topY + drawHeightPx * 0.24f

                withTransform({
                    translate(left = 0f, top = bounceOffsetYPx)
                    scale(
                        scaleX = bounceScaleX,
                        scaleY = bounceScaleY,
                        pivot = Offset(barkRootX, pivotY),
                    )
                    rotate(
                        degrees = (breezeNorm * 1.1f + gyroTiltX * 0.8f) * heightAboveGround.coerceIn(0.15f, 1.1f),
                        pivot = Offset(barkRootX, pivotY),
                    )
                }) {
                    // Grounded contact shadow on the bark directly underneath the mushroom shelf
                    val shadowW = drawWidthPx * 0.78f
                    val shadowH = (drawHeightPx * 0.26f).coerceAtLeast(5f * density.density)
                    drawOval(
                        color = MushroomBarkShadowColor.copy(alpha = 0.28f * nightDim),
                        topLeft = Offset(
                            x = drawCenterX - shadowW * 0.5f,
                            y = topY + drawHeightPx * (0.64f - topSurfaceFrac),
                        ),
                        size = Size(shadowW, shadowH),
                    )

                    drawImage(
                        image = sprite,
                        dstOffset = IntOffset(drawLeftPx.roundToInt(), drawTopPx.roundToInt()),
                        dstSize = IntSize(
                            width = drawWidthPx.roundToInt().coerceAtLeast(1),
                            height = drawHeightPx.roundToInt().coerceAtLeast(1),
                        ),
                        colorFilter = nightColorFilter,
                        filterQuality = FilterQuality.High,
                    )
                }
            }

            // Glowing spore micro-particles drifting upward after taps, landings, planting, or post-rain bloom
            val visibleTopPx = visibleTopNormY * hPx
            val visibleBottomPx = visibleBottomNormY * hPx
            sporeParticles.forEach { sp ->
                val screenY = TreeGeometryHelper.worldToScreenNormY(sp.normY, cameraPanY) * hPx
                if (screenY < visibleTopPx || screenY > visibleBottomPx) return@forEach
                val lifeFrac = (sp.lifeSec / sp.maxLifeSec.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                val alpha = (sin(lifeFrac * PI).toFloat() * 0.95f).coerceIn(0f, 1f)
                val swayX = sin(sp.phaseOffset + (1f - lifeFrac) * 9f) * 4.5f * density.density
                val px = sp.normX * wPx + swayX
                val r = sp.sizeDp * density.density * (0.65f + 0.35f * lifeFrac)
                drawCircle(
                    color = MushroomSporeGlowColor.copy(alpha = alpha * 0.42f),
                    radius = r * 1.95f,
                    center = Offset(px, screenY),
                )
                drawCircle(
                    color = MushroomSporeCoreColor.copy(alpha = alpha),
                    radius = r * 0.72f,
                    center = Offset(px, screenY),
                )
            }
        }

        // Tactile >= 48dp hitboxes (disabled automatically when dragging items or in Panorama Overview)
        if (interactionsEnabled && screenWidthPx > 1f && screenHeightPx > 1f) {
            platforms.forEach { platform ->
                val screenNormY = TreeGeometryHelper.worldToScreenNormY(platform.worldNormY, cameraPanY)
                if (screenNormY < -0.10f || screenNormY > 1.06f) return@forEach

                val growthScale = MushroomGrowthRules.visualScaleFor(platform.growthProgress)
                val capWidthPx = platform.widthDp * density.density * freshScale * growthScale
                val touchW = maxOf(capWidthPx * 1.15f, minTouchPx)
                val touchH = maxOf(capWidthPx * 0.72f, minTouchPx)
                val leftPx = (screenWidthPx * platform.worldNormX - touchW * 0.5f).roundToInt()
                val topPx = (screenHeightPx * screenNormY - touchH * 0.30f).roundToInt()

                val interactionSource = remember(platform.id) { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .offset { IntOffset(leftPx, topPx) }
                        .size(
                            width = with(density) { touchW.toDp() },
                            height = with(density) { touchH.toDp() },
                        )
                        .semantics {
                            contentDescription = "Nấm bệ nhảy tầng ${platform.tierIndex + 1}"
                        }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button,
                            onClick = { onTapPlatform(platform.id) },
                        )
                        .testTag("tree_mushroom_${platform.id}"),
                )
            }
        }
    }
}
