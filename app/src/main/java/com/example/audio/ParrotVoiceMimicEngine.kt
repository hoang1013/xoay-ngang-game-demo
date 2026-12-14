package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.example.model.SkyParrotPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Snapshot emitted continuously by [ParrotVoiceMimicEngine] to drive Parrot animation, sound waves,
 * beak flapping, and rainbow music bubble bursts.
 */
data class ParrotEngineSnapshot(
    val phase: SkyParrotPhase = SkyParrotPhase.IDLE_GLIDING,
    val micLevel: Float = 0f,
    val playbackLevel: Float = 0f,
    val peakVoiceLevel: Float = 0f,
    val mimicEventId: Long = 0L,
)

/**
 * Result of stepping a single PCM frame through [ParrotVadProcessor].
 */
data class ParrotVadStepResult(
    val phase: SkyParrotPhase,
    val smoothedMicLevel: Float,
    val peakVoiceLevel: Float,
    val readyClipToMimic: ShortArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParrotVadStepResult) return false
        return phase == other.phase &&
            smoothedMicLevel == other.smoothedMicLevel &&
            peakVoiceLevel == other.peakVoiceLevel &&
            readyClipToMimic.contentEquals(other.readyClipToMimic)
    }

    override fun hashCode(): Int {
        var result = phase.hashCode()
        result = 31 * result + smoothedMicLevel.hashCode()
        result = 31 * result + peakVoiceLevel.hashCode()
        result = 31 * result + (readyClipToMimic?.contentHashCode() ?: 0)
        return result
    }
}

/**
 * Pure-Kotlin PCM post-processing utilities for helium playback:
 * trims excess leading/trailing silence, applies soft gain normalization so soft toddler voices
 * sound bright and clear without clipping, and ramps 15ms fade-in/fade-out edges cleanly.
 */
object ParrotAudioProcessor {
    const val RECORD_SAMPLE_RATE: Int = 16_000
    const val HELIUM_PITCH_FACTOR: Float = 1.55f
    const val PLAYBACK_SAMPLE_RATE: Int = 24_800 // Effective 16000 * 1.55 helium pitch rate
    const val HARDWARE_PLAYBACK_SAMPLE_RATE: Int = 24_000 // Standard Android AudioTrack HAL rate
    const val FADE_DURATION_MS: Int = 15
    const val TRIM_WINDOW_SAMPLES: Int = 160 // 10ms @ 16kHz
    const val TRIM_LEAD_PAD_SAMPLES: Int = 640 // 40ms natural lead-in
    const val TRIM_TAIL_PAD_SAMPLES: Int = 960 // 60ms natural tail-out

    /**
     * Computes normalized RMS amplitude in `[0f..1f]` for [length] samples of 16-bit PCM.
     */
    fun computeNormalizedRms(samples: ShortArray, offset: Int = 0, length: Int = samples.size): Float {
        if (length <= 0 || offset < 0 || offset + length > samples.size) return 0f
        var sumSq = 0.0
        val end = offset + length
        for (i in offset until end) {
            val v = samples[i] / 32768.0
            sumSq += v * v
        }
        return sqrt(sumSq / length).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Trims excess leading/trailing silence, applies soft gain normalization + gentle soft-knee
     * limiting, and applies a 15ms linear fade-in and fade-out.
     */
    fun processForHeliumPlayback(
        rawSamples: ShortArray,
        sampleRate: Int = RECORD_SAMPLE_RATE,
        noiseFloorRms: Float = 0.015f,
    ): ShortArray {
        if (rawSamples.isEmpty()) return ShortArray(0)

        val trimmed = trimSilence(rawSamples, noiseFloorRms)
        if (trimmed.isEmpty()) return ShortArray(0)

        val normalized = applySoftGainNormalization(trimmed)
        applyEdgeFadesInPlace(normalized, sampleRate = sampleRate, fadeMs = FADE_DURATION_MS)
        return normalized
    }

    fun trimSilence(
        rawSamples: ShortArray,
        noiseFloorRms: Float = 0.015f,
    ): ShortArray {
        if (rawSamples.size <= TRIM_WINDOW_SAMPLES * 2) return rawSamples.copyOf()
        val trimThreshold = max(0.018f, noiseFloorRms * 1.45f + 0.006f)

        var firstActive = -1
        var lastActive = -1
        var pos = 0
        while (pos < rawSamples.size) {
            val len = min(TRIM_WINDOW_SAMPLES, rawSamples.size - pos)
            val rms = computeNormalizedRms(rawSamples, pos, len)
            if (rms >= trimThreshold) {
                if (firstActive < 0) firstActive = pos
                lastActive = pos + len
            }
            pos += TRIM_WINDOW_SAMPLES
        }
        if (firstActive < 0 || lastActive <= firstActive) {
            return rawSamples.copyOf()
        }
        val start = (firstActive - TRIM_LEAD_PAD_SAMPLES).coerceAtLeast(0)
        val end = (lastActive + TRIM_TAIL_PAD_SAMPLES).coerceAtMost(rawSamples.size)
        return rawSamples.copyOfRange(start, end)
    }

    fun applySoftGainNormalization(
        samples: ShortArray,
        targetPeak: Float = 0.84f,
        maxGain: Float = 3.6f,
    ): ShortArray {
        if (samples.isEmpty()) return ShortArray(0)
        var peakAbs = 0
        for (s in samples) {
            val a = abs(s.toInt())
            if (a > peakAbs) peakAbs = a
        }
        if (peakAbs <= 1) return samples.copyOf()

        val peakNorm = peakAbs / 32768f
        val gain = (targetPeak / peakNorm).coerceIn(0.85f, maxGain)
        val out = ShortArray(samples.size)
        for (i in samples.indices) {
            val boosted = (samples[i] / 32768f) * gain
            // Soft-knee saturation prevents harsh digital clipping on sudden toddler giggles/shouts
            val limited = if (abs(boosted) <= 0.82f) {
                boosted
            } else {
                0.82f * (if (boosted >= 0f) 1f else -1f) +
                    0.16f * tanh(((boosted - 0.82f * (if (boosted >= 0f) 1f else -1f)) / 0.18f).toDouble()).toFloat()
            }
            out[i] = (limited * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    fun applyEdgeFadesInPlace(
        samples: ShortArray,
        sampleRate: Int = RECORD_SAMPLE_RATE,
        fadeMs: Int = FADE_DURATION_MS,
    ) {
        if (samples.isEmpty()) return
        val requestedFadeSamples = ((sampleRate * fadeMs) / 1000).coerceAtLeast(1)
        val fadeLen = min(requestedFadeSamples, samples.size / 2)
        if (fadeLen <= 0) return

        for (i in 0 until fadeLen) {
            val factor = i.toFloat() / fadeLen.toFloat()
            samples[i] = (samples[i] * factor).toInt().coerceIn(-32767, 32767).toShort()
            val tailIdx = samples.size - 1 - i
            samples[tailIdx] = (samples[tailIdx] * factor).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /**
     * Software-resamples 16-bit mono PCM recorded at [sourceRate] so playing the returned array on
     * a standard hardware [targetRate] (e.g. `24_000 Hz` or `16_000 Hz`) achieves an exact
     * [pitchFactor] (default `1.55x`) helium pitch shift without relying on odd hardware sample
     * rates (like `24_800 Hz`) that may be rejected by device AudioFlinger/HAL implementations.
     */
    fun resampleForHeliumPitch(
        samples: ShortArray,
        sourceRate: Int = RECORD_SAMPLE_RATE,
        targetRate: Int = HARDWARE_PLAYBACK_SAMPLE_RATE,
        pitchFactor: Float = HELIUM_PITCH_FACTOR,
    ): ShortArray {
        if (samples.isEmpty() || sourceRate <= 0 || targetRate <= 0) return ShortArray(0)
        if (samples.size == 1) return samples.copyOf()
        val safePitch = if (pitchFactor.isFinite()) pitchFactor.coerceIn(0.5f, 3.0f) else HELIUM_PITCH_FACTOR
        val step = (sourceRate.toDouble() * safePitch.toDouble()) / targetRate.toDouble()
        if (!step.isFinite() || step <= 0.0) return samples.copyOf()
        val outLen = ((samples.size - 1) / step).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val lastIdx = samples.size - 1
        for (i in 0 until outLen) {
            val srcPos = i * step
            val idx0 = srcPos.toInt().coerceIn(0, lastIdx)
            val idx1 = (idx0 + 1).coerceAtMost(lastIdx)
            val frac = (srcPos - idx0).coerceIn(0.0, 1.0)
            val interpolated = samples[idx0] * (1.0 - frac) + samples[idx1] * frac
            out[i] = interpolated.toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }
}

/**
 * Pure-Kotlin real-time Voice Activity Detection (VAD) and RAM ring/clip state machine.
 * Designed for deterministic unit testing and real-time audio capture on [Dispatchers.IO].
 *
 * Key rules:
 * - Adaptive ambient noise floor filters steady fan/room hum while staying sensitive to 2–5yo voices.
 * - Captures into RAM up to [MAX_RECORD_SEC] (4.5s).
 * - Ends recording on [SILENCE_COMMIT_SEC] (0.65s) consecutive silence OR hitting [MAX_RECORD_SEC].
 * - Rejects clips whose voiced content is shorter than [MIN_VOICED_DURATION_SEC] (0.25s).
 * - Strictly locks out input during [SkyParrotPhase.MIMICKING] and [POST_PLAYBACK_COOLDOWN_SEC] (0.35s)
 *   to guarantee zero feedback loop!
 */
class ParrotVadProcessor(
    val sampleRate: Int = ParrotAudioProcessor.RECORD_SAMPLE_RATE,
) {
    companion object {
        const val MAX_RECORD_SEC: Float = 4.5f
        const val SILENCE_COMMIT_SEC: Float = 0.65f
        const val MIN_VOICED_DURATION_SEC: Float = 0.25f
        const val POST_PLAYBACK_COOLDOWN_SEC: Float = 0.35f
        const val PRE_ROLL_SEC: Float = 0.10f
    }

    private val maxBufferSamples: Int = (sampleRate * MAX_RECORD_SEC).toInt()
    private val preRollCapacity: Int = (sampleRate * PRE_ROLL_SEC).toInt().coerceAtLeast(256)

    private val recordBuffer = ShortArray(maxBufferSamples)
    private var recordSize = 0

    private val preRollBuffer = ShortArray(preRollCapacity)
    private var preRollWritePos = 0
    private var preRollFilled = 0

    var phase: SkyParrotPhase = SkyParrotPhase.IDLE_GLIDING
        private set

    var noiseFloorRms: Float = 0.015f
        private set

    var smoothedMicLevel: Float = 0f
        private set

    var peakVoiceLevel: Float = 0f
        private set

    private var voicedDurationSec: Float = 0f
    private var trailingSilenceSec: Float = 0f
    private var cooldownRemainingSec: Float = 0f

    val voiceStartThresholdRms: Float
        get() = max(0.032f, noiseFloorRms * 2.25f + 0.014f)

    val voiceContinueThresholdRms: Float
        get() = max(0.022f, noiseFloorRms * 1.60f + 0.008f)

    fun reset() {
        phase = SkyParrotPhase.IDLE_GLIDING
        recordSize = 0
        preRollWritePos = 0
        preRollFilled = 0
        smoothedMicLevel = 0f
        peakVoiceLevel = 0f
        voicedDurationSec = 0f
        trailingSilenceSec = 0f
        cooldownRemainingSec = 0f
        noiseFloorRms = 0.015f
    }

    /**
     * Marks playback finished and enters the mandatory 0.35s post-playback anti-feedback cooldown.
     */
    fun onPlaybackFinished(cooldownSec: Float = POST_PLAYBACK_COOLDOWN_SEC) {
        phase = SkyParrotPhase.COOLDOWN
        cooldownRemainingSec = cooldownSec.coerceAtLeast(0f)
        recordSize = 0
        preRollWritePos = 0
        preRollFilled = 0
        voicedDurationSec = 0f
        trailingSilenceSec = 0f
        smoothedMicLevel = 0f
    }

    /**
     * Temporarily mutes VAD (e.g., when a short UI chime or parrot tap chirp plays) so SFX never
     * falsely trigger voice mimicry.
     */
    fun triggerCooldownGuard(durationSec: Float) {
        if (phase == SkyParrotPhase.MIMICKING) return
        phase = SkyParrotPhase.COOLDOWN
        cooldownRemainingSec = max(cooldownRemainingSec, durationSec.coerceAtLeast(0f))
        recordSize = 0
        voicedDurationSec = 0f
        trailingSilenceSec = 0f
        smoothedMicLevel = 0f
    }

    /**
     * Advances cooldown timer when [AudioRecord] is paused/stopped during [SkyParrotPhase.COOLDOWN].
     */
    fun advanceCooldown(dtSec: Float): SkyParrotPhase {
        if (phase != SkyParrotPhase.COOLDOWN) return phase
        cooldownRemainingSec = (cooldownRemainingSec - dtSec.coerceAtLeast(0f)).coerceAtLeast(0f)
        if (cooldownRemainingSec <= 0f) {
            phase = SkyParrotPhase.IDLE_GLIDING
            peakVoiceLevel = 0f
            smoothedMicLevel = 0f
        }
        return phase
    }

    /**
     * Feeds a chunk of 16-bit mono PCM samples and advances the VAD state machine.
     * Any samples received during [SkyParrotPhase.MIMICKING] or [SkyParrotPhase.COOLDOWN] are
     * strictly ignored (Feedback Loop Guard).
     */
    fun processFrame(samples: ShortArray, count: Int = samples.size): ParrotVadStepResult {
        val safeCount = count.coerceIn(0, samples.size)
        val dtSec = safeCount.toFloat() / sampleRate.toFloat()

        // Hard feedback-loop lockout while mimicking
        if (phase == SkyParrotPhase.MIMICKING) {
            smoothedMicLevel = 0f
            return ParrotVadStepResult(
                phase = SkyParrotPhase.MIMICKING,
                smoothedMicLevel = 0f,
                peakVoiceLevel = peakVoiceLevel,
                readyClipToMimic = null,
            )
        }

        // Hard feedback-loop lockout during post-playback cooldown (0.35s)
        if (phase == SkyParrotPhase.COOLDOWN) {
            advanceCooldown(dtSec)
            smoothedMicLevel = 0f
            return ParrotVadStepResult(
                phase = phase,
                smoothedMicLevel = 0f,
                peakVoiceLevel = peakVoiceLevel,
                readyClipToMimic = null,
            )
        }

        if (safeCount == 0) {
            return ParrotVadStepResult(phase, smoothedMicLevel, peakVoiceLevel, null)
        }

        val rms = ParrotAudioProcessor.computeNormalizedRms(samples, 0, safeCount)
        val startThresh = voiceStartThresholdRms
        val continueThresh = voiceContinueThresholdRms

        // Normalize RMS above noise floor into 0f..1f for responsive UI sound waves
        val rawLevel = ((rms - noiseFloorRms * 1.15f) / 0.24f).coerceIn(0f, 1f)
        val alpha = if (rawLevel > smoothedMicLevel) 0.42f else 0.22f
        smoothedMicLevel = (smoothedMicLevel + (rawLevel - smoothedMicLevel) * alpha).coerceIn(0f, 1f)

        return when (phase) {
            SkyParrotPhase.IDLE_GLIDING -> {
                if (rms >= startThresh) {
                    // Voice started! Copy pre-roll + current chunk into recording buffer
                    phase = SkyParrotPhase.LISTENING
                    recordSize = 0
                    copyPreRollIntoRecordBuffer()
                    appendToRecordBuffer(samples, safeCount)
                    voicedDurationSec = dtSec
                    trailingSilenceSec = 0f
                    peakVoiceLevel = max(smoothedMicLevel, rawLevel)
                    ParrotVadStepResult(
                        phase = phase,
                        smoothedMicLevel = smoothedMicLevel,
                        peakVoiceLevel = peakVoiceLevel,
                        readyClipToMimic = null,
                    )
                } else {
                    // Slowly adapt ambient noise floor while idle so steady fan hum won't trigger VAD
                    val adaptRate = if (rms < noiseFloorRms) 0.08f else 0.03f
                    noiseFloorRms = (noiseFloorRms + (rms - noiseFloorRms) * adaptRate)
                        .coerceIn(0.008f, 0.085f)
                    pushToPreRoll(samples, safeCount)
                    ParrotVadStepResult(
                        phase = SkyParrotPhase.IDLE_GLIDING,
                        smoothedMicLevel = smoothedMicLevel,
                        peakVoiceLevel = 0f,
                        readyClipToMimic = null,
                    )
                }
            }

            SkyParrotPhase.LISTENING -> {
                appendToRecordBuffer(samples, safeCount)
                if (rms >= continueThresh) {
                    voicedDurationSec += dtSec
                    trailingSilenceSec = 0f
                    peakVoiceLevel = max(peakVoiceLevel, max(smoothedMicLevel, rawLevel))
                } else {
                    trailingSilenceSec += dtSec
                }

                val hitSilenceCommit = trailingSilenceSec >= SILENCE_COMMIT_SEC
                val hitMaxDuration = recordSize >= maxBufferSamples

                if (hitSilenceCommit || hitMaxDuration) {
                    if (voicedDurationSec >= MIN_VOICED_DURATION_SEC && recordSize > 0) {
                        val rawClip = recordBuffer.copyOfRange(0, recordSize)
                        val processed = ParrotAudioProcessor.processForHeliumPlayback(
                            rawSamples = rawClip,
                            sampleRate = sampleRate,
                            noiseFloorRms = noiseFloorRms,
                        )
                        val capturedPeak = peakVoiceLevel
                        recordSize = 0
                        voicedDurationSec = 0f
                        trailingSilenceSec = 0f
                        smoothedMicLevel = 0f
                        phase = SkyParrotPhase.MIMICKING
                        ParrotVadStepResult(
                            phase = SkyParrotPhase.MIMICKING,
                            smoothedMicLevel = 0f,
                            peakVoiceLevel = capturedPeak,
                            readyClipToMimic = processed,
                        )
                    } else {
                        // Too short (< 0.25s): screen tap, click, or transient bump -> discard cleanly
                        recordSize = 0
                        voicedDurationSec = 0f
                        trailingSilenceSec = 0f
                        peakVoiceLevel = 0f
                        phase = SkyParrotPhase.IDLE_GLIDING
                        ParrotVadStepResult(
                            phase = SkyParrotPhase.IDLE_GLIDING,
                            smoothedMicLevel = smoothedMicLevel,
                            peakVoiceLevel = 0f,
                            readyClipToMimic = null,
                        )
                    }
                } else {
                    ParrotVadStepResult(
                        phase = SkyParrotPhase.LISTENING,
                        smoothedMicLevel = smoothedMicLevel,
                        peakVoiceLevel = peakVoiceLevel,
                        readyClipToMimic = null,
                    )
                }
            }

            SkyParrotPhase.MIMICKING, SkyParrotPhase.COOLDOWN -> {
                ParrotVadStepResult(phase, 0f, peakVoiceLevel, null)
            }
        }
    }

    private fun pushToPreRoll(samples: ShortArray, count: Int) {
        for (i in 0 until count) {
            preRollBuffer[preRollWritePos] = samples[i]
            preRollWritePos = (preRollWritePos + 1) % preRollCapacity
            if (preRollFilled < preRollCapacity) preRollFilled++
        }
    }

    private fun copyPreRollIntoRecordBuffer() {
        if (preRollFilled <= 0) return
        val start = if (preRollFilled < preRollCapacity) 0 else preRollWritePos
        for (i in 0 until preRollFilled) {
            if (recordSize >= maxBufferSamples) break
            recordBuffer[recordSize++] = preRollBuffer[(start + i) % preRollCapacity]
        }
        preRollWritePos = 0
        preRollFilled = 0
    }

    private fun appendToRecordBuffer(samples: ShortArray, count: Int) {
        val available = maxBufferSamples - recordSize
        if (available <= 0) return
        val toCopy = min(count, available)
        System.arraycopy(samples, 0, recordBuffer, recordSize, toCopy)
        recordSize += toCopy
    }
}

/**
 * Completely offline "Helium Parrot" capture & 1.55x pitch-shifted playback engine using Android's
 * [AudioRecord] (16000 Hz PCM16 mono) and [AudioTrack] (24800 Hz PCM16 mono) on [Dispatchers.IO].
 *
 * Feedback Loop Guarantee:
 * - [AudioRecord] is STOPPED and RELEASED BEFORE [AudioTrack] begins playback.
 * - After playback finishes, the engine enforces a mandatory 0.35s [SkyParrotPhase.COOLDOWN]
 *   via coroutine [delay] before re-opening [AudioRecord].
 * - Never blocks the main thread and never uses [Thread.sleep].
 */
class ParrotVoiceMimicEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val vad = ParrotVadProcessor(ParrotAudioProcessor.RECORD_SAMPLE_RATE)

    private var engineJob: Job? = null
    private var mimicEventCounter: Long = 0L

    @Volatile
    private var activeRecorder: AudioRecord? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var isReleased: Boolean = false

    @Volatile
    private var isRunning: Boolean = false

    @Volatile
    private var externalCooldownUntilMs: Long = 0L

    @Volatile
    var playbackVolume: Float = 1.0f

    private val _snapshot = MutableStateFlow(ParrotEngineSnapshot())
    val snapshot: StateFlow<ParrotEngineSnapshot> = _snapshot.asStateFlow()

    /**
     * Starts continuous hands-free listening -> helium playback -> cooldown loop on [Dispatchers.IO].
     * Safe to call repeatedly; no-op if already running or released.
     */
    @SuppressLint("MissingPermission")
    fun startListening() {
        if (isReleased || isRunning) return
        isRunning = true
        vad.reset()
        _snapshot.value = ParrotEngineSnapshot(
            phase = SkyParrotPhase.IDLE_GLIDING,
            micLevel = 0f,
            playbackLevel = 0f,
            peakVoiceLevel = 0f,
            mimicEventId = mimicEventCounter,
        )

        engineJob = scope.launch {
            try {
                while (isActive && isRunning) {
                    val clipToPlay = captureUntilClipReady()
                    if (!isActive || !isRunning) break
                    if (clipToPlay != null && clipToPlay.isNotEmpty()) {
                        val peakLevel = vad.peakVoiceLevel
                        mimicEventCounter += 1L
                        _snapshot.value = ParrotEngineSnapshot(
                            phase = SkyParrotPhase.MIMICKING,
                            micLevel = 0f,
                            playbackLevel = 0.25f,
                            peakVoiceLevel = peakLevel,
                            mimicEventId = mimicEventCounter,
                        )
                        // AudioRecord is GUARANTEED stopped & released before playback begins!
                        playHeliumClip(clipToPlay, peakLevel)
                        if (!isActive || !isRunning) break

                        // Mandatory 0.35s post-playback cooldown to prevent acoustic echo loopback
                        vad.onPlaybackFinished(ParrotVadProcessor.POST_PLAYBACK_COOLDOWN_SEC)
                        _snapshot.value = ParrotEngineSnapshot(
                            phase = SkyParrotPhase.COOLDOWN,
                            micLevel = 0f,
                            playbackLevel = 0f,
                            peakVoiceLevel = peakLevel,
                            mimicEventId = mimicEventCounter,
                        )
                        delay((ParrotVadProcessor.POST_PLAYBACK_COOLDOWN_SEC * 1000L).toLong())
                        vad.advanceCooldown(ParrotVadProcessor.POST_PLAYBACK_COOLDOWN_SEC + 0.05f)
                        _snapshot.value = ParrotEngineSnapshot(
                            phase = SkyParrotPhase.IDLE_GLIDING,
                            micLevel = 0f,
                            playbackLevel = 0f,
                            peakVoiceLevel = 0f,
                            mimicEventId = mimicEventCounter,
                        )
                    } else {
                        // Hardware unavailable / init error -> gentle backoff to avoid busy spin
                        delay(400L)
                    }
                }
            } catch (_: Throwable) {
                // Gracefully absorb cancellation or missing mic hardware in emulators
            } finally {
                releaseRecorderSafely()
                releaseTrackSafely()
                isRunning = false
                _snapshot.value = ParrotEngineSnapshot(
                    phase = SkyParrotPhase.IDLE_GLIDING,
                    micLevel = 0f,
                    playbackLevel = 0f,
                    peakVoiceLevel = 0f,
                    mimicEventId = mimicEventCounter,
                )
            }
        }
    }

    /**
     * Single-shot offline capture & helium (`1.55x`) mimicry for the Creature Journal's `GENTLE`
     * mode (toddlers 1.5–2.5yo). Always stops any previous capture first to guarantee exclusive
     * microphone access, listens up to [maxListenSec] (default `4.5s`), and if voiced sound
     * `>= 0.25s` is detected, stops & releases [AudioRecord] BEFORE mimicking via [AudioTrack].
     * Never loops continuously and never fires [onFinished] if cancelled via [stopAll].
     */
    @SuppressLint("MissingPermission")
    fun listenSingleUtterance(
        maxListenSec: Float = ParrotVadProcessor.MAX_RECORD_SEC,
        onLevel: (Float) -> Unit = {},
        onMimicStarted: (peakLevel: Float) -> Unit = {},
        onFinished: (didSpeak: Boolean) -> Unit,
    ) {
        if (isReleased) {
            onFinished(false)
            return
        }
        stopAll()
        isRunning = true
        vad.reset()
        _snapshot.value = ParrotEngineSnapshot(
            phase = SkyParrotPhase.LISTENING,
            micLevel = 0f,
            playbackLevel = 0f,
            peakVoiceLevel = 0f,
            mimicEventId = mimicEventCounter,
        )

        engineJob = scope.launch {
            var completed = false
            var cancelled = false
            try {
                val clipToPlay = captureSingleUtterance(
                    maxListenSec = maxListenSec,
                    onLevel = onLevel,
                )
                if (!isActive || !isRunning) {
                    cancelled = true
                    return@launch
                }
                if (clipToPlay != null && clipToPlay.isNotEmpty()) {
                    val peakLevel = vad.peakVoiceLevel.coerceAtLeast(0.35f)
                    mimicEventCounter += 1L
                    _snapshot.value = ParrotEngineSnapshot(
                        phase = SkyParrotPhase.MIMICKING,
                        micLevel = 0f,
                        playbackLevel = 0.25f,
                        peakVoiceLevel = peakLevel,
                        mimicEventId = mimicEventCounter,
                    )
                    onMimicStarted(peakLevel)
                    // AudioRecord is already stopped & released before playback begins!
                    playHeliumClip(clipToPlay, peakLevel)
                    if (!isActive || !isRunning) {
                        cancelled = true
                        return@launch
                    }
                    completed = true
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                cancelled = true
            } catch (_: Throwable) {
                completed = false
            } finally {
                releaseRecorderSafely()
                releaseTrackSafely()
                isRunning = false
                vad.reset()
                _snapshot.value = ParrotEngineSnapshot(
                    phase = SkyParrotPhase.IDLE_GLIDING,
                    micLevel = 0f,
                    playbackLevel = 0f,
                    peakVoiceLevel = 0f,
                    mimicEventId = mimicEventCounter,
                )
                if (!cancelled) {
                    onFinished(completed)
                }
            }
        }
    }

    /**
     * Briefly shields the VAD when a short local SFX (e.g., bubble pop chime or parrot chirp)
     * plays so the parrot does not echo UI sound effects.
     */
    fun notifyExternalSoundCooldown(durationSec: Float = 0.40f) {
        val now = System.currentTimeMillis()
        val until = now + (durationSec.coerceIn(0.1f, 1.5f) * 1000f).toLong()
        if (until > externalCooldownUntilMs) {
            externalCooldownUntilMs = until
        }
        vad.triggerCooldownGuard(durationSec)
    }

    /**
     * Immediately halts recording and playback and releases active audio hardware handles.
     */
    fun stopAll() {
        isRunning = false
        val job = engineJob
        engineJob = null
        job?.cancel()
        releaseRecorderSafely()
        releaseTrackSafely()
        vad.reset()
        _snapshot.value = ParrotEngineSnapshot(
            phase = SkyParrotPhase.IDLE_GLIDING,
            micLevel = 0f,
            playbackLevel = 0f,
            peakVoiceLevel = 0f,
            mimicEventId = mimicEventCounter,
        )
    }

    /**
     * Permanently releases all resources and cancels the internal IO coroutine scope.
     */
    fun release() {
        isReleased = true
        stopAll()
        scope.cancel()
    }

    @SuppressLint("MissingPermission")
    private suspend fun captureUntilClipReady(): ShortArray? {
        val sampleRate = ParrotAudioProcessor.RECORD_SAMPLE_RATE
        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufBytes <= 0) return null

        val recordBufBytes = max(minBufBytes * 2, 4096)
        val chunkSamples = 320 // 20ms @ 16000Hz for low-latency smooth micLevel & VAD updates
        val chunkBuf = ShortArray(chunkSamples)

        var recorder: AudioRecord? = null
        try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                recordBufBytes,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return null
            }
            activeRecorder = recorder
            recorder.startRecording()

            while (scope.isActive && isRunning) {
                val read = recorder.read(chunkBuf, 0, chunkBuf.size)
                if (read <= 0) {
                    delay(16L)
                    continue
                }
                if (System.currentTimeMillis() < externalCooldownUntilMs) {
                    vad.advanceCooldown(read.toFloat() / sampleRate.toFloat())
                    _snapshot.value = _snapshot.value.copy(
                        phase = SkyParrotPhase.COOLDOWN,
                        micLevel = 0f,
                    )
                    continue
                }

                val step = vad.processFrame(chunkBuf, read)
                if (step.readyClipToMimic != null) {
                    return step.readyClipToMimic
                }
                _snapshot.value = ParrotEngineSnapshot(
                    phase = step.phase,
                    micLevel = step.smoothedMicLevel,
                    playbackLevel = 0f,
                    peakVoiceLevel = step.peakVoiceLevel,
                    mimicEventId = mimicEventCounter,
                )
            }
            return null
        } catch (_: Throwable) {
            return null
        } finally {
            try {
                recorder?.stop()
            } catch (_: Throwable) {
            }
            try {
                recorder?.release()
            } catch (_: Throwable) {
            }
            if (activeRecorder === recorder) {
                activeRecorder = null
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun captureSingleUtterance(
        maxListenSec: Float,
        onLevel: (Float) -> Unit,
    ): ShortArray? {
        val sampleRate = ParrotAudioProcessor.RECORD_SAMPLE_RATE
        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufBytes <= 0) return null

        val recordBufBytes = max(minBufBytes * 2, 4096)
        val chunkSamples = 320 // 20ms @ 16000Hz
        val chunkBuf = ShortArray(chunkSamples)
        val safeMaxSec = maxListenSec.coerceIn(1.5f, ParrotVadProcessor.MAX_RECORD_SEC)
        var elapsedSec = 0f

        var recorder: AudioRecord? = null
        try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                recordBufBytes,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return null
            }
            activeRecorder = recorder
            recorder.startRecording()

            while (scope.isActive && isRunning) {
                val read = recorder.read(chunkBuf, 0, chunkBuf.size)
                if (read <= 0) {
                    delay(16L)
                    elapsedSec += 0.016f
                    if (elapsedSec >= safeMaxSec) return null
                    continue
                }
                elapsedSec += read.toFloat() / sampleRate.toFloat()

                val step = vad.processFrame(chunkBuf, read)
                onLevel(step.smoothedMicLevel)
                if (step.readyClipToMimic != null) {
                    return step.readyClipToMimic
                }
                _snapshot.value = ParrotEngineSnapshot(
                    phase = SkyParrotPhase.LISTENING,
                    micLevel = step.smoothedMicLevel,
                    playbackLevel = 0f,
                    peakVoiceLevel = step.peakVoiceLevel,
                    mimicEventId = mimicEventCounter,
                )

                // If time window elapsed: if child is still speaking, feed short trailing silence to flush
                // if >= 0.25s voiced was captured; otherwise exit cleanly with null.
                if (elapsedSec >= safeMaxSec) {
                    if (step.phase == SkyParrotPhase.LISTENING) {
                        val silence = ShortArray(chunkSamples)
                        repeat(35) {
                            val flushStep = vad.processFrame(silence, silence.size)
                            if (flushStep.readyClipToMimic != null) {
                                return flushStep.readyClipToMimic
                            }
                        }
                    }
                    return null
                }
            }
            return null
        } catch (_: Throwable) {
            return null
        } finally {
            try {
                recorder?.stop()
            } catch (_: Throwable) {
            }
            try {
                recorder?.release()
            } catch (_: Throwable) {
            }
            if (activeRecorder === recorder) {
                activeRecorder = null
            }
        }
    }

    private suspend fun playHeliumClip(samples: ShortArray, peakVoiceLevel: Float) {
        if (samples.isEmpty()) return

        // Prefer standard 24_000 Hz hardware rate, gracefully falling back to 16_000 Hz if needed
        val candidateRates = intArrayOf(
            ParrotAudioProcessor.HARDWARE_PLAYBACK_SAMPLE_RATE,
            ParrotAudioProcessor.RECORD_SAMPLE_RATE,
        )
        var selectedRate = -1
        var minOutBytes = -1
        for (rate in candidateRates) {
            val bytes = runCatching {
                AudioTrack.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            }.getOrDefault(-1)
            if (bytes > 0) {
                selectedRate = rate
                minOutBytes = bytes
                break
            }
        }
        if (selectedRate <= 0 || minOutBytes <= 0) return

        val resampled = ParrotAudioProcessor.resampleForHeliumPitch(
            samples = samples,
            sourceRate = ParrotAudioProcessor.RECORD_SAMPLE_RATE,
            targetRate = selectedRate,
            pitchFactor = ParrotAudioProcessor.HELIUM_PITCH_FACTOR,
        )
        if (resampled.isEmpty()) return

        val streamBufferBytes = max(minOutBytes * 2, 4096)
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(selectedRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(streamBufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                return
            }
            activeTrack = track
            val vol = playbackVolume.coerceIn(0f, 1f)
            runCatching { track.setVolume(vol) }
            track.play()

            // Stream in ~35ms chunks so UI beak animation tracks actual helium amplitude in real time
            // and cancellation via stopAll() is immediate without blocking any thread with Thread.sleep
            val chunkLen = ((selectedRate * 35) / 1000).coerceAtLeast(256)
            var offset = 0
            var smoothPlayLevel = 0.2f
            while (scope.isActive && isRunning && offset < resampled.size) {
                val len = min(chunkLen, resampled.size - offset)
                val rms = ParrotAudioProcessor.computeNormalizedRms(resampled, offset, len)
                val instant = (rms / 0.22f).coerceIn(0f, 1f)
                smoothPlayLevel = smoothPlayLevel * 0.45f + instant * 0.55f
                _snapshot.value = ParrotEngineSnapshot(
                    phase = SkyParrotPhase.MIMICKING,
                    micLevel = 0f,
                    playbackLevel = smoothPlayLevel,
                    peakVoiceLevel = peakVoiceLevel,
                    mimicEventId = mimicEventCounter,
                )
                val written = track.write(resampled, offset, len, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }

            // Wait cleanly (non-blocking coroutine delay) until hardware playback head drains
            val totalExpectedMs = ((resampled.size * 1000L) / selectedRate).coerceAtLeast(60L)
            var waitedMs = 0L
            val maxDrainWaitMs = totalExpectedMs + 180L
            while (scope.isActive && isRunning && waitedMs < maxDrainWaitMs) {
                val headPos = runCatching { track.playbackHeadPosition }.getOrDefault(resampled.size)
                if (headPos >= resampled.size - 128) break
                delay(24L)
                waitedMs += 24L
                smoothPlayLevel *= 0.82f
                _snapshot.value = _snapshot.value.copy(playbackLevel = smoothPlayLevel)
            }
        } catch (_: Throwable) {
            // Gracefully handle audio device changes or cancellation
        } finally {
            try {
                track?.pause()
                track?.flush()
                track?.stop()
            } catch (_: Throwable) {
            }
            try {
                track?.release()
            } catch (_: Throwable) {
            }
            if (activeTrack === track) {
                activeTrack = null
            }
        }
    }

    private fun releaseRecorderSafely() {
        val rec = activeRecorder
        activeRecorder = null
        try {
            rec?.stop()
        } catch (_: Throwable) {
        }
        try {
            rec?.release()
        } catch (_: Throwable) {
        }
    }

    private fun releaseTrackSafely() {
        val tr = activeTrack
        activeTrack = null
        try {
            tr?.pause()
            tr?.flush()
            tr?.stop()
        } catch (_: Throwable) {
        }
        try {
            tr?.release()
        } catch (_: Throwable) {
        }
    }
}
