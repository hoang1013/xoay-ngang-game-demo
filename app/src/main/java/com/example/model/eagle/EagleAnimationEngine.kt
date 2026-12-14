package com.example.model.eagle

import com.example.R
import com.example.model.safeCoerceIn
import kotlin.math.PI
import kotlin.math.sin

/** Which 2x2 Duolingo eagle spritesheet backs the current frame. */
enum class EagleSheetKind {
    SOAR,
    SWOOP,
}

/** High-level flight intent passed from world/minigame eagle state into the animation engine. */
enum class EagleFlightMotion {
    SOARING_PATROL,
    SWOOP_DIVE,
    CARRY_PREY_AWAY,
    LEAVING_FLAP,
}

/**
 * Pure-Kotlin snapshot describing the exact spritesheet frame and aerodynamic tilt/bank
 * for the Duolingo Eagle at any moment.
 */
data class EaglePoseState(
    val sheet: EagleSheetKind,
    val frameIndex: Int,
    val tiltDeg: Float = 0f,
    val perspectiveScaleX: Float = 1f,
    val verticalBobFrac: Float = 0f,
    val isBankingTurn: Boolean = false,
    val isFlapping: Boolean = false,
    val isTalonsExtended: Boolean = false,
)

/**
 * Pure-Kotlin flight animation & parabolic swoop math for the Duolingo-style Eagle:
 * 1. **Soaring patrol**: glides with outstretched wings for ~2.5s (within 2s..3s), then executes
 *    exactly **2 full wing-flap cycles**, then returns to soaring glide.
 * 2. **Banking turn**: whenever heading reverses, immediately stops flapping and banks/tilts wings
 *    smoothly (`BANK_TURN` frame + aerodynamic roll + subtle horizontal perspective sweep).
 * 3. **Parabolic swoop & talon grab**: tucks wings (`SWOOP_TUCK`) diving along a smooth parabolic
 *    arc; near the prey (`progress >= 0.72f`) flares wings, extends golden talons to clasp prey,
 *    and pulls up; then beats wings powerfully (`CARRY_FLAP_UP`/`DOWN`) while carrying prey away.
 *
 * Every index, angle, ratio, and coordinate uses [safeCoerceIn] to stay NaN/Infinity/range-safe.
 */
object EagleAnimationEngine {
    val soarSheetResId: Int = R.drawable.eagle_duolingo_soar_sheet
    val swoopSheetResId: Int = R.drawable.eagle_duolingo_swoop_sheet

    const val SHEET_COLUMNS: Int = 2
    const val SHEET_ROWS: Int = 2
    const val CONTENT_FILL_RATIO: Float = 0.96f

    // Soaring sheet frame indices (2x2)
    const val FRAME_SOAR_GLIDE: Int = 0
    const val FRAME_SOAR_FLAP_UP: Int = 1
    const val FRAME_SOAR_FLAP_DOWN: Int = 2
    const val FRAME_SOAR_BANK_TURN: Int = 3

    // Swoop/carry sheet frame indices (2x2)
    const val FRAME_SWOOP_TUCK: Int = 0
    const val FRAME_SWOOP_TALON_GRAB: Int = 1
    const val FRAME_SWOOP_CARRY_UP: Int = 2
    const val FRAME_SWOOP_CARRY_DOWN: Int = 3

    // Exact requested cadence: ~2.5s glide (in 2s..3s) followed by 2 full wingbeat cycles
    const val GLIDE_HOLD_SEC: Float = 2.50f
    const val FLAP_BURST_CYCLES: Int = 2
    const val SINGLE_FLAP_CYCLE_SEC: Float = 0.44f
    const val FLAP_BURST_TOTAL_SEC: Float = FLAP_BURST_CYCLES * SINGLE_FLAP_CYCLE_SEC
    const val SOAR_FULL_PERIOD_SEC: Float = GLIDE_HOLD_SEC + FLAP_BURST_TOTAL_SEC

    // Banking turn duration when reversing direction (stops flapping & tilts wings)
    const val TURN_BANK_DURATION_SEC: Float = 0.56f

    // Parabolic dive pull-up threshold: tuck wings during 0..0.72, extend talons & flare/flap during 0.72..1.0
    const val SWOOP_PULL_UP_PROGRESS: Float = 0.72f
    const val CARRY_FLAP_CYCLE_SEC: Float = 0.40f

    // Measured pixel-locked centroid of the golden gripping talons in `eagle_duolingo_swoop_sheet.png` (facing right)
    const val CARRY_TALON_ANCHOR_NORM_X: Float = 0.39f
    const val CARRY_TALON_ANCHOR_NORM_Y: Float = 0.78f

    /**
     * Resolves the Duolingo Eagle pose for the active [motion], monotonic [elapsedSec],
     * optional banking-turn timer [turnElapsedSec], [diveProgress] (`0f..1f`), [isAscending],
     * and [isCarryingPrey].
     */
    fun resolvePose(
        motion: EagleFlightMotion,
        elapsedSec: Float,
        turnElapsedSec: Float? = null,
        diveProgress: Float = 0f,
        isAscending: Boolean = false,
        isCarryingPrey: Boolean = false,
        animate: Boolean = true,
    ): EaglePoseState {
        if (!animate) {
            return EaglePoseState(
                sheet = EagleSheetKind.SOAR,
                frameIndex = FRAME_SOAR_GLIDE,
            )
        }
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec >= 0f) elapsedSec else 0f
        return when (motion) {
            EagleFlightMotion.SOARING_PATROL -> resolveSoarPatrolPose(
                elapsedSec = safeElapsed,
                turnElapsedSec = turnElapsedSec,
            )
            EagleFlightMotion.SWOOP_DIVE -> resolveSwoopPose(
                diveProgress = diveProgress,
                elapsedSec = safeElapsed,
                isAscending = isAscending,
                isCarryingPrey = isCarryingPrey,
            )
            EagleFlightMotion.CARRY_PREY_AWAY -> resolveCarryPreyPose(elapsedSec = safeElapsed)
            EagleFlightMotion.LEAVING_FLAP -> resolveSteadyFlapPose(elapsedSec = safeElapsed, climbTiltDeg = -10f)
        }
    }

    /**
     * Soaring patrol cadence:
     * - During a turn (`turnElapsedSec in 0..TURN_BANK_DURATION_SEC`): immediately halts wing flapping
     *   and holds the banked-wing turn pose (`FRAME_SOAR_BANK_TURN`) with smooth roll & perspective sweep.
     * - Otherwise: holds wide outstretched glide (`FRAME_SOAR_GLIDE`) for [GLIDE_HOLD_SEC] (2.5s),
     *   then executes exactly [FLAP_BURST_CYCLES] (2) wingbeat cycles (`UP -> GLIDE -> DOWN -> GLIDE`).
     */
    fun resolveSoarPatrolPose(
        elapsedSec: Float,
        turnElapsedSec: Float? = null,
    ): EaglePoseState {
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec >= 0f) elapsedSec else 0f

        if (turnElapsedSec != null && turnElapsedSec.isFinite() &&
            turnElapsedSec >= 0f && turnElapsedSec < TURN_BANK_DURATION_SEC
        ) {
            val turnT = (turnElapsedSec / TURN_BANK_DURATION_SEC).safeCoerceIn(0f, 1f)
            val bankEnv = sin(turnT * PI.toFloat()).safeCoerceIn(0f, 1f)
            return EaglePoseState(
                sheet = EagleSheetKind.SOAR,
                frameIndex = FRAME_SOAR_BANK_TURN,
                tiltDeg = (-18f * bankEnv).safeCoerceIn(-22f, 22f),
                perspectiveScaleX = (1f - 0.28f * bankEnv).safeCoerceIn(0.68f, 1f),
                verticalBobFrac = (-0.015f * bankEnv).safeCoerceIn(-0.04f, 0.04f),
                isBankingTurn = true,
                isFlapping = false,
                isTalonsExtended = false,
            )
        }

        val cycleTime = (safeElapsed % SOAR_FULL_PERIOD_SEC).safeCoerceIn(0f, SOAR_FULL_PERIOD_SEC)
        if (cycleTime < GLIDE_HOLD_SEC) {
            val gentleThermalTilt = (sin(safeElapsed * 1.4f) * 2.5f).safeCoerceIn(-5f, 5f)
            val gentleThermalBob = (sin(safeElapsed * 1.4f - 0.6f) * 0.018f).safeCoerceIn(-0.04f, 0.04f)
            return EaglePoseState(
                sheet = EagleSheetKind.SOAR,
                frameIndex = FRAME_SOAR_GLIDE,
                tiltDeg = gentleThermalTilt,
                perspectiveScaleX = 1f,
                verticalBobFrac = gentleThermalBob,
                isBankingTurn = false,
                isFlapping = false,
                isTalonsExtended = false,
            )
        }

        val burstElapsed = (cycleTime - GLIDE_HOLD_SEC).safeCoerceIn(0f, FLAP_BURST_TOTAL_SEC)
        val flapPhase = ((burstElapsed % SINGLE_FLAP_CYCLE_SEC) / SINGLE_FLAP_CYCLE_SEC).safeCoerceIn(0f, 1f)
        val flapFrame = when {
            flapPhase < 0.28f -> FRAME_SOAR_FLAP_UP
            flapPhase < 0.48f -> FRAME_SOAR_GLIDE
            flapPhase < 0.78f -> FRAME_SOAR_FLAP_DOWN
            else -> FRAME_SOAR_GLIDE
        }
        val liftBob = (-sin(flapPhase * (2.0 * PI).toFloat()) * 0.032f).safeCoerceIn(-0.05f, 0.05f)
        val pitchDeg = (-sin(flapPhase * (2.0 * PI).toFloat()) * 4.5f).safeCoerceIn(-8f, 8f)
        return EaglePoseState(
            sheet = EagleSheetKind.SOAR,
            frameIndex = flapFrame,
            tiltDeg = pitchDeg,
            perspectiveScaleX = 1f,
            verticalBobFrac = liftBob,
            isBankingTurn = false,
            isFlapping = true,
            isTalonsExtended = false,
        )
    }

    /**
     * Parabolic swoop & pull-up pose:
     * - `0f..SWOOP_PULL_UP_PROGRESS`: partially folded wings (`FRAME_SWOOP_TUCK`) pitched down along
     *   the steep parabolic descent, gradually leveling as it nears the prey.
     * - `SWOOP_PULL_UP_PROGRESS..1f`: right near the prey, opens wings to flap & pull upward while
     *   extending both golden talons (`FRAME_SWOOP_TALON_GRAB` -> lifting downstroke).
     * - When ascending with prey (`isAscending && isCarryingPrey`): delegates to [resolveCarryPreyPose].
     * - When ascending empty-handed (prey escaped to shelter): climbs away flapping cleanly.
     */
    fun resolveSwoopPose(
        diveProgress: Float,
        elapsedSec: Float,
        isAscending: Boolean = false,
        isCarryingPrey: Boolean = false,
    ): EaglePoseState {
        if (isCarryingPrey) {
            return resolveCarryPreyPose(elapsedSec)
        }
        if (isAscending) {
            return resolveSteadyFlapPose(elapsedSec = elapsedSec, climbTiltDeg = -11f)
        }

        val p = if (diveProgress.isFinite()) diveProgress.safeCoerceIn(0f, 1f) else 0f
        if (p < SWOOP_PULL_UP_PROGRESS) {
            val tuckT = (p / SWOOP_PULL_UP_PROGRESS).safeCoerceIn(0f, 1f)
            // Nose starts pitched down (+24 deg) on steep upper parabola, smoothly flattening to +5 deg near prey
            val pitchDeg = (24f - 19f * tuckT).safeCoerceIn(-15f, 32f)
            return EaglePoseState(
                sheet = EagleSheetKind.SWOOP,
                frameIndex = FRAME_SWOOP_TUCK,
                tiltDeg = pitchDeg,
                perspectiveScaleX = 1f,
                verticalBobFrac = 0f,
                isBankingTurn = false,
                isFlapping = false,
                isTalonsExtended = false,
            )
        }

        // Near prey: flare open, reach golden talons out & start strong pull-up flap!
        val pullT = ((p - SWOOP_PULL_UP_PROGRESS) / (1f - SWOOP_PULL_UP_PROGRESS)).safeCoerceIn(0f, 1f)
        val frame = when {
            pullT < 0.55f -> FRAME_SWOOP_TALON_GRAB
            else -> FRAME_SWOOP_CARRY_DOWN
        }
        val pullPitchDeg = (5f - 14f * pullT).safeCoerceIn(-16f, 12f)
        return EaglePoseState(
            sheet = EagleSheetKind.SWOOP,
            frameIndex = frame,
            tiltDeg = pullPitchDeg,
            perspectiveScaleX = 1f,
            verticalBobFrac = (-0.025f * pullT).safeCoerceIn(-0.05f, 0.05f),
            isBankingTurn = false,
            isFlapping = true,
            isTalonsExtended = true,
        )
    }

    /**
     * Climbing away while clutching prey securely in golden talons: alternates powerful upstroke
     * (`FRAME_SWOOP_CARRY_UP`) and downstroke (`FRAME_SWOOP_CARRY_DOWN`) with slight upward climb pitch.
     */
    fun resolveCarryPreyPose(elapsedSec: Float): EaglePoseState {
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec >= 0f) elapsedSec else 0f
        val phase = ((safeElapsed % CARRY_FLAP_CYCLE_SEC) / CARRY_FLAP_CYCLE_SEC).safeCoerceIn(0f, 1f)
        val frame = if (phase < 0.50f) FRAME_SWOOP_CARRY_UP else FRAME_SWOOP_CARRY_DOWN
        val bob = (-sin(phase * (2.0 * PI).toFloat()) * 0.036f).safeCoerceIn(-0.05f, 0.05f)
        val pitch = (-11f - sin(phase * (2.0 * PI).toFloat()) * 3.5f).safeCoerceIn(-18f, 0f)
        return EaglePoseState(
            sheet = EagleSheetKind.SWOOP,
            frameIndex = frame,
            tiltDeg = pitch,
            perspectiveScaleX = 1f,
            verticalBobFrac = bob,
            isBankingTurn = false,
            isFlapping = true,
            isTalonsExtended = true,
        )
    }

    private fun resolveSteadyFlapPose(
        elapsedSec: Float,
        climbTiltDeg: Float,
    ): EaglePoseState {
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec >= 0f) elapsedSec else 0f
        val phase = ((safeElapsed % SINGLE_FLAP_CYCLE_SEC) / SINGLE_FLAP_CYCLE_SEC).safeCoerceIn(0f, 1f)
        val frame = when {
            phase < 0.28f -> FRAME_SOAR_FLAP_UP
            phase < 0.48f -> FRAME_SOAR_GLIDE
            phase < 0.78f -> FRAME_SOAR_FLAP_DOWN
            else -> FRAME_SOAR_GLIDE
        }
        val bob = (-sin(phase * (2.0 * PI).toFloat()) * 0.032f).safeCoerceIn(-0.05f, 0.05f)
        return EaglePoseState(
            sheet = EagleSheetKind.SOAR,
            frameIndex = frame,
            tiltDeg = climbTiltDeg.safeCoerceIn(-22f, 22f),
            perspectiveScaleX = 1f,
            verticalBobFrac = bob,
            isBankingTurn = false,
            isFlapping = true,
            isTalonsExtended = false,
        )
    }

    /**
     * Smooth parabolic descent arc from `(startX, startY)` down to prey at `(targetX, targetY)`:
     * steep initial dive that curves smoothly into a horizontal pull-up tangent right at the prey (`t = 1`).
     */
    fun computeParabolicDivePoint(
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        progress: Float,
    ): Pair<Float, Float> {
        val t = if (progress.isFinite()) progress.safeCoerceIn(0f, 1f) else 0f
        val sx = if (startX.isFinite()) startX else 0.5f
        val sy = if (startY.isFinite()) startY else 0.2f
        val tx = if (targetX.isFinite()) targetX else 0.5f
        val ty = if (targetY.isFinite()) targetY else 0.8f
        val x = sx + (tx - sx) * t
        val parabolicYFrac = (2f * t - t * t).safeCoerceIn(0f, 1f)
        val y = sy + (ty - sy) * parabolicYFrac
        return x to y
    }

    /**
     * Smooth parabolic climb-out arc from prey `(startX, startY)` back up to sky `(targetX, targetY)`:
     * begins horizontally right after grabbing prey (`t = 0`) and accelerates upward smoothly.
     */
    fun computeParabolicClimbPoint(
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        progress: Float,
    ): Pair<Float, Float> {
        val t = if (progress.isFinite()) progress.safeCoerceIn(0f, 1f) else 0f
        val sx = if (startX.isFinite()) startX else 0.5f
        val sy = if (startY.isFinite()) startY else 0.8f
        val tx = if (targetX.isFinite()) targetX else 0.5f
        val ty = if (targetY.isFinite()) targetY else 0.2f
        val x = sx + (tx - sx) * t
        val climbYFrac = (t * t).safeCoerceIn(0f, 1f)
        val y = sy + (ty - sy) * climbYFrac
        return x to y
    }
}
