/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.dagger

import com.android.systemui.volume.panel.domain.VolumePanelStartable
import com.google.android.systemui.volume.domain.startable.MediaDeviceLoggerStartable
import dagger.Binds
import dagger.Module
import dagger.multibindings.IntoSet

@Module
interface MediaDeviceLoggerStartableModule {

    @Binds
    @IntoSet
    fun bindMediaDeviceLoggerStartable(impl: MediaDeviceLoggerStartable): VolumePanelStartable
}
