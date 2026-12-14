package com.example.model.stream

import com.example.model.safeCoerceIn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Per-frame visual offset, squash/stretch, tilt, and water ripple state for a single lily pad.
 */
data class LilyPadMotionState(
    val offsetXPx: Float = 0f,
    val offsetYPx: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDeg: Float = 0f,
    val rippleProgress: Float = 0f,
)

/**
 * Pure Kotlin physics helper for stream lily pads:
 * - Current-driven downstream surge + elastic return to anchor + gentle lateral sway.
 * - Soft damped dip-and-rebound spring when a frog lands on a lily pad.
 */
object StreamLilyPadPhysics {
    const val LANDING_BOUNCE_DURATION_SEC: Float = 0.85f
    const val FROG_LANDING_CELEBRATE_SEC: Float = 0.75f

    private const val TWO_PI: Float = (2.0 * PI).toFloat()

    /**
     * Computes damped landing bounce factor for elapsed time since touchdown.
     * Positive = downward dip (+Y), negative = gentle upward rebound (-Y), 0f outside [0, duration].
     */
    fun computeLandingBounceFactor(elapsedSec: Float): Float {
        if (!elapsedSec.isFinite() || elapsedSec < 0f || elapsedSec >= LANDING_BOUNCE_DURATION_SEC) {
            return 0f
        }
        val u = (elapsedSec / LANDING_BOUNCE_DURATION_SEC).safeCoerceIn(0f, 1f)
        val envelope = exp(-3.4f * u) * (1f - u)
        val wave = sin(u * PI.toFloat() * 2.5f)
        return (envelope * wave).safeCoerceIn(-0.45f, 1f)
    }

    /**
     * Computes gentle water current drift (downstream surge + spring-back + side-to-side sway)
     * and returns `(offsetXPx, offsetYPx, rotationDeg)`.
     */
    fun computeWaterCurrentOffset(
        padId: Int,
        timeSec: Float,
        widthPx: Float,
        heightPx: Float,
        flowTangentX: Float,
        windStrength: Float,
    ): Triple<Float, Float, Float> {
        val safeTime = if (timeSec.isFinite()) timeSec else 0f
        val safeW = if (widthPx.isFinite()) widthPx.safeCoerceIn(4f, 512f) else 40f
        val safeH = if (heightPx.isFinite()) heightPx.safeCoerceIn(4f, 512f) else 28f
        val safeTangentX = if (flowTangentX.isFinite()) flowTangentX.safeCoerceIn(-0.85f, 0.85f) else 0f
        val safeWind = if (windStrength.isFinite()) windStrength.safeCoerceIn(0f, 1f) else 0.12f

        val phaseOffset = (padId * 1.37f) % TWO_PI
        val currentSpeed = 1.45f + (padId % 4) * 0.12f
        val currentPhase = (safeTime * currentSpeed + phaseOffset)

        // Smooth downstream surge [~ -0.15 .. +1.15] that drifts with river flow and springs back to anchor.
        val surgeNorm = (0.5f * (1f - cos(currentPhase)) - 0.16f * sin(currentPhase)).safeCoerceIn(-0.25f, 1.2f)
        val downstreamAmpPx = (safeH * (0.15f + safeWind * 0.08f)).safeCoerceIn(1.5f, 16f)
        val downstreamPx = surgeNorm * downstreamAmpPx

        // Gentle side-to-side lateral oscillation across the current.
        val lateralSpeed = 1.05f + (padId % 3) * 0.14f
        val lateralPhase = safeTime * lateralSpeed + padId * 2.09f
        val lateralAmpPx = (safeW * (0.10f + safeWind * 0.05f)).safeCoerceIn(1.2f, 12f)
        val lateralPx = sin(lateralPhase) * lateralAmpPx

        val offsetXPx = (lateralPx + downstreamPx * safeTangentX).safeCoerceIn(-24f, 24f)
        val offsetYPx = downstreamPx.safeCoerceIn(-10f, 20f)
        val rotationDeg = (cos(lateralPhase) * 3.0f + sin(currentPhase) * 1.4f).safeCoerceIn(-6f, 6f)
        return Triple(offsetXPx, offsetYPx, rotationDeg)
    }

    /**
     * Combines current drift with optional frog landing bounce + water ripple for rendering a lily pad.
     */
    fun computePadMotion(
        padId: Int,
        timeSec: Float,
        widthPx: Float,
        heightPx: Float,
        flowTangentX: Float,
        windStrength: Float,
        landingElapsedSec: Float = -1f,
    ): LilyPadMotionState {
        val (baseX, baseY, baseRot) = computeWaterCurrentOffset(
            padId = padId,
            timeSec = timeSec,
            widthPx = widthPx,
            heightPx = heightPx,
            flowTangentX = flowTangentX,
            windStrength = windStrength,
        )
        val safeH = if (heightPx.isFinite()) heightPx.safeCoerceIn(4f, 512f) else 28f
        val bounceFactor = computeLandingBounceFactor(landingElapsedSec)
        val maxDipPx = (safeH * 0.24f).safeCoerceIn(2.5f, 16f)
        val dipPx = bounceFactor * maxDipPx

        val scaleX = (1f + bounceFactor * 0.08f).safeCoerceIn(0.92f, 1.12f)
        val scaleY = (1f - bounceFactor * 0.11f).safeCoerceIn(0.86f, 1.08f)
        val tiltExtra = if (padId % 2 == 0) bounceFactor * 2.2f else -bounceFactor * 2.2f

        val rippleProgress = if (
            landingElapsedSec.isFinite() &&
            landingElapsedSec >= 0f &&
            landingElapsedSec < LANDING_BOUNCE_DURATION_SEC
        ) {
            (landingElapsedSec / LANDING_BOUNCE_DURATION_SEC).safeCoerceIn(0f, 1f)
        } else {
            0f
        }

        return LilyPadMotionState(
            offsetXPx = baseX,
            offsetYPx = (baseY + dipPx).safeCoerceIn(-16f, 34f),
            scaleX = scaleX,
            scaleY = scaleY,
            rotationDeg = (baseRot + tiltExtra).safeCoerceIn(-9f, 9f),
            rippleProgress = rippleProgress,
        )
    }

    /**
     * Vertical dip offset (in px) for a frog sitting on a lily pad right after landing,
     * synchronized with [computeLandingBounceFactor].
     */
    fun computeFrogLandingDipPx(
        celebrateSec: Float,
        frogVisualPx: Float,
    ): Float {
        if (!celebrateSec.isFinite() || celebrateSec <= 0f || celebrateSec > FROG_LANDING_CELEBRATE_SEC) {
            return 0f
        }
        val safeVisual = if (frogVisualPx.isFinite()) frogVisualPx.safeCoerceIn(16f, 256f) else 64f
        val elapsedSec = (FROG_LANDING_CELEBRATE_SEC - celebrateSec).safeCoerceIn(0f, LANDING_BOUNCE_DURATION_SEC)
        val factor = computeLandingBounceFactor(elapsedSec)
        val maxFrogDipPx = (safeVisual * 0.12f).safeCoerceIn(2f, 13f)
        return (factor * maxFrogDipPx).safeCoerceIn(-6f, 14f)
    }
}
