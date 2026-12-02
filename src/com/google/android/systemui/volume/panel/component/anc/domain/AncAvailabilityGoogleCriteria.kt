/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.anc.domain

import com.android.internal.logging.UiEventLogger
import com.android.systemui.volume.panel.component.anc.domain.AncDeviceSettingAvailabilityCriteria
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

/** Shows the ANC button only for Pixel Buds. */
@VolumePanelScope
class AncAvailabilityGoogleCriteria
@Inject
constructor(
    ancDeviceSettingAvailabilityCriteria: AncDeviceSettingAvailabilityCriteria,
    googleComponentAvailabilityCriteria: GoogleComponentAvailabilityCriteria,
    pixelDeviceInteractor: PixelDeviceInteractor,
    @VolumePanelScope scope: CoroutineScope,
    uiEventLogger: UiEventLogger,
) : ComponentAvailabilityCriteria {

    private val availability =
        combine(
                ancDeviceSettingAvailabilityCriteria.isAvailable(),
                googleComponentAvailabilityCriteria.isAvailable(),
                pixelDeviceInteractor.activePixelBluetoothMediaDevice,
            ) { isAvailable, isGoogleAvailable, pixelBuds ->
                isAvailable && !(isGoogleAvailable && pixelBuds == null)
            }
            .distinctUntilChanged()
            .onEach { isAvailable ->
                uiEventLogger.log(
                    if (isAvailable) VolumePanelUiEvent.VOLUME_PANEL_ANC_BUTTON_SHOWN
                    else VolumePanelUiEvent.VOLUME_PANEL_ANC_BUTTON_GONE
                )
            }
            .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 1)

    override fun isAvailable(): Flow<Boolean> = availability
}
