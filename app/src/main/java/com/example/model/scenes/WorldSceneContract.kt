package com.example.model.scenes

import com.example.model.CameraNavState
import com.example.model.TreeGeometryHelper
import com.example.model.WorldScene
import com.example.model.safeCoerceIn

/**
 * Sanitized landscape viewport metrics passed to satellite scene renderers.
 */
data class WorldSceneViewportMetrics(
    val screenWidthPx: Float,
    val screenHeightPx: Float,
    val minTouchPx52: Float,
    val entityAlpha: Float,
    val viewportAspectRatio: Float,
) {
    val hasValidViewport: Boolean
        get() = screenWidthPx > 0f && screenHeightPx > 0f

    companion object {
        fun create(
            screenWidthPx: Float,
            screenHeightPx: Float,
            minTouchPx52: Float,
            entityAlpha: Float,
            viewportAspectRatio: Float,
        ): WorldSceneViewportMetrics {
            val safeW = if (screenWidthPx.isFinite()) screenWidthPx.safeCoerceIn(0f, 100_000f) else 0f
            val safeH = if (screenHeightPx.isFinite()) screenHeightPx.safeCoerceIn(0f, 100_000f) else 0f
            val safeTouch = if (minTouchPx52.isFinite()) minTouchPx52.safeCoerceIn(0f, 4_000f) else 0f
            val safeAlpha = if (entityAlpha.isFinite()) entityAlpha.safeCoerceIn(0f, 1f) else 0f
            val safeAspect = if (viewportAspectRatio.isFinite()) {
                viewportAspectRatio.safeCoerceIn(1.2f, 2.5f)
            } else {
                TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT
            }
            return WorldSceneViewportMetrics(
                screenWidthPx = safeW,
                screenHeightPx = safeH,
                minTouchPx52 = safeTouch,
                entityAlpha = safeAlpha,
                viewportAspectRatio = safeAspect,
            )
        }
    }
}

/**
 * Pure rendering, gating, and input-lock policy shared by all 5 seamless [WorldScene]s.
 */
object SatelliteSceneRenderPolicy {
    const val MIN_VISIBLE_ENTITY_ALPHA: Float = 0.001f

    fun isSatelliteScene(scene: WorldScene): Boolean = scene != WorldScene.CENTRAL_MEADOW

    fun computeEffectiveEntityAlpha(
        cameraNav: CameraNavState,
        stoneZoomT: Float,
    ): Float {
        val safeStoneZoom = if (stoneZoomT.isFinite()) stoneZoomT.safeCoerceIn(0f, 1f) else 0f
        val stoneDistractionFade = (1f - safeStoneZoom * 2.4f).safeCoerceIn(0f, 1f)
        val safeNavAlpha = if (cameraNav.entityVisibilityAlpha.isFinite()) {
            cameraNav.entityVisibilityAlpha.safeCoerceIn(0f, 1f)
        } else {
            0f
        }
        return (safeNavAlpha * stoneDistractionFade).safeCoerceIn(0f, 1f)
    }

    fun shouldRenderSatelliteLayer(
        cameraNav: CameraNavState,
        entityAlpha: Float,
    ): Boolean {
        val safeAlpha = if (entityAlpha.isFinite()) entityAlpha.safeCoerceIn(0f, 1f) else 0f
        return isSatelliteScene(cameraNav.currentScene) &&
            !cameraNav.isTransitioning &&
            safeAlpha > MIN_VISIBLE_ENTITY_ALPHA
    }

    fun canDispatchSatelliteAction(
        cameraNav: CameraNavState,
        expectedScene: WorldScene,
    ): Boolean = isSatelliteScene(expectedScene) &&
        !cameraNav.isInputLocked &&
        cameraNav.currentScene == expectedScene

    fun shouldLockSatelliteScenePicker(
        cameraNav: CameraNavState,
        treeLevel: Int,
    ): Boolean = !TreeGeometryHelper.areSatelliteScenesUnlocked(treeLevel) &&
        cameraNav.currentScene == WorldScene.CENTRAL_MEADOW
}
