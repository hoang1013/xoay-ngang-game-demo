package com.example.model

/**
 * Safely clamps a [Float] into `[minVal, maxVal]` without ever throwing
 * [IllegalArgumentException] ("Cannot coerce value to an empty range").
 *
 * - If [minVal] <= [maxVal]: behaves identically to [coerceIn] (guarding NaN inputs).
 * - If [minVal] > [maxVal]: returns the safe midpoint `(minVal + maxVal) * 0.5f`
 *   (or whichever bound is finite if one is non-finite).
 */
fun Float.safeCoerceIn(minVal: Float, maxVal: Float): Float {
    if (!minVal.isFinite() || !maxVal.isFinite()) {
        return when {
            this.isFinite() -> this
            minVal.isFinite() -> minVal
            maxVal.isFinite() -> maxVal
            else -> 0f
        }
    }
    if (minVal > maxVal) {
        return (minVal + maxVal) * 0.5f
    }
    if (!this.isFinite()) {
        return (minVal + maxVal) * 0.5f
    }
    return this.coerceIn(minVal, maxVal)
}

/**
 * Safely clamps a [Float] into a [ClosedFloatingPointRange] without throwing on empty ranges.
 */
fun Float.safeCoerceIn(range: ClosedFloatingPointRange<Float>): Float {
    return this.safeCoerceIn(range.start, range.endInclusive)
}

/**
 * Safely clamps an [Int] into `[minVal, maxVal]` without throwing on inverted bounds.
 */
fun Int.safeCoerceIn(minVal: Int, maxVal: Int): Int {
    if (minVal > maxVal) {
        return ((minVal.toLong() + maxVal.toLong()) / 2L).toInt()
    }
    return this.coerceIn(minVal, maxVal)
}

/**
 * Safely clamps a [Double] into `[minVal, maxVal]` without throwing on empty ranges.
 */
fun Double.safeCoerceIn(minVal: Double, maxVal: Double): Double {
    if (!minVal.isFinite() || !maxVal.isFinite()) {
        return when {
            this.isFinite() -> this
            minVal.isFinite() -> minVal
            maxVal.isFinite() -> maxVal
            else -> 0.0
        }
    }
    if (minVal > maxVal) {
        return (minVal + maxVal) * 0.5
    }
    if (!this.isFinite()) {
        return (minVal + maxVal) * 0.5
    }
    return this.coerceIn(minVal, maxVal)
}
