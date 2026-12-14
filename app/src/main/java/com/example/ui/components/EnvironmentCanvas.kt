package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraNavEngine
import com.example.model.CameraNavState
import com.example.model.GroundShadowEngine
import com.example.model.scenes.STREAM_SCENE_HORIZON_Y
import com.example.model.scenes.StreamBitmapTerrainMask
import com.example.model.scenes.StreamMeadowGeometry
import com.example.model.TreeGeometryHelper
import com.example.model.WorldScene
import com.example.model.safeCoerceIn
import com.example.model.stream.StreamLilyPadCatalog
import com.example.model.stream.StreamLilyPadPhysics
import com.example.ui.scenes.StreamBankVisualBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun EnvironmentCanvas(
    activeScene: WorldScene,
    dayNightProgress: Float,
    weatherProgress: Float,
    cameraPanProgress: Float,
    cameraZoom: Float = 1.80f,
    cameraPanY: Float = 0f,
    panoramaScale: Float = 1f,
    treeLevel: Int = 1,
    cameraNav: CameraNavState = CameraNavState(),
    rainbowRainRemainingSec: Float = 0f,
    skyCloudPartOffset: Float = 0f,
    parallaxEnabled: Boolean = true,
    windStrength: Float = 0.12f,
    windDirection: Float = 1f,
    windLevel: com.example.model.WindLevel = com.example.model.WindLevel.LIGHT,
    occupiedLilyPadIds: Set<Int> = emptySet(),
    onDistantThunder: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "env_motion")
    // Keep as State<Float> and read ONLY inside Canvas draw lambdas that actually animate,
    // so EnvironmentCanvas and the static Parallax layer never recompose 60–120 times/sec.
    val driftState = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "drift",
    )
    val isNaturalRainActive = weatherProgress > 0.35f
    val isAnyRainActive = isNaturalRainActive || rainbowRainRemainingSec > 0f
    val latestWeatherProgress by rememberUpdatedState(weatherProgress)
    val latestOnDistantThunder by rememberUpdatedState(onDistantThunder)
    val lightningFlashAnim = remember { Animatable(0f) }
    var lightningNormX by remember { mutableFloatStateOf(0.24f) }
    var lightningSeed by remember { mutableIntStateOf(1) }

    LaunchedEffect(isNaturalRainActive) {
        if (!isNaturalRainActive) {
            lightningFlashAnim.snapTo(0f)
            return@LaunchedEffect
        }
        // Brief initial anticipation pause before first distant lightning flash
        delay(1_100L)
        while (true) {
            // Bias slightly left/right of center tree so distant horizon lightning stays clearly visible
            lightningNormX = if (Random.nextBoolean()) {
                0.11f + Random.nextFloat() * 0.25f
            } else {
                0.64f + Random.nextFloat() * 0.25f
            }
            lightningSeed = Random.nextInt(1, 10_000)

            // Double-flicker distant lightning envelope
            lightningFlashAnim.snapTo(0.95f)
            lightningFlashAnim.animateTo(0.24f, animationSpec = tween(durationMillis = 85))
            lightningFlashAnim.animateTo(0.82f, animationSpec = tween(durationMillis = 65))
            lightningFlashAnim.animateTo(0f, animationSpec = tween(durationMillis = 290))

            // Distant thunder arrives slightly after the light flash
            launch {
                delay(320L)
                if (latestWeatherProgress > 0.35f) {
                    latestOnDistantThunder()
                }
            }

            val heavyIntensity = ((latestWeatherProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
            val waitMs = ((6_800f - heavyIntensity * 2_600f) + Random.nextFloat() * 2_400f).toLong()
            delay(waitMs)
        }
    }

    val rainFallState = if (isAnyRainActive) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "rain",
        )
    } else {
        null
    }

    // Decode the 4 static parallax strips ONCE (inScaled = false) and pre-compute small
    // soft-focus bokeh ImageBitmaps on load. This delivers identical Depth-of-Field blur
    // at Lv 1..6 with ZERO real-time full-screen GPU Modifier.blur() RenderEffects!
    val context = LocalContext.current
    remember(context) {
        StreamBitmapTerrainMask.ensureInitialized(context)
        true
    }
    val resources = context.resources
    val lilyPadBitmaps = remember(resources) {
        StreamLilyPadArt.loadBitmaps(resources)
    }
    val parallaxBitmaps = remember(resources) {
        fun decodeRawCapped(resId: Int, maxWidthPx: Int = 1600): Bitmap? = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(resources, resId, bounds)
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxWidthPx * 2 ||
                (bounds.outHeight / sampleSize) > maxWidthPx * 2
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeResource(resources, resId, opts) ?: return@runCatching null
            if (raw.width > maxWidthPx || raw.height > maxWidthPx) {
                val scale = minOf(
                    maxWidthPx.toFloat() / raw.width.toFloat(),
                    maxWidthPx.toFloat() / raw.height.toFloat(),
                )
                val targetW = (raw.width * scale).toInt().coerceAtLeast(16)
                val targetH = (raw.height * scale).toInt().coerceAtLeast(8)
                val resized = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                if (resized !== raw) raw.recycle()
                resized
            } else {
                raw
            }
        }.getOrNull()

        val hillRaw = decodeRawCapped(R.drawable.bg_parallax_hill)
        val hillCrisp = hillRaw?.let { createPreBlurredParallaxBitmap(it, downsampleFactor = 2, radius = 1, passes = 1) }
        val hillBlurred = hillRaw?.let { createPreBlurredParallaxBitmap(it, downsampleFactor = 6, radius = 3, passes = 2) }
        hillRaw?.recycle()

        val forestRaw = decodeRawCapped(R.drawable.bg_parallax_forest)
        val jungleRaw = decodeRawCapped(R.drawable.bg_parallax_jungle)
        val bushRaw = decodeRawCapped(R.drawable.bg_parallax_bush)

        ParallaxBackgroundBitmaps(
            hillCrisp = hillCrisp,
            hillBlurred = hillBlurred,
            forestCrisp = forestRaw?.asImageBitmap(),
            forestBlurred = forestRaw?.let { createPreBlurredParallaxBitmap(it, downsampleFactor = 5, radius = 3, passes = 2) },
            jungleCrisp = jungleRaw?.asImageBitmap(),
            jungleBlurred = jungleRaw?.let { createPreBlurredParallaxBitmap(it, downsampleFactor = 4, radius = 2, passes = 2) },
            bushCrisp = bushRaw?.asImageBitmap(),
            bushBlurred = bushRaw?.let { createPreBlurredParallaxBitmap(it, downsampleFactor = 3, radius = 2, passes = 1) },
        )
    }

    // Macro Depth-of-Field factor: 1.0f at Sprout macro zoom (>= 1.60f, Lv 1..3) -> 0.0f at Lv 7+ (<= 1.30f)
    val macroBlurFactor = ((cameraZoom - 1.30f) / (1.60f - 1.30f)).coerceIn(0f, 1f)

    val navPanX = cameraNav.navPanX
    val navPanY = cameraNav.navPanY
    val navZoom = cameraNav.navZoomMultiplier.coerceAtLeast(1.0f)
    val hillFade = cameraNav.hillDepthFade.coerceIn(0f, 1f)

    val involvesSky = activeScene == WorldScene.SKY_OF_KNOWLEDGE ||
        cameraNav.currentScene == WorldScene.SKY_OF_KNOWLEDGE ||
        cameraNav.targetScene == WorldScene.SKY_OF_KNOWLEDGE
    val skyAltitude = if (involvesSky) {
        (-navPanY / abs(CameraNavEngine.SKY_PAN_Y)).coerceIn(0f, 1f)
    } else {
        0f
    }

    // Perspective scale across the Sprint A1 zoom curve (1.80f at Lv 1 -> 0.85f at Lv 14..16)
    val envZoomScale = (0.76f + ((cameraZoom - 0.85f) / (1.80f - 0.85f)).coerceIn(0f, 1f) * 0.44f)

    // Central Meadow vertical 2-view pan weight (fades cleanly to 0f when panning into satellite scenes)
    val centralMeadowWeight = (1f - (abs(navPanX) + abs(navPanY) + hillFade) * 1.45f).coerceIn(0f, 1f)
    val effectiveOverviewScale = if (centralMeadowWeight > 0.01f) {
        1f + (panoramaScale.coerceIn(0.25f, 1f) - 1f) * centralMeadowWeight
    } else {
        1f
    }

    // Base sky colors seamlessly interpolated toward high-sky and warm hill palettes
    val rainTint = Color(0xFF8EA8BD)
    val meadowSkyTop = lerp(
        lerp(Color(0xFF7ED4FF), Color(0xFF0E1B3A), dayNightProgress),
        rainTint,
        weatherProgress * 0.55f,
    )
    val meadowSkyBot = lerp(
        lerp(Color(0xFFE7F9FF), Color(0xFF223C73), dayNightProgress),
        rainTint,
        weatherProgress * 0.45f,
    )
    val highSkyTop = lerp(Color(0xFF64C8FF), Color(0xFF14224A), dayNightProgress)
    val highSkyBot = lerp(Color(0xFFD8F3FF), Color(0xFF28427B), dayNightProgress)
    val hillSkyTop = lerp(Color(0xFF81D8FF), Color(0xFF122347), dayNightProgress)
    val hillSkyBot = lerp(Color(0xFFFFF3C9), Color(0xFF2B467C), dayNightProgress)

    val blendedSkyTop = lerp(lerp(meadowSkyTop, highSkyTop, skyAltitude), hillSkyTop, hillFade)
    val blendedSkyBot = lerp(lerp(meadowSkyBot, highSkyBot, skyAltitude), hillSkyBot, hillFade)

    // Shared ground/horizon geometry parameters across Parallax Strips & Foreground Meadow
    val streamBlend = (-navPanX / abs(CameraNavEngine.STREAM_PAN_X)).coerceIn(0f, 1f)
    val boulevardBlend = (navPanX / abs(CameraNavEngine.CROSSROADS_PAN_X)).coerceIn(0f, 1f)
    val baseHorizonNorm = 0.50f - (0.50f - STREAM_SCENE_HORIZON_Y) * streamBlend - 0.08f * boulevardBlend
    val foregroundGroundAlpha = (1f - ((hillFade - 0.28f) / 0.62f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
    val hillGroundScale = 1f + (navZoom - 1f) * 0.42f
    val overviewPullT = ((1f - effectiveOverviewScale) / 0.36f).coerceIn(0f, 1f)
    val wideGroundScaleX = 1f - (1f - 0.45f) * overviewPullT

    // Atmospheric Day/Night & Rain tint for the 4 Parallax strips (null in clear daylight)
    val dayNightTint = lerp(Color.White, Color(0xFF3E5B7D), dayNightProgress * 0.86f)
    val envTintColor = lerp(dayNightTint, Color(0xFF9EB4C4), weatherProgress * 0.34f)
    val parallaxColorFilter = if (dayNightProgress > 0.01f || weatherProgress > 0.01f) {
        ColorFilter.tint(envTintColor, BlendMode.Modulate)
    } else {
        null
    }
    // Gently soften saturation/alpha of the 4 background strips during Lv 1..3 macro close-up (~0.78f)
    val parallaxMacroAlpha = foregroundGroundAlpha * (1f - 0.22f * macroBlurFactor)

    var gameContainerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                gameContainerCoords = coords
            },
    ) {
        // LAYER 1: Crisp Sky, Stars, Sun/Moon, Drifting Clouds, High-Sky & Distant Hill of Knowledge
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (!size.isSafeCanvasSize()) return@Canvas
            val drift = driftState.value
            val verticalPanPx = cameraPanY * h * centralMeadowWeight

            drawRect(Brush.verticalGradient(listOf(blendedSkyTop, blendedSkyBot)))

        // Parallax camera shift for sky celestial bodies & drifting clouds
        val skyParallaxX = -navPanX * w * 0.32f
        val skyParallaxY = (if (navPanY > 0f) -navPanY * h * 0.14f else -navPanY * h * 0.38f) +
            verticalPanPx * 0.15f

        // Twinkling stars at night
        if (dayNightProgress > 0.35f) {
            val starAlpha = ((dayNightProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
            val starSpots = listOf(
                0.15f to 0.14f, 0.34f to 0.22f, 0.56f to 0.12f,
                0.76f to 0.19f, 0.88f to 0.28f, 0.22f to 0.35f,
            )
            starSpots.forEachIndexed { idx, (sx, sy) ->
                val pulse = 0.5f + 0.5f * sin(drift * 18f + idx)
                val px = ((w * sx + skyParallaxX * 0.4f) % w + w) % w
                val py = ((h * sy + skyParallaxY * 0.35f) % (h * 0.65f) + h * 0.65f) % (h * 0.65f)
                drawCircle(Color.White.copy(alpha = starAlpha * pulse), 5f, Offset(px, py))
            }
        }

        // Standard Sun / Moon body synchronized with GroundShadowEngine directional lighting arc
        val meadowSunAlpha = (1f - hillFade * 1.25f).coerceIn(0f, 1f)
        if (meadowSunAlpha > 0.01f) {
            val celestial = GroundShadowEngine.computeCelestialLight(
                dayNightProgress = dayNightProgress,
                weatherProgress = weatherProgress,
            )
            val bodyCenter = Offset(
                x = w * celestial.lightNormX + skyParallaxX,
                y = h * celestial.lightNormY + (1f - cameraPanProgress) * 48f + skyParallaxY,
            )
            val visAlpha = (celestial.celestialAlpha * meadowSunAlpha).coerceIn(0.05f, 1f)
            if (!celestial.isMoonlight) {
                val sunR = (44f * envZoomScale).coerceAtLeast(1f)
                val sunHaloR = safeGradientRadius(sunR * 2.4f)
                if (bodyCenter.isFinitePoint()) {
                    drawCircle(
                        brush = safeRadialGradient(
                            colors = listOf(
                                Color(0xFFFFE57F).copy(alpha = 0.45f * visAlpha),
                                Color(0xFFFFF59D).copy(alpha = 0.14f * visAlpha),
                                Color.Transparent,
                            ),
                            center = bodyCenter,
                            radius = sunHaloR,
                        ),
                        radius = sunHaloR,
                        center = bodyCenter,
                    )
                    drawCircle(
                        color = Color(0xFFFFD84D).copy(alpha = visAlpha),
                        radius = sunR,
                        center = bodyCenter,
                    )
                }
            } else {
                val moonR = (36f * envZoomScale).coerceAtLeast(1f)
                val moonHaloR = safeGradientRadius(moonR * 2.5f)
                if (bodyCenter.isFinitePoint()) {
                    drawCircle(
                        brush = safeRadialGradient(
                            colors = listOf(
                                Color(0xFFDCEBFF).copy(alpha = 0.36f * visAlpha),
                                Color(0xFFB3D4FF).copy(alpha = 0.10f * visAlpha),
                                Color.Transparent,
                            ),
                            center = bodyCenter,
                            radius = moonHaloR,
                        ),
                        radius = moonHaloR,
                        center = bodyCenter,
                    )
                    drawCircle(
                        color = Color(0xFFFFF8D6).copy(alpha = visAlpha),
                        radius = moonR,
                        center = bodyCenter,
                    )
                }
            }
        }

        // Drifting background clouds with horizontal & vertical parallax
        val cloudColor = lerp(Color.White, Color(0xFF7D90A3), weatherProgress).copy(alpha = 0.88f)
        val wrapW = w + 260f
        val c1x = (((drift * wrapW + skyParallaxX) % wrapW) + wrapW) % wrapW - 130f
        val c2x = ((((drift + 0.48f) % 1f) * wrapW + skyParallaxX) % wrapW + wrapW) % wrapW - 130f

        // Distant rainstorm sheet-flash & forked lightning bolt far on the horizon behind parallax woodland
        val flashIntensity = lightningFlashAnim.value
        if (isNaturalRainActive && flashIntensity > 0.01f) {
            val horizonClipY = (h * baseHorizonNorm.coerceIn(0.18f, 0.72f) + verticalPanPx * 0.45f)
                .coerceIn(h * 0.16f, h * 0.85f)
            val boltOriginX = w * lightningNormX + skyParallaxX * 0.45f
            val glowCenter = Offset(boltOriginX, (h * 0.19f + skyParallaxY * 0.5f).coerceIn(0f, horizonClipY))
            val glowRadius = safeGradientRadius(w * 0.44f)
            if (glowCenter.isFinitePoint()) {
                // Soft distant sky illumination behind storm clouds
                drawRect(
                    color = Color(0xFFDCEEFF).copy(alpha = 0.12f * flashIntensity),
                    topLeft = Offset.Zero,
                    size = Size(w, horizonClipY),
                )
                drawCircle(
                    brush = safeRadialGradient(
                        colors = listOf(
                            Color(0xFFEFF6FF).copy(alpha = 0.46f * flashIntensity),
                            Color(0xFF93C5FD).copy(alpha = 0.20f * flashIntensity),
                            Color.Transparent,
                        ),
                        center = glowCenter,
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = glowCenter,
                )
            }
            clipRect(left = 0f, top = 0f, right = w, bottom = horizonClipY) {
                drawDistantLightningBolt(
                    originX = boltOriginX,
                    startY = (h * 0.06f + skyParallaxY * 0.4f).coerceAtLeast(8f),
                    endY = (horizonClipY - 4f).coerceAtLeast(h * 0.28f),
                    seed = lightningSeed,
                    alpha = flashIntensity,
                )
            }
        }

        drawCloud(Offset(c1x, h * 0.16f + skyParallaxY), 42f * envZoomScale, cloudColor)
        drawCloud(Offset(c2x, h * 0.25f + skyParallaxY), 32f * envZoomScale, cloudColor)

        // High-Sky Rainbow & Fluffy Altitude Clouds (SKY_OF_KNOWLEDGE anchored at navPanY = SKY_PAN_Y)
        val skyWorldOffsetY = (CameraNavEngine.SKY_PAN_Y - navPanY) * h
        if (skyAltitude > 0.01f || skyWorldOffsetY > -h * 1.10f) {
            val skyLayerAlpha = skyAltitude.coerceIn(0f, 1f)
            val skyLayerX = -navPanX * w * 0.35f
            val partAmount = skyCloudPartOffset.coerceIn(0f, 1f)
            val partShiftPx = partAmount * w * 0.19f
            withTransform({
                translate(left = skyLayerX, top = skyWorldOffsetY)
            }) {
                // Warm golden sunbeams / shimmering stars unveiled behind parted clouds when toddler speaks loudly
                if (partAmount > 0.02f && skyLayerAlpha > 0.05f) {
                    val revealAlpha = (partAmount * skyLayerAlpha).coerceIn(0f, 1f)
                    val burstCenter = Offset(w * 0.50f, h * 0.30f)
                    if (dayNightProgress < 0.65f && burstCenter.isFinitePoint()) {
                        val sunReveal = revealAlpha * (1f - dayNightProgress * 0.85f).coerceIn(0.25f, 1f)
                        val burstR = safeGradientRadius(w * 0.34f)
                        drawCircle(
                            brush = safeRadialGradient(
                                colors = listOf(
                                    Color(0xFFFFF59D).copy(alpha = 0.62f * sunReveal),
                                    Color(0xFFFFE082).copy(alpha = 0.24f * sunReveal),
                                    Color.Transparent,
                                ),
                                center = burstCenter,
                                radius = burstR,
                            ),
                            radius = burstR,
                            center = burstCenter,
                        )
                        val rayCount = 8
                        for (rIdx in 0 until rayCount) {
                            val angleDeg = rIdx * (360f / rayCount) + drift * 36f
                            val rad = angleDeg * (Math.PI / 180.0)
                            val innerR = 26f
                            val outerR = minOf(w, h) * (0.28f + 0.10f * partAmount)
                            val start = Offset(
                                burstCenter.x + (kotlin.math.cos(rad) * innerR).toFloat(),
                                burstCenter.y + (kotlin.math.sin(rad) * innerR).toFloat(),
                            )
                            val end = Offset(
                                burstCenter.x + (kotlin.math.cos(rad) * outerR).toFloat(),
                                burstCenter.y + (kotlin.math.sin(rad) * outerR).toFloat(),
                            )
                            drawLine(
                                color = Color(0xFFFFF59D).copy(alpha = 0.42f * sunReveal),
                                start = start,
                                end = end,
                                strokeWidth = 10f + partAmount * 8f,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Twinkling 4-point sky stars sparkling in the cleared sky gap (vivid at night, magical shimmer by day)
                    val starSpots = listOf(
                        Triple(0.42f, 0.22f, 12f),
                        Triple(0.58f, 0.20f, 14f),
                        Triple(0.50f, 0.14f, 16f),
                        Triple(0.36f, 0.34f, 10f),
                        Triple(0.64f, 0.32f, 11f),
                    )
                    starSpots.forEachIndexed { idx, (sx, sy, baseR) ->
                        val twinkle = 0.55f + 0.45f * sin(drift * 48f + idx * 1.4f)
                        val sr = baseR * (0.85f + 0.45f * partAmount) * twinkle
                        val sc = Offset(w * sx, h * sy)
                        val starAlpha = revealAlpha * (0.60f + 0.35f * dayNightProgress) * twinkle
                        val starPath = Path().apply {
                            moveTo(sc.x, sc.y - sr)
                            lineTo(sc.x + sr * 0.32f, sc.y - sr * 0.32f)
                            lineTo(sc.x + sr, sc.y)
                            lineTo(sc.x + sr * 0.32f, sc.y + sr * 0.32f)
                            lineTo(sc.x, sc.y + sr)
                            lineTo(sc.x - sr * 0.32f, sc.y + sr * 0.32f)
                            lineTo(sc.x - sr, sc.y)
                            lineTo(sc.x - sr * 0.32f, sc.y - sr * 0.32f)
                            close()
                        }
                        drawPath(
                            path = starPath,
                            color = Color(0xFFFFFDE7).copy(alpha = starAlpha.coerceIn(0f, 0.95f)),
                        )
                    }
                }

                drawArc(
                    color = Color(0x55FF6B9D).copy(alpha = 0.34f * skyLayerAlpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.1f, h * 0.18f),
                    size = Size(w * 0.8f, h * 0.5f),
                    style = Stroke(22f),
                )
                drawArc(
                    color = Color(0x44FFD54F).copy(alpha = 0.32f * skyLayerAlpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.12f, h * 0.205f),
                    size = Size(w * 0.76f, h * 0.47f),
                    style = Stroke(14f),
                )
                // Drifting upper sky clouds that gently part left/right when skyCloudPartOffset rises
                val driftCloud1X = ((drift * (w + 220f)) - 110f)
                val driftCloud1Part = if (driftCloud1X < w * 0.5f) -partShiftPx else partShiftPx
                drawCloud(
                    center = Offset(driftCloud1X + driftCloud1Part, h * 0.25f),
                    r = 58f,
                    color = Color.White.copy(alpha = 0.9f * skyLayerAlpha),
                )
                val driftCloud2X = (((drift + 0.5f) % 1f) * (w + 220f) - 110f)
                val driftCloud2Part = if (driftCloud2X < w * 0.5f) -partShiftPx else partShiftPx
                drawCloud(
                    center = Offset(driftCloud2X + driftCloud2Part, h * 0.45f),
                    r = 46f,
                    color = Color.White.copy(alpha = 0.85f * skyLayerAlpha),
                )
                // Symmetric framing sky clouds flanking the center that visibly part apart on loud voices
                drawCloud(
                    center = Offset(w * 0.26f - partShiftPx, h * 0.29f + sin(drift * 6.28f) * 6f),
                    r = 52f,
                    color = Color.White.copy(alpha = 0.88f * skyLayerAlpha),
                )
                drawCloud(
                    center = Offset(w * 0.74f + partShiftPx, h * 0.27f - sin(drift * 6.28f) * 6f),
                    r = 54f,
                    color = Color.White.copy(alpha = 0.88f * skyLayerAlpha),
                )
            }
        }

        // Distant Hill of Knowledge Depth Layer (zooms forward & clarifies behind the Knowledge Tree)
        val involvesHill = hillFade > 0.005f ||
            activeScene == WorldScene.HILL_OF_KNOWLEDGE ||
            cameraNav.currentScene == WorldScene.HILL_OF_KNOWLEDGE ||
            cameraNav.targetScene == WorldScene.HILL_OF_KNOWLEDGE
        if (involvesHill) {
            val hillAlpha = (hillFade * 1.12f).coerceIn(0f, 1f)
            val hillProgress = ((navZoom - 1.0f) / (CameraNavEngine.HILL_ZOOM_MULTIPLIER - 1.0f)).coerceIn(0f, 1f)
            val hillScale = 0.74f + hillProgress * 0.26f
            val hillShiftX = (CameraNavEngine.HILL_PAN_X - navPanX) * w * 0.45f
            val hillShiftY = (CameraNavEngine.HILL_PAN_Y - navPanY) * h * 0.45f

            withTransform({
                translate(left = hillShiftX, top = hillShiftY)
                scale(scaleX = hillScale, scaleY = hillScale, pivot = Offset(w * 0.52f, h * 0.64f))
            }) {
                // Warm golden sun & soft halo above the hill crest
                val sunPos = Offset(w * 0.72f, h * (0.24f + dayNightProgress * 0.14f))
                if (dayNightProgress < 0.65f && sunPos.isFinitePoint()) {
                    val warmAlpha = (1f - dayNightProgress * 1.1f).coerceIn(0.25f, 1f) * hillAlpha
                    val hillSunHaloR = safeGradientRadius(w * 0.34f)
                    drawCircle(
                        brush = safeRadialGradient(
                            colors = listOf(
                                Color(0xFFFFE57F).copy(alpha = 0.55f * warmAlpha),
                                Color(0xFFFFF59D).copy(alpha = 0.18f * warmAlpha),
                                Color.Transparent,
                            ),
                            center = sunPos,
                            radius = hillSunHaloR,
                        ),
                        radius = hillSunHaloR,
                        center = sunPos,
                    )
                    drawCircle(Color(0xFFFFDF5D).copy(alpha = warmAlpha), 42f, sunPos)
                } else {
                    drawCircle(Color(0xFFFFF8D6).copy(alpha = hillAlpha), 34f, sunPos)
                }

                val hillCloudTint = lerp(Color.White, Color(0xFF9CB2C9), weatherProgress).copy(alpha = 0.88f * hillAlpha)
                drawCloud(Offset(((drift * (w + 240f)) - 120f), h * 0.19f), 44f, hillCloudTint)
                drawCloud(Offset((((drift + 0.52f) % 1f) * (w + 240f) - 120f), h * 0.31f), 34f, hillCloudTint)

                val farHill = Path().apply {
                    moveTo(-w * 0.25f, h * 0.66f)
                    quadraticTo(w * 0.28f, h * 0.48f, w * 0.58f, h * 0.58f)
                    quadraticTo(w * 0.82f, h * 0.45f, w * 1.25f, h * 0.56f)
                    lineTo(w * 1.25f, h * 1.25f)
                    lineTo(-w * 0.25f, h * 1.25f)
                    close()
                }
                drawPath(
                    path = farHill,
                    color = lerp(Color(0xFFA6E579), Color(0xFF2F6140), dayNightProgress).copy(alpha = hillAlpha),
                )

                val midHill = Path().apply {
                    moveTo(-w * 0.25f, h * 0.74f)
                    quadraticTo(w * 0.48f, h * 0.46f, w * 1.25f, h * 0.70f)
                    lineTo(w * 1.25f, h * 1.25f)
                    lineTo(-w * 0.25f, h * 1.25f)
                    close()
                }
                drawPath(
                    path = midHill,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lerp(Color(0xFF8BE05C), Color(0xFF285C37), dayNightProgress).copy(alpha = hillAlpha),
                            lerp(Color(0xFF56BD47), Color(0xFF1B4328), dayNightProgress).copy(alpha = hillAlpha),
                        ),
                        startY = h * 0.48f,
                        endY = h,
                    ),
                )

                val nearSlope = Path().apply {
                    moveTo(-w * 0.25f, h * 0.84f)
                    quadraticTo(w * 0.34f, h * 0.76f, w * 0.72f, h * 0.82f)
                    quadraticTo(w * 0.88f, h * 0.85f, w * 1.25f, h * 0.81f)
                    lineTo(w * 1.25f, h * 1.25f)
                    lineTo(-w * 0.25f, h * 1.25f)
                    close()
                }
                drawPath(
                    path = nearSlope,
                    color = lerp(Color(0xFF4FB843), Color(0xFF173A22), dayNightProgress).copy(alpha = hillAlpha),
                )
            }
        }

        } // End Layer 1 (Sky, Celestial, Clouds, Distant Hill)

        // LAYER 2: 4 Pre-Blurred Depth-of-Field Parallax Woodland Strips in a SINGLE Canvas
        // (back-to-front: hill -> forest -> jungle -> bush). Zero real-time Modifier.blur() GPU passes
        // and zero per-frame recompositions: draws pre-blurred bokeh textures at Lv 1..6 and crisp
        // textures at Lv 7+, completely skipped when parallaxEnabled is toggled OFF.
        if (parallaxEnabled && parallaxMacroAlpha > 0.01f) {
            val stripSpecs = remember(parallaxBitmaps) {
                listOf(
                    ParallaxLayerSpec(
                        crispBitmap = parallaxBitmaps.hillCrisp,
                        blurredBitmap = parallaxBitmaps.hillBlurred,
                        vParallax = 0.46f,
                        hParallax = 0.20f,
                        heightFrac = 0.255f,
                        liftFrac = 0.050f,
                        skirtBaseColor = Color(0xFFA2CBB2),
                    ),
                    ParallaxLayerSpec(
                        crispBitmap = parallaxBitmaps.forestCrisp,
                        blurredBitmap = parallaxBitmaps.forestBlurred,
                        vParallax = 0.64f,
                        hParallax = 0.38f,
                        heightFrac = 0.225f,
                        liftFrac = 0.022f,
                        skirtBaseColor = Color(0xFF7EC06A),
                    ),
                    ParallaxLayerSpec(
                        crispBitmap = parallaxBitmaps.jungleCrisp,
                        blurredBitmap = parallaxBitmaps.jungleBlurred,
                        vParallax = 0.80f,
                        hParallax = 0.60f,
                        heightFrac = 0.200f,
                        liftFrac = 0.004f,
                        skirtBaseColor = Color(0xFF4CA84B),
                    ),
                    ParallaxLayerSpec(
                        crispBitmap = parallaxBitmaps.bushCrisp,
                        blurredBitmap = parallaxBitmaps.bushBlurred,
                        vParallax = 0.94f,
                        hParallax = 0.84f,
                        heightFrac = 0.095f,
                        liftFrac = 0.0f,
                        skirtBaseColor = Color(0xFF399E44),
                    ),
                )
            }

            val zoomHeightFactor = 0.86f + ((cameraZoom - 0.85f) / (1.80f - 0.85f)).coerceIn(0f, 1f) * 0.22f
            val navVerticalCompact = if (navPanY > 0.05f) {
                1f - (navPanY / 0.42f).coerceIn(0f, 1f) * 0.35f
            } else {
                1f
            }
            val streamHeightCompact = 1f - 0.36f * streamBlend
            val boulevardHeightCompact = 1f - 0.14f * boulevardBlend
            val stripScale = zoomHeightFactor * effectiveOverviewScale * navVerticalCompact * streamHeightCompact * boulevardHeightCompact

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val verticalPanPx = cameraPanY * h * centralMeadowWeight
                val skyShiftPx = if (navPanY < 0f) -navPanY * h * (1f - hillFade) else 0f
                val panoramaPivotPx = h * TreeGeometryHelper.PANORAMA_PIVOT_Y
                val rawGroundHorizonY = h * baseHorizonNorm + skyShiftPx + verticalPanPx
                val horizonY = if (effectiveOverviewScale < 0.999f) {
                    panoramaPivotPx + (rawGroundHorizonY - panoramaPivotPx) * effectiveOverviewScale
                } else {
                    rawGroundHorizonY
                }

                // Tight horizontal visibility bounds matched to wideGroundScaleX so Panorama Zoom
                // never draws invisible offscreen parallax tiles.
                val visibleMinX: Float
                val visibleMaxX: Float
                if (wideGroundScaleX < 0.999f) {
                    val halfSpan = 0.5f / wideGroundScaleX.coerceAtLeast(0.40f) + 0.14f
                    visibleMinX = w * (0.5f - halfSpan)
                    visibleMaxX = w * (0.5f + halfSpan)
                } else {
                    visibleMinX = -w * 0.16f
                    visibleMaxX = w * 1.16f
                }

                withTransform({
                    if (hillGroundScale > 1.001f) {
                        scale(
                            scaleX = hillGroundScale,
                            scaleY = hillGroundScale,
                            pivot = Offset(w * 0.5f, h * TreeGeometryHelper.TREE_GROUND_Y),
                        )
                        translate(left = -navPanX * w * 0.55f, top = -navPanY * h * 0.45f)
                    }
                    if (wideGroundScaleX < 0.999f) {
                        scale(
                            scaleX = wideGroundScaleX,
                            scaleY = 1f,
                            pivot = Offset(w * 0.5f, horizonY),
                        )
                    }
                }) {
                    stripSpecs.forEach { spec ->
                        val crisp = spec.crispBitmap
                        val blurred = spec.blurredBitmap
                        if (crisp == null && blurred == null) return@forEach

                        val rawLayerY = h * baseHorizonNorm + skyShiftPx + verticalPanPx * spec.vParallax
                        val layerHorizonY = if (effectiveOverviewScale < 0.999f) {
                            panoramaPivotPx + (rawLayerY - panoramaPivotPx) * effectiveOverviewScale
                        } else {
                            rawLayerY
                        }
                        if (minOf(horizonY, layerHorizonY) >= h + 140f) return@forEach

                        val fillBottomY = maxOf(horizonY + 18f, layerHorizonY + 18f)
                        val stripH = h * spec.heightFrac * stripScale
                        val liftPx = h * spec.liftFrac * stripScale
                        val baseY = layerHorizonY - liftPx + 4f
                        val scrollX = -navPanX * w * spec.hParallax
                        val skirtCol = modulateColor(spec.skirtBaseColor, envTintColor)

                        when {
                            macroBlurFactor >= 0.95f && blurred != null -> {
                                drawTiledParallaxStrip(
                                    image = blurred,
                                    baseY = baseY,
                                    stripHeightPx = stripH,
                                    scrollOffsetX = scrollX,
                                    minVisibleX = visibleMinX,
                                    maxVisibleX = visibleMaxX,
                                    fillBottomY = fillBottomY,
                                    skirtColor = skirtCol,
                                    alpha = parallaxMacroAlpha,
                                    colorFilter = parallaxColorFilter,
                                    drawSkirt = true,
                                )
                            }
                            macroBlurFactor <= 0.05f && crisp != null -> {
                                drawTiledParallaxStrip(
                                    image = crisp,
                                    baseY = baseY,
                                    stripHeightPx = stripH,
                                    scrollOffsetX = scrollX,
                                    minVisibleX = visibleMinX,
                                    maxVisibleX = visibleMaxX,
                                    fillBottomY = fillBottomY,
                                    skirtColor = skirtCol,
                                    alpha = parallaxMacroAlpha,
                                    colorFilter = parallaxColorFilter,
                                    drawSkirt = true,
                                )
                            }
                            else -> {
                                // Smooth transition across Lv 4..6: draw blurred underneath + crisp blending in
                                val primary = blurred ?: crisp ?: return@forEach
                                drawTiledParallaxStrip(
                                    image = primary,
                                    baseY = baseY,
                                    stripHeightPx = stripH,
                                    scrollOffsetX = scrollX,
                                    minVisibleX = visibleMinX,
                                    maxVisibleX = visibleMaxX,
                                    fillBottomY = fillBottomY,
                                    skirtColor = skirtCol,
                                    alpha = parallaxMacroAlpha * macroBlurFactor.coerceAtLeast(0.35f),
                                    colorFilter = parallaxColorFilter,
                                    drawSkirt = true,
                                )
                                if (crisp != null && blurred != null) {
                                    drawTiledParallaxStrip(
                                        image = crisp,
                                        baseY = baseY,
                                        stripHeightPx = stripH,
                                        scrollOffsetX = scrollX,
                                        minVisibleX = visibleMinX,
                                        maxVisibleX = visibleMaxX,
                                        fillBottomY = fillBottomY,
                                        skirtColor = skirtCol,
                                        alpha = parallaxMacroAlpha * (1f - macroBlurFactor),
                                        colorFilter = parallaxColorFilter,
                                        drawSkirt = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // LAYER 2.5: Soft Pastel Atmospheric Mist Veil (above 4 Parallax strips, strictly below 3-zone ground)
        if (foregroundGroundAlpha > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                val verticalPanPx = cameraPanY * h * centralMeadowWeight
                val skyShiftPx = if (navPanY < 0f) -navPanY * h * (1f - hillFade) else 0f
                val panoramaPivotPx = h * TreeGeometryHelper.PANORAMA_PIVOT_Y
                val rawGroundHorizonY = h * baseHorizonNorm + skyShiftPx + verticalPanPx
                val horizonY = if (effectiveOverviewScale < 0.999f) {
                    panoramaPivotPx + (rawGroundHorizonY - panoramaPivotPx) * effectiveOverviewScale
                } else {
                    rawGroundHorizonY
                }
                val rawHillHorizonY = h * baseHorizonNorm + skyShiftPx + verticalPanPx * 0.46f
                val hillLayerHorizonY = if (effectiveOverviewScale < 0.999f) {
                    panoramaPivotPx + (rawHillHorizonY - panoramaPivotPx) * effectiveOverviewScale
                } else {
                    rawHillHorizonY
                }

                if (minOf(horizonY, hillLayerHorizonY) < h + 120f) {
                    val mistAlpha = (0.06f + 0.24f * macroBlurFactor) * foregroundGroundAlpha
                    if (mistAlpha > 0.005f) {
                        val mistTint = lerp(blendedSkyBot, Color.White, (1f - dayNightProgress) * 0.32f)
                        val mistBottomY = maxOf(horizonY + 10f, hillLayerHorizonY + 10f)
                        val mistTopY = (minOf(horizonY, hillLayerHorizonY) - h * 0.36f * effectiveOverviewScale)
                            .coerceAtLeast(0f)
                        val mistSpanH = (mistBottomY - mistTopY).coerceAtLeast(1f)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color.Transparent,
                                    0.34f to mistTint.copy(alpha = mistAlpha * 0.72f),
                                    0.80f to mistTint.copy(alpha = mistAlpha),
                                    1.00f to mistTint.copy(alpha = mistAlpha * 1.06f),
                                ),
                                startY = mistTopY,
                                endY = mistBottomY,
                            ),
                            topLeft = Offset(0f, mistTopY),
                            size = Size(w, mistSpanH),
                        )
                    }
                }

                // Bottom-margin grass skirt strictly below scaled ThreeZoneGroundLayer in Panorama Overview
                if (effectiveOverviewScale < 0.999f) {
                    val scaledBottomY = panoramaPivotPx + (h - panoramaPivotPx) * effectiveOverviewScale
                    if (scaledBottomY < h) {
                        val skirtColor = lerp(Color(0xFF4BB543), Color(0xFF1A4228), dayNightProgress)
                            .copy(alpha = foregroundGroundAlpha)
                        drawRect(
                            color = skirtColor,
                            topLeft = Offset(0f, (scaledBottomY - 2f).coerceAtLeast(0f)),
                            size = Size(w, (h - scaledBottomY + 4f).coerceAtLeast(1f)),
                        )
                    }
                }
            }
        }

        // LAYER 3: Seamless 3-Zone Ground Layer (Stream Left | Meadow Center | Boulevard Right)
        // Anchored from baseHorizonNorm (0.50f at Knowledge Tree) to bottom, synchronized with
        // vertical pan, horizontal scene transition (+1f Stream / 0f Tree / -1f Boulevard),
        // panorama overview scale, and day/night + rain lighting.
        val horizontalOffsetFrac = when {
            navPanX < 0f -> (-navPanX / abs(CameraNavEngine.STREAM_PAN_X).coerceAtLeast(0.01f))
            navPanX > 0f -> -(navPanX / abs(CameraNavEngine.CROSSROADS_PAN_X).coerceAtLeast(0.01f))
            else -> 0f
        }
        val skyShiftFrac = if (navPanY < 0f) -navPanY * (1f - hillFade) else 0f
        val groundPanYFrac = (cameraPanY * centralMeadowWeight + skyShiftFrac) * effectiveOverviewScale

        if (foregroundGroundAlpha > 0.01f) {
            ThreeZoneGroundLayer(
                horizonYFrac = baseHorizonNorm,
                cameraPanYFrac = groundPanYFrac,
                horizontalOffsetFrac = horizontalOffsetFrac,
                overviewScale = effectiveOverviewScale,
                dayNightProgress = dayNightProgress,
                weatherProgress = weatherProgress,
                isStreamSceneActive = activeScene == WorldScene.STREAM_OF_KNOWLEDGE || streamBlend >= 0.95f,
                gameContainerCoordinates = gameContainerCoords,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = foregroundGroundAlpha
                        if (hillGroundScale > 1.001f) {
                            scaleX = hillGroundScale
                            scaleY = hillGroundScale
                            transformOrigin = TransformOrigin(0.5f, TreeGeometryHelper.TREE_GROUND_Y)
                            translationX = -navPanX * size.width * 0.55f
                            translationY = -navPanY * size.height * 0.45f
                        }
                    },
            )
        }

        // LAYER 4: Interactive Stream Lily Pads, Sky Whip, Cloud Drift Gap, Blowing Leaf, & Rain
        val isStreamMotionActive = foregroundGroundAlpha > 0.01f &&
            (activeScene == WorldScene.STREAM_OF_KNOWLEDGE || streamBlend > 0.02f || horizontalOffsetFrac > 0.05f)
        val lilyPadMotionClock = rememberStreamLilyPadMotionClock(
            isStreamVisible = isStreamMotionActive,
            occupiedLilyPadIds = occupiedLilyPadIds,
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            val drift = driftState.value
            val rainFall = rainFallState?.value ?: 0f

            val verticalPanPx = cameraPanY * h * centralMeadowWeight
            val panoramaPivotPx = h * TreeGeometryHelper.PANORAMA_PIVOT_Y

            // 10 floating lily pads synced 1:1 with the active round's valid randomized layout
            val leftZoneX = (-w + horizontalOffsetFrac * w)
            val streamVisibleMargin = if (effectiveOverviewScale < 0.999f) w * 2.2f else w * 1.15f
            if (foregroundGroundAlpha > 0.01f && leftZoneX > -streamVisibleMargin && leftZoneX < streamVisibleMargin) {
                val baseGroundTop = h * baseHorizonNorm
                val baseGroundHeight = (h * (1f - baseHorizonNorm)).coerceAtLeast(1f)
                val activeBankSide = StreamBankVisualBridge.activeBankSide
                val lilyPads = StreamBankVisualBridge.activeLilyPads.ifEmpty { StreamMeadowGeometry.LILY_PADS }
                val minPadY = lilyPads.minOfOrNull { it.normY } ?: 0.275f
                val maxPadY = lilyPads.maxOfOrNull { it.normY } ?: 0.850f
                val motionTimeSec = lilyPadMotionClock.timeSec

                val useDirectMeasuredBounds = streamBlend >= 0.98f &&
                    StreamBitmapTerrainMask.hasMeasuredStreamBounds &&
                    effectiveOverviewScale >= 0.999f &&
                    hillGroundScale <= 1.001f

                val drawAnimatedPad: DrawScope.(com.example.model.scenes.StreamLilyPad, Float, Float) -> Unit = { pad, cx, cy ->
                    val relT = StreamMeadowGeometry.streamProgressT(pad.normY)
                    val waterW = StreamBitmapTerrainMask.waterWidthAtNormY(pad.normY, activeBankSide)
                        ?: StreamMeadowGeometry.streamWidth(relT, activeBankSide)
                    val flowTangentX = (
                        StreamMeadowGeometry.streamCenterX((relT + 0.04f).safeCoerceIn(0f, 1f), activeBankSide) -
                            StreamMeadowGeometry.streamCenterX((relT - 0.04f).safeCoerceIn(0f, 1f), activeBankSide)
                        ) * 3.5f
                    val metrics = StreamLilyPadCatalog.computeDisplayMetrics(
                        pad = pad,
                        viewportWidthPx = w,
                        viewportHeightPx = h,
                        density = density,
                        waterWidthNorm = waterW,
                        minPadNormY = minPadY,
                        maxPadNormY = maxPadY,
                    )
                    val motion = StreamLilyPadPhysics.computePadMotion(
                        padId = pad.id,
                        timeSec = motionTimeSec,
                        widthPx = metrics.widthPx,
                        heightPx = metrics.heightPx,
                        flowTangentX = flowTangentX,
                        windStrength = windStrength,
                        landingElapsedSec = lilyPadMotionClock.landingElapsedSec(pad.id),
                    )
                    drawStreamLilyPad(
                        cx = cx,
                        cy = cy,
                        metrics = metrics,
                        bitmaps = lilyPadBitmaps,
                        dayNightProgress = dayNightProgress,
                        alpha = foregroundGroundAlpha,
                        hasLotusFallback = pad.hasLotusFlower,
                        motion = motion,
                    )
                }

                if (useDirectMeasuredBounds) {
                    lilyPads.forEach { pad ->
                        drawAnimatedPad(pad, pad.centerNormX() * w, pad.normY * h)
                    }
                } else {
                    withTransform({
                        translate(left = 0f, top = groundPanYFrac * h)
                        if (effectiveOverviewScale < 0.999f) {
                            scale(
                                scaleX = effectiveOverviewScale,
                                scaleY = effectiveOverviewScale,
                                pivot = Offset(w * 0.5f, panoramaPivotPx),
                            )
                        }
                        if (hillGroundScale > 1.001f) {
                            scale(
                                scaleX = hillGroundScale,
                                scaleY = hillGroundScale,
                                pivot = Offset(w * 0.5f, h * TreeGeometryHelper.TREE_GROUND_Y),
                            )
                            translate(left = -navPanX * w * 0.55f, top = -navPanY * h * 0.45f)
                        }
                    }) {
                        lilyPads.forEach { pad ->
                            val relT = StreamMeadowGeometry.streamProgressT(pad.normY)
                            val padU = pad.maskU ?: pad.centerNormX()
                            val padV = pad.maskV ?: relT
                            drawAnimatedPad(
                                pad,
                                leftZoneX + padU * w,
                                baseGroundTop + padV * baseGroundHeight,
                            )
                        }
                    }
                }
            }

        // Vertical Sky Whip Wind & Cloud Streaks (signed skyWhipIntensity controls travel direction:
        // > 0 ascending -> streaks move TOP -> BOTTOM; < 0 descending -> streaks move BOTTOM -> TOP)
        val whipMag = abs(cameraNav.skyWhipIntensity).coerceIn(0f, 1f)
        if (whipMag > 0.01f) {
            val dirSign = if (cameraNav.skyWhipIntensity >= 0f) 1f else -1f
            val scrollPhase = cameraNav.transitionProgress * 4.2f * dirSign
            val streakCount = 14
            for (i in 0 until streakCount) {
                val baseX = ((i * 79 + 37) % 100) / 100f * w
                val baseSeed = (i * 0.173f) % 1f
                val normY = (((baseSeed + scrollPhase) % 1f) + 1f) % 1f
                val yTop = normY * (h + 260f) - 180f
                val streakLen = (90f + (i % 4) * 55f) * (0.45f + whipMag * 0.85f)
                val strokeW = (2.5f + (i % 3) * 1.8f)
                val alpha = (0.28f + (i % 3) * 0.14f) * whipMag
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(baseX, yTop),
                    end = Offset(baseX, yTop + streakLen),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                )
            }
            // Fast passing soft cloud wisps
            for (c in 0 until 4) {
                val cx = w * (0.14f + c * 0.24f)
                val normY = ((((c * 0.27f) + scrollPhase * 0.85f) % 1f) + 1f) % 1f
                val cy = normY * (h + 240f) - 120f
                drawOval(
                    color = Color.White.copy(alpha = 0.26f * whipMag),
                    topLeft = Offset(cx - 26f, cy - 64f * whipMag),
                    size = Size(52f, 128f * whipMag + 24f),
                )
            }
        }

        // Cloud Drift Gap ("Khe trượt mây") for Ancient/Giant Trees (Lv 12..16 ONLY):
        // 3 translucent slow-drifting cloud ribbons floating across the mid-upper trunk band
        // between LOWER_ROOT and UPPER_CANOPY, accentuating massive vertical scale during pan.
        if (TreeGeometryHelper.hasCloudDriftGap(treeLevel) && centralMeadowWeight > 0.05f && skyAltitude < 0.35f) {
            val maxPan = TreeGeometryHelper.maxCameraPanY(treeLevel)
            val gapCenterWorldY = -(maxPan * 0.20f) + 0.02f
            val ribbonSpecs = listOf(
                Triple(-0.14f, 0.28f, 0.22f),
                Triple(0.02f, 0.56f, 0.26f),
                Triple(0.17f, 0.84f, 0.20f),
            )
            val mistTint = lerp(Color.White, Color(0xFFDCEBFF), dayNightProgress * 0.75f)
            ribbonSpecs.forEachIndexed { idx, (worldOffsetY, phaseOffset, baseAlpha) ->
                val rawScreenY = h * TreeGeometryHelper.worldToScreenNormY(gapCenterWorldY + worldOffsetY, cameraPanY)
                val ribbonY = if (effectiveOverviewScale < 0.999f) {
                    panoramaPivotPx + (rawScreenY - panoramaPivotPx) * effectiveOverviewScale
                } else {
                    rawScreenY
                }
                if (ribbonY in -h * 0.30f..h * 1.30f) {
                    val speedMult = 0.55f + idx * 0.18f
                    val ribbonSpanW = w + w * 0.65f
                    val ribbonCx = ((((drift * speedMult + phaseOffset) % 1f) * ribbonSpanW) - w * 0.32f)
                    val ribbonW = w * (0.48f + (idx % 2) * 0.14f) * (0.65f + 0.35f * effectiveOverviewScale)
                    val ribbonH = h * (0.095f + (idx % 2) * 0.025f) * effectiveOverviewScale
                    val ribbonAlpha = baseAlpha * centralMeadowWeight * (1f - skyAltitude)
                    drawOval(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                mistTint.copy(alpha = ribbonAlpha),
                                mistTint.copy(alpha = ribbonAlpha * 1.15f),
                                mistTint.copy(alpha = ribbonAlpha),
                                Color.Transparent,
                            ),
                            startX = ribbonCx - ribbonW * 0.5f,
                            endX = ribbonCx + ribbonW * 0.5f,
                        ),
                        topLeft = Offset(ribbonCx - ribbonW * 0.5f, ribbonY - ribbonH * 0.5f),
                        size = Size(ribbonW, ribbonH),
                    )
                    // Secondary softer wisp offset across the opposite half so the gap feels continuous
                    val twinCx = ((ribbonCx + w * 0.58f + w * 0.32f) % ribbonSpanW) - w * 0.32f
                    drawOval(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                mistTint.copy(alpha = ribbonAlpha * 0.78f),
                                mistTint.copy(alpha = ribbonAlpha * 0.92f),
                                Color.Transparent,
                            ),
                            startX = twinCx - ribbonW * 0.42f,
                            endX = twinCx + ribbonW * 0.42f,
                        ),
                        topLeft = Offset(twinCx - ribbonW * 0.42f, ribbonY - ribbonH * 0.36f + 6f),
                        size = Size(ribbonW * 0.84f, ribbonH * 0.76f),
                    )
                }
            }
        }

        // Blowing leaf in gentle breeze when near ground level
        if (skyAltitude < 0.7f && foregroundGroundAlpha > 0.2f) {
            val leafX = ((drift * 1.4f % 1f) * (w + 100f)) - 50f
            val leafY = h * 0.38f + sin(drift * 16f) * 28f - navPanY * h * 0.45f + verticalPanPx * 0.65f
            drawOval(
                color = Color(0xFF7AE05A).copy(alpha = (1f - skyAltitude) * foregroundGroundAlpha),
                topLeft = Offset(leafX, leafY),
                size = Size(22f, 12f),
            )
        }

        // Falling raindrops when weather slider > 0.35 — slant and drift along the live wind direction!
        if (weatherProgress > 0.35f) {
            val windDir = if (windDirection >= 0f) 1f else -1f
            val isGaleRain = windLevel == com.example.model.WindLevel.GALE
            val dropCount = (weatherProgress * 32 + windStrength * 16 + if (isGaleRain) 22 else 0)
                .toInt()
                .coerceIn(8, 66)
            val slantDx = windDir * (3f + windStrength * 34f)
            val dropDy = 20f + windStrength * 11f
            val speedMul = if (isGaleRain) 1.38f else (1.0f + windStrength * 0.25f)
            val horizontalTravelPx = windDir * (w * (0.04f + windStrength * 0.42f))
            val margin = w * 0.25f
            val spanW = w + margin * 2f
            val dropAlpha = if (isGaleRain) 0.78f else 0.60f
            val dropStroke = if (isGaleRain) 3.4f else 2.9f
            for (i in 0 until dropCount) {
                val fallFrac = ((rainFall * speedMul + i * 0.137f) % 1f + 1f) % 1f
                val baseX = ((i * 73 + 19) % 100) / 100f * spanW
                val shiftedX = (((baseX + fallFrac * horizontalTravelPx) % spanW) + spanW) % spanW - margin
                val ry = fallFrac * h * 0.92f
                drawLine(
                    color = Color(0xFFCBEFFF).copy(alpha = dropAlpha),
                    start = Offset(shiftedX, ry),
                    end = Offset(shiftedX + slantDx, ry + dropDy),
                    strokeWidth = dropStroke,
                    cap = StrokeCap.Round,
                )
            }
        }

        // 10-second Magical Rainbow Rain ("Mưa Cầu Vồng") triggered by completing "Giai Điệu Gọi Mưa"
        if (rainbowRainRemainingSec > 0f && skyAltitude < 0.7f && foregroundGroundAlpha > 0.2f) {
            val fadeOut = (rainbowRainRemainingSec / 1.5f).coerceIn(0f, 1f)
            val fadeIn = ((10f - rainbowRainRemainingSec) / 0.6f).coerceIn(0f, 1f)
            val rbAlpha = (fadeIn * fadeOut * foregroundGroundAlpha).coerceIn(0f, 1f)
            val rainbowBands = listOf(
                Color(0xFFFF6B6B),
                Color(0xFFFFA726),
                Color(0xFFFFEE58),
                Color(0xFF66BB6A),
                Color(0xFF42A5F5),
                Color(0xFF7E57C2),
                Color(0xFFEC407A),
            )
            // Soft 7-band pastel rainbow arch shimmering over the Knowledge Tree
            val archTopY = h * 0.12f - navPanY * h * 0.35f
            rainbowBands.forEachIndexed { idx, bandColor ->
                val inset = idx * 10f
                drawArc(
                    color = bandColor.copy(alpha = 0.42f * rbAlpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.05f + inset, archTopY + inset),
                    size = Size((w * 0.90f - inset * 2f).coerceAtLeast(24f), (h * 0.46f - inset * 1.4f).coerceAtLeast(24f)),
                    style = Stroke(width = 11f, cap = StrokeCap.Round),
                )
            }
            // Sparkling multi-colored rainbow raindrops softly following the breeze direction
            val rbDir = if (windDirection >= 0f) 1f else -1f
            val rbSlantDx = rbDir * (3f + windStrength * 18f)
            val rainbowDropCount = 34
            for (i in 0 until rainbowDropCount) {
                val fallFrac = ((rainFall * 1.15f + i * 0.17f) % 1f + 1f) % 1f
                val rx = ((((i * 59 + 13) % 100) / 100f * w + fallFrac * rbDir * w * windStrength * 0.18f) % w + w) % w
                val ry = fallFrac * h * 0.90f
                val dropColor = rainbowBands[i % rainbowBands.size]
                drawLine(
                    color = dropColor.copy(alpha = 0.76f * rbAlpha),
                    start = Offset(rx, ry),
                    end = Offset(rx + rbSlantDx, ry + 20f),
                    strokeWidth = 3.8f,
                    cap = StrokeCap.Round,
                )
                if (i % 4 == 0) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.65f * rbAlpha),
                        radius = 3.2f,
                        center = Offset(rx + rbSlantDx, ry + 20f),
                    )
                }
            }
        }
        }
    }
}

private data class ParallaxLayerSpec(
    val crispBitmap: ImageBitmap?,
    val blurredBitmap: ImageBitmap?,
    val vParallax: Float,
    val hParallax: Float,
    val heightFrac: Float,
    val liftFrac: Float,
    val skirtBaseColor: Color,
)

private data class ParallaxBackgroundBitmaps(
    val hillCrisp: ImageBitmap?,
    val hillBlurred: ImageBitmap?,
    val forestCrisp: ImageBitmap?,
    val forestBlurred: ImageBitmap?,
    val jungleCrisp: ImageBitmap?,
    val jungleBlurred: ImageBitmap?,
    val bushCrisp: ImageBitmap?,
    val bushBlurred: ImageBitmap?,
)

/**
 * Generates a soft-focus bokeh [ImageBitmap] ONCE at load time by downscaling the static parallax
 * strip and applying a fast separable box blur on premultiplied RGBA pixels. Zero runtime GPU blur!
 */
private fun createPreBlurredParallaxBitmap(
    source: Bitmap,
    downsampleFactor: Int,
    radius: Int,
    passes: Int,
): ImageBitmap? = runCatching {
    val factor = downsampleFactor.coerceAtLeast(1)
    val targetW = (source.width / factor).coerceAtLeast(16)
    val targetH = (source.height / factor).coerceAtLeast(8)
    val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
    val working = if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable) {
        scaled
    } else {
        val copied = scaled.copy(Bitmap.Config.ARGB_8888, true)
        if (copied != null) {
            if (scaled !== source) scaled.recycle()
            copied
        } else {
            return@runCatching scaled.asImageBitmap()
        }
    }

    if (radius > 0 && passes > 0) {
        val w = working.width
        val h = working.height
        val srcPixels = IntArray(w * h)
        val tmpPixels = IntArray(w * h)
        working.getPixels(srcPixels, 0, w, 0, 0, w, h)

        val window = radius * 2 + 1
        repeat(passes) {
            // Horizontal pass (wrap X seamlessly since parallax strips tile horizontally!)
            for (y in 0 until h) {
                val rowOff = y * w
                var sumA = 0
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (dx in -radius..radius) {
                    val sx = ((dx % w) + w) % w
                    val p = srcPixels[rowOff + sx]
                    val a = (p ushr 24) and 0xFF
                    sumA += a
                    sumR += ((p ushr 16) and 0xFF) * a
                    sumG += ((p ushr 8) and 0xFF) * a
                    sumB += (p and 0xFF) * a
                }
                for (x in 0 until w) {
                    val outA = (sumA / window).coerceIn(0, 255)
                    tmpPixels[rowOff + x] = if (sumA > 0) {
                        val outR = (sumR / sumA).coerceIn(0, 255)
                        val outG = (sumG / sumA).coerceIn(0, 255)
                        val outB = (sumB / sumA).coerceIn(0, 255)
                        (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
                    } else {
                        0
                    }
                    val removeX = ((x - radius) % w + w) % w
                    val addX = (x + radius + 1) % w
                    val pRem = srcPixels[rowOff + removeX]
                    val aRem = (pRem ushr 24) and 0xFF
                    sumA -= aRem
                    sumR -= ((pRem ushr 16) and 0xFF) * aRem
                    sumG -= ((pRem ushr 8) and 0xFF) * aRem
                    sumB -= (pRem and 0xFF) * aRem

                    val pAdd = srcPixels[rowOff + addX]
                    val aAdd = (pAdd ushr 24) and 0xFF
                    sumA += aAdd
                    sumR += ((pAdd ushr 16) and 0xFF) * aAdd
                    sumG += ((pAdd ushr 8) and 0xFF) * aAdd
                    sumB += (pAdd and 0xFF) * aAdd
                }
            }

            // Vertical pass (clamp top/bottom edges)
            for (x in 0 until w) {
                var sumA = 0
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (dy in -radius..radius) {
                    val sy = dy.coerceIn(0, h - 1)
                    val p = tmpPixels[sy * w + x]
                    val a = (p ushr 24) and 0xFF
                    sumA += a
                    sumR += ((p ushr 16) and 0xFF) * a
                    sumG += ((p ushr 8) and 0xFF) * a
                    sumB += (p and 0xFF) * a
                }
                for (y in 0 until h) {
                    val outA = (sumA / window).coerceIn(0, 255)
                    srcPixels[y * w + x] = if (sumA > 0) {
                        val outR = (sumR / sumA).coerceIn(0, 255)
                        val outG = (sumG / sumA).coerceIn(0, 255)
                        val outB = (sumB / sumA).coerceIn(0, 255)
                        (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
                    } else {
                        0
                    }
                    val removeY = (y - radius).coerceIn(0, h - 1)
                    val addY = (y + radius + 1).coerceIn(0, h - 1)
                    val pRem = tmpPixels[removeY * w + x]
                    val aRem = (pRem ushr 24) and 0xFF
                    sumA -= aRem
                    sumR -= ((pRem ushr 16) and 0xFF) * aRem
                    sumG -= ((pRem ushr 8) and 0xFF) * aRem
                    sumB -= (pRem and 0xFF) * aRem

                    val pAdd = tmpPixels[addY * w + x]
                    val aAdd = (pAdd ushr 24) and 0xFF
                    sumA += aAdd
                    sumR += ((pAdd ushr 16) and 0xFF) * aAdd
                    sumG += ((pAdd ushr 8) and 0xFF) * aAdd
                    sumB += (pAdd and 0xFF) * aAdd
                }
            }
        }
        working.setPixels(srcPixels, 0, w, 0, 0, w, h)
    }

    working.asImageBitmap()
}.getOrNull()

private fun modulateColor(base: Color, tint: Color): Color = Color(
    red = (base.red * tint.red).coerceIn(0f, 1f),
    green = (base.green * tint.green).coerceIn(0f, 1f),
    blue = (base.blue * tint.blue).coerceIn(0f, 1f),
    alpha = base.alpha,
)

private fun DrawScope.drawTiledParallaxStrip(
    image: ImageBitmap,
    baseY: Float,
    stripHeightPx: Float,
    scrollOffsetX: Float,
    minVisibleX: Float,
    maxVisibleX: Float,
    fillBottomY: Float,
    skirtColor: Color,
    alpha: Float,
    colorFilter: ColorFilter?,
    drawSkirt: Boolean = true,
) {
    if (stripHeightPx <= 1f || image.width <= 0 || image.height <= 0 || alpha <= 0.005f) return
    val topY = baseY - stripHeightPx
    if (topY > size.height + 140f) return

    val tileW = (stripHeightPx * (image.width.toFloat() / image.height.toFloat())).coerceAtLeast(1f)
    val skirtTop = (baseY - 2f).coerceAtLeast(topY)
    if (drawSkirt && fillBottomY > skirtTop) {
        drawRect(
            color = skirtColor.copy(alpha = alpha),
            topLeft = Offset(minVisibleX, skirtTop),
            size = Size((maxVisibleX - minVisibleX).coerceAtLeast(1f), fillBottomY - skirtTop),
        )
    }

    val wrappedShift = ((scrollOffsetX % tileW) + tileW) % tileW
    val kStart = floor((minVisibleX - wrappedShift) / tileW).toInt()
    val dstHInt = ceil(stripHeightPx).toInt().coerceAtLeast(1)
    val dstWInt = ceil(tileW).toInt().coerceAtLeast(1) + 1
    val topYInt = topY.roundToInt()

    var x = wrappedShift + kStart * tileW
    var guard = 0
    while (x < maxVisibleX && guard < 20) {
        drawImage(
            image = image,
            dstOffset = IntOffset(x.roundToInt(), topYInt),
            dstSize = IntSize(dstWInt, dstHInt),
            alpha = alpha,
            colorFilter = colorFilter,
            filterQuality = FilterQuality.Low,
        )
        x += tileW
        guard++
    }
}

private fun DrawScope.drawCloud(
    center: Offset,
    r: Float,
    color: Color,
) {
    drawCircle(color, r, center)
    drawCircle(color, r * 0.78f, Offset(center.x - r * 0.85f, center.y + r * 0.16f))
    drawCircle(color, r * 0.75f, Offset(center.x + r * 0.85f, center.y + r * 0.18f))
}

private fun DrawScope.drawDistantLightningBolt(
    originX: Float,
    startY: Float,
    endY: Float,
    seed: Int,
    alpha: Float,
) {
    val spanY = (endY - startY).coerceAtLeast(36f)
    val spreadX = (size.width * 0.042f).coerceIn(14f, 44f)
    val rng = Random(seed)
    val segments = 6
    val points = ArrayList<Offset>(segments + 1)
    var curX = originX
    points.add(Offset(curX, startY))
    for (i in 1..segments) {
        val t = i.toFloat() / segments.toFloat()
        val jitter = (rng.nextFloat() * 2f - 1f) * spreadX
        curX += jitter * (0.75f + t * 0.35f)
        points.add(Offset(curX, startY + spanY * t))
    }

    val mainPath = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            lineTo(points[i].x, points[i].y)
        }
    }
    // Outer translucent atmospheric glow
    drawPath(
        path = mainPath,
        color = Color(0xFFBFDBFE).copy(alpha = 0.52f * alpha),
        style = Stroke(width = 7.5f, cap = StrokeCap.Round),
    )
    // Inner luminous distant bolt core
    drawPath(
        path = mainPath,
        color = Color(0xFFF8FAFC).copy(alpha = 0.92f * alpha),
        style = Stroke(width = 2.4f, cap = StrokeCap.Round),
    )

    // 2 small distant forked branches off the main lightning spine
    val forkIndices = listOf(2, 4)
    forkIndices.forEachIndexed { idx, pIdx ->
        if (pIdx < points.lastIndex) {
            val base = points[pIdx]
            val dir = if ((seed + idx) % 2 == 0) 1f else -1f
            val mid = Offset(base.x + dir * spreadX * 0.65f, base.y + spanY * 0.11f)
            val tip = Offset(mid.x + dir * spreadX * 0.55f, mid.y + spanY * 0.12f)
            val branchPath = Path().apply {
                moveTo(base.x, base.y)
                lineTo(mid.x, mid.y)
                lineTo(tip.x, tip.y)
            }
            drawPath(
                path = branchPath,
                color = Color(0xFFBFDBFE).copy(alpha = 0.36f * alpha),
                style = Stroke(width = 4.2f, cap = StrokeCap.Round),
            )
            drawPath(
                path = branchPath,
                color = Color(0xFFF8FAFC).copy(alpha = 0.72f * alpha),
                style = Stroke(width = 1.4f, cap = StrokeCap.Round),
            )
        }
    }
}
