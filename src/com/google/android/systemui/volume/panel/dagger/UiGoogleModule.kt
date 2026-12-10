/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.dagger

import com.android.systemui.volume.panel.component.shared.model.VolumePanelComponents
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.shared.model.VolumePanelComponentKey
import com.android.systemui.volume.panel.ui.BottomBar
import com.android.systemui.volume.panel.ui.FooterComponents
import com.android.systemui.volume.panel.ui.HeaderComponents
import com.android.systemui.volume.panel.ui.layout.ComponentsLayoutManager
import com.android.systemui.volume.panel.ui.layout.DefaultComponentsLayoutManager
import com.google.android.systemui.volume.panel.component.shared.model.VolumePanelGoogleComponents
import dagger.Binds
import dagger.Module
import dagger.Provides

/** [com.android.systemui.volume.panel.ui.UiModule] with the Google footer components. */
@Module
interface UiGoogleModule {

    @Binds
    fun bindComponentsLayoutManager(impl: DefaultComponentsLayoutManager): ComponentsLayoutManager

    companion object {

        @Provides
        @VolumePanelScope
        @HeaderComponents
        fun provideHeaderComponents(): Collection<VolumePanelComponentKey> =
            setOf(VolumePanelComponents.MEDIA_OUTPUT)

        @Provides
        @VolumePanelScope
        @FooterComponents
        fun provideFooterComponents(): Collection<VolumePanelComponentKey> =
            listOf(
                VolumePanelComponents.ANC,
                VolumePanelComponents.MNC,
                VolumePanelComponents.NOISE_CANCELLATION,
                VolumePanelComponents.STUDIO_QUALITY_MIC,
                VolumePanelComponents.DIRECTIONAL_AUDIO_ISOLATION,
                VolumePanelComponents.SPATIAL_AUDIO,
                VolumePanelGoogleComponents.CLEAR_CALLING,
                VolumePanelGoogleComponents.DEVICE_SETTINGS,
                VolumePanelComponents.CAPTIONING,
            )

        @Provides
        @VolumePanelScope
        @BottomBar
        fun provideBottomBarKey(): VolumePanelComponentKey = VolumePanelComponents.BOTTOM_BAR
    }
}
