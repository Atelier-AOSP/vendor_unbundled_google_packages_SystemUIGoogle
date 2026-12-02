/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.clipboardoverlay

import com.android.systemui.clipboardoverlay.ClipboardIndicationProvider
import com.android.systemui.clipboardoverlay.ClipboardOverlaySuppressionController
import dagger.Binds
import dagger.Module

@Module
interface ClipboardOverlayGoogleModule {
    @Binds
    fun bindClipboardOverlaySuppressionController(
        impl: ClipboardOverlaySuppressionControllerGoogleImpl
    ): ClipboardOverlaySuppressionController

    @Binds
    fun bindClipboardIndicationProvider(
        impl: ClipboardIndicationProviderGoogleImpl
    ): ClipboardIndicationProvider
}
