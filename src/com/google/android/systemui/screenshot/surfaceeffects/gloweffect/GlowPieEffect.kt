/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot.surfaceeffects.gloweffect

import android.animation.ValueAnimator
import android.graphics.RenderEffect
import androidx.annotation.VisibleForTesting
import com.android.systemui.surfaceeffects.view.RenderEffectDrawCallback
import com.google.android.systemui.screenshot.surfaceeffects.utils.MathUtils
import kotlin.math.PI

/**
 * Glow around a rounded box: two glowing pies sweep around the box and fade out while a base glow
 * fades in.
 */
class GlowPieEffect(
    config: GlowPieEffectConfig,
    private val renderEffectDrawCallback: RenderEffectDrawCallback,
) {
    private val glowPieShader = GlowPieShader().apply { applyConfig(config) }

    @VisibleForTesting
    val mainAnimator: ValueAnimator = ValueAnimator.ofFloat(0f, 1f).apply { duration = 3500L }

    fun updateConfig(newConfig: GlowPieEffectConfig) {
        glowPieShader.applyConfig(newConfig)
    }

    fun play() {
        if (mainAnimator.isRunning) {
            return
        }

        firstGlowPie.progress = 0f
        firstGlowPie.time = 0f
        secondGlowPie.progress = 0f
        secondGlowPie.time = 0f

        mainAnimator.addUpdateListener(
            object : ValueAnimator.AnimatorUpdateListener {
                override fun onAnimationUpdate(animator: ValueAnimator) {
                    val time = animator.currentPlayTime.toFloat()
                    baseGlow.time = time
                    firstGlowPie.updateProgress(time)
                    secondGlowPie.updateProgress(time)

                    glowPieShader.setFloatUniform(
                        "in_angles",
                        floatArrayOf(0f, firstGlowPie.angle(), secondGlowPie.angle()),
                    )
                    glowPieShader.setFloatUniform(
                        "in_bottomThresholds",
                        floatArrayOf(
                            0f,
                            MathUtils.lerp(1f, -0.63f, firstGlowPie.progress),
                            MathUtils.lerp(1f, -0.63f, secondGlowPie.progress),
                        ),
                    )
                    glowPieShader.setFloatUniform(
                        "in_topThresholds",
                        floatArrayOf(
                            0f,
                            MathUtils.lerp(1.63f, 0f, firstGlowPie.progress),
                            MathUtils.lerp(1.63f, 0f, secondGlowPie.progress),
                        ),
                    )
                    glowPieShader.setFloatUniform(
                        "in_alphas",
                        floatArrayOf(baseGlow.alpha(), firstGlowPie.alpha(), secondGlowPie.alpha()),
                    )

                    renderEffectDrawCallback.onDraw(
                        RenderEffect.createRuntimeShaderEffect(glowPieShader, "in_dst")
                    )
                }
            }
        )
        mainAnimator.start()
    }

    private interface GlowPie {
        val startMs: Float
        val endMs: Float
        val startAngle: Float
        val endAngle: Float
        val alphaFadeStartMs: Float
        val alphaFadeEndMs: Float
        var progress: Float
        var time: Float
        val maxOpacity: Float

        fun updateProgress(time: Float) {
            progress = MathUtils.constrainedMap(0f, 1f, startMs, endMs, time)
            this.time = time
        }

        fun angle(): Float =
            -(progress * PI.toFloat() +
                MathUtils.constrainedMap(startAngle, endAngle, 0f, 1f, progress))

        fun alpha(): Float =
            MathUtils.constrainedMap(maxOpacity, 0f, alphaFadeStartMs, alphaFadeEndMs, time)
    }

    // ??? Stock also overrides angle() and updateProgress() here. Nothing calls them, so R8
    // replaced both bodies with `throw null` and the originals are not recoverable.
    private data class BaseGlow(
        override val startMs: Float = 0f,
        override val endMs: Float = 0f,
        override val startAngle: Float = 0f,
        override val endAngle: Float = 0f,
        override val alphaFadeStartMs: Float = 2750f,
        override val alphaFadeEndMs: Float = 3450f,
        override val maxOpacity: Float = 0.6f,
    ) : GlowPie {
        override var progress: Float = 1f
        override var time: Float = 0f

        // The base glow fades in while the pies fade out.
        override fun alpha(): Float =
            MathUtils.constrainedMap(0f, maxOpacity, alphaFadeStartMs, alphaFadeEndMs, time)
    }

    private data class FirstGlowPie(
        override val startMs: Float = 250f,
        override val endMs: Float = 3090f,
        override val startAngle: Float = (-PI / 2).toFloat(),
        override val endAngle: Float = (4 * PI).toFloat(),
        override val alphaFadeStartMs: Float = 2840f,
        override val alphaFadeEndMs: Float = 3090f,
        override var progress: Float = 0f,
        override var time: Float = 0f,
        override val maxOpacity: Float = 0.5f,
    ) : GlowPie

    private data class SecondGlowPie(
        override val startMs: Float = 410f,
        override val endMs: Float = 3250f,
        override val startAngle: Float = (-PI / 2).toFloat(),
        override val endAngle: Float = (3 * PI).toFloat(),
        override val alphaFadeStartMs: Float = 3000f,
        override val alphaFadeEndMs: Float = 3250f,
        override var progress: Float = 0f,
        override var time: Float = 0f,
        override val maxOpacity: Float = 0.5f,
    ) : GlowPie

    // Shared by every instance, as in stock.
    private companion object {
        private val baseGlow = BaseGlow()
        private val firstGlowPie = FirstGlowPie()
        private val secondGlowPie = SecondGlowPie()
    }
}
