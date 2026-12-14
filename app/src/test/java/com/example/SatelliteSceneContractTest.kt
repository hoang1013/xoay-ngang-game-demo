package com.example

import com.example.model.CameraNavChoreoPhase
import com.example.model.CameraNavState
import com.example.model.ParentDifficultyMode
import com.example.model.TreeGeometryHelper
import com.example.model.WorldScene
import com.example.model.scenes.SatelliteSceneRenderPolicy
import com.example.model.scenes.StreamFrog
import com.example.model.scenes.StreamFrogMode
import com.example.model.scenes.StreamMeadowEngine
import com.example.model.scenes.StreamMeadowState
import com.example.model.scenes.WorldSceneViewportMetrics
import com.example.ui.scenes.CrossroadsOfKnowledgeSceneRenderer
import com.example.ui.scenes.DefaultExtractedSatelliteRenderers
import com.example.ui.scenes.HillOfKnowledgeSceneRenderer
import com.example.ui.scenes.SkyOfKnowledgeSceneRenderer
import com.example.ui.scenes.StreamOfKnowledgeSceneRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SatelliteSceneContractTest {

    @Test
    fun allFiveWorldScenesExistAndOnlyFourAreSatellites() {
        assertEquals(5, WorldScene.entries.size)
        assertFalse(SatelliteSceneRenderPolicy.isSatelliteScene(WorldScene.CENTRAL_MEADOW))
        assertTrue(SatelliteSceneRenderPolicy.isSatelliteScene(WorldScene.STREAM_OF_KNOWLEDGE))
        assertTrue(SatelliteSceneRenderPolicy.isSatelliteScene(WorldScene.CROSSROADS_OF_KNOWLEDGE))
        assertTrue(SatelliteSceneRenderPolicy.isSatelliteScene(WorldScene.SKY_OF_KNOWLEDGE))
        assertTrue(SatelliteSceneRenderPolicy.isSatelliteScene(WorldScene.HILL_OF_KNOWLEDGE))
    }

    @Test
    fun shouldRenderSatelliteLayerRespectsTransitionAlphaAndCentralMeadow() {
        val settledSky = CameraNavState(
            currentScene = WorldScene.SKY_OF_KNOWLEDGE,
            targetScene = WorldScene.SKY_OF_KNOWLEDGE,
            isTransitioning = false,
            entityVisibilityAlpha = 1f,
            choreoPhase = CameraNavChoreoPhase.IDLE,
        )
        assertTrue(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(settledSky, 1f))
        assertTrue(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(settledSky, 0.25f))

        // Post-fade-in (settled at satellite, not transitioning, alpha > 0.001f)
        val fadingInHill = CameraNavState(
            currentScene = WorldScene.HILL_OF_KNOWLEDGE,
            targetScene = WorldScene.HILL_OF_KNOWLEDGE,
            isTransitioning = false,
            entityVisibilityAlpha = 0.05f,
            choreoPhase = CameraNavChoreoPhase.POST_FADE_IN,
        )
        assertTrue(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(fadingInHill, 0.05f))

        // Hidden during panning transition
        val panningSky = settledSky.copy(
            isTransitioning = true,
            choreoPhase = CameraNavChoreoPhase.PANNING,
        )
        assertFalse(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(panningSky, 1f))

        // Hidden at CENTRAL_MEADOW even with alpha=1f
        val meadow = CameraNavState(currentScene = WorldScene.CENTRAL_MEADOW)
        assertFalse(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(meadow, 1f))

        // Hidden for sub-threshold / NaN / -Infinity alpha
        assertFalse(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(settledSky, 0.001f))
        assertFalse(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(settledSky, 0f))
        assertFalse(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(settledSky, Float.NaN))
        assertFalse(SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(settledSky, Float.NEGATIVE_INFINITY))
    }

    @Test
    fun computeEffectiveEntityAlphaMatchesFormulaAndHandlesNonFiniteInputs() {
        val nav = CameraNavState(
            currentScene = WorldScene.SKY_OF_KNOWLEDGE,
            entityVisibilityAlpha = 0.8f,
        )
        assertEquals(0.8f, SatelliteSceneRenderPolicy.computeEffectiveEntityAlpha(nav, 0f), 0.0001f)
        assertEquals(
            0.8f * (1f - 0.2f * 2.4f),
            SatelliteSceneRenderPolicy.computeEffectiveEntityAlpha(nav, 0.2f),
            0.0001f,
        )
        assertEquals(0f, SatelliteSceneRenderPolicy.computeEffectiveEntityAlpha(nav, 0.5f), 0.0001f)

        val nonFiniteNav = nav.copy(entityVisibilityAlpha = Float.NaN)
        assertEquals(0f, SatelliteSceneRenderPolicy.computeEffectiveEntityAlpha(nonFiniteNav, 0f), 0.0001f)
        assertTrue(
            SatelliteSceneRenderPolicy.computeEffectiveEntityAlpha(nav, Float.NaN).isFinite(),
        )
        assertTrue(
            SatelliteSceneRenderPolicy.computeEffectiveEntityAlpha(
                nav.copy(entityVisibilityAlpha = Float.POSITIVE_INFINITY),
                Float.NEGATIVE_INFINITY,
            ).isFinite(),
        )
    }

    @Test
    fun canDispatchSatelliteActionRequiresUnlockedIdleMatch() {
        val readySky = CameraNavState(
            currentScene = WorldScene.SKY_OF_KNOWLEDGE,
            targetScene = WorldScene.SKY_OF_KNOWLEDGE,
            isTransitioning = false,
            isScenePickerOpen = false,
            choreoPhase = CameraNavChoreoPhase.IDLE,
        )
        assertTrue(SatelliteSceneRenderPolicy.canDispatchSatelliteAction(readySky, WorldScene.SKY_OF_KNOWLEDGE))
        assertFalse(SatelliteSceneRenderPolicy.canDispatchSatelliteAction(readySky, WorldScene.HILL_OF_KNOWLEDGE))
        assertFalse(SatelliteSceneRenderPolicy.canDispatchSatelliteAction(readySky, WorldScene.CENTRAL_MEADOW))

        assertFalse(
            SatelliteSceneRenderPolicy.canDispatchSatelliteAction(
                readySky.copy(isTransitioning = true),
                WorldScene.SKY_OF_KNOWLEDGE,
            ),
        )
        assertFalse(
            SatelliteSceneRenderPolicy.canDispatchSatelliteAction(
                readySky.copy(isScenePickerOpen = true),
                WorldScene.SKY_OF_KNOWLEDGE,
            ),
        )
        assertFalse(
            SatelliteSceneRenderPolicy.canDispatchSatelliteAction(
                readySky.copy(choreoPhase = CameraNavChoreoPhase.POST_FADE_IN),
                WorldScene.SKY_OF_KNOWLEDGE,
            ),
        )
    }

    @Test
    fun shouldLockSatelliteScenePickerMatchesLv4UnlockRule() {
        val meadow = CameraNavState(currentScene = WorldScene.CENTRAL_MEADOW)
        for (lv in 1 until TreeGeometryHelper.SATELLITE_SCENES_UNLOCK_LEVEL) {
            assertTrue(SatelliteSceneRenderPolicy.shouldLockSatelliteScenePicker(meadow, lv))
        }
        for (lv in TreeGeometryHelper.SATELLITE_SCENES_UNLOCK_LEVEL..TreeGeometryHelper.MAX_TREE_LEVEL) {
            assertFalse(SatelliteSceneRenderPolicy.shouldLockSatelliteScenePicker(meadow, lv))
        }

        val sky = CameraNavState(currentScene = WorldScene.SKY_OF_KNOWLEDGE)
        assertFalse(SatelliteSceneRenderPolicy.shouldLockSatelliteScenePicker(sky, 1))
    }

    @Test
    fun viewportMetricsSanitizesNonFiniteAndInvalidValues() {
        val valid = WorldSceneViewportMetrics.create(
            screenWidthPx = 1920f,
            screenHeightPx = 1080f,
            minTouchPx52 = 156f,
            entityAlpha = 0.75f,
            viewportAspectRatio = 1.78f,
        )
        assertTrue(valid.hasValidViewport)
        assertEquals(1920f, valid.screenWidthPx, 0.001f)
        assertEquals(1080f, valid.screenHeightPx, 0.001f)
        assertEquals(156f, valid.minTouchPx52, 0.001f)
        assertEquals(0.75f, valid.entityAlpha, 0.001f)
        assertEquals(1.78f, valid.viewportAspectRatio, 0.001f)

        val sanitized = WorldSceneViewportMetrics.create(
            screenWidthPx = Float.NaN,
            screenHeightPx = -50f,
            minTouchPx52 = Float.POSITIVE_INFINITY,
            entityAlpha = 5.0f,
            viewportAspectRatio = 0.4f,
        )
        assertFalse(sanitized.hasValidViewport)
        assertEquals(0f, sanitized.screenWidthPx, 0.001f)
        assertEquals(0f, sanitized.screenHeightPx, 0.001f)
        assertEquals(0f, sanitized.minTouchPx52, 0.001f)
        assertEquals(1f, sanitized.entityAlpha, 0.001f)
        assertEquals(1.2f, sanitized.viewportAspectRatio, 0.001f)
    }

    @Test
    fun defaultExtractedSatelliteRenderersExposeAllFourSatellitesWithoutMeadow() {
        assertEquals(
            setOf(
                WorldScene.STREAM_OF_KNOWLEDGE,
                WorldScene.CROSSROADS_OF_KNOWLEDGE,
                WorldScene.SKY_OF_KNOWLEDGE,
                WorldScene.HILL_OF_KNOWLEDGE,
            ),
            DefaultExtractedSatelliteRenderers.keys,
        )
        assertSame(
            StreamOfKnowledgeSceneRenderer,
            DefaultExtractedSatelliteRenderers[WorldScene.STREAM_OF_KNOWLEDGE],
        )
        assertSame(
            CrossroadsOfKnowledgeSceneRenderer,
            DefaultExtractedSatelliteRenderers[WorldScene.CROSSROADS_OF_KNOWLEDGE],
        )
        assertSame(
            SkyOfKnowledgeSceneRenderer,
            DefaultExtractedSatelliteRenderers[WorldScene.SKY_OF_KNOWLEDGE],
        )
        assertSame(
            HillOfKnowledgeSceneRenderer,
            DefaultExtractedSatelliteRenderers[WorldScene.HILL_OF_KNOWLEDGE],
        )
        assertEquals(WorldScene.STREAM_OF_KNOWLEDGE, StreamOfKnowledgeSceneRenderer.scene)
        assertEquals(WorldScene.CROSSROADS_OF_KNOWLEDGE, CrossroadsOfKnowledgeSceneRenderer.scene)
        assertEquals(WorldScene.SKY_OF_KNOWLEDGE, SkyOfKnowledgeSceneRenderer.scene)
        assertEquals(WorldScene.HILL_OF_KNOWLEDGE, HillOfKnowledgeSceneRenderer.scene)
        assertFalse(WorldScene.CENTRAL_MEADOW in DefaultExtractedSatelliteRenderers)
    }

    @Test
    fun streamMeadowOccupiedLilyPadIdsAndBuildRoundAcrossAllDifficultyModes() {
        val sampleFrogs = listOf(
            StreamFrog(
                uid = 1L,
                isLarge = false,
                axisIndex = 2,
                targetAxisIndex = 2,
                normX = 0.5f,
                normY = 0.4f,
                startX = 0.5f,
                startY = 0.4f,
                targetX = 0.5f,
                targetY = 0.4f,
                mode = StreamFrogMode.ON_LILY_PAD,
                lilyPadId = 3,
            ),
            StreamFrog(
                uid = 2L,
                isLarge = false,
                axisIndex = 4,
                targetAxisIndex = 4,
                normX = 0.4f,
                normY = 0.5f,
                startX = 0.4f,
                startY = 0.5f,
                targetX = 0.4f,
                targetY = 0.5f,
                mode = StreamFrogMode.SWIMMING,
                lilyPadId = 7,
            ),
        )
        val state = StreamMeadowState(frogs = sampleFrogs)
        assertEquals(setOf(3), state.occupiedLilyPadIds)

        ParentDifficultyMode.entries.forEach { mode ->
            val built = StreamMeadowEngine.buildRound(
                parentMode = mode,
                treeLevel = 6,
                roundNumber = 1,
                startUid = 100L,
            )
            assertEquals(mode, built.activeDifficultyMode)
            assertEquals(6, built.activeTreeLevel)
            assertTrue("Expected frogs for mode $mode", built.frogs.isNotEmpty())
        }
    }
}
