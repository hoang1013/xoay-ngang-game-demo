package com.example

import com.example.model.CreatureBehaviorState
import com.example.model.beaver.BeaverAnimState
import com.example.model.beaver.BeaverAnimationEngine
import com.example.model.beaver.BeaverSheetKind
import com.example.model.beaver.BeaverTargetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BeaverAnimationEngineTest {

    @Test
    fun sheets_matchExactRequestedFrameCountsAndDrawableIds() {
        assertEquals(3, BeaverSheetKind.WALK.columns)
        assertEquals(2, BeaverSheetKind.WALK.rows)
        assertEquals(6, BeaverSheetKind.WALK.totalFrames)

        assertEquals(2, BeaverSheetKind.GNAW.columns)
        assertEquals(2, BeaverSheetKind.GNAW.rows)
        assertEquals(4, BeaverSheetKind.GNAW.totalFrames)

        BeaverSheetKind.entries.forEach { sheet ->
            assertTrue(BeaverAnimationEngine.drawableResIdFor(sheet) != 0)
        }
    }

    @Test
    fun walkLoop_cyclesAll6FramesAndRepeatsCleanly() {
        var state = BeaverAnimationEngine.initialState(BeaverTargetMode.WALKING)
        val dtPerFrame = 1f / BeaverAnimationEngine.WALK_FPS
        val seen = mutableListOf(state.frameIndex)
        for (i in 1..6) {
            state = BeaverAnimationEngine.step(state, BeaverTargetMode.WALKING, dtPerFrame + 0.0005f)
            assertEquals(BeaverAnimState.WALK_LOOP, state.animState)
            assertEquals(BeaverSheetKind.WALK, state.sheet)
            seen += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 0), seen)
    }

    @Test
    fun gnawTree_cyclesAll4FramesAndTransitionsCleanlyBetweenWalkAndIdle() {
        var state = BeaverAnimationEngine.initialState(BeaverTargetMode.WALKING)

        // Transition WALKING -> GNAWING_TREE switches immediately to GNAW sheet starting at frame 0
        state = BeaverAnimationEngine.step(state, BeaverTargetMode.GNAWING_TREE, 0.005f)
        assertEquals(BeaverAnimState.GNAW_LOOP, state.animState)
        assertEquals(BeaverSheetKind.GNAW, state.sheet)

        val gnawDt = 1f / BeaverAnimationEngine.GNAW_FPS
        val gnawSeen = mutableListOf(state.frameIndex)
        for (i in 1..4) {
            state = BeaverAnimationEngine.step(state, BeaverTargetMode.GNAWING_TREE, gnawDt + 0.0005f)
            assertEquals(BeaverAnimState.GNAW_LOOP, state.animState)
            assertEquals(BeaverSheetKind.GNAW, state.sheet)
            gnawSeen += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 0), gnawSeen)

        // Transition back to WALKING & IDLE_STANDING
        state = BeaverAnimationEngine.step(state, BeaverTargetMode.WALKING, 0.01f)
        assertEquals(BeaverAnimState.WALK_LOOP, state.animState)
        assertEquals(BeaverSheetKind.WALK, state.sheet)

        state = BeaverAnimationEngine.step(state, BeaverTargetMode.IDLE_STANDING, 0.01f)
        assertEquals(BeaverAnimState.IDLE, state.animState)
        assertEquals(0, state.frameIndex)
    }

    @Test
    fun guardsNonFiniteAndNegativeDtAndMapsBehaviorsCorrectly() {
        val start = BeaverAnimationEngine.initialState(BeaverTargetMode.GNAWING_TREE)
        val safeNan = BeaverAnimationEngine.step(start, BeaverTargetMode.GNAWING_TREE, Float.NaN)
        assertTrue(safeNan.frameIndex in 0..3)
        val safeInf = BeaverAnimationEngine.step(start, BeaverTargetMode.WALKING, Float.POSITIVE_INFINITY)
        assertTrue(safeInf.frameIndex in 0..5)
        val safeNeg = BeaverAnimationEngine.step(start, BeaverTargetMode.GNAWING_TREE, -4f)
        assertTrue(safeNeg.frameIndex in 0..3)

        assertEquals(BeaverTargetMode.WALKING, BeaverAnimationEngine.targetModeForBehavior(CreatureBehaviorState.APPROACHING_TREE))
        assertEquals(BeaverTargetMode.GNAWING_TREE, BeaverAnimationEngine.targetModeForBehavior(CreatureBehaviorState.ATTACKING_TREE))
        assertEquals(BeaverTargetMode.WALKING, BeaverAnimationEngine.targetModeForBehavior(CreatureBehaviorState.FLEEING))
        assertEquals(BeaverTargetMode.IDLE_STANDING, BeaverAnimationEngine.targetModeForBehavior(CreatureBehaviorState.ATTACKING_TREE, animate = false))
    }
}
