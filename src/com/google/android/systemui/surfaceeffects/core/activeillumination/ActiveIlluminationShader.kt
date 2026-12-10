/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.surfaceeffects.core.activeillumination

import android.graphics.Color
import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Size
import com.android.systemui.surfaceeffects.core.shaderutil.ShaderUtilLibrary
import com.google.android.systemui.surfaceeffects.compose.ActiveIlluminationProgress
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/** Glow and sparkle cloud that grows from an origin point to cover the whole surface. */
class ActiveIlluminationShader : RuntimeShader(SHADER) {

    // ??? Name and signature: R8 inlined this into ActiveIlluminationNode.draw.
    fun setUniforms(
        config: ActiveIlluminationShaderConfig,
        progress: ActiveIlluminationProgress,
        density: Float,
        size: Size,
    ) {
        val color = config.glowColor
        val time = progress.elapsedTimeSeconds
        val glowAlpha = progress.glowAlpha
        val sparkleInner = progress.sparkleInner
        val glowOuter = progress.glowOuter
        val originX = config.originX ?: (size.width / 2f)
        val originY = config.originY

        // Distance from the origin to the farthest corner.
        val maxRadius =
            sqrt(
                max(originX, size.width - originX).pow(2) +
                    max(originY, size.height - originY).pow(2)
            )

        // Each ring moves from the origin towards the center as it grows.
        val centerOffsetX = size.width / 2f - originX
        val centerOffsetY = size.height / 2f - originY
        val glowInner = progress.glowInner
        val blur = progress.blur
        val outerRadiusRange = maxRadius + blur - 10f
        val innerRadiusStart = -blur
        val innerRadiusRange = 2f * blur + maxRadius
        val sparkleOuter = progress.sparkleOuter

        val aspectRatio = if (size.height == 0f) 1f else size.width / size.height

        setFloatUniform("iResolution", size.width, size.height)
        setFloatUniform("in_maskBlur", blur)
        setFloatUniform("in_distort_radial", 75f * glowOuter * config.distortionStrength)
        setFloatUniform("in_distort_xy", 75f * config.distortionStrength)
        setFloatUniform(
            "in_glowOuterCenter",
            originX + centerOffsetX * glowOuter,
            originY + centerOffsetY * glowOuter,
        )
        setFloatUniform(
            "in_glowInnerCenter",
            originX + centerOffsetX * glowInner,
            originY + centerOffsetY * glowInner,
        )
        setFloatUniform("in_glowOuterRadius", 10f + outerRadiusRange * glowOuter)
        setFloatUniform("in_glowInnerRadius", innerRadiusStart + innerRadiusRange * glowInner)
        setColorUniform("in_glowColor", colorWithAlpha(color, glowAlpha))
        setFloatUniform("in_gridNum", config.noiseGridNum)
        setFloatUniform("in_noiseMove", time * 0.3f, 0f, 0.4f * time)
        setFloatUniform("in_inverseLuma", config.inverseLuma)
        setFloatUniform("in_lumaMatteBlendFactor", config.lumaMatteBlendFactor)
        setFloatUniform("in_lumaMatteOverallBrightness", config.lumaMatteOverallBrightness)
        setFloatUniform("in_aspectRatio", aspectRatio)
        setFloatUniform("in_maxAlpha", config.maxAlpha)
        setFloatUniform("in_time", time)
        setFloatUniform("in_pixelDensity", density)
        // Sparkles fade out over the last 70% of the inner ring's progress.
        val sparkleFade = ((sparkleInner - 0.3f) / 0.7f).coerceIn(0f, 1f)
        setColorUniform("in_sparkleColor", colorWithAlpha(color, (1f - sparkleFade) * glowAlpha))
        setFloatUniform(
            "in_sparkleOuterCenter",
            originX + centerOffsetX * sparkleOuter,
            originY + centerOffsetY * sparkleOuter,
        )
        setFloatUniform(
            "in_sparkleInnerCenter",
            originX + centerOffsetX * sparkleInner,
            originY + centerOffsetY * sparkleInner,
        )
        setFloatUniform("in_sparkleOuterRadius", 10f + outerRadiusRange * sparkleOuter)
        setFloatUniform("in_sparkleInnerRadius", innerRadiusStart + innerRadiusRange * sparkleInner)
        setFloatUniform("in_sparkleTrailOffset", config.sparkleTrailOffsetDp * density)
    }

    private fun colorWithAlpha(color: Int, alpha: Float): Color =
        Color.valueOf(
            Color.red(color) / 255f,
            Color.green(color) / 255f,
            Color.blue(color) / 255f,
            Color.alpha(color) / 255f * alpha,
        )

    private companion object {
        // language=AGSL
        private const val MAIN_SHADER =
            """
            uniform float2 iResolution;

            // Distortion uniforms
            uniform float in_distort_radial;
            uniform float in_distort_xy;

            // Glow circle animation uniforms
            uniform float2 in_glowOuterCenter;
            uniform float2 in_glowInnerCenter;
            uniform float in_glowOuterRadius;
            uniform float in_glowInnerRadius;
            layout(color) uniform half4 in_glowColor;
            uniform float in_maskBlur;

            // Noise uniforms (used to make the glow organic and less uniform)
            uniform float in_gridNum;
            uniform float3 in_noiseMove;
            uniform float in_inverseLuma;
            uniform half in_lumaMatteBlendFactor;
            uniform half in_lumaMatteOverallBrightness;
            uniform float in_aspectRatio;
            uniform float in_maxAlpha;

            // Sparkles uniforms (adds premium sparkle layer)
            uniform float in_time;
            uniform float in_pixelDensity;
            layout(color) uniform half4 in_sparkleColor;
            uniform float2 in_sparkleOuterCenter;
            uniform float2 in_sparkleInnerCenter;
            uniform float in_sparkleOuterRadius;
            uniform float in_sparkleInnerRadius;
            uniform float in_sparkleTrailOffset;

            // Distortion helper (makes boundaries wavy and organic uniformly across the entire display)
            vec2 activeIlluminationDistort(vec2 p, float time, float distort_amount_radial, float distort_amount_xy) {
                vec2 wave1 = vec2(sin(p.y * 0.008 + time * 3.0 + 1.641),
                                  cos(p.x * 0.008 + 2.14 + time * 4.12)) * distort_amount_radial;
                vec2 wave2 = vec2(sin(p.x * 0.012 - p.y * 0.005 + time * 2.15 + 0.8123),
                                  cos(p.y * 0.012 + p.x * 0.005 + time * 5.931)) * distort_amount_xy;
                return p + wave1 + wave2;
            }

            // Distance field for a circle
            float sdCircle(float2 p, float2 center, float r) {
                return distance(p, center) - r;
            }

            half4 main(in float2 fragCoord) {
                float2 p = fragCoord;

                // --- Distortion ---
                vec2 p_distorted = activeIlluminationDistort(p, in_time, in_distort_radial, in_distort_xy);

                // --- Noise Calculation ---
                float2 uv = fragCoord / iResolution.xy;
                uv.x *= in_aspectRatio;
                float3 noiseP = float3(uv + in_noiseMove.xy, in_noiseMove.z) * in_gridNum;
                float base_noise_val = simplex3d(noiseP);
                base_noise_val = (base_noise_val * in_inverseLuma) * 0.5 + 0.5;
                float noise_luma_for_mix = saturate(base_noise_val * in_lumaMatteBlendFactor + in_lumaMatteOverallBrightness);

                // --- Main Glow Mask ---
                float dist1 = sdCircle(p_distorted, in_glowOuterCenter, in_glowOuterRadius);
                float dist2 = sdCircle(p_distorted, in_glowInnerCenter, in_glowInnerRadius);
                float combinedDist = max(dist1, -dist2);
                float raw_glow_alpha = (1.0 - smoothstep(-in_maskBlur, in_maskBlur, combinedDist)) * noise_luma_for_mix;
                float effective_glow_alpha = min(in_maxAlpha, in_glowColor.a * raw_glow_alpha);

                // Apply clamped alpha to glow color so premultiplied RGB is never greater than alpha (which causes GPU 1.0 blowout)
                float3 glow_contribution = in_glowColor.rgb * effective_glow_alpha;

                // --- Trailing Twinkle Sparkle Mask ---
                // Uses the exact same centers and outer radius as the glow, but offsets the inner erase
                // radius by in_sparkleTrailOffset so a glittering trail of sparkles lingers behind the retreating cloud!
                float dist2_sparkle = sdCircle(p_distorted, in_glowInnerCenter, in_glowInnerRadius - in_sparkleTrailOffset);
                float combinedDistSparkle = max(dist1, -dist2_sparkle);
                float sparkle_mask = 1.0 - smoothstep(-in_maskBlur, in_maskBlur, combinedDistSparkle);

                // --- Sparkles Calculation ---
                float dither = triangleNoise(fragCoord * in_pixelDensity) / 255.0;
                float sparkle_intensity_factor = 1.0 - base_noise_val;
                sparkle_intensity_factor = 0.5 * sparkle_intensity_factor;
                float sparkle_pattern = sparkles(p - mod(p, in_pixelDensity * 0.8), in_time);

                // Modulate sparkles alpha and clamp at 1.0 before premultiplying RGB.
                float effective_sparkle_alpha = min(1.0, saturate(in_sparkleColor.a * sparkle_pattern * sparkle_intensity_factor * sparkle_mask));
                float3 sparkle_contribution = in_sparkleColor.rgb * effective_sparkle_alpha;

                // --- Combine ---
                float final_alpha = max(effective_glow_alpha, effective_sparkle_alpha);
                float3 final_rgb = min(float3(final_alpha), glow_contribution + sparkle_contribution + dither * final_alpha);

                return half4(final_rgb, final_alpha);
            }
        """

        private const val SHADER = ShaderUtilLibrary.SHADER_LIB + MAIN_SHADER
    }
}
