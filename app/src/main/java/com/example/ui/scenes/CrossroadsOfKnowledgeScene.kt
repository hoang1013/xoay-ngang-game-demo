package com.example.ui.scenes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.model.BoulevardColorEngine
import com.example.model.EntityAnchor
import com.example.model.EntityWorldScaleConfig
import com.example.model.WorldScene
import com.example.model.safeCoerceIn
import com.example.ui.components.BoulevardCarSprite
import com.example.ui.components.BoulevardLessonSignboard
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.LeafGreen
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renderer for [WorldScene.CROSSROADS_OF_KNOWLEDGE] ("Đại Lộ Tri Thức"):
 * 2 opposite-direction lanes of colorful 2.5D vehicles + difficulty-aware color lesson.
 */
object CrossroadsOfKnowledgeSceneRenderer : WorldSatelliteSceneRenderer {
    override val scene: WorldScene = WorldScene.CROSSROADS_OF_KNOWLEDGE

    @Composable
    override fun BoxScope.Render(
        context: WorldSceneRenderContext,
        actions: SatelliteSceneActions,
    ) {
        CrossroadsOfKnowledgeSceneLayer(
            context = context,
            actions = actions,
        )
    }
}

@Composable
private fun BoxScope.CrossroadsOfKnowledgeSceneLayer(
    context: WorldSceneRenderContext,
    actions: SatelliteSceneActions,
) {
    val state = context.state
    val viewport = context.viewport
    val wPx = viewport.screenWidthPx
    val hPx = viewport.screenHeightPx
    val safeAlpha = if (viewport.entityAlpha.isFinite()) viewport.entityAlpha.safeCoerceIn(0f, 1f) else 0f
    val density = LocalDensity.current
    val blvd = state.boulevard

    BoulevardLessonSignboard(
        boulevard = blvd,
        parentMode = state.parentMode,
        entityAlpha = safeAlpha,
        onTapPrompt = actions.onTapBoulevardPrompt,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .zIndex(34f),
    )

    // 2-lane opposite-direction colorful vehicles projected along curved S-bend 2.5D boulevard
    val baseRefPx = with(density) { 420.dp.toPx() }.coerceAtLeast(1f)
    val blvdHeightScale = (hPx / baseRefPx).safeCoerceIn(0.76f, 1.08f)
    val minCarPx = with(density) { 24.dp.toPx() }
    val maxCarPx = with(density) { 116.dp.toPx() }
    blvd.cars.forEach { car ->
        key("boulevard_car_${car.uid}") {
            val proj = BoulevardColorEngine.projectCar(car)
            val baseCarPx = with(density) { 88.dp.toPx() } * blvdHeightScale
            val visualPx = (baseCarPx * proj.scale).safeCoerceIn(minCarPx, maxCarPx)
            val touchPx = maxOf(visualPx, viewport.minTouchPx52)
            val horizonFadeAlpha = (car.depthT / 0.07f).safeCoerceIn(0f, 1f)
            val bounceScale = if (car.bounceSec > 0f) {
                1f + 0.18f * sin((car.bounceSec / 0.52f) * PI).toFloat()
            } else {
                1f
            }
            val shakePx = if (car.shakeSec > 0f) {
                sin(car.shakeSec * 42f) * with(density) { 7.dp.toPx() }
            } else {
                0f
            }
            val (cLeft, cTop) = EntityWorldScaleConfig.computeTopLeftPx(
                anchorXPx = wPx * proj.normX,
                anchorYPx = hPx * proj.normY,
                boxWidthPx = touchPx,
                boxHeightPx = touchPx,
                anchor = EntityAnchor.BOTTOM_CENTER,
            )
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .zIndex(proj.zIndex)
                    .alpha(safeAlpha * horizonFadeAlpha)
                    .offset { IntOffset((cLeft + shakePx).roundToInt(), cTop.roundToInt()) }
                    .size(with(density) { touchPx.toDp() })
                    .clickableNoIndication { actions.onTapBoulevardCar(car.uid) }
                    .testTag("boulevard_car_${car.color.name.lowercase()}_${car.uid}"),
            ) {
                BoulevardCarSprite(
                    car = car,
                    modifier = Modifier
                        .size(with(density) { visualPx.toDp() })
                        .graphicsLayer {
                            scaleX = bounceScale
                            scaleY = bounceScale
                            rotationZ = proj.curveLeanDeg
                            transformOrigin = TransformOrigin(0.5f, 0.85f)
                        },
                )
                // Brief color badge pop when this vehicle was just tapped
                if (blvd.lastTappedCarUid == car.uid && blvd.feedbackTimerSec > 0f) {
                    Surface(
                        color = if (blvd.lastTapMatched) LeafGreen else Color.White.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(2.dp, Color(car.color.darkOutlineHex)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-14).dp),
                    ) {
                        Text(
                            text = if (blvd.lastTapMatched) "+10 XP • ${car.color.shortNameVi}" else car.color.nameVi,
                            fontFamily = Baloo2FontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (blvd.lastTapMatched) Color.White else ForestInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.clickableNoIndication(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = this.clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    enabled = enabled,
    onClick = onClick,
)
