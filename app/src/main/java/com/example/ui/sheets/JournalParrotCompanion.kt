package com.example.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.JournalParrotPhase
import com.example.model.JournalParrotUiState
import com.example.ui.components.drawExpressiveParrot
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.CardWhite
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunYellow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val BranchWoodDark = Color(0xFF6B4226)
private val BranchWoodHighlight = Color(0xFF9C663D)
private val BranchLeafGreen = Color(0xFF4CAF50)
private val BranchLeafLight = Color(0xFF81C784)
private val ListeningWaveGreen = Color(0xFF2E9E5B)
private val GoldSparkle = Color(0xFFFFC107)
private val GoldNoteInk = Color(0xFFFF9800)

/**
 * Parrot companion stationed OUTSIDE the open Creature Journal book cover so it NEVER covers
 * either open page, navigation arrows, or the close button.
 *
 * Includes:
 * - Animated [drawExpressiveParrot] perched on a leafy twig with sound-wave rings (`LISTENING`),
 *   golden speaking glow (`SPEAKING_PROMPT`), and floating musical notes (`MIMICKING` / `CELEBRATING`).
 * - Compact status pill (`journal_parrot_status_pill`).
 * - Small accessible >= 48dp Mic button (`journal_parrot_mic_button`).
 */
@Composable
fun JournalParrotSideCompanion(
    parrotState: JournalParrotUiState,
    hasActiveUnlockedCreature: Boolean,
    compact: Boolean,
    verticalLayout: Boolean,
    onTapParrot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "journal_parrot_anim")
    val animCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "parrot_cycle",
    )
    val fastCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "parrot_fast_cycle",
    )

    val celebrationBurst = remember { Animatable(0f) }
    LaunchedEffect(parrotState.celebrationBurstKey) {
        if (parrotState.celebrationBurstKey > 0) {
            celebrationBurst.snapTo(0f)
            celebrationBurst.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            )
        }
    }

    val headShakeAnim = remember { Animatable(0f) }
    LaunchedEffect(parrotState.headShakeKey) {
        if (parrotState.headShakeKey > 0) {
            headShakeAnim.snapTo(0f)
            headShakeAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 760, easing = LinearEasing),
            )
            headShakeAnim.snapTo(0f)
        }
    }

    val parrotBoxSize = if (compact) 78.dp else 96.dp
    val bubbleText = when {
        parrotState.statusMessage.isNotBlank() -> parrotState.statusMessage
        !hasActiveUnlockedCreature -> ""
        parrotState.isFallbackMode -> stringResource(R.string.journal_parrot_fallback_hint)
        !parrotState.isMicPermissionGranted -> stringResource(R.string.journal_parrot_mic_needed)
        else -> stringResource(R.string.journal_parrot_tap_to_speak)
    }

    val bubbleAccent = when (parrotState.phase) {
        JournalParrotPhase.SPEAKING_PROMPT -> HoneyOrange
        JournalParrotPhase.LISTENING -> ListeningWaveGreen
        JournalParrotPhase.MIMICKING -> SkyBlue
        JournalParrotPhase.CELEBRATING -> GoldSparkle
        JournalParrotPhase.IDLE -> if (parrotState.isMicPermissionGranted) Color(0xFF4E8C4A) else HoneyOrange
    }

    val bubbleIcon = when (parrotState.phase) {
        JournalParrotPhase.SPEAKING_PROMPT -> Icons.Rounded.VolumeUp
        JournalParrotPhase.LISTENING -> Icons.Rounded.GraphicEq
        JournalParrotPhase.MIMICKING -> Icons.Rounded.MusicNote
        JournalParrotPhase.CELEBRATING -> Icons.Rounded.MusicNote
        JournalParrotPhase.IDLE -> if (parrotState.isFallbackMode) Icons.Rounded.VolumeUp else Icons.Rounded.Mic
    }

    if (verticalLayout) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp, Alignment.CenterVertically),
            modifier = modifier,
        ) {
            AnimatedVisibility(
                visible = bubbleText.isNotBlank(),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
            ) {
                ParrotStatusPill(
                    text = bubbleText,
                    accent = bubbleAccent,
                    icon = bubbleIcon,
                    compact = compact,
                    maxWidthDp = if (compact) 118.dp else 140.dp,
                    enabled = hasActiveUnlockedCreature,
                    onClick = onTapParrot,
                )
            }

            ParrotBranchStage(
                parrotState = parrotState,
                parrotBoxSize = parrotBoxSize,
                animCycle = animCycle,
                fastCycle = fastCycle,
                celebrationBurstProgress = celebrationBurst.value,
                headShakeProgress = headShakeAnim.value,
                enabled = hasActiveUnlockedCreature,
                onTapParrot = onTapParrot,
            )

            SmallParrotMicButton(
                phase = parrotState.phase,
                micLevel = parrotState.micLevel,
                isFallbackMode = parrotState.isFallbackMode,
                enabled = hasActiveUnlockedCreature,
                accent = bubbleAccent,
                onClick = onTapParrot,
            )

            AnimatedVisibility(
                visible = hasActiveUnlockedCreature && parrotState.lastSpokenText.isNotBlank(),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
            ) {
                ParrotHeardDebugText(
                    heardText = parrotState.lastSpokenText,
                    maxWidthDp = if (compact) 118.dp else 140.dp,
                )
            }
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = modifier,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                ParrotBranchStage(
                    parrotState = parrotState,
                    parrotBoxSize = parrotBoxSize,
                    animCycle = animCycle,
                    fastCycle = fastCycle,
                    celebrationBurstProgress = celebrationBurst.value,
                    headShakeProgress = headShakeAnim.value,
                    enabled = hasActiveUnlockedCreature,
                    onTapParrot = onTapParrot,
                )

                Column(
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AnimatedVisibility(
                        visible = bubbleText.isNotBlank(),
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(180)),
                    ) {
                        ParrotStatusPill(
                            text = bubbleText,
                            accent = bubbleAccent,
                            icon = bubbleIcon,
                            compact = compact,
                            maxWidthDp = 166.dp,
                            enabled = hasActiveUnlockedCreature,
                            onClick = onTapParrot,
                        )
                    }

                    SmallParrotMicButton(
                        phase = parrotState.phase,
                        micLevel = parrotState.micLevel,
                        isFallbackMode = parrotState.isFallbackMode,
                        enabled = hasActiveUnlockedCreature,
                        accent = bubbleAccent,
                        onClick = onTapParrot,
                    )
                }
            }

            AnimatedVisibility(
                visible = hasActiveUnlockedCreature && parrotState.lastSpokenText.isNotBlank(),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
            ) {
                ParrotHeardDebugText(
                    heardText = parrotState.lastSpokenText,
                    maxWidthDp = 240.dp,
                )
            }
        }
    }
}

@Composable
private fun ParrotHeardDebugText(
    heardText: String,
    maxWidthDp: Dp,
) {
    Text(
        text = stringResource(R.string.journal_parrot_heard_format, heardText),
        fontFamily = Baloo2FontFamily,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.Medium,
        color = CardWhite.copy(alpha = 0.72f),
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = maxWidthDp)
            .padding(horizontal = 2.dp)
            .testTag("journal_parrot_heard_text"),
    )
}

@Composable
private fun ParrotStatusPill(
    text: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    compact: Boolean,
    maxWidthDp: Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = CardWhite.copy(alpha = 0.96f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.6.dp, accent.copy(alpha = 0.85f)),
        shadowElevation = 4.dp,
        modifier = Modifier
            .widthIn(max = maxWidthDp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag("journal_parrot_status_pill"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 4.dp else 5.dp,
            ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(if (compact) 13.dp else 15.dp),
            )
            Text(
                text = text,
                fontFamily = Baloo2FontFamily,
                fontSize = if (compact) 10.sp else 11.5.sp,
                lineHeight = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                color = JournalInkDark,
                textAlign = TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SmallParrotMicButton(
    phase: JournalParrotPhase,
    micLevel: Float,
    isFallbackMode: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val isListening = phase == JournalParrotPhase.LISTENING
    val cdMic = stringResource(R.string.cd_microphone)
    val ringScale = if (isListening) 1f + micLevel.coerceIn(0f, 1f) * 0.14f else 1f

    Surface(
        color = if (isListening) ListeningWaveGreen else CardWhite.copy(alpha = 0.96f),
        shape = CircleShape,
        border = BorderStroke(
            width = if (isListening) 2.2.dp else 1.6.dp,
            color = if (isListening) Color.White else accent,
        ),
        shadowElevation = if (isListening) 6.dp else 3.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size((48f * ringScale).dp)
            .clip(CircleShape)
            .semantics { contentDescription = cdMic }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag("journal_parrot_mic_button"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = when {
                    isListening -> Icons.Rounded.GraphicEq
                    isFallbackMode -> Icons.Rounded.VolumeUp
                    else -> Icons.Rounded.Mic
                },
                contentDescription = null,
                tint = if (isListening) Color.White else accent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ParrotBranchStage(
    parrotState: JournalParrotUiState,
    parrotBoxSize: Dp,
    animCycle: Float,
    fastCycle: Float,
    celebrationBurstProgress: Float,
    headShakeProgress: Float,
    enabled: Boolean,
    onTapParrot: () -> Unit,
) {
    val cdText = stringResource(R.string.cd_journal_parrot_companion)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(parrotBoxSize)
            .semantics { contentDescription = cdText }
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onTapParrot,
            )
            .testTag("journal_parrot_companion"),
    ) {
        Canvas(modifier = Modifier.size(parrotBoxSize)) {
            val w = size.width
            val h = size.height
            val phase = parrotState.phase
            val level = parrotState.micLevel.coerceIn(0f, 1f)

            // 1. Small leafy twig emerging gently under Bạn Vẹt
            val branchY = h * 0.77f
            val branchPath = Path().apply {
                moveTo(w * 0.08f, branchY + h * 0.01f)
                quadraticTo(w * 0.50f, branchY + h * 0.04f, w * 0.92f, branchY - h * 0.03f)
            }
            drawPath(
                path = branchPath,
                color = BranchWoodDark,
                style = Stroke(width = h * 0.085f, cap = StrokeCap.Round),
            )
            drawPath(
                path = branchPath,
                color = BranchWoodHighlight,
                style = Stroke(width = h * 0.032f, cap = StrokeCap.Round),
            )
            rotate(degrees = -26f, pivot = Offset(w * 0.20f, branchY)) {
                drawOval(
                    color = BranchLeafGreen,
                    topLeft = Offset(w * 0.06f, branchY - h * 0.06f),
                    size = Size(w * 0.19f, h * 0.10f),
                )
            }
            rotate(degrees = 20f, pivot = Offset(w * 0.80f, branchY)) {
                drawOval(
                    color = BranchLeafLight,
                    topLeft = Offset(w * 0.72f, branchY - h * 0.02f),
                    size = Size(w * 0.18f, h * 0.09f),
                )
            }

            // 2. Phase-specific ambient ring / sound waves / sparkles behind Parrot
            val parrotCx = w * 0.50f
            val baseCy = h * 0.48f
            val parrotR = minOf(w, h) * 0.30f

            when (phase) {
                JournalParrotPhase.LISTENING -> {
                    val pulseA = (0.5f + 0.5f * sin(fastCycle.toDouble())).toFloat()
                    val waveBoost = 0.25f + level * 0.75f
                    for (ringIdx in 0..2) {
                        val ringFrac = ((animCycle / (2f * PI.toFloat())) + ringIdx * 0.33f) % 1f
                        val radius = parrotR * (1.05f + ringFrac * (0.65f + waveBoost * 0.55f))
                        val alpha = ((1f - ringFrac) * (0.30f + waveBoost * 0.45f)).coerceIn(0f, 0.78f)
                        drawCircle(
                            color = ListeningWaveGreen.copy(alpha = alpha),
                            radius = radius,
                            center = Offset(parrotCx, baseCy),
                            style = Stroke(width = (2.4f + pulseA * 1.5f)),
                        )
                    }
                }

                JournalParrotPhase.SPEAKING_PROMPT -> {
                    val glow = 0.22f + 0.18f * abs(sin(fastCycle.toDouble())).toFloat()
                    drawCircle(
                        color = SunYellow.copy(alpha = glow),
                        radius = parrotR * 1.40f,
                        center = Offset(parrotCx, baseCy),
                    )
                }

                JournalParrotPhase.MIMICKING -> {
                    val shimmer = 0.22f + 0.20f * abs(sin(fastCycle.toDouble())).toFloat()
                    drawCircle(
                        color = SkyBlue.copy(alpha = shimmer),
                        radius = parrotR * 1.42f,
                        center = Offset(parrotCx, baseCy),
                    )
                }

                JournalParrotPhase.CELEBRATING -> {
                    val burstP = celebrationBurstProgress.coerceIn(0f, 1f)
                    drawCircle(
                        color = GoldSparkle.copy(alpha = (0.38f * (1f - burstP * 0.5f)).coerceAtLeast(0.12f)),
                        radius = parrotR * (1.25f + burstP * 0.55f),
                        center = Offset(parrotCx, baseCy),
                    )
                }

                JournalParrotPhase.IDLE -> Unit
            }

            // 3. Compute Parrot animation parameters per phase (plus gentle head shake on Chưa đạt)
            val isShaking = parrotState.isShakingHead || (headShakeProgress > 0f && headShakeProgress < 1f)
            val shakeWave = if (headShakeProgress > 0f && headShakeProgress < 1f) {
                sin((headShakeProgress * 4f * PI)).toFloat() * (1f - headShakeProgress * 0.2f)
            } else if (parrotState.isShakingHead) {
                sin(fastCycle.toDouble()).toFloat() * 0.7f
            } else {
                0f
            }
            val shakeOffsetX = shakeWave * w * 0.042f

            val bounceY = when (phase) {
                JournalParrotPhase.IDLE -> sin(animCycle.toDouble()).toFloat() * h * 0.015f
                JournalParrotPhase.SPEAKING_PROMPT -> sin(fastCycle.toDouble()).toFloat() * h * 0.032f
                JournalParrotPhase.LISTENING -> -level * h * 0.045f
                JournalParrotPhase.MIMICKING -> if (isShaking) {
                    sin(animCycle.toDouble()).toFloat() * h * 0.015f
                } else {
                    -abs(sin(fastCycle.toDouble())).toFloat() * h * 0.09f
                }
                JournalParrotPhase.CELEBRATING -> -abs(sin(fastCycle.toDouble())).toFloat() * h * 0.14f
            }
            val wingFlap = when (phase) {
                JournalParrotPhase.IDLE -> 0.12f + 0.05f * sin(animCycle.toDouble()).toFloat()
                JournalParrotPhase.SPEAKING_PROMPT -> 0.26f + 0.18f * abs(sin(fastCycle.toDouble())).toFloat()
                JournalParrotPhase.LISTENING -> 0.18f + level * 0.35f
                JournalParrotPhase.MIMICKING -> if (isShaking) 0.18f else 0.35f + 0.62f * abs(sin(fastCycle.toDouble())).toFloat()
                JournalParrotPhase.CELEBRATING -> 0.45f + 0.55f * abs(sin(fastCycle.toDouble())).toFloat()
            }
            val beakOpen = when (phase) {
                JournalParrotPhase.IDLE -> 0.05f
                JournalParrotPhase.SPEAKING_PROMPT -> 0.22f + 0.72f * abs(sin(fastCycle.toDouble())).toFloat()
                JournalParrotPhase.LISTENING -> 0.08f + level * 0.18f
                JournalParrotPhase.MIMICKING -> 0.25f + 0.75f * abs(sin(fastCycle.toDouble() * 1.4)).toFloat()
                JournalParrotPhase.CELEBRATING -> 0.65f + 0.25f * abs(sin(fastCycle.toDouble())).toFloat()
            }
            val headTiltDeg = when {
                isShaking -> shakeWave * 16f
                phase == JournalParrotPhase.LISTENING -> -14f - level * 7f
                phase == JournalParrotPhase.MIMICKING -> sin(fastCycle.toDouble()).toFloat() * 10f
                phase == JournalParrotPhase.CELEBRATING -> sin(fastCycle.toDouble()).toFloat() * 12f
                else -> 0f
            }
            val crestQuiver = when {
                isShaking -> 0.28f
                phase == JournalParrotPhase.IDLE -> 0.08f
                phase == JournalParrotPhase.LISTENING -> 0.35f + level * 0.65f
                phase == JournalParrotPhase.MIMICKING || phase == JournalParrotPhase.CELEBRATING -> 0.92f
                else -> 0.55f
            }
            val isBlinking = phase == JournalParrotPhase.IDLE && animCycle > 5.85f

            drawExpressiveParrot(
                cx = parrotCx + shakeOffsetX,
                cy = baseCy + bounceY,
                r = parrotR,
                wingFlap = wingFlap,
                beakOpen = beakOpen,
                crestQuiver = crestQuiver,
                headTiltDeg = headTiltDeg,
                isBlinking = isBlinking,
            )

            // 4. Floating rainbow/gold music notes & sparkles during joyful MIMICKING & CELEBRATING
            if ((phase == JournalParrotPhase.MIMICKING && !isShaking) || phase == JournalParrotPhase.CELEBRATING) {
                val burstP = if (phase == JournalParrotPhase.CELEBRATING) {
                    celebrationBurstProgress.coerceIn(0.05f, 1f)
                } else {
                    (animCycle / (2f * PI.toFloat())).coerceIn(0f, 1f)
                }
                val noteColors = if (phase == JournalParrotPhase.CELEBRATING) {
                    listOf(GoldSparkle, GoldNoteInk, Color(0xFFFFE082), HoneyOrange, GoldSparkle)
                } else {
                    listOf(Color(0xFFFF6B6B), Color(0xFFFFD93D), Color(0xFF4D96FF), Color(0xFF6BCB77))
                }
                val count = noteColors.size
                for (idx in 0 until count) {
                    val angleDeg = -155f + idx * (130f / (count - 1).coerceAtLeast(1))
                    val rad = Math.toRadians(angleDeg.toDouble())
                    val dist = parrotR * (0.95f + burstP * 0.85f)
                    val nx = parrotCx + (cos(rad) * dist).toFloat()
                    val ny = (baseCy + bounceY) + (sin(rad) * dist).toFloat()
                    val alpha = (1f - burstP * 0.65f).coerceIn(0.2f, 1f)
                    val noteColor = noteColors[idx].copy(alpha = alpha)

                    val headR = parrotR * 0.14f
                    drawCircle(color = noteColor, radius = headR, center = Offset(nx, ny))
                    drawLine(
                        color = noteColor,
                        start = Offset(nx + headR * 0.85f, ny),
                        end = Offset(nx + headR * 0.85f, ny - headR * 2.8f),
                        strokeWidth = headR * 0.65f,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = noteColor,
                        start = Offset(nx + headR * 0.85f, ny - headR * 2.8f),
                        end = Offset(nx + headR * 2.2f, ny - headR * 2.1f),
                        strokeWidth = headR * 0.72f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
