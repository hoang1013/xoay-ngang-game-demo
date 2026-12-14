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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.model.ActiveFrog
import com.example.model.ActiveSquirrel
import com.example.model.CompanionCritter
import com.example.model.CreatureBehaviorState
import com.example.model.DepthLane
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.EcosystemEngine
import com.example.model.EntityAnchor
import com.example.model.EntityWorldScaleConfig
import com.example.model.FrogCanvasController
import com.example.model.FrogMotionEngine
import com.example.model.FrogVariant
import com.example.model.FrogVariantRules
import com.example.model.GroundShadowEngine
import com.example.model.GroundShadowSpec
import com.example.model.YellowTreeFrogPhase
import com.example.model.RewardSparrowState
import com.example.model.ShadowBodyProfile
import com.example.model.SparrowPhase
import com.example.model.SpeciesId
import com.example.model.SquirrelEngine
import com.example.model.scenes.StreamFrog
import com.example.model.scenes.StreamFrogMode
import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.TamedSquirrelHelperState
import com.example.model.TamedSquirrelPhase
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import kotlin.math.PI
import kotlin.math.sin

private val SunShadowColor = Color(0xFF0B2410)
private val MoonShadowColor = Color(0xFF060E24)

/**
 * Draws a soft, feathered circular/oval ground shadow using a smooth multi-stop radial gradient
 * scaled into an ellipse (hardware-accelerated across all Android APIs with silky blurred edges).
 */
fun DrawScope.drawFeatheredGroundShadow(spec: GroundShadowSpec) {
    if (!size.isSafeCanvasSize()) return
    val tint = if (spec.isMoonlight) MoonShadowColor else SunShadowColor

    // 1. Directional cast shadow oval (shifted opposite to Sun/Moon with feathered outer falloff)
    if (spec.castAlpha > 0.008f && spec.radiusXPx.isFinite() && spec.radiusYPx.isFinite() &&
        spec.radiusXPx > 1f && spec.radiusYPx > 1f
    ) {
        val baseR = safeGradientRadius(maxOf(spec.radiusXPx, spec.radiusYPx))
        val sx = (spec.radiusXPx / baseR).coerceAtLeast(0.05f)
        val sy = (spec.radiusYPx / baseR).coerceAtLeast(0.05f)
        val c = Offset(spec.centerXPx, spec.centerYPx)
        if (c.isFinitePoint()) {
            withTransform({
                scale(scaleX = sx, scaleY = sy, pivot = c)
            }) {
                drawCircle(
                    brush = safeRadialGradient(
                        0.00f to tint.copy(alpha = spec.castAlpha),
                        0.42f to tint.copy(alpha = spec.castAlpha * 0.72f),
                        0.74f to tint.copy(alpha = spec.castAlpha * 0.28f),
                        1.00f to Color.Transparent,
                        center = c,
                        radius = baseR,
                    ),
                    radius = baseR,
                    center = c,
                )
            }
        }
    }

    // 2. Soft ambient foot-contact shadow directly underneath when grounded or low to the grass
    if (spec.contactAlpha > 0.008f && spec.coreRadiusXPx.isFinite() && spec.coreRadiusYPx.isFinite() &&
        spec.coreRadiusXPx > 1f && spec.coreRadiusYPx > 1f
    ) {
        val baseR = safeGradientRadius(maxOf(spec.coreRadiusXPx, spec.coreRadiusYPx))
        val sx = (spec.coreRadiusXPx / baseR).coerceAtLeast(0.05f)
        val sy = (spec.coreRadiusYPx / baseR).coerceAtLeast(0.05f)
        val c = Offset(spec.coreCenterXPx, spec.coreCenterYPx)
        if (c.isFinitePoint()) {
            withTransform({
                scale(scaleX = sx, scaleY = sy, pivot = c)
            }) {
                drawCircle(
                    brush = safeRadialGradient(
                        0.00f to tint.copy(alpha = spec.contactAlpha),
                        0.55f to tint.copy(alpha = spec.contactAlpha * 0.45f),
                        1.00f to Color.Transparent,
                        center = c,
                        radius = baseR,
                    ),
                    radius = baseR,
                    center = c,
                )
            }
        }
    }
}

/**
 * Renders automatic sun/moon-reactive ground shadows for all Central Meadow ground animals
 * in a single lightweight pass per depth tier (`behindTreeOnly = true` for FAR_BACK, `false` for front lanes).
 */
@Composable
fun MeadowAnimalShadowsLayer(
    behindTreeOnly: Boolean,
    dayNightProgress: Float,
    weatherProgress: Float,
    cameraZoom: Float,
    cameraPanY: Float = 0f,
    treeCameraView: TreeCameraView = TreeCameraView.LOWER_ROOT,
    entityAlpha: Float,
    activeFrogs: List<ActiveFrog>,
    wildSquirrel: ActiveSquirrel?,
    tamedSquirrel: TamedSquirrelHelperState?,
    ecosystemCreatures: List<EcosystemCreature>,
    companions: List<CompanionCritter>,
    sparrow: RewardSparrowState?,
    isTreeDead: Boolean,
    isTreeHiddenForRebirth: Boolean,
    modifier: Modifier = Modifier,
) {
    if (entityAlpha <= 0.001f) return
    val density = LocalDensity.current
    val light = GroundShadowEngine.computeCelestialLight(
        dayNightProgress = dayNightProgress,
        weatherProgress = weatherProgress,
    )
    val infinite = rememberInfiniteTransition(label = "animal_shadow_breath")
    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shadow_breath_phase",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val wPx = size.width
        val hPx = size.height
        if (wPx <= 0f || hPx <= 0f) return@Canvas

        fun matchesTier(lane: DepthLane): Boolean =
            if (behindTreeOnly) {
                lane == DepthLane.FAR_BACK || lane == DepthLane.BACK
            } else {
                lane == DepthLane.TREE_LEVEL || lane == DepthLane.FOREGROUND
            }

        // 1. Active Frogs (Wild, Angry, Tamed — Small, Large & Color Variants)
        activeFrogs.forEach { frog ->
            if (frog.perchedMushroomId != null || frog.targetMushroomId != null) return@forEach
            if (frog.variant == FrogVariant.YELLOW_TREE && !frog.isLeaving &&
                frog.yellowTreePhase != YellowTreeFrogPhase.NONE &&
                frog.yellowTreePhase != YellowTreeFrogPhase.HIDING_BEHIND_ROOT
            ) {
                return@forEach
            }
            val groundLane = if (frog.isHopping && frog.hopStartLane.zTier > frog.depthLane.zTier) {
                frog.hopStartLane
            } else {
                frog.depthLane
            }
            if (!matchesTier(groundLane)) return@forEach

            val airT = if (frog.isHopping) FrogCanvasController.airborneProgress(frog.hopProgress) else 0f
            val baseGroundY = if (frog.isHopping) {
                frog.hopStartLane.groundY + (frog.depthLane.groundY - frog.hopStartLane.groundY) * airT + frog.subDepthOffsetY
            } else {
                frog.depthLane.groundY + frog.subDepthOffsetY
            }
            val currentRenderY = frog.normY + frog.subDepthOffsetY
            val altitudeNorm = (baseGroundY - currentRenderY).coerceAtLeast(0f)
            val frogSpecies = if (frog.isLarge) SpeciesId.LARGE_FROG else SpeciesId.SMALL_FROG
            val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(frogSpecies),
                cameraZoom = cameraZoom,
                screenHeightPx = hPx,
                depthScaleFactor = FrogMotionEngine.visualScale(frog),
                density = density.density,
            ) * FrogVariantRules.visualSizeMultiplier(frog.variant)
            val seedPhase = (breathPhase + (frog.uid % 11L) * 0.09f) % 1f
            val motionStretch = if (frog.isDragging) {
                -0.14f
            } else {
                GroundShadowEngine.hoppingMotionStretch(
                    isHopping = frog.isHopping,
                    hopProgress = frog.hopProgress,
                    idleBreathPhase = seedPhase,
                )
            }
            drawFeatheredGroundShadow(
                GroundShadowEngine.computeAnimalShadow(
                    animalNormX = frog.normX,
                    groundNormY = TreeGeometryHelper.worldToScreenNormY(baseGroundY, cameraPanY),
                    altitudeNorm = altitudeNorm,
                    visualSizePx = visualPx,
                    screenWidthPx = wPx,
                    screenHeightPx = hPx,
                    light = light,
                    profile = GroundShadowEngine.profileForSpecies(frogSpecies),
                    motionStretch = motionStretch,
                    facingRight = frog.facingRight,
                    opacityMultiplier = entityAlpha,
                ),
            )
        }

        // 2. Wild / Angry Thief Squirrel
        if (!isTreeHiddenForRebirth && wildSquirrel != null) {
            val ws = wildSquirrel
            val wsExitProg = ws.forestExitProgress.coerceIn(0f, 1f)
            val wsLane = if (ws.isHopping && ws.hopStartLane.zTier > ws.depthLane.zTier) {
                ws.hopStartLane
            } else {
                ws.depthLane
            }
            val matchesPass = if (wsExitProg > 0f) behindTreeOnly else matchesTier(wsLane)
            if (matchesPass) {
                val baseGroundY = when {
                    wsExitProg > 0f -> ws.forestExitStartY + (SquirrelEngine.FOREST_HORIZON_TARGET_Y - ws.forestExitStartY) * wsExitProg + ws.subDepthOffsetY
                    ws.isHopping -> ws.hopStartLane.groundY + (ws.depthLane.groundY - ws.hopStartLane.groundY) * ws.hopProgress + ws.subDepthOffsetY
                    else -> ws.depthLane.groundY + ws.subDepthOffsetY
                }
                val altitudeNorm = (baseGroundY - (ws.normY + ws.subDepthOffsetY)).coerceAtLeast(0f)
                val wsExitScale = if (wsExitProg > 0f) SquirrelEngine.forestExitScale(wsExitProg) else 1f
                val wsExitAlpha = if (wsExitProg > 0f) SquirrelEngine.forestExitAlpha(wsExitProg) else 1f
                val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SQUIRREL),
                    cameraZoom = cameraZoom,
                    screenHeightPx = hPx,
                    depthScaleFactor = SquirrelEngine.visualScale(ws),
                    density = density.density,
                ) * wsExitScale
                val motionStretch = GroundShadowEngine.hoppingMotionStretch(
                    isHopping = ws.isHopping,
                    hopProgress = ws.hopProgress,
                    idleBreathPhase = (breathPhase + 0.31f) % 1f,
                    takeoffProgress = 0.22f,
                )
                drawFeatheredGroundShadow(
                    GroundShadowEngine.computeAnimalShadow(
                        animalNormX = ws.normX,
                        groundNormY = TreeGeometryHelper.worldToScreenNormY(baseGroundY, cameraPanY),
                        altitudeNorm = altitudeNorm,
                        visualSizePx = visualPx,
                        screenWidthPx = wPx,
                        screenHeightPx = hPx,
                        light = light,
                        profile = GroundShadowEngine.profileForSpecies(SpeciesId.SQUIRREL),
                        motionStretch = motionStretch,
                        facingRight = ws.facingRight,
                        opacityMultiplier = entityAlpha * wsExitAlpha,
                    ),
                )
            }
        }

        // 3. Tamed Canopy Squirrel when running/hopping on grass
        if (!isTreeDead && !isTreeHiddenForRebirth && tamedSquirrel != null) {
            val ts = tamedSquirrel
            val isOnGrass = ts.phase != TamedSquirrelPhase.PEEKING_IN_CANOPY &&
                ts.phase != TamedSquirrelPhase.CLIMBING_DOWN_TRUNK &&
                ts.phase != TamedSquirrelPhase.CLIMBING_UP_TRUNK
            if (isOnGrass) {
                val tsLane = if (ts.isHopping && ts.hopStartLane.zTier > ts.depthLane.zTier) {
                    ts.hopStartLane
                } else {
                    ts.depthLane
                }
                if (matchesTier(tsLane)) {
                    val baseGroundY = if (ts.isHopping) {
                        ts.hopStartLane.groundY + (ts.depthLane.groundY - ts.hopStartLane.groundY) * ts.hopProgress + ts.subDepthOffsetY
                    } else {
                        ts.depthLane.groundY + ts.subDepthOffsetY
                    }
                    val altitudeNorm = (baseGroundY - (ts.normY + ts.subDepthOffsetY)).coerceAtLeast(0f)
                    val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                        baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SQUIRREL),
                        cameraZoom = cameraZoom,
                        screenHeightPx = hPx,
                        depthScaleFactor = SquirrelEngine.visualScale(ts),
                        density = density.density,
                    )
                    val motionStretch = GroundShadowEngine.hoppingMotionStretch(
                        isHopping = ts.isHopping,
                        hopProgress = ts.hopProgress,
                        idleBreathPhase = (breathPhase + 0.57f) % 1f,
                        takeoffProgress = 0.22f,
                    )
                    drawFeatheredGroundShadow(
                        GroundShadowEngine.computeAnimalShadow(
                            animalNormX = ts.normX,
                            groundNormY = TreeGeometryHelper.worldToScreenNormY(baseGroundY, cameraPanY),
                            altitudeNorm = altitudeNorm,
                            visualSizePx = visualPx,
                            screenWidthPx = wPx,
                            screenHeightPx = hPx,
                            light = light,
                            profile = GroundShadowEngine.profileForSpecies(SpeciesId.SQUIRREL),
                            motionStretch = motionStretch,
                            facingRight = ts.facingRight,
                            opacityMultiplier = entityAlpha,
                        ),
                    )
                }
            }
        }

        // 4. Ecosystem Ground Creatures (Elephant, Giraffe, Bear, Boar, Tiger, Beaver, Snake, Ant, Inchworm, Snail)
        ecosystemCreatures.forEach { creature ->
            val isClimbing = creature.behavior == CreatureBehaviorState.CLIMBING_TRUNK
            val isOnCanopy = creature.kind == EcosystemCreatureKind.INCHWORM && (
                creature.behavior == CreatureBehaviorState.ATTACKING_TREE ||
                    creature.behavior == CreatureBehaviorState.COCOONING
                )
            val isFlying = creature.kind == EcosystemCreatureKind.WOODPECKER ||
                creature.kind == EcosystemCreatureKind.EAGLE
            if (isFlying || isClimbing || isOnCanopy) return@forEach
            if (EntityWorldScaleConfig.shouldUseInsectLod(creature.kind, cameraZoom, treeCameraView)) return@forEach
            val exitProg = creature.forestExitProgress.coerceIn(0f, 1f)
            val matchesPass = if (exitProg > 0f) behindTreeOnly else matchesTier(creature.depthLane)
            if (!matchesPass) return@forEach

            val exitScale = if (exitProg > 0f) EcosystemEngine.forestExitScale(exitProg) else 1f
            val exitAlpha = if (exitProg > 0f) EcosystemEngine.forestExitAlpha(exitProg) else 1f
            val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(creature.kind),
                cameraZoom = cameraZoom,
                screenHeightPx = hPx,
                depthLane = creature.depthLane,
                density = density.density,
            ) * exitScale
            val groundY = TreeGeometryHelper.worldToScreenNormY(creature.normY + creature.subDepthOffsetY, cameraPanY)
            val motionStretch = GroundShadowEngine.creatureMotionStretch(
                behavior = creature.behavior,
                ageSec = creature.ageSec,
                attackPulse = creature.attackPulse,
                uidSeed = (creature.uid % 19L) * 0.41f,
            )
            drawFeatheredGroundShadow(
                GroundShadowEngine.computeAnimalShadow(
                    animalNormX = creature.normX,
                    groundNormY = groundY,
                    altitudeNorm = 0f,
                    visualSizePx = visualPx,
                    screenWidthPx = wPx,
                    screenHeightPx = hPx,
                    light = light,
                    profile = GroundShadowEngine.profileForEcosystemKind(creature.kind),
                    motionStretch = motionStretch,
                    facingRight = creature.facingRight,
                    opacityMultiplier = entityAlpha * exitAlpha,
                ),
            )
        }

        // 5. Summoned Ground Companions (Rabbit, Kitten, Puppy, etc.)
        if (!behindTreeOnly) {
            companions.forEach { comp ->
                if (EntityWorldScaleConfig.anchorFor(comp.species) != EntityAnchor.BOTTOM_CENTER) return@forEach
                val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(comp.species),
                    cameraZoom = cameraZoom,
                    screenHeightPx = hPx,
                    depthLane = DepthLane.FOREGROUND,
                    density = density.density,
                )
                val compPhase = (breathPhase + (comp.uid % 13L) * 0.11f) % 1f
                val breathStretch = sin(compPhase * 2f * PI.toFloat()) * 0.06f
                drawFeatheredGroundShadow(
                    GroundShadowEngine.computeAnimalShadow(
                        animalNormX = comp.normX,
                        groundNormY = TreeGeometryHelper.worldToScreenNormY(comp.normY + comp.subDepthOffsetY, cameraPanY),
                        altitudeNorm = 0f,
                        visualSizePx = visualPx,
                        screenWidthPx = wPx,
                        screenHeightPx = hPx,
                        light = light,
                        profile = GroundShadowEngine.profileForSpecies(comp.species),
                        motionStretch = breathStretch,
                        facingRight = true,
                        opacityMultiplier = entityAlpha,
                    ),
                )
            }
        }

        // 6. Ground-perched Reward Sparrow behind the tree
        if (behindTreeOnly && !isTreeDead && !isTreeHiddenForRebirth && sparrow != null) {
            if (sparrow.isGroundPerchedBehindTree && sparrow.phase == SparrowPhase.PERCHED) {
                val spVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.SPARROW,
                    cameraZoom = cameraZoom,
                    screenHeightPx = hPx,
                    depthLane = DepthLane.FAR_BACK,
                    density = density.density,
                )
                val spBreath = sin(((breathPhase + 0.19f) % 1f) * 2f * PI.toFloat()) * 0.055f
                val groundBaseNormY = sparrow.normY + sparrow.hopAltitudeNormY + sparrow.subDepthOffsetY
                drawFeatheredGroundShadow(
                    GroundShadowEngine.computeAnimalShadow(
                        animalNormX = sparrow.normX,
                        groundNormY = TreeGeometryHelper.worldToScreenNormY(groundBaseNormY, cameraPanY),
                        altitudeNorm = sparrow.hopAltitudeNormY,
                        visualSizePx = spVisualPx,
                        screenWidthPx = wPx,
                        screenHeightPx = hPx,
                        light = light,
                        profile = GroundShadowEngine.profileForSpecies(SpeciesId.SPARROW),
                        motionStretch = spBreath,
                        facingRight = sparrow.facingRight,
                        opacityMultiplier = entityAlpha,
                    ),
                )
            }
        }
    }
}

/**
 * Renders automatic sun/moon-reactive ground shadows for non-swimming frogs in the Stream scene.
 */
@Composable
fun StreamAnimalShadowsLayer(
    frogs: List<StreamFrog>,
    dayNightProgress: Float,
    weatherProgress: Float,
    entityAlpha: Float,
    modifier: Modifier = Modifier,
) {
    if (frogs.isEmpty() || entityAlpha <= 0.001f) return
    val density = LocalDensity.current
    val light = GroundShadowEngine.computeCelestialLight(
        dayNightProgress = dayNightProgress,
        weatherProgress = weatherProgress,
    )
    val infinite = rememberInfiniteTransition(label = "stream_shadow_breath")
    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stream_shadow_breath_phase",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val wPx = size.width
        val hPx = size.height
        if (wPx <= 0f || hPx <= 0f) return@Canvas

        frogs.forEach { frog ->
            if (frog.mode == StreamFrogMode.SWIMMING ||
                frog.mode == StreamFrogMode.FALLING_INTO_WATER ||
                frog.mode == StreamFrogMode.JUMPING_INTO_WATER ||
                frog.logSlotIndex != null
            ) {
                return@forEach
            }
            val depthScale = frog.effectiveDepthScale
            val baseSizePx = with(density) { (if (frog.isLarge) 64.dp else 50.dp).toPx() }
            val visualPx = (baseSizePx * depthScale).coerceIn(32f, 118f)
            val isHopping = frog.mode == StreamFrogMode.HOPPING_GRASS ||
                frog.mode == StreamFrogMode.HOPPING_TO_LILY ||
                frog.mode == StreamFrogMode.HOPPING_TO_BANK
            val altitudeNorm = frog.hopArcLiftNormY.coerceAtLeast(0f)
            val waterFade = if (frog.isJumpingDirectlyIntoWater) {
                (1f - frog.actionProgress * 0.85f).coerceIn(0.15f, 1f)
            } else if (frog.mode == StreamFrogMode.HOPPING_TO_BANK || (frog.mode == StreamFrogMode.HOPPING_TO_LILY && frog.launchedFromWater)) {
                (0.25f + frog.actionProgress * 0.75f).coerceIn(0.25f, 1f)
            } else {
                1f
            }
            val seedPhase = (breathPhase + (frog.uid % 9L) * 0.11f) % 1f
            val motionStretch = GroundShadowEngine.hoppingMotionStretch(
                isHopping = isHopping,
                hopProgress = frog.actionProgress,
                idleBreathPhase = seedPhase,
            )
            val profile = GroundShadowEngine.profileForSpecies(
                if (frog.isLarge) SpeciesId.LARGE_FROG else SpeciesId.SMALL_FROG,
            )
            drawFeatheredGroundShadow(
                GroundShadowEngine.computeAnimalShadow(
                    animalNormX = frog.normX,
                    groundNormY = frog.normY,
                    altitudeNorm = altitudeNorm,
                    visualSizePx = visualPx,
                    screenWidthPx = wPx,
                    screenHeightPx = hPx,
                    light = light,
                    profile = profile,
                    motionStretch = motionStretch,
                    facingRight = frog.facingRight,
                    opacityMultiplier = entityAlpha * waterFade,
                ),
            )
        }
    }
}
