package com.example.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.WorldScene
import com.example.model.safeCoerceIn
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk

/**
 * Renderer for [WorldScene.HILL_OF_KNOWLEDGE] ("Ngọn Đồi Tri Thức").
 */
object HillOfKnowledgeSceneRenderer : WorldSatelliteSceneRenderer {
    override val scene: WorldScene = WorldScene.HILL_OF_KNOWLEDGE

    @Composable
    override fun BoxScope.Render(
        context: WorldSceneRenderContext,
        actions: SatelliteSceneActions,
    ) {
        val safeAlpha = if (context.viewport.entityAlpha.isFinite()) {
            context.viewport.entityAlpha.safeCoerceIn(0f, 1f)
        } else {
            0f
        }
        Surface(
            color = Color(0xFFFFFBF0).copy(alpha = 0.90f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, Color.White),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .displayCutoutPadding()
                .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                .widthIn(max = 310.dp)
                .zIndex(12f)
                .alpha(safeAlpha)
                .testTag("hill_coming_soon_banner"),
        ) {
            Text(
                text = stringResource(R.string.scene_hill_coming_soon),
                fontFamily = Baloo2FontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = ForestInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}
