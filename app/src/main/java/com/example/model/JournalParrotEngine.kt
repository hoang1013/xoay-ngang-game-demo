package com.example.model

import com.example.audio.MatchKind
import com.example.audio.SpeechFuzzyMatcher

/**
 * 4 animated companion phases for the Parrot perched on a branch in the Creature Journal,
 * plus [IDLE] when resting gently between interactions.
 */
enum class JournalParrotPhase {
    IDLE,
    SPEAKING_PROMPT,
    LISTENING,
    MIMICKING,
    CELEBRATING,
}

/**
 * Target creature currently selected for voice practice with the Parrot in the Creature Journal.
 */
data class JournalParrotTarget(
    val entryId: String,
    val displayName: String,
    val linkedSpecies: SpeciesId? = null,
)

/**
 * Immutable UI state for the Creature Journal Parrot companion.
 */
data class JournalParrotUiState(
    val phase: JournalParrotPhase = JournalParrotPhase.IDLE,
    val target: JournalParrotTarget? = null,
    val micLevel: Float = 0f,
    val statusMessage: String = "",
    val lastSpokenText: String = "",
    val isMicPermissionGranted: Boolean = false,
    val isFallbackMode: Boolean = false,
    val celebrationBurstKey: Int = 0,
    val masteredAwardCount: Int = 0,
    val pendingCelebrateAfterMimic: Boolean = false,
    val pendingRetrySpeakAndListen: Boolean = false,
    val isShakingHead: Boolean = false,
    val headShakeKey: Int = 0,
    val retryAfterMissCount: Int = 0,
)

/**
 * Explicit side-effect commands emitted by [JournalParrotStateMachine] so audio hardware
 * (`AudioRecord` vs `SpeechRecognizer` vs `TextToSpeech`) is strictly serialized with zero overlap.
 */
sealed interface JournalParrotEffect {
    data object StopAllAudioAndMic : JournalParrotEffect
    data object RequestMicPermission : JournalParrotEffect
    data class SpeakPrompt(val text: String) : JournalParrotEffect
    data class StartGentleAudioRecord(val maxListenSec: Float = 4.5f) : JournalParrotEffect
    data object StartSpeechRecognizer : JournalParrotEffect
    data class SpeakParrotReply(
        val text: String,
        val celebrateAfter: Boolean,
        val retryPromptAfter: Boolean = false,
    ) : JournalParrotEffect
    data class AwardSpeciesMastery(val target: JournalParrotTarget) : JournalParrotEffect
}

data class JournalParrotTransition(
    val state: JournalParrotUiState,
    val effects: List<JournalParrotEffect> = emptyList(),
)

/**
 * Pure-Kotlin state machine governing the Creature Journal Parrot flow:
 * - Always releases active mic/audio BEFORE starting a new prompt or listening engine.
 * - `GENTLE`: uses offline `AudioRecord` helium mimic (`StartGentleAudioRecord`), NEVER `SpeechRecognizer`.
 * - `DEFAULT` / `SUPER`: uses `SpeechRecognizer` (`StartSpeechRecognizer`), NEVER `AudioRecord`.
 * - Zero fake auto-pass: permission denial, recognizer errors, empty results, `ERROR_NO_MATCH`,
 *   `onRmsChanged`, or `onEndOfSpeech` NEVER emit [JournalParrotEffect.AwardSpeciesMastery].
 * - When speech does not match: Parrot shakes head gently, speaks friendly encouragement
 *   (`"Chưa giống lắm rồi, bé nghe Vẹt đọc lại nhé: [Tên con vật]"`), re-reads the model word
 *   once, and automatically reopens the mic for another try.
 */
object JournalParrotStateMachine {

    private const val MAX_AUTO_RETRY_SPOKEN_MISS = 4
    private const val MAX_AUTO_RETRY_SILENT_MISS = 2

    fun buildPromptText(displayName: String): String {
        val clean = displayName.trim()
        return clean.ifEmpty { "Bé nói theo Vẹt nào!" }
    }

    fun buildRetryEncouragementText(displayName: String): String =
        "Chưa giống lắm rồi, bé nghe Vẹt đọc lại nhé: $displayName"

    /**
     * Step 1 helper when a vocal creature plays its characteristic sound right before Bạn Vẹt
     * reads its name and transitions to [JournalParrotPhase.LISTENING].
     */
    fun onListeningAnimalSound(
        state: JournalParrotUiState,
        target: JournalParrotTarget,
    ): JournalParrotUiState = state.copy(
        phase = JournalParrotPhase.IDLE,
        target = target,
        micLevel = 0f,
        lastSpokenText = "",
        pendingCelebrateAfterMimic = false,
        pendingRetrySpeakAndListen = false,
        isShakingHead = false,
        retryAfterMissCount = 0,
        statusMessage = "Nghe tiếng ${target.displayName}...",
    )

    /**
     * Triggered when the toddler selects an unlocked creature card or taps the perched Parrot.
     */
    fun onTriggerParrot(
        state: JournalParrotUiState,
        target: JournalParrotTarget,
        mode: ParentDifficultyMode,
        isMicPermissionGranted: Boolean,
        isRecognizerAvailable: Boolean,
        hasUserDeniedMicPermission: Boolean = false,
    ): JournalParrotTransition {
        if (!isMicPermissionGranted && !hasUserDeniedMicPermission) {
            return JournalParrotTransition(
                state = state.copy(
                    phase = JournalParrotPhase.IDLE,
                    target = target,
                    micLevel = 0f,
                    lastSpokenText = "",
                    isMicPermissionGranted = false,
                    isFallbackMode = false,
                    pendingCelebrateAfterMimic = false,
                    pendingRetrySpeakAndListen = false,
                    isShakingHead = false,
                    retryAfterMissCount = 0,
                    statusMessage = "Bật micro để nói cùng Bạn Vẹt nhé!",
                ),
                effects = listOf(
                    JournalParrotEffect.StopAllAudioAndMic,
                    JournalParrotEffect.RequestMicPermission,
                ),
            )
        }

        val needsFallback = !isMicPermissionGranted ||
            (mode != ParentDifficultyMode.GENTLE && !isRecognizerAvailable)
        val prompt = buildPromptText(target.displayName)

        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.SPEAKING_PROMPT,
                target = target,
                micLevel = 0f,
                lastSpokenText = "",
                isMicPermissionGranted = isMicPermissionGranted,
                isFallbackMode = needsFallback,
                pendingCelebrateAfterMimic = false,
                pendingRetrySpeakAndListen = false,
                isShakingHead = false,
                retryAfterMissCount = 0,
                statusMessage = if (needsFallback) {
                    "Chạm Bạn Vẹt để nghe đọc mẫu nhé!"
                } else {
                    "Vẹt đọc mẫu: ${target.displayName}"
                },
            ),
            effects = listOf(
                JournalParrotEffect.StopAllAudioAndMic,
                JournalParrotEffect.SpeakPrompt(prompt),
            ),
        )
    }

    /**
     * Called strictly via TTS `UtteranceProgressListener.onDone` once the Parrot finishes reading
     * the prompt aloud. Automatically starts the mode-appropriate exclusive microphone engine.
     */
    fun onPromptFinished(
        state: JournalParrotUiState,
        mode: ParentDifficultyMode,
        isMicPermissionGranted: Boolean,
        isRecognizerAvailable: Boolean,
    ): JournalParrotTransition {
        if (state.phase != JournalParrotPhase.SPEAKING_PROMPT || state.target == null) {
            return JournalParrotTransition(state)
        }
        val cannotListen = state.isFallbackMode ||
            !isMicPermissionGranted ||
            (mode != ParentDifficultyMode.GENTLE && !isRecognizerAvailable)

        if (cannotListen) {
            return JournalParrotTransition(
                state = state.copy(
                    phase = JournalParrotPhase.IDLE,
                    micLevel = 0f,
                    isMicPermissionGranted = isMicPermissionGranted,
                    isFallbackMode = true,
                    statusMessage = "Chạm Bạn Vẹt để nghe đọc mẫu nhé!",
                ),
                effects = emptyList(),
            )
        }

        val listenEffect = if (mode == ParentDifficultyMode.GENTLE) {
            JournalParrotEffect.StartGentleAudioRecord(maxListenSec = 4.5f)
        } else {
            JournalParrotEffect.StartSpeechRecognizer
        }

        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.LISTENING,
                micLevel = 0f,
                isMicPermissionGranted = true,
                isFallbackMode = false,
                isShakingHead = false,
                statusMessage = "Vẹt đang nghe bé nói...",
            ),
            effects = listOf(listenEffect),
        )
    }

    fun onMicLevelChanged(state: JournalParrotUiState, level: Float): JournalParrotUiState {
        if (state.phase != JournalParrotPhase.LISTENING && state.phase != JournalParrotPhase.MIMICKING) {
            return state
        }
        return state.copy(micLevel = level.coerceIn(0f, 1f))
    }

    /**
     * Updates the live recognized transcript preview during listening WITHOUT grading or passing.
     */
    fun onPartialTranscript(state: JournalParrotUiState, partialText: String): JournalParrotUiState {
        if (state.phase != JournalParrotPhase.LISTENING) return state
        val clean = partialText.trim()
        if (clean.isEmpty()) return state
        return state.copy(lastSpokenText = clean)
    }

    /**
     * `GENTLE` mode: child produced >= 0.25s clear sound and [ParrotVoiceMimicEngine] has stopped
     * `AudioRecord` and begun helium `1.55x` playback.
     */
    fun onGentleMimicStarted(state: JournalParrotUiState): JournalParrotTransition {
        if (state.phase != JournalParrotPhase.LISTENING) {
            return JournalParrotTransition(state)
        }
        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.MIMICKING,
                micLevel = 0.65f,
                pendingCelebrateAfterMimic = true,
                pendingRetrySpeakAndListen = false,
                isShakingHead = false,
                statusMessage = "Vẹt nhại giọng bé nè!",
            ),
            effects = emptyList(),
        )
    }

    /**
     * `GENTLE` mode: single-shot capture/mimic finished. Awards mastery ONLY if [didSpeak] is true.
     */
    fun onGentleMimicFinished(
        state: JournalParrotUiState,
        didSpeak: Boolean,
    ): JournalParrotTransition {
        val target = state.target ?: return JournalParrotTransition(
            state = state.copy(phase = JournalParrotPhase.IDLE, micLevel = 0f),
        )
        if (!didSpeak) {
            return JournalParrotTransition(
                state = state.copy(
                    phase = JournalParrotPhase.IDLE,
                    micLevel = 0f,
                    pendingCelebrateAfterMimic = false,
                    pendingRetrySpeakAndListen = false,
                    statusMessage = "Chạm Bạn Vẹt để nói thử lại nhé!",
                ),
                effects = emptyList(),
            )
        }
        val praise = "Giỏi quá! Bạn ${target.displayName} đây rồi!"
        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.CELEBRATING,
                micLevel = 0f,
                pendingCelebrateAfterMimic = false,
                pendingRetrySpeakAndListen = false,
                isShakingHead = false,
                retryAfterMissCount = 0,
                celebrationBurstKey = state.celebrationBurstKey + 1,
                masteredAwardCount = state.masteredAwardCount + 1,
                statusMessage = "Tuyệt vời! Bé mở khóa nốt nhạc vàng!",
            ),
            effects = listOf(
                JournalParrotEffect.AwardSpeciesMastery(target),
                JournalParrotEffect.SpeakParrotReply(text = praise, celebrateAfter = false),
            ),
        )
    }

    /**
     * `DEFAULT` & `SUPER` modes: evaluates Android `SpeechRecognizer` candidates & optional
     * `CONFIDENCE_SCORES` via strict [SpeechFuzzyMatcher] and drives either celebration or
     * gentle head-shake + encouragement + re-prompt + mic reopen.
     */
    fun onSpeechRecognizerResults(
        state: JournalParrotUiState,
        candidates: List<String>,
        mode: ParentDifficultyMode,
        confidenceScores: List<Float>? = null,
    ): JournalParrotTransition {
        val target = state.target ?: return JournalParrotTransition(
            state = state.copy(phase = JournalParrotPhase.IDLE, micLevel = 0f),
        )
        val nonBlankCandidates = candidates.map { it.trim() }.filter { it.isNotBlank() }
        if (nonBlankCandidates.isEmpty()) {
            return onRecognizerNoMatch(
                state = state,
                reasonLabel = "(trống)",
                isSilentTimeout = true,
            )
        }

        val match = SpeechFuzzyMatcher.matchEntrySpeech(
            spokenCandidates = candidates,
            entryId = target.entryId,
            displayName = target.displayName,
            linkedSpecies = target.linkedSpecies,
            mode = mode,
            confidenceScores = confidenceScores,
        )
        val spoken = match.bestSpokenCandidate.trim().ifBlank { nonBlankCandidates.first() }

        return if (match.matched && match.kind != MatchKind.NO_MATCH) {
            val reply = "$spoken! Giỏi quá, bạn ${target.displayName}!"
            JournalParrotTransition(
                state = state.copy(
                    phase = JournalParrotPhase.MIMICKING,
                    micLevel = 0.7f,
                    lastSpokenText = spoken,
                    pendingCelebrateAfterMimic = true,
                    pendingRetrySpeakAndListen = false,
                    isShakingHead = false,
                    retryAfterMissCount = 0,
                    statusMessage = "\"$spoken\" — Giỏi quá!",
                ),
                effects = listOf(
                    JournalParrotEffect.SpeakParrotReply(
                        text = reply,
                        celebrateAfter = true,
                        retryPromptAfter = false,
                    ),
                ),
            )
        } else {
            buildMissRetryTransition(
                state = state,
                target = target,
                heardText = spoken,
                maxAutoRetries = MAX_AUTO_RETRY_SPOKEN_MISS,
            )
        }
    }

    /**
     * Called when `SpeechRecognizer` reports `ERROR_NO_MATCH`, `ERROR_SPEECH_TIMEOUT`, or an empty
     * recognition list. NEVER passes or awards mastery; performs gentle head-shake + retry flow
     * up to [MAX_AUTO_RETRY_SILENT_MISS] consecutive times so an unattended device won't loop forever.
     */
    fun onRecognizerNoMatch(
        state: JournalParrotUiState,
        reasonLabel: String = "(không nhận diện được)",
        isSilentTimeout: Boolean = false,
    ): JournalParrotTransition {
        val target = state.target ?: return JournalParrotTransition(
            state = state.copy(phase = JournalParrotPhase.IDLE, micLevel = 0f),
            effects = listOf(JournalParrotEffect.StopAllAudioAndMic),
        )
        val maxRetries = if (isSilentTimeout) 1 else MAX_AUTO_RETRY_SILENT_MISS
        return buildMissRetryTransition(
            state = state,
            target = target,
            heardText = reasonLabel,
            maxAutoRetries = maxRetries,
        )
    }

    private fun buildMissRetryTransition(
        state: JournalParrotUiState,
        target: JournalParrotTarget,
        heardText: String,
        maxAutoRetries: Int,
    ): JournalParrotTransition {
        val nextMissCount = state.retryAfterMissCount + 1
        val nextShakeKey = state.headShakeKey + 1
        val shouldRetryAutomatically = nextMissCount <= maxAutoRetries

        if (!shouldRetryAutomatically) {
            return JournalParrotTransition(
                state = state.copy(
                    phase = JournalParrotPhase.IDLE,
                    micLevel = 0f,
                    lastSpokenText = heardText,
                    pendingCelebrateAfterMimic = false,
                    pendingRetrySpeakAndListen = false,
                    isShakingHead = true,
                    headShakeKey = nextShakeKey,
                    retryAfterMissCount = nextMissCount,
                    statusMessage = "Chưa giống lắm, chạm Vẹt thử lại nhé!",
                ),
                effects = listOf(JournalParrotEffect.StopAllAudioAndMic),
            )
        }

        val encouragement = buildRetryEncouragementText(target.displayName)
        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.MIMICKING,
                micLevel = 0.25f,
                lastSpokenText = heardText,
                pendingCelebrateAfterMimic = false,
                pendingRetrySpeakAndListen = true,
                isShakingHead = true,
                headShakeKey = nextShakeKey,
                retryAfterMissCount = nextMissCount,
                statusMessage = "Chưa giống lắm rồi, nghe Vẹt đọc lại nhé!",
            ),
            effects = listOf(
                JournalParrotEffect.SpeakParrotReply(
                    text = encouragement,
                    celebrateAfter = false,
                    retryPromptAfter = true,
                ),
            ),
        )
    }

    /**
     * Called when `speakAsParrot` finishes its mimic/reply/encouragement utterance.
     */
    fun onParrotReplyFinished(
        state: JournalParrotUiState,
        celebrateAfter: Boolean,
        retryPromptAfter: Boolean = false,
    ): JournalParrotTransition {
        val target = state.target
        if (celebrateAfter && target != null) {
            return JournalParrotTransition(
                state = state.copy(
                    phase = JournalParrotPhase.CELEBRATING,
                    micLevel = 0f,
                    pendingCelebrateAfterMimic = false,
                    pendingRetrySpeakAndListen = false,
                    isShakingHead = false,
                    retryAfterMissCount = 0,
                    celebrationBurstKey = state.celebrationBurstKey + 1,
                    masteredAwardCount = state.masteredAwardCount + 1,
                    statusMessage = "Hoan hô! Bé mở khóa nốt nhạc vàng!",
                ),
                effects = listOf(
                    JournalParrotEffect.AwardSpeciesMastery(target),
                ),
            )
        }
        if ((retryPromptAfter || state.pendingRetrySpeakAndListen) && target != null) {
            val prompt = buildPromptText(target.displayName)
            return JournalParrotTransition(
                state = state.copy(
                    phase = JournalParrotPhase.SPEAKING_PROMPT,
                    micLevel = 0f,
                    pendingCelebrateAfterMimic = false,
                    pendingRetrySpeakAndListen = false,
                    isShakingHead = false,
                    statusMessage = "Vẹt đọc lại: ${target.displayName}",
                ),
                effects = listOf(
                    JournalParrotEffect.SpeakPrompt(prompt),
                ),
            )
        }
        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.IDLE,
                micLevel = 0f,
                pendingCelebrateAfterMimic = false,
                pendingRetrySpeakAndListen = false,
                isShakingHead = false,
                statusMessage = if (state.phase == JournalParrotPhase.CELEBRATING) {
                    "Tuyệt vời! Bé mở khóa nốt nhạc vàng!"
                } else {
                    "Chạm Bạn Vẹt để nói tiếp nhé!"
                },
            ),
            effects = emptyList(),
        )
    }

    /**
     * Permission denied: gracefully enters tap-to-hear fallback mode. NEVER awards mastery.
     */
    fun onMicPermissionDenied(state: JournalParrotUiState): JournalParrotTransition {
        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.IDLE,
                micLevel = 0f,
                isMicPermissionGranted = false,
                isFallbackMode = true,
                pendingCelebrateAfterMimic = false,
                pendingRetrySpeakAndListen = false,
                isShakingHead = false,
                statusMessage = "Chạm Bạn Vẹt để nghe đọc mẫu nhé!",
            ),
            effects = listOf(JournalParrotEffect.StopAllAudioAndMic),
        )
    }

    /**
     * Hardware / permission / network recognizer error: NEVER auto-passes or awards mastery.
     */
    fun onRecognizerError(
        state: JournalParrotUiState,
        isHardwareUnavailable: Boolean = false,
    ): JournalParrotTransition {
        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.IDLE,
                micLevel = 0f,
                isFallbackMode = isHardwareUnavailable,
                pendingCelebrateAfterMimic = false,
                pendingRetrySpeakAndListen = false,
                isShakingHead = false,
                statusMessage = if (isHardwareUnavailable) {
                    "Chạm Bạn Vẹt để nghe đọc mẫu nhé!"
                } else {
                    "Vẹt chưa nghe rõ, chạm Vẹt nói lại nhé!"
                },
            ),
            effects = listOf(JournalParrotEffect.StopAllAudioAndMic),
        )
    }

    /**
     * Immediate clean reset on page turn, closing the Journal, or `ON_PAUSE`.
     */
    fun onReset(state: JournalParrotUiState): JournalParrotTransition {
        return JournalParrotTransition(
            state = state.copy(
                phase = JournalParrotPhase.IDLE,
                micLevel = 0f,
                lastSpokenText = "",
                pendingCelebrateAfterMimic = false,
                pendingRetrySpeakAndListen = false,
                isShakingHead = false,
                retryAfterMissCount = 0,
                statusMessage = "",
            ),
            effects = listOf(JournalParrotEffect.StopAllAudioAndMic),
        )
    }
}
