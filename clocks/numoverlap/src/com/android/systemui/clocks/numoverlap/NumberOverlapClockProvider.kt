/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks.numoverlap

import com.android.systemui.clocks.BaseClockProvider
import com.android.systemui.clocks.ComposedDigitalHandLayer
import com.android.systemui.clocks.CustomClockContext
import com.android.systemui.clocks.FontSpec
import com.android.systemui.clocks.numoverlap.view.NumberOverlapChildView
import com.android.systemui.clocks.numoverlap.view.NumberOverlapClockViewGroup
import com.android.systemui.clocks.numoverlap.view.NumberOverlapSmallClockViewGroup
import com.android.systemui.clocks.view.CustomDigitalTextView
import com.android.systemui.clocks.view.DigitalFaceViewGroup
import com.android.systemui.customization.clocks.AnimationState
import com.android.systemui.plugins.annotations.Requires
import com.android.systemui.plugins.keyguard.ui.clocks.ClockProviderPlugin

@Requires(target = ClockProviderPlugin::class, version = ClockProviderPlugin.VERSION)
class NumberOverlapClockProvider : BaseClockProvider(listOf(NumberOverlapDesign)) {
    override val factory = TypeFactory()

    class TypeFactory : BaseTypeFactory() {
        override fun createComposedView(
            clockCtx: CustomClockContext,
            layer: ComposedDigitalHandLayer,
            dozeState: AnimationState,
        ): DigitalFaceViewGroup<*> {
            return when (layer.customizedView) {
                "NumberOverlap" -> NumberOverlapClockViewGroup(clockCtx, dozeState)
                "NumberOverlapSmall" -> NumberOverlapSmallClockViewGroup(clockCtx, layer, dozeState)
                else -> super.createComposedView(clockCtx, layer, dozeState)
            }
        }

        override fun createTextView(
            clockCtx: CustomClockContext,
            font: FontSpec,
        ): CustomDigitalTextView {
            return NumberOverlapChildView(clockCtx, font)
        }
    }
}
