package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.audio.ParrotAudioProcessor
import com.example.crash.AppCrashHandler
import com.example.ui.components.isFinitePoint
import com.example.ui.components.isSafeCanvasSize
import com.example.ui.components.safeGradientRadius
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class CrashBoxAndSafetyTest {

    @Test
    fun safeCanvasGuardsRejectInvalidSizesPointsAndRadii() {
        assertFalse(Size(0f, 0f).isSafeCanvasSize())
        assertFalse(Size(1f, 100f).isSafeCanvasSize())
        assertFalse(Size(Float.NaN, 100f).isSafeCanvasSize())
        assertFalse(Size(100f, Float.POSITIVE_INFINITY).isSafeCanvasSize())
        assertTrue(Size(2f, 2f).isSafeCanvasSize())

        assertFalse(Offset(Float.NaN, 10f).isFinitePoint())
        assertFalse(Offset(10f, Float.NEGATIVE_INFINITY).isFinitePoint())
        assertTrue(Offset(0f, 0f).isFinitePoint())

        assertEquals(1f, safeGradientRadius(0f), 0.0001f)
        assertEquals(1f, safeGradientRadius(-42f), 0.0001f)
        assertEquals(1f, safeGradientRadius(Float.NaN), 0.0001f)
        assertEquals(1f, safeGradientRadius(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(24.5f, safeGradientRadius(24.5f), 0.0001f)
    }

    @Test
    fun crashHandlerFormatsDetailedReportWithStackTrace() {
        val error = IllegalStateException("Samsung orientation test boom")
        val report = AppCrashHandler.formatCrashReport(
            thread = Thread.currentThread(),
            throwable = error,
            timestampMs = 1_700_000_000_000L,
        )
        assertTrue(report.contains("CRASH BLACK BOX"))
        assertTrue(report.contains("IllegalStateException"))
        assertTrue(report.contains("Samsung orientation test boom"))
        assertTrue(report.contains("CrashBoxAndSafetyTest"))
    }

    @Test
    fun heliumResamplerProducesValidStandardRatePcmWithoutCrashing() {
        assertEquals(0, ParrotAudioProcessor.resampleForHeliumPitch(ShortArray(0)).size)
        assertEquals(1, ParrotAudioProcessor.resampleForHeliumPitch(shortArrayOf(1234)).size)

        // 1.0 second at 16_000 Hz -> at 24_000 Hz with 1.55x pitch shift, expected length ≈ 16000 / (16000*1.55/24000) ≈ 15483
        val input = ShortArray(16_000) { i ->
            (sin(2.0 * PI * 440.0 * i / 16_000.0) * 16_000.0).toInt().toShort()
        }
        val resampled24k = ParrotAudioProcessor.resampleForHeliumPitch(
            samples = input,
            sourceRate = 16_000,
            targetRate = ParrotAudioProcessor.HARDWARE_PLAYBACK_SAMPLE_RATE,
            pitchFactor = ParrotAudioProcessor.HELIUM_PITCH_FACTOR,
        )
        assertEquals(24_000, ParrotAudioProcessor.HARDWARE_PLAYBACK_SAMPLE_RATE)
        assertTrue("Expected ~15483 samples at 24kHz, got ${resampled24k.size}", abs(resampled24k.size - 15_483) <= 5)

        val resampled16k = ParrotAudioProcessor.resampleForHeliumPitch(
            samples = input,
            sourceRate = 16_000,
            targetRate = 16_000,
            pitchFactor = ParrotAudioProcessor.HELIUM_PITCH_FACTOR,
        )
        assertTrue("Expected ~10322 samples at 16kHz, got ${resampled16k.size}", abs(resampled16k.size - 10_322) <= 5)
    }
}
