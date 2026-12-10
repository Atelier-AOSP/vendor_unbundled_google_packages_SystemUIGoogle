/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.devicesettings.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.android.internal.logging.UiEventLogger
import com.android.systemui.animation.Expandable
import com.android.systemui.common.shared.model.Icon
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.volume.panel.component.button.ui.viewmodel.ButtonViewModel
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.shared.model.VolumePanelGlobalStateChangedSource
import com.android.systemui.volume.panel.ui.viewmodel.VolumePanelViewModel
import com.google.android.systemui.res.R
import com.google.android.systemui.volume.panel.domain.interactor.PixelDeviceInteractor
import com.google.android.systemui.volume.panel.ui.VolumePanelGoogleUiEvent
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@VolumePanelScope
class DeviceSettingsViewModel
@Inject
constructor(
    private val context: Context,
    @VolumePanelScope coroutineScope: CoroutineScope,
    private val activityStarter: ActivityStarter,
    private val volumePanelViewModel: VolumePanelViewModel,
    private val pixelDeviceInteractor: PixelDeviceInteractor,
    private val uiEventLogger: UiEventLogger,
) {

    val buttonViewModel: StateFlow<ButtonViewModel?> =
        pixelDeviceInteractor.activeNonPixelBluetoothMediaDevice
            .map { device ->
                device?.let {
                    ButtonViewModel(
                        icon = Icon.Resource(R.drawable.ic_device_settings, null),
                        label = context.getString(R.string.volume_panel_device_settings_title),
                        isActive = false,
                    )
                }
            }
            .stateIn(coroutineScope, SharingStarted.Eagerly, null)

    /** Opens the Settings page of the active Bluetooth device. */
    fun onDeviceSettingsClicked(expandable: Expandable) {
        uiEventLogger.log(VolumePanelGoogleUiEvent.VOLUME_PANEL_DEVICE_SETTINGS_BUTTON_CLICKED)
        volumePanelViewModel.dismissPanel(
            VolumePanelGlobalStateChangedSource.DEVICE_SETTINGS_BUTTON
        )
        val device = pixelDeviceInteractor.activeNonPixelBluetoothMediaDevice.value ?: return
        val intent =
            Intent(ACTION_BLUETOOTH_DEVICE_DETAILS)
                .putExtra(
                    EXTRA_SHOW_FRAGMENT_ARGUMENTS,
                    Bundle().apply {
                        putString(KEY_DEVICE_ADDRESS, device.cachedBluetoothDevice.device.address)
                    },
                )
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activityStarter.startActivity(intent, true, expandable.activityTransitionController())
    }

    private companion object {
        const val ACTION_BLUETOOTH_DEVICE_DETAILS =
            "com.android.settings.BLUETOOTH_DEVICE_DETAIL_SETTINGS"
        const val EXTRA_SHOW_FRAGMENT_ARGUMENTS = ":settings:show_fragment_args"
        const val KEY_DEVICE_ADDRESS = "device_address"
    }
}
