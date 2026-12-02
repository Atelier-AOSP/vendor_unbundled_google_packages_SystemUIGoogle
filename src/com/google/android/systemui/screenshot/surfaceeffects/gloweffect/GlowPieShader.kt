/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot.surfaceeffects.gloweffect

import android.graphics.RuntimeShader
import android.util.Log
import com.android.systemui.surfaceeffects.core.shaderutil.SdfShaderLibrary
import com.android.systemui.surfaceeffects.core.shaderutil.ShaderUtilLibrary

/** Rounded box glow made of a base glow and two rotating glowing pies. */
class GlowPieShader : RuntimeShader(GLOW_PIE_SHADER) {

    fun applyConfig(config: GlowPieEffectConfig) {
        setFloatUniform("in_center", config.centerX, config.centerY)
        setFloatUniform("in_size", config.width, config.height)
        setFloatUniform("in_cornerRad", config.cornerRadius)

        val colors = config.colors
        if (colors.size != 3) {
            Log.wtf(TAG, "The number of colors must be 3")
            return
        }
        setColorUniform("in_colors0", colors[0])
        setColorUniform("in_colors1", colors[1])
        setColorUniform("in_colors2", colors[2])
    }

    // language=AGSL
    // R8 folded the shader into one string; the names of its parts are reconstructed.
    private companion object {
        private val TAG = GlowPieShader::class.java.simpleName

        private const val UNIFORMS =
            """
            uniform shader in_dst;
            uniform vec2 in_center;
            uniform vec2 in_size;
            uniform half in_cornerRad;
            uniform float[3] in_angles;
            uniform float[3] in_alphas;
            uniform float[3] in_bottomThresholds;
            uniform float[3] in_topThresholds;
            layout(color) uniform vec4 in_colors0;
            layout(color) uniform vec4 in_colors1;
            layout(color) uniform vec4 in_colors2;
        """

        private const val REMAP =
            """
            float remap(float in_start, float in_end, float out_start, float out_end, float x) {
                x = (x - in_start) / (in_end - in_start);
                x = clamp(x, 0., 1.);
                return x * (out_end - out_start) + out_start;
            }
        """

        private const val PIE_GLOW =
            """
            void pieGlow(
                half box,
                vec2 c,
                half angle,
                vec3 color,
                half pieAlpha,
                half glowAlpha,
                vec2 angleThresholds,
                inout vec4 inout_pie) {

                // Apply angular rotation.
                half co = cos(angle), si = sin(angle);
                mat2 rotM = mat2(co, -si, si, co); // 2D rotation matrix
                c *= rotM;

                // We rotate based on the cosine value, since we want to avoid using inverse
                // trig function, which in this case is atan.

                // Dot product with vec2(1., 0.) and bring the range to [0,1].
                // Same as dot(normalize(c), vec2(1.,0) * 0.5 + 0.5
                half d = normalize(c).x * 0.5 + 0.5;

                // Those thresholds represents each end of the pie.
                float bottomThreshold = angleThresholds[0];
                float topThreshold = angleThresholds[1];
                float angleMask = remap(bottomThreshold, topThreshold, 0., 1., d);

                half boxMask = step(box, 0.);
                vec4 pie = vec4(color, 1.0) * boxMask * pieAlpha;

                // We are drawing the same pie but with more blur.
                half glowMask = 1. - smoothstep(0., 0.4, box);
                // Apply some curve for the glow. (Can take out)
                glowMask *= glowMask * glowMask;
                vec4 glow = vec4(color, 1.0) * glowMask * glowAlpha;

                // Blend glow and pie.
                vec4 comp = glow + pie * (1. - glow.a);
                // Apply angle mask at the end together.
                comp *= angleMask;

                inout_pie = comp + inout_pie * (1. - comp.a);
            }
            """

        private const val MAIN_SHADER =
            """
        vec4 main(vec2 p) {
            vec4 pie = vec4(0.);

            vec2 c = p - in_center;
            half box = sdRoundedBox(c, in_size, in_cornerRad);

            // Base glow (drawn at the bottom)
            pieGlow(
                box,
                c,
                in_angles[0],
                in_colors0.rgb,
                /* pieAlpha= */ 1., // We always show the base color.
                /* glowAlpha= */ in_alphas[0],
                vec2(in_bottomThresholds[0], in_topThresholds[0]),
                pie
            );

            // First pie
            pieGlow(
                box,
                c,
                in_angles[1],
                in_colors1.rgb,
                /* pieAlpha= */ in_alphas[1],
                /* glowAlpha= */ in_alphas[1],
                vec2(in_bottomThresholds[1], in_topThresholds[1]),
                pie
            );

            // Second pie (drawn on top)
            pieGlow(
                box,
                c,
                in_angles[2],
                in_colors2.rgb,
                /* pieAlpha= */ in_alphas[2],
                /* glowAlpha= */ in_alphas[2],
                vec2(in_bottomThresholds[2], in_topThresholds[2]),
                pie
            );

            return pie;
        }
        """

        private const val GLOW_PIE_SHADER =
            ShaderUtilLibrary.SHADER_LIB +
                SdfShaderLibrary.SHADER_SDF_OPERATION_LIB +
                SdfShaderLibrary.ROUNDED_BOX_SDF +
                UNIFORMS +
                REMAP +
                PIE_GLOW +
                MAIN_SHADER
    }
}
