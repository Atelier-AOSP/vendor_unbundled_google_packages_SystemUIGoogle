/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.domain.interactor

import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.deviceentry.domain.interactor.DeviceEntryFaceAuthStatusInteractor
import com.android.systemui.deviceentry.shared.model.AcquiredFaceAuthenticationStatus
import com.android.systemui.deviceentry.shared.model.HelpFaceAuthenticationStatus
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map

data class LowLightFaceAnimationState(val isVisible: Boolean, val brightness: Float?)

@SysUISingleton
class LowLightFaceInteractor
@Inject
constructor(deviceEntryFaceAuthStatusInteractor: DeviceEntryFaceAuthStatusInteractor) {
    /** Brightens the screen while face auth acquires frames; help messages keep the state. */
    val lowLightFaceAnimationState: Flow<LowLightFaceAnimationState> =
        deviceEntryFaceAuthStatusInteractor.authenticationStatus
            .map {
                when (it) {
                    is AcquiredFaceAuthenticationStatus ->
                        LowLightFaceAnimationState(
                            isVisible = true,
                            brightness = ACQUIRED_BRIGHTNESS,
                        )
                    is HelpFaceAuthenticationStatus -> null
                    else -> LowLightFaceAnimationState(isVisible = false, brightness = null)
                }
            }
            .filterNotNull()
            .distinctUntilChanged()

    private companion object {
        const val ACQUIRED_BRIGHTNESS = 0.2f
    }
}
