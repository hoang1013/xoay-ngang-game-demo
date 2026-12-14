package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import kotlin.math.PI
import kotlin.math.sin
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.BirdAnimationState
import com.example.model.BugSpawnStyle
import com.example.model.CameraNavChoreoPhase
import com.example.model.CreatureBehaviorState
import com.example.model.DepthLane
import com.example.model.FeedRuleMode
import com.example.model.DroppedSeed
import com.example.model.DroppedToken
import com.example.model.EagleHunterEngine
import com.example.model.EcosystemCreatureKind
import com.example.model.EcosystemEngine
import com.example.model.EntityAnchor
import com.example.model.TreeNestKind
import com.example.model.EntityWorldScaleConfig
import com.example.model.FallingFruit
import com.example.model.FrogCanvasController
import com.example.model.FrogDuelCameraViewport
import com.example.model.FrogDuelRules
import com.example.model.FrogMotionEngine
import com.example.model.FrogVariant
import com.example.model.FrogVariantRules
import com.example.model.YellowTreeFrogPhase
import com.example.model.GentleTokenFlight
import com.example.model.KnowledgeCatalog
import com.example.model.MeadowAnimalSeparator
import com.example.model.NightFireflyEngine
import com.example.model.NumberBagItem
import com.example.model.ParentDifficultyMode
import com.example.model.SmartAnswerMagnet
import com.example.model.SparrowPhase
import com.example.model.SpeciesId
import com.example.model.SquirrelAnimationState
import com.example.model.SquirrelEngine
import com.example.model.TamedSquirrelPhase
import com.example.model.TamingPanelMode
import com.example.model.TreeCameraView
import com.example.model.TreeCritterShakePhase
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.WoodpeckerTargetMode
import com.example.model.WorldEntityKey
import com.example.model.WorldPhase
import com.example.model.WorldScene
import com.example.model.safeCoerceIn
import com.example.model.scenes.SatelliteSceneRenderPolicy
import com.example.model.scenes.WorldSceneViewportMetrics
import com.example.model.tuning
import com.example.ui.WorldViewModel
import com.example.ui.scenes.DefaultExtractedSatelliteRenderers
import com.example.ui.scenes.SatelliteSceneActions
import com.example.ui.scenes.SatelliteSceneHost
import com.example.ui.scenes.WorldSceneRenderContext
import com.example.ui.components.AnimalTamingMiniPanel
import com.example.model.BoarTargetMode
import com.example.model.spritesheet.EcosystemManifestSpriteResolver
import com.example.ui.components.BirdSpritesheetSprite
import com.example.ui.components.BoarSpritesheetSprite
import com.example.ui.components.ManifestAnimalSprite
import com.example.ui.components.EagleProtectionMinigameLayer
import com.example.ui.components.EcosystemCreatureSprite
import com.example.ui.components.drawCartoonBeehiveBody
import com.example.ui.components.drawCuteCartoonBee
import com.example.ui.components.EvolutionCelebrationCanvasOverlay
import com.example.ui.components.EvolutionCelebrationRibbon
import com.example.ui.components.EnvironmentCanvas
import com.example.ui.components.EvolutionKeystoneOverlay
import com.example.ui.components.ParallaxPerfDebugOverlay
import com.example.ui.components.FloatingSceneNavButton
import com.example.ui.components.FrogSpritesheetSprite
import com.example.ui.components.DynamicMeadowGroundLayer
import com.example.ui.components.DynamicMeadowRootForegroundLayer
import com.example.ui.components.GentleHintComicCallout
import com.example.ui.components.InsectLodDot
import com.example.ui.components.KnowledgeTreeCanvas
import com.example.ui.components.MacroForegroundGrassLayer
import com.example.ui.components.MeadowAnimalShadowsLayer
import com.example.ui.components.WorldEagleOverlay
import com.example.ui.components.NightEveningVeilOverlay
import com.example.ui.components.NightFireflyAndFlashlightOverlay
import com.example.ui.components.OutlinedGlyphToken
import com.example.ui.components.PlantedMeadowFloraLayer
import com.example.ui.components.ProfileAvatarView
import com.example.ui.components.RainMelodyCloudsOverlay
import com.example.ui.components.RewardSparrowSprite
import com.example.ui.components.ScenePickerDirectionOverlay
import com.example.ui.components.SeedPlantingModeOverlay
import com.example.ui.components.SpeciesSprite2D
import com.example.ui.components.SquirrelSpritesheetSprite
import com.example.ui.components.TamedGreenWoodpeckerSprite
import com.example.ui.components.TamedSquirrelCanopyHead
import com.example.ui.components.MushroomSeedOverlay
import com.example.ui.components.TransitionSpiderOverlay
import com.example.ui.components.TreeMushroomPlatformsLayer
import com.example.ui.components.TreeNestSprite
import com.example.ui.components.UnboxedSeedToken
import com.example.ui.components.ViewRadarOverlay
import com.example.ui.components.VineSeedOverlay
import com.example.ui.components.WindGustOverlay
import com.example.ui.components.WoodpeckerSpritesheetSprite
import com.example.ui.components.BgmQuickToggleButton
import com.example.ui.components.CreatureJournalTriggerButton
import com.example.model.stone.CameraTransition
import com.example.ui.components.WorldConfettiOverlay
import com.example.ui.components.WorldHudOverlay
import com.example.ui.components.stone.ActiveStoneSnailTraceOverlay
import com.example.ui.components.stone.RestingMeadowGardenStone
import com.example.ui.components.stone.StoneCompletionSpotlightAndFlightOverlay
import com.example.ui.components.stone.StoneFreePlayControlsOverlay
import com.example.ui.sheets.CreatureJournalModal
import com.example.ui.sheets.ProfileModal
import com.example.ui.sheets.SettingsModal
import com.example.ui.sheets.WoodenChestModal
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.BerryPink
import com.example.ui.theme.CardAccentPalette
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunYellow
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun KnowledgeWorldScreen(
    viewModel: WorldViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tilt by viewModel.sensorManager.tilt.collectAsStateWithLifecycle()

    var showChest by remember { mutableStateOf(false) }
    var showJournal by remember { mutableStateOf(false) }
    var showAvatar by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var activeColoringCreatureId by remember { mutableStateOf<String?>(null) }
    var isParallaxEnabled by remember { mutableStateOf(true) }

    // Global overlay pause: opening ANY modal or scene picker/camera transition freezes world motion, timers, and tree damage while keeping idle breathing
    val isAnyOverlayOpen = showChest ||
        showJournal ||
        showAvatar ||
        showSettings ||
        activeColoringCreatureId != null ||
        state.tamingPanel.isOpen ||
        state.isEvolutionGateModalOpen ||
        state.cameraNav.isScenePickerOpen ||
        state.cameraNav.isTransitioning
    val context = LocalContext.current
    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.setSkyMicPermissionGranted(granted)
    }

    // Keep Sky Parrot mic permission status in sync whenever entering Sky of Knowledge or returning from overlays
    LaunchedEffect(state.cameraNav.currentScene, state.cameraNav.isTransitioning, isAnyOverlayOpen) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.setSkyMicPermissionGranted(granted)
    }

    LaunchedEffect(isAnyOverlayOpen) {
        viewModel.setOverlayPaused(isAnyOverlayOpen)
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.blowDetector.stop()
            viewModel.parrotVoiceEngine.stopAll()
        }
    }

    // Synchronized Back gesture:
    // 1) If in PANORAMA_OVERVIEW -> return to previous tree camera view
    // 2) If scene picker is open -> close picker and fade entities back in on current scene
    // 3) If on any satellite scene -> run fade-out + smooth symmetric return trajectory to CENTRAL_MEADOW
    val isPanoramaMode = state.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW
    val isEvolutionCelebrating = state.evolutionCelebration != null
    BackHandler(enabled = state.phase == WorldPhase.ACTIVE_WORLD && state.seedPlanting.isActive) {
        viewModel.cancelSeedPlanting()
    }
    BackHandler(enabled = state.phase == WorldPhase.ACTIVE_WORLD && isPanoramaMode && !isEvolutionCelebrating && !state.seedPlanting.isActive) {
        viewModel.exitPanoramaOverview()
    }
    BackHandler(enabled = state.phase == WorldPhase.ACTIVE_WORLD && !isPanoramaMode && state.cameraNav.isScenePickerOpen) {
        viewModel.closeScenePicker()
    }
    BackHandler(
        enabled = state.phase == WorldPhase.ACTIVE_WORLD &&
            !isPanoramaMode &&
            !state.cameraNav.isScenePickerOpen &&
            (state.cameraNav.currentScene != WorldScene.CENTRAL_MEADOW || state.cameraNav.isTransitioning),
    ) {
        if (!state.cameraNav.isTransitioning) {
            viewModel.navigateToScene(WorldScene.CENTRAL_MEADOW)
        }
    }

    // 60fps 2D Physics & Ecosystem simulation loop
    LaunchedEffect(state.phase) {
        if (state.phase == WorldPhase.ACTIVE_WORLD || state.phase == WorldPhase.ONBOARDING_BUGS) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { nowNs ->
                    if (lastNs != 0L) {
                        val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                        viewModel.stepSimulation(dt)
                    }
                    lastNs = nowNs
                }
            }
        }
    }

    val isDraggingAnyNumber = state.droppedTokens.any { it.isDragging && it.isNumber } ||
        state.numberBags.any { it.isDragging } ||
        state.droppedSeeds.any { it.isDragging }
    val isDraggingAnyItem = state.droppedTokens.any { it.isDragging } ||
        state.numberBags.any { it.isDragging } ||
        state.droppedSeeds.any { it.isDragging } ||
        state.activeFrogs.any { it.isDragging }
    val isDuelActive = FrogDuelRules.isDuelActive(state.activeFrogs)
    val duelViewport = remember(isDuelActive, state.treeLevel, state.cameraZoom, state.cameraNav.currentScene) {
        if (state.cameraNav.currentScene == WorldScene.CENTRAL_MEADOW) {
            FrogDuelCameraViewport.forState(
                isDuelActive = isDuelActive,
                treeLevel = state.treeLevel,
                cameraZoom = state.cameraZoom,
            )
        } else {
            null
        }
    }
    val animatedDuelZoom by animateFloatAsState(
        targetValue = duelViewport?.zoomScale ?: 1f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "frog_duel_viewport_zoom",
    )
    val animatedDuelPivotY by animateFloatAsState(
        targetValue = duelViewport?.pivotY ?: 0.84f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "frog_duel_viewport_pivot_y",
    )
    val targetTreeHeightFrac = TreeGeometryHelper.worldHeightFraction(state.treeLevel)
    val treeHeightFracAnim = remember { Animatable(targetTreeHeightFrac) }
    val cameraZoomAnim = remember { Animatable(state.cameraZoom) }
    var lastChoreoLevel by remember { mutableIntStateOf(state.treeLevel) }
    LaunchedEffect(state.treeLevel, state.cameraZoom) {
        val prevLevel = lastChoreoLevel
        val curLevel = state.treeLevel
        lastChoreoLevel = curLevel
        val crossedIntoLv12 = prevLevel in 1 until TreeGeometryHelper.CLOUD_GAP_MIN_LEVEL &&
            curLevel >= TreeGeometryHelper.CLOUD_GAP_MIN_LEVEL
        val zoomBranchChanged = TreeGeometryHelper.isStageZoomOutTransition(prevLevel, curLevel)

        if (crossedIntoLv12) {
            // Beat 1: Keep camera zoomed in while the Lv 12 Ancient Tree surges upward ("cây lớn vọt")
            treeHeightFracAnim.animateTo(
                targetValue = targetTreeHeightFrac * 1.36f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
            )
            // Beat 2: Shrink BOTH the surging tree AND all animals simultaneously ("thu bé toàn bộ cả cây lẫn động vật")
            val treeJob = launch {
                treeHeightFracAnim.animateTo(
                    targetValue = targetTreeHeightFrac,
                    animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                )
            }
            val zoomJob = launch {
                cameraZoomAnim.animateTo(
                    targetValue = state.cameraZoom,
                    animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
                )
            }
            treeJob.join()
            zoomJob.join()
        } else if (zoomBranchChanged) {
            treeHeightFracAnim.snapTo(targetTreeHeightFrac)
            cameraZoomAnim.animateTo(
                targetValue = state.cameraZoom,
                animationSpec = tween(
                    durationMillis = TreeGeometryHelper.STAGE_ZOOM_TRANSITION_MS,
                    easing = FastOutSlowInEasing,
                ),
            )
        } else {
            val heightJob = launch {
                treeHeightFracAnim.animateTo(
                    targetValue = targetTreeHeightFrac,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                )
            }
            val zoomJob = launch {
                cameraZoomAnim.animateTo(
                    targetValue = state.cameraZoom,
                    animationSpec = tween(
                        durationMillis = TreeGeometryHelper.STAGE_ZOOM_TRANSITION_MS,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
            heightJob.join()
            zoomJob.join()
        }
    }
    val animatedCameraZoom = cameraZoomAnim.value
    val animatedTreeHeightFrac = treeHeightFracAnim.value

    // Sprint A1 & A2: Vertical 2-View Camera Pan (LOWER_ROOT <-> UPPER_CANOPY) & Full View Overview
    // Both PANORAMA_OVERVIEW and the "Đi đâu chơi nào" Scene Picker pull smoothly into Full View
    // (cameraPanY -> 0f + wide overviewScale around PANORAMA_PIVOT_Y = 0.86f revealing Suối Nguồn & Đại Lộ).
    val isCentralMeadowActive = state.cameraNav.currentScene == WorldScene.CENTRAL_MEADOW &&
        !state.cameraNav.isTransitioning
    val isEagleDiveCinema = isCentralMeadowActive && EagleHunterEngine.isEagleDiveCinemaActive(
        eagleState = state.worldEagle,
        treeLevel = state.treeLevel,
        isMinigameActive = state.eagleMinigame.isActive,
    )
    val isScenePickerFullView = state.cameraNav.isScenePickerOpen && isCentralMeadowActive
    val isFullOverviewActive = (
        isPanoramaMode ||
            isScenePickerFullView ||
            isEagleDiveCinema ||
            state.evolutionCelebration?.isPanoramaZoom == true
        ) && isCentralMeadowActive
    val targetCameraPanY = if (
        isCentralMeadowActive &&
        !isFullOverviewActive &&
        !state.eagleMinigame.isActive &&
        !isDuelActive &&
        !state.squirrelDuel.isActive
    ) {
        TreeGeometryHelper.targetCameraPanY(state.treeCameraView, state.treeLevel)
    } else {
        0f
    }
    val panAnimSpec = remember(state.treeLevel) {
        if (TreeGeometryHelper.hasCloudDriftGap(state.treeLevel)) {
            // Lv 12..16 Ancient/Giant: unhurried silky ~1.08s vertical glide
            tween<Float>(durationMillis = 1080, easing = FastOutSlowInEasing)
        } else {
            // Lv 8..11 Mature: gentle ~0.88s vertical glide
            tween<Float>(durationMillis = 880, easing = FastOutSlowInEasing)
        }
    }
    val animatedCameraPanY by animateFloatAsState(
        targetValue = targetCameraPanY,
        animationSpec = panAnimSpec,
        label = "tree_camera_pan_y",
    )
    val targetOverviewScale = if (isFullOverviewActive) {
        TreeGeometryHelper.fullOverviewScale(
            level = state.treeLevel,
            forceWideForScenePicker = isScenePickerFullView,
        )
    } else {
        1f
    }
    val animatedOverviewScale by animateFloatAsState(
        targetValue = targetOverviewScale,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 145f),
        label = "tree_panorama_overview_scale",
    )
    val currentCameraPanY by rememberUpdatedState(
        if (isCentralMeadowActive) animatedCameraPanY else 0f,
    )

    val isNightFlashlightEnabled by rememberUpdatedState(
        state.phase == WorldPhase.ACTIVE_WORLD &&
            state.activeScene == WorldScene.CENTRAL_MEADOW &&
            !state.cameraNav.isInputLocked &&
            !isPanoramaMode &&
            !state.isTreeDead &&
            state.dayNightProgress >= NightFireflyEngine.NIGHT_THRESHOLD &&
            state.treeLevel >= NightFireflyEngine.MIN_LEVEL,
    )

    Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                // Non-consuming Initial-pass observer so finger flashlight shines warmly at night
                // without ever blocking taps/drags on bugs, numbers, letters, clouds, or HUD buttons.
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (!isNightFlashlightEnabled) {
                            viewModel.onNightFlashlightEnd()
                            continue
                        }
                        val activeChange = event.changes.firstOrNull { it.pressed }
                        if (activeChange != null && size.width > 0 && size.height > 0) {
                            viewModel.onNightFlashlightMove(
                                normX = activeChange.position.x / size.width.toFloat(),
                                normY = TreeGeometryHelper.screenToWorldNormY(
                                    screenNormY = activeChange.position.y / size.height.toFloat(),
                                    cameraPanY = currentCameraPanY,
                                ),
                            )
                        } else {
                            viewModel.onNightFlashlightEnd()
                        }
                    }
                }
            },
    ) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val viewportAspectRatio = (wPx / hPx.coerceAtLeast(1f)).coerceIn(1.2f, 2.5f)
        LaunchedEffect(viewportAspectRatio) {
            viewModel.setViewportAspectRatio(viewportAspectRatio)
        }
        val minTouchPx52 = with(density) { 52.dp.toPx() }
        val minTouchPx48 = with(density) { 48.dp.toPx() }

        val camNav = state.cameraNav
        val stoneSnail = state.stoneSnail
        val stoneZoomT = stoneSnail.camera.easedProgress
        val isWorldInputLocked = camNav.isInputLocked ||
            isPanoramaMode ||
            isEagleDiveCinema ||
            isEvolutionCelebrating ||
            stoneSnail.isWorldInteractionLocked
        val stoneDistractionFade = (1f - stoneZoomT * 2.4f).safeCoerceIn(0f, 1f)
        val entityAlpha = SatelliteSceneRenderPolicy.computeEffectiveEntityAlpha(camNav, stoneZoomT)
        val treeNavScale = 1f + (camNav.navZoomMultiplier - 1f) * 1.45f
        val treeNavTx = -camNav.navPanX * wPx - camNav.hillDepthFade * 0.44f * wPx
        val treeNavTy = -camNav.navPanY * hPx
        val treeNavAlpha = (1f - camNav.hillDepthFade).safeCoerceIn(0f, 1f)
        val isEagleMinigameActive = state.eagleMinigame.isActive
        val showCentralMeadowLandscape = (state.phase == WorldPhase.ACTIVE_WORLD || state.phase == WorldPhase.ONBOARDING_RAIN_5S) &&
            (camNav.currentScene == WorldScene.CENTRAL_MEADOW || (camNav.isTransitioning && camNav.targetScene == WorldScene.CENTRAL_MEADOW))
        val showCentralMeadowEntities = (state.phase == WorldPhase.ACTIVE_WORLD || state.phase == WorldPhase.ONBOARDING_RAIN_5S) &&
            camNav.currentScene == WorldScene.CENTRAL_MEADOW &&
            !camNav.isTransitioning &&
            entityAlpha > 0.001f &&
            !isEagleMinigameActive &&
            !state.seedPlanting.isActive
        val effectiveCameraPanY = if (showCentralMeadowLandscape || showCentralMeadowEntities) animatedCameraPanY else 0f
        fun worldYToScreenPx(worldNormY: Float): Float =
            hPx * TreeGeometryHelper.worldToScreenNormY(worldNormY, effectiveCameraPanY)

        // Unified Single-World-Space Camera Container: transforms the real sky, meadow, and the
        // SINGLE original KnowledgeTreeCanvas smoothly to focus onto the garden boulder while
        // framing the real Knowledge Tree on the left edge with zero jump and zero exposed borders.
        val stoneWorldLayout = remember(state.treeLevel) {
            CameraTransition.stoneLayoutForLevel(state.treeLevel)
        }
        val stoneWorldCam = CameraTransition.resolveWorldCamera(
            state = stoneSnail.camera,
            canvasSize = Size(wPx, hPx),
            treeLevel = state.treeLevel,
            treeHeightFrac = animatedTreeHeightFrac,
            cameraPanY = effectiveCameraPanY,
            isFreePlay = stoneSnail.isFreePlayMode,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (stoneZoomT > 0.001f) {
                        scaleX = stoneWorldCam.scale
                        scaleY = stoneWorldCam.scale
                        translationX = stoneWorldCam.txPx
                        translationY = stoneWorldCam.tyPx
                        transformOrigin = TransformOrigin(0f, 0f)
                    } else {
                        scaleX = animatedDuelZoom
                        scaleY = animatedDuelZoom
                        translationX = 0f
                        translationY = 0f
                        transformOrigin = TransformOrigin(
                            pivotFractionX = TreeGeometryHelper.TREE_CENTER_X,
                            pivotFractionY = animatedDuelPivotY,
                        )
                    }
                },
        ) {
        // 1. Wide-Angle Portrait Sky + Unified Contiguous Multi-Scene World Backdrop (always full-bleed, zero letterboxing)
        val occupiedLilyPadIds = remember(state.streamMeadow.frogs) {
            state.streamMeadow.occupiedLilyPadIds
        }
        EnvironmentCanvas(
            activeScene = state.activeScene,
            dayNightProgress = state.dayNightProgress,
            weatherProgress = state.weatherProgress,
            cameraPanProgress = state.cameraPanProgress,
            cameraZoom = animatedCameraZoom,
            cameraPanY = effectiveCameraPanY,
            panoramaScale = animatedOverviewScale,
            treeLevel = state.treeLevel,
            cameraNav = camNav,
            rainbowRainRemainingSec = state.rainMelody.rainbowRainRemainingSec,
            skyCloudPartOffset = state.skyParrot.cloudPartOffset,
            parallaxEnabled = isParallaxEnabled,
            windStrength = state.wind.windStrength,
            windDirection = state.wind.windDirection,
            windLevel = com.example.model.WindEngine.effectiveLevel(state.wind),
            occupiedLilyPadIds = occupiedLilyPadIds,
            onDistantThunder = {
                if (state.phase == WorldPhase.ACTIVE_WORLD) {
                    viewModel.audioManager.playDistantThunder()
                }
            },
        )

        // Panorama Overview Scale Container: shrinks Central Meadow world-space entities & tree 1:1 around PANORAMA_PIVOT_Y = 0.86f
        // (strictly 1.0f identity on all satellite scenes so adjacent worlds are 100% untouched).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = animatedOverviewScale
                    scaleY = animatedOverviewScale
                    transformOrigin = TransformOrigin(
                        pivotFractionX = TreeGeometryHelper.TREE_CENTER_X,
                        pivotFractionY = TreeGeometryHelper.PANORAMA_PIVOT_Y,
                    )
                },
        ) {

        // 3. Onboarding Bird Seed Drop & 5s Rain
        if (state.phase == WorldPhase.ONBOARDING_BIRD_SEED) {
            val birdPx = EntityWorldScaleConfig.computeDisplaySizePx(
                baseWorldUnits = EntityWorldScaleConfig.SPARROW,
                cameraZoom = animatedCameraZoom,
                screenHeightPx = hPx,
                depthLane = DepthLane.TREE_LEVEL,
                density = density.density,
            )
            BirdSpritesheetSprite(
                animState = BirdAnimationState.FLYING,
                facingRight = true,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(with(density) { birdPx.toDp() }),
                fallbackContent = {
                    SpeciesSprite2D(
                        species = SpeciesId.SPARROW,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
            )
        }

        // 4. Main Center Meadow Landscape & Knowledge Tree (moves seamlessly with two-way camera trajectories)
        val meadowNowMs = System.currentTimeMillis()
        if (showCentralMeadowLandscape) {
            // Dynamic Meadow Ground Details (zIndex = 1.8f: behind tree/creatures/tokens, 100% touch-through)
            DynamicMeadowGroundLayer(
                treeLevel = state.treeLevel,
                cameraPanY = effectiveCameraPanY,
                hiddenHealth = state.hiddenHealth,
                weatherProgress = state.weatherProgress,
                dayNightProgress = state.dayNightProgress,
                isTreeDead = state.isTreeDead,
                isTreeHiddenForRebirth = state.isTreeHiddenForRebirth,
                isUpperCanopyView = state.treeCameraView == TreeCameraView.UPPER_CANOPY,
                meadowDamagePatches = state.meadowDamagePatches,
                gyroTiltX = tilt.x,
                windStrength = state.wind.windStrength,
                windDirection = state.wind.windDirection,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1.8f)
                    .graphicsLayer {
                        translationX = treeNavTx
                        translationY = treeNavTy
                        scaleX = treeNavScale
                        scaleY = treeNavScale
                        transformOrigin = TransformOrigin(0.5f, TreeGeometryHelper.TREE_GROUND_Y)
                        alpha = treeNavAlpha
                    },
            )

            // Smoothly interpolate child-planted climbing vine growth & wiggle phase (100% touch-through inside KnowledgeTreeCanvas)
            val animatedVineGrowthProgress by animateFloatAsState(
                targetValue = if (state.isVinePlanted) state.vineGrowthProgress.coerceIn(0f, 1f) else 0f,
                animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                label = "world_vine_growth_progress",
            )
            val vineWigglePhase = if (state.vineWiggleSec > 0f && !state.isTreeDead) {
                kotlin.math.sin(state.vineWiggleSec * 22f) * (state.vineWiggleSec.coerceAtMost(0.9f) / 0.9f) * 1.4f
            } else {
                0f
            }

            // Knowledge Tree (zIndex = 3f, behind BACK/TREE_LEVEL/FOREGROUND [0.75..0.91] and in front of FAR_BACK [0.67])
            KnowledgeTreeCanvas(
                stage = state.treeStage,
                treeLevel = state.treeLevel,
                cameraZoom = animatedCameraZoom,
                cameraPanY = effectiveCameraPanY,
                levelUpTrigger = state.treeLevelUpTrigger,
                sproutTrigger = state.treeSproutTrigger,
                leafCount = state.leafCount,
                hiddenHealth = state.hiddenHealth,
                isTreeDead = state.isTreeDead,
                isHiddenForRebirth = state.isTreeHiddenForRebirth,
                bounceTrigger = state.treeBounceTrigger,
                shakeTrigger = state.treeShakeTrigger,
                lightRustleTrigger = state.treeLightRustleTrigger,
                gyroTiltX = tilt.x,
                halfSuckPhase = state.treeHalfSuckPhase,
                isDraggingNumber = isDraggingAnyNumber,
                helperVineActive = state.helperVineSec > 0f,
                dayNightProgress = state.dayNightProgress,
                weatherProgress = state.weatherProgress,
                panoramaScale = animatedOverviewScale,
                isReverseOrderWave = state.isReverseOrderWave,
                heightFractionOverride = animatedTreeHeightFrac,
                treeBarkScars = state.treeBarkScars,
                barkWoodChipParticles = state.barkWoodChipParticles,
                isExitArmed = stoneSnail.isTreeExitArmed && stoneSnail.isFreePlayMode,
                windStrength = state.wind.windStrength,
                windDirection = state.wind.windDirection,
                xpProgress = TreeGeometryHelper.xpProgressInLevel(state.xp, state.treeLevel),
                isRebirthingTree = state.isRebirthingTree,
                isVinePlanted = state.isVinePlanted,
                vineGrowthProgress = animatedVineGrowthProgress,
                vineRootSide = state.vineRootSide,
                vineWigglePhase = vineWigglePhase,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3f)
                    .graphicsLayer {
                        translationX = treeNavTx
                        translationY = treeNavTy
                        scaleX = treeNavScale
                        scaleY = treeNavScale
                        transformOrigin = TransformOrigin(0.5f, TreeGeometryHelper.TREE_GROUND_Y)
                        alpha = treeNavAlpha
                    },
            )

            // Front Tree-Base Grass Tufts, Sprout Clovers, Pebbles & Lv 12–16 Canopy Sunbeams (zIndex = 3.05f, touch-through)
            DynamicMeadowRootForegroundLayer(
                treeLevel = state.treeLevel,
                cameraPanY = effectiveCameraPanY,
                weatherProgress = state.weatherProgress,
                dayNightProgress = state.dayNightProgress,
                isTreeDead = state.isTreeDead,
                isTreeHiddenForRebirth = state.isTreeHiddenForRebirth,
                gyroTiltX = tilt.x,
                windStrength = state.wind.windStrength,
                windDirection = state.wind.windDirection,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3.05f)
                    .graphicsLayer {
                        translationX = treeNavTx
                        translationY = treeNavTy
                        scaleX = treeNavScale
                        scaleY = treeNavScale
                        transformOrigin = TransformOrigin(0.5f, TreeGeometryHelper.TREE_GROUND_Y)
                        alpha = treeNavAlpha
                    },
            )

            // Permanent Natural Faceted Garden Boulder resting beside Knowledge Tree roots across ALL levels 1–16
            // (full size Lv 1–7, smoothly scaled down with tree growth from Lv 8 onward; supports 2-tap Free Play)
            if (!state.isTreeDead &&
                !state.isRebirthingTree &&
                !stoneSnail.isOverlayTakingOverStone
            ) {
                RestingMeadowGardenStone(
                    stoneSnail = stoneSnail,
                    treeLevel = state.treeLevel,
                    cameraPanY = effectiveCameraPanY,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(3.08f)
                        .graphicsLayer {
                            translationX = treeNavTx
                            translationY = treeNavTy
                            scaleX = treeNavScale
                            scaleY = treeNavScale
                            transformOrigin = TransformOrigin(0.5f, TreeGeometryHelper.TREE_GROUND_Y)
                            alpha = treeNavAlpha
                        },
                )

                // Child-friendly 2-tap hitbox strictly below ground numbers/animals/HUD (zIndex = 3.12f)
                // so it never steals touches from numbers or HUD while remaining easy to tap across all Levels 1–16.
                if (showCentralMeadowEntities &&
                    state.phase == WorldPhase.ACTIVE_WORLD &&
                    state.treeCameraView == TreeCameraView.LOWER_ROOT &&
                    !isWorldInputLocked &&
                    !isDraggingAnyItem &&
                    !isPanoramaMode &&
                    stoneSnail.camera.phase == CameraTransition.Phase.MAIN_SCENE
                ) {
                    val stoneAnchorNormX = stoneWorldLayout.anchorNorm.x
                    val stoneAnchorNormY = TreeGeometryHelper.worldToScreenNormY(
                        worldNormY = stoneWorldLayout.anchorNorm.y,
                        cameraPanY = effectiveCameraPanY,
                    )
                    val stoneCenterX = wPx * stoneAnchorNormX
                    val stoneCenterY = hPx * stoneAnchorNormY
                    val visualStoneW = minOf(wPx * 0.165f, hPx * 0.31f) *
                        stoneWorldLayout.restingScale.coerceIn(0.42f, 1.15f)
                    val visualStoneH = visualStoneW * 0.56f
                    val hitW = maxOf(visualStoneW * 1.16f, with(density) { 60.dp.toPx() })
                    val hitH = maxOf(visualStoneH * 1.32f, with(density) { 52.dp.toPx() })
                    val stoneContentDesc = stringResource(R.string.cd_meadow_garden_stone)
                    Box(
                        modifier = Modifier
                            .zIndex(3.12f)
                            .offset {
                                IntOffset(
                                    x = (stoneCenterX - hitW * 0.5f).roundToInt(),
                                    y = (stoneCenterY - hitH * 0.5f).roundToInt(),
                                )
                            }
                            .size(
                                width = with(density) { hitW.toDp() },
                                height = with(density) { hitH.toDp() },
                            )
                            .semantics { contentDescription = stoneContentDesc }
                            .testTag("meadow_garden_stone_hitbox")
                            .pointerInput(state.treeLevel) {
                                detectTapGestures(
                                    onTap = { viewModel.onTapMeadowStone() },
                                )
                            },
                    )
                }
            }

            // Lv 1–3 Macro Foreground Grass Veil (y > 0.85f Home-bar buffer, soft translucent blades, touch-through)
            if (state.treeLevel <= 5 && !isPanoramaMode) {
                MacroForegroundGrassLayer(
                    treeLevel = state.treeLevel,
                    cameraPanY = effectiveCameraPanY,
                    dayNightProgress = state.dayNightProgress,
                    weatherProgress = state.weatherProgress,
                    gyroTiltX = tilt.x,
                    visibilityAlpha = treeNavAlpha * stoneDistractionFade,
                    windStrength = state.wind.windStrength,
                    windDirection = state.wind.windDirection,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(21f),
                )
            }

            // Swirling wind gusts & ambient breeze wisps (touch-through)
            if (state.phase == WorldPhase.ACTIVE_WORLD && !isPanoramaMode) {
                WindGustOverlay(
                    wind = state.wind,
                    cameraPanY = effectiveCameraPanY,
                    dayNightProgress = state.dayNightProgress,
                    visibilityAlpha = treeNavAlpha * stoneDistractionFade,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(24f),
                )
            }

            // Interactive Tree Mushroom Platforms anchored to trunk (zIndex = 3.15f, Lv 6+, only planted mushrooms)
            if (!state.isTreeDead && !state.isTreeHiddenForRebirth && state.treeLevel >= 6) {
                val treeMushroomPlatforms = TreeGeometryHelper.treeMushroomPlatforms(
                    treeLevel = state.treeLevel,
                    aspectRatio = viewportAspectRatio,
                    worldHeightFrac = animatedTreeHeightFrac,
                    cameraZoom = animatedCameraZoom,
                    screenHeightPx = hPx,
                    density = density.density,
                    bounceById = state.mushroomBounceById,
                    growthProgress = state.treeMushroomGrowth,
                    plantedTiers = state.plantedMushroomTiers,
                    growthByTier = state.mushroomGrowthByTier,
                )
                if (treeMushroomPlatforms.isNotEmpty() || state.mushroomSporeParticles.isNotEmpty()) {
                    TreeMushroomPlatformsLayer(
                        platforms = treeMushroomPlatforms,
                        sporeParticles = state.mushroomSporeParticles,
                        cameraPanY = effectiveCameraPanY,
                        screenWidthPx = wPx,
                        screenHeightPx = hPx,
                        gyroTiltX = tilt.x,
                        isRaining = state.weatherProgress > 0.35f,
                        hiddenHealth = state.hiddenHealth,
                        dayNightProgress = state.dayNightProgress,
                        interactionsEnabled = showCentralMeadowEntities &&
                            !isWorldInputLocked &&
                            !isDraggingAnyItem &&
                            !isPanoramaMode,
                        onTapPlatform = { platformId -> viewModel.onTapMushroomPlatform(platformId) },
                        panoramaScale = animatedOverviewScale,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(3.15f)
                            .graphicsLayer {
                                translationX = treeNavTx
                                translationY = treeNavTy
                                scaleX = treeNavScale
                                scaleY = treeNavScale
                                transformOrigin = TransformOrigin(0.5f, TreeGeometryHelper.TREE_GROUND_Y)
                                alpha = treeNavAlpha
                            },
                    )
                }
            }

            // Child-planted Meadow Flowers, Reed Grass, and Dandelions (scaled to tree level, touch-through)
            if (state.plantedMeadowFlora.isNotEmpty() && !state.isTreeHiddenForRebirth) {
                PlantedMeadowFloraLayer(
                    flora = state.plantedMeadowFlora,
                    treeLevel = state.treeLevel,
                    cameraPanY = effectiveCameraPanY,
                    dayNightProgress = state.dayNightProgress,
                    weatherProgress = state.weatherProgress,
                    windStrength = state.wind.windStrength,
                    windDirection = state.wind.windDirection,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(3.12f)
                        .graphicsLayer {
                            translationX = treeNavTx
                            translationY = treeNavTy
                            scaleX = treeNavScale
                            scaleY = treeNavScale
                            transformOrigin = TransformOrigin(0.5f, TreeGeometryHelper.TREE_GROUND_Y)
                            alpha = treeNavAlpha
                        },
                )
            }
        }

        // 4b. Dynamic Entities of Central Meadow (hidden during camera transit, fade out 150ms before pan & fade in 250ms on arrival)
        if (showCentralMeadowEntities) {
            val currentDroppedTokens by rememberUpdatedState(state.droppedTokens)
            val currentFeedRule by rememberUpdatedState(state.currentFeedRule)
            val currentSquirrelDuelActive by rememberUpdatedState(state.squirrelDuel.isActive)
            val meadowMagnetRadiusPx = with(density) {
                (if (state.parentMode == ParentDifficultyMode.GENTLE) 96.dp else 78.dp).toPx()
            }

            // Invisible meadow-wide smart answer magnet fallback (zIndex = 0.35f, below tree hitbox 0.5f and
            // all meadow entities 1f+): if a child taps/drags empty grass near the correct expected number,
            // silently prioritize grabbing that correct number.
            if (!isWorldInputLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(0.35f)
                        .pointerInput(wPx, hPx) {
                            val slop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                viewModel.onUserMeadowInteraction()
                                val worldTouchYPx = TreeGeometryHelper.screenToWorldNormY(
                                    screenNormY = down.position.y / hPx.coerceAtLeast(1f),
                                    cameraPanY = currentCameraPanY,
                                ) * hPx
                                val magnetUid = SmartAnswerMagnet.resolveMeadowTokenTouch(
                                    touchXPx = down.position.x,
                                    touchYPx = worldTouchYPx,
                                    screenWidthPx = wPx,
                                    screenHeightPx = hPx,
                                    tokens = currentDroppedTokens,
                                    feedRule = currentFeedRule,
                                    isSquirrelDuelActive = currentSquirrelDuelActive,
                                    directTokenUid = null,
                                    magnetRadiusPx = meadowMagnetRadiusPx,
                                ) ?: return@awaitEachGesture
                                down.consume()
                                var totalMoved = 0f
                                var hasStartedDrag = false
                                var pendingDx = 0f
                                var pendingDy = 0f
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        if (!change.pressed) {
                                            change.consume()
                                            break
                                        }
                                        val delta = change.positionChange()
                                        if (delta != Offset.Zero) {
                                            change.consume()
                                            totalMoved += delta.getDistance()
                                            if (!hasStartedDrag) {
                                                pendingDx += delta.x
                                                pendingDy += delta.y
                                                if (totalMoved >= slop) {
                                                    hasStartedDrag = true
                                                    viewModel.startDraggingToken(magnetUid)
                                                    viewModel.moveDraggingToken(magnetUid, pendingDx / wPx, pendingDy / hPx)
                                                }
                                            } else {
                                                viewModel.moveDraggingToken(magnetUid, delta.x / wPx, delta.y / hPx)
                                            }
                                        }
                                    }
                                    if (!hasStartedDrag && totalMoved < slop) {
                                        viewModel.onTapToken(magnetUid)
                                    }
                                } finally {
                                    if (hasStartedDrag) {
                                        viewModel.endDraggingToken(magnetUid)
                                    }
                                }
                            }
                        },
                )
            }

            // Tree tap hitbox sits BELOW all 4 grass lanes (zIndex = 0.5f < FAR_BACK = 1f) while visual tree stays at zIndex(3f),
            // and also defers to any nearby correct-answer magnet or meadow token/seed/bag so grass items always win input priority.
            if (!state.isTreeHiddenForRebirth && !isWorldInputLocked) {
                val treeBounds = TreeGeometryHelper.treeTapBounds(
                    stage = state.treeStage,
                    level = state.treeLevel,
                    viewportWidthOverHeight = viewportAspectRatio,
                )
                val currentTreeBounds by rememberUpdatedState(treeBounds)
                val currentMeadowItemPoints by rememberUpdatedState(
                    buildList {
                        state.droppedTokens.forEach { add(it.normX to it.normY) }
                        state.droppedSeeds.forEach { add(it.normX to it.normY) }
                        state.numberBags.forEach { add(it.normX to it.normY) }
                    },
                )
                val treeScreenTopNorm = TreeGeometryHelper.worldToScreenNormY(treeBounds.top, effectiveCameraPanY)
                val currentTreeScreenTopNorm by rememberUpdatedState(treeScreenTopNorm)
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset((wPx * treeBounds.left).roundToInt(), (hPx * treeScreenTopNorm).roundToInt())
                        }
                        .size(
                            width = with(density) { (wPx * treeBounds.width).toDp() },
                            height = with(density) { (hPx * treeBounds.height).toDp() },
                        )
                        .zIndex(0.5f)
                        .pointerInput(wPx, hPx) {
                            val slop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = true)
                                viewModel.onUserMeadowInteraction()
                                val screenX = currentTreeBounds.left * wPx + down.position.x
                                val screenY = currentTreeScreenTopNorm * hPx + down.position.y
                                val worldTapNormY = TreeGeometryHelper.screenToWorldNormY(
                                    screenNormY = screenY / hPx.coerceAtLeast(1f),
                                    cameraPanY = currentCameraPanY,
                                )
                                val magnetUid = SmartAnswerMagnet.resolveMeadowTokenTouch(
                                    touchXPx = screenX,
                                    touchYPx = worldTapNormY * hPx,
                                    screenWidthPx = wPx,
                                    screenHeightPx = hPx,
                                    tokens = currentDroppedTokens,
                                    feedRule = currentFeedRule,
                                    isSquirrelDuelActive = currentSquirrelDuelActive,
                                    directTokenUid = null,
                                    magnetRadiusPx = meadowMagnetRadiusPx,
                                )
                                if (magnetUid != null) {
                                    down.consume()
                                    var totalMoved = 0f
                                    var hasStartedDrag = false
                                    var pendingDx = 0f
                                    var pendingDy = 0f
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: event.changes.firstOrNull()
                                                ?: break
                                            if (!change.pressed) {
                                                change.consume()
                                                break
                                            }
                                            val delta = change.positionChange()
                                            if (delta != Offset.Zero) {
                                                change.consume()
                                                totalMoved += delta.getDistance()
                                                if (!hasStartedDrag) {
                                                    pendingDx += delta.x
                                                    pendingDy += delta.y
                                                    if (totalMoved >= slop) {
                                                        hasStartedDrag = true
                                                        viewModel.startDraggingToken(magnetUid)
                                                        viewModel.moveDraggingToken(magnetUid, pendingDx / wPx, pendingDy / hPx)
                                                    }
                                                } else {
                                                    viewModel.moveDraggingToken(magnetUid, delta.x / wPx, delta.y / hPx)
                                                }
                                            }
                                        }
                                        if (!hasStartedDrag && totalMoved < slop) {
                                            viewModel.onTapToken(magnetUid)
                                        }
                                    } finally {
                                        if (hasStartedDrag) {
                                            viewModel.endDraggingToken(magnetUid)
                                        }
                                    }
                                    return@awaitEachGesture
                                }

                                var totalMoved = 0f
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (!change.pressed) {
                                        if (totalMoved < slop) {
                                            val tapNormX = screenX / wPx.coerceAtLeast(1f)
                                            if (!TreeGeometryHelper.isPointNearAnyMeadowItem(tapNormX, worldTapNormY, currentMeadowItemPoints)) {
                                                viewModel.onTapTree()
                                            }
                                        }
                                        break
                                    }
                                    totalMoved += change.positionChange().getDistance()
                                }
                            }
                        },
                )
            }

            // Falling leaves (green from breeze, light golden-yellow at 69..35 HP, dry withered brown at <=34 HP / dead)
            if (state.fallingLeaves.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(3.3f)
                        .alpha(entityAlpha),
                ) {
                    state.fallingLeaves.forEach { leaf ->
                        val leafColor = when {
                            leaf.isDryBrown -> Color(0xFFA67336)
                            leaf.isYellowed -> Color(0xFFF3C13A)
                            else -> Color(0xFF81C744)
                        }
                        val veinColor = when {
                            leaf.isDryBrown -> Color(0xFF6E4B1F)
                            leaf.isYellowed -> Color(0xFFD98A1C)
                            else -> Color(0xFF558B2F)
                        }
                        val lx = leaf.normX * wPx
                        val ly = worldYToScreenPx(leaf.normY)
                        withTransform({
                            rotate(degrees = leaf.rotationDeg, pivot = Offset(lx, ly))
                        }) {
                            drawOval(
                                color = leafColor.copy(alpha = leaf.alpha),
                                topLeft = Offset(lx - 11f, ly - 6f),
                                size = Size(22f, 12f),
                            )
                            drawLine(
                                color = veinColor.copy(alpha = leaf.alpha * 0.7f),
                                start = Offset(lx - 7f, ly),
                                end = Offset(lx + 7f, ly),
                                strokeWidth = 2f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
            }

            // Chameleon / Gecko perched directly on branch/canopy — tumbles down, bounces on grass, and climbs back on tree shake
            if (!state.isTreeDead && !state.isTreeHiddenForRebirth && state.treeStage.level >= TreeStage.SAPLING.level) {
                val chamRx = state.treeShakeReactions.chameleon
                val (chamX, chamY) = if (chamRx.isActive) {
                    chamRx.normX to chamRx.normY
                } else {
                    TreeGeometryHelper.chameleonAnchor(
                        stage = state.treeStage,
                        level = state.treeLevel,
                        viewportWidthOverHeight = viewportAspectRatio,
                    )
                }
                val chamVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.GECKO,
                    cameraZoom = animatedCameraZoom,
                    screenHeightPx = hPx,
                    depthLane = DepthLane.TREE_LEVEL,
                    density = density.density,
                )
                val chamTouchPx = maxOf(chamVisualPx, minTouchPx52)
                val (chamLeft, chamTop) = EntityWorldScaleConfig.computeTopLeftPx(
                    anchorXPx = wPx * chamX,
                    anchorYPx = worldYToScreenPx(chamY),
                    boxWidthPx = chamTouchPx,
                    boxHeightPx = chamTouchPx,
                    anchor = EntityAnchor.CENTER,
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .zIndex(if (chamRx.isActive) 6.4f else 3.4f)
                        .alpha(entityAlpha)
                        .offset { IntOffset(chamLeft.roundToInt(), chamTop.roundToInt()) }
                        .size(with(density) { chamTouchPx.toDp() })
                        .graphicsLayer {
                            rotationZ = chamRx.rotationDeg
                        }
                        .clickableNoIndication {
                            viewModel.onTapTree()
                            viewModel.audioManager.speak(KnowledgeCatalog.colorNamesVi[state.chameleonColorIdx])
                        }
                        .testTag("chameleon_character"),
                ) {
                    SpeciesSprite2D(
                        species = SpeciesId.CHAMELEON,
                        colorHueIndex = state.chameleonColorIdx,
                        modifier = Modifier.size(with(density) { chamVisualPx.toDp() }),
                    )
                }
            }

            // Tree Nests (Butterfly Eggs Lv 1+, Ant Nest & Beehive Lv 10+ Branch 3B) — Center anchor on TREE_LEVEL
            state.ecosystem.nests.forEach { nest ->
                key("nest_${nest.uid}") {
                    val hiveScale = if (nest.kind == TreeNestKind.BEEHIVE) {
                        EcosystemEngine.beehiveVisualScale(nest)
                    } else {
                        1f
                    }
                    val nestVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                        baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(nest.kind) * hiveScale,
                        cameraZoom = animatedCameraZoom,
                        screenHeightPx = hPx,
                        depthLane = DepthLane.TREE_LEVEL,
                        density = density.density,
                    )
                    val nestTouchPx = maxOf(nestVisualPx, minTouchPx48)
                    val (nestLeft, nestTop) = EntityWorldScaleConfig.computeTopLeftPx(
                        anchorXPx = wPx * nest.normX,
                        anchorYPx = worldYToScreenPx(nest.normY),
                        boxWidthPx = nestTouchPx,
                        boxHeightPx = nestTouchPx,
                        anchor = EntityWorldScaleConfig.anchorFor(nest.kind),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .zIndex(3.38f)
                            .alpha(entityAlpha)
                            .offset { IntOffset(nestLeft.roundToInt(), nestTop.roundToInt()) }
                            .size(with(density) { nestTouchPx.toDp() })
                            .clickableNoIndication { viewModel.onTapTreeNest(nest.uid) }
                            .testTag("tree_nest_${nest.kind.name.lowercase()}_${nest.uid}"),
                    ) {
                        TreeNestSprite(
                            nest = nest,
                            modifier = Modifier.size(with(density) { nestVisualPx.toDp() }),
                        )
                    }
                }
            }

            // Dynamic Sun/Moon soft feathered ground shadows for all ground animals (2 depth tiers: behind tree & front grass)
            MeadowAnimalShadowsLayer(
                behindTreeOnly = true,
                dayNightProgress = state.dayNightProgress,
                weatherProgress = state.weatherProgress,
                cameraZoom = animatedCameraZoom,
                cameraPanY = effectiveCameraPanY,
                treeCameraView = state.treeCameraView,
                entityAlpha = entityAlpha,
                activeFrogs = state.activeFrogs,
                wildSquirrel = state.wildSquirrel,
                tamedSquirrel = state.tamedSquirrel,
                ecosystemCreatures = state.ecosystem.creatures,
                companions = state.companions,
                sparrow = state.ecosystem.sparrow,
                isTreeDead = state.isTreeDead,
                isTreeHiddenForRebirth = state.isTreeHiddenForRebirth,
                modifier = Modifier.zIndex(0.92f),
            )
            MeadowAnimalShadowsLayer(
                behindTreeOnly = false,
                dayNightProgress = state.dayNightProgress,
                weatherProgress = state.weatherProgress,
                cameraZoom = animatedCameraZoom,
                cameraPanY = effectiveCameraPanY,
                treeCameraView = state.treeCameraView,
                entityAlpha = entityAlpha,
                activeFrogs = state.activeFrogs,
                wildSquirrel = state.wildSquirrel,
                tamedSquirrel = state.tamedSquirrel,
                ecosystemCreatures = state.ecosystem.creatures,
                companions = state.companions,
                sparrow = state.ecosystem.sparrow,
                isTreeDead = state.isTreeDead,
                isTreeHiddenForRebirth = state.isTreeHiddenForRebirth,
                modifier = Modifier.zIndex(3.25f),
            )

            // Perched Reward Sparrow delivering bonus seeds (Bottom-Center anchor for exact branch footing, TREE_LEVEL depth)
            state.ecosystem.sparrow?.let { sp ->
                key("sparrow_${sp.uid}") {
                    val isGroundSparrow = sp.isGroundPerchedBehindTree && sp.phase == SparrowPhase.PERCHED
                    val spVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                        baseWorldUnits = EntityWorldScaleConfig.SPARROW,
                        cameraZoom = animatedCameraZoom,
                        screenHeightPx = hPx,
                        depthLane = if (isGroundSparrow) DepthLane.FAR_BACK else DepthLane.TREE_LEVEL,
                        density = density.density,
                    )
                    val spTouchPx = maxOf(spVisualPx, minTouchPx52)
                    val spMushroomBounceNormY = if (sp.perchedMushroomId != null && sp.phase == SparrowPhase.PERCHED) {
                        TreeGeometryHelper.mushroomBounceOffsetNormY(
                            bounceProgress = state.mushroomBounceById[sp.perchedMushroomId] ?: 0f,
                            screenHeightPx = hPx,
                            density = density.density,
                        )
                    } else {
                        0f
                    }
                    val spRenderNormY = sp.normY + (if (isGroundSparrow) sp.subDepthOffsetY else 0f) + spMushroomBounceNormY
                    val (spLeft, spTop) = EntityWorldScaleConfig.computeTopLeftPx(
                        anchorXPx = wPx * sp.normX,
                        anchorYPx = worldYToScreenPx(spRenderNormY),
                        boxWidthPx = spTouchPx,
                        boxHeightPx = spTouchPx,
                        anchor = EntityAnchor.BOTTOM_CENTER,
                    )
                    val spZIndex = if (isGroundSparrow) {
                        MeadowAnimalSeparator.groundAnimalZIndex(
                            depthLane = DepthLane.FAR_BACK,
                            effectiveFootY = DepthLane.FAR_BACK.groundY + sp.subDepthOffsetY,
                            tieBreakerUid = sp.uid,
                        )
                    } else if (sp.perchedMushroomId != null) {
                        3.50f
                    } else {
                        3.46f
                    }
                    val distToTargetPx = hypot((sp.targetX - sp.normX) * wPx, (sp.targetY - sp.normY) * hPx)
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .zIndex(spZIndex)
                            .alpha(entityAlpha)
                            .offset { IntOffset(spLeft.roundToInt(), spTop.roundToInt()) }
                            .size(with(density) { spTouchPx.toDp() })
                            .clickableNoIndication { viewModel.onTapRewardSparrow() }
                            .testTag("reward_sparrow"),
                    ) {
                        RewardSparrowSprite(
                            sparrow = sp,
                            distanceToTargetPx = distToTargetPx,
                            modifier = Modifier.size(with(density) { spVisualPx.toDp() }),
                        )
                    }
                }
            }

            // 5-Stage Ecological Creatures — unified EntityWorldScaleConfig sizing, Bottom-Center/Center anchors,
            // and non-interactive colored-dot LOD for individual insects (ANT/INCHWORM/SNAIL) when cameraZoom <= 1.20f
            state.ecosystem.creatures.forEach { creature ->
                key("eco_${creature.uid}") {
                    val isClimbing = creature.behavior == CreatureBehaviorState.CLIMBING_TRUNK
                    val isOnCanopy = creature.kind == EcosystemCreatureKind.INCHWORM && (
                        creature.behavior == CreatureBehaviorState.ATTACKING_TREE ||
                            creature.behavior == CreatureBehaviorState.COCOONING
                        )
                    val anchor = EntityWorldScaleConfig.anchorFor(
                        creature.kind,
                        isClimbingTrunk = isClimbing,
                        isOnCanopy = isOnCanopy,
                    )
                    val isFlyingEco = creature.kind == EcosystemCreatureKind.WOODPECKER ||
                        creature.kind == EcosystemCreatureKind.EAGLE
                    val effectiveLane = if (isFlyingEco || isClimbing || isOnCanopy) {
                        DepthLane.TREE_LEVEL
                    } else {
                        creature.depthLane
                    }
                    val isGroundEco = !isFlyingEco && !isClimbing && !isOnCanopy
                    val exitProg = if (isGroundEco) creature.forestExitProgress.coerceIn(0f, 1f) else 0f
                    val exitScale = if (exitProg > 0f) EcosystemEngine.forestExitScale(exitProg) else 1f
                    val exitAlpha = if (exitProg > 0f) EcosystemEngine.forestExitAlpha(exitProg) else 1f
                    val creatureRenderY = creature.normY + if (isGroundEco) creature.subDepthOffsetY else 0f
                    val isAtTreeRoot = isGroundEco &&
                        exitProg <= 0f &&
                        effectiveLane != DepthLane.FAR_BACK &&
                        effectiveLane != DepthLane.BACK &&
                        creature.normY <= TreeGeometryHelper.TREE_GROUND_Y + 0.025f
                    val creatureZ = when {
                        exitProg > 0f -> 0.96f - exitProg * 0.10f
                        creature.kind == EcosystemCreatureKind.EAGLE -> 3.52f
                        creature.kind == EcosystemCreatureKind.WOODPECKER || isClimbing || isOnCanopy -> 3.44f
                        else -> MeadowAnimalSeparator.groundAnimalZIndex(
                            depthLane = effectiveLane,
                            effectiveFootY = creatureRenderY,
                            isAtTreeRoot = isAtTreeRoot,
                            tieBreakerUid = creature.uid,
                        )
                    }
                    val useInsectLod = EntityWorldScaleConfig.shouldUseInsectLod(
                        kind = creature.kind,
                        cameraZoom = animatedCameraZoom,
                        treeCameraView = state.treeCameraView,
                    )

                    if (useInsectLod) {
                        val entityKey = EntityWorldScaleConfig.entityKeyFor(creature.kind)
                        val dotDp = EntityWorldScaleConfig.computeInsectLodDotDp(
                            entity = entityKey,
                            cameraZoom = animatedCameraZoom,
                            depthScaleFactor = effectiveLane.scaleFactor,
                        ).dp * exitScale
                        val canvasBoxDp = dotDp + 4.dp
                        val canvasBoxPx = with(density) { canvasBoxDp.toPx() }
                        val (leftPx, topPx) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = wPx * creature.normX,
                            anchorYPx = worldYToScreenPx(creatureRenderY),
                            boxWidthPx = canvasBoxPx,
                            boxHeightPx = canvasBoxPx,
                            anchor = anchor,
                        )
                        // Zero pointerInput / clickable -> touches & drags pass straight through!
                        InsectLodDot(
                            entityKey = entityKey,
                            dotDiameter = dotDp,
                            seedPhase = (creature.uid % 17L) * 0.42f,
                            modifier = Modifier
                                .zIndex(creatureZ)
                                .alpha(entityAlpha * exitAlpha)
                                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                                .size(canvasBoxDp)
                                .testTag("eco_lod_${creature.kind.name.lowercase()}_${creature.uid}"),
                        )
                    } else {
                        val ecoBugMult = if (EntityWorldScaleConfig.isLodInsect(creature.kind)) {
                            state.parentMode.tuning.bugSizeMultiplier
                        } else {
                            1f
                        }
                        val baseUnits = EntityWorldScaleConfig.baseWorldUnitsFor(creature.kind)
                        val visualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                            baseWorldUnits = baseUnits,
                            cameraZoom = animatedCameraZoom,
                            screenHeightPx = hPx,
                            depthLane = effectiveLane,
                            density = density.density,
                        ) * ecoBugMult * exitScale
                        val touchPx = if (exitProg > 0f) {
                            visualPx
                        } else {
                            EntityWorldScaleConfig.computeHitboxSizePx(
                                visualPx = visualPx,
                                baseWorldUnits = baseUnits,
                                density = density.density,
                            )
                        }
                        val anchorXPx = if (creature.kind == EcosystemCreatureKind.WOODPECKER &&
                            creature.behavior == CreatureBehaviorState.ATTACKING_TREE
                        ) {
                            TreeGeometryHelper.computeWoodpeckerBarkAnchorXPx(
                                screenWidthPx = wPx,
                                screenHeightPx = hPx,
                                treeLevel = state.treeLevel,
                                cameraZoom = animatedCameraZoom,
                                isLeftSide = creature.isLeftSideOfTree,
                                visualSizePx = visualPx,
                                heightFraction = animatedTreeHeightFrac,
                            )
                        } else {
                            wPx * creature.normX
                        }
                        val (leftPx, topPx) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = anchorXPx,
                            anchorYPx = worldYToScreenPx(creatureRenderY),
                            boxWidthPx = touchPx,
                            boxHeightPx = touchPx,
                            anchor = anchor,
                        )
                        val skipHorizontalFlip = creature.kind == EcosystemCreatureKind.INCHWORM && (
                            isClimbing || creature.behavior == CreatureBehaviorState.COCOONING
                            )

                        Box(
                            contentAlignment = if (anchor == EntityAnchor.BOTTOM_CENTER) Alignment.BottomCenter else Alignment.Center,
                            modifier = Modifier
                                .zIndex(creatureZ)
                                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                                .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                                .size(with(density) { touchPx.toDp() })
                                .graphicsLayer {
                                    alpha = entityAlpha * exitAlpha
                                    clip = false
                                }
                                .pointerInput(creature.uid) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = true)
                                        down.consume()
                                        viewModel.onTapEcosystemCreature(creature.uid)
                                    }
                                }
                                .testTag("eco_${creature.kind.name.lowercase()}_${creature.uid}"),
                        ) {
                            if (creature.kind == EcosystemCreatureKind.WOODPECKER) {
                                val woodpeckerMode = when (creature.behavior) {
                                    CreatureBehaviorState.APPROACHING_TREE,
                                    CreatureBehaviorState.FLEEING,
                                    -> WoodpeckerTargetMode.FLYING
                                    CreatureBehaviorState.ATTACKING_TREE -> if (isDuelActive) {
                                        WoodpeckerTargetMode.STOPPED
                                    } else {
                                        WoodpeckerTargetMode.KNOCKING
                                    }
                                    else -> WoodpeckerTargetMode.STOPPED
                                }
                                WoodpeckerSpritesheetSprite(
                                    targetMode = woodpeckerMode,
                                    facingRight = creature.facingRight,
                                    modifier = Modifier.size(with(density) { visualPx.toDp() }),
                                    fallbackContent = {
                                        EcosystemCreatureSprite(
                                            creature = creature,
                                            modifier = Modifier
                                                .size(with(density) { visualPx.toDp() })
                                                .graphicsLayer {
                                                    scaleX = if (creature.facingRight) 1f else -1f
                                                },
                                        )
                                    },
                                )
                            } else if (creature.kind == EcosystemCreatureKind.WILD_BOAR) {
                                val boarMode = when (creature.behavior) {
                                    CreatureBehaviorState.ATTACKING_TREE -> if (isDuelActive) {
                                        BoarTargetMode.STOPPED
                                    } else {
                                        BoarTargetMode.ATTACKING
                                    }
                                    CreatureBehaviorState.FLEEING -> BoarTargetMode.FLEEING
                                    else -> BoarTargetMode.WALKING
                                }
                                val boarExitReq = EcosystemManifestSpriteResolver.resolveRequest(
                                    kind = creature.kind,
                                    behavior = creature.behavior,
                                    forestExitProgress = exitProg,
                                    animate = !isDuelActive,
                                    isAgitated = creature.isAgitated,
                                )
                                val legacyBoarFallback: @Composable () -> Unit = {
                                    BoarSpritesheetSprite(
                                        targetMode = boarMode,
                                        facingRight = creature.facingRight,
                                        modifier = Modifier.size(with(density) { visualPx.toDp() }),
                                        fallbackContent = {
                                            EcosystemCreatureSprite(
                                                creature = creature,
                                                modifier = Modifier
                                                    .size(with(density) { visualPx.toDp() })
                                                    .graphicsLayer {
                                                        clip = false
                                                        scaleX = if (creature.facingRight) 1f else -1f
                                                    },
                                            )
                                        },
                                    )
                                }
                                if (boarExitReq != null) {
                                    ManifestAnimalSprite(
                                        animalId = boarExitReq.animalId,
                                        state = boarExitReq.state,
                                        faceRight = creature.facingRight,
                                        animate = !isDuelActive,
                                        speedMultiplier = boarExitReq.speedMultiplier,
                                        fallbackState = boarExitReq.fallbackState,
                                        modifier = Modifier.size(with(density) { visualPx.toDp() }),
                                        fallbackContent = legacyBoarFallback,
                                    )
                                } else {
                                    legacyBoarFallback()
                                }
                            } else {
                                EcosystemCreatureSprite(
                                    creature = creature,
                                    modifier = Modifier
                                        .size(with(density) { visualPx.toDp() })
                                        .graphicsLayer {
                                            clip = false
                                            scaleX = if (skipHorizontalFlip || creature.facingRight) 1f else -1f
                                        },
                                )
                            }
                        }
                    }
                }
            }

            // Tamed Green Woodpecker guardian perched flush on the left trunk base — intercepts 50% of incoming ants (requires spelling GÕ KIẾN)
            if (state.hasTamedGreenWoodpecker && !state.isTreeDead && !state.isTreeHiddenForRebirth) {
                val guardY = TreeGeometryHelper.TREE_GROUND_Y + 0.004f
                val guardVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.WOODPECKER,
                    cameraZoom = animatedCameraZoom,
                    screenHeightPx = hPx,
                    depthLane = DepthLane.TREE_LEVEL,
                    density = density.density,
                )
                val guardAnchorXPx = TreeGeometryHelper.computeWoodpeckerBarkAnchorXPx(
                    screenWidthPx = wPx,
                    screenHeightPx = hPx,
                    treeLevel = state.treeLevel,
                    cameraZoom = animatedCameraZoom,
                    isLeftSide = true,
                    visualSizePx = guardVisualPx,
                    heightFraction = animatedTreeHeightFrac,
                )
                val guardTouchPx = maxOf(guardVisualPx, minTouchPx52)
                val (guardLeft, guardTop) = EntityWorldScaleConfig.computeTopLeftPx(
                    anchorXPx = guardAnchorXPx,
                    anchorYPx = worldYToScreenPx(guardY),
                    boxWidthPx = guardTouchPx,
                    boxHeightPx = guardTouchPx,
                    anchor = EntityAnchor.BOTTOM_CENTER,
                )
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .zIndex(3.42f)
                        .offset { IntOffset(guardLeft.roundToInt(), guardTop.roundToInt()) }
                        .size(with(density) { guardTouchPx.toDp() })
                        .graphicsLayer {
                            alpha = entityAlpha
                            clip = false
                        }
                        .clickableNoIndication { viewModel.onTapTamedGreenWoodpecker() }
                        .testTag("tamed_green_woodpecker"),
                ) {
                    TamedGreenWoodpeckerSprite(
                        peckPulse = state.ecosystem.greenWoodpeckerPeckPulse,
                        modifier = Modifier.size(with(density) { guardVisualPx.toDp() }),
                    )
                }
            }

            // Brown square digging pixel bursts emitted when ants burrow into the roots
            if (state.dirtDigParticles.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(3.55f)
                        .alpha(entityAlpha),
                ) {
                    state.dirtDigParticles.forEach { p ->
                        val alpha = (1f - (p.lifeSec / p.maxLifeSec)).coerceIn(0f, 1f)
                        val pxSize = with(density) { p.sizeDp.dp.toPx() }
                        val dirtColor = when (p.shadeIndex % 3) {
                            0 -> Color(0xFF5D3A1A)
                            1 -> Color(0xFF7B4C25)
                            else -> Color(0xFF3E2410)
                        }
                        drawRect(
                            color = dirtColor.copy(alpha = alpha),
                            topLeft = Offset(
                                p.normX * size.width - pxSize * 0.5f,
                                TreeGeometryHelper.worldToScreenNormY(p.normY, effectiveCameraPanY) * size.height - pxSize * 0.5f,
                            ),
                            size = Size(pxSize, pxSize),
                        )
                    }
                }
            }

            // Night Owl perched right inside the upper tree crown at Level 7+ — startles & flies off, then glides back on tree shake
            if (
                !state.isTreeDead &&
                !state.isTreeHiddenForRebirth &&
                state.dayNightProgress > 0.55f &&
                EcosystemEngine.isNightOwlUnlockedForLevel(state.treeLevel)
            ) {
                val owlRx = state.treeShakeReactions.owl
                val (owlX, owlY) = if (owlRx.isActive) {
                    owlRx.normX to owlRx.normY
                } else {
                    TreeGeometryHelper.owlAnchor(
                        stage = state.treeStage,
                        level = state.treeLevel,
                        viewportWidthOverHeight = viewportAspectRatio,
                    )
                }
                val owlVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.OWL),
                    cameraZoom = animatedCameraZoom,
                    screenHeightPx = hPx,
                    depthLane = DepthLane.TREE_LEVEL,
                    density = density.density,
                )
                val owlTouchPx = maxOf(owlVisualPx, minTouchPx52)
                val (owlLeft, owlTop) = EntityWorldScaleConfig.computeTopLeftPx(
                    anchorXPx = wPx * owlX,
                    anchorYPx = worldYToScreenPx(owlY),
                    boxWidthPx = owlTouchPx,
                    boxHeightPx = owlTouchPx,
                    anchor = EntityAnchor.CENTER,
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .zIndex(if (owlRx.isActive) 6.5f else 3.4f)
                        .alpha(entityAlpha)
                        .offset { IntOffset(owlLeft.roundToInt(), owlTop.roundToInt()) }
                        .size(with(density) { owlTouchPx.toDp() })
                        .graphicsLayer {
                            rotationZ = owlRx.rotationDeg
                            scaleX = if (owlRx.isActive && !owlRx.facingRight) -1f else 1f
                        }
                        .clickableNoIndication { viewModel.audioManager.playSpeciesFeedback(SpeciesId.OWL) }
                        .testTag("night_owl_character"),
                ) {
                    SpeciesSprite2D(
                        species = SpeciesId.OWL,
                        modifier = Modifier.size(with(density) { owlVisualPx.toDp() }),
                    )
                }
            }

            // Dislodged trunk/canopy critters tumbling down to the meadow grass after a tree shake
            if (!state.isTreeDead && !state.isTreeHiddenForRebirth && state.treeShakeReactions.fallingCritters.isNotEmpty()) {
                state.treeShakeReactions.fallingCritters.forEach { critter ->
                    key("shaken_critter_${critter.uid}") {
                        val critterVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                            baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(critter.species),
                            cameraZoom = animatedCameraZoom,
                            screenHeightPx = hPx,
                            depthLane = DepthLane.TREE_LEVEL,
                            density = density.density,
                        )
                        val (cLeft, cTop) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = wPx * critter.normX,
                            anchorYPx = worldYToScreenPx(critter.normY),
                            boxWidthPx = critterVisualPx,
                            boxHeightPx = critterVisualPx,
                            anchor = EntityAnchor.CENTER,
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .zIndex(6.3f)
                                .offset { IntOffset(cLeft.roundToInt(), cTop.roundToInt()) }
                                .size(with(density) { critterVisualPx.toDp() })
                                .graphicsLayer {
                                    rotationZ = critter.rotationDeg
                                    alpha = entityAlpha * critter.alpha
                                },
                        ) {
                            SpeciesSprite2D(
                                species = critter.species,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            // Tamed Squirrel: rests on tree (`ontree.png` + breathing), runs on trunk (`run.png` 2x2 @ 20 FPS), hops across grass (`Jump.png` 2x2 @ 20 FPS), carrying numbers in its mouth!
            state.tamedSquirrel?.let { ts ->
                if (!state.isTreeDead && !state.isTreeHiddenForRebirth) {
                    val sqRx = state.treeShakeReactions.squirrel
                    if (sqRx.isActive) {
                        val rxVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                            baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SQUIRREL) * 1.15f,
                            cameraZoom = animatedCameraZoom,
                            screenHeightPx = hPx,
                            depthLane = DepthLane.TREE_LEVEL,
                            density = density.density,
                        )
                        val rxTouchPx = maxOf(rxVisualPx, minTouchPx52)
                        val (rxLeft, rxTop) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = wPx * sqRx.normX,
                            anchorYPx = worldYToScreenPx(sqRx.normY),
                            boxWidthPx = rxTouchPx,
                            boxHeightPx = rxTouchPx,
                            anchor = EntityAnchor.CENTER,
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .zIndex(6.45f)
                                .offset { IntOffset(rxLeft.roundToInt(), rxTop.roundToInt()) }
                                .size(with(density) { rxTouchPx.toDp() })
                                .graphicsLayer {
                                    alpha = entityAlpha
                                    rotationZ = sqRx.rotationDeg
                                    clip = false
                                }
                                .clickableNoIndication { viewModel.onTapTamedSquirrel() }
                                .testTag("tamed_squirrel_shake_reaction"),
                        ) {
                            SquirrelSpritesheetSprite(
                                animState = if (sqRx.phase == TreeCritterShakePhase.CLIMBING_BACK) {
                                    SquirrelAnimationState.CLIMB_TRUNK
                                } else {
                                    SquirrelAnimationState.JUMP_GRASS
                                },
                                facingRight = sqRx.facingRight,
                                isMoving = true,
                                anchorBottomCenter = false,
                                modifier = Modifier.size(with(density) { rxVisualPx.toDp() }),
                            )
                        }
                    } else if (ts.phase == TamedSquirrelPhase.PEEKING_IN_CANOPY) {
                        val headVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                            baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SQUIRREL) * 1.38f,
                            cameraZoom = animatedCameraZoom,
                            screenHeightPx = hPx,
                            depthLane = DepthLane.TREE_LEVEL,
                            density = density.density,
                        )
                        val headTouchPx = maxOf(headVisualPx, minTouchPx52)
                        val (headLeft, headTop) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = wPx * ts.normX,
                            anchorYPx = worldYToScreenPx(ts.normY),
                            boxWidthPx = headTouchPx,
                            boxHeightPx = headTouchPx,
                            anchor = EntityAnchor.CENTER,
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .zIndex(3.48f)
                                .offset { IntOffset(headLeft.roundToInt(), headTop.roundToInt()) }
                                .size(with(density) { headTouchPx.toDp() })
                                .graphicsLayer {
                                    alpha = entityAlpha
                                    clip = false
                                }
                                .clickableNoIndication { viewModel.onTapTamedSquirrel() }
                                .testTag("tamed_squirrel_canopy_head"),
                        ) {
                            SquirrelSpritesheetSprite(
                                animState = SquirrelAnimationState.ON_TREE,
                                facingRight = ts.facingRight,
                                isMoving = false,
                                peekPulse = ts.peekPulse,
                                anchorBottomCenter = false,
                                modifier = Modifier.size(with(density) { headVisualPx.toDp() }),
                                fallbackContent = {
                                    TamedSquirrelCanopyHead(
                                        peekPulse = ts.peekPulse,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                },
                            )
                        }
                    } else {
                        val isClimbingTrunk = ts.phase == TamedSquirrelPhase.CLIMBING_DOWN_TRUNK ||
                            ts.phase == TamedSquirrelPhase.CLIMBING_UP_TRUNK
                        val tsDepthFactor = SquirrelEngine.visualScale(ts)
                        val runVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                            baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SQUIRREL),
                            cameraZoom = animatedCameraZoom,
                            screenHeightPx = hPx,
                            depthScaleFactor = tsDepthFactor,
                            density = density.density,
                        )
                        val runVisualDp = with(density) { runVisualPx.toDp() }
                        val runTouchPx = maxOf(runVisualPx, minTouchPx52)
                        val tsRenderNormY = ts.normY + if (isClimbingTrunk) 0f else ts.subDepthOffsetY
                        val (runLeft, runTop) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = wPx * ts.normX,
                            anchorYPx = worldYToScreenPx(tsRenderNormY),
                            boxWidthPx = runTouchPx,
                            boxHeightPx = runTouchPx,
                            anchor = if (isClimbingTrunk) EntityAnchor.CENTER else EntityAnchor.BOTTOM_CENTER,
                        )
                        val tamedRenderLane = if (ts.isHopping && ts.hopStartLane.zTier > ts.depthLane.zTier) {
                            ts.hopStartLane
                        } else {
                            ts.depthLane
                        }
                        val tamedZIndex = if (isClimbingTrunk) {
                            3.48f
                        } else {
                            MeadowAnimalSeparator.groundAnimalZIndex(
                                depthLane = tamedRenderLane,
                                effectiveFootY = tamedRenderLane.groundY + ts.subDepthOffsetY,
                                isAirborneHopping = ts.isHopping,
                                isAtTreeRoot = !ts.isHopping &&
                                    tamedRenderLane != DepthLane.FAR_BACK &&
                                    tamedRenderLane != DepthLane.BACK &&
                                    ts.normY <= TreeGeometryHelper.TREE_GROUND_Y + 0.025f,
                                tieBreakerUid = Long.MAX_VALUE - 1L,
                            )
                        }
                        val hopStretch = if (!isClimbingTrunk && ts.isHopping) {
                            1f + 0.08f * sin(ts.hopProgress * PI.toFloat())
                        } else {
                            1f
                        }
                        Box(
                            contentAlignment = if (isClimbingTrunk) Alignment.Center else Alignment.BottomCenter,
                            modifier = Modifier
                                .zIndex(tamedZIndex)
                                .offset { IntOffset(runLeft.roundToInt(), runTop.roundToInt()) }
                                .size(with(density) { runTouchPx.toDp() })
                                .graphicsLayer {
                                    alpha = entityAlpha
                                    clip = false
                                }
                                .clickableNoIndication { viewModel.onTapTamedSquirrel() }
                                .testTag("tamed_squirrel_runner"),
                        ) {
                            Canvas(modifier = Modifier.size(runVisualDp.coerceAtLeast(36.dp))) {
                                drawCircle(
                                    color = Color(0x44FFD54F),
                                    radius = size.minDimension * 0.45f,
                                )
                                drawCircle(
                                    color = Color(0xFFFFB300),
                                    radius = size.minDimension * 0.45f,
                                    style = Stroke(width = 3.2f),
                                )
                            }
                            SquirrelSpritesheetSprite(
                                animState = if (isClimbingTrunk) {
                                    SquirrelAnimationState.CLIMB_TRUNK
                                } else {
                                    SquirrelAnimationState.JUMP_GRASS
                                },
                                facingRight = ts.facingRight,
                                isMoving = isClimbingTrunk || ts.isHopping,
                                hopProgress = if (!isClimbingTrunk && ts.isHopping) ts.hopProgress else null,
                                bodyTiltDeg = ts.bodyTiltDeg,
                                hopStretchY = hopStretch,
                                anchorBottomCenter = !isClimbingTrunk,
                                carryingNumberValue = ts.carryingNumberValue,
                                carryingColorIndex = ts.carryingColorIndex,
                                modifier = Modifier.size(runVisualDp),
                            )
                        }
                    }
                }
            }

            // Wild Thief Squirrel (Lv 7+, hops on grass via `Jump.png` 2x2 @ 20 FPS, holds stolen number in its mouth) & Angry Minigame Squirrel (>3 consecutive taps)
            state.wildSquirrel?.let { ws ->
                if (!state.isTreeHiddenForRebirth) {
                    key("wild_squirrel_${ws.uid}") {
                        val wsExitProg = ws.forestExitProgress.coerceIn(0f, 1f)
                        val wsExitScale = if (wsExitProg > 0f) SquirrelEngine.forestExitScale(wsExitProg) else 1f
                        val wsExitAlpha = if (wsExitProg > 0f) SquirrelEngine.forestExitAlpha(wsExitProg) else 1f
                        val wsDepthFactor = SquirrelEngine.visualScale(ws)
                        val wsVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                            baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.SQUIRREL),
                            cameraZoom = animatedCameraZoom,
                            screenHeightPx = hPx,
                            depthScaleFactor = wsDepthFactor,
                            density = density.density,
                        ) * wsExitScale
                        val wsVisualDp = with(density) { wsVisualPx.toDp() }
                        val wsTouchPx = if (wsExitProg > 0f) wsVisualPx else maxOf(wsVisualPx, minTouchPx52)
                        val wsRenderNormY = ws.normY + ws.subDepthOffsetY
                        val (wsLeft, wsTop) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = wPx * ws.normX,
                            anchorYPx = worldYToScreenPx(wsRenderNormY),
                            boxWidthPx = wsTouchPx,
                            boxHeightPx = wsTouchPx,
                            anchor = EntityAnchor.BOTTOM_CENTER,
                        )
                        val wsRenderLane = if (ws.isHopping && ws.hopStartLane.zTier > ws.depthLane.zTier) {
                            ws.hopStartLane
                        } else {
                            ws.depthLane
                        }
                        val wsZIndex = if (wsExitProg > 0f) {
                            0.96f - wsExitProg * 0.10f
                        } else {
                            MeadowAnimalSeparator.groundAnimalZIndex(
                                depthLane = wsRenderLane,
                                effectiveFootY = wsRenderLane.groundY + ws.subDepthOffsetY,
                                isAirborneHopping = ws.isHopping,
                                tieBreakerUid = ws.uid,
                            )
                        }
                        val wsHopStretch = if (ws.isHopping) {
                            1f + 0.08f * sin(ws.hopProgress * PI.toFloat())
                        } else {
                            1f
                        }
                        val wsHopPitch = if (ws.isHopping) {
                            val pitchSign = if (ws.facingRight) 1f else -1f
                            (-7f + 13f * ws.hopProgress) * pitchSign
                        } else {
                            0f
                        }
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .zIndex(wsZIndex)
                                .offset { IntOffset(wsLeft.roundToInt(), wsTop.roundToInt()) }
                                .size(with(density) { wsTouchPx.toDp() })
                                .graphicsLayer {
                                    alpha = entityAlpha * wsExitAlpha
                                    clip = false
                                }
                                .pointerInput(ws.uid) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = true)
                                        down.consume()
                                        viewModel.onTapWildSquirrel()
                                    }
                                }
                                .testTag(if (ws.isAngry) "angry_squirrel" else "wild_squirrel"),
                        ) {
                            if (ws.isAngry) {
                                Canvas(modifier = Modifier.size(wsVisualDp.coerceAtLeast(42.dp))) {
                                    drawCircle(
                                        color = Color(0x55FF3B30),
                                        radius = size.minDimension * 0.47f,
                                    )
                                    drawCircle(
                                        color = Color(0xFFFF3B30),
                                        radius = size.minDimension * 0.47f,
                                        style = Stroke(width = 5.5f),
                                    )
                                }
                            }
                            SquirrelSpritesheetSprite(
                                animState = SquirrelAnimationState.JUMP_GRASS,
                                facingRight = ws.facingRight,
                                isMoving = ws.isHopping,
                                hopProgress = if (ws.isHopping) ws.hopProgress else null,
                                isAngry = ws.isAngry,
                                bodyTiltDeg = wsHopPitch,
                                hopStretchY = wsHopStretch,
                                anchorBottomCenter = true,
                                carryingNumberValue = ws.carryingNumberValue,
                                carryingColorIndex = ws.carryingColorIndex,
                                modifier = Modifier.size(wsVisualDp),
                            )
                        }
                    }
                }
            }

            // Rain Knowledge Mushroom at root (Bottom-Center anchor on TREE_LEVEL)
            if (state.mushroomVisible) {
                val mushVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.KNOWLEDGE_MUSHROOM),
                    cameraZoom = animatedCameraZoom,
                    screenHeightPx = hPx,
                    depthLane = DepthLane.TREE_LEVEL,
                    density = density.density,
                )
                val mushTouchPx = maxOf(mushVisualPx, minTouchPx48)
                val (mushLeft, mushTop) = EntityWorldScaleConfig.computeTopLeftPx(
                    anchorXPx = wPx * 0.39f,
                    anchorYPx = worldYToScreenPx(TreeGeometryHelper.TREE_GROUND_Y + 0.012f),
                    boxWidthPx = mushTouchPx,
                    boxHeightPx = mushTouchPx,
                    anchor = EntityAnchor.BOTTOM_CENTER,
                )
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .zIndex(3.35f)
                        .alpha(entityAlpha)
                        .offset { IntOffset(mushLeft.roundToInt(), mushTop.roundToInt()) }
                        .size(with(density) { mushTouchPx.toDp() })
                        .clickableNoIndication { viewModel.onTapMushroom() }
                        .testTag("knowledge_mushroom"),
                ) {
                    SpeciesSprite2D(
                        species = SpeciesId.KNOWLEDGE_MUSHROOM,
                        modifier = Modifier.size(with(density) { mushVisualPx.toDp() }),
                    )
                }
            }

            // Falling fruits, seeds, and dropped numbers/letters rendered in stable keyed lists with zIndex depth ordering
            state.fallingFruits.forEach { fruit ->
                key(fruit.uid) {
                    FallingFruitMeadowItem(
                        fruit = fruit,
                        wPx = wPx,
                        hPx = hPx,
                        cameraPanY = effectiveCameraPanY,
                        zIndex = fruit.targetLane.zIndexValue(),
                        alpha = entityAlpha,
                        parentMode = state.parentMode,
                        dayNightProgress = state.dayNightProgress,
                    )
                }
            }

            state.droppedSeeds.forEach { seed ->
                key(seed.uid) {
                    DroppedSeedMeadowItem(
                        seed = seed,
                        wPx = wPx,
                        hPx = hPx,
                        cameraPanY = effectiveCameraPanY,
                        zIndex = if (seed.isDragging) 25f else seed.depthLane.zIndexValue(),
                        alpha = entityAlpha,
                        onTap = { viewModel.onTapDroppedSeed(seed.uid) },
                        onDragStart = { viewModel.startDraggingSeed(seed.uid) },
                        onDragMove = { dx, dy -> viewModel.moveDraggingSeed(seed.uid, dx / wPx, dy / hPx) },
                        onDragEnd = { viewModel.endDraggingSeed(seed.uid) },
                    )
                }
            }

            val difficultyTuning = state.parentMode.tuning
            state.droppedTokens.forEach { token ->
                key(token.uid) {
                    DroppedTokenMeadowItem(
                        token = token,
                        wPx = wPx,
                        hPx = hPx,
                        cameraPanY = effectiveCameraPanY,
                        nowMs = meadowNowMs,
                        zIndex = when {
                            token.isAutoFeedingToTree -> 27f
                            token.isDragging -> 25f
                            else -> token.depthLane.zIndexValue()
                        },
                        alpha = entityAlpha,
                        parentMode = state.parentMode,
                        dayNightProgress = state.dayNightProgress,
                        isHintHighlighted = token.uid == (state.gentleHaloTokenUid ?: state.gentleHintTokenUid),
                        forceCountingDots = difficultyTuning.alwaysShowCountingDots && token.isNumber && token.numberValue in 1..10,
                        resolveTargetUid = { screenX, screenY ->
                            if (state.parentMode == ParentDifficultyMode.GENTLE && token.isNumber) {
                                // Direct taps on numbers in Gentle mode resolve to that exact number so wrong-number taps gently wobble & highlight the smallest
                                token.uid
                            } else {
                                val worldTouchYPx = TreeGeometryHelper.screenToWorldNormY(
                                    screenNormY = screenY / hPx.coerceAtLeast(1f),
                                    cameraPanY = currentCameraPanY,
                                ) * hPx
                                SmartAnswerMagnet.resolveMeadowTokenTouch(
                                    touchXPx = screenX,
                                    touchYPx = worldTouchYPx,
                                    screenWidthPx = wPx,
                                    screenHeightPx = hPx,
                                    tokens = currentDroppedTokens,
                                    feedRule = currentFeedRule,
                                    isSquirrelDuelActive = currentSquirrelDuelActive,
                                    directTokenUid = token.uid,
                                    magnetRadiusPx = meadowMagnetRadiusPx,
                                ) ?: token.uid
                            }
                        },
                        onPointerDown = { viewModel.onUserMeadowInteraction() },
                        onTapUid = { uid -> viewModel.onTapToken(uid) },
                        onDragStartUid = { uid -> viewModel.startDraggingToken(uid) },
                        onDragMoveUid = { uid, dx, dy -> viewModel.moveDraggingToken(uid, dx / wPx, dy / hPx) },
                        onDragEndUid = { uid -> viewModel.endDraggingToken(uid) },
                    )
                }
            }

            // Gentle Parent Mode comic-book waving callout pointing at the smallest number after 2.0s idle
            val hintedToken = state.gentleHintTokenUid?.let { hintUid ->
                state.droppedTokens.find { it.uid == hintUid && it.isNumber && !it.isBusyInMotion }
            }
            if (hintedToken != null) {
                GentleHintComicCallout(
                    numberValue = hintedToken.numberValue,
                    modifier = Modifier
                        .zIndex(28f)
                        .alpha(entityAlpha)
                        .offset {
                            val bubbleW = 176.dp.toPx()
                            val bubbleH = 68.dp.toPx()
                            val tokenHeightOffset = if (state.parentMode == ParentDifficultyMode.GENTLE) 54.dp.toPx() else 28.dp.toPx()
                            val xPx = (hintedToken.normX * wPx - bubbleW / 2f)
                                .roundToInt()
                                .coerceIn(8, (wPx - bubbleW - 8f).roundToInt().coerceAtLeast(8))
                            val yPx = (worldYToScreenPx(hintedToken.normY) - bubbleH - tokenHeightOffset)
                                .roundToInt()
                                .coerceAtLeast(16)
                            IntOffset(xPx, yPx)
                        },
                )
            }

            // 10-Bug Reward Bags earned from winning Frog Duel Mini-Game
            state.numberBags.forEach { bag ->
                key(bag.uid) {
                    NumberBagMeadowItem(
                        bag = bag,
                        wPx = wPx,
                        hPx = hPx,
                        cameraPanY = effectiveCameraPanY,
                        zIndex = if (bag.isDragging) 26f else bag.depthLane.zIndexValue() + 0.4f,
                        alpha = entityAlpha,
                        onTap = { viewModel.onTapBag(bag.uid) },
                        onDragStart = { viewModel.startDraggingBag(bag.uid) },
                        onDragMove = { dx, dy -> viewModel.moveDraggingBag(bag.uid, dx / wPx, dy / hPx) },
                        onDragEnd = { viewModel.endDraggingBag(bag.uid) },
                    )
                }
            }

            // Summoned Companions (EntityWorldScaleConfig with Bottom-Center for ground / Center for flyers)
            state.companions.forEach { comp ->
                val compAnchor = EntityWorldScaleConfig.anchorFor(comp.species)
                val compVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(comp.species),
                    cameraZoom = animatedCameraZoom,
                    screenHeightPx = hPx,
                    depthLane = DepthLane.FOREGROUND,
                    density = density.density,
                )
                val compTouchPx = maxOf(compVisualPx, minTouchPx52)
                val compRenderNormY = comp.normY + if (compAnchor == EntityAnchor.BOTTOM_CENTER) comp.subDepthOffsetY else 0f
                val (compLeft, compTop) = EntityWorldScaleConfig.computeTopLeftPx(
                    anchorXPx = comp.normX * wPx,
                    anchorYPx = worldYToScreenPx(compRenderNormY),
                    boxWidthPx = compTouchPx,
                    boxHeightPx = compTouchPx,
                    anchor = compAnchor,
                )
                val compZIndex = if (compAnchor == EntityAnchor.BOTTOM_CENTER) {
                    MeadowAnimalSeparator.groundAnimalZIndex(
                        depthLane = DepthLane.FOREGROUND,
                        effectiveFootY = compRenderNormY,
                        tieBreakerUid = comp.uid,
                    )
                } else {
                    4.65f
                }
                Box(
                    contentAlignment = if (compAnchor == EntityAnchor.BOTTOM_CENTER) Alignment.BottomCenter else Alignment.Center,
                    modifier = Modifier
                        .zIndex(compZIndex)
                        .alpha(entityAlpha)
                        .offset { IntOffset(compLeft.roundToInt(), compTop.roundToInt()) }
                        .size(with(density) { compTouchPx.toDp() })
                        .clickableNoIndication { viewModel.onTapCompanion(comp.uid) },
                ) {
                    SpeciesSprite2D(
                        species = comp.species,
                        colorHueIndex = comp.colorHueIndex,
                        modifier = Modifier.size(with(density) { compVisualPx.toDp() }),
                    )
                }
            }

            // Independent 4-Layer Roaming Eagle (L4 Sky Parallax -> L3 Behind Tree -> L2 Tree Plane/Front -> L1 Near Hunt & Dive)
            state.worldEagle.activeEagle?.let { worldEagle ->
                key("world_eagle_${worldEagle.uid}") {
                    WorldEagleOverlay(
                        eagle = worldEagle,
                        screenWidthPx = wPx,
                        screenHeightPx = hPx,
                        cameraZoom = animatedCameraZoom,
                        cameraPanY = effectiveCameraPanY,
                        treeLevel = state.treeLevel,
                        treeStage = state.treeStage,
                        viewportAspectRatio = viewportAspectRatio,
                        isInteractionDisabled = isWorldInputLocked,
                        entityAlpha = entityAlpha,
                        onTapEagle = { viewModel.onTapWorldEagle() },
                    )
                }
            }

            // Tree-base safe shelter drop-target halo shown while dragging a tamed frog toward the roots
            if (state.activeFrogs.any { it.isDragging }) {
                val haloSizePx = with(density) { 92.dp.toPx() }
                val (haloLeft, haloTop) = EntityWorldScaleConfig.computeTopLeftPx(
                    anchorXPx = wPx * EagleHunterEngine.SHELTER_X,
                    anchorYPx = worldYToScreenPx(EagleHunterEngine.SHELTER_Y),
                    boxWidthPx = haloSizePx,
                    boxHeightPx = haloSizePx,
                    anchor = EntityAnchor.BOTTOM_CENTER,
                )
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .zIndex(3.6f)
                        .offset { IntOffset(haloLeft.roundToInt(), haloTop.roundToInt()) }
                        .size(with(density) { haloSizePx.toDp() })
                        .alpha(entityAlpha)
                        .testTag("frog_tree_base_shelter_halo"),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = LeafGreen.copy(alpha = 0.22f),
                            radius = size.minDimension * 0.44f,
                            center = Offset(size.width * 0.5f, size.height * 0.62f),
                        )
                        drawCircle(
                            color = LeafGreen.copy(alpha = 0.92f),
                            radius = size.minDimension * 0.44f,
                            center = Offset(size.width * 0.5f, size.height * 0.62f),
                            style = Stroke(width = 4.5f),
                        )
                    }
                    Surface(
                        color = LeafGreen,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.2.dp, Color.White),
                        modifier = Modifier.offset(y = 12.dp),
                    ) {
                        Text(
                            text = "Gốc cây trốn",
                            fontFamily = Baloo2FontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp),
                        )
                    }
                }
            }
        }

        // 4b. Active 5-Round Eagle Protection Minigame (all unrelated entities hidden above; 5 prey + 1-slot tree-base shelter + Eagle callout)
        if (isEagleMinigameActive && camNav.currentScene == WorldScene.CENTRAL_MEADOW) {
            EagleProtectionMinigameLayer(
                minigame = state.eagleMinigame,
                screenWidthPx = wPx,
                screenHeightPx = hPx,
                cameraZoom = animatedCameraZoom,
                onTapPrey = { viewModel.onTapEagleMinigamePrey(it) },
                onTapEagle = { viewModel.onTapEagleMinigameEagle() },
                dayNightProgress = state.dayNightProgress,
                weatherProgress = state.weatherProgress,
            )
        }

        // 5. Adjacent Expandable Scenes Dynamic Entities (hidden during camera transition, fade in ~250ms on rest)
        val sceneRenderContext = WorldSceneRenderContext(
            state = state,
            viewport = WorldSceneViewportMetrics.create(
                screenWidthPx = wPx,
                screenHeightPx = hPx,
                minTouchPx52 = minTouchPx52,
                entityAlpha = entityAlpha,
                viewportAspectRatio = viewportAspectRatio,
            ),
        )
        val satelliteActions = SatelliteSceneActions(
            onTapSkyParrot = { viewModel.onTapSkyParrot() },
            onRequestSkyMicPermission = {
                recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onTapSkyMusicBubble = { bubbleUid -> viewModel.onTapSkyMusicBubble(bubbleUid) },
            onTapStreamPrompt = { viewModel.onTapStreamPrompt() },
            onTapStreamFrog = { resolvedUid -> viewModel.onTapStreamFrog(resolvedUid) },
            onSelectStreamCountAnswer = { viewModel.onSelectStreamCountAnswer(it) },
            onSwitchStreamBank = { viewModel.onSwitchStreamBank() },
            onTapStreamAquaticCreature = { viewModel.onTapStreamAquaticCreature(it) },
            onTapBoulevardPrompt = { viewModel.onTapBoulevardPrompt() },
            onTapBoulevardCar = { carUid -> viewModel.onTapBoulevardCar(carUid) },
        )
        SatelliteSceneHost(
            context = sceneRenderContext,
            actions = satelliteActions,
            renderers = DefaultExtractedSatelliteRenderers,
        )

        // 6. Active Frogs & Tongues — EntityWorldScaleConfig (FROG = 85f) with Bottom-Center ground anchor
        if (showCentralMeadowEntities && state.activeFrogs.isNotEmpty()) {
            state.activeFrogs.forEach { frog ->
                // Yellow Tree Frog tucked fully inside canopy foliage stays hidden until it peeks out
                val isFullyHiddenInCanopy = frog.variant == FrogVariant.YELLOW_TREE &&
                    frog.yellowTreePhase == YellowTreeFrogPhase.HIDING_IN_CANOPY &&
                    frog.yellowPeekProgress <= 0.02f &&
                    !frog.isHopping
                if (isFullyHiddenInCanopy) return@forEach

                val frogRenderLane = if (frog.isHopping && frog.hopStartLane.zTier > frog.depthLane.zTier) {
                    frog.hopStartLane
                } else {
                    frog.depthLane
                }
                val isMushroomFrog = frog.perchedMushroomId != null || frog.targetMushroomId != null
                val isPeekingInCanopy = frog.variant == FrogVariant.YELLOW_TREE &&
                    frog.yellowTreePhase == YellowTreeFrogPhase.PEEKING_IN_CANOPY &&
                    !frog.isHopping
                val isHidingBehindRoot = frog.variant == FrogVariant.YELLOW_TREE &&
                    frog.yellowTreePhase == YellowTreeFrogPhase.HIDING_BEHIND_ROOT &&
                    !frog.isHopping
                val isYellowOnTree = frog.variant == FrogVariant.YELLOW_TREE && !frog.isLeaving && (
                    frog.yellowTreePhase == YellowTreeFrogPhase.ON_TREETOP ||
                        frog.yellowTreePhase == YellowTreeFrogPhase.ON_MUSHROOM ||
                        isPeekingInCanopy
                    )
                val frogLayerZ = when {
                    isHidingBehindRoot -> 2.45f + (frog.uid % 7L) * 0.001f // Strictly behind the Knowledge Tree trunk (z=3f)
                    isPeekingInCanopy -> 3.46f + (frog.uid % 7L) * 0.001f
                    isMushroomFrog || frog.yellowTreePhase == YellowTreeFrogPhase.ON_TREETOP ->
                        3.52f + (frog.uid % 7L) * 0.001f
                    else -> MeadowAnimalSeparator.groundAnimalZIndex(
                        depthLane = frogRenderLane,
                        effectiveFootY = frogRenderLane.groundY + frog.subDepthOffsetY,
                        isAirborneHopping = frog.isHopping,
                        tieBreakerUid = frog.uid,
                    )
                }
                val frogMushroomBounceNormY = if (frog.perchedMushroomId != null && !frog.isHopping && !frog.isDragging) {
                    val shelfBounce = TreeGeometryHelper.mushroomBounceOffsetNormY(
                        bounceProgress = state.mushroomBounceById[frog.perchedMushroomId] ?: 0f,
                        screenHeightPx = hPx,
                        density = density.density,
                    )
                    val playfulLift = if (frog.mushroomBounceSec > 0f) {
                        val p = (1f - (frog.mushroomBounceSec / 0.36f)).coerceIn(0f, 1f)
                        -sin(PI * p).toFloat() * 0.048f
                    } else {
                        0f
                    }
                    shelfBounce + playfulLift
                } else {
                    0f
                }
                val frogRenderNormY = if (isMushroomFrog || isYellowOnTree) {
                    frog.normY + frogMushroomBounceNormY
                } else {
                    frog.normY + frog.subDepthOffsetY
                }
                val frogSpecies = if (frog.isLarge) SpeciesId.LARGE_FROG else SpeciesId.SMALL_FROG
                val frogDepthFactor = FrogMotionEngine.visualScale(frog)
                val frogVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                    baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(frogSpecies),
                    cameraZoom = animatedCameraZoom,
                    screenHeightPx = hPx,
                    depthScaleFactor = frogDepthFactor,
                    density = density.density,
                ) * FrogVariantRules.visualSizeMultiplier(frog.variant)
                val frogVisualDp = with(density) { frogVisualPx.toDp() }
                val tongueStrokeScale = (frogVisualPx / 130f).coerceIn(0.45f, 2.25f)
                if (frog.tongueProgress > 0f || frog.centerLashPulseSec > 0f) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (frog.variant == FrogVariant.PURPLE_GIANT_TOAD) 14.5f else frogLayerZ + 0.05f)
                            .alpha(entityAlpha),
                    ) {
                        if (frog.tongueProgress > 0f) {
                            val mouthDir = if (frog.facingRight) 1f else -1f
                            val start = Offset(
                                frog.normX * wPx + mouthDir * frogVisualPx * 0.22f,
                                worldYToScreenPx(frogRenderNormY) - frogVisualPx * 0.42f,
                            )
                            val (clampedTipX, clampedTipY) = FrogCanvasController.clampTongueTipPx(
                                startXPx = start.x,
                                startYPx = start.y,
                                targetXPx = frog.tongueTargetX * wPx,
                                targetYPx = worldYToScreenPx(frog.tongueTargetY),
                                screenHeightPx = hPx,
                                maxReachH = FrogVariantRules.maxTongueReachH(frog.variant),
                            )
                            val end = Offset(
                                start.x + (clampedTipX - start.x) * frog.tongueProgress,
                                start.y + (clampedTipY - start.y) * frog.tongueProgress,
                            )
                            val (tongueColor, tipColor, baseWidth) = when (frog.variant) {
                                FrogVariant.PURPLE_GIANT_TOAD -> Triple(Color(0xFFD54CEB), Color(0xFF9C27B0), 15f)
                                FrogVariant.RED_MAD -> Triple(Color(0xFFFF3B5C), Color(0xFFD5002B), 9.5f)
                                else -> Triple(Color(0xFFFF6688), Color(0xFFFF406E), if (frog.isLarge) 12f else 8f)
                            }
                            drawLine(
                                color = tongueColor,
                                start = start,
                                end = end,
                                strokeWidth = baseWidth * tongueStrokeScale,
                                cap = StrokeCap.Round,
                            )
                            drawCircle(tipColor, (baseWidth * 0.85f) * tongueStrokeScale, end)
                        }
                        if (frog.centerLashPulseSec > 0f) {
                            // Purple Giant Toad center-screen tongue lash shockwave ripple!
                            val pulseT = (1f - (frog.centerLashPulseSec / 0.65f)).coerceIn(0f, 1f)
                            val pulseAlpha = (1f - pulseT).coerceIn(0f, 1f)
                            val centerPt = Offset(
                                frog.tongueTargetX.coerceIn(0.2f, 0.8f) * wPx,
                                worldYToScreenPx(frog.tongueTargetY.coerceIn(0.25f, 0.70f)),
                            )
                            val baseR = hPx * (0.045f + pulseT * 0.14f)
                            drawCircle(
                                color = Color(0xFFBA68C8).copy(alpha = 0.28f * pulseAlpha),
                                radius = baseR,
                                center = centerPt,
                            )
                            drawCircle(
                                color = Color(0xFFE040FB).copy(alpha = 0.85f * pulseAlpha),
                                radius = baseR,
                                center = centerPt,
                                style = Stroke(width = (5f * pulseAlpha + 1.5f)),
                            )
                            drawCircle(
                                color = Color(0xFFFFD54F).copy(alpha = 0.70f * pulseAlpha),
                                radius = baseR * 0.58f,
                                center = centerPt,
                                style = Stroke(width = (3f * pulseAlpha + 1f)),
                            )
                        }
                    }
                }

                key(frog.uid) {
                    val touchPx = maxOf(frogVisualPx, minTouchPx52)
                    val touchBoxSize = with(density) { touchPx.toDp() }
                    val (frogLeft, frogTop) = EntityWorldScaleConfig.computeTopLeftPx(
                        anchorXPx = frog.normX * wPx,
                        anchorYPx = worldYToScreenPx(frogRenderNormY),
                        boxWidthPx = touchPx,
                        boxHeightPx = touchPx,
                        anchor = EntityAnchor.BOTTOM_CENTER,
                    )
                    val dragScale = if (frog.isDragging) 1.12f else 1f
                    val canopyPeekClip = if (isPeekingInCanopy) {
                        (1f - frog.yellowPeekProgress * 0.58f).coerceIn(0.40f, 0.95f)
                    } else {
                        0f
                    }
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .zIndex(if (frog.isDragging) 25.5f else frogLayerZ)
                            .alpha(entityAlpha)
                            .offset { IntOffset(frogLeft.roundToInt(), frogTop.roundToInt()) }
                            .size(touchBoxSize)
                            .pointerInput(frog.uid, frog.isTamed) {
                                val slop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    // Wild frogs: strict clean tap only (swipes never trigger angry duel).
                                    // Tamed frogs: clean tap -> hop to another spot; drag past slop -> drag smoothly like letters!
                                    val down = awaitFirstDown(requireUnconsumed = true)
                                    val downPos = down.position
                                    var isDraggingNow = false
                                    var exceededSlop = false
                                    var releasedCleanly = false
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: break
                                            if (!frog.isTamed) {
                                                if (change.isConsumed) {
                                                    exceededSlop = true
                                                    break
                                                }
                                                if ((change.position - downPos).getDistance() > slop) {
                                                    exceededSlop = true
                                                    break
                                                }
                                                if (!change.pressed) {
                                                    releasedCleanly = true
                                                    change.consume()
                                                    break
                                                }
                                            } else {
                                                if (!isDraggingNow) {
                                                    if (change.isConsumed) {
                                                        exceededSlop = true
                                                        break
                                                    }
                                                    val moved = change.position - downPos
                                                    if (moved.getDistance() > slop) {
                                                        isDraggingNow = true
                                                        exceededSlop = true
                                                        change.consume()
                                                        viewModel.startDraggingFrog(frog.uid)
                                                        viewModel.moveDraggingFrog(frog.uid, moved.x / wPx, moved.y / hPx)
                                                    } else if (!change.pressed) {
                                                        releasedCleanly = true
                                                        change.consume()
                                                        break
                                                    }
                                                } else {
                                                    if (!change.pressed) {
                                                        change.consume()
                                                        break
                                                    }
                                                    val delta = change.positionChange()
                                                    if (delta != Offset.Zero) {
                                                        change.consume()
                                                        viewModel.moveDraggingFrog(frog.uid, delta.x / wPx, delta.y / hPx)
                                                    }
                                                }
                                            }
                                        }
                                    } finally {
                                        if (isDraggingNow) {
                                            viewModel.endDraggingFrog(frog.uid)
                                        }
                                    }
                                    if (releasedCleanly && !exceededSlop) {
                                        viewModel.onTapFrog(frog.uid)
                                    }
                                }
                            }
                            .testTag(
                                when (frog.variant) {
                                    FrogVariant.RED_MAD -> "frog_red_mad"
                                    FrogVariant.YELLOW_TREE -> "frog_yellow_tree"
                                    FrogVariant.PURPLE_GIANT_TOAD -> "frog_purple_toad"
                                    FrogVariant.GREEN_DEFAULT -> if (frog.isLarge) "frog_large" else "frog_small"
                                },
                            ),
                    ) {
                        if (frog.isAngry) {
                            Canvas(modifier = Modifier.size(frogVisualDp.coerceAtLeast(42.dp))) {
                                val auraColor = if (frog.variant == FrogVariant.RED_MAD) {
                                    Color(0x66FF1744)
                                } else if (frog.isPreparingAim) {
                                    Color(0x66FF9800)
                                } else {
                                    Color(0x55FF3B30)
                                }
                                val ringColor = if (frog.variant == FrogVariant.RED_MAD) {
                                    Color(0xFFFF1744)
                                } else if (frog.isPreparingAim) {
                                    Color(0xFFFFB300)
                                } else {
                                    Color(0xFFFF3B30)
                                }
                                drawCircle(
                                    color = auraColor,
                                    radius = size.minDimension * 0.46f,
                                )
                                drawCircle(
                                    color = ringColor,
                                    radius = size.minDimension * 0.46f,
                                    style = Stroke(width = if (frog.isPreparingAim) 6.5f else 5f),
                                )
                            }
                        } else if (frog.variant == FrogVariant.PURPLE_GIANT_TOAD && frog.isToadRampaging) {
                            Canvas(modifier = Modifier.size(frogVisualDp.coerceAtLeast(54.dp))) {
                                drawCircle(
                                    color = Color(0x489C27B0),
                                    radius = size.minDimension * 0.48f,
                                )
                                drawCircle(
                                    color = Color(0xFFE040FB),
                                    radius = size.minDimension * 0.48f,
                                    style = Stroke(width = 5.5f),
                                )
                                drawCircle(
                                    color = Color(0xFFFFD54F).copy(alpha = 0.72f),
                                    radius = size.minDimension * 0.54f,
                                    style = Stroke(width = 2.4f),
                                )
                            }
                        } else if (frog.variant == FrogVariant.RED_MAD) {
                            Canvas(modifier = Modifier.size(frogVisualDp.coerceAtLeast(36.dp))) {
                                drawCircle(
                                    color = Color(0x33FF1744),
                                    radius = size.minDimension * 0.44f,
                                )
                                drawCircle(
                                    color = Color(0xFFFF5252),
                                    radius = size.minDimension * 0.44f,
                                    style = Stroke(width = 3.2f),
                                )
                            }
                        } else if (frog.isTamed) {
                            Canvas(modifier = Modifier.size(frogVisualDp.coerceAtLeast(36.dp))) {
                                if (frog.evolutionFlashSec > 0f) {
                                    val flashProgress = (1f - (frog.evolutionFlashSec / 2.0f)).coerceIn(0f, 1f)
                                    val flashAlpha = (1f - flashProgress).coerceIn(0f, 1f)
                                    drawCircle(
                                        color = Color(0xFFFFEA00).copy(alpha = 0.55f * flashAlpha),
                                        radius = size.minDimension * (0.48f + flashProgress * 0.42f),
                                    )
                                    drawCircle(
                                        color = Color(0xFFFF9800).copy(alpha = flashAlpha),
                                        radius = size.minDimension * (0.50f + flashProgress * 0.46f),
                                        style = Stroke(width = 6f * flashAlpha + 2f),
                                    )
                                }
                                drawCircle(
                                    color = if (frog.isLarge) Color(0x55FFB300) else Color(0x44FFD54F),
                                    radius = size.minDimension * 0.46f,
                                )
                                drawCircle(
                                    color = if (frog.isLarge) Color(0xFFFF8F00) else Color(0xFFFFCA28),
                                    radius = size.minDimension * 0.46f,
                                    style = Stroke(width = if (frog.isLarge) 4.2f else 3.2f),
                                )
                                if (frog.isLarge) {
                                    // Evolved Ếch cụ: royal double-ring golden halo + 3-point crown sparkle
                                    drawCircle(
                                        color = Color(0xFFFFE082),
                                        radius = size.minDimension * 0.52f,
                                        style = Stroke(width = 2.2f),
                                    )
                                    val dotR = (size.minDimension * 0.075f).coerceIn(3.5f, 7.5f)
                                    drawCircle(Color(0xFFFFD54F), dotR, Offset(size.width * 0.50f, size.height * 0.05f))
                                    drawCircle(Color(0xFFFFAB00), dotR * 0.78f, Offset(size.width * 0.36f, size.height * 0.10f))
                                    drawCircle(Color(0xFFFFAB00), dotR * 0.78f, Offset(size.width * 0.64f, size.height * 0.10f))
                                } else {
                                    // Little golden helper sparkle crown dot above head
                                    drawCircle(
                                        color = Color(0xFFFFD54F),
                                        radius = (size.minDimension * 0.08f).coerceIn(3f, 7f),
                                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                                    )
                                }
                            }
                        }
                        FrogSpritesheetSprite(
                            isHopping = frog.isHopping,
                            hopProgress = frog.hopProgress,
                            isLarge = frog.isLarge,
                            facingRight = frog.facingRight,
                            visualSizePx = frogVisualPx,
                            isAngry = frog.isAngry,
                            isPreparingAim = frog.isPreparingAim,
                            extraScale = dragScale,
                            variant = frog.variant,
                            isToadRampaging = frog.isToadRampaging,
                            peekClipFraction = canopyPeekClip,
                            modifier = Modifier.size(frogVisualDp),
                            fallbackContent = {
                                SpeciesSprite2D(
                                    species = frogSpecies,
                                    isAngry = frog.isAngry || frog.isToadRampaging,
                                    frogVariant = frog.variant,
                                    modifier = Modifier
                                        .size(frogVisualDp)
                                        .graphicsLayer {
                                            scaleX = (if (frog.facingRight) 1f else -1f) * dragScale
                                            scaleY = dragScale
                                        },
                                )
                            },
                        )
                        if (isPeekingInCanopy) {
                            // Lush green foliage tuft masking the lower edge while Yellow Tree Frog peeks out!
                            Canvas(modifier = Modifier.size(frogVisualDp)) {
                                val cy = size.height * 0.94f
                                val cx = size.width * 0.50f
                                drawOval(
                                    color = Color(0xFF2E7D32),
                                    topLeft = Offset(cx - size.width * 0.42f, cy - size.height * 0.14f),
                                    size = Size(size.width * 0.84f, size.height * 0.24f),
                                )
                                drawOval(
                                    color = Color(0xFF4CAF50),
                                    topLeft = Offset(cx - size.width * 0.34f, cy - size.height * 0.18f),
                                    size = Size(size.width * 0.44f, size.height * 0.20f),
                                )
                                drawOval(
                                    color = Color(0xFF66BB6A),
                                    topLeft = Offset(cx - size.width * 0.04f, cy - size.height * 0.17f),
                                    size = Size(size.width * 0.40f, size.height * 0.19f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6b. Fallen Beehives tumbling onto meadow grass (scares away Purple Giant Toad!)
        if (showCentralMeadowEntities && state.fallenBeehives.isNotEmpty()) {
            state.fallenBeehives.forEach { hive ->
                key(hive.uid) {
                    val hiveScale = hive.scaleMultiplier.coerceIn(0.75f, 1.90f)
                    val hiveSizePx = (hPx * 0.088f * hiveScale * (animatedCameraZoom / 1.15f).coerceIn(0.62f, 1.30f)).coerceIn(36f, 168f)
                    val hiveSizeDp = with(density) { hiveSizePx.toDp() }
                    val hiveLeft = (hive.normX * wPx - hiveSizePx * 0.5f).roundToInt()
                    val hiveTop = (worldYToScreenPx(hive.normY) - hiveSizePx * 0.78f).roundToInt()
                    Canvas(
                        modifier = Modifier
                            .zIndex(5.45f)
                            .alpha(entityAlpha)
                            .offset { IntOffset(hiveLeft, hiveTop) }
                            .size(hiveSizeDp)
                            .testTag("fallen_beehive"),
                    ) {
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.56f
                        val r = size.minDimension * 0.34f
                        val fallenTier = hive.hiveLevel.coerceIn(1, 3)
                        withTransform({
                            rotate(degrees = hive.rotationDeg, pivot = Offset(cx, cy))
                        }) {
                            drawCartoonBeehiveBody(
                                cx = cx,
                                cy = cy,
                                radius = r,
                                tier = fallenTier,
                                animPhase = hive.ageSec * 4.5f,
                            )
                        }
                        if (hive.hasLanded) {
                            // Cute buzzing cartoon bees circling the fallen beehive!
                            val beeCount = if (fallenTier == 1) 2 else 3
                            for (bIdx in 0 until beeCount) {
                                val ang = hive.ageSec * (4.8f + (bIdx % 2) * 1.1f) + bIdx * (6.283f / beeCount)
                                val bx = cx + kotlin.math.cos(ang.toDouble()).toFloat() * r * (1.08f + (bIdx % 2) * 0.14f)
                                val by = cy - r * 0.42f + sin(ang.toDouble() * 1.4).toFloat() * r * 0.52f
                                drawCuteCartoonBee(
                                    center = Offset(bx, by),
                                    sizeRadius = r * 0.22f,
                                    facingRight = kotlin.math.sin(ang.toDouble()) < 0.0,
                                    wingFlap = sin(hive.ageSec * 22.0 + bIdx * 1.7).toFloat(),
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Active Bugs — EntityWorldScaleConfig sizing with Center anchor + Insect LOD dots (touch-through) when cameraZoom <= 0.95f
        val showCentralMeadowBugs = showCentralMeadowEntities ||
            (state.phase == WorldPhase.ONBOARDING_BUGS && camNav.currentScene == WorldScene.CENTRAL_MEADOW && !state.seedPlanting.isActive)
        if (showCentralMeadowBugs) {
            state.activeBugs.filter { it.spawnDelaySec <= 0f }.forEach { bug ->
                key(bug.uid) {
                    val bugDepthFactor = EntityWorldScaleConfig.effectiveActiveBugDepthFactor(
                        onTreeTrunk = bug.onTreeTrunk,
                        isPerchedOnTree = bug.isPerchedOnTree,
                        flightScale = bug.flightScale,
                        treeCameraView = state.treeCameraView,
                    )
                    val isTargetedByAngry = FrogDuelRules.isTargetedByAngryFrog(bug, state.activeFrogs)
                    val isTargeted = if (isDuelActive) isTargetedByAngry else bug.lockedByFrogUid != null
                    val layerZ = if (bug.onTreeTrunk) {
                        3.45f
                    } else {
                        bug.depthLayer.zIndex + if (isTargeted) 0.25f else 0f
                    }
                    val isLockedTargetBug = bug.lockedByFrogUid != null
                    val isZoomedDuelBug = isDuelActive &&
                        duelViewport != null &&
                        duelViewport.visibleBounds.contains(bug.normX, bug.normY) &&
                        bug.depthLayer.isSwattable
                    val useInsectLod = state.phase == WorldPhase.ACTIVE_WORLD &&
                        !isZoomedDuelBug &&
                        !isLockedTargetBug &&
                        EntityWorldScaleConfig.shouldUseInsectLod(
                            species = bug.species,
                            cameraZoom = animatedCameraZoom,
                            treeCameraView = state.treeCameraView,
                        )

                    if (useInsectLod) {
                        val entityKey = EntityWorldScaleConfig.entityKeyFor(bug.species) ?: WorldEntityKey.BEE
                        val dotDp = EntityWorldScaleConfig.computeInsectLodDotDp(
                            entity = entityKey,
                            cameraZoom = animatedCameraZoom,
                            depthScaleFactor = bugDepthFactor,
                        ).dp
                        val canvasBoxDp = dotDp + 5.dp
                        val canvasBoxPx = with(density) { canvasBoxDp.toPx() }
                        val (bugLeft, bugTop) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = bug.normX * wPx,
                            anchorYPx = worldYToScreenPx(bug.normY),
                            boxWidthPx = canvasBoxPx,
                            boxHeightPx = canvasBoxPx,
                            anchor = EntityAnchor.CENTER,
                        )
                        // Zero pointerInput / clickable -> touches & letter drags pass straight through!
                        InsectLodDot(
                            entityKey = entityKey,
                            dotDiameter = dotDp,
                            seedPhase = (bug.uid % 23L) * 0.37f,
                            modifier = Modifier
                                .zIndex(layerZ)
                                .alpha(entityAlpha)
                                .offset { IntOffset(bugLeft.roundToInt(), bugTop.roundToInt()) }
                                .size(canvasBoxDp)
                                .testTag("bug_lod_${bug.uid}"),
                        )
                    } else {
                        val bugTuning = state.parentMode.tuning
                        val effectiveBugZoom = if (isZoomedDuelBug || isLockedTargetBug) {
                            maxOf(animatedCameraZoom, 0.94f)
                        } else {
                            animatedCameraZoom
                        }
                        val bugBaseUnits = EntityWorldScaleConfig.baseWorldUnitsFor(bug.species)
                        val bugVisualPx = EntityWorldScaleConfig.computeDisplaySizePx(
                            baseWorldUnits = bugBaseUnits,
                            cameraZoom = effectiveBugZoom,
                            screenHeightPx = hPx,
                            depthScaleFactor = bugDepthFactor,
                            density = density.density,
                        ) * bugTuning.bugSizeMultiplier
                        val bugVisualDp = with(density) { bugVisualPx.toDp() }
                        val bugTouchPx = EntityWorldScaleConfig.computeHitboxSizePx(
                            visualPx = bugVisualPx + with(density) { 16.dp.toPx() },
                            baseWorldUnits = bugBaseUnits,
                            density = density.density,
                        )
                        val bugTouchDp = with(density) { bugTouchPx.toDp() }
                        val (bugLeft, bugTop) = EntityWorldScaleConfig.computeTopLeftPx(
                            anchorXPx = bug.normX * wPx,
                            anchorYPx = worldYToScreenPx(bug.normY),
                            boxWidthPx = bugTouchPx,
                            boxHeightPx = bugTouchPx,
                            anchor = EntityAnchor.CENTER,
                        )
                        val bugAlpha = if (isDuelActive && !isTargetedByAngry && !bug.isFakeDecoyBee) 0.35f else 1f
                        val useTreePlaneClarity = bug.onTreeTrunk || bug.isPerchedOnTree || state.treeCameraView == TreeCameraView.UPPER_CANOPY
                        val blurDp = if (useTreePlaneClarity) 0f else bug.layerBlurDp.coerceIn(0f, 8f)
                        val paleFactor = if (useTreePlaneClarity) 0f else bug.layerPale
                        val flipSideSprite = (bug.species == SpeciesId.HONEY_BEE || bug.species == SpeciesId.FIREFLY) && bug.facingRight
                        val touchModifier = if (bug.onTreeTrunk || bug.depthLayer.isSwattable) {
                            Modifier.pointerInput(bug.uid, bug.depthLayer.isSwattable) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    viewModel.onTapBug(bug.uid)
                                }
                            }
                        } else {
                            Modifier
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .zIndex(layerZ)
                                .offset { IntOffset(bugLeft.roundToInt(), bugTop.roundToInt()) }
                                .size(bugTouchDp)
                                .scale(if (isDuelActive && isTargeted) 1.12f else 1f)
                                .alpha(bugAlpha * entityAlpha)
                                .then(touchModifier)
                                .testTag(if (bug.isFakeDecoyBee) "fake_decoy_bee_${bug.uid}" else "bug_${bug.uid}"),
                        ) {
                            // Frog Lock-on Target Warning Ring / SUPER Fake Decoy Bee Danger Ring
                            if (bug.isFakeDecoyBee) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = Color(0x28FF1744),
                                        radius = size.minDimension * 0.44f,
                                    )
                                    drawCircle(
                                        color = Color(0xFFFF1744),
                                        radius = size.minDimension * 0.44f,
                                        style = Stroke(
                                            width = 5f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 6f)),
                                        ),
                                    )
                                }
                            } else if (isTargeted) {
                                val frac = (bug.warningRemainingSec / bug.warningTotalSec).coerceIn(0f, 1f)
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = Color(0x33FF3D3D),
                                        radius = size.minDimension * 0.44f,
                                    )
                                    drawArc(
                                        color = Color(0xFFFF3D3D),
                                        startAngle = -90f,
                                        sweepAngle = 360f * frac,
                                        useCenter = false,
                                        style = Stroke(width = 7f, cap = StrokeCap.Round),
                                    )
                                }
                            } else if (bug.isPerchedOnTree && !bugTuning.singleTapShoosAllPests) {
                                // Subtle golden dashed ring showing bug is perched safely until tree is shaken!
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawCircle(
                                        color = Color(0xCCFFD54F),
                                        radius = size.minDimension * 0.38f,
                                        style = Stroke(
                                            width = 4f,
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                                        ),
                                    )
                                }
                            }

                            val depthSoftAlpha = if (blurDp > 0.05f) {
                                (1f - (blurDp / 18f)).coerceIn(0.68f, 1f)
                            } else {
                                1f
                            }
                            SpeciesSprite2D(
                                species = bug.species,
                                spotCount = bug.spotCount,
                                paleFactor = paleFactor,
                                blurDp = 0f,
                                isPerched = bug.isPerchedOnTree || bug.onTreeTrunk,
                                modifier = Modifier
                                    .size(bugVisualDp)
                                    .graphicsLayer {
                                        alpha = depthSoftAlpha
                                        scaleX = if (flipSideSprite) -1f else 1f
                                        scaleY = 1f
                                        rotationZ = if (bug.onTreeTrunk || bug.isPerchedOnTree) 0f else bug.tiltDeg
                                    },
                            )

                            if (bug.isFakeDecoyBee) {
                                Surface(
                                    color = Color(0xFFD50000),
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, Color.White),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(2.dp),
                                ) {
                                    Text(
                                        text = "-1",
                                        fontFamily = Baloo2FontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7.9 Floating letter bursts in world-space (S-O-C Squirrel rewards & Sparrow magic seed pops)
        if (showCentralMeadowEntities && state.seedLetterPops.isNotEmpty()) {
            state.seedLetterPops.forEach { pop ->
                key("seed_pop_${pop.uid}") {
                    val progress = (pop.lifeSec / pop.maxLifeSec).coerceIn(0f, 1f)
                    val popAlpha = (1f - (progress - 0.55f).coerceAtLeast(0f) / 0.45f).coerceIn(0f, 1f)
                    val popScale = 0.85f + (1f - progress) * 0.30f
                    val boxPx = with(density) { 56.dp.toPx() }
                    Surface(
                        color = Color(0xFFFFF9DB).copy(alpha = popAlpha),
                        shape = CircleShape,
                        border = BorderStroke(2.5.dp, HoneyOrange.copy(alpha = popAlpha)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .zIndex(38f)
                            .offset {
                                IntOffset(
                                    (pop.normX * wPx - boxPx * 0.5f).roundToInt(),
                                    (worldYToScreenPx(pop.normY) - boxPx * 0.5f).roundToInt(),
                                )
                            }
                            .size(56.dp)
                            .scale(popScale)
                            .alpha(popAlpha * entityAlpha),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+${pop.letterChar}",
                                fontFamily = Baloo2FontFamily,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ForestInk,
                            )
                        }
                    }
                }
            }
        }
        } // End Panorama Overview Scale Container
        } // End unified World Camera Container

        // 2. Splash Play Screen (Zero-Text Play Button + Persistent Creature Journal Button at exact under-Avatar coordinate)
        if (state.phase == WorldPhase.SPLASH_PLAY) {
            CreatureJournalTriggerButton(
                enabled = true,
                pulseHighlight = state.notebookPulseHighlight,
                onClick = {
                    viewModel.clearNotebookPulseHighlight()
                    showJournal = true
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .displayCutoutPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .padding(top = 48.dp)
                    .zIndex(40f),
            )
            BgmQuickToggleButton(
                isEnabled = state.bgmEnabled,
                interactive = true,
                onClick = { viewModel.toggleBgm() },
                testTagName = "splash_bgm_toggle_button",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .displayCutoutPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .zIndex(40f),
            )
            val pulse = rememberInfiniteTransition(label = "play_pulse")
            val scale by pulse.animateFloat(
                initialValue = 0.96f,
                targetValue = 1.07f,
                animationSpec = infiniteRepeatable(
                    animation = tween(900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "play_scale",
            )
            Surface(
                color = HoneyOrange,
                shape = CircleShape,
                border = BorderStroke(6.dp, Color.White),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(124.dp)
                    .scale(scale)
                    .clickable { viewModel.onPlayPressed() }
                    .testTag("splash_play_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_button),
                        tint = Color.White,
                        modifier = Modifier.size(72.dp),
                    )
                }
            }
        } else {

        // 8. Frog Duel / Speed Bug-Eating Mini-Game Scoreboard Banner (positioned cleanly below the compact top HUD bar!)
        if (showCentralMeadowEntities && state.phase == WorldPhase.ACTIVE_WORLD && isDuelActive) {
            val angryFrogs = state.activeFrogs.filter { it.isAngry }
            val isSpeedEat = FrogVariantRules.isSpeedEatMinigameActive(state.activeFrogs)
            val maxAngrySec = angryFrogs.maxOfOrNull { it.angryRemainingSec } ?: 0f
            val secsLeft = ceil(maxAngrySec).toInt().coerceAtLeast(0)
            val duelFrogSpecies = if (angryFrogs.any { it.isLarge }) SpeciesId.LARGE_FROG else SpeciesId.SMALL_FROG
            val duelVariant = if (isSpeedEat) FrogVariant.RED_MAD else FrogVariant.GREEN_DEFAULT
            Surface(
                color = if (isSpeedEat) Color(0xFFFFF5F5).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.94f),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(3.dp, if (isSpeedEat) Color(0xFFFF1744) else BerryPink),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .displayCutoutPadding()
                    .padding(top = 8.dp)
                    .widthIn(max = 360.dp)
                    .zIndex(35f)
                    .alpha(entityAlpha)
                    .testTag("frog_duel_scoreboard"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (isSpeedEat) {
                        Surface(
                            color = Color(0xFFFF1744),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = "TĂNG TỐC!",
                                fontFamily = Baloo2FontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    ProfileAvatarView(
                        species = state.selectedAvatar,
                        customAvatarPath = state.customAvatarPath,
                        contentDescription = state.displayProfileName,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(
                        text = "${state.frogWavePlayerScore}",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = LeafGreen,
                    )
                    Text(
                        text = "VS",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoneyOrange,
                    )
                    Text(
                        text = "${state.frogWaveFrogScore}",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFF3B30),
                    )
                    SpeciesSprite2D(
                        species = duelFrogSpecies,
                        isAngry = true,
                        frogVariant = duelVariant,
                        modifier = Modifier.size(26.dp),
                    )
                    Surface(
                        color = SunYellow.copy(alpha = 0.85f),
                        shape = CircleShape,
                    ) {
                        Text(
                            text = "${secsLeft}s",
                            fontFamily = Baloo2FontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForestInk,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // 8.2 Angry Squirrel 5-Round Smallest-Number Race Scoreboard Banner
        if (showCentralMeadowEntities &&
            state.phase == WorldPhase.ACTIVE_WORLD &&
            state.squirrelDuel.isActive
        ) {
            val duel = state.squirrelDuel
            Surface(
                color = Color.White.copy(alpha = 0.94f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(2.5.dp, HoneyOrange),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .displayCutoutPadding()
                    .padding(top = 8.dp)
                    .widthIn(max = 300.dp)
                    .zIndex(35f)
                    .alpha(entityAlpha)
                    .testTag("squirrel_duel_scoreboard"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    ProfileAvatarView(
                        species = state.selectedAvatar,
                        customAvatarPath = state.customAvatarPath,
                        contentDescription = state.displayProfileName,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = "${duel.playerScore}",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = LeafGreen,
                    )
                    Text(
                        text = "VS",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoneyOrange,
                    )
                    Text(
                        text = "${duel.squirrelScore}",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFF3B30),
                    )
                    SpeciesSprite2D(
                        species = SpeciesId.SQUIRREL,
                        isAngry = true,
                        modifier = Modifier.size(28.dp),
                    )
                    Surface(
                        color = SunYellow.copy(alpha = 0.85f),
                        shape = CircleShape,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.squirrel_duel_round_badge,
                                duel.roundsCompleted,
                                duel.totalRounds,
                            ),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForestInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // 8.9 World-space letter pops moved inside Unified World Camera Container above.

        // 8.95 World Interaction Lock Barrier while camera is fading/panning/picking scenes
        if (state.phase == WorldPhase.ACTIVE_WORLD && isWorldInputLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(39f)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                    .testTag("world_transition_input_lock"),
            )
        }

        // 8.98 Sprint A2: Cute 2D Transition Spider replacing temporary 2-View toggle (Lv 8+, Central Meadow, !Panorama)
        val isSpiderMinigameActive = isDuelActive || state.squirrelDuel.isActive || isEagleMinigameActive
        val isDraggingSpiderLockItem = state.droppedTokens.any { it.isDragging } ||
            state.numberBags.any { it.isDragging } ||
            state.droppedSeeds.any { it.isDragging }
        val showTransitionSpider = state.phase == WorldPhase.ACTIVE_WORLD &&
            camNav.currentScene == WorldScene.CENTRAL_MEADOW &&
            !camNav.isTransitioning &&
            !camNav.isScenePickerOpen &&
            !isPanoramaMode &&
            !isEagleDiveCinema &&
            !state.seedPlanting.isActive &&
            TreeGeometryHelper.isTwoViewLevel(state.treeLevel) &&
            !state.isTreeDead &&
            !state.isRebirthingTree &&
            entityAlpha > 0.01f
        if (showTransitionSpider) {
            TransitionSpiderOverlay(
                treeCameraView = state.treeCameraView,
                treeLevel = state.treeLevel,
                cameraZoom = animatedCameraZoom,
                cameraPanY = effectiveCameraPanY,
                viewportAspectRatio = viewportAspectRatio,
                isInteractionDisabled = isDraggingSpiderLockItem || isSpiderMinigameActive || camNav.isInputLocked,
                onToggleView = { viewModel.toggleTreeCameraView() },
                swingAngleDeg = if (TreeGeometryHelper.isTwoViewLevel(state.treeLevel) && !state.isTreeDead) {
                    -state.wind.spiderSwayDeg + state.treeShakeReactions.spiderShakeSwayDeg
                } else {
                    0f
                },
                onSwingSound = { viewModel.audioManager.playSwoosh() },
                onFlingSound = { viewModel.audioManager.playBoing(0) },
                onReturnSound = { viewModel.audioManager.playPop() },
                modifier = Modifier
                    .zIndex(36f)
                    .alpha(entityAlpha),
            )
        }

        // Interactive Seed Planting Mode (triggered from Wooden Chest; animals & items hidden temporarily)
        if (state.phase == WorldPhase.ACTIVE_WORLD &&
            state.seedPlanting.isActive &&
            camNav.currentScene == WorldScene.CENTRAL_MEADOW &&
            !camNav.isTransitioning &&
            !isAnyOverlayOpen
        ) {
            val activeSeedType = state.seedPlanting.selectedSeedType
            SeedPlantingModeOverlay(
                session = state.seedPlanting,
                treeLevel = state.treeLevel,
                treeCameraView = state.treeCameraView,
                cameraZoom = animatedCameraZoom,
                cameraPanY = effectiveCameraPanY,
                treeHeightFraction = animatedTreeHeightFrac,
                isVinePlanted = state.isVinePlanted,
                plantedMushroomTiers = state.plantedMushroomTiers,
                plantedMeadowFlora = state.plantedMeadowFlora,
                remainingCount = activeSeedType?.let { state.plantSeedCounts[it] ?: 0 } ?: 0,
                onPlantVine = { rootSide -> viewModel.plantClimbingVine(rootSide) },
                onPlantMushroomTier = { tier -> viewModel.plantMushroomAtTier(tier) },
                onPlantMeadowAt = { wx, wy -> viewModel.plantSeedFromModeAtMeadow(wx, wy) },
                onToggleTreeView = { viewModel.togglePlantingTreeView() },
                onCancel = { viewModel.cancelSeedPlanting() },
                modifier = Modifier.zIndex(35f),
            )
        }

        // V2-B: Post-plant sparkle burst only (seed planting now originates from the Wooden Chest)
        if (state.vinePlantSparkleTrigger > 0) {
            VineSeedOverlay(
                showSeed = false,
                treeLevel = state.treeLevel,
                cameraZoom = animatedCameraZoom,
                cameraPanY = effectiveCameraPanY,
                treeHeightFraction = animatedTreeHeightFrac,
                vineRootSide = state.vineRootSide,
                vinePlantSparkleTrigger = state.vinePlantSparkleTrigger,
                onPlantVine = { rootSide -> viewModel.plantClimbingVine(rootSide) },
                modifier = Modifier
                    .zIndex(34f)
                    .alpha(entityAlpha),
            )
        }

        val allMushroomSlotsForSeed = if (
            state.treeLevel >= 6 &&
            !state.isTreeDead &&
            !state.isTreeHiddenForRebirth &&
            !state.isRebirthingTree &&
            state.mushroomPlantSparkleTrigger > 0
        ) {
            TreeGeometryHelper.treeMushroomPlatforms(
                treeLevel = state.treeLevel,
                aspectRatio = viewportAspectRatio,
                worldHeightFrac = animatedTreeHeightFrac,
                cameraZoom = animatedCameraZoom,
                screenHeightPx = hPx,
                density = density.density,
                plantedTiers = null,
            )
        } else {
            emptyList()
        }
        if (state.mushroomPlantSparkleTrigger > 0) {
            MushroomSeedOverlay(
                showSeed = false,
                isUpperView = state.treeCameraView == TreeCameraView.UPPER_CANOPY,
                unplantedVisibleSlots = emptyList(),
                allSlots = allMushroomSlotsForSeed,
                cameraPanY = effectiveCameraPanY,
                lastPlantedTier = state.lastPlantedMushroomTier,
                plantSparkleTrigger = state.mushroomPlantSparkleTrigger,
                onPlantMushroom = { tier -> viewModel.plantMushroomAtTier(tier) },
                modifier = Modifier
                    .zIndex(34.2f)
                    .alpha(entityAlpha),
            )
        }

        // 8.99 Sprint B1: Bidirectional 2-View Spatial Radar (below HUD/modals at zIndex 39f, touch-through)
        val showViewRadar = state.phase == WorldPhase.ACTIVE_WORLD &&
            camNav.currentScene == WorldScene.CENTRAL_MEADOW &&
            !camNav.isTransitioning &&
            !camNav.isScenePickerOpen &&
            !isPanoramaMode &&
            !isEagleDiveCinema &&
            !isAnyOverlayOpen &&
            !state.seedPlanting.isActive &&
            TreeGeometryHelper.isTwoViewLevel(state.treeLevel) &&
            !state.isTreeDead &&
            !state.isRebirthingTree &&
            !isSpiderMinigameActive &&
            entityAlpha > 0.01f
        if (showViewRadar) {
            ViewRadarOverlay(
                treeCameraView = state.treeCameraView,
                treeLevel = state.treeLevel,
                cameraZoom = animatedCameraZoom,
                viewportAspectRatio = viewportAspectRatio,
                activeEagle = state.worldEagle.activeEagle,
                ecosystemCreatures = state.ecosystem.creatures,
                wildSquirrel = state.wildSquirrel,
                droppedTokens = state.droppedTokens,
                droppedSeeds = state.droppedSeeds,
                isDraggingItem = isDraggingSpiderLockItem,
                isInteractionLocked = camNav.isInputLocked,
                onSwitchToUpperCanopy = {
                    viewModel.disarmMeadowStone()
                    viewModel.switchTreeCameraView(TreeCameraView.UPPER_CANOPY)
                },
                onSwitchToLowerRoot = {
                    viewModel.disarmMeadowStone()
                    viewModel.switchTreeCameraView(TreeCameraView.LOWER_ROOT)
                },
                modifier = Modifier
                    .zIndex(39f)
                    .alpha(entityAlpha),
            )
        }

        // 9. Persistent Compact HUD Overlay (fades out cleanly ~220ms when scene picker opens or camera transitions,
        // and fades out smoothly as the integrated stone snail tracing view zooms in)
        val stoneHudAlpha = (1f - stoneZoomT * 2.2f).coerceIn(0f, 1f)
        if (state.phase == WorldPhase.ACTIVE_WORLD && stoneHudAlpha > 0.01f && !state.seedPlanting.isActive) {
            WorldHudOverlay(
                state = state,
                isChestModalOpen = showChest,
                onAvatarTap = {
                    viewModel.disarmMeadowStone()
                    if (!isWorldInputLocked) showAvatar = true
                },
                onDayNightChange = {
                    viewModel.disarmMeadowStone()
                    viewModel.setDayNight(it)
                },
                onWeatherChange = {
                    viewModel.disarmMeadowStone()
                    viewModel.setWeather(it)
                },
                onOpenChest = {
                    viewModel.disarmMeadowStone()
                    if (!isWorldInputLocked) {
                        viewModel.onOpenChest()
                        showChest = true
                    }
                },
                onOpenJournal = {
                    viewModel.disarmMeadowStone()
                    if (!isWorldInputLocked) {
                        viewModel.clearNotebookPulseHighlight()
                        showJournal = true
                    }
                },
                onOpenTaming = {
                    viewModel.disarmMeadowStone()
                    if (!isWorldInputLocked) viewModel.openTamingPanel()
                },
                onQuickStepTreeLevel = {
                    viewModel.disarmMeadowStone()
                    viewModel.stepQuickTestTreeLevel(it)
                },
                onEnterPanoramaOverview = {
                    viewModel.disarmMeadowStone()
                    viewModel.enterPanoramaOverview()
                },
                onOpenEvolutionGate = {
                    viewModel.disarmMeadowStone()
                    if (!isWorldInputLocked) viewModel.openEvolutionGate()
                },
                onToggleBgm = {
                    viewModel.disarmMeadowStone()
                    viewModel.toggleBgm()
                },
                modifier = Modifier
                    .zIndex(40f)
                    .alpha(stoneHudAlpha),
            )
        }

        // 9.005 Seamless Integrated Stone Snail Trace Overlay (takes over directly from resting meadow boulder on zoom)
        if (state.phase == WorldPhase.ACTIVE_WORLD && stoneSnail.isOverlayTakingOverStone) {
            ActiveStoneSnailTraceOverlay(
                stoneSnail = stoneSnail,
                treeLevel = state.treeLevel,
                cameraPanY = effectiveCameraPanY,
                onPointerDown = { viewModel.onStoneSnailPointerDown(it) },
                onPointerMove = { viewModel.onStoneSnailPointerMove(it) },
                onPointerUp = { viewModel.onStoneSnailPointerUp() },
                modifier = Modifier.zIndex(48f),
            )
        }

        // 9.006 Post-Completion Spotlight (GUIDED_REMEDIAL: full 4-phase merge flight; FREE_PLAY: brief center highlight -> auto-advance to (N+1)%10)
        if (state.phase == WorldPhase.ACTIVE_WORLD && stoneSnail.isEndingSpotlightOrFlightVisible) {
            val liveTargetMeadowToken = if (stoneSnail.isFreePlayMode) {
                null
            } else {
                stoneSnail.targetTokenUid?.let { uid ->
                    state.droppedTokens.firstOrNull { it.uid == uid && it.isNumber && !it.isAutoFeedingToTree }
                } ?: state.droppedTokens.firstOrNull {
                    it.isNumber && !it.isAutoFeedingToTree && it.numberValue == stoneSnail.activeTargetNumber
                }
            }
            StoneCompletionSpotlightAndFlightOverlay(
                stoneSnail = stoneSnail,
                targetToken = liveTargetMeadowToken,
                parentMode = state.parentMode,
                treeLevel = state.treeLevel,
                cameraPanY = effectiveCameraPanY,
                modifier = Modifier.zIndex(49f),
            )
        }

        // 9.007 FREE_PLAY Interactive Controls Overlay above celebration spotlight (2-tap real Knowledge Tree exit + 0–9 digit dock)
        if (state.phase == WorldPhase.ACTIVE_WORLD && stoneSnail.isOverlayTakingOverStone && stoneSnail.isFreePlayMode) {
            StoneFreePlayControlsOverlay(
                stoneSnail = stoneSnail,
                treeLevel = state.treeLevel,
                treeHeightFrac = animatedTreeHeightFrac,
                cameraPanY = effectiveCameraPanY,
                onSelectFreePlayDigit = { viewModel.selectFreePlayStoneDigit(it) },
                onTapFreePlayTreeExit = { viewModel.onTapFreePlayTreeExit() },
                onExitFreePlay = { viewModel.exitFreePlayStoneMinigame() },
                modifier = Modifier.zIndex(50f),
            )
        }

        // 9.01 Nighttime Deep-Blue Shading Veil over world objects + dst-out light cutouts for fireflies, flashlight & numbers
        val activeWaveFireflies = if (showCentralMeadowEntities) {
            state.activeBugs.filter { it.species == SpeciesId.FIREFLY && it.spawnDelaySec <= 0f }
        } else {
            emptyList()
        }
        val numberLightAnchors = if (showCentralMeadowEntities && state.dayNightProgress > 0.25f) {
            buildList {
                state.droppedTokens.forEach { if (it.isNumber) add(it.normX to it.normY) }
                state.fallingFruits.forEach { if (!it.isLetter) add(it.normX to it.normY) }
                state.numberBags.forEach { add(it.normX to it.normY) }
            }
        } else {
            emptyList()
        }
        val isInsectLodActiveNow = EntityWorldScaleConfig.isInsectLodActive(
            cameraZoom = animatedCameraZoom,
            treeCameraView = state.treeCameraView,
        )
        val hasTamedOwlNow = NightFireflyEngine.TAMED_OWL_ID in state.tamedAnimalIds
        val currentBugSizeMultiplier = state.parentMode.tuning.bugSizeMultiplier
        if (state.phase == WorldPhase.ACTIVE_WORLD && state.dayNightProgress > 0.25f) {
            NightEveningVeilOverlay(
                dayNightProgress = state.dayNightProgress,
                flashlightState = state.nightFlashlight,
                hasTamedOwl = hasTamedOwlNow,
                waveFireflies = activeWaveFireflies,
                numberLightAnchors = numberLightAnchors,
                showCentralMeadowFireflies = showCentralMeadowEntities && !isPanoramaMode,
                isLodMode = isInsectLodActiveNow,
                cameraZoom = animatedCameraZoom,
                treeCameraView = state.treeCameraView,
                bugSizeMultiplier = currentBugSizeMultiplier,
                cameraPanY = effectiveCameraPanY,
                overviewScale = animatedOverviewScale,
                duelZoom = animatedDuelZoom,
                duelPivotY = animatedDuelPivotY,
                modifier = Modifier
                    .zIndex(27.5f)
                    .alpha(entityAlpha),
            )
        }

        // 9.02 Nighttime Fireflies & Warm Finger Flashlight Beam (single batched 1/r^2 glow pass for LOD & tail-anchored detailed fireflies + soft number glow)
        if (showCentralMeadowEntities && state.phase == WorldPhase.ACTIVE_WORLD &&
            (!isPanoramaMode || activeWaveFireflies.isNotEmpty() || numberLightAnchors.isNotEmpty())
        ) {
            NightFireflyAndFlashlightOverlay(
                state = if (!isPanoramaMode) state.nightFlashlight else com.example.model.NightFlashlightState(),
                hasTamedOwl = hasTamedOwlNow,
                waveFireflies = activeWaveFireflies,
                numberLightAnchors = numberLightAnchors,
                dayNightProgress = state.dayNightProgress,
                isLodMode = isInsectLodActiveNow,
                cameraZoom = animatedCameraZoom,
                treeCameraView = state.treeCameraView,
                bugSizeMultiplier = currentBugSizeMultiplier,
                cameraPanY = effectiveCameraPanY,
                overviewScale = animatedOverviewScale,
                duelZoom = animatedDuelZoom,
                duelPivotY = animatedDuelPivotY,
                modifier = Modifier
                    .zIndex(28f)
                    .alpha(entityAlpha),
            )
        }

        // 9.03 "Giai Điệu Gọi Mưa" Interactive Sky Clouds & Rainbow Rain Celebration Toast
        if (showCentralMeadowEntities &&
            state.phase == WorldPhase.ACTIVE_WORLD &&
            !isPanoramaMode &&
            (state.rainMelody.clouds.isNotEmpty() || state.rainMelody.completionBannerSec > 0f)
        ) {
            RainMelodyCloudsOverlay(
                state = state.rainMelody,
                screenWidthPx = wPx,
                screenHeightPx = hPx,
                onTapCloud = { viewModel.onTapRainMelodyCloud(it) },
                modifier = Modifier
                    .zIndex(34f)
                    .alpha(entityAlpha),
            )
        }

        // 9.05 Tree-Mouth Rule Hint Badge for Reverse (Lv 9+ Crown Aura) & Even/Odd Filter (Lv 12+) waves
        if (showCentralMeadowEntities &&
            state.phase == WorldPhase.ACTIVE_WORLD &&
            !isPanoramaMode &&
            !state.isTreeDead &&
            !state.isRebirthingTree &&
            state.currentFeedRule != FeedRuleMode.ASCENDING &&
            entityAlpha > 0.01f
        ) {
            val badgeLabelRes = when (state.currentFeedRule) {
                FeedRuleMode.DESCENDING -> R.string.feed_rule_descending
                FeedRuleMode.EVEN_ONLY -> R.string.feed_rule_even_only
                FeedRuleMode.ODD_ONLY -> R.string.feed_rule_odd_only
                FeedRuleMode.ASCENDING -> null
            }
            val isDescending = state.currentFeedRule == FeedRuleMode.DESCENDING
            val badgeAccent = when (state.currentFeedRule) {
                FeedRuleMode.DESCENDING -> Color(0xFF7B1FA2)
                FeedRuleMode.EVEN_ONLY -> SkyBlue
                FeedRuleMode.ODD_ONLY -> Color(0xFF9C27B0)
                FeedRuleMode.ASCENDING -> LeafGreen
            }
            val badgeBg = if (isDescending) Color(0xFF4A148C).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.95f)
            val badgeBorder = if (isDescending) Color(0xFFFFD54F) else badgeAccent
            val badgeTextColor = if (isDescending) Color(0xFFFFF59D) else badgeAccent
            val mouthYFrac = TreeGeometryHelper.worldToScreenNormY(
                worldNormY = TreeGeometryHelper.treeMouthYNorm(state.treeStage, state.treeLevel),
                cameraPanY = effectiveCameraPanY,
            )
            if (badgeLabelRes != null && mouthYFrac <= 0.95f) {
                val badgeOffsetY = ((mouthYFrac - 0.085f) * hPx).roundToInt()
                    .coerceAtLeast(with(density) { 56.dp.toPx() }.roundToInt())
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, badgeOffsetY) }
                        .zIndex(38f)
                        .alpha(entityAlpha),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(2.2.dp, badgeBorder),
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("tree_feed_rule_badge"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            if (isDescending) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFFFFD54F),
                                    modifier = Modifier.size(16.dp),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = null,
                                    tint = Color(0xFFFFD54F),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = stringResource(badgeLabelRes),
                                fontFamily = Baloo2FontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeTextColor,
                            )
                        }
                    }
                }
            }
        }

        // 9.1 Directional Scene Picker Overlay (spring-animated directional arrows radiating around the landscape)
        if (state.phase == WorldPhase.ACTIVE_WORLD) {
            ScenePickerDirectionOverlay(
                visible = camNav.isScenePickerOpen,
                currentScene = camNav.currentScene,
                onSelectScene = { viewModel.navigateToScene(it) },
                onClose = { viewModel.closeScenePicker() },
                modifier = Modifier.zIndex(42f),
            )
        }

        // 9.15 Single Floating Compass / "X" Navigation Trigger (sits above picker overlay and morphs in-place)
        if (state.phase == WorldPhase.ACTIVE_WORLD) {
            FloatingSceneNavButton(
                isScenePickerOpen = camNav.isScenePickerOpen,
                isTransitioning = camNav.isTransitioning,
                currentScene = camNav.currentScene,
                isLocked = SatelliteSceneRenderPolicy.shouldLockSatelliteScenePicker(camNav, state.treeLevel),
                onToggle = { if (!isPanoramaMode && !isEvolutionCelebrating) viewModel.toggleScenePicker() },
                modifier = Modifier
                    .zIndex(43f)
                    .alpha(if (isPanoramaMode || isEvolutionCelebrating) 0.16f else 1f),
            )
        }

        // 9.18 Top-most Touch-Blocking Panorama Overview Exit Overlay (hidden during Sprint C2 celebration so taps cannot abort early)
        if (state.phase == WorldPhase.ACTIVE_WORLD && isPanoramaMode && !isEvolutionCelebrating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(60f)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                            viewModel.exitPanoramaOverview()
                        }
                    }
                    .displayCutoutPadding()
                    .padding(bottom = 14.dp)
                    .testTag("panorama_exit_overlay"),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    color = Color(0xCC0F273D),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.78f)),
                    shadowElevation = 6.dp,
                ) {
                    Text(
                        text = stringResource(R.string.panorama_tap_to_return),
                        fontFamily = Baloo2FontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // 9.19 Sprint C2: Silent Touch-Lock during Evolution Celebration (prevents background drags & early Panorama abort)
        if (state.phase == WorldPhase.ACTIVE_WORLD && isEvolutionCelebrating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(61f)
                    .pointerInput(Unit) {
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
                    .testTag("evolution_celebration_touch_lock"),
            )
        }

        // 9.2 Mini Animal Taming / Summoning 2-Step Panel (Icon Grid -> Spelling Board, unlocked at Level 7+)
        if (state.tamingPanel.isOpen) {
            BackHandler {
                if (state.tamingPanel.panelMode == TamingPanelMode.SPELLING) {
                    viewModel.returnToTamingGrid()
                } else {
                    viewModel.closeTamingPanel()
                }
            }
        }
        AnimalTamingMiniPanel(
            state = state,
            onSelectGridAnimal = { viewModel.onSelectTamingGridAnimal(it) },
            onBackToGrid = { viewModel.returnToTamingGrid() },
            onTapLetter = { viewModel.onTapTamingLetter(it) },
            onTapFilledSlot = { viewModel.onTapFilledTamingSlot(it) },
            onAdvanceAfterSuccess = { viewModel.advanceTamingAfterSuccess() },
            onRecallStoredAnimal = { viewModel.recallStoredTamedAnimal(it) },
            onRecallAllStored = { viewModel.recallAllStoredTamedAnimals() },
            onReplayTargetLetterHint = { viewModel.onReplayTamingNextLetterHint() },
            onClose = { viewModel.closeTamingPanel() },
            modifier = Modifier
                .align(Alignment.Center)
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .zIndex(44f),
        )

        // 9.5 Gentle Dead-Tree Revival Card ("Cây héo khô" + big friendly "Gieo Hạt Hồi Sinh" button)
        if (showCentralMeadowEntities &&
            state.phase == WorldPhase.ACTIVE_WORLD &&
            state.isTreeDead &&
            !state.isRebirthingTree &&
            !isWorldInputLocked
        ) {
            DeadTreeReviveCard(
                onReviveClick = { viewModel.onReviveDeadTreePressed() },
                modifier = Modifier
                    .align(Alignment.Center)
                    .zIndex(45f)
                    .alpha(entityAlpha),
            )
        }

        // 9.9 Sprint C2: Compose Canvas Panorama Evolution Celebration Aura + Rising Stars & Young Leaves
        val activeCelebration = state.evolutionCelebration
        if (state.phase == WorldPhase.ACTIVE_WORLD && activeCelebration != null) {
            EvolutionCelebrationCanvasOverlay(
                celebration = activeCelebration,
                treeLevel = state.treeLevel,
                cameraPanY = effectiveCameraPanY,
                overviewScale = animatedOverviewScale,
                modifier = Modifier.zIndex(48f),
            )
        }

        // 10. Confetti Layer
        WorldConfettiOverlay(
            triggerKey = state.confettiBurstKey,
            modifier = Modifier.zIndex(50f),
        )

        // 10.2 Sprint C2: 1-Line Touch-Through Evolution Celebration Ribbon (~52dp below top HUD)
        if (state.phase == WorldPhase.ACTIVE_WORLD) {
            EvolutionCelebrationRibbon(
                ribbon = state.evolutionRibbon,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(55f),
            )
        }

        // 10.5 Sprint C1: Evolution Keystone Spelling Gate Overlay (above Radar & Spider, blocks background touch)
        val activeEvolutionGate = state.pendingEvolutionGate
        if (state.isEvolutionGateModalOpen && activeEvolutionGate != null) {
            BackHandler {
                viewModel.closeEvolutionGate()
            }
            EvolutionKeystoneOverlay(
                gate = activeEvolutionGate,
                onSelectOrDropLetter = { tileUid, slotIdx ->
                    viewModel.onSelectOrDropEvolutionLetter(tileUid, slotIdx)
                },
                onSpeakWord = { viewModel.speakEvolutionKeystoneWord() },
                onClose = { viewModel.closeEvolutionGate() },
                modifier = Modifier.zIndex(62f),
            )
        }
        }
    }

    ParallaxPerfDebugOverlay(
        parallaxEnabled = isParallaxEnabled,
        onToggleParallax = { isParallaxEnabled = !isParallaxEnabled },
        modifier = Modifier
            .align(Alignment.TopEnd)
            .zIndex(99f),
    )
    }

    // Interactive Modals
    if (showChest) {
        WoodenChestModal(
            state = state,
            onTapLetter = { viewModel.onTapChestLetter(it) },
            onPlantKnowledgeSeed = { viewModel.reviveTreeWithSeed() },
            onSelectPlantSeed = { seedType -> viewModel.startSeedPlanting(seedType) },
            onPlantSeedLockedHint = { msg -> viewModel.audioManager.speak(msg) },
            onDismiss = { showChest = false },
        )
    }

    if (showJournal) {
        CreatureJournalModal(
            state = state,
            onPlaySpeciesSound = { viewModel.audioManager.playSpeciesSoundEffect(it) },
            onSpeakPrompt = { viewModel.audioManager.speak(it) },
            onMasteredSpecies = { viewModel.markSpeciesSpokenMastered(it) },
            onPageTurn = { viewModel.audioManager.playPageTurnRustle() },
            parrotVoiceEngine = viewModel.parrotVoiceEngine,
            audioManager = viewModel.audioManager,
            onJournalSpeciesSpoken = { speciesId, entryId ->
                viewModel.onJournalSpeciesSpoken(speciesId = speciesId, entryId = entryId)
            },
            onOpenColoring = { creatureId ->
                showJournal = false
                activeColoringCreatureId = creatureId
            },
            onDismiss = { showJournal = false },
        )
    }

    val coloringId = activeColoringCreatureId
    if (coloringId != null) {
        ColoringScreen(
            creatureId = coloringId,
            unlockedEntryIds = state.unlockedJournalIds + state.unlockedKeystoneIds,
            audioManager = viewModel.audioManager,
            onBack = { activeColoringCreatureId = null },
            modifier = Modifier.zIndex(120f),
        )
    }

    if (showAvatar) {
        ProfileModal(
            state = state,
            onProfileNameChange = { viewModel.setProfileName(it) },
            onSelectAvatar = { viewModel.selectAvatar(it) },
            onPickAvatarPhoto = { viewModel.pickAvatarPhoto(it) },
            onOpenSettings = {
                showAvatar = false
                showSettings = true
            },
            onDismiss = { showAvatar = false },
        )
    }

    if (showSettings) {
        SettingsModal(
            state = state,
            onToggleTts = { viewModel.setTtsEnabled(it) },
            onToggleSfx = { viewModel.setSfxEnabled(it) },
            onVoiceVolumeChange = { viewModel.setVoiceVolume(it) },
            onMusicVolumeChange = { viewModel.setMusicVolume(it) },
            onToggleBgm = { viewModel.setBgmEnabled(it) },
            onBgmVolumeChange = { viewModel.setBgmVolume(it) },
            onSelectParentMode = { viewModel.setParentMode(it) },
            onChangeParentPin = { viewModel.setParentPin(it) },
            onChangeFrogDelays = { s, l -> viewModel.setFrogDelays(s, l) },
            onResetWorld = { viewModel.resetWorld() },
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun NumberBagMeadowItem(
    bag: NumberBagItem,
    wPx: Float,
    hPx: Float,
    cameraPanY: Float = 0f,
    zIndex: Float,
    alpha: Float = 1f,
    onTap: () -> Unit,
    onDragStart: () -> Unit,
    onDragMove: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val sizeDp = 58.dp
    val sPx = with(density) { sizeDp.toPx() }
    val bx = (bag.normX * wPx - sPx / 2f).roundToInt()
    val by = (TreeGeometryHelper.worldToScreenNormY(bag.normY, cameraPanY) * hPx - sPx / 2f).roundToInt()

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .zIndex(zIndex)
            .alpha(alpha)
            .offset { IntOffset(bx, by) }
            .size(sizeDp)
            .scale(if (bag.isDragging) 1.18f else 1.0f)
            .pointerInput(bag.uid) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    onDragStart()
                    var totalMoved = 0f
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                change.consume()
                                totalMoved += delta.getDistance()
                                onDragMove(delta.x, delta.y)
                            }
                        }
                        if (totalMoved < slop) {
                            onTap()
                        }
                    } finally {
                        onDragEnd()
                    }
                }
            }
            .testTag("number_bag_${bag.uid}"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Ground shadow when resting
            if (!bag.isDragging) {
                drawOval(
                    color = Color(0x44142E14),
                    topLeft = Offset(w * 0.16f, h * 0.80f),
                    size = Size(w * 0.68f, h * 0.16f),
                )
            }
            // Golden pouch top ruffle + ribbon
            drawOval(
                color = Color(0xFFFFCA28),
                topLeft = Offset(w * 0.28f, h * 0.10f),
                size = Size(w * 0.44f, h * 0.22f),
            )
            // Chunky glowing treasure pouch body
            drawRoundRect(
                color = Color(0xFFFFFFFF),
                topLeft = Offset(w * 0.13f, h * 0.24f),
                size = Size(w * 0.74f, h * 0.62f),
                cornerRadius = CornerRadius(w * 0.26f, w * 0.26f),
            )
            drawRoundRect(
                color = HoneyOrange,
                topLeft = Offset(w * 0.16f, h * 0.27f),
                size = Size(w * 0.68f, h * 0.56f),
                cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
            )
            // Ribbon tie across neck
            drawRoundRect(
                color = BerryPink,
                topLeft = Offset(w * 0.25f, h * 0.24f),
                size = Size(w * 0.50f, h * 0.10f),
                cornerRadius = CornerRadius(8f, 8f),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Túi Số 10 chú bọ",
                tint = SunYellow,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "${bag.bugsEquivalent}",
                fontFamily = Baloo2FontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
            )
        }
    }
}

private fun DepthLane.zIndexValue(): Float = when (this) {
    DepthLane.FAR_BACK -> 1f
    DepthLane.BACK -> 2f
    DepthLane.TREE_LEVEL -> 5f
    DepthLane.FOREGROUND -> 6f
}

private fun groundNormYToZIndex(
    normY: Float,
    offset: Float = 0.22f,
    rootZ: Float = 3.44f,
): Float = when {
    normY <= (DepthLane.FAR_BACK.groundY + DepthLane.BACK.groundY) * 0.5f -> DepthLane.FAR_BACK.zIndexValue() + offset
    normY < TreeGeometryHelper.TREE_GROUND_Y - 0.012f -> DepthLane.BACK.zIndexValue() + offset
    normY <= TreeGeometryHelper.TREE_GROUND_Y + 0.025f -> rootZ
    normY <= (DepthLane.TREE_LEVEL.groundY + DepthLane.FOREGROUND.groundY) * 0.5f -> DepthLane.TREE_LEVEL.zIndexValue() + offset
    else -> DepthLane.FOREGROUND.zIndexValue() + offset
}

@Composable
private fun DroppedTokenMeadowItem(
    token: DroppedToken,
    wPx: Float,
    hPx: Float,
    cameraPanY: Float = 0f,
    nowMs: Long,
    zIndex: Float,
    alpha: Float = 1f,
    parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    dayNightProgress: Float = 0f,
    resolveTargetUid: (Float, Float) -> Long,
    onPointerDown: () -> Unit = {},
    onTapUid: (Long) -> Unit,
    onDragStartUid: (Long) -> Unit,
    onDragMoveUid: (Long, Float, Float) -> Unit,
    onDragEndUid: (Long) -> Unit,
    isHintHighlighted: Boolean = false,
    forceCountingDots: Boolean = false,
) {
    val density = LocalDensity.current
    val tokenText = if (token.isNumber) (token.displayLabel ?: "${token.numberValue}") else token.letterChar
    val isExprCard = tokenText.length >= 3
    val tokenScale = EntityWorldScaleConfig.numberTokenScaleMultiplier(parentMode, token.isNumber)
    val boxWidthDp = EntityWorldScaleConfig.tokenBoxWidthDp(isExprCard, parentMode, token.isNumber)
    val boxHeightDp = EntityWorldScaleConfig.tokenBoxHeightDp(parentMode, token.isNumber)
    val tWidthPx = with(density) { boxWidthDp.dp.toPx() }
    val tHeightPx = with(density) { boxHeightDp.dp.toPx() }
    val tx = (token.normX * wPx - tWidthPx / 2f).roundToInt()
    val ty = (TreeGeometryHelper.worldToScreenNormY(token.normY, cameraPanY) * hPx - tHeightPx / 2f).roundToInt()
    val currentTx by rememberUpdatedState(tx)
    val currentTy by rememberUpdatedState(ty)
    val currentResolveTargetUid by rememberUpdatedState(resolveTargetUid)
    val currentOnPointerDown by rememberUpdatedState(onPointerDown)
    val currentOnTapUid by rememberUpdatedState(onTapUid)
    val currentOnDragStartUid by rememberUpdatedState(onDragStartUid)
    val currentOnDragMoveUid by rememberUpdatedState(onDragMoveUid)
    val currentOnDragEndUid by rememberUpdatedState(onDragEndUid)
    val isRejected = nowMs < token.rejectedUntilMs
    val fillColor = when {
        isRejected -> Color(0xFFFF3B30)
        token.isGlowing -> Color(0xFFFFEA00)
        else -> CardAccentPalette[token.colorIndex % CardAccentPalette.size]
    }
    val expireAlpha = if (!token.isAutoFeedingToTree && token.remainingLifetimeSec < 25f) {
        (token.remainingLifetimeSec / 25f).coerceIn(0.35f, 1f)
    } else {
        1f
    }
    val parabolaPose = if (token.isAutoFeedingToTree) {
        if (token.isAutoFeedRejecting) {
            GentleTokenFlight.evaluateRejectJump(
                startX = token.feedStartX,
                startY = token.feedStartY,
                targetX = 0.5f,
                targetY = 0.5f,
                progress = token.feedProgress,
            )
        } else {
            GentleTokenFlight.evaluateParabola(
                startX = token.feedStartX,
                startY = token.feedStartY,
                targetX = 0.5f,
                targetY = 0.5f,
                progress = token.feedProgress,
            )
        }
    } else {
        null
    }
    val flightAlpha = parabolaPose?.alpha ?: 1f
    val showDots = token.isNumber && (token.showCountingDots || forceCountingDots) && token.numberValue in 1..10
    val useSoftBubble = token.isNumber && parentMode == ParentDifficultyMode.GENTLE
    val numberSoftGlow = if (token.isNumber) (0.28f + 0.34f * dayNightProgress) else 0f

    OutlinedGlyphToken(
        text = tokenText,
        fillColor = fillColor,
        depthLane = token.depthLane,
        tiltZDeg = token.tiltZDeg,
        isSettled = token.isSettled,
        isDragging = token.isDragging,
        fadeAlpha = expireAlpha * flightAlpha * alpha,
        showCountingDots = showDots,
        countingDotCount = if (showDots) token.numberValue.coerceIn(0, 10) else 0,
        isHintHighlighted = isHintHighlighted,
        lockRestingTilt = token.isNumber,
        tokenScale = tokenScale,
        useSoft3dBubbleStyle = useSoftBubble,
        isFlyingToTree = token.isAutoFeedingToTree,
        parabolaScale = parabolaPose?.scale ?: 1.0f,
        gentleShakeSec = token.gentleShakeSec,
        gentlePulseSec = token.gentlePulseSec,
        stoneGuideGlowSec = token.stoneGuideGlowSec,
        softGlowAlpha = numberSoftGlow,
        modifier = Modifier
            .zIndex(zIndex)
            .offset { IntOffset(tx, ty) }
            .pointerInput(token.uid, token.isAutoFeedingToTree) {
                if (token.isAutoFeedingToTree) return@pointerInput
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    currentOnPointerDown()
                    val screenX = currentTx + down.position.x
                    val screenY = currentTy + down.position.y
                    val activeUid = currentResolveTargetUid(screenX, screenY)
                    var totalMoved = 0f
                    var hasStartedDrag = false
                    var pendingDx = 0f
                    var pendingDy = 0f
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                change.consume()
                                totalMoved += delta.getDistance()
                                if (!hasStartedDrag) {
                                    pendingDx += delta.x
                                    pendingDy += delta.y
                                    if (totalMoved >= slop) {
                                        hasStartedDrag = true
                                        currentOnDragStartUid(activeUid)
                                        currentOnDragMoveUid(activeUid, pendingDx, pendingDy)
                                    }
                                } else {
                                    currentOnDragMoveUid(activeUid, delta.x, delta.y)
                                }
                            }
                        }
                        if (!hasStartedDrag && totalMoved < slop) {
                            currentOnTapUid(activeUid)
                        }
                    } finally {
                        if (hasStartedDrag) {
                            currentOnDragEndUid(activeUid)
                        }
                    }
                }
            }
            .testTag(if (token.isNumber) "token_num_${token.numberValue}" else "token_let_${token.letterChar}"),
    )
}

@Composable
private fun DroppedSeedMeadowItem(
    seed: DroppedSeed,
    wPx: Float,
    hPx: Float,
    cameraPanY: Float = 0f,
    zIndex: Float,
    alpha: Float = 1f,
    onTap: () -> Unit,
    onDragStart: () -> Unit,
    onDragMove: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    val density = LocalDensity.current
    val sPx = with(density) { 52.dp.toPx() }
    val sx = (seed.normX * wPx - sPx / 2f).roundToInt()
    val sy = (TreeGeometryHelper.worldToScreenNormY(seed.normY, cameraPanY) * hPx - sPx / 2f).roundToInt()

    UnboxedSeedToken(
        kind = seed.kind,
        depthLane = seed.depthLane,
        tiltZDeg = if (seed.isDragging) 0f else seed.tiltZDeg,
        isSettled = seed.isSettled && !seed.isDragging,
        plantSeedType = seed.plantSeedType,
        modifier = Modifier
            .zIndex(zIndex)
            .alpha(alpha)
            .offset { IntOffset(sx, sy) }
            .scale(if (seed.isDragging) 1.22f else 1f)
            .pointerInput(seed.uid) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    onDragStart()
                    var totalMoved = 0f
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break
                            if (!change.pressed) {
                                change.consume()
                                break
                            }
                            val delta = change.positionChange()
                            if (delta != Offset.Zero) {
                                change.consume()
                                totalMoved += delta.getDistance()
                                onDragMove(delta.x, delta.y)
                            }
                        }
                        if (totalMoved < slop) {
                            onTap()
                        }
                    } finally {
                        onDragEnd()
                    }
                }
            }
            .testTag("dropped_seed_${seed.uid}"),
    )
}

@Composable
private fun DeadTreeReviveCard(
    onReviveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulse = rememberInfiniteTransition(label = "revive_btn_pulse")
    val buttonScale by pulse.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "revive_scale",
    )

    Surface(
        color = Color(0xFFFFFBF2).copy(alpha = 0.96f),
        shape = RoundedCornerShape(32.dp),
        border = BorderStroke(3.5.dp, Color(0xFFD7B88E)),
        shadowElevation = 12.dp,
        modifier = modifier
            .displayCutoutPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .widthIn(max = 320.dp)
            .testTag("dead_tree_card"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            // Soft warm storybook emblem showing a hopeful sprouting seed
            Surface(
                color = Color(0xFFFFF1D6),
                shape = CircleShape,
                border = BorderStroke(2.5.dp, Color(0xFFE6C58D)),
                modifier = Modifier.size(52.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    val cx = size.width * 0.5f
                    val soilY = size.height * 0.78f
                    // Warm mound of soil
                    drawOval(
                        color = Color(0xFF9C7248),
                        topLeft = Offset(size.width * 0.14f, soilY - size.height * 0.12f),
                        size = Size(size.width * 0.72f, size.height * 0.28f),
                    )
                    // Golden seed nestled in soil
                    drawOval(
                        color = Color(0xFFD99B3C),
                        topLeft = Offset(cx - size.width * 0.14f, soilY - size.height * 0.20f),
                        size = Size(size.width * 0.28f, size.height * 0.24f),
                    )
                    // Fresh tiny green sprout rising out
                    drawLine(
                        color = Color(0xFF3FA34D),
                        start = Offset(cx, soilY - size.height * 0.18f),
                        end = Offset(cx, size.height * 0.30f),
                        strokeWidth = size.width * 0.085f,
                        cap = StrokeCap.Round,
                    )
                    drawOval(
                        color = Color(0xFF5CCB5F),
                        topLeft = Offset(cx - size.width * 0.28f, size.height * 0.18f),
                        size = Size(size.width * 0.28f, size.height * 0.18f),
                    )
                    drawOval(
                        color = Color(0xFF47B34E),
                        topLeft = Offset(cx, size.height * 0.16f),
                        size = Size(size.width * 0.28f, size.height * 0.18f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.tree_dead_title),
                fontFamily = Baloo2FontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF5D4037),
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("dead_tree_title"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = Color(0xFF2E9E4B),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(3.dp, Color.White),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .scale(buttonScale)
                    .clickable(onClick = onReviveClick)
                    .testTag("revive_seed_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = stringResource(R.string.tree_dead_revive_button),
                        tint = SunYellow,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.tree_dead_revive_button),
                        fontFamily = Baloo2FontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun FallingFruitMeadowItem(
    fruit: FallingFruit,
    wPx: Float,
    hPx: Float,
    cameraPanY: Float = 0f,
    zIndex: Float,
    alpha: Float = 1f,
    parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    dayNightProgress: Float = 0f,
) {
    val density = LocalDensity.current
    val isNumberFruit = !fruit.isLetter
    val tokenScale = EntityWorldScaleConfig.numberTokenScaleMultiplier(parentMode, isNumberFruit)
    val boxSizeDp = EntityWorldScaleConfig.tokenBoxHeightDp(parentMode, isNumberFruit)
    val fPx = with(density) { boxSizeDp.dp.toPx() }
    val fx = (fruit.normX * wPx - fPx / 2f).roundToInt()
    val fy = (TreeGeometryHelper.worldToScreenNormY(fruit.normY, cameraPanY) * hPx - fPx / 2f).roundToInt()
    val fillColor = CardAccentPalette[fruit.colorIndex % CardAccentPalette.size]

    OutlinedGlyphToken(
        text = if (fruit.isLetter) fruit.letterChar else "${fruit.numberValue}",
        fillColor = fillColor,
        depthLane = fruit.targetLane,
        tiltZDeg = fruit.tiltZDeg,
        isSettled = false,
        isDragging = false,
        fadeAlpha = alpha,
        tokenScale = tokenScale,
        useSoft3dBubbleStyle = isNumberFruit && parentMode == ParentDifficultyMode.GENTLE,
        softGlowAlpha = if (isNumberFruit) (0.24f + 0.34f * dayNightProgress) else 0f,
        modifier = Modifier
            .zIndex(zIndex)
            .offset { IntOffset(fx, fy) },
    )
}

@Composable
private fun Modifier.clickableNoIndication(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = this.clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    enabled = enabled,
    onClick = onClick,
)

