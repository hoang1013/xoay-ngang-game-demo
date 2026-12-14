package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Animation/physics phase for a resident tree critter (Owl, Chameleon, Tamed Squirrel)
 * reacting to a device tree-shake gesture.
 */
enum class TreeCritterShakePhase {
    /** Resting normally at its canonical tree anchor. */
    PERCHED,
    /** Tumbling downward under gravity after losing grip on a shaken branch/trunk. */
    FALLING,
    /** Brief comical rebound & recovery pause on the meadow grass. */
    BOUNCED_ON_GROUND,
    /** Scurrying/climbing back up the tree trunk to its exact canonical anchor. */
    CLIMBING_BACK,
    /** Startled bird/owl flapping upward and outward off its canopy branch. */
    STARTLED_FLYING,
    /** Gliding smoothly back to its exact canonical canopy perch anchor. */
    RETURNING_TO_PERCH,
}

data class TreeCritterShakeReaction(
    val phase: TreeCritterShakePhase = TreeCritterShakePhase.PERCHED,
    val normX: Float = TreeGeometryHelper.TREE_CENTER_X,
    val normY: Float = TreeGeometryHelper.TREE_GROUND_Y - 0.25f,
    val startX: Float = normX,
    val startY: Float = normY,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val rotationDeg: Float = 0f,
    val spinDegPerSec: Float = 0f,
    val facingRight: Boolean = true,
    val elapsedSec: Float = 0f,
) {
    val isActive: Boolean
        get() = phase != TreeCritterShakePhase.PERCHED
}

/**
 * Short-lived visual tumbling drop for trunk/canopy critters (e.g., caterpillars, beetles, snails)
 * shaken off the Knowledge Tree before landing softly on the grass and scurrying away.
 */
data class ShakenFallingCritter(
    val uid: Long,
    val species: SpeciesId,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val rotationDeg: Float = 0f,
    val spinDegPerSec: Float = 240f,
    val groundY: Float = TreeGeometryHelper.TREE_GROUND_Y,
    val bounced: Boolean = false,
    val ageSec: Float = 0f,
    val alpha: Float = 1f,
)

data class TreeShakeReactionState(
    val owl: TreeCritterShakeReaction = TreeCritterShakeReaction(),
    val chameleon: TreeCritterShakeReaction = TreeCritterShakeReaction(),
    val squirrel: TreeCritterShakeReaction = TreeCritterShakeReaction(),
    val fallingCritters: List<ShakenFallingCritter> = emptyList(),
    val spiderShakeTimerSec: Float = 0f,
    val spiderShakeSwayDeg: Float = 0f,
) {
    val hasActiveReactions: Boolean
        get() = owl.isActive ||
            chameleon.isActive ||
            squirrel.isActive ||
            fallingCritters.isNotEmpty() ||
            spiderShakeTimerSec > 0f
}

/**
 * Pure, deterministic physics & return-to-anchor state machine for tree-dwelling creatures
 * reacting to a landscape tree shake:
 * - **Owl**: startles off its branch (`STARTLED_FLYING`), swoops in an arc, then glides back to
 *   its live `TreeGeometryHelper.owlAnchor(...)`.
 * - **Chameleon & Tamed Squirrel**: tumble off the branch/trunk (`FALLING`) with gravity + spin,
 *   bounce softly on the grass (`BOUNCED_ON_GROUND`), and climb cleanly back to their exact live
 *   `chameleonAnchor` / `squirrelCanopyAnchor`.
 * - **Dislodged Trunk Critters**: tumble down to the meadow and fade out cleanly.
 * - **Transition Spider**: damped pendulum swing impulse (`spiderShakeSwayDeg`).
 */
object TreeShakeReactionEngine {
    const val FALL_GRAVITY: Float = 1.95f
    const val GROUND_BOUNCE_DURATION_SEC: Float = 0.72f
    const val CLIMB_BACK_DURATION_SEC: Float = 1.10f
    const val OWL_STARTLED_FLIGHT_SEC: Float = 1.20f
    const val OWL_RETURN_FLIGHT_SEC: Float = 1.15f
    const val SPIDER_SHAKE_DURATION_SEC: Float = 1.65f
    const val FALLING_CRITTER_MAX_AGE_SEC: Float = 1.85f

    fun triggerShake(
        current: TreeShakeReactionState,
        owlVisible: Boolean,
        owlAnchor: Pair<Float, Float>,
        chameleonVisible: Boolean,
        chameleonAnchor: Pair<Float, Float>,
        squirrelOnTree: Boolean,
        squirrelPosition: Pair<Float, Float>,
        dislodgedCritters: List<Pair<SpeciesId, Pair<Float, Float>>> = emptyList(),
        nextUid: () -> Long = { System.nanoTime() },
        random: Random = Random,
    ): TreeShakeReactionState {
        val nextOwl = if (owlVisible && !current.owl.isActive) {
            val flyRight = owlAnchor.first >= TreeGeometryHelper.TREE_CENTER_X || random.nextBoolean()
            val dir = if (flyRight) 1f else -1f
            TreeCritterShakeReaction(
                phase = TreeCritterShakePhase.STARTLED_FLYING,
                normX = owlAnchor.first,
                normY = owlAnchor.second,
                startX = owlAnchor.first,
                startY = owlAnchor.second,
                vx = dir * (0.14f + random.nextFloat() * 0.06f),
                vy = -(0.16f + random.nextFloat() * 0.06f),
                rotationDeg = dir * 12f,
                facingRight = flyRight,
                elapsedSec = 0f,
            )
        } else {
            current.owl
        }

        val nextChameleon = if (chameleonVisible && !current.chameleon.isActive) {
            val fallDir = if (chameleonAnchor.first >= TreeGeometryHelper.TREE_CENTER_X) 1f else -1f
            TreeCritterShakeReaction(
                phase = TreeCritterShakePhase.FALLING,
                normX = chameleonAnchor.first,
                normY = chameleonAnchor.second,
                startX = chameleonAnchor.first,
                startY = chameleonAnchor.second,
                vx = fallDir * (0.07f + random.nextFloat() * 0.05f),
                vy = -0.18f,
                rotationDeg = 0f,
                spinDegPerSec = fallDir * 280f,
                facingRight = fallDir > 0f,
                elapsedSec = 0f,
            )
        } else {
            current.chameleon
        }

        val nextSquirrel = if (squirrelOnTree && !current.squirrel.isActive) {
            val fallDir = if (squirrelPosition.first >= TreeGeometryHelper.TREE_CENTER_X) 1f else -1f
            TreeCritterShakeReaction(
                phase = TreeCritterShakePhase.FALLING,
                normX = squirrelPosition.first,
                normY = squirrelPosition.second,
                startX = squirrelPosition.first,
                startY = squirrelPosition.second,
                vx = fallDir * (0.08f + random.nextFloat() * 0.05f),
                vy = -0.22f,
                rotationDeg = 0f,
                spinDegPerSec = fallDir * 310f,
                facingRight = fallDir > 0f,
                elapsedSec = 0f,
            )
        } else {
            current.squirrel
        }

        val spawnedDrops = dislodgedCritters.map { (species, pos) ->
            val dir = if (pos.first >= TreeGeometryHelper.TREE_CENTER_X) 1f else -1f
            ShakenFallingCritter(
                uid = nextUid(),
                species = species,
                normX = pos.first.coerceIn(0.08f, 0.92f),
                normY = pos.second,
                vx = dir * (0.06f + random.nextFloat() * 0.08f),
                vy = -(0.12f + random.nextFloat() * 0.10f),
                rotationDeg = 0f,
                spinDegPerSec = dir * (220f + random.nextFloat() * 140f),
                groundY = (TreeGeometryHelper.TREE_GROUND_Y + random.nextFloat() * 0.06f).coerceAtMost(0.78f),
            )
        }

        return current.copy(
            owl = nextOwl,
            chameleon = nextChameleon,
            squirrel = nextSquirrel,
            fallingCritters = (current.fallingCritters + spawnedDrops).takeLast(12),
            spiderShakeTimerSec = SPIDER_SHAKE_DURATION_SEC,
            spiderShakeSwayDeg = 18f,
        )
    }

    fun step(
        current: TreeShakeReactionState,
        dt: Float,
        owlAnchor: Pair<Float, Float>,
        chameleonAnchor: Pair<Float, Float>,
        squirrelAnchor: Pair<Float, Float>,
        groundY: Float = TreeGeometryHelper.TREE_GROUND_Y,
    ): TreeShakeReactionState {
        if (!current.hasActiveReactions || dt <= 0f) return current
        val safeDt = dt.coerceIn(0.001f, 0.1f)

        val nextOwl = stepOwl(current.owl, safeDt, owlAnchor)
        val nextChameleon = stepFallingClimber(current.chameleon, safeDt, chameleonAnchor, groundY)
        val nextSquirrel = stepFallingClimber(current.squirrel, safeDt, squirrelAnchor, groundY)
        val nextCritters = current.fallingCritters.mapNotNull { stepFallingCritter(it, safeDt) }

        val nextSpiderTimer = (current.spiderShakeTimerSec - safeDt).coerceAtLeast(0f)
        val nextSpiderSway = if (nextSpiderTimer > 0f) {
            val elapsed = SPIDER_SHAKE_DURATION_SEC - nextSpiderTimer
            val decay = exp(-2.3f * elapsed)
            (sin(elapsed * 14.5f) * 24f * decay).coerceIn(-24f, 24f)
        } else {
            0f
        }

        return TreeShakeReactionState(
            owl = nextOwl,
            chameleon = nextChameleon,
            squirrel = nextSquirrel,
            fallingCritters = nextCritters,
            spiderShakeTimerSec = nextSpiderTimer,
            spiderShakeSwayDeg = nextSpiderSway,
        )
    }

    private fun stepOwl(
        owl: TreeCritterShakeReaction,
        dt: Float,
        liveAnchor: Pair<Float, Float>,
    ): TreeCritterShakeReaction = when (owl.phase) {
        TreeCritterShakePhase.PERCHED -> owl.copy(
            normX = liveAnchor.first,
            normY = liveAnchor.second,
            rotationDeg = 0f,
        )

        TreeCritterShakePhase.STARTLED_FLYING -> {
            val nextElapsed = owl.elapsedSec + dt
            val flapBob = sin(nextElapsed * 15f) * 0.015f
            val nextX = (owl.normX + owl.vx * dt).coerceIn(0.12f, 0.88f)
            val nextY = (owl.normY + owl.vy * dt + flapBob * dt * 6f).coerceIn(liveAnchor.second - 0.28f, TreeGeometryHelper.TREE_GROUND_Y - 0.10f)
            val nextVy = owl.vy + 0.18f * dt
            if (nextElapsed >= OWL_STARTLED_FLIGHT_SEC) {
                owl.copy(
                    phase = TreeCritterShakePhase.RETURNING_TO_PERCH,
                    normX = nextX,
                    normY = nextY,
                    startX = nextX,
                    startY = nextY,
                    vx = 0f,
                    vy = 0f,
                    facingRight = liveAnchor.first >= nextX,
                    elapsedSec = 0f,
                )
            } else {
                owl.copy(
                    normX = nextX,
                    normY = nextY,
                    vy = nextVy,
                    rotationDeg = (if (owl.facingRight) 1f else -1f) * (10f + sin(nextElapsed * 14f) * 6f),
                    elapsedSec = nextElapsed,
                )
            }
        }

        TreeCritterShakePhase.RETURNING_TO_PERCH -> {
            val nextElapsed = owl.elapsedSec + dt
            val t = (nextElapsed / OWL_RETURN_FLIGHT_SEC).coerceIn(0f, 1f)
            val eased = t * t * (3f - 2f * t)
            if (t >= 1f) {
                TreeCritterShakeReaction(
                    phase = TreeCritterShakePhase.PERCHED,
                    normX = liveAnchor.first,
                    normY = liveAnchor.second,
                    startX = liveAnchor.first,
                    startY = liveAnchor.second,
                    rotationDeg = 0f,
                    facingRight = true,
                    elapsedSec = 0f,
                )
            } else {
                val arcLift = sin(t * PI.toFloat()) * 0.06f
                val nx = owl.startX + (liveAnchor.first - owl.startX) * eased
                val ny = owl.startY + (liveAnchor.second - owl.startY) * eased - arcLift
                val tilt = (if (liveAnchor.first >= owl.startX) 8f else -8f) * (1f - eased)
                owl.copy(
                    normX = nx,
                    normY = ny,
                    rotationDeg = tilt,
                    facingRight = liveAnchor.first >= owl.startX,
                    elapsedSec = nextElapsed,
                )
            }
        }

        else -> TreeCritterShakeReaction(
            phase = TreeCritterShakePhase.PERCHED,
            normX = liveAnchor.first,
            normY = liveAnchor.second,
        )
    }

    private fun stepFallingClimber(
        critter: TreeCritterShakeReaction,
        dt: Float,
        liveAnchor: Pair<Float, Float>,
        groundY: Float,
    ): TreeCritterShakeReaction = when (critter.phase) {
        TreeCritterShakePhase.PERCHED -> critter.copy(
            normX = liveAnchor.first,
            normY = liveAnchor.second,
            rotationDeg = 0f,
        )

        TreeCritterShakePhase.FALLING -> {
            val nextVy = critter.vy + FALL_GRAVITY * dt
            val nextX = (critter.normX + critter.vx * dt).coerceIn(0.14f, 0.86f)
            val nextY = critter.normY + nextVy * dt
            val nextRot = critter.rotationDeg + critter.spinDegPerSec * dt
            if (nextY >= groundY) {
                critter.copy(
                    phase = TreeCritterShakePhase.BOUNCED_ON_GROUND,
                    normX = nextX,
                    normY = groundY,
                    startX = nextX,
                    startY = groundY,
                    vx = critter.vx * 0.28f,
                    vy = -0.26f,
                    rotationDeg = (nextRot % 360f).coerceIn(-35f, 35f),
                    spinDegPerSec = 0f,
                    elapsedSec = 0f,
                )
            } else {
                critter.copy(
                    normX = nextX,
                    normY = nextY,
                    vy = nextVy,
                    rotationDeg = nextRot,
                    elapsedSec = critter.elapsedSec + dt,
                )
            }
        }

        TreeCritterShakePhase.BOUNCED_ON_GROUND -> {
            val nextElapsed = critter.elapsedSec + dt
            val bounceFrac = (nextElapsed / 0.28f).coerceIn(0f, 1f)
            val hopY = if (bounceFrac < 1f) {
                groundY - sin(bounceFrac * PI.toFloat()) * 0.045f
            } else {
                groundY
            }
            val nextX = (critter.normX + critter.vx * dt * (1f - bounceFrac)).coerceIn(0.16f, 0.84f)
            val dampedRot = critter.rotationDeg * (1f - (dt * 6f).coerceAtMost(1f))
            if (nextElapsed >= GROUND_BOUNCE_DURATION_SEC) {
                critter.copy(
                    phase = TreeCritterShakePhase.CLIMBING_BACK,
                    normX = nextX,
                    normY = groundY,
                    startX = nextX,
                    startY = groundY,
                    vx = 0f,
                    vy = 0f,
                    rotationDeg = 0f,
                    facingRight = liveAnchor.first >= nextX,
                    elapsedSec = 0f,
                )
            } else {
                critter.copy(
                    normX = nextX,
                    normY = hopY,
                    rotationDeg = dampedRot,
                    elapsedSec = nextElapsed,
                )
            }
        }

        TreeCritterShakePhase.CLIMBING_BACK -> {
            val nextElapsed = critter.elapsedSec + dt
            val t = (nextElapsed / CLIMB_BACK_DURATION_SEC).coerceIn(0f, 1f)
            val eased = t * t * (3f - 2f * t)
            if (t >= 1f) {
                TreeCritterShakeReaction(
                    phase = TreeCritterShakePhase.PERCHED,
                    normX = liveAnchor.first,
                    normY = liveAnchor.second,
                    startX = liveAnchor.first,
                    startY = liveAnchor.second,
                    rotationDeg = 0f,
                    facingRight = liveAnchor.first >= TreeGeometryHelper.TREE_CENTER_X,
                    elapsedSec = 0f,
                )
            } else {
                // First pull smoothly toward the trunk bark, then scurry straight up to liveAnchor
                val trunkMidX = TreeGeometryHelper.TREE_CENTER_X +
                    (if (liveAnchor.first >= TreeGeometryHelper.TREE_CENTER_X) 0.03f else -0.03f)
                val nx = if (t < 0.35f) {
                    val u = t / 0.35f
                    critter.startX + (trunkMidX - critter.startX) * u
                } else {
                    val u = (t - 0.35f) / 0.65f
                    trunkMidX + (liveAnchor.first - trunkMidX) * u
                }
                val ny = critter.startY + (liveAnchor.second - critter.startY) * eased
                val wiggle = sin(nextElapsed * 20f) * 8f * (1f - t * 0.5f)
                critter.copy(
                    normX = nx,
                    normY = ny,
                    rotationDeg = wiggle,
                    facingRight = liveAnchor.first >= nx,
                    elapsedSec = nextElapsed,
                )
            }
        }

        else -> TreeCritterShakeReaction(
            phase = TreeCritterShakePhase.PERCHED,
            normX = liveAnchor.first,
            normY = liveAnchor.second,
        )
    }

    private fun stepFallingCritter(
        critter: ShakenFallingCritter,
        dt: Float,
    ): ShakenFallingCritter? {
        val nextAge = critter.ageSec + dt
        if (nextAge >= FALLING_CRITTER_MAX_AGE_SEC) return null

        var nx = (critter.normX + critter.vx * dt).coerceIn(0.06f, 0.94f)
        var ny = critter.normY
        var nvx = critter.vx
        var nvy = critter.vy + FALL_GRAVITY * dt
        var nRot = critter.rotationDeg + critter.spinDegPerSec * dt
        var nSpin = critter.spinDegPerSec
        var bounced = critter.bounced

        ny += nvy * dt
        if (ny >= critter.groundY) {
            ny = critter.groundY
            if (!bounced) {
                bounced = true
                nvy = -abs(nvy) * 0.28f
                nvx *= 0.45f
                nSpin *= 0.35f
            } else {
                nvy = 0f
                nvx *= (1f - (dt * 4f).coerceAtMost(1f))
                nSpin = 0f
                nRot *= (1f - (dt * 6f).coerceAtMost(1f))
            }
        }

        val fadeStart = FALLING_CRITTER_MAX_AGE_SEC * 0.62f
        val alpha = if (nextAge <= fadeStart) {
            1f
        } else {
            (1f - (nextAge - fadeStart) / (FALLING_CRITTER_MAX_AGE_SEC - fadeStart)).coerceIn(0f, 1f)
        }

        return critter.copy(
            normX = nx,
            normY = ny,
            vx = nvx,
            vy = nvy,
            rotationDeg = nRot,
            spinDegPerSec = nSpin,
            bounced = bounced,
            ageSec = nextAge,
            alpha = alpha,
        )
    }
}
