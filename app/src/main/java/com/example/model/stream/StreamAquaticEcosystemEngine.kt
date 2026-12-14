package com.example.model.stream

import com.example.model.safeCoerceIn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Lifecycle phase of the interactive riverbank turtle resting on each bank's stone pedestal. */
enum class StreamTurtlePhase {
    /** Perched calmly atop the active bank's stone pedestal, inviting a tap to cross. */
    PERCHED_ON_PEDESTAL,

    /** Swimming from the current bank's pedestal out across the wide open stream toward the opposite side. */
    SWIMMING_OUT,

    /** Arriving from the open stream onto the opposite bank's stone pedestal after the view switches banks. */
    SWIMMING_IN,
}

/**
 * Pure-Kotlin state of the interactive stone-pedestal turtle that accompanies bank transitions
 * between [StreamBankSide.LEFT] (low flat mossy slab) and [StreamBankSide.RIGHT] (tall warm boulder).
 */
data class StreamBankTurtleState(
    val bankSide: StreamBankSide = StreamBankSide.LEFT,
    val targetBankSide: StreamBankSide = StreamBankSide.LEFT,
    val phase: StreamTurtlePhase = StreamTurtlePhase.PERCHED_ON_PEDESTAL,
    val normX: Float = StreamBankSide.LEFT.pedestalPerchNormX,
    val normY: Float = StreamBankSide.LEFT.pedestalPerchNormY,
    val startX: Float = StreamBankSide.LEFT.pedestalPerchNormX,
    val startY: Float = StreamBankSide.LEFT.pedestalPerchNormY,
    val targetX: Float = StreamBankSide.LEFT.pedestalPerchNormX,
    val targetY: Float = StreamBankSide.LEFT.pedestalPerchNormY,
    val facingRight: Boolean = true,
    val progress: Float = 0f,
    val swimCyclePhase: Float = 0f,
) {
    val isCrossing: Boolean
        get() = phase != StreamTurtlePhase.PERCHED_ON_PEDESTAL

    val isSwimmingInWater: Boolean
        get() = phase == StreamTurtlePhase.SWIMMING_OUT && progress > 0.14f ||
            phase == StreamTurtlePhase.SWIMMING_IN && progress < 0.84f

    /** Smooth bank fade-in alpha right after switching views so the opposite bank settles gently. */
    val bankLayerAlpha: Float
        get() = when (phase) {
            StreamTurtlePhase.PERCHED_ON_PEDESTAL -> 1f
            StreamTurtlePhase.SWIMMING_OUT -> {
                val p = progress.safeCoerceIn(0f, 1f)
                if (p < 0.78f) 1f else (1f - ((p - 0.78f) / 0.22f) * 0.45f).safeCoerceIn(0.55f, 1f)
            }
            StreamTurtlePhase.SWIMMING_IN -> {
                val p = progress.safeCoerceIn(0f, 1f)
                // Fade in briskly over the first ~0.35s while the turtle swims calmly in from the screen edge
                if (p >= 0.08f) 1f else (0.35f + (p / 0.08f) * 0.65f).safeCoerceIn(0.35f, 1f)
            }
        }

    companion object {
        fun perchedOn(side: StreamBankSide): StreamBankTurtleState = StreamBankTurtleState(
            bankSide = side,
            targetBankSide = side,
            phase = StreamTurtlePhase.PERCHED_ON_PEDESTAL,
            normX = side.pedestalPerchNormX.safeCoerceIn(0.05f, 0.95f),
            normY = side.pedestalPerchNormY.safeCoerceIn(0.28f, 0.85f),
            startX = side.pedestalPerchNormX.safeCoerceIn(0.05f, 0.95f),
            startY = side.pedestalPerchNormY.safeCoerceIn(0.28f, 0.85f),
            targetX = side.pedestalPerchNormX.safeCoerceIn(0.05f, 0.95f),
            targetY = side.pedestalPerchNormY.safeCoerceIn(0.28f, 0.85f),
            facingRight = side.isLeftBank,
            progress = 0f,
            swimCyclePhase = 0f,
        )
    }
}

/** Friendly aquatic wildlife species inhabiting the expanded wide open water of Suối Nguồn Tri Thức. */
enum class StreamAquaticSpecies(
    val displayNameVi: String,
    val baseSizeDp: Float,
    val speedNormPerSec: Float,
    val preferredMinY: Float,
    val preferredMaxY: Float,
) {
    KOI_FISH("Cá chép", baseSizeDp = 36f, speedNormPerSec = 0.078f, preferredMinY = 0.30f, preferredMaxY = 0.56f),
    BLUE_FISH("Cá xanh", baseSizeDp = 32f, speedNormPerSec = 0.088f, preferredMinY = 0.34f, preferredMaxY = 0.66f),
    CROCODILE("Cá sấu con", baseSizeDp = 64f, speedNormPerSec = 0.044f, preferredMinY = 0.46f, preferredMaxY = 0.74f),
    HIPPO("Hà mã con", baseSizeDp = 66f, speedNormPerSec = 0.032f, preferredMinY = 0.56f, preferredMaxY = 0.84f),
    BEAVER("Hải ly", baseSizeDp = 50f, speedNormPerSec = 0.056f, preferredMinY = 0.38f, preferredMaxY = 0.70f),
    RIVER_OTTER("Rái cá", baseSizeDp = 46f, speedNormPerSec = 0.062f, preferredMinY = 0.42f, preferredMaxY = 0.80f),
}

/** Live swimming aquatic creature cruising inside the expanded open water channel. */
data class StreamAquaticCreature(
    val uid: Long,
    val species: StreamAquaticSpecies,
    val normX: Float,
    val normY: Float,
    val velocityX: Float,
    val velocityY: Float,
    val facingRight: Boolean,
    val swimPhase: Float = 0f,
    val bobPhase: Float = 0f,
    val happyTimerSec: Float = 0f,
) {
    /** Vertical bobbing offset in normalized screen units. */
    val bobOffsetNormY: Float
        get() = sin(bobPhase) * 0.0055f

    /** Gentle submerge/surface visibility `[0.78f..1.0f]` so hippo & crocodile bob naturally in water. */
    val surfaceFraction: Float
        get() = (0.88f + 0.12f * sin(bobPhase * 0.65f)).safeCoerceIn(0.75f, 1.0f)
}

data class StreamTurtleStepResult(
    val nextTurtle: StreamBankTurtleState,
    /** Fires once at the midpoint of crossing so the scene swaps to [switchedToBankSide]. */
    val switchedToBankSide: StreamBankSide?,
    val emitSplashAt: Pair<Float, Float>?,
)

/**
 * Pure-Kotlin simulation engine for:
 * 1. The stone-pedestal turtle and bank-switch crossing (`LEFT <-> RIGHT`).
 * 2. Expanded open-water aquatic wildlife (`KOI_FISH`, `BLUE_FISH`, `CROCODILE`, `HIPPO`, `BEAVER`, `RIVER_OTTER`).
 *
 * Every coordinate, speed, margin, and progress value is strictly guarded via [safeCoerceIn].
 */
object StreamAquaticEcosystemEngine {
    /** Slow, calm swimming duration while leaving a bank off-screen. */
    const val SWIM_OUT_DURATION_SEC: Float = 5.20f

    /** Slow, unhurried swimming duration while entering from the screen edge onto the opposite bank's pedestal. */
    const val SWIM_IN_DURATION_SEC: Float = 5.40f

    /** Off-screen horizontal entry/exit anchors so the turtle visibly swims in from beyond screen edges. */
    const val OFFSCREEN_LEFT_X: Float = -0.09f
    const val OFFSCREEN_RIGHT_X: Float = 1.09f

    const val MIN_AQUATIC_WILDLIFE_COUNT: Int = 6
    const val MAX_AQUATIC_WILDLIFE_COUNT: Int = 8
    private const val WATER_EDGE_MARGIN_X: Float = 0.055f

    /**
     * Spawns the turtle strictly outside the screen edge opposite [toSide] so that immediately after
     * switching views to [toSide], the turtle swims slowly in across the stream onto [toSide]'s pedestal.
     */
    fun startSwimmingInFromEdge(
        toSide: StreamBankSide,
        swimCyclePhase: Float = 0f,
    ): StreamBankTurtleState {
        val enterX = if (toSide.isLeftBank) OFFSCREEN_RIGHT_X else OFFSCREEN_LEFT_X
        val destX = toSide.pedestalPerchNormX.safeCoerceIn(0.05f, 0.95f)
        val destY = toSide.pedestalPerchNormY.safeCoerceIn(0.28f, 0.85f)
        val enterY = (destY + 0.04f).safeCoerceIn(0.36f, 0.78f)
        return StreamBankTurtleState(
            bankSide = toSide,
            targetBankSide = toSide,
            phase = StreamTurtlePhase.SWIMMING_IN,
            normX = enterX,
            normY = enterY,
            startX = enterX,
            startY = enterY,
            targetX = destX,
            targetY = destY,
            facingRight = destX >= enterX,
            progress = 0f,
            swimCyclePhase = if (swimCyclePhase.isFinite()) swimCyclePhase else 0f,
        )
    }

    /** Starts a bank-switch crossing with the turtle swimming calmly off-screen toward [current.bankSide.opposite()]. */
    fun startBankSwitch(current: StreamBankTurtleState): StreamBankTurtleState {
        if (current.isCrossing) return current
        val fromSide = current.bankSide
        val toSide = fromSide.opposite()
        val startX = fromSide.pedestalPerchNormX.safeCoerceIn(0.05f, 0.95f)
        val startY = fromSide.pedestalPerchNormY.safeCoerceIn(0.28f, 0.85f)
        val exitEdgeX = if (fromSide.isLeftBank) OFFSCREEN_RIGHT_X else OFFSCREEN_LEFT_X
        val exitEdgeY = ((startY + toSide.pedestalPerchNormY) * 0.5f).safeCoerceIn(0.36f, 0.76f)
        return current.copy(
            targetBankSide = toSide,
            phase = StreamTurtlePhase.SWIMMING_OUT,
            normX = startX,
            normY = startY,
            startX = startX,
            startY = startY,
            targetX = exitEdgeX,
            targetY = exitEdgeY,
            facingRight = exitEdgeX >= startX,
            progress = 0f,
        )
    }

    /** Advances the stone-pedestal turtle calmly; signals midpoint bank swap when `SWIMMING_OUT` exits off-screen. */
    fun stepTurtle(
        turtle: StreamBankTurtleState,
        dtSec: Float,
    ): StreamTurtleStepResult {
        val safeDt = if (dtSec.isFinite() && dtSec > 0f) dtSec.safeCoerceIn(0f, 0.12f) else 0f
        if (safeDt <= 0f) {
            return StreamTurtleStepResult(turtle, switchedToBankSide = null, emitSplashAt = null)
        }
        val nextCycle = (turtle.swimCyclePhase + safeDt * if (turtle.isCrossing) 2.8f else 1.6f) % (PI.toFloat() * 2f)

        return when (turtle.phase) {
            StreamTurtlePhase.PERCHED_ON_PEDESTAL -> StreamTurtleStepResult(
                nextTurtle = turtle.copy(
                    normX = turtle.bankSide.pedestalPerchNormX.safeCoerceIn(0.05f, 0.95f),
                    normY = turtle.bankSide.pedestalPerchNormY.safeCoerceIn(0.28f, 0.85f),
                    facingRight = turtle.bankSide.isLeftBank,
                    swimCyclePhase = nextCycle,
                ),
                switchedToBankSide = null,
                emitSplashAt = null,
            )

            StreamTurtlePhase.SWIMMING_OUT -> {
                val prevP = turtle.progress.safeCoerceIn(0f, 1f)
                val nextP = (prevP + safeDt / SWIM_OUT_DURATION_SEC).safeCoerceIn(0f, 1f)
                val smooth = nextP * nextP * (3f - 2f * nextP)
                val nx = (turtle.startX + (turtle.targetX - turtle.startX) * smooth)
                    .safeCoerceIn(OFFSCREEN_LEFT_X, OFFSCREEN_RIGHT_X)
                val arcDip = sin(nextP * PI.toFloat()) * 0.032f
                val ny = (turtle.startY + (turtle.targetY - turtle.startY) * smooth + arcDip).safeCoerceIn(0.28f, 0.86f)
                val enteredWaterSplash = if (prevP < 0.16f && nextP >= 0.16f) nx.safeCoerceIn(0.04f, 0.96f) to ny else null

                if (nextP >= 1f) {
                    val newSide = turtle.targetBankSide
                    // Enter strictly from outside the screen edge opposite the new bank
                    val enterX = if (newSide.isLeftBank) OFFSCREEN_RIGHT_X else OFFSCREEN_LEFT_X
                    val enterY = ny.safeCoerceIn(0.36f, 0.76f)
                    val destX = newSide.pedestalPerchNormX.safeCoerceIn(0.05f, 0.95f)
                    val destY = newSide.pedestalPerchNormY.safeCoerceIn(0.28f, 0.85f)
                    StreamTurtleStepResult(
                        nextTurtle = StreamBankTurtleState(
                            bankSide = newSide,
                            targetBankSide = newSide,
                            phase = StreamTurtlePhase.SWIMMING_IN,
                            normX = enterX,
                            normY = enterY,
                            startX = enterX,
                            startY = enterY,
                            targetX = destX,
                            targetY = destY,
                            facingRight = destX >= enterX,
                            progress = 0f,
                            swimCyclePhase = nextCycle,
                        ),
                        switchedToBankSide = newSide,
                        emitSplashAt = enterX.safeCoerceIn(0.04f, 0.96f) to enterY,
                    )
                } else {
                    StreamTurtleStepResult(
                        nextTurtle = turtle.copy(
                            normX = nx,
                            normY = ny,
                            progress = nextP,
                            swimCyclePhase = nextCycle,
                        ),
                        switchedToBankSide = null,
                        emitSplashAt = enteredWaterSplash,
                    )
                }
            }

            StreamTurtlePhase.SWIMMING_IN -> {
                val prevP = turtle.progress.safeCoerceIn(0f, 1f)
                val nextP = (prevP + safeDt / SWIM_IN_DURATION_SEC).safeCoerceIn(0f, 1f)
                val smooth = nextP * nextP * (3f - 2f * nextP)
                val nx = (turtle.startX + (turtle.targetX - turtle.startX) * smooth)
                    .safeCoerceIn(OFFSCREEN_LEFT_X, OFFSCREEN_RIGHT_X)
                val climbArc = -sin(nextP * PI.toFloat()) * 0.014f + sin(nextP * PI.toFloat() * 3f) * 0.008f
                val ny = (turtle.startY + (turtle.targetY - turtle.startY) * smooth + climbArc).safeCoerceIn(0.28f, 0.86f)
                val shoreSplash = if (prevP < 0.82f && nextP >= 0.82f) nx.safeCoerceIn(0.04f, 0.96f) to ny else null

                if (nextP >= 1f) {
                    StreamTurtleStepResult(
                        nextTurtle = StreamBankTurtleState.perchedOn(turtle.bankSide).copy(
                            swimCyclePhase = nextCycle,
                        ),
                        switchedToBankSide = null,
                        emitSplashAt = shoreSplash,
                    )
                } else {
                    StreamTurtleStepResult(
                        nextTurtle = turtle.copy(
                            normX = nx,
                            normY = ny,
                            progress = nextP,
                            swimCyclePhase = nextCycle,
                        ),
                        switchedToBankSide = null,
                        emitSplashAt = shoreSplash,
                    )
                }
            }
        }
    }

    /**
     * Spawns a rich, well-spaced ensemble of aquatic creatures (fish, crocodile, hippo, beaver, otter)
     * strictly inside the expanded open water channel for [bankSide].
     */
    fun spawnAquaticWildlife(
        bankSide: StreamBankSide,
        waterBoundsAtY: (Float) -> Pair<Float, Float>,
        startUid: Long = 700_000L,
        random: Random = Random.Default,
    ): List<StreamAquaticCreature> {
        val roster = listOf(
            StreamAquaticSpecies.KOI_FISH,
            StreamAquaticSpecies.BLUE_FISH,
            StreamAquaticSpecies.BEAVER,
            StreamAquaticSpecies.CROCODILE,
            StreamAquaticSpecies.RIVER_OTTER,
            StreamAquaticSpecies.HIPPO,
            StreamAquaticSpecies.KOI_FISH,
        )
        return roster.mapIndexed { idx, species ->
            val bandFrac = (idx.toFloat() + 0.5f) / roster.size.toFloat()
            val rawY = (0.31f + bandFrac * 0.52f + (random.nextFloat() - 0.5f) * 0.04f)
                .safeCoerceIn(species.preferredMinY, species.preferredMaxY)
            val (waterL, waterR) = waterBoundsAtY(rawY)
            val safeL = (minOf(waterL, waterR) + WATER_EDGE_MARGIN_X).safeCoerceIn(0.04f, 0.92f)
            val safeR = (maxOf(waterL, waterR) - WATER_EDGE_MARGIN_X).safeCoerceIn(safeL, 0.96f)
            val span = (safeR - safeL).coerceAtLeast(0.02f)
            val stagger = ((idx * 0.37f + random.nextFloat() * 0.22f) % 1f).safeCoerceIn(0.05f, 0.95f)
            val x = (safeL + span * stagger).safeCoerceIn(safeL, safeR)
            val goingRight = if (idx % 2 == 0) true else false
            val vx = species.speedNormPerSec * (if (goingRight) 1f else -1f) * (0.88f + random.nextFloat() * 0.24f)
            val vy = ((random.nextFloat() - 0.5f) * 0.014f).safeCoerceIn(-0.014f, 0.014f)

            StreamAquaticCreature(
                uid = startUid + idx,
                species = species,
                normX = x,
                normY = rawY,
                velocityX = vx,
                velocityY = vy,
                facingRight = vx >= 0f,
                swimPhase = idx * 1.1f,
                bobPhase = idx * 0.85f,
                happyTimerSec = 0f,
            )
        }
    }

    /** Advances all aquatic wildlife smoothly inside the open water channel, turning around cleanly before shores. */
    fun stepAquaticWildlife(
        creatures: List<StreamAquaticCreature>,
        waterBoundsAtY: (Float) -> Pair<Float, Float>,
        dtSec: Float,
    ): List<StreamAquaticCreature> {
        val safeDt = if (dtSec.isFinite() && dtSec > 0f) dtSec.safeCoerceIn(0f, 0.10f) else 0f
        if (safeDt <= 0f || creatures.isEmpty()) return creatures

        return creatures.map { c ->
            val nextHappy = (c.happyTimerSec - safeDt).coerceAtLeast(0f)
            val boost = if (nextHappy > 0f) 1.55f else 1.0f
            val nextY = (c.normY + c.velocityY * safeDt * boost)
                .safeCoerceIn(c.species.preferredMinY, c.species.preferredMaxY)
            var nextVy = c.velocityY
            if (nextY <= c.species.preferredMinY + 0.005f) nextVy = abs(nextVy)
            if (nextY >= c.species.preferredMaxY - 0.005f) nextVy = -abs(nextVy)

            val (waterL, waterR) = waterBoundsAtY(nextY)
            val safeL = (minOf(waterL, waterR) + WATER_EDGE_MARGIN_X).safeCoerceIn(0.04f, 0.92f)
            val safeR = (maxOf(waterL, waterR) - WATER_EDGE_MARGIN_X).safeCoerceIn(safeL, 0.96f)

            var nextVx = c.velocityX
            var nextX = c.normX + nextVx * safeDt * boost
            if (nextX <= safeL) {
                nextX = safeL
                nextVx = abs(nextVx).coerceAtLeast(c.species.speedNormPerSec * 0.85f)
            } else if (nextX >= safeR) {
                nextX = safeR
                nextVx = -abs(nextVx).coerceAtLeast(c.species.speedNormPerSec * 0.85f)
            }
            nextX = nextX.safeCoerceIn(safeL, safeR)

            c.copy(
                normX = nextX,
                normY = nextY,
                velocityX = nextVx,
                velocityY = nextVy,
                facingRight = nextVx >= 0f,
                swimPhase = (c.swimPhase + safeDt * (4.2f * boost)) % (PI.toFloat() * 2f),
                bobPhase = (c.bobPhase + safeDt * 2.4f) % (PI.toFloat() * 2f),
                happyTimerSec = nextHappy,
            )
        }
    }

    /** Remaps aquatic wildlife cleanly into the open water of a newly switched bank side. */
    fun remapWildlifeForBankSwitch(
        creatures: List<StreamAquaticCreature>,
        waterBoundsAtY: (Float) -> Pair<Float, Float>,
    ): List<StreamAquaticCreature> = creatures.map { c ->
        val safeY = c.normY.safeCoerceIn(c.species.preferredMinY, c.species.preferredMaxY)
        val (waterL, waterR) = waterBoundsAtY(safeY)
        val safeL = (minOf(waterL, waterR) + WATER_EDGE_MARGIN_X).safeCoerceIn(0.04f, 0.92f)
        val safeR = (maxOf(waterL, waterR) - WATER_EDGE_MARGIN_X).safeCoerceIn(safeL, 0.96f)
        val clampedX = c.normX.safeCoerceIn(safeL, safeR)
        c.copy(normX = clampedX, normY = safeY)
    }

    /** Triggers a playful splash + happy boost when the child taps an aquatic creature. */
    fun onTapAquaticCreature(
        creatures: List<StreamAquaticCreature>,
        creatureUid: Long,
    ): Pair<List<StreamAquaticCreature>, StreamAquaticCreature?> {
        val target = creatures.firstOrNull { it.uid == creatureUid } ?: return creatures to null
        val updated = creatures.map { c ->
            if (c.uid == creatureUid) c.copy(happyTimerSec = 0.95f) else c
        }
        return updated to target
    }
}
