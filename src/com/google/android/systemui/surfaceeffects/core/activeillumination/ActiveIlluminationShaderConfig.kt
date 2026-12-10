/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.surfaceeffects.core.activeillumination

/** Parameters used to draw [ActiveIlluminationShader]. */
data class ActiveIlluminationShaderConfig(
    val glowColor: Int = 0xFFFFE9C7.toInt(),
    val distortionStrength: Float = 0.3f,
    val sparkleTrailOffsetDp: Float = 42f,
    val noiseGridNum: Float = 1.6f,
    val lumaMatteBlendFactor: Float = 0.45f,
    val lumaMatteOverallBrightness: Float = 0.75f,
    val inverseLuma: Float = 1f,
    val maxAlpha: Float = 0.88f,
    /** Horizontal origin in px. Defaults to the horizontal center of the surface. */
    val originX: Float? = null,
    /** Vertical origin in px. */
    val originY: Float = 60f,
)
