package com.example

import com.example.model.KnowledgeCatalog
import com.example.model.chameleon.ChameleonAnimationEngine
import com.example.model.chameleon.ChameleonColorMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChameleonAnimationEngineTest {

    @Test
    fun defaultMode_isLeafGreenAndCatalogIncludesInvisibleMode() {
        assertEquals(ChameleonColorMode.LEAF_GREEN, ChameleonAnimationEngine.modeForIndex(0))
        assertEquals("Màu xanh lá", KnowledgeCatalog.colorNamesVi.first())
        assertEquals(ChameleonColorMode.entries.size, KnowledgeCatalog.colorNamesVi.size)
        assertTrue(KnowledgeCatalog.colorNamesVi.contains("Tàng hình"))
        assertTrue(ChameleonAnimationEngine.bodyDrawableResId != 0)
        assertTrue(ChameleonAnimationEngine.eyesDrawableResId != 0)
    }

    @Test
    fun modeForIndex_wrapsNegativeAndLargeIndicesSafely() {
        assertEquals(ChameleonColorMode.INVISIBLE_EYES_ONLY, ChameleonAnimationEngine.modeForIndex(-1))
        assertEquals(ChameleonColorMode.LEAF_GREEN, ChameleonAnimationEngine.modeForIndex(6))
        assertEquals(ChameleonColorMode.CRIMSON_RED, ChameleonAnimationEngine.modeForIndex(7))
        assertEquals(ChameleonColorMode.INVISIBLE_EYES_ONLY, ChameleonAnimationEngine.modeForIndex(5))
    }

    @Test
    fun resolveVisualState_invisibleModeHidesBodyAndShowsOnlyTwoBlinkingEyes() {
        val invisIndex = ChameleonColorMode.INVISIBLE_EYES_ONLY.colorIndex
        val phases = listOf(0.05f, 0.185f, 0.35f, 0.625f, 0.80f, 0.90f)
        val states = phases.map { p ->
            ChameleonAnimationEngine.resolveVisualState(
                colorIndex = invisIndex,
                cyclePhase = p,
                animate = true,
                isGrayMasked = false,
            )
        }

        // Body MUST be completely invisible (0f), eyes MUST remain fully visible (1f)
        assertTrue(states.all { it.bodyAlpha == 0f })
        assertTrue(states.all { it.eyesAlpha == 1f })
        // Never sticks tongue out while invisible; only eyes glance between frames 0 and 1
        assertTrue(states.all { it.frameIndex in 0..1 && !it.isTongueOut })
        assertTrue(states.any { it.frameIndex == 1 })
        // Blinks smoothly during blink windows (0.16..0.21 and 0.60..0.65)
        assertTrue(states[1].eyeBlinkScaleY < 0.25f)
        assertTrue(states[3].eyeBlinkScaleY < 0.25f)
        assertEquals(1f, states[0].eyeBlinkScaleY, 0.001f)
    }

    @Test
    fun resolveVisualState_visibleModesCycleLivingFramesIncludingTongueFlick() {
        val calm = ChameleonAnimationEngine.resolveVisualState(0, cyclePhase = 0.10f)
        val glance = ChameleonAnimationEngine.resolveVisualState(1, cyclePhase = 0.35f)
        val curl = ChameleonAnimationEngine.resolveVisualState(2, cyclePhase = 0.55f)
        val tongue = ChameleonAnimationEngine.resolveVisualState(3, cyclePhase = 0.88f)

        assertEquals(0, calm.frameIndex)
        assertEquals(1, glance.frameIndex)
        assertEquals(2, curl.frameIndex)
        assertEquals(3, tongue.frameIndex)
        assertTrue(tongue.isTongueOut)
        assertFalse(calm.isTongueOut)
        assertEquals(1f, tongue.bodyAlpha, 0.001f)
        assertEquals(1f, tongue.eyesAlpha, 0.001f)
    }

    @Test
    fun resolveVisualState_grayMaskKeepsSilhouetteVisibleAndGuardsNonFinitePhase() {
        val masked = ChameleonAnimationEngine.resolveVisualState(
            colorIndex = ChameleonColorMode.INVISIBLE_EYES_ONLY.colorIndex,
            cyclePhase = Float.NaN,
            animate = true,
            isGrayMasked = true,
        )
        assertEquals(0, masked.frameIndex)
        assertEquals(1f, masked.bodyAlpha, 0.001f)

        val nanInvisible = ChameleonAnimationEngine.resolveVisualState(
            colorIndex = ChameleonColorMode.INVISIBLE_EYES_ONLY.colorIndex,
            cyclePhase = Float.POSITIVE_INFINITY,
            animate = true,
            isGrayMasked = false,
        )
        assertTrue(nanInvisible.frameIndex in 0..1)
        assertEquals(0f, nanInvisible.bodyAlpha, 0.001f)
        assertEquals(1f, nanInvisible.eyesAlpha, 0.001f)
    }

    @Test
    fun computeBlinkScaleY_handlesInvertedWindowsAndNonFiniteInputsSafely() {
        val inverted = ChameleonAnimationEngine.computeBlinkScaleY(
            phase = 0.50f,
            windows = listOf(0.60f to 0.40f),
        )
        assertTrue(inverted in 0.08f..0.12f)

        val nanPhase = ChameleonAnimationEngine.computeBlinkScaleY(
            phase = Float.NaN,
            windows = listOf(0.10f to 0.20f),
        )
        assertEquals(1f, nanPhase, 0.001f)
    }

    @Test
    fun buildHueSaturationMatrix_preservesIdentityAtZeroAndClampsNonFiniteValues() {
        val identity = ChameleonAnimationEngine.buildHueSaturationMatrix(hueDeg = 0f, saturation = 1f)
        assertEquals(20, identity.size)
        assertEquals(1f, identity[0], 0.0001f)
        assertEquals(1f, identity[6], 0.0001f)
        assertEquals(1f, identity[12], 0.0001f)
        assertEquals(1f, identity[18], 0.0001f)

        // NaN / Infinity inputs never produce NaN matrix entries
        val safeMatrix = ChameleonAnimationEngine.buildHueSaturationMatrix(
            hueDeg = Float.NaN,
            saturation = Float.POSITIVE_INFINITY,
        )
        assertEquals(20, safeMatrix.size)
        assertTrue(safeMatrix.all { it.isFinite() })
    }
}
