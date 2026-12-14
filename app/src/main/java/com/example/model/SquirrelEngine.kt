package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

enum class SquirrelBehavior {
    ENTERING,
    /** Playfully hopping around the meadow in rapid low multi-hop bursts until stealTimerSec elapses. */
    ROAMING,
    /** Hopping step-by-step directly to a meadow number to steal it. */
    SEEKING_NUMBER,
    /** Carrying the stolen number while hopping rapidly off-screen. */
    CARRYING_NUMBER_TO_EXIT,
    /** Angry minigame mode (>3 consecutive taps): racing player for the smallest number & scrambling meadow numbers. */
    ANGRY_HUNTING,
    /** Hopping rapidly off-screen without a number. */
    LEAVING,
}

data class ActiveSquirrel(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val depthLane: DepthLane = DepthLane.FOREGROUND,
    val hopStartLane: DepthLane = DepthLane.FOREGROUND,
    val hopStartX: Float = normX,
    val hopTargetX: Float = normX,
    val hopProgress: Float = 0f,
    val hopDurationSec: Float = SquirrelEngine.ROAM_HOP_DURATION_SEC,
    val hopPeakHeight: Float = SquirrelEngine.squirrelHopPeakFor(DepthLane.FOREGROUND),
    val isHopping: Boolean = false,
    val hopCooldownSec: Float = 0f,
    val remainingBurstHops: Int = SquirrelEngine.ROAM_BURST_MIN_HOPS,
    val stealTimerSec: Float = SquirrelEngine.WILD_STEAL_MIN_SEC,
    val behavior: SquirrelBehavior = SquirrelBehavior.ENTERING,
    val facingRight: Boolean = true,
    val isAngry: Boolean = false,
    val tapCount: Int = 0,
    val tapResetCooldownSec: Float = 0f,
    val targetTokenUid: Long? = null,
    val carryingNumberValue: Int? = null,
    val carryingColorIndex: Int = 0,
    val leaveTowardRight: Boolean = false,
    val speed: Float = SquirrelEngine.WILD_SPEED,
    val runBouncePhase: Float = 0f,
    val reenterCooldownSec: Float = 0f,
    /** Token UIDs already touched and eliminated as non-smallest during the current angry duel search. */
    val inspectedTokenUids: Set<Long> = emptySet(),
    /** Brief sniff/check beat after touching a non-smallest number before hopping to the next candidate. */
    val probePauseSec: Float = 0f,
    /** True while the player is dragging the true smallest number so the angry squirrel roams aimlessly. */
    val isConfusedRoaming: Boolean = false,
    /** Micro depth offset inside the current DepthLane (-0.012f..+0.012f) for smooth passing & Y-sorting. */
    val subDepthOffsetY: Float = 0f,
    /** Deep-forest perspective exit progress (`0f` = normal on-meadow, `0f..1f` = retreating into background forest horizon). */
    val forestExitProgress: Float = 0f,
    /** World-space Y captured when the wild squirrel began retreating into the forest horizon. */
    val forestExitStartY: Float = normY,
)

data class SquirrelDuelState(
    val isActive: Boolean = false,
    val totalRounds: Int = SquirrelEngine.DUEL_TOTAL_ROUNDS,
    val playerScore: Int = 0,
    val squirrelScore: Int = 0,
    val scrambleCooldownSec: Float = 0f,
) {
    val roundsCompleted: Int get() = playerScore + squirrelScore
    val isFinished: Boolean get() = isActive && roundsCompleted >= totalRounds
    val playerWon: Boolean get() = playerScore >= SquirrelEngine.DUEL_WIN_MIN_SCORE
}

enum class TamedSquirrelPhase {
    /** Nestled in the upper tree canopy showing ONLY its head peeking out to look for numbers. */
    PEEKING_IN_CANOPY,
    /** Scurrying/bounding head-first DOWN along the tree trunk bark to reach the meadow ground. */
    CLIMBING_DOWN_TRUNK,
    /** Hopping step-by-step across the meadow (low consecutive squirrel hops) toward the smallest number. */
    HOPPING_TO_NUMBER,
    /** Hopping step-by-step back across the meadow to the base of the tree trunk. */
    HOPPING_BACK_TO_TRUNK,
    /** Bounding/climbing head-first UP along the tree trunk bark into the canopy to deliver the number. */
    CLIMBING_UP_TRUNK,
}

data class TamedSquirrelHelperState(
    val phase: TamedSquirrelPhase = TamedSquirrelPhase.PEEKING_IN_CANOPY,
    val normX: Float = 0.56f,
    val normY: Float = 0.42f,
    val depthLane: DepthLane = DepthLane.TREE_LEVEL,
    val hopStartLane: DepthLane = DepthLane.TREE_LEVEL,
    val hopStartX: Float = 0.56f,
    val hopTargetX: Float = 0.56f,
    val hopStartY: Float = TreeGeometryHelper.TREE_GROUND_Y,
    val hopTargetY: Float = TreeGeometryHelper.TREE_GROUND_Y,
    val hopProgress: Float = 0f,
    val hopDurationSec: Float = SquirrelEngine.TAMED_HOP_DURATION_SEC,
    val hopPeakHeight: Float = SquirrelEngine.squirrelHopPeakFor(DepthLane.TREE_LEVEL),
    val isHopping: Boolean = false,
    val hopCooldownSec: Float = 0f,
    val climbProgress: Float = 0f,
    val trunkRightSide: Boolean = true,
    val bodyTiltDeg: Float = 0f,
    val facingRight: Boolean = true,
    val targetTokenUid: Long? = null,
    val carryingNumberValue: Int? = null,
    val carryingColorIndex: Int = 0,
    val cooldownSec: Float = SquirrelEngine.TAMED_CANOPY_WAIT_SEC,
    val runPhase: Float = 0f,
    val peekPulse: Float = 0f,
    val subDepthOffsetY: Float = 0f,
)

data class SquirrelTapResult(
    val squirrel: ActiveSquirrel,
    val triggeredAngryDuel: Boolean,
    val droppedCarriedNumber: Pair<Int, Int>? = null,
)

data class WildSquirrelStepResult(
    val squirrel: ActiveSquirrel?,
    val duel: SquirrelDuelState,
    val tokens: List<DroppedToken>,
    val spawnCooldownSec: Float,
    val stoleNumberValue: Int? = null,
    val probedWrongNumberValue: Int? = null,
    val scrambledNumbers: Boolean = false,
    val duelFinishedThisStep: Boolean = false,
    val needsDuelNumberReplenish: Boolean = false,
)

data class TamedSquirrelStepResult(
    val state: TamedSquirrelHelperState,
    val tokens: List<DroppedToken>,
    val pickedNumberValue: Int? = null,
    val deliveredNumberValue: Int? = null,
)

object SquirrelEngine {
    const val WILD_UNLOCK_LEVEL = 7
    /** Strictly more than 3 consecutive taps (i.e. 4th tap within [TAP_RESET_WINDOW_SEC]) triggers Angry Minigame. */
    const val ANGRY_TAP_THRESHOLD = 4
    const val TAP_RESET_WINDOW_SEC = 4.0f

    const val DUEL_TOTAL_ROUNDS = 5
    const val DUEL_WIN_MIN_SCORE = 3
    const val DUEL_TARGET_MEADOW_NUMBERS = 5
    const val DUEL_MIN_MEADOW_NUMBERS = DUEL_TARGET_MEADOW_NUMBERS
    const val PROBE_REJECT_PAUSE_SEC = 0.16f

    const val WILD_SPAWN_MIN_COOLDOWN_SEC = 18f
    const val WILD_SPAWN_MAX_COOLDOWN_SEC = 28f

    /** Wild squirrel hops playfully around the meadow for 30s..120s (2 minutes) before stealing 1 number & running away. */
    const val WILD_STEAL_MIN_SEC = 30f
    const val WILD_STEAL_MAX_SEC = 120f

    /** Squirrel hop peak is 58% of its own landscape step distance to match crisp 0.15..0.21s 4-frame hops. */
    const val SQUIRREL_HOP_HEIGHT_RATIO = 0.58f

    /** Multi-hop burst parameters: 2..4 rapid consecutive hops in a row, brief curious pause between bursts. */
    const val ROAM_BURST_MIN_HOPS = 2
    const val ROAM_BURST_MAX_HOPS = 4
    const val INTER_HOP_GAP_SEC = 0.045f
    const val FAST_INTER_HOP_GAP_SEC = 0.022f
    const val ROAM_PAUSE_MIN_SEC = 0.65f
    const val ROAM_PAUSE_MAX_SEC = 1.45f

    const val ROAM_HOP_DURATION_SEC = 0.21f
    const val SEEK_HOP_DURATION_SEC = 0.17f
    const val EXIT_HOP_DURATION_SEC = 0.14f
    const val ANGRY_HOP_DURATION_SEC = 0.145f
    const val ANGRY_HOP_STRIDE_MULTIPLIER = 1.45f
    const val TAMED_HOP_DURATION_SEC = 0.18f

    const val TAMED_CANOPY_WAIT_SEC = 3.6f
    const val TAMED_SEEK_LV1_COOLDOWN_SEC = 60f
    const val TAMED_SEEK_LV15_COOLDOWN_SEC = 30f
    const val TAMED_SEEK_JITTER_SEC = 2f
    const val TRUNK_CLIMB_DURATION_SEC = 1.15f

    /**
     * Base waiting period before the Tamed Squirrel climbs down to collect a meadow number:
     * - Lv 16: keeps the fast `TAMED_CANOPY_WAIT_SEC` (3.6s) cadence.
     * - Lv 1..15: linearly decreases from 60s (Lv 1) down to 30s (Lv 15).
     */
    fun baseTamedSeekCooldownSec(treeLevel: Int): Float =
        if (treeLevel >= TreeGeometryHelper.MAX_TREE_LEVEL) {
            TAMED_CANOPY_WAIT_SEC
        } else {
            val clamped = treeLevel.coerceIn(1, 15)
            TAMED_SEEK_LV1_COOLDOWN_SEC -
                ((clamped - 1) / 14f) * (TAMED_SEEK_LV1_COOLDOWN_SEC - TAMED_SEEK_LV15_COOLDOWN_SEC)
        }

    fun rollTamedSeekCooldownSec(
        treeLevel: Int,
        withJitter: Boolean = true,
        random: Random = Random.Default,
    ): Float {
        val base = baseTamedSeekCooldownSec(treeLevel)
        if (!withJitter || treeLevel >= TreeGeometryHelper.MAX_TREE_LEVEL) return base
        val jitter = (random.nextFloat() * 2f - 1f) * TAMED_SEEK_JITTER_SEC
        return (base + jitter).coerceAtLeast(TAMED_CANOPY_WAIT_SEC)
    }

    /**
     * Clamps any remaining wait timer when the tree levels up (especially reaching Lv 16)
     * so the tamed squirrel never stays stuck on an older, slower level's countdown.
     */
    fun clampTamedCooldownForLevel(
        tamed: TamedSquirrelHelperState?,
        treeLevel: Int,
    ): TamedSquirrelHelperState? {
        if (tamed == null) return null
        val maxAllowed = baseTamedSeekCooldownSec(treeLevel)
        return if (tamed.cooldownSec > maxAllowed) {
            tamed.copy(cooldownSec = maxAllowed)
        } else {
            tamed
        }
    }

    const val WILD_SPEED = 0.24f
    const val ANGRY_HUNT_SPEED = 0.34f
    const val ANGRY_EXIT_SPEED = 0.58f
    const val TAMED_RUN_SPEED = 0.44f
    const val DUEL_SCRAMBLE_INTERVAL_SEC = 18.0f

    const val FOREST_EXIT_DURATION_SEC = 1.75f
    const val FOREST_HORIZON_TARGET_Y = 0.525f
    const val FOREST_EXIT_MIN_SCALE = 0.26f
    const val FOREST_EXIT_FADE_START_PROGRESS = 0.65f

    fun forestExitScale(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return 1f - (1f - FOREST_EXIT_MIN_SCALE) * p
    }

    fun forestExitAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return if (p <= FOREST_EXIT_FADE_START_PROGRESS) {
            1f
        } else {
            (1f - (p - FOREST_EXIT_FADE_START_PROGRESS) / (1f - FOREST_EXIT_FADE_START_PROGRESS))
                .coerceIn(0f, 1f)
        }
    }

    fun minSquirrelX(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.20f
        DepthLane.TREE_LEVEL -> 0.14f
        DepthLane.BACK, DepthLane.FAR_BACK -> 0.10f
    }

    fun maxSquirrelX(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.85f
        DepthLane.TREE_LEVEL -> 0.86f
        DepthLane.BACK, DepthLane.FAR_BACK -> 0.90f
    }

    private fun pickupReachX(
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float = 0.095f / aspectRatio.coerceIn(1.2f, 2.5f)

    fun isWildSquirrelUnlockedForLevel(treeLevel: Int): Boolean = treeLevel >= WILD_UNLOCK_LEVEL

    fun didPlayerWinDuel(playerScore: Int, squirrelScore: Int): Boolean =
        (playerScore + squirrelScore) >= DUEL_TOTAL_ROUNDS && playerScore >= DUEL_WIN_MIN_SCORE

    /**
     * Generates a new number strictly larger than every number currently on the meadow so
     * replenishing during the Squirrel Minigame never undermines the current smallest number.
     */
    fun nextLargestDuelNumber(
        tokens: List<DroppedToken>,
        random: Random = Random.Default,
    ): Int {
        val currentMax = tokens.filter { it.isNumber }.maxOfOrNull { it.numberValue } ?: 0
        return currentMax + random.nextInt(1, 3)
    }

    /**
     * Picks a distinct replenishment number strictly inside [allowedRange] (e.g. `1..10` in Gentle Mode)
     * so the Squirrel Minigame never spawns out-of-range numbers (> 10).
     *
     * Strategy:
     * 1. Prefer unused values inside [allowedRange] strictly greater than the current meadow minimum
     *    so the ongoing smallest number is preserved when possible.
     * 2. If all higher values up to `allowedRange.last` are already on the meadow (e.g. `{7, 8, 9, 10}`),
     *    gracefully recycle an unused lower value inside [allowedRange] (avoiding [recentlyRemovedValue]
     *    when alternatives exist) instead of overflowing past `allowedRange.last`.
     */
    fun nextDuelReplenishmentNumber(
        tokens: List<DroppedToken>,
        allowedRange: IntRange,
        recentlyRemovedValue: Int? = null,
        random: Random = Random.Default,
    ): Int? {
        if (allowedRange.isEmpty()) return null
        val existingValues = tokens.filter { it.isNumber }.map { it.numberValue }.toSet()
        val currentMin = existingValues.minOrNull()

        val higherUnused = if (currentMin != null) {
            allowedRange.filter { it > currentMin && it !in existingValues }
        } else {
            allowedRange.filter { it !in existingValues }
        }
        val higherNonRecent = if (recentlyRemovedValue != null) {
            higherUnused.filter { it != recentlyRemovedValue }
        } else {
            higherUnused
        }
        if (higherNonRecent.isNotEmpty()) {
            return higherNonRecent[random.nextInt(higherNonRecent.size)]
        }
        if (higherUnused.isNotEmpty()) {
            return higherUnused[random.nextInt(higherUnused.size)]
        }

        val anyUnused = allowedRange.filter { it !in existingValues }
        val anyNonRecent = if (recentlyRemovedValue != null) {
            anyUnused.filter { it != recentlyRemovedValue }
        } else {
            anyUnused
        }
        return when {
            anyNonRecent.isNotEmpty() -> anyNonRecent[random.nextInt(anyNonRecent.size)]
            anyUnused.isNotEmpty() -> anyUnused[random.nextInt(anyUnused.size)]
            else -> null
        }
    }

    /**
     * Keeps all non-number tokens intact and trims excess meadow numbers down to [maxNumbers]
     * (default 5) at duel start so the board stays focused around ~5 numbers.
     */
    fun trimMeadowNumbersForDuelStart(
        tokens: List<DroppedToken>,
        maxNumbers: Int = DUEL_TARGET_MEADOW_NUMBERS,
    ): List<DroppedToken> {
        val nonNumbers = tokens.filterNot { it.isNumber }
        val keptNumbers = tokens
            .filter { it.isNumber }
            .distinctBy { it.numberValue }
            .sortedBy { it.numberValue }
            .take(maxNumbers)
        return nonNumbers + keptNumbers
    }

    /** Isotropic squirrel horizontal hop distance expressed in screen-height units. */
    fun squirrelStepHeightUnits(lane: DepthLane): Float = when (lane) {
        DepthLane.FOREGROUND -> 0.105f
        DepthLane.TREE_LEVEL -> 0.085f
        DepthLane.BACK -> 0.070f
        DepthLane.FAR_BACK -> 0.055f
    }

    /** Isotropic horizontal hop step in normalized screen-width units (identical dp across 16:9 & 20:9). */
    fun squirrelStepForLane(
        lane: DepthLane,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float = squirrelStepHeightUnits(lane) / aspectRatio.coerceIn(1.2f, 2.5f)

    /** Parabolic hop peak height in screen-height units: crisp bounding arc strictly below small frog. */
    fun squirrelHopPeakFor(lane: DepthLane): Float =
        SQUIRREL_HOP_HEIGHT_RATIO * squirrelStepHeightUnits(lane)

    /** Smoothly interpolated depth visual scale for a hopping wild/angry squirrel. */
    fun visualScale(squirrel: ActiveSquirrel): Float {
        val startScale = squirrel.hopStartLane.scaleFactor
        val endScale = squirrel.depthLane.scaleFactor
        val t = if (squirrel.isHopping) squirrel.hopProgress.coerceIn(0f, 1f) else 1f
        return startScale + (endScale - startScale) * t
    }

    /** Smoothly interpolated depth visual scale for the tamed squirrel across trunk climb & meadow hops. */
    fun visualScale(tamed: TamedSquirrelHelperState): Float {
        if (tamed.phase == TamedSquirrelPhase.PEEKING_IN_CANOPY ||
            tamed.phase == TamedSquirrelPhase.CLIMBING_DOWN_TRUNK ||
            tamed.phase == TamedSquirrelPhase.CLIMBING_UP_TRUNK
        ) {
            return DepthLane.TREE_LEVEL.scaleFactor
        }
        val startScale = tamed.hopStartLane.scaleFactor
        val endScale = tamed.depthLane.scaleFactor
        val t = if (tamed.isHopping) tamed.hopProgress.coerceIn(0f, 1f) else 1f
        return startScale + (endScale - startScale) * t
    }

    fun createTamedSquirrelAtCanopy(
        treeStage: TreeStage,
        treeLevel: Int,
        initialCooldownSec: Float? = null,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): TamedSquirrelHelperState {
        val (cx, cy) = TreeGeometryHelper.squirrelCanopyAnchor(
            stage = treeStage,
            level = treeLevel,
            viewportWidthOverHeight = aspectRatio,
        )
        val resolvedInitialCooldown = initialCooldownSec ?: if (treeLevel >= TreeGeometryHelper.MAX_TREE_LEVEL) {
            TAMED_CANOPY_WAIT_SEC * 0.7f
        } else {
            rollTamedSeekCooldownSec(treeLevel = treeLevel, withJitter = true)
        }
        return TamedSquirrelHelperState(
            phase = TamedSquirrelPhase.PEEKING_IN_CANOPY,
            normX = cx,
            normY = cy,
            depthLane = DepthLane.TREE_LEVEL,
            hopStartLane = DepthLane.TREE_LEVEL,
            hopStartX = cx,
            hopTargetX = cx,
            facingRight = false,
            trunkRightSide = true,
            bodyTiltDeg = 0f,
            cooldownSec = resolvedInitialCooldown,
        )
    }

    fun spawnWildSquirrel(
        uid: Long,
        fromLeft: Boolean,
        lane: DepthLane = DepthLane.FOREGROUND,
        stealTimerSec: Float? = null,
        activeWorldScale: Float = 1f,
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveSquirrel {
        val boundsX = TreeGeometryHelper.visibleWorldBoundsX(activeWorldScale)
        val startX = if (activeWorldScale < 0.99f) {
            if (fromLeft) minOf(-0.06f, boundsX.minX - 0.12f) else maxOf(1.06f, boundsX.maxX + 0.12f)
        } else {
            if (fromLeft) -0.06f else 1.06f
        }
        val firstStep = squirrelStepForLane(lane, aspectRatio)
        val enterLeftCap = maxOf(minSquirrelX(lane) + 0.04f, 0.24f)
        val enterRightCap = minOf(maxSquirrelX(lane) - 0.04f, 0.76f)
        val firstTargetX = if (fromLeft) {
            (startX + firstStep).coerceAtMost(enterLeftCap)
        } else {
            (startX - firstStep).coerceAtLeast(enterRightCap)
        }
        val resolvedStealTimer = stealTimerSec
            ?: (WILD_STEAL_MIN_SEC + random.nextFloat() * (WILD_STEAL_MAX_SEC - WILD_STEAL_MIN_SEC))
        val initialBurst = random.nextInt(ROAM_BURST_MIN_HOPS, ROAM_BURST_MAX_HOPS + 1)
        return ActiveSquirrel(
            uid = uid,
            normX = startX,
            normY = lane.groundY,
            depthLane = lane,
            hopStartLane = lane,
            hopStartX = startX,
            hopTargetX = firstTargetX,
            hopProgress = 0f,
            hopDurationSec = ROAM_HOP_DURATION_SEC,
            hopPeakHeight = squirrelHopPeakFor(lane),
            isHopping = true,
            hopCooldownSec = 0f,
            remainingBurstHops = initialBurst,
            stealTimerSec = resolvedStealTimer,
            behavior = SquirrelBehavior.ENTERING,
            facingRight = fromLeft,
            isAngry = false,
            leaveTowardRight = !fromLeft,
            speed = WILD_SPEED,
        )
    }

    fun onTapWildSquirrel(squirrel: ActiveSquirrel): SquirrelTapResult {
        if (squirrel.isAngry) {
            return SquirrelTapResult(squirrel = squirrel, triggeredAngryDuel = false)
        }
        val nextTaps = squirrel.tapCount + 1
        val triggerAngry = nextTaps >= ANGRY_TAP_THRESHOLD
        val droppedCarried = if (triggerAngry && squirrel.carryingNumberValue != null) {
            squirrel.carryingNumberValue to squirrel.carryingColorIndex
        } else {
            null
        }
        val clampedX = squirrel.normX.safeCoerceIn(
            minSquirrelX(squirrel.depthLane),
            maxSquirrelX(squirrel.depthLane),
        )
        val updated = if (triggerAngry) {
            squirrel.copy(
                tapCount = nextTaps,
                tapResetCooldownSec = TAP_RESET_WINDOW_SEC,
                isAngry = true,
                behavior = SquirrelBehavior.ANGRY_HUNTING,
                carryingNumberValue = null,
                targetTokenUid = null,
                speed = ANGRY_HUNT_SPEED,
                reenterCooldownSec = 0f,
                normX = clampedX,
                normY = squirrel.depthLane.groundY,
                hopStartLane = squirrel.depthLane,
                hopStartX = clampedX,
                hopTargetX = clampedX,
                hopProgress = 0f,
                isHopping = false,
                hopCooldownSec = 0f,
                inspectedTokenUids = emptySet(),
                probePauseSec = 0.20f,
                isConfusedRoaming = false,
            )
        } else {
            squirrel.copy(
                tapCount = nextTaps,
                tapResetCooldownSec = TAP_RESET_WINDOW_SEC,
                runBouncePhase = squirrel.runBouncePhase + 1.4f,
            )
        }
        return SquirrelTapResult(
            squirrel = updated,
            triggeredAngryDuel = triggerAngry,
            droppedCarriedNumber = droppedCarried,
        )
    }

    /**
     * Scrambles settled non-dragged number tokens on the meadow so spotting the smallest number
     * becomes trickier whenever the angry squirrel dashes across the grass.
     */
    fun scrambleMeadowNumbers(
        tokens: List<DroppedToken>,
        stage: TreeStage,
        cameraZoom: Float = TreeGeometryHelper.cameraZoomForStage(stage),
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        isGentleMode: Boolean = false,
    ): Pair<List<DroppedToken>, Boolean> {
        val numberIndices = tokens.indices.filter { idx ->
            val t = tokens[idx]
            t.isNumber && !t.isBusyInMotion
        }
        if (numberIndices.size < 2) return tokens to false

        val lanes = if (isGentleMode) {
            MeadowLanePlacer.GENTLE_NUMBER_LANES
        } else {
            listOf(DepthLane.FOREGROUND, DepthLane.TREE_LEVEL, DepthLane.BACK, DepthLane.FAR_BACK)
        }
        val tokenScale = if (isGentleMode) MeadowLanePlacer.GENTLE_NUMBER_SCALE else 1.0f
        val count = numberIndices.size
        val slotXs = (0 until count).map { i ->
            val frac = (i + 0.5f) / count.toFloat()
            val baseX = 0.14f + frac * 0.72f
            val jitter = (random.nextFloat() - 0.5f) * 0.055f
            (baseX + jitter).coerceIn(0.12f, 0.88f)
        }.shuffled(random)

        val mutable = tokens.toMutableList()
        val usedByLane = DepthLane.entries.associateWith { mutableListOf<Float>() }
        numberIndices.forEachIndexed { orderIdx, tokenIdx ->
            val token = mutable[tokenIdx]
            val targetLane = lanes[(orderIdx + random.nextInt(lanes.size)) % lanes.size]
            val rawX = slotXs[orderIdx]
            val safeX = MeadowLanePlacer.resolveSafeX(
                rawX = rawX,
                lane = targetLane,
                stage = stage,
                existingXInSameLane = usedByLane[targetLane].orEmpty(),
                obstacles = emptyList(),
                cameraZoom = cameraZoom,
                aspectRatio = aspectRatio,
                tokenScale = tokenScale,
            )
            usedByLane[targetLane]?.add(safeX)
            val vxKick = ((safeX - token.normX) * 1.15f).coerceIn(-0.42f, 0.42f)
            val laneMinX = MeadowLanePlacer.minXForLane(targetLane)
            val laneMaxX = MeadowLanePlacer.maxXForLane(targetLane)
            mutable[tokenIdx] = token.copy(
                normX = (token.normX * 0.25f + safeX * 0.75f).safeCoerceIn(laneMinX, laneMaxX),
                normY = (targetLane.groundY - 0.025f - random.nextFloat() * 0.03f).safeCoerceIn(0.50f, targetLane.groundY),
                vx = vxKick,
                vy = -(0.16f + random.nextFloat() * 0.10f),
                depthLane = targetLane,
                bounceCount = 1,
                isSettled = false,
                tiltZDeg = MeadowLanePlacer.randomTiltZ(random),
            )
        }
        return mutable to true
    }

    fun stepWildSquirrel(
        current: ActiveSquirrel?,
        duel: SquirrelDuelState,
        tokens: List<DroppedToken>,
        treeLevel: Int,
        treeStage: TreeStage,
        cameraZoom: Float,
        isTreeDead: Boolean,
        isRebirthingTree: Boolean,
        isFrogDuelActive: Boolean,
        spawnCooldownSec: Float,
        dt: Float,
        nextUid: () -> Long,
        duelMinMeadowNumbers: Int = DUEL_MIN_MEADOW_NUMBERS,
        angrySearchSpeedMultiplier: Float = 1.0f,
        random: Random = Random.Default,
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        activeWorldScale: Float = 1f,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        isGentleMode: Boolean = false,
    ): WildSquirrelStepResult {
        val boundsX = TreeGeometryHelper.visibleWorldBoundsX(activeWorldScale)
        val hopSpeedScale = if (isGentleMode) 0.75f else 1.0f
        val hopDurationScale = 1.0f / hopSpeedScale
        val gentleHopMaxDuration = if (isGentleMode) 0.42f else 0.24f
        val searchSpeedMult = angrySearchSpeedMultiplier.safeCoerceIn(if (isGentleMode) 0.50f else 0.85f, 2.5f)
        val angryHopDuration = if (isGentleMode) {
            (0.23f / searchSpeedMult).coerceIn(0.24f, 0.36f)
        } else {
            (ANGRY_HOP_DURATION_SEC / searchSpeedMult).coerceIn(0.085f, 0.18f)
        }
        val angryMaxHopDuration = if (isGentleMode) 0.38f else 0.20f
        val angryStrideMultiplier = if (isGentleMode) 0.92f else ANGRY_HOP_STRIDE_MULTIPLIER
        val angryProbePause = if (isGentleMode) {
            0.72f
        } else {
            (PROBE_REJECT_PAUSE_SEC / searchSpeedMult).coerceIn(0.07f, 0.20f)
        }
        val angryInterHopGap = if (isGentleMode) {
            0.12f
        } else {
            (FAST_INTER_HOP_GAP_SEC / searchSpeedMult).coerceIn(0.010f, 0.030f)
        }
        val angryScrambleInterval = if (isGentleMode) {
            24.0f
        } else {
            (DUEL_SCRAMBLE_INTERVAL_SEC / searchSpeedMult).coerceIn(10.0f, 20.0f)
        }
        val reachX = pickupReachX(aspectRatio)
        val angryReachX = reachX * 1.18f
        val nextTokens = tokens.toMutableList()

        // 1. No squirrel active yet: spawn freely at Level 7+ to hop playfully around the meadow
        //    (does NOT wait for numbers to exist first!).
        if (current == null) {
            if (duel.isActive) {
                val respawned = spawnWildSquirrel(
                    uid = nextUid(),
                    fromLeft = random.nextBoolean(),
                    activeWorldScale = activeWorldScale,
                    random = random,
                    aspectRatio = aspectRatio,
                ).copy(
                    isAngry = true,
                    behavior = SquirrelBehavior.ANGRY_HUNTING,
                    speed = ANGRY_HUNT_SPEED,
                    isHopping = false,
                    hopCooldownSec = 0f,
                )
                return WildSquirrelStepResult(
                    squirrel = respawned,
                    duel = duel,
                    tokens = nextTokens,
                    spawnCooldownSec = spawnCooldownSec,
                )
            }
            if (!isWildSquirrelUnlockedForLevel(treeLevel) || isTreeDead || isRebirthingTree || isFrogDuelActive) {
                return WildSquirrelStepResult(
                    squirrel = null,
                    duel = duel,
                    tokens = nextTokens,
                    spawnCooldownSec = spawnCooldownSec,
                )
            }
            val nextCd = spawnCooldownSec - dt
            if (nextCd <= 0f) {
                val fromLeft = random.nextBoolean()
                val spawnLane = if (random.nextFloat() < 0.65f) DepthLane.FOREGROUND else DepthLane.TREE_LEVEL
                val spawned = spawnWildSquirrel(
                    uid = nextUid(),
                    fromLeft = fromLeft,
                    lane = spawnLane,
                    activeWorldScale = activeWorldScale,
                    random = random,
                    aspectRatio = aspectRatio,
                )
                val resetCd = WILD_SPAWN_MIN_COOLDOWN_SEC +
                    random.nextFloat() * (WILD_SPAWN_MAX_COOLDOWN_SEC - WILD_SPAWN_MIN_COOLDOWN_SEC)
                return WildSquirrelStepResult(
                    squirrel = spawned,
                    duel = duel,
                    tokens = nextTokens,
                    spawnCooldownSec = resetCd,
                )
            }
            return WildSquirrelStepResult(
                squirrel = null,
                duel = duel,
                tokens = nextTokens,
                spawnCooldownSec = nextCd,
            )
        }

        // Decay consecutive tap window if not angry
        val nextTapCd = if (current.isAngry) 0f else (current.tapResetCooldownSec - dt).coerceAtLeast(0f)
        val nextTapCount = if (current.isAngry || nextTapCd > 0f) current.tapCount else 0
        var sq = current.copy(
            tapCount = nextTapCount,
            tapResetCooldownSec = nextTapCd,
            runBouncePhase = current.runBouncePhase + dt * (when {
                current.isAngry && isGentleMode -> 9.5f
                current.isAngry -> 15f
                else -> 10f
            }),
        )

        // If tree dies/rebirths or frog duel starts while calm wild squirrel is around, hop off-screen
        if ((isTreeDead || isRebirthingTree || (isFrogDuelActive && !duel.isActive)) &&
            sq.behavior != SquirrelBehavior.LEAVING &&
            sq.behavior != SquirrelBehavior.CARRYING_NUMBER_TO_EXIT
        ) {
            val exitRight = sq.normX >= 0.50f
            sq = sq.copy(
                isAngry = false,
                behavior = SquirrelBehavior.LEAVING,
                leaveTowardRight = exitRight,
                facingRight = exitRight,
                targetTokenUid = null,
                isHopping = false,
                hopCooldownSec = 0f,
                hopStartLane = sq.depthLane,
            )
        }

        var nextDuel = duel
        var stoleNumber: Int? = null
        var probedWrongNumber: Int? = null
        var scrambled = false
        var duelFinished = false
        var needsReplenish = false

        when (sq.behavior) {
            SquirrelBehavior.ENTERING -> {
                if (sq.isHopping) {
                    sq = advanceWildHop(sq, dt, postHopCooldown = INTER_HOP_GAP_SEC)
                } else {
                    val enterMin = minSquirrelX(sq.depthLane)
                    val enterMax = maxSquirrelX(sq.depthLane)
                    val entered = if (sq.facingRight) sq.normX >= enterMin else sq.normX <= enterMax
                    if (entered) {
                        sq = sq.copy(
                            behavior = SquirrelBehavior.ROAMING,
                            hopCooldownSec = INTER_HOP_GAP_SEC,
                        )
                    } else {
                        val nextCd = (sq.hopCooldownSec - dt).coerceAtLeast(0f)
                        if (nextCd <= 0f) {
                            val step = squirrelStepForLane(sq.depthLane, aspectRatio)
                            val targetX = if (sq.facingRight) {
                                (sq.normX + step).coerceAtMost(maxOf(enterMin + 0.06f, 0.28f))
                            } else {
                                (sq.normX - step).coerceAtLeast(minOf(enterMax - 0.06f, 0.72f))
                            }
                            sq = launchWildHop(
                                sq = sq,
                                targetX = targetX,
                                targetLane = sq.depthLane,
                                baseDurationSec = ROAM_HOP_DURATION_SEC * hopDurationScale,
                                aspectRatio = aspectRatio,
                                maxDurationSec = gentleHopMaxDuration,
                            )
                        } else {
                            sq = sq.copy(hopCooldownSec = nextCd)
                        }
                    }
                }
            }

            SquirrelBehavior.ROAMING -> {
                val nextStealTimer = (sq.stealTimerSec - dt).coerceAtLeast(0f)
                sq = sq.copy(stealTimerSec = nextStealTimer)

                if (sq.isHopping) {
                    val isBurstEnd = sq.remainingBurstHops <= 1
                    val postPause = if (isBurstEnd) {
                        ROAM_PAUSE_MIN_SEC + random.nextFloat() * (ROAM_PAUSE_MAX_SEC - ROAM_PAUSE_MIN_SEC)
                    } else {
                        INTER_HOP_GAP_SEC
                    }
                    val advanced = advanceWildHop(sq, dt, postHopCooldown = postPause)
                    sq = if (!advanced.isHopping) {
                        val nextBurst = if (isBurstEnd) {
                            random.nextInt(ROAM_BURST_MIN_HOPS, ROAM_BURST_MAX_HOPS + 1)
                        } else {
                            (sq.remainingBurstHops - 1).coerceAtLeast(1)
                        }
                        val nextFacing = if (isBurstEnd && random.nextFloat() < 0.42f) {
                            !advanced.facingRight
                        } else {
                            advanced.facingRight
                        }
                        advanced.copy(
                            remainingBurstHops = nextBurst,
                            facingRight = nextFacing,
                        )
                    } else {
                        advanced
                    }
                } else {
                    // Ready to perform its 1 steal if the 30s..120s roam timer has elapsed and a number is available
                    val stealable = nextTokens.filter { it.isNumber && !it.isBusyInMotion }
                    if (sq.stealTimerSec <= 0f && stealable.isNotEmpty()) {
                        val nearest = stealable.minByOrNull { abs(it.normX - sq.normX) + abs(it.depthLane.groundY - sq.normY) }
                        sq = sq.copy(
                            behavior = SquirrelBehavior.SEEKING_NUMBER,
                            targetTokenUid = nearest?.uid,
                            hopCooldownSec = 0f,
                        )
                    } else {
                        val nextCd = (sq.hopCooldownSec - dt).coerceAtLeast(0f)
                        if (nextCd <= 0f) {
                            sq = launchRoamingHop(
                                sq = sq,
                                stage = treeStage,
                                cameraZoom = cameraZoom,
                                random = random,
                                otherAnimals = otherAnimals,
                                aspectRatio = aspectRatio,
                                hopDurationScale = hopDurationScale,
                                maxDurationSec = gentleHopMaxDuration,
                            )
                        } else {
                            sq = sq.copy(hopCooldownSec = nextCd)
                        }
                    }
                }
            }

            SquirrelBehavior.SEEKING_NUMBER -> {
                val candidates = nextTokens.filter { it.isNumber && !it.isBusyInMotion }
                val target = candidates.find { it.uid == sq.targetTokenUid }
                    ?: candidates.minByOrNull { abs(it.normX - sq.normX) + abs(it.depthLane.groundY - sq.normY) }

                if (sq.isHopping) {
                    sq = advanceWildHop(sq, dt, postHopCooldown = FAST_INTER_HOP_GAP_SEC)
                }

                if (!sq.isHopping) {
                    if (target == null) {
                        // All numbers disappeared while approaching -> resume roaming until a number appears
                        sq = sq.copy(
                            behavior = SquirrelBehavior.ROAMING,
                            targetTokenUid = null,
                            stealTimerSec = 1.5f,
                            hopCooldownSec = ROAM_PAUSE_MIN_SEC * 0.5f,
                        )
                    } else {
                        val reachedX = abs(target.normX - sq.normX) <= reachX
                        val reachedLane = sq.depthLane == target.depthLane ||
                            abs(target.depthLane.groundY - sq.normY) <= 0.045f
                        if (reachedX && reachedLane) {
                            // Steal 1 number and hop rapidly off-screen!
                            nextTokens.removeAll { it.uid == target.uid }
                            stoleNumber = target.numberValue
                            val exitRight = sq.normX >= 0.50f
                            sq = sq.copy(
                                normX = target.normX,
                                normY = target.depthLane.groundY,
                                depthLane = target.depthLane,
                                hopStartLane = target.depthLane,
                                behavior = SquirrelBehavior.CARRYING_NUMBER_TO_EXIT,
                                carryingNumberValue = target.numberValue,
                                carryingColorIndex = target.colorIndex,
                                targetTokenUid = null,
                                leaveTowardRight = exitRight,
                                facingRight = exitRight,
                                speed = WILD_SPEED * 1.45f,
                                hopCooldownSec = 0f,
                            )
                        } else {
                            val nextCd = (sq.hopCooldownSec - dt).coerceAtLeast(0f)
                            if (nextCd <= 0f) {
                                sq = launchDirectedWildHop(
                                    sq = sq.copy(targetTokenUid = target.uid),
                                    destX = target.normX,
                                    destLane = target.depthLane,
                                    baseDurationSec = SEEK_HOP_DURATION_SEC * hopDurationScale,
                                    aspectRatio = aspectRatio,
                                    maxDurationSec = gentleHopMaxDuration,
                                )
                            } else {
                                sq = sq.copy(hopCooldownSec = nextCd, targetTokenUid = target.uid)
                            }
                        }
                    }
                }
            }

            SquirrelBehavior.ANGRY_HUNTING -> {
                if (nextDuel.isActive && nextDuel.isFinished) {
                    val exitRight = sq.normX >= 0.50f
                    sq = sq.copy(
                        behavior = SquirrelBehavior.LEAVING,
                        leaveTowardRight = exitRight,
                        facingRight = exitRight,
                        speed = ANGRY_EXIT_SPEED,
                        isHopping = false,
                        hopCooldownSec = 0f,
                        hopStartLane = sq.depthLane,
                        inspectedTokenUids = emptySet(),
                        isConfusedRoaming = false,
                    )
                } else if (sq.reenterCooldownSec > 0f) {
                    val rem = (sq.reenterCooldownSec - dt).coerceAtLeast(0f)
                    sq = sq.copy(reenterCooldownSec = rem)
                    if (rem <= 0f) {
                        val fromLeft = random.nextBoolean()
                        val (scrambledTokens, didScramble) = scrambleMeadowNumbers(
                            tokens = nextTokens,
                            stage = treeStage,
                            cameraZoom = cameraZoom,
                            random = random,
                            aspectRatio = aspectRatio,
                            isGentleMode = isGentleMode,
                        )
                        if (didScramble) {
                            nextTokens.clear()
                            nextTokens.addAll(scrambledTokens)
                            scrambled = true
                        }
                        val reentryX = if (fromLeft) -0.04f else 1.04f
                        sq = sq.copy(
                            normX = reentryX,
                            normY = DepthLane.FOREGROUND.groundY,
                            depthLane = DepthLane.FOREGROUND,
                            hopStartLane = DepthLane.FOREGROUND,
                            hopStartX = reentryX,
                            hopTargetX = reentryX,
                            isHopping = false,
                            hopCooldownSec = 0f,
                            facingRight = fromLeft,
                            targetTokenUid = null,
                            inspectedTokenUids = emptySet(),
                            probePauseSec = if (isGentleMode) 0.45f else (0.18f / searchSpeedMult).coerceAtLeast(0.08f),
                            isConfusedRoaming = false,
                            speed = ANGRY_HUNT_SPEED * searchSpeedMult,
                        )
                        nextDuel = nextDuel.copy(scrambleCooldownSec = angryScrambleInterval)
                        if (nextTokens.count { it.isNumber } < duelMinMeadowNumbers) {
                            needsReplenish = true
                        }
                    }
                } else {
                    val allNumbers = nextTokens.filter { it.isNumber }
                    val trueSmallestValue = allNumbers.minOfOrNull { it.numberValue }
                    val playerDraggingSmallest = trueSmallestValue != null &&
                        allNumbers.any { it.isBusyInMotion && it.numberValue == trueSmallestValue }
                    val anyNumberDragging = allNumbers.any { it.isBusyInMotion }

                    if (playerDraggingSmallest) {
                        // Player is dragging the true smallest number -> angry squirrel temporarily cannot find it
                        // and hops around the meadow aimlessly until dropped or fed to the tree!
                        sq = sq.copy(
                            isConfusedRoaming = true,
                            targetTokenUid = null,
                            probePauseSec = 0f,
                        )
                        if (sq.isHopping) {
                            sq = advanceWildHop(sq, dt, postHopCooldown = INTER_HOP_GAP_SEC)
                        } else {
                            val nextCd = (sq.hopCooldownSec - dt).coerceAtLeast(0f)
                            if (nextCd <= 0f) {
                                sq = launchRoamingHop(
                                    sq = sq,
                                    stage = treeStage,
                                    cameraZoom = cameraZoom,
                                    random = random,
                                    otherAnimals = otherAnimals,
                                    aspectRatio = aspectRatio,
                                    hopDurationScale = hopDurationScale,
                                    maxDurationSec = gentleHopMaxDuration,
                                ).copy(isConfusedRoaming = true)
                            } else {
                                sq = sq.copy(hopCooldownSec = nextCd)
                            }
                        }
                    } else {
                        sq = sq.copy(isConfusedRoaming = false)

                        // Occasional fallback scramble if a round stalls (never while player is dragging)
                        val nextScrambleCd = (nextDuel.scrambleCooldownSec - dt).coerceAtLeast(0f)
                        if (!anyNumberDragging && nextScrambleCd <= 0f && sq.normX in 0.14f..0.86f) {
                            val (scrambledTokens, didScramble) = scrambleMeadowNumbers(
                                tokens = nextTokens,
                                stage = treeStage,
                                cameraZoom = cameraZoom,
                                random = random,
                                aspectRatio = aspectRatio,
                                isGentleMode = isGentleMode,
                            )
                            if (didScramble) {
                                nextTokens.clear()
                                nextTokens.addAll(scrambledTokens)
                                scrambled = true
                                sq = sq.copy(
                                    inspectedTokenUids = emptySet(),
                                    targetTokenUid = null,
                                    probePauseSec = (0.18f / searchSpeedMult).coerceAtLeast(0.08f),
                                )
                            }
                            nextDuel = nextDuel.copy(scrambleCooldownSec = angryScrambleInterval)
                        } else {
                            nextDuel = nextDuel.copy(scrambleCooldownSec = nextScrambleCd)
                        }

                        if (sq.isHopping) {
                            sq = advanceWildHop(sq, dt, postHopCooldown = angryInterHopGap)
                        }

                        if (!sq.isHopping) {
                            if (sq.probePauseSec > 0f) {
                                sq = sq.copy(probePauseSec = (sq.probePauseSec - dt).coerceAtLeast(0f))
                            } else {
                                val groundCandidates = nextTokens.filter { it.isNumber && !it.isBusyInMotion }
                                val currentMinValue = nextTokens
                                    .filter { it.isNumber }
                                    .minOfOrNull { it.numberValue }

                                if (groundCandidates.isEmpty()) {
                                    needsReplenish = true
                                } else {
                                    val nonSmallest = if (currentMinValue != null) {
                                        groundCandidates.filter { it.numberValue != currentMinValue }
                                    } else {
                                        emptyList()
                                    }
                                    // Smart, decisive angry squirrel AI:
                                    // - DEFAULT/SUPER: probes 1 nearby decoy then sprints straight for the true smallest.
                                    // - GENTLE: playfully checks up to 3 nearby wrong numbers with slower hops & sniff pauses
                                    //   so young children have a fair, fun window to tap first, while still reliably claiming smallest.
                                    val requiredDecoyProbes = minOf(if (isGentleMode) 3 else 1, nonSmallest.size)
                                    val probedDecoyCount = sq.inspectedTokenUids.count { uid ->
                                        nonSmallest.any { it.uid == uid }
                                    }
                                    val readyToClaimSmallest = probedDecoyCount >= requiredDecoyProbes
                                    val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
                                    fun distanceToToken(token: DroppedToken): Float =
                                        abs(token.normX - sq.normX) * safeAspect +
                                            abs(token.depthLane.groundY - sq.normY) * 1.35f

                                    val activeTarget = if (readyToClaimSmallest) {
                                        // Once smart scan completes, always pursue the true smallest token
                                        groundCandidates.find {
                                            it.uid == sq.targetTokenUid && it.numberValue == currentMinValue
                                        }
                                    } else {
                                        groundCandidates.find {
                                            it.uid == sq.targetTokenUid && it.uid !in sq.inspectedTokenUids
                                        }
                                    }

                                    if (activeTarget == null) {
                                        if (readyToClaimSmallest) {
                                            val smallestTarget = groundCandidates.minWithOrNull(
                                                compareBy<DroppedToken> { it.numberValue }.thenBy { distanceToToken(it) },
                                            ) ?: groundCandidates.first()
                                            sq = launchDirectedWildHop(
                                                sq = sq.copy(
                                                    inspectedTokenUids = sq.inspectedTokenUids,
                                                    targetTokenUid = smallestTarget.uid,
                                                ),
                                                destX = smallestTarget.normX,
                                                destLane = smallestTarget.depthLane,
                                                baseDurationSec = angryHopDuration,
                                                aspectRatio = aspectRatio,
                                                maxDurationSec = angryMaxHopDuration,
                                                strideMultiplier = angryStrideMultiplier,
                                            )
                                        } else {
                                            var nextInspected = sq.inspectedTokenUids
                                            var decoyPool = nonSmallest.filter { it.uid !in nextInspected }
                                            if (decoyPool.isEmpty()) {
                                                decoyPool = nonSmallest.ifEmpty { groundCandidates }
                                                nextInspected = emptySet()
                                            }
                                            // Pick the NEAREST uninspected decoy so the squirrel never wastes time zig-zagging
                                            val chosen = decoyPool.minByOrNull { distanceToToken(it) } ?: decoyPool.first()
                                            sq = launchDirectedWildHop(
                                                sq = sq.copy(
                                                    inspectedTokenUids = nextInspected,
                                                    targetTokenUid = chosen.uid,
                                                ),
                                                destX = chosen.normX,
                                                destLane = chosen.depthLane,
                                                baseDurationSec = angryHopDuration,
                                                aspectRatio = aspectRatio,
                                                maxDurationSec = angryMaxHopDuration,
                                                strideMultiplier = angryStrideMultiplier,
                                            )
                                        }
                                    } else {
                                        val reachedX = abs(activeTarget.normX - sq.normX) <= angryReachX
                                        val reachedLane = sq.depthLane == activeTarget.depthLane ||
                                            abs(activeTarget.depthLane.groundY - sq.normY) <= 0.045f

                                        if (reachedX && reachedLane) {
                                            val nextInspectedWithTarget = sq.inspectedTokenUids + activeTarget.uid
                                            val isTrueSmallest = currentMinValue != null &&
                                                activeTarget.numberValue == currentMinValue

                                            if (isTrueSmallest && readyToClaimSmallest) {
                                                // Reached the TRUE SMALLEST number -> steal it & dash off-screen!
                                                nextTokens.removeAll { it.uid == activeTarget.uid }
                                                stoleNumber = activeTarget.numberValue
                                                nextDuel = nextDuel.copy(squirrelScore = nextDuel.squirrelScore + 1)
                                                needsReplenish = !nextDuel.isFinished
                                                val exitRight = sq.normX >= 0.50f
                                                sq = sq.copy(
                                                    normX = activeTarget.normX,
                                                    normY = activeTarget.depthLane.groundY,
                                                    depthLane = activeTarget.depthLane,
                                                    hopStartLane = activeTarget.depthLane,
                                                    behavior = SquirrelBehavior.CARRYING_NUMBER_TO_EXIT,
                                                    carryingNumberValue = activeTarget.numberValue,
                                                    carryingColorIndex = activeTarget.colorIndex,
                                                    targetTokenUid = null,
                                                    inspectedTokenUids = emptySet(),
                                                    probePauseSec = 0f,
                                                    leaveTowardRight = exitRight,
                                                    facingRight = exitRight,
                                                    speed = ANGRY_EXIT_SPEED * searchSpeedMult,
                                                    hopCooldownSec = 0f,
                                                )
                                            } else {
                                                // Probed a wrong number (or still completing opening decoy scan) -> wobble & sprint to next!
                                                probedWrongNumber = activeTarget.numberValue
                                                val tokenIdx = nextTokens.indexOfFirst { it.uid == activeTarget.uid }
                                                if (tokenIdx >= 0) {
                                                    val t = nextTokens[tokenIdx]
                                                    nextTokens[tokenIdx] = t.copy(
                                                        tiltZDeg = if (t.tiltZDeg >= 0f) -10f else 10f,
                                                    )
                                                }
                                                sq = sq.copy(
                                                    inspectedTokenUids = nextInspectedWithTarget,
                                                    targetTokenUid = null,
                                                    probePauseSec = angryProbePause,
                                                    hopCooldownSec = 0f,
                                                )
                                            }
                                        } else {
                                            val nextCd = (sq.hopCooldownSec - dt).coerceAtLeast(0f)
                                            if (nextCd <= 0f) {
                                                sq = launchDirectedWildHop(
                                                    sq = sq.copy(targetTokenUid = activeTarget.uid),
                                                    destX = activeTarget.normX,
                                                    destLane = activeTarget.depthLane,
                                                    baseDurationSec = angryHopDuration,
                                                    aspectRatio = aspectRatio,
                                                    maxDurationSec = angryMaxHopDuration,
                                                    strideMultiplier = angryStrideMultiplier,
                                                )
                                            } else {
                                                sq = sq.copy(hopCooldownSec = nextCd, targetTokenUid = activeTarget.uid)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SquirrelBehavior.CARRYING_NUMBER_TO_EXIT -> {
                val isPermanentExit = !nextDuel.isActive || nextDuel.isFinished
                val atOuterEdge = if (sq.leaveTowardRight) sq.normX > 0.92f else sq.normX < 0.08f
                if (isPermanentExit && (sq.forestExitProgress > 0f || atOuterEdge)) {
                    val startY = if (sq.forestExitProgress <= 0f) sq.normY else sq.forestExitStartY
                    val nextProg = (sq.forestExitProgress + dt / FOREST_EXIT_DURATION_SEC).coerceIn(0f, 1f)
                    sq = sq.copy(
                        forestExitProgress = nextProg,
                        forestExitStartY = startY,
                    )
                }
                if (sq.isHopping) {
                    sq = advanceWildHop(sq, dt, postHopCooldown = 0.025f)
                } else if (sq.forestExitProgress > 0f) {
                    val horizonY = sq.forestExitStartY + (FOREST_HORIZON_TARGET_Y - sq.forestExitStartY) * sq.forestExitProgress
                    sq = sq.copy(normY = horizonY)
                }
                val outsideVisibleX = sq.normX < boundsX.minX - 0.16f || sq.normX > boundsX.maxX + 0.16f
                val exited = if (isPermanentExit) {
                    sq.forestExitProgress >= 1f || outsideVisibleX
                } else {
                    sq.normX < minOf(-0.12f, boundsX.minX - 0.12f) || sq.normX > maxOf(1.12f, boundsX.maxX + 0.12f)
                }
                if (exited) {
                    if (nextDuel.isActive) {
                        if (nextDuel.isFinished) {
                            duelFinished = true
                            return WildSquirrelStepResult(
                                squirrel = null,
                                duel = nextDuel,
                                tokens = nextTokens,
                                spawnCooldownSec = WILD_SPAWN_MAX_COOLDOWN_SEC,
                                stoleNumberValue = stoleNumber,
                                probedWrongNumberValue = probedWrongNumber,
                                scrambledNumbers = scrambled,
                                duelFinishedThisStep = true,
                            )
                        } else {
                            sq = sq.copy(
                                behavior = SquirrelBehavior.ANGRY_HUNTING,
                                carryingNumberValue = null,
                                targetTokenUid = null,
                                inspectedTokenUids = emptySet(),
                                isConfusedRoaming = false,
                                isHopping = false,
                                hopCooldownSec = 0f,
                                reenterCooldownSec = if (isGentleMode) 1.10f else (0.45f / searchSpeedMult).coerceAtLeast(0.22f),
                                forestExitProgress = 0f,
                            )
                            if (nextTokens.count { it.isNumber } < duelMinMeadowNumbers) {
                                needsReplenish = true
                            }
                        }
                    } else {
                        return WildSquirrelStepResult(
                            squirrel = null,
                            duel = nextDuel,
                            tokens = nextTokens,
                            spawnCooldownSec = spawnCooldownSec.coerceAtLeast(WILD_SPAWN_MIN_COOLDOWN_SEC),
                            stoleNumberValue = stoleNumber,
                            scrambledNumbers = scrambled,
                        )
                    }
                } else if (!sq.isHopping) {
                    val nextCd = (sq.hopCooldownSec - dt).coerceAtLeast(0f)
                    if (nextCd <= 0f) {
                        val dir = if (sq.leaveTowardRight) 1f else -1f
                        val exitTaper = 1f - 0.35f * sq.forestExitProgress
                        val strideBoost = if (sq.isAngry) angryStrideMultiplier else 1f
                        val step = squirrelStepForLane(sq.depthLane, aspectRatio) * exitTaper * strideBoost
                        val exitDuration = if (sq.isAngry) {
                            if (isGentleMode) {
                                (0.21f / searchSpeedMult).coerceIn(0.20f, 0.32f)
                            } else {
                                (EXIT_HOP_DURATION_SEC / searchSpeedMult).coerceIn(0.08f, 0.16f)
                            }
                        } else {
                            EXIT_HOP_DURATION_SEC * hopDurationScale
                        }
                        sq = launchWildHop(
                            sq = sq.copy(facingRight = sq.leaveTowardRight),
                            targetX = sq.normX + dir * step,
                            targetLane = sq.depthLane,
                            baseDurationSec = exitDuration,
                            aspectRatio = aspectRatio,
                            maxDurationSec = if (sq.isAngry) angryMaxHopDuration else gentleHopMaxDuration,
                        )
                    } else {
                        sq = sq.copy(hopCooldownSec = nextCd, facingRight = sq.leaveTowardRight)
                    }
                }
            }

            SquirrelBehavior.LEAVING -> {
                val atOuterEdge = if (sq.leaveTowardRight) sq.normX > 0.92f else sq.normX < 0.08f
                if (sq.forestExitProgress > 0f || atOuterEdge) {
                    val startY = if (sq.forestExitProgress <= 0f) sq.normY else sq.forestExitStartY
                    val nextProg = (sq.forestExitProgress + dt / FOREST_EXIT_DURATION_SEC).coerceIn(0f, 1f)
                    sq = sq.copy(
                        forestExitProgress = nextProg,
                        forestExitStartY = startY,
                    )
                }
                if (sq.isHopping) {
                    sq = advanceWildHop(sq, dt, postHopCooldown = 0.025f)
                } else if (sq.forestExitProgress > 0f) {
                    val horizonY = sq.forestExitStartY + (FOREST_HORIZON_TARGET_Y - sq.forestExitStartY) * sq.forestExitProgress
                    sq = sq.copy(normY = horizonY)
                }
                val outsideVisibleX = sq.normX < boundsX.minX - 0.16f || sq.normX > boundsX.maxX + 0.16f
                if (sq.forestExitProgress >= 1f || outsideVisibleX) {
                    return WildSquirrelStepResult(
                        squirrel = null,
                        duel = nextDuel,
                        tokens = nextTokens,
                        spawnCooldownSec = spawnCooldownSec.coerceAtLeast(WILD_SPAWN_MIN_COOLDOWN_SEC),
                        duelFinishedThisStep = nextDuel.isFinished,
                    )
                }
                if (!sq.isHopping) {
                    val nextCd = (sq.hopCooldownSec - dt).coerceAtLeast(0f)
                    if (nextCd <= 0f) {
                        val dir = if (sq.leaveTowardRight) 1f else -1f
                        val exitTaper = 1f - 0.35f * sq.forestExitProgress
                        val step = squirrelStepForLane(sq.depthLane, aspectRatio) * exitTaper
                        sq = launchWildHop(
                            sq = sq.copy(facingRight = sq.leaveTowardRight),
                            targetX = sq.normX + dir * step,
                            targetLane = sq.depthLane,
                            baseDurationSec = EXIT_HOP_DURATION_SEC * hopDurationScale,
                            aspectRatio = aspectRatio,
                            maxDurationSec = gentleHopMaxDuration,
                        )
                    } else {
                        sq = sq.copy(hopCooldownSec = nextCd, facingRight = sq.leaveTowardRight)
                    }
                }
            }
        }

        return WildSquirrelStepResult(
            squirrel = sq,
            duel = nextDuel,
            tokens = nextTokens,
            spawnCooldownSec = spawnCooldownSec,
            stoleNumberValue = stoleNumber,
            probedWrongNumberValue = probedWrongNumber,
            scrambledNumbers = scrambled,
            duelFinishedThisStep = duelFinished,
            needsDuelNumberReplenish = needsReplenish,
        )
    }

    /**
     * Periodic 5-phase loop for the Tamed Squirrel living on the Knowledge Tree canopy:
     * 1. [TamedSquirrelPhase.PEEKING_IN_CANOPY]: Sits tucked in canopy showing ONLY its head peeking out.
     * 2. [TamedSquirrelPhase.CLIMBING_DOWN_TRUNK]: Bounds/scurries head-down along the tree trunk bark to the grass base.
     * 3. [TamedSquirrelPhase.HOPPING_TO_NUMBER]: Hops step-by-step across the meadow (low consecutive squirrel hops)
     *    to the smallest valid settled number and picks up 1 number.
     * 4. [TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK]: Hops step-by-step across the meadow back to the base of the trunk.
     * 5. [TamedSquirrelPhase.CLIMBING_UP_TRUNK]: Climbs/bounds head-up along the tree trunk bark into the canopy,
     *    delivers the number to the Knowledge Tree, and returns to [TamedSquirrelPhase.PEEKING_IN_CANOPY].
     */
    fun stepTamedSquirrel(
        current: TamedSquirrelHelperState,
        tokens: List<DroppedToken>,
        treeStage: TreeStage,
        treeLevel: Int,
        isTreeDead: Boolean,
        isRebirthingTree: Boolean,
        isAnyMinigameActive: Boolean,
        dt: Float,
        feedRule: FeedRuleMode = FeedRuleMode.ASCENDING,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        isGentleMode: Boolean = false,
    ): TamedSquirrelStepResult {
        val tamedHopDurationScale = if (isGentleMode) 1f / 0.75f else 1f
        val tamedMaxHopDuration = if (isGentleMode) 0.42f else 0.24f
        val tamedClimbDuration = if (isGentleMode) TRUNK_CLIMB_DURATION_SEC / 0.75f else TRUNK_CLIMB_DURATION_SEC
        val (canopyX, canopyY) = TreeGeometryHelper.squirrelCanopyAnchor(
            stage = treeStage,
            level = treeLevel,
            viewportWidthOverHeight = aspectRatio,
        )
        val trunkX = TreeGeometryHelper.squirrelTrunkX(
            stage = treeStage,
            rightSide = current.trunkRightSide,
            viewportWidthOverHeight = aspectRatio,
        )
        val crownY = TreeGeometryHelper.crownYNorm(treeStage, treeLevel)
        // Exact Bottom-Center anchor of the Knowledge Tree root (0.68f)
        val trunkBaseY = TreeGeometryHelper.TREE_GROUND_Y
        val reachX = pickupReachX(aspectRatio)
        val nextPulse = (current.peekPulse - dt * 2.5f).coerceAtLeast(0f)

        // When tree is dead/rebirthing, tuck cleanly into canopy anchor
        if (isTreeDead || isRebirthingTree) {
            return TamedSquirrelStepResult(
                state = current.copy(
                    phase = TamedSquirrelPhase.PEEKING_IN_CANOPY,
                    normX = canopyX,
                    normY = canopyY,
                    depthLane = DepthLane.TREE_LEVEL,
                    hopStartLane = DepthLane.TREE_LEVEL,
                    isHopping = false,
                    bodyTiltDeg = 0f,
                    targetTokenUid = null,
                    peekPulse = nextPulse,
                ),
                tokens = tokens,
            )
        }

        // During player minigames, do not harvest meadow numbers — gracefully return via hops + trunk climb
        if (isAnyMinigameActive) {
            when (current.phase) {
                TamedSquirrelPhase.PEEKING_IN_CANOPY -> {
                    return TamedSquirrelStepResult(
                        state = current.copy(
                            normX = canopyX,
                            normY = canopyY,
                            bodyTiltDeg = 0f,
                            peekPulse = nextPulse,
                        ),
                        tokens = tokens,
                    )
                }
                TamedSquirrelPhase.CLIMBING_DOWN_TRUNK -> {
                    return stepTamedSquirrel(
                        current = current.copy(
                            phase = TamedSquirrelPhase.CLIMBING_UP_TRUNK,
                            climbProgress = (1f - current.climbProgress).coerceIn(0f, 1f),
                            targetTokenUid = null,
                        ),
                        tokens = tokens,
                        treeStage = treeStage,
                        treeLevel = treeLevel,
                        isTreeDead = false,
                        isRebirthingTree = false,
                        isAnyMinigameActive = false,
                        dt = dt,
                        feedRule = feedRule,
                        aspectRatio = aspectRatio,
                        isGentleMode = isGentleMode,
                    )
                }
                TamedSquirrelPhase.HOPPING_TO_NUMBER -> {
                    return stepTamedSquirrel(
                        current = current.copy(
                            phase = TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK,
                            targetTokenUid = null,
                        ),
                        tokens = tokens,
                        treeStage = treeStage,
                        treeLevel = treeLevel,
                        isTreeDead = false,
                        isRebirthingTree = false,
                        isAnyMinigameActive = false,
                        dt = dt,
                        feedRule = feedRule,
                        aspectRatio = aspectRatio,
                        isGentleMode = isGentleMode,
                    )
                }
                TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK,
                TamedSquirrelPhase.CLIMBING_UP_TRUNK -> {
                    // Let it finish hopping back to the trunk and climbing up cleanly
                }
            }
        }

        val nextTokens = tokens.toMutableList()

        return when (current.phase) {
            TamedSquirrelPhase.PEEKING_IN_CANOPY -> {
                val maxAllowedCd = if (treeLevel >= TreeGeometryHelper.MAX_TREE_LEVEL) {
                    TAMED_CANOPY_WAIT_SEC
                } else {
                    baseTamedSeekCooldownSec(treeLevel) + TAMED_SEEK_JITTER_SEC
                }
                val nextCd = (current.cooldownSec.coerceAtMost(maxAllowedCd) - dt).coerceAtLeast(0f)
                val smallestSettled = NumberWavePlanner.nextValidTargetToken(
                    tokens = nextTokens.filter { it.isNumber && it.isSettled && !it.isBusyInMotion },
                    feedRule = feedRule,
                )

                if (nextCd <= 0f && smallestSettled != null) {
                    val useRightSide = true
                    TamedSquirrelStepResult(
                        state = current.copy(
                            phase = TamedSquirrelPhase.CLIMBING_DOWN_TRUNK,
                            normX = canopyX,
                            normY = canopyY,
                            depthLane = DepthLane.TREE_LEVEL,
                            hopStartLane = DepthLane.TREE_LEVEL,
                            isHopping = false,
                            hopProgress = 0f,
                            hopCooldownSec = 0f,
                            climbProgress = 0f,
                            trunkRightSide = useRightSide,
                            facingRight = useRightSide,
                            bodyTiltDeg = if (useRightSide) 76f else -76f,
                            targetTokenUid = smallestSettled.uid,
                            carryingNumberValue = null,
                            runPhase = 0f,
                            peekPulse = nextPulse,
                        ),
                        tokens = nextTokens,
                    )
                } else {
                    TamedSquirrelStepResult(
                        state = current.copy(
                            normX = canopyX,
                            normY = canopyY,
                            bodyTiltDeg = 0f,
                            cooldownSec = nextCd,
                            peekPulse = nextPulse,
                        ),
                        tokens = nextTokens,
                    )
                }
            }

            TamedSquirrelPhase.CLIMBING_DOWN_TRUNK -> {
                val nextClimb = (current.climbProgress + dt / tamedClimbDuration).coerceAtMost(1f)
                val (nx, ny, tiltDeg) = computeTrunkClimbPose(
                    progress = nextClimb,
                    climbingDown = true,
                    canopyX = canopyX,
                    canopyY = canopyY,
                    trunkX = trunkX,
                    crownY = crownY,
                    trunkBaseY = trunkBaseY,
                    trunkRightSide = current.trunkRightSide,
                )
                if (nextClimb >= 1f) {
                    // Reached the trunk base on the grass -> start hopping step-by-step to the next valid number!
                    val smallest = NumberWavePlanner.nextValidTargetToken(
                        tokens = nextTokens.filter { it.isNumber && it.isSettled && !it.isBusyInMotion },
                        feedRule = feedRule,
                    )
                    val landedState = current.copy(
                        phase = if (smallest != null) TamedSquirrelPhase.HOPPING_TO_NUMBER else TamedSquirrelPhase.CLIMBING_UP_TRUNK,
                        normX = trunkX,
                        normY = trunkBaseY,
                        depthLane = DepthLane.TREE_LEVEL,
                        hopStartLane = DepthLane.TREE_LEVEL,
                        hopStartX = trunkX,
                        hopTargetX = trunkX,
                        hopStartY = trunkBaseY,
                        hopTargetY = trunkBaseY,
                        isHopping = false,
                        hopProgress = 0f,
                        hopCooldownSec = 0f,
                        climbProgress = 0f,
                        facingRight = if (smallest != null) smallest.normX >= trunkX else !current.trunkRightSide,
                        bodyTiltDeg = 0f,
                        targetTokenUid = smallest?.uid,
                        runPhase = current.runPhase + dt * 13f,
                        peekPulse = nextPulse,
                    )
                    TamedSquirrelStepResult(state = landedState, tokens = nextTokens)
                } else {
                    TamedSquirrelStepResult(
                        state = current.copy(
                            normX = nx,
                            normY = ny,
                            depthLane = DepthLane.TREE_LEVEL,
                            climbProgress = nextClimb,
                            facingRight = current.trunkRightSide,
                            bodyTiltDeg = tiltDeg,
                            runPhase = current.runPhase + dt * 15f,
                            peekPulse = nextPulse,
                        ),
                        tokens = nextTokens,
                    )
                }
            }

            TamedSquirrelPhase.HOPPING_TO_NUMBER -> {
                var ts = current.copy(
                    runPhase = current.runPhase + dt * 13f,
                    peekPulse = nextPulse,
                )
                if (ts.isHopping) {
                    ts = advanceTamedHop(ts, dt, postHopCooldown = FAST_INTER_HOP_GAP_SEC)
                }
                if (ts.isHopping) {
                    return TamedSquirrelStepResult(state = ts, tokens = nextTokens)
                }

                // Always target the current valid settled non-dragged number for active feedRule
                val smallest = NumberWavePlanner.nextValidTargetToken(
                    tokens = nextTokens.filter { it.isNumber && it.isSettled && !it.isBusyInMotion },
                    feedRule = feedRule,
                )

                if (smallest == null) {
                    // Numbers vanished while hopping -> hop back to trunk base cleanly (never fly!)
                    return TamedSquirrelStepResult(
                        state = ts.copy(
                            phase = TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK,
                            targetTokenUid = null,
                            hopCooldownSec = 0f,
                            bodyTiltDeg = 0f,
                        ),
                        tokens = nextTokens,
                    )
                }

                val reachedX = abs(smallest.normX - ts.normX) <= reachX
                val reachedY = abs(smallest.depthLane.groundY - ts.normY) <= 0.045f
                if (reachedX && reachedY) {
                    // Pick up 1 smallest number and hop back to the tree trunk base!
                    nextTokens.removeAll { it.uid == smallest.uid }
                    return TamedSquirrelStepResult(
                        state = ts.copy(
                            phase = TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK,
                            normX = smallest.normX,
                            normY = smallest.depthLane.groundY,
                            depthLane = smallest.depthLane,
                            hopStartLane = smallest.depthLane,
                            hopStartX = smallest.normX,
                            hopTargetX = smallest.normX,
                            hopStartY = smallest.depthLane.groundY,
                            hopTargetY = smallest.depthLane.groundY,
                            isHopping = false,
                            hopProgress = 0f,
                            hopCooldownSec = 0f,
                            facingRight = trunkX >= smallest.normX,
                            bodyTiltDeg = 0f,
                            targetTokenUid = null,
                            carryingNumberValue = smallest.numberValue,
                            carryingColorIndex = smallest.colorIndex,
                        ),
                        tokens = nextTokens,
                        pickedNumberValue = smallest.numberValue,
                    )
                }

                val nextCd = (ts.hopCooldownSec - dt).coerceAtLeast(0f)
                if (nextCd <= 0f) {
                    val launched = launchDirectedTamedHop(
                        ts = ts.copy(targetTokenUid = smallest.uid),
                        destX = smallest.normX,
                        destY = smallest.depthLane.groundY,
                        destLane = smallest.depthLane,
                        aspectRatio = aspectRatio,
                        durationScale = tamedHopDurationScale,
                        maxDurationSec = tamedMaxHopDuration,
                    )
                    TamedSquirrelStepResult(state = launched, tokens = nextTokens)
                } else {
                    TamedSquirrelStepResult(
                        state = ts.copy(hopCooldownSec = nextCd, targetTokenUid = smallest.uid, bodyTiltDeg = 0f),
                        tokens = nextTokens,
                    )
                }
            }

            TamedSquirrelPhase.HOPPING_BACK_TO_TRUNK -> {
                var ts = current.copy(
                    runPhase = current.runPhase + dt * 13f,
                    peekPulse = nextPulse,
                )
                if (ts.isHopping) {
                    ts = advanceTamedHop(ts, dt, postHopCooldown = FAST_INTER_HOP_GAP_SEC)
                }
                if (ts.isHopping) {
                    return TamedSquirrelStepResult(state = ts, tokens = nextTokens)
                }

                val reachedTrunkX = abs(trunkX - ts.normX) <= (reachX * 0.65f).coerceAtLeast(0.024f)
                val reachedTrunkY = abs(trunkBaseY - ts.normY) <= 0.032f
                if (reachedTrunkX && reachedTrunkY) {
                    // Arrived at the exact trunk base -> climb UP the tree trunk bark!
                    return TamedSquirrelStepResult(
                        state = ts.copy(
                            phase = TamedSquirrelPhase.CLIMBING_UP_TRUNK,
                            normX = trunkX,
                            normY = trunkBaseY,
                            depthLane = DepthLane.TREE_LEVEL,
                            hopStartLane = DepthLane.TREE_LEVEL,
                            hopStartX = trunkX,
                            hopTargetX = trunkX,
                            hopStartY = trunkBaseY,
                            hopTargetY = trunkBaseY,
                            isHopping = false,
                            hopProgress = 0f,
                            hopCooldownSec = 0f,
                            climbProgress = 0f,
                            facingRight = !ts.trunkRightSide,
                            bodyTiltDeg = if (ts.trunkRightSide) 82f else -82f,
                        ),
                        tokens = nextTokens,
                    )
                }

                val nextCd = (ts.hopCooldownSec - dt).coerceAtLeast(0f)
                if (nextCd <= 0f) {
                    val launched = launchDirectedTamedHop(
                        ts = ts,
                        destX = trunkX,
                        destY = trunkBaseY,
                        destLane = DepthLane.TREE_LEVEL,
                        aspectRatio = aspectRatio,
                        durationScale = tamedHopDurationScale,
                        maxDurationSec = tamedMaxHopDuration,
                    )
                    TamedSquirrelStepResult(state = launched, tokens = nextTokens)
                } else {
                    TamedSquirrelStepResult(
                        state = ts.copy(hopCooldownSec = nextCd, bodyTiltDeg = 0f),
                        tokens = nextTokens,
                    )
                }
            }

            TamedSquirrelPhase.CLIMBING_UP_TRUNK -> {
                val nextClimb = (current.climbProgress + dt / tamedClimbDuration).coerceAtMost(1f)
                val (nx, ny, tiltDeg) = computeTrunkClimbPose(
                    progress = nextClimb,
                    climbingDown = false,
                    canopyX = canopyX,
                    canopyY = canopyY,
                    trunkX = trunkX,
                    crownY = crownY,
                    trunkBaseY = trunkBaseY,
                    trunkRightSide = current.trunkRightSide,
                )
                if (nextClimb >= 1f) {
                    val delivered = current.carryingNumberValue
                    val nextWaitSec = if (treeLevel >= TreeGeometryHelper.MAX_TREE_LEVEL) {
                        if (delivered != null) TAMED_CANOPY_WAIT_SEC else TAMED_CANOPY_WAIT_SEC * 0.65f
                    } else {
                        val rolled = rollTamedSeekCooldownSec(treeLevel = treeLevel, withJitter = true)
                        if (delivered != null) rolled else rolled * 0.65f
                    }
                    TamedSquirrelStepResult(
                        state = current.copy(
                            phase = TamedSquirrelPhase.PEEKING_IN_CANOPY,
                            normX = canopyX,
                            normY = canopyY,
                            depthLane = DepthLane.TREE_LEVEL,
                            hopStartLane = DepthLane.TREE_LEVEL,
                            isHopping = false,
                            climbProgress = 0f,
                            facingRight = false,
                            bodyTiltDeg = 0f,
                            targetTokenUid = null,
                            carryingNumberValue = null,
                            cooldownSec = nextWaitSec,
                            peekPulse = 1.0f,
                        ),
                        tokens = nextTokens,
                        deliveredNumberValue = delivered,
                    )
                } else {
                    TamedSquirrelStepResult(
                        state = current.copy(
                            normX = nx,
                            normY = ny,
                            depthLane = DepthLane.TREE_LEVEL,
                            climbProgress = nextClimb,
                            facingRight = !current.trunkRightSide,
                            bodyTiltDeg = tiltDeg,
                            runPhase = current.runPhase + dt * 15f,
                            peekPulse = nextPulse,
                        ),
                        tokens = nextTokens,
                    )
                }
            }
        }
    }

    /**
     * Computes the exact `(normX, normY, bodyTiltDeg)` while the tamed squirrel bounds along
     * the tree trunk bark (`CLIMBING_DOWN_TRUNK` or `CLIMBING_UP_TRUNK`).
     * Uses rhythmic 4-bound scurry surges along `trunkX` so the squirrel visibly clings and bounds
     * along the bark instead of flying diagonally through empty air.
     */
    private fun computeTrunkClimbPose(
        progress: Float,
        climbingDown: Boolean,
        canopyX: Float,
        canopyY: Float,
        trunkX: Float,
        crownY: Float,
        trunkBaseY: Float,
        trunkRightSide: Boolean,
    ): Triple<Float, Float, Float> {
        val u = progress.coerceIn(0f, 1f)
        val barkSign = if (trunkRightSide) 1f else -1f
        val trunkTilt = if (trunkRightSide) 82f else -82f
        val branchFrac = 0.22f

        return if (climbingDown) {
            if (u < branchFrac) {
                val t = u / branchFrac
                val nx = canopyX + (trunkX - canopyX) * t
                val ny = canopyY + (crownY - canopyY) * t
                val tilt = barkSign * (42f + 40f * t)
                Triple(nx, ny, tilt)
            } else {
                val t = ((u - branchFrac) / (1f - branchFrac)).coerceIn(0f, 1f)
                val scurryT = (t - sin(t * 8f * PI.toFloat()) * 0.016f).coerceIn(0f, 1f)
                val barkPushX = abs(sin(t * 4f * PI.toFloat())) * 0.008f * barkSign
                val nx = trunkX + barkPushX
                val ny = crownY + (trunkBaseY - crownY) * scurryT
                val scurryWiggle = sin(t * 8f * PI.toFloat()) * 5f
                Triple(nx, ny, trunkTilt + scurryWiggle)
            }
        } else {
            val climbEnd = 1f - branchFrac
            if (u < climbEnd) {
                val t = (u / climbEnd).coerceIn(0f, 1f)
                val scurryT = (t - sin(t * 8f * PI.toFloat()) * 0.016f).coerceIn(0f, 1f)
                val barkPushX = abs(sin(t * 4f * PI.toFloat())) * 0.008f * barkSign
                val nx = trunkX + barkPushX
                val ny = trunkBaseY + (crownY - trunkBaseY) * scurryT
                val scurryWiggle = sin(t * 8f * PI.toFloat()) * 5f
                Triple(nx, ny, trunkTilt + scurryWiggle)
            } else {
                val t = ((u - climbEnd) / branchFrac).coerceIn(0f, 1f)
                val nx = trunkX + (canopyX - trunkX) * t
                val ny = crownY + (canopyY - crownY) * t
                val tilt = barkSign * (82f - 40f * t)
                Triple(nx, ny, tilt)
            }
        }
    }

    private fun stepLaneToward(current: DepthLane, target: DepthLane): DepthLane {
        val delta = target.zTier - current.zTier
        if (delta == 0) return current
        val nextTier = current.zTier + if (delta > 0) 1 else -1
        return DepthLane.entries.find { it.zTier == nextTier } ?: target
    }

    private fun launchWildHop(
        sq: ActiveSquirrel,
        targetX: Float,
        targetLane: DepthLane,
        baseDurationSec: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        maxDurationSec: Float = 0.24f,
    ): ActiveSquirrel {
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val fullStepH = squirrelStepHeightUnits(targetLane).coerceAtLeast(0.06f)
        val distXH = abs(targetX - sq.normX) * safeAspect
        val distY = abs(targetLane.groundY - sq.depthLane.groundY)
        val frac = (hypot(distXH, distY) / fullStepH).coerceIn(0.32f, 1.0f)
        val duration = (baseDurationSec * (0.55f + 0.45f * frac)).safeCoerceIn(0.10f, maxDurationSec)
        val peak = squirrelHopPeakFor(targetLane) * (0.55f + 0.45f * frac)
        val nextFacing = if (abs(targetX - sq.normX) > 0.002f) targetX >= sq.normX else sq.facingRight
        return sq.copy(
            hopStartLane = sq.depthLane,
            depthLane = targetLane,
            hopStartX = sq.normX,
            hopTargetX = targetX,
            hopProgress = 0f,
            hopDurationSec = duration,
            hopPeakHeight = peak,
            isHopping = true,
            hopCooldownSec = 0f,
            facingRight = nextFacing,
        )
    }

    private fun launchDirectedWildHop(
        sq: ActiveSquirrel,
        destX: Float,
        destLane: DepthLane,
        baseDurationSec: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        maxDurationSec: Float = 0.24f,
        strideMultiplier: Float = 1.0f,
    ): ActiveSquirrel {
        val nextLane = stepLaneToward(sq.depthLane, destLane)
        val maxStep = squirrelStepForLane(nextLane, aspectRatio) * strideMultiplier.coerceIn(0.6f, 2.0f)
        val dx = destX - sq.normX
        val targetX = if (abs(dx) <= maxStep) destX else sq.normX + (if (dx >= 0f) maxStep else -maxStep)
        return launchWildHop(
            sq = sq,
            targetX = targetX,
            targetLane = nextLane,
            baseDurationSec = baseDurationSec,
            aspectRatio = aspectRatio,
            maxDurationSec = maxDurationSec,
        )
    }

    /**
     * Launches a genuine smooth hop so a veteran idle roaming squirrel vacates a crowded
     * depth lane onto an open `(targetLane, targetX)` slot without teleporting.
     */
    fun launchEvadeLaneHop(
        sq: ActiveSquirrel,
        targetLane: DepthLane,
        targetX: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): ActiveSquirrel = launchWildHop(
        sq = sq.copy(subDepthOffsetY = 0f),
        targetX = targetX,
        targetLane = targetLane,
        baseDurationSec = ROAM_HOP_DURATION_SEC,
        aspectRatio = aspectRatio,
    )

    private fun launchRoamingHop(
        sq: ActiveSquirrel,
        stage: TreeStage,
        cameraZoom: Float,
        random: Random,
        otherAnimals: List<AnimalOccupancy> = emptyList(),
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        hopDurationScale: Float = 1.0f,
        maxDurationSec: Float = 0.24f,
    ): ActiveSquirrel {
        // Choose adjacent or same lane (at most 1 zTier delta), preferring open lanes away from other animals
        val lanes = listOf(DepthLane.FOREGROUND, DepthLane.TREE_LEVEL, DepthLane.BACK, DepthLane.FAR_BACK)
        val currentIdx = lanes.indexOf(sq.depthLane).coerceAtLeast(0)
        val reachableLanes = buildList {
            add(sq.depthLane)
            if (currentIdx > 0) add(lanes[currentIdx - 1])
            if (currentIdx < lanes.lastIndex) add(lanes[currentIdx + 1])
        }
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val trunkHalfExclusion = (0.145f * TreeGeometryHelper.scaleFactor(stage) / safeAspect).coerceIn(0.035f, 0.11f)

        val currentMinX = minSquirrelX(sq.depthLane)
        val currentMaxX = maxSquirrelX(sq.depthLane)
        var preferredRight = sq.facingRight
        if (sq.normX <= currentMinX + 0.04f) {
            preferredRight = true
        } else if (sq.normX >= currentMaxX - 0.04f) {
            preferredRight = false
        } else if (sq.hopCooldownSec >= ROAM_PAUSE_MIN_SEC * 0.5f && random.nextFloat() < 0.35f) {
            preferredRight = !preferredRight
        }

        val currentLaneCrowded = otherAnimals.any { occ ->
            occ.lane == sq.depthLane && abs(occ.normX - sq.normX) < (MeadowAnimalSeparator.halfWidthForSquirrel(sq.depthLane, aspectRatio = aspectRatio) + occ.halfWidth) * 1.45f
        }
        val preferSwitchLane = currentLaneCrowded || random.nextFloat() < 0.28f
        val orderedLanes = if (preferSwitchLane) {
            reachableLanes
                .filter { it != sq.depthLane }
                .shuffled(random)
                .sortedBy { lane -> otherAnimals.count { it.lane == lane } } + sq.depthLane
        } else {
            listOf(sq.depthLane) + reachableLanes
                .filter { it != sq.depthLane }
                .shuffled(random)
                .sortedBy { lane -> otherAnimals.count { it.lane == lane } }
        }

        val dirs = if (preferredRight) listOf(1f, -1f) else listOf(-1f, 1f)
        var bestLane = orderedLanes.first()
        var bestX = (sq.normX + dirs.first() * squirrelStepForLane(bestLane, aspectRatio))
            .safeCoerceIn(minSquirrelX(bestLane), maxSquirrelX(bestLane))
        var bestScore = Float.MAX_VALUE

        for ((laneRank, candidateLane) in orderedLanes.withIndex()) {
            val step = squirrelStepForLane(candidateLane, aspectRatio)
            val sqHalf = MeadowAnimalSeparator.halfWidthForSquirrel(candidateLane, aspectRatio = aspectRatio)
            val laneMinX = minSquirrelX(candidateLane)
            val laneMaxX = maxSquirrelX(candidateLane)
            val laneAnimals = otherAnimals.filter { it.lane == candidateLane }
            for ((dirRank, dir) in dirs.withIndex()) {
                val cx = (sq.normX + dir * step).safeCoerceIn(laneMinX, laneMaxX)
                if ((candidateLane == DepthLane.BACK || candidateLane == DepthLane.FAR_BACK) &&
                    abs(cx - TreeGeometryHelper.TREE_CENTER_X) <= trunkHalfExclusion
                ) {
                    continue
                }
                val overlapsAny = laneAnimals.any { occ ->
                    abs(cx - occ.normX) < (sqHalf + occ.halfWidth) * 0.96f
                }
                val crowdPenalty = (if (overlapsAny) 5.0f else 0f) + laneAnimals.size * 0.22f
                val score = crowdPenalty + laneRank * 0.14f + dirRank * 0.08f
                if (score < bestScore) {
                    bestScore = score
                    bestLane = candidateLane
                    bestX = cx
                }
            }
        }

        return launchWildHop(
            sq = sq.copy(subDepthOffsetY = 0f),
            targetX = bestX,
            targetLane = bestLane,
            baseDurationSec = ROAM_HOP_DURATION_SEC * hopDurationScale,
            aspectRatio = aspectRatio,
            maxDurationSec = maxDurationSec,
        )
    }

    private fun advanceWildHop(
        sq: ActiveSquirrel,
        dt: Float,
        postHopCooldown: Float,
    ): ActiveSquirrel {
        val nextProgress = sq.hopProgress + dt / sq.hopDurationSec.coerceAtLeast(0.08f)
        val recedingBaseY = if (sq.forestExitProgress > 0f) {
            sq.forestExitStartY + (FOREST_HORIZON_TARGET_Y - sq.forestExitStartY) * sq.forestExitProgress
        } else {
            null
        }
        if (nextProgress >= 1f) {
            return sq.copy(
                normX = sq.hopTargetX,
                normY = recedingBaseY ?: sq.depthLane.groundY,
                hopStartLane = sq.depthLane,
                hopStartX = sq.hopTargetX,
                hopProgress = 0f,
                isHopping = false,
                hopCooldownSec = postHopCooldown,
            )
        }
        val p = nextProgress.coerceIn(0f, 1f)
        val nx = sq.hopStartX + (sq.hopTargetX - sq.hopStartX) * p
        val baseY = recedingBaseY
            ?: (sq.hopStartLane.groundY + (sq.depthLane.groundY - sq.hopStartLane.groundY) * p)
        val peakScale = if (sq.forestExitProgress > 0f) (1f - 0.65f * sq.forestExitProgress) else 1f
        val ny = baseY - sin(p * PI.toFloat()) * sq.hopPeakHeight * peakScale
        return sq.copy(
            normX = nx,
            normY = ny,
            hopProgress = p,
            isHopping = true,
        )
    }

    private fun launchDirectedTamedHop(
        ts: TamedSquirrelHelperState,
        destX: Float,
        destY: Float,
        destLane: DepthLane,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        durationScale: Float = 1.0f,
        maxDurationSec: Float = 0.24f,
    ): TamedSquirrelHelperState {
        val safeAspect = aspectRatio.coerceIn(1.2f, 2.5f)
        val startY = ts.normY
        val dx = destX - ts.normX
        val dy = destY - startY
        val distH = hypot(dx * safeAspect, dy)
        val nextLane = stepLaneToward(ts.depthLane, destLane)
        val maxStepH = squirrelStepHeightUnits(nextLane).coerceAtLeast(0.06f)
        val (targetX, targetY, resolvedLane) = if (distH <= maxStepH) {
            Triple(destX, destY, destLane)
        } else {
            val ratio = maxStepH / distH
            val tx = ts.normX + dx * ratio
            val ty = startY + dy * ratio
            val laneForY = DepthLane.entries.minByOrNull { abs(it.groundY - ty) } ?: nextLane
            Triple(tx, ty, laneForY)
        }
        val stepDistH = hypot(abs(targetX - ts.normX) * safeAspect, abs(targetY - startY))
        val frac = (stepDistH / maxStepH).coerceIn(0.32f, 1.0f)
        val duration = (TAMED_HOP_DURATION_SEC * durationScale * (0.55f + 0.45f * frac)).safeCoerceIn(0.10f, maxDurationSec)
        val peak = squirrelHopPeakFor(resolvedLane) * (0.55f + 0.45f * frac)
        val nextFacing = if (abs(targetX - ts.normX) > 0.002f) targetX >= ts.normX else ts.facingRight
        return ts.copy(
            hopStartLane = ts.depthLane,
            depthLane = resolvedLane,
            hopStartX = ts.normX,
            hopTargetX = targetX,
            hopStartY = startY,
            hopTargetY = targetY,
            hopProgress = 0f,
            hopDurationSec = duration,
            hopPeakHeight = peak,
            isHopping = true,
            hopCooldownSec = 0f,
            facingRight = nextFacing,
            bodyTiltDeg = if (nextFacing) -8f else 8f,
        )
    }

    private fun advanceTamedHop(
        ts: TamedSquirrelHelperState,
        dt: Float,
        postHopCooldown: Float,
    ): TamedSquirrelHelperState {
        val nextProgress = ts.hopProgress + dt / ts.hopDurationSec.coerceAtLeast(0.08f)
        if (nextProgress >= 1f) {
            return ts.copy(
                normX = ts.hopTargetX,
                normY = ts.hopTargetY,
                hopStartLane = ts.depthLane,
                hopStartX = ts.hopTargetX,
                hopStartY = ts.hopTargetY,
                hopProgress = 0f,
                isHopping = false,
                hopCooldownSec = postHopCooldown,
                bodyTiltDeg = 0f,
            )
        }
        val p = nextProgress.coerceIn(0f, 1f)
        val nx = ts.hopStartX + (ts.hopTargetX - ts.hopStartX) * p
        val baseY = ts.hopStartY + (ts.hopTargetY - ts.hopStartY) * p
        val ny = baseY - sin(p * PI.toFloat()) * ts.hopPeakHeight
        // Subtle hop pitch: tilt slightly upward on takeoff, downward on landing
        val pitchSign = if (ts.facingRight) 1f else -1f
        val hopPitch = (-9f + 16f * p) * pitchSign
        return ts.copy(
            normX = nx,
            normY = ny,
            hopProgress = p,
            isHopping = true,
            bodyTiltDeg = hopPitch,
        )
    }

    /** Computes playful running vertical hop offset (legacy compatibility helper). */
    fun runningBounceOffsetY(runPhase: Float, amplitude: Float = 0.012f): Float =
        abs(sin(runPhase * PI.toFloat() * 0.5f)) * amplitude
}
