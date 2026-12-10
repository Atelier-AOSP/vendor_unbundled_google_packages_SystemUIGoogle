/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.dagger

import com.android.systemui.volume.panel.component.shared.model.VolumePanelComponents
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.domain.AlwaysAvailableCriteria
import com.android.systemui.volume.panel.domain.ComponentAvailabilityCriteria
import com.android.systemui.volume.panel.domain.interactor.ComponentsInteractor
import com.android.systemui.volume.panel.domain.interactor.ComponentsInteractorImpl
import com.android.systemui.volume.panel.shared.model.VolumePanelComponentKey
import com.google.android.systemui.volume.panel.component.shared.model.VolumePanelGoogleComponents
import dagger.Binds
import dagger.Module
import dagger.Provides

/** [com.android.systemui.volume.panel.domain.DomainModule] with the Google components. */
@Module
interface DomainGoogleModule {

    @Binds fun bindComponentsInteractor(impl: ComponentsInteractorImpl): ComponentsInteractor

    @Binds
    fun bindDefaultComponentAvailabilityCriteria(
        impl: AlwaysAvailableCriteria
    ): ComponentAvailabilityCriteria

    companion object {

        @Provides
        @VolumePanelScope
        fun provideEnabledComponents(): Collection<VolumePanelComponentKey> =
            setOf(
                VolumePanelComponents.BOTTOM_BAR,
                VolumePanelComponents.ANC,
                VolumePanelComponents.MNC,
                VolumePanelComponents.SPATIAL_AUDIO,
                VolumePanelComponents.CAPTIONING,
                VolumePanelComponents.VOLUME_SLIDERS,
                VolumePanelComponents.MEDIA_OUTPUT,
                VolumePanelComponents.MEDIA_INPUT,
                VolumePanelComponents.NOISE_CANCELLATION,
                VolumePanelComponents.STUDIO_QUALITY_MIC,
                VolumePanelComponents.DIRECTIONAL_AUDIO_ISOLATION,
                VolumePanelGoogleComponents.CLEAR_CALLING,
                VolumePanelGoogleComponents.DEVICE_SETTINGS,
            )
    }
}
