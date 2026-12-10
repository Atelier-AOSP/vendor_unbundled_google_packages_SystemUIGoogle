/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.panel.dagger

import com.android.systemui.volume.dagger.UiEventLoggerStartableModule
import com.android.systemui.volume.panel.component.bottombar.BottomBarModule
import com.android.systemui.volume.panel.component.captioning.CaptioningModule
import com.android.systemui.volume.panel.component.directionalaudioisolation.DirectionalAudioIsolationModule
import com.android.systemui.volume.panel.component.mediainput.MediaInputModule
import com.android.systemui.volume.panel.component.mediaoutput.MediaOutputModule
import com.android.systemui.volume.panel.component.mnc.MncModule
import com.android.systemui.volume.panel.component.noisecancellation.NoiseCancellationModule
import com.android.systemui.volume.panel.component.studioqualitymic.StudioQualityMicModule
import com.android.systemui.volume.panel.component.volume.VolumeSlidersModule
import com.android.systemui.volume.panel.dagger.DefaultMultibindsModule
import com.android.systemui.volume.panel.dagger.VolumePanelComponent
import com.android.systemui.volume.panel.dagger.factory.VolumePanelComponentFactory
import com.android.systemui.volume.panel.dagger.scope.VolumePanelScope
import com.android.systemui.volume.panel.ui.viewmodel.VolumePanelViewModel
import com.google.android.systemui.volume.dagger.MediaDeviceLoggerStartableModule
import com.google.android.systemui.volume.panel.component.anc.AncGoogleModule
import com.google.android.systemui.volume.panel.component.clearcalling.ClearCallingModule
import com.google.android.systemui.volume.panel.component.devicesettings.DeviceSettingsModule
import com.google.android.systemui.volume.panel.component.spatial.SpatialAudioGoogleModule
import dagger.BindsInstance
import dagger.Subcomponent
import kotlinx.coroutines.CoroutineScope

/** [VolumePanelComponent] with the Google components. */
@VolumePanelScope
@Subcomponent(
    modules =
        [
            // Volume Panel infra modules
            DefaultMultibindsModule::class,
            DomainGoogleModule::class,
            UiGoogleModule::class,
            UiEventLoggerStartableModule::class,
            MediaDeviceLoggerStartableModule::class,
            // Components modules
            BottomBarModule::class,
            AncGoogleModule::class,
            MncModule::class,
            SpatialAudioGoogleModule::class,
            VolumeSlidersModule::class,
            CaptioningModule::class,
            MediaOutputModule::class,
            MediaInputModule::class,
            StudioQualityMicModule::class,
            DirectionalAudioIsolationModule::class,
            NoiseCancellationModule::class,
            ClearCallingModule::class,
            DeviceSettingsModule::class,
        ]
)
interface GoogleVolumePanelComponent : VolumePanelComponent {

    @Subcomponent.Factory
    interface Factory : VolumePanelComponentFactory {

        override fun create(
            @BindsInstance viewModel: VolumePanelViewModel,
            @BindsInstance scope: CoroutineScope,
        ): GoogleVolumePanelComponent
    }
}
