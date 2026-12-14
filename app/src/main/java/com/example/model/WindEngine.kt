package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * 4-tier natural wind intensity spectrum:
 * - [LIGHT]: gentle breeze animation & soft canopy rustle; does NOT shed leaves or push grass items.
 * - [MODERATE]: gently drifts falling leaves & meadow seeds without blowing them completely off-screen.
 * - [STRONG]: sweeps leaves away with the wind; letters begin drifting gently along grass; frequent right before rain.
 * - [GALE]: storm squall occurring 1–2 times per rainstorm; sweeps ALL meadow grass items off-screen & drives slanted rain.
 */
enum class WindLevel {
    LIGHT,
    MODERATE,
    STRONG,
    GALE,
}

/**
 * Live world wind & gust state driving:
 * - 4-tier visual wind streaks & ambient breeze wisps
 * - Tree canopy & meadow grass directional lean/sway
 * - Slanted raindrops falling along wind direction & strength
 * - Tiered item physics (leaves, seeds, letters, numbers, number bags)
 * - Big-tree (Lv 8+) Transition Spider swaying & tilting in the wind direction
 */
data class WindState(
    val windLevel: WindLevel = WindLevel.LIGHT,
    val windStrength: Float = 0.12f,
    val windDirection: Float = 1f,
    val gustActive: Boolean = false,
    val gustLevel: WindLevel = WindLevel.LIGHT,
    val gustProgress: Float = 0f,
    val gustDurationSec: Float = 3.0f,
    val gustCenterY: Float = 0.52f,
    val gustBandHalfHeight: Float = 0.16f,
    val gustFrontX: Float = -0.25f,
    val gustPeakStrength: Float = 0.28f,
    val nextGustCooldownSec: Float = 7.5f,
    val gustLeavesSpawned: Int = 0,
    val phase: Float = 0f,
    val spiderSwayDeg: Float = 0f,
    val stormEpisodeActive: Boolean = false,
    val galesInCurrentStorm: Int = 0,
    val maxGalesForCurrentStorm: Int = 2,
)

data class WindStepResult(
    val wind: WindState,
    val gustStartedThisStep: Boolean = false,
    val shouldSpawnGustLeaves: Int = 0,
)

object WindEngine {
    const val AMBIENT_BREEZE_MIN = 0.06f
    const val AMBIENT_BREEZE_MAX = 0.20f
    const val STORM_RAIN_THRESHOLD = 0.55f
    const val GUST_FRONT_HALF_WIDTH = 0.16f
    const val OFF_SCREEN_LEFT_X = -0.09f
    const val OFF_SCREEN_RIGHT_X = 1.09f

    fun levelForStrength(strength: Float): WindLevel = when {
        strength >= 0.84f -> WindLevel.GALE
        strength >= 0.56f -> WindLevel.STRONG
        strength >= 0.34f -> WindLevel.MODERATE
        else -> WindLevel.LIGHT
    }

    fun effectiveLevel(wind: WindState): WindLevel {
        val byStrength = levelForStrength(wind.windStrength)
        return if (wind.gustActive) {
            maxOf(wind.gustLevel, byStrength)
        } else {
            maxOf(wind.windLevel, byStrength)
        }
    }

    fun step(
        current: WindState,
        dt: Float,
        weatherProgress: Float,
        treeLevel: Int,
        isTreeDead: Boolean,
        isMinigameActive: Boolean,
        isPreRain: Boolean = false,
        random: Random = Random,
    ): WindStepResult {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val isRaining = weatherProgress > EnvironmentCycleEngine.RAIN_ACTIVE_THRESHOLD
        val isStormRain = weatherProgress >= STORM_RAIN_THRESHOLD
        val nextPhase = (current.phase + clampedDt * (1.6f + current.windStrength * 2.4f)) % (200f * PI.toFloat())

        // Track rainstorm episodes so Cuồng phong (GALE) occurs strictly 1–2 times per storm
        var stormActive = current.stormEpisodeActive
        var galesInStorm = current.galesInCurrentStorm
        var maxGalesForStorm = current.maxGalesForCurrentStorm
        if (isRaining && !stormActive) {
            stormActive = true
            galesInStorm = 0
            maxGalesForStorm = if (random.nextBoolean()) 2 else 1
        } else if (!isRaining && stormActive) {
            stormActive = false
            galesInStorm = 0
        }

        val rainBaselineBoost = if (isRaining) {
            0.10f * ((weatherProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
        } else if (isPreRain) {
            0.05f
        } else {
            0f
        }
        val ambientStrength = (0.11f + 0.05f * sin(nextPhase * 0.55f) + rainBaselineBoost)
            .coerceIn(AMBIENT_BREEZE_MIN, 0.28f)

        var gustActive = current.gustActive
        var gustLevel = current.gustLevel
        var gustProgress = current.gustProgress
        var gustDuration = current.gustDurationSec
        var gustCenterY = current.gustCenterY
        var gustBandHalfH = current.gustBandHalfHeight
        var gustDir = if (current.windDirection >= 0f) 1f else -1f
        var gustPeak = current.gustPeakStrength
        var cooldown = current.nextGustCooldownSec
        var gustLeavesSpawned = current.gustLeavesSpawned
        var gustStartedThisStep = false
        var spawnLeavesCount = 0

        if (!gustActive) {
            cooldown -= clampedDt
            if (cooldown <= 0f && !isMinigameActive) {
                gustActive = true
                gustStartedThisStep = true
                gustProgress = 0f
                gustDir = if (random.nextFloat() < 0.55f) 1f else -1f

                val roll = random.nextFloat()
                gustLevel = when {
                    isStormRain -> {
                        if (galesInStorm < maxGalesForStorm && roll < 0.42f) {
                            galesInStorm += 1
                            WindLevel.GALE
                        } else if (roll < 0.78f) {
                            WindLevel.STRONG
                        } else if (roll < 0.94f) {
                            WindLevel.MODERATE
                        } else {
                            WindLevel.LIGHT
                        }
                    }
                    isPreRain && !isRaining -> {
                        // Frequent strong winds right before rain arrives
                        when {
                            roll < 0.68f -> WindLevel.STRONG
                            roll < 0.90f -> WindLevel.MODERATE
                            else -> WindLevel.LIGHT
                        }
                    }
                    isRaining -> {
                        when {
                            roll < 0.45f -> WindLevel.STRONG
                            roll < 0.80f -> WindLevel.MODERATE
                            else -> WindLevel.LIGHT
                        }
                    }
                    else -> {
                        // Normal sunny weather: mostly gentle & moderate breezes, occasional brisk strong gust
                        when {
                            roll < 0.46f -> WindLevel.LIGHT
                            roll < 0.84f -> WindLevel.MODERATE
                            else -> WindLevel.STRONG
                        }
                    }
                }

                when (gustLevel) {
                    WindLevel.LIGHT -> {
                        gustDuration = 2.6f + random.nextFloat() * 0.9f
                        gustCenterY = 0.32f + random.nextFloat() * 0.22f
                        gustBandHalfH = 0.16f
                        gustPeak = 0.22f + random.nextFloat() * 0.09f
                    }
                    WindLevel.MODERATE -> {
                        gustDuration = 2.8f + random.nextFloat() * 0.9f
                        gustCenterY = 0.46f + random.nextFloat() * 0.26f
                        gustBandHalfH = 0.18f
                        gustPeak = 0.40f + random.nextFloat() * 0.12f
                    }
                    WindLevel.STRONG -> {
                        gustDuration = 2.8f + random.nextFloat() * 1.0f
                        gustCenterY = 0.48f + random.nextFloat() * 0.24f
                        gustBandHalfH = 0.22f
                        gustPeak = 0.62f + random.nextFloat() * 0.16f
                    }
                    WindLevel.GALE -> {
                        gustDuration = 3.2f + random.nextFloat() * 0.9f
                        gustCenterY = 0.54f
                        gustBandHalfH = 0.44f
                        gustPeak = 0.90f + random.nextFloat() * 0.10f
                    }
                }

                gustLeavesSpawned = 0
                cooldown = when {
                    gustLevel == WindLevel.GALE -> 14.0f + random.nextFloat() * 7.0f
                    isPreRain && !isRaining -> 4.5f + random.nextFloat() * 3.0f
                    isRaining -> 7.5f + random.nextFloat() * 4.5f
                    else -> 9.5f + random.nextFloat() * 6.0f
                }
            }
        }

        val nextStrength: Float
        val nextFrontX: Float
        val nextWindLevel: WindLevel
        if (gustActive) {
            gustProgress = (gustProgress + clampedDt / gustDuration.coerceAtLeast(1.2f)).coerceIn(0f, 1f)
            val envelope = sin(PI * gustProgress).toFloat().coerceIn(0f, 1f)
            nextStrength = maxOf(ambientStrength, ambientStrength + (gustPeak - ambientStrength) * envelope)
            nextFrontX = if (gustDir > 0f) {
                -0.16f + gustProgress * 1.32f
            } else {
                1.16f - gustProgress * 1.32f
            }
            nextWindLevel = if (envelope > 0.22f) gustLevel else levelForStrength(nextStrength)

            // Shed canopy leaves only when the tree has a canopy (Lv 2+) and wind is MODERATE+
            val maxLeavesForGust = when (gustLevel) {
                WindLevel.LIGHT -> 0
                WindLevel.MODERATE -> 2
                WindLevel.STRONG -> 4
                WindLevel.GALE -> 6
            }
            if (!isTreeDead && treeLevel >= 2 && maxLeavesForGust > 0 &&
                gustLeavesSpawned < maxLeavesForGust &&
                abs(nextFrontX - TreeGeometryHelper.TREE_CENTER_X) < 0.24f
            ) {
                val targetSpawn = if (gustProgress > 0.55f) maxLeavesForGust else (maxLeavesForGust / 2).coerceAtLeast(1)
                if (gustLeavesSpawned < targetSpawn) {
                    spawnLeavesCount = (targetSpawn - gustLeavesSpawned).coerceAtMost(2)
                    gustLeavesSpawned += spawnLeavesCount
                }
            }

            if (gustProgress >= 1f) {
                gustActive = false
                gustProgress = 0f
                gustLevel = WindLevel.LIGHT
            }
        } else {
            nextStrength = current.windStrength + (ambientStrength - current.windStrength) * (clampedDt * 2.5f).coerceIn(0f, 1f)
            nextFrontX = if (gustDir > 0f) -0.25f else 1.25f
            nextWindLevel = levelForStrength(nextStrength)
        }

        // Big tree (Lv 8+, 2-view level) spider sways & leans in the direction of the wind
        val targetSpiderSwayDeg = if (TreeGeometryHelper.isTwoViewLevel(treeLevel) && !isTreeDead) {
            val baseTilt = gustDir * (nextStrength * 26f)
            val flutter = sin(nextPhase * 1.85f) * (2.2f + nextStrength * 9.5f)
            (baseTilt + flutter).coerceIn(-34f, 34f)
        } else {
            0f
        }
        val smoothSpiderSwayDeg = current.spiderSwayDeg +
            (targetSpiderSwayDeg - current.spiderSwayDeg) * (clampedDt * 5.2f).coerceIn(0f, 1f)

        return WindStepResult(
            wind = WindState(
                windLevel = nextWindLevel,
                windStrength = nextStrength.coerceIn(0f, 1f),
                windDirection = gustDir,
                gustActive = gustActive,
                gustLevel = gustLevel,
                gustProgress = gustProgress,
                gustDurationSec = gustDuration,
                gustCenterY = gustCenterY,
                gustBandHalfHeight = gustBandHalfH,
                gustFrontX = nextFrontX,
                gustPeakStrength = gustPeak,
                nextGustCooldownSec = cooldown,
                gustLeavesSpawned = gustLeavesSpawned,
                phase = nextPhase,
                spiderSwayDeg = smoothSpiderSwayDeg,
                stormEpisodeActive = stormActive,
                galesInCurrentStorm = galesInStorm,
                maxGalesForCurrentStorm = maxGalesForStorm,
            ),
            gustStartedThisStep = gustStartedThisStep,
            shouldSpawnGustLeaves = spawnLeavesCount,
        )
    }

    /**
     * Returns true if a world-space point `(normX, normY)` is directly caught inside the active wind gust front
     * at or above [minLevel].
     */
    fun isPointHitByGust(
        wind: WindState,
        normX: Float,
        normY: Float,
        extraHalfHeight: Float = 0f,
        minLevel: WindLevel = WindLevel.MODERATE,
    ): Boolean {
        if (!wind.gustActive) return false
        val activeLevel = effectiveLevel(wind)
        if (activeLevel < minLevel) return false
        val minStrength = when (minLevel) {
            WindLevel.LIGHT -> 0.16f
            WindLevel.MODERATE -> 0.30f
            WindLevel.STRONG -> 0.50f
            WindLevel.GALE -> 0.72f
        }
        if (wind.windStrength < minStrength) return false
        val dx = abs(normX - wind.gustFrontX)
        val dy = abs(normY - wind.gustCenterY)
        val halfWidth = if (activeLevel == WindLevel.GALE) GUST_FRONT_HALF_WIDTH * 1.55f else GUST_FRONT_HALF_WIDTH
        return dx <= halfWidth && dy <= (wind.gustBandHalfHeight + extraHalfHeight)
    }

    fun stepFallingLeafWithWind(
        leaf: FallingLeaf,
        wind: WindState,
        dt: Float,
        simTimeSec: Float,
        groundY: Float,
    ): FallingLeaf? {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val level = effectiveLevel(wind)
        val hitByGust = isPointHitByGust(wind, leaf.normX, leaf.normY, extraHalfHeight = 0.18f, minLevel = WindLevel.MODERATE)
        val dir = if (wind.windDirection >= 0f) 1f else -1f

        val (targetWindVx, liftVy, canBlowOffScreen) = when (level) {
            WindLevel.LIGHT -> Triple(
                dir * (0.04f + wind.windStrength * 0.14f),
                0f,
                false,
            )
            WindLevel.MODERATE -> Triple(
                dir * (if (hitByGust) 0.20f else 0.11f + wind.windStrength * 0.14f),
                if (hitByGust) -0.015f else 0f,
                false, // Moderate breeze drifts leaves gently without blowing them completely away
            )
            WindLevel.STRONG -> Triple(
                dir * (0.34f + wind.windStrength * 0.64f) * (if (hitByGust) 1.0f else 0.65f),
                if (hitByGust) -0.055f * wind.windStrength else 0f,
                true,
            )
            WindLevel.GALE -> Triple(
                dir * (0.58f + wind.windStrength * 0.92f),
                -0.085f * wind.windStrength,
                true,
            )
        }

        val blendRate = if (hitByGust) 5.2f else 2.4f
        val nextVx = leaf.vx + (targetWindVx - leaf.vx) * (clampedDt * blendRate).coerceIn(0f, 1f)
        val swayVx = sin(simTimeSec * 4f + leaf.uid) * 0.035f
        val nextVy = (leaf.vy + liftVy * clampedDt).coerceIn(0.02f, 0.24f)

        val rawNx = leaf.normX + (nextVx + swayVx) * clampedDt
        val ny = leaf.normY + nextVy * clampedDt

        if (ny > groundY + 0.04f) {
            return null
        }
        if (canBlowOffScreen && (rawNx < OFF_SCREEN_LEFT_X || rawNx > OFF_SCREEN_RIGHT_X)) {
            return null
        }
        val nx = if (canBlowOffScreen) rawNx else rawNx.coerceIn(0.06f, 0.94f)
        val spinSpeed = (nextVx * 240f) + sin(simTimeSec * 5f + leaf.uid) * 45f
        val nextRot = (leaf.rotationDeg + spinSpeed * clampedDt) % 360f
        val nextAlpha = (1f - (ny - 0.4f).coerceAtLeast(0f)).coerceIn(0.25f, 1f)
        return leaf.copy(
            normX = nx,
            normY = ny,
            vx = nextVx,
            vy = nextVy,
            alpha = nextAlpha,
            rotationDeg = nextRot,
        )
    }

    /**
     * Gentle horizontal drift for meadow seeds in [WindLevel.MODERATE] or [WindLevel.STRONG] wind:
     * nudges the seed along the grass without ever blowing it completely off-screen.
     */
    fun stepGentleDriftingSeed(
        seed: DroppedSeed,
        wind: WindState,
        dt: Float,
        simTimeSec: Float,
    ): DroppedSeed {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val dir = if (wind.windDirection >= 0f) 1f else -1f
        val speed = if (effectiveLevel(wind) >= WindLevel.STRONG) 0.26f else 0.16f
        val nx = (seed.normX + dir * speed * clampedDt).coerceIn(0.12f, 0.88f)
        val tilt = (dir * 12f + sin(simTimeSec * 7f + seed.uid) * 6f).coerceIn(-20f, 20f)
        return seed.copy(
            normX = nx,
            vx = dir * speed * 0.4f,
            tiltZDeg = tilt,
            isSettled = false,
            isBlownByWind = false,
        )
    }

    /**
     * Full storm-gale sweep for [DroppedSeed] in [WindLevel.GALE]: lifts & carries off-screen.
     */
    fun stepWindSweptSeed(
        seed: DroppedSeed,
        wind: WindState,
        dt: Float,
        simTimeSec: Float,
    ): DroppedSeed? {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val dir = if (wind.windDirection >= 0f) 1f else -1f
        val targetVx = dir * (0.82f + wind.windStrength * 0.54f)
        val nextVx = seed.vx + (targetVx - seed.vx) * (clampedDt * 4.8f).coerceIn(0f, 1f)
        val flutterVy = -0.14f + sin(simTimeSec * 9f + seed.uid) * 0.14f
        val nx = seed.normX + nextVx * clampedDt
        val ny = (seed.normY + flutterVy * clampedDt).coerceIn(0.14f, 0.88f)
        if (nx < OFF_SCREEN_LEFT_X || nx > OFF_SCREEN_RIGHT_X) {
            return null
        }
        val leanTilt = (dir * 28f + sin(simTimeSec * 12f + seed.uid) * 16f).coerceIn(-45f, 45f)
        return seed.copy(
            normX = nx,
            normY = ny,
            vx = nextVx,
            vy = flutterVy,
            tiltZDeg = leanTilt,
            isSettled = false,
            isBlownByWind = true,
        )
    }

    /**
     * Gentle meadow slide for letter tokens in [WindLevel.STRONG] wind:
     * letters begin drifting smoothly along the grass without disappearing off-screen.
     */
    fun stepGentleDriftingToken(
        token: DroppedToken,
        wind: WindState,
        dt: Float,
        simTimeSec: Float,
    ): DroppedToken {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val dir = if (wind.windDirection >= 0f) 1f else -1f
        val speed = 0.14f + (wind.windStrength - 0.50f).coerceAtLeast(0f) * 0.22f
        val nx = (token.normX + dir * speed * clampedDt).coerceIn(0.10f, 0.90f)
        val tilt = (dir * 11f + sin(simTimeSec * 6.5f + token.uid) * 6f).coerceIn(-18f, 18f)
        return token.copy(
            normX = nx,
            vx = dir * speed * 0.45f,
            tiltZDeg = tilt,
            isSettled = false,
            isBlownByWind = false,
        )
    }

    /**
     * Full storm-gale sweep for [DroppedToken] (numbers & letters) in [WindLevel.GALE].
     */
    fun stepWindSweptToken(
        token: DroppedToken,
        wind: WindState,
        dt: Float,
        simTimeSec: Float,
    ): DroppedToken? {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val dir = if (wind.windDirection >= 0f) 1f else -1f
        val targetVx = dir * (0.78f + wind.windStrength * 0.56f)
        val nextVx = token.vx + (targetVx - token.vx) * (clampedDt * 4.5f).coerceIn(0f, 1f)
        val flutterVy = -0.10f + sin(simTimeSec * 8f + token.uid) * 0.14f
        val nx = token.normX + nextVx * clampedDt
        val ny = (token.normY + flutterVy * clampedDt).coerceIn(0.14f, 0.86f)
        if (nx < OFF_SCREEN_LEFT_X || nx > OFF_SCREEN_RIGHT_X) {
            return null
        }
        val leanTilt = (dir * 24f + sin(simTimeSec * 10f + token.uid) * 14f).coerceIn(-40f, 40f)
        return token.copy(
            normX = nx,
            normY = ny,
            vx = nextVx,
            vy = flutterVy,
            tiltZDeg = leanTilt,
            isSettled = false,
            isBlownByWind = true,
        )
    }

    /**
     * Full storm-gale sweep for [NumberBagItem] in [WindLevel.GALE].
     */
    fun stepWindSweptNumberBag(
        bag: NumberBagItem,
        wind: WindState,
        dt: Float,
        simTimeSec: Float,
    ): NumberBagItem? {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        val dir = if (wind.windDirection >= 0f) 1f else -1f
        val targetVx = dir * (0.68f + wind.windStrength * 0.48f)
        val nextVx = bag.vx + (targetVx - bag.vx) * (clampedDt * 4.2f).coerceIn(0f, 1f)
        val flutterVy = -0.09f + sin(simTimeSec * 7f + bag.uid) * 0.10f
        val nx = bag.normX + nextVx * clampedDt
        val ny = (bag.normY + flutterVy * clampedDt).coerceIn(0.16f, 0.88f)
        if (nx < OFF_SCREEN_LEFT_X || nx > OFF_SCREEN_RIGHT_X) {
            return null
        }
        return bag.copy(
            normX = nx,
            normY = ny,
            vx = nextVx,
            vy = flutterVy,
            isSettled = false,
            isBlownByWind = true,
        )
    }
}
