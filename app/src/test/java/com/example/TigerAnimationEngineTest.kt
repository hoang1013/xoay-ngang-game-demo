package com.example

import com.example.model.CreatureBehaviorState
import com.example.model.tiger.TigerAnimState
import com.example.model.tiger.TigerAnimationEngine
import com.example.model.tiger.TigerSheetKind
import com.example.model.tiger.TigerTargetMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TigerAnimationEngineTest {

    @Test
    fun sheets_matchExactRequestedFrameCountsAndDrawableIds() {
        assertEquals(10, TigerSheetKind.WALK.totalFrames)
        assertEquals(5, TigerSheetKind.WALK.columns)
        assertEquals(2, TigerSheetKind.WALK.rows)

        assertEquals(4, TigerSheetKind.REAR_UP.totalFrames)
        assertEquals(4, TigerSheetKind.SCRATCH.totalFrames)
        assertEquals(6, TigerSheetKind.RUN.totalFrames)
        assertEquals(3, TigerSheetKind.RUN.columns)
        assertEquals(2, TigerSheetKind.RUN.rows)

        TigerSheetKind.entries.forEach { sheet ->
            assertTrue(TigerAnimationEngine.drawableResIdFor(sheet) != 0)
        }
    }

    @Test
    fun walkLoop_cyclesAll10FramesHorizontallyAndRepeatsCleanly() {
        var state = TigerAnimationEngine.initialState(TigerTargetMode.WALKING)
        val dtPerFrame = 1f / TigerAnimationEngine.WALK_FPS
        val seen = mutableListOf(state.frameIndex)
        for (i in 1..10) {
            state = TigerAnimationEngine.step(state, TigerTargetMode.WALKING, dtPerFrame + 0.0005f)
            assertEquals(TigerAnimState.WALK_LOOP, state.animState)
            assertEquals(TigerSheetKind.WALK, state.sheet)
            seen += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 0), seen)
    }

    @Test
    fun rearUpThenScratchThenReverseLowerPawsIntoHuntingRun() {
        // 1. Walking tiger approaches tree and begins SCRATCHING_TREE -> MUST rear up 0 -> 1 -> 2 -> 3 first
        var state = TigerAnimationEngine.initialState(TigerTargetMode.WALKING)
        val rearDt = 1f / TigerAnimationEngine.REAR_UP_FPS
        val rearFrames = mutableListOf<Int>()
        for (step in 0 until 4) {
            state = TigerAnimationEngine.step(
                current = state,
                targetMode = TigerTargetMode.SCRATCHING_TREE,
                dtSec = if (step == 0) 0.01f else rearDt,
            )
            assertEquals(TigerAnimState.REARING_UP, state.animState)
            assertEquals(TigerSheetKind.REAR_UP, state.sheet)
            rearFrames += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3), rearFrames)

        // 2. Completing rear-up automatically enters repeating SCRATCH_LOOP (0 -> 1 -> 2 -> 3 -> 0)
        state = TigerAnimationEngine.step(state, TigerTargetMode.SCRATCHING_TREE, rearDt)
        assertEquals(TigerAnimState.SCRATCH_LOOP, state.animState)
        assertEquals(TigerSheetKind.SCRATCH, state.sheet)

        val scratchDt = 1f / TigerAnimationEngine.SCRATCH_FPS
        val scratchSeen = mutableListOf(state.frameIndex)
        for (i in 1..4) {
            state = TigerAnimationEngine.step(state, TigerTargetMode.SCRATCHING_TREE, scratchDt)
            assertEquals(TigerAnimState.SCRATCH_LOOP, state.animState)
            scratchSeen += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 0), scratchSeen)

        // 3. Switching from SCRATCH_LOOP to RUNNING_HUNT MUST reverse rear-up sheet (3 -> 2 -> 1 -> 0) to lower paws!
        val lowerDt = 1f / TigerAnimationEngine.LOWER_PAWS_FPS
        val lowerFrames = mutableListOf<Int>()
        for (step in 0 until 4) {
            state = TigerAnimationEngine.step(
                current = state,
                targetMode = TigerTargetMode.RUNNING_HUNT,
                dtSec = if (step == 0) 0.01f else lowerDt,
            )
            assertEquals(TigerAnimState.LOWERING_PAWS, state.animState)
            assertEquals(TigerSheetKind.REAR_UP, state.sheet)
            lowerFrames += state.frameIndex
        }
        assertEquals(listOf(3, 2, 1, 0), lowerFrames)

        // 4. After both front paws touch down, transitions smoothly into 6-frame hunting RUN_LOOP
        state = TigerAnimationEngine.step(state, TigerTargetMode.RUNNING_HUNT, lowerDt)
        assertEquals(TigerAnimState.RUN_LOOP, state.animState)
        assertEquals(TigerSheetKind.RUN, state.sheet)

        val runDt = 1f / TigerAnimationEngine.RUN_FPS
        val runSeen = mutableListOf(state.frameIndex)
        for (i in 1..6) {
            state = TigerAnimationEngine.step(state, TigerTargetMode.RUNNING_HUNT, runDt)
            assertEquals(TigerAnimState.RUN_LOOP, state.animState)
            runSeen += state.frameIndex
        }
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 0), runSeen)
    }

    @Test
    fun midRearUpInterrupt_reversesSmoothlyFromCurrentFrameAndGuardsInvalidDt() {
        var state = TigerAnimationEngine.initialState(TigerTargetMode.SCRATCHING_TREE)
        // Advance to rear-up frame 2
        state = TigerAnimationEngine.step(state, TigerTargetMode.SCRATCHING_TREE, 0.22f)
        assertEquals(TigerAnimState.REARING_UP, state.animState)
        assertEquals(2, state.frameIndex)

        // Interrupt to WALKING -> reverses smoothly starting from frame 2 down to 1 -> 0 -> WALK_LOOP
        state = TigerAnimationEngine.step(state, TigerTargetMode.WALKING, 0.01f)
        assertEquals(TigerAnimState.LOWERING_PAWS, state.animState)
        assertEquals(2, state.frameIndex)

        // Non-finite / negative dt never throws or corrupts frame indices
        val safeNan = TigerAnimationEngine.step(state, TigerTargetMode.WALKING, Float.NaN)
        assertTrue(safeNan.frameIndex in 0..3)
        val safeInf = TigerAnimationEngine.step(state, TigerTargetMode.WALKING, Float.POSITIVE_INFINITY)
        assertTrue(safeInf.frameIndex in 0..9)
        val safeNeg = TigerAnimationEngine.step(state, TigerTargetMode.WALKING, -5f)
        assertTrue(safeNeg.frameIndex in 0..3)

        // Behavior mapping check
        assertEquals(TigerTargetMode.WALKING, TigerAnimationEngine.targetModeForBehavior(CreatureBehaviorState.APPROACHING_TREE))
        assertEquals(TigerTargetMode.SCRATCHING_TREE, TigerAnimationEngine.targetModeForBehavior(CreatureBehaviorState.ATTACKING_TREE))
        assertEquals(TigerTargetMode.RUNNING_HUNT, TigerAnimationEngine.targetModeForBehavior(CreatureBehaviorState.FLEEING))
        assertEquals(TigerTargetMode.IDLE_STANDING, TigerAnimationEngine.targetModeForBehavior(CreatureBehaviorState.ATTACKING_TREE, animate = false))
    }
}
