package com.example.model.bear

import com.example.R
import com.example.model.CreatureBehaviorState
import com.example.model.safeCoerceIn
import kotlin.math.floor

/** Spritesheet asset backing each of the 3 Duolingo chubby brown bear animations. */
enum class BearSheetKind(
    val columns: Int,
    val rows: Int,
    val totalFrames: Int,
) {
    WALK(columns = 4, rows = 2, totalFrames = 8),
    STAND_UP(columns = 3, rows = 2, totalFrames = 6),
    SHAKE_TREE(columns = 2, rows = 2, totalFrames = 4),
}

/** High-level movement/action target requested by the ecosystem or Journal preview. */
enum class BearTargetMode {
    IDLE_STANDING,
    WALKING,
    SHAKING_TREE,
}

/** Internal animation state machine ensuring smooth transitions up onto & down off the tree trunk. */
enum class BearAnimState {
    IDLE,
    WALK_LOOP,
    STANDING_UP,
    SHAKE_LOOP,
    SITTING_DOWN,
}

/** Immutable playback state for the Duolingo brown bear spritesheet state machine. */
data class BearPlaybackState(
    val animState: BearAnimState = BearAnimState.IDLE,
    val sheet: BearSheetKind = BearSheetKind.STAND_UP,
    val frameIndex: Int = 0,
    val stateElapsedSec: Float = 0f,
    val pendingTarget: BearTargetMode = BearTargetMode.IDLE_STANDING,
)

/**
 * Pure-Kotlin state machine driving the 3 Duolingo-style chubby brown bear animations:
 * 1. **Walk on all fours (`WALK_LOOP`, 8 frames `4x2`)**: smooth repeating horizontal walk cycle.
 * 2. **Stand up onto tree / sit back down (`STANDING_UP` 0->5 / `SITTING_DOWN` 5->0, 6 frames `3x2`)**:
 *    transitions from all-fours to bracing both front paws against the tree trunk, and plays
 *    cleanly in reverse (`5 -> 4 -> 3 -> 2 -> 1 -> 0`) when returning to all-fours locomotion.
 * 3. **Shake tree (`SHAKE_LOOP`, 4 frames `2x2`)**: horizontal tree-pushing shake loop active
 *    once the bear has braced upright against the tree.
 *
 * Every frame index and timing clamp uses [safeCoerceIn].
 */
object BearAnimationEngine {
    val walkSheetResId: Int = R.drawable.bear_duolingo_walk_sheet
    val standUpSheetResId: Int = R.drawable.bear_duolingo_stand_up_sheet
    val shakeSheetResId: Int = R.drawable.bear_duolingo_shake_sheet

    const val WALK_FPS: Float = 10.0f
    const val STAND_UP_FPS: Float = 9.0f
    const val SIT_DOWN_FPS: Float = 10.0f
    const val SHAKE_FPS: Float = 7.5f

    const val CONTENT_FILL_RATIO: Float = 0.96f

    fun drawableResIdFor(sheet: BearSheetKind): Int = when (sheet) {
        BearSheetKind.WALK -> walkSheetResId
        BearSheetKind.STAND_UP -> standUpSheetResId
        BearSheetKind.SHAKE_TREE -> shakeSheetResId
    }

    /** Maps an ecosystem [CreatureBehaviorState] to the corresponding [BearTargetMode]. */
    fun targetModeForBehavior(
        behavior: CreatureBehaviorState,
        animate: Boolean = true,
    ): BearTargetMode {
        if (!animate) return BearTargetMode.IDLE_STANDING
        return when (behavior) {
            CreatureBehaviorState.ATTACKING_TREE -> BearTargetMode.SHAKING_TREE
            else -> BearTargetMode.WALKING
        }
    }

    /** Creates an initial [BearPlaybackState] appropriate for [initialTarget]. */
    fun initialState(initialTarget: BearTargetMode): BearPlaybackState = when (initialTarget) {
        BearTargetMode.IDLE_STANDING -> BearPlaybackState(
            animState = BearAnimState.IDLE,
            sheet = BearSheetKind.STAND_UP,
            frameIndex = 0,
            stateElapsedSec = 0f,
            pendingTarget = initialTarget,
        )
        BearTargetMode.WALKING -> BearPlaybackState(
            animState = BearAnimState.WALK_LOOP,
            sheet = BearSheetKind.WALK,
            frameIndex = 0,
            stateElapsedSec = 0f,
            pendingTarget = initialTarget,
        )
        BearTargetMode.SHAKING_TREE -> BearPlaybackState(
            animState = BearAnimState.STANDING_UP,
            sheet = BearSheetKind.STAND_UP,
            frameIndex = 0,
            stateElapsedSec = 0f,
            pendingTarget = initialTarget,
        )
    }

    /**
     * Advances [current] by [dtSec] toward [targetMode]:
     * - Entering [BearTargetMode.SHAKING_TREE] plays `STANDING_UP` (`0 -> 5`) first, then seamlessly
     *   loops `SHAKE_LOOP` (`0 -> 3`).
     * - Leaving `SHAKE_LOOP` (or mid `STANDING_UP`) plays `SITTING_DOWN` (`5 -> 0` or current frame
     *   back to `0`) before entering `WALK_LOOP` or `IDLE`.
     */
    fun step(
        current: BearPlaybackState,
        targetMode: BearTargetMode,
        dtSec: Float,
    ): BearPlaybackState {
        val safeDt = if (dtSec.isFinite() && dtSec > 0f) dtSec.safeCoerceIn(0f, 0.25f) else 0f
        val state = handleModeTransition(current, targetMode)
        val nextElapsed = (state.stateElapsedSec + safeDt).safeCoerceIn(0f, 1_000_000f)

        return when (state.animState) {
            BearAnimState.IDLE -> state.copy(
                sheet = BearSheetKind.STAND_UP,
                frameIndex = 0,
                stateElapsedSec = 0f,
                pendingTarget = targetMode,
            )

            BearAnimState.WALK_LOOP -> {
                val frame = loopFrame(nextElapsed, WALK_FPS, BearSheetKind.WALK.totalFrames)
                state.copy(
                    sheet = BearSheetKind.WALK,
                    frameIndex = frame,
                    stateElapsedSec = nextElapsed,
                    pendingTarget = targetMode,
                )
            }

            BearAnimState.STANDING_UP -> {
                val total = BearSheetKind.STAND_UP.totalFrames
                val rawStep = floor((nextElapsed * STAND_UP_FPS).toDouble()).toInt()
                if (rawStep >= total) {
                    val overflow = (nextElapsed - total / STAND_UP_FPS).safeCoerceIn(0f, 1f)
                    BearPlaybackState(
                        animState = BearAnimState.SHAKE_LOOP,
                        sheet = BearSheetKind.SHAKE_TREE,
                        frameIndex = loopFrame(overflow, SHAKE_FPS, BearSheetKind.SHAKE_TREE.totalFrames),
                        stateElapsedSec = overflow,
                        pendingTarget = targetMode,
                    )
                } else {
                    state.copy(
                        sheet = BearSheetKind.STAND_UP,
                        frameIndex = rawStep.safeCoerceIn(0, total - 1),
                        stateElapsedSec = nextElapsed,
                        pendingTarget = targetMode,
                    )
                }
            }

            BearAnimState.SHAKE_LOOP -> {
                val frame = loopFrame(nextElapsed, SHAKE_FPS, BearSheetKind.SHAKE_TREE.totalFrames)
                state.copy(
                    sheet = BearSheetKind.SHAKE_TREE,
                    frameIndex = frame,
                    stateElapsedSec = nextElapsed,
                    pendingTarget = targetMode,
                )
            }

            BearAnimState.SITTING_DOWN -> {
                val total = BearSheetKind.STAND_UP.totalFrames
                val rawStep = floor((nextElapsed * SIT_DOWN_FPS).toDouble()).toInt()
                if (rawStep >= total) {
                    val overflow = (nextElapsed - total / SIT_DOWN_FPS).safeCoerceIn(0f, 1f)
                    enterGroundedState(targetMode, overflow)
                } else {
                    val reversedFrame = (total - 1 - rawStep).safeCoerceIn(0, total - 1)
                    state.copy(
                        sheet = BearSheetKind.STAND_UP,
                        frameIndex = reversedFrame,
                        stateElapsedSec = nextElapsed,
                        pendingTarget = targetMode,
                    )
                }
            }
        }
    }

    private fun handleModeTransition(
        current: BearPlaybackState,
        targetMode: BearTargetMode,
    ): BearPlaybackState {
        return when (current.animState) {
            BearAnimState.IDLE,
            BearAnimState.WALK_LOOP,
            -> when (targetMode) {
                BearTargetMode.SHAKING_TREE -> BearPlaybackState(
                    animState = BearAnimState.STANDING_UP,
                    sheet = BearSheetKind.STAND_UP,
                    frameIndex = 0,
                    stateElapsedSec = 0f,
                    pendingTarget = targetMode,
                )
                BearTargetMode.IDLE_STANDING -> if (current.animState == BearAnimState.IDLE) {
                    current
                } else {
                    enterGroundedState(targetMode, 0f)
                }
                BearTargetMode.WALKING -> if (current.animState == BearAnimState.WALK_LOOP) {
                    current
                } else {
                    enterGroundedState(targetMode, 0f)
                }
            }

            BearAnimState.SHAKE_LOOP -> if (targetMode == BearTargetMode.SHAKING_TREE) {
                current
            } else {
                BearPlaybackState(
                    animState = BearAnimState.SITTING_DOWN,
                    sheet = BearSheetKind.STAND_UP,
                    frameIndex = BearSheetKind.STAND_UP.totalFrames - 1,
                    stateElapsedSec = 0f,
                    pendingTarget = targetMode,
                )
            }

            BearAnimState.STANDING_UP -> if (targetMode == BearTargetMode.SHAKING_TREE) {
                current
            } else {
                val total = BearSheetKind.STAND_UP.totalFrames
                val clampedFrame = current.frameIndex.safeCoerceIn(0, total - 1)
                val reverseStepsAlreadyDone = (total - 1 - clampedFrame).safeCoerceIn(0, total - 1)
                BearPlaybackState(
                    animState = BearAnimState.SITTING_DOWN,
                    sheet = BearSheetKind.STAND_UP,
                    frameIndex = clampedFrame,
                    stateElapsedSec = reverseStepsAlreadyDone / SIT_DOWN_FPS,
                    pendingTarget = targetMode,
                )
            }

            BearAnimState.SITTING_DOWN -> if (targetMode == BearTargetMode.SHAKING_TREE) {
                val total = BearSheetKind.STAND_UP.totalFrames
                val clampedFrame = current.frameIndex.safeCoerceIn(0, total - 1)
                BearPlaybackState(
                    animState = BearAnimState.STANDING_UP,
                    sheet = BearSheetKind.STAND_UP,
                    frameIndex = clampedFrame,
                    stateElapsedSec = clampedFrame / STAND_UP_FPS,
                    pendingTarget = targetMode,
                )
            } else {
                current.copy(pendingTarget = targetMode)
            }
        }
    }

    private fun enterGroundedState(
        targetMode: BearTargetMode,
        elapsedSec: Float,
    ): BearPlaybackState {
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec >= 0f) elapsedSec else 0f
        return when (targetMode) {
            BearTargetMode.IDLE_STANDING -> BearPlaybackState(
                animState = BearAnimState.IDLE,
                sheet = BearSheetKind.STAND_UP,
                frameIndex = 0,
                stateElapsedSec = 0f,
                pendingTarget = targetMode,
            )
            BearTargetMode.WALKING -> BearPlaybackState(
                animState = BearAnimState.WALK_LOOP,
                sheet = BearSheetKind.WALK,
                frameIndex = loopFrame(safeElapsed, WALK_FPS, BearSheetKind.WALK.totalFrames),
                stateElapsedSec = safeElapsed,
                pendingTarget = targetMode,
            )
            BearTargetMode.SHAKING_TREE -> BearPlaybackState(
                animState = BearAnimState.STANDING_UP,
                sheet = BearSheetKind.STAND_UP,
                frameIndex = 0,
                stateElapsedSec = 0f,
                pendingTarget = targetMode,
            )
        }
    }

    private fun loopFrame(elapsedSec: Float, fps: Float, totalFrames: Int): Int {
        val safeTotal = totalFrames.safeCoerceIn(1, 32)
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec > 0f) elapsedSec else 0f
        val safeFps = if (fps.isFinite()) fps.safeCoerceIn(1f, 60f) else 10f
        val step = floor((safeElapsed * safeFps).toDouble()).toLong().coerceAtLeast(0L)
        return (step % safeTotal.toLong()).toInt().safeCoerceIn(0, safeTotal - 1)
    }
}
