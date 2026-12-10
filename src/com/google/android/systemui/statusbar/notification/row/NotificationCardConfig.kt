/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.statusbar.notification.row

import com.google.android.energyeffects.EnergyShaderConfig
import com.google.android.energyeffects.PanelConfig
import com.google.android.energyeffects.builder.CardAnimationDirection
import com.google.android.energyeffects.builder.DefaultCardConfig
import com.google.android.energyeffects.colors.EnergyColors

/** Energy effects card config for the animated notification background. */
class NotificationCardConfig(surfaceColor: Int, energyColors: EnergyColors) :
    // ??? Stock may get SLIDE_DOWN from the library default; R8 merged DefaultCardConfig into this
    // class, so explicit and default arguments look the same.
    DefaultCardConfig(surfaceColor, energyColors, CardAnimationDirection.SLIDE_DOWN) {

    override fun cardBaseConfig(): EnergyShaderConfig {
        val config = super.cardBaseConfig()
        return config.copy(layout = config.layout.copy(limitRadiiByBounds = true))
    }

    override fun cardExitConfig(): EnergyShaderConfig {
        val config = super.cardExitConfig()
        val panel = config.panel ?: PanelConfig()
        return config.copy(panel = panel.copy(topBlurRadius = 64f, bottomBlurRadius = 32f))
    }
}
