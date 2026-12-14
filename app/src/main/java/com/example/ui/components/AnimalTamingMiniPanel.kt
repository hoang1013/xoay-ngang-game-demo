package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.FrogDuelRules
import com.example.model.ParentDifficultyMode
import com.example.model.TameableAnimal
import com.example.model.TamingCatalog
import com.example.model.TamingGridEntry
import com.example.model.TamingPanelMode
import com.example.model.WorldUiState
import com.example.model.tuning
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.CardAccentPalette
import com.example.ui.theme.ForestInk
import com.example.ui.theme.ForestMuted
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SunYellow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimalTamingMiniPanel(
    state: WorldUiState,
    onSelectGridAnimal: (String) -> Unit,
    onBackToGrid: () -> Unit,
    onTapLetter: (String) -> Unit,
    onTapFilledSlot: (Int) -> Unit,
    onAdvanceAfterSuccess: () -> Unit,
    onRecallStoredAnimal: (String) -> Unit = {},
    onRecallAllStored: () -> Unit = {},
    onReplayTargetLetterHint: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val panel = state.tamingPanel
    val gridEntries = remember(
        state.tamedAnimalIds,
        state.storedTamedAnimalIds,
        state.letterCounts,
        state.tamedFrogCount,
    ) {
        TamingCatalog.buildGridEntries(
            tamedIds = state.tamedAnimalIds,
            storedTamedIds = state.storedTamedAnimalIds,
            letterCounts = state.letterCounts,
            tamedFrogCount = state.tamedFrogCount,
        )
    }

    val target = panel.successAnimal
        ?: TamingCatalog.byId(panel.targetAnimalId)
        ?: TamingCatalog.suggestedTarget(
            treeLevel = state.treeLevel,
            tamedIds = state.tamedAnimalIds,
            storedTamedIds = state.storedTamedAnimalIds,
            tamedFrogCount = state.tamedFrogCount,
        )
    val trayItems = remember(target?.id, state.letterCounts, panel.filledSlots, state.parentMode) {
        if (target != null) {
            TamingCatalog.buildDisplayTrayLetters(
                target = target,
                letterCounts = state.letterCounts,
                filledSlots = panel.filledSlots,
                mode = state.parentMode,
            )
        } else {
            emptyList()
        }
    }

    AnimatedVisibility(
        visible = panel.isOpen,
        enter = fadeIn(tween(180)) + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        ),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.90f, animationSpec = tween(150)),
        modifier = modifier,
    ) {
        val isSpellingBoard = panel.panelMode == TamingPanelMode.SPELLING &&
            panel.successAnimal == null &&
            target != null
        val outerScrollModifier = if (isSpellingBoard) {
            Modifier
        } else {
            Modifier.verticalScroll(rememberScrollState())
        }
        Surface(
            color = Color(0xFFFFFBF0),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(3.dp, Color(0xFFD99A3B)),
            shadowElevation = 14.dp,
            modifier = Modifier
                .widthIn(max = if (isSpellingBoard) 680.dp else 540.dp)
                .fillMaxWidth(if (isSpellingBoard) 0.95f else 0.92f)
                .heightIn(max = if (isSpellingBoard) 372.dp else 336.dp)
                .testTag("taming_mini_panel"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isSpellingBoard) 6.dp else 8.dp),
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFFDF5), Color(0xFFFFF5DF)),
                        ),
                    )
                    .padding(
                        horizontal = 14.dp,
                        vertical = if (isSpellingBoard) 8.dp else 10.dp,
                    )
                    .then(outerScrollModifier),
            ) {
                // Header row: optional back button (in SPELLING mode) + title + close button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (panel.panelMode == TamingPanelMode.SPELLING && panel.successAnimal == null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onBackToGrid)
                                .testTag("taming_back_to_grid"),
                        ) {
                            Surface(
                                color = Color(0xFFF3E7CE),
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_taming_back_to_grid),
                                        tint = ForestInk,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = HoneyOrange,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (panel.panelMode == TamingPanelMode.GRID && panel.successAnimal == null) {
                            stringResource(R.string.taming_grid_title)
                        } else {
                            stringResource(R.string.taming_panel_title)
                        },
                        fontFamily = Baloo2FontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClose)
                            .testTag("taming_panel_close"),
                    ) {
                        Surface(
                            color = Color(0xFFF3E7CE),
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.parent_close),
                                    tint = ForestInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                if (panel.successAnimal != null) {
                    TamingSuccessCard(
                        animal = panel.successAnimal,
                        onBackToGrid = onAdvanceAfterSuccess,
                        onClose = onClose,
                    )
                } else {
                    AnimatedContent(
                        targetState = panel.panelMode,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.96f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(tween(140)))
                        },
                        label = "taming_panel_step_transition",
                    ) { mode ->
                        when (mode) {
                            TamingPanelMode.GRID -> {
                                TamingIconGridContent(
                                    entries = gridEntries,
                                    storedCount = state.storedTamedAnimalIds.size,
                                    lockedShakeAnimalId = panel.lockedShakeAnimalId,
                                    lockedShakeTrigger = panel.lockedShakeTrigger,
                                    lockedMissingHintVi = panel.lockedMissingHintVi,
                                    onSelectGridAnimal = onSelectGridAnimal,
                                    onRecallAllStored = onRecallAllStored,
                                )
                            }

                            TamingPanelMode.SPELLING -> {
                                if (target == null) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(vertical = 12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = LeafGreen,
                                            modifier = Modifier.size(54.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.taming_all_done),
                                            fontFamily = Baloo2FontFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ForestInk,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                } else {
                                    TamingSpellingBoardContent(
                                        state = state,
                                        target = target,
                                        trayItems = trayItems,
                                        onTapLetter = onTapLetter,
                                        onTapFilledSlot = onTapFilledSlot,
                                        onReplayTargetLetterHint = onReplayTargetLetterHint,
                                        onRecallStoredAnimal = onRecallStoredAnimal,
                                        onRecallAllStored = onRecallAllStored,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TamingIconGridContent(
    entries: List<TamingGridEntry>,
    storedCount: Int,
    lockedShakeAnimalId: String?,
    lockedShakeTrigger: Int,
    lockedMissingHintVi: String?,
    onSelectGridAnimal: (String) -> Unit,
    onRecallAllStored: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("taming_icon_grid"),
    ) {
        Text(
            text = stringResource(R.string.taming_grid_subtitle),
            fontFamily = Baloo2FontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = ForestMuted,
            textAlign = TextAlign.Center,
        )

        if (storedCount > 1) {
            Button(
                onClick = onRecallAllStored,
                colors = ButtonDefaults.buttonColors(
                    containerColor = HoneyOrange,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("taming_recall_all"),
            ) {
                Text(
                    text = stringResource(R.string.taming_recall_all_button, storedCount),
                    fontFamily = Baloo2FontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        if (!lockedMissingHintVi.isNullOrBlank()) {
            Surface(
                color = Color(0xFFFFF0D4),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, HoneyOrange),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("taming_missing_letters_banner"),
            ) {
                Text(
                    text = lockedMissingHintVi,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF9A5B13),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        val rows = remember(entries) { entries.chunked(4) }
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            rows.forEach { rowEntries ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    rowEntries.forEach { entry ->
                        val isShaking = lockedShakeAnimalId == entry.animal.id
                        TamingGridAnimalTile(
                            entry = entry,
                            shakeTrigger = if (isShaking) lockedShakeTrigger else 0,
                            onClick = { onSelectGridAnimal(entry.animal.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(4 - rowEntries.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TamingGridAnimalTile(
    entry: TamingGridEntry,
    shakeTrigger: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            shakeX.snapTo(0f)
            shakeX.animateTo(-9f, tween(45))
            shakeX.animateTo(9f, tween(50))
            shakeX.animateTo(-6f, tween(45))
            shakeX.animateTo(4f, tween(45))
            shakeX.animateTo(0f, tween(45))
        }
    }

    val isFullColor = entry.isReadyToSummon || entry.isAlreadyTamed
    val cardBg = when {
        entry.isStoredRecall -> Color(0xFFFFF3CC)
        entry.isReadyToSummon -> Color(0xFFEAF9E6)
        entry.isAlreadyTamed -> Color(0xFFF3F8F1)
        else -> Color(0xFFF1EEE8)
    }
    val borderColor = when {
        entry.isStoredRecall -> HoneyOrange
        entry.isReadyToSummon -> LeafGreen
        entry.isAlreadyTamed -> LeafGreen.copy(alpha = 0.45f)
        else -> Color(0xFFC8C2B8)
    }
    val badgeBg = when {
        entry.isStoredRecall -> HoneyOrange
        entry.isRepeatableAvailable && entry.isReadyToSummon -> LeafGreen
        entry.isReadyToSummon -> LeafGreen
        entry.isAlreadyTamed -> Color(0xFF6AA86D)
        else -> Color(0xFF9EA4A0)
    }
    val badgeText = when {
        entry.isStoredRecall -> stringResource(R.string.taming_grid_recall_badge)
        entry.isRepeatableAvailable && entry.isReadyToSummon -> stringResource(R.string.taming_grid_more_frog_badge)
        entry.isReadyToSummon -> stringResource(R.string.taming_grid_ready_badge)
        entry.isAlreadyTamed -> stringResource(R.string.taming_grid_tamed_badge)
        else -> "${entry.matchedCount}/${entry.animal.requiredLetters.size}"
    }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (entry.isReadyToSummon) 2.2.dp else 1.4.dp, borderColor),
        shadowElevation = if (entry.isReadyToSummon) 4.dp else 1.dp,
        modifier = modifier
            .height(104.dp)
            .graphicsLayer { translationX = shakeX.value }
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("taming_grid_${entry.animal.id}"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(54.dp),
            ) {
                SpeciesSprite2D(
                    species = entry.animal.species,
                    isGrayMasked = !isFullColor,
                    modifier = Modifier.size(52.dp),
                )
            }
            Text(
                text = entry.animal.displayNameVi,
                fontFamily = Baloo2FontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (isFullColor) ForestInk else Color(0xFF6F7470),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = badgeText,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TamingSpellingBoardContent(
    state: WorldUiState,
    target: TameableAnimal,
    trayItems: List<Pair<String, Int>>,
    onTapLetter: (String) -> Unit,
    onTapFilledSlot: (Int) -> Unit,
    onReplayTargetLetterHint: () -> Unit,
    onRecallStoredAnimal: (String) -> Unit,
    onRecallAllStored: () -> Unit,
) {
    val panel = state.tamingPanel
    val tuning = state.parentMode.tuning
    val isGentleMode = state.parentMode == ParentDifficultyMode.GENTLE
    val nextEmptySlotIndex = remember(target.id, panel.filledSlots) {
        TamingCatalog.nextEmptySlotIndex(target, panel.filledSlots)
    }
    val nextRequiredLetter = remember(target.id, panel.filledSlots, panel.nextRequiredLetter) {
        TamingCatalog.nextRequiredLetter(target, panel.filledSlots) ?: panel.nextRequiredLetter
    }
    val infinite = rememberInfiniteTransition(label = "taming_animal_bob")
    val bobY by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "taming_bob_y",
    )
    val guidePulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(640, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "taming_gentle_guide_pulse",
    )

    val isStoredRecall = target.id in state.storedTamedAnimalIds

    @Composable
    fun AnimalShowcasePane(compact: Boolean) {
        Surface(
            color = Color(0xFFFFF7E2),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, Color(0xFFE7C77C)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(
                    horizontal = if (compact) 8.dp else 12.dp,
                    vertical = if (compact) 8.dp else 10.dp,
                ),
            ) {
                Surface(
                    color = LeafGreen.copy(alpha = 0.14f),
                    shape = CircleShape,
                    border = BorderStroke(2.5.dp, LeafGreen.copy(alpha = 0.55f)),
                    modifier = Modifier.size(if (compact) 72.dp else 80.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        SpeciesSprite2D(
                            species = target.species,
                            modifier = Modifier
                                .size(if (compact) 56.dp else 62.dp)
                                .graphicsLayer { translationY = bobY },
                        )
                    }
                }
                Text(
                    text = target.displayNameVi,
                    fontFamily = Baloo2FontFamily,
                    fontSize = if (compact) 17.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (target.id == TamingCatalog.REPEATABLE_FROG_ID && state.tamedFrogCount > 0) {
                    Surface(
                        color = LeafGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, LeafGreen.copy(alpha = 0.65f)),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.taming_frog_count_badge,
                                state.tamedFrogCount,
                                FrogDuelRules.MAX_TAMED_FROGS,
                            ),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForestInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = target.perkHintVi,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = ForestMuted,
                    textAlign = TextAlign.Center,
                    maxLines = if (isStoredRecall) 2 else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isStoredRecall) {
                    Surface(
                        color = SunYellow.copy(alpha = 0.34f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, HoneyOrange),
                    ) {
                        Text(
                            text = stringResource(R.string.taming_recall_badge),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF9A5B13),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Button(
                        onClick = { onRecallStoredAnimal(target.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LeafGreen,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("taming_recall_now"),
                    ) {
                        Text(
                            text = stringResource(R.string.taming_recall_button),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                        )
                    }
                    if (state.storedTamedAnimalIds.size > 1) {
                        Button(
                            onClick = onRecallAllStored,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HoneyOrange,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("taming_recall_all"),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.taming_recall_all_button,
                                    state.storedTamedAnimalIds.size,
                                ),
                                fontFamily = Baloo2FontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun SpellingAndTrayPane() {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Khu vực nhập tên (Name Input Slots)
            Surface(
                color = Color(0xFFFFF1D0),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.8.dp, Color(0xFFE7B85D)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    if (tuning.tamingShowWordHeader) {
                        Text(
                            text = target.spellingWordDisplay,
                            fontFamily = Baloo2FontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9A5B13),
                            letterSpacing = 1.4.sp,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.taming_super_hidden_word_hint),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF8E24AA),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("taming_super_hidden_hint"),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            target.requiredLetters.forEachIndexed { idx, expectedLetter ->
                                val filledLetter = panel.filledSlots.getOrNull(idx)
                                val isNewlyFilled = panel.lastFilledSlotIndex == idx
                                val isGuidedTargetSlot = isGentleMode &&
                                    filledLetter == null &&
                                    idx == nextEmptySlotIndex
                                TamingNameSlotBox(
                                    expectedLetter = expectedLetter,
                                    filledLetter = filledLetter,
                                    showGhostLetter = tuning.tamingShowGhostLetters,
                                    ghostAlpha = tuning.tamingGhostLetterAlpha,
                                    animateJumpKey = if (isNewlyFilled) panel.lastFilledTrigger else 0,
                                    isGuidedTargetSlot = isGuidedTargetSlot,
                                    guidePulse = if (isGuidedTargetSlot) guidePulse else 0f,
                                    onTapFilled = { onTapFilledSlot(idx) },
                                    onTapEmptyHint = onReplayTargetLetterHint,
                                    slotIndex = idx,
                                )
                                if (target.wordBreakAfterIndex == idx) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                            }
                        }
                        if (isGentleMode && nextRequiredLetter != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onReplayTargetLetterHint)
                                    .testTag("taming_hint_speaker"),
                            ) {
                                Surface(
                                    color = HoneyOrange.copy(alpha = 0.16f + 0.10f * guidePulse),
                                    shape = CircleShape,
                                    border = BorderStroke(1.8.dp, HoneyOrange),
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = stringResource(R.string.cd_taming_hint_speaker),
                                            tint = Color(0xFFB65B00),
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Kho chữ cái đang có (Available Letter Tray)
            Surface(
                color = Color(0xFFFFF8EA),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.5.dp, Color(0xFFE6D2A2)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.taming_panel_hint),
                        fontFamily = Baloo2FontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ForestMuted,
                        textAlign = TextAlign.Center,
                    )
                    if (trayItems.isEmpty()) {
                        Text(
                            text = stringResource(R.string.taming_panel_empty_letters),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 12.5.sp,
                            color = ForestMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 148.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                            ) {
                                trayItems.forEach { (letter, count) ->
                                    val isWrongShaking = panel.wrongTapLetter == letter
                                    val isGuidedTarget = isGentleMode &&
                                        nextRequiredLetter != null &&
                                        letter == nextRequiredLetter &&
                                        count > 0
                                    TamingMiniLetterTile(
                                        letter = letter,
                                        count = count,
                                        shakeTrigger = if (isWrongShaking) panel.wrongTapTrigger else 0,
                                        isGuidedTarget = isGuidedTarget,
                                        guidePulse = if (isGuidedTarget) guidePulse else 0f,
                                        onClick = { onTapLetter(letter) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("taming_spelling_board"),
    ) {
        if (maxWidth >= 420.dp) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.weight(0.35f)) {
                    AnimalShowcasePane(compact = true)
                }
                Box(modifier = Modifier.weight(0.65f)) {
                    SpellingAndTrayPane()
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                AnimalShowcasePane(compact = false)
                SpellingAndTrayPane()
            }
        }
    }
}

@Composable
private fun TamingNameSlotBox(
    expectedLetter: String,
    filledLetter: String?,
    showGhostLetter: Boolean,
    ghostAlpha: Float,
    animateJumpKey: Int,
    isGuidedTargetSlot: Boolean = false,
    guidePulse: Float = 0f,
    onTapFilled: () -> Unit,
    onTapEmptyHint: () -> Unit = {},
    slotIndex: Int,
) {
    val jumpOffsetY = remember { Animatable(0f) }
    val popScale = remember { Animatable(1f) }

    LaunchedEffect(filledLetter, animateJumpKey) {
        if (filledLetter != null) {
            jumpOffsetY.snapTo(34f)
            popScale.snapTo(0.62f)
            jumpOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        } else {
            jumpOffsetY.snapTo(0f)
            popScale.snapTo(1f)
        }
    }
    LaunchedEffect(filledLetter, animateJumpKey) {
        if (filledLetter != null) {
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val isFilled = filledLetter != null
    val slotGlyph = when {
        filledLetter != null -> filledLetter
        showGhostLetter -> expectedLetter
        else -> "?"
    }
    val guidedColor = lerp(Color(0xFFFFCA28), HoneyOrange, guidePulse)
    val slotTextColor = when {
        isFilled -> Color.White
        isGuidedTargetSlot -> Color(0xFF9E5200).copy(alpha = (ghostAlpha + 0.18f).coerceIn(0.45f, 0.85f))
        showGhostLetter -> Color(0xFF8C5A22).copy(alpha = ghostAlpha.coerceIn(0.10f, 0.72f))
        else -> Color(0xFFB39DDB).copy(alpha = 0.55f)
    }
    val guidedScale = if (isGuidedTargetSlot) 1.0f + 0.05f * guidePulse else 1.0f
    val waitingSlotCd = if (isGuidedTargetSlot) {
        stringResource(R.string.cd_taming_waiting_slot, expectedLetter)
    } else {
        null
    }

    Surface(
        color = when {
            isFilled -> LeafGreen
            isGuidedTargetSlot -> lerp(Color(0xFFFFF8DC), Color(0xFFFFECC2), guidePulse)
            else -> Color(0xFFFFFBF2)
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = when {
                isFilled -> 2.5.dp
                isGuidedTargetSlot -> (2.6f + 0.8f * guidePulse).dp
                else -> 2.dp
            },
            color = when {
                isFilled -> Color(0xFF1F7A3E)
                isGuidedTargetSlot -> guidedColor
                else -> Color(0xFFD9A24C)
            },
        ),
        shadowElevation = when {
            isFilled -> 5.dp
            isGuidedTargetSlot -> (3f + 4f * guidePulse).dp
            else -> 1.dp
        },
        modifier = Modifier
            .size(48.dp)
            .drawBehind {
                if (isGuidedTargetSlot) {
                    val pad = 4.dp.toPx()
                    val radius = CornerRadius(17.dp.toPx(), 17.dp.toPx())
                    drawRoundRect(
                        color = SunYellow.copy(alpha = 0.22f + 0.28f * guidePulse),
                        topLeft = Offset(-pad, -pad),
                        size = Size(size.width + pad * 2f, size.height + pad * 2f),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = HoneyOrange.copy(alpha = 0.28f + 0.35f * guidePulse),
                        topLeft = Offset(-pad * 0.5f, -pad * 0.5f),
                        size = Size(size.width + pad, size.height + pad),
                        cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                }
            }
            .graphicsLayer {
                translationY = jumpOffsetY.value
                scaleX = popScale.value * guidedScale
                scaleY = popScale.value * guidedScale
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                enabled = isFilled || isGuidedTargetSlot,
                onClick = {
                    if (isFilled) onTapFilled() else onTapEmptyHint()
                },
            )
            .semantics {
                if (waitingSlotCd != null) {
                    contentDescription = waitingSlotCd
                }
            }
            .testTag("taming_slot_$slotIndex"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = slotGlyph,
                fontFamily = Baloo2FontFamily,
                fontSize = 23.sp,
                fontWeight = FontWeight.ExtraBold,
                color = slotTextColor,
            )
        }
    }
}

@Composable
private fun TamingMiniLetterTile(
    letter: String,
    count: Int,
    shakeTrigger: Int,
    isGuidedTarget: Boolean = false,
    guidePulse: Float = 0f,
    onClick: () -> Unit,
) {
    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            shakeX.snapTo(0f)
            shakeX.animateTo(-10f, tween(45))
            shakeX.animateTo(10f, tween(55))
            shakeX.animateTo(-6f, tween(45))
            shakeX.animateTo(0f, tween(50))
        }
    }

    val accent = CardAccentPalette[letter.hashCode().let { if (it < 0) -it else it } % CardAccentPalette.size]
    val pulseScale = if (isGuidedTarget) 1.0f + 0.10f * guidePulse else 1.0f
    val guidedGlowBorder = lerp(Color(0xFFFFD54F), HoneyOrange, guidePulse)
    val tileBg = if (isGuidedTarget) {
        lerp(Color(0xFFFFF6CE), Color(0xFFFFE7A8), guidePulse)
    } else {
        accent.copy(alpha = 0.16f)
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                translationX = shakeX.value
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .drawBehind {
                if (isGuidedTarget) {
                    val outerPad = (5.dp + 2.dp * guidePulse).toPx()
                    val innerPad = 2.5.dp.toPx()
                    drawRoundRect(
                        color = SunYellow.copy(alpha = 0.28f + 0.34f * guidePulse),
                        topLeft = Offset(-outerPad, -outerPad),
                        size = Size(size.width + outerPad * 2f, size.height + outerPad * 2f),
                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                    )
                    drawRoundRect(
                        color = HoneyOrange.copy(alpha = 0.38f + 0.42f * guidePulse),
                        topLeft = Offset(-innerPad, -innerPad),
                        size = Size(size.width + innerPad * 2f, size.height + innerPad * 2f),
                        cornerRadius = CornerRadius(17.dp.toPx(), 17.dp.toPx()),
                        style = Stroke(width = 2.4.dp.toPx()),
                    )
                }
            },
    ) {
        Surface(
            color = tileBg,
            shape = RoundedCornerShape(15.dp),
            border = BorderStroke(
                width = if (isGuidedTarget) 3.dp else 2.2.dp,
                color = if (isGuidedTarget) guidedGlowBorder else accent,
            ),
            shadowElevation = if (isGuidedTarget) (5f + 5f * guidePulse).dp else 2.dp,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(15.dp))
                .clickable(onClick = onClick)
                .testTag("taming_letter_$letter"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = letter,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isGuidedTarget) Color(0xFFB65100) else accent,
                )
            }
        }
        if (isGuidedTarget) {
            Surface(
                color = lerp(HoneyOrange, Color(0xFFFFB300), guidePulse),
                shape = CircleShape,
                border = BorderStroke(1.5.dp, Color.White),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-5).dp, y = (-5).dp)
                    .size(19.dp)
                    .graphicsLayer {
                        val starScale = 0.92f + 0.18f * guidePulse
                        scaleX = starScale
                        scaleY = starScale
                    }
                    .testTag("taming_letter_highlight_star_$letter"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        if (count > 1) {
            Surface(
                color = HoneyOrange,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, Color.White),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp),
            ) {
                Text(
                    text = "x$count",
                    fontFamily = Baloo2FontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun TamingSuccessCard(
    animal: TameableAnimal,
    onBackToGrid: () -> Unit,
    onClose: () -> Unit,
) {
    val popScale = remember { Animatable(0.75f) }
    LaunchedEffect(animal.id) {
        popScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
            .testTag("taming_success_banner"),
    ) {
        Surface(
            color = SunYellow.copy(alpha = 0.30f),
            shape = CircleShape,
            border = BorderStroke(3.dp, LeafGreen),
            modifier = Modifier.size(104.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                SpeciesSprite2D(
                    species = animal.species,
                    modifier = Modifier.size(82.dp),
                )
            }
        }

        Text(
            text = stringResource(R.string.taming_success_title),
            fontFamily = Baloo2FontFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = LeafGreen,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.taming_success_subtitle, animal.displayNameVi),
            fontFamily = Baloo2FontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = ForestInk,
            textAlign = TextAlign.Center,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = LeafGreen, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("taming_success_view_tree"),
            ) {
                Text(
                    text = "Xem cây!",
                    fontFamily = Baloo2FontFamily,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Button(
                onClick = onBackToGrid,
                colors = ButtonDefaults.buttonColors(containerColor = HoneyOrange, contentColor = Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("taming_success_next"),
            ) {
                Text(
                    text = "Chọn bạn khác",
                    fontFamily = Baloo2FontFamily,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}
