package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Strongly typed content rendered on each half-page of an open two-page journal spread.
 */
sealed interface JournalPageContent {
    data object InsideCover : JournalPageContent
    data class FrontCover(val creatureCount: Int) : JournalPageContent
    data class Creature(
        val entry: CreatureJournalEntry,
        val pageNumber: Int,
    ) : JournalPageContent

    data class WaitingDiscovery(val pageNumber: Int) : JournalPageContent
}

data class JournalSpread(
    val spreadIndex: Int,
    val left: JournalPageContent,
    val right: JournalPageContent,
)

data class PageFlipStripState(
    val index: Int,
    val sliceIndex: Int,
    val worldAngleDeg: Float,
    val cosAngle: Float,
    val showBackFace: Boolean,
    val hingeOffsetX: Float,
    val perspectiveScale: Float,
    val paperShadeAlpha: Float,
    val zMid: Float,
)

data class PageFlipRenderMetrics(
    val strips: List<PageFlipStripState>,
    val underlayLeftShadowAlpha: Float,
    val underlayRightShadowAlpha: Float,
)

data class ResponsiveBookSize(
    val widthDp: Float,
    val heightDp: Float,
)

/**
 * Pure physics, responsive geometry, dynamic pagination, and 6-strip 3D kinematics engine
 * ported from Lucian UX/UI Prompt #469 (MIT License (c) 2026 Seokwoooo) for Jetpack Compose.
 */
object PageFlipPhysics {
    const val STRIP_COUNT = 6
    const val CURL_DEG = 11f
    const val PERSPECTIVE_PX = 820f
    const val COMPOSE_CAMERA_DISTANCE = PERSPECTIVE_PX / 72f // Compose cameraDistance unit = 72dp
    const val BOOK_ASPECT_RATIO = 264f / 172f

    const val SPRING_STIFFNESS = 48f
    const val SPRING_DAMPING = 12.6f
    const val BOUNDARY_BOUNCE = 0.2f

    /**
     * Dynamically builds spreads: Spread 0 is always InsideCover + FrontCover, followed by
     * creature pairs chunked dynamically from [entries]. When [entries] has an odd size, the
     * trailing right page cleanly displays [JournalPageContent.WaitingDiscovery].
     */
    fun buildJournalSpreads(entries: List<CreatureJournalEntry>): List<JournalSpread> {
        val spreads = mutableListOf(
            JournalSpread(
                spreadIndex = 0,
                left = JournalPageContent.InsideCover,
                right = JournalPageContent.FrontCover(creatureCount = entries.size),
            ),
        )
        var cursor = 0
        var spreadIdx = 1
        while (cursor < entries.size) {
            val leftEntry = entries[cursor]
            val rightEntry = entries.getOrNull(cursor + 1)
            val leftPage = JournalPageContent.Creature(
                entry = leftEntry,
                pageNumber = cursor + 1,
            )
            val rightPage = if (rightEntry != null) {
                JournalPageContent.Creature(
                    entry = rightEntry,
                    pageNumber = cursor + 2,
                )
            } else {
                JournalPageContent.WaitingDiscovery(pageNumber = cursor + 2)
            }
            spreads += JournalSpread(
                spreadIndex = spreadIdx,
                left = leftPage,
                right = rightPage,
            )
            cursor += 2
            spreadIdx += 1
        }
        return spreads
    }

    /**
     * Computes responsive open-book dimensions targeting up to 86% of screen width while strictly
     * preserving the exact 264:172 book ratio and never overflowing the pre-subtracted
     * [maxWidthDp] or [maxHeightDp] play area (safe even on 360dp-tall landscape screens).
     */
    fun computeResponsiveBookSize(
        screenWidthDp: Float,
        maxWidthDp: Float,
        maxHeightDp: Float,
    ): ResponsiveBookSize {
        val safeMaxW = maxWidthDp.coerceAtLeast(160f)
        val safeMaxH = maxHeightDp.coerceAtLeast(104f)
        val targetWidth = (screenWidthDp * 0.86f).coerceAtMost(safeMaxW).coerceAtLeast(160f)
        val heightConstrainedWidth = (safeMaxH * BOOK_ASPECT_RATIO).coerceAtLeast(160f)
        val fittedWidth = min(targetWidth, heightConstrainedWidth)
        val fittedHeight = fittedWidth / BOOK_ASPECT_RATIO
        return ResponsiveBookSize(widthDp = fittedWidth, heightDp = fittedHeight)
    }

    /**
     * Landscape-safe modal sizing helper: ALWAYS subtracts outer margins, floating/compact header
     * chrome, and wooden book frame borders FIRST before fitting the 264:172 open book so the
     * complete modal never overflows vertically on compact 360dp-tall landscape screens.
     */
    fun computeLandscapeModalBookSize(
        viewportWidthDp: Float,
        viewportHeightDp: Float,
        verticalOuterPaddingDp: Float = 16f,
        horizontalOuterPaddingDp: Float = 20f,
        headerChromeHeightDp: Float = 36f,
        frameVerticalChromeDp: Float = 24f,
        frameHorizontalChromeDp: Float = 28f,
    ): ResponsiveBookSize {
        val usableWidth = (viewportWidthDp - horizontalOuterPaddingDp - frameHorizontalChromeDp)
            .coerceAtLeast(160f)
        val usableHeight = (viewportHeightDp - verticalOuterPaddingDp - headerChromeHeightDp - frameVerticalChromeDp)
            .coerceAtLeast(104f)
        val widthCap = min(viewportWidthDp * 0.86f, usableWidth).coerceAtLeast(160f)
        val heightCapWidth = (usableHeight * BOOK_ASPECT_RATIO).coerceAtLeast(160f)
        val fittedWidth = min(widthCap, heightCapWidth)
        val fittedHeight = fittedWidth / BOOK_ASPECT_RATIO
        return ResponsiveBookSize(widthDp = fittedWidth, heightDp = fittedHeight)
    }

    /**
     * Computes exact 6-strip cumulative rotations, curl (`CURL = 11f * sin(PI * q)`), perspective
     * foreshortening (`PERSPECTIVE_PX = 820f`), face flip (`cos(a) < 0`), paper shading
     * (`(1 - c) * 0.2f` / `(1 + c) * 0.2f`), and underlay cast shadows for an active flip.
     *
     * @param progress Normalized flip progress `0f..1f`.
     * @param direction `+1` when turning Right -> Left (forward), `-1` when turning Left -> Right (backward).
     * @param pageWidthPx Width in pixels of a single half-page (`bookWidthPx / 2f`).
     */
    fun computeStrips(
        progress: Float,
        direction: Int,
        pageWidthPx: Float,
    ): PageFlipRenderMetrics {
        val p = progress.coerceIn(0f, 1f)
        val dir = if (direction >= 0) 1 else -1
        val stripW = (pageWidthPx / STRIP_COUNT).coerceAtLeast(1f)
        val curlEnvelope = sin(PI * p.toDouble()).toFloat()
        val baseDeg = if (dir > 0) -180f * p else 180f * p

        val strips = ArrayList<PageFlipStripState>(STRIP_COUNT)
        var curX = 0f
        var curZ = 0f
        var cumulativeDeg = baseDeg

        for (k in 0 until STRIP_COUNT) {
            if (k > 0) {
                val q = k.toFloat() / (STRIP_COUNT - 1).toFloat()
                val curlDelta = CURL_DEG * curlEnvelope * sin(PI * q.toDouble()).toFloat()
                // Outer strips lag slightly behind the spine motion to create natural paper arc
                cumulativeDeg += if (dir > 0) curlDelta else -curlDelta
            }

            val rad = cumulativeDeg * (PI / 180.0)
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()

            // Forward (+1): strip advances along +X from spine (x=0..stripW), -sin lifts toward viewer (+Z).
            // Backward (-1): strip extends along -X from spine (x=0..-stripW), +sin lifts toward viewer (+Z).
            val stepDx = if (dir > 0) stripW * c else -stripW * c
            val stepDz = if (dir > 0) -stripW * s else stripW * s

            val midZ = (curZ + stepDz * 0.5f).coerceIn(-PERSPECTIVE_PX * 0.45f, PERSPECTIVE_PX * 0.55f)
            val perspectiveScale = (PERSPECTIVE_PX / (PERSPECTIVE_PX - midZ)).coerceIn(0.65f, 1.38f)

            val showBackFace = c < 0f
            val shadeAlpha = if (!showBackFace) {
                ((1f - c) * 0.2f).coerceIn(0f, 0.45f)
            } else {
                ((1f + c) * 0.2f).coerceIn(0f, 0.45f)
            }

            val sliceIndex = if (dir > 0) k else (STRIP_COUNT - 1 - k)
            strips += PageFlipStripState(
                index = k,
                sliceIndex = sliceIndex,
                worldAngleDeg = cumulativeDeg,
                cosAngle = c,
                showBackFace = showBackFace,
                hingeOffsetX = curX,
                perspectiveScale = perspectiveScale,
                paperShadeAlpha = shadeAlpha,
                zMid = midZ,
            )

            curX += stepDx
            curZ += stepDz
        }

        // Soft cast shadow onto stationary underlying pages as the turning sheet lifts & settles
        val shadowLift = curlEnvelope
        val underlayLeftShadow = if (dir > 0) {
            (0.20f * shadowLift * p).coerceIn(0f, 0.22f)
        } else {
            (0.20f * shadowLift * (1f - p)).coerceIn(0f, 0.22f)
        }
        val underlayRightShadow = if (dir > 0) {
            (0.20f * shadowLift * (1f - p)).coerceIn(0f, 0.22f)
        } else {
            (0.20f * shadowLift * p).coerceIn(0f, 0.22f)
        }

        return PageFlipRenderMetrics(
            strips = strips,
            underlayLeftShadowAlpha = underlayLeftShadow,
            underlayRightShadowAlpha = underlayRightShadow,
        )
    }

    /**
     * Single spring-physics integration step:
     * `acc = 48 * (t - p) - 12.6 * v` with boundary restitution `0.2` at `0f` and `1f`.
     */
    fun stepSpring(
        p: Float,
        v: Float,
        target: Float,
        dtSec: Float,
    ): Pair<Float, Float> {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        val acc = SPRING_STIFFNESS * (target - p) - SPRING_DAMPING * v
        var nextV = v + acc * dt
        var nextP = p + nextV * dt
        if (nextP < 0f) {
            nextP = 0f
            nextV = -nextV * BOUNDARY_BOUNCE
        } else if (nextP > 1f) {
            nextP = 1f
            nextV = -nextV * BOUNDARY_BOUNCE
        }
        return nextP to nextV
    }
}

/**
 * Deterministic state controller preventing stuck animations or out-of-bounds indices when users
 * tap rapidly or interrupt mid-flip drags.
 */
class PageFlipController(
    spreadCount: Int,
    initialSpread: Int = 0,
) {
    var spreadCount: Int = spreadCount.coerceAtLeast(1)
        private set

    var currentSpread: Int = initialSpread.coerceIn(0, this.spreadCount - 1)
        private set

    /** `+1` turning forward (right->left), `-1` turning backward (left->right), `0` idle. */
    var activeFlipDir: Int = 0
        private set

    var progress: Float = 0f
        private set

    var velocity: Float = 0f
        private set

    var targetProgress: Float = 0f
        private set

    var isDragging: Boolean = false
        private set

    var isAnimating: Boolean = false
        private set

    val isTurning: Boolean
        get() = activeFlipDir != 0 && (isDragging || isAnimating || progress > 0f)

    fun updateSpreadCount(newCount: Int) {
        spreadCount = newCount.coerceAtLeast(1)
        val maxSpread = spreadCount - 1
        if (currentSpread > maxSpread) {
            currentSpread = maxSpread
            resetTurnState()
        } else if (activeFlipDir > 0 && currentSpread + activeFlipDir > maxSpread) {
            resetTurnState()
        }
    }

    /**
     * Handles a direct tap on the left or right page safely even under rapid consecutive taps.
     * Returns any committed new `spreadIndex` that should trigger `onPageTurn`.
     */
    fun onTapSide(
        isRightSide: Boolean,
        reducedMotion: Boolean,
    ): Int? {
        val maxSpread = spreadCount - 1
        val requestedDir = if (isRightSide) 1 else -1

        // If already mid-turn, resolve cleanly so rapid consecutive taps never stick or skip bounds
        if (activeFlipDir != 0) {
            if (requestedDir == activeFlipDir) {
                if (targetProgress >= 0.5f) {
                    val committed = commitActiveTurn()
                    // Start next flip immediately if room remains (unless reduced motion)
                    val nextTarget = currentSpread + requestedDir
                    if (nextTarget in 0..maxSpread) {
                        if (reducedMotion) {
                            currentSpread = nextTarget
                            resetTurnState()
                            return currentSpread
                        } else {
                            activeFlipDir = requestedDir
                            progress = 0f
                            velocity = 0f
                            targetProgress = 1f
                            isAnimating = true
                        }
                    }
                    return committed
                } else {
                    targetProgress = 1f
                    isAnimating = true
                    return null
                }
            } else {
                // Reverse direction mid-flight
                if (reducedMotion) {
                    resetTurnState()
                } else {
                    targetProgress = 0f
                    isAnimating = true
                }
                return null
            }
        }

        val targetSpread = currentSpread + requestedDir
        if (targetSpread !in 0..maxSpread) return null

        if (reducedMotion) {
            currentSpread = targetSpread
            resetTurnState()
            return currentSpread
        }

        activeFlipDir = requestedDir
        progress = 0f
        velocity = 0f
        targetProgress = 1f
        isDragging = false
        isAnimating = true
        return null
    }

    fun startDrag(deltaXPx: Float): Boolean {
        val maxSpread = spreadCount - 1
        if (activeFlipDir == 0) {
            val dir = when {
                deltaXPx < 0f && currentSpread < maxSpread -> 1
                deltaXPx > 0f && currentSpread > 0 -> -1
                else -> return false
            }
            activeFlipDir = dir
            progress = 0f
            velocity = 0f
            targetProgress = 0f
        }
        isDragging = true
        isAnimating = false
        return true
    }

    fun updateDrag(deltaXPx: Float, effectiveSpanPx: Float) {
        if (activeFlipDir == 0) {
            if (!startDrag(deltaXPx)) return
        }
        val span = effectiveSpanPx.coerceAtLeast(1f)
        val normalizedDelta = (-deltaXPx * activeFlipDir) / span
        val nextP = (progress + normalizedDelta).coerceIn(0f, 1f)
        velocity = normalizedDelta * 30f
        progress = nextP
    }

    fun endDrag(reducedMotion: Boolean): Int? {
        isDragging = false
        if (activeFlipDir == 0) return null
        val shouldComplete = progress > 0.35f || (velocity > 0.45f && progress > 0.12f)
        if (reducedMotion) {
            return if (shouldComplete) {
                commitActiveTurn()
            } else {
                resetTurnState()
                null
            }
        }
        targetProgress = if (shouldComplete) 1f else 0f
        isAnimating = true
        return null
    }

    fun cancelDrag(): Int? {
        isDragging = false
        if (activeFlipDir == 0) return null
        targetProgress = if (progress > 0.5f) 1f else 0f
        isAnimating = true
        return null
    }

    /**
     * Advances spring simulation by [dtSec]. Returns the newly settled spread index when a turn
     * completes onto a new page, otherwise `null`.
     */
    fun stepFrame(dtSec: Float): Int? {
        if (!isAnimating || isDragging || activeFlipDir == 0) return null
        val (nextP, nextV) = PageFlipPhysics.stepSpring(
            p = progress,
            v = velocity,
            target = targetProgress,
            dtSec = dtSec,
        )
        progress = nextP
        velocity = nextV

        val settled = abs(targetProgress - progress) < 0.002f && abs(velocity) < 0.015f
        if (settled) {
            return if (targetProgress >= 0.5f) {
                commitActiveTurn()
            } else {
                resetTurnState()
                null
            }
        }
        return null
    }

    private fun commitActiveTurn(): Int? {
        val dir = activeFlipDir
        val maxSpread = spreadCount - 1
        val nextSpread = (currentSpread + dir).coerceIn(0, maxSpread)
        val changed = nextSpread != currentSpread
        currentSpread = nextSpread
        resetTurnState()
        return if (changed) currentSpread else null
    }

    private fun resetTurnState() {
        activeFlipDir = 0
        progress = 0f
        velocity = 0f
        targetProgress = 0f
        isDragging = false
        isAnimating = false
    }
}
