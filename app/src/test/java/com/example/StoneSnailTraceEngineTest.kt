package com.example

import androidx.compose.ui.geometry.Size
import com.example.model.stone.CameraTransition
import com.example.model.stone.GameStateGuard
import com.example.model.stone.NUMBER_PATHS
import com.example.model.stone.SnailTraceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StoneSnailTraceEngineTest {

    @Test
    fun numberPaths_coverAllDigits0To9_withinNormalizedBounds() {
        for (digit in 0..9) {
            val pts = NUMBER_PATHS.waypointsFor(digit)
            assertTrue("Digit $digit should have >= 6 waypoints", pts.size >= 6)
            for (p in pts) {
                assertTrue("Digit $digit x out of [0,1]: ${p.x}", p.x in 0f..1f)
                assertTrue("Digit $digit y out of [0,1]: ${p.y}", p.y in 0f..1f)
            }
        }
    }

    @Test
    fun gameStateGuard_triggersOnlyOnSecondWrongAttempt_andBlocksOverlap() {
        val initial = GameStateGuard.GuardState(targetNumber = 2)
        assertTrue(GameStateGuard.canStartStoneSnailTrace(initial))

        // Wrong attempt #1 must NOT open mini-game
        val d1 = GameStateGuard.simulateWrongAttempt(initial, 1)
        assertTrue(d1 is GameStateGuard.WrongAttemptDecision.StayInMainScene)
        val afterWrong1 = (d1 as GameStateGuard.WrongAttemptDecision.StayInMainScene).nextState
        assertEquals(1, afterWrong1.wrongAttempts)
        assertNull(afterWrong1.activeMinigame)

        // When another minigame/event is running, wrong attempt #2 MUST be blocked by StateGuard
        val busy = GameStateGuard.setOtherActivityRunning(afterWrong1, true)
        assertFalse(GameStateGuard.canStartStoneSnailTrace(busy))
        val dBlocked = GameStateGuard.simulateWrongAttempt(busy, 2)
        assertTrue(dBlocked is GameStateGuard.WrongAttemptDecision.StayInMainScene)
        assertTrue((dBlocked as GameStateGuard.WrongAttemptDecision.StayInMainScene).wasBlockedByGuard)
        assertNull(dBlocked.nextState.activeMinigame)

        // Clearing busy flag allows wrong attempt #2 to launch STONE_SNAIL_TRACE and lock world input
        val clear = GameStateGuard.setOtherActivityRunning(afterWrong1, false)
        val d2 = GameStateGuard.simulateWrongAttempt(clear, 2)
        assertTrue(d2 is GameStateGuard.WrongAttemptDecision.LaunchStoneSnailTrace)
        val launched = (d2 as GameStateGuard.WrongAttemptDecision.LaunchStoneSnailTrace).nextState
        assertEquals(GameStateGuard.MINIGAME_STONE_SNAIL_TRACE, launched.activeMinigame)
        assertTrue(launched.isWorldInteractionLocked)

        // Exiting preserves targetNumber=2 so child can feed it into tree, then resets state cleanly
        val afterExit = GameStateGuard.onExitTransitionComplete(
            GameStateGuard.onStartExitTransition(
                GameStateGuard.onEnterTransitionComplete(launched),
            ),
        )
        assertEquals(2, afterExit.targetNumber)
        assertTrue(afterExit.awaitingCorrectPickAfterTrace)
        assertNull(afterExit.activeMinigame)
        assertEquals(0, afterExit.wrongAttempts)

        val afterFed = GameStateGuard.onCorrectNumberFedToTree(afterExit)
        assertEquals(0, afterFed.wrongAttempts)
        assertNull(afterFed.activeMinigame)
        assertFalse(afterFed.awaitingCorrectPickAfterTrace)
    }

    @Test
    fun cameraTransition_interpolatesObliqueToTopDownInAbout07Seconds() {
        var cam = CameraTransition.startEnter(CameraTransition.CameraState())
        val viewport = Size(1280f, 720f)
        val startPose = CameraTransition.resolvePose(cam, viewport)

        // Step 0.72s in 0.02s increments -> reaches STONE_TOP_DOWN
        var entered = false
        repeat(36) {
            val res = CameraTransition.step(cam, 0.02f)
            cam = res.nextState
            if (res.justFinishedEntering) entered = true
        }
        assertTrue(entered)
        assertEquals(CameraTransition.Phase.STONE_TOP_DOWN, cam.phase)
        val topDownPose = CameraTransition.resolvePose(cam, viewport)
        assertTrue(topDownPose.verticalTiltFactor > startPose.verticalTiltFactor)
        assertTrue(topDownPose.stoneSideDepthPx < startPose.stoneSideDepthPx)
        assertTrue(topDownPose.stoneWidthPx > startPose.stoneWidthPx)
    }

    @Test
    fun snailTraceEngine_preservesProgressOnLift_eatsGrass_andCelebratesOnComplete() {
        var trace = SnailTraceEngine.createForDigit(2)
        val startPt = trace.densePoints.first()
        trace = SnailTraceEngine.onPointerDown(trace, startPt)
        assertTrue(trace.isDragging)

        // Trace halfway through the dense path -> finger advances immediately while snail trails behind
        val halfIndex = trace.densePoints.size / 2
        for (i in 1..halfIndex) {
            trace = SnailTraceEngine.onPointerMove(trace, trace.densePoints[i]).nextState
        }
        assertTrue(trace.fingerTargetProgress > 0.4f)
        assertTrue(trace.currentProgress < trace.fingerTargetProgress)

        // Step ~1.4s so the snail smoothly catches up to the player's finger and eats halfway grass
        repeat(70) {
            trace = SnailTraceEngine.step(trace, 0.02f).nextState
        }
        val midIndex = trace.currentDenseIndex
        val midEaten = trace.eatenTuftCount
        assertTrue(midIndex > 0)
        assertTrue(midEaten > 0)

        // Lift finger: progress and eaten grass must remain intact
        trace = SnailTraceEngine.onPointerUp(trace)
        assertFalse(trace.isDragging)
        assertEquals(midIndex, trace.currentDenseIndex)
        assertEquals(midEaten, trace.eatenTuftCount)

        // Touch near finger head/snail again and finish tracing to 1.0
        trace = SnailTraceEngine.onPointerDown(trace, trace.snailPos)
        assertTrue(trace.isDragging)
        for (i in (midIndex + 1)..trace.densePoints.lastIndex) {
            trace = SnailTraceEngine.onPointerMove(trace, trace.densePoints[i]).nextState
        }
        assertTrue(trace.isFingerCompleted)

        // Snail smoothly crawls the final ~1-2s behind the finger to finish & celebrate
        var completedNow = false
        repeat(110) {
            val tick = SnailTraceEngine.step(trace, 0.02f)
            trace = tick.nextState
            if (tick.justCompletedDigit) completedNow = true
        }
        assertTrue(completedNow)
        assertTrue(trace.isCompleted)
        assertTrue(trace.isCelebrating)
        assertEquals(trace.grassTufts.size, trace.eatenTuftCount)

        // Step celebration timer (~1.05s) -> signals celebration finished
        var celebDone = false
        repeat(60) {
            val tick = SnailTraceEngine.step(trace, 0.02f)
            trace = tick.nextState
            if (tick.celebrationJustFinished) celebDone = true
        }
        assertTrue(celebDone)
    }
}
