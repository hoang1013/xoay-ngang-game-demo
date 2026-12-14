package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

data class TiltVector(
    val x: Float = 0f,
    val y: Float = 0f,
    val hasGyroscope: Boolean = false,
    val hasAccelerometer: Boolean = false,
)

enum class ShakeSource {
    GYROSCOPE,
    ACCELEROMETER,
}

data class ShakeEvent(
    val intensity: Float,
    val timestampMs: Long,
    val source: ShakeSource = ShakeSource.ACCELEROMETER,
    val completedCycles: Int = 2,
    val isFullTrigger: Boolean = true,
)

/**
 * Pure, hardware-agnostic shake detector built on gravity-removed Linear Acceleration
 * (or high-pass filtered Accelerometer) along the device's **screen-vertical (up-down)**
 * axis when held in landscape orientation (`sensorLandscape`).
 *
 * Landscape up-down 2-cycle design:
 * - On standard Android phones held in landscape (`ROTATION_90` / `ROTATION_270`), the device's
 *   physical **X axis (`lx`)** is vertical (up–down) relative to the screen. [MotionSensorManager]
 *   automatically maps landscape-natural tablets so screen-vertical acceleration is always passed
 *   as `lx` (and screen-horizontal as `ly`).
 * - Rejects gentle tilts, gyro wrist twists, horizontal-only side-to-side shakes, and Z-axis taps.
 * - Requires clear alternating vertical acceleration peaks (`>= 8.5 m/s²`: up `+` then down `-`,
 *   or `-` then `+`) within `<= 520ms` per half-beat.
 * - 1 cycle = 2 consecutive opposite-sign vertical peaks (`+` -> `-` or `-` -> `+`).
 * - Emits a subtle canopy preview (`isFullTrigger = false`) at completed cycle 1.
 * - Emits a full tree-shake event (`isFullTrigger = true`) upon completing **2 continuous
 *   up–down cycles** (4 alternating vertical half-beats), then enforces a `1.1s` cooldown.
 */
class ShakeCycleDetector(
    private val peakThresholdMs2: Float = 8.5f,
    private val minHalfCycleGapMs: Long = 55L,
    private val maxHalfCycleGapMs: Long = 520L,
    private val requiredCycles: Int = 2,
    private val cooldownMs: Long = 1_100L,
) {
    private var lastTriggerMs: Long = Long.MIN_VALUE / 2
    private var halfBeatCount: Int = 0
    private var lastSign: Int = 0
    private var lastPeakMs: Long = 0L
    private var peakIntensity: Float = 0f

    fun reset() {
        clearSequence()
        lastTriggerMs = Long.MIN_VALUE / 2
    }

    private fun clearSequence() {
        halfBeatCount = 0
        lastSign = 0
        lastPeakMs = 0L
        peakIntensity = 0f
    }

    /**
     * Kept for API compatibility; rotational wrist twists/tilts do not trigger tree shakes
     * so lightly moving or angling the device never drops letters unintentionally.
     */
    fun onGyroSample(wx: Float, wy: Float, wz: Float, timestampMs: Long): ShakeEvent? = null

    /**
     * Gravity-removed Linear Acceleration / High-Pass Accelerometer channel (`m/s²`).
     * In landscape mode, [lx] represents the screen-vertical (up–down) axis, [ly] is
     * screen-horizontal (left–right), and [lz] is screen-normal (front–back).
     */
    fun onLinearSample(lx: Float, ly: Float, lz: Float, timestampMs: Long): ShakeEvent? {
        if (timestampMs - lastTriggerMs < cooldownMs) {
            return null
        }

        // Expire an incomplete sequence if the gap between consecutive half-beats exceeds maxHalfCycleGapMs
        if (halfBeatCount > 0 && timestampMs - lastPeakMs > maxHalfCycleGapMs) {
            clearSequence()
        }

        val absVertical = abs(lx)
        val absHorizontal = abs(ly)
        val absDepth = abs(lz)

        // Must be a deliberate vertical (up-down) impulse in landscape; ignore horizontal-only shakes or Z taps
        if (absVertical < peakThresholdMs2) {
            return null
        }
        if (absHorizontal > absVertical * 1.25f || absDepth > absVertical * 1.50f) {
            return null
        }

        val sign = if (lx > 0f) 1 else -1
        val normalized = (absVertical / 16f).coerceIn(0.45f, 1f)

        if (halfBeatCount == 0) {
            lastSign = sign
            halfBeatCount = 1
            lastPeakMs = timestampMs
            peakIntensity = normalized
            return null
        }

        // Same half-swing still above threshold: track peak intensity without counting a reversal
        if (sign == lastSign) {
            if (normalized > peakIntensity) {
                peakIntensity = normalized
            }
            return null
        }

        // Opposite vertical direction peak: debounce micro-ringing < minHalfCycleGapMs
        val elapsedSinceLast = timestampMs - lastPeakMs
        if (elapsedSinceLast < minHalfCycleGapMs) {
            return null
        }

        halfBeatCount += 1
        lastSign = sign
        lastPeakMs = timestampMs
        if (normalized > peakIntensity) {
            peakIntensity = normalized
        }

        val targetHalfBeats = requiredCycles.coerceAtLeast(1) * 2
        if (halfBeatCount >= targetHalfBeats) {
            val intensity = peakIntensity
            lastTriggerMs = timestampMs
            clearSequence()
            return ShakeEvent(
                intensity = intensity,
                timestampMs = timestampMs,
                source = ShakeSource.ACCELEROMETER,
                completedCycles = requiredCycles,
                isFullTrigger = true,
            )
        }

        // Subtle canopy preview feedback after completing cycle 1 (2 vertical half-beats)
        if (halfBeatCount % 2 == 0) {
            return ShakeEvent(
                intensity = (peakIntensity * 0.45f).coerceIn(0.25f, 0.55f),
                timestampMs = timestampMs,
                source = ShakeSource.ACCELEROMETER,
                completedCycles = halfBeatCount / 2,
                isFullTrigger = false,
            )
        }

        return null
    }
}

class MotionSensorManager(context: Context) : SensorEventListener {

    private val sensorManager: SensorManager? = runCatching {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }.getOrNull()
    private val gyroscope: Sensor? = runCatching {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    }.getOrNull()
    private val uncalibratedGyroscope: Sensor? = runCatching {
        if (gyroscope == null) sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE_UNCALIBRATED) else null
    }.getOrNull()
    private val gravitySensor: Sensor? = runCatching {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    }.getOrNull()
    private val linearAccelerometer: Sensor? = runCatching {
        sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    }.getOrNull()
    private val accelerometer: Sensor? = runCatching {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }.getOrNull()

    val hasGyroscope: Boolean = gyroscope != null || uncalibratedGyroscope != null
    val hasAccelerometer: Boolean =
        accelerometer != null || linearAccelerometer != null || gravitySensor != null
    val hasShakeSensor: Boolean = hasGyroscope || hasAccelerometer

    private val _tilt = MutableStateFlow(
        TiltVector(
            hasGyroscope = hasGyroscope,
            hasAccelerometer = hasAccelerometer,
        ),
    )
    val tilt: StateFlow<TiltVector> = _tilt.asStateFlow()

    private val _shakes = MutableSharedFlow<ShakeEvent>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val shakes: SharedFlow<ShakeEvent> = _shakes.asSharedFlow()

    private val shakeDetector = ShakeCycleDetector()

    private var rawTiltX = 0f
    private var rawTiltY = 0f
    private var zeroOffsetX = 0f
    private var zeroOffsetY = 0f

    private var gyroOffsetX = 0f
    private var gyroOffsetY = 0f
    private var lastGyroTimestampNs = 0L

    // Slow residual gyro bias estimate for uncalibrated/drifting IMUs (updated only when nearly still)
    private val gyroBias = floatArrayOf(0f, 0f, 0f)

    private var hasGravityInit = false
    private val gravityEstimate = floatArrayOf(0f, 0f, SensorManager.GRAVITY_EARTH)
    private var lastLinearEventMs = Long.MIN_VALUE / 2
    private var isListening = false

    fun start() {
        val manager = sensorManager ?: return
        if (isListening) return
        isListening = true
        lastGyroTimestampNs = 0L
        hasGravityInit = false
        lastLinearEventMs = Long.MIN_VALUE / 2
        gyroBias.fill(0f)
        shakeDetector.reset()

        // Use maxReportLatencyUs = 0 so the hardware sensor hub delivers events immediately without batching
        runCatching {
            gyroscope?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, 0)
            }
            uncalibratedGyroscope?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, 0)
            }
            gravitySensor?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, 0)
            }
            linearAccelerometer?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, 0)
            }
            accelerometer?.let {
                manager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME, 0)
            }
        }
    }

    fun stop() {
        if (!isListening) return
        isListening = false
        runCatching {
            sensorManager?.unregisterListener(this)
        }
    }

    fun calibrate() {
        zeroOffsetX = rawTiltX
        zeroOffsetY = rawTiltY
        gyroOffsetX = 0f
        gyroOffsetY = 0f
        emitTilt()
    }

    override fun onSensorChanged(event: SensorEvent) {
        val nowMs = eventTimestampMs(event)
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> handleGyroscope(
                wxRaw = event.values[0],
                wyRaw = event.values[1],
                wzRaw = event.values[2],
                timestampNs = event.timestamp,
                timestampMs = nowMs,
            )
            Sensor.TYPE_GYROSCOPE_UNCALIBRATED -> {
                val bx = if (event.values.size >= 6) event.values[3] else 0f
                val by = if (event.values.size >= 6) event.values[4] else 0f
                val bz = if (event.values.size >= 6) event.values[5] else 0f
                handleGyroscope(
                    wxRaw = event.values[0] - bx,
                    wyRaw = event.values[1] - by,
                    wzRaw = event.values[2] - bz,
                    timestampNs = event.timestamp,
                    timestampMs = nowMs,
                )
            }
            Sensor.TYPE_GRAVITY -> handleGravity(event.values)
            Sensor.TYPE_LINEAR_ACCELERATION -> handleLinearAcceleration(event.values, nowMs)
            Sensor.TYPE_ACCELEROMETER -> handleAccelerometer(event.values, nowMs)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun eventTimestampMs(event: SensorEvent): Long =
        if (event.timestamp > 0L) event.timestamp / 1_000_000L else SystemClock.elapsedRealtime()

    private fun handleGyroscope(
        wxRaw: Float,
        wyRaw: Float,
        wzRaw: Float,
        timestampNs: Long,
        timestampMs: Long,
    ) {
        // Gently track any tiny stationary bias (< 0.25 rad/s) so drift never biases reversal checks
        val rawMag = sqrt(wxRaw * wxRaw + wyRaw * wyRaw + wzRaw * wzRaw)
        if (rawMag < 0.25f) {
            gyroBias[0] = gyroBias[0] * 0.96f + wxRaw * 0.04f
            gyroBias[1] = gyroBias[1] * 0.96f + wyRaw * 0.04f
            gyroBias[2] = gyroBias[2] * 0.96f + wzRaw * 0.04f
        }

        val wx = wxRaw - gyroBias[0]
        val wy = wyRaw - gyroBias[1]
        val wz = wzRaw - gyroBias[2]

        if (lastGyroTimestampNs != 0L && timestampNs > lastGyroTimestampNs) {
            val dt = ((timestampNs - lastGyroTimestampNs) / 1_000_000_000f).coerceIn(0f, 0.1f)
            // Short-term angular integration with gentle decay for live tree sway feedback
            gyroOffsetX = (gyroOffsetX + (wy + wz * 0.65f) * dt * 1.15f).coerceIn(-0.6f, 0.6f) * 0.92f
            gyroOffsetY = (gyroOffsetY + wx * dt * 1.15f).coerceIn(-0.6f, 0.6f) * 0.92f
            emitTilt()
        }
        lastGyroTimestampNs = timestampNs

        shakeDetector.onGyroSample(wx, wy, wz, timestampMs)?.let { eventShake ->
            _shakes.tryEmit(eventShake)
        }
    }

    private fun handleGravity(values: FloatArray) {
        gravityEstimate[0] = values[0]
        gravityEstimate[1] = values[1]
        gravityEstimate[2] = values[2]
        hasGravityInit = true
        val normX = (-values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
        val normY = (values[1] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
        rawTiltX = rawTiltX * 0.72f + normX * 0.28f
        rawTiltY = rawTiltY * 0.72f + normY * 0.28f
        emitTilt()
    }

    private fun toLandscapeVerticalSample(ax: Float, ay: Float, az: Float): Triple<Float, Float, Float> {
        // On portrait-natural phones held in landscape, gravity points along X so X is screen-vertical (up-down).
        // On landscape-natural tablets where gravity points along Y, swap Y -> screen-vertical so up-down works identically.
        val isTabletYVertical = hasGravityInit && abs(gravityEstimate[1]) > abs(gravityEstimate[0]) * 1.25f
        return if (isTabletYVertical) {
            Triple(ay, ax, az)
        } else {
            Triple(ax, ay, az)
        }
    }

    private fun handleLinearAcceleration(values: FloatArray, timestampMs: Long) {
        lastLinearEventMs = timestampMs
        val (vert, horiz, depth) = toLandscapeVerticalSample(values[0], values[1], values[2])
        shakeDetector.onLinearSample(
            vert,
            horiz,
            depth,
            timestampMs,
        )?.let { eventShake ->
            _shakes.tryEmit(eventShake)
        }
    }

    private fun handleAccelerometer(values: FloatArray, timestampMs: Long) {
        if (!hasGravityInit) {
            gravityEstimate[0] = values[0]
            gravityEstimate[1] = values[1]
            gravityEstimate[2] = values[2]
            hasGravityInit = true
        } else {
            val alpha = 0.8f
            gravityEstimate[0] = alpha * gravityEstimate[0] + (1f - alpha) * values[0]
            gravityEstimate[1] = alpha * gravityEstimate[1] + (1f - alpha) * values[1]
            gravityEstimate[2] = alpha * gravityEstimate[2] + (1f - alpha) * values[2]
        }

        if (gravitySensor == null) {
            val normX = (-gravityEstimate[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
            val normY = (gravityEstimate[1] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
            rawTiltX = rawTiltX * 0.72f + normX * 0.28f
            rawTiltY = rawTiltY * 0.72f + normY * 0.28f
            emitTilt()
        }

        // Always run accelerometer fallback if TYPE_LINEAR_ACCELERATION is missing OR silent (> 400ms since last event)
        val linearSensorActive = linearAccelerometer != null && (timestampMs - lastLinearEventMs <= 400L)
        if (!linearSensorActive) {
            val linX = values[0] - gravityEstimate[0]
            val linY = values[1] - gravityEstimate[1]
            val linZ = values[2] - gravityEstimate[2]
            val (vert, horiz, depth) = toLandscapeVerticalSample(linX, linY, linZ)
            shakeDetector.onLinearSample(vert, horiz, depth, timestampMs)?.let { eventShake ->
                _shakes.tryEmit(eventShake)
            }
        }
    }

    private fun emitTilt() {
        val tx = ((rawTiltX - zeroOffsetX) * 1.45f + gyroOffsetX).let {
            if (abs(it) < 0.04f) 0f else it.coerceIn(-1f, 1f)
        }
        val ty = ((rawTiltY - zeroOffsetY) * 1.45f + gyroOffsetY).let {
            if (abs(it) < 0.04f) 0f else it.coerceIn(-1f, 1f)
        }
        _tilt.value = TiltVector(
            x = tx,
            y = ty,
            hasGyroscope = hasGyroscope,
            hasAccelerometer = hasAccelerometer,
        )
    }
}
