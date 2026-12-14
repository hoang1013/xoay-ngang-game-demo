package com.example.model.stream

import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamBitmapTerrainMask
import com.example.model.scenes.StreamFrog
import com.example.model.scenes.StreamFrogMode
import com.example.model.scenes.StreamMeadowGeometry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure-Kotlin geometry & interaction logic for the Left-bank view's horizontal wooden log
 * **floating on the open stream water**, hosting 5 seated frogs facing mixed natural directions
 * ("5 chú ếch ngồi trên khúc gỗ trôi trên mặt nước").
 *
 * All coordinates, slot placements, water entry targets, and hop parameters use [safeCoerceIn].
 */
object StreamLeftBankLogGame {
    /** Exact number of frogs seated on the Left-bank view's floating horizontal wooden log. */
    const val LOG_FROG_COUNT: Int = 5

    /**
     * Horizontal span of the floating wooden log positioned squarely inside the Left view's
     * wide open water channel (`waterL ~ 0.33..0.37` at `y = 0.64`), clear of the shoreline & bottom HUD.
     */
    const val LOG_LEFT_X: Float = 0.44f
    const val LOG_RIGHT_X: Float = 0.80f
    const val LOG_CENTER_Y: Float = 0.640f
    const val LOG_HEIGHT_NORM: Float = 0.064f

    /** Foot baseline (`EntityAnchor.BOTTOM_CENTER`) where the 5 frogs perch atop the floating log. */
    const val FROG_PERCH_NORM_Y: Float = 0.620f

    /** Gentle water buoyancy bobbing amplitude (normalized screen height). */
    const val FLOAT_BOB_AMPLITUDE_NORM_Y: Float = 0.0085f

    /** Gentle water buoyancy tilt amplitude (degrees). */
    const val FLOAT_TILT_AMPLITUDE_DEG: Float = 1.15f

    /** Duration of the short, natural plunge hop off the floating log into adjacent open water (sec). */
    const val PLUNGE_JUMP_DURATION_SEC: Float = 0.48f

    /**
     * Mixed, lively facing directions across the 5 seated frogs (`true = facing right`, `false = facing left`)
     * so the frogs never all face the same direction.
     */
    private val SLOT_FACING_RIGHT: BooleanArray = booleanArrayOf(true, false, true, false, false)

    /** Returns the varied facing direction (`true` = right, `false` = left) for log slot `0..4`. */
    fun facingRightForSlot(slotIndex: Int): Boolean {
        val safeIdx = slotIndex.safeCoerceIn(0, LOG_FROG_COUNT - 1)
        return SLOT_FACING_RIGHT[safeIdx]
    }

    /** Computes synchronized water-buoyancy vertical bob offset in normalized Y for `[0..2*PI]` [phaseRad]. */
    fun floatingBobOffsetNormY(phaseRad: Float): Float {
        if (!phaseRad.isFinite()) return 0f
        return (sin(phaseRad) * FLOAT_BOB_AMPLITUDE_NORM_Y)
            .safeCoerceIn(-FLOAT_BOB_AMPLITUDE_NORM_Y, FLOAT_BOB_AMPLITUDE_NORM_Y)
    }

    /** Computes synchronized gentle buoyancy tilt in degrees for the floating log. */
    fun floatingTiltDeg(phaseRad: Float): Float {
        if (!phaseRad.isFinite()) return 0f
        return (sin(phaseRad * 0.85f + PI.toFloat() * 0.25f) * FLOAT_TILT_AMPLITUDE_DEG)
            .safeCoerceIn(-FLOAT_TILT_AMPLITUDE_DEG, FLOAT_TILT_AMPLITUDE_DEG)
    }

    /** Normalized horizontal perch X for frog slot `slotIndex in 0..4` along the floating horizontal log. */
    fun slotNormX(slotIndex: Int): Float {
        val safeIdx = slotIndex.safeCoerceIn(0, LOG_FROG_COUNT - 1)
        val innerLeft = (LOG_LEFT_X + 0.036f).safeCoerceIn(0.42f, 0.72f)
        val innerRight = (LOG_RIGHT_X - 0.036f).safeCoerceIn(innerLeft + 0.06f, 0.82f)
        val frac = (safeIdx.toFloat() / (LOG_FROG_COUNT - 1).toFloat()).safeCoerceIn(0f, 1f)
        return (innerLeft + (innerRight - innerLeft) * frac).safeCoerceIn(innerLeft, innerRight)
    }

    /** Creates the 5 frogs seated atop the floating wooden log with varied facing directions. */
    fun createSeatedLogFrogs(startUid: Long): List<StreamFrog> {
        val perchY = FROG_PERCH_NORM_Y.safeCoerceIn(
            StreamMeadowGeometry.FIRST_AXIS_Y,
            StreamMeadowGeometry.LAST_AXIS_Y,
        )
        val perchAxis = StreamMeadowGeometry.nearestAxisForY(perchY)
        return List(LOG_FROG_COUNT) { slot ->
            val x = slotNormX(slot)
            StreamFrog(
                uid = startUid + slot,
                isLarge = false,
                axisIndex = perchAxis,
                targetAxisIndex = perchAxis,
                normX = x,
                normY = perchY,
                startX = x,
                startY = perchY,
                targetX = x,
                targetY = perchY,
                mode = StreamFrogMode.IDLE_GRASS,
                facingRight = facingRightForSlot(slot),
                actionProgress = 0f,
                swimPhase = slot * 0.75f,
                idleTimerSec = 999f, // Seated calmly on the floating log until tapped
                assignedNumber = slot + 1,
                isCompleted = false,
                logSlotIndex = slot,
            )
        }
    }

    /**
     * Launches the tapped log frog [frog] into a short, natural parabolic plunge hop (`JUMPING_INTO_WATER`)
     * right off the floating log into the immediately adjacent open water, then transitions to `SWIMMING`.
     */
    fun launchFrogPlungeIntoWater(
        frog: StreamFrog,
        slotIndex: Int,
        aspectRatio: Float,
    ): StreamFrog {
        val safeAspect = StreamBankGeometry.safeLandscapeAspect(aspectRatio)
        val safeSlot = slotIndex.safeCoerceIn(0, LOG_FROG_COUNT - 1)
        // Short plunge right off the floating log into adjacent open water (alternating in front/behind the log)
        val dyOffset = if (safeSlot % 2 == 0) 0.095f else -0.090f
        val targetY = (frog.normY + dyOffset).safeCoerceIn(
            StreamMeadowGeometry.FIRST_AXIS_Y + 0.06f,
            StreamMeadowGeometry.LAST_AXIS_Y - 0.02f,
        )
        val (waterL, waterR) = StreamMeadowGeometry.riverBoundsAt(targetY, StreamBankSide.LEFT)
        val dxStep = if (frog.facingRight) 0.036f else -0.036f
        val rawDesiredX = (frog.normX + dxStep).safeCoerceIn(waterL + 0.055f, waterR - 0.065f)
        var entryX = StreamBankGeometry.safeWaterClampedX(
            rawX = rawDesiredX,
            leftBank = waterL,
            rightBank = waterR,
            insetMargin = 0.050f,
        )
        var entryY = targetY
        if (StreamBitmapTerrainMask.isInitialized &&
            !StreamBitmapTerrainMask.isSafeWater(entryX, entryY, StreamBankSide.LEFT)
        ) {
            StreamBitmapTerrainMask.nearestSafeWater(entryX, entryY, StreamBankSide.LEFT)?.let { (wx, wy) ->
                entryX = wx.safeCoerceIn(0.05f, 0.95f)
                entryY = wy.safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y)
            }
        }
        val targetAxis = StreamMeadowGeometry.nearestAxisForY(entryY)
        val distH = hypot((entryX - frog.normX) * safeAspect, entryY - frog.normY)
        val avgScale = (StreamMeadowGeometry.axisDepthScale(frog.axisIndex) +
            StreamMeadowGeometry.axisDepthScale(targetAxis)) * 0.5f
        val peakY = (distH * 0.40f).safeCoerceIn(0.036f * avgScale, 0.088f * avgScale)

        return frog.copy(
            startX = frog.normX.safeCoerceIn(0.03f, 0.97f),
            startY = frog.normY.safeCoerceIn(StreamMeadowGeometry.FIRST_AXIS_Y, StreamMeadowGeometry.LAST_AXIS_Y),
            targetX = entryX,
            targetY = entryY,
            targetAxisIndex = targetAxis,
            mode = StreamFrogMode.JUMPING_INTO_WATER,
            facingRight = if (abs(entryX - frog.normX) > 0.002f) entryX >= frog.normX else frog.facingRight,
            actionProgress = 0f,
            isCompleted = true,
            celebrateSec = 0.70f,
            shakeSec = 0f,
            wantsToExitToBank = false,
            launchedFromWater = false,
            hopPeakNormY = peakY,
            logSlotIndex = null,
            lilyTargetX = null,
            lilyTargetY = null,
            lilyHopDurationSec = PLUNGE_JUMP_DURATION_SEC,
        )
    }
}
