/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot.surfaceeffects.revealeffect

import android.graphics.RuntimeShader
import com.android.systemui.surfaceeffects.core.shaderutil.SdfShaderLibrary
import com.android.systemui.surfaceeffects.core.shaderutil.ShaderUtilLibrary

/** Two expanding circles with sparkles that reveal the content underneath. */
class RippleRevealShader : RuntimeShader(RIPPLE_REVEAL_SHADER) {

    fun applyConfig(config: RippleRevealEffectConfig) {
        setFloatUniform("in_center", config.centerX, config.centerY)
        setFloatUniform("in_innerRadius", config.innerRadiusStart)
        setFloatUniform("in_outerRadius", config.outerRadiusStart)
        setFloatUniform("in_blur", config.blurAmount)
        setFloatUniform("in_pixelDensity", config.pixelDensity)
        setFloatUniform("in_sparkleScale", config.sparkleScale)
        setFloatUniform("in_sparkleStrength", config.sparkleStrength)
        setColorUniform("in_innerColor", config.innerColor)
        setColorUniform("in_outerColor", config.outerColor)
    }

    // language=AGSL
    // R8 folded the shader into one string; the names of its parts are reconstructed.
    private companion object {
        private const val MAIN_SHADER =
            """
            uniform shader in_dst;
            uniform half in_dstAlpha;
            uniform half in_time;
            uniform vec2 in_center;
            uniform half in_innerRadius;
            uniform half in_outerRadius;
            uniform half in_sparkleStrength;
            uniform half in_blur;
            uniform half in_pixelDensity;
            uniform half in_sparkleScale;
            uniform half in_sparkleAlpha;
            layout(color) uniform vec4 in_innerColor;
            layout(color) uniform vec4 in_outerColor;

            vec4 main(vec2 p) {
                half innerMask = soften(sdCircle(p - in_center, in_innerRadius), in_blur);
                half outerMask = soften(sdCircle(p - in_center, in_outerRadius), in_blur);

                // Flip it since we are interested in the circle.
                innerMask = 1.-innerMask;
                outerMask = 1.-outerMask;

                // Color two circles using the mask.
                vec4 inColor = vec4(in_innerColor.rgb, 1.) * in_innerColor.a;
                vec4 outColor = vec4(in_outerColor.rgb, 1.) * in_outerColor.a;
                vec4 blend = mix(inColor, outColor, innerMask);

                vec4 dst = vec4(in_dst.eval(p).rgb, 1.);
                dst *= in_dstAlpha;
                blend *= blend.a;
                // Do normal blend with the background.
                blend = blend + dst * (1. - blend.a);

                float sparkle =
                    sparkles(p - mod(p, in_pixelDensity * in_sparkleScale), in_time);
                sparkle *= in_sparkleStrength * in_sparkleAlpha;
                // Add sparkles with color tint.
                blend += inColor * sparkle;

                // Mask everything at the end.
                blend *= outerMask;

                return blend;
            }
        """

        private const val RIPPLE_REVEAL_SHADER =
            ShaderUtilLibrary.SHADER_LIB +
                SdfShaderLibrary.SHADER_SDF_OPERATION_LIB +
                SdfShaderLibrary.CIRCLE_SDF +
                MAIN_SHADER
    }
}
