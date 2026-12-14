package com.example.model.stream

import com.example.model.ParentDifficultyMode
import com.example.model.safeCoerceIn
import com.example.model.scenes.StreamFrog
import com.example.model.scenes.StreamLessonKind
import com.example.model.scenes.StreamLilyPad
import com.example.model.scenes.StreamMeadowState

/**
 * Self-contained gameplay snapshot for a single riverbank (`LEFT` or `RIGHT`) in
 * `WorldScene.STREAM_OF_KNOWLEDGE`. Each bank owns its own frogs, lily pads, lesson mode,
 * round counter, and progress so switching banks never carries over a half-played game.
 */
data class StreamBankSessionSnapshot(
    val bankSide: StreamBankSide,
    val lessonKind: StreamLessonKind,
    val roundNumber: Int,
    val frogs: List<StreamFrog>,
    val lilyPads: List<StreamLilyPad>,
    val nextExpectedNumber: Int,
    val totalNumbersInRound: Int,
    val spatialTargetCount: Int,
    val spatialFoundCount: Int,
    val countChoices: List<Int>,
    val wrongChoiceNumber: Int?,
    val wrongChoiceTimerSec: Float,
    val roundCompletedBannerSec: Float,
    val roundNextResetSec: Float,
    val idleHintTimerSec: Float,
    val difficultyMode: ParentDifficultyMode,
    val treeLevel: Int,
)

/** Result of attempting to switch between the Right bank and Left bank. */
data class StreamBankSwitchRequestResult(
    val nextState: StreamMeadowState,
    val started: Boolean,
    /** Non-null when the requested Left bank is still locked (`treeLevel < 10`). */
    val lockedSpeechVi: String? = null,
)

/**
 * Pure-Kotlin coordinator for the 2 independent riverbank games:
 * - **Right Bank ([StreamBankSide.RIGHT], default entry, unlocked Lv 4+):**
 *   Independent number-ordering & counting game (`COUNT_ORDER`: tap frogs 1..N onto lily pads).
 * - **Left Bank ([StreamBankSide.LEFT], unlocked at Lv 10+):**
 *   Independent spatial ecology & observation game (`SPATIAL_TAP_SWIMMING` / `SPATIAL_COUNT_GRASS`).
 *
 * Switching banks saves the departing bank's snapshot in its own slot and restores or starts
 * the destination bank's completely independent game — never merging or continuing one bank's
 * in-progress round on the opposite bank.
 */
object StreamBankSessionStore {

    /**
     * Selects the independent lesson kind belonging to [bankSide] when starting a fresh session
     * on that bank via bank switching.
     */
    fun selectLessonKindForBank(
        bankSide: StreamBankSide,
        @Suppress("UNUSED_PARAMETER") parentMode: ParentDifficultyMode,
        @Suppress("UNUSED_PARAMETER") roundNumber: Int,
    ): StreamLessonKind = when (bankSide) {
        StreamBankSide.RIGHT -> StreamLessonKind.COUNT_ORDER
        StreamBankSide.LEFT -> StreamLessonKind.LEFT_BANK_LOG_FROGS
    }

    /** Captures the active bank's current gameplay state into an isolated [StreamBankSessionSnapshot]. */
    fun captureActiveSession(state: StreamMeadowState): StreamBankSessionSnapshot =
        StreamBankSessionSnapshot(
            bankSide = state.activeBankSide,
            lessonKind = state.lessonKind,
            roundNumber = state.roundNumber.safeCoerceIn(1, Int.MAX_VALUE),
            frogs = state.frogs,
            lilyPads = state.lilyPads,
            nextExpectedNumber = state.nextExpectedNumber.safeCoerceIn(1, 100),
            totalNumbersInRound = state.totalNumbersInRound.safeCoerceIn(0, 100),
            spatialTargetCount = state.spatialTargetCount.safeCoerceIn(0, 100),
            spatialFoundCount = state.spatialFoundCount.safeCoerceIn(0, 100),
            countChoices = state.countChoices,
            wrongChoiceNumber = state.wrongChoiceNumber,
            wrongChoiceTimerSec = state.wrongChoiceTimerSec.safeCoerceIn(0f, 10f),
            roundCompletedBannerSec = state.roundCompletedBannerSec.safeCoerceIn(0f, 10f),
            roundNextResetSec = state.roundNextResetSec.safeCoerceIn(0f, 10f),
            idleHintTimerSec = state.idleHintTimerSec.safeCoerceIn(0f, 300f),
            difficultyMode = state.activeDifficultyMode,
            treeLevel = state.activeTreeLevel.safeCoerceIn(1, 100),
        )

    /**
     * Checks whether a saved [snapshot] for [targetSide] can be resumed cleanly (same bank,
     * same difficulty, non-empty frogs, and not mid-reset).
     */
    fun canResumeSnapshot(
        snapshot: StreamBankSessionSnapshot?,
        targetSide: StreamBankSide,
        parentMode: ParentDifficultyMode,
    ): Boolean = snapshot != null &&
        snapshot.bankSide == targetSide &&
        snapshot.difficultyMode == parentMode &&
        snapshot.frogs.isNotEmpty() &&
        snapshot.roundNextResetSec <= 0f

    /** Applies [snapshot] onto [base] as the newly active bank while preserving [savedSessions]. */
    fun applySnapshot(
        base: StreamMeadowState,
        snapshot: StreamBankSessionSnapshot,
        savedSessions: Map<StreamBankSide, StreamBankSessionSnapshot>,
        treeLevel: Int,
    ): StreamMeadowState = base.copy(
        frogs = snapshot.frogs,
        lilyPads = snapshot.lilyPads,
        lessonKind = snapshot.lessonKind,
        roundNumber = snapshot.roundNumber.safeCoerceIn(1, Int.MAX_VALUE),
        nextExpectedNumber = snapshot.nextExpectedNumber,
        totalNumbersInRound = snapshot.totalNumbersInRound,
        spatialTargetCount = snapshot.spatialTargetCount,
        spatialFoundCount = snapshot.spatialFoundCount,
        countChoices = snapshot.countChoices,
        wrongChoiceNumber = snapshot.wrongChoiceNumber,
        wrongChoiceTimerSec = snapshot.wrongChoiceTimerSec,
        roundCompletedBannerSec = snapshot.roundCompletedBannerSec,
        roundNextResetSec = snapshot.roundNextResetSec,
        idleHintTimerSec = snapshot.idleHintTimerSec,
        activeBankSide = snapshot.bankSide,
        activeDifficultyMode = snapshot.difficultyMode,
        activeTreeLevel = treeLevel.safeCoerceIn(1, 100),
        bankSessions = savedSessions,
    )
}
