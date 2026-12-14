package com.example.model

import kotlin.math.pow
import kotlin.random.Random

/**
 * Vehicle silhouettes rendered in cute 2D flat cartoon style on Đại Lộ Tri Thức.
 */
enum class BoulevardCarType {
    SEDAN,
    MINI_BUS,
    MINI_TRUCK,
}

/**
 * Vivid, kid-friendly car color palette for the Đại Lộ Tri Thức color lesson.
 * Organized into 3 progressive pedagogical tiers:
 * - Basic (GENTLE & Lv 4–6): RED, BLUE, YELLOW, GREEN
 * - Extended (DEFAULT Lv 7+): + ORANGE, PURPLE, PINK, WHITE
 * - Advanced (SUPER): + BROWN, BLACK, GRAY
 */
enum class BoulevardCarColor(
    val nameVi: String,
    val shortNameVi: String,
    val speechLabelVi: String,
    val bodyColorHex: Long,
    val roofColorHex: Long,
    val darkOutlineHex: Long,
) {
    RED(
        nameVi = "Màu Đỏ",
        shortNameVi = "Đỏ",
        speechLabelVi = "màu đỏ",
        bodyColorHex = 0xFFEF4444,
        roofColorHex = 0xFFFCA5A5,
        darkOutlineHex = 0xFF991B1B,
    ),
    BLUE(
        nameVi = "Màu Xanh Dương",
        shortNameVi = "Xanh dương",
        speechLabelVi = "màu xanh dương",
        bodyColorHex = 0xFF3B82F6,
        roofColorHex = 0xFF93C5FD,
        darkOutlineHex = 0xFF1D4ED8,
    ),
    YELLOW(
        nameVi = "Màu Vàng",
        shortNameVi = "Vàng",
        speechLabelVi = "màu vàng",
        bodyColorHex = 0xFFFACC15,
        roofColorHex = 0xFFFEF08A,
        darkOutlineHex = 0xFFA16207,
    ),
    GREEN(
        nameVi = "Màu Xanh Lá",
        shortNameVi = "Xanh lá",
        speechLabelVi = "màu xanh lá",
        bodyColorHex = 0xFF22C55E,
        roofColorHex = 0xFF86EFAC,
        darkOutlineHex = 0xFF15803D,
    ),
    ORANGE(
        nameVi = "Màu Cam",
        shortNameVi = "Cam",
        speechLabelVi = "màu cam",
        bodyColorHex = 0xFFF97316,
        roofColorHex = 0xFFFDBA74,
        darkOutlineHex = 0xFFC2410C,
    ),
    PURPLE(
        nameVi = "Màu Tím",
        shortNameVi = "Tím",
        speechLabelVi = "màu tím",
        bodyColorHex = 0xFFA855F7,
        roofColorHex = 0xFFD8B4FE,
        darkOutlineHex = 0xFF6B21A8,
    ),
    PINK(
        nameVi = "Màu Hồng",
        shortNameVi = "Hồng",
        speechLabelVi = "màu hồng",
        bodyColorHex = 0xFFEC4899,
        roofColorHex = 0xFFF9A8D4,
        darkOutlineHex = 0xFF9D174D,
    ),
    WHITE(
        nameVi = "Màu Trắng",
        shortNameVi = "Trắng",
        speechLabelVi = "màu trắng",
        bodyColorHex = 0xFFF8FAFC,
        roofColorHex = 0xFFFFFFFF,
        darkOutlineHex = 0xFF64748B,
    ),
    BROWN(
        nameVi = "Màu Nâu",
        shortNameVi = "Nâu",
        speechLabelVi = "màu nâu",
        bodyColorHex = 0xFF8D5524,
        roofColorHex = 0xFFC68B59,
        darkOutlineHex = 0xFF4E2A0E,
    ),
    BLACK(
        nameVi = "Màu Đen",
        shortNameVi = "Đen",
        speechLabelVi = "màu đen",
        bodyColorHex = 0xFF1F2937,
        roofColorHex = 0xFF4B5563,
        darkOutlineHex = 0xFF030712,
    ),
    GRAY(
        nameVi = "Màu Xám",
        shortNameVi = "Xám",
        speechLabelVi = "màu xám",
        bodyColorHex = 0xFF94A3B8,
        roofColorHex = 0xFFCBD5E1,
        darkOutlineHex = 0xFF475569,
    ),
}

data class BoulevardCar(
    val uid: Long,
    val color: BoulevardCarColor,
    /** true = left lane driving toward viewer (horizon -> bottom); false = right lane driving away (bottom -> horizon). */
    val goingDown: Boolean,
    /** Perspective depth parameter: 0f at horizon, 1.0f near bottom edge, despawns > 1.16f or < -0.04f. */
    val depthT: Float,
    val speed: Float,
    val carStyle: Int = 0,
    val bounceSec: Float = 0f,
    val blinkLightSec: Float = 0f,
    val shakeSec: Float = 0f,
    val alreadyCountedInRound: Boolean = false,
) {
    val carType: BoulevardCarType
        get() = BoulevardCarType.entries[carStyle.mod(BoulevardCarType.entries.size)]
}

data class BoulevardCarProjection(
    val normX: Float,
    val normY: Float,
    val scale: Float,
    val zIndex: Float,
    val curveLeanDeg: Float = 0f,
)

data class BoulevardState(
    val cars: List<BoulevardCar> = emptyList(),
    val targetColor: BoulevardCarColor = BoulevardCarColor.RED,
    val requiredMatchCount: Int = 1,
    val matchedInRound: Int = 0,
    val correctStreakForSeed: Int = 0,
    val lastAwardedLetter: String? = null,
    val seedRewardBannerSec: Float = 0f,
    val lastTappedCarUid: Long? = null,
    val lastTappedColor: BoulevardCarColor? = null,
    val feedbackTimerSec: Float = 0f,
    val lastTapMatched: Boolean = false,
    val leftSpawnCooldownSec: Float = 1.4f,
    val rightSpawnCooldownSec: Float = 1.8f,
    val activeDifficultyMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
    val activeTreeLevel: Int = 4,
)

data class BoulevardTapResult(
    val nextState: BoulevardState,
    val tappedCar: BoulevardCar,
    val matchedTarget: Boolean,
    val previousTargetColor: BoulevardCarColor,
    val roundCompleted: Boolean,
    val earnedLetterSeed: Boolean,
    val xpReward: Int,
)

/**
 * Pure deterministic engine for Đại Lộ Tri Thức:
 * - Curved S-bend 2.5D perspective boulevard matching `bg_ground_boulevard_right` 1:1 from horizon (`t = 0f`) to bottom (`t = 1f`).
 * - Cars scale, track strictly inside each opposite-direction asphalt lane, and subtly lean along the road curve.
 * - Difficulty-aware color learning loop granting +10 XP per match and +1 Hạt Chữ Cái every 5 matches.
 */
object BoulevardColorEngine {
    const val HORIZON_NORM_Y: Float = 0.42f
    const val ROAD_TOP_HALF_WIDTH: Float = 0.053f
    const val ROAD_BOTTOM_HALF_WIDTH: Float = 0.333f
    const val MIN_LANE_DEPTH_GAP: Float = 0.34f
    const val MAX_CARS_PER_LANE: Int = 3
    const val XP_PER_CORRECT_CAR: Int = 10
    const val MATCHES_PER_LETTER_SEED: Int = 5

    // Topmost row of road asphalt inside bg_ground_boulevard_right.png (1248x546) so cars emerge cleanly at the crest
    private const val ROAD_TOP_T_OFFSET: Float = 0.016f

    // Exact S-curve road control points measured pixel-for-pixel from `bg_ground_boulevard_right.png` (max error < 0.0045)
    private val ROAD_KNOT_T = floatArrayOf(0.00f, 0.06f, 0.15f, 0.22f, 0.35f, 0.58f, 0.78f, 1.00f)
    private val LEFT_EDGE_KNOT_X = floatArrayOf(0.517f, 0.558f, 0.580f, 0.567f, 0.496f, 0.400f, 0.359f, 0.337f)
    private val CENTER_LINE_KNOT_X = floatArrayOf(0.573f, 0.620f, 0.665f, 0.672f, 0.640f, 0.603f, 0.617f, 0.652f)
    private val RIGHT_EDGE_KNOT_X = floatArrayOf(0.622f, 0.688f, 0.758f, 0.781f, 0.789f, 0.816f, 0.900f, 1.003f)

    private val LEFT_EDGE_TANGENTS = computeRoadHermiteTangents(ROAD_KNOT_T, LEFT_EDGE_KNOT_X)
    private val CENTER_LINE_TANGENTS = computeRoadHermiteTangents(ROAD_KNOT_T, CENTER_LINE_KNOT_X)
    private val RIGHT_EDGE_TANGENTS = computeRoadHermiteTangents(ROAD_KNOT_T, RIGHT_EDGE_KNOT_X)

    private fun computeRoadHermiteTangents(ts: FloatArray, xs: FloatArray): FloatArray {
        val n = ts.size
        val slopes = FloatArray(n - 1) { i ->
            (xs[i + 1] - xs[i]) / (ts[i + 1] - ts[i]).coerceAtLeast(1e-4f)
        }
        val m = FloatArray(n)
        m[0] = slopes[0]
        m[n - 1] = slopes[n - 2]
        for (i in 1 until n - 1) {
            val sPrev = slopes[i - 1]
            val sNext = slopes[i]
            if (sPrev * sNext <= 0f) {
                m[i] = 0f
            } else {
                val w1 = 2f * (ts[i + 1] - ts[i]) + (ts[i] - ts[i - 1])
                val w2 = (ts[i + 1] - ts[i]) + 2f * (ts[i] - ts[i - 1])
                m[i] = (w1 + w2) / (w1 / sPrev + w2 / sNext)
            }
        }
        return m
    }

    private fun evaluateRoadHermite(ts: FloatArray, xs: FloatArray, ms: FloatArray, rawT: Float): Float {
        if (rawT <= ts.first()) {
            return xs.first() + ms.first() * (rawT - ts.first())
        }
        if (rawT >= ts.last()) {
            return xs.last() + ms.last() * (rawT - ts.last())
        }
        var seg = 0
        while (seg < ts.size - 2 && rawT > ts[seg + 1]) {
            seg++
        }
        val dt = (ts[seg + 1] - ts[seg]).coerceAtLeast(1e-4f)
        val u = ((rawT - ts[seg]) / dt).coerceIn(0f, 1f)
        val u2 = u * u
        val u3 = u2 * u
        val h00 = 2f * u3 - 3f * u2 + 1f
        val h10 = u3 - 2f * u2 + u
        val h01 = -2f * u3 + 3f * u2
        val h11 = u3 - u2
        return h00 * xs[seg] + h10 * (ms[seg] * dt) + h01 * xs[seg + 1] + h11 * (ms[seg + 1] * dt)
    }

    private fun evaluateRoadDerivative(ts: FloatArray, xs: FloatArray, ms: FloatArray, rawT: Float): Float {
        val t = rawT.coerceIn(ts.first(), ts.last())
        var seg = 0
        while (seg < ts.size - 2 && t > ts[seg + 1]) {
            seg++
        }
        val dt = (ts[seg + 1] - ts[seg]).coerceAtLeast(1e-4f)
        val u = ((t - ts[seg]) / dt).coerceIn(0f, 1f)
        val u2 = u * u
        val dh00 = 6f * u2 - 6f * u
        val dh10 = 3f * u2 - 4f * u + 1f
        val dh01 = -6f * u2 + 6f * u
        val dh11 = 3f * u2 - 2f * u
        return (dh00 * xs[seg] + dh10 * (ms[seg] * dt) + dh01 * xs[seg + 1] + dh11 * (ms[seg + 1] * dt)) / dt
    }

    val BASIC_COLORS: List<BoulevardCarColor> = listOf(
        BoulevardCarColor.RED,
        BoulevardCarColor.BLUE,
        BoulevardCarColor.YELLOW,
        BoulevardCarColor.GREEN,
    )

    val EXTENDED_COLORS: List<BoulevardCarColor> = BASIC_COLORS + listOf(
        BoulevardCarColor.ORANGE,
        BoulevardCarColor.PURPLE,
        BoulevardCarColor.PINK,
        BoulevardCarColor.WHITE,
    )

    val SUPER_COLORS: List<BoulevardCarColor> = BoulevardCarColor.entries.toList()

    fun availableColorsFor(
        mode: ParentDifficultyMode,
        treeLevel: Int,
    ): List<BoulevardCarColor> = when (mode) {
        ParentDifficultyMode.GENTLE -> BASIC_COLORS
        ParentDifficultyMode.DEFAULT -> if (treeLevel <= 6) BASIC_COLORS else EXTENDED_COLORS
        ParentDifficultyMode.SUPER -> SUPER_COLORS
    }

    fun speedMultiplierFor(mode: ParentDifficultyMode): Float = when (mode) {
        ParentDifficultyMode.GENTLE -> 0.78f
        ParentDifficultyMode.DEFAULT -> 1.00f
        ParentDifficultyMode.SUPER -> 1.38f
    }

    /** Normalized X of the left asphalt curb at vertical road progression `t in [0f..1.25f]`. */
    fun roadLeftEdgeXAt(roadT: Float): Float =
        evaluateRoadHermite(ROAD_KNOT_T, LEFT_EDGE_KNOT_X, LEFT_EDGE_TANGENTS, roadT.coerceIn(0f, 1.25f))

    /** Normalized X of the white dashed center divider at vertical road progression `t in [0f..1.25f]`. */
    fun roadCenterXAt(roadT: Float): Float =
        evaluateRoadHermite(ROAD_KNOT_T, CENTER_LINE_KNOT_X, CENTER_LINE_TANGENTS, roadT.coerceIn(0f, 1.25f))

    /** Normalized X of the right asphalt curb at vertical road progression `t in [0f..1.25f]`. */
    fun roadRightEdgeXAt(roadT: Float): Float =
        evaluateRoadHermite(ROAD_KNOT_T, RIGHT_EDGE_KNOT_X, RIGHT_EDGE_TANGENTS, roadT.coerceIn(0f, 1.25f))

    fun roadHalfWidthAt(perspT: Float): Float {
        val t = perspT.coerceIn(0f, 1.25f)
        return ((roadRightEdgeXAt(t) - roadLeftEdgeXAt(t)) * 0.5f).coerceAtLeast(ROAD_TOP_HALF_WIDTH * 0.85f)
    }

    fun projectCar(car: BoulevardCar): BoulevardCarProjection {
        val clampedDepth = car.depthT.coerceIn(0f, 1.18f)
        val perspT = clampedDepth.pow(1.42f)
        val roadT = ROAD_TOP_T_OFFSET + perspT * (1f - ROAD_TOP_T_OFFSET)
        val normY = HORIZON_NORM_Y + (1.0f - HORIZON_NORM_Y) * roadT

        val leftEdge = roadLeftEdgeXAt(roadT)
        val centerLine = roadCenterXAt(roadT)
        val rightEdge = roadRightEdgeXAt(roadT)

        // Place each car cleanly in the middle of its own asphalt lane between curb and dashed divider
        val normX = if (car.goingDown) {
            leftEdge + (centerLine - leftEdge) * 0.50f
        } else {
            centerLine + (rightEdge - centerLine) * 0.50f
        }

        val laneSlope = if (car.goingDown) {
            0.5f * (
                evaluateRoadDerivative(ROAD_KNOT_T, LEFT_EDGE_KNOT_X, LEFT_EDGE_TANGENTS, roadT) +
                    evaluateRoadDerivative(ROAD_KNOT_T, CENTER_LINE_KNOT_X, CENTER_LINE_TANGENTS, roadT)
                )
        } else {
            0.5f * (
                evaluateRoadDerivative(ROAD_KNOT_T, CENTER_LINE_KNOT_X, CENTER_LINE_TANGENTS, roadT) +
                    evaluateRoadDerivative(ROAD_KNOT_T, RIGHT_EDGE_KNOT_X, RIGHT_EDGE_TANGENTS, roadT)
                )
        }
        val curveLeanDeg = (-laneSlope * 11f).coerceIn(-7.5f, 7.5f)
        val scale = (0.30f + perspT * 0.96f).coerceIn(0.28f, 1.38f)
        val zIndex = 4f + clampedDepth * 14f
        return BoulevardCarProjection(
            normX = normX,
            normY = normY,
            scale = scale,
            zIndex = zIndex,
            curveLeanDeg = curveLeanDeg,
        )
    }

    fun missionSpeechVi(state: BoulevardState): String {
        val colorShort = state.targetColor.shortNameVi
        return if (state.requiredMatchCount > 1) {
            val remaining = (state.requiredMatchCount - state.matchedInRound).coerceAtLeast(1)
            if (state.matchedInRound == 0) {
                "Bé ơi, chạm vào ${state.requiredMatchCount} ô tô màu $colorShort nào!"
            } else {
                "Bé chạm thêm $remaining ô tô màu $colorShort nữa nhé!"
            }
        } else {
            "Bé ơi, chạm vào ô tô màu $colorShort nào!"
        }
    }

    fun createInitialState(
        random: Random = Random.Default,
        startUid: Long = 900_000L,
        parentMode: ParentDifficultyMode = ParentDifficultyMode.DEFAULT,
        treeLevel: Int = 4,
    ): BoulevardState {
        val palette = availableColorsFor(parentMode, treeLevel)
        val target = BoulevardCarColor.RED
        val c1 = palette.getOrElse(1) { BoulevardCarColor.BLUE }
        val c2 = palette.getOrElse(2) { BoulevardCarColor.YELLOW }
        val c3 = palette.getOrElse(3) { BoulevardCarColor.GREEN }
        val initialCars = listOf(
            BoulevardCar(
                uid = startUid,
                color = target,
                goingDown = true,
                depthT = 0.36f,
                speed = 0.21f,
                carStyle = 0,
            ),
            BoulevardCar(
                uid = startUid + 1L,
                color = c1,
                goingDown = true,
                depthT = 0.80f,
                speed = 0.21f,
                carStyle = 1,
            ),
            BoulevardCar(
                uid = startUid + 2L,
                color = c2,
                goingDown = false,
                depthT = 0.68f,
                speed = 0.20f,
                carStyle = 2,
            ),
            BoulevardCar(
                uid = startUid + 3L,
                color = c3,
                goingDown = false,
                depthT = 0.24f,
                speed = 0.20f,
                carStyle = 0,
            ),
        )
        return BoulevardState(
            cars = initialCars,
            targetColor = target,
            requiredMatchCount = if (parentMode == ParentDifficultyMode.SUPER) 2 else 1,
            matchedInRound = 0,
            leftSpawnCooldownSec = 1.2f + random.nextFloat() * 0.6f,
            rightSpawnCooldownSec = 1.5f + random.nextFloat() * 0.6f,
            activeDifficultyMode = parentMode,
            activeTreeLevel = treeLevel,
        )
    }

    fun syncForDifficulty(
        state: BoulevardState,
        parentMode: ParentDifficultyMode,
        treeLevel: Int,
        random: Random = Random.Default,
    ): BoulevardState {
        val palette = availableColorsFor(parentMode, treeLevel)
        val validTarget = if (state.targetColor in palette) {
            state.targetColor
        } else {
            palette[random.nextInt(palette.size)]
        }
        val nextRequired = when (parentMode) {
            ParentDifficultyMode.SUPER -> state.requiredMatchCount.coerceIn(1, 2)
            else -> 1
        }
        return state.copy(
            targetColor = validTarget,
            requiredMatchCount = nextRequired,
            matchedInRound = state.matchedInRound.coerceIn(0, (nextRequired - 1).coerceAtLeast(0)),
            activeDifficultyMode = parentMode,
            activeTreeLevel = treeLevel,
        )
    }

    fun step(
        state: BoulevardState,
        dt: Float,
        nextUid: () -> Long,
        parentMode: ParentDifficultyMode = state.activeDifficultyMode,
        treeLevel: Int = state.activeTreeLevel,
        random: Random = Random.Default,
    ): BoulevardState {
        val safeDt = dt.safeCoerceIn(0f, 0.08f)
        if (safeDt <= 0f) return state

        val speedMult = speedMultiplierFor(parentMode)
        val palette = availableColorsFor(parentMode, treeLevel)
        val activeTarget = if (state.targetColor in palette) state.targetColor else palette.first()

        val moved = state.cars.mapNotNull { car ->
            val delta = car.speed * speedMult * safeDt
            val nextDepth = if (car.goingDown) {
                car.depthT + delta
            } else {
                car.depthT - delta
            }
            if (nextDepth > 1.15f || nextDepth < -0.02f) {
                null
            } else {
                car.copy(
                    depthT = nextDepth,
                    bounceSec = (car.bounceSec - safeDt).coerceAtLeast(0f),
                    blinkLightSec = (car.blinkLightSec - safeDt).coerceAtLeast(0f),
                    shakeSec = (car.shakeSec - safeDt).coerceAtLeast(0f),
                )
            }
        }.toMutableList()

        val remainingNeeded = (state.requiredMatchCount - state.matchedInRound).coerceAtLeast(1)
        val activeMatchingCars = moved.count {
            it.color == activeTarget && !it.alreadyCountedInRound && it.depthT in 0.06f..0.96f
        }
        val needsTargetSoon = activeMatchingCars < remainingNeeded

        var leftCd = (state.leftSpawnCooldownSec - safeDt).coerceAtLeast(0f)
        var rightCd = (state.rightSpawnCooldownSec - safeDt).coerceAtLeast(0f)
        if (needsTargetSoon && activeMatchingCars == 0) {
            leftCd = minOf(leftCd, 0.40f)
            rightCd = minOf(rightCd, 0.40f)
        }

        val leftCars = moved.filter { it.goingDown }
        val rightCars = moved.filter { !it.goingDown }

        val spawnDelayBase = when (parentMode) {
            ParentDifficultyMode.GENTLE -> 2.15f
            ParentDifficultyMode.DEFAULT -> 1.75f
            ParentDifficultyMode.SUPER -> 1.35f
        }

        if (leftCd <= 0f && leftCars.size < MAX_CARS_PER_LANE) {
            val clearAtHorizon = leftCars.none { it.depthT < MIN_LANE_DEPTH_GAP }
            if (clearAtHorizon) {
                val chosenColor = pickSpawnColor(
                    targetColor = activeTarget,
                    needsTarget = activeMatchingCars < remainingNeeded,
                    palette = palette,
                    existingColors = moved.map { it.color },
                    random = random,
                )
                moved += BoulevardCar(
                    uid = nextUid(),
                    color = chosenColor,
                    goingDown = true,
                    depthT = 0.02f,
                    speed = 0.18f + random.nextFloat() * 0.05f,
                    carStyle = random.nextInt(BoulevardCarType.entries.size),
                )
                leftCd = spawnDelayBase + random.nextFloat() * 0.95f
            }
        }

        val matchingAfterLeft = moved.count {
            it.color == activeTarget && !it.alreadyCountedInRound && it.depthT in 0.06f..0.96f
        }
        if (rightCd <= 0f && rightCars.size < MAX_CARS_PER_LANE) {
            val clearAtBottom = rightCars.none { it.depthT > 1.08f - MIN_LANE_DEPTH_GAP }
            if (clearAtBottom) {
                val chosenColor = pickSpawnColor(
                    targetColor = activeTarget,
                    needsTarget = matchingAfterLeft < remainingNeeded,
                    palette = palette,
                    existingColors = moved.map { it.color },
                    random = random,
                )
                moved += BoulevardCar(
                    uid = nextUid(),
                    color = chosenColor,
                    goingDown = false,
                    depthT = 1.08f,
                    speed = 0.17f + random.nextFloat() * 0.05f,
                    carStyle = random.nextInt(BoulevardCarType.entries.size),
                )
                rightCd = spawnDelayBase + 0.10f + random.nextFloat() * 0.95f
            }
        }

        val nextFeedback = (state.feedbackTimerSec - safeDt).coerceAtLeast(0f)
        val nextSeedBanner = (state.seedRewardBannerSec - safeDt).coerceAtLeast(0f)
        return state.copy(
            cars = moved,
            targetColor = activeTarget,
            leftSpawnCooldownSec = leftCd,
            rightSpawnCooldownSec = rightCd,
            feedbackTimerSec = nextFeedback,
            lastTappedCarUid = if (nextFeedback <= 0f) null else state.lastTappedCarUid,
            lastTappedColor = if (nextFeedback <= 0f) null else state.lastTappedColor,
            seedRewardBannerSec = nextSeedBanner,
            lastAwardedLetter = if (nextSeedBanner <= 0f) null else state.lastAwardedLetter,
            activeDifficultyMode = parentMode,
            activeTreeLevel = treeLevel,
        )
    }

    fun onTapCar(
        state: BoulevardState,
        carUid: Long,
        parentMode: ParentDifficultyMode = state.activeDifficultyMode,
        treeLevel: Int = state.activeTreeLevel,
        random: Random = Random.Default,
    ): BoulevardTapResult? {
        val targetCar = state.cars.firstOrNull { it.uid == carUid } ?: return null
        val palette = availableColorsFor(parentMode, treeLevel)
        val previousTarget = state.targetColor
        val matched = targetCar.color == previousTarget && !targetCar.alreadyCountedInRound

        if (targetCar.color == previousTarget && targetCar.alreadyCountedInRound) {
            // Already counted this specific car during a SUPER 2-car mission; give playful bounce without double-scoring
            val refreshed = state.cars.map { c ->
                if (c.uid == carUid) c.copy(bounceSec = 0.35f, blinkLightSec = 0.45f) else c
            }
            return BoulevardTapResult(
                nextState = state.copy(cars = refreshed),
                tappedCar = targetCar,
                matchedTarget = false,
                previousTargetColor = previousTarget,
                roundCompleted = false,
                earnedLetterSeed = false,
                xpReward = 0,
            )
        }

        val updatedCars = state.cars.map { c ->
            if (c.uid == carUid) {
                if (matched) {
                    c.copy(
                        bounceSec = 0.52f,
                        blinkLightSec = 0.92f,
                        shakeSec = 0f,
                        alreadyCountedInRound = true,
                    )
                } else {
                    c.copy(
                        shakeSec = 0.48f,
                        bounceSec = 0f,
                    )
                }
            } else {
                c
            }
        }

        if (!matched) {
            val nextState = state.copy(
                cars = updatedCars,
                lastTappedCarUid = targetCar.uid,
                lastTappedColor = targetCar.color,
                feedbackTimerSec = 1.65f,
                lastTapMatched = false,
                activeDifficultyMode = parentMode,
                activeTreeLevel = treeLevel,
            )
            return BoulevardTapResult(
                nextState = nextState,
                tappedCar = targetCar,
                matchedTarget = false,
                previousTargetColor = previousTarget,
                roundCompleted = false,
                earnedLetterSeed = false,
                xpReward = 0,
            )
        }

        val nextMatchedInRound = state.matchedInRound + 1
        val roundCompleted = nextMatchedInRound >= state.requiredMatchCount
        val rawStreak = state.correctStreakForSeed + 1
        val earnedLetterSeed = rawStreak >= MATCHES_PER_LETTER_SEED
        val nextStreak = if (earnedLetterSeed) 0 else rawStreak

        val nextTarget: BoulevardCarColor
        val nextRequiredCount: Int
        val finalMatchedInRound: Int
        val finalCars: List<BoulevardCar>

        if (roundCompleted) {
            val onRoadOtherColors = updatedCars
                .filter { it.color != previousTarget && it.color in palette && it.depthT in 0.12f..0.92f }
                .map { it.color }
                .distinct()
            nextTarget = if (onRoadOtherColors.isNotEmpty()) {
                onRoadOtherColors[random.nextInt(onRoadOtherColors.size)]
            } else {
                val allOthers = palette.filter { it != previousTarget }.ifEmpty { palette }
                allOthers[random.nextInt(allOthers.size)]
            }
            nextRequiredCount = if (parentMode == ParentDifficultyMode.SUPER && random.nextFloat() < 0.65f) 2 else 1
            finalMatchedInRound = 0
            finalCars = updatedCars.map { it.copy(alreadyCountedInRound = false) }
        } else {
            nextTarget = previousTarget
            nextRequiredCount = state.requiredMatchCount
            finalMatchedInRound = nextMatchedInRound
            finalCars = updatedCars
        }

        val nextState = state.copy(
            cars = finalCars,
            targetColor = nextTarget,
            requiredMatchCount = nextRequiredCount,
            matchedInRound = finalMatchedInRound,
            correctStreakForSeed = nextStreak,
            lastTappedCarUid = targetCar.uid,
            lastTappedColor = targetCar.color,
            feedbackTimerSec = 1.65f,
            lastTapMatched = true,
            activeDifficultyMode = parentMode,
            activeTreeLevel = treeLevel,
        )
        return BoulevardTapResult(
            nextState = nextState,
            tappedCar = targetCar,
            matchedTarget = true,
            previousTargetColor = previousTarget,
            roundCompleted = roundCompleted,
            earnedLetterSeed = earnedLetterSeed,
            xpReward = XP_PER_CORRECT_CAR,
        )
    }

    private fun pickSpawnColor(
        targetColor: BoulevardCarColor,
        needsTarget: Boolean,
        palette: List<BoulevardCarColor>,
        existingColors: List<BoulevardCarColor>,
        random: Random,
    ): BoulevardCarColor {
        if (needsTarget) return targetColor
        val unused = palette.filter { it !in existingColors }
        if (unused.isNotEmpty()) {
            return unused[random.nextInt(unused.size)]
        }
        return palette[random.nextInt(palette.size)]
    }
}
