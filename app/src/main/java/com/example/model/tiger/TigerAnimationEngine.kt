package com.example.model.tiger

import com.example.R
import com.example.model.CreatureBehaviorState
import com.example.model.safeCoerceIn
import kotlin.math.floor

/** Spritesheet asset backing each of the 4 Duolingo Tiger animations. */
enum class TigerSheetKind(
    val columns: Int,
    val rows: Int,
    val totalFrames: Int,
) {
    WALK(columns = 5, rows = 2, totalFrames = 10),
    REAR_UP(columns = 2, rows = 2, totalFrames = 4),
    SCRATCH(columns = 2, rows = 2, totalFrames = 4),
    RUN(columns = 3, rows = 2, totalFrames = 6),
}

/** High-level movement/action target requested by the game loop. */
enum class TigerTargetMode {
    IDLE_STANDING,
    WALKING,
    SCRATCHING_TREE,
    RUNNING_HUNT,
}

/** Internal animation state machine ensuring smooth reversible transitions onto/off the tree trunk. */
enum class TigerAnimState {
    IDLE,
    WALK_LOOP,
    REARING_UP,
    SCRATCH_LOOP,
    LOWERING_PAWS,
    RUN_LOOP,
}

/** Immutable playback state for the Duolingo Tiger spritesheet state machine. */
data class TigerPlaybackState(
    val animState: TigerAnimState = TigerAnimState.IDLE,
    val sheet: TigerSheetKind = TigerSheetKind.REAR_UP,
    val frameIndex: Int = 0,
    val stateElapsedSec: Float = 0f,
    val pendingTarget: TigerTargetMode = TigerTargetMode.IDLE_STANDING,
)

/**
 * Pure-Kotlin state machine driving the 4 Duolingo-style Tiger animations:
 * 1. **Walk (`WALK_LOOP`, 10 frames `5x2`)**: smooth repeating horizontal walk cycle.
 * 2. **Raise / Lower 2 Front Paws (`REARING_UP` 0->3 / `LOWERING_PAWS` 3->0, 4 frames `2x2`)**:
 *    plays forward to lift both front paws onto the tree trunk, and plays **strictly in reverse**
 *    to lower both front paws cleanly back onto the ground before walking or running away.
 * 3. **Scratch Tree (`SCRATCH_LOOP`, 4 frames `2x2`)**: repeating tree-scratch loop that begins
 *    only after the tiger has finished raising both front paws onto the trunk.
 * 4. **Hunting Run (`RUN_LOOP`, 6 frames `3x2`)**: repeating energetic 6-frame gallop for hunting/chasing.
 *
 * All frame indices and elapsed timings are clamped via [safeCoerceIn].
 */
object TigerAnimationEngine {
    val walkSheetResId: Int = R.drawable.tiger_duolingo_walk_sheet
    val rearUpSheetResId: Int = R.drawable.tiger_duolingo_rear_up_sheet
    val scratchSheetResId: Int = R.drawable.tiger_duolingo_scratch_sheet
    val runSheetResId: Int = R.drawable.tiger_duolingo_run_sheet

    const val WALK_FPS: Float = 12.0f
    const val REAR_UP_FPS: Float = 10.0f
    const val LOWER_PAWS_FPS: Float = 11.0f
    const val SCRATCH_FPS: Float = 7.5f
    const val RUN_FPS: Float = 13.0f

    const val CONTENT_FILL_RATIO: Float = 0.96f

    fun drawableResIdFor(sheet: TigerSheetKind): Int = when (sheet) {
        TigerSheetKind.WALK -> walkSheetResId
        TigerSheetKind.REAR_UP -> rearUpSheetResId
        TigerSheetKind.SCRATCH -> scratchSheetResId
        TigerSheetKind.RUN -> runSheetResId
    }

    /** Maps an ecosystem [CreatureBehaviorState] to the corresponding [TigerTargetMode]. */
    fun targetModeForBehavior(
        behavior: CreatureBehaviorState,
        animate: Boolean = true,
    ): TigerTargetMode {
        if (!animate) return TigerTargetMode.IDLE_STANDING
        return when (behavior) {
            CreatureBehaviorState.ATTACKING_TREE -> TigerTargetMode.SCRATCHING_TREE
            CreatureBehaviorState.FLEEING,
            CreatureBehaviorState.AGITATED_CHARGE,
            -> TigerTargetMode.RUNNING_HUNT
            CreatureBehaviorState.APPROACHING_TREE,
            CreatureBehaviorState.ROAMING,
            -> TigerTargetMode.WALKING
            else -> TigerTargetMode.WALKING
        }
    }

    /** Creates an initial [TigerPlaybackState] appropriate for [initialTarget]. */
    fun initialState(initialTarget: TigerTargetMode): TigerPlaybackState = when (initialTarget) {
        TigerTargetMode.IDLE_STANDING -> TigerPlaybackState(
            animState = TigerAnimState.IDLE,
            sheet = TigerSheetKind.REAR_UP,
            frameIndex = 0,
            stateElapsedSec = 0f,
            pendingTarget = initialTarget,
        )
        TigerTargetMode.WALKING -> TigerPlaybackState(
            animState = TigerAnimState.WALK_LOOP,
            sheet = TigerSheetKind.WALK,
            frameIndex = 0,
            stateElapsedSec = 0f,
            pendingTarget = initialTarget,
        )
        TigerTargetMode.SCRATCHING_TREE -> TigerPlaybackState(
            animState = TigerAnimState.REARING_UP,
            sheet = TigerSheetKind.REAR_UP,
            frameIndex = 0,
            stateElapsedSec = 0f,
            pendingTarget = initialTarget,
        )
        TigerTargetMode.RUNNING_HUNT -> TigerPlaybackState(
            animState = TigerAnimState.RUN_LOOP,
            sheet = TigerSheetKind.RUN,
            frameIndex = 0,
            stateElapsedSec = 0f,
            pendingTarget = initialTarget,
        )
    }

    /**
     * Advances [current] by [dtSec] toward [targetMode]:
     * - Entering `SCRATCHING_TREE` from ground always plays `REARING_UP` (`0 -> 1 -> 2 -> 3`) first,
     *   then seamlessly loops `SCRATCH_LOOP` (`0 -> 1 -> 2 -> 3 -> 0`).
     * - Leaving `SCRATCH_LOOP` (or mid `REARING_UP`) always reverses `LOWERING_PAWS` (`3 -> 2 -> 1 -> 0`)
     *   to put both front paws down off the tree before transitioning to `WALK_LOOP`, `RUN_LOOP`, or `IDLE`.
     */
    fun step(
        current: TigerPlaybackState,
        targetMode: TigerTargetMode,
        dtSec: Float,
    ): TigerPlaybackState {
        val safeDt = if (dtSec.isFinite() && dtSec > 0f) dtSec.safeCoerceIn(0f, 0.25f) else 0f
        var state = handleModeTransition(current, targetMode)
        val nextElapsed = (state.stateElapsedSec + safeDt).safeCoerceIn(0f, 1_000_000f)

        return when (state.animState) {
            TigerAnimState.IDLE -> state.copy(
                sheet = TigerSheetKind.REAR_UP,
                frameIndex = 0,
                stateElapsedSec = 0f,
                pendingTarget = targetMode,
            )

            TigerAnimState.WALK_LOOP -> {
                val frame = loopFrame(nextElapsed, WALK_FPS, TigerSheetKind.WALK.totalFrames)
                state.copy(
                    sheet = TigerSheetKind.WALK,
                    frameIndex = frame,
                    stateElapsedSec = nextElapsed,
                    pendingTarget = targetMode,
                )
            }

            TigerAnimState.RUN_LOOP -> {
                val frame = loopFrame(nextElapsed, RUN_FPS, TigerSheetKind.RUN.totalFrames)
                state.copy(
                    sheet = TigerSheetKind.RUN,
                    frameIndex = frame,
                    stateElapsedSec = nextElapsed,
                    pendingTarget = targetMode,
                )
            }

            TigerAnimState.REARING_UP -> {
                val total = TigerSheetKind.REAR_UP.totalFrames
                val rawStep = floor((nextElapsed * REAR_UP_FPS).toDouble()).toInt()
                if (rawStep >= total) {
                    // Finished lifting both front paws onto the tree -> begin repeating scratch loop!
                    val overflow = (nextElapsed - total / REAR_UP_FPS).safeCoerceIn(0f, 1f)
                    TigerPlaybackState(
                        animState = TigerAnimState.SCRATCH_LOOP,
                        sheet = TigerSheetKind.SCRATCH,
                        frameIndex = loopFrame(overflow, SCRATCH_FPS, TigerSheetKind.SCRATCH.totalFrames),
                        stateElapsedSec = overflow,
                        pendingTarget = targetMode,
                    )
                } else {
                    state.copy(
                        sheet = TigerSheetKind.REAR_UP,
                        frameIndex = rawStep.safeCoerceIn(0, total - 1),
                        stateElapsedSec = nextElapsed,
                        pendingTarget = targetMode,
                    )
                }
            }

            TigerAnimState.SCRATCH_LOOP -> {
                val frame = loopFrame(nextElapsed, SCRATCH_FPS, TigerSheetKind.SCRATCH.totalFrames)
                state.copy(
                    sheet = TigerSheetKind.SCRATCH,
                    frameIndex = frame,
                    stateElapsedSec = nextElapsed,
                    pendingTarget = targetMode,
                )
            }

            TigerAnimState.LOWERING_PAWS -> {
                val total = TigerSheetKind.REAR_UP.totalFrames
                val rawStep = floor((nextElapsed * LOWER_PAWS_FPS).toDouble()).toInt()
                if (rawStep >= total) {
                    // Both front paws are back on the ground -> enter target grounded locomotion!
                    val overflow = (nextElapsed - total / LOWER_PAWS_FPS).safeCoerceIn(0f, 1f)
                    enterGroundedState(targetMode, overflow)
                } else {
                    // Strictly reverse playback: 3 -> 2 -> 1 -> 0
                    val reversedFrame = (total - 1 - rawStep).safeCoerceIn(0, total - 1)
                    state.copy(
                        sheet = TigerSheetKind.REAR_UP,
                        frameIndex = reversedFrame,
                        stateElapsedSec = nextElapsed,
                        pendingTarget = targetMode,
                    )
                }
            }
        }
    }

    private fun handleModeTransition(
        current: TigerPlaybackState,
        targetMode: TigerTargetMode,
    ): TigerPlaybackState {
        return when (current.animState) {
            TigerAnimState.IDLE,
            TigerAnimState.WALK_LOOP,
            TigerAnimState.RUN_LOOP,
            -> when (targetMode) {
                TigerTargetMode.SCRATCHING_TREE -> TigerPlaybackState(
                    animState = TigerAnimState.REARING_UP,
                    sheet = TigerSheetKind.REAR_UP,
                    frameIndex = 0,
                    stateElapsedSec = 0f,
                    pendingTarget = targetMode,
                )
                TigerTargetMode.IDLE_STANDING -> if (current.animState == TigerAnimState.IDLE) {
                    current
                } else {
                    enterGroundedState(targetMode, 0f)
                }
                TigerTargetMode.WALKING -> if (current.animState == TigerAnimState.WALK_LOOP) {
                    current
                } else {
                    enterGroundedState(targetMode, 0f)
                }
                TigerTargetMode.RUNNING_HUNT -> if (current.animState == TigerAnimState.RUN_LOOP) {
                    current
                } else {
                    enterGroundedState(targetMode, 0f)
                }
            }

            TigerAnimState.SCRATCH_LOOP -> if (targetMode == TigerTargetMode.SCRATCHING_TREE) {
                current
            } else {
                // Start reversing rear-up sheet from frame 3 -> 2 -> 1 -> 0 to lower both front paws off tree
                TigerPlaybackState(
                    animState = TigerAnimState.LOWERING_PAWS,
                    sheet = TigerSheetKind.REAR_UP,
                    frameIndex = TigerSheetKind.REAR_UP.totalFrames - 1,
                    stateElapsedSec = 0f,
                    pendingTarget = targetMode,
                )
            }

            TigerAnimState.REARING_UP -> if (targetMode == TigerTargetMode.SCRATCHING_TREE) {
                current
            } else {
                // Smoothly reverse from the exact current rear-up frame back down to 0
                val total = TigerSheetKind.REAR_UP.totalFrames
                val clampedFrame = current.frameIndex.safeCoerceIn(0, total - 1)
                val reverseStepsAlreadyDone = (total - 1 - clampedFrame).safeCoerceIn(0, total - 1)
                TigerPlaybackState(
                    animState = TigerAnimState.LOWERING_PAWS,
                    sheet = TigerSheetKind.REAR_UP,
                    frameIndex = clampedFrame,
                    stateElapsedSec = reverseStepsAlreadyDone / LOWER_PAWS_FPS,
                    pendingTarget = targetMode,
                )
            }

            TigerAnimState.LOWERING_PAWS -> if (targetMode == TigerTargetMode.SCRATCHING_TREE) {
                // Smoothly resume raising from the exact current frame back up toward 3
                val total = TigerSheetKind.REAR_UP.totalFrames
                val clampedFrame = current.frameIndex.safeCoerceIn(0, total - 1)
                TigerPlaybackState(
                    animState = TigerAnimState.REARING_UP,
                    sheet = TigerSheetKind.REAR_UP,
                    frameIndex = clampedFrame,
                    stateElapsedSec = clampedFrame / REAR_UP_FPS,
                    pendingTarget = targetMode,
                )
            } else {
                current.copy(pendingTarget = targetMode)
            }
        }
    }

    private fun enterGroundedState(
        targetMode: TigerTargetMode,
        elapsedSec: Float,
    ): TigerPlaybackState {
        val safeElapsed = if (elapsedSec.isFinite() && elapsedSec >= 0f) elapsedSec else 0f
        return when (targetMode) {
            TigerTargetMode.IDLE_STANDING -> TigerPlaybackState(
                animState = TigerAnimState.IDLE,
                sheet = TigerSheetKind.REAR_UP,
                frameIndex = 0,
                stateElapsedSec = 0f,
                pendingTarget = targetMode,
            )
            TigerTargetMode.WALKING -> TigerPlaybackState(
                animState = TigerAnimState.WALK_LOOP,
                sheet = TigerSheetKind.WALK,
                frameIndex = loopFrame(safeElapsed, WALK_FPS, TigerSheetKind.WALK.totalFrames),
                stateElapsedSec = safeElapsed,
                pendingTarget = targetMode,
            )
            TigerTargetMode.RUNNING_HUNT -> TigerPlaybackState(
                animState = TigerAnimState.RUN_LOOP,
                sheet = TigerSheetKind.RUN,
                frameIndex = loopFrame(safeElapsed, RUN_FPS, TigerSheetKind.RUN.totalFrames),
                stateElapsedSec = safeElapsed,
                pendingTarget = targetMode,
            )
            TigerTargetMode.SCRATCHING_TREE -> TigerPlaybackState(
                animState = TigerAnimState.REARING_UP,
                sheet = TigerSheetKind.REAR_UP,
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
