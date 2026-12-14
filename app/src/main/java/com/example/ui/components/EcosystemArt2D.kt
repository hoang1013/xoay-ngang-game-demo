package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import com.example.model.BirdAnimationState
import com.example.model.BirdCanvasController
import com.example.model.BirdJumpAnimPhase
import com.example.model.BirdSpriteAssetsConfig
import com.example.model.CreatureBehaviorState
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.RewardSparrowState
import com.example.model.SparrowPhase
import com.example.model.TreeNest
import com.example.model.TreeNestKind
import com.example.model.WoodpeckerTargetMode
import com.example.model.WorldEntityKey
import com.example.model.spritesheet.EcosystemManifestSpriteResolver
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EcosystemCreatureSprite(
    creature: EcosystemCreature,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    showGroundShadow: Boolean = true,
) {
    if (creature.kind == EcosystemCreatureKind.BEAVER) {
        val beaverReq = EcosystemManifestSpriteResolver.resolveRequest(
            kind = creature.kind,
            behavior = creature.behavior,
            forestExitProgress = creature.forestExitProgress,
            animate = animate,
            isAgitated = creature.isAgitated,
        )
        val beaverTarget = com.example.model.beaver.BeaverAnimationEngine.targetModeForBehavior(
            behavior = creature.behavior,
            animate = animate,
        )
        val legacyBeaverFallback: @Composable () -> Unit = {
            BeaverDuolingoSprite(
                targetMode = beaverTarget,
                animate = animate,
                showGroundShadow = showGroundShadow,
                modifier = modifier,
                fallbackContent = {
                    EcosystemCreatureSpriteVectorFallback(
                        creature = creature,
                        modifier = modifier,
                        animate = animate,
                        showGroundShadow = showGroundShadow,
                    )
                },
            )
        }
        if (beaverReq != null) {
            ManifestAnimalSprite(
                animalId = beaverReq.animalId,
                state = beaverReq.state,
                faceRight = true,
                animate = animate,
                speedMultiplier = beaverReq.speedMultiplier,
                fallbackState = beaverReq.fallbackState,
                modifier = modifier,
                fallbackContent = legacyBeaverFallback,
            )
        } else {
            legacyBeaverFallback()
        }
        return
    }
    if (creature.kind == EcosystemCreatureKind.RHINO) {
        val rhinoReq = EcosystemManifestSpriteResolver.resolveRequest(
            kind = creature.kind,
            behavior = creature.behavior,
            forestExitProgress = creature.forestExitProgress,
            animate = animate,
            isAgitated = creature.isAgitated,
        )
        if (rhinoReq != null) {
            ManifestAnimalSprite(
                animalId = rhinoReq.animalId,
                state = rhinoReq.state,
                faceRight = true,
                animate = animate,
                speedMultiplier = rhinoReq.speedMultiplier,
                fallbackState = rhinoReq.fallbackState,
                modifier = modifier,
                fallbackContent = {
                    EcosystemCreatureSpriteVectorFallback(
                        creature = creature,
                        modifier = modifier,
                        animate = animate,
                        showGroundShadow = showGroundShadow,
                    )
                },
            )
            return
        }
    }
    if (creature.kind == EcosystemCreatureKind.FOREST_ELEPHANT) {
        val elephantReq = EcosystemManifestSpriteResolver.resolveRequest(
            kind = creature.kind,
            behavior = creature.behavior,
            forestExitProgress = creature.forestExitProgress,
            animate = animate,
            isAgitated = creature.isAgitated,
        )
        if (elephantReq != null) {
            ManifestAnimalSprite(
                animalId = elephantReq.animalId,
                state = elephantReq.state,
                faceRight = true,
                animate = animate,
                speedMultiplier = elephantReq.speedMultiplier,
                fallbackState = elephantReq.fallbackState,
                modifier = modifier,
                fallbackContent = {
                    EcosystemCreatureSpriteVectorFallback(
                        creature = creature,
                        modifier = modifier,
                        animate = animate,
                        showGroundShadow = showGroundShadow,
                    )
                },
            )
            return
        }
    }
    if (creature.kind == EcosystemCreatureKind.FOREST_BEAR) {
        val bearTarget = com.example.model.bear.BearAnimationEngine.targetModeForBehavior(
            behavior = creature.behavior,
            animate = animate,
        )
        BearDuolingoSprite(
            targetMode = bearTarget,
            animate = animate,
            showGroundShadow = showGroundShadow,
            modifier = modifier,
            fallbackContent = {
                EcosystemCreatureSpriteVectorFallback(
                    creature = creature,
                    modifier = modifier,
                    animate = animate,
                    showGroundShadow = showGroundShadow,
                )
            },
        )
        return
    }
    if (creature.kind == EcosystemCreatureKind.TIGER_LEOPARD) {
        val tigerTarget = com.example.model.tiger.TigerAnimationEngine.targetModeForBehavior(
            behavior = creature.behavior,
            animate = animate,
        )
        TigerDuolingoSprite(
            targetMode = tigerTarget,
            animate = animate,
            showGroundShadow = showGroundShadow,
            modifier = modifier,
            fallbackContent = {
                EcosystemCreatureSpriteVectorFallback(
                    creature = creature,
                    modifier = modifier,
                    animate = animate,
                    showGroundShadow = showGroundShadow,
                )
            },
        )
        return
    }
    if (creature.kind == EcosystemCreatureKind.EAGLE) {
        EagleDuolingoSprite(
            facingRight = true,
            motion = com.example.model.eagle.EagleFlightMotion.SOARING_PATROL,
            animate = animate,
            modifier = modifier,
            fallbackContent = {
                EcosystemCreatureSpriteVectorFallback(
                    creature = creature,
                    modifier = modifier,
                    animate = animate,
                    showGroundShadow = showGroundShadow,
                )
            },
        )
        return
    }
    if (creature.kind == EcosystemCreatureKind.INCHWORM) {
        EcosystemCaterpillarSprite(
            creature = creature,
            modifier = modifier,
            animate = animate,
            showGroundShadow = showGroundShadow,
            fallbackContent = {
                EcosystemCreatureSpriteVectorFallback(
                    creature = creature,
                    modifier = modifier,
                    animate = animate,
                    showGroundShadow = showGroundShadow,
                )
            },
        )
        return
    }
    EcosystemCreatureSpriteVectorFallback(
        creature = creature,
        modifier = modifier,
        animate = animate,
        showGroundShadow = showGroundShadow,
    )
}

@Composable
private fun EcosystemCreatureSpriteVectorFallback(
    creature: EcosystemCreature,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    showGroundShadow: Boolean = true,
) {
    val phase = if (animate) {
        val infinite = rememberInfiniteTransition(label = "eco_creature_${creature.kind.name}")
        val animatedPhase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (creature.kind) {
                        EcosystemCreatureKind.WOODPECKER -> 340
                        EcosystemCreatureKind.EAGLE -> 440
                        EcosystemCreatureKind.ANT -> 460
                        EcosystemCreatureKind.SNAKE -> 900
                        EcosystemCreatureKind.FOREST_ELEPHANT -> if (creature.isAgitated) 380 else 1350
                        else -> 860
                    },
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "eco_phase",
        )
        animatedPhase
    } else {
        0f
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val isInchwormOnTree = creature.kind == EcosystemCreatureKind.INCHWORM && (
                creature.behavior == CreatureBehaviorState.CLIMBING_TRUNK ||
                    creature.behavior == CreatureBehaviorState.ATTACKING_TREE ||
                    creature.behavior == CreatureBehaviorState.COCOONING
                )
            val isGrounded = creature.kind.isGroundCreature &&
                creature.behavior != CreatureBehaviorState.CLIMBING_TRUNK &&
                !isInchwormOnTree
            val cx = w * 0.5f
            val cy = if (isGrounded) h * 0.68f else h * 0.50f
            val r = size.minDimension * 0.34f
            val outline = Color(0xFF33261E)
            val sw = (r * 0.08f).coerceAtLeast(1.8f)
            val attackAmt = creature.attackPulse.coerceIn(0f, 1f)
            val isAttacking = creature.behavior == CreatureBehaviorState.ATTACKING_TREE ||
                creature.behavior == CreatureBehaviorState.AGITATED_CHARGE

            // Soft ground shadow anchored flush at Bottom-Center for grounded creatures
            if (isGrounded && showGroundShadow) {
                drawOval(
                    color = Color(0x361B3318),
                    topLeft = Offset(cx - r * 0.95f, cy + r * 0.58f),
                    size = Size(r * 1.90f, r * 0.34f),
                )
            }

            when (creature.kind) {
                EcosystemCreatureKind.INCHWORM -> when (creature.behavior) {
                    CreatureBehaviorState.COCOONING -> {
                        drawCaterpillarCocoon(cx, cy, r, phase, creature.stateTimerSec, outline, sw)
                    }
                    CreatureBehaviorState.CLIMBING_TRUNK -> {
                        // Rotate -90 deg so head points straight UP and arched back faces outer screen edge
                        // (left screen edge when climbing left side of trunk, right screen edge on right side)
                        withTransform({
                            scale(
                                scaleX = if (creature.isLeftSideOfTree) 1f else -1f,
                                scaleY = 1f,
                                pivot = Offset(cx, cy),
                            )
                            rotate(degrees = -90f, pivot = Offset(cx, cy))
                        }) {
                            drawInchworm(cx, cy, r, phase, outline, sw)
                        }
                    }
                    else -> drawInchworm(cx, cy, r, phase, outline, sw)
                }
                EcosystemCreatureKind.ANT -> drawMeadowAnt(cx, cy, r, phase, outline, sw)
                EcosystemCreatureKind.SNAIL -> drawMeadowSnail(cx, cy, r, phase, outline, sw)
                EcosystemCreatureKind.WOODPECKER -> drawPeckingWoodpecker(cx, cy, r, phase, isAttacking, attackAmt, outline, sw)
                EcosystemCreatureKind.EAGLE -> drawSwoopingEagle(cx, cy, r, phase, outline, sw)
                EcosystemCreatureKind.WILD_BOAR -> drawWildBoar(cx, cy, r, phase, isAttacking, attackAmt, outline, sw)
                EcosystemCreatureKind.BEAVER -> drawBeaver(cx, cy, r, phase, isAttacking, attackAmt, outline, sw)
                EcosystemCreatureKind.TIGER_LEOPARD -> drawTigerLeopard(cx, cy, r, phase, isAttacking, attackAmt, outline, sw)
                EcosystemCreatureKind.SNAKE -> drawGreenSnake(cx, cy, r, phase, creature.behavior == CreatureBehaviorState.CLIMBING_TRUNK, outline, sw)
                EcosystemCreatureKind.FOREST_BEAR -> drawForestBear(cx, cy, r, phase, isAttacking, attackAmt, outline, sw)
                EcosystemCreatureKind.GIRAFFE -> drawGiraffe(cx, cy, r, phase, isAttacking, attackAmt, outline, sw)
                EcosystemCreatureKind.RHINO -> drawForestRhino(cx, cy, r, phase, isAttacking, attackAmt, outline, sw)
                EcosystemCreatureKind.FOREST_ELEPHANT -> drawForestElephant(cx, cy, r, phase, creature.isAgitated, attackAmt, outline, sw)
            }
        }
    }
}

@Composable
fun TreeNestSprite(
    nest: TreeNest,
    modifier: Modifier = Modifier,
) {
    if (nest.kind == TreeNestKind.BEEHIVE) {
        BeehiveSprite2D(
            level = nest.level,
            modifier = modifier,
        )
        return
    }
    if (com.example.model.insect.InsectSpriteCatalog.nestDrawableResId(nest.kind, nest.level) != null) {
        TreeNestDuolingoSprite(
            nest = nest,
            modifier = modifier,
            fallbackContent = {
                TreeNestSpriteVectorFallback(nest = nest, modifier = modifier)
            },
        )
        return
    }
    TreeNestSpriteVectorFallback(nest = nest, modifier = modifier)
}

@Composable
private fun TreeNestSpriteVectorFallback(
    nest: TreeNest,
    modifier: Modifier = Modifier,
) {

    val infinite = rememberInfiniteTransition(label = "nest_${nest.kind.name}")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "nest_pulse",
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.36f
            val outline = Color(0xFF422814)
            val sw = (r * 0.10f).coerceAtLeast(1.8f)

            when (nest.kind) {
                TreeNestKind.BUTTERFLY_EGGS -> {
                    val glow = 0.25f + 0.20f * sin(pulse)
                    drawCircle(Color(0xFFFFF59D).copy(alpha = glow), r * 1.15f, Offset(cx, cy))
                    // Leaf cushion + 5 glowing cream-yellow butterfly eggs
                    drawOval(Color(0xFF5DBE4B), Offset(cx - r * 0.85f, cy - r * 0.42f), Size(r * 1.7f, r * 0.92f))
                    val spots = listOf(
                        Offset(-0.34f, -0.06f),
                        Offset(0.0f, -0.18f),
                        Offset(0.34f, -0.04f),
                        Offset(-0.16f, 0.20f),
                        Offset(0.20f, 0.20f),
                    )
                    spots.forEach { sp ->
                        val p = Offset(cx + sp.x * r, cy + sp.y * r)
                        drawOval(Color(0xFFFFF8C9), Offset(p.x - r * 0.19f, p.y - r * 0.24f), Size(r * 0.38f, r * 0.48f))
                        drawOval(Color(0xFFD99B26), Offset(p.x - r * 0.19f, p.y - r * 0.24f), Size(r * 0.38f, r * 0.48f), style = Stroke(sw * 0.65f))
                    }
                }

                TreeNestKind.ANT_NEST -> {
                    // Earthy brown ant nest mound clinging to bark + scurrying ant dots
                    drawOval(Color(0xFF6B3E26), Offset(cx - r * 0.88f, cy - r * 0.72f), Size(r * 1.76f, r * 1.44f))
                    drawOval(Color(0xFF8C5332), Offset(cx - r * 0.68f, cy - r * 0.52f), Size(r * 1.24f, r * 0.96f))
                    drawCircle(Color(0xFF2B170C), r * 0.24f, Offset(cx, cy + r * 0.08f))
                    drawOval(outline, Offset(cx - r * 0.88f, cy - r * 0.72f), Size(r * 1.76f, r * 1.44f), style = Stroke(sw))
                    // Tiny animated ants crawling around mound
                    for (i in 0..2) {
                        val a = pulse + i * 2.1f
                        val ax = cx + cos(a) * r * 0.78f
                        val ay = cy + sin(a) * r * 0.56f
                        drawCircle(Color(0xFF3E1C0E), r * 0.12f, Offset(ax, ay))
                    }
                }

                TreeNestKind.BEEHIVE -> Unit
            }
        }
    }
}

@Composable
fun RewardSparrowSprite(
    sparrow: RewardSparrowState,
    modifier: Modifier = Modifier,
    distanceToTargetPx: Float = 999f,
) {
    val context = LocalContext.current
    val hasBirdSheet = BirdAssetCache.hasAsset(context, BirdSpriteAssetsConfig.FLY_ASSET_PATH) ||
        BirdAssetCache.hasAsset(context, BirdSpriteAssetsConfig.JUMP_ASSET_PATH)
    val animState = when (sparrow.phase) {
        SparrowPhase.PERCHED -> if (sparrow.jumpPlayback.phase == BirdJumpAnimPhase.IDLE_STANDING) {
            BirdAnimationState.PERCHED
        } else {
            BirdAnimationState.HOPPING
        }
        SparrowPhase.FLYING_IN -> if (distanceToTargetPx <= BirdCanvasController.DEFAULT_LANDING_THRESHOLD_PX) {
            BirdAnimationState.LANDING
        } else {
            BirdAnimationState.FLYING
        }
        SparrowPhase.SCARED_AWAY, SparrowPhase.LEAVING_HAPPY -> BirdAnimationState.FLYING
    }

    val infinite = rememberInfiniteTransition(label = "reward_sparrow")
    val wing by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (sparrow.phase == SparrowPhase.PERCHED) 950 else 220, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sparrow_wing",
    )

    if (hasBirdSheet) {
        Box(modifier = modifier) {
            BirdSpritesheetSprite(
                animState = animState,
                facingRight = sparrow.facingRight,
                modifier = Modifier.fillMaxSize(),
                jumpPlaybackOverride = if (sparrow.phase == SparrowPhase.PERCHED) sparrow.jumpPlayback else null,
                drawBehindBird = if (sparrow.phase == SparrowPhase.PERCHED && !sparrow.hasDroppedReward) {
                    { dstRect ->
                        val bodyCx = dstRect.left + dstRect.width * 0.50f
                        val bodyCy = dstRect.top + dstRect.height * 0.56f
                        val r = dstRect.width * 0.34f
                        drawCircle(
                            color = Color(0x44FFE066),
                            radius = r * (1.24f + wing * 0.14f),
                            center = Offset(bodyCx, bodyCy),
                        )
                    }
                } else {
                    null
                },
                drawAtBeak = if (!sparrow.hasDroppedReward) {
                    { beakTip, drawWidthPx, facingRight ->
                        val dir = if (facingRight) 1f else -1f
                        val r = (drawWidthPx * 0.082f).coerceAtLeast(3.5f)
                        // Tuck the top of the golden reward seed directly inside the sparrow's beak tip
                        val seedCenter = Offset(
                            beakTip.x + dir * r * 0.32f,
                            beakTip.y + r * 0.52f,
                        )
                        val tiltDeg = if (facingRight) -24f else 24f
                        drawCircle(
                            color = Color(0x55FFF176),
                            radius = r * 1.45f,
                            center = seedCenter,
                        )
                        rotate(degrees = tiltDeg, pivot = seedCenter) {
                            val topLeft = Offset(seedCenter.x - r * 0.72f, seedCenter.y - r * 1.02f)
                            val ovalSize = Size(r * 1.44f, r * 2.04f)
                            drawOval(
                                color = Color(0xFFFFD54F),
                                topLeft = topLeft,
                                size = ovalSize,
                            )
                            drawOval(
                                color = Color(0xFFFFF8E1),
                                topLeft = Offset(seedCenter.x - r * 0.28f, seedCenter.y - r * 0.56f),
                                size = Size(r * 0.42f, r * 0.62f),
                            )
                            drawOval(
                                color = Color(0xFF8C5319),
                                topLeft = topLeft,
                                size = ovalSize,
                                style = Stroke((r * 0.24f).coerceIn(1.5f, 3.2f)),
                            )
                        }
                    }
                } else {
                    null
                },
            )
        }
        return
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val r = size.minDimension * 0.34f

            // Friendly golden aura when perched with a bonus seed ready to drop
            if (sparrow.phase == SparrowPhase.PERCHED && !sparrow.hasDroppedReward) {
                drawCircle(
                    color = Color(0x44FFE066),
                    radius = r * (1.28f + wing * 0.14f),
                    center = Offset(cx, cy),
                )
            }

            // Tail feathers
            val tail = Path().apply {
                moveTo(cx - r * 0.72f, cy + r * 0.02f)
                lineTo(cx - r * 1.25f, cy - r * 0.28f)
                lineTo(cx - r * 1.12f, cy + r * 0.24f)
                close()
            }
            drawPath(tail, Color(0xFF7B4E2D))

            // Plump brown sparrow body + warm cream belly
            drawOval(Color(0xFFA87148), Offset(cx - r * 0.85f, cy - r * 0.58f), Size(r * 1.65f, r * 1.20f))
            drawOval(Color(0xFFFFE8CC), Offset(cx - r * 0.50f, cy - r * 0.06f), Size(r * 0.98f, r * 0.62f))
            // Animated wing
            val wingLift = if (sparrow.phase == SparrowPhase.PERCHED) wing * r * 0.14f else wing * r * 0.62f
            drawOval(Color(0xFF7D4F2E), Offset(cx - r * 0.45f, cy - r * 0.36f - wingLift), Size(r * 0.85f, r * 0.52f))
            // Beak
            val beak = Path().apply {
                moveTo(cx + r * 0.68f, cy - r * 0.22f)
                lineTo(cx + r * 1.15f, cy - r * 0.05f)
                lineTo(cx + r * 0.68f, cy + r * 0.12f)
                close()
            }
            drawPath(beak, Color(0xFFFFB732))
            // Eye
            drawCircle(Color.Black, r * 0.11f, Offset(cx + r * 0.42f, cy - r * 0.22f))
            drawCircle(Color.White, r * 0.04f, Offset(cx + r * 0.45f, cy - r * 0.25f))
            // Golden bonus seed held in beak!
            if (!sparrow.hasDroppedReward) {
                drawOval(Color(0xFFFFD54F), Offset(cx + r * 0.92f, cy - r * 0.04f), Size(r * 0.34f, r * 0.44f))
                drawOval(Color(0xFF8C5319), Offset(cx + r * 0.92f, cy - r * 0.04f), Size(r * 0.34f, r * 0.44f), style = Stroke(2f))
            }
        }
    }
}

private fun DrawScope.drawInchworm(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    val arch = (0.5f + 0.5f * sin(phase)) * r * 0.55f
    val colors = listOf(Color(0xFF7BE04F), Color(0xFF60C83C), Color(0xFF87EC58), Color(0xFF54BA34), Color(0xFF7BE04F))
    for (i in 0..4) {
        val frac = i / 4f
        val x = cx - r * 0.86f + frac * r * 1.72f
        val y = cy + r * 0.28f - sin(frac * PI.toFloat()) * arch
        drawCircle(colors[i], r * 0.29f, Offset(x, y))
        drawCircle(outline, r * 0.29f, Offset(x, y), style = Stroke(sw * 0.7f))
    }
    // Cute head & smiling eye on right end
    val headX = cx + r * 0.86f
    val headY = cy + r * 0.22f
    drawCircle(Color.Black, r * 0.08f, Offset(headX + r * 0.08f, headY - r * 0.06f))
    drawLine(outline, Offset(headX + r * 0.08f, headY - r * 0.25f), Offset(headX + r * 0.22f, headY - r * 0.48f), sw * 0.7f, StrokeCap.Round)
}

private fun DrawScope.drawCaterpillarCocoon(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    cocoonTimerSec: Float,
    outline: Color,
    sw: Float,
) {
    val hatchProgress = (cocoonTimerSec / 20f).coerceIn(0f, 1f)
    val sway = sin(phase) * r * (0.08f + hatchProgress * 0.08f)
    val tipX = cx + sway

    // Soft golden anticipation aura as the butterfly nears hatching
    if (hatchProgress > 0.55f) {
        val glowAlpha = ((hatchProgress - 0.55f) / 0.45f) * (0.30f + 0.16f * sin(phase * 2f))
        drawCircle(
            color = Color(0xFFFFEE88).copy(alpha = glowAlpha.coerceIn(0f, 0.5f)),
            radius = r * 1.15f,
            center = Offset(tipX, cy + r * 0.10f),
        )
    }

    // Silk anchor thread attached to canopy branch
    drawLine(
        color = Color(0xFFF3EBD6),
        start = Offset(cx, cy - r * 1.02f),
        end = Offset(tipX, cy - r * 0.58f),
        strokeWidth = sw * 0.9f,
        cap = StrokeCap.Round,
    )

    // Silky chrysalis shell warming subtly from pale jade-cream toward warm amber-gold
    val bodyColor = lerp(Color(0xFFE7F0C8), Color(0xFFFFE096), hatchProgress)
    val ribColor = lerp(Color(0xFFC5D69A), Color(0xFFE2B45C), hatchProgress)
    drawOval(
        color = bodyColor,
        topLeft = Offset(tipX - r * 0.48f, cy - r * 0.62f),
        size = Size(r * 0.96f, r * 1.38f),
    )
    // Wrapped silk ridges across cocoon
    for (i in -1..1) {
        val ry = cy + r * 0.06f + i * r * 0.26f
        val halfW = r * (0.40f - kotlin.math.abs(i) * 0.07f)
        drawLine(
            color = ribColor,
            start = Offset(tipX - halfW, ry - r * 0.05f),
            end = Offset(tipX + halfW, ry + r * 0.05f),
            strokeWidth = sw * 0.95f,
            cap = StrokeCap.Round,
        )
    }
    // Highlight glint + crisp outline
    drawOval(
        color = Color.White.copy(alpha = 0.48f),
        topLeft = Offset(tipX - r * 0.28f, cy - r * 0.40f),
        size = Size(r * 0.18f, r * 0.44f),
    )
    drawOval(
        color = outline,
        topLeft = Offset(tipX - r * 0.48f, cy - r * 0.62f),
        size = Size(r * 0.96f, r * 1.38f),
        style = Stroke(sw * 0.85f),
    )
}

@Composable
fun TamedGreenWoodpeckerSprite(
    peckPulse: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    if (WoodpeckerAssetCache.hasAssets(context)) {
        val targetMode = if (peckPulse > 0.05f) {
            WoodpeckerTargetMode.KNOCKING
        } else {
            WoodpeckerTargetMode.STOPPED
        }
        WoodpeckerSpritesheetSprite(
            targetMode = targetMode,
            facingRight = true,
            anchorBottomCenter = true,
            guardianAuraPulse = peckPulse,
            showGuardianHalo = true,
            modifier = modifier,
        )
        return
    }

    val infinite = rememberInfiniteTransition(label = "tamed_green_woodpecker")
    val bob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "green_wp_bob",
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.60f
            val r = size.minDimension * 0.34f
            val outline = Color(0xFF1B3B22)
            val sw = (r * 0.08f).coerceAtLeast(1.8f)
            val pulse = peckPulse.coerceIn(0f, 1f)
            val peckAngle = pulse * 32f
            val idleBob = sin(bob) * r * 0.05f

            // Ground shadow
            drawOval(
                color = Color(0x361B3318),
                topLeft = Offset(cx - r * 0.72f, cy + r * 0.66f),
                size = Size(r * 1.44f, r * 0.28f),
            )

            // Protective emerald aura when blocking an ant
            if (pulse > 0.08f) {
                drawCircle(
                    color = Color(0xFF69F0AE).copy(alpha = pulse * 0.34f),
                    radius = r * (1.05f + pulse * 0.22f),
                    center = Offset(cx, cy),
                )
            }

            withTransform({
                rotate(degrees = peckAngle, pivot = Offset(cx, cy + r * 0.40f))
            }) {
                // Sturdy emerald tail feathers bracing downward
                val tail = Path().apply {
                    moveTo(cx - r * 0.38f, cy + r * 0.25f + idleBob)
                    lineTo(cx - r * 0.86f, cy + r * 0.78f + idleBob)
                    lineTo(cx - r * 0.48f, cy + r * 0.82f + idleBob)
                    close()
                }
                drawPath(tail, Color(0xFF1F6E3C))
                drawPath(tail, outline, style = Stroke(sw * 0.85f))

                // Perched feet gripping the root
                drawLine(Color(0xFF795548), Offset(cx - r * 0.14f, cy + r * 0.46f), Offset(cx - r * 0.22f, cy + r * 0.72f), sw * 1.4f, StrokeCap.Round)
                drawLine(Color(0xFF795548), Offset(cx + r * 0.16f, cy + r * 0.46f), Offset(cx + r * 0.24f, cy + r * 0.72f), sw * 1.4f, StrokeCap.Round)

                // Vibrant emerald-green body & leaf-green wing
                drawOval(
                    color = Color(0xFF2ECC71),
                    topLeft = Offset(cx - r * 0.62f, cy - r * 0.64f + idleBob),
                    size = Size(r * 1.24f, r * 1.24f),
                )
                // Soft mint-cream belly
                drawOval(
                    color = Color(0xFFE9FAD6),
                    topLeft = Offset(cx - r * 0.04f, cy - r * 0.18f + idleBob),
                    size = Size(r * 0.60f, r * 0.74f),
                )
                // Darker emerald wing feather
                drawOval(
                    color = Color(0xFF1E8E4B),
                    topLeft = Offset(cx - r * 0.56f, cy - r * 0.24f + idleBob),
                    size = Size(r * 0.72f, r * 0.66f),
                )
                drawOval(
                    color = outline,
                    topLeft = Offset(cx - r * 0.62f, cy - r * 0.64f + idleBob),
                    size = Size(r * 1.24f, r * 1.24f),
                    style = Stroke(sw),
                )

                // Green head + signature bright crimson crown crest
                val headCenter = Offset(cx + r * 0.14f, cy - r * 0.64f + idleBob)
                drawCircle(Color(0xFF34D87B), r * 0.42f, headCenter)
                drawCircle(outline, r * 0.42f, headCenter, style = Stroke(sw))

                // Crimson crest feathers
                val crest = Path().apply {
                    moveTo(headCenter.x - r * 0.36f, headCenter.y - r * 0.18f)
                    quadraticTo(headCenter.x - r * 0.10f, headCenter.y - r * 0.72f, headCenter.x + r * 0.26f, headCenter.y - r * 0.34f)
                    close()
                }
                drawPath(crest, Color(0xFFFF3B30))
                drawPath(crest, outline, style = Stroke(sw * 0.8f))

                // Golden beak aimed forward/downward to pick off ants
                val beak = Path().apply {
                    moveTo(headCenter.x + r * 0.32f, headCenter.y - r * 0.12f)
                    lineTo(headCenter.x + r * 1.06f, headCenter.y + r * 0.10f)
                    lineTo(headCenter.x + r * 0.30f, headCenter.y + r * 0.16f)
                    close()
                }
                drawPath(beak, Color(0xFFFFC107))
                drawPath(beak, outline, style = Stroke(sw * 0.85f))

                // Friendly bright eye
                drawCircle(Color.White, r * 0.16f, Offset(headCenter.x + r * 0.14f, headCenter.y - r * 0.04f))
                drawCircle(Color(0xFF1A1A1A), r * 0.08f, Offset(headCenter.x + r * 0.17f, headCenter.y - r * 0.04f))
                drawCircle(Color.White, r * 0.03f, Offset(headCenter.x + r * 0.19f, headCenter.y - r * 0.07f))
            }
        }
    }
}

private fun DrawScope.drawMeadowAnt(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    val legWiggle = sin(phase * 2f) * r * 0.14f
    // 6 lively legs
    for (i in -1..1) {
        val lx = cx + i * r * 0.38f
        drawLine(outline, Offset(lx, cy + r * 0.14f), Offset(lx - r * 0.14f + legWiggle * i, cy + r * 0.52f), sw * 0.8f, StrokeCap.Round)
    }
    // Abdomen, thorax, head
    drawOval(Color(0xFF6E2E19), Offset(cx - r * 0.96f, cy - r * 0.20f), Size(r * 0.72f, r * 0.54f))
    drawCircle(Color(0xFF8C3D22), r * 0.24f, Offset(cx - r * 0.05f, cy + r * 0.08f))
    drawCircle(Color(0xFF7B331B), r * 0.30f, Offset(cx + r * 0.45f, cy + r * 0.02f))
    drawCircle(Color.White, r * 0.09f, Offset(cx + r * 0.54f, cy - r * 0.05f))
    drawCircle(Color.Black, r * 0.05f, Offset(cx + r * 0.56f, cy - r * 0.05f))
    // Antennae
    drawLine(outline, Offset(cx + r * 0.62f, cy - r * 0.18f), Offset(cx + r * 0.92f, cy - r * 0.48f + legWiggle * 0.4f), sw * 0.7f, StrokeCap.Round)
    drawLine(outline, Offset(cx + r * 0.56f, cy - r * 0.22f), Offset(cx + r * 0.82f, cy - r * 0.55f - legWiggle * 0.4f), sw * 0.7f, StrokeCap.Round)
}

private fun DrawScope.drawMeadowSnail(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    val stretch = sin(phase) * r * 0.08f
    drawOval(Color(0xFFFFD8A6), Offset(cx - r * 0.96f, cy + r * 0.10f), Size(r * 1.92f + stretch, r * 0.56f))
    drawOval(outline, Offset(cx - r * 0.96f, cy + r * 0.10f), Size(r * 1.92f + stretch, r * 0.56f), style = Stroke(sw * 0.75f))
    // Spiral shell
    drawCircle(Color(0xFFE07A3C), r * 0.64f, Offset(cx - r * 0.12f, cy - r * 0.12f))
    drawCircle(Color(0xFFF6B472), r * 0.40f, Offset(cx - r * 0.12f, cy - r * 0.12f), style = Stroke(sw * 1.1f))
    drawCircle(outline, r * 0.64f, Offset(cx - r * 0.12f, cy - r * 0.12f), style = Stroke(sw))
    // Cute eye stalks
    drawLine(Color(0xFFE8B57A), Offset(cx + r * 0.70f, cy + r * 0.18f), Offset(cx + r * 0.88f, cy - r * 0.24f), sw, StrokeCap.Round)
    drawCircle(Color.Black, r * 0.09f, Offset(cx + r * 0.88f, cy - r * 0.26f))
}

private fun DrawScope.drawPeckingWoodpecker(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAttacking: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val peckShift = if (isAttacking) (sin(phase * 2f).coerceAtLeast(0f) * r * 0.30f + attackAmt * r * 0.16f) else 0f
    // Tail bracing against trunk
    drawLine(Color(0xFF282D34), Offset(cx - r * 0.35f, cy + r * 0.45f), Offset(cx - r * 0.55f, cy + r * 1.02f), sw * 2.2f, StrokeCap.Round)
    // Sleek black-and-white body
    drawOval(Color(0xFF2F3640), Offset(cx - r * 0.68f + peckShift * 0.3f, cy - r * 0.72f), Size(r * 1.20f, r * 1.48f))
    drawOval(Color(0xFFF5F6FA), Offset(cx - r * 0.18f + peckShift * 0.3f, cy - r * 0.30f), Size(r * 0.62f, r * 0.92f))
    // Bright crimson crest
    drawCircle(Color(0xFFFF3B30), r * 0.36f, Offset(cx - r * 0.04f + peckShift, cy - r * 0.80f))
    // Sharp golden beak tapping the bark
    val beak = Path().apply {
        moveTo(cx + r * 0.44f + peckShift, cy - r * 0.56f)
        lineTo(cx + r * 1.28f + peckShift, cy - r * 0.42f)
        lineTo(cx + r * 0.44f + peckShift, cy - r * 0.28f)
        close()
    }
    drawPath(beak, Color(0xFFFFCA28))
    drawCircle(Color.White, r * 0.17f, Offset(cx + r * 0.22f + peckShift, cy - r * 0.48f))
    drawCircle(Color.Black, r * 0.08f, Offset(cx + r * 0.25f + peckShift, cy - r * 0.48f))
    // Flying woodchips when pecking!
    if (isAttacking && (attackAmt > 0.2f || sin(phase * 2f) > 0.5f)) {
        drawCircle(Color(0xFFD7A062), r * 0.10f, Offset(cx + r * 1.22f, cy - r * 0.72f))
        drawCircle(Color(0xFFC48A4D), r * 0.08f, Offset(cx + r * 1.32f, cy - r * 0.18f))
    }
}

private fun DrawScope.drawWildBoar(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAttacking: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val nudge = if (isAttacking) sin(phase * 2f) * r * 0.16f + attackAmt * r * 0.14f else sin(phase) * r * 0.06f
    // Chunky brown legs
    drawLine(Color(0xFF4A2E1B), Offset(cx - r * 0.48f, cy + r * 0.32f), Offset(cx - r * 0.52f, cy + r * 0.76f), sw * 2.2f, StrokeCap.Round)
    drawLine(Color(0xFF4A2E1B), Offset(cx + r * 0.36f, cy + r * 0.32f), Offset(cx + r * 0.42f, cy + r * 0.76f), sw * 2.2f, StrokeCap.Round)
    // Round bristly boar body
    drawOval(Color(0xFF7B4B2A), Offset(cx - r * 0.96f + nudge, cy - r * 0.56f), Size(r * 1.88f, r * 1.18f))
    // Darker mane ridge on back
    drawOval(Color(0xFF4E2D18), Offset(cx - r * 0.65f + nudge, cy - r * 0.70f), Size(r * 1.10f, r * 0.32f))
    // Snout
    drawOval(Color(0xFFE09F87), Offset(cx + r * 0.64f + nudge, cy - r * 0.14f), Size(r * 0.48f, r * 0.46f))
    // Curved white tusks scraping tree root!
    val tusk = Path().apply {
        moveTo(cx + r * 0.76f + nudge, cy + r * 0.24f)
        quadraticTo(cx + r * 1.18f + nudge, cy + r * 0.18f, cx + r * 1.12f + nudge, cy - r * 0.24f)
    }
    drawPath(tusk, Color.White, style = Stroke(sw * 1.7f, cap = StrokeCap.Round))
    drawCircle(Color.Black, r * 0.10f, Offset(cx + r * 0.46f + nudge, cy - r * 0.18f))
    drawOval(outline, Offset(cx - r * 0.96f + nudge, cy - r * 0.56f), Size(r * 1.88f, r * 1.18f), style = Stroke(sw))
    if (isAttacking) {
        drawCircle(Color(0xAAD9C2A3), r * 0.14f, Offset(cx + r * 1.24f, cy + r * 0.42f))
    }
}

private fun DrawScope.drawBeaver(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAttacking: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val chomp = if (isAttacking) sin(phase * 3f) * r * 0.10f + attackAmt * r * 0.10f else 0f
    // Flat crisscrossed paddle tail on left
    drawOval(Color(0xFF4E342E), Offset(cx - r * 1.38f, cy + r * 0.12f), Size(r * 0.82f, r * 0.42f))
    // Plump warm brown beaver body
    drawOval(Color(0xFF8D5524), Offset(cx - r * 0.76f, cy - r * 0.54f), Size(r * 1.54f, r * 1.22f))
    drawOval(Color(0xFFC68A52), Offset(cx - r * 0.28f, cy - r * 0.08f), Size(r * 0.88f, r * 0.68f))
    // Cute round ear & eye
    drawCircle(Color(0xFF6D3E18), r * 0.22f, Offset(cx + r * 0.28f, cy - r * 0.56f))
    drawCircle(Color.Black, r * 0.10f, Offset(cx + r * 0.50f, cy - r * 0.22f))
    // Signature white buck teeth gnawing bark!
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(cx + r * 0.72f + chomp, cy + r * 0.06f),
        size = Size(r * 0.24f, r * 0.28f),
        cornerRadius = CornerRadius(4f, 4f),
    )
    drawOval(outline, Offset(cx - r * 0.76f, cy - r * 0.54f), Size(r * 1.54f, r * 1.22f), style = Stroke(sw))
    if (isAttacking) {
        drawCircle(Color(0xFFE0B070), r * 0.10f, Offset(cx + r * 1.15f, cy - r * 0.04f))
        drawCircle(Color(0xFFC68A48), r * 0.08f, Offset(cx + r * 1.20f, cy + r * 0.26f))
    }
}

private fun DrawScope.drawTigerLeopard(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAttacking: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val swipe = if (isAttacking) sin(phase * 2.5f) * r * 0.24f + attackAmt * r * 0.16f else 0f
    // Curled tail
    val tail = Path().apply {
        moveTo(cx - r * 0.82f, cy)
        quadraticTo(cx - r * 1.35f, cy - r * 0.55f, cx - r * 1.05f, cy - r * 0.82f)
    }
    drawPath(tail, Color(0xFFFFA726), style = Stroke(sw * 2.4f, cap = StrokeCap.Round))
    // Golden-orange sleek body + head
    drawOval(Color(0xFFFFA726), Offset(cx - r * 0.90f, cy - r * 0.42f), Size(r * 1.66f, r * 1.04f))
    drawCircle(Color(0xFFFFB74D), r * 0.50f, Offset(cx + r * 0.58f, cy - r * 0.34f))
    // Cute ears
    drawCircle(Color(0xFFFF9800), r * 0.18f, Offset(cx + r * 0.36f, cy - r * 0.76f))
    drawCircle(Color(0xFFFF9800), r * 0.18f, Offset(cx + r * 0.76f, cy - r * 0.76f))
    // Friendly tiger stripes & leopard spots
    drawLine(Color(0xFF4E2A0E), Offset(cx - r * 0.35f, cy - r * 0.38f), Offset(cx - r * 0.28f, cy + r * 0.05f), sw * 1.4f, StrokeCap.Round)
    drawLine(Color(0xFF4E2A0E), Offset(cx - r * 0.05f, cy - r * 0.40f), Offset(cx + r * 0.02f, cy + r * 0.08f), sw * 1.4f, StrokeCap.Round)
    drawCircle(Color(0xFF5D3410), r * 0.10f, Offset(cx - r * 0.58f, cy - r * 0.04f))
    drawCircle(Color.Black, r * 0.09f, Offset(cx + r * 0.72f, cy - r * 0.40f))
    // Raised front paw scratching tree bark!
    drawLine(Color(0xFFFFA726), Offset(cx + r * 0.42f, cy + r * 0.18f), Offset(cx + r * 1.08f, cy - r * 0.18f + swipe), sw * 2.5f, StrokeCap.Round)
    if (isAttacking) {
        // Playful white scratch lines
        drawLine(Color.White, Offset(cx + r * 1.15f, cy - r * 0.36f + swipe), Offset(cx + r * 1.32f, cy - r * 0.06f + swipe), sw, StrokeCap.Round)
    }
    drawOval(outline, Offset(cx - r * 0.90f, cy - r * 0.42f), Size(r * 1.66f, r * 1.04f), style = Stroke(sw))
}

private fun DrawScope.drawGreenSnake(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isClimbing: Boolean,
    outline: Color,
    sw: Float,
) {
    val bodyPath = Path()
    val segs = 10
    if (isClimbing) {
        // Vertical S-curve climbing up the trunk toward the sparrow
        for (i in 0..segs) {
            val frac = i / segs.toFloat()
            val sx = cx + sin(frac * 2.4f * PI.toFloat() + phase) * r * 0.42f
            val sy = cy + r * 0.95f - frac * r * 1.90f
            if (i == 0) bodyPath.moveTo(sx, sy) else bodyPath.lineTo(sx, sy)
        }
    } else {
        // Horizontal slither across grass
        for (i in 0..segs) {
            val frac = i / segs.toFloat()
            val sx = cx - r * 0.98f + frac * r * 1.96f
            val sy = cy + r * 0.15f + sin(frac * 2.2f * PI.toFloat() + phase) * r * 0.26f
            if (i == 0) bodyPath.moveTo(sx, sy) else bodyPath.lineTo(sx, sy)
        }
    }
    drawPath(bodyPath, outline, style = Stroke(r * 0.44f, cap = StrokeCap.Round))
    drawPath(bodyPath, Color(0xFF46B849), style = Stroke(r * 0.34f, cap = StrokeCap.Round))
    drawPath(bodyPath, Color(0xFF9BE869), style = Stroke(r * 0.12f, cap = StrokeCap.Round))

    // Friendly round head with big expressive eyes
    val headX = if (isClimbing) cx + sin(2.4f * PI.toFloat() + phase) * r * 0.42f else cx + r * 0.98f
    val headY = if (isClimbing) cy - r * 0.95f else cy + r * 0.15f + sin(2.2f * PI.toFloat() + phase) * r * 0.26f
    drawCircle(Color(0xFF3DA640), r * 0.30f, Offset(headX, headY))
    drawCircle(Color.White, r * 0.12f, Offset(headX + r * 0.08f, headY - r * 0.06f))
    drawCircle(Color.Black, r * 0.06f, Offset(headX + r * 0.10f, headY - r * 0.06f))
}

private fun DrawScope.drawForestBear(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAttacking: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val shake = if (isAttacking) sin(phase * 2.4f) * r * 0.16f + attackAmt * r * 0.12f else sin(phase) * r * 0.05f
    // Round bear ears
    drawCircle(Color(0xFF6D4226), r * 0.24f, Offset(cx + r * 0.18f + shake, cy - r * 0.95f))
    drawCircle(Color(0xFF6D4226), r * 0.24f, Offset(cx + r * 0.62f + shake, cy - r * 0.95f))
    // Cozy big bear body standing slightly upright to shake tree for honey!
    drawOval(Color(0xFF7B4B2A), Offset(cx - r * 0.85f + shake, cy - r * 0.46f), Size(r * 1.62f, r * 1.24f))
    drawOval(Color(0xFFB88356), Offset(cx - r * 0.35f + shake, cy - r * 0.08f), Size(r * 0.92f, r * 0.72f))
    // Big friendly bear head + tan muzzle
    drawCircle(Color(0xFF7B4B2A), r * 0.50f, Offset(cx + r * 0.42f + shake, cy - r * 0.56f))
    drawOval(Color(0xFFD9A77A), Offset(cx + r * 0.52f + shake, cy - r * 0.52f), Size(r * 0.48f, r * 0.36f))
    drawCircle(Color(0xFF2B190E), r * 0.11f, Offset(cx + r * 0.92f + shake, cy - r * 0.42f))
    drawCircle(Color.Black, r * 0.09f, Offset(cx + r * 0.60f + shake, cy - r * 0.66f))
    // Paws pushing/shaking trunk
    drawLine(Color(0xFF6D4226), Offset(cx + r * 0.42f + shake, cy - r * 0.05f), Offset(cx + r * 1.10f + shake, cy - r * 0.22f), sw * 3.0f, StrokeCap.Round)
    drawOval(outline, Offset(cx - r * 0.85f + shake, cy - r * 0.46f), Size(r * 1.62f, r * 1.24f), style = Stroke(sw))
}

private fun DrawScope.drawGiraffe(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAttacking: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val nibble = if (isAttacking) sin(phase * 2f) * r * 0.12f + attackAmt * r * 0.12f else sin(phase) * r * 0.05f
    val gold = Color(0xFFFFCA4B)
    val spot = Color(0xFFA65B2A)

    // Long slender legs
    drawLine(gold, Offset(cx - r * 0.44f, cy + r * 0.15f), Offset(cx - r * 0.50f, cy + r * 0.88f), sw * 2.0f, StrokeCap.Round)
    drawLine(gold, Offset(cx + r * 0.22f, cy + r * 0.15f), Offset(cx + r * 0.28f, cy + r * 0.88f), sw * 2.0f, StrokeCap.Round)
    // Spotted body
    drawOval(gold, Offset(cx - r * 0.72f, cy - r * 0.22f), Size(r * 1.26f, r * 0.64f))
    drawCircle(spot, r * 0.14f, Offset(cx - r * 0.30f, cy + r * 0.05f))
    drawCircle(spot, r * 0.12f, Offset(cx + r * 0.06f, cy + r * 0.12f))
    // Very tall stretching neck reaching up into high canopy leaves!
    val headX = cx + r * 0.66f + nibble
    val headY = cy - r * 1.28f + nibble * 0.4f
    drawLine(gold, Offset(cx + r * 0.26f, cy - r * 0.10f), Offset(headX - r * 0.08f, headY + r * 0.12f), r * 0.30f, StrokeCap.Round)
    drawCircle(spot, r * 0.09f, Offset(cx + r * 0.42f, cy - r * 0.56f))
    drawCircle(spot, r * 0.09f, Offset(cx + r * 0.52f, cy - r * 0.92f))
    // Ossicones (cute giraffe horns)
    drawLine(spot, Offset(headX - r * 0.12f, headY - r * 0.14f), Offset(headX - r * 0.20f, headY - r * 0.40f), sw, StrokeCap.Round)
    drawCircle(spot, r * 0.08f, Offset(headX - r * 0.20f, headY - r * 0.42f))
    // Head + cheerful eye
    drawOval(gold, Offset(headX - r * 0.22f, headY - r * 0.20f), Size(r * 0.68f, r * 0.38f))
    drawCircle(Color.Black, r * 0.08f, Offset(headX + r * 0.14f, headY - r * 0.04f))
    drawOval(outline, Offset(cx - r * 0.72f, cy - r * 0.22f), Size(r * 1.26f, r * 0.64f), style = Stroke(sw * 0.8f))
}

private fun DrawScope.drawForestRhino(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAttacking: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val stride = sin(phase) * r * if (isAttacking) 0.14f else 0.08f
    val ramOffset = if (isAttacking) attackAmt * r * 0.22f else 0f
    val bodyCol = Color(0xFF8C9AA8)
    val armorCol = Color(0xFFA8B5C2)
    val hornCol = Color(0xFFF5EFE0)

    // Sturdy legs
    drawRoundRect(bodyCol, Offset(cx - r * 0.66f + stride, cy + r * 0.18f), Size(r * 0.30f, r * 0.56f), CornerRadius(6f))
    drawRoundRect(bodyCol, Offset(cx + r * 0.16f - stride, cy + r * 0.18f), Size(r * 0.30f, r * 0.56f), CornerRadius(6f))
    // Plump armored rhino body & head
    drawOval(bodyCol, Offset(cx - r * 0.88f + ramOffset, cy - r * 0.44f), Size(r * 1.48f, r * 0.94f))
    drawOval(armorCol, Offset(cx - r * 0.48f + ramOffset, cy - r * 0.40f), Size(r * 0.78f, r * 0.52f))
    drawOval(bodyCol, Offset(cx + r * 0.26f + ramOffset, cy - r * 0.34f), Size(r * 0.68f, r * 0.54f))
    // Cute ears
    drawOval(bodyCol, Offset(cx + r * 0.30f + ramOffset, cy - r * 0.48f), Size(r * 0.16f, r * 0.24f))
    // Curved front horn + small rear horn
    val frontHorn = Path().apply {
        moveTo(cx + r * 0.74f + ramOffset, cy - r * 0.16f)
        quadraticTo(cx + r * 0.96f + ramOffset, cy - r * 0.34f, cx + r * 0.90f + ramOffset, cy - r * 0.58f)
        quadraticTo(cx + r * 0.76f + ramOffset, cy - r * 0.36f, cx + r * 0.64f + ramOffset, cy - r * 0.18f)
        close()
    }
    drawPath(frontHorn, hornCol)
    drawPath(frontHorn, outline, style = Stroke(sw * 0.7f))
    drawCircle(Color.Black, r * 0.08f, Offset(cx + r * 0.64f + ramOffset, cy - r * 0.14f))
    drawOval(outline, Offset(cx - r * 0.88f + ramOffset, cy - r * 0.44f), Size(r * 1.48f, r * 0.94f), style = Stroke(sw))
}

private fun DrawScope.drawForestElephant(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    isAgitated: Boolean,
    attackAmt: Float,
    outline: Color,
    sw: Float,
) {
    val stride = sin(phase) * r * if (isAgitated) 0.18f else 0.07f
    val ramOffset = if (isAgitated) attackAmt * r * 0.24f else 0f
    val bodyCol = if (isAgitated) Color(0xFF7D8B9B) else Color(0xFF8E9EAE)
    val earCol = if (isAgitated) Color(0xFF6B7888) else Color(0xFF7B8C9C)

    // Warning halo + buzzing bees when agitated by a Beehive!
    if (isAgitated) {
        drawCircle(Color(0x33FF7043), r * 1.25f, Offset(cx + ramOffset, cy - r * 0.08f))
    }

    // Sturdy pillar legs
    drawRoundRect(bodyCol, Offset(cx - r * 0.72f + stride, cy + r * 0.18f), Size(r * 0.36f, r * 0.66f), CornerRadius(8f))
    drawRoundRect(bodyCol, Offset(cx + r * 0.18f - stride, cy + r * 0.18f), Size(r * 0.36f, r * 0.66f), CornerRadius(8f))
    // Big rounded elephant body & head
    drawOval(bodyCol, Offset(cx - r * 0.98f + ramOffset, cy - r * 0.62f), Size(r * 1.66f, r * 1.18f))
    drawCircle(bodyCol, r * 0.56f, Offset(cx + r * 0.54f + ramOffset, cy - r * 0.32f))
    // Big flapping ear
    val earFlap = sin(phase * 1.5f) * r * (if (isAgitated) 0.18f else 0.08f)
    drawOval(earCol, Offset(cx + r * 0.08f + ramOffset - earFlap, cy - r * 0.66f), Size(r * 0.58f, r * 0.78f))
    // Curved trunk (raises high when agitated!)
    val trunk = Path().apply {
        moveTo(cx + r * 0.92f + ramOffset, cy - r * 0.24f)
        if (isAgitated) {
            quadraticTo(cx + r * 1.38f + ramOffset, cy - r * 0.45f, cx + r * 1.24f + ramOffset, cy - r * 0.92f)
        } else {
            quadraticTo(cx + r * 1.32f + ramOffset, cy + r * 0.10f, cx + r * 1.10f + ramOffset, cy + r * 0.46f)
        }
    }
    drawPath(trunk, bodyCol, style = Stroke(r * 0.24f, cap = StrokeCap.Round))
    // Little white tusk + eye
    drawLine(Color(0xFFFFF8E1), Offset(cx + r * 0.84f + ramOffset, cy - r * 0.04f), Offset(cx + r * 1.16f + ramOffset, cy - r * 0.14f), sw * 1.6f, StrokeCap.Round)
    drawCircle(Color.Black, r * 0.09f, Offset(cx + r * 0.74f + ramOffset, cy - r * 0.44f))
    drawOval(outline, Offset(cx - r * 0.98f + ramOffset, cy - r * 0.62f), Size(r * 1.66f, r * 1.18f), style = Stroke(sw))

    // Angry swarming bees buzzing around elephant's head when agitated!
    if (isAgitated) {
        for (i in 0..2) {
            val a = phase * 2f + i * 2.1f
            val bx = cx + r * 0.65f + ramOffset + cos(a) * r * 0.68f
            val by = cy - r * 0.65f + sin(a * 1.4f) * r * 0.35f
            drawCircle(Color(0xFFFFEB3B), r * 0.11f, Offset(bx, by))
            drawCircle(Color(0xFF2B1D0E), r * 0.05f, Offset(bx + r * 0.04f, by))
        }
    }
}

/**
 * Lightweight LOD dot renderer for the 6 individual insects (`ANT`, `CATERPILLAR`, `BEETLE`,
 * `SNAIL`, `BUTTERFLY`, `BEE`) when `cameraZoom <= 0.95f` (Ancient & Giant Great stages).
 * Uses `Canvas.drawCircle` with a crisp thin white border (`3.5dp..6.5dp` diameter) and carries
 * zero touch/pointer modifiers so player taps & drags pass straight through.
 */
@Composable
fun InsectLodDot(
    entityKey: WorldEntityKey,
    dotDiameter: Dp,
    seedPhase: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val needsAnim = entityKey == WorldEntityKey.BUTTERFLY ||
        entityKey == WorldEntityKey.BEE
    val animPhase = if (needsAnim) {
        val infinite = rememberInfiniteTransition(label = "lod_insect_${entityKey.name}")
        val animated by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (entityKey) {
                        WorldEntityKey.BEE -> 260
                        else -> 920
                    },
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "lod_phase",
        )
        animated + seedPhase
    } else {
        seedPhase
    }

    Canvas(modifier = modifier) {
        val dotPx = dotDiameter.toPx().coerceAtLeast(3.5.dp.toPx())
        val radius = dotPx * 0.5f
        val borderWidth = 1.0.dp.toPx()

        val buzzDx = when (entityKey) {
            WorldEntityKey.BEE -> cos(animPhase * 2f) * 1.1.dp.toPx()
            else -> 0f
        }
        val buzzDy = when (entityKey) {
            WorldEntityKey.BEE -> sin(animPhase * 3f) * 0.9.dp.toPx()
            else -> 0f
        }
        val center = Offset(size.width * 0.5f + buzzDx, size.height * 0.5f + buzzDy)

        when (entityKey) {
            WorldEntityKey.ANT -> {
                // Kiến: nâu đen + viền trắng mảnh
                drawCircle(color = Color(0xFF3E2216), radius = radius, center = center)
                drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(borderWidth))
            }

            WorldEntityKey.CATERPILLAR -> {
                // Sâu đo: xanh non + viền trắng mảnh
                drawCircle(color = Color(0xFF7BE04F), radius = radius, center = center)
                drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(borderWidth))
            }

            WorldEntityKey.BEETLE -> {
                // Bọ cánh cứng: đỏ cam + viền trắng mảnh
                drawCircle(color = Color(0xFFFF5722), radius = radius, center = center)
                drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(borderWidth))
            }

            WorldEntityKey.SNAIL -> {
                // Ốc sên: nâu vàng + viền trắng mảnh
                drawCircle(color = Color(0xFFD49A3A), radius = radius, center = center)
                drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(borderWidth))
            }

            WorldEntityKey.BUTTERFLY -> {
                // Bướm: chấm màu pastel bay nhấp nháy + viền trắng mảnh
                val blink = 0.5f + 0.5f * sin(animPhase)
                val pastelA = Color(0xFFFFB5D8) // pastel hồng
                val pastelB = Color(0xFFB5E6FF) // pastel xanh trời
                val pastelFill = lerp(pastelA, pastelB, blink)
                val dotAlpha = 0.64f + 0.36f * blink
                drawCircle(
                    color = pastelFill.copy(alpha = 0.28f * blink),
                    radius = radius * 1.55f,
                    center = center,
                )
                drawCircle(color = pastelFill.copy(alpha = dotAlpha), radius = radius, center = center)
                drawCircle(
                    color = Color.White.copy(alpha = dotAlpha),
                    radius = radius,
                    center = center,
                    style = Stroke(borderWidth),
                )
            }

            WorldEntityKey.BEE -> {
                // Ong: chấm vàng đen vo ve + viền trắng mảnh
                drawCircle(color = Color(0xFFFFD600), radius = radius, center = center)
                // Tiny charcoal stripe/core inside the yellow dot for yellow-black bee identity
                drawCircle(
                    color = Color(0xFF211A10),
                    radius = radius * 0.44f,
                    center = Offset(center.x + radius * 0.16f, center.y),
                )
                drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(borderWidth))
            }

            WorldEntityKey.FIREFLY -> {
                // Tiny crisp daytime core only; the single-pass 1/r^2 warm halo + depth core is batched in NightFireflyAndFlashlightOverlay.
                val coreR = (radius * 0.52f).coerceIn(1.0.dp.toPx(), 1.8.dp.toPx())
                drawCircle(color = Color(0xFFFFFDF2), radius = coreR, center = center)
                drawCircle(
                    color = Color(0xFFFFE866),
                    radius = coreR,
                    center = center,
                    style = Stroke(width = 0.7.dp.toPx()),
                )
            }

            else -> {
                drawCircle(color = Color(0xFF7BE04F), radius = radius, center = center)
                drawCircle(color = Color.White, radius = radius, center = center, style = Stroke(borderWidth))
            }
        }
    }
}

private fun DrawScope.drawSwoopingEagle(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
    paleFactor: Float = 0f,
) {
    val pale = paleFactor.coerceIn(0f, 0.85f)
    // Cool dark atmospheric slate-blue tint preserves high contrast against both bright sky & white clouds
    // while clearly communicating far background depth (unlike light sky-blue which washes out).
    val distantSlate = Color(0xFF334E68)
    val distantHeadTint = Color(0xFFDDEBF5)
    fun haze(c: Color): Color = if (pale > 0.01f) lerp(c, distantSlate, pale * 0.62f) else c
    fun hazeWhite(c: Color): Color = if (pale > 0.01f) lerp(c, distantHeadTint, pale * 0.55f) else c

    val flap = sin(phase) * r * 0.44f
    val glideBob = cos(phase) * r * 0.07f
    val y0 = cy + glideBob

    // Fanned tail feathers
    val tail = Path().apply {
        moveTo(cx - r * 0.55f, y0 + r * 0.02f)
        lineTo(cx - r * 1.18f, y0 - r * 0.24f)
        lineTo(cx - r * 1.12f, y0 + r * 0.28f)
        close()
    }
    // Rear soaring wing
    val backWing = Path().apply {
        moveTo(cx - r * 0.22f, y0 - r * 0.08f)
        quadraticTo(cx - r * 0.48f, y0 - r * 0.96f - flap * 0.7f, cx + r * 0.18f, y0 - r * 0.80f - flap)
        quadraticTo(cx + r * 0.30f, y0 - r * 0.36f, cx + r * 0.18f, y0 - r * 0.05f)
        close()
    }
    // Front broad flapping wing
    val frontWing = Path().apply {
        moveTo(cx - r * 0.18f, y0 + r * 0.02f)
        quadraticTo(cx - r * 0.60f, y0 - r * 0.86f + flap, cx - r * 0.02f, y0 - r * 1.02f + flap)
        quadraticTo(cx + r * 0.36f, y0 - r * 0.48f + flap * 0.5f, cx + r * 0.24f, y0 + r * 0.06f)
        close()
    }

    // Hardware-safe soft-focus depth halo when soaring in the far sky (never relies on GPU RenderEffect blur)
    if (pale > 0.12f) {
        val softStroke = Stroke(width = sw * (2.8f + pale * 2.2f), cap = StrokeCap.Round)
        val softColor = distantSlate.copy(alpha = 0.22f * pale)
        drawPath(backWing, softColor, style = softStroke)
        drawPath(frontWing, softColor, style = softStroke)
        drawPath(tail, softColor, style = softStroke)
    }

    drawPath(tail, hazeWhite(Color(0xFFF5EFE2)))
    drawPath(tail, outline, style = Stroke(sw * 0.85f))

    drawPath(backWing, haze(Color(0xFF6B4226)))
    drawPath(backWing, outline, style = Stroke(sw))

    // Chestnut brown body
    drawOval(
        color = haze(Color(0xFF8B5630)),
        topLeft = Offset(cx - r * 0.62f, y0 - r * 0.28f),
        size = Size(r * 1.24f, r * 0.58f),
    )
    drawOval(
        color = outline,
        topLeft = Offset(cx - r * 0.62f, y0 - r * 0.28f),
        size = Size(r * 1.24f, r * 0.58f),
        style = Stroke(sw),
    )

    drawPath(frontWing, haze(Color(0xFF9E6438)))
    drawPath(frontWing, outline, style = Stroke(sw))

    // Golden tucked talons
    drawLine(haze(Color(0xFFF6B73C)), Offset(cx - r * 0.10f, y0 + r * 0.26f), Offset(cx + r * 0.08f, y0 + r * 0.46f), sw * 1.4f, cap = StrokeCap.Round)
    drawLine(haze(Color(0xFFF6B73C)), Offset(cx + r * 0.08f, y0 + r * 0.26f), Offset(cx + r * 0.24f, y0 + r * 0.44f), sw * 1.4f, cap = StrokeCap.Round)

    // White eagle head
    val headCenter = Offset(cx + r * 0.56f, y0 - r * 0.14f)
    drawCircle(hazeWhite(Color(0xFFFFFDF7)), r * 0.32f, headCenter)
    drawCircle(outline, r * 0.32f, headCenter, style = Stroke(sw))

    // Curved golden beak
    val beak = Path().apply {
        moveTo(headCenter.x + r * 0.22f, headCenter.y - r * 0.08f)
        quadraticTo(headCenter.x + r * 0.56f, headCenter.y - r * 0.04f, headCenter.x + r * 0.48f, headCenter.y + r * 0.20f)
        lineTo(headCenter.x + r * 0.20f, headCenter.y + r * 0.12f)
        close()
    }
    drawPath(beak, haze(Color(0xFFFFC107)))
    drawPath(beak, outline, style = Stroke(sw * 0.85f))

    // Bright watchful eye
    drawCircle(haze(Color(0xFF211A14)), r * 0.085f, Offset(headCenter.x + r * 0.09f, headCenter.y - r * 0.05f))
    drawCircle(Color.White, r * 0.03f, Offset(headCenter.x + r * 0.11f, headCenter.y - r * 0.07f))
}

@Composable
fun EagleArtworkSprite(
    facingRight: Boolean,
    paleFactor: Float = 0f,
    motion: com.example.model.eagle.EagleFlightMotion = com.example.model.eagle.EagleFlightMotion.SOARING_PATROL,
    diveProgress: Float = 0f,
    isAscending: Boolean = false,
    isCarryingPrey: Boolean = false,
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    EagleDuolingoSprite(
        facingRight = facingRight,
        motion = motion,
        diveProgress = diveProgress,
        isAscending = isAscending,
        isCarryingPrey = isCarryingPrey,
        paleFactor = paleFactor,
        animate = animate,
        modifier = modifier,
        fallbackContent = {
            EagleArtworkSpriteVectorFallback(
                facingRight = facingRight,
                paleFactor = paleFactor,
                modifier = modifier,
            )
        },
    )
}

@Composable
private fun EagleArtworkSpriteVectorFallback(
    facingRight: Boolean,
    paleFactor: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "eagle_artwork_flap")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 460, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eagle_flap_phase",
    )
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.54f
        val r = size.minDimension * 0.41f
        val pale = paleFactor.coerceIn(0f, 0.85f)
        val outline = lerp(Color(0xFF2B2118), Color(0xFF28425C), pale * 0.72f)
        val sw = (r * 0.075f).coerceAtLeast(1.8f)
        withTransform({
            if (!facingRight) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(cx, cy))
            }
        }) {
            drawSwoopingEagle(cx, cy, r, phase, outline, sw, paleFactor = pale)
        }
    }
}

