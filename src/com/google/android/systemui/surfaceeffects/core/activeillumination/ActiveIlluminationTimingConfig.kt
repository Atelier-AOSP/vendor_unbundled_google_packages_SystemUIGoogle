/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.surfaceeffects.core.activeillumination

import android.animation.ValueAnimator
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing

/** Durations and delays in ms, and blur radii in px, of the active illumination animation. */
data class ActiveIlluminationTimingConfig(
    val durationScale: Float = ValueAnimator.getDurationScale(),
    val blurStartRadius: Float = 10f,
    val blurEndRadius: Float = 800f,
    val blurRampDuration: Int = (300 * durationScale).toInt(),
    val blurRampEasing: Easing = LinearEasing,
    val alphaInDuration: Int = (150 * durationScale).toInt(),
    val alphaInEasing: Easing = LinearEasing,
    val glowOuterDuration: Int = (700 * durationScale).toInt(),
    val glowOuterDelay: Int = 0,
    val glowOuterEasing: Easing = EaseIn,
    val glowInnerDelay: Int = (700 * durationScale).toInt(),
    val glowInnerDuration: Int = (800 * durationScale).toInt(),
    val glowInnerEasing: Easing = LinearEasing,
    val sparkleOuterDelay: Int = (350 * durationScale).toInt(),
    val sparkleOuterDuration: Int = (750 * durationScale).toInt(),
    val sparkleOuterEasing: Easing = LinearEasing,
    val sparkleInnerDelay: Int = (750 * durationScale).toInt(),
    val sparkleInnerDuration: Int = (700 * durationScale).toInt(),
    val sparkleInnerEasing: Easing = LinearEasing,
)
