package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.model.scenes.StreamBitmapTerrainMask
import com.example.model.stream.StreamBankGeometry
import com.example.ui.scenes.StreamBankVisualBridge

private val DuskScrimColor = Color(0xFF8C4A2F)
private val NightScrimColor = Color(0xFF102042)
private val RainScrimColor = Color(0xFF334B63)

/**
 * Seamless 3-zone ground backdrop:
 * Left (Stream), Center (Knowledge Tree Meadow), and Right (Boulevard),
 * anchored from [horizonYFrac] down to the bottom of the viewport and synchronized
 * with vertical camera pan, horizontal zone offset, panorama overview scale,
 * and day/night + weather environment lighting.
 */
@Composable
fun ThreeZoneGroundLayer(
    modifier: Modifier = Modifier,
    horizonYFrac: Float = 0.50f,
    cameraPanYFrac: Float = 0f,
    horizontalOffsetFrac: Float = 0f,
    overviewScale: Float = 1f,
    dayNightProgress: Float = 0f,
    weatherProgress: Float = 0f,
    isStreamSceneActive: Boolean = false,
    gameContainerCoordinates: LayoutCoordinates? = null,
    waterSlot: (@Composable BoxScope.() -> Unit)? = null
) {
    val context = LocalContext.current
    remember(context) {
        StreamBitmapTerrainMask.ensureInitialized(context)
        true
    }

    val clampedHorizon = horizonYFrac.coerceIn(0f, 0.98f)
    val clampedDayNight = dayNightProgress.coerceIn(0f, 1f)
    val clampedWeather = weatherProgress.coerceIn(0f, 1f)

    val envTint = remember(clampedDayNight, clampedWeather) {
        computeGroundLighting(clampedDayNight, clampedWeather)
    }

    var localContainerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var latestStreamImageCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                localContainerCoords = coords
            }
            .testTag("three_zone_ground_layer")
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val groundTopPx = heightPx * clampedHorizon
        val tileWidth = maxWidth
        val tileHeight = maxHeight * (1f - clampedHorizon)

        // Subpixel seam guard during panning; exact 0px alignment when centered on STREAM_OF_KNOWLEDGE
        val seamOverlapPx = if (horizontalOffsetFrac >= 0.999f) 0f else 1f
        val baseOffsetX = horizontalOffsetFrac * widthPx

        fun publishStreamImageBounds(coords: LayoutCoordinates) {
            if (!StreamBankGeometry.isSettledStreamViewport(
                    isStreamSceneActive = isStreamSceneActive,
                    horizontalOffsetFrac = horizontalOffsetFrac,
                    overviewScale = overviewScale,
                    cameraPanYFrac = cameraPanYFrac,
                ) || !coords.isAttached
            ) {
                return
            }
            val container = gameContainerCoordinates?.takeIf { it.isAttached }
                ?: localContainerCoords?.takeIf { it.isAttached }
            val localBounds = if (container != null) {
                container.localBoundingBoxOf(sourceCoordinates = coords, clipBounds = false)
            } else {
                coords.boundsInParent()
            }
            val containerW = (container?.size?.width?.toFloat() ?: widthPx).coerceAtLeast(1f)
            val containerH = (container?.size?.height?.toFloat() ?: heightPx).coerceAtLeast(1f)
            val normRect = Rect(
                left = localBounds.left / containerW,
                top = localBounds.top / containerH,
                right = localBounds.right / containerW,
                bottom = localBounds.bottom / containerH,
            )
            if (normRect.width > 0.25f && normRect.height > 0.25f &&
                normRect.right > 0.5f && normRect.left < 0.5f
            ) {
                StreamBitmapTerrainMask.updateStreamImageBoundsNorm(normRect)
            }
        }

        SideEffect {
            latestStreamImageCoords?.let { publishStreamImageBounds(it) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = overviewScale
                    scaleY = overviewScale
                    transformOrigin = TransformOrigin(0.5f, 0.86f)
                    translationY = cameraPanYFrac * heightPx
                }
        ) {
            // Left Zone: Stream banks overlaid cleanly on top of AnimatedStreamWaterLayer (or custom waterSlot)
            // Uses ContentScale.FillBounds covering exact normX in 0f..1f and normY in STREAM_SCENE_HORIZON_Y..1f
            Box(
                modifier = Modifier
                    .width(tileWidth)
                    .height(tileHeight)
                    .graphicsLayer {
                        translationX = (-widthPx + seamOverlapPx) + baseOffsetX
                        translationY = groundTopPx
                    }
                    .testTag("ground_zone_stream_left")
            ) {
                if (waterSlot != null) {
                    waterSlot()
                    if (envTint.waterOverlayAlpha > 0.005f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(envTint.waterOverlayColor.copy(alpha = envTint.waterOverlayAlpha))
                        )
                    }
                } else {
                    AnimatedStreamWaterLayer(
                        modifier = Modifier.fillMaxSize(),
                        dayNightProgress = clampedDayNight,
                        weatherProgress = clampedWeather,
                    )
                }

                val activeStreamBank = StreamBankVisualBridge.activeBankSide
                val bankAlpha = StreamBankVisualBridge.bankLayerAlpha
                Image(
                    painter = painterResource(id = activeStreamBank.drawableResId),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    colorFilter = envTint.colorFilter,
                    alpha = bankAlpha,
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            latestStreamImageCoords = coords
                            publishStreamImageBounds(coords)
                        }
                )
            }

            // Center Zone: Main Knowledge Tree Meadow
            Image(
                painter = painterResource(id = R.drawable.bg_ground_meadow_center),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                colorFilter = envTint.colorFilter,
                modifier = Modifier
                    .width(tileWidth)
                    .height(tileHeight)
                    .graphicsLayer {
                        translationX = baseOffsetX
                        translationY = groundTopPx
                    }
                    .testTag("ground_zone_meadow_center")
            )

            // Right Zone: Boulevard
            Image(
                painter = painterResource(id = R.drawable.bg_ground_boulevard_right),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                colorFilter = envTint.colorFilter,
                modifier = Modifier
                    .width(tileWidth)
                    .height(tileHeight)
                    .graphicsLayer {
                        translationX = (widthPx - seamOverlapPx) + baseOffsetX
                        translationY = groundTopPx
                    }
                    .testTag("ground_zone_boulevard_right")
            )
        }
    }
}

private data class GroundLightingState(
    val colorFilter: ColorFilter?,
    val waterOverlayColor: Color,
    val waterOverlayAlpha: Float
)

private fun computeGroundLighting(
    dayNightProgress: Float,
    weatherProgress: Float
): GroundLightingState {
    // 0.0 = bright day, 0.5 = warm sunset/dusk, 1.0 = cool moonlit night
    val (dnR, dnG, dnB) = if (dayNightProgress <= 0.5f) {
        val t = dayNightProgress / 0.5f
        Triple(
            lerpFloat(1.00f, 0.96f, t),
            lerpFloat(1.00f, 0.80f, t),
            lerpFloat(1.00f, 0.68f, t)
        )
    } else {
        val t = (dayNightProgress - 0.5f) / 0.5f
        Triple(
            lerpFloat(0.96f, 0.44f, t),
            lerpFloat(0.80f, 0.52f, t),
            lerpFloat(0.68f, 0.72f, t)
        )
    }

    // Rain / overcast cools and gently dims ground saturation
    val weatherR = lerpFloat(1.00f, 0.80f, weatherProgress)
    val weatherG = lerpFloat(1.00f, 0.86f, weatherProgress)
    val weatherB = lerpFloat(1.00f, 0.94f, weatherProgress)

    val rScale = (dnR * weatherR).coerceIn(0.25f, 1f)
    val gScale = (dnG * weatherG).coerceIn(0.25f, 1f)
    val bScale = (dnB * weatherB).coerceIn(0.25f, 1f)

    val isNeutral = dayNightProgress < 0.005f && weatherProgress < 0.005f
    val colorFilter = if (isNeutral) {
        null
    } else {
        // Pure RGB scale with zero offsets preserves transparent alpha cutouts cleanly
        ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    rScale, 0f, 0f, 0f, 0f,
                    0f, gScale, 0f, 0f, 0f,
                    0f, 0f, bScale, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }

    val waterOverlayColor = when {
        dayNightProgress > 0.55f -> NightScrimColor
        dayNightProgress > 0.05f -> DuskScrimColor
        else -> RainScrimColor
    }
    val waterOverlayAlpha = (
        (dayNightProgress * 0.40f) + (weatherProgress * 0.16f)
    ).coerceIn(0f, 0.48f)

    return GroundLightingState(
        colorFilter = colorFilter,
        waterOverlayColor = waterOverlayColor,
        waterOverlayAlpha = waterOverlayAlpha
    )
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float {
    return start + (stop - start) * fraction
}
