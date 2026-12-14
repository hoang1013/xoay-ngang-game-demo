package com.example

import com.example.model.DepthLane
import com.example.model.EcosystemEngine
import com.example.model.EcosystemState
import com.example.model.RewardSparrowState
import com.example.model.SparrowPhase
import com.example.model.TreeCameraView
import com.example.model.TreeGeometryHelper
import com.example.model.safeCoerceIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Regression & stress tests for the Samsung SM-S918B empty-range crash:
 * `IllegalArgumentException: Cannot coerce value to an empty range: maximum -0.25397995 is less than minimum 0.16`
 * at `EcosystemEngine.pickNextSparrowHopTarget` (called from `stepPerchedSparrowRandomHops`).
 */
class EcosystemSparrowSafetyTest {

    private val allCameraZooms = listOf(3.5f, 2.2f, 1.6f, 1.2f, 0.95f, 0.65f)
    private val testedLevels = listOf(1, 3, 5, 8, 12, 16)

    @Test
    fun safeCoerceIn_neverThrowsOnInvertedOrNonFiniteBounds() {
        // Exact Samsung crash bounds: min = 0.16f, max = -0.25397995f
        val inverted = 0.10f.safeCoerceIn(0.16f, -0.25397995f)
        assertTrue(inverted.isFinite())
        assertEquals((0.16f + -0.25397995f) * 0.5f, inverted, 1e-5f)

        // Normal bounds behave identically to coerceIn
        assertEquals(0.5f, 0.5f.safeCoerceIn(0.1f, 0.9f), 1e-5f)
        assertEquals(0.1f, (-1f).safeCoerceIn(0.1f, 0.9f), 1e-5f)
        assertEquals(0.9f, 2f.safeCoerceIn(0.1f, 0.9f), 1e-5f)

        // Equal bounds
        assertEquals(0.42f, 0.9f.safeCoerceIn(0.42f, 0.42f), 1e-5f)

        // NaN / Infinity inputs
        assertTrue(Float.NaN.safeCoerceIn(0.16f, 0.84f).isFinite())
        assertTrue(Float.POSITIVE_INFINITY.safeCoerceIn(0.16f, 0.84f).isFinite())
        assertTrue(0.5f.safeCoerceIn(Float.NaN, 0.84f).isFinite())

        // Int overload with inverted bounds
        assertEquals(5, 10.safeCoerceIn(8, 2))
        assertEquals(3, 3.safeCoerceIn(1, 5))
    }

    @Test
    fun perchedSparrowRandomHops_allSixCameraZoomsAndTallCanopyLevels_neverThrow() {
        var uidCounter = 1L
        val nextUid = { uidCounter++ }

        for (zoom in allCameraZooms) {
            for (level in testedLevels) {
                val spec = TreeGeometryHelper.specForLevel(level)
                val canopyY = TreeGeometryHelper.canopyCenterYNorm(spec.stage, level)

                for (isGround in listOf(false, true)) {
                    val startX = if (isGround) 0.26f else 0.52f
                    val startY = if (isGround) DepthLane.FAR_BACK.groundY else canopyY
                    val initialSparrow = RewardSparrowState(
                        uid = nextUid(),
                        normX = startX,
                        normY = startY,
                        targetX = startX,
                        targetY = startY,
                        phase = SparrowPhase.PERCHED,
                        perchRemainingSec = 30.0f,
                        isGroundPerchedBehindTree = isGround,
                        hopStartX = startX,
                        hopStartY = startY,
                        hopTargetX = startX,
                        hopTargetY = startY,
                        hopPauseRemainingSec = 0.05f, // Immediately triggers hop bursts
                    )
                    var ecoState = EcosystemState(sparrow = initialSparrow)
                    val rng = Random(level * 1000 + (zoom * 100).toInt() + if (isGround) 7 else 3)

                    // Simulate 15 seconds (300 steps @ 50ms) so multiple hop bursts & cycles fire
                    repeat(300) {
                        val stepResult = EcosystemEngine.step(
                            current = ecoState,
                            treeLevel = level,
                            treeStage = spec.stage,
                            activeBugs = emptyList(),
                            dt = 0.05f,
                            isDuelActive = false,
                            cameraZoom = zoom,
                            treeCameraView = if (level >= 8) TreeCameraView.UPPER_CANOPY else TreeCameraView.LOWER_ROOT,
                            activeWorldScale = if (zoom >= 2.2f) zoom else 1f,
                            random = rng,
                            aspectRatio = 2.15f, // Ultra-wide Samsung landscape aspect ratio
                            nextUid = nextUid,
                        )
                        ecoState = stepResult.state
                        ecoState.sparrow?.let { sp ->
                            assertTrue("normX must be finite (zoom=$zoom, lv=$level, ground=$isGround)", sp.normX.isFinite())
                            assertTrue("normY must be finite (zoom=$zoom, lv=$level, ground=$isGround)", sp.normY.isFinite())
                            assertTrue("targetX must be finite", sp.targetX.isFinite())
                            assertTrue("targetY must be finite", sp.targetY.isFinite())
                        }
                    }
                }
            }
        }
    }

    @Test
    fun pickNextSparrowHopTarget_extremeTrunkAvoidanceAndNegativeCanopy_fallsBackSafely() {
        val rng = Random(42)

        // Case 1: Huge trunk margin (> 0.34f) makes leftMax < 0f and rightMin > 1f
        val (gx, gy, gDir) = EcosystemEngine.pickNextSparrowHopTarget(
            isGround = true,
            fromX = 0.50f,
            fromY = DepthLane.FAR_BACK.groundY,
            preferredDir = 1,
            isBurstStart = true,
            minBoundX = 0.45f,
            maxBoundX = 0.55f, // Narrower than 0.16f margin -> rawMinX > rawMaxX
            trunkHalfW = 0.52f, // Forces leftMax = -0.05f, rightMin = 1.05f
            canopyY = -0.60f,
            canopyRx = 0.25f,
            canopyRy = 0.20f,
            otherAnimals = emptyList(),
            random = rng,
        )
        assertTrue("Fallback ground X must be finite and within [0.16..0.84]", gx in 0.16f..0.84f)
        assertEquals(DepthLane.FAR_BACK.groundY, gy, 1e-5f)
        assertTrue(gDir == 1 || gDir == -1)

        // Case 2: Exact Samsung SM-S918B scenario — tall Lv 16 tree with negative WorldSpace canopyY
        val (cx, cy, cDir) = EcosystemEngine.pickNextSparrowHopTarget(
            isGround = false,
            fromX = 0.50f,
            fromY = -0.35f,
            preferredDir = -1,
            isBurstStart = true,
            minBoundX = 0.0f,
            maxBoundX = 1.0f,
            trunkHalfW = 0.14f,
            canopyY = -0.35f,
            canopyRx = 0.32f,
            canopyRy = 0.34f,
            otherAnimals = emptyList(),
            random = rng,
        )
        assertTrue("Canopy X must be finite and in screen range", cx in 0.16f..0.84f)
        assertTrue("Canopy Y must stay near negative WorldSpace canopyY", cy.isFinite() && cy < 0f)
        assertTrue(cDir == 1 || cDir == -1)
    }

    @Test
    fun treeGeometryHelpers_allLevelsAndExtremeViewports_neverThrowEmptyRange() {
        for (level in 1..16) {
            for (zoom in allCameraZooms) {
                for (aspect in listOf(0.45f, 1.2f, 1.78f, 2.4f)) {
                    val platforms = TreeGeometryHelper.treeMushroomPlatforms(
                        treeLevel = level,
                        aspectRatio = aspect,
                        cameraZoom = zoom,
                        screenHeightPx = 1080f,
                        density = 3.5f,
                    )
                    platforms.forEach { p ->
                        assertTrue(p.worldNormX.isFinite())
                        assertTrue(p.worldNormY.isFinite())
                    }
                    val (wx, wy) = TreeGeometryHelper.woodpeckerPerchAnchor(
                        level = level,
                        isLeftSide = level % 2 == 0,
                        slotIndex = level % 3,
                        viewportWidthOverHeight = aspect,
                        cameraZoom = zoom,
                    )
                    assertTrue(wx.isFinite() && wy.isFinite())
                }
            }
        }
    }
}
