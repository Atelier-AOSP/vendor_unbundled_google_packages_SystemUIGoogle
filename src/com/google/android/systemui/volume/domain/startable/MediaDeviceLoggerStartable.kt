/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.domain.startable

import com.android.internal.logging.UiEventLogger
import com.android.systemui.volume.domain.interactor.AudioOutputInteractor
import com.android.systemui.volume.domain.model.AudioOutputDevice
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.domain.VolumePanelStartable
import com.google.android.systemui.volume.panel.domain.interactor.PixelDeviceInteractor
import com.google.android.systemui.volume.panel.ui.VolumePanelGoogleUiEvent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/** Logs where the media is routed while the volume panel is shown. */
@VolumePanelScope
class MediaDeviceLoggerStartable
@Inject
constructor(
    @VolumePanelScope private val scope: CoroutineScope,
    private val pixelDeviceInteractor: PixelDeviceInteractor,
    private val audioOutputInteractor: AudioOutputInteractor,
    private val uiEventLogger: UiEventLogger,
) : VolumePanelStartable {

    override fun start() {
        pixelDeviceInteractor.activePixelBluetoothMediaDevice
            .map { it != null }
            .logWhenTrue(VolumePanelGoogleUiEvent.VOLUME_PANEL_MEDIA_ROUTED_TO_PIXEL_BUDS)
        pixelDeviceInteractor.activeNonPixelBluetoothMediaDevice
            .map { it != null }
            .logWhenTrue(VolumePanelGoogleUiEvent.VOLUME_PANEL_MEDIA_ROUTED_TO_3P_BLUETOOTH_DEVICE)
        audioOutputInteractor.currentAudioDevice
            .map { it is AudioOutputDevice.BuiltIn }
            .logWhenTrue(VolumePanelGoogleUiEvent.VOLUME_PANEL_MEDIA_ROUTED_TO_PHONE_SPEAKER)
    }

    private fun Flow<Boolean>.logWhenTrue(event: VolumePanelGoogleUiEvent) {
        distinctUntilChanged().filter { it }.onEach { uiEventLogger.log(event) }.launchIn(scope)
    }
}
