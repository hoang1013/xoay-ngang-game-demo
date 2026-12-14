package com.example.model

import kotlin.random.Random

data class PlannedWaveNumber(
    val value: Int,
    val displayLabel: String? = null,
    val showCountingDots: Boolean = false,
)

data class PlannedNumberWave(
    val entries: List<PlannedWaveNumber>,
    val feedRule: FeedRuleMode = FeedRuleMode.ASCENDING,
    val nextSequentialCursor: Int = 1,
)

data class SwattedDropResolution(
    val droppedNumber: Int,
    val nextSequentialCursor: Int,
    val updatedRemainingBugs: List<ActiveBug>,
    val displayLabel: String? = null,
    val showCountingDots: Boolean = false,
)

data class FeedValidationResult(
    val accepted: Boolean,
    val expectedValue: Int? = null,
    val isWrongParity: Boolean = false,
)

/**
 * Pedagogical 16-Level Lesson Wave Planner for Knowledge Tree (`CENTRAL_MEADOW`).
 *
 * Maps every tree level (1..16) to its exact [LevelLessonSpec]:
 * - Lv 1 (0 XP): 3 consecutive numbers in 1..10 (e.g., 1-2-3, 4-5-6, 7-8-9, 8-9-10)
 * - Lv 2 (100 XP): 6 consecutive numbers in 1..10 (e.g., 1..6, 5..10)
 * - Lv 3 (260 XP): 10 consecutive numbers 1..10
 * - Lv 4 (500 XP): 6 gapped/non-consecutive unique numbers in 1..10
 * - Lv 5 (700 XP): 6..8 sequential numbers in 6..15
 * - Lv 6 (950 XP): 8..10 sequential numbers in 1..20 (11..20 group or mixed window)
 * - Lv 7 (1250 XP): 6..8 skip-by-2 numbers (even 2,4.. or odd 1,3..)
 * - Lv 8 (1600 XP): 7..8 fully random unique numbers in 1..20
 * - Lv 9 (2000 XP): 50% Ascending / 50% Descending (Reverse Rule: largest first)
 * - Lv 10 (2450 XP): 1..20 combined with visual addition within 10 (expression card in Default/Super,
 *   or regular number + counting dots in Gentle mode)
 * - Lv 11 (2950 XP): Step patterns (+2, +3, +5, e.g., 5, 10, 15, 20)
 * - Lv 12 (3500 XP): Even-Only or Odd-Only filter in 1..20 (tree mouth displays filter hint)
 * - Lv 13 (4200 XP): Numbers & add/subtract expressions within 20
 * - Lv 14..16 (5000 / 5900 / 7000 XP): Rotating mixed synthesis (asc, desc, even/odd, arithmetic)
 */
object NumberWavePlanner {

    fun isSequentialStage(stage: TreeStage): Boolean =
        stage == TreeStage.SEEDLING || stage == TreeStage.SAPLING

    fun maxNumberForStage(stage: TreeStage): Int = 10

    /**
     * Plans a complete lesson wave strictly respecting [LevelLessonSpec.maxNumbersPerWave]
     * and the active level's pedagogical rule.
     */
    fun planLessonWave(
        treeLevel: Int,
        waveIndex: Int = 0,
        parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
        usedOnScreen: Set<Int> = emptySet(),
        nextSequentialStart: Int = 1,
        maxAllowed: Int = FrogDuelRules.MAX_ACTIVE_BUGS_ON_SCREEN,
        random: Random = Random.Default,
    ): PlannedNumberWave {
        val tuning = DifficultyTuningCatalog.forMode(parentMode)
        val lesson = TreeGeometryHelper.lessonForLevel(treeLevel)
        val modeMaxCap = maxAllowed.coerceAtMost(tuning.maxNumbersOnMeadow)

        // GENTLE (1.5–2.5 yrs): locked to range 1..10, ascending only, no expressions/even-odd/countdown, counting dots on
        if (!tuning.allowReverseOrFilterRules && !tuning.allowMathExpressions && tuning.forceNumberRangeMax != null) {
            val baseWave = planGentleWave(
                level = lesson.level,
                rangeMax = tuning.forceNumberRangeMax,
                waveIndex = waveIndex,
                usedOnScreen = usedOnScreen,
                maxAllowed = maxAllowed,
                random = random,
            )
            return baseWave.copy(
                entries = baseWave.entries.map { entry ->
                    entry.copy(
                        displayLabel = null,
                        showCountingDots = tuning.alwaysShowCountingDots && entry.value in 1..10,
                    )
                },
                feedRule = FeedRuleMode.ASCENDING,
            )
        }

        val cap = modeMaxCap.coerceAtMost(lesson.maxNumbersPerWave).coerceAtLeast(0)
        if (cap <= 0) {
            return PlannedNumberWave(emptyList(), FeedRuleMode.ASCENDING, nextSequentialStart)
        }
        val minCount = lesson.minNumbersPerWave.coerceAtMost(cap)
        val targetCount = if (minCount < cap) random.nextInt(minCount, cap + 1) else cap
        val superRangeMax = tuning.superExpandedRangeMaxForLevel(lesson.level)
        val effectiveRange = if (superRangeMax != null && superRangeMax > lesson.numberRange.last) {
            1..superRangeMax
        } else {
            lesson.numberRange
        }

        val baseWave = when (lesson.waveRule) {
            WaveRule.CONSECUTIVE_ASC -> planConsecutiveWave(
                range = effectiveRange,
                count = targetCount,
                waveIndex = waveIndex,
                usedOnScreen = usedOnScreen,
                nextSequentialStart = nextSequentialStart,
                level = lesson.level,
            )

            WaveRule.GAPPED_ASC -> planGappedWave(
                range = effectiveRange,
                count = targetCount,
                usedOnScreen = usedOnScreen,
                random = random,
            )

            WaveRule.SKIP_COUNT_2 -> planSkipByTwoWave(
                range = effectiveRange,
                count = targetCount,
                waveIndex = waveIndex,
                usedOnScreen = usedOnScreen,
            )

            WaveRule.RANDOM_ASC -> planRandomUniqueWave(
                range = effectiveRange,
                count = targetCount,
                usedOnScreen = usedOnScreen,
                feedRule = FeedRuleMode.ASCENDING,
                random = random,
            )

            WaveRule.ALTERNATING_ASC_DESC -> {
                val descending = (waveIndex % 2) == 1
                val window = if (superRangeMax != null && superRangeMax > 20) {
                    1..superRangeMax
                } else {
                    if ((waveIndex / 2) % 2 == 0) 1..10 else 11..20
                }
                val pool = window.filter { it !in usedOnScreen }
                val picked = if (pool.size >= targetCount) {
                    pool.shuffled(random).take(targetCount)
                } else {
                    (effectiveRange.filter { it !in usedOnScreen }).shuffled(random).take(targetCount)
                }
                val sorted = if (descending) picked.sortedDescending() else picked.sorted()
                PlannedNumberWave(
                    entries = sorted.map { PlannedWaveNumber(value = it) },
                    feedRule = if (descending) FeedRuleMode.DESCENDING else FeedRuleMode.ASCENDING,
                    nextSequentialCursor = nextSequentialStart,
                )
            }

            WaveRule.VISUAL_ADDITION_10 -> planVisualAddition10Wave(
                range = effectiveRange,
                count = targetCount,
                parentMode = parentMode,
                usedOnScreen = usedOnScreen,
                random = random,
            )

            WaveRule.STEP_PATTERN -> planStepPatternWave(
                range = effectiveRange,
                count = targetCount,
                waveIndex = waveIndex,
                usedOnScreen = usedOnScreen,
            )

            WaveRule.EVEN_OR_ODD_FILTER -> planEvenOrOddWave(
                range = effectiveRange,
                count = targetCount,
                waveIndex = waveIndex,
                usedOnScreen = usedOnScreen,
                random = random,
            )

            WaveRule.ARITHMETIC_20 -> planArithmetic20Wave(
                range = effectiveRange,
                count = targetCount,
                parentMode = parentMode,
                usedOnScreen = usedOnScreen,
                feedRule = FeedRuleMode.ASCENDING,
                random = random,
            )

            WaveRule.MIXED_SYNTHESIS -> {
                when (waveIndex.mod(4)) {
                    0 -> planArithmetic20Wave(
                        range = effectiveRange,
                        count = targetCount,
                        parentMode = parentMode,
                        usedOnScreen = usedOnScreen,
                        feedRule = FeedRuleMode.ASCENDING,
                        random = random,
                    )
                    1 -> planRandomUniqueWave(
                        range = effectiveRange,
                        count = targetCount,
                        usedOnScreen = usedOnScreen,
                        feedRule = FeedRuleMode.DESCENDING,
                        random = random,
                    )
                    2 -> planEvenOrOddWave(
                        range = effectiveRange,
                        count = targetCount,
                        waveIndex = waveIndex,
                        usedOnScreen = usedOnScreen,
                        random = random,
                    )
                    else -> planArithmetic20Wave(
                        range = effectiveRange,
                        count = targetCount,
                        parentMode = parentMode,
                        usedOnScreen = usedOnScreen,
                        feedRule = FeedRuleMode.DESCENDING,
                        random = random,
                    )
                }
            }
        }

        // SUPER (5+ yrs): from Lv 4+, 40%..70% of wave numbers become mental addition/subtraction expressions
        return if (superRangeMax != null && tuning.superMathRatioMin > 0f && baseWave.entries.isNotEmpty()) {
            applySuperMentalMathExpressions(
                wave = baseWave,
                rangeMax = superRangeMax,
                ratioMin = tuning.superMathRatioMin,
                ratioMax = tuning.superMathRatioMax,
                random = random,
            )
        } else {
            baseWave
        }
    }

    /**
     * Evaluates whether feeding [tokenValue] into the Knowledge Tree satisfies the active [feedRule]
     * given all numbers currently on the meadow ([groundNumberValues]).
     */
    fun evaluateTreeFeed(
        tokenValue: Int,
        groundNumberValues: List<Int>,
        feedRule: FeedRuleMode,
    ): FeedValidationResult {
        if (groundNumberValues.isEmpty()) {
            return FeedValidationResult(accepted = true, expectedValue = tokenValue)
        }
        return when (feedRule) {
            FeedRuleMode.ASCENDING -> {
                val expected = groundNumberValues.minOrNull() ?: tokenValue
                FeedValidationResult(
                    accepted = tokenValue <= expected,
                    expectedValue = expected,
                )
            }
            FeedRuleMode.DESCENDING -> {
                val expected = groundNumberValues.maxOrNull() ?: tokenValue
                FeedValidationResult(
                    accepted = tokenValue >= expected,
                    expectedValue = expected,
                )
            }
            FeedRuleMode.EVEN_ONLY -> {
                val evens = groundNumberValues.filter { it % 2 == 0 }
                if (tokenValue % 2 != 0) {
                    FeedValidationResult(
                        accepted = false,
                        expectedValue = evens.minOrNull(),
                        isWrongParity = true,
                    )
                } else {
                    val expected = evens.minOrNull() ?: tokenValue
                    FeedValidationResult(
                        accepted = tokenValue <= expected,
                        expectedValue = expected,
                    )
                }
            }
            FeedRuleMode.ODD_ONLY -> {
                val odds = groundNumberValues.filter { it % 2 != 0 }
                if (tokenValue % 2 == 0) {
                    FeedValidationResult(
                        accepted = false,
                        expectedValue = odds.minOrNull(),
                        isWrongParity = true,
                    )
                } else {
                    val expected = odds.minOrNull() ?: tokenValue
                    FeedValidationResult(
                        accepted = tokenValue <= expected,
                        expectedValue = expected,
                    )
                }
            }
        }
    }

    /**
     * Returns the single next valid number token on the meadow for [feedRule] (used by Gentle Hint
     * and the Tamed Squirrel helper so both obey ascending, descending, and even/odd filters).
     */
    fun nextValidTargetToken(
        tokens: List<DroppedToken>,
        feedRule: FeedRuleMode,
    ): DroppedToken? {
        val numbers = tokens.filter { it.isNumber }
        if (numbers.isEmpty()) return null
        return when (feedRule) {
            FeedRuleMode.ASCENDING -> numbers.minByOrNull { it.numberValue }
            FeedRuleMode.DESCENDING -> numbers.maxByOrNull { it.numberValue }
            FeedRuleMode.EVEN_ONLY -> numbers.filter { it.numberValue % 2 == 0 }.minByOrNull { it.numberValue }
            FeedRuleMode.ODD_ONLY -> numbers.filter { it.numberValue % 2 != 0 }.minByOrNull { it.numberValue }
        }
    }

    fun hasAnyValidNumberForRule(
        tokens: List<DroppedToken>,
        feedRule: FeedRuleMode,
    ): Boolean = nextValidTargetToken(tokens, feedRule) != null

    /**
     * Resolves a swatted bug drop for the active lesson level.
     * - For Lv 1–3 (`CONSECUTIVE_ASC`), guarantees consecutive bugs drop in strict ascending order
     *   no matter which bug the child swats first, while syncing remaining wave bugs with no duplicates.
     * - For Lv 4–16, drops the bug's planned number, [ActiveBug.displayLabel], and [ActiveBug.showCountingDots].
     */
    fun resolveLessonSwattedDrop(
        treeLevel: Int,
        swattedBug: ActiveBug,
        remainingBugs: List<ActiveBug>,
        groundNumbers: Set<Int>,
        nextSequentialStart: Int,
        parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    ): SwattedDropResolution {
        val tuning = DifficultyTuningCatalog.forMode(parentMode)
        val lesson = TreeGeometryHelper.lessonForLevel(treeLevel)
        val rangeMax = tuning.forceNumberRangeMax
            ?: tuning.superExpandedRangeMaxForLevel(lesson.level)
            ?: lesson.numberRange.last
        val effectiveRange = 1..rangeMax

        val useOrderedSequentialDrop = (parentMode == ParentDifficultyMode.GENTLE && lesson.level <= 7) ||
            (parentMode != ParentDifficultyMode.GENTLE && lesson.level <= 3 && lesson.waveRule == WaveRule.CONSECUTIVE_ASC)

        if (useOrderedSequentialDrop) {
            val waveNumbers = (remainingBugs.filter { it.isWaveBug }.map { it.assignedNumber } + swattedBug.assignedNumber)
                .distinct()
                .sorted()
            val candidate = waveNumbers.firstOrNull { it !in groundNumbers } ?: swattedBug.assignedNumber
            val leftover = waveNumbers.filter { it != candidate }
            var idx = 0
            val synced = remainingBugs.map { bug ->
                if (!bug.isWaveBug) {
                    bug
                } else {
                    val assigned = leftover.getOrElse(idx) { bug.assignedNumber }
                    idx++
                    bug.copy(assignedNumber = assigned, spotCount = assigned.coerceIn(1, 6))
                }
            }
            val nextCursor = if (candidate >= effectiveRange.last) effectiveRange.first else candidate + 1
            return SwattedDropResolution(
                droppedNumber = candidate,
                nextSequentialCursor = nextCursor,
                updatedRemainingBugs = synced,
                displayLabel = if (tuning.allowMathExpressions) swattedBug.displayLabel else null,
                showCountingDots = swattedBug.showCountingDots || (tuning.alwaysShowCountingDots && candidate in 1..10),
            )
        }

        val used = groundNumbers.toMutableSet()
        val rawNum = swattedBug.assignedNumber
        val dropNum = if (rawNum !in used) {
            rawNum
        } else {
            effectiveRange.firstOrNull { it !in used } ?: rawNum
        }
        val showDots = swattedBug.showCountingDots || (tuning.alwaysShowCountingDots && dropNum in 1..10)
        return SwattedDropResolution(
            droppedNumber = dropNum,
            nextSequentialCursor = nextSequentialStart,
            updatedRemainingBugs = remainingBugs,
            displayLabel = if (tuning.allowMathExpressions && dropNum == rawNum) swattedBug.displayLabel else null,
            showCountingDots = showDots,
        )
    }

    /**
     * Backwards-compatible wave number planner used by reward drops and existing unit tests.
     */
    fun planWaveNumbers(
        stage: TreeStage,
        desiredCount: Int,
        usedOnScreen: Set<Int>,
        nextSequentialStart: Int,
        random: Random = Random.Default,
    ): List<Int> {
        if (desiredCount <= 0) return emptyList()
        val maxNum = maxNumberForStage(stage)
        val availableCount = (1..maxNum).count { it !in usedOnScreen }
        val count = desiredCount.coerceAtMost(availableCount)
        if (count <= 0) return emptyList()

        return if (isSequentialStage(stage)) {
            val start = ((nextSequentialStart - 1).mod(maxNum)) + 1
            val picked = mutableListOf<Int>()
            var cursor = start
            var guard = 0
            while (picked.size < count && guard < maxNum * 2) {
                if (cursor !in usedOnScreen && cursor !in picked) {
                    picked += cursor
                }
                cursor = (cursor % maxNum) + 1
                guard++
            }
            picked
        } else {
            (1..maxNum)
                .filter { it !in usedOnScreen }
                .shuffled(random)
                .take(count)
        }
    }

    /**
     * Backwards-compatible swatted-drop resolver preserved for existing unit tests.
     */
    fun resolveSwattedDrop(
        stage: TreeStage,
        swattedBug: ActiveBug,
        remainingBugs: List<ActiveBug>,
        groundNumbers: Set<Int>,
        nextSequentialStart: Int,
    ): SwattedDropResolution {
        val maxNum = maxNumberForStage(stage)
        if (isSequentialStage(stage)) {
            val start = ((nextSequentialStart - 1).mod(maxNum)) + 1
            var dropNum = start
            var guard = 0
            while (dropNum in groundNumbers && guard < maxNum) {
                dropNum = (dropNum % maxNum) + 1
                guard++
            }

            val blocked = groundNumbers + dropNum
            val reassigned = mutableListOf<Int>()
            var nextCur = (dropNum % maxNum) + 1
            val waveRemainingCount = remainingBugs.count { it.isWaveBug }
            var assignGuard = 0
            while (reassigned.size < waveRemainingCount && assignGuard < maxNum * 2) {
                if (nextCur !in blocked && nextCur !in reassigned) {
                    reassigned += nextCur
                }
                nextCur = (nextCur % maxNum) + 1
                assignGuard++
            }

            var idx = 0
            val syncedBugs = remainingBugs.map { bug ->
                if (!bug.isWaveBug) {
                    bug
                } else {
                    val assigned = reassigned.getOrElse(idx) {
                        ((dropNum + idx) % maxNum) + 1
                    }
                    idx++
                    bug.copy(assignedNumber = assigned, spotCount = assigned.coerceIn(1, 6))
                }
            }

            return SwattedDropResolution(
                droppedNumber = dropNum,
                nextSequentialCursor = (dropNum % maxNum) + 1,
                updatedRemainingBugs = syncedBugs,
            )
        }

        val used = groundNumbers.toMutableSet()
        val dropNum = if (swattedBug.assignedNumber in 1..maxNum && swattedBug.assignedNumber !in used) {
            swattedBug.assignedNumber
        } else {
            (1..maxNum).firstOrNull { it !in used } ?: swattedBug.assignedNumber.coerceIn(1, maxNum)
        }

        return SwattedDropResolution(
            droppedNumber = dropNum,
            nextSequentialCursor = nextSequentialStart,
            updatedRemainingBugs = remainingBugs,
        )
    }

    // ---- Internal per-rule generators ----

    private fun planConsecutiveWave(
        range: IntRange,
        count: Int,
        waveIndex: Int,
        usedOnScreen: Set<Int>,
        nextSequentialStart: Int,
        level: Int,
    ): PlannedNumberWave {
        val span = (range.last - range.first + 1).coerceAtLeast(1)
        val clampedCount = count.coerceAtMost(span)

        val windowStart = when (level) {
            1 -> {
                // Lv 1: 3 consecutive numbers cycling cleanly across 1..10: 1-2-3, 4-5-6, 7-8-9, 8-9-10
                val presets = listOf(1, 4, 7, 8)
                presets[waveIndex.mod(presets.size)]
            }
            2 -> {
                // Lv 2: 6 consecutive numbers in 1..10: 1..6, 5..10, 2..7, 4..9
                val presets = listOf(1, 5, 2, 4)
                presets[waveIndex.mod(presets.size)]
            }
            3 -> 1 // Lv 3: Full 1..10
            5 -> {
                // Lv 5: 6..15 window
                val maxStart = (range.last - clampedCount + 1).coerceAtLeast(range.first)
                val offset = (waveIndex * 2) % ((maxStart - range.first) + 1)
                range.first + offset
            }
            6 -> {
                // Lv 6: 1..20, alternating 11..20 group & mixed windows
                val presets = listOf(11, 6, 11, 1)
                presets[waveIndex.mod(presets.size)].coerceAtMost((range.last - clampedCount + 1).coerceAtLeast(range.first))
            }
            else -> {
                val maxStart = (range.last - clampedCount + 1).coerceAtLeast(range.first)
                nextSequentialStart.coerceIn(range.first, maxStart)
            }
        }

        val picked = mutableListOf<Int>()
        for (v in windowStart..range.last) {
            if (picked.size >= clampedCount) break
            if (v !in usedOnScreen) picked += v
        }
        if (picked.size < clampedCount) {
            for (v in range) {
                if (picked.size >= clampedCount) break
                if (v !in usedOnScreen && v !in picked) picked += v
            }
        }
        val sorted = picked.sorted()
        val nextCursor = sorted.lastOrNull()?.let { if (it >= range.last) range.first else it + 1 } ?: range.first
        return PlannedNumberWave(
            entries = sorted.map { PlannedWaveNumber(value = it) },
            feedRule = FeedRuleMode.ASCENDING,
            nextSequentialCursor = nextCursor,
        )
    }

    /**
     * Gentle Mode (`1.5–2.5 yrs`) Lv 1..16 wave curriculum strictly within `1..rangeMax` (1..10):
     * - Lv 1: 1..5, 3 consecutive (`1-2-3`, `2-3-4`, `3-4-5`)
     * - Lv 2: 1..5, 4 consecutive (`1-2-3-4`, `2-3-4-5`)
     * - Lv 3: 1..5, full 5 consecutive (`1..5`)
     * - Lv 4: 6..10, 4–5 consecutive (`6..9`, `7..10`, `6..10`)
     * - Lv 5: 1..10, 5 consecutive bridging `5-6` (`3..7`, `4..8`, `2..6`, `5..9`)
     * - Lv 6: 1..10, 5–6 consecutive
     * - Lv 7: 1..10 full 10-number sequence (bugs drop staggered with max 5 simultaneously on grass)
     * - Lv 8–11: 1..10, 5–6 unique gapped random numbers (mixed parity, no fixed step/even-odd pattern)
     * - Lv 12–16: 1..10, 5–6 unique full random mix
     */
    private fun planGentleWave(
        level: Int,
        rangeMax: Int,
        waveIndex: Int,
        usedOnScreen: Set<Int>,
        maxAllowed: Int,
        random: Random,
    ): PlannedNumberWave {
        if (maxAllowed <= 0) {
            return PlannedNumberWave(emptyList(), FeedRuleMode.ASCENDING, 1)
        }
        val fullRange = 1..rangeMax.coerceAtLeast(10)

        fun consecutiveFromWindow(window: IntRange, count: Int, preferredStart: Int): PlannedNumberWave {
            val clampedCount = count.coerceAtMost(maxAllowed).coerceAtMost(window.last - window.first + 1)
            val maxStart = (window.last - clampedCount + 1).coerceAtLeast(window.first)
            val start = preferredStart.coerceIn(window.first, maxStart)
            val picked = mutableListOf<Int>()
            for (v in start..window.last) {
                if (picked.size >= clampedCount) break
                if (v !in usedOnScreen) picked += v
            }
            if (picked.size < clampedCount) {
                for (v in window) {
                    if (picked.size >= clampedCount) break
                    if (v !in usedOnScreen && v !in picked) picked += v
                }
            }
            if (picked.size < clampedCount) {
                for (v in fullRange) {
                    if (picked.size >= clampedCount) break
                    if (v !in usedOnScreen && v !in picked) picked += v
                }
            }
            val sorted = picked.sorted()
            val nextCursor = sorted.lastOrNull()?.let { if (it >= window.last) window.first else it + 1 } ?: window.first
            return PlannedNumberWave(
                entries = sorted.map { PlannedWaveNumber(value = it) },
                feedRule = FeedRuleMode.ASCENDING,
                nextSequentialCursor = nextCursor,
            )
        }

        return when (level) {
            1 -> {
                val starts = listOf(1, 2, 3)
                consecutiveFromWindow(1..5, count = 3, preferredStart = starts[waveIndex.mod(starts.size)])
            }
            2 -> {
                val starts = listOf(1, 2)
                consecutiveFromWindow(1..5, count = 4, preferredStart = starts[waveIndex.mod(starts.size)])
            }
            3 -> consecutiveFromWindow(1..5, count = 5, preferredStart = 1)
            4 -> {
                val (start, count) = when (waveIndex.mod(3)) {
                    0 -> 6 to 4
                    1 -> 7 to 4
                    else -> 6 to 5
                }
                consecutiveFromWindow(6..10, count = count, preferredStart = start)
            }
            5 -> {
                val bridgeStarts = listOf(3, 4, 2, 5)
                consecutiveFromWindow(fullRange, count = 5, preferredStart = bridgeStarts[waveIndex.mod(bridgeStarts.size)])
            }
            6 -> {
                val count = if (waveIndex % 2 == 0) 5 else 6
                val presets = if (count == 5) listOf(1, 4, 2, 6) else listOf(1, 3, 5, 2)
                consecutiveFromWindow(fullRange, count = count, preferredStart = presets[waveIndex.mod(presets.size)])
            }
            7 -> {
                val picked = fullRange.filter { it !in usedOnScreen }.take(maxAllowed.coerceAtMost(fullRange.last))
                PlannedNumberWave(
                    entries = picked.map { PlannedWaveNumber(value = it) },
                    feedRule = FeedRuleMode.ASCENDING,
                    nextSequentialCursor = 1,
                )
            }
            in 8..11 -> {
                val count = random.nextInt(5, 7).coerceAtMost(maxAllowed)
                planGentleGappedNoParityWave(
                    range = fullRange,
                    count = count,
                    usedOnScreen = usedOnScreen,
                    random = random,
                )
            }
            else -> {
                val count = random.nextInt(5, 7).coerceAtMost(maxAllowed)
                val picked = fullRange.filter { it !in usedOnScreen }.shuffled(random).take(count)
                PlannedNumberWave(
                    entries = picked.map { PlannedWaveNumber(value = it) },
                    feedRule = FeedRuleMode.ASCENDING,
                    nextSequentialCursor = 1,
                )
            }
        }
    }

    private fun planGentleGappedNoParityWave(
        range: IntRange,
        count: Int,
        usedOnScreen: Set<Int>,
        random: Random,
    ): PlannedNumberWave {
        val available = range.filter { it !in usedOnScreen }
        val clampedCount = count.coerceAtMost(available.size)
        if (clampedCount <= 0) {
            return PlannedNumberWave(emptyList(), FeedRuleMode.ASCENDING, range.first)
        }
        fun score(candidate: List<Int>): Int {
            val diffs = candidate.zipWithNext().map { (a, b) -> b - a }
            val gaps = diffs.count { it > 1 }
            val hasMixedParity = candidate.any { it % 2 == 0 } && candidate.any { it % 2 == 1 }
            val hasVariedSteps = diffs.distinct().size >= 2
            var s = 0
            if (hasMixedParity) s += 100
            if (hasVariedSteps) s += 50
            if (gaps >= 2) s += 30
            return s + gaps
        }
        var best = available.shuffled(random).take(clampedCount).sorted()
        var bestScore = score(best)
        repeat(24) {
            val candidate = available.shuffled(random).take(clampedCount).sorted()
            val candidateScore = score(candidate)
            if (candidateScore > bestScore) {
                best = candidate
                bestScore = candidateScore
            }
            if (bestScore >= 182) return@repeat
        }
        return PlannedNumberWave(
            entries = best.map { PlannedWaveNumber(value = it) },
            feedRule = FeedRuleMode.ASCENDING,
            nextSequentialCursor = range.first,
        )
    }

    private fun planGappedWave(
        range: IntRange,
        count: Int,
        usedOnScreen: Set<Int>,
        random: Random,
    ): PlannedNumberWave {
        val available = range.filter { it !in usedOnScreen }
        val clampedCount = count.coerceAtMost(available.size)
        if (clampedCount <= 0) {
            return PlannedNumberWave(emptyList(), FeedRuleMode.ASCENDING, range.first)
        }
        // Guarantee non-consecutive gapped set (at least 2 gaps when range allows)
        var best = available.shuffled(random).take(clampedCount).sorted()
        repeat(8) {
            val candidate = available.shuffled(random).take(clampedCount).sorted()
            val gaps = candidate.zipWithNext().count { (a, b) -> b - a > 1 }
            if (gaps >= 2) {
                best = candidate
                return@repeat
            }
            if (gaps > best.zipWithNext().count { (a, b) -> b - a > 1 }) {
                best = candidate
            }
        }
        return PlannedNumberWave(
            entries = best.map { PlannedWaveNumber(value = it) },
            feedRule = FeedRuleMode.ASCENDING,
            nextSequentialCursor = range.first,
        )
    }

    private fun planSkipByTwoWave(
        range: IntRange,
        count: Int,
        waveIndex: Int,
        usedOnScreen: Set<Int>,
    ): PlannedNumberWave {
        val startOdd = (waveIndex % 2) == 1
        val startVal = if (startOdd) {
            if (range.first % 2 == 1) range.first else range.first + 1
        } else {
            if (range.first % 2 == 0) range.first else range.first + 1
        }
        val picked = mutableListOf<Int>()
        var cur = startVal
        while (cur <= range.last && picked.size < count) {
            if (cur !in usedOnScreen) picked += cur
            cur += 2
        }
        return PlannedNumberWave(
            entries = picked.map { PlannedWaveNumber(value = it) },
            feedRule = FeedRuleMode.ASCENDING,
            nextSequentialCursor = 1,
        )
    }

    private fun planRandomUniqueWave(
        range: IntRange,
        count: Int,
        usedOnScreen: Set<Int>,
        feedRule: FeedRuleMode,
        random: Random,
    ): PlannedNumberWave {
        val picked = range.filter { it !in usedOnScreen }.shuffled(random).take(count)
        return PlannedNumberWave(
            entries = picked.map { PlannedWaveNumber(value = it) },
            feedRule = feedRule,
            nextSequentialCursor = 1,
        )
    }

    private fun planVisualAddition10Wave(
        range: IntRange,
        count: Int,
        parentMode: ParentDifficultyMode,
        usedOnScreen: Set<Int>,
        random: Random,
    ): PlannedNumberWave {
        val pool = range.filter { it !in usedOnScreen }.shuffled(random).take(count).sorted()
        val entries = pool.mapIndexed { idx, value ->
            val canExpressWithin10 = value in 2..10
            if (parentMode == ParentDifficultyMode.GENTLE) {
                PlannedWaveNumber(
                    value = value,
                    displayLabel = null,
                    showCountingDots = false,
                )
            } else if (canExpressWithin10 && idx % 2 == 0) {
                val a = random.nextInt(1, value)
                val b = value - a
                PlannedWaveNumber(
                    value = value,
                    displayLabel = "$a+$b",
                    showCountingDots = false,
                )
            } else {
                PlannedWaveNumber(
                    value = value,
                    displayLabel = null,
                    showCountingDots = false,
                )
            }
        }
        return PlannedNumberWave(
            entries = entries,
            feedRule = FeedRuleMode.ASCENDING,
            nextSequentialCursor = 1,
        )
    }

    private fun planStepPatternWave(
        range: IntRange,
        count: Int,
        waveIndex: Int,
        usedOnScreen: Set<Int>,
    ): PlannedNumberWave {
        val stepOptions = listOf(5, 3, 2)
        val step = stepOptions[waveIndex.mod(stepOptions.size)]
        val start = when (step) {
            5 -> 5
            3 -> 3
            else -> 2
        }
        val picked = mutableListOf<Int>()
        var cur = start
        while (cur <= range.last && picked.size < count) {
            if (cur !in usedOnScreen) picked += cur
            cur += step
        }
        return PlannedNumberWave(
            entries = picked.map { PlannedWaveNumber(value = it) },
            feedRule = FeedRuleMode.ASCENDING,
            nextSequentialCursor = 1,
        )
    }

    private fun planEvenOrOddWave(
        range: IntRange,
        count: Int,
        waveIndex: Int,
        usedOnScreen: Set<Int>,
        random: Random,
    ): PlannedNumberWave {
        val wantEven = (waveIndex % 2) == 0
        val feedRule = if (wantEven) FeedRuleMode.EVEN_ONLY else FeedRuleMode.ODD_ONLY
        val available = range.filter { it !in usedOnScreen }
        val matching = available.filter { if (wantEven) it % 2 == 0 else it % 2 != 0 }.shuffled(random)
        val decoys = available.filter { if (wantEven) it % 2 != 0 else it % 2 == 0 }.shuffled(random)

        val matchCount = (count - 2).coerceAtLeast(3).coerceAtMost(matching.size)
        val decoyCount = (count - matchCount).coerceAtLeast(0).coerceAtMost(decoys.size)
        val combined = (matching.take(matchCount) + decoys.take(decoyCount)).shuffled(random)
        return PlannedNumberWave(
            entries = combined.map { PlannedWaveNumber(value = it) },
            feedRule = feedRule,
            nextSequentialCursor = 1,
        )
    }

    private fun planArithmetic20Wave(
        range: IntRange,
        count: Int,
        parentMode: ParentDifficultyMode,
        usedOnScreen: Set<Int>,
        feedRule: FeedRuleMode,
        random: Random,
    ): PlannedNumberWave {
        val pool = range.filter { it !in usedOnScreen }.shuffled(random).take(count)
        val entries = pool.mapIndexed { idx, value ->
            if (parentMode == ParentDifficultyMode.GENTLE) {
                PlannedWaveNumber(
                    value = value,
                    displayLabel = null,
                    showCountingDots = false,
                )
            } else if (idx % 2 == 0 && value >= 2) {
                val expr = buildMentalMathExpression(value = value, maxResult = range.last, random = random)
                PlannedWaveNumber(value = value, displayLabel = expr)
            } else {
                PlannedWaveNumber(value = value)
            }
        }
        return PlannedNumberWave(
            entries = entries,
            feedRule = feedRule,
            nextSequentialCursor = 1,
        )
    }

    /**
     * Converts 40%–70% of wave numbers into mental addition/subtraction expressions (e.g., `3+2`, `9-4`,
     * `18+7`, `42-15`) whose exact arithmetic result equals each entry's `value`.
     */
    private fun applySuperMentalMathExpressions(
        wave: PlannedNumberWave,
        rangeMax: Int,
        ratioMin: Float,
        ratioMax: Float,
        random: Random,
    ): PlannedNumberWave {
        val entries = wave.entries
        val total = entries.size
        if (total == 0) return wave

        val eligibleIndices = entries.indices.filter { entries[it].value >= 2 }
        if (eligibleIndices.isEmpty()) return wave

        val minTarget = kotlin.math.ceil(total * ratioMin).toInt().coerceAtLeast(1).coerceAtMost(eligibleIndices.size)
        val maxTarget = kotlin.math.floor(total * ratioMax).toInt().coerceAtLeast(minTarget).coerceAtMost(eligibleIndices.size)
        val desiredExprCount = if (minTarget < maxTarget) {
            random.nextInt(minTarget, maxTarget + 1)
        } else {
            minTarget
        }

        val chosenForExpr = eligibleIndices.shuffled(random).take(desiredExprCount).toSet()
        val updated = entries.mapIndexed { idx, entry ->
            if (idx in chosenForExpr) {
                val expr = entry.displayLabel ?: buildMentalMathExpression(
                    value = entry.value,
                    maxResult = rangeMax,
                    random = random,
                )
                entry.copy(displayLabel = expr, showCountingDots = false)
            } else {
                entry.copy(displayLabel = null, showCountingDots = false)
            }
        }
        return wave.copy(entries = updated)
    }

    private fun buildMentalMathExpression(
        value: Int,
        maxResult: Int,
        random: Random,
    ): String {
        val upperLimit = maxOf(maxResult, value + 6).coerceAtMost(60)
        val canSub = value <= upperLimit - 2
        val useSub = canSub && random.nextBoolean()
        return if (useSub) {
            val maxSub = (upperLimit - value).coerceIn(1, if (value >= 15) 15 else 9)
            val b = random.nextInt(1, maxSub + 1)
            val a = value + b
            "$a-$b"
        } else {
            val minA = if (value >= 12) (value / 3).coerceAtLeast(2) else 1
            val maxA = (value - 1).coerceAtLeast(minA)
            val a = if (minA < maxA) random.nextInt(minA, maxA + 1) else minA
            val b = value - a
            "$a+$b"
        }
    }
}
