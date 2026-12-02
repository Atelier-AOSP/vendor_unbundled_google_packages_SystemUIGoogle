/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.devicesettings

import com.android.systemui.volume.panel.component.button.ui.composable.ButtonComponent
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.android.systemui.volume.panel.shared.model.VolumePanelUiComponent
import com.google.android.systemui.volume.panel.component.devicesettings.domain.DeviceSettingsAvailabilityCriteria
import com.google.android.systemui.volume.panel.component.devicesettings.ui.viewmodel.DeviceSettingsViewModel
import com.google.android.systemui.volume.panel.component.shared.model.VolumePanelGoogleComponents
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

@Module
interface DeviceSettingsModule {

    @Binds
    @IntoMap
    @StringKey(VolumePanelGoogleComponents.DEVICE_SETTINGS)
    fun bindComponentAvailabilityCriteria(
        criteria: DeviceSettingsAvailabilityCriteria
    ): ComponentAvailabilityCriteria

    companion object {

        @Provides
        @IntoMap
        @StringKey(VolumePanelGoogleComponents.DEVICE_SETTINGS)
        fun provideDeviceSettingsComponent(
            viewModel: DeviceSettingsViewModel
        ): VolumePanelUiComponent =
            ButtonComponent(viewModel.buttonViewModel) { expandable, _ ->
                viewModel.onDeviceSettingsClicked(expandable)
            }
    }
}
