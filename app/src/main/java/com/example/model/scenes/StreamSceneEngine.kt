package com.example.model.scenes

import com.example.model.FrogCanvasController
import com.example.model.KnowledgeCatalog
import com.example.model.ParentDifficultyMode
import com.example.model.TreeGeometryHelper
import com.example.model.safeCoerceIn
import com.example.model.stream.StreamAquaticEcosystemEngine
import com.example.model.stream.StreamBankGeometry
import com.example.model.stream.StreamBankProfileCatalog
import com.example.model.stream.StreamBankSessionStore
import com.example.model.stream.StreamBankSide
import com.example.model.stream.StreamBankSwitchRequestResult
import com.example.model.stream.StreamBankTurtleState
import com.example.model.stream.StreamLeftBankLogGame
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure simulation & pedagogical lesson engine for Suối Nguồn Tri Thức:
 * - Preserves 20% sky / 80% green meadow + winding stream across 12 depth axes.
 * - Frogs hop along parabolic arcs on grass, leap "tủm!" into the river with splash ripples,
 *   swim smoothly with concentric water rings, and hop onto floating lily pads.
 * - Drives difficulty & level-aware lessons (Ascending Counting 1..5 / 1..10 & Spatial Classification),
 *   rewarding +15 XP and +10 HP cool water healing for Cây Tri Thức upon round completion.
 */
object StreamMeadowEngine {
    private const val HOP_DURATION_SEC: Float = FrogCanvasController.SMALL_HOP_DURATION_SEC
    private const val LILY_HOP_DURATION_SEC: Float = FrogCanvasController.LARGE_HOP_DURATION_SEC
    private const val BANK_EXIT_HOP_DURATION_SEC: Float = FrogCanvasController.SMALL_HOP_DURATION_SEC
    private const val FALL_INTO_WATER_DURATION_SEC: Float = 0.42f
    private const val SWIM_LEG_DURATION_SEC: Float = 1.35f
    const val STEP_ORDER_XP: Int = 3
    const val ROUND_COMPLETION_XP: Int = 15
    const val ROUND_COMPLETION_TREE_HP: Float = 10f
    const val GRASS_MIN_BASE_STEP_H: Float = 0.11f
    const val GRASS_MAX_BASE_STEP_H: Float = 0.15f
    const val LILY_MAX_BASE_STEP_H: Float = 0.25f
    const val GRASS_HOP_ARC_HEIGHT_RATIO: Float = 0.55f

    /** Isotropic horizontal grass hop step in normalized screen-width units: `(baseStepH / aspectRatio) * axisDepthScale`. */
    fun grassHopStepNormX(
        baseStepH: Float,
        axisIndex: Int,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): Float {
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val scale = StreamMeadowGeometry.axisDepthScale(axisIndex)
        return (baseStepH / safeAspect) * scale
    }

    /** Isotropic parabolic hop peak in normalized screen-height units: `0.55f * (baseStepH * axisDepthScale)`. */
    fun grassHopPeakNormY(
        baseStepH: Float,
        axisIndex: Int,
    ): Float {
        val scale = StreamMeadowGeometry.axisDepthScale(axisIndex)
        return GRASS_HOP_ARC_HEIGHT_RATIO * (baseStepH * scale)
    }

    fun missionSpeechVi(state: StreamMeadowState): String = when (state.lessonKind) {
        StreamLessonKind.COUNT_ORDER ->
            "Bé hãy chạm bạn ếch theo thứ tự từ 1 đến ${state.totalNumbersInRound} để giúp ếch nhảy qua suối nhé!"
        StreamLessonKind.SPATIAL_TAP_SWIMMING ->
            "Bé chạm vào tất cả bạn ếch đang bơi trên sông nhé!"
        StreamLessonKind.SPATIAL_COUNT_GRASS ->
            "Đếm xem có mấy bạn ếch đang ở trên thảm cỏ nào?"
        StreamLessonKind.LEFT_BANK_LOG_FROGS ->
            "Có 5 bạn ếch ngồi trên khúc gỗ trôi trên mặt nước! Bé chạm vào bạn ếch nào để bạn ấy nhảy tũm xuống suối bơi nhé!"
    }

    fun selectLessonKind(
        parentMode: ParentDifficultyMode,
        treeLevel: Int,
        roundNumber: Int,
    ): StreamLessonKind = when (parentMode) {
        ParentDifficultyMode.GENTLE -> StreamLessonKind.COUNT_ORDER
        ParentDifficultyMode.DEFAULT -> {
            if (treeLevel < 6) {
                StreamLessonKind.COUNT_ORDER
            } else {
                when (roundNumber % 3) {
                    1 -> StreamLessonKind.COUNT_ORDER
                    2 -> StreamLessonKind.SPATIAL_TAP_SWIMMING
                    else -> StreamLessonKind.SPATIAL_COUNT_GRASS
                }
            }
        }
        ParentDifficultyMode.SUPER -> {
            when (roundNumber % 3) {
                1 -> StreamLessonKind.SPATIAL_TAP_SWIMMING
                2 -> StreamLessonKind.SPATIAL_COUNT_GRASS
                else -> StreamLessonKind.COUNT_ORDER
            }
        }
    }

    fun countOrderTargetSize(
        parentMode: ParentDifficultyMode,
        treeLevel: Int,
    ): Int = when (parentMode) {
        ParentDifficultyMode.GENTLE -> 5
        ParentDifficultyMode.DEFAULT -> when {
            treeLevel >= 9 -> 10
            treeLevel >= 6 -> 8
            else -> 5
        }
        ParentDifficultyMode.SUPER -> 10
    }.safeCoerceIn(1, StreamBankProfileCatalog.MAX_FROGS_ON_BANK)

    fun speedMultiplierFor(mode: ParentDifficultyMode): Float = when (mode) {
        ParentDifficultyMode.GENTLE -> 0.72f
        ParentDifficultyMode.DEFAULT -> 1.00f
        ParentDifficultyMode.SUPER -> 1.24f
    }

    fun createInitialState(
        startUid: Long = 950_000L,
        parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
        treeLevel: Int = 4,
        random: Random = Random.Default,
    ): StreamMeadowState = buildRound(
        parentMode = parentMode,
        treeLevel = treeLevel,
        roundNumber = 1,
        startUid = startUid,
        random = random,
    )

    fun buildRound(
        parentMode: ParentDifficultyMode,
        treeLevel: Int,
        roundNumber: Int,
        startUid: Long = 950_000L,
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamBankProfileCatalog.DEFAULT_ENTRY_BANK_SIDE,
        forcedLessonKind: StreamLessonKind? = null,
    ): StreamMeadowState {
        val allowedBankSide = StreamBankProfileCatalog.resolveAllowedBankSide(bankSide, treeLevel)
        val lessonKind = forcedLessonKind ?: selectLessonKind(parentMode, treeLevel, roundNumber)
        val roundLilyPads = StreamMeadowGeometry.generateRandomLilyPads(
            bankSide = allowedBankSide,
            aspectRatio = aspectRatio,
            random = random,
        )

        // Independent Left Bank horizontal log game: 5 frogs seated neatly on the wooden log
        if (lessonKind == StreamLessonKind.LEFT_BANK_LOG_FROGS) {
            val logFrogs = StreamLeftBankLogGame.createSeatedLogFrogs(startUid = startUid)
            val initialWildlife = StreamAquaticEcosystemEngine.spawnAquaticWildlife(
                bankSide = allowedBankSide,
                waterBoundsAtY = { y -> StreamMeadowGeometry.riverBoundsAt(y, allowedBankSide) },
                startUid = startUid + 500L,
                random = random,
            )
            return StreamMeadowState(
                frogs = logFrogs,
                splashes = emptyList(),
                lessonKind = StreamLessonKind.LEFT_BANK_LOG_FROGS,
                roundNumber = roundNumber,
                nextExpectedNumber = 1,
                totalNumbersInRound = 0,
                spatialTargetCount = StreamLeftBankLogGame.LOG_FROG_COUNT,
                spatialFoundCount = 0,
                countChoices = emptyList(),
                activeDifficultyMode = parentMode,
                activeTreeLevel = treeLevel,
                activeBankSide = allowedBankSide,
                lilyPads = roundLilyPads,
                bankTurtle = StreamBankTurtleState.perchedOn(allowedBankSide),
                aquaticWildlife = initialWildlife,
            )
        }

        data class FrogSeed(
            val axis: Int,
            val placeInWater: Boolean,
            val onLeftBank: Boolean,
            val isLarge: Boolean,
            val number: Int? = null,
        )

        val seeds: List<FrogSeed>
        val totalNumbers: Int
        val spatialTarget: Int
        val choices: List<Int>
        val bankIsLeft = allowedBankSide.isLeftBank

        when (lessonKind) {
            StreamLessonKind.COUNT_ORDER -> {
                totalNumbers = countOrderTargetSize(parentMode, treeLevel)
                    .safeCoerceIn(1, StreamBankProfileCatalog.MAX_FROGS_ON_BANK)
                val numbersShuffled = (1..totalNumbers).shuffled(random)
                val availableAxes = when (totalNumbers) {
                    5 -> listOf(1, 3, 6, 8, 10)
                    8 -> listOf(0, 1, 2, 6, 7, 8, 9, 11)
                    else -> listOf(0, 1, 2, 3, 6, 7, 8, 9, 10, 11)
                }
                seeds = numbersShuffled.mapIndexed { idx, num ->
                    val axis = availableAxes[idx % availableAxes.size]
                    FrogSeed(
                        axis = axis,
                        placeInWater = false,
                        onLeftBank = bankIsLeft,
                        isLarge = idx % 3 == 2,
                        number = num,
                    )
                }
                spatialTarget = 0
                choices = emptyList()
            }

            StreamLessonKind.SPATIAL_TAP_SWIMMING -> {
                val swimCount = if (parentMode == ParentDifficultyMode.SUPER) {
                    3 + random.nextInt(3) // 3..5 swimming frogs
                } else {
                    2 + random.nextInt(3) // 2..4 swimming frogs
                }
                val grassCount = (3 + random.nextInt(2)).safeCoerceIn(1, StreamBankProfileCatalog.MAX_FROGS_ON_BANK)
                val totalFrogs = (swimCount + grassCount).safeCoerceIn(2, 9)
                val axes = (1..10).toList().shuffled(random).take(totalFrogs).sorted()
                val waterFlags = (List(swimCount) { true } + List(totalFrogs - swimCount) { false }).shuffled(random)
                seeds = axes.mapIndexed { idx, axis ->
                    FrogSeed(
                        axis = axis,
                        placeInWater = waterFlags[idx],
                        onLeftBank = bankIsLeft,
                        isLarge = idx % 3 == 0,
                        number = null,
                    )
                }
                totalNumbers = 0
                spatialTarget = swimCount
                choices = emptyList()
            }

            StreamLessonKind.SPATIAL_COUNT_GRASS -> {
                val rawGrass = if (parentMode == ParentDifficultyMode.SUPER) {
                    3 + random.nextInt(4) // 3..6 grass frogs
                } else {
                    2 + random.nextInt(4) // 2..5 grass frogs
                }
                val grassCount = rawGrass.safeCoerceIn(1, StreamBankProfileCatalog.MAX_FROGS_ON_BANK)
                val swimCount = 2 + random.nextInt(2) // 2..3 swimming frogs
                val totalFrogs = (grassCount + swimCount).safeCoerceIn(2, 9)
                val axes = (1..10).toList().shuffled(random).take(totalFrogs).sorted()
                val grassFlags = (List(grassCount) { true } + List(totalFrogs - grassCount) { false }).shuffled(random)
                seeds = axes.mapIndexed { idx, axis ->
                    FrogSeed(
                        axis = axis,
                        placeInWater = !grassFlags[idx],
                        onLeftBank = bankIsLeft,
                        isLarge = idx % 3 == 1,
                        number = null,
                    )
                }
                totalNumbers = 0
                spatialTarget = grassCount
                val pool = mutableSetOf(grassCount)
                val candidates = listOf(grassCount - 2, grassCount - 1, grassCount + 1, grassCount + 2, grassCount + 3)
                    .filter { it in 1..StreamBankProfileCatalog.MAX_FROGS_ON_BANK }
                    .shuffled(random)
                for (c in candidates) {
                    if (pool.size >= 4) break
                    pool += c
                }
                choices = pool.sorted()
            }

            StreamLessonKind.LEFT_BANK_LOG_FROGS -> {
                seeds = emptyList()
                totalNumbers = 0
                spatialTarget = StreamLeftBankLogGame.LOG_FROG_COUNT
                choices = emptyList()
            }
        }

        val placedFrogs = mutableListOf<StreamFrog>()
        seeds.forEachIndexed { idx, spec ->
            val (spawnAxis, x, y) = findConflictFreeSpawnSlot(
                preferredAxis = spec.axis,
                placeInWater = spec.placeInWater,
                preferLeftBank = spec.onLeftBank,
                isLarge = spec.isLarge,
                placedFrogs = placedFrogs,
                random = random,
                aspectRatio = aspectRatio,
                bankSide = allowedBankSide,
            )
            val startMode = if (spec.placeInWater) StreamFrogMode.SWIMMING else StreamFrogMode.IDLE_GRASS
            val isOnLeft = StreamBitmapTerrainMask.bankSideForFrogFoot(x, y, spawnAxis, spec.isLarge, allowedBankSide)
                ?: allowedBankSide.isLeftBank
            placedFrogs += StreamFrog(
                uid = startUid + idx,
                isLarge = spec.isLarge,
                axisIndex = spawnAxis,
                targetAxisIndex = spawnAxis,
                normX = x,
                normY = y,
                startX = x,
                startY = y,
                targetX = x,
                targetY = y,
                mode = startMode,
                facingRight = if (startMode == StreamFrogMode.SWIMMING) (idx % 2 == 0) else isOnLeft,
                actionProgress = 0f,
                swimPhase = idx * 0.9f,
                idleTimerSec = 0.6f + idx * 0.32f,
                assignedNumber = spec.number,
            )
        }

        // Assign conflict-free initial swim targets so swimming frogs never converge onto the same centerline
        for (i in placedFrogs.indices) {
            val f = placedFrogs[i]
            if (f.mode == StreamFrogMode.SWIMMING) {
                val others = placedFrogs.filterIndexed { j, _ -> j != i }
                placedFrogs[i] = startNextSwimStroke(
                    frog = f,
                    otherFrogs = others,
                    allowShoreCrossing = false,
                    random = random,
                    bankSide = allowedBankSide,
                ).first
            }
        }
        val frogs = resolveFrogSeparation(
            frogs = placedFrogs,
            allowShoreCrossing = false,
            aspectRatio = aspectRatio,
            bankSide = allowedBankSide,
        )

        val initialWildlife = StreamAquaticEcosystemEngine.spawnAquaticWildlife(
            bankSide = allowedBankSide,
            waterBoundsAtY = { y -> StreamMeadowGeometry.riverBoundsAt(y, allowedBankSide) },
            startUid = startUid + 500L,
            random = random,
        )

        return StreamMeadowState(
            frogs = frogs,
            splashes = emptyList(),
            lessonKind = lessonKind,
            roundNumber = roundNumber,
            nextExpectedNumber = 1,
            totalNumbersInRound = totalNumbers,
            spatialTargetCount = spatialTarget,
            spatialFoundCount = 0,
            countChoices = choices,
            activeDifficultyMode = parentMode,
            activeTreeLevel = treeLevel,
            activeBankSide = allowedBankSide,
            lilyPads = roundLilyPads,
            bankTurtle = StreamBankTurtleState.perchedOn(allowedBankSide),
            aquaticWildlife = initialWildlife,
        )
    }

    /**
     * Switches immediately to the opposite riverbank view (`RIGHT <-> LEFT`) and starts the turtle
     * swimming slowly in from the off-screen edge onto the destination bank's stone pedestal.
     *
     * Enforces the Lv 10 unlock gate for the Left riverbank: if `targetSide == LEFT` and
     * `treeLevel < 10`, returns `started = false` with clear Vietnamese unlock guidance.
     */
    fun requestBankSwitch(
        state: StreamMeadowState,
        treeLevel: Int = state.activeTreeLevel,
        parentMode: ParentDifficultyMode = state.activeDifficultyMode,
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        nextUid: () -> Long = { 995_000L },
    ): StreamBankSwitchRequestResult {
        if (state.bankTurtle.isCrossing) {
            return StreamBankSwitchRequestResult(nextState = state, started = false, lockedSpeechVi = null)
        }
        val targetSide = state.activeBankSide.opposite()
        if (!StreamBankProfileCatalog.canSwitchToBank(targetSide, treeLevel)) {
            return StreamBankSwitchRequestResult(
                nextState = state.copy(activeTreeLevel = treeLevel.safeCoerceIn(1, 100)),
                started = false,
                lockedSpeechVi = StreamBankProfileCatalog.lockedLeftBankSpeechVi(),
            )
        }
        val enteringTurtle = StreamAquaticEcosystemEngine.startSwimmingInFromEdge(
            toSide = targetSide,
            swimCyclePhase = state.bankTurtle.swimCyclePhase,
        )
        val edgeSplash = StreamSplashRipple(
            uid = nextUid(),
            normX = enteringTurtle.startX.safeCoerceIn(0.04f, 0.96f),
            normY = enteringTurtle.startY.safeCoerceIn(0.28f, 0.86f),
            isBigSplash = false,
        )
        val switchedState = applyBankSessionSwitch(
            state = state,
            targetSide = targetSide,
            nextTurtle = enteringTurtle,
            splashes = listOf(edgeSplash),
            dtSec = 0f,
            parentMode = parentMode,
            treeLevel = treeLevel,
            nextUid = nextUid,
            random = random,
            aspectRatio = aspectRatio,
        )
        return StreamBankSwitchRequestResult(
            nextState = switchedState,
            started = true,
            lockedSpeechVi = null,
        )
    }

    private fun applyBankSessionSwitch(
        state: StreamMeadowState,
        targetSide: StreamBankSide,
        nextTurtle: StreamBankTurtleState,
        splashes: List<StreamSplashRipple>,
        dtSec: Float,
        parentMode: ParentDifficultyMode,
        treeLevel: Int,
        nextUid: () -> Long,
        random: Random,
        aspectRatio: Float,
    ): StreamMeadowState {
        val savedSessions = state.bankSessions.toMutableMap()
        savedSessions[state.activeBankSide] = StreamBankSessionStore.captureActiveSession(state)

        val remappedBase = StreamAquaticEcosystemEngine.remapWildlifeForBankSwitch(
            creatures = state.aquaticWildlife,
            waterBoundsAtY = { y -> StreamMeadowGeometry.riverBoundsAt(y, targetSide) },
        )
        val remappedWildlife = if (dtSec > 0f) {
            StreamAquaticEcosystemEngine.stepAquaticWildlife(
                creatures = remappedBase,
                waterBoundsAtY = { y -> StreamMeadowGeometry.riverBoundsAt(y, targetSide) },
                dtSec = dtSec,
            )
        } else {
            remappedBase
        }

        val existingTargetSession = savedSessions[targetSide]
        return if (StreamBankSessionStore.canResumeSnapshot(existingTargetSession, targetSide, parentMode)) {
            StreamBankSessionStore.applySnapshot(
                base = state,
                snapshot = existingTargetSession!!,
                savedSessions = savedSessions,
                treeLevel = treeLevel,
            ).copy(
                splashes = splashes,
                bankTurtle = nextTurtle,
                aquaticWildlife = remappedWildlife,
            )
        } else {
            val freshBankRound = buildRound(
                parentMode = parentMode,
                treeLevel = treeLevel,
                roundNumber = 1,
                startUid = nextUid(),
                random = random,
                aspectRatio = aspectRatio,
                bankSide = targetSide,
                forcedLessonKind = StreamBankSessionStore.selectLessonKindForBank(
                    bankSide = targetSide,
                    parentMode = parentMode,
                    roundNumber = 1,
                ),
            )
            freshBankRound.copy(
                splashes = splashes,
                bankTurtle = nextTurtle,
                aquaticWildlife = remappedWildlife.ifEmpty { freshBankRound.aquaticWildlife },
                bankSessions = savedSessions,
            )
        }
    }

    /** Playful splash & narration feedback when the child taps a fish, crocodile, hippo, beaver, or otter. */
    fun onTapAquaticCreature(
        state: StreamMeadowState,
        creatureUid: Long,
        nextUid: () -> Long = { 996_000L + creatureUid },
    ): StreamAquaticTapResult? {
        val (updatedWildlife, tapped) = StreamAquaticEcosystemEngine.onTapAquaticCreature(
            creatures = state.aquaticWildlife,
            creatureUid = creatureUid,
        )
        if (tapped == null) return null
        val splash = StreamSplashRipple(
            uid = nextUid(),
            normX = tapped.normX,
            normY = tapped.normY,
            isBigSplash = true,
        )
        return StreamAquaticTapResult(
            nextState = state.copy(
                aquaticWildlife = updatedWildlife,
                splashes = state.splashes + splash,
            ),
            tappedCreature = tapped,
            speechVi = "Bạn ${tapped.species.displayNameVi} đang bơi dưới suối kìa!",
        )
    }

    fun step(
        state: StreamMeadowState,
        dt: Float,
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): StreamMeadowState = stepWithEvents(
        state = state,
        dt = dt,
        nextUid = { 990_000L + random.nextLong(1, 50_000L) },
        random = random,
        aspectRatio = aspectRatio,
    ).nextState

    fun stepWithEvents(
        state: StreamMeadowState,
        dt: Float,
        nextUid: () -> Long,
        parentMode: ParentDifficultyMode = state.activeDifficultyMode,
        treeLevel: Int = state.activeTreeLevel,
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): StreamStepResult {
        val safeDt = dt.safeCoerceIn(0f, 0.08f)
        if (safeDt <= 0f) {
            return StreamStepResult(state, splashSoundTriggered = false, roundAutoAdvanced = false)
        }

        val speedMult = speedMultiplierFor(parentMode)
        // Strictly lock grass frogs to both grass banks — never let grass frogs jump or slip onto water
        val allowShoreCrossing = false
        val newSplashes = state.splashes.mapNotNull { r ->
            val nextAge = r.ageSec + safeDt
            if (nextAge >= r.maxDurationSec) null else r.copy(ageSec = nextAge)
        }.toMutableList()
        var splashSoundTriggered = false

        // 1. Advance the stone-pedestal turtle; at midpoint of crossing, switch cleanly to the opposite
        //    bank's completely independent game session (saving the departing bank's own snapshot).
        val turtleStep = StreamAquaticEcosystemEngine.stepTurtle(state.bankTurtle, safeDt)
        val nextTurtle = turtleStep.nextTurtle
        turtleStep.emitSplashAt?.let { (sx, sy) ->
            splashSoundTriggered = true
            newSplashes += StreamSplashRipple(
                uid = nextUid(),
                normX = sx,
                normY = sy,
                isBigSplash = true,
            )
        }

        val switchedBank = turtleStep.switchedToBankSide
        if (switchedBank != null &&
            switchedBank != state.activeBankSide &&
            StreamBankProfileCatalog.canSwitchToBank(switchedBank, treeLevel)
        ) {
            val switchedState = applyBankSessionSwitch(
                state = state,
                targetSide = switchedBank,
                nextTurtle = nextTurtle,
                splashes = newSplashes,
                dtSec = safeDt,
                parentMode = parentMode,
                treeLevel = treeLevel,
                nextUid = nextUid,
                random = random,
                aspectRatio = aspectRatio,
            )

            return StreamStepResult(
                nextState = switchedState,
                splashSoundTriggered = splashSoundTriggered,
                roundAutoAdvanced = false,
                bankSwitched = true,
            )
        }

        val bankSide = state.activeBankSide
        val roundLilyPads = state.lilyPads.ifEmpty { StreamMeadowGeometry.LILY_PADS }
        val workingFrogs = state.frogs.toMutableList()
        val currentWildlife = state.aquaticWildlife

        // Advance aquatic wildlife smoothly in the expanded open water channel
        val nextWildlife = StreamAquaticEcosystemEngine.stepAquaticWildlife(
            creatures = currentWildlife,
            waterBoundsAtY = { y -> StreamMeadowGeometry.riverBoundsAt(y, bankSide) },
            dtSec = safeDt,
        )
        // If StreamBitmapTerrainMask loaded after initial state creation, immediately snap any frog
        // that is outside SAFE_GRASS / SAFE_WATER onto a valid conflict-free mask cell.
        if (StreamBitmapTerrainMask.isInitialized) {
            for (i in workingFrogs.indices) {
                val frog = workingFrogs[i]
                val others = workingFrogs.filterIndexed { j, _ -> j != i }
                when (frog.mode) {
                    StreamFrogMode.IDLE_GRASS -> {
                        if (frog.logSlotIndex != null) continue
                        if (!StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                                normX = frog.normX,
                                normY = frog.normY,
                                axisIndex = frog.axisIndex,
                                isLarge = frog.isLarge,
                                requiredLeftBank = bankSide.isLeftBank,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                        ) {
                            val (newAxis, sx, sy) = findConflictFreeSpawnSlot(
                                preferredAxis = frog.axisIndex,
                                placeInWater = false,
                                preferLeftBank = bankSide.isLeftBank,
                                isLarge = frog.isLarge,
                                placedFrogs = others,
                                random = random,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                            workingFrogs[i] = frog.copy(
                                axisIndex = newAxis,
                                targetAxisIndex = newAxis,
                                normX = sx,
                                normY = sy,
                                startX = sx,
                                startY = sy,
                                targetX = sx,
                                targetY = sy,
                                actionProgress = 0f,
                                hopPeakNormY = 0f,
                            )
                        }
                    }
                    StreamFrogMode.HOPPING_GRASS -> {
                        val startBank = bankSide.isLeftBank
                        if (!StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                                normX = frog.targetX,
                                normY = frog.targetY,
                                axisIndex = frog.targetAxisIndex,
                                isLarge = frog.isLarge,
                                requiredLeftBank = startBank,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                        ) {
                            val fallbackPos = if (StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                                    normX = frog.startX,
                                    normY = frog.startY,
                                    axisIndex = frog.axisIndex,
                                    isLarge = frog.isLarge,
                                    requiredLeftBank = startBank,
                                    aspectRatio = aspectRatio,
                                    bankSide = bankSide,
                                )
                            ) {
                                frog.startX to frog.startY
                            } else {
                                StreamBitmapTerrainMask.nearestSafeGrassForFrog(
                                    normX = frog.normX,
                                    normY = frog.normY,
                                    isLarge = frog.isLarge,
                                    onLeftBank = startBank,
                                    aspectRatio = aspectRatio,
                                    bankSide = bankSide,
                                )
                            }
                            if (fallbackPos != null) {
                                val (fx, fy) = fallbackPos
                                val fAxis = StreamMeadowGeometry.nearestAxisForY(fy)
                                workingFrogs[i] = frog.copy(
                                    axisIndex = fAxis,
                                    targetAxisIndex = fAxis,
                                    normX = fx,
                                    normY = fy,
                                    startX = fx,
                                    startY = fy,
                                    targetX = fx,
                                    targetY = fy,
                                    mode = StreamFrogMode.IDLE_GRASS,
                                    actionProgress = 0f,
                                    idleTimerSec = 0.6f + random.nextFloat() * 0.6f,
                                    hopPeakNormY = 0f,
                                )
                            }
                        }
                    }
                    StreamFrogMode.SWIMMING -> {
                        if (!StreamBitmapTerrainMask.isSafeWater(frog.normX, frog.normY, bankSide)) {
                            val (newAxis, wx, wy) = findConflictFreeSpawnSlot(
                                preferredAxis = frog.axisIndex,
                                placeInWater = true,
                                preferLeftBank = bankSide.isLeftBank,
                                isLarge = frog.isLarge,
                                placedFrogs = others,
                                random = random,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                            workingFrogs[i] = startNextSwimStroke(
                                frog = frog.copy(
                                    axisIndex = newAxis,
                                    targetAxisIndex = newAxis,
                                    normX = wx,
                                    normY = wy,
                                    startX = wx,
                                    startY = wy,
                                    targetX = wx,
                                    targetY = wy,
                                    actionProgress = 0f,
                                ),
                                otherFrogs = others,
                                allowShoreCrossing = false,
                                random = random,
                                bankSide = bankSide,
                            ).first
                        } else if (!StreamBitmapTerrainMask.isSafeWater(frog.targetX, frog.targetY, bankSide)) {
                            workingFrogs[i] = startNextSwimStroke(
                                frog = frog,
                                otherFrogs = others,
                                allowShoreCrossing = false,
                                random = random,
                                bankSide = bankSide,
                            ).first
                        }
                    }
                    StreamFrogMode.ON_LILY_PAD -> {
                        val pad = frog.lilyPadId?.let { pid ->
                            roundLilyPads.firstOrNull { it.id == pid }
                        }
                        if (pad != null) {
                            val padX = pad.centerNormX()
                            val padY = pad.normY
                            if (abs(frog.normX - padX) > 0.003f || abs(frog.normY - padY) > 0.003f) {
                                val padAxis = StreamMeadowGeometry.nearestAxisForY(padY)
                                workingFrogs[i] = frog.copy(
                                    axisIndex = padAxis,
                                    targetAxisIndex = padAxis,
                                    normX = padX,
                                    normY = padY,
                                    startX = padX,
                                    startY = padY,
                                    targetX = padX,
                                    targetY = padY,
                                )
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }
        for (i in workingFrogs.indices) {
            val frog = workingFrogs[i]
            val otherFrogs = workingFrogs.filterIndexed { j, _ -> j != i }
            val (nextFrog, enteredWaterOrLily) = stepSingleFrog(
                frog = frog,
                otherFrogs = otherFrogs,
                dt = safeDt,
                speedMult = speedMult,
                allowShoreCrossing = allowShoreCrossing,
                random = random,
                aspectRatio = aspectRatio,
                bankSide = bankSide,
            )
            if (enteredWaterOrLily) {
                splashSoundTriggered = true
                newSplashes += StreamSplashRipple(
                    uid = nextUid(),
                    normX = nextFrog.normX,
                    normY = nextFrog.normY,
                    isBigSplash = nextFrog.mode == StreamFrogMode.SWIMMING || nextFrog.mode == StreamFrogMode.ON_LILY_PAD,
                )
            }
            workingFrogs[i] = nextFrog
        }
        val updatedFrogs = resolveFrogSeparation(
            frogs = workingFrogs,
            allowShoreCrossing = allowShoreCrossing,
            aspectRatio = aspectRatio,
            bankSide = bankSide,
        )

        val nextWrongTimer = (state.wrongChoiceTimerSec - safeDt).coerceAtLeast(0f)
        val nextBanner = (state.roundCompletedBannerSec - safeDt).coerceAtLeast(0f)
        val nextIdleHint = if (state.roundNextResetSec <= 0f) state.idleHintTimerSec + safeDt else 0f

        if (state.roundNextResetSec > 0f) {
            val anyStillHeadingToLily = updatedFrogs.any {
                it.mode == StreamFrogMode.HOPPING_TO_LILY ||
                    it.mode == StreamFrogMode.JUMPING_INTO_WATER ||
                    (it.mode == StreamFrogMode.SWIMMING && it.lilyTargetX != null)
            }
            val remainingReset = if (anyStillHeadingToLily) {
                maxOf(state.roundNextResetSec - safeDt, 0.90f)
            } else {
                (state.roundNextResetSec - safeDt).coerceAtLeast(0f)
            }
            if (remainingReset <= 0f) {
                val nextRoundNumber = state.roundNumber + 1
                val nextLesson = if (bankSide == StreamBankSide.LEFT) {
                    StreamBankSessionStore.selectLessonKindForBank(bankSide, parentMode, nextRoundNumber)
                } else {
                    null
                }
                val nextRound = buildRound(
                    parentMode = parentMode,
                    treeLevel = treeLevel,
                    roundNumber = nextRoundNumber,
                    startUid = nextUid(),
                    random = random,
                    aspectRatio = aspectRatio,
                    bankSide = bankSide,
                    forcedLessonKind = nextLesson,
                ).copy(
                    roundCompletedBannerSec = nextBanner,
                    bankSessions = state.bankSessions,
                )
                return StreamStepResult(
                    nextState = nextRound,
                    splashSoundTriggered = splashSoundTriggered,
                    roundAutoAdvanced = true,
                )
            }
            return StreamStepResult(
                nextState = state.copy(
                    frogs = updatedFrogs,
                    splashes = newSplashes,
                    roundNextResetSec = remainingReset,
                    roundCompletedBannerSec = nextBanner,
                    wrongChoiceTimerSec = nextWrongTimer,
                    wrongChoiceNumber = if (nextWrongTimer <= 0f) null else state.wrongChoiceNumber,
                    idleHintTimerSec = 0f,
                    activeDifficultyMode = parentMode,
                    activeTreeLevel = treeLevel,
                    activeBankSide = bankSide,
                    lilyPads = roundLilyPads,
                    bankTurtle = nextTurtle,
                    aquaticWildlife = nextWildlife,
                ),
                splashSoundTriggered = splashSoundTriggered,
                roundAutoAdvanced = false,
            )
        }

        return StreamStepResult(
            nextState = state.copy(
                frogs = updatedFrogs,
                splashes = newSplashes,
                roundCompletedBannerSec = nextBanner,
                wrongChoiceTimerSec = nextWrongTimer,
                wrongChoiceNumber = if (nextWrongTimer <= 0f) null else state.wrongChoiceNumber,
                idleHintTimerSec = nextIdleHint,
                activeDifficultyMode = parentMode,
                activeTreeLevel = treeLevel,
                activeBankSide = bankSide,
                lilyPads = roundLilyPads,
                bankTurtle = nextTurtle,
                aquaticWildlife = nextWildlife,
            ),
            splashSoundTriggered = splashSoundTriggered,
            roundAutoAdvanced = false,
        )
    }

    fun onTapFrog(
        state: StreamMeadowState,
        frogUid: Long,
        nextUid: () -> Long = { 980_000L + frogUid },
        random: Random = Random.Default,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): StreamTapFrogResult? {
        val frog = state.frogs.firstOrNull { it.uid == frogUid } ?: return null
        if (state.roundNextResetSec > 0f) {
            return StreamTapFrogResult(
                nextState = state,
                tappedFrog = frog,
                matched = false,
                roundCompleted = false,
                stepXp = 0,
                completionXp = 0,
                treeHpHeal = 0f,
                speechVi = null,
                playSplash = false,
            )
        }

        return when (state.lessonKind) {
            StreamLessonKind.COUNT_ORDER -> handleTapCountOrder(state, frog, nextUid, random, aspectRatio)
            StreamLessonKind.SPATIAL_TAP_SWIMMING -> handleTapSpatialSwimming(state, frog, nextUid, random)
            StreamLessonKind.SPATIAL_COUNT_GRASS -> handleTapSpatialCountGrass(state, frog, nextUid, random, aspectRatio)
            StreamLessonKind.LEFT_BANK_LOG_FROGS -> handleTapLeftBankLogFrog(state, frog, nextUid, random, aspectRatio)
        }
    }

    private fun handleTapLeftBankLogFrog(
        state: StreamMeadowState,
        frog: StreamFrog,
        nextUid: () -> Long,
        random: Random,
        aspectRatio: Float,
    ): StreamTapFrogResult {
        val slot = frog.logSlotIndex
        if (slot == null || frog.isCompleted || frog.mode != StreamFrogMode.IDLE_GRASS) {
            // Frog already jumped in / swimming: give a playful splash without re-counting
            val updated = if (frog.mode == StreamFrogMode.SWIMMING) {
                state.frogs.map { f ->
                    if (f.uid == frog.uid) {
                        val others = state.frogs.filter { it.uid != f.uid }
                        startNextSwimStroke(
                            frog = f.copy(celebrateSec = 0.65f),
                            otherFrogs = others,
                            allowShoreCrossing = false,
                            random = random,
                            bankSide = state.activeBankSide,
                        ).first
                    } else {
                        f
                    }
                }
            } else {
                state.frogs
            }
            return StreamTapFrogResult(
                nextState = state.copy(frogs = updated),
                tappedFrog = frog,
                matched = false,
                roundCompleted = false,
                stepXp = 0,
                completionXp = 0,
                treeHpHeal = 0f,
                speechVi = null,
                playSplash = frog.mode == StreamFrogMode.SWIMMING,
            )
        }

        val plungedFrog = StreamLeftBankLogGame.launchFrogPlungeIntoWater(
            frog = frog,
            slotIndex = slot,
            aspectRatio = aspectRatio,
        )
        val updatedFrogs = state.frogs.map { f ->
            if (f.uid == frog.uid) plungedFrog else f
        }
        val nextFound = (state.spatialFoundCount + 1).safeCoerceIn(1, StreamLeftBankLogGame.LOG_FROG_COUNT)
        val roundCompleted = nextFound >= state.spatialTargetCount
        val remaining = (state.spatialTargetCount - nextFound).coerceAtLeast(0)
        val splash = StreamSplashRipple(
            uid = nextUid(),
            normX = frog.normX,
            normY = frog.normY,
            isBigSplash = false,
        )
        val nextState = state.copy(
            frogs = updatedFrogs,
            splashes = state.splashes + splash,
            spatialFoundCount = nextFound,
            idleHintTimerSec = 0f,
            roundCompletedBannerSec = if (roundCompleted) 2.6f else state.roundCompletedBannerSec,
            roundNextResetSec = if (roundCompleted) 2.25f else 0f,
        )
        val speech = if (roundCompleted) {
            "Tũm! Tuyệt vời! Cả 5 bạn ếch đã nhảy xuống suối bơi vui quá! Thưởng 15 điểm và tưới nước mát cho Cây Tri Thức!"
        } else {
            "Tũm! Còn ${KnowledgeCatalog.numberWord(remaining)} bạn ếch ngồi trên khúc gỗ!"
        }
        return StreamTapFrogResult(
            nextState = nextState,
            tappedFrog = plungedFrog,
            matched = true,
            roundCompleted = roundCompleted,
            stepXp = STEP_ORDER_XP,
            completionXp = if (roundCompleted) ROUND_COMPLETION_XP else 0,
            treeHpHeal = if (roundCompleted) ROUND_COMPLETION_TREE_HP else 0f,
            speechVi = speech,
            playSplash = true,
        )
    }

    fun onSelectGrassCountAnswer(
        state: StreamMeadowState,
        chosenNumber: Int,
        nextUid: () -> Long,
    ): StreamCountAnswerResult {
        if (state.lessonKind != StreamLessonKind.SPATIAL_COUNT_GRASS || state.roundNextResetSec > 0f) {
            return StreamCountAnswerResult(
                nextState = state,
                chosenNumber = chosenNumber,
                matched = false,
                roundCompleted = false,
                completionXp = 0,
                treeHpHeal = 0f,
                speechVi = "",
            )
        }
        val expected = state.spatialTargetCount
        if (chosenNumber == expected) {
            val splashes = state.frogs.filter { it.isInGrassHabitat }.map { f ->
                StreamSplashRipple(
                    uid = nextUid(),
                    normX = f.normX,
                    normY = f.normY,
                    isBigSplash = true,
                )
            }
            val celebratedFrogs = state.frogs.map { f ->
                if (f.isInGrassHabitat) {
                    f.copy(isCompleted = true, celebrateSec = 1.4f)
                } else {
                    f
                }
            }
            val nextState = state.copy(
                frogs = celebratedFrogs,
                splashes = state.splashes + splashes,
                spatialFoundCount = expected,
                wrongChoiceNumber = null,
                wrongChoiceTimerSec = 0f,
                roundCompletedBannerSec = 2.6f,
                roundNextResetSec = 2.1f,
                idleHintTimerSec = 0f,
            )
            return StreamCountAnswerResult(
                nextState = nextState,
                chosenNumber = chosenNumber,
                matched = true,
                roundCompleted = true,
                completionXp = ROUND_COMPLETION_XP,
                treeHpHeal = ROUND_COMPLETION_TREE_HP,
                speechVi = "Chính xác! Có ${KnowledgeCatalog.numberWord(expected)} bạn ếch trên thảm cỏ! Thưởng 15 điểm và tưới nước mát cho Cây Tri Thức!",
            )
        }

        val nextState = state.copy(
            wrongChoiceNumber = chosenNumber,
            wrongChoiceTimerSec = 1.1f,
        )
        return StreamCountAnswerResult(
            nextState = nextState,
            chosenNumber = chosenNumber,
            matched = false,
            roundCompleted = false,
            completionXp = 0,
            treeHpHeal = 0f,
            speechVi = "Chưa phải ${KnowledgeCatalog.numberWord(chosenNumber)} đâu, bé đếm lại các bạn ếch trên thảm cỏ xanh nhé!",
        )
    }

    private fun handleTapCountOrder(
        state: StreamMeadowState,
        frog: StreamFrog,
        nextUid: () -> Long,
        @Suppress("UNUSED_PARAMETER") random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): StreamTapFrogResult {
        val frogNum = frog.assignedNumber
        if (frog.isCompleted || frogNum == null) {
            return StreamTapFrogResult(
                nextState = state,
                tappedFrog = frog,
                matched = false,
                roundCompleted = false,
                stepXp = 0,
                completionXp = 0,
                treeHpHeal = 0f,
                speechVi = frogNum?.let { "Bạn ếch số ${KnowledgeCatalog.numberWord(it)} đã sang suối an toàn rồi!" },
                playSplash = frog.isInWaterHabitat,
            )
        }

        val expected = state.nextExpectedNumber
        if (frogNum != expected) {
            val shaken = state.frogs.map { f ->
                if (f.uid == frog.uid) f.copy(shakeSec = 0.45f) else f
            }
            return StreamTapFrogResult(
                nextState = state.copy(frogs = shaken),
                tappedFrog = frog,
                matched = false,
                roundCompleted = false,
                stepXp = 0,
                completionXp = 0,
                treeHpHeal = 0f,
                speechVi = "Đây là bạn ếch số ${KnowledgeCatalog.numberWord(frogNum)}, mình tìm số ${KnowledgeCatalog.numberWord(expected)} trước nhé!",
                playSplash = false,
            )
        }

        // Matched! Launch realistic multi-step continuous hops toward an open lily pad from this round's layout!
        val activePads = state.lilyPads.ifEmpty { StreamMeadowGeometry.LILY_PADS }
        val occupiedPads = state.frogs.mapNotNull { it.lilyPadId }.toSet()
        val chosenPad = activePads
            .filter { it.id !in occupiedPads }
            .minByOrNull { abs(it.normY - frog.normY) }
            ?: activePads[frogNum % activePads.size]
        val padX = chosenPad.centerNormX()
        val padY = chosenPad.normY

        val updatedFrogs = state.frogs.map { f ->
            if (f.uid != frog.uid) {
                f
            } else {
                startNextLilyHopLeg(
                    frog = f.copy(
                        isCompleted = true,
                        lilyPadId = chosenPad.id,
                        celebrateSec = 0.95f,
                        shakeSec = 0f,
                        wantsToExitToBank = false,
                    ),
                    finalX = padX,
                    finalY = padY,
                    fromWater = f.isInWaterHabitat,
                    aspectRatio = aspectRatio,
                    bankSide = state.activeBankSide,
                )
            }
        }
        val splash = StreamSplashRipple(
            uid = nextUid(),
            normX = frog.normX,
            normY = frog.normY,
            isBigSplash = true,
        )
        val nextExpected = expected + 1
        val roundCompleted = nextExpected > state.totalNumbersInRound

        val nextState = state.copy(
            frogs = updatedFrogs,
            splashes = state.splashes + splash,
            nextExpectedNumber = nextExpected,
            idleHintTimerSec = 0f,
            roundCompletedBannerSec = if (roundCompleted) 2.6f else state.roundCompletedBannerSec,
            roundNextResetSec = if (roundCompleted) 2.15f else 0f,
        )
        val numWord = KnowledgeCatalog.numberWord(frogNum)
        val speech = if (roundCompleted) {
            "Số $numWord! Tuyệt vời! Đàn ếch đã qua suối an toàn! Thưởng 15 điểm và tưới nước mát cho Cây Tri Thức!"
        } else {
            "Số $numWord!"
        }
        return StreamTapFrogResult(
            nextState = nextState,
            tappedFrog = frog,
            matched = true,
            roundCompleted = roundCompleted,
            stepXp = STEP_ORDER_XP,
            completionXp = if (roundCompleted) ROUND_COMPLETION_XP else 0,
            treeHpHeal = if (roundCompleted) ROUND_COMPLETION_TREE_HP else 0f,
            speechVi = speech,
            playSplash = true,
        )
    }

    private fun handleTapSpatialSwimming(
        state: StreamMeadowState,
        frog: StreamFrog,
        nextUid: () -> Long,
        random: Random,
    ): StreamTapFrogResult {
        if (frog.isCompleted) {
            return StreamTapFrogResult(
                nextState = state,
                tappedFrog = frog,
                matched = false,
                roundCompleted = false,
                stepXp = 0,
                completionXp = 0,
                treeHpHeal = 0f,
                speechVi = null,
                playSplash = true,
            )
        }

        if (!frog.isInWaterHabitat) {
            val shaken = state.frogs.map { f ->
                if (f.uid == frog.uid) f.copy(shakeSec = 0.45f) else f
            }
            return StreamTapFrogResult(
                nextState = state.copy(frogs = shaken),
                tappedFrog = frog,
                matched = false,
                roundCompleted = false,
                stepXp = 0,
                completionXp = 0,
                treeHpHeal = 0f,
                speechVi = "Bạn ếch này đang ở trên thảm cỏ xanh, mình chạm bạn đang bơi trên sông nhé!",
                playSplash = false,
            )
        }

        val updatedFrogs = state.frogs.map { f ->
            if (f.uid == frog.uid) {
                val others = state.frogs.filter { it.uid != f.uid }
                startNextSwimStroke(
                    frog = f.copy(isCompleted = true, celebrateSec = 1.0f, shakeSec = 0f),
                    otherFrogs = others,
                    allowShoreCrossing = false,
                    random = random,
                    bankSide = state.activeBankSide,
                ).first
            } else {
                f
            }
        }
        val nextFound = state.spatialFoundCount + 1
        val roundCompleted = nextFound >= state.spatialTargetCount
        val splash = StreamSplashRipple(
            uid = nextUid(),
            normX = frog.normX,
            normY = frog.normY,
            isBigSplash = true,
        )
        val nextState = state.copy(
            frogs = updatedFrogs,
            splashes = state.splashes + splash,
            spatialFoundCount = nextFound,
            idleHintTimerSec = 0f,
            roundCompletedBannerSec = if (roundCompleted) 2.6f else state.roundCompletedBannerSec,
            roundNextResetSec = if (roundCompleted) 2.15f else 0f,
        )
        val speech = if (roundCompleted) {
            "Đủ ${KnowledgeCatalog.numberWord(nextFound)} bạn ếch bơi rồi! Thưởng 15 điểm và tưới nước mát cho Cây Tri Thức!"
        } else {
            "Đúng rồi! ${KnowledgeCatalog.numberWord(nextFound)} bạn đang bơi!"
        }
        return StreamTapFrogResult(
            nextState = nextState,
            tappedFrog = frog,
            matched = true,
            roundCompleted = roundCompleted,
            stepXp = STEP_ORDER_XP,
            completionXp = if (roundCompleted) ROUND_COMPLETION_XP else 0,
            treeHpHeal = if (roundCompleted) ROUND_COMPLETION_TREE_HP else 0f,
            speechVi = speech,
            playSplash = true,
        )
    }

    private fun handleTapSpatialCountGrass(
        state: StreamMeadowState,
        frog: StreamFrog,
        nextUid: () -> Long,
        random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
    ): StreamTapFrogResult {
        // In SPATIAL_COUNT_GRASS, tapping a frog gives playful feedback + gently distinguishes grass vs river while child picks answer pill
        val updated = state.frogs.map { f ->
            if (f.uid != frog.uid) {
                f
            } else {
                val others = state.frogs.filter { it.uid != f.uid }
                if (f.isInGrassHabitat) {
                    startNextGrassHop(
                        f.copy(celebrateSec = 0.45f),
                        otherFrogs = others,
                        allowShoreCrossing = false,
                        random = random,
                        aspectRatio = aspectRatio,
                        bankSide = state.activeBankSide,
                    )
                } else {
                    startNextSwimStroke(
                        f.copy(shakeSec = 0.35f),
                        otherFrogs = others,
                        allowShoreCrossing = false,
                        random = random,
                        bankSide = state.activeBankSide,
                    ).first
                }
            }
        }
        val splashes = if (frog.isInWaterHabitat) {
            state.splashes + StreamSplashRipple(uid = nextUid(), normX = frog.normX, normY = frog.normY)
        } else {
            state.splashes
        }
        val speech = if (frog.isInGrassHabitat) {
            "Bạn ếch trên thảm cỏ nè!"
        } else {
            "Bạn này đang bơi dưới sông, bé chỉ đếm bạn trên thảm cỏ thôi nhé!"
        }
        return StreamTapFrogResult(
            nextState = state.copy(frogs = updated, splashes = splashes),
            tappedFrog = frog,
            matched = false,
            roundCompleted = false,
            stepXp = 0,
            completionXp = 0,
            treeHpHeal = 0f,
            speechVi = speech,
            playSplash = frog.isInWaterHabitat,
        )
    }

    private fun stepSingleFrog(
        frog: StreamFrog,
        otherFrogs: List<StreamFrog>,
        dt: Float,
        speedMult: Float,
        allowShoreCrossing: Boolean,
        random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<StreamFrog, Boolean> {
        val nextCelebrate = (frog.celebrateSec - dt).coerceAtLeast(0f)
        val nextShake = (frog.shakeSec - dt).coerceAtLeast(0f)
        val baseFrog = frog.copy(celebrateSec = nextCelebrate, shakeSec = nextShake)

        return when (baseFrog.mode) {
            StreamFrogMode.ON_LILY_PAD -> {
                val nextSwimPhase = (baseFrog.swimPhase + dt * 2.2f) % (PI.toFloat() * 2f)
                baseFrog.copy(swimPhase = nextSwimPhase) to false
            }

            StreamFrogMode.HOPPING_TO_LILY -> {
                val prevProg = baseFrog.actionProgress
                val legDuration = baseFrog.lilyHopDurationSec.takeIf { it > 0.05f } ?: LILY_HOP_DURATION_SEC
                val nextProg = (prevProg + dt / legDuration).coerceAtMost(1f)
                val airT = FrogCanvasController.airborneProgress(nextProg)
                val nx = baseFrog.startX + (baseFrog.targetX - baseFrog.startX) * airT
                val ny = baseFrog.startY + (baseFrog.targetY - baseFrog.startY) * airT
                val brokeWaterSurface = baseFrog.launchedFromWater &&
                    prevProg < FrogCanvasController.WATER_EMERGE_PROGRESS &&
                    nextProg >= FrogCanvasController.WATER_EMERGE_PROGRESS
                val divedIntoWater = !baseFrog.launchedFromWater &&
                    !baseFrog.isFinalLilyHopLeg &&
                    baseFrog.targetIsWater &&
                    prevProg < FrogCanvasController.WATER_SUBMERGE_PROGRESS &&
                    nextProg >= FrogCanvasController.WATER_SUBMERGE_PROGRESS
                if (nextProg >= 1f) {
                    val destX = baseFrog.lilyTargetX ?: baseFrog.targetX
                    val destY = baseFrog.lilyTargetY ?: baseFrog.targetY
                    val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
                    val landedAtFinalPad = baseFrog.isFinalLilyHopLeg ||
                        hypot((destX - baseFrog.targetX) * safeAspect, destY - baseFrog.targetY) <= 0.015f
                    if (landedAtFinalPad) {
                        val finalAxis = StreamMeadowGeometry.nearestAxisForY(destY)
                        baseFrog.copy(
                            axisIndex = finalAxis,
                            targetAxisIndex = finalAxis,
                            normX = destX,
                            normY = destY,
                            startX = destX,
                            startY = destY,
                            targetX = destX,
                            targetY = destY,
                            mode = StreamFrogMode.ON_LILY_PAD,
                            actionProgress = 0f,
                            launchedFromWater = false,
                            targetIsWater = false,
                            hopPeakNormY = 0f,
                            lilyTargetX = null,
                            lilyTargetY = null,
                            lilyHopDurationSec = 0f,
                            celebrateSec = maxOf(baseFrog.celebrateSec, 0.75f),
                        ) to true
                    } else {
                        val landedAxis = baseFrog.targetAxisIndex.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
                        val landedInWater = baseFrog.targetIsWater ||
                            StreamMeadowGeometry.isInWater(baseFrog.targetX, baseFrog.targetY, insetMargin = 0f, bankSide = bankSide)
                        if (landedInWater) {
                            // Plunged from the bank edge into the nearest water -> switch cleanly to SWIMMING!
                            val swimmingFrog = startSwimTowardLilyPad(
                                frog = baseFrog.copy(
                                    axisIndex = landedAxis,
                                    targetAxisIndex = landedAxis,
                                    normX = baseFrog.targetX,
                                    normY = baseFrog.targetY,
                                    mode = StreamFrogMode.SWIMMING,
                                    actionProgress = 0f,
                                    launchedFromWater = false,
                                    targetIsWater = false,
                                    hopPeakNormY = 0f,
                                ),
                                finalX = destX,
                                finalY = destY,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                            swimmingFrog to true
                        } else {
                            // Completed a short grass approach hop toward the shoreline -> continue toward nearest water
                            val nextHop = startNextLilyHopLeg(
                                frog = baseFrog.copy(
                                    axisIndex = landedAxis,
                                    targetAxisIndex = landedAxis,
                                    normX = baseFrog.targetX,
                                    normY = baseFrog.targetY,
                                    actionProgress = 0f,
                                    launchedFromWater = false,
                                    targetIsWater = false,
                                    hopPeakNormY = 0f,
                                ),
                                finalX = destX,
                                finalY = destY,
                                fromWater = false,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                            nextHop to false
                        }
                    }
                } else {
                    baseFrog.copy(
                        normX = nx,
                        normY = ny,
                        actionProgress = nextProg,
                    ) to (brokeWaterSurface || divedIntoWater)
                }
            }

            StreamFrogMode.IDLE_GRASS -> {
                if (baseFrog.logSlotIndex != null) {
                    // Log-seated frogs stay calmly perched on the horizontal wooden log until tapped
                    baseFrog.copy(swimPhase = (baseFrog.swimPhase + dt * 2.0f) % (PI.toFloat() * 2f)) to false
                } else {
                    val nextIdle = baseFrog.idleTimerSec - dt * speedMult
                    if (nextIdle <= 0f) {
                        startNextGrassHop(baseFrog, otherFrogs, allowShoreCrossing, random, aspectRatio, bankSide) to false
                    } else {
                        baseFrog.copy(idleTimerSec = nextIdle) to false
                    }
                }
            }

            StreamFrogMode.JUMPING_INTO_WATER -> {
                val prevProg = baseFrog.actionProgress
                val dur = baseFrog.lilyHopDurationSec.takeIf { it > 0.10f } ?: StreamLeftBankLogGame.PLUNGE_JUMP_DURATION_SEC
                val nextProg = (prevProg + dt / dur).safeCoerceIn(0f, 1f)
                val airT = FrogCanvasController.airborneProgress(nextProg)
                val nx = (baseFrog.startX + (baseFrog.targetX - baseFrog.startX) * airT).safeCoerceIn(0.03f, 0.97f)
                val ny = (baseFrog.startY + (baseFrog.targetY - baseFrog.startY) * airT)
                    .safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
                val hitWaterAtFrame17 = prevProg < FrogCanvasController.WATER_SUBMERGE_PROGRESS &&
                    nextProg >= FrogCanvasController.WATER_SUBMERGE_PROGRESS
                if (nextProg >= 1f) {
                    val landedAxis = baseFrog.targetAxisIndex.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
                    val landedY = baseFrog.targetY.safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
                    // Plunged into water -> immediately switch to SWIMMING (never hop repeatedly on water!)
                    startNextSwimStroke(
                        frog = baseFrog.copy(
                            axisIndex = landedAxis,
                            targetAxisIndex = landedAxis,
                            normX = baseFrog.targetX,
                            normY = landedY,
                            startX = baseFrog.targetX,
                            startY = landedY,
                            mode = StreamFrogMode.SWIMMING,
                            actionProgress = 0f,
                            hopPeakNormY = 0f,
                            wantsToExitToBank = false,
                            launchedFromWater = false,
                            lilyHopDurationSec = 0f,
                        ),
                        otherFrogs = otherFrogs,
                        allowShoreCrossing = false,
                        random = random,
                        bankSide = bankSide,
                    ).first to true
                } else {
                    baseFrog.copy(
                        normX = nx,
                        normY = ny,
                        actionProgress = nextProg,
                    ) to hitWaterAtFrame17
                }
            }

            StreamFrogMode.HOPPING_GRASS -> {
                val prevProg = baseFrog.actionProgress
                val nextProg = (prevProg + (dt * speedMult) / HOP_DURATION_SEC).coerceAtMost(1f)
                val airT = FrogCanvasController.airborneProgress(nextProg)
                val nx = baseFrog.startX + (baseFrog.targetX - baseFrog.startX) * airT
                val ny = baseFrog.startY + (baseFrog.targetY - baseFrog.startY) * airT
                val hitWaterAtFrame17 = baseFrog.isJumpingDirectlyIntoWater &&
                    prevProg < FrogCanvasController.WATER_SUBMERGE_PROGRESS &&
                    nextProg >= FrogCanvasController.WATER_SUBMERGE_PROGRESS
                if (nextProg >= 1f) {
                    val landedAxis = baseFrog.targetAxisIndex.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
                    val landedY = StreamMeadowGeometry.axisNormY(landedAxis)
                    val (leftBank, rightBank) = StreamMeadowGeometry.riverBoundsAt(landedY, bankSide)
                    val footHalfW = StreamMeadowGeometry.frogFootHalfWidthNorm(landedAxis, baseFrog.isLarge)
                    val bankOverhang = StreamBankGeometry.footOverhangPastBankFraction(
                        normX = nx,
                        normY = landedY,
                        meadowTopY = StreamMeadowGeometry.MEADOW_TOP_Y,
                        leftBank = leftBank,
                        rightBank = rightBank,
                        footHalfWidthNorm = footHalfW,
                    )
                    val nearLeftLip = bankSide.isLeftBank && abs(nx - leftBank) <= footHalfW * 1.55f
                    val nearRightLip = !bankSide.isLeftBank && abs(nx - rightBank) <= footHalfW * 1.55f
                    val slipsOffBankEdge = bankOverhang > StreamMeadowGeometry.BANK_OVERHANG_FALL_THRESHOLD &&
                        (nearLeftLip || nearRightLip)
                    val landedDeepInWater = allowShoreCrossing &&
                        StreamMeadowGeometry.isInWater(nx, landedY, bankSide = bankSide) &&
                        !slipsOffBankEdge

                    when {
                        slipsOffBankEdge -> {
                            // >50% of feet crossed past the bank edge -> frog loses footing and falls into the stream!
                            val splashTargetX = if (nearLeftLip) {
                                (leftBank + 0.048f).coerceAtMost((leftBank + rightBank) * 0.5f)
                            } else {
                                (rightBank - 0.048f).coerceAtLeast((leftBank + rightBank) * 0.5f)
                            }
                            baseFrog.copy(
                                axisIndex = landedAxis,
                                targetAxisIndex = landedAxis,
                                normX = nx,
                                normY = landedY,
                                startX = nx,
                                startY = landedY,
                                targetX = splashTargetX,
                                targetY = landedY,
                                mode = StreamFrogMode.FALLING_INTO_WATER,
                                facingRight = splashTargetX >= nx,
                                actionProgress = 0f,
                                wantsToExitToBank = false,
                                launchedFromWater = false,
                            ) to false
                        }
                        landedDeepInWater -> {
                            val alreadySplashed = prevProg >= FrogCanvasController.WATER_SUBMERGE_PROGRESS &&
                                baseFrog.isJumpingDirectlyIntoWater
                            startNextSwimStroke(
                                frog = baseFrog.copy(
                                    axisIndex = landedAxis,
                                    targetAxisIndex = landedAxis,
                                    normX = nx,
                                    normY = landedY,
                                    mode = StreamFrogMode.SWIMMING,
                                    actionProgress = 0f,
                                    wantsToExitToBank = false,
                                    launchedFromWater = false,
                                ),
                                otherFrogs = otherFrogs,
                                allowShoreCrossing = allowShoreCrossing,
                                random = random,
                                bankSide = bankSide,
                            ).first to (!alreadySplashed || hitWaterAtFrame17)
                        }
                        else -> {
                            val safeLandX: Float
                            val safeLandY: Float
                            val finalAxis: Int
                            if (StreamBitmapTerrainMask.isInitialized) {
                                val startedOnLeft = bankSide.isLeftBank
                                val landingAxis = StreamMeadowGeometry.nearestAxisForY(ny)
                                val landingValid = StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                                    normX = nx,
                                    normY = ny,
                                    axisIndex = landingAxis,
                                    isLarge = baseFrog.isLarge,
                                    requiredLeftBank = startedOnLeft,
                                    aspectRatio = aspectRatio,
                                    bankSide = bankSide,
                                )
                                val resolved = if (landingValid) {
                                    nx to ny
                                } else {
                                    StreamBitmapTerrainMask.nearestSafeGrassForFrog(
                                        normX = nx,
                                        normY = ny,
                                        isLarge = baseFrog.isLarge,
                                        onLeftBank = startedOnLeft,
                                        aspectRatio = aspectRatio,
                                        bankSide = bankSide,
                                    ) ?: (baseFrog.startX to baseFrog.startY)
                                }
                                safeLandX = resolved.first
                                safeLandY = resolved.second
                                finalAxis = StreamMeadowGeometry.nearestAxisForY(safeLandY)
                            } else {
                                val startedOnLeft = bankSide.isLeftBank
                                val safeRange = if (startedOnLeft) {
                                    StreamMeadowGeometry.leftBankSafeRangeOrNull(landedY, landedAxis, baseFrog.isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)
                                } else {
                                    StreamMeadowGeometry.rightBankSafeRangeOrNull(landedY, landedAxis, baseFrog.isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)
                                }
                                if (safeRange != null) {
                                    safeLandX = nx.safeCoerceIn(safeRange)
                                    safeLandY = landedY
                                    finalAxis = landedAxis
                                } else {
                                    safeLandX = baseFrog.startX
                                    safeLandY = baseFrog.startY
                                    finalAxis = baseFrog.axisIndex
                                }
                            }
                            baseFrog.copy(
                                axisIndex = finalAxis,
                                targetAxisIndex = finalAxis,
                                normX = safeLandX,
                                normY = safeLandY,
                                startX = safeLandX,
                                startY = safeLandY,
                                targetX = safeLandX,
                                targetY = safeLandY,
                                mode = StreamFrogMode.IDLE_GRASS,
                                actionProgress = 0f,
                                idleTimerSec = 1.0f + random.nextFloat() * 1.8f,
                                wantsToExitToBank = false,
                                launchedFromWater = false,
                            ) to false
                        }
                    }
                } else {
                    baseFrog.copy(
                        normX = nx,
                        normY = ny,
                        actionProgress = nextProg,
                    ) to hitWaterAtFrame17
                }
            }

            StreamFrogMode.FALLING_INTO_WATER -> {
                val nextProg = (baseFrog.actionProgress + dt / FALL_INTO_WATER_DURATION_SEC).coerceAtMost(1f)
                val eased = nextProg * nextProg
                val nx = baseFrog.startX + (baseFrog.targetX - baseFrog.startX) * eased
                val ny = baseFrog.startY + (baseFrog.targetY - baseFrog.startY) * eased
                if (nextProg >= 1f) {
                    val landedAxis = baseFrog.targetAxisIndex.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
                    val landedY = StreamMeadowGeometry.axisNormY(landedAxis)
                    startNextSwimStroke(
                        frog = baseFrog.copy(
                            axisIndex = landedAxis,
                            targetAxisIndex = landedAxis,
                            normX = baseFrog.targetX,
                            normY = landedY,
                            mode = StreamFrogMode.SWIMMING,
                            actionProgress = 0f,
                            wantsToExitToBank = false,
                            launchedFromWater = false,
                        ),
                        otherFrogs = otherFrogs,
                        allowShoreCrossing = allowShoreCrossing,
                        random = random,
                        bankSide = bankSide,
                    ).first to true
                } else {
                    baseFrog.copy(
                        normX = nx,
                        normY = ny,
                        actionProgress = nextProg,
                    ) to false
                }
            }

            StreamFrogMode.HOPPING_TO_BANK -> {
                // Uses Jump.png: submerged lower half cut until frame 10 (2x5), then emerges smoothly onto the bank!
                val prevProg = baseFrog.actionProgress
                val nextProg = (prevProg + (dt * speedMult) / BANK_EXIT_HOP_DURATION_SEC).coerceAtMost(1f)
                val airT = FrogCanvasController.airborneProgress(nextProg)
                val nx = baseFrog.startX + (baseFrog.targetX - baseFrog.startX) * airT
                val ny = baseFrog.startY + (baseFrog.targetY - baseFrog.startY) * airT
                val brokeWaterAtFrame10 = prevProg < FrogCanvasController.WATER_EMERGE_PROGRESS &&
                    nextProg >= FrogCanvasController.WATER_EMERGE_PROGRESS
                if (nextProg >= 1f) {
                    val landedAxis = baseFrog.targetAxisIndex.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
                    val landedY = StreamMeadowGeometry.axisNormY(landedAxis)
                    baseFrog.copy(
                        axisIndex = landedAxis,
                        targetAxisIndex = landedAxis,
                        normX = baseFrog.targetX,
                        normY = landedY,
                        startX = baseFrog.targetX,
                        startY = landedY,
                        targetX = baseFrog.targetX,
                        targetY = landedY,
                        mode = StreamFrogMode.IDLE_GRASS,
                        actionProgress = 0f,
                        idleTimerSec = 1.1f + random.nextFloat() * 1.5f,
                        wantsToExitToBank = false,
                        launchedFromWater = false,
                    ) to false
                } else {
                    baseFrog.copy(
                        normX = nx,
                        normY = ny,
                        actionProgress = nextProg,
                    ) to brokeWaterAtFrame10
                }
            }

            StreamFrogMode.SWIMMING -> {
                val nextPhase = (baseFrog.swimPhase + dt * 4.8f * speedMult) % (PI.toFloat() * 2f)
                val swimLegDur = if (baseFrog.lilyTargetX != null) {
                    baseFrog.lilyHopDurationSec.takeIf { it > 0.15f } ?: 0.78f
                } else {
                    SWIM_LEG_DURATION_SEC
                }
                val nextProg = (baseFrog.actionProgress + (dt * speedMult) / swimLegDur).safeCoerceIn(0f, 1f)
                val eased = nextProg + 0.04f * sin(nextProg * PI.toFloat() * 2f)
                val clampedEased = eased.safeCoerceIn(0f, 1f)
                val nx = (baseFrog.startX + (baseFrog.targetX - baseFrog.startX) * clampedEased).safeCoerceIn(0.04f, 0.96f)
                val ny = (baseFrog.startY + (baseFrog.targetY - baseFrog.startY) * clampedEased)
                    .safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
                if (nextProg >= 1f) {
                    val reachedAxis = baseFrog.targetAxisIndex.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
                    val reachedY = ny
                    val lilyDestX = baseFrog.lilyTargetX
                    val lilyDestY = baseFrog.lilyTargetY
                    if (lilyDestX != null && lilyDestY != null) {
                        val arrivedFrog = baseFrog.copy(
                            axisIndex = reachedAxis,
                            targetAxisIndex = reachedAxis,
                            normX = nx,
                            normY = reachedY,
                            swimPhase = nextPhase,
                            actionProgress = 0f,
                        )
                        val nextToLily = startNextLilyHopLeg(
                            frog = arrivedFrog,
                            finalX = lilyDestX,
                            finalY = lilyDestY,
                            fromWater = true,
                            aspectRatio = aspectRatio,
                            bankSide = bankSide,
                        )
                        nextToLily to (nextToLily.mode == StreamFrogMode.HOPPING_TO_LILY)
                    } else {
                        val (nextSwimOrHop, exitedWithSplash) = startNextSwimStroke(
                            frog = baseFrog.copy(
                                axisIndex = reachedAxis,
                                targetAxisIndex = reachedAxis,
                                normX = nx,
                                normY = StreamMeadowGeometry.axisNormY(reachedAxis),
                                swimPhase = nextPhase,
                                actionProgress = 0f,
                            ),
                            otherFrogs = otherFrogs,
                            allowShoreCrossing = allowShoreCrossing,
                            random = random,
                            bankSide = bankSide,
                        )
                        nextSwimOrHop to exitedWithSplash
                    }
                } else {
                    val approxAxis = StreamMeadowGeometry.nearestAxisForY(ny)
                    baseFrog.copy(
                        axisIndex = approxAxis,
                        normX = nx,
                        normY = ny,
                        actionProgress = nextProg,
                        swimPhase = nextPhase,
                    ) to false
                }
            }
        }
    }

    /** Computes minimum elliptical visual clearance ratio against all [otherFrogs] (both current & target positions). */
    private fun minClearanceToOthers(
        x: Float,
        y: Float,
        axisIndex: Int,
        isLarge: Boolean,
        otherFrogs: List<StreamFrog>,
        includeTargets: Boolean = true,
    ): Float {
        if (otherFrogs.isEmpty()) return Float.MAX_VALUE
        var minRatio = Float.MAX_VALUE
        for (other in otherFrogs) {
            val rCur = StreamMeadowGeometry.frogSeparationRatio(
                xA = x,
                yA = y,
                axisA = axisIndex,
                largeA = isLarge,
                xB = other.normX,
                yB = other.normY,
                axisB = other.axisIndex,
                largeB = other.isLarge,
            )
            if (rCur < minRatio) minRatio = rCur
            if (includeTargets && other.mode != StreamFrogMode.IDLE_GRASS && other.mode != StreamFrogMode.ON_LILY_PAD) {
                val rTgt = StreamMeadowGeometry.frogSeparationRatio(
                    xA = x,
                    yA = y,
                    axisA = axisIndex,
                    largeA = isLarge,
                    xB = other.targetX,
                    yB = other.targetY,
                    axisB = other.targetAxisIndex,
                    largeB = other.isLarge,
                )
                if (rTgt < minRatio) minRatio = rTgt
            }
        }
        return minRatio
    }

    /**
     * Finds a non-overlapping `(axisIndex, normX, normY)` spawn slot strictly inside
     * `StreamBitmapTerrainMask` (`SAFE_GRASS` for grass frogs, `SAFE_WATER` for swimmers),
     * maintaining minimum separation between frogs.
     */
    private fun findConflictFreeSpawnSlot(
        preferredAxis: Int,
        placeInWater: Boolean,
        preferLeftBank: Boolean,
        isLarge: Boolean,
        placedFrogs: List<StreamFrog>,
        random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Triple<Int, Float, Float> {
        val preferredY = StreamMeadowGeometry.axisNormY(preferredAxis.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1))
        val targetLeftBank = bankSide.isLeftBank

        if (StreamBitmapTerrainMask.isInitialized) {
            val primaryPool = if (placeInWater) {
                StreamBitmapTerrainMask.safeWaterPoints(bankSide)
            } else {
                StreamBitmapTerrainMask.safeGrassPoints(onLeftBank = targetLeftBank, bankSide = bankSide)
                    .ifEmpty { StreamBitmapTerrainMask.safeGrassPoints(onLeftBank = null, bankSide = bankSide) }
            }
            val secondaryPool = if (placeInWater) {
                emptyList()
            } else {
                StreamBitmapTerrainMask.safeGrassPoints(onLeftBank = !targetLeftBank, bankSide = bankSide)
            }

            fun pickFromPool(
                pool: List<StreamBitmapTerrainMask.GridPoint>,
                wrongSidePenalty: Float,
            ): Pair<Triple<Int, Float, Float>, Float>? {
                if (pool.isEmpty()) return null
                var bestClear: Triple<Int, Float, Float>? = null
                var bestClearScore = -Float.MAX_VALUE
                var bestFallback: Triple<Int, Float, Float>? = null
                var bestFallbackRatio = -1f

                fun scanWithStride(stride: Int, offset: Int) {
                    var idx = offset
                    while (idx < pool.size) {
                        val pt = pool[idx]
                        val candX = pt.normX
                        val candY = pt.normY
                        val candAxis = StreamMeadowGeometry.nearestAxisForY(candY)
                        if (!placeInWater) {
                            if (!StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                                    normX = candX,
                                    normY = candY,
                                    axisIndex = candAxis,
                                    isLarge = isLarge,
                                    requiredLeftBank = pt.onLeftBank,
                                    aspectRatio = aspectRatio,
                                    bankSide = bankSide,
                                )
                            ) {
                                idx += stride
                                continue
                            }
                        }

                        val ratio = minClearanceToOthers(candX, candY, candAxis, isLarge, placedFrogs, includeTargets = false)
                        if (ratio > bestFallbackRatio) {
                            bestFallbackRatio = ratio
                            bestFallback = Triple(candAxis, candX, candY)
                        }
                        if (ratio >= 1.08f) {
                            val yPenalty = abs(candY - preferredY) * 3.8f
                            val score = minOf(ratio, 2.2f) - yPenalty - wrongSidePenalty + random.nextFloat() * 0.20f
                            if (score > bestClearScore) {
                                bestClearScore = score
                                bestClear = Triple(candAxis, candX, candY)
                            }
                        }
                        idx += stride
                    }
                }

                // Stride-sample up to ~200 evenly spread points; fall back to full scan if narrow
                val stride = (pool.size / 200).coerceAtLeast(1)
                val offset = if (stride > 1) random.nextInt(stride) else 0
                scanWithStride(stride, offset)
                if (bestClear == null && bestFallback == null && stride > 1) {
                    scanWithStride(1, 0)
                }

                return when {
                    bestClear != null -> bestClear to bestClearScore
                    bestFallback != null -> bestFallback to (bestFallbackRatio - 10f - wrongSidePenalty)
                    else -> null
                }
            }

            val p1 = pickFromPool(primaryPool, wrongSidePenalty = 0f)
            val p2 = if (p1 == null || p1.second < -5f) {
                pickFromPool(secondaryPool, wrongSidePenalty = 1.4f)
            } else {
                null
            }
            val chosen = when {
                p1 != null && p2 != null -> if (p1.second >= p2.second) p1.first else p2.first
                p1 != null -> p1.first
                p2 != null -> p2.first
                else -> null
            }
            if (chosen != null) return chosen
        }

        // Fallback when mask has not been decoded yet (e.g., JVM unit tests or before Compose supplies Context)
        val candidateAxes = (0 until StreamMeadowGeometry.AXIS_COUNT)
            .sortedBy { abs(it - preferredAxis) }

        var bestClear: Triple<Int, Float, Float>? = null // (axis, x, score)
        var bestFallbackAxis = preferredAxis.safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
        val fallbackY = StreamMeadowGeometry.axisNormY(bestFallbackAxis)
        var bestFallbackX = if (placeInWater) {
            StreamMeadowGeometry.riverCenterAt(fallbackY, bankSide)
        } else {
            val (fbMin, fbMax) = if (targetLeftBank) {
                StreamMeadowGeometry.leftBankSafeRange(fallbackY, bestFallbackAxis, isLarge, aspectRatio, bankSide)
            } else {
                StreamMeadowGeometry.rightBankSafeRange(fallbackY, bestFallbackAxis, isLarge, aspectRatio, bankSide)
            }
            (fbMin + fbMax) * 0.5f
        }
        var bestFallbackMinRatio = -1f

        for (axis in candidateAxes) {
            val y = StreamMeadowGeometry.axisNormY(axis)
            val (leftBank, rightBank) = StreamMeadowGeometry.riverBoundsAt(y, bankSide)
            val candidatesX = mutableListOf<Float>()

            if (placeInWater) {
                val center = (leftBank + rightBank) * 0.5f
                val minW = (leftBank + 0.036f).coerceAtMost(center)
                val maxW = (rightBank - 0.036f).coerceAtLeast(center)
                val samples = 7
                for (s in 0..samples) {
                    candidatesX += (minW + (maxW - minW) * (s.toFloat() / samples)).safeCoerceIn(minW, maxW)
                }
            } else {
                val range = if (targetLeftBank) {
                    StreamMeadowGeometry.leftBankSafeRangeOrNull(y, axis, isLarge, aspectRatio, minRequiredWidth = 0.008f, bankSide = bankSide)
                } else {
                    StreamMeadowGeometry.rightBankSafeRangeOrNull(y, axis, isLarge, aspectRatio, minRequiredWidth = 0.008f, bankSide = bankSide)
                }
                if (range != null) {
                    val sMin = range.start
                    val sMax = range.endInclusive
                    val samples = 8
                    for (s in 0..samples) {
                        val sampleX = (sMin + (sMax - sMin) * (s.toFloat() / samples)).safeCoerceIn(sMin, sMax)
                        if (StreamMeadowGeometry.isOnSafeGrassBank(sampleX, y, targetLeftBank, axis, isLarge, aspectRatio, bankSide)) {
                            candidatesX += sampleX
                        }
                    }
                }
            }

            for (cx in candidatesX) {
                val minRatio = minClearanceToOthers(cx, y, axis, isLarge, placedFrogs, includeTargets = false)
                if (minRatio > bestFallbackMinRatio) {
                    bestFallbackMinRatio = minRatio
                    bestFallbackAxis = axis
                    bestFallbackX = cx
                }
                if (minRatio >= 1.08f) {
                    val axisPenalty = abs(axis - preferredAxis) * 0.35f
                    val score = minOf(minRatio, 2.4f) - axisPenalty + random.nextFloat() * 0.15f
                    if (bestClear == null || score > bestClear.third) {
                        bestClear = Triple(axis, cx, score)
                    }
                }
            }
        }

        return if (bestClear != null) {
            Triple(bestClear.first, bestClear.second, StreamMeadowGeometry.axisNormY(bestClear.first))
        } else {
            Triple(bestFallbackAxis, bestFallbackX, StreamMeadowGeometry.axisNormY(bestFallbackAxis))
        }
    }

    /**
     * Routes a frog toward a target lily pad `(finalX, finalY)` following realistic short-hop water physics:
     * - Already in water (`fromWater == true`): SWIMS smoothly until close to the lily pad, then performs
     *   ONE short emerge hop directly onto the lily pad (never hopping water-to-water).
     * - On the riverbank (`fromWater == false`):
     *   - If inland away from the shoreline, hops cleanly on grass to the nearest bank edge first.
     *   - From the nearest bank edge, takes ONE short plunge hop right into the nearest water edge beside
     *     the bank (`targetIsWater = true`, `SUBMERGING_INTO_WATER`), then immediately switches to `SWIMMING`!
     */
    private fun startNextLilyHopLeg(
        frog: StreamFrog,
        finalX: Float,
        finalY: Float,
        fromWater: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): StreamFrog {
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val dx = finalX - frog.normX
        val dy = finalY - frog.normY
        val totalDistH = hypot(dx * safeAspect, dy)
        val curScale = StreamMeadowGeometry.axisDepthScale(frog.axisIndex)
        val sizeBoost = if (frog.isLarge) 1.12f else 1.0f
        val maxWaterToLilyLeapH = (0.165f * sizeBoost * curScale).safeCoerceIn(0.115f, 0.21f)
        val maxPlungeLeapH = (0.175f * sizeBoost * curScale).safeCoerceIn(0.145f, 0.215f)

        // Case 1: Already in water -> short emerge hop if adjacent to lily pad, else SWIM closer
        if (fromWater) {
            if (totalDistH <= maxWaterToLilyLeapH) {
                val legAxis = StreamMeadowGeometry.nearestAxisForY(finalY)
                val avgScale = (curScale + StreamMeadowGeometry.axisDepthScale(legAxis)) * 0.5f
                val peakY = (totalDistH * 0.48f).safeCoerceIn(0.034f * avgScale, 0.095f * avgScale)
                val legDuration = (0.38f + (totalDistH / 0.22f).safeCoerceIn(0f, 1f) * 0.16f).safeCoerceIn(0.38f, 0.54f)
                return frog.copy(
                    startX = frog.normX,
                    startY = frog.normY,
                    targetX = finalX,
                    targetY = finalY,
                    targetAxisIndex = legAxis,
                    mode = StreamFrogMode.HOPPING_TO_LILY,
                    facingRight = if (abs(finalX - frog.normX) > 0.002f) finalX >= frog.normX else frog.facingRight,
                    actionProgress = 0f,
                    launchedFromWater = true,
                    targetIsWater = false,
                    hopPeakNormY = peakY,
                    lilyTargetX = finalX,
                    lilyTargetY = finalY,
                    lilyHopDurationSec = legDuration,
                )
            }
            return startSwimTowardLilyPad(
                frog = frog,
                finalX = finalX,
                finalY = finalY,
                aspectRatio = safeAspect,
                bankSide = bankSide,
            )
        }

        // Case 2: On riverbank & lily pad is immediately adjacent within one short hop -> jump directly onto pad
        if (totalDistH <= maxPlungeLeapH) {
            val legAxis = StreamMeadowGeometry.nearestAxisForY(finalY)
            val avgScale = (curScale + StreamMeadowGeometry.axisDepthScale(legAxis)) * 0.5f
            val peakY = (totalDistH * 0.46f).safeCoerceIn(0.034f * avgScale, 0.095f * avgScale)
            val legDuration = (0.38f + (totalDistH / 0.22f).safeCoerceIn(0f, 1f) * 0.16f).safeCoerceIn(0.38f, 0.54f)
            return frog.copy(
                startX = frog.normX,
                startY = frog.normY,
                targetX = finalX,
                targetY = finalY,
                targetAxisIndex = legAxis,
                mode = StreamFrogMode.HOPPING_TO_LILY,
                facingRight = if (abs(finalX - frog.normX) > 0.002f) finalX >= frog.normX else frog.facingRight,
                actionProgress = 0f,
                launchedFromWater = false,
                targetIsWater = false,
                hopPeakNormY = peakY,
                lilyTargetX = finalX,
                lilyTargetY = finalY,
                lilyHopDurationSec = legDuration,
            )
        }

        // Case 3: On riverbank -> compute the NEAREST water entry spot right next to the bank
        val entryY = (frog.normY + (finalY - frog.normY).safeCoerceIn(-0.050f, 0.050f)).safeCoerceIn(
            StreamMeadowGeometry.FIRST_AXIS_Y,
            StreamMeadowGeometry.LAST_AXIS_Y,
        )
        val (waterL, waterR) = StreamMeadowGeometry.riverBoundsAt(entryY, bankSide)
        val shoreX = if (bankSide.isLeftBank) waterL else waterR
        val rawNearWaterX = if (bankSide.isLeftBank) waterL + 0.040f else waterR - 0.040f
        var nearWaterX = StreamBankGeometry.safeWaterClampedX(
            rawX = rawNearWaterX,
            leftBank = waterL,
            rightBank = waterR,
            insetMargin = 0.030f,
        )
        var nearWaterY = entryY
        if (StreamBitmapTerrainMask.isInitialized &&
            !StreamBitmapTerrainMask.isSafeWater(nearWaterX, nearWaterY, bankSide)
        ) {
            StreamBitmapTerrainMask.nearestSafeWater(nearWaterX, nearWaterY, bankSide)?.let { (wx, wy) ->
                nearWaterX = wx.safeCoerceIn(0.04f, 0.96f)
                nearWaterY = wy.safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
            }
        }

        val distToNearWaterH = hypot((nearWaterX - frog.normX) * safeAspect, nearWaterY - frog.normY)

        // Subcase 3A: Inland frog far from shoreline -> take a short grass approach hop toward the nearest bank edge first
        if (distToNearWaterH > maxPlungeLeapH) {
            val stepH = (maxPlungeLeapH * 0.78f).safeCoerceIn(0.095f, 0.155f)
            val stepFrac = (stepH / distToNearWaterH.coerceAtLeast(1e-4f)).safeCoerceIn(0.25f, 0.78f)
            val shoreBankEdgeX = if (bankSide.isLeftBank) {
                (shoreX - 0.014f).safeCoerceIn(0.04f, shoreX)
            } else {
                (shoreX + 0.014f).safeCoerceIn(shoreX, 0.96f)
            }
            val rawApproachX = frog.normX + (nearWaterX - frog.normX) * stepFrac
            val approachX = if (bankSide.isLeftBank) {
                rawApproachX.safeCoerceIn(minOf(frog.normX, shoreBankEdgeX), maxOf(frog.normX, shoreBankEdgeX))
            } else {
                rawApproachX.safeCoerceIn(minOf(shoreBankEdgeX, frog.normX), maxOf(shoreBankEdgeX, frog.normX))
            }
            val approachY = (frog.normY + (nearWaterY - frog.normY) * stepFrac).safeCoerceIn(
                StreamMeadowGeometry.FIRST_AXIS_Y,
                StreamMeadowGeometry.LAST_AXIS_Y,
            )
            val approachDistH = hypot((approachX - frog.normX) * safeAspect, approachY - frog.normY)
            if (approachDistH >= 0.032f &&
                !StreamMeadowGeometry.isInWater(approachX, approachY, insetMargin = 0f, bankSide = bankSide)
            ) {
                val approachAxis = StreamMeadowGeometry.nearestAxisForY(approachY)
                val avgScale = (curScale + StreamMeadowGeometry.axisDepthScale(approachAxis)) * 0.5f
                val peakY = (approachDistH * 0.45f).safeCoerceIn(0.028f * avgScale, 0.078f * avgScale)
                val legDuration = (0.34f + (approachDistH / 0.20f).safeCoerceIn(0f, 1f) * 0.12f).safeCoerceIn(0.34f, 0.46f)
                return frog.copy(
                    startX = frog.normX,
                    startY = frog.normY,
                    targetX = approachX,
                    targetY = approachY,
                    targetAxisIndex = approachAxis,
                    mode = StreamFrogMode.HOPPING_TO_LILY,
                    facingRight = if (abs(approachX - frog.normX) > 0.002f) approachX >= frog.normX else frog.facingRight,
                    actionProgress = 0f,
                    launchedFromWater = false,
                    targetIsWater = false,
                    hopPeakNormY = peakY,
                    lilyTargetX = finalX,
                    lilyTargetY = finalY,
                    lilyHopDurationSec = legDuration,
                )
            }
        }

        // Subcase 3B: Near the shoreline -> ONE short plunge hop right into the nearest water spot, then SWIM!
        val legAxis = StreamMeadowGeometry.nearestAxisForY(nearWaterY)
        val avgScale = (curScale + StreamMeadowGeometry.axisDepthScale(legAxis)) * 0.5f
        val peakY = (distToNearWaterH * 0.42f).safeCoerceIn(0.030f * avgScale, 0.085f * avgScale)
        val legDuration = (0.36f + (distToNearWaterH / 0.22f).safeCoerceIn(0f, 1f) * 0.16f).safeCoerceIn(0.36f, 0.52f)

        return frog.copy(
            startX = frog.normX,
            startY = frog.normY,
            targetX = nearWaterX,
            targetY = nearWaterY,
            targetAxisIndex = legAxis,
            mode = StreamFrogMode.HOPPING_TO_LILY,
            facingRight = if (abs(nearWaterX - frog.normX) > 0.002f) nearWaterX >= frog.normX else frog.facingRight,
            actionProgress = 0f,
            launchedFromWater = false,
            targetIsWater = true,
            hopPeakNormY = peakY,
            lilyTargetX = finalX,
            lilyTargetY = finalY,
            lilyHopDurationSec = legDuration,
        )
    }

    /** Smooth swimming leg across open water toward the launch rim right beside `(finalX, finalY)`. */
    private fun startSwimTowardLilyPad(
        frog: StreamFrog,
        finalX: Float,
        finalY: Float,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): StreamFrog {
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val dx = finalX - frog.normX
        val dy = finalY - frog.normY
        val distH = hypot(dx * safeAspect, dy).coerceAtLeast(1e-4f)
        val curScale = StreamMeadowGeometry.axisDepthScale(frog.axisIndex)
        val sizeBoost = if (frog.isLarge) 1.12f else 1.0f
        val launchStandOffH = (0.165f * sizeBoost * curScale * 0.72f).safeCoerceIn(0.08f, 0.145f)
        val desiredTravelH = (distH - launchStandOffH).coerceAtLeast(0.04f)
        val frac = (desiredTravelH / distH).safeCoerceIn(0.15f, 0.94f)
        val swimY = (frog.normY + dy * frac).safeCoerceIn(
            StreamMeadowGeometry.FIRST_AXIS_Y,
            StreamMeadowGeometry.LAST_AXIS_Y,
        )
        val (waterL, waterR) = StreamMeadowGeometry.riverBoundsAt(swimY, bankSide)
        val swimX = StreamBankGeometry.safeWaterClampedX(
            rawX = frog.normX + dx * frac,
            leftBank = waterL,
            rightBank = waterR,
            insetMargin = 0.032f,
        )
        val legDistH = hypot((swimX - frog.normX) * safeAspect, swimY - frog.normY)
        val swimDuration = (legDistH / 0.36f).safeCoerceIn(0.32f, 1.35f)
        val swimAxis = StreamMeadowGeometry.nearestAxisForY(swimY)

        return frog.copy(
            startX = frog.normX,
            startY = frog.normY,
            targetX = swimX,
            targetY = swimY,
            targetAxisIndex = swimAxis,
            mode = StreamFrogMode.SWIMMING,
            facingRight = if (abs(swimX - frog.normX) > 0.002f) swimX >= frog.normX else frog.facingRight,
            actionProgress = 0f,
            launchedFromWater = false,
            targetIsWater = false,
            hopPeakNormY = 0f,
            lilyTargetX = finalX,
            lilyTargetY = finalY,
            lilyHopDurationSec = swimDuration,
        )
    }

    private fun startNextGrassHop(
        frog: StreamFrog,
        otherFrogs: List<StreamFrog>,
        @Suppress("UNUSED_PARAMETER") allowShoreCrossing: Boolean,
        random: Random,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): StreamFrog {
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val currentClear = minClearanceToOthers(frog.normX, frog.normY, frog.axisIndex, frog.isLarge, otherFrogs)
        val baseStepH = (GRASS_MIN_BASE_STEP_H + random.nextFloat() * (GRASS_MAX_BASE_STEP_H - GRASS_MIN_BASE_STEP_H)) *
            (if (frog.isLarge) 1.12f else 1.0f)
        val onLeftBank = bankSide.isLeftBank

        if (StreamBitmapTerrainMask.isInitialized) {
            val curScale = StreamMeadowGeometry.axisDepthScale(frog.axisIndex)
            val baseDistH = (baseStepH * curScale).safeCoerceIn(0.055f, 0.155f)
            val baseAngle = random.nextFloat() * (2.0 * PI).toFloat()
            val inwardAngle = StreamBitmapTerrainMask.bankCentroidScreen(onLeftBank, bankSide)?.let { (cx, cy) ->
                kotlin.math.atan2((cy - frog.normY).toDouble(), ((cx - frog.normX) * safeAspect).toDouble()).toFloat()
            }
            val angleOffsetsDeg = floatArrayOf(0f, 25f, -25f, 50f, -50f, 75f, -75f, 105f, -105f, 135f, -135f, 180f)
            val candidateAngles = buildList {
                for (degOffset in angleOffsetsDeg) {
                    add(baseAngle + degOffset * (PI.toFloat() / 180f))
                }
                if (inwardAngle != null) {
                    add(inwardAngle)
                    add(inwardAngle + 0.35f)
                    add(inwardAngle - 0.35f)
                }
            }
            val stepScales = floatArrayOf(1.0f, 0.78f, 0.58f, 0.42f)

            var chosen: Triple<Int, Float, Float>? = null
            var bestRatio = -1f

            outer@ for (angleRad in candidateAngles) {
                val dirX = cos(angleRad)
                val dirY = sin(angleRad)
                for (sc in stepScales) {
                    val stepH = baseDistH * sc
                    val candX = frog.normX + (dirX * stepH) / safeAspect
                    val candY = frog.normY + dirY * stepH
                    val candAxis = StreamMeadowGeometry.nearestAxisForY(candY)

                    // Validate ALL 8 trajectory samples (6 foot+belly points each) so frogs NEVER jump over sharp coves
                    val pathSafe = StreamBankGeometry.isGrassHopPathSafe(
                        startX = frog.normX,
                        startY = frog.normY,
                        targetX = candX,
                        targetY = candY,
                        samples = 8,
                    ) { px, py ->
                        val pAxis = StreamMeadowGeometry.nearestAxisForY(py)
                        StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                            normX = px,
                            normY = py,
                            axisIndex = pAxis,
                            isLarge = frog.isLarge,
                            requiredLeftBank = onLeftBank,
                            aspectRatio = safeAspect,
                            bankSide = bankSide,
                        )
                    }
                    if (!pathSafe) {
                        continue
                    }

                    val movedDistH = hypot((candX - frog.normX) * safeAspect, candY - frog.normY)
                    if (movedDistH < 0.028f && currentClear >= 1.02f) continue

                    val ratio = minClearanceToOthers(candX, candY, candAxis, frog.isLarge, otherFrogs)
                    if (ratio >= 1.06f) {
                        chosen = Triple(candAxis, candX, candY)
                        bestRatio = ratio
                        break@outer
                    } else if (ratio > bestRatio) {
                        bestRatio = ratio
                        chosen = Triple(candAxis, candX, candY)
                    }
                }
            }

            if (chosen == null || (bestRatio < 0.98f && bestRatio <= currentClear)) {
                return frog.copy(
                    mode = StreamFrogMode.IDLE_GRASS,
                    idleTimerSec = 0.65f + random.nextFloat() * 0.65f,
                    actionProgress = 0f,
                    hopPeakNormY = 0f,
                )
            }

            val (nextAxis, targetX, nextY) = chosen
            return frog.copy(
                targetAxisIndex = nextAxis,
                startX = frog.normX,
                startY = frog.normY,
                targetX = targetX,
                targetY = nextY,
                mode = StreamFrogMode.HOPPING_GRASS,
                facingRight = targetX >= frog.normX,
                actionProgress = 0f,
                hopPeakNormY = grassHopPeakNormY(baseStepH, nextAxis),
            )
        }

        val candidates = mutableListOf<Pair<Int, Float>>()
        val axisOffsets = listOf(0, -1, 1, -2, 2).shuffled(random)
        for (dAxis in axisOffsets) {
            val candAxis = (frog.axisIndex + dAxis).safeCoerceIn(0, StreamMeadowGeometry.AXIS_COUNT - 1)
            val candY = StreamMeadowGeometry.axisNormY(candAxis)
            val bankRange = if (onLeftBank) {
                StreamMeadowGeometry.leftBankSafeRangeOrNull(candY, candAxis, frog.isLarge, safeAspect, minRequiredWidth = 0.008f, bankSide = bankSide)
            } else {
                StreamMeadowGeometry.rightBankSafeRangeOrNull(candY, candAxis, frog.isLarge, safeAspect, minRequiredWidth = 0.008f, bankSide = bankSide)
            } ?: continue
            val bankMinX = bankRange.start
            val bankMaxX = bankRange.endInclusive

            val stepNormX = grassHopStepNormX(baseStepH, candAxis, safeAspect)
            val dirs = if (random.nextBoolean()) listOf(1f, -1f) else listOf(-1f, 1f)
            val scales = floatArrayOf(1.0f, 0.68f)

            for (dir in dirs) {
                for (sc in scales) {
                    val rawX = frog.normX + dir * stepNormX * sc
                    val safeX = when {
                        onLeftBank && rawX > bankMaxX ->
                            (frog.normX - abs(stepNormX * sc)).safeCoerceIn(bankMinX, bankMaxX)
                        !onLeftBank && rawX < bankMinX ->
                            (frog.normX + abs(stepNormX * sc)).safeCoerceIn(bankMinX, bankMaxX)
                        else -> rawX.safeCoerceIn(bankMinX, bankMaxX)
                    }
                    // Validate all 8 intermediate points along the hop arc so sharp cove bends are never crossed over water
                    val pathSafe = StreamBankGeometry.isGrassHopPathSafe(
                        startX = frog.normX,
                        startY = frog.normY,
                        targetX = safeX,
                        targetY = candY,
                        samples = 8,
                    ) { px, py ->
                        val pAxis = StreamMeadowGeometry.nearestAxisForY(py)
                        StreamMeadowGeometry.isOnSafeGrassBank(px, py, onLeftBank, pAxis, frog.isLarge, safeAspect, bankSide) &&
                            !StreamMeadowGeometry.isInWater(px, py, insetMargin = 0f, bankSide = bankSide)
                    }
                    if (!pathSafe) {
                        continue
                    }
                    candidates += candAxis to safeX
                }
            }
        }

        var chosen: Pair<Int, Float>? = null
        var bestRatio = -1f
        for ((candAxis, candX) in candidates) {
            val candY = StreamMeadowGeometry.axisNormY(candAxis)
            val movedDistH = hypot((candX - frog.normX) * safeAspect, candY - frog.normY)
            if (movedDistH < 0.032f && currentClear >= 1.02f) continue
            val ratio = minClearanceToOthers(candX, candY, candAxis, frog.isLarge, otherFrogs)
            if (ratio >= 1.06f && (chosen == null || random.nextFloat() < 0.35f)) {
                chosen = candAxis to candX
                bestRatio = ratio
                if (ratio >= 1.25f) break
            } else if (ratio > bestRatio) {
                bestRatio = ratio
                chosen = candAxis to candX
            }
        }

        if (chosen == null || (bestRatio < 0.98f && bestRatio <= currentClear)) {
            return frog.copy(
                mode = StreamFrogMode.IDLE_GRASS,
                idleTimerSec = 0.55f + random.nextFloat() * 0.55f,
                actionProgress = 0f,
                hopPeakNormY = 0f,
            )
        }

        val (nextAxis, targetX) = chosen
        val nextY = StreamMeadowGeometry.axisNormY(nextAxis)
        return frog.copy(
            targetAxisIndex = nextAxis,
            startX = frog.normX,
            startY = frog.normY,
            targetX = targetX,
            targetY = nextY,
            mode = StreamFrogMode.HOPPING_GRASS,
            facingRight = targetX >= frog.normX,
            actionProgress = 0f,
            hopPeakNormY = grassHopPeakNormY(baseStepH, nextAxis),
        )
    }

    private fun startNextSwimStroke(
        frog: StreamFrog,
        otherFrogs: List<StreamFrog>,
        allowShoreCrossing: Boolean,
        random: Random,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): Pair<StreamFrog, Boolean> {
        val currentY = frog.normY.coerceAtLeast(StreamMeadowGeometry.MEADOW_TOP_Y)
        val (curLeftBank, curRightBank) = StreamMeadowGeometry.riverBoundsAt(currentY, bankSide)
        val nearLeftBank = StreamMeadowGeometry.isNearLeftBankForExit(frog.normX, currentY)
        val nearRightBank = StreamMeadowGeometry.isNearRightBankForExit(frog.normX, currentY)
        val isNearBank = nearLeftBank || nearRightBank

        // Rule: A swimming frog MUST swim close to the riverbank first before jumping out onto the bank.
        if (allowShoreCrossing && isNearBank && (frog.wantsToExitToBank || random.nextFloat() < 0.42f)) {
            val useLeftBank = when {
                nearLeftBank && nearRightBank -> abs(frog.normX - curLeftBank) <= abs(frog.normX - curRightBank)
                nearLeftBank -> true
                else -> false
            }
            val exitAxes = listOf(0, -1, 1)
                .map { (frog.axisIndex + it).safeCoerceIn(1, StreamMeadowGeometry.AXIS_COUNT - 2) }
                .distinct()
            var bestExit: Pair<Int, Float>? = null
            var bestExitRatio = -1f
            for (exitAxis in exitAxes) {
                val exitY = StreamMeadowGeometry.axisNormY(exitAxis)
                val (exitLeftBank, exitRightBank) = StreamMeadowGeometry.riverBoundsAt(exitY)
                val footHalfW = StreamMeadowGeometry.frogFootHalfWidthNorm(exitAxis, frog.isLarge)
                val bankTargetX = if (useLeftBank && exitLeftBank > 0.11f) {
                    (exitLeftBank - footHalfW - 0.022f).safeCoerceIn(0.065f, (exitLeftBank - 0.020f).coerceAtLeast(0.065f))
                } else if (!useLeftBank && exitRightBank < 0.89f) {
                    (exitRightBank + footHalfW + 0.022f).safeCoerceIn((exitRightBank + 0.020f).coerceAtMost(0.935f), 0.935f)
                } else {
                    null
                }
                if (bankTargetX != null) {
                    val ratio = minClearanceToOthers(bankTargetX, exitY, exitAxis, frog.isLarge, otherFrogs)
                    if (ratio > bestExitRatio) {
                        bestExitRatio = ratio
                        bestExit = exitAxis to bankTargetX
                    }
                    if (ratio >= 1.04f) break
                }
            }
            if (bestExit != null && bestExitRatio >= 0.98f) {
                val (exitAxis, bankTargetX) = bestExit
                val exitY = StreamMeadowGeometry.axisNormY(exitAxis)
                // Leap out of the water onto the adjacent dry riverbank using Jump.png (emerges at frame 10 / 2x5)!
                return frog.copy(
                    targetAxisIndex = exitAxis,
                    startX = frog.normX,
                    startY = frog.normY,
                    targetX = bankTargetX,
                    targetY = exitY,
                    mode = StreamFrogMode.HOPPING_TO_BANK,
                    facingRight = bankTargetX >= frog.normX,
                    actionProgress = 0f,
                    wantsToExitToBank = false,
                    launchedFromWater = true,
                ) to false
            }
        }

        // If wanting to leave the stream while still away from the shore, swim close to an open shoreline spot first!
        val shouldApproachBank = allowShoreCrossing && !isNearBank && (frog.wantsToExitToBank || random.nextFloat() < 0.34f)
        if (shouldApproachBank) {
            val approachAxes = listOf(0, -1, 1, -2, 2)
                .map { (frog.axisIndex + it).safeCoerceIn(1, StreamMeadowGeometry.AXIS_COUNT - 2) }
                .distinct()
            var bestShore: Pair<Int, Float>? = null
            var bestShoreRatio = -1f
            for (candAxis in approachAxes) {
                val candY = StreamMeadowGeometry.axisNormY(candAxis)
                val (leftBank, rightBank) = StreamMeadowGeometry.riverBoundsAt(candY)
                val center = (leftBank + rightBank) * 0.5f
                val canGoLeft = leftBank > 0.11f
                val canGoRight = rightBank < 0.89f
                val preferLeft = abs(frog.normX - leftBank) <= abs(frog.normX - rightBank)
                val shoreOptions = buildList {
                    if (preferLeft && canGoLeft) add((leftBank + 0.026f).coerceAtMost(center))
                    if (canGoRight) add((rightBank - 0.026f).coerceAtLeast(center))
                    if (!preferLeft && canGoLeft) add((leftBank + 0.026f).coerceAtMost(center))
                }
                for (shoreX in shoreOptions) {
                    val ratio = minClearanceToOthers(shoreX, candY, candAxis, frog.isLarge, otherFrogs)
                    if (ratio > bestShoreRatio) {
                        bestShoreRatio = ratio
                        bestShore = candAxis to shoreX
                    }
                    if (ratio >= 1.05f) break
                }
                if (bestShoreRatio >= 1.05f) break
            }
            if (bestShore != null) {
                val (targetAxis, shoreWaterX) = bestShore
                val targetY = StreamMeadowGeometry.axisNormY(targetAxis)
                return frog.copy(
                    targetAxisIndex = targetAxis,
                    startX = frog.normX,
                    startY = frog.normY,
                    targetX = shoreWaterX,
                    targetY = targetY,
                    mode = StreamFrogMode.SWIMMING,
                    facingRight = shoreWaterX >= frog.normX,
                    actionProgress = 0f,
                    wantsToExitToBank = true,
                    launchedFromWater = false,
                ) to false
            }
        }

        // Choose a conflict-free swimming stroke strictly inside SAFE_WATER
        if (StreamBitmapTerrainMask.isInitialized) {
            val waterPool = StreamBitmapTerrainMask.safeWaterPoints(bankSide)
            if (waterPool.isNotEmpty()) {
                val stride = (waterPool.size / 90).coerceAtLeast(1)
                val offset = if (stride > 1) random.nextInt(stride) else 0
                var bestTarget: Triple<Int, Float, Float>? = null
                var bestScore = -Float.MAX_VALUE
                var idx = offset
                while (idx < waterPool.size) {
                    val pt = waterPool[idx]
                    val dist = hypot(pt.normX - frog.normX, pt.normY - frog.normY)
                    if (dist in 0.04f..0.22f) {
                        val midX = (frog.normX + pt.normX) * 0.5f
                        val midY = (frog.normY + pt.normY) * 0.5f
                        if (StreamBitmapTerrainMask.isSafeWater(midX, midY, bankSide)) {
                            val ptAxis = StreamMeadowGeometry.nearestAxisForY(pt.normY)
                            val ratio = minClearanceToOthers(pt.normX, pt.normY, ptAxis, frog.isLarge, otherFrogs)
                            val score = minOf(ratio, 1.8f) + random.nextFloat() * 0.25f
                            if (score > bestScore) {
                                bestScore = score
                                bestTarget = Triple(ptAxis, pt.normX, pt.normY)
                            }
                        }
                    }
                    idx += stride
                }
                if (bestTarget != null) {
                    val (nextAxis, targetX, nextY) = bestTarget
                    return frog.copy(
                        targetAxisIndex = nextAxis,
                        startX = frog.normX,
                        startY = frog.normY,
                        targetX = targetX,
                        targetY = nextY,
                        mode = StreamFrogMode.SWIMMING,
                        facingRight = targetX >= frog.normX,
                        actionProgress = 0f,
                        wantsToExitToBank = false,
                        launchedFromWater = false,
                    ) to false
                }
            }
        }

        val axisPool = listOf(1, -1, 0, 2, -2)
            .map { (frog.axisIndex + it).safeCoerceIn(1, StreamMeadowGeometry.AXIS_COUNT - 2) }
            .distinct()
            .shuffled(random)
        var bestSwim: Pair<Int, Float>? = null
        var bestSwimRatio = -1f
        for (candAxis in axisPool) {
            val candY = StreamMeadowGeometry.axisNormY(candAxis)
            val (leftBank, rightBank) = StreamMeadowGeometry.riverBoundsAt(candY, bankSide)
            val center = (leftBank + rightBank) * 0.5f
            val innerL = (leftBank + 0.036f).coerceAtMost(center)
            val innerR = (rightBank - 0.036f).coerceAtLeast(center)
            val samples = 5
            for (s in 0..samples) {
                val frac = (s.toFloat() + random.nextFloat() * 0.35f).safeCoerceIn(0f, samples.toFloat()) / samples
                val cx = StreamBankGeometry.safeWaterClampedX(
                    rawX = innerL + (innerR - innerL) * frac,
                    leftBank = leftBank,
                    rightBank = rightBank,
                    insetMargin = 0.036f,
                )
                if (hypot(cx - frog.normX, candY - frog.normY) < 0.03f) continue
                val ratio = minClearanceToOthers(cx, candY, candAxis, frog.isLarge, otherFrogs)
                if (ratio > bestSwimRatio) {
                    bestSwimRatio = ratio
                    bestSwim = candAxis to cx
                }
                if (ratio >= 1.15f) break
            }
            if (bestSwimRatio >= 1.15f) break
        }

        val (nextAxis, targetX) = bestSwim ?: run {
            val fallbackAxis = (frog.axisIndex + if (random.nextBoolean()) 1 else -1).safeCoerceIn(1, StreamMeadowGeometry.AXIS_COUNT - 2)
            val fallbackY = StreamMeadowGeometry.axisNormY(fallbackAxis)
            fallbackAxis to StreamMeadowGeometry.riverCenterAt(fallbackY, bankSide)
        }
        val nextY = StreamMeadowGeometry.axisNormY(nextAxis)
        return frog.copy(
            targetAxisIndex = nextAxis,
            startX = frog.normX,
            startY = frog.normY,
            targetX = targetX,
            targetY = nextY,
            mode = StreamFrogMode.SWIMMING,
            facingRight = targetX >= frog.normX,
            actionProgress = 0f,
            wantsToExitToBank = false,
            launchedFromWater = false,
        ) to false
    }

    /**
     * Continuous 2D pairwise separation pass ensuring stream frogs never visually stack on top of
     * each other (neither on grass banks, nor while swimming, nor over frogs seated on lily pads).
     * Strictly preserves each frog's habitat (grass stays on its grass bank, swimmers stay in river).
     */
    private fun resolveFrogSeparation(
        frogs: List<StreamFrog>,
        allowShoreCrossing: Boolean,
        aspectRatio: Float = TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT,
        bankSide: StreamBankSide = StreamMeadowGeometry.activeBankSide,
    ): List<StreamFrog> {
        if (frogs.size < 2) return frogs
        val out = frogs.toMutableList()
        val bankIsLeft = bankSide.isLeftBank

        fun isMovable(f: StreamFrog): Boolean =
            (f.mode == StreamFrogMode.IDLE_GRASS && f.logSlotIndex == null) ||
                (f.mode == StreamFrogMode.SWIMMING && f.lilyTargetX == null)

        fun clampToHabitat(orig: StreamFrog, nx: Float, ny: Float): StreamFrog {
            if (StreamBitmapTerrainMask.isInitialized) {
                return when (orig.mode) {
                    StreamFrogMode.IDLE_GRASS -> {
                        val candAxis = StreamMeadowGeometry.nearestAxisForY(ny)
                        val resolved = if (StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                                normX = nx,
                                normY = ny,
                                axisIndex = candAxis,
                                isLarge = orig.isLarge,
                                requiredLeftBank = bankIsLeft,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                        ) {
                            nx to ny
                        } else {
                            val snapped = StreamBitmapTerrainMask.nearestSafeGrassForFrog(
                                normX = nx,
                                normY = ny,
                                isLarge = orig.isLarge,
                                onLeftBank = bankIsLeft,
                                aspectRatio = aspectRatio,
                                bankSide = bankSide,
                            )
                            if (snapped != null && StreamBitmapTerrainMask.isFrogFootSafeOnGrass(
                                    normX = snapped.first,
                                    normY = snapped.second,
                                    axisIndex = StreamMeadowGeometry.nearestAxisForY(snapped.second),
                                    isLarge = orig.isLarge,
                                    requiredLeftBank = bankIsLeft,
                                    aspectRatio = aspectRatio,
                                    bankSide = bankSide,
                                )
                            ) {
                                snapped
                            } else {
                                orig.normX to orig.normY
                            }
                        }
                        val (cx, cy) = resolved
                        val newAxis = StreamMeadowGeometry.nearestAxisForY(cy)
                        orig.copy(
                            axisIndex = newAxis,
                            targetAxisIndex = newAxis,
                            normX = cx,
                            normY = cy,
                            startX = cx,
                            startY = cy,
                            targetX = cx,
                            targetY = cy,
                        )
                    }
                    StreamFrogMode.SWIMMING -> {
                        val resolved = if (StreamBitmapTerrainMask.isSafeWater(nx, ny, bankSide)) {
                            nx to ny
                        } else {
                            StreamBitmapTerrainMask.nearestSafeWater(nx, ny, bankSide) ?: (orig.normX to orig.normY)
                        }
                        val (cx, cy) = resolved
                        val dx = cx - orig.normX
                        val dy = cy - orig.normY
                        val newAxis = StreamMeadowGeometry.nearestAxisForY(cy)
                        val rawTx = orig.targetX + dx
                        val rawTy = orig.targetY + dy
                        val safeTarget = if (StreamBitmapTerrainMask.isSafeWater(rawTx, rawTy, bankSide)) {
                            rawTx to rawTy
                        } else {
                            StreamBitmapTerrainMask.nearestSafeWater(rawTx, rawTy, bankSide) ?: (cx to cy)
                        }
                        val rawSx = orig.startX + dx
                        val rawSy = orig.startY + dy
                        val safeStart = if (StreamBitmapTerrainMask.isSafeWater(rawSx, rawSy, bankSide)) {
                            rawSx to rawSy
                        } else {
                            cx to cy
                        }
                        orig.copy(
                            axisIndex = newAxis,
                            targetAxisIndex = StreamMeadowGeometry.nearestAxisForY(safeTarget.second),
                            normX = cx,
                            normY = cy,
                            startX = safeStart.first,
                            startY = safeStart.second,
                            targetX = safeTarget.first,
                            targetY = safeTarget.second,
                        )
                    }
                    else -> orig
                }
            }

            val clampedY = ny.safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
            val newAxis = StreamMeadowGeometry.nearestAxisForY(clampedY)
            val (leftBank, rightBank) = StreamMeadowGeometry.riverBoundsAt(clampedY, bankSide)
            val clampedX = when (orig.mode) {
                StreamFrogMode.SWIMMING ->
                    StreamBankGeometry.safeWaterClampedX(nx, leftBank, rightBank, insetMargin = 0.026f)
                StreamFrogMode.IDLE_GRASS -> {
                    val safeRange = if (bankIsLeft) {
                        StreamMeadowGeometry.leftBankSafeRangeOrNull(clampedY, newAxis, orig.isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)
                    } else {
                        StreamMeadowGeometry.rightBankSafeRangeOrNull(clampedY, newAxis, orig.isLarge, aspectRatio, minRequiredWidth = 0f, bankSide = bankSide)
                    }
                    if (safeRange == null) {
                        return orig
                    }
                    nx.safeCoerceIn(safeRange)
                }
                else -> nx.safeCoerceIn(0.085f, 0.905f)
            }
            val dx = clampedX - orig.normX
            val dy = clampedY - orig.normY
            return if (orig.mode == StreamFrogMode.IDLE_GRASS) {
                orig.copy(
                    axisIndex = newAxis,
                    targetAxisIndex = newAxis,
                    normX = clampedX,
                    normY = clampedY,
                    startX = clampedX,
                    startY = clampedY,
                    targetX = clampedX,
                    targetY = clampedY,
                )
            } else {
                // Keep swimming trajectory smoothly shifted by the same separation offset
                val shiftedStartX = (orig.startX + dx).safeCoerceIn(0.06f, 0.94f)
                val shiftedStartY = (orig.startY + dy).safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
                val targetY = (orig.targetY + dy).safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
                val (tLeft, tRight) = StreamMeadowGeometry.riverBoundsAt(targetY, bankSide)
                val shiftedTargetX = StreamBankGeometry.safeWaterClampedX(orig.targetX + dx, tLeft, tRight, insetMargin = 0.026f)
                orig.copy(
                    axisIndex = newAxis,
                    targetAxisIndex = StreamMeadowGeometry.nearestAxisForY(targetY),
                    normX = clampedX,
                    normY = clampedY,
                    startX = shiftedStartX,
                    startY = shiftedStartY,
                    targetX = shiftedTargetX,
                    targetY = targetY,
                )
            }
        }

        repeat(4) {
            for (i in 0 until out.size - 1) {
                for (j in i + 1 until out.size) {
                    val a = out[i]
                    val b = out[j]
                    val moveA = isMovable(a)
                    val moveB = isMovable(b)
                    if (!moveA && !moveB) continue

                    val reqX = (StreamMeadowGeometry.frogVisualHalfWidthNorm(a.axisIndex, a.isLarge, aspectRatio) +
                        StreamMeadowGeometry.frogVisualHalfWidthNorm(b.axisIndex, b.isLarge, aspectRatio)) * 0.94f
                    val reqY = (StreamMeadowGeometry.frogVisualHalfHeightNorm(a.axisIndex, a.isLarge) +
                        StreamMeadowGeometry.frogVisualHalfHeightNorm(b.axisIndex, b.isLarge)) * 0.94f
                    val rawDx = b.normX - a.normX
                    val rawDy = b.normY - a.normY
                    val nx = rawDx / reqX.coerceAtLeast(0.01f)
                    val ny = rawDy / reqY.coerceAtLeast(0.01f)
                    val dist = hypot(nx, ny)
                    if (dist >= 1.0f) continue

                    val overlap = (1.02f - dist).coerceAtLeast(0.01f)
                    val dirX: Float
                    val dirY: Float
                    if (dist < 0.001f) {
                        dirX = if ((a.uid + b.uid) % 2L == 0L) 0.55f else -0.55f
                        dirY = 0.83f
                    } else {
                        dirX = nx / dist
                        dirY = ny / dist
                    }

                    // Bias push vertically when horizontal room is tight (narrow lower grass banks OR narrow upper river)
                    val narrowSpanBias = when {
                        a.mode == StreamFrogMode.IDLE_GRASS && b.mode == StreamFrogMode.IDLE_GRASS -> {
                            val (lb, rb) = StreamMeadowGeometry.riverBoundsAt((a.normY + b.normY) * 0.5f)
                            val span = if (a.normX < (lb + rb) * 0.5f) lb - 0.065f else 0.935f - rb
                            if (span < reqX * 1.45f) 1.55f else 1.0f
                        }
                        a.mode == StreamFrogMode.SWIMMING || b.mode == StreamFrogMode.SWIMMING -> {
                            val (lb, rb) = StreamMeadowGeometry.riverBoundsAt((a.normY + b.normY) * 0.5f)
                            val riverSpan = rb - lb
                            if (riverSpan < reqX * 1.55f) 1.50f else 1.0f
                        }
                        else -> 1.0f
                    }

                    val pushX = dirX * overlap * reqX
                    val pushY = (if (abs(dirY) < 0.25f && narrowSpanBias > 1f) (if (a.uid < b.uid) 0.85f else -0.85f) else dirY) *
                        overlap * reqY * narrowSpanBias

                    if (moveA && moveB) {
                        out[i] = clampToHabitat(a, a.normX - pushX * 0.52f, a.normY - pushY * 0.52f)
                        out[j] = clampToHabitat(b, b.normX + pushX * 0.52f, b.normY + pushY * 0.52f)
                    } else if (moveA) {
                        out[i] = clampToHabitat(a, a.normX - pushX * 1.02f, a.normY - pushY * 1.02f)
                    } else {
                        out[j] = clampToHabitat(b, b.normX + pushX * 1.02f, b.normY + pushY * 1.02f)
                    }
                }
            }
        }
        return out
    }
}
