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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.TreeGeometryHelper
import com.example.model.planting.FloraRenderLod
import com.example.model.planting.MeadowFloraEngine
import com.example.model.planting.PlantAnimationController
import com.example.model.planting.PlantSeedType
import com.example.model.planting.PlantedMeadowFlora
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val FlowerColorPalettes = listOf(
    Color(0xFFFF7DA8) to Color(0xFFFFD6E5),
    Color(0xFFFFC94D) to Color(0xFFFFF0A8),
    Color(0xFFB388FF) to Color(0xFFE3D1FF),
    Color(0xFF64B5F6) to Color(0xFFCAE9FF),
    Color(0xFFFF8A65) to Color(0xFFFFD3C4),
)

/**
 * World-space touch-through layer rendering all child-planted Meadow Flowers, Reed Grass,
 * and Dandelions synchronized with `cameraPanY`, wind, day/night lighting, and tree-level scaling.
 *
 * Automatically upgrades to PNG spritesheets when dropped into `assets/plants/sprites/<id>_sheet.png`.
 */
@Composable
fun PlantedMeadowFloraLayer(
    flora: List<PlantedMeadowFlora>,
    treeLevel: Int,
    cameraPanY: Float,
    dayNightProgress: Float,
    weatherProgress: Float,
    windStrength: Float,
    windDirection: Float,
    modifier: Modifier = Modifier,
) {
    if (flora.isEmpty()) return

    val context = LocalContext.current
    val density = LocalDensity.current.density
    val sortedFlora = remember(flora) { flora.sortedBy { it.normY } }

    val flowerSheet = remember(context) {
        PlantAssetCache.loadBitmap(context, PlantSeedType.MEADOW_FLOWER.spritesheetAssetPath)
    }
    val reedSheet = remember(context) {
        PlantAssetCache.loadBitmap(context, PlantSeedType.REED_GRASS.spritesheetAssetPath)
    }
    val dandelionSheet = remember(context) {
        PlantAssetCache.loadBitmap(context, PlantSeedType.MEADOW_DANDELION.spritesheetAssetPath)
    }

    val infinite = rememberInfiniteTransition(label = "planted_flora_wind")
    val windPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "flora_wind_phase",
    )

    val stemPath = remember { Path() }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val w = size.width
        val h = size.height
        val stemGreen = lerp(Color(0xFF3E9E3B), Color(0xFF1D4D28), dayNightProgress)
        val stemHighlight = lerp(Color(0xFF6DD35D), Color(0xFF2D6D38), dayNightProgress)

        sortedFlora.forEach { item ->
            val screenY = h * TreeGeometryHelper.worldToScreenNormY(item.normY, cameraPanY)
            if (screenY < -60f || screenY > h + 60f) return@forEach
            val baseX = w * item.normX
            val transform = PlantAnimationController.computeTransform(
                flora = item,
                treeLevel = treeLevel,
                windPhase = windPhase,
                windStrength = windStrength,
                windDirection = windDirection,
            )

            // Lv 11+ Dandelions render solely as tiny delicate white dots on the meadow grass
            if (item.type == PlantSeedType.MEADOW_DANDELION && transform.lod == FloraRenderLod.TINY_WHITE_DOT) {
                val dotR = MeadowFloraEngine.dandelionWhiteDotRadiusDp(treeLevel, item.normY) * density
                val whiteTone = lerp(Color(0xFFFFFDF6), Color(0xFFBBC9D8), dayNightProgress * 0.65f)
                val dotCount = (1 + (item.clusterLevel - 1)).coerceIn(1, 4)
                for (i in 0 until dotCount) {
                    val spreadAngle = (item.variantSeed + i * 113) % 360 * (PI / 180.0)
                    val spreadDist = if (i == 0) 0f else dotR * (1.8f + (i % 2) * 1.1f)
                    val dx = cos(spreadAngle).toFloat() * spreadDist
                    val dy = sin(spreadAngle).toFloat() * spreadDist * 0.45f
                    drawCircle(
                        color = whiteTone.copy(alpha = 0.88f),
                        radius = dotR * (if (i == 0) 1f else 0.78f),
                        center = Offset(baseX + dx, screenY + dy),
                    )
                }
                return@forEach
            }

            val heightDp = when (item.type) {
                PlantSeedType.MEADOW_FLOWER -> MeadowFloraEngine.flowerVisualHeightDp(treeLevel, item.normY, item.clusterLevel)
                PlantSeedType.REED_GRASS -> MeadowFloraEngine.reedVisualHeightDp(treeLevel, item.normY, item.clusterLevel)
                PlantSeedType.MEADOW_DANDELION -> MeadowFloraEngine.dandelionVisualHeightDp(treeLevel, item.normY, item.clusterLevel)
                else -> 16f
            }
            val heightPx = (heightDp * density).coerceAtLeast(3f)
            val anchorY = screenY + transform.offsetYFrac * heightPx

            if (transform.glowAlpha > 0.02f) {
                drawCircle(
                    color = Color(0xFFFFF59D).copy(alpha = transform.glowAlpha * 0.45f),
                    radius = heightPx * 0.92f,
                    center = Offset(baseX, anchorY - heightPx * 0.4f),
                )
            }

            val customSheet = when (item.type) {
                PlantSeedType.MEADOW_FLOWER -> flowerSheet
                PlantSeedType.REED_GRASS -> reedSheet
                PlantSeedType.MEADOW_DANDELION -> dandelionSheet
                else -> null
            }

            withTransform({
                scale(
                    scaleX = transform.scaleX,
                    scaleY = transform.scaleY,
                    pivot = Offset(baseX, anchorY),
                )
                rotate(
                    degrees = transform.swayDegrees,
                    pivot = Offset(baseX, anchorY),
                )
            }) {
                if (customSheet != null) {
                    val spec = PlantAnimationController.DEFAULT_SPEC
                    val cols = spec.columns.coerceAtLeast(1)
                    val rows = spec.rows.coerceAtLeast(1)
                    val cellW = (customSheet.width / cols).coerceAtLeast(1)
                    val cellH = (customSheet.height / rows).coerceAtLeast(1)
                    val col = transform.frameIndex % cols
                    val row = (transform.frameIndex / cols).coerceIn(0, rows - 1)
                    val drawW = (heightPx * (cellW.toFloat() / cellH.toFloat())).roundToInt().coerceAtLeast(1)
                    val drawH = heightPx.roundToInt().coerceAtLeast(1)
                    drawImage(
                        image = customSheet,
                        srcOffset = IntOffset(col * cellW, row * cellH),
                        srcSize = IntSize(cellW, cellH),
                        dstOffset = IntOffset((baseX - drawW * 0.5f).roundToInt(), (anchorY - drawH).roundToInt()),
                        dstSize = IntSize(drawW, drawH),
                        filterQuality = FilterQuality.High,
                    )
                } else {
                    when (item.type) {
                        PlantSeedType.MEADOW_FLOWER -> drawMeadowFlowerClusterArt(
                            origin = Offset(baseX, anchorY),
                            heightPx = heightPx,
                            clusterLevel = item.clusterLevel,
                            variantSeed = item.variantSeed,
                            stemGreen = stemGreen,
                            stemHighlight = stemHighlight,
                            dayNightProgress = dayNightProgress,
                            weatherProgress = weatherProgress,
                            scratchPath = stemPath,
                        )
                        PlantSeedType.REED_GRASS -> drawReedGrassClusterArt(
                            origin = Offset(baseX, anchorY),
                            heightPx = heightPx,
                            clusterLevel = item.clusterLevel,
                            variantSeed = item.variantSeed,
                            stemGreen = stemGreen,
                            stemHighlight = stemHighlight,
                            dayNightProgress = dayNightProgress,
                            scratchPath = stemPath,
                        )
                        PlantSeedType.MEADOW_DANDELION -> drawDetailedDandelionArt(
                            origin = Offset(baseX, anchorY),
                            heightPx = heightPx,
                            clusterLevel = item.clusterLevel,
                            variantSeed = item.variantSeed,
                            stemGreen = stemGreen,
                            dayNightProgress = dayNightProgress,
                        )
                        else -> Unit
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMeadowFlowerClusterArt(
    origin: Offset,
    heightPx: Float,
    clusterLevel: Int,
    variantSeed: Int,
    stemGreen: Color,
    stemHighlight: Color,
    dayNightProgress: Float,
    weatherProgress: Float,
    scratchPath: Path,
) {
    // Soft grass contact shadow
    drawOval(
        color = Color(0x28123015),
        topLeft = Offset(origin.x - heightPx * 0.48f, origin.y - heightPx * 0.10f),
        size = Size(heightPx * 0.96f, heightPx * 0.22f),
    )

    // Lush basal foliage leaves that expand as clusterLevel grows (1 -> 5)
    val leafCount = 2 + clusterLevel
    for (i in 0 until leafCount) {
        val side = if (i % 2 == 0) -1f else 1f
        val spread = (0.28f + (i / 2) * 0.16f) * heightPx * side
        val leafH = heightPx * (0.34f + (i % 2) * 0.08f)
        scratchPath.reset()
        scratchPath.moveTo(origin.x, origin.y)
        scratchPath.quadraticTo(
            origin.x + spread * 0.7f,
            origin.y - leafH * 0.9f,
            origin.x + spread,
            origin.y - leafH * 0.45f,
        )
        scratchPath.quadraticTo(
            origin.x + spread * 0.4f,
            origin.y - leafH * 0.1f,
            origin.x,
            origin.y,
        )
        drawPath(scratchPath, if (i % 2 == 0) stemGreen else stemHighlight, style = Fill)
    }

    // Number of blossoms grows from 1 -> 3 -> 5 -> 7 -> 9 for rich beautiful clumps
    val bloomCount = when (clusterLevel.coerceIn(1, 5)) {
        1 -> 1
        2 -> 3
        3 -> 5
        4 -> 7
        else -> 9
    }
    val paletteIdx = (if (variantSeed < 0) -variantSeed else variantSeed) % FlowerColorPalettes.size
    val (basePetal, lightPetal) = FlowerColorPalettes[paletteIdx]
    val petalColor = lerp(basePetal, Color(0xFF5D466E), dayNightProgress * 0.45f)
    val altPetalColor = lerp(lightPetal, Color(0xFF7B678E), dayNightProgress * 0.45f)
    val pollenColor = lerp(Color(0xFFFFEB6B), Color(0xFFB59F4E), dayNightProgress * 0.45f)
    val wetDim = 1f - weatherProgress * 0.12f

    for (b in 0 until bloomCount) {
        val frac = if (bloomCount == 1) 0f else (b.toFloat() / (bloomCount - 1) - 0.5f) * 2f
        val bx = origin.x + frac * heightPx * (0.36f + clusterLevel * 0.09f)
        val archLift = 1f - (frac * frac) * 0.30f
        val by = origin.y - heightPx * archLift * (0.78f + (b % 2) * 0.16f)
        val stemW = (heightPx * 0.075f).coerceAtLeast(1.2f)
        drawLine(
            color = stemGreen,
            start = origin,
            end = Offset(bx, by),
            strokeWidth = stemW,
            cap = StrokeCap.Round,
        )

        val headR = heightPx * (0.19f + (if (b == bloomCount / 2) 0.04f else 0f))
        val pColor = (if (b % 2 == 0) petalColor else altPetalColor).copy(alpha = wetDim)
        val petals = 5
        for (p in 0 until petals) {
            val a = (p * 2.0 * PI / petals + b * 0.4).toFloat()
            drawCircle(
                color = pColor,
                radius = headR * 0.55f,
                center = Offset(bx + cos(a) * headR * 0.58f, by + sin(a) * headR * 0.58f),
            )
        }
        drawCircle(color = pollenColor, radius = headR * 0.36f, center = Offset(bx, by))
    }
}

private fun DrawScope.drawReedGrassClusterArt(
    origin: Offset,
    heightPx: Float,
    clusterLevel: Int,
    variantSeed: Int,
    stemGreen: Color,
    stemHighlight: Color,
    dayNightProgress: Float,
    scratchPath: Path,
) {
    val stalkCount = (1 + clusterLevel).coerceIn(2, 5)
    val plumeMain = lerp(Color(0xFFFFEAB8), Color(0xFF938B7A), dayNightProgress * 0.55f)
    val plumeShadow = lerp(Color(0xFFD1A856), Color(0xFF6B5F49), dayNightProgress * 0.55f)

    // Side arching grass blades
    for (b in 0 until stalkCount + 1) {
        val side = if (b % 2 == 0) -1f else 1f
        val reachX = side * heightPx * (0.22f + (b % 3) * 0.12f)
        val tipY = origin.y - heightPx * (0.42f + (b % 2) * 0.16f)
        scratchPath.reset()
        scratchPath.moveTo(origin.x, origin.y)
        scratchPath.quadraticTo(origin.x + reachX * 0.45f, origin.y - heightPx * 0.38f, origin.x + reachX, tipY)
        drawPath(
            path = scratchPath,
            color = if (b % 2 == 0) stemGreen else stemHighlight,
            style = Stroke(width = (heightPx * 0.055f).coerceAtLeast(1.1f), cap = StrokeCap.Round),
        )
    }

    // Tall feathery plumes
    for (s in 0 until stalkCount) {
        val frac = if (stalkCount == 1) 0f else (s.toFloat() / (stalkCount - 1) - 0.5f) * 2f
        val leanDir = if ((variantSeed + s) % 2 == 0) 1f else -1f
        val topX = origin.x + frac * heightPx * 0.24f + leanDir * heightPx * 0.08f
        val topY = origin.y - heightPx * (0.80f + (1f - kotlin.math.abs(frac)) * 0.20f)
        drawLine(
            color = stemGreen,
            start = origin,
            end = Offset(topX, topY),
            strokeWidth = (heightPx * 0.05f).coerceAtLeast(1.0f),
            cap = StrokeCap.Round,
        )

        val plumeW = heightPx * 0.16f
        val plumeH = heightPx * 0.34f
        drawOval(
            color = plumeShadow,
            topLeft = Offset(topX - plumeW * 0.52f, topY - plumeH * 0.2f),
            size = Size(plumeW * 1.04f, plumeH),
        )
        drawOval(
            color = plumeMain,
            topLeft = Offset(topX - plumeW * 0.42f, topY - plumeH * 0.24f),
            size = Size(plumeW * 0.84f, plumeH * 0.86f),
        )
    }
}

private fun DrawScope.drawDetailedDandelionArt(
    origin: Offset,
    heightPx: Float,
    clusterLevel: Int,
    variantSeed: Int,
    stemGreen: Color,
    dayNightProgress: Float,
) {
    val count = clusterLevel.coerceIn(1, 4)
    val puffColor = lerp(Color(0xFFFCFCF7), Color(0xFFB3C3D4), dayNightProgress * 0.55f)
    val puffRim = lerp(Color(0xFFC8D6BF), Color(0xFF7B8E9C), dayNightProgress * 0.55f)

    for (i in 0 until count) {
        val frac = if (count == 1) 0f else (i.toFloat() / (count - 1) - 0.5f) * 2f
        val hx = origin.x + frac * heightPx * 0.48f + (((variantSeed + i) % 3) - 1) * heightPx * 0.06f
        val hy = origin.y - heightPx * (0.76f + (if (i == 0) 0.18f else 0f))
        drawLine(
            color = stemGreen,
            start = origin,
            end = Offset(hx, hy),
            strokeWidth = (heightPx * 0.065f).coerceAtLeast(0.9f),
            cap = StrokeCap.Round,
        )
        val r = heightPx * 0.24f
        drawCircle(color = puffColor, radius = r, center = Offset(hx, hy))
        drawCircle(
            color = puffRim,
            radius = r,
            center = Offset(hx, hy),
            style = Stroke(width = (r * 0.16f).coerceAtLeast(0.7f)),
        )
    }
}
