package com.example.ui.scenes

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import com.example.model.WorldScene
import com.example.model.WorldUiState
import com.example.model.scenes.SatelliteSceneRenderPolicy
import com.example.model.scenes.WorldSceneViewportMetrics

/**
 * Shared render snapshot and sanitized viewport metrics passed into satellite scene renderers.
 */
data class WorldSceneRenderContext(
    val state: WorldUiState,
    val viewport: WorldSceneViewportMetrics,
)

/**
 * Unified interaction callbacks from satellite scenes back to the coordinator.
 */
data class SatelliteSceneActions(
    val onTapSkyParrot: () -> Unit,
    val onRequestSkyMicPermission: () -> Unit,
    val onTapSkyMusicBubble: (Long) -> Unit,
    val onTapStreamPrompt: () -> Unit,
    val onTapStreamFrog: (Long) -> Unit,
    val onSelectStreamCountAnswer: (Int) -> Unit,
    val onSwitchStreamBank: () -> Unit = {},
    val onTapStreamAquaticCreature: (Long) -> Unit = {},
    val onTapBoulevardPrompt: () -> Unit,
    val onTapBoulevardCar: (Long) -> Unit,
)

/**
 * Contract for rendering a satellite [WorldScene] directly inside the unified world [BoxScope]
 * so child `zIndex` and `align` modifiers remain siblings of `EnvironmentCanvas` and HUD layers.
 */
interface WorldSatelliteSceneRenderer {
    val scene: WorldScene

    @Composable
    fun BoxScope.Render(
        context: WorldSceneRenderContext,
        actions: SatelliteSceneActions,
    )
}

val DefaultExtractedSatelliteRenderers: Map<WorldScene, WorldSatelliteSceneRenderer> = mapOf(
    WorldScene.STREAM_OF_KNOWLEDGE to StreamOfKnowledgeSceneRenderer,
    WorldScene.CROSSROADS_OF_KNOWLEDGE to CrossroadsOfKnowledgeSceneRenderer,
    WorldScene.SKY_OF_KNOWLEDGE to SkyOfKnowledgeSceneRenderer,
    WorldScene.HILL_OF_KNOWLEDGE to HillOfKnowledgeSceneRenderer,
)

/**
 * Dispatches active satellite scene rendering inside the unified world container without adding
 * an extra wrapper `Box` that would isolate sibling `zIndex` ordering.
 */
@Composable
fun BoxScope.SatelliteSceneHost(
    context: WorldSceneRenderContext,
    actions: SatelliteSceneActions,
    renderers: Map<WorldScene, WorldSatelliteSceneRenderer> = DefaultExtractedSatelliteRenderers,
    fallbackContent: @Composable BoxScope.(WorldScene) -> Unit = {},
) {
    val camNav = context.state.cameraNav
    if (!SatelliteSceneRenderPolicy.shouldRenderSatelliteLayer(camNav, context.viewport.entityAlpha)) return
    if (!context.viewport.hasValidViewport) return

    val renderer = renderers[camNav.currentScene]
    if (renderer != null) {
        with(renderer) {
            Render(context = context, actions = actions)
        }
    } else {
        fallbackContent(camNav.currentScene)
    }
}
