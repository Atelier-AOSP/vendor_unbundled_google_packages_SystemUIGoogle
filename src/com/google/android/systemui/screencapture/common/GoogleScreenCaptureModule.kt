/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screencapture.common

import com.android.systemui.screencapture.common.ScreenCaptureComponent
import dagger.Binds
import dagger.Module

/**
 * Installs [GoogleScreenCaptureComponent] as the [ScreenCaptureComponent]. The AOSP
 * ScreenCaptureModule declares ScreenCaptureComponent as a subcomponent, so the root must stop
 * declaring that one. The module name is reconstructed.
 */
@Module(subcomponents = [GoogleScreenCaptureComponent::class])
interface GoogleScreenCaptureModule {
    @Binds
    fun bindScreenCaptureComponentBuilder(
        builder: GoogleScreenCaptureComponent.Builder
    ): ScreenCaptureComponent.Builder
}
