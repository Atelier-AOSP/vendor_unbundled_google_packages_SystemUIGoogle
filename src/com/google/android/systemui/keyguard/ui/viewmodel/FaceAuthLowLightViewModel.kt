/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.keyguard.ui.viewmodel

import android.graphics.Point
import androidx.compose.runtime.getValue
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryOverlayRequest
import com.android.systemui.keyguard.ui.viewmodel.DeviceEntryOverlayViewModel
import com.android.systemui.lifecycle.HydratedActivatable
import com.android.systemui.log.dagger.DeviceEntryOverlayTableLog
import com.android.systemui.log.table.TableLogBuffer
import com.google.android.systemui.keyguard.domain.interactor.FaceAuthLowLightAnimationInteractor
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.map

/** View-model for the low light face authentication illumination overlay. */
class FaceAuthLowLightViewModel
@AssistedInject
constructor(
    @param:DeviceEntryOverlayTableLog tableLogBuffer: TableLogBuffer,
    interactor: FaceAuthLowLightAnimationInteractor,
) : HydratedActivatable(tableLogBuffer = tableLogBuffer), DeviceEntryOverlayViewModel {

    override val visibilityRequest: DeviceEntryOverlayRequest by
        interactor.isVisible
            .map { isVisible ->
                if (isVisible) DeviceEntryOverlayRequest.SHOW else DeviceEntryOverlayRequest.DISMISS
            }
            .hydratedStateOf(
                traceName = "faceAuthLowLightVisibilityRequest",
                initialValue = DeviceEntryOverlayRequest.SHOW,
            )

    val color: Int by interactor.color.hydratedStateOf(traceName = "faceAuthLowLightColor")

    val alpha: Float by interactor.alpha.hydratedStateOf(traceName = "faceAuthLowLightAlpha")

    val rampSpeedMs: Int by
        interactor.rampSpeedMs.hydratedStateOf(traceName = "faceAuthLowLightRampSpeedMs")

    val sensorLocation: Point? by
        interactor.sensorLocation.hydratedStateOf(traceName = "faceAuthLowLightSensorLocation")

    @AssistedFactory
    interface Factory : DeviceEntryOverlayViewModel.Factory {
        override fun create(): FaceAuthLowLightViewModel
    }
}
