/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks.metro

import android.view.ViewGroup
import com.android.systemui.clocks.BaseClockProvider
import com.android.systemui.clocks.ClockFace
import com.android.systemui.clocks.ClockLayer
import com.android.systemui.clocks.CustomClockContext
import com.android.systemui.clocks.DigitalHandLayer
import com.android.systemui.clocks.LottieTextStyle
import com.android.systemui.clocks.controller.ClockLayerController
import com.android.systemui.clocks.controller.DigitalHandLayerController
import com.android.systemui.clocks.metro.view.LottieDigitalTextView
import com.android.systemui.clocks.metro.view.MetroClockViewGroup
import com.android.systemui.plugins.annotations.Requires
import com.android.systemui.plugins.keyguard.ui.clocks.ClockProviderPlugin

@Requires(target = ClockProviderPlugin::class, version = ClockProviderPlugin.VERSION)
class MetroClockProvider : BaseClockProvider(listOf(MetroDesign)) {
    override val factory = TypeFactory()

    class TypeFactory : BaseTypeFactory() {
        override fun createViewGroup(
            clockCtx: CustomClockContext,
            face: ClockFace,
            isLargeClock: Boolean,
        ): ViewGroup {
            return MetroClockViewGroup(clockCtx, face.faceLayout)
        }

        override fun createLayerController(
            clockCtx: CustomClockContext,
            layer: ClockLayer,
            isLargeClock: Boolean,
        ): ClockLayerController {
            if (layer is DigitalHandLayer && layer.style is LottieTextStyle) {
                return DigitalHandLayerController(
                    clockCtx,
                    layer,
                    LottieDigitalTextView(clockCtx, isLargeClock),
                )
            }
            return super.createLayerController(clockCtx, layer, isLargeClock)
        }
    }
}
