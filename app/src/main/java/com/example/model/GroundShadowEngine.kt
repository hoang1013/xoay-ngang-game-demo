package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Unified celestial light state shared by [EnvironmentCanvas] (Sun/Moon sky arc)
 * and [GroundShadowEngine] (automatic soft ground shadows under all ground animals).
 */
data class CelestialLightState(
    val lightNormX: Float,
    val lightNormY: Float,
    val isMoonlight: Boolean,
    val celestialAlpha: Float,
    val shadowStrength: Float,
    val ambientContactStrength: Float,
    val elongationFactor: Float,
    val globalDirX: Float,
    val globalDirY: Float,
)

/**
 * Computed screen-space geometry and opacity for a feathered circular/oval ground shadow.
 */
data class GroundShadowSpec(
    val centerXPx: Float,
    val centerYPx: Float,
    val radiusXPx: Float,
    val radiusYPx: Float,
    val coreCenterXPx: Float,
    val coreCenterYPx: Float,
    val coreRadiusXPx: Float,
    val coreRadiusYPx: Float,
    val castAlpha: Float,
    val contactAlpha: Float,
    val isMoonlight: Boolean,
)

data class ShadowBodyProfile(
    val widthFactor: Float,
    val heightFactor: Float,
    val footLiftPxRatio: Float = 0.04f,
)

/**
 * Computes physically inspired 2.5D ground shadows driven by real-time Sun & Moon sky arcs,
 * weather cloud cover, animal jump altitude, and dynamic movement/breathing deformation.
 */
object GroundShadowEngine {
    const val NIGHT_SWITCH_PROGRESS = 0.65f

    /**
     * Computes exact Sun (`dayNightProgress < 0.65f`) or Moon (`>= 0.65f`) normalized sky coordinates
     * and directional shadow parameters.
     */
    fun computeCelestialLight(
        dayNightProgress: Float,
        weatherProgress: Float = 0f,
    ): CelestialLightState {
        val dn = dayNightProgress.coerceIn(0f, 1f)
        val weather = weatherProgress.coerceIn(0f, 1f)
        val isMoon = dn >= NIGHT_SWITCH_PROGRESS

        val lightX: Float
        val lightY: Float
        val celestialVisibility: Float
        val baseShadowStrength: Float

        if (!isMoon) {
            val sunT = (dn / NIGHT_SWITCH_PROGRESS).coerceIn(0f, 1f)
            // Sun arcs left (east, 0.22) -> high zenith (0.52) -> right (west, 0.84)
            lightX = 0.22f + sunT * 0.62f
            val arcElev = sin((0.18f + sunT * 0.78f) * PI.toFloat()).coerceIn(0f, 1f)
            lightY = 0.11f + (1f - arcElev) * 0.21f
            // Soft twilight fade as sun dips near sunset (0.54..0.65)
            val sunsetFade = (1f - ((dn - 0.52f) / 0.13f).coerceIn(0f, 1f))
            celestialVisibility = (1f - weather * 0.58f) * (0.18f + 0.82f * sunsetFade)
            baseShadowStrength = 0.44f * (0.28f + 0.72f * sunsetFade)
        } else {
            val moonT = ((dn - NIGHT_SWITCH_PROGRESS) / (1f - NIGHT_SWITCH_PROGRESS)).coerceIn(0f, 1f)
            // Moon rises left-east (0.24) -> peaks (0.54, 0.14) -> glides right-west (0.80)
            lightX = 0.24f + moonT * 0.56f
            val arcElev = sin((0.16f + moonT * 0.74f) * PI.toFloat()).coerceIn(0f, 1f)
            lightY = 0.14f + (1f - arcElev) * 0.14f
            // Moon fades in smoothly right after dusk handoff (0.65..0.74)
            val moonRiseFade = ((dn - NIGHT_SWITCH_PROGRESS) / 0.09f).coerceIn(0f, 1f)
            celestialVisibility = (1f - weather * 0.48f) * (0.25f + 0.75f * moonRiseFade)
            baseShadowStrength = 0.34f * (0.35f + 0.65f * moonRiseFade)
        }

        // Overcast/rain softens directional shadows while keeping soft ambient contact occlusion
        val weatherAtten = (1f - weather * 0.55f).coerceIn(0.38f, 1f)
        val shadowStrength = (baseShadowStrength * weatherAtten).coerceIn(0.10f, 0.48f)
        val ambientContactStrength = ((if (isMoon) 0.22f else 0.26f) * (1f - weather * 0.20f)).coerceIn(0.14f, 0.28f)

        // Low-altitude sun/moon stretches shadow further along the ground
        val lowFactor = ((lightY - 0.10f) / 0.22f).coerceIn(0f, 1f)
        val elongationFactor = 1.0f + lowFactor * 0.42f + abs(0.50f - lightX) * 0.45f

        // Global cast direction opposite to the celestial light source
        val globalDirX = ((0.50f - lightX) * 1.95f).coerceIn(-1.0f, 1.0f)
        val globalDirY = (0.14f + lowFactor * 0.16f)

        return CelestialLightState(
            lightNormX = lightX,
            lightNormY = lightY,
            isMoonlight = isMoon,
            celestialAlpha = celestialVisibility.coerceIn(0.08f, 1f),
            shadowStrength = shadowStrength,
            ambientContactStrength = ambientContactStrength,
            elongationFactor = elongationFactor.coerceIn(1.0f, 1.55f),
            globalDirX = globalDirX,
            globalDirY = globalDirY,
        )
    }

    /**
     * Computes a dynamic, soft-edged oval ground shadow for any ground animal.
     *
     * @param animalNormX Horizontal world position (0..1).
     * @param groundNormY Ground contact Y on the animal's depth lane (excludes jump lift).
     * @param altitudeNorm Vertical height above ground in normalized screen height (>= 0).
     * @param visualSizePx Rendered sprite size in pixels.
     * @param screenWidthPx Canvas width in pixels.
     * @param screenHeightPx Canvas height in pixels.
     * @param light Active [CelestialLightState] from [computeCelestialLight].
     * @param profile Species silhouette ratio.
     * @param motionStretch Dynamic locomotion stretch in [-0.20f..+0.25f] (crouch widens, stride pulses).
     * @param facingRight Subtle body lean bias.
     * @param opacityMultiplier Extra fade (e.g. scene transition alpha or water entry).
     */
    fun computeAnimalShadow(
        animalNormX: Float,
        groundNormY: Float,
        altitudeNorm: Float,
        visualSizePx: Float,
        screenWidthPx: Float,
        screenHeightPx: Float,
        light: CelestialLightState,
        profile: ShadowBodyProfile = ShadowBodyProfile(widthFactor = 0.70f, heightFactor = 0.22f),
        motionStretch: Float = 0f,
        facingRight: Boolean = true,
        opacityMultiplier: Float = 1f,
    ): GroundShadowSpec {
        val alt = altitudeNorm.coerceAtLeast(0f)
        val clampedMotion = motionStretch.coerceIn(-0.22f, 0.28f)
        val footXPx = animalNormX * screenWidthPx
        val footYPx = groundNormY * screenHeightPx - visualSizePx * profile.footLiftPxRatio

        // Directional vector points AWAY from Sun/Moon, blending global light angle + local parallax
        val localDeltaX = (animalNormX - light.lightNormX).coerceIn(-0.65f, 0.65f)
        val combinedDirX = (light.globalDirX * 0.76f + localDeltaX * 0.42f).coerceIn(-1.15f, 1.15f)

        // Base footprint radii
        val baseRx = (visualSizePx * profile.widthFactor * 0.5f).coerceAtLeast(8f)
        val baseRy = (visualSizePx * profile.heightFactor * 0.5f).coerceAtLeast(3.5f)

        // Jumping / airborne animals cast smaller, softer, further-shifted shadows on the grass below
        val altitudeScale = (1f - alt * 4.4f).coerceIn(0.42f, 1f)
        val altitudeAlpha = (1f - alt * 3.8f).coerceIn(0.24f, 1f)
        val altitudeContactAlpha = (1f - alt * 11.0f).coerceIn(0f, 1f)

        val stretchX = (light.elongationFactor * (1f + clampedMotion)).coerceIn(0.82f, 1.72f)
        val stretchY = (1f - clampedMotion * 0.22f + (light.elongationFactor - 1f) * 0.14f).coerceIn(0.82f, 1.25f)

        val radiusXPx = baseRx * stretchX * altitudeScale
        val radiusYPx = baseRy * stretchY * altitudeScale

        // Directional cast shift grows with sun/moon angle AND animal altitude above ground
        val baseCastShiftX = combinedDirX * baseRx * (0.48f + (light.elongationFactor - 1f) * 0.65f)
        val altitudeShiftX = combinedDirX * alt * screenHeightPx * 0.42f
        val leanBiasX = (if (facingRight) 1f else -1f) * baseRx * clampedMotion * 0.16f
        val castOffsetXPx = baseCastShiftX + altitudeShiftX + leanBiasX
        val castOffsetYPx = baseRy * light.globalDirY + alt * screenHeightPx * 0.08f

        val coreRadiusXPx = baseRx * (0.76f + clampedMotion * 0.20f).coerceIn(0.60f, 0.96f) * altitudeScale
        val coreRadiusYPx = baseRy * (0.74f - clampedMotion * 0.10f).coerceIn(0.58f, 0.90f) * altitudeScale

        val alphaMult = opacityMultiplier.coerceIn(0f, 1f)
        val crouchDarken = (1f + clampedMotion.coerceAtLeast(0f) * 0.35f).coerceIn(1f, 1.12f)
        val castAlpha = (light.shadowStrength * altitudeAlpha * crouchDarken * alphaMult).coerceIn(0f, 0.58f)
        val contactAlpha = (light.ambientContactStrength * altitudeContactAlpha * crouchDarken * alphaMult).coerceIn(0f, 0.42f)

        return GroundShadowSpec(
            centerXPx = footXPx + castOffsetXPx,
            centerYPx = footYPx + castOffsetYPx,
            radiusXPx = radiusXPx,
            radiusYPx = radiusYPx,
            coreCenterXPx = footXPx + combinedDirX * baseRx * 0.10f,
            coreCenterYPx = footYPx + baseRy * 0.06f,
            coreRadiusXPx = coreRadiusXPx,
            coreRadiusYPx = coreRadiusYPx,
            castAlpha = castAlpha,
            contactAlpha = contactAlpha,
            isMoonlight = light.isMoonlight,
        )
    }

    /**
     * Motion deformation helper for frogs/squirrels:
     * - Crouch anticipation (`hopProgress < TAKEOFF_PROGRESS`): widens slightly as body presses down.
     * - Mid-air leap: narrows slightly during peak stretch, widens back on landing.
     * - Idle: gentle organic breathing cycle.
     */
    fun hoppingMotionStretch(
        isHopping: Boolean,
        hopProgress: Float,
        idleBreathPhase: Float,
        takeoffProgress: Float = FrogCanvasController.TAKEOFF_PROGRESS,
    ): Float {
        if (!isHopping) {
            return sin(idleBreathPhase * 2f * PI.toFloat()) * 0.045f
        }
        return if (hopProgress < takeoffProgress) {
            // Anticipation crouch before liftoff -> slightly wider, firmer shadow
            val crouchT = (hopProgress / takeoffProgress.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
            sin(crouchT * PI.toFloat()) * 0.14f
        } else {
            val airT = ((hopProgress - takeoffProgress) / (1f - takeoffProgress).coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            // Streamlined stretch mid-jump, gentle squash at touchdown
            -sin(airT * PI.toFloat()) * 0.12f + cos(airT * PI.toFloat()).let { if (airT > 0.85f) 0.08f else 0f }
        }
    }

    /**
     * Motion deformation helper for walking/trotting/attacking ground ecosystem creatures.
     */
    fun creatureMotionStretch(
        behavior: CreatureBehaviorState,
        ageSec: Float,
        attackPulse: Float,
        uidSeed: Float,
    ): Float {
        return when (behavior) {
            CreatureBehaviorState.APPROACHING_TREE,
            CreatureBehaviorState.ROAMING,
            -> sin(ageSec * 6.5f + uidSeed) * 0.10f

            CreatureBehaviorState.FLEEING -> sin(ageSec * 11.5f + uidSeed) * 0.15f

            CreatureBehaviorState.ATTACKING_TREE -> {
                val baseBreath = sin(ageSec * 3.2f + uidSeed) * 0.04f
                baseBreath + attackPulse.coerceIn(0f, 1f) * 0.16f
            }

            else -> sin(ageSec * 2.2f + uidSeed) * 0.035f
        }
    }

    fun profileForEcosystemKind(kind: EcosystemCreatureKind): ShadowBodyProfile = when (kind) {
        EcosystemCreatureKind.FOREST_ELEPHANT -> ShadowBodyProfile(widthFactor = 0.86f, heightFactor = 0.25f, footLiftPxRatio = 0.03f)
        EcosystemCreatureKind.RHINO -> ShadowBodyProfile(widthFactor = 0.84f, heightFactor = 0.24f, footLiftPxRatio = 0.03f)
        EcosystemCreatureKind.FOREST_BEAR -> ShadowBodyProfile(widthFactor = 0.80f, heightFactor = 0.24f, footLiftPxRatio = 0.03f)
        EcosystemCreatureKind.GIRAFFE -> ShadowBodyProfile(widthFactor = 0.64f, heightFactor = 0.20f, footLiftPxRatio = 0.02f)
        EcosystemCreatureKind.WILD_BOAR -> ShadowBodyProfile(widthFactor = 0.82f, heightFactor = 0.24f, footLiftPxRatio = 0.04f)
        EcosystemCreatureKind.TIGER_LEOPARD -> ShadowBodyProfile(widthFactor = 0.84f, heightFactor = 0.23f, footLiftPxRatio = 0.04f)
        EcosystemCreatureKind.BEAVER -> ShadowBodyProfile(widthFactor = 0.78f, heightFactor = 0.23f, footLiftPxRatio = 0.04f)
        EcosystemCreatureKind.SNAKE -> ShadowBodyProfile(widthFactor = 0.86f, heightFactor = 0.17f, footLiftPxRatio = 0.05f)
        EcosystemCreatureKind.ANT,
        EcosystemCreatureKind.INCHWORM,
        EcosystemCreatureKind.SNAIL,
        -> ShadowBodyProfile(widthFactor = 0.66f, heightFactor = 0.20f, footLiftPxRatio = 0.05f)
        else -> ShadowBodyProfile(widthFactor = 0.68f, heightFactor = 0.22f, footLiftPxRatio = 0.04f)
    }

    fun profileForSpecies(species: SpeciesId): ShadowBodyProfile = when (species) {
        SpeciesId.LARGE_FROG -> ShadowBodyProfile(widthFactor = 0.74f, heightFactor = 0.23f, footLiftPxRatio = 0.05f)
        SpeciesId.SMALL_FROG -> ShadowBodyProfile(widthFactor = 0.68f, heightFactor = 0.22f, footLiftPxRatio = 0.05f)
        SpeciesId.SQUIRREL -> ShadowBodyProfile(widthFactor = 0.72f, heightFactor = 0.22f, footLiftPxRatio = 0.04f)
        SpeciesId.SPARROW -> ShadowBodyProfile(widthFactor = 0.56f, heightFactor = 0.18f, footLiftPxRatio = 0.04f)
        SpeciesId.WHITE_RABBIT -> ShadowBodyProfile(widthFactor = 0.68f, heightFactor = 0.22f, footLiftPxRatio = 0.04f)
        SpeciesId.KITTEN, SpeciesId.PUPPY -> ShadowBodyProfile(widthFactor = 0.74f, heightFactor = 0.23f, footLiftPxRatio = 0.04f)
        else -> ShadowBodyProfile(widthFactor = 0.70f, heightFactor = 0.22f, footLiftPxRatio = 0.04f)
    }
}
