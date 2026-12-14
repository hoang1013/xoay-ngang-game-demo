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
import com.example.model.beaver.BeaverAnimState
import com.example.model.beaver.BeaverAnimationEngine
import com.example.model.beaver.BeaverSheetKind
import com.example.model.beaver.BeaverTargetMode
import com.example.model.insect.InsectCanvasController
import com.example.model.safeCoerceIn
import kotlin.math.roundToInt

/**
 * Dedicated Duolingo-style chubby beaver renderer backed by [BeaverAnimationEngine]:
 * - 6-frame horizontal walk (`beaver_duolingo_walk_sheet`)
 * - 4-frame energetic tree-gnawing loop (`beaver_duolingo_gnaw_sheet`) with subtle flying woodchips
 *
 * Pre-decodes sheets once via [InsectDrawableCache] and falls back seamlessly to [fallbackContent].
 */
@Composable
fun BeaverDuolingoSprite(
    targetMode: BeaverTargetMode,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    showGroundShadow: Boolean = true,
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val walkSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, BeaverAnimationEngine.walkSheetResId)
    }
    val gnawSheet = remember(context) {
        InsectDrawableCache.loadBitmap(context.resources, BeaverAnimationEngine.gnawSheetResId)
    }

    if (walkSheet == null || gnawSheet == null) {
        fallbackContent()
        return
    }

    val effectiveTarget = if (animate) targetMode else BeaverTargetMode.IDLE_STANDING
    val latestTarget by rememberUpdatedState(effectiveTarget)
    var playback by remember { mutableStateOf(BeaverAnimationEngine.initialState(effectiveTarget)) }

    LaunchedEffect(animate) {
        if (!animate) {
            playback = BeaverAnimationEngine.initialState(BeaverTargetMode.IDLE_STANDING)
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dt = ((nowNanos - lastNanos) / 1_000_000_000f).safeCoerceIn(0f, 0.08f)
                    playback = BeaverAnimationEngine.step(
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
                BeaverSheetKind.WALK -> walkSheet
                BeaverSheetKind.GNAW -> gnawSheet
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
                fillRatio = BeaverAnimationEngine.CONTENT_FILL_RATIO,
            )

            // Anchor paws flush on ground baseline
            val bottomAnchorY = (size.height - dst.height).roundToInt().safeCoerceIn(0, size.height.roundToInt())
            val dstOffset = IntOffset(dst.x, bottomAnchorY)
            val dstSize = IntSize(dst.width, dst.height)

            if (showGroundShadow) {
                val isGnawing = state.animState == BeaverAnimState.GNAW_LOOP
                val shadowW = dst.width * if (isGnawing) 0.68f else 0.78f
                val shadowH = (dst.height * 0.14f).safeCoerceIn(4f, 22f)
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

            // Cute small flying woodchips during active bark-chomping frames (1 & 2)
            if (state.animState == BeaverAnimState.GNAW_LOOP && (state.frameIndex == 1 || state.frameIndex == 2)) {
                val chipX = dstOffset.x + dstSize.width * 0.89f
                val chipY = dstOffset.y + dstSize.height * (if (state.frameIndex == 1) 0.56f else 0.64f)
                val chipR = (size.minDimension * 0.042f).safeCoerceIn(2.2f, 6.5f)
                drawCircle(
                    color = Color(0xFFE0B070),
                    radius = chipR,
                    center = Offset(chipX, chipY),
                )
                drawCircle(
                    color = Color(0xFFC68A48),
                    radius = chipR * 0.78f,
                    center = Offset(chipX + chipR * 1.4f, chipY + chipR * 2.1f),
                )
            }
        }
    }
}
