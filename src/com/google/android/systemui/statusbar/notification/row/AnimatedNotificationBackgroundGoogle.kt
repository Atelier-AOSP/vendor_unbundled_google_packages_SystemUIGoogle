/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.row

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.SizeF
import android.view.animation.Interpolator
import com.android.app.animation.Interpolators
import com.android.systemui.statusbar.notification.row.AnimatedNotificationBackground
import com.android.systemui.statusbar.notification.row.ExpandableView
import com.android.systemui.util.animation.data.repository.AnimationStatusRepository
import com.android.systemui.util.time.SystemClock
import com.google.android.energyeffects.EffectState
import com.google.android.energyeffects.colors.EnergyColors
import com.google.android.energyeffects.getTyped
import com.google.android.energyeffects.shader.ShaderUniforms
import com.google.android.energyeffects.view.EnergyShaderDrawable
import kotlin.math.max
import kotlin.math.pow

/**
 * Energy effects background behind a notification row, used for animated notifications and Gemini
 * computer control notifications.
 */
class AnimatedNotificationBackgroundGoogle(
    context: Context,
    private val animationStatusRepository: AnimationStatusRepository,
    clock: SystemClock,
) : AnimatedNotificationBackground(context) {

    private var actualHeight = 0

    private val cardConfig =
        NotificationCardConfig(
            context.resources.getColor(
                com.android.internal.R.color.materialColorSurfaceContainer,
                context.theme,
            ),
            EnergyColors.of(com.android.internal.R.color.materialColorSurfaceContainer, context),
        )

    private val energyShaderDrawable: EnergyShaderDrawable =
        EnergyShaderDrawable(
            context,
            cardConfig.initialConfig(),
            cardConfig.createEffectsBuilder().buildKeyframeSequences(),
            EffectState.HIDDEN,
            { state ->
                if (state == EffectState.ENTRY) {
                    energyShaderDrawable.updateState(EffectState.LOOP, false)
                }
            },
            timeSupplierMs = { clock.currentTimeMillis() },
        )

    private val heightInterpolator =
        ConstrainedRangeInterpolator(
            Interpolators.EMPHASIZED,
            0f,
            HEIGHT_END_MS / APPEAR_DURATION_MS,
        )

    private val widthInterpolator =
        ConstrainedRangeInterpolator(
            Interpolators.EMPHASIZED,
            WIDTH_START_MS / APPEAR_DURATION_MS,
            1f,
        )

    private val contentAlphaInterpolator =
        ConstrainedRangeInterpolator(
            Interpolators.LINEAR,
            CONTENT_ALPHA_START_MS / APPEAR_DURATION_MS,
            CONTENT_ALPHA_END_MS / APPEAR_DURATION_MS,
        )

    private val backgroundAlphaInterpolator =
        ConstrainedRangeInterpolator(
            Interpolators.LINEAR,
            BACKGROUND_ALPHA_START_MS / APPEAR_DURATION_MS,
            BACKGROUND_ALPHA_END_MS / APPEAR_DURATION_MS,
        )

    override val appearAnimationParams =
        AppearAnimationParams(
            APPEAR_DURATION_MS,
            widthInterpolator,
            heightInterpolator,
            contentAlphaInterpolator,
            getMinSize(),
        )

    init {
        energyShaderDrawable.callback = this
        setWillNotDraw(false)
        energyShaderDrawable.alpha = 0
        energyShaderDrawable.offsetAnchoredCenterByBounds = true
        clipToOutline = false
        clipBounds = null
    }

    // ??? Name: R8 inlined it into the constructor.
    private fun getMinSize(): SizeF {
        if (energyShaderDrawable.initialConfig.layout.limitRadiiByBounds) {
            return SizeF(0f, 0f)
        }
        val radii =
            energyShaderDrawable.energyShaderConfig.getTyped(
                ShaderUniforms.cornerRadii,
                floatArrayOf(0f, 0f, 0f, 0f),
            )
        return SizeF(
            max(radii[3] + radii[1], radii[2] + radii[0]) * energyShaderDrawable.density,
            max(radii[3] + radii[2], radii[1] + radii[0]) * energyShaderDrawable.density,
        )
    }

    override fun getBackground(): Drawable = energyShaderDrawable

    override fun getBackgroundHeight(): Int = energyShaderDrawable.bounds.height()

    override fun onAppearAnimationStarted(
        targetWidth: Int,
        targetHeight: Int,
        clipSide: ExpandableView.ClipSide,
    ) {
        energyShaderDrawable.energyShaderConfig[ShaderUniforms.resolution] =
            floatArrayOf(targetWidth.toFloat(), targetHeight.toFloat())
        energyShaderDrawable.energyShaderConfig[ShaderUniforms.panelAlpha] = 1f
        if (animationStatusRepository.areAnimationsEnabledCurrently()) {
            energyShaderDrawable.updateState(EffectState.ENTRY, false)
        } else {
            energyShaderDrawable.updateState(EffectState.LOOP, true)
        }
    }

    override fun onAppearAnimationUpdated(
        fraction: Float,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        val spread = (1f - fraction.pow(2)).coerceIn(0f, 1f) * APPEAR_MAX_SPREAD
        energyShaderDrawable.alpha =
            (backgroundAlphaInterpolator.getInterpolation(fraction) * 255f).toInt()
        energyShaderDrawable.setBounds(left, top, right, bottom)
        energyShaderDrawable.energyShaderConfig[ShaderUniforms.spread] = spread
    }

    override fun onAppearAnimationSkipped() {
        energyShaderDrawable.updateState(EffectState.LOOP, true)
    }

    override fun onAppearAnimationFinished(
        wasAppearing: Boolean,
        isCycling: Boolean,
        cancelled: Boolean,
    ) {
        if (energyShaderDrawable.alpha != 255) {
            energyShaderDrawable.alpha = 255
        }
        if (wasAppearing) {
            val targetHeight = if (actualHeight > 0) actualHeight else height
            energyShaderDrawable.setBounds(0, 0, width, targetHeight)
        }
        if (!cancelled) {
            energyShaderDrawable.updateState(EffectState.LOOP, !wasAppearing && !isCycling)
        }
    }

    override fun onDisappearAnimationStarted(clipSide: ExpandableView.ClipSide) {
        energyShaderDrawable.updateState(EffectState.EXIT)
    }

    override fun onDisappearAnimationFinished(cancelled: Boolean) {
        if (!cancelled) {
            energyShaderDrawable.updateState(EffectState.HIDDEN)
        }
    }

    override fun setActualHeight(height: Int) {
        if (actualHeight != height) {
            actualHeight = height
            updateDimensions(width, height)
        }
    }

    override fun setRadii(top: Float, bottom: Float) {
        val topDp = top / energyShaderDrawable.density
        val bottomDp = bottom / energyShaderDrawable.density
        energyShaderDrawable.energyShaderConfig[ShaderUniforms.cornerRadii] =
            floatArrayOf(bottomDp, topDp, bottomDp, topDp)
    }

    override fun resetColors() {
        resetInternal(false)
    }

    override fun reset() {
        resetInternal(true)
    }

    private fun resetInternal(full: Boolean) {
        cardConfig.surfaceColor =
            context.resources.getColor(
                com.android.internal.R.color.materialColorSurfaceContainer,
                context.theme,
            )
        cardConfig.energyColors =
            EnergyColors.of(com.android.internal.R.color.materialColorSurfaceContainer, context)
        // ??? Name and parameter order: R8 inlined this library method into its only caller. With
        // full set it also cancels the animations, restarts the time animator and goes back to the
        // initial state; otherwise it only applies the color uniforms of the new config.
        energyShaderDrawable.updateConfig(
            cardConfig.initialConfig(),
            cardConfig.createEffectsBuilder().buildKeyframeSequences(),
            full,
        )
    }

    override fun onDraw(canvas: Canvas) {
        energyShaderDrawable.draw(canvas)
        super.onDraw(canvas)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateDimensions(w, actualHeight)
    }

    override fun verifyDrawable(who: Drawable): Boolean =
        who == energyShaderDrawable || super.verifyDrawable(who)

    private fun updateDimensions(width: Int, height: Int) {
        val bounds = energyShaderDrawable.bounds
        if (width == bounds.width() && height == bounds.height()) {
            return
        }
        energyShaderDrawable.setBounds(
            bounds.left,
            bounds.top,
            bounds.left + width,
            bounds.top + height,
        )
        energyShaderDrawable.energyShaderConfig[ShaderUniforms.resolution] =
            floatArrayOf(width.toFloat(), height.toFloat())
    }

    /** Maps [minLimit]..[maxLimit] of the input onto the full range of [rangeInterpolator]. */
    private class ConstrainedRangeInterpolator(
        private val rangeInterpolator: Interpolator,
        private val minLimit: Float,
        private val maxLimit: Float,
    ) : Interpolator {
        override fun getInterpolation(input: Float): Float =
            rangeInterpolator.getInterpolation(
                ((input - minLimit) / (maxLimit - minLimit)).coerceIn(0f, 1f)
            )
    }

    private companion object {
        // ??? Unused in stock; whatever logged with it was stripped.
        val TAG = AnimatedNotificationBackgroundGoogle::class.simpleName

        // ??? Names: R8 folded these into the interpolator limits as fractions of the duration.
        const val APPEAR_DURATION_MS = 1550L
        const val HEIGHT_END_MS = 1500f
        const val WIDTH_START_MS = 50f
        const val CONTENT_ALPHA_START_MS = 133f
        const val CONTENT_ALPHA_END_MS = 283f
        const val BACKGROUND_ALPHA_START_MS = 100f
        const val BACKGROUND_ALPHA_END_MS = 250f
        const val APPEAR_MAX_SPREAD = 16f
    }
}
