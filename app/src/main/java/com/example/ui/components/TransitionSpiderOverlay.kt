package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class SpiderPhysicsMode {
    IDLE_SWING,
    FLYING_OUT,
    RETURNING,
    EXITING_VIEW,
    SETTLING_IN_VIEW,
}

private data class SpiderLegSpec(
    val hipX: Float,
    val hipY: Float,
    val ctrlX: Float,
    val ctrlY: Float,
    val tipX: Float,
    val tipY: Float,
    val isUpperPair: Boolean,
)

private data class SpiderStarParticle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val radiusPx: Float,
    val rotationDeg: Float,
    val rotVelDeg: Float,
    val alpha: Float,
    val color: Color,
)

private const val PENDULUM_STIFFNESS = 18f
private const val PENDULUM_DAMPING = 0.72f
private const val LAUNCH_THETA_THRESHOLD = 1.30f
private const val LAUNCH_OMEGA_THRESHOLD = 8.2f
private const val MIN_RESONANCE_COMBO_FOR_LAUNCH = 2
private const val MAX_FLY_OUT_SEC = 1.05f
private const val SILK_RETRACT_SEC = 0.25f

/**
 * Cute 2D cartoon Transition Spider for Lv 8+ Knowledge Tree 2-View navigation (`LOWER_ROOT <-> UPPER_CANOPY`),
 * enhanced in Sprint A3 with resonant pendulum physics, curved elastic silk, fling-out with spiral
 * dizzy eyes & Canvas star sparkles, and a soft-lock-proof spring return.
 *
 * Sign Convention (unified across both views, hanging downward from the high leafy canopy branch):
 * - `thetaRad > 0f` swings the Spider to the RIGHT (`spiderX = anchorX + L * sin(theta)`, `spiderY = pivotY + L * cos(theta)`).
 * - Tap (< 14dp travel) toggles `LOWER_ROOT <-> UPPER_CANOPY`; horizontal Swipe (>= 14dp) drives pendulum resonance.
 */
@Composable
fun TransitionSpiderOverlay(
    treeCameraView: TreeCameraView,
    treeLevel: Int,
    cameraZoom: Float,
    cameraPanY: Float,
    viewportAspectRatio: Float,
    isInteractionDisabled: Boolean,
    onToggleView: () -> Unit,
    modifier: Modifier = Modifier,
    swingAngleDeg: Float = 0f,
    onSwingSound: () -> Unit = {},
    onFlingSound: () -> Unit = {},
    onReturnSound: () -> Unit = {},
) {
    val targetView = if (treeCameraView == TreeCameraView.UPPER_CANOPY) {
        TreeCameraView.UPPER_CANOPY
    } else {
        TreeCameraView.LOWER_ROOT
    }

    val blinkOpenness = remember { Animatable(1f) }
    val climbActivity = remember { Animatable(0f) }

    // Sprint A3 pendulum & flight state machine
    var physicsMode by remember { mutableStateOf(SpiderPhysicsMode.IDLE_SWING) }
    var thetaRad by remember { mutableFloatStateOf(0f) }
    var omega by remember { mutableFloatStateOf(0f) }
    var resonanceCombo by remember { mutableIntStateOf(0) }

    // 2-View Spider-led transition orchestration state
    var isSpiderTransitionActive by remember { mutableStateOf(false) }
    var transitionNonce by remember { mutableIntStateOf(0) }
    var transitionOriginView by remember { mutableStateOf(targetView) }

    // FLYING_OUT kinematics & silk snap-back state
    var flyX by remember { mutableFloatStateOf(0f) }
    var flyY by remember { mutableFloatStateOf(0f) }
    var flyVx by remember { mutableFloatStateOf(0f) }
    var flyVy by remember { mutableFloatStateOf(0f) }
    var flySpinDeg by remember { mutableFloatStateOf(0f) }
    var flySpinVel by remember { mutableFloatStateOf(0f) }
    var flyElapsedSec by remember { mutableFloatStateOf(0f) }
    var silkSnapEndX by remember { mutableFloatStateOf(0f) }
    var silkSnapEndY by remember { mutableFloatStateOf(0f) }
    var silkRetractProgress by remember { mutableFloatStateOf(0f) }
    var starParticles by remember { mutableStateOf<List<SpiderStarParticle>>(emptyList()) }

    // RETURNING drop-in & dizzy shake state
    val returnDropProgress = remember { Animatable(1f) }
    val dizzyShakeProgress = remember { Animatable(1f) }
    var isDizzyEyes by remember { mutableStateOf(false) }

    // Latest callbacks for long-lived pointer/coroutine scopes
    val latestOnToggleView by rememberUpdatedState(onToggleView)
    val latestOnSwingSound by rememberUpdatedState(onSwingSound)
    val latestOnFlingSound by rememberUpdatedState(onFlingSound)
    val latestOnReturnSound by rememberUpdatedState(onReturnSound)

    fun resetPhysicsToRest() {
        physicsMode = SpiderPhysicsMode.IDLE_SWING
        thetaRad = 0f
        omega = 0f
        resonanceCombo = 0
        flyElapsedSec = 0f
        silkRetractProgress = 0f
        starParticles = emptyList()
        isDizzyEyes = false
    }

    // Automatic soft eye blink every ~3.5 seconds
    LaunchedEffect(Unit) {
        while (true) {
            delay(3400L)
            blinkOpenness.animateTo(0.06f, tween(durationMillis = 65, easing = FastOutSlowInEasing))
            blinkOpenness.animateTo(1f, tween(durationMillis = 95, easing = FastOutSlowInEasing))
        }
    }

    // Gentle idle vertical bob (±3dp over ~2.4s), idle leg sway, and lively climbing leg rhythm
    val infiniteTransition = rememberInfiniteTransition(label = "transition_spider_idle")
    val bobPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spider_bob_phase",
    )
    val legPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spider_leg_phase",
    )
    val climbLegPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spider_climb_leg_phase",
    )
    val spiralEyePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 620, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spider_spiral_eye_phase",
    )

    val lockAlpha by animateFloatAsState(
        targetValue = if (isInteractionDisabled) 0.34f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "spider_lock_dim_alpha",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val dp1 = with(density) { 1.dp.toPx() }

        val maxPan = TreeGeometryHelper.maxCameraPanY(treeLevel)
        val lowerScreenY = TreeGeometryHelper.transitionSpiderScreenNormY(
            view = TreeCameraView.LOWER_ROOT,
            screenHeightPx = hPx,
            density = density.density,
        )
        val upperScreenY = TreeGeometryHelper.transitionSpiderScreenNormY(
            view = TreeCameraView.UPPER_CANOPY,
            screenHeightPx = hPx,
            density = density.density,
        )
        val lowerWorldY = TreeGeometryHelper.screenToWorldNormY(lowerScreenY, 0f)
        val upperWorldY = TreeGeometryHelper.screenToWorldNormY(upperScreenY, maxPan)
        val desiredWorldY = if (targetView == TreeCameraView.UPPER_CANOPY) upperWorldY else lowerWorldY

        val spiderWorldYAnim = remember { Animatable(desiredWorldY) }
        var lastAnimatedView by remember { mutableStateOf(targetView) }
        var lastSyncedLevel by remember { mutableIntStateOf(treeLevel) }

        val latestTargetView by rememberUpdatedState(targetView)
        val latestTreeLevel by rememberUpdatedState(treeLevel)
        val latestUpperWorldY by rememberUpdatedState(upperWorldY)
        val latestLowerWorldY by rememberUpdatedState(lowerWorldY)
        val latestMaxPan by rememberUpdatedState(maxPan)

        // Synchronize level changes, external view transitions, and non-animated layout adjustments
        LaunchedEffect(targetView, treeLevel, desiredWorldY) {
            if (lastSyncedLevel != treeLevel) {
                lastSyncedLevel = treeLevel
                lastAnimatedView = targetView
                isSpiderTransitionActive = false
                resetPhysicsToRest()
                returnDropProgress.snapTo(1f)
                dizzyShakeProgress.snapTo(1f)
                spiderWorldYAnim.snapTo(desiredWorldY)
                climbActivity.snapTo(0f)
            } else if (isSpiderTransitionActive) {
                // Spider-led transition coroutine owns spiderWorldYAnim during exit -> pan -> settle
                lastAnimatedView = targetView
            } else if (lastAnimatedView != targetView) {
                lastAnimatedView = targetView
                resetPhysicsToRest()
                returnDropProgress.snapTo(1f)
                dizzyShakeProgress.snapTo(1f)
                // External view change (e.g., Frog Duel forced View 1): pan first, then Spider climbs/rappels to rest
                delay(500L)
                val isClimbingUp = desiredWorldY < spiderWorldYAnim.value
                coroutineScope {
                    launch {
                        climbActivity.animateTo(1f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
                    }
                    launch {
                        if (isClimbingUp) {
                            spiderWorldYAnim.animateTo(
                                targetValue = desiredWorldY,
                                animationSpec = tween(
                                    durationMillis = if (TreeGeometryHelper.hasCloudDriftGap(treeLevel)) 720 else 600,
                                    easing = FastOutSlowInEasing,
                                ),
                            )
                        } else {
                            spiderWorldYAnim.animateTo(
                                targetValue = desiredWorldY,
                                animationSpec = spring(dampingRatio = 0.46f, stiffness = 215f),
                            )
                        }
                    }
                }
                climbActivity.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 260f))
            } else if (abs(spiderWorldYAnim.value - desiredWorldY) > 0.002f && !spiderWorldYAnim.isRunning) {
                spiderWorldYAnim.snapTo(desiredWorldY)
            }
        }

        // Spider-led 2-View transition choreography:
        // - View 1 -> View 2: Spider climbs UP off the top edge -> switches to View 2 -> quickly rappels down near bottom edge if high
        // - View 2 -> View 1: Spider rappels FAST off the bottom edge -> switches to View 1 -> climbs UP near top edge (with visible silk) if low
        LaunchedEffect(transitionNonce) {
            if (transitionNonce <= 0) return@LaunchedEffect
            val fromView = transitionOriginView
            val toView = if (fromView == TreeCameraView.UPPER_CANOPY) {
                TreeCameraView.LOWER_ROOT
            } else {
                TreeCameraView.UPPER_CANOPY
            }
            val startSyncLevel = latestTreeLevel
            isSpiderTransitionActive = true
            try {
                resetPhysicsToRest()
                physicsMode = SpiderPhysicsMode.EXITING_VIEW
                latestOnSwingSound()

                if (fromView == TreeCameraView.LOWER_ROOT) {
                    // 1a. Climb UP steadily off the top of View 1 screen (slightly unhurried so leg climb reads cleanly)
                    val safeH = hPx.coerceAtLeast(1f)
                    val topExitScreenY = minOf(-0.11f, -42f * dp1 / safeH)
                    val topExitWorldY = TreeGeometryHelper.screenToWorldNormY(topExitScreenY, 0f)
                    coroutineScope {
                        launch {
                            climbActivity.animateTo(1f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
                        }
                        launch {
                            spiderWorldYAnim.animateTo(
                                targetValue = topExitWorldY,
                                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                            )
                        }
                    }
                } else {
                    // 2a. Slide/rappel FAST downward off the bottom of View 2 screen with a gentle side-to-side sway
                    val safeH = hPx.coerceAtLeast(1f)
                    val bottomExitScreenY = maxOf(1.11f, (safeH + 42f * dp1) / safeH)
                    val bottomExitWorldY = TreeGeometryHelper.screenToWorldNormY(bottomExitScreenY, latestMaxPan)
                    val exitRopeScale = ((135f * dp1) / (hPx * 0.45f).coerceAtLeast(80f * dp1)).coerceIn(0.65f, 1.10f)
                    omega = -1.05f * exitRopeScale
                    coroutineScope {
                        launch {
                            climbActivity.animateTo(0.85f, tween(durationMillis = 80, easing = FastOutSlowInEasing))
                        }
                        launch {
                            spiderWorldYAnim.animateTo(
                                targetValue = bottomExitWorldY,
                                animationSpec = tween(
                                    durationMillis = 320,
                                    easing = CubicBezierEasing(0.32f, 0.0f, 0.86f, 0.62f),
                                ),
                            )
                        }
                    }
                    // Clear exit sway once off-screen so View 1 ascent begins upright along the silk
                    thetaRad = 0f
                    omega = 0f
                }

                // 1b/2b. Spider has exited the frame -> trigger the actual camera view transition
                climbActivity.animateTo(0f, tween(durationMillis = 100))
                if (latestTreeLevel != startSyncLevel) return@LaunchedEffect
                lastAnimatedView = toView
                latestOnToggleView()

                // Wait for the smooth vertical camera pan to arrive at the destination view
                val panWaitMs = if (TreeGeometryHelper.hasCloudDriftGap(latestTreeLevel)) 1020L else 840L
                delay(panWaitMs)
                if (latestTargetView != toView || latestTreeLevel != startSyncLevel) return@LaunchedEffect

                // 1c/2c. Settle to the resting edge of the new View if too high (View 2) or too low (View 1)
                val settleTargetWorldY = if (toView == TreeCameraView.UPPER_CANOPY) {
                    latestUpperWorldY
                } else {
                    latestLowerWorldY
                }
                val diff = settleTargetWorldY - spiderWorldYAnim.value
                val needsSlideDown = toView == TreeCameraView.UPPER_CANOPY && diff > 0.012f
                val needsClimbUp = toView == TreeCameraView.LOWER_ROOT && diff < -0.012f
                if (needsSlideDown || needsClimbUp || abs(diff) > 0.012f) {
                    physicsMode = SpiderPhysicsMode.SETTLING_IN_VIEW
                    latestOnSwingSound()
                    val distFrac = abs(diff).coerceIn(0.02f, 0.75f)
                    if (diff > 0f) {
                        // Slide down with gravity momentum -> elastic silk tugs back up slightly -> soft bouncy hops + gentle side-to-side sway!
                        val settleRopeScale = ((135f * dp1) / (hPx * 0.45f).coerceAtLeast(80f * dp1)).coerceIn(0.65f, 1.10f)
                        omega = 1.15f * settleRopeScale
                        coroutineScope {
                            launch {
                                climbActivity.animateTo(0.75f, tween(durationMillis = 90, easing = FastOutSlowInEasing))
                                delay(220L)
                                climbActivity.animateTo(0f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
                            }
                            launch {
                                spiderWorldYAnim.animateTo(
                                    targetValue = settleTargetWorldY,
                                    initialVelocity = distFrac * 1.45f,
                                    animationSpec = spring(
                                        dampingRatio = 0.44f,
                                        stiffness = 210f,
                                    ),
                                )
                            }
                        }
                    } else {
                        // Climb UP slowly & steadily to View 1 top edge (leaving a short visible silk thread)
                        val climbUpMs = (420 + (distFrac / 0.45f).coerceIn(0f, 1f) * 280f).roundToInt()
                        coroutineScope {
                            launch {
                                climbActivity.animateTo(1f, tween(durationMillis = 100, easing = FastOutSlowInEasing))
                            }
                            launch {
                                spiderWorldYAnim.animateTo(
                                    targetValue = settleTargetWorldY,
                                    animationSpec = tween(durationMillis = climbUpMs, easing = FastOutSlowInEasing),
                                )
                            }
                        }
                        climbActivity.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 260f))
                    }
                }
            } finally {
                if (latestTreeLevel == startSyncLevel) {
                    isSpiderTransitionActive = false
                    if (physicsMode == SpiderPhysicsMode.EXITING_VIEW ||
                        physicsMode == SpiderPhysicsMode.SETTLING_IN_VIEW
                    ) {
                        physicsMode = SpiderPhysicsMode.IDLE_SWING
                    }
                }
            }
        }

        // Safe reset if level ever falls out of 2-view range or camera goes into PANORAMA_OVERVIEW
        LaunchedEffect(treeLevel, treeCameraView) {
            if (!TreeGeometryHelper.isTwoViewLevel(treeLevel) || treeCameraView == TreeCameraView.PANORAMA_OVERVIEW) {
                isSpiderTransitionActive = false
                resetPhysicsToRest()
                returnDropProgress.snapTo(1f)
                dizzyShakeProgress.snapTo(1f)
            }
        }

        val normX = TreeGeometryHelper.transitionSpiderScreenNormX(
            level = treeLevel,
            viewportWidthOverHeight = viewportAspectRatio,
            cameraZoom = cameraZoom,
        )
        val branchWorldY = TreeGeometryHelper.transitionSpiderBranchWorldNormY(treeLevel)
        val branchScreenYPx = hPx * TreeGeometryHelper.worldToScreenNormY(branchWorldY, cameraPanY)

        val anchorXPx = wPx * normX
        // Keep the physical silk anchor strictly at the upper leafy canopy branch in View 2
        // across BOTH View 1 and View 2 so pendulum swings arc naturally from the canopy above!
        val swingPivotYPx = branchScreenYPx

        val climbFactor = climbActivity.value.coerceIn(0f, 1f)
        val isSwinging = physicsMode == SpiderPhysicsMode.IDLE_SWING && (abs(thetaRad) > 0.008f || abs(omega) > 0.02f)
        val bobAmpPx = 3f * dp1 * (1f - climbFactor) * (if (isSwinging || physicsMode != SpiderPhysicsMode.IDLE_SWING) 0f else 1f)
        val bobPx = sin(bobPhase) * bobAmpPx
        val baseSpiderScreenYPx = hPx * TreeGeometryHelper.worldToScreenNormY(spiderWorldYAnim.value, cameraPanY) + bobPx
        val minSilkDropPx = if (physicsMode == SpiderPhysicsMode.IDLE_SWING) 28f * dp1 else 10f * dp1
        val restingCenterYPx = maxOf(swingPivotYPx + minSilkDropPx, baseSpiderScreenYPx)
        val ropeLengthPx = (restingCenterYPx - swingPivotYPx).coerceAtLeast(minSilkDropPx)

        // Latest layout values for frame physics loop
        val latestAnchorX by rememberUpdatedState(anchorXPx)
        val latestSwingPivotY by rememberUpdatedState(swingPivotYPx)
        val latestRopeLength by rememberUpdatedState(ropeLengthPx)
        val latestWPx by rememberUpdatedState(wPx)
        val latestHPx by rememberUpdatedState(hPx)

        // GUARANTEED SOFT-LOCK-PROOF RETURN SEQUENCE (~2.3s total from fling launch to interactive IDLE_SWING)
        LaunchedEffect(physicsMode) {
            if (physicsMode == SpiderPhysicsMode.RETURNING) {
                isDizzyEyes = true
                thetaRad = 0f
                omega = 0f
                resonanceCombo = 0
                returnDropProgress.snapTo(0f)
                dizzyShakeProgress.snapTo(0f)

                // Short off-screen pause before fresh silk drops back down
                val pauseMs = ((1.25f - flyElapsedSec).coerceIn(0.22f, 0.52f) * 1000f).toLong()
                delay(pauseMs)

                // Spring drop down along fresh silk thread to current View's resting anchor
                returnDropProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.62f, stiffness = 210f),
                )
                latestOnReturnSound()

                // Cute ~0.5s dizzy recovery head/body wiggle before clearing spiral eyes
                dizzyShakeProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                )
                isDizzyEyes = false
                starParticles = emptyList()
                physicsMode = SpiderPhysicsMode.IDLE_SWING
            }
        }

        // Occasional gentle breeze nudge while resting peacefully in IDLE_SWING
        LaunchedEffect(Unit) {
            var gustIdx = 0
            val gustDelaysMs = longArrayOf(4600L, 6800L, 5400L, 7600L, 6100L)
            val gustOmegas = floatArrayOf(0.42f, -0.35f, 0.48f, -0.38f, 0.34f, -0.44f)
            while (true) {
                delay(gustDelaysMs[gustIdx % gustDelaysMs.size])
                if (physicsMode == SpiderPhysicsMode.IDLE_SWING &&
                    !isSpiderTransitionActive &&
                    !isInteractionDisabled &&
                    abs(thetaRad) < 0.025f &&
                    abs(omega) < 0.04f
                ) {
                    val ropeScale = ((135f * dp1) / latestRopeLength.coerceAtLeast(60f * dp1)).coerceIn(0.48f, 1.10f)
                    omega += gustOmegas[gustIdx % gustOmegas.size] * ropeScale
                }
                gustIdx++
            }
        }

        // Clamped 60fps+ physics loop (dt <= 0.033f) running only while pendulum swings or Spider is flying out
        val needsPhysicsLoop = physicsMode == SpiderPhysicsMode.FLYING_OUT ||
            abs(thetaRad) > 0.008f ||
            abs(omega) > 0.02f ||
            starParticles.isNotEmpty()

        LaunchedEffect(needsPhysicsLoop) {
            if (!needsPhysicsLoop) return@LaunchedEffect
            var lastNs = 0L
            while (true) {
                val keepRunning = withFrameNanos { nowNs ->
                    val dt = if (lastNs == 0L) 0.016f else ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.033f)
                    lastNs = nowNs

                    // Step Canvas star sparkles if any remain alive
                    if (starParticles.isNotEmpty()) {
                        val gravityStars = 220f * dp1
                        starParticles = starParticles.mapNotNull { p ->
                            val nextAlpha = p.alpha - dt * 1.15f
                            if (nextAlpha <= 0.02f) {
                                null
                            } else {
                                p.copy(
                                    x = p.x + p.vx * dt,
                                    y = p.y + p.vy * dt,
                                    vy = p.vy + gravityStars * dt,
                                    rotationDeg = p.rotationDeg + p.rotVelDeg * dt,
                                    alpha = nextAlpha,
                                )
                            }
                        }
                    }

                    when (physicsMode) {
                        SpiderPhysicsMode.IDLE_SWING -> {
                            val alpha = -PENDULUM_STIFFNESS * sin(thetaRad) - PENDULUM_DAMPING * omega
                            val nextOmega = omega + alpha * dt
                            val nextTheta = (thetaRad + nextOmega * dt).coerceIn(-1.55f, 1.55f)
                            omega = nextOmega
                            thetaRad = nextTheta

                            // Check resonant launch threshold (requires >= 2 resonance combos to avoid accidental first-swipe fling).
                            // When anchored high above screen in View 1, cap launch angle smoothly near screen top so long threads still fling crisply.
                            val offscreenTopTheta = if (latestSwingPivotY < 0f && latestRopeLength > 1f) {
                                val cosEdge = ((-latestSwingPivotY + 12f * dp1) / latestRopeLength).coerceIn(0.25f, 0.96f)
                                kotlin.math.acos(cosEdge) + 0.08f
                            } else {
                                LAUNCH_THETA_THRESHOLD
                            }
                            val effectiveLaunchTheta = offscreenTopTheta.coerceIn(0.62f, LAUNCH_THETA_THRESHOLD)
                            val tangentialSpeed = latestRopeLength * abs(nextOmega)
                            val launchSpeedThreshold = 920f * dp1
                            if (resonanceCombo >= MIN_RESONANCE_COMBO_FOR_LAUNCH &&
                                (abs(nextTheta) >= effectiveLaunchTheta ||
                                    abs(nextOmega) >= LAUNCH_OMEGA_THRESHOLD ||
                                    tangentialSpeed >= launchSpeedThreshold)
                            ) {
                                val launchX = latestAnchorX + latestRopeLength * sin(nextTheta)
                                val launchY = latestSwingPivotY + latestRopeLength * cos(nextTheta)
                                val rawVx = latestRopeLength * nextOmega * cos(nextTheta)
                                val rawVy = -latestRopeLength * nextOmega * sin(nextTheta)
                                val rawSpeed = hypot(rawVx, rawVy)
                                val minSpeedPx = 640f * dp1
                                val maxSpeedPx = 1150f * dp1
                                val targetSpeed = rawSpeed.coerceIn(minSpeedPx, maxSpeedPx)
                                val dirX = if (rawSpeed > 1f) rawVx / rawSpeed else sign(if (nextOmega != 0f) nextOmega else nextTheta.takeIf { it != 0f } ?: 1f)
                                val dirY = if (rawSpeed > 1f) rawVy / rawSpeed else -0.35f

                                flyX = launchX
                                flyY = launchY
                                flyVx = dirX * targetSpeed
                                flyVy = dirY * targetSpeed - 125f * dp1
                                flySpinDeg = (-nextTheta * 180.0 / PI).toFloat()
                                flySpinVel = (if (nextOmega >= 0f) 1f else -1f) * 640f
                                flyElapsedSec = 0f
                                silkSnapEndX = launchX
                                silkSnapEndY = launchY
                                silkRetractProgress = 0f
                                isDizzyEyes = true

                                // Burst 6 sparkling Canvas stars along the launch arc
                                val starColors = listOf(
                                    Color(0xFFFFE066),
                                    Color(0xFFFFB74D),
                                    Color(0xFFFFFFFF),
                                    Color(0xFFFF80AB),
                                    Color(0xFF80DEEA),
                                    Color(0xFFFFF176),
                                )
                                starParticles = List(6) { idx ->
                                    val spread = -0.75f + idx * 0.30f
                                    val burstSpeed = (160f + (idx % 3) * 75f) * dp1
                                    val pVx = flyVx * 0.34f + cos(spread) * burstSpeed * (if (dirX >= 0f) 1f else -1f)
                                    val pVy = flyVy * 0.34f + sin(spread) * burstSpeed - 70f * dp1
                                    SpiderStarParticle(
                                        x = launchX + (idx - 2.5f) * 4f * dp1,
                                        y = launchY + ((idx % 3) - 1) * 5f * dp1,
                                        vx = pVx,
                                        vy = pVy,
                                        radiusPx = (4.2f + (idx % 3) * 1.4f) * dp1,
                                        rotationDeg = idx * 32f,
                                        rotVelDeg = (if (idx % 2 == 0) 1f else -1f) * (240f + idx * 45f),
                                        alpha = 1f,
                                        color = starColors[idx % starColors.size],
                                    )
                                }

                                physicsMode = SpiderPhysicsMode.FLYING_OUT
                                latestOnFlingSound()
                                true
                            } else if (abs(nextTheta) < 0.008f && abs(nextOmega) < 0.02f) {
                                // Cleanly settle to zero so Step A2 idle bob takes over with zero physics overhead
                                thetaRad = 0f
                                omega = 0f
                                resonanceCombo = 0
                                starParticles.isNotEmpty()
                            } else {
                                true
                            }
                        }

                        SpiderPhysicsMode.FLYING_OUT -> {
                            flyElapsedSec += dt
                            silkRetractProgress = (flyElapsedSec / SILK_RETRACT_SEC).coerceIn(0f, 1f)
                            flyX += flyVx * dt
                            flyY += flyVy * dt
                            flyVy += 520f * dp1 * dt
                            flySpinDeg += flySpinVel * dt

                            val marginPx = 76f * dp1
                            val outOfBounds = flyX < -marginPx ||
                                flyX > latestWPx + marginPx ||
                                flyY < -marginPx ||
                                flyY > latestHPx + marginPx
                            if (outOfBounds || flyElapsedSec >= MAX_FLY_OUT_SEC) {
                                physicsMode = SpiderPhysicsMode.RETURNING
                            }
                            true
                        }

                        SpiderPhysicsMode.RETURNING -> starParticles.isNotEmpty()

                        SpiderPhysicsMode.EXITING_VIEW,
                        SpiderPhysicsMode.SETTLING_IN_VIEW,
                        -> {
                            // Keep gentle side-to-side pendulum sway alive while sliding down the silk thread
                            if (abs(thetaRad) > 0.008f || abs(omega) > 0.02f) {
                                val alpha = -PENDULUM_STIFFNESS * sin(thetaRad) - PENDULUM_DAMPING * omega
                                val nextOmega = omega + alpha * dt
                                val nextTheta = (thetaRad + nextOmega * dt).coerceIn(-0.45f, 0.45f)
                                omega = nextOmega
                                thetaRad = nextTheta
                                true
                            } else {
                                thetaRad = 0f
                                omega = 0f
                                starParticles.isNotEmpty()
                            }
                        }
                    }
                }
                if (!keepRunning) break
            }
        }

        // Compute live Spider coordinates & rotation across all state machine modes
        val externalThetaRad = (-swingAngleDeg * PI / 180.0).toFloat()
        val effectiveThetaRad = thetaRad + externalThetaRad
        val dizzyWiggleDeg = if (physicsMode == SpiderPhysicsMode.RETURNING && returnDropProgress.value > 0.80f && dizzyShakeProgress.value < 0.999f) {
            val t = dizzyShakeProgress.value
            sin(t * 28f) * (1f - t) * 15f
        } else {
            0f
        }

        val currentSpiderX: Float
        val currentSpiderY: Float
        val spiderRotationDeg: Float
        when (physicsMode) {
            SpiderPhysicsMode.IDLE_SWING -> {
                currentSpiderX = anchorXPx + ropeLengthPx * sin(effectiveThetaRad)
                currentSpiderY = swingPivotYPx + ropeLengthPx * cos(effectiveThetaRad)
                spiderRotationDeg = (-effectiveThetaRad * 180.0 / PI).toFloat()
            }
            SpiderPhysicsMode.FLYING_OUT -> {
                currentSpiderX = flyX
                currentSpiderY = flyY
                spiderRotationDeg = flySpinDeg
            }
            SpiderPhysicsMode.RETURNING -> {
                val startDropY = maxOf(swingPivotYPx, -24f * dp1) - 18f * dp1
                val p = returnDropProgress.value
                currentSpiderX = anchorXPx
                currentSpiderY = startDropY + (restingCenterYPx - startDropY) * p
                spiderRotationDeg = dizzyWiggleDeg
            }
            SpiderPhysicsMode.EXITING_VIEW,
            SpiderPhysicsMode.SETTLING_IN_VIEW,
            -> {
                currentSpiderX = anchorXPx + ropeLengthPx * sin(effectiveThetaRad)
                currentSpiderY = swingPivotYPx + ropeLengthPx * cos(effectiveThetaRad)
                spiderRotationDeg = (-effectiveThetaRad * 180.0 / PI).toFloat() + sin(climbLegPhase) * 2.4f * climbFactor
            }
        }

        val combinedAlpha = lockAlpha.coerceIn(0f, 1f)

        // Apply resonant horizontal swipe impulse to pendulum (scaled by rope length to keep swing natural across Lv 8..16)
        fun applyHorizontalSwipeImpulse(swipeDir: Float, impulseStrength: Float) {
            if (physicsMode != SpiderPhysicsMode.IDLE_SWING || isSpiderTransitionActive) return
            val clampedStrength = impulseStrength.coerceIn(0.85f, 1.32f)
            val ropeImpulseScale = ((135f * dp1) / ropeLengthPx.coerceAtLeast(60f * dp1)).coerceIn(0.52f, 1.15f)
            when {
                abs(omega) < 0.4f -> {
                    // Playful starter push from near-rest (not enough to fling on swipe #1)
                    omega += swipeDir * 2.4f * clampedStrength.coerceAtMost(1.18f) * ropeImpulseScale
                    resonanceCombo = 1
                    latestOnSwingSound()
                }
                swipeDir * omega > 0f -> {
                    // Resonant in-phase push! Peak boost through bottom of arc (|theta| < 0.65 rad)
                    val bottomArcBonus = if (abs(thetaRad) < 0.65f) 1.38f else 1.0f
                    val comboBoost = (2.15f + 0.45f * resonanceCombo.coerceAtMost(3)) *
                        bottomArcBonus * clampedStrength * ropeImpulseScale
                    omega += swipeDir * comboBoost
                    resonanceCombo = (resonanceCombo + 1).coerceAtMost(6)
                    latestOnSwingSound()
                }
                else -> {
                    // Opposite-direction swipe brakes current swing momentum naturally
                    omega *= 0.45f
                    resonanceCombo = 0
                }
            }
        }

        // 1. Full-screen touch-through Canvas (unclipped so curved silk, wide pendulum swing, fling-out & stars shine freely)
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (combinedAlpha <= 0.01f) return@Canvas

            val outlineColor = Color(0xFF241731).copy(alpha = combinedAlpha)
            val bodyBase = Color(0xFF4A355A).copy(alpha = combinedAlpha)
            val bodyHighlight = Color(0xFF6E5186).copy(alpha = 0.85f * combinedAlpha)
            val headBase = Color(0xFF533B66).copy(alpha = combinedAlpha)
            val headHighlight = Color(0xFF795A93).copy(alpha = 0.85f * combinedAlpha)
            val cheekColor = Color(0xFFEA8DAD).copy(alpha = 0.56f * combinedAlpha)
            val silkCoreColor = Color(0xFFFFF8EC).copy(alpha = 0.78f * combinedAlpha)
            val silkGlowColor = Color(0xFFFFF8EC).copy(alpha = 0.24f * combinedAlpha)
            val leafBaseColor = Color(0xFF66BB6A).copy(alpha = combinedAlpha)
            val leafHighlightColor = Color(0xFF81C784).copy(alpha = combinedAlpha)
            val leafOutlineColor = Color(0xFF1B5E20).copy(alpha = combinedAlpha)
            val eyeWhiteColor = Color.White.copy(alpha = combinedAlpha)
            val pupilColor = Color(0xFF170E22).copy(alpha = combinedAlpha)

            // Draw sparkling Canvas stars along fling-out arc
            starParticles.forEach { star ->
                drawSparkleStar(
                    center = Offset(star.x, star.y),
                    outerRadius = star.radiusPx,
                    rotationDeg = star.rotationDeg,
                    color = star.color.copy(alpha = (star.alpha * combinedAlpha).coerceIn(0f, 1f)),
                )
            }

            // Draw silk thread (elastic Bezier curve during swing, rapid snap-back on FLYING_OUT, lowering thread on RETURNING)
            val showBranchKnot = branchScreenYPx > -12f && branchScreenYPx < size.height * 0.65f
            when (physicsMode) {
                SpiderPhysicsMode.IDLE_SWING,
                SpiderPhysicsMode.EXITING_VIEW,
                SpiderPhysicsMode.SETTLING_IN_VIEW,
                -> {
                    val attachOffsetPx = 13f * dp1
                    val attachTheta = if (physicsMode == SpiderPhysicsMode.IDLE_SWING) effectiveThetaRad else 0f
                    val attachX = currentSpiderX - attachOffsetPx * sin(attachTheta)
                    val attachY = currentSpiderY - attachOffsetPx * cos(attachTheta)
                    val silkTopY = swingPivotYPx

                    if (attachY > silkTopY + 1f) {
                        // Midpoint lateral inertia bow proportional to angular velocity omega
                        val midX = (anchorXPx + attachX) * 0.5f
                        val midY = (silkTopY + attachY) * 0.5f
                        val dx = attachX - anchorXPx
                        val dy = attachY - silkTopY
                        val len = hypot(dx, dy).coerceAtLeast(1f)
                        val perpX = -dy / len
                        val perpY = dx / len
                        val bowPx = if (physicsMode == SpiderPhysicsMode.IDLE_SWING ||
                            physicsMode == SpiderPhysicsMode.EXITING_VIEW ||
                            physicsMode == SpiderPhysicsMode.SETTLING_IN_VIEW
                        ) {
                            (-omega * 2.5f).coerceIn(-18f, 18f) * dp1
                        } else {
                            0f
                        }
                        val ctrlX = midX + perpX * bowPx
                        val ctrlY = midY + perpY * bowPx

                        val silkPath = Path().apply {
                            moveTo(anchorXPx, silkTopY)
                            quadraticTo(ctrlX, ctrlY, attachX, attachY)
                        }
                        val silkSpan = (attachY - silkTopY).coerceAtLeast(14f * dp1)
                        val solidStop = (22f * dp1 / silkSpan).coerceIn(0.05f, 0.35f)
                        val silkBrush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                solidStop to silkCoreColor,
                                1.00f to silkCoreColor,
                            ),
                            startY = silkTopY,
                            endY = attachY,
                        )
                        val silkGlowBrush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                solidStop to silkGlowColor,
                                1.00f to silkGlowColor,
                            ),
                            startY = silkTopY,
                            endY = attachY,
                        )
                        drawPath(
                            path = silkPath,
                            brush = silkGlowBrush,
                            style = Stroke(width = 3.2f * dp1, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawPath(
                            path = silkPath,
                            brush = silkBrush,
                            style = Stroke(width = 1.55f * dp1, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawCircle(
                            color = silkCoreColor,
                            radius = 2.0f * dp1,
                            center = Offset(attachX, attachY),
                        )
                    }
                }

                SpiderPhysicsMode.FLYING_OUT -> {
                    if (silkRetractProgress < 0.99f) {
                        val rem = 1f - silkRetractProgress
                        val endX = anchorXPx + (silkSnapEndX - anchorXPx) * rem
                        val endY = swingPivotYPx + (silkSnapEndY - swingPivotYPx) * rem
                        val curlWave = sin(silkRetractProgress * 22f) * 8f * dp1 * rem
                        val snapPath = Path().apply {
                            moveTo(anchorXPx, swingPivotYPx)
                            quadraticTo(
                                (anchorXPx + endX) * 0.5f + curlWave,
                                (swingPivotYPx + endY) * 0.5f,
                                endX,
                                endY,
                            )
                        }
                        drawPath(
                            path = snapPath,
                            color = silkCoreColor.copy(alpha = silkCoreColor.alpha * rem),
                            style = Stroke(width = 1.5f * dp1, cap = StrokeCap.Round),
                        )
                    }
                }

                SpiderPhysicsMode.RETURNING -> {
                    if (returnDropProgress.value > 0.02f) {
                        val attachY = currentSpiderY - 13f * dp1
                        val silkTopY = minOf(branchScreenYPx, swingPivotYPx)
                        if (attachY > silkTopY) {
                            drawLine(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, silkGlowColor, silkGlowColor),
                                    startY = silkTopY,
                                    endY = maxOf(silkTopY + 14f * dp1, attachY),
                                ),
                                start = Offset(anchorXPx, silkTopY),
                                end = Offset(anchorXPx, attachY),
                                strokeWidth = 3.2f * dp1,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                brush = Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, silkCoreColor, silkCoreColor),
                                    startY = silkTopY,
                                    endY = maxOf(silkTopY + 14f * dp1, attachY),
                                ),
                                start = Offset(anchorXPx, silkTopY),
                                end = Offset(anchorXPx, attachY),
                                strokeWidth = 1.55f * dp1,
                                cap = StrokeCap.Round,
                            )
                            drawCircle(
                                color = silkCoreColor,
                                radius = 2.0f * dp1,
                                center = Offset(anchorXPx, attachY),
                            )
                        }
                    }
                }
            }

            // Tiny soft silk anchor knot tucked into the leafy canopy branch when visible on screen
            if (showBranchKnot && (physicsMode != SpiderPhysicsMode.FLYING_OUT || silkRetractProgress < 0.99f)) {
                drawCircle(
                    color = Color(0xFF2E7D32).copy(alpha = 0.42f * combinedAlpha),
                    radius = 4.2f * dp1,
                    center = Offset(anchorXPx, branchScreenYPx + 2f * dp1),
                )
                drawCircle(
                    color = silkCoreColor.copy(alpha = 0.72f * combinedAlpha),
                    radius = 2.0f * dp1,
                    center = Offset(anchorXPx, branchScreenYPx + 3f * dp1),
                )
            }

            // Skip drawing Spider character when completely off-screen
            val spiderVisible = currentSpiderX in -84f * dp1..(size.width + 84f * dp1) &&
                currentSpiderY in -84f * dp1..(size.height + 84f * dp1) &&
                (physicsMode != SpiderPhysicsMode.RETURNING || returnDropProgress.value > 0.02f)
            if (!spiderVisible) return@Canvas

            val cx = currentSpiderX
            val cy = currentSpiderY

            rotate(degrees = spiderRotationDeg, pivot = Offset(cx, cy)) {
                // 8 articulated curved legs:
                // - TOP 2 PAIRS (indices 0, 1) reach & point clearly UPWARD toward the silk thread!
                // - BOTTOM 2 PAIRS (indices 2, 3) curve comfortably outward/downward for balance.
                val legSpecs = listOf(
                    SpiderLegSpec(
                        hipX = 7.2f, hipY = -5.5f,
                        ctrlX = 14.5f, ctrlY = -13.5f,
                        tipX = 8.4f, tipY = -19.8f,
                        isUpperPair = true,
                    ),
                    SpiderLegSpec(
                        hipX = 9.4f, hipY = -1.8f,
                        ctrlX = 19.6f, ctrlY = -9.6f,
                        tipX = 14.8f, tipY = -15.6f,
                        isUpperPair = true,
                    ),
                    SpiderLegSpec(
                        hipX = 10.0f, hipY = 2.4f,
                        ctrlX = 19.2f, ctrlY = 1.6f,
                        tipX = 18.2f, tipY = 7.6f,
                        isUpperPair = false,
                    ),
                    SpiderLegSpec(
                        hipX = 8.4f, hipY = 5.6f,
                        ctrlX = 15.6f, ctrlY = 8.4f,
                        tipX = 13.0f, tipY = 13.6f,
                        isUpperPair = false,
                    ),
                )

                val flailFactor = if (physicsMode == SpiderPhysicsMode.FLYING_OUT) 1f else 0f
                val swingLegInertia = (omega * 0.45f).coerceIn(-3.2f, 3.2f) * dp1

                legSpecs.forEachIndexed { idx, leg ->
                    for (side in intArrayOf(-1, 1)) {
                        val s = side.toFloat()
                        val sidePhaseOffset = if (side < 0) 0f else PI.toFloat()
                        val idleWave = sin(legPhase + idx * 0.85f) * 1.6f * dp1 * (1f - climbFactor) * (1f - flailFactor)
                        val climbWaveY = sin(climbLegPhase + idx * 1.25f + sidePhaseOffset) *
                            (if (leg.isUpperPair) 4.4f else 2.8f) * dp1 * climbFactor
                        val flailWave = sin(climbLegPhase * 1.4f + idx * 1.5f + sidePhaseOffset) * 5.2f * dp1 * flailFactor
                        val climbPullX = if (leg.isUpperPair) -2.4f * dp1 * climbFactor else -1.0f * dp1 * climbFactor

                        val startX = cx + s * leg.hipX * dp1
                        val startY = cy + leg.hipY * dp1
                        val ctrlX = cx + s * (leg.ctrlX * dp1 + climbPullX * 0.5f) - swingLegInertia * 0.45f
                        val ctrlY = cy + leg.ctrlY * dp1 + idleWave * 0.5f + climbWaveY * 0.6f + flailWave * 0.6f
                        val endX = cx + s * (leg.tipX * dp1 + climbPullX) - swingLegInertia
                        val endY = cy + leg.tipY * dp1 + idleWave + climbWaveY + flailWave

                        val legPath = Path().apply {
                            moveTo(startX, startY)
                            quadraticTo(ctrlX, ctrlY, endX, endY)
                        }
                        drawPath(
                            path = legPath,
                            color = outlineColor,
                            style = Stroke(width = 4.2f * dp1, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        drawPath(
                            path = legPath,
                            color = bodyBase,
                            style = Stroke(width = 2.3f * dp1, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                }

                // Plump round abdomen (~36dp silhouette with head & sprout leaf)
                val abdomenW = 30.5f * dp1
                val abdomenH = 26.5f * dp1
                val abdomenLeft = cx - abdomenW * 0.5f
                val abdomenTop = cy - abdomenH * 0.44f
                drawOval(color = bodyBase, topLeft = Offset(abdomenLeft, abdomenTop), size = Size(abdomenW, abdomenH))
                drawOval(
                    color = bodyHighlight,
                    topLeft = Offset(cx - 10.5f * dp1, abdomenTop + 2.6f * dp1),
                    size = Size(13.5f * dp1, 8.5f * dp1),
                )
                drawOval(
                    color = outlineColor,
                    topLeft = Offset(abdomenLeft, abdomenTop),
                    size = Size(abdomenW, abdomenH),
                    style = Stroke(width = 2.0f * dp1),
                )

                // Cute smaller front head overlapping upper-center of abdomen
                val headCenterY = cy - 4.2f * dp1
                val headW = 22.5f * dp1
                val headH = 19.0f * dp1
                val headLeft = cx - headW * 0.5f
                val headTop = headCenterY - headH * 0.5f
                drawOval(color = headBase, topLeft = Offset(headLeft, headTop), size = Size(headW, headH))
                drawOval(
                    color = headHighlight,
                    topLeft = Offset(cx - 7.5f * dp1, headTop + 2.0f * dp1),
                    size = Size(10.0f * dp1, 5.5f * dp1),
                )
                drawOval(
                    color = outlineColor,
                    topLeft = Offset(headLeft, headTop),
                    size = Size(headW, headH),
                    style = Stroke(width = 1.9f * dp1),
                )

                // Fresh green sprout leaf perched atop the head
                val stemBaseX = cx + 1.0f * dp1
                val stemBaseY = headTop + 1.2f * dp1
                val leafTipX = cx + 10.2f * dp1
                val leafTipY = headTop - 10.5f * dp1
                val stemPath = Path().apply {
                    moveTo(stemBaseX, stemBaseY)
                    quadraticTo(cx + 1.6f * dp1, headTop - 3.0f * dp1, cx + 3.0f * dp1, headTop - 4.2f * dp1)
                }
                drawPath(path = stemPath, color = leafOutlineColor, style = Stroke(width = 2.0f * dp1, cap = StrokeCap.Round))
                val leafBodyPath = Path().apply {
                    moveTo(cx + 2.6f * dp1, headTop - 3.6f * dp1)
                    cubicTo(cx + 3.2f * dp1, headTop - 11.2f * dp1, cx + 8.5f * dp1, headTop - 12.2f * dp1, leafTipX, leafTipY)
                    cubicTo(cx + 11.0f * dp1, headTop - 5.4f * dp1, cx + 7.2f * dp1, headTop - 2.6f * dp1, cx + 2.6f * dp1, headTop - 3.6f * dp1)
                    close()
                }
                drawPath(path = leafBodyPath, color = leafBaseColor)
                val leafUpperHalfPath = Path().apply {
                    moveTo(cx + 2.8f * dp1, headTop - 3.8f * dp1)
                    cubicTo(cx + 3.4f * dp1, headTop - 10.6f * dp1, cx + 8.3f * dp1, headTop - 11.8f * dp1, leafTipX, leafTipY)
                    lineTo(cx + 2.8f * dp1, headTop - 3.8f * dp1)
                    close()
                }
                drawPath(path = leafUpperHalfPath, color = leafHighlightColor)
                drawPath(path = leafBodyPath, color = leafOutlineColor, style = Stroke(width = 1.4f * dp1, join = StrokeJoin.Round))
                drawLine(
                    color = leafOutlineColor.copy(alpha = 0.65f * combinedAlpha),
                    start = Offset(cx + 3.2f * dp1, headTop - 4.0f * dp1),
                    end = Offset(cx + 8.6f * dp1, headTop - 9.0f * dp1),
                    strokeWidth = 1.0f * dp1,
                    cap = StrokeCap.Round,
                )

                // Rosy cheeks
                drawOval(color = cheekColor, topLeft = Offset(cx - 8.6f * dp1, headCenterY + 1.8f * dp1), size = Size(3.6f * dp1, 2.2f * dp1))
                drawOval(color = cheekColor, topLeft = Offset(cx + 5.0f * dp1, headCenterY + 1.8f * dp1), size = Size(3.6f * dp1, 2.2f * dp1))

                // Eyes: dizzy spinning spirals during FLYING_OUT & recovery shake, or cheerful blinking eyes normally
                val blinkOpen = blinkOpenness.value.coerceIn(0.06f, 1f)
                val eyeOffsetX = 4.5f * dp1
                val eyeCenterY = headCenterY - 0.8f * dp1
                val eyeRadius = (if (isDizzyEyes) 4.3f else 3.8f) * dp1

                for (side in intArrayOf(-1, 1)) {
                    val ex = cx + side * eyeOffsetX
                    if (isDizzyEyes) {
                        drawCircle(color = eyeWhiteColor, radius = eyeRadius, center = Offset(ex, eyeCenterY))
                        drawCircle(
                            color = outlineColor,
                            radius = eyeRadius,
                            center = Offset(ex, eyeCenterY),
                            style = Stroke(width = 1.25f * dp1),
                        )
                        drawDizzySpiral(
                            center = Offset(ex, eyeCenterY),
                            maxRadius = eyeRadius * 0.72f,
                            phaseDeg = spiralEyePhase * side,
                            color = pupilColor,
                            strokeWidth = 1.2f * dp1,
                        )
                    } else if (blinkOpen > 0.25f) {
                        val eyH = eyeRadius * 2f * blinkOpen
                        val eyTop = eyeCenterY - eyH * 0.5f
                        drawOval(color = eyeWhiteColor, topLeft = Offset(ex - eyeRadius, eyTop), size = Size(eyeRadius * 2f, eyH))
                        drawOval(
                            color = outlineColor,
                            topLeft = Offset(ex - eyeRadius, eyTop),
                            size = Size(eyeRadius * 2f, eyH),
                            style = Stroke(width = 1.25f * dp1),
                        )
                        val pupilR = 2.0f * dp1 * blinkOpen.coerceAtLeast(0.55f)
                        val px = ex - side * 0.4f * dp1
                        val py = eyeCenterY + 0.35f * dp1
                        drawCircle(color = pupilColor, radius = pupilR, center = Offset(px, py))
                        drawCircle(color = eyeWhiteColor, radius = 0.85f * dp1, center = Offset(px - 0.7f * dp1, py - 0.8f * dp1))
                    } else {
                        val closedLid = Path().apply {
                            moveTo(ex - eyeRadius * 0.85f, eyeCenterY)
                            quadraticTo(ex, eyeCenterY + 1.8f * dp1, ex + eyeRadius * 0.85f, eyeCenterY)
                        }
                        drawPath(path = closedLid, color = outlineColor, style = Stroke(width = 1.6f * dp1, cap = StrokeCap.Round))
                    }
                }

                // Mouth: tiny surprised "o" while flying/dizzy, friendly smile otherwise
                if (isDizzyEyes) {
                    drawCircle(
                        color = Color(0xFFFCE4EC).copy(alpha = 0.92f * combinedAlpha),
                        radius = 1.8f * dp1,
                        center = Offset(cx, headCenterY + 4.1f * dp1),
                        style = Stroke(width = 1.2f * dp1),
                    )
                } else {
                    val smilePath = Path().apply {
                        moveTo(cx - 2.4f * dp1, headCenterY + 3.4f * dp1)
                        quadraticTo(cx, headCenterY + 5.2f * dp1, cx + 2.4f * dp1, headCenterY + 3.4f * dp1)
                    }
                    drawPath(
                        path = smilePath,
                        color = Color(0xFFFCE4EC).copy(alpha = 0.90f * combinedAlpha),
                        style = Stroke(width = 1.25f * dp1, cap = StrokeCap.Round),
                    )
                }
            }
        }

        // 2. Arc-tracking 64dp x 64dp gesture hitbox following live (currentSpiderX, currentSpiderY).
        // Completely omitted when disabled or while flying/returning/transitioning so touches pass 100% cleanly underneath.
        val spiderOnScreen = currentSpiderX in 8f..(wPx - 8f) && currentSpiderY in 8f..(hPx - 8f)
        if (!isInteractionDisabled &&
            !isSpiderTransitionActive &&
            physicsMode == SpiderPhysicsMode.IDLE_SWING &&
            spiderOnScreen
        ) {
            val hitboxSizePx = with(density) { 64.dp.roundToPx() }
            val hitLeftPx = (currentSpiderX - hitboxSizePx * 0.5f).roundToInt()
            val hitTopPx = (currentSpiderY - hitboxSizePx * 0.5f).roundToInt()
            val swipeThresholdPx = with(density) { 14.dp.toPx() }
            val cdRes = if (targetView == TreeCameraView.UPPER_CANOPY) {
                R.string.cd_camera_view_down
            } else {
                R.string.cd_camera_view_up
            }
            val cdText = stringResource(cdRes)

            val latestApplySwipe by rememberUpdatedState(::applyHorizontalSwipeImpulse)
            val latestStartViewTransition by rememberUpdatedState({
                if (!isSpiderTransitionActive && physicsMode == SpiderPhysicsMode.IDLE_SWING) {
                    transitionOriginView = targetView
                    transitionNonce += 1
                }
            })

            Box(
                modifier = Modifier
                    .offset { IntOffset(hitLeftPx, hitTopPx) }
                    .size(64.dp)
                    .clip(CircleShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = cdText
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val pointerId = down.id
                            var totalTravelPx = 0f
                            var netDxPx = 0f
                            var swipedThisGesture = false
                            var lastTimeMs = down.uptimeMillis
                            var peakHorizontalSpeed = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                val delta = change.positionChange()
                                val dtMs = (change.uptimeMillis - lastTimeMs).coerceAtLeast(1L)
                                lastTimeMs = change.uptimeMillis
                                val stepDist = hypot(delta.x, delta.y)
                                totalTravelPx += stepDist
                                netDxPx += delta.x

                                val instVx = abs(delta.x) / (dtMs / 1000f)
                                if (instVx > peakHorizontalSpeed) {
                                    peakHorizontalSpeed = instVx
                                }

                                // Separate Swipe (>= 14dp horizontal or brisk horizontal flick) cleanly from Tap
                                val isBriskFlick = abs(netDxPx) >= swipeThresholdPx * 0.65f && instVx >= 420f * dp1
                                if (!swipedThisGesture && (abs(netDxPx) >= swipeThresholdPx || isBriskFlick)) {
                                    swipedThisGesture = true
                                    val dir = if (netDxPx >= 0f) 1f else -1f
                                    val speedNorm = (peakHorizontalSpeed / (580f * dp1)).coerceIn(0.88f, 1.32f)
                                    latestApplySwipe(dir, speedNorm)
                                    change.consume()
                                } else if (swipedThisGesture || totalTravelPx >= swipeThresholdPx) {
                                    change.consume()
                                }
                            }

                            // Clean Tap (< 14dp travel and no swipe impulse fired) -> Spider climbs/rappels off-screen then toggles view
                            if (!swipedThisGesture && totalTravelPx < swipeThresholdPx) {
                                latestStartViewTransition()
                            }
                        }
                    }
                    .testTag("transition_spider_button"),
            )
        }
    }
}

private fun DrawScope.drawDizzySpiral(
    center: Offset,
    maxRadius: Float,
    phaseDeg: Float,
    color: Color,
    strokeWidth: Float,
) {
    val path = Path()
    val turns = 1.65f
    val steps = 22
    val phaseRad = (phaseDeg * PI / 180.0).toFloat()
    for (i in 0..steps) {
        val t = i.toFloat() / steps.toFloat()
        val angle = phaseRad + t * turns * (2.0 * PI).toFloat()
        val r = maxRadius * t
        val px = center.x + cos(angle) * r
        val py = center.y + sin(angle) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawSparkleStar(
    center: Offset,
    outerRadius: Float,
    rotationDeg: Float,
    color: Color,
) {
    val innerRadius = outerRadius * 0.42f
    val path = Path()
    val points = 5
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angleRad = ((rotationDeg + i * 36f) * PI / 180.0).toFloat()
        val px = center.x + cos(angleRad) * r
        val py = center.y + sin(angleRad) * r
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
    }
    path.close()
    drawPath(path = path, color = color)
}
