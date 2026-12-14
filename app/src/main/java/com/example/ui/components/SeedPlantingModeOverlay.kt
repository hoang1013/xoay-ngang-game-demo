package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import com.example.model.planting.MeadowFloraEngine
import com.example.model.planting.PlantSeedType
import com.example.model.planting.PlantedMeadowFlora
import com.example.model.planting.SeedPlantingSessionState
import com.example.model.planting.SeedPlacementRule
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive Seed Planting Mode overlay:
 * - Animals & dropped meadow items are temporarily hidden while active.
 * - Renders animated bouncing guiding arrows showing valid planting spots:
 *     - Climbing Vine: 2 root spots beside tree base.
 *     - Wood Shelf Mushroom: all unplanted trunk slots (player chooses order freely, with 2-view toggle at Lv 8+).
 *     - Meadow Flower / Reed Grass / Dandelion: tap ANYWHERE on the meadow grass, with cluster hints.
 */
@Composable
fun SeedPlantingModeOverlay(
    session: SeedPlantingSessionState,
    treeLevel: Int,
    treeCameraView: TreeCameraView,
    cameraZoom: Float,
    cameraPanY: Float,
    treeHeightFraction: Float,
    isVinePlanted: Boolean,
    plantedMushroomTiers: Set<Int>,
    plantedMeadowFlora: List<PlantedMeadowFlora>,
    remainingCount: Int,
    onPlantVine: (rootSide: Int) -> Unit,
    onPlantMushroomTier: (tierIndex: Int) -> Unit,
    onPlantMeadowAt: (worldNormX: Float, worldNormY: Float) -> Unit,
    onToggleTreeView: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seedType = session.selectedSeedType ?: return
    val density = LocalDensity.current
    val accentColor = plantSeedAccentColor(seedType)

    val infinite = rememberInfiniteTransition(label = "planting_guide_arrows")
    val arrowBounce by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "arrow_bounce",
    )

    val sparkleAnim = remember { Animatable(1f) }
    var lastSparkle by remember { mutableIntStateOf(session.sparkleTrigger) }
    LaunchedEffect(session.sparkleTrigger) {
        if (session.sparkleTrigger > 0 && session.sparkleTrigger != lastSparkle) {
            lastSparkle = session.sparkleTrigger
            sparkleAnim.snapTo(0f)
            sparkleAnim.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("seed_planting_mode_overlay"),
    ) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val aspectRatio = (wPx / hPx).coerceIn(0.45f, 2.60f)

        val allHints = remember(
            seedType,
            treeLevel,
            aspectRatio,
            cameraZoom,
            treeHeightFraction,
            plantedMushroomTiers,
            plantedMeadowFlora,
            isVinePlanted,
        ) {
            MeadowFloraEngine.computeSuggestedArrows(
                seedType = seedType,
                treeLevel = treeLevel,
                aspectRatio = aspectRatio,
                cameraZoom = cameraZoom,
                treeHeightFraction = treeHeightFraction,
                plantedMushroomTiers = plantedMushroomTiers,
                existingFlora = plantedMeadowFlora,
                isVinePlanted = isVinePlanted,
            )
        }

        val visibleHints = remember(allHints, cameraPanY) {
            allHints.filter { hint ->
                val sy = TreeGeometryHelper.worldToScreenNormY(hint.worldNormY, cameraPanY)
                sy in 0.12f..0.92f
            }
        }

        val hasOtherViewMushroomSlots = remember(seedType, treeLevel, allHints, visibleHints) {
            seedType == PlantSeedType.WOOD_SHELF_MUSHROOM &&
                TreeGeometryHelper.isTwoViewLevel(treeLevel) &&
                allHints.size > visibleHints.size
        }

        // 1) Full-screen meadow tap layer for MEADOW_ANYWHERE_CLUSTERABLE seeds
        if (seedType.placementRule == SeedPlacementRule.MEADOW_ANYWHERE_CLUSTERABLE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(cameraPanY, wPx, hPx, remainingCount) {
                        detectTapGestures { offset ->
                            val rawX = (offset.x / wPx).coerceIn(0f, 1f)
                            val rawWorldY = TreeGeometryHelper.screenToWorldNormY(
                                screenNormY = (offset.y / hPx).coerceIn(0f, 1f),
                                cameraPanY = cameraPanY,
                            )
                            onPlantMeadowAt(rawX, rawWorldY)
                        }
                    }
                    .testTag("meadow_planting_tap_area"),
            )
        }

        // 2) Animated rings, grass glow zone, animated bouncing arrows & post-plant sparkles
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!size.isSafeCanvasSize()) return@Canvas
            val pulse = 0.5f + 0.5f * sin(arrowBounce)
            val bobPx = sin(arrowBounce) * 7f * density.density

            if (seedType.placementRule == SeedPlacementRule.MEADOW_ANYWHERE_CLUSTERABLE) {
                val grassTopY = size.height * TreeGeometryHelper.worldToScreenNormY(MeadowFloraEngine.MEADOW_MIN_Y, cameraPanY)
                val grassBotY = size.height * TreeGeometryHelper.worldToScreenNormY(MeadowFloraEngine.MEADOW_MAX_Y, cameraPanY)
                if (grassBotY > grassTopY) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.04f),
                                accentColor.copy(alpha = 0.10f + 0.06f * pulse),
                                accentColor.copy(alpha = 0.04f),
                            ),
                            startY = grassTopY,
                            endY = grassBotY,
                        ),
                        topLeft = Offset(0f, grassTopY),
                        size = Size(size.width, grassBotY - grassTopY),
                    )
                }
            }

            visibleHints.forEach { hint ->
                val sx = hint.worldNormX * size.width
                val sy = TreeGeometryHelper.worldToScreenNormY(hint.worldNormY, cameraPanY) * size.height
                val ringColor = if (hint.isClusterHint) Color(0xFFFFCA28) else accentColor
                drawTargetRing(
                    center = Offset(sx, sy),
                    accentColor = ringColor,
                    pulse = pulse,
                    density = density.density,
                )
                drawAnimatedDownArrow(
                    tip = Offset(sx, sy - 16f * density.density + bobPx),
                    color = ringColor,
                    density = density.density,
                )
            }

            if (sparkleAnim.value < 0.995f && session.lastPlantedWorldX != null && session.lastPlantedWorldY != null) {
                val px = session.lastPlantedWorldX * size.width
                val py = TreeGeometryHelper.worldToScreenNormY(session.lastPlantedWorldY, cameraPanY) * size.height
                drawPlantBurstSparkles(
                    origin = Offset(px, py),
                    progress = sparkleAnim.value,
                    accentColor = accentColor,
                    density = density.density,
                )
            }
        }

        // 3) >= 52dp tap hitboxes directly over Vine / Mushroom arrow targets
        if (seedType.placementRule != SeedPlacementRule.MEADOW_ANYWHERE_CLUSTERABLE) {
            val hitDp = 64.dp
            val hitPx = with(density) { hitDp.toPx() }
            visibleHints.forEach { hint ->
                val cx = hint.worldNormX * wPx
                val cy = TreeGeometryHelper.worldToScreenNormY(hint.worldNormY, cameraPanY) * hPx
                val left = (cx - hitPx * 0.5f).roundToInt()
                val top = (cy - hitPx * 0.65f).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(left, top) }
                        .size(hitDp)
                        .semantics { contentDescription = "Chọn vị trí trồng ${seedType.shortTitleVi}" }
                        .pointerInput(hint.id) {
                            detectTapGestures {
                                hint.rootSide?.let { onPlantVine(it) }
                                hint.tierIndex?.let { onPlantMushroomTier(it) }
                            }
                        }
                        .testTag("plant_target_${hint.id}"),
                )
            }
        }

        // 4) Compact Landscape Top Banner inside displayCutoutPadding()
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Surface(
                color = Color(0xFFFFFCF5).copy(alpha = 0.95f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.dp, accentColor),
                shadowElevation = 6.dp,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    PlantSeedIcon(seedType = seedType, modifier = Modifier.size(34.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = seedType.titleVi,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ForestInk,
                            )
                            Surface(
                                color = accentColor,
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "x$remainingCount",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = when (seedType) {
                                PlantSeedType.CLIMBING_VINE -> "Chạm 1 trong 2 mũi tên ở gốc cây để trồng"
                                PlantSeedType.WOOD_SHELF_MUSHROOM -> "Chọn bất kỳ vị trí mũi tên trên thân cây"
                                PlantSeedType.MEADOW_FLOWER -> "Chạm vào thảm cỏ (gieo cùng chỗ thành khóm hoa)"
                                PlantSeedType.REED_GRASS -> "Chạm vào thảm cỏ để trồng bông lau"
                                PlantSeedType.MEADOW_DANDELION -> "Chạm vào thảm cỏ để trồng bồ công anh"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ForestInk.copy(alpha = 0.78f),
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasOtherViewMushroomSlots) {
                    Button(
                        onClick = onToggleTreeView,
                        colors = ButtonDefaults.buttonColors(containerColor = LeafGreen, contentColor = Color.White),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("planting_toggle_tree_view"),
                    ) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text(
                            text = if (treeCameraView == TreeCameraView.UPPER_CANOPY) "Xuống gốc cây" else "Lên thân trên",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
                Button(
                    onClick = onCancel,
                    colors = ButtonDefaults.buttonColors(containerColor = HoneyOrange, contentColor = Color.White),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("planting_cancel_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(
                        text = "Xong",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawTargetRing(
    center: Offset,
    accentColor: Color,
    pulse: Float,
    density: Float,
) {
    val rx = (22f + 4f * pulse) * density
    val ry = rx * 0.48f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.34f + 0.14f * pulse),
                accentColor.copy(alpha = 0.08f),
                Color.Transparent,
            ),
            center = center,
            radius = rx * 1.35f,
        ),
        topLeft = Offset(center.x - rx * 1.2f, center.y - ry * 1.2f),
        size = Size(rx * 2.4f, ry * 2.4f),
    )
    drawOval(
        color = accentColor.copy(alpha = 0.92f),
        topLeft = Offset(center.x - rx, center.y - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(
            width = 2.4f * density,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * density, 4f * density), pulse * 10f),
            cap = StrokeCap.Round,
        ),
    )
}

private fun DrawScope.drawAnimatedDownArrow(
    tip: Offset,
    color: Color,
    density: Float,
) {
    val w = 13f * density
    val headH = 12f * density
    val shaftH = 16f * density
    val shaftW = 5.5f * density

    val arrowPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(tip.x - w, tip.y - headH)
        lineTo(tip.x - shaftW, tip.y - headH)
        lineTo(tip.x - shaftW, tip.y - headH - shaftH)
        lineTo(tip.x + shaftW, tip.y - headH - shaftH)
        lineTo(tip.x + shaftW, tip.y - headH)
        lineTo(tip.x + w, tip.y - headH)
        close()
    }
    drawPath(
        path = arrowPath,
        color = Color.White,
        style = Stroke(width = 4.2f * density, join = StrokeJoin.Round),
    )
    drawPath(
        path = arrowPath,
        color = color,
        style = Fill,
    )
}

private fun DrawScope.drawPlantBurstSparkles(
    origin: Offset,
    progress: Float,
    accentColor: Color,
    density: Float,
) {
    val p = progress.coerceIn(0f, 1f)
    val fade = (1f - p * p).coerceIn(0f, 1f)
    if (fade <= 0.02f) return
    val count = 10
    val maxDist = 42f * density
    for (i in 0 until count) {
        val angle = (i.toFloat() / count.toFloat()) * (2.0 * PI).toFloat()
        val dist = maxDist * (0.65f + (i % 3) * 0.18f) * (1f - (1f - p) * (1f - p))
        val sx = origin.x + cos(angle) * dist
        val sy = origin.y + sin(angle) * dist - 10f * density * p
        val r = (4.5f + (i % 2) * 1.8f) * density * (0.4f + 0.6f * fade)
        drawCircle(
            color = (if (i % 2 == 0) accentColor else Color(0xFFFFF176)).copy(alpha = 0.92f * fade),
            radius = r,
            center = Offset(sx, sy),
        )
    }
}
