/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.devicesettings.domain

import com.android.internal.logging.UiEventLogger
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.google.android.systemui.volume.panel.component.shared.availabilitycriteria.GoogleComponentAvailabilityCriteria
import com.google.android.systemui.volume.panel.domain.interactor.PixelDeviceInteractor
import com.google.android.systemui.volume.panel.ui.VolumePanelGoogleUiEvent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn

/** Shows the device settings button for Bluetooth media devices other than Pixel Buds. */
@VolumePanelScope
class DeviceSettingsAvailabilityCriteria
@Inject
constructor(
    googleComponentAvailabilityCriteria: GoogleComponentAvailabilityCriteria,
    pixelDeviceInteractor: PixelDeviceInteractor,
    @VolumePanelScope scope: CoroutineScope,
    uiEventLogger: UiEventLogger,
) : ComponentAvailabilityCriteria {

    private val availability =
        combine(
                googleComponentAvailabilityCriteria.isAvailable(),
                pixelDeviceInteractor.activeNonPixelBluetoothMediaDevice,
            ) { isGoogleAvailable, otherDevice ->
                isGoogleAvailable && otherDevice != null
            }
            .distinctUntilChanged()
            .onEach { isAvailable ->
                uiEventLogger.log(
                    if (isAvailable)
                        VolumePanelGoogleUiEvent.VOLUME_PANEL_DEVICE_SETTINGS_BUTTON_SHOWN
                    else VolumePanelGoogleUiEvent.VOLUME_PANEL_DEVICE_SETTINGS_BUTTON_GONE
                )
            }
            .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 1)

    override fun isAvailable(): Flow<Boolean> = availability
}
