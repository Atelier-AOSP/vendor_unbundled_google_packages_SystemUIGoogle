/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.screencapture.common

import com.android.systemui.screencapture.common.ScreenCaptureComponent
import com.android.systemui.screencapture.common.ScreenCaptureScope
import com.android.systemui.screencapture.common.ScreenCaptureUiModule
import com.android.systemui.screencapture.common.ScreenCaptureUiParametersModule
import dagger.Subcomponent

/** [ScreenCaptureComponent] with the Pixel screen record camera. */
@ScreenCaptureScope
@Subcomponent(
    modules =
        [
            ScreenCaptureUiModule::class,
            GoogleScreenCaptureCameraModule::class,
            ScreenCaptureUiParametersModule::class,
        ]
)
interface GoogleScreenCaptureComponent : ScreenCaptureComponent {
    @Subcomponent.Builder interface Builder : ScreenCaptureComponent.Builder
}
