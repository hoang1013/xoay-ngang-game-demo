package com.example

import com.example.model.CreatureBehaviorState
import com.example.model.bear.BearAnimState
import com.example.model.bear.BearAnimationEngine
import com.example.model.bear.BearSheetKind
import com.example.model.bear.BearTargetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BearAnimationEngineTest {

    @Test
    fun sheets_matchExactRequestedFrameCountsAndDrawableIds() {
        assertEquals(4, BearSheetKind.WALK.columns)
        assertEquals(2, BearSheetKind.WALK.rows)
        assertEquals(8, BearSheetKind.WALK.totalFrames)

        assertEquals(3, BearSheetKind.STAND_UP.columns)
        assertEquals(2, BearSheetKind.STAND_UP.rows)
        assertEquals(6, BearSheetKind.STAND_UP.totalFrames)

        assertEquals(2, BearSheetKind.SHAKE_TREE.columns)
        assertEquals(2, BearSheetKind.SHAKE_TREE.rows)
        assertEquals(4, BearSheetKind.SHAKE_TREE.totalFrames)

        BearSheetKind.entries.forEach { sheet ->
            assertTrue(BearAnimationEngine.drawableResIdFor(sheet) != 0)
        }
    }

    @Test
    fun walkLoop_cyclesAll8FramesHorizontallyAndRepeatsCleanly() {
        var state = BearAnimationEngine.initialState(BearTargetMode.WALKING)
        val dtPerFrame = 1f / BearAnimationEngine.WALK_FPS
        val seen = mutableListOf(state.frameIndex)
        for (i in 1..8) {
            state = BearAnimationEngine.step(state, BearTargetMode.WALKING, dtPerFrame + 0.0005f)
            assertEquals(BearAnimState.WALK_LOOP, state.animState)
            assertEquals(BearSheetKind.WALK, state.sheet)
            seen += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7, 0), seen)
    }

    @Test
    fun standUp6FramesThenShakeTree4FramesThenReverseSitDownBackToWalk() {
        // 1. Walking bear approaches tree and starts SHAKING_TREE -> stands up through all 6 frames (0..5)
        var state = BearAnimationEngine.initialState(BearTargetMode.WALKING)
        val standDt = 1f / BearAnimationEngine.STAND_UP_FPS
        val standFrames = mutableListOf<Int>()
        for (step in 0 until 6) {
            state = BearAnimationEngine.step(
                current = state,
                targetMode = BearTargetMode.SHAKING_TREE,
                dtSec = if (step == 0) 0.005f else standDt + 0.0005f,
            )
            assertEquals(BearAnimState.STANDING_UP, state.animState)
            assertEquals(BearSheetKind.STAND_UP, state.sheet)
            standFrames += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 4, 5), standFrames)

        // 2. Completing stand-up enters repeating 4-frame tree-shaking loop (0 -> 1 -> 2 -> 3 -> 0)
        state = BearAnimationEngine.step(state, BearTargetMode.SHAKING_TREE, standDt + 0.001f)
        assertEquals(BearAnimState.SHAKE_LOOP, state.animState)
        assertEquals(BearSheetKind.SHAKE_TREE, state.sheet)

        val shakeDt = 1f / BearAnimationEngine.SHAKE_FPS
        val shakeSeen = mutableListOf(state.frameIndex)
        for (i in 1..4) {
            state = BearAnimationEngine.step(state, BearTargetMode.SHAKING_TREE, shakeDt + 0.0005f)
            assertEquals(BearAnimState.SHAKE_LOOP, state.animState)
            shakeSeen += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 0), shakeSeen)

        // 3. Leaving tree (WALKING) reverses STAND_UP sheet cleanly (5 -> 4 -> 3 -> 2 -> 1 -> 0)
        val sitDt = 1f / BearAnimationEngine.SIT_DOWN_FPS
        val sitFrames = mutableListOf<Int>()
        for (step in 0 until 6) {
            state = BearAnimationEngine.step(
                current = state,
                targetMode = BearTargetMode.WALKING,
                dtSec = if (step == 0) 0.005f else sitDt + 0.0005f,
            )
            assertEquals(BearAnimState.SITTING_DOWN, state.animState)
            assertEquals(BearSheetKind.STAND_UP, state.sheet)
            sitFrames += state.frameIndex
        }
        assertEquals(listOf(5, 4, 3, 2, 1, 0), sitFrames)

        // 4. Touching down enters all-fours WALK_LOOP
        state = BearAnimationEngine.step(state, BearTargetMode.WALKING, sitDt + 0.001f)
        assertEquals(BearAnimState.WALK_LOOP, state.animState)
        assertEquals(BearSheetKind.WALK, state.sheet)
    }

    @Test
    fun midTransitionInterrupts_reverseOrResumeFromCurrentFrameAndGuardInvalidDt() {
        var state = BearAnimationEngine.initialState(BearTargetMode.SHAKING_TREE)
        // Advance to STAND_UP frame 3 (0.34s * 9fps); split into 2 steps because step() clamps dt to 0.25s
        state = BearAnimationEngine.step(state, BearTargetMode.SHAKING_TREE, 0.17f)
        state = BearAnimationEngine.step(state, BearTargetMode.SHAKING_TREE, 0.17f)
        assertEquals(BearAnimState.STANDING_UP, state.animState)
        assertEquals(3, state.frameIndex)

        // Interrupt to WALKING -> reverses smoothly starting at frame 3
        state = BearAnimationEngine.step(state, BearTargetMode.WALKING, 0.005f)
        assertEquals(BearAnimState.SITTING_DOWN, state.animState)
        assertEquals(3, state.frameIndex)

        // Step down one frame to 2, then interrupt back to SHAKING_TREE -> resumes standing up from frame 2
        state = BearAnimationEngine.step(state, BearTargetMode.WALKING, 1f / BearAnimationEngine.SIT_DOWN_FPS + 0.001f)
        assertEquals(2, state.frameIndex)
        state = BearAnimationEngine.step(state, BearTargetMode.SHAKING_TREE, 0.001f)
        assertEquals(BearAnimState.STANDING_UP, state.animState)
        assertEquals(2, state.frameIndex)

        // NaN, Infinity, negative dt never throw or escape valid bounds
        val safeNan = BearAnimationEngine.step(state, BearTargetMode.WALKING, Float.NaN)
        assertTrue(safeNan.frameIndex in 0..5)
        val safeInf = BearAnimationEngine.step(state, BearTargetMode.WALKING, Float.POSITIVE_INFINITY)
        assertTrue(safeInf.frameIndex in 0..7)
        val safeNeg = BearAnimationEngine.step(state, BearTargetMode.WALKING, -3f)
        assertTrue(safeNeg.frameIndex in 0..5)

        // Behavior mapping check
        assertEquals(BearTargetMode.WALKING, BearAnimationEngine.targetModeForBehavior(CreatureBehaviorState.APPROACHING_TREE))
        assertEquals(BearTargetMode.SHAKING_TREE, BearAnimationEngine.targetModeForBehavior(CreatureBehaviorState.ATTACKING_TREE))
        assertEquals(BearTargetMode.WALKING, BearAnimationEngine.targetModeForBehavior(CreatureBehaviorState.FLEEING))
        assertEquals(BearTargetMode.IDLE_STANDING, BearAnimationEngine.targetModeForBehavior(CreatureBehaviorState.ATTACKING_TREE, animate = false))
    }
}
