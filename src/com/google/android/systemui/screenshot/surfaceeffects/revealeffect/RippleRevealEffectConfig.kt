/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot.surfaceeffects.revealeffect

/** Parameters used to play [RippleRevealEffect]. */
data class RippleRevealEffectConfig(
    /** Duration of the animation in ms. */
    val duration: Float = 1000f,
    /** Time in ms when the inner circle starts to fade out. */
    val innerFadeOutStart: Float = 0f,
    /** Time in ms when the outer circle starts to fade out. */
    val outerFadeOutStart: Float = 130f,
    /** Center position X in px. */
    val centerX: Float,
    /** Center position Y in px. */
    val centerY: Float,
    val innerRadiusStart: Float,
    val innerRadiusEnd: Float,
    val outerRadiusStart: Float,
    val outerRadiusEnd: Float,
    /** Screen density, used to scale the sparkles. */
    val pixelDensity: Float,
    val blurAmount: Float = 0.5f,
    val innerColor: Int,
    val outerColor: Int,
    val sparkleStrength: Float = 0.3f,
    val sparkleScale: Float = 0.5f,
)
