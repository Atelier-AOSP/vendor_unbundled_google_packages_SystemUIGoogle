/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot.surfaceeffects.utils

/**
 * Copied from android.util.MathUtils. Stock keeps only [constrainedMap]; R8 inlined the other
 * helpers into their callers.
 */
object MathUtils {
    fun lerp(start: Float, stop: Float, amount: Float): Float = start + (stop - start) * amount

    fun constrainedMap(
        rangeMin: Float,
        rangeMax: Float,
        valueMin: Float,
        valueMax: Float,
        value: Float,
    ): Float = lerp(rangeMin, rangeMax, lerpInvSat(valueMin, valueMax, value))

    private fun lerpInvSat(a: Float, b: Float, value: Float): Float =
        lerpInv(a, b, value).coerceIn(0f, 1f)

    private fun lerpInv(a: Float, b: Float, value: Float): Float =
        if (a != b) (value - a) / (b - a) else 0f
}
