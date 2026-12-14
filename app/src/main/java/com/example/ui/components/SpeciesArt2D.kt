package com.example.ui.components

import android.content.res.Resources
import com.example.model.safeCoerceIn
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.model.CanopyClusterPlacement
import com.example.model.ModularTreeCanopyConfig
import com.example.model.SpeciesId
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.insect.InsectSpriteCatalog
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun KnowledgeTreeCanvas(
    stage: TreeStage,
    treeLevel: Int = TreeGeometryHelper.defaultLevelForStage(stage),
    cameraZoom: Float = TreeGeometryHelper.cameraZoomForLevel(treeLevel),
    cameraPanY: Float = 0f,
    levelUpTrigger: Int = 0,
    sproutTrigger: Int = 0,
    leafCount: Int,
    hiddenHealth: Float = 100f,
    treeVitality: Float = (hiddenHealth / 100f).coerceIn(0f, 1f),
    isTreeDead: Boolean,
    isHiddenForRebirth: Boolean = false,
    bounceTrigger: Int,
    shakeTrigger: Int = 0,
    lightRustleTrigger: Int = 0,
    gyroTiltX: Float = 0f,
    halfSuckPhase: Float,
    isDraggingNumber: Boolean,
    helperVineActive: Boolean,
    dayNightProgress: Float,
    weatherProgress: Float = 0f,
    panoramaScale: Float = 1f,
    isReverseOrderWave: Boolean = false,
    heightFractionOverride: Float? = null,
    treeBarkScars: List<com.example.model.TreeBarkScar> = emptyList(),
    barkWoodChipParticles: List<com.example.model.BarkWoodChipParticle> = emptyList(),
    isExitArmed: Boolean = false,
    windStrength: Float = 0.14f,
    windDirection: Float = 1f,
    xpProgress: Float = 0f,
    isRebirthingTree: Boolean = false,
    isVinePlanted: Boolean = false,
    vineGrowthProgress: Float = 0f,
    vineRootSide: Int = -1,
    vineWigglePhase: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val spec = remember(treeLevel) { TreeGeometryHelper.specForLevel(treeLevel) }
    val isModularTree = ModularTreeCanopyConfig.isModularLevel(treeLevel)

    // Lv 1–7: keep exact single-layer PNG rendering unchanged
    val legacyTreeBitmap = remember(isModularTree, spec.drawableResId) {
        if (isModularTree) {
            null
        } else {
            decodeSafeDrawableBitmap(context.resources, spec.drawableResId, maxEdgePx = 1536)
        }
    }

    // Lv 8–16: modular bare trunk + pre-decoded leaf cluster bitmaps (zero per-frame decoding)
    val modularTrunkResId = if (isModularTree) ModularTreeCanopyConfig.trunkDrawableForLevel(treeLevel) else 0
    val modularTrunkBitmap = remember(modularTrunkResId) {
        if (modularTrunkResId == 0) {
            null
        } else {
            decodeSafeDrawableBitmap(context.resources, modularTrunkResId, maxEdgePx = 1536)
        }
    }
    val canopyRecipe = remember(isModularTree, treeLevel) {
        if (isModularTree) ModularTreeCanopyConfig.canopyRecipeForLevel(treeLevel) else emptyList()
    }
    val backCanopyClusters = remember(canopyRecipe) { canopyRecipe.filter { it.isBackLayer } }
    val frontCanopyClusters = remember(canopyRecipe) { canopyRecipe.filterNot { it.isBackLayer } }
    val vineAnchorLayout = remember(isModularTree, treeLevel) {
        if (isModularTree) ModularTreeCanopyConfig.vineAnchorLayoutForLevel(treeLevel) else null
    }
    val vineScratch = remember { TreeClimbingVinesRenderer.VineDrawScratch() }
    val canopyBitmaps: Map<Int, ImageBitmap> = remember(canopyRecipe) {
        if (canopyRecipe.isEmpty()) {
            emptyMap()
        } else {
            buildMap {
                canopyRecipe.map { it.resId }.distinct().forEach { resId ->
                    decodeSafeDrawableBitmap(context.resources, resId, maxEdgePx = 1024)
                        ?.let { put(resId, it) }
                }
            }
        }
    }

    // Within the same zoom branch (e.g. 8->9 or 10->11), smoothly grow height over 380ms.
    // On entering Lv 12+ Ancient Tree, surge upward first then shrink smoothly alongside cameraZoom.
    // Across other zoom-out transitions (3->4, 7->8, 9->10, 13->14), snap heightFraction immediately.
    val heightFracAnim = remember { Animatable(spec.screenHeightFraction) }
    var lastObservedLevel by remember { mutableIntStateOf(treeLevel) }
    LaunchedEffect(treeLevel, heightFractionOverride) {
        if (heightFractionOverride != null) {
            lastObservedLevel = treeLevel
            return@LaunchedEffect
        }
        val prevLevel = lastObservedLevel
        lastObservedLevel = treeLevel
        val crossedIntoLv12 = prevLevel in 1 until TreeGeometryHelper.CLOUD_GAP_MIN_LEVEL &&
            treeLevel >= TreeGeometryHelper.CLOUD_GAP_MIN_LEVEL
        val zoomBranchChanged = TreeGeometryHelper.isStageZoomOutTransition(prevLevel, treeLevel)
        when {
            crossedIntoLv12 -> {
                heightFracAnim.animateTo(
                    targetValue = spec.screenHeightFraction * 1.36f,
                    animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                )
                heightFracAnim.animateTo(
                    targetValue = spec.screenHeightFraction,
                    animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                )
            }
            zoomBranchChanged -> heightFracAnim.snapTo(spec.screenHeightFraction)
            else -> heightFracAnim.animateTo(
                targetValue = spec.screenHeightFraction,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            )
        }
    }
    val animatedHeightFrac = heightFractionOverride ?: heightFracAnim.value

    // Smooth animated hiddenHealth (100f..0f) for natural 4-band foliage transitions & droop
    val effectiveTargetHealth = if (isTreeDead) 0f else hiddenHealth.coerceIn(0f, 100f)
    val animatedHealth by animateFloatAsState(
        targetValue = effectiveTargetHealth,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "tree_hidden_health",
    )

    // Old dead tree smoothly vanishes when "Gieo Hạt Hồi Sinh" is pressed
    val rebirthVisibility by animateFloatAsState(
        targetValue = if (isHiddenForRebirth) 0f else 1f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "tree_rebirth_visibility",
    )

    // Joyful sprout emergence from ground when the new Level 1 seedling grows!
    val sproutAnim = remember { Animatable(1f) }
    LaunchedEffect(sproutTrigger) {
        if (sproutTrigger > 0) {
            sproutAnim.snapTo(0.04f)
            sproutAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.50f, stiffness = 220f),
            )
        }
    }

    // Continuous sine phase for organic height-dependent canopy wind sway (read inside Canvas draw scope)
    val infinite = rememberInfiniteTransition(label = "tree_sway")
    val windPhaseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wind_phase",
    )

    val bounceAnim = remember { Animatable(1f) }
    LaunchedEffect(bounceTrigger) {
        if (bounceTrigger > 0) {
            bounceAnim.snapTo(1f)
            bounceAnim.animateTo(1.055f, animationSpec = tween(durationMillis = 100))
            bounceAnim.animateTo(1f, animationSpec = spring(dampingRatio = 0.52f))
        }
    }

    // 0.6s White-Gold light burst + gentle bounce every time the tree levels up or sprouts
    val levelUpGlowProgress = remember { Animatable(1f) }
    val levelUpBounceAnim = remember { Animatable(1f) }
    LaunchedEffect(levelUpTrigger, sproutTrigger) {
        if (levelUpTrigger > 0 || sproutTrigger > 0) {
            levelUpGlowProgress.snapTo(0f)
            levelUpGlowProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = TreeGeometryHelper.LEVEL_UP_GLOW_DURATION_MS,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }
    LaunchedEffect(levelUpTrigger) {
        if (levelUpTrigger > 0) {
            levelUpBounceAnim.snapTo(1f)
            levelUpBounceAnim.animateTo(1.08f, animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing))
            levelUpBounceAnim.animateTo(1f, animationSpec = spring(dampingRatio = 0.48f))
        }
    }

    val shakeProgress = remember { Animatable(1f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            shakeProgress.snapTo(0f)
            shakeProgress.animateTo(1f, animationSpec = tween(durationMillis = 560))
        }
    }
    val shakeWobble = if (shakeProgress.value < 0.999f && !isTreeDead) {
        val p = shakeProgress.value
        sin(p * 18.85f) * (1f - p) * 11.5f
    } else {
        0f
    }

    val lightRustleProgress = remember { Animatable(1f) }
    LaunchedEffect(lightRustleTrigger) {
        if (lightRustleTrigger > 0) {
            lightRustleProgress.snapTo(0f)
            lightRustleProgress.animateTo(1f, animationSpec = tween(durationMillis = 260))
        }
    }
    val lightRustleWobble = if (lightRustleProgress.value < 0.999f && !isTreeDead) {
        val p = lightRustleProgress.value
        sin(p * 12.56f) * (1f - p) * 3.8f
    } else {
        0f
    }

    // Smooth continuous vine growth (0f..1f) so climbing, draped swags & hanging vines unfold gracefully
    val targetVineGrowth = if (isModularTree && isVinePlanted && !isTreeDead && !isHiddenForRebirth && !isRebirthingTree) {
        vineGrowthProgress.coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedVineGrowth by animateFloatAsState(
        targetValue = targetVineGrowth,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "tree_vine_growth_progress",
    )

    // Smooth damped pendulum impulse exclusively for hanging/swag vines when the child shakes the tree
    val vineShakeSwingProgress = remember { Animatable(1f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0 && isModularTree && !isTreeDead) {
            vineShakeSwingProgress.snapTo(0f)
            vineShakeSwingProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1350, easing = LinearEasing),
            )
        }
    }
    val vinePendulumSwing = if (vineShakeSwingProgress.value < 0.999f && !isTreeDead) {
        val p = vineShakeSwingProgress.value
        val decay = (1f - p) * (1f - p)
        sin(p * 18.85f) * decay * 22f
    } else {
        0f
    }

    // Free Play 2-tap exit cue directly on the original Knowledge Tree:
    // Tap 1 smoothly glows warmly & gives a 1-beat organic breath alongside lightRustleTrigger.
    val exitArmedAlpha by animateFloatAsState(
        targetValue = if (isExitArmed && !isTreeDead) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "tree_exit_armed_alpha",
    )
    val exitArmedBreathAnim = remember { Animatable(1f) }
    LaunchedEffect(isExitArmed) {
        if (isExitArmed && !isTreeDead) {
            exitArmedBreathAnim.snapTo(1f)
            exitArmedBreathAnim.animateTo(1.036f, animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing))
            exitArmedBreathAnim.animateTo(1f, animationSpec = spring(dampingRatio = 0.56f))
        }
    }

    val rejectShake = if (halfSuckPhase > 0f && !isTreeDead) sin(halfSuckPhase * 28f) * 9f else 0f
    val combinedBounceScale = bounceAnim.value * levelUpBounceAnim.value * exitArmedBreathAnim.value

    Canvas(modifier = modifier) {
        if (rebirthVisibility <= 0.01f || !size.isSafeCanvasSize()) return@Canvas
        val windPhase = windPhaseState.value

        val cx = size.width * TreeGeometryHelper.TREE_CENTER_X
        val groundY = size.height * TreeGeometryHelper.worldToScreenNormY(
            worldNormY = TreeGeometryHelper.TREE_GROUND_Y,
            cameraPanY = cameraPanY,
        )

        // Exact 1:1 sync with TreeGeometryHelper.worldHeightFraction (0.30..2.35x H).
        // Panorama Overview shrink is handled cleanly by the outer WorldSpace graphicsLayer scale.
        val visibleHeightPx = size.height * animatedHeightFrac

        val glowT = levelUpGlowProgress.value
        val hasGlowBurst = glowT < 0.999f
        val glowEnvelope = if (hasGlowBurst) {
            val rise = (glowT / 0.22f).coerceIn(0f, 1f)
            val decay = (1f - ((glowT - 0.22f) / 0.78f).coerceIn(0f, 1f))
            (rise * decay * decay).coerceIn(0f, 1f)
        } else {
            0f
        }

        // White-gold radiant burst halo behind tree on level-up or seedling sprout (0.6s)
        if (glowEnvelope > 0.01f && !isTreeDead) {
            val auraCenterY = groundY - visibleHeightPx * 0.48f
            val auraCenter = Offset(cx, auraCenterY)
            val auraRadius = safeGradientRadius(visibleHeightPx * (0.68f + 0.34f * glowT), 40f)
            if (auraCenter.isFinitePoint()) {
                drawCircle(
                    brush = safeRadialGradient(
                        colors = listOf(
                            Color(0xFFFFFDF0).copy(alpha = 0.95f * glowEnvelope),
                            Color(0xFFFFE066).copy(alpha = 0.65f * glowEnvelope),
                            Color(0xFFFFCA28).copy(alpha = 0.22f * glowEnvelope),
                            Color.Transparent,
                        ),
                        center = auraCenter,
                        radius = auraRadius,
                    ),
                    radius = auraRadius,
                    center = auraCenter,
                )
            }
        }

        // Warm pulsing golden aura directly behind the real Knowledge Tree when armed for 2nd-tap exit
        if (exitArmedAlpha > 0.01f && !isTreeDead) {
            val pulse = 0.58f + 0.42f * sin(windPhase * 2.6f)
            val visualSpanPx = minOf(visibleHeightPx, size.height * 0.64f)
            val exitAuraCenter = Offset(cx, groundY - visualSpanPx * 0.48f)
            val exitAuraRadius = safeGradientRadius(
                maxOf(visualSpanPx * (0.76f + 0.08f * pulse), size.width * 0.16f),
                44f,
            )
            if (exitAuraCenter.isFinitePoint()) {
                drawCircle(
                    brush = safeRadialGradient(
                        0.00f to Color(0xFFFFFDE7).copy(alpha = (0.64f + 0.22f * pulse) * exitArmedAlpha),
                        0.42f to Color(0xFFFFE066).copy(alpha = (0.36f + 0.16f * pulse) * exitArmedAlpha),
                        0.76f to Color(0xFFFFCA28).copy(alpha = (0.14f + 0.08f * pulse) * exitArmedAlpha),
                        1.00f to Color.Transparent,
                        center = exitAuraCenter,
                        radius = exitAuraRadius,
                    ),
                    radius = exitAuraRadius,
                    center = exitAuraCenter,
                )
            }
        }

        // Sync visual droop directly to the 4 hiddenHealth bands
        val droopFactor = when {
            isTreeDead || animatedHealth <= 0f -> 1f
            animatedHealth >= 70f -> 0f
            animatedHealth >= 35f -> ((70f - animatedHealth) / 35f).coerceIn(0f, 1f) * 0.22f
            else -> 0.22f + ((35f - animatedHealth) / 34f).coerceIn(0f, 1f) * 0.78f
        }
        val droopScaleY = if (isTreeDead) 0.93f else 1f - droopFactor * 0.068f
        val droopScaleX = if (isTreeDead) 1.01f else 1f + droopFactor * 0.025f
        val droopLeanPx = if (isTreeDead) 0f else droopFactor * (visibleHeightPx * 0.026f)
        val emergenceScale = sproutAnim.value * rebirthVisibility

        // Compute true visible world-space vertical bounds before the outer Panorama Overview
        // graphicsLayer scale is applied, so tall Lv 8-16 trunks & crowns above y = 0 are never culled.
        val safeOverviewScale = panoramaScale.coerceIn(0.25f, 1f)
        val visibleWorldTopPx = TreeGeometryHelper.visibleWorldTopY(safeOverviewScale) * size.height - 64f
        val visibleWorldBottomPx = (
            TreeGeometryHelper.PANORAMA_PIVOT_Y +
                (1f - TreeGeometryHelper.PANORAMA_PIVOT_Y) / safeOverviewScale
            ) * size.height + 64f

        if (isModularTree && modularTrunkBitmap != null) {
            // =========================================================================
            // SPRINT D – BƯỚC D3: Modular 3-Layer Knowledge Tree (Lv 8–16)
            // Layer 1: Back Canopy (0.78x depth dim + independent wilt/day-night/rain)
            // Layer 2: Bare Woody Trunk (clean bark — NEVER yellow-wilted, 0.4x sway)
            // Layer 3: Front Canopy (100% independent wilt/day-night/rain + wind & shake)
            // =========================================================================
            val trunkImgW = modularTrunkBitmap.width
            val trunkImgH = modularTrunkBitmap.height
            val trunkAspect = trunkImgW.toFloat() / trunkImgH.toFloat().coerceAtLeast(1f)
            val trunkH = visibleHeightPx * ModularTreeCanopyConfig.trunkHeightRatioForLevel(treeLevel)
            val trunkWidthScale = ModularTreeCanopyConfig.modularTrunkWidthScaleForLevel(treeLevel)
            val trunkW = trunkH * trunkAspect * trunkWidthScale
            val trunkLeftX = cx - trunkW * 0.5f
            val trunkTopY = groundY - trunkH

            val gustFactor = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)
            val windMult = 1f + gustFactor * 1.95f
            val baseWindAmpPx = if (isTreeDead) {
                0f
            } else {
                (visibleHeightPx * 0.022f).coerceIn(4f, 20f) * (1f - droopFactor * 0.55f) * windMult
            }
            val windLeanPx = if (isTreeDead) 0f else windDirection * (10f + visibleHeightPx * 0.028f).coerceAtMost(34f) * gustFactor
            val activeShakeSignal = if (isTreeDead) 0f else (shakeWobble + lightRustleWobble + rejectShake)
            val baseLateralPx = if (isTreeDead) {
                0f
            } else {
                gyroTiltX * 14f + activeShakeSignal * 1.4f + droopLeanPx + windLeanPx
            }

            // Trunk sways solidly (~0.40x) while canopy foliage rustles more expressively
            val trunkWindAmpPx = baseWindAmpPx * 0.40f
            val trunkLateralPx = if (isTreeDead) {
                0f
            } else {
                gyroTiltX * 8f + activeShakeSignal * 0.65f + droopLeanPx * 0.55f + windLeanPx * 0.50f
            }

            // Precompute the 3 independent ColorFilters once per frame (zero per-strip / per-cluster churn)
            val backCanopyFilter = TreeGeometryHelper.modularCanopyColorMatrixValues(
                hiddenHealth = animatedHealth,
                isTreeDead = isTreeDead,
                dayNightProgress = dayNightProgress,
                weatherProgress = weatherProgress,
                depthBrightness = 0.78f,
            )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }

            val trunkFilter = TreeGeometryHelper.modularTrunkColorMatrixValues(
                isTreeDead = isTreeDead,
                dayNightProgress = dayNightProgress,
                weatherProgress = weatherProgress,
            )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }

            val frontCanopyFilter = TreeGeometryHelper.modularCanopyColorMatrixValues(
                hiddenHealth = animatedHealth,
                isTreeDead = isTreeDead,
                dayNightProgress = dayNightProgress,
                weatherProgress = weatherProgress,
                depthBrightness = 1.0f,
            )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }

            // Low-health foliage shrinkage & selective outer shedding (revealing bare branches cleanly!)
            val severeWiltT = when {
                isTreeDead || animatedHealth <= 0f -> 1f
                animatedHealth >= 35f -> 0f
                else -> ((35f - animatedHealth) / 35f).coerceIn(0f, 1f)
            }
            val swayUnitPx = density.coerceAtLeast(1f)

            fun DrawScope.drawModularCanopyLayer(
                clusters: List<CanopyClusterPlacement>,
                colorFilter: ColorFilter?,
            ) {
                val totalCount = clusters.size.coerceAtLeast(1)
                clusters.forEachIndexed { idx, cluster ->
                    val leafBitmap = canopyBitmaps[cluster.resId] ?: return@forEachIndexed

                    // At very low health (<30 HP) or dead, shed a few outer/accent clusters gradually
                    val isShedCandidate = !cluster.isBackLayer && idx >= (totalCount * 0.55f).toInt()
                    val shedAlpha = if (isShedCandidate && severeWiltT > 0.25f) {
                        val shedProgress = ((severeWiltT - 0.25f) / 0.65f).coerceIn(0f, 1f)
                        val stagger = ((idx % 3) * 0.14f)
                        (1f - ((shedProgress - stagger) / (1f - stagger).coerceAtLeast(0.2f)).coerceIn(0f, 1f))
                    } else {
                        1f
                    }
                    val finalAlpha = rebirthVisibility * shedAlpha
                    if (finalAlpha <= 0.02f) return@forEachIndexed

                    // Gentle leaf shrinkage as health drops into the critical band
                    val healthClusterScale = if (isTreeDead) {
                        0.82f
                    } else {
                        1f - severeWiltT * if (cluster.isBackLayer) 0.10f else 0.15f
                    }

                    val leafAspect = leafBitmap.width.toFloat() / leafBitmap.height.toFloat().coerceAtLeast(1f)
                    val clusterWidthStretch = 1f + (trunkWidthScale - 1f) * 0.65f
                    val dstW = trunkH * cluster.widthFrac * healthClusterScale * clusterWidthStretch
                    val dstH = dstW / leafAspect.coerceAtLeast(0.2f)

                    // Height above ground for matching trunk branch sway at the cluster's anchor point
                    val hFromBase = (1f - cluster.offsetYFrac).coerceIn(0.45f, 1.05f)
                    val bendWeight = (hFromBase * hFromBase).coerceAtMost(1.1f)
                    val branchFollowDx = if (isTreeDead) {
                        0f
                    } else {
                        sin(windPhase + hFromBase * 2.15f) * trunkWindAmpPx * bendWeight +
                            trunkLateralPx * bendWeight
                    }
                    val droopDy = if (isTreeDead) 0f else droopFactor * visibleHeightPx * 0.028f * bendWeight

                    // Independent per-cluster breathing wind motion (~1.6..2.8 deg, ~1.5..2.8 dp), amplified during gusts
                    val clusterWindSin = sin(windPhase + cluster.swayPhase)
                    val clusterWindDoubleSin = sin(windPhase * 2f + cluster.swayPhase * 1.3f)
                    val clusterGustLeanDx = if (isTreeDead) 0f else windLeanPx * (0.45f + 0.55f * bendWeight)
                    val independentDx = if (isTreeDead) 0f else clusterWindSin * (2.1f * swayUnitPx * windMult) * (1f - droopFactor * 0.45f) + clusterGustLeanDx
                    val independentDy = if (isTreeDead) 0f else clusterWindDoubleSin * (0.95f * swayUnitPx * windMult) * (1f - droopFactor * 0.45f)
                    val independentRotDeg = if (isTreeDead) {
                        0f
                    } else {
                        val ampDeg = (1.7f + ((idx % 3) * 0.45f)) * windMult
                        (clusterWindSin * ampDeg + windDirection * gustFactor * 4.5f) * (1f - droopFactor * 0.45f)
                    }

                    // Expressive rustle amplification when the child shakes or taps the tree
                    val shakePhaseBias = 0.78f + 0.35f * sin(cluster.swayPhase * 2.3f)
                    val shakeClusterDx = if (isTreeDead) 0f else activeShakeSignal * 1.15f * shakePhaseBias
                    val shakeClusterDy = if (isTreeDead) 0f else activeShakeSignal * 0.22f * sin(cluster.swayPhase * 3.1f)
                    val shakeClusterRotDeg = if (isTreeDead) 0f else activeShakeSignal * 0.58f * shakePhaseBias

                    val centerX = cx + trunkH * cluster.offsetXFrac * trunkWidthScale + branchFollowDx + independentDx + shakeClusterDx
                    val centerY = trunkTopY + trunkH * cluster.offsetYFrac + droopDy + independentDy + shakeClusterDy

                    // Viewport culling with generous margin for rotated clusters and Panorama Overview
                    val cullMargin = maxOf(dstW, dstH) * 0.70f + 48f
                    if (centerY + cullMargin < visibleWorldTopPx || centerY - cullMargin > visibleWorldBottomPx) {
                        return@forEachIndexed
                    }

                    val dstWInt = dstW.roundToInt().coerceAtLeast(1)
                    val dstHInt = dstH.roundToInt().coerceAtLeast(1)
                    val totalRotDeg = cluster.rotationDeg + independentRotDeg + shakeClusterRotDeg

                    withTransform({
                        translate(left = centerX, top = centerY)
                        if (totalRotDeg != 0f) {
                            rotate(degrees = totalRotDeg, pivot = Offset.Zero)
                        }
                        if (cluster.flipX) {
                            scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                        }
                    }) {
                        drawImage(
                            image = leafBitmap,
                            dstOffset = IntOffset(-dstWInt / 2, -dstHInt / 2),
                            dstSize = IntSize(dstWInt, dstHInt),
                            alpha = finalAlpha,
                            colorFilter = colorFilter,
                            filterQuality = FilterQuality.Low,
                        )
                    }
                }
            }

            val vineHealth01 = (animatedHealth / 100f).coerceIn(0f, 1f)
            val vineGrowthSpec = TreeGeometryHelper.computeTreeVineGrowthSpec(
                treeLevel = treeLevel,
                vineGrowthProgress = animatedVineGrowth,
                isVinePlanted = isVinePlanted,
                health01 = vineHealth01,
                isRaining = weatherProgress > 0.35f,
                isTreeDead = isTreeDead,
                isHiddenForRebirth = isHiddenForRebirth || isRebirthingTree,
            )
            val effectiveVineWindPhase = windPhase + vineWigglePhase
            val modularBarkHalfWPx = (
                size.width * TreeGeometryHelper.trunkBarkHalfWidthNorm(
                    level = treeLevel,
                    viewportWidthOverHeight = size.width / size.height.coerceAtLeast(1f),
                    cameraZoom = cameraZoom,
                    heightFraction = animatedHeightFrac,
                )
                ).safeCoerceIn(10f, trunkW * 0.42f)

            withTransform({
                scale(
                    scaleX = combinedBounceScale * droopScaleX * emergenceScale,
                    scaleY = combinedBounceScale * droopScaleY * emergenceScale,
                    pivot = Offset(cx, groundY),
                )
            }) {
                // LAYER 1: Back canopy depth layer (`isBackLayer == true`)
                drawModularCanopyLayer(
                    clusters = backCanopyClusters,
                    colorFilter = backCanopyFilter,
                )

                // LAYER 2: Back-Wrap Vines (drawn immediately behind bare trunk, ~0.76x dimmed)
                if (vineGrowthSpec.isActive && vineAnchorLayout != null) {
                    with(TreeClimbingVinesRenderer) {
                        drawBackTrunkVines(
                            scratch = vineScratch,
                            growthSpec = vineGrowthSpec,
                            anchorLayout = vineAnchorLayout,
                            stage = stage,
                            treeLevel = treeLevel,
                            vineRootSide = vineRootSide,
                            cx = cx,
                            groundY = groundY,
                            trunkTopY = trunkTopY,
                            trunkH = trunkH,
                            trunkWidthScale = trunkWidthScale,
                            visibleHeightPx = visibleHeightPx,
                            barkHalfWidthPx = modularBarkHalfWPx,
                            cameraPanY = cameraPanY,
                            windPhase = effectiveVineWindPhase,
                            windStrength = windStrength,
                            trunkWindAmpPx = trunkWindAmpPx,
                            trunkLateralPx = trunkLateralPx,
                            droopFactor = droopFactor,
                            health01 = vineHealth01,
                            dayNightProgress = dayNightProgress,
                            weatherProgress = weatherProgress,
                            visibilityAlpha = rebirthVisibility,
                            visibleWorldTopPx = visibleWorldTopPx,
                            visibleWorldBottomPx = visibleWorldBottomPx,
                        )
                    }
                }

                // LAYER 3: Bare woody trunk (`tree_trunk_lv8..16`, sturdy 0.4x wind sway)
                val stripCount = 12
                val trunkWInt = trunkW.roundToInt().coerceAtLeast(1)
                for (i in 0 until stripCount) {
                    val srcY0 = (i * trunkImgH) / stripCount
                    val srcY1 = ((i + 1) * trunkImgH) / stripCount
                    val sliceSrcH = (srcY1 - srcY0).coerceAtLeast(1)

                    val stripNormMid = (i + 0.5f) / stripCount.toFloat()
                    val hFromBase = (1f - stripNormMid).coerceIn(0f, 1f)
                    val bendWeight = hFromBase * hFromBase

                    val droopDy = if (isTreeDead) 0f else droopFactor * visibleHeightPx * 0.018f * bendWeight
                    val dstY0 = trunkTopY + (srcY0.toFloat() / trunkImgH) * trunkH + droopDy
                    val dstY1 = trunkTopY + (srcY1.toFloat() / trunkImgH) * trunkH + droopDy

                    if (dstY1 < visibleWorldTopPx || dstY0 > visibleWorldBottomPx) continue

                    val sineOffset = if (isTreeDead) {
                        0f
                    } else {
                        sin(windPhase + hFromBase * 2.15f) * trunkWindAmpPx * bendWeight
                    }
                    val stripDx = sineOffset + trunkLateralPx * bendWeight
                    val seamOverlap = if (i < stripCount - 1) 1 else 0
                    val dstH = ceil(dstY1 - dstY0).toInt().coerceAtLeast(1) + seamOverlap

                    drawImage(
                        image = modularTrunkBitmap,
                        srcOffset = IntOffset(0, srcY0),
                        srcSize = IntSize(trunkImgW, sliceSrcH),
                        dstOffset = IntOffset((trunkLeftX + stripDx).roundToInt(), dstY0.roundToInt()),
                        dstSize = IntSize(trunkWInt, dstH),
                        alpha = rebirthVisibility,
                        colorFilter = trunkFilter,
                        filterQuality = FilterQuality.Low,
                    )
                }

                // Trunk bark scars & wood chips directly on bare trunk bark
                if (treeBarkScars.isNotEmpty() || barkWoodChipParticles.isNotEmpty()) {
                    with(TreeBarkDamageRenderer) {
                        drawTreeBarkScarsOnTrunk(
                            scars = treeBarkScars,
                            cx = cx,
                            groundY = groundY,
                            trunkHeightPx = trunkH,
                            visibleHeightPx = visibleHeightPx,
                            barkHalfWidthPx = modularBarkHalfWPx,
                            windPhase = windPhase,
                            trunkWindAmpPx = trunkWindAmpPx,
                            trunkLateralPx = trunkLateralPx,
                            droopFactor = droopFactor,
                            dayNightProgress = dayNightProgress,
                            visibilityAlpha = rebirthVisibility,
                            isTreeDead = isTreeDead,
                            visibleWorldTopPx = visibleWorldTopPx,
                            visibleWorldBottomPx = visibleWorldBottomPx,
                        )
                        drawBarkWoodChips(
                            chips = barkWoodChipParticles,
                            cameraPanY = cameraPanY,
                            dayNightProgress = dayNightProgress,
                            visibilityAlpha = rebirthVisibility,
                            isTreeDead = isTreeDead,
                        )
                    }
                }

                // LAYER 4: Front-Wrap Vines (with bark contact shadow) + Draped 2-End Swag Vines + Single-End Hanging Vines
                // (drawn strictly OVER trunk bark and strictly UNDER Layer 5 Front Canopy)
                if (vineGrowthSpec.isActive && vineAnchorLayout != null) {
                    with(TreeClimbingVinesRenderer) {
                        drawFrontTrunkAndCanopyVines(
                            scratch = vineScratch,
                            growthSpec = vineGrowthSpec,
                            anchorLayout = vineAnchorLayout,
                            stage = stage,
                            treeLevel = treeLevel,
                            cameraZoom = cameraZoom,
                            vineRootSide = vineRootSide,
                            cx = cx,
                            groundY = groundY,
                            trunkTopY = trunkTopY,
                            trunkH = trunkH,
                            trunkWidthScale = trunkWidthScale,
                            visibleHeightPx = visibleHeightPx,
                            barkHalfWidthPx = modularBarkHalfWPx,
                            cameraPanY = cameraPanY,
                            windPhase = effectiveVineWindPhase,
                            windStrength = windStrength,
                            windDirection = windDirection,
                            trunkWindAmpPx = trunkWindAmpPx,
                            trunkLateralPx = trunkLateralPx,
                            windLeanPx = windLeanPx,
                            activeShakeSignal = activeShakeSignal,
                            vinePendulumSwing = vinePendulumSwing,
                            droopFactor = droopFactor,
                            health01 = vineHealth01,
                            dayNightProgress = dayNightProgress,
                            weatherProgress = weatherProgress,
                            visibilityAlpha = rebirthVisibility,
                            visibleWorldTopPx = visibleWorldTopPx,
                            visibleWorldBottomPx = visibleWorldBottomPx,
                        )
                    }
                }

                // LAYER 5: Front canopy clusters (`isBackLayer == false`) — covers & hides all vine upper tips/anchors
                drawModularCanopyLayer(
                    clusters = frontCanopyClusters,
                    colorFilter = frontCanopyFilter,
                )

                // Bright white-gold core flash over tree for 0.6s on level up or sprout
                if (glowEnvelope > 0.02f && !isTreeDead) {
                    val flashCenter = Offset(cx, groundY - visibleHeightPx * 0.50f)
                    val flashR = safeGradientRadius(visibleHeightPx * 0.56f, 36f)
                    if (flashCenter.isFinitePoint()) {
                        drawCircle(
                            brush = safeRadialGradient(
                                colors = listOf(
                                    Color(0xFFFFFFFF).copy(alpha = 0.72f * glowEnvelope),
                                    Color(0xFFFFF199).copy(alpha = 0.36f * glowEnvelope),
                                    Color.Transparent,
                                ),
                                center = flashCenter,
                                radius = flashR,
                            ),
                            radius = flashR,
                            center = flashCenter,
                            blendMode = BlendMode.Plus,
                        )
                    }
                }
            }
        } else if (legacyTreeBitmap != null) {
            // =========================================================================
            // Lv 1–7: Original Single-Layer Knowledge Tree (100% preserved unchanged)
            // =========================================================================
            val imgW = legacyTreeBitmap.width
            val imgH = legacyTreeBitmap.height
            val aspect = imgW.toFloat() / imgH.toFloat().coerceAtLeast(1f)
            val canvasH = visibleHeightPx / spec.pngVisibleHeightRatio.coerceAtLeast(0.1f)
            val canvasW = canvasH * aspect
            val bottomPadPx = canvasH * spec.pngBottomPadRatio
            val leftX = cx - canvasW * 0.5f
            val topY = groundY - canvasH + bottomPadPx

            val deadColorFilter = if (isTreeDead || animatedHealth <= 0f) {
                TreeGeometryHelper.treeHealthColorMatrixValues(
                    hiddenHealth = 0f,
                    isTreeDead = true,
                    canopyWeight = 1f,
                    dayNightProgress = dayNightProgress,
                )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
            } else {
                null
            }

            withTransform({
                scale(
                    scaleX = combinedBounceScale * droopScaleX * emergenceScale,
                    scaleY = combinedBounceScale * droopScaleY * emergenceScale,
                    pivot = Offset(cx, groundY),
                )
            }) {
                val stripCount = 12
                val gustFactor = ((windStrength - 0.14f) / 0.86f).coerceIn(0f, 1f)
                val windMult = 1f + gustFactor * 1.95f
                val windAmpPx = if (isTreeDead) {
                    0f
                } else {
                    (visibleHeightPx * 0.022f).coerceIn(4f, 20f) * (1f - droopFactor * 0.55f) * windMult
                }
                val windLeanPx = if (isTreeDead) 0f else windDirection * (8f + visibleHeightPx * 0.026f).coerceAtMost(26f) * gustFactor
                val lateralPx = if (isTreeDead) {
                    0f
                } else {
                    gyroTiltX * 14f + (shakeWobble + lightRustleWobble + rejectShake) * 1.4f + droopLeanPx + windLeanPx
                }

                val uniformHealthyFilter: ColorFilter? = if (!isTreeDead && animatedHealth >= 70f) {
                    if (dayNightProgress <= 0.01f) {
                        null
                    } else {
                        TreeGeometryHelper.treeHealthColorMatrixValues(
                            hiddenHealth = animatedHealth,
                            isTreeDead = false,
                            canopyWeight = 0f,
                            dayNightProgress = dayNightProgress,
                        )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
                    }
                } else {
                    null
                }
                val isHealthyUniform = !isTreeDead && animatedHealth >= 70f
                val canvasWInt = canvasW.roundToInt().coerceAtLeast(1)

                for (i in 0 until stripCount) {
                    val srcY0 = (i * imgH) / stripCount
                    val srcY1 = ((i + 1) * imgH) / stripCount
                    val sliceSrcH = (srcY1 - srcY0).coerceAtLeast(1)

                    val stripNormMid = (i + 0.5f) / stripCount.toFloat()
                    val hFromBase = (1f - stripNormMid).coerceIn(0f, 1f)
                    val bendWeight = hFromBase * hFromBase

                    val droopDy = if (isTreeDead) 0f else droopFactor * visibleHeightPx * 0.028f * bendWeight
                    val dstY0 = topY + (srcY0.toFloat() / imgH) * canvasH + droopDy
                    val dstY1 = topY + (srcY1.toFloat() / imgH) * canvasH + droopDy

                    if (dstY1 < visibleWorldTopPx || dstY0 > visibleWorldBottomPx) continue

                    val sineOffset = if (isTreeDead) {
                        0f
                    } else {
                        sin(windPhase + hFromBase * 2.15f) * windAmpPx * bendWeight
                    }
                    val stripDx = sineOffset + lateralPx * bendWeight
                    val seamOverlap = if (i < stripCount - 1) 1 else 0
                    val dstH = ceil(dstY1 - dstY0).toInt().coerceAtLeast(1) + seamOverlap

                    val stripColorFilter = when {
                        isTreeDead || animatedHealth <= 0f -> deadColorFilter
                        isHealthyUniform -> uniformHealthyFilter
                        else -> {
                            val canopyMask = ((hFromBase - 0.22f) / 0.50f).coerceIn(0f, 1f)
                            val stripMatrix = TreeGeometryHelper.treeHealthColorMatrixValues(
                                hiddenHealth = animatedHealth,
                                isTreeDead = false,
                                canopyWeight = canopyMask,
                                dayNightProgress = dayNightProgress,
                            )
                            stripMatrix?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
                        }
                    }

                    drawImage(
                        image = legacyTreeBitmap,
                        srcOffset = IntOffset(0, srcY0),
                        srcSize = IntSize(imgW, sliceSrcH),
                        dstOffset = IntOffset((leftX + stripDx).roundToInt(), dstY0.roundToInt()),
                        dstSize = IntSize(canvasWInt, dstH),
                        alpha = rebirthVisibility,
                        colorFilter = stripColorFilter,
                        filterQuality = FilterQuality.Low,
                    )
                }

                if (treeBarkScars.isNotEmpty() || barkWoodChipParticles.isNotEmpty()) {
                    val barkHalfWPx = (
                        size.width * TreeGeometryHelper.trunkBarkHalfWidthNorm(
                            level = treeLevel,
                            viewportWidthOverHeight = size.width / size.height.coerceAtLeast(1f),
                            cameraZoom = cameraZoom,
                            heightFraction = animatedHeightFrac,
                        )
                        ).safeCoerceIn(8f, canvasW * 0.24f)
                    with(TreeBarkDamageRenderer) {
                        drawTreeBarkScarsOnTrunk(
                            scars = treeBarkScars,
                            cx = cx,
                            groundY = groundY,
                            trunkHeightPx = visibleHeightPx * 0.65f,
                            visibleHeightPx = visibleHeightPx,
                            barkHalfWidthPx = barkHalfWPx,
                            windPhase = windPhase,
                            trunkWindAmpPx = windAmpPx * 0.40f,
                            trunkLateralPx = lateralPx * 0.45f,
                            droopFactor = droopFactor,
                            dayNightProgress = dayNightProgress,
                            visibilityAlpha = rebirthVisibility,
                            isTreeDead = isTreeDead,
                            visibleWorldTopPx = visibleWorldTopPx,
                            visibleWorldBottomPx = visibleWorldBottomPx,
                        )
                        drawBarkWoodChips(
                            chips = barkWoodChipParticles,
                            cameraPanY = cameraPanY,
                            dayNightProgress = dayNightProgress,
                            visibilityAlpha = rebirthVisibility,
                            isTreeDead = isTreeDead,
                        )
                    }
                }

                // Bright white-gold core flash over tree for 0.6s on level up or sprout
                if (glowEnvelope > 0.02f && !isTreeDead) {
                    val flashCenter = Offset(cx, groundY - visibleHeightPx * 0.50f)
                    val flashR = safeGradientRadius(visibleHeightPx * 0.56f, 36f)
                    if (flashCenter.isFinitePoint()) {
                        drawCircle(
                            brush = safeRadialGradient(
                                colors = listOf(
                                    Color(0xFFFFFFFF).copy(alpha = 0.72f * glowEnvelope),
                                    Color(0xFFFFF199).copy(alpha = 0.36f * glowEnvelope),
                                    Color.Transparent,
                                ),
                                center = flashCenter,
                                radius = flashR,
                            ),
                            radius = flashR,
                            center = flashCenter,
                            blendMode = BlendMode.Plus,
                        )
                    }
                }
            }
        }

        // Soft warm sunlit shimmer & twinkling sparkles directly over the real Knowledge Tree when armed
        if (exitArmedAlpha > 0.02f && !isTreeDead) {
            val pulse = 0.55f + 0.45f * sin(windPhase * 2.6f)
            val visualSpanPx = minOf(visibleHeightPx, size.height * 0.64f)
            val shimmerCenter = Offset(cx, groundY - visualSpanPx * 0.46f)
            val shimmerR = safeGradientRadius(maxOf(visualSpanPx * 0.52f, size.width * 0.12f), 32f)
            if (shimmerCenter.isFinitePoint()) {
                drawCircle(
                    brush = safeRadialGradient(
                        0.00f to Color(0xFFFFF9C4).copy(alpha = (0.22f + 0.14f * pulse) * exitArmedAlpha),
                        0.60f to Color(0xFFFFE082).copy(alpha = (0.10f + 0.08f * pulse) * exitArmedAlpha),
                        1.00f to Color.Transparent,
                        center = shimmerCenter,
                        radius = shimmerR,
                    ),
                    radius = shimmerR,
                    center = shimmerCenter,
                )
            }
            val sparkleOffsets = listOf(
                Triple(Offset(cx + visualSpanPx * 0.24f, groundY - visualSpanPx * 0.68f), 7.5f, 0.0f),
                Triple(Offset(cx - visualSpanPx * 0.22f, groundY - visualSpanPx * 0.46f), 6.2f, 2.1f),
                Triple(Offset(cx + visualSpanPx * 0.18f, groundY - visualSpanPx * 0.24f), 5.6f, 4.2f),
            )
            for ((sPos, baseR, phaseShift) in sparkleOffsets) {
                val tw = (0.42f + 0.58f * sin(windPhase * 3.4f + phaseShift)).coerceIn(0f, 1f)
                val starR = (baseR * density * 0.42f).coerceIn(3.5f, 11f) * (0.72f + 0.28f * tw)
                val inner = starR * 0.34f
                val starPath = Path().apply {
                    moveTo(sPos.x, sPos.y - starR)
                    lineTo(sPos.x + inner, sPos.y - inner)
                    lineTo(sPos.x + starR, sPos.y)
                    lineTo(sPos.x + inner, sPos.y + inner)
                    lineTo(sPos.x, sPos.y + starR)
                    lineTo(sPos.x - inner, sPos.y + inner)
                    lineTo(sPos.x - starR, sPos.y)
                    lineTo(sPos.x - inner, sPos.y - inner)
                    close()
                }
                drawPath(
                    path = starPath,
                    color = Color(0xFFFFFDE7).copy(alpha = 0.90f * tw * exitArmedAlpha),
                )
            }
        }

        // Support Vine wrapping the trunk (FL-03)
        if (helperVineActive && !isTreeDead) {
            val trunkH = visibleHeightPx * 0.52f
            val trunkW = (size.width * 0.075f * TreeGeometryHelper.scaleFactor(stage)).coerceAtLeast(14f)
            val vinePath = Path().apply {
                moveTo(cx - trunkW * 0.65f, groundY)
                cubicTo(
                    cx + trunkW * 0.9f, groundY - trunkH * 0.3f,
                    cx - trunkW * 0.9f, groundY - trunkH * 0.6f,
                    cx + trunkW * 0.4f, groundY - trunkH * 0.92f,
                )
            }
            drawPath(vinePath, color = Color(0xFF56CC4E), style = Stroke(8f, cap = StrokeCap.Round))
            drawCircle(Color(0xFFFFD84D), 9f, Offset(cx + trunkW * 0.4f, groundY - trunkH * 0.5f))
            drawCircle(Color(0xFFFF80AB), 8f, Offset(cx - trunkW * 0.4f, groundY - trunkH * 0.72f))
        }

        // Tree mouth / absorption zone indicator (always anchored in LOWER_ROOT world space)
        val mouthY = size.height * TreeGeometryHelper.worldToScreenNormY(
            worldNormY = TreeGeometryHelper.treeMouthYNorm(stage, treeLevel),
            cameraPanY = cameraPanY,
        )
        if (!isTreeDead && isReverseOrderWave) {
            val crownPulse = 0.5f + 0.5f * sin(windPhase * 2f)
            val auraR = (visibleHeightPx * 0.17f).coerceIn(30f, 64f) * (0.94f + crownPulse * 0.14f)
            val mouthCenter = Offset(cx, mouthY)
            val mouthHaloR = safeGradientRadius(auraR * 1.65f)
            if (mouthCenter.isFinitePoint()) {
                drawCircle(
                    brush = safeRadialGradient(
                        colors = listOf(
                            Color(0xFFFFD54F).copy(alpha = 0.44f + crownPulse * 0.18f),
                            Color(0xFF9C27B0).copy(alpha = 0.36f + crownPulse * 0.16f),
                            Color(0xFF6A1B9A).copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        center = mouthCenter,
                        radius = mouthHaloR,
                    ),
                    radius = mouthHaloR,
                    center = mouthCenter,
                )
            }
            drawCircle(
                color = Color(0xFFAB47BC).copy(alpha = 0.72f),
                radius = auraR,
                center = Offset(cx, mouthY),
                style = Stroke(width = 5f),
            )
            drawCircle(
                color = Color(0xFFFFD54F).copy(alpha = 0.90f),
                radius = auraR * 0.78f,
                center = Offset(cx, mouthY),
                style = Stroke(width = 3.2f),
            )

            // Cute 3-peak golden crown perched atop the mouth aura
            val crownW = (auraR * 0.92f).coerceIn(24f, 44f)
            val crownH = crownW * 0.52f
            val crownBaseY = mouthY - auraR * 0.72f
            val crownPath = Path().apply {
                moveTo(cx - crownW * 0.50f, crownBaseY)
                lineTo(cx - crownW * 0.56f, crownBaseY - crownH * 0.78f)
                lineTo(cx - crownW * 0.22f, crownBaseY - crownH * 0.36f)
                lineTo(cx, crownBaseY - crownH)
                lineTo(cx + crownW * 0.22f, crownBaseY - crownH * 0.36f)
                lineTo(cx + crownW * 0.56f, crownBaseY - crownH * 0.78f)
                lineTo(cx + crownW * 0.50f, crownBaseY)
                close()
            }
            drawPath(crownPath, color = Color(0xFFFFD54F))
            drawPath(crownPath, color = Color(0xFF7B1FA2), style = Stroke(width = 2.6f, cap = StrokeCap.Round))
            // Tiny purple gem in crown center
            drawCircle(Color(0xFF9C27B0), crownH * 0.14f, Offset(cx, crownBaseY - crownH * 0.28f))

            // Small downward arrow icon inside the aura signaling "Largest -> Smallest"
            val arrowTop = mouthY - auraR * 0.22f
            val arrowBot = mouthY + auraR * 0.26f
            val arrowHalfW = auraR * 0.22f
            drawLine(
                color = Color(0xFFFFF59D),
                start = Offset(cx, arrowTop),
                end = Offset(cx, arrowBot),
                strokeWidth = 5.5f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFFFF59D),
                start = Offset(cx - arrowHalfW, arrowBot - arrowHalfW * 0.85f),
                end = Offset(cx, arrowBot),
                strokeWidth = 5.5f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFFFF59D),
                start = Offset(cx + arrowHalfW, arrowBot - arrowHalfW * 0.85f),
                end = Offset(cx, arrowBot),
                strokeWidth = 5.5f,
                cap = StrokeCap.Round,
            )
        }
        if (!isTreeDead && (isDraggingNumber || halfSuckPhase > 0f)) {
            val ringColor = when {
                halfSuckPhase > 0f -> Color(0xFFFF6B6B)
                isReverseOrderWave -> Color(0xFFCE93D8)
                else -> Color(0xFFFFD84D)
            }
            val ringRadius = (visibleHeightPx * 0.14f).coerceIn(24f, 54f)
            drawCircle(
                color = ringColor.copy(alpha = 0.32f),
                radius = ringRadius * 1.45f,
                center = Offset(cx, mouthY),
            )
            drawCircle(
                color = ringColor,
                radius = ringRadius,
                center = Offset(cx, mouthY),
                style = Stroke(width = 5f),
            )
        }
    }
}

@Composable
fun SpeciesSprite2D(
    species: SpeciesId,
    modifier: Modifier = Modifier,
    spotCount: Int = 3,
    colorHueIndex: Int = 0,
    isLocked: Boolean = false,
    isGrayMasked: Boolean = false,
    isAngry: Boolean = false,
    paleFactor: Float = 0f,
    blurDp: Float = 0f,
    animate: Boolean = true,
    isPerched: Boolean = false,
    frogVariant: com.example.model.FrogVariant = com.example.model.FrogVariant.GREEN_DEFAULT,
) {
    if (!isLocked && species == SpeciesId.CHAMELEON) {
        ChameleonDuolingoSprite(
            colorHueIndex = colorHueIndex,
            modifier = modifier,
            animate = animate,
            isGrayMasked = isGrayMasked,
            paleFactor = paleFactor,
            fallbackContent = {
                SpeciesSprite2DVectorFallback(
                    species = species,
                    modifier = modifier,
                    spotCount = spotCount,
                    colorHueIndex = colorHueIndex,
                    isLocked = false,
                    isGrayMasked = isGrayMasked,
                    isAngry = isAngry,
                    paleFactor = paleFactor,
                    animate = animate,
                    frogVariant = frogVariant,
                )
            },
        )
        return
    }

    val insectSheetSpec = if (!isLocked) InsectSpriteCatalog.specFor(species) else null
    if (insectSheetSpec != null) {
        InsectSpritesheetSprite(
            spec = insectSheetSpec,
            modifier = modifier,
            animate = animate,
            isPerched = isPerched,
            isGrayMasked = isGrayMasked,
            paleFactor = paleFactor,
            fallbackContent = {
                SpeciesSprite2DVectorFallback(
                    species = species,
                    modifier = modifier,
                    spotCount = spotCount,
                    colorHueIndex = colorHueIndex,
                    isLocked = false,
                    isGrayMasked = isGrayMasked,
                    isAngry = isAngry,
                    paleFactor = paleFactor,
                    animate = animate,
                    frogVariant = frogVariant,
                )
            },
        )
        return
    }

    SpeciesSprite2DVectorFallback(
        species = species,
        modifier = modifier,
        spotCount = spotCount,
        colorHueIndex = colorHueIndex,
        isLocked = isLocked,
        isGrayMasked = isGrayMasked,
        isAngry = isAngry,
        paleFactor = paleFactor,
        animate = animate,
        frogVariant = frogVariant,
    )
}

@Composable
private fun SpeciesSprite2DVectorFallback(
    species: SpeciesId,
    modifier: Modifier = Modifier,
    spotCount: Int = 3,
    colorHueIndex: Int = 0,
    isLocked: Boolean = false,
    isGrayMasked: Boolean = false,
    isAngry: Boolean = false,
    paleFactor: Float = 0f,
    animate: Boolean = true,
    frogVariant: com.example.model.FrogVariant = com.example.model.FrogVariant.GREEN_DEFAULT,
) {
    val infinite = rememberInfiniteTransition(label = "sprite_anim")
    val flapState = infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(320, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wing_flap",
    )
    val bobState = infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bob",
    )

    val clampedPale = paleFactor.coerceIn(0f, 0.85f)
    val paleBucket = (clampedPale * 10f).roundToInt()
    val palePaint = remember(paleBucket) {
        if (paleBucket <= 0) {
            null
        } else {
            val matrix = ColorMatrix().apply { setToSaturation(1f - (paleBucket / 10f) * 0.72f) }
            Paint().apply { colorFilter = ColorFilter.colorMatrix(matrix) }
        }
    }
    val grayPaint = remember { Paint() }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val flap = if (animate) flapState.value else 0.85f
            val bob = if (animate && !isGrayMasked) bobState.value else 0f
            val cx = size.width / 2f
            val cy = size.height / 2f + bob
            val r = size.minDimension * 0.34f
            if (isLocked) {
                drawCircle(Color(0xFFB7C4B4), r, Offset(cx, cy))
                drawCircle(Color(0xFFE7EDE4), r * 0.25f, Offset(cx, cy))
            } else if (isGrayMasked) {
                // Uniform single-tone gray silhouette mask for insufficient-letter animals in Taming Grid
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(Offset.Zero, size), grayPaint)
                    drawSpeciesVector(species, cx, cy, r, 0.85f, spotCount, colorHueIndex, false)
                    drawRect(
                        color = Color(0xFF9EA4A0),
                        blendMode = BlendMode.SrcIn,
                    )
                    canvas.restore()
                }
            } else if (palePaint != null) {
                drawIntoCanvas { canvas ->
                    canvas.saveLayer(Rect(Offset.Zero, size), palePaint)
                    drawSpeciesVector(species, cx, cy, r, flap, spotCount, colorHueIndex, isAngry, frogVariant)
                    drawRect(
                        color = Color(0xFFD6EEFC).copy(alpha = clampedPale * 0.56f),
                        blendMode = BlendMode.SrcAtop,
                    )
                    canvas.restore()
                }
            } else {
                drawSpeciesVector(species, cx, cy, r, flap, spotCount, colorHueIndex, isAngry, frogVariant)
            }
        }
    }
}

fun DrawScope.drawSpeciesVector(
    species: SpeciesId,
    cx: Float,
    cy: Float,
    r: Float,
    flap: Float,
    spotCount: Int = 3,
    colorHueIndex: Int = 0,
    isAngry: Boolean = false,
    frogVariant: com.example.model.FrogVariant = com.example.model.FrogVariant.GREEN_DEFAULT,
) {
    val outline = Color(0xFF33261E)
    val sw = (r * 0.085f).coerceAtLeast(2f)

    when (species) {
        SpeciesId.BUTTERFLY -> {
            val wScale = flap
            drawOval(Color(0xFFFF6E9D), Offset(cx - r * 1.15f * wScale, cy - r * 0.9f), Size(r * 1.1f * wScale, r * 0.95f))
            drawOval(Color(0xFFFF6E9D), Offset(cx + r * 0.05f, cy - r * 0.9f), Size(r * 1.1f * wScale, r * 0.95f))
            drawOval(Color(0xFFFFD54F), Offset(cx - r * 0.9f * wScale, cy - r * 0.05f), Size(r * 0.85f * wScale, r * 0.78f))
            drawOval(Color(0xFFFFD54F), Offset(cx + r * 0.05f, cy - r * 0.05f), Size(r * 0.85f * wScale, r * 0.78f))
            drawRoundRect(Color(0xFF4A3122), Offset(cx - r * 0.13f, cy - r * 0.7f), Size(r * 0.26f, r * 1.4f), CornerRadius(r * 0.13f))
        }

        SpeciesId.HONEY_BEE -> {
            drawOval(Color(0xCCFFFFFF), Offset(cx - r * 0.9f, cy - r * 0.95f * flap), Size(r * 0.8f, r * 0.55f))
            drawOval(Color(0xCCFFFFFF), Offset(cx + r * 0.1f, cy - r * 0.95f * flap), Size(r * 0.8f, r * 0.55f))
            drawOval(Color(0xFFFFD83D), Offset(cx - r * 0.9f, cy - r * 0.55f), Size(r * 1.8f, r * 1.2f))
            drawRect(Color(0xFF3E291C), Offset(cx - r * 0.25f, cy - r * 0.52f), Size(r * 0.22f, r * 1.14f))
            drawRect(Color(0xFF3E291C), Offset(cx + r * 0.22f, cy - r * 0.45f), Size(r * 0.22f, r * 1.0f))
            drawOval(outline, Offset(cx - r * 0.9f, cy - r * 0.55f), Size(r * 1.8f, r * 1.2f), style = Stroke(sw))
            drawCircle(outline, r * 0.1f, Offset(cx - r * 0.55f, cy - r * 0.1f))
        }

        SpeciesId.LADYBUG -> {
            drawCircle(Color(0xFFFF3E4D), r * 0.95f, Offset(cx, cy))
            drawCircle(Color(0xFF2B221E), r * 0.4f, Offset(cx, cy - r * 0.7f))
            drawLine(outline, Offset(cx, cy - r * 0.45f), Offset(cx, cy + r * 0.95f), sw)
            val spots = listOf(
                Offset(-0.36f, -0.05f), Offset(0.36f, -0.05f),
                Offset(-0.42f, 0.36f), Offset(0.42f, 0.36f),
                Offset(-0.22f, 0.62f), Offset(0.22f, 0.62f),
            )
            for (i in 0 until spotCount.coerceIn(1, 6)) {
                val sp = spots[i]
                drawCircle(Color(0xFF241D1A), r * 0.14f, Offset(cx + sp.x * r, cy + sp.y * r))
            }
            drawCircle(outline, r * 0.95f, Offset(cx, cy), style = Stroke(sw))
        }

        SpeciesId.FIREFLY -> {
            // Crisp translucent wings & dark insect body (head facing left, glowing lantern anchored strictly at rear abdomen)
            drawOval(Color(0xD8FFFFFF), Offset(cx - r * 0.48f, cy - r * 0.88f * flap), Size(r * 0.78f, r * 0.46f))
            drawOval(Color(0x99FFFDF2), Offset(cx - r * 0.26f, cy - r * 0.68f * flap), Size(r * 0.64f, r * 0.36f))
            // Thorax + abdomen
            drawOval(Color(0xFF423A30), Offset(cx - r * 0.80f, cy - r * 0.34f), Size(r * 1.18f, r * 0.72f))
            drawOval(outline, Offset(cx - r * 0.80f, cy - r * 0.34f), Size(r * 1.18f, r * 0.72f), style = Stroke(sw * 0.72f))
            // Distinct head & tiny eye on left side so head/wings never wash out
            drawCircle(Color(0xFF2D251E), r * 0.26f, Offset(cx - r * 0.70f, cy - r * 0.04f))
            drawCircle(Color(0xFFFFF8E1), r * 0.06f, Offset(cx - r * 0.78f, cy - r * 0.10f))
            // Physical warm-yellow rear abdomen lantern segment (1/r^2 radial halo is batched cleanly in NightFireflyAndFlashlightOverlay)
            val tailCenter = Offset(cx + r * 0.48f, cy + r * 0.14f)
            drawCircle(Color(0xFFFFE866), r * 0.36f, tailCenter)
            drawCircle(Color(0xFFFFFDF2), r * 0.18f, tailCenter)
        }

        SpeciesId.DRAGONFLY -> {
            drawOval(Color(0xBBE1F5FE), Offset(cx - r * 1.2f, cy - r * 0.65f * flap), Size(r * 1.15f, r * 0.42f))
            drawOval(Color(0xBBE1F5FE), Offset(cx + r * 0.05f, cy - r * 0.65f * flap), Size(r * 1.15f, r * 0.42f))
            drawRoundRect(Color(0xFF26A69A), Offset(cx - r * 0.14f, cy - r * 0.7f), Size(r * 0.28f, r * 1.65f), CornerRadius(r * 0.14f))
            drawCircle(Color(0xFF00796B), r * 0.34f, Offset(cx, cy - r * 0.65f))
        }

        SpeciesId.CATERPILLAR -> {
            val segColors = listOf(Color(0xFF6CD958), Color(0xFF56C244), Color(0xFF7AE866), Color(0xFF4FB33E))
            for (i in 0..3) {
                val sx = cx - r * 0.75f + i * r * 0.48f
                val sy = cy + sin((i + flap) * 1.4f) * r * 0.12f
                drawCircle(segColors[i], r * 0.38f, Offset(sx, sy))
                drawCircle(outline, r * 0.38f, Offset(sx, sy), style = Stroke(sw * 0.7f))
            }
            drawCircle(Color.Black, r * 0.07f, Offset(cx + r * 0.78f, cy - r * 0.08f))
        }

        SpeciesId.ANTS -> {
            for (i in 0..2) {
                val ax = cx - r * 0.55f + i * r * 0.55f
                drawCircle(Color(0xFF7B3B22), r * 0.3f, Offset(ax, cy))
            }
            drawLine(outline, Offset(cx + r * 0.5f, cy - r * 0.2f), Offset(cx + r * 0.8f, cy - r * 0.55f), sw * 0.7f)
        }

        SpeciesId.SPARROW -> {
            drawOval(Color(0xFFA87148), Offset(cx - r * 0.9f, cy - r * 0.6f), Size(r * 1.7f, r * 1.25f))
            drawOval(Color(0xFFFFE6C7), Offset(cx - r * 0.55f, cy - r * 0.1f), Size(r * 1.0f, r * 0.65f))
            drawCircle(Color(0xFF7A4B2B), r * 0.3f, Offset(cx - r * 0.4f, cy - r * 0.25f))
            val beak = Path().apply {
                moveTo(cx + r * 0.7f, cy - r * 0.18f)
                lineTo(cx + r * 1.15f, cy - r * 0.04f)
                lineTo(cx + r * 0.7f, cy + r * 0.12f)
                close()
            }
            drawPath(beak, Color(0xFFFFB732))
            drawCircle(Color.Black, r * 0.09f, Offset(cx + r * 0.45f, cy - r * 0.22f))
        }

        SpeciesId.WOODPECKER -> {
            drawOval(Color(0xFF333942), Offset(cx - r * 0.7f, cy - r * 0.8f), Size(r * 1.25f, r * 1.6f))
            drawCircle(Color(0xFFFF3D3D), r * 0.38f, Offset(cx - r * 0.1f, cy - r * 0.85f))
            val beak = Path().apply {
                moveTo(cx + r * 0.42f, cy - r * 0.55f)
                lineTo(cx + r * 1.25f, cy - r * 0.42f)
                lineTo(cx + r * 0.42f, cy - r * 0.28f)
                close()
            }
            drawPath(beak, Color(0xFFFFC107))
            drawCircle(Color.White, r * 0.18f, Offset(cx + r * 0.2f, cy - r * 0.5f))
            drawCircle(Color.Black, r * 0.08f, Offset(cx + r * 0.23f, cy - r * 0.5f))
        }

        SpeciesId.OWL -> {
            drawOval(Color(0xFF8C6239), Offset(cx - r * 0.85f, cy - r * 0.85f), Size(r * 1.7f, r * 1.75f))
            drawCircle(Color(0xFFFFF4D2), r * 0.36f, Offset(cx - r * 0.34f, cy - r * 0.2f))
            drawCircle(Color(0xFFFFF4D2), r * 0.36f, Offset(cx + r * 0.34f, cy - r * 0.2f))
            drawCircle(Color(0xFF2B211A), r * 0.16f, Offset(cx - r * 0.34f, cy - r * 0.2f))
            drawCircle(Color(0xFF2B211A), r * 0.16f, Offset(cx + r * 0.34f, cy - r * 0.2f))
            drawOval(Color(0xFFFFAB2E), Offset(cx - r * 0.12f, cy + r * 0.02f), Size(r * 0.24f, r * 0.28f))
        }

        SpeciesId.PARROT -> {
            drawExpressiveParrot(
                cx = cx,
                cy = cy,
                r = r,
                outline = outline,
                strokeWidth = sw,
                wingFlap = 0.15f,
                beakOpen = 0.08f,
                crestQuiver = 0f,
                headTiltDeg = 0f,
                isBlinking = false,
            )
        }

        SpeciesId.SMALL_FROG, SpeciesId.LARGE_FROG -> {
            val scale = if (species == SpeciesId.LARGE_FROG) 1.15f else 0.88f
            val fr = r * scale
            val bodyCol = when (frogVariant) {
                com.example.model.FrogVariant.RED_MAD -> if (isAngry) Color(0xFFE5192B) else Color(0xFFD83434)
                com.example.model.FrogVariant.YELLOW_TREE -> Color(0xFFF6C927)
                com.example.model.FrogVariant.PURPLE_GIANT_TOAD -> if (isAngry) Color(0xFF9C27B0) else Color(0xFF7B3FA0)
                com.example.model.FrogVariant.GREEN_DEFAULT -> when {
                    isAngry -> Color(0xFFE05A3B)
                    species == SpeciesId.LARGE_FROG -> Color(0xFF3E9E3B)
                    else -> Color(0xFF66D658)
                }
            }
            val bellyCol = when (frogVariant) {
                com.example.model.FrogVariant.RED_MAD -> Color(0xFFFFCDD2)
                com.example.model.FrogVariant.YELLOW_TREE -> Color(0xFFFFF7C2)
                com.example.model.FrogVariant.PURPLE_GIANT_TOAD -> Color(0xFFE1BEE7)
                com.example.model.FrogVariant.GREEN_DEFAULT -> Color(0xFFCFF7B8)
            }
            drawCircle(bodyCol, fr * 0.36f, Offset(cx - fr * 0.48f, cy - fr * 0.62f))
            drawCircle(bodyCol, fr * 0.36f, Offset(cx + fr * 0.48f, cy - fr * 0.62f))
            drawOval(bodyCol, Offset(cx - fr * 0.95f, cy - fr * 0.55f), Size(fr * 1.9f, fr * 1.35f))
            drawOval(bellyCol, Offset(cx - fr * 0.65f, cy + fr * 0.08f), Size(fr * 1.3f, fr * 0.58f))
            drawCircle(if (isAngry) Color(0xFFFFD5D5) else Color.White, fr * 0.2f, Offset(cx - fr * 0.48f, cy - fr * 0.62f))
            drawCircle(if (isAngry) Color(0xFFFFD5D5) else Color.White, fr * 0.2f, Offset(cx + fr * 0.48f, cy - fr * 0.62f))
            drawCircle(if (isAngry) Color(0xFFD50000) else Color.Black, fr * 0.1f, Offset(cx - fr * 0.48f, cy - fr * 0.62f))
            drawCircle(if (isAngry) Color(0xFFD50000) else Color.Black, fr * 0.1f, Offset(cx + fr * 0.48f, cy - fr * 0.62f))
            if (isAngry) {
                // Fierce V-shaped angry eyebrows!
                drawLine(Color(0xFF4A0000), Offset(cx - fr * 0.72f, cy - fr * 0.86f), Offset(cx - fr * 0.24f, cy - fr * 0.66f), sw * 1.1f, StrokeCap.Round)
                drawLine(Color(0xFF4A0000), Offset(cx + fr * 0.72f, cy - fr * 0.86f), Offset(cx + fr * 0.24f, cy - fr * 0.66f), sw * 1.1f, StrokeCap.Round)
            }
            drawOval(outline, Offset(cx - fr * 0.95f, cy - fr * 0.55f), Size(fr * 1.9f, fr * 1.35f), style = Stroke(sw))
        }

        SpeciesId.SNAIL -> {
            drawOval(Color(0xFFFFD8A6), Offset(cx - r * 0.95f, cy + r * 0.15f), Size(r * 1.9f, r * 0.58f))
            drawCircle(Color(0xFFE07A3C), r * 0.66f, Offset(cx - r * 0.1f, cy - r * 0.1f))
            drawCircle(Color(0xFFF5AA68), r * 0.42f, Offset(cx - r * 0.1f, cy - r * 0.1f), style = Stroke(sw))
            drawCircle(Color.Black, r * 0.07f, Offset(cx + r * 0.68f, cy + r * 0.25f))
        }

        SpeciesId.TORTOISE -> {
            drawArc(Color(0xFF2D8A4E), 180f, 180f, true, Offset(cx - r * 0.95f, cy - r * 0.7f), Size(r * 1.7f, r * 1.4f))
            drawCircle(Color(0xFF72D968), r * 0.42f, Offset(cx + r * 0.8f, cy + r * 0.05f))
            drawCircle(Color.Black, r * 0.07f, Offset(cx + r * 0.92f, cy - r * 0.02f))
        }

        SpeciesId.CHAMELEON -> {
            val palette = listOf(Color(0xFF56C954), Color(0xFFFF5252), Color(0xFFFFC933), Color(0xFFAB47BC), Color(0xFF29B6F6))
            val skin = palette[colorHueIndex % palette.size]
            drawOval(skin, Offset(cx - r * 0.9f, cy - r * 0.5f), Size(r * 1.8f, r * 1.05f))
            drawCircle(Color.White, r * 0.24f, Offset(cx + r * 0.45f, cy - r * 0.16f))
            drawCircle(Color.Black, r * 0.1f, Offset(cx + r * 0.48f, cy - r * 0.16f))
        }

        SpeciesId.SQUIRREL -> {
            val tailColor = if (isAngry) Color(0xFFC83E26) else Color(0xFFC85F24)
            val bodyColor = if (isAngry) Color(0xFFE25332) else Color(0xFFE57C3C)
            val bellyColor = Color(0xFFFFE4BE)
            // Bushy curled S-tail
            drawOval(tailColor, Offset(cx - r * 1.18f, cy - r * 1.05f), Size(r * 0.96f, r * 1.48f))
            drawOval(Color(0xFFF3A76A), Offset(cx - r * 0.96f, cy - r * 0.76f), Size(r * 0.50f, r * 0.86f))
            // Body & cream tummy
            drawOval(bodyColor, Offset(cx - r * 0.42f, cy - r * 0.28f), Size(r * 1.12f, r * 1.08f))
            drawOval(bellyColor, Offset(cx + r * 0.06f, cy + r * 0.02f), Size(r * 0.56f, r * 0.68f))
            // Pointed ears
            val earLeft = Path().apply {
                moveTo(cx + r * 0.02f, cy - r * 0.48f)
                lineTo(cx - r * 0.06f, cy - r * 1.02f)
                lineTo(cx + r * 0.30f, cy - r * 0.64f)
                close()
            }
            val earRight = Path().apply {
                moveTo(cx + r * 0.30f, cy - r * 0.54f)
                lineTo(cx + r * 0.42f, cy - r * 1.04f)
                lineTo(cx + r * 0.64f, cy - r * 0.58f)
                close()
            }
            drawPath(earLeft, tailColor)
            drawPath(earRight, bodyColor)
            // Rounded squirrel head
            drawCircle(bodyColor, r * 0.56f, Offset(cx + r * 0.34f, cy - r * 0.28f))
            // Snout, eye & nose
            drawCircle(bellyColor, r * 0.22f, Offset(cx + r * 0.72f, cy - r * 0.16f))
            drawCircle(Color.White, r * 0.16f, Offset(cx + r * 0.46f, cy - r * 0.36f))
            drawCircle(if (isAngry) Color(0xFFB71C1C) else Color(0xFF231812), r * 0.095f, Offset(cx + r * 0.49f, cy - r * 0.36f))
            drawCircle(Color(0xFF2D1A12), r * 0.085f, Offset(cx + r * 0.88f, cy - r * 0.20f))
            if (isAngry) {
                // Fierce angry brow
                drawLine(
                    color = Color(0xFF4A0000),
                    start = Offset(cx + r * 0.28f, cy - r * 0.58f),
                    end = Offset(cx + r * 0.66f, cy - r * 0.44f),
                    strokeWidth = sw * 1.15f,
                    cap = StrokeCap.Round,
                )
            }
            // Little paws
            drawOval(tailColor, Offset(cx + r * 0.48f, cy + r * 0.14f), Size(r * 0.30f, r * 0.20f))
            drawOval(tailColor, Offset(cx - r * 0.14f, cy + r * 0.66f), Size(r * 0.44f, r * 0.22f))
        }

        SpeciesId.KITTEN -> {
            drawCircle(Color(0xFFFFC875), r * 0.88f, Offset(cx, cy))
            drawCircle(Color.Black, r * 0.1f, Offset(cx - r * 0.28f, cy - r * 0.12f))
            drawCircle(Color.Black, r * 0.1f, Offset(cx + r * 0.28f, cy - r * 0.12f))
            drawCircle(Color(0xFFFF7A9A), r * 0.11f, Offset(cx, cy + r * 0.12f))
        }

        SpeciesId.PUPPY -> {
            drawOval(Color(0xFF8C532B), Offset(cx - r * 1.05f, cy - r * 0.3f), Size(r * 0.45f, r * 0.85f))
            drawOval(Color(0xFF8C532B), Offset(cx + r * 0.6f, cy - r * 0.3f), Size(r * 0.45f, r * 0.85f))
            drawCircle(Color(0xFFF6C270), r * 0.86f, Offset(cx, cy))
            drawCircle(Color.Black, r * 0.1f, Offset(cx - r * 0.28f, cy - r * 0.12f))
            drawCircle(Color.Black, r * 0.1f, Offset(cx + r * 0.28f, cy - r * 0.12f))
            drawCircle(Color(0xFF3E2417), r * 0.12f, Offset(cx, cy + r * 0.12f))
        }

        SpeciesId.WHITE_RABBIT -> {
            drawOval(Color(0xFFFFFAF2), Offset(cx - r * 0.56f, cy - r * 1.45f), Size(r * 0.38f, r * 0.95f))
            drawOval(Color(0xFFFFFAF2), Offset(cx + r * 0.18f, cy - r * 1.45f), Size(r * 0.38f, r * 0.95f))
            drawCircle(Color(0xFFFFFAF2), r * 0.82f, Offset(cx, cy + r * 0.08f))
            drawCircle(outline, r * 0.82f, Offset(cx, cy + r * 0.08f), style = Stroke(sw))
            drawCircle(Color.Black, r * 0.1f, Offset(cx - r * 0.26f, cy))
            drawCircle(Color.Black, r * 0.1f, Offset(cx + r * 0.26f, cy))
            drawCircle(Color(0xFFFF789F), r * 0.11f, Offset(cx, cy + r * 0.2f))
        }

        SpeciesId.FIELD_MOUSE -> {
            drawCircle(Color(0xFFB09E8E), r * 0.38f, Offset(cx - r * 0.52f, cy - r * 0.56f))
            drawCircle(Color(0xFFB09E8E), r * 0.38f, Offset(cx + r * 0.52f, cy - r * 0.56f))
            drawCircle(Color(0xFFC5B4A5), r * 0.78f, Offset(cx, cy))
            drawCircle(Color.Black, r * 0.09f, Offset(cx - r * 0.22f, cy - r * 0.1f))
            drawCircle(Color.Black, r * 0.09f, Offset(cx + r * 0.22f, cy - r * 0.1f))
            drawCircle(Color(0xFFFF8AA6), r * 0.11f, Offset(cx, cy + r * 0.15f))
        }

        SpeciesId.KNOWLEDGE_MUSHROOM -> {
            drawRoundRect(Color(0xFFFFF4DC), Offset(cx - r * 0.3f, cy), Size(r * 0.6f, r * 0.75f), CornerRadius(12f))
            drawArc(Color(0xFFFF4052), 180f, 180f, true, Offset(cx - r * 0.95f, cy - r * 0.75f), Size(r * 1.9f, r * 1.55f))
            drawCircle(Color.White, r * 0.16f, Offset(cx - r * 0.35f, cy - r * 0.3f))
            drawCircle(Color.White, r * 0.18f, Offset(cx + r * 0.25f, cy - r * 0.4f))
        }

        SpeciesId.KNOWLEDGE_TREE, SpeciesId.MEADOW_GRASS -> {
            drawRoundRect(Color(0xFF8D5524), Offset(cx - r * 0.2f, cy), Size(r * 0.4f, r * 0.8f), CornerRadius(8f))
            drawCircle(Color(0xFF4CAF50), r * 0.72f, Offset(cx, cy - r * 0.25f))
        }

        SpeciesId.SUPPORT_VINE -> {
            drawCircle(Color(0xFF56CC4E), r * 0.7f, Offset(cx, cy))
            drawCircle(Color(0xFFFFD84D), r * 0.28f, Offset(cx - r * 0.25f, cy - r * 0.2f))
            drawCircle(Color(0xFFFF80AB), r * 0.24f, Offset(cx + r * 0.3f, cy + r * 0.15f))
        }
    }
}

/**
 * Tamed Squirrel sitting inside the Knowledge Tree canopy showing ONLY its cute squirrel head
 * peeking out from overlapping green foliage leaves (no body/legs/ground tail), with gentle idle breathing.
 */
@Composable
fun TamedSquirrelCanopyHead(
    peekPulse: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "squirrel_canopy_head")
    val breathY by infinite.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "squirrel_head_breath",
    )
    val earWiggle by infinite.animateFloat(
        initialValue = -0.06f,
        targetValue = 0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "squirrel_ear_wiggle",
    )

    Canvas(modifier = modifier) {
        val cx = size.width * 0.50f
        val pulseLift = peekPulse.coerceIn(0f, 1f) * size.height * 0.08f
        val cy = size.height * 0.50f + breathY - pulseLift
        val r = size.minDimension * 0.34f
        val outline = Color(0xFF4A2511)
        val sw = (r * 0.08f).coerceAtLeast(1.8f)

        val furMain = Color(0xFFE57C3C)
        val furDark = Color(0xFFC85F24)
        val innerEar = Color(0xFFFFC9A0)
        val cheekCream = Color(0xFFFFE6C7)

        // Subtle golden helper halo glow behind head
        drawCircle(
            color = Color(0x44FFD54F),
            radius = r * 1.24f,
            center = Offset(cx, cy),
        )

        // Left pointed ear
        val leftEar = Path().apply {
            moveTo(cx - r * 0.62f, cy - r * 0.32f)
            lineTo(cx - r * (0.76f + earWiggle), cy - r * 1.18f)
            lineTo(cx - r * 0.14f, cy - r * 0.64f)
            close()
        }
        drawPath(leftEar, furDark)
        val leftInner = Path().apply {
            moveTo(cx - r * 0.54f, cy - r * 0.42f)
            lineTo(cx - r * (0.66f + earWiggle * 0.7f), cy - r * 0.96f)
            lineTo(cx - r * 0.25f, cy - r * 0.62f)
            close()
        }
        drawPath(leftInner, innerEar)
        drawPath(leftEar, outline, style = Stroke(sw * 0.8f))

        // Right pointed ear
        val rightEar = Path().apply {
            moveTo(cx + r * 0.62f, cy - r * 0.32f)
            lineTo(cx + r * (0.76f - earWiggle), cy - r * 1.18f)
            lineTo(cx + r * 0.14f, cy - r * 0.64f)
            close()
        }
        drawPath(rightEar, furDark)
        val rightInner = Path().apply {
            moveTo(cx + r * 0.54f, cy - r * 0.42f)
            lineTo(cx + r * (0.66f - earWiggle * 0.7f), cy - r * 0.96f)
            lineTo(cx + r * 0.25f, cy - r * 0.62f)
            close()
        }
        drawPath(rightInner, innerEar)
        drawPath(rightEar, outline, style = Stroke(sw * 0.8f))

        // Cute rounded head only
        drawOval(
            color = furMain,
            topLeft = Offset(cx - r * 0.88f, cy - r * 0.76f),
            size = Size(r * 1.76f, r * 1.46f),
        )
        // Soft fluffy cheeks
        drawOval(
            color = cheekCream,
            topLeft = Offset(cx - r * 0.74f, cy - r * 0.04f),
            size = Size(r * 0.66f, r * 0.54f),
        )
        drawOval(
            color = cheekCream,
            topLeft = Offset(cx + r * 0.08f, cy - r * 0.04f),
            size = Size(r * 0.66f, r * 0.54f),
        )
        // Head outline
        drawOval(
            color = outline,
            topLeft = Offset(cx - r * 0.88f, cy - r * 0.76f),
            size = Size(r * 1.76f, r * 1.46f),
            style = Stroke(sw),
        )

        // Bright glossy dark eyes with sparkle catchlights
        drawCircle(Color(0xFF231812), r * 0.16f, Offset(cx - r * 0.34f, cy - r * 0.14f))
        drawCircle(Color(0xFF231812), r * 0.16f, Offset(cx + r * 0.34f, cy - r * 0.14f))
        drawCircle(Color.White, r * 0.06f, Offset(cx - r * 0.29f, cy - r * 0.20f))
        drawCircle(Color.White, r * 0.06f, Offset(cx + r * 0.39f, cy - r * 0.20f))

        // Rosy blush dots
        drawCircle(Color(0x66FF708D), r * 0.14f, Offset(cx - r * 0.54f, cy + r * 0.12f))
        drawCircle(Color(0x66FF708D), r * 0.14f, Offset(cx + r * 0.54f, cy + r * 0.12f))

        // Cute nose & happy mouth
        drawOval(
            color = Color(0xFF3A1E11),
            topLeft = Offset(cx - r * 0.13f, cy + r * 0.02f),
            size = Size(r * 0.26f, r * 0.18f),
        )

        // Overlapping green canopy leaves tucking the chin cleanly into the foliage!
        val leafDark = Color(0xFF2E8B43)
        val leafMid = Color(0xFF47B552)
        val leafLight = Color(0xFF6DD45E)
        drawOval(leafDark, Offset(cx - r * 1.04f, cy + r * 0.34f), Size(r * 0.82f, r * 0.44f))
        drawOval(leafDark, Offset(cx + r * 0.22f, cy + r * 0.34f), Size(r * 0.82f, r * 0.44f))
        drawOval(leafMid, Offset(cx - r * 0.62f, cy + r * 0.42f), Size(r * 0.72f, r * 0.42f))
        drawOval(leafMid, Offset(cx - r * 0.10f, cy + r * 0.42f), Size(r * 0.72f, r * 0.42f))
        drawOval(leafLight, Offset(cx - r * 0.36f, cy + r * 0.48f), Size(r * 0.72f, r * 0.36f))
    }
}

/**
 * Expressive 2D tropical Parrot renderer shared between [SpeciesSprite2D] and [SkyParrotSceneLayer].
 * Supports real-time wing flapping, quivering 3-plume head crest, attentive head tilt, blinking eye,
 * and hinged upper/lower curved beak that opens in exact sync with helium mimic playback.
 */
fun DrawScope.drawExpressiveParrot(
    cx: Float,
    cy: Float,
    r: Float,
    outline: Color = Color(0xFF3E2723),
    strokeWidth: Float = (r * 0.065f).coerceIn(2f, 4.5f),
    wingFlap: Float = 0.15f,
    beakOpen: Float = 0.08f,
    crestQuiver: Float = 0f,
    headTiltDeg: Float = 0f,
    isBlinking: Boolean = false,
) {
    val bodyRed = Color(0xFFFF4B4B)
    val bodyShade = Color(0xFFDF2F3A)
    val bellyGold = Color(0xFFFFD54F)
    val wingBlue = Color(0xFF29B6F6)
    val wingDeepBlue = Color(0xFF1976D2)
    val wingGreen = Color(0xFF4ADE80)
    val beakGold = Color(0xFFFFB74D)
    val beakOrange = Color(0xFFF57C00)
    val cheekWhite = Color(0xFFFFFBF2)

    val safeFlap = wingFlap.coerceIn(-1f, 1f)
    val safeBeak = beakOpen.coerceIn(0f, 1f)

    // 1. Long vibrant tail feathers behind the body
    val tailSwing = safeFlap * 8f
    withTransform({
        rotate(degrees = -16f + tailSwing, pivot = Offset(cx - r * 0.38f, cy + r * 0.32f))
    }) {
        drawOval(
            color = wingDeepBlue,
            topLeft = Offset(cx - r * 1.18f, cy + r * 0.20f),
            size = Size(r * 0.92f, r * 0.30f),
        )
        drawOval(
            color = bellyGold,
            topLeft = Offset(cx - r * 1.08f, cy + r * 0.08f),
            size = Size(r * 0.84f, r * 0.28f),
        )
        drawOval(
            color = bodyRed,
            topLeft = Offset(cx - r * 1.00f, cy - r * 0.02f),
            size = Size(r * 0.80f, r * 0.28f),
        )
    }

    // 2. Back wing (behind torso, flapping upward/downward)
    val backWingAngle = -26f - safeFlap * 38f
    withTransform({
        rotate(degrees = backWingAngle, pivot = Offset(cx - r * 0.06f, cy - r * 0.08f))
    }) {
        drawOval(
            color = wingDeepBlue,
            topLeft = Offset(cx - r * 0.56f, cy - r * 0.88f),
            size = Size(r * 0.62f, r * 0.92f),
        )
        drawOval(
            color = wingGreen,
            topLeft = Offset(cx - r * 0.46f, cy - r * 0.66f),
            size = Size(r * 0.44f, r * 0.58f),
        )
    }

    // 3. Plump tropical crimson body + sunny golden chest
    drawOval(
        color = bodyRed,
        topLeft = Offset(cx - r * 0.68f, cy - r * 0.50f),
        size = Size(r * 1.32f, r * 1.24f),
    )
    drawOval(
        color = bellyGold,
        topLeft = Offset(cx - r * 0.14f, cy - r * 0.20f),
        size = Size(r * 0.72f, r * 0.86f),
    )
    drawOval(
        color = outline,
        topLeft = Offset(cx - r * 0.68f, cy - r * 0.50f),
        size = Size(r * 1.32f, r * 1.24f),
        style = Stroke(strokeWidth),
    )

    // Cute tucked orange feet
    drawOval(beakOrange, Offset(cx - r * 0.18f, cy + r * 0.64f), Size(r * 0.22f, r * 0.14f))
    drawOval(beakOrange, Offset(cx + r * 0.12f, cy + r * 0.64f), Size(r * 0.22f, r * 0.14f))

    // 4. Layered front wing (flapping expressively!)
    val frontWingAngle = 14f + safeFlap * 42f
    withTransform({
        rotate(degrees = frontWingAngle, pivot = Offset(cx - r * 0.10f, cy - r * 0.02f))
    }) {
        drawOval(
            color = wingBlue,
            topLeft = Offset(cx - r * 0.86f, cy - r * 0.24f),
            size = Size(r * 0.96f, r * 0.62f),
        )
        drawOval(
            color = wingGreen,
            topLeft = Offset(cx - r * 0.64f, cy - r * 0.20f),
            size = Size(r * 0.68f, r * 0.34f),
        )
        drawOval(
            color = bellyGold,
            topLeft = Offset(cx - r * 0.44f, cy - r * 0.16f),
            size = Size(r * 0.42f, r * 0.20f),
        )
        drawOval(
            color = outline,
            topLeft = Offset(cx - r * 0.86f, cy - r * 0.24f),
            size = Size(r * 0.96f, r * 0.62f),
            style = Stroke(strokeWidth * 0.92f),
        )
    }

    // 5. Tilting Head, Quivering 3-Plume Crest, Expressive Eye, and Hinged Beak
    val headCenter = Offset(cx + r * 0.24f, cy - r * 0.50f)
    withTransform({
        rotate(degrees = headTiltDeg, pivot = headCenter)
    }) {
        // Quivering 3-feather crest atop the head
        val q1 = crestQuiver * 16f
        val q2 = -crestQuiver * 12f
        withTransform({
            rotate(degrees = -18f + q1, pivot = Offset(headCenter.x - r * 0.06f, headCenter.y - r * 0.44f))
        }) {
            drawOval(
                color = bodyRed,
                topLeft = Offset(headCenter.x - r * 0.20f, headCenter.y - r * 0.96f),
                size = Size(r * 0.24f, r * 0.56f),
            )
        }
        withTransform({
            rotate(degrees = 2f + q2, pivot = Offset(headCenter.x + r * 0.04f, headCenter.y - r * 0.46f))
        }) {
            drawOval(
                color = bellyGold,
                topLeft = Offset(headCenter.x - r * 0.06f, headCenter.y - r * 0.92f),
                size = Size(r * 0.22f, r * 0.50f),
            )
        }
        withTransform({
            rotate(degrees = 22f + q1 * 0.8f, pivot = Offset(headCenter.x + r * 0.14f, headCenter.y - r * 0.42f))
        }) {
            drawOval(
                color = wingBlue,
                topLeft = Offset(headCenter.x + r * 0.04f, headCenter.y - r * 0.82f),
                size = Size(r * 0.20f, r * 0.42f),
            )
        }

        // Round scarlet head
        drawCircle(bodyRed, r * 0.54f, headCenter)
        drawCircle(bodyShade.copy(alpha = 0.28f), r * 0.50f, Offset(headCenter.x - r * 0.04f, headCenter.y + r * 0.04f))
        drawCircle(outline, r * 0.54f, headCenter, style = Stroke(strokeWidth))

        // Creamy cheek patch & rosy blush
        drawOval(
            color = cheekWhite,
            topLeft = Offset(headCenter.x - r * 0.16f, headCenter.y - r * 0.28f),
            size = Size(r * 0.58f, r * 0.46f),
        )
        drawCircle(
            color = Color(0x66FF6B9D),
            radius = r * 0.13f,
            center = Offset(headCenter.x + r * 0.02f, headCenter.y + r * 0.14f),
        )

        // Hinged 2-part curved macaw beak (opens wide on mimic & chirp!)
        val beakPivot = Offset(headCenter.x + r * 0.36f, headCenter.y - r * 0.04f)
        // Lower hinged jaw
        withTransform({
            rotate(degrees = 8f + safeBeak * 30f, pivot = beakPivot)
        }) {
            val lowerJaw = Path().apply {
                moveTo(beakPivot.x, beakPivot.y)
                quadraticTo(
                    beakPivot.x + r * 0.30f,
                    beakPivot.y + r * 0.04f,
                    beakPivot.x + r * 0.34f,
                    beakPivot.y + r * 0.18f,
                )
                quadraticTo(
                    beakPivot.x + r * 0.12f,
                    beakPivot.y + r * 0.24f,
                    beakPivot.x - r * 0.04f,
                    beakPivot.y + r * 0.14f,
                )
                close()
            }
            drawPath(lowerJaw, beakOrange)
            drawPath(lowerJaw, outline, style = Stroke(strokeWidth * 0.85f))
        }
        // Inside open mouth warm coral peek when beak opens wide
        if (safeBeak > 0.18f) {
            drawOval(
                color = Color(0xFFD93848),
                topLeft = Offset(beakPivot.x + r * 0.02f, beakPivot.y - r * 0.02f),
                size = Size(r * 0.24f, r * (0.08f + safeBeak * 0.18f)),
            )
        }
        // Upper curved golden beak
        withTransform({
            rotate(degrees = -safeBeak * 16f, pivot = beakPivot)
        }) {
            val upperBeak = Path().apply {
                moveTo(beakPivot.x - r * 0.02f, beakPivot.y - r * 0.18f)
                quadraticTo(
                    beakPivot.x + r * 0.56f,
                    beakPivot.y - r * 0.24f,
                    beakPivot.x + r * 0.52f,
                    beakPivot.y + r * 0.14f,
                )
                quadraticTo(
                    beakPivot.x + r * 0.32f,
                    beakPivot.y + r * 0.04f,
                    beakPivot.x - r * 0.02f,
                    beakPivot.y + r * 0.02f,
                )
                close()
            }
            drawPath(upperBeak, beakGold)
            drawPath(upperBeak, outline, style = Stroke(strokeWidth * 0.9f))
        }

        // Expressive glossy eye (blinks peacefully)
        val eyeCenter = Offset(headCenter.x + r * 0.12f, headCenter.y - r * 0.08f)
        if (isBlinking) {
            drawArc(
                color = Color(0xFF231812),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(eyeCenter.x - r * 0.13f, eyeCenter.y - r * 0.08f),
                size = Size(r * 0.26f, r * 0.18f),
                style = Stroke(width = strokeWidth * 0.95f, cap = StrokeCap.Round),
            )
        } else {
            drawCircle(Color(0xFF1E1B18), r * 0.14f, eyeCenter)
            drawCircle(Color.White, r * 0.055f, Offset(eyeCenter.x + r * 0.045f, eyeCenter.y - r * 0.05f))
            drawCircle(Color.White.copy(alpha = 0.7f), r * 0.026f, Offset(eyeCenter.x - r * 0.04f, eyeCenter.y + r * 0.045f))
        }
    }
}

private fun decodeSafeDrawableBitmap(
    resources: Resources,
    resId: Int,
    maxEdgePx: Int,
): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeResource(resources, resId, bounds)
    var sampleSize = 1
    while ((bounds.outWidth / sampleSize) > maxEdgePx ||
        (bounds.outHeight / sampleSize) > maxEdgePx
    ) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inScaled = false
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    BitmapFactory.decodeResource(resources, resId, opts)?.asImageBitmap()
}.getOrNull()
