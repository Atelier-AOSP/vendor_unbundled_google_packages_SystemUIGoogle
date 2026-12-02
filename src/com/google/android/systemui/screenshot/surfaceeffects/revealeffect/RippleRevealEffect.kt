/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot.surfaceeffects.revealeffect

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.RenderEffect
import androidx.core.graphics.ColorUtils
import com.android.systemui.surfaceeffects.view.RenderEffectDrawCallback
import com.google.android.systemui.screenshot.surfaceeffects.utils.MathUtils
import kotlin.math.max
import kotlin.math.min

/** Ripple that expands from [RippleRevealEffectConfig]'s center and reveals the content. */
class RippleRevealEffect(
    private var config: RippleRevealEffectConfig,
    private val renderEffectCallback: RenderEffectDrawCallback,
    private val stateChangedCallback: AnimationStateChangedCallback,
) {
    private val rippleRevealShader = RippleRevealShader().apply { applyConfig(config) }
    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, 1f)

    fun updateConfig(newConfig: RippleRevealEffectConfig) {
        config = newConfig
        rippleRevealShader.applyConfig(newConfig)
    }

    fun play() {
        if (animator.isRunning) {
            return
        }

        animator.duration = config.duration.toLong()
        animator.addUpdateListener(
            object : ValueAnimator.AnimatorUpdateListener {
                override fun onAnimationUpdate(updatedAnimation: ValueAnimator) {
                    val time = updatedAnimation.currentPlayTime.toFloat()
                    rippleRevealShader.setFloatUniform("in_time", 0.00175f * time)

                    val progress = updatedAnimation.animatedValue as Float
                    val innerRadius =
                        MathUtils.lerp(config.innerRadiusStart, config.innerRadiusEnd, progress)
                    val outerRadius =
                        MathUtils.lerp(config.outerRadiusStart, config.outerRadiusEnd, progress)
                    rippleRevealShader.setFloatUniform("in_innerRadius", innerRadius)
                    rippleRevealShader.setFloatUniform("in_outerRadius", outerRadius)

                    val innerAlpha =
                        MathUtils.constrainedMap(
                            1f,
                            0f,
                            config.innerFadeOutStart,
                            config.duration,
                            time,
                        )
                    val outerAlpha =
                        MathUtils.constrainedMap(
                            1f,
                            0f,
                            config.outerFadeOutStart,
                            config.duration,
                            time,
                        )
                    val innerColor =
                        ColorUtils.setAlphaComponent(
                            config.innerColor,
                            MathUtils.lerp(0f, 255f, innerAlpha).toInt(),
                        )
                    val outerColor =
                        ColorUtils.setAlphaComponent(
                            config.outerColor,
                            MathUtils.lerp(0f, 255f, outerAlpha).toInt(),
                        )
                    rippleRevealShader.setColorUniform("in_innerColor", innerColor)
                    rippleRevealShader.setColorUniform("in_outerColor", outerColor)
                    rippleRevealShader.setFloatUniform("in_dstAlpha", max(innerAlpha, outerAlpha))
                    rippleRevealShader.setFloatUniform(
                        "in_sparkleAlpha",
                        min(innerAlpha, outerAlpha),
                    )

                    renderEffectCallback.onDraw(
                        RenderEffect.createRuntimeShaderEffect(rippleRevealShader, "in_dst")
                    )
                }
            }
        )
        animator.addListener(
            object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    stateChangedCallback.onEnd()
                }
            }
        )
        animator.start()
        stateChangedCallback.onStart()
    }

    interface AnimationStateChangedCallback {
        /** Triggered when the animation starts. */
        fun onStart()

        /** Triggered when the animation ends. */
        fun onEnd()
    }
}
