package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.insect.InsectCanvasController
import com.example.model.safeCoerceIn
import com.example.model.tiger.TigerAnimState
import com.example.model.tiger.TigerAnimationEngine
import com.example.model.tiger.TigerSheetKind
import com.example.model.tiger.TigerTargetMode
import kotlin.math.roundToInt

/**
 * Dedicated Duolingo-style Tiger renderer backed by [TigerAnimationEngine]:
 * - 10-frame horizontal walk (`tiger_duolingo_walk_sheet`)
 * - 4-frame reversible rear-up / paw-lowering (`tiger_duolingo_rear_up_sheet`, forward 0..3 & reverse 3..0)
 * - 4-frame repeating tree-trunk scratching (`tiger_duolingo_scratch_sheet`)
 * - 6-frame repeating hunting/chase run (`tiger_duolingo_run_sheet`)
 *
 * Pre-decodes sheets once via [InsectDrawableCache] (zero per-frame allocations) and falls back
 * gracefully to [fallbackContent] if any drawable cannot be loaded.
 */
@Composable
fun TigerDuolingoSprite(
    targetMode: TigerTargetMode,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    showGroundShadow: Boolean = true,
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val walkSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, TigerAnimationEngine.walkSheetResId)
    }
    val rearUpSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, TigerAnimationEngine.rearUpSheetResId)
    }
    val scratchSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, TigerAnimationEngine.scratchSheetResId)
    }
    val runSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, TigerAnimationEngine.runSheetResId)
    }

    if (walkSheet == null || rearUpSheet == null || scratchSheet == null || runSheet == null) {
        fallbackContent()
        return
    }

    val effectiveTarget = if (animate) targetMode else TigerTargetMode.IDLE_STANDING
    val latestTarget by rememberUpdatedState(effectiveTarget)
    var playback by remember { mutableStateOf(TigerAnimationEngine.initialState(effectiveTarget)) }

    LaunchedEffect(animate) {
        if (!animate) {
            playback = TigerAnimationEngine.initialState(TigerTargetMode.IDLE_STANDING)
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).safeCoerceIn(0f, 0.08f)
                    playback = TigerAnimationEngine.step(
                        current = playback,
                        targetMode = latestTarget,
                        dtSec = dt,
                    )
                }
                lastNanos = nowNanos
            }
        }
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas

            val state = playback
            val activeBitmap = when (state.sheet) {
                TigerSheetKind.WALK -> walkSheet
                TigerSheetKind.REAR_UP -> rearUpSheet
                TigerSheetKind.SCRATCH -> scratchSheet
                TigerSheetKind.RUN -> runSheet
            }
            val src = InsectCanvasController.computeFrameSourceRect(
                frameIndex = state.frameIndex,
                sheetWidthPx = activeBitmap.width,
                sheetHeightPx = activeBitmap.height,
                columns = state.sheet.columns,
                rows = state.sheet.rows,
            )
            val dst = InsectCanvasController.computeCenteredDstRect(
                canvasWidthPx = size.width,
                canvasHeightPx = size.height,
                cellWidthPx = src.width,
                cellHeightPx = src.height,
                fillRatio = TigerAnimationEngine.CONTENT_FILL_RATIO,
            )

            // Anchor feet flush toward bottom-center for grounded meadow/trunk placement
            val bottomAnchorY = (size.height - dst.height).roundToInt().safeCoerceIn(0, size.height.roundToInt())
            val dstOffset = IntOffset(dst.x, bottomAnchorY)
            val dstSize = IntSize(dst.width, dst.height)

            if (showGroundShadow) {
                val isUpright = state.animState == TigerAnimState.SCRATCH_LOOP ||
                    state.animState == TigerAnimState.REARING_UP ||
                    state.animState == TigerAnimState.LOWERING_PAWS
                val shadowW = dst.width * if (isUpright) 0.54f else 0.76f
                val shadowH = (dst.height * 0.14f).safeCoerceIn(4f, 24f)
                val shadowCx = size.width * 0.50f
                val shadowTop = (size.height - shadowH * 0.92f).safeCoerceIn(0f, size.height)
                drawOval(
                    color = Color(0x361B3318),
                    topLeft = Offset(shadowCx - shadowW * 0.5f, shadowTop),
                    size = Size(shadowW, shadowH),
                )
            }

            drawImage(
                image = activeBitmap,
                srcOffset = IntOffset(src.x, src.y),
                srcSize = IntSize(src.width, src.height),
                dstOffset = dstOffset,
                dstSize = dstSize,
                filterQuality = FilterQuality.High,
            )

            // Playful subtle white claw-swipe sparks on the trunk side during active scratching frames (1 & 2)
            if (state.animState == TigerAnimState.SCRATCH_LOOP && (state.frameIndex == 1 || state.frameIndex == 2)) {
                val sparkX = dstOffset.x + dstSize.width * 0.91f
                val sparkY = dstOffset.y + dstSize.height * (if (state.frameIndex == 1) 0.42f else 0.50f)
                val strokeW = (size.minDimension * 0.022f).safeCoerceIn(1.8f, 4.5f)
                val swipeLen = size.minDimension * 0.12f
                for (i in -1..1) {
                    val ox = i * strokeW * 1.9f
                    val oy = i * strokeW * 0.8f
                    drawLine(
                        color = Color.White.copy(alpha = 0.82f),
                        start = Offset(sparkX + ox, sparkY - swipeLen * 0.5f + oy),
                        end = Offset(sparkX + ox - swipeLen * 0.18f, sparkY + swipeLen * 0.5f + oy),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
