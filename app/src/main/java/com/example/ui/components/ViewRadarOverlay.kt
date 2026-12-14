package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import com.example.model.safeCoerceIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.model.ActiveSquirrel
import com.example.model.CreatureBehaviorState
import com.example.model.DroppedSeed
import com.example.model.DroppedToken
import com.example.model.EagleHunterEngine
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.SquirrelBehavior
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import com.example.model.WorldEagle
import com.example.ui.theme.Baloo2FontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val RadarBlue = Color(0xFF2B6CB0)
private val RadarOrange = Color(0xFFDD6B20)
private val RadarRed = Color(0xFFE53E3E)
private val RadarGreen = Color(0xFF2F855A)

private const val EAGLE_CLAMP_MIN_X = 0.18f
private const val EAGLE_CLAMP_MAX_X = 0.82f
private const val GROUND_CLAMP_MIN_X = 0.22f
private const val GROUND_CLAMP_MAX_X = 0.82f
private const val GROUND_CLUSTER_THRESHOLD_DP = 46f
private const val SPIDER_EXCLUSION_RADIUS_DP = 54f
private const val MAX_GROUND_RADAR_PINS = 3
private val RADAR_HITBOX_DP = 48.dp
private val RADAR_PILL_DIAMETER_DP = 38.dp

private enum class GroundRadarIconKind {
    BEAST_ATTACK,
    SQUIRREL_ACTIVE,
    MEADOW_LOOT,
    WILD_ROAMING,
}

private data class GroundRadarCandidate(
    val id: String,
    val priority: Int, // 1 = Red Urgent, 2 = Orange Active, 3 = Green Calm
    val normX: Float,
    val iconKind: GroundRadarIconKind,
    val itemCount: Int = 1,
)

private data class GroundRadarPin(
    val id: String,
    val priority: Int,
    val centerXDp: Float,
    val iconKind: GroundRadarIconKind,
    val clusterCount: Int,
)

/**
 * Sprint B1: Bidirectional 2-View Spatial Radar Overlay.
 * - In [TreeCameraView.LOWER_ROOT]: tracks patrolling/hunting Eagle along top edge below top HUD.
 * - In [TreeCameraView.UPPER_CANOPY]: displays up to 3 priority-filtered, smartly clustered ground pins
 *   safely above the Android Home gesture bar and clear of the Transition Spider anchor.
 * - Touch-through container: ONLY visible radar pills have interactive 48dp hitboxes (disabled while dragging).
 */
@Composable
fun ViewRadarOverlay(
    treeCameraView: TreeCameraView,
    treeLevel: Int,
    cameraZoom: Float,
    viewportAspectRatio: Float,
    activeEagle: WorldEagle?,
    ecosystemCreatures: List<EcosystemCreature>,
    wildSquirrel: ActiveSquirrel?,
    droppedTokens: List<DroppedToken>,
    droppedSeeds: List<DroppedSeed>,
    isDraggingItem: Boolean,
    isInteractionLocked: Boolean,
    onSwitchToUpperCanopy: () -> Unit,
    onSwitchToLowerRoot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (treeCameraView == TreeCameraView.PANORAMA_OVERVIEW) return

    val interactionDisabled = isDraggingItem || isInteractionLocked
    val dragDimAlpha by animateFloatAsState(
        targetValue = if (isDraggingItem) 0.35f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "radar_drag_dim_alpha",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "radar_motion")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "radar_halo_pulse",
    )
    val shakePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar_urgent_shake",
    )

    val eagleCd = stringResource(R.string.cd_radar_eagle_sky)
    val groundCd = stringResource(R.string.cd_radar_ground_activity)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .alpha(dragDimAlpha),
    ) {
        val density = LocalDensity.current
        val maxWidthDp = maxWidth.value
        val hitboxPx = with(density) { RADAR_HITBOX_DP.toPx() }
        val shakeOffsetPx = with(density) { (sin(shakePhase) * 2f).dp.toPx() }

        when (treeCameraView) {
            TreeCameraView.LOWER_ROOT -> {
                val dangerLevel = EagleHunterEngine.skyRadarDangerLevel(activeEagle)
                if (activeEagle != null && dangerLevel != null) {
                    val clampedNormX = activeEagle.normX.coerceIn(EAGLE_CLAMP_MIN_X, EAGLE_CLAMP_MAX_X)
                    val centerXPx = with(density) { (clampedNormX * maxWidthDp).dp.toPx() }
                    val topAnchorPx = with(density) { 52.dp.toPx() }
                    val urgentShake = if (dangerLevel == 3) shakeOffsetPx else 0f

                    val bgColor = when (dangerLevel) {
                        1 -> RadarBlue
                        2 -> RadarOrange
                        else -> RadarRed
                    }
                    val showHalo = dangerLevel == 2
                    val showExclamation = dangerLevel == 3

                    RadarPillNode(
                        bgColor = bgColor,
                        arrowUp = true,
                        showHalo = showHalo,
                        haloProgress = pulseProgress,
                        badgeText = if (showExclamation) "!" else null,
                        isBadgeUrgent = showExclamation,
                        contentDescriptionText = eagleCd,
                        testTagName = "radar_eagle_sky_pill",
                        clickableEnabled = !interactionDisabled,
                        onClick = onSwitchToUpperCanopy,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    x = (centerXPx - hitboxPx * 0.5f + urgentShake).roundToInt(),
                                    y = topAnchorPx.roundToInt(),
                                )
                            },
                    ) { center, radius ->
                        drawEagleRadarGlyph(center = center, radius = radius)
                    }
                }
            }

            TreeCameraView.UPPER_CANOPY -> {
                val spiderNormX = TreeGeometryHelper.transitionSpiderScreenNormX(
                    level = treeLevel,
                    viewportWidthOverHeight = viewportAspectRatio,
                    cameraZoom = cameraZoom,
                )
                val pins = remember(
                    ecosystemCreatures,
                    wildSquirrel,
                    droppedTokens,
                    droppedSeeds,
                    maxWidthDp,
                    spiderNormX,
                ) {
                    buildGroundRadarPins(
                        ecosystemCreatures = ecosystemCreatures,
                        wildSquirrel = wildSquirrel,
                        droppedTokens = droppedTokens,
                        droppedSeeds = droppedSeeds,
                        maxWidthDp = maxWidthDp,
                        spiderNormX = spiderNormX,
                    )
                }

                if (pins.isNotEmpty()) {
                    // Bottom-anchored touch-through band: bottom edge of 48.dp hitbox stays >= 48.dp above screen bottom & nav bar.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                            .padding(bottom = 48.dp),
                    ) {
                        pins.forEachIndexed { index, pin ->
                            val centerXPx = with(density) { pin.centerXDp.dp.toPx() }
                            val urgentShake = if (pin.priority == 1) shakeOffsetPx else 0f
                            val bgColor = when (pin.priority) {
                                1 -> RadarRed
                                2 -> RadarOrange
                                else -> RadarGreen
                            }
                            val badgeText = when {
                                pin.clusterCount >= 2 -> "+${pin.clusterCount}"
                                pin.priority == 1 -> "!"
                                else -> null
                            }

                            RadarPillNode(
                                bgColor = bgColor,
                                arrowUp = false,
                                showHalo = pin.priority == 1,
                                haloProgress = pulseProgress,
                                badgeText = badgeText,
                                isBadgeUrgent = pin.priority == 1,
                                contentDescriptionText = groundCd,
                                testTagName = "radar_ground_pin_$index",
                                clickableEnabled = !interactionDisabled,
                                onClick = onSwitchToLowerRoot,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .offset {
                                        IntOffset(
                                            x = (centerXPx - hitboxPx * 0.5f + urgentShake).roundToInt(),
                                            y = 0,
                                        )
                                    },
                            ) { center, radius ->
                                when (pin.iconKind) {
                                    GroundRadarIconKind.BEAST_ATTACK -> drawBeastClawGlyph(center, radius)
                                    GroundRadarIconKind.SQUIRREL_ACTIVE -> drawSquirrelRadarGlyph(center, radius)
                                    GroundRadarIconKind.MEADOW_LOOT -> drawMeadowLootGlyph(center, radius)
                                    GroundRadarIconKind.WILD_ROAMING -> drawPawRadarGlyph(center, radius)
                                }
                            }
                        }
                    }
                }
            }

            TreeCameraView.PANORAMA_OVERVIEW -> Unit
        }
    }
}

@Composable
private fun RadarPillNode(
    bgColor: Color,
    arrowUp: Boolean,
    showHalo: Boolean,
    haloProgress: Float,
    badgeText: String?,
    isBadgeUrgent: Boolean,
    contentDescriptionText: String,
    testTagName: String,
    clickableEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    drawIcon: DrawScope.(center: Offset, radius: Float) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val touchModifier = if (clickableEnabled) {
        Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = Color.White),
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(RADAR_HITBOX_DP)
            .then(touchModifier)
            .semantics { contentDescription = contentDescriptionText }
            .testTag(testTagName),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!size.isSafeCanvasSize()) return@Canvas
            val pillRadius = (RADAR_PILL_DIAMETER_DP.toPx() * 0.5f).coerceAtLeast(1f)
            val center = Offset(
                x = size.width * 0.5f,
                y = if (arrowUp) size.height * 0.54f else size.height * 0.46f,
            )

            // Pulsing warning aura ring (used for L2 Eagle approach & urgent red alerts)
            if (showHalo) {
                val haloRadius = pillRadius + (3f + haloProgress * 4.5f).dp.toPx()
                val haloAlpha = 0.52f * (1f - haloProgress * 0.65f)
                drawCircle(
                    color = bgColor.copy(alpha = haloAlpha),
                    radius = haloRadius,
                    center = center,
                )
                drawCircle(
                    color = Color.White.copy(alpha = haloAlpha * 0.7f),
                    radius = haloRadius,
                    center = center,
                    style = Stroke(width = 1.4.dp.toPx()),
                )
            }

            // Soft drop shadow
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = pillRadius + 0.8.dp.toPx(),
                center = Offset(center.x, center.y + 1.8.dp.toPx()),
            )

            // Directional pointer triangle (▲ up for sky, ▼ down for ground)
            val arrowHalfW = 5.4.dp.toPx()
            val arrowHeight = 5.8.dp.toPx()
            val arrowPath = Path().apply {
                if (arrowUp) {
                    val tipY = (center.y - pillRadius - arrowHeight + 1.4.dp.toPx()).coerceAtLeast(1.dp.toPx())
                    val baseY = center.y - pillRadius + 1.6.dp.toPx()
                    moveTo(center.x, tipY)
                    lineTo(center.x - arrowHalfW, baseY)
                    lineTo(center.x + arrowHalfW, baseY)
                    close()
                } else {
                    val tipY = (center.y + pillRadius + arrowHeight - 1.4.dp.toPx()).coerceAtMost(size.height - 1.dp.toPx())
                    val baseY = center.y + pillRadius - 1.6.dp.toPx()
                    moveTo(center.x, tipY)
                    lineTo(center.x - arrowHalfW, baseY)
                    lineTo(center.x + arrowHalfW, baseY)
                    close()
                }
            }
            drawPath(path = arrowPath, color = Color.White)
            drawPath(
                path = arrowPath,
                color = bgColor,
                style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round),
            )

            // Main tactile glossy pill disc
            drawCircle(
                brush = safeRadialGradient(
                    colors = listOf(
                        bgColor.copy(alpha = 0.96f),
                        bgColor,
                    ),
                    center = Offset(center.x - pillRadius * 0.25f, center.y - pillRadius * 0.3f),
                    radius = safeGradientRadius(pillRadius * 1.35f),
                ),
                radius = pillRadius,
                center = center,
            )
            // Subtle top gloss highlight
            drawOval(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(center.x - pillRadius * 0.56f, center.y - pillRadius * 0.82f),
                size = Size(pillRadius * 1.12f, pillRadius * 0.46f),
            )
            // Crisp bright outer rim
            drawCircle(
                color = Color.White.copy(alpha = 0.92f),
                radius = pillRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            // Center silhouette glyph
            drawIcon(center, pillRadius * 0.62f)
        }

        // Small high-contrast badge ("!" or "+2")
        if (badgeText != null) {
            val badgeBg = if (isBadgeUrgent) Color(0xFFFFD54F) else Color.White
            val badgeInk = if (isBadgeUrgent) Color(0xFF9B1C1C) else Color(0xFF1A202C)
            Surface(
                color = badgeBg,
                shape = CircleShape,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(if (arrowUp) Alignment.BottomEnd else Alignment.TopEnd)
                    .padding(1.dp),
            ) {
                Text(
                    text = badgeText,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = badgeInk,
                    modifier = Modifier.padding(horizontal = 4.5.dp, vertical = 0.5.dp),
                )
            }
        }
    }
}

/**
 * Priority-filters ground events (max 3 pins), clusters nearby pins (< 46.dp),
 * and shifts pins clear of the Transition Spider anchor (< 54.dp exclusion radius)
 * while staying within the horizontal safe band `0.22f..0.82f`.
 */
private fun buildGroundRadarPins(
    ecosystemCreatures: List<EcosystemCreature>,
    wildSquirrel: ActiveSquirrel?,
    droppedTokens: List<DroppedToken>,
    droppedSeeds: List<DroppedSeed>,
    maxWidthDp: Float,
    spiderNormX: Float,
): List<GroundRadarPin> {
    if (maxWidthDp <= 0f) return emptyList()

    val priority1 = mutableListOf<GroundRadarCandidate>()
    val priority2 = mutableListOf<GroundRadarCandidate>()

    // Priority 1 (Red): Ground ecosystem creatures actively attacking / scratching / charging the tree base
    ecosystemCreatures
        .filter { creature ->
            creature.kind.isGroundCreature &&
                creature.behavior != CreatureBehaviorState.FLEEING &&
                creature.behavior != CreatureBehaviorState.COCOONING &&
                (creature.isActivelyDamagingTree ||
                    creature.behavior == CreatureBehaviorState.ATTACKING_TREE ||
                    creature.behavior == CreatureBehaviorState.AGITATED_CHARGE)
        }
        .forEach { beast ->
            priority1 += GroundRadarCandidate(
                id = "atk_${beast.uid}",
                priority = 1,
                normX = beast.normX.coerceIn(GROUND_CLAMP_MIN_X, GROUND_CLAMP_MAX_X),
                iconKind = GroundRadarIconKind.BEAST_ATTACK,
            )
        }

    // Priority 2A (Orange): Wild squirrel seeking, carrying, or scrambling numbers
    if (wildSquirrel != null && wildSquirrel.behavior != SquirrelBehavior.LEAVING) {
        val isActiveWithNumbers = wildSquirrel.carryingNumberValue != null ||
            wildSquirrel.behavior == SquirrelBehavior.SEEKING_NUMBER ||
            wildSquirrel.behavior == SquirrelBehavior.CARRYING_NUMBER_TO_EXIT ||
            wildSquirrel.behavior == SquirrelBehavior.ANGRY_HUNTING ||
            wildSquirrel.isAngry
        if (isActiveWithNumbers) {
            priority2 += GroundRadarCandidate(
                id = "sq_${wildSquirrel.uid}",
                priority = 2,
                normX = wildSquirrel.normX.coerceIn(GROUND_CLAMP_MIN_X, GROUND_CLAMP_MAX_X),
                iconKind = GroundRadarIconKind.SQUIRREL_ACTIVE,
            )
        }
    }

    // Priority 2B (Orange): At most 1 grouped pin when multiple number tokens / seeds lie on the meadow grass
    val totalLoot = droppedTokens.size + droppedSeeds.size
    if (totalLoot >= 2) {
        val sumX = droppedTokens.sumOf { it.normX.toDouble() } + droppedSeeds.sumOf { it.normX.toDouble() }
        val avgNormX = (sumX / totalLoot).toFloat().coerceIn(GROUND_CLAMP_MIN_X, GROUND_CLAMP_MAX_X)
        priority2 += GroundRadarCandidate(
            id = "meadow_loot_group",
            priority = 2,
            normX = avgNormX,
            iconKind = GroundRadarIconKind.MEADOW_LOOT,
            itemCount = 1,
        )
    }

    val candidates = mutableListOf<GroundRadarCandidate>()
    candidates += priority1
    candidates += priority2

    // Priority 3 (Green): Roaming wild ground animals (only when NO Priority 1 & NO Priority 2; excludes resting frogs)
    if (candidates.isEmpty()) {
        ecosystemCreatures
            .filter { creature ->
                creature.kind.isGroundCreature &&
                    creature.kind != EcosystemCreatureKind.WOODPECKER &&
                    creature.kind != EcosystemCreatureKind.EAGLE &&
                    creature.behavior != CreatureBehaviorState.FLEEING &&
                    creature.behavior != CreatureBehaviorState.COCOONING
            }
            .forEach { wild ->
                candidates += GroundRadarCandidate(
                    id = "wild_${wild.uid}",
                    priority = 3,
                    normX = wild.normX.coerceIn(GROUND_CLAMP_MIN_X, GROUND_CLAMP_MAX_X),
                    iconKind = GroundRadarIconKind.WILD_ROAMING,
                )
            }
        if (wildSquirrel != null && wildSquirrel.behavior != SquirrelBehavior.LEAVING) {
            candidates += GroundRadarCandidate(
                id = "wild_sq_${wildSquirrel.uid}",
                priority = 3,
                normX = wildSquirrel.normX.coerceIn(GROUND_CLAMP_MIN_X, GROUND_CLAMP_MAX_X),
                iconKind = GroundRadarIconKind.WILD_ROAMING,
            )
        }
    }

    if (candidates.isEmpty()) return emptyList()

    // Smart clustering: sort by priority (1 -> 2 -> 3), merge pins within < 46.dp horizontally
    val sorted = candidates.sortedWith(compareBy<GroundRadarCandidate> { it.priority }.thenBy { it.normX })
    data class MutableCluster(
        val id: String,
        val priority: Int,
        val iconKind: GroundRadarIconKind,
        var weightedSumDp: Float,
        var count: Int,
    ) {
        val centerDp: Float get() = weightedSumDp / count.coerceAtLeast(1)
    }

    val clusters = mutableListOf<MutableCluster>()
    for (cand in sorted) {
        val candDp = cand.normX * maxWidthDp
        val match = clusters.firstOrNull { abs(it.centerDp - candDp) < GROUND_CLUSTER_THRESHOLD_DP }
        if (match != null) {
            match.weightedSumDp += candDp
            match.count += cand.itemCount
        } else {
            clusters += MutableCluster(
                id = cand.id,
                priority = cand.priority,
                iconKind = cand.iconKind,
                weightedSumDp = candDp,
                count = cand.itemCount,
            )
        }
    }

    val minBoundDp = GROUND_CLAMP_MIN_X * maxWidthDp
    val maxBoundDp = GROUND_CLAMP_MAX_X * maxWidthDp
    val spiderDp = spiderNormX * maxWidthDp

    // Cap to max 3 pins, then resolve Transition Spider exclusion zone (< 54.dp) cleanly within safe horizontal bounds
    val capped = clusters
        .sortedBy { it.priority }
        .take(MAX_GROUND_RADAR_PINS)

    val placed = mutableListOf<GroundRadarPin>()
    for (cluster in capped) {
        var resolvedDp = cluster.centerDp.safeCoerceIn(minBoundDp, maxBoundDp)

        // Dodge Transition Spider (< 54.dp) by sliding left or right while staying inside 0.22..0.82
        if (abs(resolvedDp - spiderDp) < SPIDER_EXCLUSION_RADIUS_DP) {
            val leftCandidate = spiderDp - SPIDER_EXCLUSION_RADIUS_DP
            val rightCandidate = spiderDp + SPIDER_EXCLUSION_RADIUS_DP
            val canGoLeft = leftCandidate >= minBoundDp
            val canGoRight = rightCandidate <= maxBoundDp
            resolvedDp = when {
                canGoLeft && canGoRight -> {
                    val preferLeft = resolvedDp <= spiderDp
                    val primary = if (preferLeft) leftCandidate else rightCandidate
                    val secondary = if (preferLeft) rightCandidate else leftCandidate
                    if (placed.none { abs(it.centerXDp - primary) < GROUND_CLUSTER_THRESHOLD_DP }) {
                        primary
                    } else {
                        secondary
                    }
                }
                canGoLeft -> leftCandidate
                canGoRight -> rightCandidate
                else -> minBoundDp
            }
        }

        // Prevent two nudged pins from stacking directly on top of each other
        for (other in placed) {
            if (abs(resolvedDp - other.centerXDp) < GROUND_CLUSTER_THRESHOLD_DP) {
                val shiftLeft = (other.centerXDp - GROUND_CLUSTER_THRESHOLD_DP).safeCoerceIn(minBoundDp, maxBoundDp)
                val shiftRight = (other.centerXDp + GROUND_CLUSTER_THRESHOLD_DP).safeCoerceIn(minBoundDp, maxBoundDp)
                val leftClear = abs(shiftLeft - spiderDp) >= SPIDER_EXCLUSION_RADIUS_DP &&
                    placed.none { abs(it.centerXDp - shiftLeft) < GROUND_CLUSTER_THRESHOLD_DP * 0.9f }
                val rightClear = abs(shiftRight - spiderDp) >= SPIDER_EXCLUSION_RADIUS_DP &&
                    placed.none { abs(it.centerXDp - shiftRight) < GROUND_CLUSTER_THRESHOLD_DP * 0.9f }
                resolvedDp = when {
                    leftClear -> shiftLeft
                    rightClear -> shiftRight
                    else -> resolvedDp
                }
            }
        }

        placed += GroundRadarPin(
            id = cluster.id,
            priority = cluster.priority,
            centerXDp = resolvedDp.safeCoerceIn(minBoundDp, maxBoundDp),
            iconKind = cluster.iconKind,
            clusterCount = cluster.count,
        )
    }
    return placed
}

// --- Crisp Vector Radar Silhouettes (Canvas) ---

private fun DrawScope.drawEagleRadarGlyph(center: Offset, radius: Float) {
    val wings = Path().apply {
        moveTo(center.x - radius * 1.05f, center.y - radius * 0.12f)
        quadraticTo(
            center.x - radius * 0.55f, center.y - radius * 0.85f,
            center.x, center.y - radius * 0.22f,
        )
        quadraticTo(
            center.x + radius * 0.55f, center.y - radius * 0.85f,
            center.x + radius * 1.05f, center.y - radius * 0.12f,
        )
        quadraticTo(
            center.x + radius * 0.55f, center.y + radius * 0.24f,
            center.x, center.y + radius * 0.12f,
        )
        quadraticTo(
            center.x - radius * 0.55f, center.y + radius * 0.24f,
            center.x - radius * 1.05f, center.y - radius * 0.12f,
        )
        close()
    }
    drawPath(path = wings, color = Color.White)

    // Head & hooked yellow beak
    drawCircle(
        color = Color.White,
        radius = radius * 0.28f,
        center = Offset(center.x, center.y + radius * 0.20f),
    )
    val beak = Path().apply {
        moveTo(center.x - radius * 0.14f, center.y + radius * 0.34f)
        lineTo(center.x + radius * 0.14f, center.y + radius * 0.34f)
        lineTo(center.x, center.y + radius * 0.72f)
        close()
    }
    drawPath(path = beak, color = Color(0xFFFFD54F))
}

private fun DrawScope.drawBeastClawGlyph(center: Offset, radius: Float) {
    // 3 bold diagonal claw slash marks signaling tree attack
    val strokeW = (radius * 0.22f).coerceAtLeast(2.dp.toPx())
    val offsets = listOf(-0.46f, 0f, 0.46f)
    offsets.forEachIndexed { idx, frac ->
        val lenScale = if (idx == 1) 0.72f else 0.56f
        val ox = center.x + radius * frac
        drawLine(
            color = Color.White,
            start = Offset(ox - radius * 0.22f, center.y - radius * lenScale),
            end = Offset(ox + radius * 0.22f, center.y + radius * lenScale),
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSquirrelRadarGlyph(center: Offset, radius: Float) {
    // Fluffy curled tail + body + round head with ear
    val tail = Path().apply {
        moveTo(center.x - radius * 0.10f, center.y + radius * 0.48f)
        cubicTo(
            center.x - radius * 0.98f, center.y + radius * 0.45f,
            center.x - radius * 0.92f, center.y - radius * 0.85f,
            center.x - radius * 0.18f, center.y - radius * 0.56f,
        )
    }
    drawPath(
        path = tail,
        color = Color.White,
        style = Stroke(width = radius * 0.34f, cap = StrokeCap.Round),
    )
    drawOval(
        color = Color.White,
        topLeft = Offset(center.x - radius * 0.22f, center.y - radius * 0.08f),
        size = Size(radius * 0.72f, radius * 0.76f),
    )
    drawCircle(
        color = Color.White,
        radius = radius * 0.34f,
        center = Offset(center.x + radius * 0.26f, center.y - radius * 0.28f),
    )
    // Tiny acorn/number dot held in paws
    drawCircle(
        color = Color(0xFFFFF59D),
        radius = radius * 0.20f,
        center = Offset(center.x + radius * 0.62f, center.y + radius * 0.14f),
    )
}

private fun DrawScope.drawMeadowLootGlyph(center: Offset, radius: Float) {
    // Stacked rounded number cards icon
    val cardW = radius * 1.15f
    val cardH = radius * 1.32f
    drawRoundRect(
        color = Color.White.copy(alpha = 0.65f),
        topLeft = Offset(center.x - cardW * 0.32f, center.y - cardH * 0.58f),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(3.dp.toPx()),
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(center.x - cardW * 0.64f, center.y - cardH * 0.40f),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(3.dp.toPx()),
    )
    // Simple "1" glyph stroke inside the front card
    val frontCx = center.x - cardW * 0.14f
    val frontCy = center.y + cardH * 0.10f
    drawLine(
        color = RadarOrange,
        start = Offset(frontCx, frontCy - radius * 0.34f),
        end = Offset(frontCx, frontCy + radius * 0.34f),
        strokeWidth = (radius * 0.22f).coerceAtLeast(2.dp.toPx()),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawPawRadarGlyph(center: Offset, radius: Float) {
    // Cute animal paw print for peaceful roaming wild animals
    drawOval(
        color = Color.White,
        topLeft = Offset(center.x - radius * 0.46f, center.y - radius * 0.08f),
        size = Size(radius * 0.92f, radius * 0.68f),
    )
    val toeR = radius * 0.20f
    drawCircle(Color.White, toeR, Offset(center.x - radius * 0.46f, center.y - radius * 0.28f))
    drawCircle(Color.White, toeR, Offset(center.x - radius * 0.16f, center.y - radius * 0.50f))
    drawCircle(Color.White, toeR, Offset(center.x + radius * 0.16f, center.y - radius * 0.50f))
    drawCircle(Color.White, toeR, Offset(center.x + radius * 0.46f, center.y - radius * 0.28f))
}
