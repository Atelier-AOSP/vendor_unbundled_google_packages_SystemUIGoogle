/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks.view

import com.android.systemui.customization.clocks.TextStyle
import com.android.systemui.customization.clocks.view.HorizontalAlignment
import com.android.systemui.customization.clocks.view.IDigitalClockTextView
import com.android.systemui.customization.clocks.view.VerticalAlignment
import com.android.systemui.plugins.keyguard.ui.clocks.ThemeConfig

interface ICustomDigitalTextView : IDigitalClockTextView {
    var verticalAlignment: VerticalAlignment
    var horizontalAlignment: HorizontalAlignment

    fun applyStyles(textStyle: TextStyle, aodStyle: TextStyle?)

    fun applyTextSize(targetFontSizePx: Float?, constrainedByHeight: Boolean)

    fun animateDoze(isDozing: Boolean, isAnimated: Boolean)

    fun updateTheme(theme: ThemeConfig)
}
