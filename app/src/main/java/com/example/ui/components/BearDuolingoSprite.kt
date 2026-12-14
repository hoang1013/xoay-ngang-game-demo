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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.bear.BearAnimState
import com.example.model.bear.BearAnimationEngine
import com.example.model.bear.BearSheetKind
import com.example.model.bear.BearTargetMode
import com.example.model.insect.InsectCanvasController
import com.example.model.safeCoerceIn
import kotlin.math.roundToInt

/**
 * Dedicated Duolingo-style chubby brown bear renderer backed by [BearAnimationEngine]:
 * - 8-frame horizontal all-fours walk (`bear_duolingo_walk_sheet`)
 * - 6-frame stand-up / reversible sit-down bracing front paws on the tree (`bear_duolingo_stand_up_sheet`)
 * - 4-frame tree-pushing shake loop (`bear_duolingo_shake_sheet`)
 *
 * Pre-decodes sheets once via [InsectDrawableCache] and falls back seamlessly to [fallbackContent].
 */
@Composable
fun BearDuolingoSprite(
    targetMode: BearTargetMode,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    showGroundShadow: Boolean = true,
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val walkSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, BearAnimationEngine.walkSheetResId)
    }
    val standUpSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, BearAnimationEngine.standUpSheetResId)
    }
    val shakeSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, BearAnimationEngine.shakeSheetResId)
    }

    if (walkSheet == null || standUpSheet == null || shakeSheet == null) {
        fallbackContent()
        return
    }

    val effectiveTarget = if (animate) targetMode else BearTargetMode.IDLE_STANDING
    val latestTarget by rememberUpdatedState(effectiveTarget)
    var playback by remember { mutableStateOf(BearAnimationEngine.initialState(effectiveTarget)) }

    LaunchedEffect(animate) {
        if (!animate) {
            playback = BearAnimationEngine.initialState(BearTargetMode.IDLE_STANDING)
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).safeCoerceIn(0f, 0.08f)
                    playback = BearAnimationEngine.step(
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
                BearSheetKind.WALK -> walkSheet
                BearSheetKind.STAND_UP -> standUpSheet
                BearSheetKind.SHAKE_TREE -> shakeSheet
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
                fillRatio = BearAnimationEngine.CONTENT_FILL_RATIO,
            )

            // Anchor feet flush on ground baseline
            val bottomAnchorY = (size.height - dst.height).roundToInt().safeCoerceIn(0, size.height.roundToInt())
            val dstOffset = IntOffset(dst.x, bottomAnchorY)
            val dstSize = IntSize(dst.width, dst.height)

            if (showGroundShadow) {
                val isUpright = state.animState == BearAnimState.SHAKE_LOOP ||
                    state.animState == BearAnimState.STANDING_UP ||
                    state.animState == BearAnimState.SITTING_DOWN
                val shadowW = dst.width * if (isUpright) 0.58f else 0.78f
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
        }
    }
}
