package com.example.model

import com.example.model.scenes.StreamLessonKind
import com.example.model.scenes.StreamMeadowState
import kotlin.math.hypot

/**
 * Hidden (invisible) smart touch magnet that gently prioritizes selecting the correct expected
 * answer when the child taps or begins dragging near it (e.g., on an overlapping edge, a
 * neighboring wrong number, or nearby empty grass/water).
 *
 * Deliberate taps squarely on distant unrelated letters or far-away numbers remain untouched.
 */
object SmartAnswerMagnet {

    /**
     * Returns the set of meadow token UIDs currently representing the next correct expected number
     * under [feedRule] (or the smallest ground number during a Squirrel Duel).
     */
    fun correctMeadowNumberUids(
        tokens: List<DroppedToken>,
        feedRule: FeedRuleMode,
        isSquirrelDuelActive: Boolean = false,
    ): Set<Long> {
        val groundNumbers = tokens.filter { it.isNumber && !it.isBusyInMotion }
        if (groundNumbers.isEmpty()) return emptySet()
        val effectiveRule = if (isSquirrelDuelActive) FeedRuleMode.ASCENDING else feedRule
        val expectedValue = NumberWavePlanner.nextValidTargetToken(groundNumbers, effectiveRule)?.numberValue
            ?: return emptySet()
        return groundNumbers
            .asSequence()
            .filter { it.numberValue == expectedValue }
            .map { it.uid }
            .toSet()
    }

    /**
     * Resolves which meadow token should respond to a touch/drag starting at `(touchXPx, touchYPx)`.
     *
     * - If the finger directly hit a correct-answer token, keeps it immediately.
     * - If the finger landed within [magnetRadiusPx] of a correct-answer token:
     *   - When tapping empty grass (`directTokenUid == null`), silently grabs that correct token.
     *   - When tapping a neighboring wrong token (`directTokenUid != null`), silently redirects
     *     to the correct token if within [directOverrideRadiusPx] OR reasonably close relative to
     *     the directly-hit token (`distCorrect <= distDirect * 1.50f`).
     * - Otherwise falls back to [directTokenUid] (preserving intentional taps on letters or distant tokens).
     */
    fun resolveMeadowTokenTouch(
        touchXPx: Float,
        touchYPx: Float,
        screenWidthPx: Float,
        screenHeightPx: Float,
        tokens: List<DroppedToken>,
        feedRule: FeedRuleMode,
        isSquirrelDuelActive: Boolean = false,
        directTokenUid: Long? = null,
        magnetRadiusPx: Float,
        directOverrideRadiusPx: Float = magnetRadiusPx * 0.74f,
    ): Long? {
        if (screenWidthPx <= 1f || screenHeightPx <= 1f || tokens.isEmpty()) return directTokenUid
        val correctUids = correctMeadowNumberUids(
            tokens = tokens,
            feedRule = feedRule,
            isSquirrelDuelActive = isSquirrelDuelActive,
        )
        if (correctUids.isEmpty()) return directTokenUid
        if (directTokenUid != null && directTokenUid in correctUids) return directTokenUid

        var bestCorrectUid: Long? = null
        var bestCorrectDist = Float.MAX_VALUE
        for (tok in tokens) {
            if (tok.uid !in correctUids || tok.isBusyInMotion) continue
            val d = hypot(tok.normX * screenWidthPx - touchXPx, tok.normY * screenHeightPx - touchYPx)
            if (d < bestCorrectDist) {
                bestCorrectDist = d
                bestCorrectUid = tok.uid
            }
        }
        if (bestCorrectUid == null || bestCorrectDist > magnetRadiusPx) {
            return directTokenUid
        }

        if (directTokenUid == null) {
            return bestCorrectUid
        }

        val directTok = tokens.firstOrNull { it.uid == directTokenUid } ?: return bestCorrectUid
        val distDirect = hypot(
            directTok.normX * screenWidthPx - touchXPx,
            directTok.normY * screenHeightPx - touchYPx,
        )
        return if (bestCorrectDist <= directOverrideRadiusPx || bestCorrectDist <= distDirect * 1.50f) {
            bestCorrectUid
        } else {
            directTokenUid
        }
    }

    /**
     * Hidden touch magnet for Knowledge Stream frogs:
     * - In [StreamLessonKind.COUNT_ORDER], prioritizes the frog carrying `nextExpectedNumber`.
     * - In [StreamLessonKind.SPATIAL_TAP_SWIMMING], prioritizes an uncompleted swimming frog.
     */
    fun resolveStreamFrogTouch(
        touchXPx: Float,
        touchYPx: Float,
        screenWidthPx: Float,
        screenHeightPx: Float,
        stream: StreamMeadowState,
        directFrogUid: Long? = null,
        magnetRadiusPx: Float,
        directOverrideRadiusPx: Float = magnetRadiusPx * 0.78f,
    ): Long? {
        if (screenWidthPx <= 1f || screenHeightPx <= 1f || stream.frogs.isEmpty()) return directFrogUid
        val correctFrogs = when (stream.lessonKind) {
            StreamLessonKind.COUNT_ORDER -> stream.frogs.filter {
                !it.isCompleted && it.assignedNumber == stream.nextExpectedNumber
            }
            StreamLessonKind.SPATIAL_TAP_SWIMMING -> stream.frogs.filter {
                !it.isCompleted && it.isInWaterHabitat
            }
            StreamLessonKind.SPATIAL_COUNT_GRASS -> emptyList()
            StreamLessonKind.LEFT_BANK_LOG_FROGS -> stream.frogs.filter {
                !it.isCompleted && it.logSlotIndex != null
            }
        }
        if (correctFrogs.isEmpty()) return directFrogUid
        val correctUids = correctFrogs.map { it.uid }.toSet()
        if (directFrogUid != null && directFrogUid in correctUids) return directFrogUid

        var bestCorrectUid: Long? = null
        var bestCorrectDist = Float.MAX_VALUE
        for (frog in correctFrogs) {
            val d = hypot(frog.normX * screenWidthPx - touchXPx, frog.renderNormY * screenHeightPx - touchYPx)
            if (d < bestCorrectDist) {
                bestCorrectDist = d
                bestCorrectUid = frog.uid
            }
        }
        if (bestCorrectUid == null || bestCorrectDist > magnetRadiusPx) {
            return directFrogUid
        }
        if (directFrogUid == null) {
            return bestCorrectUid
        }
        val directFrog = stream.frogs.firstOrNull { it.uid == directFrogUid } ?: return bestCorrectUid
        val distDirect = hypot(
            directFrog.normX * screenWidthPx - touchXPx,
            directFrog.renderNormY * screenHeightPx - touchYPx,
        )
        return if (bestCorrectDist <= directOverrideRadiusPx || bestCorrectDist <= distDirect * 1.45f) {
            bestCorrectUid
        } else {
            directFrogUid
        }
    }
}
