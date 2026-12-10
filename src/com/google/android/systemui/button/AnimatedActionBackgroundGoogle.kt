/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.button

import android.content.Context
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.DrawableWrapper
import com.android.systemui.button.AnimatableActionBackground
import com.android.systemui.util.time.SystemClock
import com.google.android.energyeffects.EffectState
import com.google.android.energyeffects.EnergyShaderConfig
import com.google.android.energyeffects.LayoutConfig
import com.google.android.energyeffects.builder.DefaultChipConfig
import com.google.android.energyeffects.colors.EnergyColors
import com.google.android.energyeffects.view.EnergyShaderDrawable
import com.google.android.systemui.res.R

/**
 * Energy effects glow behind an animated action chip (smart replies, smart actions and the
 * screenshot Remember chip).
 */
// ??? Stock's constructor has three more defaulted parameters (one after isPhishing, two after
// insetVertical). Nothing reads them, so R8 removed them and their names and types are lost.
class AnimatedActionBackgroundGoogle(
    private val context: Context,
    clock: SystemClock,
    isPhishing: Boolean = false,
    private val insetVertical: Int = 0,
    private val shaderDrawable: EnergyShaderDrawable =
        createShaderDrawable(context, clock, isPhishing),
) : DrawableWrapper(shaderDrawable), AnimatableActionBackground {

    private val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }

    init {
        // ??? Stock reads the glow padding and drops it; whatever used it was lost.
        context.resources.getDimension(R.dimen.context_menu_action_chip_glow_padding)
    }

    override fun animate(
        onAnimationStarted: () -> Unit,
        onAnimationEnded: () -> Unit,
        onAnimationCancelled: () -> Unit,
    ) {
        shaderDrawable.onAnimationStarted = onAnimationStarted
        shaderDrawable.onAnimationEnded = onAnimationEnded
        shaderDrawable.onAnimationCancelled = onAnimationCancelled
        shaderDrawable.updateState(EffectState.ENTRY, false)
    }

    override fun stop() {
        shaderDrawable.cancelAllAnimations()
    }

    override fun onBoundsChange(bounds: Rect) {
        val insetBounds = Rect(bounds)
        insetBounds.inset(0, insetVertical)
        drawable?.bounds = insetBounds
    }

    companion object {
        private class AnimatedActionEnergyEffectsConfig(
            surfaceColor: Int,
            energyColors: EnergyColors,
        ) : DefaultChipConfig(surfaceColor, energyColors, surfaceColor) {
            override fun chipBaseConfig(): EnergyShaderConfig =
                super.chipBaseConfig()
                    .copy(
                        layout =
                            LayoutConfig(
                                cornerRadii = LayoutConfig.PILL_SHAPE_CORNER_RADII,
                                updateWidthForBounds = true,
                                spread = 0f,
                            )
                    )
        }

        // ??? Stock has this as a companion function; R8 inlined it and its name is lost.
        private fun createShaderDrawable(
            context: Context,
            clock: SystemClock,
            isPhishing: Boolean,
        ): EnergyShaderDrawable {
            val surfaceColor =
                context.getColor(com.android.internal.R.color.materialColorSurfaceBright)
            val energyColors =
                if (isPhishing) {
                    EnergyColors(
                        context.getColor(R.color.phishing_animated_action_button_inner_color),
                        context.getColor(R.color.phishing_animated_action_button_outer_color),
                        context.getColor(R.color.phishing_animated_action_button_outer_color),
                    )
                } else {
                    EnergyColors.of(
                        com.android.internal.R.color.materialColorSurfaceBright,
                        context,
                    )
                }
            val config = AnimatedActionEnergyEffectsConfig(surfaceColor, energyColors)
            lateinit var drawable: EnergyShaderDrawable
            drawable =
                EnergyShaderDrawable(
                    context,
                    config.initialConfig(),
                    config.createEffectsBuilder().buildKeyframeSequences(),
                    EffectState.HIDDEN,
                    { state ->
                        if (state == EffectState.ENTRY) {
                            drawable.updateState(EffectState.LOOP, false)
                        }
                    },
                    timeSupplierMs = { clock.currentTimeMillis() },
                    timeOffsetMs = null,
                )
            drawable.offsetAnchoredCenterByBounds = true
            return drawable
        }
    }
}
