/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.theme

import android.content.Context
import androidx.annotation.ColorRes
import com.android.systemui.dagger.SysUISingleton
import com.google.android.energyeffects.colors.EnergyColors
import java.io.PrintWriter
import javax.inject.Inject

/** Colors the boot animation is drawn with, written to the persist.bootanim.color* props. */
@SysUISingleton
class BootAnimationColorsProvider @Inject constructor(private val context: Context) {

    private val isEnergyColorsEnabled: Boolean
        get() = context.packageManager.hasSystemFeature(FEATURE_GEMINI_INTELLIGENCE_EXPERIENCE)

    fun getBootColors(): IntArray {
        if (!isEnergyColorsEnabled) {
            return intArrayOf(
                context.getColor(com.android.internal.R.color.system_brand_a_dark),
                context.getColor(com.android.internal.R.color.system_brand_c_dark),
                context.getColor(com.android.internal.R.color.system_brand_d_dark),
                context.getColor(com.android.internal.R.color.system_brand_b_dark),
            )
        }
        val primary = context.getColor(android.R.color.system_primary_dark)
        val primaryContainer = context.getColor(android.R.color.system_primary_container_dark)
        val energyColors = getEnergyColors(android.R.color.system_primary_dark)
        return intArrayOf(energyColors.end, primaryContainer, energyColors.mid, primary)
    }

    fun getEnergyColors(@ColorRes colorRes: Int): EnergyColors = EnergyColors.of(colorRes, context)

    // ??? Name: stock inlines this into the dump of both users.
    fun dump(pw: PrintWriter) {
        pw.println("  2026 Flag Enabled: $isEnergyColorsEnabled")
        try {
            val bootColors = getBootColors()
            pw.println("  Boot colors:")
            for ((i, color) in bootColors.withIndex()) {
                pw.println(String.format("    color${i + 1}: 0x%08X", color))
            }
        } catch (e: Exception) {
            pw.println("  Failed to fetch boot colors: ${e.message}")
        }
    }

    private companion object {
        const val FEATURE_GEMINI_INTELLIGENCE_EXPERIENCE =
            "com.google.android.feature.GEMINI_INTELLIGENCE_EXPERIENCE"
    }
}
