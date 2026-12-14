package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import com.example.model.safeCoerceIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.BirdAnimationState
import com.example.model.DepthLane
import com.example.model.EagleDepthLayer
import com.example.model.EagleHunterEngine
import com.example.model.EagleMinigamePhase
import com.example.model.EagleMinigameState
import com.example.model.EaglePreyKind
import com.example.model.EntityAnchor
import com.example.model.EntityWorldScaleConfig
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.GroundShadowEngine
import com.example.model.SquirrelAnimationState
import com.example.model.WoodpeckerTargetMode
import com.example.model.WorldEagle
import com.example.model.WorldEaglePhase
import com.example.model.eagle.EagleAnimationEngine
import com.example.model.eagle.EagleFlightMotion
import com.example.model.insect.InsectCanvasController
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SunYellow
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Renders the roaming 4-layer Eagle in the normal Knowledge Meadow with bug-like depth clarity:
 * - Layer 4 (`FAR_HAZY_SKY`, xa nhất): very slow, strong blur (`1.6dp`), very small (`~44dp`), `zIndex = 1.6f`.
 * - Layer 3 (`BEHIND_TREE`, ngay phía sau cây): slow, light blur (`0.8dp`), small (`~72dp`), `zIndex = 2.5f` (< tree `3.0f`).
 * - Layer 2 (`MID_APPROACH`, ngang cây): normal speed, normal crisp colors (no blur), medium (`~112dp`), golden ring + instant tap into Protection Minigame.
 * - Layer 1 (`NEAR_HUNT`, trước cây): fast speed, normal crisp colors (no blur), quite large (`~170dp`), 10s crimson hunt countdown.
 */
@Composable
fun WorldEagleOverlay(
    eagle: WorldEagle,
    screenWidthPx: Float,
    screenHeightPx: Float,
    cameraZoom: Float,
    cameraPanY: Float = 0f,
    treeLevel: Int = 1,
    treeStage: TreeStage = TreeGeometryHelper.specForLevel(treeLevel).stage,
    viewportAspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    isInteractionDisabled: Boolean = false,
    entityAlpha: Float,
    onTapEagle: () -> Unit,
) {
    val density = LocalDensity.current
    val screenNormY = EagleHunterEngine.computeEagleScreenNormY(
        eagle = eagle,
        treeLevel = treeLevel,
        cameraPanY = cameraPanY,
    )
    // Skip rendering & hit-testing completely while off-screen (e.g., L3/L2/L1 parked above View 1 in 2-View mode)
    val isDivingOrCarrying = eagle.phase == WorldEaglePhase.SWOOPING_DIVE ||
        eagle.phase == WorldEaglePhase.CARRYING_PREY_AWAY
    val isOnScreen = isDivingOrCarrying || screenNormY in -0.14f..1.14f
    if (!isOnScreen) return

    // Wide continuous 4-layer size progression driven smoothly by eagle.visualScale:
    // Layer 4 (0.30f) -> ~44dp | Layer 3 (0.50f) -> ~72dp | Layer 2 (0.76f) -> ~112dp | Layer 1 (1.15f) -> ~170dp
    val heightScale = (screenHeightPx / with(density) { 420.dp.toPx() }).coerceIn(0.75f, 1.15f)
    val scaleSpan = (EagleDepthLayer.NEAR_HUNT.scale - EagleDepthLayer.FAR_HAZY_SKY.scale).coerceAtLeast(0.1f)
    val scaleT = ((eagle.visualScale - EagleDepthLayer.FAR_HAZY_SKY.scale) / scaleSpan).coerceIn(0f, 1f)
    val visualDp = (38f + scaleT * 102f) * heightScale
    val visualPx = with(density) { visualDp.dp.toPx() }
        .coerceIn(with(density) { 34.dp.toPx() }, with(density) { 156.dp.toPx() })
    val minTouchPx = with(density) {
        if (eagle.layer == EagleDepthLayer.MID_APPROACH) 112.dp.toPx() else 52.dp.toPx()
    }
    val touchPx = maxOf(visualPx + with(density) { 28.dp.toPx() }, minTouchPx)
    val (leftPx, topPx) = EntityWorldScaleConfig.computeTopLeftPx(
        anchorXPx = screenWidthPx * eagle.normX,
        anchorYPx = screenHeightPx * screenNormY,
        boxWidthPx = touchPx,
        boxHeightPx = touchPx,
        anchor = EntityAnchor.CENTER,
    )

    val infinite = rememberInfiniteTransition(label = "world_eagle_ring")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eagle_ring_pulse",
    )
    val urgentBlink by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 260, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eagle_countdown_blink",
    )

    // Dynamic Z-index: L2 elevates IN FRONT of tree (12.5f > 3.0f) whenever horizontally near trunk/canopy
    val resolvedZIndex = when {
        isDivingOrCarrying || eagle.layer == EagleDepthLayer.NEAR_HUNT -> EagleDepthLayer.NEAR_HUNT.zIndex
        eagle.layer == EagleDepthLayer.MID_APPROACH -> {
            val canopyRx = TreeGeometryHelper.canopyRadiusXNorm(
                stage = treeStage,
                level = treeLevel,
                viewportWidthOverHeight = viewportAspectRatio,
            )
            if (abs(eagle.normX - TreeGeometryHelper.TREE_CENTER_X) <= canopyRx + 0.08f) {
                EagleDepthLayer.MID_APPROACH.zIndex // 12.5f: in front of tree so foliage never hides tap target
            } else {
                2.85f // tree plane when flying clear on the sides
            }
        }
        else -> eagle.layer.zIndex // L4 = 1.6f, L3 = 2.5f (strictly behind tree 3.0f)
    }

    val finalAlpha = (entityAlpha * eagle.layer.layerAlpha).coerceIn(0f, 1f)
    val blurDp = eagle.layer.blurDp
    val interactive = eagle.layer == EagleDepthLayer.MID_APPROACH && eagle.phase == WorldEaglePhase.APPROACHING_MID
    val canReceiveTap = !isInteractionDisabled && !isDivingOrCarrying && eagle.phase != WorldEaglePhase.LEAVING

    // CRITICAL: offset & size MUST precede graphicsLayer(alpha) so Compose never clips an alpha < 1f layer to (0, 0)!
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .zIndex(resolvedZIndex)
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(with(density) { touchPx.toDp() })
            .graphicsLayer {
                alpha = finalAlpha
                clip = false
            }
            .then(
                if (canReceiveTap) {
                    Modifier.pointerInput(eagle.uid, eagle.layer, eagle.phase) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = eagle.layer == EagleDepthLayer.FAR_HAZY_SKY ||
                                    eagle.layer == EagleDepthLayer.BEHIND_TREE,
                            )
                            down.consume()
                            onTapEagle()
                        }
                    }
                } else {
                    Modifier
                },
            )
            .testTag("world_eagle_layer_${eagle.layer.layerNumber}"),
    ) {
        // Layer 2 (ngang cây): Golden dashed + pulsing shield ring inviting the player to start Protection Minigame
        if (interactive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension * (0.41f + pulse * 0.05f)
                drawCircle(
                    color = SunYellow.copy(alpha = 0.22f + pulse * 0.14f),
                    radius = r,
                )
                drawCircle(
                    color = HoneyOrange.copy(alpha = 0.94f),
                    radius = r,
                    style = Stroke(
                        width = 5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), phase = pulse * 22f),
                    ),
                )
            }
        }

        // Eagle artwork: Duolingo soaring/banking/parabolic-swoop/talon-carry animation
        val worldEagleMotion = when (eagle.phase) {
            WorldEaglePhase.SWOOPING_DIVE -> EagleFlightMotion.SWOOP_DIVE
            WorldEaglePhase.CARRYING_PREY_AWAY -> EagleFlightMotion.CARRY_PREY_AWAY
            WorldEaglePhase.LEAVING -> EagleFlightMotion.LEAVING_FLAP
            else -> EagleFlightMotion.SOARING_PATROL
        }
        val isCarrying = eagle.phase == WorldEaglePhase.CARRYING_PREY_AWAY && eagle.carriedPreyKind != null

        // Carried prey clutched directly inside the eagle's golden talons (drawn right under talons)
        val carried = eagle.carriedPreyKind
        if (carried != null && isCarrying) {
            val (talonDx, talonDy) = InsectCanvasController.computeAnchorLocalOffsetPx(
                boxSizePx = visualPx,
                anchorNormX = EagleAnimationEngine.CARRY_TALON_ANCHOR_NORM_X,
                anchorNormY = EagleAnimationEngine.CARRY_TALON_ANCHOR_NORM_Y,
                fillRatio = EagleAnimationEngine.CONTENT_FILL_RATIO,
                flipHorizontal = !eagle.facingRight,
            )
            SpeciesSprite2D(
                species = carried.speciesId,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = talonDx.roundToInt(),
                            y = (talonDy + visualPx * 0.08f).roundToInt(),
                        )
                    }
                    .size(with(density) { (visualPx * 0.40f).toDp() }),
            )
        }

        EagleArtworkSprite(
            facingRight = eagle.facingRight,
            paleFactor = eagle.layer.paleFactor,
            motion = worldEagleMotion,
            diveProgress = eagle.diveProgress,
            isCarryingPrey = isCarrying,
            modifier = Modifier
                .then(
                    if (blurDp > 0.05f) {
                        Modifier.blur(
                            radius = blurDp.dp,
                            edgeTreatment = BlurredEdgeTreatment.Unbounded,
                        )
                    } else {
                        Modifier
                    },
                )
                .size(with(density) { visualPx.toDp() }),
        )

        // Layer 1 (trước cây): Sleek dive countdown bar pinned right above Eagle (#DD6B20 -> flashing #E53E3E)
        if (eagle.phase == WorldEaglePhase.HUNTING_NEAR) {
            val diveCountdownProgress = (eagle.huntCountdownSec / EagleHunterEngine.NEAR_HUNT_DURATION_SEC)
                .coerceIn(0f, 1f)
            val isCritical = diveCountdownProgress <= 0.35f
            val colorT = (1f - diveCountdownProgress).coerceIn(0f, 1f)
            val barColor = lerp(Color(0xFFDD6B20), Color(0xFFE53E3E), (colorT * 1.35f).coerceIn(0f, 1f))
                .copy(alpha = if (isCritical) urgentBlink else 1f)
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 2.dp)
                    .size(width = 74.dp, height = 11.dp)
                    .testTag("eagle_l1_dive_countdown_bar"),
            ) {
                val radius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                // Dark pill track
                drawRoundRect(
                    color = Color(0xCC1A202C),
                    cornerRadius = radius,
                )
                // Animated fill bar
                val pad = 1.6.dp.toPx()
                val innerW = ((size.width - pad * 2f) * diveCountdownProgress).coerceAtLeast(0f)
                if (innerW > 0.5f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(pad, pad),
                        size = Size(innerW, size.height - pad * 2f),
                        cornerRadius = CornerRadius((size.height - pad * 2f) * 0.5f),
                    )
                }
                // Crisp outer border (flashes warm gold/white when nearly empty)
                drawRoundRect(
                    color = if (isCritical) Color(0xFFFFD54F).copy(alpha = urgentBlink) else Color.White.copy(alpha = 0.92f),
                    cornerRadius = radius,
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }
        }

        // Compact Layer 2 call-to-action shield pill
        if (interactive) {
            Surface(
                color = HoneyOrange,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, Color.White),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-4).dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Chạm để bảo vệ thú",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "Chạm bảo vệ!",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * Full interactive 5-round Eagle Protection Minigame overlay rendered directly on the Knowledge Tree meadow:
 * - Unrelated world animals are hidden by the parent screen while active.
 * - All 5 prey species (Rabbit, Squirrel, Woodpecker, Sparrow, Frog — prioritizing player's tamed pets) stand on the meadow.
 * - Tree base holds the SINGLE safe shelter spot (`SHELTER_X, SHELTER_Y`).
 * - Eagle flies overhead with a comic callout showing which prey it intends to snatch; tapping the matching prey hides it safely!
 */
@Composable
fun EagleProtectionMinigameLayer(
    minigame: EagleMinigameState,
    screenWidthPx: Float,
    screenHeightPx: Float,
    cameraZoom: Float,
    onTapPrey: (EaglePreyKind) -> Unit,
    onTapEagle: () -> Unit,
    dayNightProgress: Float = 0f,
    weatherProgress: Float = 0f,
) {
    if (!minigame.isActive) return
    val density = LocalDensity.current
    val minTouchPx56 = with(density) { 56.dp.toPx() }
    val effectiveZoom = cameraZoom.coerceIn(0.95f, 1.40f)
    val celestialLight = GroundShadowEngine.computeCelestialLight(
        dayNightProgress = dayNightProgress,
        weatherProgress = weatherProgress,
    )

    val infinite = rememberInfiniteTransition(label = "eagle_mg_anim")
    val shelterPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shelter_pulse",
    )

    // 1. Top compact 5-round progress HUD banner (aligned cleanly between Top-Left & Top-Right HUD at 640x360dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(18f)
            .displayCutoutPadding()
            .padding(top = 6.dp, start = 8.dp, end = 8.dp),
    ) {
        Surface(
            color = Color(0xF5FFFDF5),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, HoneyOrange),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 304.dp)
                .testTag("eagle_minigame_hud"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Bảo vệ thú khỏi đại bàng",
                        tint = LeafGreen,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Bảo vệ thú (${minigame.savedCount}/${minigame.totalRounds} • Cần ${EagleHunterEngine.MINIGAME_WIN_MIN_SAVED})",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestInk,
                    )
                }

                // 5 round status chips
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (idx in 0 until minigame.totalRounds) {
                        val res = minigame.roundResults.getOrNull(idx)
                        val isCurrent = (idx + 1) == minigame.currentRound && res == null
                        val bg = when {
                            res == true -> LeafGreen
                            res == false -> Color(0xFFE53935)
                            isCurrent -> SunYellow
                            else -> Color(0xFFE6EBD9)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(22.dp)
                                .background(bg, CircleShape),
                        ) {
                            when (res) {
                                true -> Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Đã cứu",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                false -> Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Bị bắt",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                                null -> Text(
                                    text = "${idx + 1}",
                                    fontFamily = Baloo2FontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestInk,
                                )
                            }
                        }
                    }
                }

                minigame.roundBannerTextVi?.let { msg ->
                    Text(
                        text = msg,
                        fontFamily = Baloo2FontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ForestInk.copy(alpha = 0.86f),
                        textAlign = TextAlign.Center,
                        lineHeight = 15.sp,
                    )
                }
            }
        }
    }

    // 2. Single-Slot Tree Base Safe Shelter Ring right at the roots (SHELTER_X, SHELTER_Y)
    val shelterSizePx = with(density) { 86.dp.toPx() }
    val (shLeft, shTop) = EntityWorldScaleConfig.computeTopLeftPx(
        anchorXPx = screenWidthPx * EagleHunterEngine.SHELTER_X,
        anchorYPx = screenHeightPx * EagleHunterEngine.SHELTER_Y,
        boxWidthPx = shelterSizePx,
        boxHeightPx = shelterSizePx,
        anchor = EntityAnchor.BOTTOM_CENTER,
    )
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .zIndex(5.2f)
            .offset { IntOffset(shLeft.roundToInt(), shTop.roundToInt()) }
            .size(with(density) { shelterSizePx.toDp() })
            .testTag("eagle_minigame_shelter"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val occupied = minigame.shelteredKind != null
            val ringColor = if (occupied) LeafGreen else Color(0xFF26A69A)
            val r = size.minDimension * (0.42f + shelterPulse * 0.04f)
            drawCircle(
                color = ringColor.copy(alpha = if (occupied) 0.30f else 0.16f + shelterPulse * 0.08f),
                radius = r,
                center = Offset(size.width * 0.5f, size.height * 0.62f),
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.90f),
                radius = r,
                center = Offset(size.width * 0.5f, size.height * 0.62f),
                style = Stroke(width = 4.5f),
            )
        }
        Surface(
            color = if (minigame.shelteredKind != null) LeafGreen else Color(0xE6FFFFFF),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.2.dp, LeafGreen),
            modifier = Modifier.offset(y = 14.dp),
        ) {
            Text(
                text = if (minigame.shelteredKind != null) "Đang trốn (1/1)" else "Gốc cây trốn (1 chỗ)",
                fontFamily = Baloo2FontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (minigame.shelteredKind != null) Color.White else ForestInk,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
            )
        }
    }

    // 2b. Soft directional sun/moon ground shadows beneath all grounded minigame prey animals
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(6.1f),
    ) {
        minigame.preySlots.forEachIndexed { idx, slot ->
            if (slot.isCaughtThisRound) return@forEachIndexed
            val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(slot.kind.speciesId),
                cameraZoom = effectiveZoom,
                screenHeightPx = screenHeightPx,
                depthLane = DepthLane.FOREGROUND,
                density = density.density,
            ).coerceIn(with(density) { 54.dp.toPx() }, with(density) { 96.dp.toPx() })
            val isSparrow = slot.kind == EaglePreyKind.SPARROW
            val groundY = if (isSparrow) (slot.normY + 0.045f).coerceAtMost(0.94f) else slot.normY
            val altitude = if (isSparrow) 0.042f else 0f
            val motionStretch = ((shelterPulse - 0.5f) * 2f) * (if (slot.isInShelter) 0.04f else 0.09f) *
                if (idx % 2 == 0) 1f else -1f
            drawFeatheredGroundShadow(
                GroundShadowEngine.computeAnimalShadow(
                    animalNormX = slot.normX,
                    groundNormY = groundY,
                    altitudeNorm = altitude,
                    visualSizePx = visualPx,
                    screenWidthPx = size.width,
                    screenHeightPx = size.height,
                    light = celestialLight,
                    profile = GroundShadowEngine.profileForSpecies(slot.kind.speciesId),
                    motionStretch = motionStretch,
                    facingRight = slot.facingRight,
                ),
            )
        }
    }

    // 3. The 5 Prey Animals (Rabbit, Squirrel, Woodpecker, Sparrow, Frog) — instant pointerInput tap to dash into tree-base shelter!
    val canTapPrey = minigame.phase == EagleMinigamePhase.SHOWING_INTENT && minigame.shelteredKind == null
    minigame.preySlots.forEach { slot ->
        key(slot.kind) {
            val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(slot.kind.speciesId),
                cameraZoom = effectiveZoom,
                screenHeightPx = screenHeightPx,
                depthLane = DepthLane.FOREGROUND,
                density = density.density,
            ).coerceIn(with(density) { 54.dp.toPx() }, with(density) { 96.dp.toPx() })
            val touchPx = maxOf(visualPx + with(density) { 18.dp.toPx() }, minTouchPx56)
            val anchor = if (slot.kind == EaglePreyKind.SPARROW) EntityAnchor.CENTER else EntityAnchor.BOTTOM_CENTER
            val (pLeft, pTop) = EntityWorldScaleConfig.computeTopLeftPx(
                anchorXPx = screenWidthPx * slot.normX,
                anchorYPx = screenHeightPx * slot.normY,
                boxWidthPx = touchPx,
                boxHeightPx = touchPx,
                anchor = anchor,
            )
            val preyZ = when {
                slot.isCaughtThisRound -> 14.2f
                slot.isInShelter -> 6.5f
                else -> 7.2f + slot.normY
            }

            Box(
                contentAlignment = if (anchor == EntityAnchor.BOTTOM_CENTER) Alignment.BottomCenter else Alignment.Center,
                modifier = Modifier
                    .zIndex(preyZ)
                    .offset { IntOffset(pLeft.roundToInt(), pTop.roundToInt()) }
                    .size(with(density) { touchPx.toDp() })
                    .then(
                        if (canTapPrey && !slot.isCaughtThisRound) {
                            Modifier.pointerInput(slot.kind, canTapPrey) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = true)
                                    down.consume()
                                    onTapPrey(slot.kind)
                                }
                            }
                        } else {
                            Modifier
                        },
                    )
                    .testTag("eagle_mg_prey_${slot.kind.name.lowercase()}"),
            ) {
                MinigamePreyArtwork(
                    kind = slot.kind,
                    facingRight = slot.facingRight,
                    isMoving = slot.isInShelter || slot.isCaughtThisRound,
                    visualSizePx = visualPx,
                    modifier = Modifier.size(with(density) { visualPx.toDp() }),
                )

                // Tamed pet heart badge so the child immediately recognizes their beloved tamed animals
                if (slot.isPlayerTamed && !slot.isCaughtThisRound) {
                    Surface(
                        color = Color(0xFFFF4081),
                        shape = CircleShape,
                        border = BorderStroke(1.2.dp, Color.White),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(18.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Thú đã thuần hoá",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }

                // Crisp animal name pill beneath each prey
                if (!slot.isCaughtThisRound) {
                    Surface(
                        color = if (slot.isInShelter) LeafGreen else Color(0xEEFFFFFF),
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, if (slot.isInShelter) Color.White else ForestInk.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 11.dp),
                    ) {
                        Text(
                            text = slot.kind.shortLabelVi,
                            fontFamily = Baloo2FontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (slot.isInShelter) Color.White else ForestInk,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }

    // 4. Minigame Eagle: in 2-View hovers unseen above View 1 (`hoverY < 0f`) and only enters from top edge when swooping down!
    val eagleVisualPx = with(density) { 98.dp.toPx() }
    val showMinigameEagle = minigame.eagleY > -0.14f
    if (showMinigameEagle) {
        val (eLeft, eTop) = EntityWorldScaleConfig.computeTopLeftPx(
            anchorXPx = screenWidthPx * minigame.eagleX,
            anchorYPx = screenHeightPx * minigame.eagleY,
            boxWidthPx = eagleVisualPx,
            boxHeightPx = eagleVisualPx,
            anchor = EntityAnchor.CENTER,
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .zIndex(14.5f)
                .offset { IntOffset(eLeft.roundToInt(), eTop.roundToInt()) }
                .size(with(density) { eagleVisualPx.toDp() })
                .pointerInput("minigame_eagle") {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        down.consume()
                        onTapEagle()
                    }
                }
                .testTag("eagle_minigame_eagle"),
        ) {
            val isMinigameSwoop = minigame.phase == EagleMinigamePhase.SWOOPING_TO_RESOLVE
            val mgAscending = isMinigameSwoop && minigame.swoopProgress >= 0.5f
            val mgCarrying = mgAscending && minigame.eagleCarryingKind != null
            val mgMotion = when {
                mgCarrying -> EagleFlightMotion.CARRY_PREY_AWAY
                isMinigameSwoop -> EagleFlightMotion.SWOOP_DIVE
                else -> EagleFlightMotion.SOARING_PATROL
            }
            val mgDiveProg = if (isMinigameSwoop && !mgAscending) {
                (minigame.swoopProgress * 2f).safeCoerceIn(0f, 1f)
            } else {
                0f
            }
            EagleArtworkSprite(
                facingRight = minigame.eagleFacingRight,
                paleFactor = 0f,
                motion = mgMotion,
                diveProgress = mgDiveProg,
                isAscending = mgAscending,
                isCarryingPrey = mgCarrying,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    // Intent Callout Bubble stays cleanly visible in View 1 during SHOWING_INTENT even while Eagle patrols unseen in View 2 sky
    val intentKind = minigame.targetKind
    if (intentKind != null && minigame.phase == EagleMinigamePhase.SHOWING_INTENT) {
        val bubbleW = with(density) { 122.dp.toPx() }
        val bubbleH = with(density) { 74.dp.toPx() }
        val isTwoViewHover = minigame.hoverY < 0f
        val bubbleAnchorX = if (isTwoViewHover) {
            (screenWidthPx * minigame.eagleX)
                .safeCoerceIn(bubbleW * 0.62f, screenWidthPx - bubbleW * 0.62f)
        } else {
            (screenWidthPx * minigame.eagleX + if (minigame.eagleFacingRight) bubbleW * 0.42f else -bubbleW * 0.42f)
                .safeCoerceIn(bubbleW * 0.56f, screenWidthPx - bubbleW * 0.56f)
        }
        val bubbleAnchorY = if (isTwoViewHover) {
            (screenHeightPx * 0.32f).safeCoerceIn(with(density) { 104.dp.toPx() }, screenHeightPx * 0.46f)
        } else {
            (screenHeightPx * minigame.eagleY + with(density) { 44.dp.toPx() })
                .safeCoerceIn(with(density) { 82.dp.toPx() }, screenHeightPx * 0.56f)
        }
        val reactFrac = (minigame.phaseTimerSec / minigame.reactionTotalSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)

        Surface(
            color = Color(0xFFFFFBF0),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(2.5.dp, Color(0xFFE53935)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .zIndex(16f)
                .offset {
                    IntOffset(
                        (bubbleAnchorX - bubbleW * 0.5f).roundToInt(),
                        (bubbleAnchorY - bubbleH * 0.5f).roundToInt(),
                    )
                }
                .size(width = 122.dp, height = 74.dp)
                .testTag("eagle_intent_callout"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0x22E53935),
                            radius = size.minDimension * 0.48f,
                        )
                        drawArc(
                            color = Color(0xFFE53935),
                            startAngle = -90f,
                            sweepAngle = 360f * reactFrac,
                            useCenter = false,
                            style = Stroke(width = 5f, cap = StrokeCap.Round),
                        )
                    }
                    SpeciesSprite2D(
                        species = intentKind.speciesId,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Column(
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "Bắt!",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFD32F2F),
                    )
                    Text(
                        text = intentKind.shortLabelVi,
                        fontFamily = Baloo2FontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestInk,
                    )
                }
            }
        }
    }
}

@Composable
private fun MinigamePreyArtwork(
    kind: EaglePreyKind,
    facingRight: Boolean,
    isMoving: Boolean,
    visualSizePx: Float,
    modifier: Modifier = Modifier,
) {
    when (kind) {
        EaglePreyKind.WOODPECKER -> WoodpeckerSpritesheetSprite(
            targetMode = if (isMoving) WoodpeckerTargetMode.FLYING else WoodpeckerTargetMode.STOPPED,
            facingRight = facingRight,
            anchorBottomCenter = true,
            modifier = modifier,
            fallbackContent = {
                SpeciesSprite2D(
                    species = kind.speciesId,
                    modifier = Modifier.fillMaxSize(),
                )
            },
        )
        EaglePreyKind.SPARROW -> BirdSpritesheetSprite(
            animState = if (isMoving) BirdAnimationState.FLYING else BirdAnimationState.PERCHED,
            facingRight = facingRight,
            modifier = modifier,
            fallbackContent = {
                SpeciesSprite2D(
                    species = kind.speciesId,
                    modifier = Modifier.fillMaxSize(),
                )
            },
        )
        EaglePreyKind.FROG -> FrogSpritesheetSprite(
            isHopping = isMoving,
            hopProgress = if (isMoving) 0.52f else 0f,
            facingRight = facingRight,
            isLarge = false,
            visualSizePx = visualSizePx,
            modifier = modifier,
            fallbackContent = {
                SpeciesSprite2D(
                    species = kind.speciesId,
                    modifier = Modifier.fillMaxSize(),
                )
            },
        )
        EaglePreyKind.SQUIRREL -> SquirrelSpritesheetSprite(
            animState = SquirrelAnimationState.JUMP_GRASS,
            facingRight = facingRight,
            isMoving = isMoving,
            anchorBottomCenter = true,
            modifier = modifier,
        )
        EaglePreyKind.RABBIT -> SpeciesSprite2D(
            species = kind.speciesId,
            modifier = modifier.graphicsLayer {
                scaleX = if (facingRight) 1f else -1f
            },
        )
    }
}
