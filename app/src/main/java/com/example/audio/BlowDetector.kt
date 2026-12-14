package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class BlowDetector {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    private val _blowIntensity = MutableStateFlow(0f)
    val blowIntensity: StateFlow<Float> = _blowIntensity.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    @SuppressLint("MissingPermission")
    fun start(maxDurationMs: Long = 8_000L, onBlowDetected: () -> Unit) {
        if (_isListening.value) return
        _isListening.value = true
        monitorJob = scope.launch {
            val sampleRate = 16_000
            val minBuf = runCatching {
                AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            }.getOrDefault(-1)
            if (minBuf <= 0) {
                _blowIntensity.value = 0f
                _isListening.value = false
                return@launch
            }
            val recordBufBytes = maxOf(minBuf * 2, 4096)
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
                    return@launch
                }
                recorder.startRecording()
                val buf = ShortArray((minBuf / 2).coerceAtLeast(320))
                val endTime = System.currentTimeMillis() + maxDurationMs
                var triggered = false

                while (isActive && System.currentTimeMillis() < endTime) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val v = buf[i] / 32768.0
                            sumSq += v * v
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        val normalized = ((rms - 0.03f) / 0.22f).coerceIn(0f, 1f)
                        _blowIntensity.value = _blowIntensity.value * 0.5f + normalized * 0.5f

                        if (_blowIntensity.value > 0.35f && !triggered) {
                            triggered = true
                            onBlowDetected()
                        }
                    }
                }
            } catch (_: Throwable) {
                // Gracefully fallback to swipe/tap if emulator has no mic hardware
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Throwable) {
                }
                _blowIntensity.value = 0f
                _isListening.value = false
            }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
        _blowIntensity.value = 0f
        _isListening.value = false
    }

    fun shutdown() {
        stop()
        scope.cancel()
    }
}
