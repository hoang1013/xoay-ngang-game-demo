package com.example.model.planting

import com.example.model.safeCoerceIn
import kotlin.math.PI
import kotlin.math.sin

/**
 * Pure Kotlin animation & future spritesheet frame controller for planted meadow flora.
 * Drives both current handcrafted Canvas art and drop-in PNG spritesheets identically.
 */
object PlantAnimationController {

    data class PlantSpritesheetSpec(
        val columns: Int = 4,
        val rows: Int = 2,
        val fps: Float = 8f,
        val frameCount: Int = 8,
    )

    data class PlantRenderTransform(
        val scaleX: Float,
        val scaleY: Float,
        val offsetYFrac: Float,
        val swayDegrees: Float,
        val frameIndex: Int,
        val lod: FloraRenderLod,
        val glowAlpha: Float,
    )

    val DEFAULT_SPEC = PlantSpritesheetSpec()

    fun computeTransform(
        flora: PlantedMeadowFlora,
        treeLevel: Int,
        windPhase: Float,
        windStrength: Float,
        windDirection: Float,
        spec: PlantSpritesheetSpec = DEFAULT_SPEC,
    ): PlantRenderTransform {
        val lod = if (flora.type == PlantSeedType.MEADOW_DANDELION) {
            MeadowFloraEngine.dandelionRenderLod(treeLevel)
        } else {
            FloraRenderLod.DETAILED
        }

        val growthScale = (0.48f + 0.52f * flora.growthProgress.safeCoerceIn(0f, 1f)).safeCoerceIn(0.42f, 1.05f)
        val safePhaseTime = flora.phaseElapsedSec.coerceAtLeast(0f)

        var sx = growthScale
        var sy = growthScale
        var offsetYFrac = 0f
        var glowAlpha = 0f

        when (flora.animationPhase) {
            PlantAnimationPhase.SEED_FALLING -> {
                val t = (safePhaseTime / MeadowFloraEngine.SEED_FALLING_DURATION_SEC).safeCoerceIn(0f, 1f)
                val dropEase = 1f - (1f - t) * (1f - t)
                offsetYFrac = -(1f - dropEase) * 0.95f
                sx = 0.52f + 0.16f * dropEase
                sy = 0.52f + 0.16f * dropEase
                glowAlpha = 0.45f * (1f - t)
            }
            PlantAnimationPhase.SPROUTING -> {
                val t = (safePhaseTime / MeadowFloraEngine.SPROUTING_DURATION_SEC).safeCoerceIn(0f, 1f)
                val bounce = sin(t * PI.toFloat()) * 0.22f
                val rise = (0.35f + 0.65f * t).safeCoerceIn(0.35f, 1.15f)
                sx = (growthScale * (rise + bounce * 0.6f)).safeCoerceIn(0.25f, 1.35f)
                sy = (growthScale * (rise + bounce)).safeCoerceIn(0.25f, 1.40f)
                glowAlpha = (1f - t) * 0.55f
            }
            PlantAnimationPhase.CLUSTER_UPGRADE_BURST -> {
                val t = (safePhaseTime / MeadowFloraEngine.CLUSTER_BURST_DURATION_SEC).safeCoerceIn(0f, 1f)
                val pop = sin(t * PI.toFloat()) * 0.28f
                sx = (growthScale * (1f + pop * 0.85f)).safeCoerceIn(0.45f, 1.45f)
                sy = (growthScale * (1f + pop)).safeCoerceIn(0.45f, 1.45f)
                glowAlpha = (1f - t) * 0.72f
            }
            PlantAnimationPhase.GROWING,
            PlantAnimationPhase.IDLE_SWAY -> {
                sx = growthScale
                sy = growthScale
            }
        }

        val gustBoost = ((windStrength - 0.14f) / 0.86f).safeCoerceIn(0f, 1f)
        val typeSwayAmp = when (flora.type) {
            PlantSeedType.REED_GRASS -> 8.5f
            PlantSeedType.MEADOW_FLOWER -> 4.6f
            PlantSeedType.MEADOW_DANDELION -> 5.2f
            else -> 3.0f
        }
        val phaseOffset = (flora.variantSeed % 19) * 0.37f
        val baseSway = sin(windPhase + phaseOffset) * (typeSwayAmp * (1f + gustBoost * 1.4f))
        val directionalLean = windDirection * gustBoost * (typeSwayAmp * 0.9f)
        val swayDeg = (baseSway + directionalLean).safeCoerceIn(-24f, 24f)

        val safeFrames = spec.frameCount.coerceAtLeast(1)
        val cycleSec = safeElapsedCycle(flora, windPhase)
        val frameIdx = ((cycleSec * spec.fps.coerceAtLeast(1f)).toInt().coerceAtLeast(0)) % safeFrames

        return PlantRenderTransform(
            scaleX = sx,
            scaleY = sy,
            offsetYFrac = offsetYFrac,
            swayDegrees = swayDeg,
            frameIndex = frameIdx,
            lod = lod,
            glowAlpha = glowAlpha.safeCoerceIn(0f, 1f),
        )
    }

    private fun safeElapsedCycle(flora: PlantedMeadowFlora, windPhase: Float): Float {
        val w = windPhase.let { if (it.isFinite()) it else 0f }
        return (flora.phaseElapsedSec.coerceAtLeast(0f) + kotlin.math.abs(w) * 0.35f)
    }
}
