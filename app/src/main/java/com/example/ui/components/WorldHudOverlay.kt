package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.EnvCombinedIconState
import com.example.model.EnvironmentCycleEngine
import com.example.model.FrogDuelRules
import com.example.model.TameableAnimal
import com.example.model.TamingCatalog
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import com.example.model.WorldScene
import com.example.model.WorldUiState
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunYellow
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class EnvSliderDrawer {
    NONE,
    TIME,
    WEATHER,
}

@Composable
fun WorldHudOverlay(
    state: WorldUiState,
    isChestModalOpen: Boolean,
    onAvatarTap: () -> Unit,
    onDayNightChange: (Float) -> Unit,
    onWeatherChange: (Float) -> Unit,
    onOpenChest: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenTaming: () -> Unit = {},
    onQuickStepTreeLevel: (Int) -> Unit = {},
    onEnterPanoramaOverview: () -> Unit = {},
    onOpenEvolutionGate: () -> Unit = {},
    onToggleBgm: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var isEnvControlsExpanded by remember { mutableStateOf(false) }
    var activeDrawer by remember { mutableStateOf(EnvSliderDrawer.NONE) }

    val camNav = state.cameraNav
    val isPanoramaMode = state.treeCameraView == TreeCameraView.PANORAMA_OVERVIEW
    val isEvolutionCelebrating = state.evolutionCelebration != null
    LaunchedEffect(camNav.isScenePickerOpen, camNav.isTransitioning, isPanoramaMode, isEvolutionCelebrating) {
        if (camNav.isScenePickerOpen || camNav.isTransitioning || isPanoramaMode || isEvolutionCelebrating) {
            isEnvControlsExpanded = false
            activeDrawer = EnvSliderDrawer.NONE
        }
    }

    // Smoothly hide all unrelated secondary HUD controls in lockstep (~220ms) with world entities
    // whenever scene picker is open or camera is transitioning, and gently dim HUD during PANORAMA_OVERVIEW
    // or Sprint C2 Evolution Celebration.
    val baseHudAlpha = if (camNav.isTransitioning) 0f else camNav.entityVisibilityAlpha.coerceIn(0f, 1f)
    val panoramaDimAlpha by animateFloatAsState(
        targetValue = if (isPanoramaMode || isEvolutionCelebrating) 0.16f else 1f,
        animationSpec = tween(durationMillis = 280),
        label = "hud_panorama_dim",
    )
    val hudAlpha = baseHudAlpha * panoramaDimAlpha
    val hudInteractive = !camNav.isInputLocked && !isPanoramaMode && !isEvolutionCelebrating && baseHudAlpha > 0.5f

    if (hudAlpha <= 0.001f) return

    val centerBannerBusy = FrogDuelRules.isDuelActive(state.activeFrogs) ||
        state.squirrelDuel.isActive ||
        state.eagleMinigame.isActive

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = hudAlpha }
            .displayCutoutPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        // TOP-RIGHT CLUSTER: Compact XP + Wave Progress Dots Pill + Quick Level Pill, aligned beside the 52dp Compass
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 58.dp),
        ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Compact XP Bar + 4 Glowing Wave Progress Dots (only in main Knowledge Tree meadow when center banner is free)
            if (camNav.currentScene == WorldScene.CENTRAL_MEADOW && !centerBannerBusy) {
                val xpFraction by animateFloatAsState(
                    targetValue = TreeGeometryHelper.xpProgressInLevel(state.xp, state.treeLevel),
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    label = "hud_xp_progress",
                )
                val targetDots = state.wavesTargetInLevel.coerceIn(1, 6)
                val completedDots = state.wavesCompletedInLevel.coerceIn(0, targetDots)
                Surface(
                    color = Color.White.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, Color.White),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .height(30.dp)
                        .testTag("hud_wave_xp_pill"),
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        // 4 small glowing wave completion dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("hud_wave_dots"),
                        ) {
                            for (dotIdx in 0 until targetDots) {
                                val lit = dotIdx < completedDots
                                val dotColor by animateColorAsState(
                                    targetValue = if (lit) HoneyOrange else Color(0xFFD7E2D0),
                                    animationSpec = tween(220),
                                    label = "wave_dot_$dotIdx",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(if (lit) 7.5.dp else 6.5.dp)
                                        .background(dotColor, CircleShape),
                                )
                            }
                        }
                        // Slim smooth XP bar toward next level
                        Box(
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .width(52.dp)
                                .height(5.dp)
                                .background(Color(0xFFE3ECD9), RoundedCornerShape(3.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width((52f * xpFraction.coerceIn(0.06f, 1f)).dp)
                                    .height(5.dp)
                                    .background(LeafGreen, RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                }
            }

            // SLIM COMPACT QUICK LEVEL PILL: [-] Lv.X/16 [+]
            Surface(
                color = Color.White.copy(alpha = 0.88f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, Color.White),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .height(30.dp)
                    .testTag("hud_quick_level_pill"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 3.dp),
                ) {
                    Surface(
                        color = if (state.treeLevel > TreeGeometryHelper.MIN_TREE_LEVEL) {
                            LeafGreen.copy(alpha = 0.16f)
                        } else {
                            Color.LightGray.copy(alpha = 0.25f)
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(enabled = hudInteractive && state.treeLevel > TreeGeometryHelper.MIN_TREE_LEVEL) {
                                onQuickStepTreeLevel(-1)
                            }
                            .testTag("quick_level_down"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "-",
                                fontFamily = Baloo2FontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (state.treeLevel > TreeGeometryHelper.MIN_TREE_LEVEL) ForestInk else Color.Gray,
                            )
                        }
                    }
                    Text(
                        text = "Lv.${state.treeLevel}/16",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestInk,
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .testTag("quick_level_label"),
                    )
                    Surface(
                        color = if (state.treeLevel < TreeGeometryHelper.MAX_TREE_LEVEL) {
                            HoneyOrange.copy(alpha = 0.18f)
                        } else {
                            Color.LightGray.copy(alpha = 0.25f)
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .size(24.dp)
                            .clickable(enabled = hudInteractive && state.treeLevel < TreeGeometryHelper.MAX_TREE_LEVEL) {
                                onQuickStepTreeLevel(1)
                            }
                            .testTag("quick_level_up"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+",
                                fontFamily = Baloo2FontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (state.treeLevel < TreeGeometryHelper.MAX_TREE_LEVEL) HoneyOrange else Color.Gray,
                            )
                        }
                    }
                }
            }
        }

            val pendingGate = state.pendingEvolutionGate
            if (pendingGate != null && !state.isEvolutionGateModalOpen) {
                EvolutionGateHudBadge(
                    toLevel = pendingGate.spec.toLevel,
                    enabled = hudInteractive,
                    onClick = onOpenEvolutionGate,
                )
            }
        }

        // TOP-LEFT STREAMLINED COLUMN: Row(Profile Avatar + Time & Weather) on top, Creature Journal Book directly below Avatar
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // 1. Profile Avatar Button (compact 42.dp visual)
                Surface(
                    color = Color.White.copy(alpha = 0.94f),
                    shape = CircleShape,
                    border = BorderStroke(2.dp, Color.White),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(42.dp)
                        .clickable(enabled = hudInteractive, onClick = onAvatarTap)
                        .testTag("hud_avatar_button"),
                ) {
                    ProfileAvatarView(
                        species = state.selectedAvatar,
                        customAvatarPath = state.customAvatarPath,
                        contentDescription = state.displayProfileName,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // 2. Single Combined Weather + Time Button (6 dynamic status icons)
                // Tapping expands the 2 separate Time & Weather buttons for independent adjustment.
                val combinedState = EnvironmentCycleEngine.resolveCombinedIconState(
                    dayNightProgress = state.dayNightProgress,
                    weatherProgress = state.weatherProgress,
                )
                val (combinedBg, combinedBorderTint) = when (combinedState) {
                    EnvCombinedIconState.SUNNY_MORNING -> Color(0xFFFFFBEB) to Color(0xFFF59E0B)
                    EnvCombinedIconState.SUNNY_AFTERNOON -> Color(0xFFFFF3E0) to Color(0xFFEA580C)
                    EnvCombinedIconState.RAIN_MORNING -> Color(0xFFE0F2FE) to Color(0xFF38BDF8)
                    EnvCombinedIconState.RAIN_AFTERNOON -> Color(0xFFE2E8F0) to Color(0xFF64748B)
                    EnvCombinedIconState.CLEAR_NIGHT -> Color(0xFF1E2952) to Color(0xFFFDE047)
                    EnvCombinedIconState.RAIN_NIGHT -> Color(0xFF1B2848) to Color(0xFF93C5FD)
                }
                val combinedStateLabel = stringResource(
                    when (combinedState) {
                        EnvCombinedIconState.SUNNY_MORNING -> R.string.env_state_sunny_morning
                        EnvCombinedIconState.SUNNY_AFTERNOON -> R.string.env_state_sunny_afternoon
                        EnvCombinedIconState.RAIN_MORNING -> R.string.env_state_rain_morning
                        EnvCombinedIconState.RAIN_AFTERNOON -> R.string.env_state_rain_afternoon
                        EnvCombinedIconState.CLEAR_NIGHT -> R.string.env_state_clear_night
                        EnvCombinedIconState.RAIN_NIGHT -> R.string.env_state_rain_night
                    },
                )
                val combinedDesc = stringResource(R.string.cd_env_combined_toggle, combinedStateLabel)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp),
                ) {
                    Surface(
                        color = combinedBg.copy(alpha = 0.96f),
                        shape = CircleShape,
                        border = BorderStroke(
                            width = if (isEnvControlsExpanded) 2.2.dp else 1.5.dp,
                            color = if (isEnvControlsExpanded) combinedBorderTint else Color.White,
                        ),
                        shadowElevation = if (isEnvControlsExpanded) 6.dp else 4.dp,
                        modifier = Modifier
                            .size(44.dp)
                            .clickable(enabled = hudInteractive) {
                                val nextOpen = !isEnvControlsExpanded
                                isEnvControlsExpanded = nextOpen
                                if (!nextOpen) {
                                    activeDrawer = EnvSliderDrawer.NONE
                                }
                            }
                            .testTag("hud_env_combined_toggle"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CombinedEnvStatusIcon(
                                iconState = combinedState,
                                contentDescription = combinedDesc,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }

                // 2.5 Quick One-Tap Background Music (BGM) Mute/Unmute Toggle
                BgmQuickToggleButton(
                    isEnabled = state.bgmEnabled,
                    interactive = hudInteractive,
                    onClick = onToggleBgm,
                    testTagName = "hud_bgm_toggle_button",
                )

                // 3. Expanded Separate Time & Weather Buttons
                AnimatedVisibility(
                    visible = isEnvControlsExpanded,
                    enter = expandHorizontally(
                        expandFrom = Alignment.Start,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ) + fadeIn(tween(160)),
                    exit = shrinkHorizontally(
                        shrinkTowards = Alignment.Start,
                        animationSpec = tween(180),
                    ) + fadeOut(tween(120)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("hud_env_expanded_controls"),
                    ) {
                        val timeIcon: ImageVector
                        val timeTint: Color
                        val timeBg: Color
                        when {
                            state.dayNightProgress < EnvironmentCycleEngine.MORNING_MAX_PROGRESS -> {
                                timeIcon = Icons.Rounded.WbSunny
                                timeTint = Color(0xFFF59E0B)
                                timeBg = Color(0xFFFFFBEB)
                            }
                            state.dayNightProgress < EnvironmentCycleEngine.AFTERNOON_MAX_PROGRESS -> {
                                timeIcon = Icons.Rounded.WbTwilight
                                timeTint = Color(0xFFEA580C)
                                timeBg = Color(0xFFFFF7ED)
                            }
                            else -> {
                                timeIcon = Icons.Rounded.NightlightRound
                                timeTint = Color(0xFF4338CA)
                                timeBg = Color(0xFFEEF2FF)
                            }
                        }
                        val timeExpanded = activeDrawer == EnvSliderDrawer.TIME
                        Surface(
                            color = timeBg.copy(alpha = 0.95f),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(
                                width = if (timeExpanded) 2.dp else 1.4.dp,
                                color = if (timeExpanded) timeTint else Color.White,
                            ),
                            shadowElevation = if (timeExpanded) 5.dp else 3.dp,
                            modifier = Modifier.height(44.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable(enabled = hudInteractive) {
                                            activeDrawer = if (timeExpanded) EnvSliderDrawer.NONE else EnvSliderDrawer.TIME
                                        }
                                        .testTag("hud_time_toggle"),
                                ) {
                                    Icon(
                                        imageVector = timeIcon,
                                        contentDescription = stringResource(R.string.cd_day_night_slider),
                                        tint = timeTint,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                AnimatedVisibility(
                                    visible = timeExpanded,
                                    enter = expandHorizontally(
                                        expandFrom = Alignment.Start,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    ) + fadeIn(tween(150)),
                                    exit = shrinkHorizontally(
                                        shrinkTowards = Alignment.Start,
                                        animationSpec = tween(180),
                                    ) + fadeOut(tween(120)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .width(104.dp)
                                            .padding(end = 6.dp),
                                    ) {
                                        Slider(
                                            value = state.dayNightProgress,
                                            onValueChange = onDayNightChange,
                                            enabled = hudInteractive,
                                            colors = SliderDefaults.colors(
                                                thumbColor = timeTint,
                                                activeTrackColor = Color(0xFF4338CA),
                                                inactiveTrackColor = SunYellow.copy(alpha = 0.55f),
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(32.dp)
                                                .testTag("slider_day_night"),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.NightlightRound,
                                            contentDescription = null,
                                            tint = Color(0xFF4338CA),
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                        }

                        val weatherIcon: ImageVector
                        val weatherTint: Color
                        val weatherBg: Color
                        when {
                            state.weatherProgress < 0.25f -> {
                                weatherIcon = Icons.Rounded.WbSunny
                                weatherTint = Color(0xFFEAB308)
                                weatherBg = Color(0xFFFEFCE8)
                            }
                            state.weatherProgress <= EnvironmentCycleEngine.RAIN_ACTIVE_THRESHOLD -> {
                                weatherIcon = Icons.Rounded.Cloud
                                weatherTint = Color(0xFF0284C7)
                                weatherBg = Color(0xFFF0F9FF)
                            }
                            else -> {
                                weatherIcon = Icons.Rounded.Thunderstorm
                                weatherTint = Color(0xFF1D4ED8)
                                weatherBg = Color(0xFFEFF6FF)
                            }
                        }
                        val weatherExpanded = activeDrawer == EnvSliderDrawer.WEATHER
                        Surface(
                            color = weatherBg.copy(alpha = 0.95f),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(
                                width = if (weatherExpanded) 2.dp else 1.4.dp,
                                color = if (weatherExpanded) weatherTint else Color.White,
                            ),
                            shadowElevation = if (weatherExpanded) 5.dp else 3.dp,
                            modifier = Modifier.height(44.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clickable(enabled = hudInteractive) {
                                            activeDrawer = if (weatherExpanded) EnvSliderDrawer.NONE else EnvSliderDrawer.WEATHER
                                        }
                                        .testTag("hud_weather_toggle"),
                                ) {
                                    Icon(
                                        imageVector = weatherIcon,
                                        contentDescription = stringResource(R.string.cd_weather_slider),
                                        tint = weatherTint,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                AnimatedVisibility(
                                    visible = weatherExpanded,
                                    enter = expandHorizontally(
                                        expandFrom = Alignment.Start,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    ) + fadeIn(tween(150)),
                                    exit = shrinkHorizontally(
                                        shrinkTowards = Alignment.Start,
                                        animationSpec = tween(180),
                                    ) + fadeOut(tween(120)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .width(104.dp)
                                            .padding(end = 6.dp),
                                    ) {
                                        Slider(
                                            value = state.weatherProgress,
                                            onValueChange = onWeatherChange,
                                            enabled = hudInteractive,
                                            colors = SliderDefaults.colors(
                                                thumbColor = weatherTint,
                                                activeTrackColor = SkyBlue,
                                                inactiveTrackColor = SunYellow.copy(alpha = 0.50f),
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(32.dp)
                                                .testTag("slider_weather"),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Thunderstorm,
                                            contentDescription = null,
                                            tint = Color(0xFF1D4ED8),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Fixed Creature Journal Book Button directly below Profile Avatar (>= 48dp touch target)
            CreatureJournalTriggerButton(
                enabled = hudInteractive,
                pulseHighlight = state.notebookPulseHighlight,
                onClick = onOpenJournal,
            )
        }

        // BOTTOM-LEFT: Animal Taming button (Lv 7+) in ergonomic landscape reach (shake-tree button removed; physical up-down shake used)
        if (TamingCatalog.isTamingUnlocked(state.treeLevel) && state.activeScene == WorldScene.CENTRAL_MEADOW) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.align(Alignment.BottomStart),
            ) {
                val suggested = TamingCatalog.byId(state.tamingPanel.targetAnimalId)
                    ?.takeIf {
                        val canTameOrRepeat = it.id !in state.tamedAnimalIds ||
                            (TamingCatalog.isRepeatableAnimal(it.id) && state.tamedFrogCount < FrogDuelRules.MAX_TAMED_FROGS)
                        canTameOrRepeat && (it.id in state.storedTamedAnimalIds || it.unlockAtLevel <= state.treeLevel)
                    }
                    ?: TamingCatalog.suggestedTarget(
                        treeLevel = state.treeLevel,
                        tamedIds = state.tamedAnimalIds,
                        storedTamedIds = state.storedTamedAnimalIds,
                        tamedFrogCount = state.tamedFrogCount,
                    )
                val isStoredRecall = suggested != null && suggested.id in state.storedTamedAnimalIds
                RightEdgeTamingButton(
                    suggested = suggested,
                    letterCounts = state.letterCounts,
                    isStoredRecall = isStoredRecall,
                    onClick = { if (hudInteractive) onOpenTaming() },
                )
            }
        }

        // RIGHT-MIDDLE EDGE (Lv 8+ Central Meadow only): Panorama Overview button
        // Cleared cleanly between TopEnd 52dp Compass and BottomEnd Wooden Chest inside displayCutoutPadding()
        if (
            camNav.currentScene == WorldScene.CENTRAL_MEADOW &&
            TreeGeometryHelper.isTwoViewLevel(state.treeLevel) &&
            !centerBannerBusy &&
            !state.isTreeDead &&
            !state.isRebirthingTree
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp)
                    .size(48.dp)
                    .clickable(
                        enabled = hudInteractive,
                        onClick = onEnterPanoramaOverview,
                    )
                    .testTag("hud_panorama_button"),
            ) {
                Surface(
                    color = Color(0xFFE3F2FD),
                    shape = CircleShape,
                    border = BorderStroke(2.dp, SkyBlue),
                    shadowElevation = 5.dp,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomOutMap,
                            contentDescription = stringResource(R.string.cd_panorama_overview),
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.size(23.dp),
                        )
                    }
                }
            }
        }

        // BOTTOM-RIGHT: Animated Living Wooden Chest (bouncy, lid opens on tap/new item, red-white unseen badge)
        Box(
            modifier = Modifier.align(Alignment.BottomEnd),
        ) {
            AnimatedWoodenChestButton(
                unseenCount = state.chestUnseenCount,
                newItemTrigger = state.chestNewItemTrigger,
                isOpen = isChestModalOpen,
                onClick = { if (hudInteractive) onOpenChest() },
            )
        }
    }
}

@Composable
private fun CombinedEnvStatusIcon(
    iconState: EnvCombinedIconState,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .testTag("hud_env_icon_${iconState.name.lowercase()}")
            .semanticsForIcon(contentDescription),
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        fun drawCloudBody(
            centerX: Float,
            centerY: Float,
            scale: Float,
            fillColor: Color,
            outlineColor: Color,
        ) {
            val rMain = w * 0.16f * scale
            val cLeft = Offset(centerX - rMain * 0.85f, centerY + rMain * 0.18f)
            val cMid = Offset(centerX - rMain * 0.10f, centerY - rMain * 0.20f)
            val cRight = Offset(centerX + rMain * 0.78f, centerY + rMain * 0.18f)
            val baseRectTop = centerY - rMain * 0.05f
            val baseRectH = rMain * 0.74f
            // Subtle crisp outline pass first
            drawCircle(outlineColor, rMain * 0.78f + 1.4f, cLeft)
            drawCircle(outlineColor, rMain * 1.02f + 1.4f, cMid)
            drawCircle(outlineColor, rMain * 0.74f + 1.4f, cRight)
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(centerX - rMain * 1.56f - 1.4f, baseRectTop),
                size = Size(rMain * 3.04f + 2.8f, baseRectH + 1.4f),
                cornerRadius = CornerRadius(rMain * 0.45f),
            )
            // Cloud fill
            drawCircle(fillColor, rMain * 0.78f, cLeft)
            drawCircle(fillColor, rMain * 1.02f, cMid)
            drawCircle(fillColor, rMain * 0.74f, cRight)
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(centerX - rMain * 1.56f, baseRectTop),
                size = Size(rMain * 3.04f, baseRectH),
                cornerRadius = CornerRadius(rMain * 0.45f),
            )
        }

        fun drawRaindrops(centerX: Float, topY: Float, color: Color) {
            val offsets = listOf(-0.22f, 0.0f, 0.22f)
            offsets.forEachIndexed { idx, dxFrac ->
                val sx = centerX + w * dxFrac
                val sy = topY + (if (idx == 1) h * 0.04f else 0f)
                drawLine(
                    color = color,
                    start = Offset(sx, sy),
                    end = Offset(sx - w * 0.045f, sy + h * 0.14f),
                    strokeWidth = (w * 0.075f).coerceAtLeast(2.2f),
                    cap = StrokeCap.Round,
                )
            }
        }

        fun drawNightMoon(
            center: Offset,
            radius: Float,
            fillColor: Color,
            cutoutBg: Color,
        ) {
            drawCircle(color = fillColor, radius = radius, center = center)
            drawCircle(
                color = cutoutBg,
                radius = radius * 0.80f,
                center = Offset(center.x + radius * 0.44f, center.y - radius * 0.26f),
            )
        }

        when (iconState) {
            EnvCombinedIconState.SUNNY_MORNING -> {
                val sunR = w * 0.22f
                drawCircle(Color(0xFFFACC15).copy(alpha = 0.28f), sunR * 1.38f, Offset(cx, cy))
                drawCircle(Color(0xFFF59E0B), sunR, Offset(cx, cy))
                drawCircle(Color(0xFFFDE047), sunR * 0.76f, Offset(cx - sunR * 0.12f, cy - sunR * 0.12f))
                for (i in 0 until 8) {
                    val rad = (i * 45.0) * (PI / 180.0)
                    val r0 = sunR * 1.32f
                    val r1 = sunR * 1.72f
                    drawLine(
                        color = Color(0xFFF59E0B),
                        start = Offset(cx + cos(rad).toFloat() * r0, cy + sin(rad).toFloat() * r0),
                        end = Offset(cx + cos(rad).toFloat() * r1, cy + sin(rad).toFloat() * r1),
                        strokeWidth = (w * 0.075f).coerceAtLeast(2f),
                        cap = StrokeCap.Round,
                    )
                }
            }

            EnvCombinedIconState.SUNNY_AFTERNOON -> {
                // Warm orange setting sun dipping toward horizon bar
                val horizonY = h * 0.72f
                val sunCenter = Offset(cx, h * 0.59f)
                val sunR = w * 0.24f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFB923C).copy(alpha = 0.50f), Color.Transparent),
                        center = sunCenter,
                        radius = sunR * 1.75f,
                    ),
                    radius = sunR * 1.75f,
                    center = sunCenter,
                )
                drawArc(
                    color = Color(0xFFEA580C),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(sunCenter.x - sunR, sunCenter.y - sunR),
                    size = Size(sunR * 2f, sunR * 2f),
                )
                drawArc(
                    color = Color(0xFFFB923C),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(sunCenter.x - sunR * 0.76f, sunCenter.y - sunR * 0.76f),
                    size = Size(sunR * 1.52f, sunR * 1.52f),
                )
                for (deg in listOf(-150f, -120f, -90f, -60f, -30f)) {
                    val rad = deg * (PI / 180.0)
                    val r0 = sunR * 1.24f
                    val r1 = sunR * 1.58f
                    drawLine(
                        color = Color(0xFFF97316),
                        start = Offset(sunCenter.x + cos(rad).toFloat() * r0, sunCenter.y + sin(rad).toFloat() * r0),
                        end = Offset(sunCenter.x + cos(rad).toFloat() * r1, sunCenter.y + sin(rad).toFloat() * r1),
                        strokeWidth = (w * 0.07f).coerceAtLeast(2f),
                        cap = StrokeCap.Round,
                    )
                }
                drawLine(
                    color = Color(0xFFD97706),
                    start = Offset(w * 0.14f, horizonY),
                    end = Offset(w * 0.86f, horizonY),
                    strokeWidth = (w * 0.085f).coerceAtLeast(2.4f),
                    cap = StrokeCap.Round,
                )
            }

            EnvCombinedIconState.RAIN_MORNING -> {
                drawCloudBody(
                    centerX = cx,
                    centerY = h * 0.39f,
                    scale = 1.04f,
                    fillColor = Color.White,
                    outlineColor = Color(0xFF60A5FA),
                )
                drawRaindrops(centerX = cx, topY = h * 0.63f, color = Color(0xFF0284C7))
            }

            EnvCombinedIconState.RAIN_AFTERNOON -> {
                drawCloudBody(
                    centerX = cx,
                    centerY = h * 0.39f,
                    scale = 1.04f,
                    fillColor = Color(0xFF94A3B8),
                    outlineColor = Color(0xFF475569),
                )
                drawRaindrops(centerX = cx, topY = h * 0.63f, color = Color(0xFF2563EB))
            }

            EnvCombinedIconState.CLEAR_NIGHT -> {
                val moonCenter = Offset(cx * 0.94f, cy * 1.02f)
                drawNightMoon(
                    center = moonCenter,
                    radius = w * 0.27f,
                    fillColor = Color(0xFFFDE047),
                    cutoutBg = Color(0xFF1E2952),
                )
                // Tiny twinkling stars
                drawCircle(Color(0xFFFEF9C3), w * 0.052f, Offset(w * 0.77f, h * 0.27f))
                drawCircle(Color(0xFFFEF9C3), w * 0.036f, Offset(w * 0.72f, h * 0.72f))
            }

            EnvCombinedIconState.RAIN_NIGHT -> {
                // Full/glowing moon upper-right, half-covered by rain cloud in foreground!
                val moonCenter = Offset(w * 0.66f, h * 0.31f)
                drawCircle(
                    color = Color(0xFFFDE047).copy(alpha = 0.25f),
                    radius = w * 0.28f,
                    center = moonCenter,
                )
                drawCircle(
                    color = Color(0xFFFDE047),
                    radius = w * 0.21f,
                    center = moonCenter,
                )
                // Cloud sits lower-left covering ~half of the moon
                drawCloudBody(
                    centerX = w * 0.45f,
                    centerY = h * 0.46f,
                    scale = 0.96f,
                    fillColor = Color(0xFFCBD5E1),
                    outlineColor = Color(0xFF475569),
                )
                drawRaindrops(centerX = w * 0.46f, topY = h * 0.68f, color = Color(0xFF60A5FA))
            }
        }
    }
}

private fun Modifier.semanticsForIcon(desc: String): Modifier =
    this.semantics {
        contentDescription = desc
    }

@Composable
private fun EvolutionGateHudBadge(
    toLevel: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "evo_hud_badge")
    val glowPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "evo_hud_glow",
    )
    val badgeScale = 1f + glowPhase * 0.065f
    val badgeBg by animateColorAsState(
        targetValue = if (glowPhase > 0.5f) Color(0xFFFFECB3) else Color(0xFFFFF8E1),
        animationSpec = tween(durationMillis = 360),
        label = "evo_hud_bg",
    )

    Surface(
        color = badgeBg,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.2.dp, Color(0xFFFFA000)),
        shadowElevation = (4f + glowPhase * 4f).dp,
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = badgeScale
                scaleY = badgeScale
            }
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("hud_evolution_gate_badge"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Key,
                contentDescription = "Mở khóa lên cấp $toLevel",
                tint = Color(0xFFE65100),
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = "Cấp $toLevel",
                fontFamily = Baloo2FontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ForestInk,
            )
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = Color(0xFFFFB300),
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/**
 * Persistent top-left Creature Journal ("Sổ tay sinh vật") trigger button (>= 48dp touch target).
 * Shared identically between the Lobby (`SPLASH_PLAY`) and every active gameplay scene so the
 * entry point never shifts position when starting or switching worlds.
 */
@Composable
fun CreatureJournalTriggerButton(
    enabled: Boolean = true,
    pulseHighlight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseProgress = if (pulseHighlight) {
        val infinite = rememberInfiniteTransition(label = "journal_pulse_halo")
        val value by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "journal_pulse_value",
        )
        value
    } else {
        0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(56.dp)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .testTag("hud_creature_journal"),
    ) {
        if (pulseHighlight) {
            // Soft warm golden pulsing halo ring inviting the child to open the Creature Journal
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer {
                        val s = 1.06f + pulseProgress * 0.24f
                        scaleX = s
                        scaleY = s
                        alpha = 0.62f - pulseProgress * 0.24f
                    }
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFE082),
                                Color(0xFFFFCA28).copy(alpha = 0.45f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )
        }

        // Subtle grounded shadow + warm glow behind the book silhouette for high readability on sky or foliage
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x5524140A),
                            Color(0x2224140A),
                            Color.Transparent,
                        ),
                    ),
                    shape = CircleShape,
                ),
        )

        Image(
            painter = painterResource(id = R.drawable.ic_journal_notebook),
            contentDescription = stringResource(R.string.cd_creature_journal),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(54.dp)
                .graphicsLayer {
                    val s = if (pulseHighlight) 1f + pulseProgress * 0.07f else 1f
                    scaleX = s
                    scaleY = s
                    rotationZ = if (pulseHighlight) (pulseProgress - 0.5f) * 4.5f else 0f
                },
        )

        if (pulseHighlight) {
            Surface(
                color = Color(0xFFFFB300),
                shape = CircleShape,
                border = BorderStroke(1.5.dp, Color.White),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .graphicsLayer {
                        val s = 0.92f + pulseProgress * 0.18f
                        scaleX = s
                        scaleY = s
                    }
                    .testTag("hud_creature_journal_pulse_star"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }
    }
}

/**
 * Single persistent kid-friendly Floating Compass / Map Trigger (>= 56dp, crisp white border, soft shadow).
 * Rendered above the ScenePickerDirectionOverlay so it stays in place and morphs smoothly into an "X" (Close)
 * button while the directional arrows are displayed, and disables taps during active camera transitions.
 */
@Composable
fun FloatingSceneNavButton(
    isScenePickerOpen: Boolean,
    isTransitioning: Boolean,
    currentScene: WorldScene,
    onToggle: () -> Unit,
    isLocked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            isLocked -> Color(0xFF90A4AE)
            isScenePickerOpen -> Color(0xFFFF6B6B)
            currentScene == WorldScene.CENTRAL_MEADOW -> SkyBlue
            else -> HoneyOrange
        },
        animationSpec = tween(durationMillis = 220),
        label = "scene_nav_btn_color",
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (isScenePickerOpen) 90f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "scene_nav_btn_rotation",
    )
    val buttonAlpha by animateFloatAsState(
        targetValue = when {
            isTransitioning -> 0.58f
            isLocked -> 0.80f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 180),
        label = "scene_nav_btn_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .displayCutoutPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Surface(
                color = containerColor,
                shape = CircleShape,
                border = BorderStroke(width = 2.5.dp, color = Color.White),
                shadowElevation = if (isScenePickerOpen) 10.dp else 7.dp,
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer { alpha = buttonAlpha }
                    .clickable(enabled = !isTransitioning, onClick = onToggle)
                    .testTag("hud_scene_picker_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = isScenePickerOpen,
                        transitionSpec = {
                            (fadeIn(tween(160)) + scaleIn(initialScale = 0.72f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(tween(120)) + scaleOut(targetScale = 0.72f, animationSpec = tween(120)))
                        },
                        label = "scene_nav_btn_icon",
                    ) { open ->
                        Icon(
                            imageVector = if (open) Icons.Rounded.Close else Icons.Rounded.Explore,
                            contentDescription = stringResource(
                                when {
                                    isLocked -> R.string.cd_scene_picker_locked
                                    open -> R.string.cd_scene_picker_close
                                    else -> R.string.cd_scene_picker
                                },
                            ),
                            tint = Color.White,
                            modifier = Modifier
                                .size(28.dp)
                                .graphicsLayer { rotationZ = iconRotation },
                        )
                    }
                }
            }
            if (isLocked && !isScenePickerOpen) {
                Surface(
                    color = HoneyOrange,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, Color.White),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .testTag("scene_picker_lock_badge"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScenePickerDirectionOverlay(
    visible: Boolean,
    currentScene: WorldScene,
    onSelectScene: (WorldScene) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180)),
        modifier = modifier.fillMaxSize(),
    ) {
        val backdropInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x2B0B1D33))
                .clickable(
                    interactionSource = backdropInteraction,
                    indication = null,
                    onClick = onClose,
                )
                .displayCutoutPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("scene_picker_overlay"),
        ) {
            // Friendly compact header pill at top-center (single close "X" lives on FloatingSceneNavButton at TopEnd)
            Surface(
                color = Color.White.copy(alpha = 0.95f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.dp, SkyBlue),
                shadowElevation = 6.dp,
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Text(
                    text = stringResource(R.string.scene_picker_title),
                    fontFamily = Baloo2FontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            if (currentScene == WorldScene.CENTRAL_MEADOW) {
                // 1. Straight Up (Top-Center) -> Bầu Trời
                SceneDirectionArrowCard(
                    label = stringResource(R.string.scene_arrow_sky),
                    directionIcon = Icons.Rounded.ArrowUpward,
                    sceneIcon = Icons.Rounded.Cloud,
                    accentColor = SkyBlue,
                    bobDirX = 0f,
                    bobDirY = -1f,
                    staggerIndex = 0,
                    onClick = { onSelectScene(WorldScene.SKY_OF_KNOWLEDGE) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp)
                        .testTag("scene_arrow_sky_of_knowledge"),
                )

                // 2. Diagonal Top-Right (Depth behind tree) -> Ngọn Đồi (positioned cleanly below the 52dp X button)
                SceneDirectionArrowCard(
                    label = stringResource(R.string.scene_arrow_hill),
                    directionIcon = Icons.Rounded.NorthEast,
                    sceneIcon = Icons.Rounded.Terrain,
                    accentColor = Color(0xFFF59E0B),
                    bobDirX = 0.72f,
                    bobDirY = -0.72f,
                    staggerIndex = 1,
                    onClick = { onSelectScene(WorldScene.HILL_OF_KNOWLEDGE) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 64.dp, end = 6.dp)
                        .testTag("scene_arrow_hill_of_knowledge"),
                )

                // 3. Horizontal Right -> Đại Lộ (lower-right lane on 360dp landscape)
                SceneDirectionArrowCard(
                    label = stringResource(R.string.scene_arrow_crossroads),
                    directionIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                    sceneIcon = Icons.Rounded.DirectionsCar,
                    accentColor = HoneyOrange,
                    bobDirX = 1f,
                    bobDirY = 0f,
                    staggerIndex = 2,
                    onClick = { onSelectScene(WorldScene.CROSSROADS_OF_KNOWLEDGE) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 26.dp, end = 6.dp)
                        .testTag("scene_arrow_crossroads_of_knowledge"),
                )

                // 4. Diagonal Bottom-Left -> Suối Nguồn
                SceneDirectionArrowCard(
                    label = stringResource(R.string.scene_arrow_stream),
                    directionIcon = Icons.Rounded.SouthWest,
                    sceneIcon = Icons.Rounded.Water,
                    accentColor = Color(0xFF00ACC1),
                    bobDirX = -0.72f,
                    bobDirY = 0.72f,
                    staggerIndex = 3,
                    onClick = { onSelectScene(WorldScene.STREAM_OF_KNOWLEDGE) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(bottom = 26.dp, start = 6.dp)
                        .testTag("scene_arrow_stream_of_knowledge"),
                )
            } else {
                // Exact opposite-direction return arrow back to Cây Tri Thức
                val returnIcon = when (currentScene) {
                    WorldScene.SKY_OF_KNOWLEDGE -> Icons.Rounded.ArrowDownward
                    WorldScene.HILL_OF_KNOWLEDGE -> Icons.Rounded.SouthWest
                    WorldScene.CROSSROADS_OF_KNOWLEDGE -> Icons.AutoMirrored.Rounded.ArrowBack
                    WorldScene.STREAM_OF_KNOWLEDGE -> Icons.Rounded.NorthEast
                    WorldScene.CENTRAL_MEADOW -> Icons.Rounded.ArrowUpward
                }
                val returnAlignment = when (currentScene) {
                    WorldScene.SKY_OF_KNOWLEDGE -> Alignment.BottomCenter
                    WorldScene.HILL_OF_KNOWLEDGE -> Alignment.BottomStart
                    WorldScene.CROSSROADS_OF_KNOWLEDGE -> Alignment.CenterStart
                    WorldScene.STREAM_OF_KNOWLEDGE -> Alignment.TopEnd
                    WorldScene.CENTRAL_MEADOW -> Alignment.Center
                }
                val (bobX, bobY) = when (currentScene) {
                    WorldScene.SKY_OF_KNOWLEDGE -> 0f to 1f
                    WorldScene.HILL_OF_KNOWLEDGE -> -0.72f to 0.72f
                    WorldScene.CROSSROADS_OF_KNOWLEDGE -> -1f to 0f
                    WorldScene.STREAM_OF_KNOWLEDGE -> 0.72f to -0.72f
                    WorldScene.CENTRAL_MEADOW -> 0f to -1f
                }
                val returnPadding = when (currentScene) {
                    WorldScene.STREAM_OF_KNOWLEDGE -> Modifier.padding(top = 64.dp, end = 6.dp)
                    WorldScene.SKY_OF_KNOWLEDGE -> Modifier.padding(bottom = 24.dp)
                    WorldScene.HILL_OF_KNOWLEDGE -> Modifier.padding(bottom = 26.dp, start = 6.dp)
                    WorldScene.CROSSROADS_OF_KNOWLEDGE -> Modifier.padding(start = 6.dp)
                    WorldScene.CENTRAL_MEADOW -> Modifier
                }
                SceneDirectionArrowCard(
                    label = stringResource(R.string.scene_return_tree),
                    directionIcon = returnIcon,
                    sceneIcon = Icons.Rounded.Park,
                    accentColor = LeafGreen,
                    bobDirX = bobX,
                    bobDirY = bobY,
                    staggerIndex = 0,
                    onClick = { onSelectScene(WorldScene.CENTRAL_MEADOW) },
                    modifier = Modifier
                        .align(returnAlignment)
                        .then(returnPadding)
                        .testTag("scene_arrow_central_meadow"),
                )
            }
        }
    }
}

@Composable
private fun SceneDirectionArrowCard(
    label: String,
    directionIcon: ImageVector,
    sceneIcon: ImageVector,
    accentColor: Color,
    bobDirX: Float,
    bobDirY: Float,
    staggerIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Spring-bouncy entrance per arrow card
    val entryScale = remember { Animatable(0.55f) }
    LaunchedEffect(Unit) {
        if (staggerIndex > 0) delay(staggerIndex * 42L)
        entryScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    // Gentle inviting beckoning pulse & directional nudge
    val infinite = rememberInfiniteTransition(label = "arrow_beckon_$staggerIndex")
    val beckonPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "arrow_beckon_phase",
    )

    val pulseScale = entryScale.value * (1f + beckonPhase * 0.045f)

    Surface(
        color = Color.White.copy(alpha = 0.97f),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(2.5.dp, accentColor),
        shadowElevation = 8.dp,
        modifier = modifier
            .height(50.dp)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
                translationX = bobDirX * beckonPhase * 10f
                translationY = bobDirY * beckonPhase * 10f
            }
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        ) {
            // Vivid directional arrow emblem
            Surface(
                color = accentColor,
                shape = CircleShape,
                shadowElevation = 2.dp,
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = directionIcon,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            // Intuitive scene icon
            Icon(
                imageVector = sceneIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            // Short kid-friendly Vietnamese label
            Text(
                text = label,
                fontFamily = Baloo2FontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ForestInk,
            )
        }
    }
}

@Composable
private fun RightEdgeTamingButton(
    suggested: TameableAnimal?,
    letterCounts: Map<String, Int>,
    isStoredRecall: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val matched = if (suggested != null) TamingCatalog.matchedLetterCount(suggested, letterCounts) else 0
    val total = suggested?.requiredLetters?.size ?: 0
    val isReady = isStoredRecall || (suggested != null && total > 0 && matched >= total)

    val infinite = rememberInfiniteTransition(label = "taming_btn_pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = if (isReady) 1.09f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isReady) 620 else 1150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "taming_btn_scale",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(50.dp)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .clickable(onClick = onClick)
            .testTag("hud_taming_button"),
    ) {
        Surface(
            color = Color(0xFFFFFBF0).copy(alpha = 0.96f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                width = if (isReady) 2.5.dp else 2.dp,
                color = if (isReady) LeafGreen else Color(0xFFD99A3B),
            ),
            shadowElevation = if (isReady) 7.dp else 5.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (suggested != null) {
                    SpeciesSprite2D(
                        species = suggested.species,
                        modifier = Modifier.size(38.dp),
                    )
                } else {
                    Text(
                        text = "★",
                        fontFamily = Baloo2FontFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HoneyOrange,
                    )
                }
            }
        }

        // Green ready sparkle dot or letter count badge on top-right
        if (suggested != null) {
            Surface(
                color = if (isReady) LeafGreen else HoneyOrange,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, Color.White),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp),
            ) {
                Text(
                    text = when {
                        isStoredRecall -> "★"
                        isReady -> "✓"
                        else -> "$matched/$total"
                    },
                    fontFamily = Baloo2FontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun AnimatedWoodenChestButton(
    unseenCount: Int,
    newItemTrigger: Int,
    isOpen: Boolean,
    onClick: () -> Unit,
) {
    // Playful continuous idle bounce (livelier when there are unseen treasures!)
    val infiniteTransition = rememberInfiniteTransition(label = "chest_idle_bounce")
    val bouncePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (unseenCount > 0) 640 else 1080,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "chest_bounce_phase",
    )

    // Brief celebratory lid-open + hop burst whenever a new item arrives in the chest
    var celebratingNewItem by remember { mutableStateOf(false) }
    val exciteHop = remember { Animatable(0f) }

    LaunchedEffect(newItemTrigger) {
        if (newItemTrigger > 0) {
            celebratingNewItem = true
            exciteHop.snapTo(0f)
            exciteHop.animateTo(1f, animationSpec = tween(180))
            exciteHop.animateTo(0f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            delay(1300L)
            celebratingNewItem = false
        }
    }

    val lidOpenProgress by animateFloatAsState(
        targetValue = if (isOpen || celebratingNewItem) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "chest_lid_open",
    )

    val bounceAmplitude = if (unseenCount > 0) 5.5f else 2.8f
    val scaleX = 1f + (0.5f - bouncePhase) * (if (unseenCount > 0) 0.08f else 0.045f)
    val scaleY = 1f + (bouncePhase - 0.5f) * (if (unseenCount > 0) 0.10f else 0.055f) + exciteHop.value * 0.14f
    val translateY = -bouncePhase * bounceAmplitude - exciteHop.value * 11f

    Box(
        modifier = Modifier
            .size(66.dp)
            .clickable(onClick = onClick)
            .testTag("hud_wooden_chest"),
    ) {
        // Ground shadow & golden open glow behind the chest sprite
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp),
        ) {
            if (!size.isSafeCanvasSize()) return@Canvas
            val w = size.width
            val h = size.height

            // Soft ground shadow beneath chest
            drawOval(
                color = Color(0x46211205),
                topLeft = Offset(w * 0.10f, h * 0.84f),
                size = Size(w * 0.80f, h * 0.14f),
            )

            // Golden inner glow radiating upward when the chest lid opens
            if (lidOpenProgress > 0.05f) {
                drawOval(
                    brush = safeRadialGradient(
                        colors = listOf(
                            Color(0xFFFFF59D).copy(alpha = 0.88f * lidOpenProgress),
                            Color(0xFFFFB300).copy(alpha = 0.42f * lidOpenProgress),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.48f, h * 0.48f),
                        radius = safeGradientRadius(w * 0.50f),
                    ),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h * 0.78f),
                )
            }
        }

        // Bouncy iron-bound wooden chest sprite (smoothly switches between ĐÓNG and MỞ)
        val showOpenArt = lidOpenProgress >= 0.45f
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp, vertical = 2.dp)
                .graphicsLayer {
                    this.scaleX = scaleX
                    this.scaleY = scaleY
                    this.translationY = translateY
                },
        ) {
            Image(
                painter = painterResource(
                    id = if (showOpenArt) R.drawable.chest_open else R.drawable.chest_closed,
                ),
                contentDescription = stringResource(R.string.chest_title),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Twinkling golden stars popping out above the open chest
        if (lidOpenProgress > 0.35f) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
                    .graphicsLayer {
                        this.translationY = translateY
                    },
            ) {
                if (!size.isSafeCanvasSize()) return@Canvas
                val w = size.width
                val h = size.height
                val starAlpha = ((lidOpenProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                val starPoints = listOf(
                    Offset(w * 0.22f, h * 0.14f),
                    Offset(w * 0.50f, h * 0.06f),
                    Offset(w * 0.80f, h * 0.16f),
                )
                starPoints.forEach { pt ->
                    val s = 5.5f * starAlpha
                    val starPath = Path().apply {
                        moveTo(pt.x, pt.y - s)
                        lineTo(pt.x + s * 0.35f, pt.y - s * 0.35f)
                        lineTo(pt.x + s, pt.y)
                        lineTo(pt.x + s * 0.35f, pt.y + s * 0.35f)
                        lineTo(pt.x, pt.y + s)
                        lineTo(pt.x - s * 0.35f, pt.y + s * 0.35f)
                        lineTo(pt.x - s, pt.y)
                        lineTo(pt.x - s * 0.35f, pt.y - s * 0.35f)
                        close()
                    }
                    drawPath(starPath, color = Color(0xFFFFF176).copy(alpha = starAlpha))
                }
            }
        }

        // Vivid bright red circular badge with pure white count for UNSEEN new items only
        if (unseenCount > 0) {
            val badgeText = if (unseenCount > 99) "99+" else "$unseenCount"
            Surface(
                color = Color(0xFFE51C23),
                shape = CircleShape,
                border = BorderStroke(2.dp, Color.White),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(if (unseenCount > 9) 27.dp else 24.dp)
                    .testTag("chest_unseen_badge"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = badgeText,
                        fontFamily = Baloo2FontFamily,
                        fontSize = if (unseenCount > 9) 11.sp else 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun BgmQuickToggleButton(
    isEnabled: Boolean,
    interactive: Boolean = true,
    onClick: () -> Unit,
    testTagName: String = "hud_bgm_toggle_button",
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (isEnabled) Color(0xFFFFF8E7).copy(alpha = 0.96f) else Color(0xFFF1F5F2).copy(alpha = 0.92f),
        animationSpec = tween(200),
        label = "bgm_toggle_bg",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isEnabled) HoneyOrange else Color(0xFF7B8A80),
        animationSpec = tween(200),
        label = "bgm_toggle_tint",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isEnabled) HoneyOrange.copy(alpha = 0.55f) else Color.White,
        animationSpec = tween(200),
        label = "bgm_toggle_border",
    )
    val desc = stringResource(
        if (isEnabled) R.string.cd_bgm_toggle_on else R.string.cd_bgm_toggle_off,
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clickable(enabled = interactive, onClick = onClick)
            .testTag(testTagName),
    ) {
        Surface(
            color = bgColor,
            shape = CircleShape,
            border = BorderStroke(1.6.dp, borderColor),
            shadowElevation = 4.dp,
            modifier = Modifier.size(42.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                    contentDescription = desc,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

