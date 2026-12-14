package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.model.BirdAnimationState
import com.example.model.BirdBottomCenterDstRect
import com.example.model.BirdCanvasController
import com.example.model.BirdControllerState
import com.example.model.BirdJumpAnimPhase
import com.example.model.BirdJumpPlaybackState
import com.example.model.BirdJumpStateMachine
import com.example.model.BirdSpriteAssetsConfig
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Memory-cached RGBA PNG asset loader supporting `/assets/bird/...` paths with full transparency,
 * safe GPU texture downsampling (<= 2048px per edge), and `/assets/bird/jump.png` detection.
 */
object BirdAssetCache {
    private const val MAX_DECODED_DIMENSION_PX = 2048
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()
    private val missingPaths = ConcurrentHashMap.newKeySet<String>()

    fun hasAsset(context: Context, assetPath: String): Boolean {
        if (bitmapCache.containsKey(assetPath)) return true
        if (missingPaths.contains(assetPath)) return false
        return loadBitmap(context, assetPath) != null
    }

    fun loadBitmap(context: Context, assetPath: String): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        if (missingPaths.contains(assetPath)) return null
        val relative = BirdSpriteAssetsConfig.resolveAndroidAssetPath(assetPath)
        val decoded = try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.assets.open(relative).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) {
                null
            } else {
                var sampleSize = 1
                while ((srcW / sampleSize) > MAX_DECODED_DIMENSION_PX ||
                    (srcH / sampleSize) > MAX_DECODED_DIMENSION_PX
                ) {
                    sampleSize *= 2
                }
                context.assets.open(relative).use { stream ->
                    val opts = BitmapFactory.Options().apply {
                        inScaled = false
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            }
        } catch (_: IOException) {
            null
        } catch (_: Throwable) {
            null
        }
        if (decoded != null) {
            bitmapCache[assetPath] = decoded
        } else {
            missingPaths.add(assetPath)
        }
        return decoded
    }
}

/**
 * Renders a single frame from the state's configured spritesheet onto Jetpack Compose [Canvas]
 * anchored strictly at **bottom-center** (`birdState.xPx, birdState.yPx`) with full transparency
 * and HiDPI `devicePixelRatio` awareness.
 */
@Composable
fun BirdSpriteCanvas(
    birdState: BirdControllerState,
    drawWidthDp: Dp,
    modifier: Modifier = Modifier,
    anchorOverridePx: Offset? = null,
    hasCustomAssetOverride: ((BirdAnimationState) -> Boolean)? = null,
    fallbackNonAssetContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val devicePixelRatio = density.density.coerceAtLeast(1f)

    val spec = BirdSpriteAssetsConfig.specFor(birdState.state)
    val hasCustomAsset = remember(birdState.state, context) {
        hasCustomAssetOverride?.invoke(birdState.state)
            ?: BirdAssetCache.hasAsset(context, spec.assetPath)
    }
    val resolvedPath = spec.effectivePath(hasCustomAsset)
    val sheet = remember(resolvedPath, context) {
        BirdAssetCache.loadBitmap(context, resolvedPath)
    }

    if (sheet == null) {
        fallbackNonAssetContent?.invoke()
        return
    }

    val columns = spec.effectiveColumns(hasCustomAsset)
    val rows = spec.effectiveRows(hasCustomAsset)
    val footBaseline = spec.effectiveFootBaselineFraction(hasCustomAsset)
    val sheetScale = spec.effectiveVisualScaleMultiplier(hasCustomAsset)
    val drawWidthPx = with(density) { (drawWidthDp.toPx() * sheetScale).coerceAtLeast(devicePixelRatio) }

    Canvas(modifier = modifier) {
        val srcRect = BirdCanvasController.computeFrameSourceRect(
            frameIndex = birdState.currentFrame,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = columns,
            rows = rows,
        )
        val cellAspect = srcRect.height.toFloat() / srcRect.width.toFloat().coerceAtLeast(1f)
        val drawHeightPx = (drawWidthPx * cellAspect).coerceAtLeast(1f)
        val anchorX = anchorOverridePx?.x ?: birdState.xPx
        val anchorY = anchorOverridePx?.y ?: birdState.yPx
        val dstRect = BirdCanvasController.computeBottomCenterDstRect(
            anchorXPx = anchorX,
            anchorYPx = anchorY,
            drawWidthPx = drawWidthPx,
            drawHeightPx = drawHeightPx,
            footBaselineFraction = footBaseline,
        )
        val shouldFlipHorizontally = birdState.facingRight != spec.spritesheetFacesRight

        withTransform({
            if (shouldFlipHorizontally) {
                scale(
                    scaleX = -1f,
                    scaleY = 1f,
                    pivot = Offset(anchorX, anchorY),
                )
            }
        }) {
            drawImage(
                image = sheet,
                srcOffset = IntOffset(srcRect.x, srcRect.y),
                srcSize = IntSize(srcRect.width, srcRect.height),
                dstOffset = IntOffset(dstRect.left, dstRect.top),
                dstSize = IntSize(dstRect.width, dstRect.height),
                filterQuality = FilterQuality.High,
            )
        }
    }
}

/**
 * Self-contained Delta-Time (`dtMs` via `withFrameNanos`) animated bird actor driving
 * `FLYING -> LANDING (100px ease-out @ 60 FPS) -> PERCHED -> HOPPING` across arbitrary refresh rates.
 */
@Composable
fun AnimatedCanvasBirdActor(
    startXPx: Float,
    startYPx: Float,
    targetXPx: Float,
    targetYPx: Float,
    drawWidthDp: Dp = 68.dp,
    cruiseSpeedPxPerSec: Float = 320f,
    landingThresholdPx: Float = BirdCanvasController.DEFAULT_LANDING_THRESHOLD_PX,
    isPaused: Boolean = false,
    modifier: Modifier = Modifier,
    onStateChanged: ((BirdAnimationState) -> Unit)? = null,
) {
    val context = LocalContext.current
    val customAvailability = remember(context) {
        mapOf(
            BirdAnimationState.FLYING to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.FLYING).assetPath,
            ),
            BirdAnimationState.LANDING to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.LANDING).assetPath,
            ),
            BirdAnimationState.PERCHED to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.PERCHED).assetPath,
            ),
            BirdAnimationState.HOPPING to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.HOPPING).assetPath,
            ),
        )
    }

    var controllerState by remember(startXPx, startYPx, targetXPx, targetYPx, cruiseSpeedPxPerSec, landingThresholdPx) {
        mutableStateOf(
            BirdCanvasController.startFlight(
                fromXPx = startXPx,
                fromYPx = startYPx,
                toXPx = targetXPx,
                toYPx = targetYPx,
                cruiseSpeedPxPerSec = cruiseSpeedPxPerSec,
                landingThresholdPx = landingThresholdPx,
            ),
        )
    }

    LaunchedEffect(
        startXPx,
        startYPx,
        targetXPx,
        targetYPx,
        cruiseSpeedPxPerSec,
        landingThresholdPx,
        isPaused,
    ) {
        var lastFrameNs = 0L
        var lastReportedState: BirdAnimationState? = controllerState.state
        onStateChanged?.invoke(controllerState.state)
        while (true) {
            withFrameNanos { frameNs ->
                if (lastFrameNs != 0L && !isPaused) {
                    val dtMs = ((frameNs - lastFrameNs) / 1_000_000f).coerceIn(0f, 100f)
                    val next = BirdCanvasController.step(
                        current = controllerState,
                        dtMs = dtMs,
                        hasCustomAsset = { customAvailability[it] == true },
                    )
                    controllerState = next
                    if (next.state != lastReportedState) {
                        lastReportedState = next.state
                        onStateChanged?.invoke(next.state)
                    }
                }
                lastFrameNs = frameNs
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        BirdSpriteCanvas(
            birdState = controllerState,
            drawWidthDp = drawWidthDp,
            modifier = Modifier.fillMaxSize(),
            hasCustomAssetOverride = { customAvailability[it] == true },
        )
    }
}

/**
 * Renders an animated bird from [BirdSpriteAssetsConfig] inside a sized [modifier] box,
 * locking frame advance strictly via millisecond Delta-Time (`dtMs`), preserving `currentFrame`
 * seamlessly across `FLYING -> LANDING`, anchoring at bottom-center, and supporting `devicePixelRatio`.
 */
@Composable
fun BirdSpritesheetSprite(
    animState: BirdAnimationState,
    facingRight: Boolean,
    modifier: Modifier = Modifier,
    isPaused: Boolean = false,
    visualFillScale: Float = com.example.model.EntityWorldScaleConfig.SPARROW_VISUAL_BODY_MATCH_SCALE,
    jumpPlaybackOverride: BirdJumpPlaybackState? = null,
    drawBehindBird: (DrawScope.(dstRect: BirdBottomCenterDstRect) -> Unit)? = null,
    drawAtBeak: (DrawScope.(beakTip: Offset, drawWidthPx: Float, facingRight: Boolean) -> Unit)? = null,
    fallbackContent: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val devicePixelRatio = density.density.coerceAtLeast(1f)

    val customAvailability = remember(context) {
        mapOf(
            BirdAnimationState.FLYING to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.FLYING).assetPath,
            ),
            BirdAnimationState.LANDING to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.LANDING).assetPath,
            ),
            BirdAnimationState.PERCHED to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.PERCHED).assetPath,
            ),
            BirdAnimationState.HOPPING to BirdAssetCache.hasAsset(
                context,
                BirdSpriteAssetsConfig.specFor(BirdAnimationState.HOPPING).assetPath,
            ),
        )
    }

    val spec = BirdSpriteAssetsConfig.specFor(animState)
    val hasCustom = customAvailability[animState] == true
    val resolvedPath = spec.effectivePath(hasCustom)
    val sheet = remember(resolvedPath, context) {
        BirdAssetCache.loadBitmap(context, resolvedPath)
    }
    if (sheet == null) {
        fallbackContent?.invoke()
        return
    }

    val isUsingJumpSheet = hasCustom && resolvedPath == BirdSpriteAssetsConfig.JUMP_ASSET_PATH &&
        (animState == BirdAnimationState.PERCHED || animState == BirdAnimationState.HOPPING)

    var currentFrame by remember {
        mutableStateOf(spec.effectiveStartFrame(hasCustom))
    }
    var frameDirection by remember { mutableStateOf(1) }
    var frameAccumMs by remember { mutableStateOf(0f) }
    var lastState by remember { mutableStateOf(animState) }
    var internalJumpPlayback by remember {
        mutableStateOf(
            BirdJumpPlaybackState(
                phase = if (animState == BirdAnimationState.HOPPING) {
                    BirdJumpAnimPhase.HOP_START
                } else {
                    BirdJumpAnimPhase.IDLE_STANDING
                },
                currentFrame = BirdSpriteAssetsConfig.JUMP_IDLE_FRAME,
            ),
        )
    }

    // Preserve currentFrame, ping-pong direction & proportional phase when transitioning FLYING -> LANDING,
    // and preserve smooth jump stop sequence (2x1..5x3 -> 1x1) when transitioning HOPPING -> PERCHED
    if (lastState != animState) {
        val prevSpec = BirdSpriteAssetsConfig.specFor(lastState)
        val prevHasCustom = customAvailability[lastState] == true
        val prevDur = prevSpec.frameDurationMs(prevHasCustom).coerceAtLeast(1f)
        val nextDur = spec.frameDurationMs(hasCustom).coerceAtLeast(1f)
        if (lastState == BirdAnimationState.FLYING && animState == BirdAnimationState.LANDING) {
            currentFrame = currentFrame.coerceIn(spec.effectiveStartFrame(hasCustom), spec.effectiveEndFrame(hasCustom))
            frameAccumMs = (frameAccumMs * (nextDur / prevDur)).coerceIn(0f, nextDur * 0.999f)
        } else if (isUsingJumpSheet && jumpPlaybackOverride == null) {
            if (animState == BirdAnimationState.HOPPING &&
                internalJumpPlayback.phase == BirdJumpAnimPhase.IDLE_STANDING
            ) {
                internalJumpPlayback = BirdJumpPlaybackState(
                    phase = BirdJumpAnimPhase.HOP_START,
                    currentFrame = BirdSpriteAssetsConfig.JUMP_START_FIRST_FRAME,
                    frameAccumulatorMs = 0f,
                    stopRequested = false,
                )
            } else if (animState == BirdAnimationState.PERCHED &&
                (internalJumpPlayback.phase == BirdJumpAnimPhase.HOP_START ||
                    internalJumpPlayback.phase == BirdJumpAnimPhase.HOP_LOOP)
            ) {
                internalJumpPlayback = internalJumpPlayback.copy(stopRequested = true)
            } else if (lastState == BirdAnimationState.FLYING || lastState == BirdAnimationState.LANDING) {
                internalJumpPlayback = BirdJumpPlaybackState(
                    phase = if (animState == BirdAnimationState.HOPPING) {
                        BirdJumpAnimPhase.HOP_START
                    } else {
                        BirdJumpAnimPhase.IDLE_STANDING
                    },
                    currentFrame = BirdSpriteAssetsConfig.JUMP_IDLE_FRAME,
                    frameAccumulatorMs = 0f,
                    stopRequested = false,
                )
            }
            currentFrame = internalJumpPlayback.currentFrame
        } else {
            currentFrame = spec.effectiveStartFrame(hasCustom)
            frameDirection = 1
            frameAccumMs = 0f
        }
        lastState = animState
    }

    LaunchedEffect(animState, hasCustom, isPaused, isUsingJumpSheet, jumpPlaybackOverride != null) {
        if (isUsingJumpSheet && jumpPlaybackOverride != null) {
            return@LaunchedEffect
        }
        if (isUsingJumpSheet) {
            var lastNs = 0L
            while (true) {
                withFrameNanos { frameNs ->
                    if (lastNs != 0L && !isPaused) {
                        val dtMs = ((frameNs - lastNs) / 1_000_000f).coerceIn(0f, 100f)
                        val stepped = BirdJumpStateMachine.step(
                            current = internalJumpPlayback,
                            dtMs = dtMs,
                            keepHopping = animState == BirdAnimationState.HOPPING,
                            fps = spec.effectiveFps(hasCustom),
                        )
                        internalJumpPlayback = stepped.state
                        currentFrame = stepped.state.currentFrame
                    }
                    lastNs = frameNs
                }
            }
        }
        val startF = spec.effectiveStartFrame(hasCustom)
        val endF = spec.effectiveEndFrame(hasCustom).coerceAtLeast(startF)
        val loop = spec.effectiveLoop(hasCustom)
        val pingPong = spec.effectivePingPong(hasCustom)
        val frameDurMs = spec.frameDurationMs(hasCustom)
        if (startF == endF) {
            currentFrame = startF
            frameDirection = 1
            frameAccumMs = 0f
            return@LaunchedEffect
        }
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L && !isPaused) {
                    val dtMs = ((frameNs - lastNs) / 1_000_000f).coerceIn(0f, 100f)
                    if (currentFrame < startF || currentFrame > endF) {
                        currentFrame = startF
                        frameDirection = 1
                    }
                    frameAccumMs += dtMs
                    while (frameAccumMs >= frameDurMs) {
                        frameAccumMs -= frameDurMs
                        val stepped = BirdCanvasController.advanceFrameIndex(
                            currentFrame = currentFrame,
                            currentDirection = frameDirection,
                            startFrame = startF,
                            endFrame = endF,
                            loop = loop,
                            pingPong = pingPong,
                        )
                        currentFrame = stepped.first
                        frameDirection = stepped.second
                    }
                }
                lastNs = frameNs
            }
        }
    }

    val renderFrame = if (isUsingJumpSheet && jumpPlaybackOverride != null) {
        jumpPlaybackOverride.currentFrame.coerceIn(0, BirdSpriteAssetsConfig.JUMP_TOTAL_FRAMES - 1)
    } else if (isUsingJumpSheet) {
        internalJumpPlayback.currentFrame.coerceIn(0, BirdSpriteAssetsConfig.JUMP_TOTAL_FRAMES - 1)
    } else {
        currentFrame
    }

    val columns = spec.effectiveColumns(hasCustom)
    val rows = spec.effectiveRows(hasCustom)
    val footBaseline = spec.effectiveFootBaselineFraction(hasCustom)
    val sheetScale = spec.effectiveVisualScaleMultiplier(hasCustom)
    val (beakFracX, beakFracY) = if (isUsingJumpSheet) {
        BirdSpriteAssetsConfig.jumpBeakFractionForFrame(renderFrame)
    } else {
        spec.effectiveBeakFractionX(hasCustom) to spec.effectiveBeakFractionY(hasCustom)
    }

    Canvas(modifier = modifier) {
        val srcRect = BirdCanvasController.computeFrameSourceRect(
            frameIndex = renderFrame,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = columns,
            rows = rows,
        )
        val aspect = srcRect.height.toFloat() / srcRect.width.toFloat().coerceAtLeast(1f)
        val drawW = (size.width * visualFillScale.coerceIn(0.6f, 2.2f) * sheetScale).coerceAtLeast(devicePixelRatio)
        val drawH = (drawW * aspect).coerceAtLeast(1f)
        val anchorX = size.width * 0.5f
        val anchorY = size.height
        val dstRect = BirdCanvasController.computeBottomCenterDstRect(
            anchorXPx = anchorX,
            anchorYPx = anchorY,
            drawWidthPx = drawW,
            drawHeightPx = drawH,
            footBaselineFraction = footBaseline,
        )
        val flip = facingRight != spec.spritesheetFacesRight
        drawBehindBird?.invoke(this, dstRect)
        withTransform({
            if (flip) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(anchorX, anchorY))
            }
        }) {
            drawImage(
                image = sheet,
                srcOffset = IntOffset(srcRect.x, srcRect.y),
                srcSize = IntSize(srcRect.width, srcRect.height),
                dstOffset = IntOffset(dstRect.left, dstRect.top),
                dstSize = IntSize(dstRect.width, dstRect.height),
                filterQuality = FilterQuality.High,
            )
        }
        drawAtBeak?.let { drawBeakOverlay ->
            val (bx, by) = BirdCanvasController.computeBeakPointPx(
                dstRect = dstRect,
                beakFractionX = beakFracX,
                beakFractionY = beakFracY,
                flipHorizontally = flip,
            )
            drawBeakOverlay(Offset(bx, by), drawW, facingRight)
        }
    }
}

