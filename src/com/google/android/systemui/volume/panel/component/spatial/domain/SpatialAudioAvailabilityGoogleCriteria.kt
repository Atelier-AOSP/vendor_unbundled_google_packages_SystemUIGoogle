/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.spatial.domain

import com.android.internal.logging.UiEventLogger
import com.android.settingslib.volume.domain.interactor.AudioModeInteractor
import com.android.systemui.volume.domain.interactor.AudioOutputInteractor
import com.android.systemui.volume.domain.model.AudioOutputDevice
import com.android.systemui.volume.panel.component.spatial.domain.SpatialAudioAvailabilityCriteria
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.android.systemui.volume.panel.ui.VolumePanelUiEvent
import com.google.android.systemui.volume.panel.component.shared.availabilitycriteria.GoogleComponentAvailabilityCriteria
import com.google.android.systemui.volume.panel.domain.interactor.PixelDeviceInteractor
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn

/**
 * Shows the spatial audio button outside calls, and only for Pixel Buds or the built-in speaker.
 */
@VolumePanelScope
class SpatialAudioAvailabilityGoogleCriteria
@Inject
constructor(
    spatialAudioAvailabilityCriteria: SpatialAudioAvailabilityCriteria,
    googleComponentAvailabilityCriteria: GoogleComponentAvailabilityCriteria,
    pixelDeviceInteractor: PixelDeviceInteractor,
    audioOutputInteractor: AudioOutputInteractor,
    audioModeInteractor: AudioModeInteractor,
    @VolumePanelScope scope: CoroutineScope,
    uiEventLogger: UiEventLogger,
) : ComponentAvailabilityCriteria {

    private val availability =
        combine(
                spatialAudioAvailabilityCriteria.isAvailable(),
                googleComponentAvailabilityCriteria.isAvailable(),
                pixelDeviceInteractor.activePixelBluetoothMediaDevice,
                audioOutputInteractor.currentAudioDevice,
                audioModeInteractor.isOngoingCall,
            ) { isAvailable, isGoogleAvailable, pixelBuds, currentDevice, isOngoingCall ->
                isAvailable &&
                    !isOngoingCall &&
                    (!isGoogleAvailable ||
                        pixelBuds != null ||
                        currentDevice is AudioOutputDevice.BuiltIn)
            }
            .distinctUntilChanged()
            .onEach { isAvailable ->
                uiEventLogger.log(
                    if (isAvailable) VolumePanelUiEvent.VOLUME_PANEL_SPATIAL_AUDIO_BUTTON_SHOWN
                    else VolumePanelUiEvent.VOLUME_PANEL_SPATIAL_AUDIO_BUTTON_GONE
                )
            }
            .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 1)

    override fun isAvailable(): Flow<Boolean> = availability
}
