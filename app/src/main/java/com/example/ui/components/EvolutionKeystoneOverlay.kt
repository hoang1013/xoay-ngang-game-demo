package com.example.ui.components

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BirdAnimationState
import com.example.model.EvolutionGateState
import com.example.model.EvolutionLetterTile
import com.example.model.SpeciesId
import com.example.model.SquirrelAnimationState
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunYellow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun EvolutionKeystoneOverlay(
    gate: EvolutionGateState,
    onSelectOrDropLetter: (tileUid: String, targetSlotIndex: Int?) -> Unit,
    onSpeakWord: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = gate.spec
    val density = LocalDensity.current
    val dropTolerancePx = with(density) { 18.dp.toPx() }
    val tileHalfPx = with(density) { 24.dp.toPx() }

    // Speak the keystone creature name once gently when the modal opens for this milestone.
    LaunchedEffect(spec.creatureId, spec.toLevel) {
        delay(180L)
        onSpeakWord()
    }

    // Horizontal shake feedback when the child tries a wrong letter.
    val shakeAnim = remember { Animatable(0f) }
    LaunchedEffect(gate.wrongAttemptCount) {
        if (gate.wrongAttemptCount > 0) {
            shakeAnim.snapTo(0f)
            val offsets = listOf(-6f, 6f, -5f, 4f, 0f)
            offsets.forEach { target ->
                shakeAnim.animateTo(target, animationSpec = tween(durationMillis = 48))
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "evo_gate_idle")
    val slotPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 760, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "evo_slot_pulse",
    )

    val creatureCelebrateScale by animateFloatAsState(
        targetValue = if (gate.isCompleted) 1.14f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "evo_creature_celebrate",
    )

    // Root-coordinate tracking for accurate Tap + Drag-and-Drop across the 2-column card.
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    val slotBoundsMap = remember(spec.creatureId, spec.toLevel) { mutableStateMapOf<Int, Rect>() }
    var draggingTile by remember { mutableStateOf<EvolutionLetterTile?>(null) }
    var dragCenterInRoot by remember { mutableStateOf(Offset.Zero) }

    val currentPlaced by rememberUpdatedState(gate.placedLetters)
    val currentCompleted by rememberUpdatedState(gate.isCompleted)
    val currentOnSelectOrDrop by rememberUpdatedState(onSelectOrDropLetter)

    val nextEmptyIndex = gate.placedLetters.indexOfFirst { it == null }
    val hoveredSlotIndex = remember(dragCenterInRoot, draggingTile, gate.placedLetters) {
        val activeTile = draggingTile ?: return@remember null
        @Suppress("UNUSED_VARIABLE")
        val unused = activeTile
        findBestDropSlotIndex(
            dropCenterInRoot = dragCenterInRoot,
            placedLetters = gate.placedLetters,
            slotBounds = slotBoundsMap,
            tolerancePx = dropTolerancePx,
        )
    }

    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x8C0D1B12))
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = {},
            )
            .onGloballyPositioned { coords ->
                rootBounds = coords.boundsInRoot()
            }
            .displayCutoutPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("evolution_keystone_overlay"),
    ) {
        val maxDialogHeight = (maxHeight * 0.88f).coerceAtMost(316.dp)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.94f)
                .heightIn(max = maxDialogHeight),
        ) {
            // Outer wooden-storybook card
            Surface(
                color = Color(0xFFFFFBF0),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(3.5.dp, Color(0xFF9C622B)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxDialogHeight)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {},
                    )
                    .testTag("evolution_keystone_card"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFFFFDF6), Color(0xFFFFF4DC)),
                            ),
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // LEFT COLUMN (~34%): Keystone Creature Spotlight + 48dp Speaker Button
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(0.34f)
                                .fillMaxHeight(),
                        ) {
                            Surface(
                                color = if (gate.isCompleted) Color(0xFFE8F9E2) else Color(0xFFFFF2CC),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(
                                    width = if (gate.isCompleted) 3.5.dp else 2.5.dp,
                                    color = if (gate.isCompleted) {
                                        LeafGreen
                                    } else {
                                        Color(0xFFFFB300).copy(alpha = 0.70f + 0.30f * slotPulse)
                                    },
                                ),
                                shadowElevation = if (gate.isCompleted) 8.dp else 4.dp,
                                modifier = Modifier
                                    .size(134.dp)
                                    .graphicsLayer {
                                        scaleX = creatureCelebrateScale
                                        scaleY = creatureCelebrateScale
                                    }
                                    .clickable(onClick = onSpeakWord)
                                    .testTag("evolution_gate_creature_art"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(10.dp),
                                ) {
                                    KeystoneCreatureArtwork(
                                        creatureId = spec.creatureId,
                                        isCompleted = gate.isCompleted,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (gate.isCompleted) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFFFFB300),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(24.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // 48dp Speaker Button directly under creature frame
                            Surface(
                                color = SkyBlue,
                                shape = CircleShape,
                                border = BorderStroke(2.5.dp, Color.White),
                                shadowElevation = 5.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable(onClick = onSpeakWord)
                                    .testTag("evolution_gate_speak_button"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Nghe đọc tên ${spec.displayName}",
                                        tint = Color.White,
                                        modifier = Modifier.size(25.dp),
                                    )
                                }
                            }
                        }

                        // RIGHT COLUMN (~66%): 1-line Title + Letter Slots + 3D Tile Tray
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .weight(0.66f)
                                .padding(end = 22.dp),
                        ) {
                            Text(
                                text = if (gate.isCompleted) {
                                    "Tuyệt vời! Lên Cấp ${spec.toLevel} nào!"
                                } else {
                                    "Ghép tên bạn để lên Cấp ${spec.toLevel}"
                                },
                                fontFamily = Baloo2FontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (gate.isCompleted) Color(0xFF2E7D32) else ForestInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("evolution_gate_title"),
                            )

                            // Row of letter target slots (46.dp x 50.dp each)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .graphicsLayer {
                                        translationX = with(density) { shakeAnim.value.dp.toPx() }
                                    }
                                    .testTag("evolution_gate_slots_row"),
                            ) {
                                spec.letters.forEachIndexed { index, expectedLetter ->
                                    val placed = gate.placedLetters.getOrNull(index)
                                    val isNextTarget = !gate.isCompleted && index == nextEmptyIndex
                                    val isHovered = hoveredSlotIndex == index
                                    EvolutionLetterSlot(
                                        expectedLetter = expectedLetter,
                                        placedLetter = placed,
                                        showGhostHint = spec.showGhostHints,
                                        isNextTarget = isNextTarget,
                                        isHovered = isHovered,
                                        pulsePhase = slotPulse,
                                        onPositioned = { rect -> slotBoundsMap[index] = rect },
                                        onTapEmptySlot = { onSpeakWord() },
                                        modifier = Modifier.testTag("evolution_gate_slot_$index"),
                                    )
                                }
                            }

                            // Letter Tile Tray (48.dp x 48.dp raised wooden/candy tiles, Tap + Drag & Drop)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.testTag("evolution_gate_tray_row"),
                            ) {
                                gate.trayTiles.forEach { tile ->
                                    val isCurrentlyDragged = draggingTile?.uid == tile.uid
                                    EvolutionTrayLetterTile(
                                        tile = tile,
                                        isBeingDragged = isCurrentlyDragged,
                                        isInteractionEnabled = !gate.isCompleted,
                                        onTap = {
                                            if (!currentCompleted) {
                                                currentOnSelectOrDrop(tile.uid, null)
                                            }
                                        },
                                        onDragStart = { startCenterInRoot ->
                                            if (!currentCompleted) {
                                                draggingTile = tile
                                                dragCenterInRoot = startCenterInRoot
                                            }
                                        },
                                        onDragMove = { delta ->
                                            dragCenterInRoot += delta
                                        },
                                        onDragEnd = {
                                            val dropSlot = findBestDropSlotIndex(
                                                dropCenterInRoot = dragCenterInRoot,
                                                placedLetters = currentPlaced,
                                                slotBounds = slotBoundsMap,
                                                tolerancePx = dropTolerancePx,
                                            )
                                            draggingTile = null
                                            if (dropSlot != null && !currentCompleted) {
                                                currentOnSelectOrDrop(tile.uid, dropSlot)
                                            }
                                        },
                                        onDragCancel = {
                                            draggingTile = null
                                        },
                                        modifier = Modifier.testTag("evolution_gate_tile_${tile.uid}"),
                                    )
                                }
                            }
                        }
                    }

                    // Close [✕] button (44.dp visual inside 48.dp touch target) at top-right of card
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(48.dp)
                            .clickable(onClick = onClose)
                            .testTag("evolution_gate_close_button"),
                    ) {
                        Surface(
                            color = Color(0xFFFFEFE6),
                            shape = CircleShape,
                            border = BorderStroke(2.dp, Color(0xFFE07A5F)),
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Đóng bảng ghép chữ",
                                    tint = Color(0xFFC84B31),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating dragged letter ghost following finger seamlessly across the dialog
        val activeDragTile = draggingTile
        if (activeDragTile != null && !gate.isCompleted) {
            val localX = (dragCenterInRoot.x - rootBounds.left - tileHalfPx).roundToInt()
            val localY = (dragCenterInRoot.y - rootBounds.top - tileHalfPx).roundToInt()
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(localX, localY) }
                    .graphicsLayer {
                        scaleX = 1.16f
                        scaleY = 1.16f
                    },
            ) {
                RaisedLetterTileFace(
                    letter = activeDragTile.letter,
                    isHighlighted = hoveredSlotIndex != null,
                )
            }
        }
    }
}

private fun findBestDropSlotIndex(
    dropCenterInRoot: Offset,
    placedLetters: List<String?>,
    slotBounds: Map<Int, Rect>,
    tolerancePx: Float,
): Int? {
    var bestIdx: Int? = null
    var bestDistSq = Float.MAX_VALUE
    placedLetters.forEachIndexed { idx, placed ->
        if (placed != null) return@forEachIndexed
        val rect = slotBounds[idx] ?: return@forEachIndexed
        val expanded = Rect(
            left = rect.left - tolerancePx,
            top = rect.top - tolerancePx,
            right = rect.right + tolerancePx,
            bottom = rect.bottom + tolerancePx,
        )
        if (expanded.contains(dropCenterInRoot)) {
            val dx = dropCenterInRoot.x - rect.center.x
            val dy = dropCenterInRoot.y - rect.center.y
            val distSq = dx * dx + dy * dy
            if (distSq < bestDistSq) {
                bestDistSq = distSq
                bestIdx = idx
            }
        }
    }
    return bestIdx
}

@Composable
private fun EvolutionLetterSlot(
    expectedLetter: String,
    placedLetter: String?,
    showGhostHint: Boolean,
    isNextTarget: Boolean,
    isHovered: Boolean,
    pulsePhase: Float,
    onPositioned: (Rect) -> Unit,
    onTapEmptySlot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isFilled = placedLetter != null
    val fillScale by animateFloatAsState(
        targetValue = when {
            isFilled -> 1.04f
            isHovered -> 1.08f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "evo_slot_fill_scale",
    )

    val bgColor = when {
        isFilled -> LeafGreen
        isHovered -> Color(0xFFFFF3C4)
        else -> Color(0xFFF6EFE0)
    }
    val borderColor = when {
        isFilled -> Color(0xFF2E7D32)
        isHovered -> HoneyOrange
        isNextTarget -> HoneyOrange.copy(alpha = 0.55f + 0.45f * pulsePhase)
        else -> Color(0xFFD2B48C)
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isNextTarget || isHovered || isFilled) 2.5.dp else 1.8.dp,
            color = borderColor,
        ),
        shadowElevation = if (isFilled) 4.dp else 1.dp,
        modifier = modifier
            .size(width = 46.dp, height = 50.dp)
            .graphicsLayer {
                scaleX = fillScale
                scaleY = fillScale
            }
            .onGloballyPositioned { coords ->
                onPositioned(coords.boundsInRoot())
            }
            .clickable(enabled = !isFilled, onClick = onTapEmptySlot),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                placedLetter != null -> {
                    Text(
                        text = placedLetter,
                        fontFamily = Baloo2FontFamily,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                }
                showGhostHint -> {
                    Text(
                        text = expectedLetter,
                        fontFamily = Baloo2FontFamily,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestInk.copy(alpha = 0.25f),
                    )
                }
            }
        }
    }
}

@Composable
private fun EvolutionTrayLetterTile(
    tile: EvolutionLetterTile,
    isBeingDragged: Boolean,
    isInteractionEnabled: Boolean,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var tileBounds by remember { mutableStateOf(Rect.Zero) }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragMove by rememberUpdatedState(onDragMove)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    if (tile.isUsed) {
        // Recessed wooden socket showing the tile was placed above
        Surface(
            color = Color(0xFFEBDDC6).copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, Color(0xFFD2B48C).copy(alpha = 0.65f)),
            modifier = modifier.size(48.dp),
        ) {}
        return
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .onGloballyPositioned { coords ->
                tileBounds = coords.boundsInRoot()
            }
            .graphicsLayer {
                alpha = if (isBeingDragged) 0.24f else 1f
            }
            .pointerInput(tile.uid, isInteractionEnabled) {
                if (!isInteractionEnabled) return@pointerInput
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    var totalMoved = 0f
                    var startedDrag = false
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
                                if (!startedDrag && totalMoved >= slop) {
                                    startedDrag = true
                                    val startCenter = Offset(
                                        x = tileBounds.left + change.position.x,
                                        y = tileBounds.top + change.position.y,
                                    )
                                    currentOnDragStart(startCenter)
                                } else if (startedDrag) {
                                    currentOnDragMove(delta)
                                }
                            }
                        }
                        if (startedDrag) {
                            currentOnDragEnd()
                        } else {
                            currentOnTap()
                        }
                    } catch (t: Throwable) {
                        if (startedDrag) currentOnDragCancel()
                        throw t
                    }
                }
            },
    ) {
        RaisedLetterTileFace(
            letter = tile.letter,
            isHighlighted = false,
        )
    }
}

@Composable
private fun RaisedLetterTileFace(
    letter: String,
    isHighlighted: Boolean,
) {
    // 3D wooden-candy raised tile
    Box(modifier = Modifier.size(48.dp)) {
        // Bottom bevel lip
        Surface(
            color = if (isHighlighted) Color(0xFFD97706) else Color(0xFFB9722E),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 3.dp),
        ) {}
        // Top glossy face
        Surface(
            color = if (isHighlighted) Color(0xFFFFF3B0) else Color(0xFFFFE082),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(2.dp, Color(0xFFFFFFFF)),
            shadowElevation = 3.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 3.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = letter,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF4A2810),
                )
            }
        }
    }
}

@Composable
private fun KeystoneCreatureArtwork(
    creatureId: String,
    isCompleted: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val infinite = rememberInfiniteTransition(label = "keystone_creature_idle")
    val bobPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800),
            repeatMode = RepeatMode.Restart,
        ),
        label = "keystone_creature_bob",
    )

    when (creatureId) {
        "frog" -> {
            BoxWithConstraints(contentAlignment = Alignment.Center, modifier = modifier) {
                val px = with(density) { minOf(maxWidth, maxHeight).toPx() * 0.92f }
                FrogSpritesheetSprite(
                    isHopping = isCompleted,
                    hopProgress = if (isCompleted) 0.45f else 0f,
                    isLarge = false,
                    facingRight = true,
                    visualSizePx = px,
                )
            }
        }
        "squirrel" -> {
            SquirrelSpritesheetSprite(
                animState = SquirrelAnimationState.ON_TREE,
                facingRight = true,
                isMoving = isCompleted,
                anchorBottomCenter = false,
                modifier = modifier,
                fallbackContent = {
                    SpeciesSprite2D(
                        species = SpeciesId.SQUIRREL,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
            )
        }
        "bird" -> {
            BirdSpritesheetSprite(
                animState = BirdAnimationState.FLYING,
                facingRight = true,
                modifier = modifier,
                fallbackContent = {
                    SpeciesSprite2D(
                        species = SpeciesId.SPARROW,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
            )
        }
        "turtle" -> {
            SpeciesSprite2D(
                species = SpeciesId.TORTOISE,
                modifier = modifier,
            )
        }
        else -> {
            Canvas(modifier = modifier) {
                val cx = size.width * 0.50f
                val cy = size.height * 0.52f + sin(bobPhase) * size.minDimension * 0.025f
                val r = size.minDimension * 0.34f
                val outline = Color(0xFF3A2416)
                val sw = (r * 0.085f).coerceAtLeast(2.2f)
                when (creatureId) {
                    "ant" -> drawKeystoneAnt(cx, cy, r, bobPhase, outline, sw)
                    "spider" -> drawKeystoneSpider(cx, cy, r, bobPhase, outline, sw)
                    "giraffe" -> drawKeystoneGiraffe(cx, cy + r * 0.24f, r * 0.78f, bobPhase, outline, sw)
                    "monkey" -> drawKeystoneMonkey(cx, cy, r * 1.04f, bobPhase, outline, sw)
                    "elephant" -> drawKeystoneElephant(cx - r * 0.12f, cy + r * 0.06f, r * 0.88f, bobPhase, outline, sw)
                }
            }
        }
    }
}

private fun DrawScope.drawKeystoneAnt(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    val wiggle = sin(phase * 2f) * r * 0.10f
    for (i in -1..1) {
        val lx = cx + i * r * 0.36f
        drawLine(outline, Offset(lx, cy + r * 0.16f), Offset(lx - r * 0.18f + wiggle * i, cy + r * 0.62f), sw * 0.9f, StrokeCap.Round)
        drawLine(outline, Offset(lx, cy + r * 0.16f), Offset(lx + r * 0.18f - wiggle * i, cy + r * 0.56f), sw * 0.9f, StrokeCap.Round)
    }
    drawOval(Color(0xFF7B331B), Offset(cx - r * 1.02f, cy - r * 0.24f), Size(r * 0.80f, r * 0.60f))
    drawOval(outline, Offset(cx - r * 1.02f, cy - r * 0.24f), Size(r * 0.80f, r * 0.60f), style = Stroke(sw * 0.75f))
    drawCircle(Color(0xFF964226), r * 0.28f, Offset(cx - r * 0.06f, cy + r * 0.06f))
    drawCircle(Color(0xFFA64B2A), r * 0.36f, Offset(cx + r * 0.48f, cy - r * 0.02f))
    drawCircle(outline, r * 0.36f, Offset(cx + r * 0.48f, cy - r * 0.02f), style = Stroke(sw * 0.75f))
    drawCircle(Color.White, r * 0.12f, Offset(cx + r * 0.58f, cy - r * 0.10f))
    drawCircle(Color.Black, r * 0.065f, Offset(cx + r * 0.61f, cy - r * 0.10f))
    drawArc(
        color = Color(0xFFFFD8A6),
        startAngle = 20f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(cx + r * 0.42f, cy - r * 0.02f),
        size = Size(r * 0.26f, r * 0.22f),
        style = Stroke(sw * 0.7f, cap = StrokeCap.Round),
    )
    drawLine(outline, Offset(cx + r * 0.64f, cy - r * 0.28f), Offset(cx + r * 0.94f, cy - r * 0.62f + wiggle), sw * 0.8f, StrokeCap.Round)
    drawLine(outline, Offset(cx + r * 0.52f, cy - r * 0.32f), Offset(cx + r * 0.76f, cy - r * 0.68f - wiggle), sw * 0.8f, StrokeCap.Round)
}

private fun DrawScope.drawKeystoneSpider(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    // Silk thread above
    drawLine(
        color = Color(0xFFDCE7EE),
        start = Offset(cx, cy - r * 1.35f),
        end = Offset(cx, cy - r * 0.50f),
        strokeWidth = sw * 0.65f,
        cap = StrokeCap.Round,
    )
    val legColor = Color(0xFF4A2545)
    val bodyColor = Color(0xFF6B3666)
    val bellyHighlight = Color(0xFF93518E)
    // 8 friendly curved legs (4 left, 4 right)
    val legAngles = listOf(-0.48f, -0.15f, 0.20f, 0.55f)
    legAngles.forEachIndexed { idx, baseAngle ->
        val wiggle = sin(phase * 2f + idx * 0.9f) * 0.08f
        for (side in listOf(-1f, 1f)) {
            val a = baseAngle + wiggle * side
            val hip = Offset(cx + side * r * 0.52f, cy + sin(a) * r * 0.25f)
            val knee = Offset(cx + side * r * 0.98f, cy + (a - 0.35f) * r * 0.68f)
            val tip = Offset(cx + side * r * 1.18f, cy + (a + 0.35f) * r * 0.82f)
            val legPath = Path().apply {
                moveTo(hip.x, hip.y)
                quadraticTo(knee.x, knee.y, tip.x, tip.y)
            }
            drawPath(legPath, legColor, style = Stroke(width = sw * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
    // Round plum body & cute head
    drawCircle(bodyColor, r * 0.72f, Offset(cx, cy + r * 0.08f))
    drawCircle(bellyHighlight, r * 0.42f, Offset(cx - r * 0.12f, cy - r * 0.02f))
    drawCircle(outline, r * 0.72f, Offset(cx, cy + r * 0.08f), style = Stroke(sw))
    // Big sparkling eyes + happy smile
    drawCircle(Color.White, r * 0.21f, Offset(cx - r * 0.24f, cy - r * 0.02f))
    drawCircle(Color.White, r * 0.21f, Offset(cx + r * 0.24f, cy - r * 0.02f))
    drawCircle(Color(0xFF1F1624), r * 0.11f, Offset(cx - r * 0.22f, cy - r * 0.02f))
    drawCircle(Color(0xFF1F1624), r * 0.11f, Offset(cx + r * 0.22f, cy - r * 0.02f))
    drawCircle(Color.White, r * 0.04f, Offset(cx - r * 0.25f, cy - r * 0.06f))
    drawCircle(Color.White, r * 0.04f, Offset(cx + r * 0.19f, cy - r * 0.06f))
    drawArc(
        color = Color(0xFFFFB6C1),
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.22f, cy + r * 0.14f),
        size = Size(r * 0.44f, r * 0.24f),
        style = Stroke(sw * 0.85f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawKeystoneGiraffe(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    val gold = Color(0xFFFFCA4B)
    val spot = Color(0xFFA65B2A)
    val sway = sin(phase) * r * 0.06f
    drawLine(gold, Offset(cx - r * 0.44f, cy + r * 0.15f), Offset(cx - r * 0.50f, cy + r * 0.88f), sw * 2.0f, StrokeCap.Round)
    drawLine(gold, Offset(cx + r * 0.22f, cy + r * 0.15f), Offset(cx + r * 0.28f, cy + r * 0.88f), sw * 2.0f, StrokeCap.Round)
    drawOval(gold, Offset(cx - r * 0.72f, cy - r * 0.22f), Size(r * 1.26f, r * 0.64f))
    drawCircle(spot, r * 0.14f, Offset(cx - r * 0.30f, cy + r * 0.05f))
    drawCircle(spot, r * 0.12f, Offset(cx + r * 0.06f, cy + r * 0.12f))
    val headX = cx + r * 0.62f + sway
    val headY = cy - r * 1.24f
    drawLine(gold, Offset(cx + r * 0.26f, cy - r * 0.10f), Offset(headX - r * 0.08f, headY + r * 0.12f), r * 0.30f, StrokeCap.Round)
    drawCircle(spot, r * 0.09f, Offset(cx + r * 0.40f, cy - r * 0.54f))
    drawCircle(spot, r * 0.09f, Offset(cx + r * 0.50f, cy - r * 0.90f))
    drawLine(spot, Offset(headX - r * 0.12f, headY - r * 0.14f), Offset(headX - r * 0.20f, headY - r * 0.40f), sw, StrokeCap.Round)
    drawCircle(spot, r * 0.08f, Offset(headX - r * 0.20f, headY - r * 0.42f))
    drawOval(gold, Offset(headX - r * 0.22f, headY - r * 0.20f), Size(r * 0.68f, r * 0.38f))
    drawCircle(Color.Black, r * 0.08f, Offset(headX + r * 0.14f, headY - r * 0.04f))
    drawOval(outline, Offset(cx - r * 0.72f, cy - r * 0.22f), Size(r * 1.26f, r * 0.64f), style = Stroke(sw * 0.8f))
}

private fun DrawScope.drawKeystoneMonkey(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    val furBrown = Color(0xFF9C5B2E)
    val furDark = Color(0xFF7B431E)
    val facePeach = Color(0xFFFFD8B1)
    val earWiggle = sin(phase * 1.4f) * r * 0.04f

    // Curly tail peeking out on left
    val tailPath = Path().apply {
        moveTo(cx - r * 0.52f, cy + r * 0.54f)
        cubicTo(
            cx - r * 1.18f, cy + r * 0.42f,
            cx - r * 1.12f, cy - r * 0.16f + earWiggle,
            cx - r * 0.84f, cy - r * 0.04f + earWiggle,
        )
    }
    drawPath(tailPath, furDark, style = Stroke(width = sw * 1.4f, cap = StrokeCap.Round))

    // Big round ears
    drawCircle(furBrown, r * 0.34f, Offset(cx - r * 0.78f, cy - r * 0.04f + earWiggle))
    drawCircle(facePeach, r * 0.20f, Offset(cx - r * 0.78f, cy - r * 0.04f + earWiggle))
    drawCircle(outline, r * 0.34f, Offset(cx - r * 0.78f, cy - r * 0.04f + earWiggle), style = Stroke(sw * 0.75f))

    drawCircle(furBrown, r * 0.34f, Offset(cx + r * 0.78f, cy - r * 0.04f - earWiggle))
    drawCircle(facePeach, r * 0.20f, Offset(cx + r * 0.78f, cy - r * 0.04f - earWiggle))
    drawCircle(outline, r * 0.34f, Offset(cx + r * 0.78f, cy - r * 0.04f - earWiggle), style = Stroke(sw * 0.75f))

    // Cute hair tuft on top
    val tuft = Path().apply {
        moveTo(cx - r * 0.12f, cy - r * 0.76f)
        quadraticTo(cx + r * 0.02f, cy - r * 1.08f, cx + r * 0.18f, cy - r * 0.74f)
        close()
    }
    drawPath(tuft, furDark)

    // Main round monkey head
    drawCircle(furBrown, r * 0.78f, Offset(cx, cy))
    drawCircle(outline, r * 0.78f, Offset(cx, cy), style = Stroke(sw))

    // Heart-like peach face mask (two overlapping upper ovals + wide smile muzzle)
    drawCircle(facePeach, r * 0.32f, Offset(cx - r * 0.22f, cy - r * 0.16f))
    drawCircle(facePeach, r * 0.32f, Offset(cx + r * 0.22f, cy - r * 0.16f))
    drawOval(facePeach, Offset(cx - r * 0.56f, cy - r * 0.04f), Size(r * 1.12f, r * 0.72f))

    // Rosy cheeks
    drawCircle(Color(0xFFFF8A9B).copy(alpha = 0.55f), r * 0.12f, Offset(cx - r * 0.36f, cy + r * 0.12f))
    drawCircle(Color(0xFFFF8A9B).copy(alpha = 0.55f), r * 0.12f, Offset(cx + r * 0.36f, cy + r * 0.12f))

    // Bright cheerful eyes
    drawCircle(Color.White, r * 0.16f, Offset(cx - r * 0.22f, cy - r * 0.16f))
    drawCircle(Color.White, r * 0.16f, Offset(cx + r * 0.22f, cy - r * 0.16f))
    drawCircle(Color(0xFF2B180C), r * 0.095f, Offset(cx - r * 0.20f, cy - r * 0.15f))
    drawCircle(Color(0xFF2B180C), r * 0.095f, Offset(cx + r * 0.20f, cy - r * 0.15f))
    drawCircle(Color.White, r * 0.035f, Offset(cx - r * 0.23f, cy - r * 0.19f))
    drawCircle(Color.White, r * 0.035f, Offset(cx + r * 0.17f, cy - r * 0.19f))

    // Tiny button nostrils & big grin
    drawCircle(furDark, r * 0.045f, Offset(cx - r * 0.06f, cy + r * 0.06f))
    drawCircle(furDark, r * 0.045f, Offset(cx + r * 0.06f, cy + r * 0.06f))
    drawArc(
        color = furDark,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - r * 0.28f, cy + r * 0.14f),
        size = Size(r * 0.56f, r * 0.30f),
        style = Stroke(sw * 0.9f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawKeystoneElephant(
    cx: Float,
    cy: Float,
    r: Float,
    phase: Float,
    outline: Color,
    sw: Float,
) {
    val bodyCol = Color(0xFF8E9EAE)
    val earCol = Color(0xFF7B8C9C)
    val earFlap = sin(phase * 1.5f) * r * 0.08f
    drawRoundRect(bodyCol, Offset(cx - r * 0.72f, cy + r * 0.18f), Size(r * 0.36f, r * 0.66f), CornerRadius(8f))
    drawRoundRect(bodyCol, Offset(cx + r * 0.18f, cy + r * 0.18f), Size(r * 0.36f, r * 0.66f), CornerRadius(8f))
    drawOval(bodyCol, Offset(cx - r * 0.98f, cy - r * 0.62f), Size(r * 1.66f, r * 1.18f))
    drawCircle(bodyCol, r * 0.56f, Offset(cx + r * 0.54f, cy - r * 0.32f))
    drawOval(earCol, Offset(cx + r * 0.08f - earFlap, cy - r * 0.66f), Size(r * 0.58f, r * 0.78f))
    val trunk = Path().apply {
        moveTo(cx + r * 0.92f, cy - r * 0.24f)
        quadraticTo(cx + r * 1.32f, cy + r * 0.10f, cx + r * 1.10f, cy + r * 0.46f)
    }
    drawPath(trunk, bodyCol, style = Stroke(r * 0.24f, cap = StrokeCap.Round))
    drawLine(Color(0xFFFFF8E1), Offset(cx + r * 0.84f, cy - r * 0.04f), Offset(cx + r * 1.16f, cy - r * 0.14f), sw * 1.6f, StrokeCap.Round)
    drawCircle(Color.Black, r * 0.09f, Offset(cx + r * 0.74f, cy - r * 0.44f))
    drawOval(outline, Offset(cx - r * 0.98f, cy - r * 0.62f), Size(r * 1.66f, r * 1.18f), style = Stroke(sw))
}
