package com.example.model.rhino

import com.example.model.CreatureBehaviorState
import com.example.model.DepthLane
import com.example.model.EcosystemCreature
import com.example.model.EcosystemCreatureKind
import com.example.model.TreeGeometryHelper
import com.example.model.safeCoerceIn
import kotlin.math.abs

/**
 * Step output emitted by [RhinoBehaviorEngine.step] for a single rhinoceros creature.
 */
data class RhinoStepResult(
    val creature: EcosystemCreature?,
    val damageDealt: Float = 0f,
    val triggerTreeShake: Boolean = false,
    val playHeavyImpact: Boolean = false,
    val heavyHitVisualEvents: Int = 0,
    val speechHint: String? = null,
)

/**
 * Pure-Kotlin behavioral state machine for the Rhinoceros ([EcosystemCreatureKind.RHINO]).
 *
 * - While [HORN_RAM_ATTACK_ENABLED] is `false` (until the dedicated horn-ramming spritesheet is
 *   added), the rhino patrols calmly in front of the Knowledge Tree on [DepthLane.TREE_LEVEL]
 *   (`normY = FRONT_PATROL_GROUND_Y = 0.72f`, rendering at `z = 5f > tree z = 3f`), dealing `0f`
 *   damage before walking off into the background forest horizon.
 * - Flipping [HORN_RAM_ATTACK_ENABLED] to `true` enables the full horn-ramming attack cycle:
 *   charging toward the trunk, slamming its horn into the bark for [HORN_RAM_DAMAGE] every
 *   [HORN_RAM_INTERVAL_SEC] with pullback wind-up and tree-shake impact.
 */
object RhinoBehaviorEngine {
    const val HORN_RAM_ATTACK_ENABLED: Boolean = false
    const val UNLOCK_TREE_LEVEL: Int = 10

    const val HORN_RAM_DAMAGE: Float = 9.0f
    const val HORN_RAM_INTERVAL_SEC: Float = 3.2f

    const val PATROL_WALK_SPEED_NORM_X: Float = 0.088f
    const val HORN_CHARGE_SPEED_NORM_X: Float = 0.25f
    const val FLEE_SPEED_NORM_X: Float = 0.39f

    const val PATROL_LEFT_BOUND_X: Float = 0.16f
    const val PATROL_RIGHT_BOUND_X: Float = 0.84f
    const val PATROL_MAX_DURATION_SEC: Float = 16.0f

    const val WINDUP_DURATION_SEC: Float = 0.65f
    const val WINDUP_PULLBACK_NORM_X: Float = 0.042f
    const val FRONT_PATROL_GROUND_Y: Float = 0.72f

    private const val TIMER_EPS = 0.0005f

    /** Creates a newly spawned [EcosystemCreatureKind.RHINO] ready for patrol or horn-ram attack. */
    fun createSpawnedRhino(
        uid: Long,
        fromLeft: Boolean,
        boundsMinX: Float,
        boundsMaxX: Float,
        groundSpawnMargin: Float,
        groundTreeY: Float,
        hornRamAttackEnabled: Boolean = HORN_RAM_ATTACK_ENABLED,
    ): EcosystemCreature {
        val safeMargin = if (groundSpawnMargin.isFinite() && groundSpawnMargin > 0f) groundSpawnMargin else 0f
        val safeMinX = if (boundsMinX.isFinite()) boundsMinX else 0f
        val safeMaxX = if (boundsMaxX.isFinite()) boundsMaxX else 1f
        val spawnX = if (fromLeft) {
            minOf(-0.10f, safeMinX - safeMargin)
        } else {
            maxOf(1.10f, safeMaxX + safeMargin)
        }
        return if (hornRamAttackEnabled) {
            EcosystemCreature(
                uid = uid,
                kind = EcosystemCreatureKind.RHINO,
                depthLane = DepthLane.TREE_LEVEL,
                normX = spawnX,
                normY = groundTreeY,
                facingRight = fromLeft,
                behavior = CreatureBehaviorState.APPROACHING_TREE,
                isLeftSideOfTree = fromLeft,
                actionTimerSec = HORN_RAM_INTERVAL_SEC,
            )
        } else {
            EcosystemCreature(
                uid = uid,
                kind = EcosystemCreatureKind.RHINO,
                depthLane = DepthLane.TREE_LEVEL,
                normX = spawnX,
                normY = FRONT_PATROL_GROUND_Y,
                facingRight = fromLeft,
                behavior = CreatureBehaviorState.ROAMING,
                isLeftSideOfTree = fromLeft,
                actionTimerSec = HORN_RAM_INTERVAL_SEC,
            )
        }
    }

    /** Advances [creature] by [dt] seconds according to patrol or horn-ramming behavior. */
    fun step(
        creature: EcosystemCreature,
        dt: Float,
        attackDt: Float,
        newAge: Float,
        nextPulse: Float,
        isDuelActive: Boolean,
        ecoSpeedScale: Float,
        aspectScaleX: Float,
        safeAspect: Float,
        trunkHalfW: Float,
        contactOffset: Float,
        groundTreeY: Float,
        minExitX: Float,
        maxExitX: Float,
        forestHorizonTargetY: Float,
        forestExitDurationSec: Float,
        hornRamAttackEnabled: Boolean = HORN_RAM_ATTACK_ENABLED,
    ): RhinoStepResult {
        if (!dt.isFinite() || dt <= 0f) {
            return RhinoStepResult(creature = creature)
        }
        val safeEcoScale = if (ecoSpeedScale.isFinite() && ecoSpeedScale > 0f) ecoSpeedScale else 1f
        val safeAspectScaleX = if (aspectScaleX.isFinite() && aspectScaleX > 0f) aspectScaleX else 1f
        val safeAspectRatio = if (safeAspect.isFinite()) safeAspect.safeCoerceIn(1.2f, 2.5f) else TreeGeometryHelper.DEFAULT_LANDSCAPE_ASPECT
        val safeExitDur = if (forestExitDurationSec.isFinite() && forestExitDurationSec > 0.05f) forestExitDurationSec else 1.25f

        if (!hornRamAttackEnabled) {
            return stepFrontPatrol(
                creature = creature,
                dt = dt,
                newAge = newAge,
                ecoSpeedScale = safeEcoScale,
                aspectScaleX = safeAspectScaleX,
                minExitX = minExitX,
                maxExitX = maxExitX,
                forestHorizonTargetY = forestHorizonTargetY,
                forestExitDurationSec = safeExitDur,
            )
        }

        return stepHornRamAttack(
            creature = creature,
            dt = dt,
            attackDt = if (attackDt.isFinite() && attackDt >= 0f) attackDt else 0f,
            newAge = newAge,
            nextPulse = if (nextPulse.isFinite()) nextPulse.safeCoerceIn(0f, 1f) else 0f,
            isDuelActive = isDuelActive,
            ecoSpeedScale = safeEcoScale,
            aspectScaleX = safeAspectScaleX,
            safeAspect = safeAspectRatio,
            trunkHalfW = trunkHalfW,
            contactOffset = contactOffset,
            groundTreeY = groundTreeY,
        )
    }

    private fun stepFrontPatrol(
        creature: EcosystemCreature,
        dt: Float,
        newAge: Float,
        ecoSpeedScale: Float,
        aspectScaleX: Float,
        minExitX: Float,
        maxExitX: Float,
        forestHorizonTargetY: Float,
        forestExitDurationSec: Float,
    ): RhinoStepResult {
        val dir = if (creature.facingRight) 1f else -1f
        val isRetiringToHorizon = creature.forestExitProgress > 0f ||
            (newAge >= PATROL_MAX_DURATION_SEC && ((dir < 0f && creature.normX < 0.08f) || (dir > 0f && creature.normX > 0.92f)))

        if (isRetiringToHorizon) {
            val startY = if (creature.forestExitProgress <= 0f) creature.normY else creature.forestExitStartY
            val nextProg = (creature.forestExitProgress + dt / forestExitDurationSec).safeCoerceIn(0f, 1f)
            val nx = creature.normX + dir * PATROL_WALK_SPEED_NORM_X * ecoSpeedScale * aspectScaleX * (1f - 0.35f * nextProg) * dt
            val ny = startY + (forestHorizonTargetY - startY) * nextProg
            return if (nextProg >= 1f || nx !in minExitX..maxExitX) {
                RhinoStepResult(creature = null)
            } else {
                RhinoStepResult(
                    creature = creature.copy(
                        normX = nx,
                        normY = ny,
                        depthLane = DepthLane.TREE_LEVEL,
                        behavior = CreatureBehaviorState.ROAMING,
                        isAgitated = false,
                        ageSec = newAge,
                        attackPulse = 0f,
                        forestExitProgress = nextProg,
                        forestExitStartY = startY,
                    ),
                )
            }
        }

        val nx = creature.normX + dir * PATROL_WALK_SPEED_NORM_X * ecoSpeedScale * aspectScaleX * dt
        val shouldPatrolFlip = newAge < PATROL_MAX_DURATION_SEC
        val nextFacingRight = when {
            !shouldPatrolFlip -> creature.facingRight
            dir < 0f && nx <= PATROL_LEFT_BOUND_X -> true
            dir > 0f && nx >= PATROL_RIGHT_BOUND_X -> false
            else -> creature.facingRight
        }
        val clampedX = if (shouldPatrolFlip) {
            nx.safeCoerceIn(minOf(creature.normX, PATROL_LEFT_BOUND_X), maxOf(creature.normX, PATROL_RIGHT_BOUND_X))
        } else {
            nx
        }
        return if (clampedX in minExitX..maxExitX) {
            RhinoStepResult(
                creature = creature.copy(
                    normX = clampedX,
                    normY = FRONT_PATROL_GROUND_Y,
                    depthLane = DepthLane.TREE_LEVEL,
                    facingRight = nextFacingRight,
                    behavior = CreatureBehaviorState.ROAMING,
                    isAgitated = false,
                    ageSec = newAge,
                    attackPulse = 0f,
                ),
            )
        } else {
            RhinoStepResult(creature = null)
        }
    }

    private fun stepHornRamAttack(
        creature: EcosystemCreature,
        dt: Float,
        attackDt: Float,
        newAge: Float,
        nextPulse: Float,
        isDuelActive: Boolean,
        ecoSpeedScale: Float,
        aspectScaleX: Float,
        safeAspect: Float,
        trunkHalfW: Float,
        contactOffset: Float,
        groundTreeY: Float,
    ): RhinoStepResult {
        val sideSign = if (creature.normX < TreeGeometryHelper.TREE_CENTER_X) -1f else 1f
        val impactX = (TreeGeometryHelper.TREE_CENTER_X + sideSign * (trunkHalfW + contactOffset)).safeCoerceIn(0.20f, 0.80f)
        val dx = impactX - creature.normX

        if (creature.behavior == CreatureBehaviorState.ATTACKING_TREE) {
            val timer = if (isDuelActive) creature.actionTimerSec else creature.actionTimerSec - attackDt
            if (!isDuelActive && timer <= TIMER_EPS) {
                return RhinoStepResult(
                    creature = creature.copy(
                        normX = impactX,
                        normY = groundTreeY,
                        depthLane = DepthLane.TREE_LEVEL,
                        facingRight = sideSign < 0f,
                        behavior = CreatureBehaviorState.ATTACKING_TREE,
                        isAgitated = true,
                        isLeftSideOfTree = sideSign < 0f,
                        ageSec = newAge,
                        actionTimerSec = (timer + HORN_RAM_INTERVAL_SEC).coerceAtLeast(0.1f),
                        attackPulse = 1f,
                    ),
                    damageDealt = HORN_RAM_DAMAGE,
                    triggerTreeShake = true,
                    playHeavyImpact = true,
                    heavyHitVisualEvents = 2,
                )
            }
            val windUpOffset = if (timer < WINDUP_DURATION_SEC && timer > 0.10f) {
                sideSign * (WINDUP_PULLBACK_NORM_X / safeAspect) * (1f - timer / WINDUP_DURATION_SEC)
            } else {
                0f
            }
            return RhinoStepResult(
                creature = creature.copy(
                    normX = (impactX + windUpOffset).safeCoerceIn(0.14f, 0.86f),
                    normY = groundTreeY,
                    depthLane = DepthLane.TREE_LEVEL,
                    facingRight = sideSign < 0f,
                    behavior = CreatureBehaviorState.ATTACKING_TREE,
                    isAgitated = true,
                    isLeftSideOfTree = sideSign < 0f,
                    ageSec = newAge,
                    actionTimerSec = timer,
                    attackPulse = nextPulse,
                ),
            )
        }

        if (abs(dx) <= 0.030f) {
            return RhinoStepResult(
                creature = creature.copy(
                    normX = impactX,
                    normY = groundTreeY,
                    depthLane = DepthLane.TREE_LEVEL,
                    facingRight = sideSign < 0f,
                    behavior = CreatureBehaviorState.ATTACKING_TREE,
                    isAgitated = true,
                    isLeftSideOfTree = sideSign < 0f,
                    ageSec = newAge,
                    actionTimerSec = HORN_RAM_INTERVAL_SEC,
                    attackPulse = 1f,
                ),
                damageDealt = if (!isDuelActive) HORN_RAM_DAMAGE else 0f,
                triggerTreeShake = true,
                playHeavyImpact = true,
                heavyHitVisualEvents = if (!isDuelActive) 2 else 0,
                speechHint = "Tê giác đang húc sừng vào thân cây! Bé chạm đuổi tê giác nhé!",
            )
        }

        val chargeStep = HORN_CHARGE_SPEED_NORM_X * ecoSpeedScale * aspectScaleX * dt
        val ny = creature.normY + (groundTreeY - creature.normY) * (dt * 4f * ecoSpeedScale).safeCoerceIn(0f, 1f)
        return RhinoStepResult(
            creature = creature.copy(
                normX = creature.normX + chargeStep * if (dx >= 0f) 1f else -1f,
                normY = ny,
                depthLane = DepthLane.TREE_LEVEL,
                facingRight = dx >= 0f,
                behavior = CreatureBehaviorState.AGITATED_CHARGE,
                isAgitated = true,
                isLeftSideOfTree = sideSign < 0f,
                ageSec = newAge,
            ),
        )
    }
}
