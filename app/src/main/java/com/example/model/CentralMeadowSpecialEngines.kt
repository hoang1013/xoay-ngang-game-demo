package com.example.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * A single puffy sky cloud in the "Giai Điệu Gọi Mưa" (Rain-Calling Melody) recovery mechanic.
 */
data class RainMelodyCloud(
    val uid: Long,
    val numericValue: Int,
    val displayLabel: String,
    val normX: Float,
    val normY: Float,
    val isLit: Boolean = false,
    val litOrderIndex: Int = -1,
    val shakeSec: Float = 0f,
)

data class RainMelodyState(
    val clouds: List<RainMelodyCloud> = emptyList(),
    val nextOrderIndex: Int = 0,
    val rainbowRainRemainingSec: Float = 0f,
    val cooldownSec: Float = 0f,
    val completionBannerSec: Float = 0f,
) {
    val isRainbowRainActive: Boolean
        get() = rainbowRainRemainingSec > 0f
}

data class RainMelodyTapResult(
    val nextState: RainMelodyState,
    val tappedCloud: RainMelodyCloud,
    val matched: Boolean,
    val completedAllFour: Boolean,
    /** Pentatonic marimba note index: 0=C5, 1=D5, 2=E5, 3=G5, 4=A5 (bonus completion note). */
    val pentatonicNoteIndex: Int?,
    val treeHpHeal: Float,
    val speechVi: String?,
)

/**
 * Pure deterministic engine for "Giai Điệu Gọi Mưa":
 * - Triggers automatically when `hiddenHealth < 55f`, weather is sunny (`weatherProgress < 0.35f`),
 *   no duel is active, and tree is alive.
 * - Spawns 4 shuffled sky clouds adapted to difficulty (GENTLE: 1..4, DEFAULT: 4 distinct from 1..9,
 *   SUPER: 4 small arithmetic expressions with distinct answers).
 * - Tapping all 4 clouds in ascending order activates a 10-second Rainbow Rain shower healing +25 HP!
 */
object RainMelodyEngine {
    const val HEALTH_TRIGGER_THRESHOLD: Float = 55f
    const val HEALTH_DISMISS_THRESHOLD: Float = 72f
    const val SUNNY_WEATHER_MAX: Float = 0.35f
    const val RAINBOW_RAIN_DURATION_SEC: Float = 10.0f
    const val RAINBOW_RAIN_HP_HEAL: Float = 25f
    const val POST_RAIN_COOLDOWN_SEC: Float = 18.0f

    private val CLOUD_SLOTS: List<Pair<Float, Float>> = listOf(
        0.16f to 0.205f,
        0.38f to 0.165f,
        0.62f to 0.165f,
        0.84f to 0.205f,
    )

    fun canSpawn(
        hiddenHealth: Float,
        weatherProgress: Float,
        isTreeDead: Boolean,
        isRebirthingTree: Boolean,
        isDuelActive: Boolean,
        state: RainMelodyState,
        parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    ): Boolean {
        if (!parentMode.tuning.allowRainMelodyClouds) return false
        if (isTreeDead || isRebirthingTree || isDuelActive) return false
        if (hiddenHealth >= HEALTH_TRIGGER_THRESHOLD) return false
        if (weatherProgress >= SUNNY_WEATHER_MAX) return false
        if (state.rainbowRainRemainingSec > 0f || state.cooldownSec > 0f) return false
        return state.clouds.isEmpty()
    }

    fun buildClouds(
        parentMode: ParentDifficultyMode,
        nextUid: () -> Long,
        random: Random = Random.Default,
    ): List<RainMelodyCloud> {
        if (!parentMode.tuning.allowRainMelodyClouds) return emptyList()
        val pairs: List<Pair<Int, String>> = when (parentMode) {
            ParentDifficultyMode.GENTLE -> return emptyList()

            ParentDifficultyMode.DEFAULT -> (1..9).toList().shuffled(random).take(4).map { it to it.toString() }

            ParentDifficultyMode.SUPER -> {
                val results = (3..14).toList().shuffled(random).take(4)
                results.map { ans ->
                    val useAdd = random.nextBoolean() || ans >= 12
                    val expr = if (useAdd && ans >= 2) {
                        val a = 1 + random.nextInt((ans - 1).coerceAtLeast(1))
                        val b = ans - a
                        "$a+$b"
                    } else {
                        val b = 1 + random.nextInt(5)
                        val a = ans + b
                        "$a-$b"
                    }
                    ans to expr
                }
            }
        }
        val shuffledPairs = pairs.shuffled(random)
        return CLOUD_SLOTS.mapIndexed { idx, (nx, ny) ->
            val (value, label) = shuffledPairs[idx]
            RainMelodyCloud(
                uid = nextUid(),
                numericValue = value,
                displayLabel = label,
                normX = nx,
                normY = ny,
            )
        }
    }

    fun step(
        state: RainMelodyState,
        dt: Float,
        hiddenHealth: Float,
        weatherProgress: Float,
        isTreeDead: Boolean,
        isRebirthingTree: Boolean,
        isDuelActive: Boolean,
        parentMode: ParentDifficultyMode,
        nextUid: () -> Long,
        random: Random = Random.Default,
    ): RainMelodyState {
        val safeDt = dt.coerceIn(0f, 0.08f)
        if (safeDt <= 0f) return state

        val nextRainbow = (state.rainbowRainRemainingSec - safeDt).coerceAtLeast(0f)
        val nextCooldown = if (nextRainbow > 0f) {
            state.cooldownSec
        } else {
            (state.cooldownSec - safeDt).coerceAtLeast(0f)
        }
        val nextBanner = (state.completionBannerSec - safeDt).coerceAtLeast(0f)

        // Dismiss unfinished clouds if tree died, duel started, natural rain arrived, tree recovered, or Gentle Mode disabled clouds
        val shouldDismissClouds = state.clouds.isNotEmpty() && (
            !parentMode.tuning.allowRainMelodyClouds ||
                isTreeDead ||
                isRebirthingTree ||
                isDuelActive ||
                weatherProgress >= 0.45f ||
                hiddenHealth >= HEALTH_DISMISS_THRESHOLD
            )
        if (shouldDismissClouds) {
            return state.copy(
                clouds = emptyList(),
                nextOrderIndex = 0,
                rainbowRainRemainingSec = nextRainbow,
                cooldownSec = nextCooldown,
                completionBannerSec = nextBanner,
            )
        }

        val decayedClouds = state.clouds.map { c ->
            if (c.shakeSec > 0f) c.copy(shakeSec = (c.shakeSec - safeDt).coerceAtLeast(0f)) else c
        }
        val intermediate = state.copy(
            clouds = decayedClouds,
            rainbowRainRemainingSec = nextRainbow,
            cooldownSec = nextCooldown,
            completionBannerSec = nextBanner,
        )

        if (canSpawn(hiddenHealth, weatherProgress, isTreeDead, isRebirthingTree, isDuelActive, intermediate, parentMode)) {
            return intermediate.copy(
                clouds = buildClouds(parentMode, nextUid, random),
                nextOrderIndex = 0,
            )
        }
        return intermediate
    }

    fun onTapCloud(
        state: RainMelodyState,
        cloudUid: Long,
    ): RainMelodyTapResult? {
        val tapped = state.clouds.firstOrNull { it.uid == cloudUid } ?: return null
        if (tapped.isLit) {
            return RainMelodyTapResult(
                nextState = state,
                tappedCloud = tapped,
                matched = false,
                completedAllFour = false,
                pentatonicNoteIndex = tapped.litOrderIndex.coerceIn(0, 4),
                treeHpHeal = 0f,
                speechVi = null,
            )
        }

        val sortedValues = state.clouds.map { it.numericValue }.sorted()
        val expectedIdx = state.nextOrderIndex.coerceIn(0, (sortedValues.size - 1).coerceAtLeast(0))
        val expectedValue = sortedValues.getOrNull(expectedIdx) ?: return null

        if (tapped.numericValue != expectedValue) {
            val shaken = state.clouds.map { c ->
                if (c.uid == cloudUid) c.copy(shakeSec = 0.46f) else c
            }
            return RainMelodyTapResult(
                nextState = state.copy(clouds = shaken),
                tappedCloud = tapped,
                matched = false,
                completedAllFour = false,
                pentatonicNoteIndex = null,
                treeHpHeal = 0f,
                speechVi = "Chạm đám mây số bé hơn trước nhé!",
            )
        }

        val noteIdx = state.nextOrderIndex.coerceIn(0, 3)
        val nextOrder = state.nextOrderIndex + 1
        val completedAll = nextOrder >= state.clouds.size

        if (completedAll) {
            val nextState = state.copy(
                clouds = emptyList(),
                nextOrderIndex = 0,
                rainbowRainRemainingSec = RAINBOW_RAIN_DURATION_SEC,
                cooldownSec = POST_RAIN_COOLDOWN_SEC,
                completionBannerSec = 3.6f,
            )
            return RainMelodyTapResult(
                nextState = nextState,
                tappedCloud = tapped.copy(isLit = true, litOrderIndex = noteIdx),
                matched = true,
                completedAllFour = true,
                pentatonicNoteIndex = 4, // A5 triumphant pentatonic chime
                treeHpHeal = RAINBOW_RAIN_HP_HEAL,
                speechVi = "Tuyệt vời! Mưa cầu vồng mát lành tưới xanh Cây Tri Thức rồi!",
            )
        }

        val updatedClouds = state.clouds.map { c ->
            if (c.uid == cloudUid) {
                c.copy(isLit = true, litOrderIndex = noteIdx, shakeSec = 0f)
            } else {
                c
            }
        }
        return RainMelodyTapResult(
            nextState = state.copy(
                clouds = updatedClouds,
                nextOrderIndex = nextOrder,
            ),
            tappedCloud = tapped.copy(isLit = true, litOrderIndex = noteIdx),
            matched = true,
            completedAllFour = false,
            pentatonicNoteIndex = noteIdx,
            treeHpHeal = 0f,
            speechVi = null,
        )
    }
}

/**
 * A flickering nighttime firefly hiding softly in the canopy or meadow bushes carrying a rare Vietnamese letter.
 */
data class NightFirefly(
    val uid: Long,
    val letterChar: String,
    val anchorX: Float,
    val anchorY: Float,
    val normX: Float,
    val normY: Float,
    val driftPhase: Float = 0f,
    val flickerPhase: Float = 0f,
    val isBursting: Boolean = false,
    val burstTimerSec: Float = 0f,
    val hasDroppedLetter: Boolean = false,
    val pulsePeriodSec: Float = 3.8f,
    val phaseOffset: Float = 0f,
    val depthTier: Int = 0, // 0 = NEAR, 1 = MID, 2 = FAR
    val elapsedSec: Float = 0f,
)

data class NightFlashlightState(
    val fireflies: List<NightFirefly> = emptyList(),
    val spawnCooldownSec: Float = 2.0f,
    val beamActive: Boolean = false,
    val beamNormX: Float = 0.50f,
    val beamNormY: Float = 0.50f,
    val beamFadeAlpha: Float = 0f,
)

data class NightFireflyDropEvent(
    val uid: Long,
    val letterChar: String,
    val normX: Float,
    val normY: Float,
)

data class NightFireflyStepResult(
    val nextState: NightFlashlightState,
    val revealedDrops: List<NightFireflyDropEvent>,
)

/**
 * Pure deterministic engine for "Đèn Pin Đom Đóm Ban Đêm":
 * - Activates during nighttime (`dayNightProgress >= 0.55f`) from Lv 5+, boosted when Cú Đêm (`tame_owl`) is tamed.
 * - Spawns 3..4 flickering fireflies softly hidden around the tree canopy and meadow bushes carrying rare letters
 *   (prioritizing missing letters needed in AnimalTamingMiniPanel).
 * - Touching or dragging a finger shines a warm golden RadialGradient flashlight; touching a firefly flares it
 *   brightly and drops its glowing rare letter (+10 XP + added to letter bag on pickup).
 */
object NightFireflyEngine {
    const val MIN_LEVEL: Int = 5
    const val NIGHT_THRESHOLD: Float = 0.55f
    const val TAMED_OWL_ID: String = "tame_owl"
    const val FIREFLY_LETTER_XP: Int = 10
    const val BASE_BEAM_RADIUS_NORM: Float = 0.135f
    const val OWL_BEAM_RADIUS_NORM: Float = 0.165f
    private const val BURST_DURATION_SEC: Float = 0.58f

    fun isNightFireflyActive(
        dayNightProgress: Float,
        treeLevel: Int,
        isTreeDead: Boolean,
        isRebirthingTree: Boolean,
        isDuelActive: Boolean,
    ): Boolean = dayNightProgress >= NIGHT_THRESHOLD &&
        treeLevel >= MIN_LEVEL &&
        !isTreeDead &&
        !isRebirthingTree &&
        !isDuelActive

    fun beamRadiusNorm(hasTamedOwl: Boolean): Float =
        if (hasTamedOwl) OWL_BEAM_RADIUS_NORM else BASE_BEAM_RADIUS_NORM

    fun targetFireflyCount(
        hasTamedOwl: Boolean,
        isLodMode: Boolean = false,
    ): Int = when {
        isLodMode && hasTamedOwl -> 10
        isLodMode -> 8
        hasTamedOwl -> 4
        else -> 3
    }

    fun spawnIntervalSec(
        hasTamedOwl: Boolean,
        isLodMode: Boolean = false,
    ): Float = when {
        isLodMode && hasTamedOwl -> 2.8f
        isLodMode -> 4.2f
        hasTamedOwl -> 5.5f
        else -> 9.0f
    }

    fun updateFlashlight(
        state: NightFlashlightState,
        active: Boolean,
        normX: Float = state.beamNormX,
        normY: Float = state.beamNormY,
    ): NightFlashlightState = state.copy(
        beamActive = active,
        beamNormX = normX.coerceIn(0.02f, 0.98f),
        beamNormY = normY.coerceIn(0.06f, 0.96f),
        beamFadeAlpha = if (active) 1f else state.beamFadeAlpha,
    )

    fun step(
        state: NightFlashlightState,
        dt: Float,
        dayNightProgress: Float,
        treeLevel: Int,
        treeStage: TreeStage,
        hasTamedOwl: Boolean,
        isTreeDead: Boolean,
        isRebirthingTree: Boolean,
        isDuelActive: Boolean,
        nextUid: () -> Long,
        pickRareLetter: () -> String,
        random: Random = Random.Default,
        isLodMode: Boolean = false,
    ): NightFireflyStepResult {
        val safeDt = dt.coerceIn(0f, 0.08f)
        if (safeDt <= 0f) return NightFireflyStepResult(state, emptyList())

        val active = isNightFireflyActive(dayNightProgress, treeLevel, isTreeDead, isRebirthingTree, isDuelActive)
        if (!active) {
            if (state.fireflies.isEmpty() && !state.beamActive && state.beamFadeAlpha <= 0f) {
                return NightFireflyStepResult(state, emptyList())
            }
            return NightFireflyStepResult(
                nextState = state.copy(
                    fireflies = emptyList(),
                    beamActive = false,
                    beamFadeAlpha = 0f,
                    spawnCooldownSec = if (isLodMode) 0.8f else 2.0f,
                ),
                revealedDrops = emptyList(),
            )
        }

        val nextBeamFade = if (state.beamActive) {
            (state.beamFadeAlpha + safeDt * 6.5f).coerceAtMost(1f)
        } else {
            (state.beamFadeAlpha - safeDt * 3.0f).coerceAtLeast(0f)
        }

        val beamRadius = beamRadiusNorm(hasTamedOwl)
        val drops = mutableListOf<NightFireflyDropEvent>()

        val steppedFireflies = state.fireflies.mapNotNull { ff ->
            val nextElapsed = ff.elapsedSec + safeDt
            if (ff.isBursting) {
                val rem = ff.burstTimerSec - safeDt
                if (rem <= 0f) {
                    null
                } else {
                    ff.copy(
                        burstTimerSec = rem,
                        flickerPhase = ff.flickerPhase + safeDt * 12f,
                        elapsedSec = nextElapsed,
                    )
                }
            } else {
                val nextDrift = ff.driftPhase + safeDt * 1.45f
                val nextFlicker = ff.flickerPhase + safeDt * 3.6f
                val nx = (ff.anchorX + sin(nextDrift) * 0.036f).coerceIn(0.08f, 0.92f)
                val ny = (ff.anchorY + cos(nextDrift * 1.3f) * 0.024f).coerceIn(0.16f, 0.89f)

                val touchedByBeam = state.beamActive &&
                    hypot(nx - state.beamNormX, ny - state.beamNormY) <= beamRadius

                if (touchedByBeam && !ff.hasDroppedLetter) {
                    drops += NightFireflyDropEvent(
                        uid = ff.uid,
                        letterChar = ff.letterChar,
                        normX = nx,
                        normY = ny,
                    )
                    ff.copy(
                        normX = nx,
                        normY = ny,
                        driftPhase = nextDrift,
                        flickerPhase = nextFlicker,
                        elapsedSec = nextElapsed,
                        isBursting = true,
                        burstTimerSec = BURST_DURATION_SEC,
                        hasDroppedLetter = true,
                    )
                } else {
                    ff.copy(
                        normX = nx,
                        normY = ny,
                        driftPhase = nextDrift,
                        flickerPhase = nextFlicker,
                        elapsedSec = nextElapsed,
                    )
                }
            }
        }.toMutableList()

        val targetCount = targetFireflyCount(hasTamedOwl, isLodMode)
        val intervalSec = spawnIntervalSec(hasTamedOwl, isLodMode)
        var nextCooldown = (state.spawnCooldownSec - safeDt).coerceAtLeast(0f)
        val aliveHiddenCount = steppedFireflies.count { !it.isBursting }
        if (isLodMode && aliveHiddenCount < targetCount && nextCooldown > 1.0f && aliveHiddenCount == 0) {
            nextCooldown = 0.8f
        }
        val shouldSpawnBatch = (aliveHiddenCount == 0 && nextCooldown <= 0f) ||
            (isLodMode && aliveHiddenCount < targetCount && nextCooldown <= 0f)

        if (shouldSpawnBatch) {
            val needed = (targetCount - aliveHiddenCount).coerceAtLeast(0)
            if (needed > 0) {
                val canopyY = TreeGeometryHelper.canopyCenterYNorm(treeStage, treeLevel)
                val canopyRx = TreeGeometryHelper.canopyRadiusXNorm(treeStage).coerceIn(0.14f, 0.34f)
                val canopyRy = TreeGeometryHelper.canopyRadiusYNorm(treeStage).coerceIn(0.09f, 0.20f)
                val spots = buildFireflySpots(canopyY, canopyRx, canopyRy, needed, random)
                spots.forEachIndexed { idx, (ax, ay) ->
                    val periodSec = 2.8f + random.nextFloat() * 2.2f
                    val phase = random.nextFloat() * (2f * PI.toFloat())
                    val tier = (aliveHiddenCount + idx) % 3
                    steppedFireflies += NightFirefly(
                        uid = nextUid(),
                        letterChar = pickRareLetter(),
                        anchorX = ax,
                        anchorY = ay,
                        normX = ax,
                        normY = ay,
                        driftPhase = (aliveHiddenCount + idx) * 1.7f + random.nextFloat(),
                        flickerPhase = phase,
                        pulsePeriodSec = periodSec,
                        phaseOffset = phase,
                        depthTier = tier,
                        elapsedSec = 0f,
                    )
                }
            }
            nextCooldown = intervalSec
        } else if (!isLodMode && aliveHiddenCount > 0) {
            nextCooldown = intervalSec
        } else if (isLodMode && aliveHiddenCount >= targetCount) {
            nextCooldown = intervalSec
        }

        return NightFireflyStepResult(
            nextState = state.copy(
                fireflies = steppedFireflies,
                spawnCooldownSec = nextCooldown,
                beamFadeAlpha = nextBeamFade,
            ),
            revealedDrops = drops,
        )
    }

    private fun buildFireflySpots(
        canopyY: Float,
        canopyRx: Float,
        canopyRy: Float,
        count: Int,
        random: Random,
    ): List<Pair<Float, Float>> {
        // Mix softly hidden spots around tree canopy, trunk sides, and left/right meadow bushes
        val cx = TreeGeometryHelper.TREE_CENTER_X
        val candidates = listOf(
            (cx - canopyRx * 0.82f).coerceIn(0.12f, 0.44f) to (canopyY - canopyRy * 0.25f).coerceIn(0.20f, 0.56f),
            (cx + canopyRx * 0.82f).coerceIn(0.56f, 0.88f) to (canopyY + canopyRy * 0.15f).coerceIn(0.22f, 0.58f),
            (0.11f + random.nextFloat() * 0.16f) to (0.70f + random.nextFloat() * 0.14f),
            (0.73f + random.nextFloat() * 0.16f) to (0.70f + random.nextFloat() * 0.14f),
            (cx - canopyRx * 0.42f).coerceIn(0.20f, 0.48f) to (canopyY - canopyRy * 0.65f).coerceIn(0.18f, 0.48f),
            (cx + canopyRx * 0.45f).coerceIn(0.52f, 0.80f) to (canopyY - canopyRy * 0.55f).coerceIn(0.18f, 0.50f),
            (0.26f + random.nextFloat() * 0.12f) to (0.56f + random.nextFloat() * 0.16f),
            (0.62f + random.nextFloat() * 0.12f) to (0.56f + random.nextFloat() * 0.16f),
            (0.16f + random.nextFloat() * 0.14f) to (0.34f + random.nextFloat() * 0.18f),
            (0.70f + random.nextFloat() * 0.14f) to (0.34f + random.nextFloat() * 0.18f),
            (0.36f + random.nextFloat() * 0.08f) to (0.76f + random.nextFloat() * 0.10f),
            (0.56f + random.nextFloat() * 0.08f) to (0.76f + random.nextFloat() * 0.10f),
        )
        return candidates.shuffled(random).take(count)
    }
}
