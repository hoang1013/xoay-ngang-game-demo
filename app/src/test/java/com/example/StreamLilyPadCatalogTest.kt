package com.example

import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.stream.LILY_PAD_VARIANT_COUNT
import com.example.model.stream.StreamBankSide
import com.example.model.stream.StreamLilyPadCatalog
import com.example.model.stream.StreamLilyPadPlacer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StreamLilyPadCatalogTest {

    @Test
    fun catalog_hasFiveDistinctNonZeroLilyPadDrawables() {
        assertEquals(5, LILY_PAD_VARIANT_COUNT)
        assertEquals(5, StreamLilyPadCatalog.variantDrawableResIds.size)
        assertEquals(5, StreamLilyPadCatalog.variantDrawableResIds.distinct().size)
        assertTrue(StreamLilyPadCatalog.variantDrawableResIds.all { it != 0 })
    }

    @Test
    fun resolveVariantIndex_coversAllFiveShapesAcrossTenStreamLilyPads() {
        val pads = StreamMeadowGeometry.LILY_PADS
        assertEquals(10, pads.size)

        val usedVariants = pads.map { pad ->
            StreamLilyPadCatalog.resolveVariantIndex(pad.id, pad.hasLotusFlower)
        }.toSet()

        assertEquals(setOf(0, 1, 2, 3, 4), usedVariants)

        pads.forEach { pad ->
            val variant = StreamLilyPadCatalog.resolveVariantIndex(pad.id, pad.hasLotusFlower)
            if (pad.hasLotusFlower) {
                assertTrue("Flowering pad ${pad.id} should use lotus flower/bud variant", variant in setOf(2, 4))
            } else {
                assertTrue("Leaf pad ${pad.id} should use green leaf variant", variant in setOf(0, 1, 3))
            }
        }
    }

    @Test
    fun computeDisplayMetrics_scalesLargerNearBottomAndFitsSafelyWithinChannel() {
        val pads = StreamMeadowGeometry.LILY_PADS
        val minPadY = pads.minOf { it.normY }
        val maxPadY = pads.maxOf { it.normY }
        val density = 3.0f
        val viewW = 2400f
        val viewH = 1080f

        val farMetrics = StreamLilyPadCatalog.computeDisplayMetrics(
            pad = pads.first(),
            viewportWidthPx = viewW,
            viewportHeightPx = viewH,
            density = density,
            waterWidthNorm = StreamMeadowGeometry.streamWidth(StreamMeadowGeometry.streamProgressT(pads.first().normY)),
            minPadNormY = minPadY,
            maxPadNormY = maxPadY,
        )
        val midMetrics = StreamLilyPadCatalog.computeDisplayMetrics(
            pad = pads[5],
            viewportWidthPx = viewW,
            viewportHeightPx = viewH,
            density = density,
            waterWidthNorm = StreamMeadowGeometry.streamWidth(StreamMeadowGeometry.streamProgressT(pads[5].normY)),
            minPadNormY = minPadY,
            maxPadNormY = maxPadY,
        )
        val nearMetrics = StreamLilyPadCatalog.computeDisplayMetrics(
            pad = pads.last(),
            viewportWidthPx = viewW,
            viewportHeightPx = viewH,
            density = density,
            waterWidthNorm = StreamMeadowGeometry.streamWidth(StreamMeadowGeometry.streamProgressT(pads.last().normY)),
            minPadNormY = minPadY,
            maxPadNormY = maxPadY,
        )

        assertTrue("Near pad should be wider than mid pad", nearMetrics.widthPx > midMetrics.widthPx)
        assertTrue("Mid pad should be wider than far pad", midMetrics.widthPx > farMetrics.widthPx)
        val ratio = farMetrics.widthPx / nearMetrics.widthPx
        assertEquals("Farthest lily pad width must equal 1/6 of nearest pad width", 1f / 6f, ratio, 0.01f)
        assertTrue("Near pad width in dp (${nearMetrics.widthPx / density}) should be >= 65dp", nearMetrics.widthPx / density >= 65f)
    }

    @Test
    fun streamLilyPads_randomValidArrangementAvoidsAbnormalOverlapAndStaysInWater() {
        val seeds = listOf(11, 29, 73, 149, 2026)
        val layouts = seeds.map { seed ->
            StreamMeadowGeometry.generateRandomLilyPads(
                bankSide = StreamBankSide.LEFT,
                random = Random(seed),
            )
        }

        layouts.forEachIndexed { idx, pads ->
            assertEquals("Seed ${seeds[idx]} must generate 10 lily pads", 10, pads.size)
            assertFalse(
                "Seed ${seeds[idx]} lily pads must not have abnormal overlap",
                StreamLilyPadPlacer.hasAbnormalOverlap(pads, minEuclideanDist = 0.075f),
            )
            for (i in pads.indices) {
                val pad = pads[i]
                val x = pad.centerNormX()
                assertTrue(
                    "Pad ${pad.id} at ($x, ${pad.normY}) must sit inside open water",
                    StreamMeadowGeometry.isInWater(x, pad.normY, bankSide = StreamBankSide.LEFT),
                )
                for (j in i + 1 until pads.size) {
                    val other = pads[j]
                    val dist = kotlin.math.hypot(x - other.centerNormX(), pad.normY - other.normY)
                    assertTrue("Pads ${pad.id}-${other.id} spacing too tight: dist=$dist", dist >= 0.075f)
                }
            }
        }

        // Verify different seeds actually produce varied randomized layouts (not hardcoded fixed positions)
        val layoutA = layouts.first().map { it.centerNormX() }
        val layoutB = layouts.last().map { it.centerNormX() }
        val totalShift = layoutA.zip(layoutB).sumOf { (a, b) -> kotlin.math.abs(a - b).toDouble() }
        assertTrue("Random lily pad layouts must vary across seeds (totalShift=$totalShift)", totalShift > 0.25)
    }

    @Test
    fun safeCoerceInGuards_handleNonFiniteNegativeAndZeroWidthInputsWithoutCrash() {
        val pad = StreamMeadowGeometry.LILY_PADS[4]
        val safeMetrics = StreamLilyPadCatalog.computeDisplayMetrics(
            pad = pad,
            viewportWidthPx = Float.NaN,
            viewportHeightPx = -200f,
            density = Float.POSITIVE_INFINITY,
            waterWidthNorm = 0f,
        )
        assertTrue(safeMetrics.widthPx.isFinite() && safeMetrics.widthPx > 0f)
        assertTrue(safeMetrics.heightPx.isFinite() && safeMetrics.heightPx > 0f)
        assertTrue(safeMetrics.variantIndex in 0 until LILY_PAD_VARIANT_COUNT)

        // Negative and huge indices wrap cleanly into valid drawables
        assertEquals(StreamLilyPadCatalog.variantDrawableResIds[4], StreamLilyPadCatalog.drawableResIdForVariant(-1))
        assertEquals(StreamLilyPadCatalog.variantDrawableResIds[2], StreamLilyPadCatalog.drawableResIdForVariant(7))
    }
}
