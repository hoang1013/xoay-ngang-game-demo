package com.example.model.stone

/**
 * Module: GameStateGuard
 *
 * Centralized anti-overlap state guard and activation rules for the
 * STONE_SNAIL_TRACE stone-tracing mini-game.
 *
 * Activation invariant:
 * - Only auto-triggers when `wrongAttempts == 2` on the current turn.
 * - Requires:
 *   `activeMinigame == null && !isSceneTransitioning && !isOtherMinigameRunning && !isAnimalEventRunning`
 * - Locks underlying world interactions while `activeMinigame == MINIGAME_STONE_SNAIL_TRACE`.
 * - After completion, transitions back to the main scene while preserving `targetNumber`
 *   so the child can tap and feed that number into the tree, then resets `wrongAttempts = 0`
 *   and `activeMinigame = null`.
 */
object GameStateGuard {

    const val MINIGAME_STONE_SNAIL_TRACE: String = "STONE_SNAIL_TRACE"
    const val TRIGGER_WRONG_ATTEMPT_COUNT: Int = 2

    data class GuardState(
        val activeMinigame: String? = null,
        val isSceneTransitioning: Boolean = false,
        val isOtherMinigameRunning: Boolean = false,
        val isAnimalEventRunning: Boolean = false,
        val wrongAttempts: Int = 0,
        val targetNumber: Int = 2,
        val awaitingCorrectPickAfterTrace: Boolean = false,
        val lastStatusMessage: String = "Sẵn sàng • Chọn sai 2 lần để mở Ốc Sên Ăn Cỏ",
        val lastBlockedByGuard: Boolean = false,
        val completedTurnsCount: Int = 0,
    ) {
        val isWorldInteractionLocked: Boolean
            get() = activeMinigame != null || isSceneTransitioning

        val isStoneMinigameActive: Boolean
            get() = activeMinigame == MINIGAME_STONE_SNAIL_TRACE
    }

    sealed class WrongAttemptDecision {
        data class StayInMainScene(
            val nextState: GuardState,
            val wasBlockedByGuard: Boolean,
            val reason: String,
        ) : WrongAttemptDecision()

        data class LaunchStoneSnailTrace(
            val nextState: GuardState,
            val targetNumber: Int,
        ) : WrongAttemptDecision()
    }

    /**
     * Exact anti-overlap guard condition required before launching STONE_SNAIL_TRACE.
     */
    fun canStartStoneSnailTrace(state: GuardState): Boolean =
        state.activeMinigame == null &&
            !state.isSceneTransitioning &&
            !state.isOtherMinigameRunning &&
            !state.isAnimalEventRunning

    fun describeGuardBlocker(state: GuardState): String? = when {
        state.activeMinigame != null ->
            "Bị chặn: đang chạy mini-game ${state.activeMinigame}"
        state.isSceneTransitioning ->
            "Bị chặn: cảnh đang chuyển động (isSceneTransitioning)"
        state.isOtherMinigameRunning ->
            "Bị chặn: đang có mini-game khác chạy"
        state.isAnimalEventRunning ->
            "Bị chặn: đang có sự kiện động vật chạy"
        else -> null
    }

    /**
     * Updates target number (0..9) from TestControls and resets per-turn attempt counter.
     */
    fun selectTargetNumber(state: GuardState, number: Int): GuardState {
        if (state.isWorldInteractionLocked) return state
        val clamped = number.coerceIn(0, 9)
        return state.copy(
            targetNumber = clamped,
            wrongAttempts = 0,
            awaitingCorrectPickAfterTrace = false,
            lastBlockedByGuard = false,
            lastStatusMessage = "Số mục tiêu: $clamped • Chạm số trên cỏ hoặc bấm nút thử nghiệm",
        )
    }

    /**
     * Toggles the simulated busy flag (`isOtherMinigameRunning` + `isAnimalEventRunning`)
     * for testing anti-overlap StateGuard behavior.
     */
    fun setOtherActivityRunning(state: GuardState, running: Boolean): GuardState =
        state.copy(
            isOtherMinigameRunning = running,
            isAnimalEventRunning = running,
            lastBlockedByGuard = false,
            lastStatusMessage = if (running) {
                "Đang mô phỏng minigame/sự kiện khác — StateGuard sẽ chặn mở Ốc Sên"
            } else {
                "Không có sự kiện chồng chéo — StateGuard sẵn sàng"
            },
        )

    /**
     * Records an organic wrong pick in the main scene (increments `wrongAttempts`).
     * Only triggers STONE_SNAIL_TRACE when `wrongAttempts == 2` and the guard passes.
     */
    fun onWrongChoiceInMainScene(state: GuardState): WrongAttemptDecision {
        if (state.isWorldInteractionLocked) {
            return WrongAttemptDecision.StayInMainScene(
                nextState = state,
                wasBlockedByGuard = true,
                reason = describeGuardBlocker(state) ?: "Tương tác đang bị khóa",
            )
        }
        val nextWrong = (state.wrongAttempts + 1).coerceAtMost(TRIGGER_WRONG_ATTEMPT_COUNT)
        return evaluateWrongAttemptCount(state, nextWrong)
    }

    /**
     * Quick test helper for the "Sai lần 1" and "Sai lần 2" buttons in TestControls.
     */
    fun simulateWrongAttempt(state: GuardState, attemptNumber: Int): WrongAttemptDecision {
        if (state.isWorldInteractionLocked) {
            return WrongAttemptDecision.StayInMainScene(
                nextState = state,
                wasBlockedByGuard = true,
                reason = describeGuardBlocker(state) ?: "Tương tác đang bị khóa",
            )
        }
        val clampedAttempt = attemptNumber.coerceIn(1, TRIGGER_WRONG_ATTEMPT_COUNT)
        return evaluateWrongAttemptCount(state, clampedAttempt)
    }

    private fun evaluateWrongAttemptCount(
        state: GuardState,
        wrongCount: Int,
    ): WrongAttemptDecision {
        if (wrongCount != TRIGGER_WRONG_ATTEMPT_COUNT) {
            val next = state.copy(
                wrongAttempts = wrongCount,
                lastBlockedByGuard = false,
                lastStatusMessage = "Sai lần 1: Thử lại nhé! (Sai lần 2 mới mở Ốc Sên)",
            )
            return WrongAttemptDecision.StayInMainScene(
                nextState = next,
                wasBlockedByGuard = false,
                reason = next.lastStatusMessage,
            )
        }

        // wrongAttempts == 2 -> strictly verify anti-overlap guard before opening
        if (!canStartStoneSnailTrace(state)) {
            val blocker = describeGuardBlocker(state) ?: "Bị chặn bởi StateGuard"
            val blockedState = state.copy(
                wrongAttempts = wrongCount,
                lastBlockedByGuard = true,
                lastStatusMessage = "Sai lần 2 • $blocker",
            )
            return WrongAttemptDecision.StayInMainScene(
                nextState = blockedState,
                wasBlockedByGuard = true,
                reason = blocker,
            )
        }

        val launchingState = state.copy(
            wrongAttempts = wrongCount,
            activeMinigame = MINIGAME_STONE_SNAIL_TRACE,
            isSceneTransitioning = true,
            lastBlockedByGuard = false,
            lastStatusMessage = "Sai lần 2 • Mở STONE_SNAIL_TRACE ôn số ${state.targetNumber}",
        )
        return WrongAttemptDecision.LaunchStoneSnailTrace(
            nextState = launchingState,
            targetNumber = state.targetNumber,
        )
    }

    fun onEnterTransitionComplete(state: GuardState): GuardState =
        state.copy(
            isSceneTransitioning = false,
            lastStatusMessage = "activeMinigame = '$MINIGAME_STONE_SNAIL_TRACE' • Kéo ốc sên theo nét số ${state.targetNumber}",
        )

    fun onStartExitTransition(state: GuardState): GuardState =
        state.copy(
            isSceneTransitioning = true,
            awaitingCorrectPickAfterTrace = true,
            lastStatusMessage = "Hoàn thành số ${state.targetNumber}! Đang quay về chọn số đưa vào cây...",
        )

    /**
     * Called once the return camera transition finishes back on the main scene.
     * Preserves `targetNumber` so the child can immediately tap it into the tree,
     * while unlocking the minigame lock and resetting `wrongAttempts = 0`.
     */
    fun onExitTransitionComplete(state: GuardState): GuardState =
        state.copy(
            activeMinigame = null,
            isSceneTransitioning = false,
            wrongAttempts = 0,
            awaitingCorrectPickAfterTrace = true,
            lastBlockedByGuard = false,
            lastStatusMessage = "Chạm đúng số ${state.targetNumber} để đưa vào Cây Tri Thức nhé!",
        )

    /**
     * Called when the child taps the correct target number in the main scene and feeds it to the tree.
     * Resets `wrongAttempts = 0` and `activeMinigame = null`.
     */
    fun onCorrectNumberFedToTree(state: GuardState): GuardState =
        state.copy(
            activeMinigame = null,
            isSceneTransitioning = false,
            wrongAttempts = 0,
            awaitingCorrectPickAfterTrace = false,
            lastBlockedByGuard = false,
            completedTurnsCount = state.completedTurnsCount + 1,
            lastStatusMessage = "Tuyệt vời! Cây đã nhận số ${state.targetNumber} • wrongAttempts = 0",
        )

    /**
     * Force-exits mini-game (for quick testing reset button) cleanly restoring guard invariants.
     */
    fun onAbortAndReset(state: GuardState): GuardState =
        state.copy(
            activeMinigame = null,
            isSceneTransitioning = false,
            wrongAttempts = 0,
            awaitingCorrectPickAfterTrace = false,
            lastBlockedByGuard = false,
            lastStatusMessage = "Đã đặt lại trạng thái • activeMinigame = null, wrongAttempts = 0",
        )
}
