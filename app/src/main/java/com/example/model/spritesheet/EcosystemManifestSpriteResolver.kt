package com.example.model.spritesheet

import com.example.model.CreatureBehaviorState
import com.example.model.EcosystemCreatureKind
import com.example.model.safeCoerceIn

/**
 * Resolved manifest-driven spritesheet playback request for an ecosystem creature.
 */
data class ManifestSpriteRequest(
    val animalId: String,
    val state: String,
    val fallbackState: String?,
    val speedMultiplier: Float = 1f,
)

/**
 * Pure-Kotlin mapper from ecosystem creature state to `animals_manifest.json` clips.
 * Keeps state-selection logic testable and out of UI composables/ViewModel.
 */
object EcosystemManifestSpriteResolver {
    const val STATE_IDLE = "idle"
    const val STATE_WALK = "walk"
    const val STATE_WALK_REAR34 = "walk_rear34"

    /**
     * Resolves a manifest clip request for [kind] given its live [behavior],
     * [forestExitProgress], [animate] flag, and [isAgitated] state; returns `null` when
     * the species should use its existing dedicated controller or vector fallback.
     */
    fun resolveRequest(
        kind: EcosystemCreatureKind,
        behavior: CreatureBehaviorState,
        forestExitProgress: Float,
        animate: Boolean = true,
        isAgitated: Boolean = false,
    ): ManifestSpriteRequest? {
        val safeExitProgress = if (forestExitProgress.isFinite()) {
            forestExitProgress.safeCoerceIn(0f, 1f)
        } else {
            0f
        }
        val isRetreatingRearView = safeExitProgress > 0f

        return when (kind) {
            EcosystemCreatureKind.FOREST_ELEPHANT -> {
                val state = when {
                    !animate -> STATE_IDLE
                    isRetreatingRearView -> STATE_WALK_REAR34
                    else -> STATE_WALK
                }
                val speed = when {
                    !animate -> 1f
                    isAgitated || behavior == CreatureBehaviorState.AGITATED_CHARGE -> 1.45f
                    behavior == CreatureBehaviorState.FLEEING -> 1.25f
                    else -> 1f
                }
                ManifestSpriteRequest(
                    animalId = "elephant",
                    state = state,
                    fallbackState = STATE_WALK,
                    speedMultiplier = speed,
                )
            }

            EcosystemCreatureKind.BEAVER -> {
                if (behavior == CreatureBehaviorState.ATTACKING_TREE) {
                    null
                } else {
                    ManifestSpriteRequest(
                        animalId = "beaver",
                        state = if (animate) STATE_WALK else STATE_IDLE,
                        fallbackState = STATE_WALK,
                        speedMultiplier = if (animate && behavior == CreatureBehaviorState.FLEEING) 1.3f else 1f,
                    )
                }
            }

            EcosystemCreatureKind.WILD_BOAR -> {
                if (animate && isRetreatingRearView) {
                    ManifestSpriteRequest(
                        animalId = "wild_boar",
                        state = STATE_WALK_REAR34,
                        fallbackState = null,
                        speedMultiplier = 1.15f,
                    )
                } else {
                    null
                }
            }

            EcosystemCreatureKind.RHINO -> {
                val state = when {
                    !animate -> STATE_IDLE
                    isRetreatingRearView -> STATE_WALK_REAR34
                    else -> STATE_WALK
                }
                val speed = when {
                    !animate -> 1f
                    behavior == CreatureBehaviorState.AGITATED_CHARGE -> 1.45f
                    behavior == CreatureBehaviorState.FLEEING -> 1.30f
                    else -> 1f
                }
                ManifestSpriteRequest(
                    animalId = "rhino",
                    state = state,
                    fallbackState = STATE_WALK,
                    speedMultiplier = speed,
                )
            }

            else -> null
        }
    }
}
