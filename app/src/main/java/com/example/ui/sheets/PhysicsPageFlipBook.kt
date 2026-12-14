/*
 * Lucian UX/UI Prompt #469 · MIT License (c) 2026 Seokwoooo
 */
package com.example.ui.sheets

import android.animation.ValueAnimator
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.CreatureJournalEntry
import com.example.model.CreatureJournalRepository
import com.example.model.JournalPageContent
import com.example.model.JournalSpread
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.CardWhite
import com.example.ui.theme.ForestMuted
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.SoftBorder
import com.example.ui.theme.SunYellow
import com.example.ui.theme.SunYellowContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val BookCoverAccent = Color(0xFF3E8E41)
private val BookCoverCreamRim = Color(0xFFEBDDC3)
private val LockedSilhouetteTint = Color(0xFF28332C)
private val LockedPhotoSurface = Color(0xFFE7DFCB)
private val PageTurnEasing = CubicBezierEasing(0.32f, 0.0f, 0.16f, 1.0f)
private const val FULL_PAGE_TURN_DURATION_MS = 440

/**
 * Silky 60–120fps interactive 2-page 3D spiral-bound page-flip book.
 *
 * Zero-recomposition rendering architecture:
 * - Pre-records both forward (`+1`) and backward (`-1`) turning sheets into 4 reusable hardware
 *   `GraphicsLayer` textures ONLY when `currentSpread` settles (never during animation).
 * - Reads `flipProgressState` exclusively inside `graphicsLayer` and `Canvas` draw phases so
 *   zero composables recompose while dragging or animating a page turn.
 * - Pivots a single seamless GPU-accelerated 3D page cleanly around the center metallic spiral
 *   binding with dynamic lighting, subtle curl sheen, and soft underlay cast shadows.
 */
@Composable
fun PhysicsPageFlipBook(
    spreads: List<JournalSpread>,
    bookWidthDp: Dp,
    bookHeightDp: Dp,
    activeEntryId: String,
    masteredEntryIds: Set<String> = emptySet(),
    treePanoramaState: JournalTreePanoramaState = JournalTreePanoramaState(),
    onOpenParrotPractice: (CreatureJournalEntry) -> Unit,
    onOpenColoring: (CreatureJournalEntry) -> Unit = {},
    onPageTurn: (spreadIndex: Int) -> Unit,
    onSpreadChanged: (spreadIndex: Int) -> Unit = {},
    initialSpread: Int = 0,
    externalTurnCommand: Pair<Int, Int>? = null,
    modifier: Modifier = Modifier,
) {
    val safeSpreads = remember(spreads) {
        spreads.ifEmpty {
            listOf(
                JournalSpread(
                    spreadIndex = 0,
                    left = JournalPageContent.InsideCover,
                    right = JournalPageContent.FrontCover(creatureCount = 0),
                ),
            )
        }
    }

    val context = LocalContext.current
    val reducedMotion = remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        }.getOrDefault(1f)
        val animatorsDisabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            !ValueAnimator.areAnimatorsEnabled()
        } else {
            false
        }
        scale <= 0f || animatorsDisabled
    }

    val scope = rememberCoroutineScope()
    var currentSpreadIdx by remember {
        mutableIntStateOf(initialSpread.coerceIn(0, safeSpreads.lastIndex))
    }
    /** `+1` turning forward (right -> left), `-1` turning backward (left -> right), `0` idle. */
    var activeFlipDir by remember { mutableIntStateOf(0) }
    var flipAnimJob by remember { mutableStateOf<Job?>(null) }

    // Draw-phase-only progress (0f..1f): NEVER read directly inside composition body!
    val flipProgressState = remember { mutableFloatStateOf(0f) }
    val flipAnimatable = remember { Animatable(0f) }
    val lastDragVelocity = remember { mutableFloatStateOf(0f) }

    val latestOnPageTurn by rememberUpdatedState(onPageTurn)
    val latestOnSpreadChanged by rememberUpdatedState(onSpreadChanged)

    LaunchedEffect(safeSpreads.size) {
        val clamped = currentSpreadIdx.coerceIn(0, safeSpreads.lastIndex)
        if (clamped != currentSpreadIdx) {
            flipAnimJob?.cancel()
            flipAnimJob = null
            activeFlipDir = 0
            flipProgressState.floatValue = 0f
            currentSpreadIdx = clamped
        }
        latestOnSpreadChanged(currentSpreadIdx)
    }

    fun settleTurn(commit: Boolean) {
        val dir = activeFlipDir
        if (commit && dir != 0) {
            val nextIdx = (currentSpreadIdx + dir).coerceIn(0, safeSpreads.lastIndex)
            val changed = nextIdx != currentSpreadIdx
            currentSpreadIdx = nextIdx
            activeFlipDir = 0
            flipProgressState.floatValue = 0f
            if (changed) {
                latestOnSpreadChanged(nextIdx)
                latestOnPageTurn(nextIdx)
            }
        } else {
            activeFlipDir = 0
            flipProgressState.floatValue = 0f
        }
    }

    fun launchFlipAnimation(
        direction: Int,
        startProgress: Float,
        targetProgress: Float,
    ) {
        flipAnimJob?.cancel()
        activeFlipDir = direction
        val clampedStart = startProgress.coerceIn(0f, 1f)
        val clampedTarget = targetProgress.coerceIn(0f, 1f)
        flipProgressState.floatValue = clampedStart

        val distance = abs(clampedTarget - clampedStart)
        val durationMs = (distance * FULL_PAGE_TURN_DURATION_MS)
            .roundToInt()
            .coerceIn(140, FULL_PAGE_TURN_DURATION_MS)

        flipAnimJob = scope.launch {
            try {
                flipAnimatable.snapTo(clampedStart)
                flipAnimatable.animateTo(
                    targetValue = clampedTarget,
                    animationSpec = tween(
                        durationMillis = durationMs,
                        easing = PageTurnEasing,
                    ),
                ) {
                    flipProgressState.floatValue = value
                }
                settleTurn(commit = clampedTarget >= 0.5f)
            } catch (_: CancellationException) {
                // Interrupted cleanly by user drag or rapid tap
            }
        }
    }

    fun triggerTurn(requestedDir: Int) {
        if (requestedDir == 0) return
        val maxSpread = safeSpreads.lastIndex
        val dir = if (requestedDir > 0) 1 else -1

        if (reducedMotion) {
            val target = (currentSpreadIdx + dir).coerceIn(0, maxSpread)
            if (target != currentSpreadIdx) {
                flipAnimJob?.cancel()
                activeFlipDir = 0
                flipProgressState.floatValue = 0f
                currentSpreadIdx = target
                latestOnSpreadChanged(target)
                latestOnPageTurn(target)
            }
            return
        }

        // If already turning mid-flight, handle rapid consecutive taps gracefully without stalling
        if (activeFlipDir != 0) {
            if (activeFlipDir == dir) {
                flipAnimJob?.cancel()
                settleTurn(commit = true)
                val nextTarget = currentSpreadIdx + dir
                if (nextTarget in 0..maxSpread) {
                    launchFlipAnimation(direction = dir, startProgress = 0f, targetProgress = 1f)
                }
            } else {
                // Smoothly reverse the sheet back to rest
                launchFlipAnimation(
                    direction = activeFlipDir,
                    startProgress = flipProgressState.floatValue,
                    targetProgress = 0f,
                )
            }
            return
        }

        val targetSpread = currentSpreadIdx + dir
        if (targetSpread !in 0..maxSpread) return
        launchFlipAnimation(direction = dir, startProgress = 0f, targetProgress = 1f)
    }

    LaunchedEffect(externalTurnCommand) {
        val cmd = externalTurnCommand ?: return@LaunchedEffect
        if (cmd.first <= 0 || cmd.second == 0) return@LaunchedEffect
        triggerTurn(cmd.second)
    }

    val density = LocalDensity.current
    val pageWidthDp = bookWidthDp / 2f
    val bookWidthPx = with(density) { bookWidthDp.toPx() }
    val pageWidthPx = with(density) { pageWidthDp.toPx() }

    val curIdx = currentSpreadIdx.coerceIn(0, safeSpreads.lastIndex)
    val currentSpread = safeSpreads[curIdx]
    val nextSpread = safeSpreads.getOrNull(curIdx + 1)
    val prevSpread = safeSpreads.getOrNull(curIdx - 1)
    val isTurning = activeFlipDir != 0 && !reducedMotion

    // Exposed static underlay spread depends ONLY on discrete flip direction
    val underlayLeftContent: JournalPageContent
    val underlayRightContent: JournalPageContent
    val underlayRightHasNext: Boolean

    when {
        isTurning && activeFlipDir > 0 && nextSpread != null -> {
            underlayLeftContent = currentSpread.left
            underlayRightContent = nextSpread.right
            underlayRightHasNext = (curIdx + 1) < safeSpreads.lastIndex
        }
        isTurning && activeFlipDir < 0 && prevSpread != null -> {
            underlayLeftContent = prevSpread.left
            underlayRightContent = currentSpread.right
            underlayRightHasNext = curIdx < safeSpreads.lastIndex
        }
        else -> {
            underlayLeftContent = currentSpread.left
            underlayRightContent = currentSpread.right
            underlayRightHasNext = curIdx < safeSpreads.lastIndex
        }
    }

    // 4 reusable GPU GraphicsLayer caches (pre-warmed for BOTH forward & backward turns -> zero blank frame!)
    val nextFrontLayer = rememberGraphicsLayer()
    val nextBackLayer = rememberGraphicsLayer()
    val prevFrontLayer = rememberGraphicsLayer()
    val prevBackLayer = rememberGraphicsLayer()

    Box(
        modifier = modifier
            .size(width = bookWidthDp, height = bookHeightDp)
            .pointerInput(safeSpreads.size, bookWidthPx, reducedMotion) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        lastDragVelocity.floatValue = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        if (reducedMotion) return@detectHorizontalDragGestures
                        if (activeFlipDir == 0) {
                            val dir = when {
                                dragAmount < -0.5f && currentSpreadIdx < safeSpreads.lastIndex -> 1
                                dragAmount > 0.5f && currentSpreadIdx > 0 -> -1
                                else -> 0
                            }
                            if (dir == 0) return@detectHorizontalDragGestures
                            flipAnimJob?.cancel()
                            activeFlipDir = dir
                            flipProgressState.floatValue = 0f
                        } else {
                            flipAnimJob?.cancel()
                        }
                        val span = pageWidthPx.coerceAtLeast(120f)
                        val normalizedDelta = (-dragAmount * activeFlipDir) / span
                        lastDragVelocity.floatValue = normalizedDelta * 30f
                        flipProgressState.floatValue =
                            (flipProgressState.floatValue + normalizedDelta).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        if (activeFlipDir == 0) return@detectHorizontalDragGestures
                        val p = flipProgressState.floatValue
                        val v = lastDragVelocity.floatValue
                        val shouldCommit = p > 0.30f || (v > 0.35f && p > 0.08f)
                        if (reducedMotion) {
                            settleTurn(commit = shouldCommit)
                        } else {
                            launchFlipAnimation(
                                direction = activeFlipDir,
                                startProgress = p,
                                targetProgress = if (shouldCommit) 1f else 0f,
                            )
                        }
                    },
                    onDragCancel = {
                        if (activeFlipDir == 0) return@detectHorizontalDragGestures
                        val p = flipProgressState.floatValue
                        launchFlipAnimation(
                            direction = activeFlipDir,
                            startProgress = p,
                            targetProgress = if (p > 0.5f) 1f else 0f,
                        )
                    },
                )
            }
            .pointerInput(safeSpreads.size, bookWidthPx, reducedMotion) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val up = waitForUpOrCancellation()
                    if (
                        up != null &&
                        !up.isConsumed &&
                        (up.position - down.position).getDistance() <= slop
                    ) {
                        up.consume()
                        val tappedRight = up.position.x >= (bookWidthPx * 0.5f)
                        triggerTurn(if (tappedRight) 1 else -1)
                    }
                }
            }
            .testTag("journal_flip_book"),
    ) {
        // Off-screen bidirectional GPU cache warmers — keyed strictly on curIdx, activeEntryId &
        // masteredEntryIds so they NEVER re-record during the 60–120fps flip!
        key(curIdx, activeEntryId, masteredEntryIds, treePanoramaState, bookWidthDp, bookHeightDp) {
            if (nextSpread != null) {
                OffscreenPageLayerRecorder(
                    targetLayer = nextFrontLayer,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = bookHeightDp,
                ) {
                    BookPageSurface(
                        content = currentSpread.right,
                        isLeftPage = false,
                        showCornerCurl = true,
                        pageWidthDp = pageWidthDp,
                        pageHeightDp = bookHeightDp,
                        activeEntryId = activeEntryId,
                        masteredEntryIds = masteredEntryIds,
                        treePanoramaState = treePanoramaState,
                        interactive = false,
                        onOpenParrotPractice = {},
                    )
                }
                OffscreenPageLayerRecorder(
                    targetLayer = nextBackLayer,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = bookHeightDp,
                ) {
                    BookPageSurface(
                        content = nextSpread.left,
                        isLeftPage = true,
                        showCornerCurl = false,
                        pageWidthDp = pageWidthDp,
                        pageHeightDp = bookHeightDp,
                        activeEntryId = activeEntryId,
                        masteredEntryIds = masteredEntryIds,
                        treePanoramaState = treePanoramaState,
                        interactive = false,
                        onOpenParrotPractice = {},
                    )
                }
            }
            if (prevSpread != null) {
                OffscreenPageLayerRecorder(
                    targetLayer = prevFrontLayer,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = bookHeightDp,
                ) {
                    BookPageSurface(
                        content = currentSpread.left,
                        isLeftPage = true,
                        showCornerCurl = false,
                        pageWidthDp = pageWidthDp,
                        pageHeightDp = bookHeightDp,
                        activeEntryId = activeEntryId,
                        masteredEntryIds = masteredEntryIds,
                        treePanoramaState = treePanoramaState,
                        interactive = false,
                        onOpenParrotPractice = {},
                    )
                }
                OffscreenPageLayerRecorder(
                    targetLayer = prevBackLayer,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = bookHeightDp,
                ) {
                    BookPageSurface(
                        content = prevSpread.right,
                        isLeftPage = false,
                        showCornerCurl = true,
                        pageWidthDp = pageWidthDp,
                        pageHeightDp = bookHeightDp,
                        activeEntryId = activeEntryId,
                        masteredEntryIds = masteredEntryIds,
                        treePanoramaState = treePanoramaState,
                        interactive = false,
                        onOpenParrotPractice = {},
                    )
                }
            }
        }

        // Layer 1: Static Base 2-Page Spread (never recomposes mid-turn!)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(6.dp)),
        ) {
            Box(
                modifier = Modifier
                    .width(pageWidthDp)
                    .fillMaxHeight()
                    .testTag("journal_left_page"),
            ) {
                BookPageSurface(
                    content = underlayLeftContent,
                    isLeftPage = true,
                    showCornerCurl = false,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = bookHeightDp,
                    activeEntryId = activeEntryId,
                    masteredEntryIds = masteredEntryIds,
                    treePanoramaState = treePanoramaState,
                    interactive = true,
                    onOpenParrotPractice = onOpenParrotPractice,
                    onOpenColoring = onOpenColoring,
                )
            }

            Box(
                modifier = Modifier
                    .width(pageWidthDp)
                    .fillMaxHeight()
                    .testTag("journal_right_page"),
            ) {
                BookPageSurface(
                    content = underlayRightContent,
                    isLeftPage = false,
                    showCornerCurl = underlayRightHasNext,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = bookHeightDp,
                    activeEntryId = activeEntryId,
                    masteredEntryIds = masteredEntryIds,
                    treePanoramaState = treePanoramaState,
                    interactive = true,
                    onOpenParrotPractice = onOpenParrotPractice,
                    onOpenColoring = onOpenColoring,
                )
            }
        }

        // Layer 2: Dynamic Cast Shadow on Underlay Pages (draw-phase ONLY -> zero recomposition!)
        if (isTurning) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(6.dp))
                    .zIndex(8f),
            ) {
                val p = flipProgressState.floatValue.coerceIn(0f, 1f)
                val lift = sin(PI * p.toDouble()).toFloat()
                val halfW = size.width * 0.5f

                val leftAlpha = if (activeFlipDir > 0) (0.24f * lift * p) else (0.24f * lift * (1f - p))
                val rightAlpha = if (activeFlipDir > 0) (0.24f * lift * (1f - p)) else (0.24f * lift * p)

                if (leftAlpha > 0.002f) {
                    val shadowSpan = halfW * (0.45f + 0.45f * lift)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color(0xFF2B1C0E).copy(alpha = leftAlpha)),
                            startX = halfW - shadowSpan,
                            endX = halfW,
                        ),
                        topLeft = Offset(halfW - shadowSpan, 0f),
                        size = Size(shadowSpan, size.height),
                    )
                }
                if (rightAlpha > 0.002f) {
                    val shadowSpan = halfW * (0.45f + 0.45f * lift)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF2B1C0E).copy(alpha = rightAlpha), Color.Transparent),
                            startX = halfW,
                            endX = halfW + shadowSpan,
                        ),
                        topLeft = Offset(halfW, 0f),
                        size = Size(shadowSpan, size.height),
                    )
                }
            }
        }

        // Layer 3: Single Seamless GPU-Accelerated 3D Turning Page (draw/graphicsLayer phase ONLY!)
        if (isTurning) {
            val frontLayer = if (activeFlipDir > 0) nextFrontLayer else prevFrontLayer
            val backLayer = if (activeFlipDir > 0) nextBackLayer else prevBackLayer
            val pivotOrigin = if (activeFlipDir > 0) TransformOrigin(0f, 0.5f) else TransformOrigin(1f, 0.5f)
            val startOffsetDp = if (activeFlipDir > 0) pageWidthDp else 0.dp

            Canvas(
                modifier = Modifier
                    .offset(x = startOffsetDp, y = 0.dp)
                    .size(width = pageWidthDp, height = bookHeightDp)
                    .zIndex(12f)
                    .graphicsLayer {
                        val p = flipProgressState.floatValue.coerceIn(0f, 1f)
                        val lift = sin(PI * p.toDouble()).toFloat()
                        rotationY = if (activeFlipDir > 0) -180f * p else 180f * p
                        cameraDistance = 15f * this.density
                        transformOrigin = pivotOrigin
                        scaleY = 1f + lift * 0.016f
                    },
            ) {
                val p = flipProgressState.floatValue.coerceIn(0f, 1f)
                val angleDeg = if (activeFlipDir > 0) -180f * p else 180f * p
                val cosA = cos(Math.toRadians(angleDeg.toDouble())).toFloat()
                val showBackFace = cosA < 0f
                val lift = sin(PI * p.toDouble()).toFloat()

                if (showBackFace) {
                    scale(scaleX = -1f, scaleY = 1f, pivot = Offset(size.width * 0.5f, size.height * 0.5f)) {
                        drawLayer(backLayer)
                    }
                } else {
                    drawLayer(frontLayer)
                }

                // Dynamic soft lighting & subtle curl sheen following the 3D angle
                val shadeAlpha = ((1f - abs(cosA)) * 0.22f).coerceIn(0f, 0.26f)
                if (shadeAlpha > 0.002f) {
                    val shadowColors = if (activeFlipDir > 0) {
                        listOf(
                            Color(0xFF2B1C0E).copy(alpha = shadeAlpha * 0.55f),
                            Color(0xFF2B1C0E).copy(alpha = shadeAlpha),
                        )
                    } else {
                        listOf(
                            Color(0xFF2B1C0E).copy(alpha = shadeAlpha),
                            Color(0xFF2B1C0E).copy(alpha = shadeAlpha * 0.55f),
                        )
                    }
                    drawRect(brush = Brush.horizontalGradient(colors = shadowColors))
                }

                // Subtle sunlit highlight band near the curved spine arc while turning
                if (lift > 0.05f) {
                    val sheenCenter = if (activeFlipDir > 0) {
                        size.width * (0.28f + 0.35f * (1f - abs(cosA)))
                    } else {
                        size.width * (0.72f - 0.35f * (1f - abs(cosA)))
                    }
                    val sheenHalfW = size.width * 0.28f
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFFFDF5).copy(alpha = 0.14f * lift),
                                Color.Transparent,
                            ),
                            startX = sheenCenter - sheenHalfW,
                            endX = sheenCenter + sheenHalfW,
                        ),
                    )
                }
            }
        }

        // Layer 4: Center 11-ring metallic twin-wire spiral binding crowning the page pivot
        JournalSpiralBindingCanvas(
            ringCount = if (bookHeightDp < 245.dp) 9 else 11,
            modifier = Modifier
                .align(Alignment.Center)
                .width(if (bookHeightDp < 245.dp) 32.dp else 42.dp)
                .fillMaxHeight()
                .zIndex(20f),
        )
    }
}

@Composable
private fun OffscreenPageLayerRecorder(
    targetLayer: GraphicsLayer,
    pageWidthDp: Dp,
    pageHeightDp: Dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = pageWidthDp, height = pageHeightDp)
            .clearAndSetSemantics { }
            .drawWithContent {
                targetLayer.record {
                    this@drawWithContent.drawContent()
                }
            },
    ) {
        content()
    }
}

@Composable
private fun BookPageSurface(
    content: JournalPageContent,
    isLeftPage: Boolean,
    showCornerCurl: Boolean,
    pageWidthDp: Dp,
    pageHeightDp: Dp,
    activeEntryId: String,
    masteredEntryIds: Set<String> = emptySet(),
    treePanoramaState: JournalTreePanoramaState = JournalTreePanoramaState(),
    interactive: Boolean = true,
    onOpenParrotPractice: (CreatureJournalEntry) -> Unit,
    onOpenColoring: (CreatureJournalEntry) -> Unit = {},
) {
    val pageShape = if (isLeftPage) {
        RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 1.dp, bottomEnd = 1.dp)
    } else {
        RoundedCornerShape(topStart = 1.dp, bottomStart = 1.dp, topEnd = 6.dp, bottomEnd = 6.dp)
    }

    Surface(
        color = JournalParchmentCenter,
        shape = pageShape,
        border = BorderStroke(0.9.dp, Color(0xFFBFA97E)),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Warm aged parchment surface + botanical corner filigree + optional bottom-right curl
            JournalParchmentPageBackgroundCanvas(
                isLeftPage = isLeftPage,
                showCornerCurl = showCornerCurl,
                modifier = Modifier.fillMaxSize(),
            )

            when (content) {
                JournalPageContent.InsideCover -> InsideCoverPageContent(
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = pageHeightDp,
                )
                is JournalPageContent.FrontCover -> FrontCoverPageContent(
                    creatureCount = content.creatureCount,
                    treePanoramaState = treePanoramaState,
                    interactive = interactive,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = pageHeightDp,
                )
                is JournalPageContent.Creature -> CreatureDetailPageContent(
                    entry = content.entry,
                    pageNumber = content.pageNumber,
                    isLeftPage = isLeftPage,
                    isActive = content.entry.id == activeEntryId,
                    isMastered = content.entry.id in masteredEntryIds,
                    interactive = interactive,
                    pageWidthDp = pageWidthDp,
                    pageHeightDp = pageHeightDp,
                    onOpenParrotPractice = { onOpenParrotPractice(content.entry) },
                    onOpenColoring = { onOpenColoring(content.entry) },
                )
                is JournalPageContent.WaitingDiscovery -> WaitingDiscoveryPageContent(
                    pageNumber = content.pageNumber,
                    isLeftPage = isLeftPage,
                    interactive = interactive,
                    pageHeightDp = pageHeightDp,
                )
            }
        }
    }
}

@Composable
private fun InsideCoverPageContent(
    pageWidthDp: Dp,
    pageHeightDp: Dp,
) {
    val compact = pageHeightDp < 250.dp || pageWidthDp < 190.dp
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = if (compact) 14.dp else 20.dp,
                end = if (compact) 20.dp else 28.dp,
                top = if (compact) 12.dp else 18.dp,
                bottom = if (compact) 12.dp else 18.dp,
            ),
    ) {
        JournalNatureCrestBadge(
            modifier = Modifier.size(if (compact) 46.dp else 60.dp),
        )
        Spacer(modifier = Modifier.height(if (compact) 6.dp else 10.dp))
        Text(
            text = stringResource(R.string.journal_inside_cover_title),
            fontFamily = Baloo2FontFamily,
            fontSize = if (compact) 14.sp else 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = JournalInkDark,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(if (compact) 5.dp else 8.dp))
        Text(
            text = stringResource(R.string.journal_inside_cover_body),
            style = MaterialTheme.typography.bodySmall,
            fontSize = if (compact) 10.5.sp else 12.5.sp,
            lineHeight = if (compact) 14.sp else 17.5.sp,
            color = JournalInkSepia,
            textAlign = TextAlign.Center,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FrontCoverPageContent(
    creatureCount: Int,
    treePanoramaState: JournalTreePanoramaState,
    interactive: Boolean,
    pageWidthDp: Dp,
    pageHeightDp: Dp,
) {
    val compact = pageHeightDp < 250.dp || pageWidthDp < 190.dp
    val stageSubtitle = if (treePanoramaState.isTreeDead) {
        stringResource(R.string.journal_tree_panorama_dead_stage, treePanoramaState.treeLevel)
    } else {
        stringResource(
            R.string.journal_tree_panorama_level_stage,
            treePanoramaState.treeLevel,
            treePanoramaState.treeStage.titleVi,
        )
    }
    val panoramaCd = stringResource(R.string.cd_journal_tree_panorama, treePanoramaState.treeLevel)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = if (compact) 20.dp else 28.dp,
                end = if (compact) 12.dp else 16.dp,
                top = if (compact) 10.dp else 14.dp,
                bottom = if (compact) 10.dp else 14.dp,
            )
            .then(if (interactive) Modifier.testTag("journal_tree_panorama_page") else Modifier),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            // Full panoramic framed postcard of the Knowledge Tree at its current stage/level
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Surface(
                    color = CardWhite,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.2.dp, Color(0xFFD5C4A1)),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (compact) 5.dp else 7.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .semantics { contentDescription = panoramaCd },
                    ) {
                        JournalKnowledgeTreePanorama(
                            treeState = treePanoramaState,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                JournalWashiTapeStrip(
                    color = Color(0xFF74C69D),
                    rotationDeg = -34f,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = if (compact) (-8).dp else (-10).dp,
                            y = if (compact) 2.dp else 4.dp,
                        )
                        .size(
                            width = if (compact) 34.dp else 44.dp,
                            height = if (compact) 10.dp else 13.dp,
                        ),
                )
            }

            Spacer(modifier = Modifier.height(if (compact) 5.dp else 8.dp))

            Text(
                text = stringResource(R.string.journal_tree_panorama_title),
                fontFamily = Baloo2FontFamily,
                fontSize = if (compact) 14.sp else 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = JournalInkDark,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                color = SunYellowContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color(0xFFD9B262)),
            ) {
                Text(
                    text = stageSubtitle,
                    fontFamily = Baloo2FontFamily,
                    fontSize = if (compact) 9.sp else 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = JournalInkDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }

            if (!compact) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = stringResource(R.string.journal_front_cover_subtitle, creatureCount),
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp,
                    color = JournalInkSepia,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CreatureDetailPageContent(
    entry: CreatureJournalEntry,
    pageNumber: Int,
    isLeftPage: Boolean,
    isActive: Boolean,
    isMastered: Boolean = false,
    interactive: Boolean = true,
    pageWidthDp: Dp,
    pageHeightDp: Dp,
    onOpenParrotPractice: () -> Unit,
    onOpenColoring: () -> Unit = {},
) {
    val isUnlocked = entry.unlocked
    val compact = pageHeightDp < 255.dp || pageWidthDp < 195.dp
    val tapeColor = remember(entry.tapeColor) {
        Color(CreatureJournalRepository.parseHexColorArgb(entry.tapeColor))
    }
    val latestOnOpenColoring by rememberUpdatedState(onOpenColoring)
    val latestOnOpenParrotPractice by rememberUpdatedState(onOpenParrotPractice)

    // Reserve clean clearance beside the center metallic spiral rings so nothing overlaps them
    val outerPad = if (compact) 10.dp else 16.dp
    val spinePad = if (compact) 20.dp else 28.dp
    val startPad = if (isLeftPage) outerPad else spinePad
    val endPad = if (isLeftPage) spinePad else outerPad

    // Minimalist 2-element layout gives generous breathing room to the Scrapbook Polaroid + Name
    val polaroidFrameWidth = (minOf(pageWidthDp - startPad - endPad - 12.dp, pageHeightDp * 0.54f))
        .coerceIn(86.dp, 174.dp)
    val polaroidPhotoSize = (polaroidFrameWidth - (if (compact) 10.dp else 14.dp)).coerceAtLeast(66.dp)
    val spriteSize = (polaroidPhotoSize * 0.82f).coerceAtLeast(52.dp)
    val polaroidTiltDeg = remember(entry.rotateDeg, isLeftPage) {
        if (isLeftPage) {
            (-3.0f + entry.rotateDeg * 0.35f).coerceIn(-4.6f, -1.4f)
        } else {
            (2.4f + entry.rotateDeg * 0.35f).coerceIn(1.2f, 4.4f)
        }
    }

    val displayTitle = if (isUnlocked) entry.name else stringResource(R.string.journal_locked_name)
    val nameContentDescription = if (isUnlocked) {
        stringResource(R.string.cd_journal_tap_to_parrot, entry.name)
    } else {
        stringResource(R.string.cd_journal_locked_creature)
    }
    val highlightActive = isUnlocked && isActive

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = startPad,
                end = endPad,
                top = if (compact) 10.dp else 14.dp,
                bottom = if (compact) 6.dp else 10.dp,
            )
            .then(if (interactive) Modifier.testTag("journal_page_${entry.id}") else Modifier),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (compact) 16.dp else 22.dp),
        ) {
            // (a) Tilted Square Scrapbook Polaroid Frame with Diagonal Translucent Washi Tape
            // Pure tap on unlocked photo -> Coloring Mode (zero conflict with horizontal 3D flip drag)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(polaroidFrameWidth + 16.dp)
                    .padding(vertical = if (compact) 2.dp else 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer { rotationZ = polaroidTiltDeg },
                ) {
                    Surface(
                        color = CardWhite,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(
                            width = if (highlightActive) 1.6.dp else 1.dp,
                            color = if (highlightActive) HoneyOrange else Color(0xFFDED2B7),
                        ),
                        shadowElevation = if (highlightActive) 6.dp else 4.dp,
                        modifier = Modifier
                            .width(polaroidFrameWidth)
                            .then(
                                if (isUnlocked && interactive) {
                                    Modifier
                                        .pointerInput(entry.id, true) {
                                            val slop = viewConfiguration.touchSlop
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                var movedOrConsumed = false
                                                var upChange: PointerInputChange? = null
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                        ?: break
                                                    if (change.isConsumed) {
                                                        movedOrConsumed = true
                                                        break
                                                    }
                                                    if ((change.position - down.position).getDistance() > slop) {
                                                        movedOrConsumed = true
                                                        break
                                                    }
                                                    if (!change.pressed) {
                                                        upChange = change
                                                        break
                                                    }
                                                }
                                                if (!movedOrConsumed && upChange != null && !upChange.isConsumed) {
                                                    upChange.consume()
                                                    latestOnOpenColoring()
                                                }
                                            }
                                        }
                                        .testTag("journal_photo_${entry.id}")
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(
                                    start = if (compact) 5.dp else 7.dp,
                                    end = if (compact) 5.dp else 7.dp,
                                    top = if (compact) 5.dp else 7.dp,
                                    bottom = if (compact) 11.dp else 16.dp, // Classic Polaroid chin
                                )
                                .size(polaroidPhotoSize)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isUnlocked) tapeColor.copy(alpha = 0.28f) else LockedPhotoSurface,
                                ),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(spriteSize)
                                    .align(Alignment.Center)
                                    .then(
                                        if (!isUnlocked) {
                                            Modifier
                                                .graphicsLayer {
                                                    compositingStrategy = CompositingStrategy.Offscreen
                                                    alpha = 0.78f
                                                }
                                                .drawWithContent {
                                                    drawContent()
                                                    drawRect(
                                                        color = LockedSilhouetteTint,
                                                        blendMode = BlendMode.SrcIn,
                                                    )
                                                }
                                                .then(
                                                    if (interactive) {
                                                        Modifier.testTag("journal_locked_silhouette_${entry.id}")
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                CreatureJournalIllustration(
                                    imageKey = entry.image,
                                    contentDescription = if (isUnlocked) {
                                        stringResource(R.string.cd_journal_tap_to_color, entry.name)
                                    } else {
                                        stringResource(R.string.cd_journal_locked_creature)
                                    },
                                    animate = isUnlocked && interactive,
                                    useAnimatedSpritesheet = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }

                            if (!isUnlocked) {
                                Surface(
                                    color = CardWhite.copy(alpha = 0.88f),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, SoftBorder),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(if (compact) 20.dp else 24.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = stringResource(R.string.cd_journal_locked_creature),
                                            tint = ForestMuted,
                                            modifier = Modifier.size(if (compact) 11.dp else 13.dp),
                                        )
                                    }
                                }
                            } else if (isMastered) {
                                // Gleaming Golden Music Note Badge for Parrot spoken-mastered creatures
                                Surface(
                                    color = SunYellow,
                                    shape = CircleShape,
                                    border = BorderStroke(1.8.dp, Color(0xFFD97706)),
                                    shadowElevation = 4.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(if (compact) 22.dp else 28.dp)
                                        .then(
                                            if (interactive) {
                                                Modifier.testTag("journal_gold_note_${entry.id}")
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = stringResource(R.string.cd_journal_gold_music_note),
                                            tint = Color(0xFF78350F),
                                            modifier = Modifier.size(if (compact) 14.dp else 17.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Diagonal translucent Washi Tape across Top-Left Polaroid corner
                    val tapeTint = if (isUnlocked) tapeColor else Color(0xFFB7AA92)
                    val tapeW = if (compact) 38.dp else 50.dp
                    val tapeH = if (compact) 11.dp else 15.dp
                    JournalWashiTapeStrip(
                        color = tapeTint,
                        rotationDeg = -37f,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(
                                x = if (compact) (-10).dp else (-14).dp,
                                y = if (compact) 2.dp else 4.dp,
                            )
                            .size(width = tapeW, height = tapeH),
                    )

                    // Second matching diagonal Washi Tape on Bottom-Right of left-page Polaroids
                    if (isLeftPage) {
                        JournalWashiTapeStrip(
                            color = tapeTint,
                            rotationDeg = -41f,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(
                                    x = if (compact) 10.dp else 13.dp,
                                    y = if (compact) (-4).dp else (-6).dp,
                                )
                                .size(width = tapeW * 0.92f, height = tapeH),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (compact) 8.dp else 14.dp))

            // (b) Bold Rounded Kid-Friendly Creature Name ("Ếch xanh", "Bọ rùa", or "???" when locked)
            // Pure tap on unlocked name (>= 48dp touch target) -> Parrot Mimic / Read-After-Parrot Mode
            Surface(
                color = if (isUnlocked) CardWhite.copy(alpha = 0.72f) else Color.Transparent,
                shape = RoundedCornerShape(18.dp),
                border = if (isUnlocked) {
                    BorderStroke(
                        width = if (highlightActive) 1.5.dp else 1.dp,
                        color = if (highlightActive) HoneyOrange.copy(alpha = 0.78f) else tapeColor.copy(alpha = 0.55f),
                    )
                } else {
                    null
                },
                shadowElevation = if (isUnlocked) 2.dp else 0.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(min = 48.dp)
                    .then(
                        if (isUnlocked && interactive) {
                            Modifier
                                .semantics {
                                    contentDescription = nameContentDescription
                                }
                                .pointerInput(entry.id, true) {
                                    val slop = viewConfiguration.touchSlop
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var movedOrConsumed = false
                                        var upChange: PointerInputChange? = null
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: break
                                            if (change.isConsumed) {
                                                movedOrConsumed = true
                                                break
                                            }
                                            if ((change.position - down.position).getDistance() > slop) {
                                                movedOrConsumed = true
                                                break
                                            }
                                            if (!change.pressed) {
                                                upChange = change
                                                break
                                            }
                                        }
                                        if (!movedOrConsumed && upChange != null && !upChange.isConsumed) {
                                            upChange.consume()
                                            latestOnOpenParrotPractice()
                                        }
                                    }
                                }
                                .testTag("journal_name_${entry.id}")
                        } else {
                            Modifier
                        },
                    ),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(
                        horizontal = if (compact) 8.dp else 12.dp,
                        vertical = if (compact) 4.dp else 6.dp,
                    ),
                ) {
                    Text(
                        text = displayTitle,
                        fontFamily = Baloo2FontFamily,
                        fontSize = if (compact) 17.5.sp else 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isUnlocked) JournalInkDark else ForestMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        lineHeight = if (compact) 21.sp else 27.sp,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Bottom-Left Golden Nature Shield Crest on left pages
        if (isLeftPage) {
            JournalNatureCrestBadge(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-2).dp, y = 2.dp)
                    .size(if (compact) 24.dp else 30.dp),
            )
        }

        // Bottom-Center Page Number
        Text(
            text = pageNumber.toString(),
            fontFamily = Baloo2FontFamily,
            fontSize = if (compact) 11.sp else 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = JournalPageNumberInk,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (interactive) Modifier.testTag("journal_page_number_$pageNumber") else Modifier),
        )
    }
}

/**
 * Lightly decorated blank parchment page shown on the trailing right page whenever the total
 * creature count is odd, ensuring even-paired spreads without index errors.
 */
@Composable
private fun WaitingDiscoveryPageContent(
    pageNumber: Int,
    isLeftPage: Boolean,
    interactive: Boolean = true,
    pageHeightDp: Dp,
) {
    val compact = pageHeightDp < 250.dp
    val startPad = if (isLeftPage) (if (compact) 12.dp else 18.dp) else (if (compact) 20.dp else 28.dp)
    val endPad = if (isLeftPage) (if (compact) 20.dp else 28.dp) else (if (compact) 12.dp else 18.dp)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = startPad,
                end = endPad,
                top = if (compact) 12.dp else 16.dp,
                bottom = if (compact) 8.dp else 12.dp,
            ),
    ) {
        // Gentle botanical dashed frame + small watermark crest on blank parchment
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (compact) 18.dp else 24.dp),
        ) {
            val inset = 8.dp.toPx()
            drawRoundRect(
                color = Color(0xFFBFA97E).copy(alpha = 0.45f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(
                    width = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 9f), 0f),
                ),
            )
        }

        JournalNatureCrestBadge(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = if (compact) (-8).dp else (-10).dp)
                .size(if (compact) 44.dp else 56.dp)
                .graphicsLayer { alpha = 0.42f },
        )

        Text(
            text = pageNumber.toString(),
            fontFamily = Baloo2FontFamily,
            fontSize = if (compact) 11.sp else 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = JournalPageNumberInk,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(if (interactive) Modifier.testTag("journal_page_number_$pageNumber") else Modifier),
        )
    }
}
