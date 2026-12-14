package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode

/**
 * Returns `true` only when the canvas has a valid, finite drawing area larger than `1x1` px.
 * Prevents Android `RadialGradient` / `Shader` crashes during transient 0x0 orientation frames.
 */
fun Size.isSafeCanvasSize(): Boolean =
    width.isFinite() && height.isFinite() && width > 1f && height > 1f

/**
 * Returns `true` when both `x` and `y` coordinates are finite numbers (neither NaN nor Infinite).
 */
fun Offset.isFinitePoint(): Boolean =
    x.isFinite() && y.isFinite()

/**
 * Sanitizes any gradient radius so Android `android.graphics.RadialGradient` never receives
 * `<= 0f`, `NaN`, or `Infinite` (which throws `IllegalArgumentException: radius must be > 0`).
 */
fun safeGradientRadius(radius: Float, minRadius: Float = 1f): Float {
    val floor = if (minRadius.isFinite() && minRadius > 0f) minRadius else 1f
    return if (radius.isFinite()) radius.coerceAtLeast(floor) else floor
}

/**
 * Safe wrapper around [Brush.radialGradient] guaranteeing a finite center and `radius >= 1f`.
 */
fun safeRadialGradient(
    colors: List<Color>,
    center: Offset = Offset.Unspecified,
    radius: Float,
    tileMode: TileMode = TileMode.Clamp,
): Brush {
    val safeCenter = if (center == Offset.Unspecified || center.isFinitePoint()) center else Offset.Zero
    return Brush.radialGradient(
        colors = colors,
        center = safeCenter,
        radius = safeGradientRadius(radius),
        tileMode = tileMode,
    )
}

/**
 * Safe stop-based wrapper around [Brush.radialGradient] guaranteeing a finite center and `radius >= 1f`.
 */
fun safeRadialGradient(
    vararg colorStops: Pair<Float, Color>,
    center: Offset = Offset.Unspecified,
    radius: Float,
    tileMode: TileMode = TileMode.Clamp,
): Brush {
    val safeCenter = if (center == Offset.Unspecified || center.isFinitePoint()) center else Offset.Zero
    return Brush.radialGradient(
        colorStops = colorStops,
        center = safeCenter,
        radius = safeGradientRadius(radius),
        tileMode = tileMode,
    )
}
