package com.example

import com.example.audio.ParrotAudioProcessor
import com.example.audio.ParrotVadProcessor
import com.example.model.SkyParrotEngine
import com.example.model.SkyParrotMimicState
import com.example.model.SkyParrotPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class ParrotVoiceMimicTest {

    private fun makeToneChunk(
        amplitude: Float,
        durationMs: Int = 50,
        sampleRate: Int = ParrotAudioProcessor.RECORD_SAMPLE_RATE,
        freqHz: Double = 440.0,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            (sin(2.0 * PI * freqHz * t) * amplitude * 32767.0)
                .toInt()
                .coerceIn(-32767, 32767)
                .toShort()
        }
    }

    private fun makeSilentChunk(
        durationMs: Int = 50,
        sampleRate: Int = ParrotAudioProcessor.RECORD_SAMPLE_RATE,
    ): ShortArray = ShortArray((sampleRate * durationMs) / 1000)

    @Test
    fun vadRejectsShortClickOrTapUnder0_25Seconds() {
        val vad = ParrotVadProcessor()
        val tapChunk = makeToneChunk(amplitude = 0.40f, durationMs = 50)
        val silenceChunk = makeSilentChunk(durationMs = 50)

        // 0.15s burst (< 0.25s minimum voiced duration)
        repeat(3) {
            val res = vad.processFrame(tapChunk)
            assertEquals(SkyParrotPhase.LISTENING, res.phase)
            assertNull(res.readyClipToMimic)
        }

        // Feed 0.70s of silence (>= 0.65s silence commit) -> should discard, NOT play!
        var producedClip: ShortArray? = null
        repeat(14) {
            val res = vad.processFrame(silenceChunk)
            if (res.readyClipToMimic != null) producedClip = res.readyClipToMimic
        }

        assertNull("Short <0.25s sound must be rejected without playback", producedClip)
        assertEquals(SkyParrotPhase.IDLE_GLIDING, vad.phase)
    }

    @Test
    fun vadIgnoresSteadyLowBackgroundFanNoise() {
        val vad = ParrotVadProcessor()
        val fanChunk = makeToneChunk(amplitude = 0.018f, durationMs = 50, freqHz = 120.0)

        repeat(40) { // 2.0 seconds of low fan hum
            val res = vad.processFrame(fanChunk)
            assertEquals(SkyParrotPhase.IDLE_GLIDING, res.phase)
            assertNull(res.readyClipToMimic)
        }
    }

    @Test
    fun vadCommitsRecordingAfter0_65SecondsOfConsecutiveSilence() {
        val vad = ParrotVadProcessor()
        val voiceChunk = makeToneChunk(amplitude = 0.35f, durationMs = 50, freqHz = 520.0)
        val silenceChunk = makeSilentChunk(durationMs = 50)

        // 0.50s of toddler speech (>= 0.25s)
        repeat(10) {
            val res = vad.processFrame(voiceChunk)
            assertEquals(SkyParrotPhase.LISTENING, res.phase)
            assertNull(res.readyClipToMimic)
            assertTrue("Smoothed mic level should rise during speech", res.smoothedMicLevel > 0f)
        }

        // 0.60s silence -> should STILL be listening (not yet reached 0.65s)
        repeat(12) {
            val res = vad.processFrame(silenceChunk)
            assertEquals(SkyParrotPhase.LISTENING, res.phase)
            assertNull(res.readyClipToMimic)
        }

        // 13th 50ms silent chunk hits 0.65s -> commits clip and transitions to MIMICKING!
        val commitRes = vad.processFrame(silenceChunk)
        assertEquals(SkyParrotPhase.MIMICKING, commitRes.phase)
        assertNotNull("Expected processed helium PCM clip at 0.65s silence", commitRes.readyClipToMimic)
        assertTrue(commitRes.readyClipToMimic!!.isNotEmpty())
        assertTrue(commitRes.peakVoiceLevel > 0.3f)
    }

    @Test
    fun vadAutoCommitsAt4_5SecondCeiling() {
        val vad = ParrotVadProcessor()
        val voiceChunk = makeToneChunk(amplitude = 0.30f, durationMs = 50, freqHz = 480.0)

        var committedClip: ShortArray? = null
        var chunksFed = 0
        // Feed up to 5.0 seconds of continuous voice (100 x 50ms)
        while (chunksFed < 100 && committedClip == null) {
            val res = vad.processFrame(voiceChunk)
            chunksFed++
            if (res.readyClipToMimic != null) {
                committedClip = res.readyClipToMimic
            }
        }

        assertNotNull("Expected auto-commit at 4.5s max ceiling", committedClip)
        assertEquals(SkyParrotPhase.MIMICKING, vad.phase)
        assertTrue("Should commit around 4.5s (<= 90 chunks of 50ms), got $chunksFed", chunksFed <= 90)
    }

    @Test
    fun vadLocksOutInputDuringMimickingAnd0_35SecondCooldown() {
        val vad = ParrotVadProcessor()
        val loudVoice = makeToneChunk(amplitude = 0.55f, durationMs = 50, freqHz = 600.0)
        val silence = makeSilentChunk(durationMs = 50)

        // Trigger valid clip into MIMICKING
        repeat(8) { vad.processFrame(loudVoice) }
        var enteredMimic = false
        repeat(15) {
            if (vad.processFrame(silence).readyClipToMimic != null) {
                enteredMimic = true
            }
        }
        assertTrue(enteredMimic)
        assertEquals(SkyParrotPhase.MIMICKING, vad.phase)

        // Loud audio arriving while MIMICKING must be strictly ignored
        repeat(10) {
            val res = vad.processFrame(loudVoice)
            assertEquals(SkyParrotPhase.MIMICKING, res.phase)
            assertEquals(0f, res.smoothedMicLevel, 0.0001f)
            assertNull(res.readyClipToMimic)
        }

        // Finish playback -> enters mandatory 0.35s COOLDOWN
        vad.onPlaybackFinished()
        assertEquals(SkyParrotPhase.COOLDOWN, vad.phase)

        // Loud echo during first 0.30s (6 x 50ms) must stay locked in COOLDOWN
        repeat(6) {
            val res = vad.processFrame(loudVoice)
            assertEquals(SkyParrotPhase.COOLDOWN, res.phase)
            assertEquals(0f, res.smoothedMicLevel, 0.0001f)
            assertNull(res.readyClipToMimic)
        }

        // 7th 50ms chunk reaches 0.35s cooldown expiry -> returns cleanly to IDLE_GLIDING (still ignoring that chunk)
        val exitCooldownRes = vad.processFrame(loudVoice)
        assertEquals(SkyParrotPhase.IDLE_GLIDING, exitCooldownRes.phase)
        assertNull(exitCooldownRes.readyClipToMimic)

        // Next loud frame AFTER cooldown ends is accepted normally
        val nextListen = vad.processFrame(loudVoice)
        assertEquals(SkyParrotPhase.LISTENING, nextListen.phase)
    }

    @Test
    fun audioProcessorTrimsSilenceAppliesFadeAndNormalizesQuietVoice() {
        val leadSilence = makeSilentChunk(durationMs = 400)
        val quietVoice = makeToneChunk(amplitude = 0.09f, durationMs = 300, freqHz = 500.0)
        val tailSilence = makeSilentChunk(durationMs = 400)
        val raw = ShortArray(leadSilence.size + quietVoice.size + tailSilence.size)
        System.arraycopy(leadSilence, 0, raw, 0, leadSilence.size)
        System.arraycopy(quietVoice, 0, raw, leadSilence.size, quietVoice.size)
        System.arraycopy(tailSilence, 0, raw, leadSilence.size + quietVoice.size, tailSilence.size)

        val processed = ParrotAudioProcessor.processForHeliumPlayback(raw)
        assertTrue("Excess silence should be trimmed", processed.size < raw.size)
        assertEquals("First sample should fade in from 0", 0, processed.first().toInt())
        assertEquals("Last sample should fade out to 0", 0, processed.last().toInt())

        val rawPeak = raw.maxOf { abs(it.toInt()) }
        val processedPeak = processed.maxOf { abs(it.toInt()) }
        assertTrue(
            "Quiet voice should be boosted by soft gain (rawPeak=$rawPeak, processedPeak=$processedPeak)",
            processedPeak > rawPeak * 2,
        )
        assertTrue("Soft limiter must prevent digital clipping", processedPeak <= 32767)
        assertEquals(24_800, ParrotAudioProcessor.PLAYBACK_SAMPLE_RATE)
    }

    @Test
    fun skyParrotSpawns3To5BubblesTriggersFlipOnLoudVoiceAndPopAwards5Xp() {
        var uid = 100L
        val rng = Random(42)

        // 1. Loud speech causes cloud parting during LISTENING
        val loudListening = SkyParrotMimicState(
            phase = SkyParrotPhase.LISTENING,
            micLevel = 0.80f,
            isMicPermissionGranted = true,
        )
        val steppedLoud = SkyParrotEngine.step(loudListening, dt = 0.05f)
        assertTrue("Loud voice (>0.55f) should part sky clouds", steppedLoud.cloudPartOffset > 0f)

        // 2. Entering MIMICKING with high peakVoiceLevel spawns 3..5 rainbow bubbles & triggers 360-deg flip
        val mimicking = SkyParrotEngine.onStartMimicking(
            state = steppedLoud,
            peakVoiceLevel = 0.78f,
            nextUid = { uid++ },
            random = rng,
        )
        assertEquals(SkyParrotPhase.MIMICKING, mimicking.phase)
        assertTrue(
            "Expected 3..5 bubbles, got ${mimicking.musicBubbles.size}",
            mimicking.musicBubbles.size in SkyParrotEngine.MIN_MIMIC_BUBBLES..SkyParrotEngine.MAX_MIMIC_BUBBLES,
        )
        assertTrue("High peakVoiceLevel should trigger 360-degree celebratory flip", mimicking.isFlipping)

        // 3. Tapping a bubble pops it, emits star sparkles, and rewards +5 XP
        val targetBubble = mimicking.musicBubbles.first()
        val popResult = SkyParrotEngine.popBubble(
            state = mimicking,
            bubbleUid = targetBubble.uid,
            nextUid = { uid++ },
            random = rng,
        )
        assertNotNull(popResult)
        assertEquals(SkyParrotEngine.BUBBLE_POP_XP_REWARD, popResult!!.xpReward)
        assertEquals(5, popResult.xpReward)
        assertEquals(mimicking.musicBubbles.size - 1, popResult.nextState.musicBubbles.size)
        assertFalse(popResult.nextState.musicBubbles.any { it.uid == targetBubble.uid })
        assertTrue("Popping bubble should burst star sparkles", popResult.nextState.popSparkles.isNotEmpty())
        assertTrue("Popping bubble should emit +5 XP float", popResult.nextState.xpFloats.isNotEmpty())
    }
}
