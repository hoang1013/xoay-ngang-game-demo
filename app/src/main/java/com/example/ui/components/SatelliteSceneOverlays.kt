package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BoulevardColorEngine
import com.example.model.BoulevardState
import com.example.model.ParentDifficultyMode
import com.example.model.scenes.StreamLessonKind
import com.example.model.scenes.StreamMeadowState
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.ForestInk
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunYellow

/**
 * Cute traffic-sign style prompt & 5-car Hạt Chữ Cái progress HUD for Đại Lộ Tri Thức.
 * Adapts visual color cues strictly to the active [ParentDifficultyMode]:
 * - GENTLE: vivid color swatch circle + text + speaker
 * - DEFAULT: soft pastel color tint + text + speaker
 * - SUPER: NO color dot swatch (neutral road sign + audio/word challenge, supports count-2 missions)
 */
@Composable
fun BoulevardLessonSignboard(
    boulevard: BoulevardState,
    parentMode: ParentDifficultyMode,
    entityAlpha: Float,
    onTapPrompt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetColor = boulevard.targetColor
    val swatchColor = Color(targetColor.bodyColorHex)
    val outlineColor = Color(targetColor.darkOutlineHex)

    val containerBg = when (parentMode) {
        ParentDifficultyMode.GENTLE -> Color.White.copy(alpha = 0.97f)
        ParentDifficultyMode.DEFAULT -> swatchColor.copy(alpha = 0.14f).compositeOverWhite()
        ParentDifficultyMode.SUPER -> Color(0xFFFFFBEB).copy(alpha = 0.97f)
    }
    val borderColor = when (parentMode) {
        ParentDifficultyMode.GENTLE -> swatchColor
        ParentDifficultyMode.DEFAULT -> swatchColor.copy(alpha = 0.72f)
        ParentDifficultyMode.SUPER -> HoneyOrange
    }

    val promptText = if (boulevard.requiredMatchCount > 1) {
        stringResource(
            R.string.boulevard_find_car_count_super,
            boulevard.requiredMatchCount,
            targetColor.shortNameVi.uppercase(),
        )
    } else if (parentMode == ParentDifficultyMode.SUPER) {
        stringResource(R.string.boulevard_find_car_color, targetColor.shortNameVi.uppercase())
    } else {
        stringResource(R.string.boulevard_find_car_color, targetColor.shortNameVi)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .displayCutoutPadding()
            .padding(top = 8.dp, start = 8.dp, end = 8.dp)
            .widthIn(max = 316.dp)
            .alpha(entityAlpha),
    ) {
        // Main Traffic Signboard Pill (tappable >= 48dp to replay TTS prompt)
        Surface(
            color = containerBg,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(2.5.dp, borderColor),
            shadowElevation = 6.dp,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clickable(onClick = onTapPrompt)
                .testTag("boulevard_color_prompt"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                when (parentMode) {
                    ParentDifficultyMode.GENTLE -> {
                        // Vivid color hint dot with cute car silhouette
                        Surface(
                            color = swatchColor,
                            shape = CircleShape,
                            border = BorderStroke(2.2.dp, outlineColor),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsCar,
                                    contentDescription = targetColor.nameVi,
                                    tint = if (targetColor.bodyColorHex == 0xFFF8FAFC || targetColor.bodyColorHex == 0xFFFACC15) {
                                        ForestInk
                                    } else {
                                        Color.White
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    ParentDifficultyMode.DEFAULT -> {
                        // Softer pastel hint badge
                        Surface(
                            color = swatchColor.copy(alpha = 0.30f),
                            shape = CircleShape,
                            border = BorderStroke(1.6.dp, outlineColor.copy(alpha = 0.6f)),
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsCar,
                                    contentDescription = targetColor.nameVi,
                                    tint = outlineColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    ParentDifficultyMode.SUPER -> {
                        // Neutral icon with ZERO color dot hint!
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = CircleShape,
                            border = BorderStroke(1.8.dp, HoneyOrange),
                            modifier = Modifier.size(30.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DirectionsCar,
                                    contentDescription = stringResource(R.string.cd_boulevard_prompt),
                                    tint = ForestInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Text(
                    text = promptText,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (boulevard.requiredMatchCount > 1) {
                    Surface(
                        color = HoneyOrange,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = "${boulevard.matchedInRound}/${boulevard.requiredMatchCount}",
                            fontFamily = Baloo2FontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_boulevard_prompt),
                    tint = SkyBlue,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        // Compact 5-car progress pill toward earning 1 Hạt Chữ Cái for Cây Tri Thức
        Surface(
            color = Color.White.copy(alpha = 0.90f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, Color(0xFFE2E8F0)),
            shadowElevation = 3.dp,
            modifier = Modifier.testTag("boulevard_seed_progress_pill"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = HoneyOrange,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(
                        R.string.boulevard_seed_progress,
                        boulevard.correctStreakForSeed,
                        BoulevardColorEngine.MATCHES_PER_LETTER_SEED,
                    ),
                    fontFamily = Baloo2FontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ForestInk,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 0 until BoulevardColorEngine.MATCHES_PER_LETTER_SEED) {
                        val filled = i < boulevard.correctStreakForSeed
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(if (filled) SunYellow else Color(0xFFE2E8F0))
                                .border(
                                    width = 1.dp,
                                    color = if (filled) HoneyOrange else Color(0xFFCBD5E1),
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }
        }

        // Celebratory Hạt Chữ Cái reward toast
        val letter = boulevard.lastAwardedLetter
        if (letter != null && boulevard.seedRewardBannerSec > 0f) {
            Surface(
                color = LeafGreen,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(2.dp, Color.White),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("boulevard_seed_reward_toast"),
            ) {
                Text(
                    text = stringResource(R.string.boulevard_seed_reward_toast, letter),
                    fontFamily = Baloo2FontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * Compact top signboard in the 20% sky strip of Suối Nguồn Tri Thức so the 80% meadow + stream remains fully unobstructed.
 */
@Composable
fun StreamLessonSignboard(
    stream: StreamMeadowState,
    entityAlpha: Float,
    onTapPrompt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (stream.lessonKind) {
        StreamLessonKind.COUNT_ORDER -> {
            val currentDisplay = stream.nextExpectedNumber.coerceAtMost(stream.totalNumbersInRound.coerceAtLeast(1))
            stringResource(R.string.stream_order_prompt, currentDisplay, stream.totalNumbersInRound.coerceAtLeast(1))
        }

        StreamLessonKind.SPATIAL_TAP_SWIMMING -> stringResource(
            R.string.stream_spatial_swim_prompt,
            stream.spatialFoundCount,
            stream.spatialTargetCount.coerceAtLeast(1),
        )

        StreamLessonKind.SPATIAL_COUNT_GRASS -> stringResource(R.string.stream_spatial_grass_prompt)

        StreamLessonKind.LEFT_BANK_LOG_FROGS -> {
            val remaining = (stream.spatialTargetCount - stream.spatialFoundCount).coerceAtLeast(0)
            "Chạm ếch trên khúc gỗ ($remaining/${stream.spatialTargetCount.coerceAtLeast(1)})"
        }
    }

    val accentColor = when (stream.lessonKind) {
        StreamLessonKind.COUNT_ORDER -> LeafGreen
        StreamLessonKind.SPATIAL_TAP_SWIMMING -> SkyBlue
        StreamLessonKind.SPATIAL_COUNT_GRASS -> HoneyOrange
        StreamLessonKind.LEFT_BANK_LOG_FROGS -> LeafGreen
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .displayCutoutPadding()
            .padding(top = 8.dp, start = 8.dp, end = 8.dp)
            .widthIn(max = 316.dp)
            .alpha(entityAlpha),
    ) {
        Surface(
            color = Color.White.copy(alpha = 0.96f),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(2.5.dp, accentColor),
            shadowElevation = 6.dp,
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clickable(onClick = onTapPrompt)
                .testTag("stream_lesson_prompt"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Surface(
                    color = accentColor.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier.size(26.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                Text(
                    text = label,
                    fontFamily = Baloo2FontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.cd_stream_prompt),
                    tint = SkyBlue,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        if (stream.roundCompletedBannerSec > 0f) {
            Surface(
                color = Color(0xFF0284C7),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(2.dp, Color.White),
                shadowElevation = 6.dp,
                modifier = Modifier.testTag("stream_reward_toast"),
            ) {
                Text(
                    text = stringResource(R.string.stream_reward_toast),
                    fontFamily = Baloo2FontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * Tactile 4-choice answer buttons shown at the bottom of Suối Nguồn Tri Thức during SPATIAL_COUNT_GRASS rounds.
 */
@Composable
fun StreamGrassCountChoicesBar(
    choices: List<Int>,
    wrongChoiceNumber: Int?,
    entityAlpha: Float,
    onSelectAnswer: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (choices.isEmpty()) return
    Surface(
        color = Color.White.copy(alpha = 0.94f),
        shape = RoundedCornerShape(30.dp),
        border = BorderStroke(2.5.dp, LeafGreen),
        shadowElevation = 8.dp,
        modifier = modifier
            .displayCutoutPadding()
            .padding(bottom = 8.dp, start = 12.dp, end = 12.dp)
            .alpha(entityAlpha)
            .testTag("stream_grass_count_choices"),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
        ) {
            choices.forEach { num ->
                val isWrong = wrongChoiceNumber == num
                Surface(
                    color = if (isWrong) Color(0xFFFEE2E2) else Color(0xFFECFDF5),
                    shape = CircleShape,
                    border = BorderStroke(2.2.dp, if (isWrong) Color(0xFFEF4444) else LeafGreen),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onSelectAnswer(num) }
                        .testTag("stream_count_choice_$num"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = num.toString(),
                            fontFamily = Baloo2FontFamily,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isWrong) Color(0xFFB91C1C) else ForestInk,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Cute floating number/checkmark badge attached to a frog in Suối Nguồn Tri Thức.
 * Pulses gently with a golden glow halo when [isHinted] is active (GENTLE mode after 2.5s idle).
 */
@Composable
fun StreamFrogBadge(
    number: Int?,
    isCompleted: Boolean,
    isHinted: Boolean,
    modifier: Modifier = Modifier,
) {
    if (number == null && !isCompleted) return

    val pulseScale = if (isHinted) {
        val inf = rememberInfiniteTransition(label = "stream_frog_hint")
        val s by inf.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(
                animation = tween(550, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "stream_frog_hint_scale",
        )
        s
    } else {
        1f
    }

    val bgColor = when {
        isCompleted -> LeafGreen
        isHinted -> SunYellow
        else -> Color(0xFFFFFBEB)
    }
    val borderColor = when {
        isCompleted -> Color.White
        isHinted -> HoneyOrange
        else -> Color(0xFF16A34A)
    }

    Surface(
        color = bgColor,
        shape = CircleShape,
        border = BorderStroke(if (isHinted) 2.5.dp else 1.8.dp, borderColor),
        shadowElevation = if (isHinted) 6.dp else 3.dp,
        modifier = modifier
            .size(28.dp)
            .scale(pulseScale),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            } else if (number != null) {
                Text(
                    text = number.toString(),
                    fontFamily = Baloo2FontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ForestInk,
                )
            }
        }
    }
}

private fun Color.compositeOverWhite(): Color {
    val a = this.alpha.coerceIn(0f, 1f)
    return Color(
        red = this.red * a + (1f - a),
        green = this.green * a + (1f - a),
        blue = this.blue * a + (1f - a),
        alpha = 0.96f,
    )
}
