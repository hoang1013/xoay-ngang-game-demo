package com.example

import com.example.model.stream.StreamLilyPadPhysics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamLilyPadPhysicsTest {

    @Test
    fun `water current offset drifts downstream, rebounds to anchor, and sways laterally`() {
        val offsets = (0..80).map { step ->
            val t = step * 0.1f
            StreamLilyPadPhysics.computeWaterCurrentOffset(
                padId = 4,
                timeSec = t,
                widthPx = 120f,
                heightPx = 82f,
                flowTangentX = 0.25f,
                windStrength = 0.2f,
            )
        }

        val minY = offsets.minOf { it.second }
        val maxY = offsets.maxOf { it.second }
        val minX = offsets.minOf { it.first }
        val maxX = offsets.maxOf { it.first }

        // Downstream push (> 0) and elastic rebound near or slightly past anchor (<= 0.5f)
        assertTrue("Expected positive downstream current drift, maxY=$maxY", maxY > 4f)
        assertTrue("Expected spring return toward initial anchor, minY=$minY", minY <= 0.5f)

        // Side-to-side gentle lateral movement in both directions
        assertTrue("Expected leftward sway, minX=$minX", minX < -3f)
        assertTrue("Expected rightward sway, maxX=$maxX", maxX > 3f)
    }

    @Test
    fun `landing bounce dips downward, rebounds upward lightly, and settles to zero`() {
        val start = StreamLilyPadPhysics.computeLandingBounceFactor(0f)
        val dipPeak = (1..15).maxOf { i ->
            StreamLilyPadPhysics.computeLandingBounceFactor(i * 0.02f)
        }
        val reboundMin = (16..42).minOf { i ->
            StreamLilyPadPhysics.computeLandingBounceFactor(i * 0.02f)
        }
        val afterEnd = StreamLilyPadPhysics.computeLandingBounceFactor(
            StreamLilyPadPhysics.LANDING_BOUNCE_DURATION_SEC + 0.05f,
        )

        assertEquals(0f, start, 0.001f)
        assertTrue("Expected downward dip on landing, dipPeak=$dipPeak", dipPeak > 0.35f)
        assertTrue("Expected gentle upward rebound after dip, reboundMin=$reboundMin", reboundMin < -0.05f)
        assertTrue("Rebound should remain gentle, reboundMin=$reboundMin", reboundMin > -0.35f)
        assertEquals(0f, afterEnd, 0.0001f)
    }

    @Test
    fun `computePadMotion and computeFrogLandingDipPx synchronize dip and ripple cleanly`() {
        val padMotion = StreamLilyPadPhysics.computePadMotion(
            padId = 2,
            timeSec = 1.2f,
            widthPx = 110f,
            heightPx = 75f,
            flowTangentX = 0.1f,
            windStrength = 0.15f,
            landingElapsedSec = 0.12f,
        )
        val restingMotion = StreamLilyPadPhysics.computePadMotion(
            padId = 2,
            timeSec = 1.2f,
            widthPx = 110f,
            heightPx = 75f,
            flowTangentX = 0.1f,
            windStrength = 0.15f,
            landingElapsedSec = -1f,
        )

        assertTrue("Pad must dip downward right after frog landing", padMotion.offsetYPx > restingMotion.offsetYPx)
        assertTrue("Pad must emit water ripple during bounce", padMotion.rippleProgress in 0.01f..0.99f)
        assertTrue("Pad scaleX squashes wider slightly under weight", padMotion.scaleX >= restingMotion.scaleX)
        assertTrue("Pad scaleY compresses slightly under weight", padMotion.scaleY <= restingMotion.scaleY)

        val frogDip = StreamLilyPadPhysics.computeFrogLandingDipPx(
            celebrateSec = StreamLilyPadPhysics.FROG_LANDING_CELEBRATE_SEC - 0.12f,
            frogVisualPx = 80f,
        )
        assertTrue("Frog Y dip must track downward dip at peak impact", frogDip > 2f)
        assertEquals(0f, StreamLilyPadPhysics.computeFrogLandingDipPx(0f, 80f), 0.0001f)
    }

    @Test
    fun `physics functions safely handle NaN and infinite inputs via safeCoerceIn`() {
        val motion = StreamLilyPadPhysics.computePadMotion(
            padId = 0,
            timeSec = Float.NaN,
            widthPx = Float.POSITIVE_INFINITY,
            heightPx = Float.NEGATIVE_INFINITY,
            flowTangentX = Float.NaN,
            windStrength = Float.NaN,
            landingElapsedSec = Float.NaN,
        )
        assertTrue(motion.offsetXPx.isFinite())
        assertTrue(motion.offsetYPx.isFinite())
        assertTrue(motion.scaleX.isFinite())
        assertTrue(motion.scaleY.isFinite())
        assertTrue(motion.rotationDeg.isFinite())
        assertTrue(motion.rippleProgress.isFinite())

        val frogDip = StreamLilyPadPhysics.computeFrogLandingDipPx(Float.NaN, Float.POSITIVE_INFINITY)
        assertEquals(0f, frogDip, 0.0001f)
    }
}
