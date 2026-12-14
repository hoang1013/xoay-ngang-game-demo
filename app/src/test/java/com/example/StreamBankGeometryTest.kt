package com.example

import com.example.model.ParentDifficultyMode
import com.example.model.scenes.STREAM_SCENE_HORIZON_Y
import com.example.model.scenes.StreamBitmapTerrainMask
import com.example.model.scenes.StreamFrogMode
import com.example.model.scenes.StreamMeadowEngine
import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.stream.StreamBankGeometry
import com.example.model.stream.StreamImageBounds
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StreamBankGeometryTest {

    @After
    fun tearDown() {
        StreamBitmapTerrainMask.resetForTesting()
    }

    @Test
    fun isSettledStreamViewport_rejectsMidPanOverviewZoomAndVerticalPan() {
        assertTrue(
            StreamBankGeometry.isSettledStreamViewport(
                isStreamSceneActive = true,
                horizontalOffsetFrac = 1.0f,
                overviewScale = 1.0f,
                cameraPanYFrac = 0f,
            ),
        )
        // Mid-pan at 0.95f must NOT overwrite streamImageBoundsNorm
        assertFalse(
            StreamBankGeometry.isSettledStreamViewport(
                isStreamSceneActive = true,
                horizontalOffsetFrac = 0.95f,
                overviewScale = 1.0f,
                cameraPanYFrac = 0f,
            ),
        )
        // Panorama / Scene Picker zoom-out must NOT overwrite bounds
        assertFalse(
            StreamBankGeometry.isSettledStreamViewport(
                isStreamSceneActive = true,
                horizontalOffsetFrac = 1.0f,
                overviewScale = 0.62f,
                cameraPanYFrac = 0f,
            ),
        )
        // Non-zero vertical pan or inactive scene or NaN must be rejected
        assertFalse(
            StreamBankGeometry.isSettledStreamViewport(
                isStreamSceneActive = true,
                horizontalOffsetFrac = 1.0f,
                overviewScale = 1.0f,
                cameraPanYFrac = 0.15f,
            ),
        )
        assertFalse(
            StreamBankGeometry.isSettledStreamViewport(
                isStreamSceneActive = false,
                horizontalOffsetFrac = 1.0f,
                overviewScale = 1.0f,
                cameraPanYFrac = 0f,
            ),
        )
        assertFalse(
            StreamBankGeometry.isSettledStreamViewport(
                isStreamSceneActive = true,
                horizontalOffsetFrac = Float.NaN,
                overviewScale = 1.0f,
                cameraPanYFrac = 0f,
            ),
        )
    }

    @Test
    fun bankRangeAndWaterClamping_handlesInvertedNarrowAndNonFiniteBoundsWithSafeCoerceIn() {
        // Inverted bank range (e.g. narrow lower-right bank where cliff + margin > HUD cap) must return null
        assertNull(StreamBankGeometry.clampBankRangeOrNull(rawMinX = 0.91f, rawMaxX = 0.82f, minRequiredWidth = 0.010f))
        // Too-narrow bank must return null instead of collapsing into a bogus point
        assertNull(StreamBankGeometry.clampBankRangeOrNull(rawMinX = 0.20f, rawMaxX = 0.205f, minRequiredWidth = 0.010f))
        // Non-finite inputs must return null
        assertNull(StreamBankGeometry.clampBankRangeOrNull(rawMinX = Float.NaN, rawMaxX = 0.50f))
        assertNull(StreamBankGeometry.clampBankRangeOrNull(rawMinX = 0.10f, rawMaxX = Float.POSITIVE_INFINITY))

        // Valid bank range clamps cleanly into [0f..1f]
        val valid = StreamBankGeometry.clampBankRangeOrNull(rawMinX = -0.05f, rawMaxX = 0.35f, minRequiredWidth = 0.010f)
        assertNotNull(valid)
        assertEquals(0f, valid!!.start, 1e-5f)
        assertEquals(0.35f, valid.endInclusive, 1e-5f)

        // safeWaterClampedX with inverted left > right and narrow channel where inset overlaps center
        val invertedWaterX = StreamBankGeometry.safeWaterClampedX(
            rawX = 0.90f,
            leftBank = 0.62f,
            rightBank = 0.38f,
            insetMargin = 0.02f,
        )
        assertTrue(invertedWaterX.isFinite())
        assertTrue(invertedWaterX in 0.38f..0.62f)

        val narrowChannelX = StreamBankGeometry.safeWaterClampedX(
            rawX = 0.10f,
            leftBank = 0.48f,
            rightBank = 0.52f,
            insetMargin = 0.045f,
        )
        assertEquals(0.50f, narrowChannelX, 1e-5f)

        val nanWaterX = StreamBankGeometry.safeWaterClampedX(
            rawX = Float.NaN,
            leftBank = 0.30f,
            rightBank = 0.70f,
            insetMargin = 0.02f,
        )
        assertTrue(nanWaterX.isFinite())
        assertTrue(nanWaterX in 0.32f..0.68f)

        // textureSpanToScreenSpanX normalizes inverted minU > maxU and maps cleanly into bounds
        val offsetBounds = StreamImageBounds(left = 0.05f, top = 0.22f, right = 0.95f, bottom = 1.0f)
        val (lScreen, rScreen) = StreamBankGeometry.textureSpanToScreenSpanX(
            rawMinU = 0.70f,
            rawMaxU = 0.30f,
            bounds = offsetBounds,
        )
        assertTrue("Screen left ($lScreen) must be <= right ($rScreen)", lScreen <= rScreen)
        assertEquals(0.05f + 0.30f * 0.90f, lScreen, 1e-4f)
        assertEquals(0.05f + 0.70f * 0.90f, rScreen, 1e-4f)

        // footOverhangPastBankFraction handles inverted banks and NaN without throwing
        val overhang = StreamBankGeometry.footOverhangPastBankFraction(
            normX = 0.35f,
            normY = 0.55f,
            meadowTopY = STREAM_SCENE_HORIZON_Y,
            leftBank = 0.65f,
            rightBank = 0.35f,
            footHalfWidthNorm = 0.025f,
        )
        assertEquals(0.50f, overhang, 1e-4f)
        assertEquals(
            0f,
            StreamBankGeometry.footOverhangPastBankFraction(
                normX = Float.NaN,
                normY = 0.55f,
                meadowTopY = STREAM_SCENE_HORIZON_Y,
                leftBank = 0.30f,
                rightBank = 0.70f,
                footHalfWidthNorm = 0.025f,
            ),
            1e-5f,
        )
    }

    @Test
    fun frogFootProbe_alignsBottomCenterAndScalesForLandscapeAspectRatios() {
        val depthScale = StreamMeadowGeometry.axisDepthScale(6)
        val probe16x9 = StreamBankGeometry.buildFrogFootProbe(
            normX = 0.18f,
            normY = 0.62f,
            axisDepthScale = depthScale,
            isLarge = false,
            aspectRatio = 16f / 9f,
        )
        val probe20x9 = StreamBankGeometry.buildFrogFootProbe(
            normX = 0.18f,
            normY = 0.62f,
            axisDepthScale = depthScale,
            isLarge = false,
            aspectRatio = 20f / 9f,
        )

        // BOTTOM_CENTER alignment: footNormY MUST equal normY, bellyNormY MUST sit ABOVE footNormY
        assertEquals(0.62f, probe16x9.footNormY, 1e-5f)
        assertTrue("Belly probe (${probe16x9.bellyNormY}) must be above foot (${probe16x9.footNormY})", probe16x9.bellyNormY < probe16x9.footNormY)
        // Wider 20:9 landscape screen must yield narrower normalized half-width than 16:9
        assertTrue(probe20x9.halfWidthNorm < probe16x9.halfWidthNorm)
        assertTrue(probe20x9.spanHalfWidthNorm < probe16x9.spanHalfWidthNorm)
        // Non-finite aspectRatio falls back cleanly
        val probeNanAspect = StreamBankGeometry.buildFrogFootProbe(
            normX = 0.18f,
            normY = 0.62f,
            axisDepthScale = depthScale,
            isLarge = true,
            aspectRatio = Float.NaN,
        )
        assertTrue(probeNanAspect.halfWidthNorm.isFinite() && probeNanAspect.halfWidthNorm > 0f)
    }

    @Test
    fun buildRawMaskGrid_crossChecksBackgroundAlphaAndPreservesCoveAndBottomMouth() {
        val grassGreenArgb = (0xFF shl 24) or (40 shl 16) or (220 shl 8) or 30
        val transparentArgb = 0x00000000

        // Synthetic 160x80 mask where:
        // - Left bank: u < 0.34, with an intentional bug strip (0.34..0.39) painted green in mask
        //   even though background is transparent water (simulating 1248x450 vs 3744x1503 mismatch).
        // - Right bank: u > 0.66 for v < 0.85, and exits off-screen for v >= 0.85 (wide lower river mouth).
        val raw = StreamBankGeometry.buildRawMaskGrid(
            srcWidth = 160,
            srcHeight = 80,
            sampleMaskArgb = { px, py ->
                val u = (px + 0.5f) / 160f
                val v = (py + 0.5f) / 80f
                when {
                    u < 0.39f -> grassGreenArgb
                    v < 0.85f && u > 0.66f -> grassGreenArgb
                    else -> transparentArgb
                }
            },
            bgWidth = 160,
            bgHeight = 80,
            sampleBgAlpha = { px, py ->
                val u = (px + 0.5f) / 160f
                val v = (py + 0.5f) / 80f
                val isBgLand = u < 0.34f || (v < 0.85f && u > 0.66f)
                if (isBgLand) 255 else 0
            },
        )

        // Mid-row water channel MUST begin around 0.34 (background alpha), NOT 0.39 (drifted mask grass)
        val midBounds = StreamBankGeometry.waterBoundsAtV(raw, 0.50f)
        assertNotNull(midBounds)
        assertTrue("Left shoreline (${midBounds!!.first}) must follow BG alpha (~0.34), not drifted mask (0.39)", midBounds.first < 0.36f)
        assertTrue("Right shoreline (${midBounds.second}) must be ~0.66", midBounds.second in 0.64f..0.68f)

        // Bottom row (v = 0.92) where right bank exited frame MUST still have continuous water to right edge
        val bottomBounds = StreamBankGeometry.waterBoundsAtV(raw, 0.92f)
        assertNotNull(bottomBounds)
        assertTrue("Bottom river mouth must reach near right edge (${bottomBounds!!.second})", bottomBounds.second > 0.90f)

        // Verify eroded grass NEVER overlaps the drifted background-water band (u in 0.34..0.39)
        StreamBitmapTerrainMask.installRawMaskForTesting(raw, StreamImageBounds.DEFAULT)
        assertFalse(
            "Background-water strip (0.36, 0.60) must NEVER be recognized as safe grass",
            StreamBitmapTerrainMask.isSafeGrass(0.36f, 0.60f),
        )
        assertTrue(
            "Interior left bank (0.16, 0.60) must be recognized as safe left grass",
            StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                normX = 0.16f,
                normY = 0.60f,
                axisIndex = 6,
                isLarge = false,
                requiredLeftBank = true,
                aspectRatio = 20f / 9f,
            ),
        )
        assertTrue(
            "Interior right bank (0.80, 0.55) must be recognized as safe right grass",
            StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                normX = 0.80f,
                normY = 0.55f,
                axisIndex = 5,
                isLarge = false,
                requiredLeftBank = false,
                aspectRatio = 20f / 9f,
            ),
        )
    }

    @Test
    fun streamMeadowEngine_allDifficultiesLevelsAndLandscapeAspectsKeepFrogsOnValidBanks() {
        val difficulties = listOf(
            ParentDifficultyMode.GENTLE,
            ParentDifficultyMode.DEFAULT,
            ParentDifficultyMode.SUPER,
        )
        // Covers satellite unlock and all zoom brackets from Lv 4 through Lv 16
        val levels = listOf(4, 6, 8, 10, 12, 16)
        val aspects = listOf(16f / 9f, 20f / 9f)
        val rng = Random(2026)
        var uid = 500_000L

        for (mode in difficulties) {
            for (level in levels) {
                for (aspect in aspects) {
                    var state = StreamMeadowEngine.buildRound(
                        parentMode = mode,
                        treeLevel = level,
                        roundNumber = 3,
                        startUid = ++uid,
                        random = rng,
                        aspectRatio = aspect,
                    )
                    repeat(25) {
                        state = StreamMeadowEngine.stepWithEvents(
                            state = state,
                            dt = 0.04f,
                            nextUid = { ++uid },
                            parentMode = mode,
                            treeLevel = level,
                            random = rng,
                            aspectRatio = aspect,
                        ).nextState
                    }
                    state.frogs.forEach { frog ->
                        assertTrue("Frog X must be finite", frog.normX.isFinite())
                        assertTrue("Frog Y must be finite", frog.normY.isFinite())
                        when (frog.mode) {
                            StreamFrogMode.IDLE_GRASS -> {
                                assertFalse(
                                    "Grass frog must stay out of water (mode=$mode, lv=$level, ar=$aspect, x=${frog.normX}, y=${frog.normY})",
                                    StreamMeadowGeometry.isInWater(frog.normX, frog.normY),
                                )
                            }
                            StreamFrogMode.SWIMMING -> {
                                assertTrue(
                                    "Swimming frog must stay inside water (mode=$mode, lv=$level, ar=$aspect, x=${frog.normX}, y=${frog.normY})",
                                    StreamMeadowGeometry.isInWater(frog.normX, frog.normY),
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}
