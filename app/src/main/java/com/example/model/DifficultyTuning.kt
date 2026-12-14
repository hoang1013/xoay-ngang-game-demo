package com.example.model

/**
 * Central pedagogical tuning profile driving all gameplay mechanics across the 3 parent difficulty modes:
 * - [ParentDifficultyMode.GENTLE]: Toddlers 1.5–2.5 yrs (slow, forgiving, counting dots, no tree death)
 * - [ParentDifficultyMode.DEFAULT]: Preschoolers 2.5–5 yrs (balanced 16-level LD-1 curve)
 * - [ParentDifficultyMode.SUPER]: Pre-primary / Primary 5+ yrs (mental math up to 50, precision & speed challenges)
 */
data class DifficultyTuning(
    val mode: ParentDifficultyMode,
    val maxNumbersOnMeadow: Int,
    val gentleWaveMinNumbers: Int? = null,
    val gentleWaveMaxNumbers: Int? = null,
    val forceNumberRangeMax: Int? = null,
    val allowReverseOrFilterRules: Boolean,
    val allowMathExpressions: Boolean,
    val superMathStartLevel: Int? = null,
    val superMathRatioMin: Float = 0f,
    val superMathRatioMax: Float = 0f,
    val alwaysShowCountingDots: Boolean,
    val hintDelaySec: Float?,
    val treeMouthDropRadius: Float,
    val softRejectWrongNumber: Boolean,
    val minHiddenHealthFloor: Float,
    val bugSpeedMultiplier: Float,
    val bugSizeMultiplier: Float,
    val singleTapShoosAllPests: Boolean,
    val pestDamageMultiplier: Float,
    val maxSimultaneousEcoThreatsLv10Plus: Int,
    val tamingShowGhostLetters: Boolean,
    val tamingGhostLetterAlpha: Float,
    val tamingShowWordHeader: Boolean,
    val tamingDecoyLetterCount: Int,
    val speechMatchThreshold: Float,
    val squirrelDuelNumberCount: Int,
    val squirrelDuelSearchSpeedMultiplier: Float,
    val frogDuelFakeDecoyBees: Boolean,
    val allowRainMelodyClouds: Boolean = true,
    val numberTokenScaleMultiplier: Float = 1.0f,
) {
    /** Upper number bound for SUPER mental-math expansion by tree level (20 -> 30 -> 50). */
    fun superExpandedRangeMaxForLevel(treeLevel: Int): Int? {
        if (superMathStartLevel == null || treeLevel < superMathStartLevel) return null
        return when {
            treeLevel >= 12 -> 50
            treeLevel >= 8 -> 30
            else -> 20
        }
    }

    /**
     * Maximum simultaneous number tokens allowed on the meadow for [treeLevel]:
     * - GENTLE Lv 1..11 (including Lv 7 staggered 1..10): max 5 numbers on grass at once.
     * - GENTLE Lv 12..16: max 6 numbers on grass at once to prevent screen crowding.
     * - DEFAULT / SUPER: [maxNumbersOnMeadow].
     */
    fun maxNumbersOnMeadowForLevel(treeLevel: Int): Int = when {
        mode == ParentDifficultyMode.GENTLE && treeLevel >= 12 -> 6
        else -> maxNumbersOnMeadow
    }

    /** Allowed depth lanes for dropped NUMBER tokens in this difficulty mode. */
    fun allowedNumberLanes(): List<DepthLane> = if (mode == ParentDifficultyMode.GENTLE) {
        MeadowLanePlacer.GENTLE_NUMBER_LANES
    } else {
        DepthLane.entries
    }
}

object DifficultyTuningCatalog {

    val GENTLE = DifficultyTuning(
        mode = ParentDifficultyMode.GENTLE,
        maxNumbersOnMeadow = 5,
        gentleWaveMinNumbers = 3,
        gentleWaveMaxNumbers = 6,
        forceNumberRangeMax = 10,
        allowReverseOrFilterRules = false,
        allowMathExpressions = false,
        superMathStartLevel = null,
        superMathRatioMin = 0f,
        superMathRatioMax = 0f,
        alwaysShowCountingDots = false,
        hintDelaySec = 2.0f,
        treeMouthDropRadius = 0.28f,
        softRejectWrongNumber = true,
        minHiddenHealthFloor = 35f,
        bugSpeedMultiplier = 0.60f,
        bugSizeMultiplier = 1.15f,
        singleTapShoosAllPests = true,
        pestDamageMultiplier = 0.45f,
        maxSimultaneousEcoThreatsLv10Plus = 1,
        tamingShowGhostLetters = true,
        tamingGhostLetterAlpha = 0.56f,
        tamingShowWordHeader = true,
        tamingDecoyLetterCount = 0,
        speechMatchThreshold = 0.45f,
        squirrelDuelNumberCount = 5,
        squirrelDuelSearchSpeedMultiplier = 0.65f,
        frogDuelFakeDecoyBees = false,
        allowRainMelodyClouds = false,
        numberTokenScaleMultiplier = MeadowLanePlacer.GENTLE_NUMBER_SCALE,
    )

    val DEFAULT = DifficultyTuning(
        mode = ParentDifficultyMode.DEFAULT,
        maxNumbersOnMeadow = FrogDuelRules.MAX_GROUND_NUMBERS,
        gentleWaveMinNumbers = null,
        gentleWaveMaxNumbers = null,
        forceNumberRangeMax = null,
        allowReverseOrFilterRules = true,
        allowMathExpressions = true,
        superMathStartLevel = null,
        superMathRatioMin = 0f,
        superMathRatioMax = 0f,
        alwaysShowCountingDots = false,
        hintDelaySec = 7.0f,
        treeMouthDropRadius = 0.19f,
        softRejectWrongNumber = false,
        minHiddenHealthFloor = EcosystemEngine.MIN_HIDDEN_HEALTH,
        bugSpeedMultiplier = 1.00f,
        bugSizeMultiplier = 1.00f,
        singleTapShoosAllPests = false,
        pestDamageMultiplier = 1.00f,
        maxSimultaneousEcoThreatsLv10Plus = 1,
        tamingShowGhostLetters = true,
        tamingGhostLetterAlpha = 0.28f,
        tamingShowWordHeader = true,
        tamingDecoyLetterCount = 0,
        speechMatchThreshold = 0.65f,
        squirrelDuelNumberCount = SquirrelEngine.DUEL_TARGET_MEADOW_NUMBERS,
        squirrelDuelSearchSpeedMultiplier = 1.35f,
        frogDuelFakeDecoyBees = false,
        allowRainMelodyClouds = true,
        numberTokenScaleMultiplier = 1.0f,
    )

    val SUPER = DifficultyTuning(
        mode = ParentDifficultyMode.SUPER,
        maxNumbersOnMeadow = FrogDuelRules.MAX_GROUND_NUMBERS,
        gentleWaveMinNumbers = null,
        gentleWaveMaxNumbers = null,
        forceNumberRangeMax = null,
        allowReverseOrFilterRules = true,
        allowMathExpressions = true,
        superMathStartLevel = 4,
        superMathRatioMin = 0.40f,
        superMathRatioMax = 0.70f,
        alwaysShowCountingDots = false,
        hintDelaySec = null,
        treeMouthDropRadius = 0.15f,
        softRejectWrongNumber = false,
        minHiddenHealthFloor = EcosystemEngine.MIN_HIDDEN_HEALTH,
        bugSpeedMultiplier = 1.35f,
        bugSizeMultiplier = 1.00f,
        singleTapShoosAllPests = false,
        pestDamageMultiplier = 1.50f,
        maxSimultaneousEcoThreatsLv10Plus = 2,
        tamingShowGhostLetters = false,
        tamingGhostLetterAlpha = 0f,
        tamingShowWordHeader = false,
        tamingDecoyLetterCount = 3,
        speechMatchThreshold = 0.80f,
        squirrelDuelNumberCount = 7,
        squirrelDuelSearchSpeedMultiplier = 1.60f,
        frogDuelFakeDecoyBees = true,
        allowRainMelodyClouds = true,
        numberTokenScaleMultiplier = 1.0f,
    )

    fun forMode(mode: ParentDifficultyMode): DifficultyTuning = when (mode) {
        ParentDifficultyMode.GENTLE -> GENTLE
        ParentDifficultyMode.DEFAULT -> DEFAULT
        ParentDifficultyMode.SUPER -> SUPER
    }
}

val ParentDifficultyMode.tuning: DifficultyTuning
    get() = DifficultyTuningCatalog.forMode(this)
