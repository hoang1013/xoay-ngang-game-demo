package com.example.ui.scenes

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.EntityAnchor
import com.example.model.EntityWorldScaleConfig
import com.example.model.ParentDifficultyMode
import com.example.model.SmartAnswerMagnet
import com.example.model.SpeciesId
import com.example.model.WorldScene
import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamFrogMode
import com.example.model.scenes.StreamLessonKind
import com.example.model.stream.StreamBankProfileCatalog
import com.example.model.stream.StreamLeftBankLogGame
import com.example.model.stream.StreamLilyPadPhysics
import com.example.ui.components.FrogSpritesheetSprite
import com.example.ui.components.SpeciesSprite2D
import com.example.ui.components.StreamAnimalShadowsLayer
import com.example.ui.components.StreamAquaticWildlifeLayer
import com.example.ui.components.StreamBankSwitchArrowButton
import com.example.ui.components.StreamFrogBadge
import com.example.ui.components.StreamGrassCountChoicesBar
import com.example.ui.components.StreamLeftBankLogLayer
import com.example.ui.components.StreamLessonSignboard
import com.example.ui.components.StreamPedestalTurtleLayer
import com.example.ui.components.StreamSplashRipplesCanvas
import com.example.ui.components.StreamSwimmingFrogSprite
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renderer for [WorldScene.STREAM_OF_KNOWLEDGE] ("Suối Nguồn Tri Thức"):
 * 12-axis meadow & winding stream with hopping/swimming frogs, lily pads, and difficulty-aware lessons.
 */
object StreamOfKnowledgeSceneRenderer : WorldSatelliteSceneRenderer {
    override val scene: WorldScene = WorldScene.STREAM_OF_KNOWLEDGE

    @Composable
    override fun BoxScope.Render(
        context: WorldSceneRenderContext,
        actions: SatelliteSceneActions,
    ) {
        StreamOfKnowledgeSceneLayer(
            context = context,
            actions = actions,
        )
    }
}

@Composable
private fun BoxScope.StreamOfKnowledgeSceneLayer(
    context: WorldSceneRenderContext,
    actions: SatelliteSceneActions,
) {
    val state = context.state
    val viewport = context.viewport
    val wPx = viewport.screenWidthPx
    val hPx = viewport.screenHeightPx
    val safeAlpha = if (viewport.entityAlpha.isFinite()) viewport.entityAlpha.safeCoerceIn(0f, 1f) else 0f
    val density = LocalDensity.current
    val stream = state.streamMeadow
    SideEffect {
        StreamBankVisualBridge.sync(
            bankSide = stream.activeBankSide,
            lilyPads = stream.lilyPads,
            layerAlpha = stream.bankTurtle.bankLayerAlpha,
        )
    }

    // Floating horizontal wooden log on the open water in the Left-bank view hosting 5 seated frogs
    val showFloatingLog = stream.activeBankSide.isLeftBank && stream.lessonKind == StreamLessonKind.LEFT_BANK_LOG_FROGS
    val logFloatTransition = rememberInfiniteTransition(label = "stream_log_float")
    val logFloatPhaseRad by logFloatTransition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "stream_log_float_phase",
    )
    val logBobNormY = if (showFloatingLog) StreamLeftBankLogGame.floatingBobOffsetNormY(logFloatPhaseRad) else 0f
    if (showFloatingLog) {
        StreamLeftBankLogLayer(
            screenWidthPx = wPx,
            screenHeightPx = hPx,
            entityAlpha = safeAlpha,
            floatPhaseRad = logFloatPhaseRad,
        )
    }

    // Expanded open-water aquatic wildlife (fish, crocodile, hippo, beaver, otter)
    StreamAquaticWildlifeLayer(
        creatures = stream.aquaticWildlife,
        screenWidthPx = wPx,
        screenHeightPx = hPx,
        minTouchPx52 = viewport.minTouchPx52,
        entityAlpha = safeAlpha,
        onTapCreature = actions.onTapStreamAquaticCreature,
    )

    // Interactive stone-pedestal turtle: tap to swim across and switch to the opposite bank
    StreamPedestalTurtleLayer(
        turtle = stream.bankTurtle,
        screenWidthPx = wPx,
        screenHeightPx = hPx,
        minTouchPx52 = viewport.minTouchPx52,
        entityAlpha = safeAlpha,
        onTapTurtle = actions.onSwitchStreamBank,
    )

    // Tactile bottom-corner arrow button to switch between Right (default) and Left (unlocked Lv 10) banks
    val isLeftBankLocked = !stream.activeBankSide.isLeftBank && !stream.isLeftBankUnlocked
    StreamBankSwitchArrowButton(
        activeBankSide = stream.activeBankSide,
        isCrossing = stream.bankTurtle.isCrossing,
        isSwitchLocked = isLeftBankLocked,
        entityAlpha = safeAlpha,
        onSwitchBank = actions.onSwitchStreamBank,
    )

    // Expanding translucent water splash ripples emitted on frog dives & lily-pad hops
    StreamSplashRipplesCanvas(
        splashes = stream.splashes,
        modifier = Modifier
            .fillMaxSize()
            .zIndex(1.8f)
            .alpha(safeAlpha),
    )

    // Soft Sun/Moon directional ground shadows beneath all non-swimming stream frogs
    StreamAnimalShadowsLayer(
        frogs = stream.frogs,
        dayNightProgress = state.dayNightProgress,
        weatherProgress = state.weatherProgress,
        entityAlpha = safeAlpha,
        modifier = Modifier.zIndex(1.85f),
    )

    // Top riverbank signboard perched cleanly in the 20% sky strip
    StreamLessonSignboard(
        stream = stream,
        entityAlpha = safeAlpha,
        onTapPrompt = actions.onTapStreamPrompt,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(34f),
    )

    // 12-axis meadow & winding stream: frogs hop across grass axes, swim in river, and leap onto lily pads
    val currentStream by rememberUpdatedState(stream)
    val streamMagnetRadiusPx = with(density) { 72.dp.toPx() }
    if (!stream.isRoundComplete) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1.5f)
                .pointerInput(wPx, hPx) {
                    detectTapGestures { tapOffset ->
                        SmartAnswerMagnet.resolveStreamFrogTouch(
                            touchXPx = tapOffset.x,
                            touchYPx = tapOffset.y,
                            screenWidthPx = wPx,
                            screenHeightPx = hPx,
                            stream = currentStream,
                            directFrogUid = null,
                            magnetRadiusPx = streamMagnetRadiusPx,
                        )?.let { resolvedUid ->
                            actions.onTapStreamFrog(resolvedUid)
                        }
                    }
                },
        )
    }

    val showGentleHint = state.parentMode == ParentDifficultyMode.GENTLE &&
        stream.lessonKind == StreamLessonKind.COUNT_ORDER &&
        stream.idleHintTimerSec >= 2.5f &&
        !stream.isRoundComplete
    stream.frogs.forEach { frog ->
        key("stream_frog_${frog.uid}") {
            val depthScale = frog.effectiveDepthScale
            val visualPx = StreamBankProfileCatalog.computeFrogVisualSizePx(
                isLarge = frog.isLarge,
                depthScale = depthScale,
                screenHeightPx = hPx,
                density = density.density,
            )
            val touchPx = maxOf(visualPx, viewport.minTouchPx52)
            val effectiveRenderY = if (frog.logSlotIndex != null) {
                (frog.renderNormY + logBobNormY).safeCoerceIn(0.24f, 0.92f)
            } else {
                frog.renderNormY
            }
            val (fLeft, fTop) = EntityWorldScaleConfig.computeTopLeftPx(
                anchorXPx = wPx * frog.normX,
                anchorYPx = hPx * effectiveRenderY,
                boxWidthPx = touchPx,
                boxHeightPx = touchPx,
                anchor = EntityAnchor.BOTTOM_CENTER,
            )
            val currentFLeft by rememberUpdatedState(fLeft)
            val currentFTop by rememberUpdatedState(fTop)
            val isStreamFrogHopping = frog.mode == StreamFrogMode.HOPPING_GRASS ||
                frog.mode == StreamFrogMode.HOPPING_TO_LILY ||
                frog.mode == StreamFrogMode.HOPPING_TO_BANK ||
                frog.mode == StreamFrogMode.JUMPING_INTO_WATER
            val isStreamFrogSwimming = frog.mode == StreamFrogMode.SWIMMING
            val celebrateScale = if (frog.celebrateSec > 0f) {
                1f + 0.14f * sin(frog.celebrateSec * 14f)
            } else {
                1f
            }
            val shakePx = if (frog.shakeSec > 0f) {
                sin(frog.shakeSec * 42f) * with(density) { 6.dp.toPx() }
            } else {
                0f
            }
            val isHintedFrog = showGentleHint &&
                !frog.isCompleted &&
                frog.assignedNumber == stream.nextExpectedNumber
            val landingDipPx = if (frog.mode == StreamFrogMode.ON_LILY_PAD && frog.celebrateSec > 0f) {
                StreamLilyPadPhysics.computeFrogLandingDipPx(
                    celebrateSec = frog.celebrateSec,
                    frogVisualPx = visualPx,
                )
            } else {
                0f
            }

            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .zIndex(
                        2f + frog.effectiveAxisIndexFloat * 0.8f +
                            if (frog.mode == StreamFrogMode.HOPPING_TO_LILY || frog.mode == StreamFrogMode.JUMPING_INTO_WATER) 8f else 0f,
                    )
                    .alpha(safeAlpha)
                    .offset { IntOffset((fLeft + shakePx).roundToInt(), (fTop + landingDipPx).roundToInt()) }
                    .size(with(density) { touchPx.toDp() })
                    .pointerInput(frog.uid, wPx, hPx) {
                        detectTapGestures { localOffset ->
                            val resolvedUid = SmartAnswerMagnet.resolveStreamFrogTouch(
                                touchXPx = currentFLeft + localOffset.x,
                                touchYPx = currentFTop + localOffset.y,
                                screenWidthPx = wPx,
                                screenHeightPx = hPx,
                                stream = currentStream,
                                directFrogUid = frog.uid,
                                magnetRadiusPx = streamMagnetRadiusPx,
                            ) ?: frog.uid
                            actions.onTapStreamFrog(resolvedUid)
                        }
                    }
                    .testTag("stream_frog_${frog.uid}"),
            ) {
                FrogSpritesheetSprite(
                    isHopping = isStreamFrogHopping,
                    hopProgress = frog.actionProgress,
                    isLarge = frog.isLarge,
                    facingRight = frog.facingRight,
                    visualSizePx = visualPx,
                    isSwimming = isStreamFrogSwimming,
                    waterClipMode = frog.waterClipMode,
                    swimPhase = frog.swimPhase,
                    extraScale = celebrateScale,
                    modifier = Modifier
                        .size(with(density) { visualPx.toDp() })
                        .graphicsLayer {
                            rotationZ = frog.fallRotationDeg
                            clip = false
                        },
                    fallbackContent = {
                        if (isStreamFrogSwimming) {
                            StreamSwimmingFrogSprite(
                                isLarge = frog.isLarge,
                                facingRight = frog.facingRight,
                                swimPhase = frog.swimPhase,
                                modifier = Modifier
                                    .size(with(density) { (visualPx * 1.18f).toDp() })
                                    .graphicsLayer {
                                        scaleX = celebrateScale
                                        scaleY = celebrateScale
                                    },
                            )
                        } else {
                            SpeciesSprite2D(
                                species = if (frog.isLarge) SpeciesId.LARGE_FROG else SpeciesId.SMALL_FROG,
                                modifier = Modifier
                                    .size(with(density) { visualPx.toDp() })
                                    .graphicsLayer {
                                        scaleX = (if (frog.facingRight) 1f else -1f) * celebrateScale
                                        scaleY = celebrateScale
                                        rotationZ = frog.fallRotationDeg
                                    },
                            )
                        }
                    },
                )

                // Number badge (COUNT_ORDER) or sparkling checkmark (rescued/matched)
                StreamFrogBadge(
                    number = if (stream.lessonKind == StreamLessonKind.COUNT_ORDER) frog.assignedNumber else null,
                    isCompleted = frog.isCompleted,
                    isHinted = isHintedFrog,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = if (isStreamFrogSwimming) 10.dp else (-8).dp),
                )
            }
        }
    }

    // Bottom tactile 4-choice answer buttons for SPATIAL_COUNT_GRASS rounds
    if (stream.lessonKind == StreamLessonKind.SPATIAL_COUNT_GRASS && !stream.isRoundComplete) {
        StreamGrassCountChoicesBar(
            choices = stream.countChoices,
            wrongChoiceNumber = stream.wrongChoiceNumber,
            entityAlpha = safeAlpha,
            onSelectAnswer = actions.onSelectStreamCountAnswer,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(35f),
        )
    }
}
