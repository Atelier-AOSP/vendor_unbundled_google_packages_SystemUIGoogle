/*
 * SPDX-FileCopyrightText: 2025 The Android Open Source Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clocks

import android.view.View
import android.view.ViewGroup
import com.android.systemui.clocks.controller.ClockLayerController
import com.android.systemui.clocks.view.DigitalFaceViewGroup
import com.android.systemui.customization.clocks.AnimationState
import com.android.systemui.customization.clocks.ClockContext
import com.android.systemui.customization.clocks.ClockContextImpl
import com.android.systemui.customization.clocks.TypefaceCache
import com.android.systemui.log.core.MessageBuffer
import com.android.systemui.plugins.keyguard.ui.clocks.ClockAssets
import com.android.systemui.plugins.keyguard.ui.clocks.ClockFaceLayout

interface TypeFactory {
    fun createViewGroup(
        clockCtx: CustomClockContext,
        face: ClockFace,
        isLargeClock: Boolean,
    ): ViewGroup

    fun createComposedView(
        clockCtx: CustomClockContext,
        layer: ComposedDigitalHandLayer,
        dozeState: AnimationState,
    ): DigitalFaceViewGroup<*>

    fun createLayerController(
        clockCtx: CustomClockContext,
        layer: ClockLayer,
        isLargeClock: Boolean,
    ): ClockLayerController

    fun createLayout(clockCtx: CustomClockContext, face: ClockFace, view: View): ClockFaceLayout
}

// Stock also keeps a listener list here; R8 stripped everything that used it, so its element
// type can't be recovered and it is left out.
class ClockAssetSupplier(private var assets: ClockAssets?)

class CustomClockContext(
    val factory: TypeFactory,
    val assetLoader: AssetLoader,
    val typefaceCache: TypefaceCache<FontSpec>,
    private val assetSupplier: ClockAssetSupplier,
    private val innerCtx: ClockContextImpl,
) : ClockContext by innerCtx {
    fun copy(messageBuffer: MessageBuffer): CustomClockContext {
        return CustomClockContext(
            factory,
            assetLoader.copy(messageBuffer = messageBuffer),
            typefaceCache,
            assetSupplier,
            innerCtx.copy(messageBuffer = messageBuffer),
        )
    }
}
