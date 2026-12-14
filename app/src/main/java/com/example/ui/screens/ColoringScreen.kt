package com.example.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioFeedbackManager
import com.example.model.BrushSizeOption
import com.example.model.ColoringCatalog
import com.example.model.ColoringMaskExtractor
import com.example.model.CrayonColorOption
import com.example.model.CreatureJournalEntry
import com.example.model.CreatureJournalRepository
import com.example.model.StrokePath
import com.example.model.StrokePoint
import com.example.ui.sheets.CreatureJournalIllustration
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.CardWhite
import com.example.ui.theme.ForestInk
import com.example.ui.theme.ForestMuted
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SoftBorder
import com.example.ui.theme.SunYellow
import com.example.ui.theme.SunnyCream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PaperWarmWhite = Color(ColoringCatalog.PAPER_WHITE_ARGB)
private val StudioBackdropBottom = Color(0xFFF6ECD4)
private val StudioPaperRim = Color(0xFFE7D8B6)

/**
 * Kid-friendly Coloring Mode screen ("Chế độ tô màu") for Cây Tri Thức.
 *
 * Uses a strict 4-layer masked compositing stack so children can NEVER color outside the lines:
 * 1. Layer 1 (Outer Background): Warm cream paper `SunnyCream` inside the drawing frame.
 * 2. Layer 2 (Valid Fill Area - Mask): Solid opaque white silhouette (`0xFFFFFFFF`) of the creature
 *    (or the enclosed interior extracted from a custom `coloringAsset` PNG).
 * 3. Layer 3 (Child's Strokes): Drawn on the same `CompositingStrategy.Offscreen` canvas using
 *    `BlendMode.SrcAtop`, automatically clipping any out-of-bounds swipe outside the creature body.
 * 4. Layer 4 (Top Bold Black Outline): Crisp dark contour (`Stroke` / `lineArtBitmap`) rendered on
 *    top so outlines remain sharp and are never covered by crayon fills.
 */
@Composable
fun ColoringScreen(
    creatureId: String,
    unlockedEntryIds: Set<String> = emptySet(),
    audioManager: AudioFeedbackManager? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val entry = remember(context, creatureId, unlockedEntryIds) {
        val allEntries = CreatureJournalRepository.loadFromAssets(context).map { item ->
            if (!item.unlocked && item.id in unlockedEntryIds) item.copy(unlocked = true) else item
        }
        CreatureJournalRepository.findById(allEntries, creatureId)
            ?: allEntries.firstOrNull()
            ?: CreatureJournalRepository.defaultEntries.first()
    }

    val lineArtBitmap: ImageBitmap? = remember(context, entry.id, entry.coloringAsset) {
        loadColoringPngOrNull(context, entry.coloringAsset)
    }

    var strokes by remember(entry.id) { mutableStateOf<List<StrokePath>>(emptyList()) }
    var selectedTool by remember(entry.id) { mutableStateOf(ColoringCatalog.crayonColors.first()) }
    var selectedBrush by remember(entry.id) { mutableStateOf(BrushSizeOption.MEDIUM) }
    var celebrationSeq by remember(entry.id) { mutableIntStateOf(0) }
    var showCelebrationBanner by remember(entry.id) { mutableStateOf(false) }

    val celebrationProgress = remember { Animatable(0f) }
    LaunchedEffect(celebrationSeq) {
        if (celebrationSeq > 0) {
            showCelebrationBanner = true
            celebrationProgress.snapTo(0f)
            celebrationProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
            )
            delay(1500L)
            showCelebrationBanner = false
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SunnyCream, StudioBackdropBottom),
                ),
            )
            .drawBehind {
                // Soft warm studio sunlight circles for storybook atmosphere
                drawCircle(
                    color = SunYellow.copy(alpha = 0.14f),
                    radius = size.minDimension * 0.42f,
                    center = Offset(size.width * 0.12f, size.height * 0.10f),
                )
                drawCircle(
                    color = HoneyOrange.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.36f,
                    center = Offset(size.width * 0.90f, size.height * 0.88f),
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("coloring_screen"),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            val isLandscape = maxWidth > maxHeight
            val isCompactToolbar = isLandscape && maxHeight < 420.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Top Toolbar: Back (left, >=48dp) · Creature Name (center) · Done (right, >=48dp)
                ColoringTopToolbar(
                    creatureName = entry.name,
                    compact = isCompactToolbar,
                    onBack = {
                        audioManager?.stopSpeaking()
                        onBack()
                    },
                    onDone = {
                        celebrationSeq += 1
                        audioManager?.playCelebrate()
                        audioManager?.speak("Tuyệt vời! Bé tô màu ${entry.name} thật đẹp!")
                    },
                )

                // Adaptive workspace: Side tray in Landscape, Bottom tray in Portrait
                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            ColoringPaperCanvas(
                                entry = entry,
                                lineArtBitmap = lineArtBitmap,
                                strokes = strokes,
                                selectedTool = selectedTool,
                                selectedBrush = selectedBrush,
                                celebrationProgress = if (celebrationSeq > 0) celebrationProgress.value else 0f,
                                showCelebrationBanner = showCelebrationBanner,
                                onStartStroke = { point ->
                                    strokes = ColoringCatalog.startStroke(
                                        strokes = strokes,
                                        startPoint = point,
                                        tool = selectedTool,
                                        brushSize = selectedBrush,
                                    )
                                },
                                onAppendStrokePoint = { point ->
                                    strokes = ColoringCatalog.appendPointToLastStroke(strokes, point)
                                },
                            )
                        }

                        ColoringSideToolTray(
                            selectedTool = selectedTool,
                            selectedBrush = selectedBrush,
                            canUndoOrClear = strokes.isNotEmpty(),
                            onSelectTool = { tool ->
                                selectedTool = tool
                                audioManager?.playPop()
                            },
                            onSelectBrush = { brush ->
                                selectedBrush = brush
                                audioManager?.playPop()
                            },
                            onUndo = {
                                if (strokes.isNotEmpty()) {
                                    strokes = ColoringCatalog.undoLastStroke(strokes)
                                    audioManager?.playPop()
                                }
                            },
                            onClear = {
                                if (strokes.isNotEmpty()) {
                                    strokes = ColoringCatalog.clearAllStrokes()
                                    audioManager?.playSwoosh()
                                }
                            },
                            modifier = Modifier
                                .width(196.dp)
                                .fillMaxHeight(),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            ColoringPaperCanvas(
                                entry = entry,
                                lineArtBitmap = lineArtBitmap,
                                strokes = strokes,
                                selectedTool = selectedTool,
                                selectedBrush = selectedBrush,
                                celebrationProgress = if (celebrationSeq > 0) celebrationProgress.value else 0f,
                                showCelebrationBanner = showCelebrationBanner,
                                onStartStroke = { point ->
                                    strokes = ColoringCatalog.startStroke(
                                        strokes = strokes,
                                        startPoint = point,
                                        tool = selectedTool,
                                        brushSize = selectedBrush,
                                    )
                                },
                                onAppendStrokePoint = { point ->
                                    strokes = ColoringCatalog.appendPointToLastStroke(strokes, point)
                                },
                            )
                        }

                        ColoringBottomToolTray(
                            selectedTool = selectedTool,
                            selectedBrush = selectedBrush,
                            canUndoOrClear = strokes.isNotEmpty(),
                            onSelectTool = { tool ->
                                selectedTool = tool
                                audioManager?.playPop()
                            },
                            onSelectBrush = { brush ->
                                selectedBrush = brush
                                audioManager?.playPop()
                            },
                            onUndo = {
                                if (strokes.isNotEmpty()) {
                                    strokes = ColoringCatalog.undoLastStroke(strokes)
                                    audioManager?.playPop()
                                }
                            },
                            onClear = {
                                if (strokes.isNotEmpty()) {
                                    strokes = ColoringCatalog.clearAllStrokes()
                                    audioManager?.playSwoosh()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColoringTopToolbar(
    creatureName: String,
    compact: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Back Button (>= 48dp touch target)
        val cdBack = stringResource(R.string.cd_coloring_back)
        Surface(
            color = CardWhite,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.6.dp, SoftBorder),
            shadowElevation = 4.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .clip(RoundedCornerShape(18.dp))
                .semantics { contentDescription = cdBack }
                .clickable(role = Role.Button, onClick = onBack)
                .testTag("coloring_back_button"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = if (compact) 12.dp else 14.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    tint = ForestInk,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.coloring_back),
                    fontFamily = Baloo2FontFamily,
                    fontSize = if (compact) 14.sp else 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                )
            }
        }

        // Creature Name Center Pill
        Surface(
            color = CardWhite.copy(alpha = 0.94f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, StudioPaperRim),
            shadowElevation = 2.dp,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(horizontal = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = if (compact) 5.dp else 7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = HoneyOrange,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = creatureName,
                    fontFamily = Baloo2FontFamily,
                    fontSize = if (compact) 17.sp else 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("coloring_creature_title"),
                )
            }
        }

        // Done / Celebrate Button (>= 48dp touch target)
        val cdDone = stringResource(R.string.cd_coloring_done)
        Button(
            onClick = onDone,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LeafGreen,
                contentColor = Color.White,
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
            contentPadding = PaddingValues(horizontal = if (compact) 12.dp else 16.dp, vertical = 0.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .semantics { contentDescription = cdDone }
                .testTag("coloring_done_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.coloring_done),
                fontFamily = Baloo2FontFamily,
                fontSize = if (compact) 14.sp else 15.5.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * 4-Layer Masked Drawing Paper Canvas:
 * - Layer 1: Warm `SunnyCream` paper backdrop inside the rounded drawing board.
 * - Layer 2: Solid opaque white (`0xFFFFFFFF`) creature silhouette / enclosed PNG interior mask.
 * - Layer 3: Child's smooth finger strokes rendered inside the same `Offscreen` layer with
 *   `BlendMode.SrcAtop` so out-of-bounds coloring is clipped cleanly away.
 * - Layer 4: Crisp dark outline (`outlineBitmap` or `lineArtBitmap`) placed above child strokes.
 */
@Composable
private fun ColoringPaperCanvas(
    entry: CreatureJournalEntry,
    lineArtBitmap: ImageBitmap?,
    strokes: List<StrokePath>,
    selectedTool: CrayonColorOption,
    selectedBrush: BrushSizeOption,
    celebrationProgress: Float,
    showCelebrationBanner: Boolean,
    onStartStroke: (StrokePoint) -> Unit,
    onAppendStrokePoint: (StrokePoint) -> Unit,
) {
    val density = LocalDensity.current
    var paperSizePx by remember { mutableStateOf(IntSize.Zero) }
    var maskBitmap by remember(entry.id, entry.image, lineArtBitmap) { mutableStateOf<ImageBitmap?>(null) }
    var outlineBitmap by remember(entry.id, entry.image, lineArtBitmap) { mutableStateOf<ImageBitmap?>(null) }

    val templateSidePx = remember(paperSizePx, lineArtBitmap) {
        if (lineArtBitmap == null && paperSizePx.width > 0 && paperSizePx.height > 0) {
            (minOf(paperSizePx.width, paperSizePx.height) * 0.86f).roundToInt().coerceAtLeast(32)
        } else {
            0
        }
    }

    val (templateDstOffset, templateDstSize) = remember(paperSizePx, lineArtBitmap, templateSidePx) {
        if (paperSizePx.width <= 0 || paperSizePx.height <= 0) {
            IntOffset.Zero to IntSize.Zero
        } else if (lineArtBitmap != null) {
            val maxW = paperSizePx.width * 0.88f
            val maxH = paperSizePx.height * 0.88f
            val bmpW = lineArtBitmap.width.toFloat().coerceAtLeast(1f)
            val bmpH = lineArtBitmap.height.toFloat().coerceAtLeast(1f)
            val scale = minOf(maxW / bmpW, maxH / bmpH)
            val fitW = (bmpW * scale).roundToInt().coerceAtLeast(1)
            val fitH = (bmpH * scale).roundToInt().coerceAtLeast(1)
            val offset = IntOffset(
                x = (paperSizePx.width - fitW) / 2,
                y = (paperSizePx.height - fitH) / 2,
            )
            offset to IntSize(fitW, fitH)
        } else if (templateSidePx > 0) {
            val offset = IntOffset(
                x = (paperSizePx.width - templateSidePx) / 2,
                y = (paperSizePx.height - templateSidePx) / 2,
            )
            offset to IntSize(templateSidePx, templateSidePx)
        } else {
            IntOffset.Zero to IntSize.Zero
        }
    }

    val captureLayer = rememberGraphicsLayer()
    val hasRecordedTemplate = remember(entry.id, entry.image, templateSidePx) { AtomicBoolean(false) }

    LaunchedEffect(entry.id, entry.image, lineArtBitmap, templateSidePx) {
        if (lineArtBitmap != null) {
            val interiorMask = withContext(Dispatchers.Default) {
                runCatching { ColoringMaskExtractor.buildLineArtInteriorMask(lineArtBitmap) }.getOrNull()
            }
            maskBitmap = interiorMask
            outlineBitmap = lineArtBitmap
        } else if (templateSidePx > 0) {
            while (!hasRecordedTemplate.get()) {
                withFrameNanos { }
            }
            val captured = runCatching { captureLayer.toImageBitmap() }.getOrNull()
            if (captured != null) {
                val pair = withContext(Dispatchers.Default) {
                    runCatching { ColoringMaskExtractor.buildVectorMaskAndOutline(captured) }.getOrNull()
                }
                if (pair != null) {
                    maskBitmap = pair.first
                    outlineBitmap = pair.second
                }
            }
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize(),
    ) {
        val targetAspect = 1.15f
        val paperModifier = if (maxWidth / maxHeight > targetAspect) {
            Modifier
                .fillMaxHeight()
                .aspectRatio(targetAspect)
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(targetAspect)
        }

        // Outer SunnyCream framed paper board with gentle drop shadow
        Surface(
            color = SunnyCream,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(2.5.dp, StudioPaperRim),
            shadowElevation = 8.dp,
            modifier = paperModifier.testTag("coloring_paper_frame"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .clip(RoundedCornerShape(20.dp))
                    // Layer 1 (Outer Background): Warm cream paper SunnyCream
                    .background(SunnyCream)
                    .onSizeChanged { paperSizePx = it },
            ) {
                // Offscreen template recorder for built-in vector sprites (invisible on screen)
                if (lineArtBitmap == null && templateSidePx > 0) {
                    val sideDp = with(density) { templateSidePx.toDp() }
                    Box(
                        modifier = Modifier
                            .size(sideDp)
                            .align(Alignment.Center)
                            .clearAndSetSemantics { }
                            .drawWithContent {
                                captureLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                hasRecordedTemplate.set(true)
                            }
                            .testTag("coloring_vector_guide"),
                    ) {
                        CreatureJournalIllustration(
                            imageKey = entry.image,
                            contentDescription = entry.name,
                            animate = false,
                            includeBackdropAccents = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Layer 2 (Solid-white silhouette mask) + Layer 3 (Child strokes via BlendMode.SrcAtop)
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .pointerInput(entry.id, selectedTool.id, selectedBrush.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                down.consume()
                                onStartStroke(
                                    StrokePoint(
                                        xNorm = (down.position.x / w).coerceIn(0f, 1f),
                                        yNorm = (down.position.y / h).coerceIn(0f, 1f),
                                    ),
                                )
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    onAppendStrokePoint(
                                        StrokePoint(
                                            xNorm = (change.position.x / w).coerceIn(0f, 1f),
                                            yNorm = (change.position.y / h).coerceIn(0f, 1f),
                                        ),
                                    )
                                }
                            }
                        }
                        .testTag("coloring_drawing_canvas"),
                ) {
                    val activeMask = maskBitmap
                    if (activeMask != null && templateDstSize.width > 0 && templateDstSize.height > 0) {
                        // Layer 2: Solid white creature fill region
                        drawImage(
                            image = activeMask,
                            dstOffset = templateDstOffset,
                            dstSize = templateDstSize,
                        )
                        // Layer 3: Child's crayon strokes & eraser clipped strictly inside Layer 2
                        strokes.forEach { stroke ->
                            drawSmoothStroke(stroke = stroke)
                        }
                    }
                }

                // Layer 4: Bold crisp dark outline overlaid on top so crayon fills never obscure lines
                val activeOutline = outlineBitmap
                if (activeOutline != null && templateDstSize.width > 0 && templateDstSize.height > 0) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(
                                if (lineArtBitmap != null) {
                                    "coloring_png_overlay"
                                } else {
                                    "coloring_vector_outline"
                                },
                            ),
                    ) {
                        drawImage(
                            image = activeOutline,
                            dstOffset = templateDstOffset,
                            dstSize = templateDstSize,
                        )
                    }
                }

                // Lightweight Star Sparkle Celebration Burst when child taps "Hoàn thành"
                if (celebrationProgress > 0.001f && celebrationProgress < 0.999f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCelebrationStars(progress = celebrationProgress)
                    }
                }

                AnimatedVisibility(
                    visible = showCelebrationBanner,
                    enter = fadeIn(tween(220)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                    exit = fadeOut(tween(300)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    Surface(
                        color = SunYellow,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(2.dp, Color.White),
                        shadowElevation = 6.dp,
                        modifier = Modifier.testTag("coloring_celebration_banner"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ForestInk,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.coloring_celebration_banner, entry.name),
                                fontFamily = Baloo2FontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ForestInk,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColoringSideToolTray(
    selectedTool: CrayonColorOption,
    selectedBrush: BrushSizeOption,
    canUndoOrClear: Boolean,
    onSelectTool: (CrayonColorOption) -> Unit,
    onSelectBrush: (BrushSizeOption) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = CardWhite.copy(alpha = 0.96f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.6.dp, StudioPaperRim),
        shadowElevation = 5.dp,
        modifier = modifier.testTag("coloring_tool_tray"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // 9 Bright Crayon Colors + Eraser (arranged in clean 2-column grid of >= 48dp targets)
            val rows = ColoringCatalog.allPaletteTools.chunked(3)
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                rows.forEach { rowTools ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        rowTools.forEach { tool ->
                            CrayonSwatchButton(
                                tool = tool,
                                isSelected = selectedTool.id == tool.id,
                                onClick = { onSelectTool(tool) },
                            )
                        }
                    }
                }
            }

            // 3 Brush Sizes: Nhỏ, Vừa, To (>= 48dp each)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                BrushSizeOption.entries.forEach { brush ->
                    BrushSizeButton(
                        option = brush,
                        isSelected = selectedBrush == brush,
                        previewColor = if (selectedTool.isEraser) ForestMuted else Color(selectedTool.colorArgb),
                        onClick = { onSelectBrush(brush) },
                    )
                }
            }

            // Undo & Clear Actions (>= 48dp height each)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ToolActionButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = stringResource(R.string.coloring_undo),
                    contentDescriptionText = stringResource(R.string.cd_coloring_undo),
                    enabled = canUndoOrClear,
                    accent = HoneyOrange,
                    testTagName = "coloring_undo_button",
                    onClick = onUndo,
                    modifier = Modifier.weight(1f),
                )
                ToolActionButton(
                    icon = Icons.Rounded.Refresh,
                    label = stringResource(R.string.coloring_clear),
                    contentDescriptionText = stringResource(R.string.cd_coloring_clear),
                    enabled = canUndoOrClear,
                    accent = Color(0xFFE53935),
                    testTagName = "coloring_clear_button",
                    onClick = onClear,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ColoringBottomToolTray(
    selectedTool: CrayonColorOption,
    selectedBrush: BrushSizeOption,
    canUndoOrClear: Boolean,
    onSelectTool: (CrayonColorOption) -> Unit,
    onSelectBrush: (BrushSizeOption) -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = CardWhite.copy(alpha = 0.96f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.6.dp, StudioPaperRim),
        shadowElevation = 6.dp,
        modifier = modifier.testTag("coloring_tool_tray"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Horizontally scrollable row of 9 Crayon Colors + Eraser (all >= 48dp x 48dp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                ColoringCatalog.allPaletteTools.forEach { tool ->
                    CrayonSwatchButton(
                        tool = tool,
                        isSelected = selectedTool.id == tool.id,
                        onClick = { onSelectTool(tool) },
                    )
                }
            }

            // Brush Sizes + Undo + Clear Row (all >= 48dp touch height)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrushSizeOption.entries.forEach { brush ->
                        BrushSizeButton(
                            option = brush,
                            isSelected = selectedBrush == brush,
                            previewColor = if (selectedTool.isEraser) ForestMuted else Color(selectedTool.colorArgb),
                            onClick = { onSelectBrush(brush) },
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                ToolActionButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = stringResource(R.string.coloring_undo),
                    contentDescriptionText = stringResource(R.string.cd_coloring_undo),
                    enabled = canUndoOrClear,
                    accent = HoneyOrange,
                    testTagName = "coloring_undo_button",
                    onClick = onUndo,
                )
                ToolActionButton(
                    icon = Icons.Rounded.Refresh,
                    label = stringResource(R.string.coloring_clear),
                    contentDescriptionText = stringResource(R.string.cd_coloring_clear),
                    enabled = canUndoOrClear,
                    accent = Color(0xFFE53935),
                    testTagName = "coloring_clear_button",
                    onClick = onClear,
                )
            }
        }
    }
}

@Composable
private fun CrayonSwatchButton(
    tool: CrayonColorOption,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.12f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "swatch_scale_${tool.id}",
    )
    val cdText = if (tool.isEraser) {
        stringResource(R.string.cd_coloring_eraser)
    } else {
        stringResource(R.string.cd_coloring_swatch, tool.nameVi)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .semantics { contentDescription = cdText }
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("coloring_color_${tool.id}"),
    ) {
        Surface(
            color = if (tool.isEraser) PaperWarmWhite else Color(tool.colorArgb),
            shape = CircleShape,
            border = BorderStroke(
                width = if (isSelected) 3.5.dp else 1.8.dp,
                color = when {
                    isSelected -> ForestInk
                    tool.isEraser -> HoneyOrange
                    else -> Color.White
                },
            ),
            shadowElevation = if (isSelected) 6.dp else 2.dp,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (tool.isEraser) {
                    Icon(
                        imageVector = Icons.Rounded.CleaningServices,
                        contentDescription = null,
                        tint = HoneyOrange,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.85f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun BrushSizeButton(
    option: BrushSizeOption,
    isSelected: Boolean,
    previewColor: Color,
    onClick: () -> Unit,
) {
    val label = when (option) {
        BrushSizeOption.SMALL -> stringResource(R.string.coloring_brush_small)
        BrushSizeOption.MEDIUM -> stringResource(R.string.coloring_brush_medium)
        BrushSizeOption.LARGE -> stringResource(R.string.coloring_brush_large)
    }
    val cdText = stringResource(R.string.cd_coloring_brush_size, label)
    val dotSize = when (option) {
        BrushSizeOption.SMALL -> 8.dp
        BrushSizeOption.MEDIUM -> 14.dp
        BrushSizeOption.LARGE -> 21.dp
    }

    Surface(
        color = if (isSelected) SunYellow.copy(alpha = 0.38f) else SunnyCream,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isSelected) 2.2.dp else 1.2.dp,
            color = if (isSelected) HoneyOrange else SoftBorder,
        ),
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .semantics { contentDescription = cdText }
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("coloring_brush_${option.id}"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(previewColor),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontFamily = Baloo2FontFamily,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = ForestInk,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ToolActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDescriptionText: String,
    enabled: Boolean,
    accent: Color,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (enabled) accent.copy(alpha = 0.14f) else Color(0xFFF1EEE6),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.4.dp,
            color = if (enabled) accent.copy(alpha = 0.55f) else SoftBorder,
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .semantics { contentDescription = contentDescriptionText }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag(testTagName),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) accent else ForestMuted.copy(alpha = 0.45f),
                modifier = Modifier.size(19.dp),
            )
            Text(
                text = label,
                fontFamily = Baloo2FontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) ForestInk else ForestMuted.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DrawScope.drawSmoothStroke(
    stroke: StrokePath,
) {
    if (stroke.points.isEmpty()) return
    val w = size.width
    val h = size.height
    val widthPx = stroke.strokeWidthDp.dp.toPx()
    // Eraser paints solid Color.White with SrcAtop so erased pixels stay inside the white mask
    // and remain re-colorable with zero bleeding into the SunnyCream exterior.
    val strokeColor = if (stroke.isEraser) Color.White else Color(stroke.colorArgb)
    val blendMode = BlendMode.SrcAtop

    if (stroke.points.size == 1) {
        val pt = stroke.points.first()
        drawCircle(
            color = strokeColor,
            radius = widthPx * 0.5f,
            center = Offset(pt.xNorm * w, pt.yNorm * h),
            blendMode = blendMode,
        )
        return
    }

    val path = Path().apply {
        val first = stroke.points.first()
        moveTo(first.xNorm * w, first.yNorm * h)
        for (i in 1 until stroke.points.size) {
            val prev = stroke.points[i - 1]
            val curr = stroke.points[i]
            val midX = ((prev.xNorm + curr.xNorm) * 0.5f) * w
            val midY = ((prev.yNorm + curr.yNorm) * 0.5f) * h
            quadraticTo(prev.xNorm * w, prev.yNorm * h, midX, midY)
        }
        val last = stroke.points.last()
        lineTo(last.xNorm * w, last.yNorm * h)
    }

    drawPath(
        path = path,
        color = strokeColor,
        style = Stroke(
            width = widthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
        blendMode = blendMode,
    )
}

private fun DrawScope.drawCelebrationStars(progress: Float) {
    val starColors = listOf(
        SunYellow,
        HoneyOrange,
        Color(0xFFFF5C8D),
        Color(0xFF29B6F6),
        LeafGreen,
        Color(0xFF9C6ADE),
    )
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val maxRadius = minOf(size.width, size.height) * 0.48f
    val alpha = (1f - progress).coerceIn(0f, 1f)

    for (i in 0 until 18) {
        val angleRad = (i * (360.0 / 18.0) + progress * 40.0) * (PI / 180.0)
        val dist = maxRadius * (0.24f + progress * (0.58f + (i % 3) * 0.14f))
        val cx = center.x + (cos(angleRad) * dist).toFloat()
        val cy = center.y + (sin(angleRad) * dist).toFloat() - progress * 24f
        val starR = (10f + (i % 4) * 4f) * (1f - progress * 0.35f)
        val color = starColors[i % starColors.size].copy(alpha = alpha)

        val starPath = Path().apply {
            for (v in 0 until 10) {
                val r = if (v % 2 == 0) starR else starR * 0.44f
                val a = (v * 36.0 - 90.0) * (PI / 180.0)
                val x = cx + (cos(a) * r).toFloat()
                val y = cy + (sin(a) * r).toFloat()
                if (v == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(path = starPath, color = color)
    }
}

private fun loadColoringPngOrNull(
    context: Context,
    rawColoringAsset: String?,
): ImageBitmap? {
    val assetPath = CreatureJournalRepository.resolveColoringAssetPath(rawColoringAsset) ?: return null
    return runCatching {
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()
}
