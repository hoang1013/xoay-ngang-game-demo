package com.example.ui.scenes

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.example.model.WorldScene
import com.example.model.safeCoerceIn
import com.example.ui.components.SkyParrotSceneLayer

/**
 * Renderer for [WorldScene.SKY_OF_KNOWLEDGE] ("Bầu Trời Tri Thức").
 * Mic lifecycle and `ParrotVoiceMimicEngine` remain owned by `WorldViewModel` & `KnowledgeWorldScreen`
 * to preserve the exclusive microphone lock.
 */
object SkyOfKnowledgeSceneRenderer : WorldSatelliteSceneRenderer {
    override val scene: WorldScene = WorldScene.SKY_OF_KNOWLEDGE

    @Composable
    override fun BoxScope.Render(
        context: WorldSceneRenderContext,
        actions: SatelliteSceneActions,
    ) {
        SkyOfKnowledgeSceneLayer(
            context = context,
            actions = actions,
        )
    }
}

@Composable
fun SkyOfKnowledgeSceneLayer(
    context: WorldSceneRenderContext,
    actions: SatelliteSceneActions,
) {
    val safeAlpha = if (context.viewport.entityAlpha.isFinite()) {
        context.viewport.entityAlpha.safeCoerceIn(0f, 1f)
    } else {
        0f
    }
    SkyParrotSceneLayer(
        skyParrot = context.state.skyParrot,
        screenWidthPx = context.viewport.screenWidthPx,
        screenHeightPx = context.viewport.screenHeightPx,
        entityAlpha = safeAlpha,
        onTapParrot = actions.onTapSkyParrot,
        onRequestMicPermission = actions.onRequestSkyMicPermission,
        onTapMusicBubble = actions.onTapSkyMusicBubble,
        modifier = Modifier.zIndex(4.0f),
    )
}
