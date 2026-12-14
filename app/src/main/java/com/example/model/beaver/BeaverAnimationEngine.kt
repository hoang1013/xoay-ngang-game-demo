package com.example.model.beaver

import com.example.R
import com.example.model.CreatureBehaviorState
import com.example.model.safeCoerceIn
import kotlin.math.floor

/** Spritesheet asset backing each of the 2 Duolingo beaver animations. */
enum class BeaverSheetKind(
    val columns: Int,
    val rows: Int,
    val totalFrames: Int,
) {
    WALK(columns = 3, rows = 2, totalFrames = 6),
    GNAW(columns = 2, rows = 2, totalFrames = 4),
}

/** High-level movement/action target requested by the ecosystem or Journal preview. */
enum class BeaverTargetMode {
    IDLE_STANDING,
    WALKING,
    GNAWING_TREE,
}

/** Internal playback state for the Duolingo beaver spritesheet state machine. */
enum class BeaverAnimState {
    IDLE,
    WALK_LOOP,
    GNAW_LOOP,
}

/** Immutable playback state for the Duolingo beaver spritesheet state machine. */
data class BeaverPlaybackState(
    val animState: BeaverAnimState = BeaverAnimState.IDLE,
    val sheet: BeaverSheetKind = BeaverSheetKind.WALK,
    val frameIndex: Int = 0,
    val stateElapsedSec: Float = 0f,
)

/**
 * Pure-Kotlin state machine driving the Duolingo-style beaver animations:
 * 1. **Walk (`WALK_LOOP`, 6 frames `3x2`)**: smooth repeating waddle across the meadow.
 * 2. **Gnaw tree (`GNAW_LOOP`, 4 frames `2x2`)**: energetic 4-frame tree-chewing chomp cycle
 *    when biting into the Knowledge Tree roots/bark.
 *
 * All frame indices and timing clamps use [safeCoerceIn].
 */
object BeaverAnimationEngine {
    val walkSheetResId: Int = R.drawable.beaver_duolingo_walk_sheet
    val gnawSheetResId: Int = R.drawable.beaver_duolingo_gnaw_sheet

    const val WALK_FPS: Float = 10.0f
    const val GNAW_FPS: Float = 9.0f
    const val CONTENT_FILL_RATIO: Float = 0.96f

    fun drawableResIdFor(sheet: BeaverSheetKind): Int = when (sheet) {
        BeaverSheetKind.WALK -> walkSheetResId
        BeaverSheetKind.GNAW -> gnawSheetResId
    }

    /** Maps an ecosystem [CreatureBehaviorState] to the corresponding [BeaverTargetMode]. */
    fun targetModeForBehavior(
        behavior: CreatureBehaviorState,
        animate: Boolean = true,
    ): BeaverTargetMode {
        if (!animate) return BeaverTargetMode.IDLE_STANDING
        return when (behavior) {
            CreatureBehaviorState.ATTACKING_TREE -> BeaverTargetMode.GNAWING_TREE
            else -> BeaverTargetMode.WALKING
        }
    }

    /** Creates an initial [BeaverPlaybackState] appropriate for [initialTarget]. */
    fun initialState(initialTarget: BeaverTargetMode): BeaverPlaybackState = when (initialTarget) {
        BeaverTargetMode.IDLE_STANDING -> BeaverPlaybackState(
            animState = BeaverAnimState.IDLE,
            sheet = BeaverSheetKind.WALK,
            frameIndex = 0,
            stateElapsedSec = 0f,
        )
        BeaverTargetMode.WALKING -> BeaverPlaybackState(
            animState = BeaverAnimState.WALK_LOOP,
            sheet = BeaverSheetKind.WALK,
            frameIndex = 0,
            stateElapsedSec = 0f,
        )
        BeaverTargetMode.GNAWING_TREE -> BeaverPlaybackState(
            animState = BeaverAnimState.GNAW_LOOP,
            sheet = BeaverSheetKind.GNAW,
            frameIndex = 0,
            stateElapsedSec = 0f,
        )
    }

    /** Advances [current] by [dtSec] toward [targetMode] with [safeCoerceIn] guards. */
    fun step(
        current: BeaverPlaybackState,
        targetMode: BeaverTargetMode,
        dtSec: Float,
    ): BeaverPlaybackState {
        val safeDt = if (dtSec.isFinite() && dtSec > 0f) dtSec.safeCoerceIn(0f, 0.25f) else 0f
        val desiredAnim = when (targetMode) {
            BeaverTargetMode.IDLE_STANDING -> BeaverAnimState.IDLE
            BeaverTargetMode.WALKING -> BeaverAnimState.WALK_LOOP
            BeaverTargetMode.GNAWING_TREE -> BeaverAnimState.GNAW_LOOP
        }

        val resetElapsed = current.animState != desiredAnim
        val nextElapsed = if (resetElapsed) {
            safeDt
        } else {
            (current.stateElapsedSec + safeDt).safeCoerceIn(0f, 1_000_000f)
        }

        return when (desiredAnim) {
            BeaverAnimState.IDLE -> BeaverPlaybackState(
                animState = BeaverAnimState.IDLE,
                sheet = BeaverSheetKind.WALK,
                frameIndex = 0,
                stateElapsedSec = 0f,
            )
            BeaverAnimState.WALK_LOOP -> BeaverPlaybackState(
                animState = BeaverAnimState.WALK_LOOP,
                sheet = BeaverSheetKind.WALK,
                frameIndex = loopFrame(nextElapsed, WALK_FPS, BeaverSheetKind.WALK.totalFrames),
                stateElapsedSec = nextElapsed,
            )
            BeaverAnimState.GNAW_LOOP -> BeaverPlaybackState(
                animState = BeaverAnimState.GNAW_LOOP,
                sheet = BeaverSheetKind.GNAW,
                frameIndex = loopFrame(nextElapsed, GNAW_FPS, BeaverSheetKind.GNAW.totalFrames),
                stateElapsedSec = nextElapsed,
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
