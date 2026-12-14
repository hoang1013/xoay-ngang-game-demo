package com.example

import com.example.model.SpeciesId
import com.example.model.TreeNestKind
import com.example.model.insect.InsectCanvasController
import com.example.model.insect.InsectSpriteCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsectSpriteControllerTest {

    @Test
    fun catalog_registersBatchOneAndTwoFlyingInsectsAndLeavesNonInsectsNull() {
        val butterfly = InsectSpriteCatalog.specFor(SpeciesId.BUTTERFLY)
        val ladybug = InsectSpriteCatalog.specFor(SpeciesId.LADYBUG)
        val honeyBee = InsectSpriteCatalog.specFor(SpeciesId.HONEY_BEE)
        val firefly = InsectSpriteCatalog.specFor(SpeciesId.FIREFLY)
        val dragonfly = InsectSpriteCatalog.specFor(SpeciesId.DRAGONFLY)

        assertNotNull(butterfly)
        assertNotNull(ladybug)
        assertNotNull(honeyBee)
        assertNotNull(firefly)
        assertNotNull(dragonfly)

        assertEquals(2, butterfly!!.columns)
        assertEquals(2, butterfly.rows)
        assertEquals(4, butterfly.totalFrames)

        assertEquals(2, ladybug!!.columns)
        assertEquals(2, ladybug.rows)
        assertEquals(4, ladybug.totalFrames)
        assertEquals(0, ladybug.perchedFrameIndex)
        assertEquals(1, ladybug.flightStartFrame)
        assertEquals(3, ladybug.flightEndFrame)

        assertEquals(2, honeyBee!!.columns)
        assertEquals(2, honeyBee.rows)
        assertEquals(4, honeyBee.totalFrames)
        assertEquals(3, honeyBee.perchedFrameIndex)
        assertEquals(0, honeyBee.flightStartFrame)
        assertEquals(3, honeyBee.flightEndFrame)

        assertEquals(2, firefly!!.columns)
        assertEquals(2, firefly.rows)
        assertEquals(4, firefly.totalFrames)
        assertEquals(3, firefly.perchedFrameIndex)
        assertNotNull(firefly.lanternAnchorNormX)
        assertNotNull(firefly.lanternAnchorNormY)

        assertEquals(2, dragonfly!!.columns)
        assertEquals(2, dragonfly.rows)
        assertEquals(4, dragonfly.totalFrames)
        assertEquals(0, dragonfly.perchedFrameIndex)
        assertEquals(0, dragonfly.flightStartFrame)
        assertEquals(2, dragonfly.flightEndFrame)

        val caterpillar = InsectSpriteCatalog.specFor(SpeciesId.CATERPILLAR)
        assertNotNull(caterpillar)
        assertEquals(2, caterpillar!!.columns)
        assertEquals(2, caterpillar.rows)
        assertEquals(4, caterpillar.totalFrames)
        assertEquals(0, caterpillar.perchedFrameIndex)
        assertEquals(false, caterpillar.pingPong)
        assertEquals(false, caterpillar.enableFlightBob)
        assertTrue(InsectSpriteCatalog.cocoonDrawableResId != 0)

        // Non-insect species remain unaffected
        assertNull(InsectSpriteCatalog.specFor(SpeciesId.SPARROW))
        assertNull(InsectSpriteCatalog.specFor(SpeciesId.SMALL_FROG))
    }

    @Test
    fun resolveFrameIndex_caterpillarCrawlsForwardLoop0To3WithoutPingPong() {
        val caterpillar = InsectSpriteCatalog.specFor(SpeciesId.CATERPILLAR)!!
        val crawlFrames = listOf(0.05f, 0.30f, 0.55f, 0.85f).map { p ->
            InsectCanvasController.resolveFrameIndex(caterpillar, phase = p, isPerched = false, animate = true)
        }
        assertEquals(listOf(0, 1, 2, 3), crawlFrames)

        // Static / resting caterpillar stays calmly stretched on frame 0
        assertEquals(0, InsectCanvasController.resolveFrameIndex(caterpillar, phase = 0.6f, isPerched = true, animate = true))
        assertEquals(0, InsectCanvasController.resolveFrameIndex(caterpillar, phase = 0.6f, isPerched = false, animate = false))

        // Non-finite phase clamps safely inside 0..3
        val safeNan = InsectCanvasController.resolveFrameIndex(caterpillar, phase = Float.NaN, isPerched = false, animate = true)
        assertTrue(safeNan in 0..3)
    }

    @Test
    fun nestDrawableResId_registersButterflyEggsAndClampsLevelSafely() {
        val eggsRes = InsectSpriteCatalog.nestDrawableResId(TreeNestKind.BUTTERFLY_EGGS, level = 1)
        assertNotNull(eggsRes)
        assertTrue(eggsRes!! != 0)

        // Out-of-range nest levels clamp cleanly without throwing
        assertEquals(eggsRes, InsectSpriteCatalog.nestDrawableResId(TreeNestKind.BUTTERFLY_EGGS, level = -5))
        assertEquals(eggsRes, InsectSpriteCatalog.nestDrawableResId(TreeNestKind.BUTTERFLY_EGGS, level = 99))
        assertNull(InsectSpriteCatalog.nestDrawableResId(TreeNestKind.ANT_NEST, level = 1))
        assertNull(InsectSpriteCatalog.nestDrawableResId(TreeNestKind.BEEHIVE, level = 3))
    }

    @Test
    fun resolveFrameIndex_batchTwoFlyingAndPerchedPosesStayWithinBounds() {
        val bee = InsectSpriteCatalog.specFor(SpeciesId.HONEY_BEE)!!
        val firefly = InsectSpriteCatalog.specFor(SpeciesId.FIREFLY)!!
        val dragonfly = InsectSpriteCatalog.specFor(SpeciesId.DRAGONFLY)!!

        // Honey bee & firefly fold wings gently at frame 3 when perched, flap 0..3 when flying
        assertEquals(3, InsectCanvasController.resolveFrameIndex(bee, phase = 0.2f, isPerched = true, animate = true))
        assertEquals(3, InsectCanvasController.resolveFrameIndex(firefly, phase = 0.6f, isPerched = true, animate = true))
        assertEquals(0, InsectCanvasController.resolveFrameIndex(bee, phase = 0.0f, isPerched = false, animate = true))
        assertEquals(3, InsectCanvasController.resolveFrameIndex(bee, phase = 0.5f, isPerched = false, animate = true))

        // Dragonfly locks open-wing frame 0 when perched/static and beats smoothly in 0..2 while flying
        assertEquals(0, InsectCanvasController.resolveFrameIndex(dragonfly, phase = 0.5f, isPerched = true, animate = true))
        assertEquals(0, InsectCanvasController.resolveFrameIndex(dragonfly, phase = 0.5f, isPerched = false, animate = false))
        val dragonflyFlight = listOf(0.0f, 0.25f, 0.5f, 0.75f, 1.0f).map { p ->
            InsectCanvasController.resolveFrameIndex(dragonfly, phase = p, isPerched = false, animate = true)
        }
        assertEquals(listOf(0, 1, 2, 1, 0), dragonflyFlight)
        assertTrue(dragonflyFlight.all { it in 0..2 })
    }

    @Test
    fun computeAnchorLocalOffsetPx_mirrorsHorizontallyAndClampsNonFiniteInputs() {
        val firefly = InsectSpriteCatalog.specFor(SpeciesId.FIREFLY)!!
        val (leftDx, leftDy) = InsectCanvasController.computeAnchorLocalOffsetPx(
            boxSizePx = 100f,
            anchorNormX = firefly.lanternAnchorNormX!!,
            anchorNormY = firefly.lanternAnchorNormY!!,
            fillRatio = firefly.contentFillRatio,
            flipHorizontal = false,
        )
        val (rightDx, rightDy) = InsectCanvasController.computeAnchorLocalOffsetPx(
            boxSizePx = 100f,
            anchorNormX = firefly.lanternAnchorNormX!!,
            anchorNormY = firefly.lanternAnchorNormY!!,
            fillRatio = firefly.contentFillRatio,
            flipHorizontal = true,
        )
        // Left-facing firefly has lantern tail on the right (+dx) and slightly below center (+dy)
        assertTrue(leftDx > 0f && leftDy > 0f)
        // Facing right mirrors dx cleanly while keeping dy identical
        assertEquals(-leftDx, rightDx, 0.001f)
        assertEquals(leftDy, rightDy, 0.001f)

        // NaN / Infinity / negative sizes never throw or produce NaN
        val (nanDx, nanDy) = InsectCanvasController.computeAnchorLocalOffsetPx(
            boxSizePx = Float.NaN,
            anchorNormX = Float.POSITIVE_INFINITY,
            anchorNormY = -5f,
            fillRatio = Float.NaN,
            flipHorizontal = false,
        )
        assertTrue(nanDx.isFinite() && nanDy.isFinite())
        assertEquals(0f, nanDx, 0.001f)
        assertEquals(0f, nanDy, 0.001f)
    }

    @Test
    fun resolveFrameIndex_ladybugClosesShellsWhenPerchedAndFlapsInnerWings1To3InFlight() {
        val ladybug = InsectSpriteCatalog.specFor(SpeciesId.LADYBUG)!!

        // Perched on tree (or static preview) MUST stay locked on frame 0 (closed red shells, hidden inner wings)
        assertEquals(0, InsectCanvasController.resolveFrameIndex(ladybug, phase = 0.0f, isPerched = true, animate = true))
        assertEquals(0, InsectCanvasController.resolveFrameIndex(ladybug, phase = 0.5f, isPerched = true, animate = true))
        assertEquals(0, InsectCanvasController.resolveFrameIndex(ladybug, phase = 0.7f, isPerched = false, animate = false))

        // Flying MUST cycle strictly within frames 1..3 (fixed wide-open red shells, flapping inner wings)
        val flightFrames = listOf(0.0f, 0.25f, 0.5f, 0.75f, 1.0f).map { p ->
            InsectCanvasController.resolveFrameIndex(ladybug, phase = p, isPerched = false, animate = true)
        }
        assertEquals(listOf(1, 2, 3, 2, 1), flightFrames)
        assertTrue(flightFrames.all { it in 1..3 })

        // Inverted flightStartFrame > flightEndFrame and NaN phase never throw (safeCoerceIn)
        val invertedSpec = ladybug.copy(flightStartFrame = 3, flightEndFrame = 1)
        val resolved = InsectCanvasController.resolveFrameIndex(invertedSpec, phase = Float.NaN, isPerched = false, animate = true)
        assertTrue(resolved in 1..3)
    }

    @Test
    fun frameIndexFromPhase_handlesPingPongLoopAndOutOfRangeSafely() {
        // Ping-pong 4 frames: 0 -> 1 -> 2 -> 3 -> 2 -> 1 -> 0
        assertEquals(0, InsectCanvasController.frameIndexFromPhase(0.0f, totalFrames = 4, pingPong = true))
        assertEquals(3, InsectCanvasController.frameIndexFromPhase(0.5f, totalFrames = 4, pingPong = true))
        assertEquals(0, InsectCanvasController.frameIndexFromPhase(1.0f, totalFrames = 4, pingPong = true))

        // Out-of-range, negative, NaN, Infinity never throw
        assertEquals(0, InsectCanvasController.frameIndexFromPhase(-2.5f, totalFrames = 4, pingPong = true))
        assertEquals(0, InsectCanvasController.frameIndexFromPhase(3.5f, totalFrames = 4, pingPong = true))
        val nanFrame = InsectCanvasController.frameIndexFromPhase(Float.NaN, totalFrames = 4, pingPong = true)
        assertTrue(nanFrame in 0..3)
        val infFrame = InsectCanvasController.frameIndexFromPhase(Float.POSITIVE_INFINITY, totalFrames = 4, pingPong = false)
        assertTrue(infFrame in 0..3)

        // Degenerate totalFrames <= 0 returns 0
        assertEquals(0, InsectCanvasController.frameIndexFromPhase(0.4f, totalFrames = 0, pingPong = true))
        assertEquals(0, InsectCanvasController.frameIndexFromPhase(0.4f, totalFrames = -3, pingPong = false))
    }

    @Test
    fun frameIndexAtTime_cyclesSmoothlyAndGuardsInvalidInputs() {
        val pingPongSeq = (0..6).map { step ->
            InsectCanvasController.frameIndexAtTime(
                elapsedSec = step * 0.125f + 0.01f,
                fps = 8f,
                totalFrames = 4,
                pingPong = true,
            )
        }
        assertEquals(listOf(0, 1, 2, 3, 2, 1, 0), pingPongSeq)

        assertEquals(0, InsectCanvasController.frameIndexAtTime(-5f, fps = 8f, totalFrames = 4))
        assertEquals(0, InsectCanvasController.frameIndexAtTime(Float.NaN, fps = Float.NaN, totalFrames = 4))
        assertTrue(InsectCanvasController.frameIndexAtTime(12.3f, fps = -10f, totalFrames = 4) in 0..3)
    }

    @Test
    fun computeFrameSourceRect_slicesUniform2x2GridWithoutBleedingOrCrash() {
        val f0 = InsectCanvasController.computeFrameSourceRect(0, sheetWidthPx = 512, sheetHeightPx = 512, columns = 2, rows = 2)
        val f1 = InsectCanvasController.computeFrameSourceRect(1, sheetWidthPx = 512, sheetHeightPx = 512, columns = 2, rows = 2)
        val f2 = InsectCanvasController.computeFrameSourceRect(2, sheetWidthPx = 512, sheetHeightPx = 512, columns = 2, rows = 2)
        val f3 = InsectCanvasController.computeFrameSourceRect(3, sheetWidthPx = 512, sheetHeightPx = 512, columns = 2, rows = 2)

        assertEquals(0, f0.x); assertEquals(0, f0.y); assertEquals(256, f0.width); assertEquals(256, f0.height)
        assertEquals(256, f1.x); assertEquals(0, f1.y); assertEquals(256, f1.width); assertEquals(256, f1.height)
        assertEquals(0, f2.x); assertEquals(256, f2.y); assertEquals(256, f2.width); assertEquals(256, f2.height)
        assertEquals(256, f3.x); assertEquals(256, f3.y); assertEquals(256, f3.width); assertEquals(256, f3.height)

        // Out-of-bounds frame indices clamp safely inside [0..3]
        assertEquals(f0, InsectCanvasController.computeFrameSourceRect(-9, 512, 512, 2, 2))
        assertEquals(f3, InsectCanvasController.computeFrameSourceRect(99, 512, 512, 2, 2))

        // Degenerate zero/negative dimensions never throw
        val tiny = InsectCanvasController.computeFrameSourceRect(2, sheetWidthPx = 0, sheetHeightPx = -10, columns = 0, rows = -2)
        assertTrue(tiny.width >= 1 && tiny.height >= 1 && tiny.x >= 0 && tiny.y >= 0)
    }

    @Test
    fun computeCenteredDstRect_preservesAspectRatioAndClampsDegenerateSizes() {
        val dst = InsectCanvasController.computeCenteredDstRect(
            canvasWidthPx = 100f,
            canvasHeightPx = 100f,
            cellWidthPx = 256,
            cellHeightPx = 256,
            fillRatio = 0.94f,
        )
        assertEquals(94, dst.width)
        assertEquals(94, dst.height)
        assertEquals(3, dst.x)
        assertEquals(3, dst.y)

        // Non-finite / zero canvas sizes never throw
        val safeNan = InsectCanvasController.computeCenteredDstRect(
            canvasWidthPx = Float.NaN,
            canvasHeightPx = -50f,
            cellWidthPx = 0,
            cellHeightPx = 0,
            fillRatio = Float.POSITIVE_INFINITY,
        )
        assertTrue(safeNan.width >= 1 && safeNan.height >= 1)
    }
}
