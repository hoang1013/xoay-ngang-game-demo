package com.example.ui.components

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.model.CreatureBehaviorState
import com.example.model.EcosystemCreature
import com.example.model.SpeciesId
import com.example.model.TreeNest
import com.example.model.TreeNestKind
import com.example.model.insect.InsectCanvasController
import com.example.model.insect.InsectSpriteCatalog
import com.example.model.insect.InsectSpriteSheetSpec
import com.example.model.safeCoerceIn
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Thread-safe memory cache for insect RGBA spritesheets stored in `res/drawable-nodpi/`.
 * Decodes each sheet once (`inScaled = false`, `ARGB_8888`, capped `<= 1024px`) so 60fps flight
 * rendering performs zero per-frame allocations.
 */
object InsectDrawableCache {
    private const val MAX_DECODED_EDGE_PX = 1024
    private val cache = ConcurrentHashMap<Int, ImageBitmap>()
    private val failedIds = ConcurrentHashMap.newKeySet<Int>()

    fun loadBitmap(resources: Resources, @DrawableRes resId: Int): ImageBitmap? {
        if (resId == 0) return null
        cache[resId]?.let { return it }
        if (failedIds.contains(resId)) return null

        val decoded = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(resources, resId, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) {
                null
            } else {
                var sampleSize = 1
                while ((srcW / sampleSize) > MAX_DECODED_EDGE_PX ||
                    (srcH / sampleSize) > MAX_DECODED_EDGE_PX
                ) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inScaled = false
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(resources, resId, opts)?.asImageBitmap()
            }
        }.getOrNull()

        if (decoded != null) {
            cache[resId] = decoded
        } else {
            failedIds.add(resId)
        }
        return decoded
    }
}

/**
 * Dedicated Composable renderer for uniform-grid insect spritesheets (`res/drawable-nodpi/`).
 * - Preserves `InsectLodDot` switching at `cameraZoom <= 1.00f` (handled upstream in `KnowledgeWorldScreen`).
 * - Supports 4-layer depth haze (`paleFactor`), locked/gray silhouettes (`isGrayMasked`), and
 *   zero-recomposition 60fps animation by reading animated phase strictly inside `Canvas`.
 * - Falls back seamlessly to [fallbackContent] if the drawable cannot be decoded.
 */
@Composable
fun InsectSpritesheetSprite(
    spec: InsectSpriteSheetSpec,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    isPerched: Boolean = false,
    isGrayMasked: Boolean = false,
    paleFactor: Float = 0f,
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val sheet = remember(context, spec.drawableResId) {
        InsectDrawableCache.loadBitmap(context.resources, spec.drawableResId)
    }
    if (sheet == null) {
        fallbackContent()
        return
    }

    val clampedPale = paleFactor.safeCoerceIn(0f, 0.85f)
    val paleBucket = (clampedPale * 10f).roundToInt().safeCoerceIn(0, 9)
    val paleColorFilter = remember(paleBucket) {
        if (paleBucket <= 0) {
            null
        } else {
            val matrix = ColorMatrix().apply {
                setToSaturation((1f - (paleBucket / 10f) * 0.72f).safeCoerceIn(0.2f, 1f))
            }
            ColorFilter.colorMatrix(matrix)
        }
    }
    val layerPaint = remember { Paint() }

    val shouldAnimateFlight = animate && !(isPerched && spec.perchedFrameIndex != null)
    val cycleMs = spec.cycleDurationMs.safeCoerceIn(120, 4000)
    val phaseState = if (shouldAnimateFlight) {
        val infinite = rememberInfiniteTransition(label = "insect_sheet_${spec.species.name}")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = cycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "insect_phase",
        )
    } else {
        null
    }
    val bobState = if (shouldAnimateFlight && spec.enableFlightBob && !isGrayMasked && !isPerched) {
        val infinite = rememberInfiniteTransition(label = "insect_bob_${spec.species.name}")
        infinite.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "insect_bob",
        )
    } else {
        null
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val frameIndex = InsectCanvasController.resolveFrameIndex(
                spec = spec,
                phase = phaseState?.value ?: 0f,
                isPerched = isPerched,
                animate = animate,
            )
            val srcRect = InsectCanvasController.computeFrameSourceRect(
                frameIndex = frameIndex,
                sheetWidthPx = sheet.width,
                sheetHeightPx = sheet.height,
                columns = spec.columns,
                rows = spec.rows,
            )
            val dstRect = InsectCanvasController.computeCenteredDstRect(
                canvasWidthPx = size.width,
                canvasHeightPx = size.height,
                cellWidthPx = srcRect.width,
                cellHeightPx = srcRect.height,
                fillRatio = spec.contentFillRatio,
            )
            val bobPx = if (animate && !isGrayMasked && bobState != null) {
                bobState.value.safeCoerceIn(-4f, 4f).roundToInt()
            } else {
                0
            }
            val dstOffset = IntOffset(dstRect.x, dstRect.y + bobPx)
            val dstSize = IntSize(dstRect.width, dstRect.height)
            val srcOffset = IntOffset(srcRect.x, srcRect.y)
            val srcSize = IntSize(srcRect.width, srcRect.height)

            when {
                isGrayMasked -> {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                        drawInsectFrame(sheet, srcOffset, srcSize, dstOffset, dstSize, colorFilter = null)
                        drawRect(color = Color(0xFF9EA4A0), blendMode = BlendMode.SrcIn)
                        canvas.restore()
                    }
                }
                paleColorFilter != null -> {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(Rect(Offset.Zero, size), layerPaint)
                        drawInsectFrame(sheet, srcOffset, srcSize, dstOffset, dstSize, colorFilter = paleColorFilter)
                        drawRect(
                            color = Color(0xFFD6EEFC).copy(alpha = (clampedPale * 0.56f).safeCoerceIn(0f, 0.65f)),
                            blendMode = BlendMode.SrcAtop,
                        )
                        canvas.restore()
                    }
                }
                else -> {
                    drawInsectFrame(sheet, srcOffset, srcSize, dstOffset, dstSize, colorFilter = null)
                }
            }
        }
    }
}

private fun DrawScope.drawInsectFrame(
    sheet: ImageBitmap,
    srcOffset: IntOffset,
    srcSize: IntSize,
    dstOffset: IntOffset,
    dstSize: IntSize,
    colorFilter: ColorFilter?,
) {
    drawImage(
        image = sheet,
        srcOffset = srcOffset,
        srcSize = srcSize,
        dstOffset = dstOffset,
        dstSize = dstSize,
        colorFilter = colorFilter,
        filterQuality = FilterQuality.High,
    )
}

/**
 * Dedicated Duolingo-style renderer for [com.example.model.EcosystemCreatureKind.INCHWORM]:
 * - Crawling on ground: draws the 4-frame `insect_caterpillar_sheet` with soft ground shadow.
 * - Climbing trunk: rotates `-90°` and flips horizontally by [EcosystemCreature.isLeftSideOfTree]
 *   so the caterpillar's head points straight up along the bark edge.
 * - Cocooning: draws `insect_cocoon_duolingo` gently swaying from its top silk thread with a warm
 *   golden hatching anticipation glow as `stateTimerSec` approaches 20s.
 */
@Composable
fun EcosystemCaterpillarSprite(
    creature: EcosystemCreature,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    showGroundShadow: Boolean = true,
    fallbackContent: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isCocooning = creature.behavior == CreatureBehaviorState.COCOONING

    if (isCocooning) {
        val cocoonBitmap = remember(context) {
            InsectDrawableCache.loadBitmap(context.resources, InsectSpriteCatalog.cocoonDrawableResId)
        }
        if (cocoonBitmap == null) {
            fallbackContent()
            return
        }
        val swayPhaseState = if (animate) {
            val infinite = rememberInfiniteTransition(label = "duolingo_cocoon_sway")
            infinite.animateFloat(
                initialValue = 0f,
                targetValue = (2.0 * PI).toFloat(),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1600, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "cocoon_sway_phase",
            )
        } else {
            null
        }
        Box(modifier = modifier) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (size.width <= 1f || size.height <= 1f) return@Canvas
                val phase = swayPhaseState?.value ?: 0f
                val hatchProgress = (creature.stateTimerSec / 20f).safeCoerceIn(0f, 1f)
                val swayDeg = sin(phase) * (5.5f + hatchProgress * 5.0f)
                val dstRect = InsectCanvasController.computeCenteredDstRect(
                    canvasWidthPx = size.width,
                    canvasHeightPx = size.height,
                    cellWidthPx = cocoonBitmap.width,
                    cellHeightPx = cocoonBitmap.height,
                    fillRatio = 0.94f,
                )
                val pivotX = dstRect.x + dstRect.width * 0.5f
                val pivotY = dstRect.y + dstRect.height * 0.08f

                if (hatchProgress > 0.55f) {
                    val glowAlpha = (((hatchProgress - 0.55f) / 0.45f) *
                        (0.30f + 0.16f * sin(phase * 2f))).safeCoerceIn(0f, 0.52f)
                    drawCircle(
                        color = Color(0xFFFFEE88).copy(alpha = glowAlpha),
                        radius = size.minDimension * 0.42f,
                        center = Offset(size.width * 0.5f, size.height * 0.55f),
                    )
                }

                withTransform({
                    rotate(degrees = swayDeg, pivot = Offset(pivotX, pivotY))
                }) {
                    drawImage(
                        image = cocoonBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(cocoonBitmap.width, cocoonBitmap.height),
                        dstOffset = IntOffset(dstRect.x, dstRect.y),
                        dstSize = IntSize(dstRect.width, dstRect.height),
                        filterQuality = FilterQuality.High,
                    )
                }
            }
        }
        return
    }

    val spec = InsectSpriteCatalog.specFor(SpeciesId.CATERPILLAR)
    val sheet = remember(context, spec?.drawableResId) {
        spec?.let { InsectDrawableCache.loadBitmap(context.resources, it.drawableResId) }
    }
    if (spec == null || sheet == null) {
        fallbackContent()
        return
    }

    val cycleMs = spec.cycleDurationMs.safeCoerceIn(200, 4000)
    val phaseState = if (animate) {
        val infinite = rememberInfiniteTransition(label = "duolingo_caterpillar_crawl")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = cycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "caterpillar_phase",
        )
    } else {
        null
    }

    val isClimbing = creature.behavior == CreatureBehaviorState.CLIMBING_TRUNK
    val isOnTree = isClimbing || creature.behavior == CreatureBehaviorState.ATTACKING_TREE
    val isGrounded = !isOnTree

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val frameIndex = InsectCanvasController.resolveFrameIndex(
                spec = spec,
                phase = phaseState?.value ?: 0f,
                isPerched = false,
                animate = animate,
            )
            val srcRect = InsectCanvasController.computeFrameSourceRect(
                frameIndex = frameIndex,
                sheetWidthPx = sheet.width,
                sheetHeightPx = sheet.height,
                columns = spec.columns,
                rows = spec.rows,
            )
            val dstRect = InsectCanvasController.computeCenteredDstRect(
                canvasWidthPx = size.width,
                canvasHeightPx = size.height,
                cellWidthPx = srcRect.width,
                cellHeightPx = srcRect.height,
                fillRatio = spec.contentFillRatio,
            )

            // Shift slightly downward when grounded so feet rest flush on the ground line
            val verticalShiftPx = if (isGrounded) (size.height * 0.14f).roundToInt() else 0
            val dstOffset = IntOffset(dstRect.x, dstRect.y + verticalShiftPx)
            val dstSize = IntSize(dstRect.width, dstRect.height)
            val srcOffset = IntOffset(srcRect.x, srcRect.y)
            val srcSize = IntSize(srcRect.width, srcRect.height)

            if (isGrounded && showGroundShadow) {
                val r = size.minDimension * 0.34f
                val cx = size.width * 0.5f
                val cy = size.height * 0.68f
                drawOval(
                    color = Color(0x361B3318),
                    topLeft = Offset(cx - r * 0.95f, cy + r * 0.58f),
                    size = Size(r * 1.90f, r * 0.34f),
                )
            }

            if (isClimbing) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                withTransform({
                    scale(
                        scaleX = if (creature.isLeftSideOfTree) 1f else -1f,
                        scaleY = 1f,
                        pivot = Offset(cx, cy),
                    )
                    rotate(degrees = -90f, pivot = Offset(cx, cy))
                }) {
                    drawInsectFrame(sheet, srcOffset, srcSize, dstOffset, dstSize, colorFilter = null)
                }
            } else {
                drawInsectFrame(sheet, srcOffset, srcSize, dstOffset, dstSize, colorFilter = null)
            }
        }
    }
}

/**
 * Dedicated Duolingo-style renderer for [TreeNest] drawables registered in [InsectSpriteCatalog].
 * Preserves the gentle warm anticipation halo for [TreeNestKind.BUTTERFLY_EGGS] and falls back
 * seamlessly to [fallbackContent] for any nest without a registered drawable.
 */
@Composable
fun TreeNestDuolingoSprite(
    nest: TreeNest,
    modifier: Modifier = Modifier,
    fallbackContent: @Composable () -> Unit,
) {
    val resId = InsectSpriteCatalog.nestDrawableResId(nest.kind, nest.level)
    if (resId == null) {
        fallbackContent()
        return
    }
    val context = LocalContext.current
    val bitmap = remember(context, resId) {
        InsectDrawableCache.loadBitmap(context.resources, resId)
    }
    if (bitmap == null) {
        fallbackContent()
        return
    }

    val infinite = rememberInfiniteTransition(label = "duolingo_nest_${nest.kind.name}")
    val pulseState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "duolingo_nest_pulse",
    )

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val pulse = pulseState.value
            if (nest.kind == TreeNestKind.BUTTERFLY_EGGS) {
                val glowAlpha = (0.24f + 0.18f * sin(pulse)).safeCoerceIn(0.04f, 0.50f)
                drawCircle(
                    color = Color(0xFFFFF59D).copy(alpha = glowAlpha),
                    radius = size.minDimension * 0.44f,
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                )
            }
            val dstRect = InsectCanvasController.computeCenteredDstRect(
                canvasWidthPx = size.width,
                canvasHeightPx = size.height,
                cellWidthPx = bitmap.width,
                cellHeightPx = bitmap.height,
                fillRatio = 0.94f,
            )
            drawImage(
                image = bitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bitmap.width, bitmap.height),
                dstOffset = IntOffset(dstRect.x, dstRect.y),
                dstSize = IntSize(dstRect.width, dstRect.height),
                filterQuality = FilterQuality.High,
            )
        }
    }
}
