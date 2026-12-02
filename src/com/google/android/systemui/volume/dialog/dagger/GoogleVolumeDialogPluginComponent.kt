/*
 * SPDX-License-Identifier: Apache-2.0
 */

package com.google.android.systemui.volume.dialog.dagger

import com.android.systemui.volume.dialog.dagger.VolumeDialogPluginComponent
import com.android.systemui.volume.dialog.dagger.factory.VolumeDialogPluginComponentFactory
import com.android.systemui.volume.dialog.dagger.scope.VolumeDialogPlugin
import com.android.systemui.volume.dialog.dagger.scope.VolumeDialogPluginScope
import com.google.android.systemui.volume.dialog.dagger.module.VolumeDialogPluginGoogleModule
import dagger.BindsInstance
import dagger.Subcomponent
import kotlinx.coroutines.CoroutineScope

/** [VolumeDialogPluginComponent] with the Google sound dose warning actions. */
@VolumeDialogPluginScope
@Subcomponent(modules = [VolumeDialogPluginGoogleModule::class])
interface GoogleVolumeDialogPluginComponent : VolumeDialogPluginComponent {

    @Subcomponent.Factory
    interface Factory : VolumeDialogPluginComponentFactory {

        override fun create(
            @BindsInstance @VolumeDialogPlugin scope: CoroutineScope
        ): GoogleVolumeDialogPluginComponent
    }
}
