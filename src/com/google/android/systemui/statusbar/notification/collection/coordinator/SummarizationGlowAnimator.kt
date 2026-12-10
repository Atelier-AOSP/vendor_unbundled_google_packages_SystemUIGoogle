/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.collection.coordinator

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.view.animation.PathInterpolator

/**
 * Drives the glow behind the summarization spark: it fades the blur, its alpha and the exposure in,
 * holds them and fades them out again.
 */
class SummarizationGlowAnimator(
    context: Context,
    sparkWidth: Int,
    private val onUpdate: (blurRadius: Float, alpha: Float, exposure: Float) -> Unit,
    private val onAnimationStart: () -> Unit,
    private val onAnimationEnd: () -> Unit,
) {
    private val glowAnimatorSet = AnimatorSet()
    private val maxBlurRadius = sparkWidth / BLUR_RADIUS_DIVISOR
    private val maxExposure =
        if (
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
        ) {
            MAX_EXPOSURE_DARK
        } else {
            MAX_EXPOSURE_LIGHT
        }

    private var currentBlurRadius = 0f
    private var currentAlpha = 0f
    private var currentExposure = 0f

    // ??? Stock inlined start(), cancel() and isRunning into their callers; the names are
    // reconstructed.
    val isRunning: Boolean
        get() = glowAnimatorSet.isRunning

    init {
        setupAnimators()
    }

    fun start() {
        glowAnimatorSet.cancel()
        glowAnimatorSet.start()
    }

    fun cancel() {
        glowAnimatorSet.cancel()
    }

    private fun setupAnimators() {
        val blurIn =
            ValueAnimator.ofFloat(0f, maxBlurRadius).apply {
                duration = FADE_IN_DURATION_MS
                interpolator = EASE_IN_INTERPOLATOR
                addUpdateListener {
                    currentBlurRadius = it.animatedValue as Float
                    notifyUpdate()
                }
            }
        val alphaIn =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = FADE_IN_DURATION_MS
                interpolator = EASE_IN_INTERPOLATOR
                addUpdateListener {
                    currentAlpha = it.animatedValue as Float
                    notifyUpdate()
                }
            }
        val exposureIn =
            ValueAnimator.ofFloat(0f, maxExposure).apply {
                duration = FADE_IN_DURATION_MS
                interpolator = EASE_IN_INTERPOLATOR
                addUpdateListener {
                    currentExposure = it.animatedValue as Float
                    notifyUpdate()
                }
            }
        val hold =
            ValueAnimator.ofFloat(1f, 1f).apply {
                duration = HOLD_DURATION_MS
                addUpdateListener {
                    currentBlurRadius = maxBlurRadius
                    currentAlpha = 1f
                    currentExposure = maxExposure
                    notifyUpdate()
                }
            }
        val blurOut =
            ValueAnimator.ofFloat(maxBlurRadius, 0f).apply {
                duration = FADE_OUT_DURATION_MS
                interpolator = EASE_OUT_INTERPOLATOR
                addUpdateListener {
                    currentBlurRadius = it.animatedValue as Float
                    notifyUpdate()
                }
            }
        val alphaOut =
            ValueAnimator.ofFloat(1f, 0f).apply {
                duration = FADE_OUT_DURATION_MS
                interpolator = EASE_OUT_INTERPOLATOR
                addUpdateListener {
                    currentAlpha = it.animatedValue as Float
                    notifyUpdate()
                }
            }
        val exposureOut =
            ValueAnimator.ofFloat(maxExposure, 0f).apply {
                duration = FADE_OUT_DURATION_MS
                interpolator = EASE_OUT_INTERPOLATOR
                addUpdateListener {
                    currentExposure = it.animatedValue as Float
                    notifyUpdate()
                }
            }
        val fadeIn = AnimatorSet().apply { playTogether(blurIn, alphaIn, exposureIn) }
        val fadeOut = AnimatorSet().apply { playTogether(blurOut, alphaOut, exposureOut) }
        glowAnimatorSet.apply {
            playSequentially(fadeIn, hold, fadeOut)
            startDelay = START_DELAY_MS
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        reset()
                        onAnimationStart()
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        reset()
                        onAnimationEnd()
                    }
                }
            )
        }
    }

    private fun reset() {
        currentBlurRadius = 0f
        currentAlpha = 0f
        currentExposure = 0f
    }

    private fun notifyUpdate() {
        onUpdate(currentBlurRadius, currentAlpha, currentExposure)
    }

    companion object {
        private val EASE_IN_INTERPOLATOR = PathInterpolator(0.4f, 0f, 0.83f, 1f)
        private val EASE_OUT_INTERPOLATOR = PathInterpolator(0.17f, 0f, 0.83f, 0.83f)

        private const val BLUR_RADIUS_DIVISOR = 6f
        private const val MAX_EXPOSURE_DARK = 0.45f
        private const val MAX_EXPOSURE_LIGHT = 0.2f

        private const val START_DELAY_MS = 700L
        private const val FADE_IN_DURATION_MS = 500L
        private const val HOLD_DURATION_MS = 300L
        private const val FADE_OUT_DURATION_MS = 917L
    }
}
