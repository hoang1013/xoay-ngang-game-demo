package com.example

import com.example.model.eagle.EagleAnimationEngine
import com.example.model.eagle.EagleFlightMotion
import com.example.model.eagle.EagleSheetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EagleAnimationEngineTest {

    @Test
    fun soaringPatrol_glidesMostlyFor2To3SecondsThenExecutesTwoFlapCycles() {
        assertTrue(EagleAnimationEngine.GLIDE_HOLD_SEC in 2.0f..3.0f)
        assertEquals(2, EagleAnimationEngine.FLAP_BURST_CYCLES)
        assertTrue(EagleAnimationEngine.soarSheetResId != 0)
        assertTrue(EagleAnimationEngine.swoopSheetResId != 0)

        // Throughout the initial 2.5s glide window, wings stay outstretched & NOT flapping
        for (step in 0..24) {
            val t = step * 0.10f
            val pose = EagleAnimationEngine.resolveSoarPatrolPose(elapsedSec = t)
            assertEquals(EagleSheetKind.SOAR, pose.sheet)
            assertEquals(EagleAnimationEngine.FRAME_SOAR_GLIDE, pose.frameIndex)
            assertFalse(pose.isFlapping)
            assertFalse(pose.isBankingTurn)
        }

        // Sample the 2-cycle flap burst (2.50s .. 3.38s) finely and count distinct UP & DOWN strokes
        var upBursts = 0
        var downBursts = 0
        var prevFrame = -1
        var t = EagleAnimationEngine.GLIDE_HOLD_SEC + 0.01f
        while (t < EagleAnimationEngine.SOAR_FULL_PERIOD_SEC - 0.005f) {
            val pose = EagleAnimationEngine.resolveSoarPatrolPose(elapsedSec = t)
            assertTrue("Expected flapping during burst at t=$t", pose.isFlapping)
            if (pose.frameIndex == EagleAnimationEngine.FRAME_SOAR_FLAP_UP && prevFrame != pose.frameIndex) {
                upBursts++
            }
            if (pose.frameIndex == EagleAnimationEngine.FRAME_SOAR_FLAP_DOWN && prevFrame != pose.frameIndex) {
                downBursts++
            }
            prevFrame = pose.frameIndex
            t += 0.02f
        }
        assertEquals("Should execute exactly 2 flap upstrokes per burst", 2, upBursts)
        assertEquals("Should execute exactly 2 flap downstrokes per burst", 2, downBursts)

        // Immediately after the 2 flap cycles, returns smoothly to outstretched gliding
        val postBurst = EagleAnimationEngine.resolveSoarPatrolPose(
            elapsedSec = EagleAnimationEngine.SOAR_FULL_PERIOD_SEC + 0.15f,
        )
        assertEquals(EagleAnimationEngine.FRAME_SOAR_GLIDE, postBurst.frameIndex)
        assertFalse(postBurst.isFlapping)
    }

    @Test
    fun soaringPatrol_bankingTurnImmediatelyHaltsFlappingAndTiltsWings() {
        // Even if the turn happens right in the middle of a flap burst (t = 2.65s), flapping MUST stop!
        val turningPose = EagleAnimationEngine.resolveSoarPatrolPose(
            elapsedSec = EagleAnimationEngine.GLIDE_HOLD_SEC + 0.15f,
            turnElapsedSec = EagleAnimationEngine.TURN_BANK_DURATION_SEC * 0.5f,
        )
        assertEquals(EagleSheetKind.SOAR, turningPose.sheet)
        assertEquals(EagleAnimationEngine.FRAME_SOAR_BANK_TURN, turningPose.frameIndex)
        assertTrue(turningPose.isBankingTurn)
        assertFalse("Eagle MUST stop flapping while banking to turn around", turningPose.isFlapping)
        assertTrue("Wings should visibly tilt during banking turn", turningPose.tiltDeg < -10f)
        assertTrue("Perspective scale should smoothly compress during turn", turningPose.perspectiveScaleX < 0.85f)
    }

    @Test
    fun swoopDive_tucksWingsDownParabolaThenFlaresTalonsNearPreyAndFlapsAwayCarrying() {
        // Early/mid parabolic dive (0..0.72): wings partially tucked, pitched downward, talons not extended yet
        val divingPose = EagleAnimationEngine.resolvePose(
            motion = EagleFlightMotion.SWOOP_DIVE,
            elapsedSec = 1.0f,
            diveProgress = 0.35f,
        )
        assertEquals(EagleSheetKind.SWOOP, divingPose.sheet)
        assertEquals(EagleAnimationEngine.FRAME_SWOOP_TUCK, divingPose.frameIndex)
        assertFalse(divingPose.isFlapping)
        assertFalse(divingPose.isTalonsExtended)
        assertTrue("Nose should pitch down while diving", divingPose.tiltDeg > 5f)

        // Near prey (>= 0.72): opens wings to flap/pull up and reaches talons down to clasp prey
        val grabPose = EagleAnimationEngine.resolvePose(
            motion = EagleFlightMotion.SWOOP_DIVE,
            elapsedSec = 1.4f,
            diveProgress = 0.80f,
        )
        assertEquals(EagleSheetKind.SWOOP, grabPose.sheet)
        assertEquals(EagleAnimationEngine.FRAME_SWOOP_TALON_GRAB, grabPose.frameIndex)
        assertTrue(grabPose.isFlapping)
        assertTrue(grabPose.isTalonsExtended)

        // Carrying prey away: talons gripping prey while flapping powerfully UP <-> DOWN
        val carryUp = EagleAnimationEngine.resolvePose(
            motion = EagleFlightMotion.CARRY_PREY_AWAY,
            elapsedSec = 0.08f,
            isCarryingPrey = true,
        )
        val carryDown = EagleAnimationEngine.resolvePose(
            motion = EagleFlightMotion.CARRY_PREY_AWAY,
            elapsedSec = 0.28f,
            isCarryingPrey = true,
        )
        assertEquals(EagleSheetKind.SWOOP, carryUp.sheet)
        assertEquals(EagleAnimationEngine.FRAME_SWOOP_CARRY_UP, carryUp.frameIndex)
        assertEquals(EagleAnimationEngine.FRAME_SWOOP_CARRY_DOWN, carryDown.frameIndex)
        assertTrue(carryUp.isFlapping && carryUp.isTalonsExtended)
        assertTrue(carryDown.isFlapping && carryDown.isTalonsExtended)
        assertTrue("Eagle should pitch slightly upward when flying away with prey", carryUp.tiltDeg < 0f)
    }

    @Test
    fun parabolicTrajectories_curveSmoothlyAndGuardNonFiniteInputs() {
        val (startX, startY) = EagleAnimationEngine.computeParabolicDivePoint(0.2f, 0.2f, 0.8f, 0.8f, 0f)
        val (midX, midY) = EagleAnimationEngine.computeParabolicDivePoint(0.2f, 0.2f, 0.8f, 0.8f, 0.5f)
        val (endX, endY) = EagleAnimationEngine.computeParabolicDivePoint(0.2f, 0.2f, 0.8f, 0.8f, 1f)

        assertEquals(0.2f, startX, 0.001f)
        assertEquals(0.2f, startY, 0.001f)
        assertEquals(0.5f, midX, 0.001f)
        // Parabolic dive drops steeper initially and flattens toward prey: 0.2 + 0.6 * 0.75 = 0.65 > linear 0.5
        assertEquals(0.65f, midY, 0.001f)
        assertEquals(0.8f, endX, 0.001f)
        assertEquals(0.8f, endY, 0.001f)

        val (_, climbMidY) = EagleAnimationEngine.computeParabolicClimbPoint(0.8f, 0.8f, 0.5f, 0.2f, 0.5f)
        // Parabolic climb starts horizontal from prey then climbs steeply: 0.8 - 0.6 * 0.25 = 0.65
        assertEquals(0.65f, climbMidY, 0.001f)

        // NaN / Infinity inputs never throw or produce NaN outputs
        val (nanX, nanY) = EagleAnimationEngine.computeParabolicDivePoint(Float.NaN, Float.POSITIVE_INFINITY, 0.5f, 0.8f, Float.NaN)
        assertTrue(nanX.isFinite() && nanY.isFinite())
        val safePose = EagleAnimationEngine.resolvePose(
            motion = EagleFlightMotion.SWOOP_DIVE,
            elapsedSec = Float.NaN,
            turnElapsedSec = Float.POSITIVE_INFINITY,
            diveProgress = Float.NaN,
        )
        assertTrue(safePose.tiltDeg.isFinite() && safePose.perspectiveScaleX.isFinite())
    }
}
