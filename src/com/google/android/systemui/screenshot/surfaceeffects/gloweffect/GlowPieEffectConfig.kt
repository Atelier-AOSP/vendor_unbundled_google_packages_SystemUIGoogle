/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot.surfaceeffects.gloweffect

/** Parameters used to play [GlowPieEffect]. */
data class GlowPieEffectConfig(
    /** Center position X of the box in px. */
    val centerX: Float,
    /** Center position Y of the box in px. */
    val centerY: Float,
    /** Width of the box in px. */
    val width: Float,
    /** Height of the box in px. */
    val height: Float,
    /** Corner radius of the box in px. */
    val cornerRadius: Float,
    /** Colors of the base glow, the first pie and the second pie, in that order. */
    val colors: IntArray,
)
