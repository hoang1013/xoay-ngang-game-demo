package com.example.ui.components.stone

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.DepthLane
import com.example.model.DroppedToken
import com.example.model.EntityWorldScaleConfig
import com.example.model.ParentDifficultyMode
import com.example.model.StoneCompletionPhase
import com.example.model.StoneSnailMinigameState
import com.example.model.TreeGeometryHelper
import com.example.model.stone.CameraTransition
import com.example.model.stone.NormalizedPoint
import com.example.ui.components.OutlinedGlyphToken
import com.example.ui.components.isFinitePoint
import com.example.ui.components.isSafeCanvasSize
import com.example.ui.components.safeGradientRadius
import com.example.ui.components.safeRadialGradient
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.CardAccentPalette
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SunYellow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Natural faceted garden stone rendered permanently on the main Knowledge Tree meadow across
 * ALL tree levels (Levels 1–16):
 * - Levels 1–7: clear full size (`1.0f`); breathes softly on `wrongAttempts == 1` and glows/shakes
 *   during [CameraTransition.Phase.ACTIVATING_CUE].
 * - Levels 8–16: smoothly scales down (`0.65f -> 0.50f`) and shifts gently outward in sync with
 *   tree growth, preserving proportional grounding shadow, companion pebbles, and foreground grass.
 * - Two-tap Free Play cue (`isStoneArmed == true` on ALL levels 1–16): warm pulsing golden glow,
 *   playful 1-beat hop bounce, and miniature glowing snail emblem on the rim.
 */
@Composable
fun RestingMeadowGardenStone(
    stoneSnail: StoneSnailMinigameState,
    treeLevel: Int,
    cameraPanY: Float,
    modifier: Modifier = Modifier,
) {
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                }
                lastNs = nowNs
            }
        }
    }

    val targetLayout = remember(treeLevel) { CameraTransition.stoneLayoutForLevel(treeLevel) }
    val animAnchorX by animateFloatAsState(
        targetValue = targetLayout.anchorNorm.x,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "stone_anchor_x",
    )
    val animAnchorY by animateFloatAsState(
        targetValue = targetLayout.anchorNorm.y,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "stone_anchor_y",
    )
    val animScale by animateFloatAsState(
        targetValue = targetLayout.restingScale,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "stone_resting_scale",
    )

    val restingNormY = TreeGeometryHelper.worldToScreenNormY(
        worldNormY = animAnchorY,
        cameraPanY = cameraPanY,
    )
    val restingCenterNorm = Offset(animAnchorX, restingNormY)
    val hintWrongAttempts = if (treeLevel in 1..7) stoneSnail.wrongAttempts else 0
    val armedBounceFrac = (stoneSnail.stoneArmedBounceSec / StoneSnailMinigameState.STONE_ARMED_BOUNCE_SEC)
        .coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag("meadow_garden_stone"),
    ) {
        val pose = CameraTransition.resolvePose(
            state = stoneSnail.camera,
            canvasSize = size,
            restingCenterNorm = restingCenterNorm,
            isTwoDigit = stoneSnail.activeTargetNumber >= 10,
            restingScale = animScale,
            isFreePlay = stoneSnail.isFreePlayMode,
            treeLevel = treeLevel,
        )
        with(StoneAndGrassRenderer) {
            renderRestingMeadowStone(
                cameraPose = pose,
                elapsedSec = elapsedSec,
                wrongAttemptsHint = hintWrongAttempts,
                isArmed = stoneSnail.isStoneArmed,
                armedBounceFrac = armedBounceFrac,
            )
        }
    }
}

/**
 * Seamless active zoom & top-down snail-tracing overlay mounted above the main Knowledge Tree
 * world whenever the stone mini-game transitions into / runs in / exits from top-down view.
 *
 * Supports both modes cleanly:
 * - [com.example.model.StoneTraceMode.GUIDED_REMEDIAL]: minimal prompt pill only (no digit bar, no exit button).
 * - [com.example.model.StoneTraceMode.FREE_PLAY]: compact top-left Back/Exit pill + kid-friendly bottom
 *   0–9 digit picker ribbon + Android BackHandler, never blocking the stone tracing surface.
 */
@Composable
fun ActiveStoneSnailTraceOverlay(
    stoneSnail: StoneSnailMinigameState,
    treeLevel: Int,
    cameraPanY: Float,
    onPointerDown: (NormalizedPoint) -> Unit,
    onPointerMove: (NormalizedPoint) -> Unit,
    onPointerUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                }
                lastNs = nowNs
            }
        }
    }

    val isFreePlay = stoneSnail.isFreePlayMode

    val layout = remember(treeLevel) { CameraTransition.stoneLayoutForLevel(treeLevel) }
    val restingNormY = TreeGeometryHelper.worldToScreenNormY(
        worldNormY = layout.anchorNorm.y,
        cameraPanY = cameraPanY,
    )
    val restingCenterNorm = Offset(layout.anchorNorm.x, restingNormY)

    val latestStoneSnail by rememberUpdatedState(stoneSnail)
    val latestRestingNorm by rememberUpdatedState(restingCenterNorm)
    val latestRestingScale by rememberUpdatedState(layout.restingScale)
    val latestTreeLevel by rememberUpdatedState(treeLevel)
    val latestOnDown by rememberUpdatedState(onPointerDown)
    val latestOnMove by rememberUpdatedState(onPointerMove)
    val latestOnUp by rememberUpdatedState(onPointerUp)

    // Softly fade the carved glow & snail on the stone while the glowing target number detaches into center spotlight
    val traceDetachFadeAlpha = when (stoneSnail.completionPhase) {
        StoneCompletionPhase.NONE, StoneCompletionPhase.STONE_FLASH -> 1f
        StoneCompletionPhase.DETACH_TO_CENTER -> {
            val p = (stoneSnail.completionPhaseElapsedSec / StoneSnailMinigameState.DETACH_TO_CENTER_DURATION_SEC)
                .coerceIn(0f, 1f)
            lerpFloat(1f, 0.22f, easeOutCubic(p))
        }
        StoneCompletionPhase.CENTER_SPEAK_HOLD -> 0.22f
        StoneCompletionPhase.FREE_PLAY_SPOTLIGHT_DISMISS -> {
            val p = (stoneSnail.completionPhaseElapsedSec / StoneSnailMinigameState.FREE_PLAY_DISMISS_DURATION_SEC)
                .coerceIn(0f, 1f)
            lerpFloat(0.22f, 1f, easeOutCubic(p))
        }
        StoneCompletionPhase.ZOOM_OUT_HOLDING_CENTER -> 0.22f * stoneSnail.camera.easedProgress
        StoneCompletionPhase.FLY_TO_MEADOW_TOKEN, StoneCompletionPhase.MERGE_IMPACT -> 0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("stone_snail_active_overlay"),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()

                        val current = latestStoneSnail
                        val canInteract = current.camera.isTopDownReady &&
                            current.isStoneMinigameActive &&
                            !current.isSceneTransitioning &&
                            !current.trace.isCompleted &&
                            current.completionPhase == StoneCompletionPhase.NONE

                        if (!canInteract) {
                            // Strictly swallow touches during zoom/completion/exit transitions
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                            return@awaitEachGesture
                        }

                        val canvasSize = Size(size.width.toFloat(), size.height.toFloat())
                        val downPose = CameraTransition.resolvePose(
                            state = current.camera,
                            canvasSize = canvasSize,
                            restingCenterNorm = latestRestingNorm,
                            isTwoDigit = current.activeTargetNumber >= 10,
                            restingScale = latestRestingScale,
                            isFreePlay = current.isFreePlayMode,
                            treeLevel = latestTreeLevel,
                        )
                        latestOnDown(CameraTransition.screenToStoneNormalized(down.position, downPose))

                        while (true) {
                            val event = awaitPointerEvent()
                            val activeChange = event.changes.firstOrNull { it.pressed }
                            event.changes.forEach { it.consume() }
                            if (activeChange == null) {
                                latestOnUp()
                                break
                            }
                            val live = latestStoneSnail
                            if (live.camera.isTopDownReady &&
                                live.isStoneMinigameActive &&
                                !live.isSceneTransitioning &&
                                live.completionPhase == StoneCompletionPhase.NONE
                            ) {
                                val movePose = CameraTransition.resolvePose(
                                    state = live.camera,
                                    canvasSize = canvasSize,
                                    restingCenterNorm = latestRestingNorm,
                                    isTwoDigit = live.activeTargetNumber >= 10,
                                    restingScale = latestRestingScale,
                                    isFreePlay = live.isFreePlayMode,
                                    treeLevel = latestTreeLevel,
                                )
                                latestOnMove(CameraTransition.screenToStoneNormalized(activeChange.position, movePose))
                            }
                        }
                    }
                }
                .testTag("stone_snail_trace_canvas"),
        ) {
            val pose = CameraTransition.resolvePose(
                state = stoneSnail.camera,
                canvasSize = size,
                restingCenterNorm = restingCenterNorm,
                isTwoDigit = stoneSnail.activeTargetNumber >= 10,
                restingScale = layout.restingScale,
                isFreePlay = isFreePlay,
                treeLevel = treeLevel,
            )
            with(StoneAndGrassRenderer) {
                renderActiveStoneOverlay(
                    cameraPose = pose,
                    traceState = stoneSnail.trace,
                    elapsedSec = elapsedSec,
                    traceDetachFadeAlpha = traceDetachFadeAlpha,
                )
            }
        }
    }
}

/**
 * Interactive top-layer controls mounted exclusively in [com.example.model.StoneTraceMode.FREE_PLAY]
 * above the celebration spotlight:
 * - Zero text buttons: uses a generous left-edge 2-tap hitbox over the Knowledge Tree so tapping
 *   once glows/rustles the tree and tapping twice zooms smoothly back out to the main meadow.
 * - Compact 0–9 digit picker ribbon along the bottom edge so the child can pick any digit anytime.
 */
@Composable
fun StoneFreePlayControlsOverlay(
    stoneSnail: StoneSnailMinigameState,
    treeLevel: Int,
    treeHeightFrac: Float,
    cameraPanY: Float,
    onSelectFreePlayDigit: (Int) -> Unit,
    onTapFreePlayTreeExit: () -> Unit,
    onExitFreePlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val freePlayControlsVisible = stoneSnail.isFreePlayMode &&
        stoneSnail.isStoneMinigameActive &&
        stoneSnail.camera.isTopDownReady

    BackHandler(enabled = freePlayControlsVisible) {
        onExitFreePlay()
    }

    val density = LocalDensity.current
    val layout = remember(treeLevel) { CameraTransition.stoneLayoutForLevel(treeLevel) }
    val restingCenterNorm = Offset(
        x = layout.anchorNorm.x,
        y = TreeGeometryHelper.worldToScreenNormY(layout.anchorNorm.y, cameraPanY),
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // FREE_PLAY ONLY: Symmetric 2-tap exit hitbox dynamically bound to the EXACT post-zoom
        // screen bounds of the single original KnowledgeTreeCanvas (across all Levels 1–16),
        // strictly stopping clear of the stone tracing surface and bottom 0–9 digit ribbon.
        if (freePlayControlsVisible) {
            val topDownCamState = CameraTransition.CameraState(
                phase = CameraTransition.Phase.STONE_TOP_DOWN,
                rawProgress = 1f,
            )
            val canvasSize = Size(wPx, hPx)
            val topDownPose = CameraTransition.resolvePose(
                state = topDownCamState,
                canvasSize = canvasSize,
                restingCenterNorm = restingCenterNorm,
                isTwoDigit = stoneSnail.activeTargetNumber >= 10,
                restingScale = layout.restingScale,
                isFreePlay = true,
                treeLevel = treeLevel,
            )
            val worldCam = CameraTransition.resolveWorldCamera(
                state = topDownCamState,
                canvasSize = canvasSize,
                treeLevel = treeLevel,
                treeHeightFrac = treeHeightFrac,
                cameraPanY = cameraPanY,
                isFreePlay = true,
            )
            val stoneLeftEdge = topDownPose.stoneCenter.x - topDownPose.stoneWidthPx * 0.52f
            val padFromStone = with(density) { 10.dp.toPx() }
            val minHitW = with(density) { 64.dp.toPx() }
            val bottomDockClearance = with(density) { 78.dp.toPx() }

            val treeHalfW = maxOf(worldCam.treeScreenWidthPx * 0.56f, with(density) { 52.dp.toPx() })
            val maxHitRight = (stoneLeftEdge - padFromStone).coerceAtLeast(with(density) { 56.dp.toPx() })
            val hitLeft = (worldCam.treeScreenBasePx.x - treeHalfW).coerceIn(0f, (maxHitRight - minHitW).coerceAtLeast(0f))
            val hitRight = (worldCam.treeScreenBasePx.x + treeHalfW).coerceIn(
                minOf(hitLeft + minHitW, maxHitRight),
                maxHitRight,
            )
            val treeHitW = (hitRight - hitLeft).coerceAtLeast(minOf(minHitW, maxHitRight))

            val maxHitBottom = (hPx - bottomDockClearance).coerceAtLeast(with(density) { 96.dp.toPx() })
            val hitTop = (worldCam.treeScreenTopY - with(density) { 16.dp.toPx() }).coerceIn(0f, hPx * 0.30f)
            val hitBottom = (worldCam.treeScreenBasePx.y + with(density) { 40.dp.toPx() })
                .coerceIn(minOf(hitTop + with(density) { 96.dp.toPx() }, maxHitBottom), maxHitBottom)
            val treeHitH = (hitBottom - hitTop).coerceAtLeast(with(density) { 72.dp.toPx() })
            val treeExitCd = stringResource(R.string.cd_stone_tree_exit)

            Box(
                modifier = Modifier
                    .offset { IntOffset(hitLeft.roundToInt(), hitTop.roundToInt()) }
                    .size(
                        width = with(density) { treeHitW.toDp() },
                        height = with(density) { treeHitH.toDp() },
                    )
                    .semantics { contentDescription = treeExitCd }
                    .testTag("stone_free_play_tree_exit_hitbox")
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { onTapFreePlayTreeExit() },
                        )
                    },
            )
        }

        // FREE_PLAY ONLY: Compact, kid-friendly 0–9 digit picker ribbon anchored cleanly along bottom edge
        AnimatedVisibility(
            visible = freePlayControlsVisible,
            enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 2 },
            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            FreePlayDigitPickerBar(
                selectedDigit = stoneSnail.activeTargetNumber,
                onSelectDigit = onSelectFreePlayDigit,
            )
        }
    }
}

/**
 * Kid-friendly 0–9 digit selector dock displayed exclusively in [com.example.model.StoneTraceMode.FREE_PLAY].
 * Compact bottom ribbon keeps the entire stone drawing area unobstructed while maintaining generous
 * 48dp touch targets for young fingers and auto-scrolling to keep the active digit visible.
 */
@Composable
private fun FreePlayDigitPickerBar(
    selectedDigit: Int,
    onSelectDigit: (Int) -> Unit,
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(selectedDigit) {
        if (scrollState.maxValue > 0) {
            val targetFraction = (selectedDigit.coerceIn(0, 9) / 9f)
            scrollState.animateScrollTo((scrollState.maxValue * targetFraction).roundToInt())
        }
    }
    Surface(
        color = Color(0xFFFFFDF7).copy(alpha = 0.96f),
        shape = RoundedCornerShape(30.dp),
        border = BorderStroke(2.2.dp, Color(0xFFD6B98C)),
        shadowElevation = 8.dp,
        modifier = Modifier.testTag("stone_free_play_digit_bar"),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            for (digit in 0..9) {
                val isSelected = digit == selectedDigit
                val accent = CardAccentPalette[digit % CardAccentPalette.size]
                val digitCd = stringResource(R.string.cd_stone_digit_button, digit)
                Surface(
                    onClick = { onSelectDigit(digit) },
                    color = if (isSelected) SunYellow else Color(0xFFF6F1E4),
                    shape = CircleShape,
                    border = BorderStroke(
                        width = if (isSelected) 2.8.dp else 1.4.dp,
                        color = if (isSelected) HoneyOrange else Color(0xFFD8CCB4),
                    ),
                    shadowElevation = if (isSelected) 4.dp else 0.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = digitCd }
                        .testTag("stone_free_play_digit_$digit"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = digit.toString(),
                            fontFamily = Baloo2FontFamily,
                            fontSize = if (isSelected) 22.sp else 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isSelected) ForestInk else accent,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Post-completion ending sequence overlay rendered seamlessly above both the top-down stone
 * overlay AND the zoomed-out main meadow:
 * - [com.example.model.StoneTraceMode.GUIDED_REMEDIAL]:
 *   1. Detaches luminous game-styled number -> ease-out-back pop to center over dimmed backdrop + reads `"Số X"`.
 *   2. Holds glowing number at center while camera zooms back out to main meadow & backdrop clears.
 *   3. Flies via Quadratic Bezier curve + sparkle trail into exact live meadow token -> expanding ring & burst.
 * - [com.example.model.StoneTraceMode.FREE_PLAY]:
 *   1. Detaches luminous game-styled number -> ease-out-back pop to center over dimmed backdrop + reads `"Số X"`.
 *   2. After ~1.2s celebration, softly dismisses spotlight (`FREE_PLAY_SPOTLIGHT_DISMISS`) directly back onto
 *      the top-down stone (NO zoom-out, NO meadow flight) so the child can keep choosing 0–9 digits!
 */
@Composable
fun StoneCompletionSpotlightAndFlightOverlay(
    stoneSnail: StoneSnailMinigameState,
    targetToken: DroppedToken?,
    parentMode: ParentDifficultyMode,
    treeLevel: Int,
    cameraPanY: Float,
    modifier: Modifier = Modifier,
) {
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    elapsedSec += dt
                }
                lastNs = nowNs
            }
        }
    }

    val density = LocalDensity.current
    val phase = stoneSnail.completionPhase
    val phaseElapsed = stoneSnail.completionPhaseElapsedSec
    val isFreePlay = stoneSnail.isFreePlayMode

    val tokenText = if (isFreePlay) {
        "${stoneSnail.activeTargetNumber}"
    } else {
        targetToken?.displayLabel ?: "${stoneSnail.activeTargetNumber}"
    }
    val isExprCard = tokenText.length >= 3
    val tokenScaleMult = EntityWorldScaleConfig.numberTokenScaleMultiplier(parentMode, isNumber = true)
    val boxWidthDp = EntityWorldScaleConfig.tokenBoxWidthDp(isExprCard, parentMode, isNumber = true)
    val boxHeightDp = EntityWorldScaleConfig.tokenBoxHeightDp(parentMode, isNumber = true)
    val boxWidthPx = with(density) { boxWidthDp.dp.toPx() }
    val boxHeightPx = with(density) { boxHeightDp.dp.toPx() }

    val colorIdx = if (isFreePlay) {
        stoneSnail.activeTargetNumber.coerceAtLeast(0)
    } else {
        (targetToken?.colorIndex ?: stoneSnail.targetTokenColorIndex).coerceAtLeast(0)
    }
    val fillColor = CardAccentPalette[colorIdx % CardAccentPalette.size]
    val useSoftBubble = parentMode == ParentDifficultyMode.GENTLE
    val targetDepthScale = targetToken?.depthLane?.depthScale ?: DepthLane.FOREGROUND.depthScale
    val targetTiltZ = targetToken?.tiltZDeg ?: 0f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Strictly swallow touches during spotlight/flight celebration
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            }
            .testTag("stone_completion_flight_overlay"),
    ) {
        val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val layout = remember(treeLevel) { CameraTransition.stoneLayoutForLevel(treeLevel) }
        val restingCenterNorm = Offset(
            x = layout.anchorNorm.x,
            y = TreeGeometryHelper.worldToScreenNormY(layout.anchorNorm.y, cameraPanY),
        )
        val topDownPose = CameraTransition.resolvePose(
            state = CameraTransition.CameraState(phase = CameraTransition.Phase.STONE_TOP_DOWN, rawProgress = 1f),
            canvasSize = Size(wPx, hPx),
            restingCenterNorm = restingCenterNorm,
            isTwoDigit = stoneSnail.activeTargetNumber >= 10,
            restingScale = layout.restingScale,
            isFreePlay = isFreePlay,
            treeLevel = treeLevel,
        )

        val stoneOrigin = topDownPose.traceRect.center
        val screenCenter = Offset(wPx * 0.50f, hPx * 0.46f)
        val liveTargetCenter = if (targetToken != null) {
            Offset(
                x = targetToken.normX * wPx,
                y = TreeGeometryHelper.worldToScreenNormY(targetToken.normY, cameraPanY) * hPx,
            )
        } else {
            Offset(wPx * 0.50f, hPx * 0.74f)
        }

        val spotlightScale = (if (tokenText.length >= 2) 2.10f else 2.38f) *
            (if (parentMode == ParentDifficultyMode.GENTLE) 0.88f else 1.0f)

        // Quadratic Bezier curve control point for graceful Phase 3 arc flight (GUIDED_REMEDIAL only)
        val arcLiftY = (hPx * 0.18f).coerceAtLeast(72f)
        val lateralCurveX = ((screenCenter.x - liveTargetCenter.x) * 0.16f).coerceIn(-wPx * 0.13f, wPx * 0.13f)
        val bezierControl = Offset(
            x = (screenCenter.x + liveTargetCenter.x) * 0.5f + lateralCurveX,
            y = minOf(screenCenter.y, liveTargetCenter.y) - arcLiftY,
        )

        var backdropAlpha = 0f
        var showFloatingNumber = true
        var numPos = screenCenter
        var numScale = spotlightScale
        var numTiltZ = 0f
        var numAlpha = 1f
        var haloStrength = 0f
        var flightU = 0f
        var impactProgress = 0f

        when (phase) {
            StoneCompletionPhase.DETACH_TO_CENTER -> {
                val p = (phaseElapsed / StoneSnailMinigameState.DETACH_TO_CENTER_DURATION_SEC).coerceIn(0f, 1f)
                val easedMove = easeOutCubic(p)
                val easedPop = easeOutBack(p)
                numPos = lerpOffset(stoneOrigin, screenCenter, easedMove)
                numScale = lerpFloat(1.08f, spotlightScale, easedPop).coerceAtLeast(0.6f)
                backdropAlpha = 0.54f * easedMove
                haloStrength = easedMove
                numAlpha = (p / 0.18f).coerceIn(0f, 1f)
            }
            StoneCompletionPhase.CENTER_SPEAK_HOLD -> {
                val floatY = sin(phaseElapsed * 4.4f) * (hPx * 0.010f)
                val speakPulse = 1f + 0.055f * sin(phaseElapsed * 6.2f)
                numPos = Offset(screenCenter.x, screenCenter.y + floatY)
                numScale = spotlightScale * speakPulse
                backdropAlpha = 0.54f
                haloStrength = 1.0f
            }
            StoneCompletionPhase.FREE_PLAY_SPOTLIGHT_DISMISS -> {
                val p = (phaseElapsed / StoneSnailMinigameState.FREE_PLAY_DISMISS_DURATION_SEC).coerceIn(0f, 1f)
                val inv = 1f - easeOutCubic(p)
                numPos = screenCenter
                numScale = lerpFloat(spotlightScale * 0.62f, spotlightScale, inv)
                backdropAlpha = 0.54f * inv
                haloStrength = inv
                numAlpha = inv
            }
            StoneCompletionPhase.ZOOM_OUT_HOLDING_CENTER -> {
                val zoomT = stoneSnail.camera.easedProgress.coerceIn(0f, 1f)
                val floatY = sin(elapsedSec * 4.0f) * (hPx * 0.007f)
                numPos = Offset(screenCenter.x, screenCenter.y + floatY)
                numScale = lerpFloat(spotlightScale * 0.90f, spotlightScale, zoomT)
                backdropAlpha = 0.54f * zoomT
                haloStrength = 0.86f + 0.14f * zoomT
            }
            StoneCompletionPhase.FLY_TO_MEADOW_TOKEN -> {
                val p = (phaseElapsed / StoneSnailMinigameState.FLY_TO_TOKEN_DURATION_SEC).coerceIn(0f, 1f)
                flightU = easeInOutCubic(p)
                numPos = evalQuadBezier(screenCenter, bezierControl, liveTargetCenter, flightU)
                val arcScaleBonus = 1f + 0.10f * sin(p * PI.toFloat())
                numScale = lerpFloat(spotlightScale * 0.90f, targetDepthScale, flightU) * arcScaleBonus
                val bankDeg = ((liveTargetCenter.x - screenCenter.x) / wPx) * 18f * sin(p * PI.toFloat())
                numTiltZ = lerpFloat(0f, targetTiltZ, flightU) + bankDeg
                backdropAlpha = 0f
                haloStrength = lerpFloat(0.92f, 0.55f, flightU)
                numAlpha = if (targetToken == null) (1f - ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)) else 1f
            }
            StoneCompletionPhase.MERGE_IMPACT -> {
                showFloatingNumber = false
                backdropAlpha = 0f
                impactProgress = (phaseElapsed / StoneSnailMinigameState.MERGE_IMPACT_DURATION_SEC).coerceIn(0f, 1f)
            }
            StoneCompletionPhase.NONE, StoneCompletionPhase.STONE_FLASH -> {
                showFloatingNumber = false
            }
        }

        // 1. Backdrop scrim + luminous aura + orbiting sparkles + Bezier trail + merge impact shockwave
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!size.isSafeCanvasSize()) return@Canvas

            if (backdropAlpha > 0.005f) {
                drawRect(color = Color(0xFF0E1F12).copy(alpha = backdropAlpha))
            }

            if (showFloatingNumber && haloStrength > 0.01f && numPos.isFinitePoint()) {
                val baseHaloR = maxOf(boxWidthPx, boxHeightPx) * (0.68f * numScale)
                val outerR = safeGradientRadius(baseHaloR * 1.45f)
                drawCircle(
                    brush = safeRadialGradient(
                        0.00f to Color(0xFFFFFDE7).copy(alpha = 0.88f * haloStrength),
                        0.32f to Color(0xFFFFEE58).copy(alpha = 0.52f * haloStrength),
                        0.66f to Color(0xFFFFB300).copy(alpha = 0.20f * haloStrength),
                        1.00f to Color.Transparent,
                        center = numPos,
                        radius = outerR,
                    ),
                    radius = outerR,
                    center = numPos,
                )

                if (phase == StoneCompletionPhase.DETACH_TO_CENTER ||
                    phase == StoneCompletionPhase.CENTER_SPEAK_HOLD ||
                    phase == StoneCompletionPhase.FREE_PLAY_SPOTLIGHT_DISMISS ||
                    phase == StoneCompletionPhase.ZOOM_OUT_HOLDING_CENTER
                ) {
                    val ringR = baseHaloR * (0.76f + 0.04f * sin(elapsedSec * 5.2f))
                    drawCircle(
                        color = Color(0xFFFFF59D).copy(alpha = 0.56f * haloStrength),
                        radius = ringR,
                        center = numPos,
                        style = Stroke(width = (3.5f + 1.2f * sin(elapsedSec * 6f)).coerceAtLeast(2f)),
                    )

                    val orbitCount = 8
                    for (i in 0 until orbitCount) {
                        val angle = elapsedSec * 1.15f + i * (2f * PI.toFloat() / orbitCount)
                        val distMul = 0.78f + 0.16f * sin(elapsedSec * 3.1f + i * 1.7f)
                        val sx = numPos.x + cos(angle) * baseHaloR * distMul
                        val sy = numPos.y + sin(angle) * baseHaloR * distMul
                        val twinkle = (0.45f + 0.55f * sin(elapsedSec * 6.5f + i * 2.1f)).coerceIn(0f, 1f)
                        val starR = (5.5f + 5.0f * twinkle) * (0.75f + 0.25f * haloStrength)
                        drawFourPointStar(
                            center = Offset(sx, sy),
                            radius = starR,
                            color = if (i % 2 == 0) Color(0xFFFFFEF0) else Color(0xFFFFE066),
                            alpha = twinkle * haloStrength * 0.92f,
                        )
                    }
                }
            }

            if (phase == StoneCompletionPhase.FLY_TO_MEADOW_TOKEN && flightU > 0.02f) {
                val trailSteps = 10
                for (k in 1..trailSteps) {
                    val sampleU = (flightU - k * 0.036f).coerceAtLeast(0f)
                    if (sampleU <= 0.001f) continue
                    val pt = evalQuadBezier(screenCenter, bezierControl, liveTargetCenter, sampleU)
                    val fade = (1f - k / (trailSteps + 1f)).coerceIn(0f, 1f)
                    val flutterX = sin(elapsedSec * 14f + k * 1.9f) * (6f * (1f - fade * 0.4f))
                    val flutterY = cos(elapsedSec * 12f + k * 2.3f) * (6f * (1f - fade * 0.4f))
                    val sparkCenter = Offset(pt.x + flutterX, pt.y + flutterY)
                    val glowR = safeGradientRadius((10f + 16f * fade) * (0.7f + 0.3f * fade))
                    drawCircle(
                        brush = safeRadialGradient(
                            0f to Color(0xFFFFFDE7).copy(alpha = 0.75f * fade),
                            0.5f to Color(0xFFFFD54F).copy(alpha = 0.34f * fade),
                            1f to Color.Transparent,
                            center = sparkCenter,
                            radius = glowR,
                        ),
                        radius = glowR,
                        center = sparkCenter,
                    )
                    if (k % 2 == 1) {
                        drawFourPointStar(
                            center = sparkCenter,
                            radius = 5f + 6.5f * fade,
                            color = if (k % 4 == 1) Color(0xFFFFFEF4) else Color(0xFFFFE066),
                            alpha = 0.90f * fade,
                        )
                    }
                }
            }

            if (phase == StoneCompletionPhase.MERGE_IMPACT && liveTargetCenter.isFinitePoint()) {
                val eased = easeOutCubic(impactProgress)
                val ringAlpha = (1f - eased).coerceIn(0f, 1f)
                val baseUnit = maxOf(boxWidthPx, boxHeightPx) * targetDepthScale
                val ringRadius = baseUnit * (0.45f + eased * 1.18f)

                val flashR = safeGradientRadius(baseUnit * (0.85f + eased * 0.55f))
                drawCircle(
                    brush = safeRadialGradient(
                        0f to Color(0xFFFFFDE7).copy(alpha = 0.82f * ringAlpha),
                        0.48f to Color(0xFFFFD54F).copy(alpha = 0.42f * ringAlpha),
                        1f to Color.Transparent,
                        center = liveTargetCenter,
                        radius = flashR,
                    ),
                    radius = flashR,
                    center = liveTargetCenter,
                )

                drawCircle(
                    color = Color(0xFFFFEB3B).copy(alpha = 0.92f * ringAlpha),
                    radius = ringRadius,
                    center = liveTargetCenter,
                    style = Stroke(width = (8.5f * (1f - eased * 0.65f)).coerceAtLeast(2f)),
                )
                drawCircle(
                    color = Color(0xFFFFFEF2).copy(alpha = 0.85f * ringAlpha),
                    radius = ringRadius * 0.76f,
                    center = liveTargetCenter,
                    style = Stroke(width = (4.0f * (1f - eased * 0.65f)).coerceAtLeast(1.2f)),
                )

                val burstCount = 12
                for (i in 0 until burstCount) {
                    val ang = i * (2f * PI.toFloat() / burstCount) + 0.18f
                    val dist = baseUnit * (0.28f + eased * (0.95f + (i % 3) * 0.16f))
                    val sx = liveTargetCenter.x + cos(ang) * dist
                    val sy = liveTargetCenter.y + sin(ang) * dist
                    val r = (7.5f + (i % 2) * 3.5f) * (1f - eased * 0.55f)
                    drawFourPointStar(
                        center = Offset(sx, sy),
                        radius = r,
                        color = if (i % 2 == 0) Color(0xFFFFFEF0) else Color(0xFFFFD54F),
                        alpha = ringAlpha * 0.95f,
                    )
                }
            }
        }

        // 2. The luminous game-styled number entity (100% synced to game token typography/art)
        if (showFloatingNumber && numAlpha > 0.01f && numPos.isFinitePoint()) {
            val offsetX = (numPos.x - boxWidthPx * 0.5f).roundToInt()
            val offsetY = (numPos.y - boxHeightPx * 0.5f).roundToInt()
            OutlinedGlyphToken(
                text = tokenText,
                fillColor = fillColor,
                depthLane = DepthLane.FOREGROUND,
                tiltZDeg = numTiltZ,
                isSettled = false,
                isDragging = false,
                fadeAlpha = numAlpha,
                showCountingDots = false,
                isHintHighlighted = false,
                lockRestingTilt = false,
                tokenScale = tokenScaleMult,
                useSoft3dBubbleStyle = useSoftBubble,
                isFlyingToTree = true,
                parabolaScale = numScale / DepthLane.FOREGROUND.depthScale,
                softGlowAlpha = 0.85f * haloStrength,
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .graphicsLayer {
                        clip = false
                        rotationZ = numTiltZ
                    }
                    .testTag("stone_floating_target_number"),
            )
        }
    }
}

private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float,
) {
    if (radius <= 0.6f || alpha <= 0.01f || !center.isFinitePoint()) return
    val inner = radius * 0.34f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color.copy(alpha = alpha.coerceIn(0f, 1f)))
}

private fun evalQuadBezier(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val u = t.coerceIn(0f, 1f)
    val inv = 1f - u
    return Offset(
        x = inv * inv * p0.x + 2f * inv * u * p1.x + u * u * p2.x,
        y = inv * inv * p0.y + 2f * inv * u * p1.y + u * u * p2.y,
    )
}

private fun easeOutCubic(t: Float): Float {
    val u = t.coerceIn(0f, 1f)
    return 1f - (1f - u).pow(3)
}

private fun easeInOutCubic(t: Float): Float {
    val u = t.coerceIn(0f, 1f)
    return if (u < 0.5f) {
        4f * u * u * u
    } else {
        1f - (-2f * u + 2f).pow(3) / 2f
    }
}

private fun easeOutBack(t: Float): Float {
    val u = t.coerceIn(0f, 1f)
    val c1 = 1.70158f
    val c3 = c1 + 1f
    return 1f + c3 * (u - 1f).pow(3) + c1 * (u - 1f).pow(2)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset =
    Offset(lerpFloat(a.x, b.x, t), lerpFloat(a.y, b.y, t))
