/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.clearcalling

import com.android.systemui.volume.panel.component.button.ui.composable.ToggleButtonComponent
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.android.systemui.volume.panel.shared.model.VolumePanelUiComponent
import com.google.android.systemui.volume.panel.component.clearcalling.data.repository.ClearCallingRepository
import com.google.android.systemui.volume.panel.component.clearcalling.data.repository.ClearCallingRepositoryImpl
import com.google.android.systemui.volume.panel.component.clearcalling.domain.ClearCallingAvailabilityCriteria
import com.google.android.systemui.volume.panel.component.clearcalling.ui.viewmodel.ClearCallingViewModel
import com.google.android.systemui.volume.panel.component.shared.model.VolumePanelGoogleComponents
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

@Module
interface ClearCallingModule {

    @Binds fun bindClearCallingRepository(impl: ClearCallingRepositoryImpl): ClearCallingRepository

    @Binds
    @IntoMap
    @StringKey(VolumePanelGoogleComponents.CLEAR_CALLING)
    fun bindComponentAvailabilityCriteria(
        criteria: ClearCallingAvailabilityCriteria
    ): ComponentAvailabilityCriteria

    companion object {

        @Provides
        @IntoMap
        @StringKey(VolumePanelGoogleComponents.CLEAR_CALLING)
        fun provideClearCallingComponent(viewModel: ClearCallingViewModel): VolumePanelUiComponent =
            ToggleButtonComponent(viewModel.buttonViewModel, viewModel::setIsClearCallingEnabled)
    }
}
