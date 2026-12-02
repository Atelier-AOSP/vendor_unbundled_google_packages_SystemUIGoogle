/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.anc

import com.android.systemui.volume.panel.component.anc.ui.viewmodel.AncSettingViewModel
import com.android.systemui.volume.panel.component.devicesetting.ui.composable.DeviceSettingComponent
import com.android.systemui.volume.panel.component.shared.model.VolumePanelComponents
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.android.systemui.volume.panel.shared.model.VolumePanelUiComponent
import com.google.android.systemui.volume.panel.component.anc.domain.AncAvailabilityGoogleCriteria
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

/** [com.android.systemui.volume.panel.component.anc.AncModule] with the Pixel Buds criteria. */
@Module
interface AncGoogleModule {

    @Binds
    @IntoMap
    @StringKey(VolumePanelComponents.ANC)
    fun bindComponentAvailabilityCriteria(
        criteria: AncAvailabilityGoogleCriteria
    ): ComponentAvailabilityCriteria

    companion object {

        @Provides
        @IntoMap
        @StringKey(VolumePanelComponents.ANC)
        fun provideVolumePanelUiComponent(
            ancSettingViewModel: AncSettingViewModel.Factory,
            deviceSettingComponentFactory: DeviceSettingComponent.Factory,
        ): VolumePanelUiComponent =
            deviceSettingComponentFactory.create(ancSettingViewModel::create)
    }
}
