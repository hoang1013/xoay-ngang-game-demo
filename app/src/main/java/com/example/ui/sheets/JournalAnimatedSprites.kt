package com.example.ui.sheets

import android.content.res.Resources
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.model.BirdSpriteAssetsConfig
import com.example.model.BoarCanvasController
import com.example.model.BoarSpriteAssetsConfig
import com.example.model.CanopyClusterPlacement
import com.example.model.FrogCanvasController
import com.example.model.FrogSpriteAssetsConfig
import com.example.model.FrogVariant
import com.example.model.ModularTreeCanopyConfig
import com.example.model.SquirrelCanvasController
import com.example.model.SquirrelSpriteAssetsConfig
import com.example.model.TreeGeometryHelper
import com.example.model.TreeStage
import com.example.model.WoodpeckerCanvasController
import com.example.model.WoodpeckerSpriteAssetsConfig
import com.example.ui.components.BirdAssetCache
import com.example.ui.components.BoarAssetCache
import com.example.ui.components.FrogAssetCache
import com.example.ui.components.SquirrelAssetCache
import com.example.ui.components.WoodpeckerAssetCache
import com.example.ui.components.frogVariantJournalColorFilter
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Snapshot of the player's current Knowledge Tree rendered on Page 1 of the Creature Journal.
 */
data class JournalTreePanoramaState(
    val treeLevel: Int = 1,
    val treeStage: TreeStage = TreeStage.SEEDLING,
    val hiddenHealth: Float = 100f,
    val isTreeDead: Boolean = false,
    val helperVineActive: Boolean = false,
)

/**
 * Animated in-place frog jump spritesheet (`/assets/Frog/Jump.png`, 5x5 = 25 frames) with the
 * anchor point strictly locked at the center of the container and color-tinted per [FrogVariant].
 */
@Composable
fun JournalFrogJumpInPlaceSprite(
    variant: FrogVariant,
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap = remember(context) {
        FrogAssetCache.loadBitmap(context, FrogSpriteAssetsConfig.JUMP_ASSET_PATH)
    }
    val tintFilter = remember(variant) { frogVariantJournalColorFilter(variant) }

    var frameIndex by remember(variant) { mutableIntStateOf(0) }
    LaunchedEffect(animate, variant) {
        if (!animate) {
            frameIndex = 0
            return@LaunchedEffect
        }
        val frameDurMs = 1000f / 30f
        val restPauseMs = 240f
        var accumMs = 0f
        var restRemainingMs = 0f
        var currentFrame = 0
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
                    if (restRemainingMs > 0f) {
                        restRemainingMs = (restRemainingMs - dtMs).coerceAtLeast(0f)
                    } else {
                        accumMs += dtMs
                        while (accumMs >= frameDurMs) {
                            accumMs -= frameDurMs
                            currentFrame += 1
                            if (currentFrame >= FrogCanvasController.TOTAL_FRAMES) {
                                currentFrame = 0
                                restRemainingMs = restPauseMs
                                accumMs = 0f
                                break
                            }
                        }
                    }
                    if (frameIndex != currentFrame) {
                        frameIndex = currentFrame
                    }
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        val sheet = bitmap ?: return@Canvas
        val srcRect = FrogCanvasController.computeFrameSourceRect(
            frameIndex = frameIndex,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = FrogCanvasController.COLUMNS,
            rows = FrogCanvasController.ROWS,
        )
        drawCenteredSpritesheetCell(
            sheet = sheet,
            srcOffset = IntOffset(srcRect.x, srcRect.y),
            srcSize = IntSize(srcRect.width, srcRect.height),
            fillRatio = 0.96f,
            flipHorizontally = false,
            colorFilter = tintFilter,
        )
    }
}

/**
 * Animated flying sparrow spritesheet (`/assets/bird/fly.png`, 5x2 grid, ping-pong frames 0..8)
 * centered cleanly inside the journal frame.
 */
@Composable
fun JournalSparrowFlySprite(
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap = remember(context) {
        BirdAssetCache.loadBitmap(context, BirdSpriteAssetsConfig.FLY_ASSET_PATH)
    }

    var frameIndex by remember { mutableIntStateOf(3) }
    LaunchedEffect(animate) {
        if (!animate) {
            frameIndex = 3
            return@LaunchedEffect
        }
        val frameDurMs = 1000f / 38f
        var accumMs = 0f
        var currentFrame = 0
        var dir = 1
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
                    accumMs += dtMs
                    while (accumMs >= frameDurMs) {
                        accumMs -= frameDurMs
                        currentFrame += dir
                        if (currentFrame >= 8) {
                            currentFrame = 8
                            dir = -1
                        } else if (currentFrame <= 0) {
                            currentFrame = 0
                            dir = 1
                        }
                    }
                    if (frameIndex != currentFrame) {
                        frameIndex = currentFrame
                    }
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        val sheet = bitmap ?: return@Canvas
        val cols = 5
        val rows = 2
        val clamped = frameIndex.coerceIn(0, 8)
        val col = clamped % cols
        val row = clamped / cols
        val x0 = (col * sheet.width) / cols
        val x1 = ((col + 1) * sheet.width) / cols
        val y0 = (row * sheet.height) / rows
        val y1 = ((row + 1) * sheet.height) / rows
        drawCenteredSpritesheetCell(
            sheet = sheet,
            srcOffset = IntOffset(x0, y0),
            srcSize = IntSize((x1 - x0).coerceAtLeast(1), (y1 - y0).coerceAtLeast(1)),
            fillRatio = 0.94f,
            flipHorizontally = false,
            colorFilter = null,
        )
    }
}

/**
 * Animated flying woodpecker spritesheet (`/assets/gokien/fly.png`, 2x2 = 4 frames @ 21 FPS)
 * centered cleanly inside the journal frame.
 */
@Composable
fun JournalWoodpeckerFlySprite(
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap = remember(context) {
        WoodpeckerAssetCache.loadBitmap(context, WoodpeckerSpriteAssetsConfig.FLY_ASSET_PATH)
    }

    var frameIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(animate) {
        if (!animate) {
            frameIndex = 0
            return@LaunchedEffect
        }
        val frameDurMs = 1000f / WoodpeckerCanvasController.FLY_FPS.toFloat()
        var accumMs = 0f
        var currentFrame = 0
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
                    accumMs += dtMs
                    while (accumMs >= frameDurMs) {
                        accumMs -= frameDurMs
                        currentFrame = (currentFrame + 1) % 4
                    }
                    if (frameIndex != currentFrame) {
                        frameIndex = currentFrame
                    }
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        val sheet = bitmap ?: return@Canvas
        val srcRect = WoodpeckerCanvasController.computeFrameSourceRect(
            frameIndex = frameIndex,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = 2,
            rows = 2,
        )
        drawCenteredSpritesheetCell(
            sheet = sheet,
            srcOffset = IntOffset(srcRect.x, srcRect.y),
            srcSize = IntSize(srcRect.width, srcRect.height),
            fillRatio = 0.94f,
            flipHorizontally = true,
            colorFilter = null,
        )
    }
}

/**
 * Animated walking wild boar spritesheet (`/assets/boar/walk.png`, 2x5 = 10 frames @ 14 FPS)
 * centered cleanly inside the journal frame.
 */
@Composable
fun JournalBoarWalkSprite(
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap = remember(context) {
        BoarAssetCache.loadBitmap(context, BoarSpriteAssetsConfig.WALK_ASSET_PATH)
    }

    var frameIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(animate) {
        if (!animate) {
            frameIndex = 0
            return@LaunchedEffect
        }
        val frameDurMs = 1000f / BoarCanvasController.WALK_FPS.toFloat()
        var accumMs = 0f
        var currentFrame = 0
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
                    accumMs += dtMs
                    while (accumMs >= frameDurMs) {
                        accumMs -= frameDurMs
                        currentFrame = (currentFrame + 1) % BoarCanvasController.WALK_TOTAL_FRAMES
                    }
                    if (frameIndex != currentFrame) {
                        frameIndex = currentFrame
                    }
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        val sheet = bitmap ?: return@Canvas
        val srcRect = BoarCanvasController.computeFrameSourceRect(
            frameIndex = frameIndex,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = BoarCanvasController.WALK_COLUMNS,
            rows = BoarCanvasController.WALK_ROWS,
        )
        drawCenteredSpritesheetCell(
            sheet = sheet,
            srcOffset = IntOffset(srcRect.x, srcRect.y),
            srcSize = IntSize(srcRect.width, srcRect.height),
            fillRatio = 0.94f,
            flipHorizontally = true,
            colorFilter = null,
        )
    }
}

/**
 * Animated jumping squirrel spritesheet (`/assets/Squirl/Jump.png`, 2x2 = 4 frames)
 * centered cleanly inside the journal frame.
 */
@Composable
fun JournalSquirrelJumpSprite(
    animate: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap = remember(context) {
        SquirrelAssetCache.loadBitmap(context, SquirrelSpriteAssetsConfig.JUMP_ASSET_PATH)
    }

    var frameIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(animate) {
        if (!animate) {
            frameIndex = 0
            return@LaunchedEffect
        }
        val frameDurMs = 1000f / 11f
        var accumMs = 0f
        var currentFrame = 0
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 100f)
                    accumMs += dtMs
                    while (accumMs >= frameDurMs) {
                        accumMs -= frameDurMs
                        currentFrame = (currentFrame + 1) %
                            (SquirrelCanvasController.JUMP_COLUMNS * SquirrelCanvasController.JUMP_ROWS)
                    }
                    if (frameIndex != currentFrame) {
                        frameIndex = currentFrame
                    }
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        val sheet = bitmap ?: return@Canvas
        val srcRect = SquirrelCanvasController.computeFrameSourceRect(
            frameIndex = frameIndex,
            sheetWidthPx = sheet.width,
            sheetHeightPx = sheet.height,
            columns = SquirrelCanvasController.JUMP_COLUMNS,
            rows = SquirrelCanvasController.JUMP_ROWS,
        )
        drawCenteredSpritesheetCell(
            sheet = sheet,
            srcOffset = IntOffset(srcRect.x, srcRect.y),
            srcSize = IntSize(srcRect.width, srcRect.height),
            fillRatio = 0.92f,
            flipHorizontally = true,
            colorFilter = null,
        )
    }
}

/**
 * Storybook Canvas vector illustration for Nấm đỏ (`SpeciesId.KNOWLEDGE_MUSHROOM`),
 * cleanly reusable in both the Creature Journal and Coloring Mode.
 */
@Composable
fun KnowledgeMushroomVectorIllustration(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val outline = Color(0xFF4E2A1E)
        val strokeW = (min(w, h) * 0.028f).coerceAtLeast(1.5f)

        // Small mossy grass tuft at base
        drawOval(
            color = Color(0xFF66BB6A),
            topLeft = Offset(w * 0.22f, h * 0.77f),
            size = Size(w * 0.56f, h * 0.14f),
        )

        // Plump cream mushroom stalk
        val stemPath = Path().apply {
            moveTo(w * 0.40f, h * 0.52f)
            cubicTo(w * 0.36f, h * 0.66f, w * 0.34f, h * 0.80f, w * 0.41f, h * 0.84f)
            quadraticTo(w * 0.50f, h * 0.88f, w * 0.59f, h * 0.84f)
            cubicTo(w * 0.66f, h * 0.80f, w * 0.64f, h * 0.66f, w * 0.60f, h * 0.52f)
            close()
        }
        drawPath(stemPath, color = Color(0xFFFFF4DC))
        drawPath(stemPath, color = outline, style = Stroke(width = strokeW, join = StrokeJoin.Round))

        // Under-cap gills
        drawOval(
            color = Color(0xFFF3D7A6),
            topLeft = Offset(w * 0.20f, h * 0.46f),
            size = Size(w * 0.60f, h * 0.16f),
        )
        drawOval(
            color = outline,
            topLeft = Offset(w * 0.20f, h * 0.46f),
            size = Size(w * 0.60f, h * 0.16f),
            style = Stroke(width = strokeW),
        )

        // Bright red mushroom cap dome
        val capPath = Path().apply {
            moveTo(w * 0.14f, h * 0.52f)
            cubicTo(w * 0.12f, h * 0.22f, w * 0.34f, h * 0.13f, w * 0.50f, h * 0.13f)
            cubicTo(w * 0.66f, h * 0.13f, w * 0.88f, h * 0.22f, w * 0.86f, h * 0.52f)
            quadraticTo(w * 0.50f, h * 0.43f, w * 0.14f, h * 0.52f)
            close()
        }
        drawPath(capPath, color = Color(0xFFE53935))
        drawPath(capPath, color = outline, style = Stroke(width = strokeW, join = StrokeJoin.Round))

        // Crisp polka-dot spots
        drawCircle(color = Color(0xFFFFFBEB), radius = w * 0.062f, center = Offset(w * 0.34f, h * 0.30f))
        drawCircle(color = Color(0xFFFFFBEB), radius = w * 0.072f, center = Offset(w * 0.55f, h * 0.26f))
        drawCircle(color = Color(0xFFFFFBEB), radius = w * 0.052f, center = Offset(w * 0.72f, h * 0.37f))
        drawCircle(color = Color(0xFFFFFBEB), radius = w * 0.044f, center = Offset(w * 0.26f, h * 0.41f))
        drawCircle(color = Color(0xFFFFFBEB), radius = w * 0.042f, center = Offset(w * 0.49f, h * 0.39f))

        // Cute tiny baby mushroom beside it
        drawRoundRect(
            color = Color(0xFFFFF4DC),
            topLeft = Offset(w * 0.69f, h * 0.72f),
            size = Size(w * 0.09f, h * 0.12f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
        )
        drawOval(
            color = Color(0xFFEF5350),
            topLeft = Offset(w * 0.63f, h * 0.64f),
            size = Size(w * 0.21f, h * 0.12f),
        )
        drawOval(
            color = outline,
            topLeft = Offset(w * 0.63f, h * 0.64f),
            size = Size(w * 0.21f, h * 0.12f),
            style = Stroke(width = strokeW * 0.85f),
        )
        drawCircle(color = Color(0xFFFFFBEB), radius = w * 0.024f, center = Offset(w * 0.72f, h * 0.69f))
    }
}

/**
 * Illustration for Nấm bệ gỗ (`TreeMushroomPlatformsLayer`):
 * - Inside the journal (`useSpriteDrawable = true`), shows the actual wooden bracket mushroom asset
 *   (`R.drawable.mushroom_center_large`) centered nicely.
 * - Inside Coloring Mode (`useSpriteDrawable = false`), renders crisp Canvas vector bracket mushrooms
 *   so `ColoringMaskExtractor` creates clean coloring lines.
 */
@Composable
fun ShelfMushroomJournalIllustration(
    useSpriteDrawable: Boolean = true,
    modifier: Modifier = Modifier,
) {
    if (useSpriteDrawable) {
        val shelfBitmap = ImageBitmap.imageResource(id = R.drawable.mushroom_center_large)
        Canvas(modifier = modifier) {
            drawCenteredSpritesheetCell(
                sheet = shelfBitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(shelfBitmap.width, shelfBitmap.height),
                fillRatio = 0.90f,
                flipHorizontally = false,
                colorFilter = null,
            )
        }
    } else {
        Canvas(modifier = modifier) {
            val w = size.width
            val h = size.height
            val outline = Color(0xFF4E342E)
            val strokeW = (min(w, h) * 0.028f).coerceAtLeast(1.5f)

            // Vertical tree bark strip on left side
            drawRoundRect(
                color = Color(0xFF795548),
                topLeft = Offset(w * 0.14f, h * 0.14f),
                size = Size(w * 0.22f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            )
            drawRoundRect(
                color = outline,
                topLeft = Offset(w * 0.14f, h * 0.14f),
                size = Size(w * 0.22f, h * 0.72f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                style = Stroke(width = strokeW),
            )

            // Lower secondary wooden bracket cap
            val lowerCap = Path().apply {
                moveTo(w * 0.30f, h * 0.60f)
                cubicTo(w * 0.44f, h * 0.52f, w * 0.68f, h * 0.56f, w * 0.72f, h * 0.66f)
                quadraticTo(w * 0.50f, h * 0.74f, w * 0.30f, h * 0.68f)
                close()
            }
            drawPath(lowerCap, color = Color(0xFFD7A86E))
            drawPath(lowerCap, color = outline, style = Stroke(width = strokeW, join = StrokeJoin.Round))

            // Main wide bouncy shelf mushroom cap
            val mainUnder = Path().apply {
                moveTo(w * 0.28f, h * 0.46f)
                quadraticTo(w * 0.56f, h * 0.58f, w * 0.84f, h * 0.44f)
                quadraticTo(w * 0.56f, h * 0.50f, w * 0.28f, h * 0.46f)
                close()
            }
            drawPath(mainUnder, color = Color(0xFFFFE0B2))
            drawPath(mainUnder, color = outline, style = Stroke(width = strokeW * 0.85f))

            val mainCap = Path().apply {
                moveTo(w * 0.26f, h * 0.46f)
                cubicTo(w * 0.34f, h * 0.24f, w * 0.76f, h * 0.26f, w * 0.86f, h * 0.44f)
                quadraticTo(w * 0.56f, h * 0.52f, w * 0.26f, h * 0.46f)
                close()
            }
            drawPath(mainCap, color = Color(0xFFC88D4B))
            drawPath(mainCap, color = outline, style = Stroke(width = strokeW, join = StrokeJoin.Round))

            // Concentric woody growth arc highlight + moss accent
            val ringArc = Path().apply {
                moveTo(w * 0.36f, h * 0.41f)
                quadraticTo(w * 0.55f, h * 0.32f, w * 0.74f, h * 0.40f)
            }
            drawPath(ringArc, color = Color(0xFFFFECB3), style = Stroke(width = strokeW * 0.9f, cap = StrokeCap.Round))
            drawOval(
                color = Color(0xFF7CB342),
                topLeft = Offset(w * 0.24f, h * 0.34f),
                size = Size(w * 0.18f, h * 0.08f),
            )
        }
    }
}

/**
 * Storybook Canvas vector illustration for Cây leo (`SpeciesId.SUPPORT_VINE`),
 * cleanly reusable in both the Creature Journal and Coloring Mode.
 */
@Composable
fun ClimbingVineVectorIllustration(
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val vineDark = Color(0xFF1B5E20)
        val vineMain = Color(0xFF43A047)
        val leafFill = Color(0xFF66BB6A)
        val strokeW = (min(w, h) * 0.026f).coerceAtLeast(1.4f)

        // Graceful S-curved main climbing vine stem
        val stem = Path().apply {
            moveTo(w * 0.34f, h * 0.88f)
            cubicTo(w * 0.22f, h * 0.68f, w * 0.76f, h * 0.62f, w * 0.62f, h * 0.42f)
            cubicTo(w * 0.48f, h * 0.24f, w * 0.32f, h * 0.26f, w * 0.52f, h * 0.12f)
        }
        drawPath(stem, color = vineDark, style = Stroke(width = min(w, h) * 0.072f, cap = StrokeCap.Round))
        drawPath(stem, color = vineMain, style = Stroke(width = min(w, h) * 0.044f, cap = StrokeCap.Round))

        // Curly side tendrils
        val tendril1 = Path().apply {
            moveTo(w * 0.61f, h * 0.56f)
            cubicTo(w * 0.80f, h * 0.54f, w * 0.82f, h * 0.42f, w * 0.73f, h * 0.44f)
        }
        val tendril2 = Path().apply {
            moveTo(w * 0.43f, h * 0.34f)
            cubicTo(w * 0.24f, h * 0.32f, w * 0.22f, h * 0.20f, w * 0.31f, h * 0.22f)
        }
        drawPath(tendril1, color = vineDark, style = Stroke(width = strokeW, cap = StrokeCap.Round))
        drawPath(tendril2, color = vineDark, style = Stroke(width = strokeW, cap = StrokeCap.Round))

        // Lush leaves alternating along the stem
        fun drawLeaf(cx: Float, cy: Float, rx: Float, ry: Float, angleDeg: Float) {
            withTransform({
                translate(left = cx, top = cy)
                rotate(degrees = angleDeg, pivot = Offset.Zero)
            }) {
                val leafPath = Path().apply {
                    moveTo(-rx, 0f)
                    quadraticTo(0f, -ry, rx, 0f)
                    quadraticTo(0f, ry, -rx, 0f)
                    close()
                }
                drawPath(leafPath, color = leafFill)
                drawPath(leafPath, color = vineDark, style = Stroke(width = strokeW, join = StrokeJoin.Round))
                drawLine(
                    color = Color(0xFFA5D6A7),
                    start = Offset(-rx * 0.7f, 0f),
                    end = Offset(rx * 0.65f, 0f),
                    strokeWidth = strokeW * 0.7f,
                    cap = StrokeCap.Round,
                )
            }
        }

        drawLeaf(w * 0.24f, h * 0.72f, w * 0.13f, h * 0.08f, -26f)
        drawLeaf(w * 0.70f, h * 0.67f, w * 0.14f, h * 0.085f, 22f)
        drawLeaf(w * 0.34f, h * 0.48f, w * 0.14f, h * 0.085f, -32f)
        drawLeaf(w * 0.72f, h * 0.34f, w * 0.13f, h * 0.08f, 18f)
        drawLeaf(w * 0.36f, h * 0.18f, w * 0.11f, h * 0.07f, -24f)

        // Two cheerful tiny vine blossoms
        fun drawBlossom(cx: Float, cy: Float, petalColor: Color) {
            val r = min(w, h) * 0.044f
            for (i in 0 until 5) {
                val a = (i * 72.0) * PI / 180.0
                val px = cx + kotlin.math.cos(a).toFloat() * r * 1.15f
                val py = cy + kotlin.math.sin(a).toFloat() * r * 1.15f
                drawCircle(color = petalColor, radius = r, center = Offset(px, py))
                drawCircle(color = vineDark, radius = r, center = Offset(px, py), style = Stroke(width = strokeW * 0.6f))
            }
            drawCircle(color = Color(0xFFFFD54F), radius = r * 0.85f, center = Offset(cx, cy))
        }

        drawBlossom(w * 0.56f, h * 0.52f, Color(0xFFFF8A80))
        drawBlossom(w * 0.56f, h * 0.22f, Color(0xFFFFCC80))
    }
}

/**
 * Full panoramic postcard renderer of the Knowledge Tree at its current stage & level (Lv 1..16),
 * displayed on Page 1 of the Creature Journal without clipping any branch or root.
 */
@Composable
fun JournalKnowledgeTreePanorama(
    treeState: JournalTreePanoramaState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val safeLevel = treeState.treeLevel.coerceIn(1, 16)
    val spec = remember(safeLevel) { TreeGeometryHelper.specForLevel(safeLevel) }
    val isModularTree = ModularTreeCanopyConfig.isModularLevel(safeLevel)

    val legacyTreeBitmap = remember(isModularTree, spec.drawableResId) {
        if (isModularTree) {
            null
        } else {
            decodeJournalTreeBitmap(context.resources, spec.drawableResId, maxEdgePx = 768)
        }
    }

    val modularTrunkResId = if (isModularTree) ModularTreeCanopyConfig.trunkDrawableForLevel(safeLevel) else 0
    val modularTrunkBitmap = remember(modularTrunkResId) {
        if (modularTrunkResId == 0) {
            null
        } else {
            decodeJournalTreeBitmap(context.resources, modularTrunkResId, maxEdgePx = 768)
        }
    }
    val canopyRecipe = remember(isModularTree, safeLevel) {
        if (isModularTree) ModularTreeCanopyConfig.canopyRecipeForLevel(safeLevel) else emptyList()
    }
    val backCanopyClusters = remember(canopyRecipe) { canopyRecipe.filter { it.isBackLayer } }
    val frontCanopyClusters = remember(canopyRecipe) { canopyRecipe.filterNot { it.isBackLayer } }
    val canopyBitmaps: Map<Int, ImageBitmap> = remember(canopyRecipe) {
        if (canopyRecipe.isEmpty()) {
            emptyMap()
        } else {
            buildMap {
                canopyRecipe.map { it.resId }.distinct().forEach { resId ->
                    decodeJournalTreeBitmap(context.resources, resId, maxEdgePx = 512)
                        ?.let { put(resId, it) }
                }
            }
        }
    }

    val legacyColorFilter = remember(treeState.hiddenHealth, treeState.isTreeDead) {
        TreeGeometryHelper.treeHealthColorMatrixValues(
            hiddenHealth = treeState.hiddenHealth,
            isTreeDead = treeState.isTreeDead,
            canopyWeight = 0.85f,
            dayNightProgress = 0f,
        )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
    }
    val backCanopyFilter = remember(treeState.hiddenHealth, treeState.isTreeDead) {
        TreeGeometryHelper.modularCanopyColorMatrixValues(
            hiddenHealth = treeState.hiddenHealth,
            isTreeDead = treeState.isTreeDead,
            dayNightProgress = 0f,
            weatherProgress = 0f,
            depthBrightness = 0.78f,
        )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
    }
    val trunkFilter = remember(treeState.isTreeDead) {
        TreeGeometryHelper.modularTrunkColorMatrixValues(
            isTreeDead = treeState.isTreeDead,
            dayNightProgress = 0f,
            weatherProgress = 0f,
        )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
    }
    val frontCanopyFilter = remember(treeState.hiddenHealth, treeState.isTreeDead) {
        TreeGeometryHelper.modularCanopyColorMatrixValues(
            hiddenHealth = treeState.hiddenHealth,
            isTreeDead = treeState.isTreeDead,
            dayNightProgress = 0f,
            weatherProgress = 0f,
            depthBrightness = 1.0f,
        )?.let { ColorFilter.colorMatrix(ColorMatrix(it)) }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // 1. Scenic storybook sky gradient
        val skyColors = if (treeState.isTreeDead) {
            listOf(Color(0xFFB0BEC5), Color(0xFFD7CCC8), Color(0xFFEDE7DC))
        } else {
            listOf(Color(0xFF7FD4FF), Color(0xFFBBEBFF), Color(0xFFFFF8DF))
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = skyColors,
                startY = 0f,
                endY = h * 0.80f,
            ),
        )

        // Warm sun & fluffy clouds
        if (!treeState.isTreeDead) {
            drawCircle(
                color = Color(0xFFFFF176).copy(alpha = 0.45f),
                radius = min(w, h) * 0.14f,
                center = Offset(w * 0.82f, h * 0.16f),
            )
            drawCircle(
                color = Color(0xFFFFD54F),
                radius = min(w, h) * 0.085f,
                center = Offset(w * 0.82f, h * 0.16f),
            )
        }
        drawPanoramaCloud(Offset(w * 0.22f, h * 0.17f), scale = min(w, h) * 0.0014f)
        drawPanoramaCloud(Offset(w * 0.68f, h * 0.28f), scale = min(w, h) * 0.0011f)

        // 2. Distant rolling hills + foreground sunlit meadow mound
        val farHillColor = if (treeState.isTreeDead) Color(0xFFA7B59E) else Color(0xFFA5D6A7)
        val nearMeadowTop = if (treeState.isTreeDead) Color(0xFF9EA885) else Color(0xFF7CB342)
        val nearMeadowBottom = if (treeState.isTreeDead) Color(0xFF7D8568) else Color(0xFF558B2F)

        drawOval(
            color = farHillColor,
            topLeft = Offset(-w * 0.18f, h * 0.68f),
            size = Size(w * 0.78f, h * 0.36f),
        )
        drawOval(
            color = farHillColor.copy(alpha = 0.90f),
            topLeft = Offset(w * 0.44f, h * 0.70f),
            size = Size(w * 0.76f, h * 0.34f),
        )
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(nearMeadowTop, nearMeadowBottom),
                startY = h * 0.75f,
                endY = h,
            ),
            topLeft = Offset(-w * 0.20f, h * 0.76f),
            size = Size(w * 1.40f, h * 0.44f),
        )

        val cx = w * 0.50f
        val groundY = h * 0.865f
        val topPad = h * 0.07f
        val sidePad = w * 0.07f
        val availW = (w - sidePad * 2f).coerceAtLeast(16f)
        val availH = (groundY - topPad).coerceAtLeast(16f)

        // Soft ground shadow under roots
        drawOval(
            color = Color(0xFF2E4D1F).copy(alpha = 0.22f),
            topLeft = Offset(cx - w * 0.20f, groundY - h * 0.025f),
            size = Size(w * 0.40f, h * 0.055f),
        )

        // 3. Knowledge Tree (Lv 1..7 single PNG OR Lv 8..16 full 3-layer modular canopy + trunk)
        if (!isModularTree && legacyTreeBitmap != null) {
            val bmpW = legacyTreeBitmap.width.toFloat().coerceAtLeast(1f)
            val bmpH = legacyTreeBitmap.height.toFloat().coerceAtLeast(1f)
            val aspect = bmpW / bmpH
            // Keep seedlings naturally charming without over-stretching tiny sprouts
            val stageHeightRatio = when (safeLevel) {
                1 -> 0.56f
                2 -> 0.66f
                3 -> 0.74f
                4 -> 0.80f
                5 -> 0.85f
                6 -> 0.90f
                else -> 0.94f
            }
            val maxDrawH = availH * stageHeightRatio
            var drawH = maxDrawH
            var drawW = drawH * aspect
            if (drawW > availW) {
                drawW = availW
                drawH = drawW / aspect
            }
            val dstW = drawW.roundToInt().coerceAtLeast(1)
            val dstH = drawH.roundToInt().coerceAtLeast(1)
            val left = (cx - dstW * 0.5f).roundToInt()
            val top = (groundY - dstH + dstH * 0.04f).roundToInt()

            drawImage(
                image = legacyTreeBitmap,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dstW, dstH),
                colorFilter = legacyColorFilter,
                filterQuality = FilterQuality.Medium,
            )
        } else if (isModularTree && modularTrunkBitmap != null) {
            val trunkImgW = modularTrunkBitmap.width.toFloat().coerceAtLeast(1f)
            val trunkImgH = modularTrunkBitmap.height.toFloat().coerceAtLeast(1f)
            val trunkAspect = trunkImgW / trunkImgH
            val trunkWidthScale = ModularTreeCanopyConfig.modularTrunkWidthScaleForLevel(safeLevel)
            val clusterWidthStretch = 1f + (trunkWidthScale - 1f) * 0.65f

            // Compute exact normalized bounding box of trunk + all canopy clusters (relative to trunkH = 1f)
            var minX = -trunkAspect * trunkWidthScale * 0.5f
            var maxX = trunkAspect * trunkWidthScale * 0.5f
            var minY = 0f
            var maxY = 1f

            canopyRecipe.forEach { cluster ->
                val leafBmp = canopyBitmaps[cluster.resId] ?: return@forEach
                val leafAspect = leafBmp.width.toFloat() / leafBmp.height.toFloat().coerceAtLeast(1f)
                val cw = cluster.widthFrac * clusterWidthStretch
                val ch = cw / leafAspect.coerceAtLeast(0.2f)
                val ox = cluster.offsetXFrac * trunkWidthScale
                val oy = cluster.offsetYFrac
                minX = min(minX, ox - cw * 0.52f)
                maxX = max(maxX, ox + cw * 0.52f)
                minY = min(minY, oy - ch * 0.52f)
                maxY = max(maxY, oy + ch * 0.52f)
            }

            val spanX = (maxX - minX).coerceAtLeast(0.4f)
            val spanY = (maxY - minY).coerceAtLeast(0.6f)
            val trunkH = min(availW / spanX, availH / spanY).coerceAtLeast(12f)
            val trunkW = trunkH * trunkAspect * trunkWidthScale
            val centerShiftX = -((minX + maxX) * 0.5f) * trunkH
            val treeCenterX = cx + centerShiftX
            val trunkTopY = groundY - trunkH

            fun drawClusters(clusters: List<CanopyClusterPlacement>, filter: ColorFilter?) {
                clusters.forEach { cluster ->
                    val leafBmp = canopyBitmaps[cluster.resId] ?: return@forEach
                    val leafAspect = leafBmp.width.toFloat() / leafBmp.height.toFloat().coerceAtLeast(1f)
                    val dstW = (trunkH * cluster.widthFrac * clusterWidthStretch).roundToInt().coerceAtLeast(1)
                    val dstH = (dstW / leafAspect.coerceAtLeast(0.2f)).roundToInt().coerceAtLeast(1)
                    val centerX = treeCenterX + trunkH * cluster.offsetXFrac * trunkWidthScale
                    val centerY = trunkTopY + trunkH * cluster.offsetYFrac
                    withTransform({
                        translate(left = centerX, top = centerY)
                        if (cluster.rotationDeg != 0f) {
                            rotate(degrees = cluster.rotationDeg, pivot = Offset.Zero)
                        }
                        if (cluster.flipX) {
                            scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                        }
                    }) {
                        drawImage(
                            image = leafBmp,
                            dstOffset = IntOffset(-dstW / 2, -dstH / 2),
                            dstSize = IntSize(dstW, dstH),
                            colorFilter = filter,
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                }
            }

            // Layer 1: Back canopy depth
            drawClusters(backCanopyClusters, backCanopyFilter)

            // Layer 2: Bare woody trunk
            val dstTrunkW = trunkW.roundToInt().coerceAtLeast(1)
            val dstTrunkH = trunkH.roundToInt().coerceAtLeast(1)
            drawImage(
                image = modularTrunkBitmap,
                dstOffset = IntOffset((treeCenterX - dstTrunkW * 0.5f).roundToInt(), trunkTopY.roundToInt()),
                dstSize = IntSize(dstTrunkW, dstTrunkH),
                colorFilter = trunkFilter,
                filterQuality = FilterQuality.Medium,
            )

            // Optional climbing vine ribbon accent when unlocked/active
            if (treeState.helperVineActive && !treeState.isTreeDead) {
                val vineRibbon = Path().apply {
                    moveTo(treeCenterX - trunkW * 0.14f, groundY - trunkH * 0.08f)
                    cubicTo(
                        treeCenterX + trunkW * 0.16f,
                        groundY - trunkH * 0.22f,
                        treeCenterX - trunkW * 0.14f,
                        groundY - trunkH * 0.36f,
                        treeCenterX + trunkW * 0.10f,
                        groundY - trunkH * 0.48f,
                    )
                }
                drawPath(
                    path = vineRibbon,
                    color = Color(0xFF43A047),
                    style = Stroke(width = (trunkW * 0.055f).coerceIn(2f, 5f), cap = StrokeCap.Round),
                )
            }

            // Layer 3: Front canopy foliage
            drawClusters(frontCanopyClusters, frontCanopyFilter)
        }
    }
}

private fun DrawScope.drawCenteredSpritesheetCell(
    sheet: ImageBitmap,
    srcOffset: IntOffset,
    srcSize: IntSize,
    fillRatio: Float,
    flipHorizontally: Boolean,
    colorFilter: ColorFilter?,
) {
    val boxW = (size.width * fillRatio).coerceAtLeast(1f)
    val boxH = (size.height * fillRatio).coerceAtLeast(1f)
    val cellAspect = srcSize.width.toFloat() / srcSize.height.toFloat().coerceAtLeast(1f)
    val boxAspect = boxW / boxH
    val (drawW, drawH) = if (cellAspect >= boxAspect) {
        boxW to (boxW / cellAspect).coerceAtLeast(1f)
    } else {
        (boxH * cellAspect).coerceAtLeast(1f) to boxH
    }
    val dstW = drawW.roundToInt().coerceAtLeast(1)
    val dstH = drawH.roundToInt().coerceAtLeast(1)
    val dstLeft = (size.width * 0.5f - dstW * 0.5f).roundToInt()
    val dstTop = (size.height * 0.5f - dstH * 0.5f).roundToInt()

    val pivot = Offset(size.width * 0.5f, size.height * 0.5f)
    if (flipHorizontally) {
        withTransform({
            scale(scaleX = -1f, scaleY = 1f, pivot = pivot)
        }) {
            drawImage(
                image = sheet,
                srcOffset = srcOffset,
                srcSize = srcSize,
                dstOffset = IntOffset(dstLeft, dstTop),
                dstSize = IntSize(dstW, dstH),
                colorFilter = colorFilter,
                filterQuality = FilterQuality.Medium,
            )
        }
    } else {
        drawImage(
            image = sheet,
            srcOffset = srcOffset,
            srcSize = srcSize,
            dstOffset = IntOffset(dstLeft, dstTop),
            dstSize = IntSize(dstW, dstH),
            colorFilter = colorFilter,
            filterQuality = FilterQuality.Medium,
        )
    }
}

private fun DrawScope.drawPanoramaCloud(center: Offset, scale: Float) {
    val r = (18f * scale).coerceAtLeast(5f)
    val cloudColor = Color(0xFFFFFFFF).copy(alpha = 0.82f)
    drawCircle(color = cloudColor, radius = r * 1.0f, center = Offset(center.x - r * 0.9f, center.y + r * 0.1f))
    drawCircle(color = cloudColor, radius = r * 1.25f, center = Offset(center.x, center.y - r * 0.18f))
    drawCircle(color = cloudColor, radius = r * 0.95f, center = Offset(center.x + r * 0.95f, center.y + r * 0.12f))
}

private fun decodeJournalTreeBitmap(
    resources: Resources,
    @DrawableRes resId: Int,
    maxEdgePx: Int,
): ImageBitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(resources, resId, bounds)
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null
        var sample = 1
        while ((rawW / sample) > maxEdgePx || (rawH / sample) > maxEdgePx) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeResource(resources, resId, opts)?.asImageBitmap()
    }.getOrNull()
}
