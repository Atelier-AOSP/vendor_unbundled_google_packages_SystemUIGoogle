/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screenshot

import android.graphics.RenderEffect
import android.graphics.Shader
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import com.android.systemui.screenshot.ThumbnailObserver
import com.android.systemui.surfaceeffects.view.RenderEffectDrawCallback
import com.google.android.systemui.screenshot.surfaceeffects.gloweffect.GlowPieEffect
import com.google.android.systemui.screenshot.surfaceeffects.gloweffect.GlowPieEffectConfig
import com.google.android.systemui.screenshot.surfaceeffects.revealeffect.RippleRevealEffect
import com.google.android.systemui.screenshot.surfaceeffects.revealeffect.RippleRevealEffectConfig
import kotlin.math.max

/** Plays the Pearl reveal and border glow on the screenshot thumbnail. */
class ThumbnailObserverGoogle : ThumbnailObserver() {
    var pearlEnabled = false
        set(value) {
            Log.d(TAG, "Pearl enabled $value")
            field = value
        }

    private var rippleRevealEffect: RippleRevealEffect? = null
    private var glowBorderEffect: GlowPieEffect? = null

    private val thumbnailLayoutChangeListener =
        object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View,
                left: Int,
                top: Int,
                right: Int,
                bottom: Int,
                oldLeft: Int,
                oldTop: Int,
                oldRight: Int,
                oldBottom: Int,
            ) {
                if (pearlEnabled) {
                    rippleRevealEffect?.updateConfig(createRippleRevealConfig(v))
                }
            }
        }

    private val borderLayoutChangeListener =
        object : View.OnLayoutChangeListener {
            override fun onLayoutChange(
                v: View,
                left: Int,
                top: Int,
                right: Int,
                bottom: Int,
                oldLeft: Int,
                oldTop: Int,
                oldRight: Int,
                oldBottom: Int,
            ) {
                if (pearlEnabled) {
                    glowBorderEffect?.updateConfig(createGlowBorderConfig(v))
                    v.background.setTint(
                        v.context.getColor(
                            com.android.internal.R.color.materialColorPrimaryContainer
                        )
                    )
                }
            }
        }

    override fun setViews(image: ImageView, border: View) {
        val blurRadius = image.context.resources.displayMetrics.density * 20f
        val blurEffect =
            RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP)
        val rippleRevealEffectDrawCallback =
            object : RenderEffectDrawCallback {
                override fun onDraw(renderEffect: RenderEffect) {
                    image.setRenderEffect(RenderEffect.createChainEffect(renderEffect, blurEffect))
                }
            }
        // ??? Name not recoverable: R8 merged this object's class into
        // glowBorderEffectDrawCallback's.
        val rippleRevealStateChangedCallback =
            object : RippleRevealEffect.AnimationStateChangedCallback {
                override fun onStart() {
                    image.visibility = View.VISIBLE
                }

                override fun onEnd() {
                    image.visibility = View.INVISIBLE
                }
            }
        rippleRevealEffect =
            RippleRevealEffect(
                createRippleRevealConfig(image),
                rippleRevealEffectDrawCallback,
                rippleRevealStateChangedCallback,
            )
        image.addOnLayoutChangeListener(thumbnailLayoutChangeListener)

        val glowBorderEffectDrawCallback =
            object : RenderEffectDrawCallback {
                override fun onDraw(renderEffect: RenderEffect) {
                    border.setRenderEffect(renderEffect)
                }
            }
        glowBorderEffect =
            GlowPieEffect(createGlowBorderConfig(border), glowBorderEffectDrawCallback)
        border.addOnLayoutChangeListener(borderLayoutChangeListener)
    }

    override fun onEntranceStarted() {
        Log.d(TAG, "Entrance started")
    }

    override fun onEntranceComplete() {
        Log.d(TAG, "Entrance complete")
        if (!pearlEnabled) {
            return
        }
        rippleRevealEffect?.play()
        glowBorderEffect?.play()
    }

    private fun createGlowBorderConfig(border: View): GlowPieEffectConfig {
        val width = border.width.toFloat()
        val height = border.height.toFloat()
        val primaryColor =
            border.context.getColor(com.android.internal.R.color.materialColorPrimaryContainer)
        val tertiaryColor =
            border.context.getColor(com.android.internal.R.color.materialColorTertiaryContainer)
        return GlowPieEffectConfig(
            centerX = width * 0.5f,
            centerY = border.height * 0.5f,
            width = width,
            height = height,
            cornerRadius =
                TypedValue.applyDimension(
                    TypedValue.COMPLEX_UNIT_DIP,
                    32f,
                    border.context.resources.displayMetrics,
                ),
            colors = intArrayOf(primaryColor, tertiaryColor, primaryColor),
        )
    }

    private fun createRippleRevealConfig(image: View): RippleRevealEffectConfig {
        val maxRadius = max(image.width, image.height) * 3f
        val minRadius = 0.05f * maxRadius
        return RippleRevealEffectConfig(
            centerX = image.width * 0.5f,
            centerY = image.height.toFloat(),
            innerRadiusStart = minRadius,
            innerRadiusEnd = maxRadius,
            outerRadiusStart = minRadius * 1.25f,
            outerRadiusEnd = maxRadius * 1.25f,
            pixelDensity = image.context.resources.displayMetrics.density,
            innerColor =
                image.context.getColor(com.android.internal.R.color.materialColorPrimaryContainer),
            outerColor =
                image.context.getColor(com.android.internal.R.color.materialColorTertiaryContainer),
        )
    }

    private companion object {
        const val TAG = "ThumbnailObserver"
    }
}
