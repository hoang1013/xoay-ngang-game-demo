package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import com.example.model.safeCoerceIn
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.model.DepthLane
import com.example.model.EntityAnchor
import com.example.model.EntityWorldScaleConfig
import com.example.model.SkyBubblePopSparkle
import com.example.model.SkyMusicBubble
import com.example.model.SkyParrotMimicState
import com.example.model.SkyParrotPhase
import com.example.model.SpeciesId
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunYellow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val RainbowBubbleColors = listOf(
    Color(0xFFFF5E7E), // Coral pink
    Color(0xFFFF9F1C), // Honey orange
    Color(0xFFFACC15), // Sunny gold
    Color(0xFF22C55E), // Meadow green
    Color(0xFF38BDF8), // Sky cyan
    Color(0xFF818CF8), // Periwinkle
    Color(0xFFE879F9), // Pastel magenta
)

/**
 * Full interactive Sky of Knowledge ("Bầu Trời Tri Thức") layer containing:
 * - Pulsing concentric sound wave rings synced to real-time [SkyParrotMimicState.micLevel]
 * - Animated helium-mimic Parrot with gliding, crest quiver, head tilt, rapid beak flapping,
 *   and celebratory 360-degree loud-voice loop-de-loop flip
 * - Friendly mic permission invite bubble beside the Parrot when `RECORD_AUDIO` is not granted
 * - Tappable rainbow [SkyMusicBubble]s blown from the Parrot's beak (+5 XP + star burst on pop)
 *
 * All visuals fade smoothly together via [entityAlpha] when opening Scene Picker or returning home.
 */
@Composable
fun SkyParrotSceneLayer(
    skyParrot: SkyParrotMimicState,
    screenWidthPx: Float,
    screenHeightPx: Float,
    entityAlpha: Float,
    onTapParrot: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onTapMusicBubble: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (screenWidthPx <= 0f || screenHeightPx <= 0f || entityAlpha <= 0.001f) return
    val density = LocalDensity.current

    val parrotSizePx = EntityWorldScaleConfig.computeDisplaySizePx(
        baseWorldUnits = EntityWorldScaleConfig.baseWorldUnitsFor(SpeciesId.PARROT),
        cameraZoom = 1.65f,
        screenHeightPx = screenHeightPx,
        depthLane = DepthLane.FOREGROUND,
        density = density.density,
    )
    val parrotCenterX = screenWidthPx * skyParrot.parrotNormX
    val parrotCenterY = screenHeightPx * skyParrot.parrotNormY

    val t = skyParrot.glideTimeSec
    val isTapChirping = skyParrot.tapChirpSec > 0f

    // Expressive animation parameters driven directly by real-time phase + micLevel / playbackLevel
    val wingFlap = when {
        isTapChirping -> sin(t * 24f) * 1.0f
        skyParrot.phase == SkyParrotPhase.MIMICKING -> sin(t * 17f) * (0.65f + skyParrot.playbackLevel * 0.35f)
        skyParrot.phase == SkyParrotPhase.LISTENING -> sin(t * 10.5f) * (0.45f + skyParrot.micLevel * 0.45f)
        else -> {
            // Occasional playful double-wing wiggle while gliding peacefully
            val periodicWiggle = if ((t % 4.6f) > 3.95f) sin(t * 22f) * 0.45f else 0f
            sin(t * 5.8f) * 0.65f + periodicWiggle
        }
    }.coerceIn(-1f, 1f)

    val beakOpen = when {
        isTapChirping -> (0.45f + 0.50f * abs(sin(t * 22f))).coerceIn(0f, 1f)
        skyParrot.phase == SkyParrotPhase.MIMICKING ->
            (0.18f + skyParrot.playbackLevel * 0.82f * (0.65f + 0.35f * abs(sin(t * 28f)))).coerceIn(0f, 1f)
        skyParrot.phase == SkyParrotPhase.LISTENING -> (0.04f + skyParrot.micLevel * 0.14f).coerceIn(0f, 0.22f)
        else -> 0.05f
    }

    val crestQuiver = when {
        isTapChirping -> sin(t * 32f) * 0.85f
        skyParrot.phase == SkyParrotPhase.LISTENING -> sin(t * 28f) * (0.28f + skyParrot.micLevel * 0.72f)
        skyParrot.phase == SkyParrotPhase.MIMICKING -> sin(t * 24f) * (0.35f + skyParrot.playbackLevel * 0.65f)
        else -> sin(t * 4.0f) * 0.08f
    }

    val headTiltDeg = when (skyParrot.phase) {
        SkyParrotPhase.LISTENING -> 13f + skyParrot.micLevel * 7f
        SkyParrotPhase.MIMICKING -> sin(t * 11f) * (6f + skyParrot.playbackLevel * 6f)
        else -> sin(t * 2.2f) * 3.5f
    }

    // Smooth cubic ease for celebratory 360-degree flip when peakVoiceLevel is high
    val flipRotationDeg = if (skyParrot.isFlipping) {
        val u = skyParrot.flipProgress.coerceIn(0f, 1f)
        val eased = if (u < 0.5f) 4f * u * u * u else 1f - (-2f * u + 2f).let { it * it * it } / 2f
        360f * eased
    } else {
        0f
    }

    // Parrot bounces slightly closer during MIMICKING & surges gently on celebratory flip
    val parrotScale = when {
        skyParrot.isFlipping -> 1.12f + sin(skyParrot.flipProgress * PI.toFloat()) * 0.14f
        skyParrot.phase == SkyParrotPhase.MIMICKING -> 1.10f + skyParrot.playbackLevel * 0.08f
        skyParrot.phase == SkyParrotPhase.LISTENING -> 1.03f + skyParrot.micLevel * 0.06f
        isTapChirping -> 1.08f
        else -> 1.0f
    }

    val bodyGlideTiltDeg = when (skyParrot.phase) {
        SkyParrotPhase.IDLE_GLIDING -> cos(t * 0.58f) * 6.5f
        SkyParrotPhase.LISTENING -> -5.5f - skyParrot.micLevel * 3.5f
        SkyParrotPhase.MIMICKING -> sin(t * 12f) * 5.0f
        SkyParrotPhase.COOLDOWN -> 0f
    }

    val isBlinking = (t % 4.3f) > 4.16f && skyParrot.phase != SkyParrotPhase.MIMICKING

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(entityAlpha),
    ) {
        // 1. Soft Sound Wave Rings (2..3 ripples synced to micLevel), Idle Inviting Music Note, and Pop Star Sparkles
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(2.0f),
        ) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            // Listening sound-wave rings radiating softly around the Parrot
            val waveIntensity = when (skyParrot.phase) {
                SkyParrotPhase.LISTENING -> maxOf(0.24f, skyParrot.micLevel)
                SkyParrotPhase.MIMICKING -> skyParrot.playbackLevel * 0.55f
                else -> if (skyParrot.micLevel > 0.08f) skyParrot.micLevel * 0.7f else 0f
            }.coerceIn(0f, 1f)

            if (waveIntensity > 0.04f) {
                val ringColors = listOf(
                    Color(0xFF38BDF8),
                    Color(0xFFFDE047),
                    Color(0xFFFB7185),
                )
                val baseRadius = parrotSizePx * 0.48f
                val maxExpand = parrotSizePx * (0.65f + waveIntensity * 0.72f)
                for (ringIdx in 0 until 3) {
                    val phaseOffset = (t * (0.95f + waveIntensity * 0.65f) + ringIdx / 3f) % 1f
                    val radius = baseRadius + phaseOffset * maxExpand
                    val ringAlpha = (1f - phaseOffset) * (0.28f + waveIntensity * 0.44f)
                    val strokeW = (5.5f + waveIntensity * 5.5f) * (1f - phaseOffset * 0.45f)
                    drawCircle(
                        color = ringColors[ringIdx].copy(alpha = ringAlpha.coerceIn(0f, 0.78f)),
                        radius = radius,
                        center = Offset(parrotCenterX, parrotCenterY),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round),
                    )
                }
            }

            // Gentle inviting little music note floating near Parrot while IDLE_GLIDING (and mic granted)
            if (skyParrot.phase == SkyParrotPhase.IDLE_GLIDING && skyParrot.isMicPermissionGranted) {
                val cycle = (t * 0.45f) % 1f
                val noteAlpha = sin(cycle * PI.toFloat()).coerceIn(0f, 1f) * 0.85f
                if (noteAlpha > 0.05f) {
                    val dir = if (skyParrot.facingRight) 1f else -1f
                    val noteCenter = Offset(
                        x = parrotCenterX + dir * (parrotSizePx * 0.48f + cycle * 26f) + sin(cycle * 6f) * 8f,
                        y = parrotCenterY - parrotSizePx * 0.34f - cycle * 34f,
                    )
                    drawMusicalNoteGlyph(
                        center = noteCenter,
                        scalePx = 14f,
                        color = Color(0xFFFFFBEB).copy(alpha = noteAlpha),
                        outlineColor = Color(0xFF0284C7).copy(alpha = noteAlpha * 0.85f),
                        doubleNote = ((t / 2.2f).toInt() % 2 == 0),
                    )
                }
            }

            // Star bursts from popped rainbow music bubbles
            skyParrot.popSparkles.forEach { sp ->
                drawPopStarSparkle(
                    sparkle = sp,
                    screenWidth = w,
                    screenHeight = h,
                    densityScale = density.density,
                )
            }
        }

        // 2. Animated Sky Parrot Character (tappable >= 48dp; flaps & chirps even if mic is denied)
        val (pLeft, pTop) = EntityWorldScaleConfig.computeTopLeftPx(
            anchorXPx = parrotCenterX,
            anchorYPx = parrotCenterY,
            boxWidthPx = parrotSizePx,
            boxHeightPx = parrotSizePx,
            anchor = EntityAnchor.CENTER,
        )
        val parrotCd = stringResource(R.string.cd_sky_parrot)
        val parrotInteraction = remember { MutableInteractionSource() }
        Canvas(
            modifier = Modifier
                .zIndex(3.0f)
                .offset { IntOffset(pLeft.roundToInt(), pTop.roundToInt()) }
                .size(with(density) { parrotSizePx.toDp() }.coerceAtLeast(56.dp))
                .graphicsLayer {
                    scaleX = (if (skyParrot.facingRight) 1f else -1f) * parrotScale
                    scaleY = parrotScale
                    rotationZ = bodyGlideTiltDeg + flipRotationDeg
                }
                .semantics {
                    contentDescription = parrotCd
                    role = Role.Button
                }
                .clickable(
                    interactionSource = parrotInteraction,
                    indication = null,
                    onClick = onTapParrot,
                )
                .testTag("sky_parrot_character"),
        ) {
            val r = minOf(size.width, size.height) * 0.37f
            drawExpressiveParrot(
                cx = size.width * 0.50f,
                cy = size.height * 0.52f,
                r = r,
                outline = Color(0xFF3E2723),
                strokeWidth = (r * 0.065f).coerceIn(2.2f, 4.5f),
                wingFlap = wingFlap,
                beakOpen = beakOpen,
                crestQuiver = crestQuiver,
                headTiltDeg = headTiltDeg,
                isBlinking = isBlinking,
            )
        }

        // 3. Friendly Mic Permission Invite Bubble beside Parrot when RECORD_AUDIO is not yet granted
        if (!skyParrot.isMicPermissionGranted) {
            val invitePulse = rememberInfiniteTransition(label = "sky_mic_invite_pulse")
            val pulseScale by invitePulse.animateFloat(
                initialValue = 0.96f,
                targetValue = 1.06f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "sky_mic_invite_scale",
            )
            val bubbleWApproxPx = with(density) { 148.dp.toPx() }
            val bubbleHApproxPx = with(density) { 54.dp.toPx() }
            val preferredOnRight = skyParrot.parrotNormX <= 0.62f
            val rawInviteX = if (preferredOnRight) {
                parrotCenterX + parrotSizePx * 0.44f
            } else {
                parrotCenterX - parrotSizePx * 0.44f - bubbleWApproxPx
            }
            val clampedInviteX = rawInviteX.safeCoerceIn(
                with(density) { 16.dp.toPx() },
                (screenWidthPx - bubbleWApproxPx - with(density) { 16.dp.toPx() }).coerceAtLeast(16f),
            )
            val clampedInviteY = (parrotCenterY - parrotSizePx * 0.44f).safeCoerceIn(
                with(density) { 24.dp.toPx() },
                (screenHeightPx - bubbleHApproxPx - with(density) { 96.dp.toPx() }).coerceAtLeast(24f),
            )
            val micInviteCd = stringResource(R.string.cd_sky_parrot_mic_invite)

            Surface(
                color = Color.White.copy(alpha = 0.95f),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(2.5.dp, SkyBlue),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .zIndex(4.2f)
                    .offset { IntOffset(clampedInviteX.roundToInt(), clampedInviteY.roundToInt()) }
                    .scale(pulseScale)
                    .defaultMinSize(minWidth = 52.dp, minHeight = 52.dp)
                    .semantics {
                        contentDescription = micInviteCd
                        role = Role.Button
                    }
                    .clickable(onClick = onRequestMicPermission)
                    .testTag("sky_parrot_mic_invite_bubble"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = CircleShape,
                        border = BorderStroke(1.8.dp, SkyBlue),
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = Color(0xFF0284C7),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.sky_parrot_mic_invite),
                        fontFamily = Baloo2FontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestInk,
                    )
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = HoneyOrange,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // 4. Rainbow Floating Music Bubbles (tappable >= 56dp, pop for +5 XP & chime)
        val bubbleCd = stringResource(R.string.cd_sky_music_bubble)
        skyParrot.musicBubbles.forEach { bubble ->
            key(bubble.uid) {
                SkyMusicBubbleItem(
                    bubble = bubble,
                    screenWidthPx = screenWidthPx,
                    screenHeightPx = screenHeightPx,
                    contentDesc = bubbleCd,
                    onClick = { onTapMusicBubble(bubble.uid) },
                    modifier = Modifier.zIndex(4.0f),
                )
            }
        }

        // 5. Floating "+5 XP" badges where bubbles were popped
        skyParrot.xpFloats.forEach { xf ->
            key(xf.uid) {
                val p = xf.progress
                val alpha = (1f - p * p).coerceIn(0f, 1f)
                val xPx = screenWidthPx * xf.normX - with(density) { 28.dp.toPx() }
                val yPx = screenHeightPx * xf.normY - with(density) { 18.dp.toPx() }
                Surface(
                    color = SunYellow.copy(alpha = 0.95f * alpha),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.6.dp, Color.White.copy(alpha = alpha)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .zIndex(5.0f)
                        .offset { IntOffset(xPx.roundToInt(), yPx.roundToInt()) }
                        .alpha(alpha),
                ) {
                    Text(
                        text = stringResource(R.string.sky_bubble_xp_badge, xf.xpAmount),
                        fontFamily = Baloo2FontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SkyMusicBubbleItem(
    bubble: SkyMusicBubble,
    screenWidthPx: Float,
    screenHeightPx: Float,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val bubbleDiameterDp = (bubble.radiusDp * 2f).dp.coerceAtLeast(56.dp)
    val diameterPx = with(density) { bubbleDiameterDp.toPx() }
    val leftPx = screenWidthPx * bubble.normX - diameterPx * 0.5f
    val topPx = screenHeightPx * bubble.normY - diameterPx * 0.5f
    val wobbleScaleX = 1f + sin(bubble.ageSec * 4.2f + bubble.wobblePhase) * 0.055f
    val wobbleScaleY = 1f - sin(bubble.ageSec * 4.2f + bubble.wobblePhase) * 0.055f
    val accent = RainbowBubbleColors[bubble.colorIndex.mod(RainbowBubbleColors.size)]
    val secondary = RainbowBubbleColors[(bubble.colorIndex + 2).mod(RainbowBubbleColors.size)]
    val interaction = remember { MutableInteractionSource() }

    Canvas(
        modifier = modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(bubbleDiameterDp)
            .graphicsLayer {
                scaleX = wobbleScaleX
                scaleY = wobbleScaleY
                alpha = bubble.alpha
            }
            .semantics {
                contentDescription = contentDesc
                role = Role.Button
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .testTag("sky_music_bubble_${bubble.uid}"),
    ) {
        if (!size.isSafeCanvasSize()) return@Canvas
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val r = safeGradientRadius(minOf(size.width, size.height) * 0.44f)

        // Iridescent rainbow soap bubble interior
        drawCircle(
            brush = safeRadialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.88f),
                    accent.copy(alpha = 0.28f),
                    secondary.copy(alpha = 0.42f),
                ),
                center = Offset(cx - r * 0.22f, cy - r * 0.24f),
                radius = safeGradientRadius(r * 1.15f),
            ),
            radius = r,
            center = Offset(cx, cy),
        )

        // Vivid rainbow rim ring
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(accent, Color.White, secondary, accent),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r),
            ),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 3.2.dp.toPx()),
        )

        // Glossy specular bubble highlight crescent
        drawArc(
            color = Color.White.copy(alpha = 0.85f),
            startAngle = 205f,
            sweepAngle = 58f,
            useCenter = false,
            topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
            size = Size(r * 1.44f, r * 1.44f),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.75f),
            radius = r * 0.11f,
            center = Offset(cx + r * 0.42f, cy + r * 0.44f),
        )

        // Musical note inside the bubble
        drawMusicalNoteGlyph(
            center = Offset(cx, cy + r * 0.04f),
            scalePx = r * 0.54f,
            color = accent,
            outlineColor = Color.White,
            doubleNote = bubble.noteStyle != 0,
        )
    }
}

private fun DrawScope.drawMusicalNoteGlyph(
    center: Offset,
    scalePx: Float,
    color: Color,
    outlineColor: Color,
    doubleNote: Boolean,
) {
    val headR = scalePx * 0.32f
    val stemH = scalePx * 1.12f
    val stemStroke = (scalePx * 0.16f).coerceAtLeast(2.4f)

    if (!doubleNote) {
        val headCenter = Offset(center.x - scalePx * 0.14f, center.y + scalePx * 0.34f)
        val stemTop = Offset(headCenter.x + headR * 0.85f, headCenter.y - stemH)
        // White halo for crisp legibility against bright sky & bubbles
        drawLine(
            color = outlineColor,
            start = Offset(headCenter.x + headR * 0.85f, headCenter.y),
            end = stemTop,
            strokeWidth = stemStroke + 2.4f,
            cap = StrokeCap.Round,
        )
        val flag = Path().apply {
            moveTo(stemTop.x, stemTop.y)
            quadraticTo(
                stemTop.x + scalePx * 0.65f,
                stemTop.y + scalePx * 0.18f,
                stemTop.x + scalePx * 0.48f,
                stemTop.y + scalePx * 0.62f,
            )
        }
        drawPath(flag, outlineColor, style = Stroke(width = stemStroke + 2.4f, cap = StrokeCap.Round))
        drawOval(
            color = outlineColor,
            topLeft = Offset(headCenter.x - headR - 1.4f, headCenter.y - headR * 0.78f - 1.4f),
            size = Size((headR + 1.4f) * 2.15f, (headR * 0.78f + 1.4f) * 2f),
        )
        // Foreground vivid note
        drawLine(
            color = color,
            start = Offset(headCenter.x + headR * 0.85f, headCenter.y),
            end = stemTop,
            strokeWidth = stemStroke,
            cap = StrokeCap.Round,
        )
        drawPath(flag, color, style = Stroke(width = stemStroke, cap = StrokeCap.Round))
        drawOval(
            color = color,
            topLeft = Offset(headCenter.x - headR, headCenter.y - headR * 0.78f),
            size = Size(headR * 2.15f, headR * 1.56f),
        )
    } else {
        val leftHead = Offset(center.x - scalePx * 0.42f, center.y + scalePx * 0.38f)
        val rightHead = Offset(center.x + scalePx * 0.28f, center.y + scalePx * 0.26f)
        val leftTop = Offset(leftHead.x + headR * 0.82f, leftHead.y - stemH * 0.96f)
        val rightTop = Offset(rightHead.x + headR * 0.82f, rightHead.y - stemH * 0.96f)

        // Outline
        drawLine(outlineColor, Offset(leftHead.x + headR * 0.82f, leftHead.y), leftTop, stemStroke + 2.4f, StrokeCap.Round)
        drawLine(outlineColor, Offset(rightHead.x + headR * 0.82f, rightHead.y), rightTop, stemStroke + 2.4f, StrokeCap.Round)
        drawLine(outlineColor, leftTop, rightTop, stemStroke * 1.45f + 2.4f, StrokeCap.Round)
        drawCircle(outlineColor, headR + 1.5f, leftHead)
        drawCircle(outlineColor, headR + 1.5f, rightHead)

        // Foreground
        drawLine(color, Offset(leftHead.x + headR * 0.82f, leftHead.y), leftTop, stemStroke, StrokeCap.Round)
        drawLine(color, Offset(rightHead.x + headR * 0.82f, rightHead.y), rightTop, stemStroke, StrokeCap.Round)
        drawLine(color, leftTop, rightTop, stemStroke * 1.45f, StrokeCap.Round)
        drawCircle(color, headR, leftHead)
        drawCircle(color, headR, rightHead)
    }
}

private fun DrawScope.drawPopStarSparkle(
    sparkle: SkyBubblePopSparkle,
    screenWidth: Float,
    screenHeight: Float,
    densityScale: Float,
) {
    val p = sparkle.progress
    val alpha = (1f - p).coerceIn(0f, 1f)
    if (alpha <= 0.02f) return
    val cx = screenWidth * sparkle.normX
    val cy = screenHeight * sparkle.normY
    val r = sparkle.sizeDp * densityScale * (1.15f - 0.55f * p)
    val inner = r * 0.36f
    val color = RainbowBubbleColors[sparkle.colorIndex.mod(RainbowBubbleColors.size)]

    val starPath = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + inner, cy - inner)
        lineTo(cx + r, cy)
        lineTo(cx + inner, cy + inner)
        lineTo(cx, cy + r)
        lineTo(cx - inner, cy + inner)
        lineTo(cx - r, cy)
        lineTo(cx - inner, cy - inner)
        close()
    }
    rotate(degrees = p * 95f, pivot = Offset(cx, cy)) {
        drawPath(starPath, color.copy(alpha = alpha))
        drawCircle(Color.White.copy(alpha = alpha * 0.9f), r * 0.25f, Offset(cx, cy))
    }
}
