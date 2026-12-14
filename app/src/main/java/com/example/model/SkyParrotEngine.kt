package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Behavioral phase for the Sky of Knowledge ("Bầu Trời Tri Thức") helium-mimic Parrot.
 */
enum class SkyParrotPhase {
    IDLE_GLIDING,
    LISTENING,
    MIMICKING,
    COOLDOWN,
}

/**
 * Rainbow soap bubble carrying a musical note blown from the Parrot's beak while mimicking.
 * Toddlers can tap each floating bubble to pop it for star sparkles, musical chimes, and +5 XP.
 */
data class SkyMusicBubble(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val radiusDp: Float = 29f,
    val colorIndex: Int = 0,
    val noteStyle: Int = 0,
    val wobblePhase: Float = 0f,
    val ageSec: Float = 0f,
    val maxLifeSec: Float = 8.0f,
) {
    val alpha: Float
        get() {
            val fadeIn = (ageSec / 0.22f).coerceIn(0f, 1f)
            val fadeOut = ((maxLifeSec - ageSec) / 0.65f).coerceIn(0f, 1f)
            return minOf(fadeIn, fadeOut)
        }
}

/**
 * Short-lived sparkling star particle emitted when a toddler pops a [SkyMusicBubble].
 */
data class SkyBubblePopSparkle(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val vx: Float,
    val vy: Float,
    val colorIndex: Int = 0,
    val ageSec: Float = 0f,
    val maxLifeSec: Float = 0.56f,
    val sizeDp: Float = 9f,
) {
    val progress: Float
        get() = (ageSec / maxLifeSec.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
}

/**
 * Floating "+5 XP" indicator briefly shown where a rainbow music bubble was popped.
 */
data class SkyBubbleXpFloat(
    val uid: Long,
    val normX: Float,
    val normY: Float,
    val xpAmount: Int = 5,
    val ageSec: Float = 0f,
    val maxLifeSec: Float = 0.85f,
) {
    val progress: Float
        get() = (ageSec / maxLifeSec.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
}

/**
 * Complete UI & simulation state for the offline helium Parrot mimic scene in [WorldScene.SKY_OF_KNOWLEDGE].
 */
data class SkyParrotMimicState(
    val phase: SkyParrotPhase = SkyParrotPhase.IDLE_GLIDING,
    val micLevel: Float = 0f,
    val peakVoiceLevel: Float = 0f,
    val isMicPermissionGranted: Boolean = false,
    val musicBubbles: List<SkyMusicBubble> = emptyList(),
    val cloudPartOffset: Float = 0f,
    val playbackLevel: Float = 0f,
    val parrotNormX: Float = 0.50f,
    val parrotNormY: Float = 0.43f,
    val facingRight: Boolean = true,
    val glideTimeSec: Float = 0f,
    val isFlipping: Boolean = false,
    val flipProgress: Float = 0f,
    val tapChirpSec: Float = 0f,
    val popSparkles: List<SkyBubblePopSparkle> = emptyList(),
    val xpFloats: List<SkyBubbleXpFloat> = emptyList(),
    val mimicSessionCount: Int = 0,
)

data class SkyBubblePopResult(
    val nextState: SkyParrotMimicState,
    val poppedBubble: SkyMusicBubble,
    val xpReward: Int,
)

/**
 * Pure deterministic simulation engine for the Sky Parrot flight path, cloud-parting reaction,
 * 360-degree loud-voice celebratory flip, rainbow music bubble spawning, and tap-to-pop XP rewards.
 */
object SkyParrotEngine {
    const val BUBBLE_POP_XP_REWARD: Int = 5
    const val LOUD_VOICE_CLOUD_THRESHOLD: Float = 0.55f
    const val HIGH_PEAK_FLIP_THRESHOLD: Float = 0.52f
    const val FLIP_DURATION_SEC: Float = 0.78f
    const val MIN_MIMIC_BUBBLES: Int = 3
    const val MAX_MIMIC_BUBBLES: Int = 5
    const val MAX_ACTIVE_BUBBLES: Int = 12
    const val RAINBOW_PALETTE_SIZE: Int = 7

    /**
     * Triggered when the Parrot enters [SkyParrotPhase.MIMICKING] after recording a toddler's voice.
     * Emits 3..5 rainbow music bubbles from the Parrot's beak and initiates a 360-degree loop-de-loop
     * flip whenever [peakVoiceLevel] is high.
     */
    fun onStartMimicking(
        state: SkyParrotMimicState,
        peakVoiceLevel: Float,
        nextUid: () -> Long,
        random: Random = Random.Default,
    ): SkyParrotMimicState {
        val clampedPeak = peakVoiceLevel.coerceIn(0f, 1f)
        val count = when {
            clampedPeak >= 0.72f -> MAX_MIMIC_BUBBLES
            clampedPeak >= 0.45f -> 4
            else -> MIN_MIMIC_BUBBLES + random.nextInt(2) // 3 or 4
        }.coerceIn(MIN_MIMIC_BUBBLES, MAX_MIMIC_BUBBLES)

        val beakDir = if (state.facingRight) 1f else -1f
        val beakX = (state.parrotNormX + beakDir * 0.065f).coerceIn(0.14f, 0.86f)
        val beakY = (state.parrotNormY - 0.015f).coerceIn(0.18f, 0.68f)

        val baseColor = random.nextInt(RAINBOW_PALETTE_SIZE)
        val newBubbles = List(count) { idx ->
            val spreadFrac = if (count <= 1) 0f else (idx.toFloat() / (count - 1).toFloat()) * 2f - 1f
            // Fan gently across both sides of the sky so toddlers can easily tap every bubble
            val vx = beakDir * (0.045f + random.nextFloat() * 0.035f) + spreadFrac * 0.062f
            val vy = -(0.046f + random.nextFloat() * 0.024f + abs(spreadFrac) * 0.010f)
            SkyMusicBubble(
                uid = nextUid(),
                normX = (beakX + spreadFrac * 0.032f).coerceIn(0.12f, 0.88f),
                normY = (beakY - idx * 0.014f).coerceIn(0.18f, 0.70f),
                vx = vx,
                vy = vy,
                radiusDp = 28f + random.nextFloat() * 6f,
                colorIndex = (baseColor + idx) % RAINBOW_PALETTE_SIZE,
                noteStyle = idx % 3,
                wobblePhase = random.nextFloat() * (2f * PI.toFloat()),
                ageSec = 0f,
                maxLifeSec = 7.2f + random.nextFloat() * 1.8f,
            )
        }

        val combinedBubbles = (state.musicBubbles + newBubbles).takeLast(MAX_ACTIVE_BUBBLES)
        val shouldFlip = clampedPeak >= HIGH_PEAK_FLIP_THRESHOLD

        return state.copy(
            phase = SkyParrotPhase.MIMICKING,
            peakVoiceLevel = clampedPeak,
            musicBubbles = combinedBubbles,
            isFlipping = shouldFlip,
            flipProgress = 0f,
            mimicSessionCount = state.mimicSessionCount + 1,
        )
    }

    /**
     * Pops the tapped [SkyMusicBubble], bursts colorful star sparkles, and returns [+5 XP][BUBBLE_POP_XP_REWARD].
     */
    fun popBubble(
        state: SkyParrotMimicState,
        bubbleUid: Long,
        nextUid: () -> Long,
        random: Random = Random.Default,
    ): SkyBubblePopResult? {
        val target = state.musicBubbles.firstOrNull { it.uid == bubbleUid } ?: return null
        val remaining = state.musicBubbles.filterNot { it.uid == bubbleUid }

        val sparkleCount = 7
        val newSparkles = List(sparkleCount) { i ->
            val angle = (2.0 * PI * i / sparkleCount).toFloat() + (random.nextFloat() - 0.5f) * 0.32f
            val speed = 0.14f + random.nextFloat() * 0.12f
            SkyBubblePopSparkle(
                uid = nextUid(),
                normX = target.normX,
                normY = target.normY,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed - 0.04f,
                colorIndex = (target.colorIndex + i) % RAINBOW_PALETTE_SIZE,
                ageSec = 0f,
                maxLifeSec = 0.48f + random.nextFloat() * 0.16f,
                sizeDp = 7.5f + random.nextFloat() * 4.5f,
            )
        }

        val xpFloat = SkyBubbleXpFloat(
            uid = nextUid(),
            normX = target.normX,
            normY = target.normY,
            xpAmount = BUBBLE_POP_XP_REWARD,
            ageSec = 0f,
            maxLifeSec = 0.85f,
        )

        val nextState = state.copy(
            musicBubbles = remaining,
            popSparkles = (state.popSparkles + newSparkles).takeLast(32),
            xpFloats = (state.xpFloats + xpFloat).takeLast(8),
        )
        return SkyBubblePopResult(
            nextState = nextState,
            poppedBubble = target,
            xpReward = BUBBLE_POP_XP_REWARD,
        )
    }

    /**
     * Triggers a friendly wing-flap chirp reaction when the toddler taps directly on the Parrot.
     */
    fun onTapParrot(state: SkyParrotMimicState): SkyParrotMimicState =
        state.copy(tapChirpSec = 0.65f)

    /**
     * Advances Parrot flight position, celebratory 360-degree flip, sky cloud parting, floating
     * music bubbles, and pop sparkles at 60fps.
     */
    fun step(
        state: SkyParrotMimicState,
        dt: Float,
    ): SkyParrotMimicState {
        val safeDt = dt.coerceIn(0f, 0.05f)
        if (safeDt <= 0f) return state

        val nextTime = state.glideTimeSec + safeDt

        // 1. Parrot flight trajectory by phase
        val (nextX, nextY, nextFacing) = when (state.phase) {
            SkyParrotPhase.IDLE_GLIDING -> {
                val targetX = 0.50f + sin(nextTime * 0.58f) * 0.24f
                val targetY = 0.42f + sin(nextTime * 1.25f) * 0.045f
                val blend = (safeDt * 3.2f).coerceIn(0f, 1f)
                val x = state.parrotNormX + (targetX - state.parrotNormX) * blend
                val y = state.parrotNormY + (targetY - state.parrotNormY) * blend
                val dx = targetX - state.parrotNormX
                val facing = if (abs(dx) > 0.002f) dx >= 0f else state.facingRight
                Triple(x, y, facing)
            }

            SkyParrotPhase.LISTENING -> {
                // Glide smoothly to center sky to listen attentively to the toddler
                val targetX = 0.50f
                val targetY = 0.44f + sin(nextTime * 3.4f) * (0.010f + state.micLevel * 0.012f)
                val blend = (safeDt * 4.8f).coerceIn(0f, 1f)
                val x = state.parrotNormX + (targetX - state.parrotNormX) * blend
                val y = state.parrotNormY + (targetY - state.parrotNormY) * blend
                Triple(x, y, true)
            }

            SkyParrotPhase.MIMICKING -> {
                // Hover proudly in the center with lively bounce synced to helium playback
                val targetX = 0.50f
                val targetY = 0.44f - state.playbackLevel * 0.024f + sin(nextTime * 6.0f) * 0.008f
                val blend = (safeDt * 5.2f).coerceIn(0f, 1f)
                val x = state.parrotNormX + (targetX - state.parrotNormX) * blend
                val y = state.parrotNormY + (targetY - state.parrotNormY) * blend
                Triple(x, y, true)
            }

            SkyParrotPhase.COOLDOWN -> {
                val targetX = 0.50f
                val targetY = 0.43f + sin(nextTime * 2.0f) * 0.015f
                val blend = (safeDt * 3.0f).coerceIn(0f, 1f)
                val x = state.parrotNormX + (targetX - state.parrotNormX) * blend
                val y = state.parrotNormY + (targetY - state.parrotNormY) * blend
                Triple(x, y, state.facingRight)
            }
        }

        // 2. 360-degree celebratory flip progress
        val nextFlipping: Boolean
        val nextFlipProgress: Float
        if (state.isFlipping) {
            val raw = state.flipProgress + safeDt / FLIP_DURATION_SEC
            if (raw >= 1f) {
                nextFlipping = false
                nextFlipProgress = 0f
            } else {
                nextFlipping = true
                nextFlipProgress = raw
            }
        } else {
            nextFlipping = false
            nextFlipProgress = 0f
        }

        // 3. Sky cloud parting when toddler speaks loudly (micLevel > 0.55f)
        val cloudTarget = when {
            state.phase == SkyParrotPhase.LISTENING && state.micLevel > LOUD_VOICE_CLOUD_THRESHOLD -> {
                ((state.micLevel - LOUD_VOICE_CLOUD_THRESHOLD) / (1f - LOUD_VOICE_CLOUD_THRESHOLD))
                    .coerceIn(0f, 1f) * 0.65f + 0.35f
            }
            state.phase == SkyParrotPhase.MIMICKING && state.peakVoiceLevel > LOUD_VOICE_CLOUD_THRESHOLD -> {
                0.55f * (0.4f + 0.6f * state.playbackLevel)
            }
            else -> 0f
        }.coerceIn(0f, 1f)
        val cloudRate = if (cloudTarget > state.cloudPartOffset) 4.5f else 1.8f
        val nextCloudPart = (state.cloudPartOffset + (cloudTarget - state.cloudPartOffset) * (safeDt * cloudRate).coerceIn(0f, 1f))
            .coerceIn(0f, 1f)
            .let { if (it < 0.002f && cloudTarget == 0f) 0f else it }

        // 4. Slow buoyant drift of rainbow music bubbles
        val nextBubbles = state.musicBubbles.mapNotNull { b ->
            val nextAge = b.ageSec + safeDt
            if (nextAge >= b.maxLifeSec) return@mapNotNull null
            val sway = sin(nextAge * 2.4f + b.wobblePhase) * 0.022f
            val dampedVx = b.vx * (1f - safeDt * 0.55f).coerceAtLeast(0.4f)
            val rawX = b.normX + (dampedVx + sway) * safeDt
            val clampedX = rawX.coerceIn(0.09f, 0.91f)
            val bouncedVx = if (rawX != clampedX) -dampedVx * 0.6f else dampedVx
            val nextBubbleY = b.normY + b.vy * safeDt
            if (nextBubbleY < 0.04f) return@mapNotNull null
            b.copy(
                normX = clampedX,
                normY = nextBubbleY,
                vx = bouncedVx,
                ageSec = nextAge,
            )
        }

        // 5. Star pop sparkles
        val nextSparkles = state.popSparkles.mapNotNull { sp ->
            val nextAge = sp.ageSec + safeDt
            if (nextAge >= sp.maxLifeSec) return@mapNotNull null
            sp.copy(
                normX = sp.normX + sp.vx * safeDt,
                normY = sp.normY + sp.vy * safeDt,
                vy = sp.vy + 0.22f * safeDt,
                ageSec = nextAge,
            )
        }

        // 6. Floating "+5 XP" indicators
        val nextXpFloats = state.xpFloats.mapNotNull { xf ->
            val nextAge = xf.ageSec + safeDt
            if (nextAge >= xf.maxLifeSec) return@mapNotNull null
            xf.copy(
                normY = xf.normY - 0.065f * safeDt,
                ageSec = nextAge,
            )
        }

        return state.copy(
            parrotNormX = nextX.coerceIn(0.14f, 0.86f),
            parrotNormY = nextY.coerceIn(0.22f, 0.68f),
            facingRight = nextFacing,
            glideTimeSec = nextTime,
            isFlipping = nextFlipping,
            flipProgress = nextFlipProgress,
            cloudPartOffset = nextCloudPart,
            tapChirpSec = (state.tapChirpSec - safeDt).coerceAtLeast(0f),
            musicBubbles = nextBubbles,
            popSparkles = nextSparkles,
            xpFloats = nextXpFloats,
        )
    }

    /**
     * Resets transient live audio/visual effects when leaving Sky of Knowledge or opening an overlay.
     */
    fun resetTransientAudioState(state: SkyParrotMimicState): SkyParrotMimicState =
        state.copy(
            phase = SkyParrotPhase.IDLE_GLIDING,
            micLevel = 0f,
            playbackLevel = 0f,
            cloudPartOffset = 0f,
            isFlipping = false,
            flipProgress = 0f,
        )
}
