/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks.inflate

import com.android.systemui.clocks.BaseClockProvider
import com.android.systemui.clocks.ComposedDigitalHandLayer
import com.android.systemui.clocks.CustomClockContext
import com.android.systemui.clocks.FontSpec
import com.android.systemui.clocks.inflate.view.InflateChildView
import com.android.systemui.clocks.inflate.view.InflateClockSmallViewGroup
import com.android.systemui.clocks.inflate.view.InflateClockViewGroup
import com.android.systemui.clocks.view.CustomDigitalTextView
import com.android.systemui.clocks.view.DigitalFaceViewGroup
import com.android.systemui.customization.clocks.AnimationState
import com.android.systemui.plugins.annotations.Requires
import com.android.systemui.plugins.keyguard.ui.clocks.ClockProviderPlugin

@Requires(target = ClockProviderPlugin::class, version = ClockProviderPlugin.VERSION)
class InflateClockProvider : BaseClockProvider(listOf(InflateDesign)) {
    override val factory = TypeFactory()

    class TypeFactory : BaseTypeFactory() {
        override fun createComposedView(
            clockCtx: CustomClockContext,
            layer: ComposedDigitalHandLayer,
            dozeState: AnimationState,
        ): DigitalFaceViewGroup<*> {
            return when (layer.customizedView) {
                "InflateClockView" -> InflateClockViewGroup(clockCtx)
                "InflateClockViewSmall" -> InflateClockSmallViewGroup(clockCtx, layer)
                else -> super.createComposedView(clockCtx, layer, dozeState)
            }
        }

        override fun createTextView(
            clockCtx: CustomClockContext,
            font: FontSpec,
        ): CustomDigitalTextView {
            return InflateChildView(clockCtx, font)
        }
    }
}
