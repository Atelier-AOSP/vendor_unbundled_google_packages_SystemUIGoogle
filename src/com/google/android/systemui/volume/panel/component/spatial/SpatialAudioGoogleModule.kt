/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.component.spatial

import com.android.systemui.volume.panel.component.shared.model.VolumePanelComponents
import com.android.systemui.volume.panel.component.spatialaudio.ui.composable.SpatialAudioComponent
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.android.systemui.volume.panel.shared.model.VolumePanelUiComponent
import com.google.android.systemui.volume.panel.component.spatial.domain.SpatialAudioAvailabilityGoogleCriteria
import dagger.Binds
import dagger.Module
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

/**
 * [com.android.systemui.volume.panel.component.spatialaudio.SpatialAudioModule] with the Pixel Buds
 * criteria.
 */
@Module
interface SpatialAudioGoogleModule {

    @Binds
    @IntoMap
    @StringKey(VolumePanelComponents.SPATIAL_AUDIO)
    fun bindComponentAvailabilityCriteria(
        criteria: SpatialAudioAvailabilityGoogleCriteria
    ): ComponentAvailabilityCriteria

    @Binds
    @IntoMap
    @StringKey(VolumePanelComponents.SPATIAL_AUDIO)
    fun bindVolumePanelUiComponent(component: SpatialAudioComponent): VolumePanelUiComponent
}
