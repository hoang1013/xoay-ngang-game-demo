package com.example.model.scenes

import com.example.model.FrogCanvasController
import com.example.model.FrogWaterClipMode
import com.example.model.ParentDifficultyMode
import com.example.model.safeCoerceIn
import com.example.model.stream.StreamAquaticCreature
import com.example.model.stream.StreamBankProfileCatalog
import com.example.model.stream.StreamBankSessionSnapshot
import com.example.model.stream.StreamBankSide
import com.example.model.stream.StreamBankTurtleState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class StreamFrogMode {
    IDLE_GRASS,
    HOPPING_GRASS,
    FALLING_INTO_WATER,
    JUMPING_INTO_WATER,
    SWIMMING,
    HOPPING_TO_BANK,
    HOPPING_TO_LILY,
    ON_LILY_PAD,
}

enum class StreamLessonKind {
    /** Tap numbered frogs (1..N) in ascending order to help them leap safely onto lily pads / cross the stream. */
    COUNT_ORDER,

    /** Spatial classification: tap all frogs currently SWIMMING in the river (vs hopping on the grass). */
    SPATIAL_TAP_SWIMMING,

    /** Spatial counting: count how many frogs are currently on the GREEN GRASS meadow and choose the right number. */
    SPATIAL_COUNT_GRASS,

    /** Left-bank independent game: 5 frogs seated on a horizontal wooden log; tap any frog to plunge into water & swim. */
    LEFT_BANK_LOG_FROGS,
}

data class StreamSplashRipple(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val ageSec: Float = 0f,
    val maxDurationSec: Float = 0.72f,
    val isBigSplash: Boolean = false,
) {
    val progress: Float
        get() = (ageSec / maxDurationSec.coerceAtLeast(0.05f)).safeCoerceIn(0f, 1f)
}

data class StreamFrog(
    val uid: Long,
    val isLarge: Boolean,
    val axisIndex: Int,
    val targetAxisIndex: Int,
    val normX: Float,
    val normY: Float,
    val startX: Float,
    val startY: Float,
    val targetX: Float,
    val targetY: Float,
    val mode: StreamFrogMode,
    val facingRight: Boolean = true,
    val actionProgress: Float = 0f,
    val swimPhase: Float = 0f,
    val idleTimerSec: Float = 1.2f,
    val assignedNumber: Int? = null,
    val isCompleted: Boolean = false,
    val lilyPadId: Int? = null,
    val celebrateSec: Float = 0f,
    val shakeSec: Float = 0f,
    /** Set while a swimming frog is swimming toward the riverbank so it leaps out right after reaching shore. */
    val wantsToExitToBank: Boolean = false,
    /** True when a leap (`HOPPING_TO_BANK` or `HOPPING_TO_LILY`) launched from inside the water. */
    val launchedFromWater: Boolean = false,
    /** Isotropic hop peak height in screen-height units (`0.55f * baseStepH * axisDepthScale`). */
    val hopPeakNormY: Float = 0f,
    /** Final destination lily-pad center X for multi-step `HOPPING_TO_LILY` leaps. */
    val lilyTargetX: Float? = null,
    /** Final destination lily-pad center Y for multi-step `HOPPING_TO_LILY` leaps. */
    val lilyTargetY: Float? = null,
    /** Distance-scaled duration for the current `HOPPING_TO_LILY` / `JUMPING_INTO_WATER` hop leg. */
    val lilyHopDurationSec: Float = 0f,
    /** Non-null (`0..4`) while this frog is seated atop the Left bank's horizontal wooden log. */
    val logSlotIndex: Int? = null,
    /** True when the current non-final `HOPPING_TO_LILY` hop leg lands directly in water (vs a grass approach hop). */
    val targetIsWater: Boolean = false,
) {
    val isFinalLilyHopLeg: Boolean
        get() = lilyTargetX == null ||
            (abs(targetX - lilyTargetX) <= 0.003f && abs(targetY - (lilyTargetY ?: targetY)) <= 0.003f)

    val isInGrassHabitat: Boolean
        get() = mode == StreamFrogMode.IDLE_GRASS ||
            mode == StreamFrogMode.HOPPING_GRASS ||
            mode == StreamFrogMode.HOPPING_TO_BANK

    val isInWaterHabitat: Boolean
        get() = (mode == StreamFrogMode.SWIMMING && lilyTargetX == null) || mode == StreamFrogMode.FALLING_INTO_WATER

    /** True only while jumping out of water onto the bank or onto a lily pad (never hopping water-to-water). */
    val isValidWaterSurfaceJump: Boolean
        get() = mode == StreamFrogMode.HOPPING_TO_BANK ||
            (mode == StreamFrogMode.HOPPING_TO_LILY && isFinalLilyHopLeg)

    /** True when a grass frog is leaping directly into the stream (not slipping off the bank lip). */
    val isJumpingDirectlyIntoWater: Boolean
        get() {
            if (mode != StreamFrogMode.HOPPING_GRASS) return false
            val destAxis = targetAxisIndex.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
            val destY = StreamMeadowGeometry.axisNormY(destAxis)
            if (!StreamMeadowGeometry.isInWater(targetX, destY)) return false
            val (leftBank, rightBank) = StreamMeadowGeometry.riverBoundsAt(destY)
            val footHalfW = StreamMeadowGeometry.frogFootHalfWidthNorm(destAxis, isLarge)
            val nearLip = abs(targetX - leftBank) <= footHalfW * 1.55f || abs(targetX - rightBank) <= footHalfW * 1.55f
            val overhang = StreamMeadowGeometry.footOverhangPastBankFraction(targetX, destY, footHalfW)
            val willSlipOnLip = nearLip && overhang > StreamMeadowGeometry.BANK_OVERHANG_FALL_THRESHOLD
            return !willSlipOnLip
        }

    /** Exact lower-body water clipping mode synced with `Jump.png` frame 10 (`2x5`) & frame 17 (`4x2`). */
    val waterClipMode: FrogWaterClipMode
        get() = when (mode) {
            StreamFrogMode.SWIMMING -> FrogWaterClipMode.SUBMERGED_SWIMMING
            StreamFrogMode.HOPPING_TO_BANK -> FrogWaterClipMode.EMERGING_FROM_WATER
            StreamFrogMode.HOPPING_TO_LILY -> when {
                launchedFromWater -> FrogWaterClipMode.EMERGING_FROM_WATER
                !isFinalLilyHopLeg && targetIsWater -> FrogWaterClipMode.SUBMERGING_INTO_WATER
                else -> FrogWaterClipMode.NONE
            }
            StreamFrogMode.HOPPING_GRASS -> if (isJumpingDirectlyIntoWater) {
                FrogWaterClipMode.SUBMERGING_INTO_WATER
            } else {
                FrogWaterClipMode.NONE
            }
            StreamFrogMode.JUMPING_INTO_WATER -> FrogWaterClipMode.SUBMERGING_INTO_WATER
            StreamFrogMode.FALLING_INTO_WATER -> FrogWaterClipMode.FALLING_INTO_WATER
            StreamFrogMode.IDLE_GRASS, StreamFrogMode.ON_LILY_PAD -> FrogWaterClipMode.NONE
        }

    val hopArcLiftNormY: Float
        get() = when (mode) {
            StreamFrogMode.HOPPING_GRASS,
            StreamFrogMode.HOPPING_TO_LILY,
            StreamFrogMode.HOPPING_TO_BANK,
            StreamFrogMode.JUMPING_INTO_WATER,
            -> {
                val airT = FrogCanvasController.airborneProgress(actionProgress)
                if (airT <= 0f || airT >= 1f) {
                    0f
                } else {
                    val scale = StreamMeadowGeometry.axisDepthScale(axisIndex)
                    val peak = when (mode) {
                        StreamFrogMode.HOPPING_GRASS ->
                            if (hopPeakNormY > 0f) hopPeakNormY else 0.55f * 0.13f * scale
                        StreamFrogMode.HOPPING_TO_LILY,
                        StreamFrogMode.JUMPING_INTO_WATER,
                        -> if (hopPeakNormY > 0f) hopPeakNormY else 0.068f * scale
                        StreamFrogMode.HOPPING_TO_BANK -> 0.55f * 0.14f * scale
                        else -> 0.055f * scale
                    }
                    sin(airT * PI.toFloat()) * peak
                }
            }
            StreamFrogMode.FALLING_INTO_WATER -> {
                // Brief tip-over dip as the frog slips off the bank into the stream (placeholder until fall anim)
                val t = actionProgress.safeCoerceIn(0f, 1f)
                val scale = StreamMeadowGeometry.axisDepthScale(axisIndex)
                (sin(t * PI.toFloat()) * 0.014f - t * t * 0.018f) * scale
            }
            else -> 0f
        }

    /** Temporary tumble tilt angle while slipping off the riverbank into the water. */
    val fallRotationDeg: Float
        get() {
            if (mode != StreamFrogMode.FALLING_INTO_WATER) return 0f
            val dir = if (targetX >= startX) 1f else -1f
            return dir * (actionProgress.safeCoerceIn(0f, 1f) * 68f)
        }

    val renderNormY: Float
        get() = normY - hopArcLiftNormY

    /**
     * Smooth mid-air depth blend `[0f..1f]` centered around `Jump.png` frame `3x3` (index 12,
     * `actionProgress ≈ 0.48f..0.52f`): stays at launch size during crouch/takeoff (`<= 0.40f`),
     * morphs smoothly while airborne through `[0.40f..0.66f]`, and reaches 100% of the target
     * layer size before touchdown (`>= 0.72f`) so there is zero post-landing resize snap.
     */
    val midAirDepthBlendProgress: Float
        get() {
            val isHopping = mode == StreamFrogMode.HOPPING_GRASS ||
                mode == StreamFrogMode.HOPPING_TO_LILY ||
                mode == StreamFrogMode.HOPPING_TO_BANK ||
                mode == StreamFrogMode.JUMPING_INTO_WATER
            if (!isHopping) return 0f
            val p = actionProgress.safeCoerceIn(0f, 1f)
            val startP = 0.40f
            val endP = 0.66f
            if (p <= startP) return 0f
            if (p >= endP) return 1f
            val u = ((p - startP) / (endP - startP)).safeCoerceIn(0f, 1f)
            return u * u * (3f - 2f * u)
        }

    /** Continuous perspective depth scale, morphing seamlessly in mid-air across layer hops. */
    val effectiveDepthScale: Float
        get() {
            val startScale = StreamMeadowGeometry.axisDepthScale(axisIndex)
            val blend = midAirDepthBlendProgress
            if (blend <= 0f || targetAxisIndex == axisIndex) return startScale
            val endScale = StreamMeadowGeometry.axisDepthScale(targetAxisIndex)
            return startScale + (endScale - startScale) * blend
        }

    /** Continuous depth axis index (`Float`) for smooth mid-air z-index crossover without landing pop. */
    val effectiveAxisIndexFloat: Float
        get() {
            val blend = midAirDepthBlendProgress
            if (blend <= 0f || targetAxisIndex == axisIndex) return axisIndex.toFloat()
            return axisIndex + (targetAxisIndex - axisIndex) * blend
        }
}

data class StreamMeadowState(
    val frogs: List<StreamFrog> = emptyList(),
    val splashes: List<StreamSplashRipple> = emptyList(),
    val lessonKind: StreamLessonKind = StreamLessonKind.COUNT_ORDER,
    val roundNumber: Int = 1,
    val nextExpectedNumber: Int = 1,
    val totalNumbersInRound: Int = 5,
    val spatialTargetCount: Int = 0,
    val spatialFoundCount: Int = 0,
    val countChoices: List<Int> = emptyList(),
    val wrongChoiceNumber: Int? = null,
    val wrongChoiceTimerSec: Float = 0f,
    val roundCompletedBannerSec: Float = 0f,
    val roundNextResetSec: Float = 0f,
    val idleHintTimerSec: Float = 0f,
    val activeDifficultyMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    val activeTreeLevel: Int = 4,
    /** Active featured riverbank side (defaults to RIGHT bank adjacent to Cây Tri Thức; LEFT unlocks at Lv 10). */
    val activeBankSide: StreamBankSide = StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE,
    /** Valid randomized non-overlapping lily pad layout for this round. */
    val lilyPads: List<StreamLilyPad> = StreamMeadowGeometry.LILY_PADS,
    /** Interactive turtle resting on the bank's stone pedestal or swimming across during bank switch. */
    val bankTurtle: StreamBankTurtleState = StreamBankTurtleState.perchedOn(StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE),
    /** Lively aquatic wildlife (fish, crocodile, hippo, beaver, otter) cruising in the wide open water. */
    val aquaticWildlife: List<StreamAquaticCreature> = emptyList(),
    /** Isolated per-bank game snapshots so Left and Right banks run two completely independent games. */
    val bankSessions: Map<StreamBankSide, StreamBankSessionSnapshot> = emptyMap(),
) {
    /** True when the opposite Left riverbank has been unlocked (`activeTreeLevel >= 10`). */
    val isLeftBankUnlocked: Boolean
        get() = StreamBankProfileCatalog.isLeftBankUnlocked(activeTreeLevel)

    val isRoundComplete: Boolean
        get() = roundNextResetSec > 0f || when (lessonKind) {
            StreamLessonKind.COUNT_ORDER -> nextExpectedNumber > totalNumbersInRound && totalNumbersInRound > 0
            StreamLessonKind.SPATIAL_TAP_SWIMMING -> spatialTargetCount > 0 && spatialFoundCount >= spatialTargetCount
            StreamLessonKind.SPATIAL_COUNT_GRASS -> spatialFoundCount > 0
            StreamLessonKind.LEFT_BANK_LOG_FROGS -> spatialTargetCount > 0 && spatialFoundCount >= spatialTargetCount
        }

    val occupiedLilyPadIds: Set<Int>
        get() = frogs.mapNotNull { frog ->
            if (frog.mode == StreamFrogMode.ON_LILY_PAD) frog.lilyPadId else null
        }.toSet()
}

data class StreamStepResult(
    val nextState: StreamMeadowState,
    val splashSoundTriggered: Boolean,
    val roundAutoAdvanced: Boolean,
    val bankSwitched: Boolean = false,
)

data class StreamTapFrogResult(
    val nextState: StreamMeadowState,
    val tappedFrog: StreamFrog,
    val matched: Boolean,
    val roundCompleted: Boolean,
    val stepXp: Int,
    val completionXp: Int,
    val treeHpHeal: Float,
    val speechVi: String?,
    val playSplash: Boolean,
)

data class StreamCountAnswerResult(
    val nextState: StreamMeadowState,
    val chosenNumber: Int,
    val matched: Boolean,
    val roundCompleted: Boolean,
    val completionXp: Int,
    val treeHpHeal: Float,
    val speechVi: String,
)

data class StreamAquaticTapResult(
    val nextState: StreamMeadowState,
    val tappedCreature: StreamAquaticCreature,
    val speechVi: String,
)
